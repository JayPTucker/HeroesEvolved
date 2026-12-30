package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.ClientMimicMemory;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.MimicChoicePayload;
import com.jayptucker.heroesevolved.network.MimicMemoryPayload;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Empathic Mimicry's memory wheel: you in the middle, and everybody you remember round you. Whoever you're near sits at
 * the top; the ones you've kept follow, then the empty places still to fill, then the Level that opens the next. Hold the memory
 * key, flick toward somebody and let go to be them; let go in the middle to be yourself. Right-click one you've kept (or an empty place) to
 * keep whoever you're near there instead, which is how a full memory takes someone new; Shift + right-click to let one go. Each
 * shows their power, the face (or kind) of whoever it came from, and a rim in that power's colour.
 * From Level 10 the wheel also lists everyone with a power within 20 blocks: release on one to keep theirs by choice.
 * Opened by I Remember You ({@link #remembering}), it's everybody you ever learned from instead, and a click chooses.
 */
public final class MemoryWheelScreen extends Screen {
    private static final int INNER = 38, OUTER = 104;
    private static final int SEGMENT = 0xB0181410, HOVER = 0xE0403018, EMPTY = 0x90101010, GOLD = 0xFFE8C27A;
    private static final int TEXT = 0xFFFFF4E0, MUTED = 0xFFA89A88;

    /** One place on the wheel: a carried set, or an empty place with a reason ({@code room}: one that can be filled now). */
    private record Place(MimicMemoryPayload.Slot slot, int index, String empty, boolean room, MimicMemoryPayload.Other other) {
        Place(MimicMemoryPayload.Slot slot, int index, String empty) { this(slot, index, empty, false, null); }
        Place(MimicMemoryPayload.Slot slot, int index, String empty, boolean room) { this(slot, index, empty, room, null); }
    }

    private final List<Place> places = new ArrayList<>();
    private final MimicMemoryPayload memory;
    private boolean done;
    /** Everybody they ever met is on it, for I Remember You: no key is down, so it stays until they click. */
    private final boolean remembering;
    /** Set by the preview fixture: stays open with this place hovered, or the middle (-2). */
    private int pinned = -1;

    public MemoryWheelScreen() {
        super(Component.translatable("screen.heroesevolved.memory_wheel"));
        memory = ClientMimicMemory.get();
        remembering = memory.others().stream().anyMatch(MimicMemoryPayload.Other::recall);
        if (remembering) { for (MimicMemoryPayload.Other other : memory.others()) places.add(new Place(null, -1, null, false, other)); return; }
        if (near() == null) places.add(new Place(null, -1, "Stand near someone with a power"));
        for (int i = 0; i < memory.slots().size(); i++) places.add(new Place(memory.slots().get(i), i, null));
        int kept = (int) memory.slots().stream().filter(MimicMemoryPayload.Slot::kept).count();
        for (int i = kept; i < memory.capacity(); i++)
            places.add(new Place(null, memory.slots().size(), near() != null ? "Right-click to keep " + powerName(near()) + " here"
                    : "Touch someone to keep their power", true));
        int next = com.jayptucker.heroesevolved.mimicry.MimicryService.nextKeepLevel(memory.level());
        if (next > 0) places.add(new Place(null, -1, (memory.capacity() == 0 ? "Keep a power at Level " : "Keep another at Level ") + next));
        // Level 10: whoever is near, to keep by choice.
        for (MimicMemoryPayload.Other other : memory.others()) places.add(new Place(null, -1, null, false, other));
    }

    /** The set the empath is near (not kept), or null. */
    private MimicMemoryPayload.Slot near() {
        return !memory.slots().isEmpty() && !memory.slots().getFirst().kept() ? memory.slots().getFirst() : null;
    }

    private static String powerName(MimicMemoryPayload.Slot slot) {
        return Component.translatable("ability.heroesevolved." + slot.power()).getString();
    }

    public MemoryWheelScreen pin(int place) { pinned = place; return this; }

    /** Whether the local player is an Empathic Mimic. */
    public static boolean isMimic() {
        return ClientPowerState.getSnapshot().abilities().stream()
                .anyMatch(a -> a.unlocked() && a.abilityId().getPath().equals("empathic_mimicry"));
    }

    /** A tap of the memory key: between you, and whoever you were last. */
    public static void swap() { PacketDistributor.sendToServer(new MimicChoicePayload(0, MimicChoicePayload.SWAP)); }
    private boolean yourself() { return memory.being().isEmpty(); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fillGradient(0, 0, width, height, 0x30000000, 0x58000000);
    }

    private int hovered(double mouseX, double mouseY) {
        int n = places.size();
        double dx = mouseX - width / 2.0, dy = mouseY - middleY();
        if (n == 0 || dx * dx + dy * dy < INNER * INNER * .5) return -1;
        double angle = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / n;
        angle = (angle % (Math.PI * 2) + Math.PI * 2) % (Math.PI * 2);
        return Math.min(n - 1, (int) (angle / (Math.PI * 2 / n)));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int cx = width / 2, cy = middleY(), n = places.size();
        int hover = pinned == -2 ? -1 : pinned >= 0 ? pinned : hovered(mouseX, mouseY);
        double span = Math.PI * 2 / Math.max(1, n);
        float pulse = .5F + .5F * Mth.sin((minecraft.level == null ? 0 : minecraft.level.getGameTime() % 24000 + partialTick) * .2F);

        Matrix4f pose = graphics.pose().last().pose();
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        for (int i = 0; i < n; i++) {
            Place place = places.get(i);
            double from = -Math.PI / 2 - span / 2 + i * span + .03, to = from + span - .06;
            boolean filled = place.slot != null || place.other != null, selected = place.slot != null && place.index == memory.selected() && !memory.lentOn();
            int grow = i == hover && filled ? 6 : 0;
            sector(buffer, pose, cx, cy, INNER, OUTER + grow, from, to, !filled ? EMPTY : i == hover ? HOVER : SEGMENT);
            if (filled) {
                // The rim takes the borrowed power's colour; the channeled set's rim breathes. An offer's rim is thin.
                int tint = MimicColors.color(place.slot != null ? place.slot.power() : place.other.power());
                if (place.other != null) { sector(buffer, pose, cx, cy, OUTER + grow - 2, OUTER + grow, from, to, 0x90000000 | tint); continue; }
                int alpha = selected ? (int) (170 + 85 * pulse) : i == hover ? 230 : 150;
                sector(buffer, pose, cx, cy, OUTER + grow - (selected ? 5 : 3), OUTER + grow, from, to, alpha << 24 | tint);
                if (selected) sector(buffer, pose, cx, cy, INNER, INNER + 3, from, to, 0xFF000000 | 0xE8C27A);
            }
        }
        // You, in the middle: ringed as they are, and it beats while you're nobody else.
        boolean mine = yourself(), middle = hover < 0;
        if (middle) sector(buffer, pose, cx, cy, 0, INNER - 4, 0, Math.PI * 2, 0x60403018);
        sector(buffer, pose, cx, cy, INNER - (mine ? 6 : 4), INNER - 1, 0, Math.PI * 2, (mine ? (int) (170 + 85 * pulse) : middle ? 230 : 144) << 24 | 0xE8C27A);
        graphics.flush();

        for (int i = 0; i < n; i++) {
            Place place = places.get(i);
            double mid = -Math.PI / 2 + i * span;
            int radius = (INNER + OUTER) / 2 + (i == hover ? 3 : 0);
            int x = cx + (int) Math.round(Math.cos(mid) * radius), y = cy + (int) Math.round(Math.sin(mid) * radius);
            if (place.other != null) {
                graphics.renderItem(PowerIcons.emblem(place.other.power()), x - 8, y - 14);
                centred(graphics, place.other.recall() ? "Be them" : "Pick", x, y + 4, GOLD);
                continue;
            }
            if (place.slot == null) {
                centred(graphics, "·", x, y - 4, MUTED);
                continue;
            }
            graphics.renderItem(PowerIcons.emblem(place.slot.power()), x - 8, y - 14);
            face(graphics, place.slot, x - 6, y + 3);
            if (!place.slot.kept()) centred(graphics, "Near", x, y - 24, GOLD);
        }

        if (hover >= 0) {
            Place place = places.get(hover);
            if (place.other != null) {
                MimicMemoryPayload.Other other = place.other;
                centred(graphics, Component.translatable("ability.heroesevolved." + other.power()).getString(), cx, cy - 18, TEXT);
                centred(graphics, other.recall() ? "from a long time ago" : "from " + (other.name().isEmpty() ? "someone" : other.name()), cx, cy - 7, MUTED);
                hint(graphics, other.recall() ? "Click: be them for 30 seconds" : "Release: keep their power", cx, cy + 6, GOLD);
            } else if (place.slot == null) {
                if (place.room && near() != null) hint(graphics, place.empty, cx, cy - 4, GOLD);
                else centred(graphics, place.empty, cx, cy - 4, MUTED);
            } else {
                MimicMemoryPayload.Slot slot = place.slot;
                centred(graphics, Component.translatable("ability.heroesevolved." + slot.power()).getString(), cx, cy - 18, TEXT);
                String from = slot.name().isEmpty() ? "a memory" : slot.name();
                centred(graphics, "from " + from, cx, cy - 7, MUTED);
                centred(graphics, slot.kept() ? "Kept" : "Near you", cx, cy + 4, GOLD);
                int line = cy + 15;
                if (place.index == memory.selected()) { centred(graphics, "You're them now", cx, line, 0xFFFFD27A); line += 11; }
                if (slot.kept()) {
                    // A full memory takes someone new only in place of a set the empath chooses.
                    if (near() != null) { hint(graphics, "Right-click: keep " + powerName(near()) + " here", cx, line, GOLD); line += 11; }
                    hint(graphics, near() != null ? "Shift + right-click: let go" : "Right-click: let go", cx, line, 0xFFB8A898);
                }
            }
        } else if (remembering) {
            centred(graphics, "Who do you", cx, cy - 8, TEXT);
            centred(graphics, "remember?", cx, cy + 2, TEXT);
        } else {
            if (minecraft.player != null) PlayerFaceRenderer.draw(graphics, minecraft.player.getSkin(), cx - 8, cy - 16, 16);
            centred(graphics, "You", cx, cy + 3, TEXT);
            centred(graphics, mine ? "That's who you are" : "Release", cx, cy + 14, mine ? MUTED : GOLD);
        }
        int under = cy + OUTER + 10;
        for (var line : footer()) { graphics.drawString(font, line.getSecond(), (width - font.width(line.getSecond())) / 2, under, line.getFirst(), true); under += 10; }
    }
    /** What's written under the wheel, on as many lines as it takes, and what colour each is. */
    private List<com.mojang.datafixers.util.Pair<Integer, net.minecraft.util.FormattedCharSequence>> footer() {
        MimicMemoryPayload memory = ClientMimicMemory.get();
        List<com.mojang.datafixers.util.Pair<Integer, net.minecraft.util.FormattedCharSequence>> all = new ArrayList<>();
        java.util.function.BiConsumer<String, Integer> says = (text, color) -> font.split(Component.literal(text), width - 20).forEach(line -> all.add(com.mojang.datafixers.util.Pair.of(color, line)));
        if (remembering) { says.accept("Click somebody to be them for 30 seconds, once a day", TEXT); return all; }
        int kept = (int) memory.slots().stream().filter(MimicMemoryPayload.Slot::kept).count();
        says.accept("Level " + memory.level() + (memory.capacity() > 0 ? "  ·  Kept " + kept + " of " + memory.capacity()
                + ", and whoever you're near" : "  ·  One power at a time: whoever you're near"), TEXT);
        says.accept("Release to be them  ·  the middle is you  ·  tap the key to go between the two", MUTED);
        return all;
    }
    /** Where the middle of the wheel is: the middle of the screen, or as far up as it takes for what's under it to fit. */
    private int middleY() { return Math.max(OUTER + 6, Math.min(height / 2, height - OUTER - 12 - 10 * footer().size())); }

    /** Who a set came from: their face if they are a player this client knows, otherwise a mark for what they are. */
    private void face(GuiGraphics graphics, MimicMemoryPayload.Slot slot, int x, int y) {
        if (slot.kind().equals("player") && !slot.origin().isEmpty() && minecraft.getConnection() != null) {
            try {
                PlayerInfo info = minecraft.getConnection().getPlayerInfo(UUID.fromString(slot.origin()));
                if (info != null) {
                    PlayerFaceRenderer.draw(graphics, info.getSkin(), x, y, 12);
                    return;
                }
            } catch (IllegalArgumentException ignored) { }
        }
        ItemStack mark = switch (slot.kind()) {
            case "villager" -> new ItemStack(Items.EMERALD);
            case "sylar" -> new ItemStack(Items.CLOCK);
            case "player" -> new ItemStack(Items.PLAYER_HEAD);
            default -> new ItemStack(Items.AMETHYST_SHARD);
        };
        graphics.pose().pushPose();
        graphics.pose().translate(x - 1, y - 1, 0);
        graphics.pose().scale(.85F, .85F, 1);
        graphics.renderItem(mark, 0, 0);
        graphics.pose().popPose();
    }

    private void centred(GuiGraphics graphics, String text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, true);
    }

    /** A line wider than the hub, on a dark band drawn over the sets' icons so it always reads. */
    private void hint(GuiGraphics graphics, String text, int x, int y, int color) {
        int half = font.width(text) / 2;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        graphics.fill(x - half - 3, y - 2, x + half + 3, y + 10, 0xE0100C08);
        centred(graphics, text, x, y, color);
        graphics.pose().popPose();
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
        int index = hovered(mouseX, mouseY);
        if (remembering) {
            if (index >= 0) { done = true; PacketDistributor.sendToServer(new MimicChoicePayload(0, MimicChoicePayload.RECALL, places.get(index).other.power())); }
            onClose();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && index >= 0) {
            Place place = places.get(index);
            int action = -1;
            // Right-click keeps the near set here (over a kept one, or in an empty place); Shift, or nothing near, lets go.
            if (place.slot != null && place.slot.kept())
                action = near() != null && !hasShiftDown() ? MimicChoicePayload.KEEP_NEAR : MimicChoicePayload.FORGET;
            else if (place.room && near() != null) action = MimicChoicePayload.KEEP_NEAR;
            if (action >= 0) {
                PacketDistributor.sendToServer(new MimicChoicePayload(place.index, action));
                done = true;
                onClose();
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (!remembering && ModKeyMappings.MEMORY_WHEEL.matches(keyCode, scanCode)) {
            finish(mouseX(), mouseY());
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public void tick() {
        if (pinned == -1 && !remembering && !keyDown()) finish(mouseX(), mouseY());
    }

    private void finish(double mouseX, double mouseY) {
        if (done) return;
        done = true;
        int index = hovered(mouseX, mouseY);
        if (index >= 0) {
            Place place = places.get(index);
            if (place.other != null) PacketDistributor.sendToServer(new MimicChoicePayload(0, MimicChoicePayload.PICK, place.other.origin()));
            else if (place.slot != null && (place.index != memory.selected() || memory.lentOn()))
                PacketDistributor.sendToServer(new MimicChoicePayload(place.index, MimicChoicePayload.CHANNEL));
        } else if (!yourself()) PacketDistributor.sendToServer(new MimicChoicePayload(0, MimicChoicePayload.YOURSELF));
        onClose();
    }

    private boolean keyDown() {
        InputConstants.Key key = ModKeyMappings.MEMORY_WHEEL.getKey();
        long window = minecraft.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        return key.getValue() != InputConstants.UNKNOWN.getValue() && InputConstants.isKeyDown(window, key.getValue());
    }

    private double mouseX() { return minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth(); }

    private double mouseY() { return minecraft.mouseHandler.ypos() * height / minecraft.getWindow().getScreenHeight(); }
}
