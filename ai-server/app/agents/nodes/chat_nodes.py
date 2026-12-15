from datetime import datetime, time, timedelta
from decimal import Decimal

from pydantic import ValidationError

from app.agents.state import AgentState
from app.clients.spring_client import ServiceFailure
from app.engines.factory import get_engine
from app.engines.visit_score import VisitScoreEngine
from app.schemas.agent_schema import ChatDraft, Conditions, ForestDetail, ForestPage
from app.schemas.analysis_schema import AirObservation, PhytoncideInput, VisitInput, Weather
from app.schemas.common import KST
from app.services.nlp_service import extract_intent
from app.config.settings import get_settings


async def intent_node(state: AgentState):
    intent = await extract_intent(state["value"], state["budget"])
    if state["force_recommend"]:
        intent.intent = "RECOMMEND_FOREST"
    prior = state["value"].conditions.model_dump(by_alias=True)
    changed = intent.conditions.model_dump(by_alias=True)
    valid_keys = set(prior)
    if any(key not in valid_keys for key in intent.explicit_fields):
        raise ServiceFailure("LLM_CONDITION_FIELDS_INVALID", 502)
    for key in intent.explicit_fields:
        prior[key] = changed[key]
    return {"intent": intent, "conditions": Conditions.model_validate(prior)}


def validate_intent(state: AgentState):
    condition = state["conditions"]
    missing = list(state["intent"].missing_fields)
    query_intents = {"RECOMMEND_FOREST", "CHECK_WEATHER", "CHECK_PHYTONCIDE", "COMPARE_FORESTS"}
    if state["intent"].intent in query_intents:
        if condition.start_date is None:
            missing.append("startDate")
        if condition.end_date is not None and condition.start_date is not None and (
                condition.end_date < condition.start_date or (condition.end_date - condition.start_date).days > 2):
            missing.append("dateRangeWithin72Hours")
        if condition.start_date and condition.start_date < state["value"].now.astimezone(KST).date():
            missing.append("futureDate")
    if condition.max_travel_minutes and (not condition.departure_area or not condition.transport_type):
        missing.append("departureAreaAndTransportType")
    if state["intent"].intent in {"CHECK_WEATHER", "CHECK_PHYTONCIDE"} and not state["intent"].forest_query:
        missing.append("forestName")
    return {"missing": sorted(set(missing))}


def route(state: AgentState):
    if state["missing"]:
        return "clarification"
    if state["intent"].intent in {"CREATE_PLAN", "UPDATE_PLAN", "CANCEL_PLAN", "GENERAL_CHAT"}:
        return "guidance"
    return "collect"


CONDITION_NAMES = {
    "startDate": "방문일", "endDate": "종료일", "departureArea": "출발지",
    "transportType": "교통수단", "maxTravelMinutes": "최대 이동 시간", "preferredTime": "선호 시간",
    "avoidRain": "비 피하기 여부", "profile": "선호 기준",
    "departureAreaAndTransportType": "출발지와 교통수단", "forestName": "산림 이름",
    "dateRangeWithin72Hours": "72시간 이내의 올바른 날짜 범위", "futureDate": "미래 방문일",
}


def clarification(state: AgentState):
    labels = list(dict.fromkeys(CONDITION_NAMES.get(key, "추가 조건") for key in state["missing"]))
    answer = "다음 조건을 확인해주세요: " + ", ".join(labels) + "." if labels else "요청 조건을 다시 확인해주세요."
    return {"status": "CLARIFICATION", "answer": answer}


def guidance(state: AgentState):
    answer = ("일정 변경은 사용자 확인 후 Spring 일정 API에서 처리합니다. 이 요청으로 일정은 변경되지 않았습니다."
              if state["intent"].intent != "GENERAL_CHAT" else
              "장소와 방문 날짜를 알려주시면 확인된 환경 자료를 조회합니다. 실험적 추정은 건강·안전을 보장하지 않습니다.")
    return {"status": "ANSWERED", "answer": answer}


async def collect(state: AgentState):
    client, budget, condition = state["client"], state["budget"], state["conditions"]
    sample = state["value"].is_sample
    evidence, warnings = [], []
    page = ForestPage.model_validate(await client.get("forests", sample, q=state["intent"].forest_query, size=10))
    if any(f.is_sample != sample for f in page.items):
        raise ServiceFailure("SOURCE_MODE_MISMATCH")
    if state["intent"].intent == "SEARCH_FOREST":
        return {"evidence": [{"forest": f.model_dump(mode="json", by_alias=True)} for f in page.items],
                "warnings": [], "status": "ANSWERED" if page.items else "NO_MATCH"}
    if not page.items:
        return {"evidence": [], "warnings": [], "status": "NO_MATCH"}
    if state["intent"].intent in {"CHECK_WEATHER", "CHECK_PHYTONCIDE"} and len(page.items) > 1:
        return {"evidence": [], "warnings": ["FOREST_SELECTION_REQUIRED"], "status": "CLARIFICATION",
                "missing": ["forestName"]}
    start = datetime.combine(condition.start_date, time.min, KST)
    end = datetime.combine(condition.end_date or condition.start_date, time.min, KST) + timedelta(days=1)
    registration = None if state["intent"].intent == "CHECK_WEATHER" else await client.get("model", sample)
    for forest in page.items:
        item = None
        try:
            detail = ForestDetail.model_validate(await client.get("detail", sample, forest.id))
            if detail.id != forest.id or detail.is_sample != sample:
                raise ServiceFailure("SOURCE_ID_OR_MODE_MISMATCH")
            weather_raw = await client.get("weather", sample, forest.id, **{"from": start.isoformat(), "to": end.isoformat()})
            item = {"forest": detail.model_dump(mode="json", by_alias=True), "weather": weather_raw,
                    "safetyStatus": "UNKNOWN", "analyses": []}
            if isinstance(weather_raw, dict) and weather_raw.get("status") == "UNAVAILABLE":
                evidence.append(item)
                continue
            slots = [Weather.model_validate(row) for row in weather_raw]
            if any(row.forest_id != forest.id or row.is_sample != sample or not start <= row.valid_at < end for row in slots):
                raise ServiceFailure("SOURCE_ID_OR_TIME_MISMATCH")
            if state["intent"].intent == "CHECK_WEATHER":
                evidence.append(item)
                continue
            air_raw = await client.get("air", sample, forest.id)
            air = None if isinstance(air_raw, dict) and air_raw.get("status") == "UNAVAILABLE" else AirObservation.model_validate(air_raw)
            if air and (air.forest_id != forest.id or air.is_sample != sample):
                raise ServiceFailure("SOURCE_ID_OR_MODE_MISMATCH")
            item["airObservation"] = air_raw
            for row in slots:
                if row.valid_at < state["value"].now:
                    continue
                # Each local calculation is also a tool invocation. Do not hide it from the 12-call cap.
                budget.use("calculate_phytoncide")
                phyto = get_engine().calculate(PhytoncideInput(
                    forest_id=forest.id, weather_id=row.id, valid_at=row.valid_at, issued_at=row.issued_at,
                    temperature_c=row.temperature_c, humidity_pct=row.humidity_pct,
                    species_ratios=detail.species_ratios, species_version=detail.species_version,
                    species_source_url=detail.species_source_url, is_sample=sample), registration)
                budget.use("calculate_visit_score")
                visit = VisitScoreEngine().calculate(VisitInput(forest_id=forest.id, valid_at=row.valid_at,
                    phytoncide_result=phyto, weather=row, air_observation=air,
                    profile=condition.profile, is_sample=sample))
                item["analyses"].append({"forestId": forest.id, "validAt": row.valid_at.isoformat(),
                    "weather": row.model_dump(mode="json", by_alias=True),
                    "phytoncide": phyto.model_dump(mode="json", by_alias=True),
                    "visitScore": visit.model_dump(mode="json", by_alias=True), "safetyStatus": "UNKNOWN"})
            evidence.append(item)
        except ServiceFailure as error:
            if item is not None and item not in evidence:
                evidence.append(item)
            warnings.append(error.code)
            break
    if len(evidence) < len(page.items):
        warnings.append("CANDIDATES_NOT_FULLY_ANALYZED")
    return {"evidence": evidence, "warnings": warnings, "status": "PARTIAL"}


def rank(state: AgentState):
    condition, intent = state["conditions"], state["intent"].intent
    results = []
    # No future air source or validated mandatory-condition resolver exists yet.
    # Only explicit PHYTONCIDE comparison without unknown mandatory conditions can be a conditional reference.
    if condition.profile == "PHYTONCIDE" and not any((condition.avoid_rain, condition.max_travel_minutes, condition.preferred_time)):
        for item in state.get("evidence", []):
            for slot in item.get("analyses", []):
                phyto = slot["phytoncide"]
                if phyto["status"] == "AVAILABLE" and slot["safetyStatus"] != "UNSAFE":
                    results.append({"forestId": slot["forestId"], "startAt": slot["validAt"],
                        "endAt": (datetime.fromisoformat(slot["validAt"]) + timedelta(hours=1)).isoformat(),
                        "analysis": slot, "travelMinutes": None, "travelStatus": "UNAVAILABLE",
                        "reason": "피톤치드 실험적 참고 비교. 운영·위험·이동 조건은 확인되지 않았습니다."})
    results.sort(key=lambda r: (-Decimal(str(r["analysis"]["phytoncide"]["concentrationNgSm3"])), int(r["forestId"]), r["startAt"]))
    for index, item in enumerate(results[:3], 1):
        item["rank"] = index
    return {"recommendations": results[:3] if intent in {"RECOMMEND_FOREST", "COMPARE_FORESTS"} else []}


def compose(state: AgentState):
    if state.get("answer"):
        return {}
    if state.get("status") == "NO_MATCH":
        text = "해당 모드와 검색 조건에 맞는 등록 장소가 없습니다."
    elif state.get("status") == "CLARIFICATION":
        text = "조회할 산림 이름을 구체적으로 선택해주세요."
    elif state["intent"].intent == "SEARCH_FOREST":
        text = "등록 장소 조회 결과입니다. 운영·안전 정보는 미확인입니다."
    else:
        text = "확인한 환경 자료를 제공합니다. 수종·연구 운영 검증·미래 대기질이 부족하면 지수와 종합 추천을 제공할 수 없습니다. 위험 미확인은 안전 확인이 아닙니다."
    if state["value"].is_sample:
        text = "[샘플] " + text
    return {"answer": text}


def validate_response(state: AgentState):
    # Text is rendered from fixed templates; model prose and generated numeric claims are not emitted.
    settings = get_settings()
    return {"draft": ChatDraft(session_id=state["value"].session_id, request_id=state["request_id"],
        intent=state["intent"].intent, conditions=state["conditions"], answer=state["answer"],
        status=state["status"], missing_fields=state.get("missing", []),
        evidence=state.get("evidence", []), recommendations=state.get("recommendations", []),
        warnings=state.get("warnings", []), tool_summary=state["budget"].summary,
        provider=settings.llm_provider, model=settings.groq_model if settings.llm_provider == "groq" else settings.ollama_model)}
