package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** An old world for the admin menu's photographs ({@code uitest/AdminPreview}, "import"): this one saved, with a marked tower and a home with a bed in it, and copied beside itself. */
public final class ImportPreviewLink {
    public static final String WORLD = "Our Old World";

    private ImportPreviewLink() {}

    public static void make(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        var server = p.getServer();
        int ground = p.blockPosition().getY();
        BlockPos shop = new BlockPos(1540, ground, 20), home = new BlockPos(1590, ground, 20);
        Blueprint a = Blueprint.load("town/houses/porch_house_blue"), b = Blueprint.load("town/houses/bungalow_brick");
        a.place(level, shop, Rotation.NONE);
        b.place(level, home, Rotation.NONE);
        for (BlockPos q : BlockPos.betweenClosed(home, home.offset(b.width(), b.height(), b.depth()))) if (!level.getBlockState(q).isAir()) PlayerBuilt.mark(level, q.immutable());
        BlockPos bed = null;
        for (BlockPos q : BlockPos.betweenClosed(home.offset(2, 1, 2), home.offset(b.width() - 2, 2, b.depth() - 2)))
            if (level.getBlockState(q).isAir() && level.getBlockState(q.north()).isAir() && !level.getBlockState(q.below()).isAir()) { bed = q.immutable(); break; }
        var red = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        level.setBlock(bed, red.setValue(BedBlock.PART, BedPart.FOOT), 18);
        level.setBlock(bed.north(), red.setValue(BedBlock.PART, BedPart.HEAD), 18);
        p.setRespawnPosition(level.dimension(), bed.north(), 0, true, false);
        Builds.Build marked = new Builds.Build("blue_house", level.dimension(), shop.offset(-2, -3, -2), shop.offset(a.width() + 1, a.height(), a.depth() + 1));
        marked.owners.put(p.getUUID(), p.getGameProfile().getName());
        Builds.get(server).put(marked);
        server.saveEverything(true, true, true);
        Path here = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize(), there = here.resolveSibling(WORLD);
        try (var all = Files.walk(here)) {
            for (Path f : all.filter(Files::isRegularFile).toList()) {
                Path to = there.resolve(here.relativize(f).toString());
                if (f.endsWith("session.lock")) continue;
                Files.createDirectories(to.getParent());
                Files.copy(f, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) { throw new IllegalStateException(e); }
        for (Builds.Build one : List.copyOf(Builds.get(server).all())) BuildAdmin.remove(server, one.name);
        BuildImport.forget();
    }

    public static boolean looked() { return WORLD.equals(BuildImport.looked()) && !BuildImport.busy(); }
    public static int found() { return BuildImport.found().size(); }
    public static int brought(ServerPlayer p) { return BuildImport.busy() ? -1 : (int) Builds.get(p.getServer()).all().stream().filter(Builds.Build::imported).count(); }
}
