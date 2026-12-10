from app.clients.spring_client import Budget, SpringClient
from app.config.settings import get_settings
from app.engines.factory import get_engine
from app.engines.visit_score import VisitScoreEngine
from app.schemas.analysis_schema import PhytoncideInput, VisitInput


async def phytoncide(value: PhytoncideInput, request_id: str):
    registration = None
    if not value.is_sample:
        registration = await SpringClient(get_settings(), request_id, Budget(30)).get("model", False)
    return get_engine().calculate(value, registration)


def visit_score(value: VisitInput):
    return VisitScoreEngine().calculate(value)
