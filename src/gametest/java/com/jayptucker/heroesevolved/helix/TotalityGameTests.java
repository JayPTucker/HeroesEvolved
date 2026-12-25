package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.events.Ringlight;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Eclipse armour's Totality ({@link Totality}): every power round the wearer goes quiet but theirs, friend's and foe's; it takes the
 * whole charged set; it burns Corona only while it holds somebody, and goes out with the last of it; a boss is held for as long as a
 * dampener round would hold it and then not again for a while. And what the armour itself is worth. Each has a batch of its own: it
 * reaches further than one test's ground.
 */
@GameTestHolder(HeroesEvolved.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TotalityGameTests {
    private TotalityGameTests() {}

    private static void wear(ServerPlayer p, boolean charged) {
        ArmorItem[] set = {HelixItems.ECLIPSE_HELM.get(), HelixItems.ECLIPSE_CUIRASS.get(), HelixItems.ECLIPSE_GREAVES.get(), HelixItems.ECLIPSE_SABATONS.get()};
        for (int i = 0; i < 4; i++) p.setItemSlot(EclipseArmour.ORDER[i], charged ? EclipseArmour.charged(set[i]) : new ItemStack(set[i]));
    }

    private static Pillager gifted(NewHero hero, double x, double z) {
        Pillager foe = hero.foe(x, z, true);
        GiftedMobs.bestow(foe, ModAbilities.PYROKINESIS_ID, Rarity.RARE, true, Gift.Origin.WILD, null, "Firestarter");
        return foe;
    }

    private static void end(NewHero... heroes) { Totality.clear(); for (NewHero hero : heroes) hero.clean(); }

    @GameTest(template = "rewind_empty", batch = "helix.totality.armour", timeoutTicks = 20)
    public static void theArmourIsWorthThirtyWithNoCoronaInIt(GameTestHelper h) {
        NewHero hero = new NewHero(h, ModAbilities.AURORA_ID, 10, true);
        try {
            h.assertTrue(HelixItems.ECLIPSE_CUIRASS.get().getDefense() == 12, "The chestplate alone gives 12: " + HelixItems.ECLIPSE_CUIRASS.get().getDefense());
            wear(hero.p, false);
            hero.p.doTick();
            h.assertTrue(hero.p.getArmorValue() == 30, "A set gives 30, all the game counts: " + hero.p.getArmorValue());
            h.assertTrue(hero.p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 16, "And 16 toughness: " + hero.p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
            h.succeed();
        } finally { end(hero); }
    }

    @GameTest(template = "rewind_empty", batch = "helix.totality.round", timeoutTicks = 60)
    public static void everyPowerNearGoesQuietButTheWearers(GameTestHelper h) {
        NewHero wearer = new NewHero(h, ModAbilities.AURORA_ID, 10, true), friend = new NewHero(h, ModAbilities.SUNBORN_ID, 10, true);
        try {
            wearer.ally(friend);
            friend.p.setPos(wearer.p.position().add(6, 0, 0));
            Pillager near = gifted(wearer, 0, 8), far = gifted(wearer, 0, Totality.REACH + 3);
            Totality.toggle(wearer.p);
            h.assertTrue(!Totality.on(wearer.p), "With no Eclipse armour the key does nothing");
            wear(wearer.p, false);
            Totality.toggle(wearer.p);
            h.assertTrue(!Totality.on(wearer.p) && !wearer.told.equals("nothing"), "Dormant, it won't come on, and says so: " + wearer.told);
            wear(wearer.p, true);
            wearer.p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            Totality.toggle(wearer.p);
            h.assertTrue(!Totality.on(wearer.p), "Nor with a piece missing");
            wear(wearer.p, true);
            Totality.toggle(wearer.p);
            h.assertTrue(Totality.on(wearer.p), "A whole charged set: on (" + wearer.told + ")");
            h.assertTrue(!Dampening.dampened(wearer.p), "The wearer keeps their own power");
            h.assertTrue(Dampening.dampened(friend.p) && Dampening.dampened(near), "A friend's and a foe's go quiet: " + Dampening.dampened(friend.p) + ", " + Dampening.dampened(near));
            h.assertTrue(!Dampening.dampened(far), "Out of its reach nothing does");
            h.assertTrue(Totality.holding(wearer.p) == 2, "It holds those two: " + Totality.holding(wearer.p));
            // Two of them quiet each other.
            wear(friend.p, true);
            Totality.toggle(friend.p);
            h.assertTrue(Dampening.dampened(wearer.p) && Dampening.dampened(friend.p), "Two wearers quiet each other");
            Totality.toggle(friend.p);
            Totality.toggle(wearer.p);
            h.assertTrue(!Totality.on(wearer.p) && !Dampening.dampened(friend.p) && !Dampening.dampened(near), "Off, and every power is back");
            h.succeed();
        } finally { end(wearer, friend); }
    }

    @GameTest(template = "rewind_empty", batch = "helix.totality.corona", timeoutTicks = 200)
    public static void itBurnsCoronaOnlyWhileItHoldsSomebody(GameTestHelper h) {
        NewHero wearer = new NewHero(h, ModAbilities.AURORA_ID, 10, true);
        wear(wearer.p, true);
        Totality.toggle(wearer.p);
        Pillager[] foe = new Pillager[1];
        wearer.after(Totality.EVERY + 10, () -> {
            h.assertTrue(Totality.on(wearer.p) && EclipseArmour.charge(wearer.p) == EclipseArmour.SET, "With nobody in it, it costs nothing: " + EclipseArmour.charge(wearer.p));
            foe[0] = gifted(wearer, 0, 5);
        });
        wearer.after(Totality.EVERY * 2 + 20, () -> {
            h.assertTrue(EclipseArmour.charge(wearer.p) == EclipseArmour.SET - 1, "Holding one costs a Corona every three seconds: " + EclipseArmour.charge(wearer.p));
            // The last of the chestplate's Corona.
            EclipseArmour.set(wearer.p.getItemBySlot(EquipmentSlot.CHEST), 0);
        });
        h.runAfterDelay(Totality.EVERY * 2 + 24, () -> {
            try {
                h.assertTrue(!Totality.on(wearer.p) && !Dampening.dampened(foe[0]), "With the chestplate spent it goes out");
                h.succeed();
            } finally { end(wearer); }
        });
    }

    /** With a Ringfire Core in the chestplate it is a ring of fire: nobody goes quiet, friends are strengthened and foes are not, and it burns whether anybody is there or not. */
    @GameTest(template = "rewind_empty", batch = "helix.totality.ring", timeoutTicks = 160)
    public static void aRingfireCoreMakesItARingOfFire(GameTestHelper h) {
        NewHero wearer = new NewHero(h, ModAbilities.AURORA_ID, 10, true), friend = new NewHero(h, ModAbilities.SUNBORN_ID, 10, true), stranger = new NewHero(h, ModAbilities.SHADE_ID, 10, true);
        wearer.ally(friend);
        friend.p.setPos(wearer.p.position().add(6, 0, 0));
        stranger.p.setPos(wearer.p.position().add(-6, 0, 0));
        Pillager foe = gifted(wearer, 0, 8);
        wear(wearer.p, true);
        ItemStack chest = wearer.p.getItemBySlot(EquipmentSlot.CHEST);
        chest.set(com.jayptucker.heroesevolved.ore.OreItems.CORE.get(), com.jayptucker.heroesevolved.ore.Gift.RINGFIRE);
        wearer.check(() -> {
            h.assertTrue(com.jayptucker.heroesevolved.ore.Gift.of(new ItemStack(com.jayptucker.heroesevolved.ore.OreItems.RINGFIRE_CORE.get())) == com.jayptucker.heroesevolved.ore.Gift.RINGFIRE, "The core is the ring's");
            Totality.toggle(wearer.p);
            h.assertTrue(Totality.on(wearer.p), "On: " + wearer.told);
            h.assertTrue(!Dampening.dampened(friend.p) && !Dampening.dampened(foe) && !Dampening.dampened(stranger.p) && !Dampening.dampened(wearer.p), "Nobody's power goes quiet");
            h.assertTrue(Ringlight.lit(wearer.p) && Ringlight.lit(friend.p), "The wearer and a friend stand in its light");
            h.assertTrue(!Ringlight.lit(stranger.p) && !Ringlight.lit(foe) && Totality.holding(wearer.p) == 1, "a stranger and a foe don't");
            // (It has its power, and would burn Corona of its own out of them.)
            foe.discard();
        });
        wearer.after(Totality.RING_EVERY * 3 + 5, () -> {
            h.assertTrue(EclipseArmour.charge(wearer.p) == EclipseArmour.SET - 3, "It burns a Corona a second: " + EclipseArmour.charge(wearer.p));
            chest.remove(com.jayptucker.heroesevolved.ore.OreItems.CORE.get());
        });
        h.runAfterDelay(Totality.RING_EVERY * 3 + 25, () -> {
            try {
                h.assertTrue(!Totality.on(wearer.p), "With the core out it goes out");
                // (Nothing ticks a test's players, so what is left of it stands still: it must only be short.)
                for (NewHero hero : java.util.List.of(wearer, friend)) {
                    var left = hero.p.getEffect(com.jayptucker.heroesevolved.registry.ModItems.RINGLIT);
                    h.assertTrue(left != null && left.getDuration() <= Totality.RING_LASTS, "and its strength soon after: " + left);
                }
                Pillager next = gifted(wearer, 0, 8);
                Totality.toggle(wearer.p);
                h.assertTrue(Totality.on(wearer.p) && Dampening.dampened(next), "and the key brings on the dark again");
                h.succeed();
            } finally { end(wearer, friend, stranger); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "helix.totality.boss", timeoutTicks = 260)
    public static void aBossShakesItOffAndIsLetBe(GameTestHelper h) {
        NewHero wearer = new NewHero(h, ModAbilities.AURORA_ID, 10, true);
        SylarEntity sylar = ModEntities.SYLAR.get().create(h.getLevel());
        sylar.setNoAi(true);
        sylar.moveTo(wearer.p.getX(), wearer.p.getY(), wearer.p.getZ() + 6, 180, 0);
        wearer.add(sylar);
        wear(wearer.p, true);
        Totality.toggle(wearer.p);
        wearer.check(() -> h.assertTrue(Dampening.dampened(sylar), "It takes a boss's power too"));
        wearer.after(Totality.HOLDS + 10, () -> {
            h.assertTrue(!Dampening.dampened(sylar) && Totality.on(wearer.p), "He shakes it off after as long as a dampener round would hold him");
            h.assertTrue(Totality.holding(wearer.p) == 0, "And it burns nothing for him then");
            // Off and on again: he has still been let be for a while.
            Totality.toggle(wearer.p); Totality.toggle(wearer.p);
            h.assertTrue(Totality.on(wearer.p) && !Dampening.dampened(sylar), "Switching it off and on doesn't catch him again");
        });
        h.runAfterDelay(Totality.HOLDS + 20, () -> { try { h.assertTrue(!Dampening.dampened(sylar), "Nor does waiting a moment"); h.succeed(); } finally { end(wearer); } });
    }
}
