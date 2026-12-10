from datetime import datetime
from decimal import Decimal as D
from pathlib import Path

import yaml

from app.schemas.analysis_schema import VisitInput, VisitResult
from app.schemas.common import KST

POLICY = yaml.safe_load((Path(__file__).resolve().parents[1] / "config/analysis_config.yaml").read_text(encoding="utf-8"))["visit_score"]


class VisitScoreEngine:
    def calculate(self, value: VisitInput) -> VisitResult:
        weights = {k: D(str(v)) for k, v in POLICY["profiles"][value.profile].items()}
        result = VisitResult(policy_version=value.policy_version, profile=value.profile, weights=weights,
                             calculated_at=datetime.now(KST), is_sample=value.is_sample,
                             inputs=value.model_dump(mode="json", by_alias=True))
        if value.safety_status == "UNSAFE":
            result.status, result.reason = "UNSAFE", "CONFIRMED_RISK"
            return result
        if value.policy_version != POLICY["policy_version"]:
            result.reason = "POLICY_VERSION_UNSUPPORTED"
            return result
        items = [value.phytoncide_result, value.weather, value.air_observation, value.air_quality_for_visit]
        for item in items:
            if item is not None and (item.is_sample != value.is_sample or
                                     getattr(item, "forest_id", value.forest_id) != value.forest_id):
                result.reason = "INPUT_MODE_OR_FOREST_MISMATCH"
                return result
        weather, air, phyto = value.weather, value.air_quality_for_visit, value.phytoncide_result
        if weather is not None and weather.valid_at != value.valid_at or air is not None and air.valid_at != value.valid_at:
            result.reason = "VISIT_TIME_MISMATCH"
            return result
        if air is None:
            result.reason = "VISIT_TIME_AIR_QUALITY_MISSING"
            return result
        if not value.is_sample:
            result.reason = "AIR_GRADE_POLICY_NOT_VALIDATED"
            return result
        if value.safety_status != "SAFE_CONFIRMED":
            result.reason = "SAFETY_UNCONFIRMED"
            return result
        if phyto.status != "AVAILABLE" or phyto.score is None or weather is None or weather.rain_probability_pct is None:
            result.reason = "REQUIRED_COMPONENT_MISSING"
            return result
        try:
            same_time = datetime.fromisoformat(phyto.inputs["validAt"].replace("Z", "+00:00")) == value.valid_at
            matching = (phyto.inputs["forestId"] == value.forest_id and phyto.inputs["weatherId"] == weather.id
                        and phyto.inputs["isSample"] == value.is_sample and same_time
                        and phyto.model_version == phyto.inputs["modelVersion"])
        except (KeyError, ValueError, TypeError):
            matching = False
        if not matching:
            result.reason = "PHYTONCIDE_PROVENANCE_MISMATCH"
            return result
        # Sample-only explicit grades. Observed PM values are never converted to a future forecast.
        result.components = {"phytoncide": phyto.score, "rainfall": 100 - weather.rain_probability_pct,
                             "airQuality": D(str(POLICY["air_quality_scores"][air.grade]))}
        result.score = sum(result.components[key if key != "air_quality" else "airQuality"] * weight
                           for key, weight in weights.items())
        result.status = "AVAILABLE"
        result.warnings = ["SAMPLE_VISIT_AIR_GRADE", "NOT_HEALTH_OR_SAFETY_GUARANTEE"]
        return result
