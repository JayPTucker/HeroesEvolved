package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.AbilityAction;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.SimpleAction;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Matter Assembly's tree. Every node is something the rule does. Three branches:
 * <ul>
 *   <li><b>Ballistics</b> (things that hit): Scattershot, Round Trip, Unstable Lattice, how a blade, a spring and an eye turn out (Bank
 *   Shot or Splinter Storm, Overwound or Second Bounce, Keyhole or Long Look), Ballista, Kaleidoscope, One Thing Leads to Another.</li>
 *   <li><b>Architecture</b> (things that stay up): Load-Bearing, Switchback, Felled Span, Hinge or Trellis, Drawbridge, Living Blueprint,
 *   Flat Pack and From the Drawings.</li>
 *   <li><b>Refuge</b> (things for friends): Pressure Valve, Folded Shelter, Breakaway, Secret Threshold, Rescue Cradle, Up the Wall or
 *   Tow Bar, Anyone Can Work It, Second Foundation.</li>
 * </ul>
 * Node ids are kept from the older tree, so purchases carry over (Kaleidoscope is still {@code faultline}).
 */
public final class AssemblySkills {
    private static final String P = "matter_assembly_";
    public static final String BANK_SHOT = P + "bank_shot", SPLINTER = P + "splinter_storm", OVERWOUND = P + "overwound", SECOND_BOUNCE = P + "second_bounce",
            KEYHOLE = P + "keyhole", LONG_LOOK = P + "long_look", LEADS_ON = P + "one_thing_leads_to_another", LATTICE = P + "unstable_lattice",
            HINGE = P + "hinge", TRELLIS = P + "trellis", UP_THE_WALL = P + "up_the_wall", TOW_BAR = P + "tow_bar",
            LOAD_BEARING = P + "load_bearing", BLUEPRINT = P + "blueprint", FLAT_PACK = P + "flat_pack", DRAWINGS = P + "from_the_drawings",
            THRESHOLD = P + "threshold", PRESSURE_VALVE = P + "pressure_valve", ANYONE = P + "anyone_can_work_it", SECOND_FOUNDATION = P + "second_foundation",
            BUTTRESS = P + "buttress", RECALL_ANGLE = P + "recall_angle", CLEAN_EXIT = P + "clean_exit";
    /** Living Blueprint: a lost piece is back in four seconds, if they're this near. One Thing Leads to Another: how near the next has to be. */
    static final int MENDS = 80;
    static final double MENDS_WITHIN = 16, LEADS = 8;
    static final int DRAWN = 6;
    private AssemblySkills() {}

    static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }

    /** What a tree node's key does. */
    public static AbilityAction action(SkillCatalog.Node n) {
        String what = n.mechanic().isEmpty() ? n.id() : n.mechanic();
        return SimpleAction.builder(n.id(), n.level()).cost(n::energy, n::cooldown)
                .canUse(c -> MatterAssemblyService.canUse(c, what))
                .activate(c -> MatterAssemblyService.activate(c, what))
                .followUp(c -> MatterAssemblyService.followUp(c, what)).build();
    }

    // ---- Five in a fan
    static boolean scatter(ServerPlayer p) {
        if (!Shards.room(p, 5)) return false;
        AssemblyMoves.pose(p, ArmPose.MATTER_FAN, 14);
        for (int i = 0; i < 5; i++) Shards.throwOne(p, AssemblyMoves.hand(p), p.getLookAngle().yRot((i - 2) * .12F), 5 + AssemblyMoves.tier(p) * .5F).splits();
        AssemblyMoves.sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1.5F);
        AssemblyMoves.sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .7F, 1.3F);
        return true;
    }

    // ---- Flat Pack
    /** A whole machine, folded up small: whose it is, and everything in it. */
    private record Packed(ServerPlayer owner, List<BitKind> bits, int size, int paid) {}
    private static final Map<UUID, Packed> POCKETS = new HashMap<>();
    static @Nullable MachineKind pocket(ServerPlayer p) { Packed k = POCKETS.get(p.getUUID()); return k == null ? null : MachineKind.of(k.bits); }
    private static @Nullable ServerPlayer handsTo(ServerPlayer p) {
        return com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, 5, t -> t != p && t instanceof ServerPlayer q && Allies.allied(p, q)) instanceof ServerPlayer q && !POCKETS.containsKey(q.getUUID()) ? q : null;
    }
    static boolean canPack(ServerPlayer p) {
        if (POCKETS.containsKey(p.getUUID())) return handsTo(p) != null || Works.can(p, new Fit(BitKind.BLADE, Fit.look(p, BitKind.BLADE, Press.SNEAK, 1).at(), p.getYRot(), false, false, 1, List.of(), null, false));
        return Works.aimed(p, AssemblyGeometry.REACH, Work::machine) != null || AssemblyMoves.refuse(p, "assembly.heroesevolved.no_machine");
    }
    /** Look at one, and it's in their pocket. Pressed again, it's wherever they're looking, or in a friend's pocket. */
    static boolean pack(ServerPlayer p) {
        Packed had = POCKETS.get(p.getUUID());
        if (had != null) {
            ServerPlayer friend = handsTo(p);
            POCKETS.remove(p.getUUID());
            if (friend != null) {
                POCKETS.put(friend.getUUID(), had);
                AssemblyMoves.pose(p, ArmPose.MATTER_HANDS_OVER, 14);
                AssemblyMoves.say(friend, "assembly.heroesevolved.pack_given", MachineKind.of(had.bits).title());
                AssemblyMoves.say(p, "assembly.heroesevolved.pack_gave", friend.getDisplayName());
                AssemblyMoves.show(p, Piece.MATTER_FLIES, AssemblyMoves.hand(p), friend.position().add(0, 1, 0), 1, friend);
                return true;
            }
            return unfold(p, had);
        }
        Work w = Works.aimed(p, AssemblyGeometry.REACH, Work::machine);
        if (w == null) return false;
        POCKETS.put(p.getUUID(), new Packed(p, List.copyOf(w.bits), w.size, w.paid));
        AssemblyMoves.pose(p, ArmPose.MATTER_POCKET, 16);
        AssemblyMoves.show(p, Piece.MATTER_GATHERS, w.middle(), p.position().add(0, 1, 0), w.bits.size(), p);
        AssemblyMoves.say(p, "assembly.heroesevolved.packed", w.kind().title());
        AssemblyMoves.sound(p, w.middle(), SoundEvents.COPPER_TRAPDOOR_CLOSE, 1, 1.5F);
        w.paid = 0;
        Works.apart(w, false, false);
        return true;
    }
    /** Open it out where {@code by} is looking. It goes on being whoever's it was. */
    private static boolean unfold(ServerPlayer by, Packed k) {
        if (k.owner.isRemoved() || k.owner.level() != by.level()) return AssemblyMoves.refuse(by, "assembly.heroesevolved.pack_stuck");
        Vec3 at = Fit.look(by, BitKind.BLADE, Press.SNEAK, 1).at();
        Work w = new Work(k.owner, k.bits.getFirst(), at, by.getYRot(), k.paid);
        w.size = k.size;
        Works.add(w);
        for (int i = 1; i < k.bits.size(); i++) Works.lock(w, k.bits.get(i), 0, by.getYRot());
        AssemblyMoves.pose(by, ArmPose.MATTER_LOCK, 24);
        AssemblyMoves.show(by, Piece.MATTER_FLIES, AssemblyMoves.hand(by), at, 1, by);
        return true;
    }
    static void tick(net.minecraft.server.MinecraftServer server) {
        if (!POCKETS.isEmpty()) for (UUID id : List.copyOf(POCKETS.keySet())) if (server.getPlayerList().getPlayer(id) instanceof ServerPlayer p && p.swinging && p.swingTime <= 1) swings(p);
    }
    /** Somebody with one in their pocket who isn't an assembler: a crouch and a swing opens it out. */
    static boolean swings(ServerPlayer by) {
        Packed k = POCKETS.get(by.getUUID());
        if (k == null || !by.isShiftKeyDown() || k.owner == by) return false;
        POCKETS.remove(by.getUUID());
        if (unfold(by, k)) return true;
        POCKETS.put(by.getUUID(), k);
        return false;
    }

    // ---- From the Drawings
    private static final String KEY = "heroesevolved_drawings";
    private static ListTag drawings(ServerPlayer p) { return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(KEY, Tag.TAG_COMPOUND); }
    /** What's near enough to be drawn: machines first, then whatever's by itself, six pieces in all. */
    private static List<Work> drawable(ServerPlayer p) {
        List<Work> out = new ArrayList<>();
        int n = 0;
        for (Work w : Works.of(p).stream().filter(w -> !w.folded && !w.shoulder && !w.rolling && w.level == p.level() && w.far(p.position()) < 16).sorted(Comparator.comparing((Work w) -> !w.machine()).thenComparingDouble(w -> w.at.distanceToSqr(p.position()))).toList())
            if (n + w.bits.size() <= DRAWN) { out.add(w); n += w.bits.size(); }
        return out;
    }
    static boolean canDraw(ServerPlayer p) {
        if (Press.of(p) == Press.SNEAK) return !drawable(p).isEmpty() || AssemblyMoves.refuse(p, "assembly.heroesevolved.nothing_to_draw");
        if (drawings(p).isEmpty()) return AssemblyMoves.refuse(p, "assembly.heroesevolved.nothing_drawn");
        return Matter.of(p) >= Matter.PIECE || AssemblyMoves.refuse(p, "assembly.heroesevolved.no_matter");
    }
    /** Crouching, they look at what they've built and remember it. Standing, it all goes up at once. */
    static boolean draw(ServerPlayer p) {
        Direction facing = p.getDirection();
        BlockPos from = p.blockPosition();
        if (Press.of(p) == Press.SNEAK) {
            ListTag list = new ListTag();
            for (Work w : drawable(p)) {
                CompoundTag t = new CompoundTag();
                Vec3 off = w.at.subtract(Vec3.atBottomCenterOf(from)).yRot((float) Math.toRadians(facing.toYRot()));
                t.putDouble("x", off.x); t.putDouble("y", off.y); t.putDouble("z", off.z); t.putFloat("yaw", w.yaw - facing.toYRot()); t.putInt("size", w.size); t.putBoolean("flat", w.flat);
                t.putIntArray("bits", w.bits.stream().map(BitKind::ordinal).toList());
                list.add(t);
            }
            CompoundTag kept = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            kept.put(KEY, list);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
            AssemblyMoves.pose(p, ArmPose.MATTER_MEASURE, 24);
            AssemblyMoves.say(p, "assembly.heroesevolved.drawn", list.stream().mapToInt(t -> ((CompoundTag) t).getIntArray("bits").length).sum());
            AssemblyMoves.sound(p, p.position(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1, 1);
            return true;
        }
        int up = 0;
        for (Tag tag : drawings(p)) {
            CompoundTag t = (CompoundTag) tag;
            Vec3 off = new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z")).yRot((float) -Math.toRadians(facing.toYRot()));
            Vec3 at = Vec3.atBottomCenterOf(from).add(off);
            float yaw = t.getFloat("yaw") + facing.toYRot();
            int[] bits = t.getIntArray("bits");
            if (bits.length == 0 || !com.jayptucker.heroesevolved.effects.WorldMutationPolicy.mayAffect(p, p.serverLevel(), BlockPos.containing(at))) continue;
            BitKind first = BitKind.values()[bits[0] % 5];
            Work w;
            if (first == BitKind.PLATE && bits.length == 1) {
                Direction side = Direction.fromYRot(yaw);
                int wide = Math.clamp(t.getInt("size"), 2, AssemblyGeometry.WIDEST);
                BlockPos base = BlockPos.containing(at.subtract(Vec3.atLowerCornerOf(side.getClockWise().getNormal()).scale(wide % 2 == 0 ? .5 : 0)).subtract(t.getBoolean("flat") ? Vec3.atLowerCornerOf(side.getNormal()).scale(.5) : Vec3.ZERO).add(0, .1, 0));
                List<BlockPos> cells = AssemblyGeometry.plate(base, side, t.getBoolean("flat"), wide);
                if (Matter.of(p) < cells.size() || !Builds.buildable(p, p.serverLevel(), cells)) continue;
                w = Works.put(p, new Fit(BitKind.PLATE, AssemblyGeometry.foot(cells), side.toYRot(), t.getBoolean("flat"), false, wide, cells, null, false));
            } else {
                if (!Matter.take(p, Matter.PIECE)) break;
                w = Works.add(new Work(p, first, at, yaw, Matter.PIECE));
                w.size = Math.clamp(t.getInt("size"), 1, 3);
                for (int i = 1; i < bits.length && Matter.take(p, Matter.PIECE); i++) Works.lock(w, BitKind.values()[bits[i] % 5], Matter.PIECE, yaw);
            }
            if (w != null) { up++; AssemblyMoves.show(p, Piece.MATTER_FLIES, AssemblyMoves.hand(p), w.at.add(0, .3, 0), 1 + first.ordinal(), p); }
        }
        if (up == 0) return AssemblyMoves.refuse(p, "assembly.heroesevolved.no_room");
        AssemblyMoves.pose(p, ArmPose.MATTER_DRAWINGS, 26);
        AssemblyMoves.sound(p, p.position(), SoundEvents.SMITHING_TABLE_USE, 1, 1.2F);
        Matter.sync(p, true);
        return true;
    }

    static void forget(ServerPlayer p) { POCKETS.remove(p.getUUID()); POCKETS.values().removeIf(k -> k.owner == p); }
    static void clear() { POCKETS.clear(); }
}
