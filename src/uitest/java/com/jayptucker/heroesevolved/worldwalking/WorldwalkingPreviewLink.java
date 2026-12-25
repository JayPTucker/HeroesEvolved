package com.jayptucker.heroesevolved.worldwalking;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** What the photographs of Worldwalking (uitest/NewPowersPreview) set up by hand, from inside its own package. */
public final class WorldwalkingPreviewLink {
    private WorldwalkingPreviewLink() {}
    /** A seam already hanging at {@code at}, as if a shard had been thrown there. */
    public static Seams.Seam seam(ServerPlayer p, Vec3 at) {
        return Seams.open(p, at, WorldwalkingService.upright(p), WorldwalkingGeometry.THROWN_LENGTH, WorldwalkingGeometry.width(WorldwalkingGeometry.THROWN_LENGTH, WorldwalkingGeometry.WIDEST), false, Shards.SHARDS.send(p), WorldwalkingGeometry.SEAM_TICKS);
    }
    /** Every shard cracked: Shatterpoint is there to be taken, and the next cut breaks them. */
    public static void crack(ServerPlayer p) { Shards.SHARDS.crackAll(p); }
    /** The heart skips in {@code ticks}. */
    public static void beat(ServerPlayer p, int ticks) { Heartbeat.next(p, ticks); }
    public static void reset(ServerPlayer p) { alone(); BrokenBlade.forget(p); Doors.forget(p); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY); Shards.SHARDS.fill(p); OldLand.use(p); }
    /** Its own hilt in the hand; {@code drawn} with the pieces over it already. */
    public static void hilt(ServerPlayer p, boolean drawn) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD_SHARDS.get()));
        if (drawn) BrokenBlade.ready(p);
    }
    /** Hiro's own sword, to hold ours up against. */
    public static void katana(ServerPlayer p) { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get())); }
    public static void use(ServerPlayer p) { BrokenBlade.use(p); }
    /** The power awake in {@code p}, at {@code level}, with every shard home and a heart that keeps still; the hilt, if any, wherever they have it. */
    public static void awake(ServerPlayer p, int level) {
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().replaceWithUnlockedPower(com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING));
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(p, level);
        Shards.SHARDS.fill(p);
        Heartbeat.next(p, 1_000_000);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
    }
    /** Their door to the shop, if one stands: shut, and another may be opened at once. */
    public static void shut(ServerPlayer p) { ShopDoor.shut(p); ShopDoor.rested(p); com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, 10_000); }

    public static void cage(ServerPlayer p) { if (!ClosingSeams.canUse(p) || !ClosingSeams.activate(p, 3)) com.jayptucker.heroesevolved.uitest.PreviewQuiet.report("NEW_POWERS FAIL closing seams refused"); }
    /** As one who lost {@code power} in the crossing (null for one who never had any). */
    public static void self(ServerPlayer p, String power) {
        var history = new com.jayptucker.heroesevolved.intro.PowerIntroHistory(power == null ? java.util.Set.of() : java.util.Set.of(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", power)));
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY, history);
        if (!OldSelf.canUse(p) || !OldSelf.activate(p, 3)) com.jayptucker.heroesevolved.uitest.PreviewQuiet.report("NEW_POWERS FAIL old self refused");
    }
    /** A blow of {@code foe}'s on them. */
    public static void blow(ServerPlayer p, net.minecraft.world.entity.Entity foe) { p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.LivingEntity) foe), 8); }

    // ---- Waking

    private static net.minecraft.core.BlockPos bed;
    /** A cabin in the old world with somebody's things in it, as they left it: the bed is where they last slept. */
    private static net.minecraft.core.BlockPos cabin(ServerPlayer p) {
        if (bed != null) return bed;
        var far = p.getServer().overworld();
        net.minecraft.core.BlockPos at = null;
        for (int i = 0; i < 40 && at == null; i++) {
            var here = new net.minecraft.core.BlockPos(900 + i * 48, 0, 700);
            far.getChunk(here);
            here = far.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here);
            if (far.getFluidState(here.below()).isEmpty() && here.getY() > 62) at = here;
        }
        if (at == null) throw new AssertionError("no dry land for the cabin");
        for (int x = -4; x <= 4; x++) for (int z = -7; z <= 3; z++) for (int y = -3; y <= 9; y++) {
            boolean wall = Math.abs(x) == 4 || z == -7 || z == 3, corner = Math.abs(x) == 4 && (z == -7 || z == 3);
            var s = y < -1 ? net.minecraft.world.level.block.Blocks.COBBLESTONE : y == -1 ? net.minecraft.world.level.block.Blocks.OAK_PLANKS : y > 3 ? net.minecraft.world.level.block.Blocks.AIR : y == 3 ? net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS
                    : corner ? net.minecraft.world.level.block.Blocks.SPRUCE_LOG : wall ? (y == 1 && (z == 3 && Math.abs(x) == 2 || Math.abs(x) == 4 && Math.abs(z + 2) == 2) ? net.minecraft.world.level.block.Blocks.GLASS : net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS) : net.minecraft.world.level.block.Blocks.AIR;
            far.setBlock(at.offset(x, y, z), s.defaultBlockState(), 2);
        }
        var face = net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
        var north = net.minecraft.core.Direction.NORTH;
        var red = net.minecraft.world.level.block.Blocks.RED_BED.defaultBlockState().setValue(face, north.getOpposite());
        far.setBlock(at, red.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), 2);
        far.setBlock(at.south(), red.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 2);
        far.setBlock(at.offset(2, 0, 2), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, north), 2);
        far.setBlock(at.offset(3, 0, 2), net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState(), 2);
        far.setBlock(at.offset(-1, 0, 2), net.minecraft.world.level.block.Blocks.BOOKSHELF.defaultBlockState(), 2);
        far.setBlock(at.offset(-1, 1, 2), net.minecraft.world.level.block.Blocks.LANTERN.defaultBlockState(), 2);
        far.setBlock(at.offset(-2, 0, 2), net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, north), 2);
        for (int x = -1; x <= 1; x++) for (int z = -3; z <= -2; z++) far.setBlock(at.offset(x, 0, z), net.minecraft.world.level.block.Blocks.BLUE_CARPET.defaultBlockState(), 2);
        far.setBlock(at.offset(0, 0, -7), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        far.setBlock(at.offset(0, 1, -7), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        return bed = at;
    }
    /** Worldwalking asleep in {@code p}, who crossed with Space-Time and slept in that cabin before. */
    public static void asleep(ServerPlayer p) {
        var at = cabin(p);
        com.jayptucker.heroesevolved.intro.PowerIntroService.cancel(p);
        com.jayptucker.heroesevolved.events.AwakeningService.forget(p);
        com.jayptucker.heroesevolved.newworld.NewWorldData.get(p.getServer()).bearer(p.getUUID(), p.getGameProfile().getName());
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().assignDormant(com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING));
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY, com.jayptucker.heroesevolved.intro.PowerIntroHistory.empty());
        var w = WalkerData.get(p.getServer()).of(p.getUUID());
        w.home = net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD, at);
        w.given = 0; w.woke = w.near = false;
        OldLand.forget(p);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
    }
    /** Their heart stops, as it does at a dawn when nothing came for them first. */
    public static void heartStops(ServerPlayer p) {
        if (!com.jayptucker.heroesevolved.events.AwakeningService.heartStops(p)) com.jayptucker.heroesevolved.uitest.PreviewQuiet.report("NEW_POWERS FAIL the heart did not stop");
    }
    public static void stir(ServerPlayer p) { WorldwalkingService.show(p, com.jayptucker.heroesevolved.styles.Piece.WW_WAKE, Shards.heart(p), Shards.heart(p).add(0, 1, 0), 1, p, Waking.STIR); }
    public static void home(ServerPlayer p) { System.out.println("NEW_POWERS home: offset " + OldLand.offset(p) + ", bed " + bed + ", at them " + (OldLand.offset(p) == null ? null : bed.subtract(OldLand.offset(p))) + ", they stand at " + p.blockPosition()); }

    /** Two waymarks on dry land far off, and somewhere stood in the new Nether. */
    public static void places(ServerPlayer p) {
        WalkerData data = WalkerData.get(p.getServer());
        WalkerData.Walker w = data.of(p.getUUID());
        w.marks.clear();
        var world = com.jayptucker.heroesevolved.newworld.NewWorld.world(p.getServer());
        for (int i = 1; i < 14 && w.marks.size() < 2; i++) {
            net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(150 + i * 340, 0, 150);
            world.getChunk(at);
            at = world.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            if (!world.getFluidState(at.below()).isEmpty()) continue;
            data.mark(p.getUUID(), world.dimension(), at, world.getBiome(at).unwrapKey().orElseThrow().location(), 3);
            force(world, at);
        }
        var nether = p.getServer().getLevel(com.jayptucker.heroesevolved.newworld.NewWorld.NETHER);
        if (nether == null) return;
        for (int i = 0; i < 40; i++) {
            net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(40 + i * 5, 100, 40);
            nether.getChunk(at);
            for (int y = 100; y > 34; y--) if (nether.getBlockState(at.atY(y)).isAir() && nether.getBlockState(at.atY(y + 1)).isAir() && nether.getBlockState(at.atY(y - 1)).isSolidRender(nether, at.atY(y - 1))) {
                w.places.put(nether.dimension(), at.atY(y)); force(nether, at); return;
            }
        }
    }
    private static void force(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos at) { for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true); }
    /** The place a door is cut to unless another is looked at. */
    public static void last(ServerPlayer p, int mark) {
        WalkerData.Walker w = WalkerData.get(p.getServer()).of(p.getUUID());
        w.last = mark < 0 ? "world:1" : mark < w.marks.size() ? "mark:" + w.marks.get(mark).id() : "";
        System.out.println("NEW_POWERS offered " + Doors.choices(p) + ", last " + w.last);
    }
    private static final java.util.List<ServerPlayer> OTHERS = new java.util.ArrayList<>();
    /** Another player, there only to be seen or to use a power: {@code power} is theirs. They leave when the next scene is set. */
    public static ServerPlayer other(net.minecraft.server.level.ServerLevel level, Vec3 at, float yaw, String name, net.minecraft.resources.ResourceLocation power) {
        return other(level, at, yaw, name, power, java.util.UUID.randomUUID());
    }
    /** The same, whose id (and so which of the game's own skins they wear, and anything else picked from it) is given. */
    public static ServerPlayer other(net.minecraft.server.level.ServerLevel level, Vec3 at, float yaw, String name, net.minecraft.resources.ResourceLocation power, java.util.UUID id) {
        // Nobody's foe either, unless they say so: a fake player harms no other.
        var other = new net.neoforged.neoforge.common.util.FakePlayer(level, new com.mojang.authlib.GameProfile(id, name)) {
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player to) { return server.isPvpAllowed() && !isAlliedTo(to); }
        };
        // A packet sent to somebody with no line to anywhere has to go somewhere.
        try {
            var connection = other.connection.getConnection();
            java.lang.reflect.Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        other.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().assignDormant(power).unlock(power));
        other.moveTo(at.x, at.y, at.z, yaw, 0);
        other.setYHeadRot(yaw);
        // Nobody's game draws a player it was never told is there.
        for (ServerPlayer seen : level.players()) seen.connection.send(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(java.util.List.of(other)));
        level.addNewPlayer(other);
        OTHERS.add(other);
        return other;
    }
    public static void alone() {
        for (ServerPlayer o : OTHERS) { WorldwalkingService.forget(o); o.serverLevel().removePlayerImmediately(o, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED); }
        OTHERS.clear();
    }
    /** Someone who never crossed, standing behind the seam {@code p} looks into, dressed for it. */
    public static void stayed(ServerPlayer p, Vec3 at) {
        var offset = OldLand.offset(p);
        var far = OldLand.far(p);
        if (offset == null || far == null) { com.jayptucker.heroesevolved.uitest.PreviewQuiet.report("NEW_POWERS FAIL nobody could stay: no old land"); return; }
        // Wherever over there is open to be seen from here, near the place asked for.
        Vec3 into = Vec3.atLowerCornerOf(offset), eye = p.getEyePosition().add(into), best = null;
        for (double r = 0; r < 7 && best == null; r += .5) for (int i = 0; i < 12 && best == null; i++) for (int y = 3; y >= -3 && best == null; y--) {
            Vec3 there = at.add(into).add(Math.cos(i * .5236) * r, y, Math.sin(i * .5236) * r);
            if (there.subtract(eye).normalize().dot(p.getLookAngle()) < .95 || there.distanceTo(eye) < 5) continue;
            var box = net.minecraft.world.entity.EntityType.PLAYER.getDimensions().makeBoundingBox(there);
            if (!far.noCollision(box) || far.noCollision(box.move(0, -.6, 0))) continue;
            boolean seen = true;
            for (double up : new double[]{.4, 1.1, 1.7}) seen &= far.clip(new net.minecraft.world.level.ClipContext(eye, there.add(0, up, 0), net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
            if (seen) best = there;
        }
        // Nowhere, with a hill or a tree in the way: a ledge of their own then, a little way off (nothing over there is the player's).
        if (best == null) {
            best = Vec3.atBottomCenterOf(net.minecraft.core.BlockPos.containing(at.add(into)));
            net.minecraft.core.BlockPos on = net.minecraft.core.BlockPos.containing(best);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -8; dz <= 2; dz++) for (int y = 0; y < 5; y++) far.setBlockAndUpdate(on.offset(dx, y, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            far.setBlockAndUpdate(on.below(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
        }
        ServerPlayer other = other(far, best, 160, "Guynorman", com.jayptucker.heroesevolved.newpower.NewPowers.AURORA);
        other.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
        other.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LANTERN));
    }
    public static void bell(ServerPlayer p, net.minecraft.core.BlockPos at) { if (!WorldwalkingNodes.inTune(p, at)) com.jayptucker.heroesevolved.uitest.PreviewQuiet.report("NEW_POWERS FAIL the bell said nothing"); }
    /** They walk about over there. */
    public static void stroll(double x, double z) { for (ServerPlayer o : OTHERS) o.setPos(o.position().add(x, 0, z)); }
    /** For the other powers' photographs: a Worldwalker friend's seams, hanging at {@code at}. */
    public static void friend(ServerPlayer p, Vec3 stand, Vec3... at) {
        ServerPlayer friend = other(p.serverLevel(), stand, 0, "Bearer", com.jayptucker.heroesevolved.newpower.NewPowers.WORLDWALKING);
        com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(friend, 20);
        Shards.SHARDS.fill(friend);
        // On their team, or other people's light would look for them as it looks for any foe.
        var board = p.getServer().getScoreboard();
        var team = board.getPlayerTeam("preview") == null ? board.addPlayerTeam("preview") : board.getPlayerTeam("preview");
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(friend.getScoreboardName(), team);
        for (Vec3 one : at) Seams.open(friend, one, new Vec3(.2, 1, 0).normalize(), WorldwalkingGeometry.THROWN_LENGTH, WorldwalkingGeometry.WIDEST, false, Shards.SHARDS.send(friend), 1200);
    }

    /** How far the search for everyone's old land has got: said when a scene gives up waiting for it. */
    public static String searching() {
        StringBuilder out = new StringBuilder();
        try {
            var lands = OldLand.class.getDeclaredField("LANDS"); lands.setAccessible(true);
            for (Object land : ((java.util.Map<?, ?>) lands.get(null)).values()) {
                for (String name : new String[]{"p", "near", "far", "anchor", "offset", "tried", "some", "waiting", "waited", "tickets", "wanted", "pieces"}) {
                    var field = land.getClass().getDeclaredField(name); field.setAccessible(true);
                    Object value = field.get(land);
                    out.append(name).append('=').append(value instanceof java.util.Collection<?> c ? c.size() + (name.equals("wanted") ? c.toString() : "") : value).append(' ');
                }
                out.append("| ");
            }
        } catch (ReflectiveOperationException e) { return e.toString(); }
        return out.isEmpty() ? "nobody has one" : out.toString();
    }

    /** One standing here, as if they had planted it. */
    public static void mark(ServerPlayer p, Vec3 at) { WalkerData.get(p.getServer()).mark(p.getUUID(), p.level().dimension(), net.minecraft.core.BlockPos.containing(at), p.level().getBiome(p.blockPosition()).unwrapKey().orElseThrow().location(), 3); }
}
