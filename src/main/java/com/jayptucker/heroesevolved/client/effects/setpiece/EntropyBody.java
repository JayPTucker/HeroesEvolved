package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientAged;
import com.jayptucker.heroesevolved.client.ClientAgedBlocks;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.ClientReserves.Held;
import com.jayptucker.heroesevolved.client.aged.AgedTiles;
import com.jayptucker.heroesevolved.entropy.EntropyNodes;
import com.jayptucker.heroesevolved.entropy.EntropyService;
import com.jayptucker.heroesevolved.entropy.Places;
import com.jayptucker.heroesevolved.entropy.Stuff;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.EntropyShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * What lasts as long as the server says it does: flakes coming off everybody the edge is on ({@link ClientAged}), walls and
 * floors coming down block by block ({@link ClientAgedBlocks}), and the grit that comes off a bearer's hands while they are
 * holding, leaning, kneeling or worn grey. The age itself is painted on by {@code client/aged}.
 */
final class EntropyBody {
    private static final double[] HEIGHT = {.5, .9, .66, .24};

    private EntropyBody() {}

    static boolean live() { return ClientAged.any() || ClientAgedBlocks.live() || ClientReserves.any("entropy"); }

    static void drawLive(Canvas c) {
        if (!c.solid()) return;
        float t = clock(c);
        for (ClientAged.Body b : ClientAged.all()) if (c.level.getEntity(b.id) instanceof LivingEntity body && !body.isInvisible() && !ConjureArt.self(body) && body.position().distanceToSqr(c.camera()) < 64 * 64) shed(c, b, body, t);
        for (ClientAgedBlocks.Patch p : ClientAgedBlocks.all()) if (p.from.distanceToSqr(c.camera()) < 110 * 110) {
            if (p.kind == Kind.FALL) down(c, p); else if (p.kind == Kind.TOPPLE) felled(c, p);
        }
        for (Held held : ClientReserves.drawn("entropy")) if (c.level.getEntity(held.entity) instanceof LivingEntity body && body.isAlive() && !body.isSpectator() && !body.isInvisible() && body.position().distanceToSqr(c.camera()) < 64 * 64) bearer(c, held, body, t);
    }

    /** Loose scales dropping off whatever is going, and the odd one off what has gone. */
    private static void shed(Canvas c, ClientAged.Body b, LivingEntity body, float t) {
        if (!b.coming() || b.worn) return;
        Vec3 at = body.getPosition(c.partial);
        double tall = body.getBbHeight(), wide = body.getBbWidth() * .5;
        float k = light(c, at);
        double now = c.level.getGameTime() + (double) c.partial;
        for (int i = 0; i < 4; i++) {
            if (b.state[i] != Places.GOING && b.state[i] != Places.OLD) continue;
            float done = b.done(i, now);
            int n = b.state[i] == Places.GOING ? 5 : 2;
            for (int j = 0; j < n; j++) {
                float life = 26, clock = t + j * life / n + i * 7, e = clock % life;
                int q = (int) (clock / life) * 13 + j * 31 + i * 101 + (b.seed & 0xFFF);
                double turn = hash(q, 1) * 6.28;
                Vec3 p = at.add(Math.cos(turn) * wide, tall * (HEIGHT[i] + (hash(q, 2) - .5) * .22), Math.sin(turn) * wide);
                falls(c, p, new Vec3(Math.cos(turn) * .012, .004, Math.sin(turn) * .012), e, .032 * Math.max(1, wide * 1.6) * (.4 + .6 * done) * (1 - e / life), FALLS * .8, at.y,
                        j % 3 == 0 && b.state[i] == Places.GOING ? pick(GREENS, q, 3) : pick(left(b.stuff[i].ordinal()), q, 3), k, q);
            }
        }
    }

    private static final Vec3[] CORNERS = {new Vec3(-.24, .24, .2), new Vec3(.25, .22, -.24), new Vec3(-.2, -.24, -.22), new Vec3(.22, -.25, .24), new Vec3(0, 0, 0)};

    /** What a block's rubble comes down on: the first thing under it that isn't coming down too. */
    private static double under(Canvas c, ClientAgedBlocks.Patch p, BlockPos pos) {
        for (int i = 1; i <= 7; i++) {
            BlockPos at = pos.below(i);
            if (p.cells.containsKey(at)) continue;
            var shape = c.level.getBlockState(at).getCollisionShape(c.level, at);
            if (!shape.isEmpty()) return at.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
        }
        return pos.getY() - 7;
    }

    /** A wall coming down from where it was touched: each block lets go in lumps on the tick the server takes it out. */
    private static void down(Canvas c, ClientAgedBlocks.Patch p) {
        float age = p.age(c.partial);
        boolean many = p.cells.size() > 60;
        for (ClientAgedBlocks.Cell cell : p.cells.values()) {
            float e = age - cell.delay - 1;
            if (e < 0 || e > 40) continue;
            Vec3 at = Vec3.atCenterOf(cell.pos), away = norm(at.subtract(p.from));
            int seed = cell.pos.hashCode() & 0xFFFF, stuff = Stuff.of(cell.was).ordinal();
            float[] base = rgb(AgedTiles.colour(cell.was, cell.pos));
            float k = light(c, cell.pos), gone = 1 - smooth(26, 40, e);
            double low = under(c, p, cell.pos);
            boolean leaves = cell.was.is(net.minecraft.tags.BlockTags.LEAVES);
            for (int i = 0; i < (leaves ? 0 : many ? 3 : 5); i++) {
                int q = seed + i * 17;
                float s = (many ? .23F : .19F) * (.7F + .6F * hash(q, 1)) * gone;
                Vec3 v = new Vec3((hash(q, 2) - .5) * .05, .01, (hash(q, 3) - .5) * .05).add(away.scale(.02));
                lump(c, at.add(CORNERS[i]), v, e - 2 * hash(q, 4), s, s * .8F, s, low, mix(base, pick(left(stuff), q, 5), .62F), k, q);
            }
            for (int i = 0; i < (leaves ? many ? 9 : 16 : many ? 4 : 9); i++) {
                int q = seed + 300 + i * 13;
                falls(c, at.add((hash(q, 1) - .5) * .9, (hash(q, 2) - .5) * .9, (hash(q, 3) - .5) * .9), new Vec3((hash(q, 4) - .5) * .06, .02, (hash(q, 5) - .5) * .06), e - 4 * hash(q, 6), (leaves ? .1 : .05) * gone, leaves ? FALLS * (.55 + .5 * hash(q, 9)) : FALLS, low, leaves ? pick(DEAD, q, 7) : pick(i % 3 == 0 ? GREYS : LEAVES, q, 7), k, q);
            }
        }
    }

    /** What a dead tree lets go of: its leaves, long since brown, and twigs. */
    private static final float[][] DEAD = {LEAF, LEAF_D, LEAF, WOOD_D, LEAF_L, LEAF_D};

    /** A tree or a tower cut at the foot: it comes over in one piece ({@link ClientAgedBlocks} draws it), and bursts along its length. */
    private static void felled(Canvas c, ClientAgedBlocks.Patch p) {
        float e = p.age(c.partial) - EntropyNodes.TOPPLE;
        if (e < 0 || e > 44) return;
        Vec3 foot = p.foot();
        float gone = 1 - smooth(26, 44, e);
        int i = 0, every = Math.max(1, p.cells.size() / 90);
        for (ClientAgedBlocks.Cell cell : p.cells.values()) {
            if (i++ % every != 0) continue;
            Vec3 at = p.over(Vec3.atCenterOf(cell.pos), Math.PI / 2);
            int seed = cell.pos.hashCode() & 0xFFFF, stuff = Stuff.of(cell.was).ordinal();
            float[] base = rgb(AgedTiles.colour(cell.was, cell.pos));
            float k = light(c, at.add(0, .6, 0));
            double low = Math.min(at.y, floor(c, new Vec3(at.x, foot.y + .5, at.z), 5));
            boolean leaves = cell.was.is(net.minecraft.tags.BlockTags.LEAVES);
            for (int j = 0; j < (leaves ? 0 : 3); j++) {
                int q = seed + j * 17;
                float s = .2F * (.6F + .7F * hash(q, 1)) * gone;
                lump(c, at.add(CORNERS[j]), new Vec3((hash(q, 2) - .5) * .16, .07 + .1 * hash(q, 3), (hash(q, 4) - .5) * .16).add(p.way.scale(.05)), e, s, s * .7F, s, low, mix(base, pick(left(stuff), q, 5), .5F), k, q);
            }
            for (int j = 0; j < (leaves ? 14 : 4); j++) {
                int q = seed + 200 + j * 17;
                if (leaves) { falls(c, at.add((hash(q, 1) - .5) * 1.6, (hash(q, 7) - .5) * 1.4, (hash(q, 2) - .5) * 1.6), new Vec3((hash(q, 3) - .5) * .22, .03 + .12 * hash(q, 4), (hash(q, 5) - .5) * .22), e, (.07 + .06 * hash(q, 8)) * gone, FALLS * (.7 + .5 * hash(q, 9)), low, pick(DEAD, q, 6), k, q); continue; }
                falls(c, at.add((hash(q, 1) - .5), 0, (hash(q, 2) - .5)), new Vec3((hash(q, 3) - .5) * .2, .06 + .08 * hash(q, 4), (hash(q, 5) - .5) * .2), e, .06 * gone, FALLS, low, pick(j == 0 ? GREYS : LEAVES, q, 6), k, q);
            }
        }
    }

    /** What the bearer's own hands and arms let go of. */
    private static void bearer(Canvas c, Held held, LivingEntity body, float t) {
        Vec3 at = body.getPosition(c.partial);
        float k = light(c, at);
        boolean one = held.flag(EntropyService.KEEPING) || held.flag(EntropyService.SPOIL), both = held.flag(EntropyService.PALMS) || held.flag(EntropyService.LEANING) || held.flag(EntropyService.WALKING) || held.flag(EntropyService.KNEELING) || held.flag(EntropyService.CLIMBING);
        for (int side = 0; side < 2; side++) {
            if (!both && !(one && side == 0)) continue;
            Vec3 palm = hand(c, body, side == 0);
            for (int j = 0; j < 5; j++) {
                float clock = t + j * 4, e = clock % 20;
                int q = (int) (clock / 20) * 7 + j * 31 + side * 517 + body.getId();
                falls(c, palm.add((hash(q, 1) - .5) * .18, (hash(q, 2) - .5) * .1, (hash(q, 3) - .5) * .18), new Vec3((hash(q, 4) - .5) * .03, .01, (hash(q, 5) - .5) * .03), e, .026 * (1 - e / 20), FALLS, at.y, j == 0 ? pick(GREENS, q, 6) : pick(LEAVES, q, 6), k, q);
            }
        }
        // Gone Grey, and the price of it: it comes off them as they move.
        float worn = held.surging() || held.spent() ? 1 : 0;
        if (worn > 0 && !ConjureArt.self(body)) for (int j = 0; j < 12; j++) {
            float life = 24, clock = t + j * 2, e = clock % life;
            int q = (int) (clock / life) * 11 + j * 37 + body.getId();
            double turn = hash(q, 1) * 6.28;
            falls(c, at.add(Math.cos(turn) * .3, .3 + 1.4 * hash(q, 2), Math.sin(turn) * .3), new Vec3(Math.cos(turn) * .015, held.surging() ? .02 : .002, Math.sin(turn) * .015), e, .034 * (1 - e / life), FALLS * (held.surging() ? .7 : 1), at.y, pick(GREYS, q, 3), k, q);
        }
    }
}
