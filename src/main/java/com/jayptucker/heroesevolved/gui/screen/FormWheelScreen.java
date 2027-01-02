package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.network.FormLibraryPayload;
import com.jayptucker.heroesevolved.network.MorphChoicePayload;
import com.jayptucker.heroesevolved.client.MorphClient;
import com.jayptucker.heroesevolved.shapeshift.PartKind;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Shapeshifting's form wheel, opened by Shift + Morph: every remembered shape round the cursor, each drawn as a small
 * turning model of the creature, with the places still empty after them. Click a shape to take it, click the centre
 * to go back to your own body, or press Escape to leave things as they are. Four more tabs along the top are the four parts:
 * every creature you've met who has one, and a click puts it on that key. Drawn in the power's clay, seam and horn.
 */
public final class FormWheelScreen extends Screen {
    /** The wheel's radii, fitted to the screen so its labels never fall off the top or bottom. */
    private int inner = 40, outer = 112;
    private static final int SEGMENT = 0xB03A2A24, HOVER = 0xE0935C45, EMPTY = 0x80181210, HORN = 0xFFE8D8B4;
    private static final int TEXT = 0xFFF1ECE2, MUTED = 0xFFB8A596;
    /** How many creatures a part's wheel shows at once; the wheel turns to the rest. */
    private static final int PAGE = 12;

    /** One place on the wheel: a remembered form, or an empty place; and on a part's wheel, what kind of part it gives. */
    private record Place(@Nullable ShapeshiftForm form, @Nullable PartKind kind) {
        String id() { return form == null ? "" : form.key(); }
    }

    private final FormLibraryPayload library;
    private final List<Place> places = new ArrayList<>();
    private final Map<String, LivingEntity> models = new HashMap<>();
    /** Set by the preview fixture: stays open with this place hovered (-2 is the centre). */
    private int pinned = -1;
    /** Which tab: all of you, or one of the four parts; and how far round its wheel is. */
    private @Nullable PartKind.Slot tab;
    private int page;
    private final String[] chosen = new String[PartKind.Slot.ALL.length];

    public FormWheelScreen(FormLibraryPayload library) {
        super(Component.translatable("screen.heroesevolved.form_wheel"));
        this.library = library;
        for (var part : library.parts()) if (part.chosen()) chosen[part.slot()] = part.form().key();
        fill();
    }
    /** Everything on this tab. */
    private void fill() {
        places.clear();
        if (tab == null) {
            for (ShapeshiftForm form : library.forms()) places.add(new Place(form, null));
            for (int i = places.size(); i < library.capacity(); i++) places.add(new Place(null, null));
        } else {
            List<Place> all = new ArrayList<>();
            for (var part : library.parts()) if (part.slot() == tab.ordinal()) all.add(new Place(part.form(), PartKind.ALL[part.kind()]));
            // Like with like: all the clubs, then the claws.
            all.sort(java.util.Comparator.comparing(p -> p.kind));
            page = Math.floorMod(page, Math.max(1, (all.size() + PAGE - 1) / PAGE));
            places.addAll(all.subList(Math.min(all.size(), page * PAGE), Math.min(all.size(), (page + 1) * PAGE)));
        }
        if (places.isEmpty()) places.add(new Place(null, null));
    }
    private int pages() { return tab == null ? 1 : (int) Math.max(1, (library.parts().stream().filter(p -> p.slot() == tab.ordinal()).count() + PAGE - 1) / PAGE); }
    /** The preview's hand: shows one tab. */
    public FormWheelScreen tab(@Nullable PartKind.Slot slot) { tab = slot; page = 0; fill(); return this; }
    private String current() { return tab == null ? library.current() : chosen[tab.ordinal()] == null ? "-" : chosen[tab.ordinal()]; }
    private static int tabWidth() { return 58; }
    private int tabAt(double x, double y) {
        int top = height / 2 - outer - 54, left = width / 2 - tabWidth() * 5 / 2;
        return y < top || y > top + 16 || x < left || x >= left + tabWidth() * 5 ? -1 : (int) ((x - left) / tabWidth());
    }
    private void tabs(GuiGraphics g, int mouseX, int mouseY) {
        int top = height / 2 - outer - 54, left = width / 2 - tabWidth() * 5 / 2, over = tabAt(mouseX, mouseY);
        for (int i = 0; i < 5; i++) {
            boolean on = i == (tab == null ? 0 : tab.ordinal() + 1);
            g.fill(left + i * tabWidth() + 1, top, left + (i + 1) * tabWidth() - 1, top + 16, on ? HOVER : i == over ? 0xD0644034 : SEGMENT);
            g.fill(left + i * tabWidth() + 1, top + 15, left + (i + 1) * tabWidth() - 1, top + 16, on ? HORN : 0x60E8D8B4);
            String name = Component.translatable("screen.heroesevolved.form_wheel." + (i == 0 ? "whole" : PartKind.Slot.ALL[i - 1].key())).getString();
            centred(g, name, left + i * tabWidth() + tabWidth() / 2, top + 4, on ? TEXT : MUTED);
        }
    }

    public static void open(FormLibraryPayload library) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && (mc.screen == null || mc.screen instanceof FormWheelScreen)) mc.setScreen(new FormWheelScreen(library));
    }

    public FormWheelScreen pin(int place) { pinned = place; return this; }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        super.init();
        outer = Math.max(56, Math.min(112, height / 2 - 60));
        inner = Math.round(outer * .36F);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 0x30000000, 0x58000000);
    }

    /** The place under the cursor: an index, -2 for the centre, or -1 for nothing. */
    private int hovered(double mouseX, double mouseY) {
        int n = places.size();
        double dx = mouseX - width / 2.0, dy = mouseY - height / 2.0, d2 = dx * dx + dy * dy;
        if (d2 < (inner - 4) * (inner - 4)) return -2;
        if (d2 > (outer + 30) * (outer + 30)) return -1;
        double angle = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / n;
        angle = (angle % (Math.PI * 2) + Math.PI * 2) % (Math.PI * 2);
        return Math.min(n - 1, (int) (angle / (Math.PI * 2 / n)));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int cx = width / 2, cy = height / 2, n = places.size();
        int hover = pinned != -1 ? pinned : hovered(mouseX, mouseY);
        double span = Math.PI * 2 / n;
        float clock = (minecraft.level == null ? 0 : minecraft.level.getGameTime() % 24000) + partialTick;
        float pulse = .5F + .5F * Mth.sin(clock * .2F);

        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        for (int i = 0; i < n; i++) {
            Place place = places.get(i);
            double from = -Math.PI / 2 - span / 2 + i * span + .025, to = from + span - .05;
            boolean filled = place.form != null, worn = filled && place.id().equals(current());
            int grow = i == hover && filled ? 6 : 0;
            sector(buffer, pose, cx, cy, inner, outer + grow, from, to, !filled ? EMPTY : i == hover ? HOVER : SEGMENT);
            if (filled) {
                // A brass rim, like a plate's underside; the worn form's rim breathes.
                int alpha = worn ? (int) (170 + 85 * pulse) : i == hover ? 230 : 120;
                sector(buffer, pose, cx, cy, outer + grow - (worn ? 5 : 3), outer + grow, from, to, alpha << 24 | 0xE8D8B4);
            }
        }
        boolean ownBody = current().isEmpty();
        sector(buffer, pose, cx, cy, 0, inner - 6, 0, Math.PI * 2, hover == -2 ? HOVER : SEGMENT);
        sector(buffer, pose, cx, cy, inner - 6, inner - 3, 0, Math.PI * 2, ownBody ? (int) (170 + 85 * pulse) << 24 | 0xE8D8B4 : 0x90C29A5E);
        graphics.flush();

        for (int i = 0; i < n; i++) {
            Place place = places.get(i);
            double mid = -Math.PI / 2 + i * span;
            int radius = (inner + outer) / 2 + 4 + (i == hover ? 3 : 0);
            int x = cx + (int) Math.round(Math.cos(mid) * radius), y = cy + (int) Math.round(Math.sin(mid) * radius);
            if (place.form == null) { centred(graphics, "·", x, y - 4, MUTED); continue; }
            if (place.form.isBlock()) { block(graphics, place.form, x, y, i == hover ? 1.9F : 1.5F); continue; }
            LivingEntity model = model(place.form);
            if (model != null) creature(graphics, model, x, y, i == hover ? 30 : 24, i == hover ? clock * 4 : 25);
        }
        if (tab == null) centred(graphics, "You", cx, cy - 4, ownBody ? HORN : TEXT);
        else {
            centred(graphics, Component.translatable("screen.heroesevolved.form_wheel." + tab.key()).getString(), cx, cy - (pages() > 1 ? 9 : 4), HORN);
            if (pages() > 1) centred(graphics, page + 1 + " / " + pages(), cx, cy + 3, MUTED);
        }
        tabs(graphics, mouseX, mouseY);

        if (hover >= 0 && places.get(hover).form != null) {
            Place place = places.get(hover);
            String name = place.form.name();
            centred(graphics, name, cx, cy - outer - 26, TEXT);
            boolean mine = place.id().equals(current());
            if (place.kind == null) centred(graphics, mine ? "Wearing" : "Click to take this shape", cx, cy - outer - 15, mine ? HORN : MUTED);
            else centred(graphics, Component.translatable("screen.heroesevolved.form_wheel.kind." + place.kind.key()).getString(), cx, cy - outer - 15, mine ? HORN : MUTED);
        } else if (hover >= 0 && tab != null) {
            centred(graphics, Component.translatable("screen.heroesevolved.form_wheel.nobody").getString(), cx, cy - outer - 20, MUTED);
        } else if (hover == -2 && tab != null) {
            centred(graphics, Component.translatable("screen.heroesevolved.form_wheel.pick").getString(), cx, cy - outer - 20, TEXT);
        } else if (hover >= 0) {
            centred(graphics, "Study a creature or a block to remember its shape", cx, cy - outer - 20, MUTED);
        } else if (hover == -2) {
            centred(graphics, ownBody ? "Your own body" : "Click to go back to your own body", cx, cy - outer - 20, ownBody ? HORN : TEXT);
        }
        int remembered = (int) places.stream().filter(p -> p.form != null).count();
        centred(graphics, tab == null ? "Level " + library.level() + "  ·  Remembered " + remembered + " of " + library.capacity()
                : Component.translatable("screen.heroesevolved.form_wheel.met", library.parts().stream().filter(p -> p.slot() == tab.ordinal()).count()).getString(), cx, cy + outer + 16, TEXT);
        centred(graphics, tab == null ? "Click a shape  ·  the centre for yourself  ·  Tab for your parts" : Component.translatable("screen.heroesevolved.form_wheel.hint").getString(), cx, cy + outer + 28, MUTED);
    }

    /** A cached, unspawned example of a form to draw on the wheel. */
    private @Nullable LivingEntity model(ShapeshiftForm form) {
        if (minecraft.level == null) return null;
        return models.computeIfAbsent(form.key(), key -> {
            if (form.person()) return MorphClient.person(minecraft.level, form.personOrNull());
            return MorphClient.creature(minecraft.level, form);
        });
    }

    /** A block's shape on the wheel: the block as its item draws it, enlarged. */
    private static void block(GuiGraphics graphics, ShapeshiftForm form, int x, int y, float scale) {
        var stack = new net.minecraft.world.item.ItemStack(form.blockOrNull().getBlock());
        if (stack.isEmpty()) return;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 100);
        graphics.pose().scale(scale, scale, 1);
        graphics.renderItem(stack, -8, -8);
        graphics.pose().popPose();
    }

    /** A small model of the creature, sized to fit {@code size} pixels and turned to {@code yaw}. */
    private static void creature(GuiGraphics graphics, LivingEntity model, int x, int y, int size, float yaw) {
        float extent = Math.max(model.getBbHeight(), model.getBbWidth() * 1.2F);
        float scale = size / Math.max(.4F, extent);
        model.yBodyRot = model.yBodyRotO = 180 + yaw;
        model.setYRot(180 + yaw);
        model.yHeadRot = model.yHeadRotO = 180 + yaw;
        model.setXRot(0);
        Quaternionf pose = new Quaternionf().rotateZ(Mth.PI).mul(new Quaternionf().rotateX(-12 * Mth.DEG_TO_RAD));
        Careful.layers(() -> InventoryScreen.renderEntityInInventory(graphics, x, y, scale, new Vector3f(0, model.getBbHeight() / 2, 0), pose, null, model));
    }

    private void centred(GuiGraphics graphics, String text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, true);
    }

    private static void sector(VertexConsumer buffer, Matrix4f pose, int cx, int cy, int inner, int outer,
                               double from, double to, int color) {
        int steps = Math.max(1, (int) Math.ceil((to - from) / .08));
        for (int s = 0; s < steps; s++) {
            double a0 = from + (to - from) * s / steps, a1 = from + (to - from) * (s + 1) / steps;
            float c0 = Mth.cos((float) a0), s0 = Mth.sin((float) a0), c1 = Mth.cos((float) a1), s1 = Mth.sin((float) a1);
            buffer.addVertex(pose, cx + c0 * inner, cy + s0 * inner, 0).setColor(color);
            buffer.addVertex(pose, cx + c1 * inner, cy + s1 * inner, 0).setColor(color);
            buffer.addVertex(pose, cx + c1 * outer, cy + s1 * outer, 0).setColor(color);
            buffer.addVertex(pose, cx + c0 * outer, cy + s0 * outer, 0).setColor(color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseClicked(mouseX, mouseY, button);
        int t = tabAt(mouseX, mouseY);
        if (t >= 0) { tab(t == 0 ? null : PartKind.Slot.ALL[t - 1]); return true; }
        int index = hovered(mouseX, mouseY);
        if (index == -2 && tab != null) { page++; fill(); return true; }
        if (index >= 0 && tab != null) {
            Place place = places.get(index);
            if (place.form == null) return true;
            chosen[tab.ordinal()] = place.id();
            PacketDistributor.sendToServer(new MorphChoicePayload(tab.key() + "|" + place.id()));
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, 1.2F));
            return true;
        }
        if (index == -2) {
            if (!library.current().isEmpty()) PacketDistributor.sendToServer(new MorphChoicePayload(""));
            onClose();
        } else if (index >= 0) {
            Place place = places.get(index);
            if (place.form == null) return true;
            if (!place.id().equals(library.current())) PacketDistributor.sendToServer(new MorphChoicePayload(place.id()));
            onClose();
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (pages() > 1) page -= (int) Math.signum(scrollY); else turn(scrollY < 0 ? 1 : -1);
        fill();
        return true;
    }
    private void turn(int by) { int i = Math.floorMod((tab == null ? 0 : tab.ordinal() + 1) + by, 5); tab(i == 0 ? null : PartKind.Slot.ALL[i - 1]); }
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_TAB) { turn(hasShiftDown() ? -1 : 1); return true; }
        return super.keyPressed(key, scan, modifiers);
    }
}
