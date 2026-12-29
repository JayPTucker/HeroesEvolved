package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telepathy.TelepathyGeometry.*;

/**
 * Saw It Coming (Mind Reader, December 2026): for {@link TelepathyGeometry#FORESIGHT_TICKS} the telepath's mind lies
 * open to every enemy round them. The first blow or shot one of them throws at the telepath is read before it lands and
 * goes wide (the damage is cancelled, so no knockback either), the one who threw it has been read deep, the thought behind
 * it is going round the telepath's head, and, unless it is a boss, it's
 * {@link TelepathyGeometry#OFF_BALANCE} ticks off balance ({@link TelepathySkills#unsettle}: Drop It's hold, without its
 * word).
 *
 * <p>Only a blow from a mind the telepath could reach is read ({@link TelepathySkills#foe}: an enemy, PvP obeyed, not
 * one wearing the Haitian's necklace); falls, fire and the void are nobody's thought. The window keeps its
 * {@code ServerPlayer} and is asked from the damage event, so game-test players read blows too.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SawItComing {
    private record Open(ServerPlayer owner, long until) {}
    private static final Map<UUID, Open> OPEN = new HashMap<>();

    private SawItComing() {}

    /** Whether the telepath's mind is open to the blows round them now. */
    public static boolean reading(ServerPlayer p) {
        Open open = OPEN.get(p.getUUID());
        return open != null && now(p) < open.until;
    }

    public static boolean canUse(ServerPlayer p) { return !reading(p); }

    static boolean cast(ServerPlayer p) {
        if (reading(p)) return false;
        ServerLevel level = p.serverLevel();
        OPEN.put(p.getUUID(), new Open(p, now(p) + FORESIGHT_TICKS));
        // Fingers to both temples, chin down: listening for what everyone round you means to do.
        ArmPosePayload.show(p, ArmPose.TELE_LISTEN, FORESIGHT_TICKS);
        show(level, Piece.TELE_FORESIGHT, p.position(), p.getEyePosition(), 1, p);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .7F, 1.3F);
        return true;
    }

    /**
     * A blow meant for the open mind is read before it lands. Runs early (HIGH), so nothing else stores, shares or
     * answers a blow that never came; only what ignores invulnerability (the void, /kill) is never read.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (OPEN.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        Open open = OPEN.get(p.getUUID());
        if (open == null) return;
        if (now(p) >= open.until) { OPEN.remove(p.getUUID(), open); return; }
        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(source.getEntity() instanceof LivingEntity striker)
                || !TelepathySkills.foe(p, striker) || !PowerRules.canAct(p)) return;
        event.setCanceled(true);
        OPEN.remove(p.getUUID(), open);
        read(p, striker, source);
    }

    /** The blow went wide: whoever threw it is read to the bone and, unless a boss, left off balance. */
    static void read(ServerPlayer p, LivingEntity striker, DamageSource source) {
        ServerLevel level = p.serverLevel();
        Reads.read(p, striker, Reads.DEEP);
        Thoughts.add(p, new Thought(striker instanceof ServerPlayer ? ThoughtKind.HANDS : ThoughtKind.GET_THEM, striker), false);
        boolean boss = TelepathySkills.boss(striker);
        if (!boss) TelepathySkills.unsettle(p, striker, OFF_BALANCE);
        // Where it would have landed: the side of you it came from, at the chest.
        Vec3 middle = p.getBoundingBox().getCenter();
        Vec3 from = source.getSourcePosition() != null ? source.getSourcePosition() : striker.getEyePosition();
        Vec3 dir = from.subtract(middle).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1) : dir;
        dir = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 struck = middle.add(dir.scale(p.getBbWidth() * .5 + .15));
        // The head lifts and fixes on the mind that gave itself away.
        ArmPosePayload.show(p, ArmPose.TELE_READ, 16);
        show(level, Piece.TELE_FORESEEN, struck, striker.getEyePosition(), boss ? 1 : 2, p, striker);
        level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1F, 1.6F);
        level.playSound(null, striker.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, .7F, 1.4F);
        p.displayClientMessage(Component.translatable("technique.heroesevolved.saw_it_coming.read", striker.getName())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        if (striker instanceof ServerPlayer other)
            other.displayClientMessage(Component.translatable("technique.heroesevolved.saw_it_coming.felt").withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    public static void forget(ServerPlayer p) { OPEN.remove(p.getUUID()); }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { OPEN.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
