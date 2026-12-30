package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Somebody who doesn't know what any key does, for twenty seconds: every move and skill of a power pressed, held and let go in any order, on the
 * ground, in the air, running, sneaking, dodging and striking, at foes, friends, walls and nothing, while foes die, vanish and hit back. Nothing may
 * break, and when the power is let go of, the hero and everything round them are as they were: their weight, their voice, their will, their wings.
 * The same presses each run (a seed a test), so what fails once fails again.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AnyOldHowGameTests {
    private static final List<ResourceLocation> POWERS = List.of(ModAbilities.PYROKINESIS_ID, ModAbilities.HYDROKINESIS_ID, ModAbilities.PHASING_ID, ModAbilities.CRYOKINESIS_ID,
            ModAbilities.FLIGHT_ID, ModAbilities.RADIATION_ID, ModAbilities.INVISIBILITY_ID, ModAbilities.REGENERATION_ID, ModAbilities.SHAPESHIFTING_ID, ModAbilities.SONIC_RESONANCE_ID,
            ModAbilities.SUPERSPEED_ID, ModAbilities.TELEPATHY_ID, ModAbilities.MATTER_ASSEMBLY_ID, ModAbilities.TELEKINESIS_ID, ModAbilities.MIMICRY_ID, ModAbilities.ELECTROKINESIS_ID,
            NewPowers.AURORA, NewPowers.SUNBORN, NewPowers.HEAVYWEIGHT, NewPowers.SHADE, NewPowers.OVERGROWTH, NewPowers.ENTROPY, NewPowers.DUPLICATION, NewPowers.MIRAGE);
    /** Two a power. After a big change put more here for a run (336 of them take a minute and a half): what fails names its power, its seed and its last keys. */
    private static final int SEEDS = 2;
    private static final int LASTS = 400;
    /** How long after it's gone everything has to be itself again: what Invisibility hid stays hidden for the twenty seconds it said. */
    private static int settles(ResourceLocation power) { return power.equals(ModAbilities.INVISIBILITY_ID) ? 440 : 60; }
    /** Only a drawing, and somebody else's to look at as well: it's there until it fades. */
    private static final java.util.Set<String> DRAWINGS = java.util.Set.of("Laid");

    @GameTestGenerator
    public static List<TestFunction> everythingInAnyOrder() {
        List<TestFunction> tests = new ArrayList<>();
        for (ResourceLocation power : POWERS) for (int seed = 1; seed <= SEEDS; seed++) {
            int s = seed;
            tests.add(new TestFunction("newpower.anyhow." + power.getPath(), "newpower.anyhow." + power.getPath() + "." + seed, "heroesevolved:rewind_empty", Rotation.NONE,
                    LASTS + settles(power) + 40, 0, true, false, 1, 1, false, h -> run(h, power, s)));
        }
        return tests;
    }

    private static void run(GameTestHelper h, ResourceLocation power, int seed) {
        RandomSource any = RandomSource.create(seed * 7919L + power.hashCode());
        List<String> nodes = new ArrayList<>();
        // Of two that rule each other out, one.
        for (SkillCatalog.Node n : SkillCatalog.nodes(power.getPath())) if (!n.evolution() || !nodes.contains(n.rival()) && any.nextBoolean()) nodes.add(n.id());
        NewHero hero = new NewHero(h, power, 30, true, nodes.toArray(String[]::new));
        var p = hero.p;
        Vec3 stood = p.position();
        List<Mob> about = new ArrayList<>();
        Runnable people = () -> {
            about.removeIf(e -> !e.isAlive() || e.isRemoved());
            while (about.size() < 4) about.add(hero.foe(any.nextInt(7) - 3, 2 + any.nextInt(5), any.nextInt(3) == 0));
        };
        ArrayDeque<String> did = new ArrayDeque<>();
        List<String> down = new ArrayList<>();
        // The second time there's somebody else to fight as well: the one in the next arena. (One of them turns PvP on, or it'd be left on.)
        if (seed == 2) hero.pvp();
        hero.check(() -> {
            people.run();
            about.add(NewPowerSweepGameTests.friend(hero, -2.5, 1));
            ItemEntity item = EntityType.ITEM.create(h.getLevel());
            item.setItem(new ItemStack(Items.IRON_INGOT, 16));
            item.setPos(stood.add(2, .2, 2));
            hero.add(item);
        });
        for (int t = 1; t <= LASTS; t++) {
            int now = t;
            hero.after(t, () -> {
                p.setHealth(p.getMaxHealth());
                if (now % 10 == 0) hero.ready();
                if (now % 40 == 0) people.run();
                // They wander, and never far.
                if (p.position().distanceToSqr(stood) > 36) p.teleportTo(stood.x, stood.y, stood.z);
                if (any.nextInt(6) == 0) { p.setShiftKeyDown(any.nextInt(3) == 0); p.setSprinting(any.nextInt(3) == 0); }
                if (any.nextInt(12) == 0) hero.lift(1 + any.nextInt(2));
                if (any.nextInt(3) == 0) {
                    LivingEntity at = about.isEmpty() ? null : about.get(any.nextInt(about.size()));
                    if (at != null && any.nextInt(5) != 0) hero.look(Casts.centre(at)); else { p.setYRot(any.nextInt(360)); p.setXRot(any.nextInt(180) - 90); }
                }
                if (any.nextInt(90) == 0 && !about.isEmpty()) { Mob gone = about.get(any.nextInt(about.size())); did.add(now + " " + gone.getType().toShortString() + " goes"); if (any.nextBoolean()) gone.kill(); else gone.discard(); }
                if (any.nextInt(25) == 0 && !about.isEmpty()) p.hurt(h.getLevel().damageSources().mobAttack(about.get(any.nextInt(about.size()))), 2);
                if (!down.isEmpty() && any.nextInt(4) == 0) { String up = down.remove(any.nextInt(down.size())); did.add(now + " -" + up); AbilityUseService.releaseAction(p, up); }
                switch (any.nextInt(8)) {
                    case 0, 1, 2 -> {
                        List<Loadout.Entry> all = Loadout.available(p, power).stream().filter(e -> e.action() != null).toList();
                        if (all.isEmpty()) return;
                        // Half the time one of the five.
                        String key = all.get(any.nextInt(any.nextBoolean() ? Math.min(5, all.size()) : all.size())).key();
                        did.add(now + " +" + key + (p.isShiftKeyDown() ? "s" : "") + (p.isSprinting() ? "r" : "") + (p.onGround() ? "" : "a"));
                        AbilityUseService.activateAction(p, key, false);
                        if (any.nextInt(3) == 0) AbilityUseService.releaseAction(p, key); else if (!down.contains(key)) down.add(key);
                    }
                    case 3 -> { did.add(now + " strike"); FightingStyles.strikeInput(p, -1); }
                    case 4 -> { if (any.nextInt(3) == 0) { did.add(now + " dodge"); FightingStyles.dodge(p, FightingStyles.Dodge.values()[any.nextInt(4)]); } }
                    default -> {}
                }
                while (did.size() > 12) did.poll();
            });
        }
        hero.after(LASTS + 1, () -> {
            for (String up : down) AbilityUseService.releaseAction(p, up);
            p.setShiftKeyDown(false); p.setSprinting(false);
            // Taken from them, as the console and the Shanti strain do.
            com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.removeAssignedAbility(p);
        });
        hero.finish(LASTS + settles(power), () -> {
            // The server does this for everybody on it; a test's hero isn't on it.
            com.jayptucker.heroesevolved.time.PlayerTimeSlow.update(p);
            // Nor does a pulse or a storm end with the keys: it would stop the next test's machines, or hide its sun.
            NewHero.fair(p.serverLevel());
            String last = power.getPath() + "/" + seed + " (last: " + String.join(", ", did) + ")";
            List<String> wrong = new ArrayList<>();
            for (Casts.Cast c : Casts.all(Casts.Cast.class)) if (c.p == p && !DRAWINGS.contains(c.getClass().getSimpleName())) wrong.add(c.getClass().getSimpleName() + " still going, " + c.age + " ticks in");
            if (p.isNoGravity()) wrong.add("the hero has no weight");
            if (p.isInvisible()) wrong.add("the hero can't be seen");
            if (p.isSilent()) wrong.add("the hero has no voice");
            if (p.noPhysics) wrong.add("the hero goes through walls");
            if (p.isPassenger()) wrong.add("the hero is riding " + p.getVehicle());
            if (p.mayFly()) wrong.add("the hero can fly");
            if (Math.abs(p.getAbilities().getFlyingSpeed() - .05F) > 1e-4) wrong.add("flying speed " + p.getAbilities().getFlyingSpeed());
            for (Entity e : h.getLevel().getEntities(p, p.getBoundingBox().inflate(24))) if (e.getPersistentData().contains("heroesevolved_lent")) wrong.add(e.getType().toShortString() + " never got back what was taken");
            for (Mob m : about) if (m.isAlive() && !m.isRemoved()) {
                if (m.isNoGravity()) wrong.add(m.getType().toShortString() + " has no weight");
                if (m.isInvisible()) wrong.add(m.getType().toShortString() + " can't be seen");
                if (m.isPassenger()) wrong.add(m.getType().toShortString() + " is riding " + m.getVehicle());
            }
            for (var attribute : net.minecraft.core.registries.BuiltInRegistries.ATTRIBUTE.holders().toList()) {
                var on = p.getAttributes().hasAttribute(attribute) ? p.getAttribute(attribute) : null;
                if (on != null) for (var m : on.getModifiers()) if (m.id().getNamespace().equals("heroesevolved")) wrong.add(attribute.getRegisteredName() + " still " + m.id().getPath() + " " + m.amount());
            }
            Wire.broken().forEach((what, why) -> wrong.add("packet " + what + ": " + why));
            hero.ok(wrong.isEmpty(), String.join("; ", wrong) + " | " + last);
        });
    }
}
