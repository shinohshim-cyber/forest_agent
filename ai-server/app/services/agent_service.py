import asyncio

from pydantic import ValidationError

from app.agents.graph import chat_graph
from app.clients.spring_client import Budget, ServiceFailure, SpringClient
from app.config.settings import get_settings
from app.schemas.agent_schema import AgentInput

GRAPH = chat_graph()


async def chat(value: AgentInput, request_id: str, recommend: bool = False):
    budget = Budget()
    try:
        async with asyncio.timeout(100):
            result = await GRAPH.ainvoke({"value": value, "request_id": request_id, "budget": budget,
                "client": SpringClient(get_settings(), request_id, budget), "force_recommend": recommend},
                config={"callbacks": [], "recursion_limit": 20})
            return result["draft"]
    except TimeoutError:
        raise ServiceFailure("AGENT_DEADLINE_EXCEEDED", 504) from None
    except (ValidationError, TypeError, KeyError):
        raise ServiceFailure("TOOL_RESPONSE_INVALID", 502) from None
