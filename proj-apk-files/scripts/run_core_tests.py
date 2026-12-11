#!/usr/bin/env python3
"""Cross-platform standalone checks. Requires a JDK, Python 3 and optionally Node 18+."""
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
sources = [
    "app/src/main/java/com/minor/app/filter/DomainRules.java",
    "app/src/main/java/com/minor/app/filter/DnsPacket.java",
    "app/src/main/java/com/minor/app/ai/TextMatcher.java",
    "app/src/main/java/com/minor/app/ai/VisionPolicy.java",
    "app/src/main/java/com/minor/app/care/CareLogic.java",
    "app/src/main/java/com/minor/app/care/ListeningTimer.java",
    "app/src/main/java/com/minor/app/guardian/PinCrypto.java",
    "app/src/main/java/com/minor/app/guardian/UsageAccumulator.java",
    "tests/FilterCoreTest.java", "tests/ProtectionCoreTest.java",
    "tests/CareLogicTest.java", "tests/GuardianCoreTest.java",
]
classes = ["com.minor.app.filter.FilterCoreTest", "com.minor.app.ai.ProtectionCoreTest",
           "com.minor.app.care.CareLogicTest", "com.minor.app.guardian.GuardianCoreTest"]

def run(args):
    print("+", " ".join(map(str, args)), flush=True)
    subprocess.run(args, cwd=root, check=True)

with tempfile.TemporaryDirectory(prefix="minor-tests-") as d:
    run(["javac", "-encoding", "UTF-8", "-Xlint:all", "-d", d] + sources)
    for cls in classes:
        run(["java", "-cp", d, cls])
run([sys.executable, "tests/phase6_static_test.py"])
if shutil.which("node"):
    run(["node", "tests/backend_safety.test.js"])
else:
    print("SKIP: Node is not installed; backend safety test not run.")
print("Core checks finished. These do not test Android device behavior.")
