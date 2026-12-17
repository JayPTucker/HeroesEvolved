package com.jayptucker.heroesevolved.gifted;

/**
 * A renegade's fight in numbers ({@link RenegadeFight}), read by the server, the drawing ({@code GiftArt}), the boss bar
 * and the tests alike. A renegade is a mini-boss with the bosses skill's rules scaled to a mob of a hundred-odd health:
 * phases at set health, a ward that powers break, caps on what one blow or one second can take, falloff for blows from
 * far off, a leash to its village and party scaling by the fighters' powers and levels.
 */
public final class RenegadeGeometry {
    private RenegadeGeometry() {}

    // ---- Its body ----
    /** A turned person carries the whole of their gift: this much again of their health (twice in all). */
    public static final double HEALTH_BONUS = 1.0;

    // ---- Phases ----
    /** Below this share of its health it is unbound (phase 2): its signature, its patterns, and its ward forms. */
    public static final float PHASE_TWO = .65F;
    /** Below this it falters ({@link SiegeGeometry#MERCY_HEALTH}); unreached when the falter ends, it is breaking (phase 3). */
    public static final float PHASE_THREE = SiegeGeometry.MERCY_HEALTH;
    /** Each phase change: a shove that clears the ground round it and a breath of resistance. */
    public static final double SHOVE = 5;
    public static final int PHASE_GUARD = 40;
    /** Phase 3 casts this much sooner again. */
    public static final float BREAKING_REST = .6F;

    // ---- The ward: a shield lock (BossLocks.Lock.SHIELD) ----
    /** The ward holds this share of its maximum health; while it stands no blow reaches the body. */
    public static final float WARD_SHARE = .15F;
    /** Broken, it reels this long, open (staggered: a quarter more damage, and the person inside can be reached). */
    public static final int WARD_STAGGER = 50;

    // ---- The beheading (Beheading): the one finisher, for a renegade with Regeneration ----
    /** At or under this share of its health its neck is open: a full swing of a blade takes its head (its falter's line). */
    public static final float BEHEAD_HEALTH = SiegeGeometry.MERCY_HEALTH;
    /** How full a swing must be (vanilla's attack strength, 0 to 1): a flurry of taps doesn't take a head. */
    public static final float BEHEAD_SWING = .9F;
    /** Its neck: this far under its eyes (the head's pivot on an illager, a villager or a player-like body). */
    public static final double NECK_BELOW_EYES = .12;

    /** Where {@code body}'s neck is, standing at {@code feet}: the server's cut and the drawing's line are one place. */
    public static net.minecraft.world.phys.Vec3 neck(net.minecraft.world.entity.Entity body, net.minecraft.world.phys.Vec3 feet) {
        return feet.add(0, body.getEyeHeight() - NECK_BELOW_EYES, 0);
    }

    // ---- Caps (Cataclysm's anti-burst, sized for a mini-boss) ----
    /** No single blow takes more than this share of its maximum health (but a cap is never under {@link #HIT_CAP_MIN}). */
    public static final float HIT_CAP = .07F, HIT_CAP_MIN = 6;
    /** No more than this share in any {@link #SECOND} ticks: at the very least about eight seconds of blows a phase. */
    public static final float SECOND_CAP = .12F;
    public static final int SECOND = 20;
    /** Blows from further than {@link #FALLOFF_FULL} blocks weaken, and from {@link #FALLOFF_NONE} do nothing. */
    public static final double FALLOFF_FULL = 24, FALLOFF_NONE = 40;
    /** This share of each of its blows passes armour. */
    public static final float PIERCE = .3F;

    // ---- Leash ----
    /** It never strays further than this from its bell: past it, it drops its foe and goes home. */
    public static final double LEASH = 56;
    /**
     * With nobody to fight and this far from home for {@link #LEASH_IDLE} ticks, it steps home through its gift, if that
     * gift teleports ({@link MobMoves#teleports}); otherwise it walks.
     */
    public static final double HOME = 28;
    public static final int LEASH_IDLE = 200;

    // ---- Reaching a climber ----
    /** A foe this far above it that it can't walk to, for {@link #DRAG_AFTER} ticks, is dragged down. */
    public static final double DRAG_ABOVE = 3;
    public static final int DRAG_AFTER = 40, DRAG_WINDUP = 14, DRAG_COOLDOWN = 160;
    public static final double DRAG_REACH = 20;

    // ---- Party scaling (combat/BossScaling) ----
    /** The Power Level a renegade of each rarity is tuned for: fighters above it count for more, below it for less. */
    public static int baseline(Rarity rarity) {
        return switch (rarity) { case UNCOMMON -> 2; case RARE -> 5; case EPIC -> 9; case MYTHIC -> 13; };
    }
    /** Fighters count within this distance. */
    public static final double PARTY_REACH = 32;
}
