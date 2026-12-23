"""Generate original sprites, fixed panes and fittings. Minecraft supplies the complete frame."""
import json
from pathlib import Path
from PIL import Image

root = Path("src/main/resources/assets/wardlantern")
tiers = {"": "8b72cd", "iron_": "f9ba32", "diamond_": "48efdf", "netherite_": "655261"}
names = [tier + "ward_lantern" for tier in tiers]

def write(path, data):
    p = root / (path + ".json")
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(data, indent=2) + "\n")

def texture():
    # The faces use the Soul Lantern's 4 x 5 window at UV (1,3).
    swatch = Image.new("RGB", (16, 16), "#7354bc")
    palette = ["5041af", "6856da", "8982ff", "aaa1ff", "dcd8ff", "faf7ff"]
    for y, row in enumerate(["0110", "1331", "2452", "3543", "1221"]):
        for x, pixel in enumerate(row):
            swatch.putpixel((x+1, y+3), tuple(bytes.fromhex(palette[int(pixel)])))
    for i, tint in enumerate(tiers.values()):
        swatch.putpixel((8+i, 0), tuple(bytes.fromhex(tint)))
    (root / "textures/block").mkdir(parents=True, exist_ok=True)
    swatch.save(root / "textures/block/inlay.png")

def overlay(index, dy):
    pieces = []
    def box(a, b, uv, faces, glow=0, tex="#pane"):
        pieces.append({"from":[a[0], a[1]+dy, a[2]], "to":[b[0], b[1]+dy, b[2]],
                       "light_emission":glow, "shade":not glow,
                       "faces":{f:{"uv":uv, "texture":tex} for f in faces}})
    sides = ["north", "south", "west", "east"]
    all_sides = sides + ["up", "down"]
    box([6,1,4.97], [10,6,11.03], [1,3,5,8], sides[:2], 14)
    box([4.97,1,6], [11.03,6,10], [1,3,5,8], sides[2:], 14)
    for x in (5.25,10.75):
        for z in (5.25,10.75):
            box([x-.45,5.75,z-.45], [x+.45,7.35,z+.45], [2,3,5,9], all_sides, 7, "#crystal")
            box([x-.22,7.35,z-.22], [x+.22,7.68,z+.22], [2,5,3,6], all_sides, 11)
    box([5.96,7.1,5.96], [10.04,7.85,10.04], [8+index,0,9+index,1], sides)
    if index:
        box([4.96,.14,4.96], [11.04,.89,11.04], [8+index,0,9+index,1], sides)
    return {"parent":"minecraft:block/block", "textures":{"particle":"#pane","pane":"wardlantern:block/inlay",
            "crystal":"minecraft:block/amethyst_block"}, "elements":pieces}

def sprite(name, index, active):
    # Keep every vanilla frame pixel and the exact six-pixel-wide vanilla outline.
    # Layer one covers only the window and two corner studs inside that silhouette.
    image = Image.new("RGBA", (16,16))
    colors = ["5041af","7562ef","9387ff","c2beff","f3efff"] if active else [
              "2e2847","40355c","59487e","7461a0","9285bd"]
    for y,row in enumerate(["0110","1231","2342","2442","1221"]):
        for x,pixel in enumerate(row):
            image.putpixel((x+6, y+8), tuple(bytes.fromhex(colors[int(pixel)])) + (255,))
    for x in (5,10):
        image.putpixel((x,7), (185,139,249,255))
        if index:
            image.putpixel((x,13), tuple(bytes.fromhex(list(tiers.values())[index])) + (255,))
    path = "item/" + name + ("_lit" if active else "_dim")
    (root / "textures/item").mkdir(parents=True, exist_ok=True)
    image.save(root / ("textures/" + path + ".png"))
    # Inherit every display transform from the same parent as the Soul Lantern.
    write("models/"+path, {"parent":"minecraft:item/generated","textures":{
        "layer0":"minecraft:item/soul_lantern","layer1":"wardlantern:"+path}})
    if not active:
        return model(path)
    # A thin luminous pane over the vanilla generated sprite. Keep the unlit frame.
    pane = {"texture":"#pane","uv":[6,8,10,13]}
    # Explicit elements cannot inherit builtin/generated. Match its 26.4.1 transforms,
    # including vanilla mirroring of the right-hand transform for the left hand.
    write("models/"+path+"_pane", {"gui_light":"front","textures":{"pane":"wardlantern:"+path,"particle":"wardlantern:"+path},
          "display":{"firstperson_righthand":{"rotation":[0,-90,25],"translation":[1.13,3.2,1.13],"scale":[.68]*3},
                     "thirdperson_righthand":{"rotation":[0,0,0],"translation":[0,3,1],"scale":[.55]*3},
                     "fixed":{"rotation":[0,180,0]},
                     "head":{"rotation":[0,180,0],"translation":[0,13,7]},
                     "ground":{"translation":[0,2,0],"scale":[.5]*3}},
          "elements":[{"from":[6,3,7.48],"to":[10,8,8.52],"light_emission":15,"shade":False,
                       "faces":{"north":pane,"south":pane}}]})
    return {"type":"minecraft:composite","models":[model(path),model(path+"_pane")]}

def model(path):
    return {"type":"minecraft:model", "model":"wardlantern:"+path}

def condition(key, yes, no):
    return {"type":"minecraft:condition", "property":"wardlantern:"+key, "on_true":yes, "on_false":no}

texture()
display = {
    "gui":{"rotation":[20,215,0],"translation":[0,4,0],"scale":[1.10]*3},
    "firstperson_righthand":{"rotation":[0,24,0],"translation":[0,6.85,0],"scale":[.43]*3},
    "firstperson_lefthand":{"rotation":[0,204,0],"translation":[0,6.85,0],"scale":[.43]*3},
    "thirdperson_righthand":{"rotation":[80,0,0],"translation":[0,1,-2.5],"scale":[.7]*3},
    "thirdperson_lefthand":{"rotation":[80,0,0],"translation":[0,1,-2.5],"scale":[.7]*3},
    "ground":{"translation":[0,3,0],"scale":[.65]*3}}
write("models/item/frame", {"parent":"minecraft:block/soul_lantern", "display":display})
for i, name in enumerate(names):
    parts = []
    for dy, suffix in enumerate(["", "_hanging"]):
        when = {"hanging":str(bool(dy)).lower()}
        parts.append({"when":when, "apply":{"model":"minecraft:block/soul_lantern"+suffix}})
        for active in (True,False):
            fitting = name + suffix + ("" if active else "_idle")
            parts.append({"when":dict(when,lit=str(active).lower()),"apply":{"model":"wardlantern:block/"+fitting}})
            layer = overlay(i,dy)
            if not active:
                layer["textures"]["pane"] = "wardlantern:block/dim"
                for element in layer["elements"]:
                    element.update(light_emission=0, shade=True)
            write("models/block/"+fitting, layer)
    write("blockstates/"+name, {"multipart":parts})
    write("models/item/"+name, {"parent":"wardlantern:block/"+name, "display":display})
    write("models/item/"+name+"_idle", {"parent":"wardlantern:block/"+name+"_idle","display":display})
    solid = {"type":"minecraft:composite","models":[model("item/frame"),
             condition("lit",model("item/"+name),model("item/"+name+"_idle"))]}
    flat = condition("lit", sprite(name,i,True), sprite(name,i,False))
    write("items/"+name, {"hand_animation_on_swap":False, "model":condition("volume",solid,flat)})
Image.open(root / "textures/block/inlay.png").point(lambda x: x * .49).save(root / "textures/block/dim.png")

# Original ward emblem for Mod Menu, independent of the vanilla item texture.
icon = Image.new("RGB", (16,16), "#1d1830")
for y,row in enumerate([".....vv.....","...vvllvv...",".vvllbbllvv.","vlbbbssbbblv",
                        "vlbbssssbblv","vlbsswwssblv","vlbswwwwsblv","vlbbssssbblv",
                        ".vlbbssbblv.",".vlbbssbblv.","..vlbbbblv..",
                        "...vlbblv...","....vllv....",".....vv....."]):
    for x,pixel in enumerate(row):
        if pixel != ".":
            icon.putpixel((x+2,y+1), tuple(bytes.fromhex(dict(v="8563d2", l="c6a9ff", b="44347e",
                                                          s="757cff", w="e2eeff")[pixel])))
icon.resize((64,64), Image.Resampling.NEAREST).save(root / "icon.png")
