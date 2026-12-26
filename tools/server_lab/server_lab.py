"""Run the packaged Bulwark jar on a disposable dedicated server, without a window.

    python tools/server_lab/server_lab.py tests <label> --jar J --mods M --launch L --out O [--classes C] [--only a,b]
    python tools/server_lab/server_lab.py play  <label> <script.txt> --jar J --mods M --launch L --out O [--eula FILE]

tests    runs the GameTests of src/test/java/com/en001/bwprobe (compiled by Gradle's testClasses)
play     starts a real dedicated server and plays a console script, see README.md
--mods   folder with Create, Sable and any optional mods; Create and Sable always load, others with --with
--launch folder with gameTestServerRunVmArgs.txt and gameTestServerRunProgramArgs.txt (ModDevGradle, NeoForge 21.1.252)

Everything is written under <out>/<label>. The server listens on 127.0.0.1 only and is never a real one.
"""
import argparse, gzip, os, queue, re, shutil, socket, struct, subprocess, sys, threading, time
from pathlib import Path

HERE = Path(__file__).resolve().parent
JAVA = Path(os.environ["JAVA_HOME"]) / "bin/java.exe"
MOD = "bwprobe"
PROPERTIES = """server-ip=127.0.0.1
server-port={port}
enable-rcon=false
enable-query=false
enable-status=false
online-mode=false
white-list=false
max-players=8
view-distance={view}
simulation-distance={view}
level-name=world
level-seed=192867
level-type=minecraft\\:flat
generate-structures=false
spawn-protection=0
difficulty=peaceful
gamemode=creative
sync-chunk-writes=true
max-tick-time=-1
motd=Bulwark disposable test
"""


def empty_template(path, size):
    def name(s):
        return struct.pack(">H", len(s)) + s.encode()
    def tag(kind, key):
        return bytes([kind]) + name(key)
    air = tag(8, "Name") + name("minecraft:air") + b"\0"
    data = (tag(10, "") + tag(3, "DataVersion") + struct.pack(">i", 3955)
            + tag(9, "size") + b"\3" + struct.pack(">i3i", 3, *size)
            + tag(9, "palette") + b"\n" + struct.pack(">i", 1) + air
            + tag(9, "blocks") + b"\n" + struct.pack(">i", 0) + tag(9, "entities") + b"\n" + struct.pack(">i", 0) + b"\0")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(gzip.compress(data, mtime=0))


def prepare(a):
    run = a.out.resolve() / a.label
    if run.exists() and not a.keep:
        if not (run / "server-lab.txt").is_file():
            sys.exit(f"{run} exists and is not a server lab run")
        shutil.rmtree(run)
    for d in ("mods", "config", "tmp", "home"):
        (run / d).mkdir(parents=True, exist_ok=True)
    (run / "server-lab.txt").write_text("disposable\n")
    for old in (run / "mods").glob("*.jar"):
        old.unlink()
    extra = [x for x in a.extra.split(",") if x]
    for x in (x for x in extra if Path(x).is_dir()):
        for j in Path(x).glob("*.jar"):
            shutil.copy2(j, run / "mods")
    for j in sorted(a.mods.glob("*.jar")):
        if j.name.startswith(("create-1.21.1", "sable-neoforge")) or any(x.lower() in j.name.lower() for x in extra):
            shutil.copy2(j, run / "mods" / j.name)
    shutil.copy2(a.jar, run / "mods" / a.jar.name)
    if a.config:
        shutil.copytree(a.config, run / "config", dirs_exist_ok=True)
    (run / "config/fml.toml").write_text("earlyWindowControl = false\nversionCheck = false\n")
    return run


def command(a, run, tests):
    vm = [v for v in (a.launch / "gameTestServerRunVmArgs.txt").read_text(encoding="utf-8").splitlines()
          if not v.startswith(("-Dneoforge.enabledGameTestNamespaces", "-Dneoforge.gameTestServer", "-Xmx"))]
    (run / "server.vm").write_text("\n".join(vm) + "\n", encoding="utf-8")
    cmd = [str(JAVA), "-Xmx" + a.heap, "-Djava.awt.headless=true", "-Dfile.encoding=UTF-8", "-Dforge.disableVersionCheck=true",
           "-Dhttp.proxyHost=127.0.0.1", "-Dhttp.proxyPort=1", "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=1",
           "-Duser.home=" + str(run / "home"), "-Djava.io.tmpdir=" + str(run / "tmp"), *a.jvm, "@server.vm"]
    if tests:
        cmd += ["-Dneoforge.gameTestServer=true", f"-Dneoforge.enabledGameTestNamespaces={MOD}"]
    if tests or a.classes:
        cmd.append(f"-Dfml.modFolders={MOD}%%{run / 'probe'}")
    jar = a.neoforge or next(Path(m) for v in vm for m in re.findall(r"[A-Za-z]:[^;=]*moddev", v.replace("\\\\", "\\")) if Path(m).is_dir()) / "artifacts/neoforge-21.1.252.jar"
    cmd += ["-cp", str(jar), "@" + str(a.launch / "gameTestServerRunProgramArgs.txt")]
    return cmd + ([] if tests else ["nogui"])


def probe(a, run):
    p = run / "probe"
    shutil.rmtree(p, ignore_errors=True)
    (p / "META-INF").mkdir(parents=True)
    shutil.copytree(a.classes / "com/en001/bwprobe", p / "com/en001/bwprobe")
    for c in (p / "com/en001/bwprobe").glob("*.class"):
        if a.only and c.stem.split("$")[0] not in a.only.split(",") + ["Rig", "Guest"]:
            c.unlink()
    (p / "META-INF/neoforge.mods.toml").write_text(
        f'modLoader="javafml"\nloaderVersion="[4,)"\nlicense="All rights reserved"\n[[mods]]\nmodId="{MOD}"\nversion="1"\n'
        'displayName="Bulwark server probe"\n')
    for key, size in {"room": (9, 9, 9), "hall": (40, 24, 40)}.items():
        empty_template(p / f"data/{MOD}/structure/{key}.nbt", size)


def launch(cmd, run, log):
    keep = {k: v for k, v in os.environ.items() if k.upper() in {"SYSTEMROOT", "WINDIR", "COMSPEC", "OS", "PROCESSOR_ARCHITECTURE", "NUMBER_OF_PROCESSORS"}}
    keep["PATH"] = str(JAVA.parent) + ";" + str(Path(os.environ["SystemRoot"]) / "System32")
    keep.update(TEMP=str(run / "tmp"), TMP=str(run / "tmp"))
    for k in ("USERPROFILE", "LOCALAPPDATA", "APPDATA"):
        keep[k] = str(run / "home")
    return Console(subprocess.Popen(cmd, cwd=run, env=keep, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                    text=True, encoding="utf-8", errors="replace", creationflags=subprocess.CREATE_NO_WINDOW), log)


class Console:
    def __init__(self, proc, path):
        self.proc, self.path, self.lines = proc, path, queue.Queue()
        self.passed = []
        self.thread = threading.Thread(target=self._read, daemon=True)
        self.thread.start()

    def _read(self):
        with self.path.open("w", encoding="utf-8") as log:
            for line in self.proc.stdout:
                log.write(line)
                log.flush()
                self.lines.put(line.rstrip())
        self.lines.put(None)

    def send(self, line):
        if line != "say MARK":
            self.passed.clear()
        self.proc.stdin.write(line + "\n")
        self.proc.stdin.flush()

    def wait(self, pattern, seconds):
        for i, line in enumerate(self.passed):
            if re.search(pattern, line):
                return self.passed.pop(i)
        end = time.monotonic() + seconds
        while True:
            try:
                line = self.lines.get(timeout=max(0.01, end - time.monotonic()))
            except queue.Empty:
                raise TimeoutError(f"no line matched {pattern!r} within {seconds} s")
            if line is None:
                raise EOFError(f"the server ended before {pattern!r}")
            if re.search(pattern, line):
                return line
            self.passed.append(line)

    def end(self, seconds=120):
        try:
            self.proc.wait(timeout=seconds)
        except subprocess.TimeoutExpired:
            self.proc.kill()
            self.proc.wait()
            return "timeout"
        self.thread.join(timeout=10)
        return self.proc.returncode


def problems(text):
    return [l[:300] for l in text.splitlines() if re.search(r"ERROR|FATAL|Exception|NoClassDefFound", l)
            and re.search(r"bulwark|net/minecraft/client|net\.minecraft\.client|Ticking", l, re.I) and "bwprobe" not in l.lower()]


def run_tests(a):
    run = prepare(a)
    probe(a, run)
    c = launch(command(a, run, True), run, run / "server.log")
    code = c.end(a.timeout)
    text = (run / "server.log").read_text(encoding="utf-8")
    print("\n".join(l[l.index("PROBE "):][:400] for l in text.splitlines() if "PROBE " in l))
    failed = re.findall(r"LogTestReporter\]?/?\]?: (.* failed.*)", text)
    print("\n".join(dict.fromkeys(l[:400] for l in failed)))
    print("\n".join(re.findall(r"=+ \d+ GAME TESTS COMPLETE.*|All \d+ required tests passed.*|\d+ required tests failed.*", text)))
    bad = problems(text)
    print("exit", code, "| server log problems:", len(bad)), print("\n".join(bad[:10]))
    return 0 if code == 0 and "required tests passed" in text else 1


def script_lines(path):
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line.startswith("include "):
            yield from script_lines(path.parent / line[8:].strip())
        elif line and not line.startswith("#"):
            yield line


def play(a):
    run = prepare(a)
    if not a.eula or a.eula.read_text().strip().splitlines()[-1].strip() != "eula=true":
        sys.exit("--eula: a file in which you accepted the Minecraft EULA (eula=true)")
    shutil.copy2(a.eula, run / "eula.txt")
    if not a.port:
        with socket.socket() as s:
            s.bind(("127.0.0.1", 0))
            a.port = s.getsockname()[1]
    (run / "server.properties").write_text(PROPERTIES.format(port=a.port, view=a.view))
    if a.classes:
        probe(a, run)
    boot, server, bad = 0, None, []

    def start():
        nonlocal boot, server
        boot += 1
        t = time.monotonic()
        server = launch(command(a, run, False), run, run / f"server-{boot}.log")
        server.wait(r"Done \([0-9.,]+s\)!", 240)
        print(f"SERVER boot {boot} ready in {time.monotonic() - t:.1f} s", flush=True)

    def stop(kill=False):
        nonlocal server
        if server is None:
            return
        if kill:
            server.proc.kill()
        else:
            server.send("stop")
        code = server.end()
        print("SERVER", "killed" if kill else f"stopped, exit {code}", flush=True)
        bad.extend(problems(server.path.read_text(encoding="utf-8")))
        server = None

    def swap(jar):
        for old in (run / "mods").glob("create_bulwark-*.jar"):
            old.unlink()
        shutil.copy2(jar, run / "mods")

    def ask(cmd):
        server.send(cmd)
        server.send("say MARK")
        seen = []
        while True:
            got = server.lines.get(timeout=60)
            if got is None:
                raise EOFError("the server ended")
            if "MARK" in got:
                return seen
            seen.append(got)

    def config(key, verb, value):
        path = run / "config/create_bulwark-server.toml"
        text = path.read_text(encoding="utf-8")
        found = re.findall(rf"(?m)^(\s*{re.escape(key)} = )(.*?)\s*$", text)
        if verb == "=" and len(found) == 1:
            path.write_text(text.replace("".join(found[0]), found[0][0] + value), encoding="utf-8")
        ok = len(found) == 1 and (verb == "=" or found[0][1] == value)
        print("PASS" if ok else "FAIL", "config", key, verb, value, "| found", [f[1] for f in found], flush=True)
        return ok

    clients, kept = [], {}

    def client(rest):
        name, scene = rest.split()
        if not a.classpath:
            sys.exit("'client' needs --classpath, see tools/client_lab/README.md")
        cmd = [sys.executable, str(HERE.parent / "client_lab/client_lab.py"), f"{a.label}-{name.lower().replace('_', '-')}", str(a.script.parent / scene),
               "--jar", str(a.jar), "--mods", str(a.mods), "--classpath", str(a.classpath), "--out", str(a.out), "--with", a.extra,
               "--join", f"127.0.0.1:{a.port}", "--user", name, "--size", "854x480", "--render-distance", "8", "--heap", "3G"]
        clients.append((name, subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace")))

    def leave(seconds):
        good = True
        for name, proc in clients:
            try:
                out = proc.communicate(timeout=seconds)[0]
            except subprocess.TimeoutExpired:
                subprocess.run(["taskkill", "/T", "/F", "/PID", str(proc.pid)], capture_output=True)
                out = proc.communicate()[0] + "\nLAB FAIL timeout"
            good &= proc.returncode == 0
            print("PASS" if proc.returncode == 0 else "FAIL", "client", name)
            print("\n".join("    " + l for l in out.splitlines() if l.strip()), flush=True)
        clients.clear()
        return good

    failed = 0
    try:
        for line in script_lines(a.script):
            if server is None and line != "jar old":
                start()
            word, _, rest = line.partition(" ")
            if word == "restart":
                stop()
                start()
            elif word == "kill":
                stop(True)
                start()
            elif word == "jar":
                stop()
                swap(a.jar if rest == "new" else a.old)
                start()
            elif word == "client":
                client(rest)
            elif word == "clients":
                failed += not leave(a.timeout)
            elif word == "wait":
                time.sleep(float(rest))
            elif word == "until":
                seconds, _, pattern = rest.partition(" ")
                print("  ", server.wait(pattern, float(seconds))[:300], flush=True)
            elif word == "config":
                failed += not config(*rest.split(" ", 2))
            elif word in ("expect", "keep", "await"):
                pattern, _, cmd = rest.partition(" <- ")
                until = 0
                if word == "await":
                    seconds, _, pattern = pattern.partition(" ")
                    until = time.monotonic() + float(seconds)
                while True:
                    seen = ask(cmd)
                    hits = [m[0] for m in (re.search(pattern, s) for s in seen) if m]
                    if hits or time.monotonic() >= until:
                        break
                    time.sleep(1)
                ok = bool(hits)
                if word == "keep" and ok:
                    pattern = f"{kept[rest]} still" if rest in kept else f"{hits} noted"
                    ok = kept.setdefault(rest, hits) == hits
                failed += not ok
                print("PASS" if ok else "FAIL", pattern, "<-", cmd, "" if ok else "| got " + " | ".join(s[-300:] for s in seen[-3:]), flush=True)
            else:
                server.send(line.removeprefix("cmd "))
        stop()
    except (TimeoutError, EOFError, queue.Empty) as e:
        failed += 1
        print("FAIL", type(e).__name__, e)
    finally:
        if clients:
            failed += not leave(5)
        if server is not None:
            stop()
    print("failed checks:", failed, "| server log problems:", len(bad)), print("\n".join(bad[:10]))
    return 1 if failed or bad else 0


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("mode", choices=("tests", "play")), p.add_argument("label"), p.add_argument("script", nargs="?", type=Path)
    p.add_argument("--jar", type=Path, required=True), p.add_argument("--mods", type=Path, required=True)
    p.add_argument("--launch", type=Path, required=True), p.add_argument("--out", type=Path, required=True)
    p.add_argument("--neoforge", type=Path), p.add_argument("--classes", type=Path, help="compiled test classes")
    p.add_argument("--with", dest="extra", default=""), p.add_argument("--config", type=Path), p.add_argument("--only", default="", help="test classes to run, comma separated")
    p.add_argument("--heap", default="3G"), p.add_argument("--timeout", type=int, default=600), p.add_argument("--jvm", action="append", default=[])
    p.add_argument("--port", type=int, default=0, help="0: any free one"), p.add_argument("--view", type=int, default=8)
    p.add_argument("--eula", type=Path), p.add_argument("--old", type=Path, help="older Bulwark jar for 'jar old'")
    p.add_argument("--classpath", type=Path, help="client.cp, client.vm and legacy.txt for the script word 'client'")
    p.add_argument("--keep", action="store_true", help="keep the world of the last run with this label")
    a = p.parse_args()
    if not re.fullmatch(r"[a-z0-9-]{1,40}", a.label):
        sys.exit("label: use a-z, 0-9 and -")
    if a.mode == "tests" and not a.classes:
        a.classes = Path("build/classes/java/test").resolve()
    if a.mode == "play" and not a.script:
        sys.exit("play needs a script")
    sys.exit(run_tests(a) if a.mode == "tests" else play(a))


if __name__ == "__main__":
    main()
