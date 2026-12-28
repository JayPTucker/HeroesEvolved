package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.setpiece.TriesMarks;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.SpentMotion;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Act;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Blade;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Like;
import com.jayptucker.heroesevolved.endgame.TriesGeometry.Try;
import com.jayptucker.heroesevolved.endgame.TriesMotion;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry.Part;
import com.jayptucker.heroesevolved.endgame.UndoneMotion;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.endgame.TriesGeometry.*;

/**
 * Every other time they tried, on this client ({@code endgame/TriesGeometry} has who, when and where): a part of the ending that
 * nearly happened ({@link UndoneFilm}, which asks here first). Everyone in it is the player who can stop time, in what was left of
 * them that time: bodies only this client has ({@link Another}), there for no longer than the film has them there, posed by its
 * clock and from nothing that went before. The lens is {@link TriesLens}; the marks, the light they come and go by and the
 * dial are {@code setpiece/TriesArt}; how each of them is burnt is {@code aged/SearedArmor} and {@code aged/ScorchedSkin}; and those who
 * aren't there at all are drawn by {@link TriesMirages}.
 */
public final class TriesFilm {
    private TriesFilm() {}

    /** One of them. */
    public static final class Another extends UndoneFilm.Themself {
        final Try of;
        final FilmBodies.Body turned;

        Another(ClientLevel level, AbstractClientPlayer whose, Try of, Vec3 at, float yaw) {
            super(level, whose, -7_420_000 - of.id(), LOOKS_LIKE.get(of.like()).blade() == Blade.BROKEN ? snapped() : UndoneFilm.blade());
            this.of = of;
            turned = new FilmBodies.Body(at, yaw);
            wears(LOOKS_LIKE.get(of.like()));
        }

        // (Nobody who isn't there has a shadow; what there is of them to see is drawn over the fire: TriesMirages.)
        @Override public boolean isInvisible() { return of != null && of.mirage() && !TriesMirages.drawing || super.isInvisible(); }

        /** Hiro's sword, broken off a third of the way up (tools/generate-hiro-sword.py): only the picture of it, on what is only a picture of them. */
        private static ItemStack snapped() {
            ItemStack stack = new ItemStack(ModItems.HIRO_SWORD_SHARDS.get());
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
            return stack;
        }

        /** What they have on, in place of what the player has. */
        private void wears(Like like) {
            Item[] worn = switch (like.worn()) {
                case OWN -> null;
                case BAREHEADED -> { setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); yield null; }
                case NOTHING -> new Item[4];
                case IRON -> new Item[]{null, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS};
                case CHAIN -> new Item[]{null, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.LEATHER_BOOTS};
                case GOLD -> new Item[]{Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS};
                case DIAMOND -> new Item[]{Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
                case NETHERITE -> new Item[]{null, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
                case LEATHER -> new Item[]{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, null, Items.LEATHER_BOOTS};
                case ODDS -> new Item[]{Items.IRON_HELMET, Items.GOLDEN_CHESTPLATE, Items.DIAMOND_LEGGINGS, null};
                case RADIATION -> new Item[]{SuitItems.RADIATION_HOOD.get(), SuitItems.RADIATION_COAT.get(), SuitItems.RADIATION_TROUSERS.get(), SuitItems.RADIATION_BOOTS.get()};
            };
            if (worn == null) return;
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) setItemSlot(slots[i], worn[i] == null ? ItemStack.EMPTY : new ItemStack(worn[i]));
        }
    }

    /** Those who are here now, by which of them they are; and the ground each place in it has under it (NaN, none). */
    private static final Map<Integer, Another> HERE = new HashMap<>();
    private static final Map<Integer, Double> GROUND = new HashMap<>();

    // ------------------------------------------------------------------ where it is

    /** Where all of it is: where they came down; the way away from the fire; and the side it is filmed from. */
    public record Place(Vec3 at, Vec3 away, Vec3 side) {}

    public static @Nullable Place place(LastCutPayload cut) {
        Part w = cut.undone().witness();
        if (w == null) return null;
        Vec3 away = LastCutGeometry.facing(cut.ground(), w.rest(), cut.facing()), side = away.cross(new Vec3(0, 1, 0)).normalize();
        return new Place(UndoneFilm.at(cut, w, UndoneGeometry.STOP), away, side.dot(LastCutFilm.lensSide(cut)) < 0 ? side.reverse() : side);
    }

    /** Where the {@code t}th of them stands, or null with no ground there. */
    public static @Nullable Vec3 stands(Place place, Try t, float u) {
        if (t.act() == Act.TALLIES) return tallies(place);
        Vec3 at = t.at(place.at, place.away, place.side, u);
        if (t.along() == 0 && t.back() == 0) return at;
        // (The ones who walk go over whatever is under them.)
        Double top = t.act() == Act.PACES || t.act() == Act.THINKS ? ground(place, at) : GROUND.computeIfAbsent(t.id(), id -> { Double y = ground(place, at); return y == null ? Double.NaN : y; });
        return top == null || top.isNaN() ? null : new Vec3(at.x, top, at.z);
    }
    private static @Nullable Double ground(Place place, Vec3 at) {
        // (With no game, tools/cut-stills.py: a plain floor.)
        Minecraft mc = Minecraft.getInstance();
        return mc == null ? (Double) place.at.y : mc.level == null ? null : LastCut.top(mc.level, at, place.at.y + 2.2, place.at.y - 3);
    }

    // ------------------------------------------------------------------ at the marks

    /** How far back from the mark they kneel; how far before them their hands are, and how high; and how high the point is before it goes in. */
    private static final double KNEELS_BACK = 1.32, HANDS_OUT = .6, HANDS_UP = .86, LIFTED = .17;

    private static @Nullable Vec3 tallies(Place place) {
        Vec3[] ends = TriesMarks.counted(place);
        if (ends == null) return null;
        Vec3 at = ends[0].lerp(ends[1], .5).subtract(place.away.scale(KNEELS_BACK));
        Double top = ground(place, at);
        return top == null ? null : new Vec3(at.x, top, at.z);
    }

    /** The sword as whoever is at the mark has it: the middle of its grip, and the way to the point. */
    public record Held(Vec3 grip, Vec3 along) {}

    /**
     * Where that is at {@code u}: the point down onto the ground, dragged across the four and left in the end of it; the hands over it, going with it by
     * half as much; and then all their weight on them, lower the further gone they are, until somebody speaks.
     */
    public static @Nullable Held held(Place place, float u) {
        Vec3[] ends = TriesMarks.counted(place);
        Vec3 at = tallies(place);
        if (ends == null || at == null) return null;
        float age = u - TALLY, down = LastCutFilm.ease(age / (SCORES - TALLY)), sleeps = LastCutFilm.ease((age - TriesMotion.DROPS_OFF) / (TriesMotion.OUT_COLD - TriesMotion.DROPS_OFF)) * (1 - Mth.clamp((age - TriesMotion.WAKES) / 3, 0, 1)), sags = LastCutFilm.ease((age - TriesMotion.OVER_WITH) / 14);
        Vec3 mid = ends[0].lerp(ends[1], .5), point = ends[0].lerp(ends[1], scored(u)).add(0, LIFTED * (1 - down) - .03 * down, 0);
        float drags = u > SCORES && u < SCORED ? 1 : 0;
        Vec3 hands = at.add(place.away.scale(HANDS_OUT)).add(0, mid.y - at.y + HANDS_UP - .03 * sags - .09 * sleeps + .008 * drags * Mth.sin(u * 2.7F), 0)
                .add(place.side.scale(.45 * point.subtract(mid).dot(place.side) * (1 - .6 * sags) + .05 * sleeps));
        Vec3 along = point.subtract(hands).normalize();
        return new Held(point.subtract(along.scale(LastCutGeometry.BLADE)), along);
    }

    /** Whether the sword of {@code e} is drawn where it is held (setpiece/TriesArt), instead of in their hand; and where their fists belong on it, as {@link LastCutClient#fists}. */
    static boolean scratches(Entity e) { Another a = of(e.getId()); return a != null && a.of.act() == Act.TALLIES; }
    static Vec3 @Nullable [] fists(LastCutPayload cut, float u) {
        Place place = place(cut);
        Held held = place == null ? null : held(place, u);
        return held == null ? null : fists(held);
    }
    public static Vec3[] fists(Held held) { Vec3 lead = held.grip.add(held.along.scale(.045)); return new Vec3[]{lead, held.grip.subtract(held.along.scale(.165)), lead.add(held.along)}; }

    // ------------------------------------------------------------------ one tick of it

    /** Whether it is on, or about to be: from when they go back for the first time until they go for the last. */
    static boolean on(float u) { return u >= FIRST && u < UndoneGeometry.LEAVES; }

    /** Everyone who is here at {@code u}, where they are and as they are turned (from {@link UndoneFilm#tick}). */
    static void tick(LastCutPayload cut, float u) {
        if (!on(u + 2)) { gone(); return; }
        Minecraft mc = Minecraft.getInstance();
        Place place = place(cut);
        if (place == null || mc.level == null || !(LastCutClient.stabber() instanceof AbstractClientPlayer whose)) return;
        for (Iterator<Another> it = HERE.values().iterator(); it.hasNext(); ) {
            Another a = it.next();
            if (a.of.in() <= u + 2 && a.of.out() > u) continue;
            mc.level.removeEntity(a.getId(), Entity.RemovalReason.DISCARDED);
            it.remove();
        }
        for (Try t : ALL_OF_THEM) {
            if (t.in() > u + 2 || t.out() <= u) continue;
            Vec3 was = stands(place, t, u), at = stands(place, t, u + 1);
            if (was == null || at == null) continue;
            float yaw = LastCutGeometry.yaw(t.way(place.away, place.side, u + 1));
            Another a = HERE.get(t.id());
            if (a == null) {
                HERE.put(t.id(), a = new Another(mc.level, whose, t, at, yaw));
                mc.level.addEntity(a);
            }
            FilmBodies.put(a, was, at);
            a.setDeltaMovement(Vec3.ZERO);
            a.walkAnimation.setSpeed(t.act() == Act.PACES ? .55F : t.act() == Act.THINKS && wandering(u) ? .5F : 0);
            float[] looks = looks(t, u);
            FilmBodies.turn(a, a.turned, yaw, yaw + looks[0], looks[1], .5F);
        }
    }

    /** How far their head is turned from the way they face, and how far down they look, in degrees. */
    public static float[] looks(Try t, float u) {
        float age = u + t.id() * 13;
        return switch (t.act()) {
            // Told, they shake their head at it.
            case HEARS -> new float[]{24 * Mth.sin(age * .55F) * (float) Math.max(0, Math.sin(age * .11)), t.faces() < 45 && t.faces() > -45 ? -10 : 0};
            case HOLDS, RAGES, COMES -> new float[]{0, -14};
            // ("... no that didn't work": not so much as a look up from it.)
            case MARKS -> new float[]{t.in() == IDEA ? 9 * Mth.sin((u - ANSWERS) * .42F) * Mth.clamp((u - ANSWERS) / 3, 0, 1) * Mth.clamp((ANSWERS + 26 - u) / 6, 0, 1) : 0, 26};
            // There was somebody there. (Looked for, on one side and on the other.)
            case THINKS -> new float[]{t.mirage() ? 0 : 34 * LastCutFilm.ease((u - CLEARS - 5) / 9) - 62 * LastCutFilm.ease((u - CLEARS - 15) / 11), 0};
            // The rest keep their eyes on what is before them.
            default -> new float[2];
        };
    }

    static void clear() { gone(); GROUND.clear(); }
    private static void gone() {
        for (Another a : HERE.values()) if (a.level() instanceof ClientLevel level) level.removeEntity(a.getId(), Entity.RemovalReason.DISCARDED);
        HERE.clear();
    }

    // ------------------------------------------------------------------ what it sounds like

    /** How long before the sigh is let go its sound begins: with the breath in (tools/generate-sigh-audio.py). */
    private static final float BREATH = 14;

    /** What of it falls after {@code from} and by {@code u}: only short sounds, for the music to go over ({@code endgame/EndingScore}). */
    static void sounds(float from, float u, Vec3 there) {
        // Back, and back again: the teleport's own sound, higher and quieter the less time there is between them.
        if (UndoneFilm.now(from, u, FIRST - UndoneFilm.BLINKS)) UndoneFilm.play(there, ModSounds.TIME_BLINK.get(), 1.5F, 1);
        List<Try> again = again();
        for (int i = 0; i < again.size(); i++) {
            Try t = again.get(i);
            float pitch = Math.min(2, 1.05F + .1F * i), loud = Math.max(.3F, 1 - .09F * i);
            if (i < 5 || i % 2 == 0) if (UndoneFilm.now(from, u, t.out() - UndoneFilm.BLINKS / pitch)) UndoneFilm.play(there, ModSounds.TIME_BLINK.get(), loud, pitch);
            if (i < 6 && UndoneFilm.now(from, u, t.in() + TriesMotion.DOWN)) { UndoneFilm.play(there, SoundEvents.PLAYER_SMALL_FALL, .8F * loud, .8F); UndoneFilm.play(there, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .5F * loud, .7F); }
            // One more of them, in the ground.
            if (i > 0 && i < 8 && UndoneFilm.now(from, u, (t.in() + t.out()) / 2)) UndoneFilm.play(there, SoundEvents.AXE_SCRAPE, .3F, 1.5F + .05F * i);
        }
        // One more mark, heard as near as it is seen: the point down, and dragged, and dragged again. (The scrape alone is lost under the music:
        // the stone being cut and the steel being ground are what is heard over it.)
        if (UndoneFilm.now(from, u, SCORES)) {
            UndoneFilm.play(there, SoundEvents.TRIDENT_HIT_GROUND, .6F, 1.5F);
            UndoneFilm.play(there, SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1, .7F);
            UndoneFilm.play(there, SoundEvents.AXE_SCRAPE, 1, .62F);
            UndoneFilm.play(there, SoundEvents.GRINDSTONE_USE, .9F, 1.4F);
        }
        if (UndoneFilm.now(from, u, SCORES + 7)) {
            UndoneFilm.play(there, SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1, .58F);
            UndoneFilm.play(there, SoundEvents.AXE_SCRAPE, 1, .54F);
            UndoneFilm.play(there, SoundEvents.GRINDSTONE_USE, .8F, 1.25F);
        }
        if (UndoneFilm.now(from, u, SCORED + 3)) UndoneFilm.play(there, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .4F, .55F);
        if (UndoneFilm.now(from, u, ASKS + 1)) { UndoneFilm.play(there, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .7F, .9F); UndoneFilm.play(there, SoundEvents.AXE_SCRAPE, .35F, 1.1F); }
        // Whoever has been at it the longest doesn't stop for a question.
        for (int i = 0; i < 9; i++) if (UndoneFilm.now(from, u, IDEA + 5 + i * 2 * TriesMotion.STROKE)) UndoneFilm.play(there, SoundEvents.AXE_SCRAPE, u < STALE ? .16F : .3F, 1.15F + .04F * (i % 3));
        // Their own heart, quicker and quicker, and everyone they have been here coming up round them; the heel of a hand; both; and nothing.
        for (float at = THINK + 6, gap = 17; at < HITS_AGAIN + 4; at += gap, gap = Math.max(7, gap - 1.7F)) if (UndoneFilm.now(from, u, at)) UndoneFilm.play(there, SoundEvents.WARDEN_HEARTBEAT, .5F + .9F * (at - THINK) / (CLEARS - THINK), .9F + .25F * (at - THINK) / (CLEARS - THINK));
        for (int i = 0; i < 4; i++) if (UndoneFilm.now(from, u, THINK + 5 + 11 * i)) UndoneFilm.play(there, SoundEvents.ILLUSIONER_MIRROR_MOVE, .14F + .05F * i, .5F + .07F * i);
        if (UndoneFilm.now(from, u, HITS + 2)) { UndoneFilm.play(there, SoundEvents.PLAYER_ATTACK_WEAK, 1, .55F); UndoneFilm.play(there, SoundEvents.PLAYER_ATTACK_NODAMAGE, .7F, .6F); }
        if (UndoneFilm.now(from, u, HITS_AGAIN + 2)) { UndoneFilm.play(there, SoundEvents.PLAYER_ATTACK_STRONG, 1, .5F); UndoneFilm.play(there, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .8F, .5F); }
        // (Cut off, in the middle of it. The music goes with them: endgame/EndingScore.)
        if (UndoneFilm.now(from, u, CLEARS)) for (var all : List.of(SoundEvents.WARDEN_HEARTBEAT, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundEvents.PLAYER_ATTACK_STRONG, SoundEvents.PLAYER_ATTACK_KNOCKBACK)) UndoneFilm.stop(all);
        // Down; a hand; and none.
        if (UndoneFilm.now(from, u, BREAKS + TriesMotion.KNEE)) { UndoneFilm.play(there, SoundEvents.PLAYER_BIG_FALL, 1, .7F); UndoneFilm.play(there, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .9F, .6F); }
        if (UndoneFilm.now(from, u, BREAKS + TriesMotion.FIST)) UndoneFilm.play(there, SoundEvents.PLAYER_SMALL_FALL, 1, .7F);
        if (UndoneFilm.now(from, u, OFFERS)) UndoneFilm.play(there, SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, .7F);
        if (UndoneFilm.now(from, u, NOTHING_THERE)) UndoneFilm.play(there, SoundEvents.AMETHYST_BLOCK_CHIME, 1.1F, .6F);
        if (UndoneFilm.now(from, u, NOTHING_THERE + 3)) UndoneFilm.play(there, SoundEvents.ARMOR_EQUIP_LEATHER.value(), .8F, .7F);
        // All of them going: many, and far off, and none of them loud.
        for (int i = 0; i < 7; i++) if (UndoneFilm.now(from, u, THINS + 4 + (ALONE - THINS - 6) * Mth.sqrt(i / 6F))) UndoneFilm.play(there, ModSounds.TIME_BLINK.get(), .22F, 1.5F + .08F * (i % 4));
        if (UndoneFilm.now(from, u, LOOKS - 2)) UndoneFilm.play(there, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .35F, .6F);
        if (UndoneFilm.now(from, u, SIGHS - BREATH)) UndoneFilm.play(there, ModSounds.SIGH.get(), 1, 1);
    }

    // ------------------------------------------------------------------ what they are doing

    static @Nullable Another of(int entity) { return HERE.isEmpty() || entity > -7_420_000 ? null : HERE.get(-7_420_000 - entity); }

    static UndoneFilm.Cue cue(Another a, float u) { return cue(a.of, u); }
    public static UndoneFilm.Cue cue(Try t, float u) {
        // Every one of them at the same head, at the same time.
        if (t.mirage() && t.out() == CLEARS && u >= HITS_AGAIN - 5) return new UndoneFilm.Cue(ArmPose.END_THINKS, u - THINK, 43);
        float left = t.out() - u, cut = t.cut();
        if (t.goes() && left < cut) return new UndoneFilm.Cue(ArmPose.END_GOES, TriesMotion.GO * (1 - Math.max(0, left) / cut), 41);
        // (Everyone but the one who has only just come has been at it for a while.)
        float age = t.act() == Act.COMES ? (u - t.in()) * Math.max(1, (TriesMotion.UP + 2) / (t.out() - t.in() - cut)) : u + t.id() * 13;
        ArmPose pose = switch (t.act()) {
            case COMES -> ArmPose.END_COMES;
            case KNEELS -> ArmPose.END_SPENT;
            case SITS -> ArmPose.END_SITS;
            case HOLDS -> ArmPose.END_STAYS;
            case RAGES -> ArmPose.END_RAGES;
            case MARKS -> ArmPose.END_MARKS;
            case TELLS -> ArmPose.END_TELLS;
            case HEARS -> ArmPose.END_HEARS;
            case PACES -> null;
            case TALLIES -> ArmPose.END_TALLY;
            case HOPES -> ArmPose.END_HOPES;
            case THINKS -> ArmPose.END_THINKS;
            case BREAKS -> ArmPose.END_BREAKS;
            case OFFERS -> ArmPose.END_OFFERS;
        };
        // (What only one of them does is on the film's own beats.)
        switch (t.act()) {
            case TALLIES -> age = u - TALLY;
            case HOPES -> age = u - IDEA;
            case THINKS -> age = u - THINK;
            case BREAKS -> age = u - BREAKS;
            default -> { }
        }
        // (The two the lens is on begin with it, and what one of them says is what the other hears.)
        if ((t.in() == TALK || t.in() == TALK_TWO) && (t.act() == Act.TELLS || t.act() == Act.HEARS) && t.back() == 0) age = u - t.in() + 4;
        // Both hands out at it, for as long as they are here; and down on the knee for good.
        if (t.act() == Act.HOLDS) age = UndoneMotion.LOWERS - 6 + Mth.positiveModulo(age, 6);
        if (t.act() == Act.KNEELS) age += SpentMotion.CALMER;
        return new UndoneFilm.Cue(pose, Math.max(0, age), 40);
    }

    /** What the one it really happened to is doing, once they are the last of them; null while others stand in their place. */
    static UndoneFilm.@Nullable Cue last(float u) {
        return u >= ALL && u < UndoneGeometry.LEAVES ? new UndoneFilm.Cue(ArmPose.END_LAST, u - ALL, 42) : null;
    }

    /** Whether {@code e} isn't there at {@code u}: before they come, once they have gone, and whoever it really is while the others are. */
    static boolean hidden(Entity e, float u, boolean witness) {
        if (witness) return u >= FIRST && u < ALL;
        Another a = of(e.getId());
        return a != null && !a.of.here(u);
    }

    /** How whoever {@code e} is ended up, if they are one of these. */
    public static @Nullable Like like(@Nullable Entity e) { Another a = e == null ? null : of(e.getId()); return a == null ? null : LOOKS_LIKE.get(a.of.like()); }
    /** Whether {@code e} has the dust and the blood of it on them already (UndoneFilm.filthy): the one the film keeps coming back to. */
    static boolean filthy(Entity e) { int which = which(e); return which == COUNTING || which == GONE_WHITE; }
    /** How much of the light of the fire comes back off the ground onto their faces, of 15, while the lens is close enough to read them. (With the whole fire behind them they were only black.) */
    private static final int BACK_OFF_THE_GROUND = 13;
    public static int firelit(Entity e, int light) {
        if (HERE.isEmpty() || !(e instanceof Another)) return light;
        float u = UndoneFilm.u(0);
        return u < TALLY || u >= ALL ? light : LightTexture.pack(Math.max(LightTexture.block(light), BACK_OFF_THE_GROUND), LightTexture.sky(light));
    }
    /** Everyone who is to be seen and isn't there. */
    static List<Another> mirages(float u) { return HERE.isEmpty() ? List.of() : HERE.values().stream().filter(a -> a.of.seen(u) > .02F).toList(); }
    /** Which of {@link com.jayptucker.heroesevolved.endgame.TriesGeometry#LOOKS_LIKE} that is, or -1. */
    static int which(Entity e) { Another a = of(e.getId()); return a == null ? -1 : a.of.like(); }
}
