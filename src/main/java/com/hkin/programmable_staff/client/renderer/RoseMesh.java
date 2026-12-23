package com.hkin.programmable_staff.client.renderer;

import static java.lang.Math.*;

/** The same folded surfaces seen from either side. Local +Y is the axis of the bloom. */
final class RoseMesh {
    static final int COUNT = 27;
    private static final int BRACTS = 19;
    private static final double[] U = {-1,-.974,-.83,-.6,-.4,-.18,0,.22,.46,.67,.84,.974,1};
    private static final double[] V = {0,.19,.4,.61,.76,.818,.838,.842,.856,.91,.963,.987,1};
    static final RoseMesh FULL = new RoseMesh(U, V);
    static final RoseMesh FAR = new RoseMesh(new double[]{-1,-.94,-.6,-.18,0,.46,.67,.94,1},
            new double[]{0,.4,.61,.76,.818,.838,.856,.91,.963,1});
    final int width, height;
    final Petal[] petals = new Petal[COUNT + BRACTS];

    static final class Petal {
        final float[] x, y, z, budX, budY, budZ;
        final int[] colors;
        final byte[] seam;
        final double angle, layer;

        Petal(int count, int index) {
            x = new float[count];
            y = new float[count];
            z = new float[count];
            budX = new float[count];
            budY = new float[count];
            budZ = new float[count];
            colors = new int[count];
            seam = new byte[count];
            int ring = index < 4 ? 0 : index < 9 ? 1 : index < 14 ? 2 : index < 20 ? 3 : 4;
            int sides = ring == 0 ? 4 : ring <= 2 ? 5 : ring == 3 ? 6 : 7;
            angle = 2*PI*index/sides + ring*.66 + .065*sin(index*2.33);
            layer = min(1, .085 + .223*ring + .022*sin(index*1.59));
        }
    }

    private RoseMesh(double[] across, double[] along) {
        width = across.length-1;
        height = along.length-1;
        for (int i=0; i<petals.length; i++) {
            Petal p = petals[i] = new Petal(across.length*along.length, i);
            for (int row=0; row<=height; row++) {
                for (int col=0; col<=width; col++) {
                    int k = row*across.length + col;
                    double u = across[col], v = along[row];
                    if (i < COUNT) facet(p, k, u, v);
                    else bract(p, k, i-COUNT, u, v);
                }
            }
        }
    }

    private static void facet(Petal p, int k, double u, double v) {
        double f = p.layer;
        double radius = 2 + 64*f;
        double span = 1.56 - .83*f;
        double sweep = (1.68-.74*f)*(v-1);
        double a = p.angle + u*span*(.72+.28*v) + sweep;
        double crest = 1 - .27*abs(u+.18) - .24*u*u - .16*u + .03*max(0,1-abs(u-.46)*6);
        double flare = pow(v,3.8);
        double r = radius * (.015 + .61*sin(v*1.57)+.375*flare) * crest;
        double ridge = (1-abs(u+.18))*v;
        double depth = -14 + 13*(1-f) + (28 + 2*f)*sin(v*1.65)
                + 8*ridge - 8*u*v - 3*f*flare - 6*pow(1-v,2);
        depth += smooth((f-.58)*2.6)*(2*u*u*v - 14*sin(PI*v) - 11*flare + 1.5*cos(3*p.angle)*v);
        depth += (2.7+.9*f)*(smooth((v-.76)/.19)-2*smooth((v-.90)/.1))*(1-.5*u*u);
        p.x[k] = (float)(r*cos(a));
        p.y[k] = (float)depth;
        p.z[k] = (float)(r*sin(a));

        double bulb = (3 + 11*f) * sin(PI*v*.98) * (1-.24*u*u);
        // Unfold radially so the unfurling does not add its own apparent spin.
        p.budX[k] = (float)(bulb*cos(a));
        p.budY[k] = (float)(-13+v*(44-16*abs(u+.18)-2*f));
        p.budZ[k] = (float)(bulb*sin(a));

        double edge = abs(u);
        double light = .03 + .76*v - .22*edge - .18*u - .14*abs(u+.18)
                + .07*cos(p.angle+u) - .23*(1-f);
        light += .25*max(0,1-abs(u+.18)*7)*v;
        int color = blend(0x1e0009,0x94000f,smooth(light*1.63));
        color = blend(color,0xf90014,smooth((light-.47)*2.35));
        // A narrow light seam and a dark bevel, cut into the mesh, never camera-facing outlines.
        if (v >= .838 && v <= .842) {
            double thread = smooth((.92-abs(u+.12))*2.1);
            color = blend(color,0xff2532,thread*.56);
            p.seam[k] = (byte)(thread*100);
        }
        if (v == .963 || v == .987 || v == .818) color = blend(color,0x39000c,.49);
        if (v == 1 || edge == 1) color = blend(0xff1020,0xff5b53, (.4+.6*ridge)*v);
        p.colors[k] = color | 0xff000000;
    }

    // Three interlocking whorls along the underside. The outer bracts flare beneath the guard petals.
    private static void bract(Petal p, int k, int index, double u, double v) {
        int tier = index < 5 ? 0 : index < 11 ? 1 : 2;
        int sides = tier == 0 ? 5 : tier == 1 ? 6 : 8;
        double reach = tier == 0 ? 13 : tier == 1 ? 20 : 36;
        double base = tier == 0 ? 0 : tier == 1 ? 5.5 : 9;
        double length = reach*(1+.16*sin(index*4.1));
        double contour = 1-.37*abs(u+.18)-.13*u-.28*u*u;
        double arc = 4*v*(1-v);
        double offset = 2*PI*index/sides+.62*tier+.067*sin(1.44*index);
        double angle = offset+u*5.07/sides*(.98-.27*v)+(.84+.09*tier)*(v-1);
        double r = base+length*contour*(.47*v+.53*v*v);
        double ridge = 1-abs(u+.18);
        double depth = -20.5 + 2.35*tier + (3+6.7*tier)*v
                - (3.1+1.15*tier)*arc*ridge + (1.4+1.32*tier)*u*v - 3.2*ridge*pow(v,4) + 1.36*sin(index*2.5)*v;
        if (tier == 0) depth += 1.8*(1-v)-2.4*arc*ridge;
        p.x[k] = (float)(r*cos(angle));
        p.y[k] = (float)depth;
        p.z[k] = (float)(r*sin(angle));
        double bud = base+(.5*length+5)*v*contour*(1-.48*v*v);
        p.budX[k] = (float)(bud*cos(angle));
        p.budY[k] = (float)(-20+(6+9*tier)*v-3*arc*ridge);
        p.budZ[k] = (float)(bud*sin(angle));
        double light = .06 + .54*v + .24*u + .27*ridge*arc + .08*cos(offset);
        int color = blend(0x1a0006,0x86000b,smooth(light*1.51));
        color = blend(color,0xf60013,smooth((light-.51)*2.26));
        if (abs(u+.18)<.26 && u != -.18) color = blend(color,0x380009,(1-v)*.55);
        if (u == -.18) color = blend(color,0xff2731,arc*.76);
        if (v >= .838 && v <= .842) {
            double lightLine = smooth(1.25-abs(u+.18)*1.6);
            p.seam[k] = (byte)(lightLine*100);
            color = blend(color,0xff1623,lightLine*.72);
        }
        if (v == .963 || v == .987) color = blend(color,0x3c000a,.54);
        if (v == 1 || u == 1 || u == -1) color = blend(0xcf0015,0xff5148,smooth((.3+ridge)*v*1.62));
        if (tier == 0 && v < .6) {
            double glow = smooth(1-v/.6);
            color = blend(color,0xdc0019,glow*.84);
            p.seam[k] = (byte)(glow*55);
        }
        p.colors[k] = 0xff000000 | color;
    }

    static double smooth(double x) {
        x = Math.clamp(x, 0, 1);
        return x*x*(3-2*x);
    }

    static int blend(int a, int b, double t) {
        int r = (int)((a >> 16 & 255)*(1-t) + (b >> 16 & 255)*t);
        int g = (int)((a >> 8 & 255)*(1-t) + (b >> 8 & 255)*t);
        int blue = (int)((a & 255)*(1-t) + (b & 255)*t);
        return r << 16 | g << 8 | blue;
    }
}
