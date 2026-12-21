package com.jayptucker.heroesevolved.story.claire;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.guidance.EvolutionBookItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.LecternMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * The butterfly effect on what Claire wrote (the user, December 19, 2026: "the books you hold or find written by her,
 * they will fade away"). Once Sylar has taken her out of the Last Day ({@link ClaireStory#stolen}), the years she lived
 * after it never happened, so nothing she wrote in them can last: any written book of hers (author "Claire": her log's
 * days, her Pod 14 note, her note to her father) that a player holds, or sees in a chest they open, fades over
 * {@link #FADE} ticks, its words going a few at a time, then crumbles to ash. The lines she wrote inside her copy of
 * Activating Evolution fade from its cover, and the book stays. Her refuge and the ruins stay, as echoes.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class ClaireEchoes {
    /** Her books are signed so (story/bunker/ClaireJournals.AUTHOR, BunkerLogs, the Bennet house's note). */
    public static final String AUTHOR = com.jayptucker.heroesevolved.story.bunker.ClaireJournals.AUTHOR;
    /** Ticks from the first sight of a book to ash, in {@link #STAGES} steps of words going. */
    public static final int FADE = 200, STAGES = 5;
    /** How often the players are looked over. */
    static final int EVERY = 5;
    /** The custom-data tag a fading book keeps: when it began, and how far it has gone. */
    static final String TAG = "heroesevolved_fading";

    private ClaireEchoes() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.overworld().getGameTime();
        if (now % EVERY != 0 || !ClaireStory.stolen(server)) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) look(p, now);
    }

    /**
     * Looks over what {@code p} holds and the chest they have open (not a lectern's book: it is read in place, and fades
     * once taken), fading what Claire wrote. Returns how many of her books crumbled this time. Called by the server tick
     * only once she is stolen; tests call it straight.
     */
    public static int look(ServerPlayer p, long now) {
        List<String> began = new ArrayList<>();
        int gone = 0;
        boolean inscription = false;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            int done = fade(stack, now, began);
            if (done > 0) { inv.setItem(i, ItemStack.EMPTY); gone++; }
            else if (done < 0) inscription = true;
        }
        if (p.containerMenu != p.inventoryMenu && !(p.containerMenu instanceof LecternMenu)) {
            for (Slot slot : p.containerMenu.slots) {
                Container c = slot.container;
                if (c == inv) continue;
                int done = fade(slot.getItem(), now, began);
                if (done > 0) { slot.set(ItemStack.EMPTY); gone++; }
                else if (done < 0) inscription = true;
            }
        }
        tell(p, began, gone, inscription);
        return gone;
    }

    /** Whether {@code stack} is something Claire wrote in the years she no longer lived. */
    public static boolean hers(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.WRITTEN_BOOK)) {
            WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
            return book != null && AUTHOR.equals(book.author());
        }
        return EvolutionBookItem.claires(stack);
    }

    /**
     * One step of {@code stack}'s fading: 1 if it has crumbled (take it away), -1 if her inscription just faded from a
     * guide (it stays), 0 otherwise. A book seen for the first time has its title added to {@code began}.
     */
    static int fade(ItemStack stack, long now, List<String> began) {
        if (!hers(stack)) return 0;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag fading = tag.getCompound(TAG);
        if (!fading.contains("start")) {
            fading.putLong("start", now);
            fading.putInt("stage", 0);
            WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
            began.add(book == null ? "" : book.title().raw());
            if (book != null) {
                stack.set(DataComponents.CUSTOM_NAME, Component.literal(book.title().raw()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                stack.set(DataComponents.LORE, new ItemLore(List.of(
                        Component.translatable("item.heroesevolved.claire_fading").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC))));
            }
        }
        long age = now - fading.getLong("start");
        if (age >= FADE) {
            if (stack.is(Items.WRITTEN_BOOK)) return 1;
            // Her copy of the guide: only her lines go.
            tag.remove(TAG);
            tag.remove(EvolutionBookItem.CLAIRE);
            if (tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
            else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            return -1;
        }
        int stage = (int) Math.min(STAGES - 1, age * STAGES / FADE);
        if (stage > fading.getInt("stage")) {
            fading.putInt("stage", stage);
            WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
            if (book != null) {
                List<Filterable<Component>> pages = new ArrayList<>();
                for (int i = 0; i < book.pages().size(); i++)
                    pages.add(Filterable.passThrough(Component.literal(erase(book.pages().get(i).raw().getString(), i, stage))));
                stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(book.title(), book.author(), book.generation(), pages, true));
            }
        }
        tag.put(TAG, fading);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return 0;
    }

    /**
     * {@code text} with a share of its words gone ({@code stage} of {@link #STAGES}): each word, by where it starts on
     * page {@code page}, goes at its own stage and stays gone, and keeps its width, so the page reads like ink lifting off.
     */
    public static String erase(String text, int page, int stage) {
        StringBuilder out = new StringBuilder(text);
        int i = 0, n = text.length();
        while (i < n) {
            if (Character.isWhitespace(text.charAt(i))) { i++; continue; }
            int end = i;
            while (end < n && !Character.isWhitespace(text.charAt(end))) end++;
            int h = (page * 7919 + i * 31 + 17) * 0x9E3779B1;
            if (Math.floorMod(h >>> 7, STAGES) < stage) for (int k = i; k < end; k++) out.setCharAt(k, ' ');
            i = end;
        }
        return out.toString();
    }

    /** One line for the books that began to fade, one for the ones that crumbled (with ash and a breath of sound). */
    private static void tell(ServerPlayer p, List<String> began, int gone, boolean inscription) {
        if (began.size() == 1 && !began.getFirst().isEmpty())
            p.sendSystemMessage(Component.translatable("echo.heroesevolved.claire.fading.one", began.getFirst()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        else if (began.stream().anyMatch(s -> !s.isEmpty()))
            p.sendSystemMessage(Component.translatable("echo.heroesevolved.claire.fading.many").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (gone > 0) {
            p.sendSystemMessage(Component.translatable(gone == 1 ? "echo.heroesevolved.claire.gone.one" : "echo.heroesevolved.claire.gone.many")
                    .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            ServerLevel level = p.serverLevel();
            level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1.1, p.getZ(), 30, 0.35, 0.4, 0.35, 0.02);
            level.sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 1.1, p.getZ(), 18, 0.3, 0.3, 0.3, 0.01);
            level.playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.55F);
            level.playSound(null, p.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.6F, 1.2F);
        }
        if (inscription)
            p.sendSystemMessage(Component.translatable("echo.heroesevolved.claire.inscription").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }
}
