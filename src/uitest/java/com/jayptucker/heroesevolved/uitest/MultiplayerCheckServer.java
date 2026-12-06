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
        int t = 40;
        at(t, "stage the player", () -> stage(p));
        t += 40;
        t = EveryPowerDrill.schedule(p, t, FOES, MultiplayerCheckServer::at, (power, slot, what, result) -> {
            fired++;
            line("MULTIPLAYER_CHECK " + what + " -> " + result);
        }, MultiplayerCheckServer::fail);
        at(t, "eclipse start", () -> EveryPowerDrill.command(p, "heroesevolved eclipse start"));
        t += 100;
        at(t, "eclipse stop", () -> EveryPowerDrill.command(p, "heroesevolved eclipse stop"));
        // Back on the stage before the checks that need the zombies close: a power in the drill can carry the player
        // far off (Space-Time's left it about 127 blocks away), and the dialogue's speaker and Puppet's zombies stayed put.
        at(t + 20, "back on the stage", () -> stage(p));
        // A conversation in the dialogue box: its pages go out and the client's button presses come back.
        int[] chose = {-1};
        at(t + 60, "dialogue", () -> {
            Mob speaker = FOES.isEmpty() ? null : FOES.get(0);
            if (speaker == null) { fail("nobody to talk with"); return; }
            speaker.setInvulnerable(true); // a zombie at noon burns, and a talk ends when its speaker dies
            Dialogue.Script script = new Dialogue.Script()
                    .say("A line typed out across the network, with a portrait and a name.")
                    .ask("Which reply comes back?", null,
                            Dialogue.option("The first one.", b -> b.say("Heard: the first one.").then(() -> chose[0] = 0)),
                            Dialogue.option("The second one.", b -> b.say("Heard: the second one.").then(() -> chose[0] = 1)));
            Dialogue.start(p, speaker, Component.literal("Check"), 100, script,
                    () -> line("MULTIPLAYER_CHECK dialogue over, reply " + chose[0] + " (speaker removed=" + speaker.isRemoved()
                            + " alive=" + speaker.isAlive() + " distance=" + String.format("%.1f", Math.sqrt(p.distanceToSqr(speaker)))
                            + " vehicle=" + p.getVehicle() + " pose=" + p.getForcedPose() + " sleeping=" + p.isSleeping() + ")"));
        });
        at(t + 420, "dialogue answered", () -> {
            if (chose[0] < 0) fail("the dialogue box's replies never came back over the network");
        });
        at(t + 460, "settle", () -> line("MULTIPLAYER_CHECK " + fired + " actions fired"));
        puppet(p, t + 480);
        fists(p, t + 680);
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
