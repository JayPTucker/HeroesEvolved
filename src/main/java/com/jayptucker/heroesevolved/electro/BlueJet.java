package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Blue Jet (December 2026; Ride the Lightning in the air since the rework): you go up as a jet of lightning, up to {@link ElectroGeometry#JET_HEIGHT}
 * blocks (swept, so a ceiling stops it), and hang there on Slow Falling for {@link ElectroGeometry#JET_WINDOW} ticks. A
 * second press (free) aims the dive: the spot you aim at on the ground, up to {@link ElectroGeometry#DIVE_RANGE} blocks
 * off, is fixed and the leader steps down to it over {@link ElectroGeometry#DIVE_TICKS} ticks; on its last you arrive as
 * the return stroke and every enemy within {@link ElectroGeometry#DIVE_RADIUS} blocks of the spot is shocked for
 * {@link ElectroGeometry#diveDamage} and thrown out (a boss holds its ground). Unused, you drift down. No fall damage
 * either way.
 *
 * <p>Jets keep their {@code ServerPlayer} and tick on the server tick, so game-test players dive too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BlueJet {
    /**
     * How long after the jet's window the landing stays cushioned if you never dive, and after a dive lands. Only the
     * first landing is cushioned: it spends the cushion, so a later fall hurts as usual.
     */
    private static final int CUSHION = 100, LANDED_CUSHION = 20;

    private static final class Jet {
        final ServerPlayer player;
        final ServerLevel level;
        final int tier;
        final long until;
        long lands = -1;
        Vec3 landing;

        Jet(ServerPlayer player, int tier, long until) {
            this.player = player; this.level = player.serverLevel(); this.tier = tier; this.until = until;
        }
    }

    private static final Map<UUID, Jet> JETS = new HashMap<>();
    private static final Map<UUID, Long> CUSHIONS = new HashMap<>();

    private BlueJet() {}

    /** Where the jet would put you: straight up, stopped by anything solid. */
    private static Vec3 top(ServerPlayer p) {
        return SpeedService.sweptFrom(p, p.position(), new Vec3(0, ElectroGeometry.JET_HEIGHT, 0),
                point -> EntityCarryService.canTravelTo(p, point), true);
    }

    public static boolean canUse(ServerPlayer p) {
        return ElectroService.canStartCast(p) && !p.isPassenger() && !JETS.containsKey(p.getUUID())
                && top(p).y - p.getY() >= ElectroGeometry.JET_LEAST;
    }

    /** The first press: up as the jet. */
    public static boolean launch(ServerPlayer p, int tier) {
        if (p.isPassenger() || JETS.containsKey(p.getUUID())) return false;
        Vec3 from = p.position(), to = top(p);
        if (to.y - from.y < ElectroGeometry.JET_LEAST) return false;
        ServerLevel level = p.serverLevel();
        long now = now(p);
        // Arms flung back as the body becomes the bolt; it leaves your charged likeness standing where you were.
        ArmPosePayload.show(p, ArmPose.ELECTRO_RIDE, 12);
        ElectroGeometry.show(level, Piece.ELECTRO_JET, from, to, to.y - from.y, p);
        p.teleportTo(to.x, to.y, to.z);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.resetFallDistance();
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ElectroGeometry.JET_WINDOW, 0, false, false, true));
        JETS.put(p.getUUID(), new Jet(p, tier, now + ElectroGeometry.JET_WINDOW));
        CUSHIONS.put(p.getUUID(), now + ElectroGeometry.JET_WINDOW + CUSHION);
        level.playSound(null, from.x, from.y, from.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, .8F, 1.15F);
        ScreenTintPayload.send(p, 0x245588FF, 5, ScreenTintPayload.Style.FLASH);
        ElectroService.flashLight(level, from.add(0, 1, 0), 4);
        return true;
    }

    /**
     * The second press (free): come down on the spot you aim at. False once the jet has passed (the key casts anew);
     * true while the dive runs, or when the aim found no ground (it keeps waiting and says so).
     */
    public static boolean dive(ServerPlayer p) {
        Jet jet = JETS.get(p.getUUID());
        if (jet == null) return false;
        if (jet.lands >= 0) return true;
        long now = now(p);
        if (now > jet.until || p.level() != jet.level) { JETS.remove(p.getUUID()); return false; }
        Vec3 spot = aimedGround(p);
        if (spot == null) {
            p.displayClientMessage(Component.translatable("electro.heroesevolved.blue_jet.aim"), true);
            return true;
        }
        // The spot is fixed now: the leader steps down to it, and the strike lands there whatever else moves.
        Vec3 landing = SpeedService.sweptFrom(p, p.position(), spot.subtract(p.position()),
                point -> EntityCarryService.canTravelTo(p, point), true);
        jet.landing = landing;
        jet.lands = now + ElectroGeometry.DIVE_TICKS;
        p.removeEffect(MobEffects.SLOW_FALLING);
        hold(p);
        ArmPosePayload.show(p, ArmPose.ELECTRO_GROUND, ElectroGeometry.DIVE_TICKS + 8);
        ElectroGeometry.show(jet.level, Piece.ELECTRO_DIVE, p.position().add(0, p.getBbHeight() * .5, 0), landing, ElectroGeometry.DIVE_RADIUS, null);
        jet.level.playSound(null, landing.x, landing.y, landing.z, ModSounds.ELECTRO_POWER_UP.get(), SoundSource.PLAYERS, .7F, 1.25F);
        return true;
    }

    /** The ground under the aim: a top face as it is, a wall or ceiling's foot below it, or null when none is near. */
    private static Vec3 aimedGround(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(ElectroGeometry.DIVE_RANGE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK || !p.serverLevel().hasChunkAt(hit.getBlockPos())) return null;
        if (hit.getDirection() == Direction.UP) return hit.getLocation();
        Vec3 off = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(p.getBbWidth() * .5 + .05));
        if (hit.getDirection() == Direction.DOWN) off = off.subtract(0, p.getBbHeight(), 0);
        Vec3 floor = SpeedService.sweptFrom(p, off, new Vec3(0, -6, 0), point -> true, true);
        return floor.y > off.y - 6 + 1e-6 ? floor : null;
    }

    /** Held still while the leader steps down. */
    private static void hold(ServerPlayer p) {
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.resetFallDistance();
    }

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        CUSHIONS.values().removeIf(until -> now > until);
        if (JETS.isEmpty()) return;
        for (Map.Entry<UUID, Jet> entry : List.copyOf(JETS.entrySet())) {
            Jet jet = entry.getValue();
            if (JETS.get(entry.getKey()) != jet) continue;
            ServerPlayer p = jet.player;
            if (p.isRemoved() || !p.isAlive() || p.level() != jet.level || !PowerRules.canAct(p)) { JETS.remove(entry.getKey(), jet); continue; }
            if (jet.lands < 0) {
                if (now > jet.until) JETS.remove(entry.getKey(), jet);
                continue;
            }
            if (now < jet.lands) { hold(p); continue; }
            JETS.remove(entry.getKey(), jet);
            land(jet);
        }
    }

    /** You arrive with the return stroke, and the strike lands round the spot. */
    private static void land(Jet jet) {
        ServerPlayer p = jet.player;
        ServerLevel level = jet.level;
        Vec3 at = jet.landing;
        if (SpeedService.safe(p, at)) p.teleportTo(at.x, at.y, at.z);
        hold(p);
        CUSHIONS.put(p.getUUID(), now(p) + LANDED_CUSHION);
        float damage = ElectroGeometry.diveDamage(jet.tier);
        Vec3 centre = at.add(0, .5, 0);
        for (LivingEntity t : Signatures.foes(p, centre, ElectroGeometry.DIVE_RADIUS + .5, true)) {
            if (t == p || t.position().distanceToSqr(at) > ElectroGeometry.DIVE_RADIUS * ElectroGeometry.DIVE_RADIUS + 1) continue;
            ElectroService.shock(p, t, damage);
            Circuit.link(p, t, 1, false);
            Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : out.normalize();
            Signatures.fling(t, out.scale(.6).add(0, .35, 0));
        }
        // The current goes on into the ground: metal and water carry it (Conduction).
        BlockPos floor = BlockPos.containing(at.x, at.y - .2, at.z);
        Conduction.intoBlock(p, level, floor, at, damage);
        level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, 1, 1);
        level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_THUNDER.get(), SoundSource.PLAYERS, .5F, 1.1F);
        ScreenTintPayload.send(p, 0x24AACCFF, 5, ScreenTintPayload.Style.FLASH);
        ElectroService.flashLight(level, at.add(0, 1, 0), 4);
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (CUSHIONS.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        Long until = CUSHIONS.get(p.getUUID());
        if (until == null || now(p) > until) return;
        event.setDistance(0);
        event.setDamageMultiplier(0);
        // A landing in the middle of the dive (held still, then teleported) is not the one that spends it.
        if (!diving(p)) CUSHIONS.remove(p.getUUID());
    }

    /** Whether {@code p} hangs up there waiting to dive, or is diving now (tests). */
    public static boolean hanging(ServerPlayer p) { Jet jet = JETS.get(p.getUUID()); return jet != null && jet.lands < 0; }
    public static boolean diving(ServerPlayer p) { Jet jet = JETS.get(p.getUUID()); return jet != null && jet.lands >= 0; }
    /** Whether a landing would be cushioned now (tests). */
    public static boolean cushioned(ServerPlayer p) { Long until = CUSHIONS.get(p.getUUID()); return until != null && now(p) <= until; }

    public static void forget(ServerPlayer p) { JETS.remove(p.getUUID()); CUSHIONS.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { JETS.clear(); CUSHIONS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
