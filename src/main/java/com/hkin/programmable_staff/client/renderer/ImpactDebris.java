package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.network.ImpactDebrisPayload;
import com.hkin.programmable_staff.network.SunQuestPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.ArrayDeque;
import java.util.List;

import static java.lang.Math.*;

/** World-space fragments sampled by the shock wave. The merger clock also freezes these in a time stop. */
public final class ImpactDebris {
    private ImpactDebris() {}
    private record Chip(Vec3 offset, BlockState state, int born, double seed) {}
    private static final int CAP = 208;
    private static final ArrayDeque<Chip> chips = new ArrayDeque<>();
    private static Vec3 center;
    private static Vec3 delta;
    private static double age;

    public static void receive(ImpactDebrisPayload batch) {
        var level = Minecraft.getInstance().level;
        if (level==null || !batch.dimension().equals(level.dimension().location())) return;
        if (!batch.center().equals(center)) {
            var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            if (!chips.isEmpty() && eye.distanceToSqr(center)<eye.distanceToSqr(batch.center())) return;
            chips.clear();
            center = batch.center();
        }
        for (var piece : batch.pieces()) {
            var state = Block.stateById(piece.stateId());
            if (state.hasBlockEntity() || state.getRenderShape()!=RenderShape.MODEL) continue;
            Vec3 offset = Vec3.atCenterOf(piece.pos()).subtract(center);
            if (offset.lengthSqr()>81.*81.) continue;
            if (chips.size()==CAP) chips.removeFirst();
            double seed = (net.minecraft.util.Mth.getSeed(piece.pos()) & 65535)/65536.;
            chips.addLast(new Chip(offset,state,batch.age(),seed));
        }
    }

    static void clear() {
        chips.clear();
        center = null;
    }

    static int prepare(List<CultivatedSky.Visible> visible, double elapsed) {
        if (chips.isEmpty()) return 0;
        for (var v : visible) {
            var body = v.pose();
            if (body.phase()!=SunQuestPayload.MERGER || !body.center().equals(center) || v.distance()>256.) continue;
            delta = v.delta();
            age = body.age() + (body.chilled() ? 0. : elapsed);
            chips.removeIf(c -> age>arrival(c));
            return chips.size();
        }
        clear();
        return 0;
    }

    private static double arrival(Chip chip) {
        return max(chip.born+66.+chip.seed*38.,114.+chip.seed*125.);
    }

    private static double smooth(double x) {
        x = clamp(x,0.,1.);
        return x*x*(3.-2.*x);
    }

    static int draw(Minecraft mc, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        int count = 0;
        for (var chip : chips) {
            double seed = chip.seed;
            double life = age-chip.born;
            if (life<=0) continue;
            double t = life/(arrival(chip)-chip.born);
            double launch = 1.-exp(-.106*life);
            double pull = smooth((t-.23)/.77);
            double turn = (.48*launch+(2.2+seed*4.6)*pull)*(seed<.16 ? -1. : 1.);
            Vec3 from = chip.offset;
            double r = from.length();
            double spread = launch*(6.+12.*seed);
            Vec3 v = from.yRot((float)turn).scale((1.-pull)*(1.+spread/max(4.,r)));
            v = v.add(delta).add(0.,(15.+seed*17.)*launch*(1.-pull),0.);
            float size = (float)((1.+seed*.79*launch)*(1.-smooth((t-.76)/.24))*smooth((v.lengthSqr()-2.)/34.));
            if (size<.05f) continue;
            pose.pushPose();
            pose.translate(v.x,v.y,v.z);
            pose.mulPose(Axis.XP.rotation((float)(life*(.092+.159*seed))));
            pose.mulPose(Axis.ZP.rotation((float)(turn+life*(.11-.32*seed))));
            pose.scale(size,size,size);
            pose.translate(-.5,-.5,-.5);
            mc.getBlockRenderer().renderSingleBlock(chip.state,pose,buffers,LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,ModelData.EMPTY,null);
            pose.popPose();
            count++;
        }
        return count;
    }
}
