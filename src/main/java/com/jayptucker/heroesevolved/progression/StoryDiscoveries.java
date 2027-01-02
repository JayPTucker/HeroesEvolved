package com.jayptucker.heroesevolved.progression;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The notes, logs and letters hidden in the world's structures. The first time a player picks one up
 * (or reads it on a lectern) it is a discovery: a skill point, up to {@link PowerJourney#MAX_STORY_POINTS},
 * and some Mastery. A note is known by its title and its author, so a book signed by the player
 * themself never counts.
 */
public final class StoryDiscoveries {
    public static final int MASTERY = 40;

    /**
     * Where a note comes from: the Bureau of Meridian Survey's papers are in the new world, and enter the Journal's total once
     * its player has crossed; what somebody hands over (GIVEN) enters it when it is theirs.
     */
    public enum Place { MERIDIAN, GIVEN }

    public record Note(String title, String author, Place place) {}

    /** What the Bureau of Meridian Survey wrote and hid (tools/generate-outpost-papers.py): the relay stations' papers, then Noonday's. */
    public static final List<Note> MERIDIAN_PAPERS = List.of(
            new Note("Relay Log: Nothing to Report", "Operator 14", Place.MERIDIAN),
            new Note("Relay Log: The Noon Trace", "Operator 14", Place.MERIDIAN),
            new Note("Standing Order 9", "The Director", Place.MERIDIAN),
            new Note("Folded Small, Under the Rug", "Operator 14", Place.MERIDIAN),
            new Note("The Recovery Book", "Recovery Party 2", Place.MERIDIAN),
            new Note("Night Watch", "Sgt. Ames", Place.MERIDIAN),
            new Note(com.jayptucker.heroesevolved.flare.FlareWatch.READINGS, "Bureau of Meridian Survey", Place.MERIDIAN),
            new Note("Not To Be Sent", "The Director", Place.MERIDIAN),
            new Note("From the Mirror Deck", "L. Quill, glazier", Place.MERIDIAN));

    /** Every story note the mod places, in the order the story reads best (the journal's order). */
    public static final List<Note> ORDER = notes(
            MERIDIAN_PAPERS,
            new Note(com.jayptucker.heroesevolved.reborn.Notebook.TITLE, com.jayptucker.heroesevolved.reborn.Notebook.AUTHOR, Place.GIVEN)
    );

    /** Notes and lists of notes, in order, as one list. */
    private static List<Note> notes(Object... parts) {
        List<Note> all = new java.util.ArrayList<>();
        for (Object part : parts) {
            if (part instanceof Note note) all.add(note);
            else for (Object note : (List<?>) part) all.add((Note) note);
        }
        return List.copyOf(all);
    }
    /** Title to author, for every story note the mod places. */
    public static final Map<String, String> NOTES = ORDER.stream()
            .collect(Collectors.toUnmodifiableMap(Note::title, Note::author));
    private static final int SCAN_INTERVAL = 40;

    private StoryDiscoveries() {}

    /** The titles of the notes this player has found, in story order. */
    public static List<String> recovered(ServerPlayer player) {
        Set<String> found = player.getData(ModDataAttachments.POWER_JOURNEY).discoveries();
        return ORDER.stream().map(Note::title).filter(found::contains).toList();
    }

    public static boolean has(ServerPlayer player, String title) {
        return player.getData(ModDataAttachments.POWER_JOURNEY).discoveries().contains(title);
    }

    /** How many there are for {@code player} to find. */
    public static int journalTotal(ServerPlayer player) {
        boolean crossed = com.jayptucker.heroesevolved.newworld.NewWorld.crossed(player);
        return (int) ORDER.stream().filter(note -> note.place() == Place.MERIDIAN && crossed || has(player, note.title())).count();
    }

    /** Every couple of seconds, checks the player's inventory for notes they have not found yet. */
    public static void tick(ServerPlayer player) {
        if ((player.tickCount + player.getId()) % SCAN_INTERVAL != 0) return;
        for (ItemStack stack : player.getInventory().items) { found(player, stack); watch(player, stack); }
    }

    /** Miriam Vale's unfinished journal, of which there are many copies: not a note of the Journal's, but Tomas is in it ({@code reborn/Ship}). */
    private static final String WATCH = "A Watch at Dusk", WATCH_READ = "read:a_watch_at_dusk";
    private static void watch(ServerPlayer player, ItemStack stack) {
        if (stack.is(net.minecraft.world.item.Items.WRITABLE_BOOK) && WATCH.equals(stack.getHoverName().getString())) com.jayptucker.heroesevolved.data.LifelongFlags.set(player, WATCH_READ);
    }
    /** Whether {@code player} has ever carried it; whoever put it in their ender chest before this was asked still has it. */
    public static boolean readWatch(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) watch(player, stack);
        for (int i = 0; i < player.getEnderChestInventory().getContainerSize(); i++) watch(player, player.getEnderChestInventory().getItem(i));
        return com.jayptucker.heroesevolved.data.LifelongFlags.has(player, WATCH_READ);
    }

    /** Records {@code stack} as a discovery if it is a story note the player has not found. Returns true if new. */
    public static boolean found(ServerPlayer player, ItemStack stack) {
        String title = title(player, stack);
        if (title == null) return false;
        // The readings from Noonday start the new world's countdown, or show it to whoever finds them next.
        if (title.equals(com.jayptucker.heroesevolved.flare.FlareWatch.READINGS)) com.jayptucker.heroesevolved.flare.FlareWatch.found(player);
        PowerJourney journey = player.getData(ModDataAttachments.POWER_JOURNEY);
        if (journey.discoveries().contains(title)) return false;
        boolean point = journey.storyPoints() < PowerJourney.MAX_STORY_POINTS;
        player.setData(ModDataAttachments.POWER_JOURNEY, journey.discover(title));

        int found = recovered(player).size();
        player.displayClientMessage(Component.literal("Story found: " + title + " (" + found + "/" + journalTotal(player) + ")")
                .withStyle(ChatFormatting.LIGHT_PURPLE), false);
        if (point) player.displayClientMessage(Component.literal(" + 1 skill point for your power")
                .withStyle(ChatFormatting.AQUA), false);
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 0.8F);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.2F);
        boolean awakened = PlayerAbilityService.getData(player).assignedPower()
                .map(entry -> entry.getValue().isUnlocked()).orElse(false);
        if (awakened) MasteryService.grantMastery(player, MASTERY);
        SkillTreeService.sync(player);
        return true;
    }

    private static String title(ServerPlayer player, ItemStack stack) {
        WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (content == null) return null;
        String title = content.title().raw();
        String author = NOTES.get(title);
        return author != null && author.equals(content.author())
                && !content.author().equals(player.getGameProfile().getName()) ? title : null;
    }
}
