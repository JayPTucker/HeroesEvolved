package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/** What the four branches of Worldwalking's tree do: the moves that go on a key, and the passives the other classes ask about. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class WorldwalkingNodes {
    public static final int IAIDO_STILL = 40, HELD_TOGETHER_EVERY = 2400, UNBROKEN_TICKS = 400;

    private static final class State {
        ServerPlayer p;
        /** Standing still with every shard home since (Iaido), and whether that is drawn. */
        long stillSince; Vec3 still = Vec3.ZERO; boolean ready;
        /** Whether the first cut of a full edge is still owed, and when Held Together and Unbroken last saved them. */
        boolean owed = true;
        long heldAt = -100_000, handUntil = -1000;
        UUID hand;
        /** Thin ground (the last look, and when they were last told), and the last bell struck. */
        boolean thin; long thinAt = -1000, toldThin = -100_000, rangAt = -1000;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();

    private WorldwalkingNodes() {}

    private static State state(ServerPlayer p) {
        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        if (s.p != p) { s.p = p; s.stillSince = Reserve.now(p); s.still = p.position(); }
        return s;
    }

    // ---- The moves on a key

    static boolean canUse(ServerPlayer p, String node) {
        return switch (node) {
            case "splinter" -> { boolean any = StyleHits.aimed(p, 24, 1) != null; if (!any) say(p, "worldwalking.heroesevolved.no_foe"); yield any && !SHARDS.spent(p); }
            case "take_a_hand" -> { boolean any = friend(p) != null; if (!any) say(p, "worldwalking.heroesevolved.no_friend"); yield any; }
            default -> !SHARDS.spent(p);
        };
    }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "splinter" -> splinter(p);
            case "take_a_hand" -> takeAHand(p);
            case "pocket" -> Pocket.open(p);
            case "skip" -> { Heartbeat.skip(p, 8, 20); SHARDS.crack(p, 0); SHARDS.crack(p, 1); pose(p, ArmPose.WW_SKIP, 16); yield true; }
            default -> false;
        };
    }

    /** Splinter: a shard thrown into a foe stays there, a seam that goes wherever they go. */
    private static boolean splinter(ServerPlayer p) {
        LivingEntity foe = StyleHits.aimed(p, 24, 1);
        if (foe == null) return false;
        int shard = SHARDS.send(p);
        if (shard == Shards.BROKE) return true;
        pose(p, ArmPose.WW_THROW, 12);
        draw(p);
        Vec3 from = WorldwalkingService.hand(p, true);
        int ticks = Math.max(3, (int) Math.ceil(from.distanceTo(Casts.centre(foe)) / THROW_SPEED));
        show(p, Piece.WW_THROW, from, Casts.centre(foe), 1, foe, ticks);
        sound(p, from, SoundEvents.TRIDENT_THROW.value(), .9F, 1.6F);
        Casts.start(later(p, ticks, () -> {
            if (!foe.isAlive()) { SHARDS.home(p, shard); return; }
            strike(p, foe, damage(p, 3), p.getEyePosition());
            Seams.Seam s = Seams.open(p, new Vec3(0, .1, 0), upright(p), 1.7, .4, false, shard, SEAM_TICKS);
            Seams.pinTo(s, foe);
        }));
        return true;
    }

    static ServerPlayer friend(ServerPlayer p) {
        return Casts.friends(p, p.position(), 4.5, false).stream().filter(f -> f instanceof ServerPlayer).map(f -> (ServerPlayer) f)
                .max(java.util.Comparator.comparingDouble(f -> Casts.centre(f).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle()))).orElse(null);
    }
    /** Take a Hand: for the next ten seconds the friend you took hold of breaks apart with you. */
    private static boolean takeAHand(ServerPlayer p) {
        ServerPlayer friend = friend(p);
        if (friend == null) return false;
        State s = state(p);
        s.hand = friend.getUUID(); s.handUntil = Reserve.now(p) + 200;
        pose(p, ArmPose.WW_HAND, 20);
        show(p, Piece.WW_HAND, WorldwalkingService.hand(p, false), Casts.centre(friend), 1, friend, 20);
        sound(p, friend.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.2F);
        say(friend, "worldwalking.heroesevolved.hand");
        return true;
    }
    /** Who breaks apart with {@code p} now. */
    static List<ServerPlayer> hand(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null || s.hand == null || Reserve.now(p) > s.handUntil) return List.of();
        return p.serverLevel().getPlayerByUUID(s.hand) instanceof ServerPlayer f && f.isAlive() && f.distanceToSqr(p) < 64 && Allies.allied(p, f) ? List.of(f) : List.of();
    }

    // ---- Blade

    /** Full Edge: with every shard home, the first cut is a critical hit. */
    static boolean sharp(ServerPlayer p) {
        State s = state(p);
        boolean sharp = has(p, "full_edge") && s.owed && SHARDS.home(p) >= SHARDS.count(p) || SHARDS.unbroken(p);
        s.owed = false;
        return sharp;
    }
    /** Iaido: still for two seconds with every shard home; the next cut spends it. */
    static boolean iaido(ServerPlayer p) {
        State s = state(p);
        boolean ready = s.ready;
        s.ready = false; s.stillSince = Reserve.now(p);
        if (ready) flag(p, LOADED, false);
        return ready && has(p, "iaido");
    }
    /** Clean Cut: arrows, fireballs and thrown things a cut passes through are split in two. */
    static void split(ServerPlayer p, Vec3 at, double radius) {
        if (!has(p, "clean_cut")) return;
        for (Projectile shot : Shots.near(p, at, radius)) {
            show(p, Piece.WW_SPLIT, shot.position(), shot.position().add(shot.getDeltaMovement()), 1, null, shot.getId());
            sound(p, shot.position(), SoundEvents.SHIELD_BREAK, .7F, 1.7F);
            shot.discard();
        }
    }
    /** Crossing Cuts: two seams that cross burst like glass as they are sheathed. */
    static void crossing(ServerPlayer p, List<Seams.Seam> seams) {
        if (!has(p, "crossing_cuts")) return;
        for (int i = 0; i < seams.size(); i++) for (int j = i + 1; j < seams.size(); j++) {
            Seams.Seam a = seams.get(i), b = seams.get(j);
            Vec3 at = WorldwalkingGeometry.crossing(a.at().subtract(a.along.scale(a.length / 2)), a.at().add(a.along.scale(a.length / 2)), b.at(), b.along, b.length, b.width + a.width * .6, false);
            if (at == null) continue;
            show(p, Piece.WW_BURST, at, at.add(0, 1, 0), 3.2, null, p.getRandom().nextInt(900));
            sound(p, at, SoundEvents.GLASS_BREAK, 1.6F, .6F);
            shake(p, at, 12, .25F, 6);
            for (LivingEntity t : StyleHits.foes(p, at, 3.2)) { strike(p, t, damage(p, 5), at); Casts.move(t, Casts.centre(t).subtract(at).normalize().scale(.6).add(0, .25, 0)); }
        }
    }

    // ---- Walker

    /** Slip Free: nothing holds a body that has come apart. */
    static void slip(ServerPlayer p) {
        if (!has(p, "slip_free")) return;
        Captives.free(p);
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN); p.removeEffect(MobEffects.LEVITATION);
        p.stopRiding(); p.makeStuckInBlock(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), new Vec3(1, 1, 1));
        com.jayptucker.heroesevolved.combat.StyleMotion.push(p, p.getDeltaMovement());
    }
    /** Into the Blow: stepping toward whoever is about to strike. */
    static boolean into(ServerPlayer p) {
        if (!has(p, "into_the_blow")) return false;
        Vec3 way = StyleHits.level(p).scale(p.zza).add(StyleHits.right(StyleHits.level(p)).scale(-p.xxa));
        if (way.lengthSqr() < .01) return false;
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 5)) if (t.position().subtract(p.position()).multiply(1, 0, 1).normalize().dot(way.normalize()) > .5) return true;
        return false;
    }
    /** Splinters: the pieces cut whoever they pass through. */
    static void splinters(ServerPlayer p, Vec3 from, Vec3 to) {
        if (!has(p, "splinters") || from.distanceToSqr(to) < .5) return;
        Vec3 a = from.add(0, 1, 0), b = to.add(0, 1, 0);
        for (LivingEntity t : StyleHits.foes(p, a.lerp(b, .5), a.distanceTo(b) * .5 + 1.5))
            if (t.getBoundingBox().inflate(.7).contains(a) || t.getBoundingBox().inflate(.7).clip(a, b).isPresent()) strike(p, t, damage(p, 3.5), a);
    }

    // ---- Old Land and Heart

    static int lasts(ServerPlayer p, int life) { return NewWorld.NETHER.equals(p.level().dimension()) ? life * 3 / 5 : life; }
    /** The flare tears at the border too: in its last days every cut opens wider, up to half as wide again. */
    static double wider(ServerPlayer p) { return NewWorld.is(p.level().dimension()) ? 1 + .5 * Math.clamp(com.jayptucker.heroesevolved.flare.FlareSky.over(p.level()).heat(), 0, 1) : 1; }
    /**
     * Whether the crossing tore the worlds thin here, so that cracks mend twice as fast: where someone came down, by a
     * heap of the End's pieces, or by Aerolite. Looked at every three seconds.
     */
    public static boolean thin(ServerPlayer p) {
        State s = state(p);
        long now = Reserve.now(p);
        if (now - s.thinAt < 60 && s.thinAt <= now) return s.thin;
        s.thinAt = now;
        boolean was = s.thin;
        s.thin = NewWorld.WORLD.equals(p.level().dimension()) && torn(p);
        if (s.thin && !was && now - s.toldThin > 6000 && SHARDS.cracked(p) > 0) { s.toldThin = now; say(p, "worldwalking.heroesevolved.thin"); }
        return s.thin;
    }
    private static boolean torn(ServerPlayer p) {
        net.minecraft.core.BlockPos here = p.blockPosition();
        for (net.minecraft.core.BlockPos at : com.jayptucker.heroesevolved.newworld.NewWorldData.get(p.getServer()).landings()) if (Math.hypot(at.getX() - here.getX(), at.getZ() - here.getZ()) < 28) return true;
        for (net.minecraft.core.BlockPos at : net.minecraft.core.BlockPos.betweenClosed(here.offset(-7, -4, -7), here.offset(7, 5, 7))) {
            var state = p.level().getBlockState(at);
            if (state.is(net.minecraft.world.level.block.Blocks.END_STONE) || state.is(com.jayptucker.heroesevolved.registry.ModBlocks.AEROLITE_ORE.get()) || state.is(com.jayptucker.heroesevolved.registry.ModBlocks.AEROLITE_BLOCK.get())) return true;
        }
        return false;
    }

    /** In Tune: a bell struck with the hilt; the shards ring with it, and two cracks close. */
    @SubscribeEvent public static void bell(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND) inTune(p, event.getPos());
    }
    @SubscribeEvent public static void bell(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getAction() == net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock.Action.START && inTune(p, event.getPos())
                && p.level().getBlockState(event.getPos()).getBlock() instanceof net.minecraft.world.level.block.BellBlock bell) bell.attemptToRing(p, p.level(), event.getPos(), p.getDirection().getOpposite());
    }
    static boolean inTune(ServerPlayer p, net.minecraft.core.BlockPos at) {
        if (!p.getMainHandItem().is(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()) || !(p.level().getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.BellBlock)
                || !com.jayptucker.heroesevolved.newpower.NewPowers.wields(p, NewPowers.WORLDWALKING)) return false;
        State s = state(p);
        long now = Reserve.now(p);
        if (now - s.rangAt < 200) return false;
        s.rangAt = now;
        Techniques.find(p, NewPowers.WORLDWALKING, "in_tune");
        if (SHARDS.cracked(p) > 0) say(p, "worldwalking.heroesevolved.in_tune");
        SHARDS.mend(p); SHARDS.mend(p);
        show(p, Piece.WW_FORM, Shards.heart(p), Shards.heart(p).add(0, 1, 0), 1.6, p, 0);
        sound(p, Vec3.atCenterOf(at), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, 1.4F);
        return true;
    }

    static boolean turns(ServerPlayer owner, Entity by) { return false; }
    static boolean twice(ServerPlayer p) { return has(p, "twice_home"); }
    /** Twice Home: the shards fly back out to where they hung, then home a second time. */
    static void twiceHome(ServerPlayer p, List<Vec3[]> hung) {
        Casts.start(later(p, HOME_TICKS + 3, () -> {
            int i = 0;
            for (Vec3[] h : hung) {
                if (i >= SHARDS.count(p)) break;
                int shard = i++;
                Vec3 at = h[0];
                show(p, Piece.WW_THROW, Shards.heart(p), at, 1, null, 4);
                Casts.start(later(p, 5, () -> {
                    for (LivingEntity t : StyleHits.foes(p, at, 1.4)) strike(p, t, damage(p, 2.5), Shards.heart(p));
                    Sheathe.fly(p, at, shard, new HashSet<>(), null);
                }));
            }
        }));
    }
    /** Drag: a shard hooks whoever it goes through and hauls them along to the bearer. */
    static void drag(ServerPlayer p, LivingEntity t) {
        if (has(p, "drag") && !Casts.boss(t)) Casts.move(t, p.position().subtract(t.position()).multiply(1, 0, 1).scale(.24).add(0, .3, 0));
    }
    static double mending(ServerPlayer p, boolean full) { return (full && has(p, "steady_beat") ? 2 : 1) * (thin(p) ? 2 : 1); }

    /** What standing in or by a seam does, each tick. */
    static void seam(Seams.Seam s, long now) {
        ServerPlayer p = s.owner;
        if (now % 4 == 0 && !s.flat && !s.door && s.on == null && s.age() > 8 && has(p, "keen_seam"))
            for (LivingEntity t : StyleHits.foes(p, s.at(), s.length / 2 + 1)) {
                if (s.distance(Casts.centre(t)) > s.width + t.getBbWidth() * .5 + .15 || t.getDeltaMovement().horizontalDistanceSqr() < .0004) continue;
                Long last = s.cut.get(t.getUUID());
                if (last != null && now - last < 24) continue;
                strike(p, t, damage(p, 2), s.at());
                if (last != null) Captives.hold(p, t, Captives.How.HELD, 14);
                s.cut.put(t.getUUID(), now);
            }
        // Old Sun: the evening's light through it mends whoever stands in it.
        if (now % 40 == 0 && has(p, "old_sun")) for (LivingEntity f : Casts.friends(p, s.at(), 3.2, true)) if (f.getHealth() < f.getMaxHealth()) {
            f.heal(1);
            show(p, Piece.WW_WARM, Casts.centre(f), s.at(), 1, f);
        }
    }

    // ---- Kept from breaking, and from dying

    /** Unbroken: once a day, the cut that would break them closes every crack instead. */
    static boolean unbroken(ServerPlayer p) {
        long day = p.serverLevel().getServer().overworld().getDayTime() / 24000;
        // Kept with what a Worldwalker keeps, so leaving the world and coming back doesn't give a second one.
        WalkerData data = WalkerData.get(p.getServer());
        if (!has(p, "unbroken") || data.of(p.getUUID()).unbroken == day) return false;
        data.of(p.getUUID()).unbroken = day;
        data.setDirty();
        SHARDS.mendAll(p);
        SHARDS.set(p).unbrokenUntil = Reserve.now(p) + UNBROKEN_TICKS;
        flag(p, UNBROKEN, true);
        Casts.start(later(p, UNBROKEN_TICKS, () -> flag(p, UNBROKEN, false)));
        show(p, Piece.WW_FORM, Shards.heart(p), Shards.heart(p).add(0, 1, 0), 2, p, 0);
        sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, 1, 1.5F);
        say(p, "worldwalking.heroesevolved.unbroken");
        return true;
    }

    /** Held Together: a blow that would kill breaks them into shards instead, and they re-form at their nearest seam. */
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void dying(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() < p.getHealth() + p.getAbsorptionAmount() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !NewPowers.wields(p, NewPowers.WORLDWALKING) || !has(p, "held_together") || SHARDS.spent(p)) return;
        State s = state(p);
        if (Reserve.now(p) - s.heldAt < HELD_TOGETHER_EVERY) return;
        s.heldAt = Reserve.now(p);
        event.setNewDamage(0);
        Vec3 from = p.position();
        Seams.Seam near = Seams.of(p).stream().filter(x -> !x.door).min(java.util.Comparator.comparingDouble(x -> x.at().distanceToSqr(from))).orElse(null);
        Vec3 to = near == null ? null : StepAside.stand(p, near.at(), p.getLookAngle());
        if (to == null) to = from;
        Vec3 there = to;
        p.setHealth(Math.max(p.getHealth(), 8));
        flag(p, PIECES, true);
        com.jayptucker.heroesevolved.combat.StyleMotion.evade(p, 24);
        show(p, Piece.WW_SCATTER, from, there, 1, p, 12);
        sound(p, from, SoundEvents.GLASS_BREAK, 1.5F, .6F);
        SHARDS.crackAll(p);
        Casts.start(later(p, 2, () -> { p.setHealth(Math.max(p.getHealth(), 8)); net.minecraft.world.phys.Vec3 at = there; StyleHits.blink(p, at); }));
        Casts.start(later(p, 12, () -> { flag(p, PIECES, false); p.setHealth(Math.max(p.getHealth(), 8)); sound(p, there, SoundEvents.AMETHYST_CLUSTER_PLACE, 1.2F, 1); }));
        say(p, "worldwalking.heroesevolved.held_together");
    }

    /** Short Fall: stepping aside just before the ground, you land in pieces. */
    @SubscribeEvent public static void fall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getDistance() < 4 || !NewPowers.wields(p, NewPowers.WORLDWALKING)) return;
        if (!flagged(p, PIECES)) return;
        event.setCanceled(true);
        Techniques.find(p, NewPowers.WORLDWALKING, "short_fall");
    }

    static void tick(MinecraftServer server) {
        Pocket.tick(server);
        for (Reserve.Pool pool : SHARDS.pools()) {
            ServerPlayer p = pool.player;
            State s = state(p);
            if (SHARDS.full(p)) { if (!Casts.all(DrawingCut.Cut.class).stream().anyMatch(c -> c.p == p)) s.owed = true; }
            if (!has(p, "iaido")) continue;
            boolean still = p.position().distanceToSqr(s.still) < .002 && SHARDS.full(p) && !SHARDS.spent(p);
            s.still = p.position();
            if (!still) { s.stillSince = Reserve.now(p); if (s.ready) { s.ready = false; flag(p, LOADED, false); } }
            else if (!s.ready && Reserve.now(p) - s.stillSince >= IAIDO_STILL) { s.ready = true; flag(p, LOADED, true); sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1.8F); }
        }
    }

    static void forget(ServerPlayer p) { STATES.remove(p.getUUID()); }
    static void clear() { STATES.clear(); }
}
