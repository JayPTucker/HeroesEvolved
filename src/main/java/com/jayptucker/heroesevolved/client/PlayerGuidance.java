package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.guidance.GuidanceData;
import com.jayptucker.heroesevolved.guidance.GuidanceData.Hint;
import com.jayptucker.heroesevolved.gui.screen.GuideScreen;
import com.jayptucker.heroesevolved.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A small, non-modal field note. No queues of stale advice, repeated nags, or story overlays. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class PlayerGuidance {
    /** How long a field note stays up, counted while it is drawn: thirty seconds, shown as a bar draining under it. */
    public static final int NOTE_TICKS = 600;
    /** How long after a note goes before the next may come, on top of the ten calm seconds every note waits for. */
    private static final int QUIET_AFTER = 400;
    private static GuidanceData data = GuidanceData.empty();
    private static boolean known;
    private static boolean needsRest;
    private static int quietTicks, remaining;
    private static Hint current;

    private PlayerGuidance() {}
    public static void accept(GuidanceData next) { data = next; known = true; if (!next.enabled()) current = null; }
    public static boolean enabled() { return data.enabled(); }
    public static boolean known() { return known; }
    public static void toggle() {
        if (!known || Minecraft.getInstance().getConnection() == null) return;
        PacketDistributor.sendToServer(new GuidanceActionPayload(data.enabled() ? 1 : 2, -1));
        accept(data.enabled(!data.enabled()));
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        data = GuidanceData.empty(); known = false; needsRest = false; quietTicks = 0; remaining = 0; current = null; fell = false; dropping = 0;
    }

    /** When a new note may come: calm, on the ground, out of water, fire, danger and a hard fight, and {@link #shown}. */
    private static boolean calm(Minecraft mc) {
        return shown(mc) && mc.player.onGround() && !mc.player.isInWater() && !mc.player.isOnFire() && mc.player.hurtTime == 0
                && (!ClientStamina.known() || ClientStamina.calm());
    }

    /**
     * When a note that is up is drawn, and its time runs: not in scenes, menus, blackouts, other worlds or with F1. A
     * jump, a swim, a hit or a hard fight once hid it too, so it vanished on every jump and came back on landing
     * (Trello); those only stop a new note coming now.
     */
    private static boolean shown(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.screen == null && !mc.isPaused() && !mc.options.hideGui
                && (mc.level.dimension().equals(Level.OVERWORLD) || mc.level.dimension().equals(com.jayptucker.heroesevolved.newworld.NewWorld.WORLD)) && mc.player.isAlive() && !mc.player.isSpectator()
                && !mc.player.isSleeping() && TelepathyClient.role() == 0 && !DazeView.active()
                && !com.jayptucker.heroesevolved.gui.TimeIntroCaption.recent()
                && !ClientScreenTintState.blackedOut() && TempestCamera.shot(1) == null
                // A note that time holds you takes the top of the screen; a field note waits, its time with it.
                && !TimeHeldClient.showing() && !com.jayptucker.heroesevolved.client.SpentClient.showing()
                // It waits for a line said to them in passing too, which on a small screen would lie half behind it.
                && !com.jayptucker.heroesevolved.gui.screen.DialogueScreen.passingUp();
    }

    /** Whether a note is on screen now (for previews). */
    public static boolean showing() { return known && data.enabled() && current != null && shown(Minecraft.getInstance()); }

    /** The left edge and the foot of the card drawn this frame (0 with none up): Jade's box moves out from under it (compat/jade). */
    private static int cardLeft, cardBottom;
    public static int cardLeft() { return cardLeft; }
    public static int cardBottom() { return cardBottom; }

    /** How much of the note's time is left, 1 to 0 (0 with none up). */
    public static float left() { return current == null ? 0 : remaining / (float) NOTE_TICKS; }

    /** Whether this player has come down hard since they joined; and, on a long way down, the ticks left in which its blow would come. */
    private static boolean fell;
    private static int dropping;

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        // The blow comes a moment after the ground does.
        if (mc.player != null && mc.player.fallDistance > 5) dropping = 10;
        else if (dropping > 0 && mc.player != null && mc.player.onGround()) { dropping--; fell |= mc.player.hurtTime > 0; }
        if (known && ClientStamina.known() && ClientStamina.maximum() > 0
                && ClientStamina.stamina() < ClientStamina.maximum() * .2F) needsRest = true;
        if (!known || !data.enabled()) return;
        if (current != null) {
            // Its thirty seconds run only while it is drawn, so a menu or a scene doesn't eat them.
            if (shown(mc) && --remaining <= 0) current = null;
            return;
        }
        if (!calm(mc) || ++quietTicks < 200) return;
        Hint hint = choose(mc);
        if (hint == null) return;
        // Ten calm seconds before the first note; thirty quiet ones after each before the next.
        current = hint; remaining = NOTE_TICKS; quietTicks = -QUIET_AFTER;
    }

    private static Hint choose(Minecraft mc) {
        // Contextual blockers take priority over general introductions.
        boolean portal = mc.hitResult instanceof BlockHitResult hit
                && mc.level.getBlockState(hit.getBlockPos()).is(Blocks.END_PORTAL_FRAME)
                || mc.level.getBlockState(mc.player.blockPosition().below()).is(Blocks.END_PORTAL_FRAME);
        boolean awake = ClientPowerState.getSnapshot().abilities().stream().anyMatch(a -> a.unlocked());
        boolean walks = ClientPowerState.holds(com.jayptucker.heroesevolved.ability.PowerResources.Resource.SHARDS);
        return data.next(new GuidanceData.Context(portal, awake, needsRest, ClientDistress.any(),
                ClientSkillTreeState.get().awakened(), FightingStyleClient.styled() && !com.jayptucker.heroesevolved.combat.Fists.blocksStrikes(mc.player.getMainHandItem()),
                ClientLoadout.known() && ClientLoadout.get().level() >= 19 && !ClientLoadout.get().evolved(),
                ClientTeam.known() && !ClientTeam.get().onTeam() && mc.level.players().stream()
                        .anyMatch(other -> other != mc.player && !other.isSpectator() && other.distanceToSqr(mc.player) < 24 * 24),
                // A coat (or armour) that has opened but isn't on a key yet: gifts appear nowhere else.
                ClientLoadout.known() && ClientLoadout.get().entries().stream().anyMatch(e -> e.unlocked()
                        && (e.actionKey().endsWith("_imbue") || e.actionKey().endsWith("_armor"))
                        && ClientLoadout.keyOf(e.actionKey()) == 0),
                // A class can be chosen (from awakening, before any skill): the Build page's corners and the Super.
                ClientLoadout.known(),
                // Dodges, rolls and the backflip on Movement (Left Alt) with a direction.
                FightingStyleClient.styled() || ClientPowerState.holds(com.jayptucker.heroesevolved.ability.PowerResources.Resource.FLIGHT),
                walks && ClientSeams.all().stream().anyMatch(s -> s.land == mc.player.getId()),
                walks && ClientLoadout.known() && ClientLoadout.get().level() >= com.jayptucker.heroesevolved.worldwalking.BrokenBlade.LEVEL
                        && mc.player.getInventory().contains(com.jayptucker.heroesevolved.worldwalking.Hilt::is),
                ownNotes(mc)));
    }

    /** The new world's notes, and the new powers' own, whose moment has come. */
    private static java.util.Set<Hint> ownNotes(Minecraft mc) {
        java.util.Set<Hint> due = java.util.EnumSet.noneOf(Hint.class);
        if (mc.level.dimension() == com.jayptucker.heroesevolved.newworld.NewWorld.WORLD) {
            due.add(Hint.LANDING);
            if (com.jayptucker.heroesevolved.client.town.FirstTownClient.inTown()) due.add(Hint.FIRST_TOWN);
            for (var e : mc.level.entitiesForRendering()) if (e instanceof com.jayptucker.heroesevolved.dungeon.EndbornEntity tall && tall.isAlive()
                    && tall.distanceToSqr(mc.player) < 40 * 40 && mc.player.hasLineOfSight(tall)) { due.add(Hint.TALL_ONES); break; }
        }
        if (com.jayptucker.heroesevolved.helix.Totality.ready(mc.player)) due.add(Hint.TOTALITY);
        // (In the sky's own ring, not somebody's armour's.)
        if (com.jayptucker.heroesevolved.events.Ringlight.lit(mc.player) && com.jayptucker.heroesevolved.network.ClientEclipseState.ringUp()) due.add(Hint.RINGLIT);
        int me = mc.player.getId();
        if (!com.jayptucker.heroesevolved.network.ClientRelicsWorn.forKey(mc.player).isEmpty()) due.add(Hint.RELIC);
        if (ClientReserves.get(me, "redshift") instanceof ClientReserves.Held light && light.amount >= 2) due.add(Hint.LATE_LIGHT);
        if (ClientReserves.get(me, "heavyweight") instanceof ClientReserves.Held load && load.away >= 1) {
            due.add(Hint.LOAD);
            if (load.away >= load.capacity && !load.surging()) due.add(Hint.ONE_MORE);
        }
        // A Shade standing where they throw a shadow; an Overgrowth with something of theirs in blossom; an Entropy with somebody's place gone old in front of them.
        if (ClientPowerState.holds(com.jayptucker.heroesevolved.ability.PowerResources.Resource.UMBRA) && com.jayptucker.heroesevolved.shade.Shadows.fall(mc.player).lies()) due.add(Hint.SHADOWS);
        if (ClientPlants.all().stream().anyMatch(g -> g.owner == me && !g.gone() && g.kind().blossoms && g.growth() >= com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.RIPE)) due.add(Hint.RIPE);
        if (ClientReserves.get(me, "mirage") != null && ClientLies.all().stream().anyMatch(l -> l.mine() && !l.gone() && l.trueFor(0) < 0 && l.belief(1) >= 2)) due.add(Hint.BELIEF);
        if (ClientReserves.get(me, "entropy") != null && ClientAged.all().stream().anyMatch(b -> !b.worn && b.coming()
                && java.util.Arrays.stream(b.state).anyMatch(s -> s == com.jayptucker.heroesevolved.entropy.Places.OLD))) due.add(Hint.OLD_THINGS);
        // Space-Time: a second on the dial, a cut of theirs in the air, and the dial full with the sword to spend it.
        if (ClientReserves.get(me, "time_manipulation") instanceof ClientReserves.Held dial) {
            if (dial.amount >= 1 && !dial.surging()) due.add(Hint.SECONDS);
            if (dial.glow >= 1 && !dial.surging() && mc.player.getMainHandItem().getItem() instanceof com.jayptucker.heroesevolved.item.HiroSwordItem) due.add(Hint.THIRTEENTH);
        }
        if (ClientCuts.all().stream().anyMatch(cut -> cut.owner == me && cut.landed < 0 && cut.gone < 0)) due.add(Hint.HANGING);
        if (DuplicationClient.count() > 1) due.add(Hint.SELVES);
        // An electrokinetic with a foe on their line, and anybody on a foe's; a Vibe with somebody's ring in front of them, or just down from a fall.
        for (ClientCircuits.Line line : ClientCircuits.lines()) {
            if (line.owner == me) { if (!line.posts.isEmpty()) due.add(Hint.CIRCUIT); }
            else if (line.posts.stream().anyMatch(post -> post.entity == me && !post.friend)) due.add(Hint.THEIR_LINE);
        }
        if (ClientReserves.get(me, "vibe") != null) {
            if (ClientBeats.all().stream().anyMatch(b -> b.entity != me)) due.add(Hint.BEAT);
            if (fell) due.add(Hint.FELL);
        }
        // Two that do something together, on one side and near each other.
        for (var power : com.jayptucker.heroesevolved.newpower.NewPowers.all()) if (ClientReserves.get(me, power.getPath()) != null)
            for (var other : mc.level.players()) if (other != mc.player && !other.isSpectator() && other.distanceToSqr(mc.player) < 24 * 24
                    && (ClientTeam.ally(other.getUUID()) || other.isAlliedTo(mc.player))
                    && com.jayptucker.heroesevolved.newpower.NewPowers.all().stream().anyMatch(t -> com.jayptucker.heroesevolved.newpower.Together.meet(power.getPath(), t.getPath()) && ClientReserves.get(other.getId(), t.getPath()) != null)) due.add(Hint.TOGETHER);
        return due;
    }

    /** Also used by the render-only preview to photograph the exact in-game card, its time full. */
    public static void draw(GuiGraphics g, Hint hint) { draw(g, hint, 1); }

    /** The card, with a bar along its foot showing how much of its time is {@code left} (1 to 0). */
    public static void draw(GuiGraphics g, Hint hint, float left) {
        Minecraft mc = Minecraft.getInstance();
        int width = Math.min(240, g.guiWidth() - 16), x = g.guiWidth() - width - 8, y = 8;
        // (Its key is nobody else's, so it is no part of the Guide's own words.)
        var own = hint == Hint.TOTALITY ? com.jayptucker.heroesevolved.input.ModKeyMappings.TOTALITY : hint == Hint.RELIC ? com.jayptucker.heroesevolved.input.ModKeyMappings.RELIC : null;
        var lines = mc.font.split(own != null ? net.minecraft.network.chat.Component.translatable(hint.key(), GuideScreen.key(own))
                : GuideScreen.text(hint.key(mc.level != null && com.jayptucker.heroesevolved.newworld.NewWorld.is(mc.level))), width - 18);
        // A note with no chapter can't promise "more in the book"; it only says where tips are turned off.
        var footer = mc.font.split(GuideScreen.text(hint.topic == null ? "guide.heroesevolved.more_off" : "guide.heroesevolved.more"), width - 18);
        int height = 34 + (lines.size() + footer.size()) * 10;
        cardLeft = x; cardBottom = y + height;
        g.fill(x, y, x + width, y + height, 0xF018100C);
        g.fill(x, y, x + 2, y + height, 0xFFF2D27A);
        Component title = Component.translatable("guide.heroesevolved.note");
        if (hint.topic != null) title = title.copy().append(" · ").append(Component.translatable("guide.heroesevolved." + hint.topic + ".title"));
        g.drawString(mc.font, title, x + 9, y + 7, 0xFFF2D27A, false);
        int lineY = y + 21;
        for (var line : lines) { g.drawString(mc.font, line, x + 9, lineY, 0xFFEDE3D6, false); lineY += 10; }
        for (var line : footer) { g.drawString(mc.font, line, x + 9, lineY + 5, 0xFFB8A99A, false); lineY += 10; }
        // Its time: a thin track along the foot, the gold draining from the right as the thirty seconds run out.
        int barX = x + 9, barWidth = width - 18, barY = y + height - 6;
        g.fill(barX, barY, barX + barWidth, barY + 2, 0x40F2D27A);
        g.fill(barX, barY, barX + Math.round(barWidth * Math.max(0, Math.min(1, left))), barY + 2, 0xFFF2D27A);
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Layers {
        @SubscribeEvent public static void register(RegisterGuiLayersEvent e) {
            e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "field_notes"), (g, delta) -> {
                cardLeft = cardBottom = 0;
                if (known && data.enabled() && current != null && shown(Minecraft.getInstance())) {
                    draw(g, current, (remaining - delta.getGameTimeDeltaPartialTick(false)) / NOTE_TICKS);
                    // Only a rendered note is a receipt; menus, hidden HUDs and canceled layers cannot consume it.
                    if (!data.hasSeen(current)) {
                        data = data.mark(current);
                        PacketDistributor.sendToServer(new GuidanceActionPayload(0, current.id));
                    }
                }
            });
        }
    }
}
