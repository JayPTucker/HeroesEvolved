package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.shapeshift.ShapeshiftTraits.Trait;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.jetbrains.annotations.Nullable;

/**
 * What a creature has that's worth having: twelve kinds of part, three for each of the four places one can go. A part does what it did
 * for them. {@link #of} says which kind a creature gives for each place: the ones we know by name first, then by the body (how hard it
 * hits, how it stands, what it can do), so another mod's creatures have parts too.
 */
public enum PartKind {
    /** Throws. Cuts, and gets past a shield. Reaches, and pulls. */
    CLUB(Slot.ARM), CLAW(Slot.ARM), TENTACLE(Slot.ARM),
    /** Jump. Run, and kick. Go up walls. */
    SPRINGS(Slot.LEGS), HOOVES(Slot.LEGS), CLIMBERS(Slot.LEGS),
    /** Shuts. Prick. Bounces. */
    SHELL(Slot.HIDE), SPINES(Slot.HIDE), JELLY(Slot.HIDE),
    /** Hold on. Ram. Find things. */
    JAWS(Slot.HEAD), HORNS(Slot.HEAD), EARS(Slot.HEAD);

    /** Where on you it goes, and which key it is. */
    public enum Slot {
        ARM, LEGS, HIDE, HEAD;
        public static final Slot[] ALL = values();
        public String key() { return name().toLowerCase(java.util.Locale.ROOT); }
        public static @Nullable Slot of(String key) { for (Slot s : ALL) if (s.key().equals(key)) return s; return null; }
    }
    public static final PartKind[] ALL = values();
    public final Slot slot;
    PartKind(Slot slot) { this.slot = slot; }
    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    /** What {@code e} has to put there, or null. Never a person's, and never a boss's without having beaten it ({@link Bestiary}). */
    public static @Nullable PartKind of(@Nullable LivingEntity e, Slot slot) {
        if (e == null || e instanceof Player) return null;
        return switch (slot) { case ARM -> arm(e); case LEGS -> legs(e); case HIDE -> hide(e); case HEAD -> head(e); };
    }
    private static double attack(LivingEntity e) { return e.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? e.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0; }
    private static double armour(LivingEntity e) { return e.getAttributes().hasAttribute(Attributes.ARMOR) ? e.getAttributeValue(Attributes.ARMOR) : 0; }
    private static boolean ours(Entity e) { return ShapeshiftForms.id(e.getType()).getNamespace().equals("minecraft"); }
    /** Stands on four legs, by the look of it: no hands, wider than it's tall or nearly, and it walks. */
    private static boolean fourLegged(LivingEntity e) {
        return !ShapeshiftGeometry.handed(e) && !(e instanceof WaterAnimal) && !(e instanceof FlyingMob) && !(e instanceof FlyingAnimal) && !(e instanceof Slime) && e.getBbHeight() < 2.6F && e.getBbHeight() >= .6F && e.getBbHeight() < e.getBbWidth() * 2.2F;
    }

    private static @Nullable PartKind arm(LivingEntity e) {
        if (e instanceof Squid || e instanceof EnderMan || e instanceof WitherBoss) return TENTACLE;
        if (e instanceof IronGolem || e instanceof Ravager || e instanceof Warden || e instanceof Hoglin || e instanceof Zoglin || e instanceof Zombie || e instanceof SnowGolem || e instanceof Panda) return CLUB;
        if (e instanceof PolarBear || e instanceof Wolf || e instanceof Cat || e instanceof Ocelot || e instanceof Fox || e instanceof Axolotl || e instanceof Parrot || e instanceof Phantom || e instanceof EnderDragon || e instanceof AbstractSkeleton || e instanceof Turtle) return CLAW;
        if (ours(e)) return null;
        double hits = attack(e);
        return hits >= 7 || hits > 0 && e.getBbWidth() > 1.35F ? CLUB : e instanceof WaterAnimal && e.getBbWidth() >= .7F ? TENTACLE : hits > 0 ? CLAW : null;
    }
    private static @Nullable PartKind legs(LivingEntity e) {
        if (e instanceof Rabbit || e instanceof Goat || e instanceof Frog || e instanceof Cat || e instanceof Ocelot || e instanceof Fox || e instanceof Breeze || e instanceof Slime) return SPRINGS;
        if (e instanceof Spider || e instanceof Silverfish || e instanceof Endermite) return CLIMBERS;
        if (e instanceof AbstractHorse || e instanceof Hoglin || e instanceof Zoglin || e instanceof Cow || e instanceof Pig || e instanceof Sheep || e instanceof Ravager || e instanceof Strider) return HOOVES;
        if (ours(e)) return null;
        if (ShapeshiftTraits.of(e).contains(Trait.CLIMB) || e instanceof Enemy && e.getBbHeight() < 1.1F && e.getBbWidth() >= e.getBbHeight()) return CLIMBERS;
        if (e.getAttributes().hasAttribute(Attributes.JUMP_STRENGTH) && e.getAttributeValue(Attributes.JUMP_STRENGTH) > .5) return SPRINGS;
        return fourLegged(e) ? HOOVES : null;
    }
    private static @Nullable PartKind hide(LivingEntity e) {
        if (e instanceof Slime) return JELLY;
        if (e instanceof Pufferfish || e instanceof Guardian || e instanceof EnderDragon) return SPINES;
        if (e instanceof Turtle || e instanceof Armadillo || e instanceof Shulker || e instanceof IronGolem || e instanceof WitherBoss) return SHELL;
        if (ours(e)) return null;
        return armour(e) >= 4 ? SHELL : null;
    }
    private static @Nullable PartKind head(LivingEntity e) {
        if (e instanceof Goat || e instanceof Ravager || e instanceof Cow || e instanceof EnderDragon) return HORNS;
        if (e instanceof Bat || e instanceof Warden || e instanceof Fox || e instanceof Rabbit || e instanceof AbstractHorse && !(e instanceof Llama) || e instanceof Llama || e instanceof Cat || e instanceof Ocelot || e instanceof AbstractPiglin || e instanceof Pig) return EARS;
        if (e instanceof Wolf || e instanceof Hoglin || e instanceof Zoglin || e instanceof PolarBear || e instanceof Spider || e instanceof Zombie || e instanceof Dolphin || e instanceof AbstractFish || e instanceof Axolotl || e instanceof WitherBoss) return JAWS;
        if (ours(e)) return null;
        Set<Trait> t = ShapeshiftTraits.of(e);
        if (t.contains(Trait.SCENT) || t.contains(Trait.VIBRATIONS)) return EARS;
        return attack(e) >= 3 ? JAWS : fourLegged(e) ? EARS : null;
    }
}
