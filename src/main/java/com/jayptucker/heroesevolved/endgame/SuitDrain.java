package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.worn.WornGear;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newworld.Burning;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the End's two bosses take out of armor that runs on stored power (Forge Energy, any mod's), whether it is worn in an
 * armor slot or a bauble's (the user, December 23, 2026: "I need to make sure Sylar really drains people with armor powered
 * by RF ... As the dragon and Sylar"). Until then only Sylar's Siphon took any, off a mark anyone could step out of, and a
 * charger the wearer carried filled the suit again in the same tick.
 * <ul>
 * <li><b>Every blow that reaches someone</b> takes {@link #PER_POINT} of what each worn piece can hold for each point of it,
 * never more than {@link #MOST}. A suit that swallowed the blow whole was reached too: that is what it is worn for, and why
 * landing is not the question ({@link #blow}). A dodged blow takes nothing, and a raised shield keeps most of it off the suit too.</li>
 * <li><b>Nothing fills it back up at once.</b> For {@link #HOLDS} ticks a drained piece keeps no more than the blow left it,
 * whatever charges it: another mod's wireless charger or a battery in the pack is quicker than any fight.</li>
 * </ul>
 * One is kept for each attempt ({@code Encounter.suits}), on the players' own time, not the boss's: stopping him doesn't
 * let a suit fill.
 */
final class SuitDrain {
    /** Of what a piece can hold, what each point of a blow takes, and the most one blow takes: a full suit lasts about six. */
    static final float PER_POINT = 0.0125F, MOST = 0.35F;
    /** Of what it can hold, what each second of a Riftbrand drinks. */
    static final float BRAND = 0.04F;
    /** How long after it was last drained nothing recharges it. */
    static final int HOLDS = 160;
    /** What is left under this much of a full charge goes with the rest. */
    private static final double DREGS = 0.01;
    /** The thread it is drawn out along shows at most this often. */
    private static final int SHOWN = 10;

    /** A drained piece: the most it may hold, and until when. */
    private static final class Held {
        final ItemStack stack;
        int charge, until;
        Held(ItemStack stack) { this.stack = stack; }
    }

    private final EndBattle.Encounter e;
    private final Map<UUID, List<Held>> held = new HashMap<>();
    private final Map<UUID, Integer> shown = new HashMap<>();
    private final Set<String> told = new HashSet<>();
    /** Whom he took out of the air by emptying what held them up, until they land. */
    private final Set<UUID> dropped = new HashSet<>();

    SuitDrain(EndBattle.Encounter e) { this.e = e; }

    // ------------------------------------------------------------------
    // What they wear
    // ------------------------------------------------------------------

    /** What {@code p} is wearing that runs on stored power, charged or not: the armor slots, and what other mods add to them. */
    private static List<ItemStack> running(ServerPlayer p) {
        List<ItemStack> out = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor() && energy(p.getItemBySlot(slot)) != null) out.add(p.getItemBySlot(slot));
        for (ItemStack worn : WornGear.worn(p)) if (energy(worn) != null) out.add(worn);
        return out;
    }

    /** Whether {@code p} wears anything he could take a charge out of. */
    static boolean wears(ServerPlayer p) { return !running(p).isEmpty(); }
    /** Fills every worn piece that lets itself be charged (the console: what a boss took out of it, to be taken again). */
    static void recharge(ServerPlayer p) {
        for (ItemStack stack : running(p)) {
            try {
                IEnergyStorage energy = energy(stack);
                // (Many let only so much in at a time.)
                for (int i = 0; energy != null && i < 4096; i++) if (energy.receiveEnergy(Integer.MAX_VALUE, false) <= 0) break;
            } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't charge {}", stack, broken); }
        }
    }

    /** The same, and only what has any left. */
    static List<ItemStack> powered(ServerPlayer p) {
        List<ItemStack> out = running(p);
        out.removeIf(stack -> stored(stack) <= 0);
        return out;
    }

    private static @Nullable IEnergyStorage energy(ItemStack stack) {
        if (stack.isEmpty()) return null;
        try { return stack.getCapability(Capabilities.EnergyStorage.ITEM); }
        catch (RuntimeException broken) { HeroesEvolved.LOGGER.warn("Couldn't ask {} for its charge", stack, broken); return null; }
    }
    private static int stored(ItemStack stack) {
        IEnergyStorage energy = energy(stack);
        return energy == null ? 0 : energy.getEnergyStored();
    }
    /** All the charge {@code p} is wearing. */
    static long charge(ServerPlayer p) {
        long sum = 0;
        for (ItemStack stack : running(p)) sum += stored(stack);
        return sum;
    }

    // ------------------------------------------------------------------
    // Taking it
    // ------------------------------------------------------------------

    /**
     * One of the boss's blows on {@code p}: {@code dealt} of it meets armor and {@code through} of it doesn't, and it is worth
     * {@code worth} points to whatever powers their suit. Whether any of it hurt them.
     */
    boolean blow(ServerPlayer p, DamageSource body, float dealt, @Nullable DamageSource pierce, float through, float worth) {
        long before = charge(p);
        p.invulnerableTime = 0;
        boolean landed = p.hurt(body, dealt);
        float reached = landed || charge(p) < before ? dealt : 0;
        if (pierce != null && p.isAlive()) {
            long between = charge(p);
            p.invulnerableTime = 0;
            boolean pierced = p.hurt(pierce, through);
            if (pierced || charge(p) < between) reached += through;
            landed |= pierced;
        }
        if (before > 0 && reached > 0 && p.isAlive()) take(p, Math.min(MOST, worth * reached / (dealt + through) * PER_POINT), HOLDS, true);
        return landed;
    }

    /**
     * Takes {@code share} of what each piece {@code p} wears can hold out of it (1 empties them), and keeps it from filling up
     * again for {@code holds} ticks. {@code shows}: whether the charge is seen leaving (a move with a drawing of its own shows that itself).
     */
    void take(ServerPlayer p, double share, int holds, boolean shows) {
        List<ItemStack> suit = powered(p);
        if (suit.isEmpty() || share <= 0) return;
        for (ItemStack stack : suit) {
            try {
                IEnergyStorage energy = energy(stack);
                double left = energy == null || energy.getMaxEnergyStored() <= 0 ? 0 : energy.getEnergyStored() / (double) energy.getMaxEnergyStored() - share;
                Burning.discharge(stack, left < DREGS ? 0 : left);
                hold(p, stack, e.now() + holds);
            } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't drain {}", stack, broken); }
        }
        boolean dragon = e.stage == EndBattle.DRAGON;
        if (shows && e.boss() != null && e.now() - shown.getOrDefault(p.getUUID(), -1000) >= SHOWN) {
            shown.put(p.getUUID(), e.now());
            Vec3 chest = p.position().add(0, 1.1, 0);
            // The Dragon's is the thread its brand drinks along: nothing about it says who it is.
            if (dragon) SetPiecePayload.send(e.level, Piece.END_SEAL_KEY, chest, SealGeometry.chest(e.dragon), 1, p);
            else SetPiecePayload.send(e.level, Piece.ELECTRO_SIPHON, chest, e.boss().position().add(0, 1.3, 0), 1, e.boss());
            e.level.playSound(null, chest.x, chest.y, chest.z, SoundEvents.CONDUIT_DEACTIVATE, SoundSource.HOSTILE, 0.8F, 1.7F);
        }
        if (told.add((dragon ? "seal/" : "sylar/") + p.getUUID())) SylarVoice.narrate(p, dragon ? "endgame.heroesevolved.seal.suit" : "endgame.heroesevolved.sylar.suit");
        if (charge(p) <= 0) SylarVoice.narrate(p, "endgame.heroesevolved.suit.flat");
    }

    /**
     * Leaves {@code keep} of what every piece {@code p} wears has in it now (0 empties them), and nothing recharges them for
     * {@code holds} ticks: his bolt drawing it out a little each tick (FreeEnergy). Whether there was any to take. Whoever
     * was flying on it comes down unhurt.
     */
    boolean drawOut(ServerPlayer p, float keep, int holds) {
        List<ItemStack> suit = powered(p);
        for (ItemStack stack : suit) {
            try {
                IEnergyStorage energy = energy(stack);
                // (Half a unit over, as in tick: never less than what is meant to be left.)
                if (energy != null && energy.getMaxEnergyStored() > 0) Burning.discharge(stack, keep <= 0 ? 0 : (Math.floor(energy.getEnergyStored() * (double) keep) + 0.5) / energy.getMaxEnergyStored());
                hold(p, stack, e.now() + holds);
            } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't draw the charge out of {}", stack, broken); }
        }
        if (!suit.isEmpty() && !p.onGround()) dropped.add(p.getUUID());
        return !suit.isEmpty();
    }

    private void hold(ServerPlayer p, ItemStack stack, int until) {
        List<Held> his = held.computeIfAbsent(p.getUUID(), id -> new ArrayList<>());
        Held h = null;
        for (Held was : his) if (was.stack == stack) h = was;
        if (h == null) his.add(h = new Held(stack));
        h.charge = stored(stack);
        h.until = Math.max(h.until, until);
    }

    /** Nothing he drained of {@code id}'s fills up again for {@code holds} ticks more. */
    void keep(UUID id, int holds) { for (Held h : held.getOrDefault(id, List.of())) h.until = Math.max(h.until, e.now() + holds); }

    /** Every server tick, before anything of the boss's: whatever filled a drained piece since is let out of it again. */
    void tick() {
        dropped.removeIf(id -> {
            ServerPlayer p = e.live(id);
            if (p == null || !p.isAlive()) return true;
            p.resetFallDistance();
            return p.onGround();
        });
        if (held.isEmpty()) return;
        int now = e.now();
        for (List<Held> his : held.values()) his.removeIf(h -> now >= h.until || h.stack.isEmpty());
        held.values().removeIf(List::isEmpty);
        for (List<Held> his : held.values()) for (Held h : his) {
            try {
                IEnergyStorage energy = energy(h.stack);
                if (energy == null) continue;
                // (Half a unit over, so counting it back from a share never loses one.)
                if (energy.getEnergyStored() > h.charge) Burning.discharge(h.stack, h.charge <= 0 ? 0 : (h.charge + 0.5) / energy.getMaxEnergyStored());
                h.charge = Math.min(h.charge, stored(h.stack));
            } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("Couldn't keep {} drained", h.stack, broken); h.until = 0; }
        }
    }

    void clear() { held.clear(); shown.clear(); told.clear(); dropped.clear(); }

    /** For the admin console: how full everyone's powered armor is, and whose can't recharge now. */
    String status(List<ServerPlayer> fighters) {
        List<String> out = new ArrayList<>();
        for (ServerPlayer p : fighters) {
            double most = 0;
            for (ItemStack stack : running(p)) { IEnergyStorage energy = energy(stack); if (energy != null) most += energy.getMaxEnergyStored(); }
            if (most > 0) out.add(String.format(Locale.ROOT, "%s %.0f%%%s", p.getScoreboardName(), charge(p) / most * 100, held.containsKey(p.getUUID()) ? " (held there)" : ""));
        }
        return out.isEmpty() ? "" : "Powered armor: " + String.join(", ", out) + ". ";
    }
}
