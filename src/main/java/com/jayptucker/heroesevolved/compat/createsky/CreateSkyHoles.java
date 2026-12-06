package com.jayptucker.heroesevolved.compat.createsky;

import com.jayptucker.heroesevolved.client.sky.ClientCloudHoles;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.lwjgl.opengl.GL20;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Holes in Create: Sky's clouds (LockBoss's big 3D clouds made of blocks). Create: Sky bakes its clouds into a block
 * volume and ray-marches it every frame in {@code cloud_march.glsl} (drawn by its {@code clouds} and {@code clouds_near}
 * programs), block by block. {@code CreateSkyShaderMixin} hands that source to {@link #patch} as it compiles, and our
 * holes go into the march: a block inside a hole is empty air, the blocks round a hole's wall are lit (so a tunnel reads
 * as a bright circle), and a ring hole (a nuke, a great meteor, the Wither's star, a sonic boom inside a cloud) heaps a
 * torus of cloud round itself, even in clear sky. {@code CreateSkyFrameMixin} calls {@link #frame} once a frame as Create:
 * Sky works out where its clouds are, and {@code CreateSkyShaderMixin} calls {@link #use} whenever a patched program is
 * bound, so the nearest holes go in with the camera that frame uses.
 * <p>
 * Create: Sky has no API and its source is not public, so everything is matched by pattern and every call is guarded:
 * if a Create: Sky update changes what we hook, holes switch off with one line in the log and its clouds draw as before.
 * Create: Sky's clouds drift with its wind: the march samples them at the camera's "cloud" position (the camera moved
 * against the wind), so each hole keeps the wind offset it was torn at ({@link #offset}) and rides with the cloud.
 */
public final class CreateSkyHoles {
    private CreateSkyHoles() {}

    private static final Logger LOG = LoggerFactory.getLogger("heroesevolved/CreateSkyHoles");

    /** Holes cut per frame (the nearest); each is three vec4 in the shader. */
    public static final int SLOTS = ClientCloudHoles.SLOTS;

    /**
     * What we change in the march. Our functions go before {@code stormGloom} (every uniform is declared by then); the
     * cell test that skips empty air learns that a cell inside a hole is empty and one near a ring is not; the
     * coarse-block skip (in {@code clouds_near}) does not jump over a ring; and every block it samples passes through
     * {@code heroesVoxel}. Without every anchor, the shader is left alone.
     */
    static final String ANCHOR_FUNCTIONS = "float stormGloom(";
    static final Pattern CELL_TEST = Pattern.compile("cellHasCloud = [^;\\n]*uOccupancy[^;\\n]*;");
    static final Pattern BLOCK_MIN = Pattern.compile("blockMin = vec3\\([^;\\n]*\\* CELL\\);");
    static final Pattern VOXEL = Pattern.compile("vec4 vox = texelFetch\\(uLight, [^;\\n]*\\);");

    /** Our holes in the march, camera-relative in blocks, in the clouds' own (wind-moved) frame. */
    static final String HOLES_GLSL = """
            // Heroes Evolved: holes torn in the clouds (compat/createsky/CreateSkyHoles). Camera-relative, in blocks.
            // heroesA: a.xyz, radius; heroesB: b.xyz, ring tube (0 = no ring); heroesRing: ring centre.xyz, ring radius.
            uniform vec4 heroesA[%1$d];
            uniform vec4 heroesB[%1$d];
            uniform vec4 heroesRing[%1$d];
            uniform int heroesCount;

            float heroesDist(int i, vec3 p) {
                vec3 a = heroesA[i].xyz;
                vec3 ab = heroesB[i].xyz - a;
                vec3 ap = p - a;
                float t = clamp(dot(ap, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
                return length(ap - ab * t);
            }

            float heroesTorus(int i, vec3 p) {
                vec3 ab = heroesB[i].xyz - heroesA[i].xyz;
                vec3 n = dot(ab, ab) > 1e-6 ? normalize(ab) : vec3(0.0, 1.0, 0.0);
                vec3 q = p - heroesRing[i].xyz;
                float h = dot(q, n);
                return length(vec2(length(q - n * h) - heroesRing[i].w, h));
            }

            // -1 when a sphere of radius s round p is wholly inside a hole, 1 when it may touch a ring, else 0.
            int heroesCell(vec3 p, float s) {
                int state = 0;
                for (int i = 0; i < heroesCount; i++) {
                    if (heroesDist(i, p) + s < heroesA[i].w) {
                        return -1;
                    }
                    if (heroesB[i].w > 0.0 && heroesTorus(i, p) < heroesB[i].w + s) {
                        state = 1;
                    }
                }
                return state;
            }

            // A block of cloud at p (its centre) of size bs: empty inside a hole, lit round a hole's wall, heaped in a ring.
            vec4 heroesVoxel(vec4 vox, vec3 p, float bs) {
                float rim = 0.0;
                float ring = 0.0;
                for (int i = 0; i < heroesCount; i++) {
                    float r = heroesA[i].w;
                    r = max(r, min(bs * 0.9, r * 3.0));
                    float d = heroesDist(i, p);
                    if (d < r) {
                        return vec4(0.0, vox.gba);
                    }
                    rim = max(rim, 1.0 - smoothstep(r, r + max(bs * 1.5, 3.0), d));
                    if (heroesB[i].w > 0.0) {
                        ring = max(ring, 1.0 - heroesTorus(i, p) / heroesB[i].w);
                    }
                }
                if (ring > 0.0) {
                    vox = vec4(max(vox.r, 0.25 + 0.6 * ring), max(vox.g, 0.9), max(vox.b, 0.85), max(vox.a, 0.9));
                }
                if (rim > 0.0 && vox.r >= SOLID) {
                    vox.gba = mix(vox.gba, max(vox.gba, vec3(0.95, 0.9, 1.0)), rim * 0.85);
                }
                return vox;
            }

            """.formatted(SLOTS);

    static final String CELL_GLSL = """

                        int heroesState = heroesCount > 0 ? heroesCell((vec3(cell * CELL) + float(CELL) * 0.5 - uCamLocal) * uBlockSize, float(CELL) * 0.87 * uBlockSize) : 0;
                        if (heroesState < 0) {
                            cellHasCloud = false;
                        } else if (heroesState > 0) {
                            cellHasCloud = true;
                        }""";
    static final String BLOCK_GLSL = """

                            if (blockClear && heroesCount > 0 && heroesCell((blockMin + float(CELL * 2) - uCamLocal) * uBlockSize, float(CELL * 2) * 1.74 * uBlockSize) > 0) {
                                blockClear = false;
                            }""";
    static final String VOXEL_GLSL = """

                        if (heroesCount > 0) {
                            vox = heroesVoxel(vox, (vec3(v) + 0.5 - uCamLocal) * uBlockSize, uBlockSize);
                        }""";

    private static Boolean present;
    private static boolean broken;
    /** Whether the program being built had its march patched, until {@link #built} hears its id. */
    private static boolean pending;
    /** Patched program id -> its uniform locations {a, b, ring, count}. */
    private static final Map<Integer, int[]> PROGRAMS = new HashMap<>();
    private static int patchedCount;

    private static final float[] A = new float[SLOTS * 4], B = new float[SLOTS * 4], RING = new float[SLOTS * 4];
    private static int count;
    /** The camera and the clouds' wind offset Create: Sky used last frame, and when. */
    private static double offsetX, offsetZ;
    private static float base = Float.NaN, thickness;
    private static long seen;

    /** Whether Create: Sky is installed and its holes still work. */
    public static boolean active() {
        if (present == null) {
            try { present = ModList.get() != null && ModList.get().isLoaded("createsky"); }
            catch (RuntimeException early) { return false; }
        }
        return present && !broken;
    }

    /** Whether Create: Sky drew clouds in the last second (so vanilla's are not drawn, and its band is the one that counts). */
    public static boolean drawing() {
        return active() && !Float.isNaN(base) && System.nanoTime() - seen < 1_000_000_000L;
    }

    /** How many of Create: Sky's programs carry our holes (for logs and the preview). */
    public static int patched() { return patchedCount; }

    private static void off(String what, Throwable cause) {
        if (!broken) LOG.warn("Holes in Create: Sky's clouds switched off ({}); its clouds draw as before", what, cause);
        broken = true;
        count = 0;
    }

    // ---------------------------------------------------------------- the shader

    /** Create: Sky is compiling {@code name}: its cloud march gets our holes, or nothing changes. */
    public static String patch(String name, String source) {
        pending = false;
        try {
            if (broken || source == null || !source.contains("uOccupancy") || !source.contains("uLight")) return source;
            Matcher cell = CELL_TEST.matcher(source), block = BLOCK_MIN.matcher(source), voxel = VOXEL.matcher(source);
            boolean hasCell = cell.find(), hasBlock = block.find(), hasVoxel = voxel.find();
            if (!source.contains(ANCHOR_FUNCTIONS) || !hasCell || !hasBlock || !hasVoxel) {
                off("its shader " + name + " has changed (functions " + source.contains(ANCHOR_FUNCTIONS) + ", cell "
                        + hasCell + ", block " + hasBlock + ", voxel " + hasVoxel + ")", null);
                return source;
            }
            String out = source.replace(ANCHOR_FUNCTIONS, HOLES_GLSL + ANCHOR_FUNCTIONS);
            out = CELL_TEST.matcher(out).replaceFirst(Matcher.quoteReplacement(cell.group()) + Matcher.quoteReplacement(CELL_GLSL));
            out = BLOCK_MIN.matcher(out).replaceFirst(Matcher.quoteReplacement(block.group()) + Matcher.quoteReplacement(BLOCK_GLSL));
            out = VOXEL.matcher(out).replaceFirst(Matcher.quoteReplacement(voxel.group()) + Matcher.quoteReplacement(VOXEL_GLSL));
            LOG.info("Holes in the clouds patched into Create: Sky's {}", name);
            pending = true;
            return out;
        } catch (RuntimeException failed) {
            off("patching " + name, failed);
            return source;
        }
    }

    /** A Create: Sky program finished linking as {@code id}: remember it if its march carries our holes. */
    public static void built(int id) {
        boolean ours = pending;
        pending = false;
        if (!ours || broken || id <= 0) return;
        try {
            int[] at = {GL20.glGetUniformLocation(id, "heroesA"), GL20.glGetUniformLocation(id, "heroesB"),
                    GL20.glGetUniformLocation(id, "heroesRing"), GL20.glGetUniformLocation(id, "heroesCount")};
            if (at[3] < 0) return;
            PROGRAMS.put(id, at);
            patchedCount++;
        } catch (RuntimeException | LinkageError failed) {
            off("reading its shader", failed);
        }
    }

    /** Create: Sky bound program {@code id}: if it is a patched march, it gets this frame's holes. */
    public static void use(int id) {
        if (broken || PROGRAMS.isEmpty()) return;
        int[] at = PROGRAMS.get(id);
        if (at == null) return;
        try {
            int n = drawing() && ClientCloudHoles.shown() ? count : 0;
            if (n > 0) {
                GL20.glUniform4fv(at[0], java.util.Arrays.copyOf(A, n * 4));
                GL20.glUniform4fv(at[1], java.util.Arrays.copyOf(B, n * 4));
                if (at[2] >= 0) GL20.glUniform4fv(at[2], java.util.Arrays.copyOf(RING, n * 4));
            }
            GL20.glUniform1i(at[3], n);
        } catch (RuntimeException | LinkageError failed) {
            off("uploading holes", failed);
        }
    }

    // ---------------------------------------------------------------- where its clouds are

    /**
     * Create: Sky placed its clouds for this frame: the camera at {@code camX, camY, camZ}, the clouds sampled at
     * {@code cloudX, cloudZ} (the camera moved against the wind), their base at {@code base} and up to {@code thickness}
     * blocks above it. The nearest holes are packed for the frame here.
     */
    public static void frame(double camX, double camY, double camZ, double cloudX, double cloudZ, float base, float thickness) {
        if (broken) return;
        try {
            CreateSkyHoles.offsetX = cloudX - camX;
            CreateSkyHoles.offsetZ = cloudZ - camZ;
            CreateSkyHoles.base = base;
            CreateSkyHoles.thickness = thickness;
            seen = System.nanoTime();
            if (PROGRAMS.isEmpty()) { count = 0; return; }
            Minecraft mc = Minecraft.getInstance();
            float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
            count = ClientCloudHoles.packSky(A, B, RING, new Vec3(camX, camY, camZ), offsetX, offsetZ, base, thickness, partial);
        } catch (RuntimeException | LinkageError failed) {
            off("placing holes", failed);
        }
    }

    /** The clouds' wind offset now ({x, z}: where a hole torn now sits in the clouds' frame), or null when not drawing. */
    public static double[] offset() {
        return drawing() ? new double[]{offsetX, offsetZ} : null;
    }

    /** The heights its clouds can fill ({low, high}), or null when Create: Sky is not drawing clouds. */
    public static float[] band() {
        return drawing() ? new float[]{base - 8, base + thickness} : null;
    }
}
