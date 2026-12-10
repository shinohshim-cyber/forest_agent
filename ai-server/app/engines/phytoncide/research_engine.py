from datetime import datetime
from decimal import Decimal as D, localcontext

from app.engines.phytoncide.coefficients import CONFIGURATION, MODEL_VERSION, same_configuration
from app.schemas.analysis_schema import PhytoncideInput, PhytoncideResult
from app.schemas.common import KST


class ResearchEngine:
    def calculate(self, value: PhytoncideInput, registration: dict | None = None) -> PhytoncideResult:
        result = PhytoncideResult(model_version=value.model_version, is_sample=value.is_sample,
                                  calculated_at=datetime.now(KST), inputs=value.model_dump(mode="json", by_alias=True))
        result.inputs["decimalInputs"] = {
            "temperatureC": None if value.temperature_c is None else str(value.temperature_c),
            "humidityPct": None if value.humidity_pct is None else str(value.humidity_pct),
            "speciesRatios": None if value.species_ratios is None else {
                name: None if number is None else str(number) for name, number in value.species_ratios.model_dump().items()},
        }
        if value.model_version != MODEL_VERSION:
            result.reason = "MODEL_VERSION_UNSUPPORTED"
            return result
        if registration is not None:
            result.model_status = registration.get("status", "UNKNOWN")
            try:
                matches = registration.get("modelVersion") == MODEL_VERSION and same_configuration(registration.get("configuration"))
            except (ValueError, TypeError, ArithmeticError):
                matches = False
            if not matches:
                result.reason = "MODEL_CONFIGURATION_MISMATCH"
                return result
        if not value.is_sample:
            # This version remains unvalidated for operations, including an externally changed registry status.
            result.reason = "MODEL_DRAFT_NOT_OPERATIONAL" if result.model_status == "DRAFT" else "MODEL_RANGE_NOT_VALIDATED"
            return result
        if result.model_status not in {"DRAFT", "APPROVED"}:
            result.reason = "MODEL_NOT_USABLE"
            return result
        ratios = value.species_ratios
        if (not value.weather_id or not value.species_version or ratios is None
                or value.temperature_c is None or value.humidity_pct is None
                or any(v is None for v in ratios.model_dump().values())):
            result.reason = "REQUIRED_INPUT_MISSING"
            return result
        if ratios.mixed != 0 or ratios.unknown != 0 or abs(ratios.conifer + ratios.broadleaf - 1) > D("0.000001"):
            result.reason = "SPECIES_COVERAGE_UNSUPPORTED"
            return result
        if value.issued_at is not None and value.issued_at > value.valid_at:
            result.reason = "WEATHER_TIME_MISMATCH"
            return result
        month = value.valid_at.astimezone(KST).month
        result.seasonal_indices = {key: CONFIGURATION[key]["si"][month - 1] for key in ("conifer", "broadleaf")}
        with localcontext() as context:
            context.prec = 36
            concentrations = {}
            for key in ("conifer", "broadleaf"):
                row = CONFIGURATION[key]
                concentrations[key] = (D(0) if value.temperature_c <= D("-4") else
                                       (row["temperature"] * value.temperature_c + row["intercept"]
                                        + row["humidity"] * value.humidity_pct) * result.seasonal_indices[key])
            if any(concentrations[key] < 0 and getattr(ratios, key) > 0 for key in concentrations):
                result.reason = "NEGATIVE_MODEL_ESTIMATE"
                return result
            concentration = ratios.conifer * concentrations["conifer"] + ratios.broadleaf * concentrations["broadleaf"]
            result.concentration_ng_sm3 = concentration
            result.score = 100 * min(concentration / D("1500"), D(1))
        result.status = "AVAILABLE"
        result.warnings = ["SAMPLE_EXPERIMENTAL_ESTIMATE", "PROVISIONAL_NORMALIZATION_NOT_HEALTH_STANDARD"]
        if value.temperature_c <= -4:
            result.warnings.append("MODEL_NONDETECTION_ASSUMPTION_NOT_MEASURED_ZERO")
        if concentration >= 1500:
            result.warnings.append("INDEX_SATURATED")
        result.inputs.update({"rawConcentrationNgSm3": str(concentration), "referenceNgSm3": 1500,
                              "monthKst": month, "seasonalIndices": {k: str(v) for k, v in result.seasonal_indices.items()}})
        return result
