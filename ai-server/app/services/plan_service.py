from typing import TypedDict
from datetime import datetime

from langgraph.graph import END, START, StateGraph

from app.schemas.plan_schema import Evaluation, EvaluationInput, ReplanInput, ReplanResult
from app.schemas.common import KST


class PlanState(TypedDict, total=False):
    value: EvaluationInput | ReplanInput
    result: Evaluation | ReplanResult


def evaluate_node(state: PlanState):
    value = state["value"]
    analysis = value.analysis
    status, reason, required = "UNKNOWN", "COMPARABLE_INPUTS_MISSING", False
    if analysis.safety_status == "UNSAFE":
        status, reason, required = "UNSAFE", "CONFIRMED_RISK", True
    elif analysis.mandatory_conditions_status == "VIOLATED":
        status, reason, required = "DEGRADED", "MANDATORY_CONDITION_VIOLATED", True
    elif (analysis.valid_at != value.plan.start_at or value.plan.end_at <= value.plan.start_at
          or analysis.safety_status != "SAFE_CONFIRMED" or analysis.mandatory_conditions_status != "CONFIRMED"):
        reason = "TIME_OR_CONDITIONS_UNCONFIRMED"
    elif value.baseline and value.baseline.visit_score and analysis.visit_score:
        old, new = value.baseline.visit_score, analysis.visit_score
        if (old.status == new.status == "AVAILABLE" and old.policy_version == new.policy_version
                and old.profile == new.profile and old.weights == new.weights
                and old.is_sample == new.is_sample == value.plan.is_sample
                and value.baseline.valid_at == analysis.valid_at):
            reason = "REPLAN_THRESHOLDS_NOT_APPROVED"
    return {"result": Evaluation(status=status, reason=reason, environment_version=value.environment_version,
                                  requires_replan=required)}


def replan_node(state: PlanState):
    value = state["value"]
    # Score-based improvement thresholds remain inactive pending explicit policy approval.
    candidates = sorted(value.candidates, key=lambda c: (c.forest_id != value.plan.forest_id, c.start_at, int(c.forest_id)))
    if value.evaluation.status not in {"UNSAFE", "DEGRADED"} or not value.evaluation.requires_replan:
        return {"result": ReplanResult(status="UNAVAILABLE", reason="REPLAN_NOT_JUSTIFIED")}
    for item in candidates:
        if (item.is_sample == value.plan.is_sample and item.end_at > item.start_at and item.start_at > datetime.now(KST)
                and item.analysis.valid_at == item.start_at
                and item.analysis.safety_status == "SAFE_CONFIRMED"
                and item.analysis.mandatory_conditions_status == "CONFIRMED"):
            return {"result": ReplanResult(status="PROPOSED", reason="CONDITIONAL_RISK_OR_CONSTRAINT_RESOLUTION_REQUIRES_REVALIDATION",
                                           candidate=item)}
    return {"result": ReplanResult(status="NO_ALTERNATIVE", reason="NO_VERIFIED_ALTERNATIVE_KEEP_EXISTING_PLAN")}


def build_graph(node):
    graph = StateGraph(PlanState)
    graph.add_node("evaluate" if node is evaluate_node else "replan", node)
    name = "evaluate" if node is evaluate_node else "replan"
    graph.add_edge(START, name)
    graph.add_edge(name, END)
    return graph.compile()


EVALUATE = build_graph(evaluate_node)
REPLAN = build_graph(replan_node)
