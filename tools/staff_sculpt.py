"""Low-poly exploration staves. Model coordinates are relative to the crystal.
A sweep joins polygonal sections in parallel-transport frames. Positive Y points
towards the pommel. A zero-radius tip uses a degenerate quad (A, B, C, C)."""
from collections import defaultdict
from math import cos, sin, pi, sqrt, radians, tau


def sub(a, b):
    return tuple(x-y for x, y in zip(a, b))


def dot(a, b):
    return sum(x*y for x, y in zip(a, b))


def unit(v):
    length = sqrt(dot(v, v))
    assert length > 1e-7
    return tuple(x/length for x in v)


def cross(a, b):
    return (a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0])


def near_origin(a, b, c):
    """Squared distance to a triangle, including edges and vertices."""
    ab, ac = sub(b, a), sub(c, a)
    n = cross(ab, ac)
    if all(dot(n, cross(x, y)) >= 0 for x,y in ((a,b),(b,c),(c,a))):
        return dot(n,a)**2/dot(n,n)
    def edge(p, q):
        v = sub(q,p)
        t = min(1, max(0, -dot(v,p)/dot(v,v)))
        s = tuple(x+t*y for x,y in zip(p,v))
        return dot(s,s)
    return min(edge(a,b), edge(b,c), edge(c,a))


# Neck diameter, stem radius, inlay position, pommel radius and length, core radius and height.
SHAPES = [
    (3.5,.93,14,1.16,3.2,1.55,2.20), (4.1,1.01,12,1.48,3.6,1.61,1.90),
    (3.4,.79,17,1.36,4.1,1.55,2.30), (2.9,.77,13,1.04,4.6,1.51,2.35),
    (3.8,.87,16,1.25,3.2,1.72,2.17), (3.2,.87,12,1.28,4.5,1.53,2.43),
    (3.7,.90,11,1.34,4.7,1.58,2.31), (4.3,.94,18,1.52,3.4,1.70,2.11),
    (3.2,.86,15,1.14,4.5,1.49,2.25), (4.6,1.08,13,1.58,3.1,1.69,1.81),
    (4.0,.89,16,1.34,3.2,1.61,2.12), (3.8,.86,13,1.25,3.6,1.53,2.14),
    (3.2,.76,16,1.17,4.3,1.41,2.20), (3.6,.90,12,1.26,3.6,1.55,2.41),
    (3.7,.91,17,1.44,3.7,1.72,1.95), (3.2,.81,14,1.19,3.9,1.58,2.23),
    (3.5,.88,15,1.33,3.1,1.74,2.02), (2.9,.75,13,1.02,4.6,1.47,2.40),
    (3.5,.85,17,1.51,3.8,1.58,2.29), (4.5,1.05,12,1.56,3.4,1.72,1.94),
    (3.7,.86,14,1.27,3.9,1.65,2.27), (3.3,.84,16,1.22,4.0,1.70,2.30),
]


def sculpt(index, name, palette, turn, roll, center, tint):
    neck, stem, band, foot, end, radius, height = SHAPES[index-1]
    palette.update(p="64f6ee", a="ffc979")
    batches = defaultdict(list)
    groups = {p: dict(pivot=[0,center,0], speed=0) for p in ("body","core")}
    # A rotation-invariant ellipsoid encloses all crystal vertices even at 110% scale.
    def face(points, mat, part):
        a,b,c,d = points
        n = cross(sub(b,a),sub(c,a))
        if c != d:
            t = cross(sub(c,a),sub(d,a))
            assert dot(n,t) > 0, (name,"folded surface",points)
            n = tuple(x+y for x,y in zip(n,t))
        n = unit(n)
        scaled = [(x/(radius*1.1),y/(height*1.1),z/(radius*1.1)) for x,y,z in points]
        if part == "core":
            assert all(dot(v,v) < 1/1.1**2+.0001 for v in scaled)
        elif min(p[1] for p in points) < height*1.1:
            for i in (1,2) if c != d else (1,):
                assert near_origin(scaled[0],scaled[i],scaled[i+1]) > 1.001, (name,"core clearance",a)
        light = .85-.13*n[1]-.09*n[0]+.06*n[2]
        if mat == "c" or part == "core":
            light += .10
        u = (max(0,min(31,round(31*(light-.4)/.6)))+.5)/32
        rgb = tint(palette[mat],1.18 if mat in "mw" else 1.09 if mat == "c" else 1)
        data = batches[part,rgb]
        normal = [round(k,6) for k in n]
        for x,y,z in points:
            data.extend([round(x,4),round(y+center,4),round(z,4),u,.5,*normal])

    def sweep(path, colors, sides=5, aspect=1, part="body", closed=False, axis=None, fixed=None):
        """Knots are (x,y,z,r). Aspect compresses the cross-section in depth."""
        points = [p[:3] for p in path]
        rings = []
        for i,(x,y,z,r) in enumerate(path):
            j = (i+1)%len(path) if closed else min(i+1,len(path)-1)
            k = (i-1)%len(path) if closed else max(i-1,0)
            t = fixed or unit(sub(points[j],points[k]))
            if axis is None:
                axis = (1,0,0) if abs(t[0]) < .8 else (0,0,1)
            v = unit(cross(t,axis))
            axis = cross(v,t)
            ring = []
            for h in range(sides):
                a = tau*h/sides
                ring.append(tuple(p+r*(cos(a)*s+sin(a)*aspect*l)
                                  for p,s,l in zip((x,y,z),axis,v)))
            rings.append(ring)
        if closed:
            rings.append(rings[0])
        else:
            assert path[0][3] == path[-1][3] == 0
        assert len(colors) in (1,len(rings)-1), (name,len(rings)-1,colors)
        for i,(lo,hi) in enumerate(zip(rings,rings[1:])):
            for j in range(sides):
                a,b,c,d = lo[j-1],lo[j],hi[j],hi[j-1]
                if a == b:
                    b,c = c,d
                face((a,b,c,d), colors[i%len(colors)], part)

    def lathe(profile, colors, sides=8, part="body"):
        direction = 1 if profile[0][0] < profile[-1][0] else -1
        sweep([(0,y,0,r) for y,r in profile], colors, sides, part=part, fixed=(0,direction,0))

    # The hand locator stays at world y=27.5, local y=30.0. No stacked end caps.
    # Each socket flows into the shaft, with a rounded, flared, or pointed counterweight.
    rings = [(3.65,0),(4.35,neck*.5),(5.1,neck*.52)]
    colors = "mm"
    def extend(materials, *sections):
        nonlocal colors
        assert len(materials)==len(sections)
        rings.extend(sections)
        colors += materials

    if index in (1,11,12,16,17):  # Nodes on a living stem
        extend("wmwwcm", (7.3,stem),(8.1,1.33),(8.87,stem),(band,stem*.91),
               (band+.86,1.19),(band+1.6,stem))
    elif index in (2,8,10,20):  # Heavy fittings with a recessed band
        extend("dmcdmwmd", (6.7,1.51),(7.4,1.56),(8.18,1.38),(9.21,1.54),
               (10.1,stem),(band+1,stem),(band+1.64,1.31),(band+2.12,stem))
    elif index in (4,9,13,18):  # Long tapered bolster
        extend("mcmwhm", (6.88,1.1),(8.07,1.15),(10.81,stem),(band+1,stem*.9),
               (band+1.3,stem*1.14),(band+1.8,stem))
    else:
        extend("dcmwmcw", (5.85,1.1),(8.26,1.25),(9.4,1.41),(band,stem),
               (band+.53,1.23),(band+1.38,1.22),(band+1.87,stem))
    extend("wmblm", (26,stem*.98),(26.7,1.21),(27.35,1.01),(32.65,1.01),(33.35,1.22))
    if index in (2,8,10,20):
        extend("dmcm", (34.1,foot),(35.2,foot),(35.85,foot*.84),(36.35,0))
    elif index in (4,7,9,13,18):
        extend("cmh", (34.23,foot),(35.17,foot*.61),(34+end,0))
    elif index in (3,5,15,19,21):
        extend("dmmcm", (33.92,.78),(34.68,foot),(35.37,foot*1.04),
               (34+end*.77,foot*.65),(34+end,0))
    else:
        extend("wmcm", (33.9,.95),(34.75,foot),(34+end*.68,foot*.83),(34+end,0))
    lathe(rings,colors)
    # The facets fit inside the same turning envelope used for the clearance test.
    if index == 22:
        for sign,mat in ((-1,"c"),(1,"p")):
            sweep([(.52*sign,-1.98,0,0),(.83*sign,-.44,0,.68),
                   (.84*sign,.29,0,.71),(.56*sign,1.91,0,0)], mat, 5, part="core")
    elif index in (2,5,8,10,11,15,17,20):
        lathe([(-height,0),(-.58*height,radius*.78),(0,radius),
               (.58*height,radius*.78),(height,0)],"c",7,"core")
    else:
        lathe([(-height,0),(-.28*height,.94*radius),(.18*height,.95*radius),(height,0)],
              "c",6,"core")

    def limb(angle, path, colors, sides=5, aspect=1):
        # Radius, axial position, rib width, optional tangential offset.
        a = radians(angle)
        ca,sa = cos(a),sin(a)
        def place(r,y,w,z=0):
            return (r*ca-z*sa, y, r*sa+z*ca, w)
        sweep([place(*point) for point in path],colors,sides,aspect,
              axis=(ca,0,sa) if abs(path[1][1]-path[0][1])>.01 else (0,1,0))

    def orbit(angle, r, size, color, tilt=0, count=14):
        a,b = radians(angle), radians(tilt)
        path=[]
        for i in range(count):
            t = tau*i/count
            x,y,z = r*sin(t),r*cos(t)*cos(b),r*cos(t)*sin(b)
            path.append((x*cos(a)-z*sin(a),y,x*sin(a)+z*cos(a),size))
        sweep(path,color,4,closed=True,axis=(0,1,0))

    def repeat(n, start, *args):
        for j in range(n):
            limb(start+360*j/n,*args)

    # Each crown is supported at the socket. No camera-facing planes.
    if index == 1:  # Split wood, three budding branches around the seed
        for angle,top in ((8,-3.6),(137,-5.5),(245,-2.7)):
            limb(angle,[(0,4.7,0),(1.65,3.6,.74),(3,1.2,.61,.6),
                        (3.35,-.8,.41,1.2),(3.1,top*.59,.94,1.6),(2.4,top,0,2)],"wwwcc",5,.68)
            limb(angle,[(2.65,1.6,0,.54),(4.27,.65,.85),(5.9,-.81,0,-.54)],"mc",4,.52)
    elif index == 2:  # Three split electrodes with ruby tips
        repeat(3,-26,[(0,4.9,0),(1.7,3.9,1.1),(3.07,2.31,.93),
                      (3.35,-1.55,.66,.35),(3.32,-2.2,.98,.41),(3,-3.26,.78,.54),
                      (2.46,-4.85,0,.75)],"ddmcmc",6)
    elif index == 3:  # Armillary, two intersecting meridians
        orbit(14,4.42,.51,"m",0,16)
        orbit(103,4.17,.35,"c",0,14)
        lathe([(-6.8,0),(-4.94,.84),(-3.91,0)],"hm",5)
    elif index == 4:  # Crescent blade and balancing pearl on the reverse
        limb(178,[(0,4.85,0),(1.95,3.88,1.12),(3.78,2.6,1.52),
                  (4.89,.26,1.57,.37),(4.56,-2.4,1.4,1),(2.89,-4.64,1.04,1.48),
                  (.32,-5.8,.62,1.65),(-2.9,-5.95,0,1.41)],"mmmmcch",7,.65)
        for angle in (45,-56):
            limb(angle,[(0,4.9,0),(1.92,3.48,.62),(3.41,1.3,.44),
                        (3.73,.41,.73),(3.86,-.88,0)],"mmcc",5)
    elif index == 5:  # Ribbed lantern
        lathe([(-6.85,0),(-5.23,.81),(-4.27,2.86),(-3.86,4.68),(-3.53,2.75),(-3.42,0)],"hmmdm",9)
        repeat(4,18,[(0,4.95,0),(2.7,3.1,.58),(3.62,.45,.39),
                     (3.18,-2.7,.34),(2.6,-4.18,0)],"mdmm",4)
        lathe([(2.95,0),(3.36,3.33),(4.64,1.33),(4.89,0)],"hmm",8)
    elif index == 6:  # Three spiralling tongues of fire
        for a,top in ((0,-4.9),(120,-7.44),(240,-3.38)):
            limb(a,[(0,4.88,0),(2.33,3.22,1.07,-.82),(3.53,1.2,1.24),
                    (3.29,-.54,.93,1.65),(2.33,top*.61,1.02,2.07),
                    (.42,top,0,2.69)],"mmcch",6,.64)
    elif index == 7:  # Recurved obsidian wings, ventral spur
        for a in (-9,189):
            limb(a,[(0,4.82,0),(2.57,2.81,.78),(3.53,-.42,1.01,-.74),
                    (5.48,-3.15,1.04,-1.46),(7.35,-4.97,0,-1.98)],"dmmd",6,.74)
            limb(a,[(4.9,-2.65,0,-1.27),(6.2,-.4,1.42,-.44),(6.85,3.17,0,1.83)],"md",5,.54)
        repeat(2,90,[(0,4.59,0),(2.68,2,.69),(3.44,-1.22,0)],"mc",5)
    elif index == 8:  # Beacon spire with twisted braces
        repeat(3,-26,[(0,4.66,0),(2.6,3.17,.81,-1.1),(3.36,.2,.51),
                      (2.86,-3.26,.78,1.2),(.2,-4.5,0)],"mdmm",5)
        lathe([(-8.22,0),(-4.86,1.38),(-4.28,3.65),(-3.71,2.61),(-3.49,0)],"cmmm",8)
        lathe([(2.81,0),(3.3,3.95),(4.33,2.18),(4.8,0)],"mmd",8)
    elif index == 9:  # Trident, spine passes behind the stone
        for a in (16,164):
            limb(a,[(0,4.58,0),(2.6,3.03,.76),(4.18,1.09,.65),
                    (4.22,-2.91,.51),(4.37,-3.71,.94),(3.93,-6.01,0)],"mmmcm",5)
        limb(-90,[(0,4.68,0),(2.51,2.91,.73),(2.96,-1.49,.69),
                  (1.41,-3.79,.75),(.66,-4.83,1.12),(.25,-8.21,0)],"wmcmh",6)
    elif index == 10:  # Furnace drum, flared circular rims
        repeat(5,21,[(0,4.71,0),(3.17,2.36,.87),(3.31,-1.64,.7),(.44,-3.53,0)],"dmd",4)
        for sign in (-1,1):
            lathe([(sign*y,r) for y,r in [(2.66,0),(2.75,3.59),(3.39,4.1),(4.1,3.12),(4.38,0)]],"dmcd",9)
    elif index == 11:  # Bell-shaped mushroom hood and hanging spores
        lathe([(-6.68,0),(-6.15,2.69),(-4.85,4.98),(-2.98,6.02),
               (-2.58,5.75),(-3.36,2.6),(-3.4,0)],"wwwmac",10)
        limb(-90,[(0,4.91,0),(2.72,2.95,.91),(3.13,.21,.84),
                  (2.64,-2.64,1.04),(1.72,-4.1,0)],"wwmw",7)
        for a in (10,154):
            limb(a,[(4.8,-3.91,0),(4.68,-1.92,.25),(4.73,-.92,.68),(4.7,.14,0)],"mcc",5)
    elif index == 12:  # Ram horns curl forwards and back in depth
        for a,s in ((0,1),(180,-1)):
            limb(a,[(0,4.57,0),(2.39,2.66,1.19,-s),(3.5,-.71,1.13,-1.63*s),
                    (4.65,-2.52,.99,-.21*s),(5.12,-1.44,.82,2.22*s),
                    (4.82,1.41,.62,2.7*s),(3.42,2.36,.39,1.57*s),(2.86,1.1,0,.76*s)],"wmwwmww",6)
    elif index == 13:  # Pastoral crook with open front and a suspended light
        limb(184,[(0,4.81,0),(2.37,3.41,.87),(4.05,1.12,.89),
                  (4.37,-1.95,.79,.96),(2.69,-4.67,.72,1.24),(.12,-5.53,.72,.37),
                  (-2.3,-4.98,.66,-1.32),(-3.29,-3.2,.53,-2.23),(-3.27,-2.34,0,-2.31)],"wmmmmmmm",7)
        limb(34,[(4.09,-3.07,0),(4.16,-1.94,.95),(4.29,-.45,0)],"hc",6)
        limb(-78,[(0,4.71,0),(2.5,2.46,.72),(3.07,-.46,0)],"mh",5)
    elif index == 14:  # Sculk feelers rise in alternating pairs
        for a,h in ((30,-5.92),(120,-2.94),(210,-5.92),(300,-2.94)):
            limb(a,[(0,4.77,0),(2.62,3.11,.93),(3.51,.72,.72,.61),
                    (3.13,h*.43,.5,1.43),(4.38,h+.87,.65,1.64),(4.89,h,0,1.55)],"dmmcc",5)
    elif index == 15:  # Gilded honey spirals
        repeat(3,0,[(0,4.9,0),(2.24,3.05,.92,-1.55),(3.67,1.27,.76,-.2),
                    (3.09,-1.66,.7,2.12),(1.23,-3.62,.81,1.55),(0,-4.3,0)],"mmmmm",5)
        lathe([(-6.39,0),(-4.82,1.45),(-3.83,1.86),(-3,0)],"mcm",6)
    elif index == 16:  # Two whorls of opening petals
        repeat(5,23,[(0,4.81,0),(2.45,2.53,1.08),(3.97,.23,1.11,.22),
                     (5.03,-2.85,0,.82)],"mcc",5,1.12)
        repeat(5,50,[(.22,4.6,0),(3.79,2.05,.83),(6.67,.47,0)],"mh",4,1.42)
    elif index == 17:  # Buds branch from a sinuous vine
        for a,h in ((14,-3.9),(139,-1.56),(248,-5.41)):
            limb(a,[(0,4.67,0),(2.18,3.42,.81),(3.56,1.02,.56,.94),
                    (4.32,h+1.84,1.47,1.16),(4.32,h+.71,1.15,.8),(3.4,h,0,.55)],"wwwcc",6)
    elif index == 18:  # Swept primary and three shorter flight feathers
        limb(175,[(0,4.81,0),(2.67,2.63,.81),(4.45,-.29,.87,-.49),
                  (5.34,-3.72,1.34,-1.01),(5.58,-8.31,0,-1.55)],"mmmh",6,.68)
        for i in range(3):
            limb(175,[(2.06,3.09,0),(4.08,.83,.67,i*.81),
                      (6.1,-.91+i,.99,1+i*.94),(8.71,-5.5+i*2.58,0,2+i*1.14)],"mmh",5,.69)
        limb(39,[(0,4.59,0),(2.86,2.38,.88),(3.69,-1.86,0)],"mc",5)
    elif index == 19:  # Revolved loom
        repeat(4,0,[(0,4.55,0),(2.5,2.92,.57,-1.82),(3.24,.34,.51),
                    (2.55,-2.4,.59,1.85),(0,-3.65,0)],"mmcm",5)
        lathe([(-7.04,0),(-6.2,3.61),(-5.74,3.51),(-3.96,1.02),(-3.11,0)],"hmmm",8)
    elif index == 20:  # Twin tapered axe cheeks and transverse axle
        for a in (0,180):
            limb(a,[(0,4.74,0),(3.52,2.06,1.06),(4.1,-1.16,1.3),(4.48,-4.93,0)],"dmd",6)
            limb(a,[(4.04,4,0),(5.55,2.18,1.45),(6.16,-.54,1.68),(5.47,-3.06,1.26),
                    (4.1,-5.04,0)],"mmmh",6,.54)
        repeat(2,90,[(0,4.67,0),(3.11,2.06,.87),(3.8,-.48,0)],"dm",5)
    elif index == 21:  # Fountain with four spreading jets
        lathe([(2.72,0),(2.76,2.7),(1.93,4.31),(3.26,3.61),(4.51,1.64),(4.59,0)],"cmmmm",9)
        repeat(4,32,[(2.34,3.49,0),(3.53,1.48,.6),(3.88,-1.16,.61,.62),
                     (4.62,-2.66,.47,1.35),(6.21,-2.21,0,1.96)],"mmcc",5)
    elif index == 22:  # Counter-coloured double helix
        for a,col in ((20,"c"),(200,"p")):
            path=[(0,4.68,0,0)]
            for j in range(9):
                t=radians(a+j*32)
                r=3.66+.42*cos(j*pi/4)
                path.append((r*cos(t),3.39-j*1.23,r*sin(t),.95-.026*j if j<8 else 0))
            sweep(path,"mm"+col+"mmmm"+col+col,5)
    else:
        raise ValueError(index)
    assert sum(map(len,batches.values())) <= 350*32, name
    return dict(format=2,id=name,groups=groups,cast=dict(turn=turn,roll=roll),
                batches=[dict(part=p,color=c,emissive=p=="core",
                              texture="programmable_staff:textures/entity/staff_finish.png",vertices=v)
                         for (p,c),v in batches.items()])
