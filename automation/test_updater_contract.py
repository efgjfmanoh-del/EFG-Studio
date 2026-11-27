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
assert 'studio-qa-v' in s and 'efgjfmanoh-del/EFG-Studio' in s
assert ET.parse(root/"res/xml/update_paths.xml").getroot()[0].attrib["path"]=="Download/studio-updates/"
print("Updater static integration checks passed")
