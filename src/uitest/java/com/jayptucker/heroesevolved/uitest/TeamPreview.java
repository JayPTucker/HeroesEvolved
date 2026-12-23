package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.client.ClientTeam;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gui.screen.AdminScreen;
import com.jayptucker.heroesevolved.gui.screen.GuideScreen;
import com.jayptucker.heroesevolved.gui.screen.TeamScreen;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.team.HeroTeams;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Team page ({@code tools/team-preview.init.gradle}, flag {@code heroes.preview.team}): alone, then leading a team
 * of three with an invitation waiting, at two GUI scales; the Guide's Teams topic; and the admin console's Hero team
 * controls, clicked for real.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class TeamPreview {
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static FakePlayer friend(ServerPlayer p, String name) {
        return new FakePlayer(p.serverLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
    }

    private static void shot(String name) { pending = "team-" + name + ".png"; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.team")) return;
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
            mc.createWorldOpenFlows().createFreshLevel("Team-" + System.currentTimeMillis(),
                    new LevelSettings("Team preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        if (mc.screen != null)
            for (var child : mc.screen.children())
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
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, PowerIntroHistory.empty().with(ModAbilities.CRYOKINESIS_ID));
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.CRYOKINESIS_ID).unlock(ModAbilities.CRYOKINESIS_ID));
                PlayerProgressionService.setLevel(p, 6);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            });
            case 170 -> mc.setScreen(new TeamScreen(null));
            case 185 -> shot("1-alone");
            case 190 -> onServer(mc, p -> {
                // Two friends join (they are offline here, as players who logged off), and a third asks you.
                FakePlayer hiro = friend(p, "Hiro"), claire = friend(p, "Claire"), matt = friend(p, "Matt");
                HeroTeams.invite(p, hiro);
                HeroTeams.accept(hiro, p.getUUID());
                HeroTeams.invite(p, claire);
                HeroTeams.accept(claire, p.getUUID());
                HeroTeams.rename(p, "The Watch");
                HeroTeams.invite(matt, p);
                HeroTeams.sync(p);
                boolean ok = HeroTeams.teamOf(p.getServer(), p.getUUID()) != null
                        && HeroTeams.teamOf(p.getServer(), p.getUUID()).members().size() == 3 && HeroTeams.invitesTo(p).size() == 1;
                PreviewQuiet.report("TEAM_STAGE " + (ok ? "PASS" : "FAIL") + ": a team of three and one invitation");
            });
            case 200 -> mc.setScreen(new TeamScreen(null));
            case 215 -> {
                var state = ClientTeam.get();
                PreviewQuiet.report("TEAM_CLIENT " + (state.onTeam() && state.members().size() == 3 && state.incoming().size() == 1
                        && ClientTeam.leading() ? "PASS" : "FAIL") + ": the page knows the team, its leader and the invitation");
                shot("2-leading");
            }
            case 217 -> onServer(mc, p -> HeroTeams.friendlyFire(p, true));
            case 219 -> {
                PreviewQuiet.report("TEAM_PVP " + (ClientTeam.get().friendlyFire() ? "PASS" : "FAIL") + ": the page shows team PvP on");
                shot("2b-pvp-on");
            }
            case 220 -> { onServer(mc, p -> HeroTeams.friendlyFire(p, false)); mc.options.guiScale().set(3); mc.resizeDisplay(); }
            case 230 -> shot("3-compact");
            case 235 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.setScreen(new GuideScreen(null).topic("team")); }
            case 245 -> shot("4-guide");
            case 250 -> { AdminScreen.show(com.jayptucker.heroesevolved.admin.AdminLayout.Side.OLD, com.jayptucker.heroesevolved.admin.AdminLayout.Page.PLAYER); onServer(mc, AdminService::open); }
            case 265 -> shot("5-admin-player");
            case 268 -> { AdminScreen.showPart(com.jayptucker.heroesevolved.admin.AdminLayout.Side.OLD, com.jayptucker.heroesevolved.admin.AdminLayout.Part.JOURNAL); if (mc.screen instanceof AdminScreen s) s.onStateUpdated(); }
            case 275 -> { if (mc.screen instanceof AdminScreen s) s.mouseScrolled(s.width - 25, s.height / 2.0, 0, -100); }
            case 278 -> shot("6-admin-debug");
            case 282 -> click(mc, "Remove from team");
            case 295 -> {
                var server = mc.getSingleplayerServer();
                UUID me = mc.player.getUUID();
                server.execute(() -> PreviewQuiet.report("TEAM_ADMIN " + (HeroTeams.teamOf(server, me) == null ? "PASS" : "FAIL")
                        + ": the console's button took the player off the team"));
            }
            case 300 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    private static void click(Minecraft mc, String label) {
        if (mc.screen == null) { PreviewQuiet.report("TEAM_INPUT FAIL: screen closed for " + label); return; }
        var s = mc.screen;
        for (int attempt = 0; attempt < 40; attempt++) {
            for (var child : s.children()) if (child instanceof net.minecraft.client.gui.components.Button b
                    && b.getMessage().getString().equals(label) && b.active) {
                s.mouseClicked(b.getX() + b.getWidth() / 2.0, b.getY() + 10, 0);
                PreviewQuiet.report("TEAM_INPUT PASS: " + label); return;
            }
            s.mouseScrolled(s.width - 25, s.height / 2.0, 0, -1);
        }
        PreviewQuiet.report("TEAM_INPUT FAIL: missing button " + label);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        String name = pending; pending = null;
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(name));
            System.out.println("TEAM_PREVIEW " + name);
        } catch (Exception ex) { PreviewQuiet.report("TEAM_PREVIEW FAIL " + name + ": " + ex); }
    }
}
