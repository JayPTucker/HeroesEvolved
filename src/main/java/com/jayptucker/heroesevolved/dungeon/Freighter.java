package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.combat.MobScaling;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.reborn.ColdRoom;
import com.jayptucker.heroesevolved.reborn.ShipGeometry;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.dungeon.FreighterGeometry.*;

/** The Halcyon Drift: Aurora's dungeon, a freighter aground for years, half silted in, with her magnets still working (docs/relics-and-dungeons.md). */
public final class Freighter extends Dungeon {
    public static final String NAME = "freighter";

    @Override public String name() { return NAME; }
    @Override public String blueprint() { return "the_freighter"; }
    @Override public ResourceKey<Level> dimension() { return NewWorld.WORLD; }
    @Override public List<Room> rooms() { return ROOMS; }
    @Override public List<Side> sides() { return SIDES; }
    @Override public Vec3 doorstep() { return new Vec3(-4, FLOOR + 1, WIDTH / 2.0); }
    @Override public Component title() { return Component.translatable("dungeon.heroesevolved.freighter.crew_name"); }
    @Override public Vec3 bars(Run run, ServerPlayer p, Vec3 good) { return com.jayptucker.heroesevolved.reborn.Ship.bars(run, p, good); }
    @Override public Component welcome() { return Component.translatable("dungeon.heroesevolved.freighter.welcome"); }
    @Override public BlockState gate(int room, int x, int y, int z) {
        return y == 5 && z == MIDDLE ? Blocks.OCHRE_FROGLIGHT.defaultBlockState()
                : y == 3 || y == 6 ? Blocks.WAXED_WEATHERED_CUT_COPPER.defaultBlockState() : Blocks.IRON_BLOCK.defaultBlockState();
    }

    @Override public Fight wake(Run run, int room) {
        return switch (room) {
            case HOLD -> new Hold(run);
            case CREW -> new CrewDeck(run);
            case ENGINE -> new EngineRoom(run);
            case AFTER -> new AfterHold(run);
            default -> null;
        };
    }

    // ------------------------------------------------------------------ where she lies

    /** How far into the land she has settled: a little at the water's edge, deep where there is no water near. */
    static final int SETTLED_SHORE = 1, SETTLED_INLAND = 4;
    /** What water close by is worth against flat ground, in blocks of slope: she lies by it wherever there is any to be had. */
    private static final double SHORE = 40;
    /** No nearer than this to the first town's bell: everyone comes down round it ({@code newworld/LandingSpots}), some after she has been given her place. */
    static final int CLEAR_OF_TOWN = 430;

    /** Wide enough for all of her, her bow on dry land; her sides and stern may lie in the shallows. Best of all beside water. */
    @Override public Double judge(ServerLevel level, BlockPos at) {
        BlockPos bell = com.jayptucker.heroesevolved.town.FirstTown.bell(level);
        if (bell != null && Math.hypot(at.getX() - bell.getX(), at.getZ() - bell.getZ()) < CLEAR_OF_TOWN) return null;
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, wet = 0, sea = level.getSeaLevel();
        for (int dx = -72; dx <= 72; dx += 36) for (int dz = -14; dz <= 14; dz += 14) {
            int y = LandingSpots.height(level, at.getX() + dx, at.getZ() + dz);
            if (y < sea - 6 || dx == -72 && y <= sea) return null;
            if (y < sea && LandingSpots.water(level, at.getX() + dx, at.getZ() + dz)) wet++;
            low = Math.min(low, y); high = Math.max(high, y);
        }
        if (high - low > 26 || wet > 7) return null;
        return (wet > 0 || shore(level, at.getX(), at.getZ()) ? SHORE : 0) - (high - low);
    }
    /** Whether real water lies close to her when her middle is at {@code x, z}, along either side or off her stern: two places of it, so one pond isn't a shore. */
    private static boolean shore(ServerLevel level, int x, int z) {
        int wet = LandingSpots.water(level, x + 92, z) ? 1 : 0;
        for (int dx = -48; dx <= 48; dx += 48) for (int dz : new int[]{-38, -22, 22, 38})
            if (LandingSpots.water(level, x + dx, z + dz) && ++wet >= 2) return true;
        return false;
    }
    @Override public BlockPos anchor(ServerLevel level, BlockPos at) {
        // By the ground at her bow, where people walk in, and settled into it; never so deep that the sea could run in at the door.
        int x = at.getX() - LENGTH / 2, z = at.getZ() - WIDTH / 2;
        int bow = LandingSpots.height(level, x - 2, at.getZ());
        int settled = shore(level, at.getX(), at.getZ()) ? SETTLED_SHORE : SETTLED_INLAND;
        return new BlockPos(x, Math.max(bow - 1 - FLOOR - settled, level.getSeaLevel() - 1 - FLOOR), z);
    }

    /** Years of sand or earth, blown and washed up against her sides: highest at the plates, uneven along her. */
    private void silt(ServerLevel level, BlockPos origin) {
        int surface = origin.getY() + FLOOR;
        boolean sand = shore(level, origin.getX() + LENGTH / 2, origin.getZ() + WIDTH / 2);
        for (int x = 20; x < LENGTH; x++) for (int way = -1; way <= 1; way += 2) {
            int edge = way < 0 ? 0 : WIDTH - 1;
            while (edge >= 0 && edge < WIDTH && !drawn(origin, origin.offset(x, FLOOR + 3, edge))) edge -= way;
            if (edge < 0 || edge >= WIDTH) continue;
            int heap = (sand ? 3 : 5) + (int) Math.round(1.5 * Math.sin(x * .13 + way) + Math.sin(x * .37));
            for (int d = 1; d <= heap + 3; d++) {
                BlockPos column = new BlockPos(origin.getX() + x, 0, origin.getZ() + edge + way * d);
                int top = surface + heap - d;
                for (int y = top; y > surface - 20; y--) {
                    BlockPos p = column.atY(y);
                    if (drawn(origin, p) || level.getBlockState(p).isFaceSturdy(level, p, net.minecraft.core.Direction.UP)) break;
                    BlockState with = sand ? Blocks.SAND.defaultBlockState() : y == top && level.random.nextInt(3) > 0 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
                    level.setBlock(p, with, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Banks earth under and round her, cuts a way to the bow, and clears the trees she fell through. */
    @Override public void ground(ServerLevel level, BlockPos origin) {
        int surface = origin.getY() + FLOOR;
        for (int x = -14; x < LENGTH + 6; x++) for (int z = -8; z < WIDTH + 8; z++) {
            boolean under = x >= 0 && x < LENGTH && z >= 0 && z < WIDTH;
            BlockPos column = new BlockPos(origin.getX() + x, 0, origin.getZ() + z);
            // Trees and plants over and beside her go, whole.
            for (int y = surface + 1; y < surface + 48; y++) {
                BlockPos p = column.atY(y);
                BlockState s = level.getBlockState(p);
                if (s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || !s.isAir() && s.getFluidState().isEmpty() && s.canBeReplaced())
                    if (Sealed.at(level, p) == null && !drawn(origin, p)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            if (under) {
                // What the hollow under her keel shows would be sky: earth, down to the ground.
                for (int y = origin.getY() + (drawn(origin, column.atY(origin.getY())) ? -1 : FLOOR); y > origin.getY() - 24; y--) {
                    BlockPos p = column.atY(y);
                    if (drawn(origin, p)) continue;
                    BlockState s = level.getBlockState(p);
                    if (s.isFaceSturdy(level, p, net.minecraft.core.Direction.UP) && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS)) break;
                    level.setBlock(p, (level.random.nextInt(4) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                continue;
            }
            // The way to the bow: flat in front of it, easing into the land over the last blocks.
            if (x < 0 && z >= 3 && z <= WIDTH - 4) {
                int ease = Math.max(0, -x - 7);
                for (int y = surface + 14; y > surface + ease; y--) level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = surface - ease; y > surface - 16; y--) {
                    BlockPos p = column.atY(y);
                    if (level.getBlockState(p).isFaceSturdy(level, p, net.minecraft.core.Direction.UP)) break;
                    level.setBlock(p, Blocks.COARSE_DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                BlockPos top = column.atY(surface);
                if (level.getBlockState(top).isFaceSturdy(level, top, net.minecraft.core.Direction.UP) && level.random.nextInt(3) > 0)
                    level.setBlock(top, (level.random.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        silt(level, origin);
    }
    private boolean drawn(BlockPos origin, BlockPos p) {
        return com.jayptucker.heroesevolved.structure.Blueprint.load(blueprint()).draws(p.getX() - origin.getX(), p.getY() - origin.getY(), p.getZ() - origin.getZ());
    }

    @Override public void furnish(Run run) {
        for (String table : List.of("log", "ore", "mess"))
            for (BlockPos at : run.marked("chest:" + table))
                if (run.level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest)
                    chest.setLootTable(ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                            ResourceLocation.fromNamespaceAndPath(com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, "chests/freighter_" + table)), run.level.random.nextLong());
        com.jayptucker.heroesevolved.landfalls.Landfalls.furnish(run);
    }

    // ------------------------------------------------------------------ what every room shares

    /** A room's Endborn: what it made, who is left, and that they go with it. */
    private abstract static class Fought implements Fight {
        final Run run;
        final int room;
        final List<EndbornEntity> foes = new ArrayList<>();
        int ticks;
        Fought(Run run, int room) { this.run = run; this.room = room; }

        EndbornEntity spawn(BlockPos at, EndbornEntity.Kind kind, boolean lurks) {
            EndbornEntity e = ModEntities.ENDBORN.get().create(run.level);
            if (e == null) return null;
            e.kind(kind).of(NAME);
            Vec3 to = Vec3.atBottomCenterOf(at);
            e.moveTo(to.x, to.y, to.z, run.level.random.nextFloat() * 360, 0);
            e.setPersistenceRequired();
            MobScaling.keepPace(e);
            if (lurks) e.act(EndbornEntity.Act.LURK);
            else {
                List<ServerPlayer> near = run.fighters(room);
                if (!near.isEmpty()) e.setTarget(near.get(run.level.random.nextInt(near.size())));
                SetPiecePayload.sendSeeded(run.level, Piece.ENDBORN_SEAM, to, to, 1, e, 0, 1);
                run.level.playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, .6F);
            }
            run.level.addFreshEntity(e);
            foes.add(e);
            return e;
        }
        /** One with a power: one the hole tore out of somebody here, if it can. */
        void gift(EndbornEntity e) {
            if (e != null) GiftedMobs.bestow(e, DungeonData.get(run.level.getServer()).lost(run.level.random), Rarity.RARE, true, Gift.Origin.WILD, null, null);
        }
        int standing() { foes.removeIf(e -> e.isRemoved() || !e.isAlive()); return foes.size(); }
        /** One more for every two people past the first. */
        int extra() { return Math.max(0, run.fighters(room).size() - 1) / 2 + (run.fighters(room).size() > 1 ? 1 : 0); }
        void say(String key) { for (ServerPlayer p : run.fighters(room)) p.displayClientMessage(Component.translatable("dungeon.heroesevolved.freighter." + key).withStyle(ChatFormatting.AQUA), true); }
        @Override public void stop() { for (EndbornEntity e : List.copyOf(foes)) e.discard(); foes.clear(); }
    }

    /** Whether an Ability Dampener's field is over the room's machinery, so it sleeps. */
    static boolean calmed(Run run, String machine) {
        for (BlockPos at : run.marked("machine:" + machine)) if (Dampening.reaches(run.level, Vec3.atCenterOf(at))) return true;
        return false;
    }

    // ------------------------------------------------------------------ Number One Hold

    /** Three breakers, two of them on the ceiling; the hold turns over and back; Striders keep coming while a breaker is live. */
    static final class Hold extends Fought {
        final HoldTurn turn;
        private int next = 160, cut, wave;
        Hold(Run run) {
            super(run, HOLD);
            turn = new HoldTurn(run, HOLD);
            Sealed.working(() -> {
                for (int i = 0; i < 3; i++) for (BlockPos at : run.marked("breaker:" + i)) {
                    BlockState s = run.level.getBlockState(at);
                    if (s.getBlock() instanceof LeverBlock) run.level.setBlock(at, s.setValue(LeverBlock.POWERED, false), Block.UPDATE_ALL);
                }
            });
            wave(2 + extra());
            say("hold");
        }
        private void wave(int n) {
            List<BlockPos> at = run.marked("spawn:hold");
            for (int i = 0; i < n && !at.isEmpty(); i++) spawn(at.get(wave++ % at.size()), EndbornEntity.Kind.STRIDER, false);
        }
        int cut() {
            int n = 0;
            for (int i = 0; i < 3; i++) for (BlockPos at : run.marked("breaker:" + i)) {
                BlockState s = run.level.getBlockState(at);
                if (s.getBlock() instanceof LeverBlock && s.getValue(LeverBlock.POWERED)) n++;
            }
            return n;
        }
        @Override public boolean tick() {
            ticks++;
            // The breakers are read, not listened to: a hand, a far hand or anything else that throws one counts.
            int now = cut();
            if (now > cut) {
                run.level.playSound(null, run.world(32.5, 8, 11.5).x, run.world(32.5, 8, 11.5).y, run.world(32.5, 8, 11.5).z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2, 1.2F);
                say(now >= 3 ? "breakers_done" : "breaker");
                if (now < 3) wave(1 + extra());
            }
            cut = now;
            // With all three cut the magnets have no power left: she stays the right way up.
            if (cut >= 3) { if (turn.over()) { turn.stop(); } return standing() == 0; }
            turn.tick();
            if (!turn.busy() && --next <= 0) { next = RIGHTED; if (!calmed(run, "hold")) turn.warn(TURNED); }
            if (standing() == 0 && ticks % 200 == 0) wave(1 + extra());
            return false;
        }
        @Override public void stop() { turn.stop(); super.stop(); }
        @Override public String describe() { return "Number One Hold: " + cut + " of 3 breakers cut, " + standing() + " standing" + (turn.over() ? ", turned over" : ""); }
    }

    // ------------------------------------------------------------------ the Crew Deck

    /** They wait in the cabins; one of them has a power. */
    static final class CrewDeck extends Fought {
        CrewDeck(Run run) {
            super(run, CREW);
            for (BlockPos at : run.marked("lurk")) spawn(at, EndbornEntity.Kind.STRIDER, true);
            for (BlockPos at : run.marked("lurk:gifted")) gift(spawn(at, EndbornEntity.Kind.STRIDER, true));
            say("crew");
        }
        @Override public boolean tick() {
            ticks++;
            // Nobody hides for ever: after a minute and a half the rest come out.
            if (ticks > 1800 && ticks % 40 == 0) for (EndbornEntity e : foes) {
                List<ServerPlayer> here = run.fighters(room);
                if (!here.isEmpty()) e.wake(here.getFirst());
            }
            return standing() == 0;
        }
        @Override public String describe() { return "The Crew Deck: " + standing() + " standing"; }
    }

    // ------------------------------------------------------------------ the Engine Room

    /** Haulers and one with a power, and steam across the room on marked lines. */
    static final class EngineRoom extends Fought {
        private int jet = 60;
        private final List<Integer> lanes = new ArrayList<>();
        private int strikes = -1;
        EngineRoom(Run run) {
            super(run, ENGINE);
            for (BlockPos at : run.marked("spawn:hauler")) spawn(at, EndbornEntity.Kind.HAULER, false);
            for (BlockPos at : run.marked("spawn:gifted")) gift(spawn(at, extra() > 0 ? EndbornEntity.Kind.HAULER : EndbornEntity.Kind.STRIDER, false));
            for (int i = 0; i < extra(); i++) spawn(run.marked("spawn:gifted").getFirst(), EndbornEntity.Kind.STRIDER, false);
            say("engine");
        }
        @Override public boolean tick() {
            ticks++;
            if (strikes >= 0 && --strikes < 0) burst();
            if (--jet <= 0) {
                jet = STEAM_EVERY;
                if (!calmed(run, "engine")) mark();
            }
            return standing() == 0;
        }
        private void mark() {
            lanes.clear();
            int first = run.level.random.nextInt(STEAM_X.length);
            lanes.add(first);
            lanes.add((first + 1 + run.level.random.nextInt(STEAM_X.length - 1)) % STEAM_X.length);
            for (int i : lanes) {
                Vec3 a = run.world(STEAM_X[i] + .5, FLOOR + 1, 2), b = run.world(STEAM_X[i] + .5, FLOOR + 1, 21);
                SetPiecePayload.sendSeeded(run.level, Piece.STEAM_JET, a, b, (float) STEAM_HALF, null, 0, STEAM_WARNS);
                Telegraphs.lane(run.level, a, b, STEAM_HALF, STEAM_WARNS);
                run.level.playSound(null, a.x, a.y, a.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, .7F, .5F);
            }
            strikes = STEAM_WARNS;
        }
        private void burst() {
            for (int i : lanes) {
                Vec3 a = run.world(STEAM_X[i] + .5 - STEAM_HALF, FLOOR, 2), b = run.world(STEAM_X[i] + .5 + STEAM_HALF, FLOOR + 4, 21);
                for (LivingEntity e : run.level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b))) {
                    // It scalds whoever is in it: theirs too.
                    if (e instanceof net.minecraft.world.entity.player.Player p && (p.isCreative() || p.isSpectator())) continue;
                    e.hurt(run.level.damageSources().hotFloor(), STEAM_DAMAGE);
                    e.push(0, .25, 0);
                }
                Vec3 c = a.lerp(b, .5);
                run.level.playSound(null, c.x, c.y, c.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.6F, .6F);
            }
        }
        @Override public String describe() { return "The Engine Room: " + standing() + " standing"; }
    }

    // ------------------------------------------------------------------ the After Hold

    static final class AfterHold implements Fight {
        private final Run run;
        final HoldTurn turn;
        final NavigatorEntity keeper;
        AfterHold(Run run) {
            this.run = run;
            turn = new HoldTurn(run, AFTER);
            // The first time, the story has something to show them in here before she fights anybody (reborn/ColdRoom).
            boolean cold = ColdRoom.due(run);
            keeper = NavigatorEntity.stand(run, turn, cold ? run.world(ShipGeometry.WHEEL.x, ShipGeometry.WHEEL.y, ShipGeometry.WHEEL.z)
                    : Vec3.atBottomCenterOf(run.marked("spawn:navigator").getFirst()));
            if (cold && keeper != null) { keeper.waits(true); ColdRoom.begin(run, keeper); return; }
            for (ServerPlayer p : run.fighters(AFTER)) p.sendSystemMessage(Component.translatable("dungeon.heroesevolved.navigator.meets").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
        @Override public boolean tick() {
            if (keeper != null && keeper.waiting()) { ColdRoom.tick(run); return false; }
            return keeper == null || keeper.over();
        }
        @Override public void stop() { ColdRoom.stop(run); turn.stop(); if (keeper != null && !keeper.isRemoved()) keeper.discard(); }
        @Override public String describe() { return keeper == null ? "The After Hold" : keeper.waiting() ? "The After Hold: " + ColdRoom.describe() : keeper.describe(); }
    }

    /** She is gone: what she held, if it is still to be found, and what everyone who fought her is owed. */
    static void beaten(Run run, Vec3 at, List<ServerPlayer> fighters) {
        ServerLevel level = run.level;
        ItemStack compass = Relics.mint(level.getServer(), Relics.Relic.SHIPS_COMPASS, "the Navigator");
        if (compass != null) {
            ItemEntity item = new ItemEntity(level, at.x, at.y + 1, at.z, compass);
            item.setDefaultPickUpDelay();
            item.setDeltaMovement(0, .25, 0);
            level.addFreshEntity(item);
        }
        level.addFreshEntity(com.jayptucker.heroesevolved.nights.FallenLight.piece(level, at.add(0, 1, 0)));
        ExperienceOrb.award(level, at.add(0, 1, 0), 240);
        for (ServerPlayer p : fighters) {
            p.sendSystemMessage(Component.translatable(compass != null ? "dungeon.heroesevolved.navigator.beaten" : "dungeon.heroesevolved.navigator.beaten_again").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            MasteryService.awardWorldEvent(p, 160);
            BossRematch.won(p, BossRematch.Boss.NAVIGATOR);
            com.jayptucker.heroesevolved.reborn.Reborn.credit(p, com.jayptucker.heroesevolved.reborn.Deed.NAVIGATOR);
        }
        Dungeons.sync(level.getServer());
        ColdRoom.beaten(run);
    }
}
