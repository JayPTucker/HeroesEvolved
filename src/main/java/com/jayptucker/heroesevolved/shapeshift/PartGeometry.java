package com.jayptucker.heroesevolved.shapeshift;

import net.minecraft.util.Mth;

/** Every reach, time and size of Shapeshifting's parts, read by the server and by the art. */
public final class PartGeometry {
    private PartGeometry() {}

    // ---- Changing
    /** It rolls down the limb in this many ticks, and off again in this many; the blow lands as it arrives. */
    public static final int GROWS = 6, SHRINKS = 6, HITS = 4;
    /** How long a part you haven't kept stays, how long it's fresh, and fresh with Ambush Shift. */
    public static final int SHOWN = 34, FRESH = 20, AMBUSH = 40;
    public static final double FRESH_HITS = 1.5;
    /** How many at once, at Levels 1, 10 and 20. */
    public static int room(int level) { return level >= 20 ? 3 : level >= 10 ? 2 : 1; }
    /** What one you're keeping costs, a second. */
    public static final double KEEPS = .5;

    // ---- Menagerie
    /** Fresh blows that fill the glow, how long it's safe, how long you're a chicken, and how long nothing can hurt it. */
    public static final int GLOWS = 8, MENAGERIE = 160, CHICKEN = 80, EGGSHELL = 40;

    // ---- The keys
    public static final double ARM = 4.4, TENTACLE = 8, LONG_ARM = 12, SWEEP = 2.9, CLEVER = 5, OVER = 5;
    public static final int SWEEPS = 9, SECOND_ARM = 5, REELS = 16, OVERS = 6, LANDS = 5;
    public static final double LEAP = .98, LEAP_UP = .62, PINS = 2, KICK = 3.6, TRAMPLES = 1.5;
    public static final int GALLOP = 80, PAWS = 200, PINNED = 30, CAT = 80;
    /** Birds of a Feather: how many flaps, how high one goes, how long a glide lasts after the last of them, and how fast it is. */
    public static final int FLAPS = 3, GLIDE = 200;
    public static final double FLAP_UP = .68, GLIDES = .5, SINKS = .11;
    public static final double GALLOPS = .75, HOOVES = .45, SPRINGS_JUMP = .36;
    public static final int SHUTS = 24, THROUGH = 14, BLENDS = 400, ROLLS = 44, SPINES_AGAIN = 10;
    public static final double SPIKES = 1.7, THROUGH_SPEED = .95, BLEND_SEEN = 8, ROLL_SPEED = .8, BOUNCE = 3, BESIDE = 4;
    public static final float KEPT_HIDE = 2 / 3F;
    public static final double BITE = 4.2, SHRIEK = 6, RAM = 11, RAM_SPEED = 1.05, RAM_WIDE = 1.35, VOICE = 24, SENSES = 24;
    public static final int GRIPS = 22, RINGS = 30, FOLLOWS = 200, LOUD = 80, FRIGHT = 60, FRIGHT_PLAYER = 10, FRIGHT_AGAIN = 240;
    public static double dive(double fell) { return Math.min(6, 2.6 + fell / 5); }
    public static final double STEP_BEHIND = 8;
    public static final int FACE_TO_FACE = 40, GLANCE = 12, MIXED = 400;

    // ---- With a friend ({@link Partners})
    /** How long before either happens again; Here Be Dragons: how long, when the fire starts, how far, what each quarter second does, and the flaps. */
    public static final int PARTNERS = 600, DRAGON = 110, DRAGON_BREATHES = 10;
    public static final double DRAGON_REACH = 12, DRAGON_BURNS = 1.8, DRAGON_UP = .5, DRAGON_FLAP = .34, DRAGON_BIG = .3;
    /** Something in the Water: how long, how near they've to be to get in, how fast it takes them, how far out of it they come, and how soon again. */
    public static final int SWIMS = 160, BITES_AGAIN = 12, SAME_AGAIN = 30;
    public static final double INTO_WATER = 2.6, SWIM_SPEED = 1.4, FROM_WATER = 3.4, LEFT_BEHIND = 14;
    /** The dragon's mouth: out at the end of the neck, wherever they look ({@code client/PartModel.dragon}). */
    public static net.minecraft.world.phys.Vec3 mouth(net.minecraft.world.entity.player.Player p, float partial) {
        net.minecraft.world.phys.Vec3 aim = p.getViewVector(partial), up = p.getUpVector(partial);
        return p.getEyePosition(partial).add(aim.scale(1.6)).add(up.scale(.34));
    }

    // ---- The tree
    public static final int LENT = 400, NOTES_HEAL = 6, TASTE_AGAIN = 30, WEAPONS = 60;
    public static final double LEND = 12, NOTES = 96, HERD = 16;

    /** Where on them a blow from {@code from} lands. */
    public static net.minecraft.world.phys.Vec3 on(net.minecraft.world.entity.LivingEntity t, net.minecraft.world.phys.Vec3 from) { return com.jayptucker.heroesevolved.regeneration.RegenGeometry.on(t, from); }

    /** How much of a part is there, {@code age} ticks after it started and {@code left} before it's gone: it goes past, a bit, and settles. */
    public static float there(float age, float left) {
        float in = Mth.clamp(age / GROWS, 0, 1), out = Mth.clamp(left / SHRINKS, 0, 1);
        float k = 1 - (1 - in) * (1 - in) * (1 - in);
        return Math.min(k * (1 + .16F * Mth.sin(in * Mth.PI)), out * out * (3 - 2 * out));
    }
}
