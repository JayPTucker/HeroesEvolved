package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.village.overload.OverloadGeometry;

/**
 * A renegade siege's numbers, read by the server ({@link Renegades}) and the drawing ({@code GiftArt}) alike, so the
 * ring closing on a marked villager closes exactly as the blow becomes possible, and the flash of a renegade brought
 * back hides the body changing.
 */
public final class SiegeGeometry {
    private SiegeGeometry() {}

    /** The Mark: when its turn comes the renegade marks one of its village, and a ring closes on them this long. */
    public static final int MARK_TICKS = 160;
    /** The ring starts this wide round the marked villager's feet... */
    public static final float MARK_RING = 3.2F;
    /** ...and closes to this (it hugs their feet) as the blow becomes allowed. */
    public static final float MARK_CLOSED = .45F;
    /** The mark is re-sent this often; each copy lives {@code Piece.GIFT_MARK.ticks}, so the copies overlap. */
    public static final int MARK_EVERY = 10;
    /** A player this close to the marked villager when the ring closes stands in the way: the renegade turns on them. */
    public static final double GUARD_REACH = 2.5;
    /** The marked villager this far from the renegade when the ring closes has been got away. */
    public static final double ESCAPE = 32;
    /** Closed, and still not taken after this long: it loses them and marks someone else. */
    public static final int MARK_HUNT = 600;

    /** Below this share of its health a renegade falters, and the person inside can be reached. */
    public static final float MERCY_HEALTH = .3F;
    /** How long it falters the first time it drops that low. */
    public static final int FALTER_TICKS = 80;
    /** Ticks of reaching it alone (a telepath, the same power or an Empathic Mimic counts double). */
    public static final int MERCY_TICKS = 60;
    /** Reaching it means crouching this close; a telepath reaches from {@link #MIND_REACH} if they can see it. */
    public static final double MERCY_REACH = 3;
    public static final double MIND_REACH = OverloadGeometry.MIND_REACH;
    /** With nobody reaching, the reach slips back at this share of the rate. */
    public static final float MERCY_SLIP = .5F;
    /** A renegade brought back: the crown shatters, a ring of gold climbs it, and under the flash at this tick it is a villager again. */
    public static final int RETURN_TICKS = 14;

    /** How far the mark has closed, 0 to 1, {@code age} ticks after it was set. */
    public static float closed(float age) { return Math.clamp(age / MARK_TICKS, 0, 1); }

    /** The mark ring's radius when it has closed {@code k} of the way. */
    public static float ring(float k) { return MARK_CLOSED + (MARK_RING - MARK_CLOSED) * (1 - Math.clamp(k, 0, 1)); }
}
