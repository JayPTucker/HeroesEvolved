package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.HiltLesson;
import com.jayptucker.heroesevolved.reborn.OldPeter;
import com.jayptucker.heroesevolved.reborn.Reunion;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.jayptucker.heroesevolved.vibe.Doorway;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Hiro's hilt is a door handle (the user, December 25, 2026): held out and turned, the door of Peter's shop stands in front of
 * the Worldwalker, wherever in the new world's three dimensions they are, and opens on the shop itself. It needs no Power
 * Level, only that they know what the hilt opens, which Peter finds out with them ({@code reborn/HiltLesson}).
 *
 * <p>It is one door in two places ({@link Doorway}): seen through and walked through both ways, by anybody, for as long as it
 * stands. That costs its owner stamina ({@link WorldwalkingGeometry#DOOR_DRAIN}) wherever they have got to, and grows with
 * their Level. Turned inside the shop it is the shop's own door that opens, on the last place they opened it from. It
 * doesn't care what is going on there: a fight nobody is left in is over by its own rules.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ShopDoor {
    private static final TicketType<UUID> TICKET = TicketType.create(HeroesEvolved.MOD_ID + ":shop_door", Comparator.<UUID>naturalOrder());
    private static final int TICKET_CHUNKS = 4;
    /** Where the door is tried: turned off the way they face, and how far ahead (its leaf swings out at them, so not too near). */
    private static final double[] TURNS = {0, 22, -22, 45, -45, 70, -70}, AHEAD = {2.3, 1.9, 1.6, 1.35, 2.8};
    /** What the pieces are drawn with ({@link Piece#WW_SHOP_DOOR}'s scale): the whole door, or only the light round one that is really there. */
    public static final float WHOLE = 1, LIGHT = 2;

    /** The longest a scene that plays through one holds it open past its own time, in ticks ({@code reborn/Reunion}). */
    private static final int SCENE = 20 * 180;

    private static final List<Standing> STANDING = new ArrayList<>();
    private static final Map<UUID, Long> AGAIN = new HashMap<>();

    private ShopDoor() {}

    // ---- The hilt

    /** The hilt has been held out for {@code ticks}. */
    public static void held(ServerPlayer p, int ticks) { if (ticks == KEY_HOLD) turn(p); }

    /** Turns it: opens the door, or shuts the one that stands. False (and why, to the player) if it does neither. */
    public static boolean turn(ServerPlayer p) {
        // (Asked in this order: a shop that has opened stands. Looking for one in a town still being made would hold up the whole server.)
        ServerLevel world = NewWorld.is(p.level()) ? NewWorld.world(p.getServer()) : null;
        return turn(p, world != null && FirstTown.shopOpen(world) ? OldPeter.front(p.getServer()) : null);
    }
    /** ...the door of {@code shop}: null if there is none, or none yet. */
    static boolean turn(ServerPlayer p, @Nullable OldPeter.Front shop) {
        if (!NewPowers.wields(p, NewPowers.WORLDWALKING) || p.isSpectator() || Walk.walking(p) || CutsceneGuard.watching(p) || Casts.running(p, Key.class) != null) return false;
        Standing stands = of(p);
        if (stands != null) { pose(p, ArmPose.WW_KEY_PULL, KEY_PULLS); stands.door.shut(); return true; }
        if (Shards.SHARDS.spent(p)) return no(p, "worldwalking.heroesevolved.in_pieces");
        if (!knows(p)) return no(p, "worldwalking.heroesevolved.shop.stirs");
        if (shop == null) return no(p, "worldwalking.heroesevolved.shop.nothing");
        if (Reserve.now(p) < AGAIN.getOrDefault(p.getUUID(), -1000L)) return no(p, "worldwalking.heroesevolved.shop.again");
        if (PlayerEnergyService.getStamina(p) < DOOR_DRAIN * 40) { PlayerEnergyService.refused(p); return false; }
        Key key;
        if (shop.inside(p.serverLevel(), p.position())) {
            WalkerData.Walker w = WalkerData.get(p.getServer()).of(p.getUUID());
            ServerLevel back = w.from == null ? null : p.getServer().getLevel(w.from.dimension());
            if (back == null) return no(p, "worldwalking.heroesevolved.shop.never");
            if (Fields.bars(p, back, Vec3.atCenterOf(w.from.pos()))) return no(p, "worldwalking.heroesevolved.shop.walled");
            key = new Key(p, shop, null, back, w.from.pos(), w.fromYaw);
        } else {
            if (p.serverLevel() == shop.world() && p.position().distanceToSqr(Vec3.atCenterOf(shop.door())) < DOOR_BY * DOOR_BY) return no(p, "worldwalking.heroesevolved.shop.there");
            Doorway.End near = place(p);
            if (near == null) return no(p, "worldwalking.heroesevolved.shop.no_room");
            key = new Key(p, shop, near, p.serverLevel(), BlockPos.containing(near.sill()), p.getYRot());
        }
        BrokenBlade.home(p);
        Casts.start(key);
        return true;
    }
    private static boolean no(ServerPlayer p, String why) {
        say(p, why);
        sound(p, p.position(), SoundEvents.CHAIN_HIT, .7F, 1.6F);
        return false;
    }

    public static boolean knows(ServerPlayer p) { return WalkerData.get(p.getServer()).of(p.getUUID()).door; }
    /** They know what it opens now, or ({@code false}, the console) never heard of it. */
    public static void teach(ServerPlayer p, boolean now) {
        WalkerData data = WalkerData.get(p.getServer());
        data.of(p.getUUID()).door = now;
        data.setDirty();
    }

    /** A cut in the air ahead of them, for somebody who asked to see one: it stands a while, and costs nothing. */
    public static void cut(ServerPlayer p) {
        Vec3 at = DrawingCut.apart(p, DrawingCut.before(p, CUT_STANDS));
        draw(p);
        pose(p, ArmPose.WW_CUT_UP, 13);
        WorldwalkingService.show(p, Piece.WW_CUT, p.getEyePosition(), p.getEyePosition().add(p.getLookAngle()), CUT_REACH, p, 0);
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.35F);
        Seams.shardless(p, at, upright(p), CUT_LENGTH, WIDEST, SEAM_TICKS);
        sound(p, at, SoundEvents.AMETHYST_CLUSTER_BREAK, .9F, .8F);
    }

    // ---- Where it stands

    /**
     * Room for a door ahead of {@code p}: on the ground there, up to a step and a bit higher or lower, or hanging in the air
     * level with their feet where there is none to stand it on. Null if there is a wall, water or a force field in the way of all of them.
     */
    static @Nullable Doorway.End place(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        Vec3 look = StyleHits.level(p), eye = p.getEyePosition();
        for (double turn : TURNS) for (double ahead : AHEAD) {
            Vec3 in = look.yRot((float) Math.toRadians(turn)), at = p.position().add(in.scale(ahead));
            Double floor = floor(level, at);
            Doorway.End end = new Doorway.End(level, new Vec3(at.x, floor == null ? p.getY() : floor, at.z), in);
            if (fits(end, p) && !Fields.parts(level, p.position().add(0, 1, 0), end.middle())
                    && level.clip(new ClipContext(eye, end.middle(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return end;
        }
        return null;
    }
    /** The whole width of it, not only whoever goes through. */
    private static boolean fits(Doorway.End end, LivingEntity who) {
        Vec3 across = StyleHits.right(end.in()).scale(.32);
        return end.clear(who) && new Doorway.End(end.level(), end.sill().add(across), end.in()).clear(who) && new Doorway.End(end.level(), end.sill().subtract(across), end.in()).clear(who);
    }
    /** The top of what there is to stand on at {@code at}, no more than a step and a bit from it; null if there is nothing. */
    private static @Nullable Double floor(ServerLevel level, Vec3 at) {
        for (int y = Mth.floor(at.y + 1.25); y >= Mth.floor(at.y - 1.3); y--) {
            BlockPos b = BlockPos.containing(at.x, y, at.z);
            var shape = level.getBlockState(b).getCollisionShape(level, b);
            if (shape.isEmpty()) continue;
            double top = y + shape.max(net.minecraft.core.Direction.Axis.Y);
            if (top <= at.y + 1.25) return top;
        }
        return null;
    }

    private static void hold(ServerLevel level, BlockPos at, UUID id, boolean on) {
        ChunkPos chunk = new ChunkPos(at);
        if (on) level.getChunkSource().addRegionTicket(TICKET, chunk, TICKET_CHUNKS, id, true); else level.getChunkSource().removeRegionTicket(TICKET, chunk, TICKET_CHUNKS, id, true);
    }

    // ---- Turning it

    /** The door drawn in the air by the shards, the one that goes into its lock, and the hand that turns it; then as long as it takes for the other side to be there. */
    private static final class Key extends Casts.Cast {
        private final OldPeter.Front shop;
        private final ServerLevel back;
        private final BlockPos by;
        private final float yaw;
        /** Null until the ground they left is loaded, when it is opened from inside the shop. */
        private @Nullable Doorway.End near;
        private final Vec3 drawn;
        private boolean stood;

        Key(ServerPlayer p, OldPeter.Front shop, @Nullable Doorway.End near, ServerLevel back, BlockPos by, float yaw) {
            super(p, NewPowers.WORLDWALKING);
            this.shop = shop; this.near = near; this.back = back; this.by = by; this.yaw = yaw;
            hold(shop.world(), shop.door(), p.getUUID(), true);
            hold(back, by, p.getUUID(), true);
            pose(p, ArmPose.WW_KEY, KEY_TICKS);
            Doorway.End here = near != null ? near : far(shop, false);
            drawn = here.sill();
            stands(Piece.WW_SHOP_KEY, drawn, Piece.WW_SHOP_KEY.ticks);
            show(p, Piece.WW_SHOP_KEY, drawn, drawn.add(here.in()), near != null ? WHOLE : LIGHT, null, p.getId());
            sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .5F, 1.5F);
        }
        @Override protected boolean tick() {
            if (!BrokenBlade.hilt(p) || p.position().distanceToSqr(drawn) > 64) return false;
            if (age < KEY_DRAWS && age % 3 == 1) sound(p, drawn, SoundEvents.AMETHYST_CLUSTER_PLACE, .7F, .8F + .08F * age);
            if (age == KEY_IN + 1) sound(p, drawn, SoundEvents.VAULT_INSERT_ITEM, 1, 1.2F);
            if (age == KEY_TURNS + 2) sound(p, drawn, SoundEvents.IRON_TRAPDOOR_OPEN, .8F, 1.5F);
            if (age < KEY_TURNED) return true;
            // Nothing is shown, and nobody is let through, before the land on both sides is really there.
            if (!BreachSnapshot.ready(shop.world(), Vec3.atCenterOf(shop.door())) || !BreachSnapshot.ready(back, Vec3.atCenterOf(by))) {
                if ((age - KEY_TURNED) % 20 == 0) pose(p, ArmPose.WW_KEY_HELD, 30);
                if (age < KEY_TURNED + KEY_WAITS) return true;
                no(p, "worldwalking.heroesevolved.shop.no_answer");
                return false;
            }
            if (near == null) near = again();
            if (near == null) { no(p, "worldwalking.heroesevolved.door.nowhere"); return false; }
            if (!near.clear(p)) { no(p, "worldwalking.heroesevolved.shop.no_room"); return false; }
            stood = true;
            pose(p, ArmPose.WW_KEY_PULL, KEY_PULLS);
            stand(this);
            return false;
        }
        /** Where they were, or the nearest standing room to it. */
        private @Nullable Doorway.End again() {
            Vec3 in = Vec3.directionFromRotation(0, yaw);
            Doorway.End was = new Doorway.End(back, Vec3.atBottomCenterOf(by), in);
            if (floor(back, was.sill()) != null && fits(was, p)) return was;
            BlockPos room = Doors.room(back, by);
            if (room == null) return null;
            Double floor = floor(back, Vec3.atBottomCenterOf(room));
            return new Doorway.End(back, Vec3.atBottomCenterOf(room).add(0, floor == null ? 0 : floor - room.getY(), 0), in);
        }
        @Override protected void end() {
            if (stood) return;
            hold(shop.world(), shop.door(), p.getUUID(), false);
            hold(back, by, p.getUUID(), false);
        }
    }

    /** The shop's end: the way in, or ({@code in} false) the way out. */
    private static Doorway.End far(OldPeter.Front shop, boolean in) {
        Vec3 out = Vec3.atLowerCornerOf(shop.out().getNormal());
        return new Doorway.End(shop.world(), Vec3.atBottomCenterOf(shop.door()), in ? out.reverse() : out);
    }

    // ---- Standing

    private static final class Standing implements Doorway.Rules {
        final ServerPlayer p;
        final OldPeter.Front shop;
        final Doorway.End near, far;
        final BlockPos by;
        final int life;
        /** Whether the shop's door was open before. */
        final boolean was;
        /** Who has gone in from out there: a wall that stands round it by now lets them back. */
        final Set<UUID> left = new HashSet<>();
        Doorway door;
        int age;
        /** Ticks it has been held for a scene: they don't count, and cost nothing. */
        int scene;
        boolean over;

        Standing(Key key) {
            p = key.p; shop = key.shop; near = key.near; by = key.by;
            far = far(shop, true);
            life = doorStands(level(p));
            was = open(shop, true);
        }

        @Override public boolean stands() { return !over; }
        @Override public boolean lets(LivingEntity who) {
            if (Exile.is(who)) return false;
            if (who instanceof ServerPlayer q) return !Walk.walking(q) && !CutsceneGuard.watching(q) && (!indoors(q) || left.contains(q.getUUID()) || !Fields.bars(q, near.level(), near.sill()));
            // Somebody's own animals come with them. Nothing that was only standing about does, on either side.
            return who instanceof OwnableEntity pet && pet.getOwnerUUID() != null || who instanceof Mob mob && mob.getLeashHolder() instanceof Player;
        }
        private boolean indoors(LivingEntity who) {
            return who.level() == far.level() && (near.level() != far.level() || who.distanceToSqr(far.sill()) < who.distanceToSqr(near.sill()));
        }
        @Override public void through(LivingEntity who, boolean in) {
            if (who instanceof ServerPlayer q) {
                if (in) { left.add(q.getUUID()); HiltLesson.opened(q); } else Dungeons.rightly(q, q.position());
            }
            noise(far, ModSounds.REBORN_BELL.get(), .5F, 1.1F);
        }
        @Override public void shut() {
            over = true;
            STANDING.remove(this);
            hold(shop.world(), shop.door(), p.getUUID(), false);
            hold(near.level(), by, p.getUUID(), false);
            AGAIN.put(p.getUUID(), Reserve.now(p) + DOOR_AGAIN);
            if (!was) open(shop, false);
            for (Doorway.End end : List.of(near, far)) {
                SetPiecePayload.sendSeeded(end.level(), Piece.WW_SHOP_SHUT, end.sill(), end.sill().add(end.in()), end == near ? WHOLE : LIGHT, null, 0, 0);
                noise(end, SoundEvents.WOOD_BREAK, .5F, .6F);
                noise(end, SoundEvents.WOODEN_DOOR_CLOSE, 1, .9F);
            }
            noise(near, SoundEvents.GLASS_BREAK, .7F, .7F);
        }

        void show() {
            for (Doorway.End end : List.of(near, far))
                SetPiecePayload.sendSeeded(end.level(), Piece.WW_SHOP_DOOR, end.sill(), end.sill().add(end.in()), end == near ? WHOLE : LIGHT, null, 0, age);
        }

        void tick() {
            if (age > Doorway.SWINGS + 10 && Reunion.holds(p) && p.isAlive() && !p.hasDisconnected()) {
                if (++scene % 10 == 0) { show(); open(shop, true); }
                return;
            }
            age++;
            if (p.isRemoved() && !p.isAlive() || !p.isAlive() || p.hasDisconnected() || !NewPowers.wields(p, NewPowers.WORLDWALKING) || age >= life || !PlayerEnergyService.drain(p, DOOR_DRAIN)) { door.shut(); return; }
            if (age == Doorway.SWINGS) {
                noise(near, SoundEvents.WOODEN_DOOR_OPEN, 1, .85F);
                noise(near, ModSounds.REBORN_BELL.get(), 1, 1);
                noise(far, ModSounds.REBORN_BELL.get(), 1, 1);
                noise(near, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .6F);
            }
            if (age % 10 != 0) return;
            show();
            // The door it is, in the shop, stays open with it, whoever walked past and pulled it to.
            open(shop, true);
            // Something was built, or ran, into it.
            if (!near.clear(p)) door.shut();
        }
    }

    private static void noise(Doorway.End end, SoundEvent sound, float volume, float pitch) {
        Vec3 at = end.middle();
        end.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void stand(Key key) {
        ServerPlayer p = key.p;
        Standing s = new Standing(key);
        BlockPos lower = key.shop.door();
        // The leaf isn't in the view, since it swings here; nor the glass over it, whose edge hung in the top of the opening.
        s.door = Doorway.open(p, s.near, s.far, Set.of(lower, lower.above(), lower.above(2)), DOOR_MOST + 40 + SCENE, s);
        STANDING.add(s);
        s.show();
        noise(s.near, SoundEvents.BEACON_POWER_SELECT, .6F, 1.7F);
        WalkerData data = WalkerData.get(p.getServer());
        WalkerData.Walker w = data.of(p.getUUID());
        w.from = GlobalPos.of(s.near.level().dimension(), BlockPos.containing(s.near.sill().add(0, .1, 0)));
        w.fromYaw = key.yaw;
        data.setDirty();
    }

    /** Opens the shop's own door, or shuts it; true if it was open. */
    private static boolean open(OldPeter.Front shop, boolean now) {
        BlockState door = shop.world().getBlockState(shop.door());
        if (!(door.getBlock() instanceof DoorBlock block)) return true;
        boolean was = door.getValue(DoorBlock.OPEN);
        if (was != now) block.setOpen(null, shop.world(), door, shop.door(), now);
        return was;
    }

    /** Somebody in the shop pulls its door shut: that is that door shut. */
    @SubscribeEvent
    public static void pulled(PlayerInteractEvent.RightClickBlock event) {
        if (STANDING.isEmpty() || !(event.getLevel() instanceof ServerLevel level) || !(level.getBlockState(event.getPos()).getBlock() instanceof DoorBlock)) return;
        for (Standing s : List.copyOf(STANDING)) if (s.shop.world() == level && (event.getPos().equals(s.shop.door()) || event.getPos().equals(s.shop.door().above()))) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            s.door.shut();
            open(s.shop, false);
        }
    }

    private static @Nullable Standing of(ServerPlayer p) { for (Standing s : STANDING) if (s.p == p) return s; return null; }
    /** The door {@code p} has standing now, or null. */
    public static @Nullable Doorway standing(ServerPlayer p) { Standing s = of(p); return s == null ? null : s.door; }
    /** Whether anybody's stands, or is being turned: the shop is there to be seen then, and whoever keeps it. */
    public static boolean any(MinecraftServer server) { return !STANDING.isEmpty() || !Casts.all(Key.class).isEmpty(); }
    /** Shuts it; false if there is none. */
    public static boolean shut(ServerPlayer p) { Standing s = of(p); if (s != null) s.door.shut(); return s != null; }
    /** Where {@code p}'s stands, for the console and tests: its near end and the shop's. */
    public static @Nullable List<Doorway.End> ends(ServerPlayer p) { Standing s = of(p); return s == null ? null : List.of(s.near, s.far); }
    /** How long it has to stand yet, in ticks; 0 if there is none. */
    public static int left(ServerPlayer p) { Standing s = of(p); return s == null ? 0 : s.life - s.age; }

    static void tick(MinecraftServer server) { for (Standing s : List.copyOf(STANDING)) if (s.p.getServer() == server && !s.over) s.tick(); }
    static void clear() { for (Standing s : List.copyOf(STANDING)) s.door.shut(); STANDING.clear(); AGAIN.clear(); }
    /** For tests: another may be opened at once. */
    static void rested(ServerPlayer p) { AGAIN.remove(p.getUUID()); }
}
