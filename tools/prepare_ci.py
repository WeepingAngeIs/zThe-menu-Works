"""Prepare only an ephemeral hosted-client fixture, never a user's Minecraft instance."""
import json
import os
import shutil
import sys
from capture_bootstrap import owned, require_hosted

require_hosted()
if len(sys.argv) != 2:
    raise SystemExit("One hosted scenario is required.")
scenario = sys.argv[1]
if scenario not in {"normal", "restart", "missing", "corrupt", "slow", "bad-layout",
                    "loading-missing", "loading-corrupt", "loading-bad-layout"}:
    raise SystemExit("Unknown scenario")
root = owned("run-ci")
marker = owned("run-ci/.menu-works-ci-fixture")
if root.exists() and not marker.exists() and any((root / name).exists() for name in ("saves", "servers.dat", "options.txt")):
    raise SystemExit("Refusing to prepare an existing unmarked game profile.")
run_id = os.environ["GITHUB_RUN_ID"]
if marker.exists() and marker.read_text(encoding="utf-8").strip() != run_id:
    raise SystemExit("The fixture belongs to a different hosted run.")
root.mkdir(parents=True, exist_ok=True)
marker.write_text(run_id + "\n", encoding="utf-8")
output = owned("run-ci/menuworks-smoke/" + scenario)
if output.exists():
    shutil.rmtree(output)
config = owned("run-ci/config/themenuworks")
if scenario != "restart" and config.exists():
    shutil.rmtree(config)
assets = owned("run-ci/config/themenuworks/assets")
assets.mkdir(parents=True, exist_ok=True)
owned("run-ci/options.txt").write_text("\n".join([
    "onboardAccessibility:false", "guiScale:2", "fullscreen:false", "enableVsync:false",
    "maxFps:60", "pauseOnLostFocus:false", "tutorialStep:none", "narrator:0",
    "soundCategory_master:0.0", "skipMultiplayerWarning:false", "",
]), encoding="utf-8")
# This is an isolated CI directory, never an installed profile or its Drippy config.
# Development launch regression scope uses stock FML. A separate production suite
# launches the exact packaged JAR and verifies its actual early-provider selection.
owned("run-ci/config/fml.toml").write_text("\n".join([
    'earlyWindowControl = true', 'earlyWindowProvider = "fmlearlywindow"',
    'earlyWindowWidth = 854', 'earlyWindowHeight = 480', 'earlyWindowFBScale = 1',
    'earlyWindowMaximized = false', '',
]), encoding="utf-8")
if scenario in {"normal", "restart"}:
    if scenario == "restart" and not all((config / name).is_file() for name in ("layout.json", "loading-layout.json")):
        raise SystemExit("Normal scenario did not leave both saved phase layouts")
    raise SystemExit(0)
if scenario == "bad-layout":
    (config / "layout.json").write_text('{"version":1,"elements":[', encoding="utf-8")
    raise SystemExit(0)
if scenario.startswith("loading-"):
    loading_path = owned("run-ci/config/themenuworks/loading-layout.json")
    if scenario == "loading-bad-layout":
        loading_path.write_text('{"version":2,"phase":"RESOURCE_LOAD","elements":[', encoding="utf-8")
        raise SystemExit(0)
    reference = "not-there-loading.png" if scenario == "loading-missing" else "corrupt-loading.gif"
    elements = [
        {"id": "loading_progress", "kind": "PROGRESS", "anchor": "CENTER", "x": 0, "y": 12,
         "width": 280, "height": 16, "keepAspect": False},
        {"id": "loading_status", "kind": "STATUS", "anchor": "CENTER", "x": 0, "y": 38,
         "width": 300, "height": 18, "keepAspect": False},
        {"id": "failure_asset", "kind": "IMAGE", "anchor": "BOTTOM_RIGHT", "x": -16, "y": -16,
         "width": 72, "height": 72, "asset": reference},
    ]
    loading_path.write_text(json.dumps({"version": 2, "phase": "RESOURCE_LOAD", "name": "CI " + scenario,
                                        "elements": elements}), encoding="utf-8")
    if scenario == "loading-corrupt":
        (assets / reference).write_bytes(b"GIF89a this is deliberately corrupt")
    raise SystemExit(0)
elements = []
for i, action in enumerate(["singleplayer", "multiplayer", "options", "quit"]):
    elements.append({"id": "button_" + action, "kind": "BUTTON", "anchor": "CENTER",
                     "x": 0, "y": i*24-36, "width": 200, "height": 20,
                     "text": action.title(), "action": action, "keepAspect": False})
reference = {"missing": "not-there.png", "corrupt": "corrupt.gif", "slow": "slow.fixture"}[scenario]
elements.append({"id": "failure_asset", "kind": "IMAGE", "anchor": "BOTTOM_RIGHT",
                 "x": -16, "y": -16, "width": 72, "height": 72, "asset": reference})
(config / "layout.json").write_text(json.dumps({"version": 1, "name": "CI " + scenario, "elements": elements}), encoding="utf-8")
if scenario == "corrupt":
    (assets / reference).write_bytes(b"GIF89a this is deliberately corrupt")
elif scenario == "slow":
    (assets / reference).write_bytes(b"TMW-SLOW\n")
