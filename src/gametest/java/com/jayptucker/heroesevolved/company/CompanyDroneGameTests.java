package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.weapons.Stun;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The Company's eyes (December 2026): what a drone sees and what brings it down; the investigator's drone and his
 * notebook; a convoy's drone and an ambush it never saw coming; a raid's searchlights marking whoever they find. In the
 * open sky, so a drone's heightmap is the arena's floor and not its lid.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CompanyDroneGameTests {
    private static BlockPos at(GameTestHelper h, int x, int z) { return h.absolutePos(new BlockPos(x, 2, z)); }

    private static Vec3 spot(GameTestHelper h, int x, int z) { return Vec3.atBottomCenterOf(at(h, x, z)); }

    private static BlockPos bell(GameTestHelper h) {
        BlockPos bell = at(h, 6, 6);
        h.getLevel().setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        return bell;
    }

    private static Villager villager(GameTestHelper h, BlockPos at) {
        Villager v = EntityType.VILLAGER.create(h.getLevel());
        v.moveTo(Vec3.atBottomCenterOf(at));
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        v.setNoAi(true);
        h.getLevel().addFreshEntity(v);
        return v;
    }

    private static ServerPlayer player(GameTestHelper h, Vec3 at, String name, ResourceLocation power) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(at);
        p.setGameMode(GameType.SURVIVAL);
        var data = com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty();
        if (power != null) data = data.assignDormant(power).unlock(power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, data);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    /** A drone held where it is put (no AI), {@code up} over {@code at}. */
    private static CompanyDrone drone(GameTestHelper h, Vec3 at, double up) {
        CompanyDrone d = CompanyDrone.create(ModEntities.COMPANY_DRONE.get(), h.getLevel(), at.add(0, up, 0));
        d.setNoAi(true);
        h.getLevel().addFreshEntity(d);
        return d;
    }

    private static void cleanup(GameTestHelper h, BlockPos bell, Entity... entities) {
        CompanyOps.callOffAll();
        for (Entity e : entities) {
            if (e instanceof ServerPlayer p) {
                CompanyAttention.forget(p);
                p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
            } else if (e != null) e.discard();
        }
        for (CompanyDrone d : h.getLevel().getEntitiesOfClass(CompanyDrone.class, new net.minecraft.world.phys.AABB(h.absolutePos(BlockPos.ZERO)).inflate(96)))
            d.discard();
        if (bell != null) VillageMemory.forget(h.getLevel(), bell);
    }

    private static boolean near(float a, float b) { return Math.abs(a - b) < 0.01F; }

    // ------------------------------------------------------------------
    // A drone
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 40, batch = "company.drone.sight")
    public static void aDroneSeesWhatItsLightFindsAndNotWhoHides(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 6, 9), "Wren", null);
        CompanyDrone d = drone(h, spot(h, 6, 6), 5);
        try {
            h.assertTrue(d.sees(p), "By day, in a clear line and in reach, it sees them");
            p.setInvisible(true);
            h.assertTrue(!d.sees(p), "Invisible, it doesn't");
            p.setInvisible(false);
            d.light(true);
            d.aimAt(spot(h, 6, 30));
            h.assertTrue(!d.sees(p), "With its light on, only what the light finds (or right under it)");
            d.aimAt(p.position());
            h.assertTrue(d.sees(p), "In the light's pool, it sees them");
            h.assertTrue(CompanyGeometry.inPool(d.beam(), p.position().add(CompanyGeometry.POOL - .2, 0, 0))
                    && !CompanyGeometry.inPool(d.beam(), p.position().add(CompanyGeometry.POOL + .3, 0, 0)), "The pool's edge is the drawing's");
            // A roof over them.
            for (int x = 4; x <= 8; x++) for (int z = 7; z <= 11; z++) h.getLevel().setBlockAndUpdate(at(h, x, z).above(2), Blocks.STONE.defaultBlockState());
            h.assertTrue(!d.sees(p), "Under a roof it can't see them");
            h.succeed();
        } finally { cleanup(h, null, p, d); }
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 40, batch = "company.drone.down")
    public static void aDroneTakesEveryBlowAndAnAimedPowerBringsItDown(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 6, 9), "Wren", null), mind = player(h, spot(h, 4, 9), "Ash", ModAbilities.TELEPATHY_ID);
        CompanyDrone a = drone(h, spot(h, 6, 6), 5), b = drone(h, spot(h, 3, 3), 5);
        boolean waiting = false;
        try {
            h.assertTrue(CompanyDrone.factor(p.damageSources().playerAttack(p)) == 1 && CompanyDrone.factor(h.getLevel().damageSources().generic()) == 1,
                    "A plain blow, or no one's, counts fully");
            a.hurt(p.damageSources().playerAttack(p), 4);
            h.assertTrue(near(a.getHealth(), CompanyGeometry.HEALTH - 4), "Four off: " + a.getHealth());
            var strong = new BossLocks.Key(BossLocks.Lock.OUT_OF_REACH, BossLocks.Role.BRING_DOWN, BossLocks.Strength.STRONG, BossLocks.Channel.AIMED);
            var good = new BossLocks.Key(BossLocks.Lock.OUT_OF_REACH, BossLocks.Role.BRING_DOWN, BossLocks.Strength.GOOD, BossLocks.Channel.AIMED);
            h.assertTrue(b.lock() == BossLocks.Lock.OUT_OF_REACH, "Out of reach in the air");
            b.answered(mind, strong);
            h.assertTrue(b.isAlive(), "A telepath's aim finds no mind in it");
            b.answered(p, good);
            h.assertTrue(b.isAlive() && near(b.getHealth(), CompanyGeometry.HEALTH * (1 - CompanyGeometry.AIMED_GOOD)), "A good answer takes most of it: " + b.getHealth());
            a.answered(p, strong);
            h.assertTrue(!a.isAlive(), "A strong one brings it down");
            // The wreck falls (a flying mob has no gravity of its own) and breaks up where it lands, not where it was hit.
            double y = a.getY();
            waiting = true;
            h.runAfterDelay(8, () -> {
                try {
                    h.assertTrue(a.getY() < y - .5 || a.isRemoved(), "Shot down, it falls: " + a.getY() + " from " + y);
                    h.assertTrue(h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(a.blockPosition()).inflate(1, 6, 1)).stream().noneMatch(i -> i.getY() > y - 1),
                            "Its parts don't pop out in the air where it was hit");
                    h.succeed();
                } finally { cleanup(h, null, p, mind, a, b); }
            });
        } finally { if (!waiting) cleanup(h, null, p, mind, a, b); }
    }

    // ------------------------------------------------------------------
    // The investigator
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 1600, batch = "company.drone.photos")
    public static void anInvestigatorWhoseDroneIsShotDownFilesOnlyWhatHeIsTold(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager a = villager(h, at(h, 3, 9));
        ServerPlayer p = player(h, spot(h, 11, 11), "Wren", null);
        CompanyAttention.raise(p, 30, null, "test");
        Investigation op = Investigation.start(h.getLevel(), p, at(h, 5, 5), bell, spot(h, 1, 1));
        h.assertTrue(op != null, "He comes");
        AtomicBoolean shot = new AtomicBoolean();
        h.onEachTick(() -> {
            if (!shot.get() && op.drone() != null && op.drone().isAlive()) {
                h.assertTrue(op.drone().mode() == CompanyDrone.Mode.ORBIT, "It circles the spot");
                shot.set(true);
                op.drone().hurt(p.damageSources().playerAttack(p), 100);
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(op.over(), "Not done yet: " + op.stage());
            h.assertTrue(shot.get() && !op.photos(), "His drone went up and came down");
            h.assertTrue(near(CompanyAttention.of(p), 30 + CompanyAttention.FILED / 2), "Only what he was told: " + CompanyAttention.of(p));
            cleanup(h, bell, a, p);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 1600, batch = "company.drone.lift")
    public static void hisNotebookCanBeLiftedFromBehindButNotToHisFace(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager a = villager(h, at(h, 3, 9));
        ServerPlayer p = player(h, spot(h, 11, 11), "Wren", null), thief = player(h, spot(h, 1, 3), "Ash", null);
        CompanyAttention.raise(p, 30, null, "test");
        Investigation op = Investigation.start(h.getLevel(), p, at(h, 5, 5), bell, spot(h, 1, 1));
        h.assertTrue(op != null, "He comes");
        CompanyAgentEntity agent = op.agent();
        AtomicBoolean tried = new AtomicBoolean(), noticed = new AtomicBoolean();
        h.onEachTick(() -> {
            if (!tried.get() && op.stage() == Investigation.Stage.QUESTIONING) {
                tried.set(true);
                Vec3 look = agent.getViewVector(1).multiply(1, 0, 1).normalize();
                thief.setPos(agent.position().add(look.scale(1.5)));
                h.assertTrue(!op.unseen(thief) && !op.lift(thief), "To his face, he keeps it");
                h.assertTrue(agent.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.WRITABLE_BOOK), "Still in his hand");
                thief.setPos(agent.position().subtract(look.scale(1.5)));
                h.assertTrue(op.unseen(thief) && op.lift(thief), "From behind, it's theirs");
                h.assertTrue(agent.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty(), "His hand is empty");
                ItemStack file = ItemStack.EMPTY;
                for (ItemStack s : thief.getInventory().items) if (s.is(Items.WRITTEN_BOOK)) file = s;
                var content = file.get(DataComponents.WRITTEN_BOOK_CONTENT);
                h.assertTrue(content != null && content.title().raw().equals("Company File: Wren") && content.pages().size() == 4,
                        "The Company's file on them: " + (content == null ? "none" : content.title().raw()));
                h.assertTrue(op.stage() == Investigation.Stage.QUESTIONING, "He hasn't noticed yet");
            }
            for (String s : Shouts.shouting(agent)) if (s.contains("Where's my notebook")) noticed.set(true);
        });
        h.succeedWhen(() -> {
            h.assertTrue(op.over(), "Not done yet: " + op.stage());
            h.assertTrue(op.lifted() && noticed.get(), "He reached for it at the spot, and it wasn't there");
            h.assertTrue(near(CompanyAttention.of(p), 30 - CompanyAttention.LIFTED), "He leaves with nothing: " + CompanyAttention.of(p));
            cleanup(h, bell, a, p, thief);
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 200, batch = "company.drone.caught")
    public static void reachingForItToHisFaceGivesYouAway(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager a = villager(h, at(h, 3, 9));
        ServerPlayer p = player(h, spot(h, 1, 3), "Wren", null);
        CompanyAttention.raise(p, 30, null, "test");
        Investigation op = Investigation.start(h.getLevel(), p, at(h, 5, 5), bell, spot(h, 1, 1));
        CompanyAgentEntity agent = op.agent();
        h.runAfterDelay(5, () -> {
            Vec3 look = agent.getViewVector(1).multiply(1, 0, 1).normalize();
            p.setPos(agent.position().add(look.scale(1.5)));
            h.assertTrue(!op.lift(p), "He keeps it");
            h.assertTrue(op.stage() == Investigation.Stage.LEAVING, "And he has seen enough");
            h.assertTrue(near(CompanyAttention.of(p), 30 + CompanyAttention.AGENT_SAW), "He knows their face: " + CompanyAttention.of(p));
            h.succeed();
            cleanup(h, bell, a, p);
        });
    }

    // ------------------------------------------------------------------
    // The convoy
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 480, batch = "company.drone.convoy")
    public static void aConvoysDroneSeesWhoeverComes(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager v = villager(h, at(h, 3, 6));
        v.setNoAi(false);
        ServerPlayer p = player(h, spot(h, 6, -60), "Wren", null);
        Convoy op = Convoy.start(h.getLevel(), p, bell, new Vec3(1, 0, 0));
        h.assertTrue(op != null && op.drone() != null, "Its drone goes up with it");
        ServerPlayer passer = player(h, op.center().add(0, 0, 22), "Ash", null);
        // Its own audience: a neighbouring test's player within its 32 blocks would alarm it (Convoy.only, as the notice tests).
        op.only(p, passer);
        // The drone starts its circle at a random angle and goes round once in about 350 ticks; from the far side it only
        // sees the passer once it comes round, so 200 ticks failed now and then (CI, December 2026). It gets a whole circle,
        // and a test that gives up still calls its convoy off: a convoy left walking took the next test's ground.
        h.onEachTick(() -> {
            if (op.spotted() && op.drone() != null && op.drone().mode() == CompanyDrone.Mode.TRACK) {
                try {
                    h.assertTrue(!op.alerted() && op.suppressor().getTarget() == null, "Seen, not stopped");
                    h.assertTrue(op.drone().tracked() == passer, "It keeps its eye on them");
                    boolean said = false;
                    for (CompanyAgentEntity g : op.guards()) for (String s : Shouts.shouting(g)) if (s.contains("eyes on someone")) said = true;
                    h.assertTrue(said, "The lead says so");
                    h.succeed();
                } finally { cleanup(h, bell, v, p, passer); }
            } else if (h.getTick() >= 440) {
                String why = "It sees them before they're close: alerted " + op.alerted() + ", over " + op.over()
                        + (op.drone() == null ? ", no drone" : ", drone " + String.format("%.1f", op.drone().distanceTo(passer))
                        + " off, sight " + op.drone().hasLineOfSight(passer) + ", sees " + op.drone().sees(passer) + ", " + op.drone().mode());
                cleanup(h, bell, v, p, passer);
                h.fail(why);
            }
        });
    }

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 60, batch = "company.drone.ambush")
    public static void aConvoyThatNeverSawYouComingIsCaughtFlatFooted(GameTestHelper h) {
        BlockPos bell = bell(h);
        Villager v = villager(h, at(h, 3, 6));
        v.setNoAi(false);
        ServerPlayer p = player(h, spot(h, 6, -60), "Wren", null);
        Convoy op = Convoy.start(h.getLevel(), p, bell, new Vec3(1, 0, 0));
        h.assertTrue(op != null && op.drone() != null, "Its drone goes up with it");
        op.only(p); // neighbouring tests' players would alarm it before the ambush
        CompanyDrone eye = op.drone();
        eye.hurt(p.damageSources().playerAttack(p), 100);
        h.runAfterDelay(1, () -> {
            h.assertTrue(!eye.isAlive() && op.drone() == null && !op.alerted(), "Shot down: they walk on, blind");
            CompanyAgentEntity rear = op.guards().getLast();
            ServerPlayer ambusher = player(h, rear.position().add(0, 0, 1.5), "Ash", null);
            rear.hurt(ambusher.damageSources().playerAttack(ambusher), 2);
            h.assertTrue(Stun.held(rear), "The first one struck reels");
            h.assertTrue(op.alerted(), "And then they all turn");
            h.succeed();
            cleanup(h, bell, v, p, ambusher);
        });
    }

    // ------------------------------------------------------------------
    // The raid
    // ------------------------------------------------------------------

    @GameTest(template = "rewind_empty", skyAccess = true, timeoutTicks = 120, batch = "company.drone.raid")
    public static void aRaidsSearchlightsMarkWhoeverTheyHold(GameTestHelper h) {
        ServerPlayer p = player(h, spot(h, 6, 6), "Wren", null), hidden = player(h, spot(h, 9, 6), "Ash", null);
        CompanyAttention.set(p, 90);
        Raid op = Raid.start(h.getLevel(), p, at(h, 6, 6), spot(h, 3, 3));
        h.assertTrue(op != null, "A raid");
        op.now();
        h.runAfterDelay(4, () -> {
            h.assertTrue(op.drones().size() == 2 && op.drones().stream().allMatch(d -> d.lit() && d.mode() == CompanyDrone.Mode.SWEEP),
                    "Two searchlights sweep the ground: " + op.drones().size());
            CompanyDrone d = op.drones().getFirst();
            d.setNoAi(true);
            d.moveTo(p.getX(), p.getY() + 7, p.getZ());
            d.aimAt(p.position());
            hidden.setInvisible(true);
        });
        h.runAfterDelay(4 + CompanyGeometry.MARK_TICKS + 4, () -> {
            h.assertTrue(op.marked(p) && p.hasEffect(MobEffects.GLOWING), "Held in the light: marked");
            h.assertTrue(!op.marked(hidden), "Invisible in the same light: not");
            h.assertTrue(op.drones().getFirst().mode() == CompanyDrone.Mode.TRACK, "The light stays on them");
            int on = 0;
            for (CompanyAgentEntity a : op.agents()) if (a.getTarget() == p) on++;
            h.assertTrue(on == op.agents().size(), "Every agent turns on them: " + on + " of " + op.agents().size());
            CompanyOps.callOffAll();
            h.assertTrue(op.drones().stream().allMatch(x -> x.mode() == CompanyDrone.Mode.RECALL), "Called off, the drones fly home");
            h.succeed();
            cleanup(h, null, p, hidden);
        });
    }
}
