package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.AgedPayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.has;

/**
 * One touch: where an edge has got to on every body it is on, and the one question everything else asks,
 * {@link #old(Entity, Place)}. An edge takes a body's four {@link Place}s one after another, each at the pace of what it
 * is made of, then goes on to whoever that body is touching. With nothing new for {@link EntropyGeometry#LIVES} ticks it
 * dies; what is old stays old for {@link EntropyGeometry#STAYS} more, and then the rust drops off. Old does no harm: a
 * knock ({@link #breaks}) does, once, for everything that gave way together.
 *
 * <p>Nothing here touches a player's item stacks: "snapped" and "fallen off" are states of whoever wears them, with an
 * end. Speed and jump are transient modifiers, so nothing outlives a crash.
 */
public final class Places {
    public static final int FRESH = 0, GOING = 1, OLD = 2, GONE = 3;
    public static final ResourceKey<DamageType> GAVE_WAY = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "gave_way"));
    private static final ResourceLocation LEGS_ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "entropy_legs");
    /** The most bodies one wielder's edges are on at once. */
    private static final int MOST = 24;

    /** How a hand was laid: {@code step} is how many bodies the edge came through to get here. */
    public record How(boolean silent, boolean back, int life, boolean alone, int step) {
        public static final How TOUCH = new How(false, false, LIVES, false, 0), QUIET = new How(true, false, LIVES, false, 0), BACK = new How(false, true, LIVES * 2, false, 0),
                FINGERTIP = new How(false, false, LIVES, true, 0);
    }

    /** What an edge has made of one body. */
    public static final class Body {
        public final LivingEntity body;
        /** Whose hand it came from; null for a wielder worn out by their own. */
        public @Nullable ServerPlayer owner;
        public final int[] state = new int[4], from = {-1, -1, -1, -1};
        public final double[] done = new double[4];
        final long[] since = new long[4];
        final Stuff[] stuff = new Stuff[4];
        /** Gone, but the thing itself is still in its slot (a player's, a story's, a soldier's). */
        final boolean[] kept = new boolean[4];
        long fedAt, brokeAt = -1000, deadAt = -1, keptUntil = -1, wornUntil = -1, fellAt = -1000, slippedAt = -1000;
        int life = LIVES, step;
        boolean alone, back;
        final int seed;
        private double world = 1;
        private boolean cold, limping;
        private long syncedAt = -1000;
        private String synced = "";

        Body(LivingEntity body) { this.body = body; this.seed = body.getRandom().nextInt(1 << 16); restuff(); }
        void restuff() { for (Place at : Place.ALL) stuff[at.ordinal()] = Stuff.at(body, at); }
        public boolean dead() { return deadAt >= 0; }
        public boolean worn() { return wornUntil >= 0; }
        int count(int what) { int n = 0; for (int s : state) if (s == what) n++; return n; }
        int bits(int what) { int bits = 0; for (int i = 0; i < 4; i++) if (state[i] == what) bits |= 1 << i; return bits; }
        boolean takes(int i) { return stuff[i] != Stuff.NEVER || owner != null && has(owner, "even_gold"); }
        /** Nothing left on it to take: the next touch is the last. */
        boolean finished() {
            for (int i = 0; i < 4; i++) if (state[i] != GONE && takes(i)) return false;
            return count(GONE) > 0;
        }
        /** For how many ticks the place has been in its state. */
        public int in(Place at) { return (int) (body.level().getGameTime() - since[at.ordinal()]); }
    }

    private static final Map<UUID, Body> BODIES = new HashMap<>();
    /** Bodies an edge has just left: they aren't taken again by contact for a while, or two of them would pass it back and forth for ever. */
    private static final Map<UUID, Long> RESTED = new HashMap<>();

    private Places() {}

    private static long now(LivingEntity t) { return t.level().getGameTime(); }

    // ---- The question

    public static @Nullable Body of(@Nullable Entity e) {
        if (e == null || BODIES.isEmpty()) return null;
        Body b = BODIES.get(e.getUUID());
        return b != null && b.body == e ? b : null;
    }
    /** Is this place of it old or gone, so it doesn't do what it is for? */
    public static boolean old(@Nullable Entity e, Place place) { Body b = of(e); return b != null && b.state[place.ordinal()] >= OLD; }
    public static boolean ready(@Nullable Entity e, Place place) { Body b = of(e); return b != null && b.state[place.ordinal()] == OLD; }
    public static boolean gone(@Nullable Entity e, Place place) { Body b = of(e); return b != null && b.state[place.ordinal()] == GONE; }
    /** Anything on it ready to break. */
    public static boolean ready(@Nullable Entity e) { Body b = of(e); return b != null && b.count(OLD) > 0; }
    public static boolean any(@Nullable Entity e) { return of(e) != null; }
    public static List<Body> all() { return List.copyOf(BODIES.values()); }
    public static List<Body> by(ServerPlayer p) { List<Body> out = new ArrayList<>(); for (Body b : BODIES.values()) if (b.owner == p) out.add(b); return out; }
    /** Whose hand is on it, or null. */
    public static @Nullable ServerPlayer whose(@Nullable Entity e) { Body b = of(e); return b == null ? null : b.owner; }
    /** Whose iron has rusted, worn or carried (Aurora). */
    public static boolean rusted(LivingEntity t) {
        Body b = of(t);
        if (b != null) for (int i = 0; i < 4; i++) if (b.state[i] >= OLD && b.stuff[i].metal()) return true;
        return false;
    }

    /** Never aged: anything a player might love, and what isn't alive enough to fight. */
    public static boolean ages(ServerPlayer p, LivingEntity t) {
        if (!Casts.foe(p, t)) return false;
        if (t instanceof Animal && !(t instanceof Enemy)) return t instanceof NeutralMob n && n.isAngry() || t instanceof Mob mob && mob.getTarget() == p;
        return true;
    }
    public static boolean undead(LivingEntity t) { return t.getType().is(EntityTypeTags.UNDEAD); }

    // ---- The touch

    /** Lays a print. False if it never took (wax, gold, someone it must not be laid on). */
    public static boolean print(ServerPlayer p, LivingEntity t, Place at, How how) {
        if (!t.isAlive() || !ages(p, t)) return false;
        Body b = of(t);
        if (b != null && b.finished()) { finish(p, b); return true; }
        if (b == null || b.worn()) {
            if (by(p).size() >= MOST) return false;
            b = new Body(t);
            b.fedAt = now(t);
        }
        b.owner = p;
        b.restuff();
        int i = at.ordinal();
        if (!b.takes(i)) {
            boolean waxed = false;
            for (EquipmentSlot slot : Stuff.slots(at)) waxed |= Wax.shrug(t.getItemBySlot(slot));
            EntropyService.sound(p, Casts.centre(t), waxed ? SoundEvents.HONEYCOMB_WAX_ON : SoundEvents.ARMOR_EQUIP_GOLD.value(), 1, 1.2F);
            if (how.step == 0) EntropyService.say(p, waxed ? "entropy.heroesevolved.waxed" : "entropy.heroesevolved.gold");
            // It goes round it: somewhere else on them.
            int other = -1;
            for (Place next : Place.NEXT[i]) if (b.takes(next.ordinal()) && b.state[next.ordinal()] == FRESH) { other = next.ordinal(); break; }
            if (other < 0 || waxed) return false;
            i = other;
        }
        if (has(p, "nothing_holds")) com.jayptucker.heroesevolved.invisibility.ForceFieldService.corrode(t);
        long now = now(t);
        BODIES.put(t.getUUID(), b);
        b.deadAt = -1; b.fedAt = now; b.life = Math.max(how.life, has(p, "never_dies_out") ? WAITS : LIVES); b.alone = how.alone; b.back = how.back; b.step = how.step;
        if (b.state[i] == FRESH) { b.state[i] = GOING; b.done[i] = 0; b.since[i] = now; b.from[i] = -1; }
        else if (b.state[i] == GOING) b.done[i] = Math.min(1, b.done[i] + .45);
        if (how.alone && b.state[i] == GOING) b.done[i] = 1;
        weather(b);
        if (how.silent) { if (t instanceof Mob mob && mob.getTarget() == null) mob.setLastHurtByMob(null); }
        else if (t instanceof Mob mob && mob.getTarget() == null && !(t instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity)) mob.setTarget(p);
        sync(b, true);
        HiddenHands.printed(p, t);
        return true;
    }

    /** Every place of it old at once (Handful, Good as New's giving, coming back out of an old land). */
    public static void wither(ServerPlayer p, LivingEntity t) {
        if (!print(p, t, Place.CHEST, How.TOUCH)) return;
        Body b = of(t);
        if (b == null) return;
        // Now, not a tick later: whoever withers them may break them in the same breath.
        int last = -1;
        for (int i = 0; i < 4; i++) if (b.state[i] < OLD && b.takes(i)) { b.state[i] = OLD; b.done[i] = 1; b.since[i] = now(t); last = i; }
        if (last >= 0) settle(b, last); else sync(b, true);
    }
    // ---- What other powers do to it

    /** Sunborn's light on an old body: it dries right out, and crumbles without being struck. */
    public static void lit(ServerPlayer p, LivingEntity t) {
        Body b = of(t);
        if (b == null || b.worn() || b.owner == null || b.owner != p && !com.jayptucker.heroesevolved.team.Allies.allied(p, b.owner)) return;
        ServerPlayer by = b.owner;
        if (breaks(p, t, 15, .6) > 0) Together.did(p, NewPowers.SUNBORN, by, NewPowers.ENTROPY, "bone_dry");
    }
    /** Back out of a Worldwalker's old land, with an Entropy on their side near enough to have a hand in it: years have gone by. */
    public static void exiled(ServerPlayer walker, LivingEntity t) {
        ServerPlayer by = null;
        for (ServerPlayer p : walker.serverLevel().players()) if ((p == walker || com.jayptucker.heroesevolved.team.Allies.allied(walker, p)) && p.distanceToSqr(t) < 32 * 32 && NewPowers.wields(p, NewPowers.ENTROPY)) { by = p; break; }
        if (by == null) return;
        wither(by, t);
        Together.did(walker, NewPowers.WORLDWALKING, by, NewPowers.ENTROPY, "years_go_by");
    }

    /** One place old now, wherever the edge had got to. */
    static boolean ripen(ServerPlayer p, LivingEntity t, Place at) {
        if (!old(t, at) && !print(p, t, at, How.TOUCH)) return false;
        Body b = of(t);
        if (b == null || b.state[at.ordinal()] != GOING) return old(t, at);
        b.done[at.ordinal()] = 1;
        settle(b, at.ordinal());
        sync(b, true);
        return true;
    }
    /** A hand kept there: the edge runs {@link EntropyGeometry#KEPT} times as fast. */
    static void keep(LivingEntity t) { Body b = of(t); if (b != null) { b.keptUntil = now(t) + 2; if (b.deadAt < 0) b.fedAt = now(t); } }
    /** Old for longer than it would have been. */
    static void linger(LivingEntity t, int ticks) { Body b = of(t); if (b != null) { b.fedAt = Math.max(b.fedAt, now(t) + ticks); b.deadAt = -1; } }

    /** Takes the edges off one body; how many places it had. Gear already gone stays gone. */
    static int lift(LivingEntity t) {
        Body b = of(t);
        if (b == null) return 0;
        int had = 4 - b.count(FRESH);
        drop(b);
        return had;
    }

    /** The wielder's own: all four of theirs at once. */
    static void wear(ServerPlayer p, int ticks) {
        Body b = new Body(p);
        BODIES.put(p.getUUID(), b);
        long now = now(p);
        for (int i = 0; i < 4; i++) { b.state[i] = OLD; b.done[i] = 1; b.since[i] = now; }
        b.wornUntil = now + ticks; b.fedAt = now;
        limbs(b);
        sync(b, true);
    }
    static boolean worn(ServerPlayer p) { Body b = of(p); return b != null && b.worn(); }

    // ---- Each tick

    private static double pace(Body b, int i, long now) {
        LivingEntity t = b.body;
        double k = b.stuff[i] == Stuff.NEVER ? .4 : b.stuff[i].speed;
        if (undead(t)) k *= UNDEAD;
        if (Casts.boss(t)) k *= BOSS;
        if (now <= b.keptUntil) k *= KEPT;
        // Put on one of a Duplicator, it is shared out between all of them, and thin on each.
        k /= com.jayptucker.heroesevolved.duplication.Reactions.shares(t, b.owner);
        if (com.jayptucker.heroesevolved.aurora.AuroraField.magnetized(t)) k *= 2;
        k *= b.world;
        if (b.owner != null && Grey.GREY.surging(b.owner)) k = Math.max(k * 2, PLACE / 5.0 * (Casts.boss(t) ? .4 : 1));
        return k;
    }

    /** Rain and damp hurry it, dry air and cold hold it back, and old places are half gone already. */
    private static void weather(Body b) {
        if (!(b.body.level() instanceof ServerLevel level)) return;
        BlockPos at = b.body.blockPosition();
        var biome = level.getBiome(at);
        double k = 1;
        b.cold = biome.value().coldEnoughToSnow(at) || biome.is(Tags.Biomes.IS_ICY);
        if (b.body.isInWaterRainOrBubble() || biome.is(Tags.Biomes.IS_SWAMP) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_OCEAN)) k *= 1.5;
        else if (biome.is(Tags.Biomes.IS_DESERT) || biome.is(BiomeTags.IS_BADLANDS)) k *= .75;
        if (b.cold) k *= .75;
        if (level.dimension() == Level.NETHER) k *= .8;
        // The flare's last day and after: under that sun everything is tired already.
        if (com.jayptucker.heroesevolved.flare.FlareSky.over(level).swelter() > 0) k *= 1.35;
        // A town in the new world has only just been built.
        if (com.jayptucker.heroesevolved.town.TownStructure.planAt(level, at) != null) k *= .8;
        var old = level.structureManager();
        if (old.getStructureWithPieceAt(at, StructureTags.MINESHAFT).isValid() || old.getStructureWithPieceAt(at, StructureTags.SHIPWRECK).isValid()
                || old.getStructureWithPieceAt(at, StructureTags.RUINED_PORTAL).isValid() || old.getStructureWithPieceAt(at, StructureTags.OCEAN_RUIN).isValid()) k *= 1.35;
        b.world = k;
    }

    static void tick(MinecraftServer server) {
        if (!RESTED.isEmpty() && server.getTickCount() % 40 == 0) RESTED.values().removeIf(until -> server.overworld().getGameTime() > until);
        for (Body b : List.copyOf(BODIES.values())) tick(b);
    }

    private static void tick(Body b) {
        LivingEntity t = b.body;
        if (!t.isAlive() || t.isRemoved()) { drop(b); return; }
        long now = now(t);
        if (b.worn()) {
            if (now >= b.wornUntil) drop(b); else { if (t.isSprinting()) t.setSprinting(false); sync(b, false); }
            return;
        }
        if (b.owner == null || b.owner.isRemoved() && !b.owner.isAlive() || b.owner.level() != t.level() || !ages(b.owner, t)) { drop(b); return; }
        if ((now + b.seed) % 40 == 0) weather(b);
        boolean going = false;
        for (int i = 0; i < 4; i++) if (b.state[i] == GOING) {
            b.done[i] += pace(b, i, now) / PLACE;
            if (b.done[i] >= 1) settle(b, i); else going = true;
        }
        if (!going && !b.alone && !b.dead()) going = next(b, now);
        if (going) b.fedAt = Math.max(b.fedAt, now);
        if (!b.dead() && !b.alone && (now + b.seed) % 4 == 0 && b.count(OLD) + b.count(GONE) > 0 && spread(b)) b.fedAt = now;
        if (!b.dead() && now - b.fedAt > b.life) { b.deadAt = now; sync(b, true); }
        // What was made old stays old while its maker is near (Slow to Fade).
        if (b.dead() && has(b.owner, "slow_to_fade") && b.owner.distanceToSqr(t) < 16 * 16) b.deadAt = Math.max(b.deadAt, now - 1);
        if (b.dead() && now - b.deadAt > STAYS * (b.cold ? 2 : 1)) { recover(b); return; }
        if (t instanceof Player) {
            for (int i = 0; i < 4; i++) if (b.state[i] >= OLD && now - b.since[i] > PLAYER_MOST) { b.state[i] = FRESH; b.done[i] = 0; b.alone = true; }
            if (b.count(FRESH) == 4) { recover(b); return; }
        }
        limbs(b);
        suffer(b, now);
        sync(b, false);
    }

    /** What an old body can't do, asked of it every tick. */
    private static void suffer(Body b, long now) {
        LivingEntity t = b.body;
        EntropyEvents.jams(t);
        if (b.state[Place.LEGS.ordinal()] >= OLD) {
            if (t.isSprinting()) t.setSprinting(false);
            // Bad Step: it tries to hurry on them, and goes down.
            if (has(b.owner, "bad_step") && !Casts.boss(t) && t.onGround() && now - b.slippedAt > 90 && t.getDeltaMovement().horizontalDistance() > (t instanceof Player ? .16 : .09)) {
                b.slippedAt = now;
                if (t.getRandom().nextInt(t instanceof Player ? 1 : 3) == 0) {
                    Captives.hold(b.owner, t, Captives.How.HELD, 22);
                    EntropyService.show(b.owner, Piece.ENT_SLIP, t.position(), t.position().add(t.getLookAngle()), Math.max(.6, t.getBbHeight()), t);
                    EntropyService.sound(b.owner, t.position(), SoundEvents.PLAYER_SMALL_FALL, 1, .7F);
                }
            }
        }
        if (b.state[Place.HEAD.ordinal()] >= OLD && t instanceof Mob mob && !Casts.boss(t)) {
            LivingEntity seen = mob.getTarget();
            if (seen != null && seen.distanceToSqr(t) > 6.5 * 6.5) { mob.setTarget(null); mob.getNavigation().stop(); }
        }
    }

    /** The edge moves on to the next place of the same body; false if there is none. */
    private static boolean next(Body b, long now) {
        int from = -1;
        for (int i = 0; i < 4; i++) if (b.state[i] >= OLD && (from < 0 || b.since[i] > b.since[from])) from = i;
        if (from < 0) from = Place.CHEST.ordinal();
        for (Place to : Place.NEXT[from]) {
            int i = to.ordinal();
            if (b.state[i] != FRESH || !b.takes(i)) continue;
            b.state[i] = GOING; b.done[i] = 0; b.since[i] = now; b.from[i] = from;
            sync(b, true);
            return true;
        }
        return false;
    }

    /** Onto whoever it is touching; iron to iron over a gap (Rust Runs), and across the magnetized. */
    private static boolean spread(Body b) {
        ServerPlayer p = b.owner;
        LivingEntity t = b.body;
        boolean iron = false;
        for (int i = 0; i < 4; i++) iron |= b.state[i] >= OLD && b.stuff[i].metal();
        boolean jumps = iron && has(p, "rust_runs"), pulled = iron && com.jayptucker.heroesevolved.aurora.AuroraField.magnetized(t);
        double reach = jumps || pulled ? IRON_JUMP : TOUCHING;
        boolean any = false;
        for (LivingEntity other : t.level().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(reach), e -> e != t && e.isAlive())) {
            if (of(other) != null || RESTED.getOrDefault(other.getUUID(), 0L) > p.getServer().overworld().getGameTime() || !ages(p, other)) continue;
            Place at = Place.CHEST;
            if (!t.getBoundingBox().inflate(TOUCHING).intersects(other.getBoundingBox())) {
                at = null;
                for (Place place : Place.ALL) if (Stuff.at(other, place).metal()) { at = place; break; }
                if (at == null || !pulled && !StyleHits.exposed(p, Casts.centre(t), Casts.centre(other))) continue;
                EntropyService.show(p, Piece.ENT_LEAP, Casts.centre(t), Casts.centre(other), 1, other);
                if (pulled) Together.did(p, NewPowers.ENTROPY, com.jayptucker.heroesevolved.aurora.AuroraField.magnetizer(t), NewPowers.AURORA, "rust_belt");
            }
            if (!print(p, other, at, new How(true, false, b.life, false, b.step + 1))) continue;
            any = true;
            EntropyService.sound(p, Casts.centre(other), SoundEvents.COPPER_BULB_TURN_OFF, .5F, .8F);
        }
        return any;
    }

    /** A place has gone old. */
    private static void settle(Body b, int i) {
        b.state[i] = OLD; b.done[i] = 1; b.since[i] = now(b.body); b.fedAt = Math.max(b.fedAt, now(b.body));
        limbs(b);
        ServerPlayer p = b.owner;
        if (p != null) {
            EntropyService.sound(p, Casts.centre(b.body), b.stuff[i].metal() ? SoundEvents.CHAIN_STEP : b.stuff[i] == Stuff.WOOD ? SoundEvents.WOOD_STEP : SoundEvents.MOSS_CARPET_STEP, .8F, .6F);
            if (b.count(OLD) == 4 && has(p, "locked_up")) {
                Captives.hold(p, b.body, Captives.How.HELD, 40);
                EntropyService.sound(p, Casts.centre(b.body), SoundEvents.CHAIN_PLACE, 1, .5F);
            }
        }
        sync(b, true);
    }

    // ---- Giving way

    public static DamageSource blow(LivingEntity t, @Nullable Entity by) {
        return new DamageSource(t.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(GAVE_WAY), by, by);
    }

    /**
     * Breaks every place of {@code bits} that is old, all together: one blow of the sum, {@code k} times it, and the dust
     * of each flies home to whoever made it old. How many gave way.
     */
    public static int breaks(@Nullable LivingEntity by, LivingEntity t, int bits, double k) {
        Body b = of(t);
        if (b == null || !t.isAlive()) return 0;
        bits &= b.bits(OLD);
        if (bits == 0) return 0;
        ServerPlayer p = b.owner;
        long now = now(t);
        boolean worn = b.worn(), boss = Casts.boss(t);
        double hurt = 0;
        int n = 0, stuff = 0;
        for (int i = 0; i < 4; i++) stuff |= b.stuff[i].ordinal() << 4 + i * 4;
        for (Place at : Place.ALL) {
            int i = at.ordinal();
            if ((bits & at.bit()) == 0) continue;
            n++; hurt += at.hurt;
            b.state[i] = GONE; b.done[i] = 1; b.since[i] = now;
            b.kept[i] = !takeOff(t, at, b.stuff[i]);
        }
        b.fedAt = Math.max(b.fedAt, now);
        limbs(b);
        sync(b, true);
        Vec3 c = Casts.centre(t);
        // The heart of it: the thing sags and all of it falls, then the blow lands with the last of it.
        ServerLevel level = (ServerLevel) t.level();
        com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(level, Piece.ENT_FALLS, c, by == null ? c : c.add(c.subtract(Casts.centre(by)).normalize()), (float) Math.clamp(t.getBbHeight(), .3, 12), t, 0, bits | stuff);
        level.playSound(null, c.x, c.y, c.z, b.stuff[Integer.numberOfTrailingZeros(bits)].metal() ? SoundEvents.ITEM_BREAK : SoundEvents.DECORATED_POT_SHATTER, net.minecraft.sounds.SoundSource.PLAYERS, 1, .7F + n * .06F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GRAVEL_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 1, .6F);
        if (p != null) {
            Grey.GREY.home(p, c, n);
            EvolutionTrials.advance(p, NewPowers.ENTROPY, n);
            if ((bits & Place.HEAD.bit()) != 0) Captives.hold(p, t, Captives.How.HELD, 20);
            if ((bits & Place.LEGS.bit()) != 0) { Captives.hold(p, t, Captives.How.ROOTED, 30); b.fellAt = now; }
        } else if (worn && (bits & Place.LEGS.bit()) != 0 && t instanceof ServerPlayer self) knees(self);
        if (!worn && k > 0) {
            double most = t instanceof Player ? .5 : 1;
            LivingEntity striker = by != null ? by : p;
            double amount = hurt * k * most * (p == null ? 1 : EntropyService.damage(p, 1));
            if (boss) amount = Math.min(amount, Math.max(20, t.getMaxHealth() * .08));
            StyleHits.hurt(t, blow(t, striker), (float) amount);
        }
        if (p != null) com.jayptucker.heroesevolved.overgrowth.ComeUpRoses.ruin(p, t.position(), (n + 1) / 2, .7);
        if (p != null && has(p, "dominoes") && ((bits & Place.LEGS.bit()) != 0 || !t.isAlive())) fell(p, t);
        return n;
    }

    /** Dominoes: whatever falls passes its edge to what it falls on. */
    static void fell(ServerPlayer p, LivingEntity t) {
        for (LivingEntity other : StyleHits.foes(p, t.position().add(0, t.getBbHeight() * .3, 0), 2.6 + t.getBbWidth())) if (other != t && of(other) == null) {
            print(p, other, Place.LEGS, How.QUIET);
            EntropyService.show(p, Piece.ENT_LEAP, Casts.centre(t), other.position().add(0, .5, 0), 1, other);
        }
    }

    /** On one knee with it. */
    static void knees(ServerPlayer p) {
        com.jayptucker.heroesevolved.combat.StyleMotion.push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 30, 5, false, false, true));
        com.jayptucker.heroesevolved.network.ArmPosePayload.show(p, com.jayptucker.heroesevolved.ability.ArmPose.ENT_KNEES, 30);
    }

    /**
     * What a monster wore there is gone for good, a nugget or two of it left. False if it stays in its slot: a player's,
     * one that came from a player, a story's, and our own soldiers', whose bodies need what they carry.
     */
    private static boolean takeOff(LivingEntity t, Place at, Stuff stuff) {
        if (!(t instanceof Mob mob) || mob instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity || mob.isPersistenceRequired() || mob.hasCustomName()
                || Casts.boss(t) || net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t.getType()).getNamespace().equals(HeroesEvolved.MOD_ID)) return bare(t, at);
        boolean metal = false;
        for (EquipmentSlot slot : Stuff.slots(at)) {
            ItemStack worn = mob.getItemBySlot(slot);
            if (worn.isEmpty()) continue;
            metal |= Stuff.of(worn, Stuff.FLESH).metal();
            mob.setItemSlot(slot, ItemStack.EMPTY);
        }
        if (metal && mob.level().getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) mob.spawnAtLocation(new ItemStack(Items.IRON_NUGGET, 1 + mob.getRandom().nextInt(2)));
        return true;
    }
    private static boolean bare(LivingEntity t, Place at) { for (EquipmentSlot slot : Stuff.slots(at)) if (!t.getItemBySlot(slot).isEmpty()) return false; return true; }

    /** All four gone, and a hand on it once more. */
    private static void finish(ServerPlayer p, Body b) {
        LivingEntity t = b.body;
        Vec3 c = Casts.centre(t);
        EntropyService.sound(p, c, SoundEvents.SAND_BREAK, 1.4F, .5F);
        if (t instanceof Player || Casts.boss(t)) {
            double amount = t instanceof Player ? 8 : Math.clamp(t.getMaxHealth() * .08, 24, 90) * Math.max(1, NewPowers.grown(EntropyService.level(p)) * .7);
            EntropyService.show(p, Piece.ENT_FALLS, c, c.add(0, 1, 0), t.getBbHeight(), t, 15);
            recover(b);
            StyleHits.hurt(t, blow(t, p), (float) amount);
            Grey.GREY.home(p, c, 2);
            return;
        }
        ash(p, t);
    }

    /** It falls to ash where it stands. */
    static void ash(ServerPlayer p, LivingEntity t) {
        Vec3 at = t.position();
        float yaw = t.yBodyRot;
        EntropyService.show(p, Piece.ENT_ASH, at, at.add(Vec3.directionFromRotation(0, yaw)), Math.clamp(t.getBbHeight(), .3, 12), t, t.getId() & 0xFFFF);
        EntropyService.sound(p, at, SoundEvents.SAND_FALL, 1.5F, .5F);
        t.invulnerableTime = 0;
        // What shields it from a blow doesn't stand: it is falling apart, not being struck.
        StyleHits.hurt(t, blow(t, p), Math.max(40, (t.getHealth() + t.getAbsorptionAmount()) * 4));
        Grey.GREY.home(p, Casts.centre(t), 1);
        if (!t.isAlive()) { fallen(p, t); if (has(p, "whats_left")) Remains.stand(p, t, at, yaw); }
    }
    private static void fallen(ServerPlayer p, LivingEntity t) { if (has(p, "dominoes")) fell(p, t); Body b = of(t); if (b != null) drop(b); }

    // ---- What it costs them

    private static void limbs(Body b) {
        boolean bad = b.state[Place.LEGS.ordinal()] >= OLD && !Casts.boss(b.body);
        if (bad == b.limping) return;
        b.limping = bad;
        var speed = b.body.getAttribute(Attributes.MOVEMENT_SPEED);
        var jump = b.body.getAttribute(Attributes.JUMP_STRENGTH);
        if (speed != null) { speed.removeModifier(LEGS_ID); if (bad) speed.addTransientModifier(new AttributeModifier(LEGS_ID, -.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)); }
        if (jump != null) { jump.removeModifier(LEGS_ID); if (bad) jump.addTransientModifier(new AttributeModifier(LEGS_ID, -.96, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)); }
    }

    /** The rust drops off. A soldier's gear that gave way is gone for good all the same. */
    private static void recover(Body b) {
        boolean lost = false;
        if (!(b.body instanceof Player) && !Casts.boss(b.body)) for (int i = 0; i < 4; i++) lost |= b.state[i] == GONE && b.kept[i];
        RESTED.put(b.body.getUUID(), b.body.level().getServer().overworld().getGameTime() + 400);
        if (!lost) { drop(b); return; }
        for (int i = 0; i < 4; i++) if (b.state[i] != GONE || !b.kept[i]) { b.state[i] = FRESH; b.done[i] = 0; }
        b.alone = true;
        // Nothing more to run: it waits, unchanged, for as long as they stand.
        b.deadAt = now(b.body); b.cold = false;
        limbs(b);
        sync(b, true);
    }

    private static void drop(Body b) {
        if (BODIES.remove(b.body.getUUID(), b)) {
            for (int i = 0; i < 4; i++) b.state[i] = FRESH;
            limbs(b);
            send(b);
        }
    }

    // ---- Telling everyone

    private static AgedPayload payload(Body b) {
        long now = now(b.body);
        int[] packed = new int[4], ticks = new int[4];
        for (int i = 0; i < 4; i++) {
            packed[i] = b.state[i] | b.stuff[i].ordinal() << 2 | b.from[i] + 1 << 6 | (int) Math.round(Math.clamp(b.done[i], 0, 1) * 100) << 9;
            ticks[i] = b.state[i] == GOING ? (int) Math.ceil((1 - b.done[i]) * PLACE / pace(b, i, now)) : (int) Math.min(4000, now - b.since[i]);
        }
        return new AgedPayload(b.body.getId(), b.seed, (b.back ? 1 : 0) | (b.dead() ? 2 : 0) | (b.worn() ? 4 : 0), packed, ticks);
    }

    private static void sync(Body b, boolean force) {
        long now = now(b.body);
        if (!force && now - b.syncedAt < 10) return;
        StringBuilder key = new StringBuilder().append(b.dead()).append(b.worn());
        for (int i = 0; i < 4; i++) key.append(b.state[i]).append(b.stuff[i].ordinal()).append(b.state[i] == GOING ? Math.round(pace(b, i, now) * 10) : 0).append(';');
        if (now - b.syncedAt < 60 && key.toString().equals(b.synced)) return;
        b.synced = key.toString(); b.syncedAt = now;
        send(b);
    }
    private static void send(Body b) {
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(b.body, payload(b)); } catch (RuntimeException ignored) { /* A game-test fake player has no connection. */ }
    }
    static void tell(ServerPlayer to, Entity seen) { Body b = of(seen); if (b != null) PacketDistributor.sendToPlayer(to, payload(b)); }

    static void left(Entity e) { Body b = of(e); if (b != null) drop(b); }
    /** Its maker is gone: everything of theirs is as it was. */
    static void forget(ServerPlayer p) { for (Body b : List.copyOf(BODIES.values())) if (b.owner == p || b.body == p) drop(b); }
    static void clear() { for (Body b : List.copyOf(BODIES.values())) { for (int i = 0; i < 4; i++) b.state[i] = FRESH; limbs(b); } BODIES.clear(); RESTED.clear(); }
}
