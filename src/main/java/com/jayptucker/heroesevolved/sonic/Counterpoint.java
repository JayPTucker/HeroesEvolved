package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Counterpoint (Harmonist): they hum one held note for
 * {@link SonicGeometry#COUNTER_TICKS} ticks. The first blow or shot in that time that reaches them, or a friend
 * ({@link Allies#allied}) within {@link SonicGeometry#COUNTER_RADIUS} of them, doesn't land: the note answers it. Whoever
 * threw it (a shot's shooter, up to {@link SonicGeometry#COUNTER_REACH} blocks off with a clear line) takes
 * {@link SonicGeometry#counterDamage} through {@code SonicService.hit}, has a note left on them, and if close is thrown back
 * (never a boss). Then the note is spent. Blows that pass any guard (falls, the void, {@code BYPASSES_INVULNERABILITY})
 * and blows from their own side still land.
 *
 * <p>The hum keeps its {@code ServerPlayer} and ticks on the server tick ({@code SonicSkills.tick}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Counterpoint {
    private static final double THROWN_WITHIN = 4.5;

    private static final class Hum {
        final ServerPlayer owner; final ServerLevel level; final long start, until; final int tier;
        Hum(ServerPlayer owner, long start, int tier) {
            this.owner = owner; this.level = owner.serverLevel(); this.start = start; this.until = start + SonicGeometry.COUNTER_TICKS; this.tier = tier;
        }
    }
    private static final Map<UUID, Hum> HUMS = new HashMap<>();

    private Counterpoint() {}

    /** Whether their note is held now, waiting for a blow. */
    public static boolean humming(ServerPlayer p) { return HUMS.containsKey(p.getUUID()); }

    public static boolean canUse(ServerPlayer p) { return !humming(p); }

    static boolean start(ServerPlayer p, int tier) {
        if (humming(p)) return false;
        Hum hum = new Hum(p, SonicService.now(p), tier);
        HUMS.put(p.getUUID(), hum);
        // Arms crossed, the low hum: the quiet head, held.
        ArmPosePayload.show(p, ArmPose.SONIC_HUM, SonicGeometry.COUNTER_TICKS);
        show(hum);
        SonicService.sound(hum.level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.1F, 0.75F);
        SonicService.sound(hum.level, p.position(), SoundEvents.NOTE_BLOCK_CHIME.value(), 0.7F, 0.6F);
        return true;
    }

    private static void show(Hum hum) {
        SonicGeometry.show(hum.level, Piece.SONIC_COUNTERPOINT, hum.owner.position(), hum.owner.position(), SonicGeometry.COUNTER_RADIUS, hum.owner);
    }

    /** The hum that covers {@code body} now: its own, or a friend's within reach. Null when none does. */
    private static Hum cover(LivingEntity body) {
        Hum own = HUMS.get(body.getUUID());
        if (own != null) return own;
        double r = SonicGeometry.COUNTER_RADIUS;
        for (Hum hum : HUMS.values())
            if (hum.owner.level() == body.level() && hum.owner.distanceToSqr(body) <= r * r && Allies.allied(hum.owner, body)) return hum;
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (HUMS.isEmpty() || event.getEntity().level().isClientSide) return;
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(source.getEntity() instanceof LivingEntity striker) || striker == victim) return;
        Hum hum = cover(victim);
        if (hum == null || striker == hum.owner || !SonicService.canHit(hum.owner, striker)) return;
        event.setCanceled(true);
        HUMS.remove(hum.owner.getUUID());
        answer(hum, victim, striker);
    }

    /** The note answers: it strikes whoever struck, stays on them, and throws them back if they're close. */
    private static void answer(Hum hum, LivingEntity victim, LivingEntity striker) {
        ServerPlayer p = hum.owner;
        Vec3 from = victim.getBoundingBox().getCenter(), to = striker.getBoundingBox().getCenter();
        double distance = from.distanceTo(to);
        boolean reaches = striker.level() == victim.level() && distance <= SonicGeometry.COUNTER_REACH
                && Signatures.clear(hum.level, from, to);
        ArmPosePayload.show(p, ArmPose.SONIC_ANSWER, 12);
        Notes.voice(p);
        SonicGeometry.show(hum.level, Piece.SONIC_COUNTER_ANSWER, from, reaches ? to : from.add(to.subtract(from).normalize().scale(2)), 1, p);
        SonicService.sound(hum.level, from, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.1F, 1.4F);
        SonicService.voice(p, false);
        if (!reaches) return;
        SonicService.hit(p, striker, SonicGeometry.counterDamage(hum.tier));
        Notes.put(new Note(p, Note.Kind.STUCK, to, SonicGeometry.STUCK).on(striker));
        SonicService.sound(hum.level, to, SoundEvents.BELL_BLOCK, 1.0F, 1.6F);
        if (distance <= THROWN_WITHIN && !Signatures.boss(striker)) {
            Vec3 away = to.subtract(from).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1) : away;
            if (away.lengthSqr() > 1e-4) SonicService.push(striker, away.normalize().scale(1.0).add(0, .35, 0));
        }
    }

    static void tick(long now) {
        if (HUMS.isEmpty()) return;
        for (var entry : List.copyOf(HUMS.entrySet())) {
            Hum hum = entry.getValue();
            if (HUMS.get(entry.getKey()) != hum) continue;
            ServerPlayer p = hum.owner;
            if (now >= hum.until || !p.isAlive() || p.isRemoved() || p.serverLevel() != hum.level || !SonicService.singer(p)) {
                HUMS.remove(entry.getKey(), hum);
                continue;
            }
            long age = now - hum.start;
            if (age > 0 && age % 10 == 0) {
                show(hum);
                ArmPosePayload.show(p, ArmPose.SONIC_HUM, (int) (hum.until - now));
            }
        }
    }

    static void forget(ServerPlayer p) { HUMS.remove(p.getUUID()); }

    static void clear() { HUMS.clear(); }
}
