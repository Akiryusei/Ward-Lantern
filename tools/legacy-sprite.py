#!/usr/bin/env python3
'''Generate non-overlapping item pixels with texture references only; no vanilla texture redistributed.'''
from pathlib import Path
from PIL import Image
import zipfile,io,json,sys
root=Path(sys.argv[2]).resolve()/'src/main/resources/assets/wardlantern'
# Vanilla jar already installed by Loom; reads the alpha silhouette only.
with zipfile.ZipFile(sys.argv[1]) as z:
    base=Image.open(io.BytesIO(z.read('assets/minecraft/textures/item/soul_lantern.png'))).convert('RGBA')
    display=json.loads(z.read('assets/minecraft/models/item/generated.json'))['display']
assert base.size==(16,16)
def opaque(x,y):return 0<=x<16 and 0<=y<16 and base.getpixel((x,y))[3]>0
for tex in sorted((root/'textures/item').glob('*.png')):
    name=tex.stem
    if not name.endswith(('_lit','_dim')):continue
    overlay=Image.open(tex).convert('RGBA');assert overlay.size==(16,16)
    elements=[]
    for y in range(16):
        for x in range(16):
            if not opaque(x,y):assert overlay.getpixel((x,y))[3]==0;continue
            # Overlay is strictly opaque/transparent, so each surface has ONE texture.
            alpha=overlay.getpixel((x,y))[3];assert alpha in (0,255)
            texture='#accent' if alpha else '#base'
            face={'uv':[x,y,x+1,y+1],'texture':texture}
            faces={'north':face,'south':face}
            for k,dx,dy in [('west',-1,0),('east',1,0),('up',0,-1),('down',0,1)]:
                if not opaque(x+dx,y+dy):faces[k]=face
            elements.append({'from':[x,15-y,7.5],'to':[x+1,16-y,8.5],'shade':False,'faces':faces})
    assert elements
    model={'gui_light':'front','ambientocclusion':False,'display':display,'textures':{'particle':'minecraft:item/soul_lantern','base':'minecraft:item/soul_lantern','accent':'wardlantern:item/'+name},'elements':elements}
    target=root/'models/item'/f'{name}.json';target.write_text(json.dumps(model,separators=(',',':'))+'\n')
    if name.endswith('_dim'):
        rootmodel=root/'models/item'/f'{name[:-4]}.json'; data=json.loads(rootmodel.read_text());data['parent']='wardlantern:item/'+name;data.pop('textures',None);rootmodel.write_text(json.dumps(data,indent=2)+'\n')
print('Generated non-overlapping 2D variant geometry from alpha masks; no extracted asset written.')
