import asyncio
import json
import httpx

from pydantic import ValidationError

from app.agents.prompts.intent_prompt import INTENT_PROMPT
from app.clients.spring_client import Budget, ServiceFailure
from app.config.settings import get_settings
from app.llm.factory import create_model
from app.schemas.agent_schema import AgentInput, Intent, IntentOutput


def validate_extraction(parsed: IntentOutput, value: AgentInput) -> Intent:
    fields = parsed.model_dump(by_alias=True, exclude_unset=True)
    if parsed.forest_query is None:
        fields["forestQuery"] = ""
    result = Intent.model_validate(fields)
    if result.forest_query:
        query = "".join(result.forest_query.casefold().split())
        sources = [value.message] + [row.content for row in value.history]
        if not query or not any(query in "".join(source.casefold().split()) for source in sources):
            raise ValueError("Forest query must occur in the message or history")
    message = value.message.casefold()
    if "profile" in result.explicit_fields:
        words = {"BALANCED": ("균형", "밸런스", "balanced"), "PHYTONCIDE": ("피톤치드", "phytoncide"),
                 "WEATHER": ("날씨", "기상", "weather"), "AIR_QUALITY": ("대기", "공기", "미세먼지", "air_quality")}
        if not any(word in message for word in words[result.conditions.profile]):
            raise ValueError("Unmentioned profile change")
    if "departureArea" in result.explicit_fields and result.conditions.departure_area is not None:
        if "".join(result.conditions.departure_area.casefold().split()) not in "".join(message.split()):
            raise ValueError("Departure area must be explicit, not expanded or invented")
    return result


def intent_payload(value: AgentInput) -> str:
    payload = {"message": value.message, "now": value.now.isoformat(timespec="seconds"),
               "priorConditions": value.conditions.model_dump(mode="json", by_alias=True, exclude_none=True, exclude_defaults=True)}
    if value.history:
        payload["history"] = [row.model_dump(by_alias=True) for row in value.history]
    return json.dumps(payload, ensure_ascii=False, separators=(",", ":"))


async def extract_intent(value: AgentInput, budget: Budget) -> Intent:
    model = create_model(get_settings())
    schema = json.dumps(IntentOutput.model_json_schema(), separators=(",", ":"))
    messages = [("system", INTENT_PROMPT + "\nOutput schema: " + schema), ("human", intent_payload(value))]
    plain_json = False
    rejected_draft = None
    for attempt in range(2):
        try:
            async with asyncio.timeout(min(45, budget.remaining())):
                request_messages = messages
                if attempt == 1:
                    request_messages = list(messages)
                    if rejected_draft is not None:
                        # Only a typed extraction draft, never raw model text or hidden reasoning.
                        request_messages.append(("assistant", rejected_draft.model_dump_json(by_alias=True, exclude_unset=True)))
                        supplied = rejected_draft.conditions.model_dump(by_alias=True, exclude_unset=True)
                        absent = sorted(set(rejected_draft.explicit_fields) - set(supplied))
                        undeclared = sorted(set(supplied) - set(rejected_draft.explicit_fields))
                        request_messages.append(("system", "The draft was rejected. Declared keys without condition values: "
                            + json.dumps(absent) + ". Condition keys not declared explicit: " + json.dumps(undeclared)
                            + ". Provide the current message's explicit values and matching keys; omit unchanged defaults."))
                    request_messages.append(("system", "Return valid JSON matching the output schema. "
                        "Only explicit current changes in conditions and explicitFields. Do not invent a profile. "
                        "List requests are SEARCH_FOREST. No forest name means forestQuery=null."))
                if not plain_json:
                    parsed = await model.with_structured_output(IntentOutput).ainvoke(request_messages, config={"callbacks": []})
                    rejected_draft = IntentOutput.model_validate(parsed)
                    return validate_extraction(rejected_draft, value)
                repaired = await model.ainvoke(request_messages, config={"callbacks": []})
                if not isinstance(repaired.content, str):
                    raise ValueError("Text JSON required")
                return validate_extraction(IntentOutput.model_validate_json(repaired.content), value)
        except NotImplementedError:
            if attempt == 1:
                raise ServiceFailure("LLM_OUTPUT_INVALID", 502) from None
            plain_json = True
        except (ValidationError, ValueError):
            if attempt == 1:
                raise ServiceFailure("LLM_OUTPUT_INVALID", 502) from None
        except (TimeoutError, asyncio.TimeoutError, httpx.TimeoutException):
            raise ServiceFailure("LLM_TIMEOUT", 504) from None
        except Exception as error:
            status = getattr(error, "status_code", None)
            if status in {400, 422} and attempt == 0:
                plain_json = True
                continue  # Provider may not support structured output; one validated JSON attempt only.
            if status in {401, 403}:
                raise ServiceFailure("LLM_AUTH_FAILED", 502) from None
            if status == 429:
                raise ServiceFailure("LLM_RATE_LIMIT", 429) from None
            if status == 404:
                raise ServiceFailure("LLM_MODEL_NOT_AVAILABLE", 503) from None
            if type(error).__name__ in {"APITimeoutError", "ReadTimeout"}:
                raise ServiceFailure("LLM_TIMEOUT", 504) from None
            if isinstance(error, httpx.TransportError):
                raise ServiceFailure("LLM_CONNECTION_FAILED", 502) from None
            # No raw SDK exception, key, prompt or hidden reasoning is logged or propagated.
            raise ServiceFailure("LLM_REQUEST_FAILED", 502) from None
