package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.network.ExilePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Exile: a foe shoved through a seam tumbles behind the glass until it is thrown out of another. It never really leaves:
 * the body stays where it went in, hidden, held and beyond harm, and only its drawing is in the old land, so an unloading
 * chunk or a crash can't lose it. Left alone it comes back out there. A boss can't be held: the seam shuts on it instead.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Exile {
    static final class Gone {
        final LivingEntity body;
        final ServerPlayer owner;
        final Vec3 at, way;
        final long since;
        long until;
        /** A creeper about to go off; and whether a blow is its neighbour in there. */
        boolean blows, bumped;
        Gone(LivingEntity body, ServerPlayer owner, Vec3 way, int ticks) { this.body = body; this.owner = owner; this.at = body.position(); this.way = way; since = now(owner); until = since + ticks; }
        int age() { return (int) (now(owner) - since); }
    }
    private static final Map<UUID, Gone> GONE = new HashMap<>();
    private static long now(ServerPlayer p) { return Reserve.now(p); }

    private Exile() {}

    public static boolean is(Entity e) { return !GONE.isEmpty() && GONE.containsKey(e.getUUID()); }
    static List<Gone> of(ServerPlayer p) { List<Gone> out = new ArrayList<>(); for (Gone g : GONE.values()) if (g.owner == p) out.add(g); return out; }
    private static int most(ServerPlayer p) { return has(p, "crowded_sky") ? 6 : 2; }

    // ---- The key

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> {
                LivingEntity foe = StyleHits.aimed(p, 16, 1.3);
                if (foe == null) return none(p);
                pose(p, ArmPose.WW_EXILE_DOWN, 14);
                Vec3 under = foe.position().add(0, -.15, 0);
                show(p, Piece.WW_PLAN, under, under.add(StyleHits.right(StyleHits.level(p))), 2.4, null, 4);
                Casts.start(later(p, 3, () -> { Seams.lay(p, foe.position().add(0, -.1, 0), StyleHits.right(StyleHits.level(p)), 2.6, 1, -1, 24); enter(p, foe, new Vec3(0, -1, 0)); }));
            }
            case SPRINT -> { if (Casts.running(p, Carry.class) != null) return false; Casts.start(new Carry(p)); }
            case SNEAK -> {
                boolean back = has(p, "return_to_sender");
                Vec3 look = p.getLookAngle(), at = p.getEyePosition().add(look.scale(1.25)).add(0, -.1, 0);
                pose(p, ArmPose.WW_CATCH, back ? SENDER_TICKS : 16);
                Seams.Seam s = Seams.open(p, at, upright(p), 1.9, HAND_WIDE + .16, false, -1, back ? SENDER_TICKS : 16);
                s.catches = true; s.back = back;
                sound(p, at, SoundEvents.AMETHYST_CLUSTER_PLACE, .9F, .9F);
            }
            case DODGE -> {
                LivingEntity foe = Press.evaded(p);
                if (foe == null) return press(p, Press.TAP);
                pose(p, ArmPose.WW_SHOVE, 14);
                Vec3 way = StyleHits.level(p);
                Seams.open(p, Casts.centre(foe), upright(p), 2.3, .7, false, -1, 20);
                Casts.start(later(p, 2, () -> enter(p, foe, way)));
            }
            default -> {
                LivingEntity foe = StyleHits.aimed(p, EXILE_REACH, 1);
                if (foe == null) return none(p);
                Casts.stop(p, Shove.class);
                Casts.start(new Shove(p, foe));
            }
        }
        return true;
    }
    private static boolean none(ServerPlayer p) { say(p, "worldwalking.heroesevolved.no_foe"); return false; }

    /** The shove, with a seam opening behind the foe; held on, they stay in there. */
    private static final class Shove extends Casts.Cast {
        private final LivingEntity foe;
        private final Vec3 way = StyleHits.level(p);
        private Seams.Seam seam;
        private boolean in, holding;
        Shove(ServerPlayer p, LivingEntity foe) {
            super(p, NewPowers.WORLDWALKING);
            this.foe = foe;
            pose(p, ArmPose.WW_SHOVE, 16);
            for (Seams.Seam s : Seams.of(p)) if (!s.flat && !s.door && s.age() > 4 && s.at().distanceTo(Casts.centre(foe)) < 3.4 && s.at().subtract(Casts.centre(foe)).dot(way) > .2) seam = s;
            if (seam == null) show(p, Piece.WW_PLAN, behind(), behind().add(upright(p)), 2.4, null, 4);
        }
        private Vec3 behind() { return Casts.centre(foe).add(way.scale(foe.getBbWidth() * .5 + .75)); }
        @Override protected boolean tick() {
            if (!in && !foe.isAlive()) return false;
            if (age == SHOVE_AT - 1 && seam == null) {
                int shard = Shards.SHARDS.send(p);
                if (shard == Shards.BROKE) return false;
                seam = Seams.open(p, behind(), upright(p), Math.max(2.4, foe.getBbHeight() * 1.25), .8, false, shard, SEAM_TICKS);
            }
            if (age == SHOVE_AT) {
                sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .8F);
                StyleMotion.push(foe, way.scale(.55).add(0, .1, 0));
            }
            if (age < FALL_IN) return true;
            if (!in) { in = true; if (!enter(p, foe, way)) return false; }
            if (!Press.held(p, Move.EXILE.key)) return false;
            if (age < Press.HOLD) return true;
            Gone g = GONE.get(foe.getUUID());
            if (g == null || g.age() > EXILE_MOST || !OverexertionService.drain(p, .22)) return false;
            if (!holding) { holding = true; flag(p, HOLDING, true); pose(p, ArmPose.WW_EXILE_HOLD, 200); }
            g.until = Math.max(g.until, now(p) + 3);
            return true;
        }
        @Override protected void end() { if (holding) { flag(p, HOLDING, false); com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p); } }
    }

    /** Sprinting: whoever is in the way is carried along and all of them go in together. */
    private static final class Carry extends Casts.Cast {
        private final Vec3 way = StyleHits.level(p);
        private final List<LivingEntity> line = new ArrayList<>();
        Carry(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            pose(p, ArmPose.WW_CARRY, 14);
            StyleMotion.dash(p, way.scale(1.25), 0, 5, 7, false, false);
            sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .6F, 1.2F);
        }
        @Override protected boolean tick() {
            for (LivingEntity t : StyleHits.foes(p, p.position().add(way.scale(1.2)).add(0, 1, 0), 1.8)) if (!line.contains(t) && line.size() < Math.max(3, most(p))) line.add(t);
            for (LivingEntity t : line) if (!Casts.boss(t)) StyleMotion.push(t, way.scale(1.25).add(0, .04, 0));
            if (age < 6) return true;
            if (line.isEmpty()) return false;
            Vec3 at = p.position().add(way.scale(3.1)).add(0, 1.15, 0);
            int shard = Shards.SHARDS.send(p);
            if (shard == Shards.BROKE) return false;
            Seams.open(p, at, StyleHits.right(way).add(0, .3, 0), 3.4, 1, false, shard, SEAM_TICKS);
            for (LivingEntity t : line) Casts.start(later(p, 2 + line.indexOf(t), () -> enter(p, t, way)));
            return false;
        }
    }

    // ---- In, and out

    /** {@code t} goes through the glass, {@code way}. False if it can't be held. */
    static boolean enter(ServerPlayer p, LivingEntity t, Vec3 way) { return enter(p, t, way, EXILE_TICKS); }
    static boolean enter(ServerPlayer p, LivingEntity t, Vec3 way, int ticks) {
        if (!t.isAlive() || is(t) || !Casts.foe(p, t)) return false;
        if (Casts.boss(t)) {
            // It can't be held: the seam shuts on it, a heavy cut.
            strike(p, t, damage(p, 9), t.position().add(way.scale(-2)));
            sound(p, t.position(), SoundEvents.GLASS_BREAK, 1.2F, .5F);
            return false;
        }
        List<Gone> held = of(p);
        if (held.size() >= Math.max(3, most(p))) out(held.getFirst(), null, way);
        if (t instanceof ServerPlayer) ticks /= 2;
        t.stopRiding(); t.ejectPassengers();
        Gone g = new Gone(t, p, way, ticks);
        g.blows = t instanceof Creeper c && c.getSwellDir() > 0;
        GONE.put(t.getUUID(), g);
        show(p, Piece.WW_FALL, Casts.centre(t), Casts.centre(t).add(way), Math.max(.7, t.getBbHeight() * .6), null);
        sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .6F);
        sound(p, t.position(), SoundEvents.ENDER_EYE_DEATH, .6F, .7F);
        tell(g, ticks);
        return true;
    }

    private static void tell(Gone g, int ticks) {
        ExilePayload payload = new ExilePayload(g.body.getId(), g.owner.getId(), g.way, ticks, g.age());
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(g.body, payload); } catch (RuntimeException ignored) { /* A game-test fake player has no connection. */ }
    }

    /** Pressed again with somebody in there: out of the seam the bearer looks at. */
    static boolean throwOut(ServerPlayer p) {
        List<Gone> held = of(p);
        if (held.isEmpty() || p.isShiftKeyDown() || Shards.SHARDS.spent(p) || Walk.walking(p)) return false;
        Casts.stop(p, Shove.class);
        Seams.Seam seam = Seams.looked(p, 64, null);
        pose(p, ArmPose.WW_EXILE_OUT, 14);
        for (Gone g : held) out(g, seam, p.getLookAngle());
        Shards.SHARDS.mend(p);
        return true;
    }

    /** Back into the world: out of {@code seam}, thrown, or (null) where it went in. */
    static void out(Gone g, @Nullable Seams.Seam seam, Vec3 way) {
        if (GONE.remove(g.body.getUUID()) == null) return;
        ServerPlayer p = g.owner;
        LivingEntity t = g.body;
        Captives.free(t);
        t.resetFallDistance();
        if (t.isAlive() && t.level() == p.level()) {
            Vec3 at = seam == null ? g.at : seam.at().add(way.scale(.5)).add(0, -t.getBbHeight() * .5, 0);
            if (seam != null && !clear(t, at)) for (double up : new double[]{.6, 1.2, -.6, 1.9}) if (clear(t, at.add(0, up, 0))) { at = at.add(0, up, 0); break; }
            if (!clear(t, at)) at = g.at;
            // Whoever fills in where it stood doesn't wall it up; and a player is never thrown out over the void (a monster may be).
            if (!clear(t, at) || t instanceof ServerPlayer && !Footing.good(t, at)) at = Footing.back(t, at, g.at);
            t.teleportTo(at.x, at.y, at.z);
            if (seam != null) counted(p);
            double k = has(p, "long_fall") ? 1 + Math.min(1.2, g.age() / 70.0) : 1;
            // Thrown whichever way it comes out: from its own seam it only falls back into the room.
            Casts.hurl(p, t, way.normalize().scale(seam == null ? .55 : 1.25).add(0, seam == null ? .2 : .12, 0), damage(p, 5 * k));
            Casts.hurt(p, t, damage(p, 2.5 * k));
            com.jayptucker.heroesevolved.entropy.Places.exiled(p, t);
            if (has(p, "lost_footing")) StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 60, 2);
            show(p, Piece.WW_FALL, Casts.centre(t), Casts.centre(t).add(way), Math.max(.7, t.getBbHeight() * .6), null, 1);
            sound(p, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1.2F);
        }
        tell(g, 0);
    }
    private static boolean clear(LivingEntity t, Vec3 at) { return t.level().noCollision(t, t.getBoundingBox().move(at.subtract(t.position()))); }

    // ---- Each tick: held, hidden, beyond harm

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (GONE.isEmpty()) return;
        for (Gone g : List.copyOf(GONE.values())) {
            LivingEntity t = g.body;
            if (!t.isAlive() || t.isRemoved()) { GONE.remove(t.getUUID()); tell(g, 0); continue; }
            if (t.level() != g.owner.level() || g.owner.isRemoved() && !g.owner.isAlive()) { out(g, null, g.way.scale(-1)); continue; }
            Captives.Captive c = Captives.hold(g.owner, t, Captives.How.HUNG, 5);
            if (c != null) c.at = g.at;
            t.setDeltaMovement(Vec3.ZERO); t.resetFallDistance();
            if (t.position().distanceToSqr(g.at) > .02) t.teleportTo(g.at.x, g.at.y, g.at.z);
            if (g.blows && g.age() == 14) {
                // It goes off in the old land's sky, and nothing is harmed on either side.
                show(g.owner, Piece.WW_FAR_BLAST, Casts.centre(t).add(g.way.scale(4)), Casts.centre(t), 1, g.owner);
                sound(g.owner, t.position(), SoundEvents.GENERIC_EXPLODE.value(), .5F, .6F);
                GONE.remove(t.getUUID()); tell(g, 0);
                t.discard();
                Techniques.find(g.owner, NewPowers.WORLDWALKING, "out_of_harms_way");
                continue;
            }
            if (g.age() % 40 == 0) tell(g, (int) (g.until - g.since));
            // Crowded Sky: they knock into each other as they tumble.
            if (g.age() % 20 == 10 && of(g.owner).size() > 1) Casts.start(later(g.owner, 1, () -> bump(g)));
            if (now(g.owner) >= g.until) out(g, null, g.way.scale(-1));
        }
    }
    private static void bump(Gone g) { if (GONE.containsKey(g.body.getUUID())) { g.bumped = true; Casts.hurt(g.owner, g.body, damage(g.owner, 1)); g.bumped = false; } }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void hurt(LivingIncomingDamageEvent event) {
        if (GONE.isEmpty()) return;
        DamageSource s = event.getSource();
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Gone g = GONE.get(event.getEntity().getUUID());
        if (g != null && !g.bumped || s.getDirectEntity() != null && is(s.getDirectEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void impact(ProjectileImpactEvent event) {
        if (!GONE.isEmpty() && event.getRayTraceResult() instanceof EntityHitResult hit && is(hit.getEntity())) event.setCanceled(true);
    }
    /** Whoever comes into view of one is told, or they would see it standing there. */
    @SubscribeEvent public static void seen(PlayerEvent.StartTracking event) {
        Gone g = GONE.isEmpty() ? null : GONE.get(event.getTarget().getUUID());
        if (g != null && event.getEntity() instanceof ServerPlayer viewer && viewer.connection != null)
            PacketDistributor.sendToPlayer(viewer, new ExilePayload(g.body.getId(), g.owner.getId(), g.way, (int) (g.until - g.since), g.age()));
    }
    @SubscribeEvent public static void died(LivingDeathEvent event) { Gone g = GONE.remove(event.getEntity().getUUID()); if (g != null) tell(g, 0); }

    /** The bearer is gone or has lost the power: everyone comes back where they went in. */
    static void forget(ServerPlayer p) { for (Gone g : of(p)) out(g, null, g.way.scale(-1)); }
    static void clear() { GONE.clear(); }
}
