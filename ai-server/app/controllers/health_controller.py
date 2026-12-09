from fastapi import APIRouter, Depends

from app.config.settings import Settings, get_settings
from app.schemas.health_schema import HealthResponse
from app.services.health_service import get_health

router = APIRouter()


@router.get("/health", response_model=HealthResponse)
def health(settings: Settings = Depends(get_settings)) -> HealthResponse:
    return get_health(settings)
