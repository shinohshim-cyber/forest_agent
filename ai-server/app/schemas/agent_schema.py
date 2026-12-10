from datetime import date
from typing import Literal

from pydantic import AwareDatetime, Field, StrictBool, model_validator
from pydantic.alias_generators import to_camel

from app.schemas.analysis_schema import Profile
from app.schemas.common import ApiModel, Id


class Conditions(ApiModel):
    departure_area: str | None = Field(default=None, max_length=100)
    start_date: date | None = None
    end_date: date | None = None
    transport_type: Literal["CAR", "PUBLIC_TRANSPORT", "WALK"] | None = None
    max_travel_minutes: int | None = Field(default=None, gt=0, le=1440)
    preferred_time: str | None = Field(default=None, max_length=100)
    avoid_rain: bool | None = None
    profile: Profile = "BALANCED"


IntentName = Literal["RECOMMEND_FOREST", "SEARCH_FOREST", "CHECK_WEATHER", "CHECK_PHYTONCIDE",
                     "COMPARE_FORESTS", "CREATE_PLAN", "UPDATE_PLAN", "CANCEL_PLAN", "GENERAL_CHAT"]
ConditionKey = Literal["departureArea", "startDate", "endDate", "transportType", "maxTravelMinutes", "preferredTime", "avoidRain", "profile"]


class IntentOutput(ApiModel):
    """Compact provider schema. Full Conditions validation remains mandatory after extraction."""
    intent: IntentName
    conditions: dict[str, str | int | bool | None] = Field(max_length=8, description="Only current explicit changes; otherwise {}.")
    explicit_fields: list[ConditionKey] = Field(max_length=8)
    missing_fields: list[str] = Field(default_factory=list, max_length=10)
    forest_query: str | None = Field(default=None, max_length=100)


class Intent(ApiModel):
    intent: IntentName
    conditions: Conditions = Field(description="Only fields explicitly changed in current message; {} for no change.")
    explicit_fields: list[ConditionKey] = Field(
        max_length=10, description="Required list of camelCase keys changed now, e.g. ['departureArea']. Empty only for no changes.")
    missing_fields: list[str] = Field(default_factory=list, max_length=10)
    forest_query: str = Field(default="", max_length=100)

    @model_validator(mode="after")
    def consistent_changes(self):
        supplied = self.conditions.model_fields_set
        aliases = {name: field.alias or to_camel(name)
                   for name, field in Conditions.model_fields.items()}
        for key in self.explicit_fields:
            if key not in {aliases[name] for name in supplied}:
                raise ValueError("Changed condition must have a supplied value")
        defaults = Conditions()
        for name in supplied:
            if aliases[name] not in self.explicit_fields and getattr(self.conditions, name) != getattr(defaults, name):
                raise ValueError("Nondefault conditions must be explicit changes")
        return self


class HistoryMessage(ApiModel):
    role: Literal["USER", "ASSISTANT"]
    content: str = Field(max_length=6000)


class AgentInput(ApiModel):
    message: str = Field(min_length=1, max_length=2000)
    history: list[HistoryMessage] = Field(default_factory=list, max_length=10)
    conditions: Conditions = Field(default_factory=Conditions)
    now: AwareDatetime
    session_id: Id | None = None
    is_sample: StrictBool


class ChatDraft(ApiModel):
    session_id: Id | None = None
    message_id: Id | None = None
    request_id: str
    intent: str
    conditions: Conditions
    answer: str
    status: Literal["ANSWERED", "CLARIFICATION", "NO_MATCH", "PARTIAL"]
    missing_fields: list[str] = Field(default_factory=list)
    recommendations: list[dict] = Field(default_factory=list, max_length=3)
    evidence: list[dict] = Field(default_factory=list)
    warnings: list[str] = Field(default_factory=list)
    tool_summary: list[str] = Field(default_factory=list, max_length=12)
    provider: Literal["groq", "ollama"] | None = None
    model: str | None = Field(default=None, max_length=200)


class ForestSummary(ApiModel):
    id: Id
    name: str = Field(max_length=300)
    address: str | None
    latitude: float
    longitude: float
    operating_info: dict | None
    source_url: str
    source_updated_at: AwareDatetime | None
    is_sample: StrictBool


class ForestPage(ApiModel):
    items: list[ForestSummary] = Field(max_length=10)
    page: int
    size: int
    total: int


class ForestDetail(ForestSummary):
    species_version: str | None
    species_ratios: dict
    analysis_radius_m: int | None
    species_source_url: str | None
