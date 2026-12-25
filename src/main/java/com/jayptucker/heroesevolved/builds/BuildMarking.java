package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.BuildBoxPayload;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * An admin marking a build's two corners (docs/falling-builds.md): while it is on, an empty hand's left click on a block
 * sets the first and its right click the second, and only they see the box. Everything between the two is the build.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildMarking {
    static final class Marks { boolean on; @Nullable ResourceKey<Level> in; @Nullable BlockPos a, b; }

    private static final Map<UUID, Marks> MARKS = new HashMap<>();

    private BuildMarking() {}

    static @Nullable Marks marks(ServerPlayer p) { return MARKS.get(p.getUUID()); }

    /** Turns marking on or off for {@code p}, whose corners stay. */
    public static String toggle(ServerPlayer p) {
        Marks m = MARKS.computeIfAbsent(p.getUUID(), id -> new Marks());
        m.on = !m.on;
        show(p, m);
        return m.on ? "Marking is on: with an empty hand, left click a block for the first corner and right click one for the second, however far apart they are"
                + " (take in some of the ground under it). Then: /heroesevolved builds save <name> <player>, or everyone. Run mark again when you're done."
                : "Marking is off.";
    }

    /** Sets a corner ({@code second} or the first) and says what the box holds now. */
    static String corner(ServerPlayer p, BlockPos at, boolean second) {
        Marks m = MARKS.computeIfAbsent(p.getUUID(), id -> new Marks());
        if (!p.level().dimension().equals(m.in)) { m.in = p.level().dimension(); m.a = m.b = null; }
        if (second) m.b = at.immutable(); else m.a = at.immutable();
        show(p, m);
        String said = (second ? "Second" : "First") + " corner: " + at.toShortString() + ".";
        String wrong = wrong(m);
        if (wrong != null) return said + (m.a == null || m.b == null ? "" : " " + wrong);
        BlockPos min = min(m), max = max(m);
        said += " " + size(min, max);
        // (Counting a great one would stop the server for a moment at every click: saving it says how much of it would come.)
        if (!small(min, max) || !loaded(p.serverLevel(), min, max)) return said + ".";
        return said + ": " + Salvage.count(BuildCopy.take(p.serverLevel(), min, max), NewWorldGen.rules()).words();
    }

    static BlockPos min(Marks m) { return BlockPos.min(m.a, m.b); }
    static BlockPos max(Marks m) { return BlockPos.max(m.a, m.b); }
    static String size(BlockPos min, BlockPos max) { return (max.getX() - min.getX() + 1) + " by " + (max.getZ() - min.getZ() + 1) + ", " + (max.getY() - min.getY() + 1) + " tall"; }

    /** Why {@code m} isn't a box that can be saved, or null if it is one. */
    static @Nullable String wrong(@Nullable Marks m) {
        if (m == null || m.a == null || m.b == null) return "Mark both corners first (/heroesevolved builds mark, or pos1 and pos2).";
        return fits(min(m), max(m)) ? null : "That box is " + size(min(m), max(m)) + ": more than two thousand million blocks can't be counted, let alone copied. Mark a smaller one.";
    }

    /** Whether so big a box can be copied at all. Only something like all of a world can't. */
    public static boolean fits(BlockPos min, BlockPos max) { return Cells.fits((long) max.getX() - min.getX() + 1, (long) max.getY() - min.getY() + 1, (long) max.getZ() - min.getZ() + 1); }

    /** Whether it is small enough to be read all at once. */
    static boolean small(BlockPos min, BlockPos max) { BlockPos size = max.subtract(min); return Math.max(size.getX(), Math.max(size.getY(), size.getZ())) < BuildCopy.GREAT; }

    private static boolean loaded(ServerLevel level, BlockPos min, BlockPos max) {
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) if (!level.hasChunk(x, z)) return false;
        return true;
    }

    private static void show(ServerPlayer p, Marks m) {
        boolean here = p.level().dimension().equals(m.in);
        PacketDistributor.sendToPlayer(p, new BuildBoxPayload(m.on, here ? m.a : null, here ? m.b : null));
    }

    /** Shows {@code p} the box of a saved build (as their own corners, so it can be saved again a little bigger). */
    static void show(ServerPlayer p, Builds.Build b) {
        Marks m = MARKS.computeIfAbsent(p.getUUID(), id -> new Marks());
        m.in = b.dimension; m.a = b.min; m.b = b.max;
        show(p, m);
    }

    private static boolean marking(ServerPlayer p) {
        Marks m = MARKS.get(p.getUUID());
        return m != null && m.on && p.getMainHandItem().isEmpty() && p.hasPermissions(2);
    }

    static void say(ServerPlayer p, String line) { p.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY)); }

    @SubscribeEvent
    public static void left(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !marking(p)) return;
        event.setCanceled(true);
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START) say(p, corner(p, event.getPos(), false));
    }

    @SubscribeEvent
    public static void right(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !marking(p)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND) say(p, corner(p, event.getPos(), true));
    }

    @SubscribeEvent public static void moved(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && MARKS.get(p.getUUID()) instanceof Marks m) show(p, m);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { MARKS.remove(event.getEntity().getUUID()); }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) { MARKS.clear(); }
}
