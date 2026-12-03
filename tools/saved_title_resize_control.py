"""One saved-title native resize case; exact beta.4 and retained legacy binaries.

Only XTest input and a native X11 window-size request change the client. The
observer reads final-frame state; neither it nor this driver edits a game layout.
"""
from __future__ import annotations

import json
import os
from pathlib import Path
import shutil
import sys
import time

import native_input_control as native
from toolbar_control import PointerDriver, safe_controls
from capture_bootstrap import ROOT, require_hosted, utc

require, digest, read, dump, safe = native.require, native.digest, native.read, native.dump, native.safe
PRIOR = ROOT / "build/reused-beta4-missing"
OUT = ROOT / "build/saved-title-resize-evidence"
PRIOR_RUN = "46994092636"
PRIOR_COMMIT = "d14773420580c63781beec8f1bd066e10dfc437c"
PRIOR_ARTIFACT = "15665767972"
PRIOR_INDEX_HASH = "28ba1c79e405b9201981a9d8bc5c83ad9400a4a8f307a384666ddd4506e67265"
PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar"
PRODUCT_HASH = "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840"
PRODUCT_BYTES = 210635
PRODUCT_COMMIT = "7e880e9871ec654ef289e010e518e55e58012e33"
SCENARIO = "saved-title-native-resize"
TITLE = "dev.anya.themenuworks.client.WorksTitleScreen"


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "productFile": PRODUCT, "productSha256": PRODUCT_HASH, "productBytes": PRODUCT_BYTES,
        "productCommit": PRODUCT_COMMIT, "productBuildRunId": "46968115043",
        "artifactName": f"menu-works-saved-title-evidence-{run}-{commit}"}


def verify_prior():
    require(digest(PRIOR / "MISSING-EARLY-INDEX.json") == PRIOR_INDEX_HASH, "Prior rendered evidence index differs")
    index = read(PRIOR / "MISSING-EARLY-INDEX.json")
    require(index["status"] == "PASS" and index["runId"] == PRIOR_RUN and index["harnessCommit"] == PRIOR_COMMIT
        and index["productSha256"] == PRODUCT_HASH and len(index["files"]) == 627, "Wrong exact-candidate batch")
    total = 0
    for row in index["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical evidence path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
            and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"],
            "Historical payload differs: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Historical evidence exceeds its bound")
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact beta.4 bytes differ")
    return index, product


def prepare(product, dependencies):
    game, evidence = native.prepare(product, dependencies)
    scope = read(evidence / "fixture-scope.json")
    scope.update(scenario=SCENARIO, titleLayoutSource="Original packaged demonstration, edited and saved solely through real UI input",
        scope="One post-title saved-layout native aspect resize; no new early-provider, loading, audio or private-layout test",
        productRebuilt=False, maximumClientProcesses=1)
    dump(evidence / "fixture-scope.json", scope)
    return game, evidence


def title_ok(state):
    return state["screen"] == TITLE and state.get("savedTitle", {}).get("assetsReady")


def title_geometry(state, expected_layout, expected_hash):
    title = state["savedTitle"]
    require(title["layout"] == expected_layout and title["layoutSha256"] == expected_hash,
        "Saved title layout changed during resize/navigation")
    # Use the established margin/shape/non-overlap calculation on observed title
    # geometry, not editor preview geometry or a reconstructed screenshot.
    observed = {**state, "editor": {"draft": title["layout"], "positions": title["positions"],
        "uploadedOrbitFrame": title.get("uploadedOrbitFrame")}}
    corner = native.orbit_metrics(observed)
    require(title.get("uploadedOrbitFrame", -1) >= 0, "Saved title animation has no uploaded frame")
    require(state["requestedGuiScale"] == 3 and state["guiScale"] == 3, "GUI scale changed unexpectedly")
    toolbar = state["fancyToolbar"]
    for label in ("Singleplayer", "Options", "Quit Game", "Edit"):
        buttons = [b for b in state["buttons"] if b["label"] == label and b["active"]]
        require(len(buttons) == 1, "Saved title action missing: " + label)
    for button in state["buttons"]:
        require(button["x"] >= 0 and button["y"] >= 0
            and button["x"] + button["width"] <= state["guiWidth"]
            and button["y"] + button["height"] <= state["guiHeight"], "Title control clipped: " + button["label"])
        if toolbar["visible"] and toolbar["expanded"]:
            require(button["y"] >= toolbar["heightGui"] + 4, "Own control overlaps retained FancyMenu toolbar: " + button["label"])
    return {"corner": corner, "fancyToolbar": toolbar, "layoutSha256": expected_hash,
        "screenIdentity": state["screenIdentity"], "activeLabels": [b["label"] for b in state["buttons"] if b["active"]]}


def exercise(d):
    initial = d.wait(lambda s: s["screen"] == native.TITLE, "settled native title", timeout=100)
    require((initial["windowWidth"], initial["windowHeight"], initial["requestedGuiScale"]) == (1280, 720, 3), "Wrong initial viewport")
    game = d.evidence.parent
    saved = game / "config/themenuworks/layout.json"
    require(not saved.exists(), "Fixture already contains a saved title")
    protected = [game / "config/fml.toml", game / "config/fancymenu/options.txt"]
    protected_before = {str(p.relative_to(game)): digest(p) for p in protected}
    d.click(initial, "Menu Works")
    editor = d.wait(native.editor_ok, "actual title editor entry")
    safe_controls(editor)
    original = editor["editor"]["draftSha256"]
    orbit = editor["editor"]["positions"]["demo_orbit"]
    x = round((editor["editor"]["canvasX"] + orbit["centerX"] * editor["editor"]["canvasScale"]) * editor["windowWidth"] / editor["guiWidth"])
    y = round((editor["editor"]["canvasY"] + orbit["centerY"] * editor["editor"]["canvasScale"]) * editor["windowHeight"] / editor["guiHeight"])
    d.xdo("mousemove", "--window", editor["windowId"], x, y)
    before = d.wait(lambda s: native.editor_ok(s) and abs(s["mouseX"] - x) < 2 and abs(s["mouseY"] - y) < 2
        and abs(s["cursorX"] - x) < 2 and abs(s["cursorY"] - y) < 2, "actual corner-image pointer")
    d.xdo("click", "1")
    d.wait(lambda s: native.editor_ok(s) and s["editor"].get("selected") == "demo_orbit"
        and s["nativeMousePresses"] > before["nativeMousePresses"], "actual corner-image selection")
    d.key("shift+Left")
    edited = d.wait(lambda s: native.editor_ok(s) and s["editor"]["dirty"]
        and s["editor"]["draftSha256"] != original, "native nudge creates a distinct saved layout")
    expected_layout, expected_hash = edited["editor"]["draft"], edited["editor"]["draftSha256"]
    element = next(e for e in expected_layout["elements"] if e["id"] == "demo_orbit")
    require(element["x"] == -26 and element["y"] == -16, "Unexpected native nudge result")
    d.click(edited, "Save")
    confirm = d.wait(lambda s: s["screenTitle"] == "Use this title screen?", "retained-FancyMenu title-only confirmation")
    d.click(confirm, "Yes")
    title = d.wait(title_ok, "saved custom title after native Save/Yes")
    require(saved.is_file() and read(saved) == expected_layout, "Editor did not persist its exact draft")
    saved_hash = digest(saved)
    shutil.copyfile(saved, d.evidence / "saved-title-layout.json")
    d.check("native-save-with-legacy-retained", {"layoutFileSha256": saved_hash,
        "draftSha256": expected_hash, "geometry": title_geometry(title, expected_layout, expected_hash)})
    d.capture("saved-title-1280x720")
    identity = title["screenIdentity"]
    d.xdo("windowsize", title["windowId"], 1024, 768)
    resized = d.wait(lambda s: title_ok(s) and (s["windowWidth"], s["windowHeight"],
        s["framebufferWidth"], s["framebufferHeight"]) == (1024, 768, 1024, 768), "actual native 4:3 title resize")
    require(resized["screenIdentity"] == identity and digest(saved) == saved_hash, "Resize replaced screen or rewrote saved layout")
    d.check("saved-title-native-resize", title_geometry(resized, expected_layout, expected_hash))
    d.capture("saved-title-1024x768")
    d.click(resized, "Options")
    options = d.wait(lambda s: s["screen"].endswith(".OptionsScreen"), "actual resized Options action")
    d.capture("native-options-after-saved-resize")
    d.click(options, "Done")
    returned = d.wait(title_ok, "saved title restored from native Options")
    title_geometry(returned, expected_layout, expected_hash)
    d.check("native-options-return", "Actual resized title Options and native Done clicks returned to the saved custom title")
    d.click(returned, "Edit")
    reopened = d.wait(native.editor_ok, "actual Edit click after saved-title resize")
    require(reopened["editor"]["draft"] == expected_layout and reopened["editor"]["draftSha256"] == expected_hash
        and not reopened["editor"]["dirty"] and digest(saved) == saved_hash, "Reopened editor lost or dirtied the saved document")
    safe_controls(reopened)
    d.check("saved-layout-reentry", {"fileSha256": saved_hash, "draftSha256": expected_hash,
        "corner": native.orbit_metrics(reopened), "dirty": False})
    d.capture("saved-editor-reopened-1024x768")
    d.key("Escape")
    final = d.wait(title_ok, "clean return from reopened editor")
    title_geometry(final, expected_layout, expected_hash)
    d.capture("saved-title-return-1024x768")
    dump(d.evidence / "capture-request.json", {"id": "finish", "finish": True})
    deadline = time.monotonic() + 10
    while not (d.evidence / "finish.ack.json").exists() and time.monotonic() < deadline: time.sleep(.05)
    require((d.evidence / "finish.ack.json").exists(), "Observer did not finish")
    native.Driver.click(d, final, "Quit Game")
    require(d.process.wait(timeout=25) == 0, "Actual Quit did not exit normally")
    d.check("native-quit", "Actual saved-title Quit Game click exited the production client with code zero")
    require(digest(saved) == saved_hash and read(saved) == expected_layout, "Saved title changed at shutdown")
    protected_after = {str(p.relative_to(game)): digest(p) for p in protected}
    retained = []
    for pin in native.upstream.DEPENDENCIES:
        jar = game / "mods" / pin["file"]
        row = {"file": pin["file"], "bytes": jar.stat().st_size, "sha256": digest(jar)}
        require(row["bytes"] == pin["bytes"] and row["sha256"] == pin["sha256"], "Retained dependency changed: " + pin["file"])
        retained.append(row)
    require(protected_before == protected_after, "Bootstrap/FancyMenu settings changed")
    require(not (game / "config/themenuworks/bootstrap-layout.json").exists()
        and not (game / "config/themenuworks/loading-layout.json").exists(), "Title save created a different phase layout")
    dump(d.evidence / "persistence-and-retention.json", {**provenance(), "status": "PASS",
        "savedLayoutSha256": saved_hash, "layoutSemanticSha256": expected_hash,
        "protectedConfigurationBefore": protected_before, "protectedConfigurationAfter": protected_after,
        "retainedDependenciesAfterQuit": retained, "otherPhaseLayoutsCreated": False,
        "scope": "Disk persistence and same-process reentry across one native resize; no second JVM or private layout"})
    d.check("retained-binaries-and-phase-settings", "All five exact legacy JARs, bootstrap selection and FancyMenu options unchanged; only title layout saved")


def index():
    safe(OUT).mkdir(parents=True, exist_ok=True)
    issues = []
    try:
        prior, product = verify_prior()
        for relative in [row["path"] for row in prior["files"]] + ["MISSING-EARLY-INDEX.json", "MISSING-EARLY-INDEX.md"]:
            target = safe(OUT / ("reused-batch-" + PRIOR_RUN) / relative)
            target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(safe(PRIOR / relative), target)
        (OUT / "libs").mkdir(exist_ok=True); shutil.copyfile(product, OUT / "libs" / PRODUCT)
    except Exception as error: issues.append("Exact prior batch: " + str(error))
    evidence = native.BASE / SCENARIO / "evidence"
    allowed = {"outcome.json", "observer-result.json", "state.json", "native-actions.json", "fixture-scope.json",
        "retained-inputs.json", "production-log-extract.txt", "saved-title-layout.json", "persistence-and-retention.json"}
    for source in sorted(evidence.glob("*")):
        if not source.is_file() or source.is_symlink() or source.stat().st_size > 8 * 1024 * 1024: continue
        if source.name not in allowed and not source.name.endswith(".capture.json") and source.suffix != ".png": continue
        target = safe(OUT / SCENARIO / source.name); target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(source, target)
    for source, name in ((ROOT / "build/drippy-control/dependencies.lock.json", "retained-dependencies.lock.json"),
                         (ROOT / "build/production-smoke/installation.json", "production-installation.json")):
        if source.exists(): shutil.copyfile(source, OUT / name)
    outcome = read(evidence / "outcome.json") if (evidence / "outcome.json").exists() else {"status": "MISSING"}
    if outcome["status"] != "PASS": issues.append("Saved-title native resize did not pass")
    files = [{"path": str(p.relative_to(OUT)), "bytes": p.stat().st_size, "sha256": digest(p)}
        for p in sorted(OUT.rglob("*")) if p.is_file() and p.name not in {"SAVED-TITLE-INDEX.json", "SAVED-TITLE-INDEX.md"}]
    limits = ["One actual native 1280x720 to 1024x768 resize at GUI scale 3 on hosted Ubuntu/Xvfb",
        "Original demonstration edited and saved by native UI; no private Unyielding layout/assets or replacement/removal parity",
        "Disk save and same-process reentry checked; no new second-process restart, fullscreen, other GUI scale, world, audio or loading exercise",
        "Prior batch retained with original run/candidate/status; earlier beta.2/beta.3 captures are not new beta.4 evidence",
        "FancyMenu and both Drippy components remain installed; no dependency or observer JAR is distributed"]
    result = {**provenance(), "status": "PASS" if not issues else "INCOMPLETE_OR_FAILED", "issues": issues,
        "createdUtc": utc(), "scenario": outcome, "newOriginalCaptures": outcome.get("originalCaptures", 0),
        "reusedRunId": PRIOR_RUN, "reusedArtifactId": PRIOR_ARTIFACT, "priorIndexSha256": PRIOR_INDEX_HASH,
        "limits": limits, "files": files,
        "excluded": ["Private art/music/layouts", "player/world data", "full profiles", "dependency/observer JARs", "credentials"]}
    dump(OUT / "SAVED-TITLE-INDEX.json", result)
    (OUT / "SAVED-TITLE-INDEX.md").write_text("\n".join(["# Exact beta.4 saved title on native resize", "",
        f"Status: **{result['status']}**", f"Run: {result['runUrl']}", f"Harness: `{result['harnessCommit']}`",
        f"Unchanged candidate: `{PRODUCT}`", f"SHA-256: `{PRODUCT_HASH}`", f"Product source: `{PRODUCT_COMMIT}`", "",
        "New original full-frame PNGs and capture sidecars are in saved-title-native-resize/. The unchanged prior batch retains its own run/candidate attribution under reused-batch-46994092636/.",
        "", "## Scope", ""] + ["- " + limit for limit in limits]) + "\n", encoding="utf-8")
    print(json.dumps({key: result[key] for key in ("status", "newOriginalCaptures", "issues")}), flush=True)
    require(not issues, "Incomplete saved-title resize evidence")


def main():
    require_hosted()
    if sys.argv[1:] == ["index"]: index(); return
    require(os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted", "Standard hosted runner only")
    _, product = verify_prior()
    native.PRODUCT_NAME, native.PRODUCT_HASH, native.PRODUCT_COMMIT = PRODUCT, PRODUCT_HASH, PRODUCT_COMMIT
    native.SCENARIO, native.provenance = SCENARIO, provenance
    safe(native.BASE).mkdir(parents=True, exist_ok=True); require(not any(native.BASE.iterdir()), "Fresh fixture required")
    native.launcher.BASE = native.BASE; native.launcher.INSTALL = native.BASE / "installation"; native.launcher.provenance = provenance
    native.upstream.BASE = native.BASE / "original-dependencies"; native.upstream.provenance = provenance
    setup = native.launcher.setup()
    require(digest(native.launcher.INSTALL / "installer.jar") == "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a", "Unapproved installer")
    dependencies = native.upstream.download_dependencies()
    native.launch(setup, product, dependencies, exercise_fn=exercise, prepare_fn=prepare, driver_factory=PointerDriver,
        extra_jvm=("-Dthemenuworks.nativeinput.savedtitleresize=true",))


if __name__ == "__main__": main()
