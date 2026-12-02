"""Focused native-input check for our toolbar safe area; never changes legacy mods."""
from __future__ import annotations

import io
import json
import math
import os
from pathlib import Path
import shutil
import struct
import sys
import time
import zipfile

import native_input_control as native
from capture_bootstrap import ROOT, require_hosted, utc

PRIOR = ROOT / "build/reused-native-green"
OUT = ROOT / "build/toolbar-evidence"
SCENARIO = "toolbar-safe-area"
PRIOR_HASH = "03eca59434294a4f066f427fd29ea1e6450eccc6296bb27545a2f919d713c886"
OLD_PRODUCT_HASH = "d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404"
OLD_PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar"
PACKAGE = ROOT / "build/package-report.json"
BUILT = ROOT / "build/reused-toolbar-build"
BUILD_COMMIT = "03401e489396894a8f93d75aaed1fffffb80705e"
BUILD_RUN = "46941167643"
BUILD_INDEX_HASH = "c9489f1a93ac6b690a73602a4f0d9e4882bbfa8f673efd26305871ec48490261"
PRODUCT_HASH = "89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e"
require, read, dump, digest = native.require, native.read, native.dump, native.digest


def provenance():
    package = read(PACKAGE) if PACKAGE.exists() else {}
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run, "harnessCommit": commit,
        "productCommit": BUILD_COMMIT, "productBuildRunId": BUILD_RUN, "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "productFile": package.get("product"), "productSha256": package.get("sha256"),
        "artifactName": f"menu-works-toolbar-evidence-{run}-{commit}"}


def verify_prior():
    require(digest(PRIOR / "NATIVE-INPUT-INDEX.json") == PRIOR_HASH, "Previous batch index changed")
    prior = read(PRIOR / "NATIVE-INPUT-INDEX.json")
    require(prior["status"] == "PASS" and prior["runId"] == "46934142009", "Wrong previous passing run")
    for row in prior["files"]:
        source = native.safe(PRIOR / row["path"])
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"] and digest(source) == row["sha256"], "Changed original: " + row["path"])
    require(digest(PRIOR / "libs" / OLD_PRODUCT) == OLD_PRODUCT_HASH, "Previous product changed")
    return prior


def package_entries(path):
    entries = {}
    with zipfile.ZipFile(path) as outer:
        for name in outer.namelist():
            if not name.endswith("/") and name != "META-INF/themenuworks/game.jar": entries["outer/" + name] = outer.read(name)
        with zipfile.ZipFile(io.BytesIO(outer.read("META-INF/themenuworks/game.jar"))) as inner:
            for name in inner.namelist():
                if not name.endswith("/"): entries["client/" + name] = inner.read(name)
    return entries


def without_line_numbers(data):
    """Read classfile structure and blank only source line numbers, never bytecode."""
    result = bytearray(data); names = {}; tables = 0
    u2 = lambda at: struct.unpack_from(">H", data, at)[0]
    u4 = lambda at: struct.unpack_from(">I", data, at)[0]
    require(data[:4] == b"\xca\xfe\xba\xbe", "Not a classfile")
    pos, index = 10, 1
    while index < u2(8):
        tag = data[pos]; pos += 1
        if tag == 1:
            size = u2(pos); pos += 2; names[index] = data[pos:pos + size]; pos += size
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18): pos += 4
        elif tag in (5, 6): pos += 8; index += 1
        elif tag in (7, 8, 16, 19, 20): pos += 2
        elif tag == 15: pos += 3
        else: raise AssertionError("Unknown constant-pool tag")
        index += 1
    def attributes(at):
        nonlocal tables
        count = u2(at); at += 2
        for _ in range(count):
            name, size = names[u2(at)], u4(at + 2); start = at + 6; end = start + size
            require(end <= len(data), "Attribute outside classfile")
            if name == b"LineNumberTable":
                count_lines = u2(start); require(size == 2 + count_lines * 4, "Invalid line table")
                for line in range(count_lines):
                    offset = start + 2 + line * 4 + 2
                    result[offset:offset + 2] = b"\0\0"
                tables += 1
            elif name == b"Code":
                nested = start + 8 + u4(start + 4)
                nested += 2 + u2(nested) * 8
                require(attributes(nested) == end, "Code attributes did not consume exact boundary")
            at = end
        return at
    pos += 6
    pos += 2 + u2(pos) * 2
    for _ in range(2):  # fields and methods
        count = u2(pos); pos += 2
        for _ in range(count): pos = attributes(pos + 6)
    require(attributes(pos) == len(data), "Unparsed classfile bytes")
    return bytes(result), tables


def stage_built_candidate():
    require(digest(BUILT / "TOOLBAR-INDEX.json") == BUILD_INDEX_HASH, "Initial build index changed")
    initial = read(BUILT / "TOOLBAR-INDEX.json")
    require(initial["runId"] == BUILD_RUN and initial["newOriginalCaptures"] == 0, "Wrong build-only attempt")
    for row in initial["files"]:
        source = native.safe(BUILT / row["path"])
        require(source.resolve().is_relative_to(BUILT) and source.stat().st_size == row["bytes"] and digest(source) == row["sha256"], "Initial artifact changed: " + row["path"])
    package = read(BUILT / "package-report.json")
    require(package["status"] == "PASS" and package["commit"] == BUILD_COMMIT and package["runId"] == BUILD_RUN, "Wrong original build")
    product = BUILT / "libs" / package["product"]
    require(product.stat().st_size == 195141 and digest(product) == PRODUCT_HASH == package["sha256"], "Exact built JAR changed")
    (ROOT / "build/libs").mkdir(parents=True, exist_ok=True)
    shutil.copyfile(product, ROOT / "build/libs" / product.name)
    shutil.copyfile(BUILT / "package-report.json", PACKAGE)
    shutil.copyfile(BUILT / "SHA256SUMS.txt", ROOT / "build/SHA256SUMS.txt")


def verify_candidate():
    verify_prior()
    package = read(PACKAGE)
    require(package["status"] == "PASS" and package["version"] == "0.3.0-beta.3", "Wrong candidate package")
    require(package["commit"] == BUILD_COMMIT and package["runId"] == BUILD_RUN and package["sha256"] == PRODUCT_HASH, "Candidate provenance mismatch")
    product = ROOT / "build/libs" / package["product"]
    require(product.stat().st_size == package["bytes"] and digest(product) == package["sha256"], "Packaged bytes changed")
    before, after = package_entries(PRIOR / "libs" / OLD_PRODUCT), package_entries(product)
    changed = sorted(name for name in set(before) | set(after) if before.get(name) != after.get(name))
    allowed = {"outer/META-INF/MANIFEST.MF", "client/META-INF/MANIFEST.MF", "client/META-INF/neoforge.mods.toml"}
    allowed.update("client/dev/anya/themenuworks/client/" + name + ".class" for name in
        ("ClientRuntime", "EditorScreen", "WorksTitleScreen", "OwnControlSafeArea"))
    debug_only = []
    for name in sorted(set(changed) - allowed):
        require(name.startswith("client/dev/anya/themenuworks/client/EditorScreen$") or name == "client/dev/anya/themenuworks/client/WorksTitleScreen$ElementButton.class", "Change escaped own editor/control class: " + name)
        old_normalized, old_tables = without_line_numbers(before[name])
        new_normalized, new_tables = without_line_numbers(after[name])
        require(old_normalized == new_normalized and old_tables == new_tables, "Nested class differs beyond source line numbers: " + name)
        debug_only.append({"path": name, "lineNumberTables": new_tables, "onlySourceLineNumbersChanged": True})
    require("client/dev/anya/themenuworks/client/OwnControlSafeArea.class" in changed, "Safe-area helper missing")
    dump(ROOT / "build/toolbar-package-diff.json", {**provenance(), "status": "PASS", "previousProductSha256": OLD_PRODUCT_HASH,
        "changedEntries": changed, "sourceLineMetadataOnly": debug_only, "unchangedEntries": sorted(name for name in before if before[name] == after.get(name)),
        "scope": "Only three control classes, the new helper, version metadata and verified source-line-number metadata in their nested classes differ; early provider, later loading overlay, shared geometry, renderer and assets remain byte-identical"})
    return product, package


def safe_controls(state):
    bar = state["fancyToolbar"]
    require(bar["visible"] and bar["expanded"], "FancyMenu toolbar was hidden or collapsed")
    height = bar["heightGui"]
    measurements = {"window": [state["windowWidth"], state["windowHeight"]], "guiScale": state["guiScale"],
        "fancyHeightGui": height, "fancyHeightPhysical": bar["heightPhysical"]}
    if state["screen"] == native.EDITOR:
        editor = state["editor"]
        require(editor["safeTop"] == math.ceil(height), "Inset did not use the live FancyMenu GUI-adjusted height")
        heading = editor["safeTop"] + (7 if editor["preview"] else 5)
        require(heading >= height + 4, "Our heading/banner overlaps the retained toolbar")
        if not editor["preview"]:
            for button in state["buttons"]:
                require(button["y"] >= height + 4, "Our clickable control overlaps FancyMenu: " + button["label"])
        measurements.update(headingGuiY=heading, headingPhysicalY=heading * state["guiScale"], safeTop=editor["safeTop"])
    else:
        button = next(b for b in state["buttons"] if b["label"] == "Menu Works")
        require(button["y"] >= height + 4, "Title shortcut overlaps the retained toolbar")
        measurements.update(shortcutGuiY=button["y"], shortcutPhysicalY=button["y"] * state["guiScale"])
    return measurements


class PointerDriver(native.Driver):
    def click(self, state, label):
        buttons = [b for b in state["buttons"] if b["label"] == label and b["active"]]
        require(len(buttons) == 1, "Ambiguous/missing native control: " + label)
        button = buttons[0]; x, y = round(button["physicalX"]), round(button["physicalY"])
        self.xdo("windowraise", state["windowId"]); self.xdo("windowfocus", "--sync", state["windowId"])
        self.xdo("mousemove", "--window", state["windowId"], x, y)
        before = self.wait(lambda s: abs(s["cursorX"] - x) < 2 and abs(s["cursorY"] - y) < 2 and
            abs(s["mouseX"] - x) < 2 and abs(s["mouseY"] - y) < 2, "delivered native pointer for " + label)
        self.xdo("click", "1")
        self.wait(lambda s: s["nativeMousePresses"] > before["nativeMousePresses"], "actual MouseHandler receipt for " + label)


def exercise(d):
    title = d.wait(lambda s: s["screen"] == native.TITLE, "settled native title", timeout=100)
    require((title["windowWidth"], title["windowHeight"], title["requestedGuiScale"]) == (1280, 720, 3), "Wrong fixture viewport")
    d.check("initial-shortcut-clearance", safe_controls(title)); d.capture("title-shortcut-windowed")
    d.click(title, "Menu Works")
    editor = d.wait(native.editor_ok, "actual title shortcut entry")
    original = editor["editor"]["draftSha256"]; identity = editor["screenIdentity"]
    d.check("pointer-title-entry", safe_controls(editor)); d.capture("editor-heading-windowed")

    d.xdo("windowsize", editor["windowId"], 1024, 768)
    editor = d.wait(lambda s: native.editor_ok(s) and s["windowWidth"] == 1024 and s["windowHeight"] == 768, "native compact resize")
    require(editor["screenIdentity"] == identity and editor["editor"]["draftSha256"] == original, "Resize replaced the editor/draft")
    d.check("resized-heading-and-buttons", safe_controls(editor))
    d.click(editor, "Rotate")
    rotated = d.wait(lambda s: native.editor_ok(s) and s["editor"]["tool"] == "ROTATE", "actual Rotate click after resize")
    safe_controls(rotated); d.capture("editor-rotate-after-resize")
    d.click(rotated, "Move")
    moved = d.wait(lambda s: native.editor_ok(s) and s["editor"]["tool"] == "MOVE", "actual Move click after resize")
    d.click(moved, "Preview")
    preview = d.wait(lambda s: native.editor_ok(s) and s["editor"]["preview"], "actual Preview click after resize")
    safe_controls(preview); d.capture("preview-banner-after-resize")
    d.key("Escape")
    editor = d.wait(lambda s: native.editor_ok(s) and not s["editor"]["preview"], "native Escape from preview")
    require(editor["editor"]["draftSha256"] == original, "Toolbar actions changed the layout")
    d.check("resized-pointer-tools", "Actual title shortcut, Rotate, Move and Preview clicks reached MouseHandler; tool/preview state changed without changing the draft")

    # Check the shifted canvas's hit coordinates with one actual drag and Undo click.
    orbit = editor["editor"]["positions"]["demo_orbit"]
    factor = editor["editor"]["canvasScale"] * editor["windowWidth"] / editor["guiWidth"]
    x = round((editor["editor"]["canvasX"] + orbit["centerX"] * editor["editor"]["canvasScale"]) * editor["windowWidth"] / editor["guiWidth"])
    y = round((editor["editor"]["canvasY"] + orbit["centerY"] * editor["editor"]["canvasScale"]) * editor["windowHeight"] / editor["guiHeight"])
    d.xdo("mousemove", "--window", editor["windowId"], x, y)
    before = d.wait(lambda s: native.editor_ok(s) and abs(s["mouseX"] - x) < 2 and abs(s["mouseY"] - y) < 2 and abs(s["cursorX"] - x) < 2 and abs(s["cursorY"] - y) < 2, "shifted canvas pointer")
    d.xdo("mousedown", "1")
    d.wait(lambda s: native.editor_ok(s) and s["leftMouseDown"] and s["nativeMousePresses"] > before["nativeMousePresses"], "shifted canvas actual press")
    delta = round(24 * min(editor["guiWidth"] / 640, editor["guiHeight"] / 360) * factor)
    for step in range(1, 9):
        d.xdo("mousemove", "--window", editor["windowId"], x - round(delta * step / 8), y); time.sleep(.05)
    d.xdo("mouseup", "1")
    dragged = d.wait(lambda s: native.editor_ok(s) and s["editor"].get("selected") == "demo_orbit" and s["editor"]["draftSha256"] != original, "shifted canvas drag")
    native.orbit_metrics(dragged)
    d.click(dragged, "Undo")
    undone = d.wait(lambda s: native.editor_ok(s) and s["editor"]["draftSha256"] == original, "actual Undo click")
    safe_controls(undone); d.capture("editor-undo-after-resize")
    d.check("shifted-canvas-drag-and-undo", {"restoredDraftSha256": original, "corner": native.orbit_metrics(undone)})

    d.key("Escape")
    confirm = d.wait(lambda s: s["screenTitle"] == "Discard unsaved changes?", "discard prompt")
    d.click(confirm, "Yes")
    title = d.wait(lambda s: s["screen"] == native.FALLBACK_TITLE, "native title return")
    safe_controls(title); d.capture("title-shortcut-after-resize")
    d.click(title, "Menu Works")
    editor = d.wait(native.editor_ok, "actual resized title shortcut")
    safe_controls(editor)
    d.check("resized-title-reentry", "Real Menu Works title shortcut click reopened the editor at 1024x768 with FancyMenu's toolbar expanded")
    d.key("Escape")
    title = d.wait(lambda s: s["screen"] == native.FALLBACK_TITLE, "clean editor return")

    # Change GUI scale only through native Minecraft Options/Video Settings clicks.
    d.click(title, "Options...")
    options = d.wait(lambda s: s["screen"].endswith(".OptionsScreen"), "native Options")
    d.click(options, "Video Settings...")
    video = d.wait(lambda s: s["screen"].endswith(".VideoSettingsScreen"), "native Video Settings")
    for _ in range(6):
        if video["requestedGuiScale"] == 1: break
        previous = video["requestedGuiScale"]
        label = next(b["label"] for b in video["buttons"] if b["label"].startswith("GUI Scale:"))
        d.click(video, label)
        video = d.wait(lambda s: s["screen"].endswith(".VideoSettingsScreen") and s["requestedGuiScale"] != previous, "native GUI scale change")
    require(video["requestedGuiScale"] == 1, "Could not reach GUI scale 1 through the real setting")
    d.click(video, "Done")
    options = d.wait(lambda s: s["screen"].endswith(".OptionsScreen"), "native Video Done")
    d.click(options, "Done")
    title = d.wait(lambda s: s["screen"] == native.FALLBACK_TITLE, "native Options Done")
    d.check("gui-one-shortcut-clearance", safe_controls(title)); d.capture("title-shortcut-gui-one")
    d.click(title, "Menu Works")
    editor = d.wait(native.editor_ok, "GUI-one pointer editor entry")
    d.click(editor, "Rotate")
    rotated = d.wait(lambda s: native.editor_ok(s) and s["editor"]["tool"] == "ROTATE", "GUI-one pointer Rotate")
    d.check("gui-one-editor-clearance", safe_controls(rotated)); d.capture("editor-gui-one-after-resize")
    d.key("Escape")
    title = d.wait(lambda s: s["screen"] == native.FALLBACK_TITLE, "final native title")
    require(not list((native.BASE / SCENARIO / "config/themenuworks").glob("*.json")), "Draft unexpectedly persisted")
    dump(d.evidence / "capture-request.json", {"id": "finish", "finish": True})
    deadline = time.monotonic() + 10
    while not (d.evidence / "finish.ack.json").exists() and time.monotonic() < deadline: time.sleep(.05)
    require((d.evidence / "finish.ack.json").exists(), "Observer did not finish")
    # Observation has ended, so use the original driver's actual final Quit click.
    native.Driver.click(d, title, "Quit Game")
    require(d.process.wait(timeout=25) == 0, "Native Quit failed")
    d.check("native-quit", "Actual Quit Game click exited with code zero; no saved Menu Works layout")


def prepare(product, dependencies):
    game, evidence = native.prepare(product, dependencies)
    shutil.copyfile(PACKAGE, evidence / "package-report.json")
    scope = read(evidence / "fixture-scope.json")
    scope.update(scenario=SCENARIO, scope="Own heading/shortcut safe-area regression with actual clicks and resize; no new early-provider or backdrop exercise")
    dump(evidence / "fixture-scope.json", scope)
    return game, evidence


def index():
    native.safe(OUT).mkdir(parents=True, exist_ok=True); issues = []
    try:
        prior = verify_prior()
        for relative in [row["path"] for row in prior["files"]] + ["NATIVE-INPUT-INDEX.json", "NATIVE-INPUT-INDEX.md"]:
            destination = OUT / "previous-beta2-46934142009" / relative
            native.safe(destination).parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(PRIOR / relative, destination)
    except Exception as failure: issues.append("Prior evidence: " + str(failure))
    if PACKAGE.exists():
        package = read(PACKAGE)
        (OUT / "libs").mkdir(exist_ok=True)
        product = ROOT / "build/libs" / package["product"]
        if product.exists(): shutil.copyfile(product, OUT / "libs" / product.name)
    for name in ("package-report.json", "SHA256SUMS.txt", "toolbar-package-diff.json"):
        source = ROOT / "build" / name
        if source.exists(): shutil.copyfile(source, OUT / name)
    if (BUILT / "TOOLBAR-INDEX.json").exists():
        original = OUT / "initial-build-46941167643"; original.mkdir(exist_ok=True)
        shutil.copyfile(BUILT / "TOOLBAR-INDEX.json", original / "source-index.json")
        dump(original / "provenance.json", {"runId": BUILD_RUN, "commit": BUILD_COMMIT, "artifactId": "15640510133",
            "sourceIndexSha256": BUILD_INDEX_HASH, "newOriginalCaptures": 0,
            "scope": "Product build and packaging passed; original strict nested-class byte comparison stopped before game launch. Same JAR reused; source-line-number-only differences are independently checked in this run"})
    evidence = native.BASE / SCENARIO / "evidence"
    allowed = {"outcome.json", "observer-result.json", "native-actions.json", "fixture-scope.json", "retained-inputs.json", "production-log-extract.txt", "package-report.json", "state.json"}
    for source in sorted(evidence.glob("*")):
        if not source.is_file() or source.is_symlink() or source.stat().st_size > 8 * 1024 * 1024: continue
        if source.name not in allowed and not source.name.endswith(".capture.json") and source.suffix != ".png": continue
        destination = OUT / SCENARIO / source.name; destination.parent.mkdir(exist_ok=True); shutil.copyfile(source, destination)
    for source, name in ((ROOT / "build/drippy-control/dependencies.lock.json", "original-dependencies.lock.json"), (ROOT / "build/production-smoke/installation.json", "production-installation.json")):
        if source.exists(): shutil.copyfile(source, OUT / name)
    outcome = read(evidence / "outcome.json") if (evidence / "outcome.json").exists() else {"status": "MISSING"}
    if outcome["status"] != "PASS": issues.append("Focused toolbar case did not pass")
    if not (OUT / "toolbar-package-diff.json").exists(): issues.append("Packaged scope comparison missing")
    files = [{"path": str(p.relative_to(OUT)), "bytes": p.stat().st_size, "sha256": digest(p)} for p in sorted(OUT.rglob("*")) if p.is_file() and p.name not in {"TOOLBAR-INDEX.json", "TOOLBAR-INDEX.md"}]
    result = {**provenance(), "status": "PASS" if not issues else "INCOMPLETE_OR_FAILED", "issues": issues, "createdUtc": utc(),
        "scenario": outcome, "newOriginalCaptures": outcome.get("originalCaptures", 0), "files": files,
        "reusedRun": "46934142009", "reusedArtifact": "15635591641", "priorIndexSha256": PRIOR_HASH,
        "limits": ["Prior 218 captures retain their actual beta.2 candidate and run, including one clearly failed diagnostic; they are not new beta.3 runtime evidence",
            "Native XTest on hosted Ubuntu/Xvfb, not a Windows/DPI/physical driver test",
            "No new original-provider, loading/reload, audio or headless suite run; unchanged packaged entries are verified and previous evidence is preserved",
            "Current private Unyielding layouts, Miku art and music configuration are unavailable and not imported",
            "FancyMenu and both Drippy components remain installed; no removals or changes to their layouts/assets",
            "Expanded default FancyMenu UI scale tested; optional compatibility-API fallback and other FancyMenu UI scales are not separately exercised"],
        "excluded": ["Private layouts/art/music", "player/world data", "full profiles", "third-party and observer JARs", "credentials"]}
    dump(OUT / "TOOLBAR-INDEX.json", result)
    (OUT / "TOOLBAR-INDEX.md").write_text("\n".join(["# Menu Works own-control toolbar fix", "", f"Status: **{result['status']}**", f"Run: {result['runUrl']}",
        f"Candidate commit: `{result['productCommit']}` / build run `{BUILD_RUN}`", f"Verification harness: `{result['harnessCommit']}`", f"Product: `{result['productFile']}` / `{result['productSha256']}`", "",
        "New PNGs under toolbar-safe-area are original full-frame in-game captures. Sidecar JSON records exact candidate, run, viewport, measured live FancyMenu toolbar and native input receipts.",
        "previous-beta2-46934142009 preserves the complete previous batch unchanged, with original run/candidate attribution.", "", "## Limits", ""] + ["- " + s for s in result["limits"]]) + "\n")
    print(json.dumps({k: result[k] for k in ("status", "newOriginalCaptures", "issues")}), flush=True)
    require(not issues, "Toolbar evidence incomplete")


def main():
    require_hosted()
    if sys.argv[1:] == ["stage"]: stage_built_candidate(); return
    if sys.argv[1:] == ["index"]: index(); return
    require(os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted", "Standard hosted runner only")
    product, package = verify_candidate()
    native.PRODUCT_NAME, native.PRODUCT_HASH, native.PRODUCT_COMMIT = product.name, package["sha256"], BUILD_COMMIT
    native.SCENARIO, native.provenance = SCENARIO, provenance
    native.safe(native.BASE).mkdir(parents=True, exist_ok=True); require(not any(native.BASE.iterdir()), "Fresh fixture required")
    native.launcher.BASE = native.BASE; native.launcher.INSTALL = native.BASE / "installation"; native.launcher.provenance = provenance
    native.upstream.BASE = native.BASE / "original-dependencies"; native.upstream.provenance = provenance
    setup = native.launcher.setup()
    require(digest(native.launcher.INSTALL / "installer.jar") == "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a", "Unapproved installer")
    dependencies = native.upstream.download_dependencies()
    native.launch(setup, product, dependencies, exercise_fn=exercise, prepare_fn=prepare, driver_factory=PointerDriver,
        extra_jvm=("-Dthemenuworks.nativeinput.toolbarfix=true",))


if __name__ == "__main__": main()
