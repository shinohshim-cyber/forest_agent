from typing import Protocol

from app.schemas.analysis_schema import PhytoncideInput, PhytoncideResult


class PhytoncideEngine(Protocol):
    def calculate(self, value: PhytoncideInput, registration: dict | None = None) -> PhytoncideResult: ...
