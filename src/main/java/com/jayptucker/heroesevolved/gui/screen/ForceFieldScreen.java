package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.forcefield.FieldActions;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry;
import com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlockEntity.Doing;
import com.jayptucker.heroesevolved.network.FieldActionPayload;
import com.jayptucker.heroesevolved.network.FieldActionPayload.What;
import com.jayptucker.heroesevolved.network.FieldScreenPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A Force Field Generator's page: what it is doing, its battery and how long that lasts, how far out its wall stands, who may
 * walk through it, off and on, and what the next level gives and takes. Every press is a {@link FieldActionPayload}; the server
 * answers with the generator as it then is ({@link #told}).
 */
public final class ForceFieldScreen extends Screen {
    private static final int LIGHT = 0xFF8FF0DE, EDGE = 0xFF2E7F78, BACK = 0xF20A1216, WELL = 0x66000000, TEXT = 0xFFE4F2F0, MUTED = 0xFF93ABA9, DIM = 0xFF5D7270, WARN = 0xFFFFC46B, BAD = 0xFFFF8A73;
    private static final NumberFormat N = NumberFormat.getIntegerInstance(Locale.ROOT);

    private record Hit(int x, int y, int w, int h, Runnable press) {
        boolean on(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private FieldScreenPayload now;
    private final List<Hit> hits = new ArrayList<>();
    private int age;

    private ForceFieldScreen(FieldScreenPayload now) { super(Component.translatable("block.heroesevolved.force_field_generator")); this.now = now; }

    /** The server's word on one: opens its page, or brings it up to date. */
    public static void told(FieldScreenPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        boolean opens = payload.said().equals(FieldScreenPayload.OPENS);
        // (What was said of the last press stays until the next one. An answer that comes after the page was closed is let be.)
        if (mc.screen instanceof ForceFieldScreen open && open.now.at().equals(payload.at())) open.now = opens || payload.said().isEmpty() ? payload.saying(open.now.said()) : payload;
        else if (opens && mc.screen == null) mc.setScreen(new ForceFieldScreen(payload.saying("")));
    }

    @Override public void tick() {
        if (minecraft.player == null || !minecraft.player.isAlive() || !minecraft.player.canInteractWithBlock(now.at(), 4)) { onClose(); return; }
        if (++age % 10 == 0) send(What.LOOK, 0);
    }
    private void send(What what, int value) { PacketDistributor.sendToServer(new FieldActionPayload(now.at(), what, value)); }
    private void press(What what, int value) { now = now.saying(""); send(what, value); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float partial) {}

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        hits.clear();
        int w = Math.min(width - 8, 336), h = 224, x = (width - w) / 2, y = Math.max(2, (height - h) / 2), in = x + 12, room = w - 24;
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, EDGE);
        g.fill(x, y, x + w, y + h, BACK);
        g.fill(x, y, x + w, y + 1, LIGHT);

        // What it is, whose, and what it is doing.
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), in, y + 9, LIGHT, false);
        Component level = Component.translatable("force_field.heroesevolved.screen.level", now.level(), FieldGeometry.LEVELS);
        g.drawString(font, level, x + w - 12 - font.width(level), y + 9, TEXT, false);
        Doing doing = Doing.values()[Math.clamp(now.doing(), 0, Doing.values().length - 1)];
        Component state = switch (doing) {
            case BROKEN -> Component.translatable("force_field.heroesevolved.doing.broken", now.down() / 60, String.format(Locale.ROOT, "%02d", now.down() % 60));
            case REFUSED -> Component.translatable("force_field.heroesevolved.refused." + now.refused());
            default -> Component.translatable("force_field.heroesevolved.doing." + doing.name().toLowerCase(Locale.ROOT));
        };
        int row = lines(g, state, in, y + 23, room, 2, doing == Doing.UP ? LIGHT : doing == Doing.BROKEN || doing == Doing.REFUSED ? BAD : doing == Doing.OFF ? MUTED : WARN);

        // Its battery.
        row = Math.max(row + 3, y + 37);
        int cap = FieldGeometry.battery(now.level()), upkeep = FieldGeometry.upkeep(now.reach());
        g.fill(in, row, in + room, row + 9, WELL);
        int full = (int) ((room - 2) * (double) now.stored() / cap);
        g.fill(in + 1, row + 1, in + 1 + full, row + 8, 0xFF3FB9A8);
        g.fill(in + 1, row + 1, in + 1 + full, row + 3, LIGHT);
        g.drawString(font, Component.translatable("force_field.heroesevolved.screen.battery", N.format(now.stored()), N.format(cap)), in, row + 13, TEXT, false);
        long left = now.stored() / upkeep / 20;
        Component lasts = Component.translatable("force_field.heroesevolved.screen.lasts", left / 60, String.format(Locale.ROOT, "%02d", left % 60));
        g.drawString(font, lasts, in + room - font.width(lasts), row + 13, MUTED, false);

        // How far out: what each distance costs is under them.
        row += 28;
        g.drawString(font, Component.translatable("force_field.heroesevolved.screen.reach"), in, row, MUTED, false);
        Component costs = Component.translatable("force_field.heroesevolved.screen.costs", N.format(upkeep));
        g.drawString(font, costs, in + room - font.width(costs), row, TEXT, false);
        int each = (room - 4 * (FieldGeometry.LEVELS - 1)) / FieldGeometry.LEVELS;
        Component tip = null;
        for (int i = 1; i <= FieldGeometry.LEVELS; i++) {
            int at = i, bx = in + (i - 1) * (each + 4);
            boolean open = i <= now.level();
            if (button(g, bx, row + 11, each, 16, Component.literal(Integer.toString(FieldGeometry.radius(i))), open && now.mine(), i == now.reach(), mx, my, () -> press(What.REACH, at)))
                tip = open ? Component.translatable("force_field.heroesevolved.screen.reach.tip", FieldGeometry.radius(i), N.format(FieldGeometry.upkeep(i))) : Component.translatable("force_field.heroesevolved.screen.reach.locked", i);
        }

        // Who may walk through it, and off and on.
        row += 33;
        int half = (room - 4) / 2;
        if (button(g, in, row, half, 16, Component.translatable(now.anyone() ? "force_field.heroesevolved.screen.anyone" : "force_field.heroesevolved.screen.team"), now.mine(), false, mx, my, () -> press(What.ANYONE, now.anyone() ? 0 : 1)))
            tip = Component.translatable(now.anyone() ? "force_field.heroesevolved.screen.anyone.tip" : "force_field.heroesevolved.screen.team.tip");
        if (button(g, in + half + 4, row, room - half - 4, 16, Component.translatable(now.on() ? "force_field.heroesevolved.screen.on" : "force_field.heroesevolved.screen.off"), now.mine(), now.on(), mx, my, () -> press(What.ON, now.on() ? 0 : 1)))
            tip = Component.translatable("force_field.heroesevolved.screen.on.tip");

        // The next level.
        row += 22;
        g.fill(in, row, in + room, y + h - 24, WELL);
        if (now.level() >= FieldGeometry.LEVELS) lines(g, Component.translatable("force_field.heroesevolved.screen.highest"), in + 6, row + 6, room - 12, 3, TEXT);
        else {
            int next = now.level() + 1, coils = FieldGeometry.coils(next), has = coils();
            g.renderItem(new ItemStack(ModItems.FIELD_COIL.get()), in + 5, row + 5);
            Component fit = Component.translatable("force_field.heroesevolved.screen.fit", coils);
            int bw = Math.min(room / 2, font.width(fit) + 12);
            g.drawString(font, Component.translatable("force_field.heroesevolved.screen.next", next).withStyle(ChatFormatting.BOLD), in + 25, row + 5, LIGHT, false);
            Component have = Component.translatable("force_field.heroesevolved.screen.have", has, coils);
            g.drawString(font, have, in + 25, row + 15, has >= coils ? MUTED : WARN, false);
            if (button(g, in + room - bw - 5, row + 5, bw, 16, fit, now.mine() && (has >= coils || minecraft.player.isCreative()), true, mx, my, () -> press(What.UPGRADE, 0))) tip = null;
            lines(g, gives(next), in + 6, row + 27, room - 12, 3, TEXT);
        }

        // How the last press went, or what it is all for.
        Component foot = !now.said().isEmpty() ? FieldActions.said(now.said(), now.level()) : !now.mine() ? Component.translatable("force_field.heroesevolved.screen.not_yours", now.owner().isEmpty() ? "?" : now.owner())
                : Component.translatable("force_field.heroesevolved.screen.foot");
        lines(g, foot, in, y + h - 20, room, 2, now.said().equals("done") ? LIGHT : now.said().isEmpty() && now.mine() ? DIM : WARN);
        if (tip != null) g.renderTooltip(font, font.split(tip, 190), mx, my);
    }
    /** What level {@code next} gives that the one before it doesn't. */
    private static Component gives(int next) {
        var out = Component.translatable("force_field.heroesevolved.gives", FieldGeometry.radius(next), FieldGeometry.skins(next), FieldGeometry.battery(next) / 1_000_000, FieldGeometry.downMinutes(next));
        if (next == FieldGeometry.CLEAR) out.append(" ").append(Component.translatable("force_field.heroesevolved.gives.clear"));
        if (next == FieldGeometry.QUIET) out.append(" ").append(Component.translatable("force_field.heroesevolved.gives.quiet"));
        return out;
    }

    private int coils() {
        int n = 0;
        for (ItemStack s : minecraft.player.getInventory().items) if (s.is(ModItems.FIELD_COIL.get())) n += s.getCount();
        for (ItemStack s : minecraft.player.getInventory().offhand) if (s.is(ModItems.FIELD_COIL.get())) n += s.getCount();
        return n;
    }

    /** Text in at most {@code most} lines; returns where the next would go. */
    private int lines(GuiGraphics g, Component text, int x, int y, int room, int most, int colour) {
        List<FormattedCharSequence> all = font.split(text, room);
        for (int i = 0; i < Math.min(most, all.size()); i++) { g.drawString(font, all.get(i), x, y, colour, false); y += 10; }
        return y;
    }
    /** Returns whether the mouse is on it. */
    private boolean button(GuiGraphics g, int x, int y, int w, int h, Component label, boolean live, boolean picked, int mx, int my, Runnable press) {
        Hit hit = new Hit(x, y, w, h, press);
        boolean over = hit.on(mx, my);
        if (live) hits.add(hit);
        g.fill(x, y, x + w, y + h, !live ? picked ? 0xFF2A5753 : 0xFF263032 : over ? LIGHT : picked ? 0xFF5CD6C4 : EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, !live ? 0xFF10181A : over ? 0xFF1F5A54 : picked ? 0xFF1B4B47 : 0xFF14292A);
        int tw = font.width(label);
        g.drawString(font, label, x + Math.max(3, (w - tw) / 2), y + (h - 8) / 2, !live ? picked ? MUTED : DIM : TEXT, false);
        return over;
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) for (Hit hit : List.copyOf(hits)) if (hit.on(mx, my)) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            hit.press.run();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (super.keyPressed(key, scan, modifiers)) return true;
        if (!minecraft.options.keyInventory.matches(key, scan)) return false;
        onClose();
        return true;
    }
}
