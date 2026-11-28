import hashlib,json,os,pathlib,re,subprocess,sys
apk=pathlib.Path(sys.argv[1]);tools=pathlib.Path(os.environ["ANDROID_HOME"])/"build-tools/35.0.0"
raw=subprocess.check_output([str(tools/"aapt"),"dump","badging",str(apk)],text=True)
m=re.search(r"package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']+)'",raw)
assert m and m[1]=="com.efg.studio.lab" and re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:-dev)?",m[3])
cert=os.environ["EXPECTED_CERT"]; assert re.fullmatch("[0-9a-f]{64}",cert)
assert apk.name=="EFG-Studio-Lab.apk", "Lab artifact name mismatch"
size=apk.stat().st_size; assert 0<size<=512*1024*1024
digest=hashlib.file_digest(apk.open("rb"),"sha256").hexdigest()
obj=dict(package=m[1],versionCode=int(m[2]),versionName=m[3],file=apk.name,size=size,sha256=digest,certificateSha256=cert,tag="studio-lab-v"+m[2])
(apk.parent/"update.json").write_text(json.dumps(obj))
(apk.parent/"SHA256SUMS").write_text(f"{digest}  {apk.name}\n")
