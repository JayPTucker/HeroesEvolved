package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.team.HeroTeams;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * A press on the Team page. It only ever acts as its sender: {@link HeroTeams} checks that they are on the team, lead
 * it, or were invited, exactly as the {@code /heroteam} command does.
 */
public record TeamActionPayload(int operation, UUID target, String text) implements CustomPacketPayload {
    /** Append new operations at the end; the numbers travel over the network. */
    public enum Op { INVITE, ACCEPT, DECLINE, LEAVE, REMOVE, LEAD, RENAME, COLOR, REFRESH, PVP }

    public static final Type<TeamActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "team_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeamActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TeamActionPayload::operation, UUIDUtil.STREAM_CODEC, TeamActionPayload::target,
            ByteBufCodecs.stringUtf8(64), TeamActionPayload::text, TeamActionPayload::new);

    private static final UUID NOBODY = new UUID(0, 0);

    public static TeamActionPayload of(Op op) { return new TeamActionPayload(op.ordinal(), NOBODY, ""); }
    public static TeamActionPayload of(Op op, UUID target) { return new TeamActionPayload(op.ordinal(), target == null ? NOBODY : target, ""); }
    public static TeamActionPayload of(Op op, String text) { return new TeamActionPayload(op.ordinal(), NOBODY, text == null ? "" : text); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TeamActionPayload p, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || p.operation < 0 || p.operation >= Op.values().length) return;
        UUID target = NOBODY.equals(p.target) ? null : p.target;
        switch (Op.values()[p.operation]) {
            case INVITE -> {
                ServerPlayer other = target == null ? null : player.getServer().getPlayerList().getPlayer(target);
                if (other != null) HeroTeams.invite(player, other);
                else HeroTeams.sync(player);
            }
            case ACCEPT -> HeroTeams.accept(player, target);
            case DECLINE -> HeroTeams.decline(player, target);
            case LEAVE -> HeroTeams.leave(player);
            case REMOVE -> HeroTeams.remove(player, target);
            case LEAD -> HeroTeams.lead(player, target);
            case RENAME -> HeroTeams.rename(player, p.text);
            case COLOR -> {
                try { HeroTeams.recolor(player, Integer.parseInt(p.text)); } catch (NumberFormatException ignored) { HeroTeams.sync(player); }
            }
            case REFRESH -> HeroTeams.sync(player);
            case PVP -> HeroTeams.friendlyFire(player, "on".equals(p.text));
        }
    }
}
