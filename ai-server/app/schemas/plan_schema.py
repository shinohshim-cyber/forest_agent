from typing import Literal

from pydantic import AwareDatetime, Field, StrictBool

from app.schemas.analysis_schema import Safety, VisitResult
from app.schemas.common import ApiModel, Id


class PlanSnapshot(ApiModel):
    id: Id
    forest_id: Id
    start_at: AwareDatetime
    end_at: AwareDatetime
    version: str = Field(pattern=r"^(0|[1-9][0-9]{0,18})$")
    preferences: dict = Field(default_factory=dict)
    is_sample: StrictBool


class EvaluationSnapshot(ApiModel):
    valid_at: AwareDatetime
    safety_status: Safety
    mandatory_conditions_status: Literal["CONFIRMED", "VIOLATED", "UNKNOWN"]
    visit_score: VisitResult | None = None


class EvaluationInput(ApiModel):
    plan: PlanSnapshot
    analysis: EvaluationSnapshot
    baseline: EvaluationSnapshot | None = None
    environment_version: str = Field(min_length=1, max_length=128)


class Evaluation(ApiModel):
    status: Literal["STABLE", "DEGRADED", "UNSAFE", "UNKNOWN"]
    reason: str
    environment_version: str
    requires_replan: bool


class ReplanCandidate(ApiModel):
    forest_id: Id
    start_at: AwareDatetime
    end_at: AwareDatetime
    analysis: EvaluationSnapshot
    is_sample: StrictBool


class ReplanInput(ApiModel):
    plan: PlanSnapshot
    evaluation: Evaluation
    candidates: list[ReplanCandidate] = Field(default_factory=list, max_length=10)


class ReplanResult(ApiModel):
    status: Literal["PROPOSED", "NO_ALTERNATIVE", "UNAVAILABLE"]
    reason: str
    candidate: ReplanCandidate | None = None
    changes_applied: bool = False
