package com.jayptucker.heroesevolved.foretold;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.travel.Party;
import com.jayptucker.heroesevolved.travel.Travellers;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Isaac's paintings: a canvas is a locked map of the land round where it was found, its future a day off; it waits for
 * its day and a witness, then happens as painted; his studio's chest always holds one.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ForetoldGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    /** Loads every chunk out to the furthest a painting may be set, so open ground can be found (this tick). */
    private static void load(ServerLevel level, BlockPos around) {
        int r = (int) Foretold.FURTHEST + 16;
        for (int cx = (around.getX() - r) >> 4; cx <= (around.getX() + r) >> 4; cx++)
            for (int cz = (around.getZ() - r) >> 4; cz <= (around.getZ() + r) >> 4; cz++) level.getChunk(cx, cz);
    }

    /**
     * Room to paint: other suites' ruin chests leave canvases waiting in the saved list, and a world holds at most
     * {@link Foretold#MOST} (batches run one at a time, so none of them is still in use).
     */
    private static void room(ServerLevel level) { Foretold.clear(level); }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static Foretold.Prophecy prophecy(ServerLevel level, ItemStack painting) {
        String id = Painting.id(painting);
        return id == null ? null : Foretold.of(level, UUID.fromString(id));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "foretold.canvas")
    public static void aCanvasIsALockedMapOfTheLandAndADayToCome(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos found = at(h, 6, 6);
        room(level);
        load(level, found);
        ItemStack painting = Foretold.foretell(level, found, level.random, Foretold.Kind.METEOR, 1);
        Foretold.Prophecy p = prophecy(level, painting);
        try {
            h.assertTrue(painting.is(Items.FILLED_MAP) && p != null, "A canvas: " + painting);
            MapItemSavedData map = level.getMapData(painting.get(DataComponents.MAP_ID));
            h.assertTrue(map != null && map.locked, "A locked map: it never redraws");
            Set<Byte> colours = new HashSet<>();
            for (byte b : map.colors) colours.add(b);
            h.assertTrue(colours.size() >= 6, "Painted, not blank: " + colours.size() + " colours");
            h.assertTrue(painting.get(DataComponents.LORE) != null && painting.get(DataComponents.CUSTOM_NAME) != null, "Named and signed");
            long today = level.getDayTime() / 24_000;
            h.assertTrue(p.kind() == Foretold.Kind.METEOR && p.day() == today + 1 && p.state() == Foretold.State.WAITING,
                    "A meteor tomorrow, waiting: " + p);
            double off = Math.sqrt(p.at().distSqr(found.atY(p.at().getY())));
            h.assertTrue(off >= Foretold.NEAREST - 1 && off <= Foretold.FURTHEST + 1, "In view of where it was found: " + off);
            h.assertTrue(p.from() >= 13_000 && p.to() <= 23_000, "at night");
            h.succeed();
        } finally { if (p != null) Foretold.forget(level, p.id()); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 400, batch = "foretold.witness")
    public static void itWaitsForItsDayAndAWitnessThenHappensAsPainted(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos bell = at(h, 10, 10);
        level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        VillageMemory.of(level, bell);
        BlockPos found = at(h, 6, 6);
        room(level);
        load(level, found);
        ItemStack painting = Foretold.foretell(level, found, level.random, Foretold.Kind.FUGITIVE, 1);
        Foretold.Prophecy p = prophecy(level, painting);
        ServerPlayer[] witness = {null};
        Runnable cleanup = () -> {
            if (p != null) {
                for (Party party : Travellers.all())
                    if (party.kind() == Party.Kind.FUGITIVE && party.center().distanceToSqr(Vec3.atBottomCenterOf(p.at())) < 48 * 48)
                        for (var m : party.members()) Travellers.release(m, true);
                Foretold.forget(level, p.id());
            }
            if (witness[0] != null) witness[0].serverLevel().removePlayerImmediately(witness[0], Entity.RemovalReason.DISCARDED);
            VillageMemory.forget(level, bell);
            level.setBlockAndUpdate(bell, Blocks.AIR.defaultBlockState());
        };
        try {
            h.assertTrue(p != null && p.kind() == Foretold.Kind.FUGITIVE && p.bell() != null, "A fugitive at dusk, tomorrow: " + p);
        } catch (RuntimeException | AssertionError e) { cleanup.run(); throw e; }
        // Its day hasn't come: whoever stands there, nothing happens yet.
        // High over the place (FakePlayers aren't ticked, so they don't fall): near enough to see it, out of other tests' way.
        witness[0] = player(h, Vec3.atBottomCenterOf(p.at()).add(0, 100, 0), "Isaac's reader");
        witness[0].getInventory().add(painting);
        h.runAfterDelay(45, () -> {
            try {
                h.assertTrue(Foretold.of(level, p.id()).state() == Foretold.State.WAITING, "Not before its day");
                Foretold.hurry(level, p.id());
            } catch (RuntimeException | AssertionError e) { cleanup.run(); throw e; }
        });
        h.runAfterDelay(50, () -> h.succeedWhen(() -> {
            Foretold.Prophecy now = Foretold.of(level, p.id());
            h.assertTrue(now != null && now.state() == Foretold.State.HAPPENED, "Due, with someone there, it happens");
            boolean running = Travellers.all().stream().anyMatch(party -> party.kind() == Party.Kind.FUGITIVE
                    && party.center().distanceToSqr(Vec3.atBottomCenterOf(p.at())) < 48 * 48);
            h.assertTrue(running, "as painted: someone running from the place");
            cleanup.run();
        }));
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "foretold.admin")
    public static void theConsoleCanPaintStartAndCancelEveryNewEvent(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var server = level.getServer();
        BlockPos stand = at(h, 6, 6);
        room(level);
        load(level, stand);
        ServerPlayer op = player(h, Vec3.atBottomCenterOf(stand), "Operator");
        Foretold.Prophecy[] p = {null};
        try {
            var rows = com.jayptucker.heroesevolved.admin.AdminEvents.describe(server, op);
            var company = rows.stream().filter(e -> e.id().equals("company")).findFirst().orElseThrow();
            h.assertTrue(company.starts().contains("Salvage team") && company.starts().contains("Holding camp"), "Company: " + company.starts());
            var travellers = rows.stream().filter(e -> e.id().equals("travellers")).findFirst().orElseThrow();
            h.assertTrue(travellers.starts().size() == Party.Kind.values().length && travellers.starts().contains("Fugitive"),
                    "Travellers: " + travellers.starts());
            var foretold = rows.stream().filter(e -> e.id().equals("foretold")).findFirst().orElseThrow();
            h.assertTrue(foretold.starts().size() == 4 && foretold.canStart(), "Paintings: " + foretold.starts());
            String said = com.jayptucker.heroesevolved.admin.AdminEvents.start(server, op, "foretold", 0);
            for (ItemStack s : op.getInventory().items) if (Painting.id(s) != null) p[0] = prophecy(level, s);
            h.assertTrue(p[0] != null && p[0].kind() == Foretold.Kind.METEOR, "Paint a meteor puts a canvas in their hands: " + said);
            com.jayptucker.heroesevolved.admin.AdminEvents.start(server, op, "foretold", 3);
            Foretold.Prophecy due = Foretold.of(level, p[0].id());
            h.assertTrue(due.day() == level.getDayTime() / 24_000, "Due now: today, this hour");
            Foretold.forget(level, p[0].id());
            p[0] = null;
            h.succeed();
        } finally {
            if (p[0] != null) Foretold.forget(level, p[0].id());
            op.serverLevel().removePlayerImmediately(op, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "foretold.studio")
    public static void isaacsStudioChestAlwaysHoldsACanvas(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos chestAt = at(h, 3, 3);
        room(level);
        load(level, chestAt);
        level.setBlockAndUpdate(chestAt, Blocks.CHEST.defaultBlockState());
        ChestBlockEntity chest = (ChestBlockEntity) level.getBlockEntity(chestAt);
        chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("heroesevolved", "chests/isaac_studio")), 7L);
        ServerPlayer opener = player(h, Vec3.atBottomCenterOf(at(h, 4, 4)), "Opener");
        Foretold.Prophecy[] p = {null};
        try {
            chest.unpackLootTable(opener);
            for (int i = 0; i < chest.getContainerSize(); i++)
                if (Painting.id(chest.getItem(i)) != null) p[0] = prophecy(level, chest.getItem(i));
            h.assertTrue(p[0] != null, "An unfinished canvas among his things");
            h.assertTrue(p[0].found().closerThan(chestAt, 2), "painted where the chest stands: " + p[0].found());
            h.succeed();
        } finally {
            if (p[0] != null) Foretold.forget(level, p[0].id());
            chest.clearContent();
            level.setBlockAndUpdate(chestAt, Blocks.AIR.defaultBlockState());
            opener.serverLevel().removePlayerImmediately(opener, Entity.RemovalReason.DISCARDED);
        }
    }
}
