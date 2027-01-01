#version 150

uniform sampler2D Scene;
uniform sampler2D Depth;
uniform sampler2D Terrain;
uniform sampler2D Bodies;
uniform mat4 Unclip;
uniform mat4 Clip;
uniform vec3 Centre;
uniform vec3 Phase;  // time since contact, world seconds, Sun Sight
uniform int Count;
in vec2 uv;
out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * vec3(.1031,.11369,.13787));
    p += dot(p, p.yzx + 19.19);
    return fract((p.x + p.y)*p.z);
}

float noise3(vec3 p) {
    vec3 b = floor(p), f = fract(p);
    f = f*f*(3.-2.*f);
    vec4 d = vec4(1,0,1,0);
    return mix(mix(mix(hash(b),hash(b+d.xww),f.x),mix(hash(b+d.wxw),hash(b+d.xxw),f.x),f.y),
        mix(mix(hash(b+d.wwx),hash(b+d.xwx),f.x),mix(hash(b+d.wxx),hash(b+d.xxx),f.x),f.y),f.z);
}

float billow(vec3 p) {
    return .55*noise3(p) + .27*noise3(p.yzx*2.18) +
        .13*noise3(p.zxy*4.41) + .05*noise3(p*9.03);
}

mat2 spin(float a) {
    return mat2(cos(a),-sin(a),sin(a),cos(a));
}

vec3 tint(int element) {
    if (element == 1) return vec3(1.,.166,.033);
    if (element == 2) return vec3(.195,.433,1.);
    if (element == 4) return vec3(.52,.81,1.);
    if (element == 8) return vec3(.282,.945,.385);
    return vec3(1.,.48,.067);
}

// Emission accumulates in the remaining headroom of the framebuffer.
vec3 emitLight(vec3 base, vec3 flux) {
    return 1. - (1. - clamp(base,0.,1.))*exp(-max(flux,vec3(0.)));
}

// Both photospheres use the same world-space flow before and during first contact.
vec3 surface(vec3 n, float t, float day, float limb, float tide) {
    n.xz = spin(t*.061)*n.xz;
    vec3 p = n*5.2 + vec3(.07*t,2.,.09*t);
    float a = billow(p + .64*sin(p.zxy*.96 + .25*t));
    vec3 q = p + vec3(a,1.-a,.6*a)*2.13;
    float b = billow(2.75*q.yzx + .18*t);
    float c = noise3(q*11. + 2.6*b);
    float vein = 1. - smoothstep(.008,.088,abs(b-.49));
    float small = 1. - smoothstep(.01,.11,abs(c-.45));
    float edge = limb*limb;
    float hot = clamp(a*.85 + b*.68 + c*.25 - .36 + .075*vein,0.,1.);
    vec3 fire = mix(vec3(.84,.113,.006),vec3(1.,.605,.038),smoothstep(.045,.5,hot));
    fire = mix(fire,vec3(1.,.985,.762),smoothstep(.49,.91,hot));
    fire += vec3(.09,.176,.106)*(small*.32 + vein*.44 + edge*1.5);
    vec3 ash = mix(vec3(.009,.004,.024),vec3(.142,.019,.169),a*b*1.32);
    float crack = smoothstep(.42,.74,a)*vein*vein*(.32+c*.81);
    ash += vec3(.96,.068,.065)*(crack*.81 + small*.038*c);
    ash += vec3(.45,.063,.65)*edge*(.33+b) + vec3(1.,.32,.11)*edge*edge;
    vec3 result = mix(ash,fire,day);
    vec3 rim = mix(vec3(1.,.189,.45),vec3(1.,.78,.21),day);
    return emitLight(result, rim*(pow(limb,6.)*2.4 + tide*(.5+1.5*b)));
}

// The corona follows the circumference and breaks up into fine radial streamers.
vec3 corona(vec3 tangent, float r, float t, float day) {
    float miss = length(tangent);
    float h = max(0.,miss/r - 1.);
    if (h > 2.95 || miss < .96*r) return vec3(0.);
    vec3 v = tangent/max(.001,miss);
    v.xz = spin(.051*t)*v.xz;
    float rope = noise3(v*7. - h*1.9 + .22*t);
    vec3 w = v + .045*sin(v.yzx*6. + rope + .63*t + h*2.7);
    float filament = noise3(w*31. - h*2. + t*.26);
    float fine = noise3(w*89. + filament*1.8 - h*3. + t*.34);
    float jet = (.25 + rope*rope*1.7)*(.23+1.18*filament*filament+.52*fine*fine);
    float prominence = max(0.,h-.21*jet);
    float ray = exp(-h*3.4)*jet;
    float limb = exp(-h*42.)*1.86 + exp(-prominence*13.)*jet;
    float curl = abs(h-.048-.057*rope-.071*sin(6.*filament+.53*t));
    limb += exp(-curl*64.)*rope*rope*1.68;
    vec3 outer = mix(vec3(.49,.043,.82),vec3(1.,.279,.034),day);
    vec3 inner = mix(vec3(1.,.079,.196),vec3(1.,.636,.117),day);
    return outer*(ray*1.51 + .22*exp(-h*1.9)) + inner*limb +
        vec3(1.,.79,.55)*exp(-h*106.)*1.73;
}

// The normal stays in world space. Surface filaments turn with the star rather than the screen.
vec3 plasma(vec3 n, float t, int stage, int element, bool cold, float limb) {
    n.xz = spin(t*.076)*n.xz;
    vec3 p = n * 4.7 + vec3(3.,.07*t,0.);
    float a = billow(p + sin(p.zxy*.82 + t*.32)*.53);
    vec3 warped = p + vec3(a,1.-a,.6*a)*1.62;
    float b = billow(warped*2.77 + vec3(t*.121,.03*t,.15*t));
    float cells = noise3(warped*11. + b*2.);
    float veins = 1.-smoothstep(.015,.105,abs(b-.49));
    vec3 pigment = cold ? vec3(.17,.82,1.) : tint(element & 15);
    if (stage == 3) {
        vec3 ash = vec3(.018,.1,.16);
        vec3 lava = vec3(.14,.64,1.);
        float crust = smoothstep(.52,.79,a) * veins;
        return ash*(.55+b) + lava*(crust*.42+pow(limb,7.)*.95)
            + vec3(.23,.04,.25)*pow(limb,2.);
    }
    if (stage == 0) {
        float shell = smoothstep(.025,.09,abs(a-.48));
        return mix(vec3(1.,.75,.26)+vec3(.14,.25,.46)*veins,
            vec3(.24,.055,.022)+vec3(.53,.18,.018)*b, shell)+vec3(.9,.38,.06)*limb*limb;
    }
    float hot = clamp(1.30*a + .86*b + .25*cells - .6, .0, 1.);
    vec3 color = mix(pigment*vec3(.78,.53,.57), pigment, smoothstep(.08,.48,hot));
    color = mix(color,vec3(1.,.972,.82),smoothstep(.38,1.09,hot)*.93);
    if ((element & 15) == 8 && stage == 1) color += vec3(.14,.5,.07)*veins;
    if ((element & 15) == 4 && stage == 1) color += vec3(.55,.65,1.)*pow(veins,7.)*a;
    if (stage == 1 && (element & 16) != 0)
        color = mix(color,vec3(.077,.009,.122),1.-smoothstep(.29,.4,a));
    return color + (.45*pigment + .25)*limb*limb;
}

vec3 composite(vec3 base, vec3 ray, float wall, vec3 normal, vec4 ball, vec4 info) {
    float distanceToStar = max(.0001,length(ball.xyz));
    float ahead = dot(ball.xyz,ray);
    float r = ball.w;
    int stage = int(info.x);
    bool dark = stage == 3;
    bool chilled = mod(info.w,2.) > .5;
    int element = int(info.z);
    float time = chilled ? 0. : Phase.y;
    // Local spill from the corona. Use scene depth so the illuminated faces change
    // as each chunk tumbles, and the inner wall of the crater catches the same light.
    if (dark && abs(wall-ahead) < 49.) {
        vec3 light = ball.xyz - ray*wall;
        float d = length(light);
        if (d < 49.) {
            float face = max(0.,dot(normal,light/max(d,.001)));
            float rim = pow(clamp(1.+dot(normal,ray),0.,1.),3.);
            float falloff = (1.-smoothstep(27.,49.,d))*(1.-.55*smoothstep(0.,42.,wall-ahead));
            vec3 lightColor = chilled ? vec3(.21,.66,1.) : vec3(.96,.115,.61);
            vec3 reflection = (.52+base*1.36)*lightColor*(.044+.54*face+.39*rim);
            base = emitLight(base,reflection*falloff*(Phase.z>.5 ? .56 : 1.));
        }
    }
    if (ahead < -r || ahead > wall + r*1.5) return base;
    vec3 tangent = ray*ahead-ball.xyz;
    float miss = length(tangent);
    // Angular glare is independent of the physical photosphere and of collision distance.
    float glow = stage >= 2 && stage <= 3 ? max(r,distanceToStar*.021) : r;
    if (miss > glow*5.5) return base;

    float u = miss / r;
    float v = miss / glow;
    float halo = max(.0,v-1.);
    vec3 hot = dark ? vec3(1.,.169,.039) : stage == 1 ? tint(element & 15) : vec3(1.,.605,.164);
    if (chilled) hot = vec3(.29,.72,1.);
    float sky = smoothstep(.0,glow*.6,wall - ahead + r);
    vec3 result;
    if (stage>=2 && !chilled && glow == r) {
        vec3 flux = corona(tangent,r,time,dark ? 0. : 1.);
        result = emitLight(base,flux*sky*(Phase.z>.5 ? .68 : 1.));
    } else {
        vec3 dir = tangent / max(.001,miss);
        vec3 curl = dir * 7.5;
        curl.xz = spin(time*.11)*curl.xz;
        float plumes = noise3(curl - v*.28 + time*.17);
        float rays = noise3(curl*4. - v*.09 - time*.225);
        float edge = halo - (.17*plumes*plumes+.061*rays);
        float fire = exp(-max(0.,edge)*8.)*(.39+.48*plumes);
        float haze = exp(-halo*1.93)*(.24+.37*rays*rays);
        result = base + hot*(fire + haze)*sky;
        if (glow > r && !dark) {
            float flare = smoothstep(1.,3.,glow/r);
            float streak = exp(-min(abs(dir.x),abs(dir.z))*26.)*exp(-v*.87);
            vec3 sunlight = mix(vec3(1.,.53,.08),vec3(1.,.98,.72),1.-smoothstep(.18,1.15,v));
            result = mix(result,sunlight,flare*sky*(1.-smoothstep(.74,1.35+plumes*.15,v)));
            result += hot*flare*sky*streak*.68;
        }
        if (dark) result += vec3(.39,.11,.47)*exp(-halo*2.)*plumes*sky;
    }
    if (v>1.5) return result;

    bool inside = distanceToStar < r;
    float pixel = max(.002,distanceToStar/(float(textureSize(Scene,0).y)*r));
    float mask = 1. - smoothstep(1.-min(.09,pixel),1.+min(.09,pixel),u);
    if (mask > .0 || inside) {
        float h = sqrt(max(.0,r*r-miss*miss));
        float entry = ahead - h;
        if (entry > wall) return base;
        vec3 n = normalize(ray*(inside ? ahead+h : entry)-ball.xyz);
        float limb = clamp(1.-abs(dot(n,ray)),0.,1.);
        vec3 color = stage>=2 && !chilled ? surface(n,time,dark ? 0. : 1.,limb,0.) :
            plasma(n,time,stage,element,chilled,limb);
        if (inside) {
            float veil = Phase.z>.5 ? .19 : dark ? .92 : .74;
            result = mix(base,color,veil);
        } else {
            result = mix(result,color,mask);
        }
    }
    if (!inside && info.w>=2. && u>1.) {
        float ring = exp(-abs(v-1.25)*32.);
        result += (hot+.24)*ring*.46*sky;
    }
    if (stage == 0) result = mix(result,base,smoothstep(34800.,36000.,info.y)*.83);
    return result;
}

// Intersect the two small, short-lived cores and the later remnant independently.
float coreHit(vec3 ray, vec3 center, float radius, out vec3 side) {
    float depth = dot(center,ray);
    side = ray*depth-center;
    float z2 = radius*radius-dot(side,side);
    if (radius<.01 || z2<0. || depth+radius<=0.) return 1e9;
    return max(.0,depth-sqrt(z2));
}

// Distances to adjoining plates on the stellar crust, sampled in material space.
vec2 fault(vec3 p) {
    vec3 cell = floor(p);
    vec3 v = fract(p);
    vec2 d = vec2(8.);
    float code = .0;
    for (int j=0;j<27;++j) {
        vec3 g = vec3(j%3,(j/3)%3,j/9)-1.;
        vec3 k = cell+g;
        vec3 h = fract(k*vec3(.1031,.11369,.13787));
        h += dot(h,h.yzx+19.19);
        h = fract((h.xxy+h.yzz)*h.zyx);
        vec3 offset = g+.08+.84*h-v;
        float t = dot(offset,offset);
        if (t<d.x) code = h.z;
        d = vec2(min(d.x,t),min(d.y,max(d.x,t)));
    }
    return vec2(sqrt(d.y)-sqrt(d.x),code);
}

vec3 crust(vec3 n, vec3 flow, float day, float limb, float load, float age) {
    float t = age*.05;
    vec3 p = n*4.3;
    vec3 kink = abs(fract(p*1.75+.065*sin(p.zxy*8.))-.5);
    p += .47*kink + .18*sin(p.yzx*1.74+1.45*sin(p.zxy*3.4));
    vec2 cell = fault(p);
    float thickness = max(.008,load*.033);
    float raw = exp(-cell.x*37.);
    float fissure = 1.-smoothstep(.0,thickness,cell.x);
    float heat = .62+.38*sin(3.1*t + 19.*cell.y + 4.*n.y);
    vec3 shade = mix(vec3(.96,.051,.51),vec3(1.,.39,.047),day);
    float fire = billow(n*8.4 + vec3(.4*t,-.1*t,0.));
    float seam = noise3(n*34.+2.4*fire+t*.22);
    float flake = noise3(n*87.+2.9*seam);
    float trench = smoothstep(.52,.87,cell.y*.68+fire*.58+.23*(seam-.5))*load;
    float warmth = smoothstep(.14,.77,fire+.2*sin(t+3.*n.y));
    vec3 shell = surface(flow,t,0.,limb,0.);
    float heatMap = smoothstep(.12,1.09,.67*warmth+.57*seam+.24*flake-.17);
    vec3 molten = mix(vec3(.46,.006,.012),vec3(1.,.32,.019),heatMap);
    molten = mix(molten,vec3(1.,.98,.68),smoothstep(.5,.98,heatMap));
    shell = mix(shell,molten,trench*(.34+.64*warmth));
    float halo = raw*load*(.34+1.39*warmth+.71*heat)*(.18+.82*smoothstep(.15,.74,fire));
    float edge = exp(-cell.x*9.)*load*(.11+.64*heat)*seam;
    return emitLight(shell,shade*(halo+edge)+vec3(1.,.88,.67)*fissure*load*(.23+.97*warmth));
}

// Propagate heat along the four planes cut first by ImpactWave. Coordinates
// are relative to contact in world space, so the cracks stay on the rock.
vec3 fractureLight(vec3 p, vec3 axis, float age) {
    float d = length(p);
    float lag = 5.+age*3.-d;
    if (d>82. || lag< -3. || lag>90.) return vec3(0.);
    float warp = noise3(p*.16)*2.4 + noise3(p*.69)*1.15 - 1.775;
    vec4 planes = vec4(p.x+.34*p.y-.46*p.z,p.z+.38*p.x+.13*p.y,
                       p.y-.58*p.x+.17*p.z,p.y+.46*p.x+.83*p.z);
    planes = abs(planes + warp*vec4(1.,-1.,1.34,-1.16));
    float x = min(min(planes.x,planes.y),min(planes.z,planes.w));
    float sweep = smoothstep(-3.,2.,lag)*(1.-smoothstep(20.,90.,lag));
    float grain = noise3(p*.74);
    float line = exp(-x*5.2) + .23*exp(-x*.49);
    float flash = exp(-abs(lag+warp*2.)*.31);
    vec3 fire = mix(vec3(.79,.101,.79),vec3(1.,.436,.062),smoothstep(-32.,32.,dot(p,axis)));
    return (fire*(line*1.98+.36*flash)+vec3(1.,.69,.46)*line*line*1.65) * (sweep*(.48+.83*grain));

}

vec3 sparks(float theta, float rho, float age, float reach, float speed, float pixel);

// Three tilted sheets of hot, optically thin material. The outward pulse
// becomes a trailing spiral as the pieces lose orbital energy and fall in.
vec3 wind(vec3 c, vec3 ray, float depth, float age, float band, float core) {
    vec3 plane = vec3(.47*band,.52*band*band-.29,1.);
    float den = dot(ray,plane);
    if (abs(den)<.015) return vec3(0.);
    float hit = (dot(c,plane)+3.1*band)/den;
    if (hit<=0. || hit>=depth) return vec3(0.);
    vec3 p = ray*hit-c;
    float r = max(.001,length(p));
    float lift = smoothstep(0.,38.,age);
    float infall = smoothstep(55.,237.,age);
    float front = 13.+lift*51.-infall*18.;
    if (r>front+14.) return vec3(0.);
    float a = atan(p.y,p.x+.00001);
    float drag = .0023*age*age/(1.+age*.038);
    float arc = a + .014*age + drag*(1.-.71*r/66.) - .44*band;
    float advect = age*.061*(1.-1.72*infall);
    vec3 v = vec3(cos(arc),sin(arc),r*.039);
    float cloud = billow(v*vec3(2.55,2.55,1.74)+vec3(band*5.,2.7,advect*-.51));
    float streams = noise3(v*vec3(17.,17.,8.)-advect+3.2*cloud);
    float grain = noise3(v*vec3(59.,59.,30.)+streams*3.-2.*advect);
    float phase = arc - 1.92*log(1.+r*.046)*infall + 1.1*(cloud-.5);
    float arm = abs(cos(phase));
    float spine = pow(arm,7.);
    float reach = 1.-smoothstep(front*.56,front+10.,r);
    float haze = (.23+.9*spine+.61*arm)*reach*smoothstep(.2,.79,cloud);
    float jet = pow(max(.0,cos(phase*8.+3.5*streams+grain*1.4)),7.);
    float filaments = pow(streams,4.)+grain*grain*.37+jet*.45;
    float shock = exp(-abs(r-(5.+age*2.9)+cloud*4.)*.73)*(1.-smoothstep(10.,32.,age));
    vec3 ember = mix(vec3(.56,.046,.87),vec3(1.,.246,.025),smoothstep(-.3,.3,cos(phase)));
    vec3 plasma = mix(ember,vec3(1.,.84,.54),.18*spine+filaments*.36);
    float gas = haze*(.35+2.7*filaments);
    float rim = 2.*exp(-abs(r-core)*.26)*infall;
    float pixel = max(.022,hit/float(textureSize(Scene,0).y));
    vec3 sparksOut = sparks(a+age*.007,r,age,front*1.33,.019,pixel);
    float weight = (1.-.48*abs(band))*smoothstep(0.,13.,age)*(1.-smoothstep(200.,286.,age));
    return ((gas*(1.+rim)+shock)*plasma+sparksOut*ember*1.46)*weight;
}

// Hot fragments in the equatorial sheet. One fragment per angular sector,
// fading in its own radial cycle, so there are no server entities or draw calls.
vec3 sparks(float theta, float rho, float age, float reach, float speed, float pixel) {
    float i = theta*(128./6.2831853);
    float sector = floor(i);
    vec3 seed = vec3(sector,31.,43.);
    float speedJitter = .48+.96*hash(seed);
    float cycle = hash(seed.yzx) + speedJitter*age*speed;
    float travel = fract(cycle);
    float offset = .19+.62*hash(vec3(sector,15.,floor(cycle)));
    float width = (.041 + .103*hash(seed.zxy));
    float across = abs(fract(i)-offset)*.04909*rho;
    float along = (rho-travel*reach);
    float tail = max(.3,speedJitter*1.95);
    float hot = exp(-max(0.,along)*6.+min(0.,along)*2./tail);
    float particle = hot*exp(-across/max(width,pixel))*min(1.,width/pixel);
    particle *= smoothstep(.1,.23,travel)*(1.-smoothstep(.7,.97,travel));
    return mix(vec3(1.,.338,.07),vec3(1.,.945,.64),hot)*particle*5.;
}

// Intersect the actual impact plane. Hide the far arcs behind both bodies and
// the near arcs behind intervening blocks, even when viewed from below.
vec3 ejecta(vec3 ray, vec3 c, vec3 axis, vec3 side, float depth, float age,
            float radius, float close) {
    float den = dot(axis,ray);
    if (abs(den) < .0001) return vec3(0.);
    float hit = dot(c,axis)/den;
    if (hit <= 0. || hit >= depth+.25) return vec3(0.);
    vec3 q = ray*hit-c;
    float rho = length(q);
    float shrink = smoothstep(307.,520.,age);
    float end = smoothstep(505.,597.,age);
    float reach = mix(57.,30.,shrink)*(1.-end*.91);
    float wave = 4. + 1.57*min(age,87.);
    if (rho > max(reach*1.3, age<76. ? wave+8. : 0.)) return vec3(0.);
    vec3 coord = q/max(.001,rho);
    float t = age*.05;
    float theta = atan(dot(coord,side),dot(coord,cross(axis,side))+.000001);
    float turn = theta + t*1.4 - 4.3*log(1.+rho*.072);
    vec3 flow = vec3(cos(turn),sin(turn),rho*.076);
    float plume = billow(flow*vec3(2.,2.,3.)-.58*t);
    float grit = noise3(flow*vec3(13.,13.,29.) + 2.6*plume - t);
    float rings = .5 + .5*sin(rho*1.83 + 3.*turn + 7.*plume - age*.38);
    float band = exp(-abs(rho-1.14*radius)*.14);
    float pixel = max(.016,hit/float(textureSize(Scene,0).y));
    vec3 embers = sparks(theta,rho,age,reach*1.25,.024,pixel);
    float rolling = 1.-fract(age*.019);
    float rim = exp(-abs(rho-rolling*reach)*.9) * sin(rolling*3.14159);
    band += shrink*(1.-end)*(1.48*rim);
    float strands = pow(rings,6.)*1.22+grit*grit+.14;
    float ribbon = smoothstep(.1,.91,plume)*strands*(.17+band);
    float disc = (ribbon*1.73 + .25*band)*(1.-smoothstep(reach*.62,reach*1.26,rho));
    disc *= mix(.65,1.37,close) + .6*shrink;
    float delta = abs(rho - wave + 1.5*plume);
    float shock = (1.-smoothstep(42.,76.,age))*exp(-age*.027)*(3.4*exp(-delta*1.55)+exp(-delta*.39));
    float trail = (1.-smoothstep(42.,76.,age))*exp(-age*.032)*exp(-abs(rho-.81*wave+plume)*1.65);
    vec3 color = mix(vec3(.75,.113,1.),vec3(1.,.46,.062),smoothstep(-.63,.73,sin(turn+plume)));
    color = mix(color,vec3(.49,.52,1.),shrink*.85);
    return embers*(1.-shrink) + color*(disc + trail*1.6) + vec3(1.,.601,.216)*shock*(plume+.42)
        + vec3(1.,.86,.68)*band*max(0.,strands-1.21)*.72;
}

// Compact bloom and a pair of sheared jets along the projected contact plane.
// The radial falloff is in blocks. Occluding terrain hides the flash at its source.
vec3 jets(vec3 q, vec3 c, vec3 axis, float age, float visible) {
    float lengthToCore = length(q);
    if (lengthToCore > 100. || visible <= .0) return vec3(0.);
    vec3 perp = cross(normalize(c+vec3(.0001)),axis);
    float tilt = length(perp);
    vec3 dir = perp/max(.001,tilt);
    vec3 across = cross(dir,normalize(c+vec3(.0001)));
    float u = dot(q,dir), v = dot(q,across);
    float radial = abs(u);
    float spark = 1. - smoothstep(9.,84.,age);
    float compression = smoothstep(304.,525.,age);
    float pulse = .84+.16*cos(.26*age);
    float finalPull = smoothstep(503.,596.,age);
    float jet = max(spark,smoothstep(377.,516.,age)*(.64-.58*finalPull));
    float drift = .047*u;
    float wisp = noise3(vec3(.115*u,.28*v,-age*.098));
    float warp = v + drift*(.62*sin(abs(drift)*1.5-age*.09)+wisp-.5);
    float width = .42 + .045*radial;
    float curls = sin(u*.78 - age*.38 + wisp*5.)*(.23+radial*.044);
    float filaments = exp(-abs(warp-1.7*width+curls)*3.3)
                    + exp(-abs(warp+2.7*width-curls*1.6)*4.);
    float spine = exp(-abs(warp)/width);
    float stream = exp(-radial*(.043+.34*finalPull))*smoothstep(0.,6.,2.+age*.84-radial*.24);
    float flare = smoothstep(.04,.39,tilt)*stream*jet;
    vec3 hot = mix(vec3(1.,.43,.095),vec3(.31,.57,1.),compression);
    vec3 outer = mix(vec3(.97,.074,.25),vec3(.54,.081,1.),compression);
    vec3 emission = hot*(exp(-lengthToCore*(.112+2.1*finalPull))*2.32 + spine*flare*6.4)*jet;
    emission += outer*flare*exp(-abs(v)/width*.3)*(.7+1.5*wisp);
    emission += (hot+.2)*filaments*flare*(1.3+wisp*1.67);
    emission += vec3(1.,.925,.745)*(7.*exp(-lengthToCore*(.29+finalPull))*jet+7.*spine*spine*flare);
    emission += vec3(.61,.74,1.)*exp(-lengthToCore*mix(.52,1.48,finalPull))*finalPull*5.;
    return emission * visible * pulse;
}

// Light is local to visible terrain. A warm specular strip sweeps the lava as
// the photospheres meet, losing its warmth when the core implodes.
vec3 illuminate(vec3 base, vec3 ray, vec3 normal, float wall, vec3 c, vec3 axis, float age) {
    if (wall>length(c)+110.) return base;
    vec3 l = c-ray*wall;
    float range = length(l);
    if (range>=110.) return base;
    vec3 dir = l/max(.001,range);
    float power = 1.-smoothstep(26.,110.,range);
    float side = smoothstep(-.7,.67,-dot(dir,axis));
    float diffuse = max(0.,dot(normal,dir));
    float spec = max(0.,dot(reflect(ray,normal),dir));
    float flash = 1. + .76*exp(-.041*age);
    float textureWeight = .23+.77*max(base.r,max(base.g,base.b));
    vec3 tint = mix(vec3(.62,.077,.41),vec3(1.,.418,.075),side);
    vec3 energy = tint*(.17+diffuse*.84)*textureWeight;
    energy += vec3(1.,.52,.14)*pow(spec,8.)*textureWeight*2.1;
    float glow = smoothstep(.39,.79,base.r)*max(0.,normal.y);
    energy += vec3(.66,.27,.023)*glow*pow(spec,3.)*textureWeight;
    return emitLight(base,energy*power*power*flash*(1.-smoothstep(314.,490.,age)));
}

vec3 merger(vec3 base, vec3 ray, float wall, vec3 normal, vec4 ball, float age, vec3 axis, bool stopped) {
    vec3 c = ball.xyz;
    float ahead = dot(c,ray);
    float size = length(c);
    if (ahead < -92. || size>40000.) return base;
    float t = age*.05;
    float close = smoothstep(84.,229.,age);
    float shrink = smoothstep(300.,513.,age);
    float radius = ball.w * (1.-.965*shrink)*(1.-.74*smoothstep(507.,597.,age));
    vec3 pole = normalize(cross(axis,abs(axis.y)<.9 ? vec3(0,1,0) : vec3(0,0,1)));
    mat3 frame = mat3(axis,cross(pole,axis),pole);
    vec3 offset = ray*ahead-c;
    float miss = length(offset);
    vec3 color = illuminate(base,ray,normal,wall,c,axis,age);
    if (age<56. && wall<size+82.) color = emitLight(color,fractureLight(ray*wall-c,axis,age));
    if (ahead > wall+85. || miss > 128.) return color;
    float worldTime = stopped ? t : Phase.y;
    float eclipse = smoothstep(415.,520.,age);
    vec3 flux = vec3(0.);
    float depth = wall;

    // The two original surfaces vanish at impact, leaving the separate rigid
    // fragments drawn into the scene. A hollow interval precedes reassembly.
    if (age<14.) {
        float fire = 1.-smoothstep(0.,14.,age);
        for (int i=0;i<2;i++) {
            float side = i==0 ? 16. : -24.;
            vec3 center = c+side*axis;
            float r = abs(side)*fire;
            float day = i==0 ? 1. : 0.;
            vec3 tangent;
            float hit = coreHit(ray,center,r,tangent);
            if (hit<depth) {
                vec3 n = normalize(ray*hit-center+vec3(1.e-6));
                float limb = clamp(1.-abs(dot(n,ray)),0.,1.);
                color = surface(n,worldTime,day,limb,1.5*(1.-fire));
                depth = hit;
            } else if (r>.1 && ahead>.0) {
                flux += corona(tangent,r,worldTime,day)*smoothstep(0.,8.,depth-dot(center,ray)+r);
            }
        }
    }

    float core = radius*(.064*smoothstep(39.,83.,age)+.936*close);
    if (core>.01) {
        vec3 tangent;
        float hit = coreHit(ray,c,core,tangent);
        if (hit < wall) {
            vec3 n = normalize(ray*hit-c+vec3(.000001));
            vec3 p = n*frame;
            p.xy = spin(.016*age)*p.xy;
            float day = smoothstep(-.7,.78,p.x+.62*sin(5.*p.y+.33*t));
            float limb = clamp(1.-abs(dot(n,ray)),0.,1.);
            vec3 star = crust(p,n,day,limb,1.-eclipse,age);
            star = mix(star,vec3(.008,.003,.024)+vec3(.25,.44,1.)*pow(limb,4.),eclipse);
            if (hit<.0001) return mix(color,star,Phase.z>.5 ? .18 : .82);
            color = star;
            depth = hit;
        } else if (ahead>0.) {
            vec3 point = (tangent*frame)/max(.01,miss);
            float day = smoothstep(-.75,.75,point.x+.39*sin(5.*point.y+1.7*t));
            flux += corona(tangent,core,worldTime,day)*smoothstep(0.,9.,depth-ahead+core);
            flux = mix(flux,vec3(.4,.62,1.)*length(flux),eclipse);
        }
    }

    if (age<286. && miss<87.) {
        vec3 v = c*frame, r = ray*frame;
        flux += wind(v,r,depth,age,0.,core);
        flux += wind(v,r,depth,age,1.,core);
        flux += wind(v,r,depth,age,-1.,core);
        float pulse = exp(-age*.051)*3.+1.64*smoothstep(31.,99.,age);
        float visible = smoothstep(.0,6.,depth-ahead+6.);
        flux += vec3(1.,.51,.226)*pulse*exp(-miss*.147)*visible;
    }
    float disc = .82*(1.-smoothstep(0.,46.,age)) + smoothstep(183.,305.,age);
    if (disc>.0) flux += ejecta(ray,c,axis,pole,depth,age,radius,close)*disc;
    if ((age<84. || age>377.) && ahead>0. && size>.01) {
        float sideView = length(cross(axis,c/size));
        float visible = smoothstep(.0,7.,wall-ahead+3.)*smoothstep(.02,.65,sideView);
        vec3 jetPos = ray*(dot(c,c)/ahead)-c;
        flux += jets(jetPos,c,axis,age,visible);
    }
    return emitLight(color,flux*(Phase.z>.5 ? .68 : 1.));
}

// The shock heats nearby surfaces as it reaches them. Dust, a glowing
// shell and the last jets fade at different rates after the initial flash.
vec3 nova(vec3 base, vec3 c, vec3 ray, float wall, float age, vec3 axis) {
    float wave = 1.5+age*2.52;
    float ahead = dot(c,ray);
    vec3 q = ray*ahead-c;
    float miss = length(q);
    float fade = 1.-smoothstep(54.,100.,age);
    float dist = length(c);
    if (dist>40000. || miss > wave+185. || ahead+wave < -12.) return base;
    float depth = max(0.,ahead-sqrt(max(0.,wave*wave-miss*miss)));
    float vis = smoothstep(-.4,3.,wall-depth);
    vec3 emission = vec3(0.);
    if (wall < dist+wave+18.) {
        float travel = length(ray*wall-c)-wave;
        float edgeLight = exp(-abs(travel)*.097);
        emission = vec3(1.,.411,.092)*edgeLight*(base+.24)*1.82;
    }
    if (vis>.0) {
        vec3 v = q/max(.001,miss);
        float gas = billow(v*6.1 + vec3(.08*age,-.037*miss,0.));
        float ribs = noise3(v*34.+gas*2.3-age*.034);
        float filaments = noise3(v*95.+ribs*2.-age*.03);
        float edge = wave*(.873+.21*gas+.074*ribs);
        float delta = miss-edge;
        float ring = 4.7*exp(-abs(delta)*.89)+1.26*exp(-abs(delta)*.202);
        float wake = smoothstep(-wave*.64,.0,delta)*exp(-max(0.,delta)*.4);
        float rays = (.11+gas*.65 + ribs*ribs*1.2+pow(filaments,5.)*2.35);
        float sun = exp(-age*.038)*(1.-smoothstep(28.,90.,age));
        float afterglow = exp(-age*.057);
        float plume = exp(-abs(miss-.67*edge)*.182)*rays;
        vec3 shell = mix(vec3(1.,.127,.018),vec3(1.,.71,.21),min(1.,gas*ribs*1.42));
        vec3 fire = shell*(ring*.83 + plume*1.88 + wake*rays*1.28)*exp(-age*.023);
        fire += vec3(.47,.18,1.)*exp(-abs(miss-wave*1.13)*.59)*sun*1.2;
        float shock = exp(-max(0.,miss-wave)*.031);
        fire += vec3(1.,.259,.046)*rays*shock*afterglow*1.12;
        fire += vec3(1.,.943,.745)*exp(-miss*.075)*sun*(6.+5.*ribs);
        // The last axial eruption retains the original orientation of the stars.
        vec3 beam = cross(normalize(c+vec3(.0001)),axis);
        float tilt = length(beam);
        float spine = abs(dot(beam,q))/max(.001,tilt);
        float jet = exp(-spine/(.43+.046*miss))*exp(-miss*.024)*sun;
        fire += vec3(1.,.75,.36)*jet*6.3*smoothstep(.07,.45,tilt);
        emission += fire*vis;
    }
    return emitLight(base,emission*fade*(Phase.z>.5 ? .65 : 1.));
}

void main() {
    float ticks = Phase.x;
    float scale = 1.-smoothstep(1000.,3200.,length(Centre));
    float pull = smoothstep(54.,362.,ticks)*(1.-smoothstep(592.,608.,ticks))*scale;
    vec4 focus = Clip*vec4(Centre,1.);
    vec2 aspect = vec2(float(textureSize(Scene,0).x)/float(textureSize(Scene,0).y),1.);
    vec2 sampleAt = uv;
    if (pull > .0001 && focus.w > .01) {
        vec2 center = .5+.5*focus.xy/focus.w;
        vec2 offset = (uv-center)*aspect;
        float r2 = dot(offset,offset);
        float strength = pull*.021/(.084+r2*4.);
        strength *= 1. - smoothstep(.04,.42,r2);
        vec2 warp = spin(strength*.82)*offset*(1.+strength);
        vec2 border = min(uv,1.-uv);
        sampleAt = mix(uv,center+warp/aspect,smoothstep(0.,.086,min(border.x,border.y)));
    }
    vec4 scene = texture(Scene,sampleAt);
    vec3 color = scene.rgb;
    vec4 view = Unclip*vec4(sampleAt*2.-1.,-.8,1.);
    vec3 ray = normalize(view.xyz);
    float depth = texture(Depth,sampleAt).r;
    float wall = 1e8;
    if (depth < .9999996) {
        vec4 pos = Unclip*vec4(sampleAt*2.-1.,depth*2.-1.,1.);
        wall = length(pos.xyz)/max(.000001,abs(pos.w));
    }
    vec3 world = ray*min(1e5,wall);
    vec3 normal = cross(dFdx(world),dFdy(world));
    normal /= max(.00000001,length(normal));
    if (dot(normal,ray) > 0.) normal = -normal;
    // Dim the environment, leaving the collapsing core visible until ignition.
    float voidTime = (1.-smoothstep(599.,609.,ticks))*scale;
    float mono = smoothstep(300.,486.,ticks)*voidTime;
    color = mix(color,vec3(.64,.71,.95)*dot(color,vec3(.213,.715,.072)),mono*.86);
    color *= 1.-.81*voidTime*smoothstep(425.,540.,ticks);
    for (int i=0;i<Count;i++) {
        vec4 ball = texelFetch(Bodies,ivec2(i*3,0),0);
        vec4 info = texelFetch(Bodies,ivec2(i*3+1,0),0);
        if (info.x == 4.) {
            vec3 axis = texelFetch(Bodies,ivec2(i*3+2,0),0).xyz;
            color = merger(color,ray,wall,normal,ball,info.y,axis,mod(info.w,2.)>.5);
        } else if (info.x == 5.) {
            vec3 axis = texelFetch(Bodies,ivec2(i*3+2,0),0).xyz;
            color = nova(color,ball.xyz,ray,wall,info.y,axis);
        } else {
            bool cloud = info.x == 2. && length(ball.xyz)>500. && wall<1e7 && texture(Terrain,sampleAt).r>.9999996;
            vec3 lit = composite(color,ray,cloud ? 1e8 : wall,normal,ball,info);
            color = cloud ? mix(color,lit,.77) : lit;
        }
    }
    if (ticks>=600.) {
        float light = exp(-.173*(ticks-600.))*(1.-smoothstep(680.,700.,ticks));
        color = mix(color,vec3(1.,.947,.828),scale*light*(Phase.z>.5 ? .22 : .47));
    }
    fragColor = vec4(color,scene.a);
}
