package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.shapeshift.PartGeometry;
import com.jayptucker.heroesevolved.shapeshift.PartKind;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;

/**
 * What each kind of part looks like where it goes, as boxes, in the limb's own space: x the way they face, y up, z to the side, in model
 * pixels from the middle of the limb. A bit too big, in the animal's own coat, and joined on with a dark seam. {@link PartLayer} puts
 * them on a body and {@code PartArt} anywhere else.
 */
public final class PartModel {
    /** What a box is made of: a plain colour; the creature's own coat, darker or lighter; something you can see through; something lit. */
    public enum Matter { PLAIN, COAT, JELLY, LIT }
    /** A box: its middle, half its size, and which way its three sides point (nine numbers, or null for straight). */
    public interface Sink { void box(float x, float y, float z, float a, float b, float c, float[] turn, float[] colour, Matter of); }

    public static final float[] CLAY = c(0xd98f73), SEAM = c(0x5a2f2a), HORN = c(0xe7d9a0), BONE = c(0xece5d2), INKY = c(0x1a1512), PINK = c(0xe0a090), VINE = c(0x6f8f4a), HOOF = c(0x2a2522), RIM = c(0x8a7a4a), BELLY = c(0xd8c98a), IVORY = c(0xf2e6c8), IRON = c(0x5b5550);
    private PartModel() {}

    static float[] c(int v) { return new float[] {(v >> 16 & 255) / 255F, (v >> 8 & 255) / 255F, (v & 255) / 255F}; }
    public static float[] by(float[] c, float k) { return new float[] {Math.min(1, c[0] * k), Math.min(1, c[1] * k), Math.min(1, c[2] * k)}; }
    public static float[] mix(float[] a, float[] b, float k) { return new float[] {Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])}; }
    /** The coat, this much darker or lighter. */
    private static float[] k(float v) { return new float[] {v, v, v}; }
    private static float hash(int i, int s) { return GrowthModel.hash(i, s); }
    static float[] rotZ(float a) { float s = Mth.sin(a), k = Mth.cos(a); return new float[] {k, s, 0, -s, k, 0, 0, 0, 1}; }
    static float[] rotX(float a) { float s = Mth.sin(a), k = Mth.cos(a); return new float[] {1, 0, 0, 0, k, s, 0, -s, k}; }
    static float[] rotY(float a) { float s = Mth.sin(a), k = Mth.cos(a); return new float[] {k, 0, -s, 0, 1, 0, s, 0, k}; }
    private static float[] mul(float[] a, float[] b) { float[] r = new float[9]; for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) r[i * 3 + j] = b[i * 3] * a[j] + b[i * 3 + 1] * a[3 + j] + b[i * 3 + 2] * a[6 + j]; return r; }
    /** Its long side along (x, y, z). */
    static float[] along(float x, float y, float z) {
        float l = Math.max(1e-4F, Mth.sqrt(x * x + y * y + z * z)), f = Mth.sqrt(x * x + z * z);
        x /= l; y /= l; z /= l; f /= l;
        if (f < 1e-4F) return rotZ(Mth.HALF_PI);
        float sx = -z / f, sz = x / f;
        return new float[] {x, y, z, y * sz * -1, f, y * sx, sx, 0, sz};
    }

    /** A ring of small plates rolling down the limb, {@code n} of the way: clay, and dark underneath. It's grown out behind them. */
    public static void plates(Sink to, float n, float y0, float y1, float w, float d) {
        if (n <= 0 || n >= 1) return;
        for (int j = 0; j < 3; j++) {
            float u = Mth.clamp(n * 1.35F - j * .12F, 0, 1), y = Mth.lerp(u, y0, y1), s = Mth.sin(u * Mth.PI);
            if (u <= 0 || u >= 1) continue;
            for (int i = 0; i < 9; i++) {
                float g = i / 9F * Mth.TWO_PI + j * .35F, o = 1 + .35F * s;
                to.box(Mth.cos(g) * w * o, y, Mth.sin(g) * d * o, .28F, 1.15F, .95F, mul(rotY(-g), rotZ(.5F * s)), j == 0 ? CLAY : mix(CLAY, SEAM, .3F * j), Matter.PLAIN);
            }
        }
    }

    // ---- Arms
    public static void arm(Sink to, PartKind kind, EntityType<?> who, float a, float clock) {
        if (a < .05F) return;
        to.box(0, 1.7F, 0, 2.5F, .45F, 2.5F, null, SEAM, Matter.PLAIN);
        switch (kind) {
            case CLUB -> {
                to.box(0, 1 - 4.6F * a, 0, 2 + .7F * a, 5 * a, 2 + .8F * a, null, k(1), Matter.COAT);
                to.box(.3F, -10.2F * a, 0, 2.3F + 1.3F * a, 3.1F * a, 2.4F + 1.5F * a, null, k(.94F), Matter.COAT);
                for (int i = 0; i < 4; i++) to.box(3.7F * a, -12.4F * a, (i - 1.5F) * 1.8F, .5F, .9F * a, .72F, null, k(.8F), Matter.COAT);
                if (who == EntityType.IRON_GOLEM) for (int i = 0; i < 6; i++) to.box(hash(i, 1) > .5F ? 2.75F * a : -2.75F * a, -1.4F - 1.5F * i * a, (hash(i, 2) - .5F) * 4, .25F, .9F, .5F + hash(i, 3), null, VINE, Matter.PLAIN);
                to.box(0, -6.9F * a, 0, 2.85F * a, .3F, 2.95F * a, null, k(.62F), Matter.COAT);
            }
            case TENTACLE -> tentacle(to, a, 1, clock);
            default -> {
                to.box(0, 1 - 4 * a, 0, 2 + .6F * a, 4.3F * a, 2 + .6F * a, null, k(1), Matter.COAT);
                to.box(-.4F, 0, 0, 2.9F * a, 1.6F, 2.9F * a, null, k(.85F), Matter.COAT);
                to.box(.6F, -8.4F * a, 0, 3.1F * a, 2.3F * a, 3.4F * a, null, k(1.08F), Matter.COAT);
                to.box(1, -10.6F * a, 0, 2.2F * a, .35F, 2.3F * a, null, k(.6F), Matter.COAT);
                for (int i = 0; i < 4; i++) {
                    float z = (i - 1.5F) * 1.75F;
                    to.box(2.7F * a, -11 * a, z, .5F, 1.7F * a, .42F, rotZ(.35F), HORN, Matter.PLAIN);
                    to.box(2.9F * a, -13.2F * a, z, .34F, 1.1F * a, .3F, rotZ(-.25F), by(HORN, 1.08F), Matter.PLAIN);
                }
            }
        }
    }
    /** Hanging, and never quite still. */
    private static void tentacle(Sink to, float a, float curl, float clock) {
        float x = 0, y = 2, an = 0;
        for (int i = 0; i < 11; i++) {
            float w = 2.5F - .17F * i;
            an += (.05F + .028F * i) * curl + .07F * Mth.sin(clock * .18F + i * .7F);
            float dx = Mth.sin(an) * 1.75F * a, dy = -Mth.cos(an) * 1.75F * a, mx = x + dx / 2, my = y + dy / 2;
            to.box(mx, my, 0, w * .95F, 1.1F * a, w, rotZ(an), k(.92F + .16F * (i % 2)), Matter.COAT);
            if (i > 2) to.box(mx + Mth.cos(an) * w, my + Mth.sin(an) * w, 0, .3F, .55F, w * .5F, rotZ(an), PINK, Matter.PLAIN);
            x += dx; y += dy;
        }
    }
    /** Birds of a Feather: an arm that's a wing, {@code flap} of the way up. */
    public static void wing(Sink to, float a, float flap) {
        if (a < .05F) return;
        to.box(0, 1.7F, 0, 2.5F, .45F, 2.5F, null, SEAM, Matter.PLAIN);
        to.box(0, -1, 0, 1, 5.5F * a, 1, null, k(1), Matter.COAT);
        for (int i = 0; i < 6; i++) to.box(-2.4F * a - .8F * i * a, -.2F - 2.1F * i * a, 0, (2.8F + 1.1F * i) * a, 1.2F * a, .32F, rotZ(.3F + .12F * flap), k(1.15F - .08F * i), Matter.COAT);
    }

    // ---- Here Be Dragons
    /** A neck out of their collar and the head on the end of it, in the head's space: it points where they look ({@code PartGeometry.mouth}). */
    public static void dragon(Sink to, float a, float jaw, float clock) {
        if (a < .05F) return;
        for (int i = 0; i < 7; i++) {
            float u = i / 6F, x = a * 14 * u, y = -4 + a * (9.5F * u + 1.6F * Mth.sin(u * Mth.PI)), s = 1 - .3F * u;
            to.box(x, y, .35F * Mth.sin(clock * .16F + u * 3), 1.9F, 2.5F * s, 2.5F * s, rotZ(.55F), k(i % 2 == 0 ? 1 : 1.16F), Matter.COAT);
            to.box(x - 1, y + 2.6F * s, 0, .8F, 1.1F * s, .35F, rotZ(.9F), IVORY, Matter.PLAIN);
        }
        float x = 14 * a, y = 6 * a;
        to.box(x + 1, y, 0, 3.4F * a, 2.8F * a, 3 * a, null, k(1), Matter.COAT);
        to.box(x + 6.4F * a, y + .3F * a + .8F * jaw, 0, 3 * a, 1.2F * a, 2.1F * a, rotZ(.16F * jaw), k(1.12F), Matter.COAT);
        to.box(x + 5.8F * a, y - 1.9F * a - 1.6F * jaw, 0, 2.8F * a, .7F * a, 1.8F * a, rotZ(-.42F * jaw), k(.72F), Matter.COAT);
        for (int s = -1; s < 2; s += 2) {
            to.box(x - 3 * a, y + 4 * a, s * 2.1F * a, 3 * a, .6F * a, .6F * a, rotZ(-.6F), HORN, Matter.PLAIN);
            to.box(x - 6.4F * a, y + 6.6F * a, s * 2.4F * a, 1.4F * a, .4F * a, .4F * a, rotZ(-.75F), by(HORN, 1.12F), Matter.PLAIN);
            to.box(x + 3 * a, y + 1.4F * a, s * 2.85F * a, .8F * a, .5F * a, .25F, null, c(0xffcf4a), Matter.LIT);
            to.box(x + 9 * a, y + 1.5F * a + 1.4F * jaw, s * .9F, .4F, .35F, .35F, null, INKY, Matter.PLAIN);
            for (int i = 0; i < 3; i++) to.box(x + (4.4F + 1.9F * i) * a, y - .9F * a + .7F * jaw, s * 1.8F * a, .3F, .75F * a, .25F, null, BONE, Matter.PLAIN);
        }
    }
    /** And what's behind: out of the small of their back, in the body's space. */
    public static void dragonTail(Sink to, float a, float clock) {
        for (int i = 0; i < 8; i++) {
            float u = i / 7F, s = (2 - 1.45F * u) * a;
            to.box(-2 - 2.7F * i * a, -4.5F - 1.5F * i * a + .8F * Mth.sin(clock * .2F + i), 1.1F * i * .4F * Mth.sin(clock * .15F + i * .7F), 1.8F * a, s, s, rotZ(.5F), k(i % 2 == 0 ? 1 : .78F), Matter.COAT);
        }
    }

    // ---- Legs
    public static void leg(Sink to, PartKind kind, EntityType<?> who, float a) {
        if (a < .05F) return;
        to.box(0, 5.6F, 0, 2.3F, .4F, 2.2F, null, SEAM, Matter.PLAIN);
        if (kind == PartKind.HOOVES) {
            to.box(-.5F, 2.6F, 0, 2 + 1.1F * a, 3.6F, 1.9F + .8F * a, null, k(1), Matter.COAT);
            to.box(-.4F, -2.2F, 0, 1.35F, 3.2F, 1.4F, null, k(.88F), Matter.COAT);
            to.box(-.2F, -3.9F, 0, 1.8F, .7F, 1.8F, null, k(.55F), Matter.COAT);
            to.box(.2F, -5.2F, 0, 1.9F * a, 1.05F, 1.9F * a, null, HOOF, Matter.PLAIN);
            return;
        }
        // A cat's are paws; anything that jumps for a living has a foot as long as its shin.
        boolean paws = who == EntityType.CAT || who == EntityType.OCELOT || who == EntityType.FOX;
        if (paws) {
            to.box(-.4F, 2.4F, 0, 2.6F, 3.6F, 2.4F, null, k(1), Matter.COAT);
            to.box(-1, -2, 0, 1.6F, 2.8F, 1.7F, rotZ(-.2F), k(.92F), Matter.COAT);
            to.box(.9F, -5.1F, 0, 2.8F * a, .95F, 2.1F, null, k(1.1F), Matter.COAT);
            return;
        }
        to.box(-.9F * a, 2.6F, 0, 2 + 1.5F * a, 3.3F, 1.9F + .7F * a, rotZ(.25F), k(1), Matter.COAT);
        to.box(-2.4F * a, -1.6F, 0, 1.2F, 3.1F, 1.4F, rotZ(-.55F), k(.9F), Matter.COAT);
        to.box(.6F + 1.2F * a, -5.1F, 0, 1.6F + 3 * a, .85F, 1.7F, null, k(1.1F), Matter.COAT);
    }
    /** Both of theirs, as one: a fish's, from the hips down. {@code side} is which leg this is; only one of them draws it. */
    public static void tail(Sink to, float a, float clock) {
        if (a < .05F) return;
        float[] t = rotX(.22F * Mth.sin(clock * .32F));
        float z = -2;
        to.box(0, 2.2F, z, 2.6F, 4.2F, 3.8F, null, k(1), Matter.COAT);
        to.box(-.2F, -3.4F, z, 1.9F, 3, 2.6F, t, k(.92F), Matter.COAT);
        to.box(-.6F, -7.6F * a, z + 1.2F * Mth.sin(clock * .32F), .55F, 2.2F, 5.4F * a, t, k(1.15F), Matter.COAT);
    }
    /**
     * Eight legs out of the hips, in the body's space (x ahead, y up, z to the side, from the hips), with the floor {@code floor} pixels
     * below them, or their feet on a wall {@code wall} pixels ahead (0: there isn't one). {@code walk} goes round as they go.
     */
    public static void climbers(Sink to, float a, float walk, float moving, float floor, float wall) {
        if (a < .05F) return;
        to.box(0, 0, 0, 2.6F, 1.4F, 4.4F, null, SEAM, Matter.PLAIN);
        to.box(-.8F, .6F, 0, 3.2F * a, 2.1F * a, 3.6F, null, k(1), Matter.COAT);
        for (int i = 0; i < 8; i++) {
            int s = i < 4 ? 1 : -1, j = i % 4;
            float g = (j - 1.5F) * .52F, at = walk + j * Mth.PI + (s > 0 ? 0 : Mth.PI), st = 2.6F * Mth.sin(at) * moving, lift = 2 * Math.max(0, Mth.cos(at)) * moving;
            float kx, ky, kz, fx, fy, fz;
            if (wall > 0) { kx = -4; ky = Mth.sin(g) * 11 * a + 4; kz = s * 9.6F * a; fx = wall; fy = Mth.sin(g) * 21 * a + st; fz = s * 16.8F * a; }
            else { kx = Mth.sin(g) * 12 * a; ky = 6.7F * a + lift; kz = s * 9.9F * a; fx = (Mth.sin(g) * 20 + st) * a; fy = -floor * a + .5F + lift; fz = s * 17.9F * a; }
            limb(to, 0, 0, s * 2, kx, ky, kz, 1.2F, k(1 + .2F * (j % 2)));
            limb(to, kx, ky, kz, fx, fy, fz, .88F, k(.85F + .2F * (j % 2)));
        }
    }
    private static void limb(Sink to, float x0, float y0, float z0, float x1, float y1, float z1, float r, float[] col) {
        float x = x1 - x0, y = y1 - y0, z = z1 - z0;
        to.box((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, Mth.sqrt(x * x + y * y + z * z) / 2 + .3F, r, r, along(x, y, z), col, Matter.COAT);
    }

    // ---- Hide. shut: how far round them it's gone.
    public static void hide(Sink to, PartKind kind, float a, float shut, float clock) {
        if (a < .05F) return;
        switch (kind) {
            case SHELL -> {
                float s = a * (1 + .3F * shut);
                to.box(-2 - .6F * s, 0, 0, .7F * s, 6.9F * s, 5.7F * s, null, RIM, Matter.PLAIN);
                to.box(-3.2F - .9F * s, .1F, 0, 1.7F * s, 6.1F * s, 5 * s, null, k(1), Matter.COAT);
                to.box(-5.6F * s, .2F, 0, 1.1F * s, 4.5F * s, 3.5F * s, null, k(1.1F), Matter.COAT);
                for (int i = 0; i < 6; i++) to.box(-6.5F * s, (i % 3 - 1) * 2.8F, (i < 3 ? 1 : -1) * 1.6F, .35F, 1.1F, 1.2F, null, k(.72F), Matter.COAT);
                to.box(2.25F, -.6F, 0, .45F * s, 5.4F * s, 3.9F * s, null, BELLY, Matter.PLAIN);
                for (int i = 0; i < 3; i++) to.box(2.75F + .1F * shut, 2.6F - 3.1F * i, 0, .1F, .22F, 3.7F * s, null, RIM, Matter.PLAIN);
                // And the two halves of it meet.
                if (shut > .05F) for (int i = -1; i < 2; i += 2) {
                    to.box(3.4F - 3.4F * (1 - shut), .1F, i * (5.4F * s + .5F), 5.6F * shut, 6.6F * s, 1.1F, rotY(i * .16F), k(.94F), Matter.COAT);
                    to.box(3.4F - 3.4F * (1 - shut), i * 7.4F * s, 0, 5.4F * shut, 1, 5.6F * s, null, k(1.04F), Matter.COAT);
                    to.box(4.4F, .1F, i * (2.8F * s) / Math.max(.4F, shut), 1.2F, 6.2F * s, 2.7F * s, null, k(.98F), Matter.COAT);
                }
            }
            case SPINES -> {
                float z = 1 + .12F * Mth.sin(clock * .3F) + .25F * shut;
                to.box(0, -.3F, 0, 2 + 1.4F * a * z, 5.7F, 4 + 1.1F * a * z, null, k(1), Matter.COAT);
                to.box(2 + 1.3F * a * z, -1, 0, .25F, 4.6F, 4 * a, null, IVORY, Matter.PLAIN);
                for (int i = 0; i < 34; i++) {
                    float r = i * 2.4F, y = 5 - 10.6F * (i + .5F) / 34, nx = Mth.cos(r), ny = .02F * y, nz = Mth.sin(r), l = (3 + 1.4F * hash(i, 4)) * a * (1 + .35F * shut);
                    to.box(nx * (3.3F * z + l * .5F), y, nz * (5 * z + l * .5F), l * .6F, .36F, .36F, along(nx, ny, nz), i % 2 == 0 ? HORN : by(HORN, .8F), Matter.PLAIN);
                }
            }
            default -> {
                float q = Mth.sin(clock * .5F) * .05F * (1 + shut), w = 1 + q, y = 1 - q, s = a * (1 + .12F * shut);
                for (int i = 0; i < 5; i++) to.box(5.4F * s * w, -6 + 3 * i * y, (hash(i, 2) - .5F) * 8, .5F, .7F, .7F, null, k(.6F), Matter.COAT);
                to.box(0, -1.5F, 0, 6.6F * s * w, 8.2F * s * y, 7.2F * s * w, null, k(1.15F), Matter.JELLY);
            }
        }
    }

    // ---- Heads. jaw: how wide it's open.
    public static void head(Sink to, PartKind kind, EntityType<?> who, float a, float jaw, float clock) {
        if (a < .05F) return;
        switch (kind) {
            case JAWS -> {
                to.box(0, -4.1F, 0, 2.9F, .45F, 2.9F, null, SEAM, Matter.PLAIN);
                float[] down = rotZ(-.55F * jaw), up = rotZ(.25F * jaw);
                to.box(-.3F, 0, 0, 3.7F, 3.5F, 3.9F, null, k(1), Matter.COAT);
                to.box(-3.2F, -1.4F, 0, 1.8F, 3.6F, 4.5F, null, k(.82F), Matter.COAT);
                to.box(3 + 2.6F * a, -.7F + .8F * jaw, 0, 2.9F * a, 1.15F, 1.8F, up, k(1.08F), Matter.COAT);
                to.box(5.7F * a + 2.7F, .1F + 1.4F * jaw, 0, .5F, .6F, .8F, null, INKY, Matter.PLAIN);
                to.box(3 + 2.2F * a, -2.6F - 1.2F * jaw, 0, 2.5F * a, .6F, 1.5F, down, k(.9F), Matter.COAT);
                for (int s = -1; s < 2; s += 2) {
                    to.box(-.8F, 4.6F, s * 2.4F, .7F, 1.5F * a, 1, null, k(.86F), Matter.COAT);
                    to.box(3.45F, .9F, s * 1.9F, .12F, .55F, .6F, null, c(0xd8a028), Matter.PLAIN);
                    for (int i = 0; i < 3; i++) {
                        to.box(3.6F + 1.6F * i, -2 + .9F * jaw, s * 1.5F, .28F, .65F, .22F, null, BONE, Matter.PLAIN);
                        if (jaw > .1F) to.box(3.6F + 1.5F * i, -1.9F - 1.2F * jaw - .225F * jaw * i, s * 1.25F, .25F, .5F, .2F, null, BONE, Matter.PLAIN);
                    }
                }
            }
            case HORNS -> {
                to.box(0, -4.1F, 0, 2.9F, .45F, 2.9F, null, SEAM, Matter.PLAIN);
                to.box(0, 0, 0, 3.5F, 3.9F, 3.1F, null, k(1), Matter.COAT);
                to.box(3 + 1.2F * a, -1.3F, 0, 2.2F * a, 2, 2.1F, null, k(1.06F), Matter.COAT);
                to.box(5.2F * a + 1.2F, -1, 0, .25F, .7F, 1.3F, null, c(0x7a5a50), Matter.PLAIN);
                if (who == EntityType.GOAT) to.box(3.4F, -4.4F, 0, .9F, 1.5F * a, .7F, null, k(.88F), Matter.COAT);
                boolean bull = who == EntityType.COW || who == EntityType.MOOSHROOM, beast = who == EntityType.RAVAGER, dragon = who == EntityType.ENDER_DRAGON;
                float[] horn = dragon || beast ? IRON : HORN;
                for (int s = -1; s < 2; s += 2) {
                    to.box(3.45F, .7F, s * 2, .14F, .6F, .6F, null, dragon ? c(0xcc6cf0) : INKY, dragon ? Matter.LIT : Matter.PLAIN);
                    to.box(-.4F, .8F, s * 4, .5F, .7F, 1.4F, null, k(.85F), Matter.COAT);
                    if (bull) {
                        to.box(.6F, 3.4F, s * (3.2F + 1.2F * a), .9F, .9F, 1.7F * a, rotX(-s * .25F), horn, Matter.PLAIN);
                        to.box(1.4F, 4.8F * a, s * (4.6F + .9F * a), .7F, 1.7F * a, .7F, rotX(s * .2F), by(horn, 1.08F), Matter.PLAIN);
                    } else if (beast || dragon) {
                        to.box(1 + (dragon ? -1.5F : 0), 4.6F, s * 2.6F, 1.1F, 1.9F * a, 1.1F, rotZ(dragon ? .5F : -.4F), horn, Matter.PLAIN);
                        to.box(dragon ? -3.4F * a : 3.2F * a, 7 * a, s * 2.9F, .85F, 2.2F * a, .85F, rotZ(dragon ? 1.05F : -.9F), by(horn, 1.15F), Matter.PLAIN);
                        to.box(dragon ? -6.4F * a : 5.6F * a, 8 * a, s * 3, .5F, 1.6F * a, .5F, rotZ(dragon ? 1.3F : -1.2F), by(horn, 1.35F), Matter.PLAIN);
                    } else {
                        to.box(.4F, 4.9F, s * 1.8F, 1.15F, 2 * a, 1.05F, rotZ(.25F), horn, Matter.PLAIN);
                        to.box(-1.1F * a, 7.2F * a, s * 2.1F, 1, 1.7F * a, .9F, rotZ(.9F), by(horn, .92F), Matter.PLAIN);
                        to.box(-3.9F * a, 8.1F * a, s * 2.4F, .75F, 1.8F * a, .7F, rotZ(1.45F), by(horn, 1.08F), Matter.PLAIN);
                        to.box(-6 * a, 7.6F * a, s * 2.6F, .45F, .9F * a, .42F, rotZ(1.9F), BONE, Matter.PLAIN);
                    }
                }
            }
            default -> {
                float tall = 1, wide = 1, flop = .42F;
                if (who == EntityType.RABBIT) { tall = 1.35F; wide = .55F; flop = .14F; }
                else if (who == EntityType.PIG || who == EntityType.PIGLIN || who == EntityType.PIGLIN_BRUTE) { tall = .75F; wide = .9F; flop = 1.25F; }
                else if (who == EntityType.HORSE || who == EntityType.DONKEY || who == EntityType.MULE || who == EntityType.LLAMA || who == EntityType.TRADER_LLAMA) { tall = who == EntityType.HORSE ? .7F : 1.2F; wide = .5F; flop = .2F; }
                else if (who == EntityType.CAT || who == EntityType.OCELOT || who == EntityType.FOX) { tall = .6F; wide = .75F; flop = .2F; }
                float tw = .12F * Mth.sin(clock * .7F) * Math.max(0, Mth.sin(clock * .13F));
                for (int s = -1; s < 2; s += 2) {
                    float[] t = rotX(s * (flop + tw));
                    float out = 2.6F + (1.9F + 1.4F * flop) * a * tall * .8F, up = 3.4F + 4.2F * a * tall * Mth.cos(flop);
                    to.box(-.5F, up, s * out, .75F, 4.2F * a * tall, 2.3F * a * wide, t, k(1), Matter.COAT);
                    to.box(.2F, up - .3F, s * (out - .1F), .25F, 3.1F * a * tall, 1.4F * a * wide, t, PINK, Matter.PLAIN);
                }
                to.box(4.4F, -.6F, 0, .7F * a, .8F, .9F, null, PINK, Matter.PLAIN);
            }
        }
    }
    /** How wide a mouth is, this long after it was told to bite. */
    public static float jaw(float age) { return age < 0 ? 0 : age < PartGeometry.HITS ? Mth.clamp(age / (PartGeometry.HITS - 1), 0, 1) : Mth.clamp(1 - (age - PartGeometry.HITS) / 1.2F, 0, 1); }
}
