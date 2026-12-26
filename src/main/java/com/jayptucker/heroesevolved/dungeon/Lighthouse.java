package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.keeper.KeeperFight;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.FallenLight;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.reborn.Deed;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.Undercroft;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.dungeon.LighthouseGeometry.*;

/**
 * The lighthouse with no sea: Sunborn's dungeon (docs/relics-and-dungeons.md; docs/volume-two-chapter-two.md). It is one place in two
 * halves. In the house over the ground they climb from floor to floor, and on each there is a mirror to turn. Every mirror that goes
 * round sends more of the lamp's light down the middle of the tower, to whoever is in the cellar: in the story that is Sunborn
 * ({@link Undercroft}), who has nothing else to fill up on, and burns a way up with it. The keeper is at the top of the last stair.
 */
public final class Lighthouse extends Dungeon {
    public static final String NAME = "lighthouse";

    /** Where its lamp stands while it burns: it has a place on the land, and its keeper hasn't been beaten. Null besides. */
    static @Nullable GlobalPos lamp(MinecraftServer server) {
        DungeonData.Site site = DungeonData.get(server).sites.get(NAME);
        return site == null || site.open >= ROOMS.size() ? null : GlobalPos.of(NewWorld.WORLD, site.origin.above(LAMP + 1 - GROUND));
    }

    @Override public String name() { return NAME; }
    @Override public String blueprint() { return "the_lighthouse"; }
    @Override public ResourceKey<Level> dimension() { return NewWorld.WORLD; }
    @Override public List<Room> rooms() { return ROOMS; }
    /** (Nothing opens onto the jetty: it is there from the first.) */
    @Override public List<Side> sides() { return List.of(new Side("jetty", -1, List.of(JETTY), JETTY)); }
    @Override public Vec3 doorstep() { return new Vec3(4.5, GROUND + 1, MZ); }
    @Override public Component title() { return Component.translatable("dungeon.heroesevolved.lighthouse.name"); }
    @Override public Component welcome() { return Component.translatable("dungeon.heroesevolved.lighthouse.welcome"); }
    @Override public @Nullable Vec3 bars(Run run, ServerPlayer p, @Nullable Vec3 good) { return Undercroft.bars(run, p); }
    @Override public boolean stands(ServerLevel level) { return Undercroft.stands(level.getServer()); }
    @Override public boolean wanted(ServerLevel level) { return Undercroft.wanted(level.getServer()); }
    @Override public boolean busy(Run run) { return run.fight() != null || Undercroft.held(run.level.getServer()) != null; }
    @Override public Vec3 about(ServerLevel level) { BlockPos bell = FirstTown.bell(level); return bell == null ? super.about(level) : Vec3.atCenterOf(bell); }

    @Override public BlockState gate(int room, int x, int y, int z) {
        if (room == TOP) return (y == LAMP + 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.GLASS).defaultBlockState();
        return (y - ROOMS.get(room).gate().minY() == 1 ? Blocks.WAXED_WEATHERED_COPPER_GRATE : Blocks.WAXED_OXIDIZED_CUT_COPPER).defaultBlockState();
    }

    @Override public Fight wake(Run run, int room) {
        return switch (room) {
            case HALL -> new Hall(run);
            case BUNKS -> new Bunks(run);
            case WATCH -> new WatchRoom(run);
            case TOP -> KeeperFight.begin(run);
            default -> null;
        };
    }

    // ------------------------------------------------------------------ where it stands

    /** Never nearer to water than this: there is no sea for two hundred miles, and nobody should see so much as a pond from it. */
    private static final int DRY = 72;

    /** Open, dry and fairly level, and the higher the better: it is meant to be seen. */
    @Override public Double judge(ServerLevel level, BlockPos at) {
        if (!Undercroft.free(level, at)) return null;
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sea = level.getSeaLevel();
        for (int dx = -40; dx <= 24; dx += 16) for (int dz = -20; dz <= 20; dz += 20) {
            int y = LandingSpots.height(level, at.getX() + dx, at.getZ() + dz);
            if (y <= sea + 1) return null;
            low = Math.min(low, y); high = Math.max(high, y);
        }
        if (high - low > 14) return null;
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            for (int r = DRY / 2; r <= DRY; r += DRY / 2)
                if (LandingSpots.height(level, at.getX() + (int) (Math.cos(a) * r), at.getZ() + (int) (Math.sin(a) * r)) <= sea) return null;
        }
        return (low - sea) * .4 - (high - low) * 1.5;
    }
    @Override public BlockPos anchor(ServerLevel level, BlockPos at) {
        // By the ground at its door, where the jetty comes ashore. (The height is the first air over it: the hall's floor is the ground.)
        return new BlockPos(at.getX(), LandingSpots.height(level, at.getX() - 16, at.getZ()) - 1, at.getZ());
    }

    /** How far the ground goes to meet the land round it, and how steeply. */
    private static final int SKIRT = 12;
    /** Eases the land into the foot of the tower and along the jetty, and clears the trees that stand in it. */
    @Override public void ground(ServerLevel level, BlockPos origin) {
        Blueprint plan = Blueprint.load(blueprint());
        int x0 = origin.getX() - CX, z0 = origin.getZ() - CZ, surface = origin.getY();
        for (int x = -SKIRT; x < LONG + SKIRT; x++) for (int z = -SKIRT; z < WIDE + SKIRT; z++) {
            double tower = Math.hypot(x - CX, z - CZ) - 15, jetty = x > CX ? 99 : Math.max(Math.max(-x, 0), Math.abs(z - CZ) - 9);
            double off = Math.max(0, Math.min(tower, jetty));
            if (off > SKIRT) continue;
            BlockPos column = new BlockPos(x0 + x, 0, z0 + z);
            int up = surface + (int) Math.floor(off * .7), down = surface - (int) Math.floor(off * .7);
            for (int y = surface + 60; y > surface; y--) {
                BlockPos p = column.atY(y);
                if (plan.draws(x, y - surface + GROUND, z)) continue;
                BlockState s = level.getBlockState(p);
                if (s.isAir()) continue;
                if (y > up || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (tower <= 0) continue;
            for (int y = down; y > surface - 24; y--) {
                BlockPos p = column.atY(y);
                if (plan.draws(x, y - surface + GROUND, z)) continue;
                if (level.getBlockState(p).isFaceSturdy(level, p, Direction.UP) && !level.getBlockState(p).is(BlockTags.LOGS)) {
                    if (y < up && level.getBlockState(p).is(BlockTags.DIRT) && level.getBlockState(p.above()).isAir()) level.setBlock(p, grass(level), Block.UPDATE_CLIENTS);
                    break;
                }
                level.setBlock(p, y == down ? grass(level) : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            BlockPos cut = column.atY(up);
            if (!plan.draws(x, up - surface + GROUND, z) && level.getBlockState(cut).is(BlockTags.DIRT) && level.getBlockState(cut.above()).isAir()) level.setBlock(cut, grass(level), Block.UPDATE_CLIENTS);
        }
    }
    private static BlockState grass(ServerLevel level) { return (level.random.nextInt(9) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState(); }

    @Override public void furnish(Run run) {
        for (String table : List.of("hall", "bunks", "watch"))
            for (BlockPos at : run.marked("chest:" + table))
                if (run.level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest)
                    chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "chests/lighthouse_" + table)), run.level.random.nextLong());
        for (String book : List.of("keeper", "list")) for (BlockPos at : run.marked("log:" + book)) LighthouseBooks.lay(run, at, book);
        House was = HOUSES.remove(run);
        if (was != null) was.gone();
        Undercroft.built(run);
    }

    // ------------------------------------------------------------------ its mirrors

    /** What stands in it whether or not anybody is fighting there. */
    private static final class House {
        final Run run;
        final MirrorEntity[] mirrors = new MirrorEntity[HOUSE.length], plates = new MirrorEntity[CELLAR.length];
        House(Run run) { this.run = run; }

        void keep() {
            for (int i = 0; i < mirrors.length; i++) {
                if (mirrors[i] == null || mirrors[i].isRemoved()) {
                    Vec3 at = Vec3.atBottomCenterOf(run.marked("mirror:" + i).getFirst());
                    if (!run.level.isPositionEntityTicking(BlockPos.containing(at))) continue;
                    // Its back to the wall and its face to the middle.
                    mirrors[i] = MirrorEntity.stand(run, MirrorEntity.Kind.HOUSE, i, at, (float) angle(run.world(MX, 0, MZ).x - at.x, run.world(MX, 0, MZ).z - at.z) - 90, (glass, p, to) -> run.open() == glass.index() && run.fight() != null);
                }
                if (mirrors[i] != null && run.open() > i && !mirrors[i].turnedRound()) mirrors[i].round(NOTCHES);
            }
            for (int i = 0; i < plates.length; i++) {
                boolean there = Undercroft.plated(run, i);
                if (!there && plates[i] != null) { plates[i].discard(); plates[i] = null; }
                if (!there || plates[i] != null && !plates[i].isRemoved()) continue;
                BlockPos middle = middle(run.marked("burn:" + i));
                if (run.level.isPositionEntityTicking(middle)) plates[i] = MirrorEntity.stand(run, MirrorEntity.Kind.PLATE, i, Vec3.atBottomCenterOf(middle).add(0, -.75, 0), 0, (glass, p, to) -> Undercroft.burns(run, glass.index(), p, to));
            }
        }
        int turned() { int n = 0; for (int i = 0; i < mirrors.length; i++) if (run.open() > i || mirrors[i] != null && mirrors[i].turnedRound()) n++; return n; }
        void gone() { for (MirrorEntity m : mirrors) if (m != null) m.discard(); for (MirrorEntity m : plates) if (m != null) m.discard(); }
    }
    private static final Map<Run, House> HOUSES = new WeakHashMap<>();
    private static House house(Run run) { return HOUSES.computeIfAbsent(run, House::new); }
    static BlockPos middle(List<BlockPos> cells) {
        int x = 0, z = 0;
        for (BlockPos c : cells) { x += c.getX(); z += c.getZ(); }
        return new BlockPos(Math.round((float) x / cells.size()), cells.getFirst().getY(), Math.round((float) z / cells.size()));
    }

    /** How many of the house's mirrors send the light down now: how strong it is in the cellar. */
    public static int turned(Run run) { return house(run).turned(); }
    /** For the console: the mirror of the floor they are on goes all the way round. False if it already is, or isn't there yet. */
    static boolean turnNext(Run run) {
        MirrorEntity next = run.open() < HOUSE.length ? mirror(run, run.open()) : null;
        if (next == null || next.isRemoved() || next.turnedRound()) return false;
        next.round(NOTCHES);
        return true;
    }
    /** Just inside its door. */
    public static Vec3 inside(Run run) { return run.world(MX - 8, GROUND + 1, MZ); }
    /** The mirror of floor {@code n}, or null while nobody is near enough for it. */
    public static @Nullable MirrorEntity mirror(Run run, int n) { return house(run).mirrors[n]; }
    /** The plate over cellar floor {@code n} (tests, previews). */
    public static @Nullable MirrorEntity plate(Run run, int n) { return house(run).plates[n]; }

    @Override public void tick(Run run) {
        house(run).keep();
        Undercroft.tick(run);
    }

    // ------------------------------------------------------------------ the floors of the house

    /** A floor's Endborn and its mirror. It is won once the one is all the way round and none of the others are left. */
    private abstract static class Floor extends Fought {
        private int notch;
        private boolean won;
        Floor(Run run, int room) { super(run, room); }

        /** As the mirror goes round one notch, not the last. */
        abstract void woken();
        /** Something more this floor waits for. */
        boolean ready() { return true; }
        void every() {}

        protected void out(int n, EndbornEntity.Kind kind) {
            List<BlockPos> at = run.marked("spawn:" + ROOMS.get(room).id());
            int first = run.level.random.nextInt(at.size());
            for (int i = 0; i < n; i++) spawn(at.get((first + i) % at.size()), kind, false);
        }
        @Override public boolean tick() {
            ticks++;
            MirrorEntity glass = mirror(run, room);
            if (glass == null) return false;
            int now = (int) glass.round();
            if (now > notch) {
                if (now < NOTCHES) woken();
                else say("mirror_round");
            }
            notch = now;
            every();
            boolean round = glass.turnedRound(), alone = standing() == 0;
            // Nobody left and the mirror still to turn: more of them come to see what is taking so long.
            if (alone && !round && ticks % 300 == 0) woken();
            return won = round && alone && ready();
        }
        @Override public void stop() {
            super.stop();
            MirrorEntity glass = mirror(run, room);
            if (!won && glass != null) glass.round(0);
        }
        String how() { MirrorEntity glass = mirror(run, room); return standing() + " standing, the mirror " + (glass == null ? 0 : (int) glass.round()) + " of " + NOTCHES + " round"; }
    }

    /** The hall: a table laid for nine. They come out one by one as the mirror complains. */
    private static final class Hall extends Floor {
        Hall(Run run) { super(run, HALL); out(1 + extra(), EndbornEntity.Kind.STRIDER); say("hall"); }
        @Override void woken() { out(1 + extra(), EndbornEntity.Kind.STRIDER); }
        @Override public String describe() { return "The hall: " + how(); }
    }

    /** The bunks: nine beds, and what stands between them in the dark. One of them has a power. */
    private static final class Bunks extends Floor {
        Bunks(Run run) {
            super(run, BUNKS);
            List<BlockPos> at = run.marked("spawn:bunks");
            for (int i = 0; i < at.size(); i++) {
                if (i > 1 + extra()) break;
                EndbornEntity e = spawn(at.get(i), EndbornEntity.Kind.STRIDER, true);
                if (i == 0) gift(e);
            }
            say("bunks");
        }
        @Override void woken() { out(1, EndbornEntity.Kind.STRIDER); }
        @Override void every() {
            // Nobody hides for ever: a hand on the mirror, or half a minute, and they come.
            List<ServerPlayer> here = run.fighters(room);
            if (ticks > 600 && ticks % 40 == 0 && !here.isEmpty()) for (EndbornEntity e : foes) e.wake(here.getFirst());
        }
        @Override public String describe() { return "The bunks: " + how(); }
    }

    /**
     * The watch room, and the first they have to do with whoever is upstairs. A round of light comes down through the glass and goes over the
     * boards, looking. Whoever it stays on, a hand comes down for. It sees nobody who has a wall, a chair or a friend between.
     */
    private static final class WatchRoom extends Floor {
        private Vec3 from, to;
        private int leg, legs, on, strikes = -1, rests = 60;
        private boolean told;
        WatchRoom(Run run) {
            super(run, WATCH);
            List<BlockPos> at = run.marked("spawn:watch");
            spawn(at.get(0), EndbornEntity.Kind.HAULER, false);
            if (extra() > 1) spawn(at.get(1), EndbornEntity.Kind.HAULER, false);
            gift(spawn(at.get(2), EndbornEntity.Kind.STRIDER, false));
            from = to = boards(200, 6);
            say("watch");
        }
        private Vec3 boards(double deg, double r) { return run.world(MX + Math.cos(Math.toRadians(deg)) * r, HOUSE[WATCH] + 1, MZ + Math.sin(Math.toRadians(deg)) * r); }
        @Override void woken() { out(1, EndbornEntity.Kind.STRIDER); }
        @Override boolean ready() {
            boolean all = Undercroft.together(run);
            if (!all && ticks % 100 == 0) say("not_all");
            return all;
        }
        private Vec3 spot() { return legs == 0 ? to : from.lerp(to, Math.min(1, leg / (double) legs)); }
        private boolean asleep() { return Dampening.reaches(run.level, run.world(MX, LAMP, MZ)); }
        @Override void every() {
            if (strikes >= 0) { if (--strikes < 0) { lands(); rests = SPOT_RESTS; } return; }
            if (rests > 0) { rests--; return; }
            if (asleep()) { legs = 0; return; }
            if (legs == 0 || leg >= legs) goes();
            leg++;
            Vec3 at = spot();
            boolean any = false;
            for (ServerPlayer p : run.fighters(room)) any |= lit(p, at);
            on = any ? on + 1 : Math.max(0, on - 1);
            if (on < SPOT_SEES) return;
            on = 0;
            from = to = at;
            legs = 0;
            strikes = SPOT_STRIKES;
            SetPiecePayload.sendSeeded(run.level, Piece.LAMP_HAND, at, run.world(MX, LAMP, MZ), (float) SPOT, null, 0, SPOT_STRIKES);
            Telegraphs.circle(run.level, at, SPOT, SPOT_STRIKES);
            run.level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 1.4F, .5F);
            if (!told) { told = true; say("seen"); }
        }
        /** On to another place: whoever is easiest to find, or nowhere in particular. */
        private void goes() {
            from = spot();
            List<ServerPlayer> here = run.fighters(room);
            Vec3 next = boards(run.level.random.nextDouble() * 360, 2.6 + run.level.random.nextDouble() * 4.4);
            if (!here.isEmpty() && run.level.random.nextInt(3) > 0) {
                ServerPlayer p = here.get(run.level.random.nextInt(here.size()));
                Vec3 middle = run.world(MX, HOUSE[WATCH] + 1, MZ), way = new Vec3(p.getX() - middle.x, 0, p.getZ() - middle.z);
                next = middle.add(way.length() > 7 ? way.normalize().scale(7) : way);
            }
            to = next;
            leg = 0;
            legs = Math.max(16, (int) (from.distanceTo(to) / SPOT_SPEED));
            SetPiecePayload.sendSeeded(run.level, Piece.LAMP_SPOT, from, to, (float) SPOT, null, 0, legs);
        }
        private boolean lit(ServerPlayer p, Vec3 at) {
            if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) > SPOT || p.getY() > at.y + 3) return false;
            return run.level.clip(new ClipContext(run.world(MX, LAMP - .2, MZ), p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
        }
        private void lands() {
            for (ServerPlayer p : run.fighters(room)) if (Math.hypot(p.getX() - to.x, p.getZ() - to.z) <= SPOT + p.getBbWidth() / 2 && p.getY() < to.y + 2.5) {
                p.hurt(run.level.damageSources().magic(), SPOT_DAMAGE);
                p.push(0, .45, 0);
                p.hurtMarked = true;
            }
            run.level.playSound(null, to.x, to.y, to.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1, .5F);
        }
        @Override public String describe() { return "The watch room: " + how() + (Undercroft.together(run) ? "" : ", waiting for Sunborn"); }
    }

    /** He is gone, and it is morning: what he kept, for {@code winners}, and whoever he had is let out ({@code keeper/KeeperFight}). */
    public static void beaten(Run run, Vec3 at, List<ServerPlayer> winners) {
        ServerLevel level = run.level;
        ItemStack lens = Relics.mint(level.getServer(), Relics.Relic.LIGHTHOUSE_LENS, "the lighthouse's keeper");
        if (lens != null) {
            ItemEntity item = new ItemEntity(level, at.x, at.y + 1, at.z, lens);
            item.setDefaultPickUpDelay();
            item.setDeltaMovement(0, .2, 0);
            level.addFreshEntity(item);
        }
        level.addFreshEntity(FallenLight.piece(level, at.add(0, 1, 0)));
        ExperienceOrb.award(level, at.add(0, 1, 0), 240);
        for (ServerPlayer p : winners) {
            p.sendSystemMessage(Component.translatable(lens != null ? "dungeon.heroesevolved.lighthouse.beaten" : "dungeon.heroesevolved.lighthouse.beaten_again").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            MasteryService.awardWorldEvent(p, 160);
            BossRematch.won(p, BossRematch.Boss.KEEPER);
            Reborn.credit(p, Deed.KEEPER);
        }
        Dungeons.sync(level.getServer());
        Undercroft.beaten(run);
    }

    /** Whether {@code at} is under the floor of the hall, in the half nobody has a door to. */
    public static boolean under(Run run, Vec3 at) {
        BlockPos c = BlockPos.containing(at).subtract(run.corner);
        BoundingBox b = UNDER;
        return b.isInside(c.getX(), c.getY(), c.getZ()) && c.getY() < GROUND && Math.hypot(at.x - run.world(MX, 0, MZ).x, at.z - run.world(MX, 0, MZ).z) < 15;
    }
}
