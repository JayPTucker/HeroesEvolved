package com.jayptucker.heroesevolved.endgame;

import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * What a client needs to draw the tower crystals' part in the fight (SpireArt, SealBossBar).
 *
 * @param tops     the middle of each linked pillar's flat top
 * @param feet     the foot of each one's updraft
 * @param states   each one's crystal ({@link SpireGeometry#DOMED} and on)
 * @param together the boss's clock when the broken one of the two forms again, or -1 while both stand or neither does
 * @param window   how long that was from the start
 * @param standing how many tower crystals still mend the Dragon, the linked ones among them
 */
public record SpireView(List<Vec3> tops, List<Vec3> feet, List<Integer> states, int together, int window, int standing) {
    public static final SpireView EMPTY = new SpireView(List.of(), List.of(), List.of(), -1, 1, 0);
    public int state(int i) { return i < states.size() ? states.get(i) : SpireGeometry.NONE; }
}
