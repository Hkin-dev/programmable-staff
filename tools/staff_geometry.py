"""Build the 27 held meshes. Run from anywhere with Python 3.10+.
Each row reads from the spine outward, then reflects. A slash separates
independent left/right halves (both read outwards). Rows run from +6 to -6.
m metal, h bright edge, d dark frame, w stock, c inlay, . negative space.
"""
from collections import defaultdict
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/programmable_staff/staff_meshes"
METALS = dict(copper="df894a", gold="ffbf36", silver="b5d5da", iron="8390aa",
              rose="e889a3", sea="55b6a1", purple="8c609e", brass="d08538")
# The second number is the winding angle (degrees). The last is wrist roll.
DESIGNS = {
    "apprentice_staff_v2": ("copper", "996038", "bb73ff", 90, 6,
        ". . . . ...h ...w ...w ...w ..mw wwm wm m w"),
    "sorcerer_staff": ("gold", "65758c", "bb65fc", 135, -10,
        "h mm .mm ..mm ...m ...m ...d ...m ..mm .mm mc m d"),
    "expert_staff": ("silver", "e4dcbc", "8376d1", 180, 9,
        "....h ...hm ...mm ...mm ...md ...md ...md ...m ..mm .mmd mcm mm m"),
    "master_staff": ("gold", "b56b29", "78edff", 270, 13,
        "h m mm...h .mm.mm ..mmm ...m ...mmmh ...m ..mmm .mm.mm mm...h m m"),
    "gale_staff": ("silver", "b7c9bc", "44e9e0", 225, 16,
        "......h .....hm ....hmm ....mm ...mm.h ...m.hm ...mmm ...mmmh ..mmhm .mcm mmm m d"),
    "weaver_staff": ("gold", "553b63", "da83ff", -180, -14,
        "m mh .mm ..mmh ...mmm ...mm ...m ...mm ...mmm ..mmh .mm mc m"),
    "siege_staff": ("iron", "484859", "ff5927", 90, 4,
        ". . ...mm .h.mm .mmmm ...mm ...dd ...md ...mm ..mm .mdm mcm dd"),
    "conduit_staff": ("copper", "256965", "5cf5d4", -135, -9,
        "mm d mm .mm ..mm ...m ...mh ...mm ...md ..mm mmm mc d"),
    "chaos_staff": ("rose", "583365", "c87aff", -270, 17,
        "..c/. .mm/. mm/m .mm/..cm ..mm/...m ...m/...mm ...m/...md ...mm/...m ...md/..mm ..mm/.mm mmm/mm mcm md"),
    "material_staff_01": ("copper", "865532", "40dc81", 90, -8,
        ". . ...c ...cm ...cm ...mw ...wc ...cm ..cm .mwm wwm wm w"),
    "material_staff_02": ("iron", "636075", "ff4248", -90, 7,
        ". c mm .md ..md ...mm ...mc ...md ...mm ..md .md mc d"),
    "material_staff_03": ("gold", "684527", "558dfa", 180, 8,
        ". h m...h mmmmm ....m ...mm ...mmh ...mm ..mmm .mm.h mmm mc w"),
    "material_staff_04": ("sea", "317773", "61edff", 135, 14,
        ". ....h ....c ...mc ...mc ...m..h ...m.cc ...mmc ..mmc .mcm mmm m w"),
    "material_staff_05": ("silver", "999248", "98ffcc", -90, -6,
        ". m mmh mmmm ...m ...d ...m ...m ...d ...m mmmm mm w"),
    "material_staff_06": ("gold", "9c4733", "ff9b27", 225, 12,
        "...h ...m ...m ...mc ...mm ...cm ...mm ...mc ..mcm .mmw wmm wm w"),
    "material_staff_07": ("purple", "453350", "ce65ff", -180, -12,
        ". ..h ..mm ...md ...md ...md ...m..c ...m.mm ...mmm ..mmm .mdm md d"),
    "material_staff_08": ("silver", "a07494", "75ffe4", 90, 5,
        "h hm mmm dddd ...w ...w ...d ...w ...w ...d mmmm mc d"),
    "material_staff_09": ("sea", "245955", "59f1d7", 180, 7,
        "h m m..h m..m ...mm ...m ...m ...m ...m ..mm mmm mc w"),
    "material_staff_10": ("brass", "534f5a", "ff7424", -90, -5,
        ". . ...d ...m mmmm ...md ...cd ...md ...cd ...md mmmm md d"),
    "material_staff_11": ("copper", "8e3c49", "ffb455", 135, -7,
        ". h whw wwwwhm ...whm ...ddm ...w ...w ...m ..mw .mm mc w"),
    "material_staff_12": ("silver", "dacba5", "ffe39b", -135, 8,
        ". ..h ..ww ...w ..ww ...w ...ww ...w ..ww ...w .www mm w"),
    "material_staff_13": ("purple", "e2d6b4", "ffdf91", 180, -16,
        ".h/. .mm/. ..mm/. ...mm/. ...mm/. ...mw/. ...mw/. ...mw/....h ...mm/...mm ..mm/.mmm mmm/mm mc m"),
    "material_staff_14": ("purple", "283048", "28e9d3", -225, 15,
        ". .....c ....cm ....m ...mm ...m ...d..c ...m.cm ...mmm ..md .mm mc d"),
    "material_staff_15": ("gold", "533c2e", "ff9521", 180, -9,
        ". mm mmm .mmm ..mm ...mm ...md ...mm ..mm .mmm mmm mc d"),
    "material_staff_16": ("silver", "265e54", "98f586", 135, 11,
        ". ...h ...c ...c ...m.h ...m.c ...mmc ...mc ..mc .mcm mmm mc w"),
    "material_staff_17": ("sea", "54783a", "acff58", -180, -10,
        "c cm .cm ..cm ...m ...w ...w.h ...wmc ...mc ..mm .mm mw w"),
    "test_staff": ("gold", "73452e", "ffaf4e", 270, 10,
        "h m...h mm.mm .mmm ...mm ...mm ...md ...mm ...mm mmmm ddd mcm m"),
}

PITCH = .84
CENTER = -2.5


def tint(rgb, factor):
    return 0xff000000 | sum(min(255, round(int(rgb[i:i+2], 16)*factor)) << (16-4*i)
                            for i in (0, 2, 4))


def build(name, design):
    metal, wood, crystal, turn, roll, rows = design
    palette = dict(m=METALS[metal], h="fff3bc" if metal in ("gold","copper","brass") else "e5fcff",
                   d="41364a", w=wood, c=crystal, l="664132", b="372836")
    batches = defaultdict(list)
    groups = {p: dict(pivot=[0, CENTER, 0], speed=0) for p in ("body", "core")}

    def face(center, lengths, axis, sign, mat, shade=1, part="body"):
        # Cyclic basis and outward winding. Sample the existing 32-pixel grey ramp.
        a, b = (axis+1)%3, (axis+2)%3
        normal = [0]*3
        normal[axis] = sign
        rgb = tint(palette[mat], 1.09 if mat in "mcw" else 1)
        data = batches[part, rgb]
        u = round((max(0, min(31, round(31*(shade-.4)/.6)))+.5)/32, 6)
        for i,j in ((-1,-1),(1,-1),(1,1),(-1,1)):
            v = list(center)
            v[axis] += lengths[axis]*sign/2
            v[a] += lengths[a]*i/2
            v[b] += lengths[b]*j*sign/2
            data.extend([round(x,4) for x in v]+[u,.5]+normal)

    def surface(cells, pitch, part):
        for xyz, mat in cells.items():
            x,y,z = xyz
            pos = (x*pitch, CENTER+y*pitch, z*pitch)
            for axis in range(3):
                for sign in (-1,1):
                    other = list(xyz)
                    other[axis] += sign
                    if tuple(other) in cells:
                        continue
                    shade = (.74 if sign>0 else .9) if axis==0 else (
                        (.58 if sign>0 else 1) if axis==1 else
                        1 if (x,y-1,z) not in cells else
                        .62 if (x,y+1,z) not in cells else
                        .92 if x<0 else .78)
                    face(pos,[pitch]*3,axis,sign,mat,shade,part)

    crown = {}
    assert len(rows.split()) == 13
    for y,row in enumerate(rows.split(), -6):
        halves = row.split("/")
        assert halves[0][0] == halves[-1][0]
        for sign, half in ((-1,halves[0]), (1,halves[-1])):
            for i,mat in enumerate(half):
                if mat == ".":
                    continue
                depth = 1 if mat in "cd" or (i<=1 and y>=4) else 0
                for z in range(-depth,depth+1):
                    crown[sign*i,y,z] = mat
    # The trident's center prong is supported from behind the spinning jewel.
    if name == "material_staff_09":
        for y in range(-3, 4):
            crown[0,y,3] = "w"
        for z in (1,2):
            crown[0,-3,z] = crown[0,3,z] = "m"
        crown[0,3,0] = "m"
    # Verify a physical path from every ornament to the socket, including in depth.
    loose = set(crown)
    pending = [(0,6,0)]
    while pending:
        point = pending.pop()
        if point not in loose:
            continue
        loose.remove(point)
        for axis in range(3):
            for step in (-1,1):
                neighbor = list(point)
                neighbor[axis] += step
                pending.append(tuple(neighbor))
    assert not loose, (name, loose)
    surface(crown,PITCH,"body")

    # Square ferrules and a leather grip centered on the original y=27.5 hand locator.
    bands = [(3.6,2.55,"m"),(4.3,2.18,"d"),(5.1,2.18,"m"),(7,1.72,"w"),
             (7.65,1.9,"c"),(8.3,1.98,"m"),(16,1.7,"w"),(16.7,1.84,"m"),
             (22.6,1.7,"w"),(23.5,2.05,"m"),(24.2,1.98,"d"),(24.8,2.1,"m"),
             (30.2,1.92,"l"),(30.9,2.1,"m"),(31.7,1.95,"d"),(32.5,2.25,"m"),(33.2,1.47,"c")]
    if name in ("material_staff_01","material_staff_09","material_staff_11","material_staff_16"):
        bands[6:8] = [(12,1.7,"w"),(12.65,1.86,"m"),(18,1.7,"w"),(18.65,1.86,"m")]
    if name in ("siege_staff","material_staff_10","material_staff_08","test_staff"):
        bands = [(y,w*1.12 if y<24 else w,m) for y,w,m in bands]
    # Different silhouettes below the crown: plain sapling, fluted metal,
    # tapered wind lance, furnace sleeve, jointed bamboo and inlaid scepter.
    if name == "apprentice_staff_v2":
        bands = [(3.8,2.2,"m"),(10,1.66,"w"),(11,1.8,"l"),(23,1.66,"w"),
                 (24.8,1.92,"m"),*bands[-5:-3],(32.2,1.75,"w")]
    elif name in ("master_staff","weaver_staff","material_staff_03","material_staff_15","test_staff"):
        bands[:7] = [(3.8,3.3,"m"),(4.6,2.7,"d"),(5.6,2.5,"m"),
                     (7.9,2.15,"c"),(8.7,2.5,"m"),(9.5,2.1,"d"),(15.5,1.65,"w")]
        bands[-3:] = [(31.7,2.4,"d"),(32.6,2.8,"m"),(33.9,1.92,"c"),(34.6,1.12,"m")]
    elif name in ("gale_staff","expert_staff","material_staff_04","material_staff_13"):
        bands[:7] = [(4,2.8,"m"),(5,2.1,"c"),(6,1.88,"m"),(10,1.4,"w"),(10.6,1.8,"m"),
                     (11.2,1.8,"c"),(11.8,1.8,"m"),(15.6,1.45,"w")]
        bands[-3:] = [(31.5,2.0,"c"),(32.8,1.66,"m"),(34.2,1.0,"m")]
    elif name in ("siege_staff","material_staff_02","material_staff_10"):
        bands[:7] = [(4.2,3.45,"d"),(5.1,3.45,"m"),(6,2.7,"d"),(7,2.7,"c"),
                     (8,2.7,"d"),(9.1,3.0,"m"),(15,1.95,"w")]
        bands[-3:] = [(32,2.72,"d"),(32.8,2.72,"c"),(33.7,2.94,"m")]
    elif name in ("material_staff_05","material_staff_12","material_staff_17"):
        bands = [(3.8,2.55,"m")] + [seg for i in (4,10,16) for seg in
                 ((i+.6,2.2,"m"),(i+1.3,2,"d"),(i+5.9,1.68,"w"))] + bands[-8:]
    elif name in ("conduit_staff","chaos_staff","material_staff_07","material_staff_14"):
        bands[:7] = [(3.7,2.66,"m"),(4.6,2.15,"c"),(6.6,1.66,"d"),(7.5,2.4,"m"),
                     (8.4,2.4,"c"),(9.3,2.4,"m"),(15.6,1.65,"w")]
        bands[-3:] = [(31.9,2.38,"m"),(33.8,1.65,"c")]
    start = CENTER+6.5*PITCH
    for k,(end,width,mat) in enumerate(bands):
        height = end-start
        assert height > 0, (name,k,start,end)
        count = max(1,round(height))
        for n in range(count):
            mid = start+height*(n+.5)/count
            for axis in (0,2):
                for side in (-1,1):
                    for lane in (-1,1):
                        center = [0,mid,0]
                        center[2-axis] = lane*width/4
                        size = [width,height/count,width]
                        size[2-axis] /= 2
                        shade = .95 if lane<0 else .69
                        if count>2 and (n*3+lane+k)%5==0:
                            shade -= .12
                        face(center,size,axis,side,"b" if mat=="l" and n%2 else mat,shade)
        for sign,index in ((-1,k-1),(1,k+1)):
            # Expose only the wider side of a join, avoiding coincident end faces.
            if index<0 or index>=len(bands) or bands[index][1]<width:
                face((0,(start+end)/2,0),(width,height,width),1,sign,mat,.8)
        start = end

    # Keep a clearance envelope around the turning crystal even at maximum flare.
    gem = {}
    if name=="chaos_staff":
        palette["p"]="56e3f7"
        for sign,mat in ((-1,"c"),(1,"p")):
            for y in (-1,0,1):
                gem[sign,y,0] = mat
                gem[sign,y,sign] = mat
            gem[sign,sign*2,0] = mat
        size = .70
    else:
        size = .75 if name!="apprentice_staff_v2" else .73
        for x in range(-1,2):
            for y in range(-1,2):
                for z in range(-1,2):
                    if abs(x)+abs(y)+abs(z)<=2:
                        gem[x,y,z] = "c"
        if name not in ("material_staff_02","siege_staff","material_staff_10","test_staff"):
            gem[0,-2,0] = gem[0,2,0] = "c"
    for x,y,z in crown:
        for (i,j,k) in gem:
            dy = max(0,abs(y)-.5)*PITCH
            radius = (max(0,abs(x)-.5)**2+max(0,abs(z)-.5)**2)**.5*PITCH
            assert dy >= (abs(j)+.5)*size*1.1 or radius >= ((abs(i)+.5)**2+(abs(k)+.5)**2)**.5*size*1.1, (name,x,y,i,j)
    surface(gem,size,"core")
    return dict(format=2,id=name,groups=groups,cast=dict(turn=turn,roll=roll),
                batches=[dict(part=p,color=c,emissive=p=="core",
                              texture="programmable_staff:textures/entity/staff_finish.png",vertices=v)
                         for (p,c),v in batches.items()])


if __name__=="__main__":
    meshes = {name:build(name,d) for name,d in DESIGNS.items()}
    assert set(meshes)=={p.stem for p in OUT.glob("*.json")}
    for name,mesh in meshes.items():
        (OUT/(name+".json")).write_text(json.dumps(mesh,separators=(",",":")),encoding="utf8")
        print(name,sum(len(b["vertices"])//16 for b in mesh["batches"]))
