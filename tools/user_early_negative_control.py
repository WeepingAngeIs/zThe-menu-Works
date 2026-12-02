"""One bounded confirmation after a diagnosed observer failure; exact beta.4 is unchanged."""
from __future__ import annotations

import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

import user_early_control as user
from capture_bootstrap import ROOT, require_hosted, utc

control = user.control
require, digest, read, dump, safe = user.require, user.digest, user.read, user.dump, user.safe
PREVIOUS = ROOT / "build/reused-negative-first"
PRIOR = PREVIOUS / "reused-valid-user-46986241865"
STATE = ROOT / "build/user-early-negative"
OUT = ROOT / "build/user-early-negative-evidence"
PRIOR_RUN = "46986241865"
PRIOR_COMMIT = "504265967e14aba0c63ee9d7df86a9613568bc26"
PRIOR_ARTIFACT = "15661634769"
PRIOR_INDEX_HASH = "a40e216e2edd063d490b03d7670ea449c8a243da71d9d667f608d0b640dae254"
PREVIOUS_RUN = "46989735182"
PREVIOUS_COMMIT = "862655c9ede37846165782d39518a3722afcba21"
PREVIOUS_ARTIFACT = "15663193250"
PREVIOUS_INDEX_HASH = "40536ffd75ed6064a80da51f6afb0f0f75b4aee545df8e71605153d9a92bae0d"
PRODUCT, PRODUCT_HASH, PRODUCT_BYTES = user.PRODUCT, user.PRODUCT_HASH, user.PRODUCT_BYTES
SCENARIO, REFERENCE = user.SCENARIO, user.REFERENCE
# GIF89a + a 32x32 logical screen descriptor declaring a four-color global table.
# The entire required color table and image blocks are intentionally absent.
MALFORMED = bytes.fromhex("47494638396120002000810000")
IO_ERRORS = {"IOException", "IIOException", "EOFException"}


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "productCommit": user.PRIOR_COMMIT, "productBuildRunId": user.PRIOR_RUN,
        "productFile": PRODUCT, "productVersion": "0.3.0-beta.4",
        "productSha256": PRODUCT_HASH, "productBytes": PRODUCT_BYTES,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "artifactName": f"menu-works-user-early-negative-evidence-{run}-{commit}"}


def verify_prior():
    require(digest(PREVIOUS / "NEGATIVE-EARLY-INDEX.json") == PREVIOUS_INDEX_HASH, "Original failed-observer index differs")
    previous = read(PREVIOUS / "NEGATIVE-EARLY-INDEX.json")
    require(previous["status"] == "INCOMPLETE_OR_FAILED" and previous["runId"] == PREVIOUS_RUN
            and previous["harnessCommit"] == PREVIOUS_COMMIT and previous["productSha256"] == PRODUCT_HASH
            and len(previous["files"]) == 578, "Wrong original negative-path evidence")
    previous_total = 0
    for row in previous["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid original negative evidence path")
        source = safe(PREVIOUS / relative)
        require(source.resolve().is_relative_to(PREVIOUS) and source.stat().st_size == row["bytes"]
                and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"], "Original negative payload differs: " + str(relative))
        previous_total += row["bytes"]
    require(previous_total <= 256 * 1024 * 1024, "Original negative batch exceeds its byte bound")
    require(digest(PRIOR / "USER-EARLY-INDEX.json") == PRIOR_INDEX_HASH, "Prior valid-user evidence index differs")
    index = read(PRIOR / "USER-EARLY-INDEX.json")
    require(index["status"] == "PASS" and index["runId"] == PRIOR_RUN and index["harnessCommit"] == PRIOR_COMMIT
            and index["productSha256"] == PRODUCT_HASH and len(index["files"]) == 554, "Wrong previous exact-candidate batch")
    total = 0
    for row in index["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
                and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"], "Historical payload differs: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Historical batch exceeds its byte bound")
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact beta.4 JAR differs")
    return index, product


def create_fixture():
    STATE.mkdir(parents=True, exist_ok=True)
    for name in ("bootstrap-layout.json", "loading-layout.json"):
        shutil.copyfile(safe(PRIOR / name), safe(STATE / name))
    early = read(STATE / "bootstrap-layout.json")
    require(early["phase"] == "BOOTSTRAP" and [e.get("asset") for e in early["elements"] if e.get("asset")] == [REFERENCE],
            "Existing user layout does not reference only the local fixture")
    asset = safe(STATE / "fixtures/user-early.gif")
    asset.parent.mkdir(parents=True); asset.write_bytes(MALFORMED)
    require(len(MALFORMED) == 13, "Malformed fixture size differs")
    dump(STATE / "malformed-fixture.json", {**provenance(), "reference": REFERENCE,
        "bytes": len(MALFORMED), "sha256": digest(asset), "hex": MALFORMED.hex(),
        "format": "Original GIF89a screen descriptor, deliberately truncated before its required global color table",
        "declaredCanvas": [32, 32], "completeImages": 0,
        "rights": "Original synthetic malformed bytes; no private or third-party artwork, layout or music",
        "notShippedInProduct": True, "existingUserLayoutBytesUnchanged": True,
        "bootstrapLayoutSha256": digest(STATE / "bootstrap-layout.json"),
        "loadingLayoutSha256": digest(STATE / "loading-layout.json"),
        "reusedPositiveAndHeadlessRun": PRIOR_RUN, "headlessRerun": False})
    return asset


def rejected_state(state):
    trace = state.get("resourceLoad", {}).get("asset", {})
    return (state.get("failed") is True and state.get("hookInstalled") is True and state.get("initializationCount") == 1
        and state.get("failureReference") == REFERENCE and state.get("failureType") in IO_ERRORS
        and state.get("nativeEarlyFrames", 0) >= 3 and state.get("customEarlyFrames") == 0
        and state.get("customHandoffFrames") == 0 and state.get("firstCustomEpochMillis") == 0
        and all(state.get(key) == 0 for key in ("retainedBytes", "nativePixelBytes", "gpuBytes", "queuedAssetRequests"))
        and trace.get("decoder") == "imageio" and trace.get("status") in IO_ERRORS
        and trace.get("workerStarted") is True and trace.get("deadlineIncludesQueue") is True
        and trace.get("deadlineMillis") == 1500 and str(trace.get("failureStage", "")).startswith("imageio-")
        and trace.get("readerOrIntegrityNanos", -1) >= 0 and 0 <= trace.get("requestNanos", -1) < 1_500_000_000)


def early_sample(value, pid, title, scenario):
    return (user.early_sample(value, pid, title, scenario) and value.get("nativeFallbackObserved") is True
        and rejected_state(value.get("providerDiagnostics", {}))
        and value.get("userAnimation", {}).get("reference") == REFERENCE
        and value.get("userAnimation", {}).get("rendererPresent") is False
        and value.get("userAnimation", {}).get("distinctObservedEarlyFrames") == 0)


def fallback_pixels(path, width, height):
    require((width, height) == (854, 480), "Unexpected approved native-window size")
    raw = subprocess.run(["convert", str(path), "-depth", "8", "rgba:-"], capture_output=True, check=True, timeout=4).stdout
    require(len(raw) == width * height * 4, "Unexpected framebuffer pixel export")
    early = read(STATE / "bootstrap-layout.json")
    background = next(e["color"] for e in early["elements"] if e.get("background")) & 0xffffffff
    custom_background = ((background >> 16) & 255, (background >> 8) & 255, background & 255)
    scale = min(width / 640, height / 360)
    left, top, right, bottom = width - 88 * scale, height - 88 * scale, width - 16 * scale, height - 16 * scale
    amber_right_border = cyan = background_pixels = native_red = bright = 0
    for y in range(height):
        for x in range(width):
            offset = (y * width + x) * 4; rgb = tuple(raw[offset:offset + 3]); r, g, b = rgb
            if rgb == custom_background: background_pixels += 1
            if r >= 180 and g <= 100 and b <= 110: native_red += 1
            if r >= 200 and g >= 200 and b >= 200: bright += 1
            if left <= x <= right and top <= y <= bottom:
                if rgb == (65, 221, 203): cyan += 1
                # Native NeoForge's fox can occupy the opposite edge; inspect the
                # distinctive custom GIF's far-right border, away from that icon.
                if x >= right - 8 * scale and rgb == (255, 181, 78): amber_right_border += 1
    require(native_red > width * height // 2 and bright >= 500, "Native fallback lacks its visible pinned native backdrop/status pixels")
    require(background_pixels == 0 and amber_right_border == 0 and cyan == 0, "Custom decoration pixels remained in the native fallback")
    return {"source": "Read-only analysis of the untouched external native-window PNG; paired with zero custom frames and zero renderer resources",
        "customBackgroundPixels": background_pixels, "customCyanPixelsInExpectedBounds": cyan,
        "customAmberRightBorderPixels": amber_right_border, "nativeRedPixels": native_red,
        "brightNativeStatusPixels": bright, "expectedCustomBounds": [left, top, right, bottom],
        "customBackgroundRgb": list(custom_background), "noImageEdits": True}


def capture(evidence, pid, title, before, metadata):
    if not user.original_capture(evidence, pid, title, before, metadata): return False
    source = evidence / metadata["screenshot"]
    target = evidence / "malformed-user-early-native-fallback.png"; source.replace(target)
    metadata["screenshot"] = target.name
    metadata["scope"] = "Actual Menu Works-selected early window retaining genuine native rendering after expected malformed local-GIF rejection"
    metadata["nativeFallbackCapture"] = True; metadata["expectedRejection"] = True
    try: metadata["nativeFallbackPixelProof"] = fallback_pixels(target, metadata["width"], metadata["height"])
    except Exception:
        metadata["status"] = "PIXEL_PROOF_FAILED"
        raise
    return True


def configure():
    user.configure()
    user.STATE = STATE; user.provenance = provenance
    control.provenance = provenance; control.launcher.provenance = provenance
    control.early_sample, control.attempt_capture = early_sample, capture


def run():
    require(not (STATE / "run-summary.json").exists(), "Refusing to repeat the malformed-GIF observation")
    summary = {**provenance(), "status": "STARTING", "startedUtc": utc(), "coldLaunchAttempts": 0}
    dump(STATE / "run-summary.json", summary); asset = None
    try:
        _, product = verify_prior(); asset = create_fixture()
        manifests, libraries, assets, asset_index = control.launcher.setup()
        require(digest(control.launcher.INSTALL / "installer.jar") == user.INSTALLER_HASH, "Approved NeoForge installer differs")
        dependencies = control.download_dependencies(); legacy_fixtures = control.create_fixtures()
        dump(STATE / "fixture-scope.json", {**provenance(), "scenario": SCENARIO, "maximumColdLaunches": 1,
            "observerCorrectionSourceRun": PREVIOUS_RUN,
            "observerCorrection": "Recovery allows later custom pixel proof during the real completion/fade interval; native progress must still be observed before completion. Positive cases are unchanged.",
            "reusedExactProduct": True, "productRebuilt": False, "earlyReference": REFERENCE,
            "expectedMalformedLocalFailure": True, "privateInputs": False,
            "retainedDependencies": [{"file": pin["file"], "sha256": pin["sha256"]} for pin in control.DEPENDENCIES],
            "validUserColdRerun": False, "builtinColdRerun": False, "headlessRerun": False,
            "toolbarRerun": False, "resourceReloadRequested": False})
        summary["coldLaunchAttempts"] = 1; dump(STATE / "run-summary.json", summary)
        summary["outcome"] = control.launch(SCENARIO, manifests, libraries, assets, asset_index, product, dependencies,
            legacy_fixtures, loading_layout=STATE / "loading-layout.json", cold_only=True,
            bootstrap_layout=STATE / "bootstrap-layout.json", bootstrap_asset=asset, expect_bootstrap_failure=True)
        evidence = control.BASE / SCENARIO / "evidence"
        live, result, captured = read(evidence / "provider-live.json"), read(evidence / "drippy-result.json"), read(evidence / "bootstrap-capture.json")
        require(live.get("status") == "NATIVE_FALLBACK_HANDED_OFF" and live.get("nativeFallbackObserved") is True
                and rejected_state(live.get("providerDiagnostics", {})), "Malformed local input did not retain native early rendering through handoff")
        require(live["userAnimation"].get("rendererPresent") is False
                and live["userAnimation"].get("distinctObservedEarlyFrames") == 0, "Failed asset reached a custom renderer")
        final = result["providerAfterCold"]["providerDiagnostics"]
        require(result["status"] == "PASS" and result["expectedUserEarlyFailure"] is True and rejected_state(final)
                and final["handedOff"] is True and result["resourceReloadRequested"] is False, "Expected rejection/later-title result differs")
        require(captured["status"] == "CAPTURED" and captured.get("expectedRejection") is True
                and captured.get("nativeFallbackPixelProof", {}).get("customBackgroundPixels") == 0, "Missing actual native fallback pixel proof")
        summary.update({"status": "PASS", "earlyRejection": final, "localAnimation": live["userAnimation"],
                        "nativeFallbackPixelProof": captured["nativeFallbackPixelProof"], "laterOverlayAndNativeQuit": "PASS"})
    except BaseException as error:
        summary["status"] = "FAIL"; summary["failure"] = f"{type(error).__name__}: {error}"
        raise
    finally:
        try:
            if asset is not None: user.retained_inputs(asset)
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
        for row in read(PREVIOUS / "NEGATIVE-EARLY-INDEX.json")["files"]:
            copy(PREVIOUS / row["path"], "previous-malformed-" + PREVIOUS_RUN + "/" + row["path"], "unchanged original failed-observer and nested passing evidence with original candidate/run/status")
        for name in ("NEGATIVE-EARLY-INDEX.json", "NEGATIVE-EARLY-INDEX.md"):
            copy(PREVIOUS / name, "previous-malformed-" + PREVIOUS_RUN + "/" + name, "unchanged original failed-observer index; never relabeled passing")
    except Exception as error: errors.append("Previous evidence: " + str(error))
    for source in sorted(STATE.glob("*.json")):
        copy(source, source.name, "current malformed-input result or provenance")
    if (STATE / "fixtures/user-early.gif").is_file():
        copy(STATE / "fixtures/user-early.gif", "fixtures/user-early.gif", "original 13-byte malformed input; not a screenshot or product asset")
    for source in [ROOT / "build/drippy-control/dependencies.lock.json", ROOT / "build/drippy-control/fixture-manifest.json", ROOT / "build/production-smoke/installation.json"]:
        if source.is_file(): copy(source, source.name, "approved disposable fixture provenance")
    evidence = control.BASE / SCENARIO / "evidence"
    for name in sorted(control.ALLOWED_REPORTS):
        source = evidence / name
        if source.is_file(): copy(source, "cold-malformed-user/" + name, "current single-cold original report")
    for source in sorted(evidence.glob("*.png")):
        if source.name.endswith(".tmp.png"): continue
        phase = ("native-early-fallback-after-malformed-local-GIF" if source.name == "malformed-user-early-native-fallback.png"
                 else "settled-title" if source.name == "native-title-after-cold.png"
                 else "failed-assertion-diagnostic" if source.name == "failure.png" else "later-cold-resource-overlay")
        row = copy(source, "cold-malformed-user/" + source.name, "original untouched current-run capture")
        images.append({**row, **provenance(), "scenario": SCENARIO, "phase": phase, "reused": False})
    require(len(images) <= 16, "Unexpected capture count")
    if read(STATE / "run-summary.json").get("status") != "PASS": errors.append("The focused malformed-GIF cold case did not pass; see original reports/logs")
    index = {**provenance(), "status": "PASS" if not errors else "INCOMPLETE_OR_FAILED", "createdUtc": utc(),
        "issues": errors, "files": records, "screenshots": images, "newOriginalCaptures": len(images),
        "reusedRunId": PRIOR_RUN, "reusedArtifactId": PRIOR_ARTIFACT, "reusedIndexSha256": PRIOR_INDEX_HASH,
        "observerCorrectionSource": {"runId": PREVIOUS_RUN, "harnessCommit": PREVIOUS_COMMIT,
            "artifactId": PREVIOUS_ARTIFACT, "indexSha256": PREVIOUS_INDEX_HASH, "originalStatus": "INCOMPLETE_OR_FAILED",
            "reason": "Original observer required custom decoration before resource completion and aborted before Quit despite native progress, 108 later custom completion frames and a settled title"},
        "limits": ["One bounded malformed-file confirmation after the diagnosed observer assertion failure; no valid-file or built-in cold case, headless transaction, toolbar, separate reload, audio or original Drippy control rerun",
                   "Later custom visibility may occur during the actual completion/fade interval; each original capture retains reloadDone and raw progress, with no claim of pre-completion custom rendering unless observed",
                   "Native fallback pixels are attributed to actual selected menuworks_early with expected local decoder rejection; never proof of successful custom rendering",
                   "Zero stale decoration is checked through zero custom frames, absent custom renderer, zero retained/GPU/staging bytes, and absence of custom colors in the original native capture",
                   "No missing-file cold launch, private Unyielding assets/layout/music, Windows/DPI result, or full FancyMenu/Drippy parity/removal claim"],
        "excluded": ["dependency JARs", "observer JAR", "profiles/player data", "credentials"]}
    dump(OUT / "NEGATIVE-EARLY-INDEX.json", index)
    lines = ["# Exact beta.4 malformed local GIF: rendered native recovery", "", f"Status: **{index['status']}**.", "",
             f"Run: {index['runUrl']}", f"Harness: `{index['harnessCommit']}`", f"Exact JAR: `{PRODUCT}` / `{PRODUCT_HASH}`", "",
             "## Original current captures", "", "| File | Actual phase |", "| --- | --- |"]
    lines.extend(f"| `{row['path']}` | {row['phase']} |" for row in images)
    lines.extend(["", "## Scope", "", *["- " + item for item in index["limits"]], "", *["- " + item for item in errors], ""])
    (OUT / "NEGATIVE-EARLY-INDEX.md").write_text("\n".join(lines), encoding="utf-8")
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
