package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.dampener.DampenerGeometry;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.events.Ringlight;
import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.ore.Gift;
import com.jayptucker.heroesevolved.ore.Gifts;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A whole charged set of Eclipse armour carries an Eclipse of its own (the user, December 25, 2026: "a toggle to disable anyone
 * with abilities around them, except themselves"). Switched on, no power answers within {@link #REACH} blocks but the wearer's:
 * players and mobs, friends too, as in the real thing. {@code dampener/Dampening} asks {@link #covers}, so everything a
 * dampener's field stops, this stops.
 *
 * <p>It burns a Corona every {@link #EVERY} ticks, and only while there is a power there for it to hold. It goes out by itself with
 * the last of the chestplate's Corona, or when a piece comes off.
 *
 * <p><b>A boss shakes it off:</b> held for as long as a dampener round would hold it, then not again for {@link #SHAKEN}, whoever
 * wears the armour. A dampener has to be powered and stood somewhere, and a boss walks out of it; this one walks after him, and
 * would have won every fight by being worn.
 *
 * <p><b>With a Ringfire Core in the chestplate</b> ({@code ore/Gift.RINGFIRE}) its Eclipse is a ring of fire, as one in five in the sky
 * is: nobody's power goes quiet, and the wearer and every friend in reach are ringlit ({@code events/Ringlight}). It strengthens the
 * wearer whether anybody is there or not, so it always burns, and faster: a Corona every {@link #RING_EVERY} ticks.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Totality {
    public static final double REACH = 16;
    /** Ticks a Corona lasts while it holds somebody: a full set holds for five minutes. */
    public static final int EVERY = 60;
    /** The same for a ring of fire, which burns for as long as it is on: a full set carries one for a minute and forty seconds. */
    public static final int RING_EVERY = 20;
    /** How long a ring of fire's strength stays on a friend who has walked out of it, in ticks. */
    public static final int RING_LASTS = 60;
    /** How long it holds a boss, and how long before it can again, in ticks. */
    public static final int HOLDS = DampenerGeometry.ROUND_TICKS, SHAKEN = 600;
    /** How often its drawing is told again, for whoever has just come near. */
    private static final int TELLS = 40, LOOKS = 5;

    /** One wearer's, on: how many ticks it has held somebody since the last Corona, whose powers it holds now, and since when it is on. */
    private static final class Held { int burnt; long begun; boolean ring; Set<LivingEntity> bodies = Set.of(); }

    private static final Map<ServerPlayer, Held> ON = new LinkedHashMap<>();
    /** When each boss was last caught in one. */
    private static final Map<LivingEntity, Long> BOSSES = new WeakHashMap<>();

    private Totality() {}

    // ------------------------------------------------------------------ the questions

    /** All four pieces worn, and Corona in the chestplate. */
    public static boolean ready(LivingEntity wearer) {
        return whole(wearer) && EclipseArmour.charge(wearer.getItemBySlot(EquipmentSlot.CHEST)) > 0;
    }

    private static boolean whole(LivingEntity wearer) { return EclipseArmour.capacity(wearer) >= EclipseArmour.SET; }

    public static boolean on(ServerPlayer wearer) { return ON.containsKey(wearer); }

    /** Whether {@code wearer}'s Eclipse is a ring of fire: what is in their chestplate says. */
    public static boolean ring(LivingEntity wearer) { return Gifts.core(wearer) == Gift.RINGFIRE; }

    /** How many powers {@code wearer}'s is holding now; how many friends it strengthens, if it is a ring of fire. */
    public static int holding(ServerPlayer wearer) { Held held = ON.get(wearer); return held == null ? 0 : held.bodies.size(); }

    /** Whether {@code entity} stands in somebody else's, and it holds them. */
    public static boolean covers(Entity entity) { return by(entity) != null; }

    /** Whose Totality holds {@code entity}'s power, or null. */
    public static ServerPlayer by(Entity entity) {
        if (ON.isEmpty() || entity == null || entity.level().isClientSide()) return null;
        for (ServerPlayer wearer : ON.keySet())
            if (wearer != entity && !ON.get(wearer).ring && reaches(wearer, entity) && (!(entity instanceof LivingEntity body) || !MasteryService.boss(body) || caught(body))) return wearer;
        return null;
    }

    private static boolean reaches(ServerPlayer wearer, Entity entity) {
        return wearer.level() == entity.level() && wearer.isAlive() && !wearer.isRemoved() && !wearer.isSpectator()
                && wearer.distanceToSqr(entity) <= REACH * REACH && ready(wearer) && !Fields.parts(wearer.level(), wearer.position(), entity.position());
    }

    /** Ticks since a boss was last caught in one, or -1 if it never was. Sylar's copies are all him. */
    private static long since(LivingEntity boss) {
        Long caught = BOSSES.get(himself(boss));
        return caught == null ? -1 : boss.level().getGameTime() - caught;
    }

    /** Whether a boss is still in the time it takes to shake one off. */
    private static boolean caught(LivingEntity boss) { long since = since(boss); return since >= 0 && since < HOLDS; }

    private static LivingEntity himself(LivingEntity boss) { return boss instanceof SylarEntity sylar ? EndBattle.himself(sylar) : boss; }

    /** Whether {@code body} has a power for it to hold. */
    static boolean gifted(LivingEntity body) {
        return body instanceof ServerPlayer player ? !player.isSpectator() && BossLocks.gifted(player)
                : body instanceof SylarEntity || body instanceof CompanionEntity || GiftedMobs.of(body) != null;
    }

    // ------------------------------------------------------------------ on and off

    /** The key: on, off, or why not. */
    public static void toggle(ServerPlayer wearer) {
        if (on(wearer)) { off(wearer, "off"); return; }
        if (!EclipseArmour.wearing(wearer) || wearer.isSpectator() || !wearer.isAlive()) return;
        if (!ready(wearer)) { say(wearer, whole(wearer) ? "empty" : "pieces", ChatFormatting.GRAY); return; }
        Held held = new Held();
        held.begun = wearer.serverLevel().getGameTime();
        held.ring = ring(wearer);
        ON.put(wearer, held);
        look(wearer, held);
        draw(wearer, held.ring ? Piece.RINGFIRE : Piece.TOTALITY);
        say(wearer, held.ring ? "ring.on" : "on", ChatFormatting.GOLD);
        sound(wearer, true);
    }

    /** It goes out. {@code why} is what the wearer is told, or null for nothing. */
    public static void off(ServerPlayer wearer, String why) {
        Held held = ON.remove(wearer);
        if (held == null) return;
        draw(wearer, held.ring ? Piece.RINGFIRE_ENDS : Piece.TOTALITY_ENDS);
        sound(wearer, false);
        if (why != null) say(wearer, held.ring ? "ring." + why : why, ChatFormatting.GRAY);
    }

    private static void say(ServerPlayer wearer, String key, ChatFormatting colour, Object... with) {
        wearer.displayClientMessage(Component.translatable("totality.heroesevolved." + key, with).withStyle(colour), true);
    }

    private static void draw(ServerPlayer wearer, Piece piece) {
        SetPiecePayload.sendSeeded(wearer.serverLevel(), piece, wearer.position(), wearer.position(), (float) REACH, wearer, 0, wearer.getId());
    }

    private static void sound(ServerPlayer wearer, boolean on) {
        ServerLevel level = wearer.serverLevel();
        level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), on ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2F, on ? .55F : 1.5F);
        level.playSound(null, wearer.getX(), wearer.getY(), wearer.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2F, on ? .5F : 1.2F);
    }

    // ------------------------------------------------------------------ each tick

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) { tick(); }

    public static void tick() {
        if (ON.isEmpty()) return;
        for (ServerPlayer wearer : List.copyOf(ON.keySet())) {
            Held held = ON.get(wearer);
            if (wearer.isRemoved() || !wearer.isAlive() || wearer.isSpectator()) { off(wearer, null); continue; }
            if (!ready(wearer)) { off(wearer, whole(wearer) ? "spent" : "pieces"); continue; }
            // Its core was changed: the one that was on goes out, and the key brings on the other.
            if (held.ring != ring(wearer)) { off(wearer, "off"); continue; }
            long age = wearer.serverLevel().getGameTime() - held.begun;
            if (age % LOOKS == 0) look(wearer, held);
            if ((held.ring || !held.bodies.isEmpty()) && ++held.burnt >= (held.ring ? RING_EVERY : EVERY)) { held.burnt = 0; EclipseArmour.drain(wearer, 1); }
            if (age % TELLS == 0) draw(wearer, held.ring ? Piece.RINGFIRE : Piece.TOTALITY);
        }
    }

    /**
     * Whose powers it holds now, each told as it takes theirs. A boss who has just come into one, or been let be for long enough, is
     * caught; one who has had his time shakes it off.
     */
    private static void look(ServerPlayer wearer, Held held) {
        ServerLevel level = wearer.serverLevel();
        Set<LivingEntity> now = new HashSet<>();
        if (held.ring) {
            Ringlight.light(wearer, RING_LASTS);
            for (ServerPlayer friend : level.players()) {
                if (friend == wearer || !friend.isAlive() || friend.isSpectator() || !Allies.allied(wearer, friend) || wearer.distanceToSqr(friend) > REACH * REACH
                        || Fields.parts(level, wearer.position(), friend.position())) continue;
                Ringlight.light(friend, RING_LASTS);
                now.add(friend);
            }
            held.bodies = now;
            return;
        }
        for (LivingEntity body : level.getEntitiesOfClass(LivingEntity.class, wearer.getBoundingBox().inflate(REACH), b -> b != wearer && b.isAlive() && gifted(b))) {
            if (wearer.distanceToSqr(body) > REACH * REACH || Fields.parts(level, wearer.position(), body.position())) continue;
            if (MasteryService.boss(body)) {
                long since = since(body);
                if (since < 0 || since >= HOLDS + SHAKEN) BOSSES.put(himself(body), level.getGameTime());
                else if (since >= HOLDS) {
                    if (held.bodies.contains(body)) say(wearer, "shaken", ChatFormatting.RED, body.getDisplayName());
                    continue;
                }
            }
            now.add(body);
            if (body instanceof ServerPlayer player && !held.bodies.contains(player)) say(player, "taken", ChatFormatting.GRAY, wearer.getDisplayName());
        }
        held.bodies = now;
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { if (event.getEntity() instanceof ServerPlayer player) off(player, null); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { clear(); }

    public static void clear() { ON.clear(); BOSSES.clear(); }
}
