package com.jayptucker.heroesevolved.client.screen;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.formula.CentrifugeMenu;
import com.jayptucker.heroesevolved.formula.SynthesisStationMenu;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.registry.ModMenus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** The two lab machines: a rotor that really spins, and a bench of glass that fills. Everything round them is {@link MachineScreen}'s. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class LabScreens {
    private LabScreens() {}

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(ModMenus.CENTRIFUGE.get(), CentrifugeScreen::new);
        event.register(ModMenus.SYNTHESIS_STATION.get(), SynthesisStationScreen::new);
    }

    /** Minutes and seconds, the seconds always two figures. */
    static String clock(int ticks) {
        int s = Mth.ceil(ticks / 20F);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /**
     * The Centrifuge: what goes in on the left (with a book under it, for an enchanted thing), the rotor, what comes out on the right.
     * The lamps round the rotor come on one after another as the spin goes on, and the pipes run while it does.
     */
    public static final class CentrifugeScreen extends MachineScreen<CentrifugeMenu> {
        public static final int ROTOR_X = 93, ROTOR_Y = 24, ROTOR = 63;
        private static final int FRAMES = 6, RING_X = 87, RING_Y = 18, RING = 75, PIPE_Y = 52;
        private static final int[][] PIPES = {{62, 88}, {160, 181}};

        public CentrifugeScreen(CentrifugeMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "centrifuge"); }

        @Override protected MachinePower.Spec spec() { return MachinePower.CENTRIFUGE; }
        @Override protected Component burns() { return need("spin_cost", n(MachinePower.CENTRIFUGE.perTick()), MachinePower.METALS.corona(), MachinePower.CENTRIFUGE.corona()); }

        private boolean spinning() { return menu.charged() && menu.progress() > 0 && menu.waiting() == null; }

        @Override
        protected Says says() {
            String wants = menu.wants();
            if (wants == null) return Says.works(need("spinning", clock(menu.total() - menu.progress())));
            if (wants.equals("load") || wants.equals("done")) return Says.idle(need("spin." + wants));
            if (wants.equals("more")) {
                CentrifugeBlockEntity.Spin spin = CentrifugeBlockEntity.spin(minecraft.level, menu.getSlot(CentrifugeBlockEntity.INPUT).getItem());
                return Says.wants(need("spin.more", spin == null ? 0 : spin.in().getCount()));
            }
            return Says.wants(need(wants.equals("book") ? "spin.book" : wants));
        }

        @Override
        protected void window(GuiGraphics g, float partial, int mouseX, int mouseY) {
            boolean spinning = spinning();
            int frame = spinning ? 1 + Mth.floor(time(partial) * 2) % FRAMES : 0;
            part(g, ROTOR_X, ROTOR_Y, 256 + frame % 4 * 64, 64 + frame / 4 * 64, ROTOR, ROTOR);
            if (spinning) for (int[] pipe : PIPES) {
                // Bright beads run along it, left to right.
                int run = Mth.floor(time(partial) * 1.5F) % 8;
                for (int x = pipe[0] + 3; x < pipe[1] - 3; x++) if ((x - run + 80) % 8 < 5) part(g, x, PIPE_Y, 256, 272, 1, 6);
            }
            ring(g, Mth.clamp((menu.progress() + (spinning ? partial : 0)) / menu.total(), 0, 1));
        }

        /** The first {@code share} of the thirty lamps, from the top round: each is lit by laying its own little square of the lit ring over it. */
        private void ring(GuiGraphics g, float share) {
            for (int i = 0; i < Math.round(share * 30); i++) {
                double a = Math.toRadians(i * 12 + 6 - 90);
                int x = (int) Math.round(RING / 2.0 + Math.cos(a) * 34.6) - 3, y = (int) Math.round(RING / 2.0 + Math.sin(a) * 34.6) - 3;
                int x0 = Math.max(0, x), y0 = Math.max(0, y), w = Math.min(RING, x + 6) - x0, h = Math.min(RING, y + 6) - y0;
                part(g, RING_X + x0, RING_Y + y0, 256 + x0, 192 + y0, w, h);
            }
        }
    }

    /**
     * The Synthesis Station: a reagent over three vials on a copper manifold, a Helix Coil that glows while it works, and the column on
     * the right, which fills and bubbles as a brew goes on.
     */
    public static final class SynthesisStationScreen extends MachineScreen<SynthesisStationMenu> {
        public static final int COLUMN_X = 196, COLUMN_Y = 25, COLUMN_W = 16, COLUMN_H = 68;

        public SynthesisStationScreen(SynthesisStationMenu menu, Inventory inventory, Component title) { super(menu, inventory, title, "synthesis_station"); }

        @Override protected MachinePower.Spec spec() { return MachinePower.SYNTHESIS; }
        @Override protected Component burns() { return need("energy_use", n(MachinePower.SYNTHESIS.perTick()), MachinePower.SYNTHESIS.corona()); }

        @Override
        protected Says says() {
            String wants = menu.wants();
            if (menu.brewTime() > 0 && menu.waiting() == null) return Says.works(need("brewing", clock(menu.brewTime())));
            if (wants == null) return Says.works(need("brew.starting"));
            if (wants.equals("load")) return Says.idle(need("brew.load"));
            return Says.wants(need(wants.equals("reagent") || wants.equals("nothing") ? "brew." + wants : wants));
        }

        @Override
        protected void window(GuiGraphics g, float partial, int mouseX, int mouseY) {
            int brew = menu.brewTime();
            if (brew <= 0) return;
            if (menu.waiting() == null) {
                part(g, 20, 24, 256, 136, 28, 70);
                part(g, 48, 43, 290, 64, 150, 31);
            }
            float done = 1 - (brew - partial) / menu.total();
            int height = Mth.clamp(Mth.ceil(COLUMN_H * done), 1, COLUMN_H), floor = COLUMN_Y + COLUMN_H;
            part(g, COLUMN_X, floor - height, 256, 64 + COLUMN_H - height, COLUMN_W, height);
            // Bubbles rise through what has filled so far, each on its own lane and pace.
            float time = time(partial);
            for (int i = 0; i < 6 && height > 7; i++) {
                float rise = (time * (0.6F + 0.15F * i) + i * 17) % (height - 5);
                int size = i % 2 == 0 ? 4 : 3;
                part(g, COLUMN_X + 1 + i * 5 % (COLUMN_W - size - 1), floor - size - 1 - (int) rise, size == 4 ? 276 : 281, 64, size, size);
            }
        }
    }
}
