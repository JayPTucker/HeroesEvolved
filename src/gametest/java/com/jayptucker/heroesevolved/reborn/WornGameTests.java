package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.absorption.AbsorptionGameTests;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.WornOutPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Two days worn out, for whoever held the shield up. That the Endborn come for them is {@code nights/NightsGameTests}. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class WornGameTests {
    private WornGameTests() {}

    /** A third of their stamina for a day and two thirds for the next, back half as fast; it is kept with the world, and then it is over. */
    @GameTest(template = "rewind_empty", batch = "reborn.worn", timeoutTicks = 60)
    public static void twoDaysOfIt(GameTestHelper h) {
        ServerPlayer p = AbsorptionGameTests.player(h, "worn-out"), q = AbsorptionGameTests.player(h, "worn-not");
        RebornData data = RebornData.get(p.server);
        try {
            for (ServerPlayer one : List.of(p, q)) one.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            int full = PlayerEnergyService.getMaximumEnergy(p);
            double fills = PlayerEnergyService.regenerationPerSecond(p);
            PlayerEnergyService.restore(p, full);
            Worn.out(p, Worn.LASTS);
            h.assertTrue(Worn.stage(p) == 1 && !Worn.out(q) && PlayerEnergyService.getEnergy(p) == 0, "They have nothing left, and it is only them: " + PlayerEnergyService.getEnergy(p));
            h.assertTrue(PlayerEnergyService.getMaximumEnergy(p) == Math.round(full / 3D) && PlayerEnergyService.getMaximumEnergy(q) == full, "A third of it: " + PlayerEnergyService.getMaximumEnergy(p) + " of " + full);
            h.assertTrue(Math.abs(PlayerEnergyService.regenerationPerSecond(p) - fills / 2) < .001, "Half as fast: " + PlayerEnergyService.regenerationPerSecond(p) + " of " + fills);

            // It is kept with the world.
            RebornData again = RebornData.load(data.save(new CompoundTag(), p.registryAccess()), p.registryAccess());
            h.assertTrue(again.worn.getOrDefault(p.getUUID(), 0) == Worn.LASTS && again.worn.size() == data.worn.size(), "Written down: " + again.worn);

            // Only while they are here, and by the tick.
            Worn.rests(List.of(q), Worn.HALF);
            h.assertTrue(Worn.left(p) == Worn.LASTS, "Not while they are away");
            Worn.rests(List.of(p, q), Worn.HALF);
            h.assertTrue(Worn.stage(p) == 2 && PlayerEnergyService.getMaximumEnergy(p) == Math.round(full * 2 / 3D), "Two thirds: " + PlayerEnergyService.getMaximumEnergy(p));
            Worn.rests(List.of(p, q), Worn.HALF - 1);
            h.assertTrue(Worn.out(p) && Worn.describe(p.server).contains("1 min"), "Nearly: " + Worn.describe(p.server));
            Worn.rests(List.of(p, q), 20);
            h.assertTrue(!Worn.out(p) && PlayerEnergyService.getMaximumEnergy(p) == full && Math.abs(PlayerEnergyService.regenerationPerSecond(p) - fills) < .001 && data.worn.isEmpty(), "All of it again: " + data.worn);

            // Gone back to before it, the story hasn't cost them anything yet.
            Worn.out(p, Worn.LASTS);
            Worn.over(p.server);
            h.assertTrue(data.worn.isEmpty(), "Nobody is, before the last night");

            for (String key : List.of("0", "1", "2", "super")) h.assertTrue(Language.getInstance().has("reborn.heroesevolved.worn." + key), "It is written down: " + key);
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), p.registryAccess());
            WornOutPayload.STREAM_CODEC.encode(buf, new WornOutPayload(12, 2));
            h.assertTrue(WornOutPayload.STREAM_CODEC.decode(buf).equals(new WornOutPayload(12, 2)), "It gets there");
            buf.release();
        } finally {
            Worn.out(p, 0);
            p.discard();
            q.discard();
        }
        h.succeed();
    }
}
