package com.jayptucker.heroesevolved.compat.iris;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.fml.ModList;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * The one place that asks Iris (the shader-pack loader, with Sodium) anything. Iris is optional: it is never on our
 * classpath, never shipped and never needed, so it is reached by name through its public API
 * ({@code net.irisshaders.iris.api.v0.IrisApi}); every call is guarded, and if Iris changes, this logs once and answers
 * as if there were no shader pack, which draws everything as without Iris.
 * <p>
 * What it answers, and why we ask:
 * <ul>
 *   <li>{@link #shadersOn()}: a shader pack draws the world now. The pack then swaps vanilla's world shaders for its own
 *   programs, which light every vertex-coloured shape like a wall and colour each triangle flat (Complementary's
 *   {@code gbuffers_basic}): glows dim at night, soft rings break into dashes. Our effects then draw with vanilla's
 *   lightning shader, whose pack program is full bright and smooth ({@code client/effects/EffectShaders}); a shader of
 *   our own would be skipped, since Iris drops draws with shaders it doesn't know.</li>
 *   <li>{@link #shadowPass()}: Iris is drawing the world a second time, from the sun, into its shadow map. Every entity
 *   render event (and, through Sodium, every chunk layer's {@code RenderLevelStageEvent}) fires again inside it, with
 *   the shadow's matrices; an effect that draws at those events must skip it, or it is drawn into the shadow map.</li>
 *   <li>{@link #sunPathRotation()}: how far the pack tilts the sun's path, so the Eclipse's moon covers the sun the
 *   pack draws ({@code render/EclipseSkyRenderer}).</li>
 *   <li>{@link #roundSun()}: whether that sun is a disc, so the Eclipse's moon is one too.</li>
 *   <li>{@link #complementary()}: whether the pack is Complementary, whose programs we know the inside of.</li>
 * </ul>
 */
public final class IrisLink {
    private static final String API = "net.irisshaders.iris.api.v0.IrisApi";
    private static Boolean present;
    private static boolean broken, linked;
    private static MethodHandle packInUse, shadow;
    /** Only in newer Iris (API revision 2 on); without it the pack's sun is taken to follow vanilla's path. */
    private static MethodHandle sunPath;

    /** {@link #roundSun}'s and {@link #complementary}'s last answers, and when they were read (again every few seconds, so a change shows). */
    private static boolean round = true, complementary;
    private static float size = 1;
    private static long roundReadAt = -1000_000;
    private static final long REREAD_MS = 5000;

    private IrisLink() {}

    /** Whether Iris is installed (it brings Sodium). */
    public static boolean present() {
        if (present == null) present = ModList.get() != null && ModList.get().isLoaded("iris");
        return present;
    }

    /** Whether a shader pack is drawing the world (false without Iris, or with Iris and its shaders off). */
    public static boolean shadersOn() {
        if (!link()) return false;
        try {
            return (boolean) packInUse.invokeExact();
        } catch (Throwable t) {
            fail("ask whether a shader pack is in use", t);
            return false;
        }
    }

    /** Whether Iris is drawing its shadow map right now (never without a shader pack). */
    public static boolean shadowPass() {
        if (!link()) return false;
        try {
            return (boolean) shadow.invokeExact();
        } catch (Throwable t) {
            fail("ask whether this is the shadow pass", t);
            return false;
        }
    }

    /** How many degrees the pack tilts the sun's path about the east-west axis (0 without a pack, or if Iris can't say). */
    public static float sunPathRotation() {
        if (!link() || sunPath == null) return 0;
        try {
            return (float) sunPath.invokeExact();
        } catch (Throwable t) {
            fail("ask for the sun's path", t);
            return 0;
        }
    }

    /**
     * Whether the pack draws a round sun, so the Eclipse's moon is round to cover it (false without a pack: vanilla's
     * sun is square). Most packs draw their own round sun. Complementary chooses by its "Sun/Moon Style": Reimagined
     * keeps vanilla's square sun, Unbound and Unbound - Smaller draw a disc, and "Set by Style" follows the edition (the
     * Reimagined pack is square, Unbound round). Iris's API doesn't give a pack's options, so this reads what Iris
     * keeps on disk: the pack's name in {@code config/iris.properties} and the player's changes to its options in
     * {@code shaderpacks/<pack>.txt}. Anything it can't read leaves the sun round.
     */
    public static boolean roundSun() {
        if (!shadersOn()) return false;
        read();
        return round;
    }

    /** Whether the pack is Complementary (Unbound or Reimagined, with Euphoria Patches or without). */
    public static boolean complementary() {
        if (!shadersOn()) return false;
        read();
        return complementary;
    }

    private static void read() {
        long now = System.currentTimeMillis();
        if (now - roundReadAt < REREAD_MS) return;
        roundReadAt = now;
        size = 1;
        round = true;
        complementary = false;
        try {
            java.nio.file.Path game = net.neoforged.fml.loading.FMLPaths.GAMEDIR.get();
            String pack = properties(game.resolve("config").resolve("iris.properties")).getProperty("shaderPack", "");
            String name = pack.toLowerCase(java.util.Locale.ROOT);
            complementary = name.contains("complementary");
            if (!complementary) return;
            String style = properties(game.resolve("shaderpacks").resolve(pack + ".txt"))
                    .getProperty("SUN_MOON_STYLE_DEFINE", "-1").trim();
            round = switch (style) {
                case "1" -> false;
                case "2", "3" -> true;
                default -> !name.contains("reimagined");
            };
            if (round) size = style.equals("3") ? .78F : .945F;
        } catch (Exception e) {
            round = true;
        }
    }

    /**
     * How big the pack's round sun is, as a share of vanilla's square one across (1 where it can't be told): Complementary's disc
     * stops where the cosine from its middle is 0.9975 ("Unbound"), or 0.9983 ("Unbound - Smaller").
     */
    public static float sunSize() { return roundSun() ? size : 1; }

    private static java.util.Properties properties(java.nio.file.Path file) throws java.io.IOException {
        java.util.Properties p = new java.util.Properties();
        if (java.nio.file.Files.isRegularFile(file)) try (var in = java.nio.file.Files.newBufferedReader(file)) { p.load(in); }
        return p;
    }

    private static boolean link() {
        if (linked) return !broken;
        if (broken || !present()) return false;
        linked = true;
        try {
            Class<?> api = Class.forName(API);
            Object instance = api.getMethod("getInstance").invoke(null);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodType answer = MethodType.methodType(boolean.class);
            packInUse = lookup.findVirtual(api, "isShaderPackInUse", answer).bindTo(instance);
            shadow = lookup.findVirtual(api, "isRenderingShadowPass", answer).bindTo(instance);
            try {
                sunPath = lookup.findVirtual(api, "getSunPathRotation", MethodType.methodType(float.class)).bindTo(instance);
            } catch (NoSuchMethodException older) {
                sunPath = null;
            }
            HeroesEvolved.LOGGER.info("Iris found: effects draw with full-bright shaders while a shader pack is on");
            return true;
        } catch (Throwable t) {
            fail("find its API", t);
            return false;
        }
    }

    private static void fail(String what, Throwable t) {
        if (!broken) HeroesEvolved.LOGGER.warn("Iris link failed ({}); effects draw as without shaders", what, t);
        broken = true;
    }
}
