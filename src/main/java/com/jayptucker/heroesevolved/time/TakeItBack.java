package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SnapBodyPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Only them: Rewrite the Moment right after a dodge ({@link Rewrites}) winds a foe back {@link TimeGeometry#BACK_TICKS} ticks. It stands
 * where it stood then, the health it has won back since is lost again, the helpful effects it gained since come off, and it loses its
 * place: for {@link TimeGeometry#BACK_LOST} ticks it has no target and its blows don't land. A boss keeps its footing and its health; it
 * only loses its place, for half as long.
 *
 * <p>Foes are remembered round everyone who can wind one back: every {@link TimeGeometry#BACK_SAMPLE} ticks, a bounded deque per foe
 * within 32 blocks (as {@code SpaceTimeService.record} keeps every player's last seconds).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TakeItBack {
    private record Past(long at, Vec3 position, float yaw, float health, Set<Holder<MobEffect>> helped) {}
    private static final Map<UUID, Deque<Past>> PAST = new HashMap<>();
    /** Foes who lost their place, and until when. */
    private static final Map<UUID, Long> LOST = new HashMap<>();
    private static final double REMEMBER = 32;

    private TakeItBack() {}

    /** Winds {@code t} back. */
    static void back(ServerPlayer p, LivingEntity t) {
        ServerLevel level = p.serverLevel();
        long now = now(p);
        boolean boss = Signatures.boss(t);
        Past then = then(t, now);
        Vec3 from = t.position();
        // Wound back: where it stood, the health it had if that was less, and none of the help it found since.
        if (!boss && then != null) {
            if (then.health < t.getHealth()) t.setHealth(Math.max(1, then.health));
            for (MobEffectInstance effect : List.copyOf(t.getActiveEffects()))
                if (effect.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL && !then.helped.contains(effect.getEffect()))
                    t.removeEffect(effect.getEffect());
            if (then.position.distanceToSqr(from) > .04 && SpaceTimeService.safe(t, then.position)) move(level, t, then.position, then.yaw);
        }
        // It loses its place: no target, and its blows don't land, until it finds you again.
        LOST.put(t.getUUID(), now + (boss ? TimeGeometry.BACK_LOST / 2 : TimeGeometry.BACK_LOST));
        if (t instanceof Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
        if (!boss) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, TimeGeometry.BACK_LOST, 1));
        TimeGeometry.show(level, Piece.TIME_BACK, t.position(), from, t.getBbHeight(), t);
        TimeVeil.aloud(() -> {
            level.playSound(null, from.x, from.y, from.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .8F, .7F);
            level.playSound(null, t.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, .6F);
        });
    }

    /** They were right there. For {@code ticks} this foe has no idea where: no target, facing the wrong way, and nothing it swings lands. */
    static void lose(ServerPlayer p, LivingEntity t, int ticks) {
        LOST.put(t.getUUID(), now(p) + ticks);
        if (t instanceof Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
        if (t instanceof ServerPlayer || Signatures.boss(t)) return;
        Vec3 away = t.position().subtract(p.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
        t.setYRot(yaw); t.setYHeadRot(yaw);
        SnapBodyPayload.send(t);
    }

    /** The foe as it was {@code BACK_TICKS} ago, or the oldest moment remembered, or null when none is. */
    private static Past then(LivingEntity t, long now) {
        Deque<Past> past = PAST.get(t.getUUID());
        if (past == null || past.isEmpty()) return null;
        Past best = null;
        for (Past p : past) if (p.at <= now - TimeGeometry.BACK_TICKS) best = p;
        return best != null ? best : past.peekFirst();
    }

    private static void move(ServerLevel level, LivingEntity t, Vec3 to, float yaw) {
        t.teleportTo(to.x, to.y, to.z);
        if (t.position().distanceToSqr(to) > 1e-6) t.moveTo(to.x, to.y, to.z, yaw, t.getXRot());
        t.setYRot(yaw); t.setYHeadRot(yaw);
        t.setDeltaMovement(Vec3.ZERO);
        t.resetFallDistance();
        t.hurtMarked = true;
        if (t instanceof ServerPlayer other) other.connection.send(new ClientboundSetEntityMotionPacket(other));
        else level.getChunkSource().broadcast(t, new ClientboundTeleportEntityPacket(t));
        SnapBodyPayload.send(t);
    }

    /** Whether this creature lost its place to Take It Back and hasn't found it yet. */
    public static boolean lost(LivingEntity t) { return !LOST.isEmpty() && LOST.containsKey(t.getUUID()); }

    /** A foe that lost its place lands no blow until it finds it. */
    @SubscribeEvent
    public static void blows(LivingIncomingDamageEvent event) {
        if (LOST.isEmpty() || !(event.getSource().getEntity() instanceof LivingEntity attacker) || !LOST.containsKey(attacker.getUUID())) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (!LOST.isEmpty()) for (var entry : List.copyOf(LOST.entrySet())) {
            if (entry.getValue() <= now) { LOST.remove(entry.getKey(), entry.getValue()); continue; }
            for (ServerLevel level : server.getAllLevels())
                if (level.getEntity(entry.getKey()) instanceof Mob mob) { mob.setTarget(null); break; }
        }
        if (now % TimeGeometry.BACK_SAMPLE != 0) return;
        // Remember the foes round anyone who can wind one back.
        Set<UUID> seen = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) remember(p, now, seen);
        for (ServerPlayer p : TEST_PLAYERS) if (!p.isRemoved()) remember(p, now, seen);
        if (now % 100 == 0) PAST.entrySet().removeIf(e -> !seen.contains(e.getKey())
                && (e.getValue().isEmpty() || e.getValue().peekLast().at < now - TimeGeometry.BACK_TICKS * 2));
    }

    private static void remember(ServerPlayer p, long now, Set<UUID> seen) {
        if (!SpaceTimeService.awakened(p) || com.jayptucker.heroesevolved.progression.PlayerProgressionService.getLevel(p) < Rewrites.OPENS) return;
        Vec3 o = p.position();
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(o, o).inflate(REMEMBER),
                t -> t != p && t.isAlive() && SpaceTimeSkills.hostileTo(p, t))) {
            if (!seen.add(t.getUUID())) continue;
            Set<Holder<MobEffect>> helped = new HashSet<>();
            for (MobEffectInstance effect : t.getActiveEffects())
                if (effect.getEffect().value().getCategory() == MobEffectCategory.BENEFICIAL) helped.add(effect.getEffect());
            Deque<Past> past = PAST.computeIfAbsent(t.getUUID(), k -> new ArrayDeque<>());
            past.addLast(new Past(now, t.position(), t.getYRot(), t.getHealth(), helped));
            while (past.size() > TimeGeometry.BACK_TICKS / TimeGeometry.BACK_SAMPLE + 3) past.removeFirst();
        }
    }

    /**
     * Game-test players aren't in the player list, so a test that wants foes remembered round one registers it here
     * (held as the {@code ServerPlayer}, as every held thing is).
     */
    private static final List<ServerPlayer> TEST_PLAYERS = new ArrayList<>();
    public static void watchFor(ServerPlayer p) { if (!TEST_PLAYERS.contains(p)) TEST_PLAYERS.add(p); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { PAST.clear(); LOST.clear(); TEST_PLAYERS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
