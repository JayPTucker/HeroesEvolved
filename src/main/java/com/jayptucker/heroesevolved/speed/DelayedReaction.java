package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Delayed Reaction (December 2026): blows struck so fast they have not landed yet. The speedster darts to the foe they
 * look at, up to {@link #REACH} blocks away, strikes and is back where they stood, leaving a gold mark where the blow
 * fell ({@code Piece.SPEED_TAG}). Two more presses (free follow-ups) strike again, the same foe or others. {@link #LAND}
 * ticks after the first strike, or {@link #SETTLE} after the third, every blow lands at once: {@link #damage} for each
 * mark, in one hit per foe, and the foe is knocked away from where the speedster stood ({@code Piece.SPEED_TAG_LAND}).
 *
 * <p>Nothing is hurt until the landing. Each landing re-asks {@code ExpansionSkills.hostile}, so a foe that became a
 * friend (or PvP switched off) is spared; a boss takes the blows but keeps its feet ({@code Signatures.fling}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DelayedReaction {
    public static final double REACH = 16;
    /** Strikes in a run, ticks from the first strike to the landing, and ticks from the last strike to the landing. */
    public static final int STRIKES = 3, LAND = 30, SETTLE = 6;

    private static final class Run {
        final ServerPlayer owner;
        final ServerLevel level;
        final int tier;
        final Map<LivingEntity, Integer> tags = new LinkedHashMap<>();
        final Map<LivingEntity, Vec3> from = new HashMap<>();
        int strikes;
        long landAt;

        Run(ServerPlayer owner, int tier, long landAt) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.tier = tier;
            this.landAt = landAt;
        }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private DelayedReaction() {}

    /** Each strike's share of the landing. */
    public static float damage(int tier) { return 2 + .5F * tier; }

    /** The foe a strike would reach now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInRange(p, REACH, ClipContext.Fluid.NONE, t -> ExpansionSkills.hostile(p, t));
    }

    public static boolean canUse(ServerPlayer p) { return aim(p) != null; }

    static boolean start(ServerPlayer p, int tier) {
        LivingEntity t = aim(p);
        if (t == null || !reachable(p, t)) return false;
        // A run still waiting lands now: blows already struck are never lost.
        Run old = RUNS.remove(p.getUUID());
        if (old != null) land(old);
        Run run = new Run(p, tier, now(p) + LAND);
        RUNS.put(p.getUUID(), run);
        strike(p, run, t);
        return true;
    }

    /** The next strike (a free follow-up): false once the run has struck its last, so the key casts again. */
    static boolean next(ServerPlayer p) {
        Run run = RUNS.get(p.getUUID());
        if (run == null || run.strikes >= STRIKES || run.level != p.level()) return false;
        LivingEntity t = aim(p);
        if (t == null || !reachable(p, t)) {
            // The run is still waiting for its strike: the press is spent on nothing rather than casting anew.
            p.displayClientMessage(Component.translatable("technique.heroesevolved.delayed_reaction.none"), true);
            return true;
        }
        strike(p, run, t);
        return true;
    }

    /** A clear run to beside the foe (and so back). */
    private static boolean reachable(ServerPlayer p, LivingEntity t) {
        Vec3 beside = beside(p, t);
        return SpeedService.swept(p, beside.subtract(p.position())).distanceToSqr(beside) <= 2.25;
    }

    private static Vec3 beside(ServerPlayer p, LivingEntity t) {
        Vec3 d = t.position().subtract(p.position()).multiply(1, 0, 1);
        if (d.lengthSqr() < 1e-4) return p.position();
        double length = d.length(), gap = t.getBbWidth() * .5 + p.getBbWidth() * .5 + .3;
        return length <= gap ? p.position() : p.position().add(d.scale((length - gap) / length));
    }

    private static void strike(ServerPlayer p, Run run, LivingEntity t) {
        ServerLevel level = p.serverLevel();
        int index = run.strikes++;
        int count = run.tags.merge(t, 1, Integer::sum);
        run.from.putIfAbsent(t, p.position());
        if (run.strikes >= STRIKES) run.landAt = Math.min(run.landAt, now(p) + SETTLE);
        Vec3 home = p.position(), beside = beside(p, t);
        // Where the blow fell: on the side facing you, a little higher or lower each time.
        Vec3 centre = t.getBoundingBox().getCenter();
        Vec3 toward = home.subtract(t.position()).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1e-4 ? new Vec3(0, 0, -1) : toward.normalize();
        Vec3 side = new Vec3(-toward.z, 0, toward.x);
        double rise = t.getBbHeight() * (new double[] {.1, -.12, .22}[index % 3]);
        double lean = new double[] {0, .18, -.18}[index % 3] * t.getBbWidth();
        Vec3 mark = centre.add(toward.scale(t.getBbWidth() * .5 + .05)).add(side.scale(lean)).add(0, rise, 0);
        SetPiecePayload.sendSeeded(level, Piece.SPEED_TAG, t.position(), mark, t.getBbHeight(), t, 0, count);
        // There and back in the same instant: one gold stroke out to the foe and home again.
        AbilityEffects.send(level, Kind.SPEED_ZIP, beside, home, 1);
        ArmPosePayload.show(p, ArmPose.SPEED_LUNGE, 10);
        level.playSound(null, t.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.4F + .2F * index);
        level.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .5F, 1.8F);
    }

    /** Every blow of the run lands at once: one hit per foe, as many strikes as it carries. */
    private static void land(Run run) {
        ServerPlayer p = run.owner;
        for (Map.Entry<LivingEntity, Integer> e : run.tags.entrySet()) {
            LivingEntity t = e.getKey();
            int n = e.getValue();
            if (!t.isAlive() || t.level() != run.level || !ExpansionSkills.hostile(p, t)) continue;
            Vec3 from = run.from.getOrDefault(t, p.position());
            t.invulnerableTime = 0;
            SpeedService.hit(p, t, damage(run.tier) * n);
            Vec3 away = t.position().subtract(from).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : away.normalize();
            if (t.isAlive()) Signatures.fling(t, away.scale(.35 + .25 * n).add(0, .25 + .1 * n, 0));
            SetPiecePayload.sendSeeded(run.level, Piece.SPEED_TAG_LAND, t.getBoundingBox().getCenter(), from.add(0, 1.1, 0),
                    t.getBbHeight(), t, 0, n);
            run.level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, .8F);
            if (n > 1) run.level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, .6F);
        }
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    /** Lands every run that is due (the server tick; tests call it to land a run at once). */
    public static void tick(MinecraftServer server) {
        if (RUNS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Map.Entry<UUID, Run> e : List.copyOf(RUNS.entrySet())) {
            Run run = e.getValue();
            if (now < run.landAt) continue;
            RUNS.remove(e.getKey(), run);
            land(run);
        }
    }

    /** Lands a player's run now (tests). */
    public static boolean landNow(ServerPlayer p) {
        Run run = RUNS.remove(p.getUUID());
        if (run == null) return false;
        land(run);
        return true;
    }

    /** Whether a run waits to land (tests and the HUD). */
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    /** How many strikes this foe carries in the player's waiting run. */
    public static int tags(ServerPlayer p, LivingEntity foe) {
        Run run = RUNS.get(p.getUUID());
        return run == null ? 0 : run.tags.getOrDefault(foe, 0);
    }

    public static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { RUNS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
