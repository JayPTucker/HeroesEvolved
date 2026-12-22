package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Who is falling upward: the one question both sides ask ({@link #is}). It is read off the body's own gravity, which the
 * game already tells every client, so nothing else is sent. Someone turned over stands on the ceiling, so their eyes are
 * at the other end of them: that is told to the game as their size, and so aiming, reach and the camera all agree. The
 * drawing (the body and the view turning over) is {@code client/OverturnedView}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Overturned {
    private static final ResourceLocation PULL = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hold_turned");
    /** Whose eyes were last set for being turned. One map a side: in single-player both sides' bodies share an id, and are equal by it. */
    private static final Map<Player, Boolean> SERVER = new WeakHashMap<>(), CLIENT = new WeakHashMap<>();

    private Overturned() {}

    static void turn(LivingEntity e) {
        AttributeInstance g = e.getAttribute(Attributes.GRAVITY);
        if (g != null && !g.hasModifier(PULL)) g.addTransientModifier(new AttributeModifier(PULL, FreighterGeometry.TURN_PULL, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
    static void free(LivingEntity e) {
        AttributeInstance g = e.getAttribute(Attributes.GRAVITY);
        if (g != null) g.removeModifier(PULL);
    }

    /** Whether {@code e} is standing on (or falling to) the ceiling. Someone flying isn't: nothing pulls at them. */
    public static boolean is(LivingEntity e) {
        // A body being made asks its size before it has any attributes.
        if (e.getAttributes() == null || e instanceof Player p && (p.isSpectator() || p.getAbilities().flying)) return false;
        AttributeInstance g = e.getAttribute(Attributes.GRAVITY);
        return g != null && g.hasModifier(PULL);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void size(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof Player p) || !is(p)) return;
        EntityDimensions size = event.getNewSize();
        event.setNewSize(size.withEyeHeight(size.height() - size.eyeHeight()));
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        Map<Player, Boolean> set = p.level().isClientSide ? CLIENT : SERVER;
        boolean now = is(p);
        if (now == set.containsKey(p)) return;
        if (now) set.put(p, true); else set.remove(p);
        p.refreshDimensions();
    }
}
