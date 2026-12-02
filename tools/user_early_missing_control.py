"""One rendered missing-configured-file cold launch on the unchanged exact beta.4 JAR."""
from __future__ import annotations

import json
import os
from pathlib import Path
import re
import shutil
import sys

import user_early_negative_control as negative
from capture_bootstrap import ROOT, require_hosted, utc

user, control = negative.user, negative.control
require, digest, read, dump, safe = user.require, user.digest, user.read, user.dump, user.safe
PRIOR = ROOT / "build/reused-beta4-negative"
STATE = ROOT / "build/user-early-missing"
OUT = ROOT / "build/user-early-missing-evidence"
PRIOR_RUN = "46991138110"
PRIOR_COMMIT = "f48879d4b05a7c76f97444b85afe9d104860609e"
PRIOR_ARTIFACT = "15663139299"
PRIOR_INDEX_HASH = "12cd35f7db33b705e435ccd55c87a6b74425382a09c7c0c07d818be64c64dd2e"
PRODUCT, PRODUCT_HASH, PRODUCT_BYTES = user.PRODUCT, user.PRODUCT_HASH, user.PRODUCT_BYTES
SCENARIO, REFERENCE = user.SCENARIO, user.REFERENCE


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "productCommit": user.PRIOR_COMMIT, "productBuildRunId": user.PRIOR_RUN,
        "productFile": PRODUCT, "productVersion": "0.3.0-beta.4",
        "productSha256": PRODUCT_HASH, "productBytes": PRODUCT_BYTES,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "artifactName": f"menu-works-user-early-missing-evidence-{run}-{commit}"}


def verify_prior():
    require(digest(PRIOR / "NEGATIVE-EARLY-INDEX.json") == PRIOR_INDEX_HASH, "Prior rendered-recovery index differs")
    index = read(PRIOR / "NEGATIVE-EARLY-INDEX.json")
    require(index["status"] == "PASS" and index["runId"] == PRIOR_RUN and index["harnessCommit"] == PRIOR_COMMIT
            and index["productSha256"] == PRODUCT_HASH and len(index["files"]) == 603, "Wrong exact-candidate evidence batch")
    total = 0
    for row in index["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical evidence path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
                and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"],
                "Historical payload differs: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Historical evidence exceeds its byte bound")
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact beta.4 JAR differs")
    return index, product


def create_fixture():
    STATE.mkdir(parents=True, exist_ok=True)
    for name in ("bootstrap-layout.json", "loading-layout.json"):
        shutil.copyfile(safe(PRIOR / name), safe(STATE / name))
    early = read(STATE / "bootstrap-layout.json")
    require(early["phase"] == "BOOTSTRAP" and [e.get("asset") for e in early["elements"] if e.get("asset")] == [REFERENCE],
            "Approved user layout does not reference only the original local animation")
    dump(STATE / "missing-fixture.json", {**provenance(), "reference": REFERENCE,
        "configuredGamePath": "config/themenuworks/assets/" + REFERENCE,
        "inputCondition": "Referenced file is never created or copied into the new disposable profile; nothing is deleted",
        "assetBytesSupplied": 0, "assetFileSupplied": False, "fileSha256": None,
        "rights": "Existing approved original synthetic layouts only; no private layout, art or music",
        "existingUserLayoutBytesUnchanged": True,
        "bootstrapLayoutSha256": digest(STATE / "bootstrap-layout.json"),
        "loadingLayoutSha256": digest(STATE / "loading-layout.json"),
        "reusedRenderedMalformedRun": PRIOR_RUN, "reusedValidAndHeadlessRun": "46986241865",
        "headlessRerun": False, "validGifRerun": False, "malformedGifRerun": False})


def missing_state(state):
    trace = state.get("resourceLoad", {}).get("asset", {})
    return (state.get("failed") is True and state.get("hookInstalled") is True and state.get("initializationCount") == 1
        and state.get("failureReference") == REFERENCE and state.get("failureType") == "NoSuchFileException"
        and state.get("nativeEarlyFrames", 0) >= 3 and state.get("customEarlyFrames") == 0
        and state.get("customHandoffFrames") == 0 and state.get("firstCustomEpochMillis") == 0
        and all(state.get(key) == 0 for key in ("retainedBytes", "nativePixelBytes", "gpuBytes", "queuedAssetRequests"))
        and trace.get("decoder") == "imageio" and trace.get("status") == "NoSuchFileException"
        and trace.get("workerStarted") is True and trace.get("deadlineIncludesQueue") is True
        and trace.get("deadlineMillis") == 1500 and trace.get("failureStage") == "input-read"
        and all(trace.get(key) == -1 for key in ("inputReadNanos", "readerOrIntegrityNanos", "pixelsNanos"))
        and 0 <= trace.get("requestNanos", -1) < 1_500_000_000)


def early_sample(value, pid, title, scenario):
    return (user.early_sample(value, pid, title, scenario) and value.get("nativeFallbackObserved") is True
        and missing_state(value.get("providerDiagnostics", {}))
        and value.get("userAnimation", {}).get("reference") == REFERENCE
        and value.get("userAnimation", {}).get("rendererPresent") is False
        and value.get("userAnimation", {}).get("distinctObservedEarlyFrames") == 0)


def capture(evidence, pid, title, before, metadata):
    if not user.original_capture(evidence, pid, title, before, metadata): return False
    source = evidence / metadata["screenshot"]
    target = evidence / "missing-user-early-native-fallback.png"; source.replace(target)
    metadata["screenshot"] = target.name
    metadata["scope"] = "Actual Menu Works-selected early window retaining genuine native rendering because the unchanged user layout's configured local animation file is absent"
    metadata["nativeFallbackCapture"] = True; metadata["expectedMissingFile"] = True
    try: metadata["nativeFallbackPixelProof"] = negative.fallback_pixels(target, metadata["width"], metadata["height"])
    except Exception:
        metadata["status"] = "PIXEL_PROOF_FAILED"
        raise
    return True


def configure():
    user.configure()
    # Reuse only the existing read-only native pixel check, pointed at the identical layout.
    negative.STATE = STATE
    control.provenance = provenance; control.launcher.provenance = provenance
    control.early_sample, control.attempt_capture = early_sample, capture


def retained_inputs():
    game = control.BASE / SCENARIO
    if not game.is_dir(): return
    rows = []
    for pin in control.DEPENDENCIES:
        source = game / "mods" / pin["file"]
        require(source.stat().st_size == pin["bytes"] and digest(source) == pin["sha256"], "Retained dependency changed: " + pin["file"])
        rows.append({"file": pin["file"], "sha256": pin["sha256"], "bytes": pin["bytes"]})
    product = game / "mods" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact product changed")
    require(not os.path.lexists(game / "config/themenuworks/assets" / REFERENCE), "Configured missing file appeared during launch")
    for name in ("bootstrap-layout.json", "loading-layout.json"):
        require(digest(game / "config/themenuworks" / name) == digest(STATE / name), "Supplied layout changed: " + name)
    dump(STATE / "retained-inputs.json", {**provenance(), "status": "PASS", "dependenciesAfterCold": rows,
        "productBytesUnchanged": True, "configuredAssetStillAbsent": True, "suppliedLayoutBytesUnchanged": True})


def run():
    require(not (STATE / "run-summary.json").exists(), "Refusing to repeat the configured-file missing observation")
    summary = {**provenance(), "status": "STARTING", "startedUtc": utc(), "coldLaunchAttempts": 0}
    dump(STATE / "run-summary.json", summary)
    try:
        _, product = verify_prior(); create_fixture()
        manifests, libraries, assets, asset_index = control.launcher.setup()
        require(digest(control.launcher.INSTALL / "installer.jar") == user.INSTALLER_HASH, "Approved installer differs")
        dependencies = control.download_dependencies(); legacy_fixtures = control.create_fixtures()
        dump(STATE / "fixture-scope.json", {**provenance(), "scenario": SCENARIO, "maximumColdLaunches": 1,
            "reusedExactProduct": True, "productRebuilt": False, "earlyReference": REFERENCE,
            "expectedConfiguredFileMissing": True, "privateInputs": False,
            "retainedDependencies": [{"file": pin["file"], "sha256": pin["sha256"]} for pin in control.DEPENDENCIES],
            "validUserColdRerun": False, "malformedUserColdRerun": False, "builtinColdRerun": False,
            "headlessRerun": False, "toolbarRerun": False, "resourceReloadRequested": False})
        summary["coldLaunchAttempts"] = 1; dump(STATE / "run-summary.json", summary)
        summary["outcome"] = control.launch(SCENARIO, manifests, libraries, assets, asset_index, product, dependencies,
            legacy_fixtures, loading_layout=STATE / "loading-layout.json", cold_only=True,
            bootstrap_layout=STATE / "bootstrap-layout.json", bootstrap_asset=None,
            expect_bootstrap_failure=True, expect_bootstrap_missing=True)
        evidence = control.BASE / SCENARIO / "evidence"
        live, result, captured = read(evidence / "provider-live.json"), read(evidence / "drippy-result.json"), read(evidence / "bootstrap-capture.json")
        require(live.get("status") == "NATIVE_FALLBACK_HANDED_OFF" and live.get("nativeFallbackObserved") is True
                and missing_state(live.get("providerDiagnostics", {})), "Missing-file native rendering did not complete handoff")
        require(live["userAnimation"].get("rendererPresent") is False
                and live["userAnimation"].get("distinctObservedEarlyFrames") == 0, "Absent file reached a custom renderer")
        final = result["providerAfterCold"]["providerDiagnostics"]
        require(result["status"] == "PASS" and result.get("expectedUserEarlyMissing") is True and missing_state(final)
                and final["handedOff"] is True and result["resourceReloadRequested"] is False, "Missing-file/title result differs")
        require(captured["status"] == "CAPTURED" and captured.get("expectedMissingFile") is True
                and captured.get("configuredEarlyFileAbsentBeforeLaunch") is True
                and captured.get("configuredEarlyFileAbsentAfterExit") is True
                and captured.get("nativeFallbackPixelProof", {}).get("customBackgroundPixels") == 0, "Missing actual absent-file/native-pixel proof")
        summary.update({"status": "PASS", "earlyMissingFile": final, "localAnimation": live["userAnimation"],
            "nativeFallbackPixelProof": captured["nativeFallbackPixelProof"], "laterOverlayAndNativeQuit": "PASS"})
    except BaseException as error:
        summary["status"] = "FAIL"; summary["failure"] = f"{type(error).__name__}: {error}"
        raise
    finally:
        try: retained_inputs()
        except BaseException as error:
            summary["status"] = "FAIL"; summary["retainedInputFailure"] = str(error); raise
        finally:
            summary["finishedUtc"] = utc(); dump(STATE / "run-summary.json", summary)


def stage():
    safe(OUT)
    if OUT.exists(): shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    records, images, errors = [], [], []
    def copy(source, relative, kind):
        source, target = safe(source), safe(OUT / relative)
        require(source.is_file() and source.stat().st_size <= 32 * 1024 * 1024, "Missing/oversized evidence: " + relative)
        data = source.read_bytes()
        if source.suffix in {".json", ".txt", ".md", ".xml", ".html", ".css", ".js"}:
            require(not re.search(rb"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+[A-Za-z0-9_./+=-]{20,})\b|-----BEGIN (?:RSA |OPENSSH )?PRIVATE KEY-----", data), "Credential-shaped evidence blocked")
        target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(data)
        row = {"path": relative, "kind": kind, "bytes": len(data), "sha256": digest(target)}; records.append(row); return row
    try:
        prior, product = verify_prior(); copy(product, "libs/" + PRODUCT, "exact unchanged beta.4 product")
        for row in prior["files"]:
            copy(PRIOR / row["path"], "reused-malformed-" + PRIOR_RUN + "/" + row["path"], "unchanged prior evidence with original candidate/run/status")
        for name in ("NEGATIVE-EARLY-INDEX.json", "NEGATIVE-EARLY-INDEX.md"):
            copy(PRIOR / name, "reused-malformed-" + PRIOR_RUN + "/" + name, "unchanged prior index")
    except Exception as error: errors.append("Previous evidence: " + str(error))
    for source in sorted(STATE.glob("*.json")):
        copy(source, source.name, "current missing-file result or provenance")
    for source in [ROOT / "build/drippy-control/dependencies.lock.json", ROOT / "build/drippy-control/fixture-manifest.json", ROOT / "build/production-smoke/installation.json"]:
        if source.is_file(): copy(source, source.name, "approved disposable fixture provenance")
    evidence = control.BASE / SCENARIO / "evidence"
    for name in sorted(control.ALLOWED_REPORTS):
        source = evidence / name
        if source.is_file(): copy(source, "cold-missing-user/" + name, "current single-cold original report")
    for source in sorted(evidence.glob("*.png")):
        if source.name.endswith(".tmp.png"): continue
        phase = ("native-early-fallback-after-configured-file-absent" if source.name == "missing-user-early-native-fallback.png"
                 else "settled-title" if source.name == "native-title-after-cold.png"
                 else "failed-assertion-diagnostic" if source.name == "failure.png" else "later-cold-resource-overlay")
        row = copy(source, "cold-missing-user/" + source.name, "original untouched current-run capture")
        images.append({**row, **provenance(), "scenario": SCENARIO, "phase": phase, "reused": False})
    require(len(images) <= 16, "Unexpected capture count")
    if read(STATE / "run-summary.json").get("status") != "PASS": errors.append("Focused configured-file missing case did not pass; see original reports/logs")
    index = {**provenance(), "status": "PASS" if not errors else "INCOMPLETE_OR_FAILED", "createdUtc": utc(),
        "issues": errors, "files": records, "screenshots": images, "newOriginalCaptures": len(images),
        "reusedRunId": PRIOR_RUN, "reusedArtifactId": PRIOR_ARTIFACT, "reusedIndexSha256": PRIOR_INDEX_HASH,
        "limits": ["One configured-animation-file missing cold launch only; no valid/malformed/built-in cold case, headless transaction, toolbar, separate reload, audio or original Drippy control rerun",
                   "Absent file is detected at normal bounded input read before any image reader; not a decoder rejection of malformed bytes",
                   "Genuine native fallback is attributed to the actual selected menuworks_early provider; not successful custom early rendering or a stock-provider substitute",
                   "Later custom visibility may occur during the actual completion/fade interval; original captures retain reloadDone and raw progress",
                   "Native Quit uses its actual existing button callback; no new pointer/editor test",
                   "No private Unyielding layout/assets/music, Windows/DPI result, or full FancyMenu/Drippy replacement/removal parity"],
        "excluded": ["dependency JARs", "observer JAR", "profiles/player data", "credentials"]}
    dump(OUT / "MISSING-EARLY-INDEX.json", index)
    lines = ["# Exact beta.4 configured local animation file missing at cold launch", "", f"Status: **{index['status']}**.", "",
             f"Run: {index['runUrl']}", f"Harness: `{index['harnessCommit']}`", f"Exact JAR: `{PRODUCT}` / `{PRODUCT_HASH}`", "",
             "## Original current captures", "", "| File | Actual phase |", "| --- | --- |"]
    lines.extend(f"| `{row['path']}` | {row['phase']} |" for row in images)
    lines.extend(["", "## Scope", "", *["- " + item for item in index["limits"]], "", *["- " + item for item in errors], ""])
    (OUT / "MISSING-EARLY-INDEX.md").write_text("\n".join(lines), encoding="utf-8")
    print(json.dumps({"status": index["status"], "originalCaptures": len(images), "issues": errors}), flush=True)
    return not errors


def main():
    require_hosted()
    require(os.environ.get("GITHUB_REPOSITORY") == "WeepingAngeIs/zThe-menu-Works" and os.environ.get("GITHUB_REF") == "refs/heads/feature/title-editor", "Unexpected scope")
    require(os.environ.get("GITHUB_RUN_ATTEMPT") == "1", "No repeated attempt is authorized")
    configure()
    if len(sys.argv) == 2 and sys.argv[1] == "index": raise SystemExit(0 if stage() else 1)
    require(len(sys.argv) == 1, "Only one focused cold observation or its index is supported")
    run()


if __name__ == "__main__": main()
