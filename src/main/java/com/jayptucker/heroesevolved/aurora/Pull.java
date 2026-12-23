package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import com.jayptucker.heroesevolved.worldwalking.Seams;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.jayptucker.heroesevolved.aurora.AuroraGeometry.*;
import static com.jayptucker.heroesevolved.aurora.AuroraService.*;

/**
 * Lodestone Pull. Aurora reaches out from the hand in petals and closes round what it was aimed at (the plan, to
 * {@code PULL_TAUT}); then either it tears loose and comes, or, with the key still down, it is reeled in helpless and
 * flung past on release. The other presses pull the wielder instead, push, or drag a dodged foe into the counter.
 */
public final class Pull extends Casts.Cast {
    private static final TagKey<Block> IRON_ORE = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores/iron"));
    /** Longest a reel holds on, and its drain a second. */
    public static final int REEL_MOST = 80;
    public static final double REEL_DRAIN = 4;

    private final Entity body;
    private final boolean reels;
    private boolean reeling;

    private Pull(ServerPlayer p, Entity body, boolean reels) { super(p, NewPowers.AURORA); this.body = body; this.reels = reels; }

    static boolean press(ServerPlayer p, Press how) {
        if (Lodes.LODES.spent(p)) {
            // Dark, but your own Lodes still answer.
            if (AuroraField.lift(p, 16) > 0) { pose(p, ArmPose.AURORA_PULL, 14); return true; }
            say(p, "aurora.heroesevolved.dark");
            return false;
        }
        AuroraField.lift(p, 12);
        double range = pullRange(level(p)) * Iron.field(p.level()) * (Lodes.LODES.surging(p) && has(p, "magnetar") ? 2.5 : 1);
        return switch (how) {
            case AIR -> haulSelf(p, range);
            case SPRINT -> lunge(p, range);
            case SNEAK -> push(p, range);
            case DODGE -> drag(p);
            default -> reach(p, range);
        };
    }

    private static boolean reach(ServerPlayer p, double range) {
        // The two evolutions take the held press; a tap is still a Pull with either.
        if (has(p, "mass_driver")) Casts.start(new Driver(p));
        else if (has(p, "lodestar")) Casts.start(new Lodestar(p));
        LivingEntity foe = target(p, range, Press.TAP);
        // A Worldwalker's shard is iron to her, and brings its seam along.
        Seams.Seam seam = foe == null ? Seams.iron(p, range) : null;
        if (seam != null) {
            pose(p, ArmPose.AURORA_PULL, 18);
            show(p, Piece.AURORA_PULL, hand(p), seam.pin(), .8, p, -1);
            sound(p, p.position(), SoundEvents.TRIDENT_RETURN, .8F, .7F);
            Casts.start(new Tow(p, seam));
            return true;
        }
        Entity thing = foe != null ? foe : loose(p, range);
        BlockPos ore = thing == null ? oreThrough(p, range) : null;
        BlockPos iron = thing == null && ore == null ? ironAimed(p, range) : null;
        if (thing == null && ore == null && iron == null && !has(p, "mass_driver") && !has(p, "lodestar")) {
            say(p, "aurora.heroesevolved.nothing_to_pull");
            return false;
        }
        Vec3 at = thing != null ? thing.getBoundingBox().getCenter() : ore != null ? Vec3.atCenterOf(ore) : iron != null ? Vec3.atCenterOf(iron)
                : p.getEyePosition().add(p.getLookAngle().scale(range * .5));
        pose(p, ArmPose.AURORA_PULL, 18);
        show(p, Piece.AURORA_PULL, hand(p), at, thing == null ? .8 : Math.max(.6, thing.getBbHeight() * .6), p, thing == null ? -1 : thing.getId());
        sound(p, p.position(), SoundEvents.TRIDENT_RETURN, .8F, .7F);
        if (thing != null) Casts.start(new Pull(p, thing, !has(p, "mass_driver") && !has(p, "lodestar")));
        else if (ore != null) Casts.start(new Ore(p, ore));
        else if (iron != null) Casts.start(new Draw(p, iron));
        return true;
    }

    @Override protected boolean tick() {
        if (!body.isAlive() || body.isRemoved() || body.level() != level) return false;
        if (reeling) return reel();
        if (age == PULL_TAUT && reels && Press.held(p, Move.PULL.key) && body instanceof LivingEntity foe && !Casts.boss(foe)) {
            reeling = true;
            flag(p, REELING, true);
            pose(p, ArmPose.AURORA_REEL, REEL_MOST);
            show(p, Piece.AURORA_REEL, hand(p), Casts.centre(foe), foe.getBbHeight(), p, foe.getId());
            return true;
        }
        if (age < PULL_TEAR) return true;
        yank();
        return false;
    }

    private void yank() {
        Vec3 heart = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6));
        Vec3 to = heart.subtract(body.position());
        double d = Math.max(.1, to.horizontalDistance());
        sound(p, body.position(), SoundEvents.CHAIN_BREAK, 1, 1.3F);
        if (!(body instanceof LivingEntity foe)) {
            body.setDeltaMovement(to.scale(Math.min(.32, 3 / to.length())).add(0, .18, 0));
            body.hurtMarked = true;
            Lodes.LODES.pulled(p, body.position(), body instanceof ItemEntity item ? Math.min(3, item.getItem().getCount() * .25) : 1);
            return;
        }
        double grip = Iron.grip(foe) * Iron.field(level);
        Casts.hurt(p, foe, AuroraField.damage(p, 1.6 + 1.4 * grip));
        // Armoured foes come hard; living blood is only tugged. Air drag eats about a tenth a tick, so this lands them in front of you.
        double speed = Math.min(2.4, d * .105 * Math.min(1.1, grip + .2) + .1);
        Casts.move(foe, new Vec3(to.x / d * speed, Math.clamp(to.y * .08 + .24 + d * .012, .1, .9), to.z / d * speed));
        strip(p, foe);
        impact(p, Casts.centre(foe), to.scale(1 / d), foe.getBbHeight() * .6);
    }

    /** Tears iron off a foe: a Lode's worth from any armour, and with Strip a whole piece of a creature's into the orbit. */
    static void strip(ServerPlayer p, LivingEntity foe) {
        int worn = Iron.pieces(foe);
        if (worn == 0) return;
        double lodes = 1;
        if (has(p, "strip")) {
            for (EquipmentSlot slot : Iron.ARMOUR) {
                if (!Iron.is(foe.getItemBySlot(slot))) continue;
                off(p, foe, slot);
                lodes = 3;
                break;
            }
        }
        // Rusted through, it comes off in flakes: twice as many (Entropy).
        Lodes.LODES.pulled(p, Casts.centre(foe), com.jayptucker.heroesevolved.entropy.Places.rusted(foe) ? lodes * 2 : lodes);
    }

    /** One piece of iron off them, on its way to {@code p}. (A player's is only worn down.) */
    private static void off(ServerPlayer p, LivingEntity foe, EquipmentSlot slot) {
        ItemStack piece = foe.getItemBySlot(slot);
        if (foe instanceof Player) piece.hurtAndBreak(6, foe, slot);
        else if (foe instanceof Mob && !Casts.boss(foe)) foe.setItemSlot(slot, ItemStack.EMPTY);
        show(p, Piece.AURORA_SCRAP, Casts.centre(foe), p.position().add(0, 1, 0), 1, p, slot.ordinal());
        sound(p, foe.position(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1, .7F);
    }

    /** As the power wakes, with nothing learned yet: every plate they have on at once, and the blade out of their hand. A player keeps hold of theirs. */
    static void torn(ServerPlayer p, LivingEntity foe) {
        if (!Casts.foe(p, foe) || Casts.boss(foe)) return;
        int n = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!Iron.is(foe.getItemBySlot(slot)) || foe instanceof Player && slot.getType() == EquipmentSlot.Type.HAND) continue;
            off(p, foe, slot);
            n++;
        }
        if (n > 0) Lodes.LODES.pulled(p, Casts.centre(foe), Math.min(4, n + 1));
    }

    /** Held: it comes in slowly, helpless, to an arm's length; let go and it is flung past you. */
    private boolean reel() {
        LivingEntity foe = (LivingEntity) body;
        boolean on = Press.held(p, Move.PULL.key) && age < PULL_TAUT + REEL_MOST && p.distanceToSqr(foe) < 30 * 30;
        if (on && age % 5 == 0) on = OverexertionService.drain(p, REEL_DRAIN / 4);
        Vec3 spot = p.position().add(StyleHits.level(p).scale(2.4)).add(0, .35, 0);
        if (on) {
            Captives.Captive held = Captives.hold(p, foe, Captives.How.HUNG, 6);
            if (held == null) return false;
            Vec3 to = spot.subtract(foe.position());
            // A step along the line each tick, faster for iron; the hold itself eases them onto it.
            held.at = foe.position().add(to.length() < .6 ? to : to.normalize().scale(Math.min(to.length(), .9 + 1.1 * Iron.grip(foe))));
            return true;
        }
        Captives.free(foe);
        Vec3 past = p.position().subtract(foe.position()).multiply(1, 0, 1);
        past = past.lengthSqr() < .01 ? StyleHits.level(p).scale(-1) : past.normalize();
        // Past the shoulder, not through the body.
        Vec3 aside = StyleHits.right(past).scale(.28);
        Casts.hurl(p, foe, past.add(aside).normalize().scale(1.15 + .5 * Iron.grip(foe)).add(0, .42, 0), AuroraField.damage(p, 4));
        strip(p, foe);
        pose(p, ArmPose.AURORA_FLING, 12);
        impact(p, Casts.centre(foe), past, foe.getBbHeight() * .7);
        sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .7F, 1.4F);
        return false;
    }

    @Override protected void end() { if (reeling) { flag(p, REELING, false); if (body instanceof LivingEntity foe) Captives.free(foe); } }

    // ---- What there is to pull

    private static Entity loose(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Entity best = null;
        double score = Double.MAX_VALUE;
        for (Entity e : p.level().getEntities(p, p.getBoundingBox().expandTowards(look.scale(range)).inflate(2), Iron::loose)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double along = to.dot(look), off = to.subtract(look.scale(along)).length();
            if (along < 0 || along > range || off > 1.2 + along * .06 || off + along * .05 > score) continue;
            score = off + along * .05; best = e;
        }
        return best;
    }

    private static BlockPos ironAimed(ServerPlayer p, double range) {
        BlockHitResult hit = p.level().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(range)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.BLOCK && Iron.is(p.level().getBlockState(hit.getBlockPos())) ? hit.getBlockPos() : null;
    }

    /** Iron ore along the aim, through up to six blocks of ground. */
    private static BlockPos oreThrough(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        int solid = 0;
        BlockPos last = null;
        for (double d = 0; d < range; d += .25) {
            BlockPos at = BlockPos.containing(eye.add(look.scale(d)));
            if (at.equals(last) || !p.level().hasChunkAt(at)) continue;
            last = at;
            BlockState state = p.level().getBlockState(at);
            if (state.is(IRON_ORE) || state.is(BlockTags.IRON_ORES)) return at;
            if (!state.isAir() && state.isSolid() && ++solid > 6) return null;
        }
        return null;
    }

    /** Ore Tear: raw iron flies out of the rock. */
    private static final class Ore extends Casts.Cast {
        private final BlockPos ore;
        Ore(ServerPlayer p, BlockPos ore) { super(p, NewPowers.AURORA); this.ore = ore; }
        @Override protected boolean tick() {
            if (age < PULL_TEAR) return true;
            BlockState state = level.getBlockState(ore);
            if (!state.is(BlockTags.IRON_ORES) && !state.is(IRON_ORE) || !WorldMutationPolicy.canEdit(p, level, ore)) return false;
            List<ItemStack> drops = Block.getDrops(state, level, ore, null, p, new ItemStack(Items.IRON_PICKAXE));
            level.destroyBlock(ore, false, p);
            Vec3 at = Vec3.atCenterOf(ore), open = at;
            // It comes out on the near side of the rock, not inside it.
            Vec3 back = p.getEyePosition().subtract(at).normalize();
            for (int i = 0; i < 28 && !level.getBlockState(BlockPos.containing(open)).getCollisionShape(level, BlockPos.containing(open)).isEmpty(); i++) open = open.add(back.scale(.25));
            for (ItemStack stack : drops) {
                ItemEntity item = new ItemEntity(level, open.x, open.y, open.z, stack);
                Vec3 v = p.position().add(0, 1, 0).subtract(open);
                item.setDeltaMovement(v.scale(Math.min(.2, 1.6 / Math.max(1, v.length()))).add(0, .16, 0));
                level.addFreshEntity(item);
            }
            Techniques.find(p, NewPowers.AURORA, "ore_tear");
            Lodes.LODES.pulled(p, open, 1);
            impact(p, open, back, 1.2);
            sound(p, open, SoundEvents.DEEPSLATE_BREAK, 1, .7F);
            return false;
        }
    }

    /** Iron in the world: the field draws a Lode from it. */
    private static final class Draw extends Casts.Cast {
        private final BlockPos from;
        Draw(ServerPlayer p, BlockPos from) { super(p, NewPowers.AURORA); this.from = from; }
        @Override protected boolean tick() {
            if (age < PULL_TEAR) return true;
            Lodes.LODES.pulled(p, Vec3.atCenterOf(from), 2);
            sound(p, Vec3.atCenterOf(from), SoundEvents.CHAIN_HIT, 1, 1.2F);
            return false;
        }
    }

    /** A seam drawn along by the shard that pins it: it comes to rest in front of her, still open. */
    private static final class Tow extends Casts.Cast {
        private final Seams.Seam seam;
        private final Vec3 to;
        Tow(ServerPlayer p, Seams.Seam seam) {
            super(p, NewPowers.AURORA);
            this.seam = seam;
            Vec3 way = seam.at().subtract(p.getEyePosition()).multiply(1, 0, 1);
            to = p.getEyePosition().add((way.lengthSqr() < .01 ? StyleHits.level(p) : way.normalize()).scale(3)).add(0, seam.at().y - p.getEyeY(), 0);
        }
        @Override protected boolean tick() {
            if (age < PULL_TEAR) return true;
            if (age == PULL_TEAR) sound(p, seam.at(), SoundEvents.CHAIN_BREAK, 1, 1.3F);
            return age < PULL_TEAR + 40 && Seams.drag(seam, to, .9);
        }
    }

    // ---- The other presses

    /** In the air: to the block aimed at, or the nearest iron. Near rails, onto them. */
    private static boolean haulSelf(ServerPlayer p, double range) {
        BlockPos rail = rail(p);
        if (rail != null) {
            Techniques.find(p, NewPowers.AURORA, "rail_rider");
            Casts.stop(p, RailRide.class);
            Casts.start(new RailRide(p, rail));
            return true;
        }
        BlockHitResult hit = p.level().clip(new ClipContext(p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 to = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : null;
        if (to == null) {
            BlockPos iron = Iron.nearest(p.level(), p.position(), 12);
            if (iron == null) { say(p, "aurora.heroesevolved.nothing_to_pull"); return false; }
            to = Vec3.atCenterOf(iron);
        }
        pose(p, ArmPose.AURORA_REEL, 14);
        show(p, Piece.AURORA_PULL, hand(p), to, .8, p, -1);
        sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .6F, 1.5F);
        Casts.stop(p, Haul.class);
        Casts.start(new Haul(p, to, null, 4));
        return true;
    }

    /** Sprinting: you go to the foe, and arrive with a knee. */
    private static boolean lunge(ServerPlayer p, double range) {
        LivingEntity foe = target(p, range, Press.SPRINT);
        if (foe == null) return reach(p, range);
        pose(p, ArmPose.AURORA_KNEE, 16);
        show(p, Piece.AURORA_PULL, hand(p), Casts.centre(foe), .6, p, foe.getId());
        sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), .6F, 1.5F);
        Casts.stop(p, Haul.class);
        Casts.start(new Haul(p, foe.position(), foe, 3));
        return true;
    }

    /** Sneaking: the poles meet, and it is thrown off you instead. */
    private static boolean push(ServerPlayer p, double range) {
        LivingEntity foe = target(p, range, Press.SNEAK);
        Entity thing = foe != null ? foe : loose(p, range);
        if (thing == null) { say(p, "aurora.heroesevolved.nothing_to_pull"); return false; }
        pose(p, ArmPose.AURORA_PUSH, 14);
        show(p, Piece.AURORA_PUSH, hand(p), thing.getBoundingBox().getCenter(), 1, p, thing.getId());
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            @Override protected boolean tick() {
                if (!thing.isAlive()) return false;
                if (age < 4) return true;
                Vec3 out = thing.getBoundingBox().getCenter().subtract(p.getEyePosition()).normalize();
                if (thing instanceof LivingEntity body) {
                    double grip = Iron.grip(body) * Iron.field(level);
                    Casts.hurt(p, body, AuroraField.damage(p, 1.5 + grip));
                    Casts.hurl(p, body, out.multiply(1, .3, 1).normalize().scale(.6 + 1.3 * grip).add(0, .3, 0), AuroraField.damage(p, 3));
                } else {
                    thing.setDeltaMovement(out.scale(1.6).add(0, .15, 0)); thing.hurtMarked = true;
                }
                impact(p, thing.getBoundingBox().getCenter(), out, 1);
                sound(p, thing.position(), SoundEvents.SHIELD_BLOCK, 1, .7F);
                return false;
            }
        });
        return true;
    }

    /** After a dodge: the foe you slipped is dragged onto your next strike. */
    private static boolean drag(ServerPlayer p) {
        LivingEntity foe = target(p, 10, Press.DODGE);
        if (foe == null) return reach(p, pullRange(level(p)));
        pose(p, ArmPose.AURORA_PULL, 12);
        show(p, Piece.AURORA_PULL, hand(p), Casts.centre(foe), foe.getBbHeight() * .6, p, foe.getId());
        Casts.start(new Casts.Cast(p, NewPowers.AURORA) {
            @Override protected boolean tick() {
                if (!foe.isAlive()) return false;
                Vec3 spot = p.position().add(StyleHits.level(p).scale(1.5));
                if (age <= 6) { Casts.move(foe, spot.subtract(foe.position()).scale(.45).add(0, .08, 0)); return true; }
                Captives.hold(p, foe, Captives.How.HELD, 14);
                LodestoneStyle.STYLE.load(p, foe);
                strip(p, foe);
                return false;
            }
        });
        sound(p, p.position(), SoundEvents.CHAIN_HIT, 1, .8F);
        return true;
    }

    /** The wielder hauled along the field to a point, or onto a foe. */
    static final class Haul extends Casts.Cast {
        private Vec3 to;
        private final LivingEntity foe;
        private final int from;
        private int stuck;
        private Vec3 was;
        Haul(ServerPlayer p, Vec3 to, LivingEntity foe, int from) { super(p, NewPowers.AURORA); this.to = to; this.foe = foe; this.from = from; was = p.position(); }
        @Override protected boolean tick() {
            if (age < from) return true;
            if (foe != null) { if (!foe.isAlive()) return false; to = foe.position(); }
            Vec3 body = p.position().add(0, foe == null ? .9 : 0, 0), gap = to.subtract(body);
            double near = foe == null ? 1.3 : 1.7 + foe.getBbWidth() * .4;
            if (age > from + 40 || (stuck = p.position().distanceToSqr(was) < .01 ? stuck + 1 : 0) > 4) return finish(gap, gap.length() < near + .8);
            was = p.position();
            if (gap.length() <= near) return finish(gap, true);
            haul(p, gap.normalize().scale(Math.min(1.5, Math.max(.7, gap.length() * .35))));
            return true;
        }
        private boolean finish(Vec3 gap, boolean arrived) {
            Vec3 along = gap.lengthSqr() < 1e-4 ? p.getLookAngle() : gap.normalize();
            // You are let go with a little lift, so the next move can start from the air.
            haul(p, along.multiply(.25, 0, .25).add(0, foe == null ? .42 : .22, 0));
            if (foe != null && arrived) {
                Casts.hurt(p, foe, AuroraField.damage(p, 4.5));
                Casts.hurl(p, foe, along.multiply(1, 0, 1).normalize().scale(.9).add(0, .35, 0), AuroraField.damage(p, 2));
                strip(p, foe);
                impact(p, Casts.centre(foe), along, 1.1);
                sound(p, foe.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, .8F);
            }
            return false;
        }
    }

    // ---- Rail Rider

    private static BlockPos rail(ServerPlayer p) {
        for (BlockPos at : BlockPos.withinManhattan(p.blockPosition().below(), 3, 3, 3))
            if (p.level().hasChunkAt(at) && p.level().getBlockState(at).getBlock() instanceof BaseRailBlock) return at.immutable();
        return null;
    }

    /** Snapped onto the rails without a cart, at a minecart's speed, until they end or you jump off. */
    static final class RailRide extends Casts.Cast {
        private BlockPos at;
        private Direction heading;
        RailRide(ServerPlayer p, BlockPos at) {
            super(p, NewPowers.AURORA); this.at = at; heading = p.getDirection();
            pose(p, ArmPose.AURORA_SLIDE, 200);
        }
        @Override protected boolean tick() {
            if (age > 400 || age > 10 && (p.isShiftKeyDown() || p.onGround() && age > 30 && p.getDeltaMovement().lengthSqr() < .001)) return false;
            Vec3 on = Vec3.atBottomCenterOf(at).add(0, .12, 0);
            for (int hop = 0; hop < 3 && p.position().multiply(1, 0, 1).distanceTo(on.multiply(1, 0, 1)) < .75; hop++) {
                BlockPos next = next();
                if (next == null) { haul(p, Vec3.atLowerCornerOf(heading.getNormal()).scale(.8).add(0, .35, 0)); return false; }
                at = next; on = Vec3.atBottomCenterOf(at).add(0, .12, 0);
            }
            Vec3 to = on.subtract(p.position());
            haul(p, to.normalize().scale(Math.min(to.length(), age < 6 ? .5 : .75)));
            if (age % 10 == 0) sound(p, p.position(), SoundEvents.MINECART_RIDING, .35F, 1.5F);
            if (age % 6 == 0) show(p, Piece.AURORA_TRAIL, p.position(), p.position().subtract(p.getDeltaMovement().scale(3)), 1, null);
            return true;
        }
        private BlockPos next() {
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof BaseRailBlock block)) return null;
            RailShape shape = block.getRailDirection(state, level, at, null);
            Direction[] ends = switch (shape) {
                case NORTH_SOUTH, ASCENDING_NORTH, ASCENDING_SOUTH -> new Direction[] {Direction.NORTH, Direction.SOUTH};
                case EAST_WEST, ASCENDING_EAST, ASCENDING_WEST -> new Direction[] {Direction.EAST, Direction.WEST};
                case SOUTH_EAST -> new Direction[] {Direction.SOUTH, Direction.EAST};
                case SOUTH_WEST -> new Direction[] {Direction.SOUTH, Direction.WEST};
                case NORTH_WEST -> new Direction[] {Direction.NORTH, Direction.WEST};
                case NORTH_EAST -> new Direction[] {Direction.NORTH, Direction.EAST};
            };
            // Never back the way you came: the end that isn't behind, the one ahead first.
            Direction out = ends[0] == heading || ends[1] == heading ? heading : ends[0] == heading.getOpposite() ? ends[1] : ends[1] == heading.getOpposite() ? ends[0]
                    : p.getLookAngle().dot(Vec3.atLowerCornerOf(ends[0].getNormal())) >= p.getLookAngle().dot(Vec3.atLowerCornerOf(ends[1].getNormal())) ? ends[0] : ends[1];
            BlockPos beside = at.relative(out);
            for (BlockPos candidate : new BlockPos[] {beside, beside.above(), beside.below()})
                if (level.hasChunkAt(candidate) && level.getBlockState(candidate).getBlock() instanceof BaseRailBlock) { heading = out; return candidate; }
            return null;
        }
        @Override protected void end() { com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p); StyleMotion.cushion(p, 60); }
    }

    // ---- The evolutions

    /** Lodestar: held, everything iron in a cone keeps drifting in and the orbit fills. */
    static final class Lodestar extends Casts.Cast {
        private boolean on;
        Lodestar(ServerPlayer p) { super(p, NewPowers.AURORA); }
        @Override protected boolean tick() {
            if (age < Press.HOLD) return Press.held(p, Move.PULL.key);
            if (!Press.held(p, Move.PULL.key) || age % 5 == 0 && !OverexertionService.drain(p, REEL_DRAIN / 4)) return false;
            if (!on) { on = true; flag(p, LODESTAR, true); pose(p, ArmPose.AURORA_REEL, 1200); }
            Vec3 heart = p.getEyePosition(), look = p.getLookAngle();
            boolean fed = false;
            for (Entity e : level.getEntities(p, new AABB(heart, heart).inflate(LODESTAR_RANGE), e -> Iron.loose(e) || e instanceof LivingEntity t && Casts.foe(p, t) && Iron.armoured(t))) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(heart);
                double d = to.length();
                if (d > LODESTAR_RANGE || d < 1.8 || to.scale(1 / d).dot(look) < LODESTAR_CONE) continue;
                fed = true;
                if (e instanceof LivingEntity t) {
                    if (!Casts.boss(t)) StyleMotion.push(t, t.getDeltaMovement().multiply(.6, 1, .6).add(to.scale(-.16 * Iron.grip(t) / d)));
                    if (age % 20 == 0) strip(p, t);
                } else { e.setDeltaMovement(e.getDeltaMovement().scale(.7).add(to.scale(-.2 / d))); e.hurtMarked = true; }
            }
            if (age % (fed ? 6 : 14) == 0) Lodes.LODES.pulled(p, heart.add(look.scale(6)), 1);
            if (age % 20 == 0) sound(p, heart, SoundEvents.BEACON_AMBIENT, .8F, 1.6F);
            return true;
        }
        @Override protected void end() { if (on) { flag(p, LODESTAR, false); com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p); } }
    }

    /** Mass Driver: hold to charge a slug through hoops of aurora, let go to fire it through everything in a line. */
    static final class Driver extends Casts.Cast {
        private boolean on;
        private int loaded;
        Driver(ServerPlayer p) { super(p, NewPowers.AURORA); }
        @Override protected boolean tick() {
            boolean held = Press.held(p, Move.PULL.key);
            if (age < Press.HOLD) return held;
            if (!on) {
                loaded = Lodes.LODES.take(p, 3);
                if (loaded == 0) { say(p, "aurora.heroesevolved.no_lodes"); return false; }
                on = true; flag(p, CHARGING, true); pose(p, ArmPose.AURORA_AIM, 1200);
                sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .6F, 1.8F);
            }
            int charge = Math.min(DRIVER_CHARGE, age - Press.HOLD);
            if (held && age % 10 == 0 && !OverexertionService.drain(p, 1.5)) held = false;
            if (charge == DRIVER_CHARGE && age == Press.HOLD + DRIVER_CHARGE) sound(p, p.position(), SoundEvents.CROSSBOW_LOADING_END.value(), 1.2F, .7F);
            if (held && age < 160) return true;
            fire(charge / (double) DRIVER_CHARGE);
            return false;
        }
        private void fire(double k) {
            Vec3 from = hand(p), aim = p.getLookAngle().normalize(), eye = p.getEyePosition();
            Vec3 end = StyleHits.reach(p, eye, aim, DRIVER_RANGE);
            for (LivingEntity foe : StyleHits.foes(p, eye.add(end).scale(.5), eye.distanceTo(end) * .5 + 2)) {
                Vec3 at = Casts.centre(foe), d = at.subtract(eye);
                double along = d.dot(aim);
                if (along < 0 || along > eye.distanceTo(end) + .5 || d.subtract(aim.scale(along)).length() > .9 + foe.getBbWidth() * .5) continue;
                Casts.hurt(p, foe, AuroraField.damage(p, 3 + 6 * k));
                Casts.hurl(p, foe, aim.multiply(1, .3, 1).scale(.5 + 1.1 * k).add(0, .2, 0), AuroraField.damage(p, 2));
                AuroraField.magnetize(p, foe);
                impact(p, at, aim, 1 + k);
            }
            show(p, Piece.AURORA_DRIVER, from, end, .5 + .5 * k, null);
            pose(p, ArmPose.AURORA_PUSH, 14);
            shake(p, from, 14, (float) (.2 + .35 * k), 7);
            sound(p, from, SoundEvents.TRIDENT_THUNDER.value(), .5F, 1.8F);
            sound(p, from, SoundEvents.GENERIC_EXPLODE.value(), .5F, 1.6F);
            if (!p.onGround()) StyleMotion.push(p, p.getDeltaMovement().subtract(aim.scale(.5 * k)));
            // The slug's iron comes home once it has buried itself.
            Lodes.LODES.returned(p, loaded); loaded = 0;
            show(p, Piece.AURORA_HOME, end, p.position(), 3, p);
        }
        @Override protected void end() { if (on) flag(p, CHARGING, false); if (loaded > 0) Lodes.LODES.returned(p, loaded); }
    }
}
