"""Read-only checks for the Bulwark build, resources and private release jar."""

import argparse
import hashlib
import json
import re
import struct
import sys
import tomllib
import zipfile
from pathlib import Path, PurePosixPath

ROOT = Path(__file__).resolve().parents[1]


def inside(directory, path):
    resolved = path.resolve()
    if not resolved.is_relative_to(directory.resolve()):
        raise ValueError(f"{path.name}: path leaves its declared input directory")
    return resolved


def properties(path):
    return dict(
        line.split("=", 1)
        for line in path.read_text(encoding="utf-8").splitlines()
        if "=" in line and not line.lstrip().startswith("#")
    )


def sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def strict_json(text):
    def no_duplicates(pairs):
        result = {}
        for key, value in pairs:
            if key in result:
                raise ValueError(f"duplicate JSON key {key!r}")
            result[key] = value
        return result

    def reject_constant(value):
        raise ValueError(f"non-JSON constant {value}")

    return json.loads(text, object_pairs_hook=no_duplicates, parse_constant=reject_constant)


def dependency_check(args, project):
    build = (ROOT / "build.gradle").read_text(encoding="utf-8")
    wrapper = properties(ROOT / "gradle/wrapper/gradle-wrapper.properties")
    for key in ("mod_version", "minecraft_version", "neo_version"):
        print(f"{key}={project[key]}")
    for key in ("distributionUrl", "distributionSha256Sum"):
        print(f"{key}={wrapper[key]}")
    build_versions = {
        "moddev_version": r"net\.neoforged\.moddev' version '([^']+)",
        "java_version": r"JavaLanguageVersion\.of\((\d+)\)",
        "junit_version": r"org\.junit\.jupiter:junit-jupiter:([^']+)",
    }
    for label, pattern in build_versions.items():
        match = re.search(pattern, build)
        if match:
            print(f"{label}={match.group(1)}")

    names = re.findall(r"packJar\('([A-Za-z0-9_.+-]+\.jar)'\)", build)
    if not names:
        raise ValueError("no compile-only pack names found in build.gradle")
    embedded_dir = ROOT / "build" / "compile-libraries" / "META-INF" / "jarjar"
    local_libs = sorted(embedded_dir.glob("*.jar"))
    for path in local_libs:
        digest = sha256(inside(ROOT, path)) if args.hashes else ""
        print(f"local lib {path.name} {digest}".rstrip())
    if args.pack is None:
        for name in names:
            print(f"pack input {name}")
        print("Pack inputs and nested library parity require --pack.")
        return []
    pack = args.pack.resolve(strict=True)
    if not pack.is_dir():
        raise ValueError("--pack must be the approved mods directory")

    issues = []
    paths = {}
    for name in names:
        path = inside(pack, pack / name)
        if not path.is_file():
            issues.append(f"missing pack input {name}")
            continue
        paths[name] = path
        digest = sha256(path) if args.hashes else ""
        print(f"pack input {name} {digest}".rstrip())

    create = next((path for name, path in paths.items() if name.startswith("create-")), None)
    if create is not None:
        with zipfile.ZipFile(create) as archive:
            entries = strict_json(archive.read("META-INF/jarjar/metadata.json"))["jars"]
            for entry in entries:
                nested = entry["path"]
                name = PurePosixPath(nested).name
                version = entry["version"]["artifactVersion"]
                print(f"Create embeds {name} ({version})")
                local = inside(ROOT, embedded_dir / name)
                with archive.open(nested) as stream:
                    if local.is_file() and hashlib.file_digest(stream, "sha256").hexdigest() != sha256(local):
                        issues.append(f"local library differs from Create's embedded {name}")

    for lib in re.findall(r"'META-INF/jarjar/([^']+\.jar)'", build):
        prefix = "sable-" if lib.startswith("sable-") else "create-"
        parent = next((p for n, p in paths.items() if n.startswith(prefix)), None)
        if parent:
            with zipfile.ZipFile(parent) as archive:
                data = archive.read("META-INF/jarjar/" + lib)
                digest = hashlib.sha256(data).hexdigest()
                if args.hashes:
                    print(f"embedded {lib} {digest}")
                if embedded_dir.exists() and (not (embedded_dir / lib).is_file()
                        or sha256(inside(ROOT, embedded_dir / lib)) != digest):
                    issues.append(f"extracted library missing or different: {lib}")

    return issues


def local_reference(value, namespace):
    if not isinstance(value, str) or value.startswith("#"):
        return None
    prefix = namespace + ":"
    if value.startswith(prefix):
        resource = value[len(prefix):]
        if not re.fullmatch(r"[a-z0-9_./-]+", resource) or any(
                component in ("", ".", "..") for component in resource.split("/")):
            raise ValueError(f"invalid {namespace} resource location {value!r}")
        return resource
    return None


def check_model_reference(root, namespace, source, value, folder, suffix, issues):
    try:
        resource = local_reference(value, namespace)
        if resource:
            target = inside(root, root / folder / (resource + suffix))
            if not target.is_file():
                issues.append(f"{source}: missing {folder}/{resource}{suffix}")
    except ValueError as error:
        issues.append(f"{source}: {error}")


def state_models(obj):
    if isinstance(obj, dict):
        if "model" in obj:
            yield obj["model"]
        for value in obj.values():
            yield from state_models(value)
    elif isinstance(obj, list):
        for value in obj:
            yield from state_models(value)


def assets_check(project):
    resources = ROOT / "src/main/resources"
    namespace = project["mod_id"]
    assets = resources / "assets" / namespace
    issues = []
    docs = {}
    for path in sorted(resources.rglob("*")):
        if path.suffix not in {".json", ".mcmeta"} or not path.is_file():
            continue
        label = path.relative_to(ROOT).as_posix()
        try:
            docs[path] = strict_json(inside(ROOT, path).read_text(encoding="utf-8"))
        except (UnicodeError, ValueError) as error:
            issues.append(f"{label}: {error}")

    for path, data in docs.items():
        if not path.is_relative_to(assets):
            continue
        folder = path.relative_to(assets).parts[0]
        label = path.relative_to(ROOT).as_posix()
        if folder in {"blockstates", "models"} and not isinstance(data, dict):
            issues.append(f"{label}: expected a JSON object")
            continue
        if folder == "blockstates":
            for value in state_models(data):
                check_model_reference(assets, namespace, label, value, "models", ".json", issues)
        if folder == "models":
            check_model_reference(assets, namespace, label, data.get("parent"), "models", ".json", issues)
            textures = data.get("textures", {})
            if isinstance(textures, dict):
                for value in textures.values():
                    check_model_reference(assets, namespace, label, value, "textures", ".png", issues)
            else:
                issues.append(f"{label}: expected textures to be an object")
            overrides = data.get("overrides", [])
            if isinstance(overrides, list) and all(isinstance(item, dict) for item in overrides):
                for override in overrides:
                    check_model_reference(assets, namespace, label, override.get("model"), "models", ".json", issues)
            else:
                issues.append(f"{label}: expected overrides to be a list of objects")
            for element in data.get("elements", []) if isinstance(data.get("elements"), list) else []:
                if not isinstance(element, dict) or not element.get("faces"):
                    name = element.get("name", "?") if isinstance(element, dict) else "?"
                    issues.append(f"{label}: element {name} has no faces")

    en = docs.get(assets / "lang/en_us.json")
    es = docs.get(assets / "lang/es_es.json")
    if not isinstance(en, dict) or not isinstance(es, dict):
        issues.append("expected en_us and es_es language objects")
    else:
        for missing, locale in ((en.keys() - es.keys(), "es_es"), (es.keys() - en.keys(), "en_us")):
            for key in sorted(missing):
                issues.append(f"{locale}: missing translation key {key}")

    pngs = sorted(assets.rglob("*.png"))
    for path in pngs:
        with inside(ROOT, path).open("rb") as stream:
            header = stream.read(24)
        if (len(header) != 24 or header[:16] != b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR"
                or not all(struct.unpack(">II", header[16:24]))):
            issues.append(f"{path.relative_to(ROOT).as_posix()}: invalid PNG dimensions or header")

    print(f"Checked {len(docs)} parsed JSON/metadata files and {len(pngs)} PNG headers.")
    return issues


def release_check(project):
    mod_id = project["mod_id"]
    mod_version = project["mod_version"]
    artifact = inside(ROOT, ROOT / "build/libs" / f"{mod_id}-{mod_version}.jar")
    metadata = "META-INF/neoforge.mods.toml"
    mixins = f"{mod_id}.mixins.json"
    required = {metadata, mixins, "META-INF/LICENSE", "META-INF/SOUND_CREDITS.md",
                "com/en001/bulwark/Bulwark.class", f"assets/{mod_id}/lang/en_us.json"}
    with zipfile.ZipFile(artifact) as archive:
        entries = archive.namelist()
        issue = archive.testzip()
        if issue:
            return [f"corrupt JAR member {issue}"]
        if len(entries) != len(set(entries)):
            return ["duplicate JAR members"]
        issues = [f"missing JAR member {name}" for name in sorted(required - set(entries))]
        for name in entries:
            segments = set(name.split("/"))
            if "test" in segments or "gametest" in segments or "AutoTest" in name:
                issues.append(f"test harness in runtime archive: {name}")
            if name.endswith((".class", ".toml", ".json", ".md")):
                data = archive.read(name).lower()
                if re.search(rb"(?<![a-z])[a-z]:[\\/][\w .-]+[\\/]|/(?:users|home)/[^/\s]+/", data):
                    issues.append(f"local filesystem path in {name}")
                for forbidden in (b"com/en001/bulwark/test/", b"shield_generators", b"shieldgenerators/"):
                    if forbidden in data:
                        issues.append(f"forbidden reference {forbidden!r} in {name}")
            if (name.startswith("/") or "\\" in name or ".." in segments
                    or name.lower().endswith((".jar", ".py", ".ps1"))
                    or segments.intersection({".agents", ".claude", ".codex", "AGENTS.md"})
                    or (name.endswith(".class") and not name.startswith("com/en001/bulwark/"))):
                issues.append(f"unexpected JAR member {name}")

        if metadata in entries:
            parsed = tomllib.loads(archive.read(metadata).decode("utf-8"))
            mods = [(item.get("modId"), item.get("version")) for item in parsed.get("mods", [])]
            if mods != [(mod_id, mod_version)]:
                issues.append(f"expected one mod in metadata, {mod_id} version {mod_version}")
            configured_mixins = [item.get("config") for item in parsed.get("mixins", [])]
            if configured_mixins != [mixins]:
                issues.append(f"expected metadata to register only {mixins}")
        if mixins in entries:
            strict_json(archive.read(mixins))
    print(f"{artifact.name} SHA-256 {sha256(artifact)}")
    return issues


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    deps = commands.add_parser("deps", help="report declared inputs or compare a local pack")
    deps.add_argument("--pack", type=Path, help="explicitly authorize read access to named input jars")
    deps.add_argument("--hashes", action="store_true", help="print SHA-256 for inputs")
    commands.add_parser("assets", help="check runtime JSON, local references, languages and PNG headers")
    commands.add_parser("release", help="check the exact-version build/libs artifact")
    args = parser.parse_args()
    try:
        project = properties(ROOT / "gradle.properties")
        if args.command == "deps":
            issues = dependency_check(args, project)
        elif args.command == "assets":
            issues = assets_check(project)
        else:
            issues = release_check(project)
    except (OSError, UnicodeError, ValueError, KeyError, zipfile.BadZipFile) as error:
        print(f"Could not complete {args.command}: {error}", file=sys.stderr)
        return 2

    for issue in issues:
        print(issue, file=sys.stderr)
    print(f"{args.command}: {len(issues)} issue(s)")
    return int(bool(issues))


if __name__ == "__main__":
    sys.exit(main())
