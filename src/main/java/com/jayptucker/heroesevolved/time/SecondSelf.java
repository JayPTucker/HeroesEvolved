package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.TimeGhostPayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Other You (Space-Time, Trello #200; from Power Level 10 since its rework): you press a hand to your chest and tear a second you out
 * of yourself. For half a minute, a whole one from Level 15, there are two of you, both really you: one you are in, and one that works on
 * its own. How the key was pressed says where it comes from ({@link #split(ServerPlayer, int, Press)}): out of you, up from the ground to
 * catch you, on ahead at a run, or from where you were a second ago. Kept down, it is fed: a second off your {@link Dial} keeps it here
 * five more ({@link Fed}). V swaps you into the other body (its place and its health). Shift+V gives it a job by what you look at: a creature to fight, a block to
 * mine (with the tool in your hand: it carries the same one), a place to go, or nothing to follow you. Look at it and
 * Shift+V to call it back early. If the body you are in dies, you live on in the other: the death is cancelled and you
 * wake where it stands. If the other dies, it is gone. When the minute is up it folds back into you, handing over what it
 * mined.
 *
 * <p>The other self is a {@link ShapeDecoy} in its self mode ({@link ShapeDecoy#setupSelf}): your skin, armour and held
 * items, its own health, every hurt passed through {@link #hurt}. Everything here ticks on the server tick and keeps its
 * {@code ServerPlayer}. The split's timings are {@link TimeMotion}'s, which the gesture and {@code TimeArt} also read.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SecondSelf {
    /** The other self is seen sliding out of you from here and stands solid by here (TimeArt's TIME_SPLIT is drawn on these). */
    public static final int TORN = (int) TimeMotion.TORN, SOLID = TORN + 6;
    /** How far to the side of your main hand it steps out. */
    public static final double SIDE = 1.6;
    /** How far an order (Shift+V) points. */
    public static final double REACH = 32;
    /** How long between two swaps, so one press never swaps twice. */
    static final int SWAP_GAP = 10;
    /** Its pace on foot, blocks a tick (a little over a walk), and how often it strikes. */
    static final double WALK = .26;
    static final int STRIKE_EVERY = 12;
    /** How far it reaches with a blow, and with a tool. */
    static final double ARM = 2.6, TOOL_REACH = 4.5;
    /** How far round its post (or round you, when it follows) it answers foes, and how close it keeps to you. */
    static final double GUARD = 8, FOLLOW_GAP = 2.6;
    /** The most blocks one mining order takes, the same kind as the first and touching it. */
    static final int VEIN_MOST = 32;
    /** The most stacks it carries; what else it mines drops at its feet. */
    static final int POCKET_MOST = 36;
    /** A body that can't get closer for this long folds space to where it is going (it is a Space-Time user too). */
    static final int STUCK = 20;
    static final double FOLD_MOST = 24;

    /** What one second off the dial keeps it here for, how often one goes while the key is down, and how much time it can be given in all. */
    static final int FEEDS = 100, FEED_EVERY = 10, FED_MOST = 20 * 120;
    /** Later You: how long nothing hits it. Night Shift: how long it stays, how much it mines or picks, how far a chest can be. */
    static final int KNOWS = 200, NIGHT = 20 * 300, NIGHT_VEIN = 128;
    static final double CHEST = 24, FIELD = 8;
    /** How long after it folds home Rewrite the Moment has it out again, and how far ahead it runs at a sprint. */
    static final int LOOPHOLE = 100;
    static final double AHEAD = 20, DECOY = 16;

    public enum Job { GUARD, FOLLOW, FIGHT, MINE, MOVE, FARM, CARRY }

    private static final class Split {
        final ServerPlayer player;
        final ServerLevel level;
        int lasts;
        final Press how;
        final boolean later, night;
        @Nullable LivingEntity by;
        boolean caught;
        final Vec3 from, side;
        final String ticket;
        int age;
        @Nullable ShapeDecoy body;
        Job job = Job.GUARD;
        Vec3 post;
        @Nullable LivingEntity mark;
        final Deque<BlockPos> vein = new ArrayDeque<>();
        final Set<BlockPos> seen = new HashSet<>();
        @Nullable Block kind;
        @Nullable BlockPos digging;
        float dug;
        int mined, nextStrike, stuck, lastSwap = -1000;
        Vec3 lastAt = Vec3.ZERO;
        final List<ItemStack> pocket = new ArrayList<>();

        Split(ServerPlayer player, int lasts, Vec3 side, Press how) {
            this.how = how;
            later = TimeMoves.has(player, "later_you");
            night = TimeMoves.has(player, "night_shift");
            this.player = player;
            this.level = player.serverLevel();
            this.lasts = lasts;
            this.from = player.position();
            this.side = side;
            this.post = side;
            this.ticket = "second_self:" + player.getUUID();
        }

        boolean standing() { return body != null && body.isAlive() && !body.isRemoved(); }
        int left() { return SOLID + lasts - age; }
    }

    private static final Map<UUID, Split> SPLITS = new HashMap<>();
    private record Home(ServerPlayer player, long at, int lasts) {}
    private static final Map<UUID, Home> HOME = new HashMap<>();

    private SecondSelf() {
    }

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    /** Is this player split in two (or tearing the other self out right now)? */
    public static boolean active(ServerPlayer player) {
        return SPLITS.containsKey(player.getUUID());
    }

    /** The other self, once it stands. */
    public static @Nullable ShapeDecoy other(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        return split != null && split.standing() ? split.body : null;
    }

    /** What the other self is doing. */
    public static @Nullable Job job(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        return split == null ? null : split.job;
    }

    /** Ticks until it folds back (counted from when it stands), or 0. */
    public static int left(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        return split == null ? 0 : Math.max(0, split.left());
    }

    /** What it carries right now (a copy). */
    public static List<ItemStack> pocket(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        return split == null ? List.of() : split.pocket.stream().map(ItemStack::copy).toList();
    }

    /** Where the other self would step out: beside the main hand, else the other side, ahead or behind; null if boxed in. */
    public static @Nullable Vec3 stepOut(ServerPlayer player) {
        float yaw = player.getYRot() * ((float) Math.PI / 180F);
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 main = player.getMainArm() == HumanoidArm.RIGHT ? right : right.scale(-1);
        for (Vec3 way : List.of(main, main.scale(-1), ahead, ahead.scale(-1))) {
            Vec3 spot = player.position().add(way.scale(SIDE));
            if (SpaceTimeService.safe(player, spot) && player.level().noCollision(player, player.getBoundingBox().move(spot.subtract(player.position()))))
                return spot;
        }
        return null;
    }

    public static boolean canSplit(ServerPlayer player) {
        if (active(player) || player.isPassenger() || !player.isAlive() || player.isSpectator()) return false;
        if (stepOut(player) == null) {
            player.displayClientMessage(Component.literal("There's no room beside you for another you."), true);
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------
    // The press
    // ------------------------------------------------------------------

    /** How long it stays for somebody of this Power Level, in seconds: half of what the server gives until 15. */
    public static int seconds(int level) {
        int most = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.timeSecondSelfSeconds.get();
        return level >= 15 ? most : Math.max(1, most / 2);
    }

    /** Tears the other self out: the gesture now, the body standing beside you at {@link #SOLID}. */
    public static boolean split(ServerPlayer player, int seconds) { return split(player, seconds, Press.TAP); }

    /**
     * The same, from wherever this press has it come: beside you, already down there to catch you ({@link Press#AIR}), out of you and on
     * down the road ({@link Press#SPRINT}), or still standing where you were a second ago, taking the blow ({@link Press#DODGE}).
     */
    public static boolean split(ServerPlayer player, int seconds, Press how) {
        if (!canSplit(player)) return false;
        Vec3 side = stepOut(player);
        LivingEntity by = how == Press.DODGE ? TimeMoves.attacker(player, 12) : null;
        if (how == Press.AIR) {
            Vec3 ground = below(player);
            if (ground == null) how = Press.TAP; else { side = ground; StyleMotion.cushion(player, 120); }
        } else if (how == Press.DODGE) {
            SpaceTimeService.Past past = SpaceTimeService.past(player, 20);
            if (past != null && SpaceTimeService.safe(player, past.position())) side = past.position();
        }
        Split split = new Split(player, seconds * 20, side, how);
        if (split.night) split.lasts = NIGHT; else if (split.later) split.lasts = Math.max(20, split.lasts / 2);
        split.by = by;
        // It was standing there all along: no tearing out to wait for.
        if (how == Press.DODGE) split.age = SOLID - 2;
        SPLITS.put(player.getUUID(), split);
        HOME.remove(player.getUUID());
        if (Press.held(player, TimeMoves.Move.OTHER.key)) Casts.start(new Fed(player, false));
        ArmPosePayload.show(player, ArmPose.TIME_SPLIT, (int) TimeMotion.SPLIT_DONE);
        TimeGeometry.show(player.serverLevel(), Piece.TIME_SPLIT, player.position(), side, 1, player);
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_POWER_SELECT,
                SoundSource.PLAYERS, .7F, .6F);
        return true;
    }

    /** Somewhere to stand under somebody in the air, or null. */
    private static @Nullable Vec3 below(ServerPlayer player) {
        Vec3 from = player.position();
        BlockHitResult hit = player.level().clip(new ClipContext(from, from.add(0, -96, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || from.y - hit.getLocation().y < 2.5) return null;
        return SpaceTimeService.safe(player, hit.getLocation()) ? hit.getLocation() : null;
    }

    /** Whether it has only just folded home, so Rewrite the Moment would have it out again (a hidden technique, Loophole). */
    static boolean justFolded(ServerPlayer player) {
        Home home = HOME.get(player.getUUID());
        return home != null && home.player == player && !active(player) && player.level().getGameTime() - home.at <= LOOPHOLE && stepOut(player) != null;
    }
    /** Loophole: it never folded home. It is out again, with all the time it had. */
    static boolean again(ServerPlayer player) {
        Home home = HOME.get(player.getUUID());
        if (home == null || !split(player, 1, Press.TAP)) return false;
        SPLITS.get(player.getUUID()).lasts = home.lasts;
        return true;
    }

    /** Another second of yours, and five more for it. False when the dial is empty or it has all it can hold. */
    static boolean feed(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        if (split == null || split.left() >= FED_MOST || !Dial.DIAL.one(player)) return false;
        split.lasts += FEEDS;
        Vec3 to = split.standing() ? split.body.getBoundingBox().getCenter() : split.side.add(0, 1, 0);
        TimeMoves.show(player, Piece.SECOND_GIVEN, player.position().add(0, 1.3, 0), to, 20, split.body);
        TimeMoves.sound(player, to, SoundEvents.AMETHYST_BLOCK_CHIME, .8F, 1.5F);
        TimeMoves.say(player, "time.heroesevolved.fed", (split.left() + 19) / 20);
        return true;
    }

    /** The key while there are two of you: let go at once it trades your bodies, kept down it feeds the other one. */
    public static void pressed(ServerPlayer player) {
        if (!Press.held(player, TimeMoves.Move.OTHER.key)) swap(player);
        else if (Casts.running(player, Fed.class) == null) Casts.start(new Fed(player, true));
    }
    /** {@code swaps}: whether letting go early trades bodies (not for the press that first tore it out). */
    private static final class Fed extends TimeMoves.Moment {
        final boolean swaps;
        Fed(ServerPlayer player, boolean swaps) { super(player); this.swaps = swaps; }
        @Override protected boolean tick() {
            if (!active(p)) return false;
            if (!Press.held(p, TimeMoves.Move.OTHER.key)) { if (swaps && age <= Press.HOLD) swap(p); return false; }
            if (age < Press.HOLD || !swaps && age < SOLID + 4) return true;
            if (!p.isAlive() || Dial.DIAL.count(p) < 1) { if (swaps && age == Press.HOLD) swap(p); return false; }
            if (!TimeMoves.flagged(p, TimeMoves.FEED)) { TimeMoves.flag(p, TimeMoves.FEED, true); TimeMoves.pose(p, ArmPose.TIME_FEED, 200); }
            return (age - Press.HOLD) % FEED_EVERY != 0 || feed(p);
        }
        @Override protected void end() {
            if (!TimeMoves.flagged(p, TimeMoves.FEED)) return;
            TimeMoves.flag(p, TimeMoves.FEED, false);
            TimeMoves.unpose(p);
        }
    }

    /** V while split: you and the other self trade places (and bodies: its health becomes yours, yours its). */
    public static boolean swap(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        if (split == null || !split.standing() || player.level() != split.level) return false;
        if (split.age - split.lastSwap < SWAP_GAP) return true;
        split.lastSwap = split.age;
        ShapeDecoy body = split.body;
        Vec3 mine = player.position(), theirs = body.position();
        float myYaw = player.getYRot(), myPitch = player.getXRot(), theirYaw = body.getYRot();
        float myHealth = player.getHealth(), theirHealth = body.getHealth();
        player.teleportTo(split.level, theirs.x, theirs.y, theirs.z, theirYaw, myPitch);
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        player.setHealth(Math.min(player.getMaxHealth(), Math.max(1, theirHealth)));
        body.teleportTo(mine.x, mine.y, mine.z);
        body.face(myYaw);
        body.setHealth(Math.max(1, myHealth));
        stopDigging(split);
        split.job = Job.GUARD;
        split.post = mine;
        split.mark = null;
        AbilityEffects.send(split.level, Kind.TIME_FOLD, mine, theirs, 1.0);
        AbilityEffects.send(split.level, Kind.TIME_FOLD, theirs, mine, 1.0);
        ScreenTintPayload.send(player, 0x50FFFFFF, 4, ScreenTintPayload.Style.FLASH);
        split.level.playSound(null, theirs.x, theirs.y, theirs.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .8F, 1.25F);
        TemporalStoryService.reach(player, TemporalStoryService.TRAVEL);
        return true;
    }

    /**
     * Shift+V while split: a job by what you look at. The other self itself: come back now. A foe: fight it. A block your
     * held tool is right for: mine it and the vein it belongs to. Any other block or creature: go there and guard it.
     * Nothing: follow you.
     */
    public static boolean order(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        if (split == null || !split.standing() || player.level() != split.level) return false;
        ShapeDecoy body = split.body;
        Vec3 eye = player.getEyePosition(), end = eye.add(player.getLookAngle().scale(REACH));
        BlockHitResult block = split.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 reach = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult creature = ProjectileUtil.getEntityHitResult(player, eye, reach,
                new AABB(eye, reach).inflate(1), e -> e instanceof LivingEntity l && l.isAlive() && !e.isSpectator(), REACH * REACH);
        ArmPosePayload.show(player, ArmPose.TIME_THROW, 10);
        stopDigging(split);
        split.mark = null;
        if (creature != null && creature.getEntity() == body) {
            foldBack(split, "You call your other self home.");
            return true;
        }
        if (creature != null && creature.getEntity() instanceof LivingEntity target) {
            if (StyleOps.isFoe(player, target) && !split.night) {
                split.job = Job.FIGHT;
                split.mark = target;
                TimeGeometry.showTo(player, Piece.TIME_MARK, target.position(), target.position(), target.getBbHeight(), target);
                say(player, "Your other self goes for " + target.getDisplayName().getString() + ".");
            } else {
                split.job = Job.MOVE;
                split.post = beside(target.position(), body.position());
                TimeGeometry.showTo(player, Piece.TIME_ANCHOR, split.post, split.post, 1, null);
                say(player, "Your other self goes to " + target.getDisplayName().getString() + ".");
            }
            return true;
        }
        if (block.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            BlockState state = split.level.getBlockState(pos);
            ItemStack tool = player.getMainHandItem();
            if (split.night && state.getBlock() instanceof CropBlock) {
                split.job = Job.FARM;
                split.post = Vec3.atBottomCenterOf(pos);
                split.mined = 0;
                say(player, "Your other self sets to the field.");
                return true;
            }
            if (!state.isAir() && state.getDestroySpeed(split.level, pos) >= 0 && suits(tool, state)) {
                split.job = Job.MINE;
                split.kind = state.getBlock();
                split.vein.clear();
                split.seen.clear();
                split.vein.add(pos);
                split.seen.add(pos);
                split.mined = 0;
                TimeGeometry.showTo(player, Piece.TIME_ANCHOR, Vec3.atBottomCenterOf(pos.above()), Vec3.atCenterOf(pos), 1, null);
                say(player, "Your other self sets to mining " + state.getBlock().getName().getString() + ".");
                return true;
            }
            split.job = Job.MOVE;
            split.post = Vec3.atBottomCenterOf(block.getDirection() == net.minecraft.core.Direction.UP ? pos.above() : block.getBlockPos().relative(block.getDirection()));
            TimeGeometry.showTo(player, Piece.TIME_ANCHOR, split.post, split.post, 1, null);
            say(player, "Your other self heads over there.");
            return true;
        }
        split.job = Job.FOLLOW;
        say(player, "Your other self falls in beside you.");
        return true;
    }

    /** Whether the held tool is the right one for this block (a pickaxe on stone, an axe on wood): the other self mines it. */
    static boolean suits(ItemStack tool, BlockState state) {
        return !tool.isEmpty() && (tool.isCorrectToolForDrops(state) || tool.getDestroySpeed(state) > 1.0F);
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void serverTick(ServerTickEvent.Post event) {
        if (SPLITS.isEmpty()) return;
        // A blow struck here can kill a player and end their split mid-walk: skip anything already gone.
        for (Split split : List.copyOf(SPLITS.values()))
            if (SPLITS.get(split.player.getUUID()) == split) tick(split);
    }

    private static void tick(Split split) {
        ServerPlayer player = split.player;
        split.age++;
        if (player.isRemoved() || player.level() != split.level) {
            foldBack(split, player.isRemoved() ? null : "Your other self folds back into you as you cross over.");
            return;
        }
        if (!player.isAlive()) {
            // A death the other self could not take (the void, /kill): it is gone with you.
            end(split, true);
            return;
        }
        if (split.age < SOLID) {
            if (split.age >= TORN) {
                // The other self slides out of you, seen through, before it stands solid.
                float k = (split.age - TORN + 1) / (float) (SOLID - TORN);
                float eased = 1 - (1 - k) * (1 - k);
                Vec3 at = split.from.lerp(split.side, eased);
                TimeGhostPayload.echo(player, at, player.yBodyRot, 6, 0);
            }
            return;
        }
        if (split.age == SOLID) {
            stand(split);
            return;
        }
        if (!split.standing()) {
            otherDied(split);
            return;
        }
        ShapeDecoy body = split.body;
        VillageTickets.hold(split.level, body.blockPosition(), split.ticket, VillageTickets.SPOT);
        if (split.left() <= 0) {
            foldBack(split, null);
            return;
        }
        if (split.left() == 200 || split.left() == 60)
            say(player, "Your other self has " + split.left() / 20 + " seconds left.");
        if (split.age % 20 == 0)
            TimeGeometry.showTo(player, Piece.TIME_OTHER, body.position(), body.position(), Math.max(.05F, split.left() / (float) split.lasts), body);
        switch (split.job) {
            case GUARD -> guard(split, split.post, split.post);
            case FOLLOW -> guard(split, beside(player.position(), body.position()), player.position());
            case FIGHT -> fight(split);
            case MOVE -> {
                if (walk(split, split.post, WALK) < .6) split.job = Job.GUARD;
            }
            case MINE -> mine(split);
            case FARM -> farm(split);
            case CARRY -> carry(split);
        }
        // It got there first, and it has its arms out.
        if (split.how == Press.AIR && !split.caught && (player.onGround() || player.fallDistance > 0 && player.getY() - body.getY() < 3 && player.distanceToSqr(body) < 9)) {
            split.caught = true;
            StyleMotion.cushion(player, 20);
            body.swing(InteractionHand.MAIN_HAND);
            TimeMoves.show(player, Piece.SECOND_SPENT, body.position().add(0, 1.6, 0), player.position(), 1, body);
        }
        body.runToward(Vec3.ZERO);
    }

    /** The other self stands solid where it slid to, turned to look at you, with your health. */
    private static void stand(Split split) {
        ServerPlayer player = split.player;
        ShapeDecoy body = ModEntities.SHAPE_DECOY.get().create(split.level);
        if (body == null || !SpaceTimeService.safe(player, split.side)) {
            say(player, "The other you couldn't find its feet.");
            end(split, false);
            return;
        }
        body.moveTo(split.side.x, split.side.y, split.side.z, player.getYRot(), 0);
        body.setupSelf(player, (source, amount) -> hurt(split, source, amount));
        float[] face = TimeGeometry.facing(split.side, player);
        body.face(face[0]);
        split.level.addFreshEntity(body);
        split.body = body;
        split.post = split.side;
        split.lastAt = split.side;
        AbilityEffects.send(split.level, Kind.TIME_REWIND_ARRIVE, split.side, split.side.add(0, 1, 0), 1.2);
        split.level.playSound(null, split.side.x, split.side.y, split.side.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .9F, .7F);
        com.jayptucker.heroesevolved.progression.MasteryService.markPowerUse(player,
                com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID);
        say(player, "There are two of you. Tap The Other You to swap, hold it to feed the other a second, Shift for a job.");
        if (split.how == Press.SPRINT) {
            // It keeps running, and whoever was after you goes after the one that is running.
            Vec3 way = StyleHits.level(player);
            split.job = Job.MOVE;
            split.post = split.side.add(way.scale(AHEAD));
            for (Mob mob : split.level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(DECOY), m -> m.getTarget() == player)) angry(mob, body);
        } else if (split.how == Press.DODGE && split.by != null && split.by.isAlive()) {
            split.job = split.night ? Job.GUARD : Job.FIGHT;
            split.mark = split.by;
            if (split.by instanceof Mob mob) angry(mob, body);
        }
    }

    /** Turns a creature on the other self, unless it is one that chooses for itself (a boss, but never a copy of one). */
    private static void angry(Mob mob, ShapeDecoy body) {
        if (com.jayptucker.heroesevolved.expansion.Signatures.boss(mob) && !com.jayptucker.heroesevolved.endgame.SylarCopies.is(mob)) return;
        mob.setTarget(body);
        if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED))
            mob.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, body);
    }

    /** Night Shift, in a field: every ripe thing within {@link #FIELD} blocks is picked and put back in the ground, for as long as it is here. */
    private static void farm(Split split) {
        ShapeDecoy body = split.body;
        ServerLevel level = split.level;
        if (split.digging == null) {
            if (split.age % 10 != 0) return;
            BlockPos at = BlockPos.containing(split.post), best = null;
            for (BlockPos pos : BlockPos.betweenClosed(at.offset((int) -FIELD, -1, (int) -FIELD), at.offset((int) FIELD, 1, (int) FIELD)))
                if (level.hasChunkAt(pos) && level.getBlockState(pos).getBlock() instanceof CropBlock crop && crop.isMaxAge(level.getBlockState(pos))
                        && (best == null || pos.distToCenterSqr(body.position()) < best.distToCenterSqr(body.position()))) best = pos.immutable();
            if (best == null) { if (!split.pocket.isEmpty()) split.job = Job.CARRY; return; }
            split.digging = best;
        }
        BlockPos pos = split.digging;
        if (walk(split, Vec3.atBottomCenterOf(pos), WALK) > 1.8) return;
        split.digging = null;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state) || !WorldMutationPolicy.canEdit(split.player, level, pos)) return;
        body.swing(InteractionHand.MAIN_HAND, true);
        Item seed = crop.getCloneItemStack(level, pos, state).getItem();
        boolean sown = false;
        for (ItemStack drop : Block.getDrops(state, level, pos, null, split.player, split.player.getMainHandItem())) {
            if (!sown && drop.is(seed)) { drop.shrink(1); sown = true; }
            if (!drop.isEmpty()) pocket(split, drop);
        }
        level.levelEvent(2001, pos, Block.getId(state));
        level.setBlock(pos, sown ? crop.getStateForAge(0) : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        if (++split.mined % NIGHT_VEIN == 0) split.job = Job.CARRY;
    }

    /** Night Shift: everything it has goes in the nearest chest (or anything that holds things) within {@link #CHEST} blocks, or waits for you. */
    private static void carry(Split split) {
        ShapeDecoy body = split.body;
        ServerLevel level = split.level;
        if (split.digging == null) {
            BlockPos best = null;
            for (var chunk : net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(body.blockPosition()), 2).toList()) {
                var loaded = level.getChunkSource().getChunkNow(chunk.x, chunk.z);
                if (loaded != null) for (var entry : loaded.getBlockEntities().entrySet())
                    if (entry.getValue() instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity && WorldMutationPolicy.mayUse(split.player, level, entry.getKey())
                            && entry.getKey().distToCenterSqr(body.position()) < CHEST * CHEST
                            && (best == null || entry.getKey().distToCenterSqr(body.position()) < best.distToCenterSqr(body.position()))) best = entry.getKey();
            }
            if (best == null) { split.job = Job.GUARD; split.post = body.position(); return; }
            split.digging = best;
        }
        if (walk(split, standBy(split, split.digging), WALK) > 1.6 && body.position().distanceToSqr(Vec3.atCenterOf(split.digging)) > 9) return;
        var chest = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, split.digging, null);
        split.digging = null;
        int put = 0;
        if (chest != null) for (var it = split.pocket.listIterator(); it.hasNext(); ) {
            ItemStack stack = it.next(), left = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(chest, stack.copy(), false);
            put += stack.getCount() - left.getCount();
            if (left.isEmpty()) it.remove(); else it.set(left);
        }
        body.swing(InteractionHand.MAIN_HAND, true);
        if (put > 0) say(split.player, "Your other self puts " + put + " away in the chest.");
        split.job = level.getBlockState(BlockPos.containing(split.post)).getBlock() instanceof CropBlock && put > 0 ? Job.FARM : Job.GUARD;
        if (split.job == Job.GUARD) split.post = body.position();
    }

    /** Holds a spot, answering any foe that comes near it (or near you, when it follows); back to the spot after. */
    private static void guard(Split split, Vec3 spot, Vec3 watch) {
        ShapeDecoy body = split.body;
        if (split.mark != null && !fightable(split, split.mark, watch, GUARD + 4)) split.mark = null;
        if (split.mark == null && !split.night && split.age % 10 == 0) split.mark = nearestFoe(split, watch, GUARD);
        if (split.mark != null) {
            strikeAt(split, split.mark);
            return;
        }
        if (body.position().distanceToSqr(spot) > 1.5 * 1.5) walk(split, spot, WALK);
        else if (split.age % 20 == 0) {
            float[] face = TimeGeometry.facing(body.position(), split.player);
            body.face(face[0]);
        }
    }

    /** Goes for its mark; once it falls, takes the nearest foe close by, or holds where it is. */
    private static void fight(Split split) {
        ShapeDecoy body = split.body;
        if (split.mark == null || !fightable(split, split.mark, body.position(), REACH)) {
            split.mark = nearestFoe(split, body.position(), GUARD);
            if (split.mark == null) {
                split.job = Job.GUARD;
                split.post = body.position();
                return;
            }
        }
        strikeAt(split, split.mark);
    }

    /** Walks into reach of {@code mark} and strikes it with your weapon's weight, every {@link #STRIKE_EVERY} ticks. */
    private static void strikeAt(Split split, LivingEntity mark) {
        ShapeDecoy body = split.body;
        double reach = mark.getBbWidth() / 2 + ARM - .6;
        Vec3 to = mark.position().subtract(body.position()).multiply(1, 0, 1);
        double flat = to.length();
        if (flat > reach) walk(split, mark.position().subtract(to.normalize().scale(Math.min(flat, reach - .3))), WALK * 1.15);
        flat = Math.sqrt(mark.position().subtract(body.position()).horizontalDistanceSqr());
        if (split.age < split.nextStrike || flat > reach + .4 || Math.abs(mark.getY() - body.getY()) > 2.5) return;
        float[] face = TimeGeometry.facing(body.position(), mark);
        body.face(face[0]);
        body.swing(InteractionHand.MAIN_HAND, true);
        float damage = (float) split.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        StyleOps.hurt(split.player, mark, damage);
        // The blow is yours (your kill, your loot); the anger is the other self's.
        mark.setLastHurtByMob(body);
        if (mark instanceof Mob mob) angry(mob, body);
        split.level.playSound(null, mark.getX(), mark.getY(), mark.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, .7F, 1);
        split.nextStrike = split.age + STRIKE_EVERY;
    }

    /** Works through the vein: walks into reach of the next block, digs at your tool's pace, and pockets what it drops. */
    private static void mine(Split split) {
        ShapeDecoy body = split.body;
        ServerPlayer player = split.player;
        ServerLevel level = split.level;
        if (split.digging == null) {
            while (!split.vein.isEmpty()) {
                BlockPos next = split.vein.peekFirst();
                if (level.hasChunkAt(next) && level.getBlockState(next).is(split.kind)) break;
                split.vein.removeFirst();
            }
            if (split.vein.isEmpty() || split.mined >= (split.night ? NIGHT_VEIN : VEIN_MOST)) {
                split.job = split.night && !split.pocket.isEmpty() ? Job.CARRY : Job.GUARD;
                split.post = body.position();
                say(player, "Your other self has mined " + split.mined + (split.mined == 1 ? " block." : " blocks."));
                return;
            }
            split.digging = split.vein.peekFirst();
            split.dug = 0;
        }
        BlockPos pos = split.digging;
        Vec3 middle = Vec3.atCenterOf(pos);
        if (body.getEyePosition().distanceTo(middle) > TOOL_REACH) {
            walk(split, standBy(split, pos), WALK);
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(split.kind)) {
            stopDigging(split);
            return;
        }
        Vec3 d = middle.subtract(body.getEyePosition());
        body.face((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        if (split.age % 5 == 0) body.swing(InteractionHand.MAIN_HAND, true);
        ItemStack tool = player.getMainHandItem();
        split.dug += pace(player, tool, state, level, pos);
        level.destroyBlockProgress(body.getId(), pos, Math.min(9, (int) (split.dug * 10)));
        if (split.dug < 1) return;
        split.vein.removeFirst();
        split.digging = null;
        level.destroyBlockProgress(body.getId(), pos, -1);
        // The real break, and only here: the protections answer (WorldMutationPolicy posts the BreakEvent).
        if (!WorldMutationPolicy.canEdit(player, level, pos)) {
            say(player, "Your other self can't break that here.");
            return;
        }
        List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, tool);
        level.destroyBlock(pos, false, body);
        for (ItemStack drop : drops) pocket(split, drop);
        if (tool.isDamageableItem() && suits(tool, state)) tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        split.mined++;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            BlockPos at = near.immutable();
            if (split.seen.size() < (split.night ? NIGHT_VEIN : VEIN_MOST) * 4 && split.seen.add(at) && level.hasChunkAt(at) && level.getBlockState(at).is(split.kind))
                split.vein.addLast(at);
        }
    }

    /** How much of a block one tick of digging takes off, as vanilla counts it, with your tool and its enchantments. */
    static float pace(ServerPlayer player, ItemStack tool, BlockState state, ServerLevel level, BlockPos pos) {
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0) return 0;
        if (hardness == 0) return 1;
        float speed = tool.isEmpty() ? 1 : tool.getDestroySpeed(state);
        if (speed > 1) speed += (float) player.getAttributeValue(Attributes.MINING_EFFICIENCY);
        boolean harvests = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        return speed / hardness / (harvests ? 30 : 100);
    }

    /** Somewhere to stand within reach of a block: the open side nearest the other self, else just walk at it. */
    private static Vec3 standBy(Split split, BlockPos pos) {
        ShapeDecoy body = split.body;
        Vec3 best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 1, 2))) {
            Vec3 spot = Vec3.atBottomCenterOf(near);
            if (spot.add(0, body.getEyeHeight(), 0).distanceTo(Vec3.atCenterOf(pos)) > TOOL_REACH - .3) continue;
            if (!split.level.getBlockState(near.below()).isFaceSturdy(split.level, near.below(), net.minecraft.core.Direction.UP)) continue;
            if (!SpaceTimeService.safe(body, spot) || !split.level.noCollision(body, body.getBoundingBox().move(spot.subtract(body.position()))))
                continue;
            double dist = spot.distanceToSqr(body.position());
            if (dist < bestD) { best = spot; bestD = dist; }
        }
        return best != null ? best : Vec3.atBottomCenterOf(pos);
    }

    private static void stopDigging(Split split) {
        if (split.digging != null && split.body != null) split.level.destroyBlockProgress(split.body.getId(), split.digging, -1);
        split.digging = null;
        split.dug = 0;
    }

    /**
     * A step toward {@code goal} at {@code speed}; returns how far it still is. A body that gets no closer for
     * {@link #STUCK} ticks folds space to beside the goal, when there is room there.
     */
    private static double walk(Split split, Vec3 goal, double speed) {
        ShapeDecoy body = split.body;
        Vec3 at = body.position(), want = goal.subtract(at).multiply(1, 0, 1);
        double d = want.length();
        if (d < .05) return goal.distanceTo(at);
        body.runToward(want.scale(Math.min(speed, d) / d));
        Vec3 now = body.position();
        split.stuck = now.distanceToSqr(split.lastAt) < .0004 && d > 1 ? split.stuck + 1 : 0;
        split.lastAt = now;
        if (split.stuck >= STUCK && goal.distanceTo(now) <= FOLD_MOST) {
            split.stuck = 0;
            for (Vec3 spot : List.of(goal, goal.add(0, 1, 0), goal.add(1, 0, 0), goal.add(-1, 0, 0), goal.add(0, 0, 1), goal.add(0, 0, -1))) {
                if (!SpaceTimeService.safe(body, spot) || !split.level.noCollision(body, body.getBoundingBox().move(spot.subtract(now)))) continue;
                body.teleportTo(spot.x, spot.y, spot.z);
                AbilityEffects.send(split.level, Kind.TIME_FOLD, now, spot, .8);
                split.level.playSound(null, spot.x, spot.y, spot.z, ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .5F, 1.3F);
                break;
            }
        }
        return goal.distanceTo(body.position());
    }

    /** A spot a little short of {@code target}, on the side {@code from} comes from. */
    private static Vec3 beside(Vec3 target, Vec3 from) {
        Vec3 back = from.subtract(target).multiply(1, 0, 1);
        back = back.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : back.normalize();
        return target.add(back.scale(FOLLOW_GAP));
    }

    // ------------------------------------------------------------------
    // Foes
    // ------------------------------------------------------------------

    private static @Nullable LivingEntity nearestFoe(Split split, Vec3 around, double radius) {
        LivingEntity best = null;
        double bestD = Double.MAX_VALUE;
        for (LivingEntity e : StyleOps.foes(split.player, around, radius)) {
            if (!fightable(split, e, around, radius)) continue;
            double d = e.distanceToSqr(split.body);
            if (d < bestD) { best = e; bestD = d; }
        }
        return best;
    }

    /**
     * A foe worth a blow: alive, near enough, not one of anyone's copies, and an enemy rather than a cow nearby (a
     * monster, something hunting you, a friend or the other self, or whoever you fought lately). As Between Heartbeats.
     */
    private static boolean fightable(Split split, LivingEntity e, Vec3 around, double radius) {
        ServerPlayer player = split.player;
        if (!e.isAlive() || e.isRemoved() || e.level() != split.level || e instanceof ShapeDecoy || e == player) return false;
        if (e.position().distanceToSqr(around) > radius * radius || !StyleOps.isFoe(player, e)) return false;
        if (e == split.mark && split.job == Job.FIGHT) return true;
        if (e instanceof net.minecraft.world.entity.monster.Enemy) return true;
        if (e instanceof Mob mob && mob.getTarget() != null
                && (mob.getTarget() == split.body || StyleOps.isFriend(player, mob.getTarget()))) return true;
        if (e == player.getLastHurtByMob() && player.tickCount - player.getLastHurtByMobTimestamp() < 200) return true;
        return e == player.getLastHurtMob() && player.tickCount - player.getLastHurtMobTimestamp() < 200;
    }

    // ------------------------------------------------------------------
    // Hurts and deaths
    // ------------------------------------------------------------------

    /** A hurt on the other self: your own blows pass through it; anything else lands, through your armour. */
    private static boolean hurt(Split split, DamageSource source, float amount) {
        ShapeDecoy body = split.body;
        ServerPlayer player = split.player;
        if (body == null || !body.isAlive()) return false;
        if (source.getEntity() == player || source.getDirectEntity() == player) return false;
        // Later You: it has seen this already.
        if (split.later && split.age < SOLID + KNOWS && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (split.age % 4 == 0) TimeGhostPayload.echo(player, body.position().add(body.getRandom().nextDouble() - .5, 0, body.getRandom().nextDouble() - .5), body.yBodyRot, 8, 0);
            return false;
        }
        float taken = amount;
        if (!source.is(DamageTypeTags.BYPASSES_ARMOR))
            taken = CombatRules.getDamageAfterAbsorb(body, amount, source, player.getArmorValue(),
                    (float) player.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        boolean landed = body.takeHit(source, taken);
        // It answers whoever struck it, unless it is busy with a job you gave it.
        if (landed && source.getEntity() instanceof LivingEntity by && by != player && StyleOps.isFoe(player, by)
                && !split.night && (split.job == Job.GUARD || split.job == Job.FOLLOW)) split.mark = by;
        return landed;
    }

    /**
     * The body you are in is dying while the other stands: you live on in the other. The death is cancelled, you wake
     * where it stands with its health, and the body that died is gone. Deaths nothing survives (the void, /kill) stay.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void dying(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Split split = SPLITS.get(player.getUUID());
        if (split == null || !split.standing() || player.level() != split.level
                || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        ShapeDecoy body = split.body;
        Vec3 died = player.position(), to = body.position();
        float yaw = player.yBodyRot;
        player.teleportTo(split.level, to.x, to.y, to.z, body.getYRot(), player.getXRot());
        player.setHealth(Math.max(1, body.getHealth()));
        player.clearFire();
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        for (MobEffectInstance effect : List.copyOf(player.getActiveEffects()))
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) player.removeEffect(effect.getEffect());
        TimeGhostPayload.echo(player, died, yaw, 30, 0);
        AbilityEffects.send(split.level, Kind.TIME_FOLD, died, to, 1.2);
        ScreenTintPayload.send(player, 0x70FFFFFF, 6, ScreenTintPayload.Style.FLASH);
        split.level.playSound(null, to.x, to.y, to.z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, .5F, 1.4F);
        player.sendSystemMessage(Component.literal("That you is gone. You go on as the other.").withStyle(ChatFormatting.GOLD));
        TemporalStoryService.reach(player, TemporalStoryService.TRAVEL);
        // You are in the body that stood; it is not a second self any more.
        hand(split);
        forget(split);
        body.discard();
    }

    /** The other self died (or was removed): it is gone, and what it carried falls where it fell. */
    private static void otherDied(Split split) {
        ShapeDecoy body = split.body;
        Vec3 at = body != null ? body.position() : split.side;
        for (ItemStack stack : split.pocket)
            net.minecraft.world.Containers.dropItemStack(split.level, at.x, at.y + .5, at.z, stack);
        split.pocket.clear();
        TimeGhostPayload.echo(split.player, at, body != null ? body.yBodyRot : split.player.yBodyRot, 30, 0);
        AbilityEffects.send(split.level, Kind.TIME_REWIND_ARRIVE, at, at.add(0, 1, 0), .8);
        say(split.player, "Your other self is gone.");
        end(split, false);
    }

    // ------------------------------------------------------------------
    // Endings
    // ------------------------------------------------------------------

    /** The other self folds back into you: a fold from it to you, and what it mined is handed over. */
    private static void foldBack(Split split, @Nullable String why) {
        ShapeDecoy body = split.body;
        ServerPlayer player = split.player;
        if (body != null && body.isAlive() && !player.isRemoved()) {
            AbilityEffects.send(split.level, Kind.TIME_FOLD, body.position(), player.position(), 1.0);
            TimeGhostPayload.echo(player, body.position(), body.yBodyRot, 12, 0);
            split.level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .7F, .8F);
        }
        String handed = hand(split);
        if (!player.isRemoved() && player.isAlive() && split.age > SOLID) HOME.put(player.getUUID(), new Home(player, player.level().getGameTime(), split.lasts));
        if (!player.isRemoved()) {
            String line = why != null ? why : "Your other self folds back into you.";
            say(player, handed.isEmpty() ? line : line + " It hands you " + handed + ".");
        }
        end(split, false);
    }

    /** Ends the split now, without a word: the body gone, the chunk let go. {@code spill} drops what it carried. */
    private static void end(Split split, boolean spill) {
        if (spill && split.body != null) {
            Vec3 at = split.body.position();
            for (ItemStack stack : split.pocket)
                net.minecraft.world.Containers.dropItemStack(split.level, at.x, at.y + .5, at.z, stack);
            split.pocket.clear();
        } else if (!split.pocket.isEmpty() && !split.player.isRemoved()) hand(split);
        if (split.body != null) {
            stopDigging(split);
            forgetTargets(split);
            if (!split.body.isRemoved()) split.body.discard();
        }
        forget(split);
    }

    private static void forget(Split split) {
        VillageTickets.release(split.ticket);
        SPLITS.remove(split.player.getUUID());
    }

    /** Anything still angry at the other self forgets it. */
    private static void forgetTargets(Split split) {
        ShapeDecoy body = split.body;
        for (Mob mob : split.level.getEntitiesOfClass(Mob.class, body.getBoundingBox().inflate(REACH), m -> m.getTarget() == body)) {
            mob.setTarget(null);
            if (mob.getBrain().checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED))
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }

    /** Puts a mined stack in the pocket, merging where it can; past {@link #POCKET_MOST} stacks it drops at its feet. */
    private static void pocket(Split split, ItemStack stack) {
        for (ItemStack held : split.pocket) {
            if (stack.isEmpty()) return;
            if (ItemStack.isSameItemSameComponents(held, stack) && held.getCount() < held.getMaxStackSize()) {
                int moved = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
                held.grow(moved);
                stack.shrink(moved);
            }
        }
        if (stack.isEmpty()) return;
        if (split.pocket.size() < POCKET_MOST) split.pocket.add(stack.copy());
        else net.minecraft.world.Containers.dropItemStack(split.level, split.body.getX(), split.body.getY() + .5, split.body.getZ(), stack);
    }

    /** Hands everything in the pocket to you (what won't fit drops at your feet); returns what it was, in words. */
    private static String hand(Split split) {
        if (split.pocket.isEmpty()) return "";
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (ItemStack stack : split.pocket) {
            counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            ItemStack give = stack.copy();
            if (!split.player.getInventory().add(give) && !give.isEmpty()) split.player.drop(give, false);
        }
        split.pocket.clear();
        List<String> parts = new ArrayList<>();
        counts.forEach((item, n) -> parts.add(n + " " + item.getDescription().getString()));
        if (parts.size() > 4) {
            int more = parts.size() - 3;
            parts.subList(3, parts.size()).clear();
            parts.add(more + " more kinds");
        }
        return parts.size() == 1 ? parts.getFirst() : String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.getLast();
    }

    private static void say(ServerPlayer player, String line) {
        player.displayClientMessage(Component.literal(line).withStyle(ChatFormatting.GOLD), true);
    }

    // ------------------------------------------------------------------
    // Outside endings
    // ------------------------------------------------------------------

    /** Ends a player's split at once (an admin's stop, the power taken away): the other self folds back. */
    public static boolean stop(ServerPlayer player) {
        Split split = SPLITS.get(player.getUUID());
        if (split == null) return false;
        foldBack(split, null);
        return true;
    }

    /** Ends every split on the server (the admin console's cancel with no player chosen); how many folded back. */
    public static int stopAll() {
        int ended = 0;
        for (Split split : List.copyOf(SPLITS.values()))
            if (SPLITS.get(split.player.getUUID()) == split) {
                foldBack(split, null);
                ended++;
            }
        return ended;
    }

    /** How many players are split right now (for the admin console). */
    public static int count() {
        return SPLITS.size();
    }

    /** One line per split for the admin console and {@code /heroesevolved otherself list}. */
    public static String status() {
        if (SPLITS.isEmpty()) return "Nobody is split in two.";
        StringBuilder out = new StringBuilder(SPLITS.size() + " player(s) split in two:");
        for (Split split : SPLITS.values()) {
            out.append(' ').append(split.player.getName().getString()).append(" (");
            if (!split.standing()) out.append("tearing out");
            else out.append(split.job.name().toLowerCase(java.util.Locale.ROOT)).append(" at ")
                    .append(split.body.blockPosition().toShortString()).append(", ").append(Math.max(0, split.left() / 20))
                    .append(" s left, ").append(split.pocket.stream().mapToInt(ItemStack::getCount).sum()).append(" item(s) mined");
            out.append(");");
        }
        out.setLength(out.length() - 1);
        return out.append('.').toString();
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stop(player);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        for (Split split : List.copyOf(SPLITS.values())) end(split, false);
        SPLITS.clear(); HOME.clear();
    }
}
