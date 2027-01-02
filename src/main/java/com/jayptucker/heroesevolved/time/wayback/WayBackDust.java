package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.hazard.HazardDamage;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.time.intro.IntroBlast;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ted's blast, held still, still burns ({@code docs/volume-one/sylar.md}, "The frozen city"). The way back's travellers may walk
 * anywhere in Odessa but into it: whoever steps into its dust catches fire, is seared every half second (harder the
 * deeper they go) and is shoved back out, and nobody gets more than {@link #DEEPEST} blocks in. Its edge is the one the
 * drawing holds the blast at ({@link WayBackMoment#dustEdge}), brought nearer by every slip of the grip. A hazard,
 * nobody's blow: it burns friends, fire-proof bodies and players where PvP is off alike.
 */
public final class WayBackDust {
    private WayBackDust() {}

    /** Ticks between sears; each takes {@link #SEAR} at the dust's face and {@link #DEEPER} more a block further in. */
    public static final int EVERY = 10;
    public static final float SEAR = 2, DEEPER = 1.5F;
    /** How hard the heat shoves you back out, a tick; past {@link #DEEPEST} blocks in you are set back there. */
    public static final double SHOVE = 0.16, DEEPEST = 2.5;
    /** Ticks between two warnings in chat to the same traveller. */
    private static final int WARN_REST = 600;

    /** When each traveller was last seared, and last warned (game time). */
    private static final Map<UUID, Long> seared = new HashMap<>(), warned = new HashMap<>();

    /** How far the dust reaches now: the moment's frame and the grip's creep (none once the hold is lost and time runs). */
    public static double edge() {
        int m = Math.max(0, WayBackPast.ticks());
        return WayBackMoment.dustEdge(m, WayBackHold.running() ? WayBackHold.creep(WayBackHold.slips()) : 0);
    }

    /** How deep in the dust {@code at} is now, in blocks across the ground (negative outside it). */
    public static double depth(Vec3 at) { return edge() - IntroBlast.distance(at.x, at.z); }

    /** Whether {@code at} is in the dust now, or within {@code margin} blocks of it. */
    public static boolean inside(Vec3 at, double margin) { return depth(at) > -margin; }

    /** Every tick for each traveller in the city: burns and shoves back anyone in the dust. */
    static void tick(ServerLevel city, ServerPlayer p) {
        // Once the hold is lost time runs, and the dust comes on over everyone: the trip sends them home.
        if (p.isSpectator() || WayBackHold.lost()) return;
        double depth = depth(p.position());
        if (depth <= 0) return;
        Vec3 away = new Vec3(p.getX() - IntroBlast.CENTER.x, 0, p.getZ() - IntroBlast.CENTER.z);
        away = away.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : away.normalize();
        if (depth > DEEPEST) {
            Vec3 back = IntroBlast.CENTER.add(away.scale(edge() - DEEPEST));
            p.teleportTo(city, back.x, p.getY(), back.z, p.getYRot(), p.getXRot());
            if (p instanceof FakePlayer) p.moveTo(back.x, p.getY(), back.z, p.getYRot(), p.getXRot());
        }
        p.setDeltaMovement(away.scale(SHOVE).add(0, Math.max(0, p.getDeltaMovement().y), 0));
        p.hurtMarked = true;
        long now = city.getGameTime();
        if (now - seared.getOrDefault(p.getUUID(), -1000L) >= EVERY) {
            seared.put(p.getUUID(), now);
            p.igniteForSeconds(3);
            p.hurt(HazardDamage.source(city, HazardDamage.FROZEN_BLAST), SEAR + DEEPER * (float) Math.min(depth, DEEPEST));
            ScreenTintPayload.send(p, 0x88FF5A14, 12, ScreenTintPayload.Style.FLASH);
            city.playSound(null, p.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
        }
        if (now - warned.getOrDefault(p.getUUID(), -100_000L) >= WARN_REST) {
            warned.put(p.getUUID(), now);
            p.sendSystemMessage(Component.translatable("wayback.heroesevolved.dust").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        }
    }

    /** The trip is over: forget who was seared and warned. */
    static void clear() {
        seared.clear();
        warned.clear();
    }
}
