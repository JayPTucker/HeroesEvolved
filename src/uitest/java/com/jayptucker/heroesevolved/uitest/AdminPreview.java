package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.admin.AdminLayout;
import com.jayptucker.heroesevolved.admin.AdminLayout.Page;
import com.jayptucker.heroesevolved.admin.AdminLayout.Part;
import com.jayptucker.heroesevolved.admin.AdminLayout.Side;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.admin.GodModeService;
import com.jayptucker.heroesevolved.admin.PlayerItemsMenu;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gui.screen.AdminScreen;
import com.jayptucker.heroesevolved.gui.screen.PlayerItemsScreen;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.network.ClientAdminState;
import com.jayptucker.heroesevolved.newworld.CrossedPreviewLink;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * The admin menu, pressed and photographed: every page of both worlds at the normal and the compact scale, the story and
 * "Go to here", the search, the question in red, and what its buttons ask the server for.
 * {@code ./gradlew runClient --init-script tools/admin-preview.init.gradle}; {@code -Ponly=pages,story,...}
 * runs some parts alone (pages, compact, story, tools, offline, moves, powers, items; import, the builds of an old world; and jump, neither unasked: jump takes the player to
 * every stop of the story, or to {@code -Pjumps=reveal:cut,town,...}, in that order, from a brand new world).
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AdminPreview {
    private static final Set<String> ONLY = Set.of(System.getProperty("heroes.preview.only", "pages,compact,story,tools,offline,moves,powers,items").split(","));
    /** What happens, in order: something done, a wait in ticks, or something waited for. */
    private static final List<Object> SCRIPT = new ArrayList<>();
    private record Until(String what, BooleanSupplier done) {}
    private static boolean started;
    private static int ticks, worldTicks, index, waiting;
    private static String pending;
    private static int objectivesBefore = -1;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void act(Minecraft mc, AdminActionPayload.Action action, int value) {
        onServer(mc, p -> AdminService.handle(p, new AdminActionPayload(action, p.getUUID(), "", value)));
    }

    // ------------------------------------------------------------------
    // Writing the script
    // ------------------------------------------------------------------

    private static final Minecraft MC = Minecraft.getInstance();
    private static void then(Runnable does) { SCRIPT.add(does); }
    private static void pause(int ticks) { SCRIPT.add(ticks); }
    private static void until(String what, BooleanSupplier done) { SCRIPT.add(new Until(what, done)); }
    private static void server(Consumer<ServerPlayer> does) { then(() -> onServer(MC, does)); }
    private static void photo(String name) { pause(3); then(() -> pending = "admin-" + name + ".png"); pause(2); }
    /** The menu opened anew, wherever {@code where} says. */
    private static void open(Runnable where) { then(() -> { MC.setScreen(null); where.run(); onServer(MC, AdminService::open); }); pause(8); }
    /** The menu, open already, turned to something else. */
    private static void turn(Runnable where) { then(() -> { where.run(); if (MC.screen instanceof AdminScreen s) s.onStateUpdated(); }); pause(3); }
    private static void press(String label) { then(() -> click(MC, label)); pause(8); }
    /** A button that asks first, and the yes. */
    private static void sure(String label) { press(label); then(() -> PreviewQuiet.report("ADMIN_ASKS " + (has("Yes: " + label) ? "PASS" : "FAIL") + ": " + label)); press("Yes: " + label); }
    private static void fresh() { then(() -> act(MC, AdminActionPayload.Action.REFRESH, 0)); pause(6); }
    private static void row(String id, boolean active) { then(() -> check(MC, id, active)); }
    private static void test(String name, String what, BooleanSupplier right) { then(() -> PreviewQuiet.report(name + " " + (right.getAsBoolean() ? "PASS" : "FAIL") + ": " + what)); }
    /** Checked where the server's state is. */
    private static void asks(String name, String what, java.util.function.Predicate<ServerPlayer> right) { server(p -> PreviewQuiet.report(name + " " + (right.test(p) ? "PASS" : "FAIL") + ": " + what)); pause(4); }
    private static void scale(int to) { then(() -> { MC.options.guiScale().set(to); MC.resizeDisplay(); if (MC.screen instanceof AdminScreen s) s.onStateUpdated(); }); pause(3); }
    private static boolean has(String label) { return MC.screen instanceof AdminScreen s && s.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(label)); }
    private static String stands(Side side) {
        for (var m : ClientAdminState.get().story().marks()) if (m.state() == 1 && AdminLayout.lines(side).stream().anyMatch(l -> l.id().equals(m.line()))) return m.line();
        return "";
    }
    private static boolean wants(String part) { return ONLY.contains(part); }

    private static void script() {
        pause(20);
        server(AdminPreview::stage);
        pause(20);
        // The new world has its first town, so Chapter One runs, and three have fallen into it together.
        if (wants("pages") || wants("compact") || wants("story")) {
            until("a first town", () -> { var w = NewWorld.world(MC.getSingleplayerServer()); return w != null && FirstTown.ready(w); });
            server(p -> {
                PreviewQuiet.report("ADMIN_TOWN " + (FirstTown.plan(NewWorld.world(p.getServer())) != null ? "PASS" : "FAIL") + ": the new world has a first town");
                for (String name : new String[] {"Claire_B", "Hiro_N"}) CrossedPreviewLink.crossed(p.getServer(), away(name), name, null);
            });
            pause(5);
        }
        if (wants("pages")) pages("", 2);
        if (wants("compact")) pages("compact-", 3);
        scale(2);
        if (wants("story")) story();
        if (wants("tools")) tools();
        if (wants("offline")) offline();
        if (wants("moves")) moves();
        if (wants("powers")) powers();
        if (wants("items")) items();
        if (wants("import")) imported();
        if (wants("jump")) jumps();
        then(PreviewQuiet::quit);
    }

    private static void stage(ServerPlayer p) {
        com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
        var world = p.getServer().overworld();
        for (int cx = 92; cx <= 95; cx++) for (int cz = -2; cz <= 1; cz++) world.setChunkForced(cx, cz, true);
        p.teleportTo(world, 1500.5, -60, -8.5, 0, 10);
        // (Out in the open: the superflat has the bunker standing on the ground at its first spawn.)
        world.setDefaultSpawnPos(new BlockPos(1500, -60, -30), 0);
        world.setDayTime(6000);
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, PowerIntroHistory.empty().with(ModAbilities.SUPERSPEED_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
        PlayerProgressionService.setLevel(p, 4);
        System.out.println("ADMIN_STAGE dimension=" + p.level().dimension().location() + " underfoot=" + p.level().getBlockState(p.blockPosition().below()));
        // A bell and a few villagers, for the village events; and somebody who has played and gone.
        world.setBlockAndUpdate(new BlockPos(1500, -60, 0), Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        for (int i = 0; i < 4; i++) {
            var v = EntityType.VILLAGER.create(world);
            v.moveTo(1500.5 + (i - 1.5) * 3, -60, 3.5, 180, 0);
            world.addFreshEntity(v);
        }
        saveAwayPlayer(p);
    }

    /** Every page of both worlds, as an admin first sees it, and everything on each page's list. */
    private static void pages(String size, int scale) {
        scale(scale);
        for (Side side : Side.values()) {
            String at = size + (side == Side.OLD ? "old-" : "new-");
            open(() -> AdminScreen.show(side, Page.PLAYER));
            photo(at + "1-player");
            for (Part part : new Part[] {Part.LEVEL, Part.SKILLS, Part.TRAVEL, Part.BODY, Part.OBJECTIVES, Part.MORE}) { turn(() -> AdminScreen.showPart(side, part)); photo(at + "1-player-" + part.name().toLowerCase(java.util.Locale.ROOT)); }
            turn(() -> AdminScreen.show(side, Page.STORY));
            photo(at + "2-story");
            for (int i = 1; i <= 3; i++) { then(() -> { if (MC.screen instanceof AdminScreen s) s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_PAGE_DOWN, 0, 0); }); photo(at + "2-story-down-" + i); }
            for (Page page : new Page[] {Page.FIGHTS, Page.WORLD, Page.POWERS, Page.SERVER}) {
                String of = at + (page.ordinal() + 1) + "-" + page.name().toLowerCase(java.util.Locale.ROOT);
                for (var group : AdminLayout.groups(side, page)) for (var place : group.places()) {
                    turn(() -> AdminScreen.showPlace(place.id()));
                    if (scale == 2) then(() -> { if (MC.screen instanceof AdminScreen s) for (var c : s.children()) if (c instanceof net.minecraft.client.gui.components.Button b && MC.font.width(b.getMessage()) > b.getWidth() - 8)
                        PreviewQuiet.report("ADMIN_CUT FAIL: no room for \"" + b.getMessage().getString() + "\" with " + place.id() + " open"); });
                    // At the compact scale the first of each page is enough: what differs is only the words.
                    if (scale == 2 || place == AdminLayout.groups(side, page).getFirst().places().getFirst()) photo(of + "-" + place.id());
                }
            }
            turn(() -> AdminScreen.show(side, Page.COMMANDS));
            photo(at + "7-commands");
        }
        // Every line of the story, open.
        if (scale == 2) for (Side side : Side.values()) for (var line : AdminLayout.lines(side)) { turn(() -> AdminScreen.showLine(line.id())); photo("line-" + side.name().toLowerCase(java.util.Locale.ROOT) + "-" + (line.number() < 10 ? "0" : "") + line.number() + "-" + line.id()); }
        // The search, and the question in red.
        open(() -> AdminScreen.show(Side.OLD, Page.PLAYER));
        then(() -> type(MC, "Search both worlds", "navig"));
        photo(size + "search");
        then(() -> clear(MC, "Search both worlds"));
        turn(() -> AdminScreen.showPlace(AdminLayout.STOP));
        press("Cancel all events");
        photo(size + "asks");
        press("Back");
        test("ADMIN_ASKS", "Back does nothing and the menu is as it was", () -> !has("Back") && has("Cancel all events"));
    }

    /** The story: where it opens, "Go to here" with its question, who has to be there, and a cutscene shown. */
    private static void story() {
        // It opens at the world the player is in, with the story where it stands.
        open(() -> AdminScreen.show(Side.NEW, Page.STORY));
        then(() -> MC.setScreen(null)); pause(3);
        server(AdminService::open); pause(8);
        test("ADMIN_STORY", "opens on the old world, where they stand", () -> has("Go to here…") || has("The story is here"));
        photo("story-1-opens-here");
        turn(() -> AdminScreen.showLine("duel"));
        press("Go to here…");
        photo("story-2-go-asks");
        asks("ADMIN_STORY", "asking changes nothing", p -> com.jayptucker.heroesevolved.data.EclipseSavedData.get(p.getServer().overworld()).neverEclipsed());
        press("Only change the story");
        fresh();
        test("ADMIN_STORY", "the story is at the duel", () -> stands(Side.OLD).equals("duel"));
        photo("story-3-gone");
        turn(() -> AdminScreen.showLine("eclipse"));
        press("Go to here…");
        photo("story-4-refused");
        press("Back");
        // The film: shown from its line, stopped from the top of the page, and switched off and on beside it.
        turn(() -> AdminScreen.showLine("crossing"));
        then(() -> clickNth(MC, "Show", 0));
        pause(125);
        then(() -> PreviewQuiet.report("ADMIN_CUTSCENE " + (com.jayptucker.heroesevolved.client.hole.DriftFilm.playing() && MC.screen == null ? "PASS" : "FAIL") + ": Adrift in space plays with nothing over it"));
        open(() -> AdminScreen.showLine("crossing"));
        row(AdminEvents.SHOW, true);
        photo("story-5-showing");
        press("Stop the showing");
        fresh();
        test("ADMIN_CUTSCENE", "Stop the showing stops it", () -> !com.jayptucker.heroesevolved.client.hole.DriftFilm.playing());
        turn(() -> AdminScreen.showLine("wayback"));
        then(() -> clickNth(MC, "On", 1)); pause(8);
        row(AdminEvents.CUTSCENES, true);
        photo("story-6-switched-off");
        pause(30); // (the config file is read again half a second after it is written, which undid a second press at just that moment)
        press("Off"); pause(20); fresh();
        row(AdminEvents.CUTSCENES, false);
        // Who has to be there, and the new world's story.
        open(() -> AdminScreen.showPlace(AdminLayout.CAST));
        photo("story-7-cast");
        press("Take off the list");
        test("ADMIN_CAST", "one is off the list", () -> ClientAdminState.get().story().cast().stream().filter(m -> !m.waited()).count() == 1);
        photo("story-8-cast-off");
        press("Put back");
        test("ADMIN_CAST", "and on it again", () -> ClientAdminState.get().story().cast().stream().allMatch(m -> m.waited()));
        turn(() -> AdminScreen.showLine("navigator"));
        press("Go to here…");
        press("Only change the story");
        asks("ADMIN_STORY", "Chapter One is aboard the ship", p -> Reborn.at(p.getServer(), Beat.ABOARD));
        fresh();
        test("ADMIN_STORY", "and the page says so", () -> stands(Side.NEW).equals("navigator"));
        photo("story-9-chapter-one");
        // The search goes to what it finds, across the worlds.
        then(() -> type(MC, "Search both worlds", "too fast"));
        pause(3);
        then(() -> click(MC, "Sylar: too fast"));
        pause(4);
        test("ADMIN_SEARCH", "an answer in the other world is gone to", () -> has("Go to here…") && !has("Take off the list"));
        photo("story-10-found");
    }

    private static volatile int pressed;
    /** Somebody else online, standing by {@code p}. */
    private static void friend(ServerPlayer p, String name) {
        var server = p.getServer();
        var q = new net.neoforged.neoforge.common.util.FakePlayer(p.serverLevel(), new com.mojang.authlib.GameProfile(away(name), name)) {
            // (A FakePlayer never ticks, so nobody was told of what it holds changing: Hiro's sword looked whole after it broke.)
            private final java.util.Map<net.minecraft.world.entity.EquipmentSlot, ItemStack> shown = new java.util.EnumMap<>(net.minecraft.world.entity.EquipmentSlot.class);
            @Override public void tick() {
                List<com.mojang.datafixers.util.Pair<net.minecraft.world.entity.EquipmentSlot, ItemStack>> now = new ArrayList<>();
                for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                    ItemStack has = getItemBySlot(slot);
                    if (ItemStack.matches(shown.getOrDefault(slot, ItemStack.EMPTY), has)) continue;
                    shown.put(slot, has.copy());
                    now.add(com.mojang.datafixers.util.Pair.of(slot, has.copy()));
                }
                if (!now.isEmpty()) serverLevel().getChunkSource().broadcast(this, new net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket(getId(), now));
            }
        };
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        q.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server, connection, q,
                net.minecraft.server.network.CommonListenerCookie.createInitial(q.getGameProfile(), false)) {
            @Override public boolean hasChannel(net.minecraft.resources.ResourceLocation id) { return true; }
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {}
        };
        q.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        q.moveTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
        p.connection.send(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(q)));
        p.serverLevel().addNewPlayer(q);
        com.jayptucker.heroesevolved.admin.JumpPreviewLink.online(q);
        GodModeService.set(q, true);
    }

    /** "Go to here" that takes them there: the first by the menu's own buttons, and then every other. */
    private static void jumps() {
        List<String> to = new ArrayList<>();
        String asked = System.getProperty("heroes.preview.jumps", "all");
        if (!asked.equals("all")) to.addAll(List.of(asked.split(",")));
        else {
            // The end of the old story from a world nobody has played in; then every stop as they come; then back across the worlds.
            to.add("reveal:cut");
            for (Side side : Side.values()) for (var line : AdminLayout.lines(side)) for (var stop : line.stops()) {
                // (Somebody testing a boss dies to it: they are brought back on the way.)
                if (line.id().equals("seal") && stop.id().equals("two") || line.id().equals("director") && stop.id().equals("three")) to.add("dies");
                to.add(line.id() + (stop.id().isEmpty() ? "" : ":" + stop.id()));
            }
            to.addAll(List.of("duel", "director", "wither:two", "flare:push", "lastday"));
        }
        // (Four go to the new world, never one: three stand-ins go everywhere with them.)
        server(p -> { for (String name : List.of("Ando", "Monica", "Micah")) friend(p, name); });
        String first = to.getFirst();
        int colon = first.indexOf(':');
        var line = AdminLayout.line(colon < 0 ? first : first.substring(0, colon));
        open(() -> AdminScreen.showLine(line.id()));
        photo("jump-00-line");
        press(colon < 0 ? "Go to here…" : line.stop(first.substring(colon + 1)).title() + "…");
        photo("jump-00-asks");
        then(() -> click(MC, "Take everyone online"));
        test("ADMIN_JUMP", "the menu closes to take them there", () -> MC.screen == null);
        for (int i = 0; i < to.size(); i++) {
            String at = to.get(i), name = String.format("jump-%02d-%s", i + 1, at.replace(':', '-'));
            if (at.equals("dies")) {
                server(p -> { GodModeService.set(p, false); p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE); });
                pause(30);
                test("ADMIN_JUMP", "dead, looking at the death screen", () -> MC.screen instanceof net.minecraft.client.gui.screens.DeathScreen);
                photo(name);
                continue;
            }
            // The hole eats the End to the last block, as it does once the story is over.
            if (at.equals("eaten")) {
                server(p -> com.jayptucker.heroesevolved.admin.JumpPreviewLink.eat(p));
                until(at, com.jayptucker.heroesevolved.admin.JumpPreviewLink::eaten);
                continue;
            }
            // Whoever is at the keyboard has Space-Time and Hiro's sword from here on, not one of the stand-ins.
            if (at.equals("mine")) {
                server(com.jayptucker.heroesevolved.admin.JumpPreviewLink::mine);
                pause(10);
                continue;
            }
            if (at.equals("suits")) { server(com.jayptucker.heroesevolved.admin.JumpPreviewLink::suits); continue; }
            // He splits into copies in the middle of his fight, so the next place is gone to with them out and a stolen charge in him.
            if (at.equals("clones")) {
                server(com.jayptucker.heroesevolved.admin.JumpPreviewLink::split);
                pause(70);
                photo(name);
                server(p -> { String now = com.jayptucker.heroesevolved.admin.JumpPreviewLink.sylars();
                    PreviewQuiet.report("ADMIN_JUMP " + (now.contains(" 0 cop") || !now.contains("charge") ? "FAIL" : "PASS") + ": before the next jump, " + now); });
                continue;
            }
            // The same at the end of Chapter One: its last film, right through to the title and past it.
            if (at.equals("ends")) {
                then(() -> {
                    boolean on = com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing();
                    PreviewQuiet.report("ADMIN_JUMP " + (on ? "PASS" : "FAIL") + ": the film is " + (on ? "" : "not ") + "on this screen");
                });
                for (int k = 0; k < 24; k++) { pause(25); photo(name + String.format("-%02d", k)); }
                until(at, com.jayptucker.heroesevolved.admin.JumpPreviewLink::done);
                continue;
            }
            // Nobody does anything more: the story goes on from there by itself, until the hole has them all.
            if (at.equals("goeson")) {
                until(at, () -> com.jayptucker.heroesevolved.admin.JumpPreviewLink.taken());
                server(p -> PreviewQuiet.report("ADMIN_JUMP " + (com.jayptucker.heroesevolved.admin.JumpPreviewLink.dragons() == 0 ? "PASS" : "FAIL") + ": it went on by itself, with "
                        + com.jayptucker.heroesevolved.admin.JumpPreviewLink.dragons() + " Dragons left | " + com.jayptucker.heroesevolved.admin.JumpPreviewLink.around(p)));
                photo(name);
                continue;
            }
            int n = i;
            // (The server may be busy for longer than any pause: asked for is asked for only once it has answered.)
            if (i > 0) server(p -> { AdminService.handle(p, new AdminActionPayload(AdminActionPayload.Action.STORY_GO, p.getUUID(), at, 3)); pressed = n; });
            pause(5);
            until(at, () -> pressed >= n && !com.jayptucker.heroesevolved.admin.JumpPreviewLink.busy() && !com.jayptucker.heroesevolved.admin.JumpPreviewLink.last().isEmpty());
            server(p -> PreviewQuiet.report("ADMIN_JUMP " + (com.jayptucker.heroesevolved.admin.JumpPreviewLink.arrived(at) ? "PASS" : "FAIL") + ": " + at + " | "
                    + com.jayptucker.heroesevolved.admin.JumpPreviewLink.last() + " | " + com.jayptucker.heroesevolved.admin.JumpPreviewLink.around(p)));
            // (He splits, and he takes a charge: neither goes along to the next place, nor waits in the End for whoever comes back.)
            server(p -> { String now = com.jayptucker.heroesevolved.admin.JumpPreviewLink.sylars();
                boolean his = at.startsWith("reveal");
                PreviewQuiet.report("ADMIN_JUMP " + (now.endsWith(" 0 copies") && (his || now.startsWith("0 ")) ? "PASS" : "FAIL") + ": in the End at " + at + ": " + now + " | armor " + com.jayptucker.heroesevolved.admin.JumpPreviewLink.left(p)); });
            pause(30);
            // (Which film is on this screen, and how far in: one place's film once went on over the next place's.)
            if (at.equals("run") || at.startsWith("run:")) then(() -> {
                float t = com.jayptucker.heroesevolved.client.reborn.DoorFilm.t(0);
                boolean right = switch (at) { case "run:door" -> t >= 0 && t < 200; case "run:sky" -> t > 400; default -> t < 0; };
                PreviewQuiet.report("ADMIN_JUMP " + (right ? "PASS" : "FAIL") + ": the last film at " + at + " is " + (t < 0 ? "not on this screen" : (int) t + " ticks in"));
            });
            // (The two who stand in that street in the story, whoever is let go to it and from wherever.)
            if (at.equals("barn")) then(() -> {
                String who = java.util.stream.StreamSupport.stream(MC.level.entitiesForRendering().spliterator(), false)
                        .filter(e -> e instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity).map(e -> ((com.jayptucker.heroesevolved.story.actor.StoryActorEntity) e).role().name()).sorted().toList().toString();
                PreviewQuiet.report("ADMIN_JUMP " + (who.contains("LILY") && who.contains("PETER_OLD") ? "PASS" : "FAIL") + ": in the street at barn: " + who);
            });
            photo(name + "-a");
            // (It is their second look at it that shows the scene, so nothing may kill them before that.)
            server(p -> GodModeService.set(p, true));
            // (The last cut: once more as the blade bursts, and then whether it is broken, there and on this screen.)
            boolean cut = at.equals("reveal:cut");
            if (cut) { pause(66); photo(name + "-burst"); }
            pause(cut ? 64 : 130);
            photo(name + "-b");
            if (at.equals("reveal:charge")) server(p -> { String now = com.jayptucker.heroesevolved.admin.JumpPreviewLink.sylars(), left = com.jayptucker.heroesevolved.admin.JumpPreviewLink.left(p);
                PreviewQuiet.report("ADMIN_JUMP " + (now.contains("charge") && left.contains(" 0%") ? "PASS" : "FAIL") + ": he has taken it: " + now + " | armor " + left); });
            // (A Dragon where it is to be fought, and none anywhere after it: one flew over Sylar's last cut once.)
            boolean seal = List.of("seal", "seal:two", "seal:three").contains(at);
            if (seal || at.startsWith("reveal:") || at.equals("hole")) server(p -> PreviewQuiet.report("ADMIN_JUMP "
                    + (com.jayptucker.heroesevolved.admin.JumpPreviewLink.dragons() == (seal ? 1 : 0) ? "PASS" : "FAIL") + ": " + com.jayptucker.heroesevolved.admin.JumpPreviewLink.dragons() + " Dragons at " + at));
            if (cut) server(p -> PreviewQuiet.report("ADMIN_JUMP " + com.jayptucker.heroesevolved.admin.JumpPreviewLink.broken(p, id -> MC.level.getEntity(id))));
            if (i > 0 && to.get(i - 1).equals("dies")) test("ADMIN_JUMP", "back from the dead, and in the game", () -> MC.screen == null && MC.player.isAlive());
        }
        // (What was asked of the server about the last place is answered before the game closes.)
        pause(20);
    }

    /** What the buttons ask the server for, and that their rows show it. */
    private static void tools() {
        then(() -> act(MC, AdminActionPayload.Action.TOGGLE_GOD_MODE, 1));
        // Tips and a journal, on the Player page.
        open(() -> AdminScreen.showPart(Side.OLD, Part.OBJECTIVES));
        press("Replay tips"); press("Give civilian journal"); press("Give tuned radio");
        asks("ADMIN_GUIDANCE", "reset receipts, a real journal and a radio", p -> {
            var data = p.getData(ModDataAttachments.GUIDANCE);
            return data.enabled() && data.seen() == 0 && p.getInventory().items.stream().anyMatch(s -> s.is(net.minecraft.world.item.Items.WRITABLE_BOOK)
                    && s.get(net.minecraft.core.component.DataComponents.WRITABLE_BOOK_CONTENT) != null);
        });
        turn(() -> AdminScreen.showPlace(AdminLayout.STOP));
        sure("Cancel all events");
        // Commands: listed, searched, opened in chat.
        turn(() -> AdminScreen.show(Side.OLD, Page.COMMANDS));
        test("ADMIN_COMMANDS", "live registered commands", () -> ClientAdminState.get().commands().stream().anyMatch(c -> c.startsWith("/heroesevolved village project"))
                && ClientAdminState.get().commands().stream().anyMatch(c -> c.startsWith("/heroesevolved mimic gift")));
        then(() -> type(MC, "Filter mod commands", "trace"));
        pause(3);
        test("ADMIN_COMMAND_FILTER", "two trace commands after typing", () -> MC.screen instanceof AdminScreen s && s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b
                && b.getMessage().getString().startsWith("/heroesevolved trace ")).count() == 2);
        photo("tools-3-commands");
        press("/heroesevolved trace list");
        test("ADMIN_COMMAND_TEMPLATE", "opened in chat without submitting", () -> MC.screen instanceof net.minecraft.client.gui.screens.ChatScreen
                && MC.screen.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.components.EditBox box && box.getValue().equals("/heroesevolved trace list")));
        // Settings: changed, saved, and back to the mod's own.
        server(p -> com.jayptucker.heroesevolved.time.TimeFieldSettings.defaults());
        open(() -> AdminScreen.showPlace("timesettings"));
        row(AdminEvents.SETTINGS, false);
        press("Fields: 128 > 160"); press("Catches: Everyone > PvP only");
        row(AdminEvents.SETTINGS, true);
        test("ADMIN_SETTINGS", "the row shows 160 and PvP only, and the server reads it", () -> has("Fields: 160 > 192") && has("Catches: PvP only > No players") && com.jayptucker.heroesevolved.time.TimeFlow.radius() == 160);
        photo("tools-4-settings");
        press("Reset to defaults");
        row(AdminEvents.SETTINGS, false);
        test("ADMIN_SETTINGS", "reset to 128", () -> com.jayptucker.heroesevolved.time.TimeFlow.radius() == 128);
        // An event's own switch, pressed on its own row: the row of switches shows it.
        turn(() -> AdminScreen.showPlace("travellers"));
        press("Starts by itself: on"); fresh();
        row(AdminEvents.EVENTS_OLD, true);
        test("ADMIN_SWITCH", "travellers no longer start by themselves", () -> has("Starts by itself: off") && !com.jayptucker.heroesevolved.events.WorldEvent.TRAVELLERS.setting(false).get());
        photo("tools-5-own-switch");
        turn(() -> AdminScreen.showPlace("events"));
        photo("tools-6-switches");
        press("Reset to defaults"); fresh();
        row(AdminEvents.EVENTS_OLD, false);
        // Two towns made of one village, merged (it asks first).
        server(p -> {
            for (BlockPos bell : new BlockPos[] {new BlockPos(1540, -60, 0), new BlockPos(1548, -60, 0)}) {
                p.serverLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
                com.jayptucker.heroesevolved.village.VillageMemory.rememberApart(p.serverLevel(), bell);
            }
        });
        pause(5);
        open(() -> AdminScreen.showPlace("towns"));
        row(AdminEvents.TOWNS, true);
        sure("Merge now"); pause(8); fresh();
        row(AdminEvents.TOWNS, false);
        // The old world's flare, and Claire's call.
        turn(() -> AdminScreen.showPlace("flare_old"));
        press("Start the countdown"); fresh();
        row("flare", true);
        asks("ADMIN_FLARE", "the countdown began on the server", p -> com.jayptucker.heroesevolved.flare.SolarFlare.begun(p.getServer()));
        press("Clear the flare"); fresh();
        row("flare", false);
        turn(() -> AdminScreen.showLine("call"));
        press("Call now"); fresh();
        row("claire", true);
        photo("tools-7-claire-calling");
        sure("Reset Claire"); fresh();
        row("claire", false);
        // Who carries the shards.
        turn(() -> AdminScreen.showPlace("player_crossing"));
        press("Selected carries the sword's shards");
        asks("ADMIN_BEARER", "the selected player carries the shards", com.jayptucker.heroesevolved.worldwalking.Bearer::is);
        press("Nobody carries the shards");
        asks("ADMIN_BEARER", "nobody does again", p -> !com.jayptucker.heroesevolved.worldwalking.Bearer.is(p));
        // And the hilt, which opens the shop's door.
        turn(() -> AdminScreen.showPlace("player_hilt"));
        press("Selected knows the shop's door: yes / no"); press("Hand selected the hilt");
        asks("ADMIN_HILT", "the selected player knows the door and has the hilt", p -> com.jayptucker.heroesevolved.worldwalking.ShopDoor.knows(p) && com.jayptucker.heroesevolved.worldwalking.Hilt.has(p));
        photo("tools-7-hilt");
        press("Shut selected's door"); press("Selected knows the shop's door: yes / no");
        asks("ADMIN_HILT", "and never heard of it again", p -> !com.jayptucker.heroesevolved.worldwalking.ShopDoor.knows(p));
        // Entropy and Overgrowth.
        server(p -> {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY)
                    .unlock(com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY));
            var foe = EntityType.ZOMBIE.create(p.serverLevel());
            foe.setNoAi(true); foe.setInvulnerable(true); foe.setPersistenceRequired(); foe.moveTo(p.getX() + 4, p.getY(), p.getZ(), 90, 0);
            p.serverLevel().addFreshEntity(foe);
        });
        turn(() -> AdminScreen.showPlace("entropy")); fresh();
        row("entropy", false);
        press("Fill selected's arms"); press("Age every foe within 10 blocks of selected"); fresh();
        row("entropy", true);
        photo("tools-8-entropy");
        press("Take the age off everything"); fresh();
        row("entropy", false);
        server(p -> {
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(com.jayptucker.heroesevolved.newpower.NewPowers.OVERGROWTH));
            EveryPowerDrill.command(p, "heroesevolved power replace " + p.getGameProfile().getName() + " overgrowth");
            com.jayptucker.heroesevolved.overgrowth.OvergrowthPreviewLink.burrs(p, p.position().add(3, .1, 0), 3, 1.5);
        });
        pause(30);
        turn(() -> AdminScreen.showPlace("garden")); fresh();
        press("Ripen selected's plants"); pause(8);
        asks("ADMIN_GARDEN", "the row ripens a garden", p -> com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.status(p.getServer()).contains("(3 ripe)"));
        press("Clear selected's plants"); pause(8);
        asks("ADMIN_GARDEN", "and clears it", p -> com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.status(p.getServer()).contains("0 plants"));
        // An objective, marked done from the Player page.
        open(() -> AdminScreen.showPart(Side.OLD, Part.OBJECTIVES));
        then(() -> { var me = mine(MC); objectivesBefore = me == null ? -1 : me.objectives().size(); });
        press("Complete"); fresh();
        test("ADMIN_OBJECTIVES", "Complete marks one objective done", () -> mine(MC) != null && mine(MC).objectives().size() == objectivesBefore + 1);
    }

    /** As in a real game, with Volume One untold: the World page, and an old world's builds looked for and brought. By itself: it goes by a menu with one side. */
    private static void imported() {
        then(() -> com.jayptucker.heroesevolved.story.VolumeOne.tell(false));
        server(com.jayptucker.heroesevolved.builds.ImportPreviewLink::make);
        pause(40);
        open(() -> AdminScreen.show(Side.NEW, Page.WORLD));
        photo("import-1-world");
        turn(() -> AdminScreen.showPlace("builds_import"));
        photo("import-2-old-worlds");
        press("Look in \"" + com.jayptucker.heroesevolved.builds.ImportPreviewLink.WORLD + "\"");
        until("the old world to be looked through", com.jayptucker.heroesevolved.builds.ImportPreviewLink::looked);
        fresh();
        test("ADMIN_IMPORT", "the marked build and the home round a bed are found", () -> com.jayptucker.heroesevolved.builds.ImportPreviewLink.found() == 2);
        photo("import-3-found");
        press("Bring all 2 found");
        until("both to be read", () -> com.jayptucker.heroesevolved.builds.ImportPreviewLink.brought(MC.getSingleplayerServer().getPlayerList().getPlayers().getFirst()) == 2);
        fresh();
        photo("import-4-brought");
        for (Page page : new Page[] {Page.PLAYER, Page.STORY, Page.POWERS, Page.FIGHTS, Page.SERVER}) { turn(() -> AdminScreen.show(Side.NEW, page)); photo("import-5-" + page.name().toLowerCase(java.util.Locale.ROOT)); pause(20); }
    }

    /** Somebody who isn't here: found, read from their file, edited, the edits waiting; and the skill tree's reset. */
    private static void offline() {
        server(p -> {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
            PlayerProgressionService.setPowerLevel(p, 10);
            String power = ModAbilities.SUPERSPEED_ID.getPath();
            var support = com.jayptucker.heroesevolved.skills.SkillCatalog.styles(power).stream().filter(n -> n.role().equals("support")).findFirst().orElseThrow();
            boolean bought = com.jayptucker.heroesevolved.skills.SkillTreeService.purchase(p, support.id());
            int learned = 0;
            for (var node : com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power))
                if (learned < 4 && com.jayptucker.heroesevolved.skills.SkillTreeService.purchase(p, node.id())) learned++;
            com.jayptucker.heroesevolved.skills.SkillTreeService.sync(p);
            PreviewQuiet.report("ADMIN_TREE " + (bought && learned == 4 ? "PASS" : "FAIL") + ": a class and four Superspeed skills learned to reset");
        });
        pause(5);
        open(() -> AdminScreen.show(Side.OLD, Page.PLAYER));
        then(() -> type(MC, "Find a player", "away"));
        pause(8);
        press("○ Away_Hero");
        test("ADMIN_OFFLINE", "found by search, read from the saved file", () -> { var away = selected(MC); return away != null && !away.online() && away.level() == 7 && away.powerId().endsWith("quake"); });
        photo("offline-1-selected");
        press("15"); press("+1,000"); press("Defense"); press("Take 1 point");
        test("ADMIN_OFFLINE", "four edits wait, and travel isn't offered", () -> selected(MC) != null && selected(MC).pending().size() == 4
                && reveal(MC, "Go to player") && MC.screen.children().stream().noneMatch(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals("Go to player") && b.active));
        then(() -> scrollTop(MC));
        photo("offline-2-waiting");
        press("Cancel");
        test("ADMIN_OFFLINE", "one cancelled from the menu, three wait", () -> selected(MC) != null && selected(MC).pending().size() == 3);
        scale(3); photo("offline-3-compact"); scale(2);
        press("Reset tree…"); press("Confirm reset");
        test("ADMIN_TREE", "an offline reset waits for their login", () -> selected(MC) != null && selected(MC).pending().stream().anyMatch(line -> line.startsWith("Reset Geokinesis skill tree")));
        then(() -> click(MC, MC.player.getName().getString())); pause(8);
        test("ADMIN_TREE", "live status shows the tree before the reset", () -> mine(MC) != null && !mine(MC).trees().isEmpty() && mine(MC).trees().getFirst().learned().size() == 4 && mine(MC).trees().getFirst().role().equals("Support"));
        press("Reset tree…");
        test("ADMIN_TREE", "it asks before anything is sent", () -> reveal(MC, "Confirm reset"));
        photo("offline-4-tree-asks");
        press("Confirm reset"); fresh();
        test("ADMIN_TREE", "refunded, class kept, every point free", () -> { var tree = mine(MC).trees().getFirst(); return tree.learned().isEmpty() && tree.spent() == 0 && tree.role().equals("Support") && tree.free() == tree.earned(); });
        then(() -> clear(MC, "Find a player")); pause(6);
    }

    /** A power goes from somebody who left to somebody who is here; then both are let have the same. */
    private static void moves() {
        String me = MC.getUser().getName();
        server(p -> {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
            var owners = com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(p.getServer());
            owners.claim(ModAbilities.SUPERSPEED_ID, p.getUUID());
            owners.claim(ModAbilities.PHASING_ID, away("Away_Hero"));
        });
        pause(5);
        open(() -> AdminScreen.showPart(Side.OLD, Part.POWER));
        press("○ Away_Hero");
        choose("Geokinesis");
        test("ADMIN_MOVE", "nobody else has it: nothing to share", () -> reveal(MC, "Move Geokinesis to " + me));
        photo("move-1-away");
        press("Move Geokinesis to " + me);
        photo("move-2-asks");
        press("Yes: Move Geokinesis to " + me);
        test("ADMIN_MOVE", "it is theirs, asleep as it was, and gone from the one who left", () -> mine(MC).powerId().endsWith(":phasing") && !mine(MC).awakened() && selected(MC).powerId().isEmpty() && selected(MC).pending().stream().noneMatch(line -> line.contains("Geokinesis")));
        photo("move-3-moved");
        scale(3); photo("move-3-compact"); scale(2);
        // And back to the one who left, beside whoever has it now.
        choose("Geokinesis");
        photo("share-1-who-has-it");
        press("Dormant");
        test("ADMIN_SHARE", "it asks first", () -> has("Yes: both") && selected(MC).pending().stream().noneMatch(line -> line.contains("Geokinesis")));
        photo("share-2-asks");
        press("Yes: both");
        test("ADMIN_SHARE", "waits for their login, as shared", () -> selected(MC).pending().stream().anyMatch(line -> line.startsWith("Give Geokinesis (dormant, shared)")));
        photo("share-3-waits");
        press("Cancel all waiting");
        then(() -> click(MC, me)); pause(8);
        photo("share-4-mine");
    }

    /** Somebody else's inventory, opened from their page and taken from. With {@code -Pcurios} and slots for it, their baubles too. */
    private static void items() {
        String her = "Mia_B";
        scale(2);
        server(p -> {
            friend(p, her);
            var q = p.getServer().getPlayerList().getPlayer(away(her));
            var theirs = q.getInventory();
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Items.TORCH, 32));
            Item[] pack = {Items.DIAMOND, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.IRON_INGOT, Items.SHULKER_BOX, Items.COOKED_BEEF, Items.REDSTONE, Items.BOOK};
            int[] many = {23, 5, 12, 64, 1, 17, 40, 1};
            for (int i = 0; i < pack.length; i++) theirs.setItem(9 + i * 3, new ItemStack(pack[i], many[i]));
            theirs.setItem(0, new ItemStack(Items.NETHERITE_SWORD));
            theirs.setItem(1, new ItemStack(Items.BOW));
            theirs.setItem(2, new ItemStack(Items.DIAMOND_PICKAXE));
            theirs.setItem(39, new ItemStack(Items.NETHERITE_HELMET));
            theirs.setItem(38, new ItemStack(Items.ELYTRA));
            theirs.setItem(36, new ItemStack(Items.DIAMOND_BOOTS));
            theirs.setItem(40, new ItemStack(Items.TOTEM_OF_UNDYING));
            Item[] worn = {Items.GOLD_NUGGET, Items.EMERALD, Items.NETHER_STAR, Items.HEART_OF_THE_SEA};
            var places = com.jayptucker.heroesevolved.compat.worn.WornGear.places(q);
            for (int i = 0; i < places.size() && i / 2 < worn.length; i += 2) places.get(i).set(new ItemStack(worn[i / 2]));
            PreviewQuiet.report("ADMIN_ITEMS baubles: " + places.size() + " slots");
        });
        pause(5);
        open(() -> AdminScreen.showPart(Side.OLD, Part.TRAVEL));
        until("the menu, with somebody else in it", () -> has(her));
        press(her);
        turn(() -> AdminScreen.showPart(Side.OLD, Part.TRAVEL));
        shot("items-1-button");
        press("Open inventory");
        until("their inventory", () -> MC.screen instanceof PlayerItemsScreen);
        pause(5);
        shot("items-2-open");
        then(() -> { if (itemsMenu().wears()) point(itemsMenu().getSlot(PlayerItemsMenu.THEIRS + 2)); });
        shot("items-2-bauble");
        then(() -> { if (itemsMenu().wears()) point(itemsMenu().getSlot(PlayerItemsMenu.THEIRS + 1)); });
        shot("items-2-empty");
        // What the first of their pack, their helmet and their first bauble are, straight to the admin.
        then(() -> { for (int slot : new int[] {0, 36, PlayerItemsMenu.THEIRS}) if (slot < PlayerItemsMenu.THEIRS || itemsMenu().wears()) quick(slot); });
        pause(10);
        shot("items-3-taken");
        asks("ADMIN_ITEMS", "off them and on the admin, and both screens agree", p -> {
            var q = p.getServer().getPlayerList().getPlayer(away(her));
            boolean same = true;
            for (int i = 0; i < p.containerMenu.slots.size(); i++) same &= ItemStack.matches(p.containerMenu.getSlot(i).getItem(), MC.player.containerMenu.getSlot(i).getItem());
            return same && q.getInventory().countItem(Items.DIAMOND) == 0 && p.getInventory().countItem(Items.DIAMOND) == 23 && q.getInventory().getItem(39).isEmpty() && p.getInventory().countItem(Items.NETHERITE_HELMET) == 1;
        });
        scale(3); shot("items-4-compact"); scale(2);
        then(() -> MC.screen.onClose());
        pause(4);
        test("ADMIN_ITEMS", "closed, it is back at the menu, on the same player", () -> MC.screen instanceof AdminScreen s && s.children().stream()
                .anyMatch(c -> c instanceof net.minecraft.client.gui.components.Button b && b.active && b.getMessage().getString().equals("Open inventory")));
        asks("ADMIN_ITEMS", "and closed on the server", p -> p.containerMenu == p.inventoryMenu);
        // She leaves while it is open.
        turn(() -> AdminScreen.showPart(Side.OLD, Part.TRAVEL));
        press("Open inventory");
        until("their inventory again", () -> MC.screen instanceof PlayerItemsScreen);
        server(p -> p.getServer().getPlayerList().getPlayer(away(her)).setHealth(0));
        pause(10);
        test("ADMIN_ITEMS", "it closes when they die", () -> !(MC.screen instanceof PlayerItemsScreen));
        shot("items-5-gone");
    }
    /** A photograph, and nothing more until it is taken: a slow machine draws fewer frames than it ticks. */
    private static void shot(String name) { photo(name); until("the photograph " + name, () -> pending == null); }
    /** The pointer over a slot. (The driver parks the real one in the corner.) */
    private static void point(net.minecraft.world.inventory.Slot slot) {
        var screen = (PlayerItemsScreen) MC.screen;
        double scale = MC.getWindow().getGuiScale();
        try {
            for (String axis : new String[] {"xpos", "ypos"}) {
                var at = net.minecraft.client.MouseHandler.class.getDeclaredField(axis);
                at.setAccessible(true);
                at.setDouble(MC.mouseHandler, scale * (axis.equals("xpos") ? screen.getGuiLeft() + slot.x + 8 : screen.getGuiTop() + slot.y + 8));
            }
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }
    private static PlayerItemsMenu itemsMenu() { return (PlayerItemsMenu) MC.player.containerMenu; }
    private static void quick(int slot) { MC.gameMode.handleInventoryMouseClick(itemsMenu().containerId, slot, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE, MC.player); }

    /** The power chooser turned until it shows {@code power}. */
    private static void choose(String power) {
        then(() -> {
            scrollTop(MC);
            for (int i = 0; i < 60 && !has(power); i++) clickNth(MC, ">", 0);
            PreviewQuiet.report("ADMIN_CHOOSE " + (has(power) ? "PASS" : "FAIL") + ": " + power);
        });
        pause(3);
    }

    /** Who gets which new power: set and marked for people who aren't there, moved, cleared; refused once theirs has woken. */
    private static void powers() {
        server(p -> {
            CrossedPreviewLink.crossed(p.getServer(), away("Claire_B"), "Claire_B", ModAbilities.CRYOKINESIS_ID);
            CrossedPreviewLink.crossed(p.getServer(), away("Hiro_N"), "Hiro_N", ModAbilities.TIME_MANIPULATION_ID);
            CrossedPreviewLink.crossed(p.getServer(), p.getUUID(), p.getGameProfile().getName(), ModAbilities.PHASING_ID);
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(com.jayptucker.heroesevolved.newpower.NewPowers.OVERGROWTH));
            EveryPowerDrill.command(p, "heroesevolved power replace " + p.getGameProfile().getName() + " overgrowth");
        });
        pause(5);
        open(() -> AdminScreen.showPlace(AdminLayout.CHOICES));
        press("○ Claire_B"); press("Redshift"); press("Priority");
        then(() -> newPower(MC, "Claire_B", "redshift", true, "set and marked for somebody who isn't there"));
        photo("powers-1-set");
        press("○ Hiro_N"); press("Redshift");
        then(() -> { newPower(MC, "Hiro_N", "redshift", false, "moved to them"); newPower(MC, "Claire_B", "", true, "and away from the one who had it"); });
        photo("powers-2-moved");
        press("Clear");
        then(() -> newPower(MC, "Hiro_N", "", false, "cleared"));
        // The same buttons on the Player page.
        press("○ Mohinder_S");
        turn(() -> AdminScreen.showPart(Side.NEW, Part.POWER));
        press("Priority"); press("Sunborn");
        then(() -> newPower(MC, "Mohinder_S", "sunborn", true, "set for somebody who hasn't crossed, on the Player page"));
        photo("powers-3-player-page");
        then(() -> click(MC, MC.player.getGameProfile().getName())); pause(8);
        press("Aurora");
        then(() -> newPower(MC, MC.player.getGameProfile().getName(), "", false, "refused: theirs has woken"));
        sure("Clear all");
        then(() -> { newPower(MC, "Claire_B", "", false, "all cleared"); newPower(MC, "Mohinder_S", "", false, "all cleared"); });
        // One that has woken goes from somebody who left to somebody who is here.
        String me = MC.getUser().getName();
        server(p -> {
            var redshift = com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT;
            var body = new net.neoforged.neoforge.common.util.FakePlayer(p.getServer().overworld(), new com.mojang.authlib.GameProfile(away("Claire_B"), "Claire_B"));
            body.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(redshift).unlock(redshift));
            save(p.getServer(), body);
            com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(p.getServer()).claim(redshift, body.getUUID());
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(redshift));
        });
        press("○ Claire_B");
        turn(() -> AdminScreen.showPart(Side.NEW, Part.POWER));
        then(() -> reveal(MC, "Move Redshift to " + me));
        photo("powers-4-move");
        press("Move Redshift to " + me);
        photo("powers-5-move-asks");
        press("Yes: Move Redshift to " + me);
        test("ADMIN_MOVE", "Redshift is awake in the one who is here", () -> mine(MC).powerId().endsWith(":redshift") && mine(MC).awakened());
        photo("powers-6-moved");
    }

    // ------------------------------------------------------------------
    // Running it
    // ------------------------------------------------------------------

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.admin")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            script();
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            // (With structures: the new world's first town is one.)
            mc.createWorldOpenFlows().createFreshLevel("Admin-" + System.currentTimeMillis(),
                    new LevelSettings("Admin preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(20261222L, true, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        if (mc.screen instanceof AdminScreen screen)
            for (var child : screen.children())
                if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget) widget.setTooltip(null);
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4, 4);
        if (++worldTicks < 130) return;
        while (index < SCRIPT.size()) {
            Object step = SCRIPT.get(index);
            if (step instanceof Integer ticks) {
                if (++waiting < ticks) return;
            } else if (step instanceof Until until) {
                if (!until.done().getAsBoolean()) {
                    if (++waiting < 8400) return;
                    PreviewQuiet.report("ADMIN_WAIT FAIL: waited seven minutes for " + until.what());
                }
            } else {
                try { ((Runnable) step).run(); }
                catch (RuntimeException error) { error.printStackTrace(); PreviewQuiet.report("ADMIN_STEP FAIL: " + error); }
            }
            index++; waiting = 0;
        }
    }

    /** A player who has played and logged out: a saved file at Level 7 with a dormant power, and a name on record. */
    private static void saveAwayPlayer(ServerPlayer operator) {
        var server = operator.getServer();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("Away_Hero".getBytes()), "Away_Hero");
        var body = new net.neoforged.neoforge.common.util.FakePlayer(server.overworld(), profile);
        body.setPos(1520.5, -60, 12.5);
        body.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.PHASING_ID));
        PlayerProgressionService.setPowerLevel(body, 7);
        save(server, body);
        com.jayptucker.heroesevolved.admin.OfflineEdits.get(server).seen(profile.getId(), profile.getName());
        String[] names = {"Mohinder_S", "Claire_B", "Hiro_N"};
        for (String name : names) {
            var other = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(name.getBytes()), name);
            save(server, new net.neoforged.neoforge.common.util.FakePlayer(server.overworld(), other));
            com.jayptucker.heroesevolved.admin.OfflineEdits.get(server).seen(other.getId(), name);
        }
    }

    private static void save(net.minecraft.server.MinecraftServer server, ServerPlayer body) {
        try {
            var file = com.jayptucker.heroesevolved.admin.OfflinePlayers.file(server, body.getUUID());
            Files.createDirectories(file.getParent());
            net.minecraft.nbt.NbtIo.writeCompressed(net.minecraft.nbt.NbtUtils.addCurrentDataVersion(body.saveWithoutId(new net.minecraft.nbt.CompoundTag())), file);
        } catch (Exception ex) { throw new RuntimeException(ex); }
    }

    private static com.jayptucker.heroesevolved.network.AdminStatePayload.PlayerEntry mine(Minecraft mc) {
        return com.jayptucker.heroesevolved.network.ClientAdminState.get().players().stream()
                .filter(p -> p.id().equals(mc.player.getUUID())).findFirst().orElse(null);
    }

    private static com.jayptucker.heroesevolved.network.AdminStatePayload.PlayerEntry selected(Minecraft mc) {
        return com.jayptucker.heroesevolved.network.ClientAdminState.get().players().stream()
                .filter(p -> p.name().equals("Away_Hero")).findFirst().orElse(null);
    }

    /** Types into one of the screen's text boxes as a player would. */
    private static void type(Minecraft mc, String box, String text) {
        if (!(mc.screen instanceof AdminScreen s)) { PreviewQuiet.report("ADMIN_INPUT FAIL: screen closed for " + box); return; }
        var field = s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox b
                && b.getMessage().getString().equals(box)).findFirst().orElse(null);
        if (field == null) { PreviewQuiet.report("ADMIN_INPUT FAIL: missing box " + box); return; }
        s.setFocused(field);
        for (char letter : text.toCharArray()) mc.screen.charTyped(letter, 0);
        PreviewQuiet.report("ADMIN_INPUT PASS: typed " + text);
    }

    private static java.util.UUID away(String name) { return java.util.UUID.nameUUIDFromBytes(name.getBytes()); }

    /** What the console shows as set and marked for {@code name}, from the state the server sent. */
    private static void newPower(Minecraft mc, String name, String set, boolean marked, String what) {
        var its = com.jayptucker.heroesevolved.network.ClientAdminState.get().players().stream().filter(p -> p.name().equals(name)).findFirst().map(p -> p.newPower()).orElse(null);
        boolean right = its != null && its.marked() == marked && its.set().equals(set.isEmpty() ? "" : "heroesevolved:" + set);
        PreviewQuiet.report("ADMIN_NEWPOWER " + (right ? "PASS" : "FAIL") + ": " + name + ", " + what + " (" + (its == null ? "not listed" : its.line()) + ")");
    }

    /** Empties one of the screen's text boxes, a letter at a time from the end. */
    private static void clear(Minecraft mc, String box) {
        for (int i = 0; i < 40; i++) {
            if (!(mc.screen instanceof AdminScreen s)) return;
            var field = s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox b && b.getMessage().getString().equals(box)).map(c -> (net.minecraft.client.gui.components.EditBox) c).findFirst().orElse(null);
            if (field == null || field.getValue().isEmpty()) return;
            s.setFocused(field);
            field.moveCursorToEnd(false);
            s.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE, 0, 0);
        }
    }

    private static void scrollTop(Minecraft mc) {
        if (mc.screen instanceof AdminScreen s) s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, 100);
    }

    private static void click(Minecraft mc, String label) { clickNth(mc, label, 0); }

    /** Presses the {@code nth} button called that among those in view, scrolling down from the top of the page until there is one. */
    private static void clickNth(Minecraft mc, String label, int nth) {
        if (!(mc.screen instanceof AdminScreen s)) { PreviewQuiet.report("ADMIN_INPUT FAIL: screen closed for " + label); return; }
        for (int attempt = 0; attempt < 90; attempt++) {
            var alike = s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.active
                    && (b.getMessage().getString().equals(label) || b.getMessage().getString().endsWith(" " + label) && b.getMessage().getString().matches("[✓●○▶] (\\d+\\. )?.*") && label.length() > 8)).toList();
            if (alike.size() > nth) {
                var b = (net.minecraft.client.gui.components.Button) alike.get(nth);
                s.mouseClicked(b.getX() + b.getWidth() / 2.0, b.getY() + 8, 0);
                PreviewQuiet.report("ADMIN_INPUT PASS: " + label); return;
            }
            if (attempt == 0) scrollTop(mc); else s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, -2);
        }
        PreviewQuiet.report("ADMIN_INPUT FAIL: missing button " + label);
    }

    /** Scrolls the page until a button shows, without clicking it. */
    private static boolean reveal(Minecraft mc, String label) {
        if (!(mc.screen instanceof AdminScreen s)) return false;
        for (int attempt = 0; attempt < 90; attempt++) {
            if (has(label)) return true;
            if (attempt == 0) scrollTop(mc); else s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, -2);
        }
        return false;
    }

    private static void check(Minecraft mc, String id, boolean active) {
        boolean actual = com.jayptucker.heroesevolved.network.ClientAdminState.get().events().stream()
                .anyMatch(e -> e.id().equals(id) && e.active());
        PreviewQuiet.report("ADMIN_STATE " + (actual == active ? "PASS" : "FAIL") + ": " + id + " active=" + actual);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent()); image.writeToFile(out);
            System.out.println("ADMIN_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
