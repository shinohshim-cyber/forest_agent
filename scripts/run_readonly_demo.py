"""Manual local read-only demo supervisor. No direct database or supplier HTTP access."""
import argparse
from datetime import datetime, timedelta, timezone
import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import shutil
import socket
import subprocess
import threading
import time
from urllib.error import HTTPError
from urllib.request import ProxyHandler, Request, build_opener
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parent.parent
PORTS = (18081, 18083, 5173)
KST = timezone(timedelta(hours=9))
OPENER = build_opener(ProxyHandler({}))


def get(port, path, token=None):
    headers = {"X-Internal-Token": token} if token else {}
    try:
        with OPENER.open(Request(f"http://127.0.0.1:{port}{path}", headers=headers), timeout=3) as reply:
            return reply.status, json.load(reply)
    except HTTPError as error:
        return error.code, {}


def available(port):
    with socket.socket() as listener:
        if hasattr(socket, "SO_EXCLUSIVEADDRUSE"):
            listener.setsockopt(socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1)
        try:
            listener.bind(("127.0.0.1", port))
            return True
        except OSError:
            return False


def disabled(status):
    trial = status.get("trial", {})
    return (status.get("enabled") is False and status.get("executionAllowed") is False
            and status.get("timerRegistered") is False and trial.get("state") == "DISABLED"
            and all(trial.get(key) == 0 for key in ("cyclesStarted", "httpAttempts",
                    "snapshotRowsReserved", "analysisRowsReserved", "logRowsReserved")))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--start", action="store_true")
    parser.add_argument("--env-file", default=".env")
    parser.add_argument("--ssl-mode", choices=("require", "verify-ca", "verify-full", "disable"), default="require")
    parser.add_argument("--duration-seconds", type=int, default=0)
    args = parser.parse_args()
    if not 0 <= args.duration_seconds <= 1800:
        parser.error("duration must be 0..1800")
    if not args.start:
        print(json.dumps({"status": "NOT_STARTED", "reason": "EXPLICIT_START_REQUIRED", "ports": PORTS}))
        return 0

    report = {"startedAt": datetime.now(KST).isoformat(), "status": "STOPPED", "services": [],
              "auth": [], "monitoringEnabled": False, "supplierCredentialsPassed": False,
              "llmInvoked": False, "cleanup": []}
    processes, logs, threads = [], [], []
    parent = dict(os.environ)
    protected = {name: hashlib.sha256((ROOT / name).read_bytes()).hexdigest() for name in
                 (".env", ".editorconfig", ".gitignore", "ai-server/app/config/analysis_config.yaml")
                 if (ROOT / name).exists()}
    token = secrets.token_urlsafe(40)
    creation = subprocess.CREATE_NO_WINDOW if os.name == "nt" else 0
    try:
        if not all(available(port) for port in PORTS):
            raise RuntimeError("PORT_ALREADY_IN_USE")
        values = {}
        env_path = Path(args.env_file)
        if not env_path.is_absolute():
            env_path = ROOT / env_path
        for line in env_path.read_text(encoding="utf-8-sig").splitlines():
            if not line.strip() or line.lstrip().startswith("#"):
                continue
            match = re.fullmatch(r"(?:export\s+)?([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)", line)
            if not match:
                raise RuntimeError("ENV_SYNTAX_REJECTED")
            value = match[2].strip()
            if len(value) > 1 and value[0] == value[-1] and value[0] in "\"'":
                value = value[1:-1]
            values[match[1]] = value
        if tuple(values.get(key) for key in ("DB_HOST", "DB_PORT", "DB_NAME")) != (
                "svc.sel3.cloudtype.app", "31579", "forest_agent"):
            raise RuntimeError("TARGET_REJECTED")
        allowed = {name.casefold() for name in ("SystemRoot", "SystemDrive", "WINDIR", "PATH", "PATHEXT",
                   "TEMP", "TMP", "USERPROFILE", "APPDATA", "LOCALAPPDATA", "PROGRAMDATA", "COMSPEC", "JAVA_HOME")}
        base = {key: value for key, value in parent.items() if key.casefold() in allowed}
        common = dict(base, INTERNAL_API_TOKEN=token, FOREST_MONITOR_ENABLED="false",
                      FOREST_MONITOR_PROPOSALS_ENABLED="false", FOREST_REPLAN_DEMO_ENABLED="false")
        spring = dict(common, SPRING_PROFILES_ACTIVE="db", SERVER_PORT="18081",
                      AI_SERVER_URL="http://127.0.0.1:18083", DB_SSL_MODE=args.ssl_mode)
        for name in ("DB_HOST", "DB_PORT", "DB_NAME", "DB_USERNAME", "DB_PASSWORD", "DB_SSL_ROOT_CERT"):
            if values.get(name):
                spring[name] = values[name]
        ai = dict(common, SPRING_API_BASE_URL="http://127.0.0.1:18081",
                  PYTHONIOENCODING="utf-8", PYTHONDONTWRITEBYTECODE="1")
        for name in ("LLM_PROVIDER", "OLLAMA_BASE_URL", "OLLAMA_MODEL", "GROQ_MODEL"):
            if values.get(name):
                ai[name] = values[name]

        def launch(name, command, cwd, environment, port, health):
            process = subprocess.Popen(command, cwd=cwd, env=environment, stdin=subprocess.DEVNULL,
                                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT, creationflags=creation)
            processes.append((name, process, port))
            report["services"].append({"name": name, "pid": process.pid, "port": port})
            log = bytearray()
            logs.append(log)
            def drain():
                for chunk in iter(lambda: process.stdout.read(1024), b""):
                    log.extend(chunk)
            thread = threading.Thread(target=drain, daemon=True)
            thread.start()
            threads.append(thread)
            deadline = time.monotonic() + 60
            while time.monotonic() < deadline:
                if process.poll() is not None:
                    raise RuntimeError("CHILD_EXITED")
                try:
                    if health:
                        if get(port, health)[0] == 200:
                            return
                    else:
                        with OPENER.open(f"http://127.0.0.1:{port}/", timeout=2) as response:
                            if response.status == 200:
                                return
                except (OSError, ValueError):
                    pass
                time.sleep(0.2)
            raise RuntimeError("STARTUP_TIMEOUT")

        java, node = shutil.which("java"), shutil.which("node")
        python = ROOT / "ai-server/.venv/Scripts/python.exe"
        jar = ROOT / "backend/build/libs/forest-agent-0.1.0.jar"
        if not java or not node or not python.is_file() or not jar.is_file():
            raise RuntimeError("EXISTING_RUNTIME_REQUIRED")
        with ZipFile(jar) as packaged:
            if packaged.read("BOOT-INF/classes/forest_sources.yml") != (ROOT / "backend/src/main/resources/forest_sources.yml").read_bytes():
                raise RuntimeError("JAR_RESOURCES_OUTDATED")
        launch("FastAPI", [str(python), "-m", "uvicorn", "app.main:app", "--host", "127.0.0.1",
               "--port", "18083", "--no-access-log", "--log-level", "critical"], ROOT / "ai-server", ai, 18083, "/health")
        launch("Spring", [java, "-jar", str(jar), "--server.address=127.0.0.1",
               "--spring.jpa.hibernate.ddl-auto=validate", "--spring.sql.init.mode=never",
               "--forest.monitor.enabled=false", "--forest.monitor.proposals-enabled=false",
               "--logging.level.root=OFF", "--spring.main.banner-mode=off"], ROOT, spring, 18081, "/api/health")
        for port in (18081, 18083):
            for kind, credential, expected in (("missing", None, 401), ("wrong", "invalid-demo-token", 401),
                                                ("shared", token, 404)):
                code, _ = get(port, "/internal/__forest_readonly__", credential)
                report["auth"].append({"port": port, "kind": kind, "http": code})
                if code != expected:
                    raise RuntimeError("AUTH_MISMATCH")
        code, status = get(18081, "/api/monitoring/status")
        report["initialMonitoring"] = status
        if code != 200 or not disabled(status):
            raise RuntimeError("MONITORING_NOT_DISABLED")
        probe_date = datetime.now(KST).date().isoformat()
        for forest_id, reason in (("1", "FRESHNESS_POLICY_NOT_CONFIGURED"), ("2", "FRESHNESS_POLICY_NOT_CONFIGURED"),
                                  ("3", "FRESHNESS_POLICY_NOT_CONFIGURED")):
            code, body = get(18081, f"/api/forests/{forest_id}/analysis?isSample=false&validAt={probe_date}T10%3A00%3A00%2B09%3A00&profile=BALANCED")
            if code != 200 or body.get("status") != "UNAVAILABLE" or body.get("reason") != reason:
                raise RuntimeError("READONLY_PRECONDITION_FAILED")
        launch("Vite", [node, str(ROOT / "frontend/node_modules/vite/bin/vite.js"), "frontend", "--config",
               "frontend/vite.readonly.config.ts"], ROOT,
               dict(base, VITE_API_BASE_URL="/api", FOREST_READONLY_DEMO="verified-session"), 5173, None)
        report["status"] = "READY"
        print(json.dumps({"status": "READY", "url": "http://127.0.0.1:5173", "ports": PORTS}), flush=True)
        if args.duration_seconds:
            deadline = time.monotonic() + args.duration_seconds
            while time.monotonic() < deadline:
                if any(process.poll() is not None for _, process, _ in processes):
                    raise RuntimeError("CHILD_EXITED")
                time.sleep(0.2)
            report["shutdownReason"] = "DURATION_ELAPSED"
        else:
            input("읽기 시연 종료: 이 콘솔에서 Enter를 누르세요.\n")
            report["shutdownReason"] = "ENTER"
        code, status = get(18081, "/api/monitoring/status")
        report["finalMonitoring"] = status
        if code != 200 or not disabled(status):
            raise RuntimeError("MONITORING_NOT_DISABLED")
        report["status"] = "VERIFIED"
    except (Exception, KeyboardInterrupt) as error:
        codes = {"PORT_ALREADY_IN_USE", "ENV_SYNTAX_REJECTED", "TARGET_REJECTED", "CHILD_EXITED",
                 "STARTUP_TIMEOUT", "EXISTING_RUNTIME_REQUIRED", "AUTH_MISMATCH", "MONITORING_NOT_DISABLED",
                 "READONLY_PRECONDITION_FAILED", "JAR_RESOURCES_OUTDATED"}
        report["failureCode"] = str(error) if str(error) in codes else "STARTUP_OR_SESSION_FAILED"
        report["errorClass"] = type(error).__name__
        report["status"] = "STOPPED"
    finally:
        for name, process, port in reversed(processes):
            if process.poll() is None:
                if os.name == "nt":
                    subprocess.run(["taskkill", "/PID", str(process.pid), "/T", "/F"],
                                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, creationflags=creation)
                else:
                    process.terminate()
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                pass
            report["cleanup"].append({"name": name, "stopped": process.poll() is not None, "portReleased": available(port)})
        for thread in threads:
            thread.join(timeout=1)
        report["protectedFilesUnchanged"] = all(hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == digest
                                                for name, digest in protected.items())
        report["parentEnvironmentUnchanged"] = dict(os.environ) == parent
        report["childLogTokenDetected"] = any(token.encode() in log for log in logs)
        report["startupExceptionKinds"] = [name for name in ("BeanCreationException", "PSQLException", "BindException")
                                            if any(name.encode() in log for log in logs)]
        if (not report["protectedFilesUnchanged"] or not report["parentEnvironmentUnchanged"]
                or report["childLogTokenDetected"] or any(not row["stopped"] or not row["portReleased"] for row in report["cleanup"])):
            report["status"] = "CLEANUP_OR_ISOLATION_UNCONFIRMED"
        token = None
        print(json.dumps(report, ensure_ascii=True), flush=True)
    return 0 if report["status"] == "VERIFIED" else 1


if __name__ == "__main__":
    raise SystemExit(main())
