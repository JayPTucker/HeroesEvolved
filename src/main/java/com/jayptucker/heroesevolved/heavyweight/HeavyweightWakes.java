package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.intro.AwakeningScene;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * How Heavyweight wakes: something far too big is coming down, on them or on somebody beside them. They put their hands
 * up, and it stops. They look up, and they are holding it; then they find out what else can be done with it.
 *
 * <p>What comes down is a piece of the End out of the open sky, or a slab of whatever roof is over them (drawn, never
 * taken out of it); or, when the one attacking is itself far too big, the attacker. Whoever it ends up on top of afterwards
 * is whoever was after them.
 */
public final class HeavyweightWakes implements AwakeningScene {
    /** When it lands in their hands; after the release: when they turn, when the throw begins, and how long it all is. */
    static final int CATCHES = 9, TURNS_AT = 9, THROWS_AT = 14;
    public static final int RELEASES = 48;
    private static final int WEIGHS = 6;
    private static final double SKY = 17, BEHIND = 5;

    private static final class Scene {
        /** Where they stand to catch it, and what for. */
        Vec3 stand;
        HeftShape shape = HeftShape.NONE;
        HeftEntity falling;
        LivingEntity leaps;
        Vec3 from;
        Load.Held held;
        LivingEntity at;
        Vec3 way;
    }
    private final Map<UUID, Scene> scenes = new HashMap<>();

    // ---- It comes down

    @Override public void begin(Who who) {
        ServerPlayer p = who.owner();
        ServerLevel level = p.serverLevel();
        Scene s = new Scene();
        scenes.put(p.getUUID(), s);
        s.stand = p.position();
        if (who.ally()) {
            // A step in under it with them, from whichever side they were on.
            Vec3 off = p.position().subtract(who.ward().position()).multiply(1, 0, 1);
            off = off.lengthSqr() < 1e-4 ? who.facing().scale(-1) : off.normalize();
            s.stand = p.distanceTo(who.ward()) < 1.6 ? p.position() : Ground.floor(level, who.ward().position().add(off.scale(1.1)).add(0, .5, 0), 3);
        }
        s.leaps = who.peril() != Danger.Peril.FIGHT ? null : who.threats(9).stream()
                .filter(t -> t instanceof Mob && !Casts.boss(t) && Weighing.of(t) >= 3 && Load.refuses(p, t, false) == null)
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
        Vec3 head = s.stand.add(0, 2, 0);
        if (s.leaps != null) { s.from = s.leaps.position(); sound(p, s.from, SoundEvents.RAVAGER_ROAR, .9F, 1); return; }
        HitResult roof = level.clip(new ClipContext(head, head.add(0, SKY + 3, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        boolean open = roof.getType() == HitResult.Type.MISS;
        double room = open ? SKY : roof.getLocation().y - s.stand.y;
        BlockState of = open ? null : level.getBlockState(BlockPos.containing(roof.getLocation().add(0, .3, 0)));
        s.shape = rock(room > 5.5, of == null || of.isAir() || of.hasBlockEntity() ? null : of, p.getRandom().nextInt(4));
        // Out of the sky it comes in from behind them, so that the shadow gets there first.
        s.from = open ? s.stand.subtract(who.facing().scale(BEHIND)).add(0, SKY, 0) : new Vec3(s.stand.x, roof.getLocation().y - .1, s.stand.z);
        s.falling = new HeftEntity(ModEntities.HEFT.get(), level);
        s.falling.shape(s.shape);
        s.falling.mode(HeftEntity.LEVEL);
        s.falling.setPos(s.from);
        level.addFreshEntity(s.falling);
        show(p, Piece.HEAVY_MARK, s.stand, s.stand, s.shape.reach() * 1.25, null, -100 - CATCHES);
        sound(p, s.stand.add(0, 6, 0), cue(PowerCue.HEAVY), 1.1F, .55F);
        if (!open) sound(p, roof.getLocation(), s.shape.first().getSoundType().getBreakSound(), 1.6F, .5F);
    }

    /** A lump of what has been coming down here since the End did, or a piece of the roof: broken all round, with nothing square about it. */
    private static HeftShape rock(boolean tall, BlockState roof, int turn) {
        BlockState body = roof != null ? roof : Blocks.END_STONE.defaultBlockState(), hard = roof != null ? roof : Blocks.OBSIDIAN.defaultBlockState();
        String[] layers = tall ? new String[]{" bb/bbb/bb ", "bbh/bhb/bbb", " h /bb / b "} : new String[]{"bbb/bbb/ bb"};
        List<HeftShape.Cell> cells = new ArrayList<>();
        // (The first cell is what it sounds and breaks like.)
        cells.add(new HeftShape.Cell(new BlockPos(0, 0, 0), body));
        for (int y = 0; y < layers.length; y++) {
            String[] rows = layers[y].split("/");
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) {
                char what = rows[x].charAt(z);
                int tx = turn % 2 == 0 ? x - 1 : z - 1, tz = turn % 2 == 0 ? z - 1 : 1 - x;
                if (turn >= 2) { tx = -tx; tz = -tz; }
                if (what == ' ' || tx == 0 && y == 0 && tz == 0) continue;
                cells.add(new HeftShape.Cell(new BlockPos(tx, y, tz), what == 'h' ? hard : body));
            }
        }
        return new HeftShape(List.copyOf(cells), false);
    }

    @Override public void charge(Who who, int age) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        if (s == null) return;
        if (age < CATCHES && who.frame().distanceToSqr(s.stand) > .05) PowerCombos.glide(p, step(who, s, age), step(who, s, age + 1));
        if (age == CATCHES) { if (who.frame().distanceToSqr(s.stand) > .05) PowerCombos.still(p); caught(who, s); return; }
        if (age > CATCHES) return;
        // A tick ahead of the drawing, which is always catching up with it.
        double k = Math.min(1, (age + 1) / (double) CATCHES);
        if (s.falling != null) {
            Vec3 at = s.from.lerp(s.stand.add(0, 1.9, 0), k * k);
            s.falling.setPos(at);
        } else if (s.leaps != null && s.leaps.isAlive()) {
            Vec3 at = flight(s.from, s.stand.add(0, 1.9, 0), 4.5, k);
            s.leaps.teleportTo(at.x, at.y, at.z);
            s.leaps.setDeltaMovement(Vec3.ZERO);
            s.leaps.resetFallDistance();
        }
    }
    private static Vec3 step(Who who, Scene s, int age) {
        double k = Math.clamp((age - 1) / (double) (CATCHES - 2), 0, 1);
        return who.frame().lerp(s.stand, k * k * (3 - 2 * k));
    }

    /** And it stops. */
    private void caught(Who who, Scene s) {
        ServerPlayer p = who.owner();
        Vec3 over = s.stand.add(0, 1.9, 0);
        if (s.leaps != null) s.held = Load.caught(p, s.leaps, HeftShape.NONE, Weighing.of(s.leaps), over);
        else {
            if (s.falling != null) s.falling.discard();
            s.held = Load.caught(p, null, s.shape, WEIGHS, over.add(0, s.shape.half(), 0));
        }
        s.falling = null;
        // (No slabs: they would land on top of whoever is standing in the middle of it, and they are who this is about.)
        dent(p, p.position(), 3.4, 9, true);
        shake(p, p.position(), 20, 1.1F, 12);
        show(p, Piece.HEAVY_CATCH, p.position().add(0, 2, 0), p.position().add(0, 6, 0), 1, p, 1);
        sound(p, p.position(), SoundEvents.ANVIL_LAND, .55F, .5F);
        sound(p, p.position(), cue(PowerCue.HEAVY), 1.3F, .7F);
        // Whoever was close enough to be under it as well goes over backwards.
        for (LivingEntity t : who.threats(5)) if (t != s.leaps)
            Casts.move(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.75).add(0, .3, 0));
    }

    // ---- They are holding it

    @Override public void release(Who who) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        Weights.WEIGHTS.refresh(p);
        if (s == null) return;
        // It goes up the rest of the way, and the ground under them gives a little more.
        dent(p, p.position(), 1.8, 3, true);
        sound(p, p.position(), cue(PowerCue.DODGE), 1, .7F);
    }

    /** Who it is for next: whoever was after them, the nearest there is room to throw it at. */
    private static void aims(Who who, Scene s) {
        ServerPlayer p = who.owner();
        s.at = who.threats(26).stream().filter(t -> t != s.leaps && (who.danger() || t instanceof Mob m && m.getTarget() == p) && t.distanceTo(p) > 1.5)
                .min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
        Vec3 to = s.at == null ? null : s.at.position().subtract(p.position()).multiply(1, 0, 1);
        s.way = to == null || to.lengthSqr() < 1e-3 ? who.facing() : to.normalize();
    }

    @Override public void after(Who who, int tick) {
        ServerPlayer p = who.owner();
        Scene s = scenes.get(p.getUUID());
        if (s == null || s.held == null) return;
        if (s.way == null) aims(who, s);
        if (tick == TURNS_AT || tick == THROWS_AT + 3) PowerCombos.face(p, s.at != null ? Casts.centre(s.at) : p.getEyePosition().add(s.way.scale(10)));
        if (tick == THROWS_AT) { pose(p, ArmPose.HEAVY_THROW_BIG, 22); sound(p, p.position(), cue(PowerCue.STRIKE), 1, .7F); }
        if (tick == THROWS_AT + THROWS_BIG) thrown(who, s);
    }
    private static void thrown(Who who, Scene s) {
        ServerPlayer p = who.owner();
        Load.Held h = s.held;
        s.held = null;
        if (!Load.of(p).contains(h)) return;
        Vec3 from = h.middle(), to = s.at != null && s.at.isAlive() ? Casts.centre(s.at) : Ground.floor(p.serverLevel(), p.position().add(s.way.scale(13)).add(0, 3, 0), 14);
        Vec3 way = to.subtract(from);
        double d = Math.max(.1, way.length());
        Vec3 v = way.scale(THROW_SPEED / d).add(0, Math.min(.62, THROW_GRAVITY * (d / THROW_SPEED + 1) / 2), 0);
        show(p, Piece.HEAVY_PATH, from, from.add(v.scale(7)), 0, null, h.weight());
        sound(p, from, cue(PowerCue.CAST), 1.2F, .8F);
        shake(p, p.position(), 6, .4F, 6);
        Hurl.let(p, h.weight());
        LivingEntity body = h.living();
        Throws.Flight f = Throws.fly(h, Throws.Way.ARC, v, h.weight(), Throws.base(h));
        if (f != null) Casts.start(new Lands(p, f, body, who.danger()));
    }

    /** Where it comes down, whoever was after them is under it. */
    private static final class Lands extends Casts.Cast {
        private final Throws.Flight f;
        private final LivingEntity body;
        private final boolean danger;
        private Vec3 last;
        Lands(ServerPlayer p, Throws.Flight f, LivingEntity body, boolean danger) { super(p, NewPowers.HEAVYWEIGHT); this.f = f; this.body = body; this.danger = danger; last = f.middle(); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return true; }
        @Override protected boolean tick() {
            if (!f.over()) { last = f.middle(); return age < 200; }
            if (!danger) return false;
            for (LivingEntity t : StyleHits.foes(p, last, 3.4)) if (Casts.foe(p, t)) Danger.strike(p, t, p.damageSources().playerAttack(p), 6);
            if (body != null && body.isAlive() && Casts.foe(p, body)) Danger.strike(p, body, p.damageSources().playerAttack(p), 6);
            return false;
        }
    }

    @Override public void over(ServerPlayer p, boolean whole) {
        Scene s = scenes.remove(p.getUUID());
        if (s == null) return;
        if (s.falling != null) s.falling.discard();
        if (s.held != null && Load.of(p).contains(s.held)) Load.drop(s.held);
    }

    // ---- Seen

    /** Where the first shot ends, ahead of them and to the side, and the second begins. */
    private static final double LAST_F = 3.6, LAST_S = 2.3;

    /** From the ground before them and off to one side (whoever they face stands straight ahead), looking up at what is on its way; then level with their face as it stops. */
    @Override public Ultimates.Cam charging(Who who, int ticks) {
        Scene s = scenes.get(who.owner().getUUID());
        return Ultimates.Cam.of(s == null ? who.frame() : s.stand, who.facing())
                .key(0, 2.1, 2.4 * who.side(), .5, 0, 0, 5).key(CATCHES - 2, 2.4, 2.4 * who.side(), .45, 0, 0, 3.4).key(CATCHES + 1, 3, 2.3 * who.side(), .6, 0, 0, 1.9)
                .key(ticks, LAST_F, LAST_S * who.side(), .8, 0, 0, 2.05);
    }
    /** Round to behind their shoulder, down the line it goes. */
    @Override public Ultimates.Cam releasing(Who who, int hold) {
        Scene s = scenes.get(who.owner().getUUID());
        if (s == null || s.held == null) return null;
        aims(who, s);
        Vec3 f = who.facing(), side = new Vec3(-f.z, 0, f.x).scale(who.side()), right = new Vec3(-s.way.z, 0, s.way.x);
        Vec3 was = s.stand.add(f.scale(LAST_F)).add(side.scale(LAST_S)).add(0, .8, 0), up = s.stand.add(0, 2.2, 0);
        double way = Math.signum(right.dot(was.subtract(s.stand)));
        if (way == 0) way = 1;
        Vec3 aside = s.stand.add(right.scale(3.6 * way)).add(0, 1.3, 0), behind = s.stand.subtract(s.way.scale(3.9)).add(right.scale(1.9 * way)).add(0, 2.1, 0);
        double far = s.at == null ? 9 : Math.clamp(s.at.distanceTo(who.owner()), 4, 16);
        Vec3 there = s.stand.add(s.way.scale(far)).add(0, 1.2, 0);
        return Ultimates.Cam.of(s.stand, f).key(0, was, s.stand.add(0, 2.05, 0)).key(TURNS_AT - 2, was.add(0, .15, 0), up)
                .key(THROWS_AT, aside, up.add(s.way.scale(.8))).key(THROWS_AT + THROWS_BIG + 1, behind, there).key(hold, behind.add(s.way.scale(.4)), there);
    }
}
