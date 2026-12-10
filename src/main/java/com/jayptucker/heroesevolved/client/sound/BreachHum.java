package com.jayptucker.heroesevolved.client.sound;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.BreachViewClient;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * The hum an open breach makes (December 2026, the user's own {@code sfx_breach_loop_01}, made by
 * tools/prepare-breach-loop.py): one loop from each mouth this client is shown ({@link BreachViewClient}), heard about
 * sixteen blocks off and fading with distance. It swells in as the mouth opens, follows it while a keyed breach still
 * turns, and fades out as the tear shuts.
 *
 * <p>The sound engine can drop a hum without stopping it (leaving a world stops every sound; a full channel pool or
 * another mod can refuse it), so a hum the engine no longer plays counts as gone, and leaving forgets them all: a kept
 * one once silenced its mouth's id for good.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BreachHum extends AbstractTickableSoundInstance {
    /** Full level: noticeable beside a mouth, never louder than the cast. Heard up to 16 blocks off (linear). */
    private static final float LEVEL = .7F;
    /** Ticks to swell in and to fade out. */
    private static final float FADE_IN = 12, FADE_OUT = 8;
    private static final Map<Integer, BreachHum> PLAYING = new HashMap<>();

    private final int view;
    private float level;

    private BreachHum(int view, Vec3 at) {
        super(ModSounds.VIBE_BREACH_LOOP.get(), SoundSource.PLAYERS, RandomSource.create());
        this.view = view;
        looping = true;
        delay = 0;
        volume = 0;
        attenuation = Attenuation.LINEAR;
        x = at.x;
        y = at.y;
        z = at.z;
    }

    /** Starts the hum of mouth {@code view} at {@code at}, unless it is already humming. */
    public static void start(int view, Vec3 at) {
        var sounds = Minecraft.getInstance().getSoundManager();
        BreachHum hum = PLAYING.get(view);
        // A hum the engine no longer plays (dropped without being stopped) is replaced; its own tick removes only itself.
        if (hum != null && !hum.isStopped() && sounds.isActive(hum)) return;
        hum = new BreachHum(view, at);
        PLAYING.put(view, hum);
        sounds.play(hum);
    }

    /** Leaving a world or server: every hum stops with it (the engine stops all sounds), and the next world's ids are new. */
    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        PLAYING.clear();
    }

    @Override public boolean canStartSilent() { return true; }

    @Override public void tick() {
        Vec3 at = BreachViewClient.openMouth(view);
        if (at != null) {
            x = at.x;
            y = at.y;
            z = at.z;
            level = Math.min(1, level + 1 / FADE_IN);
        } else {
            level -= 1 / FADE_OUT;
            if (level <= 0) {
                PLAYING.remove(view, this);
                stop();
                return;
            }
        }
        volume = LEVEL * level * level;
    }
}
