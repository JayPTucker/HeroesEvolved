package com.jayptucker.heroesevolved.gui.screen;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.admin.PlayerItemsMenu;
import com.jayptucker.heroesevolved.registry.ModMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Another player's belongings in front of an admin: theirs above, the admin's own below, and what they wear in other mods' slots
 * beside them. Closed, it goes back to the admin menu it was opened from. Where the slots are is {@link PlayerItemsMenu}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class PlayerItemsScreen extends AbstractContainerScreen<PlayerItemsMenu> {
    private static final int BG = 0xFF11171E, PANEL = 0xFF19222C, RULE = 0xFF303E4C, WELL = 0xFF0B0F14;
    private static final int TEXT = 0xFFE5EDF4, MUTED = 0xFF99ADBE, TEAL = 0xFF68D8C5;
    private static final int PAGES_Y = PlayerItemsMenu.WORN_Y + 6 * 18 + 3, SAID_Y = PAGES_Y + 21;

    /** The admin menu this was opened from, or null (from chat). */
    private final @Nullable Screen from;
    private @Nullable AdminScreen.ConsoleButton back, on;

    public PlayerItemsScreen(PlayerItemsMenu menu, Inventory mine, Component title) {
        super(menu, mine, title);
        from = Minecraft.getInstance().screen instanceof AdminScreen admin ? admin : null;
        imageWidth = menu.wears() ? PlayerItemsMenu.WORN_X + PlayerItemsMenu.COLUMNS * 18 + 7 : 9 * 18 + 14;
        imageHeight = PlayerItemsMenu.MINE_Y + 82;
    }

    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) { event.register(ModMenus.PLAYER_ITEMS.get(), PlayerItemsScreen::new); }

    @Override protected void init() {
        super.init();
        String close = from == null ? "Close" : "Back";
        int width = font.width(close) + 12;
        addRenderableWidget(new AdminScreen.ConsoleButton(leftPos + imageWidth - 5 - width, topPos + 3, width, 13, Component.literal(close), b -> onClose(), false, TEXT, null));
        int x = leftPos + PlayerItemsMenu.WORN_X - 1;
        back = addRenderableWidget(new AdminScreen.ConsoleButton(x, topPos + PAGES_Y, 20, 15, Component.literal("<"), b -> turn(PlayerItemsMenu.BACK), false, TEXT, null));
        on = addRenderableWidget(new AdminScreen.ConsoleButton(x + 70, topPos + PAGES_Y, 20, 15, Component.literal(">"), b -> turn(PlayerItemsMenu.ON), false, TEXT, null));
        pages();
    }

    private void turn(int button) { if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button); }
    private void pages() {
        if (back == null || on == null) return;
        back.visible = on.visible = menu.wears() && menu.pages() > 1;
        back.active = menu.page() > 0;
        on.active = menu.page() < menu.pages() - 1;
    }
    @Override protected void containerTick() { pages(); }

    /** Back to the admin menu, as it was left. */
    @Override public void onClose() {
        super.onClose();
        if (from != null && minecraft != null) minecraft.setScreen(from);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float dt) {
        super.render(g, mx, my, dt);
        renderTooltip(g, mx, my);
        Component called = hoveredSlot == null || hoveredSlot.hasItem() || !menu.getCarried().isEmpty() ? null : menu.called(hoveredSlot);
        if (called != null) g.renderTooltip(font, called, mx, my);
    }

    /** Something worn says where, under its own words. */
    @Override protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        Component called = hoveredSlot == null ? null : menu.called(hoveredSlot);
        if (called == null) return lines;
        lines = new ArrayList<>(lines);
        lines.add(Component.literal("Worn as: ").append(called).withStyle(ChatFormatting.DARK_AQUA));
        return lines;
    }

    @Override protected void renderBg(GuiGraphics g, float dt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x - 1, y - 1, x + imageWidth + 1, y + imageHeight + 1, RULE);
        g.fill(x, y, x + imageWidth, y + imageHeight, BG);
        g.fill(x, y, x + imageWidth, y + 18, PANEL);
        g.fill(x, y, x + 3, y + 18, TEAL);
        g.fill(x, y + PlayerItemsMenu.MINE_Y - 15, x + 9 * 18 + 14, y + imageHeight, PANEL);
        for (Slot slot : menu.slots) if (slot.isActive()) {
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, RULE);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, WELL);
        }
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, font.plainSubstrByWidth(title.getString() + "'s inventory", imageWidth - 60), 9, 6, TEXT, false);
        g.drawString(font, "YOURS", PlayerItemsMenu.LEFT, PlayerItemsMenu.MINE_Y - 11, TEAL, false);
        if (!menu.wears()) return;
        int x = PlayerItemsMenu.WORN_X;
        g.drawString(font, "BAUBLES", x, PlayerItemsMenu.WORN_Y - 11, TEAL, false);
        if (menu.pages() > 1) g.drawCenteredString(font, menu.page() + 1 + " / " + menu.pages(), x + 44, PAGES_Y + 4, MUTED);
        int y = SAID_Y;
        for (var line : font.split(Component.literal("Shift-click takes a thing straight to you. They aren't told."), PlayerItemsMenu.COLUMNS * 18)) { g.drawString(font, line, x, y, MUTED, false); y += 10; }
    }
}
