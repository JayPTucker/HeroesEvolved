package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What the first town's preview needs to stage the new world's nights. */
public final class NightStage {
    private NightStage() {}
    private static int tries = -1;
    private static long asked;
    private static Vec3 ground;
    private static Mob lit;

    /** Puts {@code p} on open ground out of the town with trees about, looking for it from {@code from} outward: true once they stand there. */
    public static boolean out(ServerPlayer p, Vec3 from) {
        ServerLevel w = NewWorld.world(p.server);
        long now = p.server.getTickCount();
        if (tries >= 0 && now - asked < 60) return false;
        if (tries >= 1) {
            Vec3 at = NightGround.at(w, p.getX(), p.getZ(), p.getY());
            List<Vec3> side = at == null ? List.of() : NightGround.side(w, at, 4, NightHunt.NEAR, NightHunt.FAR, 110, to -> NightGround.clear(w, at.add(0, 1.6, 0), to.add(0, 2, 0)));
            double trees = side.stream().mapToDouble(to -> NightGround.trees(w, to)).sum();
            if (at != null && side.size() == 4 && (trees > 1.2 || tries > 18)) {
                ground = at;
                NewWorld.moving(p, () -> p.teleportTo(w, at.x, at.y, at.z, 0, 0));
                PreviewQuiet.report("NIGHTS ground at " + BlockPos.containing(at).toShortString() + " after " + tries + ", trees " + trees);
                tries = -1;
                return true;
            }
        }
        if (++tries > 40) { PreviewQuiet.report("NIGHTS FAIL no ground"); tries = -1; return true; }
        double a = tries * 2.4, d = 190 + tries * 22;
        int x = (int) (from.x + Math.cos(a) * d), z = (int) (from.z + Math.sin(a) * d);
        w.getChunk(x >> 4, z >> 4);
        double y = w.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        NewWorld.moving(p, () -> p.teleportTo(w, x + .5, y, z + .5, 0, 0));
        asked = now;
        return false;
    }
    public static Vec3 ground() { return ground; }
    public static void start(ServerPlayer p, int variant) { PreviewQuiet.report("NIGHTS " + NightsAdmin.start(p.server, p, variant)); }
    public static void stop(ServerPlayer p) { NightsAdmin.stop(p.server); }
    /** Where the {@code i}th of them comes out. */
    public static Vec3 door(int i) {
        if (!Nights.HUNTS.isEmpty()) doors = Nights.HUNTS.getFirst().doors;
        return doors.isEmpty() ? ground.add(20, 0, 0) : doors.get(i % doors.size());
    }
    private static List<Vec3> doors = List.of();
    public static EndbornEntity one(int i) { var all = Nights.HUNTS.isEmpty() ? List.<EndbornEntity>of() : Nights.HUNTS.getFirst().alive(); return all.isEmpty() ? null : all.get(i % all.size()); }
    public static Vec3 at(int i) { EndbornEntity e = one(i); return e == null ? ground : e.position(); }
    public static boolean here() { return Tomas.here(); }
    public static Vec3 tomas() { return Tomas.he() == null ? ground : Tomas.he().position(); }
    public static boolean spoken(ServerPlayer p) { return com.jayptucker.heroesevolved.story.dialogue.Dialogue.of(p) != null; }
    public static Vec3 watcher() { return Nights.WATCHERS.isEmpty() ? ground : Nights.WATCHERS.getFirst().it.position(); }

    /** A monster with {@code power} at {@code at}, standing still. */
    public static void lit(ServerPlayer p, Vec3 at, ResourceLocation power) {
        if (lit != null) { GiftedMobs.cleanse(lit); lit.discard(); }
        Vec3 to = NightGround.at(p.serverLevel(), at.x, at.z, at.y);
        lit = FallenLight.wake(p.serverLevel(), to == null ? at : to, List.of(p), power);
        PreviewQuiet.check("LIT", lit != null, "A monster with " + power);
        if (lit != null) { lit.setNoAi(true); lit.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, p.getEyePosition()); lit.setYBodyRot(lit.getYRot()); }
    }
    public static Vec3 lit() { return lit == null ? ground : lit.position(); }
    public static void unlit() { if (lit != null) lit.discard(); lit = null; }
    public static void piece(ServerPlayer p, Vec3 at) { p.serverLevel().addFreshEntity(FallenLight.piece(p.serverLevel(), at)); }
    /** {@code p} has {@code power}, run dry, and uses a piece. */
    public static void use(ServerPlayer p) {
        // (Whatever an earlier part of the preview woke in them: Redshift has nothing to fill.)
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES, com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty());
        com.jayptucker.heroesevolved.data.PowerOwnershipSavedData.get(p.server).release(NewPowers.SUNBORN);
        PlayerAbilityService.assignShared(p, NewPowers.SUNBORN);
        PlayerAbilityService.unlockAbility(p, NewPowers.SUNBORN);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.FALLEN_LIGHT.get()));
    }
    public static void used(ServerPlayer p) {
        // (Emptied only now: a power that has just woken fills itself first.)
        var r = FallenLightItem.reserve(p);
        if (r != null) r.pool(p).amount = 0;
        p.getMainHandItem().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
        PreviewQuiet.check("PIECE", r != null && r.pool(p).amount >= r.capacity(p) - 1e-6 && p.getMainHandItem().isEmpty(),
                "It fills them to the brim: " + (r == null ? "no power awake, " + NewPowers.wields(p, NewPowers.SUNBORN) : r.pool(p).amount + " of " + r.capacity(p)) + ", holding " + p.getMainHandItem());
    }
}
