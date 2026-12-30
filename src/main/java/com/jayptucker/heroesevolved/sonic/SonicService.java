package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * What everything Sonic Resonance does shares: a hit, a push, the voice itself. The rule, two notes and where they cross, is in
 * {@link Notes}; the five keys are {@link SonicMoves}. Combos, Ultimates and people met on the road hit through here too, so a sonic
 * blow is the same blow whoever sings it.
 */
public final class SonicService {
    /** Who's been told once that their own cry throws them back. */
    private static final Set<UUID> HINTED = new HashSet<>();
    private SonicService() {}

    static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
    static boolean canHit(ServerPlayer player, LivingEntity target) { return com.jayptucker.heroesevolved.team.Allies.foe(player, target); }
    /** The power's awake in them, or they're an empath who's borrowing it. */
    public static boolean singer(ServerPlayer player) { return SonicMoves.mine(player); }

    static void push(Entity target, Vec3 velocity) {
        target.setDeltaMovement(velocity);
        target.hurtMarked = true;
        if (target instanceof ServerPlayer other && other.connection != null) other.connection.send(new ClientboundSetEntityMotionPacket(other));
    }
    static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) { level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }

    // ---- A hit
    /** Every blow that's a sound: it lands, and it leaves their ears ringing. Armour and a shield stop the blow, and not the sound. */
    public static float hit(ServerPlayer owner, LivingEntity target, float damage) {
        target.invulnerableTime = 0;
        target.hurt(owner.damageSources().playerAttack(owner), damage);
        SonicDaze.expose(target, SonicDaze.exposure(damage));
        return damage;
    }
    /** One ring, by itself: it's felt, and nobody's ears ring from it. */
    static void graze(ServerPlayer owner, LivingEntity target, float damage) { StyleHits.hurt(owner, target, damage); }
    /** The part of a blow that armour isn't in the way of. */
    static void through(ServerPlayer owner, LivingEntity target, float damage) { StyleHits.hurt(target, PowerDamage.of(owner), damage); }

    /**
     * Glass always gives to the right note; ice and leaves too when it's {@code soft}; and stone, dirt and wood for a {@code breaker},
     * though never what they're standing on. Containers and protected ground never do.
     */
    static boolean shatter(ServerPlayer player, ServerLevel level, BlockPos pos, boolean soft, boolean breaker) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0) return false;
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        boolean gives = path.contains("glass") || soft && (path.contains("ice") || path.contains("leaves"))
                || breaker && state.getDestroySpeed(level, pos) <= 2 && pos.getY() >= player.getBlockY() && !state.getCollisionShape(level, pos).isEmpty()
                && (state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE) || state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL) || state.is(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE));
        return gives && WorldMutationPolicy.canEdit(player, level, pos) && level.destroyBlock(pos, true, player);
    }

    // ---- The voice
    /** Their own voice pushes them back, unless they're crouching. In the air there's nothing to brace on. */
    public static boolean recoil(ServerPlayer player, double strength) {
        if (player.onGround() && player.isShiftKeyDown()) return false;
        Vec3 back = player.getLookAngle().multiply(1, 0, 1);
        if (back.lengthSqr() < 1.0E-4) return false;
        back = back.normalize().scale(-strength);
        push(player, player.getDeltaMovement().multiply(0.5, 1, 0.5).add(back.x, player.onGround() ? 0.05 : 0, back.z));
        if (HINTED.add(player.getUUID())) SonicMoves.say(player, "sonic.heroesevolved.recoil");
        return true;
    }
    public static void voice(ServerPlayer player, boolean burst) {
        player.serverLevel().playSound(null, player.blockPosition(), burst ? ModSounds.SONIC_BURST.get() : ModSounds.SONIC_CRY.get(), SoundSource.PLAYERS, .85F, 1);
    }
    /** The scream that goes on: every client that can hear them runs it ({@code client/sound/SonicVoiceSound}). */
    static void voiceState(ServerPlayer player, boolean active) {
        if (player.connection == null) return;
        try {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new com.jayptucker.heroesevolved.network.SonicVoicePayload(player.getId(), player.getUUID(), active));
        } catch (RuntimeException ignored) { /* A game test's fake player. */ }
    }
    /** Whether they're screaming now. */
    public static boolean screaming(ServerPlayer player) { return Cries.screaming(player); }

    /**
     * Grit torn off the ground under a cry: wherever there's solid ground within three blocks below it, a few of that ground's own
     * particles are thrown along with it. The drawing's billows ({@code SonicArt.dust}) are the body of the dust; these are the real bits
     * of the world in it.
     */
    static void kickDust(ServerLevel level, Vec3 origin, Vec3 aim, double length, int perStep) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double d = 1.5; d < length; d += 1.5) {
            Vec3 over = origin.add(aim.scale(d));
            for (int drop = 0; drop <= 3; drop++) {
                pos.set(net.minecraft.util.Mth.floor(over.x), net.minecraft.util.Mth.floor(over.y) - drop, net.minecraft.util.Mth.floor(over.z));
                if (!level.hasChunkAt(pos)) break;
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || state.getCollisionShape(level, pos).isEmpty()) continue;
                // Inside a block: under the ground or in a wall, nothing to blow off.
                if (drop == 0) break;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), over.x + aim.x * .5, pos.getY() + 1.15, over.z + aim.z * .5, perStep, .45, .12, .45, .18);
                break;
            }
        }
    }

    /** Straight out from them, all round (the awakening): it pushes everything back and turns shots round. */
    public static void burst(ServerPlayer player, int powerLevel, boolean awakening) {
        double radius = awakening ? 14 : 5 + powerLevel * .5;
        var level = player.serverLevel();
        int affected = 0;
        for (var target : level.getEntities(player, player.getBoundingBox().inflate(radius), target -> target.isAlive() && !target.isSpectator())) {
            if (target.distanceToSqr(player) > radius * radius || !player.hasLineOfSight(target)) continue;
            if (target instanceof LivingEntity living && !canHit(player, living)) continue;
            if (!(target instanceof LivingEntity) && !(target instanceof Projectile)) continue;
            Vec3 away = target.position().subtract(player.position()).normalize();
            if (target instanceof Projectile projectile) {
                if (projectile.getOwner() == player || projectile.getDeltaMovement().dot(away) >= 0) continue;
                projectile.setOwner(player);
            }
            if (++affected > 64) break;
            if (target instanceof LivingEntity living && !awakening) hit(player, living, 3 + powerLevel);
            push(target, away.scale(awakening ? 1.1 : .85).add(0, .25, 0));
        }
        // An awakening's is drawn by its own piece (intro/Wakes).
        if (!awakening) AbilityEffects.send(level, Kind.SONIC_BURST, player.position(), player.getEyePosition(), radius);
        voice(player, true);
    }

    /** Something loud, near a note: thunder, a bell, a blast. The note sends one more ring. */
    public static void loudSound(ServerLevel level, Vec3 at) { Notes.loud(level, at); }

    // ---- Every tick
    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (SonicMoves.mine(p)) { Cries.each(p); Listening.each(p, now); }
        Notes.NOTES.tick(server);
        Walls.tick(now);
        SonicSkills.tick(now);
        Listening.tidy(now);
        SonicDaze.tick();
    }
    public static void forget(ServerPlayer p) {
        Walls.forget(p); Notes.NOTES.forget(p); Cries.forget(p); Listening.forget(p); SonicSkills.forget(p); SonicHidden.forget(p); SonicPartners.forget(p);
    }
    public static void clear() {
        HINTED.clear(); Walls.clear(); Notes.NOTES.clear(); Cries.clear(); Listening.clear(); SonicSkills.clear(); SonicHidden.clear(); SonicPartners.clear(); SonicDaze.clear();
    }
}
