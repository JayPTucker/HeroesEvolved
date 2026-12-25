package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.CircuitPayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * The line an electrokinetic lays and the moment it closes: the rule the whole power is made of. One for each of them, an
 * ordered list of {@link Post posts} (bodies, blocks, a hanging knot) with its owner at one end. Striking a foe puts it on
 * ({@link #link}); striking it again winds another turn round it; each turn is a rung off the back ({@link Rungs}). An open
 * line harms nobody. {@link #close} strikes everything on it on the same tick, harder the more there is, and every rung comes
 * home. No move keeps a list of its own of who is linked: they all ask this.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Circuit {
    /** What closed it: a palm to the floor, a palm that stays there, the sky, a runner in passing, Arc Flash, the last rung going out, or its owner drinking it. */
    public enum How { PALM, KEEP, SKY, RIDE, FLASH, LAST_RUNG, DRINK }

    public static final class Post {
        public final LivingEntity body;
        public final BlockPos block;
        /** A knot of ball lightning hung in the air, which the line bends round. */
        final Knots.Knot knot;
        public final boolean friend;
        public int turns;
        /** Rungs it holds. */
        int paid;
        boolean fumbled;
        private int still;
        Post(LivingEntity body, BlockPos block, Knots.Knot knot, boolean friend) { this.body = body; this.block = block; this.knot = knot; this.friend = friend; }
        public Vec3 at() { return body != null ? Casts.centre(body) : knot != null ? knot.at : Vec3.atCenterOf(block); }
        boolean foe() { return body != null && !friend; }
    }

    private static final Map<UUID, Circuit> ALL = new HashMap<>();

    final ServerPlayer p;
    final ServerLevel level;
    private final List<Post> posts = new ArrayList<>();
    /** The last foe on it is the first as well (Merry-Go-Round). */
    boolean loop;
    private long due = -1, again = -1, sent = -1000;
    private double share, echo;
    private How how;
    private LivingEntity first;
    private boolean kept, dirty;
    /** Bodies the last closing struck, for a palm that keeps it closed. */
    private List<LivingEntity> struck = List.of();

    private Circuit(ServerPlayer p) { this.p = p; this.level = p.serverLevel(); }

    // ---- Asking

    public static Circuit of(ServerPlayer p) { Circuit c = ALL.get(p.getUUID()); return c != null && c.p == p ? c : null; }
    public static boolean open(ServerPlayer p) { Circuit c = of(p); return c != null && !c.posts.isEmpty(); }
    public static boolean on(ServerPlayer p, LivingEntity t) { return turns(p, t) > 0; }
    public static int turns(ServerPlayer p, LivingEntity t) { Circuit c = of(p); Post post = c == null ? null : c.post(t); return post == null ? 0 : post.turns; }
    public static List<LivingEntity> foes(ServerPlayer p) { Circuit c = of(p); return c == null ? List.of() : c.posts.stream().filter(Post::foe).map(x -> x.body).toList(); }
    public static List<Post> posts(ServerPlayer p) { Circuit c = of(p); return c == null ? List.of() : List.copyOf(c.posts); }
    /** Everyone's line that this body is on, except as a friend. */
    public static List<ServerPlayer> holding(LivingEntity t) {
        if (ALL.isEmpty()) return List.of();
        List<ServerPlayer> out = new ArrayList<>();
        for (Circuit c : ALL.values()) { Post x = c.post(t); if (x != null && x.foe()) out.add(c.p); }
        return out;
    }
    public static boolean closing(ServerPlayer p) { Circuit c = of(p); return c != null && c.due >= 0; }
    /** The line's points in order, its owner's hands first: for what crosses it, rides it or listens along it. */
    static List<Vec3> path(ServerPlayer p) {
        Circuit c = of(p);
        if (c == null || c.posts.isEmpty()) return List.of();
        List<Vec3> out = new ArrayList<>(c.posts.size() + 1);
        out.add(StyleHits.chest(p));
        for (Post post : c.posts) out.add(post.at());
        return out;
    }
    static List<Circuit> all() { return List.copyOf(ALL.values()); }

    private Post post(LivingEntity t) { for (Post post : posts) if (post.body == t) return post; return null; }
    private static Circuit make(ServerPlayer p) {
        Circuit c = of(p);
        if (c == null) ALL.put(p.getUUID(), c = new Circuit(p));
        return c;
    }
    private static long now(ServerPlayer p) { return Reserve.now(p); }

    /** Foes near a point that current could reach: nobody standing on what doesn't conduct. */
    static List<LivingEntity> within(ServerPlayer p, Vec3 at, double radius) {
        return StyleHits.foes(p, at, radius).stream().sorted(java.util.Comparator.comparingDouble(t -> t.position().distanceToSqr(at))).toList();
    }

    // ---- Laying it

    /**
     * Puts {@code t} on the line, or winds it again if it is there: {@code turns} turns for a rung each, or for nothing when
     * {@code free}. False when no rung was home to lay it with (the blow still landed; it just left nothing behind).
     */
    public static boolean link(ServerPlayer p, LivingEntity t, int turns, boolean free) {
        if (t == p || !t.isAlive() || Rungs.RUNGS.spent(p) || t.level() != p.level()) return false;
        boolean friend = !StyleHits.hostile(p, t);
        if (friend && !Allies.allied(p, t)) return false;
        Circuit c = make(p);
        Post post = c.post(t);
        if (post == null && c.posts.size() >= MOST_POSTS || post != null && post.friend) return false;
        boolean surging = Rungs.RUNGS.surging(p);
        int paid = free || surging ? 0 : Rungs.RUNGS.lay(p, friend ? 1 : turns);
        if (paid == 0 && !free && !surging) { ElectroMoves.say(p, "electro.heroesevolved.no_rungs"); c.drop(); return false; }
        int wound = free || surging ? turns : paid;
        if (ElectroMoves.has(p, "heavy_gauge")) wound *= 2;
        boolean fresh = post == null;
        if (fresh) { post = new Post(t, null, null, friend); c.posts.add(post); }
        else if (c.posts.indexOf(post) == 0 && c.posts.size() >= 3 && !c.loop) { c.loop = true; Sparks.merryGoRound(p); }
        post.turns += friend ? 1 : wound; post.paid += paid;
        c.laid(post.at(), fresh);
        return true;
    }

    /** Puts a block on the line: a machine, a battery, a lamp, a door, a metal floor. */
    public static boolean linkBlock(ServerPlayer p, BlockPos pos) {
        if (Rungs.RUNGS.spent(p)) return false;
        Circuit c = make(p);
        if (c.posts.size() >= MOST_POSTS || c.posts.stream().anyMatch(x -> pos.equals(x.block))) { c.drop(); return false; }
        BlockState state = p.serverLevel().getBlockState(pos);
        boolean free = ElectroMoves.has(p, "extension_lead") && (GridDisruption.isMachine(p.level(), pos) || Conduction.conductive(state)
                || !GridDisruption.storages(p.level(), pos, state, null).isEmpty());
        int paid = free || Rungs.RUNGS.surging(p) ? 0 : Rungs.RUNGS.lay(p, 1);
        if (paid == 0 && !free && !Rungs.RUNGS.surging(p)) { ElectroMoves.say(p, "electro.heroesevolved.no_rungs"); c.drop(); return false; }
        Post post = new Post(null, pos.immutable(), null, false);
        post.turns = 1; post.paid = paid;
        c.posts.add(post);
        ElectroNodes.touched(p, pos);
        c.laid(post.at(), true);
        return true;
    }

    static void linkKnot(ServerPlayer p, Knots.Knot knot, int paid) {
        Circuit c = make(p);
        if (c.posts.size() >= MOST_POSTS) return;
        Post post = new Post(null, null, knot, false);
        post.turns = 1; post.paid = paid;
        c.posts.add(post);
        c.laid(post.at(), true);
    }

    private void laid(Vec3 at, boolean fresh) {
        level.playSound(null, at.x, at.y, at.z, fresh ? SoundEvents.COPPER_BULB_TURN_ON : SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, .6F, fresh ? 1.7F : 1.5F);
        dirty = true;
        ElectroMoves.flag(p, ElectroMoves.LINE, true);
        // Before the palm that closes it opens at Level 3, the last rung going out does it; and Hair Trigger does it by numbers.
        int foes = (int) posts.stream().filter(Post::foe).count();
        boolean last = ElectroMoves.level(p) < 3 && Rungs.RUNGS.home(p) == 0 && !Rungs.RUNGS.surging(p);
        if (due < 0 && foes > 0 && (last || fresh && foes % 4 == 0 && ElectroMoves.has(p, "hair_trigger"))) begin(1, How.LAST_RUNG, null, last ? 8 : CLOSE_FRONT);
    }

    // ---- Closing it

    /** Closes it: the front runs, and {@link ElectroGeometry#CLOSE_FRONT} ticks on everything is struck. {@code first} takes the weight of all of it. */
    public static boolean close(ServerPlayer p, double share, How how, LivingEntity first) {
        Circuit c = of(p);
        if (c == null || c.posts.isEmpty() || c.due >= 0 && c.how != How.LAST_RUNG) return false;
        c.begin(share, how, first, CLOSE_FRONT);
        return true;
    }

    private void begin(double share, How how, LivingEntity first, int ticks) {
        this.share = share; this.how = how; this.first = first; due = now(p) + ticks;
        if (ticks <= CLOSE_FRONT) send(CircuitPayload.CLOSING);
    }

    /** What it all adds up to: every turn on it, what else stands on the same metal or water, and the batteries. */
    private double load(List<Post> on, boolean spend) {
        double load = on.stream().filter(Post::foe).mapToInt(x -> x.turns).sum();
        return load + battery(spend) / (double) RF_A_FOE;
    }

    /** The Forge Energy the line can pour in, out of the batteries on it (and the one a Substation keeps on it). */
    private int battery(boolean spend) {
        int left = RF_MOST;
        List<BlockPos> cells = new ArrayList<>();
        for (Post post : posts) if (post.block != null) cells.add(post.block);
        BlockPos far = ElectroNodes.substation(p);
        if (far != null && !cells.contains(far)) cells.add(far);
        for (BlockPos pos : cells) {
            if (left <= 0) break;
            if (!level.hasChunkAt(pos) || !ElectroMachines.permitted(p, level, pos)) continue;
            for (IEnergyStorage cell : GridDisruption.storages(level, pos, level.getBlockState(pos), level.getBlockEntity(pos))) {
                try { left -= cell.extractEnergy(left, !spend); } catch (RuntimeException broken) { HeroesEvolved.LOGGER.debug("A battery on the line would not give", broken); }
                if (left <= 0) break;
            }
        }
        return RF_MOST - left;
    }

    private void strike(double share, boolean echo) {
        // Whoever stands on the same metal, or in the same water, was on the line all along.
        List<Post> on = new ArrayList<>(posts);
        for (Post post : posts) {
            if (!post.foe() && post.block == null) continue;
            for (LivingEntity t : post.body != null ? Conduction.sharing(p, post.body) : Conduction.sharing(p, level, post.block)) {
                if (on.size() >= MOST_POSTS + SURGE_MOST_HITS || on.stream().anyMatch(x -> x.body == t)) continue;
                Post joined = new Post(t, null, null, false); joined.turns = 1;
                on.add(joined);
                ElectroGeometry.show(level, com.jayptucker.heroesevolved.styles.Piece.ELECTRO_ARC, post.at(), joined.at(), 1, null);
            }
        }
        if (how == How.DRINK) { drink(on); return; }
        double load = load(on, !echo), grown = NewPowers.grown(ElectroMoves.level(p));
        List<LivingEntity> hit = new ArrayList<>();
        int turns = 0;
        Vec3 middle = Vec3.ZERO;
        for (Post post : on) {
            if (post.block != null) { ElectroNodes.work(p, level, post.block); continue; }
            if (post.friend) { ElectroNodes.light(p, post.body); continue; }
            LivingEntity t = post.body;
            if (t == null || !t.isAlive() || t.level() != level || !StyleHits.hostile(p, t)) continue;
            Vec3 c = post.at();
            // A creeper with that much in it is charged, and it knows who by.
            if (t instanceof Creeper creeper && !creeper.isPowered() && Sparks.badIdea(p, creeper)) { hit.add(t); continue; }
            double damage = ElectroGeometry.closing(load, post.turns) * share * grown * (t == first ? 1.6 : 1);
            Conduction.quietly(() -> ElectroService.shock(p, t, (float) damage, true));
            hit.add(t); turns += post.turns; middle = middle.add(c);
            if (!Casts.boss(t)) StyleHits.shove(t, new Vec3(0, .18, 0).add(t.getDeltaMovement().multiply(.3, .5, .3)));
        }
        struck = hit;
        if (!hit.isEmpty()) {
            middle = middle.scale(1.0 / Math.max(1, hit.size()));
            double size = Math.min(1, load / 8);
            level.playSound(null, middle.x, middle.y, middle.z, ModSounds.ELECTRO_BOLT.get(), SoundSource.PLAYERS, (float) (1 + size * .6), (float) (1.1 - size * .2));
            if (load >= 4) level.playSound(null, middle.x, middle.y, middle.z, ModSounds.ELECTRO_THUNDER.get(), SoundSource.PLAYERS, (float) (.5 + size), 1);
            CameraShakePayload.sendAround(level, middle, 18, (float) (.12 + size * .5), 6);
            if (load >= 5) ScreenTintPayload.sendAround(level, middle, 18, 0x2EDCEBFF, 4, ScreenTintPayload.Style.FLASH);
            for (int i = 0; i < Math.min(3, hit.size()); i++) ElectroService.flashLight(level, Casts.centre(hit.get(i)), 4);
            Rungs.RUNGS.glow(p, FLASH_FED * hit.size());
            if (Rungs.RUNGS.ready(p) && !echo) ElectroMoves.say(p, "electro.heroesevolved.flash_ready");
            com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, Rungs.RUNGS.power());
            if (hit.size() >= 3) com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, Rungs.RUNGS.power());
        }
    }

    /** It ran into its owner instead: stamina, rungs, and whatever the foes on it were wearing that holds a charge. */
    private void drink(List<Post> on) {
        double got = 0;
        for (Post post : on) if (post.foe() && StyleHits.hostile(p, post.body)) {
            got += 4 + ElectroNodes.emptySuit(p, post.body);
            Conduction.quietly(() -> ElectroService.shock(p, post.body, (float) (BOLT * .5 * NewPowers.grown(ElectroMoves.level(p))), true));
        }
        int rf = battery(true);
        got += rf / 2000.0;
        com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, (int) Math.min(60, Math.round(got)));
        if (rf > 0) Rungs.RUNGS.jumpStart(p);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_UP.get(), 1, 1.15F);
        ScreenTintPayload.send(p, 0x405588FF, 10, ScreenTintPayload.Style.VIGNETTE);
    }

    /** The palm stays down: still closed, a quarter of the blow again twice a second, and nobody on it can move but a boss. */
    boolean keep(int age) {
        if (due >= 0) return true;
        if (!kept) { kept = true; send(CircuitPayload.KEPT); }
        for (LivingEntity t : struck) if (t.isAlive() && t.level() == level) {
            if (age % 5 == 0) com.jayptucker.heroesevolved.newpower.Captives.hold(p, t, com.jayptucker.heroesevolved.newpower.Captives.How.HELD, 10);
            if (age % 10 == 0) Conduction.quietly(() -> ElectroService.shock(p, t, (float) (ElectroGeometry.closing(struck.size(), 1) * .25 * NewPowers.grown(ElectroMoves.level(p))), true));
        }
        return struck.stream().anyMatch(LivingEntity::isAlive);
    }
    void letGo() { kept = false; clear(true); }

    /** Takes everything off it. {@code home}: the rungs come straight back; otherwise they find their way. */
    void clear(boolean home) {
        int paid = posts.stream().mapToInt(x -> x.paid).sum();
        if (home) Rungs.RUNGS.home(p, paid); else Rungs.RUNGS.drop(p, paid);
        posts.clear(); loop = false; due = -1; again = -1; kept = false; struck = List.of(); first = null;
        send(CircuitPayload.OPEN);
        drop();
    }
    private void drop() { if (posts.isEmpty() && due < 0 && again < 0) { ALL.remove(p.getUUID(), this); ElectroMoves.flag(p, ElectroMoves.LINE, false); } }

    private void remove(Post post, boolean snapped) {
        posts.remove(post);
        if (posts.size() < 3) loop = false;
        Rungs.RUNGS.drop(p, post.paid);
        dirty = true;
        if (!snapped) return;
        Vec3 at = post.at();
        ElectroGeometry.show(level, com.jayptucker.heroesevolved.styles.Piece.ELECTRO_PULSE, at, at, .7, null);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, .7F, 1.6F);
    }
    /** Off the line, and its rung on the way home. */
    public static void unlink(ServerPlayer p, LivingEntity t) { Circuit c = of(p); Post post = c == null ? null : c.post(t); if (post != null) c.remove(post, true); }

    // ---- Its life between

    private boolean tick() {
        if (!p.isAlive() || p.serverLevel() != level || !NewPowers.wields(p, Rungs.RUNGS.power())) return false;
        long now = now(p);
        if (due >= 0 && now >= due) {
            due = -1;
            boolean keeps = how == How.KEEP;
            if (how == How.LAST_RUNG) send(CircuitPayload.CLOSING);
            echo = loop ? share * .5 : 0;
            strike(share, false);
            if (how == How.DRINK) send(CircuitPayload.DRUNK);
            if (echo > 0) again = now + 6;
            else if (!keeps) { clear(true); return !posts.isEmpty(); }
        }
        if (again >= 0 && now >= again) { again = -1; send(CircuitPayload.CLOSING); strike(echo, true); clear(true); return false; }
        if (due < 0 && again < 0 && !kept) live(now);
        if (posts.isEmpty()) { if (dirty) send(CircuitPayload.OPEN); return false; }
        if (dirty || now - sent >= 100) send(due >= 0 ? CircuitPayload.CLOSING : kept ? CircuitPayload.KEPT : CircuitPayload.OPEN);
        return true;
    }

    private void live(long now) {
        double reach = LINE_REACH * (level.isRaining() && level.canSeeSky(p.blockPosition()) ? 1.5 : 1);
        boolean pulls = ElectroMoves.has(p, "nobody_gets_off");
        for (Post post : List.copyOf(posts)) {
            LivingEntity t = post.body;
            if (t != null && (!t.isAlive() || t.isRemoved() || t.level() != level) || post.knot != null && post.knot.over()
                    || post.block != null && level.hasChunkAt(post.block) && level.getBlockState(post.block).isAir()) { remove(post, false); continue; }
            // Crouch still for a second and it runs into the ground.
            if (t instanceof ServerPlayer other && post.foe()) {
                post.still = other.isShiftKeyDown() && other.getDeltaMovement().horizontalDistanceSqr() < .01 ? post.still + 1 : 0;
                if (post.still >= 20) remove(post, true);
            }
        }
        if (posts.isEmpty()) return;
        if (posts.getFirst().at().distanceToSqr(p.position()) > LEASH * LEASH) { remove(posts.getFirst(), true); return; }
        for (int i = 1; i < posts.size(); i++) {
            Post a = posts.get(i - 1), b = posts.get(i);
            Vec3 gap = b.at().subtract(a.at());
            double far = gap.length();
            if (far <= reach) continue;
            if (!pulls || far > reach + 14) { remove(b, true); i--; continue; }
            // Nobody gets off: whichever can be moved is hauled back toward the other.
            Vec3 in = gap.scale(1 / far);
            if (b.foe() && !Casts.boss(b.body)) StyleHits.shove(b.body, in.scale(-.75).add(0, .12, 0));
            if (a.foe() && !Casts.boss(a.body)) StyleHits.shove(a.body, in.scale(b.foe() && !Casts.boss(b.body) ? .35 : .75).add(0, .12, 0));
        }
        if (now % 10 == 0 && ElectroMoves.has(p, "static_cling")) cling();
        if (now % 40 == 0) { Vec3 at = posts.get(level.random.nextInt(posts.size())).at(); level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, .16F, 1.5F); }
    }

    /** Static Cling: a foe on the line that brushes against another brings it on too. */
    private void cling() {
        for (Post post : List.copyOf(posts)) if (post.foe())
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, post.body.getBoundingBox().inflate(.6), t -> StyleHits.hostile(p, t) && post(t) == null)) {
                if (link(p, t, 1, true)) return;
            }
    }

    // ---- What it does to those on it

    /** Twitch: the first blow somebody on the line throws goes wide, and a shot drops out of the air. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        if (ALL.isEmpty() || event.getAmount() <= 0 || !(event.getSource().getEntity() instanceof LivingEntity attacker) || attacker.level().isClientSide) return;
        var direct = event.getSource().getDirectEntity();
        if (direct != attacker && !(direct instanceof Projectile)) return;
        for (Circuit c : ALL.values()) {
            Post post = c.post(attacker);
            if (post == null || !post.foe() || post.fumbled || !ElectroMoves.has(c.p, "twitch")) continue;
            post.fumbled = true;
            event.setCanceled(true);
            if (direct instanceof Projectile shot) shot.setDeltaMovement(0, -.1, 0);
            Vec3 at = post.at();
            ElectroGeometry.show(c.level, com.jayptucker.heroesevolved.styles.Piece.ELECTRO_PULSE, at, at, .8, null);
            c.level.playSound(null, at.x, at.y, at.z, ModSounds.ELECTRO_ZAP.get(), SoundSource.PLAYERS, .7F, 1.35F);
            return;
        }
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        if (ALL.isEmpty()) return;
        for (Circuit c : List.copyOf(ALL.values())) {
            if (ALL.get(c.p.getUUID()) != c) continue;
            if (!c.tick() && ALL.get(c.p.getUUID()) == c) { if (!c.posts.isEmpty()) c.clear(false); else { c.due = -1; c.again = -1; c.drop(); } }
        }
    }

    private CircuitPayload payload(int phase) {
        return new CircuitPayload(p.getId(), phase, loop, posts.stream().map(x -> new CircuitPayload.Post(x.body == null ? -1 : x.body.getId(), x.at(), Math.min(9, x.turns), x.friend)).toList());
    }
    private void send(int phase) {
        dirty = false; sent = now(p);
        if (p.connection == null) return;
        try { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, payload(phase)); }
        catch (RuntimeException ignored) { /* A game-test fake player has no tracking set; the line still lives on the server. */ }
    }
    /** Somebody has just come into sight of its owner. */
    public static void tracking(ServerPlayer watcher, net.minecraft.world.entity.Entity target) {
        if (!(target instanceof ServerPlayer owner) || !open(owner) || watcher.connection == null) return;
        Circuit c = of(owner);
        try { PacketDistributor.sendToPlayer(watcher, c.payload(c.kept ? CircuitPayload.KEPT : CircuitPayload.OPEN)); } catch (RuntimeException ignored) { }
    }

    public static void forget(ServerPlayer p) { Circuit c = of(p); if (c != null) c.clear(false); }
    public static void clear() { ALL.clear(); }
}
