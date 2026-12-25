package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.Airborne;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.network.FieldsPayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
 *   on a block ({@link #keepsOff}, asked by {@code ServerLevel.mayInteract}), no water or lava.</li>
 *   <li><b>Only True Blue breaks it</b> ({@link #met}, {@link #burn}, asked by {@code combo/TrueBlue}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Fields {
    /** How far off anybody is told of one. */
    private static final double TOLD_WITHIN = 420;
    private static final List<ForceField> ALL = new ArrayList<>();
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
    /** Whether water or lava may not run from {@code from} to {@code to}. */
    public static boolean dams(Level level, BlockPos from, BlockPos to) { return !ALL.isEmpty() && !level.isClientSide && parts(level, Vec3.atCenterOf(from), Vec3.atCenterOf(to)); }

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

    /** Shots are stopped by any of them; monsters, animals, carts and blocks that fall, by the ones that stop bodies. */
    private static void things(ForceField f) {
        AABB round = f.shape().box().inflate(3);
        List<? extends Entity> near = f.stopsBodies() ? f.level.getEntities((Entity) null, round, Fields::stopped)
                : f.level.players().stream().anyMatch(p -> f.shape().off(p.position()) < 64) ? f.level.getEntitiesOfClass(Projectile.class, round) : List.of();
        for (Entity e : near) {
            Vec3 at = e.position(), was = new Vec3(e.xo, e.yo, e.zo);
            boolean inside = f.shape().holds(at);
            if (e instanceof Projectile shot) {
                // (A shot is stopped going either way. One that has only just left a hand has no "before".)
                if (e.tickCount > 1 && f.shape().holds(was) != inside) shot(f, shot, was);
                continue;
            }
            UUID id = e.getUUID();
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
        if (f.level.getGameTime() % 200 == 0) f.outside.keySet().removeIf(id -> f.level.getEntity(id) == null);
    }
    private static boolean stopped(Entity e) {
        // (Nobody who means no harm: a villager who steps out for a walk has to get home again, and Peter comes and goes with you.)
        if (e instanceof Player || e instanceof StoryActorEntity || e instanceof CompanionEntity || e instanceof AbstractVillager) return false;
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
        Vec3 at = d < 0 ? was : was.add(way.scale(Math.max(0, d - .1) / Math.max(long_, 1e-6)));
        f.rings(at, .6F);
        if (!(shot instanceof AbstractArrow)) { shot.discard(); return; }
        shot.setPos(at);
        shot.setDeltaMovement(way.normalize().scale(-.12).add(0, -.05, 0));
        shot.hurtMarked = true;
    }

    // ------------------------------------------------------------------
    // Harm, hands and blasts
    // ------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (ALL.isEmpty() || event.getEntity().level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        LivingEntity who = event.getEntity();
        Level level = who.level();
        Vec3 at = who.position(), from = event.getSource().getSourcePosition();
        Entity by = event.getSource().getEntity(), what = event.getSource().getDirectEntity();
        if (from != null && parts(level, from, at) || what != null && what.level() == level && parts(level, what.position(), at) || by != null && by.level() == level && parts(level, by.position(), at))
            event.setCanceled(true);
    }

    /** What a blast would do on the other side of a wall, it doesn't. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blast(ExplosionEvent.Detonate event) {
        if (ALL.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        Vec3 from = event.getExplosion().center();
        for (ForceField f : ALL) {
            if (f.level != level || !f.shut()) continue;
            boolean inside = f.shape().holds(from);
            boolean met = event.getAffectedBlocks().removeIf(at -> f.shape().holds(Vec3.atCenterOf(at)) != inside);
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
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { ALL.clear(); TOLD.clear(); SPOKEN.clear(); StoryField.stopped(); GeneratorField.stopped(); }
}
