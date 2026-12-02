"""One hosted cold boot of the unchanged beta.3 JAR using the approved Drippy fixture.

Reuses the passing toolbar batch and the existing production launcher, dependency
pins, early-provider sampler and completed-frame loading observer. No product build,
Drippy baseline, resource reload, editor exercise or retry is performed.
"""
from __future__ import annotations

import json
import os
from pathlib import Path
import re
import shutil
import sys

import drippy_control as control
from capture_bootstrap import ROOT, require_hosted, utc

PRIOR = ROOT / "build/reused-beta3-toolbar"
OUT = ROOT / "build/loading-beta3-evidence"
STATE = ROOT / "build/loading-beta3"
SCENARIO = "menuworks-with-drippy"
PRIOR_RUN = "46946587728"
PRIOR_COMMIT = "32c694045c5b13e719424f3b3f150c60347bf900"
PRIOR_ARTIFACT = "15643475151"
PRIOR_INDEX_HASH = "8d2e120983cd1c9bbf667c1a65eab8996a390b4d02591f511c3dcce4c7cdb500"
PRODUCT = "the-menu-works-neoforge-1.21.1-0.3.0-beta.3.jar"
PRODUCT_HASH = "89a36d5c482fb9ceb7f24c16fd54685512615d8853a74d9b77092562b800322e"
PRODUCT_BYTES = 195141
PRODUCT_COMMIT = "03401e489396894a8f93d75aaed1fffffb80705e"
PRODUCT_BUILD_RUN = "46941167643"
INSTALLER_HASH = "d88b448eab73cd65bdf1720844a4828262de30a15fc71bd04dd81acc61c5399a"
digest, read, dump, safe = control.digest, control.read_json, control.dump, control.safe


def require(condition, message):
    if not condition:
        raise ValueError(message)


def provenance():
    run, commit = os.environ["GITHUB_RUN_ID"], os.environ["GITHUB_SHA"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
        "runAttempt": os.environ["GITHUB_RUN_ATTEMPT"], "harnessCommit": commit,
        "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
        "artifactName": f"menu-works-loading-beta3-evidence-{run}-{commit}",
        "productFile": PRODUCT, "productSha256": PRODUCT_HASH, "productBytes": PRODUCT_BYTES,
        "productVersion": "0.3.0-beta.3", "productCommit": PRODUCT_COMMIT,
        "productBuildRunId": PRODUCT_BUILD_RUN}


def verify_prior():
    require(digest(PRIOR / "TOOLBAR-INDEX.json") == PRIOR_INDEX_HASH, "Prior green index differs")
    prior = read(PRIOR / "TOOLBAR-INDEX.json")
    require(prior["status"] == "PASS" and prior["runId"] == PRIOR_RUN
            and prior["harnessCommit"] == PRIOR_COMMIT and prior["productSha256"] == PRODUCT_HASH,
            "Wrong prior green candidate")
    require(len(prior["files"]) == 479, "Unexpected prior indexed payload count")
    for row in prior["files"]:
        relative = Path(row["path"])
        require(not relative.is_absolute() and ".." not in relative.parts, "Invalid reused path")
        source = safe(PRIOR / relative)
        require(source.resolve().is_relative_to(PRIOR) and source.stat().st_size == row["bytes"]
                and digest(source) == row["sha256"], "Reused payload changed: " + str(relative))
    product = PRIOR / "libs" / PRODUCT
    require(product.stat().st_size == PRODUCT_BYTES and digest(product) == PRODUCT_HASH,
            "Exact packaged beta.3 bytes differ")
    package = read(PRIOR / "package-report.json")
    require(package["status"] == "PASS" and package["commit"] == PRODUCT_COMMIT
            and package["runId"] == PRODUCT_BUILD_RUN and package["sha256"] == PRODUCT_HASH,
            "Product build provenance differs")
    return prior, product


def loading_fixture():
    # The existing Layout.resourceLoadingDemo fields, with Gson's existing
    # Element defaults for omitted properties. It uses only the shipped original
    # orbit asset. This does not claim to replay an editor Save or a private layout.
    layout = {"version": 2, "phase": "RESOURCE_LOAD", "name": "Resource loading demonstration", "elements": [
        {"id": "loading_background", "kind": "RECT", "background": True, "locked": True,
         "width": 640, "height": 360, "color": -15591381},
        {"id": "loading_title", "kind": "TEXT", "anchor": "TOP", "y": 58,
         "width": 280, "height": 28, "text": "The Menu Works", "color": -1844737},
        {"id": "loading_demo_label", "kind": "TEXT", "anchor": "TOP", "y": 92,
         "width": 280, "height": 16, "text": "Resource loading demonstration", "color": -4735271},
        {"id": "loading_progress", "kind": "PROGRESS", "width": 280, "height": 16,
         "y": 12, "keepAspect": False, "color": -4480534},
        {"id": "loading_status", "kind": "STATUS", "width": 300, "height": 18,
         "y": 42, "keepAspect": False, "color": -2563593},
        {"id": "loading_orbit", "kind": "IMAGE", "anchor": "BOTTOM_RIGHT", "x": -16, "y": -16,
         "width": 72, "height": 72, "asset": "builtin:orbit.gif"}
    ]}
    path = STATE / "loading-layout.json"
    dump(path, layout)
    dump(STATE / "fixture-scope.json", {**provenance(), "scenario": SCENARIO,
        "scope": "One cold launch through actual Menu Works early selection and visible later loading to settled native/Fancy title",
        "provider": "menuworks_early", "providerSelectionScope": "Existing approved disposable provider-competition fixture only",
        "loadingFixture": "Existing original Layout.resourceLoadingDemo; supplied before launch, not an editor persistence retest",
        "loadingLayoutSha256": digest(path), "privateInputs": False,
        "retainedDependencies": [{"file": row["file"], "sha256": row["sha256"]} for row in control.DEPENDENCIES],
        "unchangedProduct": True, "newProductBuild": False, "maximumColdLaunches": 1,
        "originalDrippyBaselineRerun": False, "toolbarRerun": False, "resourceReloadRequested": False,
        "art": "Existing original built-in orbit and existing original procedural control fixtures; no copied pack art or music"})
    return path


def configure():
    control.PRODUCT_NAME = PRODUCT
    control.PRODUCT_VERSION = "0.3.0-beta.3"
    control.PRODUCT_SHA256 = PRODUCT_HASH
    control.PRODUCT_BYTES = PRODUCT_BYTES
    control.PRODUCT_COMMIT = PRODUCT_COMMIT
    control.provenance = provenance
    control.launcher.BASE = control.BASE
    control.launcher.INSTALL = control.BASE / "installation"
    control.launcher.provenance = provenance


def stage():
    require_hosted()
    safe(OUT)
    if OUT.exists():
        shutil.rmtree(OUT)
    OUT.mkdir(parents=True)
    records, images, errors = [], [], []

    def copy(source, relative, kind):
        source, target = safe(source), safe(OUT / relative)
        require(source.is_file() and source.stat().st_size <= 32 * 1024 * 1024, "Missing/oversize payload: " + relative)
        data = source.read_bytes()
        if source.suffix in {".json", ".txt", ".md", ".xml", ".html", ".css", ".js"}:
            require(not re.search(rb"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+[A-Za-z0-9_./+=-]{20,})\b|-----BEGIN (?:RSA |OPENSSH )?PRIVATE KEY-----", data), "Credential-shaped text in evidence")
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        record = {"path": relative, "kind": kind, "bytes": len(data), "sha256": digest(target)}
        records.append(record)
        return record

    try:
        prior, product = verify_prior()
        copy(product, "libs/" + PRODUCT, "exact unchanged beta.3 product")
        for row in prior["files"]:
            copy(PRIOR / row["path"], "reused-toolbar-" + PRIOR_RUN + "/" + row["path"], "unchanged historical evidence; original provenance retained")
        for name in ("TOOLBAR-INDEX.json", "TOOLBAR-INDEX.md"):
            if not any(row["path"] == name for row in prior["files"]):
                copy(PRIOR / name, "reused-toolbar-" + PRIOR_RUN + "/" + name, "original historical index")
    except Exception as error:
        errors.append("Prior evidence: " + str(error))

    for source in [STATE / "fixture-scope.json", STATE / "loading-layout.json", STATE / "run-summary.json",
                   STATE / "retained-inputs.json", ROOT / "build/drippy-control/dependencies.lock.json",
                   ROOT / "build/drippy-control/fixture-manifest.json", ROOT / "build/production-smoke/installation.json"]:
        if source.is_file():
            copy(source, source.name, "current cold-observation provenance")
    evidence = control.BASE / SCENARIO / "evidence"
    for name in sorted(control.ALLOWED_REPORTS):
        source = evidence / name
        if source.is_file():
            copy(source, "cold-beta3/" + name, "current single cold-launch report")
    for source in sorted(evidence.glob("*.png")):
        if source.name.endswith(".tmp.png"):
            continue
        row = copy(source, "cold-beta3/" + source.name, "original unedited current-launch screenshot")
        images.append({**row, **provenance(), "scenario": SCENARIO, "reused": False,
                       "phase": "early-bootstrap" if source.name == "menuworks-early-with-drippy.png" else "settled-title" if source.name == "native-title-after-cold.png" else "cold-resource-load",
                       "scope": "Actual early window" if source.name == "menuworks-early-with-drippy.png" else "Actual completed game framebuffer; phase details in drippy-result.json"})
    summary = read(STATE / "run-summary.json")
    if summary.get("status") != "PASS":
        errors.append("Focused cold launch is incomplete or failed; see run-summary.json and original job logs")
    require(len(images) <= 16, "Focused observation generated unexpectedly many screenshots")
    index = {**provenance(), "createdUtc": utc(), "status": "PASS" if not errors else "INCOMPLETE_OR_FAILED",
        "issues": errors, "files": records, "screenshots": images, "newOriginalCaptures": len(images),
        "reusedRun": PRIOR_RUN, "reusedCommit": PRIOR_COMMIT, "reusedArtifact": PRIOR_ARTIFACT,
        "reusedIndexSha256": PRIOR_INDEX_HASH, "priorEvidenceRerun": False,
        "limits": ["One focused hosted cold launch; no new resource reload, editor or native resize/click test",
                   "Prior screenshots preserve their actual beta.2 or beta.3 run and scope; none are new cold proof",
                   "No private Unyielding layouts, art or music; no Windows/DPI or complete FancyMenu/Drippy parity claim",
                   "Archive checks have logs/results only, with no screenshot"],
        "excluded": ["dependency JARs", "observer JAR", "complete profiles", "player data", "credentials"]}
    dump(OUT / "LOADING-BETA3-INDEX.json", index)
    lines = ["# Menu Works beta.3 focused cold-launch evidence", "", f"Status: **{index['status']}**.", "",
             f"Run: {index['runUrl']}", f"Harness: `{index['harnessCommit']}`", f"Product: `{PRODUCT}`",
             f"Product SHA-256: `{PRODUCT_HASH}`", f"Original build: {PRODUCT_BUILD_RUN} / `{PRODUCT_COMMIT}`", "",
             "One new cold launch only. FancyMenu and both Drippy components remain installed. No new product build or reload exercise.", "",
             f"Previous green run {PRIOR_RUN} is copied unchanged with its original attribution; no passing test was repeated.", "",
             "## New original captures", "", "| File | Scope |", "| --- | --- |"]
    lines.extend(f"| `{row['path']}` | {row['scope']} |" for row in images)
    lines.extend(["", "## Limits", "", *["- " + item for item in index["limits"]], "", *["- " + item for item in errors], ""])
    (OUT / "LOADING-BETA3-INDEX.md").write_text("\n".join(lines), encoding="utf-8")
    print(json.dumps({"status": index["status"], "newOriginalCaptures": len(images), "issues": errors}), flush=True)
    return not errors


def main():
    require_hosted()
    require(os.environ.get("GITHUB_REF") == "refs/heads/feature/title-editor", "Unexpected branch")
    require(os.environ.get("GITHUB_RUN_ATTEMPT") == "1", "Focused cold observation must not be retried")
    configure()
    if len(sys.argv) == 2 and sys.argv[1] == "index":
        raise SystemExit(0 if stage() else 1)
    require(len(sys.argv) == 1, "Only one focused run or its evidence index is supported")
    require(not (STATE / "run-summary.json").exists(), "Refusing to repeat this cold observation")
    summary = {**provenance(), "status": "STARTING", "startedUtc": utc(), "coldLaunchAttempts": 0}
    dump(STATE / "run-summary.json", summary)
    try:
        _, product = verify_prior()
        manifests, libraries, assets, asset_index = control.launcher.setup()
        require(digest(control.launcher.INSTALL / "installer.jar") == INSTALLER_HASH, "Approved NeoForge installer bytes changed")
        dependencies = control.download_dependencies()
        fixtures = control.create_fixtures()
        layout = loading_fixture()
        summary["coldLaunchAttempts"] = 1
        summary["outcome"] = control.launch(SCENARIO, manifests, libraries, assets, asset_index,
            product, dependencies, fixtures, loading_layout=layout, cold_only=True)
        installed = control.BASE / SCENARIO / "mods"
        retained = []
        for row in control.DEPENDENCIES:
            target = installed / row["file"]
            require(target.stat().st_size == row["bytes"] and digest(target) == row["sha256"], "Retained dependency changed: " + row["file"])
            retained.append({"file": row["file"], "bytes": target.stat().st_size, "sha256": digest(target)})
        require(digest(product) == PRODUCT_HASH and digest(installed / PRODUCT) == PRODUCT_HASH, "Product bytes changed")
        result = read(control.BASE / SCENARIO / "evidence/drippy-result.json")
        require(result.get("coldOnly") is True and result.get("resourceReloadRequested") is False
                and len(result.get("loadingSessions", [])) == 1, "Observation escaped its single cold-loading scope")
        dump(STATE / "retained-inputs.json", {**provenance(), "status": "PASS", "dependenciesAfterCold": retained,
             "productBytesUnchanged": True, "originalProviderBaselineRerun": False})
        summary["status"] = "PASS"
    except BaseException as error:
        summary["status"] = "FAIL"
        summary["failure"] = f"{type(error).__name__}: {error}"
        raise
    finally:
        summary["finishedUtc"] = utc()
        dump(STATE / "run-summary.json", summary)


if __name__ == "__main__":
    main()
