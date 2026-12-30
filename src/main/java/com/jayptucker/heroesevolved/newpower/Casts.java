package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Everything a new-world power has running: a move is a {@link Cast}, told its age each tick, so the server does each
 * thing on the tick the drawing shows it (the tap or hold question at {@link Press#HOLD}, the yank as the aurora goes
 * taut, the hit as the Lode arrives). Casts keep their {@code ServerPlayer}, run on the caster's own clock in slowed
 * time, and end when the power is switched off, the caster dies or leaves the level.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Casts {
    public abstract static class Cast {
        public final ServerPlayer p;
        public final ServerLevel level;
        public final ResourceLocation power;
        /** Ticks since it began: 1 on its first. */
        public int age;
        private double clock;
        private boolean over;
        private Piece stands;
        private Vec3 where;
        private int life;

        protected Cast(ServerPlayer p, ResourceLocation power) { this.p = p; this.level = p.serverLevel(); this.power = power; }

        /** One tick; false once it is done. */
        protected abstract boolean tick();
        /** It is over, for whatever reason: let go of what it held. */
        protected void end() {}
        /** Whether it outlives its caster being held still or silenced (thrown things that are already flying). */
        protected boolean loose() { return false; }
        /** Whether its caster may still have it going: the power is theirs, or was lent them for a while (Many Hands). */
        protected boolean allowed() { return NewPowers.wields(p, power); }

        /** One piece drawn at {@code at} for {@code life} ticks shows this whole cast, so it fades if the cast ends sooner. */
        protected final void stands(Piece piece, Vec3 at, int life) { stands = piece; where = at; this.life = life; }

        public final void stop() {
            if (over) return;
            over = true;
            if (stands != null && age < life - 12) SetPiecePayload.sendSeeded(level, Piece.CAST_OVER, where, new Vec3(life, 0, 0), 1, null, 0, stands.ordinal());
            end();
        }
        public final boolean over() { return over; }
    }

    private static final List<Cast> CASTS = new ArrayList<>();

    private Casts() {}

    public static <T extends Cast> T start(T cast) { CASTS.add(cast); return cast; }

    public static <T extends Cast> T running(ServerPlayer p, Class<T> type) {
        for (Cast c : CASTS) if (c.p == p && !c.over && type.isInstance(c)) return type.cast(c);
        return null;
    }

    public static <T extends Cast> List<T> all(Class<T> type) {
        List<T> out = new ArrayList<>();
        for (Cast c : CASTS) if (!c.over && type.isInstance(c)) out.add(type.cast(c));
        return out;
    }

    /** Whether anything of {@code power}'s is still going on for them. */
    public static boolean busy(ServerPlayer p, ResourceLocation power) {
        for (Cast c : CASTS) if (c.p == p && !c.over && c.power.equals(power)) return true;
        return false;
    }

    /** Ends this player's cast of {@code type}; false if there was none. */
    public static boolean stop(ServerPlayer p, Class<? extends Cast> type) {
        Cast c = running(p, type);
        if (c == null) return false;
        c.stop();
        return true;
    }

    public static void forget(ServerPlayer p, ResourceLocation power) {
        for (Cast c : List.copyOf(CASTS)) if (c.p == p && (power == null || c.power.equals(power))) c.stop();
        CASTS.removeIf(c -> c.over);
    }

    public static void tick(MinecraftServer server) {
        for (Cast c : List.copyOf(CASTS)) {
            if (c.over) continue;
            if (c.p.isRemoved() && !c.p.isAlive() || !c.p.isAlive() || c.p.serverLevel() != c.level || !c.allowed()
                    || !c.loose() && !PowerRules.canAct(c.p)) { c.stop(); continue; }
            c.clock += Math.max(0, PlayerTimeSlow.rate(c.p));
            while (c.clock >= 1 - 1e-6 && !c.over) {
                c.clock -= 1; c.age++;
                if (!c.tick()) c.stop();
            }
        }
        CASTS.removeIf(c -> c.over);
        Hurled.tickAll();
    }

    // ---- What moves share

    public static boolean foe(ServerPlayer p, LivingEntity t) { return StyleHits.hostile(p, t); }

    /** Friends near a point: allies and the caster's own creatures, never a stranger. */
    public static List<LivingEntity> friends(ServerPlayer p, Vec3 at, double radius, boolean self) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius),
                t -> t.isAlive() && (t == p ? self : Allies.allied(p, t)) && t.position().distanceToSqr(at) <= radius * radius);
    }

    /** A blow of the caster's own at {@code damage}, at once whatever hit them last. */
    public static void hurt(ServerPlayer p, LivingEntity t, double damage) { if (foe(p, t)) StyleHits.hurt(p, t, (float) damage); }

    public static boolean boss(LivingEntity t) { return Signatures.boss(t); }

    /** Sets a body's velocity; a boss keeps its ground and a heavy body moves less. */
    public static void move(LivingEntity t, Vec3 velocity) {
        if (boss(t)) return;
        StyleHits.shove(t, velocity);
        t.fallDistance = 0;
    }

    /** Throws a body: whatever it is thrown into hurts it, and anyone it hits is hurt too. */
    public static void hurl(ServerPlayer p, LivingEntity t, Vec3 velocity, double damage) {
        if (boss(t)) return;
        StyleHits.shove(t, velocity);
        if (damage > 0) Hurled.add(p, t, damage);
    }

    /** Bodies in the air from {@link #hurl}: checked each tick until they land, slow or a second and a half passes. */
    private static final class Hurled {
        static final List<Hurled> ALL = new ArrayList<>();
        final ServerPlayer owner; final LivingEntity body; final double damage; final long until; final Set<UUID> struck = new HashSet<>();
        Vec3 was;

        Hurled(ServerPlayer owner, LivingEntity body, double damage) {
            this.owner = owner; this.body = body; this.damage = damage; until = Reserve.now(owner) + 30; was = body.getDeltaMovement();
        }

        static void add(ServerPlayer p, LivingEntity t, double damage) { ALL.removeIf(h -> h.body == t); ALL.add(new Hurled(p, t, damage)); }

        /** Walked as a copy: a body thrown into another can set off a move that throws somebody else, or throws this one again. */
        static void tickAll() { for (Hurled h : List.copyOf(ALL)) if (ALL.contains(h) && !h.tick()) ALL.remove(h); }

        boolean tick() {
            if (!body.isAlive() || body.isRemoved() || Reserve.now(owner) > until || body.level() != owner.level()) return false;
            Vec3 now = body.getDeltaMovement();
            double speed = was.length();
            // It stopped dead against something solid: the wall is the blow.
            if (body.horizontalCollision && was.horizontalDistance() > .35) {
                hurt(owner, body, damage * Math.min(1.6, .6 + speed * .6));
                StyleHits.sound(owner, body.position(), SoundEvents.PLAYER_ATTACK_CRIT, .9F, .7F);
                return false;
            }
            if (speed > .3) for (LivingEntity other : body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(.5),
                    e -> e != body && e != owner && foe(owner, e))) if (struck.add(other.getUUID())) {
                hurt(owner, other, damage * .6);
                StyleHits.shove(other, was.scale(.6).add(0, .2, 0));
            }
            was = now;
            return !body.onGround() || Reserve.now(owner) < until - 26;
        }
    }

    public static Vec3 centre(LivingEntity t) { return t.getBoundingBox().getCenter(); }

    /** Pushes a player (or any body) and lets the fall it causes land soft. */
    public static void launch(ServerPlayer p, Vec3 velocity) {
        StyleMotion.push(p, velocity);
        StyleMotion.cushion(p, 80);
        p.resetFallDistance();
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) {
        tick(event.getServer());
        com.jayptucker.heroesevolved.aurora.AuroraService.tick(event.getServer());
        com.jayptucker.heroesevolved.sunborn.SunbornService.tick(event.getServer());
        com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.tick(event.getServer());
        com.jayptucker.heroesevolved.redshift.RedshiftService.tick(event.getServer());
        com.jayptucker.heroesevolved.heavyweight.HeavyweightService.tick(event.getServer());
        com.jayptucker.heroesevolved.shade.ShadeService.tick(event.getServer());
        com.jayptucker.heroesevolved.overgrowth.OvergrowthService.tick(event.getServer());
        com.jayptucker.heroesevolved.entropy.EntropyService.tick(event.getServer());
        com.jayptucker.heroesevolved.duplication.DuplicationService.tick(event.getServer());
        com.jayptucker.heroesevolved.mirage.MirageService.tick(event.getServer());
        Soaring.tick(event.getServer());
    }

    /** The player lost the power, left, changed world or died: everything of theirs is let go. */
    public static void forget(ServerPlayer p) {
        Soaring.stop(p, false);
        forget(p, null);
        Hurled.ALL.removeIf(h -> h.owner == p);
        Press.forget(p);
        com.jayptucker.heroesevolved.aurora.AuroraService.forget(p);
        com.jayptucker.heroesevolved.sunborn.SunbornService.forget(p);
        com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.forget(p);
        com.jayptucker.heroesevolved.redshift.RedshiftService.forget(p);
        com.jayptucker.heroesevolved.heavyweight.HeavyweightService.forget(p);
        com.jayptucker.heroesevolved.shade.ShadeService.forget(p);
        com.jayptucker.heroesevolved.overgrowth.OvergrowthService.forget(p);
        com.jayptucker.heroesevolved.entropy.EntropyService.forget(p);
        com.jayptucker.heroesevolved.duplication.DuplicationService.forget(p);
        com.jayptucker.heroesevolved.mirage.MirageService.forget(p);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGH) public static void stopping(ServerStoppingEvent event) {
        // Ended, not just dropped: what one of them was holding (a chest in the air, a flying speed) is about to be saved.
        for (Cast c : List.copyOf(CASTS)) try { c.stop(); } catch (RuntimeException e) { HeroesEvolved.LOGGER.warn("A move didn't end as the server stopped", e); }
        CASTS.clear(); Hurled.ALL.clear(); Press.clear(); Soaring.clear();
        com.jayptucker.heroesevolved.aurora.AuroraService.clear();
        com.jayptucker.heroesevolved.sunborn.SunbornService.clear();
        com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.clear();
        com.jayptucker.heroesevolved.redshift.RedshiftService.clear();
        com.jayptucker.heroesevolved.heavyweight.HeavyweightService.clear();
        com.jayptucker.heroesevolved.shade.ShadeService.clear();
        com.jayptucker.heroesevolved.overgrowth.OvergrowthService.clear();
        com.jayptucker.heroesevolved.entropy.EntropyService.clear();
        com.jayptucker.heroesevolved.duplication.DuplicationService.clear();
        com.jayptucker.heroesevolved.mirage.MirageService.clear();
    }
}
