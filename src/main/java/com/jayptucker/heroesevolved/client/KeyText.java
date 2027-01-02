package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ConfiguredText;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Text that names keys, as the player has them bound now. */
public final class KeyText {
    private KeyText() {}

    /** A key's name, or that it has none. */
    public static Component key(KeyMapping mapping) {
        return mapping.isUnbound() ? Component.translatable("tip.heroesevolved.unbound") : mapping.getTranslatedKeyMessage();
    }

    /**
     * The text under {@code translationKey} with the keys in it, resolved when drawing, so rebinding never leaves stale
     * instructions. %1$s is the hero menu's, %2$s ability key 1, %3$s the player list's (it opens out the panel on the right
     * of the screen), %4$s Sneak, %5$s Combo, %6$s Attack, %7$s to %9$s Left, Right and Back, %10$s Jump, %11$s Sprint,
     * %12$s the memory wheel's, %13$s the Super's and %14$s Movement. Configured values ({@link ConfiguredText}) follow from %15$s.
     */
    public static Component text(String translationKey) {
        Minecraft mc = Minecraft.getInstance();
        Component powers = ModKeyMappings.OPEN_POWERS.isUnbound() ? Component.translatable("tip.heroesevolved.inventory_shortcut") : key(ModKeyMappings.OPEN_POWERS);
        return ConfiguredText.translatable(translationKey, powers, key(ModKeyMappings.ABILITY_1),
                key(mc.options.keyPlayerList), key(mc.options.keyShift), key(ModKeyMappings.COMBO),
                key(mc.options.keyAttack), key(mc.options.keyLeft), key(mc.options.keyRight), key(mc.options.keyDown),
                key(mc.options.keyJump), key(mc.options.keySprint), key(ModKeyMappings.MEMORY_WHEEL), key(ModKeyMappings.SUPER),
                key(ModKeyMappings.MOVEMENT));
    }
}
