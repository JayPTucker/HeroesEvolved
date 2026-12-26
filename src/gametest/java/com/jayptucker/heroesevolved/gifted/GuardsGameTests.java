package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * How everyone hostile with a power fights who isn't a renegade ({@link RenegadeWits}, {@link FightRead}, {@link Guards}): an
 * answer to a blow for each old power, and how each is beaten; what suits the moment; and no bow or claws while a power is ready.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class GuardsGameTests {
    private GuardsGameTests() {}

    /** One monster with a power on a floor of its own, and somebody to strike it. */
    private static final class Bout implements AutoCloseable {
        final GameTestHelper h;
        final Mob mob;
        final GiftedMob g;
        final ServerPlayer p;
        final List<Entity> made = new ArrayList<>();

        Bout(GameTestHelper h, EntityType<? extends Mob> type, ResourceLocation power, Rarity rarity, int x, int z, double off, boolean still) {
            this.h = h;
            for (int i = 0; i < 16; i++) for (int j = 0; j < 16; j++) h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(i, 1, j)), Blocks.STONE.defaultBlockState());
            mob = h.spawn(type, new BlockPos(x, 2, z));
            mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
            mob.getPersistentData().putBoolean(GiftedMobs.TOUCHED, true);
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            mob.setNoAi(still);
            made.add(mob);
            GiftedMobs.bestow(mob, power, rarity, true, Gift.Origin.FALLEN, null, null);
            g = GiftedMobs.of(mob);
            p = player(mob.position().add(off, 0, 0));
        }
        ServerPlayer player(Vec3 where) {
            ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "Bout" + h.getLevel().random.nextInt(1000)));
            p.setPos(where);
            p.setGameMode(GameType.SURVIVAL);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            h.getLevel().addNewPlayer(p);
            made.add(p);
            return p;
        }
        /** A blow by {@code by}, and what it cost. */
        float struck(ServerPlayer by, float amount) {
            mob.invulnerableTime = 0;
            float was = mob.getHealth();
            mob.hurt(mob.damageSources().playerAttack(by), amount);
            return was - mob.getHealth();
        }
        @Override public void close() {
            for (Entity e : made) {
                if (e instanceof ServerPlayer p) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
                else if (e instanceof Mob m) { GiftedMobs.cleanse(m); m.discard(); }
            }
        }
    }
    private static Set<ResourceLocation> old() {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        for (MobMoves.Move m : MobMoves.ALL) out.add(m.power());
        return out;
    }

    /** One for each old power: the first blow is answered as its kind says, and the next one, while it rests, lands. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.guards.each")
    public static void everyOldPowerAnswersABlow(GameTestHelper h) {
        h.assertTrue(old().size() >= 18, "The old powers: " + old().size());
        for (ResourceLocation power : old()) {
            GuardGeometry.Kind kind = GuardGeometry.kind(power);
            h.assertTrue(kind != null, power + " has no answer to a blow");
            try (Bout b = new Bout(h, EntityType.ZOMBIE, power, Rarity.RARE, 8, 8, 2.5, true)) {
                b.g.guard.rested();
                Vec3 was = b.mob.position();
                float cost = b.struck(b.p, 6);
                String so = power.getPath() + ": " + kind + ", cost " + cost + ", " + (b.g.guard.up() ? "up " + b.g.guard.percent() : "not up") + ", casting " + b.g.castingId() + ", moved " + b.mob.position().distanceTo(was);
                switch (kind) {
                    case WALL, SHIELD -> h.assertTrue(cost == 0 && b.g.guard.up() && b.g.guard.percent() < 100 && b.g.holding(), so);
                    case ASIDE -> h.assertTrue(cost == 0 && (b.mob.position().distanceTo(was) > 1.7 || b.mob.getDeltaMovement().y > .5), so);
                    case CATCH -> h.assertTrue(cost == 0 && b.g.castingId().equals(Guards.RETURNS), so);
                    case BURST -> h.assertTrue(cost > 0 && cost < 4 && b.g.castingId().equals(Guards.BURSTS), so);
                    case HEAL -> h.assertTrue(cost > 2, so);
                }
                if (kind != GuardGeometry.Kind.WALL && kind != GuardGeometry.Kind.SHIELD) h.assertTrue(b.struck(b.p, 6) > 2, "It rests, and the next one lands. " + so);
            }
        }
        h.succeed();
    }

    /** A wall stops what comes from in front, not from behind; enough blows break it, and it reels. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.guards.wall")
    public static void aWallIsWalkedRoundOrBroken(GameTestHelper h) {
        try (Bout b = new Bout(h, EntityType.ZOMBIE, ModAbilities.CRYOKINESIS_ID, Rarity.RARE, 8, 8, 2.6, true)) {
            b.g.guard.rested();
            h.assertTrue(b.struck(b.p, 3) == 0 && b.g.guard.up(), "It is up");
            ServerPlayer round = b.player(b.mob.position().add(-2, 0, .3));
            h.assertTrue(b.struck(round, 3) > 1, "From behind it, a blow lands");
            h.assertTrue(b.g.guard.up() && b.struck(b.p, 3) == 0, "and from in front it still doesn't");
            for (int i = 0; i < 20 && b.g.guard.up(); i++) b.struck(b.p, 6);
            h.assertTrue(!b.g.guard.up() && b.g.staggered(), "Enough of them break it, and it reels");
            h.assertTrue(b.struck(b.p, 5) > 3, "wide open");
        }
        h.succeed();
    }

    /** It can't answer while it casts, and not at all once its power is off; and what it stands behind goes with it. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "gifted.guards.windows")
    public static void whenItCannotAnswer(GameTestHelper h) {
        try (Bout b = new Bout(h, EntityType.SKELETON, ModAbilities.INVISIBILITY_ID, Rarity.RARE, 8, 8, 3, true)) {
            b.g.guard.rested();
            b.g.start(MobMoves.byId("force_push"), b.p);
            h.assertTrue(b.struck(b.p, 4) > 1 && !b.g.guard.up(), "It is busy casting");
            b.g.breakOff();
            h.assertTrue(b.struck(b.p, 4) == 0 && b.g.guard.up(), "Now it isn't");
        }
        Bout b = new Bout(h, EntityType.SKELETON, ModAbilities.INVISIBILITY_ID, Rarity.RARE, 8, 8, 3, true);
        b.g.guard.rested();
        b.struck(b.p, 4);
        h.assertTrue(b.g.guard.up(), "Up");
        Dampening.strike(null, b.mob, b.mob.getBoundingBox().getCenter());
        h.runAfterDelay(4, () -> {
            try (b) {
                h.assertTrue(!b.g.guard.up() && !b.g.holding() | b.g.staggered(), "Its power is off, and so is that");
                b.g.guard.rested();
                h.assertTrue(b.struck(b.p, 4) > 1, "and a blow lands");
            }
            h.succeed();
        });
    }

    /** Regeneration closes most of a wound, unless it is struck again before it has. */
    @GameTest(template = "rewind_empty", timeoutTicks = 200, batch = "gifted.guards.heal")
    public static void aWoundClosesUnlessItIsStruckAgain(GameTestHelper h) {
        Bout b = new Bout(h, EntityType.ZOMBIE, ModAbilities.REGENERATION_ID, Rarity.UNCOMMON, 8, 8, 3, true);
        b.g.guard.rested();
        float cost = b.struck(b.p, 10), low = b.mob.getHealth();
        h.runAfterDelay(GuardGeometry.CLOSES + 6, () -> {
            boolean over = false;
            try {
                h.assertTrue(b.mob.getHealth() - low >= cost * GuardGeometry.CLOSED - .2F, "It closed: " + low + ", now " + b.mob.getHealth());
                b.g.guard.rested();
                b.struck(b.p, 6);
                b.struck(b.p, 3);
                float now = b.mob.getHealth();
                over = true;
                h.runAfterDelay(GuardGeometry.CLOSES + 6, () -> {
                    // (Regeneration heals a little as it fights, all the time.)
                    try (b) { h.assertTrue(b.mob.getHealth() - now < 4.5F, "Struck again, it stayed open: " + now + ", now " + b.mob.getHealth()); }
                    h.succeed();
                });
            } finally { if (!over) b.close(); }
        });
    }

    /** An area blow for two who stand together, a reaching one for whoever is in the air, and nothing that would do no good. */
    @GameTest(template = "rewind_empty", timeoutTicks = 40, batch = "gifted.guards.read")
    public static void theyReadTheFight(GameTestHelper h) {
        List<MobMoves.Move> earth = MobMoves.known(ModAbilities.PHASING_ID, Rarity.RARE, false);
        try (Bout b = new Bout(h, EntityType.ZOMBIE, ModAbilities.PHASING_ID, Rarity.RARE, 5, 8, 5, true)) {
            b.player(b.p.position().add(0, 0, 1.5));
            for (int i = 0; i < 12; i++) h.assertTrue(FightRead.pick(b.g, earth, b.p).id().equals("ground_pound"), "Two of them together: the ground");
        }
        try (Bout b = new Bout(h, EntityType.ZOMBIE, ModAbilities.PHASING_ID, Rarity.RARE, 5, 8, 5, true)) {
            b.p.setPos(b.p.position().add(0, 5, 0));
            b.p.setOnGround(false);
            for (int i = 0; i < 12; i++) h.assertTrue(FightRead.pick(b.g, earth, b.p).id().equals("rock_throw"), "One in the air: what reaches");
        }
        try (Bout b = new Bout(h, EntityType.ZOMBIE, ModAbilities.REGENERATION_ID, Rarity.RARE, 5, 8, 5, true)) {
            h.assertTrue(!FightRead.useful(b.g, MobMoves.byId("blood_mend")), "Nothing to mend");
            b.mob.setHealth(b.mob.getMaxHealth() * .4F);
            h.assertTrue(FightRead.useful(b.g, MobMoves.byId("blood_mend")), "Now there is");
        }
        h.succeed();
    }

    /** A skeleton with a power leaves its bow alone while the power is ready and while it casts, takes its place, and uses both its moves. */
    @GameTest(template = "rewind_empty", timeoutTicks = 420, batch = "gifted.guards.bow")
    public static void noBowWhileAPowerIsReady(GameTestHelper h) {
        Bout b = new Bout(h, EntityType.SKELETON, ModAbilities.CRYOKINESIS_ID, Rarity.RARE, 2, 6, 7.5, false);
        b.mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        b.p.getAbilities().invulnerable = false;
        b.mob.setTarget(b.p);
        Set<String> cast = new LinkedHashSet<>();
        StringBuilder log = new StringBuilder();
        int[] held = {0}, drew = {0}, ticks = {0};
        boolean[] over = {false};
        h.onEachTick(() -> {
            if (over[0]) return;
            try {
                ticks[0]++;
                b.p.setHealth(b.p.getMaxHealth());
                if (ticks[0] % 25 == 0) log.append(" | ").append(b.g.casting() ? "casts " + b.g.castingId() : b.g.wits.describe());
                if (b.g.casting()) cast.add(b.g.castingId());
                if (b.g.holding()) { held[0]++; if (b.mob.isUsingItem()) drew[0]++; } else held[0] = 0;
                // (A goal is let go of at its next turn, every other tick.)
                h.assertTrue(drew[0] <= 6, "It is drawing its bow with a power ready: " + drew[0]);
                if (cast.contains("ice_lance") && cast.contains("cold_snap") && !h.getLevel().getEntitiesOfClass(AbstractArrow.class, b.mob.getBoundingBox().inflate(16)).isEmpty()) {
                    over[0] = true;
                    b.close();
                    h.succeed();
                } else if (ticks[0] > 400) throw new net.minecraft.gametest.framework.GameTestAssertException("It only did " + cast + ": " + b.g.wits.describe() + ", foe at " + b.p.position() + log);
            } catch (RuntimeException | Error broken) { over[0] = true; b.close(); throw broken; }
        });
    }

    /** Endborn hunt together: with one of them that has a power on somebody, the Striders go round to both sides, and still strike. */
    @GameTest(template = "rewind_empty", timeoutTicks = 420, batch = "gifted.guards.pack")
    public static void endbornComeRoundTheSides(GameTestHelper h) {
        Bout b = new Bout(h, com.jayptucker.heroesevolved.registry.ModEntities.ENDBORN.get(), ModAbilities.CRYOKINESIS_ID, Rarity.RARE, 2, 8, 6, false);
        b.mob.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        b.p.getAbilities().invulnerable = false;
        Mob one = h.spawn(com.jayptucker.heroesevolved.registry.ModEntities.ENDBORN.get(), new BlockPos(2, 2, 6)), two = h.spawn(com.jayptucker.heroesevolved.registry.ModEntities.ENDBORN.get(), new BlockPos(2, 2, 10));
        for (Mob m : List.of(one, two)) { m.getPersistentData().putBoolean(GiftedMobs.ROLLED, true); b.made.add(m); }
        Vec3 stands = b.p.position();
        boolean[] over = {false}, sides = {false}, struck = {false};
        int[] ticks = {0};
        h.onEachTick(() -> {
            if (over[0]) return;
            try {
                ticks[0]++;
                b.p.setPos(stands);
                // (Nothing hurts a fake player: whoever has its arms back beside them strikes them.)
                for (Mob m : List.of(one, two)) if (((com.jayptucker.heroesevolved.dungeon.EndbornEntity) m).act() == com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act.RAKE && m.distanceTo(b.p) < 3.6) struck[0] = true;
                b.p.setHealth(b.p.getMaxHealth());
                for (Mob m : List.of(b.mob, one, two)) m.setTarget(b.p);
                Vec3 line = b.mob.position().subtract(stands).multiply(1, 0, 1).normalize();
                double[] at = new double[2];
                for (int i = 0; i < 2; i++) {
                    Vec3 to = (i == 0 ? one : two).position().subtract(stands).multiply(1, 0, 1).normalize();
                    at[i] = Math.toDegrees(Math.atan2(line.x * to.z - line.z * to.x, line.dot(to)));
                }
                if (at[0] * at[1] < 0 && Math.min(Math.abs(at[0]), Math.abs(at[1])) > 60) sides[0] = true;
                if (sides[0] && struck[0]) { over[0] = true; b.close(); h.succeed(); }
                else if (ticks[0] > 400) throw new net.minecraft.gametest.framework.GameTestAssertException("Both sides " + sides[0] + ", struck " + struck[0] + ": " + at[0] + ", " + at[1]);
            } catch (RuntimeException | Error broken) { over[0] = true; b.close(); throw broken; }
        });
    }
}
