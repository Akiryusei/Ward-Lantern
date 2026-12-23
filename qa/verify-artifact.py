"""Static packaging gate only; not a substitute for actually playing the mod."""
import argparse, hashlib, json, struct, tomllib, zipfile
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('jar',type=Path);p.add_argument('loader',choices=('fabric','forge','neoforge'));p.add_argument('game',choices=('1.20.1','1.21.1','26.4.1'))
a=p.parse_args()
with zipfile.ZipFile(a.jar) as z:
 names=set(z.namelist()); assert z.testzip() is None
 java_limit={'1.20.1':61,'1.21.1':65,'26.4.1':69}[a.game]
 classes=[n for n in names if n.startswith('dev/wardlantern/') and n.endswith('.class')]; assert classes
 for n in classes:
  data=z.read(n);assert data[:4]==bytes.fromhex('cafebabe')
  assert struct.unpack_from('>H',data,6)[0]<=java_limit,n
 if a.loader=='fabric':
  meta=json.loads(z.read('fabric.mod.json'));assert meta['id']=='wardlantern'
  assert a.game in str(meta['depends']['minecraft']); assert meta['version'].startswith('1.0.0')
  for group in ('main','client'):
   for cls in meta['entrypoints'][group]:
    loc=cls if isinstance(cls,str) else cls['value']; assert loc.split('::')[0].replace('.','/')+'.class' in names
 else:
  assert 'fabric.mod.json' not in names
  meta=tomllib.loads(z.read('META-INF/'+('neoforge.mods.toml' if a.loader=='neoforge' else 'mods.toml')).decode())
  assert any(d['modId']=='wardlantern' for d in meta['mods'])
  deps=meta['dependencies']['wardlantern'];assert any(d['modId']=='minecraft' and a.game in d['versionRange'] for d in deps)
 for n in names:
  if n.startswith(('assets/wardlantern/','data/wardlantern/')) and n.endswith('.json'):json.loads(z.read(n))
 assert any(n.startswith('assets/wardlantern/lang/en_us') for n in names)
 recipe='recipes' if a.game=='1.20.1' else 'recipe'
 assert any(n.startswith(f'data/wardlantern/{recipe}/') for n in names),'missing version-specific recipe resources'
 print(a.game,a.loader,a.jar.name,f'{len(classes)} Ward class files',hashlib.sha256(a.jar.read_bytes()).hexdigest(),'static gate passed')
