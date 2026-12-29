package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.expansion.ExpansionSkills;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Superspeed's skill tree: <b>Momentum Fighter</b> (hitting things), <b>Courier</b> (carrying them) and <b>Perception</b> (seeing it
 * coming). What's passive is read where it matters ({@link Wake}, {@link Stops}, {@link Blitzes}, {@link Laps}); the skills with a key
 * of their own are here and in {@link SpeedActives}' three.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SpeedSkills {
    private static final String P = "superspeed_";
    public static final String KINETIC = P + "1_0", PILE_UP = P + "pile_up", SHUNT = P + "shunt", TOW_ROPE = P + "tow_rope", ALL_IN_ONE = P + "all_in_one", EVERY_WAY = P + "every_way",
            EYE = P + "eye_of_it", TWO = P + "two_of_them", INFINITE_MASS = P + "infinite_mass",
            STRIDE = P + "0_0", LONG_HAUL = P + "long_haul", SHORT_FUSE = P + "short_fuse", LOST_PROPERTY = P + "lost_property", PASS_IT_ON = P + "pass_it_on", TIME_REMNANT = P + "time_remnant",
            SECOND_LOOK = P + "2_0", SLEIGHT = P + "sleight_of_hand", GOOD_HANDS = P + "good_hands", FAIR_WIND = P + "fair_wind", STEPPING_STONES = P + "stepping_stones", FLASH_TIME = P + "flash_time";
    /** Second Look's rest; how far Momentum Strike and the rescue reach; how long the one that didn't stop runs on; what Reflex Focus lasts. */
    public static final int LOOKS = 200, REMNANT = 60, FOCUS = 120, WIND = 120;
    public static final double STRIKE = 40, RESCUE = 12;
    private static final Map<UUID, Long> LOOKED = new HashMap<>(), STEPPED = new HashMap<>();
    /** Whoever's being brought in: nothing hits them on the way. */
    private static final Map<UUID, Long> BROUGHT = new HashMap<>();
    private SpeedSkills() {}

    /** A node's own key, by what it's called. */
    public static AbilityAction action(SkillCatalog.Node node) {
        String what = node.id().substring(P.length());
        boolean held = what.equals("perception");
        return SimpleAction.builder(node.id(), node.level()).cost(node::energy, node::cooldown)
                .canUse(c -> !c.player().isSpectator() && canUse(c, what, node.mechanic()))
                .activate(c -> activate(c, what, node.mechanic()))
                .deactivateOnPress(c -> held && ExpansionSkills.running(c, "perception"))
                .deactivate(c -> held && ExpansionSkills.end(c, "perception"))
                .followUp(c -> SpeedActives.followUp(c, what)).build();
    }
    public static boolean canUse(AbilityUseContext c, String what, String mechanic) {
        ServerPlayer p = c.player();
        if (Sparks.SPARKS.spent(p)) return SpeedMoves.refuse(p, "speed.heroesevolved.on_the_floor");
        return switch (what) {
            case "0_1" -> !p.isPassenger();
            case "1_1" -> !p.isPassenger() && StyleHits.aimed(p, STRIKE, 1.2) != null || SpeedMoves.refuse(p, "speed.heroesevolved.nobody");
            case "2_1" -> !p.isPassenger() && !stranded(p).isEmpty() || SpeedMoves.refuse(p, "speed.heroesevolved.no_friend");
            default -> ExpansionSkills.canUse(c, mechanic);
        };
    }
    public static boolean activate(AbilityUseContext c, String what, String mechanic) {
        ServerPlayer p = c.player();
        boolean cast = switch (what) {
            case "0_1" -> focus(p);
            case "1_1" -> strike(p);
            case "2_1" -> { SpeedMoves.go(new Rescue(p, stranded(p))); yield true; }
            default -> ExpansionSkills.activate(c, mechanic);
        };
        if (cast) MasteryService.markPowerUse(p, ModAbilities.SUPERSPEED_ID);
        return cast;
    }

    // ---- Momentum Fighter
    /** One foe, up to 40 blocks off. Whoever they pass on the way gets there just after they do. */
    static boolean strike(ServerPlayer p) {
        LivingEntity t = StyleHits.aimed(p, STRIKE, 1.2);
        if (t == null) return false;
        Vec3 from = p.position(), d = t.position().subtract(from), way = d.multiply(1, 0, 1).lengthSqr() < .01 ? SpeedMoves.forward(p) : d.multiply(1, 0, 1).normalize();
        Vec3 to = SpeedService.swept(p, d.subtract(way.scale(t.getBbWidth() / 2 + .9)));
        if (to.distanceTo(t.position()) > 4) return false;
        Wake w = Wake.of(p);
        for (LivingEntity o : SpeedMoves.along(p, from, to, WakeGeometry.WIDE)) if (o != t && !Wake.heavy(o)) { StyleHits.hurt(p, o, WakeGeometry.BRUSH); w.seize(o, false); }
        SpeedMoves.dash(p, to, 1.9);
        StyleHits.hurt(p, t, 6 + SpeedMoves.tier(p));
        StyleHits.shove(t, way.scale(.5).add(0, .22, 0));
        SpeedMoves.pose(p, ArmPose.SPEED_LUNGE, 12);
        SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(t), SpeedMoves.middle(t).add(way), 1.7, t);
        SpeedMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, .7F);
        onto(p, t, 4);
        return true;
    }
    /** Everything they're dragging lands on this one, {@code late} ticks from now. */
    static void onto(ServerPlayer p, LivingEntity t, int late) {
        if (Wake.size(p) == 0) return;
        SpeedMoves.after(p, late, () -> {
            for (Wake.Caught c : Wake.of(p).empty()) {
                if (c.e == t) continue;
                Vec3 d = t.position().subtract(c.e.position());
                double far = Math.max(1, d.horizontalDistance());
                Stops.send(p, c.e, d.multiply(1, 0, 1).scale(Math.min(1.9, .35 + far * .22) / far).add(0, .26, 0), 1, false);
            }
        });
    }
    /** A punch thrown by somebody running, or with a parade behind them. Returns what's added to it. */
    static float punched(ServerPlayer p, LivingEntity t, boolean atPace) {
        float more = 0;
        if (SpeedMoves.has(p, INFINITE_MASS) && Wake.foes(p).stream().filter(o -> o != t).count() >= 4) {
            int n = 0;
            for (LivingEntity o : Wake.foes(p)) if (o != t) n++;
            more = Math.min(8, n) * (t instanceof ServerPlayer ? 1.5F : 4);
            Vec3 way = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
            onto(p, t, 1);
            SpeedMoves.after(p, 1, () -> { if (t.isAlive()) Stops.fling(p, t, Stops.blow(p), way.scale(2).add(0, .4, 0)); });
            SpeedMoves.pose(p, ArmPose.SPEED_ALL_OF_IT, 18);
            SpeedMoves.show(p, Piece.WAKE_STOP, p.position(), t.position(), 1.4 + n * .12, null);
            SpeedMoves.sound(p, t.position(), SoundEvents.GENERIC_EXPLODE.value(), .7F, 1.3F);
            Wake.shake(p, t.position(), .5F);
        } else if (atPace && SpeedMoves.has(p, KINETIC)) SpeedMoves.after(p, 1, () -> { if (t.isAlive()) Wake.of(p).seize(t, false); });
        return more;
    }

    // ---- Courier
    /** In their pockets, whatever it was. */
    static void pocket(ServerPlayer p, Entity e) {
        if (e instanceof ExperienceOrb orb) { p.giveExperiencePoints(orb.getValue()); orb.discard(); }
        else if (e instanceof ItemEntity i) {
            ItemStack had = i.getItem().copy();
            p.getInventory().add(had);
            if (had.isEmpty()) i.discard(); else { i.setItem(had); i.setPos(p.position()); }
        }
        SpeedMoves.sound(p, p.position(), SoundEvents.ITEM_PICKUP, .4F, 1.5F);
    }
    /** Friends out there who could be brought in. */
    private static List<LivingEntity> stranded(ServerPlayer p) {
        return Casts.friends(p, p.position(), RESCUE, false).stream().filter(f -> !f.isPassenger() && !(f instanceof AbstractVillager) && !(f instanceof ShapeDecoy)
                        && !(f instanceof net.minecraft.world.entity.TamableAnimal pet && (pet.isOrderedToSit() || pet.isInSittingPose())) && p.hasLineOfSight(f))
                .sorted(Comparator.comparingDouble(f -> f.distanceToSqr(p))).limit(6).toList();
    }
    /** One loop, out and back. */
    private static final class Rescue extends SpeedMoves.Hands {
        final Vec3 home; final float yaw, pitch; final List<LivingEntity> left, got = new ArrayList<>();
        Rescue(ServerPlayer p, List<LivingEntity> friends) { super(p); home = p.position(); yaw = p.getYRot(); pitch = p.getXRot(); left = new ArrayList<>(friends); }
        @Override protected void open() { SpeedMoves.pose(p, ArmPose.SPEED_RESCUE, 10 + left.size() * 2); SpeedMoves.sound(p, home, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .8F, 1.5F); }
        @Override protected boolean tick() {
            if (age % 2 != 1) return true;
            if (!left.isEmpty()) {
                LivingEntity f = left.removeFirst();
                if (!f.isAlive() || f.level() != level) return true;
                Vec3 beside = SpeedMoves.behind(p, f, .9);
                if (beside.distanceToSqr(f.position()) < 9) SpeedMoves.dash(p, beside, 1.4);
                BROUGHT.put(f.getUUID(), Wake.now(p) + 24);
                got.add(f);
                return true;
            }
            p.teleportTo(level, home.x, home.y, home.z, yaw, pitch); p.setPos(home);
            SpeedService.dashed(p);
            int i = 0;
            for (LivingEntity f : got) {
                if (!f.isAlive() || f.level() != level) continue;
                Vec3 was = f.position(), side = StyleHits.right(SpeedMoves.forward(p)), spot = home.subtract(SpeedMoves.forward(p).scale(1.1)).add(side.scale((i++ - (got.size() - 1) / 2.0) * 1.1));
                Vec3 to = SpeedService.sweptFrom(f, SpeedService.safe(f, home) ? home : was, spot.subtract(home), x -> true, true);
                if (!SpeedService.safe(f, to)) continue;
                SpecialDelivery.place(f, to);
                SpeedMoves.show(p, Piece.WAKE_DASH, was, to, .8, null);
            }
            return false;
        }
    }
    /** Fair Wind: half as fast again, and twice as high. */
    static void fair(ServerPlayer p, LivingEntity friend) {
        friend.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, WIND, 2, false, false, true), p);
        friend.addEffect(new MobEffectInstance(MobEffects.JUMP, WIND, 1, false, false, true), p);
    }

    // ---- When they stop
    /** Asked with everybody who's just gone on without them. */
    static void stopped(ServerPlayer p, List<Wake.Caught> gone, Vec3 way, double speed) {
        if (SpeedMoves.has(p, TIME_REMNANT) && Casts.running(p, Remnant.class) == null) SpeedMoves.go(new Remnant(p, way, speed, gone));
    }
    /** The one of them that didn't stop. It runs on, and goes round again for whoever they missed. */
    static final class Remnant extends SpeedMoves.Out {
        final Vec3 way; final double speed; final Set<UUID> been = new HashSet<>();
        ShapeDecoy body;
        Remnant(ServerPlayer p, Vec3 way, double speed, List<Wake.Caught> gone) { super(p); this.way = way; this.speed = speed; for (Wake.Caught c : gone) been.add(c.e.getUUID()); }
        @Override protected void open() {
            body = ModEntities.SHAPE_DECOY.get().create(level);
            if (body == null) return;
            body.setupIllusion(p, REMNANT + 10, 0, by -> true);
            body.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
            if (!level.addFreshEntity(body)) body = null;
            SpeedMoves.sound(p, p.position(), SoundEvents.ILLUSIONER_MIRROR_MOVE, .8F, 1.7F);
        }
        @Override protected boolean tick() {
            if (body == null || body.isRemoved()) return false;
            Vec3 at = body.position();
            LivingEntity t = age < 4 ? null : SpeedMoves.foes(p, p.position(), 16).stream().filter(o -> !been.contains(o.getUUID())).min(Comparator.comparingDouble(o -> o.distanceToSqr(at))).orElse(null);
            Vec3 want = t == null ? way.yRot(age * .16F).scale(1.2) : t.position().subtract(at).multiply(1, 0, 1);
            body.runToward(want.lengthSqr() > 2.6 ? want.normalize().scale(1.6) : want);
            if (age % 2 == 0) SpeedMoves.show(p, Piece.WAKE_DASH, at, body.position(), .5, null);
            if (t != null && body.distanceToSqr(t) < 3.2) {
                been.add(t.getUUID());
                body.swing(InteractionHand.MAIN_HAND, true);
                if (Wake.heavy(t)) StyleHits.hurt(p, t, Stops.blow(p)); else Stops.send(p, t, way.scale(speed).add(0, .24, 0), .8, false);
            }
            return age < REMNANT;
        }
        @Override protected void end() {
            if (body == null || body.isRemoved()) return;
            SpeedMoves.show(p, Piece.WAKE_DASH, body.position(), p.position(), .7, null);
            body.discard();
        }
    }

    // ---- Perception
    static boolean focus(ServerPlayer p) {
        SpeedService.reflex(p, FOCUS);
        AbilityEffects.send(p.serverLevel(), Kind.SPEED_FOCUS, p.position(), p.getEyePosition(), 1);
        SpeedMoves.pose(p, ArmPose.SPEED_GUARD, 24);
        SpeedMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, 1.8F);
        SpeedService.cue(p);
        return true;
    }

    // ---- Every tick
    static void tick(long now) {
        BROUGHT.values().removeIf(until -> until < now);
        for (ServerPlayer p : SpeedService.runners()) {
            Runs.tick(p);
            SpeedHidden.tick(p, now);
            SpeedPartners.tick(p, now);
            if (SpeedMoves.has(p, STEPPING_STONES)) stones(p, now);
        }
        AdvancedTechniques.mirages((p, copies) -> { if (now % 2 == 0) for (ShapeDecoy copy : copies) wake(p, copy); });
    }
    /** A copy has a wake as well, if only a short one. */
    private static void wake(ServerPlayer p, ShapeDecoy copy) {
        Vec3 going = copy.getLookAngle().multiply(1, 0, 1).normalize();
        for (LivingEntity t : SpeedMoves.foes(p, SpeedMoves.middle(copy), 2)) {
            if (Wake.heavy(t) || Wake.caught(t)) continue;
            Vec3 d = copy.position().subtract(going.scale(1.4)).subtract(t.position());
            StyleHits.shove(t, d.multiply(1, 0, 1).scale(.4).add(0, t.onGround() ? .16 : 0, 0));
            if (Wake.now(p) % 20 == 0) StyleHits.hurt(p, t, 1);
        }
    }
    /** In Perception, whatever's hanging in the air holds them up. */
    private static void stones(ServerPlayer p, long now) {
        if (!AdvancedTechniques.perceiving(p) || p.onGround() || p.isShiftKeyDown() || p.getDeltaMovement().y > .06 || now - STEPPED.getOrDefault(p.getUUID(), -100L) < 5) return;
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(.45, 0, .45).expandTowards(0, -.9, 0), e -> e.isAlive() && !e.isSpectator())) {
            boolean hangs = e instanceof Projectile || e instanceof net.minecraft.world.entity.item.FallingBlockEntity || e instanceof ItemEntity && !e.onGround() || e instanceof LivingEntity && !e.onGround() || Stops.hangs(e);
            if (!hangs || e.getY() > p.getY() + .4) continue;
            STEPPED.put(p.getUUID(), now);
            Vec3 look = SpeedMoves.forward(p);
            StyleMotion.push(p, new Vec3(p.getDeltaMovement().x + look.x * .12, .56, p.getDeltaMovement().z + look.z * .12));
            StyleMotion.cushion(p, 80);
            SpeedMoves.show(p, Piece.WAKE_STEP, new Vec3(e.getX(), p.getY(), e.getZ()), new Vec3(e.getX(), p.getY() + 1, e.getZ()), 1, null);
            SpeedMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_STEP, .8F, 1.2F);
            return;
        }
    }

    // ---- What happens to them
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void incoming(LivingIncomingDamageEvent event) {
        LivingEntity t = event.getEntity();
        if (t.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Entity by = event.getSource().getEntity();
        if (BROUGHT.containsKey(t.getUUID()) || SpeedKit.calm(t, by) && (by != null || event.getSource().getDirectEntity() != null)) { event.setCanceled(true); return; }
        // Whoever's off their feet can't swing.
        if (by instanceof LivingEntity && event.getSource().getDirectEntity() == by && (Wake.caught(by) || Stops.hangs(by))) { event.setCanceled(true); return; }
        // A friend on a tow isn't there long enough to be hit by hand.
        ServerPlayer runner = Wake.runner(t);
        if (runner != null && !Wake.caught(t) && by != null) { event.setCanceled(true); return; }
        if (!(t instanceof ServerPlayer p) || !(by instanceof LivingEntity foe) || foe == p || !SpeedMoves.has(p, SECOND_LOOK) || !SpeedService.flatOut(p, .8, 0) || !PowerRules.canAct(p)) return;
        long now = Wake.now(p);
        if (now - LOOKED.getOrDefault(p.getUUID(), -1000L) < LOOKS || com.jayptucker.heroesevolved.combat.StyleMotion.evading(p)) return;
        LOOKED.put(p.getUUID(), now);
        event.setCanceled(true);
        // They've seen it coming: whatever they press next is as good as after a dodge.
        Press.dodge(p, foe);
        foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 5, false, false), p);
        if (event.getSource().getDirectEntity() instanceof Projectile shot) shot.setDeltaMovement(shot.getDeltaMovement().scale(.08));
        SpeedMoves.show(p, Piece.WAKE_LOOK, SpeedMoves.middle(foe), p.getEyePosition(), 1, p);
        SpeedMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .6F);
        SpeedMoves.say(p, "speed.heroesevolved.second_look");
    }
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void touch(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Stops.touch(p, event.getTarget())) event.setCanceled(true);
    }
    /** Pass It On: a friend's hand on the runner, and what's behind them is the friend's. Sleight of Hand: something else in its place. */
    @SubscribeEvent
    public static void hand(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (event.getTarget() instanceof ServerPlayer runner && runner != p && Wake.size(runner) > 0 && SpeedMoves.has(runner, PASS_IT_ON) && Allies.allied(runner, p)) {
            pass(runner, p);
            event.setCanceled(true);
        } else if (event.getTarget() instanceof LivingEntity t && AdvancedTechniques.perceiving(p) && SpeedMoves.has(p, SLEIGHT) && Casts.foe(p, t) && sleight(p, t)) event.setCanceled(true);
    }
    static void pass(ServerPlayer runner, ServerPlayer friend) {
        Wake.lend(runner, friend);
        SpeedMoves.go(new Lent(friend));
        SpeedMoves.pose(runner, ArmPose.SPEED_PASS_ON, 12);
        SpeedMoves.say(friend, "speed.heroesevolved.yours", runner.getDisplayName());
        SpeedMoves.sound(runner, friend.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.2F);
    }
    /** What somebody's handed them. They stop with it by stopping, or sneaking, or when their five seconds are up. */
    static final class Lent extends SpeedMoves.Out {
        Lent(ServerPlayer p) { super(p); }
        @Override protected boolean allowed() { return true; }
        @Override protected boolean tick() {
            Wake w = Wake.of(p);
            if (w.in.isEmpty()) return false;
            w.pace = Math.max(w.pace, .8);
            if (age < 98 && (age < 6 || !p.isShiftKeyDown())) return true;
            Stops.dead(p, w, SpeedMoves.forward(p), 1.2, 1, 8);
            return false;
        }
    }
    static boolean sleight(ServerPlayer p, LivingEntity t) {
        if (Casts.boss(t)) return false;
        ItemStack theirs = t.getMainHandItem(), mine = p.getMainHandItem();
        if (theirs.isEmpty() && mine.isEmpty()) return false;
        ItemStack gives = mine.isEmpty() ? ItemStack.EMPTY : mine.split(1);
        Blitzes.take(p, t);
        if (!gives.isEmpty() && !(t instanceof ServerPlayer)) { t.setItemInHand(InteractionHand.MAIN_HAND, gives); if (t instanceof Mob m) m.setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 2); }
        else if (!gives.isEmpty()) p.getInventory().add(gives);
        SpeedMoves.pose(p, ArmPose.SPEED_SNATCH, 12);
        SpeedMoves.sound(p, t.position(), SoundEvents.ITEM_PICKUP, .8F, .8F);
        return true;
    }
    static boolean animal(Entity e) { return e instanceof Animal; }
    static void forget(ServerPlayer p) { LOOKED.remove(p.getUUID()); STEPPED.remove(p.getUUID()); BROUGHT.remove(p.getUUID()); }
    static void clear() { LOOKED.clear(); STEPPED.clear(); BROUGHT.clear(); }
}
