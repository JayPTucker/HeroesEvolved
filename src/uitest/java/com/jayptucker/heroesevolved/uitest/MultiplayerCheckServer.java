package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * The server half of the multiplayer check ({@code tools/multiplayer-check.init.gradle}, flag
 * {@code heroes.check.server}). On a real dedicated server, once a real client joins, it hands that player every power in
 * turn and fires each of the power's actions at a few still foes, so every packet those moves send really crosses the
 * network: single-player and the game tests hand packets over as objects and never encode them, so a broken codec only
 * shows up on a server. It then kicks the player with {@link #DONE}, writes {@link #REPORT} and stops the server.
 * The client half is {@link MultiplayerCheckClient}.
 */
@EventBusSubscriber(modid = "heroesevolved")
public final class MultiplayerCheckServer {
    /** The kick message that tells the client the check finished, followed by {@code failures=N}. */
    public static final String DONE = "HEROES_CHECK_DONE";
    /** Asks the client for a ride on the named power (-PcheckOnly=newpowers). */
    static final String RIDE = "MULTIPLAYER_CHECK_RIDE ";
    /** The report in the server's directory: one line per step, and a line with FAIL in it per failure. */
    public static final String REPORT = "multiplayer-check-server.txt";
    private static final int JOIN_TIMEOUT = 20 * 60 * 5;
    private static final List<String> LINES = Collections.synchronizedList(new ArrayList<>());
    private static final TreeMap<Integer, List<Runnable>> PLAN = new TreeMap<>();
    private static final List<Mob> FOES = new ArrayList<>();
    private static ServerPlayer player;
    private static long stepped;
    /**
     * The other players a run waits for before it starts (-PcheckPlayers=N on the server run: N-1 more clients, each
     * started with its own -PcheckName). The lead is the client named {@link #LEAD}; the hole step takes the others
     * through the fight, the hole, the crossing and the landing beside it.
     */
    private static final List<ServerPlayer> COMPANIONS = new ArrayList<>();
    public static final String LEAD = "HeroCheck";
    private static boolean planned;
    /** Companions the hole step has seen through to their landing (the lead's clean-up waits for them all). */
    private static int companionsLanded;

    private static int expected() { return Math.max(1, Integer.getInteger("heroes.check.players", 1)); }
    private static int clock, idle, failures, fired, haltIn = -1;
    private static boolean finished;

    private MultiplayerCheckServer() {
    }

    private static boolean on() {
        return Boolean.getBoolean("heroes.check.server");
    }

    @SubscribeEvent
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (!on() || planned || !(event.getEntity() instanceof ServerPlayer joined)) return;
        String name = joined.getGameProfile().getName();
        if (expected() > 1 && !LEAD.equals(name)) {
            COMPANIONS.add(joined);
            line("MULTIPLAYER_CHECK " + name + " joined as a companion (" + COMPANIONS.size() + " of " + (expected() - 1) + ")");
        } else if (player == null) {
            player = joined;
            line("MULTIPLAYER_CHECK " + name + " joined from " + joined.connection.getConnection().getRemoteAddress());
        } else return;
        // The run starts once everyone it waits for is in.
        if (player != null && COMPANIONS.size() >= expected() - 1) {
            planned = true;
            plan(player);
        }
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!on() || finished || event.getEntity() != player && !COMPANIONS.contains(event.getEntity())) return;
        fail(event.getEntity().getName().getString() + "'s client left before the check finished (its log has the reason)");
        finish(event.getEntity().getServer());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!on()) return;
        MinecraftServer server = event.getServer();
        if (haltIn >= 0) {
            if (haltIn-- == 0) server.halt(false);
            return;
        }
        if (finished) return;
        if (!planned) {
            if (++idle > JOIN_TIMEOUT) {
                fail(player == null ? "no client joined within five minutes"
                        : "only " + COMPANIONS.size() + " of " + (expected() - 1) + " companions joined within five minutes");
                finish(server);
            }
            return;
        }
        // A server catching up on a stop ticks far faster than the client, whose own screens (its first 200 ticks) then came up over the first step's.
        long now = System.nanoTime();
        if (clock < 300 && now - stepped < 45_000_000L) return;
        stepped = now;
        List<Runnable> steps = PLAN.remove(clock++);
        if (steps != null) steps.forEach(Runnable::run);
        if (PLAN.isEmpty()) finish(server);
    }

    private static void plan(ServerPlayer p) {
        // -PcheckOnly=breach, dialogue, admin, charge or drain: that step alone (no drill of every power, no meteors). Test
        // what a change touches.
        String only = System.getProperty("heroes.check.only");
        if ("drain".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            drain(p, 300);
            return;
        }
        if ("time".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            time(p, 300);
            return;
        }
        if ("mayor".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            mayor(p, 300);
            return;
        }
        if ("objectives".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            objectives(p, 300);
            return;
        }
        if ("lives".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            lives(p, 300);
            return;
        }
        if ("impulse".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            impulse(p, 300);
            return;
        }
        if ("dragon".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            // After the client's own screens (up to its tick 200).
            dragon(p, 300);
            return;
        }
        if ("hole".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            for (ServerPlayer c : COMPANIONS) at(40, "stage " + c.getGameProfile().getName(), () -> stage(c));
            // After the client's own screens (up to its tick 200).
            hole(p, 300);
            return;
        }
        if ("builds".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            builds(p, 220);
            return;
        }
        if ("titles".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            titles(p, 300);
            return;
        }
        if ("reborn".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            // After the client's own screens (up to its tick 200). Each of its steps waits for the one before it, so the last of them clears what is left.
            for (int i = 0; i < 14_000; i++) at(300 + i, "Chapter One", () -> {
                if (!PLAN.isEmpty() && com.jayptucker.heroesevolved.reborn.RebornCheck.tick(p, said -> line("MULTIPLAYER_CHECK reborn " + said), MultiplayerCheckServer::fail)) PLAN.clear();
            });
            return;
        }
        if ("heads".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            for (ServerPlayer c : COMPANIONS) at(40, "stage " + c.getGameProfile().getName(), () -> stage(c));
            for (int i = 0; i < 14_000; i++) at(300 + i, "heads", () -> {
                if (!PLAN.isEmpty() && com.jayptucker.heroesevolved.reborn.HeadsCheck.tick(p, COMPANIONS, said -> line("MULTIPLAYER_CHECK " + said), MultiplayerCheckServer::fail)) PLAN.clear();
            });
            return;
        }
        if ("chapter".equals(only)) {
            if (com.jayptucker.heroesevolved.reborn.ChapterCheck.FROM.isEmpty()) {
                at(40, "stage the player", () -> stage(p));
                for (ServerPlayer c : COMPANIONS) at(40, "stage " + c.getGameProfile().getName(), () -> stage(c));
            }
            List<String> who = new ArrayList<>(List.of(p.getGameProfile().getName()));
            COMPANIONS.forEach(c -> who.add(c.getGameProfile().getName()));
            MinecraftServer server = p.server;
            for (int i = 0; i < 100_000; i++) at(300 + i, "the chapter", () -> {
                if (!PLAN.isEmpty() && com.jayptucker.heroesevolved.reborn.ChapterCheck.tick(server, who, said -> line("MULTIPLAYER_CHECK chapter " + said), MultiplayerCheckServer::fail)) PLAN.clear();
            });
            return;
        }
        if ("crowd".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            for (ServerPlayer c : COMPANIONS) at(40, "stage " + c.getGameProfile().getName(), () -> stage(c));
            for (int i = 0; i < 14_000; i++) at(300 + i, "crowd", () -> {
                if (!PLAN.isEmpty() && com.jayptucker.heroesevolved.endgame.CrowdCheck.tick(p, COMPANIONS, said -> line("MULTIPLAYER_CHECK crowd " + said), MultiplayerCheckServer::fail)) PLAN.clear();
            });
            return;
        }
        if ("story".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            // After the client's own screens (up to its tick 200).
            story(p, 300);
            return;
        }
        if ("charge".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            // After the client's own screens (up to its tick 200), so it has photographed them before the check ends.
            charge(p, 300);
            return;
        }
        if ("newpowers".equals(only)) {
            at(40, "stage the player", () -> stage(p));
            newPowers(p, 300);
            return;
        }
        if (only != null && !only.equals("dialogue")) {
            if (only.equals("admin")) {
                at(40, "stage the player", () -> stage(p));
                admin(p, 300);
                return;
            }
            if (!only.equals("breach")) {
                at(1, "only", () -> fail("-PcheckOnly=" + only + " names no step (breach, dialogue, admin, charge, drain, time, mayor, objectives, lives, impulse, dragon, hole, newpowers, builds, titles, reborn, heads, chapter, crowd or story)"));
                return;
            }
            at(40, "stage the player", () -> stage(p));
            // After the client's own screens (its first 200 ticks), so its photograph finds the view.
            breach(p, 200);
            return;
        }
        int t = 40;
        at(t, "stage the player", () -> stage(p));
        t += 40;
        if (only == null) {
            t = EveryPowerDrill.schedule(p, t, FOES, MultiplayerCheckServer::at, (power, slot, what, result) -> {
                fired++;
                line("MULTIPLAYER_CHECK " + what + " -> " + result);
            }, MultiplayerCheckServer::fail);
            at(t, "eclipse start", () -> EveryPowerDrill.command(p, "heroesevolved eclipse start"));
            t += 100;
            at(t, "eclipse stop", () -> EveryPowerDrill.command(p, "heroesevolved eclipse stop"));
        } else {
            // After the client's own screens (the Guide and Team pages, up to its tick 200): opening one replaces the
            // box, which is leaving the conversation, and with the drill skipped the talk would start under them.
            t = Math.max(t, 300);
        }
        // Back on the stage before the checks that need the zombies close: a power in the drill can carry the player
        // far off (Space-Time's left it about 127 blocks away), and the dialogue's speaker and Puppet's zombies stayed put.
        at(t + 20, "back on the stage", () -> stage(p));
        // A conversation in the dialogue box: its pages go out and the client's button presses come back. It is a group
        // conversation with a stand-in beside the player, so who leads it goes out too (DialogueGroupPayload); the client
        // hands the lead to the stand-in (DialogueLeadPayload), and once that has come back the lead is handed home.
        int[] chose = {-1};
        net.neoforged.neoforge.common.util.FakePlayer[] standIn = {null};
        at(t + 60, "dialogue", () -> {
            Mob speaker = FOES.isEmpty() ? null : FOES.get(0);
            if (speaker == null) { fail("nobody to talk with"); return; }
            speaker.setInvulnerable(true); // a zombie at noon burns, and a talk ends when its speaker dies
            Dialogue.Script script = new Dialogue.Script()
                    .say("A line typed out across the network, with a portrait and a name.")
                    .ask("Which reply comes back?", null,
                            Dialogue.option("The first one.", b -> b.say("Heard: the first one.").then(() -> chose[0] = 0)),
                            Dialogue.option("The second one.", b -> b.say("Heard: the second one.").then(() -> chose[0] = 1)));
            standIn[0] = new net.neoforged.neoforge.common.util.FakePlayer(p.serverLevel(),
                    new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("check-stand-in".getBytes()), "StandIn"));
            standIn[0].setPos(p.position());
            Dialogue.group(p, java.util.List.of(p, standIn[0]), speaker, Component.literal("Check"), 100, script,
                    () -> line("MULTIPLAYER_CHECK dialogue over, reply " + chose[0] + " (speaker removed=" + speaker.isRemoved()
                            + " alive=" + speaker.isAlive() + " distance=" + String.format("%.1f", Math.sqrt(p.distanceToSqr(speaker)))
                            + " vehicle=" + p.getVehicle() + " pose=" + p.getForcedPose() + " sleeping=" + p.isSleeping() + ")"));
        });
        at(t + 200, "dialogue lead", () -> {
            Dialogue.Talk talk = Dialogue.of(p);
            if (talk == null) { fail("the group conversation ended before its lead was handed over"); return; }
            if (talk.player != standIn[0]) fail("the box's hand-over never came back over the network");
            else line("MULTIPLAYER_CHECK dialogue lead handed to the stand-in");
            Dialogue.handOff(standIn[0], p);
        });
        at(t + 480, "dialogue answered", () -> {
            if (chose[0] < 0) fail("the dialogue box's replies never came back over the network");
        });
        // Every menu of Claire's and Peter's talks at home, sent to this client: Claire's nine replies couldn't be
        // encoded and dropped the connection (December 20, 2026). A page the network can't carry disconnects the player,
        // and the check fails on that.
        at(t + 490, "home talks", () -> homeTalks(p));
        at(t + 520, "settle", () -> line("MULTIPLAYER_CHECK " + fired + " actions fired"));
        if (only != null) return;
        puppet(p, t + 540);
        fists(p, t + 740);
        breach(p, t + 780);
        admin(p, t + 1060);
        charge(p, t + 1200);
    }

    /**
     * Lives and the Asylum over the network (Trello #257): the lives packet (the heads under the ability tiles), then a
     * last light that takes the player into the Asylum's own dimension with Hiro waiting, and out again as they were.
     * The client says when it has seen each; a codec or a dimension it can't load disconnects it.
     */
    private static void lives(ServerPlayer p, int t) {
        at(t, "lives sent", () -> com.jayptucker.heroesevolved.network.BossLivesPayload.send(p, 0, 2));
        at(t + 60, "last light", () -> com.jayptucker.heroesevolved.combat.BossLives.lastLight(p, com.jayptucker.heroesevolved.combat.BossLives.Fight.WITHER));
        at(t + 300, "in the Asylum", () -> {
            if (!com.jayptucker.heroesevolved.asylum.Asylum.inside(p)) fail("the last light didn't take them to the Asylum");
            line("MULTIPLAYER_CHECK " + com.jayptucker.heroesevolved.asylum.Asylum.describe(p));
        });
        at(t + 420, "out of the Asylum", () -> {
            if (!com.jayptucker.heroesevolved.asylum.Asylum.release(p, false)) fail("couldn't let them out of the Asylum");
            com.jayptucker.heroesevolved.combat.BossLives.restore(p);
        });
        at(t + 480, "home again", () -> {
            if (com.jayptucker.heroesevolved.asylum.Asylum.inside(p)) fail("still in the Asylum");
        });
    }

    /**
     * A village's mayor and a golden statue over the network (Trello #269, #273): the sash goes out to a watching client
     * (MayorPayload) and the statue's synced likeness (hero, name, skin, power, veil) with its body. The client says when
     * it has seen both; a codec that can't carry them disconnects it.
     */
    /**
     * A chapter's title on a real trip to the past: it stands by while this client loads another world, begins because the
     * client says it has (never because it gave up waiting), plays out and counts.
     */
    private static void titles(ServerPlayer p, int t) {
        var three = com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter.THREE;
        int[] stood = {-1}, begun = {-1};
        for (int i = 0; i < 400; i += 40) at(t + i, "off to the past", () -> {
            if (begun[0] >= 0 || com.jayptucker.heroesevolved.time.wayback.WayBack.running()) return;
            com.jayptucker.heroesevolved.time.wayback.WayBack.seen(p);
            String refused = com.jayptucker.heroesevolved.time.wayback.WayBack.begin(p, true);
            if (refused != null) line("MULTIPLAYER_CHECK titles the trip waits: " + refused);
        });
        for (int i = 0; i < 1300; i++) {
            int now = i;
            at(t + i, "the title", () -> {
                if (stood[0] < 0 && com.jayptucker.heroesevolved.cutscene.ChapterTitles.running(three)) stood[0] = now;
                if (begun[0] < 0 && com.jayptucker.heroesevolved.cutscene.ChapterTitles.ticks(three) > 0) begun[0] = now;
            });
        }
        at(t + 1300, "the title counted", () -> {
            line("MULTIPLAYER_CHECK titles stood by at " + stood[0] + " and began at " + begun[0]);
            if (stood[0] < 0 || begun[0] < 0) fail("the chapter's title never played");
            else if (begun[0] - stood[0] > 500) fail("the client never said it had loaded: the title began " + (begun[0] - stood[0]) + " ticks late");
            if (!com.jayptucker.heroesevolved.cutscene.ChapterTitles.seen(p, three)) fail("the title didn't count as seen");
            com.jayptucker.heroesevolved.time.wayback.WayBack.cancel(p.server);
        });
        at(t + 1400, "home", () -> line("MULTIPLAYER_CHECK titles home in " + p.level().dimension().location()));
    }

    private static void builds(ServerPlayer p, int t) {
        at(t, "builds marked", () -> line("MULTIPLAYER_CHECK builds " + com.jayptucker.heroesevolved.builds.BuildsCheck.mark(p)));
        at(t + 40, "builds adrift", () -> line("MULTIPLAYER_CHECK builds " + com.jayptucker.heroesevolved.builds.BuildsCheck.space(p)));
        int drop = t + 40 + com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.LENGTH + 40;
        at(drop, "a build comes down", () -> com.jayptucker.heroesevolved.builds.BuildsCheck.drop(p));
        at(drop + com.jayptucker.heroesevolved.builds.BuildsCheck.ticks() + 60, "its wreck", () -> {
            String wrong = com.jayptucker.heroesevolved.builds.BuildsCheck.down();
            if (!wrong.isEmpty()) fail(wrong);
        });
    }

    private static void mayor(ServerPlayer p, int t) {
        net.minecraft.world.entity.npc.Villager[] clerk = {null};
        net.minecraft.core.BlockPos[] bell = {null};
        at(t, "mayor village", () -> {
            var level = p.serverLevel();
            bell[0] = p.blockPosition().offset(5, 0, 0);
            level.setBlockAndUpdate(bell[0], net.minecraft.world.level.block.Blocks.BELL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR));
            var v = net.minecraft.world.entity.EntityType.VILLAGER.create(level);
            v.moveTo(p.getX() + 2, p.getY(), p.getZ() + 2, 180, 0);
            v.setVillagerData(v.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.LIBRARIAN).setLevel(2));
            v.setInvulnerable(true);
            clerk[0] = (net.minecraft.world.entity.npc.Villager) com.jayptucker.heroesevolved.village.Villagers.enter(level, v);
        });
        at(t + 20, "mayor appointed", () -> {
            line("MULTIPLAYER_CHECK " + com.jayptucker.heroesevolved.village.Mayors.appointNear(p.serverLevel(), bell[0]));
            line("MULTIPLAYER_CHECK " + com.jayptucker.heroesevolved.village.Mayors.statueNow(p));
        });
        at(t + 200, "mayor seen", () -> {
            var level = p.serverLevel();
            var v = com.jayptucker.heroesevolved.village.VillageMemory.of(level, bell[0]);
            if (com.jayptucker.heroesevolved.village.Mayors.mayor(level, v) == null) fail("the village has no mayor");
            if (level.getEntitiesOfClass(com.jayptucker.heroesevolved.village.HeroStatue.class, p.getBoundingBox().inflate(32)).isEmpty())
                fail("no statue stands by the bell");
            line("MULTIPLAYER_CHECK " + com.jayptucker.heroesevolved.village.Mayors.clearNear(level, bell[0]));
            if (clerk[0] != null) clerk[0].discard();
            level.removeBlock(bell[0], false);
        });
    }

    /**
     * The Journal's objectives over the network (Trello #295): one done on the server goes out with its toast
     * (ObjectivesPayload); the client claims it and tracks another (ObjectiveActionPayload, twice) and the server sees
     * both. A codec that can't carry them disconnects the client.
     */
    private static void objectives(ServerPlayer p, int t) {
        at(t, "objective done", () -> {
            com.jayptucker.heroesevolved.journal.Objectives.reset(p);
            if (!com.jayptucker.heroesevolved.journal.Objectives.complete(p, com.jayptucker.heroesevolved.journal.Objectives.COMBO))
                fail("the combo objective wasn't marked done");
        });
        at(t + 200, "objective claimed", () -> {
            var progress = com.jayptucker.heroesevolved.journal.Objectives.progress(p);
            if (!progress.claimed().contains(com.jayptucker.heroesevolved.journal.Objectives.COMBO)) fail("the client's Claim never reached the server");
            else if (p.getInventory().countItem(net.minecraft.world.item.Items.EXPERIENCE_BOTTLE) < 16) fail("the claim paid nothing");
            if (!"team".equals(progress.tracked())) fail("the client's Track never reached the server (tracking " + progress.tracked() + ")");
            line("MULTIPLAYER_CHECK " + com.jayptucker.heroesevolved.journal.Objectives.describe(p));
            com.jayptucker.heroesevolved.journal.Objectives.reset(p);
        });
    }

    /**
     * The admin console over the network, with an offline player who has edits waiting: the state (offline entries,
     * their waiting list, the build line) goes out, the open screen's own two-second refresh comes back carrying its
     * player search, and nobody is disconnected by a codec.
     */
    private static void admin(ServerPlayer p, int t) {
        java.util.UUID away = java.util.UUID.nameUUIDFromBytes("check-away".getBytes());
        at(t, "admin open", () -> {
            var server = p.getServer();
            server.getPlayerList().op(p.getGameProfile());
            var body = new net.neoforged.neoforge.common.util.FakePlayer(server.overworld(), new com.mojang.authlib.GameProfile(away, "CheckAway"));
            try {
                var file = com.jayptucker.heroesevolved.admin.OfflinePlayers.file(server, away);
                java.nio.file.Files.createDirectories(file.getParent());
                net.minecraft.nbt.NbtIo.writeCompressed(net.minecraft.nbt.NbtUtils.addCurrentDataVersion(body.saveWithoutId(new net.minecraft.nbt.CompoundTag())), file);
            } catch (Exception e) { fail("couldn't save the offline player: " + e); return; }
            com.jayptucker.heroesevolved.admin.OfflineEdits.get(server).seen(away, "CheckAway");
            String queued = com.jayptucker.heroesevolved.admin.AdminService.request(server, p, p.getName().getString(),
                    new com.jayptucker.heroesevolved.network.AdminActionPayload(com.jayptucker.heroesevolved.network.AdminActionPayload.Action.SET_LEVEL, away, "", 9));
            line("MULTIPLAYER_CHECK admin " + queued);
            com.jayptucker.heroesevolved.admin.AdminService.open(p);
        });
        at(t + 120, "admin refresh", () -> {
            try {
                var field = com.jayptucker.heroesevolved.admin.AdminService.class.getDeclaredField("FILTERS");
                field.setAccessible(true);
                if (!((java.util.Map<?, ?>) field.get(null)).containsKey(p.getUUID()))
                    fail("the admin console's refresh never came back over the network");
                else line("MULTIPLAYER_CHECK admin console state out and its refresh back, " + com.jayptucker.heroesevolved.admin.OfflineEdits.get(p.getServer()).pending(away).size() + " edit waiting");
            } catch (ReflectiveOperationException e) { fail("couldn't read the admin filters: " + e); }
            com.jayptucker.heroesevolved.admin.OfflineEdits.get(p.getServer()).cancel(away, -1);
            p.getServer().getPlayerList().deop(p.getGameProfile());
        });
    }

    /**
     * Space-Time's one key (Trello #271) over the network: H starts Slowest (the stamina flags carry the speed down), the
     * client turns the wheel and its {@code TimeSpeedInputPayload} must come back as Slower, then Trade Places swaps the
     * player with a husk ({@code SnapBodyPayload} goes down). A codec that fails either way disconnects the client.
     */
    private static void time(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        var husk = new net.minecraft.world.entity.monster.Husk[1];
        at(t, "time grant", () -> {
            // As the drill grants it: with the awakening already seen, or the grant walks the player into Odessa.
            var power = com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID;
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(power));
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.TIME_INTRO_SEEN, true);
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " time_manipulation");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " 15");
            FOES.forEach(net.minecraft.world.entity.Entity::discard);
            FOES.clear();
        });
        at(t + 10, "time slow", () -> {
            var result = com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAssignedAction(p,
                    com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY, false);
            if (com.jayptucker.heroesevolved.time.TimeSlowService.speed(p) != 2) fail("H at Level 15 did not start Slowest (" + result + ")");
        });
        // The key comes up again: kept down on somebody, it would be them it held instead.
        at(t + 13, "time slow release", () -> com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p,
                com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY)));
        // The client sees speed 2 of 3 and turns the wheel up once (MultiplayerCheckClient.timeWheel).
        at(t + 80, "time wheel", () -> {
            int speed = com.jayptucker.heroesevolved.time.TimeSlowService.speed(p);
            if (speed != 1) fail("the client's wheel never came back as Slower (speed " + speed + ")");
            else line("MULTIPLAYER_CHECK time: the wheel came back from the client as Slower");
            com.jayptucker.heroesevolved.time.TimeSlowService.stop(p);
        });
        at(t + 90, "time trade", () -> {
            var level = p.serverLevel();
            husk[0] = net.minecraft.world.entity.EntityType.HUSK.create(level);
            net.minecraft.world.phys.Vec3 look = net.minecraft.world.phys.Vec3.directionFromRotation(0, p.getYRot());
            net.minecraft.world.phys.Vec3 at = p.position().add(look.scale(6));
            husk[0].setNoAi(true);
            husk[0].moveTo(at.x, p.getY(), at.z, 0, 0);
            level.addFreshEntity(husk[0]);
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        });
        var stood = new net.minecraft.world.phys.Vec3[1];
        at(t + 100, "time trade press", () -> {
            stood[0] = p.position();
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk[0].getBoundingBox().getCenter());
            var result = com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAssignedAction(p,
                    com.jayptucker.heroesevolved.ability.AbilitySlot.TERTIARY, false);
            if (result != com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS) fail("Trade Places was refused (" + result + ")");
        });
        // A tap trades as the key comes up (kept down, it is two of them who trade).
        at(t + 103, "time trade release", () -> com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p,
                com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.TERTIARY)));
        at(t + 108, "time traded", () -> {
            if (husk[0].position().distanceTo(stood[0]) > .01) fail("Trade Places did not swap the player and the husk");
            else line("MULTIPLAYER_CHECK time: Trade Places swapped the player and the husk; the snap went to the client");
        });
        at(t + 130, "time done", () -> { if (husk[0] != null) husk[0].discard(); });
    }

    /**
     * Electrokinesis's rungs over the network: set, filled, the arc flash lit, the fuse blown and mended with the operator
     * commands, each a sync the client must decode, and a disconnect fails the check.
     */
    private static void newPowers(ServerPlayer p, int t) {
        for (ResourceLocation power : List.of(com.jayptucker.heroesevolved.newpower.NewPowers.AURORA, com.jayptucker.heroesevolved.newpower.NewPowers.SUNBORN,
                com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING, com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT,
                com.jayptucker.heroesevolved.newpower.NewPowers.HEAVYWEIGHT,
                com.jayptucker.heroesevolved.newpower.NewPowers.SHADE,
                com.jayptucker.heroesevolved.newpower.NewPowers.OVERGROWTH,
                com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY,
                com.jayptucker.heroesevolved.newpower.NewPowers.DUPLICATION,
                com.jayptucker.heroesevolved.newpower.NewPowers.MIRAGE,
                // The old world's three on the same kit.
                com.jayptucker.heroesevolved.ability.registry.ModAbilities.ELECTROKINESIS_ID, com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID,
                com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID)) {
            String path = power.getPath(), name = p.getGameProfile().getName();
            int top = com.jayptucker.heroesevolved.newpower.Remade.is(power) ? 20 : 30;
            boolean time = power.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID);
            // -PcheckPower=overgrowth: that one alone.
            if (!System.getProperty("heroes.check.power", path).equals(path)) continue;
            var nodes = com.jayptucker.heroesevolved.skills.SkillCatalog.nodes(path);
            at(t, "grant " + path, () -> {
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                        p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                if (time) p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.TIME_INTRO_SEEN, true);
                EveryPowerDrill.command(p, "heroesevolved power replace " + name + " " + path);
                EveryPowerDrill.command(p, "heroesevolved power level " + name + " " + top);
                EveryPowerDrill.command(p, "heroesevolved stamina unlimited " + name + " true");
                if (com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p) != top)
                    fail(path + " stands at " + com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p) + ", not " + top);
                // The whole tree at once, one of each evolved pair: the point is every packet, not a build anyone could have.
                Set<String> learned = new java.util.HashSet<>();
                for (var node : nodes) if (node.rival() == null || node.rival().isEmpty() || !learned.contains(node.rival())) learned.add(node.id());
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.SKILL_TREES, com.jayptucker.heroesevolved.skills.SkillTreeData.empty()
                        .with(power.toString(), new com.jayptucker.heroesevolved.skills.SkillTreeData.Build(top, learned, java.util.Map.of(), 0)));
            });
            t += 40;
            List<String> moves = new ArrayList<>();
            var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(power);
            ability.actions().keySet().stream().sorted().forEach(slot -> moves.add(com.jayptucker.heroesevolved.skills.Loadout.base(slot)));
            nodes.stream().filter(com.jayptucker.heroesevolved.skills.SkillCatalog.Node::active).forEach(node -> moves.add(node.id()));
            for (String move : moves) {
                at(t, path + " " + move, () -> {
                    EveryPowerDrill.foes(p, FOES);
                    com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
                    // Nothing of the last move's still stopped, seconds to spend, and Hiro's sword for those that need it.
                    if (time) { com.jayptucker.heroesevolved.time.TimePreviewLink.reset(p); com.jayptucker.heroesevolved.time.TimePreviewLink.sword(p); com.jayptucker.heroesevolved.time.TimePreviewLink.seconds(p, 6); }
                    fired++;
                    line("MULTIPLAYER_CHECK " + path + " " + move + " -> " + com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAction(p, move, false));
                });
                at(t + 20, path + " " + move + " release", () -> com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p, move));
                t += time ? 70 : 32;
            }
            if (power.equals(com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING)) { t = brokenBlade(p, t + 40, moves.subList(0, ability.actions().size())); continue; }
            if (time) { t = seconds(p, t + 40); continue; }
            // A Redshift has no ride either: its passes moved the real client, which laid the road behind it.
            if (power.equals(com.jayptucker.heroesevolved.newpower.NewPowers.REDSHIFT)) {
                net.minecraft.world.phys.Vec3[] stood = new net.minecraft.world.phys.Vec3[1];
                at(t + 40, "redshift flyby again", () -> {
                    stage(p);
                    EveryPowerDrill.foes(p, FOES);
                    com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
                    stood[0] = p.position();
                    com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAction(p, com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.PRIMARY), false);
                    com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p, com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.PRIMARY));
                });
                // Both Ways is learned with the rest, so a tap goes past them and back again: how far it got, not where it ended.
                double[] most = new double[1];
                for (int i = 1; i < 20; i++) at(t + 40 + i, "redshift on its way", () -> most[0] = Math.max(most[0], p.position().distanceTo(stood[0])));
                at(t + 60, "redshift ran", () -> {
                    double far = most[0];
                    if (far < 3 || com.jayptucker.heroesevolved.redshift.RedshiftPreviewLink.out(p) < 1) fail("redshift's client was not carried past them: " + far + " blocks, " + com.jayptucker.heroesevolved.redshift.RedshiftPreviewLink.out(p) + " images");
                    else line("MULTIPLAYER_CHECK redshift ran " + far + " blocks past them, ended " + p.position().distanceTo(stood[0]) + " from where it began, and left its light");
                });
                t += 100;
                continue;
            }
            if (power.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.ELECTROKINESIS_ID)) { t = asABolt(p, t + 40); continue; }
            if (power.equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID)) { t = throughADoor(p, t + 40); continue; }
            // Heavyweight has no ride either: its loads, slabs and weights all went over with its moves.
            if (power.equals(com.jayptucker.heroesevolved.newpower.NewPowers.HEAVYWEIGHT)) { at(t + 40, "heavyweight back", () -> stage(p)); t += 60; continue; }
            // Nor Mirage: its lies went over as they were told, and what is a lie goes to each client by itself.
            if (power.equals(com.jayptucker.heroesevolved.newpower.NewPowers.MIRAGE)) { at(t + 40, "mirage back", () -> stage(p)); t += 60; continue; }
            // Shade has no ride either: a held Go Under instead, with the client crawling and saying where it has got to.
            if (power.equals(com.jayptucker.heroesevolved.newpower.NewPowers.SHADE)) {
                boolean[] under = {false};
                String go = com.jayptucker.heroesevolved.skills.Loadout.available(p, power).stream().filter(e -> e.action().definition().id().getPath().equals("shade_go_under")).map(com.jayptucker.heroesevolved.skills.Loadout.Entry::key).findFirst().orElse(moves.get(1));
                at(t + 40, path + " under", () -> {
                    if (com.jayptucker.heroesevolved.shade.Under.is(p)) fail(path + " is still under after its last key was let go");
                    stage(p);
                    com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
                    line("MULTIPLAYER_CHECK " + path + " held " + go + " -> " + com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAction(p, go, false));
                });
                for (int i = 50; i <= 80; i += 5) at(t + i, path + " lying", () -> under[0] |= com.jayptucker.heroesevolved.shade.Under.is(p));
                at(t + 82, path + " up", () -> com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p, go));
                at(t + 100, path + " went under", () -> {
                    if (!under[0]) fail(path + " never went under");
                    else if (com.jayptucker.heroesevolved.shade.Under.is(p)) fail(path + " went under and never came up again");
                    else line("MULTIPLAYER_CHECK " + path + " went under and came up again");
                    stage(p);
                });
                t += 120;
                continue;
            }
            if (power.equals(com.jayptucker.heroesevolved.newpower.NewPowers.ENTROPY)) { t = oldThings(p, t + 40); continue; }
            if (power.equals(com.jayptucker.heroesevolved.newpower.NewPowers.DUPLICATION)) { t = manyBodies(p, t + 40); continue; }
            // The client asks for the ride itself, as a double tap of Jump does, then its keys come over the network.
            boolean[] rode = {false};
            at(t + 40, path + " ride", () -> {
                // Solar Wind has put them on the board already, and asking again would step off it.
                com.jayptucker.heroesevolved.newpower.Soaring.stop(p, true);
                stage(p);
                p.sendSystemMessage(Component.literal(RIDE + path));
            });
            for (int i = 60; i <= 150; i += 5) at(t + i, path + " riding", () -> rode[0] |= com.jayptucker.heroesevolved.newpower.Soaring.ride(p) != null);
            at(t + 155, path + " rode", () -> {
                if (!rode[0]) fail(path + " never got off the ground when the client asked");
                else line("MULTIPLAYER_CHECK " + path + " rode when the client asked");
                com.jayptucker.heroesevolved.newpower.Soaring.stop(p, true);
            });
            at(t + 175, path + " back", () -> stage(p));
            t += 190;
        }
        at(t, "settle", () -> line("MULTIPLAYER_CHECK " + fired + " new-power moves fired"));
    }

    /**
     * Nor has Duplication: three more of them step out (the client is told how many there are and what each has), they
     * become another one, and the client's own double tap of Jump is a Leg-Up. Then everybody comes home.
     */
    private static int manyBodies(ServerPlayer p, int t) {
        double[] from = new double[1], most = new double[1];
        at(t, "duplication steps out", () -> {
            stage(p);
            com.jayptucker.heroesevolved.duplication.DuplicationPreviewLink.reset(p);
            com.jayptucker.heroesevolved.duplication.DuplicationPreviewLink.out(p, 3);
        });
        at(t + 40, "duplication changes places", () -> {
            var where = p.position();
            if (!com.jayptucker.heroesevolved.duplication.DuplicationPreviewLink.change(p) || p.position().distanceTo(where) < .5) fail("duplication never became another of them");
            else line("MULTIPLAYER_CHECK duplication is the one who was " + p.position().distanceTo(where) + " blocks away");
        });
        at(t + 80, "duplication leg-up", () -> { from[0] = most[0] = p.getY(); p.sendSystemMessage(Component.literal(RIDE + "duplication")); });
        for (int i = 81; i <= 130; i++) at(t + i, "duplication on its way up", () -> most[0] = Math.max(most[0], p.getY()));
        at(t + 135, "duplication came down", () -> {
            if (most[0] - from[0] < 3) fail("duplication's client asked for a leg-up and got " + (most[0] - from[0]) + " blocks");
            else line("MULTIPLAYER_CHECK duplication's client was thrown " + (most[0] - from[0]) + " blocks up when it asked");
        });
        at(t + 185, "duplication back", () -> { com.jayptucker.heroesevolved.duplication.DuplicationPreviewLink.reset(p); stage(p); });
        return t + 210;
    }

    /** Living Lightning: the client flies it, steering by its own look, and the server only follows. */
    private static int asABolt(ServerPlayer p, int t) {
        String[] ride = new String[1];
        net.minecraft.world.phys.Vec3[] stood = new net.minecraft.world.phys.Vec3[1];
        double[] far = new double[1];
        at(t, "electrokinesis comes apart", () -> {
            com.jayptucker.heroesevolved.newpower.Soaring.stop(p, true);
            com.jayptucker.heroesevolved.electro.ElectroPreviewLink.reset(p);
            stage(p);
            com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
        });
        at(t + 10, "electrokinesis holds the ride", () -> {
            stood[0] = p.position();
            // The key it is on.
            ride[0] = com.jayptucker.heroesevolved.skills.Loadout.available(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.ELECTROKINESIS_ID).stream()
                    .filter(en -> en.action().definition().id().getPath().equals("electro_ride_the_lightning")).map(com.jayptucker.heroesevolved.skills.Loadout.Entry::key).findFirst().orElse("base:QUATERNARY");
            line("MULTIPLAYER_CHECK electrokinesis held " + ride[0] + " -> " + com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAction(p, ride[0], false));
        });
        for (int i = 11; i < 60; i++) at(t + i, "electrokinesis on its way", () -> far[0] = Math.max(far[0], p.position().distanceTo(stood[0])));
        at(t + 45, "electrokinesis lets go", () -> com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p, ride[0]));
        at(t + 70, "electrokinesis flew", () -> {
            if (far[0] < 20) fail("electrokinesis's client only flew " + far[0] + " blocks as a bolt");
            else if (p.isInvisible() || !p.isAlive()) fail("electrokinesis never got its body back");
            else line("MULTIPLAYER_CHECK electrokinesis's client flew " + far[0] + " blocks as a bolt, and is somebody again");
            stage(p);
        });
        return t + 90;
    }

    /** A breach the client walks its own player through: it says so, and the server must take its word and end up where it is. */
    private static int throughADoor(ServerPlayer p, int t) {
        int farX = STAGE + 60, farZ = STAGE, nearX = STAGE - 40, nearZ = STAGE;
        var level = p.server.overworld();
        double[] last = new double[1], leap = new double[1];
        at(t, "vibe far side", () -> {
            level.getChunk(farX >> 4, farZ >> 4);
            p.teleportTo(level, farX + .5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, farX, farZ), farZ + .5, 0, 0);
        });
        at(t + 20, "vibe tunes", () -> { face(p); if (!com.jayptucker.heroesevolved.vibe.VibeFrequencies.mark(p, 0)) fail("Vibe couldn't tune the far side"); });
        at(t + 30, "vibe near side", () -> {
            level.getChunk(nearX >> 4, nearZ >> 4);
            p.teleportTo(level, nearX + .5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, nearX, nearZ), nearZ + .5, 0, 0);
        });
        at(t + 60, "vibe opens", () -> {
            com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
            face(p);
            com.jayptucker.heroesevolved.vibe.VibeBreaches.pickAndHold(p, 0);
        });
        at(t + 110, "vibe walks", () -> {
            if (!com.jayptucker.heroesevolved.vibe.VibeBreaches.isOpen(p)) fail("no breach to walk through");
            last[0] = p.getX();
            p.sendSystemMessage(Component.literal(RIDE + "vibe"));
        });
        for (int i = 111; i <= 210; i++) at(t + i, "vibe on its way", () -> { leap[0] = Math.max(leap[0], Math.abs(p.getX() - last[0])); last[0] = p.getX(); });
        at(t + 215, "vibe walked", () -> {
            if (leap[0] < 60) fail("vibe's client never came out of the far door: " + leap[0] + " blocks at once, now at " + p.position());
            else line("MULTIPLAYER_CHECK vibe's client walked through its breach, " + leap[0] + " blocks in one step, to " + p.position());
            com.jayptucker.heroesevolved.vibe.VibeBreaches.close(p);
            stage(p);
        });
        return t + 235;
    }

    /**
     * Space-Time has no ride: three cuts of Hiro's sword left hanging and put away with the sword, a foe's second taken, the
     * Thirteenth Hour, and then the client walks up stopped rain for longer than a server lets anybody float
     * ({@code allow-flight=false} kicks after four seconds).
     */
    private static int seconds(ServerPlayer p, int t) {
        at(t, "time cuts", () -> {
            com.jayptucker.heroesevolved.time.TimePreviewLink.reset(p); stage(p);
            // A cut stays in the air if there is a second to pay for it.
            com.jayptucker.heroesevolved.time.TimePreviewLink.sword(p); com.jayptucker.heroesevolved.time.TimePreviewLink.seconds(p, 6);
        });
        int cut = 0;
        for (var pose : List.of(com.jayptucker.heroesevolved.ability.ArmPose.KATANA_KESA, com.jayptucker.heroesevolved.ability.ArmPose.KATANA_KIRIAGE, com.jayptucker.heroesevolved.ability.ArmPose.KATANA_KESA))
            at(t + 10 + 10 * cut++, "time cut", () -> com.jayptucker.heroesevolved.time.TimePreviewLink.cut(p, pose));
        at(t + 45, "time sheathes", () -> com.jayptucker.heroesevolved.time.TimePreviewLink.away(p));
        at(t + 80, "time takes a second", () -> {
            stage(p); com.jayptucker.heroesevolved.time.TimePreviewLink.reset(p);
            if (!com.jayptucker.heroesevolved.time.TimePreviewLink.take(p, FOES.getFirst())) fail("time never took the zombie's second");
        });
        at(t + 110, "time thirteenth", () -> com.jayptucker.heroesevolved.time.TimePreviewLink.hour(p));
        at(t + 150, "time owes", () -> com.jayptucker.heroesevolved.time.TimePreviewLink.owe(p));
        double[] y = new double[2];
        at(t + 200, "time rain", () -> {
            com.jayptucker.heroesevolved.time.TimePreviewLink.reset(p); stage(p);
            p.serverLevel().setWeatherParameters(0, 6000, true, false);
            y[0] = p.getY();
        });
        at(t + 330, "time rain stops", () -> { com.jayptucker.heroesevolved.time.TimePreviewLink.freeze(p); p.sendSystemMessage(Component.literal(RIDE + "time_manipulation")); });
        int[] up = new int[1];
        for (int i = 340; i <= 480; i++) at(t + i, "time climbs", () -> { y[1] = Math.max(y[1], p.getY() - y[0]); if (!p.onGround()) up[0]++; });
        at(t + 481, "time climbed", () -> {
            if (y[1] < 6 || up[0] < 100) fail("time's client never walked up the rain: " + y[1] + " blocks, off the ground for " + up[0] + " ticks"
                    + (p.serverLevel().isRaining() ? "" : ", and it isn't raining"));
            else line("MULTIPLAYER_CHECK time walked " + y[1] + " blocks up the stopped rain, off the ground for " + up[0] + " ticks, and was not kicked");
            com.jayptucker.heroesevolved.time.TimePreviewLink.reset(p);
            p.serverLevel().setWeatherParameters(6000, 0, false, false);
            p.getInventory().clearContent();
            stage(p);
        });
        return t + 520;
    }

    /** Nor has Entropy: every foe goes old and then clean again, and the ground with them, each list and each clearing over the network. */
    private static int oldThings(ServerPlayer p, int t) {
        at(t, "entropy ages them", () -> {
            stage(p); EveryPowerDrill.foes(p, FOES);
            line("MULTIPLAYER_CHECK entropy: " + com.jayptucker.heroesevolved.entropy.EntropyAdmin.start(p, 1));
            if (!com.jayptucker.heroesevolved.entropy.EntropyAdmin.active()) fail("nothing near an Entropy went old");
        });
        at(t + 60, "entropy cleans up", () -> line("MULTIPLAYER_CHECK entropy: " + com.jayptucker.heroesevolved.entropy.EntropyAdmin.reset(p.getServer())));
        at(t + 80, "entropy back", () -> stage(p));
        return t + 100;
    }

    /**
     * Worldwalking has no ride. In its place: whether a held Step Aside walked them in the old land (the snapshot, the walk
     * and the client's own collision), then the pieces drawn onto the hilt, its five keys (a waymark and a door among
     * them, each its own payload), and put back.
     */
    private static int brokenBlade(ServerPlayer p, int t, List<String> moves) {
        boolean[] walked = {false};
        at(t, "worldwalking walk", () -> {
            stage(p);
            com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
            com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAction(p, com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY), false);
        });
        for (int i = 10; i <= 60; i += 5) at(t + i, "worldwalking walking", () -> walked[0] |= com.jayptucker.heroesevolved.worldwalking.Walk.walking(p));
        at(t + 62, "worldwalking walked", () -> {
            com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p, com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY));
            if (walked[0]) line("MULTIPLAYER_CHECK worldwalking walked in the old land");
            else fail("worldwalking never walked in the old land (snapshot " + (com.jayptucker.heroesevolved.worldwalking.OldLand.snapshot(p, p.blockPosition()) == null ? "missing" : "there") + ")");
        });
        at(t + 170, "worldwalking draws", () -> {
            stage(p);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()));
            if (!com.jayptucker.heroesevolved.worldwalking.BrokenBlade.use(p)) fail("the hilt didn't answer");
        });
        t += 210;
        List<String> order = new ArrayList<>(moves);
        // The point goes into the ground first, so the door has somewhere to go.
        String ground = com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.QUINARY);
        String step = com.jayptucker.heroesevolved.skills.Loadout.base(com.jayptucker.heroesevolved.ability.AbilitySlot.SECONDARY);
        order.remove(ground); order.addFirst(ground);
        for (String move : order) {
            at(t, "worldwalking whole " + move, () -> {
                if (!com.jayptucker.heroesevolved.worldwalking.BrokenBlade.drawn(p)) fail("the broken blade is gone before " + move);
                EveryPowerDrill.foes(p, FOES);
                com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
                fired++;
                line("MULTIPLAYER_CHECK worldwalking whole " + move + " -> " + com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAction(p, move, false));
            });
            at(t + 30, "worldwalking whole " + move + " release", () -> com.jayptucker.heroesevolved.ability.service.AbilityUseService.releaseAction(p, move));
            if (move.equals(ground)) at(t + 40, "worldwalking waymark", () -> {
                // One far enough off to be offered as a door.
                var far = p.level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition().offset(48, 0, 0));
                com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.mark(p, far.getCenter());
            });
            if (move.equals(step)) at(t + 45, "worldwalking door", () -> {
                if (com.jayptucker.heroesevolved.worldwalking.Doors.any(p)) line("MULTIPLAYER_CHECK worldwalking cut a door to a waymark");
                else fail("worldwalking's door to a waymark never opened");
            });
            t += 50;
        }
        at(t + 10, "worldwalking sheathes the sword", () -> {
            com.jayptucker.heroesevolved.worldwalking.BrokenBlade.use(p);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            com.jayptucker.heroesevolved.worldwalking.WalkerData.get(p.getServer()).forget(p.getUUID());
        });
        at(t + 60, "worldwalking back", () -> stage(p));
        return t + 80;
    }

    private static void charge(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        at(t, "charge grant", () -> {
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " electrokinesis");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " 10");
        });
        at(t + 10, "charge set", () -> EveryPowerDrill.command(p, "heroesevolved charge set 2 " + name));
        at(t + 20, "charge flash", () -> {
            double held = com.jayptucker.heroesevolved.electro.Rungs.RUNGS.pool(p).amount;
            if (held < 2 || held > 3) fail("two rungs were set and " + held + " are held");
            EveryPowerDrill.command(p, "heroesevolved charge flash " + name);
        });
        at(t + 30, "charge fuse", () -> EveryPowerDrill.command(p, "heroesevolved charge fuse " + name));
        at(t + 50, "charge mend", () -> {
            if (!com.jayptucker.heroesevolved.electro.Rungs.RUNGS.spent(p)) fail("the fuse never blew");
            EveryPowerDrill.command(p, "heroesevolved charge mend " + name);
            EveryPowerDrill.command(p, "heroesevolved charge fill " + name);
        });
        at(t + 70, "charge done", () -> {
            if (com.jayptucker.heroesevolved.electro.Rungs.RUNGS.spent(p)) fail("the fuse was never mended");
            else line("MULTIPLAYER_CHECK charge sent two rungs, an arc flash, a blown fuse and a mended one to the client");
        });
    }

    /**
     * Sylar's "too fast" over the network: he walks up as a Company agent (the borrowed shape's payload), talks in the
     * box, drops the act (the morph plates, the box's new name), lifts the player (the grip's payload, the held view),
     * and drains them back to Level 6 (the drain's set piece and the level's sync).
     */
    private static void drain(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        at(t, "drain grant", () -> {
            // Geokinesis's awakening seen already (as the breach step does for Vibe): its scene would end his talk.
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY)
                            .with(com.jayptucker.heroesevolved.ability.registry.ModAbilities.PHASING_ID));
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " phasing");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " 9");
        });
        at(t + 10, "drain begin", () -> {
            String refused = com.jayptucker.heroesevolved.story.sylar.SylarDrain.begin(p, true);
            if (!refused.isEmpty()) fail("he couldn't come: " + refused);
        });
        // He walks up as an agent, so the rest follows the scene, not the clock: checked every five ticks.
        int[] stage = {0};
        long[] since = {0};
        for (int k = t + 15; k <= t + 1200; k += 5) {
            int now = k;
            at(k, "drain scene", () -> drainStep(p, stage, since, now));
        }
        at(t + 1205, "drain deadline", () -> {
            if (stage[0] < 4) fail("the visit stalled at stage " + stage[0] + ": "
                    + com.jayptucker.heroesevolved.story.sylar.SylarDrain.describe());
        });
    }

    /**
     * One look at the visit: the agent's talk opens (the client photographs it), the server answers his question, his
     * face comes apart and his hand comes up, the server clicks through the rest, and the Level drops.
     */
    private static void drainStep(ServerPlayer p, int[] stage, long[] since, int now) {
        switch (stage[0]) {
            case 0 -> {
                if (!com.jayptucker.heroesevolved.story.sylar.SylarDrain.talking()) return;
                if (!com.jayptucker.heroesevolved.story.sylar.SylarDrain.disguised()) { fail("he came without his disguise"); stage[0] = 9; return; }
                stage[0] = 1; since[0] = now;
            }
            case 1 -> {
                // Give the client two seconds of the agent's box for its photograph, then answer him.
                if (now < since[0] + 40) return;
                Dialogue.Talk talk = Dialogue.of(p);
                if (talk == null) { fail("the agent's talk never opened"); stage[0] = 9; return; }
                for (int i = 0; i < 8 && !talk.asking(); i++) Dialogue.advance(p);
                if (!Dialogue.choose(p, 0) || com.jayptucker.heroesevolved.story.sylar.SylarDrain.disguised()) {
                    fail("answering the agent didn't drop the act: " + talk.line()); stage[0] = 9; return;
                }
                stage[0] = 2; since[0] = now;
            }
            case 2 -> {
                if (now < since[0] + com.jayptucker.heroesevolved.story.sylar.SylarDrain.REVEAL + 60) return;
                if (!com.jayptucker.heroesevolved.story.sylar.SylarDrain.held(p)) { fail("his hand never came up"); stage[0] = 9; return; }
                Dialogue.finish(p);
                stage[0] = 3; since[0] = now;
            }
            case 3 -> {
                if (now < since[0] + com.jayptucker.heroesevolved.story.sylar.SylarGrip.DRAIN + 10) return;
                int level = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p);
                if (level != 6) fail("the drain left them at Level " + level);
                else line("MULTIPLAYER_CHECK drain: an agent at the door, unmasked mid-talk, held and drained to Level 6 over the network");
                stage[0] = 4;
            }
            default -> { }
        }
    }

    /**
     * A Vibe breach seen through over the network (the client photographs it as {@code multiplayer-breach.png} and checks
     * its grass colour). This server has no colour maps (Minecraft loads them with the client's resources): when the
     * server coloured the snapshot, the far side's grass and leaves were drawn black on dedicated servers.
     */
    private static void breach(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        var level = p.server.overworld();
        // The far side, 100 blocks from where the breach opens and clear of the zombies on the stage.
        int farX = STAGE + 60, farZ = STAGE, nearX = STAGE - 40, nearZ = STAGE;
        at(t, "breach grant", () -> {
            // Vibe's awakening seen already, as the drill does: run alone (-PcheckOnly=breach) the intro was still playing
            // when the step tuned, and PowerRules refused it.
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY)
                            .with(com.jayptucker.heroesevolved.ability.registry.ModAbilities.VIBE_ID));
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " vibe");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " 20");
            EveryPowerDrill.command(p, "heroesevolved stamina unlimited " + name + " true");
            com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
            level.getChunk(farX >> 4, farZ >> 4);
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, farX, farZ);
            // Things the biome colours, in front of the far mouth (it faces south, the way the player stands to tune it):
            // tufts of grass, a hedge of oak leaves and a pool.
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = 3; dz <= 9; dz++) {
                    var at = new net.minecraft.core.BlockPos(farX + dx, ground, farZ + dz);
                    if (Math.abs(dx) <= 1 && dz >= 5 && dz <= 6)
                        level.setBlockAndUpdate(at.below(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
                    else if (dz == 9 || Math.abs(dx) == 4 && dz >= 6)
                        level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
                    else if ((dx + dz) % 2 == 0)
                        level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
            p.teleportTo(level, farX + .5, ground, farZ + .5, 0, 0);
        });
        at(t + 20, "breach tune", () -> {
            // The far mouth faces where the player looks as they tune, and the client's own look replaces the teleport's
            // once its next movement arrives: face south here, in the same tick.
            face(p);
            if (!com.jayptucker.heroesevolved.vibe.VibeFrequencies.mark(p, 0)) fail("Vibe couldn't tune the breach's far side");
            line("MULTIPLAYER_CHECK breach tuned " + com.jayptucker.heroesevolved.vibe.VibeFrequencies.get(p, 0));
            var there = new net.minecraft.core.BlockPos(farX, p.getBlockY(), farZ);
            line("MULTIPLAYER_CHECK breach: this server's own grass colour there is #" + String.format("%06X",
                    level.getBiome(there).value().getGrassColor(farX, farZ) & 0xFFFFFF) + " (no colour maps; the client colours the view)");
        });
        at(t + 40, "breach open", () -> {
            level.getChunk(nearX >> 4, nearZ >> 4);
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, nearX, nearZ);
            p.teleportTo(level, nearX + .5, ground, nearZ + .5, 0, 0);
        });
        at(t + 45, "breach wheel", () -> {
            // The wheel crosses the network as well (FrequencyListPayload: the pick, Where You Fell and why it can't
            // open). A death on record 30 blocks past the far side, so the wheel lists it; the client checks and closes it.
            p.setLastDeathLocation(java.util.Optional.of(net.minecraft.core.GlobalPos.of(level.dimension(),
                    new net.minecraft.core.BlockPos(farX + 30, p.getBlockY(), farZ))));
            if (!com.jayptucker.heroesevolved.vibe.VibeFrequencies.wheel(p, com.jayptucker.heroesevolved.network.FrequencyListPayload.BREACH))
                fail("the Breach wheel didn't open");
        });
        at(t + 50, "breach pick", () -> {
            face(p);
            com.jayptucker.heroesevolved.vibe.VibeBreaches.pickAndHold(p, 0);
        });
        at(t + 110, "breach open?", () -> {
            if (!com.jayptucker.heroesevolved.vibe.VibeBreaches.isOpen(p)) fail("the breach to the tuned spot never opened");
            else {
                line("MULTIPLAYER_CHECK breach open from " + p.blockPosition().toShortString() + " to " + farX + " " + farZ);
                breachFacts(p);
            }
        });
        at(t + 260, "breach close", () -> com.jayptucker.heroesevolved.vibe.VibeBreaches.close(p));
    }

    /**
     * Where the open breach's mouths stand and face, and where the blocks staged at the far end fall in the near mouth's
     * view (ahead of the far mouth is what a viewer behind the near mouth sees). Read through the package-visible test
     * accessors on {@code VibeBreaches}.
     */
    private static void breachFacts(ServerPlayer p) {
        try {
            Class<?> breaches = com.jayptucker.heroesevolved.vibe.VibeBreaches.class;
            var mouthAt = breaches.getDeclaredMethod("mouthAt", ServerPlayer.class, int.class);
            var viewPayload = breaches.getDeclaredMethod("viewPayload", ServerPlayer.class, int.class);
            mouthAt.setAccessible(true);
            viewPayload.setAccessible(true);
            var view = (com.jayptucker.heroesevolved.network.BreachViewPayload) viewPayload.invoke(null, p, 0);
            line("MULTIPLAYER_CHECK breach mouths near " + mouthAt.invoke(null, p, 0) + " far " + mouthAt.invoke(null, p, 1)
                    + "; the near view: center " + view.center() + " facing " + view.normal() + ", far " + view.farCenter()
                    + " facing " + view.farNormal() + ", player at " + p.position() + " looking " + p.getLookAngle());
            var snapshot = view.snapshot();
            if (snapshot == null) { line("MULTIPLAYER_CHECK breach view has no snapshot yet"); return; }
            int grass = net.minecraft.world.level.block.Block.getId(net.minecraft.world.level.block.Blocks.SHORT_GRASS.defaultBlockState());
            int found = 0;
            double least = 1e9, most = -1e9;
            for (int i = 0; i < snapshot.states().length; i++) {
                if (snapshot.states()[i] != grass) continue;
                found++;
                double side = net.minecraft.world.phys.Vec3.atCenterOf(snapshot.at(i)).subtract(view.farCenter()).dot(view.farNormal());
                least = Math.min(least, side);
                most = Math.max(most, side);
            }
            line("MULTIPLAYER_CHECK breach snapshot holds " + found + " short grass (id " + grass + "), " + String.format("%.1f to %.1f", least, most)
                    + " ahead of the far mouth");
        } catch (ReflectiveOperationException | RuntimeException e) {
            line("MULTIPLAYER_CHECK breach facts unreadable: " + e);
        }
    }

    /** Looks south and level on the server, for a step that reads the look in the same tick. */
    private static void face(ServerPlayer p) {
        p.setYRot(0);
        p.setXRot(0);
        p.setYHeadRot(0);
    }

    /** A fighting style's strike with a torch in hand: the torch is put away on the client (FistsPayload over the wire). */
    private static void fists(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        at(t, "fists grant", () -> {
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " phasing");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " 20");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.TORCH));
            EveryPowerDrill.foes(p, FOES);
        });
        at(t + 20, "fists strike", () -> {
            Mob foe = FOES.isEmpty() ? null : FOES.get(0);
            if (foe != null) p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
            com.jayptucker.heroesevolved.combat.FightingStyles.strikeInput(p, foe == null ? -1 : foe.getId());
            com.jayptucker.heroesevolved.combat.FightingStyles.dodge(p, com.jayptucker.heroesevolved.combat.FightingStyles.Dodge.LEFT);
            if (!com.jayptucker.heroesevolved.combat.Fists.up(p)) fail("a strike with a torch in hand didn't put the torch away");
            else line("MULTIPLAYER_CHECK fists: a strike and a dodge with a torch in hand put it away");
        });
    }

    /**
     * Puppet over the network: the client walks a held zombie and sends its steps ({@code PuppetMovePayload}), and the
     * server's corrections go back ({@code PuppetCorrectionPayload}). An upward shove is sent for every correction number
     * the client may hold (it takes only its own); the client hops the body and its steps carry the hop back here.
     */
    private static void puppet(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        Mob[] held = {null};
        double[] ground = {0}, top = {-1e9};
        at(t, "puppet grant", () -> {
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " telepathy");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " 20");
            EveryPowerDrill.command(p, "heroesevolved stamina unlimited " + name + " true");
            com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
            EveryPowerDrill.foes(p, FOES);
        });
        at(t + 30, "puppet read", () -> {
            EveryPowerDrill.foes(p, FOES);
            boolean any = false;
            for (Mob foe : FOES) any |= com.jayptucker.heroesevolved.telepathy.Minds.empty(p, foe, 200, 0);
            if (!any) fail("None of the zombies would forget what it was doing, for Puppet");
        });
        at(t + 75, "puppet take", () -> {
            for (Mob foe : FOES)
                if (com.jayptucker.heroesevolved.telepathy.PossessionService.start(p, foe, 5, false)) { held[0] = foe; break; }
            if (held[0] == null) fail("Puppet took none of the zombies");
            else ground[0] = held[0].getY();
        });
        at(t + 130, "puppet shove", () -> {
            if (held[0] == null) return;
            for (int snap = 0; snap < 5; snap++)
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.PuppetCorrectionPayload(
                        com.jayptucker.heroesevolved.network.PuppetCorrectionPayload.IMPULSE, snap, 0, 0, 0, 0, .6F, 0, 0, 0));
        });
        for (int i = 131; i < 160; i++)
            at(t + i, "puppet watch", () -> { if (held[0] != null) top[0] = Math.max(top[0], held[0].getY()); });
        at(t + 160, "puppet check", () -> {
            if (held[0] == null) return;
            double rose = top[0] - ground[0];
            if (rose < .5) fail("a shove sent to the puppeteer's client never came back as the held zombie's steps (rose " + String.format("%.2f", rose) + ")");
            else line("MULTIPLAYER_CHECK puppet: the client walked the held zombie, took the shove and sent the hop back (rose " + String.format("%.2f", rose) + ")");
            com.jayptucker.heroesevolved.telepathy.PossessionService.end(p, "The check lets go.");
        });
    }

    /**
     * A push that lasts ({@code ImpulsePayload}, the Wither's Undertow): a tide's worth of small pushes crosses the
     * network, the client adds each to its own motion, and the server watches the player it never moved itself drift
     * that way. Nothing else here moves them, so a codec that lost a number or a handler that never ran leaves them
     * standing where they were.
     */
    private static void impulse(ServerPlayer p, int t) {
        net.minecraft.world.phys.Vec3[] from = {null};
        int ticks = com.jayptucker.heroesevolved.wither.WitherGeometry.UNDERTOW_TICKS;
        var push = new net.minecraft.world.phys.Vec3(0, 0, -com.jayptucker.heroesevolved.wither.WitherGeometry.UNDERTOW_PULL);
        at(t, "impulse start", () -> {
            // Nothing to bump into: the stage's zombies stand in front, the push runs behind.
            FOES.forEach(net.minecraft.world.entity.Entity::discard);
            FOES.clear();
            from[0] = p.position();
        });
        for (int i = 1; i <= ticks; i++) at(t + i, "impulse push", () -> com.jayptucker.heroesevolved.network.ImpulsePayload.push(p, push));
        at(t + ticks + 20, "impulse done", () -> {
            var moved = p.position().subtract(from[0]);
            String went = String.format("%.2f", -moved.z);
            if (-moved.z < 5 || -moved.z > 18 || Math.abs(moved.x) > 1)
                fail("impulse: " + ticks + " pushes should carry a standing client 5 to 18 blocks along them; it went " + went
                        + " (and " + String.format("%.2f", moved.x) + " sideways)");
            else line("MULTIPLAYER_CHECK impulse: " + ticks + " pushes crossed the network and the client carried itself " + went + " blocks");
        });
    }

    /**
     * The End fight over the network (-PcheckOnly=dragon; both runs): the Dragon wakes over the player (a real trip to the
     * End), a brood hatches and dives, spitting (Riftwings and their spit are our own entities, which the client must
     * decode), then Wing Gale, Talon Snatch and Breath Maelstrom. The Snatch moves a real player: the talons must hold
     * them without the server kicking them for flying, and the client measures how closely and smoothly it rides.
     */
    private static void dragon(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        int[] most = {0}, spat = {0}, held = {0};
        at(t, "dragon grant", () -> {
            // Geokinesis's awakening seen already, as the drain step does: its scene would hold the player.
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY)
                            .with(com.jayptucker.heroesevolved.ability.registry.ModAbilities.PHASING_ID));
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " phasing");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " " + com.jayptucker.heroesevolved.endgame.EndGeometry.MIN_LEVEL);
        });
        at(t + 10, "dragon wakes", () -> {
            String refused = com.jayptucker.heroesevolved.endgame.EndgameCheck.begin(p);
            if (!refused.isEmpty()) fail("the Dragon didn't wake: " + refused);
            else line("MULTIPLAYER_CHECK dragon: the Living Seal woke over " + name);
        });
        at(t + 100, "dragon brood", () -> {
            if (p.level().dimension() != net.minecraft.world.level.Level.END) {
                fail("the player never reached the End (they are in " + p.level().dimension().location() + ")");
                return;
            }
            line("MULTIPLAYER_CHECK dragon: a spew hatched " + com.jayptucker.heroesevolved.endgame.EndgameCheck.spew() + " Riftwings");
        });
        // Fifteen seconds of the brood circling, diving and spitting at the player.
        for (int k = t + 105; k < t + 400; k += 5) at(k, "dragon brood watch", () -> {
            most[0] = Math.max(most[0], com.jayptucker.heroesevolved.endgame.EndgameCheck.wings());
            spat[0] = Math.max(spat[0], p.serverLevel().getEntities(com.jayptucker.heroesevolved.registry.ModEntities.RIFT_GLOB.get(), x -> true).size());
        });
        at(t + 400, "dragon brood seen", () -> {
            if (most[0] == 0) fail("no Riftwings flew");
            else if (spat[0] == 0) fail("no Riftwing spat at the player in fifteen seconds");
            else line("MULTIPLAYER_CHECK dragon: up to " + most[0] + " Riftwings flew, " + spat[0] + " spits in the air at once");
            com.jayptucker.heroesevolved.endgame.EndgameCheck.clearBrood();
        });
        // Wing Gale from ten blocks off, the player in its cone: how far does the wind really carry a real client?
        net.minecraft.world.phys.Vec3[] stood = {null};
        double[] blown = {0};
        at(t + 410, "dragon gale", () -> {
            stood[0] = p.position();
            if (!com.jayptucker.heroesevolved.endgame.EndgameCheck.ground(com.jayptucker.heroesevolved.endgame.SealGeometry.Move.GALE, p, 10))
                fail("the Dragon wouldn't beat a Wing Gale");
        });
        for (int k = t + 411; k < t + 510; k++) at(k, "dragon gale watch", () -> {
            if (stood[0] != null) blown[0] = Math.max(blown[0], p.position().subtract(stood[0]).horizontalDistance());
        });
        at(t + 510, "dragon gale done", () -> {
            String went = String.format(java.util.Locale.ROOT, "%.1f", blown[0]);
            if (blown[0] < 2) fail("Wing Gale moved the client only " + went + " blocks");
            else if (blown[0] > 20) fail("Wing Gale launched the client " + went + " blocks (its pushes piled up on the server's stale velocity?)");
            else line("MULTIPLAYER_CHECK dragon: Wing Gale blew the client " + went + " blocks back");
        });
        // The talons only catch someone they can hurt: off with the stage's invulnerability, on with Resistance V.
        at(t + 520, "dragon snatch ready", () -> {
            p.getAbilities().invulnerable = false;
            p.onUpdateAbilities();
            p.setHealth(p.getMaxHealth());
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 400, 4, false, false));
            p.teleportTo(p.serverLevel(), 17.5, com.jayptucker.heroesevolved.endgame.EndgameCheck.floor(17.5, 21.5), 21.5, p.getYRot(), 0);
        });
        at(t + 530, "dragon snatch", () -> {
            if (!com.jayptucker.heroesevolved.endgame.EndgameCheck.air(com.jayptucker.heroesevolved.endgame.SealGeometry.Move.SNATCH))
                fail("the Dragon wouldn't snatch");
        });
        for (int k = t + 531; k < t + 660; k++) at(k, "dragon snatch watch", () -> {
            if (com.jayptucker.heroesevolved.endgame.EndgameCheck.snatched() == p) held[0]++;
        });
        at(t + 660, "dragon snatch done", () -> {
            if (held[0] == 0) fail("Talon Snatch never caught the player");
            else line("MULTIPLAYER_CHECK dragon: the talons held the player " + held[0] + " ticks and let go, and the server kept them");
        });
        at(t + 700, "dragon maelstrom", () -> {
            p.getAbilities().invulnerable = true;
            p.onUpdateAbilities();
            if (!com.jayptucker.heroesevolved.endgame.EndgameCheck.air(com.jayptucker.heroesevolved.endgame.SealGeometry.Move.MAELSTROM))
                fail("the Dragon wouldn't ring the player in breath");
        });
        at(t + 900, "dragon home", () -> {
            com.jayptucker.heroesevolved.endgame.EndgameCheck.end(p);
            p.removeEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE);
            stage(p);
        });
        at(t + 960, "dragon over", () -> {
            if (p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) fail("the player didn't get home from the End");
            else line("MULTIPLAYER_CHECK dragon: home from the End");
        });
    }

    /**
     * 2.0 part one over the network (-PcheckOnly=hole; both runs): the Dragon woken over the player and brought down by
     * the console, its fall and change into Sylar (his entity and the change's shell must reach the client), his fight
     * finished by the console, then his death's film played out whole: the player (a Space-Time owner with Hiro's sword)
     * blinks in and runs him through, the blade bursts and throws them back (the client must move them), the sword is a
     * hilt and time is cracked; Peter and Claire, who stepped into the fight by themselves, face him; his last words, the
     * hole, which takes those two first, the inrush (it tears things out of the pack, gone for good)
     * and the sweep that takes them in before the island is gone (they must not be kicked for flying while it hauls),
     * held as a spectator with power and level untouched while it eats the End; then, the island eaten, the film from
     * the hole on the client (HeldPayload), the client's word that it is over (CrossReadyPayload), the crossing into the
     * new world with the power gone, the fall and the strike (LandfallPayload), and the console undoing the crossing.
     */
    /** The power a player holds, or null. */
    private static Object powerOf(ServerPlayer p) {
        return p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES).assignedPower().map(e -> e.getKey()).orElse(null);
    }

    private static void hole(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        MinecraftServer server = p.server;
        int[] before = {0};
        Object[] power = {null};
        int fall = t + 100, sylar = fall + com.jayptucker.heroesevolved.endgame.EndGeometry.FALL_TICKS
                + com.jayptucker.heroesevolved.endgame.EndGeometry.CHANGE_TICKS + 20;
        // How it would have ended comes before the last cut (endgame/Undone).
        int began = sylar + 80, cut = began + com.jayptucker.heroesevolved.endgame.UndoneGeometry.LEAD;
        // Peter and Claire are in the End's fight whatever they were told (story/companion/EndArrival), and face him before
        // his last words, and go into the hole before the players (endgame/Reckoning): the beats after the cut wait for them.
        var cast = com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast.BOTH;
        // (And with anyone else here, they run to the one the burst throws and see to them first.)
        int tend = COMPANIONS.isEmpty() ? 0 : com.jayptucker.heroesevolved.endgame.LastCutGeometry.TEND;
        // (And then whoever came back answers for it.)
        int talk = cut + com.jayptucker.heroesevolved.endgame.LastCutGeometry.CUT_TICKS + tend + com.jayptucker.heroesevolved.endgame.PartingGeometry.TICKS;
        int open = talk + com.jayptucker.heroesevolved.endgame.ReckoningGeometry.talk(cast) + com.jayptucker.heroesevolved.endgame.EndGeometry.WORDS_TICKS
                + com.jayptucker.heroesevolved.endgame.EndGeometry.HOLE_OPEN;
        int pair = com.jayptucker.heroesevolved.endgame.ReckoningGeometry.pair(cast);
        int inrush = open + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.INRUSH_FROM + pair;
        at(t, "hole grant", () -> {
            com.jayptucker.heroesevolved.endgame.hole.BlackHole.reset(server);
            com.jayptucker.heroesevolved.time.TimeCrack.mend(server);
            // Peter taken home, with no body anywhere: he and Claire (EndgameCheck.begin frees her) step into the fight.
            com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
            com.jayptucker.heroesevolved.story.companion.PeterHome.remember(server, p);
            // Space-Time's own awakening (the city vision) would take them out of the End: seen already.
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.TIME_INTRO_SEEN, true);
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY)
                            .with(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID));
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " time_manipulation");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " " + com.jayptucker.heroesevolved.endgame.EndGeometry.MIN_LEVEL);
            p.getInventory().add(new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get()));
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 12));
            p.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 16));
        });
        // The companions: each a power of their own (torn out of them in its own colour), at the End's level, with things
        // in the pack for the inrush, and never Space-Time (the last cut is the lead's).
        for (int i = 0; i < COMPANIONS.size(); i++) {
            ServerPlayer c = COMPANIONS.get(i);
            var id = COMPANION_POWERS[i % COMPANION_POWERS.length];
            at(t + 2, "hole grant " + c.getGameProfile().getName(), () -> {
                String cname = c.getGameProfile().getName();
                c.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                        c.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(id));
                EveryPowerDrill.command(c, "heroesevolved power replace " + cname + " " + id.getPath());
                EveryPowerDrill.command(c, "heroesevolved power level " + cname + " " + com.jayptucker.heroesevolved.endgame.EndGeometry.MIN_LEVEL);
                c.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 12));
                c.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 16));
            });
        }
        at(t + 10, "hole dragon wakes", () -> {
            String refused = com.jayptucker.heroesevolved.endgame.EndgameCheck.begin(p);
            if (!refused.isEmpty()) fail("the Dragon didn't wake: " + refused);
            // The companions go in beside the lead.
            var end = server.getLevel(net.minecraft.world.level.Level.END);
            for (int i = 0; i < COMPANIONS.size(); i++) {
                ServerPlayer c = COMPANIONS.get(i);
                var at = p.position().add(i % 2 == 0 ? 3 : -3, 0, 2 + i);
                end.getChunk(net.minecraft.core.BlockPos.containing(at));
                com.jayptucker.heroesevolved.endgame.EndBattle.place(c, end, at, p.getYRot(), 0);
            }
        });
        at(fall, "hole fall", () -> {
            if (p.level().dimension() != net.minecraft.world.level.Level.END) {
                fail("the player never reached the End (they are in " + p.level().dimension().location() + ")");
                return;
            }
            before[0] = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p);
            power[0] = powerOf(p);
            line("MULTIPLAYER_CHECK hole: " + com.jayptucker.heroesevolved.endgame.EndBattle.operatorStart(p, 4));
        });
        at(fall + 40, "hole fallen", () -> {
            if (com.jayptucker.heroesevolved.endgame.EndgameCheck.stage() != com.jayptucker.heroesevolved.endgame.EndBattle.FALL) fail("the Dragon isn't lying fallen");
            else if (!com.jayptucker.heroesevolved.endgame.EndgameCheck.dragonLeft()) fail("the fallen Dragon left the world");
            else line("MULTIPLAYER_CHECK hole: the Dragon lies fallen, still in the world");
        });
        at(sylar, "hole sylar", () -> {
            if (com.jayptucker.heroesevolved.endgame.EndgameCheck.stage() != com.jayptucker.heroesevolved.endgame.EndBattle.SYLAR || !com.jayptucker.heroesevolved.endgame.EndgameCheck.sylarStands())
                fail("the change didn't end in Sylar's fight (stage " + com.jayptucker.heroesevolved.endgame.EndgameCheck.stage() + ")");
            else line("MULTIPLAYER_CHECK hole: the Dragon changed into Sylar and his Inheritance began");
        });
        at(began, "hole cut", () -> {
            line("MULTIPLAYER_CHECK hole: " + com.jayptucker.heroesevolved.endgame.EndBattle.operatorStart(p, 8));
            if (com.jayptucker.heroesevolved.endgame.EndgameCheck.stabber() != p || !com.jayptucker.heroesevolved.endgame.EndgameCheck.blinks())
                fail("the last cut didn't choose the Space-Time owner to blink in");
            else if (!com.jayptucker.heroesevolved.endgame.LastCut.watching(p)) fail("the player isn't watching the last cut");
            else line("MULTIPLAYER_CHECK hole: the last cut begins; the player blinks in to run him through");
            for (ServerPlayer c : COMPANIONS)
                if (!com.jayptucker.heroesevolved.endgame.LastCut.watching(c)) fail(c.getGameProfile().getName() + " isn't watching the last cut");
                else line("MULTIPLAYER_CHECK hole: " + c.getGameProfile().getName() + " watches the last cut too");
        });
        at(began + com.jayptucker.heroesevolved.endgame.UndoneGeometry.STOP + 10, "hole undone", () -> {
            if (com.jayptucker.heroesevolved.time.TimeCrack.cracked(server) || !p.isAlive() || p.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get()) != 1)
                fail("how it would have ended was really done to the player");
            else line("MULTIPLAYER_CHECK hole: how it would have ended is seen first, and nothing of it is done to anybody");
        });
        at(cut + com.jayptucker.heroesevolved.endgame.LastCutGeometry.THRUST + 2, "hole thrust", () -> {
            var front = com.jayptucker.heroesevolved.endgame.EndgameCheck.front();
            if (front == null || p.position().distanceTo(front) > .6) fail("the player isn't before him for the thrust: " + p.position() + " vs " + front);
            else line("MULTIPLAYER_CHECK hole: face to face with him for the thrust");
        });
        at(cut + com.jayptucker.heroesevolved.endgame.LastCutGeometry.LANDED + 5, "hole burst", () -> {
            int hilt = p.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get());
            int whole = p.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get());
            var front = com.jayptucker.heroesevolved.endgame.EndgameCheck.front();
            double thrown = front == null ? 0 : p.position().distanceTo(front);
            if (hilt != 1 || whole != 0) fail("the burst left " + whole + " whole sword(s) and " + hilt + " hilt(s) in the pack");
            else if (!com.jayptucker.heroesevolved.time.TimeCrack.cracked(server)) fail("time isn't cracked after the burst");
            else if (thrown < 2) fail("the burst didn't throw the player back (" + String.format("%.1f", thrown) + " blocks)");
            else line("MULTIPLAYER_CHECK hole: the blade burst off the hilt, threw the player " + String.format("%.1f", thrown) + " blocks back, and time is cracked");
        });
        if (tend > 0) at(cut + com.jayptucker.heroesevolved.endgame.LastCutGeometry.TEND_AT + com.jayptucker.heroesevolved.endgame.LastCutGeometry.TURN, "hole tend", () -> {
            for (ServerPlayer c : COMPANIONS) {
                double off = c.position().subtract(p.position()).horizontalDistance();
                if (off > 3.8) fail(c.getGameProfile().getName() + " didn't run to the player the burst threw (" + String.format("%.1f", off) + " blocks off)");
                else line("MULTIPLAYER_CHECK hole: " + c.getGameProfile().getName() + " is by the player the burst threw, " + String.format("%.1f", off) + " blocks off");
            }
        });
        at(talk + 20, "hole company", () -> {
            if (com.jayptucker.heroesevolved.endgame.Reckoning.pairing() != pair) fail("Peter and Claire aren't both facing him ("
                    + com.jayptucker.heroesevolved.endgame.Reckoning.pairing() + "; " + com.jayptucker.heroesevolved.story.companion.EndArrival.status(server) + ")");
            else line("MULTIPLAYER_CHECK hole: Peter and Claire stepped into the fight, and face him");
        });
        at(inrush + 10, "hole company gone", () -> {
            if (!com.jayptucker.heroesevolved.story.companion.PeterData.get(server).crossed() || !com.jayptucker.heroesevolved.story.claire.ClaireData.get(server).crossed())
                fail("the hole didn't take Peter and Claire before the players");
            else if (com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(p)) fail("the hole took the player before Peter and Claire");
            else line("MULTIPLAYER_CHECK hole: the hole took Claire and Peter before any player");
        });
        at(open + 10, "hole open", () -> {
            if (com.jayptucker.heroesevolved.endgame.hole.BlackHole.at(server) == null) fail("the black hole didn't open");
            else if (!com.jayptucker.heroesevolved.endgame.hole.Inrush.in(p.getUUID())) fail("the player doesn't fight its inrush");
            else line("MULTIPLAYER_CHECK hole: the black hole is open at " + com.jayptucker.heroesevolved.endgame.hole.BlackHole.at(server));
            for (ServerPlayer c : COMPANIONS)
                if (!com.jayptucker.heroesevolved.endgame.hole.Inrush.in(c.getUUID())) fail(c.getGameProfile().getName() + " doesn't fight its inrush");
                else line("MULTIPLAYER_CHECK hole: " + c.getGameProfile().getName() + " fights its inrush too");
        });
        at(inrush + 30, "hole inrush", () -> {
            if (com.jayptucker.heroesevolved.endgame.hole.BlackHole.at(server) == null) return;
            if (com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(p)) { fail("the hole took the player before they fought it"); return; }
            int had = p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) + p.getInventory().countItem(net.minecraft.world.item.Items.ENDER_PEARL);
            for (int i = 0; i < 2; i++) com.jayptucker.heroesevolved.endgame.hole.Inrush.tear(p, p.serverLevel(), com.jayptucker.heroesevolved.endgame.hole.BlackHole.at(server));
            int has = p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) + p.getInventory().countItem(net.minecraft.world.item.Items.ENDER_PEARL);
            if (has >= had && had > 0) fail("the inrush tore nothing out of the pack");
            else if (p.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()) != 1) fail("the inrush tore out the hilt");
            else line("MULTIPLAYER_CHECK hole: the inrush tears things out of the pack (" + had + " to " + has + "), never the hilt");
        });
        // Whoever tried to stop time goes in on their own, with everyone else still fighting it (endgame/hole/Inrush).
        if (!COMPANIONS.isEmpty()) at(open + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_FROM + pair + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_TICKS + 8, "hole first", () -> {
            if (!com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(p)) fail("the hole didn't take the Space-Time user first");
            else if (COMPANIONS.stream().anyMatch(com.jayptucker.heroesevolved.endgame.hole.BlackHole::held)) fail("the hole took somebody else before the Space-Time user was in");
            else line("MULTIPLAYER_CHECK hole: the Space-Time user went in first, with everyone else still fighting it");
        });
        for (ServerPlayer c : COMPANIONS) {
            int[] had = {0};
            Object[] own = {null};
            at(fall, "hole note " + c.getGameProfile().getName(), () -> {
                had[0] = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(c);
                own[0] = powerOf(c);
            });
            at(inrush + 60, "hole swept " + c.getGameProfile().getName(), () -> companionTaken(c, had[0], own[0], clock + 6000));
        }
        at(inrush + 60, "hole swept", () -> holeTaken(p, before[0], power[0], open + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_FROM
                + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_SPREAD + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_TICKS + pair + 200));
    }

    /** Waits for the sweep to take the player, checks what it took (only what it tore out), then waits for the island to go. */
    private static void holeTaken(ServerPlayer p, int before, Object power, int deadline) {
        MinecraftServer server = p.server;
        if (p.hasDisconnected()) { fail("the player was disconnected while the inrush hauled them in"); return; }
        if (!com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(p)) {
            if (clock < deadline) at(clock + 10, "hole swept", () -> holeTaken(p, before, power, deadline));
            else {
                var data = com.jayptucker.heroesevolved.endgame.hole.HoleData.get(server);
                fail("the sweep never took the player (" + p.position() + "; " + com.jayptucker.heroesevolved.endgame.hole.HoleEater.status(server)
                        + "; in the inrush " + com.jayptucker.heroesevolved.endgame.hole.Inrush.in(p.getUUID()) + ", drawn " + data.drawn().contains(p.getUUID())
                        + ", " + (server.overworld().getGameTime() - data.drawnAt()) + " ticks since it drew them, " + p.gameMode.getGameModeForPlayer()
                        + ", alive " + p.isAlive() + ", in " + p.level().dimension().location() + ")");
            }
            return;
        }
        if (com.jayptucker.heroesevolved.endgame.hole.HoleEater.eaten(server)) fail("the island was gone before the sweep took the player");
        if (!p.isSpectator()) fail("the held player isn't a spectator");
        int level = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p);
        if (level != before || !java.util.Objects.equals(power, powerOf(p)))
            fail("the hole took something: level " + before + " -> " + level + ", power " + power + " -> " + powerOf(p));
        else line("MULTIPLAYER_CHECK hole: swept in and held, power and level untouched, while it eats; " + String.join("; ", com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(server)));
        holeEaten(p, clock + 6000);
    }

    /** Waits for the last block, then for the client's films and the crossing they end in. */
    private static void holeEaten(ServerPlayer p, int deadline) {
        MinecraftServer server = p.server;
        if (p.hasDisconnected()) { fail("the player was disconnected while the hole held them"); return; }
        if (!com.jayptucker.heroesevolved.endgame.hole.HoleEater.eaten(server)) {
            if (clock < deadline) at(clock + 20, "hole eaten", () -> holeEaten(p, deadline));
            else fail("the hole never finished eating the End (" + com.jayptucker.heroesevolved.endgame.hole.HoleEater.status(server) + ")");
            return;
        }
        line("MULTIPLAYER_CHECK hole: " + com.jayptucker.heroesevolved.endgame.hole.HoleEater.status(server));
        // The death film's tail (client/hole/LastCutFilm.ISLAND_TAIL), the eruption film, then the client says it is ready
        // (CrossReadyPayload) and the player crosses; the server's own fallback comes later (HoleGeometry.CROSS_AFTER).
        holeCrossed(p, clock + 60 + com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.LENGTH + 260);
    }

    /** Waits for the crossing the client's word starts, then for the strike. */
    private static void holeCrossed(ServerPlayer p, int deadline) {
        MinecraftServer server = p.server;
        if (p.hasDisconnected()) { fail("the player was disconnected before they crossed"); return; }
        if (!com.jayptucker.heroesevolved.newworld.NewWorld.crossed(p)) {
            if (clock < deadline) at(clock + 10, "hole cross", () -> holeCrossed(p, deadline));
            else fail("the player never crossed: the client's ready word never came (" + com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(p) + " held)");
            return;
        }
        if (com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(p)) fail("the player crossed but is still held");
        else if (!com.jayptucker.heroesevolved.newworld.NewWorld.is(p.level())) fail("the player crossed but is in " + p.level().dimension().location());
        else if (powerOf(p) != null) fail("the player crossed with their power: " + powerOf(p));
        else if (p.isSpectator()) fail("the player crossed as a spectator");
        else line("MULTIPLAYER_CHECK hole: the films over, the player crossed into the new world, power gone, falling from " + Math.round(p.getY()));
        holeStruck(p, clock + com.jayptucker.heroesevolved.newworld.NewWorldGeometry.HANG_MOST + com.jayptucker.heroesevolved.newworld.NewWorldGeometry.FALL_MOST + 40);
    }

    private static void holeStruck(ServerPlayer p, int deadline) {
        MinecraftServer server = p.server;
        if (p.hasDisconnected()) { fail("the player was disconnected while falling"); return; }
        if (com.jayptucker.heroesevolved.newworld.Landfall.falling(p) && !com.jayptucker.heroesevolved.newworld.Landfall.struck(p)) {
            if (clock < deadline) at(clock + 5, "hole strike", () -> holeStruck(p, deadline));
            else fail("the player never struck the ground (" + p.position() + ")");
            return;
        }
        var record = com.jayptucker.heroesevolved.newworld.NewWorldData.get(server).crossed(p.getUUID());
        if (!p.isAlive()) fail("the strike killed the player");
        else if (record == null || !record.landed()) fail("the strike wasn't recorded");
        else line("MULTIPLAYER_CHECK hole: struck the new world at " + record.landing().toShortString() + " with " + p.getHealth() + " health");
        at(clock + 60, "hole down", () -> {
            if (!com.jayptucker.heroesevolved.newworld.Landfall.down(p) || !com.jayptucker.heroesevolved.motion.LaidFlat.flat(p))
                fail("the player wasn't lying where they struck (" + p.getForcedPose() + ")");
            else line("MULTIPLAYER_CHECK hole: lying in the crater, coming round");
        });
        at(clock + 200, "hole clean", () -> holeClean(p, clock + 3000));
    }

    /** Once every companion has landed and been seen lying there: where each came down, and everyone's crossing undone. */
    private static void holeClean(ServerPlayer p, int deadline) {
        MinecraftServer server = p.server;
        if (companionsLanded < COMPANIONS.size() && clock < deadline) {
            at(clock + 20, "hole clean", () -> holeClean(p, deadline));
            return;
        }
        if (companionsLanded < COMPANIONS.size()) fail("only " + companionsLanded + " of " + COMPANIONS.size() + " companions landed");
        if (!COMPANIONS.isEmpty()) {
            // Everyone lands on their own, on their own side of the first town.
            List<ServerPlayer> all = new ArrayList<>(COMPANIONS);
            all.add(0, p);
            var data = com.jayptucker.heroesevolved.newworld.NewWorldData.get(server);
            for (ServerPlayer a : all) {
                var mine = data.crossed(a.getUUID());
                if (mine == null || !mine.landed()) continue;
                double nearest = Double.MAX_VALUE;
                for (ServerPlayer b : all) {
                    var theirs = data.crossed(b.getUUID());
                    if (b == a || theirs == null || !theirs.landed()) continue;
                    double dx = mine.landing().getX() - theirs.landing().getX(), dz = mine.landing().getZ() - theirs.landing().getZ();
                    nearest = Math.min(nearest, Math.sqrt(dx * dx + dz * dz));
                }
                if (nearest < com.jayptucker.heroesevolved.newworld.NewWorldGeometry.TOWN_NEVER_NEARER - 8)
                    fail(a.getGameProfile().getName() + " landed only " + Math.round(nearest) + " blocks from another player");
                else line("MULTIPLAYER_CHECK hole: " + a.getGameProfile().getName() + " landed alone, " + Math.round(nearest) + " blocks from the nearest other");
            }
        }
        // A few seconds for every client to settle in the old world before the check's last word.
        if (!COMPANIONS.isEmpty()) at(clock + 80, "hole settled", () -> line("MULTIPLAYER_CHECK hole: everyone is home"));
        for (ServerPlayer c : COMPANIONS) {
            String undone = com.jayptucker.heroesevolved.newworld.NewWorldAdmin.undo(c);
            if (c.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) fail("the console's undo left " + c.getGameProfile().getName() + " in " + c.level().dimension().location());
            else line("MULTIPLAYER_CHECK hole: " + undone);
            stage(c);
        }
        {
            String undone = com.jayptucker.heroesevolved.newworld.NewWorldAdmin.undo(p);
            if (p.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) fail("the console's undo left the player in " + p.level().dimension().location());
            else if (p.getInventory().countItem(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()) != 1) fail("the player lost the hilt crossing");
            else line("MULTIPLAYER_CHECK hole: " + undone);
            com.jayptucker.heroesevolved.endgame.hole.BlackHole.reset(server);
            com.jayptucker.heroesevolved.time.TimeCrack.mend(server);
            com.jayptucker.heroesevolved.endgame.EndBattle.reset(server, false);
            com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            stage(p);
        }
    }

    /** The powers the companions are given for the hole step, in turn: each torn out in its own colour. */
    private static final net.minecraft.resources.ResourceLocation[] COMPANION_POWERS = {
            com.jayptucker.heroesevolved.ability.registry.ModAbilities.PYROKINESIS_ID,
            com.jayptucker.heroesevolved.ability.registry.ModAbilities.HYDROKINESIS_ID,
            // (One player has a power at a time, and the End takes nobody without one.)
            com.jayptucker.heroesevolved.ability.registry.ModAbilities.PHASING_ID,
            com.jayptucker.heroesevolved.ability.registry.ModAbilities.CRYOKINESIS_ID,
            com.jayptucker.heroesevolved.ability.registry.ModAbilities.TELEKINESIS_ID};

    /** A companion, swept in: held as a spectator, power and level untouched, then on to their crossing. */
    private static void companionTaken(ServerPlayer c, int before, Object power, int deadline) {
        String name = c.getGameProfile().getName();
        if (c.hasDisconnected()) { fail(name + " was disconnected while the inrush hauled them in"); return; }
        if (!com.jayptucker.heroesevolved.endgame.hole.BlackHole.held(c)) {
            if (clock < deadline) at(clock + 10, "hole swept " + name, () -> companionTaken(c, before, power, deadline));
            else fail("the sweep never took " + name + " (" + c.position() + ", in " + c.level().dimension().location() + ")");
            return;
        }
        if (!c.isSpectator()) fail("the held " + name + " isn't a spectator");
        int level = com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(c);
        if (level != before || !java.util.Objects.equals(power, powerOf(c)))
            fail("the hole took something from " + name + ": level " + before + " -> " + level + ", power " + power + " -> " + powerOf(c));
        else line("MULTIPLAYER_CHECK hole: " + name + " swept in and held, " + power + " and level untouched");
        companionCrossed(c, clock + 6000 + com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.LENGTH + 400);
    }

    /** A companion's own client ends its films and says so; they cross, power gone, and fall. */
    private static void companionCrossed(ServerPlayer c, int deadline) {
        String name = c.getGameProfile().getName();
        if (c.hasDisconnected()) { fail(name + " was disconnected before they crossed"); return; }
        if (!com.jayptucker.heroesevolved.newworld.NewWorld.crossed(c)) {
            if (clock < deadline) at(clock + 10, "hole cross " + name, () -> companionCrossed(c, deadline));
            else fail(name + " never crossed: their client's ready word never came");
            return;
        }
        if (!com.jayptucker.heroesevolved.newworld.NewWorld.is(c.level())) fail(name + " crossed but is in " + c.level().dimension().location());
        else if (powerOf(c) != null) fail(name + " crossed with their power: " + powerOf(c));
        else if (c.isSpectator()) fail(name + " crossed as a spectator");
        else line("MULTIPLAYER_CHECK hole: " + name + " crossed into the new world, power gone, falling from " + Math.round(c.getY()));
        companionStruck(c, clock + com.jayptucker.heroesevolved.newworld.NewWorldGeometry.FALL_MOST + 40);
    }

    /** A companion strikes the ground, lives, and lies there coming round. */
    private static void companionStruck(ServerPlayer c, int deadline) {
        String name = c.getGameProfile().getName();
        if (c.hasDisconnected()) { fail(name + " was disconnected while falling"); return; }
        if (com.jayptucker.heroesevolved.newworld.Landfall.falling(c) && !com.jayptucker.heroesevolved.newworld.Landfall.struck(c)) {
            if (clock < deadline) at(clock + 5, "hole strike " + name, () -> companionStruck(c, deadline));
            else { fail(name + " never struck the ground (" + c.position() + ")"); companionsLanded++; }
            return;
        }
        var record = com.jayptucker.heroesevolved.newworld.NewWorldData.get(c.server).crossed(c.getUUID());
        if (!c.isAlive()) fail("the strike killed " + name);
        else if (record == null || !record.landed()) fail(name + "'s strike wasn't recorded");
        else line("MULTIPLAYER_CHECK hole: " + name + " struck the new world at " + record.landing().toShortString() + " with " + c.getHealth() + " health");
        at(clock + 60, "hole down " + name, () -> {
            if (!com.jayptucker.heroesevolved.newworld.Landfall.down(c) || !com.jayptucker.heroesevolved.motion.LaidFlat.flat(c))
                fail(name + " wasn't lying where they struck (" + c.getForcedPose() + ")");
            else line("MULTIPLAYER_CHECK hole: " + name + " is lying in their crater, coming round");
            companionsLanded++;
        });
    }

    /**
     * The story after the way back, over the network (-PcheckOnly=story; both runs): Claire's call comes in beats on a
     * real server and breaks its breach open a short walk from the player; through it, the Wither's fight with Claire caged over
     * the dais (her cage and spool are our own entities and synced state the client must decode); a blow it drinks her
     * for, the spool broken, its death and her talk, then her landing at home; then the solar flare through its storm,
     * its heat (the player's gauge on the server, the sky and countdown on the client), night's auroras, its arrival and
     * clearing. The client photographs each (MultiplayerCheckClient.story).
     */
    private static void story(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        MinecraftServer server = p.server;
        at(t, "story reset", () -> {
            // No power is needed: the console's call opens beside whoever it names. (Granting Space-Time here started
            // its awakening vision, which took the player to Odessa, and no breach can open beside someone there.)
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            com.jayptucker.heroesevolved.flare.SolarFlare.clear(server);
        });
        at(t + 20, "story call", () -> {
            com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server).win();
            line("MULTIPLAYER_CHECK story: " + com.jayptucker.heroesevolved.story.claire.ClaireStory.callNow(p));
        });
        int caged = t + 20 + com.jayptucker.heroesevolved.story.claire.ClaireStory.CALL_TICKS + 30;
        at(caged, "story caged", () -> {
            var data = com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
            if (!data.caged() || data.breach() == null) fail("Claire's call ended without her caged behind a breach (" + data.stage() + ")");
            else if (!com.jayptucker.heroesevolved.wither.WitherArena.busy(server)) fail("her breach opened no way into the Wither's fight");
            else line("MULTIPLAYER_CHECK story: her call ended, and her breach opened at " + data.breach().toShortString()
                    + ", " + String.format(java.util.Locale.ROOT, "%.1f", net.minecraft.world.phys.Vec3.atBottomCenterOf(data.breach()).distanceTo(p.position())) + " blocks from the player");
        });
        // The client photographs its chat (the call) once the last beat lands; then into her fight.
        at(caged + 90, "story enter", () -> {
            String refused = com.jayptucker.heroesevolved.wither.ClaireCheck.enter(p);
            if (!refused.isEmpty()) fail("Claire's fight: " + refused);
            else line("MULTIPLAYER_CHECK story: in the Ossuary with Claire caged over the dais");
        });
        at(caged + 260, "story drink", () -> {
            if (!com.jayptucker.heroesevolved.wither.ClaireCheck.hit(p)) fail("the Wither took no blow");
        });
        at(caged + 300, "story drunk", () -> line("MULTIPLAYER_CHECK story: after a blow, " + com.jayptucker.heroesevolved.wither.ClaireCheck.describe()));
        at(caged + 320, "story cut", () -> {
            if (!com.jayptucker.heroesevolved.wither.ClaireCheck.cut(p)) fail("the spool wouldn't break");
            else line("MULTIPLAYER_CHECK story: the spool broke and her thread is cut");
        });
        at(caged + 420, "story kill", () -> {
            if (!com.jayptucker.heroesevolved.wither.ClaireCheck.kill(p)) fail("the Wither wouldn't die");
        });
        // Its death (110 ticks), then her drift, her chains and her talk (150 ticks on).
        int talk = caged + 420 + com.jayptucker.heroesevolved.wither.WitherGeometry.DEATH_TICKS + com.jayptucker.heroesevolved.wither.ClaireCage.SCENE_TALK + 60;
        at(talk, "story talk", () -> {
            var data = com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
            var said = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
            if (!data.freed()) fail("its death didn't free Claire (" + data.stage() + ")");
            else if (said == null) fail("freed, Claire never talked to the one who killed it");
            else if (p.distanceTo(said.speaker) > 6.5) fail(String.format("Claire's talk left %s %.1f blocks from her", name, p.distanceTo(said.speaker)));
            else line(String.format("MULTIPLAYER_CHECK story: Claire is free and talking to %s, %.1f blocks in front of her", name, p.distanceTo(said.speaker)));
        });
        at(talk + 80, "story home", () -> {
            var said = com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p);
            if (said != null) com.jayptucker.heroesevolved.story.dialogue.Dialogue.end(said);
            com.jayptucker.heroesevolved.wither.WitherArena.sendHome(p);
        });
        at(talk + 140, "story landed", () -> {
            var claire = com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server);
            if (claire == null) fail("Claire never landed at home");
            else line("MULTIPLAYER_CHECK story: Claire landed " + String.format(java.util.Locale.ROOT, "%.1f", claire.distanceTo(p)) + " blocks from " + name);
        });
        // The flare: the sun struck (the client photographs each beat), then its last hours (a storm, its heat building
        // but not yet burning), a night of auroras, and the hit, felt in the morning sun (low in the east).
        int flare = talk + 260;
        at(flare, "story flare", () -> {
            stage(p);
            server.overworld().setDayTime(2500);
            line("MULTIPLAYER_CHECK story: " + com.jayptucker.heroesevolved.flare.SolarFlare.start(server));
        });
        at(flare + 100, "story film", () -> {
            if (!com.jayptucker.heroesevolved.flare.SolarFlare.watching(p)) fail("the eruption film isn't keeping its watcher safe");
            else line("MULTIPLAYER_CHECK story: " + name + " is watching the eruption, kept safe");
        });
        int after = flare + com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.LENGTH + 60;
        at(after, "story last hours", () -> {
            if (com.jayptucker.heroesevolved.flare.SolarFlare.watching(p)) fail("the film's protection outlived the film");
            server.overworld().setDayTime(2500);
            line("MULTIPLAYER_CHECK story: " + com.jayptucker.heroesevolved.flare.SolarFlare.jump(server, .9F));
        });
        at(after + 180, "story heat building", () -> {
            float heat = com.jayptucker.heroesevolved.flare.SolarFlare.heat(p);
            if (heat <= 0 || heat >= 1) fail("in its last hours, out in the open by day, the heat gauge should be rising but not yet burning: " + heat);
            else line("MULTIPLAYER_CHECK story: in its last hours the heat gauge is rising: " + String.format(java.util.Locale.ROOT, "%.2f", heat));
        });
        at(after + 200, "story night", () -> server.overworld().setDayTime(18000));
        at(after + 360, "story arrive", () -> {
            server.overworld().setDayTime(2500);
            line("MULTIPLAYER_CHECK story: " + com.jayptucker.heroesevolved.flare.SolarFlare.jump(server, 1));
        });
        at(after + 540, "story heat felt", () -> {
            float heat = com.jayptucker.heroesevolved.flare.SolarFlare.heat(p);
            if (heat <= 0) fail("in the open once the flare hit, the player's gauge never rose");
            else line("MULTIPLAYER_CHECK story: the player's heat gauge stands at " + String.format(java.util.Locale.ROOT, "%.2f", heat));
        });
        at(after + 600, "story clear", () -> {
            if (!com.jayptucker.heroesevolved.flare.SolarFlare.arrived(server)) fail("the flare never arrived");
            line("MULTIPLAYER_CHECK story: " + com.jayptucker.heroesevolved.flare.SolarFlare.clear(server));
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            server.overworld().setDayTime(6000);
        });
        at(after + 660, "story over", () -> line("MULTIPLAYER_CHECK story: done"));
    }

    /**
     * Claire freed beside the player and Peter brought to them, and every menu of each one's talk at home walked from
     * the server, so each page goes out to this client; then both are reset, and the way back as it was.
     */
    private static void homeTalks(ServerPlayer p) {
        MinecraftServer server = p.server;
        var wayBack = com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server);
        boolean wasWon = wayBack.won();
        int[] pages = {0};
        try {
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            wayBack.win();
            com.jayptucker.heroesevolved.story.claire.ClaireStory.cageNow(server);
            String freed = com.jayptucker.heroesevolved.admin.AdminEvents.start(server, p, "claire", 2);
            var claire = com.jayptucker.heroesevolved.story.claire.ClaireHome.find(server);
            if (claire == null) { fail("Claire couldn't be freed beside the player: " + freed); return; }
            claire.land(0, false);
            var saidClaire = Dialogue.explore(p, () -> com.jayptucker.heroesevolved.story.claire.ClaireTalks.open(p, claire), talk -> pages[0]++);
            if (!saidClaire.contains("How do we get to the End?")) fail("Claire's talk at home never reached its End question: " + saidClaire);
            int claires = pages[0];
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
            com.jayptucker.heroesevolved.story.companion.PeterHome.summon(p);
            var peter = com.jayptucker.heroesevolved.story.companion.PeterHome.find(server);
            if (peter == null) { fail("Peter couldn't be brought to the player"); return; }
            peter.land(0, false);
            var saidPeter = Dialogue.explore(p, () -> com.jayptucker.heroesevolved.story.companion.PeterTalks.open(p, peter), talk -> pages[0]++);
            if (!saidPeter.contains("I need you to do something.")) fail("Peter's talk at home never reached his orders: " + saidPeter);
            line("MULTIPLAYER_CHECK home talks: " + claires + " pages of Claire's talk and " + (pages[0] - claires)
                    + " of Peter's went out to this client");
        } finally {
            com.jayptucker.heroesevolved.story.claire.ClaireStory.reset(server);
            com.jayptucker.heroesevolved.story.companion.PeterHome.reset(server);
            if (!wasWon) wayBack.reset();
        }
    }

    /** Where the check stands: 150 blocks from spawn, as every preview does. */
    private static final int STAGE = 150;

    private static void stage(ServerPlayer p) {
        PrologueService.skip(p);
        CryoChamberService.release(p);
        p.setGameMode(GameType.SURVIVAL);
        p.getAbilities().invulnerable = true;
        p.onUpdateAbilities();
        var level = p.server.overworld();
        level.setDayTime(6000);
        // Out on open ground, well clear of the spawn bunker: staged over spawn, the player stood in the bunker and
        // Puppet's zombies were walled off from Read Mind.
        level.getChunk(STAGE >> 4, STAGE >> 4);
        int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, STAGE, STAGE);
        p.teleportTo(level, STAGE + .5, ground, STAGE + .5, 0, 0);
        // Zombies a drill left behind elsewhere go: one 243 blocks off was picked to speak, unloaded, and ended the talk.
        FOES.removeIf(foe -> {
            boolean far = foe.level() != level || foe.distanceToSqr(p) > 16 * 16;
            if (far) foe.discard();
            return far;
        });
        EveryPowerDrill.foes(p, FOES);
    }

    private static void at(int tick, String what, Runnable step) {
        PLAN.computeIfAbsent(tick, ignored -> new ArrayList<>()).add(() -> {
            try {
                step.run();
            } catch (Throwable error) {
                fail(what + " threw " + error);
                error.printStackTrace();
            }
        });
    }

    private static void line(String text) {
        System.out.println(text);
        LINES.add(text);
    }

    private static void fail(String why) {
        failures++;
        line("MULTIPLAYER_CHECK FAIL " + why);
    }

    private static void finish(MinecraftServer server) {
        finished = true;
        PLAN.clear();
        line("MULTIPLAYER_CHECK server finished with " + failures + " failure(s)");
        try {
            Files.write(server.getServerDirectory().resolve(REPORT), List.copyOf(LINES));
        } catch (IOException e) {
            System.out.println("MULTIPLAYER_CHECK could not write its report: " + e);
        }
        // The verdict goes first as a message, then as the kick's reason: with three clients on one machine one of them
        // now and then lost the kick's reason (a bare "Disconnected"), while a message before it always arrives.
        List<ServerPlayer> everyone = new ArrayList<>(COMPANIONS);
        if (player != null) everyone.add(0, player);
        for (ServerPlayer c : everyone)
            if (!c.hasDisconnected()) c.sendSystemMessage(Component.literal(DONE + " failures=" + failures));
        for (ServerPlayer c : everyone)
            if (!c.hasDisconnected()) c.connection.disconnect(Component.literal(DONE + " failures=" + failures));
        haltIn = 40;
    }
}
