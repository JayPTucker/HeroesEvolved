package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.Meridian;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.combat.MobScaling;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * The run up out of Noonday's hall to the top of its tower (docs/volume-two-chapter-one.md, "The ending", 2): every lamp out,
 * the light in the shaft, Endborn stepping out of the dark to hold them there, and the Bureau's guards fighting both.
 * <ul>
 *   <li><b>Any way up counts</b>: the stairs, the air, the wall, a fold. Nobody has to be beaten; they have to be got past.</li>
 *   <li><b>Nobody can be too late.</b> It is past the red when the first of them is at the iron door, never before, and it
 *   waits for the rest of them there.</li>
 *   <li><b>Nobody dies in it.</b> A fall or a last blow puts them back at the last stairs they got to ({@link TowerGeometry#STAIRS}).</li>
 *   <li>In the reactor's own room no power answers ({@link #drowned}, asked by {@code dampener/Dampening}).</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LastRun {
    /** How many of them are out at once; how near a lamp has to be to burst; how long it flares first. */
    private static final int OUT_AT_ONCE = 3;
    /** How long a lamp burns brighter and brighter before its glass goes. */
    static final int FLARES = 9;
    private static final double LAMP = 5.2;
    /** A fall that would do this much is one they don't walk away from. */
    private static final float FELL = 5;

    /** The reactor's room, in the world, while its light drowns whatever is in it; null when it doesn't. */
    private static @Nullable AABB room;
    /** The first of them is at the door: every needle is past the red. */
    private static boolean past;
    /** The last stairs each of them got to. */
    private static final Map<UUID, Integer> BEST = new HashMap<>();
    /** Which of {@link TowerGeometry#STEP_OUT} have been used, and who came out of them. */
    private static final Set<Integer> USED = new HashSet<>();
    private static final List<EndbornEntity> THEY = new ArrayList<>();
    /** Lamps about to burst, and those that have. */
    private static final Map<BlockPos, Integer> FLARING = new HashMap<>();
    private static final Set<BlockPos> BURST = new HashSet<>();

    private LastRun() {}

    /** Whether it is on: from the hall going dark to the door shutting. */
    static boolean running() { return room != null; }
    static boolean past() { return past; }

    /**
     * Whether {@code e} is in the reactor's room with its light on it, where no power works. Asked every time a power is used
     * anywhere, so it is one comparison unless the story is there.
     */
    public static boolean drowned(Entity e) {
        AABB in = room;
        return in != null && in.contains(e.position()) && e.level() instanceof ServerLevel world && world.dimension().equals(NewWorld.WORLD);
    }

    /** The lamps have gone out: they can run. */
    static void begin(ServerLevel world, Site site) {
        over();
        room = new AABB(TowerGeometry.at(site, new Vec3(ROOM_X0 - .6, FLOOR - 1, ROOM_Z0 - .5)), TowerGeometry.at(site, new Vec3(ROOM_X1 + .5, ROOM_TOP, ROOM_Z1 + .5)));
        for (ServerPlayer p : there(world, site)) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.noonday.run").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
    /** Nothing of it is left. */
    static void over() {
        room = null;
        past = false;
        for (EndbornEntity e : THEY) if (e.isAlive() && !e.isRemoved()) e.away();
        THEY.clear();
        USED.clear();
        BEST.clear();
        FLARING.clear();
        BURST.clear();
    }

    /** Everybody in the place who is running. */
    private static List<ServerPlayer> there(ServerLevel world, Site site) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : world.players()) if (p.isAlive() && !p.isSpectator() && NoonTower.off(site, p.position()) < 6) out.add(p);
        return out;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!Reborn.at(server, Beat.RUN)) { if (room != null) over(); return; }
        ServerLevel world = NewWorld.world(server);
        Site site = Noonday.site(server);
        if (world == null || site == null) return;
        // (The server was stopped in the middle of it: it is still on.)
        if (room == null) begin(world, site);
        if (IronDoor.playing() || DeepHall.playing()) return;
        List<ServerPlayer> all = there(world, site);
        lamps(world, site, all);
        int t = server.getTickCount();
        for (ServerPlayer p : all) {
            Vec3 in = NoonTower.in(site, p.position());
            int at = stairs(in.x, in.y, in.z);
            if (at >= 0) BEST.merge(p.getUUID(), at, Math::max);
        }
        if (t % 5 == 1) they(world, site, all);
        if (t % 40 == 7) guards(world, site, all);
        if (t % 10 == 4) top(world, site, all);
        if (past && t % 62 == 0) world.playSound(null, BlockPos.containing(TowerGeometry.at(site, HEART)), ModSounds.NUCLEAR_SIREN.get(), SoundSource.BLOCKS, 1.4F, .8F);
    }

    // ------------------------------------------------------------------
    // Who is in the way
    // ------------------------------------------------------------------

    private static void they(ServerLevel world, Site site, List<ServerPlayer> all) {
        THEY.removeIf(e -> !e.isAlive() || e.isRemoved());
        // One nobody has near them any more has been got past.
        for (EndbornEntity e : List.copyOf(THEY)) if (all.stream().noneMatch(p -> p.distanceToSqr(e) < 30 * 30)) { e.away(); THEY.remove(e); }
        for (int i = 0; i < STEP_OUT.length && THEY.size() < OUT_AT_ONCE; i++) {
            Vec3 at = TowerGeometry.at(site, STEP_OUT[i]);
            if (USED.contains(i)) continue;
            ServerPlayer near = null;
            for (ServerPlayer p : all) if (Math.abs(p.getY() - at.y) < 6 && p.position().distanceToSqr(at) < STEPS_OUT * STEPS_OUT && !p.isCreative()) near = p;
            if (near == null || !world.noCollision(new AABB(at.x - .4, at.y + .05, at.z - .4, at.x + .4, at.y + 2.9, at.z + .4))) continue;
            USED.add(i);
            EndbornEntity e = ModEntities.ENDBORN.get().create(world);
            if (e == null) return;
            // (The one in the front hall has room for its cargo.)
            e.kind(i == 1 ? Kind.HAULER : Kind.STRIDER).ofScene();
            e.place(at, Girders.yaw(near.position().subtract(at)));
            MobScaling.keepPace(e);
            e.post(at, near);
            e.act(Act.WATCH);
            world.addFreshEntity(e);
            e.setTarget(near);
            THEY.add(e);
            SetPiecePayload.sendSeeded(world, Piece.ENDBORN_GONE, at, at.add(0, 6, 0), e.getBbHeight(), null, 0, 0);
            world.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, .6F);
        }
    }
    /** The guards nearest to them are after whoever is there, on two legs or on longer ones. */
    private static void guards(ServerLevel world, Site site, List<ServerPlayer> all) {
        List<MeridianGuard> near = DeepHall.guards(world, site).stream().filter(g -> all.stream().anyMatch(p -> p.distanceToSqr(g) < 18 * 18 && Math.abs(p.getY() - g.getY()) < 6)).toList();
        if (near.isEmpty()) return;
        List<ServerPlayer> seen = all.stream().filter(p -> near.stream().anyMatch(g -> g.hasLineOfSight(p))).toList();
        List<MeridianGuard> free = new ArrayList<>(near);
        for (EndbornEntity e : THEY) free.stream().filter(g -> g.distanceToSqr(e) < 14 * 14 && g.hasLineOfSight(e)).findFirst().ifPresent(g -> { g.setTarget(e); free.remove(g); });
        if (!seen.isEmpty()) Meridian.rouse(world, free, seen);
    }

    // ------------------------------------------------------------------
    // The lamps
    // ------------------------------------------------------------------

    /** One near somebody flares as they pass, and bursts. */
    private static void lamps(ServerLevel world, Site site, List<ServerPlayer> all) {
        NoonTower.Brush b = new NoonTower.Brush(world, site, null);
        for (Iterator<Map.Entry<BlockPos, Integer>> it = FLARING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Integer> e = it.next();
            int left = e.getValue() - 1;
            e.setValue(left);
            if (left > 0) continue;
            it.remove();
            BlockState lamp = NoonTower.lamps().get(e.getKey());
            b.set(e.getKey(), NoonTower.burst(lamp));
            Vec3 at = Vec3.atCenterOf(b.cell(e.getKey()));
            world.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 1, .75F + world.random.nextFloat() * .3F);
            world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, lamp.getLightEmission() > 0 && lamp.isSolidRender(world, b.cell(e.getKey())) ? lamp : Blocks.GLASS.defaultBlockState()), at.x, at.y, at.z, 22, .35, .35, .35, .12);
        }
        if (all.isEmpty() || world.getGameTime() % 3 != 0) return;
        for (ServerPlayer p : all) {
            Vec3 in = NoonTower.in(site, p.getEyePosition());
            // (Standing where they were put, with nobody running yet, they are only dark.)
            if (p.getDeltaMovement().horizontalDistanceSqr() < 1e-4 && p.xo == p.getX() && p.zo == p.getZ()) continue;
            BlockPos next = null;
            double best = LAMP * LAMP;
            for (Map.Entry<BlockPos, BlockState> e : NoonTower.lamps().entrySet()) {
                double d = Vec3.atCenterOf(e.getKey()).distanceToSqr(in);
                if (d >= best || BURST.contains(e.getKey()) || !world.getBlockState(b.cell(e.getKey())).equals(NoonTower.dim(e.getValue()).rotate(site.turn()))) continue;
                best = d;
                next = e.getKey();
            }
            if (next == null) continue;
            BURST.add(next);
            FLARING.put(next, FLARES);
            BlockState lamp = NoonTower.lamps().get(next);
            b.set(next, lamp);
            Vec3 at = Vec3.atCenterOf(b.cell(next));
            SetPiecePayload.sendSeeded(world, Piece.LAMP_BURSTS, at, at.add(0, 1, 0), lamp.isSolidRender(world, b.cell(next)) ? 1 : .6F, null, 0, lamp.is(Blocks.SEA_LANTERN) ? 0 : 1);
            world.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, .5F, 1.8F);
        }
    }

    // ------------------------------------------------------------------
    // Back at the last stairs
    // ------------------------------------------------------------------

    private static boolean runs(ServerPlayer p) {
        if (room == null || p.level() != NewWorld.world(p.server) || IronDoor.playing() || DeepHall.playing()) return false;
        Site site = Noonday.site(p.server);
        return site != null && NoonTower.off(site, p.position()) < 10;
    }
    private static void back(ServerPlayer p) {
        Site site = Noonday.site(p.server);
        if (site == null) return;
        int last = BEST.getOrDefault(p.getUUID(), 0);
        Vec3 to = TowerGeometry.at(site, STAIRS[last]), look = TowerGeometry.at(site, last + 1 < STAIRS.length ? STAIRS[last + 1] : new Vec3(20.5, FLOOR, 60.5));
        Gathering.put(p, p.serverLevel(), to, look);
        p.clearFire();
        p.setHealth(Math.max(p.getHealth(), p.getMaxHealth() * .5F));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 50, 4, false, false));
        p.displayClientMessage(Component.translatable("reborn.heroesevolved.noonday.back").withStyle(ChatFormatting.GOLD), true);
        p.serverLevel().playSound(null, to.x, to.y, to.z, SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1, .8F);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void falls(LivingIncomingDamageEvent event) {
        if (room == null || !(event.getEntity() instanceof ServerPlayer p) || !event.getSource().is(DamageTypeTags.IS_FALL) || event.getAmount() < FELL || !runs(p)) return;
        event.setCanceled(true);
        back(p);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dies(LivingDeathEvent event) {
        if (room == null || !(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && p.getY() > p.level().getMinBuildHeight() || !runs(p)) return;
        event.setCanceled(true);
        back(p);
    }

    // ------------------------------------------------------------------
    // The top
    // ------------------------------------------------------------------

    private static void top(ServerLevel world, Site site, List<ServerPlayer> all) {
        MinecraftServer server = world.getServer();
        boolean there = all.stream().anyMatch(p -> { Vec3 in = NoonTower.in(site, p.position()); return reached(in.x, in.y, in.z); });
        if (there && !past) {
            past = true;
            new NoonTower.Brush(world, site, null).gauges(true);
            CameraShakePayload.sendAround(world, TowerGeometry.at(site, HEART), 40, .5F, 40);
            for (ServerPlayer p : all) p.displayClientMessage(Component.translatable("reborn.heroesevolved.noonday.red").withStyle(ChatFormatting.RED), true);
            NoonTower.tell(world, site);
        }
        if (!past) return;
        Vec3 door = TowerGeometry.at(site, BALCONY);
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 8; i++) spots.add(BlockPos.containing(TowerGeometry.at(site, mark(i, false, 0))));
        if (!Gathering.here(world, "door", Team.Quest.NOONDAY, door, 10, spots, Component.translatable("reborn.heroesevolved.noonday.name"), 70, "The others are at the top of the tower, and she is up there. Be there?")) return;
        List<ServerPlayer> round = Gathering.round(world, door, 12);
        if (round.isEmpty() || round.stream().anyMatch(p -> Dialogue.of(p) != null) || !Team.may(server, round, Team.Quest.NOONDAY)) return;
        IronDoor.play(world, site, round, false);
    }

    /** The console: whoever is running is at the top. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        Site site = Noonday.site(server);
        if (!Reborn.at(server, Beat.RUN) || site == null) return "Nobody is running up Noonday's tower.";
        List<ServerPlayer> all = there(world, site);
        for (int i = 0; i < all.size(); i++) Gathering.put(all.get(i), world, TowerGeometry.at(site, mark(i, false, 0)), TowerGeometry.at(site, WINDOW));
        return all.isEmpty() ? "Nobody of the story is at Noonday." : "They are at the iron door.";
    }
    static String describe() { return room == null ? "" : (past ? "past the red, waiting for them all at the iron door" : "running") + "; " + THEY.size() + " Endborn out, " + BURST.size() + " lamps burst, stairs " + BEST.values(); }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { THEY.clear(); over(); }
}
