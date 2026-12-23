package dev.wardlantern;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Minecraft 1.20.1 framebuffer post-processing. Never replaces the player's active post stack. */
public final class InkImpact {
    private static Vec3 contact, eye;
    private static java.lang.ref.WeakReference<ClientLevel> world=new java.lang.ref.WeakReference<>(null);
    private static final Matrix4f clip=new Matrix4f();
    private static PostChain chain;
    private static int width=-1,height=-1;
    private static boolean disabled;
    private static long start;
    private InkImpact(){}
    public static void capture(Camera camera, Matrix4f view, Matrix4f projection){
        if(WardClient.instance==null || !WardClient.instance.inkEnabled()){eye=null;return;}
        eye=camera.getPosition();clip.set(projection).mul(view);
    }
    private static Vector4f project(Vec3 p){
        if(eye==null || p==null)return null;
        Vec3 d=p.subtract(eye);Vector4f v=clip.transform(new Vector4f((float)d.x,(float)d.y,(float)d.z,1));
        if(!Float.isFinite(v.w)||v.w<=0.01f)return null;
        v.div(v.w);return Math.abs(v.x)<=1&&Math.abs(v.y)<=1 ? v:null;
    }
    static boolean inView(Vec3 p){return project(p)!=null;}
    static void mark(Vec3 where,ClientLevel level,long now){contact=where;world=new java.lang.ref.WeakReference<>(level);start=now;}
    public static void reset(){
        if(chain!=null)chain.close();
        chain=null;width=height=-1;eye=null;contact=null;world.clear();disabled=false;
    }
    private static void uniform(String name,float value){
        for(var pass:((dev.wardlantern.mixin.WardPostAccess)(Object)chain).wardlantern$passes())pass.getEffect().safeGetUniform(name).set(value);
    }
    public static void render(){
        var c=Minecraft.getInstance();var wc=WardClient.instance;
        if(disabled || c.level==null || wc==null || !wc.inkEnabled() || c.screen!=null)return;
        var target=c.getMainRenderTarget();
        try{
            if(chain==null)chain=new PostChain(c.getTextureManager(),c.getResourceManager(),target,
                new ResourceLocation("wardlantern","shaders/post/impact.json"));
            if(width!=target.width || height!=target.height){width=target.width;height=target.height;chain.resize(width,height);}
            if(contact==null||world.get()!=c.level)return;
            long now=System.nanoTime();float power=wc.fun.burst(now);
            if(power<=0){contact=null;world.clear();return;}
            var projected=project(contact);if(projected==null)return;
            uniform("ContactX",0.5f+0.5f*projected.x);uniform("ContactY",0.5f+0.5f*projected.y);
            uniform("ImpactPower",power);uniform("ImpactTime",Math.min(1f,Math.max(0f,(now-start)/160_000_000f)));
            try{chain.process(0);}finally{target.bindWrite(true);}
        }catch(java.io.IOException|RuntimeException e){
            reset();disabled=true;
            org.slf4j.LoggerFactory.getLogger("Ward Lantern").warn("Impact shader unavailable; gameplay is unaffected",e);
        }
    }
}
