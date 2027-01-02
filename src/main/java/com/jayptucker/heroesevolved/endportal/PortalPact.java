package com.jayptucker.heroesevolved.endportal;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What the End portal asks of whoever would open it, and who did (docs/end-portal.md, "It takes four"; the user, December
 * 22, 2026: "by minimum in order to fight the ender dragon you need 4 people. So to enter volume 2, 4 people are needed, 1
 * of them being the space-time user at least"). Saved with the world. An admin can ask for fewer, or for no Space-Time, for
 * a test world or a group that can never be four.
 *
 * <p>How many is asked at the ring only ({@link EndPortalRitual}): once the portal is open, people come and go as they like. For
 * somebody with Space-Time it is asked again on the other side: the fight doesn't begin without one ({@code endgame/TimeNeeded}). Those
 * whose offerings opened it are written down, so that the black hole comes for one who wasn't there when it took the rest, online or not
 * ({@code endgame/hole/BlackHole}).</p>
 */
public final class PortalPact extends SavedData {
    private static final String ID = "heroesevolved_portal_pact";
    private static final String[] WORDS = {"no", "one", "two", "three", "four"};

    /** How many an admin asked for, or 0: as many as the tuning says. */
    private int asked;
    private boolean time = true;
    private final Map<UUID, String> openers = new LinkedHashMap<>();

    public static PortalPact get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(PortalPact::new, PortalPact::load), ID);
    }
    static PortalPact load(CompoundTag tag, HolderLookup.Provider access) {
        PortalPact pact = new PortalPact();
        pact.asked = Mth.clamp(tag.getInt("needed"), 0, PortalGeometry.SIDES);
        pact.time = !tag.getBoolean("without_time");
        for (Tag raw : tag.getList("openers", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) raw;
            if (one.hasUUID("id")) pact.openers.put(one.getUUID("id"), one.getString("name"));
        }
        return pact;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider access) {
        tag.putInt("needed", asked);
        tag.putBoolean("without_time", !time);
        ListTag list = new ListTag();
        openers.forEach((id, name) -> {
            CompoundTag one = new CompoundTag();
            one.putUUID("id", id);
            one.putString("name", name);
            list.add(one);
        });
        tag.put("openers", list);
        return tag;
    }

    // ------------------------------------------------------------------ what it asks

    /** How many offerings it takes, each from someone else and on a side of its own. */
    public int needed() { return asked == 0 ? PortalGeometry.OFFERINGS : asked; }
    /** Whether one of them has to come from somebody with Space-Time. */
    public boolean time() { return time; }
    public boolean met(int given, boolean bends) { return given >= needed() && (!time || bends); }
    public boolean changed() { return needed() != PortalGeometry.OFFERINGS || !time; }

    public void needed(int n) { asked = Mth.clamp(n, 1, PortalGeometry.SIDES); setDirty(); }
    public void time(boolean on) { time = on; setDirty(); }
    public void defaults() { asked = 0; time = true; setDirty(); }

    // ------------------------------------------------------------------ in words

    /** "four of you", for what the ring says. */
    public Component of() { return Component.translatable("portal.heroesevolved.of." + needed()); }
    static Component count(int n) { return Component.translatable("portal.heroesevolved.count." + Mth.clamp(n, 1, PortalGeometry.SIDES)); }
    /** What the panel says to bring, opened out (story/StoryLead). */
    public String lead() {
        int n = needed();
        return (n == 1 ? "then one strong gift, given whole from a filled eye"
                : "then " + WORDS[n] + " strong gifts, each from someone else on a side of the frame of their own, together or before it forgets the first")
                + (time ? n == 1 ? ", and it has to be the gift of somebody who bends time" : ". One of the " + WORDS[n] + " has to be somebody who bends time" : "");
    }

    // ------------------------------------------------------------------ who opened it

    void opened(Map<UUID, String> givers) { openers.putAll(givers); setDirty(); }
    /** An admin put the story past the opening, for {@code id}. */
    public void remember(UUID id, String name) { openers.put(id, name); setDirty(); }
    public boolean opened(UUID id) { return openers.containsKey(id); }
    public Collection<String> names() { return openers.values(); }
    /** Everyone who opened it, by name. */
    public Map<UUID, String> openers() { return java.util.Collections.unmodifiableMap(openers); }
    /** An admin let them out of the hole: it doesn't come for them again. */
    public void forget(UUID id) { if (openers.remove(id) != null) setDirty(); }

    // ------------------------------------------------------------------ the console

    public static String status(MinecraftServer server) {
        PortalPact pact = get(server);
        return "It takes " + WORDS[pact.needed()] + (pact.needed() == 1 ? " offering" : " offerings, each from a different player on a side of the frame of their own")
                + (pact.time ? ", one of them from somebody with Space-Time." : "; nobody needs Space-Time.")
                + (pact.openers.isEmpty() ? " Nobody has opened it yet." : " Opened by " + String.join(", ", pact.openers.values()) + ".")
                + " An open portal lets anyone through" + (pact.time ? ", but the fight in the End doesn't begin until somebody with Space-Time is there." : ", and the fight in the End begins without Space-Time too.");
    }
    public static String[] buttons(MinecraftServer server) {
        return new String[]{"Four players", "Three", "Two", "One", get(server).time ? "Without Space-Time" : "With Space-Time"};
    }
    public static String press(MinecraftServer server, int button) {
        PortalPact pact = get(server);
        if (button < PortalGeometry.SIDES) pact.needed(PortalGeometry.SIDES - button); else pact.time(!pact.time);
        return status(server);
    }
    public static String reset(MinecraftServer server) {
        get(server).defaults();
        return "Back to the defaults. " + status(server);
    }
}
