package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.jayptucker.heroesevolved.weapons.Stun;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;

/** A town's police keep their guns on their hips until there is a reason, and its shops can't be played off against each other. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class TownLawGameTests {
    private static Vec3 at(GameTestHelper h, double x, double z) { return Vec3.atBottomCenterOf(h.absolutePos(new BlockPos((int) x, 2, (int) z))); }

    /** TaCZ times draws and shots in real milliseconds, and this server's ticks take less than theirs: holds them to 10 ms or more. */
    private static PoliceOfficerEntity officer(GameTestHelper h, Vec3 at) {
        h.onEachTick(() -> java.util.concurrent.locks.LockSupport.parkNanos(10_000_000));
        PoliceOfficerEntity o = ModEntities.POLICE_OFFICER.get().create(h.getLevel());
        o.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(o);
        return o;
    }

    /** On their hip until a zombie comes; then a fight, and back on the hip. */
    @GameTest(template = "rewind_empty", batch = "town.police.monster", timeoutTicks = 600)
    public static void theyShootMonstersAndHolsterAgain(GameTestHelper h) {
        PoliceOfficerEntity o = officer(h, at(h, 1, 1));
        Zombie[] z = {null};
        h.startSequence().thenExecuteAfter(20, () -> {
            h.assertTrue(o.getMainHandItem().isEmpty() && PowerWeapons.is(o.holstered(), PowerWeapons.AGENT_PISTOL), "A pistol on the hip, hands empty: " + o.holstered());
            h.assertTrue(o.hasCustomName() && o.getName().getString().startsWith("Officer "), "They have a name: " + o.getName().getString());
            z[0] = EntityType.ZOMBIE.create(h.getLevel());
            Vec3 there = at(h, 7, 7);
            z[0].moveTo(there.x, there.y, there.z);
            z[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(Items.IRON_HELMET));   // no sun in this
            h.getLevel().addFreshEntity(z[0]);
        }).thenWaitUntil(() -> h.assertTrue(!z[0].isAlive(), "They shoot it dead: " + z[0].getHealth() + ", aiming " + o.aiming() + ", holding " + o.getMainHandItem()))
                .thenWaitUntil(() -> h.assertTrue(o.getMainHandItem().isEmpty() && !o.holstered().isEmpty(), "and put it away"))
                .thenExecute(o::discard).thenSucceed();
    }

    /** Killing one of them at a blow is as good as a second blow, not a third: the taser first, and the pistol only if they go on. */
    @GameTest(template = "rewind_empty", batch = "town.police.killing", timeoutTicks = 200)
    public static void someoneWhoKillsAtOneBlowIsTasedFirst(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PoliceOfficerEntity o = officer(h, at(h, 1, 1));
        Villager[] v = new Villager[2];
        for (int i = 0; i < 2; i++) {
            Villager someone = EntityType.VILLAGER.create(level);
            someone.moveTo(at(h, 6, 5 + i));
            someone.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
            v[i] = com.jayptucker.heroesevolved.village.Villagers.enter(level, someone);
            h.assertTrue(v[i] != null, "They arrive");
            v[i].setNoAi(true);
        }
        TownPeople.Visitor p = new TownPeople.Visitor(level, at(h, 5, 5));
        h.startSequence().thenExecuteAfter(20, () -> {
            v[0].hurt(level.damageSources().playerAttack(p), 1000);
            h.assertTrue(!v[0].isAlive(), "Dead at a blow: " + v[0].getHealth());
            h.assertTrue(Police.wanted(p) && !Police.dangerous(p) && o.getTarget() == p, "They're after them, with a taser");
        }).thenExecuteAfter(12, () -> {
            v[1].hurt(level.damageSources().playerAttack(p), 1);
            h.assertTrue(Police.dangerous(p), "Another blow, and it's the pistol");
            Police.standDown(level.getServer());
            o.discard();
            v[1].discard();
            p.leave();
        }).thenSucceed();
    }

    /** Someone who hurts one of the town's people is warned, then tased, then shot at; the villager is never hit by any of it. */
    @GameTest(template = "rewind_empty", batch = "town.police.person", timeoutTicks = 600)
    public static void aPersonIsWarnedThenTasedThenShotAt(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PoliceOfficerEntity o = officer(h, at(h, 1, 1));
        Villager someone = EntityType.VILLAGER.create(level);
        someone.moveTo(at(h, 6, 6));
        someone.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
        Villager v = com.jayptucker.heroesevolved.village.Villagers.enter(level, someone);   // with Minecraft Comes Alive, one of its people
        h.assertTrue(v != null, "They arrive");
        v.setNoAi(true);
        TownPeople.Visitor p = new TownPeople.Visitor(level, at(h, 5, 5));
        h.startSequence().thenExecuteAfter(20, () -> {
            v.hurt(level.damageSources().playerAttack(p), 1);
            h.assertTrue(Police.inTrouble(p) && !Police.wanted(p) && o.getTarget() == null, "The first blow is only a warning: " + v.getClass().getSimpleName() + " " + v.getHealth() + " of " + v.getMaxHealth() + ", removed " + v.isRemoved() + ", in trouble " + Police.inTrouble(p) + ", wanted " + Police.wanted(p) + ", after " + o.getTarget());
        }).thenWaitUntil(() -> h.assertTrue(o.aiming() && PowerWeapons.is(o.getMainHandItem(), PowerWeapons.AGENT_PISTOL), "with a gun drawn on them"))
                .thenWaitUntil(() -> h.assertTrue(!o.aiming() && o.getMainHandItem().isEmpty() && !Stun.held(p), "that goes back when they stop"))
                .thenExecute(() -> {
                    v.hurt(level.damageSources().playerAttack(p), 1);
                    h.assertTrue(Police.wanted(p) && !Police.dangerous(p) && o.getTarget() == p, "The second, and they're after them");
                }).thenWaitUntil(() -> h.assertTrue(o.getTarget() == null || Stun.held(p), "with a taser: " + o.getMainHandItem()))
                .thenExecuteAfter(12, () -> {})
                .thenWaitUntil(() -> h.assertTrue(!Stun.held(p), "and that wears off"))   // nobody hits anyone while it lasts
                .thenExecute(() -> {
                    v.invulnerableTime = 0;
                    v.hurt(level.damageSources().playerAttack(p), 1);
                    h.assertTrue(Police.dangerous(p) && o.getTarget() == p, "The third, and it's the pistol");
                }).thenWaitUntil(() -> h.assertTrue(PowerWeapons.is(o.getMainHandItem(), PowerWeapons.AGENT_PISTOL) && o.aiming(), "drawn on them"))
                .thenExecute(() -> {
                    float was = v.getHealth();
                    v.invulnerableTime = 0;
                    v.hurt(level.damageSources().mobAttack(o), 5);
                    h.assertTrue(v.getHealth() == was, "Nothing of theirs hurts a villager");
                    Police.standDown(level.getServer());
                    h.assertTrue(!Police.inTrouble(p) && o.getTarget() == null && o.getMainHandItem().isEmpty(), "Called off, all is forgiven");
                    o.discard();
                    v.discard();
                    p.leave();
                }).thenSucceed();
    }

    /**
     * Anyone a town is made with who has a trade has their offers written down, if only as none. Without them they are
     * thought up as the chunk is saved, on a generation thread, and a cartographer's treasure map locks the server up.
     */
    @GameTest(template = "rewind_empty", batch = "town.shops.offers", timeoutTicks = 40)
    public static void nobodyThinksUpTheirTradesWhileTheWorldIsMade(GameTestHelper h) {
        int keepers = 0;
        for (TownPlan.Design d : TownPlan.designs()) {
            var saved = h.getLevel().getStructureManager().getOrCreate(ResourceLocation.fromNamespaceAndPath("heroesevolved", "town/" + d.id())).save(new CompoundTag());
            for (Tag t : saved.getList("entities", Tag.TAG_COMPOUND)) {
                CompoundTag who = ((CompoundTag) t).getCompound("nbt");
                String job = who.getCompound("VillagerData").getString("profession");
                if (job.isEmpty() || job.equals("minecraft:none")) continue;
                keepers++;
                h.assertTrue(who.contains("Offers", Tag.TAG_COMPOUND), "The " + job + " in " + d.id() + " has offers");
                if (EntityType.create(who, h.getLevel()).orElseThrow() instanceof Villager v) h.assertTrue(v.getOffers().isEmpty(), "and none of them are thought up: " + v.getOffers().size());
            }
        }
        h.assertTrue(keepers >= Shops.Trade.values().length, "Every kind of shop has a keeper: " + keepers);
        h.succeed();
    }

    /** Whatever the day's goods, nothing bought in one shop sells to another for more than it cost, even to a friend. */
    @GameTest(template = "rewind_empty", batch = "town.shops.goods", timeoutTicks = 40)
    public static void noShopPaysMoreThanAnotherCharges(GameTestHelper h) {
        for (Growth.Mood mood : Growth.Mood.values()) {
            Map<Item, Double> costs = new HashMap<>(), pays = new HashMap<>();
            for (Shops.Trade trade : Shops.Trade.values())
                for (int seed = 0; seed < 24; seed++) {
                    var goods = Shops.goods(h.getLevel(), trade, mood, RandomSource.create(seed));
                    h.assertTrue(goods.size() == Shops.SELLS + Shops.BUYS, trade + " has " + goods.size() + " offers");
                    for (MerchantOffer o : goods) {
                        h.assertTrue(o.getXp() == 0 && !o.getResult().isEmpty(), trade + ": " + o.getResult());
                        if (o.getResult().is(Items.EMERALD)) pays.merge(o.getItemCostA().item().value(), o.getResult().getCount() / (double) o.getBaseCostA().getCount(), Math::max);
                        else {
                            int cost = o.getBaseCostA().getCount(), friend = Math.max(1, cost - Math.max(1, Math.round(cost * 0.15F)));
                            costs.merge(o.getResult().getItem(), friend / (double) o.getResult().getCount(), Math::min);
                        }
                    }
                }
            pays.forEach((item, pay) -> h.assertTrue(!costs.containsKey(item) || costs.get(item) >= pay, mood + ": " + item + " costs " + costs.get(item) + " and sells for " + pay));
        }
        h.succeed();
    }
}
