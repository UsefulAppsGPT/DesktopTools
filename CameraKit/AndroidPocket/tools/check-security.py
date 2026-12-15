#!/usr/bin/env python3
from pathlib import Path
import xml.etree.ElementTree as ET
import re
root=Path(__file__).resolve().parents[1]
main=root/'app/src/main'
ns='{http://schemas.android.com/apk/res/android}'
m=ET.parse(main/'AndroidManifest.xml').getroot()
perms={p.get(ns+'name') for p in m.findall('uses-permission')}
assert perms == {'android.permission.INTERNET','android.permission.ACCESS_NETWORK_STATE','android.permission.FOREGROUND_SERVICE','android.permission.FOREGROUND_SERVICE_DATA_SYNC','android.permission.POST_NOTIFICATIONS','android.permission.WAKE_LOCK'},perms
app=m.find('application'); assert app.get(ns+'usesCleartextTraffic')=='false' and app.get(ns+'allowBackup')=='false'
p=app.findall('provider'); assert len(p)==1 and p[0].get(ns+'name')=='.CompatibilityFileProvider' and p[0].get(ns+'exported')=='false' and p[0].get(ns+'grantUriPermissions')=='true'
paths=ET.parse(main/'res/xml/compatibility_paths.xml').getroot(); assert len(paths)==1 and paths[0].tag=='cache-path' and paths[0].get('path')=='compatibility/'
for tag in ('service','receiver'): assert all(x.get(ns+'exported')=='false' for x in app.findall(tag))
for f in main.rglob('*.java'):
    s=f.read_text(); assert not re.search(r'REQUEST_INSTALL_PACKAGES|canRequestPackageInstalls|ACTION_MANAGE_UNKNOWN_APP_SOURCES|ACTION_INSTALL_PACKAGE|application/vnd.android.package-archive|pocket-updates|PackageInstaller|downloadUpdate\(|installUpdate\(|UpdateFileProvider',s),f
s=(main/'java/cz/desktoptools/pocket/PocketUpdater.java').read_text(); assert 'new URL(UpdateRules.FEED)' in s and 'setInstanceFollowRedirects(false)' in s and 'MAX_FEED' in s and 'FileOutputStream' not in s
s=(main/'java/cz/desktoptools/pocket/CompatibilityExport.java').read_text(); assert 'getPackageName()+".compatibility"' in s and 'FLAG_GRANT_READ_URI_PERMISSION' in s
s=(root/'app/build.gradle').read_text(); assert "applicationId 'cz.desktoptools.pocket'" in s and 'debuggable false' in s
print('Security source checks passed (not merged manifest or APK).')
