package othermod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Somebody else's mod, as far as {@code story/sylar/Meddling} can tell: it stands outside this mod's packages, and its jar
 * under a namespace of its own. Each method is what a real mod does to hold a creature (a mob jar, a stasis chamber, a
 * root spell, a seat, a lasso, a shrink ray), written the way they write it.
 */
public final class Traps {
    /** A mob jar: used on a creature, it takes it out of the world and keeps it. */
    public static final class Jar extends Item {
        public int caught;
        Jar() { super(new Properties()); }
        @Override public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
            if (player.level().isClientSide) return InteractionResult.SUCCESS;
            caught++;
            target.discard();
            return InteractionResult.SUCCESS;
        }
    }
    public static final Jar JAR = new Jar();
    /** Whose ticks a stasis field of theirs cancels. */
    public static final Set<UUID> STASIS = new HashSet<>();

    private Traps() {}

    public static void takes(Entity e) { e.discard(); }
    public static boolean seats(Entity e, Entity seat) { return e.startRiding(seat, true); }
    public static void leads(Mob mob, Entity holder) { mob.setLeashedTo(holder, true); }
    public static boolean roots(LivingEntity e, Entity by) { return e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 9), by); }
    public static boolean poisons(LivingEntity e, Entity by) { return e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), by); }
    public static void switchesOff(Mob mob) { mob.setNoAi(true); }
    public static void weighs(LivingEntity e) {
        e.getAttribute(Attributes.MOVEMENT_SPEED).addTransientModifier(new AttributeModifier(ResourceLocation.fromNamespaceAndPath("othermod", "weight"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    /** As Apothic Attributes does to any blinded mob: it no longer looks for a way further than its own feet. */
    public static void blinds(LivingEntity e) {
        e.getAttribute(Attributes.FOLLOW_RANGE).addTransientModifier(new AttributeModifier(ResourceLocation.withDefaultNamespace("effect.blindness"), -3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    /** His way of walking finds nowhere to set out from, as in another mod's fence, or ({@code finds}) does again. */
    public static void walks(Mob mob, boolean finds) { mob.setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WALKABLE, finds ? 0 : -1); }
    public static Entity sendsAway(Entity e, ServerLevel to) {
        return e.changeDimension(new DimensionTransition(to, new Vec3(0, 100, 0), Vec3.ZERO, 0, 0, DimensionTransition.DO_NOTHING));
    }
    public static boolean letsOut(ServerLevel level, Entity copy) { return level.addFreshEntity(copy); }

    @EventBusSubscriber(modid = "heroesevolved")
    public static final class Field {
        @SubscribeEvent public static void holds(EntityTickEvent.Pre event) { if (STASIS.contains(event.getEntity().getUUID())) event.setCanceled(true); }
    }

    @EventBusSubscriber(modid = "heroesevolved", bus = EventBusSubscriber.Bus.MOD)
    public static final class Shelf {
        @SubscribeEvent public static void register(RegisterEvent event) { event.register(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("othermod", "jar"), () -> JAR); }
    }
}
