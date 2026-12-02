"""Focused hosted sound coexistence, reusing both approved production JARs.

No user profile, songpack, microphone, world, private download, or game source
folder is used. Only this job's virtual PulseAudio sink monitor is recorded.
"""
from __future__ import annotations

import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import time
import wave

import drippy_control as upstream
import production_acceptance as launcher
from capture_bootstrap import ROOT, require_hosted, utc

BASE = ROOT / "run-audio"
OUT = ROOT / "build/audio-evidence"
PRIOR = ROOT / "build/reused-green-menuworks"
MUSIC_SOURCE = ROOT / "build/reused-crmp"
PRODUCT_NAME = "the-menu-works-neoforge-1.21.1-0.3.0-beta.2.jar"
PRODUCT_HASH = "d8a03c63608800d4566047f697ad6c52c387acca0f63b8de3ca35c59556e3404"
PRODUCT_COMMIT = "f6f48a930d44d2d2b7336e6f466fe3e7b03f3236"
MUSIC_NAME = "cobblemon-reactive-music-presets-0.1.0-beta.2.jar"
MUSIC_HASH = "ff450e9f8a81cb6d1fb080cf37f179e2d3b4b193ce4ff6efe0888cde248b2c04"
MUSIC_COMMIT = "fb86ebd759ea110932e7a0641b84aa5d00a14d11"
PRIOR_INDEX_HASH = "107fd2e9ef81df742fe6b5cf4c04087dc31c71c1f66a74d734d756feb58f677b"
SCENARIOS = ("baseline-dual", "menuworks-single-owner", "menuworks-dual")
OBSERVER = ROOT / "build/audio-acceptance/menu-works-audio-observer.jar"


def safe(path: Path) -> Path:
    path = path.absolute()
    if ".." in path.parts or not any(path.is_relative_to(p) for p in (BASE, ROOT / "build")):
        raise ValueError("Audio fixture path escaped checkout-owned directories")
    for parent in (path, *path.parents):
        if parent == ROOT:
            break
        if parent.is_symlink():
            raise ValueError("Refusing a symbolic link in a fixture path")
    return path


def digest(path: Path) -> str:
    if path.stat().st_size > 32 * 1024 * 1024:
        raise ValueError("Evidence input exceeded its bound")
    return hashlib.sha256(path.read_bytes()).hexdigest()


def dump(path: Path, value) -> None:
    safe(path).parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_suffix(path.suffix + ".tmp")
    temporary.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")
    temporary.replace(path)


def read(path: Path):
    safe(path)
    if path.stat().st_size > 8 * 1024 * 1024:
        raise ValueError("JSON exceeded its bound")
    return json.loads(path.read_text(encoding="utf-8"))


def provenance() -> dict:
    run = os.environ["GITHUB_RUN_ID"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
            "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
            "harnessCommit": os.environ["GITHUB_SHA"], "productCommit": PRODUCT_COMMIT,
            "productFile": PRODUCT_NAME, "productSha256": PRODUCT_HASH,
            "artifactName": f"menu-works-audio-evidence-{run}-{os.environ['GITHUB_SHA']}"}


def verified_inputs() -> tuple[Path, Path, dict]:
    if digest(PRIOR / "INDEX.json") != PRIOR_INDEX_HASH:
        raise ValueError("Prior green evidence index differs from frozen run 46816977913")
    index = read(PRIOR / "INDEX.json")
    if index["status"] != "PASS" or index["productSha256"] != PRODUCT_HASH:
        raise ValueError("Prior evidence is not the passed beta.2 batch")
    for row in index["files"]:
        path = safe(PRIOR / row["path"])
        if not path.resolve().is_relative_to(PRIOR) or digest(path) != row["sha256"]:
            raise ValueError("A reused original evidence payload differs: " + row["path"])
    product = PRIOR / "libs" / PRODUCT_NAME
    if product.stat().st_size != 193690 or digest(product) != PRODUCT_HASH:
        raise ValueError("Menu Works is not the exact approved candidate")
    music = MUSIC_SOURCE / "build/libs" / MUSIC_NAME
    if music.stat().st_size != 950141 or digest(music) != MUSIC_HASH:
        raise ValueError("Music dependency is not the exact authorized beta.2")
    dump(ROOT / "build/audio-control/inputs.json", {**provenance(), "status": "PASS",
        "priorMenuWorksRun": "46816977913", "priorMenuWorksArtifact": "15572493872", "priorIndexSha256": PRIOR_INDEX_HASH,
        "priorFilesVerified": len(index["files"]), "rerunPriorCases": False,
        "music": {"repository": "WeepingAngeIs/zC-R-M", "file": MUSIC_NAME, "bytes": 950141,
                  "sha256": MUSIC_HASH, "productCommit": MUSIC_COMMIT, "verifiedRun": "46736208923", "artifactId": "15535283061"}})
    return product, music, index


def fixtures() -> Path:
    directory = safe(BASE / "original-audio")
    directory.mkdir(parents=True)
    records = []
    for name, frequency in (("crmp-440", 440), ("fancy-660", 660), ("vanilla-997", 997)):
        target = directory / (name + ".ogg")
        subprocess.run(["ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error", "-f", "lavfi", "-i",
                        f"sine=frequency={frequency}:sample_rate=48000:duration=180", "-af", "volume=0.7",
                        "-c:a", "libvorbis", "-q:a", "4", str(target)], check=True, timeout=30)
        records.append({"file": target.name, "frequencyHz": frequency, "seconds": 180,
                        "bytes": target.stat().st_size, "sha256": digest(target)})
    dump(ROOT / "build/audio-control/fixture-manifest.json", {**provenance(), "license": "CC0-1.0",
        "creator": "Original procedural mathematical sine fixtures authored for this repository",
        "source": "tools/audio_control.py:fixtures", "noImportedSamplesOrMelody": True, "files": records,
        "scope": "Input fixtures, not recordings or screenshots; generated only on the hosted runner"})
    return directory


def prepare(scenario: str, product: Path, music: Path, dependencies: list[Path], audio: Path) -> tuple[Path, Path]:
    game = safe(BASE / scenario)
    if game.exists():
        raise ValueError("Refusing to duplicate a scenario in the same run")
    (game / "mods").mkdir(parents=True)
    for source in [*dependencies, OBSERVER, music, *([] if scenario == "baseline-dual" else [product])]:
        shutil.copyfile(source, game / "mods" / source.name)
    config = game / "config"
    (config / "fancymenu").mkdir(parents=True)
    (config / "audio-fixture").mkdir()
    shutil.copyfile(audio / "fancy-660.ogg", config / "audio-fixture/fancy-660.ogg")
    track = "" if scenario == "menuworks-single-owner" else "/config/audio-fixture/fancy-660.ogg"
    (config / "fancymenu/options.txt").write_text("##[tutorial]\nB:show_welcome_screen = 'false';\n"
        "##[global_customizations]\nS:global_menu_music_tracks = '" + track + "';\n", encoding="utf-8")
    provider = "drippy_early_window" if scenario == "baseline-dual" else "menuworks_early"
    (config / "fml.toml").write_text(f'earlyWindowControl = true\nearlyWindowProvider = "{provider}"\n'
        'earlyWindowWidth = 1280\nearlyWindowHeight = 720\nearlyWindowMaximized = false\n', encoding="utf-8")
    pack = game / "resourcepacks/menuworks-audio-ci"
    dump(pack / "pack.mcmeta", {"pack": {"pack_format": 34, "description": "Original CC0 synthetic audio CI fixture"}})
    for namespace, event, file in (("crmp", "menu", "crmp-440"), ("minecraft", "music.menu", "vanilla-997")):
        dump(pack / "assets" / namespace / "sounds.json", {event: {"replace": True, "sounds": [{"name": "menuworks_audio:" + file, "stream": True}]}})
        sound = pack / "assets/menuworks_audio/sounds" / (file + ".ogg")
        sound.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(audio / (file + ".ogg"), sound)
    (game / "options.txt").write_text("\n".join([
        'resourcePacks:["vanilla","mod_resources","file/menuworks-audio-ci"]', 'incompatibleResourcePacks:[]',
        "onboardAccessibility:false", "guiScale:2", "fullscreen:false", "enableVsync:false", "maxFps:60",
        "overrideWidth:1280", "overrideHeight:720", "pauseOnLostFocus:false", "tutorialStep:none", "narrator:0",
        "soundCategory_master:0.8", "soundCategory_music:0.8", "soundCategory_ui:0.0", ""]), encoding="utf-8")
    evidence = game / "evidence"; evidence.mkdir()
    dump(evidence / "fixture-scope.json", {**provenance(), "scenario": scenario, "productInstalled": scenario != "baseline-dual",
        "musicSha256": MUSIC_HASH, "fancyMusicConfigured": bool(track), "selectedProvider": provider,
        "allOriginalLoadingModsRemainInstalled": True, "configurationScope": "Fresh disposable fixture only",
        "packSha256": {str(p.relative_to(pack)): digest(p) for p in sorted(pack.rglob("*")) if p.is_file()}})
    return game, evidence


def pcm_analysis(path: Path) -> dict:
    import numpy as np
    with wave.open(str(path), "rb") as reader:
        if reader.getnchannels() != 1 or reader.getsampwidth() != 2 or reader.getframerate() != 48000:
            raise ValueError("Unexpected PCM capture format")
        samples = np.frombuffer(reader.readframes(reader.getnframes()), dtype="<i2").astype(np.float64) / 32768
    if not 115000 <= len(samples) <= 125000:
        raise ValueError("Sink recording duration differs from requested 2.5 seconds")
    # Ignore sink start buffering, then use a Hann-window FFT and a small band
    # around each original fixture frequency. Report raw measurements as well.
    data = samples[24000:]; window = np.hanning(len(data)); spectrum = np.abs(np.fft.rfft(data * window)) * 2 / window.sum()
    frequencies = np.fft.rfftfreq(len(data), 1 / 48000)
    amplitudes = {str(f): float(spectrum[np.abs(frequencies - f) <= 2].max()) for f in (440, 660, 997)}
    present = {key: value >= 0.0005 for key, value in amplitudes.items()}
    return {"format": "48000 Hz mono PCM s16le", "seconds": len(samples) / 48000,
            "rms": float(np.sqrt(np.mean(data * data))), "peak": float(np.abs(data).max()),
            "clippedSamples": int(np.count_nonzero(np.abs(data) >= .999)), "toneAmplitude": amplitudes,
            "tonePresent": present, "presenceThreshold": 0.0005, "sha256": digest(path),
            "method": "Hann FFT peak within +/-2 Hz after first 0.5 seconds; original independent frequencies only",
            "scope": "Actual playback captured from this job's isolated virtual output sink; no microphone or human listening"}


def record(evidence: Path, request: dict) -> None:
    name = request["name"]
    if not re.fullmatch(r"[a-z-]{1,48}", name):
        raise ValueError("Invalid capture request name")
    path = evidence / (name + ".wav")
    began = time.time_ns() // 1_000_000
    subprocess.run(["ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error", "-f", "pulse", "-i",
                    "menuworks_ci.monitor", "-t", "2.5", "-ac", "1", "-ar", "48000", "-c:a", "pcm_s16le", str(path)],
                   check=True, timeout=12)
    analysis = pcm_analysis(path)
    dump(evidence / (name + ".pcm.json"), {**provenance(), **request, **analysis, "captureStartedEpochMillis": began,
         "captureEndedEpochMillis": time.time_ns() // 1_000_000})
    dump(evidence / (name + ".ack.json"), {"status": "CAPTURED", "file": path.name, "sha256": analysis["sha256"],
         "startedEpochMillis": began, "endedEpochMillis": time.time_ns() // 1_000_000})


def launch(scenario: str, setup, product: Path, music: Path, dependencies: list[Path], audio: Path) -> dict:
    manifests, libraries, assets, asset_index = setup
    game, evidence = prepare(scenario, product, music, dependencies, audio)
    values = {"auth_player_name": "MenuWorksAudioCI", "version_name": launcher.VERSION, "game_directory": str(game),
              "auth_uuid": "00000000-0000-4000-8000-000000000000", "auth_access_token": "0", "clientid": "0", "auth_xuid": "0",
              "user_type": "legacy", "version_type": "release", "assets_index_name": asset_index, "assets_root": str(assets),
              "launcher_name": "MenuWorksHostedAudioFixture", "launcher_version": "1", "natives_directory": str(launcher.INSTALL / "natives"),
              "library_directory": str(launcher.INSTALL / "libraries"), "classpath_separator": os.pathsep, "classpath": os.pathsep.join(libraries)}
    main_class = manifests[-1]["mainClass"]; game_args = launcher.arguments(manifests, "game", values)
    if main_class != "cpw.mods.bootstraplauncher.BootstrapLauncher" or "forgeclient" not in game_args:
        raise ValueError("Expected actual packaged production entry point")
    command = ["java", "-Xmx3G", "-Dthemenuworks.audio.scenario=" + scenario, "-Dthemenuworks.audio.output=" + str(evidence),
               "-Dthemenuworks.audio.product=" + str(game / "mods" / PRODUCT_NAME)]
    command += launcher.arguments(manifests, "jvm", values) + [main_class] + game_args
    environment = dict(os.environ)
    for name in ("MOD_CLASSES", "MOD_FOLDERS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"):
        environment.pop(name, None)
    started = time.monotonic(); captured = set(); peak_rss = 0; error = None
    with (game / "production.log").open("w", encoding="utf-8") as log:
        process = subprocess.Popen(command, cwd=game, env=environment, stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
        try:
            while process.poll() is None and time.monotonic() - started < 260:
                peak_rss = max(peak_rss, upstream.resident_kib(process.pid))
                request_path = evidence / "capture-request.json"
                if request_path.is_file():
                    request = read(request_path)
                    if request["name"] not in captured:
                        record(evidence, request); captured.add(request["name"])
                time.sleep(.12)
            if process.poll() is None:
                raise RuntimeError("Hosted audio scenario timed out")
        except Exception as failure:
            error = f"{type(failure).__name__}: {failure}"
        finally:
            upstream.terminate(process)
    lines = (game / "production.log").read_text(encoding="utf-8", errors="replace").splitlines()
    selected = [line for line in lines if re.search(r"MenuWorksAudio|themenuworks|crmp|CRMP|OpenAL|Sound engine|ERROR|Exception|Caused by:", line)]
    excerpt = "Disposable synthetic client log extract; unrelated identity/launcher logs excluded.\n" + "\n".join(selected[-350:]) + "\n"
    excerpt = re.sub(r"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+\S+)", "[REDACTED]", excerpt)
    (evidence / "production-log-extract.txt").write_text(excerpt, encoding="utf-8")
    observer = read(evidence / "observer-result.json") if (evidence / "observer-result.json").is_file() else {}
    pcm = [read(path) for path in sorted(evidence.glob("*.pcm.json"))]
    errors = [error] if error else []
    if process.returncode != 0 or observer.get("status") != "PASS":
        errors.append("Production client or observer failed")
    wanted = {"native-title"} if scenario == "baseline-dual" else {"native-title", "title-editor", "editor-preview", "custom-title", "native-options", "after-resource-reload", "vanilla-suppressed", "vanilla-fallback"}
    if {row["name"] for row in pcm} != wanted:
        errors.append("Missing required actual output recordings")
    for row in pcm:
        if not row["tonePresent"]["440"] or row["tonePresent"]["997"] or row["clippedSamples"]:
            errors.append("CRMP fixture absent, vanilla leaked or PCM clipped: " + row["name"])
        if row["tonePresent"]["660"] != (scenario != "menuworks-single-owner"):
            errors.append("Observed FancyMenu fixture differs from frozen configuration: " + row["name"])
    # Correlate independent engine observations with each bounded recording,
    # rather than inferring voice counts from a tone's amplitude alone.
    samples = read(evidence / "channel-samples.json") if (evidence / "channel-samples.json").is_file() else []
    channel_checks = []
    for row in pcm:
        relevant = [sample for sample in samples if row["captureStartedEpochMillis"] + 500 <= sample["epochMillis"] <= row["captureEndedEpochMillis"]]
        voice_counts = [sum(item.get("class") == "dev.anya.crmp.client.MusicVoice" for item in sample["playing"]) for sample in relevant]
        fancy_counts = [sum(item.get("owner") == "FancyMenu direct OpenAL" for item in sample["playing"]) for sample in relevant]
        other_counts = [sum(item.get("owner") == "Minecraft SoundManager" and item.get("class") != "dev.anya.crmp.client.MusicVoice" for item in sample["playing"]) for sample in relevant]
        okay = len(relevant) >= 20 and min(voice_counts, default=0) == max(voice_counts, default=0) == 1 and max(other_counts, default=1) == 0
        okay = okay and min(fancy_counts, default=-1) == max(fancy_counts, default=-1) == int(scenario != "menuworks-single-owner")
        channel_checks.append({"recording": row["name"], "samples": len(relevant), "status": "PASS" if okay else "FAIL",
                               "maximumCrmpVoices": max(voice_counts, default=0), "maximumFancyVoices": max(fancy_counts, default=0),
                               "maximumOtherMinecraftMusicVoices": max(other_counts, default=0)})
        if not okay: errors.append("Actual playing-source ownership differs during recording: " + row["name"])
    dump(evidence / "channel-ownership-checks.json", {**provenance(), "checks": channel_checks})
    result = {**provenance(), "scenario": scenario, "status": "PASS" if not errors else "FAIL", "errors": errors,
              "observerStatus": observer.get("status", "MISSING"), "clientExitCode": process.returncode,
              "recordings": len(pcm), "originalScreenshots": len(list(evidence.glob("*.png"))),
              "coexistence": "NOT_ESTABLISHED" if errors else "SINGLE_MUSIC_OWNER" if scenario == "menuworks-single-owner" else "OBSERVED_DUAL_MUSIC_OWNERSHIP",
              "elapsedMilliseconds": round((time.monotonic() - started) * 1000), "peakObservedResidentKiB": peak_rss,
              "memoryScope": "Whole client JVM sampled RSS, not mod-only memory", "unchangedProduct": scenario == "baseline-dual" or digest(game / "mods" / PRODUCT_NAME) == PRODUCT_HASH}
    dump(evidence / "outcome.json", result); print(json.dumps(result), flush=True)
    if errors:
        print("\n".join(lines[-100:]), flush=True)
    return result


def index() -> None:
    require_hosted(); OUT.mkdir(parents=True, exist_ok=True)
    issues = []; reused = False
    try:
        product, music, prior_index = verified_inputs()
        target = OUT / "reused-green-46816977913"
        if not target.exists():
            for relative in [row["path"] for row in prior_index["files"]] + ["INDEX.json", "INDEX.md"]:
                destination = safe(target / relative); destination.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(safe(PRIOR / relative), destination)
        (OUT / "libs").mkdir(exist_ok=True); shutil.copyfile(product, OUT / "libs" / PRODUCT_NAME); reused = True
    except Exception as failure:
        issues.append("Prior evidence/input verification: " + str(failure))
    for source in (ROOT / "build/audio-control").glob("*.json"):
        shutil.copyfile(source, OUT / source.name)
    source = ROOT / "build/drippy-control/dependencies.lock.json"
    if source.is_file(): shutil.copyfile(source, OUT / "original-dependencies.lock.json")
    source = ROOT / "build/production-smoke/installation.json"
    if source.is_file(): shutil.copyfile(source, OUT / "production-installation.json")
    outcomes = []
    for scenario in SCENARIOS:
        source = BASE / scenario / "evidence"
        if not source.is_dir():
            issues.append("No run evidence for " + scenario); continue
        for path in sorted(source.iterdir()):
            if path.is_symlink() or path.suffix not in {".json", ".png", ".wav", ".txt"} or path.stat().st_size > 8 * 1024 * 1024:
                continue
            if path.name in {"capture-request.json"} or path.name.endswith(".ack.json"):
                continue
            destination = safe(OUT / scenario / path.name); destination.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(path, destination)
        outcome = read(source / "outcome.json") if (source / "outcome.json").is_file() else {"scenario": scenario, "status": "MISSING"}
        outcomes.append(outcome)
        if outcome["status"] != "PASS": issues.append("Scenario did not pass: " + scenario)
    records = [{"path": str(path.relative_to(OUT)), "bytes": path.stat().st_size, "sha256": digest(path)}
               for path in sorted(OUT.rglob("*")) if path.is_file() and path.name not in {"AUDIO-INDEX.json", "AUDIO-INDEX.md"}]
    status = "INCOMPLETE_OR_FAILED" if issues else "PASS_WITH_KNOWN_EXTERNAL_MUSIC_CONFLICT"
    result = {**provenance(), "status": status, "createdUtc": utc(), "scenarios": outcomes, "issues": issues, "files": records,
              "reusedGreenEvidence": reused, "reusedRun": "46816977913", "reusedOriginalCaptures": 176 if reused else 0,
              "newOriginalCaptures": sum(row.get("originalScreenshots", 0) for row in outcomes),
              "headlessChecks": "No new product unit tests; prior 52 green tests retained with their original logs and no screenshots",
              "finding": "If all checks pass, independent 440/660 Hz output establishes that the configured FancyMenu track and CRMP overlap with AND without Menu Works; the no-Fancy-track disposable control retains a single owner through editor/title/reload/fallback",
              "limits": ["Synthetic menu-only fixture, not the user's private Unyielding profile or music pack",
                         "Virtual PulseAudio output and OpenAL telemetry, not physical speakers or a human listening test",
                         "No Cobblemon world/battle launched; the exact CRMP standalone menu dependency needs no Cobblemon/Kotlin",
                         "No new early-window visual claim; prior actual-provider captures are reused with their source run",
                         "Both product JARs and all title/loading implementation are unchanged; only CI instrumentation added"],
              "excluded": ["CRMP binary", "third-party dependency binaries", "CI observer binary", "full profiles/logs", "player data", "private assets", "microphone audio"]}
    dump(OUT / "AUDIO-INDEX.json", result)
    text = ["# Menu Works focused audio evidence", "", f"Status: **{status}**", "", f"Run: {result['runUrl']}",
            f"Harness commit: `{result['harnessCommit']}`", f"Unchanged product: `{PRODUCT_NAME}`", f"Product commit: `{PRODUCT_COMMIT}`",
            f"Product SHA-256: `{PRODUCT_HASH}`", "", "The prior green batch remains byte-for-byte under `reused-green-46816977913/`; no prior passing case was rerun.",
            "New PNGs are original in-game UI captures. New WAVs are original recordings of synthetic tones from this job's private sink monitor; screenshots do not prove sound.",
            "", "| Scenario | Check result | Music output finding |", "|---|---|---|"]
    text += [f"| {row['scenario']} | {row['status']} | {row.get('coexistence', 'Not established')} |" for row in outcomes]
    text += ["", "The complete-stack baseline omits Menu Works only in its fresh disposable profile. No installed user mod or configuration was removed.",
             "A successful dual-owner control is evidence of a configuration conflict, not a claim that concurrent tracks are correct behavior.",
             "The exact shipped Menu Works JAR contains no new audio engine. Music Presets playback was not modified.", "", "## Limits", ""] + ["- " + value for value in result["limits"]]
    (OUT / "AUDIO-INDEX.md").write_text("\n".join(text) + "\n", encoding="utf-8")
    print(json.dumps({key: result[key] for key in ("status", "newOriginalCaptures", "reusedOriginalCaptures", "issues")}), flush=True)
    if issues: raise RuntimeError("Audio evidence is incomplete; inspect named artifact")


def main() -> None:
    require_hosted()
    if sys.argv[1:] == ["index"]: index(); return
    if os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted" or os.environ.get("ALSOFT_DRIVERS") != "pulse":
        raise SystemExit("Requires a standard GitHub-hosted runner and actual virtual output backend")
    product, music, _ = verified_inputs()
    safe(BASE).mkdir(parents=True, exist_ok=True)
    if any(BASE.iterdir()): raise RuntimeError("Audio fixture directory must start empty")
    # Establish the launcher's ownership marker before writing any fixture file.
    launcher.BASE = BASE; launcher.INSTALL = BASE / "installation"; launcher.provenance = provenance
    upstream.BASE = BASE / "original-dependencies"
    setup = launcher.setup(); dependencies = upstream.download_dependencies(); audio = fixtures()
    pulse = BASE / "pulse"; pulse.mkdir(mode=0o700)
    os.environ["XDG_RUNTIME_DIR"] = str(pulse); os.environ["PULSE_SERVER"] = "unix:" + str(pulse / "native")
    os.environ["PULSE_SINK"] = "menuworks_ci"
    subprocess.run(["pulseaudio", "--daemonize=yes", "--exit-idle-time=-1", "--use-pid-file=no", "--disable-shm=yes", "-n",
                    "--log-target=file:" + str(pulse / "daemon.log"),
                    "--load=module-native-protocol-unix socket=" + str(pulse / "native") + " auth-anonymous=1",
                    "--load=module-null-sink sink_name=menuworks_ci rate=48000 channels=2 sink_properties=device.description=MenuWorks_CI_Output"], check=True, timeout=15)
    subprocess.run(["pactl", "set-default-sink", "menuworks_ci"], check=True, timeout=10)
    info = subprocess.run(["pactl", "list", "short", "sinks"], check=True, capture_output=True, text=True, timeout=10).stdout
    dump(ROOT / "build/audio-control/virtual-output.json", {**provenance(), "backend": "PulseAudio isolated virtual output sink",
        "sink": "menuworks_ci", "monitor": "menuworks_ci.monitor", "sinks": info.strip(), "noMicrophone": True})
    try:
        results = [launch(s, setup, product, music, dependencies, audio) for s in SCENARIOS]
    finally:
        subprocess.run(["pactl", "exit"], check=False, timeout=10)
    dump(ROOT / "build/audio-control/run-summary.json", {**provenance(), "scenarios": results})
    if any(row["status"] != "PASS" for row in results): raise RuntimeError("One or more focused audio scenarios failed")


if __name__ == "__main__":
    main()
