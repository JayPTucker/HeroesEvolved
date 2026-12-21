package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.gifted.GiftNames;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk.Outcome;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * The sightings themselves ({@link SylarStalk} decides when and which). One runs at a time, for one player. Sylar stands
 * somewhere as an actor who cannot be hurt, watching them, his watch ticking (heard only close), a glint of brass at his
 * eye (drawn by {@code SylarArt.drawLive}); and every sighting can be caught:
 * <ul>
 *     <li>by looking straight at him for long enough (from far off, a spyglass shortens it; not in the third act);</li>
 *     <li>by striking him, touching him, moving him (a telekinetic hold), reading him (a telepath or Read the Vibe,
 *     {@code ShapeshiftSuspicion.read}) or a Dampener round;</li>
 *     <li>and some by what they are: the real friend standing near you, walking right up to him.</li>
 * </ul>
 * Caught, he says a word and folds away ({@link Outcome#SPOTTED}); left alone until the end, he has studied you
 * ({@link Outcome#STUDIED}). Nothing in a sighting can kill you: the held creeper's blast breaks no blocks and is
 * telegraphed, and nothing else hurts at all.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarSightings {
    /** How long each kind runs before he has seen enough. */
    public static final int WATCHER_TICKS = 1200, ANIMAL_TICKS = 1800, WHISPER_TICKS = 500, FRIEND_TICKS = 1500,
            HAUNTING_TICKS = 900, STOP_TICKS = 50, STOPPED_TICKS = 110, FLY_TICKS = 80, FLYOVER_TICKS = 480, CREEPER_FUSE_AT = 60,
            FOLLOW_TICKS = 1200, ULTIMATUM_TICKS = 1200;
    /** The held creeper's fuse: its warning ring's own life, so the ring closes as it goes off. */
    public static final int CREEPER_FUSE = Piece.SYLAR_HURL_MARK.ticks;
    public static final float CREEPER_RADIUS = 3.5F, CREEPER_POWER = 2.5F;
    /** How long a gaze must hold: far off (a spyglass shortens it), and up close. */
    public static final int GAZE_FAR = 15, GAZE_SCOPED = 6, GAZE_NEAR = 10, GAZE_ANIMAL = 30;
    /** How near you may come before he is caught: the watcher, the animal's stare, the friend, a touch. */
    public static final double WATCHER_NEAR = 24, ANIMAL_STARE = 4, FRIEND_REAL = 24, TOUCH = 1.8, FOLLOW_STRAY = 40;
    /** From his word to the fold, once it's over. */
    public static final int BEAT = 30;
    public static final String HELD_TAG = HeroesEvolved.MOD_ID + "_sylar_held";

    static final class Sighting {
        final ServerPlayer player;
        final SylarStalk.Kind kind;
        final int length;
        SylarEntity actor;
        int age, gaze, endAt = -1;
        Outcome outcome;
        Vec3 placed, start, site;
        GameProfile face;
        /**
         * The worn player's name as chat shows it: their display name, which carries their team's colour (a hero team
         * is mirrored onto a coloured scoreboard team, {@code team/HeroTeams}), so an ally's name is in their team's
         * colour here as in their own chat.
         */
        Component faceName;
        Creeper creeper;
        /** In a friend's face: what he is doing with you ({@link SylarFriend}). */
        SylarFriend.State friend;
        /** The Ultimatum he has come to give ({@link SylarUltimatum}). */
        SylarUltimatum.Plan ultimatum;
        final List<Object[]> undo = new ArrayList<>();
        List<Component> whispers = List.of();

        Sighting(ServerPlayer player, SylarStalk.Kind kind, int length) { this.player = player; this.kind = kind; this.length = length; }
    }

    private static Sighting current;

    private SylarSightings() {}

    public static boolean running() { return current != null; }
    public static ServerPlayer target() { return current == null ? null : current.player; }
    public static SylarEntity actor() { return current == null ? null : current.actor; }
    public static SylarStalk.Kind kind() { return current == null ? null : current.kind; }
    public static String describe() {
        Sighting s = current;
        return s == null ? "none" : s.kind.key() + " for " + s.player.getGameProfile().getName() + ", " + s.age / 20 + " s in";
    }

    // ------------------------------------------------------------------
    // Which suit the moment
    // ------------------------------------------------------------------

    static boolean suits(ServerPlayer p, SylarStalk.Kind kind) {
        ServerLevel level = p.serverLevel();
        boolean sky = level.canSeeSky(p.blockPosition().above());
        long time = level.getDayTime() % 24000;
        boolean night = time >= 13000 && time <= 23000, dusk = time >= 11500 || time <= 300;
        return switch (kind) {
            case WATCHER -> sky && (night || dusk);
            case FLYOVER -> sky && night;
            case ANIMAL -> sky;
            case HAUNTING -> !sky || nearBed(p, 24);
            case ULTIMATUM -> !SylarUltimatum.running();
            default -> true;
        };
    }

    private static boolean nearBed(ServerPlayer p, double range) {
        BlockPos bed = p.getRespawnPosition();
        return bed != null && p.getRespawnDimension() == Level.OVERWORLD && bed.distToCenterSqr(p.position()) < range * range;
    }

    // ------------------------------------------------------------------
    // Starting one
    // ------------------------------------------------------------------

    static boolean start(ServerPlayer p, SylarStalk.Kind kind) {
        if (current != null || p.level().dimension() != Level.OVERWORLD) return false;
        ServerLevel level = p.serverLevel();
        Sighting s = new Sighting(p, kind, switch (kind) {
            case WATCHER -> WATCHER_TICKS; case ANIMAL -> ANIMAL_TICKS; case WHISPER -> WHISPER_TICKS; case FRIEND -> FRIEND_TICKS;
            case HAUNTING -> HAUNTING_TICKS; case STOPPED -> STOPPED_TICKS; case FLYOVER -> FLYOVER_TICKS;
            case CREEPER -> CREEPER_FUSE_AT + CREEPER_FUSE + BEAT; case FOLLOW -> FOLLOW_TICKS; case CARD -> 0;
            case ULTIMATUM -> ULTIMATUM_TICKS;
        });
        Vec3 at;
        switch (kind) {
            case CARD -> { card(p); SylarStalk.finished(p, kind, Outcome.CARD, null); return true; }
            case WATCHER -> at = place(p, 40, 64, true, true);
            case ANIMAL -> at = place(p, 10, 18, false, true);
            case WHISPER -> at = behind(p, 10, 12);
            case FRIEND -> at = place(p, 24, 36, false, true);
            case HAUNTING -> { at = place(p, 12, 20, false, true); if (at == null) at = place(p, 12, 20, false, false); }
            case STOPPED -> at = behind(p, 13, 15);
            // Indoors there may be no ground in sight: the creeper at their shoulder is the point, so stand anywhere near.
            case CREEPER -> { at = place(p, 8, 12, false, true); if (at == null) at = place(p, 8, 12, false, false); }
            case FLYOVER -> at = flyStart(p);
            // He folds in a few steps away to say it to your face.
            case ULTIMATUM -> {
                s.ultimatum = SylarUltimatum.plan(p);
                if (s.ultimatum == null) return false;
                at = place(p, 5, 8, false, true);
                if (at == null) at = place(p, 5, 8, false, false);
                if (at == null) { SylarUltimatum.drop(s.ultimatum); return false; }
            }
            case FOLLOW -> {
                s.site = SylarDuel.site(p);
                if (s.site == null) return false;
                at = place(p, 16, 24, false, true);
            }
            default -> at = null;
        }
        if (at == null) return false;
        s.actor = actor(level, at, p);
        if (s.actor == null) { if (s.ultimatum != null) SylarUltimatum.drop(s.ultimatum); return false; }
        s.placed = s.start = s.actor.position();
        current = s;
        switch (kind) {
            case ANIMAL -> { s.actor.wear(ShapeshiftForm.of(animal(p)), false); s.actor.setSilent(true); }
            case FRIEND -> { disguise(s); s.friend = SylarFriend.begin(s); }
            case FOLLOW -> disguise(s);
            case WHISPER -> s.whispers = whispers(p);
            case STOPPED -> {
                if (ModAbilities.TIME_MANIPULATION_ID.equals(SylarMoves.power(p))) {
                    // Time doesn't stop for the one who stops it: they see him coming.
                    AbilityEffects.send(level, Kind.TIME_STOP_PULSE, p.position(), p.position().add(0, 1, 0), 2);
                    spot(s, "immune");
                } else stop(s);
            }
            case FLYOVER -> s.actor.hovering(true);
            case ULTIMATUM -> SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, at, at.add(0, 1.6, 0), 1, null);
            case CREEPER -> { if (!creeper(s)) { end(s, Outcome.CANCELLED); return true; } }
            default -> {}
        }
        return true;
    }

    /** A Sylar who watches, for this sighting only: never saved, never hurt, never pushed. */
    static SylarEntity actor(ServerLevel level, Vec3 at, LivingEntity facing) {
        SylarEntity gray = ModEntities.SYLAR.get().create(level);
        if (gray == null) return null;
        Vec3 to = facing.position().subtract(at);
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
        gray.moveTo(at.x, at.y, at.z, yaw, 0);
        gray.setYHeadRot(yaw);
        gray.setYBodyRot(yaw);
        gray.actor(true);
        gray.stalking(true);
        return level.addFreshEntity(gray) ? gray : null;
    }

    // ------------------------------------------------------------------
    // Where he stands
    // ------------------------------------------------------------------

    /**
     * A place {@code min} to {@code max} blocks from {@code p} where he can stand: on the surface (the highest of forty
     * tries, if {@code high}) or near their own height, in their line of sight if {@code sight}. Null if none.
     */
    static Vec3 place(ServerPlayer p, double min, double max, boolean high, boolean sight) {
        ServerLevel level = p.serverLevel();
        RandomSource r = p.getRandom();
        Vec3 best = null;
        for (int i = 0; i < 40; i++) {
            double angle = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
            int x = Mth.floor(p.getX() + Math.cos(angle) * d), z = Mth.floor(p.getZ() + Math.sin(angle) * d);
            if (!level.hasChunkAt(new BlockPos(x, p.getBlockY(), z))) continue;
            Vec3 at;
            if (high) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                at = stand(level, x, z, top + 1, top - 4);
            } else at = stand(level, x, z, p.getBlockY() + 6, p.getBlockY() - 8);
            if (at == null) continue;
            if (sight && !sees(p, p.getEyePosition(), at.add(0, 1.6, 0))) continue;
            if (!high) return at;
            if (best == null || at.y > best.y) best = at;
        }
        return best;
    }

    /** A place {@code min} to {@code max} blocks behind {@code p} (within forty degrees of straight behind). */
    static Vec3 behind(ServerPlayer p, double min, double max) {
        ServerLevel level = p.serverLevel();
        Vec3 back = SylarEntity.flat(p.getLookAngle()).scale(-1);
        for (int i = 0; i < 24; i++) {
            double turn = Math.toRadians((i % 2 == 0 ? 1 : -1) * (i / 2) * 7), d = min + p.getRandom().nextDouble() * (max - min);
            Vec3 dir = back.yRot((float) turn);
            int x = Mth.floor(p.getX() + dir.x * d), z = Mth.floor(p.getZ() + dir.z * d);
            Vec3 at = stand(level, x, z, p.getBlockY() + 4, p.getBlockY() - 5);
            if (at != null) return at;
        }
        return null;
    }

    /** The highest place between {@code fromY} and {@code toY} at x, z where a man can stand, dry. */
    static Vec3 stand(ServerLevel level, int x, int z, int fromY, int toY) {
        for (int y = fromY; y >= toY; y--) {
            BlockPos feet = new BlockPos(x, y, z);
            if (standable(level, feet)) return Vec3.atBottomCenterOf(feet);
        }
        return null;
    }

    static boolean standable(ServerLevel level, BlockPos feet) {
        if (!level.hasChunkAt(feet)) return false;
        BlockPos below = feet.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) && level.getFluidState(below).isEmpty()
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getFluidState(feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    static boolean sees(Entity viewer, Vec3 from, Vec3 to) {
        HitResult hit = viewer.level().clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(to) < 1;
    }

    /** Whether {@code p} is looking straight at {@code at} (allowing for how big a man looks from there) and can see it. */
    static boolean gazing(ServerPlayer p, Vec3 at) {
        Vec3 eye = p.getEyePosition(), to = at.subtract(eye);
        double d = to.length();
        if (d < 0.5) return true;
        double allow = Math.atan2(1.1, d) + Math.toRadians(p.isScoping() ? 1 : 3);
        return p.getViewVector(1).dot(to.scale(1 / d)) >= Math.cos(allow) && sees(p, eye, at);
    }

    // ------------------------------------------------------------------
    // The clock
    // ------------------------------------------------------------------

    static void tick(MinecraftServer server) {
        Sighting s = current;
        if (s == null) return;
        s.age++;
        ServerPlayer p = s.player;
        boolean gone = p.isRemoved() || !p.isAlive() || p.level().dimension() != Level.OVERWORLD || p.getServer() != server
                || s.actor.isRemoved() || s.actor.level() != p.level();
        if (gone) { end(s, Outcome.CANCELLED); return; }
        runUndo(s, false);
        if (s.endAt >= 0) {
            if (s.age >= s.endAt) end(s, s.outcome);
            return;
        }
        ServerLevel level = p.serverLevel();
        switch (s.kind) {
            case WATCHER -> {
                if (s.age == s.length / 2) blink(s, 28, 36);
                if (gazing(p, s.actor.getEyePosition())) s.gaze++; else s.gaze = Math.max(0, s.gaze - 1);
                if (s.gaze >= (p.isScoping() ? GAZE_SCOPED : GAZE_FAR)) spot(s, "gaze");
                else if (p.distanceTo(s.actor) < WATCHER_NEAR) spot(s, "near");
            }
            case ANIMAL -> {
                double d = s.actor.distanceTo(p);
                if (d > 18 && s.age % 10 == 0) s.actor.getNavigation().moveTo(p, 1.0);
                else if (d < 12) s.actor.getNavigation().stop();
                s.placed = s.actor.position();
                if (s.age % 20 == 0) pets(s.actor);
                if (d <= ANIMAL_STARE && gazing(p, s.actor.getEyePosition())) s.gaze++; else s.gaze = Math.max(0, s.gaze - 1);
                if (s.gaze >= GAZE_ANIMAL) spot(s, "stare");
            }
            case WHISPER -> {
                int k = (s.age - 20) / 100;
                if (s.age >= 20 && (s.age - 20) % 100 == 0 && k < s.whispers.size())
                    // A whisper from nobody they can see: the box's frame stays empty, so it gives him away no more than chat did.
                    com.jayptucker.heroesevolved.story.dialogue.Speech.voice(p, SylarVoice.NAME, SylarVoice.VOICE, s.whispers.get(k), false);
                if (p.distanceTo(s.actor) > 16 && s.age % 20 == 0) {
                    Vec3 at = behind(p, 10, 12);
                    if (at != null) { s.actor.teleportTo(at.x, at.y, at.z); s.placed = s.actor.position(); }
                }
                gazeNear(s);
            }
            case FRIEND -> friend(s);
            case HAUNTING -> { haunt(s, level); gazeNear(s); }
            case STOPPED -> stopped(s);
            case FLYOVER -> flyover(s);
            case CREEPER -> creeperTick(s, level);
            case FOLLOW -> { follow(s); return; }
            case ULTIMATUM -> { ultimatum(s); return; }
            default -> {}
        }
        if (s.outcome != null) return;
        if (s.placed != null && s.actor.position().distanceToSqr(s.placed) > 2.25) spot(s, "moved");
        // A friend comes close, and bumping into one gives nothing away.
        else if (s.kind != SylarStalk.Kind.FRIEND && p.distanceTo(s.actor) < TOUCH) spot(s, "touch");
        else if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(s.actor)) spot(s, "dampened");
        else if (s.age >= s.length) study(s);
    }

    /** The actor's own tick (from {@code SylarEntity}): it watches its player, and its watch ticks. */
    static void tickActor(SylarEntity sylar, ServerLevel level) {
        Sighting s = current;
        if (s == null || s.actor != sylar) { sylar.discard(); return; }
        if (s.kind != SylarStalk.Kind.ANIMAL && s.kind != SylarStalk.Kind.FRIEND && s.kind != SylarStalk.Kind.FOLLOW) sylar.getNavigation().stop();
        // In a friend's face he looks where a friend would (at you, or at the stone he's mining): SylarFriend decides.
        if (s.kind != SylarStalk.Kind.FRIEND) sylar.getLookControl().setLookAt(s.player, 30, 30);
        if (sylar.tickCount % 20 == 0)
            level.playSound(null, sylar.blockPosition(), ModSounds.SYLAR_WATCH.get(), SoundSource.HOSTILE, 0.5F, 1.0F);
    }

    private static void gazeNear(Sighting s) {
        if (gazing(s.player, s.actor.getEyePosition())) s.gaze++; else s.gaze = Math.max(0, s.gaze - 1);
        if (s.gaze >= GAZE_NEAR) spot(s, "gaze");
    }

    /** He is somewhere else, nearer: a fold out and a fold in. */
    private static void blink(Sighting s, double min, double max) {
        Vec3 at = place(s.player, min, max, true, true);
        if (at == null) return;
        ServerLevel level = s.player.serverLevel();
        SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, s.actor.position(), s.actor.getEyePosition(), 1, null);
        s.actor.teleportTo(at.x, at.y, at.z);
        s.placed = s.actor.position();
        SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, at, at.add(0, 1.6, 0), 1, null);
    }

    // ------------------------------------------------------------------
    // Caught, or studied
    // ------------------------------------------------------------------

    /** {@code how} caught him: a word, and he folds away. */
    static void spot(Sighting s, String how) {
        if (s.outcome != null) return;
        // Once he has named the place, catching him only hurries him: the clock starts all the same.
        if (s.kind == SylarStalk.Kind.ULTIMATUM && SylarUltimatum.named(s)) { SylarUltimatum.rush(s); return; }
        s.outcome = Outcome.SPOTTED;
        s.endAt = s.age + BEAT;
        ServerPlayer p = s.player;
        if (s.kind == SylarStalk.Kind.FOLLOW) { s.outcome = null; s.endAt = -1; return; }
        if (s.actor.wearing() != null) s.actor.wear(null, true);
        s.actor.setSilent(true);
        s.actor.getNavigation().stop();
        s.actor.crouch(false);
        s.actor.setSprinting(false);
        SylarFriend.stopDigging(s, s.friend, p.serverLevel());
        release(s);
        defuse(s);
        SylarVoice.tell(p, s.actor, "story.heroesevolved.sylar.stalk.spotted." + ("immune".equals(how) || "named".equals(how) ? how : s.kind.key()));
    }

    /** He saw what he came for: a look across the distance, a line, and later a page number. */
    static void study(Sighting s) { study(s, s.kind.key()); }

    /** As {@link #study(Sighting)}, with his line for {@code how} ("gift": you handed him something). */
    static void study(Sighting s, String how) {
        if (s.outcome != null) return;
        s.outcome = Outcome.STUDIED;
        s.endAt = s.age + BEAT;
        ServerPlayer p = s.player;
        release(s);
        SetPiecePayload.send(p.serverLevel(), Piece.SYLAR_STUDY, s.actor.getEyePosition(), p.getEyePosition(), 1, null);
        SylarFriend.stopDigging(s, s.friend, p.serverLevel());
        SylarVoice.tell(p, s.actor, "story.heroesevolved.sylar.stalk.studied." + how);
        SylarData.Stalk stalk = SylarData.get(p.getServer()).stalk(p.getUUID());
        SylarVoice.tell(p, s.actor, "story.heroesevolved.sylar.stalk.page", stalk.studied + 1);
        // What he has learned about your power: first how it works, then what he wants with it.
        SylarVoice.tell(p, s.actor, studyKey(SylarMoves.power(p), stalk.studied));
    }

    /**
     * His study of a power ({@code null}: none yet), the line for the {@code studied}th sighting he finished: how it works
     * (as a watchmaker sees a movement), then, from the second on, what he wants with it.
     */
    static String studyKey(ResourceLocation power, int studied) {
        return "story.heroesevolved.sylar.study." + (power == null ? "none" : power.getPath()) + "." + Math.min(1, Math.max(0, studied));
    }

    private static void end(Sighting s, Outcome outcome) {
        if (current == s) current = null;
        if (s.ultimatum != null) SylarUltimatum.drop(s.ultimatum);
        if (s.player.level() instanceof ServerLevel level) SylarFriend.stopDigging(s, s.friend, level);
        runUndo(s, true);
        release(s);
        if (s.creeper != null && !s.creeper.isRemoved()) s.creeper.discard();
        Vec3 where = s.actor == null ? null : s.actor.position();
        if (s.actor != null && !s.actor.isRemoved()) s.actor.foldAway();
        SylarStalk.finished(s.player, s.kind, outcome == null ? Outcome.CANCELLED : outcome, where);
    }

    /** Ended from outside (switched off, an operator, the server stopping): nothing counts. */
    public static void cancel(MinecraftServer server) {
        Sighting s = current;
        if (s != null) end(s, Outcome.CANCELLED);
    }

    /** A blow at one of his actors: in a sighting, caught; in the duel, a decoy breaks. */
    static void struck(SylarEntity sylar, DamageSource source) {
        if (sylar.decoy()) { SylarDuel.pop(sylar); return; }
        Sighting s = current;
        if (s != null && s.actor == sylar) spot(s, "struck");
    }

    /**
     * A telepath's read or a Read the Vibe on one of his actors ({@code ShapeshiftSuspicion.read}): the reader knows
     * him for what he is, and a sighting is caught (a decoy shows itself, and so do all the others).
     */
    public static boolean read(ServerPlayer reader, SylarEntity sylar) {
        if (sylar.decoy()) { SylarDuel.reveal(reader); return true; }
        Sighting s = current;
        if (s == null || s.actor != sylar) return false;
        reader.displayClientMessage(Component.translatable("story.heroesevolved.sylar.stalk.read").withStyle(ChatFormatting.DARK_RED), false);
        spot(s, "read");
        return true;
    }

    // ------------------------------------------------------------------
    // The calling card
    // ------------------------------------------------------------------

    /**
     * Something of yours, mended, left on your bed (or in your pocket, with no bed): the last tool you wore out, or, if
     * none, a pocket watch from Gray & Sons. Either way, a note in a careful hand.
     */
    static void card(ServerPlayer p) {
        SylarData data = SylarData.get(p.getServer());
        SylarData.Stalk s = data.stalk(p.getUUID());
        ItemStack card = s.tool == null ? ItemStack.EMPTY : ItemStack.parse(p.registryAccess(), s.tool).orElse(ItemStack.EMPTY);
        boolean mended = !card.isEmpty();
        if (mended) { s.tool = null; data.changed(); }
        else {
            card = new ItemStack(Items.CLOCK);
            card.set(DataComponents.CUSTOM_NAME, Component.translatable("item.heroesevolved.gray_and_sons_watch")
                    .withStyle(s2 -> s2.withItalic(false).withColor(ChatFormatting.GOLD)));
        }
        card.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable(mended ? "item.heroesevolved.calling_card.mended"
                : "item.heroesevolved.calling_card.watch").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC))));
        ServerLevel level = p.serverLevel();
        BlockPos bed = p.getRespawnPosition();
        if (bed != null && p.getRespawnDimension() == Level.OVERWORLD && level.isLoaded(bed) && level.getBlockState(bed).is(BlockTags.BEDS)) {
            ItemEntity item = new ItemEntity(level, bed.getX() + .5, bed.getY() + .65, bed.getZ() + .5, card, 0, 0, 0);
            item.setUnlimitedLifetime();
            item.setPickUpDelay(0);
            level.addFreshEntity(item);
        } else {
            if (!p.getInventory().add(card)) p.drop(card, false);
            SylarVoice.narrate(p, "story.heroesevolved.sylar.stalk.card.pocket");
        }
    }

    // ------------------------------------------------------------------
    // In a borrowed shape: an animal, a friend
    // ------------------------------------------------------------------

    /** The animal for where they are: a wolf in the taiga, a fox in woods and snow, a rabbit in sand, else a cat or a sheep. */
    static EntityType<?> animal(ServerPlayer p) {
        var biome = p.serverLevel().getBiome(p.blockPosition());
        if (biome.is(BiomeTags.IS_TAIGA)) return EntityType.WOLF;
        if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.SPAWNS_SNOW_FOXES)) return EntityType.FOX;
        if (biome.is(BiomeTags.HAS_DESERT_PYRAMID) || biome.is(BiomeTags.IS_BADLANDS)) return EntityType.RABBIT;
        return p.getRandom().nextBoolean() ? EntityType.CAT : EntityType.SHEEP;
    }

    /** Tamed wolves and cats near him know: they stare at him, and growl or hiss. */
    private static void pets(SylarEntity sylar) {
        for (TamableAnimal pet : sylar.level().getEntitiesOfClass(TamableAnimal.class, sylar.getBoundingBox().inflate(16),
                a -> (a instanceof Wolf || a instanceof Cat) && a.isTame() && a.isAlive() && a.hasLineOfSight(sylar))) {
            pet.getLookControl().setLookAt(sylar, 30, 30);
            if (sylar.tickCount % 60 < 20) pet.playSound(pet instanceof Wolf ? SoundEvents.WOLF_GROWL : SoundEvents.CAT_HISS, .8F, 1);
        }
    }

    /**
     * A friend's face: someone allied to them who is online, else anyone else online, else their own. He wears it with
     * what they wear (real skin, armour and held items: {@code MorphClient} dresses the stand-in from him).
     */
    private static void disguise(Sighting s) {
        ServerPlayer p = s.player, face = null;
        List<ServerPlayer> others = new ArrayList<>();
        for (ServerPlayer o : p.getServer().getPlayerList().getPlayers()) {
            if (o == p || o.isSpectator()) continue;
            if (com.jayptucker.heroesevolved.team.Allies.allied(o, p)) { face = o; break; }
            others.add(o);
        }
        if (face == null && !others.isEmpty()) face = others.get(p.getRandom().nextInt(others.size()));
        ServerPlayer worn = face == null ? p : face;
        s.face = worn.getGameProfile();
        s.faceName = worn.getDisplayName();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) continue;
            s.actor.setItemSlot(slot, worn.getItemBySlot(slot).copy());
            s.actor.setDropChance(slot, 0);
        }
        s.actor.wear(ShapeshiftForm.of(s.face), false);
        s.actor.setCustomName(Component.literal(s.face.getName()));
    }

    /**
     * What he says as your friend, in chat under their name, and (if they agreed) in their voice. The name is their
     * display name, team colour and all, exactly as a real line from them reads (the user, December 2026: an ally's
     * name shows in its team colour, only the name).
     */
    private static void speakAs(Sighting s, String key) { speakAs(s, Component.translatable(key, Nicknames.of(s.player.getGameProfile().getName()))); }

    /**
     * Says {@code words} in chat under the worn friend's name, as a real line from them reads, and (if both the server and
     * the friend agreed) in a few words of their real voice from where he stands.
     */
    static void speakAs(Sighting s, Component words) {
        Component name = s.faceName != null ? s.faceName : Component.literal(s.face.getName());
        s.player.sendSystemMessage(Component.translatable("chat.type.text", name, words));
        if (!s.face.getId().equals(s.player.getUUID())) SylarMimicry.speak(s.face.getId(), s.player, s.actor.getEyePosition());
    }

    /**
     * A friend's face: he walks up, says hi, and asks, mines or chats ({@link SylarFriend}). The real friend coming near
     * you gives him away; being near him doesn't any more (a friend comes close).
     */
    private static void friend(Sighting s) {
        ServerPlayer p = s.player;
        ServerPlayer real = p.getServer().getPlayerList().getPlayer(s.face.getId());
        if (real != null && real != p && real.level() == p.level() && real.distanceTo(p) < FRIEND_REAL) { spot(s, "real"); return; }
        SylarFriend.tick(s);
    }

    /**
     * Saying his name to a friend who isn't one: anything with "sylar" or "gabriel" in it, typed by the one he is
     * fooling while he wears a friend's face.
     */
    @SubscribeEvent public static void chat(net.neoforged.neoforge.event.ServerChatEvent event) {
        Sighting s = current;
        if (s == null || s.kind != SylarStalk.Kind.FRIEND || s.outcome != null || event.getPlayer() != s.player) return;
        if (named(event.getRawText())) spot(s, "named");
    }

    /** Whether a chat line names him. */
    static boolean named(String text) {
        String t = text == null ? "" : text.toLowerCase(java.util.Locale.ROOT);
        return t.contains("sylar") || t.contains("gabriel");
    }

    // ------------------------------------------------------------------
    // Contact: whispers, a haunting
    // ------------------------------------------------------------------

    /** Three things he knows: two from what they have done since he last looked, and a last word. */
    static List<Component> whispers(ServerPlayer p) {
        SylarData.Stalk stalk = SylarData.get(p.getServer()).stalk(p.getUUID());
        CompoundTag before = stalk.stats, now = SylarStalk.stats(p);
        List<Component> out = new ArrayList<>();
        int kills = now.getInt("kills") - (before == null ? 0 : before.getInt("kills"));
        if (kills > 0) {
            String top = null;
            int most = 0;
            CompoundTag a = now.getCompound("killed"), b = before == null ? new CompoundTag() : before.getCompound("killed");
            for (String key : a.getAllKeys()) {
                int d = a.getInt(key) - b.getInt(key);
                if (d > most) { most = d; top = key; }
            }
            Component what = top == null ? Component.literal("?")
                    : EntityType.byString(top).map(EntityType::getDescription).orElse(Component.literal(top));
            out.add(Component.translatable("story.heroesevolved.sylar.stalk.whisper.kills", kills, what));
        }
        int walk = now.getInt("walk") - (before == null ? 0 : before.getInt("walk"));
        if (walk > 200) out.add(Component.translatable("story.heroesevolved.sylar.stalk.whisper.walk", walk));
        int rest = now.getInt("rest") / 24000;
        if (rest >= 2) out.add(Component.translatable("story.heroesevolved.sylar.stalk.whisper.rest", rest));
        if (now.getInt("deaths") > 0) out.add(Component.translatable("story.heroesevolved.sylar.stalk.whisper.deaths", now.getInt("deaths")));
        BlockPos bed = p.getRespawnPosition();
        if (bed != null && p.getRespawnDimension() == Level.OVERWORLD)
            out.add(Component.translatable("story.heroesevolved.sylar.stalk.whisper.bed", bed.getX(), bed.getZ()));
        ResourceLocation power = SylarMoves.power(p);
        if (power != null) out.add(Component.translatable("story.heroesevolved.sylar.stalk.whisper.power", GiftNames.powerName(power),
                PlayerProgressionService.getPowerLevel(p)));
        Collections.shuffle(out, new java.util.Random(p.getRandom().nextLong()));
        List<Component> three = new ArrayList<>(out.subList(0, Math.min(2, out.size())));
        three.add(Component.translatable("story.heroesevolved.sylar.stalk.whisper.turn"));
        return three;
    }

    /** Things move on their own near you: a chest lid, a door, what's on the floor, what's in your hand. */
    private static void haunt(Sighting s, ServerLevel level) {
        if (s.age < 60 || s.age % 120 != 60) return;
        ServerPlayer p = s.player;
        int pick = (s.age / 120 + p.getRandom().nextInt(2)) % 4;
        BlockPos at = p.blockPosition();
        for (int tries = 0; tries < 4; tries++, pick = (pick + 1) % 4) {
            if (pick == 0) {
                BlockPos chest = find(level, at, 8, st -> st.getBlock() instanceof ChestBlock);
                if (chest == null) continue;
                BlockState st = level.getBlockState(chest);
                level.blockEvent(chest, st.getBlock(), 1, 1);
                level.playSound(null, chest, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, .6F, .8F);
                later(s, 40, new Object[] {"chest", chest, st.getBlock()});
                return;
            }
            if (pick == 1) {
                BlockPos door = find(level, at, 8, st -> st.getBlock() instanceof DoorBlock && st.hasProperty(DoorBlock.HALF)
                        && st.getValue(DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
                if (door == null) continue;
                BlockState st = level.getBlockState(door);
                boolean open = st.getValue(DoorBlock.OPEN);
                ((DoorBlock) st.getBlock()).setOpen(null, level, st, door, !open);
                later(s, 50, new Object[] {"door", door, open});
                return;
            }
            if (pick == 2) {
                List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8));
                if (items.isEmpty()) continue;
                for (ItemEntity item : items) {
                    item.setNoGravity(true);
                    item.setDeltaMovement(0, .12, 0);
                    AbilityEffects.send(level, Kind.TK_GATHER, item.position(), item.position().add(0, 1, 0), .5);
                    later(s, 40, new Object[] {"item", item});
                }
                return;
            }
            // What's in your hand pulls toward him, just once.
            AbilityEffects.send(level, Kind.TK_GRIP, s.actor.getEyePosition().add(0, -.3, 0), p.getEyePosition().add(0, -.5, 0), .9);
            Vec3 pull = SylarEntity.flat(s.actor.position().subtract(p.position())).scale(.45);
            SylarEntity.push(p, pull.add(0, .1, 0));
            level.playSound(null, p.blockPosition(), SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.HOSTILE, .6F, .5F);
            return;
        }
    }

    private static BlockPos find(ServerLevel level, BlockPos around, int r, java.util.function.Predicate<BlockState> what) {
        BlockPos best = null;
        for (BlockPos pos : BlockPos.betweenClosed(around.offset(-r, -3, -r), around.offset(r, 3, r))) {
            if (!level.hasChunkAt(pos) || !what.test(level.getBlockState(pos))) continue;
            if (best == null || pos.distSqr(around) < best.distSqr(around)) best = pos.immutable();
        }
        return best;
    }

    private static void later(Sighting s, int ticks, Object[] what) {
        Object[] row = new Object[what.length + 1];
        row[0] = s.age + ticks;
        System.arraycopy(what, 0, row, 1, what.length);
        s.undo.add(row);
    }

    /** Puts back what the haunting moved when its time comes (or all of it, at the end). */
    private static void runUndo(Sighting s, boolean all) {
        if (s.undo.isEmpty()) return;
        ServerLevel level = s.player.serverLevel();
        for (Object[] row : List.copyOf(s.undo)) {
            if (!all && (int) row[0] > s.age) continue;
            s.undo.remove(row);
            switch ((String) row[1]) {
                case "chest" -> {
                    BlockPos pos = (BlockPos) row[2];
                    if (level.isLoaded(pos) && level.getBlockState(pos).getBlock() == row[3]) {
                        level.blockEvent(pos, (net.minecraft.world.level.block.Block) row[3], 1, 0);
                        level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, .6F, .8F);
                    }
                }
                case "door" -> {
                    BlockPos pos = (BlockPos) row[2];
                    BlockState st = level.isLoaded(pos) ? level.getBlockState(pos) : null;
                    if (st != null && st.getBlock() instanceof DoorBlock door) door.setOpen(null, level, st, pos, (boolean) row[3]);
                }
                case "item" -> { if (row[2] instanceof ItemEntity item && !item.isRemoved()) item.setNoGravity(false); }
                default -> {}
            }
        }
    }

    // ------------------------------------------------------------------
    // Pressure: a stopped moment, a flyover, a held creeper
    // ------------------------------------------------------------------

    /** Time stops for them (not for him): held still while he walks up behind them. */
    private static void stop(Sighting s) {
        ServerPlayer p = s.player;
        AbilityEffects.send(p.serverLevel(), Kind.TIME_STOP_PULSE, p.position(), p.position().add(0, 1, 0), 3);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STOP_TICKS, 9, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, STOP_TICKS, 200, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, STOP_TICKS, 4, false, false, false));
        p.serverLevel().playSound(null, p.blockPosition(), ModSounds.SYLAR_WATCH.get(), SoundSource.HOSTILE, 1.4F, 0.5F);
    }

    private static void release(Sighting s) {
        if (s.kind != SylarStalk.Kind.STOPPED) return;
        ServerPlayer p = s.player;
        if (s.age <= STOP_TICKS) {
            p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            p.removeEffect(MobEffects.JUMP);
            p.removeEffect(MobEffects.DIG_SLOWDOWN);
        }
    }

    private static void stopped(Sighting s) {
        ServerPlayer p = s.player;
        if (s.age <= STOP_TICKS - 5) {
            // He walks from fourteen blocks behind to five while nothing else moves.
            Vec3 end = p.position().add(SylarEntity.flat(s.start.subtract(p.position())).scale(5));
            Vec3 at = s.start.lerp(end, Math.min(1, s.age / (double) (STOP_TICKS - 5)));
            Vec3 ground = stand(p.serverLevel(), Mth.floor(at.x), Mth.floor(at.z), Mth.floor(at.y) + 2, Mth.floor(at.y) - 3);
            // No footing there (a drop, a pit): he waits where he stands. Stepped into the air, he would fall, and a
            // fall reads as being moved, which catches him.
            if (ground != null) {
                s.actor.setPos(at.x, ground.y, at.z);
                s.placed = s.actor.position();
            }
        }
        if (s.age == STOP_TICKS) {
            AbilityEffects.send(p.serverLevel(), Kind.TIME_FOLD, p.position(), p.position().add(0, 1, 0), 1);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, .8F, 1.4F);
        }
        gazeNear(s);
    }

    /** At night, across the moon if it is up (else straight overhead), forty blocks off and high. */
    static Vec3 flyStart(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        float angle = level.getTimeOfDay(1) * Mth.TWO_PI;
        Vec3 moon = new Vec3(Mth.sin(angle), -Mth.cos(angle), 0);
        Vec3 centre = moon.y > .2 ? p.getEyePosition().add(moon.scale(48)) : p.getEyePosition().add(SylarEntity.flat(p.getLookAngle()).scale(40)).add(0, 30, 0);
        centre = new Vec3(centre.x, Math.max(centre.y, p.getY() + 24), centre.z);
        Vec3 from = centre.add(0, 0, 24);
        return level.noCollision(EntityType.PLAYER.getDimensions().makeBoundingBox(from)) ? from : null;
    }

    private static void flyover(Sighting s) {
        ServerPlayer p = s.player;
        ServerLevel level = p.serverLevel();
        if (s.age <= FLY_TICKS) {
            Vec3 at = s.start.add(0, 0, -48 * s.age / (double) FLY_TICKS);
            s.actor.setDeltaMovement(at.subtract(s.actor.position()));
            s.actor.setPos(at.x, at.y, at.z);
            s.placed = s.actor.position();
            if (s.age == FLY_TICKS) {
                // Then he hovers eighteen blocks off, looking down at you.
                Vec3 off = SylarEntity.flat(p.getLookAngle()).yRot((float) Math.toRadians(p.getRandom().nextInt(120) - 60)).scale(18);
                Vec3 hover = p.position().add(off).add(0, 8, 0);
                if (!level.noCollision(s.actor.getType().getDimensions().makeBoundingBox(hover))) hover = p.position().add(0, 12, 0);
                SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, s.actor.position(), s.actor.getEyePosition(), 1, null);
                s.actor.teleportTo(hover.x, hover.y, hover.z);
                s.actor.setDeltaMovement(Vec3.ZERO);
                AbilityEffects.send(level, Kind.FLIGHT_BURST, hover, hover.add(0, 1, 0), 1.2);
                s.placed = s.actor.position();
            }
        } else s.actor.setDeltaMovement(Vec3.ZERO);
    }

    /** A creeper held swelling at your shoulder by a hand you can't see. "Show me." */
    private static boolean creeper(Sighting s) {
        ServerPlayer p = s.player;
        ServerLevel level = p.serverLevel();
        Creeper creeper = EntityType.CREEPER.create(level);
        if (creeper == null) return false;
        Vec3 at = shoulder(p);
        creeper.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
        creeper.setNoAi(true);
        creeper.setNoGravity(true);
        creeper.setSilent(false);
        creeper.addTag(HELD_TAG);
        // Known before it joins: the join hook turns away any held creeper that isn't this sighting's.
        s.creeper = creeper;
        if (!level.addFreshEntity(creeper)) { s.creeper = null; return false; }
        s.actor.scenePose(SylarEntity.Pose.ONE_HAND);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ILLUSIONER_PREPARE_MIRROR, SoundSource.HOSTILE, 1, .5F);
        return true;
    }

    private static Vec3 shoulder(ServerPlayer p) {
        Vec3 look = SylarEntity.flat(p.getLookAngle());
        return p.position().add(new Vec3(-look.z, 0, look.x).scale(1.6)).add(look.scale(.6)).add(0, .9, 0);
    }

    private static void creeperTick(Sighting s, ServerLevel level) {
        ServerPlayer p = s.player;
        Creeper creeper = s.creeper;
        if (creeper == null || creeper.isRemoved() || !creeper.isAlive()) {
            // Killed in the hand: an answer of a kind.
            if (s.outcome == null) spot(s, "creeper");
            return;
        }
        Vec3 at = shoulder(p);
        creeper.setPos(at.x, at.y, at.z);
        creeper.setDeltaMovement(Vec3.ZERO);
        creeper.getLookControl().setLookAt(p, 30, 30);
        // Swelling and easing in his grip, never left to reach its own fuse (it would break blocks).
        float swell = creeper.getSwelling(1);
        boolean fusing = s.age >= CREEPER_FUSE_AT;
        creeper.setSwellDir(swell > (fusing ? .8F : .35F) ? -1 : swell < .05F || fusing ? 1 : creeper.getSwellDir());
        if (s.age % 8 == 0)
            AbilityEffects.send(level, Kind.TK_GRIP, s.actor.getEyePosition().add(0, -.3, 0), creeper.position().add(0, .8, 0), .7);
        if (s.age == 20) SylarVoice.tell(p, s.actor, "story.heroesevolved.sylar.stalk.creeper.show");
        if (s.age == CREEPER_FUSE_AT)
            SetPiecePayload.sendSeeded(level, Piece.SYLAR_HURL_MARK, new Vec3(at.x, p.getY(), at.z), at, CREEPER_RADIUS, null, 0,
                    MimicColors.index(ModAbilities.TELEKINESIS_ID.getPath()));
        if (s.age <= CREEPER_FUSE_AT + CREEPER_FUSE && gazing(p, s.actor.getEyePosition())) s.gaze++;
        if (s.gaze >= GAZE_NEAR) { spot(s, "gaze"); return; }
        if (s.age == CREEPER_FUSE_AT + CREEPER_FUSE) {
            creeper.discard();
            s.creeper = null;
            // His blast, not the creeper's: it breaks nothing.
            level.explode(s.actor, at.x, at.y, at.z, CREEPER_POWER, Level.ExplosionInteraction.NONE);
            study(s);
        }
    }

    /** Spotted with the creeper still held: he sets it down, gently, and it is gone. */
    private static void defuse(Sighting s) {
        if (s.creeper == null || s.creeper.isRemoved()) return;
        ServerLevel level = s.player.serverLevel();
        AbilityEffects.send(level, Kind.TK_WAVE, s.creeper.position(), s.creeper.position().add(0, 1, 0), .8);
        SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, s.creeper.position(), s.creeper.position().add(0, 1, 0), 1, null);
        s.creeper.discard();
        s.creeper = null;
    }

    // ------------------------------------------------------------------
    // The Ultimatum
    // ------------------------------------------------------------------

    /** He says his piece ({@link SylarUltimatum#speak}) and folds away, and the clock starts; a Dampener cuts him short. */
    private static void ultimatum(Sighting s) {
        if (SylarUltimatum.speak(s)) { handOff(s); return; }
        if (!s.ultimatum.ready && s.age > SylarUltimatum.WAIT_LOAD) {
            // The village never came into reach (a slow disk): another time.
            SylarVoice.tell(s.player, s.actor, "story.heroesevolved.sylar.ultimatum.another");
            end(s, Outcome.CANCELLED);
            return;
        }
        if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(s.actor)) spot(s, "dampened");
    }

    /** He has said it: he folds away, and the Ultimatum's own clock takes over (it reports how it ended). */
    private static void handOff(Sighting s) {
        if (current == s) current = null;
        runUndo(s, true);
        release(s);
        if (s.actor != null && !s.actor.isRemoved()) s.actor.foldAway();
        SylarUltimatum.Plan plan = s.ultimatum;
        s.ultimatum = null;
        SylarUltimatum.begin(plan);
    }

    // ------------------------------------------------------------------
    // Follow me
    // ------------------------------------------------------------------

    /** A friend's face leads them out to open ground; there, or when they lag or the minute is up, the duel. */
    private static void follow(Sighting s) {
        ServerPlayer p = s.player;
        if (s.age == 30) speakAs(s, "story.heroesevolved.sylar.stalk.follow.0");
        if (s.age == 400) speakAs(s, "story.heroesevolved.sylar.stalk.follow.1");
        boolean there = s.actor.position().distanceTo(s.site) < 4;
        if (!there && s.age % 20 == 0) s.actor.getNavigation().moveTo(s.site.x, s.site.y, s.site.z, 1.0);
        s.placed = s.actor.position();
        boolean lagging = p.distanceTo(s.actor) > FOLLOW_STRAY;
        boolean arrived = there && p.position().distanceTo(s.site) < SylarDuel.RING;
        if (arrived || lagging || s.age >= s.length || p.distanceTo(s.actor) < TOUCH) {
            if (current == s) current = null;
            if (!s.actor.isRemoved()) s.actor.discard();
            if (!SylarDuel.begin(p, s.site)) SylarStalk.finished(p, s.kind, Outcome.CANCELLED, null);
        }
    }

    // ------------------------------------------------------------------
    // Housekeeping
    // ------------------------------------------------------------------

    /** A held creeper left over from a sighting cut short by a restart never comes back. */
    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.getEntity().getTags().contains(HELD_TAG)) return;
        Sighting s = current;
        if (s == null || s.creeper != event.getEntity()) event.setCanceled(true);
    }

    /** Server stop or reset: nothing in flight. */
    /** The next friend sighting asks for something ("ask"), goes mining ("mine") or chats ("chat"); false for any other word. */
    public static boolean friendWill(String script) {
        for (SylarFriend.Script s : SylarFriend.Script.values())
            if (s.name().equalsIgnoreCase(script)) { SylarFriend.next = s; return true; }
        return false;
    }

    /** Forgets a friend's script chosen with {@link #friendWill} that no sighting took up. */
    public static void friendWillNot() { SylarFriend.next = null; }

    public static void reset() {
        Sighting s = current;
        current = null;
        if (s == null) return;
        if (s.ultimatum != null) SylarUltimatum.drop(s.ultimatum);
        runUndo(s, true);
        release(s);
        if (s.creeper != null) s.creeper.discard();
        if (s.actor != null && !s.actor.isRemoved()) s.actor.discard();
    }

    /** Tests: run this sighting on to its end (studied) or catch it now. */
    static void hurry(boolean catchIt) {
        Sighting s = current;
        if (s == null) return;
        if (catchIt) spot(s, "test");
        else if (s.outcome == null) s.age = Math.max(s.age, s.length - 1);
    }
}
