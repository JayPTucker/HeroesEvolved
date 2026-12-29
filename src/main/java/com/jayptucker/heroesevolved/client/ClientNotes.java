package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.invisibility.PaneSolids;
import com.jayptucker.heroesevolved.network.NoteOresPayload;
import com.jayptucker.heroesevolved.network.NotePayload;
import com.jayptucker.heroesevolved.network.SoundWallPayload;
import com.jayptucker.heroesevolved.sonic.Note;
import com.jayptucker.heroesevolved.sonic.Notes;
import com.jayptucker.heroesevolved.sonic.SonicGeometry;
import com.jayptucker.heroesevolved.sonic.Walls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The notes and the walls of sound this client has been told of ({@link NotePayload}, {@link SoundWallPayload}). Where a note's rings
 * are isn't told: it's worked out here as the server does it ({@link SonicGeometry#rings}), from when it was last heard of. Nothing's
 * heard through a wall of quiet, and nobody's soft feet are heard at all.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientNotes {
    /** How long one that's gone is still drawn, and how long one lasts that nothing more is heard of. */
    public static final int GOING = 14;
    private static final int LOST = 110;
    /** How many ways round the ground's felt out for a ring. */
    public static final int WAYS = 48;

    public static final class Shown {
        public final int id;
        public int owner, on, period, way;
        public Note.Kind kind;
        public float stops, reach, loud, rate;
        public boolean hard, broken;
        private Vec3 at, base;
        private float phase, slack;
        private long told, goneAt = -1;
        /** The ground round it, a step a block out along each way ({@link SonicGeometry#walk}), and where and when it was felt out. */
        private float[][] ground;
        private Vec3 groundBase;
        private long groundAt = -1000;
        Shown(int id) { this.id = id; }
        public boolean gone() { return goneAt >= 0; }
        public float gone(float partial) { return goneAt < 0 ? -1 : now() - goneAt + partial; }
        /** Its own ticks since it was sung. A late word is made up over a second, so no ring ever jumps. */
        public float phase(float partial) {
            float since = (gone() ? goneAt : now()) - told + (gone() ? 0 : partial);
            return phase + rate * since + slack * Math.max(0, 1 - since / 20);
        }
        public boolean sounding(float partial) { return !gone() && phase(partial) < stops && phase(partial) >= 0; }
        public Entity on() { var level = Minecraft.getInstance().level; return on < 0 || level == null ? null : level.getEntity(on); }
        public Vec3 at(float partial) {
            Entity e = gone() ? null : on();
            if (e == null) return at;
            return at = kind == Note.Kind.CARRIED ? SonicGeometry.shoulder(e, partial) : e.getPosition(partial).add(0, e.getBbHeight() * .6, 0);
        }
        public Vec3 base(float partial) {
            Entity e = gone() ? null : on();
            if (e == null || Minecraft.getInstance().level == null) return base;
            Vec3 feet = e.getPosition(partial);
            return base = SonicGeometry.base(Minecraft.getInstance().level, feet.add(0, .1, 0), 6);
        }
        /** How high the ground is {@code far} out along one of the {@link #WAYS}, or NaN where a ring doesn't get to. */
        public double ground(int way, double far) { return ground == null ? base.y : SonicGeometry.height(ground[Math.floorMod(way, WAYS)], far); }
        /** Feels it out again if it's moved, or if it's been a while (somebody may have built there). */
        public void feel(float partial) {
            var level = Minecraft.getInstance().level;
            Vec3 b = base(partial);
            long now = now();
            if (level == null || ground != null && now - groundAt < (on < 0 ? 20 : 3) && (groundBase.distanceToSqr(b) < .04 || now == groundAt)) return;
            if (ground == null) ground = new float[WAYS][];
            for (int i = 0; i < WAYS; i++) { double g = i * Math.PI * 2 / WAYS; ground[i] = SonicGeometry.walk(level, b, Math.cos(g), Math.sin(g), (int) Math.ceil(reach), kind == Note.Kind.BELL); }
            groundBase = b; groundAt = now;
        }
    }
    /** One of the walls. */
    public static final class Wall {
        public final int id;
        public int owner;
        public Walls.Kind kind;
        public boolean rolling, foe, broken;
        public float width;
        private Vec3 at, normal;
        private long born, until, told, goneAt = -1;
        Wall(int id) { this.id = id; }
        public boolean gone() { return goneAt >= 0; }
        public float gone(float partial) { return goneAt < 0 ? -1 : now() - goneAt + partial; }
        public float age(float partial) { return now() - born + partial; }
        public float left(float partial) { return until - now() - partial; }
        private LivingEntity carrier() { var level = Minecraft.getInstance().level; return !gone() && kind.carried() && level != null && level.getEntity(owner) instanceof LivingEntity e ? e : null; }
        public Vec3 normal(float partial) {
            LivingEntity e = carrier();
            return e == null ? normal : (normal = Vec3.directionFromRotation(0, e.getViewYRot(partial)));
        }
        public Vec3 at(float partial) {
            LivingEntity e = carrier();
            if (e != null) return at = kind == Walls.Kind.ROUND ? e.getPosition(partial) : SonicGeometry.wallAt(e.getPosition(partial), normal(partial));
            return rolling ? SonicGeometry.rolled(at, normal, (gone() ? goneAt : now()) - told + (gone() ? 0 : partial)) : at;
        }
    }
    private static final Map<Integer, Shown> NOTES = new HashMap<>();
    private static final Map<Integer, Wall> WALLS = new HashMap<>();
    /** Ore that's shining, and until when. */
    private static final Map<BlockPos, Long> ORES = new HashMap<>();
    static { PaneSolids.heard = ClientNotes::solids; }
    private ClientNotes() {}
    private static long now() { var level = Minecraft.getInstance().level; return level == null ? 0 : level.getGameTime(); }

    public static void accept(NotePayload p) {
        Shown s = NOTES.get(p.id());
        if ((p.wire() & NotePayload.GONE) != 0) {
            if (s == null || s.gone()) return;
            s.at(0); s.base(0);
            s.broken = (p.wire() & NotePayload.BROKEN) != 0;
            s.goneAt = now();
            return;
        }
        int way = (p.wire() & NotePayload.IN) != 0 ? SonicGeometry.IN : (p.wire() & NotePayload.BACK) != 0 ? SonicGeometry.BACK : SonicGeometry.OUT;
        boolean fresh = s == null || s.gone();
        if (fresh) NOTES.put(p.id(), s = new Shown(p.id()));
        float was = fresh ? p.phase() : s.phase(0), off = was - p.phase();
        s.slack = fresh || s.way != way || Math.abs(off) > 5 ? 0 : off;
        s.owner = p.owner(); s.kind = Note.Kind.values()[Math.clamp(p.kind(), 0, Note.Kind.values().length - 1)];
        s.at = p.at(); s.base = p.base(); s.on = p.on(); s.phase = p.phase(); s.rate = p.rate(); s.stops = p.stops(); s.period = p.period(); s.reach = Math.min(40, p.reach()); s.loud = p.loud();
        s.way = way; s.hard = (p.wire() & NotePayload.HARD) != 0; s.told = now();
    }
    public static void wall(SoundWallPayload p) {
        Wall w = WALLS.get(p.id());
        if ((p.wire() & SoundWallPayload.GONE) != 0) {
            if (w == null || w.gone()) return;
            w.at = w.at(0); w.normal(0); w.rolling = false;
            w.broken = (p.wire() & SoundWallPayload.BROKEN) != 0; w.goneAt = now();
            return;
        }
        if (w == null || w.gone()) WALLS.put(p.id(), w = new Wall(p.id()));
        w.owner = p.owner(); w.kind = Walls.Kind.values()[Math.clamp(p.kind() & SoundWallPayload.ROLLING - 1, 0, Walls.Kind.values().length - 1)];
        w.rolling = (p.kind() & SoundWallPayload.ROLLING) != 0; w.foe = (p.wire() & SoundWallPayload.FOE) != 0;
        w.at = p.at(); w.normal = p.normal(); w.width = p.width(); w.told = now(); w.born = now() - p.age(); w.until = now() + p.left();
    }
    public static void ores(NoteOresPayload p) { for (BlockPos at : p.at()) ORES.merge(at, now() + p.ticks(), Math::max); while (ORES.size() > 400) ORES.remove(ORES.keySet().iterator().next()); }

    public static Collection<Shown> all() { return NOTES.values(); }
    public static Collection<Wall> walls() { return WALLS.values(); }
    public static Map<BlockPos, Long> ores() { return ORES; }
    public static boolean any() { return !NOTES.isEmpty() || !WALLS.isEmpty(); }
    /** How many notes somebody has out that are still sounding: one ring at the throat for each. */
    public static int out(int owner, float partial) { int n = 0; for (Shown s : NOTES.values()) if (s.owner == owner && s.kind.counts && s.sounding(partial)) n++; return n; }

    private static List<PaneSolids.Solid> solids() {
        if (WALLS.isEmpty()) return List.of();
        List<PaneSolids.Solid> out = new ArrayList<>(WALLS.size());
        for (Wall w : WALLS.values()) if (!w.gone() && w.kind.solid() && !w.rolling && w.foe != (w.kind == Walls.Kind.FLOOR)) out.add(Walls.solid(w.kind, w.at(0), w.normal(0), w.width));
        return out;
    }

    /** Nothing's heard through a wall of quiet; and somebody whose feet are soft doesn't hear their own. */
    @SubscribeEvent public static void sound(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        Minecraft mc = Minecraft.getInstance();
        if (s == null || mc.level == null || mc.player == null || s.isRelative() || s.getAttenuation() == SoundInstance.Attenuation.NONE || s.getSource() == SoundSource.MUSIC || s.getSource() == SoundSource.MASTER) return;
        Vec3 at = new Vec3(s.getX(), s.getY(), s.getZ());
        for (Wall w : WALLS.values()) if (!w.gone() && w.kind == Walls.Kind.QUIET && Walls.crosses(w.at(0), w.normal(0), w.width, at, mc.gameRenderer.getMainCamera().getPosition())) { event.setSound(null); return; }
        if (!s.getLocation().getPath().endsWith(".step")) return;
        for (ClientReserves.Held h : ClientReserves.of(ModAbilities.SONIC_RESONANCE_ID.getPath())) {
            if (!h.flag(Notes.SOFT)) continue;
            Entity who = mc.level.getEntity(h.entity);
            if (who != null && who.position().distanceToSqr(at) < 1) { event.setSound(null); return; }
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused()) return;
        long now = now();
        if (!NOTES.isEmpty()) NOTES.values().removeIf(s -> s.gone() ? now - s.goneAt > GOING : now - s.told > LOST);
        if (!WALLS.isEmpty()) WALLS.values().removeIf(w -> w.gone() ? now - w.goneAt > GOING : now - w.told > LOST || now > w.until + 20);
        if (!ORES.isEmpty()) ORES.values().removeIf(until -> now > until);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) { NOTES.clear(); WALLS.clear(); ORES.clear(); } }
}
