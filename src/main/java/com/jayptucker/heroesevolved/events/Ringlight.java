package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.Supercharge;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What a ring of fire does for whoever stands in its light: a ring Eclipse ({@link EclipseTimeline.Phase#RING}) silences nobody, and
 * every player out under it is {@code ringlit} for as long as it is up, power or no power. Everything they hit is hit
 * {@link #DAMAGE} times as hard, they run a little faster, and their powers cost, wait and drain less ({@code
 * combat/Supercharge} asks {@link #lit}). It lasts {@link #LASTS} ticks past the last light, so a doorway doesn't put it out.
 *
 * <p>It does not add to a supercharge's red lightning: whichever is stronger counts. Eclipse armour with a Ringfire Core in it carries
 * a small one of its own ({@code helix/Totality}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Ringlight {
    /** How much harder a ringlit body hits, and how much faster it runs. */
    public static final float DAMAGE = 1.2F, SPEED = .1F;
    /** What a ringlit player's moves cost, how long they wait for the next, and how fast held powers drain, beside the usual. */
    public static final double COST = .75, COOLDOWN = .75, DRAIN = .75;
    /** How long the light stays on somebody who has stepped out of it, in ticks, and how often it is looked for. */
    public static final int LASTS = 200, EVERY = 20;

    /** The effect itself: its strength is asked for ({@link #lit}), so only the running is here. */
    public static final class Effect extends MobEffect {
        public Effect() {
            super(MobEffectCategory.BENEFICIAL, 0xFFA03C);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "ringlit"), SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    }

    private Ringlight() {}

    public static boolean lit(LivingEntity body) { return body != null && body.hasEffect(ModItems.RINGLIT); }

    /** Whether {@code player} stands in the light of a ring of fire: out under the sun it is on, with no roof over them. */
    public static boolean under(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && EclipseService.phaseOver(player.serverLevel()) == EclipseTimeline.Phase.RING
                && !roofed(player.level(), BlockPos.containing(player.getEyePosition()));
    }

    /**
     * Whether something that shuts out the sky stands over {@code eye}: read from the blocks themselves, not the sky
     * light (which lags a block placed or broken) or the motion heightmap (which counts glass and barriers as roofs).
     */
    public static boolean roofed(Level level, BlockPos eye) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, eye.getX(), eye.getZ());
        BlockPos.MutableBlockPos at = eye.mutable();
        for (int y = eye.getY() + 1; y < top; y++) {
            at.setY(y);
            BlockState state = level.getBlockState(at);
            if (!state.isAir() && !state.propagatesSkylightDown(level, at)) return true;
        }
        return false;
    }

    /** Lights {@code player}, or keeps them lit, for {@code ticks}. Whoever wasn't sees the ring close round them. */
    public static void light(ServerPlayer player, int ticks) {
        MobEffectInstance on = player.getEffect(ModItems.RINGLIT);
        // (Topped up a second at a time, not told to everyone again on every look.)
        if (on != null && on.getDuration() > ticks - EVERY) return;
        player.addEffect(new MobEffectInstance(ModItems.RINGLIT, ticks, 0, true, false, true));
        if (on != null) return;
        SetPiecePayload.send(player.serverLevel(), Piece.RINGLIT, player.position(), player.position(), 1, player);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .6F, .6F);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.1F, .8F);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY != 0) return;
        for (EclipseSky sky : EclipseSky.values()) {
            if (EclipseService.phase(server, sky) != EclipseTimeline.Phase.RING) continue;
            ServerLevel level = server.getLevel(sky.dimension);
            if (level != null) for (ServerPlayer player : level.players()) if (under(player)) light(player, LASTS);
        }
    }

    /** Whatever a ringlit body hits, it hits harder. */
    @SubscribeEvent
    public static void hits(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity body && body != event.getEntity() && lit(body) && !Supercharge.surged(body))
            event.setAmount(event.getAmount() * DAMAGE);
    }
}
