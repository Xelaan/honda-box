#!/usr/bin/env python3
"""No Android or vehicle required. Test engine against public fixtures and a scripted adapter."""
from pathlib import Path
import os, shutil, subprocess, tempfile, sys
root=Path(__file__).resolve().parents[1]
if not (root/'modules/obd-engine/tests/ObdTests.java').exists():
    print('Optional OBD backend is not installed; engine tests skipped.')
    sys.exit(1 if '--require-backend' in sys.argv else 0)
java=Path(os.environ['JAVA_HOME'])/'bin' if os.environ.get('JAVA_HOME') else Path('/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin')
if not (java/'javac').exists(): java=Path(shutil.which('javac')).resolve().parent
sources=list((root/'modules/vehicle-data-api/src').rglob('*.java'))+list((root/'modules/obd-engine/src').rglob('*.java'))+list((root/'modules/obd-engine/tests').glob('*.java'))
with tempfile.TemporaryDirectory(prefix='honda-obd-tests-') as out:
    subprocess.run([str(java/'javac'),'--release','8','-d',out,*map(str,sources)],check=True)
    subprocess.run([str(java/'java'),'-cp',out,'ObdTests'],cwd=root,check=True)
    subprocess.run([str(java/'java'),'-cp',out,'CalculationTests'],cwd=root,check=True)
    for suite in ('FuelTests','TripGapTests','TripStartTests'):
        if (root/'modules/obd-engine/tests'/f'{suite}.java').exists():
            subprocess.run([str(java/'java'),'-cp',out,suite],cwd=root,check=True)
