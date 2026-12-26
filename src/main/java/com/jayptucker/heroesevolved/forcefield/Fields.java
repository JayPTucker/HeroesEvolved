package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Airborne;
import com.jayptucker.heroesevolved.client.ClientFields;
import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.mixin.ArrowAccess;
import com.jayptucker.heroesevolved.network.FieldsPayload;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Force fields: walls nothing goes through, whoever or whatever it is. The one place that is asked about them.
 *
 * <p>{@link StoryField}s stand round the two places of Chapter One that take Aurora and Sunborn; {@link GeneratorField}s are
 * people's own (docs/force-field.md). For either:</p>
 * <ul>
 *   <li><b>Nobody gets in it may not let in.</b> Where a body is, is what counts, not how it got there: walking, flying,
 *   blinking, phasing, a pearl, a breach. They are put back where they last stood outside. Their own game stops them at
 *   it first ({@code client/ClientFields}), so they only ever feel a wall.</li>
 *   <li><b>Whoever is inside can leave</b>, always, and whoever was inside when it shut may stay.</li>
 *   <li><b>Nothing crosses it</b> either way while it is shut: no shot, blow, blast or power's harm ({@link #parts}), no hand
 *   on a block ({@link #keepsOff}, asked by {@code ServerLevel.mayInteract}), no water or lava, nothing that lies about.</li>
 *   <li><b>Nor what doesn't say where it comes from.</b> The server notes whose turn it is ({@link Act}), and whoever takes theirs
 *   outside finds nobody inside ({@link #within}), harms and changes nothing there ({@link #across}, {@link #refuses}), and
 *   brings nothing in ({@link #appears}): another mod's spell, magnet or drill as well as our own.</li>
 *   <li><b>Only True Blue breaks it</b> ({@link #met}, {@link #burn}, asked by {@code combo/TrueBlue}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Fields {
    /** How far off anybody is told of one. */
    private static final double TOLD_WITHIN = 420;
    /** (Read from other threads too: some mods do their harm from one of their own.) */
    static final List<ForceField> ALL = new CopyOnWriteArrayList<>();
    private static final Map<UUID, List<FieldsPayload.Field>> TOLD = new HashMap<>();
    /** When each person was last told what they have come up against. */
    private static final Map<UUID, Integer> SPOKEN = new HashMap<>();

    private Fields() {}

    static void add(ForceField field) { if (!ALL.contains(field)) ALL.add(field); }
    static void remove(ForceField field) { ALL.remove(field); }
    public static List<ForceField> all() { return List.copyOf(ALL); }

    // ------------------------------------------------------------------
    // The questions
    // ------------------------------------------------------------------

    /** Whether a shut field stands between {@code a} and {@code b}: one of them inside it and the other not. */
    public static boolean parts(@Nullable Level level, Vec3 a, Vec3 b) {
        if (ALL.isEmpty() || level == null) return false;
        for (int i = 0; i < ALL.size(); i++) { ForceField f = ALL.get(i); if (f.level == level && f.shut() && f.shape().holds(a) != f.shape().holds(b)) return true; }
        return false;
    }
    /** The shut field that keeps {@code p}'s hands off {@code at}, or null: it stands between them and isn't one they walk through. */
    public static @Nullable ForceField between(Player p, Vec3 at) {
        if (ALL.isEmpty()) return null;
        for (ForceField f : ALL) if (f.level == p.level() && f.shut() && f.shape().holds(p.position()) != f.shape().holds(at) && !p.isCreative() && !f.passes(p)) return f;
        return null;
    }
    /** Whether nobody but its own people may touch the block at {@code at}: past a wall, or the generator that holds one up. */
    public static boolean keepsOff(Player p, BlockPos at) {
        if (ALL.isEmpty() || p.isCreative()) return false;
        if (between(p, Vec3.atCenterOf(at)) != null) return true;
        for (ForceField f : ALL) if (f instanceof GeneratorField g && g.level == p.level() && g.standing() && g.at().equals(at) && !g.owns(p)) return true;
        return false;
    }
    /** Whether a shut wall stands round {@code at} in {@code level} that {@code p}, who is somewhere else altogether, may not walk in through. */
    public static boolean bars(Player p, Level level, Vec3 at) {
        if (ALL.isEmpty() || p.isCreative()) return false;
        for (ForceField f : ALL) if (f.level == level && f.shut() && f.shape().holds(at) && !f.passes(p)) return true;
        return false;
    }
    /** Whether water or lava may not run from {@code from} to {@code to}. */
    public static boolean dams(Level level, BlockPos from, BlockPos to) { return !ALL.isEmpty() && !level.isClientSide && parts(level, Vec3.atCenterOf(from), Vec3.atCenterOf(to)); }

    /** Whether any wall stands in {@code level}, so that whose turn it is matters there ({@link Act}). */
    static boolean any(ServerLevel level) {
        for (int i = 0; i < ALL.size(); i++) if (ALL.get(i).level == level && ALL.get(i).standing()) return true;
        return false;
    }

    /**
     * Whether what is happening now to {@code what} at {@code at} is done from the other side of a wall, whatever it says of itself.
     *
     * @param story whether the story's walls count too. They don't for what the story itself may be doing to its own: a scene is
     *              often set going by somebody who stands outside.
     */
    public static boolean across(Level level, Vec3 at, @Nullable Entity what, boolean story) {
        if (ALL.isEmpty()) return false;
        for (Act act = Act.now(); act != null; act = act.outer) {
            if (act.level != level || what != null && act.who == what) continue;
            for (int i = 0; i < ALL.size(); i++) {
                ForceField f = ALL.get(i);
                if (f.level == level && f.shut() && (story || f instanceof GeneratorField) && f.shape().holds(at) != f.inside(act)) return true;
            }
        }
        return false;
    }
    /** Whether {@code now}, the turn being taken, reaches into {@code f} from outside, and isn't somebody's who may walk in. */
    static boolean reachesInto(ForceField f, @Nullable Act now) {
        for (Act act = now; act != null; act = act.outer)
            if (act.level == f.level && !f.inside(act) && !(act.who instanceof Player p && (p.isCreative() || f.passes(p)))) return true;
        return false;
    }

    /** Whether {@code machinery} of another mod's meets {@code who} as it sweeps about: not from the other side of somebody's wall. */
    public static boolean sweeps(Entity machinery, Entity who) {
        if (Act.own(machinery.level())) return !ClientFields.parts(machinery.level(), machinery.position(), who.position());
        if (ALL.isEmpty() || !(machinery.level() instanceof ServerLevel level)) return true;
        boolean[] across = {false};
        Act.by(machinery, () -> across[0] = across(level, who.position(), who, !(who instanceof Player)));
        return !across[0];
    }

    /**
     * What somebody looking for {@code wanted} in {@code area} can find: nobody on the other side of a wall. Nearly everything that
     * harms, pushes, pulls or enchants asks the level who is near first, so this is where most of it ends.
     */
    public static <T extends Entity> Predicate<? super T> within(Level level, AABB area, Predicate<? super T> wanted) {
        if (Act.own(level)) return ClientFields.within(level, wanted);
        if (ALL.isEmpty()) return wanted;
        Act now = Act.now();
        if (now == null) {
            Predicate<? super T> found = wanted;
            for (ForceField f : ALL) if (f instanceof GeneratorField && f.level == level && f.shut() && f.shape().touches(area) && Act.looks(f)) found = notIn(f, found);
            return found;
        }
        for (Act act = now; act != null; act = act.outer) for (int i = 0; i < ALL.size(); i++) {
            ForceField f = ALL.get(i);
            if (act.level != level || f.level != level || !f.shut() || !f.shape().touches(area) || f.inside(act) && f.shape().holds(area)) continue;
            return e -> wanted.test(e) && !across(level, e.position(), e, !(e instanceof Player) && !ours(e));
        }
        return wanted;
    }
    private static <T extends Entity> Predicate<? super T> notIn(ForceField f, Predicate<? super T> wanted) { return e -> !f.shape().holds(e.position()) && wanted.test(e); }
    private static boolean ours(Entity e) { return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals(HeroesEvolved.MOD_ID); }

    /**
     * Whether the block at {@code at} may not become {@code next}: it is a generator that holds a wall up, which only its own
     * people's hands take away, or it is inside somebody's wall and whoever's turn it is, is not. (A wire, a door or a lamp that
     * only changes its state may, or no signal would get in; and a machine may set a plain block down where there is none: a sail
     * folding up shouldn't lose what was on the other side.)
     */
    public static boolean refuses(Level level, BlockPos at, BlockState next) {
        if (ALL.isEmpty() || !(level instanceof ServerLevel)) return false;
        Vec3 middle = null;
        for (int i = 0; i < ALL.size(); i++) {
            ForceField f = ALL.get(i);
            if (f.level != level || !(f instanceof GeneratorField g) || !f.standing()) continue;
            if (g.at().equals(at)) {
                if (next.is(ModBlocks.FORCE_FIELD_GENERATOR.get())) continue;
                Act now = Act.now();
                return !(now != null && now.who instanceof Player p && (p.isCreative() || g.owns(p)));
            }
            if (!f.shut()) continue;
            if (middle == null) middle = Vec3.atCenterOf(at);
            if (!f.shape().holds(middle)) continue;
            Act now = Act.now();
            if (!reachesInto(f, now) && !Act.setGoing(f)) continue;
            BlockState old = level.getBlockState(at);
            if (old.is(next.getBlock())) return false;
            if (now == null || !now.machine || !old.canBeReplaced() || next.is(BlockTags.FIRE) || !next.getFluidState().isEmpty()) return true;
        }
        return false;
    }
    /** {@link #refuses}, asked when it is really about to change. */
    public static boolean stays(LevelChunk chunk, BlockPos at, BlockState next) {
        if (ALL.isEmpty() || !(chunk.getLevel() instanceof ServerLevel level)) return false;
        if (next.isAir() && !chunk.getBlockState(at).canBeReplaced()) Act.digs();
        return refuses(level, at, next);
    }
    /**
     * The same for what is written straight into a section of {@code chunk}, {@code x y z} in the section whose lowest layer is
     * {@code bottom}: another bomb's way of digging. (Neither may it dig in a dungeon's sealed ground.)
     */
    public static boolean stays(LevelChunk chunk, int bottom, int x, int y, int z, BlockState next) {
        if (ALL.isEmpty() && Sealed.none()) return false;
        BlockPos at = chunk.getPos().getBlockAt(x, bottom + y, z);
        return refuses(chunk.getLevel(), at, next) || Sealed.refuses(chunk.getLevel(), at, next);
    }
    /** Whether {@code act} is taken from behind some shut wall. */
    static boolean sheltered(Act act) {
        for (ForceField f : ALL) if (f.level == act.level && f.shut() && f.inside(act)) return true;
        return false;
    }
    /** Whether the block at {@code at} is as hard as bedrock to whoever's turn it is, so that a drill turns on it and gets nothing. */
    public static boolean hard(BlockGetter level, BlockPos at, BlockState state) {
        return !ALL.isEmpty() && level instanceof ServerLevel world && !state.isAir() && refuses(world, at, Blocks.AIR.defaultBlockState());
    }
    /** Whether nobody gets what the block at {@code at} would drop: whoever is breaking it can't. */
    public static boolean yieldsNothing(Level level, BlockPos at, BlockState state) { return hard(level, at, state) && Act.now() != null; }

    /** The generator's field of level {@code least} or higher that {@code at} is inside, or null. */
    private static @Nullable GeneratorField in(ServerLevel level, Vec3 at, int least) {
        for (ForceField f : ALL) if (f instanceof GeneratorField g && f.level == level && f.shut() && g.skins() >= least && f.shape().holds(at)) return g;
        return null;
    }
    /** Whether somebody at {@code at} is as well off by night as under a town's lamps ({@code nights/Nights}). */
    public static boolean shelters(ServerLevel level, BlockPos at) { return !ALL.isEmpty() && in(level, Vec3.atCenterOf(at), FieldGeometry.QUIET) != null; }

    /** {@code p} was put at {@code at} by something that may (a scene, the console): if that is inside one, they belong there. */
    public static void rightly(ServerPlayer p, Vec3 at) {
        for (ForceField f : ALL) if (f.level == p.level() && f.shape().holds(at)) { f.in.add(p.getUUID()); f.outside.remove(p.getUUID()); }
    }

    // ------------------------------------------------------------------
    // The beam
    // ------------------------------------------------------------------

    /** Where True Blue meets a wall, {@code reach} blocks from their hands. */
    public record Met(ForceField field, double reach) {}

    /** The first field in {@code run}'s way within {@code range}, or null. */
    public static @Nullable Met met(TrueBlue.Run run, double range) {
        Met first = null;
        for (int i = 0; i < ALL.size(); i++) {
            ForceField f = ALL.get(i);
            if (f.level != run.aurora.level() || !f.stops(run)) continue;
            double d = f.front().meets(run.from(), run.way(), first == null ? range : first.reach);
            if (d >= 0) first = new Met(f, d);
        }
        return first;
    }
    /** One tick of the beam on it. */
    public static void burn(TrueBlue.Run run, Met met) { met.field.burn(run, run.from().add(run.way().scale(met.reach))); }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    /** (Before {@code TrueBlue}'s own tick, so that the beam meets a wall that is up to date.) */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Act.over();
        StoryField.tick(server);
        GeneratorField.tick(server);
        for (ForceField f : all()) {
            f.tick();
            if (!f.standing()) continue;
            people(f);
            if (f.shut()) things(f);
        }
        tell(server);
    }

    /** Whoever has come through a wall that isn't theirs is put back. */
    private static void people(ForceField f) {
        for (ServerPlayer p : f.level.players()) {
            UUID id = p.getUUID();
            Vec3 at = p.position();
            double off = f.shape().off(at);
            if (off > 48) { f.in.remove(id); f.outside.remove(id); continue; }
            if (!p.isAlive()) { f.in.remove(id); f.outside.remove(id); continue; }
            // (Nor does a scene the console shows somebody count as walking in; nor whoever may fly through anything.)
            boolean free = p.isSpectator() || p.isCreative() || Cutscenes.showing(p);
            if (off >= 0) {
                f.in.remove(id);
                f.outside.put(id, at);
                if (off < 1.1 && !free && f.shut() && !f.passes(p)) {
                    speak(f, p);
                    // (Standing on top of one isn't flying.)
                    if (!p.onGround() || p.getY() > f.shape().centre().y) Airborne.moved(p);
                }
                continue;
            }
            // (Whoever logs in or comes back to life somewhere inside was there already.)
            if (free || !f.shut() || f.in.contains(id) || f.passes(p) || !f.outside.containsKey(id) && p.tickCount < 40) { f.in.add(id); f.outside.remove(id); continue; }
            Vec3 to = f.outside.get(id);
            if (to == null) to = f.doorstep(p);
            back(f.level, p, to);
            f.outside.put(id, to);
            f.rings(f.shape().surface(at, 0), .5F);
            speak(f, p);
        }
    }
    private static void back(ServerLevel level, ServerPlayer p, Vec3 to) {
        p.stopRiding();
        p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
        p.setPos(to);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.resetFallDistance();
    }
    private static void speak(ForceField f, ServerPlayer p) {
        int now = p.server.getTickCount();
        Integer last = SPOKEN.get(p.getUUID());
        if (last != null && now - last < 60 && now >= last) return;
        SPOKEN.put(p.getUUID(), now);
        f.told(p);
    }

    /** Shots and what lies about are stopped by any of them; monsters, animals, carts and blocks that fall, by the ones that stop bodies. */
    private static void things(ForceField f) {
        AABB round = f.shape().box().inflate(3);
        List<? extends Entity> near = f.stopsBodies() ? f.level.getEntities((Entity) null, round, e -> !(e instanceof Player) && !harmless(e))
                : f.level.players().stream().anyMatch(p -> f.shape().off(p.position()) < 64) ? f.level.getEntities((Entity) null, round, e -> e instanceof Projectile || lies(e)) : List.of();
        for (Entity e : near) {
            Vec3 at = e.position(), was = new Vec3(e.xo, e.yo, e.zo);
            boolean inside = f.shape().holds(at);
            if (e instanceof Projectile shot) {
                // (A shot is stopped going either way. One that hasn't flown yet has no "before".)
                if (e.tickCount > 0 && f.shape().holds(was) != inside) shot(f, shot, was);
                continue;
            }
            UUID id = e.getUUID();
            if (lies(e)) {
                Vec3 back = inside ? f.outside.get(id) : f.lying.get(id);
                if (back == null) { (inside ? f.lying : f.outside).put(id, at); continue; }
                e.teleportTo(back.x, back.y, back.z);
                e.setDeltaMovement(Vec3.ZERO);
                e.hurtMarked = true;
                continue;
            }
            if (!stopped(e)) {
                // (Nothing here can move another mod's machinery. It is only remembered that it came in.)
                if (!inside) { f.in.remove(id); f.foreign.add(id); } else if (e.tickCount < 5 && !f.foreign.contains(id)) f.in.add(id); else if (!f.in.contains(id)) f.foreign.add(id);
                continue;
            }
            if (!inside) { f.in.remove(id); f.outside.put(id, at); continue; }
            if (f.in.contains(id) || e.tickCount < 5 && !f.outside.containsKey(id) || carried(f, e)) { f.in.add(id); f.outside.remove(id); continue; }
            Vec3 to = f.outside.getOrDefault(id, f.shape().surface(at, .6));
            if (e.getVehicle() == null) e.teleportTo(to.x, to.y, to.z); else e.stopRiding();
            Vec3 out = f.shape().out(to), v = e.getDeltaMovement();
            double into = Math.min(0, v.dot(out));
            e.setDeltaMovement(v.subtract(out.scale(into * 1.2)));
            e.hurtMarked = true;
            if ((e.tickCount + e.getId()) % 24 == 0) f.rings(f.shape().surface(to, 0), .3F);
        }
        if (f.level.getGameTime() % 200 == 0) for (var known : List.of(f.outside.keySet(), f.lying.keySet(), f.foreign)) known.removeIf(id -> f.level.getEntity(id) == null);
    }
    /** What lies about, and stays on the side it is on: nobody's magnet draws it through, nor does a throw. */
    private static boolean lies(Entity e) { return e instanceof ItemEntity || e instanceof ExperienceOrb; }
    /** Nobody who means no harm: a villager who steps out for a walk has to get home again, and Peter comes and goes with you. */
    private static boolean harmless(Entity e) { return e instanceof StoryActorEntity || e instanceof CompanionEntity || e instanceof AbstractVillager; }
    private static boolean stopped(Entity e) {
        return e instanceof LivingEntity || e instanceof Projectile || e instanceof PrimedTnt || e instanceof FallingBlockEntity || e instanceof VehicleEntity;
    }
    /** Whether it comes in with somebody who may: ridden, riding, or on a lead. */
    private static boolean carried(ForceField f, Entity e) {
        if (f.passes(e)) return true;
        for (Entity on : e.getRootVehicle().getSelfAndPassengers().toList()) if (on instanceof Player && f.passes(on)) return true;
        return e instanceof net.minecraft.world.entity.Leashable tied && tied.getLeashHolder() instanceof Player holder && f.passes(holder);
    }
    private static void shot(ForceField f, Projectile shot, Vec3 was) {
        Vec3 way = shot.position().subtract(was);
        double long_ = way.length(), d = long_ < 1e-6 ? 0 : f.shape().meets(was, way.scale(1 / long_), long_);
        stop(f, shot, way, d < 0 ? was : was.add(way.scale(Math.max(0, d - .1) / Math.max(long_, 1e-6))));
    }
    private static void stop(ForceField f, Projectile shot, Vec3 way, Vec3 at) {
        f.rings(at, .6F);
        if (!(shot instanceof AbstractArrow)) { shot.discard(); return; }
        shot.setPos(at);
        shot.setDeltaMovement(way.normalize().scale(-.12).add(0, -.05, 0));
        shot.hurtMarked = true;
    }

    /**
     * A fast shot covers a wall and what is behind it in the one tick, and has done its harm before {@link #things} sees it. So
     * where it is about to go is asked before it goes, unless it hits something on this side first.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void flies(EntityTickEvent.Pre event) {
        if (ALL.isEmpty() || !(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level) || shot instanceof ArrowAccess arrow && arrow.heroes$inGround()) return;
        Vec3 at = shot.position(), way = shot.getDeltaMovement();
        double long_ = way.length();
        if (long_ < .05) return;
        way = way.scale(1 / long_);
        ForceField first = null;
        double d = long_ + .3;
        for (int i = 0; i < ALL.size(); i++) {
            ForceField f = ALL.get(i);
            if (f.level != level || !f.shut()) continue;
            double met = f.shape().meets(at, way, d);
            if (met >= 0) { first = f; d = met; }
        }
        if (first == null) return;
        Vec3 wall = at.add(way.scale(Math.max(0, d - .1)));
        if (level.clip(new ClipContext(at, wall, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot)).getType() != HitResult.Type.MISS) return;
        Entity owner = shot.getOwner();
        if (ProjectileUtil.getEntityHitResult(level, shot, at, wall, shot.getBoundingBox().expandTowards(wall.subtract(at)).inflate(1), e -> e != owner && e.isPickable() && !e.isSpectator() && !parts(level, at, e.position())) != null) return;
        stop(first, shot, way, wall);
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // Harm, hands and blasts
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingIncomingDamageEvent event) { if (spares(event.getEntity(), event.getSource())) event.setCanceled(true); }
    /** (What isn't alive has no event of its own to be hurt by: something lying on the ground, a cart, a picture.) */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(EntityInvulnerabilityCheckEvent event) { if (!(event.getEntity() instanceof LivingEntity) && spares(event.getEntity(), event.getSource())) event.setInvulnerable(true); }
    /** Whether a wall stands between {@code who} and what would hurt them. */
    private static boolean spares(Entity who, DamageSource source) {
        Level level = who.level();
        if (ALL.isEmpty() || level.isClientSide) return false;
        Vec3 at = who.position(), from = source.getSourcePosition();
        if (across(level, at, who, !(who instanceof Player) && !BossGear.unstoppable(source))) return true;
        Entity by = source.getEntity(), what = source.getDirectEntity();
        if (from == null && by == null && what == null && setGoing(level, at)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return from != null && parts(level, from, at) || what != null && what.level() == level && parts(level, what.position(), at) || by != null && by.level() == level && parts(level, by.position(), at);
    }

    /** Whether what is done at {@code at}, behind somebody's wall, in nobody's turn and in nobody's name, was set going outside it. */
    private static boolean setGoing(Level level, Vec3 at) {
        for (ForceField f : ALL) if (f instanceof GeneratorField && f.level == level && f.shut() && f.shape().holds(at) && Act.setGoing(f)) return true;
        return false;
    }

    /** Nor does an effect that does somebody no good, with or without a name to it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void affects(MobEffectEvent.Applicable event) {
        LivingEntity who = event.getEntity();
        Level level = who.level();
        if (ALL.isEmpty() || level.isClientSide || event.getEffectInstance().getEffect().value().isBeneficial()) return;
        Entity by = event.getEffectSource();
        if (across(level, who.position(), who, !(who instanceof Player)) || (by == null ? setGoing(level, who.position()) : by != who && by.level() == level && parts(level, by.position(), who.position()))) event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    /** Nothing is called up inside by somebody outside; and what lies about is known by the side it first lay on. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void appears(EntityJoinLevelEvent event) {
        Entity e = event.getEntity();
        if (ALL.isEmpty() || !(event.getLevel() instanceof ServerLevel level) || e instanceof Player || harmless(e)) return;
        Vec3 at = e.position();
        for (int i = 0; i < ALL.size(); i++) {
            ForceField f = ALL.get(i);
            if (f.level != level || !f.shut()) continue;
            boolean inside = f.shape().holds(at);
            if (lies(e)) {
                if (f.shape().off(at) < 3) (inside ? f.lying : f.outside).put(e.getUUID(), at);
                continue;
            }
            if (!inside) {
                // (Known from the first as one from outside, or one that comes in at once would pass for one that was always there.)
                if (f.shape().off(at) < 32) { if (stopped(e)) f.outside.put(e.getUUID(), at); else f.foreign.add(e.getUUID()); }
                continue;
            }
            if (event.loadedFromDisk() || f instanceof StoryField && ours(e) || f.passes(e)) continue;
            Entity by = e instanceof TraceableEntity made ? made.getOwner() : null;
            if (reachesInto(f, Act.now()) || (by == null ? Act.setGoing(f) : by.level() == level && !f.shape().holds(by.position()) && !f.passes(by))) { event.setCanceled(true); return; }
        }
    }
    /** Nobody picks up what lies on the other side, wherever it has been drawn to since. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void picks(ItemEntityPickupEvent.Pre event) { if (outOfReach(event.getPlayer(), event.getItemEntity())) event.setCanPickup(TriState.FALSE); }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void picks(PlayerXpEvent.PickupXp event) { if (outOfReach(event.getEntity(), event.getOrb())) event.setCanceled(true); }
    private static boolean outOfReach(Player p, Entity lying) {
        if (ALL.isEmpty() || p.level().isClientSide) return false;
        for (ForceField f : ALL) if (f.level == p.level() && f.shut() && (f.lying.containsKey(lying.getUUID()) || f.shape().holds(lying.position())) != f.shape().holds(p.position())) return true;
        return false;
    }

    /** What a blast would do on the other side of a wall, it doesn't. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blast(ExplosionEvent.Detonate event) {
        if (ALL.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        Vec3 from = event.getExplosion().center();
        for (ForceField f : ALL) {
            if (f.level != level || !f.shut()) continue;
            boolean inside = f.shape().holds(from);
            boolean met = event.getAffectedBlocks().removeIf(at -> f.shape().holds(Vec3.atCenterOf(at)) != inside || refuses(level, at, Blocks.AIR.defaultBlockState()));
            met |= event.getAffectedEntities().removeIf(e -> f.shape().holds(e.position()) != inside);
            if (met) f.rings(f.shape().surface(from, 0), 1);
        }
        // (And nothing blows up what holds one up.)
        event.getAffectedBlocks().removeIf(at -> ALL.stream().anyMatch(f -> f instanceof GeneratorField g && g.level == level && g.standing() && g.at().equals(at)));
    }

    /** (Whatever breaks a block for somebody asks this first: a pick, and every power that asks {@code WorldMutationPolicy}.) */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void broken(BlockEvent.BreakEvent event) {
        if (!ALL.isEmpty() && keepsOff(event.getPlayer(), event.getPos())) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!ALL.isEmpty() && event.getEntity() instanceof ServerPlayer p && between(p, Vec3.atCenterOf(event.getPos())) != null) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hit(AttackEntityEvent event) { if (reaches(event.getEntity(), event.getTarget())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void used(PlayerInteractEvent.EntityInteract event) { if (reaches(event.getEntity(), event.getTarget())) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void usedAt(PlayerInteractEvent.EntityInteractSpecific event) { if (reaches(event.getEntity(), event.getTarget())) event.setCanceled(true); }
    private static boolean reaches(Player p, Entity target) {
        if (ALL.isEmpty() || !(p instanceof ServerPlayer who)) return false;
        ForceField f = between(who, target.position());
        if (f == null) return false;
        f.rings(f.shape().surface(who.getEyePosition(), 0), .3F);
        speak(f, who);
        return true;
    }

    /** Nothing that comes out of the dark by itself comes out inside a good one. */
    @SubscribeEvent
    public static void spawns(MobSpawnEvent.PositionCheck event) {
        if (ALL.isEmpty() || !(event.getEntity() instanceof Enemy)) return;
        MobSpawnType how = event.getSpawnType();
        if (how != MobSpawnType.NATURAL && how != MobSpawnType.CHUNK_GENERATION && how != MobSpawnType.PATROL && how != MobSpawnType.REINFORCEMENT) return;
        if (in(event.getLevel().getLevel(), new Vec3(event.getX(), event.getY(), event.getZ()), FieldGeometry.CLEAR) != null) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    // ------------------------------------------------------------------
    // What everybody's game is told
    // ------------------------------------------------------------------

    private static void tell(MinecraftServer server) {
        if (ALL.isEmpty() && TOLD.isEmpty()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            List<FieldsPayload.Field> now = new ArrayList<>();
            for (ForceField f : ALL) if (f.level == p.level() && f.seen() && f.shape().off(p.position()) < TOLD_WITHIN) now.add(f.view(p));
            if (now.equals(TOLD.getOrDefault(p.getUUID(), List.of()))) continue;
            if (now.isEmpty()) TOLD.remove(p.getUUID()); else TOLD.put(p.getUUID(), now);
            PacketDistributor.sendToPlayer(p, new FieldsPayload(List.copyOf(now)));
        }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { TOLD.remove(event.getEntity().getUUID()); }
    /** (A client keeps nothing of a world it has left.) */
    @SubscribeEvent public static void crossed(PlayerEvent.PlayerChangedDimensionEvent event) { TOLD.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ALL.clear(); Act.stopped(); TOLD.clear(); SPOKEN.clear(); StoryField.stopped(); GeneratorField.stopped(); }
}
