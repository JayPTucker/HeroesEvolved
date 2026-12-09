package com.jayptucker.heroesevolved.client.screen;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorMenu;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The Suit Fabricator: eight patterns along the top (the radiation suit, then the velocity suit, head to foot), the
 * Eclipse armour's four on a second row under them, six
 * material slots, and the piece. The selected pattern's materials are shown under the slots, each greyed out until
 * enough of it is in. Its RF gauge stands left of the slots, its Corona Cell sits bottom right, and what it waits for
 * (a cell, a charged cell, RF) is written beside the second row. Drawn with plain fills in the vanilla container style, so there is no background texture to keep.
 */
public class SuitFabricatorScreen extends AbstractContainerScreen<SuitFabricatorMenu> {
    private static final int BG = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, DARK = 0xFF555555, SLOT = 0xFF8B8B8B, LEAD = 0xFF7F8A93, EMBER = 0xFFB0402A, HELIX = 0xFF2E5A5C;

    public SuitFabricatorScreen(SuitFabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = SuitFabricatorMenu.WIDTH;
        imageHeight = SuitFabricatorMenu.HEIGHT;
        inventoryLabelY = SuitFabricatorMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        bevel(g, x, y, imageWidth, imageHeight, BG, LIGHT, DARK);
        for (Slot slot : menu.slots) slot(g, x + slot.x - 1, y + slot.y - 1);
        // The RF gauge (red to amber, filling from the bottom) and the cell slot's ghost and charge bar.
        int gx = x + SuitFabricatorMenu.RF_X, gy = y + SuitFabricatorMenu.RF_Y, gh = SuitFabricatorMenu.RF_H;
        g.fill(gx - 1, gy - 1, gx + SuitFabricatorMenu.RF_W + 1, gy + gh + 1, 0xFF373737);
        g.fill(gx, gy, gx + SuitFabricatorMenu.RF_W, gy + gh, 0xFF2A2A2A);
        int fill = Math.round(gh * menu.energy());
        for (int k = 0; k < fill; k++) {
            float t = k / (float) gh;
            int r = 0xB0 + Math.round(0x4F * t), gr = 0x3A + Math.round(0x8A * t);
            g.fill(gx, gy + gh - 1 - k, gx + SuitFabricatorMenu.RF_W, gy + gh - k, 0xFF000000 | r << 16 | gr << 8 | 0x2A);
        }
        int cx = x + SuitFabricatorMenu.CELL_X, cy = y + SuitFabricatorMenu.CELL_Y;
        if (!menu.slots.get(SuitFabricatorMenu.CELL).hasItem()) {
            g.fill(cx + 5, cy + 2, cx + 11, cy + 14, 0x40FFD86A);
            g.fill(cx + 6, cy + 1, cx + 10, cy + 2, 0x40FFD86A);
        } else {
            int bar = Math.round(16 * menu.cellCharge() / (float) com.jayptucker.heroesevolved.helix.CoronaCellItem.MAX);
            g.fill(cx - 4, cy + 16 - bar, cx - 2, cy + 16, 0xFFFFD86A);
        }
        // The three families of patterns, each on its own coloured strip: the two suits, then the Eclipse armour below.
        g.fill(x + SuitFabricatorMenu.buttonX(0) - 2, y + SuitFabricatorMenu.buttonY(0) - 2,
                x + SuitFabricatorMenu.buttonX(4), y + SuitFabricatorMenu.buttonY(0) + 18, LEAD);
        g.fill(x + SuitFabricatorMenu.buttonX(4), y + SuitFabricatorMenu.buttonY(0) - 2,
                x + SuitFabricatorMenu.buttonX(7) + SuitFabricatorMenu.BUTTON_STEP + 2, y + SuitFabricatorMenu.buttonY(0) + 18, EMBER);
        g.fill(x + SuitFabricatorMenu.buttonX(8) - 2, y + SuitFabricatorMenu.buttonY(8) - 2,
                x + SuitFabricatorMenu.buttonX(11) + SuitFabricatorMenu.BUTTON_STEP, y + SuitFabricatorMenu.buttonY(8) + 18, HELIX);
        List<SuitPatterns.Pattern> patterns = SuitPatterns.all();
        for (int i = 0; i < patterns.size(); i++) {
            int bx = x + SuitFabricatorMenu.buttonX(i), by = y + SuitFabricatorMenu.buttonY(i);
            boolean selected = menu.selected() == i, hover = inside(mouseX, mouseY, bx, by);
            bevel(g, bx - 1, by - 1, 18, 18, selected ? 0xFF6E8F5A : hover ? 0xFFAAAAAA : 0xFF9A9A9A, selected ? DARK : LIGHT, selected ? LIGHT : DARK);
            g.renderItem(patterns.get(i).make(), bx, by);
            if (menu.ready(i)) g.fill(bx + 12, by + 12, bx + 16, by + 16, 0xFF7CFC5A);
        }
        // The arrow from the slots to the piece.
        int ax = x + 90, ay = y + SuitFabricatorMenu.RESULT_Y + 4;
        g.fill(ax, ay + 3, ax + 26, ay + 6, DARK);
        for (int k = 0; k < 5; k++) g.fill(ax + 26 + k, ay + k - 1, ax + 27 + k, ay + 10 - k, DARK);
        SuitPatterns.Pattern pattern = menu.pattern();
        if (pattern == null) return;
        int nx = x + SuitFabricatorMenu.INPUT_X - 18;
        for (SuitPatterns.Need need : pattern.needs()) {
            int have = 0;
            for (int i = 0; i < SuitFabricatorMenu.INPUTS; i++) {
                ItemStack stack = menu.slots.get(i).getItem();
                if (!stack.isEmpty() && need.ingredient().test(stack)) have += stack.getCount();
            }
            ItemStack icon = need.icon().get().copyWithCount(need.count());
            g.renderItem(icon, nx, y + SuitFabricatorMenu.NEEDS_Y);
            g.renderItemDecorations(font, icon, nx, y + SuitFabricatorMenu.NEEDS_Y);
            if (have < need.count()) g.fill(nx, y + SuitFabricatorMenu.NEEDS_Y, nx + 16, y + SuitFabricatorMenu.NEEDS_Y + 16, 0x99C6C6C6);
            nx += 19;
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, 6, 0x404040, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
        if (menu.pattern() == null)
            g.drawString(font, Component.translatable("container.heroesevolved.suit_fabricator.pick"), 24, SuitFabricatorMenu.NEEDS_Y + 4, 0x404040, false);
        String waiting = menu.waiting();
        if (waiting != null) {
            // Beside the second row of patterns, wrapped to its room: on the title's line it ran over the title.
            Component why = Component.translatable("gui.heroesevolved.machine." + waiting);
            int left = SuitFabricatorMenu.buttonX(SuitPatterns.all().size() - 1) + SuitFabricatorMenu.BUTTON_STEP + 4;
            var lines = font.split(why, imageWidth - 8 - left);
            int top = SuitFabricatorMenu.buttonY(SuitPatterns.all().size() - 1) + (16 - lines.size() * font.lineHeight) / 2 + 1;
            for (int i = 0; i < lines.size(); i++)
                g.drawString(font, lines.get(i), imageWidth - 8 - font.width(lines.get(i)), top + i * font.lineHeight, 0xB04A3A, false);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        List<SuitPatterns.Pattern> patterns = SuitPatterns.all();
        for (int i = 0; i < patterns.size(); i++) {
            int bx = leftPos + SuitFabricatorMenu.buttonX(i), by = topPos + SuitFabricatorMenu.buttonY(i);
            if (!inside(mouseX, mouseY, bx, by)) continue;
            List<Component> lines = new ArrayList<>();
            lines.add(patterns.get(i).make().getHoverName());
            for (SuitPatterns.Need need : patterns.get(i).needs())
                lines.add(Component.literal(need.count() + " x ").append(need.icon().get().getHoverName()).withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        int gx = leftPos + SuitFabricatorMenu.RF_X, gy = topPos + SuitFabricatorMenu.RF_Y;
        if (mouseX >= gx - 1 && mouseX <= gx + SuitFabricatorMenu.RF_W && mouseY >= gy - 1 && mouseY <= gy + SuitFabricatorMenu.RF_H) {
            var spec = com.jayptucker.heroesevolved.helix.MachinePower.FABRICATOR;
            java.text.NumberFormat n = java.text.NumberFormat.getIntegerInstance(java.util.Locale.ROOT);
            g.renderComponentTooltip(font, List.of(
                    Component.translatable("gui.heroesevolved.machine.energy", n.format(Math.round(menu.energy() * spec.capacity())), n.format(spec.capacity())),
                    Component.translatable("gui.heroesevolved.machine.piece_cost",
                            n.format(com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity.PIECE_RF), spec.corona()).withStyle(ChatFormatting.GRAY)),
                    mouseX, mouseY);
            return;
        }
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < SuitPatterns.all().size(); i++) {
            int bx = leftPos + SuitFabricatorMenu.buttonX(i), by = topPos + SuitFabricatorMenu.buttonY(i);
            if (inside((int) mouseX, (int) mouseY, bx, by) && menu.clickMenuButton(minecraft.player, i)) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1));
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static boolean inside(int mx, int my, int x, int y) { return mx >= x - 1 && mx < x + 17 && my >= y - 1 && my < y + 17; }

    private static void bevel(GuiGraphics g, int x, int y, int w, int h, int fill, int light, int dark) {
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w - 1, y + 1, light);
        g.fill(x, y, x + 1, y + h - 1, light);
        g.fill(x + 1, y + h - 1, x + w, y + h, dark);
        g.fill(x + w - 1, y + 1, x + w, y + h, dark);
    }

    private static void slot(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, SLOT);
        g.fill(x, y, x + 17, y + 1, 0xFF373737);
        g.fill(x, y, x + 1, y + 17, 0xFF373737);
        g.fill(x + 1, y + 17, x + 18, y + 18, LIGHT);
        g.fill(x + 17, y + 1, x + 18, y + 18, LIGHT);
    }

    @EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        private Registration() {}

        @SubscribeEvent
        public static void screens(RegisterMenuScreensEvent event) {
            event.register(SuitItems.FABRICATOR_MENU.get(), SuitFabricatorScreen::new);
        }

        /** The velocity suit's icon takes its dye on its first layer; the ceramic plates on the second stay as they are. */
        @SubscribeEvent
        public static void colors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, layer) -> layer == 0 ? 0xFF000000 | DyedItemColor.getOrDefault(stack, SuitItems.VELOCITY_RED) : -1,
                    SuitItems.VELOCITY_COWL.get(), SuitItems.VELOCITY_SUIT.get(), SuitItems.VELOCITY_LEGGINGS.get(), SuitItems.VELOCITY_BOOTS.get());
        }
    }
}
