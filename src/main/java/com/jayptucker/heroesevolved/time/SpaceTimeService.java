package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.AbilityRanges;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Bounded personal history and selective temporal effects. Never changes the server clock. */
public final class SpaceTimeService {
    public record Anchor(boolean set, String dimension, double x, double y, double z, float yaw, float pitch) {
        public static final Codec<Anchor> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("set").forGetter(Anchor::set), Codec.STRING.fieldOf("dimension").forGetter(Anchor::dimension),
                Codec.DOUBLE.fieldOf("x").forGetter(Anchor::x), Codec.DOUBLE.fieldOf("y").forGetter(Anchor::y),
                Codec.DOUBLE.fieldOf("z").forGetter(Anchor::z), Codec.FLOAT.fieldOf("yaw").forGetter(Anchor::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(Anchor::pitch)).apply(i, Anchor::new));
        public static Anchor empty() { return new Anchor(false, "", 0, 0, 0, 0, 0); }
        public Vec3 position() { return new Vec3(x, y, z); }
        public static Anchor capture(ServerPlayer p) { return new Anchor(true, p.level().dimension().location().toString(), p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()); }
    }

    /**
     * Every Spatial Anchor a traveller has planted, one per world (keyed by the world's id). There was one anchor until
     * December 2026: planting one in the Nether replaced the Overworld's, and the recall refused any other world, so going
     * through a portal read as the destination being wiped (Discord). A save from then holds a single anchor; it is read
     * as that one world's. {@code newest} is the world of the anchor planted last (December 2026): from
     * {@link TimeGeometry#ANCHOR_WORLDS_LEVEL} the recall goes there from any world. Saves from before have none.
     */
    public record Anchors(Map<String, Anchor> worlds, String newest) {
        private static final Codec<Anchors> LISTED = RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(Codec.STRING, Anchor.CODEC).fieldOf("worlds").forGetter(Anchors::worlds),
                Codec.STRING.optionalFieldOf("newest", "").forGetter(Anchors::newest)).apply(i, Anchors::new));
        public static final Codec<Anchors> CODEC = Codec.withAlternative(LISTED, Anchor.CODEC.xmap(Anchors::of,
                anchors -> anchors.worlds.values().stream().findFirst().orElse(Anchor.empty())));
        public Anchors { worlds = Map.copyOf(worlds); newest = newest == null ? "" : newest; }
        public Anchors(Map<String, Anchor> worlds) { this(worlds, ""); }
        public static Anchors empty() { return new Anchors(Map.of()); }
        static Anchors of(Anchor anchor) { return anchor.set() ? new Anchors(Map.of(anchor.dimension(), anchor), anchor.dimension()) : empty(); }
        /** The anchor planted last, in whatever world (empty if none is known). */
        public Anchor latest() { return in(newest); }
        /** The anchor planted in {@code world}, or an empty one. */
        public Anchor in(String world) { return worlds.getOrDefault(world, Anchor.empty()); }
        /** These anchors with {@code anchor} planted in its own world, replacing only the one there. */
        public Anchors with(Anchor anchor) {
            Map<String, Anchor> next = new HashMap<>(worlds);
            next.put(anchor.dimension(), anchor);
            return new Anchors(next, anchor.set() ? anchor.dimension() : newest);
        }
        public boolean any() { return worlds.values().stream().anyMatch(Anchor::set); }
    }

    /** The anchor this player planted in the world they stand in now (empty if none). */
    public static Anchor anchor(ServerPlayer p) {
        return p.getData(ModDataAttachments.SPACE_TIME_ANCHOR).in(p.level().dimension().location().toString());
    }

    /** Keeps {@code anchor} as this player's in its own world; the anchors they planted in other worlds stay. */
    public static void keep(ServerPlayer p, Anchor anchor) {
        p.setData(ModDataAttachments.SPACE_TIME_ANCHOR, p.getData(ModDataAttachments.SPACE_TIME_ANCHOR).with(anchor));
    }
    private record Moment(long tick, Anchor place, float health, int fire) {}
    private record Stasis(ServerPlayer owner, LivingEntity target, Vec3 position, long until) {}
    private static final Map<UUID, Deque<Moment>> HISTORY = new HashMap<>();
    private static final Map<UUID, Stasis> STASIS = new HashMap<>();
    /** Whether Selective Stasis holds anyone: the cheap question {@link TemporalMobTime#anyoneHeld} asks. */
    public static boolean anyStasis() { return !STASIS.isEmpty(); }
    private SpaceTimeService() {}

    /** The configured Fold Space range after the shared ranged-power multiplier. */
    public static int blinkRange(int tier) {
        var config = HeroesEvolvedConfig.COMMON;
        return AbilityRanges.ranged(switch (Math.clamp(tier, 1, 5)) {
            case 1 -> config.timeBlinkLevelOneDistance.get();
            case 2 -> config.timeBlinkLevelTwoDistance.get();
            case 3 -> config.timeBlinkLevelThreeDistance.get();
            case 4 -> config.timeBlinkLevelFourDistance.get();
            default -> config.timeBlinkLevelFiveDistance.get();
        });
    }

    public static boolean awakened(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getKey().equals(ModAbilities.TIME_MANIPULATION_ID) && e.getValue().isUnlocked()).isPresent();
    }
    /**
     * Whether this player's held time still answers them: their own Space-Time, or an empath on a real Echo of it
     * (December 2026: Still World, Between Seconds and Stasis asked {@link #awakened}, so a borrowed field ended the tick
     * after it began). The owner's own extras (Foreknowledge, the way back) still ask {@link #awakened}.
     */
    public static boolean wields(ServerPlayer p) {
        return awakened(p) || com.jayptucker.heroesevolved.mimicry.MimicryService.isBorrowing(p, ModAbilities.TIME_MANIPULATION_ID);
    }
    private static LivingEntity aimed(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, 20, t -> !com.jayptucker.heroesevolved.team.Allies.shielded(p, t)
                && (!(t instanceof ServerPlayer other) || p.getServer().isPvpAllowed() && p.canHarmPlayer(other)));
    }
    public static boolean canUse(AbilityUseContext c, int branch) {
        if (c.player().isPassenger()) return false;
        return switch (branch) {
            case 0 -> aimed(c.player()) != null;
            case 1 -> c.modifierHeld() || c.player().getData(ModDataAttachments.SPACE_TIME_ANCHOR).any();
            case 2 -> personalTarget(c.player()) != null;
            default -> false;
        };
    }
    public static boolean activate(AbilityUseContext c, int branch) {
        boolean done = switch (branch) {
            case 0 -> suspend(c.player(), aimed(c.player()), 60 + c.abilityLevel() * 10);
            case 1 -> c.modifierHeld() ? remember(c.player()) : recall(c.player());
            case 2 -> secondChance(c.player());
            default -> false;
        };
        if (done) com.jayptucker.heroesevolved.progression.MasteryService.markPowerUse(c.player(), ModAbilities.TIME_MANIPULATION_ID);
        return done;
    }
    public static boolean suspend(ServerPlayer p, LivingEntity target, int ticks) {
        if (target == null || !target.isAlive() || target.level() != p.level()) return false;
        ticks = OwnClock.hold(target, ticks);
        if (ticks <= 0) {
            // He is out of it before it closes (Sylar, caught a moment ago): nothing is spent.
            OwnClock.slips(target);
            return message(p, "slips");
        }
        // One target per traveller; replacing it immediately releases the previous target, and its stored blows land.
        Stasis old = STASIS.put(p.getUUID(), new Stasis(p, target, target.position(), now(p) + Math.clamp(ticks, 1, 120)));
        if (old != null && old.target != target) TimeStopService.release(p.getServer(), p.getUUID(), old.target);
        // A cold violet clock closes round them with its hands stopped; the palm that stopped it closes into a fist.
        TimeGeometry.show(p.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.TIME_STASIS, target.position(), target.getEyePosition(), target.getBbHeight(), target);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.TIME_HALT, 14);
        p.serverLevel().playSound(null, target.blockPosition(), ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, .6F, 1.5F);
        cue(p);
        return true;
    }
    private static boolean valid(Stasis s) {
        return s.target.level() == s.owner.level() && s.until > now(s.owner) && s.owner.isAlive() && wields(s.owner);
    }
    /** Who holds this creature in stopped time (Selective Stasis, a Stasis Seal, Moment's Edge), or null. */
    public static java.util.UUID holder(Entity entity) {
        if (!STASIS.isEmpty()) for (Stasis s : STASIS.values()) if (s.target == entity && valid(s)) return s.owner.getUUID();
        return SpaceTimeSkills.holder(entity);
    }
    public static boolean isSuspended(Entity entity) {
        return holder(entity) != null;
    }
    /** Selective Stasis let go early with a snap of the fingers: its stored blows land at once. Free. */
    public static boolean releaseStasis(ServerPlayer p) {
        Stasis s = STASIS.remove(p.getUUID());
        if (s == null) return false;
        TimeStopService.release(p.getServer(), p.getUUID(), s.target);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.TIME_SNAP, 10);
        p.serverLevel().playSound(null, s.target.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, .8F, 1.3F);
        return true;
    }
    /** Lets this one creature out of your Selective Stasis, if it is the one you hold. */
    public static boolean releaseTarget(ServerPlayer p, LivingEntity target) {
        Stasis s = STASIS.get(p.getUUID());
        if (s == null || s.target != target) return false;
        STASIS.remove(p.getUUID());
        TimeStopService.release(p.getServer(), p.getUUID(), target);
        return true;
    }
    public static boolean remember(ServerPlayer p) {
        if (!safe(p, p.position()) || !p.onGround()) return message(p, "anchor_ground");
        keep(p, Anchor.capture(p));
        // A palm pressed to the ground plants a gold clock face there, its hands set to the hour.
        plant(p, p.position());
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.TIME_PLANT, 16);
        cue(p); p.displayClientMessage(Component.translatable(crossesWorlds(p) ? "time.heroesevolved.anchor_set_any" : "time.heroesevolved.anchor_set",
                anchorRange(p)), true);
        TemporalStoryService.reach(p, TemporalStoryService.ANCHOR);
        return true;
    }
    public static boolean recall(ServerPlayer p) {
        Anchor a = anchor(p);
        // From Level 10 the newest anchor calls you, from whatever world it was planted in (December 2026).
        Anchor latest = p.getData(ModDataAttachments.SPACE_TIME_ANCHOR).latest();
        if (crossesWorlds(p) && latest.set()) a = latest;
        if (!a.set()) {
            // Planted in another world: it is still there, waiting for them to come back to that world.
            Anchor elsewhere = p.getData(ModDataAttachments.SPACE_TIME_ANCHOR).worlds().values().stream().filter(Anchor::set).findFirst().orElse(null);
            if (elsewhere == null) return message(p, "anchor_dimension");
            p.displayClientMessage(Component.translatable("time.heroesevolved.anchor_elsewhere", worldName(elsewhere.dimension())), true);
            return false;
        }
        if (!a.dimension().equals(p.level().dimension().location().toString())) return recallAcross(p, a);
        // Fixed budget: no chunk generation and no tickets retained by travel.
        int range = anchorRange(p);
        if (p.position().distanceToSqr(a.position()) > (double) range * range) {
            p.displayClientMessage(Component.translatable("time.heroesevolved.anchor_far", range), true);
            return false;
        }
        warm(p.serverLevel(), a.position());
        if (!safe(p, a.position())) return message(p, "anchor_blocked");
        // Friends beside you come back with you, each in the same place beside you.
        Vec3 from = p.position();
        List<LivingEntity> friends = company(p);
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.TIME_RECALL, 16);
        travel(p, a); TemporalStoryService.reach(p, TemporalStoryService.ANCHOR);
        if (bringAll(p, friends, from, a.position()) > 0) TemporalStoryService.reach(p, TemporalStoryService.RESCUE);
        plant(p, a.position());
        return true;
    }

    /** Whether this player's Spatial Anchor reaches into other worlds: from {@link TimeGeometry#ANCHOR_WORLDS_LEVEL}. */
    public static boolean crossesWorlds(ServerPlayer p) {
        return com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p) >= TimeGeometry.ANCHOR_WORLDS_LEVEL;
    }

    /**
     * Home to an anchor in another world (Level 10 and up, the newest anchor). No distance limit, since worlds don't
     * share one. The mod's own story worlds stay sealed both ways, as they are to Vibe's breaches. Company comes too:
     * each is moved into the anchor's world, then set down beside the traveller as on a recall within one world.
     */
    private static boolean recallAcross(ServerPlayer p, Anchor a) {
        ServerLevel to = p.getServer().getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                net.minecraft.resources.ResourceLocation.parse(a.dimension())));
        if (to == null || !openWorld(p.serverLevel()) || !openWorld(to)
                || com.jayptucker.heroesevolved.time.intro.TimeIntroService.isVisiting(p)) return message(p, "anchor_sealed");
        warm(to, a.position());
        if (!safe(p, to, a.position())) return message(p, "anchor_blocked");
        List<LivingEntity> friends = company(p);
        Vec3 from = p.position();
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.TIME_RECALL, 16);
        AbilityEffects.send(p.serverLevel(), Kind.TEMPORAL_BURST, from, from.add(0, 1, 0), 2);
        p.teleportTo(to, a.x, a.y, a.z, a.yaw, a.pitch);
        p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance();
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
        AbilityEffects.at(p, Kind.TEMPORAL_BURST, 2); cue(p);
        TemporalStoryService.reach(p, TemporalStoryService.ANCHOR);
        List<LivingEntity> moved = new ArrayList<>();
        for (LivingEntity friend : friends) {
            // Across worlds a creature arrives as a new copy of itself (changeDimension returns it), as through Vibe's
            // breaches; a player is moved as the traveller was.
            if (friend instanceof ServerPlayer other) {
                other.teleportTo(to, a.x, a.y, a.z, other.getYRot(), other.getXRot());
                if (other.level() == to) moved.add(other);
            } else if (friend.canChangeDimensions(friend.level(), to)
                    && friend.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(to, a.position(), Vec3.ZERO,
                    friend.getYRot(), friend.getXRot(), net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING)) instanceof LivingEntity there)
                moved.add(there);
        }
        if (bringAll(p, moved, a.position(), a.position()) > 0) TemporalStoryService.reach(p, TemporalStoryService.RESCUE);
        plant(p, a.position());
        return true;
    }

    /** Whether a world may be left or reached by the anchor: any but the mod's own story worlds. */
    static boolean openWorld(ServerLevel level) {
        return !level.dimension().location().getNamespace().equals(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID);
    }

    /**
     * Who a traveller takes along when space folds (Group Teleport) or the anchor calls them home, and who shares their
     * Still World: friends by the shared question (teammates, any player while PvP is off, their own pets), a player
     * crouching to be taken, and, only while touching them, a creature that is no monster (a villager pulled out of
     * danger). Each move once asked its own narrower copy (a teammate or a crouching player, and Fold Space only one,
     * touching), so a friend standing beside you was left behind (Trello).
     */
    public static boolean takes(ServerPlayer p, LivingEntity t) {
        if (t == p || !t.isAlive() || t.isSpectator() || t.isPassenger() || t.level() != p.level() || isSuspended(t)) return false;
        if (friend(p, t)) return t.distanceToSqr(p) <= TimeGeometry.COMPANY_REACH * TimeGeometry.COMPANY_REACH;
        return !(t instanceof net.minecraft.world.entity.player.Player) && !(t instanceof net.minecraft.world.entity.monster.Enemy)
                && t.getBoundingBox().intersects(p.getBoundingBox().inflate(TimeGeometry.COMPANY_TOUCH));
    }

    private static boolean friend(ServerPlayer p, LivingEntity t) {
        // A pet asks by its owner's UUID too: game-test and other mods' fake players aren't in the list getOwner reads.
        return com.jayptucker.heroesevolved.styles.StyleOps.isFriend(p, t) || t instanceof ServerPlayer other && other.isShiftKeyDown()
                || t instanceof net.minecraft.world.entity.OwnableEntity pet && p.getUUID().equals(pet.getOwnerUUID());
    }

    /** Everyone a traveller would take along now: up to three, friends before anyone else, nearest first. */
    public static List<LivingEntity> company(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(TimeGeometry.COMPANY_REACH), t -> takes(p, t))
                .stream().sorted(Comparator.comparing((LivingEntity t) -> !friend(p, t)).thenComparingDouble(t -> t.distanceToSqr(p)))
                .limit(TimeGeometry.COMPANY_MOST).toList();
    }

    /**
     * Brings {@code company} from beside a traveller who left {@code from} to beside them at {@code to}: each where it
     * stood beside them if that is clear, else round them, never inside them or one another. Returns how many came;
     * one with nowhere clear to stand stays behind.
     */
    public static int bringAll(ServerPlayer p, List<LivingEntity> company, Vec3 from, Vec3 to) {
        List<net.minecraft.world.phys.AABB> taken = new ArrayList<>();
        taken.add(p.getBoundingBox());
        int brought = 0;
        for (LivingEntity friend : company) {
            if (!friend.isAlive() || friend.level() != p.level()) continue;
            Vec3 spot = beside(friend, to, friend.position().subtract(from), taken);
            if (spot == null) continue;
            AbilityEffects.send(p.serverLevel(), Kind.TIME_FOLD, friend.position(), spot, .8);
            friend.teleportTo(spot.x, spot.y, spot.z);
            friend.setDeltaMovement(Vec3.ZERO); friend.resetFallDistance(); friend.hurtMarked = true;
            if (friend instanceof ServerPlayer other) other.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(other));
            // Whoever watches is told now, not at the body's next tracker update (up to three ticks for a mob), so it
            // arrives with the traveller and the seam instead of trailing in after them.
            p.serverLevel().getChunkSource().broadcast(friend, new net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket(friend));
            brought++;
        }
        return brought;
    }

    /**
     * Where a companion lands beside a traveller arriving at {@code to}: {@code offset} from them as it stood before,
     * else a ring round them, standing on something where it can (so nobody is left over a drop when there is ground),
     * and clear of everyone already {@code taken}, which it joins.
     */
    static Vec3 beside(LivingEntity friend, Vec3 to, Vec3 offset, List<net.minecraft.world.phys.AABB> taken) {
        Vec3 flat = offset.multiply(1, 0, 1);
        if (flat.lengthSqr() > TimeGeometry.COMPANY_REACH * TimeGeometry.COMPANY_REACH) flat = flat.normalize().scale(TimeGeometry.COMPANY_REACH);
        List<Vec3> spots = new ArrayList<>();
        if (flat.lengthSqr() > .04) spots.add(to.add(flat));
        double start = flat.lengthSqr() > .04 ? Math.atan2(flat.z, flat.x) : 0;
        for (double radius : new double[] {1.2, 2.2}) for (int i = 0; i < 8; i++) {
            double angle = start + i * Math.PI / 4;
            spots.add(to.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
        }
        for (boolean grounded : new boolean[] {true, false}) for (Vec3 spot : spots) {
            var box = friend.getBoundingBox().move(spot.subtract(friend.position()));
            if (taken.stream().anyMatch(box::intersects) || !safe(friend, spot)) continue;
            if (grounded && friend.level().noCollision(friend, box.move(0, -.5, 0))) continue;
            taken.add(box);
            return spot;
        }
        return null;
    }
    /** The anchor's clock face, its hands showing the hour of the day (carried in the piece's scale). */
    private static void plant(ServerPlayer p, Vec3 at) {
        float hour = (p.serverLevel().getDayTime() + 6000) % 24000 / 1000F;
        TimeGeometry.show(p.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.TIME_ANCHOR, at, at.add(0, 1, 0), 1 + hour, null);
    }
    /**
     * Whether a body can arrive at {@code position}: loaded, inside the world and its border, clear of blocks, and in air
     * or water. Lava, any other fluid and fire are refused. Water was refused too until December 2026, so Fold Space did
     * nothing under the sea, where every spot along the aim is water (Discord: "intentional?"); a swimmer folds through it.
     */
    public static boolean safe(Entity entity, Vec3 position) {
        return entity.level() instanceof ServerLevel level && safe(entity, level, position);
    }

    /** {@link #safe(Entity, Vec3)} in a given world: whether {@code entity} could arrive at {@code position} in it. */
    public static boolean safe(Entity entity, ServerLevel level, Vec3 position) {
        if (!Double.isFinite(position.lengthSqr())) return false;
        var box = entity.getBoundingBox().move(position.subtract(entity.position()));
        if (box.minY < level.getMinBuildHeight() || box.maxY >= level.getMaxBuildHeight() || !level.getWorldBorder().isWithinBounds(box)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (!level.hasChunkAt(pos) || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.FIRE)) return false;
            var fluid = level.getFluidState(pos);
            if (!fluid.isEmpty() && !fluid.is(net.minecraft.tags.FluidTags.WATER)) return false;
        }
        return level.noCollision(entity, box);
    }
    /**
     * Loads the chunks round an anchor from disk and holds them a moment through the jump. The anchor was planted on
     * ground someone stood on, so its chunks exist: this loads, never generates. Without it a far anchor's chunk was
     * unloaded, {@link #safe} read that as blocked, and the anchor only worked within a player's view distance
     * (December 2026). The ticket is vanilla's post-teleport one, which lets go by itself after a few ticks.
     */
    static void warm(ServerLevel level, Vec3 at) {
        var chunks = level.getChunkSource();
        // Companions land within a few blocks of the traveller: cover them too.
        int x0 = net.minecraft.core.SectionPos.blockToSectionCoord(at.x - 4), x1 = net.minecraft.core.SectionPos.blockToSectionCoord(at.x + 4);
        int z0 = net.minecraft.core.SectionPos.blockToSectionCoord(at.z - 4), z1 = net.minecraft.core.SectionPos.blockToSectionCoord(at.z + 4);
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                if (!level.getWorldBorder().isWithinBounds(new net.minecraft.world.level.ChunkPos(x, z))) continue;
                chunks.addRegionTicket(net.minecraft.server.level.TicketType.POST_TELEPORT, new net.minecraft.world.level.ChunkPos(x, z), 1, x * 31 + z);
                level.getChunk(x, z);
            }
    }
    public static void travel(ServerPlayer p, Anchor a) {
        Vec3 from = p.position();
        p.teleportTo(p.serverLevel(), a.x, a.y, a.z, a.yaw, a.pitch);
        p.setDeltaMovement(Vec3.ZERO); p.resetFallDistance();
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
        AbilityEffects.send(p.serverLevel(), Kind.TEMPORAL_BURST, from, from.add(0, 1, 0), 2);
        AbilityEffects.at(p, Kind.TEMPORAL_BURST, 2); cue(p);
    }
    /** Every player's last five seconds are kept (25 samples at most): Shared Hour can take a friend back through theirs. */
    public static void record(ServerPlayer p, long tick) {
        if (!p.isAlive() || p.isSpectator()
                || com.jayptucker.heroesevolved.time.intro.TimeIntroService.isVisiting(p)) { HISTORY.remove(p.getUUID()); return; }
        var history = HISTORY.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        history.addLast(new Moment(tick, Anchor.capture(p), p.getHealth(), p.getRemainingFireTicks()));
        while (history.size() > 25 || !history.isEmpty() && history.getFirst().tick < tick - 120) history.removeFirst();
    }
    /** Where a player stood {@code ticksAgo} ago in this world, and the health they had then (Power Amplification's Daphne's run). */
    public record Past(Vec3 position, float health) {}

    public static Past past(ServerPlayer p, int ticksAgo) {
        var history = HISTORY.get(p.getUUID());
        if (history == null || history.isEmpty()) return null;
        long cutoff = now(p) - ticksAgo;
        String here = p.level().dimension().location().toString();
        Moment best = null;
        for (Moment m : history) if (m.tick <= cutoff && m.place.dimension.equals(here)) best = m;
        if (best == null) best = history.stream().filter(m -> m.place.dimension.equals(here)).findFirst().orElse(null);
        return best == null ? null : new Past(best.place.position(), best.health);
    }

    private static Moment personalTarget(ServerPlayer p) {
        var history = HISTORY.get(p.getUUID()); if (history == null || history.isEmpty()) return null;
        long cutoff = now(p) - 100;
        if (history.getLast().tick < now(p) - 5) return null;
        return history.stream().filter(m -> m.tick <= cutoff && m.tick >= cutoff - 5
                && m.place.dimension.equals(p.level().dimension().location().toString())).reduce((a, b) -> b).orElse(null);
    }
    public static boolean secondChance(ServerPlayer p) {
        Moment m = personalTarget(p);
        if (m == null) return message(p, "history");
        if (!safe(p, m.place.position())) return message(p, "anchor_blocked");
        // A hand at the chest turns a crown backward; violet trails run back to then, where rings close in on you.
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.TIME_WIND, 14);
        SpaceTimeSkills.remember(p, TimeGeometry.SECOND_TICKS);
        SpaceTimeSkills.sharedHour(p);
        Vec3 from = p.position(); travel(p, m.place);
        p.setHealth(Math.min(p.getMaxHealth(), Math.max(p.getHealth(), m.health)));
        p.setRemainingFireTicks(Math.min(p.getRemainingFireTicks(), m.fire));
        AbilityEffects.send(p.serverLevel(), Kind.TEMPORAL_REWIND, from, m.place.position(), 5);
        TimeGeometry.show(p.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.TIME_SECOND, m.place.position(), from, 1, p);
        HISTORY.remove(p.getUUID());
        return true;
    }
    /** Shared Hour: one friend back through their own five seconds (where they stood, lost health, fire). */
    static boolean rewindPersonal(ServerPlayer friend) {
        Moment m = personalTarget(friend);
        if (m == null || !safe(friend, m.place.position())) return false;
        Vec3 from = friend.position();
        travel(friend, m.place);
        friend.setHealth(Math.min(friend.getMaxHealth(), Math.max(friend.getHealth(), m.health)));
        friend.setRemainingFireTicks(Math.min(friend.getRemainingFireTicks(), m.fire));
        AbilityEffects.send(friend.serverLevel(), Kind.TEMPORAL_REWIND, from, m.place.position(), 3);
        TimeGeometry.show(friend.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.TIME_SECOND, m.place.position(), from, 1, friend);
        HISTORY.remove(friend.getUUID());
        return true;
    }
    public static void tick(MinecraftServer server) {
        long tick = server.overworld().getGameTime();
        if (tick % 5 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) record(p, tick);
        List<Stasis> ended = new ArrayList<>();
        for (var it = STASIS.values().iterator(); it.hasNext(); ) {
            Stasis s = it.next();
            if (tick >= s.until || !s.target.isAlive() || s.target.isRemoved()
                    || s.target.level() != s.owner.level() || !wields(s.owner) || !PowerRules.canAct(s.owner)) {
                it.remove();
                ended.add(s);
            }
        }
        // Time resumes for each, and every blow it was dealt while stopped lands together (after the loop: a blow can kill).
        for (Stasis s : ended) TimeStopService.release(server, s.owner.getUUID(), s.target);
        if (tick % 10 == 0) for (Stasis s : STASIS.values())
            TimeGeometry.show(s.owner.serverLevel(), com.jayptucker.heroesevolved.styles.Piece.TIME_STASIS, s.target.position(),
                    s.target.getEyePosition(), s.target.getBbHeight(), s.target);
    }
    public static void forget(ServerPlayer p) {
        HISTORY.remove(p.getUUID());
        Stasis own = STASIS.remove(p.getUUID());
        if (own != null && p.getServer() != null) TimeStopService.release(p.getServer(), p.getUUID(), own.target);
        STASIS.values().removeIf(s -> s.target == p);
        SpaceTimeSkills.drop(p);
    }
    public static void clear() { HISTORY.clear(); STASIS.clear(); SpaceTimeSkills.clear(); }
    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
    private static void cue(ServerPlayer p) { p.serverLevel().playSound(null, p.blockPosition(), ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .7F, 1); }
    /** A world's name for a message: the three vanilla ones by name, any other by its id's path. */
    static Component worldName(String id) {
        return switch (id) {
            case "minecraft:overworld" -> Component.translatable("time.heroesevolved.world.overworld");
            case "minecraft:the_nether" -> Component.translatable("time.heroesevolved.world.nether");
            case "minecraft:the_end" -> Component.translatable("time.heroesevolved.world.end");
            default -> Component.literal(id.substring(id.indexOf(':') + 1).replace('_', ' '));
        };
    }
    /** How far this player's Spatial Anchor reaches, by their Power Level ({@link TimeGeometry#anchorRange}). */
    public static int anchorRange(ServerPlayer p) {
        return TimeGeometry.anchorRange(com.jayptucker.heroesevolved.progression.PlayerProgressionService.getPowerLevel(p));
    }

    private static boolean message(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable("time.heroesevolved." + key), true); return false; }
}
