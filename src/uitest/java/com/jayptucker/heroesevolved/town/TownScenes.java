package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Rebuild;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The people of a real town, set up for {@code uitest/TownPreview}'s photographs. */
public final class TownScenes {
    public static final String BUY = TownTalk.BUY;
    private static PoliceOfficerEntity officer;
    private static Villager keeper;

    private TownScenes() {}

    private static VillageMemory.Village town(ServerLevel level, TownPlan plan) {
        return VillageMemory.of(level, Villages.bell(level, plan.bell().atY(plan.lots().getFirst().ground() + 2)));
    }

    public static void staff(ServerPlayer p, TownPlan plan) {
        ServerLevel level = p.serverLevel();
        VillageMemory.Village v = town(level, plan);
        System.out.println("TOWN " + Shops.fill(level, v.bell()));
    }

    private static BlockPos post(ServerLevel level, TownPlan plan, String shop) {
        var posts = Shops.posts(level, town(level, plan), "keeper:");
        return posts.stream().filter(x -> x.marker().equals("keeper:" + shop)).findFirst().orElse(posts.getFirst()).at();
    }

    /** From the customers' side of a counter: the nearest clear view to the way in from the street. */
    public static Vec3[] counter(ServerLevel level, TownPlan plan, String shop) {
        BlockPos at = post(level, plan, shop);
        TownPlan.Lot lot = plan.lots().stream().filter(l -> l.design() != null && plan.box(l.rect(), l.ground(), l.ground() + 20).isInside(at)).findFirst().orElseThrow();
        return clear(level, Vec3.atBottomCenterOf(at).add(0, 1.4, 0), plan.turn(lot).rotate(Direction.NORTH).toYRot(), 5.5);
    }

    private static Vec3[] clear(ServerLevel level, Vec3 face, float yaw, double far) {
        for (double back = far; back > 2; back -= .5)
            for (int turn : new int[] {20, -20, 0, 45, -45, 70, -70, 100, -100, 150, 180}) {
                Vec3 to = face.add(Vec3.directionFromRotation(-14, yaw + turn).scale(back));
                if (level.clip(new ClipContext(face, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS)
                    return new Vec3[] {to, face.add(0, -.3, 0)};
            }
        return new Vec3[] {face.add(0, 3, 2), face};
    }

    /** Stands the player at the grocer's counter and has them use whoever keeps it. */
    public static boolean talk(ServerPlayer p, TownPlan plan) {
        ServerLevel level = p.serverLevel();
        keeper = Shops.keeper(level, post(level, plan, "grocer"));
        if (keeper == null) { System.out.println("TOWN FAIL nobody keeps the grocer's"); return true; }
        Vec3[] view = counter(level, plan, "grocer");
        Vec3 aside = view[0].subtract(keeper.getEyePosition()).multiply(1, 0, 1).normalize().scale(2.2);
        p.setGameMode(GameType.CREATIVE);
        p.teleportTo(level, keeper.getX() + aside.x, keeper.getY(), keeper.getZ() + aside.z, 0, 0);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, keeper.getEyePosition());
        TownTalk.talk(p, keeper, town(level, plan));
        System.out.println("TOWN SAYS " + Dialogue.of(p).line() + " " + Dialogue.replies(Dialogue.of(p)));
        Minecraft.getInstance().execute(() -> TempestCamera.fix(view[0], view[1]));
        return true;
    }

    /** Picks {@code reply} (null: the first), and prints what comes back. */
    public static boolean reply(ServerPlayer p, String reply) {
        Dialogue.Talk talk = Dialogue.of(p);
        if (talk == null) { System.out.println("TOWN FAIL the talk is over"); return true; }
        int at = reply == null ? 0 : Dialogue.replies(talk).indexOf(reply);
        if (at < 0) { System.out.println("TOWN FAIL no reply \"" + reply + "\" in " + Dialogue.replies(talk)); return true; }
        Dialogue.choose(p, at);
        System.out.println("TOWN SAYS " + talk.line() + " " + Dialogue.replies(talk));
        return true;
    }

    public static boolean shop(ServerPlayer p) {
        Dialogue.quit(p);
        VillageMemory.Village v = VillageMemory.near(p.serverLevel(), keeper.blockPosition());
        Shops.trade(p, v, keeper, Shops.trade(keeper));
        return true;
    }

    /** An officer out on main street, seen from the side their holster is on. */
    public static Vec3[] officer(ServerLevel level, TownPlan plan) {
        officer = Police.officers(level, town(level, plan)).getFirst();
        TownPlan.Street main = plan.streets().getFirst();
        // A stretch of sidewalk with nothing on it: no tree, lamp or hydrant.
        int along = 8;
        Vec3 at;
        do {
            along++;
            at = Vec3.atBottomCenterOf(plan.at(along, TownPlan.MAIN + 1).atY(Math.ceilDiv(main.height(along), 2)));
            while (level.getBlockState(BlockPos.containing(at)).isSolid()) at = at.add(0, 1, 0);
        } while (along < 40 && !level.noCollision(officer, officer.getType().getDimensions().makeBoundingBox(at.add(0, .6, 0)).inflate(1.1, 0, 1.1)));
        at = level.clip(new ClipContext(at.add(0, 1, 0), at.add(0, -2, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, officer)).getLocation();
        BlockPos road = plan.at(along, 0);
        float yaw = (float) Math.toDegrees(Math.atan2(-(road.getX() + .5 - at.x), road.getZ() + .5 - at.z));
        officer.setNoAi(true);
        officer.moveTo(at.x, at.y, at.z, yaw, 0);
        officer.setYHeadRot(yaw);
        officer.setYBodyRot(yaw);
        Vec3 face = at.add(0, 1.2, 0);
        return new Vec3[] {face.add(Vec3.directionFromRotation(-8, yaw + 40).scale(3.4)), face.add(0, -.2, 0)};
    }

    /** A zombie across the road from them. */
    public static boolean zombie(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        level.getServer().setDifficulty(Difficulty.EASY, true);
        Vec3 ahead = Vec3.directionFromRotation(0, officer.getYRot());
        Zombie z = EntityType.ZOMBIE.create(level);
        Vec3 at = officer.position().add(ahead.scale(8));
        while (!level.noCollision(z, z.getType().getDimensions().makeBoundingBox(at))) at = at.add(0, .5, 0);
        z.moveTo(at.x, at.y, at.z, officer.getYRot() + 180, 0);
        z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        level.addFreshEntity(z);
        officer.setNoAi(false);
        Vec3 middle = officer.position().add(ahead.scale(3)).add(0, 1.2, 0), eye = middle.add(Vec3.directionFromRotation(-12, officer.getYRot() + 100).scale(6));
        Minecraft.getInstance().execute(() -> TempestCamera.fix(eye, middle));
        return true;
    }

    /** Lays the town's next lane at once. */
    public static void lane(ServerPlayer p, TownPlan plan) {
        ServerLevel level = p.serverLevel();
        VillageMemory.Village v = town(level, plan);
        System.out.println("TOWN " + TownLanes.layNear(level, v.bell()));
        Rebuild.Site site = Rebuild.laying(level, v.bell());
        if (site != null) Rebuild.hurry(level, site, 1_000_000);
    }

    public static Vec3[] laneView(ServerLevel level, TownPlan plan) {
        TownPlan now = TownStructure.planAt(level, town(level, plan).bell());
        TownPlan.Street lane = now.streets().getLast();
        TownPlan.Rect r = lane.rect();
        Vec3 middle = Vec3.atCenterOf(now.at(r.midU(), r.midV()).atY(lane.height((lane.from() + lane.to()) >> 1) / 2));
        return new Vec3[] {middle.add(26, 30, 26), middle};
    }
}
