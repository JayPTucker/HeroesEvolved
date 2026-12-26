package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.turning.Theresa;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Guynorman in Peter's barn, from the end of the last night on: asleep against the hay with every blanket in town on him, the arm along the straw, and what was in
 * him in a jam jar by his head. Theresa sits with him ({@code turning/Theresa}). He is there while anybody is near, is never hurt, and is never saved; what lies
 * about him is put down once, and never over anything of a player's.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Bedside {
    /** What lies about him has been put down ({@link RebornData#flag}). */
    static final String LAID = "bedside";
    private static final double NEAR = 48, FAR = 72;
    private static @Nullable GuyEntity him;

    private Bedside() {}

    public static @Nullable GuyEntity him() { return him != null && !him.isRemoved() ? him : null; }

    /** Peter's barn, from when he is in it; or null, before that and in a world without one. */
    public static @Nullable Site site(ServerLevel world) {
        MinecraftServer server = world.getServer();
        return Reborn.on(server) && Reborn.from(server, Beat.WORN) && FirstTown.barnUp(world) ? Mending.barn(world) : null;
    }
    /** The barn if somebody is near enough to it for there to be anybody in it, {@code there} saying whether there is already. */
    public static @Nullable Site near(ServerLevel world, boolean there) {
        Site barn = site(world);
        if (barn == null) return null;
        BlockPos middle = barn.cell(6, 1, 11);
        double far = there ? FAR : NEAR;
        return world.isPositionEntityTicking(middle) && VillageTickets.there(world, barn.cell(0, 1, 0), barn.cell(14, 1, 21)) && world.players().stream().anyMatch(p -> p.blockPosition().closerThan(middle, far)) ? barn : null;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 13) return;
        ServerLevel world = NewWorld.world(event.getServer());
        if (world == null) return;
        Site barn = near(world, him() != null);
        if (barn == null) { leave(); return; }
        if (!RebornData.get(world.getServer()).flag(LAID)) { lay(world, barn); RebornData.get(world.getServer()).flag(LAID, true); }
        Vec3 at = MendGeometry.at(barn, MendGeometry.HIS);
        float yaw = yaw(barn);
        GuyEntity g = him();
        if (g == null) {
            g = new GuyEntity(ModEntities.GUYNORMAN.get(), world);
            g.setInvulnerable(true);
            g.setNoGravity(true);
            g.setNoAi(true);
            g.noPhysics = true;
            g.moveTo(at.x, at.y, at.z, yaw, 0);
            g.face(yaw);
            g.act(GuyAct.SLEEPS, 0, null);
            if (!world.addFreshEntity(g)) return;
            him = g;
        }
        if (g.position().distanceToSqr(at) > .01) { g.setDeltaMovement(Vec3.ZERO); g.teleportTo(at.x, at.y, at.z); g.face(yaw); }
        // Straw, and somebody very big breathing under it.
        if (!Mending.playing() && world.getServer().getTickCount() % 100 == 13)
            world.playSound(null, at.x, at.y + 1.6, at.z, SoundEvents.HORSE_BREATHE, SoundSource.NEUTRAL, .35F, .5F);
    }
    /** Which way his face is: to the barn's door. */
    static float yaw(Site barn) {
        Vec3 from = MendGeometry.at(barn, MendGeometry.HIS), to = MendGeometry.at(barn, MendGeometry.HIS.add(0, 0, -1));
        return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z));
    }
    private static void leave() { if (him != null) { him.discard(); him = null; } }

    /** Theresa, on her stool by him, while anybody is near; {@code her} is whoever of her there is now. */
    public static @Nullable StoryActorEntity hers(ServerLevel world, @Nullable StoryActorEntity her) {
        Site barn = near(world, her != null);
        if (barn == null) { if (her != null) { her.stopRiding(); her.discard(); } return null; }
        Vec3 at = MendGeometry.at(barn, MendGeometry.BESIDE), to = MendGeometry.at(barn, MendGeometry.HIS);
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - at.x), to.z - at.z));
        if (her == null) {
            her = StoryActorEntity.spawn(world, Role.THERESA, at, yaw, Theresa.TAG);
            if (her == null) return null;
            BlockPos stool = MendGeometry.STOOL;
            Prop.sit(world, her, barn.cell(stool.getX(), stool.getY(), stool.getZ()), yaw);
            her.pose(Pose.AT_TABLE);
        }
        return her;
    }

    /** All of it, and where. */
    public static Map<BlockPos, BlockState> things(Site barn) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (BlockPos p : MendGeometry.HAY) out.put(barn.cell(p.getX(), p.getY(), p.getZ()), Blocks.HAY_BLOCK.defaultBlockState());
        BlockPos stool = MendGeometry.STOOL, chair = MendGeometry.CHAIR, crate = MendGeometry.CRATE;
        out.put(barn.cell(stool.getX(), stool.getY(), stool.getZ()), Blocks.SPRUCE_SLAB.defaultBlockState());
        out.put(barn.cell(chair.getX(), chair.getY(), chair.getZ()), Blocks.BIRCH_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH).rotate(barn.turn()));
        out.put(barn.cell(crate.getX(), crate.getY(), crate.getZ()), Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
        return out;
    }
    /** The hay he lies on, a stool for whoever sits with him, a chair for somebody who isn't there, and a crate by his head: wherever there is nothing yet. */
    static void lay(ServerLevel world, Site barn) { things(barn).forEach((at, state) -> { if (world.getBlockState(at).isAir()) world.setBlock(at, state, Block.UPDATE_ALL); }); }
    /** He was never here: for whoever goes back to before it. (What somebody has put something into stays.) */
    static void undo(ServerLevel world) {
        leave();
        if (!RebornData.get(world.getServer()).flag(LAID)) return;
        Site barn = Mending.barn(world);
        if (barn == null || !VillageTickets.there(world, barn.cell(0, 1, 0), barn.cell(14, 1, 21))) return;
        things(barn).forEach((at, state) -> {
            if (!world.getBlockState(at).is(state.getBlock())) return;
            if (world.getBlockEntity(at) instanceof net.minecraft.world.Container c && !c.isEmpty()) return;
            world.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        RebornData.get(world.getServer()).flag(LAID, false);
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { him = null; }

}
