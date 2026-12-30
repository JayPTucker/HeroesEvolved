package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * From the memory wheel: be whoever's in {@code slot}, let them go, or keep whoever the empath is near there (in place
 * of a kept set, or in an empty place past them); be yourself, or swap between you and whoever you were last; or, by {@code target}, keep
 * someone near by choice (Level 10: their entity id) or be somebody you learned from once (I Remember You: the power's path).
 */
public record MimicChoicePayload(int slot, int action, String target) implements CustomPacketPayload {
    public static final int CHANNEL = 0, FORGET = 1, KEEP_NEAR = 2, PICK = 3, RECALL = 4, YOURSELF = 5, SWAP = 6;
    public MimicChoicePayload(int slot, int action) { this(slot, action, ""); }
    public static final Type<MimicChoicePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "mimic_choice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MimicChoicePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MimicChoicePayload::slot, ByteBufCodecs.VAR_INT, MimicChoicePayload::action,
            ByteBufCodecs.stringUtf8(64), MimicChoicePayload::target, MimicChoicePayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MimicChoicePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || payload.slot < 0 || payload.slot > 16) return;
            switch (payload.action) {
                case YOURSELF -> MimicryService.beYourself(player);
                case SWAP -> MimicryService.swap(player);
                case FORGET -> MimicryService.forgetSlot(player, payload.slot);
                case KEEP_NEAR -> MimicryService.save(player, payload.slot);
                case PICK -> {
                    try { MimicryService.pick(player, java.util.UUID.fromString(payload.target)); }
                    catch (IllegalArgumentException ignored) { }
                }
                case RECALL -> {
                    ResourceLocation power = ResourceLocation.tryBuild(HeroesEvolved.MOD_ID, payload.target);
                    if (power != null) MimicryService.recallSet(player, power);
                }
                default -> MimicryService.choose(player, payload.slot);
            }
        });
    }
}
