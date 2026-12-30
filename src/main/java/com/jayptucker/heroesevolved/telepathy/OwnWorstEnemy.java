package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telepathy.TelepathyGeometry.*;

/**
 * Own Worst Enemy (Puppet Master, December 2026): a thread from two fingers seizes the arm of the enemy you aim at, up to
 * {@link TelepathyGeometry#SEIZE_RANGE} blocks away, and it strikes itself ({@link TelepathyGeometry#seizeDamage}). Two
 * more presses within {@link TelepathyGeometry#SEIZE_WINDOW} ticks (free follow-ups) make it strike itself again; each
 * blow reads it, and the last leaves it reeling with nothing in its head (never a boss).
 *
 * <p>The press sends the drawing (the thread whips out, the arm is hauled round into the face); the blow lands
 * {@link TelepathyGeometry#SEIZE_LAND} ticks later, as the drawn fist arrives. The body really swings then ({@code swing}
 * is broadcast); the blow is the telepath's ({@code indirectMagic}, its cause the telepath, as Puppeteer's cut), so PvP
 * and teams decide it and Open Book reads it. A landing keeps its {@code ServerPlayer} and ticks on the server tick.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OwnWorstEnemy {
    private static final class Run {
        LivingEntity target; int blows; long until;
        Run(LivingEntity target, long until) { this.target = target; this.until = until; }
    }
    /** A blow on its way: it lands at {@code at}. */
    private record Landing(ServerPlayer owner, LivingEntity target, int tier, int index, boolean last, long at) {}
    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static final List<Landing> LANDING = new ArrayList<>();

    private OwnWorstEnemy() {}

    /** The enemy whose arm a press would seize now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, SEIZE_RANGE, t -> TelepathySkills.foe(p, t));
    }

    /** Aimed at no enemy mind, the press says so and costs nothing (an activation refused explains itself). */
    static boolean start(ServerPlayer p, int tier) {
        LivingEntity target = aim(p);
        if (target == null) {
            p.displayClientMessage(Component.translatable("technique.heroesevolved.own_worst_enemy.none"), true);
            return false;
        }
        Run run = new Run(target, now(p) + SEIZE_WINDOW);
        RUNS.put(p.getUUID(), run);
        seize(p, run, tier);
        return true;
    }

    /** The next blow (a free follow-up): false once the run is over, so the key casts anew. */
    static boolean next(ServerPlayer p, int tier) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        if (now(p) > run.until || run.blows >= SEIZE_BLOWS) { RUNS.remove(p.getUUID()); return false; }
        // The first mind gone: the thread finds whoever you aim at now.
        if (!run.target.isAlive() || run.target.level() != p.level() || !TelepathySkills.foe(p, run.target)) {
            LivingEntity other = aim(p);
            if (other == null) { RUNS.remove(p.getUUID()); return false; }
            run.target = other;
        }
        seize(p, run, tier);
        return true;
    }

    /** One press: the thread and the haul are drawn now, and the blow is on its way. */
    private static void seize(ServerPlayer p, Run run, int tier) {
        ServerLevel level = p.serverLevel();
        LivingEntity t = run.target;
        int index = run.blows++;
        boolean last = index == SEIZE_BLOWS - 1;
        run.until = now(p) + SEIZE_WINDOW;
        if (last) RUNS.remove(p.getUUID());
        // Two fingers flick on the thread, a sharp tug each press.
        ArmPosePayload.show(p, ArmPose.TELE_COMMAND, 12);
        show(level, Piece.TELE_SEIZE, hand(p, 1, .55), t.getEyePosition(), (index + 1) + (last ? SEIZE_LAST : 0), p, t);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, .6F, 1.4F + .15F * index);
        LANDING.add(new Landing(p, t, tier, index, last, now(p) + SEIZE_LAND));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (LANDING.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (Landing l : List.copyOf(LANDING)) {
            if (now < l.at) continue;
            LANDING.remove(l);
            land(l);
        }
    }

    /** The hauled arm reaches the face: its own body swings, and the blow is the telepath's. */
    private static void land(Landing l) {
        ServerPlayer p = l.owner;
        LivingEntity t = l.target;
        if (p.isRemoved() || !p.isAlive() || !t.isAlive() || t.level() != p.level()) return;
        ServerLevel level = p.serverLevel();
        t.swing(InteractionHand.MAIN_HAND, true);
        Signatures.hit(t, PowerDamage.of(p), seizeDamage(l.tier));
        Reads.read(p, t, l.last ? Reads.DEEP : Reads.READ);
        level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, .9F, .8F + .1F * l.index);
        if (!l.last || !t.isAlive() || TelepathySkills.boss(t)) return;
        Minds.empty(p, t, Minds.EMPTY, 0);
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SEIZE_REEL, 3, false, false, true), p);
        if (t instanceof Mob mob) mob.getNavigation().stop();
    }

    /** Whether a run waits for its next press (the HUD and tests). */
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    public static void forget(ServerPlayer p) {
        RUNS.remove(p.getUUID());
        LANDING.removeIf(l -> l.owner.getUUID().equals(p.getUUID()));
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { RUNS.clear(); LANDING.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
