from functools import lru_cache
from typing import Literal

from pydantic import SecretStr, field_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=None, extra="ignore", hide_input_in_errors=True)

    internal_api_token: SecretStr
    llm_provider: Literal["groq", "ollama"] | None = None
    groq_api_key: SecretStr = SecretStr("")
    groq_model: str = ""
    ollama_base_url: str = ""
    ollama_model: str = ""
    spring_api_base_url: str = "http://127.0.0.1:8080"

    @field_validator("internal_api_token")
    @classmethod
    def require_token(cls, value: SecretStr) -> SecretStr:
        if not value.get_secret_value().strip():
            raise ValueError("INTERNAL_API_TOKEN must be configured")
        return value


@lru_cache
def get_settings() -> Settings:
    return Settings()
