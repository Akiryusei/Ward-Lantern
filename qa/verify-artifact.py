"""Static packaging gate only; not a substitute for actually playing the mod."""
import argparse, hashlib, json, struct, tomllib, zipfile
from pathlib import Path
p=argparse.ArgumentParser()
p.add_argument('jar',type=Path);p.add_argument('loader',choices=('fabric','forge','neoforge'));p.add_argument('game',choices=('1.20.1','1.21.1','26.4.1'))
p.add_argument('--frozen',action='store_true',help='Require the exact reviewed 1.0.0 artifact')
p.add_argument('--reviewed',action='store_true',help='Require the human-reviewed candidate artifact')
p.add_argument('--licensed',action='store_true',help='Require the MIT metadata-only distribution artifact')
a=p.parse_args()
if not __debug__: raise RuntimeError('Assertions required')
digest=hashlib.sha256(a.jar.read_bytes()).hexdigest()
if sum([a.frozen,a.reviewed,a.licensed])>1: p.error('Choose one artifact generation')
if a.frozen or a.reviewed or a.licensed:
 builds=json.loads(Path(__file__).with_name('licensed-1.0.0.json' if a.licensed else 'reviewed-1.0.0.json' if a.reviewed else 'official-1.0.0.json').read_text())
 if builds[a.loader+'-'+a.game]!={'jar':a.jar.name,'sha256':digest}:
  p.error('File name or SHA-256 differs from the frozen build')
with zipfile.ZipFile(a.jar) as z:
 names=set(z.namelist()); assert z.testzip() is None
 java_limit={'1.20.1':61,'1.21.1':65,'26.4.1':69}[a.game]
 classes=[n for n in names if n.startswith('dev/wardlantern/') and n.endswith('.class')]; assert classes
 for n in classes:
  data=z.read(n);assert data[:4]==bytes.fromhex('cafebabe')
  assert struct.unpack_from('>H',data,6)[0]<=java_limit,n
 if a.loader=='fabric':
  meta=json.loads(z.read('fabric.mod.json'));assert meta['id']=='wardlantern'
  assert a.game in str(meta['depends']['minecraft']); assert meta['version']=='1.0.0'
  for group in ('main','client'):
   for cls in meta['entrypoints'][group]:
    loc=cls if isinstance(cls,str) else cls['value']; assert loc.split('::')[0].replace('.','/')+'.class' in names
 else:
  assert 'fabric.mod.json' not in names
  meta=tomllib.loads(z.read('META-INF/'+('neoforge.mods.toml' if a.loader=='neoforge' else 'mods.toml')).decode())
  assert any(d['modId']=='wardlantern' and d['version']=='1.0.0' for d in meta['mods'])
  deps=meta['dependencies']['wardlantern'];assert any(d['modId']=='minecraft' and a.game in d['versionRange'] for d in deps)
 if a.licensed:
  assert (meta['license'] if a.loader=='fabric' else meta['license'])=='MIT'
  assert z.read('LICENSE')==Path(__file__).resolve().parents[1].joinpath('LICENSE').read_bytes()
  # The distribution was sealed before documentation wording was shortened.
  assert hashlib.sha256(z.read('LICENSE-NOTICE.md')).hexdigest()=='d651fff12716a186a32a58e461fb64676b5467ed719795d3208e0b295188e373'
 for n in names:
  if n.startswith(('assets/wardlantern/','data/wardlantern/')) and n.endswith('.json'):json.loads(z.read(n))
 assert any(n.startswith('assets/wardlantern/lang/en_us') for n in names)
 recipe='recipes' if a.game=='1.20.1' else 'recipe'
 assert any(n.startswith(f'data/wardlantern/{recipe}/') for n in names),'missing version-specific recipe resources'
 print(a.game,a.loader,a.jar.name,f'{len(classes)} Ward class files',digest,'static gate passed')
