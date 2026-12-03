"""Independent corrected post-exit retention; reuse native navigation proof.

One exact beta.4 process reaches the existing saved synthetic title and exits
through native Quit. The shared corrected guard runs with navigation skipped.
"""
from __future__ import annotations

import json
import os
from pathlib import Path
import shutil
import sys

import saved_title_action_control as action
import native_input_control as native
from toolbar_control import PointerDriver
from capture_bootstrap import ROOT, require_hosted, utc

require, digest, read, dump, safe = native.require, native.digest, native.read, native.dump, native.safe
PRIOR = ROOT / "build/reused-title-action"
OUT = ROOT / "build/title-retention-evidence"
PRIOR_RUN = "47081268807"
PRIOR_COMMIT = "51b275ce02660ca05bdfd822fab3afb68e75de0a"
PRIOR_ARTIFACT = "15705767890"
PRIOR_INDEX_HASH = "d993a31049dc0a56527abb74e86b46b4572515a904e637262c70ac8d1f691744"
SCENARIO = "saved-title-post-exit-retention"
PRODUCT, PRODUCT_HASH, PRODUCT_BYTES = action.PRODUCT, action.PRODUCT_HASH, action.PRODUCT_BYTES
PRODUCT_COMMIT, LAYOUT_HASH = action.PRODUCT_COMMIT, action.LAYOUT_HASH


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "productFile": PRODUCT, "productSha256": PRODUCT_HASH, "productBytes": PRODUCT_BYTES,
        "productCommit": PRODUCT_COMMIT, "productBuildRunId": "46968115043",
        "artifactName": f"menu-works-title-retention-evidence-{run}-{commit}"}


def verify_prior():
    require(digest(PRIOR / "TITLE-ACTION-INDEX.json") == PRIOR_INDEX_HASH, "Original partial index differs")
    prior = read(PRIOR / "TITLE-ACTION-INDEX.json")
    require(prior["status"] == "INCOMPLETE_OR_FAILED" and prior["runId"] == PRIOR_RUN
        and prior["harnessCommit"] == PRIOR_COMMIT and prior["productSha256"] == PRODUCT_HASH
        and len(prior["files"]) == 692, "Wrong original partial batch")
    total = 0
    for row in prior["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
            and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"],
            "Historical evidence changed: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Prior batch exceeds bound")
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact candidate changed")
    layout = PRIOR / "reused-synthetic-title-layout.json"
    require(layout.stat().st_size == 4189 and digest(layout) == LAYOUT_HASH, "Original synthetic saved layout changed")
    old = prior["scenario"]
    require(old["status"] == "FAIL" and old["clientExitCode"] == 0 and old["productBytesUnchanged"]
        and old["errors"] == ["AssertionError: Saved title or retained phase settings changed"], "Wrong historical limitation")
    checks = {c["name"]: c for c in old["checks"]}
    for name in ("exact-saved-synthetic-title", "native-singleplayer-world-list", "native-back-same-saved-title", "native-quit"):
        require(checks.get(name, {}).get("status") == "PASS", "Missing reusable native proof: " + name)
    back = checks["native-back-same-saved-title"]["detail"]
    require(back["sameSavedDocumentAndPlacement"] and back["nativeReturnLabel"] == "Back", "Wrong native return proof")
    require(back["before"]["layoutSemanticSha256"] == back["after"]["layoutSemanticSha256"]
        and back["before"]["positions"] == back["after"]["positions"], "Historical saved title differs")
    observer = read(PRIOR / "saved-title-singleplayer-back/observer-result.json")
    require(observer["status"] == "COMPLETE" and observer["loadedProductSha256"] == PRODUCT_HASH, "Wrong historical runtime")
    proof = {"runId": PRIOR_RUN, "harnessCommit": PRIOR_COMMIT, "artifactId": PRIOR_ARTIFACT,
        "originalOverallStatus": "FAIL", "reusedNativeNavigationStatus": "PASS",
        "sourceIndexSha256": PRIOR_INDEX_HASH, "productSha256": PRODUCT_HASH,
        "savedLayoutSha256": LAYOUT_HASH, "layoutSemanticSha256": back["before"]["layoutSemanticSha256"],
        "checks": [{"name": name, "status": checks[name]["status"]} for name in checks],
        "scope": "Original native Singleplayer, world list, Back and Quit reused; original guard failure remains labelled"}
    return prior, product, layout, proof


def configure():
    native.PRODUCT_NAME, native.PRODUCT_HASH, native.PRODUCT_COMMIT = PRODUCT, PRODUCT_HASH, PRODUCT_COMMIT
    native.SCENARIO, native.provenance = SCENARIO, provenance
    action.PRIOR, action.LAYOUT_PATH = PRIOR, "reused-synthetic-title-layout.json"
    action.SCENARIO, action.provenance = SCENARIO, provenance


def prepare(product, dependencies):
    game, evidence = action.prepare(product, dependencies)
    scope = read(evidence / "fixture-scope.json")
    scope.update(scope="Only independent post-exit configuration/binary retention with the shared corrected guard",
        navigationReusedFrom=PRIOR_RUN, navigationRepeated=False,
        input="One native Quit click only; no Singleplayer, Back, editor, resize, reload or gameplay input",
        worldListFixture="Existing metadata-only fixture retained but not opened or entered")
    dump(evidence / "fixture-scope.json", scope)
    return game, evidence


def exercise(driver):
    action.exercise(driver, retention_only=True)
    require(len(driver.actions) == 2 and driver.actions[0]["command"][1] == "mousemove"
        and driver.actions[1]["command"] == ["xdotool", "click", "1"], "Unrelated native input was repeated")
    driver.check("only-native-quit-input", "One move to Quit and one native click; Singleplayer/Back proof was reused")


def index():
    safe(OUT).mkdir(parents=True, exist_ok=True)
    issues, proof = [], {}
    try:
        prior, product, layout, proof = verify_prior()
        for relative in [row["path"] for row in prior["files"]] + ["TITLE-ACTION-INDEX.json", "TITLE-ACTION-INDEX.md"]:
            target = safe(OUT / ("reused-batch-" + PRIOR_RUN) / relative)
            target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(safe(PRIOR / relative), target)
        (OUT / "libs").mkdir(exist_ok=True); shutil.copyfile(product, OUT / "libs" / PRODUCT)
        shutil.copyfile(layout, OUT / "reused-synthetic-title-layout.json")
        dump(OUT / "reused-navigation-proof.json", proof)
    except Exception as error: issues.append("Original navigation proof: " + str(error))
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
    if outcome["status"] != "PASS": issues.append("Independent corrected retention guard did not pass")
    observations = read(evidence / "configuration-observations.json") if (evidence / "configuration-observations.json").exists() else {}
    if outcome["status"] == "PASS":
        require(observations["navigationExercised"] is False and observations["changedAfterSettledBaseline"] == [],
            "Passing retention result did not use the independent settled baseline")
    files = [{"path": str(p.relative_to(OUT)), "bytes": p.stat().st_size, "sha256": digest(p)}
        for p in sorted(OUT.rglob("*")) if p.is_file() and p.name not in {"TITLE-RETENTION-INDEX.json", "TITLE-RETENTION-INDEX.md"}]
    limits = ["One actual native title-to-Quit observation on exact unchanged beta.4; same approved retained binaries and synthetic layout",
        "Shared corrected guard compares settled-title configuration against post-exit files and records pre-launch/startup changes separately",
        "Native Singleplayer/Back proof and its three captures reused from 47081268807, not repeated or relabelled as this run",
        "Original failed run remains failed; composed evidence does not reconstruct its lost per-file hashes",
        "No new early provider, loading/reload, resize, editor, audio, world gameplay, private-layout or removal/replacement parity exercise"]
    result = {**provenance(), "status": "PASS" if not issues else "INCOMPLETE_OR_FAILED", "issues": issues,
        "createdUtc": utc(), "scenario": outcome, "newOriginalCaptures": outcome.get("originalCaptures", 0),
        "reusedRunId": PRIOR_RUN, "reusedArtifactId": PRIOR_ARTIFACT, "priorIndexSha256": PRIOR_INDEX_HASH,
        "reusedNavigationProof": proof, "configurationObservations": observations, "limits": limits, "files": files,
        "excluded": ["Private art/music/layouts", "world/player data", "full profiles", "dependency/observer JARs", "credentials"]}
    dump(OUT / "TITLE-RETENTION-INDEX.json", result)
    (OUT / "TITLE-RETENTION-INDEX.md").write_text("\n".join(["# Exact beta.4 independent post-exit retention", "",
        f"Status: **{result['status']}**", f"Run: {result['runUrl']}", f"Harness: {result['harnessCommit']}",
        f"Unchanged candidate: {PRODUCT}", f"SHA-256: {PRODUCT_HASH}", f"Product source: {PRODUCT_COMMIT}", "",
        "New guard diagnostics and one original title capture are in saved-title-post-exit-retention/. Navigation captures and their failed-overall source attribution remain under reused-batch-47081268807/.",
        "", "## Scope", ""] + ["- " + limit for limit in limits]) + "\n", encoding="utf-8")
    retained_path = evidence / "retained-binaries-after-quit.json"
    observer_path = evidence / "observer-result.json"
    # Emit only approved fixture hashes, version metadata and result diagnostics.
    # This lets the original hosted log stand on its own even if a reader cannot
    # download the full artifact. No configuration text, world data or tokens.
    observer = read(observer_path) if observer_path.exists() else {}
    print("RETENTION_EVIDENCE=" + json.dumps({**provenance(),
        "status": result["status"], "issues": issues,
        "indexSha256": digest(OUT / "TITLE-RETENTION-INDEX.json"), "indexedPayloads": len(files),
        "newOriginalCaptures": result["newOriginalCaptures"], "configurationObservations": observations,
        "checks": [{"name": c["name"], "status": c["status"]} for c in outcome.get("checks", [])],
        "clientExitCode": outcome.get("clientExitCode"), "productBytesUnchanged": outcome.get("productBytesUnchanged"),
        "versions": observer.get("versions"), "java": observer.get("java"),
        "loadedProductSha256": observer.get("loadedProductSha256"), "loadedProductBytes": observer.get("loadedProductBytes"),
        "retainedBinaries": read(retained_path) if retained_path.exists() else {},
        "newCaptures": [r for r in files if r["path"].startswith(SCENARIO + "/") and r["path"].endswith(".png")],
        "reusedNavigationProof": proof}), flush=True)
    require(not issues, "Incomplete corrected retention evidence")


def main():
    require_hosted()
    if sys.argv[1:] == ["index"]: index(); return
    require(os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted", "Standard free hosted runner only")
    _, product, _, _ = verify_prior()
    configure()
    safe(native.BASE).mkdir(parents=True, exist_ok=True); require(not any(native.BASE.iterdir()), "Fresh fixture required")
    native.launcher.BASE = native.BASE; native.launcher.INSTALL = native.BASE / "installation"; native.launcher.provenance = provenance
    native.upstream.BASE = native.BASE / "original-dependencies"; native.upstream.provenance = provenance
    setup = native.launcher.setup()
    require(digest(native.launcher.INSTALL / "installer.jar") == "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a", "Unapproved installer")
    dependencies = native.upstream.download_dependencies()
    native.launch(setup, product, dependencies, exercise_fn=exercise, prepare_fn=prepare, driver_factory=PointerDriver,
        extra_jvm=("-Dthemenuworks.nativeinput.savedtitleaction=true",))


if __name__ == "__main__": main()
