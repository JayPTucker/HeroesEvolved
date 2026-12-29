package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mixin.CreeperSwellAccess;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One thought to a head. A mind's own isn't kept anywhere: {@link #of} works it out from what the creature is doing when somebody looks,
 * so one from another mod has a thought too. What <em>is</em> kept is what a telepath has done to it: that it's empty (for a few seconds
 * it stands there, trying to remember), or that it's thinking something it was given, and by whom.
 *
 * <p>Neither switches the creature off. One goal at the top of its list holds its legs and its eyes while there's something in the way
 * of its own ideas, and goes when that does; one that thinks with a brain has the memory it would act on taken away each tick. Being
 * told to <em>get them</em> only gives it a target: how it fights is its own business.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Minds {
    /** Only the one thought, and they don't part with it: they can be read, and copied, and nothing else. */
    public static final TagKey<EntityType<?>> MINDLESS = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mindless"));
    /** How long it's empty, how long before it can be emptied again, what the blow that wakes it adds, how long a thought stays in. */
    public static final int EMPTY = 60, FULL_AGAIN = 120, THINKS = 200, FULL_STRENGTH = 200;
    public static final float WAKES = 4;
    /** How far it'll go after somebody, and how near somebody has to be to catch it off them. */
    public static final double FOLLOWS = 40, BUMPS = 1.4;
    public static final int CATCHES = 4;

    static final class Mind {
        final LivingEntity body;
        Thought thought; ServerPlayer by; long since = -1000, until = -1000;
        /** Nobody can take it out; it hits half as hard again; how many blows it has sat through. */
        boolean fixed, harder; int knocked;
        /** How many have caught it, shared by everybody who did. */
        int[] caught = {0};
        ServerPlayer emptied; long blankFrom, blankUntil = -1000, again = -1000;
        /** The first blow won't wake it (Clean Sweep). */
        boolean sound;
        long struck = -1000;
        Goal goal; BlockPos meal; boolean lay;
        Mind(LivingEntity body) { this.body = body; }
        boolean blank(long now) { return now >= blankFrom && now < blankUntil; }
        boolean thinks(long now) { return thought != null && now < until; }
        /** Its own ideas don't get a look in. */
        boolean held(long now) { return blank(now) || thinks(now) && !(thought.kind() == ThoughtKind.GET_THEM && fights(body)); }
        void forget() { thought = null; until = -1000; fixed = harder = false; knocked = 0; caught = new int[]{0}; }
    }
    private static final Map<UUID, Mind> ALL = new HashMap<>();

    private Minds() {}

    static long now(LivingEntity t) { return t.level().getGameTime(); }
    private static Mind mind(LivingEntity t) { Mind m = ALL.get(t.getUUID()); return m == null || m.body != t ? null : m; }
    private static Mind open(LivingEntity t) { Mind m = mind(t); if (m == null) ALL.put(t.getUUID(), m = new Mind(t)); return m; }
    static List<Mind> all() { return List.copyOf(ALL.values()); }

    // ---- What's in there

    public static boolean blank(LivingEntity t) { Mind m = mind(t); return m != null && m.blank(now(t)) || TelepathySkills.lost(t); }
    /** What it was given and still thinks, or null. */
    public static Thought given(LivingEntity t) { Mind m = mind(t); return m != null && m.thinks(now(t)) ? m.thought : null; }
    /** Whose idea it was, or null. */
    public static ServerPlayer by(LivingEntity t) { Mind m = mind(t); return m != null && m.thinks(now(t)) ? m.by : null; }
    public static int left(LivingEntity t) {
        Mind m = mind(t); long now = now(t);
        return m == null ? 0 : (int) Math.max(0, m.blank(now) ? m.blankUntil - now : m.thinks(now) ? m.until - now : 0);
    }
    /** When it began thinking what it was given. */
    static long since(LivingEntity t) { Mind m = mind(t); return m == null ? -1000 : m.since; }
    public static boolean fixed(LivingEntity t) { Mind m = mind(t); return m != null && m.thinks(now(t)) && m.fixed; }
    public static boolean mindless(LivingEntity t) { return t.getType().is(MINDLESS); }
    /** One that never quite forgets what it's for. */
    public static boolean strong(LivingEntity t) { return TelepathySkills.boss(t) || Casts.boss(t); }

    public static Thought of(LivingEntity t) {
        if (blank(t)) return new Thought(ThoughtKind.NOTHING, null);
        Thought given = given(t);
        return given != null ? given : natural(t);
    }

    /** What it'd be thinking if nobody had been in there. */
    static Thought natural(LivingEntity t) {
        if (t instanceof Player) return new Thought(ThoughtKind.HANDS, t);
        LivingEntity foe = after(t);
        if (t instanceof Creeper c && (c.getSwellDir() > 0 || c.isIgnited())) return new Thought(ThoughtKind.ANY_SECOND, foe);
        if (t.isSleeping()) return new Thought(ThoughtKind.WAIT_HERE, null);
        if (foe != null && foe.isAlive()) return new Thought(ThoughtKind.GET_THEM, foe);
        LivingEntity hurt = t.getLastHurtByMob();
        if (hurt != null && t.tickCount - t.getLastHurtByMobTimestamp() < 100) return new Thought(ThoughtKind.RUN, hurt);
        if (t instanceof TamableAnimal pet && pet.isTame()) return pet.isInSittingPose() || pet.isOrderedToSit() ? new Thought(ThoughtKind.WAIT_HERE, null) : new Thought(ThoughtKind.WAIT_FOR_ME, pet.getOwner());
        if (t instanceof Mob m && m.isLeashed()) return new Thought(ThoughtKind.WAIT_FOR_ME, m.getLeashHolder() instanceof LivingEntity l ? l : null);
        if (t instanceof AgeableMob child && child.isBaby() && !(t instanceof Enemy)) return new Thought(ThoughtKind.WAIT_FOR_ME, parent(child));
        if (t instanceof AbstractVillager v) {
            long hour = t.level().getDayTime() % 24000;
            if (hour > 5000 && hour < 7000) return new Thought(ThoughtKind.HUNGRY, null);
            return new Thought(v.getBrain().hasMemoryValue(MemoryModuleType.HOME) || !v.getBrain().checkMemory(MemoryModuleType.HOME, MemoryStatus.REGISTERED) ? ThoughtKind.RUN : ThoughtKind.WAIT_FOR_ME, null);
        }
        if (t instanceof AbstractIllager || t instanceof com.jayptucker.heroesevolved.company.CompanyAgentEntity) return new Thought(ThoughtKind.WAIT_HERE, null);
        if (t instanceof Sheep || t instanceof Chicken || t instanceof Rabbit || t instanceof Ocelot || t instanceof WaterAnimal) return new Thought(ThoughtKind.RUN, null);
        return new Thought(ThoughtKind.HUNGRY, null);
    }
    /** And the one under that. */
    static Thought under(LivingEntity t) {
        ThoughtKind top = of(t).kind();
        return new Thought(top == ThoughtKind.HUNGRY ? t instanceof Enemy ? ThoughtKind.WAIT_HERE : ThoughtKind.RUN : top == ThoughtKind.ANY_SECOND ? ThoughtKind.GET_THEM : ThoughtKind.HUNGRY, t);
    }
    /** Whom it's after, by its own account or by its brain's. */
    static LivingEntity after(LivingEntity t) {
        if (!(t instanceof Mob m)) return null;
        if (m.getTarget() != null) return m.getTarget();
        return m.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET) ? m.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) : null;
    }
    private static LivingEntity parent(AgeableMob child) {
        return child.level().getEntitiesOfClass(AgeableMob.class, child.getBoundingBox().inflate(12), a -> a != child && !a.isBaby() && a.getType() == child.getType()).stream()
                .min(java.util.Comparator.comparingDouble(a -> a.distanceToSqr(child))).orElse(null);
    }
    /** Whether it knows what to do with somebody it's cross with. A cow doesn't, but it'll have a go. */
    static boolean fights(LivingEntity t) { return t instanceof Enemy || t instanceof NeutralMob; }

    // ---- Taking it

    /** Whether all that comes out is a copy: it never quite forgets, or it can't be done again so soon, or it's a friend, or nobody can take it. */
    static boolean copies(ServerPlayer p, LivingEntity t) {
        Mind m = mind(t);
        return t instanceof Player || strong(t) || mindless(t) || Allies.spares(p, t) || m != null && (now(t) < m.again || fixed(t)) || TelepathySkills.has(p, TelepathySkills.CARBON_COPY);
    }
    /** What it was thinking, about it now; and, unless it's only a copy, it's empty from {@code delay} ticks on. */
    static Thought take(ServerPlayer p, LivingEntity t, int ticks, int delay) {
        Thought was = of(t), out = was.about(t);
        if (!copies(p, t)) empty(p, t, ticks, delay);
        return out;
    }
    /** Empty, for {@code ticks}. False for one that can't be. */
    public static boolean empty(ServerPlayer p, LivingEntity t, int ticks, int delay) {
        if (!(t instanceof Mob mob) || strong(t) || mindless(t)) return false;
        Mind m = open(t);
        long now = now(t);
        m.forget();
        m.emptied = p; m.blankFrom = now + delay; m.blankUntil = Math.max(m.blankUntil, now + delay + ticks); m.again = m.blankUntil + FULL_AGAIN;
        m.sound = TelepathySkills.has(p, TelepathySkills.CLEAN_SWEEP);
        if (delay == 0) { drop(mob); defuse(mob); }
        return true;
    }
    /** Empty for longer: they've had what was under it too. */
    static void longer(ServerPlayer p, LivingEntity t, int ticks) {
        Mind m = mind(t);
        if (m == null || !m.blank(now(t))) return;
        m.blankUntil = Math.max(m.blankUntil, now(t) + ticks); m.again = m.blankUntil + FULL_AGAIN;
    }
    static void wake(LivingEntity t) {
        Mind m = mind(t);
        if (m == null || !m.blank(now(t))) return;
        m.blankUntil = now(t); m.again = now(t) + FULL_AGAIN;
        if (t.level() instanceof ServerLevel level) TelepathyMoves.show(level, Piece.MIND_WAKE, head(t), t.getEyePosition(), t.getBbWidth(), t);
    }
    static Vec3 head(LivingEntity t) { return t.position().add(0, t.getBbHeight() + .55, 0); }

    // ---- Giving it

    /** Why {@code t} can't be given it: the end of a line in the language file, or null when it can. */
    static String refusal(ServerPlayer p, LivingEntity t, Thought th) {
        if (t == p || !TelepathySkills.mind(t)) return "no_mind";
        if (mindless(t)) return "mindless";
        if (strong(t)) return "too_strong";
        if (th.about() == t && th.kind() == ThoughtKind.GET_THEM) return "its_own";
        if (th.kind() == ThoughtKind.GET_THEM && th.about() != null && Allies.allied(p, th.about())) return "not_a_friend";
        if (t instanceof Player) return Allies.allied(p, t) || !Allies.spares(p, t) ? null : "not_a_friend";
        return somebodyElses(p, t) ? "not_yours" : null;
    }
    /** Not everybody's cow: somebody else's pet, or on somebody else's rope or land. */
    private static boolean somebodyElses(ServerPlayer p, LivingEntity t) {
        if (t instanceof Enemy) return false;
        if (t instanceof OwnableEntity pet && pet.getOwnerUUID() != null && !Allies.allied(p, t)) return true;
        if (t instanceof Mob m && m.isLeashed() && m.getLeashHolder() instanceof Player other && !Allies.allied(p, other)) return true;
        return !p.serverLevel().mayInteract(p, t.blockPosition());
    }
    /** Puts it in: a player only sees it. */
    static boolean give(ServerPlayer p, LivingEntity t, Thought th, int ticks, boolean fixed, int[] caught) {
        if (refusal(p, t, th) != null || th.kind() == ThoughtKind.NOTHING) return false;
        if (t instanceof ServerPlayer other) { TelepathyMoves.shows(other, th); trouble(p, t, th); return true; }
        if (!(t instanceof Mob mob)) return false;
        Mind m = open(t);
        long now = now(t);
        int[] shares = caught == null ? new int[]{0} : caught;
        m.forget();
        m.thought = th; m.by = p; m.since = now; m.until = now + (long) (ticks * th.kind().lasts); m.caught = shares;
        m.harder = TelepathySkills.has(p, TelepathySkills.FIXED_IDEA);
        m.fixed = fixed || m.harder;
        m.blankUntil = now; m.meal = null;
        drop(mob);
        defuse(mob);
        trouble(p, t, th);
        return true;
    }
    /** In with both hands: it lasts longer, and nobody can take it out. */
    static void press(LivingEntity t, int ticks) {
        Mind m = mind(t);
        if (m == null || !m.thinks(now(t))) return;
        m.until = Math.max(m.until, m.since + (long) (ticks * m.thought.kind().lasts)); m.fixed = true;
    }
    private static void trouble(ServerPlayer p, LivingEntity t, Thought th) {
        // Three nights is how long it takes a phantom to find somebody who hasn't slept.
        if (th.kind() == ThoughtKind.SLEEP && t instanceof ServerPlayer other) TelepathyHidden.rested(other);
        if (th.kind() == ThoughtKind.TROUBLE && Casts.foe(p, t)) for (var woe : th.woes()) t.addEffect(new net.minecraft.world.effect.MobEffectInstance(woe), p);
    }
    /** Out of its head, whatever it was. */
    static void clear(LivingEntity t) { Mind m = mind(t); if (m != null) { m.forget(); m.blankUntil = Math.min(m.blankUntil, now(t)); } }

    private static void drop(Mob m) {
        if (m.getTarget() != null) m.setTarget(null);
        for (var memory : List.of(MemoryModuleType.ATTACK_TARGET, MemoryModuleType.WALK_TARGET)) if (m.getBrain().hasMemoryValue(memory)) m.getBrain().eraseMemory(memory);
        if (m instanceof NeutralMob n && n.getRemainingPersistentAngerTime() > 0) n.stopBeingAngry();
    }
    private static void defuse(Mob m) {
        if (!(m instanceof Creeper c)) return;
        c.setSwellDir(-1);
        if (c.isIgnited()) c.getEntityData().set(CreeperSwellAccess.heroesEvolved$ignited(), false);
    }

    // ---- What it does about it

    public static void tick(MinecraftServer server) {
        if (ALL.isEmpty()) return;
        for (Mind m : List.copyOf(ALL.values())) {
            LivingEntity t = m.body;
            long now = now(t);
            if (!t.isAlive() || t.isRemoved()) { ALL.remove(t.getUUID(), m); continue; }
            boolean blank = m.blank(now), thinks = !blank && m.thinks(now);
            if (thinks && gone(m)) { m.forget(); thinks = false; }
            if (t instanceof Mob mob) {
                if (blank) empty(mob, now);
                else if (thinks) think(m, mob, now);
                goal(m, mob, now);
                if (!blank && !thinks && m.lay) { m.lay = false; mob.setPose(Pose.STANDING); }
            }
            if (!thinks && m.thought != null) { settle(m); m.forget(); }
            if (now >= m.until && now >= m.again && now >= m.blankUntil) ALL.remove(t.getUUID(), m);
        }
    }
    /** Whoever it was about isn't there any more, or whoever thought of it isn't. */
    private static boolean gone(Mind m) {
        LivingEntity about = m.thought.about();
        if (m.by.isRemoved() && m.by.hasDisconnected()) return true;
        if (m.thought.kind() != ThoughtKind.GET_THEM && m.thought.kind() != ThoughtKind.WAIT_FOR_ME) return false;
        return about == null || !about.isAlive() || about.isRemoved() || about.level() != m.body.level() || about.distanceToSqr(m.body) > FOLLOWS * FOLLOWS;
    }
    private static void settle(Mind m) {
        if (!(m.body instanceof Mob mob)) return;
        if (mob.getTarget() == m.thought.about() || mob.getTarget() == null) drop(mob);
        mob.getNavigation().stop();
    }
    /** The one goal, put in and taken out here and never from inside one of its own. */
    private static void goal(Mind m, Mob mob, long now) {
        boolean held = m.held(now);
        if (held && m.goal == null) mob.goalSelector.addGoal(-1, m.goal = new Held(m));
        else if (!held && m.goal != null) { mob.goalSelector.removeGoal(m.goal); m.goal = null; }
    }
    private static final class Held extends Goal {
        private final Mind mind;
        Held(Mind mind) { this.mind = mind; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return mind.held(now(mind.body)); }
        @Override public boolean isInterruptable() { return false; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
    }
    /** It came in here for something. */
    private static void empty(Mob m, long now) {
        still(m);
        m.setXRot(-12 + 6 * (float) Math.sin(now % 24000 * .15));
        if (now % 14 == 0) m.setYHeadRot(m.getYRot() + (now % 28 == 0 ? 24 : -24));
        if (m instanceof Creeper c) { c.setSwellDir(-1); if (c.isIgnited()) defuse(m); }
    }
    private static void still(Mob m) {
        drop(m);
        m.getNavigation().stop();
        m.setJumping(false);
        if (m.isUsingItem()) m.stopUsingItem();
        Vec3 v = m.getDeltaMovement();
        m.setDeltaMovement(v.x * .6, m.isNoGravity() ? 0 : v.y, v.z * .6);
    }

    private static void think(Mind mind, Mob m, long now) {
        LivingEntity about = mind.thought.about();
        long age = now - mind.since;
        switch (mind.thought.kind()) {
            case GET_THEM -> get(mind, m, about, now);
            case RUN, TROUBLE -> {
                drop(m);
                if (age % 10 == 0) {
                    Vec3 from = about != null && about != m && about.level() == m.level() ? about.position() : m.position().add(m.getLookAngle());
                    Vec3 away = m instanceof PathfinderMob walker ? DefaultRandomPos.getPosAway(walker, 14, 6, from) : null;
                    if (away != null) m.getNavigation().moveTo(away.x, away.y, away.z, 1.45);
                    else { Vec3 d = m.position().subtract(from).multiply(1, 0, 1); if (d.lengthSqr() > .01) m.getMoveControl().setWantedPosition(m.getX() + d.normalize().x * 6, m.getY() + (m.isNoGravity() ? 2 : 0), m.getZ() + d.normalize().z * 6, 1.3); }
                }
            }
            case HUNGRY -> eat(mind, m, now, age);
            case WAIT_HERE -> still(m);
            case WAIT_FOR_ME -> {
                drop(m);
                m.getLookControl().setLookAt(about, 20, 20);
                if (m.distanceToSqr(about) > 2.6 * 2.6 + about.getBbWidth()) { if (age % 8 == 0) m.getNavigation().moveTo(about, m.distanceToSqr(about) > 100 ? 1.5 : 1.15); }
                else m.getNavigation().stop();
            }
            // Eyes shut, and nothing happens.
            case ANY_SECOND -> { still(m); m.setXRot(70); m.setShiftKeyDown(true); if (now + 1 >= mind.until) m.setShiftKeyDown(false); }
            case TUNE -> dance(mind, m, age);
            case SLEEP -> { still(m); m.setXRot(50); if (!mind.lay) { mind.lay = true; m.setPose(Pose.SLEEPING); } }
            default -> {}
        }
        if (age % 5 == 4 && mind.caught[0] < CATCHES && TelepathySkills.has(mind.by, TelepathySkills.CATCHING)) catching(mind, m);
    }
    private static void get(Mind mind, Mob m, LivingEntity foe, long now) {
        if (fights(m)) {
            if (m.getTarget() != foe) {
                if (m instanceof NeutralMob n) { n.setPersistentAngerTarget(foe.getUUID()); n.startPersistentAngerTimer(); }
                m.setTarget(foe);
            }
            if (now % 10 == 0 && m.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) m.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, foe);
            return;
        }
        // Nobody ever showed it how: it puts its head down and runs at them.
        if (m.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) m.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        m.getLookControl().setLookAt(foe, 30, 30);
        if (now % 5 == 0) m.getNavigation().moveTo(foe, 1.5);
        double reach = (m.getBbWidth() + foe.getBbWidth()) / 2 + .8;
        if (now - mind.struck < 20 || m.distanceToSqr(foe) > reach * reach) return;
        mind.struck = now;
        m.swing(InteractionHand.MAIN_HAND);
        foe.hurt(m.damageSources().mobAttack(m), 2);
        Vec3 d = foe.position().subtract(m.position()).multiply(1, 0, 1).normalize();
        foe.push(d.x * .35, .12, d.z * .35);
    }
    /** The nearest thing worth eating; and then it doesn't look up. */
    private static void eat(Mind mind, Mob m, long now, long age) {
        drop(m);
        if (age % 40 == 0 && (mind.meal == null || !edible(m, mind.meal))) mind.meal = meal(m);
        if (mind.meal == null) { still(m); m.setXRot(45); return; }
        Vec3 at = Vec3.atBottomCenterOf(mind.meal);
        m.getLookControl().setLookAt(at.x, at.y, at.z, 30, 60);
        if (m.distanceToSqr(at) > 2.2) { if (age % 10 == 0) m.getNavigation().moveTo(at.x, at.y, at.z, 1.05); return; }
        m.getNavigation().stop();
        m.setXRot(60);
        if (now % 12 == 0 && m.level() instanceof ServerLevel level) {
            level.playSound(null, m, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, .5F, .8F + m.getRandom().nextFloat() * .4F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y + .3, at.z, 2, .2, .1, .2, 0);
            if (m.getHealth() < m.getMaxHealth()) m.heal(.5F);
        }
    }
    private static BlockPos meal(Mob m) {
        BlockPos best = null; double near = 1e9;
        for (BlockPos q : BlockPos.betweenClosed(m.blockPosition().offset(-8, -2, -8), m.blockPosition().offset(8, 2, 8))) {
            double d = q.distSqr(m.blockPosition());
            if (d < near && m.level().hasChunkAt(q) && edible(m, q)) { near = d; best = q.immutable(); }
        }
        return best;
    }
    private static boolean edible(Mob m, BlockPos q) {
        BlockState s = m.level().getBlockState(q);
        return s.is(BlockTags.CROPS) || s.is(BlockTags.FLOWERS) || s.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS) || s.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK) && m.level().getBlockState(q.above()).isAir()
                || s.is(net.minecraft.world.level.block.Blocks.MELON) || s.is(net.minecraft.world.level.block.Blocks.PUMPKIN) || s.is(BlockTags.CANDLE_CAKES) || s.is(net.minecraft.world.level.block.Blocks.CAKE);
    }
    /** Round, and a hop on every other beat; whoever's near enough to hear it has it too. */
    private static void dance(Mind mind, Mob m, long age) {
        drop(m);
        m.getNavigation().stop();
        float to = m.getYRot() + (age / 40 % 2 == 0 ? 18 : -18);
        m.setYRot(to); m.setYBodyRot(to); m.setYHeadRot(to + 20 * (float) Math.sin(age * .6));
        if (age % 10 == 0 && m.onGround()) m.setDeltaMovement(m.getDeltaMovement().add(0, .26, 0));
        if (m.level() instanceof ServerLevel level && age % 10 == 5) level.sendParticles(ParticleTypes.NOTE, m.getX(), m.getY() + m.getBbHeight() + .3, m.getZ(), 0, age % 24 / 24.0, 0, 0, 1);
        if (age % 20 != 10 || mind.caught[0] >= 12) return;
        for (Mob o : m.level().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(4), o -> o != m && given(o) == null && !blank(o)))
            if (mind.caught[0] < 12 && give(mind.by, o, mind.thought, (int) (mind.until - now(m)), false, mind.caught)) mind.caught[0]++;
    }
    private static void catching(Mind mind, Mob m) {
        for (Mob o : m.level().getEntitiesOfClass(Mob.class, m.getBoundingBox().inflate(BUMPS), o -> o != m && o != mind.thought.about() && given(o) == null)) {
            if (mind.caught[0] >= CATCHES) return;
            if (give(mind.by, o, mind.thought, (int) Math.max(60, mind.until - now(m)), false, mind.caught)) { mind.caught[0]++; TelepathyMoves.passes(m, o, mind.thought.kind()); }
        }
    }

    // ---- What's done to them, and what they do

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void target(LivingChangeTargetEvent event) {
        LivingEntity next = event.getNewAboutToBeSetTarget();
        if (ALL.isEmpty() || next == null || event.getEntity().level().isClientSide) return;
        Mind m = mind(event.getEntity());
        if (m == null) return;
        long now = now(m.body);
        if (m.blank(now)) event.setCanceled(true);
        else if (m.thinks(now)) {
            if (m.thought.kind() != ThoughtKind.GET_THEM) event.setCanceled(true);
            else if (next != m.thought.about()) event.setNewAboutToBeSetTarget(m.thought.about());
        }
    }
    /** What they do to each other is the telepath's doing: full strength for ten seconds and half after, and never to a friend. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void strikes(LivingIncomingDamageEvent event) {
        if (ALL.isEmpty() || !(event.getSource().getEntity() instanceof LivingEntity by) || by == event.getEntity()) return;
        Mind m = mind(by);
        if (m == null || PossessionService.held(by)) return;
        long now = now(by);
        boolean own = event.getSource().getDirectEntity() == by;
        if (m.blank(now) || m.thinks(now) && m.thought.kind() != ThoughtKind.GET_THEM) { if (own) event.setCanceled(true); return; }
        if (!m.thinks(now)) return;
        LivingEntity t = event.getEntity();
        if (Allies.allied(m.by, t)) { event.setCanceled(true); return; }
        event.setAmount(event.getAmount() * (now - m.since < FULL_STRENGTH ? 1 : .5F) * (m.harder ? 1.5F : 1));
        if (!(t instanceof Player)) t.setLastHurtByPlayer(m.by);
        Thoughts.THOUGHTS.did(m.by, .05);
    }
    /** Late, after anything that would've stopped the blow: a blow that never lands wakes nobody. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void struck(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        if (event.getSource().getEntity() instanceof LivingEntity by && by != event.getEntity() && TelepathySkills.found(event.getEntity())) event.setAmount(event.getAmount() + WAKES);
        if (ALL.isEmpty()) return;
        Mind m = mind(event.getEntity());
        if (m == null) return;
        long now = now(m.body);
        boolean blow = event.getSource().getEntity() instanceof LivingEntity by && by != m.body;
        if (m.blank(now)) {
            if (blow) event.setAmount(event.getAmount() + WAKES);
            if (m.sound && blow) { m.sound = false; return; }
            if (blow && m.emptied != null) TelepathySkills.shake(m.emptied, m.body);
            wake(m.body);
        } else if (m.thinks(now) && m.thought.kind().idle() && blow && (!m.fixed || ++m.knocked >= 3)) { settle(m); m.forget(); }
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { reset(); }
    /** Everybody goes back to what they were doing. */
    static int reset() {
        int n = 0;
        for (Mind m : List.copyOf(ALL.values())) {
            long now = now(m.body);
            if (m.blank(now) || m.thinks(now)) n++;
            if (m.body instanceof Mob mob) { if (m.goal != null) mob.goalSelector.removeGoal(m.goal); if (m.lay) mob.setPose(Pose.STANDING); }
        }
        ALL.clear();
        return n;
    }
    /** Everything {@code p} put anywhere. */
    static void forget(ServerPlayer p) { for (Mind m : List.copyOf(ALL.values())) if (m.by == p && m.thought != null) { settle(m); m.forget(); } }
}
