package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerResources.Resource;
import com.jayptucker.heroesevolved.aurora.AuroraService;
import com.jayptucker.heroesevolved.flight.FlightSpeedControl;
import com.jayptucker.heroesevolved.gui.HudGauges;
import com.jayptucker.heroesevolved.gui.HudGauges.Gauge;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.SoarPayload;
import com.jayptucker.heroesevolved.sunborn.SunbornService;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * The new-world flyers' own keys ({@code newpower/Soaring}): a double tap of Jump steps onto the board or takes off in a
 * sun glow, the movement keys are told to the server, which moves them, and the mouse wheel sets Sunflight's speed as it
 * does Flight's. Also those powers' rings at the top left.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SoarClient {
    private static boolean jumpWasDown;
    private static long lastJump = -1000;
    private static double scrolled;

    private SoarClient() {}

    private static Entity actor() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null || mc.level == null ? null : mc.level.getEntity(TelepathyClient.bodyId());
    }
    private static boolean ours() { return !TelepathyClient.immobilized() || TelepathyClient.role() == 2; }

    private static ClientReserves.Held held() { Entity actor = actor(); return actor == null ? null : ClientReserves.get(actor.getId()); }
    private static boolean surfing(ClientReserves.Held h) { return h != null && h.power.equals("aurora") && h.flag(AuroraService.BOARD); }
    private static boolean sunflying(ClientReserves.Held h) { return h != null && h.power.equals("sunborn") && h.flag(SunbornService.FLYING); }
    private static boolean running(ClientReserves.Held h) { return h != null && h.power.equals("overgrowth") && h.flag(com.jayptucker.heroesevolved.overgrowth.OvergrowthService.RUNNING); }
    private static boolean wired(ClientReserves.Held h) { return h != null && h.power.equals("electrokinesis") && h.flag(com.jayptucker.heroesevolved.electro.ElectroMoves.WIRE); }
    public static boolean active() { ClientReserves.Held h = held(); return surfing(h) || sunflying(h)
            || running(h) || wired(h); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientReserves.Held h = held();
        if (h == null) { jumpWasDown = false; lastJump = -1000; scrolled = 0; return; }
        boolean input = mc.screen == null && !mc.isPaused() && ours() && mc.player.isAlive() && !mc.player.isSpectator();
        boolean down = input && mc.options.keyJump.isDown();
        if (down && !jumpWasDown) {
            long now = mc.level.getGameTime();
            // The server knows whether they can, and which way of flying it is. On a wire one press steps off it, and the next throws another.
            if (wired(h)) { PacketDistributor.sendToServer(SoarPayload.of(SoarPayload.TOGGLE)); lastJump = now; }
            else if (now - lastJump <= 7 && now >= lastJump) { PacketDistributor.sendToServer(SoarPayload.of(SoarPayload.TOGGLE)); lastJump = -1000; } else lastJump = now;
        }
        jumpWasDown = down;
        if (!active() || mc.player.tickCount % 2 != 0) return;
        PacketDistributor.sendToServer(new SoarPayload(SoarPayload.INPUT,
                input ? axis(mc.options.keyUp.isDown(), mc.options.keyDown.isDown()) : 0,
                input ? axis(mc.options.keyLeft.isDown(), mc.options.keyRight.isDown()) : 0,
                down, input && mc.options.keyShift.isDown()));
    }
    private static float axis(boolean positive, boolean negative) { return (positive ? 1 : 0) - (negative ? 1 : 0); }

    @SubscribeEvent public static void scroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Entity actor = actor();
        if (!sunflying(held()) || mc.screen != null || mc.isPaused() || !ours() || actor == null || actor.onGround()) { scrolled = 0; return; }
        double delta = event.getScrollDeltaY();
        if (!Double.isFinite(delta) || delta == 0) return;
        event.setCanceled(true);
        if (Math.signum(delta) != Math.signum(scrolled)) scrolled = 0;
        scrolled += delta;
        int notches = Math.min(4, (int) Math.abs(scrolled));
        for (int i = 0; i < notches; i++) PacketDistributor.sendToServer(SoarPayload.of(delta > 0 ? SoarPayload.FASTER : SoarPayload.SLOWER));
        scrolled = Math.copySign(Math.abs(scrolled) % 1, delta);
    }

    /** The server moves a rider: vanilla's own creative flight must not push as well. */
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!active()) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    // ---- The rings

    private static final int AURORA = 0xFF5CF2B4, AURORA_RED = 0xFFFF5A66, SUN = 0xFFFFC65A, SUN_WHITE = 0xFFFFF3C8, SUN_ROSE = 0xFFFF8E78, SPENT = 0xFF7A7A80;

    public static void gauges(List<Gauge> gauges) {
        ClientReserves.Held h = held();
        if (h != null && h.power.equals("worldwalking")) { shards(h, gauges); return; }
        if (h != null && h.power.equals("redshift")) { images(h, gauges); return; }
        if (h != null && h.power.equals("heavyweight")) { weights(h, gauges); return; }
        if (h != null && h.power.equals("shade")) { shadows(h, gauges); return; }
        if (h != null && h.power.equals("overgrowth")) { bark(h, gauges); return; }
        if (h != null && h.power.equals("entropy")) { streaks(h, gauges); return; }
        if (h != null && h.power.equals("duplication")) { DuplicationClient.gauges(h, gauges); return; }
        if (h != null && h.power.equals("mirage")) { shimmers(h, gauges); return; }
        if (h != null && h.power.equals("pyrokinesis")) { ribs(h, gauges); return; }
        if (h != null && h.power.equals("electrokinesis")) { rungs(h, gauges); return; }
        if (h != null && h.power.equals("vibe")) { bands(h, gauges); return; }
        if (h != null && h.power.equals("time_manipulation")) { seconds(h, gauges); return; }
        if (h == null || !ClientPowerState.holds(h.power.equals("aurora") ? Resource.LODES : Resource.DAYLIGHT)) return;
        boolean aurora = h.power.equals("aurora");
        int color = h.spent() ? SPENT : aurora ? AURORA : SUN;
        int amount = Math.round(h.shown), room = Math.round(h.capacity);
        Gauge ring = Gauge.ring(h.share(), color).middle(h.surging() ? "∞" : Integer.toString(amount)).label(aurora ? h.spent() ? "DEMAGNETISED" : "LODES" : h.spent() ? "SUNSPENT" : "DAYLIGHT", h.spent() ? SPENT : HudGauges.LABEL);
        // Lodes out as the board (or thrown) are still theirs: the pale part of the ring.
        if (h.away > 0 && room > 0) ring.ghost(Math.min(1, (h.shown + h.away) / h.capacity), aurora ? 0x805CF2B4 : 0x80FFC65A);
        gauges.add(ring);
        // The surge's own gauge comes up with the first of it, and says when it is ready.
        if (h.glowShown > .02F || h.surging()) {
            boolean ready = h.glow >= 1 && !h.surging();
            int glow = h.burning() ? HudGauges.flash() ? 0xFFFFFFFF : aurora ? AURORA_RED : SUN_ROSE : ready && HudGauges.flash() ? 0xFFFFFFFF : aurora ? 0xFFA98CFF : SUN_WHITE;
            gauges.add(Gauge.ring(h.burning() ? 1 : h.glowShown, glow).middle(h.burning() ? "!" : ready ? "OK" : Integer.toString(Math.round(h.glowShown * 100)), glow)
                    .label(h.burning() ? "END IT" : aurora ? "OVERCHARGE" : "ZENITH", ready || h.surging() ? glow : HudGauges.LABEL));
        }
        if (sunflying(h)) {
            int most = FlightSpeedControl.maximumStep(level()), step = Math.clamp(ClientFlightVisualState.speedStep(h.entity), 0, most);
            gauges.add(Gauge.ring(most == 0 ? 0 : step / (float) most, SUN).middle(Integer.toString(step)).label(h.flag(SunbornService.STREAK) ? "SUN WALK" : "FLIGHT").pips(most, step, SUN));
        }
    }
    private static final int EMBERS = 0xFFFF943D, AIR_IN = 0xFF68C5FF;
    /** Pyrokinesis's: a pip for every bar of the ribs, lit while a fire of theirs is held dark, and how near Runaway is. */
    private static void ribs(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.HEAT)) return;
        int bars = Math.max(1, Math.round(h.capacity)), held = Math.clamp(Math.round(h.shown), 0, bars);
        boolean ready = h.glow >= 1 && !h.surging() && !h.spent(), flash = HudGauges.flash();
        int color = h.spent() ? SPENT : h.surging() ? flash && h.burning() ? 0xFFFFFFFF : AIR_IN : EMBERS;
        gauges.add(Gauge.ring(h.spent() ? 0 : h.surging() ? 1 : held / (float) bars, color).middle(h.surging() ? "∞" : Integer.toString(held)).pips(bars, h.surging() ? bars : held, color)
                .label(h.spent() ? "OUT OF PUFF" : h.surging() ? h.burning() ? "END IT" : "RUNAWAY" : "HELD DARK", h.spent() ? SPENT : h.surging() ? AIR_IN : HudGauges.LABEL));
        if (h.spent() || h.surging() || h.glowShown <= .02F) return;
        int tint = ready && flash ? 0xFFFFFFFF : AIR_IN;
        gauges.add(Gauge.ring(h.glowShown, tint).middle(ready ? "OK" : Integer.toString(Math.round(h.glowShown * 100)), tint).label("RUNAWAY", ready ? tint : HudGauges.LABEL));
    }
    private static final int MOON = 0xFFF4EBCF, MIDNIGHT = 0xFF6E86F0;
    /** Shade's: a pip for every shadow, lit while it is home, and how near Turnabout is. */
    private static void shadows(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.UMBRA)) return;
        int room = Math.max(1, Math.round(h.capacity)), home = Math.clamp((int) (h.shown + .02F), 0, room);
        boolean ready = h.glow >= 1 && !h.surging() && !h.spent(), flash = HudGauges.flash();
        int color = h.spent() ? SPENT : h.surging() ? flash ? 0xFFFFFFFF : MIDNIGHT : MOON;
        gauges.add(Gauge.ring(h.spent() ? 0 : h.surging() ? 1 : h.shown / room, color).middle(h.surging() ? "∞" : Integer.toString(home)).pips(room, h.surging() ? room : home, h.surging() ? MIDNIGHT : MOON)
                .label(h.spent() ? "SHADOWLESS" : "SHADOWS", h.spent() ? SPENT : h.surging() ? MIDNIGHT : HudGauges.LABEL));
        if (h.spent() || h.glowShown <= .02F && !h.burning()) return;
        int tint = h.burning() && flash || ready && flash ? 0xFFFFFFFF : MIDNIGHT;
        gauges.add(Gauge.ring(h.burning() ? 1 : h.glowShown, tint).middle(h.burning() ? "!" : ready ? "OK" : Integer.toString(Math.round(h.glowShown * 100)), tint).label(h.burning() ? "END IT" : "TURNABOUT", ready || h.burning() ? tint : HudGauges.LABEL));
    }
    private static final int BLADE = 0xFFDDE4F0, CRACK = 0xFFB98CFF, BROKEN = 0xFFFF7AD8;
    private static final int CHALK = 0xFFECE6D8, BRUISE = 0xFFC04AB4;
    /** Worldwalking's: how many shards are home (the blade in the hand says the same), a pip for each one still whole, and Shatterpoint once every one is cracked. */
    private static void shards(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.SHARDS)) return;
        int count = Math.max(1, Math.round(h.capacity)), bits = (int) h.away, out = Integer.bitCount(bits & 0x1FF), cracked = Math.min(count, Integer.bitCount(bits >> 9 & 0x1FF)), home = Math.max(0, count - out);
        boolean last = cracked >= count && !h.surging() && !h.spent(), flash = HudGauges.flash();
        int color = h.spent() ? SPENT : h.surging() ? flash ? 0xFFFFFFFF : BROKEN : BLADE;
        gauges.add(Gauge.ring(h.surging() ? 1 : home / (float) count, color).middle(h.surging() ? "∞" : Integer.toString(home)).pips(count, count - cracked, h.surging() ? BROKEN : BLADE)
                .label(h.spent() ? "IN PIECES" : h.surging() ? "SHATTERPOINT" : "SHARDS", h.spent() ? SPENT : h.surging() ? BROKEN : HudGauges.LABEL));
        if (cracked == 0 || h.surging() || h.spent()) return;
        int tint = last && flash ? 0xFFFFFFFF : last ? BROKEN : CRACK;
        gauges.add(Gauge.ring(cracked / (float) count, tint).middle(last ? "!" : Integer.toString(cracked), tint).label(last ? "SHATTERPOINT" : "CRACKED", last ? tint : HudGauges.LABEL));
    }

    private static final int MAGENTA = 0xFFFF4FB4, TEAL = 0xFF3FE0CE, EMBER = 0xFFE0342C;
    /** Redshift's: how many late images stand on the road, a pip for each, and the Starbow closing once all of them are out. */
    private static void images(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.IMAGES)) return;
        int most = Math.max(1, Math.round(h.capacity)), out = Math.min(most, Math.round(h.shown));
        int color = h.spent() ? SPENT : h.surging() ? EMBER : out >= most ? MAGENTA : TEAL;
        gauges.add(Gauge.ring(h.surging() || h.spent() ? 1 : out / (float) most, color).middle(h.spent() ? "" : h.surging() ? "∞" : Integer.toString(out)).pips(most, h.surging() ? most : out, color)
                .label(h.spent() ? "LEFT BEHIND" : h.surging() ? h.burning() ? "END IT" : "PAST RED" : "LATE LIGHT", h.spent() ? SPENT : h.surging() ? EMBER : HudGauges.LABEL));
        if (h.surging() || h.spent() || h.glowShown < .02F) return;
        boolean ready = h.glow >= 1;
        int tint = ready ? HudGauges.flash() ? 0xFFFFFFFF : EMBER : MAGENTA;
        gauges.add(Gauge.ring(h.glowShown, tint).middle(ready ? "!" : Integer.toString(Math.round(h.glowShown * 100)), tint).label(ready ? "PAST RED" : "STARBOW", ready ? tint : HudGauges.LABEL));
    }

    /** Heavyweight's one ring: a pip for everything held, and what it all weighs in the middle. */
    private static void weights(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.WEIGHTS)) return;
        int room = Math.max(1, Math.round(h.capacity)), held = Math.min(room, Math.round(h.amount)), weight = Math.round(h.away);
        boolean full = h.glow > .5F && !h.surging() && !h.spent(), flash = HudGauges.flash();
        int color = h.spent() ? SPENT : h.surging() ? flash ? 0xFFFFFFFF : BRUISE : full && flash ? 0xFFFFFFFF : CHALK;
        gauges.add(Gauge.ring(h.surging() ? 1 : held / (float) room, color).middle(h.burning() ? "!" : Integer.toString(weight)).pips(room, held, color)
                .label(h.spent() ? "BUCKLED" : h.surging() ? "ONE MORE" : full ? "FULL" : "WEIGHT", h.spent() ? SPENT : h.surging() ? BRUISE : HudGauges.LABEL));
    }

    private static final int BARK = 0xFFC08A55, BLOSSOM = 0xFFF97F98, LEAF = 0xFF9BCB5A;
    /** Overgrowth's: rings of bark, a pip for each, and once one has opened, the three buds. */
    private static void bark(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.BARK)) return;
        int room = Math.max(1, Math.round(h.capacity)), rings = (int) (h.shown + .02F);
        int color = h.spent() ? SPENT : h.surging() ? HudGauges.flash() ? 0xFFFFFFFF : LEAF : BARK;
        gauges.add(Gauge.ring(h.surging() ? 1 : h.share(), color).middle(h.surging() ? "\u221E" : Integer.toString(rings)).pips(room, rings, color)
                .label(h.spent() ? "WOODEN" : h.surging() ? "GONE WILD" : "BARK", h.spent() ? SPENT : h.surging() ? LEAF : HudGauges.LABEL));
        int buds = Math.min(3, Math.round(h.glow * 3));
        if (buds == 0 || h.surging() || h.spent()) return;
        int tint = buds >= 3 && HudGauges.flash() ? 0xFFFFFFFF : BLOSSOM;
        gauges.add(Gauge.ring(buds / 3F, tint).middle(buds >= 3 ? "OK" : Integer.toString(buds), tint).pips(3, buds, BLOSSOM).label(buds >= 3 ? "GO WILD" : "BUDS", buds >= 3 ? tint : HudGauges.LABEL));
    }

    private static final int GREY = 0xFFC9C1B4, VERDIGRIS = 0xFF9ADFC0, RUST = 0xFFD08A52;
    /** Entropy's: how many streaks of grey are in the arms (the arms say the same), a pip for each, and Gone Grey: ready, counting the seconds it is free for, or the price of it. */
    private static void streaks(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.GREY)) return;
        ClientAged.Body own = ClientAged.get(h.entity);
        boolean worn = own != null && own.worn && own.coming(), flash = HudGauges.flash();
        int room = Math.max(1, Math.round(h.capacity)), have = Math.clamp((int) (h.shown + .01F), 0, room);
        boolean full = have >= room && !worn && !h.surging();
        int color = worn ? RUST : h.burning() ? flash ? 0xFFFFFFFF : RUST : h.surging() ? 0xFFF2ECE2 : GREY;
        gauges.add(Gauge.ring(h.surging() ? 1 : worn ? 0 : h.share(), color).middle(h.surging() ? h.burning() ? "!" : "∞" : Integer.toString(have)).pips(room, have, full && flash ? VERDIGRIS : color)
                .label(worn ? "WORN OUT" : h.burning() ? "GIVE IT AWAY" : h.surging() ? "GONE GREY" : "THE GREY", worn || h.surging() ? color : full ? VERDIGRIS : HudGauges.LABEL));
    }

    private static final int SAND = 0xFFF2AE54, BELIEVED = 0xFFED4D70;
    /** Mirage's: a pip for every shimmer, lit while it is home and not out in a lie, and how much of all they can tell is believed: Heatstroke is ready when it's full. */
    private static void shimmers(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.SHIMMERS)) return;
        int room = Math.max(1, Math.round(h.capacity)), home = Math.clamp((int) (h.shown + .02F), 0, room);
        boolean ready = h.glow >= 1 && !h.surging() && !h.spent(), flash = HudGauges.flash();
        int color = h.spent() ? SPENT : h.surging() ? flash ? 0xFFFFFFFF : BELIEVED : SAND;
        gauges.add(Gauge.ring(h.spent() ? 0 : h.surging() ? 1 : h.shown / room, color).middle(h.surging() ? "∞" : Integer.toString(home)).pips(room, h.surging() ? room : home, h.surging() ? BELIEVED : SAND)
                .label(h.spent() ? "ONLY LIGHT" : "SHIMMERS", h.spent() ? SPENT : h.surging() ? BELIEVED : HudGauges.LABEL));
        if (h.spent() || h.glowShown <= .02F && !h.burning()) return;
        int tint = h.burning() && flash || ready && flash ? 0xFFFFFFFF : BELIEVED;
        gauges.add(Gauge.ring(h.burning() ? 1 : h.glowShown, tint).middle(h.burning() ? "!" : ready ? "OK" : Integer.toString(Math.round(h.glowShown * 100)), tint).label(h.burning() ? "END IT" : "HEATSTROKE", ready || h.burning() ? tint : HudGauges.LABEL));
    }

    private static final int GOLD = 0xFFFFC04D, PALE = 0xFFFFF0D0, STOPPED = 0xFF9A7CFF;
    /** Space-Time's: a pip for every second on the dial, as many as are lit behind them, and how near the hour that isn't on a clock is. */
    private static void seconds(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.SECONDS)) return;
        int room = Math.max(1, Math.round(h.capacity)), have = Math.clamp((int) (h.shown + .02F), 0, room);
        boolean flash = HudGauges.flash(), ready = h.glow >= 1 && !h.surging() && !h.spent();
        int color = h.spent() ? STOPPED : h.surging() ? flash ? 0xFFFFFFFF : PALE : GOLD;
        gauges.add(Gauge.ring(h.spent() ? 0 : h.surging() ? 1 : h.shown / room, color).middle(h.surging() ? "\u221E" : Integer.toString(have)).pips(room, h.surging() ? room : have, h.surging() ? PALE : GOLD)
                .label(h.spent() ? "STOPPED" : "SECONDS", h.spent() ? STOPPED : HudGauges.LABEL));
        if (h.spent() || h.glowShown <= .02F && !h.surging()) return;
        int tint = (h.burning() || ready) && flash ? 0xFFFFFFFF : PALE;
        gauges.add(Gauge.ring(h.surging() ? 1 : h.glowShown, tint).middle(h.burning() ? "!" : h.surging() ? "" : ready ? "OK" : Integer.toString(Math.round(h.glowShown * 100)), tint)
                .label(h.burning() ? "END IT" : "THE 13TH", ready || h.surging() ? tint : HudGauges.LABEL));
    }

    private static final int ION = 0xFF84D5FF, LIVE = 0xFFEAF5FF, INDIGO = 0xFF6E78E8;
    /** Electrokinesis's: a pip for every rung, lit while it is home (what is out on the line is the pale part of the ring), and how wide the arc between the palms stands. */
    private static void rungs(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.CHARGE)) return;
        int room = Math.max(1, Math.round(h.capacity)), home = Math.clamp((int) (h.shown + .02F), 0, room);
        boolean flash = HudGauges.flash(), ready = h.glow >= 1 && !h.surging() && !h.spent();
        int color = h.spent() ? SPENT : h.surging() ? flash ? 0xFFFFFFFF : LIVE : ION;
        Gauge ring = Gauge.ring(h.spent() ? 0 : h.surging() ? 1 : h.shown / room, color).middle(h.surging() ? "∞" : Integer.toString(home)).pips(room, h.surging() ? room : home, h.surging() ? LIVE : ION)
                .label(h.spent() ? "FUSE BLOWN" : "RUNGS", h.spent() ? SPENT : HudGauges.LABEL);
        if (h.away > 0 && !h.surging() && !h.spent()) ring.ghost(Math.min(1, (h.shown + h.away) / room), 0x8084D5FF);
        gauges.add(ring);
        if (h.spent() || h.glowShown <= .02F && !h.surging()) return;
        int tint = (h.burning() || ready) && flash ? 0xFFFFFFFF : h.burning() ? INDIGO : LIVE;
        gauges.add(Gauge.ring(h.surging() ? 1 : h.glowShown, tint).middle(h.burning() ? "!" : h.surging() ? "" : ready ? "OK" : Integer.toString(Math.round(h.glowShown * 100)), tint)
                .label(h.burning() ? "END IT" : "ARC FLASH", ready || h.surging() ? tint : HudGauges.LABEL));
    }

    private static final int HUMMING = 0xFF9FF2EE, HOT = 0xFFFFA552;
    /** Vibe's: a pip for every band on the forearms (the arms say the same), and with them all on, whether Feedback is ready or already turning on them. */
    private static void bands(ClientReserves.Held h, List<Gauge> gauges) {
        if (!ClientPowerState.holds(Resource.BANDS)) return;
        int room = Math.max(1, Math.round(h.capacity)), on = Math.clamp((int) (h.shown + .02F), 0, room);
        boolean flash = HudGauges.flash(), ready = h.glow >= 1 && !h.surging() && !h.spent();
        int color = h.spent() ? SPENT : (h.burning() || ready) && flash ? 0xFFFFFFFF : h.surging() || ready ? HOT : HUMMING;
        gauges.add(Gauge.ring(h.spent() ? 0 : h.surging() ? 1 : h.shown / room, color).middle(h.burning() ? "!" : h.surging() ? "∞" : ready ? "OK" : Integer.toString(on), h.surging() || ready ? color : 0xFFFFFFFF)
                .pips(room, h.surging() ? room : on, h.surging() || ready ? HOT : HUMMING)
                .label(h.spent() ? "OUT OF TUNE" : h.burning() ? "END IT" : h.surging() || ready ? "FEEDBACK" : "BANDS", h.spent() ? SPENT : h.surging() || ready ? HOT : HudGauges.LABEL));
    }

    private static int level() {
        return ClientPowerState.getSnapshot().abilities().stream().filter(a -> a.unlocked() && a.abilityId().equals(com.jayptucker.heroesevolved.ability.registry.ModAbilities.SUNBORN_ID))
                .mapToInt(a -> a.level()).findFirst().orElse(10);
    }
}
