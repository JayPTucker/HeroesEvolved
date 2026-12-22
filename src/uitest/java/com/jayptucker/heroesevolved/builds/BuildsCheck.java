package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.network.BuildModelPayload;
import com.jayptucker.heroesevolved.structure.Blueprint;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The builds' step in the multiplayer check ({@code -PcheckOnly=builds}, {@code uitest/MultiplayerCheckServer}): the box
 * being marked, two builds adrift (one the worst a build can be: 64 blocks a side, no two neighbours alike) and one coming
 * down, all over a real connection. Server code only; the client looks for them in MultiplayerCheckClient.
 */
public final class BuildsCheck {
    private static BuildFalls.Fall fall;

    private BuildsCheck() {}

    /** Stands and saves both, and shows the player the worst one's box. */
    public static String mark(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        List<BlockState> all = BuiltInRegistries.BLOCK.stream().filter(b -> !(b instanceof EntityBlock) && !(b instanceof FallingBlock)).map(Block::defaultBlockState)
                .filter(s -> s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)).toList();
        BlockPos min = p.blockPosition().offset(200, 3, 0), max = min.offset(63, 63, 63);
        RandomSource random = RandomSource.create(5);
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) level.getChunk(x, z);
        for (BlockPos at : BlockPos.betweenClosed(min, max)) level.setBlock(at, all.get(random.nextInt(all.size())), Block.UPDATE_KNOWN_SHAPE);
        String said = save(p, "worst", min, max);
        BlockPos home = p.blockPosition().offset(200, 0, 100);
        Blueprint print = Blueprint.load("town/houses/bungalow_brick");
        print.place(level, home, Rotation.NONE);
        said += "; " + save(p, "home", home.offset(-1, -2, -1), home.offset(print.width(), print.height(), print.depth()));
        BuildMarking.toggle(p);
        BuildMarking.corner(p, min, false);
        BuildMarking.corner(p, max, true);
        return said;
    }

    private static String save(ServerPlayer p, String name, BlockPos min, BlockPos max) {
        Builds.Build b = new Builds.Build(name, p.level().dimension(), min, max);
        if (name.equals("home")) b.owners.put(p.getUUID(), p.getGameProfile().getName());
        Builds.get(p.getServer()).put(b);
        BuildKeeper.read(p.getServer(), p.serverLevel(), b, "check");
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), p.registryAccess());
        BuildModelPayload.STREAM_CODEC.encode(buf, new BuildModelPayload(0, 1, BuildKeeper.get(p.getServer(), name).look(p.registryAccess())));
        int bytes = buf.readableBytes();
        buf.release();
        return name + " is " + b.blocks() + " blocks and " + bytes / 1024 + " KB";
    }

    public static String space(ServerPlayer p) { BuildMarking.toggle(p); return BuildAdmin.space(p); }

    public static void drop(ServerPlayer p) {
        BlockPos at = p.blockPosition().offset(70, 0, 20);
        p.serverLevel().getChunk(at);
        fall = BuildFalls.dropAt(p, BuildKeeper.get(p.getServer(), "home"), Vec3.atBottomCenterOf(at.atY(p.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()))));
    }

    /** What is wrong with the wreck, or nothing. */
    public static String down() {
        if (fall == null || !BuildFalls.down(fall)) return "the build never came down";
        return fall.set.size() < fall.wreck.came() * .7 ? "only " + fall.set.size() + " of " + fall.wreck.came() + " blocks of the wreck were set down" : "";
    }

    public static int ticks() { return BuildFalls.READY + BuildFalls.FALL; }
}
