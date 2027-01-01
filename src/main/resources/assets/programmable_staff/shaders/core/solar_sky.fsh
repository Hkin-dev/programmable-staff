#version 150
uniform sampler2D Scene;
uniform sampler2D Depth;
uniform mat4 Unclip;
uniform mat4 Clip;
uniform vec3 Centre;
uniform vec3 Phase;
uniform sampler2D Bodies;
uniform int Texels;
in vec2 uv;
out vec4 fragColor;

float hash(vec2 p) {
    vec3 v=fract(p.xyx*vec3(.1031,.1030,.0973));
    v+=dot(v,v.yzx+33.33);
    return fract((v.x+v.y)*v.z);
}
float noise(vec2 p) {
    vec2 i=floor(p), f=fract(p);
    f=f*f*(3.-2.*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),
               mix(hash(i+vec2(0,1)),hash(i+1.),f.x),f.y);
}
float turbulence(vec2 p) {
    mat2 turn=mat2(1.62,1.23,-1.23,1.62);
    float a=.53*noise(p);
    p=turn*p+4.7;
    a+=.27*noise(p);
    p=turn*p+4.7;
    a+=.14*noise(p);
    return a+.06*noise(turn*p);
}

// Sample the stellar surface in world axes. Translation changes both the limb and the granulation.
vec3 plasma(vec3 p,float t,float depth) {
    vec2 a=vec2(p.x+.47*p.y,p.z-.32*p.y);
    float flow=turbulence(a*3.1+vec2(t*.14,-t*.1));
    float field=turbulence(p.xy*6.3+flow*2.-t*.22)+turbulence(p.zy*4.7+flow-t*.17);
    float grain=turbulence(a*26.+vec2(field*2.,flow*3.)+t*.34);
    float thread=exp(-abs(field+.21*grain-1.08)*19.);
    float hot=smoothstep(.32,1.6,field+.34*grain);
    vec3 fire=mix(vec3(.54,.035,.012),vec3(1.3,.64,.055),hot);
    fire+=vec3(.46,.72,.47)*thread+vec3(.22,.2,.09)*grain;
    return fire+vec3(.37,.28,.16)*depth;
}

vec3 photosphere(vec3 sky,vec4 nearSun,float time,float aa) {
    float r=sqrt(nearSun.x);
    if (r>5.) return sky;
    vec2 p=nearSun.yz;
    float id=nearSun.w;
    float t=time*.23+id*3.71;
    float a=atan(p.y,p.x+.0000001);
    vec2 az=vec2(cos(a),sin(a));
    float jets=turbulence(az*10.+t*.31-r*.48);
    float fire=noise(az*68.-r*.9+t)*.25+jets;
    float rim=abs(r-1.);
    float outside=max(r-1.,0.);
    float rays=pow(noise(az*46.+t*.08),3.)+.20*noise(az*115.+t*.3);
    float fan=.14+.23*pow(.5+.5*cos(a*12.+id*4.+t*.15),8.);
    float longRays=pow(max(0.,cos(a*4.+t*.06)),90.)+.5*pow(max(0.,sin(a*4.+t*.06)),160.);
    float scatter=(rays*.39+fan+longRays*.5)*exp(-outside*1.32);
    // Broad soft bloom, white diffraction fringe and fine rays against the amber sky.
    sky+=vec3(.90,.54,.17)*exp(-outside*2.1)*(1.+fire*.37);
    sky+=vec3(1.,.93,.55)*scatter;
    sky+=vec3(1.,.97,.74)*(1.+.8*fire)*exp(-outside*9.0);
    sky+=vec3(1.,.64,.25)*exp(-outside*3.)*exp(-abs(p.y)*28.)*.65;
    if (r>1.06) return sky;
    vec2 q=p*(1.+.42*r*r);
    float swirls=turbulence(q*4.2+vec2(t,-t*.44));
    float granules=turbulence(q*13.+swirls*2.4-t);
    float edge=smoothstep(.48,1.11,r);
    float bands=.58*granules+.42*swirls;
    vec3 disk=mix(vec3(1.,1.,.974),vec3(1.,.933,.52),smoothstep(.05,1.,r));
    disk-=vec3(0.,.135,.34)*edge*(1.-smoothstep(.17,.58,bands));
    disk+=vec3(.18,.16,.27)*exp(-rim*52.);
    return mix(sky,disk,1.-smoothstep(1.-aa,1.+aa,r-.012*(jets-.5)));
}

void main() {
    vec4 original=texture(Scene,uv);
    float depth=texture(Depth,uv).r;
    vec4 view=Unclip*vec4(uv*2.-1.,-.8,1.);
    vec3 ray=normalize(view.xyz);
    float count=Phase.x, time=Phase.y, strength=Phase.z;
    float heat=1.-exp(-.17*count);
    float forward=dot(ray,Centre);
    if (depth<.9999992) {
        // Preserve occluders. Only warm existing light, leaving deep shade intact.
        vec3 lit=original.rgb;
        float light=dot(lit,vec3(.24,.64,.12));
        lit*=mix(vec3(1.),vec3(1.23,.805,.62),.6+.4*heat);
        lit+=vec3(.18,.061,.012)*light*(.55+heat+max(forward,0.));
        fragColor=vec4(mix(original.rgb,lit,strength),original.a);
        return;
    }
    vec4 nearest=vec4(1e12,0.,0.,0.);
    float bloom=0., radius=.31, hit=1e30;
    vec4 surface=vec4(0.);
    int width=textureSize(Bodies,0).x;
    vec3 inv=1./mix(ray,vec3(1e-12),lessThan(abs(ray),vec3(1e-12)));
    for(int i=0;i<Texels;++i) {
        vec4 b=texelFetch(Bodies,ivec2(i%width,i/width),0);
        if(b.w<0.) {
            ++i;
            vec4 upper=texelFetch(Bodies,ivec2(i%width,i/width),0);
            vec3 a=b.xyz*inv,c=upper.xyz*inv;
            vec3 lo=min(a,c),hi=max(a,c);
            if(max(0.,max(lo.x,max(lo.y,lo.z)))>min(hi.x,min(hi.y,hi.z))) i=int(upper.w)-1;
            continue;
        }
        vec3 offset=b.xyz/b.w;
        float d2=dot(offset,offset);
        float along=dot(offset,ray);
        if (d2<=1.) {
            float distance=along+sqrt(max(0.,1.-d2+along*along));
            vec3 field=plasma(ray*(.58+distance*.45)-offset*.77,time,1.-sqrt(d2));
            vec3 inner=plasma(ray*1.3-offset*6.,time*1.4,.25);
            vec3 color=mix(field,inner,.25)+vec3(.38,.32,.26)*pow(max(0.,along),3.);
            fragColor=vec4(mix(original.rgb,color,strength),original.a);
            return;
        }
        if(along<=0.) continue;
        float r2=max(0.,d2-along*along);
        if(r2>30.) continue;
        bloom+=1./(1.+r2*r2*.38);
        float entry=r2<=1.?b.w*(along-sqrt(1.-r2)):1e30;
        if(entry>hit || (entry==hit && r2>=nearest.x)) continue;
        hit=entry;
        radius=inversesqrt(d2);
        vec3 n=offset*radius;
        vec3 u=normalize(cross(n,abs(n.z)<.95?vec3(0.,0.,1.):vec3(1.,0.,0.)));
        nearest=vec4(r2,dot(ray,u)/radius,dot(ray,cross(u,n))/radius,float(i));
        surface=vec4(ray*(along-sqrt(max(0.,1.-r2)))-offset,radius);
    }
    float elev=max(0.,ray.y);
    vec3 high=mix(vec3(.14,.088,.176),vec3(.23,.056,.052),heat);
    vec3 low=mix(vec3(1.,.726,.374),vec3(1.,.462,.114),heat);
    vec3 sky=mix(low,high,smoothstep(-.16,1.08,elev));
    float d=max(0.,1.-forward);
    sky+=vec3(.95,.42,.085)*exp(-d*3.4);
    vec2 plane=ray.xz/(.16+elev);
    vec2 wind=vec2(time*.012,0.);
    float mist=turbulence(plane*1.55+wind);
    float cloud=turbulence(plane*vec2(1.21,2.74)+mist*1.38+wind);
    sky=mix(sky,vec3(.36,.078,.055),smoothstep(.43,.84,cloud)*.76);
    sky+=vec3(.54,.235,.07)*exp(-abs(cloud-.525)*20.)*(.15+mist)*smoothstep(-.1,1.,forward);
    sky+=vec3(.5,.215,.037)*bloom;
    sky+=vec3(.28,.21,.12)*exp(-elev*13.);
    float aa=clamp(1.3/(float(textureSize(Scene,0).y)*radius),.002,.09);
    sky=photosphere(sky,nearest,time,aa);
    if (surface.w>.34 && nearest.x<1.) {
        float proximity=smoothstep(.34,.98,surface.w);
        vec3 field=plasma(surface.xyz*1.5,time,0.);
        // At arm's length planet-scale texture detail becomes nearly uniform.
        // Resolve smaller convection cells continuously as the camera approaches.
        float gap=max(0.,1./surface.w-1.);
        vec3 detail=plasma(surface.xyz*21.,time*1.35,0.);
        vec3 fine=plasma(surface.xyz*240.,time*1.8,0.);
        field=mix(field,detail,.66*(1.-smoothstep(.015,.28,gap)));
        field=mix(field,fine,.71*(1.-smoothstep(.002,.029,gap)));
        field=mix(field,plasma(ray*.58-surface.xyz*.77,time,0.),.52*(1.-smoothstep(.0,.007,gap)));
        float limb=smoothstep(.76,1.,nearest.x);
        sky=mix(sky,field+vec3(.33,.24,.13)*(1.-proximity),proximity*(1.-limb));
    }
    sky=min(sky,vec3(1.));

    fragColor=vec4(mix(original.rgb,sky,strength),original.a);
}
