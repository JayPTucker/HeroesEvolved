package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.TimeHeldPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * While time is slowed or stopped, those caught in it hear nothing of what someone moving in time does (footsteps,
 * blocks placed or broken), as with voices, and are told it holds them; the field's own cue still reaches everyone.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TimeSoundGameTests {
    /** A player in the level and the player list (whom sounds go to), keeping what they're sent. */
    private record Ear(ServerPlayer player, List<Packet<?>> heard) {
        boolean heardSound(SoundEvent sound) {
            return heard.stream().anyMatch(p -> p instanceof ClientboundSoundPacket s && s.getSound().value() == sound);
        }
        boolean heardBreak() { return heard.stream().anyMatch(p -> p instanceof ClientboundLevelEventPacket e && e.getType() == 2001); }
        int held() {
            int state = -1;
            for (Packet<?> p : heard) if (p instanceof ClientboundCustomPayloadPacket c && c.payload() instanceof TimeHeldPayload h) state = h.state();
            return state;
        }
    }

    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(list); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    private static Ear ear(GameTestHelper h, String name, BlockPos at, boolean traveller) {
        var profile = new GameProfile(UUID.randomUUID(), name);
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, ClientInformation.createDefault());
        List<Packet<?>> heard = new ArrayList<>();
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        p.connection = new ServerGamePacketListenerImpl(p.getServer(), connection, p, CommonListenerCookie.createInitial(profile, false)) {
            @Override public boolean hasChannel(ResourceLocation id) { return true; }
            @Override public void send(Packet<?> packet) { heard.add(packet); }
        };
        Vec3 spot = Vec3.atBottomCenterOf(h.absolutePos(at));
        p.moveTo(spot.x, spot.y, spot.z, 0, 0);
        if (traveller) {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.TIME_MANIPULATION_ID).unlock(ModAbilities.TIME_MANIPULATION_ID));
            PlayerProgressionService.setLevel(p, 5);
        }
        PlayerList list = p.getServer().getPlayerList();
        TimeSoundGameTests.<List<ServerPlayer>>field(list, "players").add(p);
        TimeSoundGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(p.getUUID(), p);
        h.getLevel().addNewPlayer(p);
        return new Ear(p, heard);
    }

    private static void clean(Ear... ears) {
        for (Ear ear : ears) {
            ServerPlayer p = ear.player();
            TimeStopService.stop(p);
            TimeSlowService.stop(p);
            TimeHeld.forget(p);
            PlayerList list = p.getServer().getPlayerList();
            TimeSoundGameTests.<List<ServerPlayer>>field(list, "players").remove(p);
            TimeSoundGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(p.getUUID());
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            p.connection.getConnection().channel().close();
        }
        if (ears.length > 0) TemporalVoiceState.publish(ears[0].player().getServer());
    }

    /** The traveller's footsteps, a block they place and one they break, as the game plays them. */
    private static void act(GameTestHelper h, ServerPlayer mover) {
        var level = h.getLevel();
        level.playSound(mover, mover.getX(), mover.getY(), mover.getZ(), SoundEvents.STONE_STEP, SoundSource.PLAYERS, .15F, 1);
        BlockPos block = mover.blockPosition().offset(2, 0, 0);
        level.playSound(mover, block, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1, .8F);
        level.levelEvent(mover, 2001, block, Block.getId(Blocks.STONE.defaultBlockState()));
    }

    /**
     * Frozen players once heard a traveller walk round them and place blocks while time was stopped, and had no idea why
     * they couldn't move (Trello). Stopped: the traveller's footsteps, a block placed and one broken, and a sound right by
     * their hidden body, reach only someone who moves in time; the victim is told they are held, and hears the cue as time
     * stops and runs again. Slowed: the same, and two slowed players still hear each other.
     */
    @GameTest(template = "rewind_empty", batch = "time.unheard", timeoutTicks = 40)
    public static void thoseCaughtInTimeHearNothingOfThoseMovingThroughIt(GameTestHelper h) {
        Ear traveller = ear(h, "traveller", new BlockPos(3, 2, 3), true), seer = ear(h, "seer", new BlockPos(5, 2, 3), true),
                victim = ear(h, "victim", new BlockPos(3, 2, 6), false), other = ear(h, "other", new BlockPos(6, 2, 6), false);
        try {
            act(h, traveller.player());
            h.assertTrue(victim.heardSound(SoundEvents.STONE_STEP) && victim.heardSound(SoundEvents.STONE_PLACE) && victim.heardBreak(),
                    "In ordinary time everyone hears a player walk and build");

            for (Ear ear : List.of(traveller, seer, victim, other)) ear.heard().clear();
            TimeStopService.start(traveller.player(), 5);
            h.assertTrue(victim.heardSound(ModSounds.TIME_SLOW_STOP.get()), "Those it catches still hear time stop");
            for (Ear ear : List.of(traveller, seer, victim, other)) ear.heard().clear();
            act(h, traveller.player());
            h.getLevel().playSound(null, traveller.player().blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1, 1);
            h.assertTrue(!victim.heardSound(SoundEvents.STONE_STEP) && !victim.heardSound(SoundEvents.STONE_PLACE) && !victim.heardBreak(),
                    "Stopped, the victim hears nothing of the traveller walking and building: " + victim.heard());
            h.assertTrue(!victim.heardSound(SoundEvents.PLAYER_ATTACK_SWEEP), "Nor anything played right by the hidden traveller");
            h.assertTrue(seer.heardSound(SoundEvents.STONE_STEP) && seer.heardSound(SoundEvents.STONE_PLACE) && seer.heardBreak(),
                    "Someone who moves in time hears it all");
            PlayerTimeSlow.update(victim.player());
            PlayerTimeSlow.update(traveller.player());
            h.assertTrue(TimeHeld.state(victim.player()) == TimeHeld.STOPPED && victim.held() == TimeHeld.STOPPED,
                    "The victim's client is told time holds them still");
            h.assertTrue(TimeHeld.state(traveller.player()) == TimeHeld.FREE && traveller.held() == -1, "The traveller is not held");

            victim.heard().clear();
            TimeStopService.stop(traveller.player());
            h.assertTrue(victim.heardSound(ModSounds.TIME_SLOW_STOP.get()), "Those it held hear time run again");
            PlayerTimeSlow.update(victim.player());
            h.assertTrue(victim.held() == TimeHeld.FREE, "And their client is told they are free");
            victim.heard().clear();
            act(h, traveller.player());
            h.assertTrue(victim.heardSound(SoundEvents.STONE_STEP) && victim.heardSound(SoundEvents.STONE_PLACE),
                    "Once time runs, the traveller is heard again");

            TimeSlowService.start(traveller.player(), 5);
            for (Ear ear : List.of(traveller, seer, victim, other)) ear.heard().clear();
            act(h, traveller.player());
            h.getLevel().playSound(other.player(), other.player().getX(), other.player().getY(), other.player().getZ(),
                    SoundEvents.GRAVEL_STEP, SoundSource.PLAYERS, .15F, 1);
            h.assertTrue(!victim.heardSound(SoundEvents.STONE_STEP) && !victim.heardSound(SoundEvents.STONE_PLACE),
                    "Slowed, the victim doesn't hear the traveller either");
            h.assertTrue(victim.heardSound(SoundEvents.GRAVEL_STEP), "Two slowed players still hear each other walk");
            PlayerTimeSlow.update(victim.player());
            h.assertTrue(victim.held() == TimeHeld.SLOWED, "The victim's client is told time drags at them");
            h.succeed();
        } finally {
            clean(traveller, seer, victim, other);
        }
    }
}
