package com.hkin.programmable_staff.client.particle;

import java.util.ArrayList;
import java.util.List;

/** Unit-independent geometry shared by the particle and the offline regression test. */
public final class SpellCircleGeometry {
    public static final int LIFETIME = 11;
    public static final List<Point> POINTS = create(false);
    public static final List<Point> REDUCED = create(true);
    private static final int CYAN = 0x60EAFF, GOLD = 0xFFD570;

    public record Point(float x, float y, float depth, float size, float spin, int color, boolean accent) { }

    private SpellCircleGeometry() { }

    private static List<Point> create(boolean reduced) {
        List<Point> points = new ArrayList<>();
        // A hollow diamond with four moving tips. Leave the sight line clear.
        ring(points, reduced ? 24 : 48, .48F, 0, .041F, .045F, CYAN);
        for (int i = 0; i < 4; i++) {
            double a = Math.PI * i / 2;
            double x = Math.cos(a), y = Math.sin(a);
            line(points, x * .40, y * .40, -y * .40, x * .40,
                    reduced ? 4 : 9, .045F, .036F, -.055F, GOLD);
            points.add(new Point((float)x * .53F, (float)y * .53F, 0, .063F, -.055F, CYAN, true));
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
        float scale = .65F + .35F * open + .12F * t / LIFETIME;
        double angle = t * point.spin();
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        out[0] = (point.x() * c - point.y() * s) * scale;
        out[1] = (point.x() * s + point.y() * c) * scale;
        out[2] = point.depth() + t * .018F;
        out[3] = point.size() * (.7F + .3F * open);
        float fade = Math.clamp((LIFETIME - t) / 8, 0, 1);
        out[4] = (point.accent() ? .95F : .70F) * fade * Math.clamp(t + .35F, 0, 1);
    }
}
