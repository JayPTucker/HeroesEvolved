package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Each client's half of {@link CrowdCheck}: does as it is told, and says what it sees. */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CrowdCheckClient {
    private CrowdCheckClient() {}

    private interface Later { void run(Minecraft mc); }
    private record Order(int at, Later what) {}
    private static final List<Order> ORDERS = new ArrayList<>();
    private static final Set<String> SAID = new LinkedHashSet<>();
    private static int age, walk, strike;
    private static float yaw;
    private static boolean run;
    private static String photograph;
    private static int frames, fpsLeast = Integer.MAX_VALUE;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.multiplayer") && "crowd".equals(System.getProperty("heroes.check.only", "")); }

    @SubscribeEvent public static void order(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!on() || !text.startsWith(CrowdCheck.ORDER)) return;
        event.setCanceled(true);
        String[] w = text.substring(CrowdCheck.ORDER.length()).split(" ");
        System.out.println("CROWD order " + String.join(" ", w));
        switch (w[0]) {
            case "run" -> run = w[1].equals("1");
            case "walk" -> { yaw = Float.parseFloat(w[1]); walk = Integer.parseInt(w[2]); }
            case "strike" -> strike = Integer.parseInt(w[1]);
            case "shot" -> {
                int look = w.length > 3 ? Integer.parseInt(w[3]) : -1, when = age + Integer.parseInt(w[2]);
                ORDERS.add(new Order(when - 1, mc -> { Entity e = look < 0 ? null : mc.level.getEntity(look); if (e != null && !run) face(mc, e.getBoundingBox().getCenter()); }));
                ORDERS.add(new Order(when, mc -> photograph = "crowd-" + w[1] + ".png"));
            }
            case "saw" -> ORDERS.add(new Order(age + Integer.parseInt(w[2]), mc -> {
                int n = playing(Piece.valueOf(w[1]));
                PreviewQuiet.check("MULTIPLAYER_CHECK crowd", n >= Integer.parseInt(w[3]), w[1] + " is drawn here " + n + " times (" + w[3] + " sent)");
            }));
            case "bodies" -> ORDERS.add(new Order(age + 1, mc -> {
                int n = 0;
                for (Entity e : mc.level.entitiesForRendering()) if (e instanceof SylarEntity && !e.isInvisible()) n++;
                PreviewQuiet.check("MULTIPLAYER_CHECK crowd", n == Integer.parseInt(w[1]), n + " of him stand here (" + w[1] + " on the server)");
            }));
            case "lines" -> ORDERS.add(new Order(age + 1, mc -> PreviewQuiet.report("MULTIPLAYER_CHECK crowd lines read here: " + SAID)));
            case "powerless" -> ORDERS.add(new Order(age + Integer.parseInt(w[1]), mc -> photograph = "crowd-powerless.png"));
            case "died" -> ORDERS.add(new Order(age + 30, mc -> {
                PreviewQuiet.report("MULTIPLAYER_CHECK crowd after dying: screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()) + ", alive " + mc.player.isAlive());
                photograph = "crowd-died.png";
                if (mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen) ORDERS.add(new Order(age + 40, m -> { run = false; m.player.respawn(); }));
            }));
            default -> PreviewQuiet.report("MULTIPLAYER_CHECK crowd FAIL no such order: " + text);
        }
    }

    /** Every tick, from {@code uitest/MultiplayerCheckClient}: the photograph to take, or null. */
    public static String tick(Minecraft mc) {
        if (!on() || mc.player == null || mc.level == null) return null;
        age++;
        mc.options.pauseOnLostFocus = false;
        String words = DialogueScreen.showing();
        if (words != null && !words.isBlank() && (DialogueScreen.open() || DialogueScreen.passingUp())) SAID.add(words);
        for (Order o : List.copyOf(ORDERS)) if (o.at() <= age) { ORDERS.remove(o); o.what().run(mc); }
        boolean go = run || walk > 0 || strike > 0;
        if (mc.screen == null) {
            LivingEntity foe = foe(mc);
            if (walk > 0) { walk--; turn(mc, yaw, 0); }
            else if ((run || strike > 0) && foe != null) {
                // Round him, and in at him every few seconds.
                Vec3 to = foe.getBoundingBox().getCenter().subtract(mc.player.getEyePosition());
                float at = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
                boolean in = strike > 0 || (age + mc.player.getId() * 37) % 120 < 45;
                turn(mc, in ? at : at + (mc.player.getId() % 2 == 0 ? 80 : -80), in ? (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())) : 0);
                if (in && foe.getBoundingBox().distanceToSqr(mc.player.getEyePosition()) < 9 && mc.player.getAttackStrengthScale(0) >= 1) { mc.gameMode.attack(mc.player, foe); mc.player.swing(InteractionHand.MAIN_HAND); }
            }
        }
        if (strike > 0) strike--;
        mc.options.keyUp.setDown(go && mc.screen == null);
        mc.options.keySprint.setDown(run && mc.screen == null);
        mc.options.keyJump.setDown(run && mc.player.horizontalCollision && age % 4 == 0);
        if (run) { frames++; if (frames > 60) fpsLeast = Math.min(fpsLeast, mc.getFps()); }
        if (age % 400 == 0 && run) System.out.println("CROWD " + mc.getFps() + " frames a second, " + fpsLeast + " at least");
        String out = photograph;
        photograph = null;
        return out;
    }
    public static void verdict() { PreviewQuiet.report("MULTIPLAYER_CHECK crowd frames a second at least " + fpsLeast); }

    private static LivingEntity foe(Minecraft mc) {
        LivingEntity near = null;
        for (Entity e : mc.level.entitiesForRendering())
            if (e instanceof LivingEntity l && !(e instanceof Player) && l.isAlive() && (e instanceof SylarEntity || e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon || e instanceof Riftwing)
                    && (near == null || l.distanceToSqr(mc.player) < near.distanceToSqr(mc.player))) near = l;
        return near;
    }
    private static void face(Minecraft mc, Vec3 at) {
        Vec3 to = at.subtract(mc.player.getEyePosition());
        turn(mc, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())));
    }
    private static void turn(Minecraft mc, float yaw, float pitch) { mc.player.setYRot(yaw); mc.player.setYHeadRot(yaw); mc.player.setXRot(pitch); }

    private static int playing(Piece piece) {
        try {
            Field f = SetPieceClient.class.getDeclaredField("ACTIVE");
            f.setAccessible(true);
            return (int) ((List<?>) f.get(null)).stream().filter(a -> ((SetPieceClient.Active) a).piece() == piece).count();
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
}
