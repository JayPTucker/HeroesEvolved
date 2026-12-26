package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.network.TurningPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.LastNight;
import com.jayptucker.heroesevolved.reborn.ThirdMast;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.structure.Finder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Turning the flare aside (docs/the-director.md): Guynorman reads what Noonday kept ({@link Neighbour}), three relay
 * stations' masts are turned round to push at the sky ({@link Masts}), and everyone goes to stand in the ring let into
 * Noonday's yard and crouches, which is what starts the end of it ({@link NoonFight}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Turning {
    private static int calling;

    private Turning() {}

    public static OutpostStructure.@Nullable Site noonday(ServerLevel level, BlockPos near) {
        var start = Finder.nearest(level, OutpostStructure.NOONDAY, near, 8, s -> OutpostStructure.site(s) != null);
        return start == null ? null : OutpostStructure.site(start);
    }

    /** The middle of the ring on its forecourt, where people stand. */
    public static BlockPos middle(OutpostStructure.Site site) { return BlockPos.containing(NoonGeometry.centre(site)); }

    /** What to do next about the flare, for the Journal's objective ({@code FlareWatch.lead}). */
    public static String lead(MinecraftServer server, ServerPlayer p) {
        TurningData data = TurningData.get(server);
        // (In the story there is one person who could say, and he has gone to look for his daughter: nobody is sent to ask. That he has is on his door, for them to find.)
        if (!data.plan && Reborn.from(server, Beat.RUN)) return "Guynorman would know what can be done about it" + switch (Reborn.beat(server)) {
            case RUN, AFTER -> ".";
            case HOME -> ", and his lamp is lit again.";
            case QUIET -> ", and he has bolted his door.";
            case DOWN -> ", and it has gone quiet in there.";
            // (They have read his wall, and seen what he is now: there is only the drawing to go by, until Peter turns it over.)
            case PLAN, NIGHT, TAKEN, MORNING, COUNTED -> ". All there is of it so far is his drawing: two people, with a shield round the whole Earth.";
            default -> ", and he isn't home.";
        };
        if (!data.plan) return "Somebody who knows the sky might see a way out in the Bureau's readings: ask people in any town who would know about it.";
        int left = Masts.NEEDED - data.masts.size();
        if (Reborn.running(server) && Reborn.from(server, Beat.MASTS)) return left > 0 ? "Guynorman's second page: " + (left == 1 ? "one more" : left + (data.masts.isEmpty() ? "" : " more"))
                + " of the Bureau's masts to turn round. Each needs Forge Energy first: plug a cable, a generator or a battery into the socket at its foot, or crouch there to crank it. Then use any power by it until its coil is full. Guards will come. Peter marks the nearest on a map."
                : Reborn.at(server, Beat.KITE) ? "Guynorman has hold of the third mast's light. Make him let go of it." : "All three masts are pushing, and their lights meet over Noonday.";
        if (left > 0) return "Guynorman has a plan: turn " + (left == 1 ? "one more relay station's mast" : left + (data.masts.isEmpty() ? "" : " more") + " relay stations' masts")
                + ". Each needs Forge Energy first: plug a cable, a generator or a battery into the socket at its foot, or crouch there to crank it. Then use any power by it until its coil is full. Guards will come. He marks the nearest on a map.";
        return data.beaten > 0 ? "All three masts are turned, and the Director is gone. Stand in the ring in Noonday's yard by day and crouch, and finish it: fill both rings, the field and the light."
                : "All three masts are turned. Go to Noonday by day, all of you, stand in the ring in its yard and crouch. Come ready to fight: the Director will be there. Guynorman marks it on a map.";
    }

    // ------------------------------------------------------------------
    // The ring in Noonday's yard
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        NoonFight.tick();
        NoonGlassItem.tick(server.getTickCount());
        Masts.tick(server);
        if (server.getTickCount() % 10 != 3 || NoonFight.now() != null) return;
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        for (ServerPlayer p : world.players()) if (p.isCrouching() && !p.isSpectator()) {
            OutpostStructure.Site site = OutpostStructure.at(world, p.blockPosition(), OutpostStructure.NOONDAY);
            if (site != null && inRing(site, p)) { call(world, site, world.players()); return; }
        }
        calling = 0;
    }

    /** Whether {@code p} is in the middle of it ({@code mission/Missions}): at a mast, in Noonday's yard once all of them are turned, or in the Director's fight. */
    public static boolean in(ServerPlayer p) {
        if (NoonFight.near(p) || Masts.in(p)) return true;
        TurningData data = TurningData.get(p.server);
        return here(p.level()) && data.plan && data.masts.size() >= Masts.NEEDED && !FlareWatch.turned(p.server)
                && OutpostStructure.at(p.serverLevel(), p.blockPosition(), OutpostStructure.NOONDAY) != null;
    }

    static boolean inRing(OutpostStructure.Site site, ServerPlayer p) {
        Vec3 c = NoonGeometry.centre(site);
        return NoonGeometry.flat(p.position(), c) <= NoonGeometry.RING + .5 && Math.abs(p.getY() - c.y) < 2;
    }

    /** Someone crouches in the ring: once all of them in the yard do, for two seconds, the masts answer. Whether they have. */
    static boolean call(ServerLevel level, OutpostStructure.Site site, List<ServerPlayer> players) {
        MinecraftServer server = level.getServer();
        TurningData data = TurningData.get(server);
        List<ServerPlayer> yard = new ArrayList<>(), ready = new ArrayList<>();
        for (ServerPlayer p : players) {
            if (p.isSpectator() || !p.isAlive() || NoonGeometry.flat(p.position(), NoonGeometry.centre(site)) > NoonGeometry.DOME) continue;
            yard.add(p);
            if (p.isCrouching() && inRing(site, p)) ready.add(p);
        }
        boolean turned = FlareWatch.turned(server);
        // (From the second page on it is the story's: what the ring is for then is the last night's.)
        if (!turned && Reborn.running(server) && Reborn.from(server, Beat.MASTS)) return false;
        String no = null;
        if (turned ? ready.stream().noneMatch(p -> p.getInventory().contains(s -> s.is(ModItems.NOON_GLASS.get()))) : !data.plan && data.masts.isEmpty()) return false;
        if (!turned && data.masts.size() < Masts.NEEDED) no = "need_masts";
        else if (!level.isDay()) no = "need_day";
        else if (ready.size() < yard.size()) no = "need_all";
        if (no != null) {
            calling = 0;
            for (ServerPlayer p : yard) p.displayClientMessage(Component.translatable("turning.heroesevolved." + no, no.equals("need_masts") ? data.masts.size() : ready.size(), no.equals("need_masts") ? Masts.NEEDED : yard.size()), true);
            return false;
        }
        calling += 10;
        level.playSound(null, middle(site), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.4F, .5F + calling / (float) NoonGeometry.CALL * .6F);
        if (calling < NoonGeometry.CALL) return false;
        calling = 0;
        NoonFight.begin(level, site, yard, turned ? NoonFight.Why.AGAIN : NoonFight.Why.TURNING);
        return true;
    }

    // ------------------------------------------------------------------
    // Powers, at a mast or in the rings
    // ------------------------------------------------------------------

    /** {@code p} used {@code power}, which cost {@code cost} ({@code AbilityUseService}). */
    public static void used(ServerPlayer p, ResourceLocation power, int cost) { if (!NoonFight.used(p, power, cost) && !LastNight.used(p, power, cost) && !GuyFight.used(p, cost)) Masts.used(p, cost); }

    static void award(ServerPlayer p, String id) {
        var a = p.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, id));
        if (a != null) p.getAdvancements().award(a, "observed");
    }

    // ------------------------------------------------------------------
    // What each client is told
    // ------------------------------------------------------------------

    static TurningPayload state(MinecraftServer server) {
        NoonFight f = NoonFight.now();
        List<BlockPos> masts = List.copyOf(TurningData.get(server).masts);
        BlockPos meet = ThirdMast.meet(server);
        return f == null ? new TurningPayload(masts, meet, TurningPayload.QUIET, BlockPos.ZERO, 0, 0, 0, 0, false)
                : new TurningPayload(masts, meet, f.stage().ordinal() + 1, f.site().origin(), f.site().turn().ordinal(), f.age(), f.field(), f.light(), NoonFight.story());
    }
    /** Every screen in the new world is told how it stands now. */
    public static void sync(MinecraftServer server) {
        TurningPayload state = state(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.level().dimension().equals(NewWorld.WORLD)) PacketDistributor.sendToPlayer(p, state);
    }
    private static void send(net.minecraft.world.entity.player.Player p) {
        if (p instanceof ServerPlayer s && s.level().dimension().equals(NewWorld.WORLD)) PacketDistributor.sendToPlayer(s, state(s.server));
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { send(event.getEntity()); }
    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) { send(event.getEntity()); }
    @SubscribeEvent public static void back(PlayerEvent.PlayerRespawnEvent event) { send(event.getEntity()); }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) { NoonFight.stop(); Masts.stop(); NoonGlassItem.stop(); calling = 0; }

    /** Whether {@code level} is where any of it happens. */
    static boolean here(Level level) { return level.dimension().equals(NewWorld.WORLD); }
}
