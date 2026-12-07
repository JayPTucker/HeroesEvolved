package com.jayptucker.heroesevolved.network;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
/**
 * The Build page's buttons. {@code power} is the tree they act on: "" for the player's own power, or the path of a set
 * an empath carries (the Build page's arrows), whose tree, points and class are the set's own.
 */
public record SkillTreeActionPayload(Operation operation, String node, AbilitySlot slot, String power) implements CustomPacketPayload {
    public enum Operation { OPEN, BUY, EQUIP, RESPEC }
    public SkillTreeActionPayload(Operation operation, String node, AbilitySlot slot) { this(operation, node, slot, ""); }
    public static final Type<SkillTreeActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heroesevolved", "skill_tree_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SkillTreeActionPayload> STREAM_CODEC = StreamCodec.of(
            (b, v) -> { b.writeEnum(v.operation); b.writeUtf(v.node, 96); b.writeEnum(v.slot); b.writeUtf(v.power, 64); },
            b -> new SkillTreeActionPayload(b.readEnum(Operation.class), b.readUtf(96), b.readEnum(AbilitySlot.class), b.readUtf(64)));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(SkillTreeActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            boolean accepted = switch (payload.operation) {
                case OPEN -> true;
                case BUY -> SkillTreeService.purchase(player, payload.power, payload.node);
                case EQUIP -> SkillTreeService.equip(player, payload.slot, payload.node);
                case RESPEC -> SkillTreeService.respecialize(player, payload.power);
            };
            if (!accepted) PowerFeedback.reject(player, payload.operation == Operation.RESPEC ? "Wait ten seconds after combat before respecializing." : "Cannot change that skill. Check its level, prerequisite and available points.");
            SkillTreeService.sync(player);
            com.jayptucker.heroesevolved.mimicry.MimicryService.sync(player);
        });
    }
}
