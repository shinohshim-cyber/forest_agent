from fastapi import APIRouter, Request

from app.schemas.analysis_schema import PhytoncideInput, PhytoncideResult, VisitInput, VisitResult
from app.services import analysis_service

router = APIRouter(prefix="/internal/analysis")


@router.post("/phytoncide", response_model=PhytoncideResult)
async def phytoncide(value: PhytoncideInput, request: Request):
    return await analysis_service.phytoncide(value, request.state.request_id)


@router.post("/visit-score", response_model=VisitResult)
def visit_score(value: VisitInput):
    return analysis_service.visit_score(value)
