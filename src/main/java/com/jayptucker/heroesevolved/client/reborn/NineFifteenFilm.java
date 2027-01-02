package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.Careful;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.entity.client.HughsCap;
import com.jayptucker.heroesevolved.entity.client.StoryActorRenderer;
import com.jayptucker.heroesevolved.entity.client.TrainRiders;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.LighthousePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.reborn.NineFifteen;
import com.jayptucker.heroesevolved.reborn.NineFifteenGeometry;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.village.Days;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.reborn.NineFifteenGeometry.*;

/**
 * "Nine-fifteen" ({@code reborn/NineFifteen}): Hugh, who wouldn't come in, at the mouth of the tunnel. He hears it arrive, and he thinks he knows what that means, and gets his
 * cap off for it. And out of the dust come some people he has only ever seen through a window; and the last of them is seven, and has had her hand up since he was thirty-one. She
 * finishes the wave.
 * <p>
 * Everybody in it but the players is this screen's own, and so is the hour: it is evening, and the sun is behind him and shines straight in at them. The dust, the light in it
 * and what came out with it are the tunnel's ({@code setpiece/TunnelArt}), which goes by {@link #t}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class NineFifteenFilm {
    /** The sun low over the end of the cutting. */
    private static final int EVENING = 11_900;
    private static final double EYES = 1.6, HER_EYES = 1.02;

    private static @Nullable LighthousePayload told;
    private static @Nullable ClientLevel where;
    private static Vec3 corner = Vec3.ZERO;
    private static @Nullable StoryActorEntity hugh, nell;
    private static final List<CivilianEntity> SIX_OF_THEM = new ArrayList<>();
    /** These are drawn by the film, and nobody else is. */
    private static boolean drawing;
    /** The hour it was, for when it is over. */
    private static long hour = -1;

    /** What each of the two does, from when. */
    private record Does(int from, Pose pose) {}
    private static final List<Does> HIS = List.of(new Does(-40, Pose.WAITS), new Does(BOOM + 1, Pose.STARTLE), new Does(BOOM + 20, Pose.WAITS), new Does(UNCAPS, Pose.UNCAPS), new Does(ANSWERS, Pose.ANSWERS), new Does(KNEELS, Pose.LOW), new Does(REACHES - 4, Pose.HOLDS_HER)),
            HERS = List.of(new Does(COMES, Pose.HAND_UP), new Does(WAVES, Pose.WAVES_ON), new Does(KNEELS, Pose.RUN), new Does(REACHES - 4, Pose.ROUND_HIM));
    /** His cap comes off his head; and out of his hand, and is on the ground. */
    private static final int OFF = UNCAPS + 13, DROPPED = KNEELS + 2, LIES = KNEELS + 12;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return ENDS; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return where != null && Minecraft.getInstance().level == where; }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp((t - 3) / 14, 0, 1), Mth.clamp((t - ENDS + 14) / 12, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { heard(at); }
        @Override public boolean hushes() { return true; }
        // (The players walk out in {@link #stage}: they aren't seen where they stand before they are there, and nobody else is there at all.)
        @Override public boolean hides(Entity e, float t) { return !drawing && e instanceof LivingEntity; }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            if (where == null || told == null || t >= BRICKS) return;
            drawing = true;
            try { people(cam, t, pose, buffers); } finally { drawing = false; }
            buffers.endBatch();
        }
        /** The sun is behind him and on them; and when it is his face that is looked at, there is as much sky as there is outside. */
        @Override public Vec3 @Nullable [] light(float t) {
            if (t >= FACE && t < DUST) return new Vec3[] {new Vec3(.5, .75, -.75), new Vec3(-.8, .5, .3)};
            return new Vec3[] {new Vec3(-.85, .45, -.3), new Vec3(-.2, .9, -.55)};
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return at(HUGH, EYES - .1, 0); }
        @Override public @Nullable Vec3 placed(Player who) { int i = place(who); return i < 0 ? null : NineFifteen.stands(corner, i); }
        @Override public @Nullable Vec3 stands(Player who, int t) { return FilmBodies.spot(who); }
    };

    private NineFifteenFilm() {}

    /** The server's word. */
    public static void told(LighthousePayload p) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (p.film() != LighthousePayload.NINE_FIFTEEN || mc.level == null) return;
        told = p;
        where = mc.level;
        corner = Vec3.atLowerCornerOf(p.at());
        hour = -1;
        hugh = Doubles.of(Role.HUGH, where);
        nell = Doubles.of(Role.NELL, where);
        var size = nell.getAttribute(Attributes.SCALE);
        if (size != null) size.setBaseValue(TrainRiders.SMALL);
        for (TunnelGeometry.Aboard a : TunnelGeometry.ABOARD) if (!a.child()) {
            CivilianEntity one = new CivilianEntity(ModEntities.CIVILIAN.get(), where);
            one.look(a.look());
            SIX_OF_THEM.add(one);
        }
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    private static void stop() {
        MomentFilm.stop(REEL);
        back();
        SIX_OF_THEM.clear();
        hugh = nell = null;
        told = null;
        where = null;
    }
    private static void back() {
        if (hour >= 0 && where != null && where == Minecraft.getInstance().level) where.setDayTime(hour);
        hour = -1;
    }
    /** Ticks into it on this screen, or -1 (its music and the tunnel's own art go by it). */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    private static int place(Player who) { return told == null ? -1 : told.people().indexOf(who.getId()); }
    private static Vec3 at(double out, double high, double aside) { return NineFifteenGeometry.at(corner, out, high, aside); }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (told == null || where == null || where != Minecraft.getInstance().level) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t < 0) { back(); return; }
        if (hour < 0) hour = where.getDayTime();
        where.setDayTime(hour - Math.floorMod(hour, Days.DAY) + EVENING + (long) t);
    }

    // ------------------------------------------------------------------ who is in it

    private static void people(Vec3 cam, float t, PoseStack pose, MultiBufferSource buffers) {
        Vec3 his = at(HUGH, 0, 0);
        double @Nullable [] hers = nell(t);
        Vec3 face = hers == null ? at(0, 1.7, 0) : at(hers[0], HER_EYES, hers[1]);
        // His eyes: on the dark; on the ground, once he thinks he knows; on somebody's feet, and up them; and on her.
        Vec3 dark = at(-3, 1.9, 0), down = at(HUGH - 1.6, .1, 0), feet = at(1, .6, .8), sees = dark.lerp(down, k(t, UNCAPS + 8, UNCAPS + 26)).lerp(feet, k(t, DUST + 12, DUST + 24)).lerp(at(1.6, 1.5, 1), k(t, DUST + 24, DUST + 44)).lerp(face, k(t, COMES + 14, COMES + 28));
        hugh.cap = t < OFF ? StoryActorEntity.Cap.ON : t < DROPPED ? StoryActorEntity.Cap.IN_HAND : StoryActorEntity.Cap.OFF;
        does(hugh, HIS, t);
        put(hugh, cam, his, at(0, 0, 0), sees, t >= KNEELS + 8 ? EYES - .55 : EYES, t, pose, buffers);
        if (t >= DROPPED) cap(cam, t, his, pose, buffers);
        if (hers != null) {
            does(nell, HERS, t);
            strides(nell, t, NineFifteenGeometry::nell);
            put(nell, cam, at(hers[0], 0, hers[1]), at(HUGH, 0, 0), at(HUGH, t >= KNEELS + 6 ? 1.1 : EYES, 0), HER_EYES, t, pose, buffers);
        }
        for (int i = 0; i < SIX_OF_THEM.size(); i++) {
            Comes c = SIX.get(i);
            double[] on = c.walks(t);
            if (on == null) continue;
            CivilianEntity one = SIX_OF_THEM.get(i);
            strides(one, t, c::walks);
            put(one, cam, at(on[0], 0, on[1]), at(on[0] + 4, 0, on[1] + (c.aside() - on[1]) * .4), about(i, t, on), EYES, t, pose, buffers);
        }
        for (Player p : FilmBodies.players(where, told.people())) {
            Comes c = round(place(p));
            double[] on = c.walks(t);
            if (on != null) walks(p, cam, c, on, t, pose, buffers);
        }
    }
    /** What one of the six looks at: where they are going, and then the sky, which they haven't seen for a while; and each other; and at those two. */
    private static Vec3 about(int i, float t, double[] on) {
        float n = Mth.sin(i * 2.3F + 1), at = SIX.get(i).at() + WALK;
        Vec3 ahead = at(on[0] + 3, 1.4, on[1]), sky = at(on[0] + 3, 3.2 + .8 * n, on[1] + 1.8 * n), other = at(SIX.get((i + 1) % SIX.size()).out(), EYES, SIX.get((i + 1) % SIX.size()).aside());
        return ahead.lerp(sky, k(t, at - 34, at - 18)).lerp(other, k(t, at + 4 + 5 * n, at + 14 + 5 * n)).lerp(at(HUGH - 1, 1.2, 0), k(t, WAVES + 10 * n, WAVES + 14 + 10 * n));
    }

    private interface Way { double @Nullable [] at(float t); }
    /** Their feet go as fast as the ground does. */
    private static void strides(LivingEntity who, float t, Way way) {
        double[] was = way.at(t - 1), on = way.at(t);
        float step = was == null || on == null ? 0 : (float) Math.hypot(on[0] - was[0], on[1] - was[1]), gone = on == null ? 0 : (float) (on[0] - INSIDE);
        float pace = Math.min(1, step * 4), size = who.getScale();
        // (The game's own count of it can't be set, only gone on with: a step to where it should be, and one at the pace it goes.)
        float to = gone * 4 / Math.max(.4F, size) - pace * (t - Mth.floor(t)) - who.walkAnimation.position();
        who.walkAnimation.setSpeed(to);
        who.walkAnimation.update(to, 1);
        who.walkAnimation.setSpeed(pace);
        who.walkAnimation.update(pace, 1);
    }
    /** {@code who} is in whichever pose of theirs it is by now, and comes into it out of the one before. */
    private static void does(StoryActorEntity who, List<Does> all, float t) {
        int n = 0;
        while (n + 1 < all.size() && t >= all.get(n + 1).from) n++;
        Does now = all.get(n), before = all.get(Math.max(0, n - 1));
        who.pose(now.pose);
        who.previousPose = before.pose;
        who.previousAge = now.from - before.from;
        who.shownPose = now.pose;
        who.tickCount = 1000 + Mth.floor(t);
        who.poseSince = 1000 + now.from;
    }
    /** One of them: feet at {@code at}, turned to {@code facing}, and their eyes on {@code sees}. */
    private static void put(LivingEntity who, Vec3 cam, Vec3 at, Vec3 facing, Vec3 sees, double eyes, float t, PoseStack pose, MultiBufferSource buffers) {
        Vec3 way = facing.subtract(at), look = sees.subtract(at.add(0, eyes, 0));
        float yaw = yaw(way), head = yaw + Mth.clamp(Mth.wrapDegrees(yaw(look) - yaw), -68, 68), pitch = Mth.clamp((float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG), -45, 50);
        FilmBodies.put(who, at, at);
        who.setYRot(yaw); who.yRotO = yaw;
        who.yBodyRot = who.yBodyRotO = yaw;
        who.yHeadRot = who.yHeadRotO = head;
        who.setXRot(pitch); who.xRotO = pitch;
        if (!(who instanceof StoryActorEntity)) who.tickCount = 1000 + Mth.floor(t) + who.getId() * 37 % 400;
        Careful.draw(who, pose, buffers, to -> Minecraft.getInstance().getEntityRenderDispatcher().render(who, at.x - cam.x, at.y - cam.y, at.z - cam.z, yaw, t - Mth.floor(t), pose, to, light(at)));
    }
    /** One of the players, who comes out with them: they are where they will stand already, and only seen on their way there. */
    private static void walks(Player p, Vec3 cam, Comes c, double[] on, float t, PoseStack pose, MultiBufferSource buffers) {
        Vec3 was = p.position(), old = new Vec3(p.xo, p.yo, p.zo), older = new Vec3(p.xOld, p.yOld, p.zOld);
        float[] turned = {p.getYRot(), p.yRotO, p.yBodyRot, p.yBodyRotO, p.yHeadRot, p.yHeadRotO, p.getXRot(), p.xRotO};
        int ticks = p.tickCount;
        strides(p, t, c::walks);
        Vec3 to = at(on[0], 0, on[1]), sees = at(on[0] + 3, 1.5, on[1]).lerp(at(HUGH, 1.4, 0), k(t, c.at() + 44, c.at() + 58));
        try {
            put(p, cam, to, at(on[0] + 4, 0, on[1]), sees, EYES, t, pose, buffers);
        } finally {
            p.setPos(was);
            p.xo = old.x; p.yo = old.y; p.zo = old.z;
            p.xOld = older.x; p.yOld = older.y; p.zOld = older.z;
            p.setYRot(turned[0]); p.yRotO = turned[1]; p.yBodyRot = turned[2]; p.yBodyRotO = turned[3]; p.yHeadRot = turned[4]; p.yHeadRotO = turned[5]; p.setXRot(turned[6]); p.xRotO = turned[7];
            p.tickCount = ticks;
            strides(p, 0, x -> null);
        }
    }
    private static float yaw(Vec3 way) { return (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG); }
    private static int light(Vec3 at) { return LevelRenderer.getLightColor(where, BlockPos.containing(at.add(0, 1, 0))); }

    /** It goes where nobody is looking: out of his hand, and over once, and lies there. */
    private static void cap(Vec3 cam, float t, Vec3 his, PoseStack pose, MultiBufferSource buffers) {
        float down = Mth.clamp((t - DROPPED) / (LIES - DROPPED), 0, 1);
        Vec3 palm = StoryActorRenderer.palm(hugh), lies = at(CAP[0], .02, CAP[1]), from = his.add(palm == null ? new Vec3(0, .8, 0) : palm);
        if (dropped == null || t < DROPPED + 1) dropped = from;
        Vec3 on = dropped.lerp(lies, down).add(0, (dropped.y - lies.y) * (down - down * down), 0);
        pose.pushPose();
        pose.translate(on.x - cam.x, on.y - cam.y, on.z - cam.z);
        pose.mulPose(Axis.YP.rotationDegrees(-60 + 90 * down));
        pose.mulPose(Axis.XP.rotationDegrees(-74 * (1 - down)));
        HughsCap.lies(pose, buffers, light(lies));
        pose.popPose();
    }
    private static @Nullable Vec3 dropped;

    // ------------------------------------------------------------------ the lens

    /** From the first six numbers to the second: where it is and what it looks at, each {out, up, aside}. */
    private static Vec3[] shot(float k, double... v) { return new Vec3[] {at(Mth.lerp(k, v[0], v[6]), Mth.lerp(k, v[1], v[7]), Mth.lerp(k, v[2], v[8])), at(Mth.lerp(k, v[3], v[9]), Mth.lerp(k, v[4], v[10]), Mth.lerp(k, v[5], v[11]))}; }
    private static Vec3 @Nullable [] lens(float t) {
        if (told == null) return null;
        Vec3[] on = steady(t);
        // It is felt out here too.
        float shake = t < BOOM ? 0 : .1F * (float) Math.exp(-(t - BOOM) / 9);
        if (shake < .002F) return on;
        Vec3 off = new Vec3(0, shake * Mth.sin(t * 2.6F), shake * .7F * Mth.sin(t * 3.3F + 1));
        return new Vec3[] {on[0].add(off), on[1].add(off.scale(-.6))};
    }
    private static Vec3[] steady(float t) {
        // Him, and the dark, over his shoulder.
        if (t < FACE) return shot(t / FACE, 9.9, 2.05, 1.9, 0, 2.1, -.3, 8.7, 1.95, 1.5, 0, 2, -.2);
        // His face.
        if (t < DUST) return shot((t - FACE) / (DUST - FACE), 3.7, 1.86, -1.35, 6.3, 1.56, -.02, 4, 1.8, -1.15, 6.3, 1.55, -.02);
        // Dust; and then somebody's feet; and all of them.
        if (t < HER) return shot(k(t, DUST, HER), 8.5, 1.72, 1.75, .6, 1.5, .1, 7.9, 1.68, 1.35, 1.4, 1.25, .1);
        // Her hand.
        if (t < KNEELS) return shot(k(t, HER, KNEELS), 4.95, 1.3, .95, 2.6, 1.12, .02, 4.6, 1.26, .7, 2.6, 1.1, .02);
        // Over his shoulder, she runs.
        if (t < HOLDS_HER) return shot(k(t, KNEELS - 6, HOLDS_HER + 20), 9.4, 1.7, 2.6, 4.9, 1.0, .1, 8.6, 1.4, 1.9, 5.4, 1.02, .05);
        // The two of them, from beside them, and nearer.
        return t < BRICKS ? shot(k(t, HOLDS_HER - 20, BRICKS + 10), 6.5, 1.12, 3.1, 6.02, .95, 0, 6.1, 1.1, 2.35, 6.0, .98, 0)
                // And what is left of somebody.
                : shot(k(t, BRICKS, ENDS), 2.9, 2.4, 2.4, -1.4, 1.35, 3.7, 2.4, 2.25, 2.6, -1.4, 1.2, 3.6);
    }
    /** She has got to him: the lens goes round to the side. */
    private static final int HOLDS_HER = REACHES + 2;
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t >= 0) event.setFOV(t < FACE ? 50 : t < DUST ? 38 : t < HER ? 48 : t < KNEELS ? 38 : t < HOLDS_HER ? 46 : t < BRICKS ? 40 : 48);
    }

    // ------------------------------------------------------------------ what is heard

    private static void heard(int t) {
        if (t < BOOM) {
            if (t == 4) MomentFilm.play(SoundEvents.ELYTRA_FLYING, .08F, .6F);
            // The rails, first: nearer together, and higher.
            if (t >= 22 && (t - 22) % Math.max(3, 9 - (t - 22) / 7) == 0) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .12F + .012F * (t - 22), .55F + .016F * (t - 22));
        }
        if (t > BOOM && t < BOOM + 46 && t % 3 == 0) MomentFilm.play(t % 2 == 0 ? SoundEvents.STONE_BREAK : SoundEvents.GRAVEL_BREAK, .7F * (1 - (t - BOOM) / 46F), .5F + .1F * (t % 5));
        // Feet on the stones, more of them; and a small pair, at a run.
        if (t >= DUST + 2 && t < HER + 14 && t % (t < COMES ? 7 : 4) == 0) MomentFilm.play(SoundEvents.GRAVEL_STEP, .28F, .8F + .05F * (t % 7));
        if (t > KNEELS && t < REACHES && t % 4 == 0) MomentFilm.play(SoundEvents.GRAVEL_STEP, .5F, 1.35F);
        switch (t) {
            case BOOM -> {
                MomentFilm.play(SoundEvents.WARDEN_SONIC_BOOM, 1, .5F);
                MomentFilm.play(SoundEvents.GENERIC_EXPLODE.value(), .9F, .5F);
                MomentFilm.play(SoundEvents.ANVIL_LAND, .7F, .4F);
            }
            case BOOM + 5 -> MomentFilm.play(SoundEvents.IRON_GOLEM_DEATH, .7F, .4F);
            case BOOM + 13 -> MomentFilm.play(SoundEvents.ANVIL_LAND, .4F, .35F);
            case UNCAPS + 9, UNCAPS + 24 -> MomentFilm.play(SoundEvents.ARMOR_EQUIP_LEATHER.value(), .5F, .9F);
            case KNEELS + 10 -> MomentFilm.play(SoundEvents.GRAVEL_HIT, .8F, .7F);
            case LIES -> MomentFilm.play(SoundEvents.WOOL_PLACE, .5F, 1.1F);
            case REACHES -> MomentFilm.play(SoundEvents.WOOL_HIT, 1, .8F);
            case DROPS -> MomentFilm.play(SoundEvents.CHAIN_FALL, .6F, .8F);
            case DROPS + 4 -> { MomentFilm.play(SoundEvents.IRON_TRAPDOOR_CLOSE, .9F, .6F); MomentFilm.play(SoundEvents.BELL_BLOCK, .5F, 1.5F); }
            default -> { }
        }
    }
}
