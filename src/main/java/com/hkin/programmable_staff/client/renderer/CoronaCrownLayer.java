package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class CoronaCrownLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private CoronaCrownLayer(PlayerRenderer player) { super(player); }

    @SubscribeEvent
    public static void attach(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            PlayerRenderer player = event.getSkin(skin);
            if (player != null) player.addLayer(new CoronaCrownLayer(player));
        }
    }

    @Override public void render(PoseStack pose, MultiBufferSource source, int light, AbstractClientPlayer player,
            float stride, float speed, float partial, float age, float yaw, float pitch) {
        if (!CultivatedSky.crowned(player.getUUID()) || player.isInvisible() || player.isSpectator()) return;
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        pose.translate(0, -.724 + .018*Math.sin(age*.09), 0);
        pose.mulPose(Axis.YP.rotation(age*.012f));
        var mat = pose.last().pose();
        var out = source.getBuffer(RenderType.debugQuads());
        for (int i=0; i<16; ++i) {
            float a = (float)(Math.PI*i/8), b = a + (float)Math.PI/8;
            band(out,mat,a,b,-.058f,.01f,0xff361938,0xff150f21);
            band(out,mat,a,b,-.066f,-.047f,0xfffff4a4,0xffee9524);
            band(out,mat,a,b,.002f,.022f,0xffffd95b,0xffd57d20);
            if (i%2 == 0) {
                float h = i%4 == 0 ? -.193f : -.134f;
                vertex(out,mat,a,-.057f,0xfff88a18);
                vertex(out,mat,a+.124f,h,0xffffe570);
                vertex(out,mat,b-.124f,h,0xfffffcbb);
                vertex(out,mat,b,-.057f,0xfff9b127);
            }
        }
        pose.popPose();
    }

    private static void band(VertexConsumer out, Matrix4f mat, float a, float b, float top, float low, int c, int d) {
        vertex(out,mat,a,top,c);
        vertex(out,mat,b,top,c);
        vertex(out,mat,b,low,d);
        vertex(out,mat,a,low,d);
    }

    private static void vertex(VertexConsumer out, Matrix4f mat, float theta, float y, int color) {
        out.addVertex(mat, (float)Math.sin(theta)*.319f, y, (float)Math.cos(theta)*.319f).setColor(color);
    }
}
