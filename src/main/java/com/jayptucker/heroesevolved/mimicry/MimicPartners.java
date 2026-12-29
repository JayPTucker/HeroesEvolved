package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Two friends it goes well with. <b>Relay:</b> somebody of Superspeed runs at them and slaps their hand, and now they've got that run; back they
 * go, and slap the other's; faster each time, up to four, and whoever's in the way of the last one has all of it. <b>Spot the Difference:</b>
 * a Shapeshifter turns into them, they stand exactly how they're stood, and for ten seconds nobody knows which to hit. They guess wrong.
 */
public final class MimicPartners {
    static final int LEG = 100, LEGS = 4, SPOT = 200, SPOT_AGAIN = 600;
    static final double SLAP = 2.4, RUNNING = .42, STANDS = 8;
    private MimicPartners() {}

    /** Asked every other tick, of each of them. */
    static void look(ServerPlayer p) {
        if (!MimicryService.isMimic(p) || MetEveryone.quiet(p)) return;
        for (ServerPlayer q : p.serverLevel().players()) {
            if (q == p || !q.isAlive() || q.isSpectator() || q.distanceToSqr(p) > STANDS * STANDS || !Allies.allied(p, q)) continue;
            if (NewPowers.wields(q, ModAbilities.SUPERSPEED_ID) && !MimicryService.borrows(q)) slaps(p, q);
            if (NewPowers.wields(q, ModAbilities.SHAPESHIFTING_ID) && ShapeshiftService.posingAs(q) != null && p.getUUID().equals(ShapeshiftService.posingAs(q).getId())) spot(p, q);
        }
    }

    // ---- Relay
    /** Whoever's coming at the other, fast enough and near enough to hit their hand. */
    private static void slaps(ServerPlayer mimic, ServerPlayer runner) {
        Relay r = Casts.running(mimic, Relay.class);
        ServerPlayer has = r == null ? runner : r.has, other = has == runner ? mimic : runner;
        if (r != null && (r.runner != runner || r.age - r.since < 12)) return;
        Vec3 goes = has.getKnownMovement().multiply(1, 0, 1), to = other.position().subtract(has.position()).multiply(1, 0, 1);
        if (goes.length() < RUNNING || to.length() > SLAP + goes.length() || to.length() > .3 && goes.normalize().dot(to.normalize()) < .5) return;
        // The first time it has to be the one who can run: they've got to have it to hand over.
        if (r == null) { if (!SpeedService.active(runner)) return; r = Casts.start(new Relay(mimic, runner)); MimicMoves.tell(mimic, "mimicry.heroesevolved.relay", runner.getDisplayName()); MimicMoves.tell(runner, "mimicry.heroesevolved.relay", mimic.getDisplayName()); }
        r.passes(other);
    }
    static final class Relay extends Casts.Cast {
        final ServerPlayer runner;
        ServerPlayer has;
        int leg, since;
        Relay(ServerPlayer p, ServerPlayer runner) { super(p, ModAbilities.MIMICRY_ID); this.runner = runner; has = runner; }
        void passes(ServerPlayer to) {
            ServerPlayer from = has;
            has = to; leg++; since = age;
            to.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, LEG, 1 + leg, false, false));
            for (ServerPlayer q : List.of(from, to)) MimicMoves.pose(q, ArmPose.MIMIC_SLAP, 12);
            MimicMoves.show(p, Piece.MIMIC_SLAP, from.position().lerp(to.position(), .5).add(0, 1.4, 0), to.position().add(0, 1.4, 0), leg, to, from.getId());
            MimicMoves.sound(p, to.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, 1.1F + leg * .15F);
            MimicMoves.sound(p, to.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1 + leg * .2F);
            MetEveryone.did(p, .12);
        }
        @Override protected boolean tick() {
            if (!runner.isAlive() || !has.isAlive() || runner.level() != level || age - since > LEG) return false;
            if (leg < LEGS || has.getKnownMovement().horizontalDistance() < RUNNING * .7) return true;
            Vec3 way = has.getKnownMovement().multiply(1, 0, 1).normalize();
            List<LivingEntity> all = new ArrayList<>(StyleHits.foes(p, has.position().add(way.scale(1)).add(0, .9, 0), 1.9));
            if (all.isEmpty()) return true;
            for (LivingEntity t : StyleHits.foes(p, all.getFirst().position().add(0, .9, 0), 3.5)) {
                StyleHits.hurt(p, t, (t == all.getFirst() ? 14 : 7) + MimicMoves.tier(p) * 2);
                if (t.isAlive()) Casts.hurl(p, t, way.scale(1.8).add(0, .45, 0), 5);
            }
            MimicMoves.show(p, Piece.MIMIC_LANDED, has.position(), has.position().add(way), 4, null, 0);
            CameraShakePayload.sendAround(level, has.position(), 16, .5F, 8);
            MimicMoves.sound(p, has.position(), SoundEvents.MACE_SMASH_GROUND, 1.2F, 1.1F);
            has.removeEffect(MobEffects.MOVEMENT_SPEED);
            return false;
        }
        @Override protected boolean loose() { return true; }
    }

    // ---- Spot the Difference
    private static final java.util.Map<java.util.UUID, Long> SPOTTED = new java.util.HashMap<>();
    private static void spot(ServerPlayer p, ServerPlayer q) {
        long now = Glimpses.now(p);
        if (Casts.running(p, Spot.class) != null || now < SPOTTED.getOrDefault(p.getUUID(), -10000L)) return;
        if (p.getKnownMovement().horizontalDistanceSqr() > .001 || q.getKnownMovement().horizontalDistanceSqr() > .001) return;
        SPOTTED.put(p.getUUID(), now + SPOT_AGAIN);
        Casts.start(new Spot(p, q));
        for (ServerPlayer o : List.of(p, q)) { MimicMoves.pose(o, ArmPose.MIMIC_SPOT, 40); MimicMoves.tell(o, "mimicry.heroesevolved.spot"); }
        MimicMoves.show(p, Piece.MIMIC_TOGETHER, q.position(), p.position(), 1, p, q.getId());
        MimicMoves.sound(p, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, 1, 1.2F);
    }
    static final class Spot extends Casts.Cast {
        final ServerPlayer other;
        Spot(ServerPlayer p, ServerPlayer other) { super(p, ModAbilities.MIMICRY_ID); this.other = other; }
        @Override protected boolean tick() { return age < SPOT && other.isAlive() && other.level() == level && ShapeshiftService.posingAs(other) != null; }
    }
    /** A blow at either of them: it's the wrong one, and that one was ready. */
    static boolean guessedWrong(LivingEntity who, DamageSource source) {
        if (!(who instanceof ServerPlayer hit) || !(source.getEntity() instanceof LivingEntity by) || by == who) return false;
        for (Spot s : Casts.all(Spot.class)) {
            if (s.p != hit && s.other != hit || !Casts.foe(s.p, by)) continue;
            MimicMoves.pose(hit, ArmPose.MIMIC_RETURN, 12);
            if (by.distanceToSqr(hit) < 36) { StyleHits.hurt(s.p, by, 5 + MimicMoves.tier(s.p)); StyleHits.away(by, hit.position(), MimicMoves.forward(hit), .8, .25); }
            if (by instanceof net.minecraft.world.entity.Mob mob) mob.setTarget(hit == s.p ? s.other : s.p);
            MimicMoves.sound(hit, hit.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, 1.4F);
            return true;
        }
        return false;
    }
    static void tick(MinecraftServer server) { for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.tickCount % 2 == 0) look(p); }
    static void forget(ServerPlayer p) { SPOTTED.remove(p.getUUID()); }
    static void clear() { SPOTTED.clear(); }
}
