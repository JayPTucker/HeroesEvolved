package com.jayptucker.heroesevolved.client.screen;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorMenu;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.hazard.SuitPatterns;
import com.jayptucker.heroesevolved.helix.MachinePower;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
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
 * The Suit Fabricator: a tab for each suit along the top of the cutting mat, the suit itself on the player's own figure turning in the
 * bay, what wearing it does, a button for each piece, the materials (whatever is still missing shows as a ghost in the next free slot),
 * an arrow that sets them out from the inventory, and the PRESS button, which brings a real press down on the tray.
 */
public class SuitFabricatorScreen extends MachineScreen<SuitFabricatorMenu> {
    /** The bay the suit stands in (JEI's click area). */
    public static final int BAY_X0 = 11, BAY_Y0 = 43, BAY_X1 = 67, BAY_Y1 = 128;
    private static final int TABS_X = 9, TABS_Y = 19, TAB_W = 22, TAB_H = 21, TAB_U = 256, TAB_V = 64,
            TEXT_X = 73, TEXT_W = 163, PIECES_Y = 79, PIECE_U = 256, PIECE_V = 88,
            PRESS_X = 182, PRESS_Y = 80, PRESS_W = 54, PRESS_H = 18, PRESS_U = 256, PRESS_V = 112,
            FILL_X = 184, FILL_Y = 101, FILL_U = 324, FILL_V = 88,
            HEAD_X = 209, HEAD_TOP = 97, HEAD_SIZE = 26, HEAD_U = 314, HEAD_V = 112,
            RAIL_X = 73, RAIL_Y = 123, RAIL_W = 133, RAIL_V = 188;

    private Mannequin figure;

    public SuitFabricatorScreen(SuitFabricatorMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "suit_fabricator"); }

    @Override protected MachinePower.Spec spec() { return MachinePower.FABRICATOR; }
    @Override protected Component burns() {
        int corona = menu.pattern() == null ? 0 : menu.pattern().cost().corona();
        return corona > 0 ? need("piece_cost", n(SuitFabricatorBlockEntity.PIECE_RF), corona) : need("piece_cost.rf", n(SuitFabricatorBlockEntity.PIECE_RF));
    }

    /** The suit whose tab is open: the chosen piece's, or the first until one is chosen. */
    private SuitPatterns.Suit suit() {
        SuitPatterns.Suit of = SuitPatterns.suit(menu.pattern());
        return of == null ? SuitPatterns.suits().getFirst() : of;
    }

    @Override
    protected Says says() {
        String wants = menu.wants();
        SuitPatterns.Pattern pattern = menu.pattern();
        if (menu.pressing()) return wants == null ? Says.works(need("pressing", Math.round(menu.pressed() * 100))) : Says.wants(need(wants));
        if (wants == null) return Says.works(need("press"));
        if (!wants.equals("materials")) return Says.wants(need(wants));
        for (SuitPatterns.Need need : pattern.needs(menu.bench())) {
            int short_ = need.count() - need.in(menu.bench());
            if (short_ > 0) return Says.wants(need.base() || need.icon().isEmpty() ? need("lay." + (suit().makes() ? "piece" : suit().id()), cycled(need).getHoverName())
                    : need("materials", short_, cycled(need).getHoverName()));
        }
        return Says.idle(need("press"));
    }

    /** One of what a material can be, a different one every second and a half. */
    private ItemStack cycled(SuitPatterns.Need need) {
        List<ItemStack> all = need.shown().get();
        return all.isEmpty() ? ItemStack.EMPTY : all.get((int) (minecraft.level.getGameTime() / 30 % all.size()));
    }

    private int pieceX(int i) { return TEXT_X + i * 21; }
    private static int tabX(int i) { return TABS_X + i * TAB_W; }

    @Override
    protected void window(GuiGraphics g, float partial, int mouseX, int mouseY) {
        List<SuitPatterns.Suit> suits = SuitPatterns.suits();
        SuitPatterns.Suit suit = suit();
        for (int i = 0; i < suits.size(); i++) {
            SuitPatterns.Suit s = suits.get(i);
            boolean open = s == suit, hover = over(mouseX, mouseY, tabX(i), TABS_Y, TAB_W, TAB_H);
            part(g, tabX(i), TABS_Y, TAB_U + (open ? 2 : hover ? 1 : 0) * 23, TAB_V, TAB_W, TAB_H);
            g.fill(leftPos + tabX(i) + 3, topPos + TABS_Y + 1, leftPos + tabX(i) + TAB_W - 3, topPos + TABS_Y + 2, 0xFF000000 | s.color());
            g.renderItem(s.icon().get(), leftPos + tabX(i) + 3, topPos + TABS_Y + 3);
        }
        figure(g, suit, partial);
        List<SuitPatterns.Pattern> pieces = suit.pieces();
        for (int i = 0; i < pieces.size(); i++) {
            SuitPatterns.Pattern p = pieces.get(i);
            boolean hover = over(mouseX, mouseY, pieceX(i), PIECES_Y, 20, 20);
            part(g, pieceX(i), PIECES_Y, PIECE_U + (p == menu.pattern() ? 2 : hover ? 1 : 0) * 21, PIECE_V, 20, 20);
            g.renderItem(p.make(), leftPos + pieceX(i) + 2, topPos + PIECES_Y + 2);
        }
        ghosts(g);
        boolean ready = menu.wants() == null && !menu.pressing(), overPress = over(mouseX, mouseY, PRESS_X, PRESS_Y, PRESS_W, PRESS_H);
        part(g, PRESS_X, PRESS_Y, PRESS_U, PRESS_V + (menu.pressing() ? 3 : !ready ? 0 : overPress ? 2 : 1) * (PRESS_H + 1), PRESS_W, PRESS_H);
        Component press = Component.translatable("gui.heroesevolved.machine.press_button");
        g.drawString(font, press, leftPos + PRESS_X + (PRESS_W - font.width(press)) / 2, topPos + PRESS_Y + (menu.pressing() ? 6 : 5), ready || menu.pressing() ? 0x2A1804 : 0x8794A6, false);
        if (menu.pattern() != null) part(g, FILL_X, FILL_Y, FILL_U + (over(mouseX, mouseY, FILL_X, FILL_Y, 18, 18) ? 19 : 0), FILL_V, 18, 18);
        part(g, RAIL_X, RAIL_Y, PIECE_U, RAIL_V, Mth.ceil(RAIL_W * smooth(partial)), 3);
    }

    private float smooth(float partial) {
        return menu.pressing() ? Math.min(1, menu.pressed() + partial / SuitFabricatorBlockEntity.PRESS_TICKS) : 0;
    }

    /** The player's own figure in the bay, turning, in the open suit: with what they have on for the rest of them. */
    private void figure(GuiGraphics g, SuitPatterns.Suit suit, float partial) {
        if (figure == null) figure = new Mannequin(minecraft.level, minecraft.player);
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor())
            figure.setItemSlot(slot, suit.makes() ? ItemStack.EMPTY : minecraft.player.getItemBySlot(slot).copy());
        if (suit.makes()) for (SuitPatterns.Pattern p : suit.pieces()) wear(p.make());
        SuitPatterns.Pattern chosen = menu.pattern();
        if (chosen != null) {
            // What is on the bench or in the tray, if it can be worn; the piece as it will be otherwise.
            ItemStack out = menu.getSlot(SuitFabricatorMenu.RESULT).getItem();
            wear(!out.isEmpty() ? out : chosen.make(menu.bench()));
        }
        g.enableScissor(leftPos + BAY_X0, topPos + BAY_Y0, leftPos + BAY_X1, topPos + BAY_Y1);
        figure.stand(g, leftPos + (BAY_X0 + BAY_X1) / 2, topPos + BAY_Y1 - 9, 34, 180 + time(partial) * 1.5F % 360);
        if (menu.pressing()) {
            // A line of light runs over it, head to foot and back, as the piece is cut.
            float t = smooth(partial) * 3 % 2, down = t > 1 ? 2 - t : t;
            int y = topPos + BAY_Y0 + 2 + Math.round(down * (BAY_Y1 - BAY_Y0 - 6));
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fillGradient(leftPos + BAY_X0, y - 9, leftPos + BAY_X1, y, 0x0068E2D2, 0x5068E2D2);
            g.fill(leftPos + BAY_X0, y, leftPos + BAY_X1, y + 1, 0xE0CEFFF4);
            g.pose().popPose();
        }
        g.disableScissor();
    }

    private void wear(ItemStack stack) {
        if (stack.getItem() instanceof ArmorItem armor) figure.setItemSlot(armor.getEquipmentSlot(), stack.copy());
    }

    /** Whatever is still missing, faint in the slots that are free, with how many. */
    private void ghosts(GuiGraphics g) {
        SuitPatterns.Pattern pattern = menu.pattern();
        if (pattern == null || menu.pressing()) return;
        int at = 0;
        for (SuitPatterns.Need need : pattern.needs(menu.bench())) {
            int left = need.count() - need.in(menu.bench());
            ItemStack icon = cycled(need);
            if (left <= 0 || icon.isEmpty()) continue;
            while (at < SuitFabricatorMenu.INPUTS && menu.getSlot(at).hasItem()) at++;
            if (at >= SuitFabricatorMenu.INPUTS) return;
            Slot slot = menu.getSlot(at++);
            int x = leftPos + slot.x, y = topPos + slot.y;
            g.renderFakeItem(icon, x, y);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x, y, x + 16, y + 16, 0x8C0C2421);
            if (left > 1) g.drawString(font, "" + left, x + 17 - font.width("" + left), y + 9, WANTS, true);
            g.pose().popPose();
        }
    }

    @Override
    protected void words(GuiGraphics g) {
        SuitPatterns.Suit suit = suit();
        SuitPatterns.Pattern pattern = menu.pattern();
        Component name = pattern == null || !suit.makes() ? Component.translatable(suit.name()) : pattern.make().getHoverName().copy().withStyle(ChatFormatting.RESET);
        fitted(g, Component.literal(name.getString()), TEXT_X, 45, TEXT_W, light(suit.color()));
        List<FormattedCharSequence> does = font.split(Component.translatable(suit.does()), TEXT_W);
        for (int i = 0; i < Math.min(2, does.size()); i++) g.drawString(font, does.get(i), TEXT_X, 56 + i * 10, 0xB9DCD0, false);
        if (!menu.pressing()) return;
        // The press: three strokes, and up. Over the tray and whatever lies in it.
        float t = smooth(minecraft.getTimer().getGameTimeDeltaPartialTick(true)) * 3 % 1;
        int up = Math.round((HEAD_SIZE + 2) * (t < .55F ? 1 - t / .55F * t / .55F : (t - .55F) / .45F * .7F));
        g.enableScissor(leftPos + HEAD_X, topPos + HEAD_TOP, leftPos + HEAD_X + HEAD_SIZE, topPos + HEAD_TOP + HEAD_SIZE);
        g.pose().pushPose();
        g.pose().translate(-leftPos, -topPos, 250);
        part(g, HEAD_X, HEAD_TOP - up, HEAD_U, HEAD_V, HEAD_SIZE, HEAD_SIZE);
        g.pose().popPose();
        g.disableScissor();
    }

    /** A suit's colour, light enough to read on the mat. */
    private static int light(int color) {
        int r = color >> 16 & 255, gr = color >> 8 & 255, b = color & 255;
        float k = Math.max(1, 190F / Math.max(1, Math.max(r, Math.max(gr, b))));
        return Math.min(255, (int) (r * k) + 24) << 16 | Math.min(255, (int) (gr * k) + 24) << 8 | Math.min(255, (int) (b * k) + 24);
    }

    @Override
    protected boolean tells(GuiGraphics g, int mouseX, int mouseY) {
        List<SuitPatterns.Suit> suits = SuitPatterns.suits();
        for (int i = 0; i < suits.size(); i++) if (over(mouseX, mouseY, tabX(i), TABS_Y, TAB_W, TAB_H)) {
            List<FormattedCharSequence> lines = new ArrayList<>(List.of(Component.translatable(suits.get(i).name()).getVisualOrderText()));
            lines.addAll(font.split(Component.translatable(suits.get(i).does()).withStyle(ChatFormatting.GRAY), 190));
            g.renderTooltip(font, lines, mouseX, mouseY);
            return true;
        }
        List<SuitPatterns.Pattern> pieces = suit().pieces();
        for (int i = 0; i < pieces.size(); i++) if (over(mouseX, mouseY, pieceX(i), PIECES_Y, 20, 20)) {
            SuitPatterns.Pattern p = pieces.get(i);
            List<Component> lines = new ArrayList<>(suit().makes() ? getTooltipFromContainerItem(p.make()) : List.of(Component.translatable("suit.heroesevolved." + p.id)));
            // What it takes, right under its name: another mod may have put its own line at the end.
            int at = 1;
            for (SuitPatterns.Need need : p.needs()) {
                ItemStack one = cycled(need);
                lines.add(at++, need.base() && !suit().makes() ? need("any." + suit().id()).copy().withStyle(ChatFormatting.GRAY)
                        : one.isEmpty() ? need("its_material").copy().withStyle(ChatFormatting.GRAY)
                        : Component.literal(need.count() + " x ").append(one.getHoverName()).withStyle(ChatFormatting.GRAY));
            }
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return true;
        }
        if (menu.pattern() != null && over(mouseX, mouseY, FILL_X, FILL_Y, 18, 18)) {
            g.renderTooltip(font, need("fill"), mouseX, mouseY);
            return true;
        }
        if (over(mouseX, mouseY, PRESS_X, PRESS_Y, PRESS_W, PRESS_H)) {
            g.renderComponentTooltip(font, List.of(says().line(), burns().copy().withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !menu.pressing()) {
            List<SuitPatterns.Suit> suits = SuitPatterns.suits();
            SuitPatterns.Suit suit = suit();
            for (int i = 0; i < suits.size(); i++) if (over(mouseX, mouseY, tabX(i), TABS_Y, TAB_W, TAB_H)) {
                // The same piece of the other suit: comparing two chestplates is two clicks. (Asking an unchanging list where null
                // is throws: with nothing chosen yet, the first press of a tab closed the game.)
                int piece = menu.pattern() == null ? 0 : Math.max(0, suit.pieces().indexOf(menu.pattern()));
                List<SuitPatterns.Pattern> pieces = suits.get(i).pieces();
                press(SuitPatterns.index(pieces.get(Math.min(piece, pieces.size() - 1))), SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 0.9F);
                return true;
            }
            for (int i = 0; i < suit.pieces().size(); i++) if (over(mouseX, mouseY, pieceX(i), PIECES_Y, 20, 20)) {
                press(SuitPatterns.index(suit.pieces().get(i)), SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.1F);
                return true;
            }
            if (menu.pattern() != null && over(mouseX, mouseY, FILL_X, FILL_Y, 18, 18)) {
                press(SuitFabricatorMenu.FILL + menu.selected(), SoundEvents.UI_LOOM_SELECT_PATTERN, 1);
                return true;
            }
            if (menu.wants() == null && over(mouseX, mouseY, PRESS_X, PRESS_Y, PRESS_W, PRESS_H)) {
                press(SuitFabricatorMenu.PRESS, SoundEvents.UI_BUTTON_CLICK.value(), 0.8F);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
