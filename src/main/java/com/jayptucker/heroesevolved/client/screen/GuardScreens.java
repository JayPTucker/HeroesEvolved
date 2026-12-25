package com.jayptucker.heroesevolved.client.screen;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.DampenerGeometry;
import com.jayptucker.heroesevolved.helix.GuardMenu;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.helix.MeteorRadar;
import com.jayptucker.heroesevolved.registry.ModMenus;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The machines that guard a place ({@code helix/GuardMachine}): a picture on the left of what each one covers now (the Dampener's
 * field from above, the Fallfinder's scope, the Sky Shield's dome from the side), its numbers and its switch on the right, and
 * three sockets for Range Upgrades.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class GuardScreens {
    private GuardScreens() {}

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(ModMenus.ABILITY_DAMPENER.get(), Dampener::new);
        event.register(ModMenus.FALLFINDER.get(), Fallfinder::new);
        event.register(ModMenus.SKY_SHIELD.get(), SkyShield::new);
    }

    private abstract static class GuardScreen extends MachineScreen<GuardMenu> {
        static final int PICTURE_X = 11, PICTURE_Y = 20, MIDDLE_X = 61, MIDDLE_Y = 62, TEXT_X = 119, TEXT_W = 117,
                BUTTON_X = 182, BUTTON_Y = 60, BUTTON_W = 54, BUTTON_H = 18, STEP = 18;
        /** The Range Upgrades' bigger numbers, beside them. */
        static final int COUNT_X = 178;

        GuardScreen(GuardMenu menu, Inventory inventory, Component title, String sheet) { super(menu, inventory, title, sheet); }

        /** What the switch says when it is off and when it is on, or null if this machine has none. */
        abstract String toggle();

        final void toggle(GuiGraphics g, int mouseX, int mouseY) {
            boolean hover = over(mouseX, mouseY, BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H);
            part(g, BUTTON_X, BUTTON_Y, 256, 64 + ((menu.on() ? 2 : 0) + (hover ? 1 : 0)) * 19, BUTTON_W, BUTTON_H);
            Component word = need(toggle() + (menu.on() ? ".on" : ".off"));
            g.drawString(font, word, leftPos + BUTTON_X + 9 + (BUTTON_W - 11 - font.width(word)) / 2, topPos + BUTTON_Y + 5, menu.on() ? 0x10262A : TEXT, false);
        }

        @Override protected void words(GuiGraphics g) {
            fitted(g, need("upgrades"), COUNT_X, 85, 59, DIM);
            fitted(g, need("upgrades.count", menu.upgrades(), GuardMenu.SLOTS - 1), COUNT_X, 95, 59, TEXT);
        }

        @Override protected boolean tells(GuiGraphics g, int mouseX, int mouseY) {
            if (toggle() != null && over(mouseX, mouseY, BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H)) {
                g.renderTooltip(font, need(toggle() + ".tip"), mouseX, mouseY);
                return true;
            }
            for (int i = 1; i < GuardMenu.SLOTS; i++) if (!menu.getSlot(i).hasItem() && menu.getCarried().isEmpty()
                    && over(mouseX, mouseY, menu.getSlot(i).x, menu.getSlot(i).y, 16, 16)) {
                g.renderComponentTooltip(font, List.of(need("upgrade_here"), upgradeDoes().copy().withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                return true;
            }
            return false;
        }

        abstract Component upgradeDoes();

        @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0 && toggle() != null && over(mouseX, mouseY, BUTTON_X, BUTTON_Y, BUTTON_W, BUTTON_H)) {
                press(GuardMenu.TOGGLE, SoundEvents.LEVER_CLICK, menu.on() ? 0.6F : 0.9F);
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }

        /** The one line for a machine that can't work, or null. */
        final Says stopped() { return menu.waiting() == null ? null : Says.wants(need(menu.waiting())); }
    }

    /** The field from above: a ring for each radius there is, the one it holds lit, and while it stands pale rings closing in on it, as they do in the world. */
    public static final class Dampener extends GuardScreen {
        private static final float[] RINGS = {6, 11, 16, 21, 27, 33, 39};

        public Dampener(GuardMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "ability_dampener"); }

        @Override protected MachinePower.Spec spec() { return MachinePower.DAMPENER; }
        @Override protected int capacity() { return DampenerGeometry.capacity(menu.upgrades()); }
        @Override protected Component burns() { return need("field_cost", n(menu.own(0) * 100L), menu.own(1)); }
        @Override String toggle() { return "field"; }
        @Override Component upgradeDoes() {
            int next = Math.min(menu.upgrades(), DampenerGeometry.MAX_UPGRADES - 1);
            return need("upgrade.dampener", DampenerGeometry.UPGRADE_RADII[next], n(DampenerGeometry.UPGRADE_UPKEEP[next]));
        }

        @Override protected Says says() {
            if (!menu.on()) return Says.idle(need("field.is_off"));
            if (menu.own(2) != 0) return Says.idle(need("field.redstone"));
            Says stopped = stopped();
            return stopped != null ? stopped : Says.works(need(menu.working() ? "field.up" : "field.rising", menu.reach()));
        }

        @Override protected void window(GuiGraphics g, float partial, int mouseX, int mouseY) {
            int step = Mth.clamp(menu.own(3), 0, RINGS.length - 1);
            if (menu.on()) {
                if (!menu.working()) RenderSystem.setShaderColor(1, 1, 1, 0.45F);
                ring(g, step, 1);
                if (menu.working()) for (int i = 0; i < 3; i++) {
                    float t = (time(partial) / 50 + i / 3F) % 1;
                    RenderSystem.setShaderColor(1, 1, 1, 0.55F * (float) Math.sin(Math.PI * t));
                    ring(g, step, 1 - 0.8F * t);
                }
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            toggle(g, mouseX, mouseY);
            for (int i = 0; i < 2; i++) part(g, TEXT_X + i * (STEP + 1), BUTTON_Y, 316 + i * 19, 64 + (over(mouseX, mouseY, TEXT_X + i * (STEP + 1), BUTTON_Y, STEP, STEP) ? 19 : 0), STEP, STEP);
        }

        /** The lit ring of radius number {@code step}, drawn {@code size} times as wide. */
        private void ring(GuiGraphics g, int step, float size) {
            g.pose().pushPose();
            g.pose().translate(leftPos + MIDDLE_X + .5F, topPos + MIDDLE_Y + .5F, 0);
            g.pose().scale(size, size, 1);
            g.pose().translate(-leftPos - 40.5F, -topPos - 40.5F, 0);
            part(g, 0, 0, 256 + step % 3 * 82, 144 + step / 3 * 82, 81, 81);
            g.pose().popPose();
        }

        @Override protected void words(GuiGraphics g) {
            super.words(g);
            fitted(g, need("field.radius", menu.reach()), TEXT_X, 23, TEXT_W, TEXT);
            fitted(g, need("field.rf", n(menu.own(0) * 100L)), TEXT_X, 34, TEXT_W, DIM);
            fitted(g, need("field.corona", menu.own(1)), TEXT_X, 45, TEXT_W, DIM);
        }

        @Override protected boolean tells(GuiGraphics g, int mouseX, int mouseY) {
            for (int i = 0; i < 2; i++) if (over(mouseX, mouseY, TEXT_X + i * (STEP + 1), BUTTON_Y, STEP, STEP)) {
                int[] radii = DampenerGeometry.radii(menu.upgrades());
                int at = Mth.clamp(menu.own(3) + i * 2 - 1, 0, radii.length - 1);
                g.renderTooltip(font, need("field.step", radii[at], n(DampenerGeometry.upkeep(radii[at]))), mouseX, mouseY);
                return true;
            }
            return super.tells(g, mouseX, mouseY);
        }

        @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button == 0) for (int i = 0; i < 2; i++) if (over(mouseX, mouseY, TEXT_X + i * (STEP + 1), BUTTON_Y, STEP, STEP)) {
                press(GuardMenu.LESS + i, SoundEvents.COMPARATOR_CLICK, 0.8F + 0.2F * i);
                return true;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
    }

    /** The scope: a beam going round, what it hears lighting up as the beam passes, and beside it what each one is. */
    public static final class Fallfinder extends GuardScreen {
        /** Ticks the beam takes to go round. */
        private static final int ROUND = 80;

        public Fallfinder(GuardMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "fallfinder"); }

        @Override protected MachinePower.Spec spec() { return MachinePower.RADAR; }
        @Override protected Component burns() { return need("sweep_cost", n(MachinePower.RADAR.perTick()), MachinePower.RADAR.coronaTicks() / 1200); }
        @Override String toggle() { return null; }
        @Override Component upgradeDoes() { return need("upgrade.fallfinder", MeteorRadar.range(Math.min(menu.upgrades() + 1, GuardMenu.SLOTS - 1))); }

        private int heard() { return Math.min(MeteorRadar.Entity.BLIPS, menu.own(0)); }
        private int blip(int i, int number) { return menu.own(1 + i * MeteorRadar.Entity.BLIP + number); }

        @Override protected Says says() {
            if (menu.working()) return Says.works(heard() == 0 ? need("scope.sweeping", menu.reach()) : need("scope.hears", heard()));
            Says stopped = stopped();
            return stopped != null ? stopped : Says.idle(need("scope.quiet"));
        }

        @Override protected void window(GuiGraphics g, float partial, int mouseX, int mouseY) {
            float beam = time(partial) % ROUND / ROUND * 360;
            if (menu.working()) {
                g.pose().pushPose();
                g.pose().translate(leftPos + MIDDLE_X + .5F, topPos + MIDDLE_Y + .5F, 0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(beam - 90));
                g.pose().translate(-leftPos - 40.5F, -topPos - 40.5F, 0);
                part(g, 0, 0, 256, 144, 81, 81);
                g.pose().popPose();
            }
            for (int i = heard() - 1; i >= 0; i--) {
                double way = Math.toRadians(blip(i, 1));
                float far = 5 + 31 * Math.min(1, blip(i, 2) / (float) Math.max(1, menu.reach()));
                // It lights as the beam goes over it, and fades till it comes round again.
                float since = Mth.positiveModulo(beam - blip(i, 1), 360) / 360;
                RenderSystem.setShaderColor(1, 1, 1, menu.working() ? 1 - 0.7F * since : 0.3F);
                part(g, MIDDLE_X - 2 + (int) Math.round(Math.sin(way) * far), MIDDLE_Y - 2 - (int) Math.round(Math.cos(way) * far), 316 + blip(i, 0) * 6, 104, 5, 5);
            }
            RenderSystem.setShaderColor(1, 1, 1, 1);
            for (int i = 0; i < Math.min(4, heard()); i++) part(g, TEXT_X, 36 + i * 11, 316 + blip(i, 0) * 6, 104, 5, 5);
        }

        /** "Fallen light: 84 NE". */
        private Component line(int i) {
            String kind = MeteorRadar.Entity.KINDS.get(Mth.clamp(blip(i, 0), 0, MeteorRadar.Entity.KINDS.size() - 1));
            Component way = need("scope.way." + Math.floorMod(Math.round(blip(i, 1) / 45F), 8));
            return blip(i, 3) > 0 ? need("scope." + kind, blip(i, 2), way, blip(i, 3)) : need("scope." + kind, blip(i, 2), way);
        }

        @Override protected void words(GuiGraphics g) {
            super.words(g);
            fitted(g, need("scope.range", menu.reach()), TEXT_X, 23, TEXT_W, TEXT);
            if (heard() == 0) fitted(g, need("scope.nothing"), TEXT_X, 35, TEXT_W, DIM);
            for (int i = 0; i < Math.min(4, heard()); i++) fitted(g, line(i), TEXT_X + 8, 35 + i * 11, TEXT_W - 8, i == 0 ? WORKS : DIM);
        }

        @Override protected boolean tells(GuiGraphics g, int mouseX, int mouseY) {
            if (heard() > 0 && over(mouseX, mouseY, TEXT_X, 33, TEXT_W, 44)) {
                List<Component> lines = new ArrayList<>();
                for (int i = 0; i < heard(); i++) lines.add(line(i));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return true;
            }
            return super.tells(g, mouseX, mouseY);
        }
    }

    /** The dome from the side, standing on the ground, as wide as its upgrades make it. Working, light runs over it from the lens. */
    public static final class SkyShield extends GuardScreen {
        public SkyShield(GuardMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "sky_shield"); }

        @Override protected MachinePower.Spec spec() { return MachinePower.DEFLECTOR; }
        @Override protected Component burns() { return need("shield_cost"); }
        @Override String toggle() { return "shield"; }
        @Override Component upgradeDoes() { return need("upgrade.sky_shield", com.jayptucker.heroesevolved.helix.MeteorDeflector.guard(Math.min(menu.upgrades() + 1, GuardMenu.SLOTS - 1))); }

        @Override protected Says says() {
            if (menu.own(0) != 0) return Says.works(need("shield.holding"));
            Says stopped = stopped();
            return stopped != null ? stopped : Says.works(need("shield.watching"));
        }

        @Override protected void window(GuiGraphics g, float partial, int mouseX, int mouseY) {
            int u = menu.upgrades();
            float breath = 0.5F + 0.5F * Mth.sin(time(partial) * 0.09F);
            RenderSystem.setShaderColor(1, 1, 1, !menu.working() ? 0.3F : menu.own(0) != 0 ? 0.85F + 0.15F * breath : 0.5F + 0.2F * breath);
            part(g, PICTURE_X, PICTURE_Y, 256 + u % 2 * 100, 144 + u / 2 * 84, 100, 84);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            toggle(g, mouseX, mouseY);
        }

        @Override protected void words(GuiGraphics g) {
            super.words(g);
            fitted(g, need("shield.covers", menu.reach()), TEXT_X, 23, TEXT_W, TEXT);
            fitted(g, need("shield.up", menu.own(1)), TEXT_X, 34, TEXT_W, DIM);
            fitted(g, need("shield.shots", menu.own(2)), TEXT_X, 45, TEXT_W, DIM);
        }
    }
}
