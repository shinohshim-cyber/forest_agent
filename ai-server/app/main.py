import os
import secrets
from contextlib import asynccontextmanager
from uuid import UUID, uuid4

# This personal-demo service never exports prompts, tool data or hidden reasoning to tracing services.
os.environ["LANGSMITH_TRACING"] = "false"
os.environ["LANGCHAIN_TRACING_V2"] = "false"

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException

from app.config.settings import get_settings
from app.controllers.health_controller import router
from app.controllers.analysis_controller import router as analysis_router
from app.controllers.agent_controller import router as agent_router
from app.controllers.plan_controller import router as plan_router
from app.clients.spring_client import ServiceFailure


@asynccontextmanager
async def lifespan(app: FastAPI):
    get_settings()
    yield


app = FastAPI(title="Forest Agent Internal AI", docs_url=None, redoc_url=None,
              openapi_url=None, lifespan=lifespan)


def error_body(code: str, message: str, request_id: str) -> dict:
    return {"code": code, "message": message, "requestId": request_id, "details": None}


@app.middleware("http")
async def request_context(request: Request, call_next):
    supplied_id = request.headers.get("X-Request-Id", "")
    try:
        request_id = str(UUID(supplied_id))
    except ValueError:
        request_id = str(uuid4())
    request.state.request_id = request_id
    path = request.url.path
    if path == "/internal" or path.startswith("/internal/"):
        expected = get_settings().internal_api_token.get_secret_value().encode()
        supplied = request.headers.get("X-Internal-Token", "").encode()
        if not secrets.compare_digest(expected, supplied):
            return JSONResponse(
                error_body("UNAUTHORIZED", "내부 API 인증이 필요합니다.", request_id),
                status_code=401, headers={"X-Request-Id": request_id},
            )
    try:
        response = await call_next(request)
    except Exception:
        response = JSONResponse(
            error_body("INTERNAL_ERROR", "요청을 처리할 수 없습니다.", request_id),
            status_code=500,
        )
    response.headers["X-Request-Id"] = request_id
    return response


@app.exception_handler(HTTPException)
async def http_error(request: Request, error: HTTPException):
    code = "NOT_FOUND" if error.status_code == 404 else "HTTP_ERROR"
    return JSONResponse(
        error_body(code, "요청한 API를 사용할 수 없습니다.", request.state.request_id),
        status_code=error.status_code,
    )


@app.exception_handler(RequestValidationError)
async def validation_error(request: Request, error: RequestValidationError):
    return JSONResponse(
        error_body("VALIDATION_ERROR", "요청 형식을 확인해주세요.", request.state.request_id),
        status_code=422,
    )


@app.exception_handler(ServiceFailure)
async def service_error(request: Request, error: ServiceFailure):
    return JSONResponse(error_body(error.code, "연동 또는 실행 조건을 확인해주세요.", request.state.request_id),
                        status_code=error.status)


app.include_router(router)
app.include_router(analysis_router)
app.include_router(agent_router)
app.include_router(plan_router)
