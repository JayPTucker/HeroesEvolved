package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.EnderManAngerEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSpawnPhantomsEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What isn't written down: the seven things found by trying. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TelepathyHidden {
    /** Looking at their own feet. */
    static final float FEET = 75;
    /** How long they go on thinking something they told themselves; how long lunch is. */
    static final int SELF = 200, LUNCH = 600;
    static final int SHEEP = 5, IN_A_ROW = 4, STILL = 40;
    static final double NEAR_WARDEN = 16;
    private static final ResourceLocation PLANTED = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "talking_to_yourself");
    private record Counted(int sheep, UUID last, long at) {}
    private record Stood(Vec3 at, long since) {}
    private record Idea(UUID whose, long until) {}
    private static final Map<UUID, Counted> COUNTED = new HashMap<>();
    private static final Map<UUID, Stood> STOOD = new HashMap<>();
    private static final Map<UUID, Long> LUNCHING = new HashMap<>(), RESTED = new HashMap<>();
    /** By villager: whose idea it wasn't. */
    private static final Map<UUID, Idea> IDEAS = new HashMap<>();
    private TelepathyHidden() {}

    static boolean find(ServerPlayer p, String technique) { return Techniques.find(p, ModAbilities.TELEPATHY_ID, technique); }
    static boolean found(ServerPlayer p, String technique) { return Techniques.found(p, ModAbilities.TELEPATHY_ID, technique); }

    // ---- Talking to Yourself
    static boolean toYourself(ServerPlayer p, Thought th) {
        if (th == null) return false;
        boolean works = switch (th.kind()) { case RUN, WAIT_HERE, HUNGRY, SLEEP -> true; default -> false; };
        if (!works) { Thoughts.back(p, th); return TelepathyMoves.refuse(p, "telepathy.heroesevolved.not_yourself"); }
        find(p, "talking_to_yourself");
        TelepathyMoves.pose(p, ArmPose.MIND_SELF, 18);
        TelepathyMoves.show(p, Piece.MIND_GIVE, TelepathyGeometry.hand(p, 1, .4), p.getEyePosition().add(0, .4, 0), 1 + th.kind().ordinal(), p);
        TelepathyMoves.sound(p, p.getEyePosition(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .7F);
        switch (th.kind()) {
            case RUN -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, SELF, 1, false, false));
            case HUNGRY -> LUNCHING.put(p.getUUID(), Minds.now(p) + LUNCH);
            case SLEEP -> rested(p);
            default -> TelepathyMoves.go(new Planted(p));
        }
        TelepathyMoves.say(p, "telepathy.heroesevolved.yourself", th.kind().title());
        return true;
    }
    /** "Wait here": nothing can push them. */
    private static final class Planted extends TelepathyMoves.Out {
        Planted(ServerPlayer p) { super(p); }
        @Override protected void open() {
            var push = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
            if (push != null) push.addOrUpdateTransientModifier(new AttributeModifier(PLANTED, 1, AttributeModifier.Operation.ADD_VALUE));
        }
        @Override protected boolean tick() { return age < SELF; }
        @Override protected void end() { var push = p.getAttribute(Attributes.KNOCKBACK_RESISTANCE); if (push != null) push.removeModifier(PLANTED); }
    }
    static boolean lunching(ServerPlayer p) { return Minds.now(p) < LUNCHING.getOrDefault(p.getUUID(), -1L); }
    /** Any food counts twice. */
    @SubscribeEvent public static void ate(LivingEntityUseItemEvent.Finish event) {
        if (LUNCHING.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || !lunching(p)) return;
        FoodProperties food = event.getItem().getFoodProperties(p);
        if (food != null) p.getFoodData().eat(food);
    }

    // ---- Earworm
    /** A jukebox they're looking at, with something on. */
    static BlockPos jukebox(ServerPlayer p, double range) {
        var hit = p.serverLevel().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(range)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return p.level().getBlockEntity(hit.getBlockPos()) instanceof JukeboxBlockEntity box && box.getSongPlayer().isPlaying() ? hit.getBlockPos() : null;
    }
    static boolean tune(ServerPlayer p, BlockPos at) {
        if (at == null) return false;
        find(p, "earworm");
        Thoughts.add(p, new Thought(ThoughtKind.TUNE, null), false);
        TelepathyMoves.pose(p, ArmPose.MIND_PLUCK, 13);
        TelepathyMoves.show(p, Piece.MIND_PLUCK, Vec3.atCenterOf(at).add(0, .8, 0), p.getEyePosition(), 1 + ThoughtKind.TUNE.ordinal(), p);
        TelepathyMoves.sound(p, Vec3.atCenterOf(at), SoundEvents.NOTE_BLOCK_BIT.value(), 1, 1.2F);
        TelepathyMoves.say(p, "telepathy.heroesevolved.tune");
        return true;
    }

    // ---- Counting Sheep
    /** One more over the fence. */
    static void jumped(ServerPlayer p, Sheep sheep) {
        if (sheep.onGround() || !fence(sheep)) return;
        Counted was = COUNTED.getOrDefault(p.getUUID(), new Counted(0, null, 0));
        long now = Minds.now(p);
        if (sheep.getUUID().equals(was.last) && now - was.at < 20) return;
        int n = now - was.at > 1200 ? 1 : was.sheep + 1;
        COUNTED.put(p.getUUID(), new Counted(n, sheep.getUUID(), now));
        if (n < SHEEP) { TelepathyMoves.sound(p, sheep.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .6F + n * .15F); return; }
        COUNTED.remove(p.getUUID());
        if (find(p, "counting_sheep")) Thoughts.add(p, new Thought(ThoughtKind.SLEEP, sheep), false);
    }
    private static boolean fence(LivingEntity t) {
        for (BlockPos q : BlockPos.betweenClosed(t.blockPosition().offset(-1, -2, -1), t.blockPosition().offset(1, 0, 1))) {
            var s = t.level().getBlockState(q);
            if (s.is(BlockTags.FENCES) || s.is(BlockTags.WALLS) || s.getBlock() instanceof FenceGateBlock) return true;
        }
        return false;
    }
    /** What comes out of a sheep, for somebody who has counted them. */
    static Thought sheepish(ServerPlayer p, LivingEntity t, Thought th) {
        return t instanceof Sheep && th.kind() == ThoughtKind.RUN && found(p, "counting_sheep") ? new Thought(ThoughtKind.SLEEP, t) : th;
    }
    /** They've slept, as far as anything with wings is concerned, and will have for three nights. */
    static void rested(ServerPlayer p) {
        p.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        RESTED.put(p.getUUID(), p.level().getGameTime() + 72_000);
        TelepathyMoves.say(p, "telepathy.heroesevolved.rested");
    }
    @SubscribeEvent public static void phantoms(PlayerSpawnPhantomsEvent event) {
        if (!RESTED.isEmpty() && event.getEntity().level().getGameTime() < RESTED.getOrDefault(event.getEntity().getUUID(), -1L)) event.setPhantomsToSpawn(0);
    }

    // ---- It Was Your Idea
    /** Straight back into the villager it came out of: until the morning, it thinks it's doing them a favour. */
    static boolean yourIdea(ServerPlayer p, LivingEntity t) {
        if (!(t instanceof Villager v) || v.isBaby()) return false;
        find(p, "your_idea");
        long day = p.level().getDayTime();
        IDEAS.put(v.getUUID(), new Idea(p.getUUID(), p.level().getGameTime() + 24000 - day % 24000));
        p.serverLevel().broadcastEntityEvent(v, net.minecraft.world.entity.EntityEvent.VILLAGER_HAPPY);
        TelepathyMoves.say(p, "telepathy.heroesevolved.your_idea", v.getName());
        return true;
    }
    /** Its prices are worked out as the shop opens, so that's when they're its hero. */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void shop(PlayerInteractEvent.EntityInteract event) {
        if (IDEAS.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || !(event.getTarget() instanceof Villager v)) return;
        Idea idea = IDEAS.get(v.getUUID());
        if (idea == null || !idea.whose.equals(p.getUUID())) return;
        if (p.level().getGameTime() >= idea.until) { IDEAS.remove(v.getUUID()); return; }
        p.addEffect(new MobEffectInstance(MobEffects.HERO_OF_THE_VILLAGE, 2, 2, true, false));
    }

    // ---- Blank Look
    /** How long they've stood there without so much as a thought in their head. */
    static boolean blankLook(ServerPlayer p) {
        long now = Minds.now(p);
        Stood was = STOOD.get(p.getUUID());
        if (Thoughts.count(p) > 0 || Reads.knowing(p)) { STOOD.remove(p.getUUID()); return false; }
        if (was == null || was.at.distanceToSqr(p.position()) > .04) { STOOD.put(p.getUUID(), new Stood(p.position(), now)); return false; }
        return now - was.since >= STILL;
    }
    static void wardens(ServerPlayer p) {
        List<Warden> near = p.serverLevel().getEntitiesOfClass(Warden.class, p.getBoundingBox().inflate(NEAR_WARDEN), LivingEntity::isAlive);
        if (near.isEmpty()) { STOOD.remove(p.getUUID()); return; }
        if (!blankLook(p) || !found(p, "blank_look") && !find(p, "blank_look")) return;
        for (Warden w : near) { w.clearAnger(p); if (w.getTarget() == p) w.setTarget(null); }
    }
    @SubscribeEvent(priority = EventPriority.HIGH) public static void hears(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Warden && event.getNewAboutToBeSetTarget() instanceof ServerPlayer p && STOOD.containsKey(p.getUUID())
                && found(p, "blank_look") && TelepathyMoves.mine(p) && blankLook(p)) event.setCanceled(true);
    }

    // ---- Do I Know You
    @SubscribeEvent public static void stared(EnderManAngerEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || !TelepathyMoves.mine(p)) return;
        EnderMan e = event.getEntity();
        if (!Thoughts.from(p, e) && !found(p, "do_i_know_you")) return;
        find(p, "do_i_know_you");
        event.setCanceled(true);
        // It looks away first.
        e.getLookControl().setLookAt(e.getX() - p.getLookAngle().z * 4, e.getEyeY() - 2, e.getZ() + p.getLookAngle().x * 4, 40, 40);
    }

    // ---- Train of Thought
    /** Everybody {@code p} has thinking "wait for me", in lines, each about the one in front; the one at the front first. */
    static List<List<LivingEntity>> trains(ServerPlayer p) {
        Map<LivingEntity, LivingEntity> after = new HashMap<>();
        for (Minds.Mind m : Minds.all()) if (m.by == p && m.thinks(Minds.now(m.body)) && m.thought.kind() == ThoughtKind.WAIT_FOR_ME) after.put(m.body, m.thought.about());
        List<List<LivingEntity>> out = new ArrayList<>();
        for (LivingEntity last : after.keySet()) {
            if (after.containsValue(last)) continue;
            List<LivingEntity> line = new ArrayList<>();
            for (LivingEntity t = last; t != null && !line.contains(t) && line.size() < 24; t = after.get(t)) line.addFirst(t);
            out.add(line);
        }
        return out;
    }
    private static void trains(ServerPlayer p, long now) {
        for (List<LivingEntity> line : trains(p)) {
            if (line.size() < IN_A_ROW || !found(p, "train_of_thought") && !find(p, "train_of_thought")) continue;
            for (int i = 1; i < line.size(); i++) if (line.get(i) instanceof Mob m) {
                Minds.press(m, (int) (now - Minds.since(m)) + 100);
                // Over a bridge, onto a boat, into a pen: whatever is in the way, they turn up.
                LivingEntity ahead = line.get(i - 1);
                double far = m.distanceTo(ahead);
                if (far > 10 && ahead.onGround()) m.teleportTo(ahead.getX(), ahead.getY(), ahead.getZ());
                else if (far > 4 && m.getNavigation().isDone() && m.onGround()) m.getJumpControl().jump();
            }
        }
    }

    // ---- With nothing going round their head: every small thing they pass looks up, all together, and then away
    private static final double SMALL = 1, HEARS_THEM = 6;
    private static final int LOOKS = 16;
    private record Watcher(Mob mob, ServerPlayer at, long until) {}
    private static final List<Watcher> WATCHERS = new ArrayList<>();
    private static void lookUp(ServerPlayer p, long now) {
        if (Thoughts.count(p) > 0 || p.isSpectator() || p.isCrouching() || p.walkDist - p.walkDistO < .02F) return;
        for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(HEARS_THEM, 3, HEARS_THEM),
                m -> m.isAlive() && m.getBbHeight() < SMALL && !Minds.fights(m) && !Minds.mindless(m) && !m.isSleeping() && m.hasLineOfSight(p)))
            WATCHERS.add(new Watcher(m, p, now + LOOKS));
    }
    private static void watching(long now) {
        WATCHERS.removeIf(w -> now >= w.until || !w.mob.isAlive() || w.mob.isRemoved() || w.at.isRemoved() || w.at.level() != w.mob.level());
        for (Watcher w : WATCHERS) w.mob.getLookControl().setLookAt(w.at, 30, 40);
    }

    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (!WATCHERS.isEmpty()) watching(now);
        // All at the one moment, wherever they are: that's what makes it odd.
        if (now % 50 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (TelepathyMoves.mine(p)) lookUp(p, now);
        if (now % 10 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (TelepathyMoves.mine(p)) {
            wardens(p);
            if (now % 20 == 0) trains(p, Minds.now(p));
        }
        if (now % 1200 == 0) { IDEAS.values().removeIf(i -> now >= i.until); LUNCHING.values().removeIf(at -> now >= at); RESTED.values().removeIf(at -> now >= at); }
    }
    static void forget(ServerPlayer p) { COUNTED.remove(p.getUUID()); STOOD.remove(p.getUUID()); }
    static void clear() { WATCHERS.clear(); COUNTED.clear(); STOOD.clear(); LUNCHING.clear(); RESTED.clear(); IDEAS.clear(); }
}
