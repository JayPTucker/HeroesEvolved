package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/** Things a scene of the story puts out and takes away again: an item lying somewhere, and somewhere to sit. Never saved. */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Prop {
    private Prop() {}

    /** An item lying still: on every client an ordinary item display. */
    public static final class Thing extends Display.ItemDisplay {
        private Thing(Level level) { super(EntityType.ITEM_DISPLAY, level); }
        @Override public boolean shouldBeSaved() { return false; }
    }

    /** {@code stack} lying flat at {@code at}, {@code scale} its size as it lies on the ground, turned {@code yaw}. */
    public static @Nullable Thing lay(ServerLevel world, Vec3 at, ItemStack stack, float scale, float yaw) { return put(world, at, stack, scale, yaw, new Quaternionf().rotationX((float) Math.PI / 2)); }
    /** The same upright, as it hung on a wall whose face looks {@code yaw}: whoever put it there moves it ({@code setPos}), and its game eases between. */
    static @Nullable Thing hang(ServerLevel world, Vec3 at, ItemStack stack, float scale, float yaw) { return put(world, at, stack, scale, yaw, new Quaternionf()); }

    private static @Nullable Thing put(ServerLevel world, Vec3 at, ItemStack stack, float scale, float yaw, Quaternionf flat) {
        Thing t = new Thing(world);
        CompoundTag tag = new CompoundTag();
        tag.put("item", stack.save(world.registryAccess()));
        tag.putString("item_display", ItemDisplayContext.FIXED.getSerializedName());
        CompoundTag shape = new CompoundTag();
        shape.put("left_rotation", floats(flat.x, flat.y, flat.z, flat.w));
        shape.put("right_rotation", floats(0, 0, 0, 1));
        shape.put("translation", floats(0, 0, 0));
        shape.put("scale", floats(scale, scale, scale));
        tag.put("transformation", shape);
        tag.putInt("teleport_duration", 1);
        t.load(tag);
        t.moveTo(at.x, at.y, at.z, yaw, 0);
        return world.addFreshEntity(t) ? t : null;
    }
    private static ListTag floats(float... all) { ListTag l = new ListTag(); for (float f : all) l.add(FloatTag.valueOf(f)); return l; }

    /** A block lying about where one was dropped, turned any way: on every client an ordinary block display. */
    public static final class Lying extends Display.BlockDisplay {
        private Lying(Level level) { super(EntityType.BLOCK_DISPLAY, level); }
        @Override public boolean shouldBeSaved() { return false; }
    }
    /** {@code state} with its middle at {@code at}, turned by {@code turn}. */
    static @Nullable Lying drop(ServerLevel world, Vec3 at, net.minecraft.world.level.block.state.BlockState state, Quaternionf turn) {
        Lying t = new Lying(world);
        CompoundTag tag = new CompoundTag(), shape = new CompoundTag();
        tag.put("block_state", net.minecraft.nbt.NbtUtils.writeBlockState(state));
        var off = turn.transform(new org.joml.Vector3f(-.5F, -.5F, -.5F));
        shape.put("left_rotation", floats(turn.x, turn.y, turn.z, turn.w));
        shape.put("right_rotation", floats(0, 0, 0, 1));
        shape.put("translation", floats(off.x, off.y, off.z));
        shape.put("scale", floats(1, 1, 1));
        tag.put("transformation", shape);
        t.load(tag);
        t.moveTo(at.x, at.y, at.z, 0, 0);
        return world.addFreshEntity(t) ? t : null;
    }

    /** Somewhere to sit: nothing to see, and gone once nobody sits on it. */
    public static final class Seat extends Display.BlockDisplay {
        private Seat(Level level) { super(EntityType.BLOCK_DISPLAY, level); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override public void tick() {
            super.tick();
            if (!level().isClientSide && tickCount > 2 && getPassengers().isEmpty()) discard();
        }
        @Override protected boolean canAddPassenger(Entity rider) { return getPassengers().isEmpty(); }
        @Override public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity rider) { return position().add(getLookAngle().scale(.8)); }
    }

    /** How high the hips of a seated player are over their feet. */
    private static final double HIPS = Player.DEFAULT_VEHICLE_ATTACHMENT.y;

    /** Seats {@code who} on the stair or slab at {@code at}, looking {@code yaw}: false if somebody sits there already. */
    static boolean sit(ServerLevel world, Entity who, BlockPos at, float yaw) {
        // On the step, against its back. A player's body hangs from its hips on whatever carries it and an actor's from its
        // feet: without the difference he sat on the back of his own bench.
        Vec3 on = Vec3.atBottomCenterOf(at).add(Vec3.directionFromRotation(0, yaw).scale(.18)).add(0, .5 - HIPS + who.getVehicleAttachmentPoint(who).y, 0);
        if (taken(world, at)) return false;
        Seat seat = new Seat(world);
        seat.moveTo(on.x, on.y, on.z, yaw, 0);
        if (!world.addFreshEntity(seat)) return false;
        who.setYRot(yaw);
        who.setYHeadRot(yaw);
        if (who.startRiding(seat, true)) return true;
        seat.discard();
        return false;
    }
    static boolean taken(ServerLevel world, BlockPos at) {
        return !world.getEntitiesOfClass(Seat.class, new net.minecraft.world.phys.AABB(at).expandTowards(0, -.25, 0), s -> !s.getPassengers().isEmpty()).isEmpty();
    }

    /** Whoever leaves sitting down gets up first, or the seat would be saved with them. */
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        Player p = event.getEntity();
        if (p instanceof ServerPlayer && p.getVehicle() instanceof Seat) p.stopRiding();
    }
}
