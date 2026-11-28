from pathlib import Path
import xml.etree.ElementTree as ET
root=Path("app/src/main")
s=(root/"java/com/efg/studio/UpdateCenter.java").read_text()
assert 'new File(dir,relativePath(v))' in s
assert 'DIRECTORY_DOWNLOADS,relativePath(info)' in s
assert 'studio-updates/studio-' in s
assert 'matches(signatures(current),v.cert)' in s
assert 'matches(signatures(archive),v.cert)' in s
assert 'code>installed' in s
assert 'sha(f).equals(v.hash)' in s
assert 'https".equals(u.getProtocol())' in s
assert 'setInstanceFollowRedirects(false)' in s
assert 'studio-lab-v' in s and 'efgjfmanoh-del/EFG-Studio' in s
assert ET.parse(root/"res/xml/update_paths.xml").getroot()[0].attrib["path"]=="Download/studio-updates/"
print("Updater static integration checks passed")

# Reject version names that the installed 0.3.1 updater cannot accept.
import re
build=Path("app/build.gradle.kts").read_text()
version=re.search(r'versionName\s*=\s*"([^"]+)"',build)
assert version and re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-dev)?",version.group(1)), "Version name incompatible with existing update client"

import xml.etree.ElementTree as ET
ns='{http://schemas.android.com/apk/res/android}'
activity=ET.parse('app/src/main/AndroidManifest.xml').getroot().find('./application/activity')
assert activity is not None and activity.get(ns+'screenOrientation')=='fullUser'
assert {'orientation','screenSize','smallestScreenSize','screenLayout'}<=set(activity.get(ns+'configChanges','').split('|'))
print('User rotation and live Activity configuration guard passed')

# Exclusive Lab package/release channel. Do not accept official APKs or tags.
assert 'applicationId = "com.efg.studio.lab"' in build
assert '"com.efg.studio.lab".equals(j.getString("package"))' in s
assert '"studio-qa-v' not in s and '"com.efg.studio".equals(j.getString("package"))' not in s
assert 'static final String APK="EFG-Studio-Lab.apk"' in s
assert '!tag.equals(j.getString("tag"))' in s
manifest=ET.parse(root/"AndroidManifest.xml").getroot()
assert manifest.find("./application").get(ns+"label")=="EFG Studio Lab"
assert all(p.get(ns+"authorities").startswith("${applicationId}.") for p in manifest.findall("./application/provider"))
assert not any(x.get(ns+"name")=="com.efg.connect.action.IMPORT_PROJECT" for x in activity.findall("./intent-filter/action"))
print("Lab isolation contract passed")

assert "per_page=100&page=" in s and "LabReleaseCatalog.best(releases,installed,tag)" in s
assert "if(!complete)throw new IOException" in s
print("Lab paginated discovery guard passed")
