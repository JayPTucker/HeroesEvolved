package com.jayptucker.heroesevolved.capture;

import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.CuffsPayload;
import com.jayptucker.heroesevolved.network.DownedPayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.weapons.Jamming;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Dampener Cuffs and the downed state: cuffs bind the hands and quiet the power until a friend unlocks them or the
 * wearer struggles out (the right keys, set back by a hit); a Company agent's killing blow downs a player instead, a
 * friend gets them up, and an agent who reaches them first cuffs them and hoods them for the road.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CaptureGameTests {
    /** A real player (a FakePlayer can't be hurt, can't die and can't harm anyone), its packets dropped. */
    public static ServerPlayer player(GameTestHelper h, BlockPos at, String name) {
        return player(h, new GameProfile(UUID.randomUUID(), name), Vec3.atBottomCenterOf(h.absolutePos(at)), -1, null);
    }

    /**
     * A player as {@link #player(GameTestHelper, BlockPos, String)} with {@code profile}, the entity id {@code id} unless
     * it is -1 (a respawned body keeps the old one's), and the packets sent to it kept in {@code sent} if given.
     */
    static ServerPlayer player(GameTestHelper h, GameProfile profile, Vec3 at, int id, List<Packet<?>> sent) {
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile, net.minecraft.server.level.ClientInformation.createDefault());
        if (id != -1) p.setId(id);
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        p.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(p.getServer(), connection, p,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) { if (sent != null) sent.add(packet); }
        };
        try {
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime"); grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static void gone(GameTestHelper h, ServerPlayer... players) {
        for (ServerPlayer p : players) {
            if (p == null) continue;
            if (Cuffs.cuffed(p)) p.getPersistentData().remove(Cuffs.KEY);
            Downed.end(p);
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        Capture.clear();
    }

    /** The last {@code type} payload among the packets {@code sent} to a player, or null. */
    private static <T extends CustomPacketPayload> T last(List<Packet<?>> sent, Class<T> type) {
        T found = null;
        for (Packet<?> packet : sent)
            if (packet instanceof ClientboundCustomPayloadPacket c && type.isInstance(c.payload())) found = type.cast(c.payload());
        return found;
    }

    private static void touch(ServerPlayer by, ServerPlayer target) {
        by.setShiftKeyDown(true);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(by, InteractionHand.MAIN_HAND, target));
        by.setShiftKeyDown(false);
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "capture.cuffs")
    public static void cuffsBindTheHandsAndQuietThePowerUntilAFriendUnlocksThem(GameTestHelper h) {
        ServerPlayer wearer = player(h, new BlockPos(2, 2, 2), "Wren"), friend = player(h, new BlockPos(3, 2, 2), "Otto");
        try {
            h.assertFalse(Cuffs.mayCuff(friend, wearer), "Nobody cuffs a player who can stop them");
            wearer.setShiftKeyDown(true);
            h.assertTrue(Cuffs.mayCuff(friend, wearer), "but one who crouches to let them can be");
            wearer.setShiftKeyDown(false);
            Cuffs.cuff(wearer, false);
            h.assertTrue(Cuffs.cuffed(wearer), "Cuffed");
            h.assertTrue(Dampening.dampened(wearer), "and their power is off");
            h.assertTrue(Jamming.jammed(wearer), "and no gun fires");
            var use = new PlayerInteractEvent.RightClickBlock(wearer, InteractionHand.MAIN_HAND, h.absolutePos(new BlockPos(2, 1, 2)),
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(h.absolutePos(new BlockPos(2, 1, 2))),
                            net.minecraft.core.Direction.UP, h.absolutePos(new BlockPos(2, 1, 2)), false));
            NeoForge.EVENT_BUS.post(use);
            h.assertTrue(use.isCanceled(), "Their hands can't use a thing");
            touch(friend, wearer);
            h.assertFalse(Cuffs.cuffed(wearer), "A friend crouching with an empty hand unlocks them");
            h.assertFalse(Dampening.dampened(wearer), "and the power answers again");
            boolean dropped = !h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(wearer.blockPosition()).inflate(3),
                    i -> i.getItem().is(CaptureItems.DAMPENER_CUFFS.get())).isEmpty();
            h.assertTrue(dropped, "and the cuffs drop to be used again");
            h.succeed();
        } finally {
            h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(wearer.blockPosition()).inflate(4)).forEach(Entity::discard);
            gone(h, wearer, friend);
        }
    }

    /**
     * Trello #279: after relogging still cuffed, the struggle stopped working. Timers saved against another clock (a world
     * loaded from an older save) must never hold the key up, and logging in starts them fresh.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "capture.relog")
    public static void theStruggleStillWorksAfterRelogging(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(2, 2, 2), "Hale");
        try {
            Cuffs.cuff(p, false);
            long now = h.getLevel().getGameTime();
            var t = p.getPersistentData().getCompound(Cuffs.KEY);
            t.putLong("Last", now + 50_000);
            t.putLong("Paused", now + 50_000);
            Cuffs.press(p, Cuffs.want(p), now);
            h.assertTrue(Cuffs.progress(p) > 0, "A clock behind the saved timers doesn't stop the struggle: " + Cuffs.progress(p));
            t.putLong("Last", now + 50_000);
            Cuffs.login(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent(p));
            h.assertTrue(t.getLong("Last") < now && t.getLong("Paused") < now, "Logging in starts the timers fresh");
            float before = Cuffs.progress(p);
            Cuffs.press(p, Cuffs.want(p), now + Cuffs.PRESS_GAP);
            h.assertTrue(Cuffs.cuffed(p) && Cuffs.progress(p) > before, "and keeps the progress, with the key free: " + Cuffs.progress(p));
            h.succeed();
        } finally { gone(h, p); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "capture.struggle")
    public static void struggleFreeWithTheRightKeysAndAHitSetsItBack(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(2, 2, 2), "Hale");
        try {
            Cuffs.cuff(p, false);
            long g = h.getLevel().getGameTime();
            // A hit stops the struggle for a moment.
            p.hurt(h.getLevel().damageSources().generic(), 1);
            Cuffs.press(p, Cuffs.want(p), g + Cuffs.HIT_PAUSE / 2);
            h.assertTrue(Cuffs.progress(p) == 0, "Just hit, a press doesn't count");
            long now = g + Cuffs.HIT_PAUSE + 1;
            int want = Cuffs.want(p);
            Cuffs.press(p, (want + 1) % 4, now);
            h.assertTrue(Cuffs.progress(p) == 0, "A wrong key gets nowhere");
            now += Cuffs.PRESS_GAP;
            want = Cuffs.want(p);
            Cuffs.press(p, want, now);
            h.assertTrue(Math.abs(Cuffs.progress(p) - Cuffs.STEP) < 1e-4, "A right key moves them a step: " + Cuffs.progress(p));
            Cuffs.press(p, Cuffs.want(p), now + 1);
            h.assertTrue(Math.abs(Cuffs.progress(p) - Cuffs.STEP) < 1e-4, "Pressing faster than the gap doesn't count");
            for (int i = 0; i < 12; i++) { now += Cuffs.PRESS_GAP; Cuffs.press(p, Cuffs.want(p), now); }
            float before = Cuffs.progress(p);
            p.invulnerableTime = 0;
            p.hurt(h.getLevel().damageSources().generic(), 1);
            h.assertTrue(Math.abs(Cuffs.progress(p) - Math.max(0, before - Cuffs.HIT_LOSS)) < 1e-4, "A hit costs a quarter: " + Cuffs.progress(p));
            for (int i = 0; i < Cuffs.PRESSES + 2 && Cuffs.cuffed(p); i++) { now += Cuffs.PRESS_GAP; Cuffs.press(p, Cuffs.want(p), now); }
            h.assertFalse(Cuffs.cuffed(p), "Enough right keys and the lock gives");
            h.assertTrue(Cuffs.PRESSES * Cuffs.PRESS_GAP <= 60 * 20, "and at the quickest it takes under a minute");
            h.succeed();
        } finally { gone(h, p); }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 30, batch = "capture.downed")
    public static void aCompanyBlowDownsInsteadOfKillingAndAFriendGetsThemUp(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(2, 2, 2), "Sela"), friend = player(h, new BlockPos(3, 2, 2), "Jory");
        CompanyAgentEntity agent = CompanyAgentEntity.create(ModEntities.COMPANY_AGENT.get(), h.getLevel(), CompanyAgentEntity.Role.GUARD,
                Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(9, 2, 9))), 0, false);
        try {
            h.assertTrue(agent != null && h.getLevel().addFreshEntity(agent), "An agent");
            p.hurt(h.getLevel().damageSources().mobAttack(agent), 1000);
            h.assertTrue(p.isAlive() && Downed.downed(p), "His killing blow downs them instead");
            h.assertTrue(p.getHealth() == Downed.HEALTH && Downed.left(p) > 0, "on their last legs, the clock running");
            h.assertTrue(Dampening.dampened(p) && Jamming.jammed(p), "power off, no gun");
            h.assertTrue(Capture.coming(p), "and he comes to cuff them");
            touch(friend, p);
            h.assertFalse(Downed.downed(p), "A friend gets them up first");
            h.assertTrue(p.getHealth() == Downed.REVIVED, "with a little health back");
            p.invulnerableTime = 0;
            p.hurt(h.getLevel().damageSources().generic(), 1000);
            h.assertTrue(!p.isAlive() || p.isDeadOrDying(), "Any other killing blow is just that");
            h.succeed();
        } finally {
            if (agent != null) agent.discard();
            gone(h, p, friend);
        }
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "capture.taken")
    public static void anAgentWhoReachesTheDownedCuffsAndHoodsThem(GameTestHelper h) {
        ServerPlayer p = player(h, new BlockPos(2, 2, 2), "Bram");
        CompanyAgentEntity agent = CompanyAgentEntity.create(ModEntities.COMPANY_AGENT.get(), h.getLevel(), CompanyAgentEntity.Role.GUARD,
                Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(6, 2, 2))), 90, false);
        h.assertTrue(agent != null && h.getLevel().addFreshEntity(agent), "An agent");
        p.hurt(h.getLevel().damageSources().mobAttack(agent), 1000);
        h.succeedWhen(() -> {
            h.assertTrue(Cuffs.cuffed(p), "He walks over and cuffs them");
            h.assertFalse(Downed.downed(p), "up off the ground");
            h.assertTrue(Capture.inTransit(p), "hooded for the road");
            h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS), "and they see nothing");
            // Hooded, they are the Company's already: taken for a target again, they were downed and taken twice.
            agent.setTarget(p);
            h.assertTrue(agent.getTarget() == null, "No agent takes a hooded captive for a target");
            float health = p.getHealth();
            p.invulnerableTime = 0;
            p.hurt(h.getLevel().damageSources().mobAttack(agent), 1000);
            h.assertTrue(p.getHealth() == health && !Downed.downed(p), "nor hurts them");
            agent.discard();
            gone(h, p);
        });
    }

    /**
     * Dying while down and cuffed, then coming back: the new body keeps the old one's entity id, and clients keep downed
     * and cuffed players by id, so they must be told both are over or they draw the respawned player crawling in cuffs.
     */
    @GameTest(template = "rewind_empty", timeoutTicks = 30, batch = "capture.respawn")
    public static void dyingWhileDownAndCuffedTellsEveryClientItIsOver(GameTestHelper h) {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "Pell");
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 2, 2)));
        List<Packet<?>> sent = new ArrayList<>(), rebornSent = new ArrayList<>();
        ServerPlayer p = player(h, profile, at, -1, sent);
        Cuffs.cuff(p, true);
        Downed.down(p, null);
        DownedPayload down = last(sent, DownedPayload.class);
        h.assertTrue(down != null && down.entity() == p.getId() && down.left() > 0, "Down, their client is told: " + down);
        sent.clear();
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().genericKill(), Float.MAX_VALUE);
        h.assertTrue(p.isDeadOrDying(), "A killing blow while down kills");
        h.runAfterDelay(2, () -> {
            ServerPlayer reborn = null;
            try {
                h.assertFalse(Downed.downed(p), "Dead, they are not down");
                DownedPayload dead = last(sent, DownedPayload.class);
                h.assertTrue(dead != null && dead.entity() == p.getId() && dead.left() == 0, "and their client hears it at once: " + dead);
                // The respawn: a new body with the old id, the cuffs' tag gone with the old body (only the persisted tag is copied).
                int id = p.getId();
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
                reborn = player(h, profile, at, id, rebornSent);
                Cuffs.respawn(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(reborn, false));
                Downed.respawn(new net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent(reborn, false));
                CuffsPayload cuffs = last(rebornSent, CuffsPayload.class);
                h.assertTrue(cuffs != null && cuffs.entity() == id && !cuffs.cuffed(), "Back, every client hears the cuffs are off: " + cuffs);
                DownedPayload up = last(rebornSent, DownedPayload.class);
                h.assertTrue(up != null && up.entity() == id && up.left() == 0, "and that they are up: " + up);
                h.succeed();
            } finally { gone(h, p.isRemoved() ? null : p, reborn); }
        });
    }
}
