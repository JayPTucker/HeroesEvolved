package com.jayptucker.heroesevolved.foretold;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Map;

/**
 * Puts one of Isaac's unfinished canvases ({@link Foretold}, {@link Painting}) in a ruin's chest when it is first opened:
 * always in his studio, often in the Bennet house, sometimes in a burnt or collapsed house. The chances are in
 * {@code data/heroesevolved/loot_modifiers/isaac_paintings.json}, keyed by loot table. The painting is made when the
 * chest is filled, so it shows the land around that chest.
 */
public final class IsaacLoot extends LootModifier {
    public static final MapCodec<IsaacLoot> CODEC = RecordCodecBuilder.mapCodec(inst -> codecStart(inst)
            .and(Codec.unboundedMap(ResourceLocation.CODEC, Codec.FLOAT).fieldOf("chances").forGetter(m -> m.chances))
            .apply(inst, IsaacLoot::new));

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, HeroesEvolved.MOD_ID);
    static {
        SERIALIZERS.register("isaac_paintings", () -> CODEC);
    }

    public static void register(IEventBus bus) { SERIALIZERS.register(bus); }

    private final Map<ResourceLocation, Float> chances;

    IsaacLoot(LootItemCondition[] conditions, Map<ResourceLocation, Float> chances) {
        super(conditions);
        this.chances = Map.copyOf(chances);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Float chance = chances.get(context.getQueriedLootTableId());
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
        if (chance == null || origin == null || !com.jayptucker.heroesevolved.events.WorldEvent.PAINTINGS.on(context.getLevel()) || context.getRandom().nextFloat() >= chance) return loot;
        ItemStack painting = Foretold.foretell(context.getLevel(), BlockPos.containing(origin), context.getRandom(), null,
                1 + context.getRandom().nextInt(2));
        if (!painting.isEmpty()) loot.add(painting);
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
