package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.guynorman.GuyErrand;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.MainStreet;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.town.TownWay;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Main street on the night Guynorman comes up it ({@link NightCall}): its lamps, the doors he knocks at and what becomes of them, the people
 * asleep behind them, and the bell on the green.
 * <p>
 * Everything of the street that is changed is kept in {@link RebornData} as it was, so that it is put back even if the world stops in the middle.
 * The people are the town's own, in their own beds: whoever comes near wakes them, and they go where they are told, to Peter's.
 */
final class NightTown implements GuyErrand.Night {
    /** How near somebody has to come to wake them, and how near his shop they are out of it. */
    private static final double WAKES = 4.5, ARRIVED = 3.2;
    private static final float RUNS = .82F;
    /** The bell: how long after the last stroke the next one counts, so that it is a clock striking and not somebody banging on a bell. */
    static final int SOONEST = 50, LATEST = 130, SIX = 6;
    private static final double BY_BELL = 7;

    /** Somebody who has been woken: on their way, or standing there. */
    private static final class Up {
        final Villager who;
        boolean sent, in;
        Deque<Vec3> way = new ArrayDeque<>();
        double nearest = Double.MAX_VALUE;
        int stuck;
        Up(Villager who) { this.who = who; }
    }

    final ServerLevel world;
    final MainStreet street;
    final TownPlan plan;
    /** Where he goes, in this order; and which of them is Peter's. */
    final List<MainStreet.Door> doors;
    final int peters;
    final OldPeter.Shop shop;
    final BlockPos bell;
    final NightGeometry.Stage stage;
    private final Map<UUID, Up> up = new LinkedHashMap<>();
    /** The doors lying in the road, and the dead lanterns: only to be seen. */
    private final Map<Integer, List<Prop.Lying>> down = new HashMap<>();
    private final Map<BlockPos, Prop.Lying> dead = new HashMap<>();
    /** The stroke counted last, whose it was, and what the bell was doing the tick before. */
    private int strokes;
    private long last = -10_000;
    private @Nullable ServerPlayer ringer, touched;
    private int swung = -1;
    int hurt, saved;

    private NightTown(ServerLevel world, MainStreet street, TownPlan plan, List<MainStreet.Door> doors, int peters, OldPeter.Shop shop, BlockPos bell) {
        this.world = world;
        this.street = street;
        this.plan = plan;
        this.doors = doors;
        this.peters = peters;
        this.shop = shop;
        this.bell = bell;
        MainStreet.Door first = doors.getFirst(), his = doors.get(peters);
        BlockState wood = world.getBlockState(first.at());
        stage = new NightGeometry.Stage(street.view, first.at(), first.out(), wood.getBlock() instanceof DoorBlock ? wood.setValue(DoorBlock.OPEN, false) : wood, his.at(), his.out(), bell);
    }

    /** The street as it is, or null where the town, its bell or Peter's shop isn't there (or not loaded). */
    static @Nullable NightTown of(ServerLevel world) {
        MainStreet street = MainStreet.of(world);
        TownPlan plan = FirstTown.plan(world);
        OldPeter.Shop shop = OldPeter.there(world);
        if (street == null || plan == null || shop == null || !loaded(world, street)) return null;
        BlockPos bell = street.bell(world);
        if (bell == null || !(world.getBlockEntity(bell) instanceof BellBlockEntity)) return null;
        List<MainStreet.Door> every = street.doors(world);
        // (Peter's is one of them whatever stands in front of it: without it there is no night, and the story stops here for good.)
        MainStreet.Door his = every.stream().filter(d -> d.is().equals(Tour.Stop.SHOP.building)).findFirst().orElse(null);
        List<MainStreet.Door> all = new ArrayList<>(every.stream().filter(d -> d == his || d.room() >= 2 && d.down() > -20).toList());
        // The first is the house whose hall the film looks out of, across the street and farther on if there is one there; then Peter's; then whichever is nearest to where he is.
        MainStreet.Door first = his == null ? null : all.stream().filter(d -> d != his)
                .min(Comparator.comparingDouble(d -> d.sill().distanceToSqr(his.sill()) + (d.right() * his.right() < 0 ? 0 : 1e6) + (d.down() > his.down() ? 0 : 1e5))).orElse(null);
        if (first == null) return null;
        List<MainStreet.Door> round = new ArrayList<>(List.of(first, his));
        all.removeAll(round);
        while (!all.isEmpty()) {
            Vec3 from = round.getLast().sill();
            MainStreet.Door next = all.stream().min(Comparator.comparingDouble(d -> d.sill().distanceToSqr(from))).orElseThrow();
            all.remove(next);
            round.add(next);
        }
        return new NightTown(world, street, plan, List.copyOf(round), 1, shop, bell);
    }
    /** Whether all of the street is there to be read. */
    static boolean loaded(ServerLevel world, MainStreet street) {
        for (double down = -8; down <= street.view.end() + 8; down += 16) for (int side : new int[] {-20, 0, 20}) {
            Vec3 at = street.view.at(down, side, 0);
            if (!VillageTickets.there(world, Mth.floor(at.x) >> 4, Mth.floor(at.z) >> 4)) return false;
        }
        return true;
    }

    List<GuyErrand.Call> calls() {
        List<GuyErrand.Call> out = new ArrayList<>();
        for (int i = 0; i < doors.size(); i++) out.add(new GuyErrand.Call(doors.get(i).sill(), doors.get(i).way(), i == peters));
        return out;
    }

    // ------------------------------------------------------------------
    // What is changed, and put back
    // ------------------------------------------------------------------

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private void change(BlockPos at, BlockState to) {
        RebornData.get(world.getServer()).keep(at, world.getBlockState(at));
        world.setBlock(at, to, QUIET);
    }
    private static void back(ServerLevel world, BlockPos at) {
        BlockState was = RebornData.get(world.getServer()).kept(at);
        if (was != null) world.setBlock(at, was, QUIET);
    }
    /** Everything that is still changed is as it was, where it is loaded. True once nothing is left. */
    static boolean restore(ServerLevel world) {
        RebornData data = RebornData.get(world.getServer());
        // (The lower half of a door first: an upper one with nothing under it drops.)
        for (BlockPos at : data.kept().stream().sorted(Comparator.comparingInt(BlockPos::getY)).toList()) if (world.hasChunkAt(at)) back(world, at);
        return data.kept().isEmpty();
    }
    void close() {
        restore(world);
        down.values().forEach(l -> l.forEach(Entity::discard));
        dead.values().forEach(Entity::discard);
        down.clear();
        dead.clear();
        for (Up u : up.values()) if (u.who.isAlive()) { u.who.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET); u.who.getBrain().updateActivityFromSchedule(world.getDayTime(), world.getGameTime()); }
        up.clear();
    }

    /** The {@code i}th lamp of the street goes out, or comes on again. */
    void lamp(int i, boolean on) {
        BlockPos at = street.view.lamps().get(i);
        if (on) {
            Prop.Lying lantern = dead.remove(at);
            if (lantern != null) lantern.discard();
            back(world, at);
            return;
        }
        BlockState is = world.getBlockState(at), out = Aftermath.out(is);
        if (out.equals(is)) return;
        change(at, out);
        // (It still hangs there, with no light in it.)
        if (is.getBlock() instanceof LanternBlock) { Prop.Lying lantern = Prop.drop(world, Vec3.atCenterOf(at), is, new Quaternionf()); if (lantern != null) dead.put(at, lantern); }
    }
    void lamps(boolean on) { for (int i = 0; i < street.view.lamps().size(); i++) lamp(i, on); }

    // ------------------------------------------------------------------
    // The doors
    // ------------------------------------------------------------------

    @Override public void swings(int door, boolean open) {
        BlockPos at = doors.get(door).at();
        if (world.getBlockState(at).getBlock() instanceof DoorBlock block && block.isOpen(world.getBlockState(at)) != open) block.setOpen(null, world, world.getBlockState(at), at, open);
    }
    boolean broken(int door) { return down.containsKey(door); }
    /** Off its hinges, and flat on the ground outside. */
    @Override public void breaks(int door) {
        MainStreet.Door d = doors.get(door);
        BlockState low = world.getBlockState(d.at()), high = world.getBlockState(d.at().above());
        if (!(low.getBlock() instanceof DoorBlock) || !(high.getBlock() instanceof DoorBlock)) return;
        low = low.setValue(DoorBlock.OPEN, false);
        high = high.setValue(DoorBlock.OPEN, false);
        world.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, d.at(), Block.getId(low));
        sound(d.sill(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.6F, .7F);
        RebornData data = RebornData.get(world.getServer());
        data.keep(d.at(), low);
        data.keep(d.at().above(), high);
        world.setBlock(d.at().above(), Blocks.AIR.defaultBlockState(), QUIET);
        world.setBlock(d.at(), Blocks.AIR.defaultBlockState(), QUIET);
        List<Prop.Lying> lies = new ArrayList<>();
        for (int half = 0; half < 2; half++) { Prop.Lying l = Prop.drop(world, lies(d, half), half == 0 ? low : high, flat(d.out())); if (l != null) lies.add(l); }
        down.put(door, lies);
    }
    /** Where the middle of each half's cell is once the door lies on the ground, its foot toward the house. */
    private Vec3 lies(MainStreet.Door d, int half) {
        Vec3 at = d.sill().add(d.way().scale(1.3 + half));
        Vec3 on = Supper.ground(world, at);
        return new Vec3(at.x, on.y + .5 - 1 / 32D, at.z);
    }
    /** Turned over outward, a quarter round, about the way along the wall. */
    static Quaternionf flat(Direction out) {
        Vec3 way = Vec3.atLowerCornerOf(out.getNormal());
        return new Quaternionf().rotationAxis((float) Math.PI / 2, (float) way.z, 0, (float) -way.x);
    }
    /** It stands in its frame again. */
    void mends(int door) {
        List<Prop.Lying> lies = down.remove(door);
        if (lies != null) lies.forEach(Entity::discard);
        back(world, doors.get(door).at());
        back(world, doors.get(door).at().above());
    }
    void mendsAll() { for (int door : List.copyOf(down.keySet())) mends(door); }
    /** It is gone from the ground: a film has it in its hands. */
    void lifts(int door) { List<Prop.Lying> lies = down.get(door); if (lies != null) lies.forEach(Entity::discard); }

    // ------------------------------------------------------------------
    // What he asks of it
    // ------------------------------------------------------------------

    /** Down the middle of the road from one to the other; nobody walks on somebody's flower bed to get to them. */
    @Override public List<Vec3> way(Vec3 from, Vec3 to) {
        double a = street.view.down(from), b = street.view.down(to);
        if (Math.abs(a - b) < 4) return List.of(to);
        return List.of(street.view.at(a, Mth.clamp(street.view.right(from), -1.6, 1.6), 0), street.view.at(b, Mth.clamp(street.view.right(to), -1.6, 1.6), 0), to);
    }

    static final String ASKS = "Evening. Is she in? She'll be behind you.", SORRY = "No? Sorry to trouble you.", NOT_MINE = "Oh. You're not mine, are you?", WHERE = "Where was I?", LOST = "No, no. I've lost count.";
    private static final String[] COUNTS = {"One.", "Two.", "Three.", "Four.", "Five."};
    private static String words(GuyErrand.Said what) { return switch (what) { case ASKS -> ASKS; case SORRY -> SORRY; case NOT_MINE -> NOT_MINE; case WHERE_WAS_I -> WHERE; }; }
    @Override public void says(GuyErrand.Said what) { says(words(what)); }
    @Override public int lasts(GuyErrand.Said what) { return DialogueTiming.ticks(words(what)); }
    /** What he says is over his head: they are all running about, and hear it from the other end of the street. */
    void says(String line) {
        GuyFight f = GuyFight.now();
        if (f != null && f.him() != null) Shouts.talk(world, f.him(), line, DialogueTiming.ticks(line) + 40);
    }

    static final String NO = "No, Guy. She isn't here.";
    @Override public void answers(int door) {
        StoryActorEntity peter = OldPeter.actor();
        if (peter != null) Speech.say(peter, peter.speakerName(), peter.voice(), NO, false, Gathering.round(world, stage.peters(0, 0, 0), 24));
    }

    private AABB inside(MainStreet.Door d) { BoundingBox b = MainStreet.box(plan, d); return AABB.of(b); }
    @Override public List<LivingEntity> inside(int door) {
        MainStreet.Door d = doors.get(door);
        AABB box = inside(d);
        List<LivingEntity> out = new ArrayList<>(world.getEntitiesOfClass(Villager.class, box, v -> v.isAlive() && !(up.get(v.getUUID()) instanceof Up u && u.in)));
        for (ServerPlayer p : world.players()) if (p.isAlive() && !p.isSpectator() && !p.isCreative() && box.contains(p.position()) && p.position().subtract(d.sill()).dot(d.way()) < -.4) out.add(p);
        out.sort(Comparator.comparingDouble(e -> e.distanceToSqr(d.sill())));
        return out;
    }
    /** Whoever he had is on the ground outside: hurt, and with every reason to go to Peter's. */
    @Override public void letGo(LivingEntity who) {
        sound(who.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .7F);
        if (!(who instanceof Villager v)) return;
        v.setHealth(Math.min(v.getHealth(), v.getMaxHealth() * .3F));
        world.broadcastDamageEvent(v, world.damageSources().generic());
        hurt++;
        send(v, null);
    }
    @Override public @Nullable ServerPlayer rings() {
        if (ringer == null || strokes == 0 || ringer.hasDisconnected() || !ringer.isAlive() || ringer.level() != world || world.getGameTime() - last > LATEST) return null;
        return ringer.position().distanceTo(Vec3.atCenterOf(bell)) < BY_BELL ? ringer : null;
    }
    @Override public int strokes() { return strokes; }
    @Override public void carried(ServerPlayer p) { NightCall.carried(this, p); }

    // ------------------------------------------------------------------
    // The bell
    // ------------------------------------------------------------------

    /** Somebody has a hand on it: whoever it is rings it (a stroke is only known by the bell's swinging). */
    void touches(ServerPlayer p) { touched = p; }

    /** Whoever rings it for the sixth time, evenly; else null. */
    @Nullable ServerPlayer strikes(GuyErrand errand) {
        if (!(world.getBlockEntity(bell) instanceof BellBlockEntity it)) return null;
        int swings = it.shaking ? it.ticks : -1;
        boolean rung = swings >= 0 && (swung < 0 || swings < swung);
        swung = swings;
        long now = world.getGameTime(), since = now - last;
        if (!rung) {
            // Whoever has stopped ringing it hasn't told him the time.
            if (strokes > 0 && since > LATEST) loses();
            return null;
        }
        Vec3 at = Vec3.atCenterOf(bell);
        ServerPlayer by = touched != null && !touched.hasDisconnected() && touched.level() == world && touched.position().distanceTo(at) < 9 ? touched
                : world.players().stream().filter(p -> p.isAlive() && !p.isSpectator()).min(Comparator.comparingDouble(p -> p.position().distanceToSqr(at))).orElse(null);
        if (by == null) return null;
        // Too soon after the last: that isn't a clock.
        if (strokes > 0 && since < SOONEST) { last = now; loses(); return null; }
        last = now;
        ringer = by;
        if (++strokes >= SIX) return by;
        says(COUNTS[strokes - 1]);
        for (ServerPlayer p : world.players()) if (p.position().distanceToSqr(at) < 80 * 80)
            p.displayClientMessage(Component.translatable("reborn.heroesevolved.night.counts", strokes, SIX).withStyle(ChatFormatting.GOLD), true);
        errand.hears();
        return null;
    }
    private void loses() {
        boolean told = strokes > 1;
        strokes = 0;
        if (!told) return;
        says(LOST);
        for (ServerPlayer p : world.players()) if (p.position().distanceToSqr(Vec3.atCenterOf(bell)) < 80 * 80)
            p.displayClientMessage(Component.translatable("reborn.heroesevolved.night.lost").withStyle(ChatFormatting.GRAY), true);
    }
    /** Whether anybody has thought of the bell yet. */
    boolean rung() { return last > 0; }

    // ------------------------------------------------------------------
    // The people
    // ------------------------------------------------------------------

    private static final String[] WOKEN = {"What? What time is it?", "Who's that at the door?", "Is that Guy?", "It's the middle of the night!"}, GOING = {"Peter's. Right.", "I'm going, I'm going!", "Mind the step!", "Is he all right?"};

    boolean woken(Villager v) { return up.containsKey(v.getUUID()); }
    boolean sent(Villager v) { return up.get(v.getUUID()) instanceof Up u && u.sent; }
    /** Everybody asleep on this street: whose house he goes to. */
    List<Villager> people() {
        List<Villager> out = new ArrayList<>();
        List<AABB> homes = doors.stream().map(this::inside).toList();
        for (Villager v : Villages.members(world, bell)) if (homes.stream().anyMatch(b -> b.contains(v.position())) && !v.isBaby()) out.add(v);
        return out;
    }
    /** {@code v} is told to go to Peter's, by {@code by} or by what has just happened to them. False if they are on their way. */
    boolean send(Villager v, @Nullable ServerPlayer by) {
        Up u = up.computeIfAbsent(v.getUUID(), k -> new Up(v));
        if (u.sent) return false;
        if (v.isSleeping()) v.stopSleeping();
        u.sent = true;
        u.way = new ArrayDeque<>(TownWay.between(plan, v.blockPosition(), BlockPos.containing(stage.peters(1.5, 0, 0))).stream().map(b -> Vec3.atBottomCenterOf(Tour.ground(world, b))).toList());
        u.way.add(Vec3.atBottomCenterOf(shop.doorway()));
        u.way.add(room(v));
        Shouts.say(world, v, by == null ? "Help!" : GOING[Math.floorMod(v.getId(), GOING.length)], 50);
        return true;
    }
    /** A place to stand in his shop, each their own. */
    private Vec3 room(Villager v) {
        List<BlockPos> all = shop.players();
        return Vec3.atBottomCenterOf(all.isEmpty() ? shop.counter() : all.get(Math.floorMod(v.getId(), all.size())));
    }

    /** Four times a second: whoever is near them wakes them, and whoever has been told goes. */
    void walk() {
        for (Villager v : people()) if (!up.containsKey(v.getUUID()) && world.players().stream().anyMatch(p -> !p.isSpectator() && p.distanceToSqr(v) < WAKES * WAKES)) {
            up.put(v.getUUID(), new Up(v));
            if (v.isSleeping()) v.stopSleeping();
            Shouts.talk(world, v, WOKEN[Math.floorMod(v.getId(), WOKEN.length)], 70);
        }
        for (Up u : up.values()) {
            Villager v = u.who;
            if (!v.isAlive() || v.isRemoved()) continue;
            var brain = v.getBrain();
            brain.eraseMemory(MemoryModuleType.HEARD_BELL_TIME);
            brain.eraseMemory(MemoryModuleType.HIDING_PLACE);
            brain.setActiveActivityIfPossible(Activity.IDLE);
            if (!u.sent) {
                brain.eraseMemory(MemoryModuleType.WALK_TARGET);
                if (world.getNearestPlayer(v, 8) instanceof ServerPlayer p) brain.setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(p.getEyePosition()));
                continue;
            }
            if (!u.in && v.position().distanceTo(Vec3.atBottomCenterOf(shop.doorway())) < ARRIVED && u.way.size() <= 2) { u.in = true; saved++; }
            if (u.way.isEmpty()) { brain.eraseMemory(MemoryModuleType.WALK_TARGET); continue; }
            Vec3 next = u.way.peek();
            double left = Math.hypot(next.x - v.getX(), next.z - v.getZ());
            if (left < (u.way.size() > 2 ? 2.2 : 1.2)) { u.way.poll(); u.nearest = Double.MAX_VALUE; u.stuck = 0; continue; }
            brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(next, RUNS, 0));
            if (left < u.nearest - .5) { u.nearest = left; u.stuck = 0; }
            // (A stair or a crate in the way, and nobody in this street has all night.)
            else if (++u.stuck > 24) { v.teleportTo(next.x, next.y, next.z); u.stuck = 0; }
        }
    }
    /** How many of them are where he believes what he is told. */
    int safe() { return (int) up.values().stream().filter(u -> u.in).count(); }
    /** Two of them, to be seen under a lamp again. */
    List<Villager> some(int most) { return up.values().stream().filter(u -> u.in && u.who.isAlive()).map(u -> u.who).limit(most).toList(); }

    void sound(Vec3 at, SoundEvent sound, float volume, float pitch) { world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch); }

    /** Which way its knob is from the middle of a door: -1 for down the street from it, 1 for up it. */
    static int knob(BlockState door, Direction down) {
        Direction facing = door.getValue(DoorBlock.FACING), hinge = door.getValue(DoorBlock.HINGE) == DoorHingeSide.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
        return hinge == down ? 1 : -1;
    }
}
