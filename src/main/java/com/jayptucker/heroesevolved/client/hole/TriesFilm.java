package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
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
 * dial are {@code setpiece/TriesArt}; how each of them is burnt is {@code aged/SearedArmor} and {@code aged/ScorchedSkin}.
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
        Vec3 at = t.at(place.at, place.away, place.side, u);
        if (t.along() == 0 && t.back() == 0) return at;
        ClientLevel level = Minecraft.getInstance().level;
        // (The ones who walk go over whatever is under them.)
        Double top = t.act() == Act.PACES ? ground(level, place, at) : GROUND.computeIfAbsent(t.id(), id -> { Double y = ground(level, place, at); return y == null ? Double.NaN : y; });
        return top == null || top.isNaN() ? null : new Vec3(at.x, top, at.z);
    }
    private static @Nullable Double ground(@Nullable ClientLevel level, Place place, Vec3 at) {
        return level == null ? null : LastCut.top(level, at, place.at.y + 2.2, place.at.y - 3);
    }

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
            a.walkAnimation.setSpeed(t.act() == Act.PACES ? .55F : 0);
            // Told, they shake their head at it; the rest keep their eyes on what is before them.
            float age = u + t.id() * 13, no = t.act() == Act.HEARS ? 24 * Mth.sin(age * .55F) * (float) Math.max(0, Math.sin(age * .11)) : 0;
            float look = t.act() == Act.HOLDS || t.act() == Act.RAGES || t.act() == Act.COMES ? -14 : t.act() == Act.HEARS && t.faces() < 45 && t.faces() > -45 ? -10 : 0;
            FilmBodies.turn(a, a.turned, yaw, yaw + no, look, .5F);
        }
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
        // All of them going: many, and far off, and none of them loud.
        for (int i = 0; i < 7; i++) if (UndoneFilm.now(from, u, THINS + 4 + (ALONE - THINS - 6) * Mth.sqrt(i / 6F))) UndoneFilm.play(there, ModSounds.TIME_BLINK.get(), .22F, 1.5F + .08F * (i % 4));
        if (UndoneFilm.now(from, u, LOOKS - 2)) UndoneFilm.play(there, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .35F, .6F);
        if (UndoneFilm.now(from, u, SIGHS - BREATH)) UndoneFilm.play(there, ModSounds.SIGH.get(), 1, 1);
    }

    // ------------------------------------------------------------------ what they are doing

    static @Nullable Another of(int entity) { return HERE.isEmpty() || entity > -7_420_000 ? null : HERE.get(-7_420_000 - entity); }

    static UndoneFilm.Cue cue(Another a, float u) {
        Try t = a.of;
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
        };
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
    /** Which of {@link com.jayptucker.heroesevolved.endgame.TriesGeometry#LOOKS_LIKE} that is, or -1. */
    static int which(Entity e) { Another a = of(e.getId()); return a == null ? -1 : a.of.like(); }
}
