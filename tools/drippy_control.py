"""Hosted-only original Drippy control using the unchanged, previously tested JAR.

Only the two unfinished coexistence processes run. The passed original Drippy
baseline is copied byte-for-byte with its original run identity. The existing
unit, development and Menu Works suites are not rerun or relabelled.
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
PRODUCT_NAME = "the-menu-works-neoforge-1.21.1-0.3.0-beta.1.jar"
PRODUCT_SHA256 = "241aa08b7de1cd66ff69e2927f7adb61aec645425419ab46ac25a382925e1868"
PRODUCT_BYTES = 193666
PRODUCT_COMMIT = "d68c9ba8bea14d8fb6ac6107ca5d7f9349dd6f3c"
PRIOR_RUN = "46610192794"
PRIOR_ARTIFACT = "15467454615"
PRIOR_ZIP_SHA256 = "5d950ca1e390157a456e7a64eca2a71f7bb967483242a129ec1e59c96f513942"
REPOSITORY = "WeepingAngeIs/zThe-menu-Works"
PRIOR_URL = f"https://github.com/{REPOSITORY}/actions/runs/{PRIOR_RUN}"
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
            "artifactName": f"menu-works-drippy-control-{run_id}-{sha}",
            "productCommit": PRODUCT_COMMIT, "productSha256": PRODUCT_SHA256,
            "productOriginalRunId": PRIOR_RUN}


def verify_product() -> Path:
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
            "productCommit": PRODUCT_COMMIT, "productSha256": PRODUCT_SHA256,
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
                "productIdentityScope": "Top-level Menu Works identity describes the reused deliverable; it was absent from the original Drippy baseline process",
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


def prepare(scenario: str, product: Path, dependencies: list[Path], fixtures: list[Path]) -> tuple[Path, Path, str]:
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
        saved = safe(BASE / "drippy-menuworks/config/themenuworks/loading-layout.json")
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
           product: Path, dependencies: list[Path], fixtures: list[Path]) -> dict:
    game, evidence, title = prepare(scenario, product, dependencies, fixtures)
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
                    "-Dthemenuworks.expectedSha256=" + PRODUCT_SHA256]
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
                "scope": ("Menu Works selected with the complete original Drippy stack still installed; original built-in fixture"
                          if selected_menuworks else "Original Drippy 3.1.5 early renderer using explicitly labelled original procedural CI assets"),
                "artificialClientPause": False, "attempts": 0, "phaseRacesRejected": 0,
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
              and metadata["status"] == "CAPTURED" and provider == expected_provider and product_unchanged)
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
    def copy(source: Path, relative: str, kind: str = "report") -> dict:
        source = safe(source)
        if not source.is_file() or source.stat().st_size > 32 * 1024 * 1024:
            raise ValueError("Evidence file is absent or exceeds its size limit")
        data = source.read_bytes()
        if source.suffix in {".json", ".txt"} and re.search(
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
        copy(product, "libs/" + product.name, "unchanged previously tested product JAR")
    except (OSError, ValueError) as error:
        issues.append({"scope": "reused-product", "error": str(error)})
    for name in ("reuse-manifest.json", "baseline-reuse-manifest.json", "dependencies.lock.json", "fixture-manifest.json", "run-summary.json"):
        source = safe(ROOT / "build/drippy-control" / name)
        if source.is_file():
            copy(source, name)
    installation = safe(ROOT / "build/production-smoke/installation.json")
    if installation.is_file():
        copy(installation, "installation.json")
    for fixture in ("original-control-background.png", "original-control-logo.png"):
        source = safe(BASE / "fixtures" / fixture)
        if source.is_file():
            copy(source, "fixtures/" + fixture, "original generated fixture; not a capture")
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
    except (OSError, ValueError) as error:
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
        except (OSError, ValueError) as error:
            issues.append({"scope": scenario, "error": str(error)})
            outcome, capture, result = {}, {}, {}
        outcomes.append({**scenario_identity, "scenario": scenario, "status": outcome.get("status", "NOT_COMPLETED"),
                         "observerStatus": result.get("status", "NOT_RUN"), "captureStatus": capture.get("status", "NOT_CAPTURED"),
                         "checksReported": len(result.get("checks", []))})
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
            except (OSError, ValueError) as error:
                issues.append({"scope": scenario, "file": source.name, "error": str(error)})
    if {row["path"] for row in records if row["path"].startswith("drippy-baseline/")} != set(reused_files):
        issues.append({"scope": "reused-baseline", "error": "One or more verified original baseline payloads were not staged"})
    status = "PASS" if not issues and all(row["status"] == "PASS" for row in outcomes) else "INCOMPLETE_OR_FAILED"
    index = {**provenance(), "status": status, "createdUtc": utc(), "scenarios": outcomes,
             "expectedScenarios": list(SCENARIOS), "files": records, "images": images, "issues": issues,
             "newVerificationScope": "Only the two unfinished cases: original Drippy selected alongside unchanged Menu Works, and Menu Works selected with that same complete Drippy stack",
             "reusedBaseline": {"runId": BASELINE_RUN, "harnessCommit": BASELINE_COMMIT,
                 "runUrl": BASELINE_URL, "artifactId": BASELINE_ARTIFACT,
                 "artifactUrl": BASELINE_URL + "/artifacts/" + BASELINE_ARTIFACT,
                 "artifactZipSha256": BASELINE_ZIP_SHA256, "reused": True, "rerun": False,
                 "sourceOverallStatus": baseline_reuse.get("sourceOverallStatus", "NOT_VERIFIED"),
                 "sourceScenarioStatus": baseline_reuse.get("sourceScenarioStatus", "NOT_VERIFIED"),
                 "productPresent": False, "testedProviderJarSha256": DEPENDENCIES[0]["sha256"],
                 "manifest": "baseline-reuse-manifest.json", "visualLimitation": BASELINE_VISUAL_LIMIT},
             "priorVerification": {"runId": PRIOR_RUN, "commit": PRODUCT_COMMIT, "runUrl": PRIOR_URL,
                 "artifactUrl": PRIOR_URL + "/artifacts/" + PRIOR_ARTIFACT,
                 "artifactZipSha256": PRIOR_ZIP_SHA256, "unitTests": 52,
                 "developmentScenarios": 9, "productionScenarios": 6, "originalPngs": 137,
                 "rerun": False, "previousCapturesDuplicated": False},
             "headlessTestsInThisRun": "None; the previously passed 52 tests are referenced, not rerun",
             "omitted": ["Original third-party JARs and source", "CI observer JAR", "full logs and profiles",
                         "user or player data", "imported art", "duplicate screenshots from the older standalone Menu Works suite"],
             "limitations": ["Fresh synthetic profiles, not the user's active Unyielding pack",
                             "Original geometric CI images, not a reproduction of imported Teto or other pack art",
                             "The Menu Works provider case adds selection-competition coverage; the previous standalone suite is not repeated",
                             "The original Drippy baseline passed inside a source run whose separate alongside case failed; only that passed baseline is reused",
                             BASELINE_VISUAL_LIMIT]}
    dump(EVIDENCE / "INDEX.json", index)
    lines = ["# Original Drippy provider control", "", f"Status: **{status}**", "",
             f"Control run: [{index['runId']}]({index['runUrl']})", f"Harness commit: `{index['harnessCommit']}`", "",
             f"Unchanged product: `{PRODUCT_NAME}`", f"Product SHA-256: `{PRODUCT_SHA256}`",
             f"Product build commit: `{PRODUCT_COMMIT}`", "",
             f"[Prior completed verification and 137 original captures]({PRIOR_URL}/artifacts/{PRIOR_ARTIFACT})",
             "The 52 unit tests, 9 development cases, and 6 Menu Works production cases were not repeated.", "",
             f"The original Drippy baseline is reused unchanged from [run {BASELINE_RUN}]({BASELINE_URL}/artifacts/{BASELINE_ARTIFACT}), harness `{BASELINE_COMMIT}`. Its eight checks passed; that source run failed in a different scenario. No new baseline JVM was launched.",
             "Menu Works was absent from the reused baseline process. Its top-level product hash identifies the delivered JAR, not an installed baseline mod.", "",
             "| Control | Result | Early capture | Source run | Reused |", "|---|---|---|---|---|"]
    for row in outcomes:
        lines.append(f"| {row['scenario']} | {row['status']} | {row['captureStatus']} | [{row['runId']}]({row['runUrl']}) | {row['reused']} |")
    lines += ["", "## Original screenshots", "", "| Scenario / file | Phase | Source run | SHA-256 |", "|---|---|---|---|"]
    for row in images:
        lines.append(f"| [{row['path']}]({row['path']}) | {row['phase']} | [{row['runId']}]({row['runUrl']}) | `{row['sha256']}` |")
    lines += ["", "Early images require actual provider identity/origin and live pre-handoff observations on both sides of the X11 capture, in the same JVM process. Drippy uses its actual running/thread/frame fields; Menu Works uses its actual public diagnostics.",
              BASELINE_VISUAL_LIMIT,
              "Only original procedural geometry is configured for the early artwork. Original third-party binaries, the CI observer, full profiles, and full logs are excluded.",
              "Headless test screenshots: none; no headless tests ran in this added control.", ""]
    (EVIDENCE / "INDEX.md").write_text("\n".join(lines), encoding="utf-8")
    reused_images = sum(bool(row["reused"]) for row in images)
    print(f"Staged {len(images) - reused_images} new and {reused_images} unchanged reused captures; overall {status}; baseline and previous suites were not rerun.", flush=True)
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
        if not safe(OBSERVER).is_file():
            raise ValueError("The separate CI-only Drippy observer has not been compiled")
        dump(ROOT / "build/drippy-control/reuse-manifest.json", {
            **provenance(), "status": "PASS", "product": PRODUCT_NAME, "bytes": PRODUCT_BYTES,
            "sha256": PRODUCT_SHA256, "sourceArtifactId": PRIOR_ARTIFACT,
            "sourceArtifactUrl": PRIOR_URL + "/artifacts/" + PRIOR_ARTIFACT,
            "sourceArtifactZipSha256": PRIOR_ZIP_SHA256, "productRebuilt": False,
            "observerSha256": digest(OBSERVER), "observerScope": "New CI-only observation, excluded from product and evidence",
            "priorSuitesRerun": False})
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
            raise ValueError("The original product source bytes changed during control execution")
        summary["status"] = "PASS"
    except BaseException as error:
        summary["status"] = "FAIL"
        summary["failure"] = f"{type(error).__name__}: {error}"
        raise
    finally:
        summary["finishedUtc"] = utc()
        dump(ROOT / "build/drippy-control/run-summary.json", summary)
        stage()


if __name__ == "__main__":
    main()
