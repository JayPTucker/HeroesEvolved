package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.regeneration.BodyService;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.mixin.CreeperSwellAccess;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/** What the four branches of Heavyweight's tree do: the moves that go on a key, and the passives the other classes ask about. */
final class HeavyweightNodes {
    /** Used to It: how long the same load has to be carried. */
    static final int USED = 400;
    /** A golem put down gently: how long it is yours. Load-Bearing: how still, and how far. */
    static final int GOLEM = 200, STILL = 12;
    static final double BEARING = 5, HAUL = 6, END = 2.6;

    private static final class State {
        ServerPlayer p;
        /** When they last ran, and when they last clapped. */
        long ran = -1000, clapped = -1000;
        int still;
        Vec3 was = Vec3.ZERO;
        /** Who has the other end of what they hold, or whose other end they have. */
        ServerPlayer helper, helps;
        int crouched;
        /** The last thing they threw, for Go With It, and when they last jumped. */
        Throws.Flight threw;
        long jumped = -1000;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Golems that think well of somebody for a while. */
    private record Golem(IronGolem body, ServerPlayer friend, long until) {}
    private static final List<Golem> GOLEMS = new java.util.ArrayList<>();

    private HeavyweightNodes() {}

    private static State state(ServerPlayer p) {
        State s = STATES.computeIfAbsent(p.getUUID(), id -> new State());
        if (s.p != p) { s.p = p; s.was = p.position(); s.still = 0; s.helper = s.helps = null; s.threw = null; }
        return s;
    }

    // ---- The moves on a key

    static boolean canUse(ServerPlayer p, String node) {
        if (Weights.WEIGHTS.spent(p)) { say(p, "heavyweight.heroesevolved.buckled"); return false; }
        return switch (node) {
            case "carry_this" -> {
                if (Load.tool(p) == null) { say(p, "heavyweight.heroesevolved.empty"); yield false; }
                LivingEntity to = StyleHits.aimed(p, 5, 1.4);
                if (to == null || Load.holds(p, to)) { say(p, "heavyweight.heroesevolved.nobody"); yield false; }
                yield true;
            }
            case "up_you_get" -> { boolean any = friend(p) != null; if (!any) say(p, "heavyweight.heroesevolved.no_friend"); yield any; }
            case "the_whole_house" -> WholeHouse.canUse(p);
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "carry_this" -> carryThis(p);
            case "punt" -> punt(p);
            case "up_you_get" -> upYouGet(p);
            case "the_whole_house" -> WholeHouse.lift(p);
            default -> false;
        };
    }

    /** Carry This: into their arms. They take it without thinking, and then they are holding it. */
    private static boolean carryThis(ServerPlayer p) {
        Load.Held h = Load.tool(p);
        LivingEntity to = StyleHits.aimed(p, 5, 1.4);
        if (h == null || to == null || Load.holds(p, to)) return false;
        pose(p, ArmPose.HEAVY_GIVE, 16);
        if (Casts.boss(to)) {
            // Nothing makes a boss stand still: it gets the weight of it, across the chest.
            Casts.start(later(p, 4, () -> { strike(p, to, damage(p, 6), StyleHits.level(p), Load.weight(p)); Throws.fly(h, Throws.Way.ARC, Casts.centre(to).subtract(h.middle()).normalize().scale(1.1), 0, Throws.base(h)); }));
            return true;
        }
        Casts.start(later(p, 4, () -> { if (to.isAlive() && Load.of(p).contains(h)) Casts.start(new Given(p, to, h)); }));
        return true;
    }
    /** Somebody standing there with their arms full. */
    static final class Given extends Casts.Cast {
        final LivingEntity to;
        private final Load.Held h;
        private final HeftEntity heft;
        private final int lasts;
        Given(ServerPlayer p, LivingEntity to, Load.Held h) {
            super(p, NewPowers.HEAVYWEIGHT);
            this.to = to; this.h = h; lasts = to instanceof ServerPlayer ? PLAYER_HELD : GIVEN_TICKS;
            Vec3 from = h.middle();
            heft = new HeftEntity(ModEntities.HEFT.get(), level);
            if (h.body == null) heft.shape(h.shape);
            if (!Load.loose(h, true)) { stop(); return; }
            h.heft.discard();
            heft.setPos(from);
            heft.bind(to, h.body, FRONT, h.weight, Load.half(h), 0, from);
            heft.mode(HeftEntity.GIVEN);
            level.addFreshEntity(heft);
            heft.startRiding(to, true);
            if (h.body != null) h.body.startRiding(heft, true);
            if (h.living() != null) Captives.hold(p, h.living(), Captives.How.HELD, lasts + 4);
            sound(p, from, cue(PowerCue.IMPACT), .9F, 1.2F);
            show(p, Piece.HEAVY_GRIP, Casts.centre(to), p.getEyePosition(), 1, to);
        }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (over() || !to.isAlive() || heft.isRemoved() || heft.getVehicle() != to || to.level() != level) return false;
            Captives.hold(p, to, Captives.How.HELD, 10);
            to.setDeltaMovement(to.getDeltaMovement().multiply(.1, 1, .1));
            if (to instanceof Mob mob) mob.getNavigation().stop();
            // Their knees go, a little at a time.
            if (age % 20 == 0) { sound(p, to.position(), SoundEvents.PLAYER_ATTACK_WEAK, .7F, .6F); to.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 1, false, false, true), p); }
            return age < lasts;
        }
        @Override protected void end() {
            Vec3 at = heft.middle(1);
            heft.loosen(); heft.stopRiding();
            if (h.body != null) {
                h.body.stopRiding();
                Load.place(h.body, p, at.subtract(0, h.body.getBbHeight() / 2, 0));
                if (h.living() != null) { Captives.free(h.living(), p); OneMore.down(p, h.living(), 20); }
            } else {
                Load.spill(h, to.position());
                show(p, Piece.HEAVY_BREACH, at, at.add(0, -1, 0), Math.clamp(h.shape.reach(), .6, 2), null, Block.getId(h.material()));
            }
            heft.discard();
            if (!to.isAlive() || to.level() != level) return;
            // They drop it on their own feet.
            strike(p, to, damage(p, 3 * (1 + .25 * (h.weight - 1))), new Vec3(0, -1, 0), h.weight);
        }
    }

    /** Punt: whatever is in front of your feet goes twenty-four blocks. */
    private static boolean punt(ServerPlayer p) {
        pose(p, ArmPose.HEAVY_PUNT, 18);
        Vec3 dir = StyleHits.level(p);
        Casts.start(later(p, 4, () -> {
            Vec3 at = p.position().add(dir.scale(1.2)), look = p.getLookAngle();
            // Twenty-four blocks, at the angle a ball leaves a boot.
            Vec3 way = new Vec3(dir.x * 1.32, .52 + Math.clamp(look.y * .5, -.1, .35), dir.z * 1.32);
            LivingEntity foe = null;
            for (LivingEntity t : foes(p, at.add(0, .6, 0), 2.3)) if (foe == null || t.distanceToSqr(p) < foe.distanceToSqr(p)) foe = t;
            if (foe != null) {
                Vec3 c = Casts.centre(foe);
                strike(p, foe, damage(p, 3.5), dir, Load.weight(p) + 1);
                if (!Casts.boss(foe) && !(foe instanceof ServerPlayer other && Load.heldBy(other) != null)) {
                    if (foe instanceof Creeper c2 && ((CreeperSwellAccess) c2).heroesEvolved$swell() > 0) c2.ignite();
                    Throws.kick(p, foe, way, damage(p, 4));
                }
                sound(p, c, cue(PowerCue.IMPACT), 1.1F, 1.1F); shake(p, c, 7, .4F, 5);
                return;
            }
            for (BlockPos cell : new BlockPos[]{BlockPos.containing(at.add(0, .3, 0)), BlockPos.containing(p.getEyePosition().add(p.getLookAngle().scale(2.4))), BlockPos.containing(at.add(0, -.6, 0))}) {
                BlockState of = p.level().getBlockState(cell);
                if (of.is(Blocks.TNT) || !Ground.comesUp(p, p.serverLevel(), cell, false)) continue;
                Ground.Hole hole = Ground.take(p, p.serverLevel(), List.of(cell));
                if (hole == null) continue;
                Throws.kick(p, HeftShape.one(of), Vec3.atBottomCenterOf(cell).add(0, .4, 0), hole, way);
                show(p, Piece.HEAVY_TEAR, Vec3.atCenterOf(cell), p.position(), .55, null, Block.getId(of));
                sound(p, Vec3.atCenterOf(cell), of.getSoundType().getBreakSound(), 1.1F, .8F);
                return;
            }
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_WEAK, .9F, .7F);
        }));
        return true;
    }

    private static LivingEntity friend(ServerPlayer p) {
        LivingEntity best = null; double score = 0;
        for (LivingEntity f : Casts.friends(p, p.position(), HAUL, false)) {
            if (Load.holds(p, f)) continue;
            boolean down = f instanceof ServerPlayer other && BodyService.isDowned(other);
            double s = (down ? 10 : 0) + (1 - f.getHealth() / f.getMaxHealth()) * 4 + Casts.centre(f).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if (best == null || s > score) { best = f; score = s; }
        }
        return best;
    }
    /** Up You Get: a hand under the arm, and they are on their feet beside you. */
    private static boolean upYouGet(ServerPlayer p) {
        LivingEntity f = friend(p);
        if (f == null) return false;
        pose(p, ArmPose.HEAVY_HAUL, 20);
        show(p, Piece.HEAVY_GRIP, Casts.centre(f), p.getEyePosition(), .9, f);
        Casts.start(later(p, 5, () -> {
            if (!f.isAlive()) return;
            Vec3 to = p.position().add(StyleHits.level(p).scale(1.3)).subtract(f.position());
            double far = to.length();
            if (f instanceof ServerPlayer other) {
                StyleMotion.cushion(other, 60);
                if (BodyService.isDowned(other)) BodyService.revive(other); else StyleOps.heal(f, 8);
                pose(other, ArmPose.HEAVY_RIDE, 12);
            } else StyleOps.heal(f, 8);
            StyleMotion.push(f, to.scale(Math.min(1, .19 + .02 * far)).multiply(1, 0, 1).add(0, .32 + far * .03, 0));
            show(p, Piece.HEAVY_LETGO, f.position(), f.position().add(to), .8, f, 2);
            sound(p, f.position(), cue(PowerCue.CAST), 1, 1.25F);
        }));
        return true;
    }

    static Casts.Cast later(ServerPlayer p, int ticks, Runnable then) {
        return new Casts.Cast(p, NewPowers.HEAVYWEIGHT) { @Override protected boolean tick() { if (age < ticks) return true; then.run(); return false; } };
    }

    // ---- The passives

    static boolean clapped(ServerPlayer p) {
        State s = state(p);
        long now = p.serverLevel().getGameTime();
        if (now - s.clapped < 100) return true;
        s.clapped = now;
        return false;
    }
    /** Whether they were running no more than a moment ago: what a caber needs. */
    static boolean ranJustNow(ServerPlayer p) { return p.serverLevel().getGameTime() - state(p).ran < 14; }

    /** Go With It: a jump, just as it leaves your hands or just after. */
    static void threw(ServerPlayer p, Throws.Flight f) { state(p).threw = f; }
    static void jumped(ServerPlayer p) { state(p).jumped = p.serverLevel().getGameTime(); }
    /**
     * Two ticks after the throw at the soonest. Every game that draws it has to hear that it left their shoulder before it hears
     * that they are on it: told both at once it still has the load riding them, refuses the loop, and is never told again.
     */
    private static void go(ServerPlayer p, State s) {
        Throws.Flight f = s.threw;
        if (f == null || f.age < 2) return;
        if (f.over() || f.age > 9) { s.threw = null; return; }
        if (p.serverLevel().getGameTime() - s.jumped > f.age + THROWS_BIG || Casts.running(p, Hurl.Whirl.class) != null) return;
        s.threw = null; s.jumped = -1000;
        int level = level(p);
        if (level < 6 && !p.isCreative()) return;
        if (f.h.kind == Load.Kind.SLAB && level >= 20) f.aboard(); else f.ride(p, GO_WITH_IT);
    }

    /** Take an End: what a friend carries counts for whoever has the other end of it. */
    static int shared(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null || s.p != p || s.helps == null ? 0 : Load.lifted(s.helps);
    }
    static boolean helped(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s != null && s.p == p && s.helper != null; }
    /** Load-Bearing: standing still under something. */
    static boolean bearing(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.p == p && s.still >= STILL && Load.lifted(p) > 0 && has(p, "load_bearing");
    }
    /** Somebody friendly near {@code body} who is holding it all up, and so {@code body} too. */
    static boolean borne(LivingEntity body) {
        for (State s : STATES.values()) if (s.p.level() == body.level() && s.p.distanceToSqr(body) < BEARING * BEARING && bearing(s.p) && (body == s.p || Allies.allied(s.p, body))) return true;
        return false;
    }

    /** Keep Coming: webs come away as they walk into them. */
    static void tear(ServerPlayer p) {
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(p.getBoundingBox().getMinPosition().subtract(.3, 0, .3)), BlockPos.containing(p.getBoundingBox().getMaxPosition().add(.3, .3, .3)))) {
            BlockState s = p.level().getBlockState(at);
            if (!s.is(Blocks.COBWEB) || com.jayptucker.heroesevolved.village.PlayerBuilt.is(p.level(), at) || Ground.copied(p.serverLevel(), at)) continue;
            BlockPos web = at.immutable();
            if (TemporaryBlocks.lift(p.serverLevel(), web, GROUND_BACK, p)) sound(p, Vec3.atCenterOf(web), SoundEvents.COBWEB_BREAK, 1, .8F);
        }
    }
    /** Heavy Step: everyone near misses theirs. */
    static void stepped(ServerPlayer p, int lifted) {
        if (lifted < 2) return;
        show(p, Piece.HEAVY_FOOTING, p.position(), p.position().add(StyleHits.level(p)), .55 + .05 * Math.min(8, lifted), null, Math.min(15, lifted));
        if (!has(p, "heavy_step")) return;
        for (LivingEntity t : foes(p, p.position(), 2.6)) {
            if (Casts.boss(t) || !t.onGround()) continue;
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 14, 3, false, false, true), p);
            if (t instanceof Mob mob) mob.getNavigation().stop();
            Casts.move(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.06).add(0, .16, 0));
        }
    }

    static void befriend(ServerPlayer p, IronGolem golem) {
        GOLEMS.removeIf(g -> g.body == golem);
        GOLEMS.add(new Golem(golem, p, p.serverLevel().getGameTime() + GOLEM));
        golem.setTarget(null);
        say(p, "heavyweight.heroesevolved.golem");
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (NewPowers.wields(p, NewPowers.HEAVYWEIGHT)) tick(p);
        GOLEMS.removeIf(g -> !g.body.isAlive() || g.body.level() != g.friend.level() || g.body.level().getGameTime() > g.until);
        for (Golem g : GOLEMS) if (g.body.tickCount % 10 == 0 && (g.body.getTarget() == null || !g.body.getTarget().isAlive() || g.body.getTarget() == g.friend)) {
            LivingEntity near = null;
            for (LivingEntity t : StyleHits.foes(g.friend, g.body.position(), 16)) if (t != g.body && (near == null || t.distanceToSqr(g.body) < near.distanceToSqr(g.body))) near = t;
            g.body.setTarget(near);
        }
    }
    static void tick(ServerPlayer p) {
        State s = state(p);
        Vec3 step = p.position().subtract(s.was);
        s.was = p.position();
        double went = step.horizontalDistance();
        s.still = went < .04 && p.onGround() ? s.still + 1 : 0;
        if (went > .2 && p.onGround()) s.ran = p.serverLevel().getGameTime();
        end(p, s);
        Handholds.tick(p);
        go(p, s);
    }
    /** Looks for a friend who has crouched to the other end of what they hold. */
    private static void end(ServerPlayer p, State s) {
        if (s.helper != null && (!s.helper.isAlive() || s.helper.isRemoved() || s.helper.level() != p.level() || s.helper.distanceTo(p) > END + 1.6 || Load.lifted(p) < 2 || !has(p, "take_an_end"))) unhand(s);
        if (s.helper != null || Load.lifted(p) < 2 || !has(p, "take_an_end")) return;
        ServerPlayer near = null;
        for (ServerPlayer f : p.serverLevel().getPlayers(f -> f != p && f.isAlive() && !f.isSpectator() && f.isCrouching() && f.distanceTo(p) < END && Allies.allied(p, f))) near = f;
        if (near == null) { s.crouched = 0; return; }
        if (++s.crouched < 10) return;
        s.crouched = 0;
        s.helper = near;
        state(near).helps = p;
        flag(p, HeavyweightService.END, true);
        say(near, "heavyweight.heroesevolved.end"); say(p, "heavyweight.heroesevolved.end_you");
        show(p, Piece.HEAVY_CATCH, near.position().add(0, 1.4, 0), p.position().add(0, 1.8, 0), 1, near, 2);
        sound(p, near.position(), cue(PowerCue.IMPACT), .7F, 1.2F);
    }
    private static void unhand(State s) {
        State other = STATES.get(s.helper.getUUID());
        if (other != null) other.helps = null;
        s.helper = null;
        flag(s.p, HeavyweightService.END, false);
    }
    /** Who has the other end, for the drawing and the tests. */
    static ServerPlayer helper(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s == null ? null : s.helper; }

    static void forget(ServerPlayer p) {
        State s = STATES.remove(p.getUUID());
        if (s == null) return;
        if (s.helper != null) unhand(s);
        if (s.helps != null) { State o = STATES.get(s.helps.getUUID()); if (o != null && o.helper == p) unhand(o); }
    }
    static void clear() { STATES.clear(); GOLEMS.clear(); }
}
