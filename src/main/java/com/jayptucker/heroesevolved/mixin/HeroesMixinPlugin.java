package com.jayptucker.heroesevolved.mixin;

import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Leaves out a mixin whose target another mod replaces outright. Mixin refuses to inject into a method another mod has
 * {@code @Overwrite}n at the same priority, whatever {@code require} says, so such a mixin stops the game at launch: our
 * {@link CameraSectionsMixin} did in any pack with Sodium, which overwrites {@code LevelRenderer.setupRender} (All the
 * Mods 10 + Aeronautics, December 2026). Each entry names the mixin and the mods that make it unnecessary; the
 * mod list is read before any mixin applies.
 */
public final class HeroesMixinPlugin implements IMixinConfigPlugin {
    /** Mixin class (simple name) -> mod ids that replace its target. */
    private static final Map<String, List<String>> REPLACED_BY = Map.of(
            // Sodium's section graph (and Embeddium's, its port) already searches outward from the camera.
            "CameraSectionsMixin", List.of("sodium", "embeddium"),
            // Sodium and Embeddium build clouds their own way, without vanilla's texture coordinates, so our clouds
            // shader (holes in the clouds, client/sky/VanillaCloudHoles) would draw them wrong: leave vanilla's.
            "CloudShaderMixin", List.of("sodium", "embeddium"));
    /** Mixin class (simple name) -> the mod whose classes it targets: applied only when that mod is installed. */
    private static final Map<String, String> NEEDS = Map.ofEntries(
            Map.entry("LandBelowSodiumMixin", "sodium"),
            Map.entry("LandBelowIrisMixin", "iris"),
            Map.entry("CreateSkyShaderMixin", "createsky"),
            Map.entry("CreateSkyFrameMixin", "createsky"),
            Map.entry("McaVillageFoundingMixin", "mca"),
            Map.entry("VoiceGroupHudMixin", "voicechat"),
            Map.entry("UltimineHudMixin", "ftbultimine"),
            Map.entry("CameraViewfinderMixin", "camera"),
            Map.entry("ColorfulHeartsMaxMixin", "colorfulhearts"),
            Map.entry("ColorfulHeartsDrawMixin", "colorfulhearts"),
            Map.entry("CreateReachMixin", "create"),
            Map.entry("IronsSpellsTurnMixin", "irons_spellbooks"));

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        String needs = NEEDS.get(simple);
        if (needs != null && !loaded(needs)) return false;
        List<String> replacers = REPLACED_BY.get(simple);
        if (replacers == null) return true;
        for (String mod : replacers) {
            if (loaded(mod)) {
                System.out.println("[heroesevolved] leaving out " + simple + ": " + mod + " replaces " + targetClassName);
                return false;
            }
        }
        return true;
    }

    private static boolean loaded(String mod) {
        try {
            var mods = FMLLoader.getLoadingModList();
            return mods != null && mods.getModFileById(mod) != null;
        } catch (Throwable broken) {
            return false;
        }
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
