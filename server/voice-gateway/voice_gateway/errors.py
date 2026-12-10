"""One error type for the whole gateway, rendered as {"code", "message"}."""

from __future__ import annotations

from fastapi import Request
from fastapi.responses import JSONResponse


class GatewayError(Exception):
    """An error whose message is safe to show to the client (no paths, no stack traces)."""

    def __init__(self, status: int, code: str, message: str, headers: dict | None = None):
        super().__init__(message)
        self.status = status
        self.code = code
        self.message = message
        self.headers = headers


def error_response(status: int, code: str, message: str, headers: dict | None = None) -> JSONResponse:
    return JSONResponse({"code": code, "message": message}, status_code=status, headers=headers)


async def gateway_error_handler(_req: Request, exc: GatewayError) -> JSONResponse:
    return error_response(exc.status, exc.code, exc.message, exc.headers)
