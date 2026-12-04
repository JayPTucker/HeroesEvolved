package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.story.night.NightThreeBunker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.List;

/**
 * Odessa's people in the stasis pods. On the Last Day, those who made it down under Primatech are sealed in the pods
 * nobody else was given ({@code story/prologue/LastDayShelter}). A hundred and three years later, in the bunker under
 * spawn, about half of the hall's pods no sleeper has woken in still hold them ({@link #keeps}): frosted over, head bowed,
 * under a red nameplate, deceased, cause unknown. The other half failed, and stand wrecked and empty.
 * <p>
 * A sleeper is one of Odessa's people ({@link CivilianEntity}, never a villager) with no will (no AI, so it never moves,
 * falls or is pushed), never hurt, silent, and tagged so it is found again and never spoken to. No event counts, picks or
 * moves one ({@link com.jayptucker.heroesevolved.village.Villagers#inStasis}). The present's bodies are kept in step with
 * who has a pod ({@link #present}): a new sleeper's pod is emptied and made whole, and a villager an older world sealed
 * in one is swapped for a person.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PodSleepers {
    /** On every body in a pod, of the past or the present. */
    public static final String TAG = "heroesevolved_pod_sleeper";
    /** The names on the nameplates, by pod: the same in the past and the present. Original, ordinary names. */
    private static final String[] NAMES = {"M. ALVAREZ", "D. KOWALSKI", "J. PRUITT", "L. HAYES", "T. NGUYEN", "R. OKAFOR",
            "S. BAKER", "K. FOSTER", "A. REYES", "B. COLLINS", "E. WARD", "G. MORENO", "H. PATEL", "C. BENNET", "N. BRANDT"};

    private PodSleepers() {}

    /** Who was sealed in pod {@code index}, as their nameplate gives it. */
    public static String name(int index) { return NAMES[Math.floorMod(index, NAMES.length)]; }

    /** The tag naming the pod a sleeper is in. */
    private static String podTag(int index) { return TAG + "_" + index; }

    /** The hall pods anyone could be sealed in: every one but Claire's. */
    public static boolean hallPod(int index) { return index >= 0 && index < BunkerLayout.HALL_PODS && index != NightThreeBunker.CLAIRE; }

    /**
     * Whether pod {@code index} of the bunker at {@code origin} still holds someone, if nobody has claimed it: about half
     * of each wall's pods, a different half in each world, the same one every time in this one.
     */
    public static boolean keeps(BlockPos origin, int index) {
        if (!hallPod(index)) return false;
        int first = index < BunkerLayout.HALL_PODS / 2 ? 0 : BunkerLayout.HALL_PODS / 2;
        List<Integer> wall = new java.util.ArrayList<>();
        for (int i = first; i < first + BunkerLayout.HALL_PODS / 2; i++) if (hallPod(i)) wall.add(i);
        wall.sort(java.util.Comparator.comparingInt(i -> mix(origin, i)));
        return wall.indexOf(index) < (wall.size() + 1) / 2;
    }

    /** How pod {@code index} failed, if it did. */
    private static CryoChamberBlock.Condition wreck(BlockPos origin, int index) {
        return (mix(origin, index + 100) & 1) == 0 ? CryoChamberBlock.Condition.SHATTERED : CryoChamberBlock.Condition.SPRUNG;
    }

    private static int mix(BlockPos origin, int index) {
        long h = (origin.asLong() ^ index * 0x9E3779B97F4A7C15L) * 0xBF58476D1CE4E5B9L;
        return (int) (h ^ h >>> 31);
    }

    /** The space inside pod {@code base}. */
    private static AABB inside(BlockPos base) { return new AABB(base).expandTowards(0, 1, 0).deflate(0.05); }

    /** Whoever is sealed in the pod at {@code base} (none if its chunk's entities aren't loaded); a villager only in older worlds. */
    public static List<Mob> in(ServerLevel level, BlockPos base) {
        return level.getEntitiesOfClass(Mob.class, inside(base), v -> v.getTags().contains(TAG));
    }

    /** Whether someone is sealed in the pod at {@code base}. */
    public static boolean occupied(ServerLevel level, BlockPos base) { return !in(level, base).isEmpty(); }

    /**
     * Seals {@code body} in pod {@code index} of the bunker at {@code origin}: on the pod's floor (its feet in the base
     * plate), facing out of the glass, a little smaller, still for good; {@code dead}, its head bowed. The pod shuts on it.
     */
    public static void seal(ServerLevel level, BlockPos origin, BunkerLayout layout, int index, CivilianEntity body, boolean dead) {
        BlockPos base = origin.offset(layout.podOffset(index));
        Direction facing = layout.podFacing(index);
        float yaw = CryoChamberBlock.yaw(facing);
        body.stopRiding();
        body.ejectPassengers();
        body.setPose(net.minecraft.world.entity.Pose.STANDING);
        body.stopWalking();
        body.stopLooking();
        body.setNoAi(true);
        body.setInvulnerable(true);
        body.setSilent(true);
        body.setPersistenceRequired();
        body.child(false);
        Vec3 at = Vec3.atBottomCenterOf(base);
        body.moveTo(at.x, at.y, at.z, yaw, dead ? 38 : 0);
        body.setYHeadRot(yaw);
        body.setYBodyRot(yaw);
        body.setDeltaMovement(Vec3.ZERO);
        body.addTag(TAG);
        body.addTag(podTag(index));
        if (level.getBlockState(base).getBlock() instanceof CryoChamberBlock) CryoChamberBlock.setOpen(level, base, false);
    }

    /** A new body for pod {@code index}: one of Odessa's people in everyday clothes, not a child, the same look every time. */
    public static CivilianEntity body(ServerLevel level, int index) {
        return CivilianEntity.create(level, Math.floorMod(index * 7 + 3, CivilianEntity.LOOKS));
    }

    /**
     * The bunker under spawn, a hundred and three years on. Of the hall pods nobody has a claim on, those that {@link #keeps
     * keep} their sleeper hold a frosted body under a red nameplate, and the rest stand wrecked and empty; a pod that is
     * someone's is whole and holds nobody else. Only where the pod's chunk and its entities are loaded, so a body is never
     * put in twice. Run every second while the bunker is built, which also brings older worlds' full halls round to this.
     */
    public static void present(ServerLevel level, BunkerData data) {
        if (!data.built) return;
        BunkerLayout layout = data.layout();
        for (int i = 0; i < BunkerLayout.HALL_PODS; i++) {
            if (!hallPod(i)) continue;
            BlockPos base = data.origin.offset(layout.podOffset(i));
            if (!level.isLoaded(base) || !level.areEntitiesLoaded(ChunkPos.asLong(base))) continue;
            if (!(level.getBlockState(base).getBlock() instanceof CryoChamberBlock)) continue;
            List<Mob> there = new java.util.ArrayList<>(in(level, base));
            // An older world's villager in the pod: the person it stood for takes its place.
            there.removeIf(body -> {
                if (!(body instanceof Villager)) return false;
                body.discard();
                return true;
            });
            if (data.pods.containsValue(i)) {
                // Someone's pod: theirs, whole, and nobody else in it.
                there.forEach(Entity::discard);
                CryoChamberBlock.setCondition(level, base, CryoChamberBlock.Condition.SOUND);
                continue;
            }
            if (i == data.guynorman) {
                // Guynorman's (the Last Day's neighbour): he woke first and pushed it open himself, long ago. Nobody in it,
                // the door sprung, and his name still on it.
                there.forEach(Entity::discard);
                CryoChamberBlock.setOpen(level, base, true);
                CryoChamberBlock.setCondition(level, base, CryoChamberBlock.Condition.SPRUNG);
                guynormanPlate(level, data, layout, i);
                continue;
            }
            if (!keeps(data.origin, i)) {
                // This one failed, long ago: nobody in it, its door no longer shutting on anything.
                there.forEach(Entity::discard);
                CryoChamberBlock.setOpen(level, base, true);
                CryoChamberBlock.setCondition(level, base, wreck(data.origin, i));
                plate(level, data, layout, i, "POD BREACHED", "NO REMAINS");
                continue;
            }
            if (there.isEmpty()) {
                CivilianEntity body = body(level, i);
                if (body == null) continue;
                seal(level, data.origin, layout, i, body, true);
                if (!level.addFreshEntity(body)) continue;
            } else {
                if (there.size() > 1) there.subList(1, there.size()).forEach(Entity::discard);
                still(there.getFirst());
            }
            CryoChamberBlock.setOpen(level, base, false);
            CryoChamberBlock.setCondition(level, base, CryoChamberBlock.Condition.FROSTED);
            // Its plate says so, whenever it doesn't yet: a plate whose chunk wasn't loaded when the body was put in (or
            // one a waking relabelled before the pod was given back) is caught up here.
            plate(level, data, layout, i, "DECEASED", "CAUSE UNKNOWN");
        }
    }

    /** Whatever reached a body saved before they were out of every event's reach: no flames, and no gift to wake. */
    private static void still(Mob body) {
        body.clearFire();
        if (body instanceof Villager villager && com.jayptucker.heroesevolved.mimicry.GiftedVillagers.gift(villager) != null)
            com.jayptucker.heroesevolved.mimicry.GiftedVillagers.give(villager, null);
    }

    /** Pod {@code index}'s nameplate in the present, if it doesn't already say {@code state}. */
    private static void plate(ServerLevel level, BunkerData data, BunkerLayout layout, int index, String state, String detail) {
        BlockPos cell = layout.podSign(index);
        if (cell == null) return;
        BlockPos pos = data.origin.offset(cell);
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) return;
        var text = sign.getFrontText();
        if (text.getMessage(2, false).getString().equals(state) && text.getMessage(1, false).getString().equals(name(index))) return;
        BunkerBuilder.signPod(level, data.origin, layout, index, DyeColor.RED,
                String.format("SUBJECT %02d", index + 1), name(index), state, detail);
    }

    /** Guynorman's nameplate in the present: his name, and that it was opened from inside. */
    private static void guynormanPlate(ServerLevel level, BunkerData data, BunkerLayout layout, int index) {
        BlockPos cell = layout.podSign(index);
        if (cell == null) return;
        BlockPos pos = data.origin.offset(cell);
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) return;
        if (sign.getFrontText().getMessage(1, false).getString().equals(GUYNORMAN)) return;
        BunkerBuilder.signPod(level, data.origin, layout, index, DyeColor.GREEN, String.format("SUBJECT %02d", index + 1), GUYNORMAN,
                "OPENED FROM", "INSIDE");
    }

    /** Guynorman's name on his plate, as the Last Day's pod had it. */
    public static final String GUYNORMAN = "GUYNORMAN";

    /** Empties pod {@code index} of the bunker under spawn for the sleeper who has just been given it, and makes it whole. */
    public static void clear(ServerLevel level, BunkerData data, int index) {
        BlockPos base = data.origin.offset(data.layout().podOffset(index));
        if (!level.isLoaded(base)) return;
        in(level, base).forEach(Entity::discard);
        CryoChamberBlock.setCondition(level, base, CryoChamberBlock.Condition.SOUND);
    }

    /** Nothing lingers on a body in stasis: no potion, poison, glow or radiation an event would put on it. */
    @SubscribeEvent
    public static void noEffects(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable event) {
        if (com.jayptucker.heroesevolved.village.Villagers.inStasis(event.getEntity()))
            event.setResult(net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    /** Nor does lightning make a witch of one. */
    @SubscribeEvent
    public static void noChange(net.neoforged.neoforge.event.entity.living.LivingConversionEvent.Pre event) {
        if (com.jayptucker.heroesevolved.village.Villagers.inStasis(event.getEntity())) event.setCanceled(true);
    }

    /** Nobody trades with, or leads off, the dead (or the sleeping). */
    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!event.getTarget().getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void interactAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!event.getTarget().getTags().contains(TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }
}
