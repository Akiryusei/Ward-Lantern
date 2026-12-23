#!/usr/bin/env python3
"""Add the owner-selected MIT notices to six exact reviewed 1.0.0 archives.

The original archives are inputs, never overwritten; no source/class/asset rebuilt.
Use the same per-target layout as qa/reviewed-1.0.0.json.
"""
from pathlib import Path
import argparse, copy, hashlib, io, json, re, tomllib, zipfile

ROOT = Path(__file__).resolve().parents[1]
pins = json.loads((ROOT / "qa/reviewed-1.0.0.json").read_text())
license_files = {n: (ROOT/n).read_bytes() for n in ("LICENSE","LICENSE-NOTICE.md")}
def sha(b): return hashlib.sha256(b).hexdigest()

def converted_metadata(name, data):
    text = data.decode("utf-8")
    if name == "fabric.mod.json":
        original = json.loads(text)
        assert "license" not in original or original["license"] != "MIT"
        # Loom may format or minify the descriptor; modify its parsed field.
        text=json.dumps(dict(original,license="MIT"),ensure_ascii=False,indent=2)+"\n"
        assert json.loads(text)==dict(original,license="MIT")
    else:
        original=tomllib.loads(text)
        text,n=re.subn(r'(?m)^(license\s*=\s*)"[^"]+"',r'\1"MIT"',text)
        assert n==1 and tomllib.loads(text)==dict(original,license="MIT")
    return text.encode()

def licensed(target, original):
    loader=target.split("-")[0]
    meta={"fabric":"fabric.mod.json","forge":"META-INF/mods.toml","neoforge":"META-INF/neoforge.mods.toml"}[loader]
    buf=io.BytesIO()
    with zipfile.ZipFile(io.BytesIO(original)) as src:
        names=src.namelist()
        assert len(names)==len(set(names)) and src.testzip() is None
        assert not any(n.upper().endswith((".SF",".RSA",".DSA",".EC")) for n in names)
        assert not set(names)&license_files.keys()
        with zipfile.ZipFile(buf,"w") as out:
            out.comment=src.comment
            for entry in src.infolist():
                data=src.read(entry)
                out.writestr(copy.copy(entry),converted_metadata(meta,data) if entry.filename==meta else data)
            for name,data in license_files.items():
                entry=zipfile.ZipInfo(name,(2026,12,23,0,0,0))
                entry.external_attr=0o100644<<16
                entry.compress_type=zipfile.ZIP_DEFLATED
                out.writestr(entry,data)
        result=buf.getvalue()
        with zipfile.ZipFile(io.BytesIO(result)) as out:
            assert out.testzip() is None
            assert set(out.namelist())==set(names)|license_files.keys()
            assert all(out.read(n)==src.read(n) for n in names if n!=meta)
            assert all(out.read(n)==v for n,v in license_files.items())
            assert out.read(meta)==converted_metadata(meta,src.read(meta))
    return result

def main():
    if not __debug__: raise RuntimeError("Assertions required")
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--input-dir",type=Path,required=True)
    p.add_argument("--output-dir",type=Path,required=True)
    p.add_argument("--notice-file",type=Path,help="Exact attribution notice from the desired packaging revision")
    a=p.parse_args()
    if a.notice_file: license_files["LICENSE-NOTICE.md"]=a.notice_file.read_bytes()
    src=a.input_dir.resolve(); dst=a.output_dir.resolve()
    assert src!=dst
    out_manifest={}
    for target, row in pins.items():
        relative=Path(target)/row["jar"]
        original=(src/relative).read_bytes()
        assert sha(original)==row["sha256"]
        result=licensed(target,original)
        output=dst/relative;output.parent.mkdir(parents=True,exist_ok=True)
        if output.exists():assert output.read_bytes()==result
        else:output.write_bytes(result)
        out_manifest[target]={"jar":row["jar"],"sha256":sha(result)}
        print(target,sha(result),"unchanged payload except loader license field + two notices")
    manifest=(json.dumps(out_manifest,indent=2)+"\n").encode()
    file=dst/"licensed-1.0.0.json"
    if file.exists(): assert file.read_bytes()==manifest
    else:file.write_bytes(manifest)

if __name__=="__main__":main()
