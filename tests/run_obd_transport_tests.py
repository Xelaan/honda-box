#!/usr/bin/env python3
"""Exercise the real Classic and BLE transports with controllable Android socket test doubles."""
from pathlib import Path
import os,shutil,subprocess,tempfile,sys
root=Path(__file__).resolve().parents[1]
provider=root/'modules/obd-android'
if not (provider/'tests/TransportTests.java').exists():
 print('Optional OBD transport tests are not installed.')
 sys.exit(1 if '--require-backend' in sys.argv else 0)
java=Path(os.environ['JAVA_HOME'])/'bin' if os.environ.get('JAVA_HOME') else Path('/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin')
if not (java/'javac').exists():java=Path(shutil.which('javac')).resolve().parent
sources=list((root/'modules/vehicle-data-api/src').rglob('*.java'))+list((provider/'tests').rglob('*.java'))
sources += [root/'modules/obd-engine/src/com/crewbeat/obd/ElmTextReply.java',root/'modules/obd-engine/src/com/crewbeat/obd/ElmSession.java']
# The transport interface only needs Link, but use the actual engine sources for its dependency.
sources=list(dict.fromkeys(sources+list((root/'modules/obd-engine/src').rglob('*.java'))))
sources += [provider/'src/com/crewbeat/obd/android'/name for name in ['ElmConnection.java','BluetoothLink.java','BleLink.java','ObdTrace.java']]
with tempfile.TemporaryDirectory(prefix='honda-obd-transport-') as out:
 subprocess.run([str(java/'javac'),'--release','8','-d',out,*map(str,sources)],check=True)
 subprocess.run([str(java/'java'),'-cp',out,'com.crewbeat.obd.android.TransportTests'],check=True)
 subprocess.run([str(java/'java'),'-cp',out,'com.crewbeat.obd.android.BleTransportTests'],check=True)
