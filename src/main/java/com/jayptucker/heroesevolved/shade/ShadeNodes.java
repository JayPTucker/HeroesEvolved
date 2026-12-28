package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Shade's tree outside the five keys: what each skill adds to a blow, to going under and to standing in the dark; the
 * skills that sit on a key of their own (Sleight of Hand, Go On Ahead, Under My Shadow, Do As I Do, Follow Me Down); the
 * seven hidden techniques; and what the other new powers' light does to it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ShadeNodes {
    private static final class State {
        ServerPlayer p;
        Vec3 at;
        long stillSince, freshUntil = -1000, newMoonUntil = -1000, shutAt = -10_000;
        boolean still;
        /** Weak Knees: who was struck last through their shadow, and when. */
        final Map<UUID, Long> struck = new HashMap<>();
        /** Shadow Tag: whose shadow they stand on, and since when. */
        UUID tagged;
        int tag;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Friends under a Shade's shadow: whose it is, and until when. */
    private record Shelter(ServerPlayer by, LivingEntity friend, long until) {}
    private static final Map<UUID, Shelter> SHELTERS = new HashMap<>();
    /** One free blow for whoever came up beside them. */
    private static final Map<UUID, Long> FREE = new HashMap<>();
    /** Mobs a dead friend's death didn't alarm. */
    private static final Map<UUID, Long> CALM = new HashMap<>();
    private static boolean echoing;

    private ShadeNodes() {}

    private static State state(ServerPlayer p) {
        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        if (s.p != p) { s.p = p; s.at = p.position(); s.stillSince = Reserve.now(p); }
        return s;
    }
    static void technique(ServerPlayer p, String id) { Techniques.find(p, NewPowers.SHADE, id); }
    static boolean knows(ServerPlayer p, String id) { return Techniques.found(p, NewPowers.SHADE, id); }

    // ---- The skills on a key

    static boolean canUse(ServerPlayer p, String node) {
        if (Umbra.UMBRA.spent(p)) { say(p, "shade.heroesevolved.shadowless"); return false; }
        return switch (node) {
            case "sleight_of_hand", "do_as_i_do" -> { boolean any = aimed(p, ShadeGeometry.DARK) != null; if (!any) say(p, "shade.heroesevolved.nobody"); yield any; }
            case "under_my_shadow" -> { boolean any = friend(p) != null; if (!any) say(p, "shade.heroesevolved.no_friend"); yield any; }
            case "go_on_ahead", "follow_me_down" -> { if (Umbra.UMBRA.home(p) <= 0 && !Scout.out(p)) { say(p, "shade.heroesevolved.none_home"); yield false; } yield true; }
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "sleight_of_hand" -> sleight(p);
            case "go_on_ahead" -> Scout.start(p);
            case "under_my_shadow" -> shelter(p, friend(p));
            case "do_as_i_do" -> doAsIDo(p);
            case "follow_me_down" -> GoUnder.together(p);
            default -> false;
        };
    }
    /** Pressed while it runs: the shadow sent ahead has them follow it. */
    static boolean again(ServerPlayer p, String node) { return node.equals("go_on_ahead") && Scout.out(p) && Scout.start(p); }

    /** The shadow's hand empties theirs. From a player nothing is taken: their hand only can't close. */
    private static boolean sleight(ServerPlayer p) {
        LivingEntity foe = aimed(p, ShadeGeometry.DARK);
        if (foe == null) return false;
        Shadows.Way way = reach(p, foe);
        if (way == null) { short_(p, Shadows.fall(foe).foot()); return false; }
        int touch = ShadeGeometry.touch(way.total());
        pose(p, ArmPose.SHADE_PICK, touch + 8);
        show(p, Piece.SHADE_HAND, way.points().getFirst(), way.end(), .8, p, p.getId());
        Umbra.Away shadow = Umbra.UMBRA.take(p, way.end());
        Casts.start(later(p, touch, () -> {
            Umbra.UMBRA.done(p, shadow, foe.level() == p.level() ? foe.position() : way.end());
            if (!foe.isAlive() || foe.level() != p.level() || Shadows.fall(foe).off(way.end()) > 2.4) return;
            Vec3 hand = Casts.centre(foe);
            show(p, Piece.SHADE_SHOULDER, foe.position(), ShadeGeometry.behind(foe.position(), foe.getYHeadRot(), .8), 1, foe);
            if (unseen(p, foe)) touched(p);
            if (foe instanceof ServerPlayer other) {
                ItemStack held = other.getMainHandItem();
                other.stopUsingItem();
                if (!held.isEmpty()) other.getCooldowns().addCooldown(held.getItem(), 60);
                StayPut.arm(p, foe, 60);
                return;
            }
            if (Casts.boss(foe)) { StayPut.arm(p, foe, 20); return; }
            boolean any = false;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
                ItemStack held = foe.getItemBySlot(slot);
                if (held.isEmpty()) continue;
                foe.stopUsingItem();
                foe.setItemSlot(slot, ItemStack.EMPTY);
                ItemEntity item = new ItemEntity(p.level(), hand.x, hand.y, hand.z, held);
                Vec3 out = StyleHits.right(p.getLookAngle().multiply(1, 0, 1).normalize());
                item.setDeltaMovement(out.x * .35, .28, out.z * .35);
                item.setPickUpDelay(30);
                p.serverLevel().addFreshEntity(item);
                any = true;
            }
            if (!any) StayPut.arm(p, foe, 60);
            if (foe instanceof Mob mob) mob.setCanPickUpLoot(false);
            sound(p, hand, SoundEvents.ITEM_FRAME_REMOVE_ITEM, 1, .8F);
        }));
        return true;
    }

    private static @Nullable LivingEntity friend(ServerPlayer p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity best = null;
        double most = .8;
        for (LivingEntity f : Casts.friends(p, p.position(), 24, false)) {
            double k = Casts.centre(f).subtract(eye).normalize().dot(look);
            if (k > most) { most = k; best = f; }
        }
        return best;
    }

    /** Your shadow over a friend: they cast none, foes lose them, and the first blow at them lands on it. */
    private static boolean shelter(ServerPlayer p, @Nullable LivingEntity friend) {
        if (friend == null) return false;
        SHELTERS.put(friend.getUUID(), new Shelter(p, friend, p.serverLevel().getGameTime() + 200));
        Marks.SHELTERED.on(friend, 1, 200);
        pose(p, ArmPose.SHADE_COVER_FRIEND, 18);
        show(p, Piece.SHADE_HAND, Shadows.fall(p).foot(), friend.position(), 1, p, p.getId());
        show(p, Piece.SHADE_SHEET, friend.position(), friend.position().add(0, 1, 0), 1, friend);
        sound(p, friend.position(), SoundEvents.WOOL_PLACE, 1, .6F);
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, friend.getBoundingBox().inflate(24), m -> m.getTarget() == friend && !Casts.boss(m))) mob.setTarget(null);
        if (friend instanceof ServerPlayer other) say(other, "shade.heroesevolved.sheltered");
        return true;
    }

    /** Your shadow stands on the far side of them and does what you do. */
    static final class Double_ extends Casts.Cast {
        final LivingEntity foe;
        Vec3 at;
        private final Umbra.Away shadow;
        Double_(ServerPlayer p, LivingEntity foe) {
            super(p, NewPowers.SHADE);
            this.foe = foe;
            shadow = Umbra.UMBRA.take(p, foe.position());
            place();
            flag(p, DOUBLED, true);
            show(p, Piece.SHADE_STANDS, at, foe.position(), 1, null, p.getId());
        }
        private void place() {
            Vec3 far = foe.position().subtract(p.position()).multiply(1, 0, 1);
            Vec3 want = foe.position().add((far.lengthSqr() < 1e-3 ? StyleHits.level(p) : far.normalize()).scale(1.5 + foe.getBbWidth() * .5));
            double g = Shadows.ground(level, want.x, foe.getY(), want.z, 1.6, 3);
            Vec3 to = new Vec3(want.x, Double.isNaN(g) ? foe.getY() : g, want.z);
            at = at == null ? to : at.lerp(to, .35);
        }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != level || foe.distanceToSqr(p) > 40 * 40) return false;
            place();
            if (age % 2 == 1) Marks.DOUBLE.on(p, foe.getId(), 8, at);
            return age < 200;
        }
        @Override protected void end() { flag(p, DOUBLED, false); Marks.DOUBLE.off(p); Umbra.UMBRA.done(p, shadow, at); }
    }
    private static boolean doAsIDo(ServerPlayer p) {
        LivingEntity foe = aimed(p, ShadeGeometry.DARK);
        if (foe == null || Casts.running(p, Double_.class) != null) return false;
        if (reach(p, foe) == null) { short_(p, Shadows.fall(foe).foot()); return false; }
        pose(p, ArmPose.SHADE_BECKON, 18);
        Casts.start(new Double_(p, foe));
        return true;
    }

    // ---- A blow through a shadow

    /** Nowhere to Look: the next blow after coming up counts as unseen. */
    static boolean fresh(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s != null && Reserve.now(p) < s.freshUntil; }

    /** A foe touched that never knew: what the Evolved trial counts. */
    static void touched(ServerPlayer p) { Umbra.UMBRA.glow(p, .13); EvolutionTrials.advance(p, NewPowers.SHADE); }

    static void before(ServerPlayer p, LivingEntity t, boolean unseen) {
        if (unseen) EvolutionTrials.advance(p, NewPowers.SHADE);
        if (has(p, "nobody_saw") && unseen && t instanceof Mob) for (Mob near : p.serverLevel().getEntitiesOfClass(Mob.class, t.getBoundingBox().inflate(12), m -> m != t && m.getTarget() != p)) CALM.put(near.getUUID(), p.level().getGameTime() + 40);
    }
    static void after(ServerPlayer p, LivingEntity t, boolean unseen) {
        State s = state(p);
        s.freshUntil = -1000;
        if (!t.isAlive()) {
            if (unseen && has(p, "nobody_saw")) Umbra.UMBRA.allHome(p);
            return;
        }
        if (has(p, "turn_around") && t instanceof Mob) turn(p, t, ShadeGeometry.behind(t.position(), t.getYHeadRot(), 3), 20, false);
        long now = Reserve.now(p);
        Long last = s.struck.put(t.getUUID(), now);
        if (has(p, "weak_knees") && last != null && now - last < 80 && now - last > 2 && !Casts.boss(t)) {
            Captives.hold(p, t, Captives.How.ROOTED, 30);
            show(p, Piece.SHADE_KNEES, Shadows.fall(t).foot(), t.position(), 1, t);
            s.struck.remove(t.getUUID());
        }
        if (s.struck.size() > 40) s.struck.values().removeIf(at -> now - at > 80);
    }

    /** It turns to look at {@code at}, and for {@code ticks} that is all it does; {@code lose}: it forgets whoever it was after. */
    static void turn(ServerPlayer p, LivingEntity t, Vec3 at, int ticks, boolean lose) {
        if (!(t instanceof Mob mob) || Casts.boss(t)) return;
        if (lose) mob.setTarget(null);
        Casts.start(new Casts.Cast(p, NewPowers.SHADE) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                if (!mob.isAlive()) return false;
                float yaw = (float) Math.toDegrees(Math.atan2(mob.getX() - at.x, at.z - mob.getZ()));
                float now = net.minecraft.util.Mth.approachDegrees(mob.getYRot(), yaw, 36);
                mob.setYRot(now); mob.setYBodyRot(now); mob.setYHeadRot(now);
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(at.x, at.y + 1.4, at.z);
                if (lose && mob.getTarget() != null && age < ticks / 2) mob.setTarget(null);
                return age < ticks;
            }
        });
    }

    @SubscribeEvent
    public static void struck(LivingDamageEvent.Post event) {
        if (echoing || !(event.getSource().getEntity() instanceof ServerPlayer p) || event.getEntity().level().isClientSide || event.getNewDamage() <= 0) return;
        LivingEntity t = event.getEntity();
        // Do As I Do: whatever the owner lands, the shadow lands too, from the other side.
        for (Double_ d : Casts.all(Double_.class)) if (d.p == p && d.foe == t && d.age > 8) {
            float hit = event.getNewDamage() * .5F;
            Casts.start(later(p, 3, () -> {
                if (!t.isAlive()) return;
                show(p, Piece.SHADE_TOUCH, Casts.centre(t), Casts.centre(t).add(d.at.subtract(t.position()).normalize()), 1, null);
                echoing = true;
                try { strike(p, t, hit, d.at); } finally { echoing = false; }
            }));
        }
    }

    /** Near Enough: what lands in a foe's shadow has hit the foe. */
    @SubscribeEvent
    public static void near(ProjectileImpactEvent event) {
        if (event.getRayTraceResult().getType() != HitResult.Type.BLOCK || !(event.getProjectile().getOwner() instanceof ServerPlayer p) || !NewPowers.wields(p, NewPowers.SHADE) || !has(p, "near_enough")) return;
        Projectile shot = event.getProjectile();
        Vec3 at = event.getRayTraceResult().getLocation();
        for (LivingEntity t : StyleHits.foes(p, at, ShadeGeometry.LONGEST)) {
            Shadows.Fall fall = Shadows.fall(t);
            if (!fall.lies() || fall.off(at) > ShadeGeometry.HALF + .35 || Math.abs(at.y - fall.tip().y) > 1.4 && Math.abs(at.y - fall.foot().y) > 1.4) continue;
            double damage = shot instanceof AbstractArrow arrow ? Math.ceil(arrow.getBaseDamage() * shot.getDeltaMovement().length()) : 5;
            ShadeService.blow(p, t, damage, at.distanceToSqr(t.position()) < .1 ? p.position() : at);
            show(p, Piece.SHADE_HAND, at, fall.foot(), .5, null, p.getId());
            // A trident stays where it stuck: it is still theirs.
            if (shot instanceof net.minecraft.world.entity.projectile.ThrownTrident) break;
            event.setCanceled(true);
            shot.discard();
            return;
        }
    }

    // ---- Coming and going

    static void cameUp(ServerPlayer p) {
        if (has(p, "nowhere_to_look")) {
            state(p).freshUntil = Reserve.now(p) + 100;
            for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.getTarget() == p && !Casts.boss(m))) mob.setTarget(null);
        }
    }
    /** A friend brought up by a Shade has one free blow. */
    static void broughtUp(ServerPlayer friend) { FREE.put(friend.getUUID(), friend.level().getGameTime() + 100); }

    static void wentFlat(ServerPlayer p) {
        if (Shadows.newMoon(p.level())) {
            technique(p, "new_moon");
            long day = p.level().getDayTime() % 24000;
            state(p).newMoonUntil = p.level().getGameTime() + Math.max(20, 24000 - day);
        }
    }
    /** After going under on a night without a moon, until sunrise, lit ground counts for half. */
    static boolean newMoon(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s != null && p.level().getGameTime() < s.newMoonUntil; }

    /** Tag Along: while they ride in a friend's shadow, their moves come out of it. */
    static Shadows.Fall own(ServerPlayer p) {
        Entity host = Under.host(p);
        return host != null && has(p, "tag_along") ? Shadows.fall(host) : Shadows.fall(p);
    }
    /** Your Own Light: the shadows thrown by a light they set down are all theirs, wherever they are. */
    static @Nullable Shadows.Way byOwnLight(ServerPlayer p, LivingEntity t) {
        if (!has(p, "your_own_light")) return null;
        Shadows.Fall fall = Shadows.fall(t);
        if (fall.light().lamp() == null) return null;
        for (Lights.Held held : Lights.all(p.level())) if (held.now() > 0 && held.owner().equals(p.getUUID()) && held.pos().getCenter().distanceToSqr(fall.light().lamp()) < 2)
            return new Shadows.Way(List.of(fall.tip(), fall.foot()), 0, fall.length(), true);
        return null;
    }
    /** How well shadows hold here: half as long in a room lit from every side. */
    static double thickness(Level level, Vec3 at) {
        BlockPos pos = BlockPos.containing(at.add(0, .5, 0));
        if (level.getBrightness(LightLayer.BLOCK, pos) < 11) return 1;
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBrightness(LightLayer.BLOCK, pos.relative(d, 3)) < 11) return 1;
        return .5;
    }

    /** Stand Still: two seconds without a step in the dark, and nobody can see them until they take one. */
    static boolean still(ServerPlayer p) { return flagged(p, STILL); }

    // ---- Light, and what comes to it

    /** Moths: with every light covered but one, foes in the dark walk toward the one that's left. */
    static void moths(ServerPlayer p, Vec3 covered) {
        if (!has(p, "moths")) return;
        List<BlockPos> left = LightsOut.lights(p.serverLevel(), covered, 20);
        if (left.size() != 1) return;
        Vec3 to = left.getFirst().getCenter();
        show(p, Piece.SHADE_MOTHS, to, to.add(0, 1, 0), 1, null);
        for (LivingEntity t : StyleHits.foes(p, to, 24)) if (t instanceof Mob mob && !Casts.boss(t) && !Shadows.lit(p.level(), t.position())) {
            mob.setTarget(null);
            mob.getNavigation().moveTo(to.x, to.y, to.z, 1);
            CALM.put(mob.getUUID(), p.level().getGameTime() + 100);
        }
    }

    /** Sunlight let off near them: their shadows burn away, their dusk lifts, and they are thrown up out of the ground. */
    public static void flash(ServerLevel level, Vec3 at, double radius, ServerPlayer by) {
        for (Reserve.Pool pool : Umbra.UMBRA.pools()) {
            ServerPlayer p = pool.player;
            if (p == by || p.level() != level || p.position().distanceToSqr(at) > radius * radius || Allies.allied(p, by)) continue;
            Umbra.UMBRA.burn(p, 2);
        }
        for (Dusk.Patch patch : Dusk.all(level)) if (patch.at.distanceTo(at) < radius + patch.radius * .5 && level.getEntity(patch.body) instanceof ServerPlayer p && !Allies.allied(p, by)) Dusk.lift(level, patch);
        Under.flash(level, at, radius, by);
    }
    /**
     * The shadow they have just struck by, if it was a friend's light that threw it: an Aurora's glow, a lamp a Sunborn
     * hung, or the evening that comes through a Worldwalker's seam.
     */
    static void lent(ServerPlayer p, LivingEntity t) {
        Vec3 lamp = Shadows.fall(t).light().lamp();
        if (lamp == null) return;
        ServerLevel level = p.serverLevel();
        if (!level.isDay()) Together.did(p, NewPowers.SHADE, Together.near(p, NewPowers.AURORA, lamp.subtract(0, 1.5, 0), 1), NewPowers.AURORA, "glow_in_the_dark");
        Together.did(p, NewPowers.SHADE, com.jayptucker.heroesevolved.sunborn.SunbornNodes.hung(level, lamp), NewPowers.SUNBORN, "long_shadows");
        for (var seam : com.jayptucker.heroesevolved.worldwalking.Seams.in(level)) if (seam.open() && seam.at().subtract(lamp).horizontalDistanceSqr() < .1)
            Together.did(p, NewPowers.SHADE, seam.owner, NewPowers.WORLDWALKING, "evening_light");
    }

    /** An Aurora's Curtain shows whoever crosses it, under the ground or not. */
    public static void shown(LivingEntity t) {
        if (t instanceof ServerPlayer p && Under.lying(p)) { say(p, "shade.heroesevolved.thrown_out"); Under.up(p, p.position()); }
    }

    // ---- Every tick

    static void tick(ServerPlayer p) {
        State s = state(p);
        long now = Reserve.now(p);
        boolean moved = p.position().distanceToSqr(s.at) > .0009;
        if (moved) { s.at = p.position(); s.stillSince = now; }
        long still = now - s.stillSince;
        if (now % 4 == 0) {
            boolean dark = !Shadows.lit(p.level(), p.position());
            boolean hide = still >= 40 && dark && !Under.is(p) && has(p, "stand_still") && !Umbra.UMBRA.surging(p);
            if (hide && !still(p)) for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(24), m -> m.getTarget() == p && !Casts.boss(m) && m.distanceToSqr(p) > 9)) mob.setTarget(null);
            flag(p, STILL, hide);
            flag(p, SNEAKING, p.isShiftKeyDown());
            tag(p, s);
        }
        if (moved && still(p)) flag(p, STILL, false);
        if (now % 20 != 0) return;
        if (has(p, "night_eyes")) {
            MobEffectInstance eyes = p.getEffect(MobEffects.NIGHT_VISION);
            if (eyes == null || eyes.getDuration() < 230 && !eyes.isInfiniteDuration()) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
        }
        if (has(p, "out_of_the_sun")) for (LivingEntity f : Casts.friends(p, p.position(), 12, false)) if (!Shadows.lit(p.level(), f.position())) {
            f.clearFire();
            if (f instanceof ServerPlayer other) PlayerEnergyService.restore(other, 1.2);
        }
        if (still >= 100) {
            boolean dark = !Shadows.lit(p.level(), p.position());
            if (dark && p.isShiftKeyDown() && !p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(3), m -> m instanceof Cat || m instanceof Ocelot).isEmpty()) technique(p, "cats_eyes");
            if (now - s.shutAt > 2400 && shut(p)) {
                s.shutAt = now;
                technique(p, "eyes_shut");
                Umbra.UMBRA.oneMore(p);
                show(p, Piece.SHADE_CAUGHT, p.position(), p.position().add(0, 1, 0), 1.4, p);
                say(p, "shade.heroesevolved.one_more");
            }
        }
    }

    /** A closed room with no light in it at all. */
    private static boolean shut(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        if (p.level().getBrightness(LightLayer.BLOCK, at) > 0 || p.level().getBrightness(LightLayer.SKY, at) > 0 && Shadows.day(p.level())) return false;
        for (Direction d : Direction.values()) {
            boolean wall = false;
            BlockPos.MutableBlockPos pos = at.above().mutable();
            for (int i = 0; i < 9 && !wall; i++) wall = p.level().getBlockState(pos.move(d)).isCollisionShapeFullBlock(p.level(), pos);
            if (!wall) return false;
        }
        return true;
    }

    /** Shadow Tag: stand on a foe's shadow and stay there, and it can't get away. */
    private static void tag(ServerPlayer p, State s) {
        LivingEntity on = null;
        if (p.onGround() && !Under.is(p)) for (LivingEntity t : StyleHits.foes(p, p.position(), 10)) {
            Shadows.Fall fall = Shadows.fall(t);
            if (fall.lies() && fall.off(p.position()) < .7 && t.distanceToSqr(p) > 1.4) { on = t; break; }
        }
        if (on == null) { s.tagged = null; s.tag = 0; return; }
        if (!on.getUUID().equals(s.tagged)) { s.tagged = on.getUUID(); s.tag = 0; }
        s.tag += 4;
        if (s.tag < (knows(p, "shadow_tag") ? 8 : 30) || Casts.boss(on)) return;
        technique(p, "shadow_tag");
        // It runs on the spot: nothing holds its legs, it only gets nowhere.
        Vec3 lay = Shadows.fall(on).along();
        if (on.getDeltaMovement().dot(lay) != 0) on.setDeltaMovement(0, Math.min(0, on.getDeltaMovement().y), 0);
        Captives.hold(p, on, Captives.How.ROOTED, on instanceof ServerPlayer ? 9 : 6);
        if (s.tag % 20 == 0) Marks.GRIPPED.on(on, .7, 24);
    }

    /** Puppet Show: a Hand Shadow between a fire and a wall, with people watching. */
    static void puppets(ServerPlayer p) {
        if (!HandShadows.onAWall(p)) return;
        List<LivingEntity> watching = HandShadows.audience(p, 14);
        if (watching.isEmpty()) return;
        technique(p, "puppet_show");
        Vec3 way = Shadows.fall(p).light().away(p.position());
        show(p, Piece.SHADE_PUPPETS, p.position(), p.position().add(way), 1, p);
        for (LivingEntity t : watching) {
            if (t instanceof AbstractVillager villager) {
                villager.getNavigation().moveTo(p.getX() - way.x * 2, p.getY(), p.getZ() - way.z * 2, .6);
                villager.getLookControl().setLookAt(p);
                p.serverLevel().broadcastEntityEvent(villager, (byte) 14);
                sound(p, villager.position(), SoundEvents.VILLAGER_CELEBRATE, .7F, 1);
            } else if (t instanceof Mob mob && Casts.foe(p, t) && !Casts.boss(t)) {
                Vec3 off = t.position().add(t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(12));
                mob.setTarget(null);
                CALM.put(mob.getUUID(), p.level().getGameTime() + 100);
                mob.getNavigation().moveTo(off.x, off.y, off.z, 1.35);
            }
        }
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (!SHELTERS.isEmpty()) SHELTERS.values().removeIf(s -> !s.friend.isAlive() || s.friend.level().getGameTime() >= s.until);
        if (now % 40 == 0) { CALM.values().removeIf(until -> now > until + 40); FREE.values().removeIf(until -> now > until + 40); }
    }

    // ---- What finds whom

    @SubscribeEvent
    public static void hunt(LivingChangeTargetEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getNewAboutToBeSetTarget() instanceof LivingEntity at) || Casts.boss(event.getEntity())) return;
        if (SHELTERS.containsKey(at.getUUID())) { event.setCanceled(true); return; }
        Long calm = CALM.get(event.getEntity().getUUID());
        if (calm != null && event.getEntity().level().getGameTime() < calm) { event.setCanceled(true); return; }
        if (at instanceof ServerPlayer p && still(p) && event.getEntity().distanceToSqr(p) > 4) event.setCanceled(true);
    }

    /** The first blow at a sheltered friend lands on the shadow; a friend's free blow after coming up counts double. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide) return;
        Shelter s = SHELTERS.isEmpty() ? null : SHELTERS.get(event.getEntity().getUUID());
        if (s != null && event.getSource().getEntity() != null && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            SHELTERS.remove(s.friend.getUUID());
            Marks.SHELTERED.off(s.friend);
            show(s.by, Piece.SHADE_SHUT, s.friend.position(), s.friend.position().add(0, 1, 0), 1.6, s.friend);
            sound(s.by, s.friend.position(), SoundEvents.WOOL_BREAK, 1.2F, .5F);
            return;
        }
        if (!FREE.isEmpty() && event.getSource().getEntity() instanceof ServerPlayer p) {
            Long until = FREE.remove(p.getUUID());
            if (until != null && p.level().getGameTime() < until) event.setAmount(event.getAmount() * 2);
        }
    }

    /** Soft Step: on dark ground their feet make no sound, and nothing that listens hears them. */
    private static boolean soft(Entity e) {
        return e instanceof ServerPlayer p && (Under.is(p) || flagged(p, GLIDING) || NewPowers.wields(p, NewPowers.SHADE) && has(p, "soft_step") && !Shadows.lit(p.level(), p.position()));
    }
    @SubscribeEvent
    public static void step(PlayLevelSoundEvent.AtEntity event) {
        if (event.getSound() != null && event.getEntity() instanceof ServerPlayer && event.getSound().value().getLocation().getPath().endsWith(".step") && soft(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void heard(VanillaGameEvent event) {
        if (event.getCause() instanceof ServerPlayer p && (event.getVanillaEvent().is(GameEvent.STEP.key()) || event.getVanillaEvent().is(GameEvent.HIT_GROUND.key()) || event.getVanillaEvent().is(GameEvent.SWIM.key())) && soft(p)) event.setCanceled(true);
    }

    static void forget(ServerPlayer p) {
        STATES.remove(p.getUUID()); FREE.remove(p.getUUID());
        SHELTERS.values().removeIf(s -> s.by == p || s.friend == p);
        LightsOut.forget(p); GoUnder.forget(p);
    }
    static void clear() { STATES.clear(); SHELTERS.clear(); FREE.clear(); CALM.clear(); LightsOut.clear(); }
}
