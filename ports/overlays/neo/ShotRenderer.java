package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.entity.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

abstract class ShotRenderer<T extends AbstractSpellProjectile> extends EntityRenderer<T,ShotRenderer.Frame> {
    protected ShotRenderer(EntityRendererProvider.Context context) { super(context); }

    public static final class Frame extends EntityRenderState {
        int tickCount, id;
        float partial;
        boolean ice, shard, blackHole, spark, summon;
        Vec3 offset, movement;
        final Quaternionf facing = new Quaternionf();
        int getId(){return id;}
        Vec3 getDeltaMovement(){return movement;}
        boolean isIce(){return ice;}
        boolean isShard(){return shard;}
        boolean isBlackHole(){return blackHole;}
        boolean isSparkVariant(){return spark;}
        boolean isSummonVariant(){return summon;}
    }
    @Override public Frame createRenderState(){return new Frame();}
    @Override public Vec3 getRenderOffset(Frame state){return state.offset;}
    @Override public void extractRenderState(T shot,Frame state,float partial){
        super.extractRenderState(shot,state,partial);
        state.partial=partial;
        state.tickCount=shot.tickCount;
        state.id=shot.getId();
        state.offset=ProjectileMotion.offset(shot,partial);
        state.movement=shot.getDeltaMovement();
        if(shot instanceof ElementalProjectile e){
            state.ice=e.isIce();
            state.shard=e.isShard();
            state.blackHole=e.isBlackHole();
            if(state.blackHole)SpellParticles.track(e);
        }
        if(shot instanceof MagicBoltProjectile e){
            state.summon=e.isSummonVariant();
            state.spark=e.isSparkVariant();
        }
        if(state.ice || shot instanceof SawBladeProjectile){
            var pose=new PoseStack();
            ProjectileMotion.align(pose,shot,partial);
            state.facing.setFromNormalized(pose.last().pose());
        }
    }
    abstract ResourceLocation getTextureLocation(Frame frame);
    abstract void draw(Frame frame,PoseStack stack,VertexConsumer vertices,Quaternionf camera,boolean trail);
    ResourceLocation trail(Frame frame){return null;}
    @Override public void submit(Frame frame,PoseStack stack,net.minecraft.client.renderer.SubmitNodeCollector nodes,
                                 net.minecraft.client.renderer.state.CameraRenderState camera) {
        var view=new Quaternionf(camera.orientation);
        submitLayer(frame,stack,nodes,view,getTextureLocation(frame),false);
        var extra=trail(frame);
        if(extra!=null)submitLayer(frame,stack,nodes,view,extra,true);
        super.submit(frame,stack,nodes,camera);
    }
    private void submitLayer(Frame frame,PoseStack stack,net.minecraft.client.renderer.SubmitNodeCollector nodes,
                             Quaternionf view,ResourceLocation texture,boolean trail){
        nodes.submitCustomGeometry(stack,net.minecraft.client.renderer.RenderType.entityCutoutNoCull(texture),(pose,vertices)->{
            var local=new PoseStack();
            local.last().set(pose);
            draw(frame,local,vertices,view,trail);
        });
    }
}
