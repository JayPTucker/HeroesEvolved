package com.jayptucker.heroesevolved.events;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.skills.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SkillTreeEvents {
    @SubscribeEvent public static void damage(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || EclipseService.arePowersSuppressed(player)) return;
        PlayerAbilityService.getData(player).assignedPower().filter(e -> e.getValue().isUnlocked()).ifPresent(e ->
                event.setAmount(event.getAmount() * (float) (1 + SkillTreeService.bonus(player, e.getKey(), 1))));
    }
}
