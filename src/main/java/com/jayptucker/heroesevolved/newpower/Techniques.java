package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.List;
import java.util.Map;

/**
 * Hidden techniques: found by experimenting, never bought. The first time the conditions meet, the technique works and is
 * the player's for good, and a line says what they found. Saved beside the power's move counts ({@code PowerJourney.uses}
 * under {@code technique_<id>}), so it survives death and goes when the power is burned out of them.
 */
public final class Techniques {
    /** Every technique by power, for the console and the tree screen. */
    public static final Map<ResourceLocation, List<String>> ALL = Map.ofEntries(
            Map.entry(NewPowers.AURORA, List.of("ore_tear", "rail_rider", "magnet_boots", "golem_strings", "compass_needle", "bullet_bend", "minecart_cannon")),
            Map.entry(NewPowers.SUNBORN, List.of("glassmaker", "sun_cooking", "beacon_drinker", "mirror_shot", "signal_flare", "sundial", "burning_mirror")),
            Map.entry(NewPowers.WORLDWALKING, List.of("someone_stayed", "the_long_drop", "clockwatcher", "in_tune", "short_fall", "out_of_harms_way", "pearl_through")),
            Map.entry(NewPowers.REDSHIFT, List.of("full_circle", "skim", "beat_your_own_arrow", "passing_note", "hot_potato", "out_of_the_fire", "photo_finish")),
            Map.entry(NewPowers.HEAVYWEIGHT, List.of("toss_the_caber", "human_tower", "moving_day", "sea_floor", "arm_wrestle", "high_striker", "chalk_cloud")),
            Map.entry(NewPowers.SHADE, List.of("shadow_tag", "dead_fuse", "black_on_black", "puppet_show", "cats_eyes", "eyes_shut", "new_moon")),
            Map.entry(NewPowers.OVERGROWTH, List.of("talk_to_them", "busy_bees", "born_of_fire", "scarecrow", "mistletoe", "reed", "cactus")),
            Map.entry(NewPowers.ENTROPY, List.of("weathering", "gather_dust", "dud", "act_your_age", "old_bones", "seized_up", "rust_out")),
            Map.entry(NewPowers.DUPLICATION, List.of("high_five", "stand_tall", "both_ends", "sleep_on_it", "second_opinion", "keep_the_beat", "good_catch")),
            Map.entry(NewPowers.MIRAGE, List.of("beware_of_the_dog", "oasis", "in_the_picture", "eyes_up", "cock_crow", "two_liars", "make_yourself_at_home")),
            // The old powers made again on this kit (Remade).
            Map.entry(ModAbilities.PYROKINESIS_ID, List.of("lights_please", "open_door", "up_the_flue", "firebreak", "back_in_the_forge", "breathe_together", "chimney_sweep")),
            Map.entry(ModAbilities.CRYOKINESIS_ID, List.of("return_to_sender", "newtons_cradle", "encore", "snow_angel", "face_off", "skipping_stone", "cold_start")),
            Map.entry(ModAbilities.FLIGHT_ID, List.of("peregrine", "close_shave", "ride_the_blast", "air_mail", "rainmaker", "kingfisher", "dust_off")),
            Map.entry(ModAbilities.INVISIBILITY_ID, List.of("knock_knock", "mind_the_gap", "goldfish", "umbrella", "magnifying_glass", "snow_globe", "right_behind_you")),
            Map.entry(ModAbilities.MIMICRY_ID, List.of("copycat", "jinx", "monkey_see", "conga", "staring_contest", "town_crier", "yawn")),
            Map.entry(ModAbilities.TELEKINESIS_ID, List.of("chicken_wing", "shadow_puppets", "slingshot", "cats_cradle", "high_five", "good_dog", "tug_of_war")),
            Map.entry(ModAbilities.MATTER_ASSEMBLY_ID, List.of("newtons_cradle", "dominoes", "toaster", "lighthouse", "music_box", "scarecrow", "unicycle")),
            Map.entry(ModAbilities.TELEPATHY_ID, List.of("talking_to_yourself", "earworm", "counting_sheep", "train_of_thought", "your_idea", "blank_look", "do_i_know_you")),
            Map.entry(ModAbilities.SUPERSPEED_ID, List.of("out_of_road", "chasing_your_tail", "skimming_stones", "paper_round", "between_the_drops", "tablecloth", "carpet_shock")),
            Map.entry(ModAbilities.SONIC_RESONANCE_ID, List.of("wine_glass", "keeping_time", "answering_back", "dont_shout", "lullaby", "blind_mans_buff", "pin_drop")),
            Map.entry(ModAbilities.SHAPESHIFTING_ID, List.of("good_dog", "watched_pot", "free_range", "milk_round", "eight_left", "taste_of_your_own", "blank")),
            Map.entry(ModAbilities.REGENERATION_ID, List.of("gills", "thick_coat", "pincushion", "struck_twice", "arm_yourself", "iron_stomach", "geronimo")),
            Map.entry(ModAbilities.RADIATION_ID, List.of("hot_potato", "microwave", "bad_idea", "geyser", "slag", "strange_crop", "nightlight")),
            Map.entry(ModAbilities.PHASING_ID, List.of("cork", "batter_up", "strike", "time_capsule", "soft_landing", "stepping_stones", "sandwich")),
            Map.entry(ModAbilities.HYDROKINESIS_ID, List.of("something_in_the_water", "bottled", "under_the_door", "skipping_stone", "gone_fishing", "fire_brigade", "two_rivers_meet")),
            Map.entry(ModAbilities.ELECTROKINESIS_ID, List.of("kite_day", "carpet_shock", "bad_idea", "fulgurite", "party_line", "tightrope", "merry_go_round")),
            Map.entry(ModAbilities.VIBE_ID, List.of("house_band", "opera", "mind_the_gap", "faster_and_faster", "long_arm", "handshake", "sleepwalk")),
            Map.entry(ModAbilities.TIME_MANIPULATION_ID, List.of("twice_a_day", "cut_the_fuse", "turn_it_round", "rush_order", "loophole", "ten_paces", "late_again")));

    private Techniques() {}

    private static String key(String technique) { return "technique_" + technique; }

    public static boolean found(ServerPlayer p, ResourceLocation power, String technique) {
        return p.getData(ModDataAttachments.POWER_JOURNEY).uses(power.getPath(), key(technique)) > 0;
    }

    public static int count(ServerPlayer p, ResourceLocation power) {
        return (int) ALL.getOrDefault(power, List.of()).stream().filter(t -> found(p, power, t)).count();
    }

    /** The conditions met: it is theirs now. Returns true every time, so a caller can do {@code if (find(...)) act();}. */
    public static boolean find(ServerPlayer p, ResourceLocation power, String technique) {
        if (found(p, power, technique)) return true;
        p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).withUses(power.getPath(), key(technique), 1));
        String base = "technique.heroesevolved." + power.getPath() + "." + technique;
        p.sendSystemMessage(Component.translatable("technique.heroesevolved.found", Component.translatable(base)).withStyle(ChatFormatting.GOLD));
        p.sendSystemMessage(Component.translatable(base + ".desc").withStyle(ChatFormatting.GRAY));
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, .6F, 1.5F);
        return true;
    }

    /** An operator's hand: gives or takes back one technique. */
    public static void set(ServerPlayer p, ResourceLocation power, String technique, boolean known) {
        p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY).withUses(power.getPath(), key(technique), known ? 1 : 0));
    }
}
