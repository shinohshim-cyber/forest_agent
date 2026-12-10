from fastapi import APIRouter

from app.schemas.plan_schema import Evaluation, EvaluationInput, ReplanInput, ReplanResult
from app.services.plan_service import EVALUATE, REPLAN

router = APIRouter(prefix="/internal/plans")


@router.post("/evaluate", response_model=Evaluation)
async def evaluate(value: EvaluationInput):
    return (await EVALUATE.ainvoke({"value": value}, config={"callbacks": []}))["result"]


@router.post("/replan", response_model=ReplanResult)
async def replan(value: ReplanInput):
    return (await REPLAN.ainvoke({"value": value}, config={"callbacks": []}))["result"]
