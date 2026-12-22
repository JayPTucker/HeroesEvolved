package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ShadeUnderPayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Under the ground of your own shadow: a player who has gone down into it lies on the surface of whatever is there, a fifth
 * of a block thick, unseen but for the shadow itself. This is the state, on both sides; {@link GoUnder} is the move that
 * puts a Shade in it and takes them out, and {@code client/ClientShade} moves their own body and draws the view from
 * beneath. A friend taken along is in it too, riding in the Shade's shadow.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Under {
    /** DROP: folding down. WAY: on the way to {@link State#to}. FLAT: crawling where they like. RIDE: in somebody's shadow. RISE: coming up. */
    public enum Mode { UP, DROP, WAY, FLAT, RIDE, RISE }
    private static final Mode[] MODES = Mode.values();
    public static Mode mode(int id) { return id >= 0 && id < MODES.length ? MODES[id] : Mode.UP; }

    public static final class State {
        public final int body;
        public Mode mode = Mode.DROP;
        public Direction face = Direction.UP;
        /** The entity whose shadow they ride in, or -1. */
        public int ride = -1;
        public int power = 1, ticks;
        public Vec3 from, to;
        /** Game time it began, and when this mode did. */
        public long since, modeAt;
        // The server's own.
        ServerPlayer p;
        Entity host;
        /** Taken along by a Shade, who brings them up again. */
        boolean taken;
        double breath;
        Vec3 entered, last;
        /** How fast it has been going lately: nobody sees a shadow in the dark that keeps still. */
        public double speed;
        State(int body) { this.body = body; }
    }

    private static final Map<UUID, State> SERVER = new HashMap<>();
    private static final Map<Integer, State> CLIENT = new ConcurrentHashMap<>();

    private Under() {}

    // ---- Asked by both sides

    /** The state of {@code e}, if it is down there. */
    public static @Nullable State of(Entity e) {
        if (!(e instanceof Player)) return null;
        if (e.level().isClientSide) return CLIENT.isEmpty() ? null : CLIENT.get(e.getId());
        State s = SERVER.isEmpty() ? null : SERVER.get(e.getUUID());
        return s != null && s.p == e ? s : null;
    }
    public static boolean is(Entity e) { return of(e) != null; }
    /** Lying down altogether: not while it drops into the ground or comes up out of it. */
    public static boolean lying(Entity e) { State s = of(e); return s != null && s.mode != Mode.DROP && s.mode != Mode.RISE; }
    static @Nullable Entity host(ServerPlayer p) { State s = of(p); return s == null ? null : s.host; }
    static boolean carried(ServerPlayer p) { State s = of(p); return s != null && s.taken; }

    public static void accept(ShadeUnderPayload e, Entity body, long now) {
        if (e.mode() == 0) { CLIENT.remove(e.body()); if (body != null) body.refreshDimensions(); return; }
        State s = CLIENT.computeIfAbsent(e.body(), State::new);
        Mode mode = mode(e.mode());
        if (s.mode != mode || s.since == 0) { s.modeAt = now; s.from = body == null ? e.to() : Crawl.spot(body.position(), s.face); }
        if (s.since == 0) s.since = now;
        s.mode = mode; s.ride = e.ride(); s.face = Direction.from3DDataValue(e.face()); s.power = e.power(); s.to = e.to(); s.ticks = e.ticks();
        if (body != null) body.refreshDimensions();
    }
    public static void forgetClient() { CLIENT.clear(); }
    public static List<State> client() { return CLIENT.isEmpty() ? List.of() : List.copyOf(CLIENT.values()); }

    /** A fifth of a block thick, and as wide as ever. */
    @SubscribeEvent
    public static void size(EntityEvent.Size event) {
        if (event.getEntity() instanceof Player p && p.level() != null && lying(p)) event.setNewSize(EntityDimensions.fixed(.6F, ShadeGeometry.THICK).withEyeHeight(.12F));
    }

    // ---- Going down

    static State begin(ServerPlayer p, Mode mode) {
        State s = of(p);
        boolean fresh = s == null;
        if (fresh) {
            s = new State(p.getId());
            s.p = p; s.since = now(p); s.entered = p.position(); s.last = p.position(); s.power = ShadeService.wields(p) ? ShadeService.level(p) : 1;
            SERVER.put(p.getUUID(), s);
            p.stopUsingItem(); p.stopRiding(); p.setSprinting(false);
        }
        turn(s, mode, p.position(), 0);
        if (fresh) lose(p);
        return s;
    }
    static void turn(State s, Mode mode, Vec3 to, int ticks) {
        s.mode = mode; s.modeAt = now(s.p); s.from = s.p.position(); s.to = to; s.ticks = ticks;
        s.p.refreshDimensions();
        send(s);
    }

    /** Down into the shadow of {@code host}, to go where it goes. */
    static void ride(ServerPlayer p, Entity host, boolean taken) {
        State s = begin(p, Mode.RIDE);
        s.host = host; s.ride = host.getId(); s.taken = taken; s.face = Direction.UP;
        turn(s, Mode.RIDE, Shadows.fall(host).foot(), 0);
    }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }

    static void send(State s) {
        ShadeUnderPayload payload = new ShadeUnderPayload(s.body, s.mode.ordinal(), s.ride, s.face.get3DDataValue(), Math.min(30, s.power), s.to, s.ticks);
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(s.p, payload); } catch (RuntimeException ignored) { /* a game-test player */ }
    }

    /** Everyone who was hunting them loses them, unless they lie in the light for all to see. */
    static void lose(ServerPlayer p) {
        if (Shadows.lit(p.level(), p.position())) return;
        for (Mob mob : p.serverLevel().getEntitiesOfClass(Mob.class, new AABB(p.position(), p.position()).inflate(24), m -> m.getTarget() == p)) if (!boss(mob)) mob.setTarget(null);
    }
    private static boolean boss(LivingEntity t) { return com.jayptucker.heroesevolved.newpower.Casts.boss(t); }

    // ---- Coming up

    /** Starts to come up at {@code at} (or where they lie). False if there is no room to stand there. */
    static boolean rise(ServerPlayer p, @Nullable Vec3 at, int ticks) {
        State s = of(p);
        if (s == null) return false;
        Vec3 spot = at == null ? Crawl.spot(p.position(), s.face) : at;
        Vec3 stand = stand(p, spot, at == null ? s.face : Direction.UP);
        if (stand == null) return false;
        s.face = Direction.UP; s.host = null; s.ride = -1;
        place(p, stand);
        turn(s, Mode.RISE, stand, ticks);
        ShadeService.show(p, Piece.SHADE_HOLE, stand, stand.add(0, 1, 0), 1, p);
        ShadeService.sound(p, stand, SoundEvents.WOOL_PLACE, .5F, .6F);
        return true;
    }

    /** Up at once, wherever there is room: thrown out by a light or a blow ({@code by}), or simply over. */
    static void up(ServerPlayer p, @Nullable Vec3 by) {
        State s = of(p);
        if (s == null) return;
        if (s.mode != Mode.RISE) {
            Vec3 stand = stand(p, Crawl.spot(p.position(), s.face), s.face);
            if (stand == null) stand = s.entered;
            place(p, stand);
            ShadeService.show(p, Piece.SHADE_HOLE, stand, stand.add(0, 1, 0), 1, p);
        }
        over(s);
        if (by != null) {
            Vec3 out = p.position().subtract(by).multiply(1, 0, 1);
            StyleMotion.push(p, (out.lengthSqr() < 1e-3 ? new Vec3(0, 0, 0) : out.normalize().scale(.35)).add(0, .3, 0));
            ShadeService.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.SHADE_BLINK, 20);
            ShadeService.sound(p, p.position(), SoundEvents.WOOL_BREAK, 1, .7F);
        }
    }

    private static void over(State s) {
        SERVER.remove(s.p.getUUID());
        s.mode = Mode.UP; s.ride = -1; s.host = null;
        s.p.refreshDimensions();
        s.p.resetFallDistance();
        StyleMotion.cushion(s.p, 40);
        send(s);
        // Whoever came along comes up beside them.
        int i = 0;
        for (State o : List.copyOf(SERVER.values())) if (o.host == s.p && o.taken) {
            Vec3 beside = s.p.position().add(StyleHits.right(StyleHits.level(s.p)).scale(i++ % 2 == 0 ? 1.1 : -1.1));
            Vec3 stand = stand(o.p, beside, Direction.UP);
            place(o.p, stand == null ? s.p.position() : stand);
            ShadeNodes.broughtUp(o.p);
            ShadeService.show(s.p, Piece.SHADE_HOLE, o.p.position(), o.p.position().add(0, 1, 0), 1, o.p);
            over(o);
        }
    }

    private static void place(ServerPlayer p, Vec3 at) { StyleHits.blink(p, at); State s = of(p); if (s != null) s.last = at; }

    /** Somewhere to stand near {@code spot} on {@code face}, with room for a whole body, or null. */
    static @Nullable Vec3 stand(ServerPlayer p, Vec3 spot, Direction face) {
        Vec3 n = new Vec3(face.getStepX(), 0, face.getStepZ()), from = face == Direction.DOWN ? spot.add(0, -1.85, 0) : spot.add(n.scale(.45));
        Vec3 best = null;
        double least = Double.MAX_VALUE;
        for (double r = 0; r <= 3 && best == null; r += .5) for (int i = 0; i < Math.max(1, r * 8); i++) {
            double a = i * Math.PI * 2 / Math.max(1, r * 8);
            Vec3 at = from.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            double g = Shadows.ground(p.level(), at.x, at.y, at.z, 1.05, face == Direction.UP ? 1.6 : 1.05);
            Vec3 there = Double.isNaN(g) ? at : new Vec3(at.x, g, at.z);
            if (Double.isNaN(g) && face == Direction.UP) continue;
            if (!fits(p, there)) continue;
            double d = there.distanceToSqr(from);
            if (d < least) { least = d; best = there; }
        }
        return best;
    }
    private static boolean fits(ServerPlayer p, Vec3 at) {
        AABB box = new AABB(at.x - .29, at.y + .01, at.z - .29, at.x + .29, at.y + 1.79, at.z + .29);
        return p.level().hasChunkAt(net.minecraft.core.BlockPos.containing(at)) && p.level().getWorldBorder().isWithinBounds(at.x, at.z)
                && p.level().noCollision(p, box) && !p.level().getFluidState(net.minecraft.core.BlockPos.containing(at)).is(net.minecraft.tags.FluidTags.LAVA);
    }

    // ---- Lying there

    /** Their own client says where it has crawled to. */
    public static void crawl(ServerPlayer p, Vec3 at, int face) {
        State s = of(p);
        if (s == null || s.mode != Mode.FLAT || at.distanceToSqr(p.position()) > 9) return;
        Direction on = Direction.from3DDataValue(face);
        if (on != Direction.UP && ShadeService.level(p) < ShadeGeometry.WALLS || !p.level().getWorldBorder().isWithinBounds(at.x, at.z) || !Crawl.open(p.level(), at, on)) return;
        boolean turned = s.face != on;
        s.face = on;
        p.setPos(Crawl.body(at, on));
        if (turned) send(s);
    }

    static void tick(MinecraftServer server) {
        if (SERVER.isEmpty()) return;
        for (State s : List.copyOf(SERVER.values())) {
            if (SERVER.get(s.p.getUUID()) != s) continue;
            ServerPlayer p = s.p;
            if (!p.isAlive() || p.isRemoved()) { SERVER.remove(p.getUUID()); send(s); continue; }
            long now = now(p);
            int age = (int) (now - s.modeAt);
            s.speed = s.speed * .7 + p.position().distanceTo(s.last) * .3;
            s.last = p.position();
            p.resetFallDistance(); p.clearFire(); p.setAirSupply(p.getMaxAirSupply());
            if (s.mode == Mode.RISE && age >= s.ticks) { over(s); continue; }
            if (s.mode == Mode.RIDE && !follow(s)) continue;
            if (s.taken && s.host instanceof ServerPlayer shade && !is(shade)) { up(p, null); continue; }
            if (lying(p) && now % 5 == 0 && !s.taken) {
                if (now % 10 == 0) stared(s);
                Vec3 torch = torch(p);
                if (torch != null) { ShadeService.say(p, "shade.heroesevolved.thrown_out"); up(p, torch); continue; }
            }
            if (now % 40 == 0) send(s);
        }
    }

    /** Goes where whoever they ride goes, however fast: a pearl, a portal, an enderman somewhere else. */
    private static boolean follow(State s) {
        ServerPlayer p = s.p;
        Entity host = s.host;
        if (host == null || host.isRemoved() && host.getRemovalReason() != null && host.getRemovalReason() != Entity.RemovalReason.CHANGED_DIMENSION || host instanceof LivingEntity l && !l.isAlive()) { up(p, null); return false; }
        if (host.level() != p.level()) {
            if (!(host.level() instanceof ServerLevel there)) { up(p, null); return false; }
            boolean taken = s.taken;
            SERVER.remove(p.getUUID()); s.mode = Mode.UP; send(s); p.refreshDimensions();
            p.teleportTo(there, host.getX(), host.getY(), host.getZ(), p.getYRot(), p.getXRot());
            if (taken) ride(p, host, true); else GoUnder.on(p, host);
            return false;
        }
        Vec3 foot = Shadows.fall(host).foot();
        double jump = foot.distanceTo(p.position());
        if (jump > 7) {
            if (host.getType() == net.minecraft.world.entity.EntityType.ENDERMAN && ShadeService.wields(p)) ShadeNodes.technique(p, "black_on_black");
            p.teleportTo(foot.x, foot.y, foot.z);
        } else p.setPos(foot);
        return true;
    }

    /** A light that isn't a friend's, brought right up to them. */
    private static @Nullable Vec3 torch(ServerPlayer p) {
        for (Player o : p.level().players()) if (o != p && !o.isSpectator() && o.distanceToSqr(p) < 3.6 * 3.6 && !Allies.allied(p, o) && Shadows.carriesLight(o)) return o.position();
        return null;
    }
    @SubscribeEvent
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (SERVER.isEmpty() || !(event.getLevel() instanceof ServerLevel level) || event.getPlacedBlock().getLightEmission(level, event.getPos()) < 10) return;
        for (State s : List.copyOf(SERVER.values())) if (s.p.level() == level && s.p != event.getEntity() && lying(s.p) && s.p.position().distanceToSqr(event.getPos().getCenter()) < 16 && (event.getEntity() == null || !Allies.allied(s.p, event.getEntity()))) {
            ShadeService.say(s.p, "shade.heroesevolved.thrown_out");
            up(s.p, event.getPos().getCenter());
        }
    }
    /** A flash of light throws every hidden Shade near it up out of the ground (Sunborn, a flashbang, a flare). */
    public static void flash(ServerLevel level, Vec3 at, double radius, @Nullable Entity by) {
        for (State s : List.copyOf(SERVER.values())) if (s.p.level() == level && s.p != by && s.p.position().distanceToSqr(at) < radius * radius && (by == null || !Allies.allied(s.p, by))) {
            ShadeService.say(s.p, "shade.heroesevolved.thrown_out");
            up(s.p, at);
        }
    }

    /** Cats, wolves and foxes always know. */
    private static void stared(State s) {
        for (Mob mob : s.p.serverLevel().getEntitiesOfClass(Mob.class, new AABB(s.p.position(), s.p.position()).inflate(9), m -> m instanceof Cat || m instanceof Ocelot || m instanceof Wolf || m instanceof Fox)) {
            if (mob.getTarget() != null || (mob instanceof Cat || mob instanceof Ocelot) && ShadeNodes.knows(s.p, "cats_eyes")) continue;
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(s.p.getX(), s.p.getY(), s.p.getZ(), 40, 40);
        }
    }

    // ---- What reaches them down there

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (SERVER.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        State s = of(p);
        if (s == null || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        DamageSource source = event.getSource();
        // The floor's heat, a fall, a wall: there is nothing of them there. Nor halfway through the ground.
        if (source.getEntity() == null || s.mode == Mode.DROP || s.mode == Mode.WAY || s.taken) { event.setCanceled(true); return; }
        if (s.mode == Mode.RIDE && s.host instanceof LivingEntity friend && Allies.allied(p, friend) && ShadeService.wields(p) && ShadeService.has(p, "tag_along")) { event.setCanceled(true); return; }
        if (s.mode != Mode.RISE) {
            if (Shadows.lit(p.level(), p.position())) event.setAmount(event.getAmount() * 1.5F);
            up(p, source.getEntity().position());
        }
    }

    /** Nothing hunts what it can't see: a shadow in the dark. One lying in the light with nobody in it is plain enough. */
    @SubscribeEvent
    public static void hunt(LivingChangeTargetEvent event) {
        if (SERVER.isEmpty() || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || event.getEntity().level().isClientSide) return;
        State s = of(p);
        if (s != null && !boss(event.getEntity()) && (s.mode == Mode.RIDE || !Shadows.lit(p.level(), p.position()))) event.setCanceled(true);
    }

    private static void still(Player p, ICancellableEvent event) { if (is(p)) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void attack(AttackEntityEvent event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void use(PlayerInteractEvent.RightClickItem event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void use(PlayerInteractEvent.RightClickBlock event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void use(PlayerInteractEvent.EntityInteract event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void dig(PlayerInteractEvent.LeftClickBlock event) { still(event.getEntity(), event); }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void dig(BlockEvent.BreakEvent event) { still(event.getPlayer(), event); }

    @SubscribeEvent public static void seen(PlayerEvent.StartTracking event) {
        State s = of(event.getTarget());
        if (s == null || !(event.getEntity() instanceof ServerPlayer watcher)) return;
        PacketDistributor.sendToPlayer(watcher, new ShadeUnderPayload(s.body, s.mode.ordinal(), s.ride, s.face.get3DDataValue(), Math.min(30, s.power), s.to, s.ticks));
    }

    static void forget(ServerPlayer p) { State s = of(p); if (s != null) over(s); for (State o : new ArrayList<>(SERVER.values())) if (o.host == p) up(o.p, null); }
    static void clear() { SERVER.clear(); }
}
