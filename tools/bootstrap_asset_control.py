"""Bounded shipped-asset fix: headless gates, then one cold launch in the existing hosted fixture.

Never reruns beta.3, the original Drippy control, toolbar clicks, editor or reload.
All retained legacy components and their approved pins are supplied by drippy_control.
"""
from __future__ import annotations

import io
import json
import os
from pathlib import Path
import re
import shutil
import sys
import xml.etree.ElementTree as ET
import zipfile

import drippy_control as control
from capture_bootstrap import ROOT, require_hosted, utc

PRIOR = ROOT / "build/reused-beta3-loading"
STATE = ROOT / "build/bootstrap-asset"
OUT = ROOT / "build/bootstrap-asset-evidence"
PACKAGE = ROOT / "build/package-report.json"
SCENARIO = "menuworks-with-drippy"
PRIOR_RUN = "46957834312"
PRIOR_COMMIT = "a112306c71455931d0756318f74f2b5d7b225506"
PRIOR_ARTIFACT = "15646823629"
PRIOR_INDEX_HASH = "4ea455200f3c1b42af7e73ba36068c6f5d7174df422032b6d2eeb841e492cfed"
OLD_PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.3.jar"
OLD_HASH = "89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e"
VERSION = "0.3.0-beta.4"
PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.4.jar"
GIF_HASH = "e8c469b4e30336b3240b3e46431486f80d509c8ac532a823b893a17c218c6eed"
INSTALLER_HASH = "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a"
digest, read, dump, safe = control.digest, control.read_json, control.dump, control.safe


def require(condition, message):
    if not condition:
        raise ValueError(message)


def provenance():
    package = read(PACKAGE) if PACKAGE.is_file() else {}
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
            "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
            "productCommit": commit, "productBuildRunId": run,
            "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
            "artifactName": f"menu-works-bootstrap-asset-evidence-{run}-{commit}",
            "productFile": PRODUCT, "productVersion": VERSION,
            "productSha256": package.get("sha256"), "productBytes": package.get("bytes")}


def verify_prior():
    require(digest(PRIOR / "LOADING-BETA3-INDEX.json") == PRIOR_INDEX_HASH, "Original failed-observation index differs")
    prior = read(PRIOR / "LOADING-BETA3-INDEX.json")
    require(prior["status"] == "INCOMPLETE_OR_FAILED" and prior["runId"] == PRIOR_RUN
            and prior["harnessCommit"] == PRIOR_COMMIT and prior["productSha256"] == OLD_HASH,
            "Wrong historical observation")
    require(len(prior["files"]) == 500, "Unexpected historical payload count")
    total = 0
    for row in prior["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid historical path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
                and source.stat().st_size <= 32 * 1024 * 1024 and digest(source) == row["sha256"],
                "Historical evidence changed: " + str(relative))
        total += row["bytes"]
    require(total <= 256 * 1024 * 1024, "Historical evidence exceeds bound")
    require(digest(PRIOR / "libs" / OLD_PRODUCT) == OLD_HASH, "Historical beta.3 JAR changed")
    return prior


def entries(path):
    result = {}
    with zipfile.ZipFile(path) as outer:
        require(outer.testzip() is None, "Product archive checksum failure")
        for name in outer.namelist():
            if not name.endswith("/") and name != "META-INF/themenuworks/game.jar":
                result["outer/" + name] = outer.read(name)
        with zipfile.ZipFile(io.BytesIO(outer.read("META-INF/themenuworks/game.jar"))) as inner:
            require(inner.testzip() is None, "Embedded archive checksum failure")
            for name in inner.namelist():
                if not name.endswith("/"):
                    result["client/" + name] = inner.read(name)
    return result


def headless_gates():
    verify_prior()
    package = read(PACKAGE)
    require(package["status"] == "PASS" and package["version"] == VERSION and package["product"] == PRODUCT
            and package["commit"] == os.environ["GITHUB_SHA"] and package["runId"] == os.environ["GITHUB_RUN_ID"],
            "Wrong new candidate package")
    product = ROOT / "build/libs" / PRODUCT
    require(digest(product) == package["sha256"] and product.stat().st_size == package["bytes"], "New candidate bytes differ")
    before, after = entries(PRIOR / "libs" / OLD_PRODUCT), entries(product)
    changed = sorted(name for name in set(before) | set(after) if before.get(name) != after.get(name))
    allowed = {"outer/META-INF/MANIFEST.MF", "client/META-INF/MANIFEST.MF", "client/META-INF/neoforge.mods.toml",
               "outer/META-INF/ASSET_LICENSES.md", "client/META-INF/ASSET_LICENSES.md",
               "outer/assets/themenuworks/demo/orbit.frames",
               "outer/dev/anya/themenuworks/bootstrap/BootstrapWindow.class"}
    for name in changed:
        require(name in allowed or name.startswith("outer/dev/anya/themenuworks/assets/AssetLoader") and name.endswith(".class")
                or name.startswith("outer/dev/anya/themenuworks/bootstrap/BootstrapResources") and name.endswith(".class"),
                "Change escaped the bounded bootstrap asset fix: " + name)
    game_classes = [name for name in before if name.startswith("client/") and name.endswith(".class")]
    require(all(before[name] == after.get(name) for name in game_classes), "Title/editor/later-loading executable bytes changed")
    gif = "outer/assets/themenuworks/demo/orbit.gif"
    require(before[gif] == after[gif], "Original artwork changed")
    prepared = read(ROOT / "build/bootstrap-asset-preparation.json")
    require(prepared["status"] == "PASS" and prepared["everyArgbPixelAndDelayEqual"] is True
            and prepared["sourceSha256"] == GIF_HASH and prepared["productRequestDeadlineMillis"] == 1500,
            "Prepared asset equivalence or bound failed")
    import hashlib
    require(hashlib.sha256(after["outer/assets/themenuworks/demo/orbit.frames"]).hexdigest() == prepared["preparedSha256"],
            "Packaged prepared pixels differ from the checked output")
    suites = []
    for name, count in (("AssetLoaderTest", 9), ("PreparedBuiltinTest", 5)):
        path = ROOT / "build/test-results/test" / f"TEST-dev.anya.themenuworks.assets.{name}.xml"
        suite = ET.parse(path).getroot()
        require(int(suite.attrib["tests"]) == count and all(int(suite.attrib.get(key, 0)) == 0
                for key in ("failures", "errors", "skipped")), "Focused asset checks failed: " + name)
        suites.append({"suite": name, "tests": count, "status": "PASS", "seconds": suite.attrib.get("time")})
    dump(STATE / "headless-gates.json", {**provenance(), "status": "PASS", "suites": suites,
        "screenshot": None, "scope": "Asset decode, exact frame equivalence, corrupt/missing cache, bounded queue/bytes/memory; no game proof",
        "previousProductSha256": OLD_HASH, "changedEntries": changed,
        "unchangedClientClasses": len(game_classes), "allClientClassBytesIdentical": True,
        "unchangedEntries": sorted(name for name in before if before[name] == after.get(name)),
        "oldFailureAttribution": "Original run has no worker-start/decode-stage timing; scheduling versus ImageIO initialization cannot be assigned retrospectively",
        "fixRationale": "Remove runtime ImageIO initialization/compositing only for the fixed shipped bootstrap fixture; unchanged request, transaction, memory and native-fallback bounds"})
    return product, package


def configure(package):
    control.PRODUCT_NAME = PRODUCT
    control.PRODUCT_VERSION = VERSION
    control.PRODUCT_SHA256 = package["sha256"]
    control.PRODUCT_BYTES = package["bytes"]
    control.PRODUCT_COMMIT = os.environ["GITHUB_SHA"]
    control.provenance = provenance
    control.launcher.BASE = control.BASE
    control.launcher.INSTALL = control.BASE / "installation"
    control.launcher.provenance = provenance


def retained_inputs(product, package):
    installed = control.BASE / SCENARIO / "mods"
    if not installed.is_dir():
        return
    rows = []
    for pin in control.DEPENDENCIES:
        target = installed / pin["file"]
        require(target.is_file() and target.stat().st_size == pin["bytes"] and digest(target) == pin["sha256"],
                "Retained dependency changed: " + pin["file"])
        rows.append({"file": pin["file"], "bytes": pin["bytes"], "sha256": pin["sha256"]})
    require(digest(product) == package["sha256"] == digest(installed / PRODUCT), "Product changed during the one cold launch")
    dump(STATE / "retained-inputs.json", {**provenance(), "status": "PASS", "dependenciesAfterCold": rows,
        "productBytesUnchanged": True, "sameOriginalJarsRetained": True})


def run():
    require(not (STATE / "run-summary.json").exists(), "Refusing a repeated cold observation")
    summary = {**provenance(), "status": "STARTING", "startedUtc": utc(), "coldLaunchAttempts": 0}
    dump(STATE / "run-summary.json", summary)
    product, package = None, None
    try:
        product, package = headless_gates()
        configure(package)
        manifests, libraries, assets, asset_index = control.launcher.setup()
        require(digest(control.launcher.INSTALL / "installer.jar") == INSTALLER_HASH, "Approved NeoForge installer bytes differ")
        dependencies = control.download_dependencies()
        fixtures = control.create_fixtures()
        layout = STATE / "loading-layout.json"
        shutil.copyfile(PRIOR / "loading-layout.json", layout)
        dump(STATE / "fixture-scope.json", {**provenance(), "scenario": SCENARIO,
            "provider": "menuworks_early", "maximumColdLaunches": 1, "originalDrippyBaselineRerun": False,
            "toolbarRerun": False, "resourceReloadRequested": False,
            "loadingLayoutSha256": digest(layout), "privateInputs": False,
            "retainedDependencies": [{"file": pin["file"], "sha256": pin["sha256"]} for pin in control.DEPENDENCIES],
            "art": "Same original built-in orbit and existing procedural control fixture; no new visual design or private art",
            "limits": "No deliberate timeout/fallback game case is repeated; corrupt/missing prepared assets checked headlessly"})
        summary["coldLaunchAttempts"] = 1
        dump(STATE / "run-summary.json", summary)
        summary["outcome"] = control.launch(SCENARIO, manifests, libraries, assets, asset_index,
            product, dependencies, fixtures, loading_layout=layout, cold_only=True)
        result = read(control.BASE / SCENARIO / "evidence/drippy-result.json")
        selected = result["providerAfterCold"]["providerDiagnostics"]
        trace = selected["resourceLoad"]["asset"]
        require(trace["decoder"] == "prepared-shipped-orbit" and trace["status"] == "SUCCESS"
                and trace["deadlineMillis"] == 1500 and trace["deadlineIncludesQueue"] is True,
                "Cold provider did not use the bounded prepared fixture")
        require(selected["distinctEarlyAnimationFrames"] >= 2 and selected["handedOff"] is True
                and selected["failed"] is False, "Early animation or handoff failed")
        require(result.get("coldOnly") is True and result.get("resourceReloadRequested") is False
                and len(result.get("loadingSessions", [])) == 1, "Observation escaped the single cold-launch scope")
        summary["assetTiming"] = trace
        summary["resourceTiming"] = selected["resourceLoad"]
        summary["status"] = "PASS"
    except BaseException as error:
        summary["status"] = "FAIL"
        summary["failure"] = f"{type(error).__name__}: {error}"
        raise
    finally:
        try:
            if product is not None:
                retained_inputs(product, package)
        except BaseException as error:
            summary["status"] = "FAIL"
            summary["retainedInputFailure"] = f"{type(error).__name__}: {error}"
            raise
        finally:
            summary["finishedUtc"] = utc()
            dump(STATE / "run-summary.json", summary)


def stage():
    safe(OUT)
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    records, images, errors = [], [], []

    def copy(source, relative, kind):
        source, target = safe(source), safe(OUT / relative)
        require(source.is_file() and source.stat().st_size <= 32 * 1024 * 1024, "Missing or oversized evidence: " + relative)
        data = source.read_bytes()
        if source.suffix in {".json", ".txt", ".md", ".xml", ".html", ".css", ".js"}:
            require(not re.search(rb"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+[A-Za-z0-9_./+=-]{20,})\b|-----BEGIN (?:RSA |OPENSSH )?PRIVATE KEY-----", data), "Credential-shaped evidence blocked")
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        row = {"path": relative, "kind": kind, "bytes": len(data), "sha256": digest(target)}
        records.append(row)
        return row

    try:
        prior = verify_prior()
        for row in prior["files"]:
            copy(PRIOR / row["path"], "previous-beta3-" + PRIOR_RUN + "/" + row["path"], "unchanged historical evidence; original status/candidate/run retained")
        for name in ("LOADING-BETA3-INDEX.json", "LOADING-BETA3-INDEX.md"):
            copy(PRIOR / name, "previous-beta3-" + PRIOR_RUN + "/" + name, "unchanged historical index")
    except Exception as error:
        errors.append("Historical evidence: " + str(error))
    for source in [ROOT / "build/libs" / PRODUCT, PACKAGE, ROOT / "build/SHA256SUMS.txt",
                   ROOT / "build/bootstrap-asset-preparation.json"]:
        if source.is_file():
            copy(source, "libs/" + source.name if source.suffix == ".jar" else source.name, "current exact build and asset-only result")
    for source in sorted(STATE.glob("*.json")):
        copy(source, source.name, "current single-cold provenance or headless gate")
    for source in [ROOT / "build/drippy-control/dependencies.lock.json", ROOT / "build/drippy-control/fixture-manifest.json",
                   ROOT / "build/production-smoke/installation.json"]:
        if source.is_file():
            copy(source, source.name, "approved hosted input provenance")
    for source in sorted((ROOT / "build/test-results/test").glob("TEST-dev.anya.themenuworks.assets.*.xml")):
        copy(source, "headless/" + source.name, "hosted asset tests; no screenshot")
    evidence = control.BASE / SCENARIO / "evidence"
    for name in sorted(control.ALLOWED_REPORTS):
        source = evidence / name
        if source.is_file():
            copy(source, "cold-bootstrap-asset/" + name, "current cold-launch original report")
    for source in sorted(evidence.glob("*.png")):
        if source.name.endswith(".tmp.png"):
            continue
        row = copy(source, "cold-bootstrap-asset/" + source.name, "original unedited current-run capture")
        phase = ("early-bootstrap" if source.name == "menuworks-early-with-drippy.png"
                 else "settled-title" if source.name == "native-title-after-cold.png"
                 else "failed-assertion-diagnostic" if source.name == "failure.png" else "cold-resource-load")
        images.append({**row, **provenance(), "scenario": SCENARIO, "phase": phase, "reused": False,
                       "scope": "Actual native early window with live provider gate" if phase == "early-bootstrap"
                       else "Actual completed game framebuffer; see matching drippy-result capture record"})
    require(len(images) <= 16, "Unexpected capture count")
    summary = read(STATE / "run-summary.json")
    if summary.get("status") != "PASS":
        errors.append("Candidate did not pass the one focused cold launch; see current logs/reports")
    index = {**provenance(), "createdUtc": utc(), "status": "PASS" if not errors else "INCOMPLETE_OR_FAILED",
        "issues": errors, "files": records, "screenshots": images, "newOriginalCaptures": len(images),
        "priorRunId": PRIOR_RUN, "priorCommit": PRIOR_COMMIT, "priorArtifactId": PRIOR_ARTIFACT,
        "priorIndexSha256": PRIOR_INDEX_HASH, "priorCasesRerun": False,
        "limits": ["One new cold launch; no changed-JAR toolbar/reload/audio exercise, original Drippy control or Windows/DPI test",
                   "All embedded prior evidence keeps its original status, exact JAR and run; prior beta.3 failure remains a failure",
                   "Historical timeout lacks stage timing; new headless timing cannot establish old cold-start scheduling retrospectively",
                   "Headless corruption/missing/cache/budget checks have results only and no screenshot",
                   "No private Unyielding layouts or music; no full FancyMenu/Drippy replacement or removal claim"],
        "excluded": ["dependency JARs", "build helpers", "observer JAR", "profiles/player data", "secrets", "private layouts or music"]}
    dump(OUT / "BOOTSTRAP-ASSET-INDEX.json", index)
    lines = ["# Menu Works bounded bootstrap asset evidence", "", f"Status: **{index['status']}**.", "",
             f"Run: {index['runUrl']}", f"Commit: `{index['productCommit']}`", f"Candidate: `{PRODUCT}`",
             f"SHA-256: `{index['productSha256']}`", "", "## Original current captures", "",
             "| File | Phase |", "| --- | --- |"]
    lines.extend(f"| `{row['path']}` | {row['phase']} |" for row in images)
    lines.extend(["", "## Scope", "", *["- " + item for item in index["limits"]], "", *["- " + item for item in errors], ""])
    (OUT / "BOOTSTRAP-ASSET-INDEX.md").write_text("\n".join(lines), encoding="utf-8")
    print(json.dumps({"status": index["status"], "originalCaptures": len(images), "issues": errors}), flush=True)
    return not errors


def main():
    require_hosted()
    require(os.environ.get("GITHUB_REPOSITORY") == "WeepingAngeIs/zThe-menu-Works"
            and os.environ.get("GITHUB_REF") == "refs/heads/feature/title-editor", "Unexpected authorized scope")
    require(os.environ.get("GITHUB_RUN_ATTEMPT") == "1", "No repeated attempt is authorized")
    if len(sys.argv) == 2 and sys.argv[1] == "index":
        raise SystemExit(0 if stage() else 1)
    require(len(sys.argv) == 1, "Only the one focused run or its index is supported")
    run()


if __name__ == "__main__":
    main()
