import asyncio
import json
import httpx

from pydantic import ValidationError

from app.agents.prompts.intent_prompt import INTENT_PROMPT
from app.clients.spring_client import Budget, ServiceFailure
from app.config.settings import get_settings
from app.llm.factory import create_model
from app.schemas.agent_schema import AgentInput, Intent


async def extract_intent(value: AgentInput, budget: Budget) -> Intent:
    model = create_model(get_settings())
    payload = {"message": value.message, "now": value.now.isoformat(),
               "conditions": value.conditions.model_dump(mode="json", by_alias=True, exclude_none=True, exclude_defaults=True)}
    if value.history:
        payload["history"] = [row.model_dump(by_alias=True) for row in value.history]
    messages = [("system", INTENT_PROMPT), ("human", json.dumps(payload, ensure_ascii=False))]
    for attempt in range(2):
        try:
            async with asyncio.timeout(min(45, budget.remaining())):
                if attempt == 0:
                    parsed = await model.with_structured_output(Intent).ainvoke(messages, config={"callbacks": []})
                    return Intent.model_validate(parsed)
                repaired = await model.ainvoke(messages + [("system", "Return valid JSON only matching this schema: "
                                                            + json.dumps(Intent.model_json_schema()))], config={"callbacks": []})
                if not isinstance(repaired.content, str):
                    raise ValueError("Text JSON required")
                return Intent.model_validate_json(repaired.content)
        except (ValidationError, ValueError, NotImplementedError):
            if attempt == 1:
                raise ServiceFailure("LLM_OUTPUT_INVALID", 502) from None
        except (TimeoutError, asyncio.TimeoutError, httpx.TimeoutException):
            raise ServiceFailure("LLM_TIMEOUT", 504) from None
        except Exception as error:
            status = getattr(error, "status_code", None)
            if status in {400, 422} and attempt == 0:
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
