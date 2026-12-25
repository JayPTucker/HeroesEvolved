package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Blows that come late. Whoever is open is out of step with the world, so what they throw lands {@link #LATE} ticks after they
 * threw it, and only if there is still somebody there. Read the Vibe after a dodge does it to one foe's next blow
 * ({@link #hang}), and Second Sight to every blow at the viber from a foe whose beat they have. Meanwhile it hangs in the air,
 * drawn, where it is going to land. Stepping out of the way is all it takes.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Late {
    static final int LATE = 12, HUNG = 100;
    /** How far from where they stood the struck one must be when it lands for it to miss. */
    static final double MISS = 1.4;

    private record Blow(LivingEntity from, LivingEntity at, Vec3 stood, DamageSource source, float amount, long lands) {}
    private record Hang(ServerPlayer owner, LivingEntity foe, long until) {}
    private static final List<Blow> BLOWS = new ArrayList<>();
    private static final Map<UUID, Hang> HANGS = new HashMap<>();
    private static boolean landing;

    private Late() {}

    /** The next blow this foe throws will hang, whoever it is thrown at. */
    static void hang(ServerPlayer p, LivingEntity foe) { HANGS.put(foe.getUUID(), new Hang(p, foe, p.level().getGameTime() + HUNG)); }
    static boolean hung(LivingEntity foe) { return HANGS.containsKey(foe.getUUID()); }
    static boolean coming(LivingEntity victim) { return BLOWS.stream().anyMatch(b -> b.at == victim); }

    /** First of all: a dodge, a guard or armour meets it when it lands, not when it is thrown. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void thrown(LivingIncomingDamageEvent event) {
        if (landing || event.isCanceled() || !(event.getSource().getEntity() instanceof LivingEntity from) || event.getSource().getDirectEntity() != from
                || from == event.getEntity() || Beats.boss(from) || from.level().isClientSide()) return;
        LivingEntity at = event.getEntity();
        ServerPlayer by = by(from, at);
        if (by == null || casting(from)) return;
        event.setCanceled(true);
        HANGS.remove(from.getUUID());
        BLOWS.add(new Blow(from, at, at.position(), event.getSource(), event.getAmount(), at.level().getGameTime() + LATE));
        VibeMoves.show(by, Piece.VIBE_LATE, from.getEyePosition().subtract(0, .3, 0), at.getBoundingBox().getCenter(), LATE, from);
        VibeMoves.sound(by, at.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .6F);
    }
    /** A player's power striking through the shared engine is no swing of the arm. */
    private static boolean casting(LivingEntity from) { return from instanceof ServerPlayer && com.jayptucker.heroesevolved.combat.StyleHits.dealing(); }

    /** Whose doing it is that this blow comes late, or null if it doesn't. */
    private static ServerPlayer by(LivingEntity from, LivingEntity at) {
        Hang hang = HANGS.get(from.getUUID());
        if (hang != null && hang.foe == from) return hang.owner;
        ServerPlayer owner = Beats.owner(from);
        if (owner == null) return null;
        return Beats.open(from) || at == owner && VibeMoves.has(owner, "second_sight") ? owner : null;
    }

    static void tick(MinecraftServer server) {
        HANGS.values().removeIf(h -> !h.foe.isAlive() || h.foe.level().getGameTime() > h.until);
        for (Blow b : List.copyOf(BLOWS)) {
            if (b.at.level().getServer() != server || b.at.level().getGameTime() < b.lands) continue;
            BLOWS.remove(b);
            if (!b.at.isAlive() || !b.from.isAlive() || b.at.level() != b.from.level() || b.at.position().distanceToSqr(b.stood) > MISS * MISS) continue;
            landing = true;
            try { b.at.hurt(b.source, b.amount); } finally { landing = false; }
        }
    }
    static void forget(ServerPlayer p) { BLOWS.removeIf(b -> b.at == p); HANGS.values().removeIf(h -> h.owner == p); }
    static void clear() { BLOWS.clear(); HANGS.clear(); }
}
