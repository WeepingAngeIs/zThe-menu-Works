"""Hosted-only Drippy control with explicit historical or fresh-build provenance.

Only the two unfinished coexistence processes run. The passed original Drippy
baseline is copied byte-for-byte with its original run identity. By default the
old product is reused. MENUWORKS_CURRENT_BUILD=true instead requires the current
beta.2 product and its completed standalone regression evidence from this run.
MENUWORKS_REUSED_BETA2=true instead carries forward the exact completed beta.2
standalone verification from its pinned original batch without rebuilding it.
The ordinary CI observer doubles as a read-only premain probe; it does not supply
an early provider, transformer, drawing code, or a replacement Drippy binary.
"""
from __future__ import annotations

import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import struct
import subprocess
import sys
import time
import tomllib
import xml.etree.ElementTree as ET
import zlib

import production_acceptance as launcher
from capture_bootstrap import ROOT, command_text, require_hosted, utc, window_title


BASE = ROOT / "run-drippy"
EVIDENCE = ROOT / "build/drippy-evidence"
OBSERVER = ROOT / "build/drippy-acceptance/menu-works-drippy-observer.jar"
SCENARIOS = ("drippy-baseline", "drippy-menuworks", "menuworks-with-drippy")
PROVIDER = "drippy_early_window"
PROVIDER_CLASS = "de.keksuccino.drippyloadingscreen.earlywindow.window.DrippyEarlyWindowProvider"
MENUWORKS_PROVIDER = "menuworks_early"
MENUWORKS_PROVIDER_CLASS = "dev.anya.themenuworks.bootstrap.BootstrapWindow"
OLD_PRODUCT_NAME = "the-menu-works-neoforge-1.21.1-0.3.0-beta.1.jar"
OLD_PRODUCT_SHA256 = "241aa08b7de1cd66ff69e2927f7adb61aec645425419ab46ac25a382925e1868"
OLD_PRODUCT_BYTES = 193666
OLD_PRODUCT_COMMIT = "d68c9ba8bea14d8fb6ac6107ca5d7f9349dd6f3c"
CURRENT_BUILD = os.environ.get("MENUWORKS_CURRENT_BUILD", "").lower() == "true"
REUSED_BETA2 = os.environ.get("MENUWORKS_REUSED_BETA2", "").lower() == "true"
BATCH_MODE = CURRENT_BUILD or REUSED_BETA2
BETA2_RUN = "46814811232"
BETA2_COMMIT = "f6f48a930d44d2d2b7336e6f466fe3e7b03f3236"
BETA2_ARTIFACT = "15572862927"
BETA2_ARTIFACT_NAME = f"menu-works-batch-evidence-{BETA2_RUN}-{BETA2_COMMIT}"
BETA2_ZIP_SHA256 = "f22e40d250cc3c44eb731ebf9934c5b726fe1473cc44364e5e0c7b2ba3a03937"
BETA2_INDEX_SHA256 = "87b71932a93ce7f9024bbcf0c90950a346441e74cb086bb03a0d1bcdd6747706"
BETA2_STANDALONE_INDEX_SHA256 = "8599110093ecf510f2febdd0df775a715ba5cea2d6eddd5cae9854cd7404bf11"
BETA2_PRODUCT_SHA256 = "d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404"
BETA2_PRODUCT_BYTES = 193690
BETA2_SOURCE = ROOT / "build/reused-beta2-evidence"
PRODUCT_VERSION = "0.3.0-beta.2" if BATCH_MODE else "0.3.0-beta.1"
PRODUCT_NAME = f"the-menu-works-neoforge-1.21.1-{PRODUCT_VERSION}.jar"
PRODUCT_SHA256 = BETA2_PRODUCT_SHA256 if REUSED_BETA2 else None if CURRENT_BUILD else OLD_PRODUCT_SHA256
PRODUCT_BYTES = BETA2_PRODUCT_BYTES if REUSED_BETA2 else None if CURRENT_BUILD else OLD_PRODUCT_BYTES
PRODUCT_COMMIT = BETA2_COMMIT if REUSED_BETA2 else os.environ.get("GITHUB_SHA", "") if CURRENT_BUILD else OLD_PRODUCT_COMMIT
STANDALONE = BETA2_SOURCE / "standalone-verification" if REUSED_BETA2 else ROOT / "build/evidence"
DEVELOPMENT_SCENARIOS = {"normal", "restart", "missing", "corrupt", "slow", "bad-layout",
                         "loading-missing", "loading-corrupt", "loading-bad-layout"}
PRODUCTION_SCENARIOS = {"normal", "restart", "missing", "corrupt", "bad-layout", "stock-control"}
PRIOR_RUN = "46610192794"
PRIOR_ARTIFACT = "15467454615"
PRIOR_ZIP_SHA256 = "5d950ca1e390157a456e7a64eca2a71f7bb967483242a129ec1e59c96f513942"
REPOSITORY = "WeepingAngeIs/zThe-menu-Works"
PRIOR_URL = f"https://github.com/{REPOSITORY}/actions/runs/{PRIOR_RUN}"
BETA2_URL = f"https://github.com/{REPOSITORY}/actions/runs/{BETA2_RUN}"
BASELINE_RUN = "46811958782"
BASELINE_COMMIT = "c375a83bac9fb9e1510c721adb4d25fc53adff52"
BASELINE_ARTIFACT = "15571277663"
BASELINE_ZIP_SHA256 = "c845b3355708da726ad6344d75f4e425b0951da6cf8fc9de262e307dc8691f39"
BASELINE_URL = f"https://github.com/{REPOSITORY}/actions/runs/{BASELINE_RUN}"
BASELINE_ARTIFACT_NAME = f"menu-works-drippy-control-{BASELINE_RUN}-{BASELINE_COMMIT}"
BASELINE_SOURCE = ROOT / "build/reused-drippy-control"
BASELINE_MANIFEST = ROOT / "build/drippy-control/baseline-reuse-manifest.json"
DRIPPY_SOURCE = "40e343c75a767ab1b887c52e09fa675edfb96e04"
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"
ALLOWED_REPORTS = {"drippy-result.json", "provider-selection.json", "provider-live.json",
                   "bootstrap-capture.json", "control-outcome.json", "production-log-extract.txt"}
BASELINE_CHECKS = {"production-original-binaries", "cold-native-title", "cold-resource-overlay",
                   "actual-resource-reload", "native-options", "provider-preserved",
                   "native-title-return", "native-quit"}
BASELINE_VISUAL_LIMIT = (
    "The three reused cold-resource images were captured inside the native overlay before final "
    "outer rendering and are flat red. They do not prove visibly moving progress or final overlay "
    "drawing; native progress/completion telemetry is separate. The external early capture and "
    "settled title/Options captures remain their original observations."
)

# Exact author-published Modrinth files, independently checked against the
# official version API before this control was authored. Never copied to output.
DEPENDENCIES = (
    {"role": "original Drippy early provider", "project": "k3TlcLvL", "versionId": "12xuEYZB",
     "file": "drippyloadingscreen-earlywindow_neoforge_3.1.5_MC_1.21.1.jar", "bytes": 133978,
     "sha256": "7ea6fd30ccb87a6532c66af5472e7d8dccd1d66da944081fda8050701e232870",
     "sha512": "e166daab0383402e6ab9916e0082b4dd6c0a15d46ccaf357b3555f6f7ad5e81ff607a47c1910df06fb7c321c3567e3e6c16a0b8bf8c732f2e388e1f87905d5ed"},
    {"role": "original Drippy runtime counterpart", "project": "v3CYg2V9", "versionId": "MVgsDsSB",
     "file": "drippyloadingscreen_neoforge_3.1.5_MC_1.21.1.jar", "bytes": 168632,
     "sha256": "f1fcb6cf3cbc7a6055fed0912bf284a7c455a0830de42460943fc5e130072759",
     "sha512": "3ef65f88cfa42cca781a91a2490efc890fb1865502370f71d0871d5b33a70f53fc80af9ab99650a3b4a82e1c6a13aa62c1de3dd3b2f674ac18f0e9b9dd49f4d5"},
    {"role": "required FancyMenu", "project": "Wq5SjeWM", "versionId": "Jjr0fpDH",
     "file": "fancymenu_neoforge_3.9.12_MC_1.21.1.jar", "bytes": 25912346,
     "sha256": "fd0f446c22bb42a0a3ac5cbdcb614abcba5a70f99e2a0cda6556a8efad2859a5",
     "sha512": "b33695b9dd996860084f84739b94695932aa663a056b8fcf0b3aa70cf6d251e802b8ef5aa067a92eecdff7935c2e388ebf9c5ab4bf9438ad0965b556cde9e271"},
    {"role": "required Konkrete", "project": "J81TRJWm", "versionId": "stJDU839",
     "file": "konkrete_neoforge_1.9.9_MC_1.21.jar", "bytes": 618842,
     "sha256": "791c5538751dd3015ef3a2ce92d98719e1a28a48ebbd817b78506771256654cd",
     "sha512": "378bd12e3c32329abbae5cd514e1d1cc2a3cc3a45979fedb1d4e4c0a6732bdcf4b7d1bf7f7a112074bf288957edf86152c9c090a27d1d5de84a9a7825d3d6511"},
    {"role": "required Melody", "project": "CVT4pFB2", "versionId": "efcdRVZP",
     "file": "melody_neoforge_1.0.10_MC_1.21.jar", "bytes": 36096,
     "sha256": "6b973a4564703c531fc0eae09db08b07a38091e0a743c687b8d2049457e84871",
     "sha512": "3bd96b851a65fa95d92d051851e6a7a415927f718fcb05f0dfb5983eb3ca54edfb842ea85f1497e1b3510b5884181b8f9c6080d2b15642ceadac695011c00ec1"},
)


def safe(path: Path) -> Path:
    path = path.absolute()
    if ".." in path.parts or not (path.is_relative_to(BASE) or path.is_relative_to(ROOT / "build")):
        raise ValueError("Control paths must stay in this checkout's run-drippy/ or build/ directories")
    for parent in (path, *path.parents):
        if parent == ROOT:
            break
        if parent.is_symlink():
            raise ValueError("Control path contains a symbolic link")
    if not path.resolve().is_relative_to(ROOT):
        raise ValueError("Control path escaped the hosted checkout")
    return path


def digest(path: Path, algorithm: str = "sha256") -> str:
    return launcher.digest(path, algorithm)


def dump(path: Path, value: dict) -> None:
    safe(path).parent.mkdir(parents=True, exist_ok=True)
    temporary = safe(path.with_name(path.name + ".tmp"))
    temporary.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)


def read_json(path: Path) -> dict:
    if not safe(path).is_file():
        return {}
    if path.stat().st_size > 8 * 1024 * 1024:
        raise ValueError("Control report exceeds the bounded JSON size")
    value = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(value, dict):
        raise ValueError("Control report must be an object")
    return value


def provenance() -> dict:
    run_id = os.environ.get("GITHUB_RUN_ID", "")
    sha = os.environ.get("GITHUB_SHA", "")
    return {"repository": REPOSITORY, "harnessCommit": sha, "runId": run_id,
            "runAttempt": os.environ.get("GITHUB_RUN_ATTEMPT", ""),
            "runUrl": f"https://github.com/{REPOSITORY}/actions/runs/{run_id}",
            "artifactName": f"menu-works-{'batch-evidence' if BATCH_MODE else 'drippy-control'}-{run_id}-{sha}",
            "productCommit": PRODUCT_COMMIT, "productSha256": PRODUCT_SHA256,
            "productOriginalRunId": BETA2_RUN if REUSED_BETA2 else run_id if CURRENT_BUILD else PRIOR_RUN,
            "productVersion": PRODUCT_VERSION, "currentBuild": CURRENT_BUILD, "reusedBeta2": REUSED_BETA2}


def standalone_allowed(relative: str) -> bool:
    parts = Path(relative).parts
    if not parts or Path(relative).is_absolute() or ".." in parts:
        return False
    if len(parts) == 1:
        return relative in {"INDEX.json", "INDEX.md", "SHA256SUMS.txt", "package-report.json"}
    if len(parts) == 2 and parts[0] == "libs":
        return parts[1] == PRODUCT_NAME
    if parts[:2] == ("unit-tests", "xml") and len(parts) == 3:
        return parts[2].startswith("TEST-") and parts[2].endswith(".xml")
    if parts[:2] == ("unit-tests", "html") and len(parts) >= 3:
        return Path(relative).suffix in {".html", ".css", ".js"}
    if relative == "production-smoke/installation.json":
        return True
    if len(parts) != 3 or parts[2].endswith(".tmp.png"):
        return False
    if parts[0] == "client-smoke" and parts[1] in DEVELOPMENT_SCENARIOS:
        return parts[2].endswith(".png") or parts[2] in {"result.json", "bootstrap-capture.json", "loading-evidence.json",
                                                          "expected-layout.sha256", "expected-loading-layout.sha256"}
    if parts[0] == "production-smoke" and parts[1] in PRODUCTION_SCENARIOS:
        return parts[2].endswith(".png") or parts[2] in {"production-result.json", "bootstrap.json", "bootstrap-capture.json",
                                                          "expected-bootstrap.sha256", "production-log-extract.txt"}
    return False


def verify_beta2_container() -> None:
    """Authenticate only the passed standalone subset of the failed source batch."""
    index_path = safe(BETA2_SOURCE / "INDEX.json")
    if not index_path.is_file() or digest(index_path) != BETA2_INDEX_SHA256:
        raise ValueError("Reused beta.2 source index differs from the independently audited batch")
    index = read_json(index_path)
    expected = {"repository": REPOSITORY, "harnessCommit": BETA2_COMMIT,
                "runId": BETA2_RUN, "runAttempt": "1", "runUrl": BETA2_URL,
                "artifactName": BETA2_ARTIFACT_NAME, "productCommit": BETA2_COMMIT,
                "productSha256": BETA2_PRODUCT_SHA256, "productOriginalRunId": BETA2_RUN,
                "productVersion": "0.3.0-beta.2", "currentBuild": True,
                "status": "INCOMPLETE_OR_FAILED"}
    if any(index.get(key) != value for key, value in expected.items()):
        raise ValueError("Reused beta.2 source batch provenance/status differs")
    standalone = index.get("currentStandaloneVerification", {})
    if (standalone.get("status") != "PASS" or standalone.get("sourceRunId") != BETA2_RUN
            or standalone.get("sourceCommit") != BETA2_COMMIT):
        raise ValueError("Reused beta.2 standalone verification was not completed successfully")
    rows = index.get("files", [])
    selected = [row for row in rows if row.get("path", "").startswith("standalone-verification/")
                or row.get("path") == "libs/" + PRODUCT_NAME]
    if len(selected) != 210 or len({row["path"] for row in selected}) != 210:
        raise ValueError("Reused beta.2 source must contain all 209 standalone files and the exact product")
    for row in selected:
        relative = row["path"]
        if relative.startswith("standalone-verification/") and not standalone_allowed(relative[len("standalone-verification/"):]):
            raise ValueError("Reused beta.2 source contains an unexpected standalone payload")
        path = safe(BETA2_SOURCE / relative)
        if (not path.is_file() or not 0 <= path.stat().st_size <= 32 * 1024 * 1024
                or path.stat().st_size != row.get("bytes") or digest(path) != row.get("sha256")):
            raise ValueError("Reused beta.2 source payload hash/size differs: " + relative)
    if digest(STANDALONE / "INDEX.json") != BETA2_STANDALONE_INDEX_SHA256:
        raise ValueError("Reused beta.2 nested standalone index differs")
    product = safe(BETA2_SOURCE / "libs" / PRODUCT_NAME)
    if product.stat().st_size != BETA2_PRODUCT_BYTES or digest(product) != BETA2_PRODUCT_SHA256:
        raise ValueError("Reused beta.2 top-level product differs from the exact passed binary")


def verify_standalone_product() -> Path:
    """Bind the two controls to completed standalone gates, without rerunning them."""
    global PRODUCT_SHA256, PRODUCT_BYTES

    def require(condition: bool, message: str) -> None:
        if not condition:
            raise ValueError("Standalone verification rejected: " + message)

    index = read_json(STANDALONE / "INDEX.json")
    run = BETA2_RUN if REUSED_BETA2 else os.environ.get("GITHUB_RUN_ID", "")
    commit = BETA2_COMMIT if REUSED_BETA2 else os.environ.get("GITHUB_SHA", "")
    require(bool(run) and bool(re.fullmatch(r"[0-9a-f]{40}", commit)), "hosted run/commit are missing")
    expected = {"repository": REPOSITORY, "commit": commit, "runId": run,
                "runAttempt": "1" if REUSED_BETA2 else os.environ.get("GITHUB_RUN_ATTEMPT", ""),
                "runUrl": f"https://github.com/{REPOSITORY}/actions/runs/{run}",
                "artifactName": f"menu-works-evidence-{run}-{commit}"}
    require(all(index.get(key) == value for key, value in expected.items()), "source index is not from the required verification run/commit")
    jars = index.get("jars", [])
    require(len(jars) == 1 and jars[0].get("path") == "libs/" + PRODUCT_NAME, "exactly one beta.2 product is required")
    jar = jars[0]
    if REUSED_BETA2:
        require(jar.get("bytes") == BETA2_PRODUCT_BYTES and jar.get("sha256") == BETA2_PRODUCT_SHA256,
                "reused standalone product is not the exact pinned beta.2 binary")
    require(isinstance(jar.get("bytes"), int) and 0 < jar["bytes"] <= 32 * 1024 * 1024
            and isinstance(jar.get("sha256"), str) and bool(re.fullmatch(r"[0-9a-f]{64}", jar["sha256"])),
            "current product identity is malformed")
    product = safe(STANDALONE / jar["path"])
    require(product.is_file() and product.stat().st_size == jar["bytes"] and digest(product) == jar["sha256"],
            "current staged product hash/size differs")
    # Identity may be reported on a later gate failure, but no client launches
    # unless every check below returns. There is no fallback to the older JAR.
    PRODUCT_SHA256, PRODUCT_BYTES = jar["sha256"], jar["bytes"]
    if CURRENT_BUILD:
        built = safe(ROOT / "build/libs" / PRODUCT_NAME)
        require(built.is_file() and built.stat().st_size == PRODUCT_BYTES and digest(built) == PRODUCT_SHA256,
                "staged product differs from this build's physical JAR")
    rows = index.get("files", [])
    require(isinstance(rows, list) and 0 < len(rows) <= 512
            and all(isinstance(row, dict) and isinstance(row.get("path"), str) for row in rows), "file index is malformed")
    files = {row["path"]: row for row in rows}
    require(len(files) == len(rows), "duplicate source paths")
    total = 0
    for relative, row in files.items():
        require(standalone_allowed(relative), "source payload is outside the evidence allowlist: " + relative)
        path = safe(STANDALONE / relative)
        require(path.is_file() and 0 <= path.stat().st_size <= 32 * 1024 * 1024
                and path.stat().st_size == row.get("bytes") and digest(path) == row.get("sha256"),
                "source payload hash/size differs: " + relative)
        total += path.stat().st_size
    require(total <= 256 * 1024 * 1024, "source evidence exceeds its total byte bound")
    actual_files = {path.relative_to(STANDALONE).as_posix() for path in safe(STANDALONE).rglob("*") if path.is_file()}
    require(actual_files == set(files) | {"INDEX.json", "INDEX.md", "SHA256SUMS.txt"},
            "standalone contains missing or unindexed payloads")
    require(files.get(jar["path"]) == jar, "product is not bound to the payload index")
    require(not index.get("reportIssues") and not index.get("missingClientReports")
            and not index.get("missingProductionReports"), "standalone reports are incomplete or invalid")
    package = read_json(STANDALONE / "package-report.json")
    require("package-report.json" in files and package.get("status") == "PASS"
            and all(package.get(key) == value for key, value in expected.items())
            and package.get("product") == PRODUCT_NAME and package.get("sha256") == PRODUCT_SHA256
            and package.get("bytes") == PRODUCT_BYTES and package.get("observerExcluded") is True,
            "package verification is missing, failed, or bound to another product")
    unit = index.get("unitTests", {})
    expected_unit = {"tests": 52, "failures": 0, "errors": 0, "skipped": 0}
    require(all(unit.get(key) == value for key, value in expected_unit.items()), "52 headless tests did not all pass")
    totals = {key: 0 for key in expected_unit}
    suites = 0
    for relative in files:
        if relative.startswith("unit-tests/xml/"):
            suite = ET.parse(safe(STANDALONE / relative)).getroot()
            require(suite.tag == "testsuite", "unexpected JUnit XML root")
            suites += 1
            for key in totals:
                totals[key] += int(suite.attrib.get(key, "0"))
            require(not list(suite.iter("failure")) and not list(suite.iter("error")), "JUnit XML contains failure/error details")
    require(suites > 0 and suites == unit.get("suites") and totals == expected_unit,
            "actual JUnit XML does not corroborate the current totals")
    for key, expected_scenarios, root, filename in (
            ("clientScenarios", DEVELOPMENT_SCENARIOS, "client-smoke", "result.json"),
            ("productionScenarios", PRODUCTION_SCENARIOS, "production-smoke", "production-result.json")):
        summaries = index.get(key, [])
        require(len(summaries) == len(expected_scenarios) and {row.get("scenario") for row in summaries} == expected_scenarios,
                "standalone scenario inventory differs: " + key)
        for row in summaries:
            scenario = row["scenario"]
            relative = f"{root}/{scenario}/{filename}"
            require(row.get("report") == relative and relative in files and row.get("status") == "PASS",
                    "standalone scenario summary did not pass: " + scenario)
            report = read_json(STANDALONE / relative)
            require(report.get("status") == "PASS" and report.get("scenario") == scenario
                    and bool(report.get("checks")) and all(check.get("status") == "PASS" for check in report["checks"]),
                    "actual standalone scenario report did not pass: " + scenario)
            if key == "productionScenarios":
                require(report.get("production") is True and report.get("launchTarget") == "forgeclient"
                        and report.get("jar") == PRODUCT_NAME and report.get("jarSha256") == PRODUCT_SHA256
                        and report.get("jarBytes") == PRODUCT_BYTES and row.get("jarSha256") == PRODUCT_SHA256,
                        "packaged scenario ran a different JAR: " + scenario)
    require(index.get("bootstrapCustomization") == "VERIFIED_PRODUCTION_CUSTOM_PROVIDER",
            "current production bootstrap was not verified")
    for scenario in ("normal", "restart"):
        capture = index.get("productionBootstrapCaptures", {}).get(scenario, {})
        relative = f"production-smoke/{scenario}/early-custom.png"
        require(capture.get("status") == "CAPTURED" and capture.get("screenshot") == "early-custom.png"
                and capture.get("originalHashMatches") is True and relative in files
                and capture.get("sha256") == files[relative]["sha256"], "current early custom capture is missing: " + scenario)
    images = index.get("screenshots", [])
    require(isinstance(images, list) and len(images) <= 256, "source screenshot inventory exceeds its bound")
    for image in images:
        relative = image.get("path")
        require(relative in files and str(relative).endswith(".png")
                and image.get("sha256") == files[relative]["sha256"] and image.get("commit") == commit
                and image.get("runUrl") == expected["runUrl"] and image.get("jarSha256") == PRODUCT_SHA256,
                "source screenshot identity differs")
    return product


def verify_product() -> Path:
    if CURRENT_BUILD and REUSED_BETA2:
        raise ValueError("Current-build and reused-beta.2 modes are mutually exclusive")
    if REUSED_BETA2:
        verify_beta2_container()
    if BATCH_MODE:
        return verify_standalone_product()
    matches = list(safe(ROOT / "build/reused-evidence").rglob(PRODUCT_NAME))
    if len(matches) != 1:
        raise ValueError("Exactly one unchanged product must come from the previous evidence artifact")
    product = safe(matches[0])
    if product.stat().st_size != PRODUCT_BYTES or digest(product) != PRODUCT_SHA256:
        raise ValueError("Reused Menu Works JAR does not match the successful run's exact bytes")
    index = read_json(ROOT / "build/reused-evidence/INDEX.json")
    if str(index.get("runId")) != PRIOR_RUN or index.get("commit") != PRODUCT_COMMIT:
        raise ValueError("Previous artifact provenance does not match the pinned successful run")
    return product


def baseline_provenance() -> dict:
    return {"repository": REPOSITORY, "harnessCommit": BASELINE_COMMIT, "runId": BASELINE_RUN,
            "runAttempt": "1", "runUrl": BASELINE_URL, "artifactName": BASELINE_ARTIFACT_NAME,
            "productCommit": OLD_PRODUCT_COMMIT, "productSha256": OLD_PRODUCT_SHA256,
            "productOriginalRunId": PRIOR_RUN}


def reuse_baseline() -> dict:
    """Validate the completed scenario, not the failed source artifact as a whole."""
    def require(condition: bool, message: str) -> None:
        if not condition:
            raise ValueError("Passed baseline reuse rejected: " + message)

    expected = baseline_provenance()
    index = read_json(BASELINE_SOURCE / "INDEX.json")
    require(all(index.get(key) == value for key, value in expected.items()), "source index provenance differs")
    require(index.get("status") == "INCOMPLETE_OR_FAILED", "source artifact's overall status differs")
    rows = index.get("files", [])
    require(isinstance(rows, list) and all(isinstance(row, dict) and isinstance(row.get("path"), str)
                                         for row in rows), "source file index is malformed")
    indexed = {row["path"]: row for row in rows}
    require(len(indexed) == len(rows), "source file index contains duplicate paths")
    verified = []

    def verified_file(relative: str) -> Path:
        row = indexed.get(relative)
        require(isinstance(row, dict), "missing indexed file: " + relative)
        path = safe(BASELINE_SOURCE / relative)
        require(path.is_relative_to(BASELINE_SOURCE) and path.is_file(), "missing source payload: " + relative)
        require(0 <= path.stat().st_size <= 32 * 1024 * 1024 and path.stat().st_size == row.get("bytes")
                and digest(path) == row.get("sha256"), "source payload hash/size differs: " + relative)
        verified.append({"path": relative, "bytes": row["bytes"], "sha256": row["sha256"]})
        return path

    baseline_rows = [row for row in rows if row["path"].startswith("drippy-baseline/")]
    require(len(baseline_rows) == 17, "expected exactly 11 original PNGs and six baseline reports")
    for row in baseline_rows:
        parts = Path(row["path"]).parts
        require(len(parts) == 2 and (parts[1] in ALLOWED_REPORTS or parts[1].endswith(".png")),
                "baseline payload is outside the report/image allowlist")
        verified_file(row["path"])
    folder = safe(BASELINE_SOURCE / "drippy-baseline")
    require({str(path.relative_to(BASELINE_SOURCE)) for path in folder.iterdir()}
            == {row["path"] for row in baseline_rows}, "baseline contains unindexed or missing payloads")
    require(ALLOWED_REPORTS <= {Path(row["path"]).name for row in baseline_rows}, "required baseline reports missing")
    result = read_json(folder / "drippy-result.json")
    outcome = read_json(folder / "control-outcome.json")
    capture = read_json(folder / "bootstrap-capture.json")
    live = read_json(folder / "provider-live.json")
    selected = read_json(folder / "provider-selection.json")
    for report in (outcome, capture):
        require(all(report.get(key) == value for key, value in expected.items()), "baseline report provenance differs")
        require(report.get("scenario") == "drippy-baseline", "baseline report scenario differs")
    require(outcome.get("status") == "PASS" and outcome.get("observerStatus") == "PASS"
            and outcome.get("clientExitCode") == 0 and outcome.get("checksReported") == 8
            and outcome.get("earlyCaptureStatus") == "CAPTURED" and outcome.get("productPresent") is False
            and outcome.get("providerSelectionAfter") == PROVIDER, "baseline outcome did not pass the required control")
    require(result.get("status") == "PASS" and result.get("scenario") == "drippy-baseline"
            and result.get("productPresent") is False and result.get("production") is True
            and result.get("launchTarget") == "forgeclient" and result.get("minecraft") == "1.21.1",
            "baseline was not the product-absent production control")
    checks = result.get("checks", [])
    require(len(checks) == 8 and all(row.get("status") == "PASS" for row in checks)
            and {row.get("name") for row in checks} == BASELINE_CHECKS, "baseline's eight named checks did not all pass")
    summary = [row for row in index.get("scenarios", []) if row.get("scenario") == "drippy-baseline"]
    require(len(summary) == 1 and summary[0].get("status") == "PASS" and summary[0].get("checksReported") == 8,
            "source index does not mark the baseline alone as passed")

    dependencies = read_json(verified_file("dependencies.lock.json"))
    require(all(dependencies.get(key) == value for key, value in expected.items())
            and dependencies.get("status") == "PASS" and dependencies.get("drippySourceCommit") == DRIPPY_SOURCE,
            "source dependency-lock provenance differs")
    locked = dependencies.get("dependencies", [])
    require(len(locked) == len(DEPENDENCIES), "source dependency-lock count differs")
    for pinned in DEPENDENCIES:
        matches = [row for row in locked if row.get("file") == pinned["file"]]
        require(len(matches) == 1 and all(matches[0].get(key) == value for key, value in pinned.items())
                and matches[0].get("verifiedDownloadedBytes") is True
                and matches[0].get("url") == f"https://cdn.modrinth.com/data/{pinned['project']}/versions/{pinned['versionId']}/{pinned['file']}"
                and matches[0].get("officialVersionApi") == f"https://api.modrinth.com/v2/version/{pinned['versionId']}",
                "source dependency pins differ: " + pinned["file"])

    title = f"Drippy 3.1.5 CI {BASELINE_RUN} drippy-baseline"
    before, after = capture.get("providerSnapshotBeforeCapture", {}), capture.get("providerSnapshotAfterCapture", {})
    pid = capture.get("processId")
    snapshots = (before, after, live, selected, result.get("providerAtGameConstruction", {}), result.get("providerAfterReload", {}))
    require(isinstance(pid, int) and pid > 0 and result.get("processId") == pid, "baseline process identity differs")
    for snapshot in snapshots:
        require(snapshot.get("processId") == pid and snapshot.get("providerName") == PROVIDER
                and snapshot.get("providerClass") == PROVIDER_CLASS
                and snapshot.get("providerOriginSha256") == DEPENDENCIES[0]["sha256"]
                and snapshot.get("providerOriginBytes") == DEPENDENCIES[0]["bytes"]
                and bool(snapshot.get("providerIdentity")) and snapshot.get("providerIdentity") == before.get("providerIdentity")
                and bool(snapshot.get("window")) and snapshot.get("window") == before.get("window")
                and not snapshot.get("probeError"), "actual original provider identity/origin differs")
    require(capture.get("status") == "CAPTURED" and capture.get("clientExitCode") == 0
            and capture.get("expectedProvider") == PROVIDER and capture.get("expectedProviderClass") == PROVIDER_CLASS
            and capture.get("expectedProviderSha256") == DEPENDENCIES[0]["sha256"]
            and capture.get("expectedWindowTitle") == title and capture.get("windowPid") == pid
            and capture.get("windowTitleBefore") == title and capture.get("windowTitleAfter") == title
            and capture.get("artificialClientPause") is False, "baseline early capture contract differs")
    for snapshot in (before, after):
        require(snapshot.get("running") is True and snapshot.get("renderThreadAlive") is True
                and snapshot.get("renderThreadName") == "Drippy-EarlyWindow"
                and snapshot.get("handoffObserved") is False and snapshot.get("effectiveWindowTitle") == title,
                "baseline capture was not bracketed by the actual running early renderer")
    started, ended = capture.get("captureStartedEpochMillis"), capture.get("captureEndedEpochMillis")
    require(all(isinstance(value, int) for value in (started, ended, before.get("sampledEpochMillis"), after.get("sampledEpochMillis"))),
            "baseline capture timestamps missing")
    require(ended >= started and 0 <= started - before["sampledEpochMillis"] <= 500
            and 0 <= after["sampledEpochMillis"] - ended <= 500
            and after.get("sampleSequence", 0) > before.get("sampleSequence", 0)
            and after.get("currentFrameTimestampNanos", 0) > before.get("currentFrameTimestampNanos", 0) > 0,
            "baseline capture phase/timing did not advance around the original pixels")
    require(live.get("status") == "HANDED_OFF" and live.get("earlyObserved") is True
            and live.get("handoffObserved") is True and live.get("running") is False
            and live.get("renderThreadAlive") is False and live.get("sampledEpochMillis", 0) >= after["sampledEpochMillis"],
            "baseline did not retain the completed original-provider handoff")
    require(selected.get("status") == "OBSERVED_ACTUAL_PROVIDER", "ordinary observer did not verify the actual provider")

    captures = result.get("captures", [])
    names = [row.get("file") for row in captures]
    require(len(names) == 10 and len(set(names)) == 10 and all(isinstance(name, str) and Path(name).name == name
                                                           and name.endswith(".png") for name in names),
            "baseline game capture references differ")
    require(capture.get("screenshot") == "original-drippy-early.png", "baseline early filename differs")
    png_names = {Path(row["path"]).name for row in baseline_rows if row["path"].endswith(".png")}
    require(png_names == set(names) | {capture["screenshot"]}, "baseline capture files are missing or unreferenced")
    original_images = [row for row in index.get("images", []) if row.get("scenario") == "drippy-baseline"]
    require(len(original_images) == 11 and {row.get("path") for row in original_images}
            == {"drippy-baseline/" + name for name in png_names}, "source image index differs")
    for row in original_images:
        require(all(row.get(key) == value for key, value in expected.items())
                and row.get("sha256") == indexed[row["path"]]["sha256"], "original image provenance/hash differs")
        image_bytes = (BASELINE_SOURCE / row["path"]).read_bytes()
        require(image_bytes.startswith(PNG_SIGNATURE) and len(image_bytes) >= 24
                and struct.unpack(">II", image_bytes[16:24]) == (row.get("width"), row.get("height")),
                "baseline image dimensions/format differ")
    require(capture.get("sha256") == indexed["drippy-baseline/original-drippy-early.png"]["sha256"],
            "original early PNG differs from its capture report")

    # Validate fixture provenance too; only current deterministic source fixtures
    # are staged at the top level, while every reused screenshot stays untouched.
    fixture_manifest = read_json(verified_file("fixture-manifest.json"))
    require(all(fixture_manifest.get(key) == value for key, value in expected.items()), "source fixture provenance differs")
    fixture_rows = fixture_manifest.get("files", [])
    require({row.get("file") for row in fixture_rows} == {"original-control-background.png", "original-control-logo.png"},
            "source fixture allowlist differs")
    for row in fixture_rows:
        path = verified_file("fixtures/" + row["file"])
        require(path.stat().st_size == row.get("bytes") and digest(path) == row.get("sha256"), "source fixture hash differs")

    destination = safe(BASE / "drippy-baseline/evidence")
    require(not destination.parent.exists(), "refusing to overwrite an existing baseline")
    destination.mkdir(parents=True)
    for row in baseline_rows:
        target = destination / Path(row["path"]).name
        shutil.copyfile(safe(BASELINE_SOURCE / row["path"]), safe(target))
        require(digest(target) == row["sha256"], "copied baseline bytes changed")
    manifest = {**provenance(), "status": "PASS", "reused": True, "scenario": "drippy-baseline",
                "sourceProvenance": expected, "sourceArtifactId": BASELINE_ARTIFACT,
                "sourceArtifactUrl": BASELINE_URL + "/artifacts/" + BASELINE_ARTIFACT,
                "sourceArtifactName": BASELINE_ARTIFACT_NAME, "sourceArtifactZipSha256": BASELINE_ZIP_SHA256,
                "sourceArchiveDigestScope": "Pinned independently audited original ZIP; hosted artifact download is unpacked, so this step verifies the extracted indexed payload hashes",
                "sourceIndexSha256": digest(BASELINE_SOURCE / "INDEX.json"),
                "sourceOverallStatus": index["status"], "sourceScenarioStatus": "PASS", "checksReused": 8,
                "productPresent": False, "testedProviderJarSha256": DEPENDENCIES[0]["sha256"],
                "productIdentityScope": "Top-level Menu Works identity describes the delivered product; it was absent from the original Drippy baseline process",
                "baselineRerun": False, "originalBytesUnchanged": True,
                "files": [{"path": row["path"], "bytes": row["bytes"], "sha256": row["sha256"]} for row in baseline_rows],
                "verifiedSourceFiles": verified, "sourceDependencyLock": locked,
                "limits": [BASELINE_VISUAL_LIMIT, "Only this passed baseline scenario is reused; the source artifact's failed alongside case is not treated as passing evidence"]}
    dump(BASELINE_MANIFEST, manifest)
    return {**outcome, "reused": True, "sourceArtifactId": BASELINE_ARTIFACT,
            "testedProviderJarSha256": DEPENDENCIES[0]["sha256"]}


def download_dependencies() -> list[Path]:
    paths = []
    rows = []
    for pinned in DEPENDENCIES:
        row = dict(pinned)
        row["url"] = f"https://cdn.modrinth.com/data/{row['project']}/versions/{row['versionId']}/{row['file']}"
        row["officialVersionApi"] = f"https://api.modrinth.com/v2/version/{row['versionId']}"
        target = safe(BASE / "dependencies" / row["file"])
        launcher.fetch(row["url"], target, cap=row["bytes"] + 1024)
        if target.stat().st_size != row["bytes"] or any(digest(target, key) != row[key] for key in ("sha256", "sha512")):
            raise ValueError("Original dependency bytes did not match the frozen author download: " + row["file"])
        row["verifiedDownloadedBytes"] = True
        paths.append(target)
        rows.append(row)
    dump(ROOT / "build/drippy-control/dependencies.lock.json", {
        **provenance(), "status": "PASS", "dependencies": rows,
        "drippySourceCommit": DRIPPY_SOURCE,
        "scope": "Downloaded only into disposable hosted profiles; no dependency binary is redistributed or cached"})
    return paths


def png(path: Path, width: int, height: int, pixel) -> None:
    """Encode original procedural fixture pixels with no third-party image/font."""
    if not (1 <= width <= 1024 and 1 <= height <= 768):
        raise ValueError("Original fixture dimensions exceeded their cap")
    rows = b"".join(b"\0" + b"".join(bytes(pixel(x, y)) for x in range(width)) for y in range(height))
    def chunk(kind: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff)
    encoded = PNG_SIGNATURE + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    encoded += chunk(b"IDAT", zlib.compress(rows, 9)) + chunk(b"IEND", b"")
    if len(encoded) > 512 * 1024:
        raise ValueError("Original fixture encoded size exceeded its cap")
    safe(path).parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(encoded)


def create_fixtures() -> list[Path]:
    background = safe(BASE / "fixtures/original-control-background.png")
    logo = safe(BASE / "fixtures/original-control-logo.png")
    png(background, 512, 288, lambda x, y: (16 + y * 15 // 288, 22 + x * 8 // 512, 45 + y * 20 // 288, 255))
    def logo_pixel(x: int, y: int) -> tuple[int, int, int, int]:
        if 10 <= x < 310 and 10 <= y < 86:
            if x < 14 or x >= 306 or y < 14 or y >= 82:
                return 188, 161, 238, 255
            if 42 <= x < 278 and 30 <= y < 66 and ((x - 42) // 30) % 2 == 0:
                return 141, 220, 236, 255
            return 37, 39, 68, 255
        return 0, 0, 0, 0
    png(logo, 320, 96, logo_pixel)
    dump(ROOT / "build/drippy-control/fixture-manifest.json", {
        **provenance(), "kind": "Original code-authored CI fixture, not a screenshot or Unyielding reproduction",
        "rights": "Geometric pixels authored for this repository; no copied image, logo, font, or imported pack art",
        "files": [{"file": p.name, "bytes": p.stat().st_size, "sha256": digest(p)} for p in (background, logo)],
        "dimensions": {background.name: [512, 288], logo.name: [320, 96]},
        "maximumEncodedBytesPerFixture": 512 * 1024})
    return [background, logo]


def prepare(scenario: str, product: Path, dependencies: list[Path], fixtures: list[Path],
            loading_layout: Path | None = None) -> tuple[Path, Path, str]:
    game = safe(BASE / scenario)
    if game.exists():
        raise ValueError("Refusing to overwrite or rerun an existing control scenario")
    (game / "mods").mkdir(parents=True)
    (game / "config/drippyloadingscreen").mkdir(parents=True)
    for source in [*dependencies, OBSERVER, *([product] if scenario != "drippy-baseline" else [])]:
        shutil.copyfile(source, game / "mods" / source.name)
    title = ("Minecraft: NeoForge Loading..." if scenario == "menuworks-with-drippy"
             else f"Drippy 3.1.5 CI {os.environ['GITHUB_RUN_ID']} {scenario}")
    provider = MENUWORKS_PROVIDER if scenario == "menuworks-with-drippy" else PROVIDER
    (game / "config/fml.toml").write_text("\n".join([
        "earlyWindowControl = true", f'earlyWindowProvider = "{provider}"',
        "earlyWindowWidth = 854", "earlyWindowHeight = 480", "earlyWindowFBScale = 1",
        "earlyWindowMaximized = false", ""]), encoding="utf-8")
    fixture_dir = game / "config/drippy_control_ci"
    fixture_dir.mkdir()
    for fixture in fixtures:
        shutil.copyfile(fixture, fixture_dir / fixture.name)
    # Exact original Drippy 3.1.5 options syntax. Leading '/' means game-relative
    # in its own texture loader. No user profile or existing config is read.
    (game / "config/drippyloadingscreen/options.txt").write_text("\n".join([
        "##[early_loading]",
        f"S:early_loading_window_title = '{title}';",
        "I:early_loading_window_width = '-1';", "I:early_loading_window_height = '-1';",
        "S:early_loading_background_texture_path = '/config/drippy_control_ci/original-control-background.png';",
        "B:early_loading_background_preserve_aspect_ratio = 'true';",
        "S:early_loading_logo_texture_path = '/config/drippy_control_ci/original-control-logo.png';",
        "I:early_loading_logo_width = '320';", "I:early_loading_logo_height = '96';",
        "B:early_loading_hide_logo = 'false';", "B:early_loading_hide_bar = 'false';",
        "B:early_loading_hide_logger = 'false';", ""]), encoding="utf-8")
    (game / "config/fancymenu").mkdir()
    (game / "config/fancymenu/options.txt").write_text("##[tutorial]\nB:show_welcome_screen = 'false';\n", encoding="utf-8")
    (game / "options.txt").write_text("\n".join([
        "onboardAccessibility:false", "guiScale:2", "fullscreen:false", "enableVsync:false",
        "maxFps:60", "pauseOnLostFocus:false", "tutorialStep:none", "narrator:0",
        "soundCategory_master:0.0", "skipMultiplayerWarning:false", ""]), encoding="utf-8")
    # The first alongside case verifies initial deferral and opts in through the
    # real editor. The third case reuses that saved phase in a new JVM while the
    # original Drippy bootstrapper is still installed, checking provider choice.
    if scenario == "menuworks-with-drippy":
        saved = safe(loading_layout if loading_layout is not None
                     else BASE / "drippy-menuworks/config/themenuworks/loading-layout.json")
        if not saved.is_file() or saved.stat().st_size > 1024 * 1024:
            raise ValueError("The prior alongside case did not save its resource layout through the editor")
        (game / "config/themenuworks").mkdir()
        shutil.copyfile(saved, game / "config/themenuworks/loading-layout.json")
    evidence = game / "evidence"
    evidence.mkdir()
    return game, evidence, title


def window_pid(window: str) -> int | None:
    output = command_text(["xprop", "-id", window, "_NET_WM_PID"])
    found = re.search(r"=\s*(\d+)\s*$", output)
    return int(found.group(1)) if found else None


def find_window(title: str, pid: int) -> str | None:
    for line in command_text(["xwininfo", "-root", "-tree"]).splitlines():
        match = re.match(r'\s*(0x[0-9a-fA-F]+)\s+"([^"]*)"', line)
        if match and match.group(2) == title and window_pid(match.group(1)) == pid:
            return match.group(1)
    return None


def frame_counter(value: dict, scenario: str) -> int:
    field = "customEarlyFrames" if scenario == "menuworks-with-drippy" else "currentFrameTimestampNanos"
    count = value.get(field, 0)
    return count if isinstance(count, int) else 0


def early_sample(value: dict, pid: int, title: str, scenario: str) -> bool:
    now = int(time.time() * 1000)
    menuworks = scenario == "menuworks-with-drippy"
    common = (value.get("processId") == pid
            and value.get("providerName") == (MENUWORKS_PROVIDER if menuworks else PROVIDER)
            and value.get("providerClass") == (MENUWORKS_PROVIDER_CLASS if menuworks else PROVIDER_CLASS)
            and value.get("providerOriginSha256") == (PRODUCT_SHA256 if menuworks else DEPENDENCIES[0]["sha256"])
            and not value.get("probeError") and value.get("providerIdentity") is not None
            and isinstance(value.get("sampleSequence"), int)
            and isinstance(value.get("sampledEpochMillis"), int)
            and 0 <= now - value["sampledEpochMillis"] <= 500)
    if not common:
        return False
    if menuworks:
        return (value.get("phase") == "early" and frame_counter(value, scenario) >= 3
                and value.get("handoffStarted") is False and value.get("handedOff") is False
                and value.get("firstCustomEpochMillis", 0) > 0)
    return (value.get("running") is True and value.get("renderThreadAlive") is True
            and not value.get("handoffObserved", False) and value.get("effectiveWindowTitle") == title
            and isinstance(value.get("window"), int) and value["window"] != 0
            and frame_counter(value, scenario) > 0)


def attempt_capture(evidence: Path, pid: int, title: str, before: dict, metadata: dict) -> bool:
    scenario = metadata["scenario"]
    window = find_window(title, pid)
    if window is None or window_title(window) != title:
        return False
    metadata["attempts"] += 1
    temporary = evidence / "early-capture.tmp.png"
    try:
        started = int(time.time() * 1000)
        subprocess.run(["import", "-silent", "-window", window, str(temporary)],
                       cwd=ROOT, check=True, capture_output=True, timeout=3)
        ended = int(time.time() * 1000)
        after = {}
        deadline = time.monotonic() + 0.4
        while time.monotonic() < deadline:
            after = read_json(evidence / "provider-live.json")
            if after.get("sampledEpochMillis", 0) >= ended:
                break
            time.sleep(0.02)
        valid = (early_sample(after, pid, title, scenario)
                 and after.get("sampledEpochMillis", 0) >= ended
                 and after.get("sampleSequence", 0) > before["sampleSequence"]
                 and frame_counter(after, scenario) > frame_counter(before, scenario)
                 and after.get("providerIdentity") == before.get("providerIdentity")
                 and (scenario == "menuworks-with-drippy" or after.get("window") == before["window"])
                 and window_title(window) == title and window_pid(window) == pid)
        if not valid:
            metadata["phaseRacesRejected"] += 1
            return False
        if temporary.stat().st_size > 24 * 1024 * 1024 or not temporary.read_bytes().startswith(PNG_SIGNATURE):
            raise ValueError("External capture was not a bounded original PNG")
        width, height, colors = map(int, command_text(["identify", "-format", "%w %h %k", str(temporary)]).split())
        if not (0 < width <= 4096 and 0 < height <= 4096 and colors >= 16):
            raise ValueError("Early capture is blank or has invalid dimensions")
        filename = "menuworks-early-with-drippy.png" if scenario == "menuworks-with-drippy" else "original-drippy-early.png"
        output = evidence / filename
        temporary.replace(output)
        metadata.update({"status": "CAPTURED", "screenshot": output.name,
                         "sha256": digest(output), "width": width, "height": height, "uniqueColors": colors,
                         "captureStartedEpochMillis": started, "captureEndedEpochMillis": ended,
                         "capturedUtc": utc(), "windowId": window, "windowPid": pid,
                         "windowTitleBefore": title, "windowTitleAfter": title,
                         "providerSnapshotBeforeCapture": before, "providerSnapshotAfterCapture": after})
        return True
    finally:
        temporary.unlink(missing_ok=True)


def resident_kib(pid: int) -> int:
    try:
        data = Path(f"/proc/{pid}/status").read_text()
        match = re.search(r"^VmRSS:\s+(\d+)\s+kB", data, re.MULTILINE)
        return int(match.group(1)) if match else 0
    except OSError:
        return 0


def terminate(process: subprocess.Popen) -> None:
    if process.poll() is not None:
        return
    os.killpg(process.pid, signal.SIGTERM)
    try:
        process.wait(timeout=5)
    except subprocess.TimeoutExpired:
        os.killpg(process.pid, signal.SIGKILL)
        process.wait(timeout=5)


def launch(scenario: str, manifests: list[dict], libraries: list[str], assets: Path, asset_index: str,
           product: Path, dependencies: list[Path], fixtures: list[Path], *,
           loading_layout: Path | None = None, cold_only: bool = False,
           bootstrap_layout: Path | None = None, bootstrap_asset: Path | None = None,
           expect_bootstrap_failure: bool = False, expect_bootstrap_missing: bool = False,
           drippy_cold_only: bool = False) -> dict:
    if cold_only and scenario != "menuworks-with-drippy":
        raise ValueError("Cold-only observation is restricted to the approved provider-competition case")
    if drippy_cold_only and (scenario != "drippy-menuworks" or cold_only or loading_layout is not None
            or bootstrap_layout is not None or bootstrap_asset is not None or expect_bootstrap_failure or expect_bootstrap_missing
            or PRODUCT_VERSION != "0.3.0-beta.4"
            or PRODUCT_SHA256 != "aacc6777791c30f960dccf9901faf9a1dd11a21777e6a650304e13aff6496840"):
        raise ValueError("Original-provider cold observation requires the exact approved beta.4 alongside fixture without opt-in")
    if bootstrap_layout is not None or bootstrap_asset is not None:
        if not (cold_only and scenario == "menuworks-with-drippy" and bootstrap_layout is not None
                and (bootstrap_asset is not None or expect_bootstrap_missing)):
            raise ValueError("A local early fixture requires the single provider-competition cold observation")
        for source, cap in ((bootstrap_layout, 65536), (bootstrap_asset, 65536)):
            if source is None and expect_bootstrap_missing: continue
            if not safe(source).is_file() or source.stat().st_size > cap:
                raise ValueError("Local early fixture is missing or exceeds its bound")
    if expect_bootstrap_failure and bootstrap_layout is None:
        raise ValueError("Expected early rejection requires the explicit local-file cold fixture")
    if expect_bootstrap_missing and not (expect_bootstrap_failure and bootstrap_layout is not None and bootstrap_asset is None):
        raise ValueError("Missing-file observation requires an explicit layout, expected failure and no supplied asset")
    game, evidence, title = prepare(scenario, product, dependencies, fixtures, loading_layout)
    configured_asset = None
    if bootstrap_layout is not None:
        target = game / "config/themenuworks"
        (target / "assets/ci").mkdir(parents=True)
        shutil.copyfile(bootstrap_layout, target / "bootstrap-layout.json")
        configured_asset = target / "assets/ci/user-early.gif"
        if expect_bootstrap_missing:
            if os.path.lexists(configured_asset):
                raise ValueError("Configured missing-file fixture unexpectedly exists; nothing will be removed")
        else:
            shutil.copyfile(bootstrap_asset, configured_asset)
    values = {"auth_player_name": "DrippyControlCI", "version_name": launcher.VERSION,
              "game_directory": str(game), "auth_uuid": "00000000-0000-4000-8000-000000000000",
              "auth_access_token": "0", "clientid": "0", "auth_xuid": "0", "user_type": "legacy",
              "version_type": "release", "assets_index_name": asset_index, "assets_root": str(assets),
              "launcher_name": "OriginalDrippyHostedControl", "launcher_version": "1",
              "natives_directory": str(launcher.INSTALL / "natives"),
              "library_directory": str(launcher.INSTALL / "libraries"),
              "classpath_separator": os.pathsep, "classpath": os.pathsep.join(libraries)}
    main_class = manifests[-1]["mainClass"]
    game_args = launcher.arguments(manifests, "game", values)
    if main_class != "cpw.mods.bootstraplauncher.BootstrapLauncher" or "forgeclient" not in game_args:
        raise ValueError("Original-provider control requires the genuine production forgeclient launcher")
    installed_observer = game / "mods" / OBSERVER.name
    command = ["java", "-Xmx3G", "-javaagent:" + str(installed_observer),
               "-Dthemenuworks.drippy.scenario=" + scenario,
               "-Dthemenuworks.drippy.expectedProvider=" + (MENUWORKS_PROVIDER if scenario == "menuworks-with-drippy" else PROVIDER),
               "-Dthemenuworks.evidence.dir=" + str(evidence),
               "-Dthemenuworks.drippy.expectedTitle=" + title,
               "-Dthemenuworks.drippy.expectedJar=" + str(game / "mods" / dependencies[0].name),
               "-Dthemenuworks.drippy.expectedSha256=" + DEPENDENCIES[0]["sha256"]]
    if scenario != "drippy-baseline":
        command += ["-Dthemenuworks.ci=true",
                    "-Dthemenuworks.expectedJar=" + str(game / "mods" / product.name),
                    "-Dthemenuworks.expectedSha256=" + PRODUCT_SHA256,
                    "-Dthemenuworks.expectedVersion=" + PRODUCT_VERSION]
    if cold_only:
        command += ["-Dthemenuworks.drippy.coldOnly=true"]
    if drippy_cold_only:
        command += ["-Dthemenuworks.drippy.drippyColdOnly=true"]
    if bootstrap_layout is not None:
        command += ["-Dthemenuworks.drippy.userEarlyAsset=ci/user-early.gif"]
    if expect_bootstrap_failure:
        command += ["-Dthemenuworks.drippy.expectUserEarlyFailure=true"]
    if expect_bootstrap_missing:
        command += ["-Dthemenuworks.drippy.expectUserEarlyMissing=true"]
    command += launcher.arguments(manifests, "jvm", values) + [main_class] + game_args
    environment = dict(os.environ)
    for name in ("MOD_CLASSES", "MOD_FOLDERS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"):
        environment.pop(name, None)
    selected_menuworks = scenario == "menuworks-with-drippy"
    expected_provider = MENUWORKS_PROVIDER if selected_menuworks else PROVIDER
    metadata = {**provenance(), "scenario": scenario, "status": "NOT_CAPTURED",
                "expectedProvider": expected_provider,
                "expectedProviderClass": MENUWORKS_PROVIDER_CLASS if selected_menuworks else PROVIDER_CLASS,
                "expectedProviderSha256": PRODUCT_SHA256 if selected_menuworks else DEPENDENCIES[0]["sha256"],
                "expectedWindowTitle": title,
                "captureMethod": "Untouched external X11 window pixels with same-process pre/post live-provider samples",
                "scope": ("Menu Works selected with the complete original Drippy stack still installed; original local-file animation fixture"
                          if bootstrap_layout is not None else "Menu Works selected with the complete original Drippy stack still installed; original built-in fixture"
                          if selected_menuworks else "Original Drippy 3.1.5 early renderer using explicitly labelled original procedural CI assets"),
                "userEarlyAsset": "ci/user-early.gif" if bootstrap_layout is not None else None,
                "expectedUserEarlyFailure": expect_bootstrap_failure,
                "expectedUserEarlyMissing": expect_bootstrap_missing,
                "configuredEarlyFileAbsentBeforeLaunch": not os.path.lexists(configured_asset) if expect_bootstrap_missing else None,
                "artificialClientPause": False, "coldOnly": cold_only, "drippyColdOnly": drippy_cold_only,
                "attempts": 0, "phaseRacesRejected": 0,
                "peakObservedResidentKiB": 0, "memoryScope": "Whole client JVM sampled RSS; not mod-only memory",
                "startedUtc": utc()}
    raw_log = game / "production.log"
    started = time.monotonic()
    previous = {}
    with raw_log.open("w", encoding="utf-8") as log:
        process = subprocess.Popen(command, cwd=game, env=environment, stdout=log,
                                   stderr=subprocess.STDOUT, start_new_session=True)
        metadata["processId"] = process.pid
        try:
            while process.poll() is None and time.monotonic() - started < 240:
                metadata["peakObservedResidentKiB"] = max(metadata["peakObservedResidentKiB"], resident_kib(process.pid))
                if metadata["status"] != "CAPTURED" and metadata["attempts"] < 12:
                    try:
                        state = read_json(evidence / "provider-live.json")
                        if (early_sample(state, process.pid, title, scenario)
                                and state.get("sampleSequence", 0) > previous.get("sampleSequence", 0)
                                and frame_counter(state, scenario) > frame_counter(previous, scenario)
                                and early_sample(previous, process.pid, title, scenario)):
                            attempt_capture(evidence, process.pid, title, state, metadata)
                        previous = state
                    except (OSError, ValueError, subprocess.SubprocessError) as error:
                        metadata["lastCaptureError"] = f"{type(error).__name__}: {error}"
                time.sleep(0.04 if metadata["status"] != "CAPTURED" else 0.2)
            if process.poll() is None:
                metadata["clientTimedOut"] = True
        finally:
            terminate(process)
            metadata["clientExitCode"] = process.returncode
            if expect_bootstrap_missing:
                metadata["configuredEarlyFileAbsentAfterExit"] = not os.path.lexists(configured_asset)
            metadata["elapsedMilliseconds"] = round((time.monotonic() - started) * 1000)
            metadata["finishedUtc"] = utc()
            dump(evidence / "bootstrap-capture.json", metadata)
    # Only explicit synthetic-client diagnostics are staged. Full logs remain in
    # the disposable workspace and a bounded failure tail in the GitHub job.
    lines = raw_log.read_text(encoding="utf-8", errors="replace").splitlines()
    selected = [line for line in lines if re.search(
        r"DRIPPY|Drippy|MenuWorksDrippy|themenuworks|ImmediateWindowProvider|Loading target|ModLauncher|ERROR|Exception|Caused by:", line)]
    text = "Synthetic hosted control log extract; unrelated launcher/account logs omitted.\n" + "\n".join(selected[-300:]) + "\n"
    text = re.sub(r"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+\S+)", "[REDACTED]", text)
    (evidence / "production-log-extract.txt").write_text(text, encoding="utf-8")
    provider = tomllib.loads((game / "config/fml.toml").read_text()).get("earlyWindowProvider")
    product_unchanged = scenario == "drippy-baseline" or digest(game / "mods" / product.name) == PRODUCT_SHA256
    result = read_json(evidence / "drippy-result.json")
    passed = (process.returncode == 0 and result.get("status") == "PASS"
              and metadata["status"] == "CAPTURED" and provider == expected_provider and product_unchanged
              and (not expect_bootstrap_missing or metadata["configuredEarlyFileAbsentBeforeLaunch"] is True
                   and metadata["configuredEarlyFileAbsentAfterExit"] is True))
    outcome = {"scenario": scenario, "status": "PASS" if passed else "FAIL",
               "clientExitCode": process.returncode, "observerStatus": result.get("status", "MISSING"),
               "earlyCaptureStatus": metadata["status"], "providerSelectionAfter": provider,
               "productPresent": scenario != "drippy-baseline", "productBytesUnchanged": product_unchanged,
               "checksReported": len(result.get("checks", []))}
    dump(evidence / "control-outcome.json", {**provenance(), **outcome})
    print(json.dumps(outcome), flush=True)
    if not passed:
        print("\n".join(lines[-120:]), flush=True)
        raise RuntimeError("Original Drippy control failed: " + scenario)
    return outcome


def stage() -> None:
    require_hosted()
    safe(EVIDENCE)
    if EVIDENCE.exists():
        shutil.rmtree(EVIDENCE)
    EVIDENCE.mkdir(parents=True)
    records, images, outcomes, issues = [], [], [], []
    standalone_index, standalone_status = {}, {"status": "NOT_APPLICABLE"}
    def copy(source: Path, relative: str, kind: str = "report") -> dict:
        source = safe(source)
        if not source.is_file() or source.stat().st_size > 32 * 1024 * 1024:
            raise ValueError("Evidence file is absent or exceeds its size limit")
        data = source.read_bytes()
        if source.suffix in {".json", ".txt", ".xml", ".html", ".js", ".css", ".md"} and re.search(
                rb"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+[A-Za-z0-9_./+=-]{20,})\b|-----BEGIN (?:RSA |OPENSSH )?PRIVATE KEY-----", data):
            raise ValueError("Credential-shaped text blocked evidence staging")
        target = safe(EVIDENCE / relative)
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        record = {"path": relative, "kind": kind, "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
        records.append(record)
        return record
    try:
        product = verify_product()
        copy(product, "libs/" + product.name, "exact reused beta.2 product from its passed standalone verification" if REUSED_BETA2
             else "current product verified in this hosted batch" if CURRENT_BUILD else "unchanged previously tested product JAR")
        if BATCH_MODE:
            standalone_status = {"status": "PASS"}
    except Exception as error:
        issues.append({"scope": "standalone-verification" if BATCH_MODE else "reused-product", "error": f"{type(error).__name__}: {error}"})
        if BATCH_MODE:
            standalone_status = {"status": "INCOMPLETE_OR_FAILED", "failure": f"{type(error).__name__}: {error}"}
    if BATCH_MODE:
        try:
            standalone_index = read_json(STANDALONE / "INDEX.json")
        except Exception as error:
            issues.append({"scope": "standalone-index", "error": f"{type(error).__name__}: {error}"})
        source_image_rows, source_file_rows = standalone_index.get("screenshots", []), standalone_index.get("files", [])
        if not isinstance(source_image_rows, list) or not isinstance(source_file_rows, list):
            issues.append({"scope": "standalone-index", "error": "Malformed source image/file inventories"})
            source_image_rows, source_file_rows = [], []
        source_images = {row["path"]: row for row in source_image_rows if isinstance(row, dict) and isinstance(row.get("path"), str)}
        source_rows = {row["path"]: row for row in source_file_rows if isinstance(row, dict) and isinstance(row.get("path"), str)}
        standalone_total = 0
        standalone_count = 0
        standalone_staged = 0
        # Stage every available allowlisted source payload even if a preceding
        # build/test gate failed. Original bytes, including its own index, stay
        # unchanged; only this wrapper identifies the downloadable container.
        for source in sorted(safe(STANDALONE).rglob("*")):
            if not source.is_file():
                continue
            relative = source.relative_to(STANDALONE).as_posix()
            if not standalone_allowed(relative):
                issues.append({"scope": "standalone-verification", "file": relative, "error": "Excluded payload outside the standalone evidence allowlist"})
                continue
            try:
                standalone_count += 1
                standalone_total += source.stat().st_size
                if standalone_count > 515 or standalone_total > 256 * 1024 * 1024:
                    raise ValueError("Available standalone evidence exceeds its count/byte bound")
                record = copy(source, "standalone-verification/" + relative, "unchanged reused beta.2 standalone evidence" if REUSED_BETA2 else "unchanged current standalone evidence")
                record.update({"reused": REUSED_BETA2, "sourceRunId": standalone_index.get("runId"),
                               "sourceCommit": standalone_index.get("commit"),
                               "sourceArtifactName": BETA2_ARTIFACT_NAME if REUSED_BETA2 else standalone_index.get("artifactName")})
                standalone_staged += 1
                expected_row = source_rows.get(relative)
                if expected_row and (record["sha256"] != expected_row.get("sha256") or record["bytes"] != expected_row.get("bytes")):
                    raise ValueError("Copied standalone payload differs from its source index")
                if source.suffix == ".png":
                    data = source.read_bytes()
                    if not data.startswith(PNG_SIGNATURE) or len(data) < 24:
                        raise ValueError("Invalid original standalone PNG")
                    width, height = struct.unpack(">II", data[16:24])
                    original = source_images.get(relative, {})
                    images.append({**original, **record, "originalPath": relative,
                                   "sourceIndex": "standalone-verification/INDEX.json", "evidenceGroup": "standalone-verification",
                                   "reused": REUSED_BETA2, "runId": standalone_index.get("runId"),
                                   "harnessCommit": standalone_index.get("commit"), "runUrl": standalone_index.get("runUrl"),
                                   "sourceIndexArtifactName": standalone_index.get("artifactName"),
                                   "artifactName": BETA2_ARTIFACT_NAME if REUSED_BETA2 else provenance()["artifactName"],
                                   "containerArtifactName": provenance()["artifactName"],
                                   "sourceArtifactId": BETA2_ARTIFACT if REUSED_BETA2 else None,
                                   "productCommit": standalone_index.get("commit"),
                                   "productSha256": original.get("jarSha256"),
                                   "scenario": original.get("scenario", "partial-standalone"),
                                   "phase": original.get("phase", "Partial standalone capture; inspect source reports"),
                                   "width": width, "height": height,
                                   "standaloneVerificationStatus": standalone_status["status"]})
            except Exception as error:
                issues.append({"scope": "standalone-verification", "file": relative, "error": f"{type(error).__name__}: {error}"})
                if standalone_count > 515 or standalone_total > 256 * 1024 * 1024:
                    break
        standalone_status.update({"index": "standalone-verification/INDEX.json",
            "reused": REUSED_BETA2, "executedInThisRun": CURRENT_BUILD,
            "sourceRunId": standalone_index.get("runId"), "sourceCommit": standalone_index.get("commit"),
            "sourceIndexArtifactName": standalone_index.get("artifactName"), "sourceArtifactSeparatelyUploaded": False,
            "actualDownloadableArtifactName": provenance()["artifactName"],
            "artifactIdentityScope": ("The unchanged nested INDEX identifies the original standalone staging scope. Its original downloadable container was the pinned source batch; this continuation carries the same bytes in its new batch artifact."
                                      if REUSED_BETA2 else "The unchanged nested INDEX identifies the standalone staging scope. Only this final batch artifact is uploaded and downloadable."),
            "regressionExecutionScope": ("The exact beta.2 product and completed standalone checks are reused from the original run; no product rebuild or standalone regression rerun occurs in this continuation"
                                         if REUSED_BETA2 else "Product rendering changed to correct original-Drippy coexistence drawing order; standalone regressions ran for the changed product"),
            "unitTests": standalone_index.get("unitTests", {}),
            "developmentScenarios": standalone_index.get("clientScenarios", []),
            "productionScenarios": standalone_index.get("productionScenarios", []),
            "sourcePayloadsStaged": standalone_staged,
            "originalStandaloneBytesUnchanged": True})
        if REUSED_BETA2:
            standalone_status.update({"sourceContainerArtifactId": BETA2_ARTIFACT,
                "sourceContainerArtifactName": BETA2_ARTIFACT_NAME,
                "sourceContainerArtifactUrl": BETA2_URL + "/artifacts/" + BETA2_ARTIFACT,
                "sourceContainerZipSha256": BETA2_ZIP_SHA256,
                "sourceContainerIndexSha256": BETA2_INDEX_SHA256,
                "sourceNestedIndexSha256": BETA2_STANDALONE_INDEX_SHA256,
                "sourceContainerOverallStatus": "INCOMPLETE_OR_FAILED",
                "sourceStandaloneStatus": "PASS" if standalone_status["status"] == "PASS" else "NOT_VERIFIED",
                "sourceFailedCoexistenceChecksReused": False})
    for name in ("reuse-manifest.json", "product-build-manifest.json", "beta2-reuse-manifest.json", "baseline-reuse-manifest.json", "dependencies.lock.json", "fixture-manifest.json", "run-summary.json"):
        source = safe(ROOT / "build/drippy-control" / name)
        if source.is_file():
            try:
                copy(source, name)
            except Exception as error:
                issues.append({"scope": "control-report", "file": name, "error": f"{type(error).__name__}: {error}"})
    installation = safe(ROOT / "build/production-smoke/installation.json")
    if installation.is_file():
        try:
            copy(installation, "installation.json")
        except Exception as error:
            issues.append({"scope": "installation-report", "error": f"{type(error).__name__}: {error}"})
    for fixture in ("original-control-background.png", "original-control-logo.png"):
        source = safe(BASE / "fixtures" / fixture)
        if source.is_file():
            try:
                copy(source, "fixtures/" + fixture, "original generated fixture; not a capture")
            except Exception as error:
                issues.append({"scope": "original-fixture", "file": fixture, "error": f"{type(error).__name__}: {error}"})
    try:
        baseline_reuse = read_json(BASELINE_MANIFEST)
        if (baseline_reuse.get("status") != "PASS" or baseline_reuse.get("sourceProvenance") != baseline_provenance()
                or baseline_reuse.get("sourceArtifactId") != BASELINE_ARTIFACT
                or baseline_reuse.get("sourceArtifactZipSha256") != BASELINE_ZIP_SHA256
                or baseline_reuse.get("baselineRerun") is not False
                or baseline_reuse.get("productPresent") is not False):
            raise ValueError("Verified original baseline reuse manifest is missing or inconsistent")
        reused_files = {row["path"]: row for row in baseline_reuse.get("files", [])}
        if len(reused_files) != 17:
            raise ValueError("Verified baseline reuse requires all 17 unchanged payloads")
    except Exception as error:
        issues.append({"scope": "reused-baseline", "error": str(error)})
        baseline_reuse, reused_files = {}, {}
    for scenario in SCENARIOS:
        folder = safe(BASE / scenario / "evidence")
        reused = scenario == "drippy-baseline"
        scenario_origin = baseline_provenance() if reused else provenance()
        scenario_identity = {**scenario_origin, "reused": reused, "productPresent": not reused,
                             "testedProviderJarSha256": PRODUCT_SHA256 if scenario == "menuworks-with-drippy" else DEPENDENCIES[0]["sha256"]}
        if reused:
            scenario_identity.update({"sourceArtifactId": BASELINE_ARTIFACT,
                                      "sourceArtifactUrl": BASELINE_URL + "/artifacts/" + BASELINE_ARTIFACT})
        try:
            outcome = read_json(folder / "control-outcome.json")
            capture = read_json(folder / "bootstrap-capture.json")
            result = read_json(folder / "drippy-result.json")
        except Exception as error:
            issues.append({"scope": scenario, "error": str(error)})
            outcome, capture, result = {}, {}, {}
        outcomes.append({**scenario_identity, "scenario": scenario, "status": outcome.get("status", "NOT_COMPLETED"),
                         "observerStatus": result.get("status", "NOT_RUN"), "captureStatus": capture.get("status", "NOT_CAPTURED"),
                         "checksReported": len(result.get("checks", [])) if isinstance(result.get("checks", []), list) else 0})
        if not folder.is_dir():
            continue
        for source in sorted(folder.iterdir()):
            is_png = source.suffix == ".png" and source.name != "early-capture.tmp.png"
            if not is_png and source.name not in ALLOWED_REPORTS:
                continue
            try:
                record = copy(source, scenario + "/" + source.name, "original screenshot" if is_png else "report")
                record.update(scenario_identity)
                if reused:
                    original = reused_files.get(record["path"], {})
                    if record["sha256"] != original.get("sha256") or record["bytes"] != original.get("bytes"):
                        raise ValueError("Staged baseline bytes differ from the verified original payload")
                if is_png:
                    data = source.read_bytes()
                    if not data.startswith(PNG_SIGNATURE) or len(data) < 24:
                        raise ValueError("Invalid original PNG")
                    width, height = struct.unpack(">II", data[16:24])
                    phase = {"original-drippy-early.png": "original Drippy early bootstrap before handoff",
                             "menuworks-early-with-drippy.png": "Menu Works early bootstrap with the complete original Drippy stack installed"}.get(source.name, "actual game overlay, title, or editor; see scenario report")
                    if reused and source.name.startswith("cold-resource-"):
                        phase = "Intermediate native-overlay capture before final outer drawing; flat red, not visible progress proof"
                    image = {**record, "scenario": scenario, "phase": phase, "width": width, "height": height}
                    if source.name in {"original-drippy-early.png", "menuworks-early-with-drippy.png"}:
                        image["originalHashMatchesCapture"] = record["sha256"] == capture.get("sha256")
                        if not image["originalHashMatchesCapture"]:
                            raise ValueError("Early PNG hash differs from capture report")
                    images.append(image)
            except Exception as error:
                issues.append({"scope": scenario, "file": source.name, "error": str(error)})
    if {row["path"] for row in records if row["path"].startswith("drippy-baseline/")} != set(reused_files):
        issues.append({"scope": "reused-baseline", "error": "One or more verified original baseline payloads were not staged"})
    status = "PASS" if not issues and all(row["status"] == "PASS" for row in outcomes) else "INCOMPLETE_OR_FAILED"
    index = {**provenance(), "status": status, "createdUtc": utc(), "scenarios": outcomes,
             "expectedScenarios": list(SCENARIOS), "files": records, "images": images, "issues": issues,
             "newVerificationScope": ("Only two unfinished coexistence cases with the exact reused beta.2 product and corrected CI observer; the passed 52-test/nine-development/six-packaged standalone verification and original Drippy baseline are carried forward unchanged"
                                      if REUSED_BETA2 else "Fresh beta.2 package, 52 unit tests, nine development scenarios, six standalone packaged scenarios, and two original-Drippy coexistence cases after a product drawing-order correction"
                                      if CURRENT_BUILD else "Only the two unfinished cases: original Drippy selected alongside unchanged Menu Works, and Menu Works selected with that same complete Drippy stack"),
             "standaloneVerification": standalone_status,
             "currentStandaloneVerification": standalone_status if CURRENT_BUILD else {"status": "NOT_APPLICABLE", "see": "standaloneVerification"},
             "reusedBaseline": {"runId": BASELINE_RUN, "harnessCommit": BASELINE_COMMIT,
                 "runUrl": BASELINE_URL, "artifactId": BASELINE_ARTIFACT,
                 "artifactUrl": BASELINE_URL + "/artifacts/" + BASELINE_ARTIFACT,
                 "artifactZipSha256": BASELINE_ZIP_SHA256, "reused": True, "rerun": False,
                 "sourceOverallStatus": baseline_reuse.get("sourceOverallStatus", "NOT_VERIFIED"),
                 "sourceScenarioStatus": baseline_reuse.get("sourceScenarioStatus", "NOT_VERIFIED"),
                 "productPresent": False, "testedProviderJarSha256": DEPENDENCIES[0]["sha256"],
                 "manifest": "baseline-reuse-manifest.json", "visualLimitation": BASELINE_VISUAL_LIMIT},
             "priorVerification": {"runId": PRIOR_RUN, "commit": OLD_PRODUCT_COMMIT, "productSha256": OLD_PRODUCT_SHA256,
                 "productVersion": "0.3.0-beta.1", "runUrl": PRIOR_URL,
                 "artifactUrl": PRIOR_URL + "/artifacts/" + PRIOR_ARTIFACT,
                 "artifactZipSha256": PRIOR_ZIP_SHA256, "unitTests": 52,
                 "developmentScenarios": 9, "productionScenarios": 6, "originalPngs": 137,
                 "historicalOnly": BATCH_MODE, "rerun": False,
                 "equivalentSuitesRerunForChangedProduct": CURRENT_BUILD, "previousCapturesDuplicated": False},
             "headlessTestsInThisRun": (standalone_index.get("unitTests", {"status": "NOT_AVAILABLE", "screenshots": "None; headless tests do not render"})
                                        if CURRENT_BUILD else f"None; the 52 passed beta.2 tests from run {BETA2_RUN} are carried forward unchanged, not rerun"
                                        if REUSED_BETA2 else "None; the previously passed 52 tests are referenced, not rerun"),
             "omitted": ["Original third-party JARs and source", "CI observer JAR", "full logs and profiles",
                         "user or player data", "imported art", "duplicate screenshots from the older standalone Menu Works suite"],
             "limitations": ["Fresh synthetic profiles, not the user's active Unyielding pack",
                             "Original geometric CI images, not a reproduction of imported Teto or other pack art",
                             ("The beta.2 source batch failed in its CI coexistence observer after standalone verification passed. Only the exact product and passed standalone evidence are reused; its failed coexistence result is not treated as passing evidence"
                              if REUSED_BETA2 else "The changed beta.2 product reruns the standalone regressions in this batch; historical beta.1 results do not establish beta.2 behavior"
                              if CURRENT_BUILD else "The Menu Works provider case adds selection-competition coverage; the previous standalone suite is not repeated"),
                             "The original Drippy baseline passed inside a source run whose separate alongside case failed; only that passed baseline is reused",
                             BASELINE_VISUAL_LIMIT]}
    dump(EVIDENCE / "INDEX.json", index)
    lines = ["# Menu Works combined hosted evidence" if BATCH_MODE else "# Original Drippy provider control", "", f"Status: **{status}**", "",
             f"Control run: [{index['runId']}]({index['runUrl']})", f"Harness commit: `{index['harnessCommit']}`", "",
             f"{'Current built product' if CURRENT_BUILD else 'Unchanged product'}: `{PRODUCT_NAME}`", f"Product SHA-256: `{PRODUCT_SHA256 or 'Not yet verified'}`",
             f"Product build commit: `{PRODUCT_COMMIT}`", "",
             f"[Prior completed verification and 137 original captures]({PRIOR_URL}/artifacts/{PRIOR_ARTIFACT})",
             (f"The exact beta.2 product and its 52 passing unit tests, nine passing development cases and six passing packaged cases are reused from [run {BETA2_RUN}]({BETA2_URL}/artifacts/{BETA2_ARTIFACT}). That source batch failed in a separate coexistence observer check after these standalone checks passed. This continuation builds no product and reruns none of those completed checks."
              if REUSED_BETA2 else "The changed beta.2 product requires a new 52-test, nine-development-case and six-packaged-case regression run in this batch. The older results above are history, not verification of the new product."
              if CURRENT_BUILD else "The 52 unit tests, 9 development cases, and 6 Menu Works production cases were not repeated."), "",
             f"The original Drippy baseline is reused unchanged from [run {BASELINE_RUN}]({BASELINE_URL}/artifacts/{BASELINE_ARTIFACT}), harness `{BASELINE_COMMIT}`. Its eight checks passed; that source run failed in a different scenario. No new baseline JVM was launched.",
             "Menu Works was absent from the reused baseline process. Its top-level product hash identifies the delivered JAR, not an installed baseline mod.", ""]
    if BATCH_MODE:
        lines += [f"{'Reused' if REUSED_BETA2 else 'Current'} standalone verification: **{standalone_status['status']}**. [Unchanged standalone index](standalone-verification/INDEX.md).",
                  f"The nested index's `{standalone_index.get('artifactName', 'unavailable')}` names its staging scope. It was not separately uploaded; the downloadable container is `{index['artifactName']}`.", ""]
    lines += ["| Control | Result | Early capture | Source run | Reused |", "|---|---|---|---|---|"]
    for row in outcomes:
        lines.append(f"| {row['scenario']} | {row['status']} | {row['captureStatus']} | [{row['runId']}]({row['runUrl']}) | {row['reused']} |")
    lines += ["", "## Original screenshots", "", "| Scenario / file | Phase | Source run | SHA-256 |", "|---|---|---|---|"]
    for row in images:
        lines.append(f"| [{row['path']}]({row['path']}) | {row['phase']} | [{row['runId']}]({row['runUrl']}) | `{row['sha256']}` |")
    lines += ["", "Early images require actual provider identity/origin and live pre-handoff observations on both sides of the X11 capture, in the same JVM process. Drippy uses its actual running/thread/frame fields; Menu Works uses its actual public diagnostics.",
              BASELINE_VISUAL_LIMIT,
              "Only original procedural geometry is configured for the early artwork. Original third-party binaries, the CI observer, full profiles, and full logs are excluded.",
              ("Headless test screenshots: none; original beta.2 JUnit XML and HTML results are preserved unchanged under standalone-verification/unit-tests/."
               if BATCH_MODE else "Headless test screenshots: none; no headless tests ran in this added control."), ""]
    (EVIDENCE / "INDEX.md").write_text("\n".join(lines), encoding="utf-8")
    reused_images = sum(bool(row["reused"]) for row in images)
    print(f"Staged {len(images) - reused_images} new and {reused_images} unchanged reused captures; overall {status}; baseline was not rerun; current-build={CURRENT_BUILD}, reused-beta.2={REUSED_BETA2}.", flush=True)
    if status != "PASS":
        raise RuntimeError("Control evidence is incomplete or failed; see the staged index and scenario reports")


def main() -> None:
    require_hosted()
    if len(sys.argv) == 2 and sys.argv[1] in {"index", "stage"}:
        stage()
        return
    if len(sys.argv) != 1:
        raise SystemExit("Usage: drippy_control.py [index|stage]")
    summary = {**provenance(), "status": "RUNNING", "startedUtc": utc(), "scenarios": []}
    try:
        for tool in ("java", "xwininfo", "xprop", "import", "identify"):
            if not shutil.which(tool):
                raise ValueError("Required hosted dependency is missing: " + tool)
        product = verify_product()
        summary.update(provenance())
        if not safe(OBSERVER).is_file():
            raise ValueError("The separate CI-only Drippy observer has not been compiled")
        identity = {**provenance(), "status": "PASS", "product": PRODUCT_NAME, "bytes": PRODUCT_BYTES,
                    "sha256": PRODUCT_SHA256, "productRebuilt": CURRENT_BUILD,
                    "observerSha256": digest(OBSERVER), "observerScope": "New CI-only observation, excluded from product and evidence",
                    "priorSuccessfulJobsRerun": False,
                    "standaloneRegressionsRunForChangedProduct": CURRENT_BUILD}
        if REUSED_BETA2:
            dump(ROOT / "build/drippy-control/beta2-reuse-manifest.json", {
                **identity, "sourceKind": "Exact pinned beta.2 product and passed standalone subset of the original failed batch",
                "sourceRunId": BETA2_RUN, "sourceCommit": BETA2_COMMIT,
                "sourceArtifactId": BETA2_ARTIFACT, "sourceArtifactName": BETA2_ARTIFACT_NAME,
                "sourceArtifactUrl": BETA2_URL + "/artifacts/" + BETA2_ARTIFACT,
                "sourceArtifactZipSha256": BETA2_ZIP_SHA256,
                "sourceArchiveDigestScope": "Pinned independently audited original ZIP; extracted container/nested index and payload hashes are verified here",
                "sourceContainerIndexSha256": BETA2_INDEX_SHA256,
                "sourceIndex": "standalone-verification/INDEX.json", "sourceIndexSha256": BETA2_STANDALONE_INDEX_SHA256,
                "sourceOverallStatus": "INCOMPLETE_OR_FAILED", "sourceStandaloneStatus": "PASS",
                "sourceStandaloneFiles": 209, "sourceStandaloneOriginalPngs": 137,
                "unitTestsReused": 52, "developmentScenariosReused": 9, "productionScenariosReused": 6,
                "standaloneRegressionsRerun": False, "sourceFailedCoexistenceChecksReused": False,
                "originalEvidenceBytesUnchanged": True, "newLaunches": list(SCENARIOS[1:]),
                "scope": "Only the CI observer is rebuilt; two unfinished coexistence cases run against the same beta.2 binary. No product rebuild or completed standalone/baseline rerun."})
        elif CURRENT_BUILD:
            dump(ROOT / "build/drippy-control/product-build-manifest.json", {
                **identity, "sourceKind": "Current hosted build and completed standalone regressions",
                "sourceIndex": "standalone-verification/INDEX.json", "sourceIndexSha256": digest(STANDALONE / "INDEX.json"),
                "sourceArtifactSeparatelyUploaded": False, "currentUnitTestsPassed": 52,
                "currentDevelopmentScenariosPassed": 9, "currentProductionScenariosPassed": 6,
                "oldProductUsed": False,
                "reasonForRebuild": "Correct the verified original-Drippy coexistence draw order while preserving title and standalone loading behavior"})
        else:
            dump(ROOT / "build/drippy-control/reuse-manifest.json", {
                **identity, "sourceArtifactId": PRIOR_ARTIFACT,
                "sourceArtifactUrl": PRIOR_URL + "/artifacts/" + PRIOR_ARTIFACT,
                "sourceArtifactZipSha256": PRIOR_ZIP_SHA256})
        # Reuse the exact verified official installer/manifest launcher code;
        # redirect all new installation/profile writes to this control's sandbox.
        launcher.BASE = BASE
        launcher.INSTALL = BASE / "installation"
        launcher.provenance = provenance
        manifests, libraries, assets, asset_index = launcher.setup()
        # The launcher first establishes its guarded disposable-directory marker;
        # importing evidence earlier would make that directory unmarked/nonempty.
        summary["scenarios"].append(reuse_baseline())
        summary["baselineRerun"] = False
        dependencies = download_dependencies()
        fixtures = create_fixtures()
        for scenario in SCENARIOS[1:]:
            summary["scenarios"].append(launch(scenario, manifests, libraries, assets, asset_index,
                                                product, dependencies, fixtures))
        if digest(product) != PRODUCT_SHA256:
            raise ValueError("The verified product source bytes changed during control execution")
        summary["status"] = "PASS"
    except BaseException as error:
        summary["status"] = "FAIL"
        summary["failure"] = f"{type(error).__name__}: {error}"
        raise
    finally:
        summary.update(provenance())
        summary["finishedUtc"] = utc()
        dump(ROOT / "build/drippy-control/run-summary.json", summary)
        stage()


if __name__ == "__main__":
    main()
