package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Guardians answer calls (December 2026). When a village calls for help against something a guardian can fight (a
 * renegade, a raid) and nobody has ended it within {@link #HEARD_TICKS}, up to {@link #MOST} guardians of other villages
 * within {@link #RANGE} blocks set out: the band says
 * who is coming, they walk while anyone watches, and while nobody does they cover the road at {@link #PACE} blocks a
 * second (twice that if they fly or run fast) and come in from the edge of the troubled village, {@link #EDGE} blocks
 * out. There they fight whatever their gift answers (their own {@code GiftedMob}); when the call ends they go home.
 * <p>
 * So every guardian a player makes (an overload calmed, a renegade brought back, a prisoner freed, refugees walked in)
 * keeps paying back: the next village in trouble nearby has help on the way.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class CallAnswers {
    /** How far a guardian hears a call; at most this many answer one; they look for calls this often. */
    public static final int RANGE = 256, MOST = 2, EVERY = 100;
    /** A call goes out this long before guardians elsewhere set out for it (half a minute: the nearest help first). */
    public static final int HEARD_TICKS = 600;
    /** A guardian whose home is this near the calling bell is that village's own, not an answer. */
    public static final double SAME = 48;
    /** Unwatched, they cover the road at this many blocks a second (flyers and speedsters twice that)... */
    public static final double PACE = 5;
    /** ...but never in under this many ticks, and come in this far from the bell. */
    public static final int LEAST_TICKS = 400;
    public static final double EDGE = 28;
    /** Calls a guardian can answer: troubles its gift can fight. */
    static final Set<EmergencyBand.Trouble> ANSWERED = EnumSet.of(EmergencyBand.Trouble.RENEGADE, EmergencyBand.Trouble.RAID);

    private static final class Answer {
        final Villager guardian;
        final EmergencyBand.Call call;
        long arriveAt;
        boolean arrived;
        Answer(Villager guardian, EmergencyBand.Call call, long arriveAt) {
            this.guardian = guardian; this.call = call; this.arriveAt = arriveAt;
        }
    }

    private static final Map<UUID, Answer> ANSWERING = new HashMap<>();

    private CallAnswers() {}

    /** Is {@code v} on their way to (or at) another village's call? */
    public static boolean answering(Villager v) {
        Answer a = ANSWERING.get(v.getUUID());
        return a != null && a.guardian == v;
    }

    /** Has {@code v} reached the village they answered? */
    public static boolean arrived(Villager v) {
        Answer a = ANSWERING.get(v.getUUID());
        return a != null && a.guardian == v && a.arrived;
    }

    /** How many guardians are answering calls anywhere. */
    public static int answering() { return ANSWERING.size(); }

    /** How many are answering {@code call}. */
    public static int answering(EmergencyBand.Call call) {
        int n = 0;
        for (Answer a : ANSWERING.values()) if (a.call == call) n++;
        return n;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        if (now % EVERY == 0)
            for (EmergencyBand.Call call : EmergencyBand.all())
                if (call.level().getServer() == event.getServer() && call.age() >= HEARD_TICKS) recruit(call, v -> true);
        if (now % 20 != 0 || ANSWERING.isEmpty()) return;
        for (Answer a : List.copyOf(ANSWERING.values())) if (a.guardian.getServer() == event.getServer()) tick(a);
    }

    /**
     * Guardians of other villages in reach of {@code call} (of those {@code who} allows) set out for it, nearest first,
     * until {@link #MOST} are coming. How many set out.
     */
    public static int recruit(EmergencyBand.Call call, java.util.function.Predicate<Villager> who) {
        if (!ANSWERED.contains(call.trouble()) || !EmergencyBand.live(call)) return 0;
        ServerLevel level = call.level();
        int room = MOST - answering(call);
        if (room <= 0) return 0;
        Vec3 bell = Vec3.atCenterOf(call.at());
        List<Villager> ready = new ArrayList<>();
        for (GiftedMob g : GiftedMobs.all()) {
            if (!(g.mob() instanceof Villager v) || v.level() != level || !v.isAlive() || v.isRemoved() || v.isBaby()) continue;
            Gift gift = g.gift();
            if (gift.evil() || gift.origin() != Gift.Origin.GUARDIAN || gift.home() == null || answering(v)) continue;
            if (gift.home().distSqr(call.at()) <= SAME * SAME || v.distanceToSqr(bell) > (double) RANGE * RANGE) continue;
            if (v.getTags().contains(com.jayptucker.heroesevolved.company.CompanyOps.PRISONER_TAG)
                    || v.getTags().contains(com.jayptucker.heroesevolved.travel.Travellers.TAG)
                    || v.getTags().contains(GiftedWork.COURIER_TAG) || !who.test(v)) continue;
            ready.add(v);
        }
        ready.sort(Comparator.comparingDouble(v -> v.distanceToSqr(bell)));
        int sent = 0;
        for (Villager v : ready) {
            if (sent >= room) break;
            set(v, call);
            sent++;
        }
        return sent;
    }

    private static void set(Villager v, EmergencyBand.Call call) {
        ServerLevel level = call.level();
        Gift gift = Gift.read(v);
        double pace = PACE * (fast(gift) ? 2 : 1);
        long travel = Math.max(LEAST_TICKS, Math.round(Math.sqrt(v.distanceToSqr(Vec3.atCenterOf(call.at()))) / pace * 20));
        ANSWERING.put(v.getUUID(), new Answer(v, call, level.getGameTime() + travel));
        if (v.isSleeping()) v.stopSleeping();
        String name = gift != null ? gift.name() : "A guardian";
        String home = gift != null && gift.home() != null && level.hasChunkAt(gift.home()) ? VillageMemory.name(level, gift.home()) : null;
        String to = call.place() != null ? call.place() : "the village calling";
        Shouts.say(level, v, "They need help at " + to + "! I'm going!", 80);
        Component line = Component.literal("On the band: " + name + (home != null ? ", " + home + "'s guardian," : "")
                + " heard the call and is on the way to " + to + ".").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC);
        for (ServerPlayer p : EmergencyBand.hearing(call)) p.sendSystemMessage(line);
        HeroesEvolved.LOGGER.info("{} answers the call at {} ({} ticks away)", name, call.at(), travel);
    }

    /** A flyer or a speedster covers the road twice as fast. */
    static boolean fast(Gift gift) {
        return gift != null && (gift.power().equals(ModAbilities.FLIGHT_ID) || gift.power().equals(ModAbilities.SUPERSPEED_ID));
    }

    private static void tick(Answer a) {
        Villager v = a.guardian;
        if (v.isRemoved() || !v.isAlive() || !EmergencyBand.live(a.call)) { done(a); return; }
        ServerLevel level = a.call.level();
        Vec3 bell = Vec3.atCenterOf(a.call.at());
        double d = Math.sqrt(v.distanceToSqr(bell));
        if (!a.arrived && d <= EDGE + 4) arrive(a);
        if (a.arrived) {
            // Stay by the trouble; their gift fights whatever comes near (GiftedMob).
            GiftedMob g = GiftedMobs.of(v);
            if (d > 12 && (g == null || !g.casting())) walk(v, bell, .7F);
            return;
        }
        if (GiftedWork.seen(level, v, 64)) { walk(v, bell, .7F); return; }
        if (level.getGameTime() < a.arriveAt) return;
        // Unwatched and their time on the road is up: they come in from the edge, on the side they came from.
        Vec3 from = v.position().subtract(bell).multiply(1, 0, 1);
        from = from.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : from.normalize();
        Vec3 edge = com.jayptucker.heroesevolved.company.CompanyOps.ground(level, bell.x + from.x * EDGE, bell.z + from.z * EDGE, bell.y);
        if (!level.isPositionEntityTicking(BlockPos.containing(edge))) return;
        v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        v.getNavigation().stop();
        v.teleportTo(edge.x, edge.y, edge.z);
        arrive(a);
    }

    private static void arrive(Answer a) {
        a.arrived = true;
        Villager v = a.guardian;
        ServerLevel level = a.call.level();
        Gift gift = Gift.read(v);
        String name = gift != null ? gift.name() : "A guardian";
        Shouts.say(level, v, "I heard the call! Where are they?", 80);
        Component line = Component.literal(name + " came to help.").withStyle(ChatFormatting.GREEN);
        for (ServerPlayer p : level.players())
            if (!p.isSpectator() && p.distanceToSqr(v) <= 96 * 96) p.sendSystemMessage(line);
    }

    /** The call is over (or they are gone): they go home, by the way any guardian far from home does ({@code GiftedWork}). */
    private static void done(Answer a) {
        ANSWERING.remove(a.guardian.getUUID());
        Villager v = a.guardian;
        if (v.isAlive() && !v.isRemoved() && a.arrived) Shouts.say(a.call.level(), v, "That's that. Home, then.", 60);
    }

    private static void walk(Villager v, Vec3 to, float speed) {
        v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, speed, 2));
    }

    /** Their time on the road is up now (tests, previews). */
    public static void hurry(Villager v) {
        Answer a = ANSWERING.get(v.getUUID());
        if (a != null) a.arriveAt = v.level().getGameTime();
    }

    /** Forgets every answer (admin, tests); the guardians go home. */
    public static int clear() {
        int n = ANSWERING.size();
        ANSWERING.clear();
        return n;
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { ANSWERING.clear(); }
}
