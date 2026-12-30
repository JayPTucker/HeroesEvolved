package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.Elements;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Fire needs air: the one place that knows who has been starved of it. A burning foe whose fire is breathed in is
 * <b>dark</b> ({@link #starve}): it smoulders, isn't burned, and can't sprint or call for help. Any fire of its owner's that
 * touches it lets the air back in ({@link #open}): a backdraft as strong as the burning that was put out, which drags in the
 * air round it, so whoever is burning near goes dark, and whoever was dark already bursts {@link PyroGeometry#LINK} ticks
 * later. Each body bursts once in a chain, so a chain always ends. Left alone the cracks turn blue (half as strong again)
 * and then it is simply out.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Embers {
    private static final ResourceLocation SMOULDERS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "gone_dark");
    /** How often a dark body's look is sent again; the art stands on from one to the next. */
    static final int SHOWN = 10;

    /** One dark body. {@code free}: a Kiln holds it, so it takes no breath. */
    public static final class Ember {
        public final ServerPlayer owner;
        public final LivingEntity body;
        public final ServerLevel level;
        final int fire;
        final boolean boss, free;
        int age, stoked, patted;
        /** How much of a burst is in it: a fire a fist lit is a small one. */
        double size = 1;
        long stokedAt = -1000;
        /** Ticks until it opens by itself (Runaway, Flashover), or -1. */
        int due = -1;
        Ember(ServerPlayer owner, LivingEntity body, int fire, boolean free) {
            this.owner = owner; this.body = body; this.level = owner.serverLevel(); this.fire = fire; this.free = free; this.boss = Casts.boss(body);
        }
        public int age() { return age; }
        public int blue() { return boss ? PyroGeometry.BOSS_OUT / 2 : PyroMoves.has(owner, "white_heat") ? PyroGeometry.WHITE_BLUE : PyroGeometry.BLUE; }
        public int out() { return boss ? PyroGeometry.BOSS_OUT : PyroMoves.has(owner, "white_heat") ? PyroGeometry.WHITE_OUT : PyroGeometry.OUT; }
        public boolean isBlue() { return age >= blue() || Breaths.BREATHS.surging(owner); }
    }

    /** One backdraft and everything it sets off. */
    private static final class Chain {
        final ServerPlayer owner; final ServerLevel level;
        final Set<UUID> burst = new HashSet<>(), splashed = new HashSet<>(), drawn = new HashSet<>();
        final List<LivingEntity> standing = new ArrayList<>();
        final List<Link> links = new ArrayList<>();
        final double reach;
        int count;
        /** The last to go was a fist's fire: too small to throw anybody who set it off, so a combo is never its own way out. */
        boolean small;
        Chain(ServerPlayer owner, double reach) { this.owner = owner; this.level = owner.serverLevel(); this.reach = reach; }
    }
    private static final class Link { final LivingEntity body; int in; Link(LivingEntity body, int in) { this.body = body; this.in = in; } }

    private static final Map<UUID, Ember> DARK = new LinkedHashMap<>();
    private static final List<Chain> CHAINS = new ArrayList<>();
    /** Whose fire each body is burning with, for Kindling. */
    private static final Map<LivingEntity, ServerPlayer> LIT = new HashMap<>();

    private Embers() {}

    // ---- What everything asks

    public static Ember dark(LivingEntity body) { return DARK.get(body.getUUID()); }
    public static boolean dark(ServerPlayer owner, LivingEntity body) { Ember e = dark(body); return e != null && e.owner == owner; }
    /** {@code owner}'s, oldest first. */
    public static List<Ember> held(ServerPlayer owner) {
        List<Ember> out = new ArrayList<>();
        for (Ember e : DARK.values()) if (e.owner == owner) out.add(e);
        return out;
    }
    /** Everybody dark, whoever's they are. */
    static int total() { return DARK.size(); }
    /** How many of the bars in {@code owner}'s ribs are lit. */
    public static int breaths(ServerPlayer owner) { int n = 0; for (Ember e : DARK.values()) if (e.owner == owner && !e.free) n++; return n; }

    /** {@code owner}'s fire is on this body now. */
    static void lit(ServerPlayer owner, LivingEntity body) { LIT.put(body, owner); }

    // ---- Breathe in

    /** Takes the fire off {@code body}: it goes dark. Nothing if it isn't burning, or it is raining on it: then it is just out. */
    public static boolean starve(ServerPlayer owner, LivingEntity body) { return starve(owner, body, body.getRemainingFireTicks(), false); }

    /** Firebending's: a fire no bigger than a fist lights ({@link PyroGeometry#FIST_FIRE}) goes off in proportion. */
    static void punched(ServerPlayer owner, LivingEntity body, int fire) {
        if (starve(owner, body, fire, false) && fire <= PyroGeometry.FIST_FIRE) dark(body).size = PyroGeometry.FIST_BURST;
    }

    static boolean starve(ServerPlayer owner, LivingEntity body, int fire, boolean free) {
        if (fire <= 0 || !body.isAlive() || dark(body) != null || !PyroService.hostile(owner, body) || PyroService.fireborn(body)) return false;
        body.clearFire();
        LIT.remove(body);
        if (body.isInWaterOrBubble() || Elements.doused(body)) return false;
        // Every bar lit: the oldest goes out to make room.
        if (!free) while (breaths(owner) >= PyroGeometry.ribs(PyroMoves.level(owner))) {
            Ember oldest = null;
            for (Ember e : DARK.values()) if (e.owner == owner && !e.free) { oldest = e; break; }
            if (oldest == null) break;
            out(oldest);
        }
        Ember e = new Ember(owner, body, fire, free);
        DARK.put(body.getUUID(), e);
        var speed = body.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(SMOULDERS, -.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var calls = body.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (calls != null) calls.addOrUpdateTransientModifier(new AttributeModifier(SMOULDERS, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        PyroMoves.show(owner, Piece.PYRO_STARVE, Casts.centre(body), mouth(owner), body.getBbHeight(), owner);
        shown(e);
        PyroMoves.sound(owner, body.position(), SoundEvents.FIRE_EXTINGUISH, .5F, .6F);
        Breaths.BREATHS.took(owner);
        return true;
    }

    /** Nothing waits: it goes dark, and goes off by itself a heartbeat later. */
    static void runaway(ServerPlayer owner, LivingEntity body) { if (starve(owner, body, body.getRemainingFireTicks(), true)) dark(body).due = 8; }

    static Vec3 mouth(ServerPlayer owner) { return PyroGeometry.breathOrigin(owner, 1); }

    private static void shown(Ember e) {
        PyroMoves.show(e.owner, Piece.PYRO_DARK, e.body.position(), new Vec3(e.age, e.blue(), e.out()), e.body.getBbHeight(), e.body, e.stoked);
    }

    /** Water, or a cold that stops the breath: every fire of theirs that was waiting is simply out. */
    public static void out(ServerPlayer owner) { for (Ember e : held(owner)) out(e); }

    /** It is over without a burst. */
    private static void out(Ember e) {
        free(e);
        PyroMoves.show(e.owner, Piece.PYRO_OUT, e.body.position(), Casts.centre(e.body), e.body.getBbHeight(), null);
        PyroMoves.sound(e.owner, e.body.position(), SoundEvents.FIRE_EXTINGUISH, .35F, 1.5F);
    }
    private static void free(Ember e) {
        DARK.remove(e.body.getUUID(), e);
        var speed = e.body.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SMOULDERS);
        var calls = e.body.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (calls != null) calls.removeModifier(SMOULDERS);
    }

    // ---- Breathe out

    /** Lets the air in: {@code body} bursts now, and the chain runs on from it. False if it wasn't dark. */
    public static boolean open(ServerPlayer owner, LivingEntity body) {
        Ember e = dark(body);
        if (e == null || e.owner != owner && !Allies.allied(owner, e.owner)) return false;
        // Two of them, one breathing in and the other out: the burst is both of theirs, and twice as wide.
        boolean shared = e.owner != owner;
        if (shared) Soot.together(owner, e.owner);
        Chain chain = new Chain(e.owner, shared ? 2 : 1);
        chain.links.add(new Link(body, 0));
        CHAINS.add(chain);
        link(chain, body);
        return true;
    }
    /** Every dark body of {@code owner}'s in {@code bodies} opens in one chain. */
    static int open(ServerPlayer owner, Collection<? extends LivingEntity> bodies) {
        Chain chain = new Chain(owner, 1);
        for (LivingEntity body : bodies) if (dark(owner, body)) chain.links.add(new Link(body, 0));
        if (chain.links.isEmpty()) return 0;
        CHAINS.add(chain);
        int n = chain.links.size();
        for (Link l : List.copyOf(chain.links)) link(chain, l.body);
        return n;
    }

    private static void link(Chain chain, LivingEntity body) {
        chain.links.removeIf(l -> l.body == body);
        Ember e = dark(body);
        if (e == null || e.owner != chain.owner || !chain.burst.add(body.getUUID())) return;
        ServerPlayer owner = chain.owner;
        free(e);
        boolean blue = e.isBlue();
        double power = PyroGeometry.burst(e.fire) * e.size * (blue ? 1.5 : 1) * (1 + .25 * Math.min(3, e.stoked)) * (e.boss ? 1.6 : 1);
        // Flint's Fury: the only one held has had every breath there is.
        if (PyroMoves.has(owner, "flints_fury") && chain.count == 0 && chain.links.isEmpty() && breaths(owner) == 0) power *= 1 + .25 * (PyroGeometry.ribs(PyroMoves.level(owner)) - 1);
        Vec3 at = body.position();
        double radius = PyroGeometry.BURST_RADIUS * chain.reach * confined(chain.level, Casts.centre(body));
        chain.small = e.size < 1;
        if (chain.small) radius *= PyroGeometry.FIST_REACH;
        chain.count++;
        PyroService.strike(owner, body, PyroMoves.damage(owner, power), 0);
        if (body.isAlive()) { chain.standing.add(body); if (!e.boss) Casts.move(body, body.getDeltaMovement().add(0, .42, 0)); }
        blast(owner, at, radius, power * .6, blue, chain);
        // It drags the air in from all round: burning foes go dark as it happens, and dark ones are next.
        double drag = PyroMoves.has(owner, "0_2") ? PyroGeometry.DRAG_FAR : PyroGeometry.DRAG;
        int gap = PyroGeometry.LINK;
        List<LivingEntity> near = StyleHits.foes(owner, Casts.centre(body), drag);
        PyroMoves.show(owner, Piece.PYRO_DRAG, at, at.add(0, 1, 0), drag, null);
        for (LivingEntity t : near) {
            if (t == body || chain.burst.contains(t.getUUID())) continue;
            Ember other = dark(t);
            if (other != null && other.owner == owner) {
                if (!chain.drawn.contains(t.getUUID()) && chain.links.stream().noneMatch(l -> l.body == t)) { chain.links.add(new Link(t, gap)); other.due = -1; }
            } else if (other == null && t.isOnFire() && starve(owner, t)) {
                chain.drawn.add(t.getUUID());
                if (Breaths.BREATHS.surging(owner)) dark(t).due = gap;
            }
        }
        if (chain.links.isEmpty()) ended(chain);
    }

    private static void ended(Chain chain) {
        CHAINS.remove(chain);
        if (!PyroMoves.has(chain.owner, "wildfire")) return;
        // The last of them sets whoever is still standing alight again. Breathe in. But whoever it put out is waiting for the
        // next breath: a kindling opens the dark, and two side by side would set each other off without end.
        for (LivingEntity t : new java.util.LinkedHashSet<>(chain.standing)) if (t.isAlive() && t.level() == chain.level && dark(t) == null) PyroService.kindle(chain.owner, t, 5);
    }

    /**
     * A backdraft at {@code at}, whoever's or whatever's fire it was: everyone else in it is hurt, its owner and (Hearthkeeper)
     * their friends are thrown clear of it, unharmed, and the mines, trails and torches it touches go too.
     */
    static void blast(ServerPlayer owner, Vec3 at, double radius, double power, boolean blue, Object chained) {
        ServerLevel level = owner.serverLevel();
        Vec3 heart = at.add(0, .9, 0);
        Set<UUID> splashed = chained instanceof Chain c ? c.splashed : new HashSet<>();
        for (LivingEntity t : StyleHits.foes(owner, heart, radius + .4)) {
            if (chained instanceof Chain c && c.burst.contains(t.getUUID()) || !splashed.add(t.getUUID()) || !PyroService.exposed(owner, heart, Casts.centre(t))) continue;
            PyroService.strike(owner, t, PyroMoves.damage(owner, power), 0);
            if (chained instanceof Chain c && t.isAlive()) c.standing.add(t);
            Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
            Casts.move(t, (out.lengthSqr() < 1e-3 ? owner.getLookAngle().multiply(1, 0, 1) : out).normalize().scale(.55).add(0, .34, 0));
        }
        boolean throwsYou = !(chained instanceof Chain c) || !c.small;
        if (throwsYou) ride(owner, owner, at);
        if (throwsYou && PyroMoves.has(owner, "2_2")) for (LivingEntity friend : Casts.friends(owner, at, PyroGeometry.THROWN_FROM, false)) ride(owner, friend, at);
        PyroMoves.show(owner, Piece.PYRO_BACKDRAFT, at, at.add(0, 1, 0), radius + (blue ? PyroGeometry.BLUE_SCALE : 0), null);
        PyroMoves.sound(owner, at, SoundEvents.GENERIC_EXPLODE.value(), .9F, blue ? 1.25F : 1.05F);
        PyroMoves.sound(owner, at, SoundEvents.FIRECHARGE_USE, 1.1F, .6F);
        CameraShakePayload.sendAround(level, at, 14, blue ? .4F : .28F, 6);
        Soot.burst(owner, at);
        Mines.touched(owner, at, radius);
        Jets.touched(owner, at, radius + .5);
        Snuffed.touched(owner, at, radius);
    }

    /** Ride the Blast: away from it and up, and further for whoever jumps as it goes off. */
    private static void ride(ServerPlayer owner, LivingEntity body, Vec3 at) {
        Vec3 out = body.position().subtract(at);
        if (out.lengthSqr() > PyroGeometry.THROWN_FROM * PyroGeometry.THROWN_FROM || body.isShiftKeyDown() || Casts.running(owner, PyroMoves.Held.class) != null && body == owner) return;
        boolean jumped = !body.onGround() && body.getDeltaMovement().y > .1;
        double throwing = jumped ? PyroGeometry.THROW_JUMPED : PyroGeometry.THROW;
        Vec3 flat = out.multiply(1, 0, 1), away = flat.lengthSqr() < .05 ? Vec3.ZERO : flat.normalize().scale(throwing * .85);
        Vec3 push = away.add(0, throwing, 0);
        if (body instanceof ServerPlayer p) {
            Casts.launch(p, push);
            if (p == owner) { StyleMotion.cushion(p, 160); PyroMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.PYRO_THROWN, 26); }
            else StyleMotion.cushion(p, 160);
        } else { StyleHits.shove(body, push); body.fallDistance = 0; }
        PyroMoves.show(owner, Piece.PYRO_TAKEOFF, body.position(), body.position(), 1, null);
    }

    /** A burst with walls round it has nowhere else to go: up to twice as wide. */
    static double confined(ServerLevel level, Vec3 at) {
        int shut = 0;
        for (Vec3 way : new Vec3[] {new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1), new Vec3(0, 1, 0)})
            if (level.clip(new net.minecraft.world.level.ClipContext(at, at.add(way.scale(6)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) shut++;
        return shut >= 4 ? 2 : shut == 3 ? 1.5 : 1;
    }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        for (Ember e : List.copyOf(DARK.values())) {
            if (DARK.get(e.body.getUUID()) != e) continue;
            if (!e.body.isAlive() || e.body.isRemoved() || e.body.level() != e.level || !e.owner.isAlive() || e.owner.level() != e.level || !PyroMoves.mine(e.owner)) { free(e); continue; }
            e.age++;
            if (e.body.isInWaterOrBubble() || Elements.doused(e.body)) { out(e); continue; }
            e.body.clearFire();
            if (e.body.isSprinting()) e.body.setSprinting(false);
            if (e.body instanceof Player && e.body.isShiftKeyDown() && e.body.getDeltaMovement().horizontalDistanceSqr() < .002) { if (++e.patted >= PyroGeometry.PAT_OUT) { out(e); continue; } }
            else e.patted = 0;
            if (e.due >= 0 && e.due-- == 0) { open(e.owner, e.body); continue; }
            if (e.age >= e.out()) { out(e); continue; }
            if (e.age == e.blue()) PyroMoves.sound(e.owner, e.body.position(), SoundEvents.SOUL_ESCAPE.value(), 1.2F, .8F);
            // It ticks as it cools, faster the nearer it is to blue.
            if (e.age % (e.age < e.blue() / 2 ? 12 : e.age < e.blue() ? 7 : 4) == 0) PyroMoves.sound(e.owner, e.body.position(), SoundEvents.FLINTANDSTEEL_USE, .25F, 1.7F);
            if (e.age % SHOWN == 0) shown(e);
        }
        for (Chain chain : List.copyOf(CHAINS)) {
            if (!chain.owner.isAlive() || chain.owner.level() != chain.level) { CHAINS.remove(chain); continue; }
            for (Link l : List.copyOf(chain.links)) if (--l.in <= 0) {
                if (dark(chain.owner, l.body)) link(chain, l.body);
                else { chain.links.remove(l); if (chain.links.isEmpty()) ended(chain); }
            }
        }
        LIT.keySet().removeIf(t -> !t.isAlive() || t.isRemoved() || !t.isOnFire());
        if (server.overworld().getGameTime() % 5 == 0) for (var entry : List.copyOf(LIT.entrySet())) {
            // Kindling: a burning foe sets light to anyone it touches.
            LivingEntity t = entry.getKey();
            ServerPlayer owner = entry.getValue();
            if (!PyroMoves.has(owner, "0_0") || owner.level() != t.level()) continue;
            for (LivingEntity near : t.level().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(.35), o -> o != t && !o.isOnFire() && dark(o) == null))
                PyroService.kindle(owner, near, 4);
        }
    }

    /** Whoever has gone dark hits a third less hard (Short of Air); any blow that isn't fire makes their burst stronger (Stoke). */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void blows(LivingIncomingDamageEvent event) {
        if (DARK.isEmpty() || event.isCanceled() || event.getAmount() <= 0) return;
        if (event.getSource().getEntity() instanceof LivingEntity by) {
            Ember e = dark(by);
            if (e != null && PyroMoves.has(e.owner, "short_of_air")) event.setAmount(event.getAmount() * .667F);
        }
        Ember hit = dark(event.getEntity());
        // Fresh Air: a friend who moves the air, and strikes them, lets it back in.
        if (hit != null && event.getSource().getEntity() instanceof ServerPlayer friend && friend != hit.owner && Allies.allied(friend, hit.owner) && movesAir(friend)) { hit.due = 1; return; }
        if (hit == null || PyroService.fiery(event.getSource()) || !PyroMoves.has(hit.owner, "1_0") || hit.stoked >= 3) return;
        long now = hit.level.getGameTime();
        if (now - hit.stokedAt < 8) return;
        hit.stokedAt = now; hit.stoked++;
        PyroMoves.sound(hit.owner, hit.body.position(), SoundEvents.BLAZE_HURT, .4F, .6F + .2F * hit.stoked);
        shown(hit);
    }

    private static boolean movesAir(ServerPlayer p) {
        return NewPowers.wields(p, ModAbilities.FLIGHT_ID) || NewPowers.wields(p, ModAbilities.SUPERSPEED_ID) || NewPowers.wields(p, ModAbilities.SONIC_RESONANCE_ID);
    }

    /** No breath to roar with. */
    @SubscribeEvent
    public static void quiet(PlayLevelSoundEvent.AtEntity event) {
        if (!DARK.isEmpty() && event.getEntity() instanceof LivingEntity body && !(body instanceof Player) && dark(body) != null
                && (event.getSource() == net.minecraft.sounds.SoundSource.HOSTILE || event.getSource() == net.minecraft.sounds.SoundSource.NEUTRAL)) event.setNewVolume(.05F);
    }

    /** Every fire they have in the world goes out. */
    static void forget(ServerPlayer p) {
        for (Ember e : held(p)) free(e);
        CHAINS.removeIf(c -> c.owner == p);
        LIT.values().removeIf(o -> o == p);
    }
    static void clear() { for (Ember e : List.copyOf(DARK.values())) free(e); CHAINS.clear(); LIT.clear(); }

    /** For tests: how many bodies are waiting to go. */
    public static int waiting(ServerPlayer p) { return CHAINS.stream().filter(c -> c.owner == p).mapToInt(c -> c.links.size()).sum(); }
}
