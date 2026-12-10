from datetime import datetime
from typing import Literal

from pydantic import AwareDatetime, Field, StrictBool

from app.schemas.common import ApiModel, Id, Number

Profile = Literal["BALANCED", "PHYTONCIDE", "WEATHER", "AIR_QUALITY"]
Safety = Literal["SAFE_CONFIRMED", "UNSAFE", "UNKNOWN"]


class SpeciesRatios(ApiModel):
    conifer: Number | None = Field(default=None, ge=0, le=1)
    broadleaf: Number | None = Field(default=None, ge=0, le=1)
    mixed: Number | None = Field(default=None, ge=0, le=1)
    unknown: Number | None = Field(default=None, ge=0, le=1)


class PhytoncideInput(ApiModel):
    forest_id: Id
    weather_id: Id | None = None
    valid_at: AwareDatetime
    issued_at: AwareDatetime | None = None
    temperature_c: Number | None = None
    humidity_pct: Number | None = Field(default=None, ge=0, le=100)
    species_ratios: SpeciesRatios | None = None
    species_version: str | None = Field(default=None, max_length=100)
    species_source_url: str | None = Field(default=None, max_length=2000)
    model_version: str = Field(default="research-2021-v1", max_length=100)
    is_sample: StrictBool


class PhytoncideResult(ApiModel):
    id: Id | None = None
    status: Literal["AVAILABLE", "UNAVAILABLE"] = "UNAVAILABLE"
    concentration_ng_sm3: Number | None = Field(default=None, ge=0)
    score: Number | None = Field(default=None, ge=0, le=100)
    model_version: str
    model_status: str = "DRAFT"
    experimental: bool = True
    reason: str | None = None
    seasonal_indices: dict[str, Number] = Field(default_factory=dict)
    warnings: list[str] = Field(default_factory=list)
    inputs: dict = Field(default_factory=dict)
    source_url: str = "https://doi.org/10.5668/JEHS.2021.47.6.548"
    calculated_at: AwareDatetime
    is_sample: StrictBool


class Weather(ApiModel):
    id: Id
    forest_id: Id
    issued_at: AwareDatetime
    valid_at: AwareDatetime
    fetched_at: AwareDatetime
    temperature_c: Number | None = None
    humidity_pct: Number | None = Field(default=None, ge=0, le=100)
    wind_mps: Number | None = Field(default=None, ge=0)
    rain_mm: Number | None = Field(default=None, ge=0)
    rain_probability_pct: Number | None = Field(default=None, ge=0, le=100)
    source: str
    location_code: str
    is_sample: StrictBool


class AirObservation(ApiModel):
    id: Id
    forest_id: Id
    station_name: str
    observed_at: AwareDatetime
    fetched_at: AwareDatetime
    pm10: Number | None = Field(default=None, ge=0)
    pm25: Number | None = Field(default=None, ge=0)
    source: str
    is_sample: StrictBool


class VisitAir(ApiModel):
    forest_id: Id
    valid_at: AwareDatetime
    grade: Literal["good", "moderate", "bad", "very_bad"]
    source: str = Field(min_length=1, max_length=200)
    is_sample: StrictBool


class VisitInput(ApiModel):
    forest_id: Id
    valid_at: AwareDatetime
    phytoncide_result: PhytoncideResult
    weather: Weather | None = None
    air_observation: AirObservation | None = None
    air_quality_for_visit: VisitAir | None = None
    safety_status: Safety = "UNKNOWN"
    profile: Profile = "BALANCED"
    policy_version: str = "visit-v1"
    is_sample: StrictBool


class VisitResult(ApiModel):
    id: Id | None = None
    status: Literal["AVAILABLE", "UNAVAILABLE", "UNSAFE"] = "UNAVAILABLE"
    score: Number | None = Field(default=None, ge=0, le=100)
    policy_version: str
    profile: Profile
    weights: dict[str, Number]
    components: dict[str, Number | None] = Field(default_factory=dict)
    reason: str | None = None
    warnings: list[str] = Field(default_factory=list)
    inputs: dict = Field(default_factory=dict)
    calculated_at: AwareDatetime
    is_sample: StrictBool
