"""One actual Drippy-selected cold launch alongside the unchanged exact beta.4.

Reuse the original control, procedural assets, launcher, sampler and approved
dependency pins. No baseline, editor, resource-reload or Menu Works early replay.
"""
from __future__ import annotations

import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys

import drippy_control as control
from capture_bootstrap import ROOT, require_hosted, utc

PRIOR = ROOT / "build/reused-beta4-saved-title"
STATE = ROOT / "build/drippy-beta4"
OUT = ROOT / "build/drippy-beta4-evidence"
SCENARIO = "drippy-menuworks"
PRIOR_RUN = "47051023308"
PRIOR_COMMIT = "a1ea8472c101773d5d0f4132f45480028195f874"
PRIOR_ARTIFACT = "15692103645"
PRIOR_INDEX_HASH = "f56c6d458abeaef06baf6d06cae26efe89ae883c697c385b2c09c0e4014f5bc5"
PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar"
PRODUCT_HASH = "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840"
PRODUCT_BYTES = 210635
PRODUCT_COMMIT = "7e880e9871ec654ef289e010e518e55e58012e33"
FIXTURES = (
    {"file": "original-control-background.png", "bytes": 3731,
     "sha256": "5b09e02753b5e9fdcc0b516bf10c32c7628d46c4d32aa8e44384fadb7a552985"},
    {"file": "original-control-logo.png", "bytes": 559,
     "sha256": "b0fe5193619882c6031cffabbc5992b91a4b946bd5010a71ff05e16255159e30"},
)
digest, read, dump, safe = control.digest, control.read_json, control.dump, control.safe


def require(condition, message):
    if not condition: raise ValueError(message)


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "artifactName": f"menu-works-drippy-beta4-evidence-{run}-{commit}",
        "productFile": PRODUCT, "productVersion": "0.3.0-beta.4", "productSha256": PRODUCT_HASH,
        "productBytes": PRODUCT_BYTES, "productCommit": PRODUCT_COMMIT, "productBuildRunId": "46968115043"}


def unique_prior(index, suffix):
    matches = [row for row in index["files"] if row["path"].endswith(suffix)]
    require(len(matches) == 1, "Ambiguous/missing historical input: " + suffix)
    return safe(PRIOR / matches[0]["path"])


def verify_prior():
    require(digest(PRIOR / "SAVED-TITLE-INDEX.json") == PRIOR_INDEX_HASH, "Prior combined evidence index differs")
    index = read(PRIOR / "SAVED-TITLE-INDEX.json")
    require(index["status"] == "PASS" and index["runId"] == PRIOR_RUN and index["harnessCommit"] == PRIOR_COMMIT
        and index["productSha256"] == PRODUCT_HASH and len(index["files"]) == 651, "Wrong exact-candidate batch")
    total = 0
    for row in index["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
            and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"],
            "Historical payload differs: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Historical batch exceeds bound")
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact beta.4 JAR differs")
    baseline = read(unique_prior(index, "/drippy-baseline/control-outcome.json"))
    previous = read(unique_prior(index, "/drippy-menuworks/control-outcome.json"))
    require(baseline["status"] == "PASS" and baseline["runId"] == "46811958782" and baseline["productPresent"] is False
        and baseline["providerSelectionAfter"] == "drippy_early_window" and baseline["checksReported"] == 8,
        "Original Drippy control is not the passed baseline case")
    require(previous["status"] == "PASS" and previous["runId"] == "46816977913"
        and previous["productVersion"] == "0.3.0-beta.2" and previous["checksReported"] == 11,
        "Previous alongside control has different provenance")
    for pin in FIXTURES:
        source = unique_prior(index, "/fixtures/" + pin["file"])
        require(source.stat().st_size == pin["bytes"] and digest(source) == pin["sha256"], "Original procedural fixture differs")
    return index, product, baseline, previous


def verify_original_pixels(path, width, height):
    require(0 < width <= 1920 and 0 < height <= 1080, "Early capture exceeds approved virtual display")
    raw = subprocess.run(["convert", str(path), "-depth", "8", "rgba:-"], check=True,
        capture_output=True, timeout=10).stdout
    require(len(raw) == width * height * 4, "Original early capture decoded length differs")
    background = lavender = cyan = 0
    for offset in range(0, len(raw), 4):
        r, g, b, a = raw[offset:offset+4]
        if a < 250: continue
        if 14 <= r <= 34 and 19 <= g <= 33 and 42 <= b <= 69: background += 1
        if abs(r - 188) <= 3 and abs(g - 161) <= 3 and abs(b - 238) <= 3: lavender += 1
        if abs(r - 141) <= 3 and abs(g - 220) <= 3 and abs(b - 236) <= 3: cyan += 1
    proof = {"status": "PASS" if background >= width * height // 5 and lavender >= 100 and cyan >= 100 else "FAIL",
        "originalGradientPixels": background, "originalLavenderBorderPixels": lavender, "originalCyanLogoPixels": cyan,
        "source": "Read-only full-resolution original PNG pixels; no image modification or synthetic screenshot"}
    dump(STATE / "early-pixel-proof.json", proof)
    require(proof["status"] == "PASS", "Actual early screenshot does not visibly contain the approved original Drippy fixture")
    return proof


def verify_completed():
    game = control.BASE / SCENARIO
    evidence = game / "evidence"
    capture = read(evidence / "bootstrap-capture.json")
    result = read(evidence / "drippy-result.json")
    live = read(evidence / "provider-live.json")
    require(capture["status"] == "CAPTURED" and capture["drippyColdOnly"] is True
        and capture["expectedProvider"] == "drippy_early_window" and not capture["artificialClientPause"],
        "Missing actual original-provider early capture")
    require(result["status"] == "PASS" and result["drippyColdOnly"] is True
        and result["productJarSha256"] == PRODUCT_HASH and result["productVersion"] == "0.3.0-beta.4"
        and result["resourceReloadRequested"] is False, "Wrong completed alongside observation")
    identity = capture["providerSnapshotBeforeCapture"]["providerIdentity"]
    selected = result["providerAfterCold"]
    require(selected["providerIdentity"] == identity == live["providerIdentity"]
        and selected["processId"] == capture["processId"] == live["processId"]
        and selected["providerName"] == "drippy_early_window"
        and selected["providerClass"] == control.PROVIDER_CLASS
        and selected["providerOriginSha256"] == control.DEPENDENCIES[0]["sha256"]
        and live["status"] == "HANDED_OFF" and not live.get("probeError"), "Actual early-to-game provider identity differs")
    sessions = result["loadingSessions"]
    require(len(sessions) == 1 and sessions[0]["overlayClass"] == "de.keksuccino.drippyloadingscreen.neoforge.CustomLoadingOverlay"
        and sessions[0]["menuWorksCustomFrames"] == 0, "Original cold loading was unexpectedly replaced or repeated")
    screenshot = safe(evidence / capture["screenshot"])
    require(digest(screenshot) == capture["sha256"], "Original early screenshot changed")
    pixels = verify_original_pixels(screenshot, capture["width"], capture["height"])
    retained = []
    for pin in control.DEPENDENCIES:
        path = game / "mods" / pin["file"]
        require(path.stat().st_size == pin["bytes"] and digest(path) == pin["sha256"], "Retained dependency changed")
        retained.append({"file": pin["file"], "bytes": pin["bytes"], "sha256": pin["sha256"]})
    require(digest(game / "mods" / PRODUCT) == PRODUCT_HASH, "Product changed after launch")
    for pin in FIXTURES:
        require(digest(game / "config/drippy_control_ci" / pin["file"]) == pin["sha256"], "Reused original fixture changed")
    for stem in ("layout", "loading-layout", "bootstrap-layout"):
        require(not (game / "config/themenuworks" / (stem + ".json")).exists(), "Cold-only control unexpectedly saved a layout")
    dump(STATE / "retention-and-handoff.json", {**provenance(), "status": "PASS", "provider": selected,
        "originalEarlyPixels": pixels, "retainedDependenciesAfterQuit": retained, "customLayoutsCreated": False,
        "resourceReloadRequested": False, "productBytesUnchanged": True,
        "scope": "One real Drippy-selected cold startup with exact beta.4 present and no Menu Works title/loading opt-in"})


def index():
    safe(OUT).mkdir(parents=True, exist_ok=True)
    errors = []
    def copy(source, relative):
        source, target = safe(source), safe(OUT / relative)
        require(source.is_file() and source.stat().st_size <= 32 * 1024 * 1024, "Missing/oversized evidence: " + relative)
        data = source.read_bytes()
        if source.suffix in {".json", ".txt", ".md", ".xml", ".html", ".css", ".js"}:
            require(not re.search(rb"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+[A-Za-z0-9_./+=-]{20,})\b|-----BEGIN (?:RSA |OPENSSH )?PRIVATE KEY-----", data), "Credential-shaped evidence text")
        target.parent.mkdir(parents=True, exist_ok=True); target.write_bytes(data)
    try:
        prior, product, baseline, previous = verify_prior()
        copy(product, "libs/" + PRODUCT)
        for relative in [row["path"] for row in prior["files"]] + ["SAVED-TITLE-INDEX.json", "SAVED-TITLE-INDEX.md"]:
            copy(PRIOR / relative, "reused-batch-" + PRIOR_RUN + "/" + relative)
        dump(OUT / "control-comparison.json", {**provenance(), "originalBaselineReused": baseline,
            "originalBaselineRunScope": "This case passed; that historical run failed in a different case",
            "previousBeta2AlongsideReused": previous,
            "newScope": "Only exact beta.4 alongside the selected original Drippy early provider; no new baseline or old editor/reload matrix"})
    except Exception as error: errors.append("Prior control/evidence: " + str(error))
    evidence = control.BASE / SCENARIO / "evidence"
    allowed = {"drippy-result.json", "bootstrap-capture.json", "provider-live.json", "provider-selection.json",
        "production-log-extract.txt", "control-outcome.json"}
    for source in sorted(evidence.glob("*")):
        if source.is_file() and not source.is_symlink() and (source.name in allowed or source.suffix == ".png" and not source.name.endswith(".tmp.png")):
            copy(source, SCENARIO + "/" + source.name)
    for source in STATE.glob("*.json"): copy(source, source.name)
    for source, name in ((ROOT / "build/drippy-control/dependencies.lock.json", "retained-dependencies.lock.json"),
        (ROOT / "build/production-smoke/installation.json", "production-installation.json")):
        if source.exists(): copy(source, name)
    outcome = read(STATE / "run-summary.json") if (STATE / "run-summary.json").exists() else {"status": "MISSING"}
    if outcome["status"] != "PASS": errors.append("Focused original-provider cold observation did not pass")
    files = [{"path": str(p.relative_to(OUT)), "bytes": p.stat().st_size, "sha256": digest(p)}
        for p in sorted(OUT.rglob("*")) if p.is_file() and p.name not in {"DRIPPY-BETA4-INDEX.json", "DRIPPY-BETA4-INDEX.md"}]
    images = [row for row in files if row["path"].startswith(SCENARIO + "/") and row["path"].endswith(".png")]
    limits = ["One production cold launch with Drippy selected, exact beta.4 present and no saved Menu Works opt-in",
        "Prior Drippy baseline and beta.2 alongside editor/reload control reused with their original candidate/run/status",
        "No new Menu Works early-provider, loading opt-in/reload, saved-title resize, GUI scale, gameplay or audio exercise",
        "Native Quit callback used; this check adds no physical pointer/keyboard proof",
        "Original procedural Drippy assets only; no private Unyielding layout/music/art, replacement parity or removability claim",
        "Hosted Ubuntu/Xvfb observation; no user PC, TEST/live profile, Windows/DPI or hardware-driver certification"]
    result = {**provenance(), "status": "PASS" if not errors else "INCOMPLETE_OR_FAILED", "issues": errors,
        "createdUtc": utc(), "scenario": outcome, "newOriginalCaptures": len(images), "images": images,
        "reusedRunId": PRIOR_RUN, "reusedArtifactId": PRIOR_ARTIFACT, "priorIndexSha256": PRIOR_INDEX_HASH,
        "files": files, "limits": limits,
        "excluded": ["Private layouts/art/music", "player/world data", "full profiles", "dependency/observer JARs", "credentials"]}
    dump(OUT / "DRIPPY-BETA4-INDEX.json", result)
    (OUT / "DRIPPY-BETA4-INDEX.md").write_text("\n".join(["# Exact beta.4 with original Drippy early provider selected", "",
        f"Status: **{result['status']}**", f"Run: {result['runUrl']}", f"Harness: `{result['harnessCommit']}`",
        f"Unchanged candidate: `{PRODUCT}` / `{PRODUCT_HASH}`", f"Product source: `{PRODUCT_COMMIT}`", "",
        "Original early-window PNG and final game framebuffer captures are in drippy-menuworks/. Actual provider identity, origin hash, same-process pre/post samples, progress and handoff are in that folder's JSON reports.",
        "All historical captures retain their actual run/candidate/status under reused-batch-47051023308/.", "", "## Limits", ""]
        + ["- " + item for item in limits]) + "\n", encoding="utf-8")
    print(json.dumps({key: result[key] for key in ("status", "newOriginalCaptures", "issues")}), flush=True)
    require(not errors, "Original-provider evidence incomplete")


def main():
    require_hosted()
    if sys.argv[1:] == ["index"]: index(); return
    require(os.environ.get("RUNNER_ENVIRONMENT") == "github-hosted", "Standard free hosted runner only")
    prior, product, _, _ = verify_prior()
    safe(STATE).mkdir(parents=True, exist_ok=True)
    safe(control.BASE).mkdir(parents=True, exist_ok=True)
    require(not any(control.BASE.iterdir()), "Fresh disposable fixture required; no repeated client launch")
    control.PRODUCT_NAME, control.PRODUCT_VERSION = PRODUCT, "0.3.0-beta.4"
    control.PRODUCT_SHA256, control.PRODUCT_BYTES, control.PRODUCT_COMMIT = PRODUCT_HASH, PRODUCT_BYTES, PRODUCT_COMMIT
    control.provenance = provenance
    control.launcher.BASE = control.BASE; control.launcher.INSTALL = control.BASE / "installation"; control.launcher.provenance = provenance
    fixtures = [unique_prior(prior, "/fixtures/" + pin["file"]) for pin in FIXTURES]
    dump(STATE / "fixture-reuse.json", {**provenance(), "status": "VERIFIED", "fixtures": list(FIXTURES),
        "sourceControlRun": "46816977913", "rights": "Previously approved original code-authored geometric control assets, reused byte for byte",
        "layout": "Existing original Drippy prepare() options template in a fresh disposable directory only",
        "maximumColdLaunches": 1, "originalBaselineRerun": False, "productRebuilt": False, "newDependency": False})
    summary = {**provenance(), "status": "RUNNING", "scenario": SCENARIO, "startedUtc": utc()}
    try:
        setup = control.launcher.setup()
        require(digest(control.launcher.INSTALL / "installer.jar") == "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a", "Official installer pin differs")
        dependencies = control.download_dependencies()
        summary["outcome"] = control.launch(SCENARIO, *setup, product, dependencies, fixtures, drippy_cold_only=True)
        verify_completed()
        summary["status"] = "PASS"
    except Exception as error:
        summary["status"] = "FAIL"; summary["error"] = type(error).__name__ + ": " + str(error)
        raise
    finally:
        summary["finishedUtc"] = utc(); dump(STATE / "run-summary.json", summary)


if __name__ == "__main__": main()
