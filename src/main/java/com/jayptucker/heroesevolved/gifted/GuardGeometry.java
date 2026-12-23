package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * The numbers a gifted mob's guard and its drawing share ({@link Guards}, {@code client/effects/setpiece/GuardArt}): what each of
 * the old powers does about a blow, how big it stands, and how long.
 */
public final class GuardGeometry {
    /**
     * What a power does about a blow.
     * <ul>
     *   <li>WALL: something solid stands up between them. It stops whatever comes from in front of it, until it is broken or
     *   walked round.</li>
     *   <li>SHIELD: something closes all round it, and stops everything until it is broken.</li>
     *   <li>ASIDE: it isn't there any more.</li>
     *   <li>CATCH: the blow is caught in the air, and comes back.</li>
     *   <li>BURST: it takes half the blow, and throws everyone near it off.</li>
     *   <li>HEAL: the wound closes again, unless it is struck once more before it has.</li>
     * </ul>
     */
    public enum Kind { WALL, SHIELD, ASIDE, CATCH, BURST, HEAL }

    /** The wall: how far in front of it, how wide to either side of its middle, how high and thick, how long it stands. */
    public static final double WALL_OUT = 1.45, WALL_HALF = 1.7, WALL_HIGH = 2.7, WALL_THICK = .24;
    public static final int WALL_STANDS = 80, SHIELD_STANDS = 60;
    /** Ticks a guard takes to stand up (it stops blows from the first), and to go down again at the end of its time. */
    public static final int RISES = 6, SINKS = 8;
    /** The shield's radius past half its body's height. */
    public static final double SHIELD_PAST = .45;
    /** How far round it a burst throws, and how long it gathers. */
    public static final double BURST = 3.4;
    public static final int BURST_GATHERS = 14, RETURN_GATHERS = 14;
    /** How long after a wound it closes, and how much of it does. */
    public static final int CLOSES = 50;
    public static final float CLOSED = .6F;

    private static final Map<ResourceLocation, Kind> KINDS = new HashMap<>();
    static {
        for (ResourceLocation p : new ResourceLocation[] {ModAbilities.CRYOKINESIS_ID, ModAbilities.PHASING_ID, ModAbilities.MATTER_ASSEMBLY_ID}) KINDS.put(p, Kind.WALL);
        for (ResourceLocation p : new ResourceLocation[] {ModAbilities.INVISIBILITY_ID, ModAbilities.HYDROKINESIS_ID, ModAbilities.RADIATION_ID, ModAbilities.SHAPESHIFTING_ID}) KINDS.put(p, Kind.SHIELD);
        for (ResourceLocation p : new ResourceLocation[] {ModAbilities.SUPERSPEED_ID, ModAbilities.TIME_MANIPULATION_ID, ModAbilities.FLIGHT_ID, ModAbilities.TELEPATHY_ID, ModAbilities.VIBE_ID}) KINDS.put(p, Kind.ASIDE);
        for (ResourceLocation p : new ResourceLocation[] {ModAbilities.ELECTROKINESIS_ID, ModAbilities.PYROKINESIS_ID, ModAbilities.QUAKE_ID, ModAbilities.SONIC_RESONANCE_ID, ModAbilities.AMPLIFICATION_ID}) KINDS.put(p, Kind.BURST);
        KINDS.put(ModAbilities.TELEKINESIS_ID, Kind.CATCH);
        KINDS.put(ModAbilities.REGENERATION_ID, Kind.HEAL);
    }

    private GuardGeometry() {}

    /** What {@code power} does about a blow; null for one that has no answer (the new powers, Empathic Mimicry itself). */
    public static Kind kind(ResourceLocation power) { return KINDS.get(power); }

    /** The middle of a shield round a body {@code high} blocks tall standing at {@code feet}, and its radius. */
    public static Vec3 shieldAt(Vec3 feet, double high) { return feet.add(0, high * .5, 0); }
    public static double shieldRadius(double high) { return high * .5 + SHIELD_PAST; }

    /**
     * Whether a wall whose foot is at {@code wall}, facing {@code faces} (level, away from whoever it guards), stands between
     * {@code from} and {@code to}.
     */
    public static boolean between(Vec3 wall, Vec3 faces, Vec3 from, Vec3 to) {
        double a = from.subtract(wall).dot(faces), b = to.subtract(wall).dot(faces);
        if (a <= 0 || b >= 0) return false;
        Vec3 at = from.lerp(to, a / (a - b)).subtract(wall);
        return Math.abs(at.x * -faces.z + at.z * faces.x) <= WALL_HALF && at.y >= -1 && at.y <= WALL_HIGH;
    }
}
