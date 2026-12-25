package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/**
 * {@code heroesevolved:sun_struck}, for loot: the new world's sun has been struck ({@link FlareWatch#struck}). A chest is filled as it is first
 * opened, so a relay station found before that day has only a quiet log in it ({@code tools/generate-outpost-papers.py}).
 */
public record SunStruck() implements LootItemCondition {
    public static final SunStruck INSTANCE = new SunStruck();
    private static final DeferredRegister<LootItemConditionType> TYPES = DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, HeroesEvolved.MOD_ID);
    private static final Supplier<LootItemConditionType> TYPE = TYPES.register("sun_struck", () -> new LootItemConditionType(MapCodec.unit(INSTANCE)));

    public static void register(IEventBus bus) { TYPES.register(bus); }

    @Override public LootItemConditionType getType() { return TYPE.get(); }
    @Override public boolean test(LootContext context) { return FlareWatch.struck(context.getLevel().getServer()); }
}
