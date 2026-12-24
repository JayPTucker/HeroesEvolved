package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SnapBodyPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Shortcut (Wayfinder, December 2026): you fold the space in front of your hand and strike the foe you aim at, up to
 * {@link TimeGeometry#SHORT_RANGE} blocks away, through it. Two more presses within {@link TimeGeometry#SHORT_WINDOW}
 * ticks strike again from new sides (free follow-ups); the third folds the foe to your feet (never a boss).
 *
 * <p>Each strike is your own blow ({@code playerAttack}, its direct entity you), so it counts for Behind You, is stored
 * on a foe held in stopped time and obeys PvP. Where the fold opens is {@link TimeGeometry#foldSide}, which the art reads.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Shortcut {
    private static final class Run { LivingEntity target; int strikes; long until; Run(LivingEntity t, long u) { target = t; until = u; } }
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Shortcut() {}

    /** The foe the fold would reach now, or null. */
    public static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, TimeGeometry.SHORT_RANGE, t -> SpaceTimeSkills.hostileTo(p, t));
    }

    public static boolean canUse(ServerPlayer p) { return aim(p) != null; }

    static boolean start(ServerPlayer p, int tier) {
        LivingEntity target = aim(p);
        if (target == null) return false;
        Run run = new Run(target, now(p) + TimeGeometry.SHORT_WINDOW);
        RUNS.put(p.getUUID(), run);
        strike(p, run, tier);
        return true;
    }

    /** The next strike (a free follow-up): false once the run is over, so the key casts a new Shortcut. */
    static boolean next(ServerPlayer p, int tier) {
        Run run = RUNS.get(p.getUUID());
        if (run == null) return false;
        if (now(p) > run.until || run.strikes >= TimeGeometry.SHORT_STRIKES) { RUNS.remove(p.getUUID()); return false; }
        // The first foe gone: the fold finds whoever you aim at now.
        if (!run.target.isAlive() || run.target.level() != p.level()) {
            LivingEntity other = aim(p);
            if (other == null) { RUNS.remove(p.getUUID()); return false; }
            run.target = other;
        }
        strike(p, run, tier);
        return true;
    }

    private static void strike(ServerPlayer p, Run run, int tier) {
        ServerLevel level = p.serverLevel();
        LivingEntity t = run.target;
        int index = run.strikes++;
        boolean last = index == TimeGeometry.SHORT_STRIKES - 1;
        run.until = now(p) + TimeGeometry.SHORT_WINDOW;
        Vec3 fold = TimeGeometry.foldSide(p.position(), t, index);
        Vec3 hand = TimeGeometry.hand(p, p.getLookAngle(), 1);
        // The hand thrown at the world, alternating sides; the last closes on the point and pulls.
        ArmPosePayload.show(p, last ? ArmPose.TIME_CRUSH : ArmPose.TIME_THROW, 12);
        TimeGeometry.show(level, Piece.TIME_FOLD, hand, fold, (index + 1) + (last ? 10 : 0), t);
        Signatures.hit(t, p.damageSources().playerAttack(p), TimeGeometry.shortDamage(tier));
        level.playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, .9F, 1.25F);
        level.playSound(null, fold.x, fold.y, fold.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .45F, 1.6F + .1F * index);
        if (!last) return;
        RUNS.remove(p.getUUID());
        // The first strike took its second: it ends here, with all three in it.
        if (p.getUUID().equals(SpaceTimeSkills.holder(t))) SpaceTimeSkills.letGo(level.getServer(), t);
        if (!t.isAlive() || Signatures.boss(t) || SpaceTimeService.holder(t) != null) return;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
        Vec3 to = p.position().add(look.scale(TimeGeometry.SHORT_PULL + t.getBbWidth() * .5));
        if (!SpaceTimeService.safe(t, to)) return;
        t.teleportTo(to.x, to.y, to.z);
        if (t.position().distanceToSqr(to) > 1e-6) t.moveTo(to.x, to.y, to.z, t.getYRot(), t.getXRot());
        t.setDeltaMovement(Vec3.ZERO);
        t.resetFallDistance();
        t.hurtMarked = true;
        if (!(t instanceof ServerPlayer)) level.getChunkSource().broadcast(t, new ClientboundTeleportEntityPacket(t));
        SnapBodyPayload.send(t);
    }

    /** Whether a run waits for its next press (the HUD and tests). */
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }

    public static void forget(ServerPlayer p) { RUNS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { RUNS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
