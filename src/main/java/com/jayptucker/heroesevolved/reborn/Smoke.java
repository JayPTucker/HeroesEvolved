package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * How Volume Two, Chapter Two begins (docs/volume-two-chapter-two.md, "The smoke"): on the first morning after they told Peter
 * about Lily, he has a lamp lit in his window in broad daylight. He saw something come down in the night, and he won't go: if
 * he's always out looking, who's in when she knocks? So they go, and what they follow is smoke, seen from the town.
 *
 * <p>He waits at that window, at any hour, until somebody comes back. A world without him ({@link OldPeter#here}) has nobody to
 * see it, and stays where Chapter One ended.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Smoke {
    /** How thick it stands while nobody has been there yet, and once Claire has been found. */
    private static final float THICK = 1, THIN = .4F;
    /** What each player's game was last told. */
    private static final Map<UUID, SmokePayload> TOLD = new HashMap<>();

    private Smoke() {}

    /** Whether Peter stands at his window with the lamp lit, looking out for whoever comes. */
    static boolean waits(MinecraftServer server) { return Reborn.on(server) && Reborn.from(server, Beat.SMOKE) && Reborn.beat(server).before(Beat.HOME); }

    /** Why Chapter Two hasn't begun, for the console; null once it has, or while Chapter One goes on. */
    static @Nullable String holds(MinecraftServer server) {
        if (!Reborn.at(server, Beat.DONE)) return null;
        if (!OldPeter.here(server)) return "Peter never came to this world, so nobody saw the light come down";
        if (!RebornData.get(server).flag(Aftermath.TOLD)) return "they haven't told Peter about Lily";
        return Days.today(server.overworld()) <= RebornData.get(server).toldOn ? "it begins on the next morning" : "it begins once the sun is up";
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 11) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        if (Reborn.on(server) && Reborn.at(server, Beat.DONE) && OldPeter.here(server) && RebornData.get(server).flag(Aftermath.TOLD)
                && Days.today(server.overworld()) > RebornData.get(server).toldOn) {
            long hour = server.overworld().getDayTime() % 24_000;
            if (hour >= OldPeter.OPENS && hour < OldPeter.BENCH) Reborn.go(server, Beat.SMOKE);
        }
        lamp(world, waits(server));
        tell(world);
    }

    /** The console: the lamp is lit at once; or, once it is, he has said what it is for. */
    static String skip(MinecraftServer server) {
        if (Reborn.at(server, Beat.SMOKE)) { Reborn.go(server, Beat.FALL); return "Peter has told them: they are after the smoke."; }
        if (Reborn.from(server, Beat.FALL)) return "They are past that: Peter's lamp has been lit.";
        RebornAdmin.to(server, Beat.SMOKE);
        return "The lamp is lit in Peter's window." + (OldPeter.here(server) ? "" : " (But Peter isn't in this world, so there is nobody to ask.)");
    }

    // ------------------------------------------------------------------
    // The smoke
    // ------------------------------------------------------------------

    static SmokePayload now(MinecraftServer server) {
        CrashGeometry.Place place = CrashSite.place(server);
        if (place == null || !CrashSite.dug(server) || !waits(server)) return SmokePayload.NONE;
        return new SmokePayload(Reborn.at(server, Beat.CLAIRE) ? THIN : THICK, place.crater(), place.yaw());
    }
    private static void tell(ServerLevel world) {
        SmokePayload now = now(world.getServer());
        for (ServerPlayer p : world.players()) {
            if (now.equals(TOLD.getOrDefault(p.getUUID(), SmokePayload.NONE))) continue;
            TOLD.put(p.getUUID(), now);
            PacketDistributor.sendToPlayer(p, now);
        }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { TOLD.remove(event.getEntity().getUUID()); }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { TOLD.clear(); }

    // ------------------------------------------------------------------
    // The lamp in the window
    // ------------------------------------------------------------------

    /** Where it stands: on the end of his counter's window, among what is for sale, where the street sees it. */
    static @Nullable BlockPos lamp(ServerLevel world) {
        OldPeter.Shop shop = OldPeter.there(world);
        return shop == null ? null : shop.shelf().relative(shop.out().getCounterClockWise(), LAMP);
    }
    /** So many blocks along the window from the shelf of what fell. */
    private static final int LAMP = 3;

    private static void lamp(ServerLevel world, boolean lit) {
        BlockPos at = lamp(world);
        if (at == null || !VillageTickets.there(world, at.getX() >> 4, at.getZ() >> 4)) return;
        RebornData data = RebornData.get(world.getServer());
        if (lit && world.getBlockState(at).isAir()) { world.setBlock(at, Blocks.LANTERN.defaultBlockState(), 3); data.flag(LAMP_LIT, true); }
        else if (!lit && data.flag(LAMP_LIT)) { if (world.getBlockState(at).is(Blocks.LANTERN)) world.removeBlock(at, false); data.flag(LAMP_LIT, false); }
    }
    /** The flag of {@link RebornData}: the lamp there is his, and is to be taken away again. */
    static final String LAMP_LIT = "smoke:lamp";

    /** Where he stands and looks out. */
    static BlockPos window(OldPeter.Shop shop) { return shop.shelf().relative(shop.out().getOpposite()).below(); }

    // ------------------------------------------------------------------
    // What he says
    // ------------------------------------------------------------------

    /** The first time one of them comes in to see what the lamp is for. */
    static void says(Dialogue.Script s, MinecraftServer server, StoryActorEntity him) {
        Direction out = OldPeter.front(server) == null ? null : OldPeter.front(server).out();
        s.say("Something came down last night. Past the ridge. Just the one light.", () -> { him.pose(Pose.IDLE); if (out != null) him.meet(him.position().add(out.getStepX() * 9, 0, out.getStepZ() * 9)); });
        s.say("I'd go. I'd have gone every time. But if I'm always out looking, who's in when she knocks?", () -> him.pose(Pose.TALK));
        s.say("Go and see what it is. Please.", () -> him.pose(Pose.IDLE));
        s.then(() -> { if (Reborn.at(server, Beat.SMOKE)) Reborn.go(server, Beat.FALL); });
    }
}
