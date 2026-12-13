package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Numbers the server and {@code ShapeArt} share, so the plates and the body agree. A morph is one timeline from 0 to 1:
 * the plates close over the old body up to {@link #COVERED}, the body underneath is swapped at {@link #SWAP} while
 * the shell eases to its new size, and from {@link #SHED} the plates flip open and fall away from the feet up.
 */
public final class ShapeshiftGeometry {
    public static final int MORPH_TICKS = 18, BIG_MORPH_TICKS = 26;
    public static final float COVERED = .42F, SWAP = .5F, SHED = .58F;

    private ShapeshiftGeometry() {}

    /** How long a change between these two bodies takes: big bodies take longer to cover. */
    public static int morphTicks(EntityDimensions from, EntityDimensions to) {
        float height = Math.max(from.height(), to.height()), width = Math.max(from.width(), to.width());
        return height > 2.2F || width > 1.2F ? BIG_MORPH_TICKS : MORPH_TICKS;
    }

    /** Whether a form keeps hands: people, villagers, illagers, piglins, zombies, skeletons, endermen, witches and vexes. */
    public static boolean handed(Entity e) {
        return e instanceof Player || e instanceof AbstractVillager || e instanceof AbstractIllager || e instanceof AbstractPiglin
                || e instanceof Zombie || e instanceof AbstractSkeleton || e instanceof EnderMan || e instanceof Witch || e instanceof Vex;
    }

    /** How far Lunge reaches, before Natural Weapons. */
    public static final double LUNGE_REACH = 4;
    /** How long a zombie's grab holds, and the warden's and the guardian's windups. */
    public static final int GRAB_TICKS = 40, SONIC_WINDUP = 10, GAZE_WINDUP = 20;
    public static final double SONIC_RANGE = 15, GAZE_RANGE = 14;

    /**
     * Empty Skin (Infiltrator, December 2026): how long the skin hangs loose waiting for a blow, how long the attacker is
     * confused (a boss for {@code SKIN_BOSS_DAZE}), how close it must be for you to step out behind it (from farther, a
     * shot, you step aside), and how far behind it and how far aside you step.
     */
    public static final int SKIN_TICKS = 30, SKIN_DAZE = 40, SKIN_BOSS_DAZE = 20;
    public static final double SKIN_BEHIND_REACH = 8, SKIN_BEHIND = 1.2, SKIN_ASIDE = 3;
    /** How long the empty skin a blow struck stays on the ground, caving in, while you close up where you stepped out. */
    public static final int SKIN_SLIP_TICKS = 24;

    /**
     * Feral Hand (Beast, December 2026): how far the hand reaches, how long the next press waits, the three strikes
     * (claw, horn, jaw), how hard the horn throws, and how long the jaw holds.
     */
    public static final double FERAL_REACH = 4, FERAL_THROW = 1.1;
    public static final int FERAL_WINDOW = 40, FERAL_STRIKES = 3, FERAL_HOLD = 20;
    /** Ticks the hand takes to reach its target (the drawing's arm, and the flash where it strikes). */
    public static final int FERAL_REACHED = 2;
    /** One Feral Hand strike's damage at a tier: 2 + half a point a tier. */
    public static float feralDamage(int tier) { return 2 + .5F * tier; }

    /**
     * Pecking Order (Identity, December 2026): how far it reaches, how many ticks the plates fly from the hand before they
     * close over the creature (the server changes it then, as the drawing lands), how long it stays a chicken, and how
     * long a player (never changed) or a boss is only confused.
     */
    public static final double PECK_RANGE = 10;
    public static final int PECK_FLIGHT = 6, PECK_TICKS = 100, PECK_PLAYER = 40, PECK_BOSS = 20;
    /** How many plates a Pecking Order throws. */
    public static final int PECK_PLATES = 9;

    /**
     * The main arm's shoulder joint (1.375 up, 1.17 crouching, 0.3125 out from the body's yaw), for anything that leaves
     * the hand: a lengthening arm has to start where the arm is.
     */
    public static Vec3 shoulder(Player player, float partial) {
        return BodyAnchors.mainShoulder(player, partial, true);
    }

    /** Sends a piece to one viewer only. */
    public static void showTo(ServerPlayer viewer, Piece piece, Vec3 from, Vec3 to, float scale, Entity bound) {
        PacketDistributor.sendToPlayer(viewer, new SetPiecePayload(piece.ordinal(), from, to, scale,
                bound == null ? -1 : bound.getId(), viewer.getRandom().nextInt(), 0));
    }
}
