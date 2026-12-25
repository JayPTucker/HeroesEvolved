package com.jayptucker.heroesevolved.mission;

import com.jayptucker.heroesevolved.compat.worn.WornGear;
import com.jayptucker.heroesevolved.duplication.DupFixtures;
import com.jayptucker.heroesevolved.duplication.Homebody;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Whoever dies in the middle of a mission keeps everything, once, and nobody else's death is any different
 * ({@link KeptBelongings}). The mission here is the Director's fight, which needs no land of its own; which places are one is
 * asked in {@code reborn/RebornMissionGameTests}, {@code reborn/ShipGameTests}, {@code nights/NightsGameTests} and
 * {@code turning/TurningGameTests}. {@code -- -Pcurios} and {@code -- -Pbackpacked} put a ring and a backpack on them too (tagged for any slot in
 * {@code src/gametest/resources/data/curios}, or Curios wouldn't carry it to the new body), and
 * with a gravestone mod's jar in the run (Epitaphs, which no repository serves) no grave may stand.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MissionDeathGameTests {
    private MissionDeathGameTests() {}

    /** The world's own rule is off here, as on the user's server, and stays off. */
    private static boolean ruled(ServerLevel level) { return level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY); }

    /** Somebody real, whose death is the game's own, with one thing in every kind of place; {@code heard} is what they are told. */
    private static ServerPlayer player(GameTestHelper h, Vec3 at, List<String> heard) {
        ServerLevel level = h.getLevel();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "MissionTester");
        ServerPlayer p = new ServerPlayer(level.getServer(), level, profile, ClientInformation.createDefault());
        try {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            channel.set(connection, new EmbeddedChannel());
            hear(p, connection, heard);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        ungraced(p);
        p.setGameMode(GameType.SURVIVAL);
        p.setPos(at);
        load(p);
        return p;
    }
    /** {@code heard} gets every line the game says to {@code p} in chat. */
    private static void hear(ServerPlayer p, Connection connection, List<String> heard) {
        p.connection = new ServerGamePacketListenerImpl(p.getServer(), connection, p, CommonListenerCookie.createInitial(p.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) { send(packet, null); }
            @Override public void send(Packet<?> packet, @Nullable PacketSendListener then) { if (packet instanceof ClientboundSystemChatPacket chat) heard.add(chat.content().getString()); }
        };
    }
    private static void load(ServerPlayer p) {
        ItemStack cursed = new ItemStack(Items.IRON_SWORD);
        cursed.enchant(p.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.VANISHING_CURSE), 1);
        p.getInventory().setItem(3, cursed);
        p.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
        p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        p.setExperienceLevels(12);
        for (Worn worn : worn()) worn.on(p);
    }

    /** Something worn in another mod's slot: that mod's, where in it, and what. */
    private record Worn(String kind, ItemStack stack) {
        void on(ServerPlayer p) {
            CompoundTag e = new CompoundTag();
            e.putString("Kind", kind);
            e.putInt("Box", 0);
            e.putInt("Slot", 0);
            e.put("Item", stack.save(p.registryAccess()));
            ListTag one = new ListTag();
            one.add(e);
            if (!WornGear.give(p, one, p.registryAccess()).isEmpty()) throw new AssertionError("Nowhere to wear a " + stack + " in " + kind);
        }
    }
    private static List<Worn> worn() {
        List<Worn> out = new ArrayList<>();
        if (ModList.get().isLoaded("curios")) out.add(new Worn("curios", new ItemStack(Items.GOLD_INGOT)));
        if (ModList.get().isLoaded("backpacked")) out.add(new Worn("backpacked", new ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("backpacked:backpack")))));
        return out;
    }

    /** Every item they have, in vanilla's slots and other mods', by where it is. */
    private static List<String> has(ServerPlayer p) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (!p.getInventory().getItem(i).isEmpty()) out.add(i + " " + p.getInventory().getItem(i));
        ListTag worn = WornGear.snapshot(p, p.registryAccess());
        if (worn != null) for (Tag t : worn) { CompoundTag e = (CompoundTag) t; out.add(e.getString("Kind") + " " + e.getInt("Box") + " " + e.getInt("Slot") + " " + ItemStack.parseOptional(p.registryAccess(), e.getCompound("Item")).getItem()); }
        return out;
    }
    private static AABB round(ServerPlayer p) { return new AABB(p.blockPosition()).inflate(8); }
    /** What lies about where they fell. */
    private static List<Entity> dropped(ServerPlayer p) { return p.serverLevel().getEntitiesOfClass(Entity.class, round(p), e -> (e instanceof ItemEntity || e instanceof ExperienceOrb) && !e.isRemoved()); }
    private static int lying(ServerPlayer p, Item item) { return dropped(p).stream().filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast).filter(i -> i.getItem().is(item)).mapToInt(i -> i.getItem().getCount()).sum(); }
    /** The gravestones there, a gravestone mod's. */
    private static List<BlockPos> graves(ServerPlayer p) {
        return BlockPos.betweenClosedStream(round(p)).filter(at -> BuiltInRegistries.BLOCK.getKey(p.level().getBlockState(at).getBlock()).getNamespace().equals("epitaphs")).map(BlockPos::immutable).toList();
    }
    private static void sweep(ServerPlayer p) {
        dropped(p).forEach(Entity::discard);
        graves(p).forEach(at -> p.level().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
    }
    private static ServerPlayer wake(ServerPlayer p) { return p.getServer().getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED); }
    private static void kill(ServerPlayer p) { p.hurt(p.damageSources().genericKill(), 10_000); }

    /** A test with the Director out over the test's own ground until it stops him; {@code run} is given somewhere under his dome. */
    private static void fight(GameTestHelper h, Consumer<Vec3> run) {
        BlockPos ground = h.absolutePos(new BlockPos(1, 1, 1));
        // (Its middle is well inside the drawing: this puts it over the test.)
        OutpostStructure.Site at = new OutpostStructure.Site(ground, Rotation.NONE);
        Vec3 off = com.jayptucker.heroesevolved.turning.NoonGeometry.centre(at).subtract(Vec3.atLowerCornerOf(ground));
        try {
            NoonFight.bar(h.getLevel(), new OutpostStructure.Site(ground.offset(-(int) off.x, 0, -(int) off.z), Rotation.NONE), List.of());
            run.accept(Vec3.atBottomCenterOf(ground));
        } finally { NoonFight.stop(); }
        h.succeed();
    }

    /** Everything stays in its own slot, through a save and a stopped server, and the next death, back out in the world, is an ordinary one: nothing is there twice. */
    @GameTest(template = "rewind_empty", batch = "mission.death.keeps", timeoutTicks = 200)
    public static void aDeathInTheMiddleOfAMissionKeepsEverythingOnce(GameTestHelper h) {
        fight(h, at -> {
            List<String> heard = new ArrayList<>();
            ServerPlayer p = player(h, at, heard), woken = null;
            sweep(p);
            try {
                h.assertTrue(!ruled(h.getLevel()) && "flare".equals(Missions.at(p)), "In a world without the rule, in the middle of a mission: " + Missions.at(p));
                List<String> had = has(p);
                h.assertTrue(had.size() == 4 + worn().size(), "They carry one of everything: " + had);
                kill(p);
                h.assertTrue(p.isDeadOrDying() && KeptBelongings.keeps(p), "They die of it, and keep what they carry");
                h.assertTrue(has(p).equals(had) && dropped(p).isEmpty() && graves(p).isEmpty(), "Nothing leaves them: " + has(p) + ", on the ground " + dropped(p) + ", graves " + graves(p));
                h.assertTrue(!KeptBelongings.on() && !ruled(h.getLevel()), "The world's own rule is what it was");

                // They leave from the death screen, or the server stops there.
                CompoundTag saved = p.saveWithoutId(new CompoundTag());
                ServerPlayer again = player(h, at, heard);
                again.load(saved);
                h.assertTrue(KeptBelongings.keeps(again), "Saved with the body");

                // By then the mission may be long over.
                NoonFight.stop();
                woken = wake(p);
                h.assertTrue(has(woken).equals(had) && woken.experienceLevel == 12, "They wake with all of it where it was, and their levels: " + has(woken) + ", level " + woken.experienceLevel);
                h.assertTrue(!KeptBelongings.keeps(woken) && !KeptBelongings.on(), "It was that one death's");
                h.assertTrue(heard.stream().anyMatch(s -> s.contains("mission")), "and they are told why: " + heard);

                heard.clear();
                woken.setPos(at);
                woken.invulnerableTime = 0;
                ungraced(woken);
                h.assertTrue(Missions.at(woken) == null, "Out in the world again");
                kill(woken);
                h.assertTrue(woken.isDeadOrDying() && !KeptBelongings.keeps(woken) && has(woken).isEmpty(), "The next death is the world's own: " + has(woken));
                boolean grave = !graves(woken).isEmpty();
                h.assertTrue(grave == ModList.get().isLoaded("epitaphs"), "With a gravestone mod there is a grave: " + graves(woken));
                if (!grave) h.assertTrue(lying(woken, Items.DIAMOND) == 7 && lying(woken, Items.DIAMOND_CHESTPLATE) == 1 && lying(woken, Items.SHIELD) == 1 && lying(woken, Items.IRON_SWORD) == 0, "Everything is on the ground once, but what vanishes: " + dropped(woken));
                sweep(woken);
                ServerPlayer last = wake(woken);
                woken.getServer().getPlayerList().remove(woken);
                woken = last;
                h.assertTrue(has(woken).isEmpty() && woken.experienceLevel == 0 && heard.stream().noneMatch(s -> s.contains("mission")), "and they wake with nothing: " + has(woken) + ", " + heard);
            } finally {
                sweep(p);
                if (woken != null) woken.getServer().getPlayerList().remove(woken);
            }
        });
    }
    private static void ungraced(ServerPlayer p) {
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** Two die at once, one of them nowhere near the mission; and a death that something stops covers no other. */
    @GameTest(template = "rewind_empty", batch = "mission.death.others", timeoutTicks = 200)
    public static void nobodyElsesDeathIsAnyDifferent(GameTestHelper h) {
        fight(h, at -> {
            ServerPlayer in = player(h, at, new ArrayList<>()), out = player(h, at, new ArrayList<>());
            List<String> had = has(in);
            boolean[] took = {false}, stops = {false};
            Consumer<LivingDeathEvent> both = e -> {
                if (e.getEntity() != in || took[0]) return;
                if (stops[0]) { in.setHealth(10); e.setCanceled(true); return; }
                h.assertTrue(ruled(h.getLevel()), "To everything that asks while they die, the rule is on");
                // (The mission is over for whoever is still to die of the same blow.)
                NoonFight.stop();
                kill(out);
                took[0] = true;
                h.assertTrue(ruled(h.getLevel()), "and still is once somebody else has died in the middle of it");
            };
            NeoForge.EVENT_BUS.addListener(both);
            try {
                stops[0] = true;
                kill(in);
                h.assertTrue(in.isAlive() && !KeptBelongings.keeps(in) && !KeptBelongings.on(), "A death that is stopped keeps nothing");
                stops[0] = false;
                sweep(in);
                in.invulnerableTime = 0;
                kill(in);
                h.assertTrue(took[0] && has(in).equals(had) && has(out).isEmpty(), "Each death is judged for itself: " + has(in) + " and " + has(out));
                if (graves(out).isEmpty()) h.assertTrue(lying(out, Items.DIAMOND) == 7, "The other's things are on the ground once: " + dropped(out));

                // The same body, brought back by something, and dead again with the mission over.
                sweep(in);
                in.setHealth(10);
                in.invulnerableTime = 0;
                kill(in);
                h.assertTrue(in.isDeadOrDying() && !KeptBelongings.keeps(in) && has(in).isEmpty(), "The one before doesn't cover it: " + has(in));
            } finally {
                NeoForge.EVENT_BUS.unregister(both);
                sweep(in);
            }
        });
    }

    /** Duplication's one left at home wakes with the pack that fell in a mission, and it is nowhere else ({@code DuplicationGameTests.someoneAtHomeIsStillThem} is anywhere else). */
    @GameTest(template = "rewind_empty", batch = "mission.death.home", timeoutTicks = 200)
    public static void theOneAtHomeHasWhatFellInAMission(GameTestHelper h) {
        fight(h, at -> {
            List<String> heard = new ArrayList<>();
            NewHero hero = new NewHero(h, NewPowers.DUPLICATION, 20, true);
            ServerPlayer p = hero.p;
            try {
                hear(p, p.connection.getConnection(), heard);
                p.getInventory().clearContent();
                p.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
                Vec3 home = p.position();
                DupFixtures.home(hero);
                p.setPos(at);
                p.invulnerableTime = 0;
                h.assertTrue(Missions.at(p) != null, "In the middle of a mission");
                p.hurt(p.damageSources().magic(), 500);
                h.assertTrue(p.isAlive() && !Homebody.has(p), "They are the one at home: " + p.getHealth() + ", " + p.position() + " of " + home);
                h.assertTrue(p.getInventory().getItem(20).getCount() == 7 && lying(p, Items.DIAMOND) == 0, "with what they carried, once: " + has(p) + ", " + dropped(p));
                h.assertTrue(heard.stream().anyMatch(s -> s.contains("everything")) && heard.stream().noneMatch(s -> s.contains("where you fell")), "and are told so: " + heard);
            } finally {
                sweep(p);
                hero.clean();
            }
        });
    }
}
