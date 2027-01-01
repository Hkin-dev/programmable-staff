package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.OpusPath;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;

@EventBusSubscriber(modid=ProgrammableStaff.MODID,value=Dist.CLIENT)
public final class OpusRenderer {
    private record Trail(OpusPath p,long end) {}
    private static final ArrayDeque<Trail> trails=new ArrayDeque<>();
    public static void receive(OpusPath path) {
        var level=Minecraft.getInstance().level;
        if (level==null || !level.dimension().location().equals(path.dimension())) return;
        if (trails.size()>=1024) trails.removeFirst();
        trails.add(new Trail(path,level.getGameTime()+(path.abyss()?2:16)));
    }
    @SubscribeEvent public static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload e) {
        if (e.getLevel().isClientSide()) trails.clear();
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e) {
        if (trails.isEmpty() || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        long time=level.getGameTime();
        trails.removeIf(t->time>=t.end);
        if (trails.isEmpty()) return;
        var cam=e.getCamera().getPosition();
        var matrix=e.getModelViewMatrix();
        var old=RenderSystem.getShader();
        boolean depth=GL11.glIsEnabled(GL11.GL_DEPTH_TEST), blend=GL11.glIsEnabled(GL11.GL_BLEND),
                write=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK), cull=GL11.glIsEnabled(GL11.GL_CULL_FACE);
        try {
            RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false); RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            for (int pass=0;pass<2;pass++) {
                if (pass==1) RenderSystem.disableDepthTest(); else RenderSystem.enableDepthTest();
                var buf=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
                for (var trail:trails) {
                    var p=trail.p;
                    if (p.abyss()!=(pass==1)) continue;
                    Vec3 a=p.a().subtract(cam), b=p.b().subtract(cam);
                    Vec3 side=b.subtract(a).cross(a).normalize();
                    if (side.lengthSqr()<1e-8) side=new Vec3(1,0,0);
                    for (int k=0;k<2;k++) {
                        var w=side.scale((p.abyss()?.035:.012)*(k==0?3:1));
                        int alpha=p.abyss()?(k==0?65:235):(int)((trail.end-time)*(k==0?2:10));
                        int color=(alpha<<24)|(p.abyss()?(k==0?0x9955ff:0xf4dbff):0xbcd5e6);
                        for (Vec3 v:new Vec3[]{a.add(w),a.subtract(w),b.subtract(w),b.add(w)})
                            buf.addVertex(matrix,(float)v.x,(float)v.y,(float)v.z).setColor(color);
                    }
                }
                var mesh=buf.build();
                if (mesh!=null) BufferUploader.drawWithShader(mesh);
            }
        } finally {
            RenderSystem.setShader(()->old); RenderSystem.depthMask(write);
            if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull();
            if (!blend) RenderSystem.disableBlend();
        }
    }
}
