package com.jayptucker.heroesevolved.conjure;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * The numbers the server and the drawing share for coats and conjured armour, so a piece snaps onto the body on the
 * tick the server gives it its protection, and a coat closes over the tool as its bonus starts.
 */
public final class ConjureGeometry {
    private ConjureGeometry() {}

    /** Ticks a coat takes to close over the tool: the gesture's sweep, the coat's fade-in and the server's start agree. */
    public static final int COAT = 8;
    /** Ticks a coat's gesture is shown. */
    public static final int COAT_GESTURE = 16;

    /** Armour pieces in the order they form, from the ground up: feet, legs, chest, head. */
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
    /** The tick after the cast each piece lands on the body, in {@link #SLOTS} order. */
    private static final int[] ARRIVE = {7, 11, 15, 19};
    /** Ticks a piece's seam glows after it lands. */
    public static final int FLASH = 7;
    /** Ticks the armour gesture is shown: the hands drawn in, then flung down as the pieces climb. */
    public static final int ARMOR_GESTURE = 24;
    /** Ticks a broken piece takes to grow back while the armour is kept up. */
    public static final int REGROW = 100;

    /** The tick piece {@code index} lands, counted from the cast. */
    public static int arrive(int index) { return ARRIVE[Math.clamp(index, 0, ARRIVE.length - 1)]; }

    /** The last piece lands by here. */
    public static int formed() { return ARRIVE[ARRIVE.length - 1]; }

    public static int index(EquipmentSlot slot) {
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) return i;
        return -1;
    }

    /** Where on the body piece {@code index} sits, as a fraction of the body's height. */
    public static double height(int index) {
        return switch (index) {
            case 0 -> .07;
            case 1 -> .36;
            case 2 -> .62;
            default -> .9;
        };
    }

    /** The middle of piece {@code index} on {@code body}. */
    public static Vec3 at(LivingEntity body, int index, float partial) {
        return body.getPosition(partial).add(0, body.getBbHeight() * height(index), 0);
    }

    /**
     * The piece a blow lands on, from how high it struck: the head above the neck, the chest above the waist, the legs
     * above the shins, the feet below. {@code from} null (no place to judge by) is the chest.
     */
    public static int struck(LivingEntity body, Vec3 from) {
        if (from == null) return 2;
        double y = (from.y - body.getY()) / Math.max(.1, body.getBbHeight());
        return y > .8 ? 3 : y > .5 ? 2 : y > .16 ? 1 : 0;
    }

    /** The hand that holds the tool (or casts): the shoulder, then half a block along the look. */
    public static Vec3 hand(LivingEntity body, float partial, boolean main) {
        return BodyAnchors.mainShoulder(body, partial, main).add(body.getViewVector(partial).scale(.5));
    }
}
