import os, pathlib, re, subprocess, sys
root=pathlib.Path("app/src/main")
allowed=root/"java/com/efg/studio/UpdateCenter.java"
pattern=re.compile(r"\b(?:java\.net\.|okhttp3\.|retrofit2\.|DownloadManager|HttpURLConnection|android\.webkit\.|android\.net\.http\.)")
for f in root.rglob("*"):
    if f.suffix in (".kt",".java") and f!=allowed:
        assert not pattern.search(f.read_text()), f"Network API outside updater: {f}"
tools=pathlib.Path(os.environ["ANDROID_HOME"])/"build-tools/35.0.0"
raw=subprocess.check_output([str(tools/"aapt"),"dump","permissions",sys.argv[1]],text=True)
permissions=set(re.findall(r"name='([^']+)'",raw))
required={"android.permission.INTERNET","android.permission.REQUEST_INSTALL_PACKAGES","android.permission.RECORD_AUDIO"}
assert required<=permissions, (required,permissions)
assert not permissions.intersection({"android.permission.ACCESS_NETWORK_STATE","android.permission.CHANGE_NETWORK_STATE","android.permission.ACCESS_WIFI_STATE","android.permission.CHANGE_WIFI_STATE"})
print("Offline except updater: permission and source checks passed")
