"""Unpack one protected Actions secret; never print secret contents."""
import base64, json, os, pathlib, re, shlex
folder=pathlib.Path(os.environ["RUNNER_TEMP"])
try:
    b=json.loads(os.environ["SIGNING_BUNDLE"])
    key=base64.b64decode(b["keystore_b64"], validate=True)
    assert 0<len(key)<32768
    values={"STORE_PASSWORD":b["store_password"],"KEY_PASSWORD":b["key_password"],"KEY_ALIAS":b["key_alias"]}
    assert all(isinstance(v,str) and re.fullmatch(r"[A-Za-z0-9_-]{1,100}",v) for v in values.values())
    assert len(values["STORE_PASSWORD"])>=20 and len(values["KEY_PASSWORD"])>=20
    (folder/"studio.p12").write_bytes(key)
    (folder/"studio-sign.env").write_text("\n".join(k+"="+shlex.quote(v) for k,v in values.items())+"\n")
except Exception:
    raise SystemExit("Invalid EFG Studio signing bundle; check secret configuration") from None
