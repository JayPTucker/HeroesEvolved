package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Every two powers of the new world at once, on one crowd: every core move on every press, every active skill and all three
 * Supers of both, dealt out in turn and one on top of another, as friends and as enemies. Nobody asks what a move does (each
 * power's own tests do): only that two of them together break nothing. When both are done, no friend has hurt the other, and
 * every body, block and creature is as free as it was found.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PairSweepGameTests {
    private static final int GAP = 5, SETTLE = 120;
    /** Set in the environment: {@code HEROES_PAIRS=.*aurora.*} runs those pairs, {@code HEROES_PAIRS_TIMES=5} plays each five times, every hand dealt another way. */
    private static final String ONLY = System.getenv().getOrDefault("HEROES_PAIRS", ".*");
    private static final int TIMES = Integer.parseInt(System.getenv().getOrDefault("HEROES_PAIRS_TIMES", "1"));

    /** {@code HEROES_PAIRS_EVERY=1}: every two of all twenty-six. */
    private static final boolean EVERY = System.getenv().containsKey("HEROES_PAIRS_EVERY");
    /** The old world's that were made again on the same kit. (Time and doorways have their own: they'd take the test itself back, or out of the arena.) */
    private static final List<ResourceLocation> OLD = List.of(ModAbilities.PYROKINESIS_ID, ModAbilities.HYDROKINESIS_ID, ModAbilities.PHASING_ID, ModAbilities.CRYOKINESIS_ID, ModAbilities.FLIGHT_ID,
            ModAbilities.RADIATION_ID, ModAbilities.INVISIBILITY_ID, ModAbilities.REGENERATION_ID, ModAbilities.SHAPESHIFTING_ID, ModAbilities.SONIC_RESONANCE_ID, ModAbilities.SUPERSPEED_ID,
            ModAbilities.TELEPATHY_ID, ModAbilities.MATTER_ASSEMBLY_ID, ModAbilities.TELEKINESIS_ID, ModAbilities.MIMICRY_ID, ModAbilities.ELECTROKINESIS_ID);

    @GameTestGenerator
    public static List<TestFunction> everyTwoOfThem() {
        List<TestFunction> tests = new ArrayList<>();
        List<ResourceLocation> all = new ArrayList<>(NewPowers.all());
        int young = all.size();
        all.addAll(OLD);
        for (int time = 0; time < TIMES; time++) for (int i = 0; i < all.size(); i++) for (int j = i; j < all.size(); j++) for (boolean friends : new boolean[] {true, false}) {
            // Two of the same, always: they answer each other with the same answers. Every two of the new world's; of the old world's, each with the next and with one of the new ones, unless every two is asked for.
            if (j > i && j >= young && !EVERY && !(i >= young ? j == i + 1 : i == (j - young) % young)) continue;
            ResourceLocation a = all.get(i), b = all.get(j);
            String name = "newpower.pair." + a.getPath() + (friends ? ".with." : ".against.") + b.getPath() + (time == 0 ? "" : "." + time);
            int seed = i * 31 + j + time * 1009;
            if (!name.matches(ONLY)) continue;
            tests.add(new TestFunction(name, name, "heroesevolved:rewind_empty", Rotation.NONE, 2400, 0, true, false, 1, 1, false, h -> new Pair(h, a, b, friends, seed, name).run()));
        }
        return tests;
    }

    /** One thing to press: a core move's or a skill's action, or (as {@code node}'s mechanic) a Super. */
    private record Act(String action, Press how, boolean held, String mechanic) {}

    private static final class Pair {
        final GameTestHelper h; final ServerLevel level; final boolean friends; final String name; final Random random;
        final NewHero[] heroes = new NewHero[2];
        final List<List<Act>> acts = new ArrayList<>();
        final List<Mob> foes = new ArrayList<>();
        final Map<BlockPos, BlockState> before = new HashMap<>();
        final Map<String, Integer> harm = new TreeMap<>(), refused = new TreeMap<>();
        final Vec3[] home = new Vec3[2];
        final ResourceLocation[] powers;
        final List<Entity> stood;
        final int cut = com.jayptucker.heroesevolved.combat.StyleHits.cut();
        int cast;

        Pair(GameTestHelper h, ResourceLocation a, ResourceLocation b, boolean friends, int seed, String name) {
            this.h = h; level = h.getLevel(); this.friends = friends; this.name = name; random = new Random(seed); powers = new ResourceLocation[] {a, b};
            BlockPos low = h.absolutePos(new BlockPos(-10, -2, -10));
            // All of it ticking: a mob thrown into a chunk that doesn't would stay as it was, cold and all.
            com.jayptucker.heroesevolved.harness.LoadedGround.hold(h, low, low.offset(16, 0, 0), low.offset(32, 0, 0), low.offset(0, 0, 16), low.offset(16, 0, 16), low.offset(32, 0, 16), low.offset(0, 0, 32), low.offset(16, 0, 32), low.offset(32, 0, 32));
            for (BlockPos at : BlockPos.betweenClosed(low, low.offset(32, 16, 32))) before.put(at.immutable(), level.getBlockState(at));
            for (BlockPos at : BlockPos.betweenClosed(h.absolutePos(new BlockPos(-9, 1, -9)), h.absolutePos(new BlockPos(20, 1, 20)))) level.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
            stood = level.getEntitiesOfClass(Entity.class, reach());
            for (int i = 0; i < 2; i++) {
                ResourceLocation power = i == 0 ? a : b;
                String[] nodes = learned(power, seed + i);
                heroes[i] = new NewHero(h, power, 30, true, nodes);
                home[i] = heroes[i].at(i == 0 ? 4 : 7, 2, 3);
                heroes[i].p.setPos(home[i]);
                // Enough to stand in the middle of all this until the end.
                heroes[i].p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                heroes[i].p.setHealth(1000);
                acts.add(acts(power, List.of(nodes)));
            }
            if (friends) heroes[0].ally(heroes[1]); else heroes[0].pvp();
            for (int i = 0; i < 6; i++) foes.add(foe(i));
        }

        AABB reach() { Vec3 c = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5))); return new AABB(c, c).inflate(40, 60, 40); }

        /** The whole tree, with one of each evolved pair. */
        static String[] learned(ResourceLocation power, int seed) {
            List<String> nodes = new ArrayList<>();
            for (SkillCatalog.Node node : SkillCatalog.nodes(power.getPath())) if (!node.evolution() || (node.id().compareTo(node.rival()) < 0) == ((seed & 1) == 0)) nodes.add(node.id());
            return nodes.toArray(String[]::new);
        }

        List<Act> acts(ResourceLocation power, List<String> nodes) {
            List<Act> acts = new ArrayList<>();
            var ability = com.jayptucker.heroesevolved.ability.registry.AbilityRegistry.ABILITIES.get(power);
            for (var action : ability.actions().values()) for (Press how : Press.values()) for (boolean held : new boolean[] {false, true}) acts.add(new Act(action.definition().id().getPath(), how, held, null));
            for (SkillCatalog.Node node : SkillCatalog.nodes(power.getPath())) if (node.active() && nodes.contains(node.id())) acts.add(new Act(node.id(), Press.TAP, false, null));
            Collections.shuffle(acts, random);
            // The Supers in the thick of it, one a third.
            int n = 0;
            for (SkillCatalog.Node style : SkillCatalog.styles(power.getPath())) acts.add(acts.size() * ++n / 4, new Act(style.id(), Press.TAP, false, style.mechanic()));
            return acts;
        }

        Mob foe(int i) {
            Mob foe = (i == 4 ? EntityType.ZOMBIE : i == 5 ? EntityType.SKELETON : EntityType.PILLAGER).create(level);
            foe.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
            foe.setPersistenceRequired();
            foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            foe.setHealth(1000);
            Vec3 at = heroes[0].at(2 + (i % 3) * 3, 2, 7 + (i / 3) * 3);
            foe.moveTo(at.x, at.y, at.z, 180, 0);
            foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(i % 2 == 0 ? Items.IRON_CHESTPLATE : Items.LEATHER_CHESTPLATE));
            foe.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            if (i == 5) foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            return heroes[0].add(foe);
        }

        void run() {
            NeoForge.EVENT_BUS.register(this);
            int turns = Math.max(acts.get(0).size(), acts.get(1).size()) * 2;
            for (int turn = 0; turn < turns; turn++) {
                int who = turn & 1, at = turn / 2, t = 2 + turn * GAP;
                if (at < acts.get(who).size()) h.runAfterDelay(t, () -> guarded(() -> act(who, acts.get(who).get(at))));
            }
            int over = 4 + turns * GAP;
            // Both lose their powers, as science can make them: a move, a skill or a Super still running then must let go of everybody.
            h.runAfterDelay(over + 60, () -> guarded(() -> { for (NewHero hero : heroes) com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.removeAssignedAbility(hero.p); }));
            // A friend keeps the shape they were lent, or stays unseen, for as long as they were told they would, whatever becomes of whoever did it.
            int settle = friends && (List.of(powers).contains(ModAbilities.SHAPESHIFTING_ID) || List.of(powers).contains(ModAbilities.INVISIBILITY_ID)) ? 440 : SETTLE;
            h.runAfterDelay(over + 60 + settle, () -> guarded(this::judge));
        }

        void guarded(Runnable step) {
            try { step.run(); }
            catch (RuntimeException | AssertionError broken) {
                if (!(broken instanceof GameTestAssertException)) HeroesEvolved.LOGGER.error("PAIR {} broke", name, broken);
                tidy();
                throw broken instanceof GameTestAssertException told ? told : new GameTestAssertException(name + " broke: " + broken);
            }
        }

        void act(int who, Act act) {
            NewHero hero = heroes[who];
            ServerPlayer p = hero.p;
            if (!friends) p.server.setPvpAllowed(true);
            Mob foe = foes.get(random.nextInt(foes.size()));
            // Whoever fell off the edge, was carried off or thrown comes back into it.
            for (Mob m : foes) if (m.position().distanceTo(home[0]) > 16 && !m.isPassenger()) { Vec3 at = hero.at(2 + random.nextInt(8), 2, 7 + random.nextInt(5)); m.moveTo(at.x, at.y, at.z, 180, 0); m.setDeltaMovement(Vec3.ZERO); }
            if (p.position().distanceTo(home[who]) > 9 || p.getY() < home[who].y - .6) p.setPos(home[who]);
            if (p.getHealth() < 700) p.setHealth(p.getMaxHealth());
            hero.ready();
            Press.spend(p);
            p.setShiftKeyDown(false); p.setSprinting(false); p.setOnGround(true);
            LivingEntity target = !friends && random.nextInt(3) == 0 ? heroes[1 - who].p : foe;
            hero.look(Casts.centre(target));
            switch (act.how) {
                case AIR -> hero.lift(1.6);
                case SPRINT -> p.setSprinting(true);
                case SNEAK -> p.setShiftKeyDown(true);
                case DODGE -> Press.dodge(p, target);
                default -> {}
            }
            // Somebody shoots now and then. A move of theirs may refuse the shot the world.
            if (random.nextInt(4) == 0) {
                Arrow arrow = EntityType.ARROW.create(level);
                arrow.setOwner(foe);
                arrow.setPos(p.position().add(0, 1.4, 5));
                arrow.setDeltaMovement(0, 0, -.9);
                level.addFreshEntity(arrow);
            }
            if (act.mechanic != null) {
                Ultimates.stop(p);
                AbilityUseContext c = new AbilityUseContext(p, power(who), 5, false);
                if (Ultimates.canUse(c, act.mechanic) && Ultimates.cast(c, act.mechanic)) cast++; else refused.merge(act.mechanic, 1, Integer::sum);
                return;
            }
            // Two of them are only for whoever is flying.
            if (act.action.equals("sunborn_sun_walk") || act.action.equals("aurora_solar_wind")) if (Soaring.ride(p) == null) Soaring.toggle(p);
            // At a foe first; then at the other one of them, at the ground, and at nothing.
            AbilityUseResult did = hero.press(act.action);
            for (Vec3 other : List.of(Casts.centre(heroes[1 - who].p), foe.position(), p.getEyePosition().add(0, 4, 1))) if (did != AbilityUseResult.SUCCESS) { hero.ready(); hero.look(other); did = hero.press(act.action); }
            if (did == AbilityUseResult.SUCCESS) cast++; else refused.merge(act.action, 1, Integer::sum);
            h.runAfterDelay(act.held ? 9 + random.nextInt(18) : 1, () -> { hero.release(act.action); p.setShiftKeyDown(false); p.setSprinting(false); });
        }

        ResourceLocation power(int who) { return powers[who]; }

        /** Never quite dead: a chicken's shape has four points of health, and it's how they are after the end that is asked about. */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void survives(LivingDamageEvent.Pre event) {
            for (NewHero hero : heroes) if (event.getEntity() == hero.p) event.setNewDamage(Math.min(event.getNewDamage(), Math.max(0, hero.p.getHealth() - 1)));
        }

        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void hurt(LivingDamageEvent.Post event) {
            for (int i = 0; i < 2; i++) if (event.getEntity() == heroes[i].p) {
                Entity by = event.getSource().getEntity();
                String who = by == null ? "nobody" : by == heroes[i].p ? "itself" : by == heroes[1 - i].p ? "the other" : "a foe";
                harm.merge(power(i).getPath() + " by " + who + " (" + event.getSource().getMsgId() + ")", Math.round(event.getNewDamage()), Integer::sum);
            }
        }

        void judge() {
            List<String> wrong = new ArrayList<>();
            if (com.jayptucker.heroesevolved.combat.StyleHits.cut() > cut) wrong.add("two blows kept answering each other (the first time is in the log, with its stack)");
            for (int i = 0; i < 2; i++) for (Map.Entry<String, Integer> e : harm.entrySet()) if (friends && e.getKey().startsWith(power(i).getPath() + " by the other")) wrong.add("friends hurt each other: " + e);
            for (int i = 0; i < foes.size(); i++) free("foe " + i, foes.get(i), wrong);
            for (int i = 0; i < 2; i++) free(power(i).getPath() + "'s own body", heroes[i].p, wrong);
            Map<String, Integer> left = new TreeMap<>();
            for (Entity e : level.getEntitiesOfClass(Entity.class, reach())) if (!stood.contains(e) && !foes.contains(e) && e != heroes[0].p && e != heroes[1].p) left.merge(e instanceof net.minecraft.world.entity.item.ItemEntity it ? "item " + it.getItem() : EntityType.getKey(e.getType()).getPath(), 1, Integer::sum);
            Map<String, Integer> changed = new TreeMap<>();
            for (Map.Entry<BlockPos, BlockState> e : before.entrySet()) {
                BlockState now = level.getBlockState(e.getKey()), was = floor(e.getKey()) ? Blocks.STONE.defaultBlockState() : e.getValue();
                if (now != was) changed.merge(name(was) + ">" + name(now) + (com.jayptucker.heroesevolved.cryo.TemporaryBlocks.isTemporary(level, e.getKey()) ? " for now" : was.isAir() ? " at " + e.getKey().subtract(h.absolutePos(BlockPos.ZERO)).toShortString() : ""), 1, Integer::sum);
            }
            HeroesEvolved.LOGGER.info("PAIR {}: cast {}, refused {}, harm {}, left {}, blocks {}, wrong {}", name, cast, refused, harm, left, changed, wrong);
            tidy();
            h.assertTrue(wrong.isEmpty(), name + ": " + wrong);
            h.succeed();
        }

        static String name(BlockState s) { return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath(); }
        boolean floor(BlockPos at) { BlockPos r = at.subtract(h.absolutePos(BlockPos.ZERO)); return r.getY() == 1 && r.getX() >= -9 && r.getX() <= 20 && r.getZ() >= -9 && r.getZ() <= 20; }

        void free(String who, LivingEntity t, List<String> wrong) {
            if (t instanceof ServerPlayer p && !p.isAlive()) { wrong.add(who + " died"); return; }
            if (!t.isAlive()) return;
            if (Captives.of(t) != null) wrong.add(who + " is still held: " + Captives.of(t).how + ", by " + (Captives.of(t).owner == heroes[0].p ? power(0) : power(1)).getPath() + ", for " + (Captives.of(t).until - level.getGameTime()) + " more ticks");
            if (com.jayptucker.heroesevolved.cryo.Stills.holding(t) != null) wrong.add(who + " is still kept in the cold");
            if (t.isNoGravity()) wrong.add(who + " has no weight");
            // (The game works out whether an effect hides them on their next tick, and nobody ticks these.)
            if (t.isInvisible() && (!(t instanceof ServerPlayer p) || p.hasEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY) || com.jayptucker.heroesevolved.invisibility.InvisibilityService.isFaded(p))) wrong.add(who + " is unseen");
            if (t.isInvulnerable()) wrong.add(who + " can't be hurt");
            if (t.noPhysics) wrong.add(who + " goes through walls");
            if (t.isPassenger()) wrong.add(who + " rides " + t.getVehicle());
            if (t.isVehicle()) wrong.add(who + " carries " + t.getPassengers());
            if (t.isSilent()) wrong.add(who + " makes no sound");
            if (t instanceof Mob m && m.isNoAi()) wrong.add(who + " has no mind");
            if (Math.abs(t.getScale() - 1) > .01) wrong.add(who + " is " + t.getScale() + " its size");
            // What an effect does ends with the effect, and nobody's runs down on a player the world doesn't tick.
            List<ResourceLocation> effects = new ArrayList<>();
            for (var effect : t.getActiveEffects()) effect.getEffect().value().createModifiers(effect.getAmplifier(), (attribute, m) -> effects.add(m.id()));
            for (var a : List.of(Attributes.MOVEMENT_SPEED, Attributes.GRAVITY, Attributes.JUMP_STRENGTH, Attributes.STEP_HEIGHT, Attributes.KNOCKBACK_RESISTANCE, Attributes.MAX_HEALTH, Attributes.ATTACK_DAMAGE, Attributes.SAFE_FALL_DISTANCE)) {
                var held = t.getAttribute(a);
                if (held != null) for (var m : held.getModifiers()) if (!effects.contains(m.id()) && !(t.isSprinting() && m.id().getPath().equals("sprinting")) && !m.id().getPath().contains("armor") && !m.id().getPath().contains("effect") && !m.id().getPath().contains("spawn") && !m.id().getPath().contains("baby")) wrong.add(who + " keeps " + a.unwrapKey().orElseThrow().location().getPath() + " " + m.id());
            }
        }

        void tidy() {
            NeoForge.EVENT_BUS.unregister(this);
            for (NewHero hero : heroes) if (hero != null) hero.clean();
            NewHero.fair(level);
            for (Entity e : level.getEntitiesOfClass(Entity.class, reach())) if (!stood.contains(e) && !(e instanceof ServerPlayer)) e.discard();
            // Ground still up in the air comes back now: later, it would come back into the next pair's test.
            for (BlockPos at : before.keySet()) com.jayptucker.heroesevolved.cryo.TemporaryBlocks.restore(level, at, null);
            for (Map.Entry<BlockPos, BlockState> e : before.entrySet()) if (level.getBlockState(e.getKey()) != e.getValue()) level.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
