package com.hkin.programmable_staff.client.renderer;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.hkin.programmable_staff.network.ScarletBloomPayload;
import com.hkin.programmable_staff.spell.ScarletWastes;
import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import static com.hkin.programmable_staff.client.renderer.RoseMesh.blend;
import static com.hkin.programmable_staff.client.renderer.RoseMesh.smooth;
import static java.lang.Math.*;

/** Camera-centred, world-oriented sky. Drawn at the far plane, with depth writes off. */
final class ScarletSky {
    private static final int SEGMENTS = 56;
    private static final double[] ELEVATION = {-PI/2, -.4, -.07, .015, .12, .28, .57, 1, PI/2};
    private static final int[] TONES = {
            0x30001a, 0x490015, 0x730013, 0xa00619, 0x710014, 0x3a000e, 0x22000d, 0x150008, 0x0c0006
    };

    static double strength(ScarletBloomPayload bloom, Camera camera, double time) {
        if (camera.getFluidInCamera() != FogType.NONE) return 0;
        Vec3 offset = bloom.base().add(0,ScarletWastes.HEIGHT,0).subtract(camera.getPosition());
        var forward = camera.getLookVector();
        double cos = offset.dot(new Vec3(forward)) / max(1,offset.length());
        double near = smooth((340-offset.length())/150);
        double facing = smooth((cos+.55)/.92);
        double distance = smooth((ScarletWastes.RANGE-24-ScarletWastes.distance(camera.getPosition(),bloom.base()))/145);
        double fade = smooth((ScarletWastes.DURATION/20. - time)/(ScarletWastes.FADE/20.));
        double charge = smooth(time/(ScarletWastes.CHARGE/20.));
        return distance * fade * (.59*near + (1-.59*near)*facing) * (.73*smooth(time/2.8)+.27*charge);
    }

    static void render(VertexConsumer out, Matrix4f matrix, double time, double weight) {
        // The fully formed sky is opaque over the distant backdrop, including shader-pack clouds.
        double opacity = smooth(weight*1.88);
        double opening = time - ScarletWastes.CHARGE/20.;
        double dark = smooth((opening+.98)/.79)*(1-smooth((opening+.035)/.16));
        double flash = smooth(opening/.19)*(1-smooth((opening-.20)/1.3));
        int[] bands = new int[TONES.length];
        for (int i=0; i<TONES.length; i++) {
            int color = blend(TONES[i],0x060006,dark*.86);
            bands[i] = rgba(blend(color,0xef0820,flash*.57),opacity);
        }
        for (int i=0; i<SEGMENTS; i++) {
            double a = 2*PI*i/SEGMENTS;
            double b = 2*PI*(i+1)/SEGMENTS;
            for (int k=1; k<ELEVATION.length; k++) {
                int low = bands[k-1];
                int high = bands[k];
                point(out,matrix,a,ELEVATION[k-1],low);
                point(out,matrix,b,ELEVATION[k-1],low);
                point(out,matrix,b,ELEVATION[k],high);
                point(out,matrix,a,ELEVATION[k],high);
            }
        }

        weight *= 1-dark;
        // Sparse embers remain visible above the rain even at minimum particle settings.
        for (int i=0; i<312; i++) {
            double a = i*2.39996323;
            double e = .08 + 1.4*(i+.5)/312;
            double pulse = .56 + .44*cos(1.8*time+i*9.32);
            double r = (.0028+.0019*pulse)*(i%11 == 0 ? 2.4 : 1);
            int c = rgba(0xff373b,weight*(.28+.58*pulse));
            double side = r*.52/cos(e);
            point(out,matrix,a-side,e,c);
            point(out,matrix,a,e+r,0xff1c2f);
            point(out,matrix,a+side,e,c);
            point(out,matrix,a,e-r,0xff1c2f);
        }

        // Folds in the red sky drift much more slowly than the flower.
        for (int row=0; row<13; row++) {
            double start = row*2.4-time*(.009+.002*(row%4));
            double width = 1.05 + .62*cos(row*5.7);
            double height = .08 + .049*row;
            double phase = row*3.94 + .04*time;
            int red = blend(0x85000e,0xff1727,.66+.32*sin(row*2.3));
            for (int j=0; j<20; j++) {
                double u = j/20., v = (j+1)/20.;
                double a = start+u*width, b = start+v*width;
                double ya = height+.057*sin(4*a+phase)+.011*sin(14*a+phase);
                double yb = height+.057*sin(4*b+phase)+.011*sin(14*b+phase);
                double wa = sin(PI*u), wb = sin(PI*v);
                int ca = rgba(red,.24*weight*wa);
                int cb = rgba(red,.24*weight*wb);
                point(out,matrix,a,ya,ca);
                point(out,matrix,b,yb,cb);
                point(out,matrix,b,yb+wb*.083,red);
                point(out,matrix,a,ya+wa*.083,red);
                point(out,matrix,a,ya,ca);
                point(out,matrix,b,yb,cb);
                point(out,matrix,b,yb-wb*.006,red);
                point(out,matrix,a,ya-wa*.006,red);
            }
        }
    }

    static int rgba(int rgb, double alpha) {
        return (rgb & 0xffffff) | (int)(255*Math.clamp(alpha,0,1)) << 24;
    }

    private static void point(VertexConsumer out, Matrix4f matrix, double angle, double elevation, int color) {
        double r = 64*cos(elevation);
        out.addVertex(matrix,(float)(r*cos(angle)),(float)(64*sin(elevation)),(float)(r*sin(angle))).setColor(color);
    }
}
