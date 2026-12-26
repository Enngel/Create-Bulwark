"""Play a scene script in a real, disposable Minecraft client and collect its screenshots.

    python tools/client_lab/client_lab.py <label> <scene.txt> --jar <bulwark.jar> --mods <folder> --classpath <folder> --out <folder>

--mods       folder with Create, Sable and any optional mods to load next to Bulwark
--classpath  folder with client.cp, client.vm and legacy.txt written by ModDevGradle for NeoForge 21.1.252
--with       extra jar names from --mods (Create and Sable always load); "all" loads the whole folder
--data       folder copied into the lab mod's data/, for example computercraft/lua/rom/autorun/*.lua

The window stays hidden. The world, options and home folder live under <out>/<label> and are never a player's own.
"""
import argparse, os, re, shutil, subprocess, sys, time, zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
JAVA = Path(os.environ["JAVA_HOME"]) / "bin/java.exe"
ASSETS = Path.home() / ".gradle/caches/neoformruntime/assets"
OPTIONS = """version:3955
onboardAccessibility:false
pauseOnLostFocus:false
tutorialStep:none
renderDistance:{rd}
simulationDistance:8
guiScale:2
maxFps:260
enableVsync:false
soundCategory_master:0.0
fov:0.0
skipMultiplayerWarning:true
joinedFirstServer:true
"""


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("label"), p.add_argument("scene", type=Path)
    p.add_argument("--jar", type=Path, required=True), p.add_argument("--mods", type=Path, required=True)
    p.add_argument("--classpath", type=Path, required=True), p.add_argument("--out", type=Path, required=True)
    p.add_argument("--with", dest="extra", default=""), p.add_argument("--size", default="1280x720")
    p.add_argument("--render-distance", type=int, default=12), p.add_argument("--timeout", type=int, default=420)
    p.add_argument("--join", help="host:port of a disposable local server instead of a new world"), p.add_argument("--user", default="Dev")
    p.add_argument("--heap", default="4G"), p.add_argument("--lang", default="en_us"), p.add_argument("--config", type=Path, help="folder copied over config/")
    p.add_argument("--data", type=Path, help="folder copied into the lab mod's data/")
    p.add_argument("--log", default="", help="logger name shown in full, e.g. dan200.computercraft")
    a = p.parse_args()
    if not re.fullmatch(r"[a-z0-9-]{1,40}", a.label):
        sys.exit("label: use a-z, 0-9 and -")
    run = a.out.resolve() / a.label
    if run.exists():
        if not (run / "scene.txt").is_file():
            sys.exit(f"{run} exists and is not a lab run")
        shutil.rmtree(run)
    for d in ("mods", "config", "home", "tmp", "screenshots", "probe/classes/META-INF"):
        (run / d).mkdir(parents=True)
    extra = [x for x in a.extra.split(",") if x]
    chosen = [j for j in sorted(a.mods.glob("*.jar")) if j.name.startswith(("create-1.21.1", "sable-neoforge"))
              or extra == ["all"] or any(x.lower() in j.name.lower() for x in extra)]
    for j in [*chosen, a.jar]:
        shutil.copy2(j, run / "mods" / j.name)
    shutil.copy2(a.scene, run / "scene.txt")
    if a.config:
        shutil.copytree(a.config, run / "config", dirs_exist_ok=True)
    (run / "config/fml.toml").write_text("earlyWindowControl = false\nversionCheck = false\n")
    (run / "options.txt").write_text(OPTIONS.format(rd=a.render_distance) + f"lang:{a.lang}\n")
    meta = run / "probe/classes"
    (meta / "META-INF/neoforge.mods.toml").write_text(
        'modLoader="javafml"\nloaderVersion="[4,)"\nlicense="All rights reserved"\n[[mods]]\nmodId="bulwark_lab"\n'
        'version="1"\ndisplayName="Client lab"\n[[mixins]]\nconfig="bulwarklab.mixins.json"\n')
    (meta / "bulwarklab.mixins.json").write_text(
        '{"required":true,"minVersion":"0.8","compatibilityLevel":"JAVA_21","package":"dev.bulwarklab.mixin",'
        '"client":["HiddenWindow"],"injectors":{"defaultRequire":1}}')
    if a.data:
        shutil.copytree(a.data, meta / "data")
    cp = (a.classpath / "client.cp").read_text().split("\n")[1]
    vm = (a.classpath / "client.vm").read_text().splitlines()
    modules = vm[1]
    vm = ["-DlegacyClassPath.file=" + (a.classpath / "legacy.txt").as_posix() if v.startswith("-DlegacyClassPath.file=") else v for v in vm]
    (run / "log4j2.xml").write_text('<Configuration status="ERROR"><Appenders><Console name="C"><PatternLayout pattern='
                                    '"%d{HH:mm:ss.SSS} [%t] %-5level %logger - %msg%n"/></Console></Appenders>'
                                    '<Loggers>' + (f'<Logger name="{a.log}" level="DEBUG"/>' if a.log else "") +
                                    '<Root level="ERROR"><AppenderRef ref="C"/></Root></Loggers></Configuration>')
    vm = ["-Dlog4j2.configurationFile=" + (run / "log4j2.xml").resolve().as_uri() if v.startswith("-Dlog4j2.configurationFile=") else v for v in vm]
    (run / "client.vm").write_text("\n".join(vm) + "\n")
    create = next(j for j in chosen if j.name.startswith("create-"))
    with zipfile.ZipFile(create) as z:
        ponder = next(n for n in z.namelist() if re.fullmatch(r"META-INF/jarjar/[Pp]onder.*\.jar", n))
        (run / "tmp/ponder.jar").write_bytes(z.read(ponder))
    (run / "compile.cp").write_text("-classpath\n" + ";".join([str(run / "tmp/ponder.jar"), str(create), str(a.jar), cp, modules]).replace("\\", "/") + "\n")
    subprocess.run([str(JAVA.with_name("javac.exe")), "-proc:none", "-nowarn", "--release", "21", "@" + str(run / "compile.cp"),
                    "-d", str(meta), str(HERE / "Director.java"), str(HERE / "HiddenWindow.java")], check=True)
    w, h = a.size.split("x")
    keep = {k: v for k, v in os.environ.items() if k.upper() in {"SYSTEMROOT", "WINDIR", "COMSPEC", "OS", "PROCESSOR_ARCHITECTURE", "NUMBER_OF_PROCESSORS"}}
    keep["PATH"] = str(JAVA.parent) + ";" + str(Path(os.environ["SystemRoot"]) / "System32")
    for k in ("TEMP", "TMP"):
        keep[k] = str(run / "tmp")
    for k in ("USERPROFILE", "LOCALAPPDATA", "APPDATA"):
        keep[k] = str(run / "home")
    if a.join and not a.join.startswith("127.0.0.1:"):
        sys.exit("--join: only a server of the server lab on 127.0.0.1")
    cmd = [str(JAVA), "-Xmx" + a.heap, *(["-Dlab.join=true"] if a.join else []), "-Djava.awt.headless=true", "-Dfile.encoding=UTF-8", "-Dforge.disableVersionCheck=true",
           "-Dhttp.proxyHost=127.0.0.1", "-Dhttp.proxyPort=1", "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=1",
           "-Duser.home=" + str(run / "home"), "-Djava.io.tmpdir=" + str(run / "tmp"),
           "@" + str(a.classpath / "client.cp"), "@client.vm", "-Dfml.modFolders=bulwark_lab%%" + str(meta),
           "net.neoforged.devlaunch.Main", "cpw.mods.bootstraplauncher.BootstrapLauncher", "--launchTarget", "forgeclientdev",
           "--version", "21.1.252", "--assetIndex", "17", "--assetsDir", str(ASSETS), "--gameDir", ".",
           "--fml.fmlVersion", "4.0.44", "--fml.mcVersion", "1.21.1", "--fml.neoForgeVersion", "21.1.252",
           "--fml.neoFormVersion", "20240808.144430", "--width", w, "--height", h, "--username", a.user]
    if a.join:
        cmd += ["--quickPlayMultiplayer", a.join]
    with (run / "client.log").open("wb") as f:
        end, code = time.monotonic() + a.timeout, None
        game = subprocess.Popen(cmd, cwd=run, env=keep, stdin=subprocess.DEVNULL, stdout=f, stderr=subprocess.STDOUT,
                                creationflags=subprocess.CREATE_NO_WINDOW)
        try:
            while code is None:
                try:
                    code = game.wait(3)
                except subprocess.TimeoutExpired:
                    crashed = any((run / "crash-reports").glob("*.txt"))
                    if crashed or time.monotonic() > end:
                        code = "crash, see crash-reports" if crashed else "timeout"
        finally:
            if game.poll() is None:
                game.kill()
                game.wait()
    text = (run / "client.log").read_text(encoding="utf-8", errors="replace")
    print("\n".join(l[l.index("LAB "):][:300] for l in text.splitlines() if "LAB " in l))
    bad = [l[:260] for l in text.splitlines() if "create_bulwark" in l and re.search(r"ERROR|WARN|Exception", l)]
    print("exit", code, "| bulwark log problems:", len(bad)), print("\n".join(bad[:12]))
    sys.exit(0 if code == 0 and "LAB PASS" in text else 1)


if __name__ == "__main__":
    main()
