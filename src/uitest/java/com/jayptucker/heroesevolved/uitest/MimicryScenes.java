package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.mimicry.MimicPreviewLink;
import com.jayptucker.heroesevolved.mimicry.MimicTravel;
import com.jayptucker.heroesevolved.mimicry.Seen;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Empathic Mimicry's scenes for {@link NewPowersPreview} ({@code -Ppower=empathic_mimicry}): being themselves, with somebody to copy in every one of them. */
final class MimicryScenes {
    private MimicryScenes() {}

    private static final boolean[] BOTH = {false, true};
    static final ResourceLocation FIRE = ModAbilities.PYROKINESIS_ID, WATER = ModAbilities.HYDROKINESIS_ID, MIND = ModAbilities.TELEPATHY_ID, STONE = ModAbilities.PHASING_ID, COLD = ModAbilities.CRYOKINESIS_ID, SPARK = ModAbilities.ELECTROKINESIS_ID;

    private static void pressed(ServerPlayer p, String name, Move move, Press how) { if (!MimicPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }
    private static Consumer<ServerPlayer> down(String name, Move move, Press how) { return p -> pressed(p, name, move, how); }
    private static Consumer<ServerPlayer> up(Move move) { return p -> MimicPreviewLink.release(p, move); }
    private static Consumer<ServerPlayer> taps(String name, Move move, Press how) { return p -> { pressed(p, name, move, how); MimicPreviewLink.release(p, move); }; }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static void all(ServerPlayer p) { MimicPreviewLink.remembers(p, FIRE, WATER, MIND, STONE); }
    private static void two(ServerPlayer p) { MimicPreviewLink.remembers(p, FIRE, WATER); }
    private static void one(ServerPlayer p) { foe(p, 0, 5, false); look(p, 0, 1.4, 5); }
    private static void near(ServerPlayer p) { ((Mob) foe(p, 0, 2.4, false)).setTarget(p); look(p, 0, 1.4, 2.4); }
    private static void crowd(ServerPlayer p) { for (int i = 0; i < 5; i++) { double a = Math.toRadians(-50 + 25 * i); foe(p, Math.sin(a) * 6, Math.cos(a) * 6, false); } look(p, 0, 1.2, 6); }
    private static void ring(ServerPlayer p) { for (int i = 0; i < 5; i++) { double a = Math.toRadians(72 * i); foe(p, Math.sin(a) * 2.8, Math.cos(a) * 2.8, false); } }
    private static Consumer<ServerPlayer> friend(ResourceLocation power, double x, double z, float yaw) { return p -> { ServerPlayer m = Mates.join(p, power, p.position().add(x, 0, z), yaw, true); m.setHealth(m.getMaxHealth()); }; }
    /** A friend beside them who's looking at the same foe. */
    private static Consumer<ServerPlayer> beside(ResourceLocation power) { return p -> { friend(power, 2.2, .6, 0).accept(p); if (!ACTORS.isEmpty()) Mates.look(Mates.one(0), actor(0).getBoundingBox().getCenter()); }; }
    private static Consumer<ServerPlayer> theyDo(int who, ResourceLocation power, int slot) { return p -> { String id = MimicPreviewLink.id(power, slot); Mates.press(p, who, id); Mates.release(p, who, id); }; }
    private static Consumer<ServerPlayer> sees(int who, Seen what) { return p -> MimicPreviewLink.did(actor(who), what); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, ACTORS.isEmpty() ? null : actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static Consumer<ServerPlayer> hits(int who, float hard) { return p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(who)), hard); }; }
    private static Consumer<ServerPlayer> at(double x, double y, double z) { return p -> look(p, x, y, z); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }
    private static String dark(boolean night) { return night ? "-night" : ""; }
    private static Mob standing(ServerPlayer p, EntityType<? extends Mob> type, double x, double z) { Mob m = foe(p, type, x, z, false); m.setNoAi(true); if (type == EntityType.SKELETON) m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE_BUTTON)); return m; }

    static List<Scene> all() {
        Move copy = Move.COPY, feel = Move.FEEL, stepped = Move.STEP, likewise = Move.LIKEWISE, together = Move.ALL;
        Lens wide = Lens.still(-11, 4, 1, 0, 2.2, 3), field = Lens.still(-6, 3, .5, 0, 1.2, 3), high = Lens.still(-7, 7, -3, 0, .4, 3.5), near = Lens.still(-3.6, 2, 2.6, 0, 1.3, .6), front = Lens.still(-1.7, 1.9, 3.2, 0, 1.2, 0),
                beside = Lens.along(-5, 2.2, 1, 0, 1.2, 1), over = Lens.still(-9, 5.5, 1, 0, 2.4, 3), pair = Lens.still(-3.4, 2.6, -4.4, .8, 1.2, 2.4), mirror = Lens.still(-4.2, 2.2, 1.6, 0, 1.2, 1.6);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a00-first", field).with(20).shoot(2));
        // Whoever they remember, worn.
        for (boolean night : BOTH) {
            s.add(new Scene("a01-one-thread" + dark(night), front).time(when(night)).with(5).set(p -> MimicPreviewLink.remembers(p, FIRE)).shoot(2, 12, 24));
            s.add(new Scene("a02-three" + dark(night), front).time(when(night)).with(12).set(p -> MimicPreviewLink.remembers(p, FIRE, WATER, MIND)).shoot(2, 12, 24));
            s.add(new Scene("a03-four" + dark(night), front).time(when(night)).with(22).set(MimicryScenes::all).shoot(2, 12, 24));
        }
        s.add(new Scene("a04-being-somebody", front).with(22).set(MimicryScenes::all).at(-11, p -> MimicPreviewLink.be(p, 0)).shoot(2, 8, 14, 20, 26));
        s.add(new Scene("a05-walks", Lens.along(-3.4, 1.8, 1.6, 0, 1.1, .4)).with(22).set(MimicryScenes::all).walk(0, 30).shoot(4, 10, 16, 22, 28));
        s.add(new Scene("a06-walks-with-one", Lens.along(-3.4, 1.8, 1.6, 0, 1.1, .4)).with(5).set(p -> MimicPreviewLink.remembers(p, FIRE)).walk(0, 30).shoot(4, 10, 16, 22, 28));
        s.add(new Scene("a07-behind", BACK).hud().with(22).set(MimicryScenes::all).shoot(4, 16));
        s.add(new Scene("a08-first", FIRST).hud().with(22).set(MimicryScenes::all).shoot(4, 16));
        // Copy That.
        for (boolean night : BOTH) s.add(new Scene("b01-copies-fire" + dark(night), pair).time(when(night)).with(20).set(MimicryScenes::one).set(beside(FIRE)).at(0, theyDo(0, FIRE, 0)).at(14, taps("b01", copy, Press.TAP)).shoot(1, 3, 6, 10, 13, 15, 16, 18, 20, 23, 28));
        s.add(new Scene("b02-first", FIRST).hud().with(20).set(MimicryScenes::one).set(friend(FIRE, 2.4, 3.4, 60)).at(0, theyDo(0, FIRE, 0)).at(14, taps("b02", copy, Press.TAP)).shoot(1, 3, 6, 10, 13, 15, 16, 18, 20, 23));
        s.add(new Scene("b03-an-arrow", field).with(20).set(p -> { foe(p, 0, 6, false); standing(p, EntityType.SKELETON, 2, 3); look(p, 0, 1.4, 6); }).at(0, sees(1, Seen.ARROW)).at(10, taps("b03", copy, Press.TAP)).shoot(2, 6, 9, 11, 12, 14, 16, 20));
        for (boolean night : BOTH) s.add(new Scene("b04-a-push" + dark(night), mirror).time(when(night)).with(20).set(MimicryScenes::near).at(0, taps("b04", copy, Press.TAP)).shoot(1, 2, 3, 4, 6, 9, 12));
        s.add(new Scene("b05-keeps", mirror).with(20).set(p -> { foe(p, 0, 6, false); standing(p, EntityType.SKELETON, 1, 2.6); look(p, 0, 1.4, 6); }).at(0, sees(1, Seen.ARROW)).at(10, taps("b05", copy, Press.SNEAK)).shoot(4, 9, 11, 13, 16, 20, 26, 34));
        s.add(new Scene("b06-three-waiting", wide).with(20, "empathic_mimicry_photographic").set(p -> { standing(p, EntityType.SKELETON, -2, 3); standing(p, EntityType.BLAZE, 1, 4); standing(p, EntityType.CREEPER, 3, 2); look(p, 0, 1.4, 5); }).at(0, sees(0, Seen.ARROW)).at(4, sees(1, Seen.THREE_FIREBALLS)).at(8, sees(2, Seen.BOOM)).shoot(3, 7, 11, 16, 24));
        s.add(new Scene("b07-fireballs", field).with(20).set(p -> { foe(p, 0, 7, false); standing(p, EntityType.BLAZE, 2, 3); look(p, 0, 1.4, 7); }).at(0, sees(1, Seen.THREE_FIREBALLS)).at(8, taps("b07", copy, Press.TAP)).shoot(4, 7, 9, 11, 13, 16, 20));
        s.add(new Scene("b08-a-creeper", wide).with(20).set(MimicryScenes::ring).set(p -> standing(p, EntityType.CREEPER, 4, 4)).at(0, sees(5, Seen.BLAST)).at(8, taps("b08", copy, Press.TAP)).shoot(4, 7, 9, 11, 13, 16, 20, 26));
        s.add(new Scene("b09-a-roar", wide).with(20).set(p -> { foe(p, 0, 8, false); standing(p, EntityType.WARDEN, 4, 4); look(p, 0, 1.4, 8); }).at(0, sees(1, Seen.BOOM)).at(8, taps("b09", copy, Press.TAP)).shoot(4, 7, 9, 12, 16, 20, 24, 30));
        s.add(new Scene("b10-back-at-them", field).with(20).set(p -> { standing(p, EntityType.SKELETON, 0, 5); look(p, 0, 1.4, 5); }).at(-3, sees(0, Seen.ARROW)).at(-2, step(FightingStyles.Dodge.LEFT)).at(0, taps("b10", copy, Press.DODGE)).shoot(1, 3, 5, 7, 10, 14));
        // Feel.
        for (boolean night : BOTH) s.add(new Scene("c01-feels" + dark(night), pair).time(when(night)).with(20).set(friend(FIRE, 1.6, 5, 180)).at(-2, at(1.6, 1.4, 5)).at(0, taps("c01", feel, Press.TAP)).shoot(1, 3, 5, 8, 12, 18, 26, 40));
        s.add(new Scene("c02-first", FIRST).hud().with(20).set(friend(FIRE, 0, 5, 180)).at(-2, at(0, 1.4, 5)).at(0, taps("c02", feel, Press.TAP)).shoot(1, 3, 5, 8, 12, 18, 26));
        s.add(new Scene("c03-listens", field).with(20).set(p -> { foe(p, -2, 5, false); foe(p, 2, 5, false); ((Mob) actor(0)).setTarget(p); ((Mob) actor(1)).setTarget(p); look(p, 0, 1.4, 5); }).at(0, down("c03", feel, Press.TAP)).at(8, p -> { for (int i = 0; i < 2; i++) { actor(i).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW)); actor(i).startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND); } }).at(42, up(feel)).shoot(4, 10, 16, 24, 32, 40, 46));
        s.add(new Scene("c04-below", high).with(20).set(MimicryScenes::ring).at(-6, hop(.8)).at(0, taps("c04", feel, Press.AIR)).shoot(1, 3, 5, 8, 12, 18));
        s.add(new Scene("c05-brushes", beside).with(20).set(friend(FIRE, .9, 5, 180)).at(0, taps("c05", feel, Press.SPRINT)).run(-6, 24).shoot(1, 4, 8, 12, 16, 20, 24));
        for (boolean night : BOTH) s.add(new Scene("c06-lends" + dark(night), mirror).time(when(night)).with(20).set(MimicryScenes::all).set(friend(COLD, 0, 3, 180)).at(-2, at(0, 1.4, 3)).at(0, taps("c06", feel, Press.SNEAK)).shoot(1, 3, 6, 9, 12, 16, 20, 28));
        s.add(new Scene("c07-knew", near).with(20).set(MimicryScenes::near).at(-2, step(FightingStyles.Dodge.LEFT)).at(0, taps("c07", feel, Press.DODGE)).walk(6, 40).shoot(1, 4, 8, 14, 22, 34));
        s.add(new Scene("c08-slack", Lens.still(-6, 3, 2, 0, 1.2, 2)).with(20).set(p -> foe(p, 0, 4, false)).at(-4, p -> MimicPreviewLink.tie(p, actor(0))).at(2, at(0, 1.4, 4)).shoot(4, 10, 16, 22, 30));
        // In Step.
        for (boolean night : BOTH) s.add(new Scene("d01-together" + dark(night), Lens.still(-5.5, 3, -2.5, .8, 1.2, 2.4)).time(when(night)).with(20).set(p -> MimicPreviewLink.remembers(p, FIRE)).set(MimicryScenes::one).set(beside(FIRE)).at(-6, p -> { Mates.look(p, Mates.one(0).getEyePosition()); }).at(-5, taps("d01", stepped, Press.TAP)).at(-3, at(0, 1.4, 5)).at(2, theyDo(0, FIRE, 0)).shoot(1, 3, 4, 5, 6, 8, 11, 15, 20, 26));
        s.add(new Scene("d02-lands", over).with(20).set(p -> { ring(p); }).set(friend(FIRE, 2, .5, 0)).at(-8, hop(1.1)).at(-8, p -> hop(1.1).accept(Mates.one(0))).at(-2, taps("d02", stepped, Press.AIR)).shoot(1, 4, 7, 10, 12, 14, 16, 18, 20, 24, 28));
        s.add(new Scene("d03-keeps-up", beside).with(20).set(p -> { Mob horse = foe(p, EntityType.HORSE, 0, 4, false); look(p, 0, 1.4, 4); }).at(0, down("d03", stepped, Press.SPRINT)).each(0, 26, p -> actor(0).setDeltaMovement(0, actor(0).getDeltaMovement().y, .3)).run(-2, 26).shoot(2, 6, 10, 16, 22));
        s.add(new Scene("d04-the-far-side", field).with(20).set(MimicryScenes::one).set(p -> look(p, 0, 1.4, 5)).at(0, taps("d04", stepped, Press.SNEAK)).shoot(1, 2, 4, 6, 9, 12));
        s.add(new Scene("d05-neither-there", field).with(20).set(MimicryScenes::one).set(beside(FIRE)).at(-2, step(FightingStyles.Dodge.LEFT)).at(0, taps("d05", stepped, Press.DODGE)).shoot(1, 3, 6, 10, 16));
        s.add(new Scene("d06-shadow", field).with(20, "empathic_mimicry_shadow").set(MimicryScenes::one).at(0, taps("d06", stepped, Press.TAP)).shoot(1, 2, 4, 8, 16, 30));
        // Likewise.
        for (boolean night : BOTH) s.add(new Scene("e01-arms" + dark(night), near).time(when(night)).with(20).set(MimicryScenes::near).at(0, down("e01", likewise, Press.TAP)).at(8, hits(0, 6)).at(30, up(likewise)).shoot(1, 3, 6, 9, 11, 14, 24, 32, 36));
        int g = 2;
        for (ResourceLocation power : new ResourceLocation[]{FIRE, WATER, STONE, MIND}) for (boolean night : power.equals(FIRE) ? BOTH : new boolean[]{false})
            s.add(new Scene("e0" + g++ + "-guard-" + power.getPath() + dark(night), near).time(when(night)).with(20).set(MimicryScenes::near).set(friend(power, 3, -1, 0)).at(-4, p -> MimicPreviewLink.guarded(Mates.one(0), power)).at(0, down("e02", likewise, Press.TAP)).at(10, hits(0, 6)).at(34, up(likewise)).shoot(1, 3, 6, 9, 11, 13, 20, 30, 36, 40, 44));
        s.add(new Scene("e07-underfoot", over).with(20).set(friend(STONE, 3, -1, 0)).at(-4, p -> MimicPreviewLink.guarded(Mates.one(0), STONE)).at(-6, hop(.9)).at(0, down("e07", likewise, Press.AIR)).shoot(1, 3, 6, 10, 16, 24, 34));
        s.add(new Scene("e08-in-front", beside).with(20).set(friend(FIRE, 3, -1, 0)).at(-4, p -> MimicPreviewLink.guarded(Mates.one(0), FIRE)).at(0, down("e08", likewise, Press.SPRINT)).run(-4, 26).shoot(1, 4, 8, 14, 20, 26));
        s.add(new Scene("e09-round-them", mirror).with(20).set(friend(FIRE, 0, 3, 180)).at(-4, p -> MimicPreviewLink.guarded(Mates.one(0), FIRE)).at(0, down("e09", likewise, Press.SNEAK)).shoot(1, 3, 6, 10, 16, 24, 34));
        s.add(new Scene("e10-gives-it-back", field).with(20).set(MimicryScenes::one).at(-3, hits(0, 4)).at(-2, step(FightingStyles.Dodge.LEFT)).at(0, taps("e10", likewise, Press.DODGE)).shoot(1, 2, 3, 4, 5, 7, 10, 13));
        s.add(new Scene("e11-first", FIRST).hud().with(20).set(MimicryScenes::near).set(friend(FIRE, 3, -1, 0)).at(-4, p -> MimicPreviewLink.guarded(Mates.one(0), FIRE)).at(0, down("e11", likewise, Press.TAP)).at(10, hits(0, 6)).shoot(1, 3, 6, 11, 13, 20));
        // All Together.
        for (boolean night : BOTH) s.add(new Scene("f01-one-after-another" + dark(night), field).time(when(night)).with(20).set(MimicryScenes::all).set(MimicryScenes::one).at(0, taps("f01", together, Press.TAP)).shoot(2, 4, 6, 8, 10, 12, 16, 18, 22, 25, 29, 34, 40));
        s.add(new Scene("f02-at-once", field).with(20).set(MimicryScenes::all).set(MimicryScenes::one).at(0, down("f02", together, Press.TAP)).at(12, up(together)).shoot(4, 8, 12, 13, 14, 16, 18, 20, 23, 28));
        s.add(new Scene("f03-straight-down", over).with(20).set(MimicryScenes::all).set(MimicryScenes::ring).at(-7, hop(1.2)).at(0, taps("f03", together, Press.AIR)).shoot(1, 4, 7, 9, 12, 16, 20, 26));
        s.add(new Scene("f04-straight-ahead", Lens.still(-9, 5, -2, 0, .8, 5)).with(20).set(MimicryScenes::all).set(MimicryScenes::crowd).at(0, taps("f04", together, Press.SPRINT)).run(-4, 6).shoot(1, 3, 5, 8, 11, 14, 18, 24));
        s.add(new Scene("f05-everybody-threaded", wide).with(20).set(MimicryScenes::one).set(beside(FIRE)).set(friend(COLD, -2.4, .4, 0)).at(-6, p -> { MimicPreviewLink.tie(p, Mates.one(0)); MimicPreviewLink.tie(p, Mates.one(1)); }).at(-3, sees(0, Seen.ARROW)).at(0, taps("f05", together, Press.SNEAK)).shoot(1, 3, 5, 8, 12, 18));
        s.add(new Scene("f06-first", FIRST).hud().with(20).set(MimicryScenes::all).set(MimicryScenes::one).at(0, taps("f06", together, Press.TAP)).shoot(2, 4, 6, 8, 12, 16, 22, 28));
        // Everyone I've Met.
        for (boolean night : BOTH) s.add(new Scene("g01-everyone" + dark(night), near).time(when(night)).with(20).set(MimicryScenes::all).at(0, p -> MimicPreviewLink.surge(p, true)).shoot(1, 3, 5, 7, 9, 12, 16, 24, 40));
        s.add(new Scene("g02-does-what-anybody-does", field).with(20).set(MimicryScenes::all).set(p -> { foe(p, 0, 6, false); standing(p, EntityType.SKELETON, 2, 4); look(p, 0, 1.4, 6); }).at(0, p -> MimicPreviewLink.surge(p, true)).at(24, sees(1, Seen.ARROW)).shoot(20, 25, 28, 31, 33, 36));
        for (boolean night : BOTH) s.add(new Scene("g03-only-you" + dark(night), near).time(when(night)).with(20).set(MimicryScenes::all).at(-11, p -> MimicPreviewLink.surge(p, true)).at(10, p -> MimicPreviewLink.surge(p, false)).shoot(8, 11, 14, 18, 24, 32, 44, 60));
        // What the tree adds.
        s.add(node("h01-whip", field, 20, "empathic_mimicry_0_1").set(MimicryScenes::two).set(MimicryScenes::one).shoot(1, 2, 3, 4, 6, 9, 13));
        for (boolean night : BOTH) s.add(node("h02-chorus" + dark(night), field, 20, "empathic_mimicry_chorus").time(when(night)).set(MimicryScenes::all).set(p -> { ring(p); look(p, 0, 1.4, 2.8); }).shoot(1, 4, 8, 14, 20, 26, 34, 50));
        s.add(node("h03-simon-says", field, 20, "empathic_mimicry_simon_says").set(MimicryScenes::one).walk(12, 40).shoot(1, 4, 8, 14, 20, 28, 40, 56));
        s.add(node("h04-overcharge", front, 20, "empathic_mimicry_overcharge").set(MimicryScenes::two).at(-11, p -> MimicPreviewLink.be(p, 0)).shoot(1, 4, 8, 10, 12, 16));
        s.add(node("h05-sense", Lens.still(-10, 6, -6, 0, .8, 5), 20, "empathic_mimicry_sense_powers").set(friend(FIRE, -3, 8, 180)).set(friend(COLD, 4, 11, 180)).shoot(1, 4, 8, 12, 16, 22, 34));
        s.add(node("h06-remembers", near, 20, "empathic_mimicry_i_remember_you").set(MimicryScenes::all).shoot(1, 6, 12, 18, 22, 28, 36));
        s.add(node("h07-calm", field, 20, "empathic_mimicry_2_1").set(friend(FIRE, 2, 2, 200)).at(-3, p -> { Mates.one(0).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200)); p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 200)); }).shoot(1, 4, 8, 12, 18, 24, 30));
        s.add(node("h08-surge", field, 20, "empathic_mimicry_1_1").set(friend(FIRE, 2.4, 2, 200)).set(friend(COLD, -2, 3, 160)).shoot(1, 4, 6, 8, 10, 12, 16, 22, 28));
        s.add(node("h09-absorb", mirror, 20, "empathic_mimicry_absorb_pain").set(friend(FIRE, 0, 3, 180)).at(-3, p -> { look(p, 0, 1.4, 3); Mates.one(0).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 200)); Mates.one(0).addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 200)); }).shoot(1, 3, 6, 10, 14, 18, 24));
        s.add(node("h10-passes", Lens.still(-5, 3, -3, 0, 1.2, 2), 20, "empathic_mimicry_pass_it_along").set(friend(FIRE, -2.4, 3, 160)).set(friend(COLD, 2.4, 3, 200)).at(-3, at(2.4, 1.4, 3)).shoot(1, 4, 8, 12, 16, 22, 30));
        // The Supers.
        for (boolean night : BOTH) s.add(new Scene("i01-everything" + dark(night), Lens.still(-8, 4, 0, 0, 1.4, 4)).time(when(night)).with(20).set(MimicryScenes::all).set(p -> { foe(p, 0, 7, false); look(p, 0, 1.4, 7); }).at(0, p -> ultimate(p, "prismatic_overflow")).shoot(4, 12, 15, 20, 28, 40, 52, 66, 78, 84, 90, 93, 95, 98, 104, 112));
        s.add(new Scene("i02-mirror-soul", near).with(20).set(MimicryScenes::all).set(MimicryScenes::near).at(0, p -> ultimate(p, "empathic_ward")).at(30, hits(0, 8)).shoot(4, 12, 24, 31, 32, 34, 37, 42, 60));
        s.add(new Scene("i03-shared-gift", field).with(20).set(MimicryScenes::all).set(friend(COLD, 2.4, 3, 200)).set(friend(FIRE, -2.4, 3, 160)).at(0, p -> ultimate(p, "kindred_light")).shoot(4, 12, 22, 26, 30, 34, 40, 50));
        // Fighting.
        s.add(strikes("j01-style", NOON).set(MimicryScenes::two)); s.add(strikes("j02-style-night", NIGHT).set(MimicryScenes::two));
        Scene first = new Scene("j03-style-first", FIRST).hud().with(20).set(MimicryScenes::near);
        for (int n = 0; n < 3; n++) first.at(n * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 4;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-mirror-" + way.name().toLowerCase(Locale.ROOT), near).with(20).set(MimicryScenes::near).at(0, step(way)).shoot(1, 3, 6, 10, 14));
        // Getting about, and what nobody tells you.
        s.add(new Scene("t01-goats-feet", field).with(20).set(p -> { standing(p, EntityType.GOAT, 0, 5); look(p, 0, 1, 5); }).at(0, p -> MimicPreviewLink.feet(p, MimicTravel.Way.HOPS)).shoot(1, 4, 8, 12, 16, 22, 28));
        s.add(new Scene("t02-wolfs-feet", field).with(20).set(p -> { standing(p, EntityType.WOLF, 0, 5); look(p, 0, 1, 5); }).at(0, p -> MimicPreviewLink.feet(p, MimicTravel.Way.RUNS)).shoot(4, 10, 16, 22));
        s.add(new Scene("t03-a-bell", wide).with(20).set(p -> { standing(p, EntityType.VILLAGER, 2, 3); }).at(0, sees(0, Seen.BELL)).at(8, taps("t03", copy, Press.TAP)).shoot(4, 9, 12, 14, 18, 22, 28, 34));
        s.add(new Scene("t04-high-five", mirror).with(20).set(friend(FIRE, 0, 2.2, 180)).at(-2, at(0, 1.4, 2.2)).at(0, p -> Mates.one(0).attack(p)).at(2, p -> p.attack(Mates.one(0))).shoot(1, 3, 4, 5, 7, 10, 14));
        // The awakening.
        for (boolean night : BOTH) s.add(new Scene("l01-awakens" + dark(night), Lens.still(-3.6, 2.4, 5.4, 0, 1.4, 0)).time(when(night)).set(p -> { standing(p, EntityType.VILLAGER, -4, -2); standing(p, EntityType.VILLAGER, 4, 1); foe(p, 3, -4, false); }).at(7, NewPowersPreview::awakens).shoot(9, 13, 15, 19, 22, 27, 30, 35, 38, 44, 50, 56, 59, 62, 66, 72, 80, 95));
        return s;
    }
}
