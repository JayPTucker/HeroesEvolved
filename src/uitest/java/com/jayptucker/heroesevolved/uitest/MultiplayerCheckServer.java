package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.network.chat.Component;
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
    /** The report in the server's directory: one line per step, and a line with FAIL in it per failure. */
    public static final String REPORT = "multiplayer-check-server.txt";
    private static final int JOIN_TIMEOUT = 20 * 60 * 5;
    private static final List<String> LINES = Collections.synchronizedList(new ArrayList<>());
    private static final TreeMap<Integer, List<Runnable>> PLAN = new TreeMap<>();
    private static final List<Mob> FOES = new ArrayList<>();
    private static ServerPlayer player;
    private static int clock, idle, failures, fired, haltIn = -1;
    private static boolean finished;

    private MultiplayerCheckServer() {
    }

    private static boolean on() {
        return Boolean.getBoolean("heroes.check.server");
    }

    @SubscribeEvent
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (!on() || player != null || !(event.getEntity() instanceof ServerPlayer joined)) return;
        player = joined;
        line("MULTIPLAYER_CHECK " + joined.getGameProfile().getName() + " joined from "
                + joined.connection.getConnection().getRemoteAddress());
        plan(joined);
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!on() || finished || event.getEntity() != player) return;
        fail("the client left before the check finished (its log has the reason)");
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
        if (player == null) {
            if (++idle > JOIN_TIMEOUT) {
                fail("no client joined within five minutes");
                finish(server);
            }
            return;
        }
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
        if (only != null && !only.equals("dialogue")) {
            if (only.equals("admin")) {
                at(40, "stage the player", () -> stage(p));
                admin(p, 300);
                return;
            }
            if (!only.equals("breach")) {
                at(1, "only", () -> fail("-PcheckOnly=" + only + " names no step (breach, dialogue, admin, charge, drain, time, mayor, objectives, lives, impulse, dragon or story)"));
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
        at(t + 100, "time trade press", () -> {
            net.minecraft.world.phys.Vec3 stood = p.position();
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, husk[0].getBoundingBox().getCenter());
            var result = com.jayptucker.heroesevolved.ability.service.AbilityUseService.activateAssignedAction(p,
                    com.jayptucker.heroesevolved.ability.AbilitySlot.TERTIARY, false);
            if (husk[0].position().distanceTo(stood) > .01) fail("Trade Places did not swap the player and the husk (" + result + ")");
            else line("MULTIPLAYER_CHECK time: Trade Places swapped the player and the husk; the snap went to the client");
        });
        at(t + 130, "time done", () -> { if (husk[0] != null) husk[0].discard(); });
    }

    /**
     * Electrokinesis's Charge over the network ({@code ChargeStatePayload}): set, refused, filled and emptied with the
     * operator commands, each a sync the client must decode, and a disconnect fails the check.
     */
    private static void charge(ServerPlayer p, int t) {
        String name = p.getGameProfile().getName();
        at(t, "charge grant", () -> {
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " electrokinesis");
            EveryPowerDrill.command(p, "heroesevolved power level " + name + " 10");
        });
        at(t + 10, "charge set", () -> EveryPowerDrill.command(p, "heroesevolved charge set 40 " + name));
        at(t + 20, "charge refuse", () -> {
            if (com.jayptucker.heroesevolved.electro.ElectroService.syncedCharge(p) != 40)
                fail("a Charge of 40 never went out (last sent " + com.jayptucker.heroesevolved.electro.ElectroService.syncedCharge(p) + ")");
            EveryPowerDrill.command(p, "heroesevolved charge refuse " + name);
        });
        at(t + 30, "charge fill", () -> EveryPowerDrill.command(p, "heroesevolved charge fill " + name));
        at(t + 50, "charge clear", () -> {
            if (com.jayptucker.heroesevolved.electro.ElectroService.syncedCharge(p) != 100) fail("the full Charge never went out");
            EveryPowerDrill.command(p, "heroesevolved charge clear " + name);
        });
        at(t + 70, "charge done", () -> {
            // What the client was last told must be the server's Charge, emptied (a zombie's blow on the stage can add a
            // little back, so not necessarily 0).
            int sent = com.jayptucker.heroesevolved.electro.ElectroService.syncedCharge(p);
            int held = com.jayptucker.heroesevolved.electro.ElectroService.charge(p);
            if (sent != held || sent >= com.jayptucker.heroesevolved.electro.ElectroGeometry.MAX_CHARGE) fail("the emptied Charge never went out (sent " + sent + ", held " + held + ")");
            else line("MULTIPLAYER_CHECK charge sent 40, a refusal, 100 and " + sent + " to the client");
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
            // Quake's awakening seen already (as the breach step does for Vibe): its scene would end his talk.
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY)
                            .with(com.jayptucker.heroesevolved.ability.registry.ModAbilities.QUAKE_ID));
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " quake");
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
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " quake");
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
            if (!com.jayptucker.heroesevolved.telepathy.TelepathyFocus.start(p, 5)) fail("Read Mind found no zombie to read for Puppet");
        });
        at(t + 75, "puppet take", () -> {
            com.jayptucker.heroesevolved.telepathy.TelepathyFocus.stop(p);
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
            // Quake's awakening seen already, as the drain step does: its scene would hold the player.
            p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                    p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY)
                            .with(com.jayptucker.heroesevolved.ability.registry.ModAbilities.QUAKE_ID));
            EveryPowerDrill.command(p, "heroesevolved power replace " + name + " quake");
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
     * The story after the way back, over the network (-PcheckOnly=story; both runs): Claire's call comes in beats on a
     * real server and tears its breach open beside the player; through it, the Wither's fight with Claire caged over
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
        // The flare: its eruption film (the client photographs each shot), then its last hours (a storm, its heat building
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
        int after = flare + com.jayptucker.heroesevolved.flare.EruptionGeometry.LENGTH + 60;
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
        if (player != null && !player.hasDisconnected())
            player.connection.disconnect(Component.literal(DONE + " failures=" + failures));
        haltIn = 40;
    }
}
