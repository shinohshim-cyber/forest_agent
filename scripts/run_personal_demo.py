"""Local personal demo: explicit Groq, stored reads and one fixed actual chat request."""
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
import sys
import threading
import time
from urllib.error import HTTPError
from urllib.request import ProxyHandler, Request, build_opener
from zipfile import ZipFile
try:
    from .readonly_processes import OwnedProcess, wait_for_shutdown
except ImportError:
    from readonly_processes import OwnedProcess, wait_for_shutdown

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


def wait_personal_shutdown(seconds, processes):
    if seconds:
        return wait_for_shutdown(seconds, processes)
    # Poll stdin and owned children together; never leave servers alive while input() blocks.
    import ctypes
    import msvcrt
    from ctypes import wintypes
    api = ctypes.WinDLL("kernel32", use_last_error=True)
    peek = api.PeekNamedPipe
    peek.argtypes = [wintypes.HANDLE, ctypes.c_void_p, wintypes.DWORD, ctypes.c_void_p,
                     ctypes.POINTER(wintypes.DWORD), ctypes.c_void_p]
    peek.restype = wintypes.BOOL
    kind = api.GetFileType
    kind.argtypes, kind.restype = [wintypes.HANDLE], wintypes.DWORD
    if sys.stdin is None:
        return "STDIN_EOF"
    descriptor = sys.stdin.fileno()
    handle = msvcrt.get_osfhandle(descriptor)
    console = sys.stdin.isatty()
    print("개인 시연 종료: Enter (입력 종료 시에도 서버를 종료합니다).", flush=True)
    try:
        while True:
            if any(process.poll() is not None for process in processes):
                raise RuntimeError("CHILD_EXITED")
            if console:
                if msvcrt.kbhit() and msvcrt.getwch() in ("\r", "\n"):
                    return "ENTER"
            elif kind(handle) == 3:  # FILE_TYPE_PIPE
                count = wintypes.DWORD()
                if not peek(handle, None, 0, None, ctypes.byref(count), None):
                    if ctypes.get_last_error() in (109, 232):
                        return "STDIN_EOF"
                    raise RuntimeError("PERSONAL_STDIN_UNAVAILABLE")
                if count.value:
                    chunk = os.read(descriptor, min(count.value, 4096))
                    if b"\n" in chunk or b"\r" in chunk:
                        return "ENTER"
            elif kind(handle) == 1:  # FILE_TYPE_DISK
                chunk = os.read(descriptor, 4096)
                if not chunk:
                    return "STDIN_EOF"
                if b"\n" in chunk or b"\r" in chunk:
                    return "ENTER"
            else:
                return "STDIN_EOF"
            time.sleep(0.1)
    except KeyboardInterrupt:
        return "INTERRUPTED"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--start", action="store_true")
    parser.add_argument("--provider", choices=("groq",))
    parser.add_argument("--env-file")
    parser.add_argument("--ssl-mode", choices=("require", "verify-ca", "verify-full", "disable"), default="require")
    parser.add_argument("--duration-seconds", type=int, default=0)
    args = parser.parse_args()
    if not 0 <= args.duration_seconds <= 1800:
        parser.error("duration must be 0..1800")
    if args.start and args.provider != "groq":
        parser.error("--start requires explicit --provider groq")
    if args.start and not args.env_file:
        parser.error("--start requires explicit --env-file")
    if not args.start:
        print(json.dumps({"status": "NOT_STARTED", "reason": "EXPLICIT_START_REQUIRED", "ports": PORTS}))
        return 0

    report = {"startedAt": datetime.now(KST).isoformat(), "status": "STOPPED", "services": [],
              "auth": [], "monitoringEnabled": False, "supplierCredentialsPassed": False,
              "aiRequestCap": 1, "provider": "groq", "cleanup": []}
    state_directory = None
    provider_key = None
    processes, logs, threads = [], [], []
    parent = dict(os.environ)
    protected = {name: hashlib.sha256((ROOT / name).read_bytes()).hexdigest() for name in
                 (".env", ".editorconfig", ".gitignore", "ai-server/app/config/analysis_config.yaml")
                 if (ROOT / name).exists()}
    token = secrets.token_urlsafe(40)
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
        ai = dict(common, LLM_PROVIDER="groq", SPRING_API_BASE_URL="http://127.0.0.1:18081",
                  PYTHONIOENCODING="utf-8", PYTHONDONTWRITEBYTECODE="1")
        if not values.get("GROQ_API_KEY") or not values.get("GROQ_MODEL"):
            raise RuntimeError("GROQ_CONFIGURATION_REQUIRED")
        provider_key = values["GROQ_API_KEY"]
        report["model"] = values["GROQ_MODEL"]
        state_directory = ROOT / ".runtime/personal-demo" / secrets.token_hex(16)
        if not state_directory.resolve().is_relative_to(ROOT.resolve()):
            raise RuntimeError("PERSONAL_STATE_PATH_REJECTED")
        state_directory.mkdir(parents=True, exist_ok=False)
        for name in ("GROQ_API_KEY", "GROQ_MODEL"):
            if values.get(name):
                ai[name] = values[name]

        def launch(name, command, cwd, environment, port, health):
            owner = OwnedProcess(command, cwd, environment)
            process = owner.process
            processes.append((name, owner, port))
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
        code, forests = get(18081,"/api/forests?isSample=false")
        if code != 200 or not {"1","2","3"}.issubset({row.get("id") for row in forests.get("items",[]) if row.get("isSample") is False}):
            raise RuntimeError("ACTUAL_FOREST_PRECONDITION_FAILED")
        launch("Vite", [node, str(ROOT / "frontend/node_modules/vite/bin/vite.js"), "frontend", "--config",
               "frontend/vite.personal.config.ts"], ROOT,
               dict(base, VITE_API_BASE_URL="/api", FOREST_PERSONAL_DEMO="verified-session", FOREST_PERSONAL_STATE_DIR=str(state_directory)), 5173, None)
        report["status"] = "READY"
        print(json.dumps({"status": "READY", "url": "http://127.0.0.1:5173/planner", "ports": PORTS,
                          "provider": "groq", "model": report["model"], "aiRequestCap": 1}), flush=True)
        report["shutdownReason"] = wait_personal_shutdown(args.duration_seconds,
                [owner.process for _, owner, _ in processes])
        code, status = get(18081, "/api/monitoring/status")
        report["finalMonitoring"] = status
        if code != 200 or not disabled(status):
            raise RuntimeError("MONITORING_NOT_DISABLED")
        report["status"] = "VERIFIED"
    except (Exception, KeyboardInterrupt) as error:
        codes = {"PORT_ALREADY_IN_USE", "ENV_SYNTAX_REJECTED", "TARGET_REJECTED", "CHILD_EXITED",
                 "STARTUP_TIMEOUT", "EXISTING_RUNTIME_REQUIRED", "AUTH_MISMATCH", "MONITORING_NOT_DISABLED",
                 "READONLY_PRECONDITION_FAILED", "JAR_RESOURCES_OUTDATED"}
        codes.update({"PROCESS_OWNERSHIP_FAILED", "WINDOWS_OWNERSHIP_REQUIRED", "PROCESS_ACCOUNTING_FAILED",
                      "GROQ_CONFIGURATION_REQUIRED", "PERSONAL_STATE_PATH_REJECTED", "ACTUAL_FOREST_PRECONDITION_FAILED"})
        report["failureCode"] = str(error) if str(error) in codes else "STARTUP_OR_SESSION_FAILED"
        report["errorClass"] = type(error).__name__
        if isinstance(error, KeyboardInterrupt):
            report["shutdownReason"] = "INTERRUPTED_DURING_STARTUP"
        report["status"] = "STOPPED"
    finally:
        for name, owner, port in reversed(processes):
            result = owner.close()
            deadline = time.monotonic() + 3
            while not available(port) and time.monotonic() < deadline:
                time.sleep(0.05)
            report["cleanup"].append({"name": name, "pid": owner.process.pid,
                                      **result, "portReleased": available(port)})
        for thread in threads:
            thread.join(timeout=1)
        report["logReadersStopped"] = all(not thread.is_alive() for thread in threads)
        for _, owner, _ in processes:
            if report["logReadersStopped"]:
                owner.process.stdout.close()
        report["protectedFilesUnchanged"] = all(hashlib.sha256((ROOT / name).read_bytes()).hexdigest() == digest
                                                for name, digest in protected.items())
        report["parentEnvironmentUnchanged"] = dict(os.environ) == parent
        report["chatRequestClaimed"] = state_directory is not None and (state_directory / "chat.claim").is_file()
        report["childProviderKeyDetected"] = provider_key is not None and any(provider_key.encode() in log for log in logs)
        report["childLogTokenDetected"] = any(token.encode() in log for log in logs)
        report["startupExceptionKinds"] = [name for name in ("BeanCreationException", "PSQLException", "BindException")
                                            if any(name.encode() in log for log in logs)]
        if (not report["protectedFilesUnchanged"] or not report["parentEnvironmentUnchanged"]
                or not report["logReadersStopped"] or report["childLogTokenDetected"] or report["childProviderKeyDetected"]
                or any(not row["stopped"] or not row["treeStopped"] or not row["jobHandleClosed"]
                       or row["errorCode"] or not row["portReleased"] for row in report["cleanup"])):
            report["status"] = "CLEANUP_OR_ISOLATION_UNCONFIRMED"
        token = None
        provider_key = None
        print(json.dumps(report, ensure_ascii=True), flush=True)
    return 0 if report["status"] == "VERIFIED" else 1


if __name__ == "__main__":
    raise SystemExit(main())
