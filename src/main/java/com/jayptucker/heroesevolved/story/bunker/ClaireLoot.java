package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Map;

/**
 * Puts Claire's next days ({@link ClaireJournals}) into a ruin's chest the first time it is opened. The amounts are in
 * {@code data/heroesevolved/loot_modifiers/claire_journals.json}, keyed by loot table: the whole part is how many are
 * always there, the fraction the chance of one more (her refuge 3, the Bennet house 1, an ordinary ruin 0.6). Which
 * days depends on who opens it: the first ones that player has not found.
 */
public final class ClaireLoot extends LootModifier {
    public static final MapCodec<ClaireLoot> CODEC = RecordCodecBuilder.mapCodec(inst -> codecStart(inst)
            .and(Codec.unboundedMap(ResourceLocation.CODEC, Codec.FLOAT).fieldOf("amounts").forGetter(m -> m.amounts))
            .apply(inst, ClaireLoot::new));

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, HeroesEvolved.MOD_ID);
    static {
        SERIALIZERS.register("claire_journals", () -> CODEC);
    }

    public static void register(IEventBus bus) { SERIALIZERS.register(bus); }

    private final Map<ResourceLocation, Float> amounts;

    ClaireLoot(LootItemCondition[] conditions, Map<ResourceLocation, Float> amounts) {
        super(conditions);
        this.amounts = Map.copyOf(amounts);
    }

    /** How many of her days this table gives, for a roll of {@code random} in [0, 1). */
    public static int count(float amount, float random) {
        int whole = (int) Math.floor(amount);
        return whole + (random < amount - whole ? 1 : 0);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Float amount = amounts.get(context.getQueriedLootTableId());
        if (amount == null) return loot;
        int count = count(amount, context.getRandom().nextFloat());
        if (count <= 0) return loot;
        ServerPlayer player = context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p ? p : null;
        // Written as she is found: a world where the way back took Peter remembers her days that way (books already found stay).
        boolean taken = com.jayptucker.heroesevolved.story.companion.PeterData.taken(context.getLevel().getServer());
        for (ClaireJournals.Day day : ClaireJournals.next(player, count)) loot.add(ClaireJournals.book(day, taken));
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
