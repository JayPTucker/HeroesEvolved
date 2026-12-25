package com.jayptucker.heroesevolved.dampener;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.EffectCure;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The one question every power asks: is this body dampened? It is when it stands inside a live Ability Dampener's
 * field, or while a dampener round's {@link #DAMPENED} effect lasts. {@code PowerRules} asks it for players (so every
 * key, sustained power and passive that respects the gate goes quiet), Sylar asks it before he casts, and
 * Empathic Mimicry finds nothing to copy in a dampened body.
 *
 * <p>The field reaches through walls, as a Suppressor's quiet does: it is a field, not a beam. Only a force field stops it, and
 * every other quiet with a reach of its own ({@code forcefield/Fields.parts}, asked by whatever keeps the list).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Dampening {
    private static final Set<AbilityDampenerBlockEntity> FIELDS = Collections.newSetFromMap(new WeakHashMap<>());
    /** Bodies a round has marked, so the server can keep their mark drawn while the effect lasts. */
    private static final Set<LivingEntity> MARKED = Collections.newSetFromMap(new WeakHashMap<>());
    /** Who fired the round each marked body carries, for the credit when it ends something (a meltdown). */
    private static final Map<LivingEntity, LivingEntity> STRUCK_BY = new WeakHashMap<>();
    /** Bodies whose effect came out of a gun, not from a power's touch ({@link #dampenedPastRounds}). */
    private static final Set<LivingEntity> BY_ROUND = Collections.newSetFromMap(new WeakHashMap<>());
    /** Players who were inside a field last tick, to tell them once when they cross its edge. */
    private static final Set<UUID> INSIDE = new HashSet<>();

    private Dampening() {}

    // ------------------------------------------------------------------
    // The question
    // ------------------------------------------------------------------

    /** True if {@code entity}'s power is dampened: by a field, a round, a Suppressor, the Shanti strain, an absorber's hand, the Haitian's necklace or another's Eclipse armour. Server side for fields. */
    public static boolean dampened(Entity entity) { return dampened(entity, null); }

    /**
     * The same, except that a quiet {@code except} laid on it themself (a round they fired, an absorber's Nullify or
     * Lingering Grip) doesn't count for them: an absorber can still draw out a power they silenced.
     */
    public static boolean dampened(Entity entity, @Nullable Entity except) {
        if (entity instanceof LivingEntity living && living.hasEffect(ModItems.DAMPENED)
                && (except == null || STRUCK_BY.get(living) != except)) return true;
        return hushed(entity);
    }

    /**
     * The same, leaving out a round out of a gun: what is asked of a power no gun can switch off (Sylar stopping bullets,
     * {@code story/sylar/SylarProjectiles}). A field, or a power that silences by touch, still counts.
     */
    public static boolean dampenedPastRounds(Entity entity) {
        return entity instanceof LivingEntity living && struck(living) && !BY_ROUND.contains(living) || hushed(entity);
    }

    /** Every quiet that isn't the {@link ModItems#DAMPENED} effect: something round them, or done to them, that lasts by itself. */
    private static boolean hushed(Entity entity) {
        // A Suppressor's quiet is a dampening field that walks (a convoy's prisoner, a gifted mob near a raid).
        if (com.jayptucker.heroesevolved.company.SuppressorField.suppresses(entity)) return true;
        // The Shanti strain at its worst: the power won't answer until the cure.
        if (com.jayptucker.heroesevolved.formula.ShantiService.silenced(entity)) return true;
        // Someone drew it out of them (Power Absorption): it answers again when it is given back.
        if (com.jayptucker.heroesevolved.absorption.AbsorptionService.taken(entity)) return true;
        // The Haitian's necklace, worn: a quiet sixteen blocks round the wearer, the wearer's own power included.
        if (com.jayptucker.heroesevolved.item.HaitianNecklaceItem.worn(entity) || NecklaceField.covers(entity)) return true;
        // Eclipse armour's Totality: every power round the wearer but the wearer's own.
        if (com.jayptucker.heroesevolved.helix.Totality.covers(entity)) return true;
        // Dampener Cuffs, and a body downed by the Company: no power answers.
        if (com.jayptucker.heroesevolved.capture.Cuffs.cuffed(entity) || com.jayptucker.heroesevolved.capture.Downed.downed(entity)) return true;
        // The Asylum (Trello #257): a fallen fighter's power has gone out of them, and no power answers there.
        if (com.jayptucker.heroesevolved.asylum.Asylum.inside(entity)) return true;
        // Volume Two, Chapter One's reactor, at the top of Noonday's tower: its light drowns every power in the room.
        if (com.jayptucker.heroesevolved.reborn.LastRun.drowned(entity)) return true;
        // Under the domes on the End's two linked pillars (endgame/SealSpires).
        if (com.jayptucker.heroesevolved.endgame.SealSpires.covers(entity)) return true;
        return field(entity) != null;
    }

    /** True while a dampener round's effect lasts on {@code entity}. */
    public static boolean struck(LivingEntity entity) { return entity.hasEffect(ModItems.DAMPENED); }

    /** The player whose round dampens {@code entity} now, or null (a field, a Suppressor, or no one's round). */
    public static @Nullable ServerPlayer struckBy(LivingEntity entity) {
        return struck(entity) && STRUCK_BY.get(entity) instanceof ServerPlayer player ? player : null;
    }

    /** The live projector whose field {@code entity} stands in, or null. */
    public static @Nullable AbilityDampenerBlockEntity field(Entity entity) {
        if (FIELDS.isEmpty() || entity.level().isClientSide()) return null;
        // Walked in place (no copy): asked for every gifted mob each tick and on every power check once one projector stands.
        Vec3 middle = null;
        for (var it = FIELDS.iterator(); it.hasNext(); ) {
            AbilityDampenerBlockEntity field = it.next();
            if (field.isRemoved() || field.getLevel() == null) { it.remove(); continue; }
            if (field.getLevel() != entity.level()) continue;
            if (middle == null) middle = entity.position().add(0, entity.getBbHeight() * 0.5, 0);
            if (field.covers(middle)) return field;
        }
        return null;
    }

    /** Whether a live projector's field reaches {@code at} (a dungeon's machinery: {@code dungeon/*}). */
    public static boolean reaches(net.minecraft.world.level.Level level, Vec3 at) {
        for (AbilityDampenerBlockEntity field : fields()) if (field.getLevel() == level && field.covers(at)) return true;
        return false;
    }

    /** Every projector that is standing and powered, for tests and diagnostics. */
    public static List<AbilityDampenerBlockEntity> fields() {
        List<AbilityDampenerBlockEntity> live = new ArrayList<>();
        for (AbilityDampenerBlockEntity field : List.copyOf(FIELDS)) if (!field.isRemoved() && field.live()) live.add(field);
        return live;
    }

    static void track(AbilityDampenerBlockEntity field, boolean live) {
        if (live) FIELDS.add(field); else FIELDS.remove(field);
    }

    // ------------------------------------------------------------------
    // A round lands
    // ------------------------------------------------------------------

    /**
     * A dampener round hit {@code target}: its power goes quiet for {@link DampenerGeometry#ROUND_TICKS}, player or
     * not. A second round refreshes the time; it doesn't add to it. Returns the ticks it holds.
     */
    public static int strike(@Nullable LivingEntity attacker, LivingEntity target, Vec3 at) {
        if (!(target.level() instanceof ServerLevel level) || !target.isAlive()) return 0;
        int ticks = DampenerGeometry.ROUND_TICKS;
        SetPiecePayload.send(level, Piece.DAMPENER_HIT, at, target.getBoundingBox().getCenter(), target.getBbHeight(), target);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.9F, 1.7F);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.6F);
        // (A round on a body some power has already silenced leaves that quiet the power's.)
        boolean round = !struck(target) || BY_ROUND.contains(target);
        ticks = quiet(attacker, target, ticks);
        if (round && ticks > 0) BY_ROUND.add(target);
        return ticks;
    }

    /**
     * {@code target}'s power goes quiet for {@code ticks}, as a dampener round leaves it (a round calls this; so do the
     * moves that silence by touch: Power Absorption's Nullify and Lingering Grip). A second quiet refreshes the time; it
     * doesn't add to it. Draws the dampened mark, but no hit of its own: the caller draws that. Returns the ticks.
     */
    public static int quiet(@Nullable LivingEntity attacker, LivingEntity target, int ticks) {
        if (!(target.level() instanceof ServerLevel level) || !target.isAlive() || ticks <= 0) return 0;
        boolean fresh = !struck(target);
        target.addEffect(new MobEffectInstance(ModItems.DAMPENED, ticks, 0, false, false, true), attacker);
        MARKED.add(target);
        BY_ROUND.remove(target);
        if (attacker != null) STRUCK_BY.put(target, attacker); else STRUCK_BY.remove(target);
        mark(level, target);
        if (target instanceof ServerPlayer player) {
            ScreenTintPayload.send(player, 0x55303A44, 30, ScreenTintPayload.Style.EDGE);
            if (fresh) player.displayClientMessage(Component.translatable("dampener.heroesevolved.struck").withStyle(ChatFormatting.GRAY), true);
        }
        // The shooter hears that it worked on a gifted mob: its sigil greys and stills too (GiftArt), and a renegade's ward falls.
        if (attacker instanceof ServerPlayer shooter && fresh && com.jayptucker.heroesevolved.gifted.GiftedMobs.of(target) != null)
            shooter.displayClientMessage(Component.translatable("dampener.heroesevolved.silenced", target.getDisplayName()).withStyle(ChatFormatting.AQUA), true);
        return ticks;
    }

    /** Draws the dampened body's mark for the next {@link DampenerGeometry#MARK_PIECE} ticks. */
    private static void mark(ServerLevel level, LivingEntity target) {
        SetPiecePayload.send(level, Piece.DAMPENER_MARK, target.position(), target.position(), target.getBbHeight(), target);
    }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (!MARKED.isEmpty()) {
            for (LivingEntity target : List.copyOf(MARKED)) {
                if (target.getServer() != server) continue;
                if (target.isRemoved() || !target.isAlive() || !struck(target)) { MARKED.remove(target); STRUCK_BY.remove(target); BY_ROUND.remove(target); continue; }
                if (target.level() instanceof ServerLevel level && target.tickCount % DampenerGeometry.MARK_RESEND == 0) mark(level, target);
            }
        }
        if (FIELDS.isEmpty() && INSIDE.isEmpty() && com.jayptucker.heroesevolved.endgame.EndBattle.current() == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean inside = !player.isSpectator() && (field(player) != null || com.jayptucker.heroesevolved.endgame.SealSpires.covers(player));
            boolean was = INSIDE.contains(player.getUUID());
            if (inside == was) continue;
            if (inside) {
                INSIDE.add(player.getUUID());
                player.displayClientMessage(Component.translatable("dampener.heroesevolved.enter").withStyle(ChatFormatting.GRAY), true);
                player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.6F, 0.7F);
                ScreenTintPayload.send(player, 0x40303A44, 20, ScreenTintPayload.Style.EDGE);
            } else {
                INSIDE.remove(player.getUUID());
                player.displayClientMessage(Component.translatable("dampener.heroesevolved.leave").withStyle(ChatFormatting.GRAY), true);
                player.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.4F, 1.6F);
            }
        }
    }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { clear(); }

    public static void clear() {
        FIELDS.clear();
        MARKED.clear();
        STRUCK_BY.clear();
        BY_ROUND.clear();
        INSIDE.clear();
    }

    // ------------------------------------------------------------------

    /** The effect a dampener round leaves. Milk doesn't wash it out: it wears off. */
    public static final class Effect extends MobEffect {
        public Effect() { super(MobEffectCategory.HARMFUL, 0x5C6B78); }

        @Override public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance instance) {}
    }
}
