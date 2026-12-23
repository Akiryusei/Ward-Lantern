"""Generate and check the held and multipart models. No external artwork.
Run with --write to regenerate after editing the tier overlays or hand transforms.
"""
from pathlib import Path
import argparse
import json

ROOT = Path(__file__).resolve().parents[1] / 'ports'
TIERS = ('ward_lantern', 'iron_ward_lantern', 'diamond_ward_lantern',
         'netherite_ward_lantern', 'creative_ward_lantern')
METAL = 'minecraft:block/soul_lantern'
SIDES = ('north', 'south', 'west', 'east')


def frame(hanging):
    """Leave a 4x5 opening per side. No flame texels or hidden side quads."""
    parts = []
    def add(lo, hi, faces, **options):
        parts.append({'from': lo, 'to': hi, **options, 'faces': {
            side: {'uv': uv, 'texture': '#metal'} for side, uv in faces.items()}})

    h = int(hanging)
    add([5,h,5], [11,h+1,11], dict.fromkeys(SIDES, [0,8,6,9]) | {'down':[0,9,6,15]})
    add([5,h+6,5], [11,h+7,11], dict.fromkeys(SIDES, [0,2,6,3]) | {'up':[0,9,6,15]})
    for x, xface in ((5,'west'), (10,'east')):
        for z, zface in ((5,'north'), (10,'south')):
            add([x,h+1,z], [x+1,h+6,z+1], {xface:[0,3,1,8], zface:[5,3,6,8]})
    add([6,h+7,6], [10,h+9,10], dict.fromkeys(SIDES, [1,0,5,2]) | {'up':[1,10,5,14]})

    # Open links. Split each U/ring into opaque strips so the solid block pass
    # never fills the holes with black. Each plane has an outward face per side.
    def strip(axis, x1, x2, y1, y2, u, v):
        uv = [u,v,u+x2-x1,v+y2-y1]
        a,b = ('north','south') if axis == 'x' else ('west','east')
        def point(x,y):
            return [x,y,8] if axis == 'x' else [8,y,x]
        add(point(x1,y1), point(x2,y2), {a:[uv[2],v,u,uv[3]], b:uv},
            rotation={'origin':[8,8,8], 'axis':'y', 'angle':45}, shade=False)

    def link(axis, bottom, top, v, closed):
        strip(axis, 6.5, 9.5, top-1, top, 11, v)
        if closed:
            strip(axis, 6.5, 9.5, bottom, bottom+1, 11, v+top-bottom-1)
        for x,u in ((6.5,11),(8.5,13)):
            strip(axis, x, x+1, bottom+int(closed), top-1, u, v+1)

    if hanging:
        link('x', 11, 15, 1, True)
        link('z', 10, 12, 10, False)
        strip('z', 6.5, 9.5, 14, 15, 11, 7)
        for x,u in ((6.5,11),(8.5,13)):
            strip('z', x, x+1, 15, 16, u, 6)
    else:
        link('x', 9, 11, 1, False)
        link('z', 9, 11, 10, False)
    return parts


def sync(path, data, write):
    if write:
        if 'elements' in data:
            # One line per cuboid keeps the generated meshes reviewable.
            head = json.dumps({k:v for k,v in data.items() if k != 'elements'}, indent=2)
            body = ',\n    '.join(map(json.dumps, data['elements']))
            path.write_text(head[:-2]+',\n  "elements": [\n    '+body+'\n  ]\n}\n')
        else:
            path.write_text(json.dumps(data, indent=2) + '\n')
    if json.loads(path.read_text()) != data:
        raise ValueError(f'{path} needs regeneration')


def generate(port, write):
    assets = port / 'src/main/resources/assets/wardlantern'
    block = assets / 'models/block'
    item = assets / 'models/item'
    modern = port.name.endswith('-26.4.1')
    if modern:
        # Composite items share a single frame with the floor model.
        path = item / 'frame.json'
        data = json.loads(path.read_text())
        data['parent'] = 'wardlantern:block/ward_frame'
        sync(path, data, write)
    for hanging in (False, True):
        base = 'ward_frame' + ('_hanging' if hanging else '')
        parts = frame(hanging)
        sync(block / (base+'.json'), {'parent':'minecraft:block/block',
             'textures':{'particle':'#metal','metal':METAL}, 'elements':parts}, write)
        for tier in TIERS:
            state = assets / 'blockstates' / (tier+'.json')
            mapping = json.loads(state.read_text())
            test = {'hanging':str(hanging).lower()}
            support, = [s for s in mapping['multipart'] if s['when']==test]
            support['apply']['model'] = 'wardlantern:block/' + base
            sync(state, mapping, write)
            for lit in (False, True):
                suffix = ('_hanging' if hanging else '') + ('' if lit else '_idle')
                overlay = block / (tier+suffix+'.json')
                # The panes now meet the metal exactly. No backing face is present.
                if write:
                    overlay.write_text(overlay.read_text().replace('4.97','5').replace('11.03','11'))
                data = json.loads(overlay.read_text())
                h = int(hanging)
                panes = data['elements'][:2]
                bounds = [([6,h+1,5],[10,h+6,11]), ([5,h+1,6],[11,h+6,10])]
                assert [(p['from'],p['to']) for p in panes] == bounds
                assert all(p['light_emission']==(14 if lit else 0) for p in panes)
                if hanging:
                    continue
                if modern:
                    layers = json.loads((assets/'items'/(tier+'.json')).read_text())['model']['on_true']['models']
                    assert layers[0]['model'] == 'wardlantern:item/frame'
                    opt = layers[1]['on_true' if lit else 'on_false']
                    path = item / (opt['model'].split('/')[-1]+'.json')
                    assert json.loads(path.read_text())['parent'] == 'wardlantern:block/' + overlay.stem
                    continue
                overrides = json.loads((item/(tier+'.json')).read_text())['overrides']
                target, = [o['model'] for o in overrides if o['predicate'].get('wardlantern:volume')
                           and bool(o['predicate'].get('wardlantern:lit')) == lit]
                path = item / (target.split('/')[-1]+'.json')
                data['display'] = json.loads(path.read_text())['display']
                data['textures']['metal'] = METAL
                data['elements'] = parts + data['elements']
                # Legacy item renderers cannot use the modern composite item.
                # Preserve the tier-specific overlays and the original grip verbatim.
                sync(path, data, write)
    print(port.name, '10 held and 20 placed variants checked')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true')
    args = parser.parse_args()
    for name in ('fabric-1.20.1','forge-1.20.1','fabric-1.21.1','neoforge-1.21.1',
                 'fabric-26.4.1','neoforge-26.4.1'):
        generate(ROOT/name, args.write)
