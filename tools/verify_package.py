"""Hosted archive assertions for the one-installable-JAR distribution."""
import hashlib
import io
import json
from pathlib import Path
import tomllib
import zipfile

from capture_bootstrap import ROOT, provenance, require_hosted

require_hosted()
expected_version = next(line.split("=", 1)[1].strip() for line in (ROOT / "gradle.properties").read_text().splitlines() if line.startswith("mod_version="))
jars = list((ROOT / "build/libs").glob("*.jar"))
assert len(jars) == 1, "Exactly one installable product JAR is required"
product = jars[0]
expected_services = {
    "META-INF/services/net.neoforged.neoforgespi.earlywindow.ImmediateWindowProvider":
        "dev.anya.themenuworks.bootstrap.BootstrapWindow",
    "META-INF/services/net.neoforged.neoforgespi.locating.IModFileCandidateLocator":
        "dev.anya.themenuworks.bootstrap.MenuWorksLocator",
}
inner_path = "META-INF/themenuworks/game.jar"
with zipfile.ZipFile(product) as outer:
    names = set(outer.namelist())
    assert outer.testzip() is None
    assert "META-INF/neoforge.mods.toml" not in names, "Outer loader service must not masquerade as a second game mod"
    assert {name for name in names if name.endswith(".jar")} == {inner_path}
    assert {name for name in names if name.startswith("META-INF/services/") and not name.endswith("/")} == set(expected_services)
    for name, provider in expected_services.items():
        assert outer.read(name).decode().strip() == provider
    manifest = outer.read("META-INF/MANIFEST.MF").decode()
    assert "FMLModType: LIBRARY" in manifest
    assert "Automatic-Module-Name: dev.anya.themenuworks.bootstrap" in manifest
    inner_bytes = outer.read(inner_path)
    with zipfile.ZipFile(io.BytesIO(inner_bytes)) as inner:
        inner_names = set(inner.namelist())
        assert inner.testzip() is None
        metadata = tomllib.loads(inner.read("META-INF/neoforge.mods.toml").decode())
        assert [mod["modId"] for mod in metadata["mods"]] == ["themenuworks"]
        assert metadata["mods"][0]["version"] == expected_version
        assert not any(name.endswith(".jar") for name in inner_names)
        assert not any(name.startswith("META-INF/services/") and not name.endswith("/") for name in inner_names)
        assert not ({name for name in names if name.endswith(".class")} & {name for name in inner_names if name.endswith(".class")}), "Duplicate classes across loader layers"
        outer_packages = {str(Path(name).parent) for name in names if name.endswith(".class")}
        inner_packages = {str(Path(name).parent) for name in inner_names if name.endswith(".class")}
        assert not (outer_packages & inner_packages), "Split packages across loader layers"
        for name in names | inner_names:
            assert "PrepareBuiltinFrames" not in name, "Build-only asset preparation helper leaked into product"
            assert not any(marker in name for marker in ("ClientSmoke", "LoadingSmoke", "verification/", "themenuworks_acceptance")), "Test observer leaked into product"
            assert not name.lower().endswith((".ogg", ".mp3", ".mp4", ".wav")), "Unexpected playback or media asset"
            assert "drippy" not in name.lower(), "Third-party component was bundled"
        assert "dev/anya/themenuworks/MenuWorks.class" in inner_names
        assert "dev/anya/themenuworks/client/EditorScreen.class" in inner_names
        assert "dev/anya/themenuworks/layout/LayoutIO.class" in names
        assert "dev/anya/themenuworks/bootstrap/BootstrapWindow.class" in names
        report = {**provenance(), "status": "PASS", "product": product.name,
                  "version": expected_version, "sha256": hashlib.sha256(product.read_bytes()).hexdigest(), "bytes": product.stat().st_size,
                  "packaging": "One installed JAR; outer early service/library and fixed embedded ordinary Menu Works mod",
                  "productModIds": ["themenuworks"], "providerName": "menuworks_early",
                  "services": expected_services, "innerPath": inner_path,
                  "innerSha256": hashlib.sha256(inner_bytes).hexdigest(), "innerBytes": len(inner_bytes),
                  "observerExcluded": True, "scope": "Archive structure only; production launch independently verifies class origin and actual provider"}
(ROOT / "build/package-report.json").write_text(json.dumps(report, indent=2) + "\n")
(ROOT / "build/SHA256SUMS.txt").write_text(report["sha256"] + "  " + product.name + "\n")
print(json.dumps(report, indent=2))
