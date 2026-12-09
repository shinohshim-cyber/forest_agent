from app.config.settings import Settings
from app.schemas.health_schema import HealthResponse


def get_health(settings: Settings) -> HealthResponse:
    configured = False
    if settings.llm_provider == "groq":
        configured = bool(settings.groq_api_key.get_secret_value().strip() and settings.groq_model.strip())
    elif settings.llm_provider == "ollama":
        configured = bool(settings.ollama_base_url.strip() and settings.ollama_model.strip())
    return HealthResponse(providerConfigured=configured)
