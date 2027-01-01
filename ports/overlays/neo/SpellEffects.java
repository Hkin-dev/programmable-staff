package com.hkin.programmable_staff.client;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.client.particle.*;
import com.hkin.programmable_staff.particle.ModParticles;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.*;
import java.util.ArrayDeque;
import java.util.function.Predicate;

/** Shared world pass for the four custom particles across pre- and post-extraction clients. */
@EventBusSubscriber(modid=ProgrammableStaff.MODID,value=Dist.CLIENT)
public final class SpellEffects {
    public abstract static class Effect {
        protected final ClientLevel level;
        protected final double x,y,z;
        protected int lifetime,age;
        protected float rCol,gCol,bCol,alpha,quadSize;
        protected Effect(ClientLevel level,double x,double y,double z){
            this.level=level;this.x=x;this.y=y;this.z=z;
        }
        public boolean isAlive(){return age<lifetime;}
        public void remove(){age=lifetime;}
        public void tick(){age++;}
        public abstract AABB getRenderBoundingBox(float partialTick);
        public abstract void render(VertexConsumer out,Camera eye,float partialTick);
        protected void setColor(float r,float g,float b){rCol=r;gCol=g;bCol=b;}
        protected void renderRotatedQuad(VertexConsumer out,Quaternionfc q,float x,float y,float z,float t){
            var point=new Vector3f();
            for(int i=0;i<4;i++){
                point.set(i==1||i==2?quadSize:-quadSize,i>=2?quadSize:-quadSize,0).rotate(q);
                out.addVertex(x+point.x,y+point.y,z+point.z).setColor(rCol,gCol,bCol,alpha);
            }
        }
    }
    private static final ArrayDeque<Effect> live=new ArrayDeque<>();
    private static final MagicCircleParticle.Provider circle=new MagicCircleParticle.Provider();
    private static final ImplosionParticle.Provider implosion=new ImplosionParticle.Provider();
    private static final SpellBeamParticle.Provider saber=new SpellBeamParticle.Provider(true),beam=new SpellBeamParticle.Provider(false);
    public static Effect emit(SimpleParticleType type,ClientLevel level,double x,double y,double z,double dx,double dy,double dz){
        Effect item;
        if(type==ModParticles.CAST_CIRCLE.get())item=circle.createParticle(type,level,x,y,z,dx,dy,dz);
        else if(type==ModParticles.IMPLOSION.get())item=implosion.createParticle(type,level,x,y,z,dx,dy,dz);
        else item=(type==ModParticles.SABER_BEAM.get()?saber:beam).createParticle(type,level,x,y,z,dx,dy,dz);
        if(item!=null){
            while(live.size()>=128)live.removeFirst().remove();
            live.addLast(item);
        }
        return item;
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Pre e){
        var mc=Minecraft.getInstance();
        if(mc.isPaused())return;
        live.removeIf(item->{
            if(item.level!=mc.level||!item.isAlive())return true;
            if(com.hkin.programmable_staff.spell.TimeStop.delay(item.level,item.x,item.y,item.z)<=0)item.tick();
            return !item.isAlive();
        });
    }
    @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())live.clear();}
    public static void render(VertexConsumer out, Camera eye,float partial,Predicate<AABB> visible){
        for(var item:live)if(item.isAlive() && visible.test(item.getRenderBoundingBox(partial)))item.render(out,eye,partial);
    }
}
