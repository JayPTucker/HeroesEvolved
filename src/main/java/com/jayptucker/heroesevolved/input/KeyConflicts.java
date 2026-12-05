package com.jayptucker.heroesevolved.input;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.gui.screen.KeyConflictScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Key clashes: when a player presses one of our keys and another action (Minecraft's or another mod's) is bound to the
 * same key, both fire (NeoForge clicks every active mapping on a key). The first such press opens
 * {@link KeyConflictScreen}, which frees the key for us, moves our key, or keeps both and stops asking about that pair.
 * Neither action fires on that press: we drain the clicks and release the keys before the tick reads them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class KeyConflicts {
    private KeyConflicts() {
    }

    /** Whether two bound mappings fire together on one press: one key, overlapping contexts, compatible modifiers. */
    public static boolean clash(KeyMapping a, KeyMapping b) {
        if (a == b || a.isUnbound() || b.isUnbound() || !a.getKey().equals(b.getKey())) return false;
        if (!a.getKeyConflictContext().conflicts(b.getKeyConflictContext())
                && !b.getKeyConflictContext().conflicts(a.getKeyConflictContext())) return false;
        KeyModifier ma = a.getKeyModifier(), mb = b.getKeyModifier();
        // In play, a plain binding also fires while a modifier is held (Shift+E still opens the inventory).
        return ma == mb || ma == KeyModifier.NONE || mb == KeyModifier.NONE;
    }

    /** Every other action that fires with {@code ours}, leaving out the pairs the player chose to keep. */
    public static List<KeyMapping> rivals(KeyMapping ours) {
        List<KeyMapping> rivals = new ArrayList<>();
        Minecraft mc = Minecraft.getInstance();
        if (mc.options == null || ours.isUnbound()) return rivals;
        List<? extends String> kept = ClientVisualSettings.KEPT_KEY_CLASHES.get();
        for (KeyMapping other : mc.options.keyMappings)
            if (clash(ours, other) && !kept.contains(pair(ours, other))) rivals.add(other);
        return rivals;
    }

    /** How a kept pair is remembered: both names and the shared key, so moving either asks again. */
    public static String pair(KeyMapping ours, KeyMapping other) {
        return ours.getName() + "|" + other.getName() + "|" + ours.getKey().getName();
    }

    /** Keep both actions on the shared key and stop asking about these pairs. */
    public static void keepBoth(KeyMapping ours, List<KeyMapping> rivals) {
        List<String> kept = new ArrayList<>(ClientVisualSettings.KEPT_KEY_CLASHES.get());
        for (KeyMapping other : rivals) if (!kept.contains(pair(ours, other))) kept.add(pair(ours, other));
        ClientVisualSettings.KEPT_KEY_CLASHES.set(kept);
        ClientVisualSettings.SPEC.save();
    }

    /** Free the key for ours: every rival becomes unbound ("none"), as the Controls screen's Reset to none would. */
    public static void unbindRivals(List<KeyMapping> rivals) {
        Minecraft mc = Minecraft.getInstance();
        for (KeyMapping other : rivals) {
            other.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
            mc.options.setKey(other, InputConstants.UNKNOWN);
        }
        KeyMapping.resetMapping();
        mc.options.save();
    }

    /** Move ours to a new key (with whatever modifier is held, unless the new key is itself a modifier). */
    public static void rebind(KeyMapping ours, InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        KeyModifier modifier = KeyModifier.isKeyCodeModifier(key) ? KeyModifier.NONE
                : KeyModifier.getActiveModifiers().stream().findFirst().orElse(KeyModifier.NONE);
        ours.setKeyModifierAndCode(modifier, key);
        mc.options.setKey(ours, key);
        KeyMapping.resetMapping();
        mc.options.save();
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(InputConstants.getKey(event.getKey(), event.getScanCode()));
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Post event) {
        if (event.getAction() == GLFW.GLFW_PRESS) pressed(InputConstants.Type.MOUSE.getOrCreate(event.getButton()));
    }

    /** A press in play: if it was one of our keys and another action shares it, ask once instead of firing both. */
    static void pressed(InputConstants.Key key) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !ClientVisualSettings.KEY_CLASH_PROMPT.get()) return;
        for (KeyMapping ours : ModKeyMappings.all()) {
            if (!ours.isActiveAndMatches(key)) continue;
            List<KeyMapping> rivals = rivals(ours);
            if (rivals.isEmpty()) continue;
            // Nothing fires on the press that asks: release both before the tick reads them.
            release(ours);
            rivals.forEach(KeyConflicts::release);
            mc.setScreen(new KeyConflictScreen(ours, rivals));
            return;
        }
    }

    private static void release(KeyMapping mapping) {
        while (mapping.consumeClick()) {
            // drained
        }
        mapping.setDown(false);
    }
}
