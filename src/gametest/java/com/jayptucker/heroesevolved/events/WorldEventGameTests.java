package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.network.AdminStatePayload.EventEntry;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The switches of the old world's events ({@link WorldEvent}): on in the old world and off in the new, changed from the
 * console and by command, and nothing of them reaching anyone in the new world.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WorldEventGameTests {
    private WorldEventGameTests() {}

    /** Runs {@code test} at the default switches, then puts back what they were; nothing reaches the config file. */
    private static void atDefaults(Runnable test) {
        Map<BooleanValue, Boolean> was = new HashMap<>();
        for (boolean there : new boolean[]{false, true})
            for (WorldEvent e : WorldEventSettings.switches(there)) was.put(e.setting(there), e.setting(there).get());
        WorldEventSettings.writes = false;
        try {
            was.keySet().forEach(s -> s.set(s.getDefault()));
            test.run();
        } finally {
            was.forEach(BooleanValue::set);
            WorldEventSettings.writes = true;
        }
    }

    private static ServerLevel newWorld(GameTestHelper h) {
        ServerLevel world = NewWorld.world(h.getLevel().getServer());
        h.assertTrue(world != null, "The server has the new world");
        return world;
    }

    @GameTest(template = "rewind_empty", batch = "events.switches")
    public static void everyOldEventIsOnInTheOldWorldAndOffInTheNew(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        atDefaults(() -> {
            for (WorldEvent e : WorldEvent.values()) {
                h.assertTrue(e.on(server.overworld()) == !e.onlyNewWorld, e + " happens in the old world, unless it is the new one's own");
                for (var there : List.of(NewWorld.WORLD, NewWorld.NETHER, NewWorld.END))
                    // (The one thing both worlds have is a sun to eclipse, and the new one's gives new powers.)
                    h.assertTrue(e.on(server.getLevel(there)) == (e == WorldEvent.ECLIPSE || e.onlyNewWorld), e + (e == WorldEvent.ECLIPSE || e.onlyNewWorld ? " does in " : " doesn't in ") + there.location());
                h.assertTrue((e.setting(true) != null) == e.reachesNewWorld, e + " has a switch there only if it could happen there");
            }
            for (WorldEvent own : List.of(WorldEvent.NIGHTS, WorldEvent.FALLEN_LIGHT))
                h.assertTrue(own.setting(false) == null && own.setting(true).get(), own + " is the new world's own: on there, with no switch in the old one");
            for (WorldEvent never : List.of(WorldEvent.COMPANY, WorldEvent.STARFALL))
                h.assertTrue(never.setting(true) == null, never + " can't be switched on in the new world");
        });
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "events.switches")
    public static void theConsoleAndTheCommandSwitchThemAndReset(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel old = server.overworld(), world = newWorld(h);
        atDefaults(() -> {
            EventEntry row = row(server, AdminEvents.EVENTS_OLD);
            h.assertTrue(!row.active() && row.canStart() && row.starts().size() == WorldEventSettings.switches(false).size() + 1, "A button each, and one for all: " + row.starts());
            h.assertTrue(row.starts().contains("The Company: on > off") && row(server, AdminEvents.EVENTS_NEW).starts().contains("Travellers: off > on"),
                    "Each says what a click does");
            h.assertTrue(row(server, AdminEvents.EVENTS_NEW).status().contains("Never happen there, so no switch:") && row(server, AdminEvents.EVENTS_NEW).starts().contains("Eclipse: on > off"), "The new world's row says what never comes, and has its Eclipse on");
            h.assertTrue(AdminEvents.setting(AdminEvents.EVENTS_OLD) && AdminEvents.setting(AdminEvents.EVENTS_NEW), "Cancel all events leaves them alone");
            h.assertTrue(!row(server, "company").status().contains("SWITCHED OFF"), "The Company's own row says nothing while it is on");

            AdminEvents.start(server, null, AdminEvents.EVENTS_OLD, row.starts().indexOf("The Company: on > off"));
            h.assertTrue(!WorldEvent.COMPANY.on(old) && !com.jayptucker.heroesevolved.company.CompanyAttention.enabled(), "The Company is switched off");
            h.assertTrue(row(server, "company").status().startsWith("SWITCHED OFF"), "and its own row says so");
            h.assertTrue(row(server, AdminEvents.EVENTS_OLD).active(), "The row reads as changed");
            AdminEvents.start(server, null, AdminEvents.EVENTS_OLD, row.starts().size() - 1);
            for (WorldEvent e : WorldEvent.values()) h.assertTrue(!e.on(old), e + " is off with the rest");
            h.assertTrue(AdminEvents.cancel(server, null, AdminEvents.EVENTS_OLD).contains("defaults") && WorldEvent.COMPANY.on(old), "Reset puts them back on");

            var source = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(source, "heroesevolved events old_world starfall off");
            h.assertTrue(!WorldEvent.STARFALL.on(old) && WorldEvent.ECLIPSE.on(old), "The command switches one");
            server.getCommands().performPrefixedCommand(source, "heroesevolved events new_world travellers on");
            h.assertTrue(WorldEvent.TRAVELLERS.on(world) && !WorldEvent.AWAKENING.on(world), "and one in the new world");
            server.getCommands().performPrefixedCommand(source, "heroesevolved events new_world company on");
            h.assertTrue(!WorldEvent.COMPANY.on(world), "but there is no Company to switch on there");
            server.getCommands().performPrefixedCommand(source, "heroesevolved events new_world defaults");
            h.assertTrue(!WorldEvent.TRAVELLERS.on(world), "Defaults: off again");
        });
        h.succeed();
    }

    private static EventEntry row(MinecraftServer server, String id) {
        return AdminEvents.describe(server, null).stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
    }

    /** With nobody selected, every row's text still fits its packet: one that didn't kicked whoever opened the console. */
    @GameTest(template = "rewind_empty", batch = "events.switches")
    public static void everyRowFitsItsPacketWithNobodySelected(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        atDefaults(() -> {
            WorldEventSettings.all(false, false);
            for (EventEntry row : AdminEvents.describe(server, null)) {
                var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), server.registryAccess(),
                        net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
                try {
                    EventEntry.STREAM_CODEC.encode(buffer, row);
                    h.assertTrue(row.equals(EventEntry.STREAM_CODEC.decode(buffer)), row.id() + " arrives as it was sent");
                } finally { buffer.release(); }
                h.assertTrue(!row.scope().endsWith("…") && !row.status().endsWith("…"), row.id() + " is cut short: say it in fewer words (scope 128, status 1024)");
            }
        });
        h.succeed();
    }

    /** Totality in the old world gives no old power to anyone across, and the switch keeps both it and its night away. */
    @GameTest(template = "rewind_empty", batch = "events.eclipse_across")
    public static void theOldEclipseReachesNobodyInTheNewWorldAndCanBeSwitchedOff(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        CompoundTag owners = PowerOwnershipSavedData.get(server).save(new CompoundTag(), server.registryAccess());
        ServerPlayer here = player(h, h.getLevel()), across = player(h, newWorld(h));
        long time = server.overworld().getDayTime();
        double chance = HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.get();
        try {
            atDefaults(() -> {
                HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(1.0D);
                PowerOwnershipTestSupport.replace(server, new PowerOwnershipSavedData());
                WorldEvent.BLACKOUT.setting(false).set(false);
                h.assertTrue(EclipseService.beginTotality(server), "Totality");
                // With no power claimed yet, the first one handed out is Space-Time, for certain.
                EclipseService.handOutPowers(server, List.of(across, here));
                h.assertTrue(!PlayerAbilityService.getData(across).hasAssignedPower(), "The old sun gives nothing to someone in the new world");
                h.assertTrue(PlayerAbilityService.getData(here).assignedPower().orElseThrow().getKey().equals(ModAbilities.TIME_MANIPULATION_ID),
                        "The first power goes to someone in the old one");
                Blackout.tick(new ServerTickEvent.Post(() -> true, server));
                h.assertTrue(Blackout.describe().startsWith("No blackout"), "Its blackout switched off, nothing climbs out: " + Blackout.describe());
                EclipseService.end(server);

                // On an Eclipse's day, at noon, with the switch off: the sun stays.
                EclipseSavedData data = EclipseSavedData.get(server.overworld());
                long day = EclipseCalendar.nextEclipseDay(EclipseCalendar.day(time) + 2);
                WorldEvent.ECLIPSE.setting(false).set(false);
                server.overworld().setDayTime(day * EclipseCalendar.TICKS_PER_DAY + EclipseCalendar.PEAK_TIME_OF_DAY);
                EclipseService.tick(server);
                h.assertTrue(!data.isActive(), "Switched off, the Eclipse doesn't come on its day");
                WorldEvent.ECLIPSE.setting(false).set(true);
                EclipseService.tick(server);
                h.assertTrue(data.isActive(), "Switched on, it does");
            });
        } finally {
            HeroesEvolvedConfig.COMMON.eclipseDormantAbilityChance.set(chance);
            EclipseService.end(server);
            server.overworld().setDayTime(time);
            for (ServerPlayer p : List.of(here, across)) {
                PowerOwnershipTestSupport.release(p);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            }
            PowerOwnershipTestSupport.replace(server, PowerOwnershipSavedData.load(owners, server.registryAccess()));
        }
        h.succeed();
    }

    private static ServerPlayer player(GameTestHelper h, ServerLevel level) {
        ServerPlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Sunwatcher"));
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 2, 6))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
        level.addNewPlayer(p);
        return p;
    }

    /** With every chance certain, someone appearing in the new world carries no old power until it is switched on there. */
    @GameTest(template = "rewind_empty", batch = "events.gifts_across")
    public static void nobodyInTheNewWorldIsBornOrRaidsWithAnOldPower(GameTestHelper h) {
        ServerLevel old = h.getLevel(), world = newWorld(h);
        var born = HeroesEvolvedConfig.COMMON.giftedVillagerChance;
        var patrol = HeroesEvolvedConfig.COMMON.giftedPatrolLeaderChance;
        double wasBorn = born.get(), wasPatrol = patrol.get();
        try {
            atDefaults(() -> {
                born.set(1.0D);
                patrol.set(1.0D);
                Villager there = villager(world);
                h.assertTrue(GiftedVillagers.gift(villager(old)) != null && GiftedVillagers.gift(there) == null, "Born gifted in the old world only");
                h.assertTrue(raids(h, old) && !raids(h, world), "A patrol's leader is gifted in the old world only");
                WorldEvent.AWAKENING.setting(true).set(true);
                WorldEvent.GIFTED_RAIDERS.setting(true).set(true);
                GiftedVillagers.join(new EntityJoinLevelEvent(there, world));
                h.assertTrue(GiftedVillagers.gift(there) != null, "Switched on there, it reaches people already living there");
                h.assertTrue(raids(h, world), "and raiders");
            });
        } finally {
            born.set(wasBorn);
            patrol.set(wasPatrol);
        }
        h.succeed();
    }

    private static Villager villager(ServerLevel level) {
        Villager v = EntityType.VILLAGER.create(level);
        GiftedVillagers.join(new EntityJoinLevelEvent(v, level));
        return v;
    }

    /** Whether a patrol's leader appearing in {@code level} carries a power. */
    private static boolean raids(GameTestHelper h, ServerLevel level) {
        Pillager leader = EntityType.PILLAGER.create(level);
        leader.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4))));
        leader.finalizeSpawn(level, level.getCurrentDifficultyAt(leader.blockPosition()), MobSpawnType.PATROL, null);
        leader.setPatrolLeader(true);
        GiftedMobs.join(new EntityJoinLevelEvent(leader, level));
        boolean gifted = GiftedMobs.isGifted(leader);
        if (gifted) GiftedMobs.cleanse(leader);
        return gifted;
    }
}
