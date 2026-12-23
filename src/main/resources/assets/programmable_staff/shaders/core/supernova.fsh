#version 150

uniform sampler2D Scene;
uniform sampler2D Depth;
uniform mat4 Clip;
uniform mat4 Unclip;
uniform vec3 Centre;      // relative to the eye, in blocks
uniform vec4 Phase;       // seconds, apparent shadow radius, outgoing shock radius, heading
uniform vec2 Ground;      // horizontal wave radius, residual intensity
uniform vec2 Strength;    // distance fade, weather pass
in vec2 uv;
out vec4 fragColor;

const float PI = 3.14159265;
const float TAU = 6.28318531;
const vec3 amber = vec3(1., .435, .105);
const vec3 ice = vec3(.25, .62, 1.);
const vec3 whiteHot = vec3(1., .92, .69);
float sat(float x) { return clamp(x, 0., 1.); }
float sq(float x) { return x*x; }
float bell(float x) { return exp(-x*x); }
mat2 rotate(float a) { return mat2(cos(a), sin(a), -sin(a), cos(a)); }
float hash(vec2 v) {
    vec3 k = fract(v.xyx*vec3(.1031,.1030,.0973));
    k += dot(k,k.yzx+33.33);
    return fract((k.x+k.y)*k.z);
}
float noise(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
float clouds(vec2 p) {
    const mat2 shift=mat2(1.71,1.13,-1.13,1.71);
    float n=.52*noise(p);
    p=shift*p+17.; n+=.27*noise(p);
    p=shift*p-8.; n+=.14*noise(p);
    return n+.07*noise(shift*p);
}
vec3 unproject(vec2 v, float depth) {
    vec4 h=Unclip*vec4(v*2.-1.,depth*2.-1.,1.);
    return h.xyz/max(.000001,h.w);
}
vec2 project(vec3 direction) {
    vec4 p = Clip*vec4(direction,0.);
    return p.xy/max(.0001,p.w)*.5+.5;
}
float edge(vec2 p) {
    return smoothstep(.0,.046,min(min(p.x,1.-p.x),min(p.y,1.-p.y)));
}
float stars(vec2 p, float seed) {
    vec2 i=floor(p);
    float k=hash(i+seed);
    vec2 offset=.19+.62*vec2(fract(k*643.71),fract(k*128.28));
    vec2 dif=fract(p)-offset;
    float value=smoothstep(.944,.999,k);
    float size=mix(.035,.082,fract(962.*k));
    return exp(-dot(dif,dif)/(size*size))*value;
}
// World space stars do not follow the cursor or rotate with the screen.
vec3 vault(vec3 dir, float t) {
    vec2 sky=dir.xz*inversesqrt(max(.11,.5+.5*dir.y));
    vec2 p=sky*vec2(6.366198,6.)+vec2(0.,.038*t);
    float horizon=exp(-abs(dir.y)*5.);
    float gas=clouds(p*vec2(.8,1.8)+3.6*noise(p*.66));
    float belt=exp(-abs(dir.y-.39+.16*dir.x+.27*dir.z)*4.7);
    vec3 col=mix(vec3(.009,.009,.039),vec3(.24,.145,.29),horizon);
    col+=mix(vec3(.025,.13,.33),vec3(.47,.118,.22),sat(.7+dir.x))*
            (.22+.78*belt)*pow(gas,2.1);
    col+=vec3(.055,.064,.147)*belt*gas;
    vec2 a=sky*vec2(54.11268,54.);
    float pin=stars(a,18.)+.61*stars(a*1.5,1.)+.25*stars(a*2.5,789.);
    return col + (.47+.53*gas)*pin*mix(vec3(.61,.78,1.),vec3(1.,.8,.52),gas);
}

// Photons in a plane through the eye and the singularity. Integrate inverse
// radius versus polar angle between the actual intersections with the disk.
// Unit length = apparent shadow radius. No screen-facing disk geometry.
vec2 orbit(vec2 state, float angle) {
    float h = angle / 12.;
    for (int i=0; i<12; i++) {
        float u=state.x, v=state.y;
        float a=u*(.57735027*u-1.);
        float b=(1.15470054*u-1.)*v;
        float c=1.15470054*v*v+(1.15470054*u-1.)*a;
        state.x += h*(v+h*(.5*a+h*(b/6.+h*c/24.)));
        state.y += h*(a+h*(.5*b+h*(c/6.+h*(3.46410162*v*a+(1.15470054*u-1.)*b)/24.)));
        if (state.x<0.) return vec2(-1.,0.);
        if (state.x>2.62) return vec2(3.,0.);
    }
    return state;
}

vec4 plasma(vec3 spoke, vec3 n, vec3 side, float r, float t, float doppler, float picture) {
    float outer = 1.-smoothstep(2.84,4.86,r);
    float inner = smoothstep(1.14,1.45,r);
    float hot=exp(-.74*max(0.,r-1.5));
    float drift = t*(.63+1.35/max(r,1.))+.064*sq(max(0.,t-10.));
    vec2 wheel = rotate(drift+1.42*log(max(1.,r)))*vec2(dot(spoke,side),dot(spoke,cross(n,side)));
    vec2 p=vec2(r*7.2+1.2*wheel.y+.19*t, wheel.x*2.3);
    float vapor=clouds(p*.48+vec2(wheel.y*1.3,0.));
    float veil=clouds(wheel*vec2(8.7,6.23)+vec2(.3*r,2.36*r-.14*t));
    float wisps=noise(wheel*vec2(27.,19.)+vec2(vapor,2.7*r+.5*veil));
    float turbulence = noise(vec2(18.3*r,2.*wheel.y+1.7*vapor));
    float filaments=sin(96.*r+wheel.x*3.6+vapor*9.+2.42*t+veil*6.);
    float stream=smoothstep(.52,.92,veil*.72+wisps*.28);
    float braid=.5+.5*sin(41.*r+wheel.y*4.1+5.1*turbulence+.94*t);
    float brightness=.09+.49*vapor+.18*turbulence+.09*filaments+.28*braid*braid+.48*veil+.49*stream;
    brightness*=.74+.48*veil;
    float speed=.88+.34*doppler;
    float white=sat((hot*.91+.3*vapor+.07*filaments)*speed);
    vec3 color=mix(vec3(.60,.095,.038),vec3(1.,.53,.118),sat(white*1.8));
    color=mix(color,vec3(1.,.93,.72),smoothstep(.42,1.,white));
    color+=ice*.35*pow(white,6.);
    color*=brightness*(.68+.58*hot)*speed;
    color+=vec3(1.,.52,.17)*.85*bell((r-1.36)/.135);
    float alpha=outer*inner*sat(.29+hot*1.19+.64*vapor+.44*stream);
    return vec4(color*picture,alpha);
}

vec3 crossing(vec3 base, vec3 spoke, vec3 n, vec3 side, float r, float t,
              float doppler, float picture, float fade) {
    if(r < 1.14 || r>4.86) return base;
    vec4 fire=plasma(spoke,n,side,r,t,doppler,picture);
    return mix(base,fire.rgb,fire.a*fade);
}

vec3 disk(vec3 base, vec3 direction, vec3 n, vec3 side, float t,
          float R, float dist, float hit, float surface, float opacity) {
    vec3 o=-Centre;
    vec3 closest=o+direction*hit;
    float b=max(.0001,length(closest));
    float q=b/R;
    vec3 perp=closest/b;
    vec3 start=o/dist;
    vec3 around=normalize(direction-dot(direction,start)*start+vec3(.0000001));
    float theta=atan(-dot(start,n),dot(around,n));
    if(theta<0.) theta+=PI;
    vec3 spoke=cos(theta)*start+sin(theta)*around;
    vec2 initial=vec2(R/dist,hit/dist/max(.00001,q));
    vec2 first=orbit(initial,theta);
    float speed=dot(cross(n,spoke),-direction);
    float phase=smoothstep(3.15,4.72,t);
    float flare=1.+.38*smoothstep(11.8,13.7,t);
    float contact=1.-smoothstep(.997,1.003,q);
    float front=sqrt(max(0.,R*R-b*b));
    float shadow=contact*smoothstep(-.25,.2,surface-hit+front);
    vec3 color=mix(base,vec3(.0008,.0004,.003),shadow);
    if(q>.97 && q<2.7 && first.x>0. && first.x<2.6 && surface>hit-.5*R) {
        vec2 second=orbit(first,PI);
        if(second.x>.20 && second.x<.91)
            color=crossing(color,-spoke,n,side,1./second.x,t,-speed,.93*flare,phase);
    }
    if(first.x>.20 && first.x<.91) {
        float r=1./first.x;
        float eye=hit+dot(direction,spoke)*r*R;
        float show=smoothstep(-.25,.3,surface-eye);
        color=crossing(color,spoke,n,side,r,t,speed,flare,phase*show);
    }
    float frontDisk=first.x>.21 && first.x<.83 && theta<1.57 ? .26 : 1.;
    float projected=(q-1.);
    float edgeGlow=exp(-abs(projected)*12.)*.46+exp(-abs(projected)*2.95)*.116;
    float ring=bell(projected/.012)*1.9+.52*bell((projected-.036)/.014);
    float halo=bell((q-1.)/1.22)*.054;
    vec3 light=mix(vec3(.88,.28,.055),vec3(1.,.88,.57),sat(ring*.8));
    color+=light*(edgeGlow+frontDisk*ring+halo)*(1.+.19*dot(perp,side))*flare*
            smoothstep(-.5,.5,surface-hit+front);
    return mix(base,color,opacity);
}

float field(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f*f*(3.-2.*f);
    vec2 xy = i.xy+vec2(37.,17.)*i.z;
    vec2 next=xy+vec2(37.,17.);
    float a=mix(mix(hash(xy),hash(xy+vec2(1,0)),f.x),
            mix(hash(xy+vec2(0,1)),hash(xy+1.),f.x),f.y);
    float b=mix(mix(hash(next),hash(next+vec2(1,0)),f.x),
            mix(hash(next+vec2(0,1)),hash(next+1.),f.x),f.y);
    return mix(a,b,f.z);
}

// Expanding radiative front, turbulent shell and slower bipolar remnant.
// The sampling interval is clipped to the visible part of the sphere.
vec3 nova(vec3 ray, vec3 up, vec3 side, float t, float b, float hit, float surface) {
    float dt=t-15.;
    float fade=(1.-smoothstep(2.87,6.31,dt))*smoothstep(0.,.06,dt);
    if(dt<=0. || fade<=0. || hit<=0.) return vec3(0.);
    vec3 axis = normalize(Centre);
    vec3 xaxis = normalize(cross(axis,abs(dot(axis,up))<.994 ? up : side));
    vec3 yaxis = cross(xaxis,axis);
    vec2 tangent=vec2(dot(ray,xaxis),dot(ray,yaxis));
    float angle=atan(tangent.y+.0000001,tangent.x);
    float distanceToCore=length(Centre);
    float along = max(0.,hit);
    float size=2.+31.*(1.-exp(-dt*1.54))+dt*2.64;
    float l=b/size;
    vec3 pos0=ray*hit-Centre;
    float visible=smoothstep(-1.,1.,surface-along);
    float edgeNoise=noise(vec2(16.*angle,3.1))*.54+noise(vec2(5.7*angle,dt*.26))*.46;
    float k=noise(vec2(97.*angle+128.,.13*dt));
    float blastSpeed=.67+.28*edgeNoise+.37*k;
    float a=sat(dt/5.);
    float beam=abs(tangent.y)*distanceToCore;
    vec3 energy=vec3(0.);
    // Brief, irregular radial rays and hairline sparks, no persistent starburst.
    float sparks=pow(noise(vec2(97.*angle+128.,.13*dt)),6.);
    float line=pow(noise(vec2(39.*angle+35.,.16*dt)),4.);
    float haze=bell((l-.78)/.79)*exp(-1.36*dt);
    float jets=bell(tangent.x*distanceToCore/(size*.091+.3));
    float trail=bell((l-1.61*blastSpeed)/.31);
    float ripple=bell((l-1.73*blastSpeed)/.052);
    vec3 gold=mix(vec3(1.,.16,.026),vec3(1.,.79,.37),sat(1.28-.54*dt));
    vec3 particle=mix(gold,vec3(.38,.68,1.),jets);
    energy+=visible*particle*(haze*(.13+line+sparks*1.72)
            +sparks*(.82*trail+2.7*ripple)*exp(-dt*.42));
    float front=Phase.z;
    if(front>0. && dt<3.26) {
        float z=front*(1.-.015*edgeNoise);
        float ring=bell((b-z)/.38)*1.7+bell((b-z)/1.13)*.55+bell((b-.96*z)/3.3)*.24;
        float rings=bell((b-.94*z)/.16)+bell((b-.87*z)/.44)*.4;
        float mask=smoothstep(-1.,.0,surface-hit+sqrt(max(0.,front*front-b*b)));
        energy+=mask*(vec3(.34,.72,1.)*ring+vec3(1.,.81,.46)*rings*.48)
                *(1.-smoothstep(2.32,3.14,dt));
    }
    if(l<1.41) {
        float extent=sqrt(max(0.,sq(1.41*size)-b*b));
        float nearEdge=max(-extent,-hit);
        float farEdge=min(extent,surface-hit);
        if(nearEdge<farEdge){
            float stepSize=(farEdge-nearEdge)/21.;
            float trans=1.;
            vec3 cloud=vec3(0.);
            float jitter=hash(floor(gl_FragCoord.xy))-.5;
            for(int i=0;i<21;i++) {
                vec3 p=(pos0+ray*(nearEdge+(float(i)+.5+.6*jitter)*stepSize))/size;
                float d=length(p);
                vec3 dir=p/max(.00001,d);
                float polar=abs(dot(dir,up));
                vec3 warp=dir*3.1+vec3(.1,-.21,.12)*dt;
                float billow=field(warp+1.7*field(p*3.3-dt*.22));
                float swirl=field(warp*3.01+billow*2.5+.6*p);
                float wisp=field(warp*7.13+swirl*2.6+p*6.);
                float gas=.58*billow+.30*swirl+.12*wisp;
                float offset=d-.78-(gas-.5)*.86-.21*polar*polar;
                float strands=bell(offset/.039)+.38*bell((offset+.094)/.015);
                float volume=bell(offset/.155);
                float heat=(.3+.85*swirl)*(.46+.75*wisp);
                float density=(.69*strands+.19*volume)*heat;
                vec3 border=mix(vec3(.92,.067,.012),vec3(1.,.52,.125),sat(heat-.18));
                border=mix(border,vec3(.052,.26,1.),smoothstep(.47,.90,polar));
                border=mix(border,vec3(.37,.19,.82),.83*smoothstep(1.7,5.5,dt));
                vec3 lit=mix(border,whiteHot,.65*exp(-2.2*dt));
                lit+=vec3(.38,.38,.23)*sat(heat-.81);
                cloud+=density*trans*lit*(.65+1.2*strands);
                trans*=1.-sat(density*.52);
            }
            energy+=cloud*(1.27-1.02*a);
        }
    }
    float jetGlow=exp(-abs(tangent.x)*distanceToCore/(size*.042+.42));
    energy+=visible*vec3(.2,.57,1.)*(jetGlow+.16*jets)*exp(-l*.85)*bell((l-.75)/1.2)
            *(1.-smoothstep(1.12,4.62,dt));
    // The hot, receding stellar core.
    vec3 light=mix(whiteHot,vec3(.65,.8,1.),smoothstep(.18,1.83,dt));
    energy+=visible*light*((2.14*exp(-b/9.)+.76*exp(-b/21.))*exp(-.82*dt)
                 +1.94*exp(-b/(2.78-.29*dt))*exp(-.38*dt)+.36*exp(-beam/.3-l*1.87-dt*.41));
    return energy*fade;
}

// Reconstruct the ridge from the visible world surface. The band follows slopes
// and roofs, even when the centre is behind the camera or beyond the near hill.
vec3 groundLight(vec3 relative, vec3 normal, float t) {
    float radius=length(relative.xz);
    float gap=radius-Ground.x;
    if (Ground.x<2. || Ground.y<=0. || gap>10. || gap< -25.) return vec3(0.);
    float rough=noise(relative.xz*.26+vec2(1.63*t,-1.29*t));
    float plume=noise(relative.xz*.13+vec2(0.,-.79*t));
    float crest=gap+.58*(rough-.5);
    float rim=bell(crest/.96)+.39*bell((crest+1.8)/1.68);
    float secondary=bell((crest+4.35+plume)/.48);
    float dust=bell((crest+5.+plume*3.)/(4.+3.*plume));
    float falloff=(.61+.39*abs(normal.y))*smoothstep(2.,23.,Ground.x)*Ground.y;
    vec3 shock=vec3(.58,.86,1.18)*(1.58*rim+.67*secondary+.19*bell(crest/5.9));
    vec3 fire=vec3(1.,.43,.095)*dust*(.4+1.37*rough*plume);
    return (shock+fire)*falloff;
}

void main() {
    vec4 original=texture(Scene,uv);
    vec3 ray=normalize(unproject(uv,.1));
    float depth=texture(Depth,uv).r;
    vec3 pos=unproject(uv,depth);
    bool sky=depth>=.9999992;
    float surface=sky?100000.:length(pos);
    float dist=max(.00001,length(Centre));
    float hit=dot(ray,Centre);
    vec3 closest=ray*hit-Centre;
    float b=max(.0001,length(closest));
    float t=Phase.x;
    float R=max(.001,Phase.y);
    float q=b/R;
    vec3 straight=Centre/dist;
    vec3 side=vec3(cos(Phase.w),0.,-sin(Phase.w));
    vec3 front=vec3(sin(Phase.w),0.,cos(Phase.w));
    vec3 axis=normalize(vec3(0.,1.,0.)-.404*front+(.175+.036*cos(t*.36))*side);
    side=normalize(cross(axis,front));
    vec3 skyRay=ray;
    vec2 mapped=uv;
    vec3 color=original.rgb;
    float night=smoothstep(.0,3.32,t)*(1.-smoothstep(17.65,21.94,t));
    float charge=smoothstep(12.30,14.59,t)*(1.-smoothstep(14.97,15.54,t));
    float flash=smoothstep(14.987,15.117,t)*(1.-smoothstep(15.143,15.84,t));
    float after=smoothstep(15.12,15.8,t)*(1.-smoothstep(16.16,21.65,t));
    float world=Strength.y;
    float visible=smoothstep(-1.,.3,surface-hit+R);
    float facing=smoothstep(.002,.17,hit/dist);
    float lens=smoothstep(2.94,3.83,t)*(1.-smoothstep(14.35,14.83,t))*facing;
    float fog=smoothstep(-4.,13.,surface-hit+1.5*R);
    vec3 normal=cross(dFdx(pos),dFdy(pos));
    normal=normal*inversesqrt(max(.000000000001,dot(normal,normal)));
    if(dot(normal,ray)>0.) normal=-normal;
    float scale=1.-smoothstep(4.3,7.1,q);
    if(lens>0. && scale>0. && fog>0.) {
        // Bend the backdrop towards the null ray and sample the actual terrain
        // where possible. Never stretch a nearby wall into the distant image.
        float a=lens*fog*scale*(.26/max(.94,q)+.19*log(1.+1./max(.038,q-1.)));
        vec3 offset=closest/b;
        vec3 bent=normalize(ray*cos(a)-offset*sin(a));
        vec2 ab=project(bent);
        float edgeFade=edge(ab);
        if(edgeFade>0. && dot(ray,bent)>.1) {
            float otherDepth=texture(Depth,ab).r;
            float otherDistance=length(unproject(ab,otherDepth));
            float ok=otherDepth>.9999992 ? 1. : smoothstep(-5.,5.,otherDistance-hit+.4*R);
            mapped=mix(uv,ab,edgeFade*ok*scale);
            color=texture(Scene,mapped).rgb;
            sky=texture(Depth,mapped).r>=.9999992;
        }
        skyRay=bent;
    }

    // Daylight drains out of the landscape before the disk ignites. Use
    // reconstructed distances, not a screen tint, to sweep light across roofs.
    float lunar=world*night;
    float range=length(pos-Centre);
    if (sky && (lunar>0. || (lens>0. && scale>0.))) {
        float light=sat(.32*flash+.16*after);
        vec3 heaven=vault(skyRay,t)*(1.-.93*charge);
        heaven+=mix(amber,ice,.34)*light;
        color=mix(color,heaven,sat(lunar*1.13));
    } else if(!sky) {
        vec3 lightDir=(Centre-pos)/max(.01,range);
        float ndl=sat(dot(lightDir,normal));
        float magic=exp(-range/86.)*(.45+.85*ndl);
        float direct=magic*night*(.64+.36*lightDir.y);
        vec3 environment=vec3(.29,.31,.47)+vec3(.095,.052,.0)*color;
        float edgeWave=bell((range-Phase.z)/4.)*smoothstep(15.,15.2,t)*(1.-smoothstep(17.25,18.07,t));
        vec3 glow=vec3(1.1,.41,.072)*direct*(.87+.13*sin(.87*t+range*.36));
        glow*=smoothstep(2.28,4.36,t)*(1.-.93*charge);
        // Embedded heat catches on the real inward-facing surfaces of the lifted blocks.
        float forming=smoothstep(.27,1.6,t)*(1.-smoothstep(2.95,4.83,t));
        float heat=smoothstep(1.35,2.88,t);
        float updraft=smoothstep(-24.,-6.,pos.y-Centre.y);
        float rim=forming*updraft*exp(-range/27.)*(.47+.95*ndl);
        glow+=mix(ice,whiteHot,heat)*rim*(.67+.58*heat);
        glow+=amber*forming*heat*exp(-range/6.8)*(.23+1.49*ndl);
        glow+=vec3(.86,.35,.089)*after*magic;
        glow+=(whiteHot+.48*ice)*flash*(.24+1.43*magic);
        glow+=edgeWave*vec3(.32,.48,.65);
        color=color*mix(vec3(1.),environment*(1.-.69*charge),lunar);
        color+=glow*(.4+.85*color)*(.74+.26*lightDir.y);
        if (t<4.86) {
            // Cool highlights on the faces of the rising mass give way to a hot inner edge.
            float edge=sq(1.-abs(dot(normal,ray)));
            vec3 lit=mix(vec3(.22,.6,1.),vec3(1.,.40,.057),smoothstep(1.45,2.9,t));
            color+=lit*rim*(.16+.82*edge);
        }
        if(t>15. && t<22.) color+=groundLight(pos-Centre,normal,t);
        color+=vec3(.065,.074,.176)*(.86-.75*charge)*smoothstep(25.,170.,surface)*lunar;
    }

    if (hit>0.) {
        if(lens>.0 && q<5.5) {
            color=disk(color,ray,axis,side,t,R,dist,hit,surface,lens);
            // Glow in the plane of the disk, suppressed behind foreground objects.
            float v=abs(dot(closest,axis))/R;
            float f=exp(-v*1.56)*bell((q-2.03)/2.4)*(1.-smoothstep(3.9,5.45,q));
            color+=amber*lens*visible*smoothstep(.99,1.34,q)*f*.16;
        }
        if (t<15.) {
            // The light builds inside the aggregate. Leave the centre empty during liftoff.
            float ember=smoothstep(1.95,3.05,t)*(1.-smoothstep(3.06,3.45,t));
            float width=mix(2.1,.35,smoothstep(2.42,3.1,t));
            vec3 pulse=mix(ice,whiteHot,smoothstep(2.18,2.97,t));
            color+=pulse*visible*(bell(b/width)*.82+.22*exp(-b*.237))*ember;
            if((t>.95 && t<4.7) || t>11.6) {
                // Subtle early filaments leave the silhouette of each incoming block legible.
                vec3 xaxis=normalize(cross(straight,abs(dot(straight,axis))<.99?axis:side));
                float angle=atan(dot(ray,xaxis),dot(ray,cross(straight,xaxis))+.00001);
                float spin=angle+.37*log(1.+b)-t*.22;
                float rays=pow(noise(vec2(spin*68.,t*.59)),5.);
                float sweep=fract(noise(vec2(floor(spin*63.),1.8))-.71*t);
                float wake=bell((b-75.*sweep)/12.)*rays;
                float fade=.19*(1.-smoothstep(3.2,4.68,t))+smoothstep(11.61,13.45,t)*(1.-smoothstep(14.23,14.89,t));
                color+=visible*ice*(.18*rays*exp(-b/27.)+wake*.88)*fade*
                        smoothstep(1.51,2.8,t)*smoothstep(R,R+2.,b)*facing;
            }
            color+=ice*visible*(bell(b/.58)*2.3+exp(-b*.26)*.52)*
                  smoothstep(14.17,14.64,t)*(1.-smoothstep(14.71,14.952,t));
        } else {
            vec3 energy=nova(ray,axis,side,t,b,hit,surface);
            color+=energy;
        }
        // Optical flare at ignition and at the end of the silent interval.
        float flare=(.28*bell((t-3.07)/.15)+.75*bell((t-14.54)/.25)+1.53*bell((t-15.26)/.69));
        vec2 optical=uv-project(Centre);
        float streak=exp(-abs(optical.y)*475.-abs(optical.x)*6.8);
        color+=visible*mix(ice,whiteHot,flash)*flare*(streak+.35*exp(-b*.10));
    }
    if(dist<R) color=mix(color,vec3(.0015,.0007,.004),smoothstep(0.,.07,1.-dist/R));
    color+=vec3(.19,.17,.145)*flash*world;
    vec3 mappedColor=min(color,vec3(.82))+.18*(1.-exp(-max(vec3(0.),color-.82)/.18));
    float fade=Strength.x*smoothstep(0.,.3,t)*(1.-smoothstep(21.33,21.99,t));
    fragColor=vec4(mix(original.rgb,mappedColor,fade),original.a);
}
