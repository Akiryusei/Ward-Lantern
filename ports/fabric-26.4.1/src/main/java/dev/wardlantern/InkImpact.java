package dev.wardlantern;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.ByteBuffer;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

public final class InkImpact {
    private static Vec3 contact;
    private static java.lang.ref.WeakReference<ClientLevel> level=new java.lang.ref.WeakReference<>(null);
    private static long start;
    private static boolean disabled;
    private static ByteBuffer params;
    private static final Identifier CHAIN=WardLantern.id("impact"), PARAM=WardLantern.id("textures/effect/ink_state.png");
    private InkImpact(){}
    static void mark(Vec3 where,ClientLevel world,long now){ contact=where;level=new java.lang.ref.WeakReference<>(world);start=now; }
    static boolean inView(Vec3 where) {
        GameRenderer renderer=Minecraft.getInstance().gameRenderer;
        Vec3 rel=where.subtract(renderer.mainCamera().position());
        if (renderer.mainCamera().forwardVector().dot(rel.toVector3f())<=.01) return false;
        Vec3 ndc=renderer.projectPointToScreen(where);
        return Double.isFinite(ndc.x)&&Double.isFinite(ndc.y)&&Math.abs(ndc.x)<=1&&Math.abs(ndc.y)<=1;
    }
    public static void render(GameRenderer gr,GraphicsResourceAllocator pool){
        var client=Minecraft.getInstance();var wc=WardClient.instance;
        if(disabled||wc==null||!wc.inkEnabled()||client.level==null||client.gui.screen()!=null) return;
        // Pre-warm only for opted-in users (manager caches chains and releases them on reload).
        // Never install ourselves as the global post effect or displace another mod.
        try{
            var chain=client.getShaderManager().getPostChain(CHAIN,Set.of(PostChain.MAIN_TARGET_ID));
            if(chain==null||contact==null||level.get()!=client.level) return;
            long now=System.nanoTime(); float power=wc.fun.burst(now);
            if(power<=0){contact=null;level.clear();return;}
            if(!inView(contact)) return;
            var p=gr.projectPointToScreen(contact); double u=.5+.5*p.x, v=.5+.5*p.y;
            if(params==null)params=ByteBuffer.allocateDirect(16);
            params.clear();
            for(double f:new double[]{u,v,power,Math.clamp((now-start)/160_000_000.0,0,1)})
                params.put((byte)0).put((byte)0).put((byte)0).put((byte)Math.round(255*Math.clamp(f,0,1)));
            params.flip();
            var tex=client.getTextureManager().getTexture(PARAM).textureView().texture();
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(tex,params,0,0,0,0,4,1);
            chain.process(gr.mainRenderTarget(),pool);
        }catch(RuntimeException e){
            disabled=true;
            org.slf4j.LoggerFactory.getLogger("Ward Lantern").warn("Live impact shading unavailable; protection and HUD remain enabled",e);
        }
    }
}
