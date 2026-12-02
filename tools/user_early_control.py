"""One exact beta.4 cold launch with an original local GIF, using the existing approved fixture."""
from __future__ import annotations

import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import struct
import subprocess
import sys
import time

import drippy_control as control
from capture_bootstrap import ROOT, require_hosted, utc

PRIOR = ROOT / "build/reused-beta4-bootstrap"
STATE = ROOT / "build/user-early"
OUT = ROOT / "build/user-early-evidence"
PRIOR_RUN = "46968115043"
PRIOR_COMMIT = "7e880e9871ec654ef289e010e518e55e58012e33"
PRIOR_ARTIFACT = "15652498105"
PRIOR_INDEX_HASH = "686714fe85f85b0a2ddf5e055add591d5445dc82000411932bf615d93fb79aba"
PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar"
PRODUCT_HASH = "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840"
PRODUCT_BYTES = 210635
INSTALLER_HASH = "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a"
SCENARIO = "menuworks-with-drippy"
REFERENCE = "ci/user-early.gif"
digest, read, dump, safe = control.digest, control.read_json, control.dump, control.safe
original_counter, original_sample, original_capture = control.frame_counter, control.early_sample, control.attempt_capture


def require(condition, message):
    if not condition:
        raise ValueError(message)


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "productCommit": PRIOR_COMMIT, "productBuildRunId": PRIOR_RUN,
        "productFile": PRODUCT, "productVersion": "0.3.0-beta.4",
        "productSha256": PRODUCT_HASH, "productBytes": PRODUCT_BYTES,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "artifactName": f"menu-works-user-early-evidence-{run}-{commit}"}


def verify_prior():
    require(digest(PRIOR / "BOOTSTRAP-ASSET-INDEX.json") == PRIOR_INDEX_HASH, "Prior exact-candidate index differs")
    index = read(PRIOR / "BOOTSTRAP-ASSET-INDEX.json")
    require(index["status"] == "PASS" and index["runId"] == PRIOR_RUN and index["harnessCommit"] == PRIOR_COMMIT
            and index["productSha256"] == PRODUCT_HASH and len(index["files"]) == 528, "Wrong previous green batch")
    total = 0
    for row in index["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
                and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"], "Historical payload differs: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Historical batch exceeds bound")
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH, "Exact beta.4 JAR differs")
    return index, product


def create_user_fixture():
    """Original 32x32 four-frame indexed GIF: amber border and a moving cyan/cream square."""
    colors = [(0, 0, 0), (255, 181, 78), (65, 221, 203), (255, 241, 214)]
    positions = [(5, 5), (19, 5), (19, 19), (5, 19)]
    data = bytearray(b"GIF89a" + struct.pack("<HH", 32, 32) + bytes([0x81, 0, 0]))
    data.extend(component for color in colors for component in color)
    data.extend(b"\x21\xff\x0bNETSCAPE2.0\x03\x01\x00\x00\x00")
    expected = []
    for left, top in positions:
        pixels = []
        for y in range(32):
            for x in range(32):
                color = 1 if 1 <= x <= 30 and y in (1, 2, 29, 30) or 1 <= y <= 30 and x in (1, 2, 29, 30) else 0
                if left <= x < left + 8 and top <= y < top + 8:
                    color = 2
                if left + 2 <= x < left + 6 and top + 2 <= y < top + 6:
                    color = 3
                pixels.append(color)
        raw_argb = b"".join(struct.pack(">I", 0 if i == 0 else 0xff000000 | colors[i][0] << 16 | colors[i][1] << 8 | colors[i][2]) for i in pixels)
        expected.append(hashlib.sha256(raw_argb).hexdigest())
        data.extend(b"\x21\xf9\x04\x09" + struct.pack("<H", 20) + b"\x00\x00")
        data.extend(b"\x2c" + struct.pack("<HHHH", 0, 0, 32, 32) + b"\x00\x02")
        packed = bytearray(); bits = count = 0
        for color in pixels:
            for code in (4, color):  # Clear before each literal keeps the LZW code width fixed at three bits.
                bits |= code << count; count += 3
                while count >= 8:
                    packed.append(bits & 255); bits >>= 8; count -= 8
        bits |= 5 << count; count += 3
        while count > 0:
            packed.append(bits & 255); bits >>= 8; count -= 8
        for start in range(0, len(packed), 255):
            block = packed[start:start + 255]; data.append(len(block)); data.extend(block)
        data.append(0)
    data.append(0x3b)
    asset = safe(STATE / "fixtures/user-early.gif")
    asset.parent.mkdir(parents=True, exist_ok=True); asset.write_bytes(data)
    require(len(data) < 8192, "Tiny original fixture exceeded its cap")
    later = read(PRIOR / "loading-layout.json")
    early = json.loads(json.dumps(later)); early["phase"] = "BOOTSTRAP"; early["name"] = "Original local animation fixture"
    for element in early["elements"]:
        element["id"] = element["id"].replace("loading_", "bootstrap_", 1)
        if element["id"] == "bootstrap_title": element["text"] = "MENU WORKS EARLY"
        if element["id"] == "bootstrap_demo_label": element["text"] = "Original local GIF fixture"
        if element["id"] == "bootstrap_orbit": element["asset"] = REFERENCE
    require([element.get("asset") for element in early["elements"] if element.get("asset")] == [REFERENCE], "Unexpected early fixture reference")
    dump(STATE / "bootstrap-layout.json", early)
    shutil.copyfile(PRIOR / "loading-layout.json", STATE / "loading-layout.json")
    for scenario in ("valid", "missing", "corrupt"):
        directory = STATE / "headless-cases" / scenario
        (directory / "assets/ci").mkdir(parents=True)
        config = json.loads(json.dumps(early))
        reference = REFERENCE if scenario == "valid" else "ci/" + scenario + ".gif"
        for element in config["elements"]:
            if element.get("asset"): element["asset"] = reference
        dump(directory / "bootstrap-layout.json", config)
        if scenario == "valid": shutil.copyfile(asset, directory / "assets" / reference)
        if scenario == "corrupt": (directory / "assets" / reference).write_bytes(b"not a valid GIF\n")
    dump(STATE / "user-fixture.json", {**provenance(), "reference": REFERENCE, "file": asset.name,
        "sha256": digest(asset), "bytes": len(data), "width": 32, "height": 32, "frameCount": 4,
        "delaysMillis": [200] * 4, "totalPasses": 0, "framePixelSha256": expected,
        "rights": "Original code-authored geometric test pixels; no copied art, private layout or music",
        "source": "tools/user_early_control.py:create_user_fixture", "notShippedInProduct": True,
        "bootstrapLayoutSha256": digest(STATE / "bootstrap-layout.json")})
    return asset


def frame_counter(value, scenario):
    if value.get("nativeFallbackObserved") is True:
        return value.get("nativeEarlyFrames", 0)
    return original_counter(value, scenario)


def early_sample(value, pid, title, scenario):
    if original_sample(value, pid, title, scenario):
        local = value.get("userAnimation", {})
        return local.get("reference") == REFERENCE and local.get("uploadedFrame", -1) >= 0 and local.get("builtinTexturePresent") is False
    return (scenario == SCENARIO and value.get("nativeFallbackObserved") is True
        and value.get("processId") == pid and value.get("providerOriginSha256") == PRODUCT_HASH
        and value.get("providerClass") == control.MENUWORKS_PROVIDER_CLASS and value.get("providerName") == "menuworks_early"
        and not value.get("probeError") and value.get("providerIdentity") is not None
        and isinstance(value.get("sampledEpochMillis"), int) and 0 <= int(time.time() * 1000) - value["sampledEpochMillis"] <= 500
        and value.get("phase") == "early" and value.get("handoffStarted") is False and value.get("handedOff") is False
        and value.get("providerDiagnostics", {}).get("failed") is True and value.get("nativeEarlyFrames", 0) >= 3)


def pixel_proof(path, width, height):
    require((width, height) == (854, 480), "Unexpected approved fixture window size")
    raw = subprocess.run(["convert", str(path), "-depth", "8", "rgba:-"], capture_output=True, check=True, timeout=4).stdout
    require(len(raw) == width * height * 4, "Unexpected framebuffer pixel export")
    scale = min(width / 640, height / 360)
    left, top = width - 88 * scale, height - 88 * scale
    right, bottom = width - 16 * scale, height - 16 * scale
    amber = cyan = 0; xs, ys = [], []
    for y in range(max(0, int(top) - 2), min(height, int(bottom) + 3)):
        for x in range(max(0, int(left) - 2), min(width, int(right) + 3)):
            offset = (y * width + x) * 4; r, g, b = raw[offset:offset + 3]
            if abs(r - 255) <= 12 and abs(g - 181) <= 12 and abs(b - 78) <= 12: amber += 1
            if abs(r - 65) <= 12 and abs(g - 221) <= 12 and abs(b - 203) <= 12:
                cyan += 1; xs.append(x); ys.append(y)
    require(amber >= 80 and cyan >= 40, "Actual early screenshot does not contain the original local fixture")
    return {"source": "Read-only pixel analysis of the untouched external PNG", "amberPixels": amber,
            "cyanPixels": cyan, "minimumAmberPixels": 80, "minimumCyanPixels": 40,
            "cyanCentroid": [sum(xs) / len(xs), sum(ys) / len(ys)], "expectedBounds": [left, top, right, bottom]}


def capture(evidence, pid, title, before, metadata):
    if not original_capture(evidence, pid, title, before, metadata): return False
    source = evidence / metadata["screenshot"]
    fallback = before.get("nativeFallbackObserved") is True
    filename = "user-early-native-fallback.png" if fallback else "user-early-animation.png"
    target = evidence / filename; source.replace(target)
    metadata["screenshot"] = filename
    metadata["scope"] = "Actual native fallback after failed custom local load; not successful custom rendering" if fallback else "Actual early custom window with the original local GIF; no built-in animation in this layout"
    metadata["nativeFallbackCapture"] = fallback
    if not fallback:
        try: metadata["localFixturePixels"] = pixel_proof(target, metadata["width"], metadata["height"])
        except Exception:
            metadata["status"] = "PIXEL_PROOF_FAILED"
            raise
    return True


def configure():
    control.PRODUCT_NAME = PRODUCT; control.PRODUCT_VERSION = "0.3.0-beta.4"
    control.PRODUCT_SHA256 = PRODUCT_HASH; control.PRODUCT_BYTES = PRODUCT_BYTES; control.PRODUCT_COMMIT = PRIOR_COMMIT
    control.provenance = provenance; control.launcher.provenance = provenance
    control.launcher.BASE = control.BASE; control.launcher.INSTALL = control.BASE / "installation"
    control.frame_counter, control.early_sample, control.attempt_capture = frame_counter, early_sample, capture


def retained_inputs(asset):
    game = control.BASE / SCENARIO
    if not game.is_dir(): return
    rows = []
    for pin in control.DEPENDENCIES:
        source = game / "mods" / pin["file"]
        require(source.stat().st_size == pin["bytes"] and digest(source) == pin["sha256"], "Retained dependency changed: " + pin["file"])
        rows.append({"file": pin["file"], "sha256": pin["sha256"], "bytes": pin["bytes"]})
    require(digest(game / "mods" / PRODUCT) == PRODUCT_HASH, "Candidate bytes changed")
    require(digest(game / "config/themenuworks/assets" / REFERENCE) == digest(asset), "Local fixture changed during launch")
    require(digest(game / "config/themenuworks/bootstrap-layout.json") == digest(STATE / "bootstrap-layout.json"), "Early layout changed during launch")
    dump(STATE / "retained-inputs.json", {**provenance(), "status": "PASS", "dependenciesAfterCold": rows,
        "productBytesUnchanged": True, "localAssetAndLayoutUnchanged": True})


def run():
    require(not (STATE / "run-summary.json").exists(), "Refusing to repeat this observation")
    summary = {**provenance(), "status": "STARTING", "startedUtc": utc(), "coldLaunchAttempts": 0}
    dump(STATE / "run-summary.json", summary); asset = None
    try:
        _, product = verify_prior()
        asset = create_user_fixture()
        manifests, libraries, assets, asset_index = control.launcher.setup()
        require(digest(control.launcher.INSTALL / "installer.jar") == INSTALLER_HASH, "Approved installer differs")
        gson = [path for path in libraries if str(path).endswith("/gson-2.10.1.jar")]
        require(len(gson) == 1, "Exact approved Gson runtime is ambiguous")
        subprocess.run(["java", "-cp", str(control.OBSERVER), "dev.anya.themenuworks.drippyprobe.UserEarlyAssetProbe",
                        str(product), str(gson[0]), str(STATE / "headless-cases"), str(STATE / "headless-user-assets.json")],
                       cwd=ROOT, check=True, timeout=30)
        headless, fixture = read(STATE / "headless-user-assets.json"), read(STATE / "user-fixture.json")
        require(headless["status"] == "PASS" and len(headless["checks"]) == 3
                and headless["checks"][0]["decoded"]["framePixelSha256"] == fixture["framePixelSha256"], "Local fixture validity/failure gate failed")
        dependencies = control.download_dependencies(); legacy_fixtures = control.create_fixtures()
        dump(STATE / "fixture-scope.json", {**provenance(), "scenario": SCENARIO,
            "maximumColdLaunches": 1, "reusedExactProduct": True, "productRebuilt": False,
            "earlyReference": REFERENCE, "earlyUsesBuiltin": False, "privateInputs": False,
            "retainedDependencies": [{"file": pin["file"], "sha256": pin["sha256"]} for pin in control.DEPENDENCIES],
            "separateBuiltinColdCaseRerun": False, "toolbarRerun": False, "resourceReloadRequested": False,
            "negativeScope": "Missing/corrupt local bootstrap transactions are headless; actual native fallback is captured only if the one valid cold case fails"})
        summary["coldLaunchAttempts"] = 1; dump(STATE / "run-summary.json", summary)
        summary["outcome"] = control.launch(SCENARIO, manifests, libraries, assets, asset_index, product, dependencies,
            legacy_fixtures, loading_layout=STATE / "loading-layout.json", cold_only=True,
            bootstrap_layout=STATE / "bootstrap-layout.json", bootstrap_asset=asset)
        live = read(control.BASE / SCENARIO / "evidence/provider-live.json")
        require(live.get("status") == "HANDED_OFF" and not live.get("nativeFallbackObserved", False), "Local animation did not complete an observed custom handoff")
        local = live["userAnimation"]
        require(local["reference"] == REFERENCE and local["builtinTexturePresent"] is False
                and local["framePixelSha256"] == fixture["framePixelSha256"] and local["distinctObservedEarlyFrames"] >= 2,
                "Exact original local animation pixels/advancing rendered frames were not observed")
        trace = live["providerDiagnostics"]["resourceLoad"]["asset"]
        require(trace["decoder"] == "imageio" and trace["status"] == "SUCCESS"
                and trace["deadlineMillis"] == 1500 and trace["deadlineIncludesQueue"] is True, "Normal bounded decoder was not used")
        captured = read(control.BASE / SCENARIO / "evidence/bootstrap-capture.json")
        require(captured["status"] == "CAPTURED" and captured.get("localFixturePixels", {}).get("cyanPixels", 0) >= 40,
                "Missing actual custom-window pixel proof")
        summary["assetTiming"] = trace; summary["observedAnimation"] = local; summary["status"] = "PASS"
    except BaseException as error:
        summary["status"] = "FAIL"; summary["failure"] = f"{type(error).__name__}: {error}"
        raise
    finally:
        try:
            if asset is not None: retained_inputs(asset)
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
            copy(PRIOR / row["path"], "reused-beta4-" + PRIOR_RUN + "/" + row["path"], "unchanged historical evidence with original candidate/run/status")
        for name in ("BOOTSTRAP-ASSET-INDEX.json", "BOOTSTRAP-ASSET-INDEX.md"):
            copy(PRIOR / name, "reused-beta4-" + PRIOR_RUN + "/" + name, "unchanged historical index")
    except Exception as error: errors.append("Previous evidence: " + str(error))
    for source in sorted(STATE.glob("*.json")):
        copy(source, source.name, "current local-animation input, headless result or provenance")
    if (STATE / "fixtures/user-early.gif").is_file():
        copy(STATE / "fixtures/user-early.gif", "fixtures/user-early.gif", "original generated input; not a screenshot and not shipped in product")
    for source in [ROOT / "build/drippy-control/dependencies.lock.json", ROOT / "build/drippy-control/fixture-manifest.json", ROOT / "build/production-smoke/installation.json"]:
        if source.is_file(): copy(source, source.name, "approved fixture provenance")
    evidence = control.BASE / SCENARIO / "evidence"
    for name in sorted(control.ALLOWED_REPORTS):
        source = evidence / name
        if source.is_file(): copy(source, "cold-user-animation/" + name, "current single-cold original report")
    for source in sorted(evidence.glob("*.png")):
        if source.name.endswith(".tmp.png"): continue
        phase = ("custom-early-local-animation" if source.name == "user-early-animation.png"
                 else "native-early-fallback-failed-custom-case" if source.name == "user-early-native-fallback.png"
                 else "settled-title" if source.name == "native-title-after-cold.png"
                 else "failed-assertion-diagnostic" if source.name == "failure.png" else "later-cold-resource-overlay")
        row = copy(source, "cold-user-animation/" + source.name, "original untouched current-run capture")
        images.append({**row, **provenance(), "scenario": SCENARIO, "phase": phase, "reused": False})
    require(len(images) <= 16, "Unexpected capture count")
    if read(STATE / "run-summary.json").get("status") != "PASS": errors.append("The focused user-animation case did not pass; see current reports/logs")
    index = {**provenance(), "status": "PASS" if not errors else "INCOMPLETE_OR_FAILED", "createdUtc": utc(),
        "issues": errors, "files": records, "screenshots": images, "newOriginalCaptures": len(images),
        "reusedRunId": PRIOR_RUN, "reusedArtifactId": PRIOR_ARTIFACT, "reusedIndexSha256": PRIOR_INDEX_HASH,
        "limits": ["One local-file cold launch only; no built-in cold case, toolbar, reload, audio or original Drippy control rerun",
                   "Missing/corrupt exact-JAR bootstrap transaction checks are headless, with no screenshot; actual native fallback only observed if this valid cold case fails",
                   "The existing public animation counter names only builtin:orbit.gif; local texture indices/pixel hashes are read separately without changing the product",
                   "No private Unyielding layout/assets/music, no Windows/DPI check or full FancyMenu/Drippy parity claim"],
        "excluded": ["dependency JARs", "observer JAR", "profiles/player data", "credentials"]}
    dump(OUT / "USER-EARLY-INDEX.json", index)
    lines = ["# Exact beta.4 local early-animation evidence", "", f"Status: **{index['status']}**.", "",
             f"Run: {index['runUrl']}", f"Harness: `{index['harnessCommit']}`", f"Exact JAR: `{PRODUCT}` / `{PRODUCT_HASH}`", "",
             "## Original current captures", "", "| File | Actual phase |", "| --- | --- |"]
    lines.extend(f"| `{row['path']}` | {row['phase']} |" for row in images)
    lines.extend(["", "## Scope", "", *["- " + item for item in index["limits"]], "", *["- " + item for item in errors], ""])
    (OUT / "USER-EARLY-INDEX.md").write_text("\n".join(lines), encoding="utf-8")
    print(json.dumps({"status": index["status"], "originalCaptures": len(images), "issues": errors}), flush=True)
    return not errors


def main():
    require_hosted()
    require(os.environ.get("GITHUB_REPOSITORY") == "WeepingAngeIs/zThe-menu-Works" and os.environ.get("GITHUB_REF") == "refs/heads/feature/title-editor", "Unexpected scope")
    require(os.environ.get("GITHUB_RUN_ATTEMPT") == "1", "No repeated attempt is authorized")
    configure()
    if len(sys.argv) == 2 and sys.argv[1] == "index": raise SystemExit(0 if stage() else 1)
    require(len(sys.argv) == 1, "Only one focused run or its index is supported")
    run()


if __name__ == "__main__": main()
