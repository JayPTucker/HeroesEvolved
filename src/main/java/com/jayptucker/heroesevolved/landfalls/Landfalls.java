package com.jayptucker.heroesevolved.landfalls;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Noonday;
import com.jayptucker.heroesevolved.reborn.OldPeter;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.mojang.authlib.properties.Property;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Everybody's landing, as the Navigator has it (docs/relics-and-dungeons.md, "The chart room"): the wall in the last cabin of the
 * Halcyon Drift's Crew Deck ({@link ChartBlock}) and the book on the stand beside it ({@link LandfallBook}). Both are worked out from
 * who has landed, and again whenever that changes, so somebody who falls next month is on them.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Landfalls {
    /** Where the wall's middle is and where the book lies, in the ship's drawing ({@code tools/draft-freighter.py}). */
    public static final String WALL = "landfalls:chart", STAND = "landfalls:book";
    private static final int LOOKS_EVERY = 100;
    /** How long of a tick may go on asking the generator what the country is, in nanoseconds. */
    private static final long ASKING = 2_000_000;

    private Landfalls() {}

    /** Somebody who has landed: their number is their place in this list, from 1. */
    public record Lander(UUID id, String name, BlockPos at) {}

    /** Everyone who has struck the new world, in the order they fell. */
    public static List<Lander> landed(MinecraftServer server) {
        List<Lander> out = new ArrayList<>();
        NewWorldData.get(server).crossed().forEach((id, c) -> { if (c.landed()) out.add(new Lander(id, c.name(), c.landing())); });
        return out;
    }

    /** The new power awake in {@code id}, as last seen; null while nothing has woken. */
    static @Nullable ResourceLocation power(MinecraftServer server, UUID id) {
        LandfallData.Seen seen = LandfallData.get(server).seen.get(id);
        if (seen != null) return seen.power();
        // Never here since the chart was first drawn: whose it is on the list of owners.
        PowerOwnershipSavedData owners = PowerOwnershipSavedData.get(server);
        for (ResourceLocation power : NewPowers.all()) if (owners.owner(power).filter(id::equals).isPresent()) return power;
        return null;
    }

    /** What is written across {@code id}'s photograph. */
    private static Chart.Note note(MinecraftServer server, UUID id, boolean both) {
        if (id.equals(NewWorldData.get(server).bearer())) return Chart.Note.STEEL;
        ResourceLocation power = power(server, id);
        if (both && (NewPowers.AURORA.equals(power) || NewPowers.SUNBORN.equals(power))) return Chart.Note.APART;
        return power == null ? Chart.Note.WHAT : Chart.Note.NONE;
    }
    /** Whether both of the two who must not stand together have landed. */
    static boolean both(MinecraftServer server, List<Lander> landed) {
        boolean aurora = false, sunborn = false;
        for (Lander l : landed) if (!l.id.equals(NewWorldData.get(server).bearer())) {
            ResourceLocation power = power(server, l.id);
            aurora |= NewPowers.AURORA.equals(power);
            sunborn |= NewPowers.SUNBORN.equals(power);
        }
        return aurora && sunborn;
    }

    // ------------------------------------------------------------------ the places on the sheet

    static @Nullable BlockPos town(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        if (world == null) return null;
        BlockPos dome = Reborn.place(world, Beat.Spot.LAB);
        return dome != null ? dome : FirstTown.bell(world);
    }
    static @Nullable BlockPos ship(MinecraftServer server) {
        GlobalPos at = Dungeons.freighter(server);
        return at == null ? null : at.pos();
    }
    static @Nullable BlockPos noon(MinecraftServer server) {
        var site = Reborn.on(server) ? Noonday.site(server) : null;
        return site == null ? null : site.origin();
    }
    /** Where Peter came down, forty-one years before anybody else. */
    static @Nullable BlockPos field(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        Barn.Spot barn = OldPeter.here(server) && Reborn.on(server) ? FirstTown.barn(world) : null;
        return barn == null ? null : barn.lookBack();
    }

    /** The chart as it stands now. Its country is left blank until {@link #survey} has asked for all of it. */
    public static Chart chart(MinecraftServer server) {
        List<Lander> landed = landed(server);
        BlockPos town = town(server), ship = ship(server), noon = noon(server), field = field(server);
        List<BlockPos> places = new ArrayList<>();
        for (Lander l : landed) places.add(l.at);
        // Not Noonday, which may be a long way off: everybody comes down close round the town, and on a sheet as wide as that they were one knot of pins.
        for (BlockPos at : new BlockPos[]{town, ship, field}) if (at != null) places.add(at);
        int[] frame = ChartLayout.frame(places);
        LandfallData data = LandfallData.get(server);
        if (data.midX != frame[0] || data.midZ != frame[1] || data.scale != frame[2]) {
            data.midX = frame[0]; data.midZ = frame[1]; data.scale = frame[2];
            data.asked = 0;
            data.land = new byte[0];
            data.asking = new byte[ChartLayout.COLS * ChartLayout.ROWS];
            data.setDirty();
        }
        boolean both = both(server, landed);
        List<Chart.Fallen> fallen = new ArrayList<>();
        // One question is enough: it is stuck on whoever came last of those nothing has woken in.
        int asleep = -1;
        for (int i = 0; i < Math.min(Chart.MOST, landed.size()); i++) if (note(server, landed.get(i).id, both) == Chart.Note.WHAT) asleep = i;
        for (int i = 0; i < Math.min(Chart.MOST, landed.size()); i++) {
            Lander l = landed.get(i);
            Chart.Note note = note(server, l.id, both);
            LandfallData.Seen seen = data.seen.get(l.id);
            fallen.add(new Chart.Fallen(l.id, i + 1, l.name, seen == null ? "" : seen.skin(), l.at.getX(), l.at.getZ(), note == Chart.Note.WHAT && i != asleep ? Chart.Note.NONE : note));
        }
        return new Chart(frame[0], frame[1], frame[2], data.land, fallen, town, ship, noon, field, Reborn.on(server));
    }

    /** Asks for a little more of the country the chart shows; returns whether all of it is known. Only while somebody is near a board. */
    static boolean survey(MinecraftServer server) {
        LandfallData data = LandfallData.get(server);
        ServerLevel world = NewWorld.world(server);
        if (data.land.length > 0 || world == null || data.scale == 0) return true;
        if (data.asking.length == 0) { data.asking = new byte[ChartLayout.COLS * ChartLayout.ROWS]; data.asked = 0; }
        long until = System.nanoTime() + ASKING;
        int square = ChartLayout.W / ChartLayout.COLS * data.scale, x0 = data.midX - ChartLayout.COLS * square / 2 + square / 2, z0 = data.midZ - ChartLayout.ROWS * square / 2 + square / 2;
        while (data.asked < data.asking.length && System.nanoTime() < until) {
            data.asking[data.asked] = (byte) LandSurvey.at(world, x0 + data.asked % ChartLayout.COLS * square, z0 + data.asked / ChartLayout.COLS * square).ordinal();
            data.asked++;
        }
        if (data.asked < data.asking.length) return false;
        data.land = LandSurvey.drawn(data.asking);
        data.asking = new byte[0];
        data.setDirty();
        return true;
    }

    // ------------------------------------------------------------------ keeping it

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % LOOKS_EVERY != 0) return;
        Map<UUID, NewWorldData.Crossed> crossed = NewWorldData.get(server).crossed();
        if (!crossed.isEmpty()) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (crossed.containsKey(p.getUUID())) look(server, p);
    }
    /** How {@code p} looks and what they can do now. */
    static void look(MinecraftServer server, ServerPlayer p) {
        String skin = "";
        for (Property textures : p.getGameProfile().getProperties().get("textures")) { skin = textures.value(); break; }
        var abilities = p.getData(ModDataAttachments.PLAYER_ABILITIES);
        ResourceLocation awake = null;
        for (ResourceLocation power : NewPowers.all()) if (abilities.hasAbility(power)) { awake = power; break; }
        LandfallData.get(server).saw(p.getUUID(), skin, awake);
    }

    /** The ship has just been built, or built again: her wall and her book are as they should be before anybody comes in. */
    public static void furnish(Run run) {
        for (BlockPos at : run.marked(WALL)) if (run.level.getBlockEntity(at) instanceof ChartBlockEntity board) board.refresh(run.level);
        for (BlockPos stand : run.marked(STAND)) lay(run.level, stand);
    }
    /** The board at {@code at} is being looked after ({@link ChartBlockEntity}): the book beside it, and whoever has just walked in. */
    static void attend(ServerLevel level, BlockPos at) {
        Run run = Dungeons.at(level, Vec3.atCenterOf(at));
        if (run != null && run.plan.name().equals(Freighter.NAME)) for (BlockPos stand : run.marked(STAND)) lay(level, stand);
        LandfallData data = LandfallData.get(level.getServer());
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.distanceToSqr(Vec3.atCenterOf(at)) > 8 * 8 || data.told.contains(p.getUUID()) || !clear(level, p, at)) continue;
            data.told.add(p.getUUID());
            data.setDirty();
            boolean known = NewWorldData.get(level.getServer()).crossed(p.getUUID()) instanceof NewWorldData.Crossed c && c.landed();
            p.sendSystemMessage(Component.translatable(known ? "landfalls.heroesevolved.seen" : "landfalls.heroesevolved.seen.stranger").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }
    private static boolean clear(ServerLevel level, ServerPlayer p, BlockPos at) {
        BlockPos front = at.relative(level.getBlockState(at).getOptionalValue(ChartBlock.FACING).orElse(net.minecraft.core.Direction.SOUTH));
        return level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), Vec3.atCenterOf(front), net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** Lays the book on the stand at {@code at}: a fresh one if somebody has taken it, and a new one once somebody else has landed. */
    static void lay(ServerLevel level, BlockPos at) {
        if (!(level.getBlockEntity(at) instanceof LecternBlockEntity stand)) return;
        ItemStack book = LandfallBook.book(level.getServer());
        if (ItemStack.isSameItemSameComponents(stand.getBook(), book)) return;
        stand.setBook(book);
        stand.setChanged();
        level.sendBlockUpdated(at, level.getBlockState(at), level.getBlockState(at), 3);
    }

    // ------------------------------------------------------------------ for admins

    public static String status(MinecraftServer server) {
        List<Lander> landed = landed(server);
        if (landed.isEmpty()) return "Nobody has landed in the new world yet, so the Navigator's wall is empty.";
        StringBuilder out = new StringBuilder("On the Navigator's wall: ");
        for (int i = 0; i < landed.size(); i++) {
            Lander l = landed.get(i);
            ResourceLocation power = power(server, l.id);
            out.append(i == 0 ? "" : "; ").append(i + 1).append(". ").append(l.name).append(" at ").append(l.at.getX()).append(", ").append(l.at.getZ())
                    .append(l.id.equals(NewWorldData.get(server).bearer()) ? " (carries the shards)" : power == null ? " (nothing awake yet)" : " (" + power.getPath() + ")");
        }
        LandfallData data = LandfallData.get(server);
        return out.append(". ").append(data.told.size()).append(" of them have found it").append(data.land.length > 0 ? "." : "; its country is asked for once somebody is near it.").toString();
    }
    public static String give(ServerPlayer p) {
        ItemStack book = LandfallBook.book(p.getServer());
        if (!p.getInventory().add(book)) p.drop(book, false);
        return p.getGameProfile().getName() + " has the book of landfalls.";
    }
}
