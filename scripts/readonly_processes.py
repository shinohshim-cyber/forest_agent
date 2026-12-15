"""Windows-only owned process trees for the local read-only demo.

The bootstrap cannot start a target until it is assigned to a kill-on-close job.
No process enumeration, PID-based termination, or breakaway permission is used.
"""
import ctypes
from ctypes import wintypes
import os
import subprocess
import sys
import time


class BasicLimits(ctypes.Structure):
    _fields_ = [("processTime", ctypes.c_longlong), ("jobTime", ctypes.c_longlong),
                ("flags", wintypes.DWORD), ("minimum", ctypes.c_size_t), ("maximum", ctypes.c_size_t),
                ("activeLimit", wintypes.DWORD), ("affinity", ctypes.c_size_t),
                ("priority", wintypes.DWORD), ("scheduling", wintypes.DWORD)]


class IoCounters(ctypes.Structure):
    _fields_ = [(name, ctypes.c_ulonglong) for name in
                ("readOperations", "writeOperations", "otherOperations", "readBytes", "writeBytes", "otherBytes")]


class ExtendedLimits(ctypes.Structure):
    _fields_ = [("basic", BasicLimits), ("io", IoCounters), ("processMemory", ctypes.c_size_t),
                ("jobMemory", ctypes.c_size_t), ("peakProcessMemory", ctypes.c_size_t),
                ("peakJobMemory", ctypes.c_size_t)]


class Accounting(ctypes.Structure):
    _fields_ = [(name, ctypes.c_longlong) for name in ("user", "kernel", "periodUser", "periodKernel")] + [
        (name, wintypes.DWORD) for name in ("pageFaults", "total", "active", "terminated")]


def windows_api():
    if os.name != "nt":
        raise RuntimeError("WINDOWS_OWNERSHIP_REQUIRED")
    api = ctypes.WinDLL("kernel32", use_last_error=True)
    signatures = {
        "CreateJobObjectW": ([ctypes.c_void_p, wintypes.LPCWSTR], wintypes.HANDLE),
        "SetInformationJobObject": ([wintypes.HANDLE, ctypes.c_int, ctypes.c_void_p, wintypes.DWORD], wintypes.BOOL),
        "AssignProcessToJobObject": ([wintypes.HANDLE, wintypes.HANDLE], wintypes.BOOL),
        "QueryInformationJobObject": ([wintypes.HANDLE, ctypes.c_int, ctypes.c_void_p, wintypes.DWORD, ctypes.c_void_p], wintypes.BOOL),
        "TerminateJobObject": ([wintypes.HANDLE, wintypes.UINT], wintypes.BOOL),
        "CloseHandle": ([wintypes.HANDLE], wintypes.BOOL),
    }
    for name, (arguments, result) in signatures.items():
        method = getattr(api, name)
        method.argtypes, method.restype = arguments, result
    return api


BOOTSTRAP = """import subprocess, sys
if sys.stdin.buffer.readline() != b'GO\\n':
    raise SystemExit(2)
child = subprocess.Popen(sys.argv[1:], stdin=subprocess.DEVNULL,
                         creationflags=subprocess.CREATE_NO_WINDOW)
raise SystemExit(child.wait())
"""


class OwnedProcess:
    def __init__(self, command, cwd, env):
        self.api = windows_api()
        self.job = self.api.CreateJobObjectW(None, None)
        self.process = None
        self.result = None
        if not self.job:
            raise RuntimeError("PROCESS_OWNERSHIP_FAILED")
        try:
            limits = ExtendedLimits()
            limits.basic.flags = 0x2000  # JOB_OBJECT_LIMIT_KILL_ON_JOB_CLOSE; no breakaway.
            if not self.api.SetInformationJobObject(self.job, 9, ctypes.byref(limits), ctypes.sizeof(limits)):
                raise RuntimeError("PROCESS_OWNERSHIP_FAILED")
            self.process = subprocess.Popen([sys.executable, "-c", BOOTSTRAP, *command], cwd=cwd, env=env,
                                            stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                                            stderr=subprocess.STDOUT, creationflags=subprocess.CREATE_NO_WINDOW)
            # CPython's retained process handle avoids a PID lookup/reuse race.
            if not self.api.AssignProcessToJobObject(self.job, int(self.process._handle)):
                raise RuntimeError("PROCESS_OWNERSHIP_FAILED")
            self.process.stdin.write(b"GO\n")
            self.process.stdin.flush()
            self.process.stdin.close()
        except BaseException:
            if self.process is not None:
                # Before gate release there can be no target or descendant.
                if self.process.poll() is None:
                    self.process.kill()
                self.process.wait(timeout=5)
                for stream in (self.process.stdin, self.process.stdout):
                    if stream and not stream.closed:
                        stream.close()
            self.api.CloseHandle(self.job)
            self.job = None
            raise

    def active(self):
        info = Accounting()
        if not self.api.QueryInformationJobObject(self.job, 1, ctypes.byref(info), ctypes.sizeof(info), None):
            raise RuntimeError("PROCESS_ACCOUNTING_FAILED")
        return info.active

    def close(self):
        if self.result is not None:
            return dict(self.result)
        result = {"stopped": False, "treeStopped": False, "terminationRequested": False,
                  "jobTerminationSucceeded": None, "jobHandleClosed": False, "errorCode": None}
        try:
            # Give a process already exiting a short opportunity to finish naturally.
            deadline = time.monotonic() + 0.5
            while self.active() and time.monotonic() < deadline:
                time.sleep(0.05)
            if self.active():
                result["terminationRequested"] = True
                result["jobTerminationSucceeded"] = bool(self.api.TerminateJobObject(self.job, 1))
                if not result["jobTerminationSucceeded"]:
                    raise RuntimeError("OWNED_TREE_TERMINATION_FAILED")
            deadline = time.monotonic() + 5
            while self.active() and time.monotonic() < deadline:
                time.sleep(0.05)
            result["treeStopped"] = self.active() == 0
            try:
                self.process.wait(timeout=1)
            except subprocess.TimeoutExpired:
                pass
            result["stopped"] = self.process.poll() is not None
        except Exception as error:
            result["errorCode"] = str(error) if isinstance(error, RuntimeError) else "OWNED_TREE_CLEANUP_FAILED"
        finally:
            result["jobHandleClosed"] = bool(self.api.CloseHandle(self.job))
            self.job = None
        self.result = result
        return dict(result)


def wait_for_shutdown(duration_seconds, processes, reader=input):
    """Only local wait; never starts an application or changes monitoring state."""
    try:
        if duration_seconds:
            deadline = time.monotonic() + duration_seconds
            while time.monotonic() < deadline:
                if any(process.poll() is not None for process in processes):
                    raise RuntimeError("CHILD_EXITED")
                time.sleep(0.1)
            return "DURATION_ELAPSED"
        try:
            reader("읽기 시연 종료: Enter (입력 종료 시에도 서버를 종료합니다).\n")
            return "ENTER"
        except EOFError:
            return "STDIN_EOF"
    except KeyboardInterrupt:
        return "INTERRUPTED"
