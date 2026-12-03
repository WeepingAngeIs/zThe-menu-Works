"""One exact-beta.4 saved-title Singleplayer/Back observation via native XTest.

Reuse the approved saved synthetic layout byte for byte. The disposable observer
seeds a metadata-only world-list row; no world is played or exported. No prior
resize, editor, early-window, audio or reload exercise is repeated.
"""
from __future__ import annotations

import json
import os
from pathlib import Path
import shutil
import sys
import time

import native_input_control as native
from toolbar_control import PointerDriver
from capture_bootstrap import ROOT, require_hosted, utc

require, digest, read, dump, safe = native.require, native.digest, native.read, native.dump, native.safe
PRIOR = ROOT / "build/reused-beta4-drippy"
OUT = ROOT / "build/saved-title-action-evidence"
PRIOR_RUN = "47056054212"
PRIOR_COMMIT = "fa53c346c9084f940968b301bc697feb5279d3f3"
PRIOR_ARTIFACT = "15694483610"
PRIOR_INDEX_HASH = "54d6409fee3a1fab11ef434a8e796ee532bd38f306a8e173e57ab84539cff2af"
PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar"
PRODUCT_HASH = "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840"
PRODUCT_BYTES = 210635
PRODUCT_COMMIT = "7e880e9871ec654ef289e010e518e55e58012e33"
LAYOUT_PATH = "reused-batch-47051023308/saved-title-native-resize/saved-title-layout.json"
LAYOUT_HASH = "ce2ed492f93fe458f8d03a14c7895ce5ca2581bab15c7cea4c8e7633020c0b1b"
SCENARIO = "saved-title-singleplayer-back"
TITLE = "dev.anya.themenuworks.client.WorksTitleScreen"
WORLD_LIST = "net.minecraft.client.gui.screens.worldselection.SelectWorldScreen"


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "productFile": PRODUCT, "productSha256": PRODUCT_HASH, "productBytes": PRODUCT_BYTES,
        "productCommit": PRODUCT_COMMIT, "productBuildRunId": "46968115043",
        "artifactName": f"menu-works-title-action-evidence-{run}-{commit}"}


def verify_prior():
    require(digest(PRIOR / "DRIPPY-BETA4-INDEX.json") == PRIOR_INDEX_HASH, "Prior exact-candidate index differs")
    prior = read(PRIOR / "DRIPPY-BETA4-INDEX.json")
    require(prior["status"] == "PASS" and prior["runId"] == PRIOR_RUN and prior["harnessCommit"] == PRIOR_COMMIT
        and prior["productSha256"] == PRODUCT_HASH and len(prior["files"]) == 672, "Wrong retained batch")
    total = 0
    for row in prior["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
            and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"],
            "Historical evidence changed: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Prior evidence exceeds bound")
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact beta.4 changed")
    layout = PRIOR / LAYOUT_PATH
    require(layout.stat().st_size == 4189 and digest(layout) == LAYOUT_HASH, "Approved saved synthetic layout changed")
    require(read(layout)["name"] == "Demonstration layout", "Private/custom layout not allowed")
    return prior, product, layout


def prepare(product, dependencies):
    game, evidence = native.prepare(product, dependencies)
    layout = safe(game / "config/themenuworks/layout.json")
    layout.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(PRIOR / LAYOUT_PATH, layout)
    require(digest(layout) == LAYOUT_HASH, "Prepared saved layout changed")
    scope = read(evidence / "fixture-scope.json")
    scope.update(scenario=SCENARIO,
        titleLayoutSource="Exact original synthetic layout saved by native UI in run 47051023308; reused without edit",
        savedLayoutSha256=LAYOUT_HASH, layoutSourceRun="47051023308", productRebuilt=False,
        configuration="Approved disposable native-input profile, with the previous original saved layout copied byte for byte",
        scope="Only saved title Singleplayer to native world list and Back; no editor, resize or early-provider repeat",
        worldListFixture="One original metadata-only row created by the observer before UI interaction; never entered or exported",
        maximumClientProcesses=1)
    dump(evidence / "fixture-scope.json", scope)
    dump(evidence / "prepared-retention-snapshot.json", {**provenance(), "phase": "Before client process spawn",
        "files": {str(p.relative_to(game)): digest(p) for p in
            (game / "config/fml.toml", game / "config/fancymenu/options.txt", layout)}})
    return game, evidence


def title_ok(state):
    return state["screen"] == TITLE and state.get("savedTitle", {}).get("assetsReady")


def check_title(state, expected_layout, semantic_hash=None):
    title = state["savedTitle"]
    require(title["layout"] == expected_layout, "Saved title document changed")
    if semantic_hash: require(title["layoutSha256"] == semantic_hash, "Returned title differs from original saved title")
    require(title.get("uploadedOrbitFrame", -1) >= 0, "Original saved title animation not ready")
    require((state["windowWidth"], state["windowHeight"], state["requestedGuiScale"], state["guiScale"]) == (1280, 720, 3, 3),
        "Approved viewport or scale changed")
    require(state["fancyToolbar"]["visible"] and state["fancyToolbar"]["expanded"], "Retained FancyMenu toolbar disappeared")
    for label in ("Singleplayer", "Options", "Quit Game", "Edit"):
        matches = [b for b in state["buttons"] if b["label"] == label and b["active"]]
        require(len(matches) == 1, "Saved title control missing: " + label)
    require(not state["worldAttached"] and not state["integratedServerPresent"], "List-only case entered a world")
    return {"screenIdentity": state["screenIdentity"], "layoutSemanticSha256": title["layoutSha256"],
        "positions": title["positions"], "fancyToolbar": state["fancyToolbar"]}


def exercise(d, *, retention_only=False):
    game = d.evidence.parent
    layout = game / "config/themenuworks/layout.json"
    expected = read(layout)
    protected = [game / "config/fml.toml", game / "config/fancymenu/options.txt", layout]
    prepared = read(d.evidence / "prepared-retention-snapshot.json")["files"]
    require(set(prepared) == {str(p.relative_to(game)) for p in protected}, "Prepared retention snapshot has wrong files")
    initial = d.wait(title_ok, "saved synthetic title from disk", timeout=100)
    # Navigation retention starts after normal loader/mod initialization. Keep
    # both observations so startup writes cannot silently become UI failures.
    before = {str(p.relative_to(game)): digest(p) for p in protected}
    observations = {**provenance(), "preparedBeforeStartup": prepared,
        "settledBeforeInput": before, "navigationExercised": not retention_only,
        "scope": "Hashes only; preparation precedes process spawn and input baseline follows settled title; no private configuration contents"}
    dump(d.evidence / "configuration-observations.json", observations)
    initial_proof = check_title(initial, expected)
    semantic_hash = initial["savedTitle"]["layoutSha256"]
    require(digest(layout) == LAYOUT_HASH, "Saved layout changed during startup")
    fixture = read(d.evidence / "world-list-fixture.json")
    level = game / "saves/menu-works-ui-only/level.dat"
    require(digest(level) == fixture["sha256"], "Synthetic world-list metadata differs")
    d.check("exact-saved-synthetic-title", {"savedLayoutSha256": LAYOUT_HASH, **initial_proof})
    if retention_only:
        require(initial["nativeMousePresses"] == 0 and not initial["nativeKeyPresses"], "Independent retention case received earlier input")
        returned = initial
        d.capture("saved-title-retention-before-quit")
        d.check("independent-retention-scope", "No Singleplayer/Back, editor, resize, reload or gameplay input; previous native navigation proof reused")
    else:
        d.capture("saved-title-before-singleplayer")

        d.click(initial, "Singleplayer")
        selection = d.wait(lambda s: s["screen"] == WORLD_LIST and len(s.get("worldSummaries", [])) == 1,
            "native world selection with the disposable summary")
        row = selection["worldSummaries"][0]
        require(row["summaryClass"] == "net.minecraft.world.level.storage.LevelSummary"
            and row["levelId"] == "menu-works-ui-only" and row["levelName"] == "Menu Works disposable list fixture",
            "Native list did not recognize the valid synthetic summary")
        require(selection["nativeMousePresses"] > initial["nativeMousePresses"], "No native Singleplayer mouse receipt")
        require(not selection["worldAttached"] and not selection["integratedServerPresent"], "World was entered")
        d.check("native-singleplayer-world-list", {"screen": selection["screen"], "screenIdentity": selection["screenIdentity"],
            "summary": row, "nativeMousePresses": selection["nativeMousePresses"]})
        d.capture("native-singleplayer-world-list")

        back = [b for b in selection["buttons"] if b["active"] and b["label"] in ("Back", "Cancel")]
        require(len(back) == 1, "Ambiguous/missing native world-list Back/Cancel control")
        d.click(selection, back[0]["label"])
        returned = d.wait(title_ok, "same saved title after native world-list Back")
        returned_proof = check_title(returned, expected, semantic_hash)
        require(returned_proof["positions"] == initial_proof["positions"], "Returning changed saved title placement")
        require(returned["nativeMousePresses"] > selection["nativeMousePresses"], "No native Back mouse receipt")
        require(digest(layout) == LAYOUT_HASH and read(layout) == expected, "Back rewrote the saved title")
        d.check("native-back-same-saved-title", {"nativeReturnLabel": back[0]["label"], "before": initial_proof,
            "after": returned_proof, "sameSavedDocumentAndPlacement": True,
            "scope": "Same saved title content; screen object identity is recorded, not required to be reused"})
        d.capture("saved-title-after-world-list-back")

    dump(d.evidence / "capture-request.json", {"id": "finish", "finish": True})
    deadline = time.monotonic() + 10
    while not (d.evidence / "finish.ack.json").exists() and time.monotonic() < deadline: time.sleep(.05)
    require((d.evidence / "finish.ack.json").exists(), "Observer did not finish")
    native.Driver.click(d, returned, "Quit Game")
    require(d.process.wait(timeout=25) == 0, "Native title Quit did not exit normally")
    d.check("native-quit", "Actual saved-title Quit click exited the production client with code zero")
    after = {str(p.relative_to(game)): digest(p) for p in protected}
    observations.update(afterQuit=after,
        changedDuringStartup=[name for name in prepared if prepared[name] != before[name]],
        changedAfterSettledBaseline=[name for name in before if before[name] != after[name]])
    dump(d.evidence / "configuration-observations.json", observations)
    retained = []
    for pin in native.upstream.DEPENDENCIES:
        jar = game / "mods" / pin["file"]
        row = {"file": pin["file"], "bytes": jar.stat().st_size, "sha256": digest(jar)}
        retained.append(row)
    # Preserve the post-exit binary observations before evaluating config guards.
    dump(d.evidence / "retained-binaries-after-quit.json", {**provenance(), "dependencies": retained})
    for pin, row in zip(native.upstream.DEPENDENCIES, retained):
        require(row["bytes"] == pin["bytes"] and row["sha256"] == pin["sha256"], "Retained dependency changed: " + pin["file"])
    require(before == after and digest(layout) == LAYOUT_HASH,
        "Saved title or retained phase settings changed after settled title: " + str(observations["changedAfterSettledBaseline"]))
    require(digest(level) == fixture["sha256"], "List-only navigation rewrote synthetic metadata")
    require(not (game / "saves/menu-works-ui-only/region").exists()
        and not (game / "saves/menu-works-ui-only/playerdata").exists(), "List-only fixture generated gameplay data")
    require(not (game / "config/themenuworks/bootstrap-layout.json").exists()
        and not (game / "config/themenuworks/loading-layout.json").exists(), "Navigation created another phase layout")
    dump(d.evidence / "persistence-and-retention.json", {**provenance(), "status": "PASS",
        "savedLayoutSha256": LAYOUT_HASH, "layoutSemanticSha256": semantic_hash,
        "protectedConfigurationBefore": before, "protectedConfigurationAfter": after,
        "retainedDependenciesAfterQuit": retained, "syntheticLevelMetadataUnchanged": True,
        "worldEntered": False, "otherPhaseLayoutsCreated": False, "navigationExercised": not retention_only})
    d.check("retained-binaries-and-layout", "All five original legacy JARs, saved layout, bootstrap selection and FancyMenu options unchanged")


def index():
    safe(OUT).mkdir(parents=True, exist_ok=True)
    issues = []
    try:
        prior, product, layout = verify_prior()
        for relative in [row["path"] for row in prior["files"]] + ["DRIPPY-BETA4-INDEX.json", "DRIPPY-BETA4-INDEX.md"]:
            target = safe(OUT / ("reused-batch-" + PRIOR_RUN) / relative)
            target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(safe(PRIOR / relative), target)
        (OUT / "libs").mkdir(exist_ok=True); shutil.copyfile(product, OUT / "libs" / PRODUCT)
        shutil.copyfile(layout, OUT / "reused-synthetic-title-layout.json")
    except Exception as error: issues.append("Exact prior batch: " + str(error))
    evidence = native.BASE / SCENARIO / "evidence"
    allowed = {"outcome.json", "observer-result.json", "state.json", "native-actions.json", "fixture-scope.json",
        "retained-inputs.json", "production-log-extract.txt", "world-list-fixture.json", "persistence-and-retention.json",
        "configuration-observations.json", "retained-binaries-after-quit.json", "prepared-retention-snapshot.json"}
    for source in sorted(evidence.glob("*")):
        if not source.is_file() or source.is_symlink() or source.stat().st_size > 8 * 1024 * 1024: continue
        if source.name not in allowed and not source.name.endswith(".capture.json") and source.suffix != ".png": continue
        target = safe(OUT / SCENARIO / source.name); target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(source, target)
    for source, name in ((ROOT / "build/drippy-control/dependencies.lock.json", "retained-dependencies.lock.json"),
                         (ROOT / "build/production-smoke/installation.json", "production-installation.json")):
        if source.exists(): shutil.copyfile(source, OUT / name)
    outcome = read(evidence / "outcome.json") if (evidence / "outcome.json").exists() else {"status": "MISSING"}
    if outcome["status"] != "PASS": issues.append("Saved-title Singleplayer/Back did not pass")
    files = [{"path": str(p.relative_to(OUT)), "bytes": p.stat().st_size, "sha256": digest(p)}
        for p in sorted(OUT.rglob("*")) if p.is_file() and p.name not in {"TITLE-ACTION-INDEX.json", "TITLE-ACTION-INDEX.md"}]
    limits = ["One native XTest saved-title Singleplayer/Back round trip on hosted Ubuntu/Xvfb, 1280x720 GUI scale 3",
        "Approved saved synthetic layout reused byte for byte; no private-layout, removal or replacement parity",
        "One metadata-only disposable world-list row, recognized by native LevelSummary; no world played or world/player data exported",
        "No repeated early/provider, valid/malformed/missing asset, resize, editor, audio, reload or gameplay test",
        "Prior captures retain actual run/candidate/status; all five approved legacy JARs retained unchanged"]
    result = {**provenance(), "status": "PASS" if not issues else "INCOMPLETE_OR_FAILED", "issues": issues,
        "createdUtc": utc(), "scenario": outcome, "newOriginalCaptures": outcome.get("originalCaptures", 0),
        "reusedRunId": PRIOR_RUN, "reusedArtifactId": PRIOR_ARTIFACT, "priorIndexSha256": PRIOR_INDEX_HASH,
        "limits": limits, "files": files,
        "excluded": ["Private art/music/layouts", "world/player data", "full profiles", "dependency/observer JARs", "credentials"]}
    dump(OUT / "TITLE-ACTION-INDEX.json", result)
    (OUT / "TITLE-ACTION-INDEX.md").write_text("\n".join(["# Exact beta.4 saved title Singleplayer and Back", "",
        f"Status: **{result['status']}**", f"Run: {result['runUrl']}", f"Harness: `{result['harnessCommit']}`",
        f"Unchanged candidate: `{PRODUCT}`", f"SHA-256: `{PRODUCT_HASH}`", f"Product source: `{PRODUCT_COMMIT}`", "",
        "New original full-frame PNGs and input/capture sidecars are in saved-title-singleplayer-back/. Earlier originals and provenance remain under reused-batch-47056054212/.",
        "", "## Scope", ""] + ["- " + limit for limit in limits]) + "\n", encoding="utf-8")
    print(json.dumps({key: result[key] for key in ("status", "newOriginalCaptures", "issues")}), flush=True)
    require(not issues, "Incomplete title-action evidence")


def main():
    require_hosted()
    if sys.argv[1:] == ["index"]: index(); return
    require(os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted", "Standard hosted runner only")
    _, product, _ = verify_prior()
    native.PRODUCT_NAME, native.PRODUCT_HASH, native.PRODUCT_COMMIT = PRODUCT, PRODUCT_HASH, PRODUCT_COMMIT
    native.SCENARIO, native.provenance = SCENARIO, provenance
    safe(native.BASE).mkdir(parents=True, exist_ok=True); require(not any(native.BASE.iterdir()), "Fresh fixture required")
    native.launcher.BASE = native.BASE; native.launcher.INSTALL = native.BASE / "installation"; native.launcher.provenance = provenance
    native.upstream.BASE = native.BASE / "original-dependencies"; native.upstream.provenance = provenance
    setup = native.launcher.setup()
    require(digest(native.launcher.INSTALL / "installer.jar") == "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a", "Unapproved installer")
    dependencies = native.upstream.download_dependencies()
    native.launch(setup, product, dependencies, exercise_fn=exercise, prepare_fn=prepare, driver_factory=PointerDriver,
        extra_jvm=("-Dthemenuworks.nativeinput.savedtitleaction=true",))


if __name__ == "__main__": main()
