from app.engines.base import PhytoncideEngine
from app.engines.phytoncide.research_engine import ResearchEngine


def get_engine() -> PhytoncideEngine:
    return ResearchEngine()
