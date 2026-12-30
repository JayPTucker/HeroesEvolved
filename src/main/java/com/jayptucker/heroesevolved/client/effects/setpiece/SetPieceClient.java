package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientProjectileTime;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import com.mojang.math.Axis;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The set pieces playing now, and drawing them: solid parts after the world's entities, then the
 * see-through and glowing parts after particles. Every piece is a pure function of its age, so it looks
 * the same to everyone watching and needs nothing from the server once it has started.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SetPieceClient {
    /** One piece playing: where, toward what, how big, what it follows, its seed, and the game tick it began. */
    public record Active(Piece piece, Vec3 origin, Vec3 target, float scale, int entity, int seed, long start, double clockStart, Hold hold) {
        public Active(Piece piece, Vec3 origin, Vec3 target, float scale, int entity, int seed, long start) {
            this(piece, origin, target, scale, entity, seed, start,
                    com.jayptucker.heroesevolved.client.ClientMobTime.start(entity, start), new Hold());
        }
        /** Its age: the clock it follows (a mob's own, or the world's), less the ticks stopped time has held it. */
        public float age(float partial) {
            if (hold.frozen) return (float) hold.frozenAt;
            // Slowed, it moves between ticks at the field's pace too, so it never runs ahead and snaps back.
            return (float) (hold.rate >= 1 ? clock(partial) - hold.offset : clock(0) - hold.offset + partial * hold.rate);
        }
        /** The clock it follows, from when it began, with nothing held. */
        double clock(float partial) {
            return com.jayptucker.heroesevolved.client.ClientMobTime.elapsed(entity, clockStart, partial);
        }
        /** Where it is now: on the entity it follows (at its feet), or where it was cast. */
        public Vec3 at(Canvas canvas) {
            if (entity >= 0 && canvas.level != null) {
                Entity e = canvas.level.getEntity(entity);
                if (e != null) return e.getPosition(canvas.partial);
            }
            return origin;
        }
        public Entity bound(Canvas canvas) { return entity >= 0 && canvas.level != null ? canvas.level.getEntity(entity) : null; }
        /** The way it faces: from where it was cast toward its target, level. */
        public Vec3 facing() {
            Vec3 d = target.subtract(origin).multiply(1, 0, 1);
            return d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
        }
    }

    /**
     * How far bent time has held a piece back (Trello #292): in stopped time its age is pinned (a jolt or a frost blast
     * hangs where it is), in slowed time it runs at the field's pace, and when time runs again it goes on from there.
     * Pinned rather than counted, because its age follows the server-synced world clock and client ticks don't: counting
     * let a stopped piece creep a tick every second or so.
     */
    public static final class Hold {
        /** Ticks it has been held back in all, before now. */
        double offset;
        /** Stopped now, at this age. */
        boolean frozen;
        double frozenAt;
        /** The pace it ran at over the last tick (1: its own). */
        float rate = 1;
        void tick(Active a, float rate) {
            double clock = a.clock(0);
            if (rate <= 0) {
                if (!frozen) { frozenAt = clock - offset; frozen = true; }
            } else {
                if (frozen) { offset = clock - frozenAt; frozen = false; }
                // A slowed tick: it moved {@code rate} of the tick the clock moved.
                else if (rate < 1) offset += 1 - rate;
            }
            this.rate = Math.max(0, rate);
        }
    }

    /** A piece that flies from its caster's hand gets this long to leave it before stopped time holds it. */
    static float leave(Piece piece) { return Math.min(3, piece.ticks / 3F); }

    /**
     * Hazards left on the ground, which are nobody's: a traveller standing in one doesn't lend it their pace, so it is
     * drawn for exactly as long as the server keeps it (endgame/EndBattle.Encounter.runs).
     */
    private static final java.util.Set<Piece> HAZARDS = java.util.EnumSet.of(Piece.END_BATTLE_POOL, Piece.END_BATTLE_WAVE, Piece.INHERIT_BURN);

    /** What of Sylar's ends when his blow is broken off: his marks, and what he holds while he winds up. */
    private static final java.util.Set<Piece> BROKEN_OFF = java.util.EnumSet.of(Piece.INHERIT_MARK, Piece.INHERIT_HAUL, Piece.INHERIT_BREATH, Piece.INHERIT_ENDINGS,
            Piece.INHERIT_CATCH, Piece.INHERIT_SEND, Piece.INHERIT_ROCK, Piece.INHERIT_SIPHON, Piece.INHERIT_COPY, Piece.INHERIT_FINGER, Piece.INHERIT_HUNGER);

    /**
     * The pace bent time lets {@code a} run at this tick: 0 stopped, 1/n slowed, 1 its own. A piece on a mob follows the
     * mob's own clock, which already bends; the time power's own pieces (TIME_*) keep their pace, as its field does. A
     * piece on someone who moves in bent time (the traveller, a speedster, a guest) keeps its pace, except one that
     * flies away from them into the field, which slows or hangs once it has left the hand; so does one on whoever holds
     * light, or a friend of theirs in it (the Red Signal Lamp's own beams ran at a sixth and outlived its light by five
     * seconds). Anything else runs at the
     * pace of the field it is in (for a shot, the slower of where it left and where it lands), area or server-wide.
     */
    static float rate(Active a, ClientLevel level) {
        if (level.getGameTime() < a.start || a.piece.name().startsWith("TIME_")) return 1;
        Entity e = a.entity >= 0 ? level.getEntity(a.entity) : null;
        if (e instanceof net.minecraft.world.entity.Mob) return 1;
        boolean mover = e != null ? com.jayptucker.heroesevolved.client.ClientTimeFlow.style(e) != com.jayptucker.heroesevolved.time.TimeFlow.NONE
                : !HAZARDS.contains(a.piece) && com.jayptucker.heroesevolved.client.ClientTimeFlow.moverNear(a.origin.x, a.origin.y, a.origin.z, 2.5);
        boolean flies = a.origin.distanceToSqr(a.target) > 2.25;
        float own = e != null ? com.jayptucker.heroesevolved.client.ClientTimeFlow.fieldRate(e) : rateAt(a.origin);
        if (!flies) return mover ? 1 : own;
        // (Whoever holds light, or a friend of theirs in it, moves as a traveller does: they aren't slowed, and what has left them is.)
        if (mover || e != null && own >= 1 && rateAt(e.position()) < 1) return a.age(0) >= leave(a.piece) ? rateAt(a.target) : 1;
        return Math.min(rateAt(a.origin), rateAt(a.target));
    }

    /** Server fields only: a scene's slowed film (the Last Day) times its own pieces. */
    private static float rateAt(Vec3 at) { return com.jayptucker.heroesevolved.client.ClientTimeFlow.fieldRate(at.x, at.y, at.z); }

    /** The playing pieces. Its structural change count says when {@link #PRESENT} must be worked out again. */
    private static final class Playing extends ArrayList<Active> {
        int changes() { return modCount; }
    }
    private static final Playing ACTIVE = new Playing();
    /** Which pieces are playing at all (by ordinal), as of {@link #presentAt} changes to {@link #ACTIVE}. */
    private static final boolean[] PRESENT = new boolean[Piece.values().length];
    private static int presentAt = -1;
    private static ClientLevel world;
    private static final Canvas CANVAS = new Canvas();

    private SetPieceClient() {}

    public static void add(SetPiecePayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        Piece piece = Piece.byId(payload.piece());
        com.jayptucker.heroesevolved.client.ClientGeiger.heard(piece, payload.entity());
        if (level == null || piece == null || !Double.isFinite(payload.origin().lengthSqr()) || !Double.isFinite(payload.target().lengthSqr())
                || !Float.isFinite(payload.scale())) return;
        if (world != level) { ACTIVE.clear(); world = level; }
        if (piece == Piece.CRYO_TERRAIN_FROST) {
            ACTIVE.removeIf(a -> a.piece == piece && a.origin.equals(payload.origin()));
            if (payload.scale() >= 1) return;
        }
        if (com.jayptucker.heroesevolved.client.HeavyBodies.takes(payload, piece, level)) return;
        // A standing thing whose cast ended early goes to its last moments, and fades as it would have.
        if (piece == Piece.CAST_OVER) {
            long begun = level.getGameTime() - Math.max(0, (long) payload.target().x - 12);
            ACTIVE.replaceAll(a -> a.piece.ordinal() == payload.seed() && a.start > begun && a.origin.distanceToSqr(payload.origin()) < .01
                    ? new Active(a.piece, a.origin, a.target, a.scale, a.entity, a.seed, begun) : a);
            return;
        }
        // A combo cut short: every combo piece bound to that body stops for good (the cut itself lasts two ticks).
        if (piece == Piece.ULT_CUT && payload.entity() >= 0)
            ACTIVE.removeIf(a -> a.entity == payload.entity() && a.piece.name().startsWith("COMBO_"));
        // Sylar's blow broken off (endgame/Inheritance): what was still coming never comes.
        if (piece == Piece.INHERIT_CANCEL && payload.entity() >= 0)
            ACTIVE.removeIf(a -> a.entity == payload.entity() && BROKEN_OFF.contains(a.piece));
        // The chain between two of them is broken, or shut (endgame/SealShackles): it stops standing there.
        if (piece == Piece.END_SHACKLE_ENDS && payload.entity() >= 0) ACTIVE.removeIf(a -> a.entity == payload.entity() && a.piece == Piece.END_SHACKLE);
        // The Dragon's (endgame/SealFight), the same: only what has already left it still lands.
        if (piece == Piece.END_BATTLE_CANCEL && payload.entity() >= 0) {
            Entity dragon = level.getEntity(payload.entity());
            ACTIVE.removeIf(a -> a.entity == payload.entity() && SealArt.calledOff(a, dragon));
        }
        // Eclipse armour's Totality, or its ring of fire, told again while it is on: it stands on without falling afresh.
        if (TotalityArt.PIECES.contains(piece) && payload.entity() >= 0) {
            Active was = null;
            for (Active a : ACTIVE) if (a.piece == piece && a.entity == payload.entity()) was = a;
            ACTIVE.removeIf(a -> TotalityArt.PIECES.contains(a.piece) && a.entity == payload.entity());
            if ((piece == Piece.TOTALITY || piece == Piece.RINGFIRE) && was != null && was.scale == payload.scale()) {
                ACTIVE.add(new Active(piece, payload.origin(), payload.target(), payload.scale(), payload.entity(), payload.seed(), Math.max(was.start, level.getGameTime() - TotalityArt.STANDS)));
                return;
            }
        }
        // A shield shows one bubble: a wider one takes the old one's place, and the same again stands on without growing afresh.
        if (piece == Piece.SKY_BUBBLE) {
            boolean same = ACTIVE.stream().anyMatch(a -> a.piece == piece && a.origin.equals(payload.origin()) && a.target.equals(payload.target()));
            ACTIVE.removeIf(a -> a.piece == piece && a.origin.equals(payload.origin()));
            if (same) {
                ACTIVE.add(new Active(piece, payload.origin(), payload.target(), payload.scale(), payload.entity(), payload.seed(), level.getGameTime() - SkyArt.STANDS));
                return;
            }
        }
        // Radioactivity's thrown piece is told again as it goes: the new telling takes the old one's place.
        if (piece == Piece.FORCE_KEPT || piece == Piece.FORCE_PLATE) ACTIVE.removeIf(a -> a.piece == piece && a.seed == payload.seed());
        if (piece == Piece.RAD_PIECE) ACTIVE.removeIf(a -> a.piece == piece && a.seed >> 1 == payload.seed() >> 1);
        if (ACTIVE.size() >= 96) ACTIVE.removeFirst();
        ACTIVE.add(new Active(piece, payload.origin(), payload.target(), Math.clamp(payload.scale(), 0.05F, 64), payload.entity(), payload.seed(),
                level.getGameTime() + Math.min(payload.delay(), 200)));
    }

    /** Starts a piece that began at game tick {@code start} (in the past, for someone arriving late). */
    public static void startedAt(Piece piece, Vec3 origin, Vec3 target, float scale, int entity, int seed, long start) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        if (world != level) { ACTIVE.clear(); world = level; }
        if (ACTIVE.size() >= 96) ACTIVE.removeFirst();
        ACTIVE.add(new Active(piece, origin, target, scale, entity, seed, start));
    }

    /** Plays a piece here only, for previews and for pieces the client starts itself. */
    public static void play(Piece piece, Vec3 origin, Vec3 target, float scale, int entity, int seed) {
        add(new SetPiecePayload(piece.ordinal(), origin, target, scale, entity, seed, 0));
    }

    /** Whether {@code piece} is playing on the body with this id. */
    public static boolean on(Piece piece, int entity) {
        if (!playing(piece)) return false;
        for (Active a : ACTIVE) if (a.piece == piece && a.entity == entity) return true;
        return false;
    }

    /** Nothing playing: per-frame drawers that only follow pieces ask this before building lists. */
    public static boolean idle() { return ACTIVE.isEmpty(); }

    /**
     * Whether a later piece of one of {@code by} has started on the same entity (or, unbound, at the same place) and
     * so replaces {@code a}: a held field that was crushed, popped or thrown stops drawing at once. A newer copy of the
     * same piece only replaces it once it has faded in.
     * <p>
     * Asked by most held pieces in every pass of every frame, and usually none of {@code by} is playing at all: that is
     * answered from {@link #PRESENT} without walking every piece (December 2026 performance audit).
     */
    public static boolean superseded(Active a, java.util.Set<Piece> by, long now) {
        if (!anyPlaying(by)) return false;
        for (Active o : ACTIVE)
            if (o != a && o.start >= a.start && by.contains(o.piece) && replaces(o, a)) return true;
        return false;
    }

    /** As {@link #superseded(Active, java.util.Set, long)} with one piece, so callers need not build a set each frame. */
    public static boolean superseded(Active a, Piece by, long now) {
        if (!playing(by)) return false;
        for (Active o : ACTIVE)
            if (o != a && o.start >= a.start && o.piece == by && replaces(o, a)) return true;
        return false;
    }

    /**
     * Whether {@code a}, unbound, has been sent again in the same place since: for one that is told how old it is each time, so the
     * new copy goes on from the old one's last frame and the two are never drawn over each other.
     */
    static boolean retold(Active a) {
        boolean after = false;
        for (Active o : ACTIVE) {
            if (o == a) after = true;
            else if (after && o.piece == a.piece && o.origin.equals(a.origin) && o.target.equals(a.target)) return true;
        }
        return false;
    }

    /** Whether {@code a} is one that was already playing on the same body, sent again: it has nothing to open, and goes straight on. */
    static boolean goesOn(Active a) {
        for (Active o : ACTIVE) if (o != a && o.piece == a.piece && o.entity == a.entity && o.start < a.start) return true;
        return false;
    }

    /** {@code o}, a later piece of the right kind, takes {@code a}'s place: same body, or (unbound) same place. */
    private static boolean replaces(Active o, Active a) {
        return (o.piece != a.piece || o.age(0) >= 2)
                && (a.entity >= 0 ? o.entity == a.entity : o.origin.equals(a.origin) && o.target.equals(a.target));
    }

    private static boolean anyPlaying(java.util.Set<Piece> pieces) {
        for (Piece piece : pieces) if (playing(piece)) return true;
        return false;
    }

    private static boolean playing(Piece piece) {
        if (presentAt != ACTIVE.changes()) {
            java.util.Arrays.fill(PRESENT, false);
            for (Active o : ACTIVE) PRESENT[o.piece.ordinal()] = true;
            presentAt = ACTIVE.changes();
        }
        return PRESENT[piece.ordinal()];
    }

    /** Stops everything playing, for previews. */
    public static void clear() { ACTIVE.clear(); }

    /** The newest forming-ice spray also steers the caster's arms. */
    public static Vec3 cryoCastTarget(int entityId) {
        if (world == null || Minecraft.getInstance().level != world) return null;
        long now = world.getGameTime();
        for (Active a : ACTIVE.reversed())
            if (a.piece == Piece.CRYO_CAST && a.entity == entityId && now >= a.start && now - a.start <= 8)
                return a.target;
        return null;
    }

    /** The newest running copy of {@code piece} bound to {@code entity}, or null. */
    public static Active boundTo(Piece piece, int entity) {
        if (world == null || Minecraft.getInstance().level != world) return null;
        long now = world.getGameTime();
        Active best = null;
        for (Active a : ACTIVE)
            if (a.piece == piece && a.entity == entity && now >= a.start && a.age(0) <= piece.ticks && (best == null || a.start > best.start))
                best = a;
        return best;
    }

    /** Every running piece bound to {@code entity} (for drawing that entity's body differently, as {@code BodyCopies} does). */
    static List<Active> on(int entity) {
        // Asked for every living body drawn (and every one culled, by BodyCopyBoundsMixin) each frame: read-only, and
        // nothing allocated for the usual body that has no piece.
        if (world == null || ACTIVE.isEmpty() || Minecraft.getInstance().level != world) return List.of();
        long now = world.getGameTime();
        List<Active> out = null;
        for (Active a : ACTIVE)
            if (a.entity == entity && now >= a.start && now - a.start <= a.piece.ticks) {
                if (out == null) out = new ArrayList<>(2);
                out.add(a);
            }
        return out == null ? List.of() : out;
    }

    /** The entities that running pieces whose names begin with {@code family} are bound to. */
    static java.util.Set<Integer> riding(String family) {
        if (world == null || ACTIVE.isEmpty() || Minecraft.getInstance().level != world) return java.util.Set.of();
        java.util.Set<Integer> out = new java.util.HashSet<>();
        for (Active a : ACTIVE) if (a.entity >= 0 && a.piece.name().startsWith(family)) out.add(a.entity);
        return out;
    }

    /** Every copy of {@code piece} that has started and not yet ended. */
    public static List<Active> running(Piece piece) {
        List<Active> out = new ArrayList<>();
        if (world == null || Minecraft.getInstance().level != world || ACTIVE.isEmpty()) return out;
        long now = world.getGameTime();
        for (Active a : ACTIVE) if (a.piece == piece && now >= a.start && a.age(0) <= piece.ticks) out.add(a);
        return out;
    }

    /** Where each running copy of {@code piece} is now: on its entity if it rides one, else where it was cast. */
    public static List<Vec3> where(Piece piece) {
        List<Vec3> out = new ArrayList<>();
        if (world == null || Minecraft.getInstance().level != world) return out;
        long now = world.getGameTime();
        for (Active a : ACTIVE) {
            if (a.piece != piece || now < a.start) continue;
            Entity e = a.entity >= 0 ? world.getEntity(a.entity) : null;
            out.add(e != null ? e.position() : a.origin);
        }
        return out;
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { ACTIVE.clear(); world = null; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (world != level) { ACTIVE.clear(); world = level; }
        if (level == null) return;
        boolean bent = com.jayptucker.heroesevolved.client.ClientTimeFlow.active();
        for (Active a : ACTIVE) {
            a.hold.tick(a, bent ? rate(a, level) : 1);
        }
        ACTIVE.removeIf(a -> expired(a, level, a.age(0)));
    }

    private static boolean expired(Active a, ClientLevel level, float age) {
        if (age <= a.piece.ticks) return false;
        return a.piece != Piece.RAD_CHARGE || RadiationArt.reactorCharge(a, level) < 0;
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        boolean solid = event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
        if (!solid && event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ACTIVE.isEmpty() && !SurfaceWake.live(mc.level) && !SpeedArt.live() && !RewindArt.live() && !FlightArt.live()
                && !PyroArt.live() && !EmberArt.live() && !ShapeArt.live() && !WaterArt.live() && !PitArt.live() && !StillArt.live() && !CryoConstructArt.live(mc.level) && !ClientProjectileTime.hasControlledShots()
                && !com.jayptucker.heroesevolved.client.effects.intro.LastDayArt.live() && !com.jayptucker.heroesevolved.client.effects.intro.GuideArt.live()
                && !ComboArt.live() && !GiftArt.live() && !VillageArt.flaresLive() && !OverloadArt.live() && !MeteorArt.live() && !BuildArt.live() && !CompanyArt.live() && !RiftwingArt.live() && !FreighterArt.live() && !LighthouseArt.live() && !TunnelArt.live() && !SignalmanArt.live() && !KeeperArt.live() && !ChargeArt.live()
                && !SlowTimeArt.live() && !SuperchargeArt.live() && !SonicArt.live() && !NoteArt.live() && !TowArt.live() && !ThoughtArt.live() && !SylarArt.live() && !TimeArt.guestsLive() && !LastCutArt.live() && !PlungeArt.live()
                && !LandfallArt.live() && !LampArt.live() && !NoonArt.live() && !KiteArt.live() && !LastNightArt.live() && !GuyArt.live() && !AuroraBody.live() && !SunbornBody.live() && !WorldwalkingBody.live() && !RedshiftBody.live()
                && !HeavyweightBody.live() && !PaneArt.live()
                && !InheritanceArt.live()
                && !ShadeBody.live()
                && !OvergrowthBody.live()
                && !EntropyBody.live()
                && !DupBody.live()
                && !MirageBody.live()
                && !AssemblyWorks.live() && !FarHandsArt.live() && !MimicBody.live()
                && !CircuitArt.live() && !SecondArt.live() && !TimeFieldArt.live()
                && !BeatArt.live()
                && !GirdersArt.live()
                && !BeamArt.live() && !ShipArt.live() && !TowerArt.live() && !CrashArt.live() && !ReunionArt.live() && !SupperArt.live() && !StreetArt.live()
                && !TrueBlueArt.live() && !FieldArt.live()
                && !com.jayptucker.heroesevolved.client.effects.intro.IntroScene.isStill()) return;
        if (world != mc.level) { ACTIVE.clear(); world = mc.level; }
        Vec3 camera = event.getCamera().getPosition();
        Canvas c = CANVAS;
        c.cx = camera.x; c.cy = camera.y; c.cz = camera.z;
        c.partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        c.level = mc.level;
        c.daylight = net.minecraft.util.Mth.clamp(mc.level.getSkyDarken(c.partial), 0.2F, 1);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        try {
            if (solid) {
                // Whose outlines Shade's shadows need, and the world from beneath: before the passes, each with a mesh of its own.
                ShadeBody.prepare(c);
                MimicFigures.prepare(c);
                ShadeBeneath.draw(c);
                RenderSystem.enableDepthTest();
                RenderSystem.disableCull();
                RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
                RenderSystem.depthMask(true);
                RenderSystem.disableBlend();
                pass(c, Canvas.Pass.SOLID);
                blocks(c, event.getPoseStack());
                items(c, event.getPoseStack());
                // Creatures drawn from their own models (Worst Fear's), after the mesh: their render types change the
                // state the mesh is drawn with.
                BodyCopies.figures();
            } else {
                // On Fabulous this stage draws into the particle layer; a lightning draw before us rebinds the main one.
                var particles = event.getLevelRenderer().getParticlesTarget();
                if (particles != null) particles.bindWrite(false);
                RenderSystem.depthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                // Under a shader pack, lifted to hold their own against the pack's brighter sky (EffectShaders.lift).
                float lift = com.jayptucker.heroesevolved.client.effects.EffectShaders.lift();
                RenderSystem.setShaderColor(lift, lift, lift, 1);
                com.jayptucker.heroesevolved.client.effects.EffectShaders.light(true);
                pass(c, Canvas.Pass.SOFT);
                // A Mirage's half-slid slices are see-through and wear real textures, so they are kept until now.
                LieSkin.panes();
                // Air that bends, under the light drawn next.
                Refraction.flush();
                // Light worked out per pixel: stars, glass, plasma, and what falls on the ground.
                Radiance.flush(c);
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                pass(c, Canvas.Pass.GLOW);
                NoteArt.ores(c);
                AssemblyActs.through(c);
            }
        } finally {
            com.jayptucker.heroesevolved.client.effects.EffectShaders.light(false);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
        }
    }

    /**
     * The real blocks the SOLID pass queued ({@link Canvas#block}): each drawn with its own model, so rock torn out of the
     * ground wears that ground's texture, lit by the light where it is (or just above it, inside the ground).
     */
    private static void blocks(Canvas c, PoseStack pose) { blocks(c, pose, -1); }

    /** The same, all in {@code lit} light (packed) if it isn't negative: a stage of its own has no light where its blocks are. */
    static void blocks(Canvas c, PoseStack pose, int lit) {
        if (c.blocks.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        var renderer = mc.getBlockRenderer();
        RenderSystem.enableCull();
        try {
            for (Canvas.BlockPiece b : c.blocks) {
                BlockPos at = BlockPos.containing(b.x(), b.y(), b.z());
                int here = LevelRenderer.getLightColor(c.level, at), above = LevelRenderer.getLightColor(c.level, at.above());
                // Where a real block has just been set down in the same place it is dark inside: the light beside it is what falls on this one.
                if (here == 0 && above == 0) for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) here = Math.max(here, LevelRenderer.getLightColor(c.level, at.relative(side)));
                int light = lit >= 0 ? lit : LightTexture.pack(Math.max(LightTexture.block(here), LightTexture.block(above)),
                        Math.max(LightTexture.sky(here), LightTexture.sky(above)));
                pose.pushPose();
                try {
                    pose.translate(b.x() - c.cx, b.y() - c.cy, b.z() - c.cz);
                    pose.mulPose(Axis.YP.rotation(-b.yaw()));
                    pose.mulPose(Axis.XP.rotation(b.pitch()));
                    pose.mulPose(Axis.ZP.rotation(b.roll()));
                    pose.scale(b.sx() * 2, b.sy() * 2, b.sz() * 2);
                    pose.translate(-.5, -.5, -.5);
                    // A stage of its own has no country round it to take its green from.
                    if (lit >= 0) renderer.renderSingleBlock(b.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                    else LooseBlock.draw(renderer, b.state(), pose, buffers, light, c.level, at);
                } finally {
                    // Popped even when a block fails to draw: the frame's stack must end as deep as it began.
                    pose.popPose();
                }
            }
            buffers.endBatch();
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("Set piece blocks failed to draw", broken);
        } finally {
            c.blocks.clear();
            RenderSystem.disableCull();
        }
    }

    /** The items the SOLID pass queued ({@link Canvas#item}), each with its own model. */
    private static void items(Canvas c, PoseStack pose) {
        if (c.items.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderSystem.enableCull();
        try {
            for (Canvas.ItemPiece i : c.items) {
                int light = i.bright() ? LightTexture.FULL_BRIGHT : LevelRenderer.getLightColor(c.level, BlockPos.containing(i.x(), i.y(), i.z()));
                pose.pushPose();
                try {
                    pose.translate(i.x() - c.cx, i.y() - c.cy, i.z() - c.cz);
                    pose.mulPose(i.turn());
                    pose.scale(i.size(), i.size(), i.size());
                    pose.translate(i.offset().x, i.offset().y, i.offset().z);
                    mc.getItemRenderer().renderStatic(i.stack(), i.context(), light, OverlayTexture.NO_OVERLAY, pose, buffers, c.level, 0);
                } finally {
                    pose.popPose();
                }
            }
            buffers.endBatch();
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("Set piece items failed to draw", broken);
        } finally {
            c.items.clear();
            RenderSystem.disableCull();
        }
    }

    private static void pass(Canvas c, Canvas.Pass pass) {
        c.pass = pass;
        c.blocks.clear();
        c.items.clear();
        c.sprites.clear();
        c.out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        long now = c.level.getGameTime();
        for (Active a : ACTIVE) {
            float age = a.age(c.partial);
            if (age < 0 || expired(a, c.level, age) || com.jayptucker.heroesevolved.client.WornOutClient.blinks(a.entity, a.seed, now)) continue;
            // A Breach marker can be set as far as the longest aim (300 blocks), and the viber must still see it.
            double reach = a.piece == Piece.VIBE_MARKER ? 320 : 224;
            if (a.origin.distanceToSqr(c.cx, c.cy, c.cz) > reach * reach && a.target.distanceToSqr(c.cx, c.cy, c.cz) > reach * reach) continue;
            try {
                c.effectTime = com.jayptucker.heroesevolved.client.ClientMobTime.elapsed(a.entity, 0, c.partial);
                c.lag = a.hold.frozen || a.hold.offset > 0 ? Math.max(0, a.clock(c.partial) - age) : 0;
                PieceArt.draw(c, a, age);
            } catch (RuntimeException broken) {
                // One broken piece must never take the frame with it.
                HeroesEvolved.LOGGER.warn("Set piece {} failed to draw", a.piece, broken);
                a = null;
            } finally { c.effectTime = Double.NaN; c.lag = 0; }
        }
        // Then what has no fixed length: a speedster's cyclone or wake.
        try {
            SurfaceWake.drawLive(c);
            SpeedArt.drawLive(c);
            RewindArt.drawLive(c);
            FlightArt.drawLive(c);
            WindArt.drawLive(c);
            CoreArt.drawLive(c);
            PaneArt.drawLive(c);
            PyroArt.drawLive(c);
            EmberArt.drawLive(c);
            ShapeArt.drawLive(c);
            WaterArt.drawLive(c);
            PitArt.drawLive(c);
            StillArt.drawLive(c);
            AssemblyWorks.drawLive(c);
            FarHandsArt.draw(c);
            MimicBody.draw(c);
            ComboArt.drawLive(c);
            com.jayptucker.heroesevolved.client.effects.intro.LastDayArt.drawLive(c);
            com.jayptucker.heroesevolved.client.effects.intro.GuideArt.drawLive(c);
            GiftArt.drawLive(c);
            SylarArt.drawLive(c);
            VillageArt.flares(c);
            OverloadArt.drawLive(c);
            MeteorArt.drawLive(c);
            BuildArt.drawLive(c);
            LandfallArt.drawLive(c);
            PlungeArt.drawLive(c);
            LampArt.drawLive(c);
            AuroraBody.drawLive(c);
            SunbornBody.drawLive(c);
            WorldwalkingBody.drawLive(c);
            RedshiftBody.drawLive(c);
            NoonArt.drawLive(c);
            SignalmanArt.drawLive(c);
            TunnelArt.drawLive(c);
            KiteArt.drawLive(c);
            LastNightArt.drawLive(c);
            GuyArt.drawLive(c);
            HeavyweightBody.drawLive(c);
            InheritanceArt.drawLive(c);
            ShadeBody.drawLive(c);
            OvergrowthBody.drawLive(c);
            EntropyBody.drawLive(c);
            FieldArt.drawLive(c);
            DupBody.drawLive(c);
            MirageBody.drawLive(c);
            CircuitArt.drawLive(c);
            BeatArt.drawLive(c);
            TimeFieldArt.drawLive(c);
            TimeWellArt.drawLive(c);
            SecondArt.drawLive(c);
            TrueBlueArt.drawLive(c);
            CompanyArt.drawLive(c);
            RiftwingArt.drawLive(c);
            FreighterArt.drawLive(c);
            LighthouseArt.drawLive(c);
            KeeperArt.drawLive(c);
            ChargeArt.drawLive(c);
            CryoConstructArt.draw(c);
            TemporalProjectileArt.draw(c);
            SlowTimeArt.drawLive(c);
            TimeArt.guests(c);
            SuperchargeArt.drawLive(c);
            SonicArt.drawLive(c);
            NoteArt.drawLive(c);
            TowArt.drawLive(c);
            ThoughtArt.drawLive(c);
            LastCutArt.drawLive(c);
            GirdersArt.drawLive(c);
            BeamArt.drawLive(c);
            ShipArt.drawLive(c);
            TowerArt.drawLive(c);
            CrashArt.drawLive(c);
            ReunionArt.drawLive(c);
            SupperArt.drawLive(c);
            StreetArt.drawLive(c);
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("Live power effects failed to draw", broken);
        }
        MeshData mesh = c.out.build();
        if (mesh != null) {
            // Clouds are drawn after these passes and need their depth (EffectDepth); the solid pass writes its own.
            if (c.pass != Canvas.Pass.SOLID) com.jayptucker.heroesevolved.client.effects.EffectDepth.keep(mesh);
            BufferUploader.drawWithShader(mesh);
        }
        c.out = null;
        sprites(c);
    }

    /**
     * The textured cards the pass queued ({@link Canvas#sprite}), back to front, a sheet at a time, in the pass's own
     * blend. {@code position_tex_color} is vanilla's, which a shader pack keeps (the Odessa veil draws through it too).
     */
    private static void sprites(Canvas c) {
        if (c.sprites.isEmpty()) return;
        try {
            c.sprites.sort(java.util.Comparator.comparingDouble(Canvas.Sprite::distance).reversed());
            RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
            int i = 0;
            while (i < c.sprites.size()) {
                var sheet = c.sprites.get(i).sheet();
                RenderSystem.setShaderTexture(0, sheet);
                var out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (; i < c.sprites.size() && c.sprites.get(i).sheet().equals(sheet); i++) {
                    Canvas.Sprite s = c.sprites.get(i);
                    float[] p = s.corners();
                    out.addVertex(p[0], p[1], p[2]).setUv(s.u0(), s.v1()).setColor(1, 1, 1, s.alpha());
                    out.addVertex(p[3], p[4], p[5]).setUv(s.u1(), s.v1()).setColor(1, 1, 1, s.alpha());
                    out.addVertex(p[6], p[7], p[8]).setUv(s.u1(), s.v0()).setColor(1, 1, 1, s.alpha());
                    out.addVertex(p[9], p[10], p[11]).setUv(s.u0(), s.v0()).setColor(1, 1, 1, s.alpha());
                }
                MeshData cards = out.build();
                if (cards != null) BufferUploader.drawWithShader(cards);
            }
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("Set piece sprites failed to draw", broken);
        } finally {
            c.sprites.clear();
            RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        }
    }
}
