package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;

/**
 * The one place this mod asks Iris anything: whether a shader pack is drawing the world. Iris is optional and never a
 * dependency, so it is reached by reflection, every call is guarded, and after one failure ({@link #broken}) it answers
 * "no pack" for good. Effects that copy or re-read the frame ({@code Refraction}, {@code SonicDazeClient}'s double
 * vision) switch off under a pack, whose frame is not the one vanilla's main target holds.
 */
public final class IrisLink {
    private static boolean looked, broken;
    private static Object api;
    private static java.lang.reflect.Method inUse;

    private IrisLink() {}

    /** Whether Iris is loaded and a shader pack is in use right now. */
    public static boolean shaderPack() {
        if (broken) return false;
        try {
            if (!looked) {
                looked = true;
                Class<?> type;
                try {
                    type = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                } catch (ClassNotFoundException absent) {
                    return false;
                }
                api = type.getMethod("getInstance").invoke(null);
                inUse = type.getMethod("isShaderPackInUse");
            }
            return api != null && inUse != null && Boolean.TRUE.equals(inUse.invoke(api));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Could not ask Iris whether a shader pack is in use; assuming none", failure);
            return false;
        }
    }
}
