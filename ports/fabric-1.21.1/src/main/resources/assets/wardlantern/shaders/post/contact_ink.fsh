#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D InSampler;
uniform sampler2D StateSampler;
layout(location=0) in vec2 texCoord;
layout(location=0) out vec4 fragColor;
float luma(vec3 x){return dot(x,vec3(.27,.57,.16));}
float lum(vec2 p){return luma(texture(InSampler,p).rgb);}
float hash(float n){return fract(sin(n*237.51+53.92)*2315.35);}
void main(){
    vec2 uv=texCoord, sz=vec2(textureSize(InSampler,0)), px=1.0/sz;
    vec2 center=vec2(texelFetch(StateSampler,ivec2(0,0),0).a,texelFetch(StateSampler,ivec2(1,0),0).a);
    float power=texelFetch(StateSampler,ivec2(2,0),0).a, time=texelFetch(StateSampler,ivec2(3,0),0).a;
    vec3 live=texture(InSampler,uv).rgb; float l=luma(live);
    vec2 d=(uv-center)*vec2(sz.x/sz.y,1.),q=d*sz.y; float r=length(d),a=atan(d.y,d.x);
    vec2 e=px*max(1.0,sz.y/400.);
    float edge=max(abs(lum(uv+vec2(e.x,0.))-lum(uv-vec2(e.x,0.))),abs(lum(uv+vec2(0.,e.y))-lum(uv-vec2(0.,e.y))));
    float diag=abs(lum(uv+e)-lum(uv-e))*.70;
    vec3 ink=vec3(.08,.065,.115), shadow=vec3(.145,.115,.22), backdrop=vec3(.64,.62,.68), paper=vec3(.80,.80,.79);
    // Retain three cool midtones in caves instead of flattening everything < .22 into one black band.
    vec3 cave=mix(vec3(.24,.23,.32),vec3(.48,.47,.54),smoothstep(.015,.25,l));
    vec3 tone=mix(cave,backdrop,smoothstep(.22,.34,l));
    tone=mix(tone,paper,smoothstep(.47,.56,l));
    // Preserve actual silhouette, weapon, floor and block edges from the live scene.
    tone=mix(tone,ink,smoothstep(.023,.15,max(edge,diag))*.92);
    float hatch=1.-smoothstep(.04,.18,abs(fract((gl_FragCoord.x+gl_FragCoord.y*.71)/5.)-.5));
    tone=mix(tone,ink,hatch*.32*(1.-smoothstep(.24,.46,l)));
    // Fixed angular seeds avoid temporal glitter. Phase grows the ink away from the contact.
    float b=(a+3.14159265)*33.9, sector=floor(b),rand=hash(sector),lane=abs(fract(b)-.5);
    float ray=(1.-smoothstep(.012,.065+rand*.13,lane))*smoothstep(.055+rand*.42,.10+rand*.48,r);
    tone=mix(tone,ink,ray*.76);
    float star=.006+.040*pow(max(0.,cos(5.*a+.9)),12.)+.033*pow(max(0.,cos(3.*a-.4)),20.);
    star*=1.+.11*time;
    float rim=r-(.040+.058*time+.009*sin(7.*a+.6)+.004*sin(15.*a));
    float arc=1.-smoothstep(.0018,.0055,abs(rim));
    tone=mix(tone,vec3(.32,.23,.53),arc*.84);
    tone=mix(tone,ink,1.-smoothstep(star+.007,star+.012,r));
    tone=mix(tone,vec3(.62,.44,.91),1.-smoothstep(star+.002,star+.006,r));
    tone=mix(tone,vec3(.65,.88,.95),1.-smoothstep(star*.77,star+.001,r));
    fragColor=vec4(mix(live,tone,power*.94),1.);
}
