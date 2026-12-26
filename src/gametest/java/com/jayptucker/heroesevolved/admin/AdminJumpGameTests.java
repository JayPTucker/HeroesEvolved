package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.admin.AdminLayout.Line;
import com.jayptucker.heroesevolved.admin.AdminLayout.Side;
import com.jayptucker.heroesevolved.admin.AdminLayout.Stop;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornAdmin;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.sylar.SylarData;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The admin menu taking people along the story ({@link AdminJump}). */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AdminJumpGameTests {
    /** Every place the menu offers to start from has a way there, and one of its own. */
    @GameTest(template = "rewind_empty", batch = "admin.jump.ways")
    public static void everyStopHasItsOwnWay(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = OfflineAdminGameTests.online(h, new GameProfile(UUID.randomUUID(), "JumpWays"));
        try {
            for (Side side : Side.values()) for (Line line : AdminLayout.lines(side)) {
                Set<List<String>> ways = new HashSet<>();
                for (Stop stop : line.stops()) {
                    List<String> way = AdminJump.way(server, List.of(p), line, stop);
                    h.assertTrue(way.size() > 3 && ways.add(way), "\"" + stop.title() + "\" of " + line.title() + " is reached as another of its stops is: AdminJump doesn't know it. " + way);
                }
            }
        } finally { OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), p); }
        h.succeed();
    }

    /** He can only take a charge from somebody who wears one: refused before anything is changed, and said in the box first. */
    @GameTest(template = "rewind_empty", batch = "admin.jump.charge")
    public static void nothingToTakeIsSaidFirst(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = OfflineAdminGameTests.online(h, new GameProfile(UUID.randomUUID(), "JumpBare"));
        try {
            Line line = AdminLayout.line("reveal");
            h.assertTrue(AdminJump.says(server, p, line, line.stop("charge")).stream().anyMatch(s -> s.contains("wears none")), "The box says somebody has to wear powered armor");
            h.assertTrue(AdminJump.says(server, p, line, line.stop("fight")).stream().noneMatch(s -> s.contains("wears none")), "and only there");
            String said = AdminJump.begin(server, null, List.of(p), line, line.stop("charge"));
            h.assertTrue(said.startsWith("Nobody going wears") && !AdminJump.busy(), "Nobody is taken anywhere: " + said);
        } finally { AdminJump.stop(); OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), p); }
        h.succeed();
    }

    /** The last cut breaks Hiro's sword, so whoever is taken back to before it has one to break: theirs, or this world's own, once. */
    @GameTest(template = "rewind_empty", batch = "admin.jump.sword")
    public static void thereIsASwordToBreak(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer time = OfflineAdminGameTests.online(h, new GameProfile(UUID.randomUUID(), "JumpTime")), other = OfflineAdminGameTests.online(h, new GameProfile(UUID.randomUUID(), "JumpOther"));
        boolean free = Relics.available(server, Relics.Relic.HIRO_SWORD);
        try {
            Relics.reset(server, Relics.Relic.HIRO_SWORD);
            PlayerAbilityService.giveShared(time, ModAbilities.TIME_MANIPULATION_ID, true);
            List<ServerPlayer> both = List.of(other, time);
            AdminJump.sword(server, both);
            h.assertTrue(swords(time) == 1 && swords(other) == 0 && !Relics.available(server, Relics.Relic.HIRO_SWORD), "Whoever has Space-Time gets this world's own");
            AdminJump.sword(server, both);
            h.assertTrue(swords(time) == 1 && swords(other) == 0, "and never a second");
            h.assertTrue(TimeCrack.shatter(time, false) && swords(time) == 0, "It breaks");
            AdminJump.sword(server, both);
            h.assertTrue(swords(time) == 1 && time.getInventory().countItem(ModItems.HIRO_SWORD_SHARDS.get()) == 0, "and is whole again, to break again");
            time.getInventory().clearContent();
            other.getInventory().add(new ItemStack(Items.IRON_SWORD));
            AdminJump.sword(server, both);
            h.assertTrue(swords(time) == 0 && swords(other) == 0, "There is only one in the world: lost, no other is made");
        } finally {
            if (free) Relics.reset(server, Relics.Relic.HIRO_SWORD); else Relics.mint(server, Relics.Relic.HIRO_SWORD, "a test");
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), time, other);
        }
        h.succeed();
    }
    private static int swords(ServerPlayer p) { return p.getInventory().countItem(ModItems.HIRO_SWORD.get()); }

    /** Somebody online for more than a moment: the server tells everyone on its list the time every second, through a real channel. */
    private static ServerPlayer wired(ServerPlayer p) {
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        p.connection = new ServerGamePacketListenerImpl(p.getServer(), connection, p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
            @Override public boolean hasChannel(ResourceLocation id) { return true; }
            @Override public void send(Packet<?> packet) {}
        };
        return p;
    }

    /** Four from a world nobody has played in to the barn by night, and then back to the old world: with what they carry, and with the power they had. */
    @GameTest(template = "rewind_empty", batch = "admin.jump.across", timeoutTicks = 3600)
    public static void fourGoToTheNewWorldAndBack(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        List<ServerPlayer> four = new ArrayList<>();
        for (int i = 0; i < 4; i++) four.add(wired(AdminStoryGameTests.hero(h, "Jumper" + i)));
        ServerPlayer lead = four.getFirst();
        EclipseSavedData sky = EclipseSavedData.get(server.overworld());
        long was = AdminStoryGameTests.eclipses(sky, 0L), clock = server.overworld().getDayTime();
        for (ServerPlayer p : four) AdminStoryGameTests.fresh(server, p);
        FirstTownTestSupport town = new FirstTownTestSupport(h);
        Runnable over = () -> {
            AdminJump.stop();
            RebornAdmin.start(server, null, 2);
            FlareWatch.clear(server);
            TurningData.get(server).clear();
            for (ServerPlayer p : four) { AdminStoryGameTests.fresh(server, p); NewWorldTestSupport.forget(server, p.getUUID()); }
            town.close();
            AdminStoryGameTests.eclipses(sky, was);
            server.overworld().setDayTime(clock);
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), four.toArray(ServerPlayer[]::new));
        };
        ResourceLocation power = ModAbilities.SUPERSPEED_ID;
        PlayerAbilityService.giveShared(lead, power, true);
        PlayerProgressionService.setPowerLevel(lead, 3);
        lead.getInventory().add(new ItemStack(Items.DIAMOND, 7));
        lead.setHealth(4);

        String said = AdminJump.begin(server, null, four, AdminLayout.line("barn"), AdminLayout.line("barn").stop("night"));
        h.assertTrue(AdminJump.leaving(), "Nothing of the chapter begins round them before they are there");
        int[] at = {0};
        h.onEachTick(() -> {
            // (A test's ticks don't wait for each other, so what it waits minutes for on a server, the land they come down on, is made at once.)
            for (ServerPlayer p : four) {
                BlockPos landing = com.jayptucker.heroesevolved.newworld.LandingAhead.spot(p.getUUID());
                if (landing != null) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) NewWorld.world(server).getChunk((landing.getX() >> 4) + x, (landing.getZ() >> 4) + z);
            }
            ServerLevel land = NewWorld.world(server);
            if (AdminJump.busy() && com.jayptucker.heroesevolved.town.FirstTown.plan(land) != null)
                for (BlockPos barn : com.jayptucker.heroesevolved.town.FirstTown.marked(land, "barn_arrive")) for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) land.getChunk((barn.getX() >> 4) + x, (barn.getZ() >> 4) + z);
            if (at[0] == 2 || AdminJump.busy()) return;
            try {
                h.assertTrue(AdminJump.last().startsWith("There: ") && !AdminJump.leaving(), said + " " + AdminJump.last());
                if (at[0]++ == 0) {
                    ServerLevel world = NewWorld.world(server);
                    for (ServerPlayer p : four) {
                        String name = p.getGameProfile().getName();
                        h.assertTrue(p.level() == world && NewWorld.crossed(p) && p.gameMode.isSurvival(), name + " is in the new world, and it is on record");
                        h.assertTrue(PlayerAbilityService.getData(p).assignedPower().filter(e -> NewPowers.is(e.getKey())).isPresent(), name + " has a new power: " + PlayerAbilityService.getData(p).assignedPower());
                    }
                    h.assertTrue(lead.getInventory().countItem(Items.DIAMOND) == 7 && lead.getHealth() == lead.getMaxHealth(), "Nothing burned, and they are healed");
                    long hour = Math.floorMod(world.getDayTime(), 24_000L);
                    h.assertTrue(Reborn.at(server, Beat.BARN) && hour >= 13_000 && hour < 23_000, "The night at the barn: " + Reborn.beat(server) + " at " + hour);
                    h.assertTrue(EndData.get(server).completed && PeterData.get(server).crossed(), "The old world's story is over");
                    // Back again, the four of them.
                    AdminJump.begin(server, null, four, AdminLayout.line("peter"), AdminLayout.line("peter").stop(""));
                    h.assertTrue(AdminJump.begin(server, null, four, AdminLayout.line("duel"), AdminLayout.line("duel").stop("")).contains("on the way"), "One at a time");
                    return;
                }
                for (ServerPlayer p : four) {
                    String name = p.getGameProfile().getName();
                    h.assertTrue(p.level() == server.overworld() && !NewWorld.crossed(p), name + " never crossed");
                    h.assertTrue(PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked() && !NewPowers.is(e.getKey())).isPresent(), name + " has an old power, awake: " + PlayerAbilityService.getData(p).assignedPower());
                    h.assertTrue(PlayerProgressionService.getPowerLevel(p) >= SylarStalk.gate(4), name + " is at the Level it takes: " + PlayerProgressionService.getPowerLevel(p));
                    h.assertTrue(SylarData.get(server).stalk(p.getUUID()).duelWon, name + "'s own part of the story is behind them");
                }
                h.assertTrue(PlayerAbilityService.getData(lead).assignedPower().orElseThrow().getKey().equals(power) && lead.getInventory().countItem(Items.DIAMOND) == 7, "The power they had, and their things");
                h.assertTrue(PeterData.taken(server) && !PeterData.get(server).crossed() && !TimeCrack.cracked(server) && !EndData.get(server).completed && Reborn.at(server, Beat.TOWN), "Peter is home, and nothing after it has happened");
            } catch (RuntimeException e) { at[0] = 2; over.run(); throw e; }
            over.run();
            h.succeed();
        });
    }
}
