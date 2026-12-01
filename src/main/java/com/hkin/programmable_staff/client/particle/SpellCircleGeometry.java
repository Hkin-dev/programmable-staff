package com.hkin.programmable_staff.client.particle;

import java.util.ArrayList;
import java.util.List;

/** Unit-independent geometry shared by the particle and the offline regression test. */
public final class SpellCircleGeometry {
    public static final int LIFETIME = 16;
    public static final List<Point> POINTS = create();
    private static final int CYAN = 0x60EAFF, VIOLET = 0xBC7BFF;

    public record Point(float x, float y, float depth, float size, float spin, int color, boolean flash) { }

    private SpellCircleGeometry() { }

    private static List<Point> create() {
        List<Point> points = new ArrayList<>();
        ring(points, 72, .67F, 0, .032F, .055F, CYAN);
        ring(points, 48, .43F, .10F, .027F, -.085F, VIOLET);
        for (int triangle = 0; triangle < 2; triangle++) {
            for (int side = 0; side < 3; side++) {
                double a = Math.PI / 2 + triangle * Math.PI / 3 + side * Math.PI * 2 / 3;
                double b = a + Math.PI * 2 / 3;
                line(points, .54 * Math.cos(a), .54 * Math.sin(a),
                        .54 * Math.cos(b), .54 * Math.sin(b), 10, .035F, .022F, .055F, VIOLET);
            }
        }
        for (int node = 0; node < 6; node++) {
            double angle = Math.PI * 2 * node / 6;
            line(points, .59 * Math.cos(angle), .59 * Math.sin(angle),
                    .69 * Math.cos(angle), .69 * Math.sin(angle), 4, 0, .025F, .055F, CYAN);
        }
        return List.copyOf(points);
    }

    private static void ring(List<Point> points, int count, float radius, float depth,
                             float size, float spin, int color) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            points.add(new Point((float) Math.cos(a) * radius, (float) Math.sin(a) * radius,
                    depth, size, spin, color, false));
        }
    }

    private static void line(List<Point> points, double ax, double ay, double bx, double by,
                             int count, float depth, float size, float spin, int color) {
        for (int i = 0; i < count; i++) {
            double t = (double) i / count;
            points.add(new Point((float) (ax + (bx - ax) * t), (float) (ay + (by - ay) * t),
                    depth, size, spin, color, false));
        }
    }

    /** Writes x, y, depth, billboard half-size, alpha into a reusable array. */
    public static void sample(Point point, float age, float[] out) {
        float t = Math.clamp(age, 0, LIFETIME);
        float open = Math.clamp(t / 3.0F, 0, 1);
        open = 1 - (1 - open) * (1 - open) * (1 - open);
        float scale = .25F + .75F * open + .05F * t / LIFETIME;
        double angle = t * point.spin();
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        out[0] = (point.x() * c - point.y() * s) * scale;
        out[1] = (point.x() * s + point.y() * c) * scale;
        out[2] = point.depth() + t * .004F;
        out[3] = point.size() * (.7F + .3F * open);
        float fade = Math.clamp((LIFETIME - t) / 10, 0, 1);
        out[4] = point.flash() ? .8F * Math.clamp(1 - t / 3, 0, 1)
                : .82F * fade * Math.clamp((t + .5F) / 2, 0, 1);
    }
}
