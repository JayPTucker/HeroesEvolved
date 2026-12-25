package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.HangingCutsPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The cuts hanging in the air that this client knows of ({@link HangingCutsPayload}); {@code setpiece/SecondArt} draws them. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientCuts {
    /** How long a landing cut burns, and one that ran out takes to go, in ticks. */
    public static final int LANDING = 9, GOING = 12;

    public static final class Cut {
        public final int id, owner, kind;
        public final List<Vec3> inner, tip;
        /** When it was left, and when it landed or went (or -1), in game time. */
        public final long made;
        public long landed = -1, gone = -1;
        private Cut(int owner, HangingCutsPayload.Line line, long made) { this.owner = owner; id = line.id(); kind = line.kind(); inner = curved(line.inner()); tip = curved(line.tip()); this.made = made; }
    }
    private static final Map<Integer, Cut> CUTS = new LinkedHashMap<>();
    /** Points between each two the server sent, on the curve through them all: an edge has no corners. */
    private static final int BETWEEN = 3;

    private static List<Vec3> curved(List<Vec3> at) {
        int n = at.size();
        if (n < 4 || n > 40) return at;
        List<Vec3> out = new java.util.ArrayList<>(n * BETWEEN);
        for (int i = 0; i < n - 1; i++) {
            Vec3 a = at.get(Math.max(0, i - 1)), b = at.get(i), c = at.get(i + 1), d = at.get(Math.min(n - 1, i + 2));
            for (int j = 0; j < BETWEEN; j++) {
                double t = j / (double) BETWEEN, t2 = t * t, t3 = t2 * t;
                out.add(b.scale(2).add(c.subtract(a).scale(t)).add(a.scale(2).subtract(b.scale(5)).add(c.scale(4)).subtract(d).scale(t2))
                        .add(b.scale(3).subtract(a).subtract(c.scale(3)).add(d).scale(t3)).scale(.5));
            }
        }
        out.add(at.getLast());
        return List.copyOf(out);
    }

    private ClientCuts() {}

    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void receive(HangingCutsPayload p) {
        long now = now();
        for (HangingCutsPayload.Line line : p.lines()) {
            if (p.what() == HangingCutsPayload.HANG) { if (line.tip().size() > 1) CUTS.put(line.id(), new Cut(p.owner(), line, now)); continue; }
            Cut cut = CUTS.get(line.id());
            if (cut == null) continue;
            if (p.what() == HangingCutsPayload.LAND) cut.landed = now; else cut.gone = now;
        }
    }

    public static boolean any() { return !CUTS.isEmpty(); }
    public static Collection<Cut> all() { return CUTS.values(); }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (CUTS.isEmpty() || Minecraft.getInstance().isPaused()) return;
        long now = now();
        CUTS.values().removeIf(c -> c.landed >= 0 && now - c.landed > LANDING || c.gone >= 0 && now - c.gone > GOING || now < c.made
                || now - c.made > com.jayptucker.heroesevolved.time.HangingCuts.KEEPS + 60);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) CUTS.clear(); }
}
