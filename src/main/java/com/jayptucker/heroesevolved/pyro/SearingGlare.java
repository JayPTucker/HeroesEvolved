package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Searing Glare (Blue Flame, December 2026; it took Furnace's place, now Dragon's Breath's Rank III reward): cupped palms
 * feed a point of fire for {@link PyroGeometry#GLARE_WINDUP} ticks, then are thrown open and it burns white for an
 * instant. Every foe in the cone ({@link PyroGeometry#inGlare}) that faces the light ({@link PyroGeometry#facing}) is
 * seared ({@link PyroGeometry#glareDamage}, two seconds of burning) and blinded: a creature loses its target and can't
 * take one for {@link PyroGeometry#GLARE_LOST} ticks (a boss {@link PyroGeometry#GLARE_BOSS}), a player gets Blindness.
 *
 * <p>The cone's origin and aim are fixed when the palms close, so a foe can step out of it or look away before the flash
 * (the counterplay for players). Who is blinded is this class's one question, {@link #dazzled}; a creature asks it in
 * {@link LivingChangeTargetEvent}. Held state keeps its {@code ServerPlayer} and the dazzled creature itself.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SearingGlare {
    private record Glare(ServerPlayer owner, ServerLevel level, Vec3 origin, Vec3 aim, int tier, long at) {}
    private record Dazzle(LivingEntity body, long until) {}
    private static final Map<UUID, Glare> GLARES = new HashMap<>();
    private static final Map<UUID, Dazzle> DAZZLED = new HashMap<>();

    private SearingGlare() {}

    /** Free hands and no glare already gathering. */
    public static boolean canUse(ServerPlayer p) { return !GLARES.containsKey(p.getUUID()) && PyroService.canStartCast(p); }

    static boolean cast(ServerPlayer p, int tier) {
        if (GLARES.containsKey(p.getUUID())) return false;
        ServerLevel level = p.serverLevel();
        Vec3 aim = p.getLookAngle().normalize();
        Vec3 origin = PyroGeometry.castingHand(p, 1);
        GLARES.put(p.getUUID(), new Glare(p, level, origin, aim, tier, now(p) + PyroGeometry.GLARE_WINDUP));
        // Cupped palms feed the point of fire; the drawing gathers it there and flashes on the server's tick.
        ArmPosePayload.show(p, ArmPose.FIRE_FORGE, PyroGeometry.GLARE_WINDUP - PyroGeometry.GLARE_OPEN);
        PyroGeometry.show(level, Piece.PYRO_GLARE, origin, origin.add(aim.scale(PyroGeometry.GLARE_REACH)), PyroGeometry.GLARE_REACH, true, p);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .7F, 1.7F);
        return true;
    }

    static void tick(long now) {
        if (!GLARES.isEmpty()) for (Glare glare : List.copyOf(GLARES.values())) {
            UUID id = glare.owner.getUUID();
            if (GLARES.get(id) != glare) continue;
            if (!PyroService.canMaintain(glare.owner, glare.level)) { GLARES.remove(id, glare); ArmPosePayload.clear(glare.owner); continue; }
            // The palms are thrown open just before the light breaks.
            if (now == glare.at - PyroGeometry.GLARE_OPEN) ArmPosePayload.show(glare.owner, ArmPose.FIRE_RELEASE, (int) PyroMotion.DRAWN);
            if (now < glare.at) continue;
            GLARES.remove(id, glare);
            flash(glare, now);
        }
        if (!DAZZLED.isEmpty()) for (var entry : List.copyOf(DAZZLED.entrySet())) {
            Dazzle dazzle = entry.getValue();
            if (DAZZLED.get(entry.getKey()) != dazzle) continue;
            if (now >= dazzle.until || dazzle.body.isRemoved() || !dazzle.body.isAlive()) { DAZZLED.remove(entry.getKey(), dazzle); continue; }
            if (dazzle.body instanceof Mob mob) lose(mob);
        }
    }

    /** The light breaks: everything in the cone that faces it is seared and loses its sight. */
    private static void flash(Glare glare, long now) {
        ServerPlayer p = glare.owner;
        Vec3 o = glare.origin;
        int seared = 0;
        for (LivingEntity t : glare.level.getEntitiesOfClass(LivingEntity.class, new AABB(o, o).inflate(PyroGeometry.GLARE_REACH + 1),
                t -> t != p && PyroService.hostile(p, t)).stream().limit(24).toList()) {
            Vec3 eyes = t.getEyePosition();
            if (!PyroGeometry.inGlare(o, glare.aim, t.getBoundingBox().getCenter(), t.getBbWidth() * .5)
                    || !PyroGeometry.facing(eyes, t.getViewVector(1), o) || !PyroService.exposed(p, o, eyes)) continue;
            PyroService.burn(p, t, PyroService.scaled(p, PyroGeometry.glareDamage(glare.tier)), PyroGeometry.GLARE_BURN);
            dazzle(t, now, Signatures.boss(t) ? PyroGeometry.GLARE_BOSS : PyroGeometry.GLARE_LOST);
            PyroGeometry.show(glare.level, Piece.PYRO_GLARE_HIT, eyes, o, Math.min(16, t.getBbHeight()), true, t);
            seared++;
        }
        glare.level.playSound(null, o.x, o.y, o.z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.3F, .5F);
        glare.level.playSound(null, o.x, o.y, o.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.1F, 1.6F);
        PyroService.addHeat(p, 6 + 2 * Math.min(5, seared));
    }

    /** Blinded for {@code ticks}: a creature loses its target and can't take one; a player can't see. */
    private static void dazzle(LivingEntity t, long now, int ticks) {
        Dazzle old = DAZZLED.get(t.getUUID());
        DAZZLED.put(t.getUUID(), new Dazzle(t, Math.max(now + ticks, old == null ? 0 : old.until)));
        t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0));
        if (t instanceof Mob mob) { lose(mob); mob.getNavigation().stop(); }
    }

    private static void lose(Mob mob) {
        mob.setTarget(null);
        if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
    }

    /** Whether Searing Glare has blinded this creature and it hasn't found its sight again. */
    public static boolean dazzled(LivingEntity t) { return !DAZZLED.isEmpty() && DAZZLED.containsKey(t.getUUID()); }

    /** A blinded creature can't take a target until its sight comes back. */
    @SubscribeEvent
    public static void target(LivingChangeTargetEvent event) {
        if (DAZZLED.isEmpty() || event.getNewAboutToBeSetTarget() == null || !DAZZLED.containsKey(event.getEntity().getUUID())) return;
        event.setCanceled(true);
    }

    /** Whether a glare is gathering in this player's palms (tests and the HUD). */
    public static boolean gathering(ServerPlayer p) { return GLARES.containsKey(p.getUUID()); }

    static void forget(ServerPlayer p) {
        if (GLARES.remove(p.getUUID()) != null) ArmPosePayload.clear(p);
    }

    static void clear() { GLARES.clear(); DAZZLED.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
