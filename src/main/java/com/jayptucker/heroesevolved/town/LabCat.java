package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The lab's cat, which sits by the map table and stares at the floor, for as long as nobody knows what is under it
 * ({@link Downstairs}). It is there while somebody is near and is never saved.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LabCat extends Cat {
    /** It is there with a player this near, and gone with none within the second. */
    private static final double COMES = 40, GOES = 64;
    private static @Nullable LabCat cat;

    private LabCat(Level level) {
        super(EntityType.CAT, level);
        setNoAi(true);
        setInvulnerable(true);
        setSilent(true);
        setPersistenceRequired();
    }

    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean isPushable() { return false; }
    /** Nothing makes it look up: no fish, no lead. */
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.PASS; }
    @Override public boolean canBeLeashed() { return false; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 7) return;
        ServerLevel world = NewWorld.world(event.getServer());
        Downstairs.Rooms rooms = world == null ? null : FirstTown.sealed(world);
        if (cat != null && (cat.isRemoved() || rooms == null || cat.level() != world || world.getNearestPlayer(cat, GOES) == null)) { cat.discard(); cat = null; }
        if (cat != null || rooms == null) return;
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        if (dome == null) return;
        BlockPos seat = dome.cell(LabGeometry.CAT[0], LabGeometry.CAT[1], LabGeometry.CAT[2]), stared = dome.cell(LabGeometry.STARED_AT[0], LabGeometry.STARED_AT[1], LabGeometry.STARED_AT[2]);
        Vec3 at = Vec3.atBottomCenterOf(seat), to = Vec3.atBottomCenterOf(stared);
        if (world.getNearestPlayer(at.x, at.y, at.z, COMES, false) == null || !world.isLoaded(seat) || !world.getBlockState(seat).getCollisionShape(world, seat).isEmpty()) return;
        LabCat c = new LabCat(world);
        float yaw = (float) Math.toDegrees(Math.atan2(-(to.x - at.x), to.z - at.z));
        c.moveTo(at.x, at.y, at.z, yaw, 38);
        c.setYBodyRot(yaw);
        c.setYHeadRot(yaw);
        c.setOrderedToSit(true);
        c.setInSittingPose(true);
        if (world.addFreshEntity(c)) cat = c;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { cat = null; }
}
