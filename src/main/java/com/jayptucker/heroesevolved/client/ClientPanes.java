package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.invisibility.ForceGeometry;
import com.jayptucker.heroesevolved.invisibility.Found;
import com.jayptucker.heroesevolved.invisibility.Pane;
import com.jayptucker.heroesevolved.invisibility.PaneSolids;
import com.jayptucker.heroesevolved.network.PanePayload;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** The panes this client has been told of ({@link PanePayload}): what of each it may draw, and which are in its way. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientPanes {
    /** How long one that's gone is still drawn, and how long one lasts that nothing more is heard of. */
    public static final int GOING = 26;
    private static final int LOST = 60;

    public static final class Shown {
        public final int id, owner;
        public final Pane.Kind kind;
        public final float width, height;
        public Vec3 at, normal, end;
        public int wire;
        public float share, shareBefore;
        public List<Found.Patch> patches = List.of();
        /** When each patch was first heard of, so that it opens. */
        public final Map<Integer, Long> opened = new HashMap<>();
        public long born, heard, goneAt = -1, cracked = -1, hit = -1000;
        /** Where it was when it went, if it goes about with somebody. */
        private Vec3 lastAt, lastNormal;
        Shown(PanePayload p) { id = p.id(); owner = p.owner(); kind = Pane.Kind.values()[Math.clamp(p.kind(), 0, Pane.Kind.values().length - 1)]; width = p.width(); height = p.height(); }
        public boolean ours() { return (wire & PanePayload.OURS) != 0; }
        public boolean nobody() { return (wire & PanePayload.NOBODY) != 0; }
        public boolean gone() { return goneAt >= 0; }
        public float age(float partial) { return now() - born + partial; }
        public float gone(float partial) { return goneAt < 0 ? -1 : now() - goneAt + partial; }
        private LivingEntity carrier() { var level = Minecraft.getInstance().level; return kind.carried() && level != null && level.getEntity(owner) instanceof LivingEntity e ? e : null; }
        public Vec3 at(float partial) {
            LivingEntity e = gone() ? null : carrier();
            if (e != null) return lastAt = ForceGeometry.carriedAt(kind, e, partial);
            Vec3 p = lastAt != null ? lastAt : at;
            return kind == Pane.Kind.LIFT ? p.add(0, ForceGeometry.lifted(gone() ? goneAt - born : age(partial)), 0) : p;
        }
        public Vec3 normal(float partial) {
            LivingEntity e = gone() || kind.flat() ? null : carrier();
            return e != null ? lastNormal = ForceGeometry.carriedWay(kind, e, partial) : lastNormal != null ? lastNormal : normal;
        }
    }
    private static final Map<Integer, Shown> PANES = new HashMap<>();
    static { PaneSolids.client = ClientPanes::solids; }
    private ClientPanes() {}
    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(PanePayload p) {
        long now = now();
        Shown s = PANES.get(p.id());
        if ((p.wire() & PanePayload.GONE) != 0) {
            if (s == null || s.gone()) return;
            s.at(0); s.normal(0);
            s.wire = s.wire & ~PanePayload.FOE | p.wire(); s.goneAt = now;
            return;
        }
        if (s == null || s.gone()) { s = new Shown(p); s.born = now - p.age(); PANES.put(p.id(), s); }
        if (p.share() > s.share + .01F) s.hit = now;
        if (p.patches().size() < s.patches.size()) s.opened.clear();
        for (int i = 0; i < p.patches().size(); i++) if (!s.opened.containsKey(i)) s.opened.put(i, now);
        s.at = p.at(); s.normal = p.normal(); s.end = p.end(); s.wire = p.wire(); s.share = p.share(); s.patches = p.patches(); s.heard = now;
        s.cracked = (p.wire() & PanePayload.CRACKED) == 0 ? -1 : s.cracked < 0 ? now : s.cracked;
    }
    public static Collection<Shown> all() { return PANES.values(); }
    public static boolean any() { return !PANES.isEmpty(); }
    private static List<PaneSolids.Solid> solids() {
        if (PANES.isEmpty()) return List.of();
        List<PaneSolids.Solid> out = new ArrayList<>(PANES.size());
        for (Shown s : PANES.values()) if (!s.gone()) out.add(new PaneSolids.Solid(s.kind, s.at(0), s.normal(0), s.width, s.height, (s.wire & PanePayload.FOE) != 0));
        return out;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (PANES.isEmpty() || Minecraft.getInstance().isPaused()) return;
        long now = now();
        PANES.values().removeIf(s -> s.gone() ? now - s.goneAt > GOING : now - s.heard > LOST);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) PANES.clear(); }
}
