package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.PowerResources.Resource;
import com.jayptucker.heroesevolved.client.MorphClient;
import com.jayptucker.heroesevolved.client.OpticalClient;
import com.jayptucker.heroesevolved.client.PyroFlightClient;
import com.jayptucker.heroesevolved.client.effects.SpeedCyclone;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.network.ClientDensity;
import com.jayptucker.heroesevolved.network.ClientLoadout;
import com.jayptucker.heroesevolved.network.ClientMomentum;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.ClientStamina;
import com.jayptucker.heroesevolved.network.LoadoutPayload;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(
        modid = HeroesEvolved.MOD_ID,
        value = Dist.CLIENT,
        bus = EventBusSubscriber.Bus.MOD
)
public final class AbilitySlotHudOverlay {
    /** The grey laid over every key while the player's powers are dampened. */
    private static final int QUIET = 0xB0262A31;
    /** The right-hand margin the keys wrap at. */
    private static final int MARGIN = 8;
    /** Where the block starts this frame: the top-left corner, moved by the client config ({@link HudRoom#keysX}). */
    private static int START_X = 8, START_Y = 8;
    private static final int LINE_HEIGHT = 12;
    private static final int TILE = 24, TILE_HEIGHT = 32, GAP = 3;

    private AbilitySlotHudOverlay() {
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(
                        HeroesEvolved.MOD_ID,
                        "ability_slots"
                ),
                AbilitySlotHudOverlay::render
        );
    }

    private static void render(
            GuiGraphics guiGraphics,
            net.minecraft.client.DeltaTracker deltaTracker
    ) {
        // Dormant powers are intentionally unknown to the player. Do not
        // reveal their actions or controls until the awakening occurs.
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        START_X = HudRoom.keysX(guiGraphics.guiWidth());
        START_Y = HudRoom.keysY(guiGraphics.guiHeight());
        keysRight = START_X;

        // Without a power the keys stay hidden, but rings that aren't a power's own (faded, burnt) still show.
        int y = hasUnlockedAbility() ? drawLoadout(guiGraphics) : START_Y;
        // What was really drawn, for other mods' pieces in this corner (gui/HudRoom): the keys, then anything under them.
        int bottom = y;
        boolean under = false;
        // Lives in a boss fight (Trello #257): heads under the tiles, cracked and grey when lost.
        int next = BossLivesHud.draw(guiGraphics, START_X + 1, y + 2);
        if (next != y + 2) { bottom = next; under = true; }
        y = next;
        // Every power's readout is a ring in one compact row (gui/HudGauges); each shows only while it has something to say.
        next = HudGauges.row(guiGraphics, START_X, y + 2, gauges(deltaTracker.getGameTimeDeltaPartialTick(false)));
        if (next != y + 2) { bottom = next; under = true; }
        y = next;
        // Words stay only for what you must do right now.
        next = flightHint(guiGraphics, downedHint(guiGraphics, y));
        if (next != y) { bottom = next; under = true; }
        // Rings, heads and hints run wider than the keys; a fixed width covers them without measuring each.
        int right = under ? Math.max(keysRight, START_X + 160) : keysRight;
        // Simple Voice Chat's group heads start in this corner too; they move below what was drawn.
        HudRoom.keysDrawn(START_X, START_Y, right, bottom);
    }

    /** The right edge of the keys drawn this frame. */
    private static int keysRight;

    /** The rings at the top left this frame, in their order in the row (public for the previews' checks). */
    public static List<HudGauges.Gauge> gauges(float partial) {
        List<HudGauges.Gauge> gauges = new ArrayList<>();
        // Each power's own rings show while the player can use its resource: their own power, or a set they carry as an
        // empath (ClientPowerState.holds, the server's own rule in ability/PowerResources).
        radiationCore(gauges);
        resonance(gauges);
        if (holds(Resource.MOMENTUM)) HudGauges.speed(gauges);
        density(gauges);
        strain(gauges);
        regrowth(gauges);
        flight(gauges);
        matter(gauges);
        com.jayptucker.heroesevolved.client.FlightRollClient.gauges(gauges);
        com.jayptucker.heroesevolved.client.PyroFlightClient.gauges(gauges);
        com.jayptucker.heroesevolved.client.SoarClient.gauges(gauges);
        com.jayptucker.heroesevolved.client.OpticalClient.gauges(gauges);
        com.jayptucker.heroesevolved.client.TelepathyClient.gauges(gauges);
        com.jayptucker.heroesevolved.client.ClientAmp.gauges(gauges);
        com.jayptucker.heroesevolved.client.ClientOverloads.gauges(gauges);
        HudGauges.burn(gauges);
        HudGauges.flare(gauges);
        HudGauges.corona(gauges);
        com.jayptucker.heroesevolved.client.ClientCompany.gauges(gauges);
        com.jayptucker.heroesevolved.client.ComboClient.gauges(gauges);
        return gauges;
    }

    private static int drawLoadout(GuiGraphics graphics) {
        var mc = Minecraft.getInstance();
        var loadout = ClientLoadout.get();
        if (loadout.power().isEmpty()) return START_Y;
        var colors = PowerUiColors.forPower(loadout.power());
        long now = mc.level.getGameTime();
        int x = START_X, y = START_Y;
        List<Component> modifiers = new ArrayList<>(2);
        boolean sneak = mc.options.keyShift.isDown();
        for (int index = 0; index < ModKeyMappings.ABILITY_KEYS.length; index++) {
            KeyMapping mapping = ModKeyMappings.ABILITY_KEYS[index];
            LoadoutPayload.Entry entry = ClientLoadout.entry(ClientLoadout.onKey(index + 1));
            if (entry == null || mapping.isUnbound()) continue;
            if (x + TILE > graphics.guiWidth() - MARGIN) { x = START_X; y += TILE_HEIGHT + GAP; }
            long end = entry.cooldownEnd();
            int cooldown = entry.cooldownTicks();
            boolean groupFold = entry.path().equals("time_blink") && loadout.power().equals("time_manipulation")
                    && loadout.level() >= PowerLevels.levelForTier(2);
            String key = mapping.getTranslatedKeyMessage().getString();
            if (sneak && entry.unlocked()) {
                if (groupFold) {
                    modifiers.add(Component.translatable("hud.heroesevolved.ability_modifier", key,
                            Component.translatable("hud.heroesevolved.group_teleport")));
                }
            }
            drawTile(graphics, loadout.power(), colors, entry, key, x, y, end - now, cooldown, groupFold);
            x += TILE + GAP;
        }

        // The Super: the class's Ultimate on its own key, drawn as the eclipse its meter fills.
        if (SuperGauge.visible(loadout.power())) {
            int gaugeX = x == START_X ? x : x + 6;
            if (gaugeX + SuperGauge.WIDTH > graphics.guiWidth() - MARGIN) { gaugeX = START_X; y += TILE_HEIGHT + GAP; }
            SuperGauge.hud(graphics, loadout.power(), gaugeX, y, TILE_HEIGHT);
            if (com.jayptucker.heroesevolved.client.ClientQuiet.quiet())
                graphics.fill(gaugeX, y, gaugeX + SuperGauge.WIDTH, y + TILE_HEIGHT, QUIET);
            x = gaugeX + SuperGauge.WIDTH;
        }
        // Empathic Mimicry: the memory wheel's key, showing the set being channeled, so an empath knows where to switch.
        if (loadout.power().equals("empathic_mimicry") && !ModKeyMappings.MEMORY_WHEEL.isUnbound()) {
            int tileX = x == START_X ? x : x + 6;
            if (tileX + TILE > graphics.guiWidth() - MARGIN) { tileX = START_X; y += TILE_HEIGHT + GAP; }
            memoryTile(graphics, colors, tileX, y);
            x = tileX + TILE;
        }
        if (x == START_X) return y;
        keysRight = Math.max(keysRight, x);
        y += TILE_HEIGHT + GAP;
        for (Component modifier : modifiers) {
            graphics.drawString(mc.font, modifier, START_X, y, colors.highlight(), true);
            y += LINE_HEIGHT;
        }
        return y + 3;
    }

    private static void drawTile(GuiGraphics g, String power, PowerUiColors.Palette colors, LoadoutPayload.Entry entry, String key,
                                 int x, int y, long left, int duration, boolean alternate) {
        var mc = Minecraft.getInstance();
        boolean unlocked = entry == null || entry.unlocked();
        boolean active = entry != null && unlocked && active(entry.path(), mc.player.getId());
        int edge = active ? colors.highlight() : !unlocked || left > 0 ? PowerUiColors.MUTED_EDGE
                : colors.edge();
        g.fill(x, y, x + TILE, y + TILE_HEIGHT, active ? colors.selected() : colors.surface());
        g.renderOutline(x, y, TILE, TILE_HEIGHT, edge);
        g.fill(x + 1, y + 10, x + TILE - 1, y + 11, PowerUiColors.FRAME);

        var font = mc.font;
        int keyWidth = font.width(key);
        float scale = Math.clamp((TILE - 4F) / Math.max(1, keyWidth), .64F, 1F);
        String label = keyWidth * scale > TILE - 4 ? font.plainSubstrByWidth(key, (int) ((TILE - 8) / scale)) + "…" : key;
        g.pose().pushPose();
        g.pose().translate(x + TILE / 2F, y + 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, label, 0, 0, unlocked ? PowerUiColors.TEXT : PowerUiColors.MUTED_TEXT);
        g.pose().popPose();

        if (entry == null) {
            g.renderOutline(x + 7, y + 16, 10, 10, edge);
            g.fill(x + 11, y + 20, x + 13, y + 22, edge);
            return;
        }
        // A locked move shows only its padlock: what it is stays hidden until its Level.
        if (!unlocked) AbilityIcons.locked(g, x + 2, y + 11, 20);
        else AbilityIcons.draw(g, power, entry.path(), x + 2, y + 11, 20);
        if (unlocked && left > 0) {
            int sweep = (int) Math.ceil(20 * Math.min(1.0, left / (double) Math.max(1, duration)));
            g.fill(x + 1, y + TILE_HEIGHT - 1 - sweep, x + TILE - 1, y + TILE_HEIGHT - 1, 0xB00B0D12);
            long seconds = (left + 19) / 20;
            String countdown = seconds >= 60 ? (seconds + 59) / 60 + "m" : seconds + "s";
            g.drawCenteredString(font, countdown, x + TILE / 2, y + 22, PowerUiColors.TEXT);
        }
        // Its Rank (Trello #270): the numeral in the icon's top-left corner, the way to the next Rank along the foot.
        if (unlocked) {
            RankBadge.draw(g, x + 2, y + 12, entry.rank());
            RankBadge.progressLine(g, x + 1, y + TILE_HEIGHT - 2, TILE - 2, entry.rank(), entry.uses());
        }
        if (active) g.fill(x + 19, y + 13, x + 22, y + 16, colors.highlight());
        if (alternate && unlocked && left <= 0) {
            g.fill(x + 18, y + 26, x + 23, y + 27, colors.accent());
            g.fill(x + 20, y + 24, x + 21, y + 29, colors.accent());
        }
        // Dampened by anything (a dampener, the Haitian's necklace, cuffs, the Eclipse): every key greys out together.
        if (com.jayptucker.heroesevolved.client.ClientQuiet.quiet()) {
            g.fill(x, y, x + TILE, y + TILE_HEIGHT, QUIET);
            g.renderOutline(x, y, TILE, TILE_HEIGHT, PowerUiColors.MUTED_EDGE);
        }
    }

    /**
     * The memory wheel's tile: its key on top, the emblem of the set being channeled under it with a rim in that power's
     * colour, and a dot for each set carried. Empty (an outline) until the empath carries someone's power.
     */
    private static void memoryTile(GuiGraphics g, PowerUiColors.Palette colors, int x, int y) {
        var font = Minecraft.getInstance().font;
        var memory = com.jayptucker.heroesevolved.network.ClientMimicMemory.get();
        var slots = memory.slots();
        var channeled = memory.selected() >= 0 && memory.selected() < slots.size() ? slots.get(memory.selected()) : null;
        int tint = channeled == null ? 0 : 0xFF000000 | com.jayptucker.heroesevolved.mimicry.MimicColors.color(channeled.power());
        g.fill(x, y, x + TILE, y + TILE_HEIGHT, colors.surface());
        g.renderOutline(x, y, TILE, TILE_HEIGHT, channeled == null ? PowerUiColors.MUTED_EDGE : tint);
        g.fill(x + 1, y + 10, x + TILE - 1, y + 11, PowerUiColors.FRAME);
        String key = ModKeyMappings.MEMORY_WHEEL.getTranslatedKeyMessage().getString();
        float scale = Math.clamp((TILE - 4F) / Math.max(1, font.width(key)), .5F, 1F);
        g.pose().pushPose();
        g.pose().translate(x + TILE / 2F, y + 2, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(font, key, 0, 0, channeled == null ? PowerUiColors.MUTED_TEXT : PowerUiColors.TEXT);
        g.pose().popPose();
        if (channeled == null) {
            g.renderOutline(x + 7, y + 15, 10, 10, PowerUiColors.MUTED_EDGE);
            return;
        }
        g.renderItem(com.jayptucker.heroesevolved.gui.screen.PowerIcons.emblem(channeled.power()), x + 4, y + 12);
        int dots = slots.size() * 3 - 1, dx = x + TILE / 2 - dots / 2, dy = y + TILE_HEIGHT - 3;
        for (int i = 0; i < slots.size(); i++)
            g.fill(dx + i * 3, dy, dx + i * 3 + 2, dy + 1, i == memory.selected() ? tint : PowerUiColors.MUTED_TEXT);
    }

    /** Use the power's live state so tapping a key or failing a cast never falsely marks it active. */
    private static boolean active(String action, int entity) {
        return switch (action) {
            case "flight_toggle" -> ClientFlightVisualState.isFlightEnabled(entity);
            case "flight_launch" -> ClientFlightVisualState.isCharging(entity) || ClientFlightVisualState.isBursting(entity);
            case "flight_dive_bomb" -> ClientFlightVisualState.isDiving(entity);
            case "flight_cyclone" -> ClientFlightVisualState.isCycloneActive(entity);
            case "pyro_backdraft" -> PyroFlightClient.active();
            case "speed_cyclone" -> SpeedCyclone.running(entity);
            // H holds both since Trello #271: lit while time is slowed or still.
            case "time_slow" -> ClientStamina.betweenSeconds() || ClientStamina.stillWorld();
            case "invisibility_fade" -> OpticalClient.faded();
            case "hydro_octopus_form" -> water(entity, com.jayptucker.heroesevolved.hydro.HydroMoves.OCTOPUS);
            case "hydro_wave_rider" -> water(entity, com.jayptucker.heroesevolved.hydro.HydroMoves.RIDING);
            case "shapeshift_morph" -> MorphClient.form(entity) != null;
            default -> false;
        };
    }

    private static boolean water(int entity, int flag) {
        var held = com.jayptucker.heroesevolved.client.ClientReserves.get(entity, "hydrokinesis");
        return held != null && held.flag(flag);
    }

    private static boolean holds(Resource resource) {
        return ClientPowerState.holds(resource);
    }

    /**
     * Matter Assembly's Matter: the pieces carried (it orbits the body too), filling toward the pool's size. Shown while the
     * server keeps a pool for the player (an assembler, or an empath's borrowed session).
     */
    private static void matter(List<HudGauges.Gauge> gauges) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !holds(Resource.MATTER)) return;
        var pool = com.jayptucker.heroesevolved.client.ClientMatterState.get(mc.player.getId());
        if (pool == null || pool.capacity <= 0) return;
        int matter = Math.round(pool.matter), capacity = Math.round(pool.capacity);
        boolean full = matter >= capacity;
        int color = full ? 0xFFF4E6B0 : matter == 0 ? 0xFF8A7F6A : 0xFFE0B64A;
        gauges.add(HudGauges.Gauge.ring(pool.shown / pool.capacity, color).middle(Integer.toString(matter))
                .label(matter == 0 ? "NO MATTER" : "MATTER", matter == 0 ? 0xFFE08A6A : HudGauges.LABEL));
    }

    /** Induced Radioactivity's Core: notches at Hot, Glowing and Critical; orange when Hot, red when Critical, flashing at 100. */
    private static void radiationCore(List<HudGauges.Gauge> gauges) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !holds(Resource.CORE)) return;
        int core = Math.max(0, com.jayptucker.heroesevolved.client.effects.RadiationVisuals.stress(mc.player.getId()));
        boolean overdrive = com.jayptucker.heroesevolved.client.effects.RadiationVisuals.overdrive(mc.player.getId());
        String tier = overdrive ? "OVERDRIVE" : core >= 100 ? "VENT NOW!" : core >= 80 ? "CRITICAL" : core >= 60 ? "GLOWING" : core >= 40 ? "HOT" : "CORE";
        int color = overdrive ? ((mc.level.getGameTime() / 6) % 2 == 0 ? 0xFFFFD040 : 0xFFFFF0A0)
                : core >= 100 ? ((mc.level.getGameTime() / 4) % 2 == 0 ? 0xFFFFFFFF : 0xFFFF4040)
                : core >= 80 ? 0xFFFF5A3A : core >= 40 ? 0xFFFFA040 : 0xFFB8E04A;
        gauges.add(HudGauges.Gauge.ring(core / 100F, color).middle(Integer.toString(core))
                .label(tier, core >= 40 || overdrive ? color : HudGauges.LABEL).notches(0.4F, 0.6F, 0.8F));
    }

    /** Sonic Resonance: through every colour, the way Emma sees a rising note; the notch marks a harmonic Note's cost. */
    private static void resonance(List<HudGauges.Gauge> gauges) {
        if (Minecraft.getInstance().player == null || !holds(Resource.RESONANCE)) return;
        int resonance = com.jayptucker.heroesevolved.network.ClientResonance.get();
        gauges.add(HudGauges.Gauge.ring(resonance / 100F, 0xFFE0B8FF).rainbow().middle(Integer.toString(resonance)).label("RESONANCE").notches(0.3F));
    }

    /**
     * Geokinesis's Root: an earth-brown ring that fills while the bender stands planted on earth, jade once it is full (the
     * earth hits a quarter harder), with a notch at half. Underground, Breath runs out beside it.
     */
    private static void density(List<HudGauges.Gauge> gauges) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !holds(Resource.ROOT)) return;
        int root = com.jayptucker.heroesevolved.network.ClientDensity.root();
        int color = root >= 100 ? 0xFF7FC48A : 0xFFB89A74;
        gauges.add(HudGauges.Gauge.ring(root / 100F, color).middle(Integer.toString(root)).label("ROOT").notches(0.5F));
        int breath = com.jayptucker.heroesevolved.network.ClientDensity.breath();
        if (breath >= 0) {
            int air = breath > 25 || HudGauges.flash() ? 0xFF8FD8FF : 0xFFFF6A6A;
            gauges.add(HudGauges.Gauge.ring(breath / 100F, air).middle(Integer.toString(breath)).label("BREATH"));
        }
    }

    /** Daisy Johnson's Strain: blue in control, amber past 50, flickering red past 80; while her arms are fractured it says so. */
    private static void strain(List<HudGauges.Gauge> gauges) {
        if (Minecraft.getInstance().player == null || !holds(Resource.STRAIN)) return;
        int strain = com.jayptucker.heroesevolved.network.ClientStrain.get();
        if (com.jayptucker.heroesevolved.network.ClientStrain.fractured()) {
            gauges.add(HudGauges.Gauge.ring(1, 0xFFFF4040).middle("!").label("FRACTURED", 0xFFFF4040));
            return;
        }
        int color = strain >= 80 ? (HudGauges.flash() ? 0xFFFF5A5A : 0xFFFFB0A0) : strain >= 50 ? 0xFFFFC070 : 0xFF9FD8FF;
        gauges.add(HudGauges.Gauge.ring(strain / 100F, color).middle(Integer.toString(strain)).label("STRAIN").notches(0.5F, 0.8F));
    }

    /**
     * Claire Bennet's Regrowth (the notch marks a Second Life's cost), and how long she'd be down if killed; once down,
     * the time until she's up, filling as she holds the give-up key.
     */
    private static void regrowth(List<HudGauges.Gauge> gauges) {
        if (Minecraft.getInstance().player == null || !holds(Resource.REGROWTH)) return;
        int regrowth = com.jayptucker.heroesevolved.network.ClientRegenerationState.regrowth();
        int color = regrowth >= 50 ? 0xFFFF5A64 : 0xFFD0303C;
        gauges.add(HudGauges.Gauge.ring(regrowth / 100F, color).middle(Integer.toString(regrowth)).label("REGROWTH").notches(0.5F));
        long down = com.jayptucker.heroesevolved.network.ClientRegenerationState.downedRemaining();
        if (down > 0) {
            int giveUp = com.jayptucker.heroesevolved.network.ClientRegenerationState.giveUp();
            int red = HudGauges.flash() ? 0xFFFF6A6A : 0xFFB03030;
            gauges.add(HudGauges.Gauge.ring(giveUp > 0 ? giveUp / 60F : 0, 0xFFFFD9A0).middle(HudGauges.clock(down), 0xFFFF6A6A).label("DOWN", red));
        } else {
            int recovery = com.jayptucker.heroesevolved.network.ClientRegenerationState.recoveryTicks();
            gauges.add(HudGauges.Gauge.ring(0, 0xFFFFD9A0).middle(HudGauges.clock(recovery), 0xFFFFD9A0).label("DOWN FOR"));
        }
    }

    /** Down on the ground and allowed to give up: how. */
    private static int downedHint(GuiGraphics guiGraphics, int y) {
        var mc = Minecraft.getInstance();
        if (!holds(Resource.REGROWTH) || com.jayptucker.heroesevolved.network.ClientRegenerationState.downedRemaining() <= 0
                || com.jayptucker.heroesevolved.network.ClientRegenerationState.giveUp() < 0) return y;
        guiGraphics.drawString(mc.font, Component.translatable("hud.heroesevolved.give_up", mc.options.keyShift.getTranslatedKeyMessage()),
                START_X, y, 0xFFB89A9A, true);
        return y + LINE_HEIGHT;
    }

    /** Flight: Momentum while in the air, and pips for the wheel's speed setting; the label names a maneuver under way. */
    private static void flight(List<HudGauges.Gauge> gauges) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !hasFlightSpeedControl()) return;
        int id = mc.player.getId();
        // The speed setting's ceiling follows the player's Power Level, as FlightService's does (an empath's too).
        int tier = ClientPowerState.level();
        int step = ClientFlightVisualState.speedStep(id), steps = com.jayptucker.heroesevolved.flight.FlightSpeedControl.maximumStep(tier) + 1;
        boolean flying = ClientFlightVisualState.isFlightEnabled(id) || ClientFlightVisualState.isDiving(id);
        int momentum = flying ? ClientFlightVisualState.momentum(id) : 0;
        int color = momentum >= 100 ? 0xFFFFFFFF : 0xFF8EDAF0;
        String maneuver = !flying ? null : ClientFlightVisualState.isCharging(id) ? "COILING"
                : ClientFlightVisualState.isDiving(id) ? "DIVING" : ClientFlightVisualState.isCycloneActive(id) ? "TEMPEST" : null;
        gauges.add(HudGauges.Gauge.ring(momentum / 100F, color).middle(flying ? Integer.toString(momentum) : "")
                .label(maneuver != null ? maneuver : "FLIGHT " + (step + 1), maneuver != null ? 0xFFCBEFF8 : HudGauges.LABEL)
                .pips(steps, step + 1, 0xFF8EDAF0));
    }

    /** A flight maneuver under way: how to steer or release it. */
    private static int flightHint(GuiGraphics guiGraphics, int y) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !hasFlightSpeedControl()) return y;
        int id = mc.player.getId();
        if (!ClientFlightVisualState.isFlightEnabled(id) && !ClientFlightVisualState.isDiving(id)) return y;
        String maneuver = ClientFlightVisualState.isCharging(id) ? "flight_charging"
                : ClientFlightVisualState.isDiving(id) ? "flight_diving"
                : ClientFlightVisualState.isCycloneActive(id) ? "flight_tempest" : null;
        if (maneuver == null) return y;
        guiGraphics.drawString(mc.font, Component.translatable("hud.heroesevolved." + maneuver), START_X, y, 0xFFCBEFF8, true);
        return y + LINE_HEIGHT;
    }

    private static boolean hasFlightSpeedControl() {
        return holds(Resource.FLIGHT);
    }

    private static boolean hasUnlockedAbility() {
        return ClientPowerState.getSnapshot().abilities().stream().anyMatch(
                ability -> ability.unlocked()
        );
    }
}
