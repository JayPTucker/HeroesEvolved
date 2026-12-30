package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Firebending: fighting with fire thrown from the fists and feet, and dodging on jets of flame.
 *
 * <p>An empty-handed left click throws the next strike of a combo: a jab from the lead fist, a cross from the rear
 * fist, then (from level 2) a roundhouse whose kick throws a crescent of fire. Crouching turns the click into a
 * spinning sweep kick. Movement (Left Alt) with left or right is a Jet Step; back is a backflip whose feet kick an arc of fire
 * up in front (level 2; a back step before that). A blow that lands during a dodge's first ticks is evaded, and the
 * first one each dodge is a Counterflame: whoever threw the blow goes dark, and a loaded rear fist whose next cross is a fireball.</p>
 *
 * <p>Strikes never place fire blocks, so they are safe to throw anywhere; the kit's casts still do.</p>
 */
public final class PyroCombat {
    public enum Strike { JAB, CROSS, ROUNDHOUSE, SWEEP }

    /** Level from which the combo ends in a roundhouse, crouching sweeps, and a back dodge flips. */
    public static final int KICK_LEVEL = 2;
    /** A strike within this many ticks of the last carries the combo on; a slower one starts it again. */
    static final int COMBO_WINDOW = 18;
    /** Ticks before the next strike: after a jab or cross, after a roundhouse, after a sweep. */
    static final int JAB_GAP = 5, KICK_RECOVERY = 12, SWEEP_RECOVERY = 14;
    /** A dodge evades blows for EVADE_TICKS, cushions falls for CUSHION_TICKS, and a Counterflame stays loaded LOADED_TICKS. */
    static final int EVADE_TICKS = 8, CUSHION_TICKS = 40, LOADED_TICKS = 40;

    private static final class Fighter {
        int step;
        long lastStrike = -1000, readyAt = -1000, dodgeReady = -1000, loadedUntil = -1000;
    }

    private static final Map<UUID, Fighter> FIGHTERS = new HashMap<>();

    /** Firebending, as the shared fighting-style input sees it. */
    public static final FightingStyles.Style STYLE = new FightingStyles.Style() {
        @Override public net.minecraft.resources.ResourceLocation power() {
            return com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID;
        }
        @Override public int strike(ServerPlayer player) { return PyroCombat.strike(player); }
        @Override public boolean canStrike(ServerPlayer player, LivingEntity target) {
            // Fire Resistance doesn't stop a pyrokinetic's flames (docs/pyrokinesis.md); only a creature made of fire does.
            return PyroService.hostile(player, target) && !PyroService.fireborn(target);
        }
        @Override public boolean dodge(ServerPlayer player, Dodge dodge) { return PyroCombat.dodge(player, dodge); }
        @Override public void counter(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) { counterflame(player, source); }
        @Override public void tick(MinecraftServer server) { PyroCombat.tick(server); }
        @Override public void forget(ServerPlayer player) { FIGHTERS.remove(player.getUUID()); }
        @Override public void clear() { FIGHTERS.clear(); }
    };

    private PyroCombat() {}

    // ------------------------------------------------------------------
    // Who can fight, and their combo state
    // ------------------------------------------------------------------

    private static long now(ServerPlayer player) { return player.getServer().overworld().getGameTime(); }

    private static Fighter fighter(ServerPlayer player) { return FIGHTERS.computeIfAbsent(player.getUUID(), id -> new Fighter()); }

    /** Bending needs the power in hand, dry hands, and no held cast or dive already using the body. */
    static boolean canFight(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && FightingStyles.fights(player, STYLE) && PowerRules.canAct(player)
                && PyroMoves.free(player);
    }

    public static boolean isDodging(ServerPlayer player) { return StyleMotion.dashing(player); }

    public static boolean isEvading(ServerPlayer player) { return StyleMotion.evading(player); }

    public static boolean isLoaded(ServerPlayer player) {
        Fighter fighter = FIGHTERS.get(player.getUUID());
        return fighter != null && now(player) < fighter.loadedUntil;
    }

    /** The strike the next click throws, for tests and the HUD's sake. */
    public static Strike next(ServerPlayer player) {
        Fighter fighter = fighter(player);
        int level = PlayerProgressionService.getLevel(player);
        if (player.isCrouching() && level >= KICK_LEVEL) return Strike.SWEEP;
        int step = now(player) - fighter.lastStrike > com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, COMBO_WINDOW) ? 0 : fighter.step;
        return step == 2 && level >= KICK_LEVEL ? Strike.ROUNDHOUSE : step == 1 ? Strike.CROSS : Strike.JAB;
    }

    // ------------------------------------------------------------------
    // Strikes
    // ------------------------------------------------------------------

    /** Throws the next strike. Returns 1 if thrown, 0 if it's too soon, and -1 if no fire can be thrown at all. */
    public static int strike(ServerPlayer player) {
        if (!FightingStyles.handsFree(player) || !canFight(player)) return -1;
        long now = now(player);
        Fighter fighter = fighter(player);
        if (now < fighter.readyAt) return 0;
        Strike move = next(player);
        boolean loaded = now < fighter.loadedUntil && move != Strike.SWEEP;
        int cost = loaded ? 0 : move == Strike.JAB || move == Strike.CROSS
                ? com.jayptucker.heroesevolved.ability.PowerBalance.styleEnergy("pyrokinesis", "strike", COMMON.pyroStrikeEnergyCost.get()) : com.jayptucker.heroesevolved.ability.PowerBalance.styleEnergy("pyrokinesis", "finisher", COMMON.pyroKickEnergyCost.get());
        if (cost > 0) {
            if (!PlayerEnergyService.tryConsume(player, cost)) {
                player.displayClientMessage(Component.translatable("pyro.heroesevolved.too_tired"), true);
                return -1;
            }
            MasteryService.awardEnergySpent(player, cost);
        }
        int level = Math.max(1, PlayerProgressionService.getLevel(player));
        // A loaded fist always throws the fireball, even when the combo was due a kick.
        if (loaded && move == Strike.ROUNDHOUSE) move = Strike.CROSS;
        switch (move) {
            case JAB -> fist(player, level, false, loaded);
            case CROSS -> fist(player, level, true, loaded);
            case ROUNDHOUSE -> roundhouse(player, level);
            case SWEEP -> sweep(player, level);
        }
        if (loaded) fighter.loadedUntil = -1000;
        fighter.lastStrike = now;
        fighter.step = move == Strike.ROUNDHOUSE || move == Strike.SWEEP ? 0
                : (fighter.step + 1) % (level >= KICK_LEVEL ? 3 : 2);
        fighter.readyAt = now + com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, switch (move) {
            case ROUNDHOUSE -> KICK_RECOVERY;
            case SWEEP -> SWEEP_RECOVERY;
            default -> JAB_GAP;
        });
        return 1;
    }

    /** A fist of fire along the aim: the first exposed enemy in a narrow tube. A loaded fist is a fireball. */
    private static void fist(ServerPlayer player, int level, boolean rear, boolean loaded) {
        ServerLevel world = player.serverLevel();
        Vec3 eye = player.getEyePosition(), aim = player.getLookAngle().normalize();
        var hit = world.clip(new ClipContext(eye, eye.add(aim.scale(loaded ? ProjectileRanges.FIREBALL : PyroGeometry.JAB_REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        double length = eye.distanceTo(hit.getLocation()), width = loaded ? .9 : .45, nearest = Double.MAX_VALUE;
        LivingEntity target = null;
        for (LivingEntity candidate : PyroService.enemies(player, eye, length + 1)) {
            Vec3 center = candidate.getBoundingBox().getCenter(), delta = center.subtract(eye);
            double along = delta.dot(aim), reach = width + candidate.getBbWidth() * .5;
            if (along < 0 || along > length + .3 || along >= nearest
                    || delta.subtract(aim.scale(along)).lengthSqr() > reach * reach
                    || !PyroService.exposed(player, eye, center)) continue;
            target = candidate;
            nearest = along;
        }
        boolean blue = PyroService.isBlue(player);
        Vec3 end = target != null ? target.getBoundingBox().getCenter() : hit.getLocation();
        if (target != null) {
            float damage = PyroService.scaled(player, .8F + .2F * level) * (loaded ? 2.2F : 1);
            // Light, starve, open. The jab sets them alight; the cross lands and pulls back hard, and takes the fire with it.
            // A loaded fist is the open door for whoever threw the blow.
            if (rear && !loaded && !Embers.dark(player, target)) {
                int burning = target.getRemainingFireTicks();
                PyroService.strike(player, target, damage, 0);
                if (burning > 0) Embers.punched(player, target, burning);
                PyroService.push(target, aim.scale(-.16).add(0, .06, 0));
            } else {
                PyroService.burn(player, target, damage, loaded ? 5 : PyroGeometry.FIST_FIRE / 20);
                PyroService.push(target, aim.scale(loaded ? .75 : .18).add(0, loaded ? .26 : .06, 0));
            }
        } else if (hit.getType() == HitResult.Type.BLOCK && PyroService.quenching(world, hit.getBlockPos())) {
            PyroService.steam(player, world, hit.getLocation());
        }
        PyroGeometry.show(world, Piece.PYRO_JAB, PyroGeometry.hand(player, 1, rear), end,
                loaded ? 1 + PyroGeometry.BLAZING : 1, blue, player);
        ArmPosePayload.show(player, rear ? ArmPose.FIRE_CROSS : ArmPose.FIRE_JAB, 9);
        player.swing(InteractionHand.MAIN_HAND, false);
        if (loaded) {
            sound(player, SoundEvents.BLAZE_SHOOT, 1.1F, .78F);
            sound(player, SoundEvents.FIRECHARGE_USE, .9F, .9F);
            CameraShakePayload.sendAround(world, player.position(), 10, .16F, 5);
        } else {
            sound(player, SoundEvents.BLAZE_SHOOT, .5F, rear ? 1.5F : 1.72F);
        }
    }

    /** The rear leg swung round at hip height throws a crescent of fire across everything in front. */
    private static void roundhouse(ServerPlayer player, int level) {
        ServerLevel world = player.serverLevel();
        Vec3 hip = PyroGeometry.hip(player, 1), forward = PyroGeometry.level(player.getLookAngle(), player.getYRot());
        float damage = PyroService.scaled(player, .4F + .2F * level);
        List<LivingEntity> struck = new ArrayList<>();
        for (LivingEntity target : PyroService.enemies(player, hip, PyroGeometry.KICK_REACH + 1)) {
            AABB box = target.getBoundingBox();
            if (!PyroGeometry.inCrescent(hip, forward, PyroGeometry.KICK_REACH + target.getBbWidth() * .5,
                    PyroGeometry.KICK_HALF_ANGLE, target.position())
                    || box.maxY < hip.y - 1.2 || box.minY > hip.y + 1.6
                    || !PyroService.exposed(player, hip, box.getCenter())) continue;
            struck.add(target);
            Vec3 out = target.position().subtract(player.position()).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? forward : out.normalize();
            PyroService.push(target, out.scale(.75).add(forward.scale(.2)).add(0, .28, 0));
            if (struck.size() >= 8) break;
        }
        // Thrown first, then the air gets in: a burst throws them further.
        PyroService.burn(player, struck, damage, 2);
        Storms.kicked(player, hip, PyroGeometry.KICK_REACH);
        PyroGeometry.show(world, Piece.PYRO_KICK, hip, hip.add(forward.scale(PyroGeometry.KICK_REACH)), 1,
                PyroService.isBlue(player), player);
        ArmPosePayload.show(player, ArmPose.FIRE_KICK, 12);
        sound(player, SoundEvents.BLAZE_SHOOT, .9F, .82F);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .7F);
    }

    /** Dropped low, one leg swept through a full turn: a ring of fire along the ground trips everyone round you. */
    private static void sweep(ServerPlayer player, int level) {
        ServerLevel world = player.serverLevel();
        Vec3 feet = player.position();
        double radius = PyroGeometry.SWEEP_RADIUS;
        float damage = PyroService.scaled(player, .4F + .2F * level);
        List<LivingEntity> struck = new ArrayList<>();
        for (LivingEntity target : PyroService.enemies(player, feet, radius + 1)) {
            if (Math.abs(target.getY() - feet.y) > 1.5
                    || target.position().subtract(feet).horizontalDistance() > radius + target.getBbWidth() * .5
                    || !PyroService.exposed(player, feet.add(0, .4, 0), target.getBoundingBox().getCenter())) continue;
            struck.add(target);
            Vec3 out = target.position().subtract(feet).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? PyroGeometry.level(player.getLookAngle(), player.getYRot()) : out.normalize();
            PyroService.push(target, out.scale(.6).add(0, .42, 0));
            if (struck.size() >= 12) break;
        }
        PyroService.burn(player, struck, damage, 2);
        Storms.kicked(player, feet, radius);
        PyroGeometry.show(world, Piece.PYRO_SWEEP_KICK, feet, feet, radius, PyroService.isBlue(player), player);
        ArmPosePayload.show(player, ArmPose.FIRE_SWEEP_KICK, 14);
        sound(player, SoundEvents.BLAZE_SHOOT, .8F, .66F);
        sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F);
    }

    // ------------------------------------------------------------------
    // Dodges
    // ------------------------------------------------------------------

    /** Movement with a direction: a jet step to the side, or a back step that becomes a flip kick from level 2. */
    public static boolean dodge(ServerPlayer player, Dodge dodge) {
        if (!canFight(player) || player.isPassenger() || player.isFallFlying() || StyleMotion.dashing(player)) return false;
        Fighter fighter = fighter(player);
        long now = now(player);
        if (now < fighter.dodgeReady) return false;
        int level = Math.max(1, PlayerProgressionService.getLevel(player));
        boolean flip = dodge == Dodge.BACK && level >= KICK_LEVEL;
        int cost = com.jayptucker.heroesevolved.ability.PowerBalance.styleEnergy("pyrokinesis", flip ? "back_dodge" : "dodge", COMMON.pyroDodgeEnergyCost.get() + (flip ? 3 : 0));
        if (cost > 0) {
            if (!PlayerEnergyService.tryConsume(player, cost)) {
                player.displayClientMessage(Component.translatable("pyro.heroesevolved.too_tired"), true);
                return false;
            }
            MasteryService.awardEnergySpent(player, cost);
        }
        Vec3 forward = PyroGeometry.level(player.getLookAngle(), player.getYRot());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 direction = switch (dodge) {
            case LEFT -> right.scale(-1);
            case RIGHT -> right;
            case BACK -> forward.scale(-1);
            case FORWARD -> forward;
        };
        boolean flying = PyroFlightService.isFlying(player);
        double speed = flip ? .62 : flying ? 1.35 : 1.05;
        double lift = flip ? (flying ? .45 : .62) : flying ? 0 : player.onGround() ? .26 : .1;
        StyleMotion.dash(player, direction.scale(speed), lift, PyroGeometry.STEP_TICKS,
                flip ? PyroGeometry.FLIP_SPIN : PyroGeometry.STEP_TICKS + 2, flip, flying);
        StyleMotion.evade(player, EVADE_TICKS);
        StyleMotion.cushion(player, CUSHION_TICKS);
        fighter.dodgeReady = now + com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, com.jayptucker.heroesevolved.ability.PowerBalance.styleCooldown("pyrokinesis", "dodge", COMMON.pyroDodgeCooldownTicks.get()));

        boolean blue = PyroService.isBlue(player);
        Vec3 from = player.position();
        double travel = flip ? 4.5 : flying ? 6 : 4.8;
        PyroGeometry.show(player.serverLevel(), Piece.PYRO_JET_STEP, from, from.add(direction.scale(travel)),
                flip ? 2 : 1, blue, player);
        if (flip) flipKick(player, level, forward);
        ArmPosePayload.show(player, flip ? ArmPose.FIRE_FLIP : ArmPose.FIRE_STEP, flip ? PyroGeometry.FLIP_SPIN + 2 : 10);
        sound(player, SoundEvents.FIRECHARGE_USE, .7F, 1.55F);
        sound(player, SoundEvents.BLAZE_SHOOT, .45F, 1.9F);
        return true;
    }

    /** The feet sweep up and over as the body flips back: an arc of fire rises through everything in front. */
    private static void flipKick(ServerPlayer player, int level, Vec3 forward) {
        Vec3 hip = PyroGeometry.hip(player, 1);
        float damage = PyroService.scaled(player, 1 + .3F * level);
        int struck = 0;
        for (LivingEntity target : PyroService.enemies(player, hip, PyroGeometry.FLIP_REACH + 1)) {
            AABB box = target.getBoundingBox();
            if (!PyroGeometry.inCrescent(hip, forward, PyroGeometry.FLIP_REACH + target.getBbWidth() * .5,
                    PyroGeometry.FLIP_HALF_ANGLE, target.position())
                    || box.maxY < hip.y - 1.4 || box.minY > hip.y + 3
                    || !PyroService.exposed(player, hip, box.getCenter())) continue;
            PyroService.burn(player, target, damage, 2);
            PyroService.push(target, forward.scale(.3).add(0, .72, 0));
            if (++struck >= 8) break;
        }
        PyroGeometry.show(player.serverLevel(), Piece.PYRO_FLIP, hip, hip.add(forward.scale(PyroGeometry.FLIP_REACH)), 1,
                PyroService.isBlue(player), player);
        sound(player, SoundEvents.BLAZE_SHOOT, .85F, 1.05F);
    }

    /** They breathe in as the blow goes past, and whoever threw it goes dark: the next punch is the open door. */
    private static void counterflame(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
        if (source != null && source.getEntity() instanceof LivingEntity by && by.distanceToSqr(player) < 144)
            Embers.punched(player, by, Math.max(PyroGeometry.FIST_FIRE, by.getRemainingFireTicks()));
        Fighter fighter = fighter(player);
        fighter.loadedUntil = now(player) + com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, LOADED_TICKS);
        // The rear fist carries the fire, so the counter is always the cross.
        fighter.step = 1;
        fighter.lastStrike = now(player);
        fighter.readyAt = Math.min(fighter.readyAt, now(player));
        PyroGeometry.show(player.serverLevel(), Piece.PYRO_COUNTER, player.position(), player.position(), 1,
                PyroService.isBlue(player), player);
        sound(player, SoundEvents.BLAZE_SHOOT, .8F, 1.95F);
        sound(player, SoundEvents.FIRE_EXTINGUISH, .5F, 1.7F);
        player.displayClientMessage(Component.translatable("pyro.heroesevolved.counterflame")
                .withStyle(ChatFormatting.GOLD), true);
    }

    /** Falls are cushioned for a moment after any dodge, so a flip off a ledge lands on its jets. */
    public static boolean cushion(ServerPlayer player) { return StyleMotion.cushioned(player); }

    // ------------------------------------------------------------------
    // Tick and cleanup
    // ------------------------------------------------------------------

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 5 == 0) {
            for (var entry : List.copyOf(FIGHTERS.entrySet())) {
                if (now >= entry.getValue().loadedUntil) continue;
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null) continue;
                // The loaded fist burns brighter until it's thrown.
                Vec3 fist = PyroGeometry.castingHand(player, 1);
                PyroGeometry.show(player.serverLevel(), Piece.PYRO_FORGE, fist, fist, .7, PyroService.isBlue(player), player);
            }
        }
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void forget(ServerPlayer player) {
        FIGHTERS.remove(player.getUUID());
        StyleMotion.forget(player);
    }

    public static void clear() {
        FIGHTERS.clear();
        StyleMotion.clear();
    }
}
