"""One portable core, explicit native integration per Minecraft family.
Fail if a verified common rule drifts. Never copy a loader binding over another.
"""
from pathlib import Path
from hashlib import sha256
root=Path(__file__).resolve().parents[1]/'ports'
ref=root/'fabric-26.4.1'
for name in ('Zone.java','Repair.java','Fractures.java'):
 sub=Path('src/main/java/dev/wardlantern')/name
 data=(ref/sub).read_bytes()
 for port in sorted(root.iterdir()):
  if port.is_dir(): assert data==(port/sub).read_bytes(),f'{port.name}/{name}: drift; review both the contract and its test'
 print(name,sha256(data).hexdigest(),'identical across all native source trees')
