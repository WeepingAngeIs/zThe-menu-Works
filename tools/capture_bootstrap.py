"""Observe hosted X11 bootstrap pixels and stage a bounded, original evidence bundle.

This helper never enters a Minecraft profile outside this checkout. It launches the
ordinary Gradle development client; it does not install a mod or change Java timing.
"""
from __future__ import annotations

from datetime import datetime, timezone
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
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
SCENARIOS = {"normal", "restart", "missing", "corrupt", "slow", "bad-layout",
             "loading-missing", "loading-corrupt", "loading-bad-layout"}
BOOTSTRAP_TITLE = "Minecraft: NeoForge Loading..."
FML_SOURCE = ("https://github.com/neoforged/FancyModLoader/blob/"
              "96010059ad23bfcef8be966c1a675a3abe4c8867/earlydisplay/src/main/java/"
              "net/neoforged/fml/earlydisplay/DisplayWindow.java")


def require_hosted() -> None:
    if os.environ.get("GITHUB_ACTIONS") != "true":
        raise SystemExit("This observer is restricted to GitHub Actions; no local client execution.")
    workspace = os.environ.get("GITHUB_WORKSPACE")
    if not workspace or Path(workspace).resolve() != ROOT:
        raise SystemExit("The checkout must be the GitHub Actions workspace.")


def owned(relative: str) -> Path:
    """Refuse symlinks and every destination outside our two disposable directories."""
    parts = Path(relative).parts
    if not parts or parts[0] not in {"build", "run-ci"} or ".." in parts:
        raise ValueError("Evidence paths must stay inside checkout build/ or run-ci/.")
    path = ROOT
    for part in parts:
        path = path / part
        if path.is_symlink():
            raise ValueError("Evidence path contains a symlink: " + relative)
    if not path.resolve().is_relative_to(ROOT / parts[0]):
        raise ValueError("Evidence path escaped its disposable directory.")
    return path


def utc() -> str:
    return datetime.now(timezone.utc).isoformat()


def provenance() -> dict:
    repository = os.environ.get("GITHUB_REPOSITORY", "")
    run_id = os.environ.get("GITHUB_RUN_ID", "")
    sha = os.environ.get("GITHUB_SHA", "")
    return {"repository": repository, "commit": sha, "runId": run_id,
            "runAttempt": os.environ.get("GITHUB_RUN_ATTEMPT", ""),
            "runUrl": f"https://github.com/{repository}/actions/runs/{run_id}",
            "artifactName": f"menu-works-evidence-{run_id}-{sha}"}


def write_json(path: Path, value: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = owned(str(path.relative_to(ROOT)) + ".tmp")
    temporary.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)


def command_text(arguments: list[str], timeout: float = 1.5) -> str:
    completed = subprocess.run(arguments, cwd=ROOT, capture_output=True, text=True,
                               timeout=timeout, check=True,
                               env={**os.environ, "LC_ALL": "C"})
    return completed.stdout


def bootstrap_window() -> str | None:
    listing = command_text(["xwininfo", "-root", "-tree"])
    match = re.search(r'^\s*(0x[0-9a-fA-F]+)\s+"' + re.escape(BOOTSTRAP_TITLE)
                      + r'"(?:\s|:)', listing, re.MULTILINE)
    return match.group(1) if match else None


def window_title(window: str) -> str | None:
    details = command_text(["xwininfo", "-id", window])
    match = re.search(r'Window id:\s+0x[0-9a-fA-F]+\s+"([^"]*)"', details)
    return match.group(1) if match and "Map State: IsViewable" in details else None


def capture_bootstrap(scenario: str) -> int:
    if scenario not in SCENARIOS:
        raise SystemExit("Unknown hosted scenario.")
    for program in ("gradle", "xwininfo", "import", "identify"):
        if not shutil.which(program):
            raise SystemExit("Missing hosted capture dependency: " + program)
    folder = owned(f"build/client-smoke/{scenario}")
    folder.mkdir(parents=True, exist_ok=True)
    candidate = owned(f"build/client-smoke/{scenario}/bootstrap-observation.tmp.png")
    capture = owned(f"build/client-smoke/{scenario}/00-stock-fml-bootstrap.png")
    metadata_path = owned(f"build/client-smoke/{scenario}/bootstrap-capture.json")
    metadata = {**provenance(), "scenario": scenario, "phase": "stock-fml-bootstrap",
                "provider": "fmlearlywindow", "customBootstrapImplemented": False,
                "source": FML_SOURCE, "startedUtc": utc(), "status": "NOT_CAPTURED",
                "captureMethod": "External X11 window pixels; no resize, crop, overlay or retouch",
                "phaseProof": "The exact stock title must remain visible before and after capture",
                "timingModification": "No injected client waits or changed timers; observer overhead is not a benchmark",
                "attempts": 0, "blankFramesRejected": 0, "phaseRacesRejected": 0}
    command = ["gradle", "--no-daemon", "runClient", "-PciSmoke=true",
               "-PciScenario=" + scenario]
    started = time.monotonic()
    process = subprocess.Popen(command, cwd=ROOT, start_new_session=True)
    observed_window = False
    last_observer_error = None
    exit_code = None
    try:
        while process.poll() is None and time.monotonic() - started < 270:
            if metadata["status"] != "CAPTURED":
                try:
                    window = bootstrap_window()
                    if window is not None:
                        observed_window = True
                        before = window_title(window)
                        if before == BOOTSTRAP_TITLE:
                            metadata["attempts"] += 1
                            subprocess.run(["import", "-silent", "-window", window, str(candidate)],
                                           cwd=ROOT, timeout=3, check=True, capture_output=True)
                            after = window_title(window)
                            if after != BOOTSTRAP_TITLE:
                                metadata["phaseRacesRejected"] += 1
                            else:
                                dimensions = command_text(["identify", "-format", "%w %h %k", str(candidate)])
                                width, height, colors = (int(x) for x in dimensions.split())
                                if not (0 < width <= 4096 and 0 < height <= 4096 and colors >= 16):
                                    metadata["blankFramesRejected"] += 1
                                elif candidate.stat().st_size > 24 * 1024 * 1024:
                                    last_observer_error = "Capture exceeded the bounded PNG size."
                                else:
                                    payload = candidate.read_bytes()
                                    if not payload.startswith(b"\x89PNG\r\n\x1a\n"):
                                        raise ValueError("Capture did not produce a PNG.")
                                    candidate.replace(capture)
                                    metadata.update({"status": "CAPTURED", "capturedUtc": utc(),
                                                     "millisecondsFromGradleStart": round((time.monotonic() - started) * 1000),
                                                     "windowId": window, "windowTitleBefore": before,
                                                     "windowTitleAfter": after, "width": width,
                                                     "height": height, "uniqueColors": colors,
                                                     "screenshot": capture.name,
                                                     "sha256": hashlib.sha256(payload).hexdigest()})
                except (OSError, ValueError, subprocess.SubprocessError) as error:
                    # X11 windows can disappear during the handoff. Do not turn a later
                    # screen into supposed bootstrap evidence or interfere with the game.
                    last_observer_error = type(error).__name__
            time.sleep(0.05 if metadata["status"] != "CAPTURED" else 0.2)
        if process.poll() is None:
            metadata["clientTimedOut"] = True
            try:
                os.killpg(process.pid, signal.SIGTERM)
            except ProcessLookupError:
                pass
            try:
                process.wait(timeout=5)
            except subprocess.TimeoutExpired:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait(timeout=5)
        exit_code = process.returncode
    finally:
        if process.poll() is None:
            try:
                os.killpg(process.pid, signal.SIGKILL)
                process.wait(timeout=5)
            except (ProcessLookupError, subprocess.TimeoutExpired):
                pass
        candidate.unlink(missing_ok=True)
        metadata["finishedUtc"] = utc()
        metadata["stockWindowObserved"] = observed_window
        metadata["clientExitCode"] = process.poll()
        if metadata["status"] != "CAPTURED":
            metadata["reason"] = ("Stock window was observed but no nonblank capture completed before handoff."
                                  if observed_window else "Stock bootstrap window was not observed.")
            if last_observer_error:
                metadata["lastObserverErrorType"] = last_observer_error
        write_json(metadata_path, metadata)
    print("Bootstrap evidence:", metadata["status"], flush=True)
    return 0 if exit_code == 0 and metadata["status"] == "CAPTURED" else 1


def image_phase(name: str) -> str:
    if name == "00-stock-fml-bootstrap.png":
        return "stock FML bootstrap in development regression; not custom-provider proof"
    if name.startswith("vanilla-"):
        return "working vanilla title fallback"
    if name.startswith("loading-editor-"):
        return "shared visual editor for the resource-loading phase"
    if name == "loading-reload-returned-title.png":
        return "usable title after a real resource reload"
    if name == "loading-fallback-usable-title.png":
        return "usable custom title after native loading-scene fallback"
    if "loading" in name or "resource" in name:
        return "later game/resource loading"
    if name.startswith("viewport-"):
        return "title viewport and anchored fixture"
    return {"01-cold-title.png": "cold custom title",
            "02-native-options.png": "native options action",
            "fullscreen.png": "title in native fullscreen",
            "windowed-after-fullscreen.png": "title after fullscreen round trip",
            "editor-selected.png": "editor selection and handles",
            "editor-resized.png": "editor after move, rotation and resize",
            "editor-preview.png": "editor preview",
            "edited-title.png": "title after editor Save",
            "restarted-saved-title.png": "saved layout after a separate JVM restart"}.get(name, "original client capture")


def stage_evidence() -> int:
    destination = owned("build/evidence")
    if destination.exists():
        shutil.rmtree(destination)
    destination.mkdir(parents=True)
    records = []
    images = []
    results = []
    production_results = []
    production_captures = {}
    jars = []
    report_issues = []
    unit = {"kind": "headless JUnit", "screenshots": "None: these tests do not render a client",
            "tests": 0, "failures": 0, "errors": 0, "skipped": 0, "suites": 0}
    token_pattern = re.compile(rb"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|"
                               rb"Bearer\s+[A-Za-z0-9_./+=-]{20,})\b|-----BEGIN (?:RSA |OPENSSH )?PRIVATE KEY-----")

    def copy(source: Path, relative: str) -> dict:
        source = owned(str(source.relative_to(ROOT)))
        if not source.is_file() or source.stat().st_size > 32 * 1024 * 1024:
            raise ValueError("Evidence file is missing or exceeds the file cap: " + relative)
        data = source.read_bytes()
        if source.suffix in {".json", ".xml", ".html", ".txt"} and token_pattern.search(data):
            raise ValueError("A credential-shaped value blocked evidence staging: " + relative)
        target = owned("build/evidence/" + relative)
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
        record = {"path": relative, "bytes": len(data), "sha256": hashlib.sha256(data).hexdigest()}
        records.append(record)
        return record

    for source in sorted(owned("build/libs").glob("*.jar")):
        jars.append(copy(source, "libs/" + source.name))
    if owned("build/package-report.json").is_file():
        copy(owned("build/package-report.json"), "package-report.json")
    if owned("build/production-smoke/installation.json").is_file():
        copy(owned("build/production-smoke/installation.json"), "production-smoke/installation.json")
    for source in sorted(owned("build/test-results/test").glob("TEST-*.xml")):
        copy(source, "unit-tests/xml/" + source.name)
        try:
            suite = ET.parse(source).getroot()
        except ET.ParseError:
            report_issues.append({"file": "unit-tests/xml/" + source.name, "issue": "Incomplete or invalid XML"})
            continue
        unit["suites"] += 1
        for key in ("tests", "failures", "errors", "skipped"):
            unit[key] += int(suite.attrib.get(key, "0"))
    report_root = owned("build/reports/tests/test")
    for source in sorted(report_root.rglob("*")):
        if source.is_file() and source.suffix in {".html", ".css", ".js"}:
            copy(source, "unit-tests/html/" + source.relative_to(report_root).as_posix())
    for scenario in sorted(SCENARIOS):
        folder = owned("build/client-smoke/" + scenario)
        loading_captures = {}
        loading_report = owned("build/client-smoke/" + scenario + "/loading-evidence.json")
        if loading_report.is_file():
            try:
                loading_data = json.loads(loading_report.read_text(encoding="utf-8"))
                for session in loading_data.get("sessions", []):
                    for frame in session.get("captures", []):
                        loading_captures[frame.get("file")] = {
                            key: frame.get(key) for key in ("sessionId", "phase", "capture", "actualProgress",
                                                            "customRendered", "reloadIsDone", "overlayClass")}
            except (json.JSONDecodeError, TypeError, AttributeError):
                report_issues.append({"file": "client-smoke/" + scenario + "/loading-evidence.json",
                                      "issue": "Incomplete or invalid loading report"})
        for source in sorted(folder.glob("*")):
            if not source.is_file():
                continue
            accepted_report = source.name in {"result.json", "bootstrap-capture.json", "loading-evidence.json",
                                               "expected-layout.sha256", "expected-loading-layout.sha256"}
            if source.suffix != ".png" and not accepted_report:
                continue
            if source.name.endswith(".tmp.png"):
                continue
            record = copy(source, "client-smoke/" + scenario + "/" + source.name)
            if source.suffix == ".png":
                data = source.read_bytes()
                if data[:8] != b"\x89PNG\r\n\x1a\n":
                    raise ValueError("Invalid original PNG header: " + record["path"])
                width, height = struct.unpack(">II", data[16:24])
                image = {**record, "scenario": scenario, "phase": image_phase(source.name),
                         "width": width, "height": height, "pixelsModified": False,
                         "commit": provenance()["commit"], "runUrl": provenance()["runUrl"],
                         "jarSha256": jars[0]["sha256"] if len(jars) == 1 else None,
                         "executionScope": "Development runClient compiled classes; packaged runtime is verified separately"}
                if source.name in loading_captures:
                    image["loadingObservation"] = loading_captures[source.name]
                    observation = loading_captures[source.name]
                    state = "custom" if observation.get("customRendered") else "native"
                    image["phase"] = f"resource loading: {observation.get('phase')}, {state}, {observation.get('capture')}"
                images.append(image)
            elif source.name == "result.json":
                try:
                    result = json.loads(source.read_text(encoding="utf-8"))
                except json.JSONDecodeError:
                    result = {"status": "INVALID_REPORT"}
                    report_issues.append({"file": record["path"], "issue": "Incomplete or invalid scenario JSON"})
                results.append({"scenario": scenario, "status": result.get("status", "UNKNOWN"),
                                "report": record["path"]})
    production_expected = {"normal", "restart", "missing", "corrupt", "bad-layout", "stock-control"}
    for scenario in sorted(production_expected):
        folder = owned("build/production-smoke/" + scenario)
        result = {}
        result_path = folder / "production-result.json"
        if result_path.is_file():
            try:
                result = json.loads(result_path.read_text(encoding="utf-8"))
            except json.JSONDecodeError:
                report_issues.append({"file": str(result_path.relative_to(ROOT)), "issue": "Invalid production report"})
        observations = {item.get("file"): item for item in result.get("captures", [])}
        title_observations = {item.get("file"): item for item in result.get("titleVisuals", [])}
        opacity_observations = {item.get("file"): item for item in result.get("loadingOpacityVisuals", [])}
        for source in sorted(folder.glob("*")):
            accepted = {"production-result.json", "bootstrap.json", "bootstrap-capture.json",
                        "expected-bootstrap.sha256", "production-log-extract.txt"}
            if not source.is_file() or source.name.endswith(".tmp.png"):
                continue
            if source.suffix != ".png" and source.name not in accepted:
                continue
            record = copy(source, "production-smoke/" + scenario + "/" + source.name)
            if source.suffix == ".png":
                data = source.read_bytes()
                if data[:8] != b"\x89PNG\r\n\x1a\n":
                    raise ValueError("Invalid original production PNG header")
                width, height = struct.unpack(">II", data[16:24])
                phase = {"early-custom.png": "custom early bootstrap before real window handoff",
                         "early-native-fallback.png": "selected custom provider retaining native early fallback",
                         "stock-negative-control.png": "stock provider negative control; NOT custom-provider proof",
                         "bootstrap-editor-edited.png": "shared early-bootstrap visual editor after interaction",
                         "bootstrap-editor-saved.png": "saved early-bootstrap layout in shared editor",
                         "title-after-cold.png": "working title after packaged production cold boot",
                         "title-after-reload.png": "working title after actual production resource reload",
                         "title-after-options.png": "working title after returning from native Options",
                         "native-options.png": "native Options action from packaged title"}.get(source.name, "actual production resource-loading frame")
                image = {**record, "scenario": "production-" + scenario, "phase": phase,
                         "width": width, "height": height, "pixelsModified": False,
                         "executionScope": "Exact packaged JAR; production forgeclient plus excluded CI-only observer",
                         "commit": provenance()["commit"], "runUrl": provenance()["runUrl"],
                         "jarSha256": result.get("jarSha256", jars[0]["sha256"] if len(jars) == 1 else None),
                         "actualProviderName": result.get("actualProviderName"),
                         "customProviderGate": result.get("customProviderGate")}
                if source.name in observations:
                    image["loadingObservation"] = observations[source.name]
                if source.name in title_observations:
                    image["titlePixelObservation"] = title_observations[source.name]
                if source.name in opacity_observations:
                    image["loadingOpacityObservation"] = opacity_observations[source.name]
                images.append(image)
            elif source.name == "production-result.json":
                production_results.append({"scenario": scenario, "status": result.get("status", "UNKNOWN"),
                                           "actualProviderName": result.get("actualProviderName"),
                                           "actualProviderClass": result.get("actualProviderClass"),
                                           "customProviderGate": result.get("customProviderGate"),
                                           "jarSha256": result.get("jarSha256"), "report": record["path"]})
            elif source.name == "bootstrap-capture.json":
                try:
                    captured = json.loads(source.read_text(encoding="utf-8"))
                    original = folder / str(captured.get("screenshot", "__missing__"))
                    production_captures[scenario] = {
                        "status": captured.get("status"), "screenshot": captured.get("screenshot"),
                        "sha256": captured.get("sha256"),
                        "originalHashMatches": original.is_file() and hashlib.sha256(original.read_bytes()).hexdigest() == captured.get("sha256"),
                        "providerSnapshotBeforeCapture": captured.get("providerSnapshotBeforeCapture"),
                        "report": record["path"]}
                except (json.JSONDecodeError, OSError, TypeError):
                    report_issues.append({"file": record["path"], "issue": "Invalid production capture report"})
    if len(images) > 256 or sum(record["bytes"] for record in records) > 256 * 1024 * 1024:
        raise ValueError("Evidence bundle exceeded its count or byte limit.")
    bootstrap = {"status": "NO_CAPTURE_REPORT", "customBootstrapImplemented": False}
    bootstrap_report = owned("build/client-smoke/normal/bootstrap-capture.json")
    if bootstrap_report.is_file():
        try:
            capture_report = json.loads(bootstrap_report.read_text(encoding="utf-8"))
            bootstrap = {key: capture_report.get(key) for key in (
                "status", "provider", "customBootstrapImplemented", "capturedUtc", "screenshot", "sha256",
                "windowTitleBefore", "windowTitleAfter", "stockWindowObserved", "reason", "clientExitCode")}
            original = next((entry for entry in images if entry["scenario"] == "normal"
                             and Path(entry["path"]).name == capture_report.get("screenshot")), None)
            bootstrap["originalPngHashMatchesReport"] = original is not None and original["sha256"] == capture_report.get("sha256")
        except json.JSONDecodeError:
            bootstrap["status"] = "INVALID_CAPTURE_REPORT"
            report_issues.append({"file": "client-smoke/normal/bootstrap-capture.json", "issue": "Invalid bootstrap capture JSON"})
    custom_bootstrap_passed = all(
        any(r["scenario"] == scenario and r["status"] == "PASS" and r.get("customProviderGate") is True for r in production_results)
        and production_captures.get(scenario, {}).get("status") == "CAPTURED"
        and production_captures.get(scenario, {}).get("screenshot") == "early-custom.png"
        and production_captures.get(scenario, {}).get("originalHashMatches") is True
        for scenario in ("normal", "restart"))
    index = {**provenance(), "createdUtc": utc(), "jars": jars, "clientScenarios": results,
             "productionScenarios": production_results,
             "productionBootstrapCaptures": production_captures,
             "unitTests": unit, "screenshots": images, "files": records, "reportIssues": report_issues,
             "expectedClientScenarios": sorted(SCENARIOS),
             "missingClientReports": sorted(SCENARIOS - {result["scenario"] for result in results}),
             "expectedProductionScenarios": sorted(production_expected),
             "missingProductionReports": sorted(production_expected - {result["scenario"] for result in production_results}),
             "execution": "Free GitHub-hosted Ubuntu, Xvfb/Mesa. Development regression and separately labelled production packaged-JAR launches; no live profile install.",
             "jarScope": "One installable JAR: outer early service plus fixed embedded ordinary Menu Works game module. CI observers are excluded. "
                         "Production reports verify actual selected provider, launcher, loaded class bytes, JAR SHA-256 and original captures.",
             "bootstrapCustomization": "VERIFIED_PRODUCTION_CUSTOM_PROVIDER" if custom_bootstrap_passed else "NOT_YET_VERIFIED; inspect production reports",
             "bootstrapEvidence": "Production early-custom PNGs require the custom provider's pre-handoff frame counter and the original early window. Development stock and production stock-control PNGs are labelled controls, never custom proof.",
             "bootstrapCapture": bootstrap,
             "assets": "Original orbit fixture and native Minecraft/NeoForge UI; no user art or imported pack assets",
             "omittedForPrivacy": ["full raw client/Gradle logs (labelled synthetic production extracts are included)", "crash reports", "options and config profiles",
                                   "world saves and player data", "server lists", "imported assets"],
             "captureScope": "Every PNG is an original capture; assertions without captures remain in scenario JSON. "
                             "Viewport screenshots are representative, not a screenshot of every asserted GUI scale.",
             "limitations": ["Original Miku asset and installed full pack were not this fixture.",
                             "Only production early-custom captures establish custom bootstrap; stock controls do not.",
                             "Provider integration is pinned to FML 4.0.44 / NeoForge 21.1.249; private native rendering attachment falls back if its checked contract changes.",
                             "Headless unit checks have no screenshots.",
                             "Hosted software rendering does not establish behavior on every GPU or OS."]}
    write_json(owned("build/evidence/INDEX.json"), index)
    lines = ["# Menu Works hosted evidence", "", f"Run: {index['runUrl']}", "",
             f"Commit: `{index['commit']}`", "", f"Artifact: `{index['artifactName']}`", "",
             "## Exact JAR", ""]
    if jars:
        for jar in jars:
            lines += [f"[{Path(jar['path']).name}]({jar['path']})", "", f"SHA-256: `{jar['sha256']}`", ""]
    else:
        lines += ["No JAR was produced before this run stopped.", ""]
    lines += ["## Original client screenshots", "",
              index["bootstrapEvidence"], "",
              f"Custom bootstrap status: **{index['bootstrapCustomization']}**. Development stock capture: **{bootstrap['status']}**.", "",
              "| Scenario | Original PNG | Phase |", "| --- | --- | --- |"]
    for entry in images:
        lines.append(f"| {entry['scenario']} | [{Path(entry['path']).name}]({entry['path']}) | {entry['phase']} |")
    lines += ["", "Every screenshot's full SHA-256, dimensions, commit, run and JAR binding are in INDEX.json.", "",
              index["execution"], "", index["jarScope"], "",
              "## Reports", "", "| Scenario | Status | Report |", "| --- | --- | --- |"]
    for result in results:
        lines.append(f"| {result['scenario']} | {result['status']} | [result.json]({result['report']}) |")
    lines += ["", "## Exact packaged production reports", "", "| Scenario | Status | Actual provider | Report |",
              "| --- | --- | --- | --- |"]
    for result in production_results:
        lines.append(f"| {result['scenario']} | {result['status']} | {result.get('actualProviderName')} | [production-result.json]({result['report']}) |")
    lines += ["", f"Headless JUnit: {unit['tests']} tests, {unit['failures']} failures, {unit['errors']} errors, "
              f"{unit['skipped']} skipped. No screenshots are applicable to those tests.", "",
              "Labelled extracts from synthetic production logs are included. Full logs, crash reports, profile/config files, worlds/player data, server lists and imported assets are excluded.", "",
              index["captureScope"], "", "## Limits", ""]
    lines += ["- " + value for value in index["limitations"]]
    owned("build/evidence/INDEX.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    owned("build/evidence/SHA256SUMS.txt").write_text(
        "".join(record["sha256"] + "  " + record["path"] + "\n" for record in records), encoding="utf-8")
    print(f"Staged {len(images)} original PNGs, {len(results)} development and {len(production_results)} production reports, {unit['tests']} headless tests.")
    return 0


if __name__ == "__main__":
    require_hosted()
    if len(sys.argv) == 3 and sys.argv[1] == "capture":
        raise SystemExit(capture_bootstrap(sys.argv[2]))
    if len(sys.argv) == 2 and sys.argv[1] == "index":
        raise SystemExit(stage_evidence())
    raise SystemExit("Usage: capture_bootstrap.py capture <scenario> | index")
