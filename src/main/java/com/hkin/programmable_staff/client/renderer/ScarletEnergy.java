package com.hkin.programmable_staff.client.renderer;

import com.hkin.programmable_staff.spell.ScarletWastes;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import org.joml.Matrix4f;

import static com.hkin.programmable_staff.client.renderer.RoseMesh.smooth;
import static com.hkin.programmable_staff.client.renderer.ScarletSky.rgba;
import static java.lang.Math.*;

/** Light emitted by the seed, the inward spirals and the opening pulse. All use the server clock. */
final class ScarletEnergy {
    private static final double[] FALLOFF = {.18,.48,1};
    private static final double CHARGE = ScarletWastes.CHARGE / 20.;

    static void emit(VertexConsumer out, Matrix4f world, Camera camera, float yaw, double time) {
        double charge = smooth(time/CHARGE);
        double open = time-CHARGE;
        double burst = smooth((open+.03)/.15)*(1-smooth((open-.16)/1.46));
        double gather = smooth(time/.95)*(1-smooth((open+.68)/.60));
        double beat = .5+.5*cos(time*2.7);
        Matrix4f center = new Matrix4f(world).translate(0,(float)(ScarletWastes.HEIGHT+sin(time*.35)),0);
        Matrix4f face = new Matrix4f(center).rotate(camera.rotation());
        if (gather > 0 || burst > 0) {
            double r = (2+19*charge)*(1+.09*beat-.91*smooth((open+.85)/.69));
            double energy = gather+burst;
            halo(out,face,4*r + 311*burst,1.08*energy,0xff0011);
            halo(out,face,1.32*r + 131*burst,1.1*energy,0xff3331);
            halo(out,face,.72*r + 55*burst,energy,0xff826e);
            flare(out,face,(4*r+261*burst),(1.8*r+114*burst),energy);
            if (gather > 0) {
                center.rotateY((float)(yaw+ScarletBloomRenderer.rotation(time)));
                strands(out,center,time,charge,gather);
                sparks(out,center,time,gather);
            }
        }
        if (open > 0 && open < 2.6) {
            center.rotateY((float)(yaw+ScarletBloomRenderer.rotation(time)));
            if (open < 1.8) {
                pulse(out,center,open/1.8,252,-44);
                rays(out,center,open);
            }
            if (open > .32) pulse(out,center,(open-.32)/2.28,222,35);
        }
    }

    private static void halo(VertexConsumer out, Matrix4f plane, double r, double power, int color) {
        double inner = 0;
        int c = rgba(color,power);
        for (double edge : FALLOFF) {
            int d = rgba(color,power*pow(1-edge,3));
            for (int i=0; i<28; i++) {
                double a = PI*i/14, b = PI*(i+1)/14;
                point(out,plane,r*inner*cos(a),r*inner*sin(a),0,c);
                point(out,plane,r*inner*cos(b),r*inner*sin(b),0,c);
                point(out,plane,r*edge*cos(b),r*edge*sin(b),0,d);
                point(out,plane,r*edge*cos(a),r*edge*sin(a),0,d);
            }
            c = d;
            inner = edge;
        }
    }

    private static void flare(VertexConsumer out, Matrix4f plane, double x, double y, double power) {
        for (int i=0; i<4; i++) {
            double a = i*PI/2;
            double r = i%2==0 ? x : y;
            int c = rgba(0xff5145,power);
            point(out,plane,0,0,0,c);
            point(out,plane,-sin(a)*r*.032,cos(a)*r*.032,0,0xff0010);
            point(out,plane,cos(a)*r,sin(a)*r,0,0xff0010);
            point(out,plane,sin(a)*r*.032,-cos(a)*r*.032,0,0xff0010);
        }
    }

    private static void strands(VertexConsumer out, Matrix4f center, double time, double charge, double gather) {
        for (int i=0; i<14; i++) {
            double phase = i*PI/7;
            double lift = i%2==0 ? 58 : -87;
            double width = i%2==0 ? 1.8 : 3.1;
            double radius = (108+57*sin(1.43*i))*(1.25-.77*charge)*(.42+.58*gather);
            for (int j=0; j<32; j++) {
                double u = j/32., v = (j+1)/32.;
                double a = phase + u*2.6, b = phase + v*2.6;
                double x = u*radius*cos(a), z = u*radius*sin(a);
                double xx = v*radius*cos(b), zz = v*radius*sin(b);
                double y = lift*u*u + 9*sin(6*u+i)*u;
                double yy = lift*v*v + 9*sin(6*v+i)*v;
                double stream = (.82+.18*sin(time*1.8+i))*(.4+.6*pow(.5+.5*sin(u*18+i),4));
                int c = rgba(0xff1523,stream*(1-u)*gather);
                int d = rgba(0xff3c38,stream*(1-v)*gather);
                point(out,center,x,y,z,c);
                point(out,center,xx,yy,zz,d);
                point(out,center,xx,yy+width,zz,0xff0014);
                point(out,center,x,y+width,z,0xff0014);
                point(out,center,x,y,z,c);
                point(out,center,xx,yy,zz,d);
                point(out,center,xx+width*cos(b),yy,zz+width*sin(b),0xff0014);
                point(out,center,x+width*cos(a),y,z+width*sin(a),0xff0014);
            }
        }
    }

    private static void sparks(VertexConsumer out, Matrix4f center, double time, double gather) {
        for (int i=0; i<225; i++) {
            double u = i*.618034 - time*(.28+.09*cos(i));
            u -= floor(u);
            double a = i*3.51;
            double r = 169*u;
            double x = r*cos(a), z = r*sin(a);
            double y = u*(109*sin(i*44.2)-14);
            double w = 1.24+.54*cos(i*1.43);
            int c = rgba(0xff3939,gather*sin(PI*u));
            point(out,center,x-w,y,z,c);
            point(out,center,x,y+w,z+w,c);
            point(out,center,x+w,y,z,c);
            point(out,center,x*1.07,y*1.07-w,z*1.07-w,0xff0021);
        }
    }

    // A bright leading edge outruns the opening petals. Two sloping sheets keep it visible from below.
    private static void pulse(VertexConsumer out, Matrix4f center, double u, double radius, double lift) {
        double r = radius*(1-pow(1-u,2.4));
        double power = smooth(u*11)*(1-smooth((u-.25)/.75));
        int rim = rgba(0xff5948,power);
        int flare = rgba(0xff001b,.74*power);
        for (int i=0; i<84; i++) {
            double a = i*PI/42, b = (i+1)*PI/42;
            double y = lift*u + 9*sin(a*7)*u, yy = lift*u + 9*sin(b*7)*u;
            point(out,center,r*cos(a),y,r*sin(a),rim);
            point(out,center,r*cos(b),yy,r*sin(b),rim);
            point(out,center,.982*r*cos(b),yy+1,.982*r*sin(b),flare);
            point(out,center,.982*r*cos(a),y+1,.982*r*sin(a),flare);
            point(out,center,.982*r*cos(a),y+1,.982*r*sin(a),flare);
            point(out,center,.982*r*cos(b),yy+1,.982*r*sin(b),flare);
            point(out,center,.78*r*cos(b),yy+7,.78*r*sin(b),0xff0012);
            point(out,center,.78*r*cos(a),y+7,.78*r*sin(a),0xff0012);
        }
    }

    // Thin, tapering rays leave the bud along fixed world directions, then break up.
    private static void rays(VertexConsumer out, Matrix4f center, double open) {
        for (int i=0; i<148; i++) {
            double u = (open-.16*(.5+.5*sin(i*9.71)))/(1.32+.48*cos(i*4.1));
            if (u <= 0 || u >= 1) continue;
            double a = i*2.39996323;
            double c = cos(a), s = sin(a);
            double head = (202+56*sin(2.67*i))*(1-pow(1-u,2.8));
            double tail = head*(.12+.88*smooth(u*1.54));
            double y = (.15+.38*cos(i*9.32))*sin(i*2.122);
            double w = (1.88+1.5*sin(i*1.48))*sin(PI*u);
            double power = smooth(u*7)*(1-smooth((u-.17)/.83));
            int ink = rgba(0xff2430,power);
            int tip = rgba(0xff7160,power);
            point(out,center,tail*c,tail*y,tail*s,0xff0011);
            point(out,center,head*c-w*s,head*y+w,head*s+w*c,ink);
            point(out,center,(head+2*w)*c,head*y,(head+2*w)*s,tip);
            point(out,center,head*c+w*s,head*y-w,head*s-w*c,ink);
        }
    }

    private static void point(VertexConsumer out, Matrix4f pose, double x, double y, double z, int color) {
        out.addVertex(pose,(float)x,(float)y,(float)z).setColor(color);
    }
}
