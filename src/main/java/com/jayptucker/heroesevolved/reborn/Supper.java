package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.turning.Neighbour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.SupperGeometry.*;

/**
 * Supper at Guynorman's (docs/volume-two-chapter-two.md, "Guynorman's door"): his lamp is lit again, the table is laid for everybody
 * and for Lily, and they come with Claire's hand to be sewn up. He sews it, asks where Lily is, and is told. Then he wants them out.
 * <p>
 * It begins once Claire has come in with somebody the story waits for and the rest of them are round the table; it takes nobody's
 * power. What is said at the table is said in the box; how it ends is a film on {@link SupperGeometry}'s beats, and leaves them in the
 * street. From then on his door is bolted ({@link Hammering}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Supper {
    /** How near the middle of the table everybody has to be, and she with whoever brings her. */
    static final double REACH = 6.5;
    /** Called and nobody more came for this long (ticks): he goes back to his maps. */
    private static final int WAITS = 20 * 60 * 5;

    private static long called = -1;
    private static Dialogue.@Nullable Talk talk;
    private static @Nullable Scene scene;
    private static final List<Prop.Thing> LAID = new ArrayList<>();
    /** Her chair, at the end of the table where the other places are only for standing at. */
    private static Prop.@Nullable Lying chair;
    /** His lamps have gone out behind the last clock. */
    private static boolean dark;

    private Supper() {}

    static final class Scene {
        final ServerLevel world;
        final PictureHouse.Spot lab;
        final @Nullable StoryActorEntity guy, claire;
        final List<ServerPlayer> everyone;
        final List<Prop.Thing> table;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        final boolean show;
        /** What he has swept off the table that was part of the house, as it was. */
        final Map<BlockPos, BlockState> stood = new LinkedHashMap<>();
        int t = -1;

        Scene(ServerLevel world, PictureHouse.Spot lab, @Nullable StoryActorEntity guy, @Nullable StoryActorEntity claire, List<ServerPlayer> everyone, List<Prop.Thing> table, boolean show) {
            this.world = world;
            this.lab = lab;
            this.guy = guy;
            this.claire = claire;
            this.everyone = everyone;
            this.table = table;
            this.show = show;
        }
        Vec3 at(Vec3 in) { return lab.at(in.x, in.y, in.z); }
        void sound(Vec3 in, SoundEvent sound, float volume, float pitch) {
            Vec3 at = at(in);
            if (show) everyone.getFirst().playNotifySound(sound, SoundSource.BLOCKS, Math.min(1, volume), pitch);
            else world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
        Vec3 ground(Vec3 in) { return Supper.ground(world, at(in)); }
    }

    // ------------------------------------------------------------------
    // Asked
    // ------------------------------------------------------------------

    /** Whether he is in, and nobody has told him yet. */
    static boolean waits(MinecraftServer server) { return Reborn.running(server) && Reborn.at(server, Beat.HOME); }
    public static boolean playing() { return called >= 0 || talk != null || scene != null; }
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    /** Ticks into how it ends, or -1. */
    public static int ticks() { return scene == null ? -1 : scene.t; }
    static boolean dark() { return dark; }

    // ------------------------------------------------------------------
    // Getting them there
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (scene != null) { if (!scene.show && step(scene)) played(server); return; }
        if (server.getTickCount() % 10 != 3) return;
        ServerLevel world = NewWorld.world(server);
        PictureHouse.Spot lab = world == null ? null : TrackerScene.lab(world);
        if (lab == null || !waits(server)) { if (playing() || !LAID.isEmpty()) over(); return; }
        Vec3 table = KitchenTable.at(world, "table_middle", 0);
        if (table == null) return;
        table(world, lab);
        StoryActorEntity guy = Neighbour.guynorman(), her = ClaireBack.actor();
        if (talk != null || guy == null) return;
        if (called < 0) {
            // She has come in at his door, with somebody.
            if (her == null || !inside(lab, her.position()) || Gathering.round(world, table.subtract(0, 1, 0), 24).stream().noneMatch(p -> Reborn.waitsFor(server, p.getUUID()) && inside(lab, p.position()))) return;
            called = server.getTickCount();
            Neighbour.lend(true);
            ClaireBack.lend(true);
            guy.walkTo(lab.at(HIS.x, HIS.y, HIS.z), .6);
            her.walkTo(lab.at(7.5, 1, 22.6), .7);
            return;
        }
        if (her == null || server.getTickCount() - called > WAITS) { over(); return; }
        guy.meet(her.position());
        her.meet(guy.position());
        if (!Gathering.here(world, "supper", table.subtract(0, 1, 0), REACH, FirstTown.marked(world, "table_player"), her.speakerName(), her.voice(),
                "I'm at Guynorman's. He's laid the table. I don't think I should be the one who tells him. Are you coming?")) return;
        begin(world, lab, table, guy, her);
    }
    /** Whether {@code at} is under his roof. */
    private static boolean inside(PictureHouse.Spot lab, Vec3 at) { return Hammering.inside(lab, at); }

    /** Supper stands on the table for as long as he waits for her, while somebody is near enough to see it. */
    private static void table(ServerLevel world, PictureHouse.Spot lab) {
        Vec3 middle = lab.at(7.5, TOP, 25);
        boolean near = world.players().stream().anyMatch(p -> p.position().distanceToSqr(middle) < 48 * 48) && world.isPositionEntityTicking(BlockPos.containing(middle));
        LAID.removeIf(t -> t.isRemoved() || !t.isAlive());
        if (!near) { clear(); return; }
        if (LAID.isEmpty()) lay(world, lab, LAID);
        if (chair == null || chair.isRemoved()) chair = chair(world, lab);
    }
    /** It looks the way the drawing's own chairs do, whichever way the lab is turned. */
    private static Prop.@Nullable Lying chair(ServerLevel world, PictureHouse.Spot lab) {
        BlockState is = Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST).rotate(lab.turn());
        return Prop.drop(world, Vec3.atCenterOf(lab.cell(CHAIR.getX(), CHAIR.getY(), CHAIR.getZ())), is, new Quaternionf());
    }
    private static void lay(ServerLevel world, PictureHouse.Spot lab, List<Prop.Thing> into) {
        for (Setting s : TABLE) {
            Prop.Thing t = Prop.lay(world, lab.at(s.x(), TOP + .03, s.z()), item(s.what()), .5F, s.yaw());
            if (t != null) into.add(t);
        }
    }
    private static ItemStack item(Laid what) {
        return new ItemStack(switch (what) { case STEW -> Items.RABBIT_STEW; case BREAD -> Items.BREAD; case BOWL -> Items.BOWL; case JAM -> Items.HONEY_BOTTLE; case PIE -> Items.PUMPKIN_PIE; case CUP -> Items.FLOWER_POT; });
    }
    private static void clear() {
        LAID.forEach(Prop.Thing::discard);
        LAID.clear();
        if (chair != null) chair.discard();
        chair = null;
    }

    // ------------------------------------------------------------------
    // At the table
    // ------------------------------------------------------------------

    private static void begin(ServerLevel world, PictureHouse.Spot lab, Vec3 table, StoryActorEntity guy, StoryActorEntity her) {
        MinecraftServer server = world.getServer();
        List<ServerPlayer> round = Gathering.round(world, table.subtract(0, 1, 0), 9);
        if (round.isEmpty()) return;
        ServerPlayer lead = round.stream().filter(p -> Reborn.waitsFor(server, p.getUUID())).findFirst().orElse(round.getFirst());
        if (guy.position().distanceTo(lab.at(HIS.x, HIS.y, HIS.z)) > 1) guy.place(lab.at(HIS.x, HIS.y, HIS.z), 0);
        guy.meet(lead.position());
        Dialogue.Talk now = talk = Dialogue.group(lead, round, guy, guy.speakerName(), guy.voice(), script(world, lab, guy, her, lead, round), null);
        now.again(() -> waits(server));
        Tour.ended(server, now, () -> {
            talk = null;
            if (now.broken() || !waits(server)) { over(); return; }
            play(world, lab, Gathering.round(world, table.subtract(0, 1, 0), 9), lead);
        });
    }

    /** What is said. He is as kind as he has ever been, until he isn't. */
    static Dialogue.Script script(ServerLevel world, PictureHouse.Spot lab, StoryActorEntity guy, StoryActorEntity her, ServerPlayer lead, List<ServerPlayer> round) {
        Dialogue.Script s = new Dialogue.Script();
        Vec3 door = lab.at(10.5, 2.5, 19), sewn = lab.at(7.5, 2, 26.5);
        s.narrate(Component.translatable("reborn.heroesevolved.supper.laid"));
        s.say("There you are! Is she behind you? She'll be behind you, she stops to look at...", () -> { guy.pose(Pose.WAVE); guy.face(door); });
        s.narrate(Component.translatable("reborn.heroesevolved.supper.small"));
        s.say("Oh. Hello. You're not mine, are you? Sit down, sit down, you're bleeding on yourself.", () -> { guy.pose(Pose.IDLE); guy.meet(her.position()); });
        s.then(() -> {
            BlockPos chair = FirstTown.marked(world, "table_guynorman").stream().findFirst().orElse(null);
            if (chair != null) Prop.sit(world, her, chair, Girders.yaw(lab.at(7.5, 0, 20).subtract(lab.at(7.5, 0, 26))));
            her.pose(Pose.GIVES);
            guy.meet(sewn);
            guy.pose(Pose.TAKES);
        });
        s.narrate(Component.translatable("reborn.heroesevolved.supper.sews"));
        ServerPlayer carries = round.stream().filter(Supper::scarf).findFirst().orElse(null);
        List<Dialogue.Option> say = new ArrayList<>(List.of(Dialogue.option("She saved us.", then -> told(then, guy, her, lead, carries)),
                Dialogue.option("We couldn't get her out.", then -> told(then, guy, her, lead, carries))));
        if (carries != null) say.add(Dialogue.option("[Give him her scarf]", then -> { gives(then, guy, carries); told(then, guy, her, lead, null); }));
        s.ask("There. Now then. Where's Lily got to?", () -> { her.pose(Pose.IDLE); guy.pose(Pose.TALK); guy.meet(lead.position()); }, say.toArray(Dialogue.Option[]::new));
        return s;
    }
    private static void gives(Dialogue.Script s, StoryActorEntity guy, ServerPlayer from) {
        s.then(() -> takes(guy, from));
        s.narrate(Component.translatable("reborn.heroesevolved.supper.scarf"));
    }
    private static void told(Dialogue.Script s, StoryActorEntity guy, StoryActorEntity her, ServerPlayer lead, @Nullable ServerPlayer carries) {
        s.say("No. ...No, she'd have stopped to look at something.", () -> { guy.pose(Pose.IDLE); guy.meet(lead.position()); });
        if (carries != null) {
            s.then(() -> takes(guy, carries));
            s.narrate(Component.translatable("reborn.heroesevolved.supper.sees", carries.getDisplayName()));
        }
        s.narrate(Component.translatable("reborn.heroesevolved.supper.all"));
        s.say("You went back. You went back for Pete. And Pete's got his girl home, I've just sewn her up.", () -> { guy.pose(Pose.TALK); guy.meet(her.position()); });
        s.ask("Then go and get mine.", () -> { guy.pose(Pose.IDLE); guy.meet(lead.position()); }, Dialogue.option("The sword's broken.", then -> {}));
    }
    private static boolean scarf(ServerPlayer p) { return p.getInventory().contains(s -> s.is(ModItems.LILY_SCARF.get())); }
    /** It is his now, and he never puts it down again. */
    private static void takes(StoryActorEntity guy, ServerPlayer from) {
        for (int i = 0; i < from.getInventory().getContainerSize(); i++) {
            ItemStack stack = from.getInventory().getItem(i);
            if (!stack.is(ModItems.LILY_SCARF.get())) continue;
            guy.setItemSlot(EquipmentSlot.OFFHAND, stack.split(1));
            RebornData.get(from.server).flag(HAS_IT, true);
            return;
        }
    }
    /** The flag of {@link RebornData}: he has her scarf. */
    static final String HAS_IT = "supper:scarf";

    // ------------------------------------------------------------------
    // How it ends
    // ------------------------------------------------------------------

    static void play(ServerLevel world, PictureHouse.Spot lab, List<ServerPlayer> round, @Nullable ServerPlayer lead) {
        MinecraftServer server = world.getServer();
        StoryActorEntity guy = Neighbour.guynorman(), her = ClaireBack.actor();
        if (round.isEmpty()) { over(); return; }
        Neighbour.lend(true);
        ClaireBack.lend(true);
        List<ServerPlayer> all = new ArrayList<>(round);
        if (lead != null && all.remove(lead)) all.addFirst(lead);
        if (LAID.isEmpty()) lay(world, lab, LAID);
        if (chair == null || chair.isRemoved()) chair = chair(world, lab);
        scene = new Scene(world, lab, guy, her, all, LAID, false);
        for (ServerPlayer p : all) {
            if (Dialogue.of(p) != null) Dialogue.end(Dialogue.of(p));
            TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            scene.watching.put(p.getUUID(), p);
        }
        if (!Cutscenes.on(Cutscene.SUPPER)) { finish(scene); played(server); return; }
        for (int i = 0; i < all.size(); i++) Gathering.put(all.get(i), world, scene.at(player(i)), scene.at(HIS));
        send(scene);
    }
    private static void send(Scene s) {
        GirdersPayload film = GirdersPayload.supper(s.world.getGameTime() + 1 - (s.t + 1), s.lab, s.guy == null ? -1 : s.guy.getId(), s.claire == null ? -1 : s.claire.getId(), s.everyone.stream().map(ServerPlayer::getId).toList());
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, film);
    }

    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (s.watching.isEmpty()) { finish(s); return true; }
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        if (s.guy != null && t < STREET) him(s, s.guy, t);
        for (Line l : LINES) if (l.at() == t && s.guy != null) Speech.say(s.guy, s.guy.speakerName(), s.guy.voice(), l.text(), l.shout(), s.watching.values());
        if (t >= SWEEP && t < DARK) thrown(s, t);
        if (t == SWEEP) s.sound(new Vec3(7.5, TOP, 25), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F);
        for (int i = 0; i < STANDS.size(); i++) {
            BlockPos at = s.lab.cell(STANDS.get(i).getX(), STANDS.get(i).getY(), STANDS.get(i).getZ());
            if (t == SWEEP + 1 + i) stands(s, at);
            if (t == falls(i) && s.stood.containsKey(at)) s.world.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, BlockPos.containing(s.at(stood(i, t))), Block.getId(s.stood.get(at)));
        }
        if (t == STREET) { out(s); if (!s.show) evening(s.world); Hammering.front(s.world, s.lab, true); }
        if (t == SLAM) Hammering.front(s.world, s.lab, false);
        if (t == SLAM) { s.sound(DOOR, SoundEvents.WOODEN_DOOR_CLOSE, 2, .6F); s.sound(DOOR, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .5F, .6F); }
        if (t == BOLT) s.sound(DOOR, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.4F, .7F);
        for (int i = 0; i < CLOCKS; i++) if (clock(i) == t) breaks(s, i);
        if (t == END - 4) for (ServerPlayer p : s.watching.values()) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.supper.nine").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (t == LAMPS && !s.show) { dark = true; Aftermath.now(s.world); }
        return t >= END;
    }
    private static void him(Scene s, StoryActorEntity guy, int t) {
        // (On the screens the sweep hangs in the air, and his arms with it: client/reborn/SupperFilm.body.)
        Pose now = t < GLANCE ? Pose.IDLE : t < DRAWER ? Pose.GLANCES : t < LEANS ? Pose.IDLE : t < SWEEP - WINDS_UP ? Pose.LEANS : Pose.SWEEPS;
        if (guy.pose() != now) guy.pose(now);
        if (t == 0) guy.place(s.at(HIS), 0);
        if (t == LEANS - 4) guy.walkTo(s.at(LEANED), .4);
        // Her place, until he has said it once to that; and then them.
        if (t < GLANCE || t >= AGAIN.at() - 6) guy.meet(s.at(THEM)); else guy.meet(s.at(HER_PLACE));
    }
    /** All of it but her place goes, and each thing breaks where it comes down. */
    private static void thrown(Scene s, int t) {
        for (int i = 0; i < s.table.size() && i < TABLE.size(); i++) {
            Prop.Thing thing = s.table.get(i);
            int lands = lands(i);
            if (lands < 0 || t > lands || thing.isRemoved()) continue;
            Vec3 at = s.at(SupperGeometry.thrown(i, t));
            thing.setPos(at);
            thing.setYRot(thing.getYRot() + (23 + i * 5) * (moves(t) - moves(t - 1)));
            if (t < lands) continue;
            ItemStack what = item(TABLE.get(i).what());
            s.world.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, what), at.x, at.y + .1, at.z, 12, .12, .05, .12, .09);
            if (TABLE.get(i).what() != Laid.BREAD && TABLE.get(i).what() != Laid.PIE) {
                s.sound(SupperGeometry.thrown(i, t), i % 2 == 0 ? SoundEvents.DECORATED_POT_SHATTER : SoundEvents.GLASS_BREAK, .8F, .8F + .07F * i);
                thing.discard();
            }
        }
    }
    /** The candles, and the dish: every screen throws its own (client/reborn/SupperEvenings). (In a showing they come back when it is over.) */
    private static void stands(Scene s, BlockPos at) {
        BlockState is = s.world.getBlockState(at);
        if (is.isAir()) return;
        s.stood.put(at, is);
        s.world.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
    private static void standsAgain(Scene s) { s.stood.forEach((at, was) -> s.world.setBlock(at, was, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)); }
    /** The evening is brought on for everybody, never the morning back. */
    private static void evening(ServerLevel world) {
        ServerLevel clock = world.getServer().overworld();
        long time = clock.getDayTime(), hour = Math.floorMod(time, 24_000L);
        if (hour >= EVENING) return;
        clock.setDayTime(time + EVENING - hour);
        // (Told at once: every screen is dark only for a moment, and hears the hour once a second.)
        world.getServer().forceTimeSynchronization();
    }
    /** One of the clocks: the case, the bell in it, and what was left of the ticking. Further off and lower each time, for he goes round the house to find them. */
    private static void breaks(Scene s, int i) {
        Vec3 at = INSIDE.add((i % 3 - 1) * 4, 0, i % 2 == 0 ? -3 : 4);
        s.sound(at, SoundEvents.GLASS_BREAK, 2.2F, .55F + .05F * (i % 4));
        s.sound(at, SoundEvents.BELL_BLOCK, .9F, 1.75F - .09F * i);
        s.sound(at, i == CLOCKS - 1 ? SoundEvents.ANVIL_LAND : SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, .5F, .7F + .04F * i);
    }

    /** {@code at}, on the ground there, whatever it is: the street isn't in his drawing. */
    public static Vec3 ground(Level world, Vec3 at) { Vec3 on = ClaireBack.standing(world, at); return on == null ? at : new Vec3(at.x, on.y, at.z); }

    /** They are in the street, all of them, and she is. */
    private static void out(Scene s) {
        for (int i = 0; i < s.everyone.size(); i++) {
            ServerPlayer p = s.everyone.get(i);
            if (s.watching.containsKey(p.getUUID())) Gathering.put(p, s.world, s.ground(street(i)), s.at(DOOR));
        }
        if (s.claire != null) { s.claire.stopRiding(); s.claire.place(s.ground(HERS), 0); s.claire.pose(Pose.IDLE); s.claire.meet(s.at(DOOR)); }
        if (s.guy != null) { s.guy.pose(Pose.IDLE); s.guy.setInvisible(true); }
        s.table.forEach(Prop.Thing::discard);
    }
    private static void finish(Scene s) { if (s.t < STREET) { out(s); if (!s.show) evening(s.world); } s.t = END; }

    /** {@code p} skipped it on their screen. */
    public static void skipped(ServerPlayer p) {
        if (scene == null || scene.watching.remove(p.getUUID()) == null) return;
        if (scene.t < STREET) Gathering.put(p, scene.world, scene.ground(street(Math.max(0, scene.everyone.indexOf(p)))), scene.at(DOOR));
        Speech.cut(List.of(p));
    }

    private static void played(MinecraftServer server) {
        Scene s = scene;
        if (s != null && Reborn.at(server, Beat.HOME)) {
            for (ServerPlayer p : s.everyone) if (!p.hasDisconnected()) Reborn.credit(p, Deed.SUPPER);
            Reborn.go(server, Beat.QUIET);
        }
        over();
    }

    private static void over() {
        called = -1;
        talk = null;
        scene = null;
        dark = false;
        clear();
        Neighbour.lend(false);
        ClaireBack.lend(false);
        StoryActorEntity guy = Neighbour.guynorman(), her = ClaireBack.actor();
        if (guy != null) { guy.pose(Pose.IDLE); guy.setInvisible(false); }
        if (her != null) { her.pose(Pose.IDLE); her.stopRiding(); }
    }

    // ------------------------------------------------------------------
    // The console
    // ------------------------------------------------------------------

    /** How it ends is played now for whoever is in his kitchen; or, once it plays, it is over at once. */
    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        PictureHouse.Spot lab = world == null ? null : TrackerScene.lab(world);
        if (lab == null) return "This world has no lab.";
        if (!Reborn.at(server, Beat.HOME)) return "He isn't waiting for them: go to \"" + Beat.HOME.says + "\" first.";
        if (scene != null) {
            for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            Speech.cut(scene.watching.values());
            finish(scene);
            played(server);
            return "He has thrown them out, and his door is bolted.";
        }
        List<ServerPlayer> round = Gathering.round(world, lab.at(7.5, FLOOR, 25), 14);
        if (round.isEmpty()) return "Nobody is in his kitchen.";
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); talk = null; }
        if (ClaireBack.actor() == null) ClaireBack.bring(world, lab.at(7.5, 1, 22.6), 0);
        play(world, lab, round, null);
        return "They have told him.";
    }
    /** Whatever plays of it stops, and it hasn't happened. */
    static void stop() {
        if (scene != null) {
            for (ServerPlayer p : scene.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            Speech.cut(scene.watching.values());
            standsAgain(scene);
        }
        if (talk != null) { Tour.forget(talk); Dialogue.end(talk); }
        if (playing() || !LAID.isEmpty()) over();
    }

    /** Shown to one player, for its own sake: how it ends, with a Guynorman, a Claire and a supper of its own. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            return world == null || TrackerScene.lab(world) == null ? "this world has no first town" : playing() || TrackerScene.playing() || KitchenTable.playing() ? "something is happening at his table now" : null;
        }
        @Override public void set(ServerPlayer p) {
            ServerLevel world = NewWorld.world(p.server);
            PictureHouse.Spot lab = TrackerScene.lab(world);
            Vec3 at = lab.at(player(0).x, player(0).y, player(0).z);
            Cutscenes.place(p, world, at, Girders.yaw(lab.at(HIS.x, HIS.y, HIS.z).subtract(at)), 0);
        }
        @Override public boolean ready(ServerPlayer p) { ServerLevel world = p.serverLevel(); return TrackerScene.lab(world) != null && world.isLoaded(BlockPos.containing(TrackerScene.lab(world).at(HIS.x, HIS.y, HIS.z))); }
        @Override public void begin(ServerPlayer p) {
            ServerLevel world = p.serverLevel();
            PictureHouse.Spot lab = TrackerScene.lab(world);
            if (lab == null) return;
            // (He is out of his own kitchen for it, if he is in it.)
            Neighbour.lend(true);
            if (Neighbour.guynorman() != null) Neighbour.guynorman().setInvisible(true);
            StoryActorEntity guy = StoryActorEntity.spawn(world, Role.GUYNORMAN, lab.at(HIS.x, HIS.y, HIS.z), 0, HeroesEvolved.MOD_ID + "_shown"),
                    her = StoryActorEntity.spawn(world, Role.CLAIRE_FALLEN, lab.at(7.5, 1, 26.5), 0, HeroesEvolved.MOD_ID + "_shown");
            List<Prop.Thing> table = new ArrayList<>();
            clear();
            lay(world, lab, table);
            chair = chair(world, lab);
            s = new Scene(world, lab, guy, her, List.of(p), table, true);
            BlockPos chair = FirstTown.marked(world, "table_guynorman").stream().findFirst().orElse(null);
            if (chair != null && her != null) Prop.sit(world, her, chair, Girders.yaw(lab.at(7.5, 0, 20).subtract(lab.at(7.5, 0, 26))));
            s.watching.put(p.getUUID(), p);
            send(s);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s == null) return;
            if (s.guy != null) s.guy.discard();
            if (s.claire != null) { s.claire.stopRiding(); s.claire.discard(); }
            s.table.forEach(Prop.Thing::discard);
            standsAgain(s);
            clear();
            if (Neighbour.guynorman() != null) Neighbour.guynorman().setInvisible(false);
            Neighbour.lend(false);
            Speech.cut(List.of(p));
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
            s = null;
        }
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { called = -1; talk = null; scene = null; dark = false; LAID.clear(); chair = null; }
}
