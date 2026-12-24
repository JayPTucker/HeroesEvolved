package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossScaling;
import net.minecraft.util.Mth;

/**
 * What the End's two bosses do about a crowd (the user, December 23, 2026: "we need him to be difficult. We may have 6 people
 * fighting him and the ender dragon", after six of them found two earlier bosses "a piece of cake"). Every boss's health grows
 * with its party ({@link BossScaling}), but one body still only strikes one of them at a time, so each of six had long quiet
 * spells and the damage caps, which are shares of its health, were filled by any two of them. Here everything that a crowd
 * makes easy grows with how many are on their feet: how much it takes to bring down, how little of that a second can take, how
 * hard its blows land and how soon the next one comes. One or two of them meet very nearly the fight they always did, and it
 * eases while any of them are away on the refuge.
 */
public final class Crowd {
    private Crowd() {}

    /** Up to this many it is nobody's crowd; from this many it is all of one. */
    public static final int FEW = 2, ALL = 6;
    /** How much of a crowd {@code fighters} are, 0 to 1. */
    public static float press(int fighters) { return Mth.clamp((fighters - FEW) / (float) (ALL - FEW), 0, 1); }

    /** Health for a party whose strengths add up to {@code weight}: four fifths again for each fighter's worth past the first. */
    public static final float EACH = 0.8F, MOST = 8;
    public static float health(float weight) { return weight <= 1 ? BossScaling.healthScale(weight) : Math.min(MOST, 1 + EACH * (weight - 1)); }

    /** The most of its health one blow may take, and one second, of a full crowd's: a flawless fight by six lasts 80 seconds of nothing but hitting it. */
    public static final float HIT_CAP = 0.02F, SECOND_CAP = 0.0125F;
    public static float hitCap(float alone, int fighters) { return Mth.lerp(press(fighters), alone, Math.min(alone, HIT_CAP)); }
    public static float secondCap(float alone, int fighters) { return Mth.lerp(press(fighters), alone, Math.min(alone, SECOND_CAP)); }

    /** Its blows: the Dragon's up to a quarter harder, Sylar's up to twice as hard (his land on one or two, the Dragon's on everybody). */
    public static final float BLOWS = 0.25F, CUTS = 1;
    public static float blows(int fighters) { return 1 + BLOWS * press(fighters); }
    public static float cuts(int fighters) { return 1 + CUTS * press(fighters); }

    /**
     * How many different people must land a charged blow on him to break one move off: any one of six is always ready with one,
     * so none of his slower moves ever happened. Alone or in two, one is enough; more than that need two thirds of them on him.
     */
    public static int together(int fighters) { return fighters <= FEW ? 1 : (fighters * 2 + 2) / 3; }
    /** What his guard is worth, over what it is to one or two: they all wear it at once, and he was on his knees every half minute. */
    public static float guard(int fighters) { return 1 + 0.7F * press(fighters); }

    /** What is left of any pause between its moves, and of its breath after one (which is the players' turn, so more of it is). */
    public static final float REST = 0.45F, BREATH = 0.25F;
    public static int rest(int ticks, int fighters) { return Math.round(ticks * (1 - REST * press(fighters))); }
    public static int breath(int ticks, int fighters) { return Math.round(ticks * (1 - BREATH * press(fighters))); }
}
