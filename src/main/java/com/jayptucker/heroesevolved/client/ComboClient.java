package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.intro.VisionReach;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.combo.TrueBlueGeometry;
import com.jayptucker.heroesevolved.gui.HudGauges;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.ClientCombo;
import com.jayptucker.heroesevolved.network.ClientTrueBlue;
import com.jayptucker.heroesevolved.network.ComboPayload;
import com.jayptucker.heroesevolved.network.HandsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * The Combo key on the client: C holds out a hand, takes the one held out or lets go (True Blue, {@link ClientTrueBlue}), Shift + C switches
 * such moves on or off; the prompt under the crosshair; the wait's ring in the top-left row; and the two bodies held square to the beam. The
 * Space-Time vision's reaches take the key first ({@link VisionReach}), and what they reach for is outlined ({@code ForcedGlowMixin}). The
 * server decides everything; this only draws and asks.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ComboClient {
    /** The pale gold of an outline and of a prompt. */
    public static final int GLOW = 0xFFD27A;
    private static final int BLUE = 0x7FC4FF, BLUE_RING = 0xFF7FC4FF;
    private static final int RING_DIM = 0xFF8A7444, WHITE = 0xFFFFF8E6;

    private ComboClient() {}

    /** Whether {@code entity} is outlined for this player: what the vision has them reach for. */
    public static boolean outlined(Entity entity) { return VisionReach.glows(entity); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (!mc.isPaused()) { ClientCombo.tick(); ClientTrueBlue.tick(); stand(mc); }
        while (ModKeyMappings.COMBO.consumeClick()) {
            if (mc.screen != null) continue;
            if (Screen.hasShiftDown()) PacketDistributor.sendToServer(new ComboPayload(ComboPayload.TOGGLE));
            // The Space-Time vision's reaches (the sword, Ted) take the key first.
            else if (!VisionReach.press() && (hands(mc) || ClientTrueBlue.of(mc.player.getId()) != null)) PacketDistributor.sendToServer(new ComboPayload(ComboPayload.HANDS));
        }
    }

    /** Whether there is a hand to hold out or to take (True Blue). */
    private static boolean hands(Minecraft mc) {
        return ClientTrueBlue.hands().partner() >= 0 && mc.level.getEntity(ClientTrueBlue.hands().partner()) != null;
    }

    /**
     * The two who fire True Blue stand square to it whichever way they look, so their hands stay together. Set after the
     * bodies have had their own tick, from where each was drawn last; a head turns only as far as a neck does.
     */
    private static void stand(Minecraft mc) {
        for (ClientTrueBlue.Live live : ClientTrueBlue.live()) for (int id : new int[] {live.aurora(), live.sunborn()}) {
            if (!(mc.level.getEntity(id) instanceof Player p) || live.age(1) > live.spent()) continue;
            p.yBodyRot = TrueBlueGeometry.toward(p.yBodyRotO, live.stands(1), 24);
            p.yHeadRot = p.yBodyRot + Mth.clamp(Mth.wrapDegrees(p.yHeadRot - p.yBodyRot), -75, 75);
        }
    }

    /**
     * You stand your ground while the two of you fire: no walking, jumping or crouching (turning the head is fine). Done
     * on the input, not with a speed attribute, which would also zoom the field of view in.
     */
    @SubscribeEvent
    public static void hold(MovementInputUpdateEvent event) {
        var me = Minecraft.getInstance().player;
        if (me == null || ClientTrueBlue.of(me.getId()) == null) return;
        var input = event.getInput();
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.jumping = false;
        input.shiftKeyDown = false;
        walkIn(me);
    }

    /** True Blue: in to this player's place beside the other, and kept there as the two of them turn. Down is left to gravity. */
    private static void walkIn(net.minecraft.client.player.LocalPlayer me) {
        ClientTrueBlue.Live live = ClientTrueBlue.of(me.getId());
        if (live == null || live.age(1) >= live.spent()) return;
        float stands = live.stands(1);
        Vec3 middle = live.hands(1).subtract(TrueBlueGeometry.hands(Vec3.ZERO, stands));
        Vec3 gap = TrueBlueGeometry.spot(middle, stands, live.side(me.getId())).subtract(me.position()).multiply(1, 0, 1);
        double most = live.age(1) < TrueBlueGeometry.JOIN ? .16 : .4;
        if (gap.length() > most) gap = gap.normalize().scale(most);
        me.setDeltaMovement(gap.x, me.getDeltaMovement().y, gap.z);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCombo.clear();
        ClientTrueBlue.clear();
    }

    private static String seconds(int ticks) { return Integer.toString(Mth.ceil(ticks / 20F)); }

    /** The ring in the top-left row: how long a hand stays out (bright, shrinking), or the wait after True Blue (dim, filling), or nothing. */
    public static void gauges(List<HudGauges.Gauge> gauges) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientCombo.state().able()) return;
        String label = Component.translatable("combo.heroesevolved.gauge").getString();
        if (ClientTrueBlue.hands().kind() != HandsPayload.NEAR && ClientTrueBlue.left() > 0) {
            int left = ClientTrueBlue.left();
            gauges.add(HudGauges.Gauge.ring(left / (float) TrueBlue.OFFERED, BLUE_RING).middle(seconds(left), WHITE).label(label, BLUE_RING));
            return;
        }
        int left = ClientCombo.cooldownLeft();
        int total = Math.max(1, ClientCombo.state().cooldownTotal());
        if (left > 0) gauges.add(HudGauges.Gauge.ring(1 - left / (float) total, RING_DIM)
                .middle(left >= 1200 ? Mth.ceil(left / 1200F) + "m" : seconds(left) + "s").label(label));
    }

    /** The prompt under the crosshair: whose hand there is to take, or what the vision has you reach for. */
    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Hud {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "combo_prompt"), (gui, delta) -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.options.hideGui || mc.screen != null || mc.player == null || mc.level == null) return;
                Component key = ModKeyMappings.COMBO.getTranslatedKeyMessage();
                Component text = null;
                int colour = GLOW;
                ClientTrueBlue.Live live = ClientTrueBlue.of(mc.player.getId());
                if (live != null) {
                    // Only the way out of it, and only while there is one.
                    if (live.age(1) >= TrueBlueGeometry.JOIN && live.age(1) < live.spent()) { text = Component.translatable("combo.heroesevolved.true_blue.let_go", key); colour = BLUE; }
                } else {
                    text = VisionReach.prompt();
                    if (text == null && hands(mc)) {
                        HandsPayload hands = ClientTrueBlue.hands();
                        Component other = mc.level.getEntity(hands.partner()).getDisplayName();
                        String left = seconds(ClientTrueBlue.left());
                        text = switch (hands.kind()) {
                            case HandsPayload.MINE -> Component.translatable("combo.heroesevolved.true_blue.waiting", other, left, key);
                            case HandsPayload.THEIRS -> Component.translatable("combo.heroesevolved.true_blue.take", key, other, left);
                            default -> Component.translatable("combo.heroesevolved.true_blue.offer", key, other);
                        };
                        colour = BLUE;
                    }
                }
                if (text == null) return;
                gui.drawCenteredString(mc.font, text, gui.guiWidth() / 2, gui.guiHeight() / 2 + 12, colour);
            });
        }
    }
}
