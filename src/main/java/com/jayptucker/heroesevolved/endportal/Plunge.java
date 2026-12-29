package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.EndScenery;
import com.jayptucker.heroesevolved.endgame.Greeting;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.hole.HoleData;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PlungePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endportal.PlungeGeometry.*;

/**
 * What opening the End portal does to whoever is there (docs/end-portal.md, "What takes you through"; the user, December
 * 22, 2026): something under it takes hold of everyone in the room and hauls them in, they fall through space together, a
 * breach spits them out over the island, and the Dragon lands before them and speaks ({@link Greeting}); then its fight
 * is on. Beats, paths and places are {@link PlungeGeometry}'s; {@code client/hole/PlungeFilm} shows it.
 *
 * <p>They are really moved once, as the portal swallows them: to where they will land, held and unharmed there while they
 * watch themselves fall. Whoever leaves in the middle of any of it is somewhere safe: where they stood, or where they
 * would have come down. Anyone who comes later walks through the open portal as ever.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Plunge {
    private enum Part { PULL, ARRIVE, GREET }

    /** They are let out of space this long after the last of them fell in, whatever their client says of it. */
    private static final int SPACE_MOST = LENGTH + 440;
    /** This much notice of the breach, so that every client has it before it opens. */
    private static final int NOTICE = 6;
    /** How long after they should be down they are put there, if they are not (ticks). */
    private static final int LATE = 16;
    /** Who else sees the pull (blocks from the portal). */
    private static final int SEEN = 96;

    private static final class Rider {
        final ServerPlayer player;
        /** Where they stood when it took them, and which way they looked. */
        final Vec3 stood;
        final float yaw, pitch;
        final int slot;
        @Nullable Vec3 sweptFrom, land;
        /** Through the portal; and has seen (or skipped) what their client is showing. */
        boolean through, seen;
        Rider(ServerPlayer player, int slot) {
            this.player = player; this.slot = slot;
            stood = player.position(); yaw = player.getYRot(); pitch = player.getXRot();
        }
    }

    private static final class Voyage {
        final ServerLevel from, end;
        final BlockPos center;
        final Vec3 heart;
        final List<Rider> riders = new ArrayList<>();
        final int count;
        Part part = Part.PULL;
        /** Ticks into the part. */
        int t;
        @Nullable Vec3 at, in;
        @Nullable Greeting greeting;
        Voyage(ServerLevel from, ServerLevel end, BlockPos center, List<ServerPlayer> people) {
            this.from = from; this.end = end; this.center = center;
            heart = PortalGeometry.surface(center);
            count = people.size();
            for (int i = 0; i < count; i++) riders.add(new Rider(people.get(i), i));
        }
        List<ServerPlayer> people() { return riders.stream().map(r -> r.player).toList(); }
        List<UUID> ids() { return riders.stream().map(r -> r.player.getUUID()).toList(); }
        void tell(PlungePayload payload) { for (Rider r : riders) PacketDistributor.sendToPlayer(r.player, payload); }
    }

    private static final List<Voyage> VOYAGES = new ArrayList<>();

    private Plunge() {}

    private static @Nullable Voyage of(UUID id) {
        for (Voyage v : VOYAGES) for (Rider r : v.riders) if (r.player.getUUID().equals(id)) return v;
        return null;
    }
    private static @Nullable Rider rider(UUID id) {
        for (Voyage v : VOYAGES) for (Rider r : v.riders) if (r.player.getUUID().equals(id)) return r;
        return null;
    }

    /** Whether the portal has {@code p}, from its first pull until the Dragon has done speaking. */
    public static boolean crossing(ServerPlayer p) { return of(p.getUUID()) != null; }
    /** As above, and as the Dragon goes up once it has: no mob touches them (cutscene/CutsceneGuard). */
    public static boolean watching(ServerPlayer p) {
        return crossing(p) || com.jayptucker.heroesevolved.endgame.CastOff.watching(p) || EndBattle.greeting() && EndBattle.current().party.containsKey(p.getUUID()) && p.level().dimension().equals(Level.END);
    }
    /** (Tests, previews, the console's line.) */
    public static boolean running() { return !VOYAGES.isEmpty(); }
    /** The ground they come down on, once it is chosen (tests, previews). */
    public static @Nullable Vec3 landing(ServerPlayer p) { Rider r = rider(p.getUUID()); return r == null ? null : r.land; }
    public static String status() {
        List<String> out = new ArrayList<>();
        for (Voyage v : VOYAGES) out.add(v.riders.size() + (v.riders.size() == 1 ? " player is " : " players are ")
                + switch (v.part) { case PULL -> v.riders.stream().allMatch(r -> r.through) ? "falling through space" : "being dragged into the portal";
                    case ARRIVE -> "being spat out over the island"; case GREET -> "listening to the Dragon"; });
        return String.join("; ", out);
    }
    /** (The console's row for the End fight.) */
    public static String line() { return VOYAGES.isEmpty() ? "" : " The portal has taken them: " + status() + "."; }

    /** From the console: as if a portal had opened before {@code p}, where there is none; everyone in reach of it goes. */
    public static String here(@Nullable ServerPlayer p) {
        if (p == null) return "Select an online player first.";
        if (crossing(p)) return "They are already on their way.";
        if (!Cutscenes.on(Cutscene.PLUNGE)) return "\"" + Cutscene.PLUNGE.title + "\" is switched off on this server.";
        int before = VOYAGES.size();
        open(p.serverLevel(), BlockPos.containing(PlungeRehearsal.ahead(p).subtract(0, .78, 0)));
        return VOYAGES.size() > before ? "Dragged into the End: " + String.join(", ", VOYAGES.getLast().people().stream().map(q -> q.getGameProfile().getName()).toList()) + "."
                : "It could take nobody from there: they are in the End or the new world, below its level, or in another scene.";
    }

    // ------------------------------------------------------------------ the portal opens

    /** The portal at {@code center} has just opened: it takes everyone in the room. */
    public static void open(ServerLevel level, BlockPos center) {
        take(level, center, room(level, center));
    }

    /** Everyone in the room of the portal at {@code center}, the nearest first: whom it takes, and whom its offerings can come from. */
    static List<ServerPlayer> room(ServerLevel level, BlockPos center) {
        Vec3 heart = PortalGeometry.surface(center);
        List<ServerPlayer> people = new ArrayList<>();
        for (ServerPlayer p : level.players())
            if (Math.abs(p.getY() - heart.y) <= HIGH && p.position().subtract(heart).horizontalDistanceSqr() <= REACH * REACH) people.add(p);
        people.sort(Comparator.comparingDouble(p -> p.distanceToSqr(heart)));
        return people;
    }

    /** It takes {@code people}, the nearest first; whoever it may not take is told why and left. */
    public static boolean take(ServerLevel level, BlockPos center, List<ServerPlayer> people) {
        MinecraftServer server = level.getServer();
        ServerLevel end = server.getLevel(Level.END);
        if (!Cutscenes.on(Cutscene.PLUNGE) || end == null || level == end || NewWorld.is(level) || HoleData.get(server).open()) return false;
        List<ServerPlayer> taken = new ArrayList<>();
        for (ServerPlayer p : people) {
            if (!p.isAlive() || p.isSpectator() || CutsceneGuard.watching(p)) continue;
            if (!p.isCreative()) {
                String no = !EndBattle.eligible(p) ? "level" : !EndBattle.storyReady(server) ? EndBattle.storyKey(server) : null;
                if (no != null) { p.sendSystemMessage(Component.translatable("endgame.heroesevolved." + no, EndGeometry.MIN_LEVEL)); continue; }
            }
            taken.add(p);
        }
        if (taken.isEmpty()) return false;
        Voyage v = new Voyage(level, end, center.immutable(), taken);
        VOYAGES.add(v);
        for (ServerPlayer p : taken) {
            p.closeContainer();
            p.stopRiding();
            p.ejectPassengers();
            TimeIntroService.suspendPowers(p);
        }
        // The island they are going to loads behind the film.
        EndScenery.ahead(end);
        PlungePayload pull = new PlungePayload(PlungePayload.PULL, level.getGameTime(), v.heart, Vec3.ZERO, v.ids(), -1, List.of());
        for (ServerPlayer p : level.players()) if (!crossing(p) && p.distanceToSqr(v.heart) < SEEN * SEEN) PacketDistributor.sendToPlayer(p, pull);
        v.tell(pull);
        sound(level, v.heart, SoundEvents.WARDEN_SONIC_CHARGE, 4, .45F);
        sound(level, v.heart, SoundEvents.PORTAL_TRIGGER, 1.2F, .5F);
        CameraShakePayload.sendAround(level, v.heart, REACH + 16, .35F, SWEEP_FROM);
        HeroesEvolved.LOGGER.info("The End portal at {} drags in {}", center, taken.stream().map(p -> p.getGameProfile().getName()).toList());
        return true;
    }

    // ------------------------------------------------------------------ every tick

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        for (Voyage v : List.copyOf(VOYAGES)) {
            if (v.from.getServer() != server) continue;
            for (Rider r : List.copyOf(v.riders)) {
                ServerPlayer p = r.player;
                boolean there = p.level() == (r.through ? v.end : v.from);
                // (Someone else moved them, or they died of something nothing here stops.)
                if (p.hasDisconnected() || !p.isAlive() || !there || p.isRemoved()) drop(v, r);
            }
            if (!VOYAGES.contains(v)) continue;
            try {
                v.t++;
                switch (v.part) { case PULL -> pull(v); case ARRIVE -> arrive(v); case GREET -> greet(v); }
            } catch (RuntimeException e) {
                HeroesEvolved.LOGGER.error("The plunge into the End went wrong: whoever is in it is set down", e);
                for (Rider r : List.copyOf(v.riders)) { settle(v, r); drop(v, r); }
            }
        }
    }

    /** They fight it, and lose, one after another; then it waits until all of them have seen themselves fall. */
    private static void pull(Voyage v) {
        for (Rider r : List.copyOf(v.riders)) {
            ServerPlayer p = r.player;
            p.fallDistance = 0;
            if (r.through) { hold(p, v.end, r.land, faces(v.in)); continue; }
            r.sweptFrom = drag(p, v.from, v.heart, r.slot, v.count, v.t, r.sweptFrom);
            if (v.t >= taken(r.slot, v.count)) through(v, r);
        }
        if (v.riders.isEmpty()) return;
        if (v.riders.stream().allMatch(r -> r.through)) {
            dragon(v);
            // (A tester's stand-in has no client to say so.)
            boolean all = v.riders.stream().allMatch(r -> r.seen || r.player instanceof FakePlayer && v.t > PlungeGeometry.pull(v.count) + LENGTH);
            if (all || v.t > PlungeGeometry.pull(v.count) + SPACE_MOST) land(v);
        }
    }

    /**
     * One tick of it hauling {@code p} in, {@code t} ticks after it opened: it has them, tugs at them, and has them off
     * their feet. {@code sweptFrom} is where that was, or null before it; so is what this returns.
     */
    static @Nullable Vec3 drag(ServerPlayer p, ServerLevel level, Vec3 heart, int slot, int count, int t, @Nullable Vec3 sweptFrom) {
        // Not by the portal's own blocks: it comes to that when it is time.
        p.setPortalCooldown();
        LastCut.down(p);
        int sweep = swept(slot, count);
        if (t == HELD) {
            // It has them: turned from it, leaning hard away.
            Vec3 away = p.position().subtract(heart).multiply(1, 0, 1);
            if (away.lengthSqr() < 1e-3) away = p.getLookAngle();
            p.teleportTo(level, p.getX(), p.getY(), p.getZ(), faces(away), 8);
            ArmPosePayload.show(p, ArmPose.END_RESIST, sweep - HELD + 4);
            sound(level, p.position(), SoundEvents.WARDEN_TENDRIL_CLICKS, 2, .5F);
        }
        if (t > HELD && t < sweep && (t - HELD) % JOLT_EVERY == 0) {
            sound(level, p.position(), SoundEvents.CHAIN_STEP, 1.4F, .45F);
            Vec3 flat = heart.subtract(p.position()).multiply(1, 0, 1);
            if (flat.length() > JOLT_NEAREST) {
                Vec3 tug = flat.normalize().scale(JOLT);
                p.setDeltaMovement(tug.x, Math.max(p.getDeltaMovement().y, .05), tug.z);
                p.hurtMarked = true;
            }
        }
        if (t < sweep) return null;
        if (sweptFrom == null) {
            sweptFrom = p.position();
            ArmPosePayload.show(p, ArmPose.END_SWEPT, SWEEP_TICKS + 4);
            sound(level, p.position(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.6F, .5F);
        }
        carry(p, hauled(sweptFrom, heart, (t - sweep) / (float) SWEEP_TICKS, (slot & 1) == 0 ? 1 : -1));
        return sweptFrom;
    }

    /** {@code r} goes under: they are on the island now, and will not see it for a while. */
    private static void through(Voyage v, Rider r) {
        ServerPlayer p = r.player;
        if (v.at == null) { Spot spot = spot(v.end, v.count); v.at = spot.at; v.in = spot.in; }
        sound(v.from, v.heart, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, .8F, .45F);
        sound(v.from, v.heart, SoundEvents.ILLUSIONER_MIRROR_MOVE, 2, .5F);
        r.land = ground(v.end, lands(v.at, v.in, r.slot, v.count));
        var dimension = v.from.dimension();
        EndBattle.place(p, v.end, r.land, faces(v.in), 0);
        if (p.level() != v.end) {
            // Something else would not have it (another mod, say): they are left where they stood.
            carry(p, r.stood);
            v.riders.remove(r);
            VOYAGES.removeIf(voyage -> voyage.riders.isEmpty());
            PacketDistributor.sendToPlayer(p, PlungePayload.stop());
            return;
        }
        r.through = true;
        // The way home is to where they stood, not to the air over the portal.
        EndData.get(p.getServer()).home(p.getUUID(), new EndData.Home(dimension, r.stood, r.yaw, r.pitch));
        ArmPosePayload.clear(p);
        PacketDistributor.sendToPlayer(p, new PlungePayload(PlungePayload.SPACE, v.end.getGameTime(), v.heart, v.in, v.ids(), -1, List.of()));
    }

    /** The Dragon knows they are coming: its fight waits on what it has to say, if there is one to be had. */
    private static void dragon(Voyage v) {
        if (v.greeting != null || !Cutscenes.on(Cutscene.GREETING) || EndBattle.current() != null || v.t % 10 != 0) return;
        EndData data = EndData.get(v.end.getServer());
        var fight = v.end.getDragonFight();
        if (fight == null || fight.getDragonUUID() == null || data.checkpoint == EndBattle.SYLAR && !data.completed) return;
        if (!(v.end.getEntity(fight.getDragonUUID()) instanceof EnderDragon dragon) || !dragon.isAlive()) return;
        List<ServerPlayer> fighters = v.people().stream().filter(EndBattle::eligible).toList();
        // (With nobody who bends time among them it has nothing to say to them, and doesn't fight: endgame/TimeNeeded.)
        if (!fighters.isEmpty() && com.jayptucker.heroesevolved.endgame.TimeNeeded.enough(v.end)) v.greeting = EndBattle.greet(dragon, fighters, v::people, v.at, v.in);
    }

    /** All of them have fallen far enough: a breach opens over the island. */
    private static void land(Voyage v) {
        v.part = Part.ARRIVE;
        v.t = -NOTICE;
        for (Rider r : v.riders) r.seen = false;
        List<Integer> heights = new ArrayList<>();
        // (By slot: someone may have left in the middle of it.)
        for (int slot = 0; slot < v.count; slot++) {
            Vec3 at = ground(v.end, lands(v.at, v.in, slot, v.count));
            for (Rider r : v.riders) if (r.slot == slot) at = r.land;
            heights.add(PlungePayload.height(at.y));
        }
        // Everyone who began it, in the order they were taken: their slots are what the drawing goes by.
        UUID[] slots = new UUID[v.count];
        for (Rider r : v.riders) slots[r.slot] = r.player.getUUID();
        List<UUID> ids = new ArrayList<>();
        for (UUID id : slots) ids.add(id == null ? new UUID(0, 0) : id);
        v.tell(new PlungePayload(PlungePayload.ARRIVE, v.end.getGameTime() + NOTICE, v.at, v.in, ids, v.greeting != null && EndBattle.greeting() ? EndBattle.current().dragon.getId() : -1, heights));
    }

    private static void arrive(Voyage v) {
        breach(v.end, v.at, v.in, v.count, v.t);
        for (Rider r : v.riders) out(r.player, v.end, v.at, v.in, r.slot, v.count, r.land, v.t, v.greeting != null);
        if (v.t < PlungeGeometry.arrive(v.count)) return;
        // (Nothing to say; or the fight was called off meanwhile.)
        if (v.greeting == null || !EndBattle.greeting()) { over(v); return; }
        v.part = Part.GREET;
        v.t = 0;
        for (Rider r : v.riders) r.seen = false;
        v.greeting.begin();
        v.tell(new PlungePayload(PlungePayload.GREET, v.end.getGameTime(), v.at, v.in, v.ids(), EndBattle.current().dragon.getId(), v.greeting.words()));
    }

    /** What is heard and felt of the breach over the island, {@code t} ticks after it began to tear. */
    static void breach(ServerLevel end, Vec3 at, Vec3 in, int count, int t) {
        Vec3 mouth = breachAt(at, in);
        if (t == 0) { sound(end, mouth, SoundEvents.TRIDENT_THUNDER.value(), 3, .6F); sound(end, mouth, SoundEvents.GLASS_BREAK, 4, .45F); }
        if (t == BREACH_OPEN - 4) { sound(end, mouth, SoundEvents.WARDEN_SONIC_BOOM, 3, .55F); CameraShakePayload.sendAround(end, at, 40, .3F, 14); }
        if (t == shuts(count)) sound(end, mouth, SoundEvents.BEACON_DEACTIVATE, 2.5F, .5F);
    }

    /**
     * One tick of {@code p} waiting for it, thrown out of it, coming down on {@code land} and getting back to their feet: once
     * the Dragon is seen, if the {@code titles} are to come first.
     */
    static void out(ServerPlayer p, ServerLevel end, Vec3 at, Vec3 in, int slot, int count, Vec3 land, int t, boolean titles) {
        p.fallDistance = 0;
        int into = t - PlungeGeometry.out(slot, count);
        float yaw = faces(in);
        if (into < -OUT_READY) hold(p, end, land, yaw);
        else if (into < FLIGHT) {
            Vec3 wait = waits(at, in, slot, count);
            if (into == -OUT_READY) EndBattle.place(p, end, wait, yaw, 0);
            else carry(p, into <= 0 ? wait : flies(wait, land, into / (float) FLIGHT));
            if (into == 0) {
                ArmPosePayload.show(p, ArmPose.END_SWEPT, FLIGHT);
                sound(end, wait, SoundEvents.WITHER_SHOOT, 1.2F, .6F);
            }
        } else {
            if (into == FLIGHT) {
                carry(p, land);
                ArmPosePayload.show(p, ArmPose.END_WOUNDED, titles ? PlungeGeometry.arrive(count) - t + RISE : KNELT - 6);
                sound(end, land, SoundEvents.PLAYER_BIG_FALL, 1.2F, .7F);
                CameraShakePayload.sendAround(end, land, 14, .25F, 8);
            }
            // (A client a moment behind is still on its way down.)
            if (into >= FLIGHT + LATE) hold(p, end, land, yaw);
        }
    }

    private static void greet(Voyage v) {
        for (Rider r : v.riders) { r.player.fallDistance = 0; hold(r.player, v.end, r.land, faces(v.in)); }
        // Its fight is on, or there is none after all.
        if (!EndBattle.greeting()) { over(v); return; }
        if (v.riders.stream().allMatch(r -> r.seen)) { v.greeting.skip(); over(v); }
    }

    /** It is over for everyone in it: each is on their own feet, and can move. */
    private static void over(Voyage v) {
        for (Rider r : List.copyOf(v.riders)) { settle(v, r); drop(v, r); }
        VOYAGES.remove(v);
    }

    /** {@code p}'s client has played the fall to its end, or had enough of it, or of the Dragon. */
    public static void seen(ServerPlayer p) {
        if (com.jayptucker.heroesevolved.endgame.CastOff.seen(p) || com.jayptucker.heroesevolved.endgame.Reveal.seen(p) || GreetingRehearsal.seen(p) || PlungeRehearsal.seen(p)) return;
        Rider r = rider(p.getUUID());
        if (r != null && r.through) r.seen = true;
    }

    // ------------------------------------------------------------------ where they are

    /** Kept where they are to be: put back only if they have come away from it. */
    static void hold(ServerPlayer p, ServerLevel level, Vec3 at, float yaw) {
        if (p.position().distanceToSqr(at) > .8 * .8) EndBattle.place(p, level, at, yaw, 0);
        else p.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * On the way in, and on the way out, each client moves its own player along the same path (client/hole/PlungeFilm), so
     * that nothing jerks: the server only follows. A tester's stand-in has no client: it is moved here.
     */
    static void carry(ServerPlayer p, Vec3 to) {
        p.setDeltaMovement(Vec3.ZERO);
        if (p instanceof FakePlayer) p.absMoveTo(to.x, to.y, to.z, p.getYRot(), p.getXRot());
    }

    private static Vec3 ground(ServerLevel end, Vec3 at) {
        return new Vec3(at.x, EndScenery.surface(end, (int) Math.floor(at.x), (int) Math.floor(at.z)), at.z);
    }

    /** Where they come down, and the way from there to the middle. */
    record Spot(Vec3 at, Vec3 in) {}

    /** Which way out from the middle they come down: the levellest ground of the four, for them and for what lands before them. */
    static Spot spot(ServerLevel end, int count) {
        double best = Double.MAX_VALUE;
        Spot found = null;
        for (int way : WAYS) for (int off = -8; off <= 8; off += 4) for (int nearer = 0; nearer <= 6; nearer += 3) {
            double a = Math.toRadians(way + off);
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), in = out.reverse(), at = ground(end, EndGeometry.center(0).multiply(1, 0, 1).add(out.scale(OUT - nearer)));
            List<Vec3> feet = new ArrayList<>();
            for (int slot = 0; slot < count; slot++) feet.add(lands(at, in, slot, count));
            for (int i = -2; i <= 2; i++) feet.add(stands(at, in).add(across(in).scale(i * 3)));
            double rough = 0;
            for (Vec3 f : feet) {
                double y = ground(end, f).y;
                // Where they stand together a step shows; under the Dragon it doesn't.
                rough += Math.abs(y - at.y) * (feet.indexOf(f) < count ? 4 : 1);
                // A hole in the ground, or somebody's tower.
                if (end.getBlockState(BlockPos.containing(f.x, y - .5, f.z)).isAir() || Math.abs(y - at.y) > 4) rough += 40;
            }
            // Step or none, VOLUME ONE lies behind them; and square between two towers there is only sky behind the Dragon.
            for (int i = -6; i <= 6; i += 3) {
                Vec3 f = ground(end, ChapterGeometry.place(at, in, ChapterGeometry.LETTERS, i, 0));
                rough += Math.min(8, Math.abs(f.y - at.y)) * .1 + (end.getBlockState(BlockPos.containing(f.x, f.y - .5, f.z)).isAir() ? 3 : 0);
            }
            rough += Math.abs(off) * .05 + nearer * .02;
            if (rough < best) { best = rough; found = new Spot(at, in); }
        }
        return found;
    }

    /** Wherever {@code r} is in it, they are put somewhere they can stand. */
    private static void settle(Voyage v, Rider r) {
        ServerPlayer p = r.player;
        p.fallDistance = 0;
        if (!r.through) { if (r.sweptFrom != null && p.level() == v.from) set(p, v.from, r.stood, r.yaw, r.pitch); }
        else if (p.level() == v.end && r.land != null && p.position().distanceToSqr(r.land) > 1.5 * 1.5) set(p, v.end, r.land, faces(v.in), 0);
    }
    private static void set(ServerPlayer p, ServerLevel level, Vec3 at, float yaw, float pitch) {
        EndBattle.place(p, level, at, yaw, pitch);
    }

    /** {@code r} is out of it. */
    private static void drop(Voyage v, Rider r) {
        v.riders.remove(r);
        if (v.riders.isEmpty()) VOYAGES.remove(v);
        if (r.player.hasDisconnected()) return;
        ArmPosePayload.clearIf(r.player, ArmPose.END_RESIST);
        ArmPosePayload.clearIf(r.player, ArmPose.END_SWEPT);
        PacketDistributor.sendToPlayer(r.player, PlungePayload.stop());
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ------------------------------------------------------------------ nothing hurts them, and nobody is lost

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.getServer() != null && watching(p)) event.setCanceled(true);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void strike(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && crossing(p)) event.setCanceled(true);
    }

    /** They leave in the middle of it: they are saved where they can stand. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Voyage v = of(p.getUUID());
        Rider r = rider(p.getUUID());
        if (v == null || r == null) return;
        Vec3 at = r.through ? r.land : r.sweptFrom == null ? p.position() : r.stood;
        p.absMoveTo(at.x, at.y, at.z, p.getYRot(), 0);
        p.fallDistance = 0;
        v.riders.remove(r);
        if (v.riders.isEmpty()) VOYAGES.remove(v);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { clear(); }

    /** Ends every one of them where they can stand (the server stops; tests; the console's reset). */
    public static void clear() {
        for (Voyage v : List.copyOf(VOYAGES)) over(v);
        VOYAGES.clear();
    }
}
