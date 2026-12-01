"""Launch the exact packaged artifact in disposable, hosted-only production clients.

The observer JAR is test instrumentation, never part of the delivered product. The
launcher follows the public Mojang version manifests and NeoForge installer. It
does not use Gradle's development launch target, class folders, or a real profile.
"""
from __future__ import annotations

from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import time
import urllib.request
import zipfile

from capture_bootstrap import (ROOT, BOOTSTRAP_TITLE, bootstrap_window,
                               command_text, provenance, require_hosted, utc,
                               window_title)

MC = "1.21.1"
NF = "21.1.249"
VERSION = "neoforge-" + NF
SCENARIOS = ("normal", "restart", "missing", "corrupt", "bad-layout", "stock-control")
BASE = ROOT / "run-production"
INSTALL = BASE / "installation"


def safe(path: Path) -> Path:
    path = path.absolute()
    if not path.is_relative_to(BASE) and not path.is_relative_to(ROOT / "build"):
        raise ValueError("Production fixture path left this checkout's disposable directories")
    for parent in (path, *path.parents):
        if parent == ROOT:
            break
        if parent.is_symlink():
            raise ValueError("Production fixture path contains a symbolic link")
    if not path.resolve().is_relative_to(ROOT):
        raise ValueError("Production fixture path escaped checkout")
    return path


def dump(path: Path, value: dict) -> None:
    safe(path).parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def digest(path: Path, algorithm: str = "sha256") -> str:
    h = hashlib.new(algorithm)
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def fetch(url: str, destination: Path, sha1: str | None = None,
          cap: int = 160 * 1024 * 1024) -> Path:
    safe(destination)
    if destination.is_file() and (not sha1 or digest(destination, "sha1") == sha1):
        return destination
    if not url.startswith("https://"):
        raise ValueError("Only manifest HTTPS download locations are accepted")
    destination.parent.mkdir(parents=True, exist_ok=True)
    temporary = destination.with_name(destination.name + ".download")
    for attempt in range(3):
        try:
            with urllib.request.urlopen(url, timeout=45) as response, temporary.open("wb") as stream:
                size = 0
                while block := response.read(1024 * 1024):
                    size += len(block)
                    if size > cap:
                        raise ValueError("Official dependency download exceeded its cap")
                    stream.write(block)
            if sha1 and digest(temporary, "sha1") != sha1:
                raise ValueError("Official dependency SHA-1 did not match manifest")
            temporary.replace(destination)
            return destination
        except Exception:
            temporary.unlink(missing_ok=True)
            if attempt == 2:
                raise
            time.sleep(attempt + 1)
    raise AssertionError("Unreachable")


def fetch_json(url: str, destination: Path, sha1: str | None = None) -> dict:
    return json.loads(fetch(url, destination, sha1, 12 * 1024 * 1024).read_text(encoding="utf-8"))


def setup() -> tuple[list[dict], list[str], Path, str]:
    safe(BASE).mkdir(parents=True, exist_ok=True)
    marker = BASE / ".menu-works-hosted-production"
    run = os.environ["GITHUB_RUN_ID"]
    if marker.exists() and marker.read_text().strip() != run:
        raise ValueError("Disposable production directory belongs to a different run")
    if not marker.exists() and any(BASE.iterdir()):
        raise ValueError("Refusing an unmarked nonempty production directory")
    marker.write_text(run + "\n")
    INSTALL.mkdir(parents=True, exist_ok=True)
    installer_url = f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{NF}/neoforge-{NF}-installer.jar"
    checksum_file = fetch(installer_url + ".sha1", INSTALL / "installer.sha1", cap=512)
    expected = checksum_file.read_text().strip().split()[0]
    if not re.fullmatch(r"[0-9a-fA-F]{40}", expected):
        raise ValueError("Invalid official installer checksum")
    installer = fetch(installer_url, INSTALL / "installer.jar", expected.lower())
    child_path = INSTALL / "versions" / VERSION / (VERSION + ".json")
    if not child_path.is_file():
        (INSTALL / "launcher_profiles.json").write_text("{}\n")
        with (INSTALL / "install.log").open("w") as log:
            completed = subprocess.run(["java", "-jar", str(installer), "--install-client", str(INSTALL)],
                                       cwd=INSTALL, stdout=log, stderr=subprocess.STDOUT, timeout=360)
        if completed.returncode != 0:
            print((INSTALL / "install.log").read_text(errors="replace")[-20000:])
            raise RuntimeError("Official NeoForge client installer failed")
    child = json.loads(child_path.read_text())
    if child.get("inheritsFrom") != MC:
        raise ValueError("Unexpected Minecraft version in installed NeoForge manifest")
    catalog = fetch_json("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json", INSTALL / "version-catalog.json")
    version = next(row for row in catalog["versions"] if row["id"] == MC)
    parent_path = INSTALL / "versions" / MC / (MC + ".json")
    parent = fetch_json(version["url"], parent_path, version["sha1"])
    manifests = [parent, child]
    libraries = []
    seen = set()
    for manifest in reversed(manifests):
        for item in manifest.get("libraries", []):
            if not allowed(item):
                continue
            coordinate = item["name"].split(":")
            identity = tuple(coordinate[:2] + coordinate[3:])
            if identity in seen:
                continue
            seen.add(identity)
            artifact = item.get("downloads", {}).get("artifact")
            if artifact:
                path = safe(INSTALL / "libraries" / artifact["path"])
                fetch(artifact["url"], path, artifact.get("sha1"))
            else:
                group, name, version_name, *classifier = coordinate
                extension = "jar"
                if "@" in version_name:
                    version_name, extension = version_name.split("@", 1)
                file_name = name + "-" + version_name + ("-" + classifier[0] if classifier else "") + "." + extension
                relative = "/".join([group.replace(".", "/"), name, version_name, file_name])
                path = safe(INSTALL / "libraries" / relative)
                if not path.is_file():
                    fetch(item.get("url", "https://libraries.minecraft.net/").rstrip("/") + "/" + relative, path)
            libraries.append(str(path))
            # Older launcher manifests specify extracted natives; current 1.21.1
            # LWJGL native classifiers are ordinary classpath entries instead.
            native_key = item.get("natives", {}).get("linux")
            if native_key:
                native_key = native_key.replace("${arch}", "64")
                native = item["downloads"]["classifiers"][native_key]
                native_jar = fetch(native["url"], INSTALL / "libraries" / native["path"], native.get("sha1"))
                with zipfile.ZipFile(native_jar) as archive:
                    for member in archive.infolist():
                        if member.is_dir() or member.filename.startswith("META-INF/"):
                            continue
                        target = safe(INSTALL / "natives" / member.filename)
                        target.parent.mkdir(parents=True, exist_ok=True)
                        target.write_bytes(archive.read(member))
    client = parent["downloads"]["client"]
    client_jar = fetch(client["url"], INSTALL / "versions" / VERSION / (VERSION + ".jar"), client["sha1"])
    libraries.append(str(client_jar))
    (INSTALL / "natives").mkdir(exist_ok=True)
    asset_index = parent["assetIndex"]
    assets = None
    # Reuse only this job's dependency cache, never a launcher/profile directory.
    cache = Path(os.environ.get("GRADLE_USER_HOME", str(Path.home() / ".gradle"))) / "caches"
    for properties in sorted((ROOT / "build").rglob("*asset*.properties")):
        values = dict(re.findall(r"^([^#!\s=]+)=(.*)$", properties.read_text(errors="replace"), re.MULTILINE))
        candidate = Path(values.get("assets_root", "__missing__").replace("\\:", ":"))
        if candidate.is_absolute() and candidate.resolve().is_relative_to(cache.resolve()):
            index = candidate / "indexes" / (asset_index["id"] + ".json")
            if index.is_file() and digest(index, "sha1") == asset_index["sha1"]:
                assets = candidate
                break
    if assets is None:
        for index in cache.glob("neoformruntime/**/indexes/" + asset_index["id"] + ".json"):
            if digest(index, "sha1") == asset_index["sha1"]:
                assets = index.parent.parent
                break
    if assets is None:
        assets = INSTALL / "assets"
        index = fetch_json(asset_index["url"], assets / "indexes" / (asset_index["id"] + ".json"), asset_index["sha1"])
        hashes = {value["hash"] for value in index["objects"].values()}
        def asset(h: str) -> None:
            fetch("https://resources.download.minecraft.net/" + h[:2] + "/" + h,
                  assets / "objects" / h[:2] / h, h, cap=32 * 1024 * 1024)
        with ThreadPoolExecutor(max_workers=16) as pool:
            list(pool.map(asset, sorted(hashes)))
    dump(ROOT / "build/production-smoke/installation.json", {
        **provenance(), "minecraft": MC, "neoforge": NF,
        "installerUrl": installer_url, "installerSha256": digest(installer),
        "minecraftManifestSha1": version["sha1"], "libraryCount": len(libraries),
        "assetIndex": asset_index["id"], "launchMainClass": child["mainClass"],
        "scope": "Official production installer in a disposable hosted workspace; synthetic offline identity"})
    return manifests, libraries, assets, asset_index["id"]


def allowed(item: dict) -> bool:
    if "rules" not in item:
        return True
    result = False
    for rule in item["rules"]:
        os_rule = rule.get("os", {})
        match = os_rule.get("name", "linux") == "linux" and os_rule.get("arch", "x86_64") in {"x86_64", "amd64"}
        if "version" in os_rule:
            match = match and re.search(os_rule["version"], os.uname().release) is not None
        # No quick-play, demo, custom resolution or other launcher features.
        match = match and not any(bool(value) for value in rule.get("features", {}).values())
        if match:
            result = rule["action"] == "allow"
    return result


def arguments(manifests: list[dict], kind: str, replacements: dict) -> list[str]:
    result = []
    for manifest in manifests:
        for item in manifest.get("arguments", {}).get(kind, []):
            if isinstance(item, str):
                values = [item]
            elif allowed(item):
                values = item["value"] if isinstance(item["value"], list) else [item["value"]]
            else:
                continue
            for value in values:
                expanded = re.sub(r"\$\{([^}]+)}", lambda match: replacements[match[1]], value)
                result.append(expanded)
    return result


def prepare(scenario: str, product: Path, observer: Path) -> tuple[Path, Path]:
    game = safe(BASE / scenario)
    if game.exists():
        raise ValueError("Refusing to overwrite a completed production scenario")
    config = game / "config/themenuworks"
    (config / "assets").mkdir(parents=True)
    if scenario == "restart":
        previous = BASE / "normal/config/themenuworks"
        if not (previous / "bootstrap-layout.json").is_file():
            raise ValueError("Normal production case did not save bootstrap layout")
        shutil.copytree(previous, config, dirs_exist_ok=True)
    for source in (product, observer):
        (game / "mods").mkdir(exist_ok=True)
        shutil.copyfile(source, game / "mods" / source.name)
    (game / "options.txt").write_text("\n".join([
        "onboardAccessibility:false", "guiScale:2", "fullscreen:false", "enableVsync:false",
        "maxFps:60", "pauseOnLostFocus:false", "tutorialStep:none", "narrator:0",
        "soundCategory_master:0.0", "skipMultiplayerWarning:false", ""]))
    provider = "fmlearlywindow" if scenario == "stock-control" else "menuworks_early"
    (game / "config/fml.toml").write_text("\n".join([
        "earlyWindowControl = true", 'earlyWindowProvider = "' + provider + '"',
        "earlyWindowWidth = 854", "earlyWindowHeight = 480", "earlyWindowFBScale = 1",
        "earlyWindowMaximized = false", ""]))
    if scenario == "bad-layout":
        (config / "bootstrap-layout.json").write_text('{"version":2,"phase":"BOOTSTRAP","elements":[')
    elif scenario in {"missing", "corrupt"}:
        name = "missing-early.png" if scenario == "missing" else "corrupt-early.gif"
        elements = [
            {"id": "progress", "kind": "PROGRESS", "anchor": "CENTER", "x": 0, "y": 12,
             "width": 280, "height": 16, "keepAspect": False},
            {"id": "status", "kind": "STATUS", "anchor": "CENTER", "x": 0, "y": 38,
             "width": 300, "height": 18, "keepAspect": False},
            {"id": "bad-asset", "kind": "IMAGE", "anchor": "BOTTOM_RIGHT", "x": -16, "y": -16,
             "width": 72, "height": 72, "asset": name}]
        dump(config / "bootstrap-layout.json", {"version": 2, "phase": "BOOTSTRAP", "name": "CI early " + scenario, "elements": elements})
        if scenario == "corrupt":
            (config / "assets" / name).write_bytes(b"GIF89a intentionally corrupt hosted fixture")
    evidence = game / "evidence"
    evidence.mkdir()
    return game, evidence


def launch(scenario: str, manifests: list[dict], libraries: list[str], assets: Path,
           index: str, product: Path, observer: Path) -> None:
    game, evidence = prepare(scenario, product, observer)
    values = {"auth_player_name": "MenuWorksCI", "version_name": VERSION,
              "game_directory": str(game), "auth_uuid": "00000000-0000-4000-8000-000000000000",
              "auth_access_token": "0", "clientid": "0", "auth_xuid": "0", "user_type": "legacy",
              "version_type": "release", "assets_index_name": index, "assets_root": str(assets),
              "launcher_name": "MenuWorksHostedAcceptance", "launcher_version": "1",
              "natives_directory": str(INSTALL / "natives"), "library_directory": str(INSTALL / "libraries"),
              "classpath_separator": os.pathsep, "classpath": os.pathsep.join(libraries)}
    main = manifests[-1]["mainClass"]
    if main != "cpw.mods.bootstraplauncher.BootstrapLauncher":
        raise ValueError("Expected official production BootstrapLauncher")
    game_args = arguments(manifests, "game", values)
    if "forgeclient" not in game_args or any("devlaunch" in arg.lower() for arg in game_args):
        raise ValueError("Only production forgeclient can validate this packaged artifact")
    command = ["java", "-Xmx3G", "-Dthemenuworks.ci=true",
               "-Dthemenuworks.production.scenario=" + scenario,
               "-Dthemenuworks.evidence.dir=" + str(evidence),
               "-Dthemenuworks.expectedJar=" + str(game / "mods" / product.name),
               "-Dthemenuworks.expectedSha256=" + digest(product)]
    command += arguments(manifests, "jvm", values) + [main] + game_args
    environment = dict(os.environ)
    for name in ("MOD_CLASSES", "MOD_FOLDERS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"):
        environment.pop(name, None)
    metadata = {**provenance(), "scenario": scenario, "status": "NOT_CAPTURED",
                "scope": "actual packaged production early bootstrap" if scenario != "stock-control" else "stock negative control; not custom-provider proof",
                "jar": product.name, "jarSha256": digest(product), "observerSha256": digest(observer),
                "captureMethod": "Original external X11 window pixels; no crop, overlay, retouch or injected client delay",
                "expectedProvider": "fmlearlywindow" if scenario == "stock-control" else "menuworks_early",
                "attempts": 0, "phaseRacesRejected": 0, "peakObservedResidentKiB": 0,
                "memoryScope": "Sampled Linux process RSS including the full game, Java and renderer; not mod-only retained memory",
                "startedUtc": utc()}
    raw_log = game / "production.log"
    started = time.monotonic()
    temporary = evidence / "capture.tmp.png"
    with raw_log.open("w") as log:
        process = subprocess.Popen(command, cwd=game, env=environment, stdout=log,
                                   stderr=subprocess.STDOUT, start_new_session=True)
        try:
            while process.poll() is None and time.monotonic() - started < 220:
                try:
                    status = Path(f"/proc/{process.pid}/status").read_text()
                    sample = re.search(r"^VmRSS:\s+(\d+)\s+kB", status, re.MULTILINE)
                    if sample:
                        metadata["peakObservedResidentKiB"] = max(metadata["peakObservedResidentKiB"], int(sample[1]))
                except OSError:
                    pass
                if metadata["status"] != "CAPTURED":
                    try:
                        breadcrumb = evidence / "bootstrap.json"
                        state = json.loads(breadcrumb.read_text()) if breadcrumb.is_file() else {}
                        custom = scenario in {"normal", "restart"}
                        ready = ((state.get("customEarlyFrames", 0) >= 3 and not state.get("failed")) if custom
                                 else state.get("failed") is True)
                        if scenario == "stock-control":
                            ready = True
                        ready = ready and not state.get("handedOff", False) and not state.get("handoffStarted", False)
                        window = bootstrap_window() if ready else None
                        if window is not None and window_title(window) == BOOTSTRAP_TITLE:
                            metadata["attempts"] += 1
                            subprocess.run(["import", "-silent", "-window", window, str(temporary)],
                                           cwd=ROOT, timeout=3, check=True, capture_output=True)
                            after = window_title(window)
                            state_after = json.loads(breadcrumb.read_text()) if breadcrumb.is_file() else {}
                            raced = state_after.get("handoffStarted", False) or state_after.get("handedOff", False)
                            raced = raced or (custom and (state_after.get("failed", False) or state_after.get("customEarlyFrames", 0) < 3))
                            if after != BOOTSTRAP_TITLE or raced:
                                metadata["phaseRacesRejected"] += 1
                            else:
                                w, h, colors = map(int, command_text(["identify", "-format", "%w %h %k", str(temporary)]).split())
                                if 0 < w <= 4096 and 0 < h <= 4096 and colors >= 16 and temporary.stat().st_size < 24 * 1024 * 1024:
                                    filename = "early-custom.png" if custom else "stock-negative-control.png" if scenario == "stock-control" else "early-native-fallback.png"
                                    capture = evidence / filename
                                    temporary.replace(capture)
                                    metadata.update({"status": "CAPTURED", "screenshot": filename,
                                                     "width": w, "height": h, "uniqueColors": colors,
                                                     "sha256": digest(capture), "capturedUtc": utc(),
                                                     "millisecondsFromProcessStart": round((time.monotonic()-started)*1000),
                                                     "windowTitleBefore": BOOTSTRAP_TITLE, "windowTitleAfter": after,
                                                     "providerSnapshotBeforeCapture": state,
                                                     "providerSnapshotAfterCapture": state_after})
                    except (OSError, ValueError, subprocess.SubprocessError) as error:
                        metadata["lastObserverErrorType"] = type(error).__name__
                time.sleep(0.05 if metadata["status"] != "CAPTURED" else 0.2)
            if process.poll() is None:
                metadata["clientTimedOut"] = True
                os.killpg(process.pid, signal.SIGTERM)
                try:
                    process.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    os.killpg(process.pid, signal.SIGKILL)
                    process.wait(timeout=5)
        finally:
            if process.poll() is None:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait(timeout=5)
            temporary.unlink(missing_ok=True)
            metadata["clientExitCode"] = process.returncode
            metadata["elapsedMilliseconds"] = round((time.monotonic()-started)*1000)
            metadata["finishedUtc"] = utc()
    dump(evidence / "bootstrap-capture.json", metadata)
    lines = raw_log.read_text(errors="replace").splitlines()
    selected = [line for line in lines if re.search(r"MenuWorks|Menu Works|menuworks|ImmediateWindowProvider|FMLLoader|ModLauncher|Loading target|ERROR|Exception|Caused by:", line)]
    (evidence / "production-log-extract.txt").write_text(
        "Labelled log extract from a disposable synthetic production client. Unrelated launcher/account logs are excluded.\n"
        + "\n".join(selected[-300:]) + "\n")
    destination = safe(ROOT / "build/production-smoke" / scenario)
    shutil.copytree(evidence, destination)
    result_file = evidence / "production-result.json"
    result = json.loads(result_file.read_text()) if result_file.is_file() else {}
    print("Production", scenario, "exit", process.returncode, "capture", metadata["status"], "result", result.get("status", "MISSING"), flush=True)
    if process.returncode != 0 or result.get("status") != "PASS" or metadata["status"] != "CAPTURED":
        print("\n".join(lines[-160:]), flush=True)
        raise RuntimeError("Production scenario failed: " + scenario)


def main() -> None:
    require_hosted()
    for name in ("java", "xwininfo", "import", "identify"):
        if not shutil.which(name):
            raise ValueError("Missing hosted dependency: " + name)
    jars = list((ROOT / "build/libs").glob("*.jar"))
    observers = list((ROOT / "build/acceptance").glob("*.jar"))
    if len(jars) != 1 or len(observers) != 1:
        raise ValueError("Exactly one product JAR and one separately excluded observer are required")
    manifests, libraries, assets, index = setup()
    for scenario in SCENARIOS:
        launch(scenario, manifests, libraries, assets, index, jars[0], observers[0])


if __name__ == "__main__":
    main()
