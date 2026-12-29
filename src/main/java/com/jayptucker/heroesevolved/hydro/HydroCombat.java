package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * Waterbending on the power's one rule: one, two, three is out, round, home. The lash goes past them and lies there; the backhand
 * curls it round behind them; then both hands draw back to the hip and it comes home through them, freezing as it does. Crouched,
 * it goes once round. With the water away it strikes for its owner if it is within {@link HydroGeometry#STRIKES_FOR} blocks of
 * the foe; further, there are only their hands.
 *
 * <p>Flow Step sideways and Geyser Vault back leave the water where they stood, and whoever swings swings through it: the next
 * click brings it home. Forward is the Tow: it goes ahead and takes them with it, or takes them to where it is.
 */
public final class HydroCombat {
    public enum Strike { LASH, BACKHAND, DAGGERS, WHEEL }

    /** Level from which the combo ends in Ice Daggers, crouching whirls a Water Wheel, and a back dodge vaults. */
    public static final int DAGGER_LEVEL = 2;
    static final int COMBO_WINDOW = 22, LASH_GAP = 6, DAGGER_RECOVERY = 14, WHEEL_RECOVERY = 14;
    static final int EVADE_TICKS = 8, CUSHION_TICKS = 40, LOADED_TICKS = 40;
    /** Laid down by a strike or a step and not called, it comes back by itself after this long. */
    static final int IDLES = 60;
    public static final double TOW = 12, TOWS = 1.15;

    private static final class Fighter {
        int step;
        long lastStrike = -1000, readyAt = -1000, dodgeReady = -1000, loadedUntil = -1000;
        ServerPlayer player;
    }
    private static final Map<UUID, Fighter> FIGHTERS = new HashMap<>();

    public static final FightingStyles.Style STYLE = new FightingStyles.Style() {
        @Override public ResourceLocation power() { return ModAbilities.HYDROKINESIS_ID; }
        @Override public int strike(ServerPlayer player) { return HydroCombat.strike(player); }
        @Override public boolean canStrike(ServerPlayer player, LivingEntity target) { return HydroService.hostile(player, target); }
        @Override public boolean dodge(ServerPlayer player, Dodge dodge) { return HydroCombat.dodge(player, dodge); }
        @Override public void counter(ServerPlayer player, DamageSource source) { turnTheTide(player, source); }
        @Override public void tick(MinecraftServer server) { }
        @Override public void forget(ServerPlayer player) { FIGHTERS.remove(player.getUUID()); }
        @Override public void clear() { FIGHTERS.clear(); }
    };

    private HydroCombat() {}

    private static long now(ServerPlayer player) { return player.getServer().overworld().getGameTime(); }
    private static Fighter fighter(ServerPlayer player) {
        Fighter fighter = FIGHTERS.computeIfAbsent(player.getUUID(), id -> new Fighter());
        fighter.player = player;
        return fighter;
    }

    static boolean canFight(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && FightingStyles.fights(p, STYLE) && HydroService.canBend(p) && HydroMoves.mine(p)
                && !Riding.riding(p) && !Whirls.storming(p) && !Arms.legged(p) && Casts.running(p, Tow.class) == null;
    }
    public static boolean isLoaded(ServerPlayer player) {
        Fighter fighter = FIGHTERS.get(player.getUUID());
        return fighter != null && now(player) < fighter.loadedUntil;
    }
    public static boolean isDodging(ServerPlayer player) { return StyleMotion.dashing(player) || Casts.running(player, Tow.class) != null; }

    public static Strike next(ServerPlayer p) {
        Fighter fighter = fighter(p);
        int level = Waters.level(p);
        if (p.isCrouching() && level >= DAGGER_LEVEL) return Strike.WHEEL;
        int step = now(p) - fighter.lastStrike > PlayerTimeSlow.stretch(p, COMBO_WINDOW) ? 0 : fighter.step;
        return step == 2 && level >= DAGGER_LEVEL ? Strike.DAGGERS : step == 1 ? Strike.BACKHAND : Strike.LASH;
    }

    // ---- Strikes

    /** Throws the next strike. Returns 1 if thrown, 0 if it's too soon, and -1 for bare hands. */
    public static int strike(ServerPlayer p) {
        if (!FightingStyles.handsFree(p) || !canFight(p) || Waters.gone(p)) return -1;
        long now = now(p);
        Fighter fighter = fighter(p);
        if (now < fighter.readyAt) return 0;
        Waters.Body b = Waters.pick(p);
        if (b == null || b.worker != null && !(b.worker instanceof Homeward.Trip) || b.shape == Waters.Shape.GUEST) return -1;
        // On its way home already: the hands wait for it.
        if (b.worker != null) return 0;
        boolean loaded = now < fighter.loadedUntil;
        Strike move = next(p);
        LivingEntity foe = StyleHits.aimed(p, HydroGeometry.LASH_REACH, .7);
        if (b.away() && !loaded && move != Strike.DAGGERS && (foe == null || foe.position().distanceTo(b.at) > HydroGeometry.STRIKES_FOR)) return -1;
        if (loaded && !b.away()) loaded = false;
        int cost = loaded ? 0 : move == Strike.LASH || move == Strike.BACKHAND
                ? PowerBalance.styleEnergy("hydrokinesis", "strike", COMMON.hydroStrikeEnergyCost.get()) : PowerBalance.styleEnergy("hydrokinesis", "finisher", COMMON.hydroStrikeEnergyCost.get() * 2);
        if (cost > 0) {
            if (!PlayerEnergyService.tryConsume(p, cost)) { HydroMoves.say(p, "hydro.heroesevolved.too_tired"); return -1; }
            MasteryService.awardEnergySpent(p, cost);
        }
        if (loaded) { fighter.loadedUntil = -1000; move = Strike.DAGGERS; }
        // Called while it is at the waist, there is nothing out there to bring home.
        if (move == Strike.DAGGERS && !b.away()) move = Strike.LASH;
        switch (move) {
            case LASH, BACKHAND -> lash(p, b, foe, move == Strike.BACKHAND);
            case DAGGERS -> {
                Homeward.call(p, b, Homeward.For.DAGGERS, null);
                HydroMoves.pose(p, ArmPose.WATER_DAGGERS, 14);
                HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_HURT_FREEZE, .4F, 1.6F);
                HydroMoves.sound(p, p.position(), SoundEvents.GLASS_BREAK, .4F, 1.8F);
            }
            case WHEEL -> { Waters.stopWork(b); Casts.start(new Whips.Round(p, b, HydroGeometry.WHEEL_RADIUS, 2.4)); HydroService.douse(p, p.position().add(0, .5, 0), 2); }
        }
        fighter.lastStrike = now;
        fighter.step = move == Strike.DAGGERS || move == Strike.WHEEL ? 0 : move == Strike.BACKHAND ? 2 : 1;
        fighter.readyAt = now + PlayerTimeSlow.stretch(p, switch (move) { case DAGGERS -> DAGGER_RECOVERY; case WHEEL -> WHEEL_RECOVERY; default -> LASH_GAP; });
        return 1;
    }

    /** Out past them, or round to the other side of them. */
    private static void lash(ServerPlayer p, Waters.Body b, LivingEntity foe, boolean round) {
        Vec3 from = Waters.from(b), ahead = HydroMoves.level(p);
        Vec3 mark = foe != null ? Casts.centre(foe) : StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), HydroGeometry.LASH_REACH);
        Vec3 way = foe != null ? Swells.flat(foe.position().subtract(p.position()), ahead) : ahead;
        // Behind them, a little to the side it was swung from: the backhand carries it across to the other.
        Vec3 side = StyleHits.right(way).scale(round ? -1.3 : 1.1);
        Vec3 past = foe != null ? foe.position().add(way.scale(foe.getBbWidth() * .5 + 1.7)).add(side) : mark;
        if (foe != null && !HydroService.exposed(p, mark, past.add(0, .6, 0))) past = foe.position().add(way.scale(foe.getBbWidth() * .5 + .4));
        if (foe != null) {
            HydroService.hit(p, foe, HydroMoves.damage(p, round ? 1.2 : 1.1));
            Casts.move(foe, (round ? way.scale(-.16) : way.scale(.16)).add(0, .05, 0).add(foe.getDeltaMovement().scale(.4)));
        } else HydroService.douse(p, mark, 0);
        HydroMoves.show(p, Piece.HYDRO_PAST, from, past, HydroMoves.look(p, round ? 2 : 1), foe != null ? foe : p);
        HydroMoves.pose(p, round ? ArmPose.WATER_BACKHAND : ArmPose.WATER_LASH, 10);
        p.swing(InteractionHand.MAIN_HAND, false);
        HydroMoves.sound(p, mark, SoundEvents.PLAYER_SPLASH, .45F, round ? 1.55F : 1.75F);
        HydroMoves.sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .4F, round ? 1.6F : 1.85F);
        Waters.lie(b, past);
        if (b.away()) b.idles = now(p) + IDLES;
    }

    /** What the third blow does as it goes through: they are cold, and with Brine Edge a soaked one stops dead. */
    static void ice(ServerPlayer p, LivingEntity t) {
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false, true), p);
        HydroMoves.show(p, Piece.HYDRO_ICED, Casts.centre(t), Casts.centre(t), t.getBbHeight(), t);
        if (HydroMoves.has(p, "hydro_brine_edge") && !Casts.boss(t)) CryoService.freezeSolid(t, 20, p);
    }

    // ---- Dodges

    public static boolean dodge(ServerPlayer p, Dodge dodge) {
        if (!canFight(p) || p.isPassenger() || p.isFallFlying() || StyleMotion.dashing(p)) return false;
        Fighter fighter = fighter(p);
        long now = now(p);
        if (now < fighter.dodgeReady) return false;
        boolean vault = dodge == Dodge.BACK && Waters.level(p) >= DAGGER_LEVEL;
        Waters.Body b = Waters.gone(p) ? null : Waters.pick(p);
        List<Vec3> road = dodge == Dodge.FORWARD && b != null ? tow(p, b) : null;
        int cost = PowerBalance.styleEnergy("hydrokinesis", vault ? "back_dodge" : "dodge", COMMON.hydroDodgeEnergyCost.get() + (vault ? 3 : 0));
        if (cost > 0) {
            if (!PlayerEnergyService.tryConsume(p, cost)) { HydroMoves.say(p, "hydro.heroesevolved.too_tired"); return false; }
            MasteryService.awardEnergySpent(p, cost);
        }
        Vec3 forward = HydroMoves.level(p), right = StyleHits.right(forward);
        Vec3 way = switch (dodge) { case LEFT -> right.scale(-1); case RIGHT -> right; case BACK -> forward.scale(-1); case FORWARD -> forward; };
        Vec3 from = p.position();
        if (road != null) {
            Waters.stopWork(b);
            Casts.start(new Tow(p, b, road));
        } else if (vault) {
            StyleMotion.dash(p, way.scale(.58), .9, 1, HydroGeometry.VAULT_FLIP, true, false);
            geyser(p, from, forward);
        } else {
            // A skate, not a hop: low and fast, on a sheet of water.
            StyleMotion.dash(p, way.scale(1.05), p.onGround() ? .1 : .04, HydroGeometry.STEP_TICKS, HydroGeometry.STEP_TICKS + 2, false, false);
            HydroMoves.show(p, Piece.HYDRO_FLOW, from, from.add(way.scale(4.6)), 1, p);
            if (HydroMoves.has(p, "hydro_1_0")) Waters.wet(p, List.of(from, from.add(way.scale(4.6))));
        }
        // It stays where they stood, and whoever swings swings through it.
        if (road == null && b != null && !b.away() && b.worker == null) { Waters.set(b, Waters.Shape.LYING, from, from, 0, List.of()); b.idles = now + IDLES; }
        com.jayptucker.heroesevolved.newpower.Press.dodge(p, null);
        StyleMotion.evade(p, EVADE_TICKS);
        StyleMotion.cushion(p, CUSHION_TICKS);
        fighter.dodgeReady = now + PlayerTimeSlow.stretch(p, PowerBalance.styleCooldown("hydrokinesis", "dodge", COMMON.hydroDodgeCooldownTicks.get()));
        HydroMoves.pose(p, road != null ? ArmPose.WATER_TOWED : vault ? ArmPose.WATER_VAULT : ArmPose.WATER_FLOW, road != null ? 20 : vault ? HydroGeometry.VAULT_FLIP + 2 : 10);
        HydroMoves.sound(p, from, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .7F, vault ? .8F : 1.3F);
        return true;
    }

    /** Where it would take them: to where it is, or twelve blocks ahead. */
    private static List<Vec3> tow(ServerPlayer p, Waters.Body b) {
        Vec3 from = p.position();
        if (b.away() && b.at.distanceToSqr(from) > 9 && b.shape != Waters.Shape.GUEST) return HydroGeometry.road(p.serverLevel(), from, b.at, (int) HydroGeometry.LEASH + 12);
        List<Vec3> road = HydroGeometry.slope(p.serverLevel(), from, HydroMoves.level(p), TOW);
        return HydroGeometry.length(road) < 2 ? null : road;
    }
    /** Low over the ground behind it. */
    static final class Tow extends HydroMoves.Flow {
        private final List<Vec3> road; private final double length; private double far; private Vec3 was; private int stuck;
        Tow(ServerPlayer p, Waters.Body b, List<Vec3> road) {
            super(p, b);
            this.road = road; length = HydroGeometry.length(road); was = p.position();
            HydroMoves.show(p, Piece.HYDRO_TOWED, p.position(), road.getLast(), HydroMoves.look(p, 1), p);
            Waters.set(b, Waters.Shape.HELD, p.position(), road.getLast(), 0, List.of());
        }
        @Override protected boolean tick() {
            b.at = p.position();
            far = Math.min(length, far + TOWS);
            Vec3 goal = HydroGeometry.along(road, far).add(0, .12, 0), way = goal.subtract(p.position());
            if (age > 2 && p.position().distanceToSqr(was) < .04 && ++stuck > 3) return false;
            was = p.position();
            StyleMotion.push(p, way.length() > 2 ? way.normalize().scale(2) : way);
            p.resetFallDistance(); StyleMotion.cushion(p, 30);
            if (age % 10 == 0) HydroMoves.pose(p, ArmPose.WATER_TOWED, 14);
            return (far < length || way.lengthSqr() > .4) && age < 60 && !p.isShiftKeyDown();
        }
        @Override void letGo() { StyleMotion.push(p, p.getDeltaMovement().scale(.35)); HydroMoves.unpose(p); }
        @Override void settle() { Waters.wet(p, road); Waters.home(b); }
    }

    /** A column of it bursts up where the vault began: whoever is on it or just in front goes up with it. */
    private static void geyser(ServerPlayer p, Vec3 from, Vec3 forward) {
        Vec3 center = from.add(forward.scale(.8));
        for (LivingEntity t : HydroService.enemies(p, center.add(0, .8, 0), HydroGeometry.VAULT_RADIUS + 1)) {
            if (t.position().subtract(center).horizontalDistance() > HydroGeometry.VAULT_RADIUS + t.getBbWidth() * .5 || Math.abs(t.getY() - from.y) > 2) continue;
            HydroService.hit(p, t, HydroMoves.damage(p, 1.6));
            Casts.move(t, forward.scale(.25).add(0, .9, 0));
        }
        HydroMoves.show(p, Piece.HYDRO_VAULT, from, from.add(forward), HydroGeometry.VAULT_RADIUS, p);
        HydroMoves.sound(p, from, SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1, 1.2F);
        CameraShakePayload.sendAround(p.serverLevel(), from, 8, .12F, 4);
    }

    /** They have swung through it: the next click brings it home. */
    private static void turnTheTide(ServerPlayer p, DamageSource source) {
        Fighter fighter = fighter(p);
        long now = now(p);
        fighter.loadedUntil = now + PlayerTimeSlow.stretch(p, LOADED_TICKS);
        fighter.readyAt = Math.min(fighter.readyAt, now);
        Press.dodge(p, source.getEntity() instanceof LivingEntity t && t != p ? t : null);
        Waters.Body b = Waters.lying(p);
        if (b != null) HydroMoves.show(p, Piece.HYDRO_RING, b.at, b.at, 1.2, null);
        HydroMoves.sound(p, p.position(), SoundEvents.PLAYER_SPLASH, .8F, 1.6F);
        HydroMoves.sound(p, p.position(), SoundEvents.CONDUIT_AMBIENT_SHORT, .6F, 1.8F);
        p.displayClientMessage(Component.translatable("hydro.heroesevolved.turn_the_tide").withStyle(ChatFormatting.AQUA), true);
    }
}
