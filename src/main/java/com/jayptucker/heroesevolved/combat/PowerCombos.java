package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.network.ComboStatePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What a move that two players make together shares with every other scripted move: who may be whose partner, the switch (Shift + the Combo
 * key), the wait after one and its ring on the client, and the helpers that carry a body along a path ({@link #glide}, {@link #hover},
 * {@link #face}, {@link #flinch}, {@link #later} and the rest), which the Supers, the awakenings and the story's scenes use too.
 *
 * <p>There is one such move: Aurora and Sunborn's True Blue ({@code combo/TrueBlue}). Until 2027 the old world's powers had twenty-four
 * more, played on a foe that glowed: what they were is in docs/volume-one/combos.md, and the engine that ran them is in the history
 * (git log --grep "Volume One").</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PowerCombos {
    /** The Power Level both players need, unless the move says another. */
    public static final int UNLOCK_LEVEL = 3;
    /** The table's starting cost (each) and the cooldown, before a move's own entry in power_balance.json scales them. */
    public static final int BASE_ENERGY = 20, BASE_COOLDOWN = 1200;

    private static final String OFF = "heroesevolved_combos_off";
    /** On a player a move holds up ({@link #hover}), so a crash mid-move can't leave them floating for good. */
    private static final String FLOATING = "heroesevolved_finisher_floating";

    private static final Map<UUID, Long> READY_AT = new HashMap<>();
    private static final Map<UUID, ComboStatePayload> SENT = new HashMap<>();

    private PowerCombos() {}

    // ------------------------------------------------------------------
    // Who plays with whom
    // ------------------------------------------------------------------

    /** Whether this player wields {@code power} now: their own, or one an empath channels. */
    public static boolean wields(ServerPlayer player, ResourceLocation power) {
        return PlayerProgressionService.getPowerLevel(player) >= UNLOCK_LEVEL && holds(player, power);
    }
    /** {@link #wields}, whatever their Power Level: for what the story teaches two people sooner ({@code reborn/ColdRoom.teaches}). */
    public static boolean holds(ServerPlayer player, ResourceLocation power) {
        if (com.jayptucker.heroesevolved.mimicry.MimicryService.isMimic(player) && !PowerRules.canAct(player)) return false;
        return FightingStyles.wields(player, power);
    }

    /**
     * Whether any two-player move at all is this player's to come to, whatever their Power Level is now: True Blue, which is two powers'. Nobody
     * else may be sent to one ({@code journal/Objectives.listed}).
     */
    public static boolean any(ServerPlayer player) { return TrueBlue.theirs(player); }

    /**
     * Whether {@code other} could be {@code player}'s partner: any player who isn't their foe. A teammate counts even while
     * the team spars (sparring partners may hurt each other, but they are still on one side).
     */
    public static boolean partners(ServerPlayer player, ServerPlayer other) {
        return other != player && other.level() == player.level() && (Allies.allied(player, other) || Allies.spares(player, other));
    }

    public static boolean enabled(ServerPlayer player) {
        return !player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(OFF);
    }

    /** Shift + C: combos off (a player who'd rather not be pulled into one) or on again. Saved with the player. */
    public static void toggle(ServerPlayer player) {
        var kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        boolean on = !enabled(player);
        kept.putBoolean(OFF, !on);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        player.displayClientMessage(Component.translatable(on ? "combo.heroesevolved.on" : "combo.heroesevolved.off")
                .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
        sync(player, true);
    }

    /**
     * Whether this player could take part in a combo now (not checking the partner). Not during their own Super
     * ({@link Ultimates#canUse} refuses one during a combo in turn): both script the body, its hover and the camera, and
     * the one that ended first let the other's flier fall. Not in a Vibe vision either, from its first flicker: their
     * power keys belong to the vision, and they are, or are about to be, out of their body ({@code PowerRules.canAct}
     * asks only the second).
     */
    public static boolean ready(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && enabled(player) && !running(player)
                && PowerRules.canAct(player) && !player.isPassenger() && !player.isFallFlying()
                && !Ultimates.running(player) && !com.jayptucker.heroesevolved.vibe.VibeVisions.watching(player)
                && now(player) >= readyAt(player);
    }

    // ------------------------------------------------------------------
    // Which foes
    // ------------------------------------------------------------------

    /** Whether a combo has this player now. */
    public static boolean running(ServerPlayer player) { return TrueBlue.running(player); }

    // ------------------------------------------------------------------
    // Helpers for a scripted move
    // ------------------------------------------------------------------

    // The foe's body, for the art and the server alike: the Ender Dragon's own box is sixteen blocks of air round its parts.

    /** A move's drawing never goes round more than this: a body's width, then its height. */
    public static final float MAX_WIDTH = 3.5F, MAX_HEIGHT = 5;

    /**
     * Whether a part has been put on its body: a dragon's parts wait at the world's origin until its first tick with its
     * mind on (a dragon whose AI is off never places them), and an unplaced part answers for nothing.
     */
    private static boolean placed(Entity whole, Entity part) {
        return part.getBoundingBox().intersects(whole.getBoundingBox().inflate(4));
    }

    /** The body a combo aims at: the Ender Dragon's chest (its own box is mostly air) once placed, anything else itself. */
    public static Entity body(Entity target) {
        if (!(target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon dragon)) return target;
        Entity chest = com.jayptucker.heroesevolved.endgame.SealGeometry.body(dragon);
        return placed(dragon, chest) ? chest : dragon;
    }

    /** How wide the combo draws round {@code target}: its body's width, at most {@link #MAX_WIDTH}. */
    public static float width(Entity target) { return Math.min(body(target).getBbWidth(), MAX_WIDTH); }

    /** How tall the combo draws round {@code target}: its body's height, at most {@link #MAX_HEIGHT}. */
    public static float height(Entity target) { return Math.min(body(target).getBbHeight(), MAX_HEIGHT); }

    /**
     * Where the combo stands its foe at {@code partial}: its body's feet (the Dragon's chest's). A body taller than
     * {@link #MAX_HEIGHT} (the Rift Wither, 8.8 blocks) is drawn round from its feet up, to its chest: framed round its
     * middle instead, everything the art stands round it (copies, frost, breaches) hung in the air above the floor.
     */
    public static Vec3 feet(Entity target, float partial) {
        return body(target).getPosition(partial);
    }

    /** The middle of what the combo aims at (where the players face, where a blow is drawn landing). */
    public static Vec3 middle(Entity target, float partial) {
        return feet(target, partial).add(0, height(target) * .5, 0);
    }

    /** A flinch the foe shows without being hurt: the red flash and the hurt sound, for the beats before the blow. */
    public static void flinch(LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level)) return;
        level.getChunkSource().broadcastAndSend(target, new ClientboundHurtAnimationPacket(target));
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, .55F, .9F + target.getRandom().nextFloat() * .2F);
    }

    /** A flinch with no sound at all. */
    public static void shudder(LivingEntity target) {
        if (target.level() instanceof ServerLevel level)
            level.getChunkSource().broadcastAndSend(target, new ClientboundHurtAnimationPacket(target));
    }

    /** Turns a player to look at {@code at} without moving them (the position passed is their own, as AGENTS.md says). */
    public static void face(ServerPlayer player, Vec3 at) {
        Vec3 d = at.subtract(player.getEyePosition());
        float yaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(d.y, d.horizontalDistance()) * Mth.RAD_TO_DEG);
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setYBodyRot(yaw);
        player.setXRot(pitch);
        if (player.connection != null)
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
    }

    /** A set piece with a chosen seed (a move passes an entity id through it, so the art can find both bodies). */
    public static void show(ServerLevel level, Piece piece, Vec3 origin, Vec3 target, float scale, Entity bound, int seed) {
        SetPiecePayload payload = new SetPiecePayload(piece.ordinal(), origin, target, scale, bound == null ? -1 : bound.getId(), seed, 0);
        double range = 128 + scale * 4;
        for (ServerPlayer viewer : level.players())
            if (viewer.position().distanceToSqr(origin) <= range * range
                    && !com.jayptucker.heroesevolved.time.TimeVeil.masks(viewer, origin))
                PacketDistributor.sendToPlayer(viewer, payload);
    }

    /** A sound at {@code at}. */
    public static void sound(ServerLevel level, Vec3 at, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Moves a body to {@code at} at once (a move that carries the foe or the player itself; test players too). */
    public static void move(LivingEntity body, Vec3 at) {
        if (body instanceof ServerPlayer p) { StyleHits.blink(p, at); return; }
        body.teleportTo(at.x, at.y, at.z);
        body.absMoveTo(at.x, at.y, at.z);
        body.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * One tick of the player's own body along a path, smoothly: {@code now} is where the path is this tick and
     * {@code next} where it is next tick. The player's client is given {@code next} ({@link
     * com.jayptucker.heroesevolved.network.GlidePayload}) and moves itself there from wherever it really is, drawing every
     * frame in between instead of jumping once a tick as a teleport would; its own collision stops it at a wall. (Given
     * the step as a velocity, a client whose tick got no packet lost that step for good: two to four blocks over a long
     * climb.) The server's copy of the velocity is swept, with a gentle pull toward the path. A test's FakePlayer has no
     * client to move it, so it is moved here.
     */
    public static void glide(ServerPlayer player, Vec3 now, Vec3 next) {
        Vec3 error = now.subtract(player.position());
        double off = error.length();
        if (off > .5) error = error.scale(.5 / off);
        Vec3 want = next.subtract(now).add(error.scale(.25));
        Vec3 velocity = com.jayptucker.heroesevolved.speed.SpeedService.swept(player, want).subtract(player.position());
        player.resetFallDistance();
        player.setDeltaMovement(velocity);
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer || player.connection == null) {
            player.setPos(player.position().add(velocity));
        } else {
            PacketDistributor.sendToPlayer(player, new com.jayptucker.heroesevolved.network.GlidePayload(next));
        }
    }

    /** Stops a glide: the client's own velocity is zeroed, so the body doesn't coast on after the path ends. */
    public static void still(ServerPlayer player) {
        player.setDeltaMovement(Vec3.ZERO);
        if (!(player instanceof net.neoforged.neoforge.common.util.FakePlayer) && player.connection != null)
            PacketDistributor.sendToPlayer(player, new com.jayptucker.heroesevolved.network.SkyburstMotionPayload(Vec3.ZERO));
    }

    /**
     * Holds the player up (no gravity) for a move that flies them, or lets them fall again. Marked on the player, so a
     * crash mid-move can't leave them floating: the mark is cleared, with the gravity, when they log in.
     */
    public static void hover(ServerPlayer player, boolean on) {
        // Lent, so that whoever writes down how they were (a carry, a ride) doesn't write them down as weightless, and give them that back for good.
        if (on) {
            player.getPersistentData().putBoolean(FLOATING, true);
            com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.take(player);
        } else {
            player.getPersistentData().remove(FLOATING);
            com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.back(player);
        }
    }

    /** They are held up by a move of their own: somebody else's hold on them ending doesn't end that. */
    public static boolean hovering(Entity e) { return e instanceof ServerPlayer && e.getPersistentData().getBoolean(FLOATING); }

    /** A job {@code ticks} from now, for what a move leaves behind after it ends (blocks put back). */
    public static void later(MinecraftServer server, int ticks, Runnable job) {
        LATER.add(new Later(server.getTickCount() + Math.max(1, ticks), job));
    }

    private record Later(long at, Runnable job) {}
    private static final List<Later> LATER = new ArrayList<>();

    // ------------------------------------------------------------------
    // Ticking
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!LATER.isEmpty()) {
            long now = server.getTickCount();
            for (Later job : List.copyOf(LATER)) {
                if (job.at > now) continue;
                LATER.remove(job);
                try { job.job.run(); } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("A scripted move's later job failed", broken); }
            }
        }
        if (server.getTickCount() % 10 == 0)
            for (ServerPlayer player : server.getPlayerList().getPlayers()) sync(player, false);
        // Spent cooldowns (a logout keeps one that is still running); every world shares the Overworld's game time.
        if (server.getTickCount() % 1200 == 0 && !READY_AT.isEmpty()) {
            long now = server.overworld().getGameTime();
            READY_AT.values().removeIf(at -> at <= now);
        }
    }

    /**
     * The cooldown outlasts a logout (dropping it here let a relog skip the minute); spent cooldowns are dropped in
     * {@link #tick}, so the map never holds anyone for long.
     */
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { SENT.remove(event.getEntity().getUUID()); }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getPersistentData().getBoolean(FLOATING)) { hover(player, false); player.setNoGravity(false); }
        sync(player, true);
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        // Anything waiting to be put back is put back now.
        for (Later job : List.copyOf(LATER)) {
            try { job.job.run(); } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("A scripted move's later job failed", broken); }
        }
        LATER.clear();
        READY_AT.clear();
        SENT.clear();
    }

    // ------------------------------------------------------------------
    // What the client needs to know
    // ------------------------------------------------------------------

    /** Tells the player's client whether two-player moves are theirs to play at all, whether they are switched on, and the wait. */
    public static void sync(ServerPlayer player, boolean force) {
        if (player.connection == null) return;
        boolean able = any(player);
        int left = (int) Math.max(0, readyAt(player) - now(player));
        ComboStatePayload state = new ComboStatePayload(able, enabled(player), left, Math.max(left, TrueBlue.cooldown()));
        ComboStatePayload sent = SENT.get(player.getUUID());
        // The cooldown counts down on the client; only a jump in it (a reset, a new one) is news.
        boolean same = sent != null && sent.able() == state.able() && sent.enabled() == state.enabled()
                && Math.abs((sent.cooldown() - 10) - state.cooldown()) <= 12;
        SENT.put(player.getUUID(), state);
        if (force || !same) PacketDistributor.sendToPlayer(player, state);
    }

    /** When this player's combo cooldown ends (game time), for tests and the HUD. */
    public static long readyAt(ServerPlayer player) { return READY_AT.getOrDefault(player.getUUID(), -1000L); }

    /** Makes this player wait {@code ticks} from now before any combo (True Blue's own wait is on the same ring). */
    public static void rest(ServerPlayer player, int ticks) {
        READY_AT.put(player.getUUID(), now(player) + ticks);
        sync(player, true);
    }

    /** Forgets this player's cooldown (tests, the admin console). */
    public static void resetCooldown(ServerPlayer player) {
        READY_AT.remove(player.getUUID());
        sync(player, true);
    }

    private static long now(ServerPlayer player) { return player.serverLevel().getGameTime(); }
}
