package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flare.FlareSky;
import com.jayptucker.heroesevolved.network.PlantPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Grown;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.has;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.show;
import static com.jayptucker.heroesevolved.overgrowth.OvergrowthService.sound;

/**
 * Everything anyone has growing, on the server: who may keep how many, who sees them, whom their blossom mends, and what
 * picking one gives back. The rule of the power lives here: left alone a ripe plant mends ({@link #mend}), picked it
 * strikes ({@link #pick}).
 */
public final class Garden {
    private static final double SEEN = 112;
    private static final List<Plant> ALL = new ArrayList<>();
    private static final Map<Level, List<Grown>> SOLID = new HashMap<>();
    private record Pair(UUID owner, UUID body) {}
    private record Asked(long until, boolean foe) {}
    private static final Map<Pair, Asked> FOES = new HashMap<>();

    private Garden() {}

    // ---- Asking

    public static List<Plant> of(ServerPlayer p) { List<Plant> out = new ArrayList<>(); for (Plant g : ALL) if (g.p == p && !g.isGone()) out.add(g); return out; }
    /** Those that can be picked: everything rooted that isn't only a way across, a shelter or a fruit. */
    static List<Plant> crop(ServerPlayer p) {
        return of(p).stream().filter(g -> g.kind.counted || g.kind == Kind.POPPIES || g.kind == Kind.DAISY || g.kind == Kind.ROSE || g.kind == Kind.RUNNER && g.is(GrowthGeometry.TALL)).toList();
    }
    static List<Plant> near(Level level, Vec3 at, double radius) { List<Plant> out = new ArrayList<>(); for (Plant g : ALL) if (!g.isGone() && g.level == level && g.distance(at) <= radius) out.add(g); return out; }
    public static boolean any() { return !ALL.isEmpty(); }
    static List<Plant> all() { return List.copyOf(ALL); }
    /** What in this level a body can stand on or walk into. */
    static Collection<Grown> solids(Level level) { return SOLID.getOrDefault(level, List.of()); }
    static boolean ripening(ServerPlayer p) { for (Plant g : ALL) if (g.p == p && !g.isGone() && g.blossoming()) return true; return false; }

    /** Whether this body is one of theirs to prick; asked of {@code Allies} once a second for each, by the hedge, the mending and the strikes alike. */
    public static boolean foe(ServerPlayer p, LivingEntity t) {
        if (t == p) return false;
        long now = p.level().getGameTime();
        Pair pair = new Pair(p.getUUID(), t.getUUID());
        Asked asked = FOES.get(pair);
        if (asked == null || now >= asked.until || asked.until - now > 20) FOES.put(pair, asked = new Asked(now + 20, Casts.foe(p, t)));
        return asked.foe;
    }
    static boolean friend(ServerPlayer p, LivingEntity t) { return t == p || Allies.allied(p, t); }

    /** A flare's last days, in whichever world it hangs over ({@link FlareSky}): everything grows twice as fast, and is over twice as soon. */
    static boolean flare(ServerLevel level) { FlareSky sky = FlareSky.over(level); return sky.any() && !sky.hit() && sky.heat() > .5F; }

    /** Fire against it: a block of it, lava, or something burning that touches it. */
    static boolean fire(Plant g) {
        for (AABB box : g.body()) {
            for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(box.minX - .2, box.minY - .2, box.minZ - .2), BlockPos.containing(box.maxX + .2, Math.min(box.maxY, box.minY + 3), box.maxZ + .2)))
                if (g.level.isLoaded(at) && (g.level.getBlockState(at).is(BlockTags.FIRE) || g.level.getFluidState(at).is(FluidTags.LAVA))) return true;
            if (!g.level.getEntities((net.minecraft.world.entity.Entity) null, box.inflate(.2), e -> e.isOnFire()).isEmpty()) return true;
        }
        return false;
    }

    // ---- Planting

    /** How many they can keep at once: one for each ring they have room for. */
    static int keeps(ServerPlayer p) { return (int) BARK.capacity(p) * (has(p, "let_it_grow") ? 2 : 1); }

    static <T extends Plant> T plant(T g) {
        ServerPlayer p = g.p;
        if (g.counts) {
            List<Plant> mine = new ArrayList<>(of(p).stream().filter(o -> o.counts).toList());
            // One more, and the oldest goes to seed.
            for (int over = mine.size() + 1 - keeps(p); over > 0 && !mine.isEmpty(); over--) mine.removeFirst().wither(0);
        }
        if (has(p, "late_harvest")) g.state |= GrowthGeometry.SWELLS;
        if (BARK.surging(p) && g.kind.counted) g.growth = Math.max(g.growth, GrowthGeometry.RIPE);
        ALL.add(g);
        SOLID.computeIfAbsent(g.level, l -> new ArrayList<>()).add(g);
        Casts.start(g);
        BeforeYouKnowIt.planted(g);
        watch(g);
        sound(p, g.root, SoundEvents.ROOTED_DIRT_PLACE, .6F, 1.3F);
        for (int s = 1; s <= g.stage(); s++) { g.aged(s); aged(g, s); }
        BARK.sync(p, false);
        return g;
    }

    static void gone(Plant g, int how) {
        ALL.remove(g);
        List<Grown> solid = SOLID.get(g.level);
        if (solid != null) solid.remove(g);
        PlantPayload gone = PlantPayload.gone(g.id, how);
        for (ServerPlayer v : g.seen) Plant.send(v, gone);
        g.seen.clear();
        if (how == 0 && g.growth > 20) sound(g.p, g.root, SoundEvents.AZALEA_LEAVES_FALL, .7F, .7F);
        BARK.sync(g.p, true);
    }

    /** It has come of age. */
    static void aged(Plant g, int stage) {
        ServerPlayer p = g.p;
        Vec3 at = g.heart();
        if (!g.kind.blossoms && g.kind != Kind.CACTUS) return;
        if (g.late != null) { if (stage == 2) { BARK.sync(p, true); Regrowth.round(p, g.root, 4.5); Finds.bees(g); } return; }
        if (stage == 1) { sound(p, at, SoundEvents.AZALEA_LEAVES_PLACE, .7F, 1.1F); sound(p, at, SoundEvents.WOOD_PLACE, .35F, 1.5F); return; }
        if (!g.blossoming()) return;
        sound(p, at, SoundEvents.SPORE_BLOSSOM_PLACE, 1, 1.2F);
        sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, .5F, 1.6F);
        BARK.sync(p, true);
        Regrowth.round(p, g.root, 4.5);
        Finds.bees(g);
    }

    // ---- Picking

    /** Picked by {@code aim.by}, its planter or (Open Garden) a friend: it strikes as hard as it is old, and pays back a ring if it was ripe. */
    static void pick(Plant g, Plant.Aim aim, double more) {
        ServerPlayer p = g.p;
        if (g.isGone()) return;
        double k = GrowthGeometry.strikes(g.growth);
        if (has(p, "early_spring")) k = Math.max(k, .5);
        if (g.is(GrowthGeometry.SWELLS) && g.growth >= GrowthGeometry.SWOLLEN) k *= 1.5;
        boolean ripe = g.ripe();
        Vec3 at = g.heart();
        show(p, Piece.OG_PICK, at, at.add(aim.from(at)), ripe ? 1 : .6, null, g.stage() | g.kind.ordinal() << 2);
        sound(p, at, ripe ? SoundEvents.CAVE_VINES_PICK_BERRIES : SoundEvents.CROP_BREAK, 1, ripe ? .9F : 1.2F);
        Plant again = ripe || g.stage() > 0 ? OvergrowthNodes.perennial(g) : null;
        g.pick(aim, k * more);
        if (again != null) { again.growth = GrowthGeometry.GROWN; plant(again); }
        if (!ripe) return;
        boolean full = BARK.of(p) >= BARK.capacity(p) - .01;
        if (g.counts) BARK.give(p, 1, false);
        if (full && g.kind.counted) BARK.bud(p);
        BARK.sync(p, true);
        EvolutionTrials.advance(p, NewPowers.OVERGROWTH);
        if (has(p, "windfall")) OvergrowthNodes.windfall(p, at);
    }

    /** The one they look at, of those within {@code range}: the nearest to the middle of their view. */
    static Plant looked(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return crop(p).stream().filter(g -> g.distance(p.position()) <= range)
                .max(Comparator.comparingDouble(g -> middle(g).subtract(eye).normalize().dot(look) - middle(g).distanceTo(eye) * .002)).orElse(null);
    }
    private static Vec3 middle(Plant g) { List<AABB> body = g.body(); return body.isEmpty() ? g.heart() : body.get(body.size() / 2).getCenter(); }

    // ---- Ticking

    static void tick(MinecraftServer server) {
        if (ALL.isEmpty()) { FOES.clear(); return; }
        long now = server.overworld().getGameTime();
        if (now % 10 == 0) for (Plant g : List.copyOf(ALL)) watch(g);
        if (now % 200 == 0) FOES.values().removeIf(a -> a.until < now - 100);
        for (ServerLevel level : server.getAllLevels()) {
            if (SOLID.getOrDefault(level, List.of()).isEmpty()) continue;
            for (ServerPlayer p : level.players()) if (p.swinging && p.swingTime == 0) swung(p);
        }
        if (now % 20 == 0) mend();
        if (now % 20 == 10) thorns();
        if (now % 100 == 0) crops();
    }

    /** Tells whoever has come near of it, and forgets whoever has gone. */
    static void watch(Plant g) {
        for (ServerPlayer v : g.level.players()) {
            boolean near = v.position().distanceToSqr(g.root) < SEEN * SEEN;
            if (near && g.seen.add(v)) Plant.send(v, g.payload(v));
            else if (!near && v.position().distanceToSqr(g.root) > (SEEN + 12) * (SEEN + 12) && g.seen.remove(v)) Plant.send(v, PlantPayload.gone(g.id, PlantPayload.QUIET));
        }
        g.seen.removeIf(v -> v.isRemoved() || v.level() != g.level);
    }

    /**
     * Left alone, blossom mends: everyone on its planter's side within four blocks, half a heart a second from each plant
     * and never more than two of them at once, half that where it is dark. Nobody casts it.
     */
    private static void mend() {
        Map<LivingEntity, Integer> had = new HashMap<>();
        for (Plant g : List.copyOf(ALL)) {
            if (g.isGone() || !mends(g)) continue;
            if (!g.drunk && g.kind.counted && g.ripe() && has(g.p, "nectar"))
                g.level.players().stream().filter(f -> f != g.p && f.isAlive() && !f.isSpectator() && friend(g.p, f) && g.distance(f.position()) < 1.4).findFirst().ifPresent(f -> { g.drunk = true; nectar(g, f); });
            double reach = g.kind == Kind.TREE ? Math.max(GrowthGeometry.MENDS, GrowthGeometry.crown(g.growth, g.size) + .5) : GrowthGeometry.MENDS;
            for (LivingEntity t : Casts.friends(g.p, g.kind == Kind.HEDGE ? GrowthGeometry.along(g.path, .5) : g.root, reach + 6, true)) {
                if (g.kind == Kind.TREE ? GrowthGeometry.flat(t.position(), g.root) > reach || Math.abs(t.getY() - g.root.y) > 14 : g.distance(t.position()) > reach && g.heart().distanceTo(t.position()) > reach) continue;
                if (t.getHealth() >= t.getMaxHealth() || had.merge(t, 1, Integer::sum) > 2) continue;
                mended(g.p, t, g.is(GrowthGeometry.DIM) ? .5F : 1, top(g, t));
            }
        }
    }
    static boolean mends(Plant g) { return g.blossoming() && !(g.on != null && foe(g.p, g.on)) || g.kind == Kind.TREE && !g.is(GrowthGeometry.BARE) && has(g.p, "evergreen"); }
    private static Vec3 top(Plant g, LivingEntity t) {
        return switch (g.kind) {
            case TREE -> g.root.add(0, GrowthGeometry.tree(g.growth, g.age, g.size, g.is(GrowthGeometry.LIFT)), 0);
            case HEDGE -> GrowthGeometry.nearest(g.path, t.position()).add(0, GrowthGeometry.hedge(g.growth, g.age, g.is(GrowthGeometry.TALL)) * .8, 0);
            default -> g.heart().add(0, .4, 0);
        };
    }
    /** A few petals come down on them, and they are a little better. */
    static void mended(ServerPlayer p, LivingEntity t, float amount, Vec3 from) {
        StyleOps.heal(t, amount);
        show(p, Piece.OG_MEND, from, Casts.centre(t), 1, t);
    }

    /** Whose hedge or cane stands within {@code r} of a place, if they are a friend of {@code by} ({@code mirage/MirageReactions}). */
    public static ServerPlayer hedged(ServerPlayer by, Vec3 at, double r) {
        for (Plant g : ALL) if (!g.isGone() && g.level == by.level() && (g.kind == Kind.HEDGE || g.kind == Kind.CANE) && friend(g.p, by) && g.distance(at) < r) return g.p;
        return null;
    }

    /** Keep Off the Grass: what is ripe strikes by itself, one thorn at a time, and stays ripe. */
    private static void thorns() {
        for (Plant g : List.copyOf(ALL)) {
            if (g.isGone() || !g.ripe() || !g.kind.counted || !has(g.p, "keep_off_the_grass")) continue;
            Vec3 from = g.heart().add(0, .5, 0);
            LivingEntity foe = StyleHits.foes(g.p, g.path.isEmpty() ? g.heart() : GrowthGeometry.along(g.path, .5), 3 + GrowthGeometry.length(g.path.isEmpty() ? List.of(g.root) : g.path) * .5).stream()
                    .filter(t -> t != g.on && g.distance(t.position()) < 3 + t.getBbWidth() * .5).min(Comparator.comparingDouble(t -> g.distance(t.position()))).orElse(null);
            if (foe == null) continue;
            if (!g.path.isEmpty()) from = GrowthGeometry.nearest(g.path, foe.position()).add(0, 1.2, 0);
            thorn(g.p, from, foe, 2);
        }
    }
    static void thorn(ServerPlayer p, Vec3 from, LivingEntity t, double damage) {
        show(p, Piece.OG_THORN, from, Casts.centre(t), 1, null);
        sound(p, from, SoundEvents.ARROW_SHOOT, .4F, 1.8F);
        OvergrowthService.prick(p, t, OvergrowthService.damage(p, damage));
    }

    /** Crops and saplings beside something ripe come on faster, where its planter may build. */
    private static void crops() {
        for (Plant g : List.copyOf(ALL)) {
            if (g.isGone() || !g.blossoming()) continue;
            BlockPos root = BlockPos.containing(g.root);
            for (int i = 0; i < 6; i++) {
                BlockPos at = root.offset(g.p.getRandom().nextInt(9) - 4, g.p.getRandom().nextInt(3) - 1, g.p.getRandom().nextInt(9) - 4);
                if (!g.level.isLoaded(at)) continue;
                var s = g.level.getBlockState(at);
                if (!(s.getBlock() instanceof CropBlock || s.getBlock() instanceof SaplingBlock || s.getBlock() instanceof StemBlock) || !(s.getBlock() instanceof BonemealableBlock b)) continue;
                if (!b.isValidBonemealTarget(g.level, at, s) || !com.jayptucker.heroesevolved.effects.WorldMutationPolicy.mayAffect(g.p, g.level, at)) continue;
                b.performBonemeal(g.level, g.level.getRandom(), at, s);
                show(g.p, Piece.OG_GREEN, Vec3.atBottomCenterOf(at), Vec3.atCenterOf(at), .5, null);
                break;
            }
        }
    }

    // ---- What is done to them

    /** A swing that met a plant: its planter picks it (before Spring), a friend with an empty hand may (Open Garden), a foe hacks at it. */
    static boolean swung(ServerPlayer who) {
        Vec3 eye = who.getEyePosition(), end = eye.add(who.getLookAngle().scale(who.entityInteractionRange() + .6));
        Plant hit = null;
        double least = Double.MAX_VALUE;
        for (Plant g : ALL) {
            if (g.isGone() || g.level != who.level() || g.root.distanceToSqr(eye) > 1600) continue;
            for (AABB box : g.body()) {
                var at = box.contains(eye) ? java.util.Optional.of(eye) : box.clip(eye, end);
                if (at.isPresent() && at.get().distanceToSqr(eye) < least) { least = at.get().distanceToSqr(eye); hit = g; }
            }
        }
        if (hit == null) return false;
        if (hit.p == who) {
            if (hit.kind.counted && OvergrowthService.level(who) < 3) { pick(hit, Plant.Aim.of(who), 1); return true; }
            return false;
        }
        if (friend(hit.p, who)) {
            if (hit.kind == Kind.HOLLOW || !hit.kind.counted || !who.getMainHandItem().isEmpty() || !has(hit.p, "open_garden")) return false;
            pick(hit, Plant.Aim.of(who), 1);
            return true;
        }
        if (!foe(hit.p, who)) return false;
        hit.hacked(who, who.getAttributeValue(Attributes.ATTACK_DAMAGE) * (who.getMainHandItem().getItem() instanceof AxeItem ? 2 : 1));
        return true;
    }

    /** Whoever harms a garden: Blackthorn answers, and so do the bees that have come to it. */
    static void harmed(Plant g, LivingEntity by) {
        if (g.kind == Kind.HEDGE && g.is(GrowthGeometry.TALL)) thorn(g.p, g.nearestTo(by.getEyePosition()), by, 2.5);
        Finds.sting(g, by);
    }

    /** The first friend to touch one that has ripened drinks from it (Nectar). */
    static void nectar(Plant g, LivingEntity t) {
        if (!(t instanceof ServerPlayer f)) return;
        PlayerEnergyService.restore(f, 20);
        f.getFoodData().eat(4, .6F);
        show(g.p, Piece.OG_MEND, g.heart().add(0, .5, 0), Casts.centre(f), 1.6, f);
        sound(g.p, f.position(), SoundEvents.HONEY_DRINK, .8F, 1.3F);
        f.displayClientMessage(net.minecraft.network.chat.Component.translatable("overgrowth.heroesevolved.nectar"), true);
    }

    static void forget(ServerPlayer p) {
        for (Plant g : of(p)) g.wither(0);
        for (Plant g : ALL) g.seen.remove(p);
    }
    static void clear() { ALL.clear(); SOLID.clear(); FOES.clear(); }
}
