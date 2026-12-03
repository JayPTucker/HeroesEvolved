package com.jayptucker.heroesevolved.client;

import net.minecraft.client.KeyMapping;

import java.util.Arrays;
import java.util.function.IntConsumer;

/**
 * Spots a key pressed a set number of times in quick succession, read from the player's own key bindings once a client
 * tick. Pressing a different key of the set in between starts the count again. Fighting-style dodges take three
 * presses (a double tap of A or D happened by accident while strafing; Trello, November 2026), Flight's Barrel Roll two.
 */
final class KeyTaps {
    private final int window, presses;
    private final boolean[] wasDown;
    private final long[] lastPress;
    private final int[] count;

    /**
     * @param presses how many presses make a tap
     * @param window  the most ticks apart two presses in a row can be and still count
     */
    KeyTaps(int keys, int presses, int window) {
        this.window = window;
        this.presses = presses;
        wasDown = new boolean[keys];
        lastPress = new long[keys];
        count = new int[keys];
    }

    void reset() {
        Arrays.fill(wasDown, false);
        Arrays.fill(count, 0);
    }

    /** Reads the keys and calls {@code tapped} with the index of each one just tapped the full number of times. */
    void poll(KeyMapping[] keys, long now, IntConsumer tapped) {
        for (int i = 0; i < keys.length; i++) {
            boolean down = keys[i].isDown();
            if (down && !wasDown[i]) press(i, now, tapped);
            wasDown[i] = down;
        }
    }

    /** One press of key {@code i} at {@code now}. */
    void press(int i, long now, IntConsumer tapped) {
        boolean inTime = count[i] > 0 && now - lastPress[i] <= window && now >= lastPress[i];
        count[i] = inTime ? count[i] + 1 : 1;
        lastPress[i] = now;
        if (count[i] >= presses) {
            tapped.accept(i);
            count[i] = 0;
        }
        for (int j = 0; j < count.length; j++) if (j != i) count[j] = 0;
    }
}
