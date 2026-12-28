package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.annotation.ElementType;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code -Dheroes.preview.reversed=true}, with any preview: the mod's listeners are called the other way round. Two of them at one
 * priority are called in the order their classes are found, which in a packed jar isn't the order of a development game, so what
 * depends on it looks right in every preview and wrong for a player (the Dragon's words under its film's black bars, December 28,
 * 2026). Whatever changes between a run with this and a run without it needs a priority of its own.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ReversedListeners {
    private static boolean done = !Boolean.getBoolean("heroes.preview.reversed");

    private ReversedListeners() {}

    @SubscribeEvent public static void once(ClientTickEvent.Pre event) throws ClassNotFoundException {
        if (done) return;
        done = true;
        List<Class<?>> found = new ArrayList<>();
        var scan = ModList.get().getModFileById(HeroesEvolved.MOD_ID).getFile().getScanResult();
        for (var one : scan.getAnnotatedBy(EventBusSubscriber.class, ElementType.TYPE).toList())
            if (String.valueOf(one.annotationData().getOrDefault("value", "CLIENT")).contains("CLIENT")) found.add(Class.forName(one.clazz().getClassName()));
        int turned = 0;
        for (Class<?> listener : found.reversed()) {
            // (The mod's own bus calls its listeners once, as the game starts: that is over.)
            if (!ours(listener)) continue;
            NeoForge.EVENT_BUS.unregister(listener);
            NeoForge.EVENT_BUS.register(listener);
            turned++;
        }
        PreviewQuiet.report("PREVIEW_REVERSED " + turned + " classes' listeners are called the other way round");
    }

    private static boolean ours(Class<?> listener) {
        boolean any = false;
        for (Method m : listener.getDeclaredMethods()) {
            if (!m.isAnnotationPresent(SubscribeEvent.class)) continue;
            if (IModBusEvent.class.isAssignableFrom(m.getParameterTypes()[0])) return false;
            any = true;
        }
        return any;
    }
}
