package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Chorus (Empathic Mimicry, the Mirror branch's signature): everybody they remember, stood round them for six seconds, each the way that somebody
 * stands (at least three: the easiest fill any gaps). Every {@link #FIRE} ticks the next one goes to the nearest foe within 16 blocks and does what they
 * do, for 2 + tier/2 and a touch of their own power. When it's over, or on a second press, they all go together (2 + tier/4 each). And if a friend makes a
 * move while they're there, the whole ring does it: that's their last word. {@code MimicArt.chorus} draws the ring (packed in the seed, five bits
 * each), and each that goes is a {@link Piece#MIMIC_ONE}, the same as All Together's.
 */
public final class Chorus {
    public static final String ID = "chorus";
    public static final int HOLD = 120, FIRE = 20, RESEND = 20, MAX_VOICES = 5;
    public static final double RANGE = 16;
    private static final List<String> EASIEST = List.of("flight", "telekinesis", "radiation", "electrokinesis", "pyrokinesis", "cryokinesis");

    private Chorus() {}

    /** Everybody in it: each power they remember (not their own), and the easiest till there are three. */
    static List<String> voices(ServerPlayer p) {
        List<String> out = new ArrayList<>();
        for (ResourceLocation power : MimicryService.memory(p).powers()) {
            String path = power.getPath();
            if (!path.equals("empathic_mimicry") && !out.contains(path) && out.size() < MAX_VOICES) out.add(path);
        }
        for (String easy : EASIEST) if (out.size() < 3 && !out.contains(easy)) out.add(easy);
        return out;
    }

    /** The voices packed for the art: five bits each, the count in the top three. */
    static int pack(List<String> voices) {
        int n = Math.min(voices.size(), MAX_VOICES), packed = n << 27;
        for (int i = 0; i < n; i++) packed |= (MimicColors.index(voices.get(i)) & 31) << (i * 5);
        return packed;
    }

    public static boolean canUse(ServerPlayer p) { return true; }

    public static boolean activate(ServerPlayer p, int tier) {
        Run run = new Run(p, tier, voices(p));
        if (!Signatures.start(ID, run)) return false;
        run.show();
        ArmPosePayload.show(p, ArmPose.MIMIC_EVERYONE, 26);
        run.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.4F, 1.2F);
        run.level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1, 1.6F);
        p.displayClientMessage(Component.translatable("mimicry.heroesevolved.chorus").withStyle(ChatFormatting.GOLD), true);
        return true;
    }

    static final class Run extends Signatures.Run {
        final List<String> voices;
        int next, fired;

        Run(ServerPlayer player, int tier, List<String> voices) { super(player, tier); this.voices = voices; }

        void show() {
            SetPiecePayload.sendSeeded(level, Piece.MIMIC_CHORUS, player.position(), player.position().add(0, 1, 0), voices.size(), player, 0, pack(voices));
        }

        @Override protected boolean tick() {
            if (age % RESEND == 0 && age < HOLD) show();
            if (age % FIRE == 0 && age < HOLD) {
                List<LivingEntity> foes = Signatures.foes(player, player.getEyePosition(), RANGE, true);
                if (!foes.isEmpty()) {
                    sing(voices.get(next % voices.size()), foes.getFirst(), 2 + tier / 2F);
                    next++;
                }
            }
            if (age >= HOLD) { finale(); return false; }
            return true;
        }

        @Override protected boolean press() {
            finale();
            Signatures.end(ID, player);
            return true;
        }

        /** Every voice at once: one bolt each at the nearest foes. */
        void finale() {
            List<LivingEntity> foes = Signatures.foes(player, player.getEyePosition(), RANGE, true);
            if (!foes.isEmpty()) for (int i = 0; i < voices.size(); i++) sing(voices.get(i), foes.get(i % foes.size()), 2 + tier / 4F);
            level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 1.2F, 1.4F);
            ArmPosePayload.show(player, ArmPose.MIMIC_AT_ONCE, 16);
        }

        /** A friend's done something: everybody here does it, in that somebody's colour, and that's the last of them. */
        private void does(Glimpse g) {
            List<LivingEntity> foes = Signatures.foes(player, player.getEyePosition(), RANGE, true);
            LivingEntity first = foes.isEmpty() ? null : foes.getFirst();
            finale();
            Signatures.end(ID, player);
            Copies.play(player, g, com.jayptucker.heroesevolved.newpower.Press.TAP, first, 1, Math.min(20, g.heldFor()));
        }

        /** One voice speaks: a bolt in its colour, and a touch of its power. */
        void sing(String power, LivingEntity foe, float damage) {
            int which = fired++, stood = voices.indexOf(power);
            Vec3 from = MimicGeometry.ring(player.position(), stood, voices.size(), level.getGameTime());
            Vec3 back = from.subtract(foe.position()).multiply(1, 0, 1);
            Vec3 to = foe.position().add(back.lengthSqr() < .01 ? new Vec3(1, 0, 0) : back.normalize().scale(foe.getBbWidth() * .5 + .9));
            SetPiecePayload.sendSeeded(level, Piece.MIMIC_ONE, from, to, 1 + MimicColors.index(power), player, 0, which % 16 | foe.getId() << 4);
            com.jayptucker.heroesevolved.newpower.Casts.start(new Copies.Later(player, MimicGeometry.ALL_GETS_THERE, () -> {
                if (!foe.isAlive() || foe.level() != level) return;
                Signatures.hit(foe, PowerDamage.of(player), damage);
                touch(player, power, foe, damage, which);
                level.playSound(null, foe.blockPosition(), SoundEvents.AMETHYST_CLUSTER_HIT, SoundSource.PLAYERS, 1.2F, .8F + which * .07F % .8F);
            }));
        }
    }

    /** {@code p} has just seen somebody do something. */
    static void saw(ServerPlayer p, Glimpse g) {
        Run run = Signatures.get(ID, p);
        if (run != null && run.age > 5 && !g.copied && g.who instanceof ServerPlayer friend && MimicMoves.friend(p, friend)) run.does(g);
    }

    /**
     * A touch of a borrowed power on a foe an empath has just struck: fire burns, cold slows, radiation sickens, a far
     * hand (or Geokinesis, or Flight) shoves it away, and lightning jumps to one foe close by for half of {@code damage}. Other
     * powers add nothing. Shared by every voice of a Chorus and by Borrowed Strike ({@code MimicSkills}); {@code seed}
     * tells a jump's bolt apart from the rest.
     */
    public static void touch(ServerPlayer player, String power, LivingEntity foe, float damage, int seed) {
        if (power == null || !foe.isAlive()) return;
        switch (power) {
            case "pyrokinesis" -> foe.igniteForSeconds(3);
            case "cryokinesis" -> foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, true), player);
            case "radiation" -> com.jayptucker.heroesevolved.radiation.RadiationService.irradiate(foe, player, 1, 80);
            case "telekinesis", "phasing", "flight" -> {
                Vec3 out = foe.position().subtract(player.position()).multiply(1, 0, 1);
                if (out.lengthSqr() > 1e-4) Signatures.fling(foe, out.normalize().scale(.8).add(0, .3, 0));
            }
            case "electrokinesis" -> {
                for (LivingEntity near : Signatures.foes(player, foe.getBoundingBox().getCenter(), 4, true)) {
                    if (near == foe) continue;
                    SetPiecePayload.sendSeeded(player.serverLevel(), Piece.MIMIC_VOICE, foe.getBoundingBox().getCenter(), near.getBoundingBox().getCenter(),
                            MimicColors.index(power), null, 0, seed + 100);
                    Signatures.hit(near, PowerDamage.of(player), damage * .5F);
                    break;
                }
            }
            default -> { }
        }
    }

    /** For tests: how many bolts this caster's Chorus has sung (-1 when none is running). */
    public static int fired(ServerPlayer p) {
        Run run = Signatures.get(ID, p);
        return run == null ? -1 : run.fired;
    }

    /** For tests: the voices a Chorus would sing. */
    public static List<String> voicesOf(ServerPlayer p) { return voices(p); }
}
