#version 150
in vec3 point;
in vec2 local;
in vec4 face;
out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx)*vec3(.1031,.103,.0973));
    q += dot(q,q.yzx+33.33);
    return fract((q.x+q.y)*q.z);
}

float noise2(vec2 p) {
    vec2 b = floor(p), f = fract(p);
    f = f*f*(3.-2.*f);
    return mix(mix(hash(b),hash(b+vec2(1,0)),f.x),mix(hash(b+vec2(0,1)),hash(b+vec2(1)),f.x),f.y);
}

void main() {
    float day = face.g;
    vec2 p = local*1.63+face.b*127.;
    float a = noise2(p);
    float b = noise2(p*2.71+a*2.3);
    float grit = noise2(p*9.8+b*1.5);
    float fissure = exp(-abs(b-.5)*19.)*smoothstep(.3,.69,a);
    float rim = exp(-face.r*(12.+18.*grit));
    vec3 n = cross(dFdx(point),dFdy(point));
    n /= max(.000001,length(n));
    float facing = .56+.44*abs(dot(n,vec3(.25,.85,.46)));
    float shade = face.a*facing;
    float heat = a*.42+b*.32+grit*.26;
    vec3 ember = mix(vec3(.126,.007,.006),vec3(1.,.27,.01),heat);
    ember = mix(ember,vec3(1.,.961,.67),smoothstep(.42,.76,heat));
    vec3 carbon = mix(vec3(.011,.005,.024),vec3(.197,.049,.212),heat*heat);
    vec3 base = mix(carbon,ember,day)*shade;
    vec3 edge = mix(vec3(.97,.046,.57),vec3(1.,.46,.038),day);
    float glow = (rim*(.47+.97*heat)+.59*fissure)*(.3+.98*shade);
    fragColor = vec4(base + edge*glow + vec3(.85,.72,1.)*glow*glow*.26,1.);
}
