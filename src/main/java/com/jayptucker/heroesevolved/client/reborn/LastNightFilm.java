package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.client.effects.setpiece.LastNightArt;
import com.jayptucker.heroesevolved.client.effects.setpiece.LastNightArt.Sky;
import com.jayptucker.heroesevolved.client.effects.setpiece.LastNightSpace;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyBlade;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyMotion;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Bone;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.LastNightPayload;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Climbs;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Film;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Holds;
import com.jayptucker.heroesevolved.reborn.LastNightGeometry.Pulls;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.reborn.LastNightGeometry.UP;
import static com.jayptucker.heroesevolved.reborn.LastNightGeometry.YARD;

/**
 * The last night's three films, on the screens of whoever is at Noonday ({@code reborn/LastNight}): the lens, himself, Peter and Claire at the gate, and what is
 * heard. All of it is on {@link LastNightGeometry}'s beats; what is in the sky and on the balcony is {@link LastNightArt}'s, which asks {@link #sky} how it is.
 * <p>
 * They are told by <b>a plate and a candle on the floor before an iron door</b>. The first begins on it, and goes up the wall to who put it there. In the third he
 * looks down at it, and remembers what it was for; and the two who hold the sky up stand to either side of it with their arms out. It is what is
 * left in the gap between them, burning, when there is nothing else left.
 * <p>
 * The Guynorman in them is this screen's own, and so are the two at the gate: the server's stands aside while they play.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastNightFilm {
    private static final int HIS_ID = -73_034;

    private static @Nullable LastNightPayload told;
    private static @Nullable Film film;
    private static @Nullable Site site;
    private static @Nullable ClientLevel where;
    private static @Nullable GuyEntity him;
    private static @Nullable StoryActorEntity peter, claire;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return film == null ? 1 : film.end(); }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) {
            return switch (film == null ? Film.PULLS : film) {
                case PULLS -> Math.max(1 - Mth.clamp((t - 2) / 22, 0, 1), t >= Pulls.LANDS + 5 ? 1 : 0);
                case CLIMBS -> Math.max(1 - Mth.clamp(t / 6, 0, 1), Mth.clamp((t - Climbs.END + 9) / 8, 0, 1));
                case HOLDS -> Math.max(1 - Mth.clamp(t / 6, 0, 1), Mth.clamp((t - Holds.BLACK) / 14, 0, 1));
            };
        }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { if (site != null && film != null) switch (film) { case PULLS -> pulls(at); case CLIMBS -> climbs(at); case HOLDS -> holds(at); } }
        @Override public boolean hides(Entity e, float t) { return e instanceof LivingEntity && e != him && e != peter && e != claire && !(e instanceof Player); }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) { gate(cam, t, pose, buffers); }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return LastNightFilm.looks(who, t); }
        @Override public float quick(Player who, int t) { return t < 2 || film == Film.HOLDS && (t == Holds.TWO || t == Holds.TWO + 1 || t == Holds.STEPS || t == Holds.STEPS + 1) ? 1 : .2F; }
        @Override public @Nullable Vec3 placed(Player who) { return stands(who, 0); }
        @Override public @Nullable Vec3 stands(Player who, int t) { return LastNightFilm.stands(who, t); }
    };

    private LastNightFilm() {}

    /** The server's word. */
    public static void told(LastNightPayload p) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (p.which() == null || mc.level == null) return;
        told = p;
        film = p.which();
        site = p.site();
        where = mc.level;
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { gone(); MomentFilm.stop(REEL); told = null; film = null; site = null; where = null; peter = claire = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    /** Ticks into the film on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return here() && t(0) >= 0; }
    /** Which of them is on, or null. */
    public static @Nullable Film which() { return playing() ? film : null; }
    /** Ticks into the third while it is out in space, or -1. */
    public static float space(float partial) {
        float t = which() == Film.HOLDS ? t(partial) : -1;
        return t >= Holds.ROUND && t < Holds.HANDS || t >= Holds.FAR && t < Holds.NIGHT ? t : -1;
    }
    /** How far the flare has gone back at the end of it, 0 to 1: to how it stands in the nights after this one ({@code client/FlareClient}). */
    public static float night(float partial) {
        float t = which() == Film.HOLDS ? t(partial) : -1;
        return t < 0 ? 0 : (float) Holds.back(t);
    }
    private static float k(double t, double from, double to) { return (float) LastNightGeometry.smoothly((t - from) / (to - from)); }

    // ------------------------------------------------------------------ who is in it

    private static int role(Player who) { for (int i = 0; i < 4; i++) if (told != null && told.role(i) == who.getId()) return i; return -1; }

    /** Where {@code who} is at {@code t}, as the server has put them ({@code LastNight.cues}). */
    private static @Nullable Vec3 stands(Player who, int t) {
        int i = told == null || site == null ? -1 : told.people().indexOf(who.getId());
        if (i < 0) return null;
        int role = role(who);
        boolean two = role == LastNightPayload.AURORA || role == LastNightPayload.SUNBORN;
        if (film == Film.PULLS) return of(LastNightGeometry.crowd(i));
        if (film == Film.HOLDS && t >= Holds.TWO && two) return of(role == LastNightPayload.AURORA ? LastNightGeometry.HERS : LastNightGeometry.THEIRS);
        if (two) return of(role == LastNightPayload.AURORA ? LastNightGeometry.AURORA : LastNightGeometry.SUNBORN);
        int k = 0, aside = 0;
        for (int j = 0; j < i; j++) {
            int id = told.people().get(j);
            if (id == told.role(LastNightPayload.AURORA) || id == told.role(LastNightPayload.SUNBORN)) continue;
            k++;
            if (id != told.role(LastNightPayload.RUNNER)) aside++;
        }
        if (film == Film.CLIMBS) return of(LastNightGeometry.yard(k));
        if (role == LastNightPayload.RUNNER && t >= Holds.CAUGHT) return of(LastNightGeometry.UNDER);
        if (role != LastNightPayload.RUNNER && t >= Holds.FALLS) return of(LastNightGeometry.aside(aside));
        return of(role == LastNightPayload.WALKER && t >= Holds.STEPS ? LastNightGeometry.TAKES : LastNightGeometry.on(k));
    }
    private static @Nullable Vec3 looks(Player who, int t) {
        if (site == null || film == null) return null;
        int role = role(who);
        boolean two = role == LastNightPayload.AURORA || role == LastNightPayload.SUNBORN;
        Vec3 his = he(t).at.add(0, 3.4, 0);
        switch (film) {
            case PULLS -> { return t < Pulls.LURCHES ? his : t < Pulls.SEES - 14 ? of(20.5, YARD + 46, 40) : his; }
            case CLIMBS -> { return two && t < Climbs.WALL + 40 ? of(-30, UP + 6, 54.5) : his; }
            default -> { }
        }
        if (two) {
            Vec3 at = role == LastNightPayload.AURORA ? LastNightGeometry.HERS : LastNightGeometry.THEIRS;
            // (Always the same way: their arms go to either side of wherever they look.)
            if (t < Holds.TWO) return his;
            return of(at.x - 20, UP + (t < Holds.TEARS ? 7 : t < Holds.BURSTS ? 14 : t < Holds.KNEES ? 4 : -7), at.z);
        }
        if (role == LastNightPayload.WALKER && t >= Holds.STEPS && t < Holds.FALLS) return t < Holds.SHARD - 12 ? bone(t, Bone.CORE, 0, -8, 0) : of(LastNightGeometry.OFF_IT).add(0, 3, 0);
        if (role == LastNightPayload.RUNNER && t >= Holds.CAUGHT) return his.add(0, -1.6, 0);
        return t < Holds.FALLS ? his : t < Holds.TWO ? of(LastNightGeometry.LAID) : t < Holds.NIGHT ? of(4, UP + 24, 54.5) : of(LastNightGeometry.PLATE);
    }

    // ------------------------------------------------------------------ him

    /** Where he is, which way he looks, what he does, and how far he has walked. */
    private record Where(Vec3 at, float yaw, GuyAct act, double age) {}

    private static float turned(float from, float to, float k) { return from + Mth.wrapDegrees(to - from) * k; }
    private static float yaw(Vec3 from, Vec3 to) { return LastNightGeometry.yaw(site, from, to); }

    private static Where he(float t) {
        switch (film) {
            case PULLS -> {
                Vec3 crown = LastNightGeometry.CROWN, lands = LastNightGeometry.LANDS;
                double over = Pulls.over(t), up = 5 * Math.sin(Math.min(1, over * 1.7) * Math.PI) * (over < .6 ? 1 : 0);
                Vec3 at = new Vec3(crown.x, Mth.lerp(over * over, crown.y, lands.y) + up, Mth.lerp(over, crown.z, lands.z));
                return new Where(of(at), turned(yaw(crown, LastNightGeometry.MIRROR), yaw(crown, LastNightGeometry.CENTRE), k(t, Pulls.SEES, Pulls.SEES + 18)), GuyAct.HUGS, t);
            }
            case CLIMBS -> {
                Vec3 lies = LastNightGeometry.LIES, drags = LastNightGeometry.DRAGS, wall = LastNightGeometry.FACE, over = LastNightGeometry.OVER, his = LastNightGeometry.HIS_PLACE;
                if (t < Climbs.WALL) return new Where(of(lies.lerp(drags, Climbs.dragged(t))), turned(yaw(lies, LastNightGeometry.CENTRE) + 70, yaw(lies, drags), k(t, Climbs.FINGERS, Climbs.GOES)), GuyAct.CLIMBS, t);
                Vec3 up = new Vec3(wall.x, Mth.lerp(Climbs.up(t), wall.y, over.y), wall.z);
                float a = k(t, Climbs.OVER - 2, Climbs.SPREADS - 6), b = k(t, Climbs.SPREADS - 8, Climbs.SPREADS + 14);
                Vec3 at = up.lerp(over, a).lerp(his.add(0, .1, 0), b).add(0, 2.4 * Math.sin(b * Math.PI) * (1 - b), 0);
                return new Where(of(at), turned(yaw(wall, wall.add(0, 0, 4)), yaw(his, LastNightGeometry.DOOR), b), GuyAct.CLIMBS, t);
            }
            default -> {
                Vec3 door = LastNightGeometry.AT_DOOR, off = LastNightGeometry.OFF_IT, laid = LastNightGeometry.LAID;
                if (t >= Holds.CAUGHT + 6) return new Where(of(laid), yaw(laid, LastNightGeometry.UNDER.add(6, 0, 3)), GuyAct.BEGS, t);
                Vec3 at = door.lerp(off, Holds.steps(t)).add(-1.6 * Holds.fallen(t), -(UP - YARD) * Holds.fallen(t), 0);
                return new Where(of(at), yaw(door, LastNightGeometry.DOOR), GuyAct.BEGS, t);
            }
        }
    }
    private static Vec3 bone(float t, Bone bone, double x, double y, double z) {
        Where w = he(t);
        Map<Bone, GuyRig.Placed> bones = GuyRig.bones(GuyMotion.pose(new GuyMotion.Show(w.act, w.age, GuyGeometry.SIZES[0], GuyGeometry.SIZES[0], 1, 0, GuyBlade.TIME, null, 0, 0, t)));
        return GuyRig.world(w.at, w.yaw, bones, bone, x, y, z);
    }

    /** A point of him as he is in the film now (the art asks: what comes out of him, and what is in his hand). */
    public static @Nullable Vec3 his(float partial, Bone bone, double x, double y, double z) { float t = t(partial); return site == null || film == null || t < 0 ? null : bone(t, bone, x, y, z); }
    /** Who plays {@code role} in it ({@link LastNightPayload}), if they are on this screen. */
    public static @Nullable Player player(int role) { return told != null && where != null && where.getEntity(told.role(role)) instanceof Player p ? p : null; }

    private static void gone() {
        if (him != null && him.level() instanceof ClientLevel level) level.removeEntity(HIS_ID, Entity.RemovalReason.DISCARDED);
        him = null;
    }
    /** Before each frame: he is where he is at that moment of it. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (told == null || site == null || film == null) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t < 0 || !here()) { gone(); return; }
        Where w = he(t);
        if (him == null || him.level() != where || him.isRemoved()) {
            him = new GuyEntity(ModEntities.GUYNORMAN.get(), where);
            him.setId(HIS_ID);
            where.addEntity(him);
        }
        him.played = new GuyEntity.Played(w.act, w.age, 0, 0);
        FilmBodies.put(him, w.at, w.at);
        him.face(w.yaw);
        him.yRotO = him.yBodyRotO = him.yHeadRotO = w.yaw;
        him.setDeltaMovement(Vec3.ZERO);
    }

    // ------------------------------------------------------------------ the two at the gate

    private static boolean atGate(float t) { return film == Film.HOLDS && t >= Holds.TEARS && t < Holds.NIGHT; }

    private static void gate(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
        if (site == null || where == null || !atGate(t)) return;
        if (peter == null) { peter = actor(Role.PETER_OLD); claire = actor(Role.CLAIRE_FALLEN); }
        Vec3 sky = of(14, UP + 24, 50), hers = LastNightGeometry.CLAIRE.add(0, 1.55, 0), hims = LastNightGeometry.PETER.add(0, 1.6, 0);
        // He looks at it; and then at what it is leaning to; and then at nothing.
        Vec3 sees = t < Holds.HE - 26 ? sky : t < Holds.HE + 44 ? of(hers) : of(hers.add(-3, -1.6, 5));
        body(peter, cam, LastNightGeometry.PETER, t < Holds.HE - 26 ? of(16, YARD, 30) : of(hers.add(-.6, 0, 2.2)), sees, t < Holds.SAID + 40 ? Pose.TALK : Pose.IDLE, t, pose, buffers);
        body(claire, cam, LastNightGeometry.CLAIRE, of(17, YARD, 30), t < Holds.SHE + 26 + 24 ? sky : t < Holds.SHE + 26 + 44 ? of(hims) : sky, Pose.IDLE, t, pose, buffers);
        buffers.endBatch();
    }
    private static StoryActorEntity actor(Role role) {
        StoryActorEntity a = new StoryActorEntity(ModEntities.STORY_ACTOR.get(), where);
        a.role(role);
        a.unnamed = true;
        return a;
    }
    private static void body(StoryActorEntity a, Vec3 cam, Vec3 feet, Vec3 facing, Vec3 sees, Pose pose, float age, PoseStack stack, MultiBufferSource.BufferSource buffers) {
        Vec3 at = of(feet), way = facing.subtract(at), look = sees.subtract(at.add(0, 1.55, 0));
        float yaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG), head = (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG), pitch = (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG);
        FilmBodies.put(a, at, at);
        // (Their heads come round; their feet are where they are.)
        float to = yaw + Mth.clamp(Mth.wrapDegrees(head - yaw), -70, 70), was = a.tickCount == 0 ? to : a.yHeadRot, tilt = a.tickCount == 0 ? pitch : a.getXRot();
        float quick = a.tickCount == 0 ? 1 : .14F;
        a.setYRot(yaw); a.yRotO = yaw;
        a.yBodyRot = a.yBodyRotO = yaw;
        a.yHeadRot = a.yHeadRotO = was + Mth.wrapDegrees(to - was) * quick;
        a.setXRot(tilt + (Mth.clamp(pitch, -42, 42) - tilt) * quick); a.xRotO = a.getXRot();
        a.pose(pose);
        a.shownPose = a.previousPose = pose;
        a.poseSince = 0;
        a.tickCount = Math.max(1, Mth.floor(age));
        Careful.draw(a, stack, buffers, into -> Minecraft.getInstance().getEntityRenderDispatcher().render(a, at.x - cam.x, at.y - cam.y, at.z - cam.z, yaw, age - Mth.floor(age), stack, into, LevelRenderer.getLightColor(where, BlockPos.containing(at.add(0, 1.4, 0)))));
    }

    // ------------------------------------------------------------------ the sky

    /** How it is now, or null with no film on. */
    public static @Nullable Sky sky(float partial) {
        float t = t(partial);
        if (site == null || film == null || t < 0 || !here()) return null;
        if (film == Film.CLIMBS) {
            Sky s = LastNightArt.live(partial);
            if (s == null) { s = new Sky(site); s.out = LastNightGeometry.OUT[1]; s.next = LastNightGeometry.OUT[2]; s.high = 130; }
            s.floor = (float) Climbs.spread(t);
            s.has = 0;
            return s;
        }
        Sky s = new Sky(site);
        if (film == Film.PULLS) {
            double drop = Pulls.dropped(t);
            // (It comes past where it stops, and back.)
            s.high = Mth.lerp(drop, LastNightArt.FAR, LastNightArt.HIGH) - 96 * Math.sin(Math.min(1, (t - Pulls.LURCHES) / 74) * Math.PI) * (t > Pulls.LURCHES ? 1 : 0);
            s.fire = Mth.lerp((float) drop, .55F, 1);
            s.pulled = (float) Pulls.pulled(t) * (1 - k(t, Pulls.SEES - 4, Pulls.SEES + 12));
            s.hand = bone(t, Bone.HAND, 0, 0, 6);
            s.rings = 0;
            return s;
        }
        double torn = Holds.torn(t), back = Holds.back(t);
        s.high = Mth.lerp(back, 62, 300);
        // (It never goes: it stands round the edge of the night, as it does in the ones after.)
        s.fire = (float) (1 - .3 * back);
        s.edge = (float) back;
        s.up = k(t, Holds.RISES, Holds.RISES + 22);
        s.strength = 1 - .75F * k(t, Holds.TEARS, Holds.LEANS + 20) - .25F * k(t, Holds.BURSTS - 4, Holds.BURSTS + 4);
        s.out = LastNightGeometry.OUT[2];
        s.strong = (float) ((1 - .45 * torn) * (1 - k(t, Holds.BURSTS - 2, Holds.BURSTS + 12)) + .5 * Holds.push(t));
        s.fresh = k(t, Holds.RISES, Holds.RISES + 30) * (1 - k(t, Holds.ROUND, Holds.CLOSED)) * .8F + (float) Holds.push(t) * .6F;
        s.torn = (float) torn;
        s.hangs = k(t, Holds.TEARS + 12, Holds.LEANS) * (1 - k(t, Holds.PUSH + 4, Holds.BURSTS));
        s.leans = Holds.leans(t);
        s.to = of(LastNightGeometry.CLAIRE).add(0, 2.1, 0);
        s.light = 1 - k(t, Holds.BURSTS, Holds.BURSTS + 6) + (float) Holds.push(t);
        s.floor = (float) Holds.floor(t);
        // (The lens is among them here: any brighter, and they are panes of glass in front of it.)
        s.rings = .35F * (1 - k(t, Holds.FALLS - 16, Holds.FALLS + 6));
        return s;
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3 of(double x, double y, double z) { return LastNightGeometry.at(site, x, y, z); }
    private static Vec3 of(Vec3 in) { return LastNightGeometry.at(site, in); }
    private static Vec3[] shot(Vec3 from, Vec3 at) { return new Vec3[] {from, at}; }

    private static Vec3 @Nullable [] lens(float t) {
        if (site == null || where == null || film == null) return null;
        return switch (film) { case PULLS -> crown(t); case CLIMBS -> tower(t); case HOLDS -> door(t); };
    }
    /** How the ground goes from under the lens, {@code since} ticks after it was hit. */
    private static Vec3 shaken(double since, double much) {
        if (since < 0 || since > 40) return Vec3.ZERO;
        double k = much * Math.exp(-since * .11);
        return new Vec3(Math.sin(since * 2.3) * k, Math.sin(since * 3.1 + 1) * k, Math.sin(since * 2.7 + 2) * k);
    }

    private static Vec3[] crown(float t) {
        // A plate, and a candle, and a door.
        if (t < Pulls.WALL) { float in = k(t, 0, Pulls.WALL); return shot(of(10.4 + .35 * in, UP + .62 - .12 * in, 55.9 - .25 * in), of(12.7, UP + .42 + .12 * in, 54.4)); }
        // Up the wall over it, and over the edge.
        if (t < Pulls.CROWN) { float in = k(t, Pulls.WALL - 14, Pulls.CROWN); return shot(of(9.5 + 2.4 * in, UP + 1.6 + 14.6 * in, 53.9 - 5.9 * in), of(14.6 + 5.8 * in, UP + 3.2 + 13.2 * in, 54.5 - 3.6 * in)); }
        // Who put it there.
        if (t < Pulls.YARD) { float in = k(t, Pulls.CROWN, Pulls.YARD); Vec3 head = bone(Pulls.CROWN, Bone.HEAD, 0, 4, 0); return shot(head.add(dir(5.6 - 2.5 * in, .9 - .6 * in, -.3 + .4 * in)), head.add(dir(-.2, .1 * in, .5 - .4 * in))); }
        // And the ones who have come for him, a long way down.
        if (t < Pulls.STIRS) { float in = k(t, Pulls.YARD, Pulls.STIRS); return shot(of(22.6 - .7 * in, YARD + 1.15, -.6 + .5 * in), of(20.4, YARD + 14 + 4 * in, 40)); }
        // Up you get.
        if (t < Pulls.LURCHES + 6) { float in = k(t, Pulls.STIRS, Pulls.LURCHES); return shot(of(26.8 - .6 * in, 47.3 + .3 * in, 47.6), of(20.5, 48.3, 51)); }
        // The sky comes down.
        if (t < Pulls.SEES) {
            float in = k(t, Pulls.LURCHES, Pulls.SEES);
            Vec3 off = shaken(t - Pulls.LURCHES - 6, .35);
            return shot(of(24.4, YARD + 1 + .4 * in, 1.2).add(off), of(20.4 - .4 * in, YARD + 24 - 5 * in, 40).add(off));
        }
        // From behind him: how small they are.
        if (t < Pulls.ASKS + 34) { float in = k(t, Pulls.SEES, Pulls.ASKS + 34); return shot(of(23.6 - .5 * in, 51.4, 54.4 - .7 * in), of(20.4, 40 + 1.5 * in, 34)); }
        // And from in front of him.
        if (t < Pulls.STEPS - 6) { float in = k(t, Pulls.ASKS + 34, Pulls.STEPS); Vec3 head = bone(Pulls.ASKS + 60, Bone.HEAD, 0, 4, 0); return shot(head.add(dir(1.2 - .5 * in, -1.1, -4.4 + 1.1 * in)), head.add(dir(-.35, -.35, 0))); }
        // Down.
        Vec3 off = shaken(t - Pulls.LANDS, .7);
        Vec3 his = he(t).at.add(0, 2.4, 0);
        return shot(of(24.2, YARD + 1.1, 1).add(off), his.lerp(of(20.5, YARD + 9, 24), .25).add(off));
    }
    /** A way of the drawing's, as a way of the world's. */
    private static Vec3 dir(double x, double y, double z) { return of(x, y, z).subtract(of(0, 0, 0)); }

    private static Vec3[] tower(float t) {
        // A finger.
        if (t < Climbs.GOES + 12) {
            float in = k(t, 0, Climbs.GOES);
            Vec3 hand = bone(Climbs.FINGERS, Bone.HAND, 0, 0, 8);
            return shot(new Vec3(hand.x, of(0, YARD, 0).y, hand.z).add(dir(-2.5 + .3 * in, .45, 2.7)), hand.add(dir(.2, .2 + .5 * in, -.6)));
        }
        // It comes, and he comes after it.
        if (t < Climbs.WALL) {
            float in = k(t, Climbs.GOES + 12, Climbs.WALL);
            Vec3 to = LastNightGeometry.DRAGS;
            return shot(of(to.x + 3.6 - .4 * in, YARD + .75, to.z + 2.6), he(t).at.add(0, 2.1, 0));
        }
        // Hand over hand, from under him.
        if (t < Climbs.WALL + 46) {
            float in = k(t, Climbs.WALL, Climbs.WALL + 46);
            return shot(of(17 + .6 * in, 23.2 + .2 * in, 41.6 - .4 * in), bone(t, Bone.HEAD, 0, 0, 0).add(dir(-.4, -.6, -.6)));
        }
        // And from beside it: how high that is.
        if (t < Climbs.OVER - 24) {
            float in = k(t, Climbs.WALL + 46, Climbs.OVER - 24);
            return shot(of(7 + 2.4 * in, 29 + 2.4 * in, 40.5 + .5 * in), bone(t, Bone.HEAD, 0, 0, 0).add(dir(-.6, -1.6, -.6)));
        }
        // Over the end of it.
        if (t < Climbs.SPREADS - 2) {
            float in = k(t, Climbs.OVER - 24, Climbs.SPREADS);
            return shot(of(11.7, UP + 1.5, 57.4 - .5 * in), of(10.2 - 2.4 * in, UP + 2.7, 48));
        }
        // And there is something to stand on.
        float in = k(t, Climbs.SPREADS - 2, Climbs.END);
        return shot(of(-9 - 5 * in, UP + 5 + 6 * in, 66 + 3 * in), of(4 - in, UP + .5, 54));
    }

    private static Vec3[] door(float t) {
        // One man's two hands, over the top of his supper.
        if (t < Holds.RADIO) { float in = k(t, 0, Holds.RADIO); return shot(of(12.4 + .1 * in, UP + .45, 50.8 + .3 * in), of(11.8, UP + 1.3 + .15 * in, 54.6)); }
        // His face, with somebody he knows in it.
        if (t < Holds.PLATE - 8) { float in = k(t, Holds.RADIO, Holds.PLATE); return shot(of(12.9, UP + 3.7 - .3 * in, 53 + 1.1 * in), bone(Holds.RADIO + 30, Bone.HEAD, 0, 4, 0).add(dir(0, -.1, 0))); }
        // What he is looking at.
        if (t < Holds.LOOK - 6) { float in = k(t, Holds.PLATE - 8, Holds.LOOK); return shot(of(12.8, UP + 2.9 - .8 * in, 50.6 + .7 * in), of(12.1 + .2 * in, UP + 1.3 - .7 * in, 54.6)); }
        // Up.
        if (t < Holds.LILY - 6) { float in = k(t, Holds.LOOK - 6, Holds.LILY); return shot(of(12.1, UP + 8.6 - .7 * in, 53.7 + .3 * in), bone(Holds.LOOK + 40, Bone.HEAD, 0, 4, 0)); }
        // All of what she is holding.
        if (t < Holds.LILY + 44) { float in = k(t, Holds.LILY - 6, Holds.LILY + 44); return shot(of(6.6, UP + 3.2, 54.5), of(19.5 - 4 * in, UP + 17 + 17 * in, 54.5)); }
        if (t < Holds.STEPS) { float in = k(t, Holds.LILY + 44, Holds.STEPS); return shot(of(12.3 - .2 * in, UP + 6.6 - .4 * in, 54.7), bone(Holds.LILY + 50, Bone.HEAD, 0, 4, 0).add(dir(.1, 0, 0))); }
        // Somebody takes it out.
        if (t < Holds.OUT + 34) {
            float in = k(t, Holds.STEPS, Holds.IN), out = k(t, Holds.OUT - 2, Holds.OUT + 10);
            return shot(of(7.9 + .4 * in, UP + 1.7, 59.7 - .2 * in), of(11 + .1 * out, UP + 2 - .1 * out, 56.4 + .2 * out).add(shaken(t - Holds.IN, .05)).add(shaken(t - Holds.OUT, .16)));
        }
        // It goes up out from under him.
        if (t < Holds.FALLS - 4) { float in = k(t, Holds.OUT + 34, Holds.FALLS); return shot(of(12.9, UP + 2.1, 51.2), he(t).at.add(0, 2.5 - .3 * in, 0)); }
        if (t < Holds.CAUGHT + 8) { float in = k(t, Holds.FALLS - 4, Holds.CAUGHT); return shot(of(-3.4, YARD + 1.2, 43.5), he(t).at.add(0, 2.4 - 1.2 * in, 0)); }
        if (t < Holds.TWO) { float in = k(t, Holds.CAUGHT + 8, Holds.TWO); return shot(of(4.3 - .1 * in, YARD + 1.6, 42.2 + .5 * in), of(3.3, YARD + 1.2, 47)); }
        // Two people with their arms held out.
        if (t < Holds.RISES) { float in = k(t, Holds.TWO, Holds.RISES); return shot(of(3.4 + .7 * in, UP + 1.55, 54.5), of(11, UP + 1.7, 54.5)); }
        // It leaves their hands, and the lens goes up after it.
        if (t < Holds.ROUND) { float in = k(t, Holds.RISES + 2, Holds.ROUND - 6); return shot(of(4.1 - 1.6 * in, UP + 1.55 - .7 * in, 54.5), of(11 - 1.5 * in, UP + 1.7 + 15 * in * in, 54.5)); }
        // From out there. (Which way the scene looks; it has an eye of its own.)
        if (t < Holds.HANDS) { Vec3 from = of(3, UP + 30, 54.5); return shot(from, from.add(LastNightSpace.look(t).scale(10))); }
        // As far as either of them reaches.
        if (t < Holds.TEARS - 4) { float in = k(t, Holds.HANDS, Holds.TEARS); return shot(of(7 + .5 * in, UP + 1.3, 54.5), of(11, UP + 1.15, 54.5)); }
        // It comes apart.
        if (t < Holds.SAID - 2) { Vec3 off = shaken(t - Holds.TEARS, .22); return shot(of(12.2, UP + .5, 54.5).add(off), of(7.5, UP + 6.5, 54.5).add(off)); }
        // From the gate.
        if (t < Holds.LEANS) { float in = k(t, Holds.SAID, Holds.LEANS); return shot(of(20.4 - .15 * in, YARD + 1.7, -2.7 + .3 * in), of(19.9, YARD + 7, 20)); }
        if (t < Holds.SHE + 4) { float in = k(t, Holds.LEANS, Holds.SHE + 4); return shot(of(21.7, YARD + 1.5, .2 - .2 * in), of(18.8 + .4 * in, YARD + 13 - 3 * in, 20)); }
        // Her; and what he sees.
        if (t < Holds.HE - 20) { float in = k(t, Holds.SHE + 4, Holds.HE - 20); return shot(of(21.15 - .1 * in, YARD + 1.5, 3.9 - .4 * in), of(20.7, YARD + 1.58, 1.5)); }
        if (t < Holds.PUSH - 6) { float in = k(t, Holds.HE - 20, Holds.PUSH); return shot(of(20.9, YARD + 1.62, 2.75 - .25 * in), of(19.2, YARD + 1.52, .9)); }
        // All of it, once.
        if (t < Holds.FAR) { float in = k(t, Holds.PUSH - 6, Holds.SLIDES); Vec3 off = shaken(t - Holds.BURSTS, .6); return shot(of(-16 - 3 * in, YARD + 3, 26 - 3 * in).add(off), of(19, UP + 14 + 3 * in, 53).add(off)); }
        // How far off that is.
        if (t < Holds.NIGHT) { Vec3 from = of(3, UP + 30, 54.5); return shot(from, from.add(LastNightSpace.look(t).scale(10))); }
        // A night with stars in it; and round the edge of that, all the way, what has not gone.
        if (t < Holds.KNEES - 10) { float in = k(t, Holds.NIGHT, Holds.KNEES - 10); return shot(of(-1.5, UP + 1.6, 54.5), of(13, UP + 12 - 8.5 * in, 54.5)); }
        if (t < Holds.CANDLE) { float in = k(t, Holds.KNEES - 10, Holds.CANDLE); return shot(of(5.6 + 1.1 * in, UP + 1.1 - .15 * in, 54.5), of(11.5, UP + 1.05 - .2 * in, 54.5)); }
        // With one light left, between them.
        float in = k(t, Holds.CANDLE, Holds.BLACK);
        return shot(of(7.4 + 1.7 * in, UP + .85 - .25 * in, 54.5), of(12.5, UP + .62 - .1 * in, 54.5));
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov() || film == null || site == null) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(switch (film) {
            case PULLS -> t < Pulls.WALL ? 40 : t < Pulls.CROWN ? 62 : t < Pulls.YARD ? 44 : t < Pulls.STIRS ? 58 : t < Pulls.LURCHES + 6 ? 50 : t < Pulls.SEES ? 74 : t < Pulls.ASKS + 34 ? 56 : t < Pulls.STEPS - 6 ? 44 : 66;
            case CLIMBS -> t < Climbs.GOES + 12 ? 42 : t < Climbs.WALL ? 56 : t < Climbs.OVER - 12 ? 62 : t < Climbs.SPREADS - 2 ? 64 : 54;
            case HOLDS -> t < Holds.RADIO ? 46 : t < Holds.PLATE - 8 ? 40 : t < Holds.LOOK - 6 ? 48 : t < Holds.LILY - 6 ? 50 : t < Holds.LILY + 44 ? 66 : t < Holds.STEPS ? 40 : t < Holds.OUT + 34 ? 46 : t < Holds.FALLS - 4 ? 52 : t < Holds.CAUGHT + 8 ? 64
                    : t < Holds.TWO ? 48 : t < Holds.RISES ? 48 : t < Holds.ROUND ? 62 : t < Holds.HANDS ? 60 : t < Holds.TEARS - 4 ? 40 : t < Holds.SAID - 2 ? 78 : t < Holds.LEANS ? 62 : t < Holds.SHE + 4 ? 64 : t < Holds.HE - 20 ? 36 : t < Holds.PUSH - 6 ? 34
                    : t < Holds.FAR ? 62 : t < Holds.KNEES - 10 ? 60 : 44;
        });
    }

    // ------------------------------------------------------------------ what is heard

    private static void pulls(int at) {
        if (at == 2) MomentFilm.play(SoundEvents.CANDLE_AMBIENT, 1.6F, .9F);
        if (at < Pulls.LURCHES && at % 40 == 12) MomentFilm.play(SoundEvents.BEACON_AMBIENT, at < Pulls.WALL ? .25F : .5F, 1.3F);
        if (at == Pulls.CROWN + 8 || at == Pulls.CROWN + 52) MomentFilm.play(SoundEvents.RAVAGER_AMBIENT, .18F, .5F);
        if (at == Pulls.YARD + 4) MomentFilm.play(SoundEvents.IRON_DOOR_OPEN, .25F, .7F);
        if (at == Pulls.PULLS) { MomentFilm.play(SoundEvents.LEASH_KNOT_PLACE, .9F, .5F); MomentFilm.play(SoundEvents.NOTE_BLOCK_GUITAR.value(), .7F, .5F); }
        if (at == Pulls.PULLS + 12) MomentFilm.play(SoundEvents.CONDUIT_DEACTIVATE, .9F, .5F);
        if (at == Pulls.LURCHES) { MomentFilm.play(SoundEvents.GENERIC_EXPLODE.value(), .9F, .5F); MomentFilm.play(SoundEvents.WARDEN_SONIC_BOOM, .5F, .5F); MomentFilm.play(SoundEvents.BEACON_DEACTIVATE, .8F, .5F); }
        if (at == Pulls.LURCHES + 8) MomentFilm.play(SoundEvents.MACE_SMASH_GROUND_HEAVY, .9F, .5F);
        if (at > Pulls.LURCHES && at < Pulls.LANDS && at % 34 == 3) MomentFilm.play(SoundEvents.FIRE_AMBIENT, 1.2F, .5F);
        if (at == Pulls.SEES + 6) MomentFilm.play(SoundEvents.RAVAGER_STEP, .7F, .6F);
        if (at == Pulls.STEPS) MomentFilm.play(SoundEvents.RAVAGER_AMBIENT, .5F, .5F);
        if (at == Pulls.STEPS + 8) MomentFilm.play(SoundEvents.ELYTRA_FLYING, .25F, .8F);
        if (at == Pulls.LANDS) { MomentFilm.play(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, .5F); MomentFilm.play(SoundEvents.GENERIC_EXPLODE.value(), .8F, .55F); }
    }
    private static void climbs(int at) {
        if (at % 40 == 6) MomentFilm.play(SoundEvents.FIRE_AMBIENT, .9F, .5F);
        if (at >= Climbs.FINGERS && at < Climbs.GOES && (at - Climbs.FINGERS) % 7 == 1) MomentFilm.play(SoundEvents.BONE_BLOCK_STEP, .7F, .6F + .05F * ((at - Climbs.FINGERS) / 7));
        if (at >= Climbs.GOES && at < Climbs.WALL) {
            int k = (at - Climbs.GOES) % Climbs.PULL;
            if (k == 1 || k == 3) MomentFilm.play(SoundEvents.BONE_BLOCK_STEP, .8F, .55F);
            if (k == 5) { MomentFilm.play(SoundEvents.RAVAGER_STEP, .8F, .5F); MomentFilm.play(SoundEvents.GRAVEL_BREAK, .8F, .6F); }
        }
        if (at >= Climbs.WALL && at < Climbs.OVER) {
            int k = (at - Climbs.WALL) % Climbs.PULL;
            if (k == 0) { MomentFilm.play(SoundEvents.IRON_GOLEM_STEP, .9F, .5F); MomentFilm.play(SoundEvents.STONE_BREAK, .7F, .6F); }
            if (k == 5) MomentFilm.play(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), .5F, .5F);
        }
        if (at == Climbs.OVER) { MomentFilm.play(SoundEvents.CHAIN_BREAK, 1, .5F); MomentFilm.play(SoundEvents.IRON_GOLEM_DAMAGE, .8F, .5F); }
        if (at == Climbs.SPREADS - 6) { MomentFilm.play(SoundEvents.BEACON_ACTIVATE, .9F, .8F); MomentFilm.play(SoundEvents.CONDUIT_ACTIVATE, .9F, .7F); }
        if (at == Climbs.SPREADS + 14) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .6F);
    }
    private static void holds(int at) {
        if (at < Holds.LOOK && at % 9 == 2 && at < Holds.RADIO + 20) MomentFilm.play(SoundEvents.CHAIN_STEP, .35F, .5F);
        if (at < Holds.ROUND && at % 40 == 6) MomentFilm.play(SoundEvents.BEACON_AMBIENT, .4F, 1.2F);
        if (at == Holds.LOOK + 10) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_CHIME, .5F, .6F);
        if (at == Holds.LILY) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .8F, .5F);
        if (at == Holds.IN) { MomentFilm.play(SoundEvents.SLIME_BLOCK_PLACE, .8F, .5F); MomentFilm.play(SoundEvents.RAVAGER_HURT, .35F, .5F); }
        if (at == Holds.OUT) { MomentFilm.play(SoundEvents.TRIDENT_RETURN, 1, .7F); MomentFilm.play(SoundEvents.AMETHYST_CLUSTER_BREAK, 1, .5F); MomentFilm.play(SoundEvents.RAVAGER_ROAR, .5F, .5F); }
        if (at == Holds.OUT + 16) MomentFilm.play(SoundEvents.CONDUIT_DEACTIVATE, .8F, .5F);
        if (at == Holds.FALLS - 14) MomentFilm.play(SoundEvents.BEACON_POWER_SELECT, .9F, 1.2F);
        if (at == Holds.FALLS + 8) MomentFilm.play(SoundEvents.ELYTRA_FLYING, .3F, .7F);
        if (at == Holds.CAUGHT - 8) MomentFilm.play(SoundEvents.TRIDENT_RIPTIDE_3.value(), .9F, .8F);
        if (at == Holds.CAUGHT + 2) MomentFilm.play(SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .5F);
        if (at == Holds.CAUGHT + 14) MomentFilm.play(SoundEvents.RAVAGER_STEP, .6F, .5F);
        if (at == Holds.TWO + 6) { MomentFilm.play(SoundEvents.BEACON_ACTIVATE, .8F, .7F); MomentFilm.play(SoundEvents.CONDUIT_ACTIVATE, .7F, .7F); }
        if (at == Holds.RISES) { MomentFilm.play(SoundEvents.BEACON_ACTIVATE, 1, .5F); MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .5F); }
        // Out there there is nothing to hear but what it is like.
        if (at == Holds.ROUND) MomentFilm.play(SoundEvents.CONDUIT_AMBIENT, .8F, .5F);
        if (at == Holds.MEET) { MomentFilm.play(SoundEvents.BEACON_POWER_SELECT, .8F, .5F); MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, .7F); }
        if (at == Holds.CLOSED) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_CHIME, 1, .5F);
        if (at == Holds.BREAKS) MomentFilm.play(SoundEvents.WARDEN_SONIC_BOOM, .7F, .5F);
        if (at == Holds.BREAKS + 20) MomentFilm.play(SoundEvents.FIRE_AMBIENT, .8F, .5F);
        if (at == Holds.HANDS || at == Holds.HANDS + 26) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, 1, .7F);
        if (at == Holds.TEARS) { MomentFilm.play(SoundEvents.GLASS_BREAK, 1, .5F); MomentFilm.play(SoundEvents.TRIDENT_THUNDER.value(), .7F, .6F); }
        if (at > Holds.TEARS && at < Holds.PUSH && at % 26 == 3) MomentFilm.play(SoundEvents.BEACON_AMBIENT, .6F, .6F);
        if (at == Holds.LEANS + 10) MomentFilm.play(SoundEvents.CONDUIT_ACTIVATE, .5F, .6F);
        if (at == Holds.PUSH) { MomentFilm.play(SoundEvents.BEACON_POWER_SELECT, 1, .5F); MomentFilm.play(SoundEvents.TRIDENT_RIPTIDE_3.value(), .6F, .5F); }
        if (at == Holds.BURSTS) { MomentFilm.play(SoundEvents.GLASS_BREAK, 1, .5F); MomentFilm.play(SoundEvents.GENERIC_EXPLODE.value(), 1, .5F); MomentFilm.play(SoundEvents.AMETHYST_CLUSTER_BREAK, 1, .5F); }
        if (at == Holds.BURSTS + 14) MomentFilm.play(SoundEvents.BEACON_DEACTIVATE, 1, .5F);
        if (at == Holds.FAR + 4) MomentFilm.play(SoundEvents.CONDUIT_AMBIENT, .6F, .5F);
        if (at == Holds.FAR + 40 || at == Holds.NIGHT + 6) MomentFilm.play(SoundEvents.FIRE_AMBIENT, .35F, .5F);
        if (at == Holds.KNEES + 3) MomentFilm.play(SoundEvents.ARMOR_EQUIP_LEATHER.value(), .9F, .6F);
        if (at == Holds.KNEES + 5) MomentFilm.play(SoundEvents.IRON_GOLEM_STEP, .3F, .7F);
        if (at == Holds.CANDLE - 20 || at == Holds.CANDLE + 30) MomentFilm.play(SoundEvents.CANDLE_AMBIENT, 1.6F, .9F);
    }
}
