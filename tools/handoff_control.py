"""One unfinished exact-beta.3 integration check, on a standard hosted runner only.

Both approved product binaries and the prior passing evidence are reused. This
driver creates one disposable loopback NeoForge server and client. External
music is a new mathematical tone through Minecraft's normal SoundManager; it is
explicitly not a second Cobblemon battle test or a private Unyielding profile.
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

import audio_control as audio
import drippy_control as upstream
import production_acceptance as launcher
from capture_bootstrap import ROOT, require_hosted, utc

BASE = ROOT / "run-handoff"
OUT = ROOT / "build/handoff-evidence"
PRIOR = ROOT / "build/reused-menuworks-audio"
MUSIC_SOURCE = ROOT / "build/reused-crmp-beta3"
PRODUCT_NAME = audio.PRODUCT_NAME
PRODUCT_HASH = audio.PRODUCT_HASH
PRODUCT_COMMIT = audio.PRODUCT_COMMIT
MUSIC_NAME = "cobblemon-reactive-music-presets-0.1.0-beta.3.jar"
MUSIC_HASH = "a35dbe21cc479a8783d5bffcbc52b24e850c4623d5948df02dbac782d8905e80"
MUSIC_COMMIT = "60128be9aeade136d8dbe5ab55cb435e77d27312"
PRIOR_INDEX_HASH = "d8d35accfc6fd00e19ebd8bc941bb36f02e57f5243bca11d1d12dd321b4c6d30"
SCENARIO = "beta3-menu-world-handoff"
OBSERVER = ROOT / "build/handoff-acceptance/menu-works-handoff-observer.jar"
SERVER = BASE / "server"
FREQUENCIES = (440, 550, 660, 770, 880, 997)


def provenance() -> dict:
    run = os.environ["GITHUB_RUN_ID"]
    return {"repository": "WeepingAngeIs/zThe-menu-Works", "runId": run,
            "runUrl": f"https://github.com/WeepingAngeIs/zThe-menu-Works/actions/runs/{run}",
            "harnessCommit": os.environ["GITHUB_SHA"], "productCommit": PRODUCT_COMMIT,
            "productFile": PRODUCT_NAME, "productSha256": PRODUCT_HASH,
            "musicFile": MUSIC_NAME, "musicSha256": MUSIC_HASH, "musicProductCommit": MUSIC_COMMIT,
            "artifactName": f"menu-works-beta3-handoff-evidence-{run}-{os.environ['GITHUB_SHA']}"}


# Reuse the already verified bounded file/capture utilities, not its old scenario.
audio.BASE = BASE
audio.provenance = provenance
safe, digest, dump, read = audio.safe, audio.digest, audio.dump, audio.read


def verified_inputs() -> tuple[Path, Path, dict]:
    if digest(PRIOR / "AUDIO-INDEX.json") != PRIOR_INDEX_HASH:
        raise ValueError("Reused Menu Works evidence index differs from frozen run 46834582789")
    index = read(PRIOR / "AUDIO-INDEX.json")
    if index["status"] != "PASS_WITH_KNOWN_EXTERNAL_MUSIC_CONFLICT" or index["productSha256"] != PRODUCT_HASH:
        raise ValueError("Incorrect historical Menu Works batch")
    for row in index["files"]:
        path = safe(PRIOR / row["path"])
        if not path.resolve().is_relative_to(PRIOR) or digest(path) != row["sha256"] or path.stat().st_size != row["bytes"]:
            raise ValueError("Reused original differs: " + row["path"])
    product = PRIOR / "libs" / PRODUCT_NAME
    music = MUSIC_SOURCE / "build/libs" / MUSIC_NAME
    if product.stat().st_size != 193690 or digest(product) != PRODUCT_HASH:
        raise ValueError("Menu Works differs from the approved beta.2")
    if music.stat().st_size != 950191 or digest(music) != MUSIC_HASH:
        raise ValueError("Music differs from the exact approved beta.3")
    dump(ROOT / "build/handoff-control/inputs.json", {**provenance(), "status": "PASS",
        "priorMenuWorksRun": "46834582789", "priorMenuWorksArtifact": "15582181897", "priorIndexSha256": PRIOR_INDEX_HASH,
        "priorFilesVerified": len(index["files"]), "rerunPriorCases": False,
        "music": {"repository": "WeepingAngeIs/zC-R-M", "file": MUSIC_NAME, "bytes": 950191,
                  "sha256": MUSIC_HASH, "productCommit": MUSIC_COMMIT, "verifiedRun": "46834333650", "artifactId": "15581677880"}})
    return product, music, index


def fixtures() -> Path:
    directory = safe(BASE / "original-audio"); directory.mkdir(parents=True)
    records = []
    for name, frequency, seconds in (("menu", 440, 180), ("day", 550, 180), ("night", 770, 180),
                                     ("external", 880, 12), ("vanilla", 997, 180)):
        target = directory / (name + ".ogg")
        subprocess.run(["ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error", "-f", "lavfi", "-i",
                        f"sine=frequency={frequency}:sample_rate=48000:duration={seconds}", "-af", "volume=0.7",
                        "-c:a", "libvorbis", "-q:a", "4", "-map_metadata", "-1", str(target)], check=True, timeout=30)
        records.append({"file": target.name, "frequencyHz": frequency, "seconds": seconds,
                        "bytes": target.stat().st_size, "sha256": digest(target)})
    dump(ROOT / "build/handoff-control/fixture-manifest.json", {**provenance(), "license": "CC0-1.0",
        "creator": "Original procedural mathematical sine fixtures authored for this repository",
        "source": "tools/handoff_control.py:fixtures", "noImportedSamplesOrMelody": True, "files": records,
        "scope": "Fresh hosted-only input tones, no private soundtrack or legacy art"})
    return directory


def demonstration(config: Path) -> None:
    # Fresh saved layouts exercise the real user-facing custom title actions.
    # These are fixture configuration, not writes into either product's engine.
    background = {"id": "background", "kind": "RECT", "background": True, "locked": True,
                  "width": 640, "height": 360, "color": -15591381}
    title = {"id": "title", "kind": "TEXT", "anchor": "TOP", "y": 48, "width": 300, "height": 24,
             "text": "The Menu Works", "color": -1844737}
    label = {"id": "demo_label", "kind": "TEXT", "anchor": "TOP", "y": 78, "width": 310, "height": 14,
             "text": "Demonstration - original audio fixture", "color": -4735271}
    orbit = {"id": "orbit", "kind": "IMAGE", "anchor": "BOTTOM_RIGHT", "x": -16, "y": -16,
             "width": 72, "height": 72, "asset": "builtin:orbit.gif"}
    elements = [background, title, label]
    for i, (action, text) in enumerate((("singleplayer", "Singleplayer"), ("multiplayer", "Multiplayer"),
                                       ("realms", "Minecraft Realms"), ("mods", "Mods"),
                                       ("options", "Options"), ("quit", "Quit Game"))):
        elements.append({"id": "button_" + action, "kind": "BUTTON", "anchor": "CENTER", "x": 0, "y": -40 + i * 24,
                         "width": 200, "height": 20, "text": text, "action": action, "keepAspect": False})
    dump(config / "layout.json", {"version": 2, "phase": "TITLE", "name": "Hosted original audio demonstration", "elements": elements + [orbit]})
    dump(config / "loading-layout.json", {"version": 2, "phase": "RESOURCE_LOAD", "name": "Hosted resource loading demonstration",
        "elements": [background, title, {**label, "text": "Resource loading demonstration"},
                     {"id": "progress", "kind": "PROGRESS", "width": 280, "height": 16, "y": 12, "keepAspect": False},
                     {"id": "status", "kind": "STATUS", "width": 300, "height": 18, "y": 42, "keepAspect": False}, orbit]})


def prepare(product: Path, music: Path, dependencies: list[Path], tones: Path) -> tuple[Path, Path]:
    game = safe(BASE / SCENARIO)
    if game.exists(): raise ValueError("Refusing a duplicate scenario")
    (game / "mods").mkdir(parents=True)
    for source in [*dependencies, OBSERVER, music, product]: shutil.copyfile(source, game / "mods" / source.name)
    config = game / "config"; (config / "fancymenu").mkdir(parents=True)
    (config / "fancymenu/options.txt").write_text("##[tutorial]\nB:show_welcome_screen = 'false';\n"
        "##[global_customizations]\nS:global_menu_music_tracks = '';\n", encoding="utf-8")
    (config / "fml.toml").write_text('earlyWindowControl = true\nearlyWindowProvider = "menuworks_early"\n'
        'earlyWindowWidth = 1280\nearlyWindowHeight = 720\nearlyWindowMaximized = false\n', encoding="utf-8")
    demonstration(config / "themenuworks")
    pack = game / "resourcepacks/menuworks-handoff-ci"
    dump(pack / "pack.mcmeta", {"pack": {"pack_format": 34, "description": "Original CC0 synthetic handoff fixture"}})
    definition = lambda name: {"replace": True, "sounds": [{"name": "menuworks_audio:" + name, "stream": True}]}
    dump(pack / "assets/crmp/sounds.json", {event: definition("menu" if event == "menu" else "night" if event == "night" else "day")
        for event in ("menu", "route_111", "rainbow_beach", "night", "cave", "underwater", "dimension", "explore")})
    dump(pack / "assets/minecraft/sounds.json", {event: definition("vanilla") for event in
        ("music.menu", "music.game", "music.creative", "music.under_water", "music.overworld.day")})
    dump(pack / "assets/menuworks_audio/sounds.json", {"external": definition("external")})
    for path in tones.glob("*.ogg"):
        target = pack / "assets/menuworks_audio/sounds" / path.name
        target.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(path, target)
    (game / "options.txt").write_text("\n".join([
        'resourcePacks:["vanilla","mod_resources","file/menuworks-handoff-ci"]', 'incompatibleResourcePacks:[]',
        "onboardAccessibility:false", "guiScale:2", "fullscreen:false", "enableVsync:false", "maxFps:60",
        "overrideWidth:1280", "overrideHeight:720", "pauseOnLostFocus:false", "tutorialStep:none", "narrator:0",
        "renderDistance:3", "simulationDistance:2", "skipMultiplayerWarning:true", "graphicsMode:0",
        "soundCategory_master:0.8", "soundCategory_music:0.8", "soundCategory_ui:0.0", ""]), encoding="utf-8")
    evidence = game / "evidence"; evidence.mkdir()
    dump(evidence / "fixture-scope.json", {**provenance(), "scenario": SCENARIO, "fancyMenuMusicTracks": "",
        "selectedProvider": "menuworks_early", "allOriginalLoadingModsRemainInstalled": True,
        "configurationScope": "Fresh disposable fixture only; CRMP automatic standalone original default rules",
        "handoffScope": "Synthetic external MUSIC event; real beta.3 Cobblemon battle evidence remains run 46834333650",
        "privateConfigAvailable": False, "server": "loopback-only disposable Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21",
        "fixtureHashes": {str(p.relative_to(game)): digest(p) for directory in (config, pack) for p in sorted(directory.rglob("*")) if p.is_file()}})
    return game, evidence


def start_server(music: Path):
    safe(SERVER).mkdir(parents=True)
    with (SERVER / "install.log").open("w") as log:
        subprocess.run(["java", "-jar", str(launcher.INSTALL / "installer.jar"), "--install-server", str(SERVER)],
                       cwd=SERVER, stdout=log, stderr=subprocess.STDOUT, check=True, timeout=360)
    args = SERVER / "libraries/net/neoforged/neoforge/21.1.249/unix_args.txt"
    if not args.is_file(): raise ValueError("Official server launch arguments missing")
    (SERVER / "mods").mkdir(exist_ok=True); shutil.copyfile(music, SERVER / "mods" / music.name)
    (SERVER / "eula.txt").write_text("eula=true\n")
    (SERVER / "server.properties").write_text("\n".join([
        "online-mode=false", "server-ip=127.0.0.1", "server-port=25565", "enable-rcon=false", "enable-query=false",
        "enforce-secure-profile=false", "view-distance=3", "simulation-distance=2", "spawn-protection=0",
        "level-type=minecraft:flat", "generate-structures=false", "max-players=1", "difficulty=peaceful",
        "spawn-animals=false", "spawn-monsters=false", "sync-chunk-writes=false", "max-tick-time=120000", ""]), encoding="utf-8")
    log = (SERVER / "production.log").open("w")
    environment = dict(os.environ)
    for name in ("MOD_CLASSES", "MOD_FOLDERS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"): environment.pop(name, None)
    server = subprocess.Popen(["java", "-Xmx2G", "@" + str(args), "nogui"], cwd=SERVER, env=environment,
                              stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT, text=True, start_new_session=True)
    deadline = time.monotonic() + 160
    try:
        while time.monotonic() < deadline and server.poll() is None:
            text = (SERVER / "production.log").read_text(errors="replace")
            if re.search(r'Done \([\d.]+s\)!', text):
                for command in ("gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "weather clear", "time set day"):
                    server.stdin.write(command + "\n"); server.stdin.flush()
                dump(ROOT / "build/handoff-control/server-launch.json", {**provenance(), "minecraft": "1.21.1", "neoforge": "21.1.249",
                    "java": 21, "launch": "Official server unix_args.txt, nogui", "loopbackOnly": True,
                    "argumentsSha256": digest(args), "musicSha256": digest(SERVER / "mods" / music.name)})
                return server, log
            time.sleep(.25)
        raise RuntimeError("Disposable server did not become ready")
    except Exception:
        upstream.terminate(server); log.close(); raise


def pcm_analysis(path: Path) -> dict:
    import numpy as np
    with wave.open(str(path), "rb") as reader:
        if (reader.getnchannels(), reader.getsampwidth(), reader.getframerate()) != (1, 2, 48000): raise ValueError("Unexpected capture format")
        samples = np.frombuffer(reader.readframes(reader.getnframes()), dtype="<i2").astype(np.float64) / 32768
    if not 115000 <= len(samples) <= 125000: raise ValueError("Unexpected capture duration")
    data = samples[24000:]; window = np.hanning(len(data)); spectrum = np.abs(np.fft.rfft(data * window)) * 2 / window.sum()
    frequencies = np.fft.rfftfreq(len(data), 1 / 48000)
    amplitudes = {str(f): float(spectrum[np.abs(frequencies - f) <= 2].max()) for f in FREQUENCIES}
    return {"format": "48000 Hz mono PCM s16le", "seconds": len(samples) / 48000, "sha256": digest(path),
            "rms": float(np.sqrt(np.mean(data * data))), "peak": float(np.abs(data).max()),
            "clippedSamples": int(np.count_nonzero(np.abs(data) >= .999)), "toneAmplitude": amplitudes,
            "tonePresent": {key: value >= .0005 for key, value in amplitudes.items()}, "presenceThreshold": .0005,
            "method": "Hann FFT within +/-2 Hz, ignoring first 0.5 seconds; paired with actual OpenAL ownership",
            "scope": "Original actual output recording from this job's isolated sink; no microphone or human listening"}


audio.pcm_analysis = pcm_analysis


def log_extract(source: Path, destination: Path) -> None:
    if not source.is_file(): return
    selected = [line for line in source.read_text(errors="replace").splitlines() if re.search(
        r"MenuWorksHandoff|themenuworks|crmp|CRMP|OpenAL|Sound engine|NeoForge|Starting minecraft server|Done \(|Changed the|Set the|ERROR|Exception|Caused by:", line)]
    text = "Disposable synthetic fixture log extract; unrelated identity/launcher logs excluded.\n" + "\n".join(selected[-400:]) + "\n"
    text = re.sub(r"\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|Bearer\s+\S+)", "[REDACTED]", text)
    safe(destination).parent.mkdir(parents=True, exist_ok=True); destination.write_text(text, encoding="utf-8")


def launch(setup, product: Path, music: Path, dependencies: list[Path], tones: Path, server) -> dict:
    manifests, libraries, assets, asset_index = setup
    game, evidence = prepare(product, music, dependencies, tones)
    values = {"auth_player_name": "MenuWorksAudioCI", "version_name": launcher.VERSION, "game_directory": str(game),
              "auth_uuid": "00000000-0000-4000-8000-000000000000", "auth_access_token": "0", "clientid": "0", "auth_xuid": "0",
              "user_type": "legacy", "version_type": "release", "assets_index_name": asset_index, "assets_root": str(assets),
              "launcher_name": "MenuWorksHostedHandoffFixture", "launcher_version": "1", "natives_directory": str(launcher.INSTALL / "natives"),
              "library_directory": str(launcher.INSTALL / "libraries"), "classpath_separator": os.pathsep, "classpath": os.pathsep.join(libraries)}
    main_class = manifests[-1]["mainClass"]; game_args = launcher.arguments(manifests, "game", values)
    if main_class != "cpw.mods.bootstraplauncher.BootstrapLauncher" or "forgeclient" not in game_args: raise ValueError("Wrong production entry point")
    command = ["java", "-Xmx3G", "-Dthemenuworks.handoff.scenario=" + SCENARIO, "-Dthemenuworks.handoff.output=" + str(evidence),
               "-Dthemenuworks.handoff.product=" + str(game / "mods" / PRODUCT_NAME)]
    command += launcher.arguments(manifests, "jvm", values) + [main_class] + game_args
    environment = dict(os.environ)
    for name in ("MOD_CLASSES", "MOD_FOLDERS", "JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS"): environment.pop(name, None)
    started = time.monotonic(); captured = set(); peak_rss = 0; server_peak = 0; error = None; night_requested = False
    with (game / "production.log").open("w", encoding="utf-8") as log:
        process = subprocess.Popen(command, cwd=game, env=environment, stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
        try:
            while process.poll() is None and time.monotonic() - started < 380:
                if server.poll() is not None: raise RuntimeError("Disposable server exited during integration")
                peak_rss = max(peak_rss, upstream.resident_kib(process.pid)); server_peak = max(server_peak, upstream.resident_kib(server.pid))
                request_path = evidence / "server-request.json"
                if request_path.is_file() and not night_requested:
                    if read(request_path) != {"action": "night"}: raise ValueError("Unexpected fixture command")
                    server.stdin.write("time set night\n"); server.stdin.flush(); night_requested = True
                if night_requested and not (evidence / "server-night.ack.json").exists():
                    if "Set the time to 13000" in (SERVER / "production.log").read_text(errors="replace"):
                        dump(evidence / "server-night.ack.json", {"status": "APPLIED", "command": "time set night", "epochMillis": time.time_ns() // 1_000_000})
                request_path = evidence / "capture-request.json"
                if request_path.is_file():
                    request = read(request_path)
                    if request["name"] not in captured: audio.record(evidence, request); captured.add(request["name"])
                time.sleep(.10)
            if process.poll() is None: raise RuntimeError("Hosted handoff scenario timed out")
        except Exception as failure: error = f"{type(failure).__name__}: {failure}"
        finally: upstream.terminate(process)
    log_extract(game / "production.log", evidence / "production-log-extract.txt")
    log_extract(SERVER / "production.log", evidence / "server-log-extract.txt")
    observer = read(evidence / "observer-result.json") if (evidence / "observer-result.json").is_file() else {}
    pcm = [read(path) for path in sorted(evidence.glob("*.pcm.json"))]
    samples = read(evidence / "channel-samples.json") if (evidence / "channel-samples.json").is_file() else []
    errors = [error] if error else []
    if process.returncode != 0 or observer.get("status") != "PASS": errors.append("Production client or observer failed")
    wanted = {"menu-start", "world-day", "external-handoff", "world-night", "menu-return", "after-reload", "vanilla-suppressed"}
    if {row["name"] for row in pcm} != wanted: errors.append("Missing required actual output recordings")
    checks = []
    for row in pcm:
        tone = str(row["expectedToneHz"])
        if not row["tonePresent"][tone] or any(value for key, value in row["tonePresent"].items() if key != tone) or row["clippedSamples"]:
            errors.append("Output tone missing, overlap or clipping: " + row["name"])
        relevant = [s for s in samples if row["captureStartedEpochMillis"] + 500 <= s["epochMillis"] <= row["captureEndedEpochMillis"]]
        okay = len(relevant) >= 20 and all(len(s["playing"]) == 1 and s["playing"][0].get("sound") == row["expectedSound"] for s in relevant)
        checks.append({"recording": row["name"], "samples": len(relevant), "expectedSound": row["expectedSound"], "status": "PASS" if okay else "FAIL"})
        if not okay: errors.append("Actual playing ownership differs during recording: " + row["name"])
    overlaps = [s for s in samples if len(s["playing"]) > 1]
    fancy = [s for s in samples if any(p.get("owner") == "FancyMenu direct OpenAL" for p in s["playing"])]
    vanilla = [s for s in samples if s.get("ownershipStarted") and any(str(p.get("sound", "")).startswith("minecraft:") for p in s["playing"])]
    if overlaps or fancy or vanilla: errors.append("Observed overlapping/extra music ownership during a transition")
    if observer.get("firstPostHandoffSound") != "crmp:night": errors.append("First post-handoff source was not current nighttime ambient")
    dump(evidence / "channel-ownership-checks.json", {**provenance(), "checks": checks, "totalSamples": len(samples),
        "overlapSamples": len(overlaps), "fancySourceSamples": len(fancy), "vanillaAfterOwnershipSamples": len(vanilla)})
    result = {**provenance(), "scenario": SCENARIO, "status": "PASS" if not errors else "FAIL", "errors": errors,
        "observerStatus": observer.get("status", "MISSING"), "clientExitCode": process.returncode, "recordings": len(pcm),
        "originalScreenshots": len(list(evidence.glob("*.png"))), "totalChannelSamples": len(samples), "overlapSamples": len(overlaps),
        "elapsedMilliseconds": round((time.monotonic() - started) * 1000), "peakClientResidentKiB": peak_rss, "peakServerResidentKiB": server_peak,
        "memoryScope": "Sampled whole-JVM RSS, not per-mod memory; runtime includes recording/observer holds",
        "unchangedProduct": digest(game / "mods" / PRODUCT_NAME) == PRODUCT_HASH, "unchangedMusic": digest(game / "mods" / MUSIC_NAME) == MUSIC_HASH}
    dump(evidence / "outcome.json", result); print(json.dumps(result), flush=True)
    return result


def index() -> None:
    require_hosted(); safe(OUT).mkdir(parents=True, exist_ok=True); issues = []; reused = False
    try:
        product, _, old = verified_inputs()
        for relative in [row["path"] for row in old["files"]] + ["AUDIO-INDEX.json", "AUDIO-INDEX.md"]:
            destination = safe(OUT / "reused-green-46834582789" / relative); destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(safe(PRIOR / relative), destination)
        (OUT / "libs").mkdir(exist_ok=True); shutil.copyfile(product, OUT / "libs" / PRODUCT_NAME); reused = True
    except Exception as failure: issues.append("Input/prior evidence verification: " + str(failure))
    for source in (ROOT / "build/handoff-control").glob("*.json"): shutil.copyfile(source, OUT / source.name)
    for source, name in ((ROOT / "build/drippy-control/dependencies.lock.json", "original-dependencies.lock.json"),
                         (ROOT / "build/production-smoke/installation.json", "production-installation.json")):
        if source.is_file(): shutil.copyfile(source, OUT / name)
    evidence = BASE / SCENARIO / "evidence"
    # Allowlist original captures, recordings, bounded telemetry and redacted log
    # extracts. Never export world saves, profiles, identities or dependency JARs.
    for path in sorted(evidence.glob("*")):
        if not path.is_file() or path.is_symlink() or path.suffix not in {".json", ".png", ".wav", ".txt"} or path.stat().st_size > 8 * 1024 * 1024: continue
        if path.name in {"capture-request.json", "server-request.json"} or path.name.endswith(".ack.json"): continue
        destination = safe(OUT / SCENARIO / path.name); destination.parent.mkdir(parents=True, exist_ok=True); shutil.copyfile(path, destination)
    outcome = read(evidence / "outcome.json") if (evidence / "outcome.json").is_file() else {"status": "MISSING"}
    if outcome["status"] != "PASS": issues.append("New exact-pair handoff scenario did not pass")
    log_extract(SERVER / "production.log", OUT / "server-log-extract.txt")
    records = [{"path": str(p.relative_to(OUT)), "bytes": p.stat().st_size, "sha256": digest(p)}
               for p in sorted(OUT.rglob("*")) if p.is_file() and p.name not in {"HANDOFF-INDEX.json", "HANDOFF-INDEX.md"}]
    result = {**provenance(), "status": "PASS" if not issues else "INCOMPLETE_OR_FAILED", "createdUtc": utc(), "scenario": outcome,
        "issues": issues, "files": records, "reusedOriginalCaptures": 197 if reused else 0,
        "newOriginalCaptures": outcome.get("originalScreenshots", 0), "reusedRun": "46834582789",
        "previousBattleEvidence": {"run": "46834333650", "repository": "WeepingAngeIs/zC-R-M", "rerun": False,
                                   "scope": "Actual beta.3 Cobblemon battle; separate fixture without Menu Works. Not relabelled as this integration."},
        "headlessScope": "No new product unit/build tests; previous results retain their own run and have no screenshot",
        "limits": ["Correctly configured fixture: CRMP owns menu/ambient; FancyMenu global music list is empty while all five original loading dependencies remain installed",
                   "Synthetic external MUSIC handoff and disposable NeoForge world; no new Cobblemon battle or private songpack import",
                   "Private current Unyielding layouts, global music choices and soundtrack files are unavailable; full-pack parity is not established",
                   "Virtual output recordings and actual OpenAL observations, not physical speakers or human listening",
                   "Prior early-provider/title/editor regressions reused unchanged; no stock FML capture offered as custom-provider proof",
                   "No product source changed or rebuilt; no legacy mod removed or recommended for removal"],
        "excluded": ["Private recordings/art", "world saves/player data", "full profiles", "dependency/observer binaries", "microphone audio", "credentials"]}
    dump(OUT / "HANDOFF-INDEX.json", result)
    text = ["# Menu Works + approved Music Presets beta.3: focused handoff", "", f"Status: **{result['status']}**", "",
        f"Run: {result['runUrl']}", f"Harness commit: `{result['harnessCommit']}`", f"Menu Works source: `{PRODUCT_COMMIT}`",
        f"Menu Works: `{PRODUCT_NAME}` / `{PRODUCT_HASH}`", f"Music source: `{MUSIC_COMMIT}`", f"Music: `{MUSIC_NAME}` / `{MUSIC_HASH}`", "",
        "New PNGs are unmodified original Minecraft framebuffer captures in the scenario folder. Each capture is named in observer-result.json with its time, stage and screen class.",
        "WAVs record only this job's private virtual output sink. Matching PCM JSON and OpenAL samples establish music ownership; pictures alone do not establish audio behavior.",
        "The 197 earlier original captures and all prior payloads remain byte-for-byte under reused-green-46834582789, with their own commits and runs. None was rerun or relabelled.",
        "The already passing real Cobblemon beta.3 battle remains separately attributed to zC-R-M run 46834333650, artifact 15581677880. This integration uses a generic external MUSIC fixture.",
        "", "## Remaining scope", ""] + ["- " + value for value in result["limits"]]
    (OUT / "HANDOFF-INDEX.md").write_text("\n".join(text) + "\n", encoding="utf-8")
    print(json.dumps({k: result[k] for k in ("status", "newOriginalCaptures", "reusedOriginalCaptures", "issues")}), flush=True)
    if issues: raise RuntimeError("Incomplete handoff evidence; inspect the named artifact")


def main() -> None:
    require_hosted()
    if sys.argv[1:] == ["index"]: index(); return
    if os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted" or os.environ.get("ALSOFT_DRIVERS") != "pulse":
        raise SystemExit("Standard free GitHub-hosted runner and real virtual output required")
    product, music, _ = verified_inputs()
    safe(BASE).mkdir(parents=True, exist_ok=True)
    if any(BASE.iterdir()): raise RuntimeError("Fixture must start empty")
    launcher.BASE = BASE; launcher.INSTALL = BASE / "installation"; launcher.provenance = provenance
    upstream.BASE = BASE / "original-dependencies"
    setup = launcher.setup(); dependencies = upstream.download_dependencies(); tones = fixtures()
    server, server_log = start_server(music)
    pulse = BASE / "pulse"; pulse.mkdir(mode=0o700)
    os.environ["XDG_RUNTIME_DIR"] = str(pulse); os.environ["PULSE_SERVER"] = "unix:" + str(pulse / "native"); os.environ["PULSE_SINK"] = "menuworks_ci"
    try:
        subprocess.run(["pulseaudio", "--daemonize=yes", "--exit-idle-time=-1", "--use-pid-file=no", "--disable-shm=yes", "-n",
            "--log-target=file:" + str(pulse / "daemon.log"), "--load=module-native-protocol-unix socket=" + str(pulse / "native") + " auth-anonymous=1",
            "--load=module-null-sink sink_name=menuworks_ci rate=48000 channels=2 sink_properties=device.description=MenuWorks_CI_Output"], check=True, timeout=15)
        subprocess.run(["pactl", "set-default-sink", "menuworks_ci"], check=True, timeout=10)
        result = launch(setup, product, music, dependencies, tones, server)
    finally:
        if server.poll() is None:
            server.stdin.write("stop\n"); server.stdin.flush()
            try: server.wait(timeout=20)
            except subprocess.TimeoutExpired: pass
        upstream.terminate(server); server_log.close()
        subprocess.run(["pactl", "exit"], check=False, timeout=10)
    if result["status"] != "PASS": raise RuntimeError("Focused beta.3 integration failed")


if __name__ == "__main__": main()
