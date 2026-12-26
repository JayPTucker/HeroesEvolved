package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

import static com.jayptucker.heroesevolved.phasing.DensityGeometry.*;

/**
 * What a geokinetic's body does with the ground, off the keys: Stone Skin and its Rebound, listening (Earth Shackle while sneaking,
 * Seismic Sense, Wait and Listen), Pile Driver's third blow and a metalbender's way with an iron door. The rest of the tree is
 * {@link GeoNodes}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DensitySkills {
    /** Listening lasts this long from a standing start; Wait and Listen needs this long standing still; and rests this long after. */
    public static final int STOMP_TICKS = 80, LISTEN_STILL = 30, LISTEN_REST = 200;
    public static final double STOMP_RADIUS = 24, SENSE_RADIUS = 20;
    /** How much harder the blow after a heard one lands (Wait and Listen). */
    public static final float LISTEN_BONUS = 1.5F;

    private static final class Hardened {
        final ServerPlayer player; final long until; final int plates; float stored;
        Hardened(ServerPlayer player, long until, int plates) { this.player = player; this.until = until; this.plates = plates; }
    }
    /** A bender standing still on earth: since when, and whether they are listening yet. */
    private static final class Stillness { ServerPlayer player; long since; Vec3 at; boolean listening; }

    private static final Map<UUID, Long> PILED = new HashMap<>(), STOMPS = new HashMap<>(), LISTEN_READY = new HashMap<>();
    private static final Set<UUID> PRIMED = new HashSet<>();
    private static final Map<UUID, Hardened> HARDENS = new HashMap<>();
    private static final Map<UUID, Stillness> STILL = new HashMap<>();
    private static final Map<UUID, ServerPlayer> STOMPERS = new HashMap<>();

    private DensitySkills() {}

    private static long now(Entity e) { return e.getServer() == null ? 0 : e.getServer().overworld().getGameTime(); }
    private static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }

    // ------------------------------------------------------------------
    // Listening
    // ------------------------------------------------------------------

    /** Earth Shackle, sneaking: one palm to the ground, and for as long as they stand still, footsteps come up through it to them. */
    static boolean listen(ServerPlayer p) {
        if (DensityService.footing(p) == null || !p.onGround()) {
            p.displayClientMessage(Component.translatable("density.heroesevolved.need_ground"), true);
            return false;
        }
        STOMPS.put(p.getUUID(), now(p) + STOMP_TICKS);
        STOMPERS.put(p.getUUID(), p);
        ArmPosePayload.show(p, ArmPose.EARTH_LISTEN, 24);
        DensityGeometry.show(p.serverLevel(), Piece.EARTH_STOMP, p.position(), p.position(), (float) STOMP_RADIUS, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1, .6F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ROOTED_DIRT_PLACE, SoundSource.PLAYERS, 1.2F, .5F);
        DensityService.feel(p, STOMP_RADIUS, 6, p.getY() - 8);
        return true;
    }

    /** Whether they are listening to the ground. */
    public static boolean sensing(ServerPlayer p) { return STOMPS.getOrDefault(p.getUUID(), 0L) > now(p); }

    /** True while a bender stands listening (Wait and Listen). */
    public static boolean listening(ServerPlayer p) { Stillness s = STILL.get(p.getUUID()); return s != null && s.listening; }

    private static void tickStillness(ServerPlayer p, long now) {
        if (!p.onGround() || DensityService.footing(p) == null || DensityService.sinking(p)) { STILL.remove(p.getUUID()); return; }
        Stillness s = STILL.computeIfAbsent(p.getUUID(), id -> { Stillness n = new Stillness(); n.player = p; n.since = now; n.at = p.position(); return n; });
        if (p.position().distanceToSqr(s.at) > .01) { s.at = p.position(); s.since = now; s.listening = false; return; }
        // Seismic Sense: standing still on earth, the ground tells you who walks on it.
        if (has(p, GeoNodes.SEISMIC) && (now - s.since) % 20 == 10) DensityService.feel(p, SENSE_RADIUS, 6, p.getY() - 8);
        if (has(p, GeoNodes.LISTEN) && !s.listening && now - s.since >= LISTEN_STILL && LISTEN_READY.getOrDefault(p.getUUID(), 0L) <= now) {
            s.listening = true;
            showTo(p, Piece.EARTH_LISTEN, p.position(), p.position(), 1, p);
            ArmPosePayload.show(p, ArmPose.EARTH_LISTEN, 20);
            p.displayClientMessage(Component.translatable("density.heroesevolved.listening").withStyle(ChatFormatting.GOLD), true);
        }
        if (s.listening && now % 10 == 0) {
            // Re-sent only over itself or nothing, never over a move's own gesture (that snapped moves back to frame 0).
            ArmPose playing = ArmPosePayload.playing(p);
            if (playing == null || playing == ArmPose.EARTH_LISTEN) ArmPosePayload.show(p, ArmPose.EARTH_LISTEN, 14);
            showTo(p, Piece.EARTH_LISTEN, p.position(), p.position(), 1, p);
        }
    }

    /** Wait and Listen: the blow you heard coming never lands; a pillar answers it, and your next blow is heavier. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void heard(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !listening(p)) return;
        var source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(source.getEntity() instanceof LivingEntity attacker) || attacker == p) return;
        event.setCanceled(true);
        STILL.remove(p.getUUID());
        LISTEN_READY.put(p.getUUID(), now(p) + LISTEN_REST);
        PRIMED.add(p.getUUID());
        DensityService.fillRoot(p);
        BlockPos ground = EarthGeometry.ground(attacker.level(), attacker.position().add(0, .5, 0));
        if (ground != null) {
            Columns.rise(p, ground, 3, GeoGeometry.COLUMN * 1.3);
        }
        ArmPosePayload.show(p, ArmPose.EARTH_RAISE, 10);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1, 1.2F);
        p.displayClientMessage(Component.translatable("density.heroesevolved.heard").withStyle(ChatFormatting.GOLD), true);
    }


    // ------------------------------------------------------------------
    // Mountain
    // ------------------------------------------------------------------

    /**
     * Stone Skin: plates of ground climb onto them, one and one more for each hole they have open. Nothing knocks them back
     * ({@link DensityService#brace}), and each plate takes an eighth of what hits them and keeps the weight of it. Press again: Rebound.
     */
    static boolean harden(ServerPlayer p) {
        if (DensityService.sinking(p)) return false;
        int hardenTicks = HARDEN_TICKS * (com.jayptucker.heroesevolved.amplify.Amplification.surged(p) ? 2 : 1);
        DensityService.brace(p, hardenTicks);
        HARDENS.put(p.getUUID(), new Hardened(p, now(p) + hardenTicks, 1 + Pits.count(p)));
        ArmPosePayload.show(p, ArmPose.DENSITY_BRACE, 12);
        show(p.serverLevel(), Piece.DENSITY_HARDEN, p.position(), p.position(), 1, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.DEEPSLATE_BRICKS_PLACE, SoundSource.PLAYERS, 1, .5F);
        return true;
    }

    public static float hardened(ServerPlayer p) { Hardened h = HARDENS.get(p.getUUID()); return h == null ? -1 : h.stored; }

    /** Rebound: every blow Stone Skin banked comes back out of the ground as one shockwave. */
    static boolean rebound(ServerPlayer p) {
        Hardened h = HARDENS.get(p.getUUID());
        if (h == null || h.until <= now(p)) return false;
        HARDENS.remove(p.getUUID());
        double radius = REBOUND_RADIUS + Math.min(3, h.stored / 8);
        float damage = Math.min(18, 4 + h.stored * .6F);
        ArmPosePayload.show(p, ArmPose.DENSITY_BURST, 10);
        DensityService.shockwave(p, p.position(), radius, damage);
        show(p.serverLevel(), Piece.DENSITY_REBOUND, p.position(), p.position(), (float) radius, null);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1, .35F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, .7F, .6F);
        return true;
    }

    // ------------------------------------------------------------------
    // Metalbending: iron doors open to a metalbender's hand
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void bend(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.getMainHandItem().isEmpty() || !has(p, GeoNodes.METAL) || !DensityService.isOwner(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(EarthGeometry.METAL)) return;
        if (state.getBlock() instanceof DoorBlock door && !state.getValue(BlockStateProperties.OPEN)) {
            door.setOpen(p, level, state, pos, true);
        } else if (state.getBlock() instanceof TrapDoorBlock && state.hasProperty(BlockStateProperties.OPEN)) {
            level.setBlock(pos, state.cycle(BlockStateProperties.OPEN), 3);
        } else return;
        ArmPosePayload.show(p, ArmPose.EARTH_CRUSH, 10);
        level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, .6F, 1.6F);
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // Damage
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void damage(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        var source = event.getSource();
        if (hurt instanceof ServerPlayer h) {
            Hardened hard = HARDENS.get(h.getUUID());
            if (hard != null && hard.until > now(h)) {
                hard.stored = Math.min(HARDEN_CAP, hard.stored + event.getAmount());
                event.setAmount(event.getAmount() * Math.max(.4F, 1 - hard.plates / 8F));
            }
        }
        if (!(source.getEntity() instanceof ServerPlayer p) || hurt == p) return;
        // Wait and Listen: the blow after a heard one is heavier, whatever throws it.
        if (PRIMED.remove(p.getUUID())) event.setAmount(event.getAmount() * LISTEN_BONUS);
        Shackles.share(p, hurt, event.getAmount());
        // Set in Stone: each blow on a body they hold keeps it a second longer.
        if (has(p, GeoNodes.SET) && DensityService.holder(hurt) == p) DensityService.extend(hurt, SET_STEP, SET_MAX);
    }

    /** Pile Driver: Planted, the third blow drives them in to the knee, and that is a hole. */
    static void drive(ServerPlayer p, LivingEntity t) {
        if (!has(p, GeoNodes.PILE_DRIVER) || !DensityService.fullRoot(p) || !t.isAlive() || DensityService.embedded(t) || DensityService.immovable(t)
                || PILED.getOrDefault(t.getUUID(), 0L) > now(p)) return;
        Pits.Pit pit = Pits.open(p, List.of(t.blockPosition().below()), 1, 1);
        if (pit == null) return;
        PILED.put(t.getUUID(), now(p) + PILE_COOLDOWN);
        Vec3 ground = t.position();
        show(p.serverLevel(), Piece.DENSITY_PILE, ground, ground, t.getBbWidth(), null);
        p.serverLevel().playSound(null, t.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, .6F, .5F);
    }

    // ------------------------------------------------------------------
    // Tick
    // ------------------------------------------------------------------

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        tickHarden(now);
        BurrowingFang.tick(server);
        for (ServerPlayer p : List.copyOf(STOMPERS.values())) {
            if (p.isRemoved() || !sensing(p)) { STOMPERS.remove(p.getUUID()); continue; }
            // For as long as they stand still.
            if (p.getDeltaMovement().horizontalDistance() < .02 && p.onGround()) STOMPS.put(p.getUUID(), now + STOMP_TICKS);
            else { STOMPS.remove(p.getUUID()); STOMPERS.remove(p.getUUID()); continue; }
            if (now % 10 == 0) DensityService.feel(p, STOMP_RADIUS, 6, p.getY() - 8);
        }
        Set<UUID> still = new HashSet<>();
        for (ServerPlayer p : DensityService.benders())
            if (!p.isRemoved() && (has(p, GeoNodes.SEISMIC) || has(p, GeoNodes.LISTEN))) { tickStillness(p, now); still.add(p.getUUID()); }
        STILL.keySet().retainAll(still);
        if (now % 100 == 0) {
            PILED.values().removeIf(until -> until <= now);
            STOMPS.values().removeIf(until -> until <= now);
            LISTEN_READY.values().removeIf(until -> until <= now);
        }
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    private static void tickHarden(long now) {
        for (var it = HARDENS.entrySet().iterator(); it.hasNext();) {
            Hardened h = it.next().getValue();
            ServerPlayer p = h.player;
            if (gone(p) || now >= h.until || !DensityService.braced(p)) { it.remove(); continue; }
            if (now % 10 == 0) {
                show(p.serverLevel(), Piece.DENSITY_HARDEN, p.position(), p.position(), 1 + h.stored / 8, p);
                ArmPosePayload.show(p, ArmPose.DENSITY_BRACE, 12);
            }
        }
    }

    private static boolean gone(ServerPlayer p) { return p.isRemoved() || !p.isAlive(); }

    // ------------------------------------------------------------------
    // Cleanup
    // ------------------------------------------------------------------

    static void drop(ServerPlayer p) {
        UUID id = p.getUUID();
        HARDENS.remove(id); STOMPS.remove(id); STOMPERS.remove(id); STILL.remove(id); PRIMED.remove(id);
        forgetActives(p);
    }

    /** December 2026's actives let go of a bender (also on a change of dimension, with the rocks and constructs). */
    static void forgetActives(ServerPlayer p) {
        BurrowingFang.forget(p);
    }

    static void clear() {
        PILED.clear(); STOMPS.clear(); STOMPERS.clear(); LISTEN_READY.clear(); PRIMED.clear();
        HARDENS.clear(); STILL.clear();
        BurrowingFang.clear();
    }
}
