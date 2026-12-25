package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.LandfallPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Landfall (docs/the-new-world.md): someone who crossed falls out of the new world's sky wrapped in the hole's light and
 * strikes the ground like a falling star. The server keeps the fall's clock: it watches for them reaching the ground,
 * then strikes (a crater dug round them, the ring and the dust, the boom heard far off: {@code meteor/Impact}, sparing
 * them), holds them flat in the crater while they come round ({@link NewWorldGeometry#DOWN}; shown flat to everyone by
 * {@code motion/LaidFlat}), says the narrator's lines one beat at a time, and brings down the pieces of the End that
 * came through the hole with them, the first across the sky they open their eyes on. Between the strike and their coming
 * round the volume's title plays ({@link VolumeGeometry}), and all of that waits for it. Nothing hurts them from the moment
 * they come out of the sky until they are on their feet. Their client films it ({@code client/newworld/LandfallClient}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Landfall {
    private Landfall() {}

    /** One fall, kept as the player object even outside the player list (game-test players). */
    static final class Fall {
        final ServerPlayer player;
        final ServerLevel world;
        final Vec3 aim;
        final boolean debris, lost;
        /** Ticks since it began, and how many of them they hung where it began, their game still loading the new world. */
        int ticks, hung;
        final double from;
        long struck = -1;
        /** Whether this fall laid the body flat (and so stands it up again). */
        boolean flat;
        @Nullable Vec3 at;
        final List<Vec3> pieces = new ArrayList<>();
        /** What it burns off them, or null (someone who came with nothing). */
        final @Nullable Burning burning;
        /** The console's showing (cutscene/Cutscenes): seen and heard, with nothing dug, lost, recorded or said. */
        final boolean show;
        /** No film (the fall's cutscene is off): already down, on their feet. */
        boolean quiet;
        /** How long the volume's title keeps everything after the strike waiting: {@link VolumeGeometry#TITLE}, or 0 without it. */
        int title;
        /** How long the scene in the throne room keeps everything waiting after that: {@link ThroneGeometry#LENGTH}, 0 without it, or less once they have skipped it. */
        int throne;
        /** The middle of the first town, if the title goes on to look at that ({@link TitleLand}). */
        @Nullable Vec3 town;
        /** The console's showing of the title alone, or of the scene after it. */
        boolean alone;
        /** The console's showing of the loading fall: over once they have blinked, seen clearly and rolled over to the land. */
        boolean loading;
        /** The crater a showing dug, to be put back. */
        @Nullable com.jayptucker.heroesevolved.meteor.ShownCrater crater;

        Fall(ServerPlayer player, ServerLevel world, Vec3 aim, boolean debris, boolean lost, boolean burns, boolean show) {
            this.player = player; this.world = world; this.aim = aim; this.debris = debris; this.lost = lost; this.from = player.getY();
            this.show = show;
            this.burning = burns ? new Burning(player, show) : null;
        }
    }

    private static final Map<UUID, Fall> FALLS = new HashMap<>();
    /** A piece of the End coming down at {@code piece} for {@code player}, who had left before it did: from {@code at} (game time). */
    private record Coming(ServerPlayer player, ServerLevel world, Vec3 piece, long at, boolean first) {}
    private static final List<Coming> COMING = new ArrayList<>();
    /** The pieces in the sky now, by their meteor's id: owed again if the server stops before they land. */
    private static final Map<Integer, Coming> IN_THE_SKY = new HashMap<>();
    private static @Nullable Fall last;

    /** {@code p} has just come out of the sky over {@code landing}: the fall begins. */
    static void begin(ServerPlayer p, ServerLevel world, BlockPos landing, boolean debris) {
        begin(p, world, landing, debris, false, com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.LOADING));
    }

    private static void begin(ServerPlayer p, ServerLevel world, BlockPos landing, boolean debris, boolean show, boolean loading) {
        Fall fall = fall(p, world, landing, debris, show);
        // MUSIC HOOK (the user's own cue): the fall into the new world.
        // The loading fall first, while their own game loads the land; a showing of the fall has it loaded already.
        fall.loading = show && loading;
        LandfallPayload.send(p, loading ? LandfallPayload.LOADING : LandfallPayload.FALLING, fall.aim);
        world.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 2, .6F);
    }

    private static Fall fall(ServerPlayer p, ServerLevel world, BlockPos landing, boolean debris, boolean show) {
        NewWorldData.Crossed c = NewWorldData.get(world.getServer()).crossed(p.getUUID());
        // Someone new to the server comes with nothing but what the server itself gives them: that doesn't burn.
        // Nor does anything of someone's who has fallen before.
        boolean lost = c != null && c.power() != null && com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(p).assignedPower().isEmpty();
        Fall fall = new Fall(p, world, NewWorld.ground(world, landing), debris, lost, show || c == null || !c.before() && !"newcomer".equals(c.how()), show);
        FALLS.put(p.getUUID(), fall);
        last = fall;
        TitleLand.hold(world, p.getUUID());
        com.jayptucker.heroesevolved.town.TownAhead.tell(p);
        return fall;
    }

    /** What {@code p}'s fall burns (tests, previews), or null. */
    static @Nullable Burning burning(ServerPlayer p) { Fall f = FALLS.get(p.getUUID()); return f == null ? null : f.burning; }

    /**
     * {@code p} is down in the new world with no fall to see (its cutscene is off): on the ground at their landing, with
     * everything it does to them done, and the lines and the pieces of the End still to come.
     */
    static void land(ServerPlayer p, ServerLevel world, BlockPos landing, net.minecraft.world.level.GameType mode, boolean debris) {
        world.getChunk(landing);
        Vec3 ground = NewWorld.ground(world, landing);
        p.stopRiding();
        p.ejectPassengers();
        com.jayptucker.heroesevolved.cutscene.Cutscenes.place(p, world, ground, p.getYRot(), 0);
        if (p.gameMode.getGameModeForPlayer() != mode) p.setGameMode(mode);
        Fall fall = fall(p, world, landing, debris, false);
        fall.quiet = true;
        com.jayptucker.heroesevolved.endgame.BladeWounds.up(p);
        strike(fall);
    }

    /** {@code p} is in the new world at their landing as if they had always been there: no fall, and nothing a fall does ({@link Crossing#quietly}). */
    static void setDown(ServerPlayer p, ServerLevel world, BlockPos landing, net.minecraft.world.level.GameType mode) {
        world.getChunk(landing);
        Vec3 ground = NewWorld.ground(world, landing);
        p.stopRiding();
        p.ejectPassengers();
        com.jayptucker.heroesevolved.cutscene.Cutscenes.place(p, world, ground, p.getYRot(), 0);
        if (p.gameMode.getGameModeForPlayer() != mode) p.setGameMode(mode);
        com.jayptucker.heroesevolved.endgame.BladeWounds.up(p);
        com.jayptucker.heroesevolved.town.TownAhead.tell(p);
        LandingAhead.done(p.getUUID());
        NewWorldData.get(world.getServer()).landed(p.getUUID(), BlockPos.containing(ground), world.getGameTime());
    }

    /**
     * The console showing the fall, or the volume's title or the scene after it alone, to someone (cutscene/Cutscenes): over a landing picked for
     * it, and nothing left there.
     */
    public static com.jayptucker.heroesevolved.cutscene.Rehearsal rehearsal(com.jayptucker.heroesevolved.cutscene.Cutscene scene) {
        boolean throne = scene == com.jayptucker.heroesevolved.cutscene.Cutscene.THRONE, alone = throne || scene == com.jayptucker.heroesevolved.cutscene.Cutscene.VOLUME;
        return new com.jayptucker.heroesevolved.cutscene.Rehearsal() {
            /** Ticks since they were set down where the title plays (their own game loads it in the dark), or -1. */
            private int there = -1;
            @Override public @Nullable String refuses(ServerPlayer p) { return NewWorld.world(p.getServer()) == null ? "this server has no new world" : null; }
            @Override public void set(ServerPlayer p) { LandingAhead.ready(p); }
            @Override public boolean ready(ServerPlayer p) {
                ServerLevel world = NewWorld.world(p.getServer());
                BlockPos at = LandingAhead.spot(p.getUUID());
                if (world == null || at == null) return true;
                if (there >= 0) return ++there >= LOADS;
                if (!com.jayptucker.heroesevolved.village.VillageTickets.there(world, new net.minecraft.world.level.ChunkPos(at), 3)) return false;
                if (!alone) return true;
                there = 0;
                com.jayptucker.heroesevolved.cutscene.Cutscenes.place(p, world, NewWorld.ground(world, at), p.getYRot(), 0);
                return false;
            }
            @Override public void begin(ServerPlayer p) {
                ServerLevel world = NewWorld.world(p.getServer());
                BlockPos landing = LandingAhead.take(p, world);
                com.jayptucker.heroesevolved.cutscene.Cutscenes.sunny(p);
                if (alone) { alone(p, world, landing, throne); return; }
                Crossing.drop(p, world, landing, p.gameMode.getGameModeForPlayer());
                Landfall.begin(p, world, landing, false, true, scene == com.jayptucker.heroesevolved.cutscene.Cutscene.LOADING);
            }
            @Override public boolean tick(ServerPlayer p, int t) {
                com.jayptucker.heroesevolved.cutscene.Cutscenes.sunny(p);
                Fall f = FALLS.get(p.getUUID());
                return f == null || f.loading && f.ticks - f.hung > NewWorldGeometry.EYES - LoadingGeometry.EYES_FROM - 6;
            }
            @Override public void end(ServerPlayer p) { Landfall.end(p); }
        };
    }

    /** Ticks given to a player's own game to load the land the title alone is shown on. */
    private static final int LOADS = 50;

    /** The volume's title alone, for a showing, or the scene after it: {@code p} lying in a crater dug for it at {@code landing}, as if just struck. */
    private static void alone(ServerPlayer p, ServerLevel world, BlockPos landing, boolean throne) {
        Vec3 ground = NewWorld.ground(world, landing);
        com.jayptucker.heroesevolved.cutscene.Cutscenes.place(p, world, ground, p.getYRot(), 0);
        Fall f = fall(p, world, landing, false, true);
        LandingAhead.down(p.getUUID());
        f.alone = true;
        if (throne) f.throne = ThroneGeometry.LENGTH;
        else {
            f.title = VolumeGeometry.TITLE;
            f.town = TitleLand.town(world, ground);
        }
        f.at = ground;
        // (Never before the world began: less than nothing means they are still falling.)
        f.struck = Math.max(0, world.getGameTime() - NewWorldGeometry.AFTER);
        f.crater = com.jayptucker.heroesevolved.meteor.ShownCrater.dig(world, ground, NewWorldGeometry.STRIKE);
        Grime.struck(p, true);
        p.setForcedPose(Pose.SLEEPING);
        f.flat = true;
        LandfallPayload.send(p, throne ? LandfallPayload.THRONE : LandfallPayload.TITLE, ground, f.throne);
    }

    /** Whether {@code p} is falling, or has struck within {@link NewWorldGeometry#SAFE_AFTER} (nothing hurts them). */
    public static boolean falling(ServerPlayer p) { return FALLS.containsKey(p.getUUID()); }

    /** Whether the scene in the throne room is on {@code p}'s screen, or will be as soon as the title is over. */
    public static boolean watching(ServerPlayer p) {
        Fall f = FALLS.get(p.getUUID());
        return f != null && f.throne > 0 && f.struck >= 0 && f.world.getGameTime() - f.struck < NewWorldGeometry.AFTER + f.title + f.throne;
    }
    /** {@code p} has skipped it: they come round now, and everything that waited for the rest of it waits no more. */
    public static void skipped(ServerPlayer p) {
        if (!watching(p)) return;
        Fall f = FALLS.get(p.getUUID());
        long into = f.world.getGameTime() - f.struck - NewWorldGeometry.AFTER - f.title;
        // (Before it has begun there is nothing to skip.)
        if (into >= 0) f.throne = (int) Math.min(f.throne, into + ThroneGeometry.SKIPPED);
    }

    /** Whether {@code p} has struck the ground and is still being looked after. */
    public static boolean struck(ServerPlayer p) { Fall f = FALLS.get(p.getUUID()); return f != null && f.struck >= 0; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        IN_THE_SKY.keySet().removeIf(id -> Meteors.get(id) == null);
        for (Coming c : List.copyOf(COMING)) {
            if (c.player.hasDisconnected()) { COMING.remove(c); continue; }   // still owed: they come when the player next does
            if (c.world.getServer() != server || c.world.getGameTime() < c.at) continue;
            COMING.remove(c);
            launch(c.player, c.world, c.piece, c.world.random.nextDouble() * Math.PI * 2);
            if (c.first && c.player.level() == c.world) say(c.player, "newworld.heroesevolved.debris");
        }
        if (FALLS.isEmpty()) return;
        for (Fall f : List.copyOf(FALLS.values())) {
            if (f.world.getServer() != server) continue;
            ServerPlayer p = f.player;
            if (p.hasDisconnected()) { FALLS.remove(p.getUUID()); TitleLand.done(p); stand(f); continue; }   // in the sky still, they come back to it
            if (!p.isAlive() || f.struck < 0 && p.level() != f.world) { cutShort(f); continue; }
            f.ticks++;
            p.fallDistance = 0;
            if (f.struck < 0) {
                if (f.hung == f.ticks - 1 && f.hung < NewWorldGeometry.HANG_MOST && p.getY() > f.from - NewWorldGeometry.HANG_SLIP) f.hung++;
                // Down: on the ground (the client's word), in water, at the ground the fall was aimed at, or out of time.
                boolean down = p.onGround() || p.isInWater() || p.isInLava() || p.getY() <= f.aim.y + .6 || f.ticks - f.hung >= NewWorldGeometry.FALL_MOST;
                if (f.burning != null) f.burning.tick(p.getY() - f.aim.y);
                if (down && f.ticks > 2) strike(f);
                else if (f.ticks % 4 == 0 && f.hung < f.ticks) f.world.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .6F, .5F + f.world.random.nextFloat() * .2F);
                continue;
            }
            after(f, f.world.getGameTime() - f.struck);
        }
    }

    /** Killed, or taken somewhere else by an admin: the fall is over, and they don't come out of the sky again when they next join. */
    private static void cutShort(Fall f) {
        FALLS.remove(f.player.getUUID());
        stand(f);
        LandingAhead.done(f.player.getUUID());
        // Only being shown it: nothing to mark down.
        if (f.show) { LandfallPayload.send(f.player, LandfallPayload.DONE, f.player.position()); return; }
        if (f.struck >= 0) { rest(f.player, f.world); return; }
        NewWorldData.get(f.world.getServer()).landed(f.player.getUUID(), BlockPos.containing(f.aim), f.world.getGameTime());
        LandfallPayload.send(f.player, LandfallPayload.DONE, f.player.position());
    }

    /** The pieces of the End still owed to {@code p} come down after all, one at a time. */
    private static void rest(ServerPlayer p, ServerLevel world) {
        COMING.removeIf(c -> c.player.getUUID().equals(p.getUUID()));
        List<BlockPos> owed = NewWorldData.get(world.getServer()).owed(p.getUUID());
        for (int i = 0; i < owed.size(); i++) COMING.add(new Coming(p, world, Vec3.atBottomCenterOf(owed.get(i)),
                world.getGameTime() + NewWorldGeometry.DEBRIS_FROM + (long) i * NewWorldGeometry.DEBRIS_GAP, i == 0));
    }

    /** One of the pieces owed to {@code p} starts down at {@code piece}, coming in from {@code azimuth}. */
    private static void launch(ServerPlayer p, ServerLevel world, Vec3 piece, double azimuth) {
        int id = Meteors.endChunk(world, piece, NewWorldGeometry.DEBRIS_FALL, azimuth).id();
        NewWorldData.get(world.getServer()).came(p.getUUID(), BlockPos.containing(piece));
        IN_THE_SKY.put(id, new Coming(p, world, piece, 0, false));
    }

    /** They strike. */
    private static void strike(Fall f) {
        ServerPlayer p = f.player;
        ServerLevel world = f.world;
        BlockPos column = p.blockPosition();
        // Their ground, loaded (a real player's always is; a fake player's chunk may have gone).
        world.getChunk(column.getX() >> 4, column.getZ() >> 4);
        int ground = world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        Vec3 at = new Vec3(p.getX(), Math.min(p.getY(), Math.max(ground, world.getMinBuildHeight() + 1)), p.getZ());
        f.at = at;
        f.struck = world.getGameTime();
        LandingAhead.down(p.getUUID());
        if (f.burning != null) f.burning.strike();
        // From here on the ground they hit is all over them (for a day).
        Grime.struck(p, f.show);
        // The volume's title after it, lying in the crater: not for someone already on their feet, who dug none.
        if (!f.quiet && com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.VOLUME)) f.title = VolumeGeometry.TITLE;
        // And after that, what the Endborn make of it.
        if (!f.quiet && com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.THRONE)) f.throne = ThroneGeometry.LENGTH;
        if (f.title > 0) f.town = TitleLand.town(world, at);
        if (f.town == null) TitleLand.done(p);
        if (f.show) {
            Meteors.landingSeen(world, at, NewWorldGeometry.STRIKE);
            f.crater = com.jayptucker.heroesevolved.meteor.ShownCrater.dig(world, at, NewWorldGeometry.STRIKE);
            CameraShakePayload.sendAround(world, at, 64, .9F, 40);
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked = true;
            p.setForcedPose(Pose.SLEEPING);
            f.flat = true;
            LandfallPayload.send(p, f.title > 0 ? LandfallPayload.TITLED : LandfallPayload.STRUCK, at, f.throne);
            return;
        }
        if (f.quiet) { struck(f, at); return; }
        // MUSIC HOOK (the user's own cue): the strike, and the new world's first quiet after it.
        // A falling star's landing, a little smaller, sparing the one who fell.
        Meteors.landing(world, at, p, NewWorldGeometry.STRIKE);
        CameraShakePayload.sendAround(world, at, 64, .9F, 40);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        // Down: sprawled in the crater, until they come round.
        p.setForcedPose(Pose.SLEEPING);
        f.flat = true;
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, NewWorldGeometry.DAZED + f.title + f.throne, 1, false, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, NewWorldGeometry.WEAK + f.title + f.throne, 0, false, false, true));
        // MUSIC HOOK (the user's own cue): the volume's title.
        LandfallPayload.send(p, f.title > 0 ? LandfallPayload.TITLED : LandfallPayload.STRUCK, at, f.throne);
        struck(f, at);
    }

    /** They are down at {@code at}, for the record; and the pieces of the End that came through with them are on their way. */
    private static void struck(Fall f, Vec3 at) {
        ServerPlayer p = f.player;
        ServerLevel world = f.world;
        NewWorldData.get(world.getServer()).landed(p.getUUID(), BlockPos.containing(at), world.getGameTime());
        // The pieces of the End that came through with them, each round them at its own bearing and distance.
        if (f.debris) for (int i = 0; i < NewWorldGeometry.DEBRIS; i++) {
            BlockPos piece = piece(world, at, i);
            if (piece != null) f.pieces.add(new Vec3(piece.getX() + .5, LandingSpots.height(world, piece.getX(), piece.getZ()), piece.getZ() + .5));
        }
        NewWorldData.get(world.getServer()).owe(p.getUUID(), f.pieces.stream().map(BlockPos::containing).toList());
        HeroesEvolved.LOGGER.info("{} strikes the new world at {} {} {}", p.getGameProfile().getName(), Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z));
    }

    /** Where the {@code i}th piece of the End comes down round {@code at}: on its own side of it, and on nobody's roof or head; or null if there is no such place. */
    public static @Nullable BlockPos piece(ServerLevel world, Vec3 at, int i) {
        for (int tried = 0; tried < 200; tried++) {
            // Its own side of them first, then more and more of the way round, and farther out.
            double k = tried / 200.0, a = (i + world.random.nextDouble() * (.6 + 2.4 * k)) * Math.PI * 2 / NewWorldGeometry.DEBRIS;
            double d = NewWorldGeometry.DEBRIS_NEAR + world.random.nextDouble() * (NewWorldGeometry.DEBRIS_FAR - NewWorldGeometry.DEBRIS_NEAR) * (1 + k);
            BlockPos piece = BlockPos.containing(at.x + Math.cos(a) * d, 0, at.z + Math.sin(a) * d);
            if (!com.jayptucker.heroesevolved.town.FirstTown.near(world, piece, NewWorldGeometry.DEBRIS_CLEAR) && !LandingAhead.near(world, piece, NewWorldGeometry.DEBRIS_CLEAR)) return piece;
        }
        return null;
    }

    /** {@code struck} ticks after the strike: down, the lines, the pieces of the End, and then they're on their own. */
    private static void after(Fall f, long struck) {
        ServerPlayer p = f.player;
        // Everything after the strike is timed as if the volume's title took none (before 0: it hasn't begun to matter).
        long since = struck - f.title - f.throne;
        // The title goes to the town, and what their own game is sent goes with it.
        long title = struck - NewWorldGeometry.AFTER;
        if (f.town != null && title >= 0 && title < f.title) TitleLand.play(p, f.world, f.at, f.town, title);
        else if (f.town != null && title == f.title) TitleLand.done(p);
        // What stirs in two of them, once round their body and out: as the title's lens goes over them, or while they lie there.
        if (!f.show && !f.quiet && struck == (f.title > 0 ? VolumeGeometry.OVER_BODY - com.jayptucker.heroesevolved.reborn.Stirring.When.CRATER.ticks * 2 / 5 : NewWorldGeometry.AFTER + f.throne + 6))
            com.jayptucker.heroesevolved.reborn.Stirring.crater(p);
        if (f.quiet) { /* On their feet already. */ }
        else if (since < NewWorldGeometry.SAFE_AFTER) {
            // Held flat where they lie (they may still sink into the crater as it is dug).
            p.setForcedPose(Pose.SLEEPING);
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(0, Math.min(0, v.y), 0);
            // As the film ends they lie facing where the first piece of the End will come down, so it is the first
            // thing they see across the sky when their eyes open (it comes in from beyond it: first()).
            if (since == NewWorldGeometry.AFTER - 2 && !f.pieces.isEmpty() && f.at != null) {
                Vec3 to = f.pieces.getFirst().subtract(f.at);
                float yaw = (float) (Mth.atan2(-to.x, to.z) * Mth.RAD_TO_DEG);
                p.setYRot(yaw);
                p.setYHeadRot(yaw);
                p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, 8);
            }
        } else if (since == NewWorldGeometry.SAFE_AFTER) {
            stand(f);
            if (!f.show) say(p, com.jayptucker.heroesevolved.worldwalking.SteelHearts.in(p) ? "newworld.heroesevolved.steel" : "newworld.heroesevolved.grime");
        }
        if (f.show) {
            if (since >= (f.alone ? NewWorldGeometry.AFTER : NewWorldGeometry.SAFE_AFTER)) end(p);
            return;
        }
        if (since == NewWorldGeometry.SAID_STRUCK) say(p, f.quiet ? "newworld.heroesevolved.struck.quiet" : "newworld.heroesevolved.struck");
        if (since == NewWorldGeometry.SAID_BURNT && f.burning != null && (f.burning.armor || f.burning.stacks > 0))
            say(p, "newworld.heroesevolved.burnt" + (!f.burning.armor ? ".pack" : (f.burning.worn ? ".some" : "") + (f.burning.stacks == 0 ? ".armor" : "")));
        // (Hands full of ash are the radio's too.)
        if (since == NewWorldGeometry.SAID_BURNT && f.burning != null && f.burning.radio && f.burning.stacks == 0) say(p, "newworld.heroesevolved.burnt.radio");
        if (since == NewWorldGeometry.SAID_LOST) say(p, f.lost ? "newworld.heroesevolved.lost" : "newworld.heroesevolved.nothing");
        // (Whoever's title has shown them the town isn't told of it as well.)
        Component town = since == NewWorldGeometry.SAID_WHERE || since == NewWorldGeometry.SAID_TOWN
                ? com.jayptucker.heroesevolved.town.TownAhead.remembered(p, f.world, p.position()) : null;
        if (since == NewWorldGeometry.SAID_WHERE) say(p, "newworld.heroesevolved.where" + (town == null ? "" : ".town"));
        if (since == NewWorldGeometry.SAID_TOWN && town != null && f.town == null) p.sendSystemMessage(town.copy().withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        for (int i = 0; i < f.pieces.size(); i++) {
            if (since != NewWorldGeometry.DEBRIS_FROM + (long) i * NewWorldGeometry.DEBRIS_GAP) continue;
            Vec3 piece = f.pieces.get(i);
            launch(p, f.world, piece, i == 0 && f.at != null ? first(f.at, piece) : f.world.random.nextDouble() * Math.PI * 2);
            if (i == 0) say(p, "newworld.heroesevolved.debris");
        }
        long done = Math.max(NewWorldGeometry.SAFE_AFTER, NewWorldGeometry.SAID_TOWN + 1);
        if (f.debris) done = Math.max(done, NewWorldGeometry.DEBRIS_FROM + (long) (f.pieces.size() - 1) * NewWorldGeometry.DEBRIS_GAP + 1);
        if (since >= done) {
            FALLS.remove(p.getUUID());
            stand(f);
            LandfallPayload.send(p, LandfallPayload.DONE, f.at == null ? p.position() : f.at);
        }
    }

    /**
     * Where the first piece of the End comes in from (radians, as {@code MeteorGeometry.start}): from beyond it, seen
     * from {@code at} where they lie, so it crosses the sky in front of them and comes down toward them.
     */
    static double first(Vec3 at, Vec3 piece) { return Math.atan2(piece.z - at.z, piece.x - at.x); }

    /** The ground a showing dug is put back, and whoever lay in it on top. */
    private static void fill(Fall f) {
        if (f.crater == null) return;
        f.crater.fill();
        f.crater = null;
        ServerPlayer p = f.player;
        if (!p.hasDisconnected() && p.level() == f.world && f.at != null && p.position().distanceTo(f.at) < 6)
            com.jayptucker.heroesevolved.cutscene.Cutscenes.place(p, f.world, f.at, p.getYRot(), 0);
    }

    /** Up again, if this fall laid them down (and nothing else holds them down now). */
    private static void stand(Fall f) {
        TitleLand.done(f.player);
        // The blade's pieces are seen in them until now, or until Guynorman's table (whoever left in the middle comes back to it with them).
        if (!f.player.hasDisconnected()) com.jayptucker.heroesevolved.endgame.BladeWounds.up(f.player);
        fill(f);
        // (A showing's dirt goes with it.)
        if (f.show) Grime.shown(f.player);
        if (!f.flat) return;
        f.flat = false;
        if (f.player.getForcedPose() == Pose.SLEEPING) f.player.setForcedPose(null);
    }

    /** Whether {@code p} is lying where they struck, coming round (tests, previews). */
    public static boolean down(ServerPlayer p) { Fall f = FALLS.get(p.getUUID()); return f != null && f.flat; }

    private static void say(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Nothing hurts the falling, nor those just struck, while the crater is dug round them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Fall f = FALLS.get(p.getUUID());
        if (f != null && (f.struck < 0 || f.world.getGameTime() - f.struck <= NewWorldGeometry.SAFE_AFTER + f.title + f.throne)) event.setCanceled(true);
    }

    /** What they throw off in the sky burns with the rest. */
    @SubscribeEvent
    public static void toss(net.neoforged.neoforge.event.entity.item.ItemTossEvent event) {
        Fall f = FALLS.get(event.getPlayer().getUUID());
        if (f != null && f.struck < 0 && f.burning != null) event.getEntity().setItem(f.burning.thrown(event.getEntity().getItem()));
    }

    /**
     * Someone who left while falling (or before they could strike) comes back to it: still in the sky, or wherever they
     * are, the fall goes on from there. Someone who left after it, before every piece of the End had come down, finds the
     * rest still coming.
     */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getServer() == null) return;
        NewWorldData.Crossed c = NewWorldData.get(p.getServer()).crossed(p.getUUID());
        Fall now = FALLS.get(p.getUUID());
        if (c == null || now != null && now.player == p) return;
        ServerLevel world = NewWorld.world(p.getServer());
        if (world == null) return;
        FALLS.remove(p.getUUID());   // the one they left in, if it hasn't been noticed yet
        if (c.landed()) { rest(p, world); return; }
        if (!com.jayptucker.heroesevolved.cutscene.Cutscenes.on(com.jayptucker.heroesevolved.cutscene.Cutscene.FALL)) {
            land(p, world, c.landing(), p.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SPECTATOR
                    ? net.minecraft.world.level.GameType.SURVIVAL : p.gameMode.getGameModeForPlayer(), "sylar".equals(c.how()) || "walked".equals(c.how()));
            return;
        }
        if (p.level() != world) Crossing.drop(p, world, c.landing(), p.gameMode.getGameModeForPlayer() == net.minecraft.world.level.GameType.SPECTATOR
                ? net.minecraft.world.level.GameType.SURVIVAL : p.gameMode.getGameModeForPlayer());
        begin(p, world, c.landing(), "sylar".equals(c.how()) || "walked".equals(c.how()));
    }

    /** Before Meteors forgets what is in the sky: a piece that hasn't landed is still owed. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void stopping(ServerStoppingEvent event) {
        IN_THE_SKY.forEach((id, c) -> {
            if (Meteors.get(id) != null) NewWorldData.get(event.getServer()).owe(c.player.getUUID(), List.of(BlockPos.containing(c.piece)));
        });
        forget();
    }

    /** The last fall begun (tests, previews), or null. */
    public static @Nullable Vec3 lastStrike() { return last == null ? null : last.at; }

    /** Pieces of the End still to come down after the last fall (tests, previews). */
    public static List<Vec3> lastPieces() { return last == null ? List.of() : List.copyOf(last.pieces); }

    /** A line for the console. */
    public static String status() {
        if (FALLS.isEmpty()) return "Nobody is falling.";
        List<String> out = new ArrayList<>();
        for (Fall f : FALLS.values()) out.add(f.player.getGameProfile().getName() + (f.struck < 0 ? " falling" : " down"));
        return String.join(", ", out) + ".";
    }

    /** Whether anyone is falling or just down (the console's row is active). */
    public static boolean anyFalling() { return !FALLS.isEmpty(); }

    /** The console's cancel: every fall still in the sky strikes right below where it is, its player with it, and nobody is looked after any more. */
    public static String endAll() {
        int n = 0;
        for (Fall f : List.copyOf(FALLS.values())) {
            if (f.struck < 0 && !f.player.hasDisconnected()) { strike(f); down(f); n++; }
            FALLS.remove(f.player.getUUID());
            if (!f.show) NewWorldData.get(f.world.getServer()).oweNothing(f.player.getUUID());
            stand(f);
            LandfallPayload.send(f.player, LandfallPayload.DONE, f.player.position());
        }
        return n == 0 ? "Nobody was falling." : n + " fall(s) struck; they are on the ground.";
    }

    /** Whoever was still in the sky is put on the ground they struck: let go up there, they dropped the rest of the way, which killed them, or were kicked for flying on a slow machine. */
    private static void down(Fall f) {
        Vec3 to = NewWorld.ground(f.world, BlockPos.containing(f.at));
        f.player.teleportTo(f.world, to.x, to.y, to.z, f.player.getYRot(), 0);
        f.player.absMoveTo(to.x, to.y, to.z);
        f.player.resetFallDistance();
    }

    /** {@code p}'s fall is over, wherever it had got to (the console undoing their crossing). */
    static void end(ServerPlayer p) {
        Fall f = FALLS.remove(p.getUUID());
        LandingAhead.done(p.getUUID());
        // (A showing takes nothing of theirs: pieces still to come for them really do.)
        if (f == null || !f.show) COMING.removeIf(c -> c.player.getUUID().equals(p.getUUID()));
        if (f != null) { stand(f); LandfallPayload.send(p, LandfallPayload.DONE, p.position()); }
    }

    /** Another world, or a test: forget every fall. */
    static void forget() { FALLS.values().forEach(f -> { fill(f); TitleLand.done(f.player); }); FALLS.clear(); COMING.clear(); IN_THE_SKY.clear(); last = null; }
}
