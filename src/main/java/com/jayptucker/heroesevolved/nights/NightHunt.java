package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.combat.MobScaling;
import com.jayptucker.heroesevolved.dungeon.DungeonData;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.reborn.Worn;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One visit: the Endborn who have come for one group of players ({@link Nights}). It goes quiet; violet seams open along the
 * trees on one side of them; they step out, and they know everyone's name. A shut door keeps them out, since they fold only
 * to places they can see: then they stand round the house and wait. They go at dawn, in the rain, when nobody is left, or
 * when nobody has shown themself for {@link #PATIENCE}. A group under a town's lamps is only looked at, from past the last of them.
 */
final class NightHunt {
    /** How long it is quiet before the first seam, how long a seam stands open before one steps out, and how far apart they open. */
    static final int QUIET = 60, SEAM = 64, APART = 9;
    /** How far off they come out. */
    static final double NEAR = 22, FAR = 32;
    /** How long they stand outside a shut door, and how long they look at a town (ticks). */
    static final int PATIENCE = 20 * 240, LOOKS = 20 * 90;
    /** The most of them, a Hauler among them from this Level, and one with an old power from this one. */
    static final int MOST = 6, HAULERS = 4, GIFTED = 6;
    /** Chunks held round where they come out. */
    private static final int HOLDS = 5;
    /** Past this far from all of them, a player has got away. */
    private static final double AWAY = 96;

    final ServerLevel world;
    final List<ServerPlayer> group;
    final boolean first, town;
    final List<Vec3> doors;
    private final int count;
    private final float level;
    final List<EndbornEntity> pack = new ArrayList<>();
    final String held = "night:" + UUID.randomUUID();
    private int age, seen, out, names, lost;
    private boolean leaving, button;

    private NightHunt(ServerLevel world, List<ServerPlayer> group, boolean first, boolean town, List<Vec3> doors) {
        this.world = world;
        this.group = List.copyOf(group);
        this.first = first;
        this.town = town;
        this.doors = doors;
        count = Math.min(MOST, 1 + group.size());
        level = MobScaling.average(group);
    }

    /** Begins one for {@code group}, or null if there is nowhere near them for one to come out. */
    static @Nullable NightHunt begin(ServerLevel world, List<ServerPlayer> group, boolean first) {
        ServerPlayer lead = group.getFirst();
        if (NightGround.deep(world, lead.blockPosition())) return null;
        int count = Math.min(MOST, 1 + group.size());
        boolean town = Nights.sheltered(world, lead.blockPosition());
        List<Vec3> doors;
        if (town) {
            Vec3 edge = NightGround.edge(world, lead.position());
            if (edge == null) return null;
            Vec3 out = edge.subtract(lead.position()).multiply(1, 0, 1).normalize();
            doors = NightGround.side(world, edge.add(out.scale(5)), count, 0, 8, 360, at -> true);
        } else doors = NightGround.side(world, lead.position(), count, NEAR, FAR, 110, at -> group.stream().allMatch(p -> p.position().distanceToSqr(at) > 14 * 14));
        return doors.isEmpty() ? null : new NightHunt(world, group, first, town, doors);
    }

    boolean has(ServerPlayer p) { return !leaving && group.contains(p); }
    boolean has(Entity e) { return e instanceof EndbornEntity one && pack.contains(one); }
    /** Whether {@code p} is where it is: any of them near, or, before they are out, one it came for. */
    boolean near(ServerPlayer p) {
        if (p.level() != world) return false;
        return pack.isEmpty() ? group.stream().anyMatch(g -> g.getUUID().equals(p.getUUID())) : alive().stream().anyMatch(e -> e.distanceToSqr(p) < AWAY * AWAY);
    }
    List<EndbornEntity> alive() { return pack.stream().filter(e -> e.isAlive() && !e.isRemoved()).toList(); }
    /** Whoever it came for and is still on their feet out there. */
    List<ServerPlayer> standing() { return group.stream().filter(p -> p.isAlive() && !p.isRemoved() && !p.isSpectator() && p.level() == world).toList(); }

    /** One tick of it; true once it is over. */
    boolean tick() {
        // Held where they come out for as long as they are out: with everybody gone home, or offline, they were let go of with the ground they
        // stood on, and a first visit was over with nobody having seen it and no button left behind.
        if (age == 0) VillageTickets.hold(world, BlockPos.containing(doors.getFirst()), held, HOLDS);
        age++;
        if (age < QUIET + SEAM) { if (age % 8 == 1) hush(); }
        if (age == 1) Nights.tell(standing(), Component.translatable("night.heroesevolved.quiet"));
        // The seams, one after another along one side, and one of them out of each.
        for (int i = 0; i < count; i++) {
            int opens = QUIET + i * APART;
            Vec3 at = doors.get(i % doors.size());
            if (age == opens) open(at);
            if (age == opens + SEAM && !leaving) out(at, i);
        }
        if (out < count && !leaving) return false;
        List<EndbornEntity> alive = alive();
        if (alive.isEmpty()) return age > QUIET + SEAM + count * APART;
        if (age % 10 != 0) return false;
        List<ServerPlayer> standing = standing();
        if (!leaving && over(alive, standing)) { say(standing, alive); leave(); }
        if (leaving) return alive().isEmpty();
        if (alive.stream().anyMatch(e -> e.getTarget() != null)) seen = age;
        if (age % 50 == 0 && names < Math.min(4, group.size())) name(alive, standing);
        for (EndbornEntity e : alive) weakest(e, standing);
        places(alive, standing);
        return false;
    }

    /** Whoever is worn out ({@link Worn}) is who they go for, if they can see them, until somebody else gives them a reason not to. */
    static void weakest(EndbornEntity e, List<ServerPlayer> standing) {
        if (e.getTarget() instanceof ServerPlayer p && Worn.out(p) || e.getLastHurtByMob() instanceof ServerPlayer && e.tickCount - e.getLastHurtByMobTimestamp() < 120) return;
        standing.stream().filter(p -> Worn.out(p) && Nights.fair(p) && Nights.open(p) && e.distanceToSqr(p) < FAR * FAR && e.getSensing().hasLineOfSight(p))
                .min(java.util.Comparator.comparingDouble(e::distanceToSqr)).ifPresent(e::setTarget);
    }

    /** Whether it is time they went. */
    private boolean over(List<EndbornEntity> alive, List<ServerPlayer> standing) {
        lost = standing.stream().anyMatch(p -> alive.stream().anyMatch(e -> e.distanceToSqr(p) < AWAY * AWAY)) ? 0 : lost + 1;
        int hour = Nights.hour(world);
        return lost > 10 || !Nights.dark(hour) || world.isRaining() || age - Math.max(seen, QUIET + SEAM) > (town ? LOOKS : PATIENCE);
    }

    /** Not a cricket: everything the night sounds of stops for them, for as long as it lasts. */
    private void hush() {
        for (ServerPlayer p : standing()) if (p.connection != null)
            for (SoundSource s : new SoundSource[] {SoundSource.AMBIENT, SoundSource.NEUTRAL, SoundSource.HOSTILE, SoundSource.WEATHER, SoundSource.MUSIC})
                p.connection.send(new ClientboundStopSoundPacket(null, s));
    }

    private void open(Vec3 at) {
        SetPiecePayload.sendSeeded(world, Piece.NIGHT_SEAM, at, at.add(0, 1, 0), 1, null, 0, SEAM);
        world.playSound(null, at.x, at.y + 1, at.z, SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, .55F, .6F);
    }

    /** What the {@code i}th of them is. */
    private Kind kind(int i) { return level >= HAULERS && i % 3 == 1 ? Kind.HAULER : Kind.STRIDER; }

    private void out(Vec3 at, int i) {
        out++;
        EndbornEntity e = one(world, at, kind(i));
        if (e == null) return;
        if (i == 0 && level >= GIFTED) GiftedMobs.bestow(e, DungeonData.get(world.getServer()).lost(world.random), Rarity.RARE, true, Gift.Origin.WILD, null, null);
        MobScaling.keepPace(e);
        pack.add(e);
        ServerPlayer near = nearest(at);
        if (near != null) e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, near.getEyePosition());
        // It stands a moment, looking, before it comes.
        e.act(Act.WATCH);
        world.addFreshEntity(e);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, .6F);
    }

    /** One of them, out at night, standing at {@code at}; not in the world yet. */
    static @Nullable EndbornEntity one(ServerLevel world, Vec3 at, Kind kind) {
        EndbornEntity e = ModEntities.ENDBORN.get().create(world);
        if (e == null) return null;
        e.kind(kind).nightly();
        e.moveTo(at.x, at.y, at.z, world.random.nextFloat() * 360, 0);
        e.setPersistenceRequired();
        return e;
    }

    private @Nullable ServerPlayer nearest(Vec3 at) {
        ServerPlayer best = null;
        for (ServerPlayer p : standing()) if (best == null || p.position().distanceToSqr(at) < best.position().distanceToSqr(at)) best = p;
        return best;
    }

    /** One of them says somebody's name: they have all of them. */
    private void name(List<EndbornEntity> alive, List<ServerPlayer> standing) {
        ServerPlayer p = group.get(names++);
        if (!standing.contains(p)) return;
        EndbornEntity by = alive.get(world.random.nextInt(alive.size()));
        Speech.aside(Component.literal("?").withStyle(ChatFormatting.DARK_PURPLE), "..." + p.getGameProfile().getName() + "...", standing);
        world.playSound(null, by.getX(), by.getY() + 2, by.getZ(), SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, .8F, .5F);
    }

    /** Who hasn't anybody to go for takes a place of their own round where they last knew them to be, and stands and looks. */
    private void places(List<EndbornEntity> alive, List<ServerPlayer> standing) {
        for (int i = 0; i < alive.size(); i++) {
            EndbornEntity e = alive.get(i);
            LivingEntity target = e.getTarget();
            if (target != null) { e.post(null, null); continue; }
            ServerPlayer near = nearest(e.position());
            if (near == null) continue;
            if (town && Nights.sheltered(world, near.blockPosition())) { e.post(e.position(), near); continue; }
            // One of them at a time goes round the house, to wherever it can see in.
            if (age % 60 == 0 && i == age / 60 % alive.size() && gap(e, near) instanceof Vec3 in) { e.post(in, near); continue; }
            if (e.posted() && e.postAt().distanceToSqr(near.position()) < 20 * 20 && age % 200 != 0) { e.post(e.postAt(), near); continue; }
            double a = Math.PI * 2 * i / alive.size() + age * .0004;
            Vec3 at = null;
            for (double d = 9; d <= 15 && at == null; d += 2) at = NightGround.at(world, near.getX() + Math.cos(a) * d, near.getZ() + Math.sin(a) * d, near.getY());
            e.post(at != null ? at : e.position(), near);
        }
    }

    /** Somewhere outside from which {@code e} would see {@code p}: a door left open, a hole in a wall. Null while they are shut in. */
    private @Nullable Vec3 gap(EndbornEntity e, ServerPlayer p) {
        double from = world.random.nextDouble() * Math.PI * 2;
        // (From far enough off to see in under the top of a doorway: they are taller than one.)
        for (int i = 0; i < 48; i++) {
            double a = from + Math.PI * 2 * i / 48, d = i % 2 == 0 ? 10 : 14;
            Vec3 at = NightGround.at(world, p.getX() + Math.cos(a) * d, p.getZ() + Math.sin(a) * d, p.getY());
            if (at != null && world.clip(new net.minecraft.world.level.ClipContext(at.add(0, e.getEyeHeight(), 0), p.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, e)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) return at;
        }
        return null;
    }

    private void say(List<ServerPlayer> standing, List<EndbornEntity> alive) {
        if (!standing.isEmpty()) Nights.tell(standing, Component.translatable("night.heroesevolved." + (town ? "gone.town" : Nights.dark(Nights.hour(world)) ? "gone" : "gone.dawn")));
    }

    /** They fold away, all of them. */
    void leave() {
        leaving = true;
        List<EndbornEntity> alive = alive();
        if (first && !button && !alive.isEmpty()) {
            // Nobody brought one down: the nearest leaves its button where it stood.
            EndbornEntity near = alive.getFirst();
            for (EndbornEntity e : alive) if (nearest(e.position()) instanceof ServerPlayer p && p.distanceToSqr(e) < near.distanceToSqr(p)) near = e;
            drop(near);
        }
        alive.forEach(EndbornEntity::away);
    }

    /** It is over: the ground is let go of. */
    void ends() { VillageTickets.release(held); }

    /** {@code e} was brought down. */
    void died(EndbornEntity e) { if (first && !button) drop(e); }

    private void drop(EndbornEntity e) {
        button = true;
        ItemEntity item = new ItemEntity(world, e.getX(), e.getY() + .4, e.getZ(), new ItemStack(ModItems.DRIFT_BUTTON.get()));
        item.setUnlimitedLifetime();
        item.setGlowingTag(true);
        world.addFreshEntity(item);
    }

    String describe() {
        BlockPos at = group.getFirst().blockPosition();
        return alive().size() + " of " + count + (town ? " watching a town" : "") + " for " + group.size() + " player(s) near " + at.toShortString() + (leaving ? ", leaving" : "");
    }
}
