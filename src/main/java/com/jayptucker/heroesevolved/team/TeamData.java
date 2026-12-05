package com.jayptucker.heroesevolved.team;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Every team in the world: its members (by UUID, with the name each last played under), its leader, name and colour.
 * Saved with the world. Invitations are not: they live in {@link HeroTeams} and a restart clears them.
 */
public final class TeamData extends SavedData {
    static final String DATA_NAME = "heroesevolved_teams";

    /** One team. Members keep their join order; the first after the leader leads when the leader leaves. */
    public static final class Team {
        final String id;
        String name;
        int color;
        UUID leader;
        /** Team PvP: members may hurt each other (sparring). Off by default. */
        boolean friendlyFire;
        final LinkedHashMap<UUID, String> members = new LinkedHashMap<>();

        Team(String id, String name, int color, UUID leader) {
            this.id = id;
            this.name = name;
            this.color = color;
            this.leader = leader;
        }

        public String id() { return id; }
        public String name() { return name; }
        public int color() { return color; }
        public UUID leader() { return leader; }
        public boolean friendlyFire() { return friendlyFire; }
        /** Member → the name they last played under, in join order. */
        public Map<UUID, String> members() { return Collections.unmodifiableMap(members); }
        public boolean has(UUID member) { return members.containsKey(member); }
    }

    private final Map<String, Team> teams = new LinkedHashMap<>();
    private final Map<UUID, Team> byMember = new HashMap<>();

    public static TeamData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(TeamData::new, TeamData::load), DATA_NAME);
    }

    public Team of(UUID member) { return member == null ? null : byMember.get(member); }
    public Team byId(String id) { return teams.get(id); }
    public Collection<Team> all() { return Collections.unmodifiableCollection(teams.values()); }

    Team create(UUID leader, String leaderName) {
        String id;
        do id = UUID.randomUUID().toString().substring(0, 8); while (teams.containsKey(id));
        Team team = new Team(id, leaderName + "'s Team", freeColor(), leader);
        teams.put(id, team);
        add(team, leader, leaderName);
        return team;
    }

    void add(Team team, UUID member, String name) {
        Team old = byMember.get(member);
        if (old != null && old != team) remove(old, member);
        team.members.put(member, name);
        byMember.put(member, team);
        setDirty();
    }

    void remove(Team team, UUID member) {
        team.members.remove(member);
        if (byMember.get(member) == team) byMember.remove(member);
        if (member.equals(team.leader) && !team.members.isEmpty()) team.leader = team.members.keySet().iterator().next();
        setDirty();
    }

    void disband(Team team) {
        for (UUID member : team.members.keySet()) if (byMember.get(member) == team) byMember.remove(member);
        team.members.clear();
        teams.remove(team.id);
        setDirty();
    }

    void rename(Team team, String name) { team.name = name; setDirty(); }
    void recolor(Team team, int color) { team.color = color; setDirty(); }
    void lead(Team team, UUID leader) { team.leader = leader; setDirty(); }
    void friendlyFire(Team team, boolean on) { team.friendlyFire = on; setDirty(); }

    /** Updates the name a member plays under; true when it changed. */
    boolean rememberName(UUID member, String name) {
        Team team = byMember.get(member);
        if (team == null || name.equals(team.members.get(member))) return false;
        team.members.put(member, name);
        setDirty();
        return true;
    }

    /** The first colour no other team wears, or the least worn one. */
    private int freeColor() {
        int[] worn = new int[HeroTeams.COLORS.size()];
        for (Team team : teams.values()) if (team.color >= 0 && team.color < worn.length) worn[team.color]++;
        int best = 0;
        for (int i = 1; i < worn.length; i++) if (worn[i] < worn[best]) best = i;
        return best;
    }

    private static TeamData load(CompoundTag tag, HolderLookup.Provider registries) {
        TeamData data = new TeamData();
        for (Tag entry : tag.getList("teams", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) entry;
            if (!t.hasUUID("leader")) continue;
            Team team = new Team(t.getString("id"), t.getString("name"), t.getInt("color"), t.getUUID("leader"));
            team.friendlyFire = t.getBoolean("pvp");
            for (Tag m : t.getList("members", Tag.TAG_COMPOUND)) {
                CompoundTag member = (CompoundTag) m;
                if (!member.hasUUID("id") || data.byMember.containsKey(member.getUUID("id"))) continue;
                team.members.put(member.getUUID("id"), member.getString("name"));
                data.byMember.put(member.getUUID("id"), team);
            }
            if (team.id.isEmpty() || team.members.size() < 2 || data.teams.containsKey(team.id)) {
                for (UUID id : team.members.keySet()) data.byMember.remove(id);
                continue;
            }
            if (!team.members.containsKey(team.leader)) team.leader = team.members.keySet().iterator().next();
            data.teams.put(team.id, team);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Team team : teams.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("id", team.id);
            t.putString("name", team.name);
            t.putInt("color", team.color);
            t.putUUID("leader", team.leader);
            t.putBoolean("pvp", team.friendlyFire);
            ListTag members = new ListTag();
            team.members.forEach((id, name) -> {
                CompoundTag member = new CompoundTag();
                member.putUUID("id", id);
                member.putString("name", name);
                members.add(member);
            });
            t.put("members", members);
            list.add(t);
        }
        tag.put("teams", list);
        return tag;
    }
}
