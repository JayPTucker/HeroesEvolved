package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.meteor.Starfall;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * The meteors' packets over a real connection, which single-player never encodes (December 2026). Once the multiplayer
 * check ({@link MultiplayerCheckServer}) has staged its player, and before its power drill begins: a starfall is forced
 * on and off ({@code StarfallPayload}); a falling star comes down 30 blocks off (its body's synced size and rock, its
 * {@code MeteorPayload}, its landing's {@code MeteorBoomPayload}); a second is broken in the sky (a burst's boom); a great
 * one is dropped far off and called back (its payload carries its bar, marks and grips); and the player's body is glided
 * one step as a combo's path moves it ({@code GlidePayload}); and a distress call goes up and ends all clear (its
 * {@code DistressPayload}s, the last carrying how it ended). A codec that fails disconnects the client. This writes
 * its own report ({@link #REPORT}), which {@code tools/multiplayer-check.init.gradle} reads with the server's: a FAIL
 * line, or no report at all, fails the run.
 */
@EventBusSubscriber(modid = "heroesevolved")
public final class MultiplayerMeteorCheck {
    public static final String REPORT = "multiplayer-check-meteors.txt";
    /** The check stages its player at its tick 40 and starts its drill at 80: this runs between. */
    private static final int AFTER_STAGE = 42, FALL = 24;

    private static final List<String> LINES = new ArrayList<>();
    private static ServerPlayer player;
    private static int clock, failures;
    private static boolean done, bodied;
    private static Meteor falling, breaking, great;
    private static com.jayptucker.heroesevolved.radio.EmergencyBand.Call distress;

    private MultiplayerMeteorCheck() {}

    /** Off when the check runs one step only ({@code -PcheckOnly}). */
    private static boolean on() { return Boolean.getBoolean("heroes.check.server") && System.getProperty("heroes.check.only") == null; }

    @SubscribeEvent
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (!on() || player != null || !(event.getEntity() instanceof ServerPlayer joined)) return;
        player = joined;
        clock = 0;
    }

    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!on() || done || event.getEntity() != player || clock <= AFTER_STAGE) return;
        check(false, "the client stayed through the meteors' packets (it left at step tick " + (clock - AFTER_STAGE) + ")");
        finish();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!on() || done || player == null || player.hasDisconnected()) return;
        int t = clock++ - AFTER_STAGE;
        try {
            // A meteor has a body only over ground whose creatures tick, and the chunks round a player just staged take a
            // few ticks to: watch for one every tick rather than asking at a set one.
            if (t > 0 && !bodied) bodied = falling.body() != null || breaking.body() != null || great.body() != null;
            if (t == 0) start();
            else if (t == 4) glide();
            else if (t == 8) burst();
            else if (t == 12) callBack();
            else if (t == 14) distress();
            else if (t == 18) allClear();
            else if (t == FALL + 6) { landed(); finish(); }
        } catch (RuntimeException e) {
            check(false, "the meteor step at tick " + t + " ran (" + e + ")");
            e.printStackTrace();
            finish();
        }
    }

    private static Vec3 ground(ServerLevel level, double x, double z) {
        return new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z);
    }

    private static void start() {
        ServerLevel level = player.serverLevel();
        Starfall.force(level.getServer(), true);
        check(Starfall.active(level.getServer()), "a starfall forced on (its StarfallPayload sent)");
        falling = Meteors.drop(level, ground(level, player.getX(), player.getZ() + 30), false, FALL, 0, null);
        breaking = Meteors.drop(level, ground(level, player.getX() - 30, player.getZ()), false, 400, Math.PI, null);
        Meteors.fallen(breaking, 0.6F);
        // Far enough off that nothing of it reaches the stage, and called back long before it could land.
        great = Meteors.greatAt(level, ground(level, player.getX() + 90, player.getZ() - 90), 1200);
        line("MULTIPLAYER_CHECK meteors dropped near " + player.blockPosition().toShortString());
    }

    private static void glide() {
        Vec3 at = player.position();
        PowerCombos.glide(player, at, at.add(0, 0.25, 0));
        PowerCombos.still(player);
        check(!player.hasDisconnected(), "a combo's glide step reached the client (GlidePayload)");
    }

    private static void burst() {
        String broken = Meteors.breakNearest(player.serverLevel(), breaking.sky());
        check(broken != null && Meteors.get(breaking.id()) == null, "a falling star broken in the sky: " + broken);
    }

    private static void callBack() {
        Meteors.cancel(great);
        Starfall.force(player.getServer(), false);
        check(Meteors.get(great.id()) == null && !Starfall.active(player.getServer()), "the great one called back and the starfall stopped");
    }

    /** A village's call for help, 40 blocks off: the client carries a radio, so it is sent the live flare. */
    private static void distress() {
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simpleradio", "walkie_talkie"));
        player.getInventory().add(new net.minecraft.world.item.ItemStack(item));
        distress = com.jayptucker.heroesevolved.radio.EmergencyBand.call(player.serverLevel(), player.blockPosition().offset(40, 0, 0),
                com.jayptucker.heroesevolved.radio.EmergencyBand.Trouble.OTHER, net.minecraft.network.chat.Component.literal("Check call"), 600);
        check(!player.hasDisconnected(), "a distress call's live flare reached the client (DistressPayload)");
    }

    /** It ends all clear: the last flare carries the outcome. */
    private static void allClear() {
        com.jayptucker.heroesevolved.radio.EmergencyBand.settle(player.serverLevel(), distress.at(),
                com.jayptucker.heroesevolved.village.VillageMemory.Outcome.SAVED);
        com.jayptucker.heroesevolved.radio.EmergencyBand.end(distress);
        check(distress.outcome() == 1 && !player.hasDisconnected(), "the call ended all clear (its last DistressPayload sent)");
    }

    private static void landed() {
        check(bodied, "a meteor had a body in the world (its synced size and rock sent)");
        check(Meteors.get(falling.id()) == null, "the falling star landed (its MeteorBoomPayload sent)");
        check(!player.hasDisconnected(), "the client is still connected after every meteor packet");
    }

    private static void check(boolean ok, String what) {
        if (!ok) failures++;
        line("MULTIPLAYER_CHECK meteors " + (ok ? "PASS " : "FAIL ") + what);
    }

    private static void line(String text) {
        System.out.println(text);
        LINES.add(text);
    }

    private static void finish() {
        if (done) return;
        done = true;
        line("MULTIPLAYER_CHECK meteors finished with " + failures + " failure(s)");
        try {
            Files.write(player.getServer().getServerDirectory().resolve(REPORT), List.copyOf(LINES));
        } catch (IOException e) {
            System.out.println("MULTIPLAYER_CHECK could not write the meteors' report: " + e);
        }
    }
}
