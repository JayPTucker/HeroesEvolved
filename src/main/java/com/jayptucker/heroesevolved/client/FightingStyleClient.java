package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.jayptucker.heroesevolved.network.FightingStylePayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Set;

/**
 * The hands and feet of a power that fights (Pyrokinesis, Electrokinesis, Hydrokinesis). A left click with no weapon or
 * tool in hand (combat/Fists) that isn't digging a block throws the next strike of the power's style instead of a punch;
 * holding the Movement key (Left Alt unless rebound) and pressing Strafe Left, Strafe Right or Back dodges that way
 * ({@link KeyChord}). In the air on Flight the same keys roll instead ({@link FlightRollClient}), so one press never does
 * both. Both can be switched off in the client config. The server decides what each one does.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FightingStyleClient {
    /** The powers with a fighting style (see combat/FightingStyles). */
    private static final Set<ResourceLocation> STYLED = Set.of(ModAbilities.PYROKINESIS_ID, ModAbilities.ELECTROKINESIS_ID,
            ModAbilities.HYDROKINESIS_ID, ModAbilities.SUPERSPEED_ID, ModAbilities.CRYOKINESIS_ID,
            ModAbilities.PHASING_ID, ModAbilities.REGENERATION_ID, ModAbilities.INVISIBILITY_ID, ModAbilities.TELEKINESIS_ID,
            ModAbilities.VIBE_ID, ModAbilities.AURORA_ID, ModAbilities.SUNBORN_ID, ModAbilities.WORLDWALKING_ID, ModAbilities.REDSHIFT_ID,
            ModAbilities.HEAVYWEIGHT_ID,
            ModAbilities.SHADE_ID,
            ModAbilities.SONIC_RESONANCE_ID,
            ModAbilities.OVERGROWTH_ID,
            ModAbilities.ENTROPY_ID,
            ModAbilities.DUPLICATION_ID,
            ModAbilities.MIRAGE_ID);
    /** The client sends no faster than the quickest strike the server allows. */
    private static final int STRIKE_EVERY = 4;
    private static final KeyChord DODGES = new KeyChord(4);
    private static long lastStrike = Long.MIN_VALUE;

    private FightingStyleClient() {}

    public static boolean styled() {
        if (ClientPowerState.getSnapshot().abilities().stream().anyMatch(a -> a.unlocked() && STYLED.contains(a.abilityId())))
            return true;
        // An empath fights with the style of whatever power they are channeling.
        var memory = com.jayptucker.heroesevolved.network.ClientMimicMemory.get();
        if (memory.selected() < 0 || memory.selected() >= memory.slots().size()) return false;
        // The memory sends a power's path alone (its namespace is always the mod's).
        String path = memory.slots().get(memory.selected()).power();
        return STYLED.stream().anyMatch(id -> id.getPath().equals(path));
    }

    private static boolean free(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.screen == null && !mc.isPaused() && mc.player.isAlive()
                && !mc.player.isSpectator() && TelepathyClient.role() == 0
                // Out of the body in a vision (adventure mode since Trello #278): no strikes or dodges there.
                && !com.jayptucker.heroesevolved.client.effects.VibeVisionClient.active();
    }

    @SubscribeEvent
    public static void click(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isAttack() || event.getHand() != InteractionHand.MAIN_HAND || !free(mc)
                || !ClientVisualSettings.STYLE_STRIKES.get() || com.jayptucker.heroesevolved.combat.Fists.blocksStrikes(mc.player.getMainHandItem())
                || !styled()) return;
        // A block under the crosshair is still dug by hand.
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        long now = mc.level.getGameTime();
        if (lastStrike != Long.MIN_VALUE && now - lastStrike < STRIKE_EVERY && now >= lastStrike) return;
        lastStrike = now;
        int target = mc.hitResult instanceof EntityHitResult hit ? hit.getEntity().getId() : -1;
        ClientBeats.blow();
        PacketDistributor.sendToServer(new FightingStylePayload(FightingStylePayload.STRIKE, target));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!free(mc) || !ClientVisualSettings.STYLE_DODGES.get() || !styled() || FlightRollClient.status() != null) {
            DODGES.reset();
            return;
        }
        // Forward is the lunge (Trello #252): FightingStyles.Dodge's order.
        KeyMapping[] keys = {mc.options.keyLeft, mc.options.keyRight, mc.options.keyDown, mc.options.keyUp};
        DODGES.poll(com.jayptucker.heroesevolved.input.ModKeyMappings.MOVEMENT, keys,
                i -> PacketDistributor.sendToServer(new FightingStylePayload(FightingStylePayload.DODGE, i)));
    }
}
