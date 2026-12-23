#version 150
uniform sampler2D Scene;
uniform sampler2D Depth;
uniform mat4 Clip;
uniform mat4 Unclip;
uniform vec3 Centre;      // world origin of the field relative to the eye
uniform vec4 Phase;       // age in ticks, fixed bearing, tilt, total duration
uniform vec4 Extent;      // radius, dial height, wind-up, stopped time
uniform vec2 Strength;    // fade, grade ownership
in vec2 uv;
out vec4 fragColor;

const float PI = 3.141592654, TAU = 6.283185307;
const vec3 ice = vec3(.35,.81,1.);
const vec3 silver = vec3(.80,.96,1.);
const vec3 gold = vec3(1.,.66,.23);
const vec3 ivory = vec3(1.,.925,.665);
float sat(float x) { return clamp(x,0.,1.); }
float sq(float x) { return x*x; }
float glow(float x) { return 1./(1.+x*x); }
float band(float x,float a,float b,float w) {
    return smoothstep(a-w,a+w,x)*(1.-smoothstep(b-w,b+w,x));
}
float line(float x,float size,float w) { return 1.-smoothstep(size-w,size+w,abs(x)); }
mat2 turn(float a) { return mat2(cos(a), sin(a), -sin(a), cos(a)); }
float hash(vec2 p) {
    vec3 k=fract(p.xyx*vec3(.1031,.1030,.0973));
    k+=dot(k,k.yzx+33.33);
    return fract((k.x+k.y)*k.z);
}
float mist(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
vec3 unproject(vec2 v, float d) {
    vec4 h=Unclip*vec4(v*2.-1.,d*2.-1.,1.);
    return h.xyz/max(.000001,h.w);
}
float seg(vec2 p,vec2 a,vec2 b) {
    vec2 v=b-a;
    return length(p-a-v*sat(dot(p-a,v)/dot(v,v)));
}
// Angular distance to the closest spoke, measured along the rim.
float spoke(float a, float n) { return abs(fract(a*n/TAU+.5)-.5)*TAU/n; }
float star(vec2 p, float width) {
    vec2 f=abs(p)/width;
    return .44*glow(length(f)*1.5)+glow(f.x*8.+f.y*.33)+glow(f.y*8.+f.x*.33);
}

// I, V, X engraved in the twelve sectors, including serifs at the ends of I.
float glyph(vec2 p,int mark) {
    vec2 s=abs(p);
    if (mark==1) return min(seg(s,vec2(0.),vec2(0.,.051)),
                            seg(s,vec2(0.,.051),vec2(.013,.051))+.002);
    if (mark==2) return seg(vec2(s.x,p.y),vec2(.001,-.052),vec2(.032,.052));
    return seg(s,vec2(0.),vec2(.033,.052));
}
float roman(vec2 p,int hour) {
    int code=hour==0 ? 311 : hour==1 ? 1 : hour==2 ? 11 : hour==3 ? 111 :
             hour==4 ? 12 : hour==5 ? 2 : hour==6 ? 21 : hour==7 ? 211 :
             hour==8 ? 2111 : hour==9 ? 13 : hour==10 ? 3 : 31;
    float w=hour==0 || hour==7 ? .078 : hour==1 ? .018 : hour==2 ? .039 :
            hour==3 || hour==4 || hour==6 || hour==9 || hour==11 ? .060 :
            hour==8 ? .099 : .039;
    float result=1.;
    for (int i=0; i<4; ++i) {
        if (code==0) break;
        int m=code%10;
        float dx=m==1 ? .020 : .040;
        w-=dx;
        result=min(result,glyph(p-vec2(w,0.),m));
        w-=dx;
        code/=10;
    }
    return result;
}

float gear(vec2 p,float size,float shift,float teeth,float w) {
    float r=length(p)/size;
    if (r>1.15) return 0.;
    float a=atan(p.x,p.y)+shift;
    float tip=1.-smoothstep(.31,.55,spoke(a,teeth)*teeth/PI);
    float rim=line(r-.84-.08*tip,.037,w/size);
    float hub=line(r-.25,.027,w/size)+line(r-.72,.022,w/size);
    float arms=line(spoke(a,6.)*r,.024,w/size)*band(r,.25,.72,w/size);
    return .65*rim+.55*hub+.52*arms;
}
float pointer(vec2 p,float reach,float width,float w) {
    float ax=abs(p.x);
    float y=p.y/reach;
    float shaft=line(ax,.006*width,w)*band(y,-.20,.95,w);
    float head=max(0.,1.-abs(y-.83)*6.0);
    float tail=max(0.,1.-abs(y+.18)*12.5);
    float jewel=line(ax,max(.042*head,.028*tail)*width,w)*band(y,-.25,1.,w);
    float edge=line(ax-.026*head*width,.006,w)*band(y,.66,.99,w);
    return max(shaft,max(edge,jewel*.80));
}

// Stable world-plane astrolabe. The hands brake hard at the stop and do not drift during the hold.
vec3 dial(vec3 under, vec2 q, float wind, float left, float thaw, float flash, float w) {
    float r=length(q);
    if (r>1.9 || wind<=0.) return under;
    float a=atan(q.x,q.y);
    float spin=sq(1.-wind);
    float reveal=smoothstep(.02,.54,wind);
    float build=smoothstep(.03,.96,wind);
    float part=floor(a*24./TAU);
    float shard=hash(vec2(part,21.));
    float gap=sq(thaw)*(.64+shard*1.38);
    float grow=.16+.84*build;
    vec2 p=turn(spin*1.88-gap*.62)*q/(grow+gap);
    w=w/max(.35,grow);
    r=length(p);
    a=atan(p.x,p.y);
    float fade=1.-smoothstep(.16+.39*shard,.81+.19*shard,thaw);
    float engrave=smoothstep(.18,.76,wind+shard*.13);
    float reach=1.-smoothstep(1.23,1.54,r);
    if (reach<=0.) return under;

    float glass=(1.-smoothstep(.91,.993,r))*(.70+.18*sat(r));
    float frost=mist(p*5.+.95*mist(p*11.));
    vec3 blue=mix(vec3(.018,.032,.085),vec3(.036,.185,.267),frost*.83+sq(r)*.17);
    vec3 col=mix(under,blue,glass);
    vec3 light=vec3(0.);
    float t=spin*3.8-thaw*1.6;
    float hour=spoke(a,12.);
    float minute=spoke(a,60.);
    float major=1.-smoothstep(.016,.024,hour);
    float metal=.70+.30*cos(a*3.-.6);
    vec3 brass=mix(gold,ivory,metal*.72);
    // The inner plate and the meshing counter-rotating wheels.
    if (r<.68) {
        float cogs=gear(p+vec2(.206,.206),.315,t,20.,w)
                  +gear(p-vec2(.238,-.098),.196,-t*1.667,12.,w)
                  +gear(p-vec2(.066,.230),.247,-t*1.25,16.,w);
        light+=ice*.46*cogs;
        light+=ice*.16*line(r-.42,.003,w);
        light+=gold*.30*line(r-.528,.003,w)*step(.028,spoke(a-.065,48.));
        light+=ice*.15*line(spoke(a,12.)*r,.002,w)*band(r,.18,.65,w);
    }
    float sector=floor(a*12./TAU+.5);
    if (r>.652 && r<.851) {
        vec2 local=turn(sector*TAU/12.)*p-vec2(0.,.751);
        float numeral=roman(local,int(mod(sector+12.,12.)));
        light+=engrave*(ivory*line(numeral,.0075,w)+gold*.32*glow(numeral/.019));
        float pearl=length(vec2((hour-PI/12.)*.75,(r-.75)*.59));
        light+=ice*line(pearl,.009,w);
    }
    float minuteTicks=line(minute,.0045+major*.004,w)*band(r,.887-.046*major,.949,w);
    light+=brass*minuteTicks+.32*gold*glow(minute/.008)*band(r,.85,.955,w);
    light+=brass*(line(r-.645,.006,w)+line(r-.968,.007,w));
    light+=ice*(.71*line(r-.624,.003,w)+.66*line(r-.835,.003,w)+.61*line(r-.991,.004,w));
    light+=gold*(.31*glow((r-.967)/.031)+.24*glow((r-.645)/.019));
    float ticks=floor(mod(a/TAU+1.,1.)*30.);
    float live=1.-smoothstep(left*30.-.27,left*30.+.04,ticks+.49);
    float arc=band(r,1.034,1.061,w)*smoothstep(.008,.018,spoke(a,30.));
    light+=mix(vec3(.045,.11,.13),silver,live)*arc;
    light+=ice*(.16+.28*live)*glow((r-1.048)/.039);
    float diamond=hour*1.8+abs(r-1.115)*.65;
    float crown=line(diamond-.054,.005,w)+.76*line(diamond,.018,w);
    float fine=line(r-1.111,.003,w)*(1.-smoothstep(.125,.235,hour));
    light+=gold*(crown+fine);
    light+=ice*(line(hour,.003,w)*band(r,1.10,1.316,w)+
             .47*line(r-1.175,.003,w)*band(hour,.078,.181,w));
    light+=silver*(.60+.31*metal)*star(turn(sector*TAU/12.)*p-vec2(0.,1.197),.021);
    // Minute, hour and escapement.
    float motion=-TAU*1.76*(1.-smoothstep(.00,1.,wind))+TAU*.65*thaw*thaw;
    float longHand=pointer(turn(motion)*p,.883,.92,w);
    float shortHand=pointer(turn(-1.08+motion*.36)*p,.586,1.46,w);
    float second=pointer(turn(2.13+motion*2.2)*p,.91,.42,w);
    light+=engrave*(ivory*(1.24*longHand)+gold*(1.22*shortHand)+ice*.86*second);
    light+=gold*(line(r-.099,.007,w)+.36*glow((r-.088)/.022));
    light+=ivory*line(r,.059,w)+silver*star(p,.029+.022*flash)*(.69+.45*flash);
    light+=ice*.28*glow(r/.132);
    light+=gold*flash*.34*glow((r-1.)/.078);
    col+=light*(1.+flash*.58);
    return mix(under,col,reach*fade*reveal);
}

// Starlight embedded in the hour sphere. Directions are anchored to the spell, never screen UV.
float motes(vec2 p) {
    vec2 id=floor(p), cell=fract(p)-.5;
    float rnd=hash(id);
    vec2 d=cell+.60*(vec2(hash(id+6.1),hash(id-17.3))-.5);
    float rare=smoothstep(.88,.99,rnd);
    float point=glow(length(d)/(.008+.017*rnd));
    return point*(.24+.44*rnd)+rare*.48*star(d,.033);
}
vec3 firmament(vec3 dir, float sweep) {
    vec2 p=dir.xz/(1.+abs(dir.y));
    p=turn(sweep*.17)*p;
    float air=mist(p*6.7+vec2(2.2,3.1))+.54*mist(p*15.6)+.27*mist(p*44.);
    float ribbon=glow((dir.y-.36+.31*dir.x-.25*air)*5.3);
    vec3 sky=mix(vec3(.12,.26,.41),vec3(.009,.021,.089),smoothstep(-.20,.66,dir.y));
    sky+=ribbon*mix(vec3(.045,.029,.105),vec3(.017,.134,.205),air*.67)*air;
    sky+=silver*(motes(p*42.)+.31*motes(p*101.+61.));
    return sky;
}

// Oblique meridians and a rim of frozen fragments. A second natural view from above or below.
vec3 orbit(vec3 coords,float tilt,float radius,float thickness,float seed) {
    vec3 n=normalize(vec3(sin(tilt),.48,cos(tilt)));
    float x=dot(coords,n);
    float v=dot(coords,normalize(cross(n,vec3(0.,1.,0.))));
    float angle=atan(coords.y,v);
    float arc=.48+.52*cos(5.*angle+seed);
    float ticks=line(spoke(angle,96.),.003,thickness)*band(abs(x),.009,.032,thickness);
    float fine=line(x,.0011,thickness)+.47*line(x-.012,.0009,thickness)+.34*ticks;
    return mix(ice,gold,radius)*(arc*(fine+.19*glow(x/.009)));
}
vec3 envelope(vec3 p, float size, float sweep, float w) {
    vec3 d=p/max(.001,size);
    vec3 light=orbit(d,.57+sweep,.12,w,1.45)+orbit(d,2.18-sweep,.88,w,4.36);
    float a=atan(d.x,d.z);
    float y=d.y;
    float e=spoke(a,60.);
    float frame=band(y,.010,.092,w)*line(e,.0027,w*.58);
    float floorRing=line(y-.028,.002,w)+.82*line(y-.042,.0012,w);
    light+=ice*(.44*frame+.43*floorRing+.18*glow((y-.045)*44.));
    // Thin specks hang motionless throughout the stopped interval.
    light+=silver*motes(d.xz/(1.+abs(y))*36.+sweep)*.49;
    return light;
}

// A small hourglass inlaid on the targeted floor. It remains visible when the caster
// aims down and the actual clock is overhead. Only upward-facing world surfaces receive it.
vec3 seal(vec3 under, vec2 ground, float wind, float left, float thaw, float width) {
    float grow=.2+.8*smoothstep(.0,.53,wind);
    vec2 p=ground/grow;
    float r=length(p);
    float a=atan(p.x,p.y);
    float spin=3.14*sq(1.-wind)-thaw*1.27;
    float turnAngle=a+spin;
    float k=spoke(turnAngle,12.);
    float w=clamp(width/grow,.001,.045);
    float diamond=abs(r-.77)+k*.78;
    float detail=1.-smoothstep(.011,.034,w);
    float counter=mod(a/TAU+1.,1.)*30.;
    float live=1.-smoothstep(left*30.-.07,left*30.+.06,floor(counter)+.48);
    float arc=band(r,.618,.662,w)*smoothstep(.008,.019,spoke(a,30.));
    float tick=line(k,.009,w)*band(r,.49,.602,w);
    vec3 marks=ice*.78*(line(r-.39,.004,w)+line(r-.704,.006,w)+tick);
    marks+=gold*(line(r-.57,.005,w)+line(diamond-.079,.006,w));
    marks+=mix(ice*.18,ivory*.8,live)*arc;
    marks+=ivory*.79*line(k,.005,w)*band(r,.758,1.04,w);
    marks+=ice*.44*line(r-.875,.0035,w)*band(k,.105,.203,w);
    vec2 oriented=turn(-spin)*p;
    vec2 s=abs(oriented);
    float trim=seg(s,vec2(.0,.25),vec2(.192,.25));
    float glass=seg(s,vec2(.0,.0),vec2(.158,.205));
    float fill=.198*sqrt(left);
    float grains=smoothstep(.004,.012,.70*s.y-s.x)*
        (oriented.y>0. ? band(s.y,.006,fill,w) : band(s.y,fill,.198,w));
    grains+=.66*line(s.x,.0025,w)*band(-oriented.y,.012,fill,w);
    marks+=ivory*(line(trim,.012,w)+line(glass,.010,w))+.63*gold*grains;
    marks+=silver*(line(s.x,.007,w)*band(s.y,.0,.104,w)+.48*star(s,.015));
    marks+=gold*.78*line(length(s-vec2(.212,.0))-.027,.006,w);
    marks+=ice*.34*line(r-.464,.003,w);
    vec3 halo=ice*.22*glow((r-.652)/.085)+gold*.21*glow((r-.386)/.052);
    float rings=line(r-2.44,.014,w)+.56*line(r-2.59,.008,w)
               +line(r-5.04,.018,w)*band(spoke(turnAngle,6.),.04,.38,w);
    float pulse=.64*(1.-wind)*glow((r-5.3*wind)/.078);
    vec3 engraved=under*(.58+.42*smoothstep(.27,.71,r))+(marks*detail+halo)*.90;
    engraved+=ice*(.42*rings+pulse)+ivory*.48*line(spoke(turnAngle,60.),.006,.002)*band(r,2.3,2.49,w);
    return mix(under,engraved,smoothstep(.0,.21,wind)*(1.-smoothstep(0.,.45,thaw)));
}

void main() {
    vec4 original=texture(Scene,uv);
    vec3 ray=normalize(unproject(uv,.1));
    float depth=texture(Depth,uv).r;
    bool sky=depth>=.9999992;
    vec3 pos=unproject(uv,depth);
    float surface=sky?100000.:length(pos);
    float dist=length(Centre);
    float age=Phase.x, stop=Extent.z, release=stop+Extent.w;
    float wind=sat(age/stop), thaw=sat((age-release)/(Phase.w-release));
    float remain=sat((release-age)/Extent.w);
    float sweep=sq(1.-wind)+sq(thaw)*.72;
    float shock=glow((age-stop)/2.32);
    float restart=glow((age-release-2.)/3.8);
    float flash=shock+.93*restart;
    float power=smoothstep(0.,.35,wind)*(1.-smoothstep(.39,1.,thaw));
    float radius=Extent.x*smoothstep(.30,1.,wind);
    float across=dot(Centre,ray);
    float impact=length(ray*across-Centre);
    float chord=sqrt(max(0.,radius*radius-impact*impact));
    float front=across-chord, back=across+chord;
    float position=length(pos-Centre);
    float enter=1.-smoothstep(radius-1.5,radius+.4,dist);
    float seen=smoothstep(0.,1.,back)*(1.-smoothstep(radius-.73,radius+.35,impact));
    float crossing=seen*smoothstep(-.4,.65,surface-max(0.,front));
    float inside=sky ? enter : 1.-smoothstep(radius-.8,radius+.15,position);
    float clearRadius=Extent.x*smoothstep(0.,.89,thaw);
    float thawFront=thaw>0. ? 1.-smoothstep(clearRadius-3.,clearRadius+1.,sky?dist:position) : 0.;
    float local=max(inside,enter*.76)*power*(1.-thawFront)*Strength.y;
    vec3 color=original.rgb;
    vec3 shift=mix(ice,ivory,smoothstep(.0,.19,thaw));
    float luma=dot(color,vec3(.235,.675,.09));
    vec3 mono=vec3(.027,.045,.091)+vec3(.73,.878,.954)*luma;
    vec3 timeColor=mix(color,mono,.91);
    timeColor*=.89+.094*max(0.,ray.y);
    if (sky && local>.001) {
        timeColor=mix(timeColor,firmament(ray,sweep),.88*smoothstep(-.12,.27,ray.y)+.08);
    }
    color=mix(color,timeColor,local);

    float aa=clamp(1.35/float(textureSize(Scene,0).y),.00075,.006);
    if (radius>.02 && crossing>0.) {
        float sc=enter>.5 ? back : max(.01,front);
        vec3 hp=ray*sc-Centre;
        float shield=power*crossing*smoothstep(-.35,1.,surface-sc);
        float edge=1.-sat(chord/max(.01,radius));
        float gleam=sq(sq(edge));
        if (shield>.001) {
            vec3 shell=envelope(hp,radius,sweep,aa*max(.53,sc/radius));
            color+=shield*(shell+shift*(.026+gleam*.41+flash*.19));
            if (sky && dist>radius) {
                color=mix(color,firmament(hp/radius,sweep)+shell+shift*gleam*.7,.46*shield);
            }
        }
        if (!sky) {
            float d=position-radius;
            float edgeWidth=max(.13,surface*aa);
            float light=line(d,.185,edgeWidth)+.72*glow(d/1.05)+.21*glow(d/4.);
            color+=power*shift*light*(.55+.32*shock);
            if (thaw>0.) color+=ivory*.45*power*glow((position-clearRadius)*.55);
        }
    }
    // Radial shear is confined to the instant the leading edge crosses the eye.
    vec4 projected=Clip*vec4(Centre+vec3(0.,Extent.y,0.),1.);
    vec2 origin=projected.xy/max(.001,projected.w)*.5+.5;
    if (flash>.02 && projected.w>0.) {
        vec2 v=uv-origin;
        float split=flash*.009*max(local,crossing*power);
        color.rb+=.53*(vec2(texture(Scene,uv+v*split).r,texture(Scene,uv-v*split).b)-original.rb);
    }
    // Perspective intersection with a plane fixed at cast time. Foreground terrain wins the depth test.
    float yaw=Phase.y, pitch=Phase.z;
    vec3 forward=vec3(sin(yaw),0.,cos(yaw));
    vec3 right=vec3(-cos(yaw),0.,sin(yaw));
    vec3 up=vec3(0.,cos(pitch),0.)-forward*sin(pitch);
    vec3 normal=forward*cos(pitch)+vec3(0.,sin(pitch),0.);
    vec3 center=Centre+vec3(0.,Extent.y,0.);
    float facing=dot(ray,normal);
    float t=dot(center,normal)/(facing<0.?min(-.0001,facing):max(.0001,facing));
    vec3 offset=t*ray-center;
    vec2 p=vec2(dot(offset,right),dot(offset,up))/29.5;
    float pix=clamp(aa*.83*t/29.5,.00085,.045);
    float weight=smoothstep(1.,6.,t)*smoothstep(-.1,.36,surface-t)*smoothstep(.008,.10,abs(facing));
    if (weight>0. && length(p)<1.9) {
        color=mix(color,dial(color,p,wind,remain,thaw,flash,pix),weight);
    }
    vec3 tangent=cross(dFdx(pos),dFdy(pos));
    float horizontal=abs(tangent.y)*inversesqrt(max(.000000000000001,dot(tangent,tangent)));
    if (!sky && position<6. && dist<42. && horizontal>.65) {
        vec3 ground=pos-Centre;
        float show=(1.-smoothstep(1.15,2.6,abs(ground.y)))*(1.-smoothstep(18.,42.,dist));
        vec2 tile=vec2(dot(ground,right),dot(ground,forward));
        color=mix(color,seal(color,tile,wind,remain,thaw,aa*surface),show);
    }
    float alive=power*max(enter,crossing);
    color+=shift*flash*.185*alive;
    color+=mix(ice,gold,thaw)*.092*local*sq(dot(uv-.5,uv-.5)*2.);
    fragColor=vec4(mix(original.rgb,color,Strength.x),original.a);
}
