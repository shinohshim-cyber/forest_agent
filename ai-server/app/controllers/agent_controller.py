from fastapi import APIRouter, Request

from app.schemas.agent_schema import AgentInput, ChatDraft
from app.services import agent_service

router = APIRouter(prefix="/internal/ai")


@router.post("/chat", response_model=ChatDraft)
async def chat(value: AgentInput, request: Request):
    return await agent_service.chat(value, request.state.request_id)


@router.post("/recommend", response_model=ChatDraft)
async def recommend(value: AgentInput, request: Request):
    return await agent_service.chat(value, request.state.request_id, True)
