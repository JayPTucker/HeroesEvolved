package com.jayptucker.heroesevolved.network;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

/** Everything the admin menu displays, sent only to operators. */
public record AdminStatePayload(
        boolean openScreen,
        boolean eclipseActive,
        int maximumLevel,
        List<String> powers,
        List<PlayerEntry> players,
        World world,
        List<EventEntry> events,
        List<String> diagnostics,
        String feedback,
        List<String> commands,
        Story story,
        List<Holder> holders
) implements CustomPacketPayload {
    public AdminStatePayload(boolean openScreen, boolean eclipseActive, int maximumLevel, List<String> powers, List<PlayerEntry> players, World world,
                             List<EventEntry> events, List<String> diagnostics, String feedback, List<String> commands, Story story) {
        this(openScreen, eclipseActive, maximumLevel, powers, players, world, events, diagnostics, feedback, commands, story, List.of());
    }
    public AdminStatePayload(boolean openScreen, boolean eclipseActive, int maximumLevel, List<String> powers,
                             List<PlayerEntry> players, World world, List<EventEntry> events, List<String> diagnostics, String feedback, List<String> commands) {
        this(openScreen, eclipseActive, maximumLevel, powers, players, world, events, diagnostics, feedback, commands, Story.NONE);
    }
    public AdminStatePayload(boolean openScreen, boolean eclipseActive, int maximumLevel, List<String> powers,
                             List<PlayerEntry> players, World world, List<EventEntry> events, List<String> diagnostics, String feedback) {
        this(openScreen, eclipseActive, maximumLevel, powers, players, world, events, diagnostics, feedback, List.of());
    }
    public AdminStatePayload(boolean openScreen, boolean eclipseActive, int maximumLevel, List<String> powers,
                             List<PlayerEntry> players, World world) {
        this(openScreen, eclipseActive, maximumLevel, powers, players, world, List.of(), List.of(), "");
    }

    /** Somebody who has {@code power}, here or not: more than one only where they share it ({@code admin/PowerMove}). */
    public record Holder(String power, UUID id, String name, boolean online) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Holder> STREAM_CODEC = StreamCodec.of(
                (b, h) -> { b.writeUtf(h.power(), 256); b.writeUUID(h.id()); b.writeUtf(h.name(), 64); b.writeBoolean(h.online()); },
                b -> new Holder(b.readUtf(256), b.readUUID(), b.readUtf(64), b.readBoolean()));
    }

    /** Server-owned catalogue: every event has explicit scope and a matching cancellation path. */
    public record EventEntry(String id, String title, boolean story, String scope, String status,
                             boolean active, boolean canStart, List<String> starts) {
        /** They hold names and live text, and one too long for the packet would disconnect whoever opened the console. (Starts are asked for by their place in the list, never by name.) */
        public EventEntry {
            title = clip(title, 64);
            scope = clip(scope, 128);
            status = clip(status, 1024);
            starts = starts.stream().map(s -> clip(s, 64)).toList();
        }

        private static String clip(String s, int most) { return s.length() <= most ? s : s.substring(0, most - 1) + "…"; }

        public static final StreamCodec<RegistryFriendlyByteBuf, EventEntry> STREAM_CODEC = StreamCodec.of(
                (b, e) -> {
                    b.writeUtf(e.id(), 64); b.writeUtf(e.title(), 64); b.writeBoolean(e.story());
                    b.writeUtf(e.scope(), 128); b.writeUtf(e.status(), 1024);
                    b.writeBoolean(e.active()); b.writeBoolean(e.canStart());
                    b.writeCollection(e.starts(), (buf, s) -> buf.writeUtf(s, 64));
                }, b -> new EventEntry(b.readUtf(64), b.readUtf(64), b.readBoolean(), b.readUtf(128), b.readUtf(1024),
                        b.readBoolean(), b.readBoolean(), b.readList(buf -> buf.readUtf(64))));
    }
    /**
     * What is going on in the world, one line each, for the events tab. {@code flags} says which of the bosses and
     * events are running, so the menu can offer to end them.
     */
    public record World(String eclipse, String sylar, String village, String radio, int flags) {
        public static final int ECLIPSE = 1, TOTALITY = 2, SYLAR = 4, MELTDOWN = 16, RAID = 32, ON_AIR = 64, LAST_DAY = 128;
        public static final World NONE = new World("", "", "", "", 0);

        public boolean has(int flag) { return (flags & flag) != 0; }

        public static final StreamCodec<RegistryFriendlyByteBuf, World> STREAM_CODEC = StreamCodec.of(
                (buffer, w) -> {
                    buffer.writeUtf(w.eclipse(), 256);
                    buffer.writeUtf(w.sylar(), 256);
                    buffer.writeUtf(w.village(), 256);
                    buffer.writeUtf(w.radio(), 256);
                    buffer.writeVarInt(w.flags());
                },
                buffer -> new World(buffer.readUtf(256), buffer.readUtf(256), buffer.readUtf(256),
                        buffer.readUtf(256), buffer.readVarInt()));
    }

    /**
     * Where the story stands, for the Story page ({@code admin/AdminStory}).
     *
     * @param marks each line of {@code admin/AdminLayout}'s story, in both worlds
     * @param cast  everyone who fell into the new world together
     * @param ask   what "Go to here" would change, when that was just asked
     * @param there players in the new world now, or who crossed into it and are offline: the menu opens on their world
     */
    public record Story(List<Mark> marks, List<Member> cast, Ask ask, List<UUID> there, String going) {
        public static final Story NONE = new Story(List.of(), List.of(), Ask.NONE, List.of(), "");
        public Story { going = EventEntry.clip(going, 256); }

        public static final StreamCodec<RegistryFriendlyByteBuf, Story> STREAM_CODEC = StreamCodec.of((b, s) -> {
            b.writeCollection(s.marks(), (buf, m) -> { buf.writeUtf(m.line(), 64); buf.writeVarInt(m.state()); buf.writeUtf(m.now(), 256); });
            b.writeCollection(s.cast(), (buf, m) -> { buf.writeUUID(m.id()); buf.writeUtf(m.name(), 64); buf.writeBoolean(m.waited()); buf.writeUtf(m.where(), 64); });
            b.writeUtf(s.ask().line(), 64); b.writeCollection(s.ask().changes(), (buf, c) -> buf.writeUtf(c, 256)); b.writeUtf(s.ask().refused(), 512);
            b.writeCollection(s.ask().people(), (buf, c) -> buf.writeUtf(c, 256)); b.writeUtf(s.ask().stuck(), 512);
            b.writeCollection(s.there(), (buf, id) -> buf.writeUUID(id)); b.writeUtf(s.going(), 256);
        }, b -> new Story(b.readList(buf -> new Mark(buf.readUtf(64), buf.readVarInt(), buf.readUtf(256))),
                b.readList(buf -> new Member(buf.readUUID(), buf.readUtf(64), buf.readBoolean(), buf.readUtf(64))),
                new Ask(b.readUtf(64), b.readList(buf -> buf.readUtf(256)), b.readUtf(512), b.readList(buf -> buf.readUtf(256)), b.readUtf(512)), b.readList(buf -> buf.readUUID()), b.readUtf(256)));
    }
    /** One line of the story: {@code state} 0 not yet, 1 the story is here, 2 it has happened; and how it stands, in a sentence. */
    public record Mark(String line, int state, String now) {
        public Mark { now = EventEntry.clip(now, 256); }
    }
    /** Someone who fell with the others: whether Chapter One waits for them, and where they are. */
    public record Member(UUID id, String name, boolean waited, String where) {}
    /**
     * What going to {@code line} (and its stop, after a colon) would do: what it would change of the story, in order, or why
     * there is nothing of it to change ({@code refused}, "" if there is); and what would happen to whoever is taken there, or
     * why nobody can be ({@code stuck}).
     */
    public record Ask(String line, List<String> changes, String refused, List<String> people, String stuck) {
        public static final Ask NONE = new Ask("", List.of(), "", List.of(), "");
        public Ask {
            changes = changes.stream().map(c -> EventEntry.clip(c, 256)).toList(); refused = EventEntry.clip(refused, 512);
            people = people.stream().map(c -> EventEntry.clip(c, 256)).toList(); stuck = EventEntry.clip(stuck, 512);
        }
    }

    public record PlayerEntry(
            UUID id,
            String name,
            String powerId,
            boolean awakened,
            int level,
            long mastery,
            long masteryForNextLevel,
            int energy,
            int maximumEnergy,
            boolean unlimitedEnergy,
            boolean godMode,
            /** Where they are, and how far the stories have got with them. */
            String whereabouts,
            String story,
            /** Their hero team, as "Name (n members)", or empty. */
            String team,
            /** False for a player read from their saved file: the figures above are what is saved. */
            boolean online,
            /** Class, skills learned and points free, one line; empty without a power. */
            String build,
            /** Edits waiting for an offline player's login, in the order they will apply. */
            List<String> pending,
            /** What their last login applied, for an online player who had edits waiting. */
            List<String> applied,
            /** Each skill tree they have, the power they hold first: its points and the nodes learned. */
            List<Tree> trees,
            /** An empath's copied sets: each one's Set Level, Mastery, points and class. */
            List<MimicSet> sets,
            /** Today's everyday Mastery: how much still counts in full ({@code MasteryService.todayStatus}); empty offline. */
            String today,
            /** The Journal objectives they have done (ids, in the Journal's order), for the console's Complete controls. */
            List<String> objectives,
            /** What an operator decided about their power of the new world, and how it stands (newpower/Choices). */
            NewPower newPower
    ) {
        /** (Both are put together from what there is to say, and one too long for the packet would disconnect whoever opened the menu.) */
        public PlayerEntry {
            whereabouts = EventEntry.clip(whereabouts, 128);
            story = EventEntry.clip(story, 256);
        }
        public PlayerEntry(UUID id, String name, String powerId, boolean awakened, int level, long mastery, long masteryForNextLevel,
                           int energy, int maximumEnergy, boolean unlimitedEnergy, boolean godMode, String whereabouts, String story,
                           String team, boolean online, String build, List<String> pending, List<String> applied, List<Tree> trees,
                           List<MimicSet> sets, String today, List<String> objectives) {
            this(id, name, powerId, awakened, level, mastery, masteryForNextLevel, energy, maximumEnergy, unlimitedEnergy, godMode,
                    whereabouts, story, team, online, build, pending, applied, trees, sets, today, objectives, NewPower.NONE);
        }

        public PlayerEntry(UUID id, String name, String powerId, boolean awakened, int level, long mastery, long masteryForNextLevel,
                           int energy, int maximumEnergy, boolean unlimitedEnergy, boolean godMode, String whereabouts, String story,
                           String team, boolean online, String build, List<String> pending, List<String> applied, List<Tree> trees,
                           List<MimicSet> sets, String today) {
            this(id, name, powerId, awakened, level, mastery, masteryForNextLevel, energy, maximumEnergy, unlimitedEnergy, godMode,
                    whereabouts, story, team, online, build, pending, applied, trees, sets, today, List.of());
        }

        public PlayerEntry(UUID id, String name, String powerId, boolean awakened, int level, long mastery, long masteryForNextLevel,
                           int energy, int maximumEnergy, boolean unlimitedEnergy, boolean godMode, String whereabouts, String story,
                           String team, boolean online, String build, List<String> pending, List<String> applied, List<Tree> trees,
                           List<MimicSet> sets) {
            this(id, name, powerId, awakened, level, mastery, masteryForNextLevel, energy, maximumEnergy, unlimitedEnergy, godMode,
                    whereabouts, story, team, online, build, pending, applied, trees, sets, "");
        }

        public PlayerEntry(UUID id, String name, String powerId, boolean awakened, int level, long mastery, long masteryForNextLevel,
                           int energy, int maximumEnergy, boolean unlimitedEnergy, boolean godMode, String whereabouts, String story,
                           String team, boolean online, String build, List<String> pending, List<String> applied, List<Tree> trees) {
            this(id, name, powerId, awakened, level, mastery, masteryForNextLevel, energy, maximumEnergy, unlimitedEnergy, godMode,
                    whereabouts, story, team, online, build, pending, applied, trees, List.of());
        }

        /** The same figures, read from a saved file, as an offline entry with its waiting edits. */
        public PlayerEntry offline(String name, String whereabouts, List<String> pending) {
            return new PlayerEntry(id, name, powerId, awakened, level, mastery, masteryForNextLevel, energy, maximumEnergy,
                    unlimitedEnergy, godMode, whereabouts, story, team, false, build, pending, List.of(), trees, sets, "", objectives, newPower);
        }

        public PlayerEntry with(NewPower its) {
            return new PlayerEntry(id, name, powerId, awakened, level, mastery, masteryForNextLevel, energy, maximumEnergy,
                    unlimitedEnergy, godMode, whereabouts, story, team, online, build, pending, applied, trees, sets, today, objectives, its);
        }

        private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> LINES =
                ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list(64)).cast();

        public static final StreamCodec<RegistryFriendlyByteBuf, PlayerEntry>
                STREAM_CODEC = StreamCodec.of(
                        (buffer, entry) -> {
                            UUIDUtil.STREAM_CODEC.encode(buffer, entry.id());
                            buffer.writeUtf(entry.name(), 64);
                            buffer.writeUtf(entry.powerId(), 256);
                            buffer.writeBoolean(entry.awakened());
                            buffer.writeVarInt(entry.level());
                            buffer.writeVarLong(entry.mastery());
                            buffer.writeVarLong(entry.masteryForNextLevel());
                            buffer.writeVarInt(entry.energy());
                            buffer.writeVarInt(entry.maximumEnergy());
                            buffer.writeBoolean(entry.unlimitedEnergy());
                            buffer.writeBoolean(entry.godMode());
                            buffer.writeUtf(entry.whereabouts(), 128);
                            buffer.writeUtf(entry.story(), 256);
                            buffer.writeUtf(entry.team(), 64);
                            buffer.writeBoolean(entry.online());
                            buffer.writeUtf(entry.build(), 256);
                            LINES.encode(buffer, entry.pending());
                            LINES.encode(buffer, entry.applied());
                            Tree.STREAM_CODEC.apply(ByteBufCodecs.list(64)).encode(buffer, entry.trees());
                            MimicSet.STREAM_CODEC.apply(ByteBufCodecs.list(64)).encode(buffer, entry.sets());
                            buffer.writeUtf(entry.today(), 128);
                            LINES.encode(buffer, entry.objectives());
                            NewPower.STREAM_CODEC.encode(buffer, entry.newPower());
                        },
                        buffer -> new PlayerEntry(
                                UUIDUtil.STREAM_CODEC.decode(buffer),
                                buffer.readUtf(64),
                                buffer.readUtf(256),
                                buffer.readBoolean(),
                                buffer.readVarInt(),
                                buffer.readVarLong(),
                                buffer.readVarLong(),
                                buffer.readVarInt(),
                                buffer.readVarInt(),
                                buffer.readBoolean(),
                                buffer.readBoolean(),
                                buffer.readUtf(128),
                                buffer.readUtf(256),
                                buffer.readUtf(64),
                                buffer.readBoolean(),
                                buffer.readUtf(256),
                                LINES.decode(buffer),
                                LINES.decode(buffer),
                                Tree.STREAM_CODEC.apply(ByteBufCodecs.list(64)).decode(buffer),
                                MimicSet.STREAM_CODEC.apply(ByteBufCodecs.list(64)).decode(buffer),
                                buffer.readUtf(128),
                                LINES.decode(buffer),
                                NewPower.STREAM_CODEC.decode(buffer)
                        )
                );
    }

    /**
     * A player's power of the new world: the one an operator set for them ("" none), whether they are marked to be dealt
     * the main four first, whether any of it concerns them yet ({@code known}: set, marked, or they have crossed), and all
     * of it with what was drawn and whether it has woken, in a line.
     */
    public record NewPower(String set, boolean marked, boolean known, String line) {
        public static final NewPower NONE = new NewPower("", false, false, "");
        public NewPower { line = line.length() <= 256 ? line : line.substring(0, 255) + "…"; }

        public static final StreamCodec<RegistryFriendlyByteBuf, NewPower> STREAM_CODEC = StreamCodec.of(
                (buffer, n) -> { buffer.writeUtf(n.set(), 256); buffer.writeBoolean(n.marked()); buffer.writeBoolean(n.known()); buffer.writeUtf(n.line(), 256); },
                buffer -> new NewPower(buffer.readUtf(256), buffer.readBoolean(), buffer.readBoolean(), buffer.readUtf(256)));
    }

    /**
     * One skill tree, for the console's reset controls and its live status. Points earned are {@code levels} (from the
     * highest Power Level reached) + {@code training} + {@code notes} (story notes) - {@code taken} (by an operator); a
     * reset gives back {@code spent} and leaves every one of those as it was.
     */
    public record Tree(String power, boolean held, String role, int levels, int training, int notes, int bosses, int taken,
                       int spent, int free, List<String> learned) {
        public int earned() { return levels + training + notes + bosses - taken; }

        private static final StreamCodec<RegistryFriendlyByteBuf, List<String>> NAMES =
                ByteBufCodecs.stringUtf8(128).apply(ByteBufCodecs.list(64)).cast();

        public static final StreamCodec<RegistryFriendlyByteBuf, Tree> STREAM_CODEC = StreamCodec.of(
                (buffer, tree) -> {
                    buffer.writeUtf(tree.power(), 256);
                    buffer.writeBoolean(tree.held());
                    buffer.writeUtf(tree.role(), 64);
                    buffer.writeVarInt(tree.levels());
                    buffer.writeVarInt(tree.training());
                    buffer.writeVarInt(tree.notes());
                    buffer.writeVarInt(tree.bosses());
                    buffer.writeVarInt(tree.taken());
                    buffer.writeVarInt(tree.spent());
                    buffer.writeVarInt(tree.free());
                    NAMES.encode(buffer, tree.learned());
                },
                buffer -> new Tree(buffer.readUtf(256), buffer.readBoolean(), buffer.readUtf(64), buffer.readVarInt(),
                        buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                        buffer.readVarInt(), NAMES.decode(buffer)));
    }

    /**
     * One copied set of an empath's ({@code mimicry/MimicSets}): the power, whether they carry it now, its Set Level
     * (capped at their own Power Level), its Mastery and what the next Set Level needs, its points spent of the total, and
     * its class's role ("" with none).
     */
    public record MimicSet(String power, boolean carried, int setLevel, long mastery, long next, int spent, int points, String role) {
        public static final StreamCodec<RegistryFriendlyByteBuf, MimicSet> STREAM_CODEC = StreamCodec.of(
                (buffer, set) -> {
                    buffer.writeUtf(set.power(), 256); buffer.writeBoolean(set.carried()); buffer.writeVarInt(set.setLevel());
                    buffer.writeVarLong(set.mastery()); buffer.writeVarLong(set.next()); buffer.writeVarInt(set.spent());
                    buffer.writeVarInt(set.points()); buffer.writeUtf(set.role(), 64);
                },
                buffer -> new MimicSet(buffer.readUtf(256), buffer.readBoolean(), buffer.readVarInt(), buffer.readVarLong(),
                        buffer.readVarLong(), buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(64)));
    }

    public static final Type<AdminStatePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(
                    HeroesEvolved.MOD_ID,
                    "admin_state"
            ));

    public static final StreamCodec<
            RegistryFriendlyByteBuf,
            AdminStatePayload
    > STREAM_CODEC = StreamCodec.of((b, s) -> {
        b.writeBoolean(s.openScreen()); b.writeBoolean(s.eclipseActive()); b.writeVarInt(s.maximumLevel());
        ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list(64)).encode(b, s.powers());
        PlayerEntry.STREAM_CODEC.apply(ByteBufCodecs.list(512)).encode(b, s.players());
        World.STREAM_CODEC.encode(b, s.world());
        EventEntry.STREAM_CODEC.apply(ByteBufCodecs.list(96)).encode(b, s.events());
        ByteBufCodecs.stringUtf8(1024).apply(ByteBufCodecs.list(64)).encode(b, s.diagnostics());
        b.writeUtf(s.feedback(), 1024);
        ByteBufCodecs.stringUtf8(1024).apply(ByteBufCodecs.list(1024)).encode(b, s.commands());
        Story.STREAM_CODEC.encode(b, s.story());
        Holder.STREAM_CODEC.apply(ByteBufCodecs.list(1024)).encode(b, s.holders());
    }, b -> new AdminStatePayload(b.readBoolean(), b.readBoolean(), b.readVarInt(),
            ByteBufCodecs.stringUtf8(256).apply(ByteBufCodecs.list(64)).decode(b),
            PlayerEntry.STREAM_CODEC.apply(ByteBufCodecs.list(512)).decode(b), World.STREAM_CODEC.decode(b),
            EventEntry.STREAM_CODEC.apply(ByteBufCodecs.list(96)).decode(b),
            ByteBufCodecs.stringUtf8(1024).apply(ByteBufCodecs.list(64)).decode(b), b.readUtf(1024),
            ByteBufCodecs.stringUtf8(1024).apply(ByteBufCodecs.list(1024)).decode(b), Story.STREAM_CODEC.decode(b),
            Holder.STREAM_CODEC.apply(ByteBufCodecs.list(1024)).decode(b)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(
            AdminStatePayload payload,
            IPayloadContext context
    ) {
        ClientAdminState.update(payload);
    }
}
