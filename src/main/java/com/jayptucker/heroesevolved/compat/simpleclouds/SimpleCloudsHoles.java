package com.jayptucker.heroesevolved.compat.simpleclouds;

import com.jayptucker.heroesevolved.client.sky.ClientCloudHoles;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL41;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Holes in Simple Clouds' clouds (the volumetric clouds Project Atmosphere drives). Simple Clouds builds its cloud mesh
 * on the GPU: a compute shader ({@code simpleclouds:cube_mesh}) decides cube by cube whether noise plus a "fade" is
 * above zero, rebuilding the whole mesh every few frames. {@code SimpleCloudsShaderMixin} hands its source to
 * {@link #patch} as it compiles, which adds our holes to that fade; {@code SimpleCloudsMeshMixin} calls {@link #upload}
 * as each rebuild starts, with the nearest holes in its mesh space ({@link ClientCloudHoles#packMesh}). Neither mod has
 * an API for this, so every call is guarded: if Simple Clouds changes, holes switch off and its clouds draw as before.
 * <p>
 * Nothing here names a Simple Clouds class outside {@link Link}, which only loads when Simple Clouds is installed.
 */
public final class SimpleCloudsHoles {
    private SimpleCloudsHoles() {}

    private static final Logger LOG = LoggerFactory.getLogger("heroesevolved/SimpleCloudsHoles");

    /**
     * What we change in {@code cube_mesh.comp}: our uniforms go after {@code ChunkIndex}, and every "is this cloud"
     * test, {@code getNoiseForLayerGroup(group, x, <height>, z, gradient) + fade}, gains our holes at the cube's real
     * height. Simple Clouds has two such tests (its neighbour test and its main one); Project Atmosphere ships its own
     * copy ({@code projectatmosphere:cube_mesh}) with a third for hurricanes that samples a warped {@code sampleY}.
     * Without the uniforms anchor or at least two tests, the shader is left alone.
     */
    static final String ANCHOR_UNIFORMS = "uniform int ChunkIndex;";
    static final java.util.regex.Pattern CLOUD_TEST =
            java.util.regex.Pattern.compile("getNoiseForLayerGroup\\(group, x, \\w+, z, gradient\\) \\+ fade\\b");

    /** Our holes in the shader: two vec4 each (a.xyz, radius; b.xyz, ring), in mesh units (blocks / 8). */
    static final String HOLES_GLSL = """
            uniform int ChunkIndex;

            // Heroes Evolved: holes torn in the clouds (compat/simpleclouds/SimpleCloudsHoles).
            uniform vec4 HeroesHoles[64];
            uniform int HeroesHoleCount = 0;

            float heroesHoles(float x, float y, float z)
            {
            \tvec3 p = vec3(x, y, z);
            \tfloat f = 0.0;
            \tfor (int i = 0; i < HeroesHoleCount; i++)
            \t{
            \t\tvec4 a = HeroesHoles[i * 2];
            \t\tvec4 b = HeroesHoles[i * 2 + 1];
            \t\tvec3 ab = b.xyz - a.xyz;
            \t\tvec3 ap = p - a.xyz;
            \t\tfloat t = clamp(dot(ap, ab) / max(dot(ab, ab), 1e-6), 0.0, 1.0);
            \t\tfloat d = length(ap - ab * t);
            \t\tfloat r = a.w;
            \t\tf -= 12.0 * (1.0 - smoothstep(r * 0.75, r, d));
            \t\tif (b.w > 0.0)
            \t\t{
            \t\t\tfloat w = (d - r) / (r * 0.3 + 0.5);
            \t\t\tf += b.w * exp(-w * w);
            \t\t}
            \t}
            \treturn f;
            }
            """;

    private static Boolean present;
    private static boolean broken, patched;
    private static int program = -1, holesAt = -1, countAt = -1;
    private static final float[] DATA = new float[ClientCloudHoles.SLOTS * 8];

    /** Whether Simple Clouds is installed and its holes still work. */
    public static boolean active() {
        if (present == null) {
            try { present = ModList.get() != null && ModList.get().isLoaded("simpleclouds"); }
            catch (RuntimeException early) { return false; }
        }
        return present && !broken;
    }

    private static void off(String what, Throwable cause) {
        if (!broken) LOG.warn("Holes in Simple Clouds switched off ({}); its clouds draw as before", what, cause);
        broken = true;
    }

    // ---------------------------------------------------------------- the shader

    /** Simple Clouds is compiling {@code loc}: our holes go into its cube mesh shader, or nothing changes. */
    public static String patch(String loc, String source) {
        try {
            if (broken || source == null || !source.contains("getNoiseForLayerGroup")) return source;
            var tests = CLOUD_TEST.matcher(source);
            int found = (int) tests.results().count();
            if (!source.contains(ANCHOR_UNIFORMS) || found < 2) {
                off("its shader " + loc + " has changed (" + found + " cloud tests)", null);
                return source;
            }
            String out = CLOUD_TEST.matcher(source.replace(ANCHOR_UNIFORMS, HOLES_GLSL)).replaceAll("$0 + heroesHoles(x, y, z)");
            LOG.info("Holes in the clouds patched into {} ({} cloud tests)", loc, found);
            patched = true;
            return out;
        } catch (RuntimeException failed) {
            off("patching " + loc, failed);
            return source;
        }
    }

    /** A mesh rebuild starts on the shader program {@code id}: load the nearest holes, moved with the wind's scroll. */
    public static void upload(int id, float scrollX, float scrollZ) {
        if (!patched || broken) return;
        try {
            if (id != program) {
                program = id;
                holesAt = GL20.glGetUniformLocation(id, "HeroesHoles");
                countAt = GL20.glGetUniformLocation(id, "HeroesHoleCount");
            }
            if (holesAt < 0 || countAt < 0) return;
            var mc = Minecraft.getInstance();
            if (mc.level == null) { GL41.glProgramUniform1i(id, countAt, 0); return; }
            Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
            float height = Link.cloudHeight(mc);
            int n = ClientCloudHoles.packMesh(DATA, camera, height, scrollX, scrollZ, mc.getTimer().getGameTimeDeltaPartialTick(false));
            if (n > 0) GL41.glProgramUniform4fv(id, holesAt, java.util.Arrays.copyOf(DATA, n * 8));
            GL41.glProgramUniform1i(id, countAt, n);
        } catch (RuntimeException | LinkageError failed) {
            off("uploading holes", failed);
        }
    }

    // ---------------------------------------------------------------- what the holes need to know

    /** Simple Clouds' wind scroll now ({x, z}), or null when it is not drawing clouds. */
    public static float[] scroll() {
        if (!active()) return null;
        try { return Link.scroll(Minecraft.getInstance()); }
        catch (RuntimeException | LinkageError failed) { off("reading the wind", failed); return null; }
    }

    /** The heights its clouds can fill ({low, high}), or null when it is not drawing clouds. */
    public static float[] band() {
        if (!active() || !patched) return null;
        try {
            float h = Link.cloudHeight(Minecraft.getInstance());
            return new float[]{h - 16, h + 640};
        } catch (RuntimeException | LinkageError failed) {
            off("reading the cloud height", failed);
            return null;
        }
    }

    /**
     * The client's cloud manager, read by reflection (its interfaces live in Simple Clouds' bundled API jar, which is
     * not on our compile path); loaded only once Simple Clouds is known to be installed.
     */
    private static final class Link {
        private static final java.lang.reflect.Method GET, HEIGHT, SCROLL_X, SCROLL_Z;

        static {
            try {
                Class<?> manager = Class.forName("dev.nonamecrackers2.simpleclouds.common.world.CloudManager");
                GET = manager.getMethod("get", net.minecraft.world.level.Level.class);
                HEIGHT = manager.getMethod("getCloudHeight");
                SCROLL_X = manager.getMethod("getScrollX", float.class);
                SCROLL_Z = manager.getMethod("getScrollZ", float.class);
            } catch (ReflectiveOperationException missing) {
                throw new IllegalStateException("Simple Clouds' CloudManager has changed", missing);
            }
        }

        private static Object manager(Minecraft mc) throws ReflectiveOperationException {
            return GET.invoke(null, mc.level);
        }

        static float cloudHeight(Minecraft mc) {
            if (mc.level == null) return 128;
            try { return ((Number) HEIGHT.invoke(manager(mc))).floatValue(); }
            catch (ReflectiveOperationException failed) { throw new IllegalStateException(failed); }
        }

        static float[] scroll(Minecraft mc) {
            if (mc.level == null) return null;
            float partial = mc.getTimer().getGameTimeDeltaPartialTick(false);
            try {
                Object manager = manager(mc);
                return new float[]{(Float) SCROLL_X.invoke(manager, partial), (Float) SCROLL_Z.invoke(manager, partial)};
            } catch (ReflectiveOperationException failed) {
                throw new IllegalStateException(failed);
            }
        }
    }
}
