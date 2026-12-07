package com.jayptucker.heroesevolved.client;

import net.minecraft.client.KeyMapping;

import java.util.Arrays;
import java.util.function.IntConsumer;

/**
 * The Movement key (Left Alt unless rebound, {@code input/ModKeyMappings.MOVEMENT}) held with a direction, read from the
 * player's own key bindings once a client tick. It fires once as the two come together, in either order (Alt then A, or
 * A then Alt), and not again until one of them is let go. Fighting-style dodges and Flight's Barrel Roll and backflip
 * use it; they were tapped keys before (three presses, or two for the roll), which a strafing player set off by accident
 * and a quick one could not always land (December 2026).
 */
final class KeyChord {
    private final boolean[] wasDown;

    KeyChord(int keys) {
        wasDown = new boolean[keys];
    }

    void reset() {
        Arrays.fill(wasDown, false);
    }

    /** Reads the keys and calls {@code fired} with the index of each direction that has just joined {@code modifier}. */
    void poll(KeyMapping modifier, KeyMapping[] keys, IntConsumer fired) {
        boolean held = !modifier.isUnbound() && modifier.isDown();
        for (int i = 0; i < keys.length; i++) {
            boolean down = held && keys[i].isDown();
            if (down && !wasDown[i]) fired.accept(i);
            wasDown[i] = down;
        }
    }
}
