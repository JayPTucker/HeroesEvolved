package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.endgame.DeathRehearsal;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.HaltGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The hole's inrush (docs/the-living-seal.md, "His death and the black hole"), for everyone who watched his death's film
 * ({@link LastCut#scene()}): as it takes him they turn from it and fight it, leaning hard away, yanked back a step at a
 * time ({@link HoleGeometry#JOLT_EVERY}), while it tears things out of their packs; then it sweeps them off their feet
 * one after another and hauls them tumbling into its heart, where it holds them ({@link BlackHole#take}). Their film
 * goes on to the island being eaten. What it tears out is gone for good. Beats are {@link HoleGeometry}'s. With Peter or
 * Claire in the scene it takes them first (endgame/Reckoning): the players fight it all through that, and it only begins
 * to drag, tear and sweep them once the two are gone.
 *
 * <p>No two fight it alike ({@link #way}): the wounded limps from it, one lies flat and hangs on by the fingers, one leans
 * away, one digs in on a knee. Whoever can stop time tries to ({@link HaltGeometry}), and it has their power first; then it
 * sweeps them in before anyone else.</p>
 */
public final class Inrush {
    private Inrush() {}

    /** Each one's place in the order it sweeps them in, and how many there are. */
    private static final Map<UUID, Integer> SLOT = new HashMap<>();
    private static int count;
    /** How long it deals with Peter and Claire before it turns on the players (0 with neither there). */
    private static int first;
    /** Who can stop time, if anyone, and when they try to (ticks into the inrush); and who has the blade's shards in them. */
    private static @Nullable UUID holder, wounded;
    /** Who everyone else is standing round as it begins, and is scattered from. */
    private static @Nullable ServerPlayer middle;
    /** Where each of the others was thrown to. */
    private static final Map<UUID, Vec3> SCATTERED = new HashMap<>();
    private static int tries;
    /** When (ticks into the inrush) it tears something out of each one's pack. */
    private static final Map<UUID, int[]> TEARS = new HashMap<>();
    /** Where each was as it swept them off their feet, and the way they swing round it. */
    private static final Map<UUID, Vec3> SWEPT_FROM = new HashMap<>();

    /**
     * Who is who in it: {@code pair}, how long it deals with Peter and Claire first; {@code holder}, who can stop time, and
     * {@code tries}, when they try to; {@code wounded}, who has the shards in them.
     */
    public record Cues(int pair, int tries, @Nullable UUID holder, @Nullable UUID wounded) {
        static final Cues NONE = new Cues(0, 0, null, null);
    }

    /** It opens: everyone in his death's film fights it, in the film's order (the wounded stabber last). */
    static void begin(List<ServerPlayer> scene, RandomSource random) { begin(scene, random, Cues.NONE); }

    /** As above, with whoever can stop time swept in first, on their own. */
    public static void begin(List<ServerPlayer> scene, RandomSource random, Cues cues) {
        forget();
        first = cues.pair;
        tries = cues.tries;
        wounded = cues.wounded;
        List<ServerPlayer> order = new ArrayList<>(scene);
        for (ServerPlayer p : scene) if (p.getUUID().equals(cues.holder)) { holder = cues.holder; order.remove(p); order.addFirst(p); }
        count = order.size();
        for (ServerPlayer p : order) if (p.getUUID().equals(holder != null ? holder : wounded)) middle = p;
        for (int i = 0; i < order.size(); i++) {
            UUID id = order.get(i).getUUID();
            SLOT.put(id, i);
            // None to TEAR_MOST things from each pack, at random times while they fight it.
            int n = random.nextInt(HoleGeometry.TEAR_MOST + 2) - (random.nextInt(4) == 0 ? 1 : 0);
            n = Math.clamp(n, 0, HoleGeometry.TEAR_MOST);
            int[] at = new int[n];
            int span = swept(i) - HoleGeometry.INRUSH_FROM - 16;
            for (int k = 0; k < n; k++) at[k] = HoleGeometry.INRUSH_FROM + 10 + random.nextInt(Math.max(1, span));
            TEARS.put(id, at);
        }
    }

    /** Whether {@code id} fights it as part of his death's film (not drawn round its ring). */
    public static boolean in(UUID id) { return SLOT.containsKey(id); }

    public static void forget() {
        for (UUID id : SLOT.keySet()) BlackHole.whole(id);
        SLOT.clear(); TEARS.clear(); SWEPT_FROM.clear(); count = first = tries = 0; holder = wounded = null; middle = null; SCATTERED.clear();
    }

    private static int swept(int slot) { return HoleGeometry.swept(slot, count, holder != null); }

    /** How {@code id} fights it: the wounded limps from it; of the others, the first hangs on, the next leans, the next digs in, and round again. */
    public static ArmPose way(UUID id) {
        if (id.equals(wounded)) return ArmPose.END_LIMP;
        if (id.equals(holder)) return ArmPose.END_RESIST;
        int slot = SLOT.getOrDefault(id, 0) - (holder != null ? 1 : 0);
        return switch (Math.floorMod(slot, 3)) { case 0 -> ArmPose.END_CLING; case 1 -> ArmPose.END_RESIST; default -> ArmPose.END_DIG_IN; };
    }

    /** Turned from it at {@code at}, fighting it their own way, for {@code ticks}. */
    private static void fight(ServerPlayer p, ServerLevel end, Vec3 core, Vec3 at, int ticks) {
        Vec3 away = LastCutGeometry.facing(core, at, p.getLookAngle());
        EndBattle.place(p, end, at, LastCutGeometry.yaw(away), 14);
        ArmPosePayload.show(p, way(p.getUUID()), ticks);
    }

    /**
     * Where it has {@code p} as it begins: they were all round the wounded one with their hands on them, and the first
     * pull scatters them, along the ring round it that they stand on, each on level ground of their own (or where they were,
     * with none).
     */
    private static Vec3 scattered(ServerPlayer p, ServerLevel end, Vec3 core) {
        if (middle == null || middle == p || middle.level() != end || middle.position().distanceToSqr(p.position()) > HoleGeometry.SCATTER * HoleGeometry.SCATTER * 2) return p.position();
        Vec3 from = middle.position(), rel = new Vec3(from.x - core.x, 0, from.z - core.z), taken = com.jayptucker.heroesevolved.endgame.Reckoning.holding();
        if (rel.lengthSqr() < 1) return p.position();
        for (int step = 1; step <= 8; step++) for (int side = 1; side >= -1; side -= 2) {
            Vec3 out = rel.yRot((float) (side * step * HoleGeometry.SCATTER / rel.length())), at = new Vec3(core.x + out.x, from.y, core.z + out.z);
            Double top = LastCut.top(end, at, from.y + 1.2, from.y - 1.2);
            boolean free = top != null && (taken == null || taken.subtract(at).horizontalDistance() > HoleGeometry.SCATTER && !between(taken, from, at));
            for (Vec3 other : SCATTERED.values()) if (other.subtract(at).horizontalDistance() < HoleGeometry.SCATTER - 1) free = false;
            if (!free) continue;
            at = new Vec3(at.x, top, at.z);
            SCATTERED.put(p.getUUID(), at);
            return at;
        }
        return p.position();
    }

    /** Whether {@code at} is in the way of whoever is at {@code a} seeing {@code b}: the film looks from one to the other as he shouts. */
    private static boolean between(Vec3 a, Vec3 b, Vec3 at) {
        Vec3 line = new Vec3(b.x - a.x, 0, b.z - a.z), to = new Vec3(at.x - a.x, 0, at.z - a.z);
        double along = line.lengthSqr() < 1 ? 0 : net.minecraft.util.Mth.clamp(to.dot(line) / line.lengthSqr(), 0, 1);
        return to.subtract(line.scale(along)).length() < HoleGeometry.IN_THE_WAY;
    }

    /**
     * One tick of the holder's try, {@code t} ticks into it ({@link HaltGeometry}): turned back to it, the hand out, their
     * clock on the ground under them; and it has the power out of them before anything stops.
     */
    private static void halt(ServerPlayer p, ServerLevel end, Vec3 core, int t, int until) {
        if (t == 0) {
            EndBattle.place(p, end, p.position(), LastCutGeometry.yaw(LastCutGeometry.facing(p.position(), core, p.getLookAngle())), -30);
            ArmPosePayload.show(p, ArmPose.END_HALT, until);
        }
        if (t == HaltGeometry.REACH) {
            SetPiecePayload.sendSeeded(end, Piece.END_HALT, core, p.position(), 1, p, 0, p.getId());
            sound(end, p, com.jayptucker.heroesevolved.sounds.ModSounds.TIME_SLOW_START.get(), 1.6F, 1);
        }
        if (t == HaltGeometry.TEAR) BlackHole.tearPower(p, core, HaltGeometry.BREAK - HaltGeometry.TEAR, com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID.getPath());
        if (t == HaltGeometry.BREAK) {
            sound(end, p, SoundEvents.GLASS_BREAK, 1.8F, .5F);
            sound(end, p, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.8F, .6F);
            com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(end, p.position(), 48, .35F, 14);
            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("The black hole has {}'s power before they can stop time", p.getGameProfile().getName());
        }
    }

    private static void sound(ServerLevel end, ServerPlayer p, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        end.playSound(null, p.getX(), p.getY() + 1, p.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** One tick of it on {@code p}, {@code since} ticks after it opened, its heart at {@code core}. */
    public static void tick(ServerPlayer p, ServerLevel end, Vec3 core, int since) {
        Integer slot = SLOT.get(p.getUUID());
        if (slot == null) return;
        p.fallDistance = 0;
        Vec3 mid = p.position().add(0, p.getBbHeight() / 2, 0);
        int sweep = swept(slot);
        // On their feet against it: nobody flies out of it, or hangs in the air bracing.
        LastCut.down(p);
        if (since < HoleGeometry.INRUSH_FROM) return;
        // (Ticks into the inrush: until it sweeps them, and through the holder's try.)
        int into = since - HoleGeometry.INRUSH_FROM, swept = first + sweep - HoleGeometry.INRUSH_FROM, t = into - tries;
        boolean holds = p.getUUID().equals(holder);
        // They are left on their knees until it is done with Peter and Claire; with little time after that, until it has them.
        int again = Math.max(tries + HaltGeometry.TICKS, first);
        if (swept - again < 2 * LastCutMotion.LIMP) again = swept;
        if (into == 0) fight(p, end, core, scattered(p, end, core), holds ? tries : swept + 4);
        if (holds && t >= 0 && into < again) halt(p, end, core, t, again - tries + 4);
        if (holds && into == again && again < swept) fight(p, end, core, p.position(), swept - again + 4);
        // The wounded gets a step away from it for every step it drags them back.
        if (into < swept && way(p.getUUID()) == ArmPose.END_LIMP && !(holds && t >= 0 && into < again)) {
            int step = (int) ((into - (holds && into >= again ? again : 0) - LastCutMotion.BRACED) % LastCutMotion.LIMP);
            if (step == 9 || step == 0 && into < first) shove(p, core, step == 9 ? -HoleGeometry.LIMPED : HoleGeometry.LIMPED);
        }
        // It tears their power out of them, until it takes them: once it is done with Peter and Claire, and has the holder's.
        int torn = holder == null ? first : Math.max(first, tries + HaltGeometry.BREAK);
        if (into == torn && !holds) BlackHole.tearPower(p, core, swept + HoleGeometry.SWEEP_TICKS - torn);
        // Peter and Claire first.
        since -= first;
        if (since < HoleGeometry.INRUSH_FROM) return;
        if (since < sweep) {
            int jolts = since - HoleGeometry.INRUSH_FROM - (int) LastCutMotion.BRACED;
            // Yanked back toward it, a step at a time (not through the try: the clock stays under them).
            if (jolts >= 0 && jolts % HoleGeometry.JOLT_EVERY == 0 && !(holds && t >= 0 && t < HaltGeometry.BREAK)) shove(p, core, HoleGeometry.JOLT);
            int[] tears = TEARS.get(p.getUUID());
            if (tears != null) for (int at : tears) if (at == since) tear(p, end, core);
            return;
        }
        if (since == sweep) {
            SWEPT_FROM.put(p.getUUID(), p.position());
            ArmPosePayload.show(p, ArmPose.END_SWEPT, HoleGeometry.SWEEP_TICKS + 20);
            end.playSound(null, p.getX(), p.getY() + 1, p.getZ(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.4F, .5F);
            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("The black hole sweeps {} off their feet", p.getGameProfile().getName());
        }
        Vec3 from = SWEPT_FROM.getOrDefault(p.getUUID(), p.position());
        float k = (since - sweep + 1) / (float) HoleGeometry.SWEEP_TICKS;
        if (k >= 1 || mid.distanceTo(core) <= HoleGeometry.CORE) {
            // (Only shown to them, from the console: it ends here, and nothing holds them.)
            if (DeathRehearsal.showing(p)) DeathRehearsal.taken(p); else BlackHole.take(p, "sylar", true);
            return;
        }
        // Along a block's flight into the heart, faster and faster, swinging round it.
        Vec3 next = HoleGeometry.sweep(from, core, k, (slot & 1) == 0 ? 1 : -1);
        Vec3 v = next.subtract(p.position());
        if (v.length() > 3.5) v = v.normalize().scale(3.5);
        p.setDeltaMovement(v);
        p.hurtMarked = true;
    }

    /** {@code p} is moved along the ground toward it (away below 0), never to under where it hangs (the exit portal is there). */
    private static void shove(ServerPlayer p, Vec3 core, double speed) {
        Vec3 flat = new Vec3(core.x - p.getX(), 0, core.z - p.getZ());
        if (speed > 0 && flat.length() <= HoleGeometry.JOLT_NEAREST || flat.lengthSqr() < 1e-4) return;
        Vec3 v = flat.normalize().scale(speed);
        p.setDeltaMovement(v.x, Math.max(p.getDeltaMovement().y, .05), v.z);
        p.hurtMarked = true;
    }

    /** It tears one thing out of {@code p}'s pack (never what they wear, never the one-of-a-kind or what was just won). */
    public static void tear(ServerPlayer p, ServerLevel end, @Nullable Vec3 core) {
        // No hole, nothing to tear toward (a set piece with no target can't be sent over the network).
        if (core == null) return;
        Inventory inv = p.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (i >= Inventory.INVENTORY_SIZE && i != Inventory.SLOT_OFFHAND) continue;
            if (tearable(inv.getItem(i))) slots.add(i);
        }
        if (slots.isEmpty()) return;
        int slot = slots.get(p.getRandom().nextInt(slots.size()));
        ItemStack stack = inv.getItem(slot);
        if (DeathRehearsal.showing(p)) p.connection.send(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(-2, 0, slot, ItemStack.EMPTY));
        else {
            inv.setItem(slot, ItemStack.EMPTY);
            p.inventoryMenu.broadcastChanges();
        }
        Vec3 from = p.position().add(0, 1.0, 0);
        SetPiecePayload.sendSeeded(end, Piece.END_HOLE_ITEM, from, core, 1, null, 0, BuiltInRegistries.ITEM.getId(stack.getItem()));
        end.playSound(null, from.x, from.y, from.z, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1, .4F);
        com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.info("The black hole tears {} x{} out of {}'s pack", stack.getItem(), stack.getCount(),
                p.getGameProfile().getName());
    }

    /**
     * Whether {@code stack} can be lost to the ending at all: what the hole may tear out of a pack, and what the fall into
     * the new world may burn (newworld/Burning). Never the one-of-a-kind, the book, Guynorman's photograph (the man in it is
     * over there, and nobody is given a second), or what was just won.
     */
    public static boolean tearable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return !com.jayptucker.heroesevolved.item.Relics.is(stack) && !stack.is(ModItems.HIRO_SWORD_SHARDS.get())
                && !stack.is(ModItems.ACTIVATING_EVOLUTION.get()) && !stack.is(ModItems.INHERITANCE_CORE.get())
                && !com.jayptucker.heroesevolved.story.bunker.BunkerLogs.isPhoto(stack)
                && !stack.is(ModItems.ANCHOR_OF_RETURN.get()) && !stack.is(ModItems.MUSIC_DISC_INHERITANCE.get()) && !stack.is(Items.DRAGON_EGG);
    }
}
