package com.hkin.programmable_staff.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.hkin.programmable_staff.ProgrammableStaff;
import net.minecraft.client.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.FrustumIntersection;

@EventBusSubscriber(modid=ProgrammableStaff.MODID,value=Dist.CLIENT)
public final class WorldView {
    static final WorldView FRAME=new WorldView();
    private final Matrix4f view=new Matrix4f(), projection=new Matrix4f();
    private final FrustumIntersection planes=new FrustumIntersection();
    private Camera eye;
    private DeltaTracker time;
    public static void capture(Camera camera,DeltaTracker timer,Matrix4f modelView,Matrix4f perspective){
        FRAME.eye=camera;
        FRAME.time=timer;
        FRAME.view.set(modelView);
        FRAME.projection.set(perspective);
        FRAME.planes.set(new Matrix4f(perspective).mul(modelView));
    }
    Camera getCamera(){return eye;}
    DeltaTracker getPartialTick(){return time;}
    Matrix4f getModelViewMatrix(){return view;}
    Matrix4f getProjectionMatrix(){return projection;}
    PoseStack getPoseStack(){var stack=new PoseStack();stack.mulPose(view);return stack;}
    WorldView getFrustum(){return this;}
    boolean isVisible(AABB b){
        Vec3 p=eye.getPosition();
        return planes.testAab((float)(b.minX-p.x),(float)(b.minY-p.y),(float)(b.minZ-p.z),
                (float)(b.maxX-p.x),(float)(b.maxY-p.y),(float)(b.maxZ-p.z));
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent.AfterLevel ignored){
        if(FRAME.eye==null || Minecraft.getInstance().level==null)return;
        try {
            CelestialRenderer.render(FRAME);
            HeavenGateRenderer.render(FRAME);
            OpusRenderer.render(FRAME);
            ScarletBloomRenderer.render(FRAME);
            SolarSky.render(FRAME);
            CultivatedSky.render(FRAME);
            SupernovaRenderer.render(FRAME);
            SpellParticles.render(FRAME);
            var buffer=StaffGL.INSTANCE.getBuffer(StaffGL.SPARKS);
            com.hkin.programmable_staff.client.SpellEffects.render(buffer,FRAME.eye,FRAME.time.getGameTimeDeltaPartialTick(false),FRAME::isVisible);
            buffer.endBatch(StaffGL.SPARKS);
            TimeStopRenderer.render(FRAME);
            StaffChantVisuals.renderTargetHighlight(FRAME);
        } finally { StaffGL.finish(); }
    }
}
