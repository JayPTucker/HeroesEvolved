package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PanePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The panes an Invisibility has left: three, then four, then six. Each one standing in the world is one that isn't round them any more.
 * What they've stopped fills the ring, and with it full nothing can be found for eight seconds: Nobody Here. This is also the one place
 * that asks what meets a pane and what that does to it ({@link Found}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Panes extends Reserve {
    public static final Panes PANES = new Panes();
    /** Nobody Here: how long it's free, the longest it lasts, and how long everybody sees them after, and a second more for each over. */
    public static final int NOBODY = 160, NOBODY_MOST = 320, SHINES = 80;
    /** What has to be stopped to fill it. */
    private static final double FILLS = 70;
    /** What of theirs' been stopped lately is kept this long to be handed back, and the most that is. */
    public static final int KEEPS = 200, HANDS_BACK = 20;
    /** Flags for the art and the HUD: faded, shining, somebody's found all of them. The rest is how much of them has been found, in fifteenths. */
    public static final int FADED = 0, SHINING = 1, STILL = 2, SHARE = 4;

    static final class Body {
        final Pool pool;
        /** The last of what their panes took, to be handed back. */
        double taken; long takenAt = -1000, shineUntil = -1000;
        Body(Pool pool) { this.pool = pool; }
    }
    private final Map<UUID, Body> bodies = new HashMap<>();
    private static final List<Pane> ALL = new CopyOnWriteArrayList<>();
    private Panes() { super(ModAbilities.INVISIBILITY_ID); }

    // ---- How many
    @Override public double capacity(ServerPlayer p) { int l = ForceMoves.level(p); return l >= 20 ? 6 : l >= 10 ? 4 : 3; }
    @Override protected double income(ServerPlayer p, Pool pool) {
        pool.amount = Math.max(0, capacity(p) - out(p));
        return 0;
    }
    @Override protected int flags(ServerPlayer p) {
        int f = 0;
        if (InvisibilityService.isFaded(p)) f |= 1 << FADED;
        if (shining(p)) f |= 1 << SHINING;
        return f | (int) Math.ceil(InvisibilityService.found(p) * 15) << SHARE;
    }
    Body body(ServerPlayer p) {
        Pool pool = pool(p);
        Body b = bodies.get(p.getUUID());
        if (b == null || b.pool != pool) bodies.put(p.getUUID(), b = new Body(pool));
        return b;
    }
    /** How many of theirs are out: a ring of them is one, and so are the bubbles of one press. */
    public static int out(ServerPlayer p) { return groups(p).size() + ForceFieldService.bubbles(p); }
    private static Set<Integer> groups(ServerPlayer p) {
        Set<Integer> out = new HashSet<>();
        for (Pane q : ALL) if (q.owner == p && q.kind.counts()) out.add(q.ring >= 0 ? -1 - q.ring : q.id);
        return out;
    }

    public static List<Pane> standing() { return ALL; }
    public static List<Pane> theirs(ServerPlayer p) { return ALL.stream().filter(q -> q.owner == p).toList(); }
    public static List<Pane> theirs(ServerPlayer p, Pane.Kind kind) { return ALL.stream().filter(q -> q.owner == p && q.kind == kind).toList(); }

    /** Puts one up. The oldest goes when there's one too many. */
    static Pane put(Pane pane) {
        ServerPlayer p = pane.owner;
        if (shining(p)) pane.found.all(now(p));
        ALL.add(pane);
        room(p);
        tell(pane, true);
        PANES.sync(p, false);
        return pane;
    }
    static void room(ServerPlayer p) {
        while (out(p) > PANES.capacity(p)) {
            Pane old = ALL.stream().filter(q -> q.owner == p && q.kind.counts() && q.kind != Pane.Kind.LENS).min(Comparator.comparingLong(q -> q.began)).orElse(null);
            if (old == null || groups(p).size() <= 1) { if (!ForceFieldService.popOldest(p)) return; continue; }
            if (old.ring >= 0) for (Pane q : theirs(p)) { if (q.ring == old.ring) end(q, 0); } else end(old, 0);
        }
    }
    /** It's gone: forgotten, broken or gone off ({@link PanePayload}). */
    static void end(Pane pane, int how) {
        if (pane.gone) return;
        pane.gone = true;
        ALL.remove(pane);
        if (pane.kind == Pane.Kind.BRIDGE) ForceHidden.goes(pane);
        pane.dissolve();
        for (ServerPlayer v : pane.level.players()) if (v.position().distanceToSqr(pane.at()) < 128 * 128) send(v, PanePayload.gone(pane.id, how));
        PANES.sync(pane.owner, false);
    }
    private static void send(ServerPlayer to, PanePayload what) {
        if (to.connection == null) return;
        try { PacketDistributor.sendToPlayer(to, what); } catch (RuntimeException ignored) { /* A game test's fake player hears nothing. */ }
    }
    private static void tell(Pane pane, boolean now) {
        long time = now(pane.owner);
        Found f = pane.found;
        boolean nobody = PANES.surging(pane.owner), cracked = f.cracked(time);
        int key = ((int) (f.share(time) * 60) * 9 + f.patches(time).size()) * 4 + (nobody ? 1 : 0) + (cracked ? 2 : 0);
        if (!now && (key == pane.told || time - pane.toldAt < 2) && time - pane.toldAt < 20) return;
        pane.told = key; pane.toldAt = time;
        int wire = (nobody ? PanePayload.NOBODY : 0) | (cracked ? PanePayload.CRACKED : 0);
        for (ServerPlayer v : pane.level.players()) if (v.position().distanceToSqr(pane.at()) < 96 * 96)
            send(v, new PanePayload(pane.id, wire | (ForceFieldService.friend(pane.owner, v) ? PanePayload.OURS : 0) | (pane.kind.upright() && ForceFieldService.foe(pane.owner, v) ? PanePayload.FOE : 0),
                    pane.owner.getId(), pane.kind.ordinal(), pane.at, pane.normal, pane.end == null ? pane.at : pane.end, (float) pane.width, (float) pane.height, pane.age(), (float) f.share(time), f.patches(time)));
    }

    // ---- What happens to one
    public static boolean shining(ServerPlayer p) { return PANES.authorized(p) && now(p) < PANES.body(p).shineUntil; }
    /** Whether nothing of {@code p}'s can be found just now. */
    public static boolean nobody(ServerPlayer p) { return PANES.surging(p); }
    /** What their panes have taken lately, taken out of them. */
    static double handBack(ServerPlayer p) {
        Body b = PANES.body(p);
        double out = now(p) - b.takenAt > KEEPS ? 0 : Math.min(HANDS_BACK, b.taken);
        b.taken = 0;
        return out;
    }

    /** A blow on something of {@code owner}'s, across and up from its middle. What's returned gets through. */
    static float blow(ServerPlayer owner, Found f, double hit, float across, float up) {
        Body b = PANES.body(owner);
        if (now(owner) - b.takenAt > KEEPS) b.taken = 0;
        b.taken = Math.min(HANDS_BACK, b.taken + hit); b.takenAt = now(owner);
        if (nobody(owner)) return 0;
        PANES.glow(owner, Math.min(hit, f.most) / FILLS);
        // What Was That?: the first one doesn't show at all.
        if (f.clear(now(owner)) && !f.shrugged && ForceMoves.has(owner, InvisibilitySkills.WHAT_WAS_THAT)) { f.shrugged = true; return (float) Math.max(0, hit - f.most); }
        return f.blow(hit, across, up, now(owner));
    }
    /** Something has found a bit of it. */
    static void find(ServerPlayer owner, Found f, double by, float across, float up) { if (!nobody(owner)) f.find(by, across, up, now(owner)); }

    /** A blow on a pane: it shows where, or it breaks. */
    static float strike(Pane pane, double hit, Vec3 where, Entity by) {
        ServerPlayer p = pane.owner;
        float[] uv = pane.nearest(where);
        Vec3 at = pane.point(uv[0], uv[1]);
        List<Pane> one = ForceMoves.has(p, InvisibilitySkills.HOUSE_OF_GLASS) ? touching(pane) : List.of(pane);
        float through;
        if (one.size() > 1 && !one.stream().allMatch(q -> q.found.cracked(now(p)))) {
            // Panes that touch are one pane: it's spread over all of them.
            through = (float) Math.max(0, hit - pane.found.most);
            for (Pane q : one) {
                float[] on = q.nearest(at);
                Found f = q.found;
                if (f.cracked(now(p))) continue;
                if (q == pane) blow(p, f, hit / one.size(), on[0], on[1]); else find(p, f, hit / one.size(), on[0], on[1]);
            }
        } else through = blow(p, pane.found, hit, uv[0], uv[1]);
        if (pane.found.broken()) shatter(pane);
        else {
            ForceMoves.sound(p, at, SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.35F);
            if (pane.found.cracked(now(p))) ForceMoves.sound(p, at, SoundEvents.GLASS_HIT, 1.2F, .7F);
            if (pane.kind == Pane.Kind.LENS) ForceMoves.pose(p, ArmPose.FORCE_GIVE, 8);
            tell(pane, true);
        }
        return through;
    }
    static void shatter(Pane pane) {
        Vec3 at = pane.at();
        end(pane, PanePayload.BROKEN);
        ForceMoves.sound(pane.owner, at, SoundEvents.GLASS_BREAK, 1.1F, 1.2F);
        if (pane.kind == Pane.Kind.LENS) { ForceMoves.pose(pane.owner, ArmPose.FORCE_KNOCKED, 12); CameraShakePayload.sendAround(pane.level, at, 8, .3F, 5); }
    }
    private static List<Pane> touching(Pane pane) {
        List<Pane> out = new ArrayList<>(List.of(pane));
        for (int i = 0; i < out.size(); i++) for (Pane q : ALL)
            if (q.owner == pane.owner && q.level == pane.level && !out.contains(q) && q.at().distanceTo(out.get(i).at()) <= (q.width + out.get(i).width) / 2 + .7) out.add(q);
        return out;
    }

    /** The first pane of anybody's between {@code a} and {@code b} that keeps {@code who} out, or null. */
    static Pane between(ServerLevel level, Vec3 a, Vec3 b, Entity who) {
        Pane first = null;
        double k = 2;
        for (Pane q : ALL) {
            if (q.level != level || who instanceof LivingEntity l && !ForceFieldService.foe(q.owner, l)) continue;
            Vec3 m = q.kind == Pane.Kind.BRIDGE || q.kind == Pane.Kind.STEP ? null : q.meets(a, b);
            if (m != null && m.z < k) { k = m.z; first = q; }
        }
        return first;
    }
    /** Out of nowhere: half as hard again, for something nobody had found. Asked before the blow lands. */
    static double nowhere(ServerPlayer p, boolean clear) {
        if (!clear) return 1;
        PANES.glow(p, .08);
        return 1.5;
    }

    // ---- What meets them
    /** A shot is stopped before it goes, however fast it is. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void flies(EntityTickEvent.Pre event) {
        if (ALL.isEmpty() || !(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level)) return;
        Vec3 at = shot.position(), way = shot.getDeltaMovement(), to = at.add(way);
        if (way.lengthSqr() < .01 || shot instanceof com.jayptucker.heroesevolved.mixin.ArrowAccess arrow && arrow.heroes$inGround()) return;
        Entity by = shot.getOwner();
        Pane pane = between(level, at, to.add(way.normalize().scale(.3)), by);
        if (pane == null || by == pane.owner || by instanceof LivingEntity l && ForceFieldService.friend(pane.owner, l)) return;
        Vec3 m = pane.meets(at, to.add(way.normalize().scale(.3)));
        if (m == null) return;
        Vec3 hit = at.lerp(to, Math.min(1, m.z));
        if (level.clip(new ClipContext(at, hit, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot)).getType() != HitResult.Type.MISS) return;
        if (ProjectileUtil.getEntityHitResult(level, shot, at, hit, shot.getBoundingBox().expandTowards(hit.subtract(at)).inflate(.3), e -> e != by && e.isPickable() && !e.isSpectator()) != null) return;
        float through = strike(pane, ForceFieldService.shotWear(shot), hit, by);
        if (through > 0) return;
        event.setCanceled(true);
        stopped(pane.owner, shot, hit, way, pane.normal());
    }
    /** It stops dead in the air and drops; Rebound sends it home. */
    static void stopped(ServerPlayer owner, Projectile shot, Vec3 hit, Vec3 way, Vec3 face) {
        Vec3 off = way.normalize();
        if (ForceMoves.has(owner, InvisibilitySkills.REBOUND)) {
            Entity shooter = shot.getOwner();
            Vec3 back = shooter != null && shooter.isAlive() && shooter.level() == shot.level() ? shooter.getEyePosition().subtract(hit).normalize() : way.subtract(face.scale(2 * way.dot(face))).normalize();
            shot.setPos(hit.subtract(off.scale(.4)));
            shot.setDeltaMovement(back.scale(Math.max(.9, way.length())));
            shot.setOwner(owner);
        } else if (shot instanceof AbstractArrow) {
            shot.setPos(hit.subtract(off.scale(.55)));
            shot.setDeltaMovement(off.scale(-.06));
        } else { shot.discard(); return; }
        shot.hurtMarked = true;
    }
    /** What lands on a bridge has found it. */
    @SubscribeEvent public static void lands(ProjectileImpactEvent event) {
        if (ALL.isEmpty() || !(event.getRayTraceResult() instanceof BlockHitResult hit) || event.getEntity().level().isClientSide) return;
        Pane pane = holding((ServerLevel) event.getEntity().level(), hit.getBlockPos());
        if (pane != null && !(event.getProjectile().getOwner() instanceof LivingEntity l && ForceFieldService.friend(pane.owner, l))) strike(pane, ForceFieldService.shotWear(event.getProjectile()), hit.getLocation(), null);
    }
    @SubscribeEvent public static void hits(PlayerInteractEvent.LeftClickBlock event) {
        if (ALL.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) return;
        Pane pane = holding(p.serverLevel(), event.getPos());
        if (pane != null && ForceFieldService.foe(pane.owner, p)) strike(pane, p.getAttributeValue(Attributes.ATTACK_DAMAGE), Vec3.atCenterOf(event.getPos()), p);
    }
    private static Pane holding(ServerLevel level, BlockPos at) {
        for (Pane q : ALL) if (q.level == level && q.cells.contains(at)) return q;
        return null;
    }

    /** Whatever's between them takes it. Returns true if nothing's left of the blow. */
    static boolean takes(LivingIncomingDamageEvent event) {
        if (ALL.isEmpty() || !(event.getEntity().level() instanceof ServerLevel level)) return false;
        LivingEntity victim = event.getEntity();
        var harm = event.getSource();
        Entity by = harm.getEntity();
        Vec3 from = harm.getDirectEntity() instanceof LivingEntity l ? l.getEyePosition() : harm.getSourcePosition();
        if (from == null || event.getAmount() <= 0) return false;
        boolean blast = harm.is(DamageTypeTags.IS_EXPLOSION);
        Vec3 body = victim.getBoundingBox().getCenter();
        for (Pane q : ALL) {
            if (q.level != level || q.kind == Pane.Kind.FLOOR || !(victim == q.owner || ForceFieldService.friend(q.owner, victim))) continue;
            if (!blast && (by == q.owner || by instanceof LivingEntity l && ForceFieldService.friend(q.owner, l))) continue;
            boolean held = (q.kind == Pane.Kind.LENS || q.kind == Pane.Kind.RUN) && victim == q.owner;
            Vec3 m = held ? ForceGeometry.shieldFaces(victim.getEyePosition(), q.normal(), from) ? from : null : q.meets(from, body);
            if (m == null) continue;
            float through = strike(q, event.getAmount(), held ? from : from.lerp(body, m.z), by);
            if (through > 0) { event.setAmount(through); return false; }
            event.setCanceled(true);
            return true;
        }
        return false;
    }
    /** Whether a pane of theirs stands between them and a blast, so it doesn't throw them either. */
    static boolean behind(LivingEntity victim, Vec3 blast) {
        for (Pane q : ALL) if (q.level == victim.level() && (victim == q.owner || ForceFieldService.friend(q.owner, victim))
                && (q.kind == Pane.Kind.LENS && victim == q.owner ? ForceGeometry.shieldFaces(victim.getEyePosition(), q.normal(), blast) : q.meets(blast, victim.getBoundingBox().getCenter()) != null)) return true;
        return false;
    }

    // ---- The weather
    /** Whether rain, snow or water is on {@code at}. */
    static boolean wet(ServerLevel level, Vec3 at) {
        BlockPos b = BlockPos.containing(at);
        if (level.getFluidState(b).is(FluidTags.WATER)) return true;
        if (!level.isRaining() || !level.canSeeSky(b) || level.getBiome(b).value().getPrecipitationAt(b) == Biome.Precipitation.NONE) return false;
        for (Pane q : ALL) if (q.kind == Pane.Kind.UMBRELLA && q.level == level && at.y <= q.at().y + .1 && at.subtract(q.at()).horizontalDistance() < q.width / 2 + .4) return false;
        return true;
    }

    // ---- Every tick
    @Override public void tick(MinecraftServer server) {
        super.tick(server);
        for (Pane q : List.copyOf(ALL)) if (!q.gone) each(q);
    }
    private void each(Pane q) {
        ServerPlayer p = q.owner;
        long time = now(p);
        if (p.isRemoved() || !p.isAlive() || p.level() != q.level || !ForceMoves.mine(p)) { end(q, 0); return; }
        if (time >= q.until) { end(q, 0); return; }
        if (time % 10 == q.id % 10 && q.kind != Pane.Kind.UMBRELLA && !ForceMoves.has(p, InvisibilitySkills.DRY) && wet(q.level, q.at().add(0, q.kind.flat() ? .3 : q.height / 2, 0)))
            find(p, q.found, 1, (float) ((p.getRandom().nextDouble() - .5) * q.width * .8), (float) ((p.getRandom().nextDouble() - .5) * q.height * .8));
        if (q.kind.upright()) noses(q, time);
        tell(q, false);
    }
    /** Whoever walks into one. */
    private void noses(Pane q, long time) {
        ServerPlayer p = q.owner;
        Vec3 at = q.at(), n = q.normal();
        AABB round = new AABB(at, at).inflate(q.width / 2 + 1, q.height / 2, q.width / 2 + 1);
        for (LivingEntity t : q.level.getEntitiesOfClass(LivingEntity.class, round, t -> t != p && t.isAlive() && ForceFieldService.foe(p, t))) {
            if (t instanceof ServerPlayer foe && foe.swinging && foe.swingTime == 1) {
                Vec3 m = q.meets(foe.getEyePosition(), foe.getEyePosition().add(foe.getLookAngle().scale(3.2)));
                if (m != null) { strike(q, foe.getAttributeValue(Attributes.ATTACK_DAMAGE), q.point((float) m.x, (float) m.y), foe); if (q.gone) return; continue; }
            }
            Vec3 mid = t.getBoundingBox().getCenter(), d = mid.subtract(at);
            double off = Math.abs(d.dot(n)), side = Math.abs(d.dot(ForceGeometry.frame(n)[0]));
            if (off > t.getBbWidth() / 2 + .42 || side > q.width / 2 + t.getBbWidth() / 2) continue;
            boolean first = q.met.add(t.getUUID()), clear = q.found.clear(time);
            if (first) meet(q, t, clear, n.scale(Math.signum(d.dot(n) + 1e-9)));
            if (q.gone) return;
            // Then they know there's something, and they hit it.
            if (t instanceof Mob mob && time - q.bumped >= 20 && (!first || q.kind == Pane.Kind.RUN)) {
                q.bumped = time;
                mob.swing(InteractionHand.MAIN_HAND);
                double hard = mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? mob.getAttributeValue(Attributes.ATTACK_DAMAGE) : 2;
                strike(q, Math.clamp(hard, 2, 20), mid, mob);
                if (q.gone) return;
            } else if (first) { q.bumped = time; Vec3 nose = t.getEyePosition(); float[] uv = q.nearest(nose); find(p, q.found, 1.5, uv[0], uv[1]); tell(q, true); ForceMoves.sound(p, nose, SoundEvents.AMETHYST_BLOCK_PLACE, .8F, 1.7F); }
        }
    }
    /** The first any one of them knows of it. */
    private static void meet(Pane q, LivingEntity t, boolean clear, Vec3 out) {
        ServerPlayer p = q.owner;
        boolean boss = Casts.boss(t);
        if (q.kind == Pane.Kind.RUN) {
            ForceFieldService.hurt(p, t, (float) ((3 + ForceFieldService.level(p)) * nowhere(p, clear)));
            if (!boss) { ForceFieldService.throwAway(t, q.normal().scale(1).add(0, .35, 0)); flat(t, 24); }
            return;
        }
        if (clear && !boss && ForceMoves.has(p, InvisibilitySkills.SHIN_HIGH) && (t.isSprinting() || t instanceof Mob m && m.getTarget() != null)) {
            ForceFieldService.hurt(p, t, 2);
            flat(t, 30);
            ForceFieldService.throwAway(t, out.scale(.1));
        }
        if (clear && q.kind != Pane.Kind.LENS) ForceHidden.knockKnock(q, t);
    }
    /** Down on their face: they get up slowly. */
    static void flat(LivingEntity t, int ticks) {
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, false));
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1, false, false));
        if (t instanceof Mob m) m.getNavigation().stop();
        com.jayptucker.heroesevolved.network.SetPiecePayload.send((ServerLevel) t.level(), Piece.FORCE_DOWN, t.position(), t.position(), ticks / 20F, t);
    }

    // ---- Nobody Here
    @Override protected int safeTicks(ServerPlayer p) { return NOBODY; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return SHINES + Math.max(0, held - NOBODY); }
    @Override public double strength(ServerPlayer p) { return 1; }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        for (Pane q : theirs(p)) q.found.forget();
        InvisibilityService.forgetFound(p);
        ForceMoves.pose(p, ArmPose.FORCE_FOLD, 16);
        ForceMoves.show(p, Piece.FORCE_NOBODY, p.position(), p.position().add(0, 1, 0), 3, p);
        ForceMoves.sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, 1, 1.8F);
        ForceMoves.sound(p, p.position(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1, .7F);
        ForceMoves.say(p, "invisibility.heroesevolved.nobody_here");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (over == 1) ForceMoves.say(p, "invisibility.heroesevolved.nobody_long");
        if (over >= NOBODY_MOST - NOBODY) endSurge(p);
    }
    /** And then everybody sees them, right through the walls. */
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        if (!p.isAlive()) return;
        int shine = spentTicks(p, held);
        body(p).shineUntil = now(p) + shine;
        InvisibilityService.unfade(p);
        p.addEffect(new MobEffectInstance(MobEffects.GLOWING, shine, 0, false, false));
        ForceMoves.sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, 1.4F, 1.6F);
        ForceMoves.say(p, "invisibility.heroesevolved.there_you_are", shine / 20);
    }

    @Override public void forget(ServerPlayer p) { for (Pane q : theirs(p)) end(q, 0); bodies.remove(p.getUUID()); super.forget(p); }
    @Override public void clear() { for (Pane q : List.copyOf(ALL)) end(q, 0); bodies.clear(); super.clear(); }
}
