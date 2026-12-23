package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gui.screen.AdminScreen;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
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
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/** Operator console at normal and compact GUI scales, including actual button requests and cleanup. */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AdminPreview {
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;
    private static int objectivesBefore = -1;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void act(Minecraft mc, AdminActionPayload.Action action, int value) {
        onServer(mc, p -> AdminService.handle(p, new AdminActionPayload(action, p.getUUID(), "", value)));
    }

    private static void shot(String name) { pending = "admin-" + name + ".png"; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.admin")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Admin-" + System.currentTimeMillis(),
                    new LevelSettings("Admin preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        if (mc.screen instanceof AdminScreen screen)
            for (var child : screen.children())
                if (child instanceof net.minecraft.client.gui.components.AbstractWidget widget) widget.setTooltip(null);
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 4, 4);
        switch (++worldTicks) {
            case 130 -> onServer(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
            case 150 -> onServer(mc, p -> {
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                var world = p.getServer().overworld();
                for (int cx = 92; cx <= 95; cx++) for (int cz = -2; cz <= 1; cz++) world.setChunkForced(cx, cz, true);
                p.teleportTo(world, 1500.5, -60, -8.5, 0, 10);
                p.serverLevel().setDayTime(6000);
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, PowerIntroHistory.empty().with(ModAbilities.SUPERSPEED_ID));
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
                PlayerProgressionService.setLevel(p, 4);
                p.teleportTo(p.serverLevel(), 1500.5, -60, -8.5, 0, 10);
                System.out.println("ADMIN_STAGE dimension=" + p.level().dimension().location() + " underfoot=" + p.level().getBlockState(p.blockPosition().below()));
                // A bell and a few villagers, for the village events.
                p.serverLevel().setBlockAndUpdate(new BlockPos(1500, -60, 0), Blocks.BELL.defaultBlockState()
                        .setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
                for (int i = 0; i < 4; i++) {
                    var v = EntityType.VILLAGER.create(p.serverLevel());
                    v.moveTo(1500.5 + (i - 1.5) * 3, -60, 3.5, 180, 0);
                    p.serverLevel().addFreshEntity(v);
                }
            });
            case 165 -> act(mc, AdminActionPayload.Action.TOGGLE_GOD_MODE, 0);
            case 170 -> { AdminScreen.showPlayer(); onServer(mc, AdminService::open); }
            case 185 -> shot("1-player");
            case 186 -> scrollBottom(mc);
            case 187 -> shot("12-player-tools");
            case 188 -> { if (mc.screen instanceof AdminScreen s) s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, 100); }
            case 190 -> { AdminScreen.showWorld(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 198 -> shot("2-world");
            case 205 -> { AdminScreen.showEvent("meltdown"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 215 -> click(mc, "60 seconds");
            case 245 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 255 -> { check(mc, "meltdown", true); shot("3-world-meltdown"); }
            case 258 -> { AdminScreen.showIncidents(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 259 -> shot("5-incidents");
            case 260 -> act(mc, AdminActionPayload.Action.MELTDOWN_CANCEL, 0);
            case 266 -> act(mc, AdminActionPayload.Action.GIVE_RADIO, 0);
            case 270 -> { AdminScreen.showEvent("overload"); act(mc, AdminActionPayload.Action.STOP_ECLIPSE, 0); }
            case 275 -> click(mc, "Blizzard");
            case 290 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 300 -> { check(mc, "overload", true); shot("4-overload"); }
            case 305 -> onServer(mc, p -> System.out.println("ADMIN_RADIO " + p.getInventory().items.stream()
                    .filter(s -> !s.isEmpty()).map(s -> s.getItem() + " " + s.getComponents()).toList()));
            case 310 -> click(mc, "Cancel event");
            case 325 -> { AdminScreen.showDebug(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 335 -> { check(mc, "overload", false); shot("6-debug"); }
            case 340 -> scrollBottom(mc);
            case 345 -> shot("7-debug-tools");
            case 350 -> click(mc, "Cancel all events");
            case 355 -> { if (mc.screen instanceof AdminScreen s) s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, 100); }
            case 356 -> click(mc, "Replay tips");
            case 360 -> click(mc, "Give civilian journal");
            case 366 -> onServer(mc, p -> {
                var data = p.getData(ModDataAttachments.GUIDANCE);
                boolean book = p.getInventory().items.stream().anyMatch(s -> s.is(net.minecraft.world.item.Items.WRITABLE_BOOK)
                        && s.get(net.minecraft.core.component.DataComponents.WRITABLE_BOOK_CONTENT) != null);
                PreviewQuiet.report("ADMIN_GUIDANCE " + (data.enabled() && data.seen() == 0 && book ? "PASS" : "FAIL") + ": reset receipts and actual journal delivery");
            });
            case 370 -> { AdminScreen.showStory(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 380 -> shot("8-story");
            case 390 -> { AdminScreen.showPlayer(); mc.options.guiScale().set(3); mc.resizeDisplay(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 400 -> shot("9-compact-player");
            case 405 -> { AdminScreen.showEvent("company"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 415 -> shot("10-compact-events");
            case 420 -> scrollBottom(mc);
            case 425 -> shot("11-compact-controls");
            case 430 -> { AdminScreen.showCommands(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 440 -> {
                var commands = com.jayptucker.heroesevolved.network.ClientAdminState.get().commands();
                PreviewQuiet.report("ADMIN_COMMANDS " + (commands.stream().anyMatch(c -> c.startsWith("/heroesevolved village project"))
                        && commands.stream().anyMatch(c -> c.startsWith("/heroesevolved mimic gift")) ? "PASS" : "FAIL") + ": live registered commands " + commands.size());
                shot("13-compact-commands");
            }
            case 445 -> {
                if (mc.screen instanceof AdminScreen s) {
                    var search = s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.EditBox box
                            && box.getMessage().getString().equals("Filter mod commands")).findFirst().orElse(null);
                    s.setFocused(search);
                    for (char letter : "trace".toCharArray()) s.charTyped(letter, 0);
                }
            }
            case 450 -> {
                if (mc.screen instanceof AdminScreen s) {
                    long visible = s.children().stream().filter(c -> c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith("/heroesevolved trace ")).count();
                    PreviewQuiet.report("ADMIN_COMMAND_FILTER " + (visible == 2 ? "PASS" : "FAIL") + ": " + visible + " trace commands after typing");
                }
                shot("14-compact-command-search");
            }
            case 455 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); }
            case 460 -> shot("15-command-search");
            case 465 -> click(mc, "/heroesevolved trace list");
            case 470 -> {
                boolean editor = mc.screen instanceof net.minecraft.client.gui.screens.ChatScreen
                        && mc.screen.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.components.EditBox box
                        && box.getValue().equals("/heroesevolved trace list"));
                PreviewQuiet.report("ADMIN_COMMAND_TEMPLATE " + (editor ? "PASS" : "FAIL") + ": opened in chat without submitting");
                shot("16-command-template");
            }
            // The Time field settings row: as it comes, a size larger and catching PvP only, then reset.
            case 475 -> { mc.setScreen(null); AdminScreen.showEvent(com.jayptucker.heroesevolved.admin.AdminEvents.SETTINGS);
                onServer(mc, p -> { com.jayptucker.heroesevolved.time.TimeFieldSettings.defaults(); AdminService.open(p); }); }
            case 490 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.SETTINGS, false); shot("17-time-settings"); }
            case 495 -> click(mc, "Fields: 128 > 160");
            case 505 -> click(mc, "Catches: Everyone > PvP only");
            case 515 -> {
                check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.SETTINGS, true);
                boolean shown = com.jayptucker.heroesevolved.network.ClientAdminState.get().events().stream().anyMatch(row ->
                        row.id().equals(com.jayptucker.heroesevolved.admin.AdminEvents.SETTINGS) && row.starts().contains("Fields: 160 > 192")
                                && row.starts().contains("Catches: PvP only > No players"));
                boolean saved = com.jayptucker.heroesevolved.time.TimeFlow.radius() == 160;
                PreviewQuiet.report("ADMIN_SETTINGS " + (shown && saved ? "PASS" : "FAIL") + ": the row shows 160 and PvP only, the server reads " + com.jayptucker.heroesevolved.time.TimeFlow.radius());
                shot("18-time-settings-changed");
            }
            case 520 -> click(mc, "Reset to defaults");
            case 530 -> {
                check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.SETTINGS, false);
                PreviewQuiet.report("ADMIN_SETTINGS " + (com.jayptucker.heroesevolved.time.TimeFlow.radius() == 128 ? "PASS" : "FAIL") + ": reset to 128");
            }
            // An offline player: found by typing in the search, edited, the edits shown waiting, one cancelled.
            case 535 -> { mc.setScreen(null); onServer(mc, AdminPreview::saveAwayPlayer); }
            case 545 -> { AdminScreen.showPlayer(); onServer(mc, AdminService::open); }
            case 555 -> type(mc, "Find a player", "away");
            case 565 -> click(mc, "○ Away_Hero");
            case 575 -> {
                var away = selected(mc);
                PreviewQuiet.report("ADMIN_OFFLINE " + (away != null && !away.online() && away.level() == 7 && away.powerId().endsWith("quake")
                        ? "PASS" : "FAIL") + ": found by search, read from the saved file: " + away);
                shot("19-offline-selected");
            }
            case 580 -> click(mc, "15");
            case 585 -> click(mc, "+1,000");
            case 590 -> click(mc, "Defense");
            case 595 -> click(mc, "Take 1 point");
            case 605 -> { if (mc.screen instanceof AdminScreen s) s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, 100); }
            case 610 -> {
                var away = selected(mc);
                boolean travel = mc.screen instanceof AdminScreen s && s.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.components.Button b
                        && b.getMessage().getString().equals("Go to player") && b.active);
                PreviewQuiet.report("ADMIN_OFFLINE " + (away != null && away.pending().size() == 4 && !travel ? "PASS" : "FAIL")
                        + ": four edits wait (one takes a skill point), travel offered=" + travel + " (" + (away == null ? "-" : away.pending()) + ")");
                shot("20-offline-pending");
            }
            case 615 -> click(mc, "Cancel");
            case 625 -> {
                var away = selected(mc);
                onServer(mc, p -> PreviewQuiet.report("ADMIN_OFFLINE " + (com.jayptucker.heroesevolved.admin.OfflineEdits.get(p.getServer())
                        .pending(away == null ? p.getUUID() : away.id()).size() == 3 ? "PASS" : "FAIL") + ": one cancelled from the menu, three wait"));
                shot("21-offline-cancelled");
            }
            case 630 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 640 -> shot("22-compact-offline");
            // The skill tree reset: the operator's own Superspeed tree (online) and Away_Hero's (offline, waits).
            case 645 -> {
                mc.options.guiScale().set(2); mc.resizeDisplay();
                onServer(mc, p -> {
                    PlayerProgressionService.setPowerLevel(p, 10);
                    String power = ModAbilities.SUPERSPEED_ID.getPath();
                    var support = com.jayptucker.heroesevolved.skills.SkillCatalog.styles(power).stream().filter(n -> n.role().equals("support")).findFirst().orElseThrow();
                    boolean bought = com.jayptucker.heroesevolved.skills.SkillTreeService.purchase(p, support.id());
                    int learned = 0;
                    for (var node : com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(power))
                        if (learned < 4 && com.jayptucker.heroesevolved.skills.SkillTreeService.purchase(p, node.id())) learned++;
                    bought &= learned == 4;
                    com.jayptucker.heroesevolved.skills.SkillTreeService.sync(p);
                    PreviewQuiet.report("ADMIN_TREE " + (bought ? "PASS" : "FAIL") + ": a class and four Superspeed skills learned to reset");
                    AdminService.open(p);
                });
            }
            case 655 -> click(mc, mc.player.getName().getString());
            case 665 -> click(mc, "Reset tree…");
            case 670 -> {
                var me = mine(mc);
                var tree = me == null || me.trees().isEmpty() ? null : me.trees().getFirst();
                PreviewQuiet.report("ADMIN_TREE " + (tree != null && tree.learned().size() == 4 && tree.spent() > 0 && tree.role().equals("Support") ? "PASS" : "FAIL")
                        + ": live status shows the tree before the reset: " + tree);
                boolean confirm = reveal(mc, "Confirm reset");
                PreviewQuiet.report("ADMIN_TREE " + (confirm ? "PASS" : "FAIL") + ": the reset asks to confirm before anything is sent");
                shot("23-reset-confirm");
            }
            case 675 -> click(mc, "Confirm reset");
            case 685 -> {
                var me = mine(mc);
                var tree = me == null || me.trees().isEmpty() ? null : me.trees().getFirst();
                PreviewQuiet.report("ADMIN_TREE " + (tree != null && tree.learned().isEmpty() && tree.spent() == 0 && tree.role().equals("Support")
                        && tree.free() == tree.earned() ? "PASS" : "FAIL") + ": refunded, class kept, every earned point free: " + tree);
                shot("24-reset-done");
            }
            case 690 -> click(mc, "○ Away_Hero +3");
            case 700 -> click(mc, "Class: keep");
            case 705 -> click(mc, "Reset tree…");
            case 710 -> shot("25-offline-reset-confirm");
            case 715 -> click(mc, "Confirm reset");
            case 725 -> {
                var away = selected(mc);
                boolean waits = away != null && away.pending().stream().anyMatch(line -> line.startsWith("Reset Quake skill tree and class"));
                PreviewQuiet.report("ADMIN_TREE " + (waits ? "PASS" : "FAIL") + ": the offline reset waits for their login: " + (away == null ? "-" : away.pending()));
                if (mc.screen instanceof AdminScreen s) s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, 100);
            }
            case 728 -> shot("26-offline-reset-waiting");
            case 735 -> onServer(mc, p -> {
                // A village with two bells eight blocks apart, made into two towns the way versions before 1.2 did.
                var level = p.serverLevel();
                for (BlockPos bell : new BlockPos[]{new BlockPos(1540, -60, 0), new BlockPos(1548, -60, 0)}) {
                    level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
                    com.jayptucker.heroesevolved.village.VillageMemory.rememberApart(level, bell);
                }
            });
            case 740 -> { AdminScreen.showEvent(com.jayptucker.heroesevolved.admin.AdminEvents.TOWNS); onServer(mc, AdminService::open); }
            case 755 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.TOWNS, true); shot("27-duplicate-towns"); }
            case 760 -> click(mc, "Merge now");
            case 775 -> { onServer(mc, AdminService::open); }
            case 790 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.TOWNS, false); shot("28-towns-merged"); }
            // The Discord link with no token: NOT CONNECTED, where the token goes, its buttons off.
            case 800 -> { AdminScreen.showEvent(com.jayptucker.heroesevolved.admin.AdminEvents.DISCORD); onServer(mc, AdminService::open); }
            case 815 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.DISCORD, false); shot("29-discord-link"); }
            // The Players page's objectives (December 2026): pick one, Complete, and it shows as done in the live status.
            case 825 -> { AdminScreen.showPlayer(); onServer(mc, AdminService::open); }
            case 835 -> click(mc, mc.player.getName().getString());
            case 845 -> {
                var me = mine(mc);
                objectivesBefore = me == null ? -1 : me.objectives().size();
                boolean shown = reveal(mc, "Complete") && reveal(mc, "Complete all");
                PreviewQuiet.report("ADMIN_OBJECTIVES " + (shown && objectivesBefore >= 0 ? "PASS" : "FAIL")
                        + ": the Players page offers Complete and Complete all (" + objectivesBefore + " done)");
                shot("30-objectives");
            }
            case 850 -> click(mc, "Complete");
            case 870 -> {
                var me = mine(mc);
                int after = me == null ? -1 : me.objectives().size();
                PreviewQuiet.report("ADMIN_OBJECTIVES " + (after == objectivesBefore + 1 ? "PASS" : "FAIL")
                        + ": Complete marks one objective done in the live status (" + objectivesBefore + " -> " + after + ")");
                reveal(mc, "Complete all");
                shot("31-objective-completed");
            }
            // The solar flare's row: started and cleared from its buttons, the live status following.
            case 875 -> { mc.setScreen(null); AdminScreen.showStory("flare"); onServer(mc, AdminService::open); }
            case 890 -> { check(mc, "flare", false); shot("32-flare-row"); }
            case 895 -> click(mc, "Start the countdown");
            case 905 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 915 -> {
                check(mc, "flare", true);
                onServer(mc, p -> PreviewQuiet.report("ADMIN_FLARE " + (com.jayptucker.heroesevolved.flare.SolarFlare.begun(p.getServer()) ? "PASS" : "FAIL")
                        + ": Start the countdown began it on the server: " + com.jayptucker.heroesevolved.flare.SolarFlare.status(p.getServer())));
                shot("33-flare-started");
            }
            case 920 -> click(mc, "Clear the flare");
            case 930 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 940 -> check(mc, "flare", false);
            // Claire's row: her call put on air from its button, then reset.
            case 945 -> { AdminScreen.showStory("claire"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 955 -> { check(mc, "claire", false); shot("34-claire-row"); }
            case 960 -> click(mc, "Call now");
            case 970 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 980 -> { check(mc, "claire", true); shot("35-claire-calling"); }
            case 985 -> click(mc, "Reset Claire");
            case 995 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 1005 -> check(mc, "claire", false);
            // The switches of the old world's events: the new world's row, the old world's, one switched off and put back.
            case 1010 -> { AdminScreen.showEvent("events_new"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 1018 -> { check(mc, "events_new", false); shot("36-events-new-world"); }
            case 1020 -> { AdminScreen.showEvent("events_old"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 1028 -> { check(mc, "events_old", false); shot("37-events-old-world"); }
            case 1030 -> click(mc, "The Company: on > off");
            case 1040 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 1050 -> { check(mc, "events_old", true); scrollBottom(mc); }
            case 1053 -> shot("38-events-company-off");
            case 1056 -> {
                AdminScreen.showEvent("company");
                if (mc.screen instanceof AdminScreen s) { s.onStateUpdated(); s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, 100); }
            }
            case 1062 -> shot("39-company-switched-off");
            case 1064 -> { AdminScreen.showEvent("events_old"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 1068 -> click(mc, "Reset to defaults");
            case 1078 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 1088 -> check(mc, "events_old", false);
            // The cutscenes: played from its button on the operator themself (the console gets out of its way), then stopped.
            case 1100 -> { AdminScreen.showStory(com.jayptucker.heroesevolved.admin.AdminEvents.SHOW); onServer(mc, AdminService::open); }
            case 1115 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.SHOW, false); shot("40-cutscenes"); }
            case 1120 -> click(mc, "Adrift in space");
            case 1245 -> {
                boolean on = com.jayptucker.heroesevolved.client.hole.DriftFilm.playing();
                PreviewQuiet.report("ADMIN_CUTSCENE " + (on && mc.screen == null ? "PASS" : "FAIL") + ": Adrift in space plays (" + on + ") with nothing over it: "
                        + (mc.screen == null ? "no screen" : mc.screen.getClass().getSimpleName()));
                onServer(mc, AdminService::open);
            }
            case 1260 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.SHOW, true); shot("41-cutscene-playing"); }
            case 1265 -> click(mc, "Cancel event");
            case 1280 -> {
                PreviewQuiet.report("ADMIN_CUTSCENE " + (com.jayptucker.heroesevolved.client.hole.DriftFilm.playing() ? "FAIL" : "PASS") + ": Cancel stops it");
                mc.setScreen(null);
                AdminScreen.showEvent(com.jayptucker.heroesevolved.admin.AdminEvents.CUTSCENES);
                onServer(mc, AdminService::open);
            }
            // Each one's switch.
            case 1295 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.CUTSCENES, false); click(mc, "Claire taken: on"); }
            case 1310 -> { check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.CUTSCENES, true); shot("42-cutscene-switches"); }
            case 1315 -> click(mc, "Reset to defaults");
            case 1330 -> check(mc, com.jayptucker.heroesevolved.admin.AdminEvents.CUTSCENES, false);
            // The new world's row, and who carries the shards of Hiro's sword.
            case 1340 -> { AdminScreen.showStory("newworld"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 1350 -> shot("43-new-world-row");
            case 1352 -> scrollBottom(mc);
            case 1357 -> shot("44-new-world-row-end");
            case 1360 -> click(mc, "Selected carries the sword's shards");
            case 1370 -> { onServer(mc, p -> PreviewQuiet.report("ADMIN_BEARER " + (com.jayptucker.heroesevolved.worldwalking.Bearer.is(p) ? "PASS" : "FAIL") + ": the selected player carries the shards")); act(mc, AdminActionPayload.Action.REFRESH, 0); }
            case 1380 -> shot("45-bearer-set");
            case 1385 -> click(mc, "Nobody carries the shards");
            case 1395 -> onServer(mc, p -> PreviewQuiet.report("ADMIN_BEARER " + (com.jayptucker.heroesevolved.worldwalking.Bearer.is(p) ? "FAIL" : "PASS") + ": nobody does again"));
            // Overgrowth's gardens: three sprouts, ripened from the row, then withered.
            // Entropy's row: grey arms, a foe gone old in all four places, and all of it put back.
            case 1403 -> {
                onServer(mc, p -> {
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY)
                            .unlock(com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY));
                    var foe = net.minecraft.world.entity.EntityType.ZOMBIE.create(p.serverLevel());
                    foe.setNoAi(true); foe.setInvulnerable(true); foe.setPersistenceRequired(); foe.moveTo(p.getX() + 4, p.getY(), p.getZ(), 90, 0);
                    p.serverLevel().addFreshEntity(foe);
                });
                AdminScreen.showEvent("entropy"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated();
            }
            case 1410 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 1420 -> { check(mc, "entropy", false); shot("46-entropy-row"); }
            case 1424 -> click(mc, "Fill selected's arms");
            case 1434 -> click(mc, "Age every foe within 10 blocks of selected");
            case 1444 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 1454 -> { check(mc, "entropy", true); shot("47-entropy-aged"); }
            case 1458 -> click(mc, "Cancel event");
            case 1468 -> act(mc, AdminActionPayload.Action.REFRESH, 0);
            case 1478 -> { check(mc, "entropy", false); shot("48-entropy-put-back"); }
            case 1485 -> onServer(mc, p -> {
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                        p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(com.jayptucker.heroesevolved.newpower.NewPowers.OVERGROWTH));
                EveryPowerDrill.command(p, "heroesevolved power replace " + p.getGameProfile().getName() + " overgrowth");
                com.jayptucker.heroesevolved.overgrowth.OvergrowthPreviewLink.burrs(p, p.position().add(3, .1, 0), 3, 1.5);
            });
            case 1515 -> { act(mc, AdminActionPayload.Action.REFRESH, 0); AdminScreen.showEvent("garden"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 1525 -> { shot("49-garden-row"); click(mc, "Ripen selected's plants"); }
            case 1540 -> { onServer(mc, p -> PreviewQuiet.report("ADMIN_GARDEN " + (com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.status(p.getServer()).contains("(3 ripe)") ? "PASS" : "FAIL") + ": the row ripens a garden")); act(mc, AdminActionPayload.Action.REFRESH, 0); }
            case 1550 -> { shot("50-garden-ripe"); click(mc, "Clear selected's plants"); }
            case 1565 -> onServer(mc, p -> PreviewQuiet.report("ADMIN_GARDEN " + (com.jayptucker.heroesevolved.overgrowth.OvergrowthAdmin.status(p.getServer()).contains("0 plants") ? "PASS" : "FAIL") + ": and clears it"));
            // Who gets which new power: set and marked for people who aren't there, moved, cleared; refused once theirs has woken.
            case 1575 -> { onServer(mc, p -> {
                var server = p.getServer();
                com.jayptucker.heroesevolved.newworld.CrossedPreviewLink.crossed(server, away("Claire_B"), "Claire_B", ModAbilities.CRYOKINESIS_ID);
                com.jayptucker.heroesevolved.newworld.CrossedPreviewLink.crossed(server, away("Hiro_N"), "Hiro_N", ModAbilities.TIME_MANIPULATION_ID);
                com.jayptucker.heroesevolved.newworld.CrossedPreviewLink.crossed(server, p.getUUID(), p.getGameProfile().getName(), ModAbilities.QUAKE_ID);
            }); AdminScreen.showPlayer(); act(mc, AdminActionPayload.Action.REFRESH, 0); }
            case 1580 -> clear(mc, "Find a player");
            case 1590 -> { scrollTop(mc); click(mc, "○ Claire_B"); }
            case 1595 -> { scrollTop(mc); reveal(mc, "Clear all"); }
            case 1600 -> shot("51-new-power-players-page");
            case 1605 -> click(mc, "Redshift");
            case 1615 -> click(mc, "Priority");
            case 1625 -> { newPower(mc, "Claire_B", "redshift", true, "set and marked for somebody who isn't there"); shot("52-new-power-set-offline"); }
            case 1630 -> { AdminScreen.showStory("newpowers"); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); scrollTop(mc); }
            case 1635 -> { click(mc, "○ Hiro_N"); scrollTop(mc); }
            case 1645 -> shot("53-new-power-story-page");
            case 1650 -> { reveal(mc, "Clear all"); click(mc, "Redshift"); }
            case 1660 -> { newPower(mc, "Hiro_N", "redshift", false, "moved to them"); newPower(mc, "Claire_B", "", true, "and away from the one who had it"); shot("54-new-power-moved"); }
            case 1665 -> click(mc, "Clear");
            case 1675 -> { newPower(mc, "Hiro_N", "", false, "cleared"); click(mc, "○ Mohinder_S"); }
            case 1685 -> click(mc, "Priority");
            case 1695 -> { newPower(mc, "Mohinder_S", "", true, "a second priority player"); click(mc, "Sunborn"); }
            case 1705 -> { newPower(mc, "Mohinder_S", "sunborn", true, "set for somebody who hasn't crossed"); click(mc, mc.player.getGameProfile().getName()); }
            case 1715 -> { scrollTop(mc); reveal(mc, "Clear all"); click(mc, "Aurora"); }
            case 1725 -> { newPower(mc, mc.player.getGameProfile().getName(), "", false, "refused: theirs has woken"); shot("55-new-power-refused"); }
            case 1730 -> scrollBottom(mc);
            case 1735 -> shot("56-new-power-everyone");
            case 1740 -> { scrollTop(mc); click(mc, "Clear all"); }
            case 1750 -> { newPower(mc, "Claire_B", "", false, "all cleared"); newPower(mc, "Mohinder_S", "", false, "all cleared"); scrollTop(mc); }
            case 1755 -> shot("57-new-power-cleared");
            // The same section where the menu is small.
            case 1760 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); AdminScreen.showPlayer(); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); scrollTop(mc); reveal(mc, "Clear all"); }
            case 1770 -> shot("58-new-power-compact");
            case 1780 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    /** A player who has played and logged out: a saved file at Level 7 with a dormant power, and a name on record. */
    private static void saveAwayPlayer(ServerPlayer operator) {
        var server = operator.getServer();
        var profile = new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("Away_Hero".getBytes()), "Away_Hero");
        var body = new net.neoforged.neoforge.common.util.FakePlayer(server.overworld(), profile);
        body.setPos(1520.5, -60, 12.5);
        body.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.QUAKE_ID));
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

    private static void scrollBottom(Minecraft mc) {
        if (mc.screen instanceof AdminScreen s) s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, -100);
    }

    private static void click(Minecraft mc, String label) {
        if (!(mc.screen instanceof AdminScreen s)) { PreviewQuiet.report("ADMIN_INPUT FAIL: screen closed for " + label); return; }
        for (int attempt = 0; attempt < 40; attempt++) {
            for (var child : s.children()) if (child instanceof net.minecraft.client.gui.components.Button b
                    && b.getMessage().getString().equals(label) && b.active) {
                s.mouseClicked(b.getX() + b.getWidth() / 2.0, b.getY() + 10, 0);
                PreviewQuiet.report("ADMIN_INPUT PASS: " + label); return;
            }
            s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, -1);
        }
        PreviewQuiet.report("ADMIN_INPUT FAIL: missing button " + label);
    }

    /** Scrolls the page until a button shows, without clicking it. */
    private static boolean reveal(Minecraft mc, String label) {
        if (!(mc.screen instanceof AdminScreen s)) return false;
        for (int attempt = 0; attempt < 40; attempt++) {
            if (s.children().stream().anyMatch(c -> c instanceof net.minecraft.client.gui.components.Button b
                    && b.getMessage().getString().equals(label))) return true;
            s.mouseScrolled(s.width / 2.0 + 60, s.height / 2.0, 0, -1);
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
