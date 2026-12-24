package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.HoleEater;
import net.minecraft.server.level.ServerPlayer;

/** Previews only: whether somebody is being taken along the story, how the last one ended, and what is running where they are. */
public final class JumpPreviewLink {
    private JumpPreviewLink() {}

    public static boolean busy() { return AdminJump.busy(); }
    public static String last() { return AdminJump.last(); }
    /** Whether the last jump that ended is the one to {@code at} ("line" or "line:stop"), and got there. (A place that doesn't exist leaves the one before it there.) */
    public static boolean arrived(String at) {
        String[] parts = at.split(":", 2);
        AdminLayout.Line line = AdminLayout.line(parts[0]);
        AdminLayout.Stop stop = line == null || parts.length < 2 ? null : line.stop(parts[1]);
        return line != null && (parts.length < 2 || stop != null) && last().equals("There: " + line.title() + (stop == null ? "" : ": " + stop.title()) + ".");
    }
    /** The black hole opens over the End's island and eats it, with nobody there. */
    public static void eat(ServerPlayer p) {
        BlackHole.reset(p.getServer());
        BlackHole.openHere(p.getServer());
        HoleEater.beginNow(p.getServer());
        HoleEater.beginNow(p.getServer());
    }
    public static boolean eaten() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server != null && HoleEater.eaten(server);
    }
    /** Everyone online is in the hole, or through it. */
    public static boolean taken() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server != null && server.getPlayerList().getPlayers().stream().allMatch(q -> BlackHole.held(q) || com.jayptucker.heroesevolved.newworld.NewWorld.crossed(q));
    }
    /** Chapter One's last film is over (reading the note on his door is the players' to do), and nobody is watching anything. */
    public static boolean done() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server != null && com.jayptucker.heroesevolved.reborn.Reborn.from(server, com.jayptucker.heroesevolved.reborn.Beat.AFTER)
                && server.getPlayerList().getPlayers().stream().noneMatch(q -> AdminStory.running(server, q) != null);
    }
    public static int dragons() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? -1 : server.getLevel(net.minecraft.world.level.Level.END).getDragons().size();
    }
    /** Every Sylar in the End, him and the copies he splits into, and whether any of them has a stolen charge in him: "1 Sylar, 0 copies". */
    public static String sylars() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        int him = 0, copies = 0, charged = 0;
        for (var e : server.getLevel(net.minecraft.world.level.Level.END).getAllEntities()) if (e instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity s && !s.isRemoved()) {
            if (s.copy()) copies++; else him++;
            if (s.supercharged()) charged++;
        }
        return him + " Sylar, " + copies + (copies == 1 ? " copy" : " copies") + (charged > 0 ? ", with a stolen charge" : "");
    }
    /** He splits into copies, with a stolen charge in him, at {@code p}. */
    public static void split(ServerPlayer p) {
        var moves = AdminEvents.describe(p.getServer(), p).stream().filter(e -> e.id().equals("inheritance")).findFirst().orElseThrow().starts();
        for (String move : java.util.List.of("Supercharge him", "Split into copies")) com.jayptucker.heroesevolved.endgame.EndBattle.operatorMove(p, moves.indexOf(move));
    }
    /** Everyone online wears a chestplate that holds a charge (this preview's: {@link Suits}). */
    public static void suits(ServerPlayer p) {
        for (ServerPlayer q : p.getServer().getPlayerList().getPlayers()) q.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
    }
    /** What a suit in a mod like Mekanism would answer with, for the iron chestplate. */
    @net.neoforged.fml.common.EventBusSubscriber(modid = "heroesevolved", bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD)
    public static final class Suits {
        private static final java.util.Map<net.minecraft.world.item.ItemStack, Integer> CELLS = java.util.Collections.synchronizedMap(new java.util.IdentityHashMap<>());
        @net.neoforged.bus.api.SubscribeEvent public static void on(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
            if (!Boolean.getBoolean("heroes.preview.admin")) return;
            event.registerItem(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.ITEM, (stack, none) -> new net.neoforged.neoforge.energy.EnergyStorage(100_000, 100_000, 100_000, CELLS.getOrDefault(stack, 0)) {
                @Override public int extractEnergy(int most, boolean pretend) { int took = super.extractEnergy(most, pretend); if (!pretend) CELLS.put(stack, energy); return took; }
                @Override public int receiveEnergy(int most, boolean pretend) { int took = super.receiveEnergy(most, pretend); if (!pretend) CELLS.put(stack, energy); return took; }
            }, net.minecraft.world.item.Items.IRON_CHESTPLATE);
        }
        /** What each of them has left of it. */
        static String left(ServerPlayer p) {
            return p.getServer().getPlayerList().getPlayers().stream().map(q -> q.getGameProfile().getName() + " " + CELLS.getOrDefault(q.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), 0) / 1000 + "%").toList().toString();
        }
    }
    public static String left(ServerPlayer p) { return Suits.left(p); }
    /** {@code p} has Space-Time, awake, and the sword (or its shards) whoever had it carried. */
    public static void mine(ServerPlayer p) {
        com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.giveShared(p, com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID, true);
        for (ServerPlayer q : p.getServer().getPlayerList().getPlayers()) for (int i = 0; i < q.getInventory().getContainerSize(); i++) {
            var stack = q.getInventory().getItem(i);
            if (q == p || !stack.is(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get()) && !stack.is(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get())) continue;
            q.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
            p.getInventory().add(stack.copy());
        }
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
    }
    /** After the last cut: whose hand Hiro's sword is broken in, and whether this client's own {@code seen} shows it broken too. */
    public static String broken(ServerPlayer p, java.util.function.IntFunction<net.minecraft.world.entity.Entity> seen) {
        var sword = com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get();
        var shards = com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get();
        for (ServerPlayer q : p.getServer().getPlayerList().getPlayers()) {
            var here = seen.apply(q.getId()) instanceof net.minecraft.world.entity.LivingEntity body ? body.getMainHandItem() : net.minecraft.world.item.ItemStack.EMPTY;
            if (q.getMainHandItem().is(shards)) return (here.is(shards) ? "PASS" : "FAIL") + ": Hiro's sword is broken in " + q.getGameProfile().getName() + "'s hand, and this screen shows " + here;
            if (q.getInventory().countItem(sword) > 0) return "FAIL: Hiro's sword is still whole, in " + q.getGameProfile().getName() + "'s pack";
        }
        return "FAIL: nobody holds Hiro's sword, whole or broken";
    }
    /** {@code q} is on the server's list of who is online (its getter is read-only). */
    @SuppressWarnings("unchecked")
    public static void online(ServerPlayer q) {
        try {
            var list = net.minecraft.server.players.PlayerList.class.getDeclaredField("players");
            var index = net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");
            list.setAccessible(true);
            index.setAccessible(true);
            ((java.util.List<ServerPlayer>) list.get(q.getServer().getPlayerList())).add(q);
            ((java.util.Map<java.util.UUID, ServerPlayer>) index.get(q.getServer().getPlayerList())).put(q.getUUID(), q);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    public static String around(ServerPlayer p) {
        String running = AdminStory.running(p.getServer(), p);
        var all = p.getServer().getPlayerList().getPlayers();
        return all.stream().filter(q -> q.level() == p.level() && q.distanceTo(p) < 64).count() + " of " + all.size() + " together, " + (p.level().dimension() == net.minecraft.world.level.Level.END ? p.serverLevel().getEntities(net.minecraft.world.entity.EntityType.END_CRYSTAL, c -> true).size() + " crystals, " : "")
                + p.level().dimension().location().getPath() + " " + p.blockPosition().toShortString() + ", " + (running == null ? "nothing is running." : running);
    }
}
