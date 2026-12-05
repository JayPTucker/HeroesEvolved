package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientTeam;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

/**
 * The Team page: your team (empty id when you have none), its members, invitations to you and invitations you sent.
 * Sent at login and whenever any of it changes.
 */
public record TeamStatePayload(String id, String name, int color, boolean friendlyFire, boolean serverPvp, List<Member> members,
                               List<Invite> incoming, List<Invite> outgoing) implements CustomPacketPayload {
    public static final int MAX_MEMBERS = 16, MAX_INVITES = 16;

    /** A member: their name, whether they lead, whether they are online, and their power's id path ("" if unknown). */
    public record Member(UUID id, String name, boolean leader, boolean online, String power) {
        static final StreamCodec<RegistryFriendlyByteBuf, Member> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Member::id, ByteBufCodecs.stringUtf8(64), Member::name, ByteBufCodecs.BOOL, Member::leader,
                ByteBufCodecs.BOOL, Member::online, ByteBufCodecs.stringUtf8(64), Member::power, Member::new);
    }

    /** An invitation: the other player, their team's name ("" for a new team), and seconds before it lapses. */
    public record Invite(UUID player, String name, String team, int seconds) {
        static final StreamCodec<RegistryFriendlyByteBuf, Invite> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Invite::player, ByteBufCodecs.stringUtf8(64), Invite::name, ByteBufCodecs.stringUtf8(64), Invite::team,
                ByteBufCodecs.VAR_INT, Invite::seconds, Invite::new);
    }

    public static final TeamStatePayload NONE = new TeamStatePayload("", "", -1, false, false, List.of(), List.of(), List.of());

    public static final Type<TeamStatePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "team_state"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Member>> MEMBERS = Member.CODEC.apply(ByteBufCodecs.list(MAX_MEMBERS));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Invite>> INVITES = Invite.CODEC.apply(ByteBufCodecs.list(MAX_INVITES));
    public static final StreamCodec<RegistryFriendlyByteBuf, TeamStatePayload> STREAM_CODEC = StreamCodec.of(
            (b, s) -> {
                b.writeUtf(s.id, 16);
                b.writeUtf(s.name, 64);
                b.writeVarInt(s.color);
                b.writeBoolean(s.friendlyFire);
                b.writeBoolean(s.serverPvp);
                MEMBERS.encode(b, s.members);
                INVITES.encode(b, s.incoming);
                INVITES.encode(b, s.outgoing);
            },
            b -> new TeamStatePayload(b.readUtf(16), b.readUtf(64), b.readVarInt(), b.readBoolean(), b.readBoolean(),
                    MEMBERS.decode(b), INVITES.decode(b), INVITES.decode(b)));

    public boolean onTeam() { return !id.isEmpty(); }

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(TeamStatePayload payload, IPayloadContext context) { ClientTeam.accept(payload); }
}
