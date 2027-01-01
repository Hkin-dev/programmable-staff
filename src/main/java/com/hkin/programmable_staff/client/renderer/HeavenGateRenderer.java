package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.ProgrammableStaff;
import com.hkin.programmable_staff.network.HeavenGatePayload;
import com.hkin.programmable_staff.spell.HeavenGate;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashSet;
import java.util.Set;
import static java.lang.Math.*;

@EventBusSubscriber(modid = ProgrammableStaff.MODID, value = Dist.CLIENT)
public final class HeavenGateRenderer {
    private static final Set<HeavenGatePayload> GATES = new HashSet<>();
    private static final HeavenGateRenderer INSTANCE = new HeavenGateRenderer();

    public static void receive(HeavenGatePayload gate) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension().location().equals(gate.dimension())) GATES.add(gate);
    }

    @SubscribeEvent
    public static void unload(net.neoforged.neoforge.event.level.LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) GATES.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || GATES.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        GATES.removeIf(g -> now - g.start() >= HeavenGate.DURATION || !level.dimension().location().equals(g.dimension()));
        for (var gate : GATES) {
            var base = gate.base();
            if (!event.getFrustum().isVisible(new net.minecraft.world.phys.AABB(
                    base.x-64, base.y-1, base.z-64, base.x+64, base.y+51, base.z+64))) continue;
            double age = now - gate.start() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
            if (age >= 0) INSTANCE.draw(event, gate, age / 20.);
        }
    }

    VertexConsumer v;
    org.joml.Matrix4f m;
    double a,ox,oz,h,opacity;
    static final double TAU=PI*2;
    static final int SUN=0xfff7cf, GOLD=0xffbe46, SKY=0x8afaff;
    void pt(double x,double y,double z,int c){
        v.addVertex(m,(float)x,(float)y,(float)z).setColor(c).setUv(.52f,.52f)
          .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
    }
    void band(double x,double z,double u,double w,double width,int col,int alpha){
        double len=hypot(u-x,w-z);
        if(len<.001)return;
        double dx=(w-z)*width*.5/len,dz=(x-u)*width*.5/len;
        int c=col|((int)(opacity*alpha)<<24);
        pt(x+dx,h,z+dz,c);pt(u+dx,h,w+dz,c);pt(u-dx,h,w-dz,c);pt(x-dx,h,z-dz,c);
    }
    void line(double x,double z,double u,double w,double width,int col){
        double ca=cos(a),sa=sin(a);
        double X=ox+x*ca-z*sa,Z=oz+x*sa+z*ca,U=ox+u*ca-w*sa,W=oz+u*sa+w*ca;
        if(width>=.17){band(X,Z,U,W,width*5,GOLD,24);band(X,Z,U,W,width*2.3,GOLD,64);}
        band(X,Z,U,W,width,col,250);
    }
    void ring(double r,int n,double width,int col){
        for(int i=0;i<n;i++){
            double b=TAU*i/n,c=TAU*(i+1)/n;
            line(r*cos(b),r*sin(b),r*cos(c),r*sin(c),width,col);
        }
    }
    void diamond(double r,double x,double z,double width,int col){
        for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)line(r+i*x,0,r,j*z,width,col);
    }
    void beam(double x,double z,double radius,double bottom,int col){
        int n=radius>3?144:16;
        col=(col&0xffffff)|((int)((col>>>24)*opacity)<<24);
        for(int i=0;i<n;i++){
            double b=TAU*i/n,c=TAU*(i+1)/n;
            double X=x+radius*cos(b),Z=z+radius*sin(b),U=x+radius*cos(c),W=z+radius*sin(c);
            pt(X,h,Z,col);pt(U,h,W,col);pt(U,bottom,W,col);pt(X,bottom,Z,col);
        }
    }
    double smooth(double u){u=max(0,min(1,u));return u*u*(3-2*u);}
    private void draw(RenderLevelStageEvent e, HeavenGatePayload gate, double s) {
        var mc = Minecraft.getInstance();
        var base = gate.base();
        double fade=1-smooth((s-14.6)/1.15);
        if(fade<=0)return;
        var p=e.getPoseStack();var cam=e.getCamera().getPosition();
        p.pushPose();p.translate(base.x-cam.x,base.y+HeavenGate.HEIGHT-cam.y,base.z-cam.z);
        p.scale((float)gate.scale(),1,(float)gate.scale());
        m=p.last().pose();
        var type=RenderType.entityTranslucent(ResourceLocation.withDefaultNamespace("textures/block/snow.png"));
        var buf=mc.renderBuffers().bufferSource();v=buf.getBuffer(type);
        ox=oz=0;h=0;
        opacity=fade*smooth(s/.8);
        double grow=smooth(s/3);
        a=s*.11;
        ring(6,48,.38,SUN);ring(8,6,.21,GOLD);
        if(s<3)ring(8+51*grow,144,.33,SUN);
        opacity=fade*smooth((s-1)/1.2);
        for(int i=0;i<12;i++){
            a=HeavenGate.angle(i, s);
            diamond(20,14,6,.21,GOLD);diamond(19,11,3,.12,SUN);
            line(9,0,28,0,.13,SUN);
        }
        ring(24,120,.19,SUN);ring(25,120,.09,GOLD);
        h=2;opacity=fade*smooth((s-2)/1.2);
        ring(59.8,240,.24,SUN);ring(58.9,240,.12,GOLD);
        ring(53,240,.24,SUN);ring(52,240,.1,GOLD);
        for(int i=0;i<144;i++){
            a=i*TAU/144-s*.057;
            line(59,0,i%6==0?61:59.6,0,.14,GOLD);
            if(i%3==0){diamond(56,2.2,1.2,.21,SUN);line(54.6,0,57.4,0,.13,SKY);}
            else{
                line(54.5,0,57.5,0,.18,GOLD);
                int d=i%2==0?1:-1;
                line(55,0,56,d*1.15,.16,SUN);line(57,0,56,-d*1.15,.16,SUN);
                if(i%5<2)line(57.5,-.8,57.5,.8,.14,GOLD);
            }
        }
        h=-1.2;opacity=fade*smooth((s-2.6)/1.2);
        for(int i=0;i<12;i++){
            a=HeavenGate.angle(i, s);
            line(48,0,24,41.569,.21,SUN);
            line(46,0,23,39.837,.1,GOLD);
            diamond(49,2.5,1.4,.24,SKY);
        }
        h=-3;
        for(int i=0;i<gate.beams();i++){
            double b=i*Math.TAU/gate.beams()+s*.085;
            ox=39*cos(b);oz=39*sin(b);a=b-s*.25;
            opacity=fade*smooth((s-3-i*.105)/.5);
            ring(6,48,.22,SUN);ring(5.35,48,.11,GOLD);
            ring(4.8,3,.16,SKY);a+=PI;ring(4.8,3,.16,SKY);
            ring(1.65,24,.23,SUN);
            double k=s-11.1-i*1.56/gate.beams();
            if(k>0&&k<1.8){
                double r=sin(PI*k/1.8);
                beam(ox,oz,r*.42,-49,0xfaffffdf);beam(ox,oz,r*1.3,-49,0x48ffb323);
            }
        }
        ox=oz=0;h=-.2;a=s*.5;opacity=fade;
        ring(3.5,8,.38,SKY);ring(2.5,32,.29,SUN);
        double bloom=smooth((s-13)/.55);
        double r=HeavenGate.radius(s);
        if(s>13){
            // Top edge meets the highest ring, including its outermost 61-block ticks.
            h=-.2+2.2*bloom;
            beam(0,0,r*.72,-49,0xdeffffec);
            beam(0,0,r*.92,-49,0xb0fff2ac);
            beam(0,0,r,-49,0xfaffcc58);
            beam(0,0,r*1.025,-49,0x35ffb725);
            for(int i=0;i<24;i++){
                double b=TAU*i/24+s*.34;
                beam(r*1.003*cos(b),r*1.003*sin(b),r*.004,-49,0xc0fff8b8);
            }
        }else if(s<=13){
            beam(0,0,r,-49,0xfaffffdf);beam(0,0,r*1.6,-49,0x56ffcc44);beam(0,0,r*2,-49,0x25ffb725);
        }
        buf.endBatch(type);
        p.popPose();
        v = null;
        m = null;
    }
}
