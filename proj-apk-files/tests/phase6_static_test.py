"""MINOR v3.0.0 static integrity checks for manifest, AI models, crawled blocklist, signing, and UI wiring."""
from pathlib import Path
import hashlib
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
read = lambda p: (root / p).read_text(encoding="utf-8")
manifest = ET.parse(root / "app/src/main/AndroidManifest.xml").getroot()
a = "{http://schemas.android.com/apk/res/android}"
app = manifest.find("application")
assert app is not None and app.get(a + "allowBackup") == "false"
services = {s.get(a + "name"): s for s in app.findall("service")}
assert services[".care.EyeCareService"].get(a + "exported") == "false"
assert services[".care.EyeCareService"].get(a + "foregroundServiceType") == "camera"
assert services[".filter.MinorDnsVpnService"].get(a + "permission") == "android.permission.BIND_VPN_SERVICE"

model = root / "app/src/main/assets/models/nsfw_model.tflite"
assert hashlib.sha256(model.read_bytes()).hexdigest() == "eb3b446a6a8c1a73998a76011b97cfc67bc01084c63ee195c774e71344a66442"
assert (root / "app/src/main/assets/blocklists/adult_domains.bin").is_file()
assert (root / "app/src/main/assets/models/crawl_domain_nb.json").is_file()
assert (root / "app/src/main/assets/wordlists/profanity_db.json").is_file()
assert (root / "app/minor-release.keystore").is_file()
assert (root / "gradle/wrapper/gradle-wrapper.jar").is_file()

nav = read("app/src/main/java/com/minor/app/ui/navigation/MinorNavHost.kt")
assert "DiagnosticsScreen()" in nav and "WebFilterScreen()" in nav and "LauncherAppsScreen()" in nav
settings = read("app/src/main/java/com/minor/app/features/settings/SettingsScreen.kt")
assert "onOpenDiagnostics" in settings
print("PASS: MINOR v3.0.0 manifest wiring, TFLite SHA-256, crawled assets, keystore, UI routes and wrapper verified")
