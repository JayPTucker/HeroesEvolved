package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityActionDefinition;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;


/**
 * What ordinary creatures do, that a mimic can do too: a skeleton shoots, so they shoot. There's no bow, but there's an arrow. One row for each, with how
 * it's noticed (at the bottom) and what it is in their hands. Nothing here breaks a block, and none of it hurts a friend. A creature that only
 * walks up and hits things leaves nothing to copy, unless it has just missed them ({@link #BLOW}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public enum Seen {
    ARROW(8, 25, ArmPose.MIMIC_BOW), TRIDENT(12, 60, ArmPose.MIMIC_LOB), THREE_FIREBALLS(16, 80, ArmPose.MIMIC_THREE), FIREBALL(20, 100, ArmPose.MIMIC_LOB), SNOWBALL(4, 10, ArmPose.MIMIC_LOB), SPIT(4, 20, ArmPose.MIMIC_SPIT),
    POTION(14, 80, ArmPose.MIMIC_LOB), BULLET(14, 80, ArmPose.MIMIC_THREE), WIND_CHARGE(8, 40, ArmPose.MIMIC_LOB), FANGS(18, 120, ArmPose.MIMIC_FANGS), BLAST(24, 160, ArmPose.MIMIC_BURST), STEP(14, 40, ArmPose.MIMIC_ELSEWHERE),
    CLIMB(6, 40, ArmPose.MIMIC_CLIMB), BOOM(26, 200, ArmPose.MIMIC_ROAR), RAM(10, 60, ArmPose.MIMIC_RAM), BLOW(6, 20, ArmPose.MIMIC_PUSH), BELL(4, 200, ArmPose.MIMIC_BELL), WORK(1, 40, ArmPose.MIMIC_WORK), YAWN(1, 100, ArmPose.MIMIC_YAWN);

    /** On whatever a mimic has thrown that was somebody else's idea: which of these it is, and how hard it hits. */
    private static final String MARK = "heroesevolved_copied", HARD = "heroesevolved_copied_hard";
    public static final double STEPS = 16, BLAST_RADIUS = 4, BOOM_REACH = 15, RAMS = 6;

    /** What it costs before the copy's tax, and how long it waits. */
    final int cost, cooldown;
    final ArmPose pose;
    private final AbilityActionDefinition definition;
    Seen(int cost, int cooldown, ArmPose pose) {
        this.cost = cost; this.cooldown = cooldown; this.pose = pose;
        definition = new AbilityActionDefinition(ResourceLocations.id(key()), "action.heroesevolved." + key(), 1, 0, 0);
    }
    private static final class ResourceLocations { static net.minecraft.resources.ResourceLocation id(String path) { return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); } }
    public String key() { return "seen_" + name().toLowerCase(java.util.Locale.ROOT); }
    AbilityActionDefinition shown() { return definition; }
    Component title() { return Component.translatable("action.heroesevolved." + key()); }
    /** What those that hurt do, for somebody of {@code tier} (1 to 5). */
    static double hard(Seen what, int tier) {
        return switch (what) {
            case ARROW -> 4 + tier; case TRIDENT -> 6 + tier; case THREE_FIREBALLS -> 3 + tier * .7; case FIREBALL -> 7 + tier * 1.6; case SNOWBALL -> 1 + tier * .4; case SPIT -> 2 + tier * .5;
            case BULLET -> 4 + tier * .6; case WIND_CHARGE -> 2 + tier * .4; case FANGS -> 4 + tier; case BLAST -> 9 + tier * 2; case BOOM -> 7 + tier * 1.5; case RAM -> 4 + tier; case BLOW -> 4 + tier; default -> 0;
        };
    }

    // ---- Doing it
    /** {@code p} does it: at {@code at}, or wherever they're looking. */
    boolean act(ServerPlayer p, Glimpse g, LivingEntity at, double strength) {
        ServerLevel level = p.serverLevel();
        double hard = hard(this, MimicMoves.tier(p)) * strength;
        Vec3 look = p.getLookAngle(), eye = p.getEyePosition();
        switch (this) {
            case ARROW -> {
                Arrow arrow = new Arrow(level, p, new ItemStack(Items.ARROW), null);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                thrown(p, arrow, hard, 3, .5F);
                MimicMoves.sound(p, eye, SoundEvents.ARROW_SHOOT, 1, 1);
            }
            case TRIDENT -> {
                ThrownTrident trident = new ThrownTrident(level, p, new ItemStack(Items.TRIDENT));
                trident.pickup = AbstractArrow.Pickup.DISALLOWED;
                thrown(p, trident, hard, 2.5, .5F);
                MimicMoves.sound(p, eye, SoundEvents.TRIDENT_THROW.value(), 1, 1);
            }
            case THREE_FIREBALLS -> {
                // They get no say in how many.
                for (int i = 0; i < 3; i++) {
                    int turn = i - 1;
                    Runnable one = () -> {
                        SmallFireball ball = new SmallFireball(level, p, p.getLookAngle());
                        ball.setPos(p.getEyePosition().add(p.getLookAngle().scale(.8)));
                        thrown(p, ball, hard, 1.1, 0, p.getLookAngle().yRot(turn * .09F));
                        MimicMoves.sound(p, p.getEyePosition(), SoundEvents.BLAZE_SHOOT, .8F, 1 + turn * .08F);
                    };
                    if (i == 0) one.run(); else Casts.start(new Copies.Later(p, i * 5, one));
                }
            }
            case FIREBALL -> {
                LargeFireball ball = new LargeFireball(level, p, look, 0);
                ball.setPos(eye.add(look));
                thrown(p, ball, hard, 1.1, 0);
                MimicMoves.sound(p, eye, SoundEvents.GHAST_SHOOT, .9F, 1.1F);
            }
            case SNOWBALL -> { thrown(p, new Snowball(level, p), hard, 1.6, .5F); MimicMoves.sound(p, eye, SoundEvents.SNOWBALL_THROW, .7F, .6F); }
            case SPIT -> {
                LlamaSpit spit = new LlamaSpit(EntityType.LLAMA_SPIT, level);
                spit.setOwner(p);
                spit.setPos(eye.add(look.scale(.4)).add(0, -.1, 0));
                thrown(p, spit, hard, 1.5, 1);
                MimicMoves.sound(p, eye, SoundEvents.LLAMA_SPIT, 1, 1);
            }
            case POTION -> {
                ThrownPotion potion = new ThrownPotion(level, p);
                potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.POISON));
                thrown(p, potion, hard, .9, .5F, look.add(0, .2, 0).normalize());
                MimicMoves.sound(p, eye, SoundEvents.WITCH_THROW, 1, 1);
            }
            case BULLET -> {
                LivingEntity t = at != null ? at : StyleHits.firstInTube(p, eye, look, 24, 1.5, false);
                if (t == null) t = MimicMoves.nearestFoe(p, p.position(), 16);
                if (t == null) return MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_to_send_it_to");
                ShulkerBullet bullet = new ShulkerBullet(level, p, t, Direction.Axis.Y);
                bullet.setPos(eye.add(look.scale(.8)));
                mark(bullet, this, hard);
                level.addFreshEntity(bullet);
                MimicMoves.sound(p, eye, SoundEvents.SHULKER_SHOOT, 1.2F, 1);
            }
            case WIND_CHARGE -> {
                WindCharge charge = new WindCharge(p, level, eye.x + look.x * .6, eye.y + look.y * .6, eye.z + look.z * .6);
                thrown(p, charge, hard, 1.5, 0);
                MimicMoves.sound(p, eye, SoundEvents.BREEZE_SHOOT, 1, 1.1F);
            }
            case FANGS -> {
                Vec3 way = MimicMoves.forward(p);
                for (int i = 0; i < 12; i++) {
                    Vec3 spot = p.position().add(way.scale(1.5 + i));
                    double y = ground(level, spot, p.getY());
                    if (Double.isNaN(y)) break;
                    EvokerFangs fangs = new EvokerFangs(level, spot.x, y, spot.z, (float) Math.atan2(way.z, way.x), i, p);
                    mark(fangs, this, hard);
                    level.addFreshEntity(fangs);
                }
                MimicMoves.sound(p, eye, SoundEvents.EVOKER_PREPARE_ATTACK, .9F, 1.1F);
            }
            case BLAST -> burst(p, p.position().add(0, .8, 0), BLAST_RADIUS, hard, 1.1, 2);
            case STEP -> {
                Vec3 from = p.position();
                Vec3 to = elsewhere(p, eye, look);
                if (to == null) return MimicMoves.refuse(p, "mimicry.heroesevolved.no_room");
                level.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 1, from.z, 24, .3, .8, .3, .2);
                StyleHits.blink(p, to);
                p.resetFallDistance();
                StyleMotion.cushion(p, 40);
                level.sendParticles(ParticleTypes.PORTAL, to.x, to.y + 1, to.z, 24, .3, .8, .3, .2);
                MimicMoves.sound(p, to, SoundEvents.ENDERMAN_TELEPORT, 1, 1.1F);
            }
            case CLIMB -> { MimicTravel.feet(p, MimicTravel.Way.CLIMBS, 160); MimicMoves.sound(p, eye, SoundEvents.SPIDER_AMBIENT, .7F, 1.3F); }
            case BOOM -> {
                for (int i = 1; i <= BOOM_REACH; i++) { Vec3 q = eye.add(look.scale(i)); level.sendParticles(ParticleTypes.SONIC_BOOM, q.x, q.y, q.z, 1, 0, 0, 0, 0); }
                // Through a wall, as theirs does, and through what they're wearing.
                for (LivingEntity t : StyleHits.foes(p, eye.add(look.scale(BOOM_REACH / 2)), BOOM_REACH / 2 + 2)) {
                    Vec3 to = Casts.centre(t).subtract(eye);
                    double along = to.dot(look);
                    if (along < 0 || along > BOOM_REACH || to.subtract(look.scale(along)).length() > 1.4 + t.getBbWidth() / 2) continue;
                    StyleHits.hurt(t, level.damageSources().sonicBoom(p), (float) hard);
                    Casts.move(t, look.scale(1.4).add(0, .3, 0));
                }
                MimicMoves.sound(p, eye, SoundEvents.WARDEN_SONIC_BOOM, 1.4F, 1.2F);
            }
            case RAM -> { Casts.start(new Ram(p, hard)); MimicMoves.sound(p, eye, SoundEvents.GOAT_PREPARE_RAM, 1.2F, 1.1F); }
            case BLOW -> {
                LivingEntity t = at != null ? at : StyleHits.firstInTube(p, eye, look, 4.5, 1, false);
                // As hard as they'd have hit: but no harder than this.
                double theirs = g.who instanceof LivingEntity foe && foe.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? foe.getAttributeValue(Attributes.ATTACK_DAMAGE) : 3;
                if (t != null) { StyleHits.hurt(p, t, (float) Math.min(14, Math.max(hard, theirs * strength + MimicMoves.tier(p)))); Casts.move(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.8).add(0, .25, 0)); }
                MimicMoves.sound(p, eye, SoundEvents.PLAYER_ATTACK_STRONG, 1, .9F);
            }
            case BELL -> { return MimicHidden.townCrier(p); }
            case WORK -> { return MimicHidden.monkeySee(p, g); }
            case YAWN -> { return MimicHidden.yawn(p); }
        }
        MimicMoves.pose(p, pose, 14);
        return true;
    }

    /** A goat's run at somebody, head down. */
    private static final class Ram extends Casts.Cast {
        private final double hard;
        private final Vec3 way;
        Ram(ServerPlayer p, double hard) { super(p, ModAbilities.MIMICRY_ID); this.hard = hard; way = MimicMoves.forward(p); StyleMotion.push(p, way.scale(1.1).add(0, .12, 0)); }
        @Override protected boolean tick() {
            for (LivingEntity t : StyleHits.foes(p, p.position().add(way.scale(.8)).add(0, .8, 0), 1.7)) {
                StyleHits.hurt(p, t, (float) hard);
                Casts.hurl(p, t, way.scale(1.3).add(0, .4, 0), hard * .5);
                StyleMotion.push(p, way.scale(-.2).add(0, .2, 0));
                MimicMoves.sound(p, t.position(), SoundEvents.GOAT_RAM_IMPACT, 1.2F, 1);
                return false;
            }
            return age < RAMS;
        }
    }
    /** Everybody near but them and their friends, less the further off they are; no block's any the worse. */
    static void burst(ServerPlayer p, Vec3 at, double radius, double hard, double shove, int seconds) {
        ServerLevel level = p.serverLevel();
        for (LivingEntity t : StyleHits.foes(p, at, radius)) {
            double near = 1 - Math.min(1, Casts.centre(t).distanceTo(at) / (radius + 1)) * .6;
            StyleHits.hurt(p, t, (float) (hard * near));
            Vec3 out = Casts.centre(t).subtract(at).multiply(1, 0, 1);
            Casts.move(t, (out.lengthSqr() < 1e-4 ? MimicMoves.forward(p) : out.normalize()).scale(shove * near).add(0, .35, 0));
        }
        level.sendParticles(radius > 3.5 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        MimicMoves.sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, radius > 3.5 ? 1 : 1.2F);
    }
    private static double ground(ServerLevel level, Vec3 at, double y) {
        for (int up = 2; up >= -3; up--) {
            BlockPos q = BlockPos.containing(at.x, y + up, at.z);
            var shape = level.getBlockState(q.below()).getCollisionShape(level, q.below());
            if (!shape.isEmpty() && level.getBlockState(q).getCollisionShape(level, q).isEmpty()) return q.below().getY() + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    // ---- What's been thrown
    private static void mark(Entity e, Seen what, double hard) { e.getPersistentData().putInt(MARK, what.ordinal() + 1); e.getPersistentData().putDouble(HARD, hard); }
    private void thrown(ServerPlayer p, Projectile shot, double hard, double speed, float off) { thrown(p, shot, hard, speed, off, p.getLookAngle()); }
    private void thrown(ServerPlayer p, Projectile shot, double hard, double speed, float off, Vec3 way) {
        mark(shot, this, hard);
        shot.shoot(way.x, way.y, way.z, (float) speed, off);
        if (shot instanceof AbstractHurtingProjectile hurting) hurting.accelerationPower = 0;
        p.serverLevel().addFreshEntity(shot);
    }
    private static Seen copied(Entity e) { int mark = e == null ? 0 : e.getPersistentData().getInt(MARK); return mark < 1 || mark > values().length ? null : values()[mark - 1]; }
    /** Something of theirs has got there. It's theirs to say what happens: vanilla's own would light fires, and hurt their friends. */
    @SubscribeEvent public static void lands(ProjectileImpactEvent event) {
        Projectile shot = event.getProjectile();
        Seen what = copied(shot);
        if (what == null || shot.level().isClientSide) return;
        if (!(shot.getOwner() instanceof ServerPlayer p)) { event.setCanceled(true); shot.discard(); return; }
        double hard = shot.getPersistentData().getDouble(HARD);
        LivingEntity t = event.getRayTraceResult() instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity l ? l : null;
        boolean block = !(event.getRayTraceResult() instanceof EntityHitResult);
        // An arrow in a wall is an arrow in a wall.
        if (block && (what == ARROW || what == TRIDENT)) return;
        event.setCanceled(true);
        if (!block && (t == null || !Casts.foe(p, t))) return;
        Vec3 at = event.getRayTraceResult().getLocation();
        switch (what) {
            case FIREBALL -> burst(p, at, 3, hard, .8, 2);
            case WIND_CHARGE -> {
                for (LivingEntity near : StyleHits.foes(p, at, 2.6)) { StyleHits.hurt(p, near, (float) hard); Casts.move(near, Casts.centre(near).subtract(at).normalize().scale(.6).add(0, .7, 0)); }
                if (p.position().distanceToSqr(at) < 9) Casts.launch(p, p.position().add(0, 1, 0).subtract(at).normalize().scale(.9).add(0, .35, 0));
                ((ServerLevel) p.level()).sendParticles(ParticleTypes.GUST_EMITTER_SMALL, at.x, at.y, at.z, 1, 0, 0, 0, 0);
                MimicMoves.sound(p, at, SoundEvents.WIND_CHARGE_BURST.value(), 1, 1);
            }
            case POTION -> {
                for (LivingEntity near : StyleHits.foes(p, at, 3)) near.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0, false, false, true), p);
                p.serverLevel().levelEvent(2002, BlockPos.containing(at), Potions.POISON.value().getEffects().getFirst().getEffect().value().getColor());
            }
            default -> {
                if (t == null) break;
                StyleHits.hurt(p, t, (float) hard);
                if (what == THREE_FIREBALLS) t.igniteForSeconds(4);
                if (what == SNOWBALL) t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false, true), p);
                if (what == BULLET && !Casts.boss(t)) t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 80, 0, false, false, true), p);
                if (what == ARROW || what == TRIDENT) { Casts.move(t, shot.getDeltaMovement().multiply(1, 0, 1).normalize().scale(.35).add(0, .15, 0)); MimicMoves.sound(p, at, SoundEvents.ARROW_HIT_PLAYER, .5F, 1); }
            }
        }
        shot.discard();
    }
    /** Fangs that weren't an evoker's leave friends alone, and hit as hard as they were made to. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void bites(LivingIncomingDamageEvent event) {
        Entity by = event.getSource().getDirectEntity();
        if (!(by instanceof EvokerFangs) || copied(by) == null) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || !Casts.foe(p, event.getEntity())) event.setCanceled(true);
        else event.setAmount((float) by.getPersistentData().getDouble(HARD));
    }

    // ---- Noticing it
    @SubscribeEvent public static void thrown(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk() || copied(event.getEntity()) != null) return;
        Entity e = event.getEntity();
        if (e instanceof EvokerFangs fangs) { if (fangs.getOwner() != null) saw(fangs.getOwner(), FANGS); return; }
        if (!(e instanceof Projectile shot) || !(shot.getOwner() instanceof LivingEntity who)) return;
        Seen what = switch (shot) {
            case ThrownTrident t -> TRIDENT;
            case AbstractArrow a -> ARROW;
            case SmallFireball f -> THREE_FIREBALLS;
            case AbstractWindCharge w -> WIND_CHARGE;
            case AbstractHurtingProjectile f when !(f.getClass().getName().contains("heroesevolved")) -> FIREBALL;
            case Snowball s -> SNOWBALL;
            case LlamaSpit s -> SPIT;
            case ThrownPotion t -> POTION;
            case ShulkerBullet b -> BULLET;
            default -> null;
        };
        if (what != null) saw(who, what);
    }
    private static void saw(Entity who, Seen what) {
        if (who instanceof ServerPlayer p) InStep.did(p, what.key());
        Glimpses.did(who, what);
    }
    @SubscribeEvent public static void blast(ExplosionEvent.Start event) { if (event.getExplosion().getDirectSourceEntity() instanceof Creeper creeper) Glimpses.did(creeper, BLAST); }
    /** Where they're looking, up to {@link #STEPS} off, or as near to it as there's room for them: on the ground, when there's some within six blocks. */
    private static Vec3 elsewhere(ServerPlayer p, Vec3 eye, Vec3 look) {
        ServerLevel level = p.serverLevel();
        double far = level.clip(new ClipContext(eye, eye.add(look.scale(STEPS)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation().distanceTo(eye);
        for (double d = far - .35; d > 1; d -= .5) {
            Vec3 at = eye.add(look.scale(d));
            BlockPos down = BlockPos.containing(at);
            for (int i = 0; i < 6 && level.getBlockState(down.below()).getCollisionShape(level, down.below()).isEmpty(); i++) down = down.below();
            Vec3 stands = new Vec3(at.x, down.getY(), at.z);
            if (!level.getBlockState(down.below()).getCollisionShape(level, down.below()).isEmpty() && SpeedService.safe(p, stands)) return stands;
            if (SpeedService.safe(p, at)) return at;
        }
        return null;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void stepped(EntityTeleportEvent.EnderEntity event) { Glimpses.did(event.getEntity(), STEP); }
    @SubscribeEvent public static void struck(LivingDamageEvent.Post event) {
        Entity by = event.getSource().getEntity();
        if (by instanceof Warden w && event.getSource().is(DamageTypeTags.BYPASSES_SHIELD) && event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SONIC_BOOM)) Glimpses.did(w, BOOM);
        else if (by instanceof Goat goat) Glimpses.did(goat, RAM);
    }
    /** What there's no one moment for: a spider that's part of the way up a wall. */
    static void look(ServerPlayer p) {
        for (Spider s : p.serverLevel().getEntitiesOfClass(Spider.class, p.getBoundingBox().inflate(16), s -> s.isClimbing() && !s.onGround())) {
            Glimpse last = Glimpses.last(s, 60);
            if (last == null) Glimpses.did(s, CLIMB);
        }
    }
}
