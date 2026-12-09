package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.entity.QuakeDebrisEntity;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * What every power's awakening does for an ally it woke to save (Superspeed fetches them to its side and Flight carries them off
 * instead; see {@link SpeedRelay} and {@link FlightRescue}). The owner's own release still plays where
 * they stand; this reaches across to the ward and ends <em>their</em> fight in the power's own way.
 */
final class WardRelease {
    private WardRelease() {}

    /** While the power charges, a thread of it runs to the ward, so everyone can see who it is for. */
    static void charge(String power, ServerPlayer owner, LivingEntity ward, int age, Kind kind) {
        ServerLevel level = owner.serverLevel();
        if (age % 8 == 0) {
            AbilityEffects.send(level, Kind.PROPHECY_THREAD, owner.getEyePosition(), ward.getEyePosition(), 1);
            AbilityEffects.send(level, kind, ward.position(), ward.getEyePosition(), 0.5);
        }
    }

    static void apply(String power, ServerPlayer owner, LivingEntity ward) {
        ServerLevel level = owner.serverLevel();
        List<LivingEntity> threats = Danger.threats(owner, ward, 12);
        if (ward != owner) AbilityEffects.send(level, Kind.PROPHECY_THREAD, owner.getEyePosition(), ward.getEyePosition(), 1.5);
        switch (power) {
            case "invisibility" -> {
                // A shield projected round them for ten seconds: nothing gets through, and it bursts when it ends.
                com.jayptucker.heroesevolved.invisibility.ForceFieldService.awakenShield(owner, ward, SHIELD_TICKS);
                PowerIntroService.shieldWard(ward, SHIELD_TICKS);
                AbilityEffects.send(level, Kind.OPTIC_BURST, ward.position(), ward.getEyePosition(), 3);
            }
            case "phasing" -> {
                // The ground closes round them as a shell of rock for five seconds (nothing reaches them), then it
                // bursts and its pieces throw everything that was on them clear.
                int shell = com.jayptucker.heroesevolved.phasing.EarthGeometry.SHELL_TICKS;
                PowerIntroService.shieldWard(ward, shell + 4);
                com.jayptucker.heroesevolved.phasing.EarthGeometry.show(level, com.jayptucker.heroesevolved.styles.Piece.EARTH_AWAKEN_SHELL,
                        ward.position(), ward.position().add(0, 1, 0), (float) com.jayptucker.heroesevolved.phasing.EarthGeometry.shellRadius(ward),
                        null, com.jayptucker.heroesevolved.phasing.EarthGeometry.earthUnder(level, ward.position().add(0, .3, 0), true));
                AbilityEffects.send(level, Kind.DENSITY_SLAM, ward.position(), ward.position().add(0, 1, 0), 4);
                sound(level, ward, SoundEvents.WARDEN_DIG, 1.2F, 0.8F);
                com.jayptucker.heroesevolved.combat.PowerCombos.later(owner.getServer(), shell, () -> shellBursts(owner, ward));
            }
            case "empathic_mimicry" -> {
                // Their attackers' strength drains through the owner into the ward.
                for (LivingEntity threat : Danger.threats(owner, ward, 8)) {
                    threat.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
                    AbilityEffects.send(level, Kind.PROPHECY_THREAD, threat.getEyePosition(), ward.getEyePosition(), 1);
                    shove(threat, ward.position(), 0.8, 0.3);
                }
                ward.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                ward.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 0));
            }
            case "telepathy" -> {
                // A psychic shout into every mind attacking them: they turn on each other, and players run.
                for (LivingEntity threat : threats) PrivateGlow.glow(owner, threat, 120);
                shout(owner, ward, threats);
                AbilityEffects.send(level, Kind.PSYCHIC_PUSH, ward.position(), ward.position().add(0, 1, 0), 10);
            }
            case "cryokinesis" -> {
                // Everything round them freezes solid where it stands: everything but them and their friends.
                for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, ward.getBoundingBox().inflate(FREEZE_REACH),
                        e -> e != ward && e != owner && e.isAlive() && !e.isSpectator() && !Danger.ally(owner, e)
                                && e.distanceToSqr(ward) <= FREEZE_REACH * FREEZE_REACH)) {
                    if (!CryoService.freezeSolid(other, 120, owner)) CryoService.chill(other, 120, owner);
                }
                AbilityEffects.send(level, Kind.CRYO_AWAKEN_RELEASE, ward.position(), ward.getEyePosition(), 7);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE,
                        ward.getX(), ward.getY() + 1, ward.getZ(), 120, 4, 1.5, 4, 0.1);
                sound(level, ward, SoundEvents.GLASS_BREAK, 1.4F, 0.5F);
            }
            case "sonic_resonance" -> {
                // The same circular blast, centred on them: everything round them hurled off and reeling.
                for (LivingEntity threat : Danger.threats(owner, ward, PowerIntroService.SONIC_REACH)) {
                    shove(threat, ward.position(), 1.4, 0.4);
                    threat.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0));
                }
                for (Projectile shot : level.getEntitiesOfClass(Projectile.class, ward.getBoundingBox().inflate(8),
                        shot -> shot.getDeltaMovement().dot(ward.position().subtract(shot.position())) > 0)) {
                    shot.setDeltaMovement(shot.getDeltaMovement().scale(-0.6));
                    shot.hurtMarked = true;
                }
                AbilityEffects.send(level, Kind.SONIC_BURST, ward.position(), ward.getEyePosition(), PowerIntroService.SONIC_REACH);
                sound(level, ward, SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 1.3F);
            }
            case "pyrokinesis" -> com.jayptucker.heroesevolved.pyro.PyroService.awaken(owner, ward.position());
            case "quake" -> {
                // A fault line runs from the owner to the ward and the ground closes on whatever is on them: the weak
                // are crushed outright (the kill line), the rest take a heavy blow and are thrown.
                fissure(owner, ward.position());
                for (LivingEntity threat : Danger.threats(owner, ward, 8)) {
                    if (!Danger.strike(owner, threat, owner.damageSources().playerAttack(owner), 9)) shove(threat, ward.position(), 1.2, 0.9);
                    AbilityEffects.send(level, Kind.QUAKE_AWAKEN_RELEASE, threat.position(), threat.getEyePosition(), 1.5);
                }
                AbilityEffects.send(level, Kind.QUAKE_AWAKEN_RELEASE, ward.position(), ward.getEyePosition(), 6);
                CameraShakePayload.sendAround(level, ward.position(), 32, 0.9F, 30);
                sound(level, ward, SoundEvents.GENERIC_EXPLODE.value(), 2, 0.5F);
            }
            case "electrokinesis" -> {
                // Lightning leaves the hands, finds the first of their attackers and leaps on through every one of
                // them, then comes home (chain).
                chain(owner, ward);
            }
            case "telekinesis" -> {
                // Their attackers are flung away; the ward is lifted out and carried to the owner (aftermath).
                for (LivingEntity threat : threats) {
                    shove(threat, ward.position(), 1.2, 0.5);
                    threat.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80));
                }
                AbilityEffects.send(level, Kind.PSYCHIC_PUSH, ward.position(), ward.position().add(0, 1, 0), 9);
            }
            case "regeneration" -> {
                ward.setHealth(ward.getMaxHealth());
                ward.clearFire();
                for (MobEffectInstance effect : List.copyOf(ward.getActiveEffects())) {
                    if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) ward.removeEffect(effect.getEffect());
                }
                AbilityEffects.send(level, Kind.BLOOD_THREAD, owner.getEyePosition(), ward.getEyePosition(), 1.5);
                AbilityEffects.send(level, Kind.REGEN_AWAKEN_RELEASE, ward.position(), ward.getEyePosition(), 4);
            }
            case "matter_assembly" -> {
                // Shove them back; a lattice rises round the ward once the space is clear (aftermath).
                for (LivingEntity threat : Danger.threats(owner, ward, 7)) shove(threat, ward.position(), 1.4, 0.3);
                AbilityEffects.send(level, Kind.MATTER_SHIELD, ward.position().add(0, 1, 0), ward.getEyePosition(), 4);
            }
            default -> { }
        }
    }

    /** How long Invisibility's shield holds round an ally before it bursts (ticks). */
    static final int SHIELD_TICKS = 200;
    /** Cryokinesis freezes everything but friends this close to an ally. */
    static final double FREEZE_REACH = 10;
    /** Electrokinesis's chain: how far it looks for the ward's attackers, how many it reaches, ticks between leaps. */
    static final double CHAIN_REACH = 12;
    static final int CHAIN_MOST = 12, CHAIN_STEP = 3;
    /** What the chain does to anything it can't cut down outright (the kill line, {@link Danger#LETHAL}). */
    static final float CHAIN_DAMAGE = 8;
    /** How long a telepath's shout keeps minds turned on each other, and players and the left-alone running (ticks). */
    static final int SHOUT_TICKS = 100;

    /**
     * Telepathy's shout (December 2026: "all mobs attack each other instead of you; if it is a player they run away"):
     * every mob on them is set upon the nearest of the others and won't be talked out of it for five seconds; a player,
     * or a mob with no one else to turn on, is frightened (its blows land on nothing) and runs.
     */
    static void shout(ServerPlayer owner, LivingEntity ward, List<LivingEntity> threats) {
        List<LivingEntity> mobs = threats.stream().filter(t -> t instanceof Mob && t.isAlive()).toList();
        for (LivingEntity threat : threats) {
            if (!threat.isAlive()) continue;
            LivingEntity nearest = null;
            if (threat instanceof Mob) {
                double best = Double.MAX_VALUE;
                for (LivingEntity other : mobs) {
                    double distance = other.distanceToSqr(threat);
                    if (other != threat && distance < best) { best = distance; nearest = other; }
                }
            }
            if (threat instanceof Mob mob && nearest != null) {
                com.jayptucker.heroesevolved.shapeshift.ShapeshiftTricks.setUpon(mob, nearest, SHOUT_TICKS);
                AbilityEffects.send(owner.serverLevel(), Kind.PROPHECY_THREAD, mob.getEyePosition(), nearest.getEyePosition(), .8);
            } else {
                flee(owner, ward, threat);
            }
        }
    }

    /** Frightened away from the one it was after: it can't land a blow, and a player is driven back for a second and a half. */
    private static void flee(ServerPlayer owner, LivingEntity ward, LivingEntity threat) {
        Vec3 from = ward.position();
        com.jayptucker.heroesevolved.shapeshift.ShapeshiftTricks.frighten(threat, from, SHOUT_TICKS);
        threat.addEffect(new MobEffectInstance(MobEffects.CONFUSION, SHOUT_TICKS, 0));
        if (!(threat instanceof ServerPlayer runner)) return;
        runner.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        runner.displayClientMessage(net.minecraft.network.chat.Component.translatable("awakening.heroesevolved.telepathy_flee")
                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE, net.minecraft.ChatFormatting.ITALIC), true);
        for (int beat = 0; beat <= 30; beat += 10) {
            float push = beat == 0 ? 1.1F : .55F;
            com.jayptucker.heroesevolved.combat.PowerCombos.later(owner.getServer(), Math.max(1, beat), () -> {
                if (!runner.isAlive() || runner.level() != ward.level()) return;
                shove(runner, from, push, .3);
            });
        }
    }

    /** Geokinesis's shell round an ally bursts: its rock throws everything that was on them clear. */
    private static void shellBursts(ServerPlayer owner, LivingEntity ward) {
        if (!ward.isAlive() || owner.isRemoved() || ward.level() != owner.level()) return;
        ServerLevel level = owner.serverLevel();
        for (LivingEntity threat : Danger.threats(owner, ward, com.jayptucker.heroesevolved.phasing.EarthGeometry.SHELL_BURST)) {
            shove(threat, ward.position(), 1.6, 0.55);
        }
        sound(level, ward, SoundEvents.GENERIC_EXPLODE.value(), 1.3F, 0.6F);
        sound(level, ward, SoundEvents.STONE_BREAK, 1.5F, 0.5F);
        CameraShakePayload.sendAround(level, ward.position(), 20, 0.6F, 12);
    }

    /**
     * Electrokinesis for an ally (December 2026): a bolt from the owner's hands to the first of the ward's attackers, on
     * through every one of them, one leap each {@link #CHAIN_STEP} ticks (cutting down anything under the kill line,
     * {@link #CHAIN_DAMAGE} to the rest), and back to the hands it left. Visual lightning only: nothing catches fire.
     */
    static void chain(ServerPlayer owner, LivingEntity ward) {
        ServerLevel level = owner.serverLevel();
        List<LivingEntity> left = new java.util.ArrayList<>(Danger.threats(owner, ward, CHAIN_REACH));
        List<LivingEntity> order = new java.util.ArrayList<>();
        Vec3 at = owner.position();
        while (!left.isEmpty() && order.size() < CHAIN_MOST) {
            Vec3 from = at;
            LivingEntity next = left.stream().min(java.util.Comparator.comparingDouble(t -> t.position().distanceToSqr(from))).get();
            left.remove(next);
            order.add(next);
            at = next.position();
        }
        Vec3 hands = owner.getEyePosition().add(owner.getLookAngle().scale(.6)).add(0, -.35, 0);
        Entity[] last = {owner};
        for (int i = 0; i < order.size(); i++) {
            LivingEntity threat = order.get(i);
            int leap = i;
            com.jayptucker.heroesevolved.combat.PowerCombos.later(owner.getServer(), 1 + i * CHAIN_STEP, () -> {
                if (!threat.isAlive() || threat.level() != level) return;
                Vec3 from = leap == 0 ? hands : last[0].getBoundingBox().getCenter();
                com.jayptucker.heroesevolved.electro.ElectroGeometry.show(level, com.jayptucker.heroesevolved.styles.Piece.ELECTRO_ARC,
                        from, threat.getBoundingBox().getCenter(), 1.1, null, 0);
                lightning(level, threat.position());
                if (!Danger.strike(owner, threat, owner.damageSources().playerAttack(owner), CHAIN_DAMAGE))
                    shove(threat, ward.position(), 0.9, 0.3);
                level.playSound(null, threat.blockPosition(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, .9F, 1.5F);
                last[0] = threat;
            });
        }
        // Home: the last of it runs back into the hands it left.
        com.jayptucker.heroesevolved.combat.PowerCombos.later(owner.getServer(), 1 + order.size() * CHAIN_STEP, () -> {
            if (owner.isRemoved() || owner.level() != level) return;
            Vec3 back = owner.getEyePosition().add(owner.getLookAngle().scale(.6)).add(0, -.35, 0);
            Vec3 from = last[0] == owner ? ward.getBoundingBox().getCenter() : last[0].getBoundingBox().getCenter();
            com.jayptucker.heroesevolved.electro.ElectroGeometry.show(level, com.jayptucker.heroesevolved.styles.Piece.ELECTRO_ARC,
                    from, back, 1.1, null, 0);
            AbilityEffects.send(level, Kind.ELECTRIC_AWAKEN_RELEASE, owner.position(), owner.getEyePosition(), 4);
            level.playSound(null, owner.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.2F, 1.2F);
        });
    }

    static void aftermath(String power, ServerPlayer owner, LivingEntity ward, int tick) {
        if (!ward.isAlive() || ward.level() != owner.level()) return;
        ServerLevel level = owner.serverLevel();
        switch (power) {
            case "telekinesis" -> {
                if (tick >= 30) return;
                Vec3 hold = owner.position().add(owner.getLookAngle().multiply(1, 0, 1).normalize().scale(2)).add(0, 0.6, 0);
                Vec3 offset = hold.subtract(ward.position());
                if (offset.lengthSqr() < 2.25) {
                    push(ward, Vec3.ZERO);
                    return;
                }
                push(ward, offset.normalize().scale(Math.min(1.4, offset.length() * 0.35)).add(0, tick < 6 ? 0.25 : 0.04, 0));
                ward.resetFallDistance();
                if (tick % 6 == 0) AbilityEffects.send(level, Kind.PSYCHIC_BIND, ward.position(), ward.position().add(0, 1, 0),
                        Math.max(0.6, ward.getBbWidth()));
            }
            case "matter_assembly" -> {
                // Walls rise after the shove, so nothing is caught inside them.
                if (tick != 3) return;
                BlockPos center = ward.blockPosition();
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != 2) continue;
                        for (int dy = 0; dy <= 2; dy++) {
                            TemporaryBlocks.place(level, center.offset(dx, dy, dz),
                                    Blocks.WAXED_COPPER_GRATE.defaultBlockState(), 20 * 8, owner);
                        }
                    }
                }
                sound(level, ward, SoundEvents.COPPER_PLACE, 1.4F, 0.7F);
            }
            default -> { }
        }
    }

    private static void fissure(ServerPlayer owner, Vec3 to) {
        Vec3 from = owner.position();
        Vec3 line = to.subtract(from).multiply(1, 0, 1);
        double length = line.length();
        if (length < 1) return;
        Vec3 step = line.normalize();
        for (double along = 2; along < length; along += 2.5) {
            Vec3 at = from.add(step.scale(along));
            BlockPos ground = BlockPos.containing(at).below();
            var state = owner.serverLevel().getBlockState(ground);
            QuakeDebrisEntity.launch(owner.serverLevel(), state.isAir() ? Blocks.STONE.defaultBlockState() : state,
                    Vec3.atCenterOf(ground).add(0, 0.8, 0), new Vec3(0, 0.45, 0));
        }
    }

    private static void lightning(ServerLevel level, Vec3 at) {
        var bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) return;
        bolt.moveTo(at);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    private static void lose(LivingEntity threat) {
        if (threat instanceof Mob mob) mob.setTarget(null);
    }

    private static void shove(Entity entity, Vec3 from, double force, double lift) {
        Vec3 away = entity.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : away.normalize();
        push(entity, away.scale(force).add(0, lift, 0));
    }

    private static void push(Entity entity, Vec3 velocity) {
        entity.setDeltaMovement(velocity);
        entity.hurtMarked = true;
        if (entity instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private static void sound(ServerLevel level, Entity at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
    }
}
