package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Seven things nobody tells them. A cat, sat in front of. Two of them copying each other. A villager at work. Three or more in a line. An enderman
 * that blinks first. A bell. And somebody going to bed.
 */
@EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID)
public final class MimicHidden {
    public static final String COPYCAT = "copycat", JINX = "jinx", MONKEY = "monkey_see", CONGA = "conga", STARING = "staring_contest", CRIER = "town_crier", YAWN = "yawn";
    /** How long they've to sit with a cat, and how long it's theirs; how long a jinx lasts at most; watching somebody work; and staring. */
    static final int SITS = 100, THEIR_CAT = 1200, JINXED = 200, WATCHES = 200, STARES = 100, STEPS = 3, SHOWN = 200, WORKED_AGAIN = 2400;
    static final double HEARS = 48, CHEAPER = .2;
    private static final Map<UUID, Integer> CAT = new HashMap<>(), WORK = new HashMap<>(), STARE = new HashMap<>();
    private record Theirs(Cat cat, ServerPlayer whose, long until) {}
    private static final Map<UUID, Theirs> CATS = new HashMap<>();
    private static final Map<UUID, UUID> JINXES = new HashMap<>();
    private static final Map<UUID, Long> JINXED_UNTIL = new HashMap<>(), DANCING = new HashMap<>(), LAST_WORK = new HashMap<>();
    /** Whose next trade's a fifth cheaper, by the villager. */
    private static final Map<UUID, UUID> TOUCHED = new HashMap<>();
    /** The night somebody's yawn went round, by level. */
    private static long yawned = -1;
    private MimicHidden() {}

    private static boolean find(ServerPlayer p, String what) { return Techniques.find(p, ModAbilities.MIMICRY_ID, what); }
    private static boolean still(ServerPlayer p) { return p.onGround() && p.getKnownMovement().horizontalDistanceSqr() < .0004; }

    // ---- What's noticed
    /** They've copied {@code g}: if whoever it was has just copied them, that's a jinx. */
    static void copied(ServerPlayer p, Glimpse g) {
        if (!(g.who instanceof ServerPlayer q) || q == p || !MimicryService.isMimic(q)) return;
        Glimpse theirs = Copies.just(q, 20);
        if (theirs != null && theirs.who == p) jinx(p, q);
    }
    static void jinx(ServerPlayer p, ServerPlayer q) {
        long until = Glimpses.now(p) + JINXED;
        for (ServerPlayer o : List.of(p, q)) {
            JINXES.put(o.getUUID(), (o == p ? q : p).getUUID());
            JINXED_UNTIL.put(o.getUUID(), until);
            find(o, JINX);
            MimicMoves.pose(o, ArmPose.MIMIC_JINX, 24);
            MimicMoves.say(o, "mimicry.heroesevolved.jinx", (o == p ? q : p).getDisplayName());
            MimicMoves.sound(o, o.position(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 1, .8F);
        }
        MimicMoves.show(p, Piece.MIMIC_TOGETHER, q.position(), p.position(), .3, p, q.getId());
    }
    static boolean jinxed(ServerPlayer p) {
        Long until = JINXED_UNTIL.get(p.getUUID());
        if (until == null) return false;
        if (Glimpses.now(p) < until) return true;
        loosen(p);
        return false;
    }
    private static void loosen(ServerPlayer p) {
        UUID other = JINXES.remove(p.getUUID());
        JINXED_UNTIL.remove(p.getUUID());
        if (other != null) { JINXES.remove(other); JINXED_UNTIL.remove(other); }
    }
    /** One of them hits the other. It needn't be hard: it's on the arm, and it never lands as a blow between friends. */
    @SubscribeEvent public static void hits(AttackEntityEvent event) { if (event.getEntity() instanceof ServerPlayer p && event.getTarget() instanceof ServerPlayer q) punched(p, q); }
    static boolean punched(ServerPlayer p, ServerPlayer q) {
        if (!q.getUUID().equals(JINXES.get(p.getUUID()))) return false;
        loosen(p);
        MimicMoves.sound(p, q.position(), SoundEvents.PLAYER_ATTACK_WEAK, 1, 1.2F);
        for (ServerPlayer o : List.of(p, q)) MimicMoves.tell(o, "mimicry.heroesevolved.unjinxed");
        return true;
    }

    // ---- Every few ticks
    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.tickCount % 5 == 0 && MimicryService.isMimic(p) && !p.isSpectator()) look(p);
        for (UUID id : List.copyOf(CATS.keySet())) {
            Theirs t = CATS.get(id);
            if (now > t.until || !t.cat.isAlive() || t.whose.isRemoved() || t.cat.level() != t.whose.level()) { CATS.remove(id); if (t.cat.isAlive()) t.cat.setInSittingPose(false); }
            else if (now % 5 == 0) follows(t);
        }
        if (now % 10 == 0) bed(server);
    }
    /** What they've been looking at, and for how long. */
    public static void look(ServerPlayer p) {
        LivingEntity t = MimicMoves.lookedAt(p, 24, x -> x instanceof Cat || x instanceof Villager || x instanceof EnderMan);
        boolean still = still(p);
        if (t instanceof Cat cat && p.isCrouching() && still && cat.distanceToSqr(p) < 20 && !CATS.containsKey(cat.getUUID())) {
            if (CAT.merge(p.getUUID(), 5, Integer::sum) >= SITS) { CAT.remove(p.getUUID()); cat(p, cat); }
        } else CAT.remove(p.getUUID());
        if (t instanceof Villager v && working(v)) {
            if (WORK.merge(p.getUUID(), 5, Integer::sum) >= WATCHES && Glimpses.now(p) >= LAST_WORK.getOrDefault(v.getUUID(), -10000L)) {
                WORK.remove(p.getUUID());
                LAST_WORK.put(v.getUUID(), Glimpses.now(p) + WORKED_AGAIN);
                Glimpses.see(p, new Glimpse(v, Seen.WORK, 1));
                MimicMoves.tell(p, "mimicry.heroesevolved.at_work", v.getDisplayName());
            }
        } else WORK.remove(p.getUUID());
        if (t instanceof EnderMan e && still && stares(p, e)) {
            // It can't look away either.
            e.getNavigation().stop();
            if (STARE.merge(p.getUUID(), 5, Integer::sum) >= STARES) { STARE.remove(p.getUUID()); blinks(p, e); }
        } else STARE.remove(p.getUUID());
        trade(p);
    }
    private static boolean working(Villager v) { return v.getBrain().isActive(Activity.WORK) && !v.getVillagerData().getProfession().equals(net.minecraft.world.entity.npc.VillagerProfession.NITWIT) && v.getBrain().getMemory(MemoryModuleType.JOB_SITE).filter(j -> j.dimension() == v.level().dimension() && j.pos().closerToCenterThan(v.position(), 4)).isPresent(); }
    private static boolean stares(ServerPlayer p, EnderMan e) {
        Vec3 to = e.getEyePosition().subtract(p.getEyePosition());
        return to.normalize().dot(p.getViewVector(1)) > 1 - .03 / Math.max(1, to.length()) * 2 && p.hasLineOfSight(e);
    }

    // ---- Copycat
    static void cat(ServerPlayer p, Cat cat) {
        find(p, COPYCAT);
        CATS.put(cat.getUUID(), new Theirs(cat, p, Glimpses.now(p) + THEIR_CAT));
        p.serverLevel().broadcastEntityEvent(cat, (byte) 18);
        MimicMoves.sound(p, cat.position(), SoundEvents.CAT_PURREOW, 1, 1.2F);
        MimicMoves.tell(p, "mimicry.heroesevolved.copycat");
    }
    /** It sits when they do, and it goes where they go. (Creepers keep away from cats by themselves.) */
    private static void follows(Theirs t) {
        boolean sits = t.whose.isCrouching() && t.cat.distanceToSqr(t.whose) < 25;
        t.cat.setInSittingPose(sits);
        if (sits) { t.cat.getNavigation().stop(); t.cat.getLookControl().setLookAt(t.whose); return; }
        if (t.cat.distanceToSqr(t.whose) > 6) t.cat.getNavigation().moveTo(t.whose, t.whose.isSprinting() ? 1.5 : 1.1);
        if (t.whose.getKnownMovement().y > .3 && t.cat.onGround()) t.cat.getJumpControl().jump();
    }

    // ---- Monkey See
    /** At the bench beside them, doing it just as they do. */
    static boolean monkeySee(ServerPlayer p, Glimpse g) {
        if (!(g.who instanceof Villager v) || !v.isAlive() || v.distanceToSqr(p) > 256) return false;
        find(p, MONKEY);
        MimicMoves.pose(p, ArmPose.MIMIC_WORK, 40);
        TOUCHED.put(v.getUUID(), p.getUUID());
        p.serverLevel().broadcastEntityEvent(v, (byte) 14);
        works(v, p);
        MimicMoves.tell(p, "mimicry.heroesevolved.monkey_see", v.getDisplayName());
        return true;
    }
    private static void works(Villager v, ServerPlayer p) {
        var sound = v.getVillagerData().getProfession().workSound();
        MimicMoves.sound(p, p.position(), sound == null ? SoundEvents.VILLAGER_YES : sound, 1, 1);
        MimicMoves.sound(p, v.position(), SoundEvents.VILLAGER_YES, 1, 1.1F);
    }
    /** Their next trade: a fifth off everything there, till they've shut the window. */
    private static void trade(ServerPlayer p) {
        if (TOUCHED.isEmpty() || !(p.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu)) return;
        for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(8), v -> v.getTradingPlayer() == p && p.getUUID().equals(TOUCHED.get(v.getUUID())))) {
            TOUCHED.remove(v.getUUID());
            cheaper(v);
            p.sendMerchantOffers(p.containerMenu.containerId, v.getOffers(), v.getVillagerData().getLevel(), v.getVillagerXp(), v.showProgressBar(), v.canRestock());
        }
    }
    static void cheaper(Villager v) { for (MerchantOffer offer : v.getOffers()) offer.addToSpecialPriceDiff(-Math.max(1, (int) Math.floor(offer.getBaseCostA().getCount() * CHEAPER))); }

    // ---- Conga
    static void conga(ServerPlayer p, List<ServerPlayer> line) {
        if (line.size() < 3) return;
        long now = Glimpses.now(p);
        for (ServerPlayer q : line) {
            if (!dancing(q) && MimicryService.isMimic(q)) find(q, CONGA);
            DANCING.put(q.getUUID(), now + 20);
            // Nobody in it gets hungry.
            q.getFoodData().setExhaustion(0);
        }
    }
    static boolean dancing(ServerPlayer p) { return Glimpses.now(p) < DANCING.getOrDefault(p.getUUID(), -1L); }

    // ---- Staring Contest
    static void blinks(ServerPlayer p, EnderMan e) {
        find(p, STARING);
        MimicMoves.sound(p, e.position(), SoundEvents.ENDERMAN_TELEPORT, 1, 1);
        e.setTarget(null);
        for (int i = 0; i < 12 && !e.randomTeleport(e.getX() + (e.getRandom().nextDouble() - .5) * 40, e.getY() + e.getRandom().nextInt(16) - 8, e.getZ() + (e.getRandom().nextDouble() - .5) * 40, true); i++) {}
        Glimpses.gives(p, new Glimpse(e, Seen.STEP, 1), STEPS);
        MimicMoves.tell(p, "mimicry.heroesevolved.blinked", STEPS);
    }

    // ---- Town Crier
    /** A bell has rung. Whoever rang it, that's a thing that can be done. */
    @SubscribeEvent public static void rings(VanillaGameEvent event) {
        if (event.getLevel().isClientSide || !event.getVanillaEvent().is(GameEvent.BLOCK_CHANGE.key()) || !(event.getLevel().getBlockState(net.minecraft.core.BlockPos.containing(event.getEventPosition())).getBlock() instanceof BellBlock) || event.getCause() == null) return;
        Glimpses.did(event.getCause(), Seen.BELL);
    }
    /** They go off like one. Everybody goes indoors, and anything after them shows. */
    static boolean townCrier(ServerPlayer p) {
        find(p, CRIER);
        ServerLevel level = p.serverLevel();
        MimicMoves.pose(p, ArmPose.MIMIC_BELL, 24);
        MimicMoves.show(p, Piece.MIMIC_RINGS, p.position(), p.position(), 12, p, 0);
        MimicMoves.sound(p, p.position(), SoundEvents.BELL_BLOCK, 2, 1);
        long now = level.getGameTime();
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(HEARS), LivingEntity::isAlive)) {
            if (t instanceof Villager v) v.getBrain().setMemory(MemoryModuleType.HEARD_BELL_TIME, now);
            else if (t instanceof net.minecraft.world.entity.monster.Enemy && Casts.foe(p, t)) t.addEffect(new MobEffectInstance(MobEffects.GLOWING, SHOWN, 0, false, false, true));
        }
        Casts.start(new Copies.Later(p, 6, () -> MimicMoves.sound(p, p.position(), SoundEvents.BELL_RESONATE, 1, 1)));
        return true;
    }

    // ---- Yawn
    private static final Set<Integer> IN_BED = new HashSet<>();
    /** Somebody has just got into bed: everybody near who's one of these has seen a yawn. */
    private static void bed(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            if (!level.dimensionType().natural() || level.isDay()) continue;
            for (ServerPlayer p : level.players()) if (MimicryService.isMimic(p) && !p.isSleeping()) for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(12), t -> t != p && (t instanceof Villager || t instanceof ServerPlayer)))
                if (t.isSleeping()) { if (IN_BED.add(t.getId())) Glimpses.did(t, Seen.YAWN); }
            wakes(level);
        }
        IN_BED.removeIf(id -> { for (ServerLevel level : server.getAllLevels()) if (level.getEntity(id) instanceof LivingEntity t && t.isSleeping()) return false; return true; });
    }
    /** It's catching: tonight, half of them in bed will do. */
    static boolean yawn(ServerPlayer p) {
        if (p.level().isDay()) return MimicMoves.refuse(p, "mimicry.heroesevolved.not_tired");
        find(p, YAWN);
        yawned = p.serverLevel().getDayTime() / 24000;
        MimicMoves.pose(p, ArmPose.MIMIC_YAWN, 40);
        MimicMoves.sound(p, p.position(), SoundEvents.VILLAGER_AMBIENT, .8F, .6F);
        for (LivingEntity friend : Casts.friends(p, p.position(), 16, false)) if (friend instanceof ServerPlayer q && !q.isSleeping()) { MimicMoves.pose(q, ArmPose.MIMIC_YAWN, 40); MimicMoves.tell(q, "mimicry.heroesevolved.yawned", p.getDisplayName()); }
        MimicMoves.tell(p, "mimicry.heroesevolved.yawn");
        return true;
    }
    static boolean yawned(ServerLevel level) { return yawned == level.getDayTime() / 24000; }
    private static void wakes(ServerLevel level) {
        if (!yawned(level) || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        List<ServerPlayer> all = level.players().stream().filter(p -> !p.isSpectator()).toList();
        long in = all.stream().filter(ServerPlayer::isSleepingLongEnough).count();
        if (in == 0 || in * 2 < all.size()) return;
        yawned = -1;
        if (level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) {
            long next = level.getDayTime() + 24000;
            level.setDayTime(net.neoforged.neoforge.event.EventHooks.onSleepFinished(level, next - next % 24000, level.getDayTime()));
        }
        for (ServerPlayer p : all) if (p.isSleeping()) p.stopSleepInBed(false, false);
        level.updateSleepingPlayerList();
        if (level.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE) && level.isRaining()) level.setWeatherParameters(ServerLevel.RAIN_DELAY.sample(level.getRandom()), 0, false, false);
    }

    static void forget(ServerPlayer p) {
        CAT.remove(p.getUUID()); WORK.remove(p.getUUID()); STARE.remove(p.getUUID()); DANCING.remove(p.getUUID());
        if (JINXES.containsKey(p.getUUID())) loosen(p);
        CATS.values().removeIf(t -> t.whose == p);
    }
    static void clear() { CAT.clear(); WORK.clear(); STARE.clear(); CATS.clear(); JINXES.clear(); JINXED_UNTIL.clear(); DANCING.clear(); LAST_WORK.clear(); TOUCHED.clear(); IN_BED.clear(); yawned = -1; }
}
