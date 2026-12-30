package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cryo.Still.Act;
import com.jayptucker.heroesevolved.cryo.Still.Kind;
import com.jayptucker.heroesevolved.mixin.CreeperSwellAccess;
import com.jayptucker.heroesevolved.network.StillPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * <b>Ice keeps the moment.</b> Whatever is caught stops halfway through what it was doing, and when the ice breaks it goes on doing it,
 * at the speed it had, the way it has been turned. This is the one place that catches ({@link #foe}, {@link #blow}, {@link #thing}),
 * turns, slides and breaks ({@link #crack}); the moves only choose. What is let go is a {@link Gone}, and hits whoever is in the way.
 *
 * <p>A foe is held by {@link CryoService#freezeSolid}, like anything frozen. A shot or a thing keeps its entity, whose ticks are
 * skipped on both sides ({@link StillEvents}). Nobody's body is ever kept but a mob's: a player loses the swing, a boss one blow at a time.
 */
public final class Stills {
    private static final List<Still> ALL = new ArrayList<>();
    private static final List<Gone> GONE = new ArrayList<>();
    /** When a creeper last hissed: the cold puts its fuse out long before it has stopped the creeper. */
    private static final Map<UUID, Long> HISSED = new HashMap<>();
    private static final Map<UUID, Long> BOSSES = new HashMap<>();
    private static final Map<UUID, Numb> NUMB = new HashMap<>();
    private static final class Numb { long until; int tugs; }
    private static int next;

    private Stills() {}

    static long now(Entity e) { return e.getServer().overworld().getGameTime(); }

    // ---- Asking

    public static List<Still> all() { return List.copyOf(ALL); }
    public static List<Still> of(ServerPlayer p) { return ALL.stream().filter(s -> s.owner == p).toList(); }
    public static Still holding(Entity e) { for (Still s : ALL) if (s.held == e) return s; return null; }
    /** Whether an entity's own ticks are skipped: a shot or a thing in the ice (a foe is {@link CryoService}'s). */
    public static boolean paused(Entity e) {
        if (ALL.isEmpty()) return false;
        Still s = holding(e);
        return s != null && s.kind != Kind.FOE;
    }
    /** How many of their limit are used. */
    public static int count(ServerPlayer p) { int n = 0; for (Still s : ALL) if (s.owner == p && counts(s)) n++; return n; }
    private static boolean counts(Still s) { return !s.spare && s.wall == null && s.kind != Kind.SPEED && s.kind != Kind.FALL; }

    /** The still they are looking at, theirs or (with {@code friends}) an ally's. */
    public static Still aimed(ServerPlayer p, double reach, boolean friends) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        Still best = null; double least = Double.MAX_VALUE;
        for (Still s : ALL) {
            if (s.level != p.level() || s.kind == Kind.FALL || s.owner != p && !(friends && Allies.allied(p, s.owner))) continue;
            Vec3 to = s.middle().subtract(eye);
            double along = Math.clamp(to.dot(aim), 0, reach), off = to.subtract(aim.scale(along)).length() - Math.max(s.width, s.height) * .5;
            if (to.length() > reach + 1 || off > .8 + along * .05) continue;
            double score = Math.max(0, off) * 4 + along * .1;
            if (score < least) { least = score; best = s; }
        }
        return best;
    }

    // ---- Catching

    /** Whether nothing else has hold of it: stopped time comes first, and nobody is caught twice. */
    private static boolean open(Entity e) { return e != null && e.isAlive() && SpaceTimeService.holder(e) == null && holding(e) == null; }

    /**
     * A foe has had all the cold it can take. A mob stops with what it was doing in it; a player's arm is caught and the rest of
     * them isn't; a boss shakes it off. Null if there was nothing to take hold of.
     */
    public static Still foe(ServerPlayer p, LivingEntity t) { return foe(p, t, false, 0); }
    static Still foe(ServerPlayer p, LivingEntity t, boolean spare, int ticks) {
        if (!open(t) || t == p) return null;
        if (t instanceof ServerPlayer other) { numb(other); return null; }
        if (Casts.boss(t)) { CryoMoves.say(p, "cryo.heroesevolved.boss_shrugs"); return null; }
        Act act = doing(t);
        LivingEntity prey = t instanceof Mob m ? m.getTarget() : null;
        Vec3 way = prey == null ? t.getLookAngle() : act == Act.SHOOT ? prey.getEyePosition().subtract(t.getEyePosition()) : prey.position().subtract(t.position());
        if (act != Act.SHOOT || way.lengthSqr() < 1e-4) way = CryoMoves.flat(way, t.getYRot());
        double stride = t.getAttribute(Attributes.MOVEMENT_SPEED) == null ? .2 : t.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        double pace = act == Act.RUN ? Math.clamp(Math.max(stride * 2.6, t.getDeltaMovement().horizontalDistance() * 1.5), .45, 1.4) : act == Act.SHOOT ? 1.8 : 0;
        float blow = act == Act.SHOOT ? 5 : t.getAttribute(Attributes.ATTACK_DAMAGE) == null ? 3 : (float) t.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int hold = ticks > 0 ? ticks : keeps(p, t.blockPosition(), CryoGeometry.FOE);
        if (!CryoService.freezeSolid(t, hold, p)) return null;
        Still s = new Still(++next, p, Kind.FOE, act, t, t, t.position(), way, pace, blow, t.getBbWidth() + .35F, t.getBbHeight() + .25F);
        s.spare = spare;
        keep(s, hold);
        if (act == Act.RUN && CryoMoves.has(p, CryoNodes.BLACK_ICE)) s.slide = s.way.scale(pace * .55);
        CryoMoves.sound(p, t.position(), SoundEvents.GLASS_PLACE, 1, act == Act.NONE ? 1.6F : .7F);
        return s;
    }

    /** What a mob is in the middle of. */
    static Act doing(LivingEntity t) {
        if (t instanceof Creeper c && (((CreeperSwellAccess) c).heroesEvolved$swell() > 0 || c.isIgnited() || now(t) - HISSED.getOrDefault(t.getUUID(), -1000L) < 100)) return Act.FUSE;
        if (!(t instanceof Mob m)) return t.getDeltaMovement().horizontalDistance() > .05 ? Act.RUN : Act.NONE;
        LivingEntity prey = m.getTarget();
        if (prey != null && m instanceof RangedAttackMob && !(m instanceof Creeper) && m.distanceTo(prey) > 3) return Act.SHOOT;
        return prey != null || m.getNavigation().isInProgress() || m.getDeltaMovement().horizontalDistance() > .06 ? Act.RUN : Act.NONE;
    }
    static void hissed(Creeper c) { HISSED.put(c.getUUID(), now(c)); }

    /** A blow on its way to {@code hit}, taken out of the air: it is theirs now, and whoever swung it has lost it. Null if it can't be. */
    static Still blow(ServerPlayer p, LivingEntity hit, LivingEntity swung, float amount) {
        if (Casts.boss(swung)) {
            if (now(p) - BOSSES.getOrDefault(swung.getUUID(), -1000L) < CryoGeometry.BOSS_REST) return null;
            BOSSES.put(swung.getUUID(), now(p));
        }
        Vec3 to = CryoMoves.flat(hit.position().subtract(swung.position()), swung.getYRot());
        double gap = Math.max(.6, Math.min(swung.getBbWidth() * .5 + .7, hit.distanceTo(swung) * .6));
        Still s = new Still(++next, p, Kind.BLOW, Act.SWING, null, swung, swung.position().add(to.scale(gap)).with(net.minecraft.core.Direction.Axis.Y, hit.getY()), to,
                CryoGeometry.SWING / CryoGeometry.SWINGING, amount, 1.1F, 1.9F);
        if (swung instanceof ServerPlayer other) numb(other);
        keep(s, keeps(p, hit.blockPosition(), CryoGeometry.THING));
        CryoMoves.sound(p, s.at, SoundEvents.GLASS_PLACE, 1, .9F);
        CryoMoves.sound(p, s.at, SoundEvents.PLAYER_HURT_FREEZE, .6F, 1.5F);
        return s;
    }

    /** A shot, a thrown thing, a falling block, lit TNT, a boat or a cart: whatever is moving and isn't alive. */
    static Still thing(ServerPlayer p, Entity e) {
        if (!open(e) || e instanceof LivingEntity || e instanceof FishingHook) return null;
        boolean shot = e instanceof Projectile;
        if (!shot && !(e instanceof ItemEntity || e instanceof FallingBlockEntity || e instanceof PrimedTnt || e instanceof VehicleEntity)) return null;
        Entity from = shot ? ((Projectile) e).getOwner() : null;
        if (from == p) return null;
        if (from instanceof LivingEntity boss && Casts.boss(boss)) {
            if (now(p) - BOSSES.getOrDefault(boss.getUUID(), -1000L) < CryoGeometry.BOSS_REST) return null;
            BOSSES.put(boss.getUUID(), now(p));
        }
        Vec3 v = e.getDeltaMovement();
        double pace = v.length();
        boolean fuse = e instanceof PrimedTnt;
        if (pace < .02 && !fuse && !(e instanceof VehicleEntity)) return null;
        float blow = e instanceof AbstractArrow a ? (float) Math.ceil(pace * a.getBaseDamage()) : e instanceof Fireball ? 6 : (float) (2 + pace * 5);
        Still s = new Still(++next, p, shot ? Kind.SHOT : Kind.THING, fuse ? Act.FUSE : pace < .02 ? Act.NONE : Act.FLY, e, from, e.position(), pace < .02 ? p.getLookAngle() : v, pace, blow,
                Math.max(.5F, e.getBbWidth() + .2F), Math.max(.5F, e.getBbHeight() + .2F));
        com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.take(e);
        e.setDeltaMovement(Vec3.ZERO);
        e.hurtMarked = true;
        e.clearFire();
        keep(s, keeps(p, e.blockPosition(), CryoGeometry.THING));
        if (CryoMoves.has(p, CryoNodes.BLACK_ICE) && !fuse) s.slide = s.way.scale(Math.min(.5, pace * .3));
        CryoMoves.sound(p, s.at, SoundEvents.GLASS_HIT, 1, 1.6F);
        return s;
    }

    /** A shove they didn't take, in a block by their foot, pointing back where it came from. */
    static Still stored(ServerPlayer p, float blow, Vec3 back) {
        Still s = new Still(++next, p, Kind.BLOW, Act.SWING, null, null, p.position().add(StyleHits.right(CryoMoves.forward(p)).scale(.9)), back, CryoGeometry.SWING / CryoGeometry.SWINGING, blow, .7F, .7F);
        keep(s, keeps(p, p.blockPosition(), CryoGeometry.THING));
        CryoMoves.sound(p, s.at, SoundEvents.GLASS_PLACE, 1, 1.1F);
        return s;
    }
    /** A blow with no ice round it, sent {@code reach} blocks. */
    static void loose(ServerPlayer p, Vec3 at, Vec3 way, float blow, double reach) {
        Still s = new Still(++next, p, Kind.BLOW, Act.SWING, null, null, at, way, .9, blow, 1, 1.6F);
        Gone g = new Gone(s, s.way, s.pace, s.blow + CryoMoves.level(p) * .25F);
        g.life = (int) Math.ceil(reach / s.pace);
        GONE.add(g);
        send(s, -1);
    }

    /** Their own speed, left standing: one at a time. Whoever touches it has it. */
    static Still speed(ServerPlayer p, Vec3 way, double pace) {
        for (Still s : of(p)) if (s.kind == Kind.SPEED) melt(s);
        Still s = new Still(++next, p, Kind.SPEED, Act.RUN, null, p, p.position().subtract(way.scale(1.1)), way, pace, 0, .9F, 1.5F);
        keep(s, CryoGeometry.SPEED);
        return s;
    }
    /** A running friend's speed, left where they were: whoever touches it runs as they do. */
    static Still runner(ServerPlayer p, ServerPlayer from) {
        Still s = speed(p, CryoMoves.forward(from), 1.8);
        put(s, from.position());
        CryoMoves.sound(p, s.at, SoundEvents.GLASS_PLACE, 1, 1.3F);
        send(s, left(s));
        return s;
    }
    /** A fall, left lying in the snow in their shape. */
    static Still angel(ServerPlayer p, float fell) {
        Still s = new Still(++next, p, Kind.FALL, Act.RUN, null, p, p.position(), new Vec3(0, 1, 0), Math.min(1.5, .4 + fell * .05), Math.min(CryoGeometry.CAP, fell - 3), 1.4F, .15F);
        keep(s, CryoGeometry.THING * 2);
        return s;
    }

    /** Cold places keep one for longer, and deserts and the Nether don't. */
    static int keeps(ServerPlayer p, BlockPos at, int ticks) {
        var biome = p.level().getBiome(at).value();
        double k = biome.coldEnoughToSnow(at) ? 1.5 : biome.getBaseTemperature() >= 2 || p.level().dimensionType().ultraWarm() ? .5 : 1;
        return (int) (ticks * k * (CryoMoves.has(p, CryoNodes.DEEP_FREEZE) ? 2 : 1));
    }

    private static void keep(Still s, int ticks) {
        s.until = now(s.owner) + ticks;
        ALL.add(s);
        // One more than they're allowed, and the oldest melts.
        if (counts(s) && !Bands.BANDS.surging(s.owner)) {
            int over = count(s.owner) - CryoGeometry.allowed(CryoMoves.level(s.owner));
            if (over > 0) for (Still old : of(s.owner)) if (old != s && counts(old) && over-- > 0) melt(old);
        } else if (Bands.BANDS.surging(s.owner)) s.spare = true;
        send(s, ticks);
    }

    /** Their arm is caught in the ice, and the rest of them isn't. */
    static void numb(ServerPlayer p) {
        Numb n = NUMB.computeIfAbsent(p.getUUID(), id -> new Numb());
        if (now(p) >= n.until) n.tugs = 0;
        n.until = now(p) + CryoGeometry.NUMB;
        CryoMoves.say(p, "cryo.heroesevolved.arm_caught");
    }
    public static boolean numbed(Player p) { Numb n = NUMB.isEmpty() ? null : NUMB.get(p.getUUID()); return n != null && p.getServer() != null && now(p) < n.until; }
    /** Jump or Attack: they pull at it. */
    static void tug(ServerPlayer p) {
        Numb n = NUMB.get(p.getUUID());
        if (n == null || ++n.tugs < CryoGeometry.TUGS) { p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GLASS_STEP, net.minecraft.sounds.SoundSource.PLAYERS, .6F, 1.2F); return; }
        NUMB.remove(p.getUUID());
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.GLASS_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, .8F, 1.4F);
    }

    // ---- Turning and sliding

    static void turn(Still s, Vec3 way) {
        if (way.lengthSqr() < 1e-6 || s.kind == Kind.FALL) return;
        // A body goes along the ground; a shot goes where it's pointed.
        s.way = s.kind == Kind.SHOT || s.kind == Kind.THING || s.act == Act.SHOOT ? way.normalize() : CryoMoves.flat(way, 0);
        s.turned = true;
        send(s, left(s));
    }
    static void shove(Still s, ServerPlayer by, Vec3 v) {
        s.slide = v;
        if (s.shoved != null && s.shoved != by) {
            s.volley = Math.min(5, s.volley + 1);
            if (s.volley >= 2) { CryoHidden.find(by, "face_off"); CryoHidden.find(s.shoved, "face_off"); }
            s.slide = v.scale(1 + .15 * s.volley);
        }
        s.shoved = by;
        CryoMoves.sound(by, s.at, SoundEvents.GLASS_STEP, 1.2F, .6F);
    }
    static void put(Still s, Vec3 at) {
        s.at = at;
        if (s.held instanceof LivingEntity t) CryoService.carry(t, at);
        else if (s.held != null) s.held.setPos(at);
    }
    /** Somebody else's to move for a while: a flyer has it by the top (Flight's High Dive). False once it's gone. */
    public static boolean carry(Still s, Vec3 at) {
        if (!ALL.contains(s)) return false;
        put(s, at);
        s.until = Math.max(s.until, now(s.owner) + 20);
        return true;
    }
    /** It came down from {@code fell} blocks up, and all of that is in it with the rest. */
    public static void dropped(Still s, double fell) {
        if (!ALL.contains(s)) return;
        s.blow = Math.min(CryoGeometry.CAP, s.blow + (float) Math.min(8, fell * .4));
        s.pace += Math.min(1.2, fell * .06);
        crack(s, 1);
    }

    static int left(Still s) { return (int) Math.max(1, s.until - now(s.owner)); }

    private static void slide(Still s) {
        Vec3 v = s.slide;
        boolean flat = s.kind != Kind.SHOT;
        Vec3 to;
        if (s.held != null) to = SpeedService.swept(s.held, v);
        else {
            Vec3 from = s.at.add(0, .3, 0);
            HitResult hit = s.level.clip(new ClipContext(from, from.add(v), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s.owner));
            to = hit.getType() == HitResult.Type.MISS ? s.at.add(v) : s.at;
        }
        double went = to.subtract(s.at).horizontalDistance();
        if (flat && !(s.held instanceof FallingBlockEntity)) {
            // The floor it slides on; over water it makes its own.
            BlockPos under = BlockPos.containing(to.x, to.y - .1, to.z);
            if (s.level.hasChunkAt(under) && s.level.getBlockState(under).is(Blocks.WATER)) {
                if (CryoBridge.lay(s.owner, under, (under.getY() + 1) * 2, 200)) CryoHidden.find(s.owner, "skipping_stone");
            } else if (s.level.getBlockState(under).getCollisionShape(s.level, under).isEmpty()) to = to.subtract(0, s.held != null ? to.y - SpeedService.sweptFrom(s.held, to, new Vec3(0, -.45, 0), q -> true, false).y : .45, 0);
        }
        put(s, to);
        for (Still other : ALL) if (other != s && other.level == s.level && other.box().inflate(.05).intersects(s.box())) { if (other.kind != Kind.SPEED && other.kind != Kind.FALL) went = 0; }
        for (LivingEntity t : s.level.getEntitiesOfClass(LivingEntity.class, s.box().inflate(.15), t -> t != s.held && t != s.owner && StyleHits.hostile(s.owner, t) && holding(t) == null)) {
            StyleHits.hurt(s.owner, t, 2 + s.volley);
            StyleHits.shove(t, v.normalize().scale(.5).add(0, .2, 0));
            went = 0;
        }
        s.slide = went < v.horizontalDistance() * .5 || v.length() < .06 ? Vec3.ZERO : v.scale(.965);
        send(s, left(s));
    }

    // ---- Breaking

    /** Taps the ice in the right place: {@link CryoGeometry#CRACK} ticks later it goes. */
    static void crack(Still s, double harder) {
        if (s.cracks >= 0) return;
        s.cracks = now(s.owner) + CryoGeometry.CRACK;
        s.harder *= harder;
        CryoMoves.sound(s.owner, s.at, SoundEvents.GLASS_HIT, .9F, 1.8F);
    }

    /** It goes on doing what it was doing. */
    static void burst(Still s) {
        if (!ALL.remove(s)) return;
        ServerPlayer p = s.owner;
        long now = now(p);
        free(s);
        send(s, -1);
        CryoMoves.sound(p, s.at, SoundEvents.GLASS_BREAK, 1.1F, s.clear() ? 1.5F : .8F);
        if (s.kind == Kind.FALL || s.kind == Kind.SPEED) return;
        double k = s.harder * (1 + .2 * s.volley);
        if (s.until - now <= CryoGeometry.LAST_MOMENT && s.wall == null && !s.clear()) { CryoHidden.find(p, "encore"); k *= 1.5; }
        Still last = cradle(s);
        if (last != null) { last.blow = Math.min(CryoGeometry.CAP, last.blow + s.blow * .5F); CryoHidden.find(p, "newtons_cradle"); go(last, k, last.way); }
        else go(s, k, s.way);
        CryoNodes.broke(s);
    }

    /** Three or more standing in a line, touching: it goes in at one end and out of the other. The ones between only crack. */
    private static Still cradle(Still first) {
        List<Still> line = new ArrayList<>();
        Still end = first;
        boolean more = true;
        while (more && line.size() < 8) {
            more = false;
            for (Still s : List.copyOf(ALL)) {
                if (s.owner != first.owner || line.contains(s) || s.kind == Kind.SPEED || s.kind == Kind.FALL) continue;
                Vec3 to = s.middle().subtract(end.middle());
                if (to.length() > (s.width + end.width) * .5 + .7 || to.normalize().dot(first.way) < .8) continue;
                line.add(s); end = s; more = true;
                break;
            }
        }
        if (line.size() < 2) return null;
        for (Still s : line) { ALL.remove(s); free(s); send(s, -1); }
        end.way = first.way;
        return end;
    }

    private static void go(Still s, double k, Vec3 way) {
        ServerPlayer p = s.owner;
        float hurt = (float) (s.blow * k) + CryoMoves.level(p) * .5F;
        switch (s.act) {
            case NONE -> { if (s.foe() != null) CryoMoves.hurt(p, s.foe(), CryoGeometry.CLEAR); return; }
            case FUSE -> {
                if (s.held instanceof Creeper c && c.isAlive()) {
                    var fuse = (CreeperSwellAccess) c;
                    fuse.heroesEvolved$setSwell(fuse.heroesEvolved$maxSwell() - 1);
                    c.ignite();
                } else if (s.held instanceof PrimedTnt tnt) { tnt.setFuse(Math.min(tnt.getFuse(), 12)); fly(s, tnt, way.scale(Math.max(.5, s.pace)), k); }
                return;
            }
            case SHOOT -> {
                Arrow arrow = new Arrow(s.level, p, new ItemStack(Items.ARROW), null);
                Vec3 eye = s.held.getEyePosition().add(way.scale(s.width * .5 + .3));
                arrow.setPos(eye.x, eye.y - .1, eye.z);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                arrow.setBaseDamage(hurt / s.pace);
                arrow.shoot(way.x, way.y, way.z, (float) s.pace, 0);
                s.level.addFreshEntity(arrow);
                CryoMoves.sound(p, eye, SoundEvents.ARROW_SHOOT, 1, .9F);
            }
            case FLY -> {
                if (s.held == null || !s.held.isAlive()) return;
                // Straight back at whoever shot it.
                if (s.kind == Kind.SHOT && s.turned && s.source != null && s.source.isAlive() && s.source.getBoundingBox().getCenter().subtract(s.at).normalize().dot(way) > .94) { CryoHidden.find(p, "return_to_sender"); k *= 2; hurt = (float) (s.blow * k) + CryoMoves.level(p) * .5F; }
                double pace = s.pace;
                if (s.held instanceof VehicleEntity && s.held.hasPassenger(p)) { CryoHidden.find(p, "cold_start"); pace *= 2; }
                if (s.held instanceof AbstractArrow a) a.setBaseDamage(hurt / Math.max(.3, pace));
                if (s.held instanceof Projectile shot) shot.setOwner(p);
                fly(s, s.held, way.scale(pace), k);
                if (!(s.held instanceof AbstractArrow)) GONE.add(new Gone(s, way, pace, hurt));
            }
            case RUN, SWING -> GONE.add(new Gone(s, way, s.pace, hurt));
        }
        if (CryoMoves.has(p, CryoNodes.DOUBLE_TAKE) && s.act != Act.FLY && s.act != Act.FUSE) CryoMoves.after(p, 14, () -> {
            if (s.act == Act.SHOOT && s.held != null && s.held.isAlive()) {
                Arrow arrow = new Arrow(s.level, p, new ItemStack(Items.ARROW), null);
                Vec3 eye = s.held.getEyePosition().add(way.scale(s.width * .5 + .3));
                arrow.setPos(eye.x, eye.y - .1, eye.z);
                arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                arrow.setBaseDamage((s.blow * .5 + CryoMoves.level(p) * .25) / s.pace);
                arrow.shoot(way.x, way.y, way.z, (float) s.pace, 0);
                s.level.addFreshEntity(arrow);
            } else if (s.kind == Kind.BLOW || s.held != null && s.held.isAlive()) GONE.add(new Gone(s, way, s.pace, (float) (s.blow * .5 + CryoMoves.level(p) * .25)));
        });
    }
    private static void fly(Still s, Entity e, Vec3 v, double k) { e.setDeltaMovement(v); e.hurtMarked = true; e.hasImpulse = true; }

    /** The ice is gone from round it; what it does next is up to whoever let it go. */
    private static void free(Still s) {
        if (s.held instanceof LivingEntity t) CryoService.releaseEntity(t);
        else if (s.held != null) com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.back(s.held);
    }

    /** The motion melts out with the ice, and nothing happens. */
    static void melt(Still s) {
        if (!ALL.remove(s)) return;
        free(s);
        if (s.held instanceof PrimedTnt tnt) CryoService.douse(tnt);
        else if (s.held instanceof Projectile shot) {
            if (shot instanceof AbstractArrow a) { a.setBaseDamage(0); a.setDeltaMovement(0, -.05, 0); a.hurtMarked = true; } else shot.discard();
        }
        send(s, 0);
    }

    // ---- What has been let go

    /** It is on its way: a body running, or a swing with nobody on the end of it. Whoever it meets has it, once. */
    private static final class Gone {
        final Still from; final Vec3 way; final double pace; final float hurt; final Set<UUID> struck = new HashSet<>();
        Vec3 at; int age, life = CryoGeometry.SWINGING;
        Gone(Still from, Vec3 way, double pace, float hurt) { this.from = from; this.way = way; this.pace = pace; this.hurt = hurt; at = from.at; if (from.held != null) struck.add(from.held.getUUID());
            // Whoever swung it stands right behind it: only a blow turned on them is for them.
            else if (from.source != null && from.source.position().subtract(from.at).multiply(1, 0, 1).normalize().dot(way) < .4) struck.add(from.source.getUUID()); }

        boolean tick() {
            age++;
            ServerPlayer p = from.owner;
            AABB swept;
            Entity body = from.kind == Kind.BLOW ? null : from.held;
            if (body == null) {
                if (age > life) return false;
                Vec3 was = at;
                at = CryoNodes.bend(p, from, at.add(way.scale(pace)), was);
                swept = new AABB(was, at).inflate(CryoGeometry.SWING_WIDTH * .5, 0, CryoGeometry.SWING_WIDTH * .5).expandTowards(0, 1.9, 0);
            } else {
                if (!body.isAlive() || body.level() != from.level || age > CryoGeometry.RUNS || holding(body) != null) return false;
                swept = body.getBoundingBox().expandTowards(body.getDeltaMovement()).inflate(.3, .1, .3);
                if (from.kind == Kind.FOE) {
                    if (age > 2 && body.horizontalCollision) { CryoMoves.hurt(p, (LivingEntity) body, hurt * .5F); StyleHits.sound(p, body.position(), SoundEvents.PLAYER_ATTACK_CRIT, .9F, .6F); return false; }
                    Vec3 along = CryoNodes.steer(p, way);
                    body.setDeltaMovement(along.x * pace, Math.min(0, body.getDeltaMovement().y), along.z * pace);
                    body.hurtMarked = true;
                } else if (body.getDeltaMovement().length() < .1) return false;
                at = body.position();
            }
            for (LivingEntity t : from.level.getEntitiesOfClass(LivingEntity.class, swept, t -> t != p && t != body && t.isAlive() && !struck.contains(t.getUUID()) && meant(p, t))) {
                Still in = holding(t);
                struck.add(t.getUUID());
                if (in != null) { if (in.owner == p && CryoMoves.has(p, CryoNodes.RICOCHET)) crack(in, 1); continue; }
                CryoMoves.hurt(p, t, hurt);
                StyleHits.shove(t, way.scale(.35 + pace * .4).add(0, .25, 0));
                CryoNodes.struck(p, from, t);
                if (body != null && from.kind != Kind.FOE) return false;
            }
            if (CryoMoves.has(p, CryoNodes.RICOCHET)) for (Still s : of(p)) if (s != from && s.cracks < 0 && s.kind != Kind.SPEED && s.kind != Kind.FALL && s.box().intersects(swept)) crack(s, 1);
            return true;
        }
    }
    /** A foe of theirs; or a friend who is a player, if players can be hurt here and it was pointed at them. */
    private static boolean meant(ServerPlayer p, LivingEntity t) {
        return StyleHits.hostile(p, t) || t instanceof Player other && !other.isSpectator() && p.getServer().isPvpAllowed() && p.canHarmPlayer(other) && !Allies.allied(p, t);
    }

    // ---- The world ticking

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        GONE.removeIf(g -> !g.tick());
        for (Still s : List.copyOf(ALL)) {
            if (!ALL.contains(s)) continue;
            LivingEntity t = s.foe();
            if (s.owner.isRemoved() && !s.owner.isAlive() || s.owner.level() != s.level || s.held != null && (!s.held.isAlive() || s.held.isRemoved()) || t != null && !CryoService.isFrozen(t)) { melt(s); continue; }
            if (s.cracks >= 0) { if (now >= s.cracks) burst(s); continue; }
            if (now >= s.until) { if (s.wall == null) melt(s); else s.until = now + 20; if (!ALL.contains(s)) continue; }
            if (s.held != null && t == null) { s.held.setDeltaMovement(Vec3.ZERO); if (s.held.position().distanceToSqr(s.at) > 1e-4) s.held.setPos(s.at); }
            if (s.wall != null && t != null) CryoService.freezeSolid(t, 40, s.owner);
            if (s.slide != Vec3.ZERO) slide(s);
            else if (t != null && now % 5 == 0) downhill(s);
            if (s.kind == Kind.SPEED || s.kind == Kind.FALL) CryoMoves.touched(s);
            else if (now % 10 == 0 && meltedBy(s)) { melt(s); continue; }
            if (now % 40 == 0) send(s, left(s));
        }
        if (now % 200 == 0) { HISSED.values().removeIf(at -> now - at > 200); BOSSES.values().removeIf(at -> now - at > 200); NUMB.values().removeIf(n -> now >= n.until); }
    }
    /** On a slope it goes down by itself. */
    private static void downhill(Still s) {
        BlockPos on = BlockPos.containing(s.at.x, s.at.y - .1, s.at.z);
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos next = on.relative(d);
            if (!s.level.getBlockState(next).getCollisionShape(s.level, next).isEmpty() || !s.level.getBlockState(next.above()).getCollisionShape(s.level, next.above()).isEmpty()) continue;
            if (s.level.getBlockState(next.below()).getCollisionShape(s.level, next.below()).isEmpty()) continue;
            s.slide = Vec3.atLowerCornerOf(d.getNormal()).scale(.22);
            return;
        }
    }
    private static boolean meltedBy(Still s) {
        return s.level.getBlockStatesIfLoaded(s.box().deflate(.05)).anyMatch(b -> b.is(net.minecraft.tags.BlockTags.FIRE) || b.is(Blocks.LAVA));
    }

    private static void send(Still s, int left) {
        var payload = new StillPayload(s.id, s.owner.getId(), s.kind.ordinal() | s.act.ordinal() << 3, s.held == null ? -1 : s.held.getId(), s.at, s.way, (float) s.pace, s.width, s.height, Math.clamp(left, -1, 32000));
        PacketDistributor.sendToPlayersNear(s.level, null, s.at.x, s.at.y, s.at.z, 72, payload);
    }

    static void forget(ServerPlayer p) { for (Still s : of(p)) melt(s); GONE.removeIf(g -> g.from.owner == p); NUMB.remove(p.getUUID()); }
    static void clear() { for (Still s : all()) melt(s); GONE.clear(); HISSED.clear(); BOSSES.clear(); NUMB.clear(); }
}
