#!/usr/bin/env python3
"""Build the complete local beta, requiring the separately maintained OBD provider."""
import os
os.environ['HONDA_OBD_BACKEND']='1'
from build import APP_VERSION, build_app
if '-beta.' not in APP_VERSION:
    raise SystemExit('A beta versionName is required for this build.')
if __name__=='__main__':
    print('Building Honda Box beta with the local OBD backend included.',flush=True)
    build_app()
