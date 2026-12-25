package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.TimeGhostPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Trade Places. Look at a creature or a player within {@link TimeGeometry#TRADE_RANGE} blocks and the two of you fold through space into
 * each other's places: pull a friend out of danger, put a foe where you stood, or step into the archer's nest. A foe loses its next
 * second as it arrives, and has to find you again. Kept down on one and let go on another, those two trade. At a sprint it arrives with
 * your speed, right after a dodge in front of its own swing, and sneaking you trade with a thing.
 *
 * <p>Bosses are too heavy in time to move; a player who is no friend is traded only where you could fight them. Both of you must fit where
 * the other stood, and anyone who isn't a foe is only ever moved somewhere safe.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Trades {
    /** What a thing has to be to be traded with when it is a block. */
    public static final TagKey<Block> THINGS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "trades_places"));
    /** Musical Chairs: how near, and how many. Take My Place: how far, and how often. */
    static final double CHAIRS = 8, MY_PLACE = 24;
    static final int CHAIRS_MOST = 9, MY_PLACE_AGAIN = 400;
    /** The most a foe can do to itself with its own swing. */
    private static final float OWN_SWING = 12;
    private static final Map<UUID, Long> STOOD_IN = new HashMap<>();

    private Trades() {}

    // ---- Who, and whether there is room

    /** Who you may trade with: anyone living you can see, but a player you may neither help nor fight. */
    static boolean tradable(ServerPlayer p, LivingEntity t) {
        if (t == p || !t.isAlive() || t.isPassenger() || t.isVehicle() || t instanceof ArmorStand || SpaceTimeService.isSuspended(t) && !p.getUUID().equals(SpaceTimeService.holder(t))) return false;
        if (t instanceof Player other) return StyleOps.isFriend(p, other) || other.isShiftKeyDown() || FlightSkillService.hostile(p, other);
        return true;
    }

    /** Monsters, whatever is hunting you, and players you could fight who aren't crouching to be taken. */
    static boolean foe(ServerPlayer p, LivingEntity t) {
        if (t instanceof Player other) return !StyleOps.isFriend(p, other) && !other.isShiftKeyDown() && FlightSkillService.hostile(p, t);
        return FlightSkillService.hostile(p, t) && (t instanceof Enemy || t instanceof Mob mob && mob.getTarget() == p);
    }

    static LivingEntity target(ServerPlayer p) { return Targeting.livingEntityInSight(p, TimeGeometry.TRADE_RANGE, t -> tradable(p, t)); }

    /** Whether {@code t} could stand at {@code at}: a foe anywhere it fits (over the drop, in the fire), anyone else only somewhere safe. */
    private static boolean fits(ServerPlayer p, LivingEntity t, Vec3 at) {
        if (t == p || !foe(p, t)) return SpaceTimeService.safe(t, at);
        AABB box = t.getBoundingBox().move(at.subtract(t.position()));
        ServerLevel level = p.serverLevel();
        return level.getWorldBorder().isWithinBounds(box) && level.hasChunksAt(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ)) && level.noCollision(t, box);
    }
    private static boolean room(ServerPlayer p, LivingEntity a, LivingEntity b) { return fits(p, a, b.position()) && fits(p, b, a.position()); }

    private static boolean refuse(ServerPlayer p, String why) { TimeMoves.say(p, "time.heroesevolved.trade." + why); return false; }

    /** Whether this one can be traded with now, saying why when not. */
    private static boolean ready(ServerPlayer p, LivingEntity t) {
        return t == null ? refuse(p, "nobody") : Signatures.boss(t) ? refuse(p, "boss") : room(p, p, t) || refuse(p, "room");
    }

    public static boolean canUse(AbilityUseContext c) {
        ServerPlayer p = c.player();
        if (p.isPassenger() || !TimeMoves.free(p)) return false;
        Press how = TimeMoves.how(c);
        if (how == Press.SNEAK) return thing(p) != null || refuse(p, "thing");
        if (how == Press.DODGE && swinger(p) != null) return true;
        return ready(p, target(p));
    }
    private static LivingEntity swinger(ServerPlayer p) {
        LivingEntity by = Press.evaded(p);
        return by != null && tradable(p, by) && !Signatures.boss(by) && by.distanceToSqr(p) < TimeGeometry.TRADE_RANGE * TimeGeometry.TRADE_RANGE && room(p, p, by) ? by : null;
    }

    // ---- The press

    /** {@code paid} and {@code cooldown}: what this press is charging, given back if a held trade finds nobody to finish on. */
    public static boolean press(AbilityUseContext c, int paid, ResourceLocation cooldown) {
        ServerPlayer p = c.player();
        Press how = TimeMoves.how(c);
        if (how != Press.TAP && how != Press.AIR || !Press.held(p, TimeMoves.Move.TRADE.key)) return press(p, how);
        LivingEntity t = target(p);
        if (t == null) return false;
        Casts.start(new Choosing(p, t, paid, cooldown));
        return true;
    }
    /** One of the six by name, at once (tests and previews). */
    public static boolean press(ServerPlayer p, Press how) {
        if (how == Press.SNEAK) { Object thing = thing(p); return thing != null && with(p, thing); }
        LivingEntity by = how == Press.DODGE ? swinger(p) : null;
        LivingEntity t = by != null ? by : target(p);
        if (t == null || Signatures.boss(t) || !room(p, p, t)) return false;
        TimeMoves.used(p, by != null ? Press.DODGE : how);
        if (by != null) ownSwing(p, by);
        else if (how == Press.SPRINT) {
            Vec3 way = StyleHits.level(p);
            boolean foe = foe(p, t);
            trade(p, t);
            // It keeps your speed: it arrives running, and into a wall if there is one.
            if (foe) { SpaceTimeSkills.letGo(p.getServer(), t); Casts.hurl(p, t, way.scale(1.25).add(0, .28, 0), TimeMoves.damage(p, 6)); }
        } else if (TimeMoves.has(p, "musical_chairs") && chairs(p, t)) return true;
        else trade(p, t);
        return true;
    }

    /** The key is down on one of them. Let go at once, it is you who trades; kept down, it is whoever they are looking at by then. */
    static final class Choosing extends TimeMoves.Moment {
        final LivingEntity first; final int paid; final ResourceLocation cooldown;
        Choosing(ServerPlayer p, LivingEntity first, int paid, ResourceLocation cooldown) { super(p); this.first = first; this.paid = paid; this.cooldown = cooldown; }
        @Override protected boolean tick() {
            boolean held = Press.held(p, TimeMoves.Move.TRADE.key);
            if (age == Press.HOLD && held) TimeMoves.pose(p, ArmPose.TIME_REACH, 60);
            if (held && age < 80) {
                if (age % 10 == 0) TimeGeometry.showTo(p, com.jayptucker.heroesevolved.styles.Piece.TIME_MARK, first.position(), first.getEyePosition(), first.getBbHeight(), first);
                return first.isAlive();
            }
            if (age <= Press.HOLD) { if (!first.isAlive() || first.level() != p.level() || !room(p, p, first)) back("room"); else finish(first); return false; }
            LivingEntity second = Targeting.livingEntityInSight(p, TimeGeometry.TRADE_RANGE, t -> t != first && tradable(p, t));
            if (!first.isAlive() || first.level() != p.level()) back("nobody");
            else if (second == null) { if (room(p, p, first)) finish(first); else back("room"); }
            else if (Signatures.boss(second)) back("boss");
            else if (!room(p, first, second)) back("room");
            else { TimeMoves.used(p, Press.TAP); between(p, first, second); TimeMoves.pose(p, ArmPose.TIME_SWAP, 14); }
            return false;
        }
        private void finish(LivingEntity t) {
            TimeMoves.used(p, Press.TAP);
            if (!TimeMoves.has(p, "musical_chairs") || !chairs(p, t)) trade(p, t);
        }
        private void back(String why) {
            refuse(p, why);
            if (paid > 0) PlayerEnergyService.restore(p, paid);
            CooldownService.reset(p, cooldown);
            PlayerPowerSyncService.sync(p);
        }
    }

    // ---- Trading

    /** You and {@code t}. */
    private static void trade(ServerPlayer p, LivingEntity t) {
        Vec3 mine = p.position(), theirs = t.position();
        boolean foe = foe(p, t);
        HangingCuts.stand(p, mine);
        TimeGhostPayload.echo(p, mine, p.yBodyRot, 16, 0);
        // The other first, so you land facing them where you stood.
        TimeMoves.put(t, mine, t.getYRot(), t.getXRot());
        float[] face = TimeGeometry.facing(theirs, t);
        TimeMoves.put(p, theirs, face[0], face[1]);
        // In Sylar's second fight the holder's trade pulls a kneeling friend clear: they are on their feet at once.
        FrozenCityFight.tradedPlaces(p, t);
        seam(p, mine, theirs);
        ScreenTintPayload.send(p, 0x50FFFFFF, 4, ScreenTintPayload.Style.FLASH);
        TimeMoves.pose(p, ArmPose.TIME_SWAP, 14);
        arrived(p, t, foe);
    }

    /** Two of them, and you stand where you are. */
    private static void between(ServerPlayer p, LivingEntity a, LivingEntity b) {
        Vec3 one = a.position(), two = b.position();
        boolean af = foe(p, a), bf = foe(p, b);
        TimeMoves.put(a, two, a.getYRot(), a.getXRot());
        TimeMoves.put(b, one, b.getYRot(), b.getXRot());
        seam(p, one, two);
        arrived(p, a, af); arrived(p, b, bf);
    }

    /** A foe arrives a second short, and lost: it has to find you again. */
    private static void arrived(ServerPlayer p, LivingEntity t, boolean foe) {
        if (t instanceof ServerPlayer other) ScreenTintPayload.send(other, 0x50FFFFFF, 4, ScreenTintPayload.Style.FLASH);
        if (!foe) return;
        if (t instanceof Mob mob) { mob.setTarget(null); mob.getNavigation().stop(); }
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, TimeGeometry.TRADE_LOST, 1));
        Seconds.take(p, t);
    }

    private static void seam(ServerPlayer p, Vec3 a, Vec3 b) {
        ServerLevel level = p.serverLevel();
        AbilityEffects.send(level, Kind.TIME_FOLD, a, b, 1);
        AbilityEffects.send(level, Kind.TIME_FOLD, b, a, .8);
        level.playSound(null, b.x, b.y, b.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .9F, 1.15F);
        level.playSound(null, a.x, a.y, a.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .7F, .85F);
    }

    /** Right after a dodge: you are standing where it stood, and it is standing in front of its own swing. */
    private static void ownSwing(ServerPlayer p, LivingEntity by) {
        trade(p, by);
        var swing = by.getAttribute(Attributes.ATTACK_DAMAGE);
        float damage = (float) Math.min(OWN_SWING, Math.max(4, swing == null ? 4 : swing.getValue()));
        Seconds.quietly(() -> StyleHits.hurt(p, by, damage));
        TimeMoves.sound(p, by.position(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG, 1, .9F);
    }

    /** Musical Chairs: everyone near moves round by one, you to where you looked. False when there is nobody but the one looked at. */
    private static boolean chairs(ServerPlayer p, LivingEntity looked) {
        List<LivingEntity> ring = new ArrayList<>(List.of(p, looked));
        Vec3 o = p.position();
        double from = Math.atan2(looked.getZ() - o.z, looked.getX() - o.x);
        p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(CHAIRS), t -> t != looked && tradable(p, t) && !Signatures.boss(t) && t.distanceToSqr(p) <= CHAIRS * CHAIRS)
                .stream().sorted(Comparator.comparingDouble(t -> Math.floorMod((long) (Math.toDegrees(Math.atan2(t.getZ() - o.z, t.getX() - o.x) - from) * 100), 36000L)))
                .limit(CHAIRS_MOST - 2).forEach(ring::add);
        // Whoever wouldn't fit where the next one stood sits it out.
        for (int i = 2; i < ring.size(); ) {
            LivingEntity t = ring.get(i), next = ring.get((i + 1) % ring.size());
            if (fits(p, t, next.position()) && fits(p, ring.get(i - 1), t.position())) i++; else ring.remove(i);
        }
        if (ring.size() < 3 || !fits(p, ring.getLast(), o)) return false;
        List<Vec3> chairs = ring.stream().map(Entity::position).toList();
        List<Boolean> foes = ring.stream().map(t -> t != p && foe(p, t)).toList();
        HangingCuts.stand(p, o);
        TimeGhostPayload.echo(p, o, p.yBodyRot, 16, 0);
        for (int i = ring.size() - 1; i >= 0; i--) {
            LivingEntity t = ring.get(i);
            Vec3 to = chairs.get((i + 1) % ring.size());
            TimeMoves.put(t, to, t.getYRot(), t.getXRot());
            seam(p, chairs.get(i), to);
        }
        for (int i = 1; i < ring.size(); i++) arrived(p, ring.get(i), foes.get(i));
        FrozenCityFight.tradedPlaces(p, looked);
        TimeMoves.pose(p, ArmPose.TIME_SWAP, 14);
        return true;
    }

    // ---- With a thing

    /** What they are looking at that isn't alive: a shot on its way, a boat, a cart, something lit or dropped or falling, or a block that can be moved. */
    private static Object thing(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(TimeGeometry.TRADE_RANGE));
        BlockHitResult block = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        // A shot is small and quick: the one nearest the line of sight, a little way either side of it.
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, p, eye, stop, new AABB(eye, stop).inflate(1.5), e -> thing(p, e), .6F);
        if (hit != null && SpaceTimeService.safe(p, feet(p, hit.getEntity()))) return hit.getEntity();
        if (block.getType() != HitResult.Type.BLOCK) return null;
        BlockPos at = block.getBlockPos();
        BlockState state = level.getBlockState(at);
        if (!state.is(THINGS) || !level.getBlockState(p.blockPosition()).canBeReplaced() || !WorldMutationPolicy.mayAffect(p, level, at) || !WorldMutationPolicy.mayAffect(p, level, p.blockPosition())) return null;
        AABB box = p.getBoundingBox().move(Vec3.atBottomCenterOf(at).subtract(p.position()));
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (!pos.equals(at) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) return null;
        return at;
    }
    private static boolean thing(ServerPlayer p, Entity e) {
        return e.isAlive() && !e.isVehicle() && !e.isPassenger() && (e instanceof Projectile shot && shot.getOwner() != p && !(shot instanceof net.minecraft.world.entity.projectile.FishingHook)
                || e instanceof VehicleEntity || e instanceof PrimedTnt || e instanceof ItemEntity || e instanceof FallingBlockEntity);
    }
    private static Vec3 feet(ServerPlayer p, Entity e) { return e instanceof Projectile ? e.position().subtract(0, p.getBbHeight() * .55, 0) : e.position(); }

    private static boolean with(ServerPlayer p, Object thing) {
        Vec3 mine = p.position();
        ServerLevel level = p.serverLevel();
        TimeMoves.used(p, Press.SNEAK);
        HangingCuts.stand(p, mine);
        TimeGhostPayload.echo(p, mine, p.yBodyRot, 16, 0);
        Vec3 to;
        if (thing instanceof Entity e) {
            to = feet(p, e);
            // A shot goes on the way it was going, from where you were.
            e.teleportTo(mine.x, mine.y + (e instanceof Projectile ? p.getBbHeight() * .55 : 0), mine.z);
            e.hurtMarked = true;
            TimeMoves.put(p, to, p.getYRot(), p.getXRot());
        } else {
            BlockPos from = (BlockPos) thing, here = p.blockPosition();
            to = Vec3.atBottomCenterOf(from);
            BlockState state = level.getBlockState(from);
            if (!WorldMutationPolicy.canEdit(p, level, from)) return false;
            BlockEntity kept = level.getBlockEntity(from);
            CompoundTag tag = kept == null ? null : kept.saveWithoutMetadata(level.registryAccess());
            // Whatever is in it goes with it, not onto the floor.
            level.removeBlockEntity(from);
            level.setBlock(from, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            TimeMoves.put(p, to, p.getYRot(), p.getXRot());
            level.setBlock(here, state, 3);
            BlockEntity there = level.getBlockEntity(here);
            if (tag != null && there != null) { there.loadWithComponents(tag, level.registryAccess()); there.setChanged(); }
        }
        seam(p, mine, to);
        TimeMoves.pose(p, ArmPose.TIME_SWAP, 14);
        return true;
    }

    // ---- Take My Place

    /** A friend about to be hit within 24 blocks is somewhere else, and you are there instead, a second ahead of it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingIncomingDamageEvent event) {
        LivingEntity friend = event.getEntity();
        if (friend.level().isClientSide() || event.getAmount() <= 0 || !(event.getSource().getEntity() instanceof LivingEntity by) || by == friend) return;
        for (ServerPlayer p : TimeNodes.holders("take_my_place")) {
            if (p == friend || p == by || !p.isAlive() || p.level() != friend.level() || !Allies.allied(p, friend) || Allies.allied(p, by) || friend.distanceToSqr(p) > MY_PLACE * MY_PLACE) continue;
            long now = p.getServer().overworld().getGameTime();
            if (now < STOOD_IN.getOrDefault(p.getUUID(), -1000L) || !TimeMoves.free(p) || p.isPassenger() || !tradable(p, friend) || !room(p, p, friend)) continue;
            STOOD_IN.put(p.getUUID(), now + MY_PLACE_AGAIN);
            event.setCanceled(true);
            trade(p, friend);
            float[] face = TimeGeometry.facing(p.position(), by);
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), face[0], face[1]);
            Seconds.take(p, by, true);
            TimeMoves.say(p, "time.heroesevolved.took_place", friend.getDisplayName());
            return;
        }
    }

    static void forget(ServerPlayer p) { STOOD_IN.remove(p.getUUID()); }
    static void clear() { STOOD_IN.clear(); }
}
