package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.Tomas;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.LabWreck;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.village.Days;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The three nights after Guynorman threw everybody out (docs/volume-two-chapter-two.md, "Three quiet nights"). His doors are bolted and
 * his dome is dark, and from dusk to dawn there is hammering under it that the whole street can hear. The Endborn don't come at all, wet
 * or dry ({@code nights/Nights} asks {@link #quiet}): on the third evening Peter says so on his bench, and after dark Tomas says why.
 * On the morning after the third night it has stopped, and his front door is standing open.
 * <p>
 * It also keeps the lab as the story has left it: broken up while nobody can see in, the rooms under it once they may be found
 * ({@link LabWreck}), and whole again if the console goes back to before it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Hammering {
    /** How many nights it goes on for. */
    static final int NIGHTS = 3;
    /** Night, for the hammering and for counting them: from this hour to that (the same as {@code nights/Nights}). */
    private static final int DUSK = 12_600, DAWN = 23_000;
    /** Thrown out later in a night than this, that night isn't one of them. */
    private static final int LATE = 16_000;
    /** On the third evening: when Peter says it, and the latest he does; when Tomas comes. */
    private static final int SAYS = OldPeter.BENCH + 200, TOO_LATE = 16_000, TOMAS = 14_000;
    /** How near Peter's bench it is heard, and how far off the hammering is. */
    private static final double BENCH = 14, LOUD = 4;
    /** The flags of {@link RebornData}: the two halves of the lab are broken up, its door has been left open, and what was said on the third evening. */
    static final String GROUND = "wreck:ground", BELOW = "wreck:below", OPEN = "wreck:open", HEARD = "quiet:heard", TOLD = "quiet:tomas";

    /** Where each player near his house last stood outside it. */
    private static final Map<UUID, Vec3> OUTSIDE = new HashMap<>();
    /** The blow after this one, and how many are left before he stops for breath. */
    private static long next = -1;
    private static int blows;
    /** What is being said on the bench: which line, and when the next comes up. */
    private static int line = -1;
    private static long then;
    private static List<BlockPos> doors = List.of();
    private static @Nullable PictureHouse.Spot doorsOf;

    private Hammering() {}

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    /** Whether nobody may go in to him: he has thrown them out, and it hasn't gone quiet yet. */
    static boolean shut(MinecraftServer server) { return Reborn.at(server, Beat.QUIET); }
    /** Whether the Endborn keep away from all of this land: there is somebody in it they know. */
    public static boolean quiet(MinecraftServer server) { return Reborn.from(server, Beat.QUIET) && Reborn.beat(server).before(Beat.TAKEN); }

    /** Whether it has gone quiet, and his front door is standing open. */
    public static boolean open(MinecraftServer server) { return Reborn.from(server, Beat.DOWN); }

    /** How many nights have gone by since then, from dusk to dawn. */
    static int nights(MinecraftServer server) { return shut(server) ? nights(RebornData.get(server).since, Days.clock(server.overworld())) : 0; }
    static int nights(long since, long now) { return (int) Math.max(0, Math.floorDiv(now - DAWN, Days.DAY) - Math.floorDiv(since - LATE, Days.DAY)); }

    /** Whether {@code at} is under the roof of the lab at {@code lab}, dome or house. */
    static boolean inside(PictureHouse.Spot lab, Vec3 at) {
        Vec3 o = lab.at(0, 0, 0), x = lab.at(1, 0, 0).subtract(o), z = lab.at(0, 0, 1).subtract(o), d = at.subtract(o);
        double a = d.x * x.x + d.z * x.z, b = d.x * z.x + d.z * z.z, y = at.y - o.y;
        if (y < .5 || y > 20) return false;
        return a > 1.9 && a < 19.1 && b > 19.9 && b < 31.1 || (a - 10.5) * (a - 10.5) + (b - 10.5) * (b - 10.5) < 8.2 * 8.2;
    }

    // ------------------------------------------------------------------
    // The nights
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel world = NewWorld.world(server);
        PictureHouse.Spot lab = world == null ? null : TrackerScene.lab(world);
        if (lab == null) return;
        if (server.getTickCount() % 20 == 15) wreck(world, lab);
        if (!shut(server)) { OUTSIDE.clear(); line = -1; return; }
        for (ServerPlayer p : List.copyOf(world.players())) keepOut(world, lab, p);
        hammer(world, lab);
        if (line >= 0) says(world);
        if (server.getTickCount() % 20 != 5) return;
        bolt(world, lab);
        int nights = nights(server), hour = hour(world);
        if (nights >= NIGHTS) { Reborn.go(server, Beat.DOWN); return; }
        RebornData data = RebornData.get(server);
        if (nights == NIGHTS - 1 && hour >= SAYS && hour < TOO_LATE && !data.flag(HEARD) && line < 0) evening(world);
        if (nights == NIGHTS - 1 && hour >= TOMAS && hour < DAWN && !data.flag(TOLD) && line < 0 && !world.isRaining()) {
            List<ServerPlayer> all = world.players().stream().filter(p -> p.isAlive() && !p.isSpectator() && FirstTown.inTown(world, p.blockPosition())).toList();
            if (!all.isEmpty() && Tomas.knows(world, all)) data.flag(TOLD, true);
        }
    }
    private static int hour(ServerLevel world) { return (int) Math.floorMod(Days.clock(world), Days.DAY); }

    /** Under the dome, all night: a run of blows, a breath, and again. By day he doesn't make a sound. */
    private static void hammer(ServerLevel world, PictureHouse.Spot lab) {
        int hour = hour(world);
        long now = world.getGameTime();
        if (hour < DUSK || hour >= DAWN || now < next) return;
        if (next < 0) { next = now + 40; return; }
        if (blows <= 0) { blows = 3 + world.random.nextInt(6); next = now + 50 + world.random.nextInt(110); return; }
        blows--;
        next = now + 11 + world.random.nextInt(5);
        Vec3 at = lab.at(10.5, -5, 24);
        if (!world.isLoaded(BlockPos.containing(at))) return;
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, (float) LOUD, .5F + .04F * world.random.nextFloat());
        if (blows == 0 && world.random.nextInt(3) == 0) world.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, (float) LOUD, .5F);
    }

    // ---- the third evening

    private record Said(boolean peter, String text) {}
    /** What Peter and Claire say on his bench, to whoever sits down by them. */
    private static final List<Said> BENCHED = List.of(new Said(true, "Hear that?"), new Said(false, "I don't hear anything."),
            new Said(true, "No. Three nights now. They come every time it's dry. I've never known them stay away."));

    private static void evening(ServerLevel world) {
        StoryActorEntity him = OldPeter.actor(), her = ClaireBack.actor();
        if (him == null || her == null || Dialogue.with(him) != null || Dialogue.with(her) != null || hears(world, him).isEmpty()) return;
        line = 0;
        then = world.getGameTime();
    }
    private static List<ServerPlayer> hears(ServerLevel world, StoryActorEntity him) {
        return Gathering.round(world, him.position(), BENCH).stream().filter(p -> Dialogue.of(p) == null).toList();
    }
    private static void says(ServerLevel world) {
        if (world.getGameTime() < then) return;
        StoryActorEntity him = OldPeter.actor(), her = ClaireBack.actor();
        List<ServerPlayer> round = him == null || her == null ? List.of() : hears(world, him);
        // (They have walked off in the middle of it: he says it again to whoever sits down next.)
        if (round.isEmpty()) { line = -1; return; }
        Said said = BENCHED.get(line);
        StoryActorEntity who = said.peter ? him : her;
        Speech.say(who, who.speakerName(), who.voice(), said.text, false, round);
        then = world.getGameTime() + Speech.ticks(said.text) + 8;
        if (++line < BENCHED.size()) return;
        line = -1;
        RebornData.get(world.getServer()).flag(HEARD, true);
    }

    // ------------------------------------------------------------------
    // His door
    // ------------------------------------------------------------------

    /** The lower halves of the doors to the street and the yard. */
    private static List<BlockPos> doors(PictureHouse.Spot lab) {
        if (!lab.equals(doorsOf)) {
            doorsOf = lab;
            doors = List.of(lab.cell(10, 1, 1), lab.cell(19, 1, 28));
        }
        return doors;
    }
    private static void bolt(ServerLevel world, PictureHouse.Spot lab) {
        for (BlockPos at : doors(lab)) swing(world, at, false);
    }
    /** His front door, as a scene has it. */
    static void front(ServerLevel world, PictureHouse.Spot lab, boolean open) { swing(world, doors(lab).getFirst(), open); }
    private static boolean swing(ServerLevel world, BlockPos at, boolean open) {
        if (!world.isLoaded(at)) return false;
        BlockState door = world.getBlockState(at);
        if (door.getBlock() instanceof DoorBlock block && block.isOpen(door) != open) block.setOpen(null, world, door, at, open);
        return true;
    }

    @SubscribeEvent
    public static void door(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel world) || world.dimension() != NewWorld.WORLD || !shut(world.getServer())) return;
        BlockState door = world.getBlockState(event.getPos());
        PictureHouse.Spot lab = TrackerScene.lab(world);
        if (lab == null || !(door.getBlock() instanceof DoorBlock)) return;
        BlockPos foot = door.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? event.getPos().below() : event.getPos();
        if (!doors(lab).contains(foot)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        int hour = hour(world);
        event.getEntity().displayClientMessage(Component.translatable("reborn.heroesevolved.quiet.door." + (hour >= DUSK && hour < DAWN ? "night" : "day")), true);
        // He has heard them. He stops, for as long as it takes them to think better of it.
        next = Math.max(next, world.getGameTime() + 80);
    }

    /** Whoever gets into his house some other way is back where they were: in the street. */
    static void keepOut(ServerLevel world, PictureHouse.Spot lab, ServerPlayer p) {
        if (p.isCreative() || p.isSpectator() || Supper.watching(p) || !p.position().closerThan(lab.at(10.5, 2, 16), 64)) { OUTSIDE.remove(p.getUUID()); return; }
        if (!inside(lab, p.position())) { OUTSIDE.put(p.getUUID(), p.position()); return; }
        Vec3 was = OUTSIDE.get(p.getUUID()), front = lab.at(10.5, 1, -2.5), ground = was != null ? was : ClaireBack.standing(world, front), to = ground == null ? front : ground;
        KeepOut.put(world, p, to, p.getYRot(), Vec3.ZERO);
        p.displayClientMessage(Component.translatable("reborn.heroesevolved.quiet.out"), true);
    }

    // ------------------------------------------------------------------
    // The lab as he leaves it
    // ------------------------------------------------------------------

    /** Broken up, or put back, as soon as it is all loaded; and once it has gone quiet, his front door is open and there is a way down. */
    private static void wreck(ServerLevel world, PictureHouse.Spot lab) {
        MinecraftServer server = world.getServer();
        RebornData data = RebornData.get(server);
        boolean ground = Reborn.from(server, Beat.QUIET), below = Reborn.from(server, Beat.DOWN);
        if (data.flag(GROUND) != ground && LabWreck.set(world, LabWreck.Part.GROUND, ground)) data.flag(GROUND, ground);
        if (data.flag(BELOW) != below && LabWreck.set(world, LabWreck.Part.BELOW, below)) {
            data.flag(BELOW, below);
            FirstTown.found(world, below);
        }
        if (below && data.flag(BELOW) && !data.flag(OPEN) && swing(world, doors(lab).getFirst(), true)) data.flag(OPEN, true);
        if (!below) data.flag(OPEN, false);
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** It is dusk, {@code gone} whole nights after he threw them out. */
    static void evening(ServerLevel world, int gone) {
        // (One clock for every world of a save: the Overworld's.)
        ServerLevel clock = world.getServer().overworld();
        long now = clock.getDayTime(), on = Math.floorMod(SAYS - 100 - now, Days.DAY);
        clock.setDayTime(now + on);
        RebornData data = RebornData.get(world.getServer());
        data.since = Days.clock(world) - gone * Days.DAY;
        data.setDirty();
    }

    /** The three nights are behind them. */
    static String skip(MinecraftServer server) {
        if (!shut(server)) return "His door isn't bolted now: go to \"" + Beat.QUIET.says + "\" first.";
        Reborn.go(server, Beat.DOWN);
        return "The hammering has stopped, and his door is standing open.";
    }
    static String describe(MinecraftServer server) {
        return "his door is bolted, " + nights(server) + " of " + NIGHTS + " nights gone";
    }
    /** What is being said stops; what was said on the third evening hasn't been. */
    static void stop(MinecraftServer server, Beat to) {
        line = -1;
        if (to.from(Beat.DOWN)) return;
        RebornData.get(server).flag(HEARD, false);
        RebornData.get(server).flag(TOLD, false);
    }

    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) { OUTSIDE.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { OUTSIDE.clear(); next = -1; blows = 0; line = -1; doors = List.of(); doorsOf = null; }
}
