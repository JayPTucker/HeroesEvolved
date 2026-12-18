package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * What players bring from other mods, and what a boss does back. The user's rule of December 18, 2026: bosses scale
 * with "the amount of hearts they have", with modded swords "so strong that the wither fight is easy", and with "items
 * that negate potion effects such as wither". Every boss (the Wither, the Living Seal, and Sylar in his Collection, the
 * frozen city and the End) asks this one class:
 * <ul>
 *     <li>{@link #unstoppable}: only {@code /kill} and the void ({@link #ENDS_BOSSES}) end a boss, a lock target, a story
 *     actor or a fight's knockdown outright. Another mod's damage type tagged {@code bypasses_invulnerability} ("true
 *     damage") goes through the caps like any other blow.</li>
 *     <li>{@link #hearts}: a boss's blows grow with the square root of the target's maximum health over 20, up to
 *     {@link #HEARTS_MAX}, so extra hearts buy time, not safety.</li>
 *     <li>{@link Read#plainCap}: plain weapons ({@link BossLocks#plain}) whose damage keeps running past the boss's
 *     per-second cap tighten the caps on plain blows, for the rest of the attempt, down to {@link #PLAIN_TIGHTEST}.
 *     A weapon from another mod lengthens the fight instead of ending it; powers keep the listed caps.</li>
 *     <li>{@link Read#afflict}: an effect a fighter refuses (an item that blocks it or strips it at once) is answered:
 *     the boss deals its harm another way, and a fighter who refuses {@link #PROOF_REFUSALS} times is effect-proof for
 *     the attempt (the Wither throws them more brood).</li>
 * </ul>
 */
public final class BossGear {
    /** The damage types that end a boss outright: {@code /kill} and the void. A modpack can add to it. */
    public static final TagKey<DamageType> ENDS_BOSSES = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "ends_bosses"));

    /** The most a boss's blows grow for a big health pool (reached at 125 maximum health). */
    public static final float HEARTS_MAX = 2.5F;

    /** Plain blows are measured over this many ticks, and never over fewer than {@link #PLAIN_MIN_TICKS}. */
    public static final int PLAIN_WINDOW = 200, PLAIN_MIN_TICKS = 100, PLAIN_HITS = 4;
    /** Each doubling past the per-second cap tightens plain blows' caps by this much, down to {@link #PLAIN_TIGHTEST}. */
    public static final float PLAIN_STEP = .5F, PLAIN_TIGHTEST = .5F;

    /** An effect gone this soon after it was given was stripped; this many refusals make a fighter effect-proof. */
    public static final int REFUSE_TICKS = 2, PROOF_REFUSALS = 2;

    private BossGear() {}

    /** {@code /kill} or the void: the only damage that skips a boss's caps and protections. */
    public static boolean unstoppable(DamageSource source) { return source.is(ENDS_BOSSES); }

    /** How much harder a boss's blows land on a player for their maximum health: 1 at 20 or less, and for anything else. */
    public static float hearts(LivingEntity target) {
        if (!(target instanceof net.minecraft.world.entity.player.Player)) return 1;
        return (float) Math.clamp(Math.sqrt(Math.max(1, target.getMaxHealth()) / 20.0), 1, HEARTS_MAX);
    }

    /**
     * What plain blows' caps become when the party's plain damage runs at {@code overflow} times the boss's per-second
     * cap: unchanged at once or less, then {@link #PLAIN_STEP} tighter for each doubling, never under {@link #PLAIN_TIGHTEST}.
     */
    public static float capFor(float overflow) {
        if (!(overflow > 1)) return 1;
        double log2 = Math.log(overflow) / Math.log(2);
        return (float) Math.max(PLAIN_TIGHTEST, 1 / (1 + PLAIN_STEP * log2));
    }

    /** One boss's read of one attempt: kept by the boss, cleared when the attempt starts again. */
    public static final class Read {
        private final ArrayDeque<float[]> plain = new ArrayDeque<>();
        private float plainCap = 1, overflow;
        private final Map<UUID, Integer> refusals = new HashMap<>();
        private final List<Pending> pending = new ArrayList<>();

        private record Pending(LivingEntity target, Holder<MobEffect> effect, int at, Runnable refused) {}

        /**
         * A plain blow of {@code raw} (after the boss's own reductions, before its caps), against a boss whose listed
         * per-second cap is {@code budget}. Once the party's plain damage has run past that budget, plain blows' caps
         * tighten ({@link #capFor}) and never loosen during the attempt.
         */
        public void plainBlow(int clock, float raw, float budget) {
            if (!(raw > 0) || !(budget > 0) || !Float.isFinite(raw)) return;
            plain.addLast(new float[]{clock, raw});
            while (!plain.isEmpty() && clock - plain.peekFirst()[0] >= PLAIN_WINDOW) plain.removeFirst();
            if (plain.size() < PLAIN_HITS) return;
            float sum = 0;
            for (float[] blow : plain) sum += blow[1];
            float seconds = Math.max(PLAIN_MIN_TICKS, clock - plain.peekFirst()[0]) / 20F;
            overflow = Math.max(overflow, sum / (seconds * budget));
            plainCap = Math.min(plainCap, capFor(overflow));
        }

        /** What plain blows' caps are now (1 as listed, down to {@link #PLAIN_TIGHTEST}). */
        public float plainCap() { return plainCap; }

        /** Plain blows have run past its caps this attempt. */
        public boolean overgeared() { return plainCap < .99F; }

        /** The cap fraction a blow from {@code source} meets: the listed one, or tighter for a plain one. */
        public float cap(DamageSource source) { return BossLocks.plain(source) ? plainCap : 1; }

        /**
         * Gives {@code effect} to {@code target}. If they refuse it, now or by stripping it within {@link #REFUSE_TICKS}
         * (read on {@link #tick}), {@code refused} runs once, so the boss can deal its harm another way.
         * Returns whether the effect took for now.
         */
        public boolean afflict(LivingEntity target, MobEffectInstance effect, int clock, Runnable refused) {
            Holder<MobEffect> kind = effect.getEffect();
            target.addEffect(effect);
            Pending entry = new Pending(target, kind, clock, refused);
            if (!target.hasEffect(kind)) { refuse(entry); return false; }
            pending.add(entry);
            return true;
        }

        /** Every tick of the fight: finds the effects stripped since they were given. */
        public void tick(int clock) {
            if (pending.isEmpty()) return;
            List<Pending> stripped = new ArrayList<>();
            for (Pending entry : List.copyOf(pending)) {
                boolean gone = entry.target.isRemoved() || !entry.target.isAlive();
                if (!gone && !entry.target.hasEffect(entry.effect)) stripped.add(entry);
                if (gone || !entry.target.hasEffect(entry.effect) || clock - entry.at >= REFUSE_TICKS) pending.remove(entry);
            }
            for (Pending entry : stripped) refuse(entry);
        }

        private void refuse(Pending entry) {
            refusals.merge(entry.target.getUUID(), 1, Integer::sum);
            entry.refused.run();
        }

        /** {@code entity} has refused the boss's effects often enough to count as effect-proof. */
        public boolean proof(Entity entity) { return refusals.getOrDefault(entity.getUUID(), 0) >= PROOF_REFUSALS; }

        /** How many of {@code fighters} are effect-proof. */
        public int proofCount(Iterable<? extends Entity> fighters) {
            int n = 0;
            for (Entity e : fighters) if (proof(e)) n++;
            return n;
        }

        /** Forgets the attempt: caps as listed, nobody effect-proof. */
        public void reset() {
            plain.clear();
            plainCap = 1;
            overflow = 0;
            refusals.clear();
            pending.clear();
        }

        /** One line for the admin console. */
        public String describe(Iterable<? extends Entity> fighters) {
            int proof = proofCount(fighters);
            if (!overgeared() && proof == 0) return "Gear: as listed. ";
            return (overgeared() ? String.format(Locale.ROOT, "Gear: plain weapons ran %.1fx past its caps, so theirs are x%.2f. ", overflow, plainCap)
                    : "Gear: ") + (proof > 0 ? proof + " effect-proof fighter(s). " : "");
        }
    }
}
