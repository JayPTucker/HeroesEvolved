package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everybody they remember, as threads at their chest, and Everyone I've Met. Copying and being in step fill the glow; when it's full, Copy
 * That and Feel together, and for eight seconds whatever anybody does near them, they do as well, a heartbeat after, one a second. Then it all goes
 * quiet: they can't be anybody and they can't copy anything, for four seconds and one more for each they stayed past eight.
 */
public final class MetEveryone extends Reserve {
    public static final MetEveryone MET = new MetEveryone();
    /** How long it's free, the longest it can go on, how long it's quiet after, how near it reaches, and how far apart what it copies comes. */
    public static final int SAFE = 160, MOST = 400, QUIET = 80, APART = 20, HEARTBEAT = 6;
    public static final double NEAR = 16;
    /** What the drawing's told besides: bit 0 that it's gone quiet, then five bits for each power they carry (its colour), then that the first's who they're being. */
    public static final int QUIET_FLAG = 0, CARRIED = 4, BEING_FLAG = 1 + CARRIED * 5;
    private static final Map<UUID, Long> COPIED = new HashMap<>();

    private MetEveryone() { super(ModAbilities.MIMICRY_ID); }

    @Override public boolean authorized(ServerPlayer p) { return MimicryService.isMimic(p); }
    @Override public double capacity(ServerPlayer p) { return Math.max(1, MimicryService.slots(p, MimicMoves.level(p))); }
    @Override protected double income(ServerPlayer p, Pool pool) { pool.amount = Math.min(capacity(p), MimicryService.memory(p).slots().size()); return 0; }
    @Override protected int flags(ServerPlayer p) {
        // Whether it's gone quiet; the powers they carry, five bits each, whoever they're being first; and whether they're being anybody.
        List<ResourceLocation> powers = new java.util.ArrayList<>(MimicryService.memory(p).powers());
        ResourceLocation being = MimicryService.channel(p);
        if (being != null && powers.remove(being)) powers.addFirst(being);
        int out = (spent(p) ? 1 << QUIET_FLAG : 0) | (being != null ? 1 << BEING_FLAG : 0);
        for (int i = 0; i < Math.min(CARRIED, powers.size()); i++) out |= (MimicColors.index(powers.get(i).getPath()) & 31) << 1 + i * 5;
        return out;
    }
    /** The colour's index of the {@code i}th power in what the client was told. */
    public static int carried(int flags, int i) { return flags >> 1 + i * 5 & 31; }
    static boolean quiet(ServerPlayer p) { return MET.spent(p); }
    /** Something it was fed by: {@code share} of the glow. */
    static void did(ServerPlayer p, double share) { if (MET.authorized(p)) { MET.glow(p, share); MET.sync(p, false); } }

    @Override protected int safeTicks(ServerPlayer p) { return SAFE; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return QUIET + Math.max(0, held - SAFE); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        if (!MimicryService.themselves(p)) MimicryService.beYourself(p);
        MimicMoves.pose(p, ArmPose.MIMIC_EVERYONE, 26);
        MimicMoves.show(p, Piece.MIMIC_EVERYONE, p.position(), p.position().add(MimicMoves.forward(p)), 1, p, 0);
        MimicMoves.sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, 1, 1.5F);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .8F);
        MimicMoves.say(p, "mimicry.heroesevolved.everyone");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (now(p) - pool.surgeAt >= MOST) endSurge(p);
        // Everybody can hear it's going on too long.
        else if (over > 0 && over % 20 == 0) MimicMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, 1 + over / 300F);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        // Whoever they'd chosen to be in the meantime, they're only them now.
        if (MimicryService.isMimic(p) && !MimicryService.themselves(p)) MimicryService.beYourself(p);
        MimicMoves.pose(p, ArmPose.MIMIC_QUIET, 40);
        MimicMoves.show(p, Piece.MIMIC_QUIET, p.position(), p.position(), spentTicks(p, held) / 20.0, p, 0);
        MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 1, .6F);
        MimicMoves.say(p, "mimicry.heroesevolved.only_you");
        MimicryService.sync(p);
    }

    /** Somebody's done something. If they've everybody in them, they do it too, a heartbeat later, at whoever's nearest. */
    static void saw(ServerPlayer p, Glimpse g) {
        if (!MET.surging(p) || g.copied || g.who.distanceToSqr(p) > NEAR * NEAR) return;
        long now = now(p);
        if (now - COPIED.getOrDefault(p.getUUID(), -1000L) < APART) return;
        COPIED.put(p.getUUID(), now);
        com.jayptucker.heroesevolved.newpower.Casts.start(new Copies.Later(p, HEARTBEAT, () -> {
            LivingEntity foe = MimicMoves.nearestFoe(p, p.position(), NEAR);
            Copies.play(p, g, Press.TAP, foe, 1, Math.min(20, g.heldFor()));
        }));
    }
    @Override public void forget(ServerPlayer p) { COPIED.remove(p.getUUID()); super.forget(p); }
}
