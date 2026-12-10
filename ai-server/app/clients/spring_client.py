import asyncio
import time
from urllib.parse import urlsplit

import httpx

from app.config.settings import Settings


class ServiceFailure(Exception):
    def __init__(self, code: str, status: int = 502):
        self.code, self.status = code, status


class Budget:
    def __init__(self, seconds: float = 100):
        self.deadline = time.monotonic() + seconds
        self.calls = 0
        self.summary = []

    def remaining(self):
        left = self.deadline - time.monotonic()
        if left <= 0:
            raise ServiceFailure("AGENT_DEADLINE_EXCEEDED", 504)
        return left

    def use(self, name):
        if self.calls >= 12:
            raise ServiceFailure("TOOL_CALL_LIMIT", 429)
        self.remaining()
        self.calls += 1
        self.summary.append(name)


class SpringClient:
    def __init__(self, settings: Settings, request_id: str, budget: Budget):
        self.settings, self.request_id, self.budget = settings, request_id, budget

    async def get(self, kind: str, sample: bool, forest_id: str | None = None, **params):
        paths = {"forests": "/internal/forests", "detail": f"/internal/forests/{forest_id}",
                 "weather": "/internal/weather", "air": "/internal/air-quality",
                 "model": "/internal/phytoncide-models/research-2021-v1"}
        if kind not in paths or kind == "detail" and (not forest_id or not forest_id.isdecimal()):
            raise ServiceFailure("TOOL_NOT_ALLOWED", 422)
        base = self.settings.spring_api_base_url
        parsed = urlsplit(base)
        if parsed.scheme != "http" or parsed.hostname not in {"127.0.0.1", "localhost", "::1"} or parsed.path not in {"", "/"} or parsed.username or parsed.query or parsed.fragment:
            raise ServiceFailure("SPRING_BASE_URL_NOT_ALLOWED", 503)
        query = dict(params)
        if kind != "model":
            query["isSample"] = str(sample).lower()
        if kind in {"weather", "air"}:
            query["forestId"] = forest_id
        # Environment collection can legitimately take up to the Spring shared 20s budget.
        per_call = 22 if kind in {"weather", "air"} else 5
        for attempt in range(2):
            self.budget.use(kind)
            try:
                timeout = min(per_call, self.budget.remaining())
                async with asyncio.timeout(timeout):
                    async with httpx.AsyncClient(base_url=base, timeout=timeout, follow_redirects=False, trust_env=False) as client:
                        response = await client.get(paths[kind], params=query, headers={
                            "X-Internal-Token": self.settings.internal_api_token.get_secret_value(),
                            "X-Request-Id": self.request_id})
                if response.status_code == 429:
                    raise ServiceFailure("UPSTREAM_RATE_LIMIT", 429)
                if response.status_code == 503:
                    raise ServiceFailure("SPRING_FEATURE_UNAVAILABLE", 503)
                if response.status_code >= 500 and attempt == 0:
                    continue
                if response.status_code != 200:
                    raise ServiceFailure("SPRING_READ_FAILED", 502)
                return response.json()
            except (httpx.TimeoutException, TimeoutError):
                if attempt == 1:
                    raise ServiceFailure("SPRING_READ_TIMEOUT", 504) from None
            except httpx.TransportError:
                if attempt == 1:
                    raise ServiceFailure("SPRING_UNAVAILABLE", 502) from None
            except ValueError:
                raise ServiceFailure("SPRING_RESPONSE_INVALID", 502) from None
