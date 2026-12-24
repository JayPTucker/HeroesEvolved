package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.MobMoves;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.DazePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.*;

/**
 * The duel on open ground (docs/sylar.md, "The duel"). After enough sightings, Sylar takes a player (and whoever stands
 * with them) to flat, dry land nearby, draws a brass ring round it, talks, and fights them with what he has taken: real
 * moves of Telekinesis, Space-Time, Flight and Shapeshifting from the gifted mobs' own kits ({@code gifted/MobMoves}),
 * which he picks one at a time ({@link GiftedMob#direct}). Every one of them is telegraphed as it is for any gifted mob.
 *
 * <p>Nobody dies here, and nobody leaves anything behind. A blow that would kill a fighter knocks them down instead:
 * three seconds in the dark while he reads them, and then they are back where he took them from, weakened for a minute,
 * with everything they carried. When the last of them goes down the duel is lost; he comes for a rematch some days
 * later. Take half his health and he stops ("Not yet. Not here."), flies up and folds away: the duel is won, he stops
 * watching the winners, and waits for them at the End.</p>
 *
 * <p>One duel at a time, server-wide. Never saved: a restart sends everyone home ({@code SylarEvents.login}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarDuel {
    /** The ring's radius; who comes with the player (within this of them); where the ground is looked for. */
    public static final double RING = 24, PARTY = 16, SITE_MIN = 80, SITE_MAX = 150, NEAR_MIN = 40, NEAR_MAX = 80;
    /** How uneven the ground may be (blocks between its highest and lowest sampled points). */
    public static final int FLAT = 5, SAMPLE = 4;
    public static final int RING_EVERY = 36, TALK_LIMIT = 600, TIME_LIMIT = 20 * 60 * 6, KNOCKDOWN = 60, REST = 30, HOVER = 60,
            DECOYS = 2, DECOYS_AGAIN = 600, LEAVE = 40;
    /** Reeled back in: the warning's own life, so the line fills as he pulls. */
    public static final int REEL = Piece.SYLAR_REEL_MARK.ticks;
    /** His health for one fighter at {@link #baseline()}; the party's powers and levels size it (BossScaling). */
    public static final float HEALTH = 200, PHASE_TWO = .75F, END_AT = .5F;
    public static final int VOICE = 70;
    /**
     * How far in front of him the party stands while he talks, on footing found within 6 blocks of his own height: at
     * worst about 8.5 blocks from him, inside the dialogue box's own reach (10), or the talk ends on its next tick.
     */
    public static final double FACE = 6;

    /** His moves by phase: the hand and the clock first; then the sky, the stopped moment and the beast. */
    static final List<String> ONE = List.of("tk_throw", "tk_pin", "time_fold", "slow_time", "tk_storm");
    static final List<String> TWO = List.of("tk_throw", "tk_pin", "time_fold", "slow_time", "tk_storm", "gale", "dive", "skyburst",
            "still_moment", "beast_lunge", "terrify");

    static final class Fight {
        final ServerLevel level;
        final Vec3 middle;
        final List<ServerPlayer> party = new ArrayList<>();
        final Set<UUID> fought = new LinkedHashSet<>();
        final Map<UUID, Integer> down = new HashMap<>(), reeling = new HashMap<>();
        final Map<UUID, Vec3> downAt = new HashMap<>();
        final List<SylarEntity> decoys = new ArrayList<>();
        final ArrayDeque<float[]> recent = new ArrayDeque<>();
        SylarEntity sylar;
        GiftedMob gift;
        int age, rest = 40, hover, phase = 1, leaveAt = -1, decoysAt = -1;
        boolean talking = true, wasCasting, over;

        Fight(ServerLevel level, Vec3 middle) { this.level = level; this.middle = middle; }
    }

    private static Fight fight;

    private SylarDuel() {}

    public static boolean running() { return fight != null; }
    public static SylarEntity sylar() { return fight == null ? null : fight.sylar; }
    public static List<ServerPlayer> party() { return fight == null ? List.of() : List.copyOf(fight.party); }
    public static boolean talking() { return fight != null && fight.talking; }
    public static int phase() { return fight == null ? 0 : fight.phase; }
    public static Vec3 middle() { return fight == null ? null : fight.middle; }
    public static boolean down(ServerPlayer p) { return fight != null && fight.down.containsKey(p.getUUID()); }

    /** The duel in a line, for the admin console. */
    public static String describe() {
        Fight f = fight;
        if (f == null) return "no duel";
        int health = f.sylar == null ? 0 : Math.round(f.sylar.getHealth() / f.sylar.getMaxHealth() * 100);
        return (f.talking ? "talking" : f.over ? "ending" : "phase " + f.phase) + ", " + f.party.size() + " fighting, "
                + f.down.size() + " down, his health " + health + "% (he yields at " + Math.round(END_AT * 100) + "%), "
                + Math.max(0, (TIME_LIMIT - f.age) / 20) + " s left";
    }

    // ------------------------------------------------------------------
    // The ground
    // ------------------------------------------------------------------

    /**
     * Open ground for the duel: the middle of a flat, dry disk the ring's size, in loaded land 80 to 150 blocks from
     * {@code p} (else 40 to 80), clear of anything built; failing all that, where they stand.
     */
    public static Vec3 site(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (double[] band : new double[][] {{SITE_MIN, SITE_MAX}, {NEAR_MIN, NEAR_MAX}}) {
            for (int i = 0; i < 24; i++) {
                double angle = p.getRandom().nextDouble() * Math.PI * 2, d = band[0] + p.getRandom().nextDouble() * (band[1] - band[0]);
                Vec3 at = flat(level, Mth.floor(p.getX() + Math.cos(angle) * d), Mth.floor(p.getZ() + Math.sin(angle) * d));
                if (at != null) return at;
            }
        }
        Vec3 here = flat(level, p.getBlockX(), p.getBlockZ());
        return here != null ? here : p.position();
    }

    /** The middle of a flat, dry, unbuilt disk of the ring's size round x, z, or null. */
    static Vec3 flat(ServerLevel level, int x, int z) {
        int r = (int) RING, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        List<Integer> heights = new ArrayList<>();
        for (int dx = -r; dx <= r; dx += SAMPLE)
            for (int dz = -r; dz <= r; dz += SAMPLE) {
                if (dx * dx + dz * dz > r * r) continue;
                BlockPos column = new BlockPos(x + dx, 0, z + dz);
                if (!level.hasChunkAt(column)) return null;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz);
                BlockPos top = new BlockPos(x + dx, h - 1, z + dz);
                if (!level.getFluidState(top).isEmpty() || !level.getFluidState(top.above()).isEmpty()) return null;
                if (built(level.getBlockState(top))) return null;
                lo = Math.min(lo, h); hi = Math.max(hi, h);
                if (hi - lo > FLAT) return null;
                heights.add(h);
            }
        if (heights.isEmpty()) return null;
        Collections.sort(heights);
        int y = heights.get(heights.size() / 2);
        Vec3 at = SylarSightings.stand(level, x, z, y + 3, y - 3);
        return at != null ? at : new Vec3(x + .5, y, z + .5);
    }

    /** What players build with: planks, bricks, glass, cobblestone, wool and the like. Nobody fights on someone's roof. */
    private static boolean built(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.PLANKS) || state.is(net.minecraft.tags.BlockTags.WOOL)
                || state.is(net.minecraft.tags.BlockTags.STAIRS) || state.is(net.minecraft.tags.BlockTags.SLABS)
                || state.is(net.minecraft.world.level.block.Blocks.COBBLESTONE) || state.is(net.minecraft.world.level.block.Blocks.BRICKS)
                || state.is(net.minecraft.world.level.block.Blocks.GLASS) || state.is(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                || state.is(net.minecraft.tags.BlockTags.BEDS) || state.is(net.minecraft.world.level.block.Blocks.FARMLAND);
    }

    // ------------------------------------------------------------------
    // Into the ring
    // ------------------------------------------------------------------

    /** He folds {@code lead} (and everyone within {@link #PARTY} of them) to {@code site} (null: found now), and talks. */
    public static boolean begin(ServerPlayer lead, Vec3 site) {
        if (fight != null || lead.level().dimension() != Level.OVERWORLD) return false;
        if (site == null) site = site(lead);
        ServerLevel level = lead.serverLevel();
        Fight f = new Fight(level, site);
        f.party.add(lead);
        for (ServerPlayer p : level.players())
            if (p != lead && SylarEntity.counts(p) && p.distanceTo(lead) <= PARTY && !f.party.contains(p)) f.party.add(p);
        SylarEntity sylar = ModEntities.SYLAR.get().create(level);
        if (sylar == null) return false;
        Vec3 his = ground(level, site.add(0, 0, -6), site);
        sylar.moveTo(his.x, his.y, his.z, 0, 0);
        sylar.dueling(true);
        if (!level.addFreshEntity(sylar)) return false;
        GiftedMob gift = GiftedMobs.bestow(sylar, ModAbilities.TELEKINESIS_ID, Rarity.MYTHIC, true, Gift.Origin.COLLECTOR, null, "Sylar");
        if (gift == null) { sylar.discard(); return false; }
        gift.direct(true);
        float weight = 0;
        for (ServerPlayer p : f.party) weight += BossScaling.strength(p, baseline());
        weight += BossScaling.companionWeight(f.party);
        var health = sylar.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(Math.max(1, HEALTH * BossScaling.healthScale(weight) - (health.getValue() - health.getBaseValue())));
        sylar.setHealth(sylar.getMaxHealth());
        f.sylar = sylar;
        f.gift = gift;
        fight = f;
        SylarData data = SylarData.get(level.getServer());
        int i = 0;
        for (ServerPlayer p : f.party) {
            data.home(p.getUUID(), new SylarData.Home(p.level().dimension(), p.position(), p.getYRot(), p.getXRot()));
            // An arc facing him (one player straight in front), close enough to hear him out.
            double spread = f.party.size() == 1 ? 0 : -40 + 80.0 * i / (f.party.size() - 1);
            double a = Math.toRadians(spread) + Math.PI;
            Vec3 at = ground(level, his.add(Math.sin(a) * FACE, 0, -Math.cos(a) * FACE), his);
            SetPiecePayload.send(p.serverLevel(), Piece.SYLAR_ARRIVE, p.position(), p.getEyePosition(), 1, null);
            fold(p, level, at, sylar.getEyePosition());
            f.fought.add(p.getUUID());
            i++;
        }
        SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, his, his.add(0, 1.6, 0), 1, null);
        SetPiecePayload.send(level, Piece.SYLAR_DUEL_RING, site, site, (float) RING, null);
        level.playSound(null, his.x, his.y, his.z, ModSounds.SYLAR_WATCH.get(), SoundSource.HOSTILE, 1.4F, .8F);
        talk(f);
        return true;
    }

    /** The Power Level his fights are tuned for: the duel's own, where a player first meets him (and earns the Collection's ticket). */
    public static int baseline() { return HeroesEvolvedConfig.COMMON.sylarDuelPowerLevel.get(); }

    private static Vec3 ground(ServerLevel level, Vec3 at, Vec3 near) {
        Vec3 g = SylarSightings.stand(level, Mth.floor(at.x), Mth.floor(at.z), Mth.floor(near.y) + 6, Mth.floor(near.y) - 6);
        return g != null ? g : new Vec3(at.x, near.y, at.z);
    }

    private static void fold(ServerPlayer p, ServerLevel level, Vec3 at, Vec3 face) {
        Vec3 d = face.subtract(at.add(0, 1.62, 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        p.stopRiding();
        p.teleportTo(level, at.x, at.y, at.z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, at, at.add(0, 1.6, 0), 1, null);
    }

    /** What he says first, face to face: what he has seen of them, and the rule of the ring. */
    private static void talk(Fight f) {
        ServerPlayer lead = f.party.getFirst();
        SylarData.Stalk s = SylarData.get(lead.getServer()).stalk(lead.getUUID());
        boolean again = s.losses > 0;
        Dialogue.Script script = new Dialogue.Script();
        if (again) script.say("Again, then. You've rested. So have I.");
        else script.say("Here. Open ground, no walls, nobody to call. Just us.");
        script.say(s.sightings == 0 ? "You never saw me. I saw you."
                : "You saw me " + s.sightings + (s.sightings == 1 ? " time" : " times") + ". You caught me at it "
                + (s.spotted == 0 ? "never" : s.spotted == 1 ? "once" : s.spotted + " times") + ".");
        script.say(s.studied > 0 ? "The rest of the time I was reading you. " + s.studied + (s.studied == 1 ? " page." : " pages.")
                : "You never let me finish a page. I respect that.");
        script.say("I'm not taking it today. I want to see what it does when it's frightened.");
        script.say("The ring is mine. Step out of it and I'll bring you back in.");
        Dialogue.group(lead, f.party, f.sylar, Component.literal("Sylar").withStyle(ChatFormatting.DARK_RED), VOICE, script, () -> open(f));
    }

    /** The talk is over (or ran out of patience): the fight. */
    private static void open(Fight f) {
        if (fight != f || !f.talking) return;
        f.talking = false;
        f.rest = 20;
        for (ServerPlayer p : f.party) {
            // The ring's rule is a story beat: chat, not the action bar (only in-fight cues go there).
            SylarVoice.narrateNow(p, "story.heroesevolved.sylar.duel.begin");
            Dialogue.finish(p);
        }
    }

    // ------------------------------------------------------------------
    // The fight, tick by tick
    // ------------------------------------------------------------------

    /** His own tick (from {@code SylarEntity}): what he does next. */
    static void tick(SylarEntity sylar, ServerLevel level) {
        Fight f = fight;
        if (f == null || f.sylar != sylar) { sylar.discard(); return; }
        if (f.over) { sylar.setDeltaMovement(0, .22, 0); sylar.getNavigation().stop(); return; }
        List<ServerPlayer> standing = standing(f);
        ServerPlayer target = null;
        for (ServerPlayer p : sylar.unbound().prefers(standing)) if (target == null || p.distanceToSqr(sylar) < target.distanceToSqr(sylar)) target = p;
        if (target == null) { sylar.getNavigation().stop(); return; }
        sylar.getLookControl().setLookAt(target, 30, 30);
        if (f.talking) { sylar.getNavigation().stop(); return; }
        sylar.setTarget(target);
        if (yields(f)) return;
        if (f.phase == 1 && sylar.getHealth() <= sylar.getMaxHealth() * PHASE_TWO) phaseTwo(f);
        if (f.phase == 2 && sylar.tickCount % 20 == 0)
            level.playSound(null, sylar.blockPosition(), ModSounds.SYLAR_WATCH.get(), SoundSource.HOSTILE, .6F, 1.1F);
        tickHover(f);
        if (f.gift.casting()) { f.wasCasting = true; return; }
        if (f.wasCasting) {
            f.wasCasting = false;
            f.rest = REST;
            if (f.phase == 2 && sylar.getRandom().nextBoolean()) f.hover = HOVER;
        }
        if (f.rest > 0) f.rest--;
        else if (f.gift.ready() && choose(f, target)) return;
        if (f.hover <= 0) walk(sylar, target);
    }

    /** This ground, for getting loose on it ({@link Unbound}); null while he talks, or has yielded. */
    static Unbound.Ring ring(SylarEntity sylar) {
        Fight f = fight;
        if (f == null || f.sylar != sylar || f.talking || f.over) return null;
        return new Unbound.Ring() {
            @Override public List<ServerPlayer> fighters() { return standing(f); }
            @Override public boolean idle() { return !f.gift.casting() && f.hover <= 0; }
            @Override public boolean within(Vec3 at) { return horizontal(at, f.middle) <= RING - 1.5; }
            @Override public Vec3 floor(Vec3 at) { return SylarSightings.stand(f.level, Mth.floor(at.x), Mth.floor(at.z), Mth.floor(at.y) + 5, Mth.floor(at.y) - 7); }
            @Override public Vec3 middle() { return ground(f.level, f.middle, f.middle); }
        };
    }

    private static boolean choose(Fight f, ServerPlayer target) {
        SylarEntity sylar = f.sylar;
        double d = sylar.distanceTo(target);
        boolean sight = sylar.hasLineOfSight(target);
        List<MobMoves.Move> options = new ArrayList<>();
        int total = 0;
        for (String id : f.phase == 1 ? ONE : TWO) {
            MobMoves.Move move = MobMoves.byId(id);
            if (move == null || f.gift.cooling(id) || d < move.minRange() || d > move.maxRange() || move.needsSight() && !sight) continue;
            options.add(move);
            total += move.signature() ? 3 : 2;
        }
        if (options.isEmpty()) return false;
        int roll = sylar.getRandom().nextInt(total);
        MobMoves.Move pick = options.getLast();
        for (MobMoves.Move move : options) { roll -= move.signature() ? 3 : 2; if (roll < 0) { pick = move; break; } }
        if (f.hover > 0 && !pick.id().equals("dive")) { f.hover = 0; sylar.hovering(false); }
        f.gift.start(pick, target);
        return true;
    }

    private static void walk(SylarEntity sylar, ServerPlayer target) {
        double d = sylar.distanceTo(target);
        if (d > 9 && sylar.tickCount % 10 == 0) sylar.getNavigation().moveTo(target, 1.1);
        else if (d < 5) sylar.getNavigation().stop();
    }

    /** Between moves in the second phase he goes up out of reach for a few seconds: arrows, throws and fliers answer (no bullet does: SylarProjectiles). */
    private static void tickHover(Fight f) {
        SylarEntity sylar = f.sylar;
        if (f.hover <= 0) { if (sylar.is(SylarEntity.HOVERING)) sylar.hovering(false); return; }
        if (f.hover == HOVER) {
            sylar.hovering(true);
            AbilityEffects.send(f.level, Kind.FLIGHT_BURST, sylar.position(), sylar.position().add(0, 1, 0), 1.2);
        }
        f.hover--;
        sylar.getNavigation().stop();
        double floor = f.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sylar.getBlockX(), sylar.getBlockZ());
        sylar.setDeltaMovement(0, sylar.getY() < floor + 4.5 ? .2 : 0, 0);
        if (f.hover == 0) sylar.hovering(false);
    }

    /** At three quarters he gets serious: the sky, the stopped moment, the beast, and copies of himself. */
    private static void phaseTwo(Fight f) {
        f.phase = 2;
        f.sylar.stalking(true);
        for (ServerPlayer p : f.party) SylarVoice.sayNow(p, "story.heroesevolved.sylar.duel.phase_two");
        decoys(f);
    }

    private static void decoys(Fight f) {
        f.decoysAt = f.age + DECOYS_AGAIN;
        for (int i = 0; i < DECOYS; i++) {
            double a = f.sylar.getRandom().nextDouble() * Math.PI * 2, r = 6 + f.sylar.getRandom().nextDouble() * 6;
            Vec3 at = ground(f.level, f.sylar.position().add(Math.cos(a) * r, 0, Math.sin(a) * r), f.middle);
            if (at.distanceTo(f.middle) > RING - 2) at = ground(f.level, f.middle.add(Math.cos(a) * 6, 0, Math.sin(a) * 6), f.middle);
            SylarEntity copy = ModEntities.SYLAR.get().create(f.level);
            if (copy == null) continue;
            copy.moveTo(at.x, at.y, at.z, f.sylar.getYRot(), 0);
            copy.decoy(true);
            if (!f.level.addFreshEntity(copy)) continue;
            f.decoys.add(copy);
            SetPiecePayload.send(f.level, Piece.SYLAR_ARRIVE, at, at.add(0, 1.6, 0), 1, null);
        }
    }

    /** A copy struck: it was never there. */
    static void pop(SylarEntity decoy) {
        if (decoy.level() instanceof ServerLevel level) {
            AbilityEffects.send(level, Kind.TK_WAVE, decoy.position().add(0, 1, 0), decoy.getEyePosition(), .8);
            SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, decoy.position(), decoy.getEyePosition(), 1, null);
            level.playSound(null, decoy.blockPosition(), net.minecraft.sounds.SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, .7F, 1.4F);
        }
        decoy.discard();
        if (fight != null) fight.decoys.remove(decoy);
    }

    /** A reader (or a Dampener round) sees through them all at once. */
    static void reveal(ServerPlayer reader) {
        Fight f = fight;
        if (f == null) return;
        for (SylarEntity d : List.copyOf(f.decoys)) pop(d);
        if (reader != null) reader.displayClientMessage(Component.translatable("story.heroesevolved.sylar.duel.decoys_read").withStyle(ChatFormatting.GOLD), false);
    }

    /** The duel's housekeeping each server tick: the ring, who is in it, the fallen, the decoys, the clock. */
    static void serverTick(MinecraftServer server) {
        Fight f = fight;
        if (f == null) return;
        f.age++;
        if (f.sylar == null || f.sylar.isRemoved()) { cancel(server, "story.heroesevolved.sylar.duel.cancelled"); return; }
        if (f.over) {
            if (f.age >= f.leaveAt) { f.sylar.foldAway(); clear(f); }
            return;
        }
        if (f.age % RING_EVERY == 1) SetPiecePayload.send(f.level, Piece.SYLAR_DUEL_RING, f.middle, f.middle, (float) RING, null);
        f.party.removeIf(p -> p.isRemoved() || p.level() != f.level || p.getServer() != server);
        if (f.age % 20 == 0)
            for (ServerPlayer p : f.level.players())
                if (!f.party.contains(p) && SylarEntity.counts(p) && horizontal(p.position(), f.middle) <= RING) join(f, p);
        tickDown(f);
        if (f.talking && f.age >= TALK_LIMIT) open(f);
        if (!f.talking) {
            for (ServerPlayer p : List.copyOf(f.party))
                if (!f.down.containsKey(p.getUUID()) && horizontal(p.position(), f.middle) > RING + .5) reel(f, p);
            tickReels(f);
            tickDecoys(f);
            if (f.age >= TIME_LIMIT) { closing(f); return; }
            // Not lost while someone's death can still be undone: they come back into the ring (time/FixedInTime).
            if (f.party.isEmpty() && !com.jayptucker.heroesevolved.time.FixedInTime.anyReturning(f.fought)) { lost(f); return; }
        }
    }

    private static List<ServerPlayer> standing(Fight f) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : f.party) if (SylarEntity.counts(p) && !f.down.containsKey(p.getUUID())) out.add(p);
        return out;
    }

    private static double horizontal(Vec3 a, Vec3 b) { double dx = a.x - b.x, dz = a.z - b.z; return Math.sqrt(dx * dx + dz * dz); }

    /** Someone walked into his ring: they are in it now, with somewhere to go home to. */
    private static void join(Fight f, ServerPlayer p) {
        f.party.add(p);
        f.fought.add(p.getUUID());
        SylarData.get(p.getServer()).home(p.getUUID(), new SylarData.Home(p.level().dimension(), p.position(), p.getYRot(), p.getXRot()));
        SylarVoice.sayNow(p, "story.heroesevolved.sylar.duel.joined");
    }

    /** Out of the ring: a warning line from his hand to them, and then he pulls them back in. */
    private static void reel(Fight f, ServerPlayer p) {
        if (f.reeling.containsKey(p.getUUID())) return;
        f.reeling.put(p.getUUID(), f.age + REEL);
        SetPiecePayload.sendSeeded(f.level, Piece.SYLAR_REEL_MARK, f.sylar.getEyePosition(), p.getEyePosition(), 1, null, 0,
                com.jayptucker.heroesevolved.mimicry.MimicColors.index(ModAbilities.TELEKINESIS_ID.getPath()));
        SylarVoice.warn(p, "story.heroesevolved.sylar.duel.reel");
    }

    private static void tickReels(Fight f) {
        for (var it = f.reeling.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (f.age < e.getValue()) continue;
            it.remove();
            ServerPlayer p = member(f, e.getKey());
            if (p == null || !f.party.contains(p) || horizontal(p.position(), f.middle) <= RING) continue;
            Vec3 in = SylarEntity.flat(f.middle.subtract(p.position()));
            SylarEntity.push(p, in.scale(Math.min(2.4, .6 + horizontal(p.position(), f.middle) * .05)).add(0, .55, 0));
            SetPiecePayload.send(f.level, Piece.SYLAR_REEL, f.sylar.getEyePosition(), p.getEyePosition(), 1, p);
            f.level.playSound(null, p.blockPosition(), net.minecraft.sounds.SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 1, .5F);
        }
    }

    private static void tickDecoys(Fight f) {
        for (SylarEntity d : List.copyOf(f.decoys)) {
            if (d.isRemoved()) { f.decoys.remove(d); continue; }
            if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(d)) { reveal(null); return; }
            ServerPlayer near = null;
            for (ServerPlayer p : standing(f)) if (near == null || p.distanceToSqr(d) < near.distanceToSqr(d)) near = p;
            if (near == null) continue;
            d.getLookControl().setLookAt(near, 30, 30);
            if ((f.age + d.getId()) % 40 == 0) {
                double a = d.getRandom().nextDouble() * Math.PI * 2;
                Vec3 to = near.position().add(Math.cos(a) * 7, 0, Math.sin(a) * 7);
                if (horizontal(to, f.middle) < RING - 2) d.getNavigation().moveTo(to.x, to.y, to.z, 1.0);
            }
        }
        if (f.phase == 2 && f.decoys.isEmpty() && f.decoysAt >= 0 && f.age >= f.decoysAt) decoys(f);
    }

    // ------------------------------------------------------------------
    // Nobody dies here
    // ------------------------------------------------------------------

    /** A blow on him: the Collection's caps (a hit, a second, a non-player's), and never past half his health. */
    static boolean hurt(SylarEntity sylar, DamageSource source, float amount) {
        Fight f = fight;
        if (f == null || f.sylar != sylar || f.over) return false;
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) return sylar.duelDamage(source, amount);
        if (f.talking) {
            if (source.getEntity() instanceof LivingEntity a)
                SylarEntity.push(a, SylarEntity.flat(a.position().subtract(sylar.position())).scale(1.2).add(0, .4, 0));
            return false;
        }
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FLY_INTO_WALL)) return false;
        float max = sylar.getMaxHealth();
        if (!(source.getEntity() instanceof Player)) amount = Math.min(amount, SylarEntity.NON_PLAYER_CAP);
        amount = Math.min(amount, Math.max(SylarEntity.HIT_FLOOR, max * SylarEntity.HIT_CAP));
        while (!f.recent.isEmpty() && f.age - f.recent.peekFirst()[0] >= 20) f.recent.removeFirst();
        float recent = 0;
        for (float[] r : f.recent) recent += r[1];
        float allowed = f.recent.isEmpty() ? amount : max * SylarEntity.SECOND_CAP - recent;
        amount = Math.max(0, Math.min(Math.min(amount, allowed), sylar.getHealth() - max * END_AT));
        if (amount <= 0) return false;
        boolean landed = sylar.duelDamage(source, amount);
        if (landed) f.recent.addLast(new float[] {f.age, amount});
        // He yields on the blow that takes him to half, before any healing between ticks can undo it.
        if (landed) yields(f);
        return landed;
    }

    /** A fighter knocked down rather than killed: lying in the dark while he reads them, then home. */
    static void knockdown(Fight f, ServerPlayer p) {
        UUID id = p.getUUID();
        if (f.down.containsKey(id)) return;
        f.down.put(id, f.age + KNOCKDOWN);
        f.downAt.put(id, p.position());
        f.reeling.remove(id);
        p.setHealth(Math.max(1, p.getHealth()));
        p.clearFire();
        p.stopRiding();
        // Flat on their back, and from inside the daze the Wither's knockdown uses (its client lays them down too).
        p.setForcedPose(Pose.SLEEPING);
        PacketDistributor.sendToPlayer(p, new DazePayload(KNOCKDOWN, false, 0));
        p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, KNOCKDOWN + 20, 0, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, KNOCKDOWN + 20, 0, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, KNOCKDOWN, 9, false, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, KNOCKDOWN, 200, false, false, false));
        SylarVoice.sayNow(p, "story.heroesevolved.sylar.duel.knocked");
        SetPiecePayload.send(f.level, Piece.SYLAR_STUDY, f.sylar.getEyePosition(), p.getEyePosition(), 1, null);
        SylarData data = SylarData.get(p.getServer());
        SylarData.Stalk s = data.stalk(id);
        s.studied++;
        var power = SylarMoves.power(p);
        if (power != null) s.page = power;
        data.changed();
    }

    private static void tickDown(Fight f) {
        for (var it = f.down.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            ServerPlayer p = member(f, e.getKey());
            if (p == null) { it.remove(); continue; }
            Vec3 at = f.downAt.get(e.getKey());
            p.setDeltaMovement(Vec3.ZERO);
            if (at != null && p.position().distanceToSqr(at) > 1) p.teleportTo(at.x, at.y, at.z);
            if (f.age < e.getValue()) { p.setForcedPose(Pose.SLEEPING); continue; }
            it.remove();
            f.downAt.remove(e.getKey());
            f.party.remove(p);
            getUp(p);
            sendHome(p);
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 1200, 1));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 1200, 0));
            SylarVoice.narrateNow(p, "story.heroesevolved.sylar.duel.woke");
        }
    }

    /** Off their back, their sight back. */
    private static void getUp(ServerPlayer p) {
        if (p.getForcedPose() == Pose.SLEEPING) p.setForcedPose(null);
        p.removeEffect(MobEffects.BLINDNESS);
        p.removeEffect(MobEffects.DARKNESS);
    }

    /**
     * A fighter by id: the party's own {@code ServerPlayer} first (game-test and other mods' fake players are not in the
     * player list), then the list (someone who has left the party).
     */
    private static ServerPlayer member(Fight f, UUID id) {
        for (ServerPlayer p : f.party) if (p.getUUID().equals(id)) return p;
        return f.level.getServer().getPlayerList().getPlayer(id);
    }

    /** Back where he took them from (or their bed, or the world's spawn), with everything they carried. */
    public static void sendHome(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        SylarData data = SylarData.get(server);
        SylarData.Home home = data.home(p.getUUID());
        ServerLevel level = home == null ? null : server.getLevel(home.dimension());
        if (level != null) {
            p.teleportTo(level, home.at().x, home.at().y, home.at().z, home.yaw(), home.pitch());
        } else {
            BlockPos bed = p.getRespawnPosition();
            ServerLevel to = bed == null ? server.overworld() : server.getLevel(p.getRespawnDimension());
            if (to == null) to = server.overworld();
            BlockPos at = bed != null ? bed : to.getSharedSpawnPos();
            p.teleportTo(to, at.getX() + .5, at.getY() + 1, at.getZ() + .5, p.getYRot(), p.getXRot());
        }
        p.fallDistance = 0;
        p.setDeltaMovement(Vec3.ZERO);
        data.clearHome(p.getUUID());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void incoming(LivingIncomingDamageEvent event) {
        Fight f = fight;
        if (f != null && event.getEntity() instanceof ServerPlayer p && f.down.containsKey(p.getUUID())
                && !com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) event.setCanceled(true);
    }

    /** The blow that would have killed a fighter leaves them at half a heart, down. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void damage(LivingDamageEvent.Pre event) {
        Fight f = fight;
        if (f == null || !(event.getEntity() instanceof ServerPlayer p) || !f.party.contains(p)) return;
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) return;
        if (f.down.containsKey(p.getUUID())) { event.setNewDamage(0); return; }
        if (event.getNewDamage() >= p.getHealth()) {
            event.setNewDamage(Math.max(0, p.getHealth() - 1));
            knockdown(f, p);
        }
    }

    /** And if anything still kills them (a mod's own damage), they are knocked down all the same, and keep their things. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        Fight f = fight;
        if (f == null || !(event.getEntity() instanceof ServerPlayer p) || !f.party.contains(p)) return;
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(event.getSource())) return;
        event.setCanceled(true);
        p.setHealth(1);
        knockdown(f, p);
    }

    // ------------------------------------------------------------------
    // How it ends
    // ------------------------------------------------------------------

    /** Half his health gone: "Not yet. Not here." He rises and folds away; they have stood him, and he waits at the End. */
    private static void win(Fight f) {
        if (f.over) return;
        f.over = true;
        f.leaveAt = f.age + LEAVE;
        // Still directed while he folds away: an undirected boss gift at half health would turn unbound (its burst,
        // its raiders, its dark sky) in the middle of his yielding.
        if (f.gift.casting()) f.gift.falter(5);
        f.sylar.hovering(true);
        f.sylar.scenePose(SylarEntity.Pose.ONE_HAND);
        for (SylarEntity d : List.copyOf(f.decoys)) pop(d);
        standEveryoneUp(f);
        settle(f);
        MinecraftServer server = f.level.getServer();
        SylarData data = SylarData.get(server);
        for (UUID id : f.fought) {
            SylarData.Stalk s = data.stalk(id);
            boolean first = !s.duelWon && data.wins(id) == 0;
            s.duelWon = true;
            s.next = -1;
            data.clearHome(id);
            ServerPlayer p = member(f, id);
            if (p == null) continue;
            give(p, new ItemStack(ModItems.BRASS_MOVEMENT.get()));
            // His watch, the first time; a win on open ground is not a Collection win (data.wins counts those).
            if (first) give(p, new ItemStack(ModItems.SYLARS_WATCH.get()));
            SylarVoice.sayNow(p, "story.heroesevolved.sylar.duel.not_yet");
            SylarVoice.narrate(p, first ? "story.heroesevolved.sylar.duel.won_first" : "story.heroesevolved.sylar.duel.won");
            // The first duel won in the world: he leaves Hiro's sword point down in the ground (item/Relics: one ever).
            ItemStack sword = com.jayptucker.heroesevolved.item.Relics.mint(server, com.jayptucker.heroesevolved.item.Relics.Relic.HIRO_SWORD,
                    "won from Sylar by " + p.getGameProfile().getName());
            if (sword != null) {
                give(p, sword);
                SylarVoice.narrate(p, "story.heroesevolved.sylar.duel.sword");
            }
        }
        data.changed();
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) p.drop(stack, false);
    }

    /** Everyone down: he has what he came for. A rematch in some days. */
    private static void lost(Fight f) {
        MinecraftServer server = f.level.getServer();
        SylarData data = SylarData.get(server);
        long rematch = SylarStalk.now(server) + HeroesEvolvedConfigBridge.rematchDays() * SylarStalk.DAY;
        for (UUID id : f.fought) {
            SylarData.Stalk s = data.stalk(id);
            if (s.duelWon) continue;
            s.losses++;
            s.rematch = rematch;
            s.next = rematch;
            ServerPlayer p = member(f, id);
            if (p != null) SylarVoice.narrate(p, "story.heroesevolved.sylar.duel.lost");
        }
        data.changed();
        f.sylar.foldAway();
        clear(f);
    }

    /** Six minutes and nobody has won: "Closing time." Everyone goes home; no loss, and he comes again. */
    private static void closing(Fight f) {
        MinecraftServer server = f.level.getServer();
        SylarData data = SylarData.get(server);
        long again = SylarStalk.now(server) + HeroesEvolvedConfigBridge.rematchDays() * SylarStalk.DAY;
        for (ServerPlayer p : List.copyOf(f.party)) { SylarVoice.sayNow(p, "story.heroesevolved.sylar.duel.closing"); sendHome(p); }
        for (UUID id : f.fought) { SylarData.Stalk s = data.stalk(id); if (!s.duelWon) { s.rematch = again; s.next = again; } }
        data.changed();
        f.sylar.foldAway();
        clear(f);
    }

    /** Called off from outside (the off switch, an operator): everyone home with no harm done, and nothing counts. */
    public static void cancel(MinecraftServer server, String key) {
        Fight f = fight;
        if (f == null) return;
        SylarData data = SylarData.get(server);
        for (ServerPlayer p : List.copyOf(f.party)) {
            for (var effect : List.of(MobEffects.BLINDNESS, MobEffects.DARKNESS, MobEffects.MOVEMENT_SLOWDOWN, MobEffects.JUMP)) p.removeEffect(effect);
            sendHome(p);
            SylarVoice.narrateNow(p, key);
        }
        for (UUID id : f.fought) { SylarData.Stalk s = data.stalk(id); if (!s.duelWon) s.next = SylarStalk.now(server) + SylarStalk.DAY; }
        data.changed();
        if (f.sylar != null && !f.sylar.isRemoved()) f.sylar.foldAway();
        clear(f);
    }

    /** Anyone still down when it ends gets up where they lie. */
    private static void standEveryoneUp(Fight f) {
        for (UUID id : List.copyOf(f.down.keySet())) {
            ServerPlayer p = member(f, id);
            if (p != null) getUp(p);
        }
        f.down.clear();
        f.downAt.clear();
    }

    /** It's over: a rewind can't reach back across it (time/FixedInTime), so its prizes and its losses stay as they are. */
    private static void settle(Fight f) {
        com.jayptucker.heroesevolved.time.FixedInTime.settle(f.level, f.middle, RING + 16, Component.translatable("entity.heroesevolved.sylar"), f.fought);
    }

    private static void clear(Fight f) {
        settle(f);
        standEveryoneUp(f);
        for (SylarEntity d : f.decoys) if (!d.isRemoved()) d.discard();
        f.decoys.clear();
        if (f.sylar != null && !f.sylar.isRemoved()) f.sylar.discard();
        if (fight == f) fight = null;
    }

    /** Server stop: nothing in flight (homes stay saved, so they go home when they next log in). */
    public static void reset() {
        Fight f = fight;
        fight = null;
        if (f == null) return;
        standEveryoneUp(f);
        for (SylarEntity d : f.decoys) if (!d.isRemoved()) d.discard();
        if (f.sylar != null && !f.sylar.isRemoved()) f.sylar.discard();
    }

    /** Half his health gone (and the talk over): he yields now. Whether he did. */
    private static boolean yields(Fight f) {
        if (f.over || f.talking || f.sylar.getHealth() > f.sylar.getMaxHealth() * END_AT + .01F) return f.over;
        win(f);
        return true;
    }

    /** Tests and previews: take him down to {@code fraction} of his health now, as a blow would. */
    public static void woundTo(float fraction) {
        Fight f = fight;
        if (f == null) return;
        f.sylar.setHealth(f.sylar.getMaxHealth() * fraction);
        yields(f);
    }

    /** Tests and previews: the talk is over. */
    public static void skipTalk() { if (fight != null) open(fight); }
    /** For tests and previews: he picks no move for this long. */
    public static void holdOff(int ticks) { if (fight != null) fight.rest = ticks; }

    /** The config's rematch days, read in one place. */
    private static final class HeroesEvolvedConfigBridge {
        static long rematchDays() { return com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.sylarRematchDays.get(); }
    }
}
