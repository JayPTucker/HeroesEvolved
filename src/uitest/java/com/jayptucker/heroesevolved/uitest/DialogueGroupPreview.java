package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * A conversation in the dialogue box with three players in it (this one and two stand-ins): the box as its leader sees
 * it (a line, then a question, with the names to hand the lead to), as someone else sees it once the lead is handed
 * over (who leads, the replies greyed out), the notice when one of the others leaves, and the chat line once the
 * leader walks out and it ends for everyone. Run with
 * {@code ./gradlew runClient --init-script tools/dialogue-group-preview.init.gradle}; shots land in
 * {@code build/dialogue-group-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class DialogueGroupPreview {
    private static final int PHOTOS = 6;
    private static final Vec3 SPOT = new Vec3(600.5, -60, 0.5);
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static FakePlayer sam, riley;
    private static StoryActorEntity guy;
    private static final List<String> FAILS = new java.util.ArrayList<>();

    private static boolean on() { return Boolean.getBoolean("heroes.preview.dialoguegroup"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { fail("step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void fail(String why) {
        FAILS.add(why);
        PreviewQuiet.report("DIALOGUE_GROUP_PREVIEW FAIL " + why);
    }

    private static void check(boolean ok, String what) {
        System.out.println("DIALOGUE_GROUP_PREVIEW " + (ok ? "ok " : "FAIL ") + what);
        if (!ok) fail(what);
    }

    private static void shot(String name) { pending = "dialogue-" + name + ".png"; }

    private static FakePlayer stand(ServerLevel level, String name, Vec3 at) {
        FakePlayer p = new FakePlayer(level, new GameProfile(UUID.nameUUIDFromBytes(("preview-" + name).getBytes()), name));
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        level.addNewPlayer(p);
        return p;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("DialogueGroup-" + System.currentTimeMillis(),
                    new LevelSettings("Dialogue group preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                level.setChunkForced((int) SPOT.x >> 4, (int) SPOT.z >> 4, true);
                p.teleportTo(level, SPOT.x, SPOT.y, SPOT.z, 0, 0);
            });
            return;
        }
        if (age < 160) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 160);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            case 0 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                guy = StoryActorEntity.spawn(level, Role.GUYNORMAN, SPOT.add(0, 0, 3.2), 180, "dialogue-preview");
                guy.pose(StoryActorEntity.Pose.TALK);
                guy.face(p.getEyePosition());
                sam = stand(level, "Sam", SPOT.add(-1, 0, 0));
                riley = stand(level, "Riley", SPOT.add(1, 0, 0));
                Dialogue.Script s = new Dialogue.Script()
                        .say("Well, look who it is! All three of you! I thought that was you.")
                        .ask("So how've you been? Doing all right?", null,
                                Dialogue.option("Doing great, actually.", b -> b.say("Good! Somebody around here ought to be.")),
                                Dialogue.option("It's been a strange day.", b -> b.say("Tell me about it.")),
                                Dialogue.option("I'm not sure yet.", b -> b.say("Well, hey. It'll keep till tomorrow.")))
                        .say("Anyway, I'm on milk duty.");
                Dialogue.group(p, List.of(p, sam, riley), guy, Component.literal(Role.GUYNORMAN.display).withStyle(Role.GUYNORMAN.color), 82, s, null)
                        .again(() -> true);
            });
            case 100 -> {
                check(DialogueScreen.open() && DialogueScreen.leads(), "the box is up and this player leads");
                shot("1-leader-line");
            }
            case 104 -> server(mc, Dialogue::advance);
            case 190 -> {
                check(DialogueScreen.typed(), "the question is typed out");
                shot("2-leader-question");
            }
            case 194 -> check(DialogueScreen.handOverFirst(), "a name to hand the lead to");
            case 206 -> {
                check(DialogueScreen.open() && !DialogueScreen.leads(), "after handing it over, this player no longer leads");
                shot("3-follower-question");
            }
            case 210 -> server(mc, p -> {
                Dialogue.Talk talk = Dialogue.of(p);
                check(talk != null && talk.player != p && !Dialogue.choose(p, 0), "the server took the hand-over, and refuses this player's pick");
                if (talk == null) return;
                ServerPlayer other = talk.player == sam ? riley : sam;
                Dialogue.quit(other);
                check(Dialogue.of(p) == talk && !talk.over(), "someone else leaving leaves it going");
            });
            case 222 -> shot("4-follower-notice");
            case 240 -> server(mc, p -> {
                Dialogue.Talk talk = Dialogue.of(p);
                if (talk == null) { fail("no conversation to end"); return; }
                Dialogue.quit(talk.player);
                check(talk.over() && talk.abandoned() && Dialogue.of(p) == null, "the leader leaving ends it for everyone");
            });
            // The chat line is the point of this shot: the HUD on (PreviewQuiet starts with F1 pressed), off again after.
            case 246 -> mc.options.hideGui = false;
            case 256 -> mc.options.hideGui = true;
            case 252 -> {
                check(!DialogueScreen.open(), "the box shut on this client");
                shot("5-ended-chat");
            }
            // The leader's own box again, a moment after the start, for a second look at a line being typed.
            case 260 -> server(mc, p -> {
                Dialogue.Script s = new Dialogue.Script().say("Back again? Good. Where were we... oh, right. The groceries.");
                FakePlayer a = sam.isRemoved() ? stand(p.serverLevel(), "Sam", SPOT.add(-1, 0, 0)) : sam;
                Dialogue.group(p, List.of(p, a, riley), guy, Component.literal(Role.GUYNORMAN.display).withStyle(Role.GUYNORMAN.color), 82, s, null);
            });
            case 290 -> shot("6-leader-typing");
            case 300 -> {
                System.out.println("DIALOGUE_GROUP_PREVIEW_RESULT " + (photos >= PHOTOS && FAILS.isEmpty() ? "PASS" : "FAIL") + ": " + photos + " photos, " + FAILS);
                if (photos < PHOTOS) fail("only " + photos + " photos");
                server(mc, p -> {
                    for (FakePlayer f : new FakePlayer[] {sam, riley})
                        if (f != null && !f.isRemoved()) f.serverLevel().removePlayerImmediately(f, Entity.RemovalReason.DISCARDED);
                });
            }
            case 304 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("DIALOGUE_GROUP_CAPTURE " + pending);
        } catch (Exception ex) { fail("capture " + pending + ": " + ex); }
        pending = null;
    }
}
