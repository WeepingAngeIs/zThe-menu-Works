"""One new hosted XTest editor resize case; reuse the candidate and all green evidence.

No game input handler, fullscreen setter, draft field, or rendering state is
invoked by the observer. Native X11 input drives the unchanged production JAR.
"""
from __future__ import annotations

import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time

import drippy_control as upstream
import production_acceptance as launcher
from capture_bootstrap import ROOT, require_hosted, utc

BASE = ROOT / "run-native-input"
OUT = ROOT / "build/native-input-evidence"
PRIOR = ROOT / "build/reused-green-handoff"
FIRST_ATTEMPT = ROOT / "build/reused-native-input-first"
FIRST_INDEX_HASH = "af14ac2ec11971266b96c619d5363bf173af5604ecf35eea2473f27dfaa5c270"
OBSERVER = ROOT / "build/native-input-acceptance/menu-works-native-input-observer.jar"
SCENARIO = "native-editor-resize"
PRODUCT_NAME = "the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar"
PRODUCT_HASH = "d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404"
PRODUCT_COMMIT = "f6f48a930d44d2d2b7336e6f466fe3e7b03f3236"
PRIOR_INDEX_HASH = "11580b10b0ed35d464a130093c8606ee6df4a7c99e9ff20295016c9b9ba86c0c"
EDITOR = "dev.anya.themenuworks.client.EditorScreen"
TITLE = "net.minecraft.client.gui.screens.TitleScreen"
FALLBACK_TITLE = "dev.anya.themenuworks.client.VanillaFallbackScreen"


def safe(path: Path) -> Path:
    path = path.absolute()
    if ".." in path.parts or not any(path.is_relative_to(p) for p in (BASE, ROOT / "build")):
        raise ValueError("Path escaped checkout-owned disposable directories")
    for parent in (path, *path.parents):
        if parent == ROOT: break
        if parent.is_symlink(): raise ValueError("Symbolic fixture/evidence path")
    return path


def digest(path: Path) -> str:
    return launcher.digest(path)


def read(path: Path):
    safe(path)
    if path.stat().st_size > 8 * 1024 * 1024: raise ValueError("Oversized JSON")
    return json.loads(path.read_text(encoding="utf-8"))


def dump(path: Path, data) -> None:
    safe(path).parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8"); temporary.replace(path)


def require(okay, detail):
    if not okay: raise AssertionError(detail)


def provenance() -> dict:
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run, "harnessCommit": commit,
            "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
            "productFile": PRODUCT_NAME, "productSha256": PRODUCT_HASH, "productCommit": PRODUCT_COMMIT,
            "artifactName": f"menu-works-native-input-evidence-{run}-{commit}"}


def verified_inputs():
    require(digest(PRIOR / "HANDOFF-INDEX.json") == PRIOR_INDEX_HASH, "Prior batch index differs")
    index = read(PRIOR / "HANDOFF-INDEX.json")
    require(index["status"] == "PASS" and index["productSha256"] == PRODUCT_HASH, "Prior batch is not the passed candidate")
    for row in index["files"]:
        path = safe(PRIOR / row["path"])
        require(path.resolve().is_relative_to(PRIOR) and path.stat().st_size == row["bytes"] and digest(path) == row["sha256"], "Prior original changed: " + row["path"])
    product = PRIOR / "libs" / PRODUCT_NAME
    require(product.stat().st_size == 193690 and digest(product) == PRODUCT_HASH, "Candidate bytes differ")
    return product, index


def prepare(product, dependencies):
    game = safe(BASE / SCENARIO)
    require(not game.exists(), "Refusing to overwrite an existing scenario")
    (game / "mods").mkdir(parents=True)
    for source in [product, OBSERVER, *dependencies]: shutil.copyfile(source, game / "mods" / source.name)
    config = game / "config"; (config / "fancymenu").mkdir(parents=True)
    (config / "fml.toml").write_text('earlyWindowControl = true\nearlyWindowProvider = "drippy_early_window"\n'
        'earlyWindowWidth = 1280\nearlyWindowHeight = 720\nearlyWindowMaximized = false\n', encoding="utf-8")
    (config / "fancymenu/options.txt").write_text("##[tutorial]\nB:show_welcome_screen = 'false';\n"
        "##[global_customizations]\nS:global_menu_music_tracks = '';\n", encoding="utf-8")
    (game / "options.txt").write_text("\n".join(["onboardAccessibility:false", "guiScale:3", "fullscreen:false",
        "enableVsync:false", "maxFps:60", "overrideWidth:1280", "overrideHeight:720", "pauseOnLostFocus:false",
        "tutorialStep:none", "narrator:0", "soundCategory_master:0.0", ""]), encoding="utf-8")
    evidence = game / "evidence"; evidence.mkdir()
    dump(evidence / "retained-inputs.json", {"dependencies": list(upstream.DEPENDENCIES)})
    dump(evidence / "fixture-scope.json", {**provenance(), "scenario": SCENARIO,
        "allFiveOriginalLoadingDependenciesRetained": True, "selectedBootstrapConfiguration": "drippy_early_window",
        "earlyProviderExercise": "Skipped; this run begins observation at the settled title and reuses prior cold-provider evidence",
        "art": "Unchanged Menu Works original builtin:orbit.gif; no private layout or copied art",
        "input": "External XTest keyboard/pointer plus X11 window size request; observer never invokes game input or changes state",
        "configuration": "Fresh disposable folder only; title starts with native/Fancy controls; no saved Menu Works layout"})
    return game, evidence


class Driver:
    def __init__(self, process, evidence):
        self.process, self.evidence = process, evidence
        self.actions, self.checks = [], []
        self.peak_rss = 0
        self.started = time.monotonic()

    def check(self, name, detail):
        self.checks.append({"name": name, "status": "PASS", "detail": detail})

    def wait(self, predicate, label, timeout=25):
        deadline = time.monotonic() + timeout
        last = {}
        while time.monotonic() < deadline:
            require(self.process.poll() is None, "Client exited while waiting for " + label)
            self.peak_rss = max(self.peak_rss, upstream.resident_kib(self.process.pid))
            status = self.evidence / "observer-result.json"
            if status.exists(): require(read(status).get("status") != "FAIL", "Observer failure: " + str(read(status).get("error")))
            path = self.evidence / "state.json"
            if path.exists():
                last = read(path)
                if time.time() * 1000 - last["epochMillis"] < 5000 and last.get("stableFrames", 0) >= 20 and last.get("overlay") == "none" and predicate(last): return last
            time.sleep(.08)
        raise TimeoutError(label + "; last=" + json.dumps({k: last.get(k) for k in ("screen", "screenTitle", "windowWidth", "windowHeight", "fullscreen", "stableFrames", "nativeKeyPresses", "nativeMousePresses", "cursorX", "cursorY", "mouseX", "mouseY", "leftMouseDown")}))

    def xdo(self, *args):
        began = time.time_ns() // 1_000_000
        subprocess.run(["xdotool", *map(str, args)], check=True, capture_output=True, timeout=8)
        self.actions.append({"epochMillis": began, "command": ["xdotool", *map(str, args)], "finishedEpochMillis": time.time_ns() // 1_000_000})
        dump(self.evidence / "native-actions.json", self.actions)

    def key(self, key): self.xdo("key", "--clearmodifiers", "--delay", 120, key)

    def click(self, state, label):
        buttons = [b for b in state["buttons"] if b["label"] == label and b["active"]]
        require(len(buttons) == 1, "Ambiguous/missing native button: " + label)
        button = buttons[0]
        self.xdo("mousemove", "--window", state["windowId"], round(button["physicalX"]), round(button["physicalY"]))
        time.sleep(.12); self.xdo("click", "1")

    def capture(self, name):
        dump(self.evidence / "capture-request.json", {"id": name})
        deadline = time.monotonic() + 10
        while time.monotonic() < deadline:
            path = self.evidence / (name + ".ack.json")
            if path.exists():
                result = read(path); require(result["uniqueSampledColors"] >= 16, "Blank capture: " + name); return result
            require(self.process.poll() is None, "Client exited before capture " + name)
            time.sleep(.05)
        raise TimeoutError("Missing final-frame capture " + name)


def editor_ok(state):
    return state["screen"] == EDITOR and state.get("editor", {}).get("assetsReady") and not state["editor"]["busy"]


def orbit_metrics(state):
    editor = state["editor"]; orbit = editor["positions"]["demo_orbit"]; box = orbit["bounds"]
    element = next(e for e in editor["draft"]["elements"] if e["id"] == "demo_orbit")
    scale = min(state["guiWidth"] / 640, state["guiHeight"] / 360)
    require(orbit["visible"] and element["anchor"] == "BOTTOM_RIGHT", "Corner animation is hidden or reanchored")
    require(abs(orbit["width"] / orbit["height"] - 1) < 1e-6, "Animation shape distorted")
    right = (state["guiWidth"] - box["x"] - box["width"]) / scale
    bottom = (state["guiHeight"] - box["y"] - box["height"]) / scale
    require(abs(right + element["x"]) < .01 and abs(bottom + element["y"]) < .01, "Normalized corner margin drifted")
    require(box["x"] >= 0 and box["y"] >= 0 and right >= 4 and bottom >= 4, "Animation clipped outside safe viewport")
    for control in editor["draft"]["elements"]:
        if control["kind"] != "BUTTON": continue
        b = editor["positions"][control["id"]]["bounds"]
        overlap = box["x"] < b["x"] + b["width"] and box["x"] + box["width"] > b["x"] and box["y"] < b["y"] + b["height"] and box["y"] + box["height"] > b["y"]
        require(not overlap, "Animation overlaps title action " + control["id"])
    return {"physical": [state["windowWidth"], state["windowHeight"]], "gui": [state["guiWidth"], state["guiHeight"]],
            "referenceRightMargin": right, "referenceBottomMargin": bottom, "shapeRatio": orbit["width"] / orbit["height"],
            "uploadedFrame": editor.get("uploadedOrbitFrame"), "bounds": box}


def exercise(driver):
    d = driver
    initial = d.wait(lambda s: s["screen"] == TITLE, "settled native title", timeout=100)
    require((initial["windowWidth"], initial["windowHeight"], initial["requestedGuiScale"]) == (1280, 720, 3), "Initial requested viewport/scale changed")
    require(not initial["fullscreen"] and not initial["monitorAttached"], "Fixture did not begin windowed")
    d.xdo("windowraise", initial["windowId"])
    d.xdo("windowfocus", "--sync", initial["windowId"])
    d.key("F8")
    editor = d.wait(editor_ok, "native F8 editor entry")
    require(editor["nativeKeyPresses"].get("297", 0) == 1, "F8 did not reach Minecraft's native keyboard handler")
    initial_hash = editor["editor"]["draftSha256"]; identity = editor["screenIdentity"]
    d.check("native-f8-entry", "Actual XTest F8 reached KeyboardHandler and opened the shared editor from retained native/Fancy title")
    orbit_metrics(editor)
    point = editor["editor"]["positions"]["demo_orbit"]
    x = round((editor["editor"]["canvasX"] + point["centerX"] * editor["editor"]["canvasScale"]) * editor["windowWidth"] / editor["guiWidth"])
    y = round((editor["editor"]["canvasY"] + point["centerY"] * editor["editor"]["canvasScale"]) * editor["windowHeight"] / editor["guiHeight"])
    d.xdo("mousemove", "--window", editor["windowId"], x, y)
    entered = d.wait(lambda s: editor_ok(s) and abs(s["cursorX"] - x) < 2 and abs(s["cursorY"] - y) < 2 and abs(s["mouseX"] - x) < 2 and abs(s["mouseY"] - y) < 2, "native pointer delivered to game coordinates")
    dump(d.evidence / "pointer-before-press.json", entered)
    d.xdo("mousedown", "1")
    pressed = d.wait(lambda s: editor_ok(s) and s["leftMouseDown"] and s["nativeMousePresses"] > entered["nativeMousePresses"], "native mouse press delivered")
    dump(d.evidence / "pointer-after-press.json", pressed)
    require(pressed["editor"].get("selected") == "demo_orbit", "Delivered native click did not select the actual orbit")
    for shift in (8, 16, 24, 32):
        d.xdo("mousemove", "--window", editor["windowId"], x - shift, y); time.sleep(.08)
    d.xdo("mouseup", "1")
    moved = d.wait(lambda s: editor_ok(s) and s["editor"].get("selected") == "demo_orbit" and s["editor"]["dirty"] and s["editor"]["draftSha256"] != initial_hash, "actual pointer drag")
    moved_hash = moved["editor"]["draftSha256"]
    captures = [d.capture("editor-moved-windowed")]
    d.check("native-unsaved-drag", {"beforeSha256": initial_hash, "movedSha256": moved_hash, "selected": "demo_orbit"})

    def preserved(s):
        return editor_ok(s) and s["screenIdentity"] == identity and s["editor"].get("selected") == "demo_orbit" and s["editor"]["dirty"] and s["editor"]["draftSha256"] == moved_hash

    d.key("F11")
    full = d.wait(lambda s: s["fullscreen"] and s["monitorAttached"] and (s["windowWidth"], s["windowHeight"]) == (1920, 1080), "actual native fullscreen")
    require(preserved(full), "Fullscreen lost the unsaved draft, selection, or editor instance")
    captures.append(d.capture("editor-fullscreen"))
    d.key("F11")
    returned = d.wait(lambda s: not s["fullscreen"] and not s["monitorAttached"] and (s["windowWidth"], s["windowHeight"]) == (1280, 720), "native windowed return")
    require(preserved(returned), "Windowed return lost unsaved editor state")
    require(returned["nativeKeyPresses"].get("300", 0) == 2, "Expected two actual KeyboardHandler F11 presses")
    captures.append(d.capture("editor-windowed-return"))
    d.check("native-f11-round-trip", "Two observed native F11 presses attached/detached the GLFW monitor; identical unsaved draft, selection and editor instance survived")

    d.xdo("windowsize", "--sync", returned["windowId"], 1024, 768)
    compact = d.wait(lambda s: (s["windowWidth"], s["windowHeight"]) == (1024, 768), "native 4:3 window resize")
    require(preserved(compact), "Aspect-ratio resize lost unsaved editor state")
    captures.append(d.capture("editor-compact-reflow"))
    metrics = [orbit_metrics(c) for c in captures]
    d.check("native-aspect-reflow", {"viewports": metrics, "draftSha256": moved_hash, "requestedGuiScale": 3})

    d.key("ctrl+z")
    undo = d.wait(lambda s: editor_ok(s) and s["editor"]["draftSha256"] == initial_hash, "native undo after all resize events")
    require(undo["screenIdentity"] == identity and undo["editor"].get("selected") == "demo_orbit", "Undo lost editor/selection")
    first = d.capture("editor-undo-animation-a")
    d.wait(lambda s: editor_ok(s) and s["frame"] > first["frame"] and s["editor"].get("uploadedOrbitFrame") != first["editor"].get("uploadedOrbitFrame"), "animation advance after native resize and undo")
    second = d.capture("editor-undo-animation-b")
    require(second["editor"].get("uploadedOrbitFrame") != first["editor"].get("uploadedOrbitFrame"), "The original capture pair did not show distinct uploaded animation frames")
    # Record observed frames; the wait and pixels are independent evidence, not a generated animation.
    d.check("undo-and-corner-recovery", {"restoredDraftSha256": initial_hash, "first": orbit_metrics(first), "second": orbit_metrics(second)})

    d.key("Escape")
    confirm = d.wait(lambda s: s["screenTitle"] == "Discard unsaved changes?", "native discard confirmation")
    d.click(confirm, "Yes")
    title = d.wait(lambda s: s["screen"] == FALLBACK_TITLE, "retained native title after discard")
    d.capture("native-title-after-resize")
    d.click(title, "Options...")
    options = d.wait(lambda s: s["screen"].endswith(".OptionsScreen"), "actual Options click after resize")
    d.capture("native-options-after-resize")
    d.click(options, "Done")
    title = d.wait(lambda s: s["screen"] == FALLBACK_TITLE, "native Done return")
    d.capture("native-title-after-options")
    require(not list((BASE / SCENARIO / "config/themenuworks").glob("*.json")), "Discard unexpectedly persisted a layout")
    d.check("native-returned-controls", "Real XTest Yes, Options and Done clicks succeeded after reflow; discard created no saved layout")
    dump(d.evidence / "capture-request.json", {"id": "finish", "finish": True})
    deadline = time.monotonic() + 10
    while not (d.evidence / "finish.ack.json").exists() and time.monotonic() < deadline: time.sleep(.05)
    require((d.evidence / "finish.ack.json").exists(), "Observer did not finish")
    d.click(title, "Quit Game")
    require(d.process.wait(timeout=25) == 0, "Native Quit did not exit cleanly")
    d.check("native-quit", "Actual Quit Game pointer action exited the production client with code zero")


def log_extract(source, destination):
    if not source.exists(): return
    lines = [line for line in source.read_text(errors="replace").splitlines() if re.search(r"themenuworks|NativeInput|inputverification|NeoForge|Launching target|ERROR|Exception|Caused by:|\s+at ", line)]
    text = "Disposable native-input fixture log extract; no user profile, authentication arguments or world data.\n" + "\n".join(lines[-350:]) + "\n"
    text = re.sub(r"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+\S+)", "[REDACTED]", text)
    safe(destination).parent.mkdir(parents=True, exist_ok=True); destination.write_text(text, encoding="utf-8")


def launch(setup, product, dependencies, *, exercise_fn=None, prepare_fn=None, driver_factory=Driver, extra_jvm=()):
    manifests, libraries, assets, asset_index = setup
    game, evidence = (prepare_fn or prepare)(product, dependencies)
    values = {"auth_player_name": "MenuWorksInputCI", "version_name": launcher.VERSION, "game_directory": str(game),
        "auth_uuid": "00000000-0000-4000-8000-000000000000", "auth_access_token": "0", "clientid": "0", "auth_xuid": "0",
        "user_type": "legacy", "version_type": "release", "assets_index_name": asset_index, "assets_root": str(assets),
        "launcher_name": "MenuWorksHostedNativeInputFixture", "launcher_version": "1", "natives_directory": str(launcher.INSTALL / "natives"),
        "library_directory": str(launcher.INSTALL / "libraries"), "classpath_separator": os.pathsep, "classpath": os.pathsep.join(libraries)}
    main = manifests[-1]["mainClass"]; game_args = launcher.arguments(manifests, "game", values)
    require(main == "cpw.mods.bootstraplauncher.BootstrapLauncher" and "forgeclient" in game_args, "Wrong production entry point")
    command = ["java", "-Xmx3G", "-Dthemenuworks.nativeinput.output=" + str(evidence), "-Dthemenuworks.nativeinput.product=" + str(game / "mods" / PRODUCT_NAME)]
    command += list(extra_jvm) + launcher.arguments(manifests, "jvm", values) + [main] + game_args
    environment = dict(os.environ)
    for name in ("MOD_CLASSES", "MOD_FOLDERS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"): environment.pop(name, None)
    errors = []
    with (game / "production.log").open("w", encoding="utf-8") as log:
        process = subprocess.Popen(command, cwd=game, env=environment, stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
        driver = driver_factory(process, evidence)
        try: (exercise_fn or exercise)(driver)
        except Exception as failure:
            errors.append(f"{type(failure).__name__}: {failure}")
            # Preserve the real failure frame when the observer/client can still render.
            try: driver.capture("failure-last-rendered")
            except Exception: pass
        finally: upstream.terminate(process)
    log_extract(game / "production.log", evidence / "production-log-extract.txt")
    observer = read(evidence / "observer-result.json") if (evidence / "observer-result.json").exists() else {}
    if observer.get("status") != "COMPLETE" or process.returncode != 0: errors.append("Observer/client did not complete cleanly")
    result = {**provenance(), "scenario": SCENARIO, "status": "PASS" if not errors else "FAIL", "errors": errors,
        "checks": driver.checks, "clientExitCode": process.returncode, "originalCaptures": len(list(evidence.glob("*.png"))),
        "elapsedMilliseconds": round((time.monotonic() - driver.started) * 1000), "peakObservedResidentKiB": driver.peak_rss,
        "measurementScope": "Whole-client RSS and scenario time including observer/input waits; not mod-only allocations or a latency benchmark",
        "productBytesUnchanged": digest(game / "mods" / PRODUCT_NAME) == PRODUCT_HASH, "earlyProviderTestRerun": False}
    dump(evidence / "outcome.json", result)
    print(json.dumps({k: result[k] for k in ("status", "originalCaptures", "clientExitCode", "errors")}), flush=True)
    require(not errors, "Native editor input case failed; original evidence retained")


def index():
    require_hosted(); safe(OUT).mkdir(parents=True, exist_ok=True); issues = []
    try:
        product, prior = verified_inputs()
        for relative in [row["path"] for row in prior["files"]] + ["HANDOFF-INDEX.json", "HANDOFF-INDEX.md"]:
            destination = safe(OUT / "reused-green-46848977553" / relative); destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(safe(PRIOR / relative), destination)
        (OUT / "libs").mkdir(exist_ok=True); shutil.copyfile(product, OUT / "libs" / PRODUCT_NAME)
    except Exception as failure: issues.append("Prior evidence verification: " + str(failure))
    diagnostic_captures = 0
    try:
        require(digest(FIRST_ATTEMPT / "NATIVE-INPUT-INDEX.json") == FIRST_INDEX_HASH, "First attempt index changed")
        first = read(FIRST_ATTEMPT / "NATIVE-INPUT-INDEX.json")
        require(first["runId"] == "46933671224" and first["scenario"]["status"] == "FAIL", "Wrong first attempt attribution")
        for row in first["files"]:
            source = safe(FIRST_ATTEMPT / row["path"])
            require(source.resolve().is_relative_to(FIRST_ATTEMPT) and digest(source) == row["sha256"], "First attempt bytes changed")
            if not row["path"].startswith(SCENARIO + "/"): continue
            destination = safe(OUT / "attempt-46933671224" / row["path"]); destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, destination)
            if source.suffix == ".png": diagnostic_captures += 1
        shutil.copyfile(FIRST_ATTEMPT / "NATIVE-INPUT-INDEX.json", OUT / "attempt-46933671224/source-index.json")
        dump(OUT / "attempt-46933671224/provenance.json", {"runId": "46933671224", "artifactId": "15636897155",
            "harnessCommit": "6a05528bacc0d5b355452d9624add22053ac2355", "status": "FAIL",
            "scope": "Original pointer-routing failure after passing native F8 entry; not a passing resize result",
            "copiedScope": "Only that run's new scenario files; its prior green batch is preserved at this artifact's reused-green-46848977553/",
            "sourceIndexSha256": FIRST_INDEX_HASH})
    except Exception as failure: issues.append("Original diagnostic preservation: " + str(failure))
    evidence = BASE / SCENARIO / "evidence"
    allowed = {"outcome.json", "observer-result.json", "state.json", "native-actions.json", "fixture-scope.json", "retained-inputs.json", "production-log-extract.txt", "pointer-before-press.json", "pointer-after-press.json"}
    for path in sorted(evidence.glob("*")):
        if not path.is_file() or path.is_symlink() or path.stat().st_size > 8 * 1024 * 1024: continue
        if path.name not in allowed and not path.name.endswith(".capture.json") and path.suffix != ".png": continue
        destination = safe(OUT / SCENARIO / path.name); destination.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(path, destination)
    for source, name in ((ROOT / "build/drippy-control/dependencies.lock.json", "original-dependencies.lock.json"), (ROOT / "build/production-smoke/installation.json", "production-installation.json")):
        if source.exists(): shutil.copyfile(source, OUT / name)
    outcome = read(evidence / "outcome.json") if (evidence / "outcome.json").exists() else {"status": "MISSING"}
    if outcome["status"] != "PASS": issues.append("New native input case did not pass")
    files = [{"path": str(p.relative_to(OUT)), "bytes": p.stat().st_size, "sha256": digest(p)} for p in sorted(OUT.rglob("*")) if p.is_file() and p.name not in {"NATIVE-INPUT-INDEX.json", "NATIVE-INPUT-INDEX.md"}]
    result = {**provenance(), "status": "PASS" if not issues else "INCOMPLETE_OR_FAILED", "issues": issues, "createdUtc": utc(),
        "scenario": outcome, "newOriginalCaptures": outcome.get("originalCaptures", 0), "reusedOriginalCaptures": 208, "diagnosticOriginalCaptures": diagnostic_captures,
        "reusedRun": "46848977553", "reusedArtifact": "15589225852", "priorIndexSha256": PRIOR_INDEX_HASH, "files": files,
        "limits": ["Native XTest input in an actual production Minecraft client on hosted Xvfb; no Windows/DPI or physical-driver certification",
            "One editor fullscreen/aspect resize case; prior cold-provider and reload/audio exercises reused without rerunning",
            "Generic original orbit only; current private Unyielding layouts, Miku asset and music settings are not imported or verified",
            "No new product/headless regression suite; previous unit results retain their actual run and have no screenshots",
            "FancyMenu, both Drippy components, Konkrete and Melody retained; no removal recommendation"],
        "excluded": ["Private art/music", "player/world data", "full profiles", "dependency or observer JARs", "credentials"]}
    dump(OUT / "NATIVE-INPUT-INDEX.json", result)
    (OUT / "NATIVE-INPUT-INDEX.md").write_text("\n".join(["# Menu Works native editor resize evidence", "", f"Status: **{result['status']}**",
        f"Run: {result['runUrl']}", f"Harness: `{result['harnessCommit']}`", f"Unchanged product source: `{PRODUCT_COMMIT}`",
        f"Candidate: `{PRODUCT_NAME}` / `{PRODUCT_HASH}`", "", "New PNGs are original whole framebuffer captures from the native-editor-resize scenario. Each has a capture JSON with exact dimensions, actual input counts, draft hash and run/commit.",
        "All 208 earlier original captures and their logs/provenance are preserved byte-for-byte under reused-green-46848977553; none was rerun or attributed to the new case.", "", "## Scope limits", ""] + ["- " + s for s in result["limits"]]) + "\n", encoding="utf-8")
    print(json.dumps({k: result[k] for k in ("status", "newOriginalCaptures", "reusedOriginalCaptures", "issues")}), flush=True)
    require(not issues, "Incomplete native input evidence")


def main():
    require_hosted()
    if sys.argv[1:] == ["index"]: index(); return
    require(os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted", "Standard hosted runner only")
    product, _ = verified_inputs()
    safe(BASE).mkdir(parents=True, exist_ok=True); require(not any(BASE.iterdir()), "Fresh fixture required")
    launcher.BASE = BASE; launcher.INSTALL = BASE / "installation"; launcher.provenance = provenance
    upstream.BASE = BASE / "original-dependencies"; upstream.provenance = provenance
    setup = launcher.setup()
    require(digest(launcher.INSTALL / "installer.jar") == "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a", "Official installer differs from approved pin")
    dependencies = upstream.download_dependencies()
    launch(setup, product, dependencies)


if __name__ == "__main__": main()
