package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.reborn.Prop;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.Barn;
import com.jayptucker.heroesevolved.town.FirstTown;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tomas, on the first night (docs/volume-two-chapter-one.md, "Tomas"): an Endborn in whom the person won. Just after dark he
 * is standing in the wheat outside the barn, or past the last lamp, or wherever most of them are, in a baker's coat, with both
 * hands up and nothing in them. He says what is coming and folds away before anybody can ask him anything. A little flour is
 * left where he stood. He never fights; struck, he is gone. He comes once more in Chapter Two, past the last lamp, to say why
 * the others don't ({@link #knows}).
 */
public final class Tomas {
    /** How near somebody has to come for him to speak, how far his words carry, and how long he waits before he says them to whoever is there (ticks). */
    static final double SPEAKS = 9, CARRIES = 20;
    static final int WAITS = 20 * 45, LEAVES = 20 * 100;
    /** How far outside the barn's door he stands. */
    private static final double WHEAT = 14;

    private static @Nullable EndbornEntity he;
    private static List<ServerPlayer> group = List.of();
    static int age;
    private static boolean spoken;
    /** He hasn't come to warn them of anything: it is the third quiet night. */
    private static boolean quiet;

    private Tomas() {}

    static @Nullable EndbornEntity he() { return he; }
    static boolean here() { return he != null; }
    /** Whether he stands there with something to say to {@code p}. */
    static boolean waitsFor(ServerPlayer p) { return he != null && group.contains(p); }

    /** What he is called before anybody finds out: he doesn't know it himself. */
    public static Component name() { return Component.translatable("night.heroesevolved.baker").withStyle(s -> s.withColor(0xD9C7A3)); }

    /** He comes to {@code who} on the third quiet night, and stays where it is dark. False if he is there already, or there is nowhere for him to stand. */
    public static boolean knows(ServerLevel world, List<ServerPlayer> who) {
        if (he != null || !begin(world, who)) return false;
        quiet = true;
        return true;
    }

    /** He comes to {@code who}. False if there is nowhere for him to stand. */
    static boolean begin(ServerLevel world, List<ServerPlayer> who) {
        ServerPlayer lead = who.getFirst();
        if (NightGround.deep(world, lead.blockPosition())) return false;
        Vec3 at = place(world, lead);
        EndbornEntity e = at == null ? null : NightHunt.one(world, at, Kind.TOMAS);
        if (e == null) return false;
        he = e;
        group = List.copyOf(who);
        age = 0;
        spoken = quiet = false;
        e.act(Act.HANDS);
        e.post(at, lead);
        e.setInvulnerable(false);
        world.addFreshEntity(e);
        world.playSound(null, at.x, at.y + 1, at.z, SoundEvents.PORTAL_TRIGGER, SoundSource.NEUTRAL, .3F, 1.5F);
        for (ServerPlayer p : who) Nights.tell(List.of(p), Component.translatable("night.heroesevolved.tomas." + (Nights.sheltered(world, p.blockPosition()) ? "lamp" : "here"), Nights.way(p, at)));
        return true;
    }

    /** In the wheat outside the barn's door if that is where they are; past the last lamp if they are in a town; else a little way off, in front of them. */
    private static @Nullable Vec3 place(ServerLevel world, ServerPlayer lead) {
        Barn.Spot barn = FirstTown.barn(world);
        if (barn != null && lead.position().distanceToSqr(Vec3.atBottomCenterOf(barn.door())) < 26 * 26) {
            Vec3 door = Vec3.atBottomCenterOf(barn.door()), out = Vec3.atLowerCornerOf(barn.facing().getNormal());
            for (int i = 0; i < 9; i++) {
                double a = Math.toRadians((i % 2 == 0 ? 1 : -1) * 9 * ((i + 1) / 2)), d = WHEAT - i % 3;
                Vec3 to = door.add(out.yRot((float) a).scale(d)), at = NightGround.at(world, to.x, to.z, door.y);
                if (at != null) return at;
            }
        }
        if (Nights.sheltered(world, lead.blockPosition())) return NightGround.edge(world, lead.position());
        List<Vec3> all = NightGround.side(world, lead.position(), 1, 11, 16, 130, at -> NightGround.clear(world, lead.getEyePosition(), at.add(0, 2.2, 0)));
        if (all.isEmpty()) all = NightGround.side(world, lead.position(), 1, 11, 20, 360, at -> true);
        return all.isEmpty() ? null : all.getFirst();
    }

    static void tick(ServerLevel world) {
        if (he == null) return;
        if (he.isRemoved() || !he.isAlive()) { gone(world); return; }
        age++;
        List<ServerPlayer> there = group.stream().filter(p -> p.isAlive() && !p.isRemoved() && p.level() == world).toList();
        if (there.isEmpty() || !Nights.dark(Nights.hour(world)) && age > 200) { leave(); return; }
        ServerPlayer near = there.stream().min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(he))).orElseThrow();
        he.post(he.postAt(), near);
        if (spoken) { if (Dialogue.with(he) == null && age % 5 == 0) leave(); return; }
        if (near.distanceToSqr(he) > SPEAKS * SPEAKS && age < WAITS) return;
        // Whoever is near hears him; if nobody has come out by now, he says it to all of them, through the door.
        List<ServerPlayer> round = there.stream().filter(p -> Dialogue.of(p) == null && !p.isSleeping() && (age >= WAITS || p.distanceToSqr(he) < CARRIES * CARRIES)).toList();
        if (round.isEmpty()) { if (age > LEAVES) leave(); return; }
        spoken = true;
        ServerPlayer lead = round.contains(near) ? near : round.getFirst();
        Dialogue.group(lead, round, he, name(), 78, quiet ? knows() : script(), null);
    }

    /** (Why they come tonight is in it: whoever skipped the First's scene, {@link Felt}, hears it here.) */
    static Dialogue.Script script() {
        return new Dialogue.Script()
                .say("Don't. Please. We're not with them tonight.")
                .say("They know you're here. They felt one of you wake, and they have all of your names. When it goes quiet, be inside, and shut the door. We can't step through what we can't see through.")
                .say("And the needles. Tell your people. Nobody who goes after the needles comes home.");
    }

    /** Why nobody has come for them in three nights. */
    static Dialogue.Script knows() { return new Dialogue.Script().say("We do not go near. There is somebody in there we know."); }

    /** He folds away, and leaves what he always leaves. */
    static void leave() {
        if (he == null) return;
        EndbornEntity e = he;
        if (!(e.level() instanceof ServerLevel world)) { forget(); return; }
        if (e.isAlive() && !e.isRemoved()) e.away();
        gone(world);
    }
    private static void gone(ServerLevel world) {
        if (he != null) flour(world, he.position());
        boolean warned = !quiet;
        forget();
        if (warned) Nights.warned(world);
    }
    /** A little flour on the ground at {@code at}. */
    public static void flour(ServerLevel world, Vec3 at) {
        for (int i = 0; i < 4; i++) {
            double a = i * 2.4, r = i * .16;
            Prop.lay(world, at.add(Math.cos(a) * r, .02 + i * .004, Math.sin(a) * r), new ItemStack(Items.SUGAR), .5F + .12F * (i % 2), i * 73);
        }
    }

    static void forget() { he = null; group = List.of(); quiet = false; }
}
