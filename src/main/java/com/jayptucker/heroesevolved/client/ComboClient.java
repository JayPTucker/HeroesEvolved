package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.combo.TrueBlueGeometry;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.effects.CameraClearance;
import com.jayptucker.heroesevolved.gui.HudGauges;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.ClientCombo;
import com.jayptucker.heroesevolved.network.ClientTrueBlue;
import com.jayptucker.heroesevolved.network.ComboPayload;
import com.jayptucker.heroesevolved.network.HandsPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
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
 * Combos on the client: which foes glow (a gold outline, drawn through {@code ForcedGlowMixin}, and the glints and window
 * ring {@code ComboArt} draws), which one the key would take (the glowing foe nearest the crosshair, in sight), the key
 * itself (C presses, Shift + C switches combos on or off), the prompt under the crosshair, the cooldown ring in the
 * top-left row, and the camera that pulls back to frame both players and the foe while your combo plays. True Blue's
 * hands go through the same key and prompt when there is no foe for it ({@link ClientTrueBlue}). The server decides
 * everything; this only draws and asks.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ComboClient {
    /** The pale gold of the glow (one signal for every pair, so players learn it once). */
    public static final int GLOW = 0xFFD27A;
    private static final int BLUE = 0x7FC4FF, BLUE_RING = 0xFF7FC4FF;
    private static final int RING = 0xFFFFD27A, RING_DIM = 0xFF8A7444, WHITE = 0xFFFFF8E6;
    /** How far off the crosshair a foe can be and still be the one the key takes, in degrees. */
    private static final double AIM_CONE = 14;

    private static LivingEntity aimed;
    private static ClientCombo.Window joinable, mine;
    private static CameraType before;
    private static TempestCamera.Shot shot;
    private static long shotUntil = -1000;

    private ComboClient() {}

    /** Whether the local player can start or join a combo right now (Level 3, switched on, off cooldown, not in one). */
    public static boolean armed() {
        Minecraft mc = Minecraft.getInstance();
        var state = ClientCombo.state();
        return mc.player != null && state.able() && state.enabled() && mc.player.isAlive() && !mc.player.isSpectator()
                && ClientCombo.cooldownLeft() <= 0 && ClientCombo.runTarget() < 0;
    }

    /** A partner near {@code foe} (within the combo's reach of it), or null. */
    public static Player partnerNear(Entity foe) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        for (int id : ClientCombo.state().partners()) {
            if (mc.level.getEntity(id) instanceof Player p && p.isAlive() && near(p, foe)) return p;
        }
        return null;
    }

    /** Within the combo's reach of {@code b}'s body (its nearest part: the Ender Dragon's wing counts). */
    private static boolean near(Entity a, Entity b) {
        return PowerCombos.reach(a, b) <= PowerCombos.RANGE;
    }

    /** The open window on this foe, if any (one this player could join, or their own). */
    public static ClientCombo.Window windowOn(Entity foe) {
        for (ClientCombo.Window w : ClientCombo.windows()) if (w.target() == foe.getId()) return w;
        return null;
    }

    /** Whether {@code entity} glows for this player: a foe within reach of them and a partner, or one a window is open on. */
    public static boolean glows(Entity entity) {
        if (!(entity instanceof LivingEntity living) || !entity.level().isClientSide || !armed() || !living.isAlive()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (!near(mc.player, entity)) return false;
        if (windowOn(entity) != null) return true;
        return PowerCombos.looksComboable(mc.player, living, ClientCombo.state().pvp()) && partnerNear(entity) != null;
    }

    /** Whether the outline should show (the setting can leave only the prompt and the glints). */
    public static boolean outlined(Entity entity) {
        if (com.jayptucker.heroesevolved.client.effects.intro.VisionReach.glows(entity)) return true;
        return ClientVisualSettings.COMBO_GLOW.get() && glows(entity);
    }

    /** The foe the key would take now, or null. */
    public static LivingEntity aimed() { return aimed; }

    /** The window this player would answer with the key now, or null. */
    public static ClientCombo.Window joinable() { return joinable; }

    /** This player's own open window, or null. */
    public static ClientCombo.Window mine() { return mine; }

    private static LivingEntity pick(Minecraft mc) {
        if (!armed() || mc.level == null) return null;
        double reach = PowerCombos.RANGE + 2;
        Vec3 eye = mc.player.getEyePosition(), look = mc.player.getViewVector(1);
        LivingEntity best = null;
        double bestAngle = Math.cos(Math.toRadians(AIM_CONE));
        for (LivingEntity candidate : mc.level.getEntitiesOfClass(LivingEntity.class,
                mc.player.getBoundingBox().inflate(PowerCombos.SEARCH), ComboClient::glows)) {
            var box = candidate.getBoundingBox();
            // Aimed at the body a combo strikes (the Ender Dragon's chest, not the middle of its sixteen-block box).
            Vec3 middle = PowerCombos.middle(candidate, 1);
            double facing = middle.subtract(eye).normalize().dot(look);
            // The crosshair right on the body always counts, however wide it is.
            boolean onIt = box.inflate(.3).clip(eye, eye.add(look.scale(reach + 1))).isPresent();
            if (!onIt && facing < bestAngle) continue;
            if (mc.level.clip(new ClipContext(eye, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    mc.player)).getType() != HitResult.Type.MISS) continue;
            best = candidate;
            bestAngle = onIt ? 2 : facing;
        }
        return best;
    }

    /** The partner's window this player can answer: on a foe in reach, the aimed one first, else the nearest. */
    private static ClientCombo.Window pickWindow(Minecraft mc) {
        ClientCombo.Window best = null;
        double bestDistance = Double.MAX_VALUE;
        mine = null;
        for (ClientCombo.Window w : ClientCombo.windows()) {
            if (w.starter() == mc.player.getId()) { mine = w; continue; }
            if (!armed() || w.combo().isEmpty()) continue;
            Entity foe = mc.level.getEntity(w.target());
            if (foe == null || !foe.isAlive() || !near(mc.player, foe)) continue;
            double d = foe == aimed ? -1 : foe.distanceToSqr(mc.player);
            if (d < bestDistance) { best = w; bestDistance = d; }
        }
        return best;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { aimed = null; joinable = null; mine = null; release(mc); return; }
        if (!mc.isPaused()) { ClientCombo.tick(); ClientTrueBlue.tick(); stand(mc); }
        aimed = mc.screen == null ? pick(mc) : null;
        joinable = pickWindow(mc);
        while (ModKeyMappings.COMBO.consumeClick()) {
            if (mc.screen != null) continue;
            // The Space-Time vision's reaches (the sword, Ted) take the key first.
            if (!Screen.hasShiftDown() && com.jayptucker.heroesevolved.client.effects.intro.VisionReach.press()) continue;
            if (Screen.hasShiftDown()) PacketDistributor.sendToServer(new ComboPayload(ComboPayload.TOGGLE, -1));
            else if (joinable != null) PacketDistributor.sendToServer(new ComboPayload(ComboPayload.PRESS, joinable.target()));
            else if (aimed != null) PacketDistributor.sendToServer(new ComboPayload(ComboPayload.PRESS, aimed.getId()));
            else if (hands(mc) || ClientTrueBlue.of(mc.player.getId()) != null) PacketDistributor.sendToServer(new ComboPayload(ComboPayload.HANDS, -1));
        }
        long now = mc.level.getGameTime();
        if (ClientCombo.takeChange()) {
            if (ClientCombo.runTarget() >= 0) frame(mc);
            else release(mc);
        }
        if (shot != null && now > shotUntil) release(mc);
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
     * You stand your ground while your combo plays: no walking, jumping or crouching (turning the head is fine). Done
     * on the input, not with a speed attribute, which would also zoom the field of view in.
     */
    @SubscribeEvent
    public static void hold(MovementInputUpdateEvent event) {
        var me = Minecraft.getInstance().player;
        if (ClientCombo.runTarget() < 0 && (me == null || ClientTrueBlue.of(me.getId()) == null)) return;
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

    /**
     * Your combo began: the view steps out to one side of the three of you (both players and the foe) and holds still
     * there, far enough back that the whole move reads. It stays in front of walls, and comes back when the move ends.
     */
    private static void frame(Minecraft mc) {
        if (!ClientVisualSettings.COMBO_CAMERA.get()) return;
        Entity foe = mc.level.getEntity(ClientCombo.runTarget());
        if (foe == null) return;
        Entity partner = mc.level.getEntity(ClientCombo.runPartner());
        Vec3 me = mc.player.position(), them = PowerCombos.feet(foe, 1);
        Vec3 friend = partner == null ? me : partner.position();
        // A move that lifts the foe (Comet) is framed round the whole climb: aimed halfway up it and pulled back to fit.
        var combo = com.jayptucker.heroesevolved.combat.PowerCombos.byId(ClientCombo.runCombo());
        double rise = combo == null ? 0 : combo.rise();
        // A tall foe (the Rift Wither, the Dragon's chest) is framed whole: aimed a little higher, pulled back to fit.
        double tall = Math.max(0, PowerCombos.height(foe) - 2);
        Vec3 mid = me.add(friend).add(them).scale(1 / 3D).add(0, 1.1 + rise * .5 + tall * .25, 0);
        // Square to the line between the two bodies farthest apart, so all three spread across the frame. (Square to the
        // pair's line to the foe put the camera behind one partner whenever the two flanked the foe from opposite sides.)
        Vec3[] bodies = {me, friend, them};
        Vec3 axis = them.subtract(me);
        double spread = 0;
        for (int i = 0; i < 3; i++) for (int j = i + 1; j < 3; j++) {
            Vec3 d = bodies[j].subtract(bodies[i]).multiply(1, 0, 1);
            if (d.length() > spread) { spread = d.length(); axis = d; }
        }
        axis = axis.lengthSqr() < 1e-4 ? mc.player.getLookAngle().multiply(1, 0, 1).normalize() : axis.normalize();
        Vec3 side = new Vec3(-axis.z, 0, axis.x);
        double back = 3.6 + spread * .6 + rise * .35 + tall * .5;
        // The side the player is already on goes first, and the other wins only with clearly more room.
        Vec3 eye = mc.player.getEyePosition();
        int first = eye.subtract(mid).dot(side) >= 0 ? 1 : -1;
        Vec3 best = null;
        double room = -1;
        for (int sign : new int[]{first, -first}) {
            Vec3 want = mid.add(side.scale(sign * back)).add(0, 1.3 + spread * .12, 0);
            Vec3 at = CameraClearance.eye(mc.level, mid, want, mc.player);
            if (at == null) continue;
            double space = at.distanceToSqr(mid);
            if (best == null || space > room + 1) { room = space; best = at; }
        }
        if (best == null || room < 2.5 * 2.5) return;
        Vec3 look = mid.subtract(best);
        shot = new TempestCamera.Shot(best, (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
        shotUntil = mc.level.getGameTime() + ClientCombo.runTicks() + 4;
        if (before == null) before = mc.options.getCameraType();
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    private static void release(Minecraft mc) {
        shot = null;
        if (before != null) { mc.options.setCameraType(before); before = null; }
    }

    /** The combo's still view while it plays, or null (asked by {@link TempestCamera#shot}). */
    public static TempestCamera.Shot shot() { return shot; }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientCombo.clear();
        ClientTrueBlue.clear();
        aimed = null;
        joinable = null;
        mine = null;
        release(Minecraft.getInstance());
    }

    /** The name of a combo, for prompts. */
    public static Component name(String id) {
        return id.isEmpty() ? Component.translatable("combo.heroesevolved.name") : Component.translatable("combo.heroesevolved." + id);
    }

    private static String seconds(int ticks) { return Integer.toString(Mth.ceil(ticks / 20F)); }

    /**
     * The combo's ring in the top-left row: the window's countdown while one is open around you (bright, shrinking), or
     * the minute you wait after a combo (dim, filling), or nothing when you're ready.
     */
    public static void gauges(List<HudGauges.Gauge> gauges) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientCombo.state().able()) return;
        String label = Component.translatable("combo.heroesevolved.gauge").getString();
        ClientCombo.Window open = joinable != null ? joinable : mine;
        if (open != null) {
            int left = ClientCombo.left(open);
            gauges.add(HudGauges.Gauge.ring(left / (float) PowerCombos.WINDOW, RING).middle(seconds(left), WHITE).label(label, RING));
            return;
        }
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

    /** The prompt under the crosshair: "[C] Combo: Thousand Thunders", or the partner's call to answer, in the glow's gold. */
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
                } else if (joinable != null) {
                    Entity starter = mc.level.getEntity(joinable.starter());
                    text = Component.translatable("combo.heroesevolved.join", key, name(joinable.combo()),
                            starter == null ? Component.literal("?") : starter.getDisplayName(), seconds(ClientCombo.left(joinable)));
                } else if (mine != null) {
                    text = Component.translatable("combo.heroesevolved.waiting", name(mine.combo()), seconds(ClientCombo.left(mine)));
                } else if (aimed != null) {
                    Player partner = partnerNear(aimed);
                    text = Component.translatable("combo.heroesevolved.prompt", key,
                            name(partner == null ? "" : ClientCombo.comboWith(partner.getId())));
                } else {
                    text = com.jayptucker.heroesevolved.client.effects.intro.VisionReach.prompt();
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
