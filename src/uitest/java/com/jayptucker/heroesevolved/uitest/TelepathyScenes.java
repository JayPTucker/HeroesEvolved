package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.telepathy.TelepathyMoves.Move;
import com.jayptucker.heroesevolved.telepathy.TelepathyPreviewLink;
import com.jayptucker.heroesevolved.telepathy.ThoughtKind;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Lens;
import com.jayptucker.heroesevolved.uitest.NewPowersPreview.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.uitest.NewPowersPreview.*;
import static com.jayptucker.heroesevolved.uitest.RemadeScenes.*;

/** Telepathy's scenes for {@link NewPowersPreview} ({@code -Ppower=telepathy}): what's in a head, what goes round theirs, and each of the five keys by each way it can be pressed. */
final class TelepathyScenes {
    private TelepathyScenes() {}

    private static final boolean[] BOTH = {false, true};

    private static Scene out(String name, Lens lens, Move move, Press how, int until) { return new Scene(name, lens).with(20).at(0, p -> pressed(p, name, move, how)).at(until, p -> TelepathyPreviewLink.release(p, move)); }
    private static void pressed(ServerPlayer p, String name, Move move, Press how) { if (!TelepathyPreviewLink.press(p, move, how)) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": " + move + " " + how + " refused"); }
    private static LivingEntity actor(int i) { return (LivingEntity) ACTORS.get(i); }
    private static void one(ServerPlayer p) { TelepathyPreviewLink.after(foe(p, 0, 5, false), p); look(p, 0, 1.4, 5); }
    private static void near(ServerPlayer p) { TelepathyPreviewLink.after(foe(p, 0, 2.6, false), p); }
    /** One of everything there is to think, side by side. */
    private static void everybody(ServerPlayer p) {
        Mob a = foe(p, 3, 6, false), b = foe(p, EntityType.SHEEP, 1.4, 6.4, false), c = foe(p, EntityType.COW, -.4, 6.8, false), d = foe(p, EntityType.VILLAGER, -2.2, 6.4, false), e = foe(p, EntityType.VINDICATOR, -3.8, 6, false), f = foe(p, EntityType.CREEPER, 4.8, 6.8, false);
        TelepathyPreviewLink.after(a, p);
        TelepathyPreviewLink.thinks(p, b, ThoughtKind.RUN, a); TelepathyPreviewLink.thinks(p, c, ThoughtKind.HUNGRY, null); TelepathyPreviewLink.thinks(p, d, ThoughtKind.WAIT_FOR_ME, p);
        TelepathyPreviewLink.thinks(p, e, ThoughtKind.WAIT_HERE, null);
        ((net.minecraft.world.entity.monster.Creeper) f).setSwellDir(0);
        TelepathyPreviewLink.thinks(p, f, ThoughtKind.ANY_SECOND, null);
        look(p, 0, 1, 6);
    }
    /** With its own ideas left in, for what they get up to once they've been given somebody else's. */
    private static Mob wild(ServerPlayer p, EntityType<? extends Mob> type, double dx, double dz) {
        Mob m = foe(p, type, dx, dz, false);
        m.discard(); ACTORS.remove(m);
        Mob w = type.create(p.serverLevel());
        w.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
        w.moveTo(m.getX(), m.getY(), m.getZ(), m.getYRot(), 0); w.setYHeadRot(m.getYRot()); w.yBodyRot = m.getYRot();
        w.setPersistenceRequired();
        w.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400); w.setHealth(400);
        w.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        p.serverLevel().addFreshEntity(w); ACTORS.add(w);
        return w;
    }
    private static void crowd(ServerPlayer p) {
        for (int i = 0; i < 5; i++) { double a = Math.toRadians(-60 + 30 * i); TelepathyPreviewLink.after(foe(p, Math.sin(a) * 6, Math.cos(a) * 6, false), p); }
        look(p, 0, 1.2, 6);
    }
    /** Close all round, for what's done from above. */
    private static void ring(ServerPlayer p) { for (int i = 0; i < 5; i++) { double a = Math.toRadians(72 * i); TelepathyPreviewLink.after(foe(p, Math.sin(a) * 2.8, Math.cos(a) * 2.8, false), p); } }
    private static Consumer<ServerPlayer> carrying(ThoughtKind... kinds) { return p -> { for (ThoughtKind k : kinds) TelepathyPreviewLink.carry(p, k, ACTORS.isEmpty() ? null : actor(0)); }; }
    private static Consumer<ServerPlayer> readAll(int depth) { return p -> { for (var a : List.copyOf(ACTORS)) if (a instanceof LivingEntity t) TelepathyPreviewLink.read(p, t, depth); }; }
    private static Consumer<ServerPlayer> emptied(int i) { return p -> TelepathyPreviewLink.empty(p, actor(i), 200); }
    private static Consumer<ServerPlayer> step(FightingStyles.Dodge way) { return p -> { FightingStyles.dodge(p, way); Press.dodge(p, actor(0)); }; }
    private static Consumer<ServerPlayer> hop(double up) { return p -> Casts.launch(p, new Vec3(0, up, 0)); }
    private static void friend(ServerPlayer p, double x, double z) { Mates.join(p, ModAbilities.TELEPATHY_ID, p.position().add(x, 0, z), 180, true); }
    private static int when(boolean night) { return night ? NIGHT : NOON; }
    private static String dark(boolean night) { return night ? "-night" : ""; }

    static List<Scene> all() {
        Move look = Move.READ, take = Move.TAKE, give = Move.GIVE, link = Move.LINK, pup = Move.PUPPET;
        Lens field = Lens.still(-6, 3, .5, 0, 1.4, 3), high = Lens.still(-7, 7, -3, 0, .4, 3.5), near = Lens.still(-3.6, 2, 2.6, 0, 1.3, .6), row = Lens.still(0, 2.2, 0, 0, 1.6, 6), beside = Lens.along(-5, 2.2, 1, 0, 1.2, 1), head = Lens.still(-1.6, 2.2, 1.9, 0, 1.7, 0);
        List<Scene> s = new ArrayList<>();
        // What's in a head, and what goes round theirs.
        for (boolean night : BOTH) {
            s.add(new Scene("a01-thoughts" + dark(night), row).time(when(night)).with(20).set(TelepathyScenes::everybody).at(-8, readAll(1)).shoot(2, 8, 14, 22));
            s.add(new Scene("a02-carrying" + dark(night), head).time(when(night)).with(20).set(TelepathyScenes::one).at(-8, carrying(ThoughtKind.GET_THEM, ThoughtKind.RUN, ThoughtKind.HUNGRY)).shoot(1, 6, 12, 20));
            s.add(new Scene("a03-blank" + dark(night), Lens.still(-2.2, 2, 3.2, 0, 1.7, 5)).time(when(night)).with(20).set(TelepathyScenes::one).at(-10, readAll(1)).at(-4, emptied(0)).shoot(-3, 0, 6, 14, 24));
        }
        s.add(new Scene("a04-first", FIRST).hud().with(20).set(TelepathyScenes::everybody).at(-8, readAll(1)).at(-6, carrying(ThoughtKind.GET_THEM, ThoughtKind.RUN, ThoughtKind.HUNGRY)).shoot(2, 10));
        s.add(new Scene("a05-back", BACK).hud().with(20).set(TelepathyScenes::everybody).at(-8, readAll(1)).at(-6, carrying(ThoughtKind.GET_THEM, ThoughtKind.RUN)).shoot(2, 10));
        s.add(new Scene("a06-deep-first", FIRST).hud().with(20).set(TelepathyScenes::everybody).at(-8, readAll(2)).shoot(2, 10));
        s.add(new Scene("a07-knocked", near).with(20).set(TelepathyScenes::near).at(-6, carrying(ThoughtKind.GET_THEM, ThoughtKind.RUN)).at(0, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(0)), 6); }).shoot(0, 2, 5, 9, 14));
        // Read Mind.
        for (boolean night : BOTH) s.add(out("b01-look" + dark(night), field, look, Press.TAP, 1).time(when(night)).set(TelepathyScenes::one).shoot(1, 3, 6, 10, 16));
        s.add(out("b02-deep", field, look, Press.TAP, 90).set(TelepathyScenes::one).shoot(10, 30, 42, 60, 82, 96));
        s.add(out("b03-deep-first", FIRST, look, Press.TAP, 90).hud().set(TelepathyScenes::one).shoot(2, 10, 30, 42, 60, 82));
        s.add(out("b04-down", high, look, Press.AIR, 1).set(TelepathyScenes::crowd).at(-7, hop(.9)).shoot(1, 3, 6, 10, 16));
        s.add(out("b05-brush", beside, look, Press.SPRINT, 1).set(p -> { foe(p, 1, 9, false); foe(p, -1.2, 13, false); foe(p, 1, 17, false); }).run(-12, 34).shoot(1, 8, 16, 24, 32));
        s.add(out("b06-knew", near, look, Press.DODGE, 1).set(TelepathyScenes::near).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 16));
        // Take.
        for (boolean night : BOTH) s.add(out("c01-pluck" + dark(night), field, take, Press.TAP, 1).time(when(night)).set(TelepathyScenes::one).at(-8, readAll(1)).shoot(1, 2, 3, 5, 7, 10, 14, 20));
        s.add(out("c02-two", field, take, Press.TAP, 24).set(TelepathyScenes::one).at(-8, readAll(1)).shoot(2, 8, 10, 12, 15, 20, 28));
        s.add(out("c03-scoop", high, take, Press.AIR, 1).set(TelepathyScenes::ring).at(-8, readAll(1)).at(-7, hop(.9)).shoot(1, 3, 6, 9, 13, 18));
        s.add(out("c04-lift", beside, take, Press.SPRINT, 1).set(p -> TelepathyPreviewLink.after(foe(p, 1, 4.6, false), p)).at(-10, readAll(1)).run(-12, 20).shoot(1, 3, 6, 10, 16));
        s.add(out("c05-soothe", field, take, Press.SNEAK, 1).set(p -> { friend(p, 0, 3); Mates.one(0).addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 400, 1)); look(p, 0, 1.4, 3); }).shoot(1, 3, 6, 10, 16));
        s.add(out("c06-catch", near, take, Press.DODGE, 1).set(TelepathyScenes::near).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10, 16));
        s.add(out("c07-pluck-first", FIRST, take, Press.TAP, 1).hud().set(TelepathyScenes::one).at(-8, readAll(1)).shoot(1, 2, 3, 5, 7, 10, 14, 20));
        s.add(out("c08-jukebox", field, take, Press.TAP, 1).set(p -> {
            block(p, 0, 0, 4, Blocks.JUKEBOX.defaultBlockState());
            if (p.serverLevel().getBlockEntity(net.minecraft.core.BlockPos.containing(p.position().add(0, 0, 4))) instanceof JukeboxBlockEntity box) box.setTheItem(new ItemStack(Items.MUSIC_DISC_CAT));
            look(p, 0, .5, 4);
        }).shoot(1, 3, 6, 10, 16));
        // Give.
        for (boolean night : BOTH) s.add(out("d01-give" + dark(night), field, give, Press.TAP, 1).time(when(night)).set(TelepathyScenes::one).at(-10, readAll(1)).at(-8, carrying(ThoughtKind.HUNGRY)).shoot(1, 2, 3, 5, 7, 10, 14, 20));
        s.add(out("d02-press", field, give, Press.TAP, 24).set(TelepathyScenes::one).at(-10, readAll(1)).at(-8, carrying(ThoughtKind.HUNGRY)).shoot(2, 8, 10, 12, 15, 20, 28));
        s.add(out("d03-sprinkle", high, give, Press.AIR, 1).set(TelepathyScenes::ring).at(-10, readAll(1)).at(-8, carrying(ThoughtKind.RUN)).at(-7, hop(.9)).shoot(1, 3, 6, 9, 13, 18));
        s.add(out("d04-toss", beside, give, Press.SPRINT, 1).set(p -> foe(p, 0, 16, false)).at(-8, carrying(ThoughtKind.HUNGRY)).run(-12, 14).shoot(1, 3, 6, 10, 16, 24));
        s.add(out("d05-pass-on", near, give, Press.DODGE, 1).set(TelepathyScenes::near).set(p -> foe(p, 1.8, 3, false)).at(-8, carrying(ThoughtKind.GET_THEM)).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10, 16));
        s.add(out("d06-give-first", FIRST, give, Press.TAP, 1).hud().set(TelepathyScenes::one).at(-10, readAll(1)).at(-8, carrying(ThoughtKind.HUNGRY)).shoot(1, 2, 3, 5, 7, 10, 14, 20));
        s.add(new Scene("d07-each-other", high).with(20).set(p -> { wild(p, EntityType.ZOMBIE, -2.5, 6); wild(p, EntityType.ZOMBIE, 2.5, 6); look(p, 0, 1, 6); }).at(-10, readAll(1))
                .at(-4, p -> { TelepathyPreviewLink.thinks(p, actor(0), ThoughtKind.GET_THEM, actor(1)); TelepathyPreviewLink.thinks(p, actor(1), ThoughtKind.GET_THEM, actor(0)); }).shoot(0, 12, 24, 36, 50));
        s.add(new Scene("d08-from-a-chicken", high).with(20).set(p -> { wild(p, EntityType.PILLAGER, 0, 4); foe(p, EntityType.CHICKEN, 0, 2.6, false); look(p, 0, 1, 4); }).at(-10, readAll(1)).at(-4, p -> TelepathyPreviewLink.thinks(p, actor(0), ThoughtKind.RUN, actor(1))).shoot(0, 12, 24, 36));
        s.add(new Scene("d09-tune", high).with(20).set(p -> { wild(p, EntityType.PILLAGER, 0, 5); wild(p, EntityType.VILLAGER, 1.8, 6); look(p, 0, 1, 5); }).at(-10, readAll(1)).at(-4, p -> { TelepathyPreviewLink.thinks(p, actor(0), ThoughtKind.TUNE, null); TelepathyPreviewLink.thinks(p, actor(1), ThoughtKind.TUNE, null); }).shoot(0, 5, 10, 15, 20));
        s.add(new Scene("d10-asleep", field).with(20).set(TelepathyScenes::one).at(-10, readAll(1)).at(-4, p -> TelepathyPreviewLink.thinks(p, actor(0), ThoughtKind.SLEEP, null)).shoot(0, 12, 24));
        s.add(new Scene("d11-eyes-shut", field).with(20).set(TelepathyScenes::one).at(-10, readAll(1)).at(-4, p -> TelepathyPreviewLink.thinks(p, actor(0), ThoughtKind.ANY_SECOND, null)).shoot(0, 12, 24));
        s.add(new Scene("d12-self", near).with(20).set(TelepathyScenes::one).at(-10, carrying(ThoughtKind.HUNGRY)).at(-2, p -> { p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), 0, 85); }).at(0, p -> pressed(p, "d12", give, Press.TAP)).at(1, p -> TelepathyPreviewLink.release(p, give)).shoot(1, 4, 8, 14, 22));
        // Mind Link.
        for (boolean night : BOTH) s.add(out("e01-link" + dark(night), field, link, Press.TAP, 1).time(when(night)).set(p -> { friend(p, 0, 4); look(p, 0, 1.4, 4); }).shoot(1, 3, 6, 10, 16, 24));
        s.add(out("e02-gather", field, link, Press.TAP, 24).set(p -> { friend(p, 0, 4); friend(p, 2.5, 3.5); look(p, 0, 1.4, 4); }).shoot(4, 10, 14, 20, 28));
        s.add(out("e03-bird", WIDE, link, Press.AIR, 1).set(p -> { Mob b = foe(p, EntityType.PARROT, 0, 8, false); b.setNoGravity(true); b.setPos(b.getX(), b.getY() + 4, b.getZ()); look(p, 0, 4, 8); }).at(-7, hop(.9)).shoot(1, 4, 8, 14, 22));
        s.add(out("e04-this-way", high, link, Press.SPRINT, 1).set(p -> friend(p, 1.5, -2)).run(-12, 14).shoot(1, 4, 8, 14, 22, 30));
        s.add(out("e05-hush", field, link, Press.SNEAK, 1).set(p -> { friend(p, 0, 4); look(p, 0, 1.4, 4); }).at(-10, p -> { TelepathyPreviewLink.press(p, link, Press.TAP); TelepathyPreviewLink.release(p, link); }).shoot(1, 4, 8, 14, 22));
        s.add(out("e06-duck", near, link, Press.DODGE, 1).set(TelepathyScenes::near).set(p -> friend(p, 1.6, .5)).at(-3, step(FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 16));
        // Puppet.
        for (boolean night : BOTH) s.add(out("f01-step-in" + dark(night), field, pup, Press.TAP, 1).time(when(night)).set(TelepathyScenes::one).at(-10, readAll(1)).at(-6, emptied(0)).shoot(1, 3, 6, 10, 16, 26, 36, 50));
        s.add(out("f02-arms-length", field, pup, Press.TAP, 60).set(p -> { one(p); foe(p, 1.4, 6, false); }).at(-10, readAll(1)).at(-6, emptied(0)).shoot(4, 10, 16, 24, 32, 44, 58, 64));
        s.add(out("f03-arms-length-first", FIRST, pup, Press.TAP, 60).hud().set(p -> { one(p); foe(p, 1.4, 6, false); }).at(-10, readAll(1)).at(-6, emptied(0)).shoot(4, 10, 16, 24, 32, 44, 58, 64));
        s.add(out("f04-wings", WIDE, pup, Press.AIR, 1).set(p -> { Mob b = foe(p, EntityType.CHICKEN, 0, 6, false); look(p, 0, .6, 6); }).at(-7, hop(.9)).shoot(1, 4, 8, 14, 22));
        s.add(out("f05-on-you-go", field, pup, Press.SPRINT, 1).set(TelepathyScenes::one).at(-10, readAll(1)).at(-6, emptied(0)).run(-8, 4).shoot(1, 4, 8, 14, 24));
        s.add(out("f06-one-second", near, pup, Press.DODGE, 1).set(TelepathyScenes::near).set(p -> foe(p, 1.4, 3.2, false)).at(-3, step(FightingStyles.Dodge.LEFT)).shoot(1, 3, 5, 8, 12, 18, 24));
        // Everyone at Once.
        for (boolean night : BOTH) s.add(new Scene("g01-everyone" + dark(night), high).time(when(night)).with(20).set(TelepathyScenes::crowd).at(-6, carrying(ThoughtKind.RUN)).at(0, TelepathyPreviewLink::surge).at(24, p -> pressed(p, "g01", give, Press.TAP)).at(25, p -> TelepathyPreviewLink.release(p, give)).shoot(1, 4, 8, 14, 22, 26, 30, 36, 46));
        s.add(new Scene("g02-everyone-first", FIRST).hud().with(20).set(TelepathyScenes::crowd).at(-6, carrying(ThoughtKind.RUN)).at(0, TelepathyPreviewLink::surge).at(24, p -> pressed(p, "g02", give, Press.TAP)).at(25, p -> TelepathyPreviewLink.release(p, give)).shoot(1, 8, 22, 26, 30));
        // What the tree adds.
        s.add(node("h01-drop-it", field, 20, "telepathy_0_1").set(TelepathyScenes::one).shoot(1, 3, 5, 8, 12, 18));
        s.add(node("h02-persuasion", field, 20, "telepathy_persuasion").set(TelepathyScenes::one).shoot(4, 14, 26, 38, 42, 50));
        s.add(node("h03-far-hearing", near, 20, "telepathy_1_1").set(TelepathyScenes::one).shoot(4, 14, 30));
        s.add(node("h04-memory", high, 20, "telepathy_memory_walk").set(TelepathyScenes::one).shoot(4, 14, 30, 50));
        s.add(node("h05-daydream", field, 20, "telepathy_daydream").set(TelepathyScenes::one).shoot(2, 6, 12, 24, 40));
        s.add(node("h06-hive", field, 20, "telepathy_hive_link").set(p -> friend(p, 0, 4)).shoot(4, 10, 14, 20, 30));
        s.add(node("h07-seize", near, 20, "telepathy_own_worst_enemy").set(TelepathyScenes::near).shoot(1, 3, 5, 7, 12, 20));
        s.add(node("h08-saw-it", near, 20, "telepathy_saw_it_coming").set(TelepathyScenes::near).at(10, p -> { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack(actor(0)), 6); }).shoot(4, 11, 14, 20));
        s.add(node("h09-puppeteer", high, 20, "telepathy_puppeteer").set(TelepathyScenes::crowd).shoot(4, 12, 24, 40, 60, 90, 122, 126, 134));
        s.add(node("h10-puppeteer-first", FIRST, 20, "telepathy_puppeteer").hud().set(TelepathyScenes::crowd).shoot(4, 12, 24, 40, 60, 90, 122));
        // Ultimates.
        s.add(new Scene("i01-mindbreak", field).with(20).set(TelepathyScenes::one).at(0, p -> ultimate(p, "psychic_storm")).shoot(4, 12, 24, 40, 56, 64, 76, 82, 86, 94, 110));
        s.add(new Scene("i02-not-here", field).with(20).set(TelepathyScenes::crowd).at(0, p -> ultimate(p, "blind_spot")).shoot(6, 20, 40, 60, 90));
        s.add(new Scene("i03-one-mind", field).with(20).set(p -> { one(p); friend(p, 1.5, 3); friend(p, -1.5, 3); }).at(0, p -> ultimate(p, "hive_mind")).shoot(6, 14, 22, 30, 50, 80));
        // Fighting.
        s.add(strikes("j01-style", NOON)); s.add(strikes("j02-style-night", NIGHT));
        s.add(strikes("j03-loaded", NOON).at(-6, carrying(ThoughtKind.GET_THEM)));
        Scene first = new Scene("j04-style-first", FIRST).hud().with(20).set(TelepathyScenes::near);
        for (int n = 0; n < 3; n++) first.at(n * 10, NewPowersPreview::strike);
        s.add(first.shoot(1, 3, 6, 11, 13, 16, 21, 23, 26));
        int d = 5;
        for (FightingStyles.Dodge way : FightingStyles.Dodge.values()) s.add(new Scene("j0" + d++ + "-lean-" + way.name().toLowerCase(java.util.Locale.ROOT), near).with(20).set(TelepathyScenes::near).at(0, step(way)).shoot(1, 3, 6, 10));
        // With a friend.
        s.add(new Scene("k01-offer", field).with(20).set(p -> { one(p); Mates.join(p, ModAbilities.SUPERSPEED_ID, p.position().add(.8, 0, 9), 180, true); look(p, .8, 1.5, 9); }).at(-6, carrying(ThoughtKind.HUNGRY)).at(0, p -> pressed(p, "k01", give, Press.TAP)).at(1, p -> TelepathyPreviewLink.release(p, give)).shoot(2, 8, 16, 30));
        for (boolean night : BOTH) s.add(new Scene("l01-awakens" + dark(night), Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(when(night)).at(0, NewPowersPreview::awakens).shoot(4, 16, 30, 44, 58, 61, 64, 70, 80));
        return s;
    }
}
