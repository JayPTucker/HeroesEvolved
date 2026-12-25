package com.jayptucker.heroesevolved.ore;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.weapons.Jamming;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Saline with an ore in it, from the Synthesis Station ({@link Brews}), in a flask to throw. Where it breaks, that ore's own
 * rule is loose for a while: noon, night, weight or pull. Drawn by {@code client/effects/setpiece/FlaskArt}, with the same reach
 * and the same length.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Flasks {
    public enum Kind {
        /** Noon: the dead and the Endborn in it burn, and what stood in the dark shows. All at once. */
        DAYGLASS(5, 0),
        /** Night: a cloud of it. Friends in it can't be seen; whoever is after them is blind in it. */
        NIGHTGLASS(5, 200),
        /** Weight: whatever flies over it comes down, and whatever walks on it wades. */
        BALLAST(Weight.DRAG_WIDE, 160),
        /** Pull: guns and machines jam, and everyone hostile is dragged to the middle by what they carry. */
        POLARITE(6, 60);

        /** How far it reaches, and how many ticks it holds. */
        public final int reach, holds;
        Kind(int reach, int holds) { this.reach = reach; this.holds = holds; }

        public String id() { return name().toLowerCase(java.util.Locale.ROOT) + "_flask"; }
        public Item item() { return OreGear.FLASKS.get(this).get(); }
        static final Kind[] ALL = values();
    }

    /** How long a Polarite Flask stops the guns and the machines in it. */
    public static final int JAMS = 140;
    /** What coming down out of the air on a Ballast Flask does to whatever was flying. */
    public static final float DROPS = 5;

    /** One that has broken, for as long as it holds. */
    private static final class Spill {
        final Kind kind;
        final ServerLevel level;
        final Vec3 at;
        final @Nullable Entity by;
        final List<LivingEntity> flew = new ArrayList<>();
        int left;
        Spill(Kind kind, ServerLevel level, Vec3 at, @Nullable Entity by) { this.kind = kind; this.level = level; this.at = at; this.by = by; left = kind.holds; }
        boolean in(Entity e) { return e.level() == level && e.getBoundingBox().getCenter().distanceToSqr(at) <= kind.reach * kind.reach; }
    }

    private static final List<Spill> SPILLS = new ArrayList<>();

    private Flasks() {}

    /** Whether night from a flask hides {@code body}: one a friend threw, or their own ({@link Unlit#hidden}). */
    static boolean dark(LivingEntity body) {
        for (Spill s : SPILLS) if (s.kind == Kind.NIGHTGLASS && s.in(body) && friend(s.by, body)) return true;
        return false;
    }

    private static boolean friend(@Nullable Entity by, LivingEntity other) { return by == other || by != null && Allies.allied(by, other) || by == null && other instanceof Player; }

    /** Whether what {@code by} threw is meant for {@code other}: a monster, whoever is after them, or a player PvP lets them hurt. */
    private static boolean foe(@Nullable Entity by, LivingEntity other) {
        if (!other.isAlive() || friend(by, other)) return false;
        if (other instanceof ServerPlayer p) return !p.isSpectator() && !p.isCreative() && by instanceof ServerPlayer thrower && p.server.isPvpAllowed() && thrower.canHarmPlayer(p);
        return other instanceof Enemy || other instanceof Mob mob && mob.getTarget() != null && friend(by, mob.getTarget());
    }

    /** It breaks at {@code at}. Public for tests and photographs. */
    public static void breaks(ServerLevel level, Vec3 at, Kind kind, @Nullable Entity by, @Nullable Entity flask) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.PLAYERS, 1, .8F + level.getRandom().nextFloat() * .2F);
        SetPiecePayload.send(level, Piece.FLASK, at, at.add(kind.reach, 0, 0), 1 + kind.ordinal(), null);
        BlockPos middle = BlockPos.containing(at);
        switch (kind) {
            case DAYGLASS -> { if (flask != null || by != null) Sunglass.burst(level, at, kind.reach, by, flask); }
            case NIGHTGLASS -> level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, .7F, .5F);
            case BALLAST -> level.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1, .6F);
            case POLARITE -> {
                level.playSound(null, at.x, at.y, at.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, .3F, 1.9F);
                GridDisruption.emp(by instanceof ServerPlayer p ? p : null, level, middle, kind.reach, JAMS);
                for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(kind.reach), e -> foe(by, e))) Jamming.jam(body, JAMS, by);
            }
        }
        if (kind.holds > 0) SPILLS.add(new Spill(kind, level, at, by));
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        for (Spill s : List.copyOf(SPILLS)) {
            if (s.left-- <= 0) { SPILLS.remove(s); continue; }
            switch (s.kind) {
                case NIGHTGLASS -> { if (s.left % 5 == 0) night(s); }
                case BALLAST -> weigh(s);
                case POLARITE -> pull(s);
                default -> { }
            }
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { SPILLS.clear(); }

    private static void night(Spill s) {
        for (LivingEntity body : s.level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(24), LivingEntity::isAlive)) {
            // What was after somebody the cloud has now loses them.
            if (body instanceof Mob mob && mob.getTarget() != null && dark(mob.getTarget()) && Unlit.from(mob.getTarget(), mob)) { mob.setTarget(null); mob.getNavigation().stop(); }
            if (!s.in(body) || !foe(s.by, body)) continue;
            body.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, true));
            body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false, true));
        }
    }

    private static void weigh(Spill s) {
        AABB over = new AABB(s.at, s.at).inflate(s.kind.reach, 1.5, s.kind.reach).expandTowards(0, Weight.DRAG_HIGH, 0);
        for (LivingEntity body : s.level.getEntitiesOfClass(LivingEntity.class, over, e -> foe(s.by, e) && !Signatures.boss(e))) {
            boolean flies = body instanceof Mob mob ? Weight.flies(mob) : body instanceof ServerPlayer p && !p.onGround() && (p.isFallFlying() || p.getAbilities().flying);
            if (flies) {
                if (body instanceof ServerPlayer p) { p.stopFallFlying(); p.getAbilities().flying = false; p.onUpdateAbilities(); }
                Vec3 v = body.getDeltaMovement();
                body.setDeltaMovement(v.x * .7, Math.max(-Weight.DRAG_MOST, Math.min(v.y, 0) - Weight.DRAG), v.z * .7);
                body.hurtMarked = true;
                if (!s.flew.contains(body)) s.flew.add(body);
                // Down: the ground is as hard as it looked from up there.
                if (body.verticalCollisionBelow || !s.level.noCollision(body, body.getBoundingBox().move(0, -.3, 0))) landed(s, body);
            } else if (s.flew.contains(body) && body.onGround()) landed(s, body);
            else if (s.left % 10 == 0 && body.onGround()) body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 2, false, false, true));
        }
    }

    private static void landed(Spill s, LivingEntity body) {
        body.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 4, false, false, true));
        if (body.getPersistentData().getLong("HeroesBallast") == key(s)) return;
        body.getPersistentData().putLong("HeroesBallast", key(s));
        body.hurt(s.by == null ? s.level.damageSources().fall() : s.level.damageSources().indirectMagic(s.by, s.by), DROPS);
        s.level.playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.GENERIC_BIG_FALL, SoundSource.PLAYERS, .8F, .7F);
    }

    /** Which breaking it was: a flyer is hurt once by each. */
    private static long key(Spill s) { return Double.doubleToLongBits(s.at.x * 31 + s.at.z) ^ s.level.getGameTime() + s.left; }

    private static void pull(Spill s) {
        for (LivingEntity body : s.level.getEntitiesOfClass(LivingEntity.class, new AABB(s.at, s.at).inflate(s.kind.reach), e -> s.in(e) && foe(s.by, e) && !Signatures.boss(e) && !Weight.rooted(e))) {
            Vec3 way = s.at.subtract(body.position()).multiply(1, .4, 1);
            double far = way.length();
            if (far < 1) continue;
            body.setDeltaMovement(body.getDeltaMovement().scale(.6).add(way.scale(.16 / far)));
            body.hurtMarked = true;
        }
    }

    // ------------------------------------------------------------------ the flask

    public static final class FlaskItem extends Item implements ProjectileItem {
        public final Kind kind;

        public FlaskItem(Kind kind, Properties properties) { super(properties); this.kind = kind; }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, .6F, .5F + level.getRandom().nextFloat() * .2F);
            if (!level.isClientSide) {
                Thrown flask = new Thrown(level, player);
                flask.setItem(stack.copyWithCount(1));
                flask.shootFromRotation(player, player.getXRot(), player.getYRot(), -12, .9F, .6F);
                level.addFreshEntity(flask);
            }
            player.getCooldowns().addCooldown(this, 20);
            player.awardStat(Stats.ITEM_USED.get(this));
            stack.consume(1, player);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        /** A dispenser throws it too. */
        @Override public Projectile asProjectile(Level level, Position at, ItemStack stack, Direction way) {
            Thrown flask = new Thrown(OreGear.FLASK_ENTITY.get(), level);
            flask.setPos(at.x(), at.y(), at.z());
            flask.setItem(stack.copyWithCount(1));
            return flask;
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".does", kind.reach, kind.holds / 20).withStyle(ChatFormatting.GRAY));
        }
    }

    public static final class Thrown extends ThrowableItemProjectile {
        public Thrown(EntityType<? extends Thrown> type, Level level) { super(type, level); }
        public Thrown(Level level, LivingEntity owner) { super(OreGear.FLASK_ENTITY.get(), owner, level); }

        @Override protected Item getDefaultItem() { return Kind.DAYGLASS.item(); }
        @Override protected double getDefaultGravity() { return .05; }

        @Override protected void onHit(HitResult hit) {
            super.onHit(hit);
            if (!(level() instanceof ServerLevel level) || !(getItem().getItem() instanceof FlaskItem flask)) return;
            breaks(level, hit.getLocation(), flask.kind, getOwner(), this);
            discard();
        }
    }
}
