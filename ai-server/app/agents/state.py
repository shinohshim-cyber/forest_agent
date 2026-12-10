from typing import TypedDict

from app.clients.spring_client import Budget, SpringClient
from app.schemas.agent_schema import AgentInput, ChatDraft, Conditions, Intent


class AgentState(TypedDict, total=False):
    value: AgentInput
    budget: Budget
    client: SpringClient
    request_id: str
    force_recommend: bool
    intent: Intent
    conditions: Conditions
    missing: list[str]
    evidence: list[dict]
    recommendations: list[dict]
    warnings: list[str]
    status: str
    answer: str
    draft: ChatDraft
