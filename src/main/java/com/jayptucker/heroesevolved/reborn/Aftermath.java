package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.LabGeometry;
import com.jayptucker.heroesevolved.town.Observatory;
import com.jayptucker.heroesevolved.town.TownAhead;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the town is like once the door has shut (docs/volume-two-chapter-one.md, "And there it stops"), until Chapter Two: Guynorman
 * has gone out to look for her. His dome is dark, there is a note on his door, and his radio only hisses. Reading the note is
 * the end of the chapter; Peter is the one they tell ({@link OldPeter}). Asked every second and put right, so the console can go
 * back past it and find him in.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Aftermath {
    /** Where on the lab's drawing the note hangs: beside his front door, at the height of a face. */
    static final int[] NOTE = {11, 2, 0};
    /** The flags of {@link RebornData}: the note is up, the lamps are out, and Peter has been told. */
    static final String NOTED = "after:note", DARK = "after:dark", TOLD = "after:peter";
    /** From this near, and not through a wall, it can be read; and whoever is this near to them reads it too. */
    private static final double READS = 4.5, TOGETHER = 24;
    /** The dome's part of the lab's drawing ends here: the house behind it was left with its lamps on, in a hurry. */
    private static final int DOME_END = 18;

    private static @Nullable Map<BlockPos, BlockState> lamps;
    /** The last morning each player's radio hissed. */
    private static final Map<UUID, Long> HISSED = new HashMap<>();

    private Aftermath() {}

    /** Peter knows now, and on what day he was told: Chapter Two waits for the morning after it ({@link Smoke}). True if that is news. */
    static boolean told(MinecraftServer server) {
        RebornData data = RebornData.get(server);
        if (!data.flag(TOLD, true)) return false;
        data.toldOn = Days.today(server.overworld());
        data.setDirty();
        return true;
    }

    /** Whether he is out looking for her: nobody is under the white dome, and there is a note on his door. */
    public static boolean away(MinecraftServer server) { return Reborn.from(server, Beat.AFTER) && Reborn.beat(server).before(Beat.HOME); }
    /** Whether nobody can find him in: he is out, or has bolted his door on everybody ({@link Hammering}) and then isn't there any more. */
    public static boolean gone(MinecraftServer server) { return away(server) || Reborn.from(server, Beat.QUIET); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 13) return;
        ServerLevel world = NewWorld.world(server);
        Observatory.Dome dome = world == null ? null : Observatory.in(FirstTown.plan(world));
        if (dome == null) return;
        boolean away = away(server), dark = gone(server) || Supper.dark();
        if (!dark && !RebornData.get(server).flag(NOTED) && !RebornData.get(server).flag(DARK)) return;
        BlockPos note = cell(dome, NOTE);
        if (VillageTickets.there(world, dome.cell(0, 0, 0), dome.cell(20, 0, 32))) {
            note(world, dome, away);
            dark(world, dome, dark);
        }
        if (!away) return;
        if (Reborn.at(server, Beat.AFTER) && world.hasChunkAt(note)) for (ServerPlayer p : world.players()) if (reads(world, p, note)) { read(server, world, note); break; }
        hiss(server, world);
    }
    /** His lamps go out this very tick, while somebody is looking ({@link Supper}). */
    static void now(ServerLevel world) {
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        if (dome != null && VillageTickets.there(world, dome.cell(0, 0, 0), dome.cell(20, 0, 32))) dark(world, dome, true);
    }
    private static BlockPos cell(Observatory.Dome dome, int[] at) { return dome.cell(at[0], at[1], at[2]); }

    // ------------------------------------------------------------------
    // The note
    // ------------------------------------------------------------------

    private static void note(ServerLevel world, Observatory.Dome dome, boolean away) {
        BlockPos at = cell(dome, NOTE);
        boolean up = world.getBlockState(at).getBlock() instanceof WallSignBlock;
        RebornData data = RebornData.get(world.getServer());
        if (!away) {
            if (up && data.flag(NOTED)) world.removeBlock(at, false);
            data.flag(NOTED, false);
            return;
        }
        if (!up && world.getBlockState(at).canBeReplaced())
            world.setBlock(at, Blocks.BIRCH_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, dome.turn().rotate(Direction.NORTH)), 3);
        data.flag(NOTED, true);
        if (!(world.getBlockEntity(at) instanceof SignBlockEntity sign)) return;
        SignText text = new SignText().setColor(net.minecraft.world.item.DyeColor.BLACK).setHasGlowingText(true);
        for (int i = 0; i < 4; i++) text = text.setMessage(i, Component.translatable("reborn.heroesevolved.gone." + i));
        if (!text.getMessage(0, false).equals(sign.getFrontText().getMessage(0, false))) { sign.setText(text, true); sign.setWaxed(true); }
    }

    /** Whether {@code p} is standing at the door, on the note's side of it, and has turned to it. */
    private static boolean reads(ServerLevel world, ServerPlayer p, BlockPos note) {
        Vec3 at = Vec3.atCenterOf(note), eye = p.getEyePosition(), to = at.subtract(eye);
        return p.isAlive() && !p.isSpectator() && to.lengthSqr() < READS * READS && p.getLookAngle().dot(to.normalize()) > .6 && p.level() == world
                && world.clip(new net.minecraft.world.level.ClipContext(eye, at, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType()
                == net.minecraft.world.phys.HitResult.Type.MISS;
    }
    /** Where the note hangs, or will, or null with no lab. */
    static @Nullable BlockPos note(ServerLevel world) {
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        return dome == null ? null : cell(dome, NOTE);
    }
    /** So many blocks straight out from it, on the ground. */
    static @Nullable BlockPos before(ServerLevel world, int blocks) {
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        return dome == null ? null : dome.cell(NOTE[0], 1, NOTE[2] - blocks);
    }
    /** Read out to everyone who came with them, and the chapter is over. */
    static void read(MinecraftServer server, ServerLevel world, BlockPos note) {
        for (ServerPlayer p : world.players()) if (p.blockPosition().closerThan(note, TOGETHER)) {
            p.sendSystemMessage(Component.translatable("reborn.heroesevolved.gone.read").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            Radios.crackle(p);
            // (Peter has it, where there is a Peter.)
            if (!OldPeter.here(server) && !Notebook.has(p)) {
                p.sendSystemMessage(Component.translatable("reborn.heroesevolved.gone.notebook").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                Notebook.give(p);
            }
        }
        Reborn.go(server, Beat.DONE);
    }

    // ------------------------------------------------------------------
    // The dark dome
    // ------------------------------------------------------------------

    /** Every light in the dome, by its place in the lab's drawing. (The candles of the house too: nobody goes out and leaves a candle.) */
    static Map<BlockPos, BlockState> lamps() {
        if (lamps == null) {
            lamps = new HashMap<>();
            for (Blueprint.Cell c : Blueprint.load("town/" + TownPlan.LAB.id()).cells())
                if (c.state() != null && !out(c.state()).equals(c.state()) && (c.offset().getZ() <= DOME_END || !(c.state().getBlock() instanceof LanternBlock))) lamps.put(c.offset(), c.state());
        }
        return lamps;
    }
    /** {@code lamp} gone out. Where a lantern hung there is just light enough that nothing comes to live there. */
    public static BlockState out(BlockState lamp) {
        return lamp.getBlock() instanceof LanternBlock ? Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 3) : NoonTower.dim(lamp);
    }
    private static void dark(ServerLevel world, Observatory.Dome dome, boolean now) {
        RebornData data = RebornData.get(world.getServer());
        boolean was = data.flag(DARK);
        // (While he is out it is looked at again and again: a lab still going up when he left would keep the lamps it got after.)
        if (was == now && !now) return;
        data.flag(DARK, now);
        lamps().forEach((cell, lamp) -> {
            BlockPos at = dome.cell(cell.getX(), cell.getY(), cell.getZ());
            BlockState lit = lamp.rotate(dome.turn()), dead = out(lamp).rotate(dome.turn());
            if (world.getBlockState(at).equals(now ? lit : dead)) world.setBlock(at, now ? dead : lit, Block.UPDATE_ALL);
        });
        if (was != now) TownAhead.tellAll(world.getServer());
    }
    /** Whether the lamp on the dome is out, for whoever sees it from far off. */
    public static boolean dark(MinecraftServer server) { return RebornData.get(server).flag(DARK); }
    static BlockPos lamp(Observatory.Dome dome) { return cell(dome, LabGeometry.LAMP); }

    // ------------------------------------------------------------------
    // The radio
    // ------------------------------------------------------------------

    /** Each morning whoever still carries one hears it hiss, and the first time is told what that is. */
    private static void hiss(MinecraftServer server, ServerLevel world) {
        long hour = server.overworld().getDayTime() % 24_000, day = Math.floorDiv(Days.clock(server.overworld()), Days.DAY);
        if (hour < RadioCalls.UP || hour >= RadioCalls.LATE) return;
        List<ServerPlayer> all = new ArrayList<>(RadioCalls.listening(server));
        all.removeIf(p -> p.level() != world || HISSED.getOrDefault(p.getUUID(), -1L) == day);
        for (ServerPlayer p : all) {
            HISSED.put(p.getUUID(), day);
            Radios.crackle(p);
            if (RebornData.get(server).flag("after:hiss:" + p.getUUID(), true))
                p.sendSystemMessage(Component.translatable("reborn.heroesevolved.gone.radio").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { HISSED.clear(); }
}
