from urllib.parse import urlsplit

from app.clients.spring_client import ServiceFailure
from app.config.settings import Settings


def create_model(settings: Settings):
    if settings.llm_provider == "groq" and settings.groq_api_key.get_secret_value() and settings.groq_model:
        from langchain_groq import ChatGroq
        return ChatGroq(model=settings.groq_model, api_key=settings.groq_api_key,
                        temperature=0.1, max_retries=0, timeout=20, max_tokens=1200)
    if settings.llm_provider == "ollama" and settings.ollama_model and settings.ollama_base_url:
        from langchain_ollama import ChatOllama
        parsed = urlsplit(settings.ollama_base_url)
        if parsed.scheme != "http" or parsed.hostname not in {"127.0.0.1", "localhost", "::1"} or parsed.username or parsed.query or parsed.fragment or parsed.path not in {"", "/"}:
            raise ServiceFailure("OLLAMA_BASE_URL_NOT_ALLOWED", 503)
        return ChatOllama(model=settings.ollama_model, base_url=settings.ollama_base_url,
                          temperature=0.1, reasoning=False, num_predict=384, client_kwargs={"timeout": 40})
    raise ServiceFailure("LLM_NOT_CONFIGURED", 503)
