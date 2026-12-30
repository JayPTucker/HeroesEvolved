package com.jayptucker.heroesevolved.weapons;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.api.event.common.GunShootEvent;
import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.LogicalSide;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.function.UnaryOperator;

/**
 * The one place that touches TaCZ (Timeless and Classics Zero). The guns themselves are a gun pack in our own data
 * and assets; this only listens for their shots and hits and lets the Company's agents draw and fire. Every call is
 * guarded: if TaCZ changes and something here breaks, it logs once, {@link #available()} turns false, and our guns
 * fire as plain TaCZ guns with no power effects while agents fall back to their old weapons.
 */
final class TaczLink {
    private static boolean broken, listening;
    private static Field[] bulletFields;
    private static Field bulletOrigin;

    private TaczLink() {}

    static boolean available() { return !broken; }

    private static void fail(String what, Throwable t) {
        if (!broken) HeroesEvolved.LOGGER.warn("TaCZ link failed ({}); power-themed guns lose their effects", what, t);
        broken = true;
    }

    /** Subscribes to TaCZ's shot and hit events. Called once from the mod's constructor. */
    static void listen() {
        if (listening || broken) return;
        try {
            NeoForge.EVENT_BUS.addListener(EntityHurtByGunEvent.Pre.class, TaczLink::vibeIntercept);
            NeoForge.EVENT_BUS.addListener(EntityHurtByGunEvent.Post.class, TaczLink::hurt);
            NeoForge.EVENT_BUS.addListener(GunShootEvent.class, TaczLink::shot);
            NeoForge.EVENT_BUS.addListener(GunFireEvent.class, TaczLink::fire);
            NeoForge.EVENT_BUS.addListener(GunReloadEvent.class, TaczLink::reloading);
            NeoForge.EVENT_BUS.addListener(AmmoHitBlockEvent.class, TaczLink::block);
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post.class, event -> {
                if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
                    prepareCold(player.getMainHandItem());
                    prepareCold(player.getOffhandItem());
                }
            });
            listening = true;
        } catch (Throwable t) {
            fail("listen", t);
        }
    }

    private static void vibeIntercept(EntityHurtByGunEvent.Pre event) {
        if (broken || event.getLogicalSide() != LogicalSide.SERVER) return;
        try {
            intercept(event);
        } catch (Throwable t) {
            fail("intercept", t);
        }
    }

    /** The round is about to land: a guard, a deflection or a catch may answer it first. */
    private static void intercept(EntityHurtByGunEvent.Pre event) {
        // TaCZ marks the struck entity nullable; a round with nothing struck has nothing to answer.
        Entity bullet = event.getBullet();
        if (bullet == null || event.getHurtEntity() == null || !(bullet.level() instanceof ServerLevel level)) return;
        // An Ultimate's guard (Aegis, Pressure Barrier) answers the round before it lands: no damage, no TaCZ hit effects.
        if (event.getHurtEntity() instanceof net.minecraft.world.entity.LivingEntity living
                && com.jayptucker.heroesevolved.combat.Ultimates.deflect(living, bullet)) {
            event.setCanceled(true);
            return;
        }
        var from = bullet.position();
        var target = event.getHurtEntity().getBoundingBox().clip(from, from.add(bullet.getDeltaMovement()));
        // Nor does one get under a dome on one of the End's linked pillars from outside it.
        if (com.jayptucker.heroesevolved.endgame.SealSpires.stops(bullet, from, target.orElseGet(() -> event.getHurtEntity().getBoundingBox().getCenter()))) { event.setCanceled(true); return; }
        if (com.jayptucker.heroesevolved.story.sylar.SylarProjectiles.intercept(level, bullet, from,
                target.orElseGet(() -> event.getHurtEntity().getBoundingBox().getCenter()))) {
            event.setCanceled(true); return;
        }
        // Whatever got by that and is about to land on him all the same: no round does, in any fight of his.
        if (com.jayptucker.heroesevolved.story.sylar.SylarProjectiles.stops(level, bullet, event.getHurtEntity())) {
            event.setCanceled(true);
            return;
        }
        if (!coldInRange(bullet, target.orElseGet(() -> event.getHurtEntity().getBoundingBox().getCenter()))) {
            event.setCanceled(true);
            return;
        }
        // A speedster's Wind Arms turn the round back before it lands.
        if (target.isPresent() && com.jayptucker.heroesevolved.speed.SpeedWindArms.catchShot(level, bullet, from, target.get())) {
            event.setCanceled(true);
            return;
        }
        if (target.isPresent() && com.jayptucker.heroesevolved.vibe.Guards.intercept(level, bullet, from, target.get())) {
            event.setCanceled(true);
            return;
        }
        // An electrokinetic's Static Screen with Return to Sender sends the round back at whoever fired it.
        if (com.jayptucker.heroesevolved.electro.ElectroMachines.screenCatch(level, bullet, from,
                target.orElseGet(() -> event.getHurtEntity().getBoundingBox().getCenter()))) {
            event.setCanceled(true);
            return;
        }
        // One that Sylar threw back, and nobody turned, does what his lane says and not what the gun would.
        if (com.jayptucker.heroesevolved.story.sylar.SylarProjectiles.strikes(bullet, event.getHurtEntity())) event.setCanceled(true);
    }

    private static void hurt(EntityHurtByGunEvent.Post event) {
        if (broken || event.getLogicalSide() != LogicalSide.SERVER) return;
        try {
            if (event.getHurtEntity() instanceof LivingEntity target) {
                PowerWeapons.hit(event.getAttacker(), target, event.getGunId(), event.getBullet().position());
                com.jayptucker.heroesevolved.ore.DayglassRounds.landed(event.getBullet(), target.getBoundingBox().getCenter(), target);
            }
        } catch (Throwable t) {
            fail("hurt", t);
        }
    }

    /** A jammed gun (Dead Trigger, {@link Jamming}) stays silent. Checked on both sides, since a player's shot starts on their client. */
    private static boolean jammed(LivingEntity shooter) {
        try {
            return Jamming.jammed(shooter);
        } catch (Throwable t) {
            fail("jam", t);
            return false;
        }
    }

    private static void fire(GunFireEvent event) {
        if (!broken && (jammed(event.getShooter()) || held(event.getShooter()))) event.setCanceled(true);
    }

    /** A body held still (stopped time, ice) fires nothing; asked on the server, which spawns the bullet (Trello #292). */
    private static boolean held(LivingEntity shooter) {
        try {
            return shooter instanceof net.minecraft.server.level.ServerPlayer player
                    && com.jayptucker.heroesevolved.ability.service.PowerRules.immobilized(player);
        } catch (Throwable t) {
            fail("held", t);
            return false;
        }
    }

    private static void reloading(GunReloadEvent event) {
        if (!broken && jammed(event.getEntity())) event.setCanceled(true);
    }

    private static void shot(GunShootEvent event) {
        if (broken) return;
        if (jammed(event.getShooter()) || held(event.getShooter())) { event.setCanceled(true); return; }
        if (slowedTrigger(event)) { event.setCanceled(true); return; }
        if (event.getLogicalSide() != LogicalSide.SERVER) return;
        try {
            ResourceLocation id = gunId(event.getGunItemStack());
            if (id != null) PowerWeapons.shot(event.getShooter(), id);
        } catch (Throwable t) {
            fail("shot", t);
        }
    }

    private static void block(AmmoHitBlockEvent event) {
        if (broken || !(event.getLevel() instanceof ServerLevel level)) return;
        try {
            var ammo = event.getAmmo();
            if (!coldInRange(ammo, event.getHitResult().getLocation())) return;
            PowerWeapons.hitBlock(level, event.getHitResult(), ammo.getOwner(), ammo.getGunId());
            com.jayptucker.heroesevolved.ore.DayglassRounds.landed(ammo, event.getHitResult().getLocation(), null);
        } catch (Throwable t) {
            fail("block", t);
        }
    }

    // ------------------------------------------------------------------
    // Slowed time: a caught shooter's trigger and a caught round's fuse
    // ------------------------------------------------------------------

    /** The game tick each shooter slowed time holds last fired, apart for each side (an integrated server shares this class). */
    private static final java.util.Map<java.util.UUID, Long> SLOWED_SERVER = new java.util.HashMap<>(), SLOWED_CLIENT = new java.util.HashMap<>();
    private static Field fuse;

    /**
     * Whether a shot comes too soon for a shooter that slowed time holds ({@link com.jayptucker.heroesevolved.time.PlayerTimeSlow#rate}):
     * the gun's own gap between shots, stretched by the same rate as the rest of them. Asked on both sides, since a player's
     * shot starts on their client; each counts game ticks, which both sides share.
     */
    private static boolean slowedTrigger(GunShootEvent event) {
        try {
            LivingEntity shooter = event.getShooter();
            var shots = event.getLogicalSide() == LogicalSide.SERVER ? SLOWED_SERVER : SLOWED_CLIENT;
            double rate = shooter instanceof net.minecraft.world.entity.player.Player player
                    ? com.jayptucker.heroesevolved.time.PlayerTimeSlow.rate(player) : 1;
            if (rate >= 1 || rate <= 0) { shots.remove(shooter.getUUID()); return false; }
            long now = shooter.level().getGameTime();
            Long last = shots.get(shooter.getUUID());
            if (last != null && now >= last && now - last < slowedGap(shooter, event.getGunItemStack(), rate)) return true;
            shots.put(shooter.getUUID(), now);
            return false;
        } catch (Throwable t) {
            fail("slowed trigger", t);
            return false;
        }
    }

    /** The ticks between shots of {@code gun} at {@code rate}: its own interval (milliseconds) over the rate, at least one. */
    static long slowedGap(LivingEntity shooter, ItemStack gun, double rate) {
        if (!(gun.getItem() instanceof IGun iGun)) return 1;
        long millis = com.tacz.guns.api.TimelessAPI.getCommonGunIndex(iGun.getGunId(gun))
                .map(index -> index.getGunData().getShootInterval(shooter, iGun.getFireMode(gun), gun)).orElse(50L);
        return Math.max(1, Math.round(millis / 50.0 / rate));
    }

    /** Gives back the tick an explosive round's fuse is about to count, while slowed time holds the round between full ticks. */
    static void holdFuse(Entity entity) {
        if (broken || !bullet(entity)) return;
        try {
            if (fuse == null) fuse = field(com.tacz.guns.entity.EntityKineticBullet.class, "explosionDelayCount");
            int left = fuse.getInt(entity);
            if (left < Integer.MAX_VALUE) fuse.setInt(entity, left + 1);
        } catch (Throwable t) {
            fail("fuse", t);
        }
    }

    // ------------------------------------------------------------------
    // Items
    // ------------------------------------------------------------------

    /** A gun with a full magazine and a round chambered, or empty if TaCZ doesn't know the id. */
    static ItemStack gun(ResourceLocation id, int ammo, boolean automatic) {
        if (broken) return ItemStack.EMPTY;
        try {
            // Built-in attachments (the Longshot's scope) are fitted as the gun smith table fits them; none for most guns.
            return GunItemBuilder.create().setId(id).setAmmoCount(ammo).setAmmoInBarrel(true)
                    .putAllVirtualAttachment(com.tacz.guns.util.DefaultGunAttachments.defaults(id))
                    .setFireMode(automatic ? FireMode.AUTO : FireMode.SEMI).build();
        } catch (Throwable t) {
            fail("gun", t);
            return ItemStack.EMPTY;
        }
    }

    static ItemStack ammo(ResourceLocation id, int count) {
        if (broken) return ItemStack.EMPTY;
        try {
            return AmmoItemBuilder.create().setId(id).setCount(count).build();
        } catch (Throwable t) {
            fail("ammo", t);
            return ItemStack.EMPTY;
        }
    }

    /** Saved carbines retain their id and ammo, but must adopt the new held-trigger mode when equipped. */
    static void prepareCold(ItemStack stack) {
        if (broken || stack.isEmpty()) return;
        try {
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun != null && PowerWeapons.COLD_GUN.equals(gun.getGunId(stack)) && gun.getFireMode(stack) != FireMode.AUTO)
                gun.setFireMode(stack, FireMode.AUTO);
        } catch (Throwable t) {
            fail("prepare Freeze Gun", t);
        }
    }

    /** The TaCZ gun id of a stack, or null if it isn't a TaCZ gun. */
    static @Nullable ResourceLocation gunId(ItemStack stack) {
        if (broken || stack.isEmpty()) return null;
        try {
            IGun gun = IGun.getIGunOrNull(stack);
            return gun == null ? null : gun.getGunId(stack);
        } catch (Throwable t) {
            fail("gunId", t);
            return null;
        }
    }

    /** The TaCZ ammo id of a stack, or null if it isn't TaCZ ammo. */
    static @Nullable ResourceLocation ammoId(ItemStack stack) {
        if (broken || stack.isEmpty()) return null;
        try {
            com.tacz.guns.api.item.IAmmo ammo = com.tacz.guns.api.item.IAmmo.getIAmmoOrNull(stack);
            return ammo == null ? null : ammo.getAmmoId(stack);
        } catch (Throwable t) {
            fail("ammoId", t);
            return null;
        }
    }

    static int ammoCount(ItemStack stack) {
        if (broken) return 0;
        try {
            IGun gun = IGun.getIGunOrNull(stack);
            return gun == null ? 0 : gun.getCurrentAmmoCount(stack) + (gun.hasBulletInBarrel(stack) ? 1 : 0);
        } catch (Throwable t) {
            fail("ammoCount", t);
            return 0;
        }
    }

    /**
     * A gun's internal reserve ("dummy ammo"): when a gun has one, TaCZ reloads from it instead of the inventory. The
     * Nullifier's battery is this reserve. Returns -1 for a gun without one.
     */
    static int reserve(ItemStack stack) {
        if (broken) return -1;
        try {
            IGun gun = IGun.getIGunOrNull(stack);
            return gun == null || !gun.useDummyAmmo(stack) ? -1 : gun.getDummyAmmoAmount(stack);
        } catch (Throwable t) {
            fail("reserve", t);
            return -1;
        }
    }

    /** Sets a gun's internal reserve and its cap, giving it one if it had none. */
    static void reserve(ItemStack stack, int rounds, int max) {
        if (broken) return;
        try {
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null) return;
            gun.setMaxDummyAmmoAmount(stack, max);
            gun.setDummyAmmoAmount(stack, Math.clamp(rounds, 0, max));
        } catch (Throwable t) {
            fail("setReserve", t);
        }
    }

    /** Fills a gun's magazine and chambers a round (an agent changing magazines). */
    static void reload(ItemStack stack, int ammo) {
        if (broken) return;
        try {
            IGun gun = IGun.getIGunOrNull(stack);
            if (gun == null) return;
            gun.setCurrentAmmoCount(stack, ammo);
            gun.setBulletInBarrel(stack, true);
        } catch (Throwable t) {
            fail("reload", t);
        }
    }

    // ------------------------------------------------------------------
    // Shooting (any living entity is a TaCZ gun operator)
    // ------------------------------------------------------------------

    /** Raises the gun in the shooter's main hand; TaCZ needs this before a shot and after a swap. */
    static void draw(LivingEntity shooter) {
        if (broken) return;
        try {
            IGunOperator.fromLivingEntity(shooter).draw(shooter::getMainHandItem);
        } catch (Throwable t) {
            fail("draw", t);
        }
    }

    /** Raises or lowers the sights of a creature's drawn gun: aimed shots take the gun's much smaller aim inaccuracy. */
    static void aim(LivingEntity shooter, boolean aiming) {
        if (broken) return;
        try {
            IGunOperator.fromLivingEntity(shooter).aim(aiming);
        } catch (Throwable t) {
            fail("aim", t);
        }
    }

    /** How far a shooter's sights are raised, 0 (hip) to 1 (aimed), as TaCZ syncs it to every side. 0 if unknown. */
    static float aiming(LivingEntity shooter) {
        if (broken) return 0;
        try {
            return IGunOperator.fromLivingEntity(shooter).getSynAimingProgress();
        } catch (Throwable t) {
            fail("aiming", t);
            return 0;
        }
    }

    /** Works the bolt of a creature's bolt-action gun after a shot (TaCZ answers {@code NEED_BOLT} until it does). */
    static void bolt(LivingEntity shooter) {
        if (broken) return;
        try {
            IGunOperator.fromLivingEntity(shooter).bolt();
        } catch (Throwable t) {
            fail("bolt", t);
        }
    }

    /** Fires the drawn gun along pitch and yaw. Returns TaCZ's result name ("SUCCESS", "IS_DRAWING", "COOL_DOWN", ...). */
    static String shoot(LivingEntity shooter, float pitch, float yaw) {
        if (broken) return "BROKEN";
        try {
            ShootResult result = IGunOperator.fromLivingEntity(shooter).shoot(() -> pitch, () -> yaw);
            return result.name();
        } catch (Throwable t) {
            fail("shoot", t);
            return "BROKEN";
        }
    }

    // ------------------------------------------------------------------
    // Bullets in flight (a shield turns them, a blast sets off the explosive ones)
    // ------------------------------------------------------------------

    /** Whether {@code entity} is a TaCZ bullet in flight. */
    static boolean bullet(Entity entity) {
        if (broken) return false;
        try {
            return entity instanceof com.tacz.guns.entity.EntityKineticBullet;
        } catch (Throwable t) {
            fail("bullet", t);
            return false;
        }
    }

    static boolean coldBullet(@Nullable Entity entity) { return bulletOf(entity, PowerWeapons.COLD_GUN); }

    /** Whether {@code entity} is a bullet in flight fired by {@code gun}. */
    static boolean bulletOf(@Nullable Entity entity, ResourceLocation gun) {
        if (broken || entity == null) return false;
        try {
            return entity instanceof com.tacz.guns.entity.EntityKineticBullet bullet && gun.equals(bullet.getGunId());
        } catch (Throwable t) {
            fail("bullet's gun", t);
            return false;
        }
    }

    /** TaCZ's lifetime is tick based; enforce the cold stream's distance at its actual contact too. */
    private static boolean coldInRange(Entity round, Vec3 at) {
        if (!coldBullet(round)) return true;
        try {
            if (bulletOrigin == null) {
                bulletOrigin = field(com.tacz.guns.entity.EntityKineticBullet.class, "startPos");
            }
            Vec3 origin = (Vec3) bulletOrigin.get(round);
            return origin != null && origin.distanceToSqr(at) <= PowerWeapons.COLD_RANGE * PowerWeapons.COLD_RANGE;
        } catch (Throwable t) {
            fail("cold range", t);
            return false;
        }
    }

    /** Uses TaCZ's own hitboxes and block rules for the incoming leg of a portal shot. */
    static boolean bulletObstructed(Projectile round, Vec3 from, Vec3 to) {
        var clip = bulletClip(round, new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, round));
        return com.tacz.guns.util.block.BlockRayTrace.rayTraceBlocks(round.level(), clip).getType() != HitResult.Type.MISS
                || com.tacz.guns.util.EntityUtil.findEntityOnPath(round, from, to) != null;
    }

    static ClipContext bulletClip(Entity round, ClipContext clip) {
        if (broken) return clip;
        try {
            if (round instanceof com.tacz.guns.entity.EntityKineticBullet bullet
                    && PowerWeapons.COLD_GUN.equals(bullet.getGunId())) {
                return new ClipContext(clip.getFrom(), clip.getTo(), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, round);
            }
        } catch (Throwable t) {
            fail("bullet clip", t);
        }
        return clip;
    }

    /** TaCZ keeps ballistics and the damage falloff origin in runtime fields, outside the vanilla save data. */
    static @Nullable Projectile breachBullet(Projectile source, DimensionTransition transition, UnaryOperator<Vec3> map) {
        if (!(source instanceof com.tacz.guns.entity.EntityKineticBullet round)) return null;
        try {
            if (bulletFields == null) {
                Class<?> type = com.tacz.guns.entity.EntityKineticBullet.class;
                Field[] fields = Arrays.stream(type.getDeclaredFields()).filter(f -> !Modifier.isStatic(f.getModifiers()))
                        .toArray(Field[]::new);
                Field origin = type.getDeclaredField("startPos");
                for (Field field : fields) field.setAccessible(true);
                origin.setAccessible(true);
                bulletOrigin = origin;
                bulletFields = fields;
            }
            ServerLevel destination = transition.newLevel();
            boolean newWorld = round.level() != destination;
            var moved = round;
            if (newWorld) {
                if (!round.canChangeDimensions(round.level(), destination)
                        || !net.neoforged.neoforge.common.CommonHooks.onTravelToDimension(round, destination.dimension())) return null;
                moved = com.tacz.guns.entity.EntityKineticBullet.TYPE.create(destination);
                if (moved == null) return null;
                moved.restoreFrom(round);
                moved.setUUID(round.getUUID());
                for (Field field : bulletFields) field.set(moved, field.get(round));
                moved.setOwner(round.getOwner());
                moved.tickCount = round.tickCount;
            }
            Vec3 origin = (Vec3) bulletOrigin.get(round);
            bulletOrigin.set(moved, map.apply(origin == null ? round.position() : origin));
            Vec3 at = transition.pos();
            moved.absMoveTo(at.x, at.y, at.z, transition.yRot(), transition.xRot());
            moved.setDeltaMovement(transition.speed());
            if (newWorld) {
                if (!destination.addFreshEntity(moved)) return null;
                destination.resetEmptyTime();
                round.remove(Entity.RemovalReason.CHANGED_DIMENSION);
                com.jayptucker.heroesevolved.time.TaczAmmoRecovery.transferred(round, moved);
            }
            return moved;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError incompatible) {
            fail("breach bullet", incompatible);
            return null;
        }
    }

    /**
     * An explosive bullet's blast radius and whether it breaks blocks, or null for an ordinary round. TaCZ keeps these
     * private, so they are read by reflection; any failure just treats the round as ordinary.
     */
    static float[] explosive(Entity entity) {
        if (broken || !bullet(entity)) return null;
        try {
            Class<?> type = com.tacz.guns.entity.EntityKineticBullet.class;
            if (!(boolean) field(type, "explosion").get(entity)) return null;
            float radius = (float) field(type, "explosionRadius").get(entity);
            boolean destroy = (boolean) field(type, "explosionDestroyBlock").get(entity);
            return new float[] {Math.max(1, radius), destroy ? 1 : 0};
        } catch (Throwable t) {
            return null;
        }
    }

    /** Turns an explosive bullet into an ordinary one; anything that goes wrong leaves it as it was. */
    static void disarm(Entity entity) {
        if (broken || !bullet(entity)) return;
        try { field(com.tacz.guns.entity.EntityKineticBullet.class, "explosion").set(entity, false); }
        catch (Throwable ignored) { /* As it was. */ }
    }

    /** A bare TaCZ bullet (tests): ordinary, or explosive with {@code radius}. */
    static Entity testBullet(net.minecraft.server.level.ServerLevel level, float radius) {
        try {
            var bullet = new com.tacz.guns.entity.EntityKineticBullet(com.tacz.guns.entity.EntityKineticBullet.TYPE, level);
            // A gun gives it where it was fired from, and it measures how much is left in it from there when it strikes.
            field(com.tacz.guns.entity.EntityKineticBullet.class, "startPos").set(bullet, net.minecraft.world.phys.Vec3.ZERO);
            if (radius > 0) {
                Class<?> type = com.tacz.guns.entity.EntityKineticBullet.class;
                field(type, "explosion").set(bullet, true);
                field(type, "explosionRadius").set(bullet, radius);
            }
            return bullet;
        } catch (Throwable t) {
            fail("testBullet", t);
            return null;
        }
    }

    private static java.lang.reflect.Field field(Class<?> type, String name) throws NoSuchFieldException {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }
}
