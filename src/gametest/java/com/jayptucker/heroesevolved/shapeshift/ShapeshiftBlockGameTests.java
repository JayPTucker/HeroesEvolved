package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.grid.GridGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Block forms (Trello #219): which blocks can be worn and from when, the body a block gives, studying one by looking at
 * it, and settling into a grid cell after three seconds still (where mobs stop noticing you) until you move again.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class ShapeshiftBlockGameTests {
    private static ServerPlayer shifter(GameTestHelper h, int tier) {
        return GridGameTests.player(h, ModAbilities.SHAPESHIFTING_ID, tier);
    }

    private static boolean learnable(GameTestHelper h, Block block) {
        BlockPos pos = h.absolutePos(new BlockPos(8, 2, 8));
        h.getLevel().setBlock(pos, block.defaultBlockState(), 3);
        boolean ok = ShapeshiftBlocks.learnable(h.getLevel(), pos, h.getLevel().getBlockState(pos));
        h.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        return ok;
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.blocks")
    public static void wholeSolidBlocksCanBeWornFromLevelThree(GameTestHelper h) {
        for (Block block : new Block[] {Blocks.STONE, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.WHITE_WOOL})
            h.assertTrue(learnable(h, block), block + " can be worn");
        for (Block block : new Block[] {Blocks.GLASS, Blocks.CHEST, Blocks.OAK_SLAB, Blocks.TORCH, Blocks.BEDROCK, Blocks.FURNACE, Blocks.OAK_LEAVES})
            h.assertTrue(!learnable(h, block), block + " can't be worn");

        BlockPos stone = h.absolutePos(new BlockPos(8, 2, 8));
        h.getLevel().setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        ServerPlayer novice = shifter(h, 1), adept = shifter(h, 2);
        try {
            h.assertTrue("too_big".equals(ShapeshiftBlocks.refusal(novice, stone, Blocks.STONE.defaultBlockState())), "Blocks wait for Power Level 3");
            h.assertTrue(ShapeshiftBlocks.refusal(adept, stone, Blocks.STONE.defaultBlockState()) == null, "A Level 3 shifter can be stone");
        } finally { ShapeshiftService.forget(novice); ShapeshiftService.forget(adept); }

        ShapeshiftForm form = ShapeshiftForm.of(Blocks.OAK_LOG.defaultBlockState());
        h.assertTrue(form.isBlock() && !form.creature() && !form.person(), "A block's form is neither a creature's nor a person's");
        h.assertTrue(form.key().equals("block:minecraft:oak_log"), "Keyed by the block: " + form.key());
        ShapeshiftForm loaded = ShapeshiftForm.load(form.save());
        h.assertTrue(loaded != null && loaded.key().equals(form.key()) && loaded.blockOrNull() == form.blockOrNull(),
                "A block's form survives saving");
        // Single-player never encodes packets: put both kinds of form through the codec by hand.
        for (ShapeshiftForm sent : new ShapeshiftForm[] {form, ShapeshiftForm.of(EntityType.ZOMBIE)}) {
            var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
            ShapeshiftForm.STREAM_CODEC.encode(buffer, sent);
            ShapeshiftForm got = ShapeshiftForm.STREAM_CODEC.decode(buffer);
            h.assertTrue(got.key().equals(sent.key()) && got.block().equals(sent.block()) && buffer.readableBytes() == 0,
                    "The codec carries " + sent.key() + " whole: " + got);
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.blocks")
    public static void aBlockFormGivesABlockSizedBodyWithoutHands(GameTestHelper h) {
        ServerPlayer p = shifter(h, 2);
        try {
            h.assertTrue(ShapeshiftService.morph(p, EntityType.COW), "First a cow");
            h.assertTrue(ShapeshiftService.morph(p, ShapeshiftForm.of(Blocks.STONE.defaultBlockState())), "Then stone");
            ShapeshiftForm worn = ShapeshiftService.worn(p);
            h.assertTrue(worn != null && worn.isBlock(), "A block's form is worn");
            h.assertTrue(MorphBodies.form(p) == EntityType.FALLING_BLOCK, "The body is a block's size");
            h.assertTrue(Math.abs(p.getBbWidth() - .98F) < 1.0E-3 && Math.abs(p.getBbHeight() - .98F) < 1.0E-3,
                    "A block-sized hitbox: " + p.getBbWidth() + " x " + p.getBbHeight());
            h.assertTrue(ShapeshiftHands.handless(p) && !ShapeshiftService.hands(p), "A block has no hands");
            h.assertTrue(Math.abs(p.getMaxHealth() - 20) < 1.0E-3, "A block keeps a person's health");
            h.assertTrue(ShapeshiftInstinct.move(p) == InstinctMove.STRIKE, "A block's Instinct is a plain strike");
            h.assertTrue(ShapeshiftService.forms(p).stream().anyMatch(f -> f.key().equals("block:minecraft:stone")), "Stone is remembered");
            ShapeshiftForm creature = ShapeshiftService.lastCreature(p);
            h.assertTrue(creature != null && creature.type() == EntityType.COW, "Hybrid's last creature skips the block");
            h.assertTrue(ShapeshiftService.revert(p), "Back to your own body");
        } finally { ShapeshiftService.forget(p); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.blocks", timeoutTicks = 80)
    public static void lookingAtABlockStudiesItsShape(GameTestHelper h) {
        for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(3, y, 6), Blocks.OAK_PLANKS);
        ServerPlayer p = shifter(h, 2);
        h.assertTrue(ShapeshiftService.study(p), "A press with only a block in sight studies it");
        h.assertTrue(ShapeshiftService.studying(p), "The study is under way");
        h.runAfterDelay(ShapeshiftService.STUDY_TICKS + 3, () -> {
            try {
                ShapeshiftForm worn = ShapeshiftService.worn(p);
                h.assertTrue(worn != null && worn.key().equals("block:minecraft:oak_planks"), "Wearing the planks: " + worn);
            } finally { ShapeshiftService.forget(p); }
            h.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "shapeshift.blocks", timeoutTicks = 160)
    public static void aStillBlockSettlesIntoItsCellUnnoticedAndWakesWhenMoved(GameTestHelper h) {
        ServerPlayer p = shifter(h, 2);
        Vec3 start = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3))).add(.27, 0, -.19);
        p.setPos(start);
        p.setOnGround(true);
        BlockPos cell = BlockPos.containing(start.x, start.y + .5, start.z);
        // A zombie hunting you from behind a wall loses you when you settle; one that can see you keeps on.
        for (int y = 2; y <= 4; y++) for (int z = 1; z <= 9; z++) h.setBlock(new BlockPos(7, y, z), Blocks.STONE);
        Mob hidden = mob(h, EntityType.ZOMBIE, 9, 3), watching = mob(h, EntityType.ZOMBIE, 3, 6);
        h.assertTrue(ShapeshiftService.morph(p, ShapeshiftForm.of(Blocks.DIRT.defaultBlockState())), "Taking dirt's shape");
        hidden.setTarget(p);
        watching.setTarget(p);
        h.startSequence()
                .thenExecuteAfter(ShapeshiftBlocks.SETTLE_TICKS / 2, () ->
                        h.assertTrue(!ShapeshiftBlocks.settled(p), "Not settled after a second and a half"))
                .thenExecuteAfter(ShapeshiftBlocks.SETTLE_TICKS / 2 + 3, () -> {
                    h.assertTrue(ShapeshiftBlocks.settled(p), "Settled after three seconds still");
                    h.assertTrue(cell.equals(ShapeshiftBlocks.cell(p)), "In the cell it stood in: " + ShapeshiftBlocks.cell(p));
                    h.assertTrue(p.position().distanceTo(Vec3.atBottomCenterOf(cell)) < 1.0E-3, "Snapped to the cell's centre: " + p.position());
                    h.assertTrue(hidden.getTarget() == null, "A zombie that couldn't see it settle loses it");
                    h.assertTrue(watching.getTarget() == p, "A zombie that watched it settle keeps on");
                    Mob passer = mob(h, EntityType.ZOMBIE, 1, 1);
                    passer.setTarget(p);
                    h.assertTrue(passer.getTarget() == null, "A newcomer doesn't notice a settled block");
                    p.setPos(p.position().add(.6, 0, 0));
                })
                .thenExecuteAfter(2, () -> {
                    h.assertTrue(!ShapeshiftBlocks.settled(p), "A step wakes the block");
                    Mob passer = mob(h, EntityType.ZOMBIE, 2, 1);
                    passer.setTarget(p);
                    h.assertTrue(passer.getTarget() == p, "A moving block can be noticed again");
                    ShapeshiftService.forget(p);
                })
                .thenSucceed();
    }

    private static Mob mob(GameTestHelper h, EntityType<? extends Mob> type, int x, int z) {
        Mob mob = type.create(h.getLevel());
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.moveTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(x, 2, z))));
        h.getLevel().addFreshEntity(mob);
        return mob;
    }
}
