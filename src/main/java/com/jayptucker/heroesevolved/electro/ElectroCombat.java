package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.events.ElectroEvents;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON;

/**
 * The electrokinetic's fighting style: lightning thrown from the fists at close range, built on Pyrokinesis's firebending.
 *
 * <p>An empty-handed left click throws the next strike of a combo: a spark jab from the lead fist and a spark cross from
 * the rear, each an arc that seeks the nearest body near the aim; then (from level 2) a Thunderclap, both palms slammed
 * together to throw a fan of lightning across everything in front. Crouching turns the click into a Grounding Strike, a
 * palm driven into the floor that sends a ring of current out along the ground. Movement (Left Alt) with left or right is an Arc
 * Step, a flash sideways as a bolt; back (level 2) is a Flashback, a snap backward that leaves a charge of static where
 * you stood, which bursts a moment later. A blow evaded during a dodge is a Ground Out: the next spark is free, and arcs
 * through the attacker and on to the foes beside them.</p>
 *
 * <p>The combo is the rule of the whole power: the jab puts its foe on the line ({@link Circuit}), the cross winds a turn
 * round it, and the clap closes the circuit. Fighting with wet hands still sends the current back through you.</p>
 */
public final class ElectroCombat {
    public enum Strike { JAB, CROSS, CLAP, GROUND }

    /** Level from which the combo ends in a Thunderclap, crouching grounds, and a back dodge leaves a charge. */
    public static final int CLAP_LEVEL = 2;
    static final int COMBO_WINDOW = 18, JAB_GAP = 5, CLAP_RECOVERY = 12, GROUND_RECOVERY = 14;
    static final int EVADE_TICKS = 8, CUSHION_TICKS = 30, LOADED_TICKS = 40;

    private static final class Fighter {
        int step;
        long lastStrike = -1000, readyAt = -1000, dodgeReady = -1000, loadedUntil = -1000;
        UUID grounded;
        ServerPlayer player;
    }
    /** A Flashback's static, left where the dodge began, bursting at {@code due}. */
    private record Decoy(ServerPlayer owner, ServerLevel level, Vec3 at, long due, int powerLevel) {}

    /** The line an Arc Step left behind, at chest height: whoever runs through it is on the circuit. */
    private record Trip(ServerPlayer owner, ServerLevel level, Vec3 from, Vec3 to, long until, Set<UUID> caught) {}

    private static final List<Trip> TRIPS = new ArrayList<>();
    private static final Map<UUID, Fighter> FIGHTERS = new HashMap<>();
    private static final List<Decoy> DECOYS = new ArrayList<>();

    public static final FightingStyles.Style STYLE = new FightingStyles.Style() {
        @Override public net.minecraft.resources.ResourceLocation power() {
            return com.jayptucker.heroesevolved.ability.registry.ModAbilities.ELECTROKINESIS_ID;
        }
        @Override public int strike(ServerPlayer player) { return ElectroCombat.strike(player); }
        @Override public boolean canStrike(ServerPlayer player, LivingEntity target) { return ElectroService.hostile(player, target); }
        @Override public boolean dodge(ServerPlayer player, Dodge dodge) { return ElectroCombat.dodge(player, dodge); }
        @Override public void counter(ServerPlayer player, DamageSource source) { groundOut(player, source); }
        @Override public void tick(MinecraftServer server) { ElectroCombat.tick(server); }
        @Override public void forget(ServerPlayer player) { ElectroCombat.forget(player); }
        @Override public void clear() { FIGHTERS.clear(); DECOYS.clear(); TRIPS.clear(); }
    };

    private ElectroCombat() {}

    private static long now(ServerPlayer player) { return player.getServer().overworld().getGameTime(); }

    private static Fighter fighter(ServerPlayer player) {
        Fighter fighter = FIGHTERS.computeIfAbsent(player.getUUID(), id -> new Fighter());
        fighter.player = player;
        return fighter;
    }

    /** The style needs the power, and arms not already busy with a stream, a surge or a Blackout's wind-up. */
    static boolean canFight(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && FightingStyles.fights(player, STYLE) && PowerRules.canAct(player)
                && ElectroService.canStartCast(player);
    }

    public static boolean isLoaded(ServerPlayer player) {
        Fighter fighter = FIGHTERS.get(player.getUUID());
        return fighter != null && now(player) < fighter.loadedUntil;
    }

    public static boolean isDodging(ServerPlayer player) { return StyleMotion.dashing(player); }

    public static int pendingDecoys(ServerPlayer player) {
        return (int) DECOYS.stream().filter(d -> d.owner == player).count();
    }

    /** The strike the next click throws. */
    public static Strike next(ServerPlayer player) {
        Fighter fighter = fighter(player);
        int level = PlayerProgressionService.getLevel(player);
        if (player.isCrouching() && level >= CLAP_LEVEL) return Strike.GROUND;
        int step = now(player) - fighter.lastStrike > com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, COMBO_WINDOW) ? 0 : fighter.step;
        return step == 2 && level >= CLAP_LEVEL ? Strike.CLAP : step == 1 ? Strike.CROSS : Strike.JAB;
    }

    // ------------------------------------------------------------------
    // Strikes
    // ------------------------------------------------------------------

    /** Throws the next strike. Returns 1 if thrown, 0 if it's too soon, and -1 if no lightning can be thrown at all. */
    public static int strike(ServerPlayer player) {
        if (!FightingStyles.handsFree(player) || !canFight(player)) return -1;
        long now = now(player);
        Fighter fighter = fighter(player);
        if (now < fighter.readyAt) return 0;
        Strike move = next(player);
        boolean loaded = now < fighter.loadedUntil && move != Strike.GROUND;
        int cost = loaded ? 0 : move == Strike.JAB || move == Strike.CROSS
                ? com.jayptucker.heroesevolved.ability.PowerBalance.styleEnergy("electrokinesis", "strike", COMMON.electroStrikeEnergyCost.get()) : com.jayptucker.heroesevolved.ability.PowerBalance.styleEnergy("electrokinesis", "finisher", COMMON.electroClapEnergyCost.get());
        if (cost > 0) {
            if (!PlayerEnergyService.tryConsume(player, cost)) {
                player.displayClientMessage(Component.translatable("electro.heroesevolved.too_tired"), true);
                return -1;
            }
            MasteryService.awardEnergySpent(player, cost);
        }
        int level = Math.max(1, PlayerProgressionService.getLevel(player));
        // A loaded spark is always the cross, even when the combo was due a clap.
        if (loaded && move == Strike.CLAP) move = Strike.CROSS;
        switch (move) {
            case JAB -> spark(player, level, false, loaded ? fighter : null);
            case CROSS -> spark(player, level, true, loaded ? fighter : null);
            case CLAP -> thunderclap(player, level);
            case GROUND -> ground(player, level);
        }
        if (loaded) { fighter.loadedUntil = -1000; fighter.grounded = null; }
        fighter.lastStrike = now;
        fighter.step = move == Strike.CLAP || move == Strike.GROUND ? 0 : (fighter.step + 1) % (level >= CLAP_LEVEL ? 3 : 2);
        fighter.readyAt = now + com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, switch (move) {
            case CLAP -> CLAP_RECOVERY;
            case GROUND -> GROUND_RECOVERY;
            default -> JAB_GAP;
        });
        backfireIfWet(player, level);
        return 1;
    }

    /**
     * A spark from the fist. It seeks the nearest exposed foe within a wide tube round the aim, as lightning finds the
     * nearest conductor; with nothing there it cracks against the first block, or fizzles out in the air. A spark
     * Ground Out loaded arcs through the attacker first and leaps on to up to three foes near them.
     */
    private static void spark(ServerPlayer player, int level, boolean rear, Fighter loaded) {
        ServerLevel world = player.serverLevel();
        Vec3 eye = player.getEyePosition(), aim = player.getLookAngle().normalize();
        var hit = world.clip(new ClipContext(eye, eye.add(aim.scale(ElectroGeometry.SPARK_REACH)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double length = eye.distanceTo(hit.getLocation());
        LivingEntity target = loaded == null ? null : grounded(player, loaded);
        if (target == null) target = seek(player, eye, aim, length);
        Vec3 fist = ElectroGeometry.fist(player, 1, rear);
        float damage = .8F + .2F * level;
        if (loaded != null) damage *= 1.5F;
        Vec3 end;
        if (target != null) {
            end = target.getBoundingBox().getCenter();
            ElectroService.shock(player, target, damage);
            // The jab leaves a line on them; the cross pulls it tight round them, a step in toward the next blow.
            Circuit.link(player, target, 1, false);
            Vec3 pull = rear && loaded == null && target.distanceToSqr(player) > 6 && !com.jayptucker.heroesevolved.newpower.Casts.boss(target) ? aim.scale(-.34) : aim.scale(.18);
            StyleMotion.push(target, pull.add(0, .05, 0).add(target.getDeltaMovement().scale(.4)));
            if (loaded != null) chain(player, target, damage * .7F);
        } else {
            end = hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? hit.getLocation()
                    : eye.add(aim.scale(Math.min(length, 5.5)));
        }
        ElectroGeometry.show(world, Piece.ELECTRO_SPARK, fist, end,
                (target == null ? .7 : 1) + (loaded != null ? ElectroGeometry.CHAINED : 0), player);
        ArmPosePayload.show(player, rear ? ArmPose.ELECTRO_CROSS : ArmPose.ELECTRO_JAB, 9);
        player.swing(InteractionHand.MAIN_HAND, false);
        sound(player, ModSounds.ELECTRO_ZAP.get(), loaded != null ? .55F : .35F, loaded != null ? .95F : rear ? 1.04F : 1.1F);
        if (target != null) sound(player, SoundEvents.COPPER_BULB_TURN_ON, .4F, 1.9F);
    }

    /** The foe Ground Out remembers, if they are still alive, near and in sight. */
    private static LivingEntity grounded(ServerPlayer player, Fighter fighter) {
        if (fighter.grounded == null) return null;
        var entity = player.serverLevel().getEntity(fighter.grounded);
        if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.distanceToSqr(player) > 16 * 16
                || !ElectroService.visible(player, player.getEyePosition(), living.getBoundingBox().getCenter())) return null;
        return living;
    }

    private static LivingEntity seek(ServerPlayer player, Vec3 eye, Vec3 aim, double length) {
        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        AABB box = new AABB(eye, eye.add(aim.scale(length))).inflate(ElectroGeometry.SPARK_SEEK + 1);
        for (LivingEntity candidate : player.serverLevel().getEntitiesOfClass(LivingEntity.class, box,
                e -> e != player && ElectroService.hostile(player, e))) {
            Vec3 center = candidate.getBoundingBox().getCenter(), delta = center.subtract(eye);
            double along = delta.dot(aim), reach = ElectroGeometry.SPARK_SEEK + candidate.getBbWidth() * .5;
            double off = delta.subtract(aim.scale(along)).lengthSqr();
            if (along < 0 || along > length + .4 || off > reach * reach
                    || !ElectroService.visible(player, eye, center)) continue;
            // Nearer the line wins over nearer the fighter: the arc goes where it was thrown.
            double score = along + off * 3;
            if (score < best) { best = score; target = candidate; }
        }
        return target;
    }

    /** Leaps from the first foe to up to three more within six blocks of the last. */
    private static void chain(ServerPlayer player, LivingEntity first, float damage) {
        ServerLevel world = player.serverLevel();
        Set<UUID> struck = new HashSet<>();
        struck.add(first.getUUID());
        LivingEntity from = first;
        for (int i = 0; i < 3; i++) {
            LivingEntity next = null;
            double best = 36;
            for (LivingEntity candidate : world.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(6),
                    e -> e != player && !struck.contains(e.getUUID()) && ElectroService.hostile(player, e))) {
                double d = candidate.distanceToSqr(from);
                if (d < best && from.hasLineOfSight(candidate)) { best = d; next = candidate; }
            }
            if (next == null) return;
            struck.add(next.getUUID());
            ElectroGeometry.show(world, Piece.ELECTRO_ARC, from.getBoundingBox().getCenter(), next.getBoundingBox().getCenter(),
                    .8, null, 1 + i);
            ElectroService.shock(player, next, damage);
            from = next;
        }
    }

    /** Both palms slammed together, whoever is nearest standing in the gap between them: a fan of lightning across everything in front, and the circuit closes. */
    private static void thunderclap(ServerPlayer player, int level) {
        ServerLevel world = player.serverLevel();
        Vec3 forward = ElectroGeometry.level(player.getLookAngle(), player.getYRot());
        Vec3 palms = ElectroGeometry.clap(player, 1, forward);
        boolean open = Circuit.open(player);
        double reach = ElectroGeometry.CLAP_REACH;
        float damage = .8F + .2F * level;
        int struck = 0;
        LivingEntity between = null;
        for (LivingEntity target : world.getEntitiesOfClass(LivingEntity.class, new AABB(palms, palms).inflate(reach + 1),
                e -> e != player && ElectroService.hostile(player, e))) {
            AABB box = target.getBoundingBox();
            if (!ElectroGeometry.inCone(palms, forward, reach + target.getBbWidth() * .5, ElectroGeometry.CLAP_HALF_ANGLE,
                    target.position()) || box.maxY < palms.y - 1.8 || box.minY > palms.y + 1.6
                    || !ElectroService.visible(player, palms, box.getCenter())) continue;
            ElectroService.shock(player, target, damage);
            Vec3 out = target.position().subtract(player.position()).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? forward : out.normalize();
            StyleMotion.push(target, out.scale(.7).add(forward.scale(.15)).add(0, .3, 0));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
            if (between == null || target.distanceToSqr(player) < between.distanceToSqr(player)) between = target;
            if (++struck >= 8) break;
        }
        if (open) Circuit.close(player, .8, Circuit.How.PALM, between);
        ElectroGeometry.show(world, Piece.ELECTRO_CLAP, palms, palms.add(forward.scale(reach)), reach, player);
        ArmPosePayload.show(player, ArmPose.ELECTRO_CLAP, 12);
        sound(player, ModSounds.ELECTRO_BOLT.get(), .8F, open ? 1.0F : 1.08F);
        CameraShakePayload.sendAround(world, palms, 12, open ? .2F : .14F, 5);
    }

    /** A palm driven into the floor: a ring of current runs out along the ground and jolts everyone on it. */
    private static void ground(ServerPlayer player, int level) {
        ServerLevel world = player.serverLevel();
        Vec3 feet = player.position();
        double radius = ElectroGeometry.GROUND_RADIUS;
        float damage = .8F + .2F * level;
        int struck = 0;
        for (LivingEntity target : world.getEntitiesOfClass(LivingEntity.class, new AABB(feet, feet).inflate(radius + 1, 2, radius + 1),
                e -> e != player && ElectroService.hostile(player, e))) {
            if (Math.abs(target.getY() - feet.y) > 1.5
                    || target.position().subtract(feet).horizontalDistance() > radius + target.getBbWidth() * .5
                    || !ElectroService.visible(player, feet.add(0, .4, 0), target.getBoundingBox().getCenter())) continue;
            ElectroService.shock(player, target, damage);
            Vec3 out = target.position().subtract(feet).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? ElectroGeometry.level(player.getLookAngle(), player.getYRot()) : out.normalize();
            StyleMotion.push(target, out.scale(.45).add(0, .45, 0));
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
            if (++struck >= 12) break;
        }
        ElectroGeometry.show(world, Piece.ELECTRO_GROUND_ARC, feet, feet.add(ElectroGeometry.level(player.getLookAngle(),
                player.getYRot())), radius, player);
        ArmPosePayload.show(player, ArmPose.ELECTRO_SLAM, 14);
        sound(player, ModSounds.ELECTRO_BOLT.get(), .9F, .95F);
        sound(player, SoundEvents.COPPER_BULB_TURN_OFF, 1, .6F);
        CameraShakePayload.sendAround(world, feet, 10, .12F, 4);
    }

    // ------------------------------------------------------------------
    // Dodges
    // ------------------------------------------------------------------

    /** Movement with a direction: an Arc Step to the side, or (from level 2) a Flashback that leaves static behind. */
    public static boolean dodge(ServerPlayer player, Dodge dodge) {
        if (!canFight(player) || player.isPassenger() || player.isFallFlying() || StyleMotion.dashing(player)) return false;
        Fighter fighter = fighter(player);
        long now = now(player);
        if (now < fighter.dodgeReady) return false;
        int level = Math.max(1, PlayerProgressionService.getLevel(player));
        boolean flashback = dodge == Dodge.BACK && level >= CLAP_LEVEL;
        int cost = com.jayptucker.heroesevolved.ability.PowerBalance.styleEnergy("electrokinesis", flashback ? "back_dodge" : "dodge", COMMON.electroDodgeEnergyCost.get() + (flashback ? 3 : 0));
        if (cost > 0) {
            if (!PlayerEnergyService.tryConsume(player, cost)) {
                player.displayClientMessage(Component.translatable("electro.heroesevolved.too_tired"), true);
                return false;
            }
            MasteryService.awardEnergySpent(player, cost);
        }
        Vec3 forward = ElectroGeometry.level(player.getLookAngle(), player.getYRot());
        Vec3 right = new Vec3(-forward.z, 0, forward.x);
        Vec3 direction = switch (dodge) {
            case LEFT -> right.scale(-1);
            case RIGHT -> right;
            case BACK -> forward.scale(-1);
            case FORWARD -> forward;
        };
        // A flash, not a jump: the body is pushed hard and almost level, for three ticks.
        double speed = flashback ? 1.95 : 1.65;
        Vec3 from = player.position();
        StyleMotion.dash(player, direction.scale(speed), player.onGround() ? .12 : .04, ElectroGeometry.STEP_TICKS,
                ElectroGeometry.STEP_TICKS + 2, false, false);
        StyleMotion.evade(player, EVADE_TICKS);
        StyleMotion.cushion(player, CUSHION_TICKS);
        fighter.dodgeReady = now + com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, com.jayptucker.heroesevolved.ability.PowerBalance.styleCooldown("electrokinesis", "dodge", COMMON.electroDodgeCooldownTicks.get()));

        double travel = speed * ElectroGeometry.STEP_TICKS;
        ServerLevel world = player.serverLevel();
        ElectroGeometry.show(world, Piece.ELECTRO_ARC_STEP, from, from.add(direction.scale(travel)), flashback ? 2 : 1, player);
        if (flashback) {
            DECOYS.add(new Decoy(player, world, from, now + ElectroGeometry.FLASHBACK_FUSE, level));
            ElectroGeometry.show(world, Piece.ELECTRO_DECOY, from, from.add(forward), ElectroGeometry.FLASHBACK_RADIUS, player);
        }
        ArmPosePayload.show(player, flashback ? ArmPose.ELECTRO_FLASH : ArmPose.ELECTRO_STEP, 10);
        sound(player, ModSounds.ELECTRO_ZAP.get(), .55F, 1.05F);
        Vec3 chest = new Vec3(0, 1.15, 0);
        TRIPS.add(new Trip(player, world, from.add(chest), from.add(direction.scale(travel)).add(chest), now + ElectroGeometry.TRIP_STAYS, new HashSet<>()));
        ElectroGeometry.show(world, Piece.ELECTRO_TRIP_LINE, from.add(chest), from.add(direction.scale(travel)).add(chest), 1, null);
        com.jayptucker.heroesevolved.newpower.Press.dodge(player, null);
        return true;
    }

    /** A blow passed through a flash: the attacker is grounded, and the next spark goes through them to their friends. */
    private static void groundOut(ServerPlayer player, DamageSource source) {
        Fighter fighter = fighter(player);
        long now = now(player);
        fighter.loadedUntil = now + com.jayptucker.heroesevolved.time.PlayerTimeSlow.stretch(player, LOADED_TICKS);
        fighter.grounded = source.getEntity() instanceof LivingEntity attacker && attacker != player ? attacker.getUUID() : null;
        // The rear fist carries the charge, so the counter is always the cross.
        fighter.step = 1;
        fighter.lastStrike = now;
        fighter.readyAt = Math.min(fighter.readyAt, now);
        com.jayptucker.heroesevolved.newpower.Press.dodge(player, source.getEntity() instanceof LivingEntity attacker && attacker != player ? attacker : null);
        Rungs.RUNGS.give(player, 1, false);
        ElectroGeometry.show(player.serverLevel(), Piece.ELECTRO_GROUND_OUT, player.position(), player.position(), 1, player);
        sound(player, ModSounds.ELECTRO_ZAP.get(), .7F, 1.0F);
        sound(player, ModSounds.ELECTRO_POWER_UP.get(), .4F, 1.2F);
        player.displayClientMessage(Component.translatable("electro.heroesevolved.ground_out").withStyle(ChatFormatting.AQUA), true);
    }

    private static void backfireIfWet(ServerPlayer player, int level) {
        if (player.isInWaterOrBubble()) ElectroService.jolt(player, .5F + level * .25F);
    }

    // ------------------------------------------------------------------
    // Tick and cleanup
    // ------------------------------------------------------------------

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (Decoy decoy : List.copyOf(DECOYS)) {
            if (now < decoy.due) continue;
            DECOYS.remove(decoy);
            ServerPlayer owner = decoy.owner;
            if (!owner.isAlive() || owner.serverLevel() != decoy.level || !PowerRules.canAct(owner)) continue;
            burst(owner, decoy);
        }
        TRIPS.removeIf(t -> now > t.until || !t.owner.isAlive() || t.owner.level() != t.level);
        if (now % 2 == 0) for (Trip trip : List.copyOf(TRIPS)) trip(trip);
        if (now % 5 == 0) {
            for (Fighter fighter : List.copyOf(FIGHTERS.values())) {
                if (now >= fighter.loadedUntil) continue;
                ServerPlayer player = fighter.player;
                if (player == null || !player.isAlive()) continue;
                Vec3 fist = ElectroGeometry.fist(player, 1, true);
                ElectroGeometry.show(player.serverLevel(), Piece.ELECTRO_LOADED, fist, fist, 1, player);
            }
        }
    }

    private static void trip(Trip trip) {
        AABB box = new AABB(trip.from, trip.to).inflate(1.2);
        for (LivingEntity target : trip.level.getEntitiesOfClass(LivingEntity.class, box, e -> e != trip.owner && !trip.caught.contains(e.getUUID()) && ElectroService.hostile(trip.owner, e))) {
            AABB body = target.getBoundingBox().inflate(ElectroGeometry.TRIP_NEAR - .4);
            if (!body.contains(trip.from) && body.clip(trip.from, trip.to).isEmpty()) continue;
            trip.caught.add(target.getUUID());
            ElectroService.shock(trip.owner, target, ElectroMoves.damage(trip.owner, 1.2));
            Circuit.link(trip.owner, target, 1, false);
            ElectroGeometry.show(trip.level, Piece.ELECTRO_PULSE, target.position(), target.position(), .7, null);
        }
    }

    /** The static a Flashback left goes off: anyone standing in it is jolted and locked up for a moment. */
    private static void burst(ServerPlayer owner, Decoy decoy) {
        float damage = 3 + .6F * decoy.powerLevel;
        Vec3 at = decoy.at;
        double radius = ElectroGeometry.FLASHBACK_RADIUS;
        for (LivingEntity target : decoy.level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 1, 2, radius + 1),
                e -> e != owner && ElectroService.hostile(owner, e))) {
            if (target.position().subtract(at).horizontalDistance() > radius + target.getBbWidth() * .5
                    || Math.abs(target.getY() - at.y) > 2) continue;
            ElectroService.shock(owner, target, damage);
            Circuit.link(owner, target, 1, false);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 4));
            StyleMotion.push(target, target.position().subtract(at).multiply(1, 0, 1).normalize().scale(.35).add(0, .3, 0));
        }
        decoy.level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, .8F, 1.1F);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void forget(ServerPlayer player) {
        FIGHTERS.remove(player.getUUID());
        DECOYS.removeIf(d -> d.owner == player);
        TRIPS.removeIf(t -> t.owner == player);
    }
}
