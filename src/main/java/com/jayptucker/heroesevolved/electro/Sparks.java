package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.vibe.BreachVoiceRoutes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Electrokinesis's hidden techniques ({@link Techniques}): the ones that wait for a moment. (Tightrope is {@link HighWire}'s
 * and Merry-Go-Round is the line's own.)
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Sparks {
    private static final int SHUFFLE = 100, CHARGED = 200, SPEAR_STANDS = 1200, KITE_AGAIN = 1200;

    private static final class Fuzzy { int shuffled; long until = -1000; Vec3 was; ServerPlayer p; }
    /** A crooked spear of glass, standing where the strike went into the sand. */
    private record Spear(ServerLevel level, Vec3 at, long until, long[] shown) {}

    private static final Map<UUID, Fuzzy> FUZZY = new HashMap<>();
    private static final List<Spear> SPEARS = new ArrayList<>();
    private static final Set<UUID> CARRIES = new HashSet<>();
    private static final Map<UUID, Long> KITES = new HashMap<>();

    private Sparks() {}

    private static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.ELECTROKINESIS_ID, technique); }
    private static boolean mine(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.ELECTROKINESIS_ID) && p.isAlive() && !p.isSpectator(); }

    // ---- Merry-Go-Round

    /** The last foe on the line was the first as well. */
    static void merryGoRound(ServerPlayer p) { find(p, "merry_go_round"); }

    // ---- Bad Idea

    /** The circuit closed with a creeper on it. It is charged now, and it is on their side. */
    static boolean badIdea(ServerPlayer p, Creeper creeper) {
        if (!StyleHits.hostile(p, creeper)) return false;
        CompoundTag tag = creeper.saveWithoutId(new CompoundTag());
        tag.putBoolean("powered", true);
        tag.putBoolean("ignited", false);
        creeper.readAdditionalSaveData(tag);
        creeper.setSwellDir(-1);
        creeper.setTarget(null);
        Allies.take(creeper, p);
        creeper.targetSelector.removeAllGoals(goal -> true);
        creeper.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(creeper, Mob.class, 10, true, false, t -> t instanceof Enemy && !Allies.allied(creeper, t)));
        ElectroMoves.show(p, Piece.ELECTRO_JUMP, creeper.position(), Casts.centre(creeper), 1, creeper);
        ElectroMoves.sound(p, creeper.position(), SoundEvents.CREEPER_PRIMED, 1, 1.6F);
        find(p, "bad_idea");
        return true;
    }
    @SubscribeEvent
    public static void hunts(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Creeper creeper && event.getNewAboutToBeSetTarget() != null && Allies.taken(creeper) && Allies.allied(creeper, event.getNewAboutToBeSetTarget())) event.setNewAboutToBeSetTarget(null);
    }

    // ---- Kite Day and Carpet Shock

    private static void kite(ServerPlayer p, long now) {
        // Held up: they are looking at the sky, with one in either hand.
        if (!p.getMainHandItem().is(Items.LIGHTNING_ROD) && !p.getOffhandItem().is(Items.LIGHTNING_ROD)) return;
        ServerLevel level = p.serverLevel();
        if (!level.isThundering() || !level.isRainingAt(p.blockPosition().above()) || p.getXRot() > -35 || now < KITES.getOrDefault(p.getUUID(), -1000L)) return;
        KITES.put(p.getUUID(), now + KITE_AGAIN);
        find(p, "kite_day");
        ElectroService.skyBolt(p, p.position(), 28, 1, 0);
        ElectroService.thunder(level, p.position(), 1);
        ElectroService.absorbLightning(p);
        Rungs.RUNGS.glow(p, 1);
        ElectroMoves.pose(p, ArmPose.ELECTRO_CALL, 24);
    }

    private static void shuffle(ServerPlayer p, long now) {
        Fuzzy f = FUZZY.get(p.getUUID());
        BlockState under = p.serverLevel().getBlockState(p.getOnPos()), in = p.serverLevel().getBlockState(p.blockPosition());
        boolean wool = p.onGround() && (under.is(BlockTags.WOOL) || in.is(BlockTags.WOOL_CARPETS) || under.is(BlockTags.WOOL_CARPETS));
        if (f == null) { if (!wool) return; FUZZY.put(p.getUUID(), f = new Fuzzy()); f.p = p; }
        // Feet that never leave the carpet: a walk or a crouch, not a run.
        if (wool && f.was != null && !p.isSprinting() && p.position().distanceToSqr(f.was) > .0004) f.shuffled++;
        f.was = p.position();
        if (now < f.until) { if (now % 12 == 0) { Vec3 hand = ElectroMoves.hand(p); ElectroMoves.show(p, Piece.ELECTRO_LOADED, hand, hand, .7, p); } }
        else if (f.shuffled >= SHUFFLE) {
            f.until = now + CHARGED; f.shuffled = 0;
            ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ZAP.get(), .5F, 1.7F);
            ElectroMoves.say(p, "electro.heroesevolved.fuzzy");
        } else if (!wool) FUZZY.remove(p.getUUID());
    }

    /** One finger. */
    private static boolean touch(ServerPlayer p, LivingEntity t) {
        Fuzzy f = FUZZY.get(p.getUUID());
        if (f == null || p.serverLevel().getGameTime() >= f.until || !mine(p)) return false;
        FUZZY.remove(p.getUUID());
        find(p, "carpet_shock");
        ElectroMoves.show(p, Piece.ELECTRO_ARC, ElectroMoves.hand(p), Casts.centre(t), 1, null);
        ElectroMoves.pose(p, ArmPose.ELECTRO_POINT, 12);
        ElectroMoves.sound(p, t.position(), ModSounds.ELECTRO_ZAP.get(), 1, 1.3F);
        if (StyleHits.hostile(p, t)) ElectroService.shock(p, t, ElectroMoves.damage(p, 3 * ElectroGeometry.BOLT));
        StyleHits.shove(t, new Vec3(0, .42, 0));
        return true;
    }
    @SubscribeEvent public static void attack(AttackEntityEvent event) {
        if (!FUZZY.isEmpty() && event.getEntity() instanceof ServerPlayer p && event.getTarget() instanceof LivingEntity t && touch(p, t)) event.setCanceled(true);
    }
    @SubscribeEvent public static void poke(PlayerInteractEvent.EntityInteract event) {
        if (!FUZZY.isEmpty() && event.getEntity() instanceof ServerPlayer p && event.getTarget() instanceof LivingEntity t && touch(p, t)) event.setCanceled(true);
    }

    // ---- Fulgurite

    /** A strike came down on sand: where it went in there is a spear of glass. */
    static void fulgurite(ServerPlayer p, Vec3 at, BlockPos floor) {
        BlockState state = p.serverLevel().getBlockState(floor);
        if (!state.is(BlockTags.SAND) && !state.is(net.minecraft.world.level.block.Blocks.SANDSTONE) || SPEARS.size() > 12) return;
        SPEARS.add(new Spear(p.serverLevel(), at, p.serverLevel().getGameTime() + SPEAR_STANDS, new long[]{-1000}));
    }
    public static boolean carrying(ServerPlayer p) { return CARRIES.contains(p.getUUID()); }

    private static void spears(MinecraftServer server) {
        for (Spear s : List.copyOf(SPEARS)) {
            long now = s.level.getGameTime();
            if (now > s.until || !s.level.hasChunkAt(BlockPos.containing(s.at))) { if (now > s.until) SPEARS.remove(s); continue; }
            if (now - s.shown[0] >= 40) { s.shown[0] = now; ElectroGeometry.show(s.level, Piece.ELECTRO_SPEAR, s.at, s.at.add(0, 1, 0), 1, null); }
            for (ServerPlayer p : s.level.players()) if (mine(p) && !carrying(p) && p.position().distanceToSqr(s.at) < 1.7 && now % 5 == 0) {
                SPEARS.remove(s);
                CARRIES.add(p.getUUID());
                ElectroMoves.flag(p, ElectroMoves.SPEAR, true);
                find(p, "fulgurite");
                ElectroMoves.sound(p, s.at, SoundEvents.GLASS_BREAK, .6F, 1.5F);
                ElectroMoves.say(p, "electro.heroesevolved.spear");
                break;
            }
        }
    }

    /** Chain Lightning with the spear in hand throws it. Where it lands is on the line. */
    static boolean throwSpear(ServerPlayer p) {
        if (!CARRIES.remove(p.getUUID())) return false;
        ElectroMoves.flag(p, ElectroMoves.SPEAR, false);
        ElectroMoves.pose(p, ArmPose.ELECTRO_CAST, 14);
        ElectroMoves.sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), 1, 1.1F);
        Casts.start(new Thrown(p));
        return true;
    }
    static final class Thrown extends ElectroMoves.Current {
        private Vec3 at, v;
        Thrown(ServerPlayer p) { super(p); at = ElectroMoves.hand(p); v = p.getLookAngle().scale(1.9); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            Vec3 next = at.add(v);
            if (!level.hasChunkAt(BlockPos.containing(next))) return false;
            BlockHitResult wall = level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            LivingEntity foe = StyleHits.firstInTube(p, at, v.normalize(), at.distanceTo(wall.getLocation()), .5, false);
            ElectroMoves.show(p, Piece.ELECTRO_SPEAR, at, at.add(v), 2, null);
            if (foe == null && wall.getType() == HitResult.Type.MISS) { at = next; v = v.add(0, -.035, 0); return age < 60; }
            Vec3 hit = foe != null ? Casts.centre(foe) : wall.getLocation();
            if (foe != null) { ElectroService.shock(p, foe, ElectroMoves.damage(p, 2 * ElectroGeometry.BOLT)); if (Circuit.link(p, foe, 1, true)) Circuit.link(p, foe, 1, true); }
            for (LivingEntity t : StyleHits.foes(p, hit, 3.5)) if (t != foe) { ElectroMoves.show(p, Piece.ELECTRO_ARC, hit, Casts.centre(t), .8, null); Circuit.link(p, t, 1, true); }
            ElectroMoves.show(p, Piece.ELECTRO_PULSE, hit, hit, 3, null);
            ElectroMoves.sound(p, hit, SoundEvents.GLASS_BREAK, 1.2F, .9F);
            ElectroMoves.sound(p, hit, ModSounds.ELECTRO_BOLT.get(), .8F, 1.2F);
            ElectroService.flashLight(level, hit, 4);
            return false;
        }
    }

    // ---- Party Line

    /** Two of them on the same rail, fence or cable hear each other along it, however long it is. */
    private static void partyLine(MinecraftServer server) {
        Map<ServerPlayer, BlockPos> on = new HashMap<>();
        for (var pool : Rungs.RUNGS.pools()) if (mine(pool.player)) { BlockPos at = Conduction.touching(pool.player); if (at != null) on.put(pool.player, at); }
        Map<UUID, List<BreachVoiceRoutes.Route>> routes = new HashMap<>();
        if (on.size() > 1) {
            List<ServerPlayer> all = List.copyOf(on.keySet());
            for (int i = 0; i < all.size(); i++) for (int j = i + 1; j < all.size(); j++) {
                ServerPlayer a = all.get(i), b = all.get(j);
                if (a.level() != b.level() || !Allies.allied(a, b) || a.distanceToSqr(b) < 400 || !joined(a.serverLevel(), on.get(a), on.get(b))) continue;
                find(a, "party_line"); find(b, "party_line");
                hears(routes, a, b); hears(routes, b, a);
            }
        }
        BreachVoiceRoutes.wires(routes);
    }
    private static void hears(Map<UUID, List<BreachVoiceRoutes.Route>> routes, ServerPlayer speaker, ServerPlayer listener) {
        Vec3 ear = listener.getEyePosition(), out = speaker.getEyePosition().subtract(ear);
        routes.computeIfAbsent(speaker.getUUID(), id -> new ArrayList<>()).add(new BreachVoiceRoutes.Route(listener.getUUID(), ear.add(out.normalize().scale(2)), 2, out.length()));
    }
    /** Whether one run of metal goes from {@code a} to {@code b}: nearest first, so a long rail is followed and a big floor isn't all walked. */
    private static boolean joined(ServerLevel level, BlockPos a, BlockPos b) {
        var open = new java.util.PriorityQueue<BlockPos>(java.util.Comparator.comparingDouble(at -> at.distSqr(b)));
        Set<BlockPos> seen = new HashSet<>();
        open.add(a); seen.add(a);
        while (!open.isEmpty() && seen.size() < 6000) {
            BlockPos at = open.poll();
            if (at.distManhattan(b) <= 1) return true;
            for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 1, 1))) {
                if (seen.contains(near) || !level.hasChunkAt(near) || !Conduction.conductive(level.getBlockState(near))) continue;
                BlockPos next = near.immutable();
                seen.add(next); open.add(next);
            }
        }
        return false;
    }

    // ----

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (var pool : Rungs.RUNGS.pools()) { ServerPlayer p = pool.player; if (!mine(p)) continue; kite(p, now); shuffle(p, now); }
        if (!SPEARS.isEmpty()) spears(server);
        if (now % 40 == 7) partyLine(server);
    }
    static void forget(ServerPlayer p) { FUZZY.remove(p.getUUID()); CARRIES.remove(p.getUUID()); KITES.remove(p.getUUID()); }
    static void clear() { FUZZY.clear(); SPEARS.clear(); CARRIES.clear(); KITES.clear(); BreachVoiceRoutes.wires(Map.of()); }
}
