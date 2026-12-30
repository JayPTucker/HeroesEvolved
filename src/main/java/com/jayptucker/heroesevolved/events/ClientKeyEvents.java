package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.TelepathyClient;
import com.jayptucker.heroesevolved.client.sound.FlightBoostWindSound;
import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.ActionInputPayload;
import com.jayptucker.heroesevolved.network.AdminActionPayload;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.network.FlightForwardInputPayload;
import com.jayptucker.heroesevolved.network.FlightSpeedInputPayload;
import com.jayptucker.heroesevolved.network.SpeedStrideInputPayload;
import com.jayptucker.heroesevolved.speed.SpeedMovement;
import net.neoforged.neoforge.client.event.InputEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(
        modid = HeroesEvolved.MOD_ID,
        value = Dist.CLIENT
)
public final class ClientKeyEvents {
    private static final boolean[] ABILITY_WAS_DOWN = new boolean[ModKeyMappings.ABILITY_KEYS.length];
    private static boolean superWasDown;
    // Held longer than this, the memory key opens Mimicry's memory wheel; a shorter tap steps to the next memory.
    private static final long WHEEL_HOLD_TICKS = 4L;
    private static boolean flightForwardWasDown;
    private static boolean jumpWasDown;
    private static double speedScrollRemainder;
    private static boolean strideScrollWasActive;
    private static int forwardInputResendTicks;
    private static long lastJumpPressGameTime = Long.MIN_VALUE;
    /** Ticks left that this client holds itself up after asking for Flight mid-jump, waiting for the server's answer. */
    private static int takeoffHeldTicks;

    // Minecraft's normal double-tap window is short enough to feel natural
    // without accidentally enabling Flight during ordinary jumping.
    private static final long FLIGHT_DOUBLE_TAP_WINDOW_TICKS = 7L;

    private ClientKeyEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        com.jayptucker.heroesevolved.network.ClientSuper.tick();
        Minecraft minecraft = Minecraft.getInstance();

        while (ModKeyMappings.OPEN_POWERS.consumeClick()) {
            // The hero menu is there once the gift has woken; before that, Activating Evolution is the guide.
            if (minecraft.player != null && minecraft.screen == null && com.jayptucker.heroesevolved.gui.screen.HeroScreen.awakened()) {
                minecraft.setScreen(new PowersScreen());
            }
        }

        while (ModKeyMappings.OPEN_JOURNAL.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null) {
                com.jayptucker.heroesevolved.gui.screen.JournalScreen.open(null);
            }
        }

        while (ModKeyMappings.TOTALITY.consumeClick()) {
            // Only in the armour; the server says what is missing.
            if (minecraft.player != null && minecraft.screen == null && com.jayptucker.heroesevolved.helix.EclipseArmour.wearing(minecraft.player))
                PacketDistributor.sendToServer(com.jayptucker.heroesevolved.network.TotalityPayload.INSTANCE);
        }

        while (ModKeyMappings.RELIC.consumeClick()) {
            // Only with one in a hand or on; the server says why it won't.
            if (minecraft.player != null && minecraft.screen == null && !com.jayptucker.heroesevolved.relic.RelicMoves.at(minecraft.player, move -> false).isEmpty())
                PacketDistributor.sendToServer(com.jayptucker.heroesevolved.network.RelicMovePayload.INSTANCE);
        }

        while (ModKeyMappings.OPEN_ADMIN.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null
                    && minecraft.player.hasPermissions(2)) {
                // The server answers with fresh state and opens the menu.
                PacketDistributor.sendToServer(AdminActionPayload.of(
                        AdminActionPayload.Action.OPEN,
                        minecraft.player.getUUID()
                ));
            }
        }

        if (minecraft.player == null || minecraft.screen != null) {
            speedScrollRemainder = 0;
            if (minecraft.player != null) {
                releaseHeldAbilities();
            }
            syncFlightForwardInput(false);
            FlightBoostWindSound.update(false);
            jumpWasDown = false;
            return;
        }

        handleFlightDoubleTap(minecraft);
        holdTakeoff(minecraft);

        // Forward flight uses the wheel-selected speed. Sprint/Ctrl is not a boost input.
        boolean movingForward = hasAwakenedFlight()
                && ClientFlightVisualState.isFlightEnabled(com.jayptucker.heroesevolved.client.TelepathyClient.bodyId())
                && minecraft.options.keyUp.isDown();
        syncFlightForwardInput(movingForward);
        FlightBoostWindSound.update(movingForward
                && ClientFlightVisualState.isFlightActive(com.jayptucker.heroesevolved.client.TelepathyClient.bodyId()));
        if (strideScrollWasActive && !canScrollStride(minecraft)) speedScrollRemainder = 0;

        boolean allowOverexertion =
                minecraft.options.keyShift.isDown();

        for (int index = 0; index < ABILITY_WAS_DOWN.length; index++) {
            ABILITY_WAS_DOWN[index] = sendAbilityRequestIfPressed(
                    ModKeyMappings.ABILITY_KEYS[index],
                    index + 1,
                    allowOverexertion,
                    ABILITY_WAS_DOWN[index]
            );
        }

        // The Super key casts the class's Ultimate; the server checks the meter.
        superWasDown = sendAbilityRequestIfPressed(ModKeyMappings.SUPER, com.jayptucker.heroesevolved.skills.Loadout.SUPER,
                false, superWasDown);

        handleMemoryKey(minecraft);
    }

    private static long memoryDownSince = -1;
    private static boolean remembering;

    /**
     * Empathic Mimicry's memory wheel: held, it opens the wheel of whoever they remember; tapped, it goes between them and whoever they were
     * last. Anybody with a power lent them taps it to go between that and their own.
     */
    private static void handleMemoryKey(Minecraft minecraft) {
        boolean down = ModKeyMappings.MEMORY_WHEEL.isDown();
        boolean mimic = com.jayptucker.heroesevolved.gui.screen.MemoryWheelScreen.isMimic();
        if (!mimic && com.jayptucker.heroesevolved.network.ClientMimicMemory.get().lent().isEmpty()) { memoryDownSince = -1; return; }
        // I Remember You was pressed: everybody they ever met is on the wheel, so here it is. Esc puts it away, and holding the key brings it back.
        boolean remembers = com.jayptucker.heroesevolved.network.ClientMimicMemory.get().others().stream().anyMatch(com.jayptucker.heroesevolved.network.MimicMemoryPayload.Other::recall);
        if (remembers && !remembering && minecraft.screen == null) minecraft.setScreen(new com.jayptucker.heroesevolved.gui.screen.MemoryWheelScreen());
        remembering = remembers;
        long now = minecraft.level.getGameTime();
        if (down && memoryDownSince < 0) {
            memoryDownSince = now;
        } else if (down && mimic && now - memoryDownSince >= WHEEL_HOLD_TICKS) {
            memoryDownSince = -1;
            minecraft.setScreen(new com.jayptucker.heroesevolved.gui.screen.MemoryWheelScreen());
        } else if (!down && memoryDownSince >= 0) {
            memoryDownSince = -1;
            com.jayptucker.heroesevolved.gui.screen.MemoryWheelScreen.swap();
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.isPaused()) {
            speedScrollRemainder = 0;
            return;
        }
        boolean flight = hasAwakenedFlight()
                && ClientFlightVisualState.isFlightEnabled(TelepathyClient.bodyId())
                && !ClientFlightVisualState.isCycloneActive(mc.player.getId())
                && !mc.player.onGround() && mc.player.isAlive() && !mc.player.isSpectator();
        boolean stride = !flight && canScrollStride(mc);
        if (stride != strideScrollWasActive || (!flight && !stride)) speedScrollRemainder = 0;
        strideScrollWasActive = stride;
        if (!flight && !stride) return;

        double delta = event.getScrollDeltaY();
        if (!Double.isFinite(delta) || delta == 0) return;
        event.setCanceled(true);
        if (Math.signum(delta) != Math.signum(speedScrollRemainder)) speedScrollRemainder = 0;
        speedScrollRemainder += delta;
        int direction = delta > 0 ? 1 : -1;
        int notches = Math.min(4, (int) Math.abs(speedScrollRemainder));
        for (int i = 0; i < notches; i++) {
            if (stride) PacketDistributor.sendToServer(new SpeedStrideInputPayload(direction));
            else PacketDistributor.sendToServer(new FlightSpeedInputPayload(direction));
        }
        speedScrollRemainder = Math.copySign(Math.abs(speedScrollRemainder) % 1, delta);
    }

    private static boolean canScrollStride(Minecraft mc) {
        if (TelepathyClient.role() == 2)
            return mc.level.getEntity(TelepathyClient.bodyId()) instanceof Player runner
                    && SpeedMovement.canAdjustSpeed(runner);
        return !TelepathyClient.immobilized() && SpeedMovement.canAdjustSpeed(mc.player);
    }

    /**
     * Opening a screen hides key releases from us, so end any held
     * (channelled) ability now instead of leaving it running.
     */
    private static void releaseHeldAbilities() {
        for (int index = 0; index < ABILITY_WAS_DOWN.length; index++) {
            if (ABILITY_WAS_DOWN[index]) {
                PacketDistributor.sendToServer(
                        new ActionInputPayload(index + 1, "", false, false)
                );
            }
            ABILITY_WAS_DOWN[index] = false;
        }
        if (superWasDown) PacketDistributor.sendToServer(new ActionInputPayload(com.jayptucker.heroesevolved.skills.Loadout.SUPER, "", false, false));
        superWasDown = false;
    }

    private static void handleFlightDoubleTap(Minecraft minecraft) {
        boolean jumpIsDown = minecraft.options.keyJump.isDown();

        if (jumpIsDown && !jumpWasDown && hasNativeFlight()) {
            long gameTime = minecraft.level.getGameTime();

            if (lastJumpPressGameTime != Long.MIN_VALUE
                    && gameTime - lastJumpPressGameTime
                    <= FLIGHT_DOUBLE_TAP_WINDOW_TICKS) {
                // Always Flight's own toggle, whatever is on key 1.
                PacketDistributor.sendToServer(new ActionInputPayload(
                        0, Loadout.BASE + AbilitySlot.PRIMARY.name(), true,
                        minecraft.options.keyShift.isDown()
                ));
                // And up again: a double tap is a tap, however long Jump is held after it (held, the key climbs).
                PacketDistributor.sendToServer(new ActionInputPayload(0, Loadout.BASE + AbilitySlot.PRIMARY.name(), false, false));

                predictTakeoff(minecraft);

                // A completed double tap cannot combine with the next jump.
                lastJumpPressGameTime = Long.MIN_VALUE;
            } else {
                lastJumpPressGameTime = gameTime;
            }
        }

        jumpWasDown = jumpIsDown;
    }

    /**
     * Holds the player up at once when they ask for Flight mid-jump, as the server will. The answer is a round trip
     * away, and a player who has landed by then ends the flight it starts (touching down ends a flight once airborne):
     * over a slow connection, such as a hosted world reached through a relay, the double tap never took off (Trello,
     * December 2026). If the server hasn't started Flight within twice the connection's delay and half a second, the
     * player is let go: never past three seconds, inside the 80 ticks a server lets a player float unpermitted before it
     * kicks them for flying.
     */
    private static void predictTakeoff(Minecraft minecraft) {
        var player = minecraft.player;
        if (player == null || player.onGround() || player.getAbilities().flying
                || ClientFlightVisualState.isFlightEnabled(player.getId())
                // Nobody takes off in Sylar's death (thrown back by the burst, they hung in the air).
                || com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing() || com.jayptucker.heroesevolved.client.hole.PlungeFilm.playing()) return;
        player.getAbilities().flying = true;
        var motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x, Math.max(0, motion.y), motion.z);
        var info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(player.getUUID());
        int latency = info == null ? 0 : Math.max(0, info.getLatency());
        takeoffHeldTicks = 10 + Math.min(50, 2 * latency / 50);
    }

    private static void holdTakeoff(Minecraft minecraft) {
        var player = minecraft.player;
        if (takeoffHeldTicks <= 0 || player == null) return;
        if (ClientFlightVisualState.isFlightEnabled(player.getId())) {
            takeoffHeldTicks = 0;
        } else if (--takeoffHeldTicks == 0 && !player.mayFly()) {
            // The server refused (no stamina, a dampener, ...): fall as before.
            player.getAbilities().flying = false;
        }
    }

    private static boolean hasAwakenedFlight() {
        if (hasNativeFlight()) return true;
        var player = Minecraft.getInstance().player;
        // The server grants this flag only after a borrowed Flight (an empath's Echo) begins.
        return player != null && ClientFlightVisualState.isFlightEnabled(player.getId())
                && ClientPowerState.holds(com.jayptucker.heroesevolved.ability.PowerResources.Resource.FLIGHT);
    }

    private static boolean hasNativeFlight() {
        return ClientPowerState.getSnapshot().abilities().stream().anyMatch(
                ability -> ability.unlocked()
                        && ability.abilityId().equals(ModAbilities.FLIGHT_ID)
        );
    }

    private static boolean sendAbilityRequestIfPressed(
            net.minecraft.client.KeyMapping keyMapping,
            int key,
            boolean allowOverexertion,
            boolean wasDown
    ) {
        boolean isDown = keyMapping.isDown();

        // Key-repeat events must not activate a toggle more than once.
        // A request is sent only when the key changes from up to down.
        if (isDown && !wasDown) {
            com.jayptucker.heroesevolved.client.ClientBeats.blow();
            PacketDistributor.sendToServer(
                    new ActionInputPayload(key, "", true, allowOverexertion)
            );
        } else if (!isDown && wasDown) {
            // Held abilities end when the key is let go.
            // Everything else simply ignores the release.
            PacketDistributor.sendToServer(
                    new ActionInputPayload(key, "", false, false)
            );
        }

        return isDown;
    }

    private static void syncFlightForwardInput(boolean movingForward) {
        boolean stateChanged = flightForwardWasDown != movingForward;
        boolean shouldResend = movingForward
                && ++forwardInputResendTicks >= 5;

        if (!stateChanged && !shouldResend) {
            return;
        }

        flightForwardWasDown = movingForward;
        forwardInputResendTicks = 0;
        PacketDistributor.sendToServer(
                new FlightForwardInputPayload(movingForward)
        );
    }
}
