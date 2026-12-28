package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.AdminLayout.Line;
import com.jayptucker.heroesevolved.admin.AdminLayout.Side;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endportal.PortalPact;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload.Action;
import com.jayptucker.heroesevolved.network.AdminStatePayload;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Ask;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Mark;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Member;
import com.jayptucker.heroesevolved.network.AdminStatePayload.Story;
import com.jayptucker.heroesevolved.newworld.NewWorldTestSupport;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornAdmin;
import com.jayptucker.heroesevolved.reborn.RebornData;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.sylar.SylarData;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.town.FirstTownTestSupport;
import com.jayptucker.heroesevolved.turning.Masts;
import com.jayptucker.heroesevolved.turning.TurningData;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * The admin menu's Story page on the server ({@link AdminStory}): the story put at each of its lines in turn, on and back,
 * stands where it was put, by the records the story itself reads.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AdminStoryGameTests {
    static ServerPlayer hero(GameTestHelper h, String name) {
        MinecraftServer server = h.getLevel().getServer();
        var p = OfflineAdminGameTests.online(h, new GameProfile(UUID.randomUUID(), name));
        OfflineAdminGameTests.index(server).put(p.getUUID(), p);
        OfflineAdminGameTests.listed(server).add(p);
        return p;
    }

    /** Which line of {@code side} the story stands at, "" at none. */
    private static String stands(MinecraftServer server, Side side, ServerPlayer p) {
        return AdminStory.marks(server, side, p.getUUID(), p).stream().filter(m -> m.state() == AdminStory.HERE).map(Mark::line).findFirst().orElse("");
    }

    /** As a new world is. */
    static void fresh(MinecraftServer server, ServerPlayer p) {
        BlackHole.reset(server);
        TimeCrack.mend(server);
        EndBattle.reset(server, false);
        for (UUID id : List.copyOf(PortalPact.get(server).openers().keySet())) PortalPact.get(server).forget(id);
        ClaireStory.reset(server);
        PeterHome.reset(server);
        WayBackData.get(server).reset();
        SylarData.get(server).resetStory();
        SylarData.get(server).forgetDrain(p.getUUID());
    }

    /** A Dragon sent away while its ground was unloaded never comes back with it, even after the server has been restarted; any other does. */
    @GameTest(template = "rewind_empty", batch = "admin.story.dragon")
    public static void aDragonSentAwayStaysAway(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        UUID id = UUID.randomUUID();
        EndData data = EndData.get(server);
        data.dismissed.add(id);
        try {
            h.assertTrue(EndData.load(data.save(new CompoundTag(), server.registryAccess()), server.registryAccess()).dismissed.contains(id), "It is on record");
            for (boolean sent : new boolean[]{true, false}) {
                EnderDragon dragon = EntityType.ENDER_DRAGON.create(h.getLevel());
                dragon.setUUID(id);
                dragon.moveTo(h.absoluteVec(new Vec3(1, 40, 1)));
                boolean came = h.getLevel().addFreshEntity(dragon);
                dragon.discard();
                h.assertTrue(came != sent && data.dismissed.isEmpty(), sent ? "The one sent away isn't let in" : "and only that once");
            }
        } finally { data.dismissed.remove(id); }
        h.succeed();
    }

    static long eclipses(EclipseSavedData sky, Long to) {
        try {
            var field = EclipseSavedData.class.getDeclaredField("eclipseId"); field.setAccessible(true);
            long was = field.getLong(sky);
            if (to != null) field.setLong(sky, to);
            return was;
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @GameTest(template = "rewind_empty", batch = "admin.story.old", timeoutTicks = 200)
    public static void theOldStoryStandsWhereItIsPut(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = hero(h, "StoryHero");
        EclipseSavedData sky = EclipseSavedData.get(server.overworld());
        long was = eclipses(sky, 0L);
        try {
            fresh(server, p);
            List<Line> lines = AdminLayout.lines(Side.OLD).stream().filter(Line::goes).toList();
            h.assertTrue(stands(server, Side.OLD, p).equals("lastday"), "A new world is at its first line");
            p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
            // On, a line at a time, then back the same way, then across it both ways at once.
            for (int i = 1; i < lines.size(); i++) at(h, server, p, lines.get(i));
            h.assertTrue(BlackHole.open(server) && TimeCrack.cracked(server) && EndData.get(server).completed && ClaireData.get(server).freed()
                    && PeterData.taken(server) && WayBackData.get(server).won() && SylarData.get(server).stalk(p.getUUID()).duelWon, "Everything before the black hole has happened");
            h.assertTrue(p.getInventory().countItem(ModItems.HIRO_SWORD_SHARDS.get()) == 1 && p.getInventory().countItem(ModItems.HIRO_SWORD.get()) == 0, "and Hiro's sword is broken");
            Bearer.set(server, p);
            at(h, server, p, AdminLayout.line("reveal"));
            h.assertTrue(p.getInventory().countItem(ModItems.HIRO_SWORD_SHARDS.get()) == 0 && p.getInventory().countItem(ModItems.HIRO_SWORD.get()) == 1 && !Bearer.is(p),
                    "Back before the last cut it is whole, to break in it again, and none of it is in them");
            for (int i = lines.size() - 2; i >= 2; i--) at(h, server, p, lines.get(i));
            h.assertTrue(!BlackHole.open(server) && !TimeCrack.cracked(server) && !EndData.get(server).completed && ClaireData.get(server).stage() == ClaireData.Stage.NONE && !ClaireStory.stolen(server)
                    && !PeterData.taken(server) && !WayBackData.get(server).won() && SylarData.get(server).stage() == SylarData.OUT && PortalPact.get(server).openers().isEmpty(), "and none of it has, back at the watching");
            at(h, server, p, AdminLayout.line("reveal"));
            h.assertTrue(EndData.get(server).checkpoint == EndBattle.SYLAR && PortalPact.get(server).opened(p.getUUID()), "Sylar waits, and they opened the way");
            at(h, server, p, AdminLayout.line("ultimatum"));

            // What can't be taken back is refused, with what to do instead.
            Ask eclipse = AdminStory.ask(server, p, "eclipse");
            h.assertTrue(eclipse.refused().contains("can't be taken back"), "The first Eclipse: " + eclipse);
            h.assertTrue(AdminStory.ask(server, p, "collection").refused().contains("can't be put"), "A line that isn't a step");
            h.assertTrue(AdminStory.ask(server, null, "duel").refused().contains("online"), "It is about somebody");
            // Someone who has left the old world isn't put back into its story.
            NewWorldTestSupport.crossed(server, p.getUUID(), "StoryHero", null);
            h.assertTrue(AdminStory.ask(server, p, "duel").refused().contains("crossed"), "Nor for whoever has crossed");
            NewWorldTestSupport.forget(server, p.getUUID());
        } finally {
            NewWorldTestSupport.forget(server, p.getUUID());
            fresh(server, p);
            eclipses(sky, was);
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), p);
        }
        h.succeed();
    }

    private static void at(GameTestHelper h, MinecraftServer server, ServerPlayer p, Line line) {
        Ask ask = AdminStory.ask(server, p, line.id());
        // (On from Claire's homecoming, it is there already.)
        if (stands(server, Side.OLD, p).equals(line.id())) { h.assertTrue(ask.refused().contains("already"), line.title() + ": " + ask); return; }
        h.assertTrue(ask.refused().isEmpty() && !ask.changes().isEmpty(), line.title() + " can be gone to: " + ask);
        String said = AdminStory.go(server, p, line.id());
        // (Claire's homecoming happens there and then, and the story has gone on.)
        boolean moment = line.id().equals("claire");
        if (moment) h.assertTrue(ClaireData.get(server).freed() && ClaireData.get(server).claire() != null, "She is there");
        h.assertTrue(stands(server, Side.OLD, p).equals(moment ? "portal" : line.id()), "At " + line.title() + ", after " + ask.changes() + ": " + stands(server, Side.OLD, p) + ". " + said + " " + AdminStory.marks(server, Side.OLD, p.getUUID(), p));
        // Once there, there is nothing more to do (her call and her homecoming can always be made to come now).
        if (!moment && !line.id().equals("call")) h.assertTrue(AdminStory.ask(server, p, line.id()).refused().contains("already"), "and nothing is left to change: " + AdminStory.ask(server, p, line.id()));
    }

    @GameTest(template = "rewind_empty", batch = "admin.story.new", timeoutTicks = 400)
    public static void chapterOneStandsWhereItIsPutAndTheNamesAreTheMenus(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = hero(h, "StoryAda"), friend = hero(h, "StoryBen");
        h.assertTrue(stands(server, Side.NEW, p).isEmpty() || !com.jayptucker.heroesevolved.newworld.NewWorldData.get(server).crossed().isEmpty(), "Nowhere, until somebody falls into it");
        h.assertTrue(!AdminStory.ask(server, p, "barn").refused().isEmpty(), "A world with no first town has no such story");
        TurningData turning = TurningData.get(server);
        EclipseSavedData sky = EclipseSavedData.get(server.overworld());
        long was = eclipses(sky, null);
        fresh(server, p);
        try (FirstTownTestSupport town = new FirstTownTestSupport(h)) {
            RebornAdmin.start(server, null, 2);
            for (ServerPlayer who : List.of(p, friend)) NewWorldTestSupport.crossed(server, who.getUUID(), who.getGameProfile().getName(), null);
            h.assertTrue(stands(server, Side.NEW, p).equals("town"), "At its start: " + stands(server, Side.NEW, p));
            List<Line> lines = AdminLayout.lines(Side.NEW).stream().filter(l -> l.number() > 0 && l.number() <= AdminStory.MASTS).toList();
            for (int i = 1; i < lines.size(); i++) {
                put(h, server, p, lines.get(i));
                // He bars the gate until the line after it, and nobody has read the date before the run.
                h.assertTrue(turning.beaten > 0 == lines.get(i).number() >= AdminStory.PAST_HIM && FlareWatch.counting(server) == lines.get(i).number() >= AdminStory.LAST,
                        "The Director (" + turning.beaten + ") and the countdown at " + lines.get(i).title() + ": " + FlareWatch.status(server));
            }
            // It comes after the old one's end, which nobody here has lived.
            h.assertTrue(EndData.get(server).completed && TimeCrack.cracked(server) && !BlackHole.open(server) && PeterData.get(server).crossed() && ClaireData.get(server).crossed(), "The old world's story is over");
            h.assertTrue(Reborn.at(server, Beat.MASTS) && turning.plan && turning.masts.isEmpty(), "The nine are home, and his second page is read");
            turning.charge.put(new BlockPos(9, 0, 0), .5F);
            AdminStory.go(server, p, "masts");
            h.assertTrue(turning.plan && turning.charge.isEmpty() && turning.beaten > 0, "A mast begun is not begun at the start of its own line");
            for (int i = 0; i < Masts.NEEDED; i++) turning.masts.add(new BlockPos(i, 0, 0));
            h.assertTrue(stands(server, Side.NEW, p).equals("kite"), "Three masts, and he comes for the light of the third: " + stands(server, Side.NEW, p));
            put(h, server, p, AdminLayout.line("kite"));
            h.assertTrue(Reborn.at(server, Beat.KITE) && turning.masts.size() == Masts.NEEDED, "He is at it");
            FlareWatch.clear(server);
            turning.beaten = 0;
            put(h, server, p, AdminLayout.line("flare"));
            h.assertTrue(turning.beaten > 0 && FlareWatch.counting(server), "The Director beaten, and the clock running");
            // A flare turned aside is on its way again for whoever goes back to before that, and he stays beaten while the gate is behind them.
            FlareWatch.turn(server);
            put(h, server, p, AdminLayout.line("run"));
            h.assertTrue(!FlareWatch.turned(server) && FlareWatch.counting(server) && turning.beaten > 0 && turning.masts.isEmpty(), "Back on the run: " + FlareWatch.status(server));
            for (int i = lines.size() - 1; i >= 0; i--) put(h, server, p, lines.get(i));
            h.assertTrue(Reborn.at(server, Beat.TOWN) && !turning.plan && turning.beaten == 0 && !FlareWatch.revealed(server), "Back at the start, nobody knows of any flare");
            // Every beat is on a line, and none is on an earlier line than the beat before it.
            int last = 1;
            for (Beat beat : Beat.values()) { h.assertTrue(AdminStory.number(beat) >= last && AdminStory.number(beat) <= AdminLayout.line("flare").number(), beat + " is on line " + AdminStory.number(beat)); last = AdminStory.number(beat); }

            // Who has to be there.
            Member ben = member(server, friend);
            h.assertTrue(ben != null && ben.waited() && ben.where().equals("not in the town"), "He is waited for: " + ben);
            var admin = OfflineAdminGameTests.operator(h);
            try {
                AdminService.handle(admin, new AdminActionPayload(Action.STORY_WAIT, p.getUUID(), friend.getUUID().toString(), 0));
                h.assertTrue(!member(server, friend).waited() && !Reborn.waitsFor(server, friend.getUUID()) && member(server, p).waited(), "Off the list, whoever is selected");
                AdminService.handle(p, new AdminActionPayload(Action.STORY_WAIT, p.getUUID(), friend.getUUID().toString(), 1));
                h.assertTrue(!member(server, friend).waited(), "Nobody but an operator changes it");
                AdminService.handle(admin, new AdminActionPayload(Action.STORY_WAIT, p.getUUID(), friend.getUUID().toString(), 1));
                h.assertTrue(member(server, friend).waited(), "and on it again");
                // Asking changes nothing; doing it does; and only for an operator.
                AdminService.handle(admin, new AdminActionPayload(Action.STORY_GO, p.getUUID(), "barn", 0));
                h.assertTrue(Reborn.at(server, Beat.TOWN), "Asked only");
                AdminService.handle(p, new AdminActionPayload(Action.STORY_GO, p.getUUID(), "barn", 1));
                h.assertTrue(Reborn.at(server, Beat.TOWN), "Not by just anyone");
                AdminService.handle(admin, new AdminActionPayload(Action.STORY_GO, p.getUUID(), "barn", 1));
                h.assertTrue(Reborn.at(server, Beat.BARN), "Done");
            } finally { OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin); }
            Story story = AdminStory.describe(server, p.getUUID(), p, Ask.NONE);
            h.assertTrue(story.there().isEmpty() || !story.there().contains(p.getUUID()), "The menu opens on the world they stand in, and they stand in the old one");
        } finally {
            RebornAdmin.start(server, null, 2);
            FlareWatch.clear(server);
            turning.clear();
            fresh(server, p);
            eclipses(sky, was);
            for (ServerPlayer who : List.of(p, friend)) NewWorldTestSupport.forget(server, who.getUUID());
            OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), p, friend);
        }
        h.succeed();
    }

    private static Member member(MinecraftServer server, ServerPlayer p) {
        return AdminStory.cast(server).stream().filter(m -> m.id().equals(p.getUUID())).findFirst().orElse(null);
    }
    private static void put(GameTestHelper h, MinecraftServer server, ServerPlayer p, Line line) {
        Ask ask = AdminStory.ask(server, p, line.id());
        h.assertTrue(ask.refused().isEmpty() && !ask.changes().isEmpty(), line.title() + " can be gone to: " + ask);
        AdminStory.go(server, p, line.id());
        h.assertTrue(stands(server, Side.NEW, p).equals(line.id()), "At " + line.title() + ", after " + ask.changes() + ": " + stands(server, Side.NEW, p) + ", " + RebornData.get(server));
        h.assertTrue(AdminStory.ask(server, p, line.id()).refused().contains("already"), "and nothing is left to change: " + AdminStory.ask(server, p, line.id()));
    }

    /** The story goes over the wire whole, with every line's mark, however long the names in it are. */
    @GameTest(template = "rewind_empty", batch = "admin.story.packet")
    public static void theStoryFitsItsPacket(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        var admin = OfflineAdminGameTests.operator(h);
        try {
            AdminStatePayload state = AdminService.state(admin, true, admin.getUUID(), "");
            for (Side side : Side.values()) for (Line line : AdminLayout.lines(side))
                h.assertTrue(state.story().marks().stream().filter(m -> m.line().equals(line.id()) && !m.now().isEmpty() || m.line().equals(line.id()) && side == Side.NEW).count() == 1, line.title() + " has its mark, and how it stands");
            Story story = new Story(state.story().marks(), List.of(new Member(UUID.randomUUID(), "Sixteen_letters_", true, "not in the town")),
                    new Ask("duel:fight", List.of("x".repeat(400), "Sylar is out."), "y".repeat(900), List.of("They are healed.", "z".repeat(400)), "w".repeat(900)), List.of(UUID.randomUUID()), "The duel. He walks out.");
            AdminStatePayload whole = new AdminStatePayload(true, false, 20, List.of(), state.players(), state.world(), state.events(), state.diagnostics(), "", List.of(), story);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
            AdminStatePayload.STREAM_CODEC.encode(buffer, whole);
            AdminStatePayload back = AdminStatePayload.STREAM_CODEC.decode(buffer);
            h.assertTrue(back.story().equals(story) && buffer.readableBytes() == 0, "The same story comes out");
            h.assertTrue(back.story().ask().changes().getFirst().length() == 256, "What is too long for it is cut short, not refused");
            var action = new AdminActionPayload(Action.STORY_WAIT, admin.getUUID(), UUID.randomUUID().toString(), 1);
            AdminActionPayload.STREAM_CODEC.encode(buffer, action);
            h.assertTrue(AdminActionPayload.STREAM_CODEC.decode(buffer).equals(action), "and the names' buttons");
        } finally { OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin); }
        h.succeed();
    }

    /** However long the lines on the World page and a player's page get, and however many edits wait: opening the console never drops whoever opened it. */
    @GameTest(template = "rewind_empty", batch = "admin.story.packet")
    public static void theLongestStateStillFitsItsPacket(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        String longest = "x".repeat(3000);
        List<String> many = java.util.Collections.nCopies(5000, longest);
        var player = new AdminStatePayload.PlayerEntry(UUID.randomUUID(), longest, "", false, 0, 0, 0, 0, 0, false, false, longest, longest, longest, false, longest, many, many, List.of(), List.of(), longest, many);
        var state = new AdminStatePayload(true, false, 20, List.of(), List.of(player), new AdminStatePayload.World(longest, longest, longest, longest, 3), List.of(), many, longest, many);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
        AdminStatePayload.STREAM_CODEC.encode(buffer, state);
        AdminStatePayload back = AdminStatePayload.STREAM_CODEC.decode(buffer);
        h.assertTrue(buffer.readableBytes() == 0, "It is read whole");
        h.assertTrue(back.world().sylar().endsWith("…") && back.world().flags() == 3, "A line too long is cut short, and what comes after it is still right");
        h.assertTrue(back.players().getFirst().pending().size() == 64 && back.players().getFirst().objectives().size() == 64, "A list too long is cut short");
        // What there really is has to fit whole: a command cut off the end of the list is a command nobody finds.
        var admin = OfflineAdminGameTests.operator(h);
        try {
            AdminStatePayload real = AdminService.state(admin, true, admin.getUUID(), "");
            AdminStatePayload.STREAM_CODEC.encode(buffer, real);
            AdminStatePayload came = AdminStatePayload.STREAM_CODEC.decode(buffer);
            h.assertTrue(came.commands().equals(real.commands()) && !real.commands().isEmpty(), "Every command arrives (" + real.commands().size() + ")");
            h.assertTrue(came.events().size() == real.events().size() && came.diagnostics().equals(real.diagnostics()), "and every event (" + real.events().size() + ")");
            HeroesEvolved.LOGGER.info("The console carries {} commands, {} events, {} diagnostics", real.commands().size(), real.events().size(), real.diagnostics().size());
        } finally { OfflineAdminGameTests.cleanUp(server, new GameProfile(UUID.randomUUID(), "none"), admin); }
        h.succeed();
    }
}
