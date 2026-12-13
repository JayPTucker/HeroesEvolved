package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Pass It On (Recovery, December 2026): Claire cuts her palm and sends her blood to a friend she aims at. As it reaches
 * them it heals them {@link #heal} and runs on to the most hurt friend within {@link #HOP} of them that they can see, and
 * on again, reaching up to {@link #FRIENDS}. Then it runs home to her, bringing {@link #REGROWTH} Regrowth for each friend
 * it reached. Costs her 2 health.
 *
 * <p>The server keeps the drawing's schedule: each run of blood is one {@code REGEN_PASS} piece whose scale is its
 * {@link #travel} in ticks, and the friend is healed on exactly that tick. The next friend is chosen as the blood arrives,
 * so it goes where it is needed then. The run keeps its {@code ServerPlayer} and the bodies and ticks on the server tick,
 * so game-test players run it too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PassItOn {
    public static final String NODE = "regeneration_pass_it_on";
    /** How far the first friend may be, and how far each next one from the last. */
    public static final double RANGE = 16, HOP = 8;
    /** At most this many friends, and this much Regrowth home for each. */
    public static final int FRIENDS = 4, REGROWTH = 2;
    /** How fast the blood runs, in blocks a tick, and the shortest and longest run (a longer way goes faster). */
    public static final double SPEED = 1.2;
    public static final int SHORTEST = 4, LONGEST = 30;
    /** What it costs her. */
    public static final float BLOOD = 2;

    private static final class Run {
        final ServerPlayer her; final int tier;
        final List<LivingEntity> reached = new ArrayList<>();
        LivingEntity to; Vec3 from; long start; int ticks; int hop; boolean home;
        Run(ServerPlayer her, int tier) { this.her = her; this.tier = tier; }
    }

    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private PassItOn() {}

    /** Each friend heals this much as the blood reaches them: 3 + tier. */
    public static float heal(int tier) { return 3 + tier; }

    /** How many ticks a run of blood takes over {@code distance} blocks; the drawing and the heal both use it. */
    public static int travel(double distance) { return Math.clamp((long) Math.ceil(distance / SPEED), SHORTEST, LONGEST); }

    /** The friend she would send her blood to now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, RANGE, t -> t != p && RegenerationService.bonded(p, t));
    }

    /** It needs blood to spare and a friend in sight; says why not, so a refused press costs nothing. */
    public static boolean canUse(ServerPlayer p) {
        if (BodyService.isDowned(p) || RegenSkills.feigning(p) || p.getHealth() <= BLOOD + 1) return false;
        if (aim(p) == null) {
            p.displayClientMessage(Component.literal("Aim at a friend to send your blood to."), true);
            return false;
        }
        return true;
    }

    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    static boolean pass(ServerPlayer p, int tier) {
        LivingEntity first = aim(p);
        if (first == null) return false;
        ServerLevel level = p.serverLevel();
        Run run = new Run(p, tier);
        RUNS.put(p.getUUID(), run);
        p.setHealth(Math.max(1, p.getHealth() - BLOOD));
        // The cut palm held out: the blood leaves the hand she offers.
        ArmPosePayload.show(p, ArmPose.REGEN_OFFER, 14);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .6F, 1.5F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.HONEY_BLOCK_BREAK, SoundSource.PLAYERS, .9F, .8F);
        send(run, StyleHits.hand(p, 1, true), first, false);
        return true;
    }

    /** Starts one run of blood from {@code from} to {@code to} (home to her when {@code home}). */
    private static void send(Run run, Vec3 from, LivingEntity to, boolean home) {
        Vec3 end = chest(to);
        run.from = from; run.to = to; run.home = home;
        run.start = run.her.serverLevel().getGameTime();
        run.ticks = travel(from.distanceTo(end));
        // Bound to whoever it is running to, so it follows them; her id and the run's number in the seed.
        SetPiecePayload.sendSeeded(run.her.serverLevel(), Piece.REGEN_PASS, from, end, run.ticks, to, 0, seed(run.her, run.hop));
        run.hop++;
    }

    /** Her id and the run's number (0 leaves her hand), packed as the drawing reads them. */
    public static int seed(Entity her, int hop) { return her.getId() * 8 + Math.min(7, hop); }

    public static Vec3 chest(Entity e) { return e.position().add(0, e.getBbHeight() * .62, 0); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post e) {
        if (RUNS.isEmpty()) return;
        for (Run run : List.copyOf(RUNS.values())) {
            ServerPlayer her = run.her;
            if (her.isRemoved() || !her.isAlive()) { RUNS.remove(her.getUUID()); continue; }
            if (her.serverLevel().getGameTime() - run.start < run.ticks) continue;
            if (run.home) {
                RegenerationService.addRegrowth(her, REGROWTH * run.reached.size());
                RUNS.remove(her.getUUID());
                continue;
            }
            arrive(run);
        }
    }

    /** The blood reaches a friend: they heal, and it runs on to the next, or home. */
    private static void arrive(Run run) {
        LivingEntity friend = run.to;
        ServerPlayer her = run.her;
        Vec3 at = friend.isRemoved() ? run.from : chest(friend);
        if (friend.isAlive() && !friend.isRemoved() && friend.level() == her.level()) {
            friend.heal(heal(run.tier));
            run.reached.add(friend);
            her.serverLevel().playSound(null, friend.getX(), friend.getY(), friend.getZ(), SoundEvents.WARDEN_HEARTBEAT,
                    SoundSource.PLAYERS, .9F, 1.4F);
        }
        LivingEntity next = run.reached.size() < FRIENDS && friend.isAlive() ? next(run, friend) : null;
        if (next != null) send(run, at, next, false);
        else if (her.level() == friend.level()) send(run, at, her, true);
        else { RegenerationService.addRegrowth(her, REGROWTH * run.reached.size()); RUNS.remove(her.getUUID()); }
    }

    /** The most hurt friend within {@link #HOP} of the last that it can see and the blood hasn't reached yet. */
    private static LivingEntity next(Run run, LivingEntity last) {
        LivingEntity best = null;
        float most = 0;
        for (LivingEntity x : last.level().getEntitiesOfClass(LivingEntity.class, last.getBoundingBox().inflate(HOP),
                x -> x != run.her && x != last && x.isAlive() && !x.isSpectator() && !run.reached.contains(x))) {
            float hurt = x.getMaxHealth() - x.getHealth();
            if (hurt <= 0 || hurt <= most || x.distanceToSqr(last) > HOP * HOP || !RegenerationService.bonded(run.her, x)
                    || !last.hasLineOfSight(x)) continue;
            most = hurt;
            best = x;
        }
        return best;
    }

    public static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent e) { RUNS.clear(); }
}
