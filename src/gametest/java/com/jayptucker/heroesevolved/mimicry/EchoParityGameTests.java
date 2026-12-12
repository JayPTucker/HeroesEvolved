package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.Ability;
import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every move a power's owner can start, an empath's Echo of it starts too, and what still holds for the owner half a
 * second later still holds for the empath (December 2026: a tester found borrowed moves that "don't work fully"). Both
 * run at the same tier: the owner at Level 15, the empath at Level 15 with a Set Level 15 copy, overcharged, so the Echo
 * runs at the set's own tier. Only an owner-only gate can then tell them apart.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class EchoParityGameTests {
    private static final int LEVEL = 15, TIER = 5, HOLD = 10;

    private record Press(ResourceLocation power, AbilitySlot slot, boolean shift) {
        String name() { return power.getPath() + " " + slot + (shift ? " + Shift" : ""); }
    }

    private static ServerPlayer player(GameTestHelper h, String name, ResourceLocation power) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))));
        p.setYRot(0); p.setXRot(0); p.setOnGround(true);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, LEVEL); PlayerEnergyService.restore(p, 999);
        register(p);
        return p;
    }

    private static ServerPlayer owner(GameTestHelper h, ResourceLocation power) { return player(h, "owner", power); }

    private static ServerPlayer empath(GameTestHelper h, ResourceLocation power) {
        ServerPlayer p = player(h, "empath", ModAbilities.MIMICRY_ID);
        MimicryService.remember(p, power, TIER);
        MimicSets.setLevel(p, power, LEVEL);
        return p;
    }

    @SuppressWarnings("unchecked") private static <T> T field(Object object, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(object); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static void register(ServerPlayer p) {
        PlayerList list = p.getServer().getPlayerList();
        EchoParityGameTests.<List<ServerPlayer>>field(list, "players").add(p);
        EchoParityGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(p.getUUID(), p);
    }
    private static void unregister(ServerPlayer p) {
        PlayerList list = p.getServer().getPlayerList();
        EchoParityGameTests.<List<ServerPlayer>>field(list, "players").remove(p);
        EchoParityGameTests.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(p.getUUID());
    }

    private static AbilityAction action(Press press, boolean echo) {
        return AbilityRegistry.ABILITIES.get(echo ? ModAbilities.MIMICRY_ID : press.power).actions().get(press.slot);
    }
    private static AbilityUseContext context(ServerPlayer p, Press press, boolean echo) {
        return new AbilityUseContext(p, echo ? ModAbilities.MIMICRY_ID : press.power, TIER, press.shift);
    }

    /** Presses the key (and lets go, as a tap does). Returns null if it started, else why not. */
    private static String press(ServerPlayer p, Press press, boolean echo) {
        AbilityAction action = action(press, echo);
        if (action == null) return "no Echo on " + press.slot;
        PlayerEnergyService.restore(p, 999);
        CooldownService.clearAll(p);
        if (echo) MimicryService.overcharge(p);
        AbilityUseContext c = context(p, press, echo);
        try {
            if (!action.canUse(c)) return "refused";
            AbilityActivationResult result = action.activate(c);
            action.release(c);
            return result == AbilityActivationResult.SUCCESS ? null : result.toString();
        } catch (RuntimeException e) {
            return e.toString();
        }
    }

    private static boolean held(ServerPlayer p, Press press, boolean echo) {
        try { return action(press, echo).deactivateOnPress(context(p, press, echo)); }
        catch (RuntimeException e) { return false; }
    }

    private static void stop(ServerPlayer p, Press press, boolean echo) {
        Ability copied = AbilityRegistry.ABILITIES.get(press.power);
        try { if (held(p, press, echo)) action(press, echo).deactivate(context(p, press, echo)); } catch (RuntimeException ignored) {}
        try { copied.onRevoked(new AbilityUseContext(p, press.power, TIER, false)); } catch (RuntimeException ignored) {}
        if (echo) MimicryService.forget(p);
        unregister(p);
        p.discard();
    }

    private static Mob target(GameTestHelper h, ServerPlayer facing) {
        Mob target = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 7));
        target.setPersistenceRequired();
        facing.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        return target;
    }

    private static void log(String line) { System.out.println("[echo-parity] " + line); }

    @GameTest(template = "rewind_empty", batch = "echo_parity", timeoutTicks = 12000)
    public static void everyMoveAnOwnerStartsAnEmpathsEchoStartsToo(GameTestHelper h) {
        List<Press> presses = new ArrayList<>();
        for (var entry : AbilityRegistry.ABILITIES.entrySet()) {
            ResourceLocation power = entry.getKey().location();
            if (power.equals(ModAbilities.MIMICRY_ID) || power.equals(ModAbilities.ABSORPTION_ID)) continue;
            for (AbilitySlot slot : AbilitySlot.values()) {
                if (entry.getValue().actions().get(slot) == null) continue;
                presses.add(new Press(power, slot, false));
                presses.add(new Press(power, slot, true));
            }
        }
        presses.sort(Comparator.comparing((Press p) -> p.power.getPath()).thenComparing(p -> p.slot).thenComparing(p -> p.shift));
        List<String> gaps = new ArrayList<>();
        int[] at = {0, 0, 0};
        Object[] live = new Object[3];
        // One press at a time: the owner's, held half a second and stopped; then the empath's, the same.
        h.onEachTick(() -> {
            if (at[0] >= presses.size()) {
                if (at[2]++ > 0) return;
                if (gaps.isEmpty()) h.succeed();
                else h.fail(gaps.size() + " moves an owner can use but an empath's Echo can't:\n  " + String.join("\n  ", gaps));
                return;
            }
            Press press = presses.get(at[0]);
            int tick = at[1]++;
            if (tick == 0) {
                ServerPlayer owner = owner(h, press.power);
                Mob target = target(h, owner);
                String refused = press(owner, press, false);
                log("owner " + press.name() + ": " + (refused == null ? "started" : refused));
                live[0] = owner; live[1] = refused; live[2] = target;
            } else if (tick == HOLD) {
                ServerPlayer owner = (ServerPlayer) live[0];
                boolean ownerStarted = live[1] == null, ownerHeld = ownerStarted && held(owner, press, false);
                stop(owner, press, false);
                ((Mob) live[2]).discard();
                if (!ownerStarted) { at[0]++; at[1] = 0; return; }
                ServerPlayer empath = empath(h, press.power);
                Mob target = target(h, empath);
                String refused = press(empath, press, true);
                log("empath " + press.name() + ": " + (refused == null ? "started" : refused) + " (owner held " + ownerHeld + ")");
                live[0] = empath; live[1] = ownerHeld; live[2] = target;
                if (refused != null) {
                    gaps.add(press.name() + ": starts for its owner, the Echo is " + refused);
                    stop(empath, press, true);
                    target.discard();
                    at[0]++; at[1] = 0;
                }
            } else if (tick == 2 * HOLD) {
                ServerPlayer empath = (ServerPlayer) live[0];
                boolean ownerHeld = (Boolean) live[1], empathHeld = held(empath, press, true);
                log("empath " + press.name() + " held " + empathHeld);
                stop(empath, press, true);
                ((Mob) live[2]).discard();
                if (ownerHeld && !empathHeld) gaps.add(press.name() + ": still held for its owner after " + HOLD + " ticks, the Echo's has ended");
                at[0]++; at[1] = 0;
            }
        });
    }
}
