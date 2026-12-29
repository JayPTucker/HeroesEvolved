package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Empathic Mimicry's own five keys, for when they're being themselves ({@link MimicryService#themselves}): whatever they see done, they can
 * do. Copy That is {@link Copies}, Feel is {@link Feels}, In Step is {@link Alongside}, Likewise is {@link Likewise} and All Together is
 * {@link Everybody}. While they're being somebody the same keys are that somebody's.
 */
public final class MimicMoves {
    public enum Move {
        COPY("mimicry_copy_that", AbilitySlot.PRIMARY, 1), FEEL("mimicry_feel", AbilitySlot.SECONDARY, 1), STEP("mimicry_in_step", AbilitySlot.TERTIARY, 2),
        LIKEWISE("mimicry_likewise", AbilitySlot.QUATERNARY, 3), ALL("mimicry_all_together", AbilitySlot.QUINARY, 4);
        public final String key;
        final AbilitySlot slot;
        final int tier;
        Move(String key, AbilitySlot slot, int tier) { this.key = key; this.slot = slot; this.tier = tier; }
    }
    private MimicMoves() {}

    /** What each asks before {@code tools/balance.py} has its say. */
    private static final int[] ENERGY = {8, 12, 16, 22, 40}, COOLDOWN = {10, 40, 100, 160, 300};
    private static final Map<AbilitySlot, AbilityAction> ACTIONS = new EnumMap<>(AbilitySlot.class);
    static {
        for (Move move : Move.values()) {
            var action = SimpleAction.builder(move.key, move.tier).canUse(c -> canUse(c, move)).activate(c -> press(c.player(), move, Press.of(c.player())))
                    .followUp(c -> followUp(c, move)).release(c -> release(c.player(), move));
            ACTIONS.put(move.slot, move == Move.COPY ? new CopyThat(action.build()) : action.cost(() -> ENERGY[move.ordinal()], () -> COOLDOWN[move.ordinal()]).build());
        }
    }
    public static Map<AbilitySlot, AbilityAction> actions() { return ACTIONS; }
    static AbilityAction on(AbilitySlot slot) { return ACTIONS.get(slot); }

    /** Copy That costs whatever they're about to copy costs (or a push), and the copied move waits on its own ({@link Copies}). */
    private record CopyThat(AbilityAction does) implements AbilityAction {
        @Override public com.jayptucker.heroesevolved.ability.AbilityActionDefinition definition() { return does.definition(); }
        @Override public boolean canUse(AbilityUseContext c) { return does.canUse(c); }
        @Override public com.jayptucker.heroesevolved.ability.AbilityActivationResult activate(AbilityUseContext c) { return does.activate(c); }
        @Override public boolean followUp(AbilityUseContext c) { return does.followUp(c); }
        @Override public void release(AbilityUseContext c) { does.release(c); }
        @Override public int energyCost(int powerLevel) { return Copies.PUSH_COST; }
        @Override public int energyCost(AbilityUseContext c) { return Copies.cost(c.player()); }
        @Override public int cooldownTicks(int powerLevel) { return COOLDOWN[0]; }
    }

    static boolean mine(ServerPlayer p) { return !p.isSpectator() && PowerRules.canAct(p) && MimicryService.isMimic(p); }
    public static int level(ServerPlayer p) { return PlayerProgressionService.getPowerLevel(p); }
    public static int tier(ServerPlayer p) { return Math.max(1, PlayerProgressionService.getLevel(p)); }

    // ---- The keys
    private static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p)) return false;
        if (MetEveryone.quiet(p)) { pose(p, ArmPose.MIMIC_NOTHING, 14); return refuse(p, "mimicry.heroesevolved.quiet"); }
        if (MimicHidden.jinxed(p)) return refuse(p, "mimicry.heroesevolved.jinxed");
        Press how = Press.of(p);
        return switch (move) {
            case COPY -> Copies.can(p, how);
            case FEEL -> Feels.can(p, how);
            case STEP -> Alongside.can(p, how);
            case LIKEWISE -> Likewise.can(p, how);
            case ALL -> Everybody.can(p, how);
        };
    }
    /** Free, before any cooldown: marks the key as down, starts and ends Everyone I've Met, and presses again on what's already going. */
    private static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.COPY && Press.held(p, Move.FEEL.key) || move == Move.FEEL && Press.held(p, Move.COPY.key)) {
            if (MetEveryone.MET.surging(p)) return p.getServer().overworld().getGameTime() - MetEveryone.MET.pool(p).surgeAt >= MetEveryone.SAFE && MetEveryone.MET.endSurge(p);
            if (MetEveryone.MET.ready(p) && mine(p)) return MetEveryone.MET.surge(p, false);
        }
        if (!mine(p)) return false;
        return switch (move) {
            case COPY -> Copies.again(p);
            case LIKEWISE -> Likewise.again(p);
            default -> false;
        };
    }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case COPY -> Copies.press(p, how);
            case FEEL -> Feels.press(p, how);
            case STEP -> Alongside.press(p, how);
            case LIKEWISE -> Likewise.press(p, how);
            case ALL -> Everybody.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.MIMICRY_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) {
        Press.up(p, move.key);
        if (move == Move.COPY) Copies.release(p);
    }
    /** The keys are about to be somebody else's: none of them's down any more. */
    static void letGo(ServerPlayer p) { for (Move move : Move.values()) release(p, move); }

    // ---- What they share
    static boolean refuse(ServerPlayer p, String why, Object... with) { say(p, why, with); return false; }
    static void say(ServerPlayer p, String line, Object... with) { PowerFeedback.say(p, Component.translatable(line, with)); }
    /** Good news, over the hotbar. */
    static void tell(ServerPlayer p, String line, Object... with) { p.displayClientMessage(Component.translatable(line, with).withStyle(net.minecraft.ChatFormatting.GOLD), true); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void sound(Entity by, Vec3 at, SoundEvent sound, float volume, float pitch) { by.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(Entity by, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) {
        if (by.level() instanceof net.minecraft.server.level.ServerLevel level) SetPiecePayload.sendSeeded(level, piece, from, to, (float) scale, bound, 0, seed);
    }
    /** For this pair of eyes only. */
    static void privately(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) {
        if (p.connection != null) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new SetPiecePayload(piece.ordinal(), from, to, (float) scale, bound == null ? -1 : bound.getId(), seed, 0));
    }
    static Vec3 chest(Entity e) { return e.position().add(0, e.getBbHeight() * .62, 0); }
    static Vec3 forward(LivingEntity p) { return Vec3.directionFromRotation(0, p.getYRot()); }

    /** Whoever they're looking at, friend or foe or neither: anybody it's possible to stand opposite. */
    static LivingEntity lookedAt(ServerPlayer p, double range, Predicate<LivingEntity> wanted) {
        return Targeting.livingEntityInRange(p, range, ClipContext.Fluid.NONE, t -> t != p && t.isAlive() && !t.isSpectator() && !(t instanceof net.minecraft.world.entity.decoration.ArmorStand) && wanted.test(t));
    }
    static boolean friend(ServerPlayer p, LivingEntity t) { return t != p && Allies.allied(p, t); }
    static LivingEntity nearestFoe(ServerPlayer p, Vec3 at, double range) {
        return Casts.boss(p) ? null : com.jayptucker.heroesevolved.combat.StyleHits.foes(p, at, range).stream().filter(t -> com.jayptucker.heroesevolved.combat.StyleHits.exposed(p, p.getEyePosition(), Casts.centre(t)))
                .min(Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).orElse(null);
    }
    static LivingEntity nearestFriend(ServerPlayer p, double range) {
        return Casts.friends(p, p.position(), range, false).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
    /** Whether they could see it done: not in the dark, not round a corner, and not somebody who's hidden. */
    static boolean sees(ServerPlayer p, Entity who) {
        if (who == p || who.isInvisibleTo(p) || who.isSpectator() || p.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)) return false;
        if (who instanceof ServerPlayer other && com.jayptucker.heroesevolved.invisibility.InvisibilityService.isUnseen(other) && !Allies.allied(p, other)) return false;
        if (!who.isCurrentlyGlowing() && !who.isOnFire() && p.level().getMaxLocalRawBrightness(who.blockPosition().above()) < MimicGeometry.DARK && who.distanceToSqr(p) > 25) return false;
        return com.jayptucker.heroesevolved.combat.StyleHits.exposed(p, p.getEyePosition(), who.getEyePosition()) || com.jayptucker.heroesevolved.combat.StyleHits.exposed(p, p.getEyePosition(), who.getBoundingBox().getCenter());
    }
}
