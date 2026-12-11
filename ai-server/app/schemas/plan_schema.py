from typing import Literal

from pydantic import AwareDatetime, Field, StrictBool, model_validator
from datetime import timedelta, datetime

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

    @model_validator(mode="after")
    def period(self):
        if not timedelta(0) < self.end_at - self.start_at <= timedelta(hours=72):
            raise ValueError("Invalid plan period")
        return self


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

    @model_validator(mode="after")
    def references(self):
        for snapshot in (self.analysis, self.baseline):
            if snapshot is None:
                continue
            validate_snapshot(snapshot, self.plan.forest_id, self.plan.start_at, self.plan.is_sample)
            if snapshot.visit_score and snapshot.visit_score.profile != self.plan.preferences.get("profile", "BALANCED"):
                raise ValueError("Evaluation profile mismatch")
        return self


def validate_snapshot(snapshot, forest_id, at, sample):
    if snapshot.valid_at != at:
        raise ValueError("Evaluation target time mismatch")
    score = snapshot.visit_score
    if score is not None:
        if (score.status == "AVAILABLE") != (score.score is not None):
            raise ValueError("Evaluation score status mismatch")
        if score.is_sample != sample or score.inputs.get("forestId") != forest_id:
            raise ValueError("Evaluation score reference mismatch")
        try:
            target = datetime.fromisoformat(score.inputs.get("validAt", ""))
        except (TypeError, ValueError):
            raise ValueError("Evaluation score time missing")
        if target.tzinfo is None or target != at:
            raise ValueError("Evaluation score time mismatch")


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

    @model_validator(mode="after")
    def references(self):
        if not timedelta(0) < self.end_at - self.start_at <= timedelta(hours=72):
            raise ValueError("Invalid candidate period")
        validate_snapshot(self.analysis, self.forest_id, self.start_at, self.is_sample)
        return self


class ReplanInput(ApiModel):
    plan: PlanSnapshot
    evaluation: Evaluation
    candidates: list[ReplanCandidate] = Field(default_factory=list, max_length=10)

    @model_validator(mode="after")
    def modes(self):
        if any(candidate.is_sample != self.plan.is_sample for candidate in self.candidates):
            raise ValueError("Candidate mode mismatch")
        return self


class ReplanResult(ApiModel):
    status: Literal["PROPOSED", "NO_ALTERNATIVE", "UNAVAILABLE"]
    reason: str
    candidate: ReplanCandidate | None = None
    changes_applied: bool = False
