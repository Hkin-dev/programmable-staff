package com.hkin.programmable_staff.client.renderer;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static java.lang.Math.*;

/** Two tessellated shells. Each polygon is a rigid, individually tumbling shard.
 * Coordinates are metres relative to the contact point, X pointing at the sun. */
final class StellarFragments {
    private StellarFragments() {}

    interface Sink {
        void vertex(float x,float y,float z,float u,float v,float edge,float hot,float seed,float light);
    }

    private record Piece(Vector3f origin, Vector3f blast, Vector3f axis, Vector3f[] points,
                         float day, float seed, float speed, float arrival, float scale) {}

    private static final Piece[] PIECES = fracture();

    private static Piece[] fracture() {
        var rng = new Random(0x517a41);
        List<Piece> parts = new ArrayList<>();
        shell(parts,rng,16,108,true);
        shell(parts,rng,24,243,false);
        return parts.toArray(Piece[]::new);
    }

    // Project a spherical Voronoi face into its tangent plane, clip it by the
    // bisectors of all neighbouring seeds and project the shared edges back.
    private static void shell(List<Piece> parts, Random rng, int radius, int count, boolean sun) {
        var seeds = new Vector3f[count];
        for (int i=0;i<count;i++) {
            double z = (2.*i+1.)/count-1., r = sqrt(1.-z*z), phi = i*2.39996323;
            float jitter = 1.78f/(float)sqrt(count);
            seeds[i] = new Vector3f((float)(r*cos(phi)),(float)(r*sin(phi)),(float)z)
                    .add(jitter*(rng.nextFloat()-.5f),jitter*(rng.nextFloat()-.5f),jitter*(rng.nextFloat()-.5f)).normalize();
        }
        for (Vector3f n : seeds) {
            var a = new Vector3f(n).cross(0,abs(n.y)<.9 ? 1 : 0,abs(n.y)<.9 ? 0 : 1).normalize();
            var b = new Vector3f(n).cross(a);
            var face = List.of(new Vector3f(n).add(a).add(b),new Vector3f(n).sub(a).add(b),
                    new Vector3f(n).sub(a).sub(b),new Vector3f(n).add(a).sub(b));
            for (Vector3f other : seeds) {
                if (other==n || other.dot(n)<.55f) continue;
                var normal = new Vector3f(n).sub(other);
                var kept = new ArrayList<Vector3f>(face.size()+1);
                Vector3f prev = face.getLast();
                float from = prev.dot(normal);
                for (var point : face) {
                    float to = point.dot(normal);
                    if ((to<0)!=(from<0)) kept.add(new Vector3f(prev).lerp(point,from/(from-to)));
                    if (to>=0) kept.add(point);
                    prev = point;
                    from = to;
                }
                face = kept;
            }
            Vector3f local = new Vector3f(n).mul(radius-1.45f);
            Vector3f[] vertices = new Vector3f[2+face.size()];
            vertices[0] = new Vector3f(n).mul(1.45f);
            vertices[1] = new Vector3f(n).mul(-1.5f-2.8f*rng.nextFloat());
            for (int i=0;i<face.size();++i)
                vertices[2+i] = face.get(i).normalize(radius).sub(local);
            Vector3f origin = new Vector3f(local).add(sun ? radius : -radius,0,0);
            Vector3f axis = randomAxis(rng);
            float seed = rng.nextFloat();
            var far = new Vector3f(origin).fma(5.f+19.f*seed,n)
                    .fma(5.f+11.f*rng.nextFloat(),randomAxis(rng));
            far.y *= 1.24f;
            far.z *= .87f;
            if (far.length()>66.f) far.normalize(66.f);
            if (far.length()<19.f) far.normalize(19.f);
            parts.add(new Piece(origin,far,axis,vertices,sun?1:0,seed,.046f+.205f*rng.nextFloat(),
                    97.f+89.f*seed+68.f*rng.nextFloat(),.27f+.59f*rng.nextFloat()));
        }
    }

    private static Vector3f randomAxis(Random rng) {
        return new Vector3f(rng.nextFloat()-.5f,rng.nextFloat()-.5f,rng.nextFloat()-.5f).normalize();
    }

    private static float ease(float t) {
        t = clamp(t,0,1);
        return t*t*(3-2*t);
    }

    static void draw(Sink sink,Vector3f center,Vector3f axis,float age) {
        if (age>=255 || age<0) return;
        Vector3f pole = new Vector3f(axis).cross(0,abs(axis.y)<.9?1:0,abs(axis.y)<.9?0:1).normalize();
        Vector3f up = new Vector3f(pole).cross(axis);
        Quaternionf spin = new Quaternionf();
        Vector3f point = new Vector3f(), local = new Vector3f(), at = new Vector3f();
        var buffer = new Vector3f[20];
        for (int i=0;i<buffer.length;i++) buffer[i] = new Vector3f();
        float distanceFade = 1.f-ease((center.length()-260)/110);
        for (var p : PIECES) {
            if (age>=p.arrival) continue;
            float flight = max(0.f,age-1.65f*p.seed);
            float launch = (float)(1.-exp(-flight*(.041+.044*p.seed)));
            float inward = ease((age-46.f)/(p.arrival-46.f));
            float size = distanceFade*(1.f+launch*(p.scale-1.f))*(1.f-ease((age-p.arrival+19.f)/19.f));
            if (size<.025f) continue;
            point.set(p.origin).lerp(p.blast,launch);
            float orbit = -launch*(age*.009f+inward*inward*3.3f+inward*1.7f);
            point.rotateZ(orbit);
            point.z *= 1.f-.55f*inward;
            point.mul(1.f-.86f*inward*inward);
            at.set(center).fma(point.x,axis).fma(point.y,up).fma(point.z,pole);
            if (at.lengthSquared()<3.f) continue;
            spin.rotationAxis(flight*p.speed,p.axis);
            int count = p.points.length;
            for (int i=0;i<count;i++) {
                spin.transform(p.points[i],local).mul(size);
                buffer[i].set(at).fma(local.x,axis).fma(local.y,up).fma(local.z,pole);
            }
            for (int i=2;i<count;i++) {
                int next = i==count-1 ? 2 : i+1;
                vertex(sink,p,buffer,0,1,1);
                vertex(sink,p,buffer,i,0,1);
                vertex(sink,p,buffer,next,0,1);
                float light = .12f+.53f*((i*7)%13)/12.f;
                vertex(sink,p,buffer,1,1,light);
                vertex(sink,p,buffer,next,0,light);
                vertex(sink,p,buffer,i,0,light);
            }
        }
    }

    private static void vertex(Sink sink,Piece p,Vector3f[] transformed,int i,float edge,float light) {
        Vector3f v = transformed[i], local = p.points[i];
        sink.vertex(v.x,v.y,v.z,local.x+.72f*local.z,local.y-.57f*local.z,edge,p.day,p.seed,light);
    }
}
