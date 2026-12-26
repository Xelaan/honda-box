"""Pure Java checks for the fuel journal, fuel presentation and station stops. No Android or live data."""
from pathlib import Path
import os
import shutil
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
java = Path(os.getenv("JAVA_HOME", "/Applications/Android Studio.app/Contents/jbr/Contents/Home")) / "bin"
if not (java / "javac").exists():
    java = Path(shutil.which("javac")).resolve().parent
app = root / "src/com/crewbeat/hondabox"
source = list((root / "modules/vehicle-data-api/src").rglob("*.java"))
source += [app / (name + ".java") for name in ("MonthlyTotals", "FuelJournal", "FuelDisplay", "RefuelSampleBuffer", "RefuelStop")]
suites = ("MonthlyTests", "FuelJournalTests", "FuelDisplayTests", "RefuelStopTests", "RefuelSampleBufferTests")
source += [root / "tests" / (name + ".java") for name in suites]
with tempfile.TemporaryDirectory(prefix="honda-reliability-") as out:
    subprocess.run([java / "javac", "--release", "8", "-d", out, *source], check=True)
    for suite in suites:
        subprocess.run([java / "java", "-cp", out, "com.crewbeat.hondabox." + suite], check=True)
