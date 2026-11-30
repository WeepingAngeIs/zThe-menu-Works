"""Prepare only an ephemeral hosted-client fixture, never a user's Minecraft instance."""
import json
import os
from pathlib import Path
import shutil
import sys

if os.environ.get("GITHUB_ACTIONS") != "true":
    raise SystemExit("This fixture setup is restricted to GitHub Actions.")
scenario = sys.argv[1]
if scenario not in {"normal", "restart", "missing", "corrupt", "slow", "bad-layout"}:
    raise SystemExit("Unknown scenario")
root = Path("run-ci")
config = root / "config" / "themenuworks"
if scenario != "restart" and config.exists():
    shutil.rmtree(config)
assets = config / "assets"
assets.mkdir(parents=True, exist_ok=True)
(root / "options.txt").write_text("\n".join([
    "onboardAccessibility:false", "guiScale:2", "fullscreen:false", "enableVsync:false",
    "maxFps:60", "pauseOnLostFocus:false", "tutorialStep:none", "narrator:0",
    "soundCategory_master:0.0", "skipMultiplayerWarning:false", "",
]), encoding="utf-8")
if scenario in {"normal", "restart"}:
    if scenario == "restart" and not (config / "layout.json").is_file():
        raise SystemExit("Normal scenario did not leave its saved layout")
    raise SystemExit(0)
if scenario == "bad-layout":
    (config / "layout.json").write_text('{"version":1,"elements":[', encoding="utf-8")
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
