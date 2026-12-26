package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.admin.AdminJump;
import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.Cutscene;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.cutscene.Rehearsal;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.registry.NoonIronworkBlock;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * The one locked room, right at the bottom of Noonday (docs/volume-two-chapter-one.md, "The ending", 2): the iron across the
 * foot of its stair, which the survey man's pass opens, and so does any power used on it, once the Director is out of the way
 * ({@link Yard}); and the film of what is in there, on
 * {@link TowerGeometry}'s beats: the open case, the sun on the table with somebody's shadow in it, who that is, and the First.
 * When it folds away every lamp in the building goes out, and it is {@link LastRun}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class DeepHall {
    /** How far from the middle of the hall somebody counts as in it, and how near the lock a power reaches it. */
    private static final double REACH = 20, LOCK = 6;
    /** Ticks for each block the iron slides. */
    private static final int SLIDES = 5;
    /** The First's voice in the box. */
    private static final int VOICE = 34;

    private static @Nullable Scene scene;
    /** How far the iron has slid, in ticks, or -1. */
    private static int slides = -1;

    private DeepHall() {}

    /** One playing of it: the story's, or the console's showing to one player ({@code show}), which changes nothing. */
    private static final class Scene {
        final ServerLevel world;
        final Site site;
        final boolean show;
        final NoonTower.Brush brush;
        final Map<UUID, ServerPlayer> watching = new LinkedHashMap<>();
        /** Its lamps, in the order they go. */
        final List<BlockPos> lamps;
        final List<Prop.Thing> papers = new ArrayList<>();
        @Nullable StoryActorEntity lily;
        @Nullable EndbornEntity first;
        int t = -1, out;

        Scene(ServerLevel world, Site site, @Nullable ServerPlayer only) {
            this.world = world;
            this.site = site;
            show = only != null;
            brush = new NoonTower.Brush(world, site, only);
            // The hall's one after another, out from the table; the rest of the building's with the last of them.
            lamps = NoonTower.lamps().keySet().stream().filter(DeepHall::inside).sorted(Comparator.comparingDouble(c -> -Vec3.atCenterOf(c).distanceToSqr(FIRST.add(0, 2, 0)))).toList();
        }
        Vec3 at(Vec3 in) { return TowerGeometry.at(site, in); }
        void sound(Vec3 in, SoundEvent sound, float volume, float pitch) {
            Vec3 at = at(in);
            if (show) watching.values().forEach(p -> p.playNotifySound(sound, SoundSource.BLOCKS, volume, pitch));
            else world.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    /** Whether a cell of the drawing is in the hall. */
    static boolean inside(BlockPos c) { return c.getY() < 12 && c.getZ() < 26; }
    /** Whether a point of the drawing is in the hall itself, not only near it on the far side of its iron. */
    private static boolean within(Vec3 in) { return in.x > 6 && in.x < 35 && in.y > 0 && in.y < 12 && in.z > 3 && in.z < HALL_Z; }
    static boolean playing() { return scene != null; }
    public static boolean watching(ServerPlayer p) { return scene != null && scene.watching.containsKey(p.getUUID()); }
    public static void skipped(ServerPlayer p) { if (scene != null) scene.watching.remove(p.getUUID()); }
    /** Ticks into the film, or -1 (tests, previews, the console). */
    public static int ticks() { return scene == null ? -1 : scene.t; }
    static Component first() { return Component.translatable("entity.heroesevolved.the_first").withStyle(s -> s.withColor(0xB56CFF)); }

    // ------------------------------------------------------------------
    // Getting there, and in
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        if (scene != null) { if (!scene.show && step(scene)) played(scene); return; }
        if (slides >= 0) slide(world);
        // (The console is taking them out of there: the iron would open again for whoever is still inside.)
        if (AdminJump.leaving()) return;
        if (server.getTickCount() % 10 != 2 || !Reborn.on(server) || Reborn.beat(server).before(Beat.FAR) || !Reborn.beat(server).before(Beat.RUN)) return;
        Site site = Noonday.site(server);
        if (site == null) return;
        // The tracker leads here whether or not anybody told Guynorman first.
        double near = 1e6;
        for (UUID id : Reborn.cast(server).keySet()) { ServerPlayer p = Bearer.online(server, id); if (p != null && p.level() == world && !Cutscenes.showing(p)) near = Math.min(near, NoonTower.off(site, p.position())); }
        if (near < KEEP) Reborn.go(server, Beat.NOONDAY);
        if (near < 1 && !Yard.bars(server)) Reborn.go(server, Beat.HALL);
        if (Reborn.at(server, Beat.HALL)) gather(world, site);
    }

    private static void gather(ServerLevel world, Site site) {
        Vec3 middle = TowerGeometry.at(site, HALL);
        // (Folded in, dropped in, let in: however the first of them got there, the way is open for the rest.)
        boolean in = world.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && !Cutscenes.showing(p) && within(NoonTower.in(site, p.position())));
        if (in && NoonTower.shut(world.getServer())) open(world, site);
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < 8; i++) spots.add(BlockPos.containing(TowerGeometry.at(site, hallMark(i))));
        // (Nor does it begin for people still standing at the open iron, near as that is to the table.)
        if (!in || NoonTower.shut(world.getServer()) || slides >= 0) return;
        if (!Gathering.here(world, "noonday", Team.Quest.NOONDAY, middle, REACH, spots, Component.translatable("reborn.heroesevolved.noonday.name"), 70,
                "The locked room at the bottom of Noonday is open, and the others are going in. Be there?")) return;
        List<ServerPlayer> round = Gathering.round(world, middle, REACH + 2);
        if (round.isEmpty() || round.stream().anyMatch(p -> Dialogue.of(p) != null) || !Team.may(world.getServer(), round, Team.Quest.NOONDAY)) return;
        play(world, site, round, false);
    }

    /** The iron slides out of the way, for good. */
    static void open(ServerLevel world, Site site) {
        if (!RebornData.get(world.getServer()).flag(NoonTower.OPEN, true)) return;
        slides = 0;
        // Whoever stood guard in there has not been standing there for a while.
        for (MeridianGuard g : guards(world, site)) if (inside(BlockPos.containing(NoonTower.in(site, g.position())))) g.discard();
        Vec3 at = TowerGeometry.at(site, new Vec3(HALL_X + 1.5, HALL_Y + 1, HALL_Z + .5));
        world.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, .6F);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.4F, .5F);
    }
    static List<MeridianGuard> guards(ServerLevel world, Site site) { return world.getEntitiesOfClass(MeridianGuard.class, NoonTower.box(site).inflate(3), g -> g.isAlive() && !g.isNoAi()); }
    private static void slide(ServerLevel world) {
        Site site = Noonday.site(world.getServer());
        if (site == null || ++slides > SLIDES * NoonIronworkBlock.WIDE) { slides = -1; return; }
        if (slides % SLIDES != 0) return;
        NoonTower.iron(new NoonTower.Brush(world, site, null), slides / SLIDES);
        Vec3 at = TowerGeometry.at(site, new Vec3(HALL_X + 1.5, HALL_Y + 1, HALL_Z + .5));
        world.playSound(null, at.x, at.y, at.z, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1, .45F + .05F * slides / SLIDES);
    }

    /** The survey man's pass in the slot, or no pass. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void touch(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof NoonIronworkBlock) || !(event.getEntity() instanceof ServerPlayer p)) return;
        Site site = Noonday.site(p.server);
        if (site == null || p.level() != NewWorld.world(p.server) || !NoonTower.iron(site, event.getPos()) || !NoonTower.shut(p.server)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() != InteractionHand.MAIN_HAND || p.isSpectator()) return;
        if (Yard.bars(p.server)) { barred(p); return; }
        if (Reborn.from(p.server, Beat.FAR) && p.getInventory().contains(s -> s.is(ModItems.SURVEY_PASS.get()))) {
            open(p.serverLevel(), site);
            p.displayClientMessage(Component.translatable("reborn.heroesevolved.noonday.pass").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        p.playNotifySound(SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, .8F, .7F);
        p.displayClientMessage(Component.translatable(Reborn.from(p.server, Beat.FAR) ? "reborn.heroesevolved.noonday.locked.power" : "reborn.heroesevolved.noonday.locked").withStyle(ChatFormatting.GOLD), true);
    }
    /** {@code p} has used a power: right in front of the lock, that opens it too (a lost pass shuts nobody out). Asked from {@code AbilityRanks.used}. */
    public static void power(ServerPlayer p) {
        if (!Reborn.from(p.server, Beat.FAR) || !NoonTower.shut(p.server) || p.level() != NewWorld.world(p.server)) return;
        Site site = Noonday.site(p.server);
        if (site == null || p.position().distanceTo(TowerGeometry.at(site, new Vec3(HALL_X + 1.5, HALL_Y, HALL_Z + .5))) >= LOCK) return;
        if (Yard.bars(p.server)) barred(p); else open(p.serverLevel(), site);
    }
    /** He has locked it himself: no pass and no power opens it while he stands in the yard ({@link Yard}). */
    private static void barred(ServerPlayer p) {
        p.playNotifySound(SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, .8F, .5F);
        p.displayClientMessage(Component.translatable("reborn.heroesevolved.yard.locked").withStyle(ChatFormatting.GOLD), true);
    }

    // ------------------------------------------------------------------
    // The film
    // ------------------------------------------------------------------

    private static void play(ServerLevel world, Site site, List<ServerPlayer> all, boolean show) {
        Scene s = scene = new Scene(world, site, show ? all.getFirst() : null);
        s.lily = show ? StoryActorEntity.spawn(world, StoryActorEntity.Role.LILY, s.at(new Vec3(18.5, FLOOR + .06, 54.5)), NoonTower.yaw(site, 90), HeroesEvolved.MOD_ID + "_shown") : NoonTower.lily(world, site);
        if (s.lily != null) s.lily.pose(StoryActorEntity.Pose.HAND_ON_GLASS);
        for (int i = 0; i < all.size(); i++) {
            ServerPlayer p = all.get(i);
            TimeIntroService.suspendPowers(p);
            LastCut.down(p);
            p.closeContainer();
            Gathering.put(p, world, s.at(hallMark(i)), s.at(TABLE).add(0, 1.4, 0));
            s.watching.put(p.getUUID(), p);
        }
        // Somebody has been reading.
        s.papers.add(Prop.lay(world, s.at(new Vec3(21.6, 2.03, 14.45)), new ItemStack(Items.WRITTEN_BOOK), .62F, NoonTower.yaw(site, 160)));
        s.papers.add(Prop.lay(world, s.at(new Vec3(18.55, 2.03, 14.7)), new ItemStack(Items.PAPER), .5F, NoonTower.yaw(site, 24)));
        s.papers.add(Prop.lay(world, s.at(new Vec3(22.4, 2.03, 14.75)), new ItemStack(Items.PAPER), .5F, NoonTower.yaw(site, 201)));
        if (!Cutscenes.on(Cutscene.HALL)) { played(s); return; }
        List<Integer> ids = all.stream().limit(16).map(ServerPlayer::getId).toList();
        GirdersPayload film = GirdersPayload.hall(world.getGameTime() + 1, site, s.lily == null ? -1 : s.lily.getId(), ids);
        for (ServerPlayer p : all) PacketDistributor.sendToPlayer(p, film);
    }

    /** One tick of it. True once it has played out, or nobody is left watching. */
    private static boolean step(Scene s) {
        s.watching.values().removeIf(p -> p.hasDisconnected() || !p.isAlive() || p.level() != s.world);
        if (s.watching.isEmpty()) return true;
        int t = ++s.t;
        for (ServerPlayer p : s.watching.values()) { p.fallDistance = 0; LastCut.down(p); }
        if (t == 2) lid(s, true);
        if (t == CASE_AT + 14) for (ServerPlayer p : s.watching.values()) p.sendSystemMessage(Component.translatable("reborn.heroesevolved.noonday.case").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        if (t == UP_AT) s.sound(TABLE, SoundEvents.BEACON_AMBIENT, 1.6F, .6F);
        if (t == HER_AT - 10) comes(s);
        if (t == READ) say(s, "Read it. Go on. We've been counting for years.");
        if (t == BURNS) say(s, "It burns your kind. It made ours. We had to know what it does to the ones we kept.");
        if (t == NOON) say(s, "Noon will tell us.");
        if (t == LEAVES && s.first != null) s.first.away();
        lamps(s, t);
        return t >= HALL_END;
    }
    private static void comes(Scene s) {
        EndbornEntity e = ModEntities.ENDBORN.get().create(s.world);
        if (e == null) return;
        e.kind(Kind.FIRST).ofScene().still();
        e.place(s.at(FIRST), NoonTower.yaw(s.site, 0));
        e.act(Act.NONE);
        s.world.addFreshEntity(e);
        s.first = e;
    }
    private static void say(Scene s, String line) { if (s.first != null) Speech.say(s.first, first(), VOICE, line, false, s.watching.values()); }
    /** Every lamp goes, one after another toward where it stood, and with the last of them all the others in the place. */
    private static void lamps(Scene s, int t) {
        if (t < DARK || t > OUT_BY) return;
        // (Remembered from the first of them: broken off half way, they are lit again by NoonTower.keep.)
        if (t == DARK && !s.show) RebornData.get(s.world.getServer()).flag(NoonTower.DARK, true);
        int due = Math.round(s.lamps.size() * (float) (t - DARK) / (OUT_BY - DARK));
        boolean any = false;
        for (; s.out < due; s.out++) any |= NoonTower.douse(s.brush, s.lamps.get(s.out));
        if (any && t % 3 == 0) s.sound(HALL, SoundEvents.LEVER_CLICK, 1.6F, .5F + .4F * (t - DARK) / (OUT_BY - DARK));
        if (t < OUT_BY) return;
        NoonTower.dark(s.brush, true);
        s.sound(HALL, SoundEvents.BEACON_DEACTIVATE, 2, .5F);
    }
    private static void lid(Scene s, boolean open) { BlockPos at = s.site.cell(20, 1, 14); if (s.world.getBlockState(at).is(Blocks.CHEST)) s.world.blockEvent(at, Blocks.CHEST, 1, open ? 1 : 0); }

    /** It has played, or been skipped by everyone, or is switched off: it is dark, and she is at the top of the tower. */
    private static void played(Scene s) {
        scene = null;
        for (ServerPlayer p : s.watching.values()) PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        if (s.first != null && !s.first.isRemoved() && !s.first.leaving()) s.first.discard();
        if (s.show) {
            s.papers.forEach(t -> { if (t != null) t.discard(); });
            if (s.lily != null) s.lily.discard();
            lid(s, false);
            s.brush.real();
            return;
        }
        if (s.lily != null) s.lily.pose(StoryActorEntity.Pose.SEALED);
        MinecraftServer server = s.world.getServer();
        // Everybody left in the middle of it: it plays again when they are back.
        if (s.watching.isEmpty() && s.t < OUT_BY && Gathering.round(s.world, TowerGeometry.at(s.site, HALL), REACH + 6).isEmpty()) {
            s.papers.forEach(t -> { if (t != null) t.discard(); });
            NoonTower.dark(s.brush, false);
            return;
        }
        // Whatever anybody has knocked out of the top of it, the room they are going to is whole.
        if (NoonTower.loaded(s.world, s.site)) s.brush.whole();
        s.brush.pod(true, false, com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.Condition.FROSTED);
        NoonTower.dark(s.brush, true);
        Reborn.go(server, Beat.RUN);
        Reborn.credit(server, Deed.CASE);
        // They have all seen the page it was open at, and the day on it.
        clock(server, Gathering.round(s.world, TowerGeometry.at(s.site, HALL), REACH + 6));
        LastRun.begin(s.world, s.site);
        NoonTower.tell(s.world, s.site);
    }

    /** The flag of {@link RebornData}: the flare's countdown was begun by the story, in here. */
    static final String CLOCK = "noonday:clock";
    /** The flare's countdown is as the story has it: begun once they have read the date, for everyone who fell; and before that, if it was the story that began it, forgotten. */
    static void clock(MinecraftServer server, List<ServerPlayer> there) {
        RebornData d = RebornData.get(server);
        if (Reborn.from(server, Beat.RUN)) {
            if (!FlareWatch.counting(server) && !FlareWatch.turned(server)) d.flag(CLOCK, true);
            // (On the run nothing is written across the screen: IronDoor does that once it is over.)
            FlareWatch.found(server, there, Reborn.cast(server).keySet(), !Reborn.at(server, Beat.RUN));
        } else if (d.flag(CLOCK)) {
            d.flag(CLOCK, false);
            FlareWatch.clear(server);
        }
    }

    // ------------------------------------------------------------------ the console

    static String skip(MinecraftServer server) {
        ServerLevel world = NewWorld.world(server);
        Site site = Noonday.site(server);
        if (site == null) return "There is no Noonday near this town.";
        if (scene != null && !scene.show) { Scene s = scene; s.t = HALL_END; played(s); return "The film is over: every lamp is out, and she is at the top of the tower."; }
        if (!Reborn.from(server, Beat.FAR) || !Reborn.beat(server).before(Beat.RUN)) return "The story isn't at Noonday's locked hall.";
        if (Yard.bars(server)) return Yard.skip(server);
        if (NoonTower.shut(server)) { open(world, site); return "The iron across the stair to the hall slides open."; }
        return "The hall is open. The film starts once they are all in it.";
    }
    static void stop() {
        Scene s = scene;
        if (s == null || s.show) return;
        s.watching.values().forEach(p -> PacketDistributor.sendToPlayer(p, GirdersPayload.STOP));
        scene = null;
        if (s.first != null) s.first.discard();
        s.papers.forEach(t -> { if (t != null) t.discard(); });
        if (s.lily != null) s.lily.pose(StoryActorEntity.Pose.SEALED);
    }

    /** The film for one player: nobody else's lamps go out. */
    public static final class Showing implements Rehearsal {
        private @Nullable Scene s;
        @Override public @Nullable String refuses(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            return site == null ? "there is no Noonday near a first town here" : scene != null || LastRun.running() || IronDoor.playing() ? "the story is in there now" : null;
        }
        @Override public BlockPos where(ServerPlayer p) { return BlockPos.containing(TowerGeometry.at(Noonday.site(p.server), hallMark(0))); }
        @Override public void set(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            if (site != null) Cutscenes.place(p, NewWorld.world(p.server), TowerGeometry.at(site, hallMark(0)), NoonTower.yaw(site, 150), 20);
        }
        @Override public boolean ready(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            ServerLevel world = NewWorld.world(p.server);
            return site != null && NoonTower.loaded(world, site) && world.isPositionEntityTicking(BlockPos.containing(TowerGeometry.at(site, FIRST))) && world.isPositionEntityTicking(site.cell(18, 33, 54));
        }
        @Override public void begin(ServerPlayer p) {
            Site site = Noonday.site(p.server);
            if (site == null) return;
            play(NewWorld.world(p.server), site, List.of(p), true);
            s = scene;
            if (s != null) s.brush.pod(true, false, com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.Condition.FROSTED);
        }
        @Override public boolean tick(ServerPlayer p, int t) { return s == null || scene != s || step(s); }
        @Override public void end(ServerPlayer p) {
            if (s != null && scene == s) played(s);
            s = null;
            PacketDistributor.sendToPlayer(p, GirdersPayload.STOP);
        }
    }

    /** Nothing at all hurts whoever is watching. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void harm(LivingIncomingDamageEvent event) {
        if (scene != null && event.getEntity() instanceof ServerPlayer p && watching(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) event.setCanceled(true);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { scene = null; slides = -1; }
}
