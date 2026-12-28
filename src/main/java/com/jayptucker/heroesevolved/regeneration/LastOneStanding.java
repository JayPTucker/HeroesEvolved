package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Last One Standing (Regeneration's signature, in Adaptation): they can't stay hurt, so they make themselves the target. For six seconds
 * every foe within 12 blocks turns on them, and every blow lands at half strength. Any of them counts as a wound, however small, and the
 * parts take turns ({@link Growths#everything}): it's the quickest way there is to grow. Then it all goes, or they press again to let it
 * go early: every growth bursts off them at once, and everyone within 8 blocks gets a piece of what they gave.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LastOneStanding {
    public static final int STAND = 120, MAX_TAUNTED = 12;
    public static final double RADIUS = 12, RELEASE_RADIUS = 8;
    /** How much of what they take comes back out, and the most it adds. */
    public static final float BANKED_SHARE = .4F, BANKED_CAP = 12;

    private static final class Stand {
        final ServerPlayer player; final ServerLevel level; final int tier; final List<Mob> taunted = new ArrayList<>();
        float banked; int age; final Map<UUID, Growth> gave = new HashMap<>();
        Stand(ServerPlayer player, int tier) { this.player = player; this.level = player.serverLevel(); this.tier = tier; }
    }
    private static final Map<UUID, Stand> STANDS = new HashMap<>();

    private LastOneStanding() {}

    public static boolean standing(ServerPlayer player) { return STANDS.containsKey(player.getUUID()); }

    public static float banked(ServerPlayer player) {
        Stand s = STANDS.get(player.getUUID());
        return s == null ? 0 : s.banked;
    }

    public static boolean canUse(ServerPlayer player) { return !standing(player) && PowerRules.canAct(player); }

    public static boolean activate(ServerPlayer player, int tier) {
        if (!canUse(player)) return false;
        Stand stand = new Stand(player, Math.clamp(tier, 1, 5));
        STANDS.put(player.getUUID(), stand);
        Growths.GROWTHS.everything(player, STAND);
        taunt(stand);
        ArmPosePayload.show(player, ArmPose.REGEN_STAND, 14);
        stand.level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2, .8F);
        stand.level.playSound(null, player.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, .6F, 1.6F);
        RegenMoves.say(player, "regen.heroesevolved.come_on");
        show(stand);
        return true;
    }

    /** The free second press: let it go now. */
    public static boolean followUp(ServerPlayer player) {
        Stand stand = STANDS.remove(player.getUUID());
        if (stand == null) return false;
        release(stand);
        return true;
    }

    /** Every foe in reach turns on them (bounded, nearest first). */
    private static void taunt(Stand stand) {
        ServerPlayer player = stand.player;
        stand.taunted.removeIf(m -> !m.isAlive() || m.level() != stand.level);
        for (LivingEntity e : stand.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RADIUS),
                t -> t instanceof Mob && ExpansionSkills.hostile(player, t) && Targeting.reachSqr(t, player) <= RADIUS * RADIUS)) {
            Mob mob = (Mob) e;
            if (!stand.taunted.contains(mob)) {
                if (stand.taunted.size() >= MAX_TAUNTED) continue;
                stand.taunted.add(mob);
            }
            mob.setTarget(player);
        }
    }

    private static void show(Stand stand) {
        ServerPlayer player = stand.player;
        SetPiecePayload.sendSeeded(stand.level, Piece.REGEN_STAND, player.position(), player.position().add(0, 1, 0), (float) RADIUS, player, 0,
                Math.min(255, stand.age / 20));
        for (Mob mob : stand.taunted)
            if (mob.isAlive()) SetPiecePayload.sendSeeded(stand.level, Piece.REGEN_TAUNT, mob.position(), player.position(), 1, mob, 0, player.getId());
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (STANDS.isEmpty()) return;
        for (Stand stand : List.copyOf(STANDS.values())) {
            ServerPlayer player = stand.player;
            if (player.getServer() != server) continue;
            if (!player.isAlive() || player.isRemoved() || player.serverLevel() != stand.level || !PowerRules.canAct(player)) {
                STANDS.remove(player.getUUID());
                continue;
            }
            stand.age++;
            if (stand.age % 10 == 0) {
                taunt(stand);
                show(stand);
                ArmPosePayload.show(player, ArmPose.REGEN_STAND, 14);
            }
            if (stand.age % 20 == 0) stand.level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS,
                    1.2F + stand.age / 60F, .8F + stand.age / 400F);
            if (stand.age >= STAND) {
                STANDS.remove(player.getUUID());
                release(stand);
            }
        }
    }

    /** Every blow lands at half strength while they stand, and all of it is kept. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && standing(player)) {
            Growth k = Growth.of(event.getSource());
            if (k != null && event.getSource().getEntity() != null) STANDS.get(player.getUUID()).gave.put(event.getSource().getEntity().getUUID(), k);
            event.setAmount(braced(player, event.getAmount()));
        }
    }

    /** A blow on somebody standing: kept in full, taken at half. The damage event's entry point (tests call it too). */
    public static float braced(ServerPlayer player, float amount) {
        Stand stand = STANDS.get(player.getUUID());
        if (stand == null || amount <= 0) return amount;
        stand.banked += amount;
        return amount * .5F;
    }

    /** Everything on them goes at once. Whoever gave them one gets it back; everybody else gets whatever there is. */
    static float release(Stand stand) {
        ServerPlayer player = stand.player;
        ServerLevel level = stand.level;
        List<Growth> of = Growths.GROWTHS.kinds(player);
        int grown = Growths.GROWTHS.grown(player);
        float damage = 3 + stand.tier + grown + Math.min(BANKED_CAP, stand.banked * BANKED_SHARE);
        Growths.GROWTHS.everything(player, 0);
        Growths.GROWTHS.shed(player);
        Vec3 feet = player.position();
        for (LivingEntity target : RegenMoves.foes(player, feet.add(0, 1, 0), RELEASE_RADIUS)) {
            if (!player.hasLineOfSight(target)) continue;
            Growth gave = stand.gave.get(target.getUUID());
            RegenMoves.blow(player, target, gave != null ? List.of(gave) : of.isEmpty() ? of : List.of(of.get(level.random.nextInt(of.size()))), damage, RegenMoves.away(feet, target.position(), RegenMoves.forward(player)));
        }
        SetPiecePayload.sendSeeded(level, Piece.REGEN_BURST, feet, feet.add(0, 1, 0), (float) RELEASE_RADIUS, null, 0, Mends.seed(of.isEmpty() ? List.of(Growth.BONE) : of));
        CameraShakePayload.sendAround(level, feet, RELEASE_RADIUS * 2, 1.1F, 12);
        ArmPosePayload.show(player, ArmPose.REGEN_BURSTS, 14);
        level.playSound(null, player.blockPosition(), SoundEvents.BONE_BLOCK_BREAK, SoundSource.PLAYERS, 2, .5F);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2.5F, .6F);
        return damage;
    }

    public static void forget(ServerPlayer player) { STANDS.remove(player.getUUID()); }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void death(LivingDeathEvent event) { if (event.getEntity() instanceof ServerPlayer p) forget(p); }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { STANDS.clear(); }
}
