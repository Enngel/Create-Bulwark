import argparse
import json
import os
import shutil
import subprocess
import sys
import time
from pathlib import Path

HOME = Path(os.environ.get("USERPROFILE") or os.path.expanduser("~"))
LOCK = HOME / "Documents" / "GitHub" / ".bulwark-heavy.lock"
BUILD_LOCK = LOCK.with_name(".bulwark-build.lock")
BUILD_FREE_GB = 7.0
SERVER_LOCK = LOCK.with_name(".bulwark-server.lock")
SERVER_FREE_GB = 6.0
SERVER_QUEUE = LOCK.with_name(".bulwark-server.queue")
QUEUE = LOCK.with_name(".bulwark-heavy.queue")
GRADLE = Path(os.environ.get("BULWARK_GRADLE_HOME") or Path(__file__).resolve().parents[1] / ".tools" / "gradle-8.14.2") / "bin" / ("gradle.bat" if os.name == "nt" else "gradle")
JAVA_HOME = os.environ.get("JAVA_HOME")
RUN_STALE_S = 40 * 60
HOLD_STALE_S = 90 * 60


def pid_alive(pid):
    try:
        out = subprocess.run(["tasklist", "/FI", "PID eq %d" % pid, "/NH"], capture_output=True, text=True).stdout
        return str(pid) in out
    except Exception:
        return True


def free_gb():
    if os.name != "nt":
        return 0.0
    try:
        import ctypes

        class Status(ctypes.Structure):
            _fields_ = [("length", ctypes.c_ulong), ("load", ctypes.c_ulong)] + [
                (n, ctypes.c_ulonglong) for n in ("total", "free", "tp", "fp", "tv", "fv", "fe")]
        st = Status()
        st.length = ctypes.sizeof(Status)
        return st.free / 2 ** 30 if ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(st)) else 0.0
    except Exception:
        return 0.0


def read_info(lock=LOCK):
    try:
        return json.loads((lock / "info.json").read_text(encoding="utf-8"))
    except Exception:
        return None


def stale(info, lock=LOCK):
    if info is None:
        try:
            return time.time() - lock.stat().st_mtime > 60
        except FileNotFoundError:
            return True
    age = time.time() - info.get("since", 0)
    if info.get("kind") == "hold":
        return age > HOLD_STALE_S
    return age > RUN_STALE_S or not pid_alive(info.get("pid", -1))


def try_take(owner, kind, lock=LOCK):
    try:
        lock.mkdir(parents=False)
    except FileExistsError:
        info = read_info(lock)
        if stale(info, lock):
            print("[lock] breaking stale lock: %s" % info, flush=True)
            shutil.rmtree(lock, ignore_errors=True)
            return try_take(owner, kind, lock)
        return False
    except FileNotFoundError:
        lock.parent.mkdir(parents=True, exist_ok=True)
        return try_take(owner, kind, lock)
    (lock / "info.json").write_text(json.dumps({"owner": owner, "kind": kind, "pid": os.getpid(), "since": time.time(),
                                "cwd": os.getcwd()}), encoding="utf-8")
    return True


def first_in_line(ticket, kind="", queue=QUEUE):
    for other in sorted(queue.glob("*%s.ticket" % kind)):
        if other.name == ticket.name:
            return True
        try:
            alive = pid_alive(int(other.stem.split("-")[1]))
        except (IndexError, ValueError):
            alive = False
        if alive:
            return False
        other.unlink(missing_ok=True)
    return True


def take(owner, kind, wait, alone=False):
    deadline = time.time() + wait
    shown = False
    server = kind == "server"
    queue = SERVER_QUEUE if server else QUEUE
    queue.mkdir(parents=True, exist_ok=True)
    ticket = queue / ("%020d-%d-%s-%s.ticket" % (time.time_ns(), os.getpid(), "".join(c for c in owner if c.isalnum()), kind))
    ticket.touch()
    try:
        while True:
            if server:
                measuring = (read_info(BUILD_LOCK) or {}).get("kind") == "run"
                got = [SERVER_LOCK] if not measuring and free_gb() >= SERVER_FREE_GB and first_in_line(ticket, queue=queue) \
                    and try_take(owner, kind, SERVER_LOCK) else []
            else:
                got = [LOCK] if first_in_line(ticket) and (not alone or not BUILD_LOCK.exists() and not SERVER_LOCK.exists()) \
                    and try_take(owner, kind) else []
            if got and alone:
                for other in (BUILD_LOCK, SERVER_LOCK):
                    if try_take(owner, kind, other):
                        got.append(other)
                    else:
                        for lock in got:
                            release(owner, lock=lock)
                        got = []
                        break
            if not got and kind == "gradle" and free_gb() >= BUILD_FREE_GB and first_in_line(ticket, "gradle") \
                    and try_take(owner, kind, BUILD_LOCK):
                got = [BUILD_LOCK]
            if got:
                print("[lock] taken by %s (%s)" % (owner, kind), flush=True)
                return got
            if not shown:
                print("[lock] busy: %s - waiting up to %ds" % (read_info(SERVER_LOCK if server else LOCK), wait), flush=True)
                shown = True
            if time.time() > deadline:
                return None
            time.sleep(2)
    finally:
        ticket.unlink(missing_ok=True)


def release(owner, force=False, lock=LOCK):
    info = read_info(lock)
    if info and info.get("owner") != owner and not force:
        print("[lock] held by %s, not by %s: not released" % (info.get("owner"), owner))
        return 1
    shutil.rmtree(lock, ignore_errors=True)
    print("[lock] released by %s" % owner, flush=True)
    return 0


def run_locked(owner, cmd, wait, env=None, kind="run", alone=False):
    places = take(owner, kind, wait, alone)
    if not places:
        print("[lock] still busy after %ds - retry later" % wait)
        return 75
    try:
        low = subprocess.BELOW_NORMAL_PRIORITY_CLASS if os.name == "nt" and kind != "run" else 0
        return subprocess.run(cmd, env=env, creationflags=low).returncode
    finally:
        for lock in places:
            release(owner, lock=lock)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("action", choices=["gradle", "run", "server", "acquire", "release", "status"])
    ap.add_argument("--owner", default="unknown")
    ap.add_argument("--wait", type=int, default=3600)
    ap.add_argument("--force", action="store_true")
    ap.add_argument("--alone", action="store_true", help="run: wait until nothing else runs")
    argv = sys.argv[1:]
    rest = []
    if "--" in argv:
        i = argv.index("--")
        argv, rest = argv[:i], argv[i + 1:]
    a = ap.parse_args(argv)
    if a.action == "status":
        info = read_info()
        print("free" if not LOCK.exists() else "held: %s (stale=%s)" % (info, stale(info)))
        if BUILD_LOCK.exists():
            print("build beside it: %s" % read_info(BUILD_LOCK))
        if SERVER_LOCK.exists():
            print("server beside it: %s" % read_info(SERVER_LOCK))
        return 0
    if a.action == "acquire":
        if not take(a.owner, "hold", a.wait):
            return 75
        return 0
    if a.action == "release":
        return release(a.owner, a.force)
    if a.action == "gradle":
        if not JAVA_HOME or not GRADLE.is_file():
            sys.exit("Set JAVA_HOME to JDK 21 and BULWARK_GRADLE_HOME to the verified Gradle 8.14.2 distribution.")
        env = dict(os.environ, JAVA_HOME=JAVA_HOME)
        return run_locked(a.owner, [str(GRADLE)] + (rest or ["build"]) + ["--no-daemon", "--console=plain"], a.wait, env, "gradle")
    return run_locked(a.owner, rest, a.wait, kind="server" if a.action == "server" else "run", alone=a.alone)


if __name__ == "__main__":
    sys.exit(main())
