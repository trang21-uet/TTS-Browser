"""Run with: uv run python -m voice_gateway"""

from __future__ import annotations

import logging
import os

import uvicorn

from .app import create_app


def main() -> None:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")
    # Loopback by default; expose to the phone through a cloudflared tunnel, not by binding 0.0.0.0.
    host = os.environ.get("HOST", "127.0.0.1")
    port = int(os.environ.get("PORT", "8100"))
    uvicorn.run(create_app(), host=host, port=port, workers=1, log_level="info")


if __name__ == "__main__":
    main()
