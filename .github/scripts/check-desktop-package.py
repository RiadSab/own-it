"""Check the installed desktop launcher and its stdio MCP tools on a disposable wheel."""

import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import threading
import time


def call(process, message):
    process.stdin.write(json.dumps({"jsonrpc": "2.0", **message}) + "\n")
    process.stdin.flush()
    if "id" in message:
        for line in process.stdout:
            reply = json.loads(line)
            if reply.get("id") == message["id"]:
                return reply["result"]
        raise RuntimeError("Packaged server closed before responding")


def check(launcher, folder):
    env = dict(os.environ, OWN_IT_DATA_DIR=folder)
    launch_log = Path(folder, "startup.log")
    with launch_log.open("wb") as log:
        app = subprocess.Popen([launcher], env=env, stdout=log, stderr=subprocess.STDOUT)
        try:
            time.sleep(8)
            output = launch_log.read_text(encoding="utf-8", errors="replace")
            if app.poll() is not None or not Path(folder, "own-it.db").is_file():
                raise RuntimeError(f"Packaged app failed to start and open its database:\n{output}")
            if "Error was captured in composition" in output or "Exception in thread" in output:
                raise RuntimeError(f"Packaged app reported an exception during startup:\n{output}")
        finally:
            if app.poll() is None:
                app.terminate()
            app.wait(timeout=20)

    with subprocess.Popen([launcher, "--mcp"], stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                          text=True, encoding="utf-8", env=env) as server:
        timeout = threading.Timer(40, server.kill)
        timeout.start()
        try:
            call(server, {"id": 1, "method": "initialize", "params": {
                "protocolVersion": "2025-06-18", "capabilities": {},
                "clientInfo": {"name": "release-check", "version": "1"}}})
            call(server, {"method": "notifications/initialized"})
            tools = call(server, {"id": 2, "method": "tools/list", "params": {}})
            expected = {"remember", "asked_before", "due_today", "record_answer", "suggest_chapter"}
            if {tool["name"] for tool in tools["tools"]} != expected:
                raise RuntimeError("Unexpected wheel tools")
            result = call(server, {"id": 3, "method": "tools/call", "params": {
                "name": "remember", "arguments": {"topic": "SQL", "question": "What does COUNT(*) count?",
                                                  "answer": "The number of rows."}}})
            if not result["content"][0]["text"].startswith("Saved card "):
                raise RuntimeError("The packaged server could not save a card")
            server.stdin.close()
            if server.wait(timeout=10):
                raise RuntimeError("The packaged server failed at shutdown")
        finally:
            timeout.cancel()
            if server.poll() is None:
                server.kill()


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(prefix="own-it-package-") as folder:
        check(str(Path(sys.argv[1]).resolve(strict=True)), folder)
