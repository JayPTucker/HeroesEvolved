package com.jayptucker.heroesevolved.admin;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.admin.AdminLayout.Line;
import com.jayptucker.heroesevolved.admin.AdminLayout.Side;
import com.jayptucker.heroesevolved.admin.AdminLayout.Stop;
import com.jayptucker.heroesevolved.asylum.Asylum;
import com.jayptucker.heroesevolved.capture.Cuffs;
import com.jayptucker.heroesevolved.capture.Downed;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.cutscene.Cutscenes;
import com.jayptucker.heroesevolved.data.EclipseSavedData;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndBattle;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.Reckoning;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.EndIsland;
import com.jayptucker.heroesevolved.endgame.hole.Inrush;
import com.jayptucker.heroesevolved.endportal.Plunge;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.item.Relics;
import com.jayptucker.heroesevolved.newpower.Choices;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.newworld.Crossing;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.LandingAhead;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldAdmin;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.nights.NightsAdmin;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.RebornAdmin;
import com.jayptucker.heroesevolved.reborn.Stages;
import com.jayptucker.heroesevolved.story.bunker.BunkerService;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.EndArrival;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.CollectionArena;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.story.sylar.SylarDrain;
import com.jayptucker.heroesevolved.story.sylar.SylarDuel;
import com.jayptucker.heroesevolved.story.sylar.SylarSightings;
import com.jayptucker.heroesevolved.story.sylar.SylarStalk;
import com.jayptucker.heroesevolved.story.sylar.SylarUltimatum;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.time.wayback.WayBackButterfly;
import com.jayptucker.heroesevolved.time.wayback.WayBackWake;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.turning.NoonFight;
import com.jayptucker.heroesevolved.turning.TurningCommands;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.wither.RiftWitherEntity;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * "Go to here" that takes people there: the story is put at a line ({@link AdminStory}'s changes), and then whoever goes is
 * stood where it happens, fit for it, with its scene or its fight begun, on to the {@link Stop} that was asked for.
 *
 * <p>From anywhere to anywhere: a brand new world to the last cut, the new world back to the evening before the blast. Most
 * of it can't be done in one tick (a city is built, a town is chosen, a film has to begin before it can be moved on), so a
 * jump is a list of {@link Step}s, one after another. Each is tried again until it is so. <b>One that never is ends the
 * jump and says why</b>: nothing here waits for ever, and nothing is claimed that hasn't happened.</p>
 *
 * <p>Nothing of the story is played here: a step asks the same calls the console's own buttons do.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class AdminJump {
    private AdminJump() {}

    /** How often a step that isn't so yet is tried again, in ticks. */
    private static final int AGAIN = 10;

    /** @param attempt null once it is so, or why it isn't yet */
    private record Step(String says, int seconds, Supplier<@Nullable String> attempt) {}

    private static final class Jump {
        final MinecraftServer server;
        final @Nullable UUID admin;
        final Line line;
        final Stop stop;
        /** Whoever goes, the selected player first. Kept as they are: a fake player's connection is in no list. */
        final List<ServerPlayer> kept;
        final Deque<Step> steps = new ArrayDeque<>();
        int age;
        /** They are out of wherever they were ({@link #stand}). */
        boolean stood;
        String last = "";

        Jump(MinecraftServer server, @Nullable UUID admin, Line line, Stop stop, List<ServerPlayer> who) { this.server = server; this.admin = admin; this.line = line; this.stop = stop; this.kept = new ArrayList<>(who); }

        /** Those of them who are here now, as they are now (a respawn makes another of them). */
        List<ServerPlayer> who() {
            List<ServerPlayer> out = new ArrayList<>();
            for (ServerPlayer p : kept) {
                ServerPlayer now = server.getPlayerList().getPlayer(p.getUUID());
                if (now != null) out.add(now); else if (!p.hasDisconnected()) out.add(p);
            }
            return out;
        }
        ServerPlayer lead() { return who().getFirst(); }
        boolean led() { List<ServerPlayer> who = who(); return !who.isEmpty() && who.getFirst().getUUID().equals(kept.getFirst().getUUID()); }
        String where() { return AdminJump.where(line, stop); }
    }

    private static @Nullable Jump jump;

    // ------------------------------------------------------------------
    // Asking, going, stopping
    // ------------------------------------------------------------------

    static String where(Line line, Stop stop) { return line.title() + (stop.id().isEmpty() ? "" : ": " + stop.title()); }
    /** Where somebody is being taken now, and what is being done about it; "" if nobody is. */
    static String going() { Jump j = jump; return j == null ? "" : j.where() + (j.steps.isEmpty() ? "" : ". " + j.steps.peekFirst().says() + "."); }
    static boolean busy() { return jump != null; }

    /** Why nobody can be taken to {@code line} now, or null. */
    static @Nullable String refuses(MinecraftServer server, @Nullable ServerPlayer lead, Line line) {
        if (lead == null) return "Select a player who is online: somebody has to be taken there.";
        if (jump != null) return "Somebody is on the way to \"" + jump.where() + "\" now. Stop that first.";
        if (line.id().equals("lastday") && !PrologueService.lives(lead)) return "The Last Day can't be lived on this server (the bunker or the Last Day is switched off in its config).";
        if (!old(line)) {
            ServerLevel world = NewWorld.world(server);
            if (world == null) return "This server has no new world.";
            // (Not chosen yet in a world nobody has crossed in: the jump has that done.)
            if (!RebornAdmin.can(server) && NewWorldData.get(server).any()) return RebornAdmin.status(server);
        }
        return null;
    }
    /** Sylar takes the charge out of their armor: only for somebody who wears any. */
    private static boolean charge(Line line, Stop stop) { return line.id().equals("reveal") && stop.id().equals("charge"); }
    static boolean old(Line line) { return AdminLayout.lines(Side.OLD).contains(line); }

    /** What happens to whoever goes, for the menu to read out before it is done. The story's own changes are {@link AdminStory}'s. */
    static List<String> says(MinecraftServer server, ServerPlayer lead, Line line, Stop stop) {
        List<String> out = new ArrayList<>();
        String name = lead.getGameProfile().getName();
        out.add(stop.tip());
        String running = AdminStory.running(server, lead);
        if (running != null) out.add(running + " It is called off.");
        if (old(line)) {
            if (NewWorldData.get(server).any() && NewWorld.crossed(lead)) out.add("Their crossing is undone: they are back in the old world with the power, Mastery and ender chest they left, and without the new world's power.");
            int from = level(line), level = PlayerProgressionService.getPowerLevel(lead);
            if (level < from) out.add("Power Level " + from + " for whoever is under it (" + name + " is Level " + level + ").");
            if (!awake(lead)) out.add(asleep(lead) != null ? "Their sleeping power wakes, without its scene." : "Whoever has no power is given one" + (holder(line) ? ", Space-Time first if nobody has it." : " nobody else has."));
            if (sworded(line)) {
                List<ServerPlayer> here = server.getPlayerList().getPlayers();
                boolean has = here.stream().anyMatch(q -> TimeCrack.carries(q) || q.getInventory().contains(com.jayptucker.heroesevolved.worldwalking.Hilt::is));
                boolean found = !Relics.available(server, Relics.Relic.HIRO_SWORD);
                if (!has && !found) out.add("Whoever has Space-Time gets Hiro's sword.");
                if (!has && found && line.number() >= 12) out.add("Hiro's sword has been found in this world, and nobody here carries it, so it can't break in the last cut: another sword does, or none.");
            }
            if (line.id().equals("eclipse") && stop.id().isEmpty() && !EclipseSavedData.get(server.overworld()).neverEclipsed()) out.add("This world has had its first Eclipse, and that can't be taken back: this is another one.");
        } else {
            if (!NewWorld.crossed(lead) && !line.id().equals("crossing")) out.add("Whoever hasn't crossed is set down in the new world: their old power, its Mastery and their ender chest stay behind, but nothing they carry burns.");
            if (line.number() > 0) {
                out.add("Whoever has no power is given one of the new ones" + (line.number() > 4 ? ", awake." : "."));
                List<ResourceLocation> lacks = Stages.lacks(server, line.number());
                if (!lacks.isEmpty() && !Stages.anyone(server))
                    out.add("Nobody here has " + Reborn.names(lacks.stream().map(Choices::label).toList()) + ", which this part takes. If that is still so, \"Let anyone past without the team\" is switched on, and stays on.");
            }
        }
        if (charge(line, stop) && !EndBattle.wearsPower(lead)) out.add("Somebody going has to wear armor that runs on power, and " + name + " wears none.");
        out.add("They are healed, fed and rested, in Survival, with every life back and their powered armor charged. Whoever is dead comes back first. Their things stay with them.");
        return out;
    }

    /** Takes {@code who} (the selected player first) to {@code stop} of {@code line}. What it says goes back to the admin; how it ends is told to them. */
    static String begin(MinecraftServer server, @Nullable ServerPlayer admin, List<ServerPlayer> who, Line line, Stop stop) {
        String no = refuses(server, who.isEmpty() ? null : who.getFirst(), line);
        if (no != null) return no;
        if (charge(line, stop) && who.stream().noneMatch(EndBattle::wearsPower)) return "Nobody going wears armor that runs on power, so he has nothing to take: put some on first.";
        Jump j = new Jump(server, admin == null ? null : admin.getUUID(), line, stop, who);
        plan(j);
        jump = j;
        return "Taking " + Reborn.names(who.stream().map(p -> p.getGameProfile().getName()).toList()) + " to " + j.where() + ".";
    }

    /** Stops where it has got to: what it has done stays done. */
    static String stop() {
        Jump j = jump;
        jump = null;
        return j == null ? "Nobody is being taken anywhere." : "Stopped on the way to " + j.where() + ". What was done already stays done.";
    }

    /**
     * Whether people are being taken out of wherever they are, and stand nowhere else yet. The chapter's scenes begin by themselves
     * once everyone is in their place, and what has just been called off would only begin again ({@code reborn/Gathering}).
     */
    public static boolean leaving() { return jump != null && !jump.stood; }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { jump = null; }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        Jump j = jump;
        if (j == null || j.server != event.getServer()) return;
        if (!j.led()) { over(j, "Stopped on the way to " + j.where() + ": the player who was going has left.", false); return; }
        Step step = j.steps.peekFirst();
        if (step == null) { over(j, "There: " + j.where() + ".", true); return; }
        if (j.age % 20 == 0) { ServerPlayer to = admin(j); if (to != null) to.displayClientMessage(Component.literal(step.says() + "…").withStyle(ChatFormatting.GRAY), true); }
        // Whoever is dead, now or on the way (a boss doesn't wait), comes back first: nothing can be done with a death screen up.
        for (ServerPlayer p : j.who()) if (!p.isAlive() || p.wonGame) rise(j, p);
        if (j.age++ % AGAIN != 0) return;
        String why;
        try { why = step.attempt().get(); }
        catch (RuntimeException e) {
            HeroesEvolved.LOGGER.error("Going to {} failed at \"{}\"", j.where(), step.says(), e);
            over(j, "Couldn't get to " + j.where() + ": something went wrong at \"" + step.says() + "\" (it is in the server's log).", false);
            return;
        }
        // (A step may have been the end of it: a stop, or the server going down.)
        if (jump != j) return;
        if (why == null) { j.steps.pollFirst(); j.age = 0; j.last = ""; }
        else {
            j.last = why;
            if (j.age > step.seconds() * 20) over(j, "Couldn't get to " + j.where() + ". It got as far as \"" + step.says() + "\": " + why, false);
        }
    }

    /** Nobody on the way is hurt: a guard, a boss or a fall would have them dead, and back at their bed, before it begins. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingIncomingDamageEvent event) {
        Jump j = jump;
        if (j != null && event.getEntity() instanceof ServerPlayer p && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && j.kept.stream().anyMatch(kept -> kept.getUUID().equals(p.getUUID()))) event.setCanceled(true);
    }

    private static @Nullable ServerPlayer admin(Jump j) { return j.admin == null ? null : j.server.getPlayerList().getPlayer(j.admin); }
    private static void over(Jump j, String said, boolean well) {
        jump = null;
        last = said;
        // (Land made for somebody who isn't coming down on it after all.)
        if (!well) for (ServerPlayer p : j.kept) if (!NewWorld.crossed(p)) LandingAhead.done(p.getUUID());
        HeroesEvolved.LOGGER.info("[Admin] {}", said);
        ServerPlayer to = admin(j);
        if (to != null) to.sendSystemMessage(Component.literal(said).withStyle(well ? ChatFormatting.GREEN : ChatFormatting.RED));
    }
    private static String last = "";
    /** How the last one ended (tests). */
    static String last() { return last; }

    // ------------------------------------------------------------------
    // The way there
    // ------------------------------------------------------------------

    /** Done once, at once. */
    private static Step now(String says, Runnable does) { return new Step(says, 5, () -> { does.run(); return null; }); }
    /** {@code go} is asked for it until it is {@code so}; what it answers is why it isn't. */
    private static Step until(String says, int seconds, BooleanSupplier so, Supplier<@Nullable String> go) {
        return new Step(says, seconds, () -> {
            if (so.getAsBoolean()) return null;
            String said = go.get();
            return so.getAsBoolean() ? null : said == null ? "it hasn't happened yet." : said;
        });
    }
    /** Waited for: it comes by itself. */
    private static Step comes(String says, int seconds, BooleanSupplier so, String why) { return new Step(says, seconds, () -> so.getAsBoolean() ? null : why); }

    /** What would be done to take {@code who} there, without doing any of it (tests). */
    static List<String> way(MinecraftServer server, List<ServerPlayer> who, Line line, Stop stop) {
        Jump j = new Jump(server, null, line, stop, who);
        plan(j);
        return j.steps.stream().map(Step::says).toList();
    }

    private static void plan(Jump j) {
        MinecraftServer server = j.server;
        boolean old = old(j.line);
        List<Step> to = new ArrayList<>();
        // (First: the dead have been brought back by now, and nothing below can move somebody the Asylum or the Company holds.)
        to.add(now("Getting them on their feet", () -> j.who().forEach(AdminJump::free)));
        to.add(now("Calling off whatever is running", () -> callOff(j)));
        to.add(new Step("Letting it all end", 30, () -> !LastCut.scene().isEmpty() ? "Sylar is dying in the End." : j.who().stream().map(p -> AdminStory.running(server, p)).filter(java.util.Objects::nonNull).findFirst().orElse(null)));
        // (A Last Day that was called off has woken them in the bunker.)
        to.add(now("Letting it all end", () -> j.who().forEach(BunkerService::cutShort)));
        if (old) old(j, to); else fresh(j, to);
        // (Not taken for granted: a scene that was still going has kept somebody where they were.)
        to.add(comes("Everyone is there", 15, () -> j.who().stream().allMatch(p -> there(p, j.line, j.stop)), "somebody was kept where they were."));
        j.steps.addAll(to);
    }

    /** Whether {@code p} is in the world {@code stop} is in. (The past, the portal and the bunker have been waited for by name.) */
    private static boolean there(ServerPlayer p, Line line, Stop stop) {
        if (!old(line)) return line.id().equals("crossing") ? NewWorld.crossed(p) : NewWorld.is(p.level());
        return switch (line.id()) {
            case "lastday", "wayback", "wither", "portal" -> true;
            case "eclipse" -> stop.id().equals("vision") || p.level().dimension() == Level.OVERWORLD;
            case "seal", "reveal", "hole" -> p.level().dimension() == Level.END || BlackHole.held(p);
            default -> p.level().dimension() == Level.OVERWORLD;
        };
    }

    /** {@code p} comes back from the dead (or from the credits) as their own button has them do: what a death in a great fight keeps, it keeps. */
    private static void rise(Jump j, ServerPlayer p) {
        boolean won = p.wonGame;
        ServerPlayer back = j.server.getPlayerList().respawn(p, won, won ? Entity.RemovalReason.CHANGED_DIMENSION : Entity.RemovalReason.KILLED);
        // (Their connection has to be told, as the game's own button does it, or it goes on moving the body that died.)
        p.connection.player = back;
        back.wonGame = false;
        j.kept.replaceAll(kept -> kept.getUUID().equals(back.getUUID()) ? back : kept);
        HeroesEvolved.LOGGER.info("[Admin] {} is brought back to go to {}", back.getGameProfile().getName(), j.where());
    }

    /** Out of whatever holds {@code p} and nobody else: the ground, the Company's cuffs, the Asylum. */
    private static void free(ServerPlayer p) {
        Dialogue.quit(p);
        Downed.end(p);
        Cuffs.release(p, false);
        Asylum.release(p, false);
    }

    private static void callOff(Jump j) {
        MinecraftServer server = j.server;
        Cutscenes.stopAll();
        for (ServerPlayer p : j.who()) if (PrologueService.isMember(p) || PrologueService.isWaiting(p)) PrologueService.skip(p);
        // (Somebody else's Last Day goes on without them; the story can't be moved under it, and says so if it is still running.)
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) if (PrologueService.isMember(p)) PrologueService.skip(p);
        TimeIntroService.cancelVision(server);
        if (WayBack.running()) WayBack.cancel(server);
        SylarStalk.cancel(server);
        if (CollectionArena.open()) AdminEvents.cancel(server, j.lead(), "sylar");
        if (WitherArena.busy(server)) AdminEvents.cancel(server, j.lead(), "wither");
        Plunge.clear();
        // His death's film goes on after the fight is over, and nobody in it can be taken out of the End; nor can whoever the hole has.
        if (EndBattle.active() || !LastCut.scene().isEmpty()) {
            EndBattle.reset(server, true);
            AdminStory.dismiss(server);
        }
        LastCut.forget();
        Reckoning.abort();
        Inrush.forget();
        // (Whoever it is still pulling in would be taken wherever they were put.)
        if (BlackHole.pulling(server)) BlackHole.reset(server); else BlackHole.releaseAll(server);
        // (With anybody who can fight still on its island, the End's fight begins again by itself at the next tick.)
        List<ServerPlayer> who = j.who();
        for (int i = 0; i < who.size(); i++) if (who.get(i).level().dimension() == Level.END) outside(who.get(i), i);
        TurningCommands.stop();
        Stages.still(server);
        Landfall.endAll();
        if (EclipseService.end(server)) HeroesEvolved.LOGGER.info("[Admin] An Eclipse was ended to go to {}", j.where());
    }

    /** The story's record put at {@code line}: everything for the selected player and the world, and each of the others' own part of it. */
    private static void record(Jump j, Line line) {
        List<ServerPlayer> who = j.who();
        for (int i = 0; i < who.size(); i++)
            for (AdminStory.Change change : AdminStory.changes(j.server, who.get(i), line))
                if (change.does() != null && (i == 0 || change.own())) change.does().run();
    }

    /** Fit for it. */
    private static void fit(ServerPlayer p) {
        if (p.isSpectator() || p.isCreative()) p.setGameMode(GameType.SURVIVAL);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        p.getFoodData().setSaturation(20);
        p.clearFire();
        p.setTicksFrozen(0);
        p.removeAllEffects();
        BossLives.restore(p);
        AdminService.refill(p);
        EndBattle.recharge(p);
    }

    // ------------------------------------------------------------------
    // The old world
    // ------------------------------------------------------------------

    /** The Power Level {@code line} takes, by the same settings it does. */
    private static int level(Line line) {
        return switch (line.number()) {
            case 3 -> SylarStalk.gate(1);
            case 4 -> SylarDrain.to() + 1;
            case 5 -> SylarStalk.gate(3);
            case 6, 7, 8, 9, 10, 11 -> SylarStalk.gate(4);
            case 12, 13, 14, 15 -> Math.max(EndGeometry.MIN_LEVEL, SylarStalk.gate(4));
            default -> 1;
        };
    }
    /** Whether it is told about whoever has Space-Time. */
    private static boolean holder(Line line) { return line.number() == 7 || line.number() >= 12; }
    /** Whether Hiro's sword is still whole in it, and somebody's: up to the last cut, which breaks it. */
    private static boolean sworded(Line line) { return holder(line) && line.number() <= 14; }
    private static boolean awake(ServerPlayer p) { return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked()).isPresent(); }
    private static @Nullable ResourceLocation asleep(ServerPlayer p) { return PlayerAbilityService.getData(p).assignedPower().filter(e -> !e.getValue().isUnlocked()).map(java.util.Map.Entry::getKey).orElse(null); }

    /** Its scene has been seen: it wakes, or comes, without a word. */
    private static void seen(ServerPlayer p, ResourceLocation power) {
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        if (power.equals(ModAbilities.TIME_MANIPULATION_ID)) p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
    }

    /** {@code p} has a power, awake, at the Level {@code line} takes. */
    private static void power(ServerPlayer p, Line line) {
        ResourceLocation sleeps = asleep(p);
        if (sleeps != null) { seen(p, sleeps); PlayerAbilityService.unlockAbility(p, sleeps); }
        if (!awake(p)) {
            ResourceLocation time = ModAbilities.TIME_MANIPULATION_ID;
            List<ResourceLocation> free = new ArrayList<>(AbilityRegistry.ABILITIES.keySet().stream().filter(ModAbilities::rollable).filter(id -> PlayerAbilityService.availableTo(p, id)).sorted().toList());
            boolean holds = holder(line) && PlayerAbilityService.availableTo(p, time);
            ResourceLocation power = holds ? time : free.isEmpty() ? null : free.get(p.getRandom().nextInt(free.size()));
            if (power != null) {
                seen(p, power);
                PlayerAbilityService.replaceWithAbility(p, power);
            }
        }
        if (PlayerProgressionService.getPowerLevel(p) < level(line)) PlayerProgressionService.setPowerLevel(p, level(line));
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
    }

    /**
     * Hiro's sword is whole, and carried: the one that broke, or this world's own if it is still to be found, for whoever
     * has Space-Time. (Gone back to, the last cut found only its shards: nobody ran him through, and nothing broke.)
     */
    static void sword(MinecraftServer server, List<ServerPlayer> who) {
        if (who.stream().anyMatch(TimeCrack::carries)) return;
        for (ServerPlayer p : who) if (TimeCrack.whole(p) && TimeCrack.carries(p)) return;
        ServerPlayer holder = who.stream().filter(SpaceTimeService::awakened).findFirst().orElse(null);
        ItemStack sword = holder == null ? null : Relics.mint(server, Relics.Relic.HIRO_SWORD, "the console");
        if (sword != null && !holder.getInventory().add(sword)) holder.drop(sword, false);
    }

    /** {@code p} is out in the open in the Overworld: where they are, or at its spawn. */
    private static void outside(ServerPlayer p, int i) {
        ServerLevel level = p.getServer().overworld();
        if (p.level() == level && level.canSeeSky(p.blockPosition()) && level.getFluidState(p.blockPosition()).isEmpty()) return;
        BlockPos spawn = level.getSharedSpawnPos().offset(i % 3 * 2 - 2, 0, i / 3 * 2);
        level.getChunk(spawn);
        Cutscenes.place(p, level, NewWorld.ground(level, spawn), p.getYRot(), 0);
    }

    private static void old(Jump j, List<Step> to) {
        MinecraftServer server = j.server;
        String id = j.line.id(), stop = j.stop.id();
        to.add(now("Undoing their crossing", () -> {
            for (ServerPlayer p : j.who()) if (NewWorld.crossed(p)) NewWorldAdmin.undo(p);
            // With nobody left in it, the new world's story hasn't begun.
            if (!NewWorldData.get(server).any() && RebornAdmin.can(server)) AdminStory.forget(server);
        }));
        boolean day = id.equals("lastday");
        if (!day) to.add(now("Putting them above ground", () -> { List<ServerPlayer> who = j.who(); for (int i = 0; i < who.size(); i++) outside(who.get(i), i); }));
        // (He changes on the ground where his Dragon fell: that one is killed for it.)
        boolean changes = id.equals("reveal") && stop.isEmpty();
        // (Waking in the bunker is all that is left of the Last Day for whoever has lived it.)
        to.add(now("Putting the story there", () -> record(j, changes ? AdminLayout.line("seal") : j.line)));
        if (!day) to.add(now("Getting them ready", () -> { j.who().forEach(p -> { power(p, j.line); fit(p); }); if (sworded(j.line)) sword(server, j.who()); }));
        switch (id) {
            case "lastday" -> lastDay(j, to, stop);
            case "eclipse" -> {
                if (stop.equals("vision")) to.add(until("The vision", 90, () -> TimeIntroService.isVisiting(j.lead()), () -> { TimeIntroService.replay(j.lead(), j.who()); return "Odessa's city is still being built, or they are in another scene."; }));
                else {
                    to.add(now("Making it day", () -> { ServerLevel world = server.overworld(); long now = world.getDayTime(), hour = Math.floorMod(now, 24_000L); if (hour > 9_000) world.setDayTime(now - hour + 24_000 + 5_000); }));
                    to.add(new Step(j.stop.title(), 20, () -> (stop.isEmpty() ? EclipseService.start(server) : EclipseService.beginTotality(server)) ? null : "An Eclipse is over the world already."));
                }
            }
            case "watched" -> to.add(until("His first sighting", 40, SylarSightings::running, () -> SylarStalk.next(j.lead())));
            case "drain" -> to.add(until("He comes", 40, SylarDrain::running, () -> SylarDrain.begin(j.lead(), true)));
            case "ultimatum" -> ultimatum(j, to);
            case "duel" -> {
                to.add(until("He walks out", 40, SylarDuel::running, () -> SylarStalk.duel(j.lead())));
                if (!stop.isEmpty()) to.add(until("Past the talk", 20, () -> SylarDuel.running() && !SylarDuel.talking(), () -> { SylarDuel.skipTalk(); return "they are still talking."; }));
                if (stop.equals("yields")) to.add(now("He yields", () -> SylarDuel.woundTo(.05F)));
            }
            case "wayback" -> wayBack(j, to, stop);
            case "peter" -> to.add(new Step("He comes home", 30, () -> PeterHome.arrive(server, j.lead(), j.who().stream().map(ServerPlayer::getUUID).toList()) != null ? null : "there is no room for him beside " + j.lead().getGameProfile().getName() + "."));
            case "wither" -> wither(j, to, stop);
            case "portal" -> to.add(until("The portal opens", 20, Plunge::running, () -> { together(j); return Plunge.here(j.lead()); }));
            case "seal", "reveal" -> end(j, to, id, stop);
            case "hole" -> {
                if (stop.isEmpty()) { to.add(new Step("The End's island", 90, () -> EndIsland.whole(server))); to.add(now("Onto the island", () -> arena(j)));
                    // (One that was asleep in the island's saved ground wakes with it.)
                    to.add(pause("The island", 1)); to.add(now("No Dragon", () -> { if (!EndBattle.active()) AdminStory.noDragon(server); })); }
                else to.add(until("It takes them", 30, () -> j.who().stream().allMatch(BlackHole::held), () -> { for (ServerPlayer p : j.who()) if (!BlackHole.held(p)) BlackHole.takeNow(p); return "it hasn't got them all."; }));
            }
            case "call", "claire" -> { /* The story's own changes: her call comes, and she comes home. */ }
            default -> throw new IllegalArgumentException("No way to " + id);
        }
    }

    /** Everyone going, beside the first of them. */
    private static void together(Jump j) {
        ServerPlayer lead = j.lead();
        for (ServerPlayer p : j.who()) if (p != lead && (p.level() != lead.level() || p.distanceToSqr(lead) > 16)) Cutscenes.place(p, lead.serverLevel(), lead.position(), lead.getYRot(), 0);
    }

    private static void lastDay(Jump j, List<Step> to, String stop) {
        MinecraftServer server = j.server;
        if (stop.equals("bunker")) {
            to.add(now("Waking them in the bunker", () -> { for (ServerPlayer p : j.who()) if (PrologueService.isMember(p) || PrologueService.isWaiting(p)) PrologueService.skip(p); }));
            to.add(comes("In their pods", 20, () -> j.who().stream().allMatch(BunkerService::isAwakening), "they aren't in their pods."));
            return;
        }
        to.add(comes("Building Odessa", 300, () -> PrologueService.running() && PrologueService.isMember(j.lead()), "the city is still being built."));
        if (!stop.isEmpty()) {
            // (A moment in it first: their own game has the city to load, behind the card about the music, which stays up for eight seconds.)
            to.add(pause("They are there", 9));
            to.add(new Step(j.stop.title(), 60, () -> (stop.equals("pods") ? PrologueService.toPods(server) == PrologueService.PodJump.JUMPED
                    : stop.equals("finale") ? PrologueService.skipTo(server, stop, 0) : PrologueService.showMoment(server, stop)) ? null : "the day can't be moved on yet."));
        }
    }
    private static Step pause(String says, int seconds) {
        int[] tries = {0};
        return new Step(says, seconds + 5, () -> tries[0]++ * AGAIN >= seconds * 20 ? null : "a moment.");
    }

    private static void ultimatum(Jump j, List<Step> to) {
        boolean[] moved = {false};
        to.add(until("His Ultimatum", 60, SylarUltimatum::running, () -> {
            ServerPlayer p = j.lead();
            String said = SylarStalk.show(p, SylarStalk.Kind.ULTIMATUM);
            if (SylarUltimatum.running() || moved[0]) return said;
            moved[0] = true;
            // Near enough to a village for it, and not in it.
            BlockPos village = VillageIncidents.find(p.serverLevel(), p.blockPosition(), 4_000, p.getRandom());
            if (village == null) return "there is no village within reach in this world.";
            double a = p.getRandom().nextDouble() * Math.PI * 2, d = SylarUltimatum.NEAR * 1.5;
            BlockPos at = BlockPos.containing(village.getX() + Math.cos(a) * d, 0, village.getZ() + Math.sin(a) * d);
            p.serverLevel().getChunk(at);
            Cutscenes.place(p, p.serverLevel(), NewWorld.ground(p.serverLevel(), at), p.getYRot(), 0);
            together(j);
            return said;
        }));
    }

    private static void wayBack(Jump j, List<Step> to, String stop) {
        MinecraftServer server = j.server;
        String[] no = {null};
        to.add(until("Into the stopped second", 300, () -> WayBack.stage() == WayBack.Stage.THERE, () -> { if (WayBack.stage() == null) no[0] = WayBack.begin(j.lead(), true); return no[0] == null ? "they are still being gathered." : no[0]; }));
        if (stop.isEmpty()) return;
        // (Its beats are moved on one at a time, as the console's Next beat does; a real player's game needs a moment to load the city.)
        to.add(pause("They are there", 3));
        if (stop.equals("wake")) { to.add(until("He wakes", 90, () -> WayBackWake.running() || FrozenCityFight.running(), () -> WayBack.next(server))); return; }
        to.add(until("Sylar's fight", 120, FrozenCityFight::running, () -> WayBack.next(server)));
        int phase = stop.equals("two") ? 2 : stop.equals("three") ? 3 : 1;
        if (phase > 1) to.add(until(j.stop.title(), 60, () -> FrozenCityFight.phase() >= phase, FrozenCityFight::nextPhase));
        if (stop.equals("beaten")) to.add(until("He is beaten", 60, () -> !FrozenCityFight.running() || WayBackButterfly.running(), FrozenCityFight::pinNow));
    }

    private static void wither(Jump j, List<Step> to, String stop) {
        MinecraftServer server = j.server;
        to.add(until("The breach", 60, () -> WitherArena.busy(server) && WitherArena.ready(), () -> {
            ServerPlayer p = j.lead();
            if (!WitherArena.busy(server)) WitherArena.openForSignal(p.serverLevel(), p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(6)), p.getYRot());
            return "its breach isn't open yet.";
        }));
        to.add(until("Into the Ossuary", 60, () -> j.who().stream().allMatch(WitherArena::inside), () -> { for (ServerPlayer p : j.who()) if (!WitherArena.inside(p)) WitherArena.enter(p); return "it hasn't let them all in."; }));
        if (stop.isEmpty()) return;
        to.add(comes("The Wither", 90, () -> WitherArena.boss() != null && (WitherArena.boss().fighting() || WitherArena.boss().speaking()), "it hasn't come yet."));
        to.add(until("Past what it says", 30, () -> fighting() && !WitherArena.boss().speaking(), () -> WitherArena.operatorStart(j.lead(), 5)));
        int phase = stop.equals("two") ? 2 : 3;
        if (!stop.equals("death")) to.add(until(j.stop.title(), 60, () -> fighting() && WitherArena.boss().phase() >= phase, () -> WitherArena.operatorStart(j.lead(), 2)));
        else to.add(until("Its star collapses", 30, () -> !fighting(), () -> WitherArena.operatorStart(j.lead(), 3)));
    }
    private static boolean fighting() { RiftWitherEntity boss = WitherArena.boss(); return boss != null && boss.fighting(); }

    /** Everyone going, on the End's main island, where the console's own start puts them. */
    private static void arena(Jump j) {
        ServerLevel end = j.server.getLevel(Level.END);
        if (end == null) return;
        for (ChunkPos c : ChunkPos.rangeClosed(new ChunkPos(0, 0), 3).toList()) end.getChunk(c.x, c.z);
        // (Its ground is steps and hollows: wherever least of it stands between them and the middle.)
        double best = 0, least = Double.MAX_VALUE;
        for (int i = 0; i < 24; i++) {
            double turn = Math.PI / 12 * i, eye = ground(end, turn, 28, 0) + 1.6, worst = 0;
            for (int side = -2; side <= 2; side += 2) for (int r = 8; r < 28; r++) worst = Math.max(worst, ground(end, turn, r, side) + 1 - eye);
            // (Not down in a hole either, nor up on what somebody built.)
            worst += Math.abs(ground(end, turn, 28, 0) - ground(end, turn, 18, 0)) * .2;
            if (worst < least - .01) { least = worst; best = turn; }
        }
        Vec3 hole = BlackHole.open(j.server) ? com.jayptucker.heroesevolved.endgame.hole.HoleData.get(j.server).at() : null;
        List<ServerPlayer> who = j.who();
        for (int i = 0; i < who.size(); i++) {
            double r = 28 + i / 3 * 2, side = new double[] {0, 2, -2}[i % 3];
            Vec3 at = new Vec3(Math.cos(best) * r - Math.sin(best) * side, ground(end, best, r, side), Math.sin(best) * r + Math.cos(best) * side);
            Vec3 look = (hole == null ? new Vec3(0, at.y + 1.6, 0) : hole).subtract(at.add(0, 1.6, 0));
            EndBattle.place(who.get(i), end, at, (float) Math.toDegrees(Math.atan2(-look.x, look.z)),
                    (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())) * .7F);
        }
    }
    /** How high the island is {@code r} from its middle, that way round, {@code side} to one side. */
    private static double ground(ServerLevel end, double turn, double r, double side) {
        return EndGeometry.waveHeight(end, Math.cos(turn) * r - Math.sin(turn) * side, Math.sin(turn) * r + Math.cos(turn) * side, 65);
    }
    /** A few steps in front of Sylar, on the side they were: from where the island's fights begin, what he does standing still is too small to see. */
    private static void before(Jump j) {
        ServerLevel end = j.server.getLevel(Level.END);
        var him = EndBattle.current() == null ? null : EndBattle.current().sylar;
        if (end == null || him == null) return;
        List<ServerPlayer> who = j.who();
        Vec3 out = who.getFirst().position().subtract(him.position()).multiply(1, 0, 1);
        out = out.lengthSqr() < 1 ? new Vec3(0, 0, 1) : out.normalize();
        for (int i = 0; i < who.size(); i++) {
            double r = 8 + i / 3 * 2, side = new double[] {0, 2.5, -2.5}[i % 3];
            Vec3 at = him.position().add(out.x * r - out.z * side, 0, out.z * r + out.x * side), look = him.position().subtract(at);
            EndBattle.place(who.get(i), end, new Vec3(at.x, EndGeometry.waveHeight(end, at.x, at.z, 65), at.z), (float) Math.toDegrees(Math.atan2(-look.x, look.z)), 0);
        }
    }
    private static int endStage() { return EndBattle.current() == null ? -1 : EndBattle.current().stage; }
    private static int endPhase() { return EndBattle.current() == null ? 0 : EndBattle.current().phase; }

    private static void end(Jump j, List<Step> to, String id, String stop) {
        to.add(new Step("The End's island", 90, () -> EndIsland.whole(j.server)));
        to.add(now("Onto the island", () -> arena(j)));
        int phase = stop.equals("two") ? 2 : stop.equals("three") ? 3 : 1;
        Supplier<String> on = () -> EndBattle.operatorStart(j.lead(), 1);
        if (id.equals("seal") || stop.isEmpty()) {
            to.add(until("The Dragon wakes", 60, EndBattle::dragonFights, () -> EndBattle.operatorStart(j.lead(), 0)));
            if (phase > 1) to.add(until(j.stop.title(), 60, () -> endPhase() >= phase, on));
            if (id.equals("reveal") || stop.equals("falls")) to.add(until("It falls", 30, () -> endStage() >= EndBattle.FALL, () -> EndBattle.operatorStart(j.lead(), 4)));
            if (id.equals("reveal")) to.add(until("It changes", 30, () -> endStage() >= EndBattle.CHANGE, () -> EndBattle.operatorStart(j.lead(), 6)));
            return;
        }
        to.add(comes("He is there", 60, () -> endStage() >= EndBattle.CHANGE, "nobody has met him on the island yet."));
        if (stop.equals("charge")) {
            to.add(now("In front of him", () -> before(j)));
            to.add(until(j.stop.title(), 60, EndBattle::drainsArmor, () -> EndBattle.drainArmor(j.lead())));
            return;
        }
        to.add(until("Sylar's fight", 60, EndBattle::sylarFights, () -> EndBattle.operatorStart(j.lead(), 7)));
        if (phase > 1) to.add(until(j.stop.title(), 60, () -> endPhase() >= phase, on));
        if (!stop.equals("cut") && !stop.equals("rises")) return;
        // The two of them are there for what follows: they step in first.
        to.add(now("Peter and Claire", () -> EndArrival.now(j.server)));
        to.add(pause("Peter and Claire", 2));
        to.add(until("The last cut", 30, () -> endStage() >= EndBattle.VICTORY, () -> EndBattle.operatorStart(j.lead(), 8)));
        if (stop.equals("rises")) {
            to.add(pause("The last cut", 1));
            to.add(until("He rises", 30, () -> endStage() == EndBattle.VICTORY && EndBattle.current().stageAge >= -1, () -> EndBattle.operatorStart(j.lead(), 9)));
        }
    }

    // ------------------------------------------------------------------
    // The new world
    // ------------------------------------------------------------------

    private static ServerLevel world(Jump j) { return java.util.Objects.requireNonNull(NewWorld.world(j.server)); }
    private static void clock(Jump j, int from, int until, int to) {
        // (One clock for every world of a save: the Overworld's.)
        ServerLevel clock = j.server.overworld();
        long now = clock.getDayTime(), hour = Math.floorMod(now, 24_000L);
        if (hour < from || hour > until) clock.setDayTime(now - hour + (hour > to ? 24_000 : 0) + to);
    }
    private static Step day(Jump j) { return now("Making it day", () -> clock(j, 1_000, 8_000, 2_000)); }
    private static Step night(Jump j) { return now("Making it night", () -> clock(j, 13_800, 18_000, 14_000)); }

    /** The new powers: whoever has none gets one the quest still takes, or draws; asleep where the story still keeps them so. */
    private static void newPowers(Jump j) {
        int n = j.line.number();
        for (ServerPlayer p : j.who()) {
            if (!PlayerAbilityService.getData(p).hasAssignedPower()) {
                if (Bearer.is(p)) PlayerAbilityService.assignShared(p, NewPowers.WORLDWALKING);
                else {
                    ResourceLocation wants = Stages.lacks(j.server, n).stream().findFirst().orElse(null);
                    String said = Sleepers.sleep(p, wants);
                    if (!PlayerAbilityService.getData(p).hasAssignedPower()) said = Sleepers.sleep(p, null);
                    if (!PlayerAbilityService.getData(p).hasAssignedPower()) HeroesEvolved.LOGGER.info("[Admin] No new power for {}: {}", p.getGameProfile().getName(), said);
                }
            }
            ResourceLocation sleeps = asleep(p);
            if (n > 4 && sleeps != null) { seen(p, sleeps); PlayerAbilityService.unlockAbility(p, sleeps); }
            com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        }
        if (!Stages.lacks(j.server, n).isEmpty() && !Stages.anyone(j.server)) Stages.letAnyone(j.server);
    }

    /** The land everybody comes down on, made while the server goes on: made as they are put there, it held everyone up. */
    private static Step land(Jump j) {
        return new Step("The land they come down on", 180, () -> {
            for (ServerPlayer p : j.who()) if (!NewWorld.crossed(p) && !LandingAhead.made(p)) return "it is still being made.";
            return null;
        });
    }

    private static void fresh(Jump j, List<Step> to) {
        MinecraftServer server = j.server;
        String id = j.line.id(), stop = j.stop.id();
        // (Finding it may take a minute, and an open hole takes whoever waits under it.)
        to.add(now("Putting them above ground", () -> { List<ServerPlayer> who = j.who(); for (int i = 0; i < who.size(); i++) if (!NewWorld.is(who.get(i).level())) outside(who.get(i), i); }));
        to.add(new Step("Choosing the new world's first town", 180, () -> {
            if (!RebornAdmin.can(server) && !NewWorldData.get(server).any() && !FirstTown.ready(world(j))) return "it is still being looked for.";
            return RebornAdmin.can(server) ? null : RebornAdmin.status(server);
        }));
        if (id.equals("crossing")) {
            to.add(now("Putting the story there", () -> { for (ServerPlayer p : j.who()) if (NewWorld.crossed(p)) NewWorldAdmin.undo(p); record(j, j.line); j.who().forEach(AdminJump::fit); }));
            to.add(land(j));
            to.add(now("The fall", () -> j.who().forEach(NewWorldAdmin::crossNow)));
            to.add(comes("The fall", 30, () -> j.who().stream().allMatch(NewWorld::crossed), "they haven't all fallen."));
            return;
        }
        to.add(land(j));
        to.add(new Step("Into the new world", 60, () -> {
            for (ServerPlayer p : j.who()) if (!NewWorld.crossed(p) && !Crossing.quietly(p)) return "the new world didn't take " + p.getGameProfile().getName() + ".";
            return null;
        }));
        to.add(now("Putting the story there", () -> {
            record(j, j.line);
            // Nobody who isn't here is waited for.
            if (!Reborn.missing(server).isEmpty()) RebornAdmin.start(server, null, 5);
        }));
        to.add(now("Getting them ready", () -> { newPowers(j); j.who().forEach(AdminJump::fit); }));
        switch (id) {
            case "town" -> {
                to.add(stand(j, stop.isEmpty() ? "By the bell" : "Round his table", () -> stop.isEmpty() ? Stages.town(world(j), j.who()) : Stages.table(world(j), j.who())));
                if (!stop.isEmpty()) to.add(new Step("Guynorman", 60, () -> Stages.sit(server)));
            }
            case "tour" -> {
                to.add(day(j));
                to.add(stand(j, "Outside the lab", () -> Stages.lab(world(j), j.who())));
                to.add(new Step("Lily", 60, Stages::lily));
                if (stop.isEmpty()) break;
                to.add(new Step("Her tour", 60, () -> Stages.tour(server, false)));
                to.add(stand(j, "Outside Peter's shop", () -> Stages.shop(world(j), j.who())));
                if (stop.equals("girders")) {
                    to.add(new Step("The end of her tour", 60, () -> Stages.tour(server, true)));
                    to.add(stand(j, "Under the picture house", () -> Stages.girders(world(j), j.who())));
                    to.add(new Step("\"NO!\"", 60, () -> Stages.falls(server)));
                }
            }
            case "barn" -> {
                if (stop.isEmpty()) {
                    to.add(day(j));
                    to.add(stand(j, "By the picture house", () -> Stages.street(world(j), j.who())));
                    to.add(new Step("The run", 60, () -> Stages.leave(server)));
                } else {
                    to.add(night(j));
                    to.add(stand(j, "At the barn", () -> Stages.barn(world(j), j.who())));
                }
            }
            case "wake" -> {
                to.add(day(j));
                to.add(stand(j, "By the bell", () -> Stages.town(world(j), j.who())));
                to.add(new Step("Their power wakes", 60, () -> {
                    for (ServerPlayer p : j.who()) {
                        ResourceLocation power = PlayerAbilityService.getData(p).assignedPower().map(java.util.Map.Entry::getKey).orElse(null);
                        if (power == null) return p.getGameProfile().getName() + " has no power to wake.";
                        // (Seen before, or awake already: asleep again, as if for the first time.)
                        Set<ResourceLocation> seen = new HashSet<>(p.getData(ModDataAttachments.POWER_INTRO_HISTORY).seen());
                        if (seen.remove(power)) p.setData(ModDataAttachments.POWER_INTRO_HISTORY, new PowerIntroHistory(seen));
                        if (awake(p)) PlayerAbilityService.giveShared(p, power, false);
                        String said = Sleepers.wakeNow(p);
                        if (!awake(p) && asleep(p) != null && !said.contains(" wakes in ")) return said;
                    }
                    return null;
                }));
            }
            case "nights" -> {
                to.add(night(j));
                // (The barn is out of the town, and he waits in the wheat by its door.)
                to.add(stand(j, "At the barn", () -> Stages.wheat(world(j), j.who())));
                to.add(pause("At the barn", 3));
                to.add(until(stop.isEmpty() ? "Tomas" : "They come", 60, NightsAdmin::out, () -> NightsAdmin.start(server, j.lead(), stop.isEmpty() ? 2 : 1)));
                to.add(now("At the barn", () -> { if (NightsAdmin.tomas() != null) Stages.look(world(j), j.who(), NightsAdmin.tomas().position()); }));
            }
            case "call_lily" -> {
                to.add(now("A radio each", () -> Stages.radios(j.who())));
                to.add(day(j));
                to.add(stand(j, stop.isEmpty() ? "By the bell" : "Round his table", () -> stop.isEmpty() ? Stages.town(world(j), j.who()) : Stages.table(world(j), j.who())));
                if (!stop.isEmpty()) to.add(new Step("The tracker", 90, () -> Stages.tracker(server)));
            }
            case "ship" -> {
                to.add(stand(j, "To her door", () -> Stages.door(j.who())));
                if (!stop.isEmpty()) to.add(new Step("Tomas opens her", 60, () -> Stages.opened(server)));
            }
            case "navigator" -> {
                to.add(stand(j, "To her door", () -> Stages.door(j.who())));
                to.add(new Step("Her other rooms", 60, Stages::rooms));
                to.add(stand(j, "To the glass", () -> Stages.glass(j.who())));
                to.add(comes("Behind the glass", 60, Stages::cold, "the film at the glass hasn't begun."));
                if (!stop.isEmpty()) { to.add(pause("Behind the glass", 1)); to.add(new Step("The Navigator", 60, () -> Stages.loose(server))); }
            }
            case "director" -> {
                to.add(stand(j, "Into the yard", () -> Stages.yard(server, j.who())));
                to.add(comes("He comes out", 60, NoonFight::story, "the Director hasn't come out."));
                int phase = stop.equals("two") ? 2 : stop.equals("three") ? 3 : 1;
                if (phase > 1) to.add(until(j.stop.title(), 60, () -> NoonFight.now() != null && NoonFight.now().phase() >= phase, NoonFight::next));
            }
            case "noonday" -> {
                if (stop.isEmpty()) { to.add(stand(j, "To the iron", () -> Stages.iron(server, j.who()))); break; }
                // (Its film begins as soon as they are all in there: their screens have the place by then, and no holes in its walls.)
                to.add(stand(j, "To Noonday", () -> Stages.yard(server, j.who())));
                to.add(pause("To Noonday", 3));
                to.add(stand(j, "Into the locked room", () -> Stages.hall(server, j.who())));
            }
            case "run" -> {
                to.add(stand(j, "Into the locked room", () -> Stages.hall(server, j.who())));
                to.add(new Step("The run", 60, Stages::running));
                if (stop.isEmpty()) break;
                to.add(new Step("To the top", 30, () -> Stages.top(server)));
                if (stop.equals("door")) break;
                to.add(comes("The iron door", 60, () -> Stages.door(server), "the film at the iron door hasn't begun."));
                to.add(pause("The iron door", 1));
                if (stop.equals("sky")) { to.add(new Step("The sky", 30, () -> Stages.sky(server))); break; }
                to.add(new Step("The door has shut", 30, () -> Stages.after(server)));
                to.add(day(j));
                to.add(stand(j, "To Guynorman's door", () -> Stages.note(world(j), j.who())));
                if (stop.equals("note")) break;
                to.add(new Step("The note", 60, () -> Stages.read(server)));
                to.add(stand(j, "To Peter's shop", () -> Stages.counter(world(j), j.who())));
                to.add(new Step("Peter", 30, () -> Stages.peter(world(j), j.who())));
            }
            case "crash" -> {
                to.add(day(j));
                if (stop.isEmpty()) { to.add(stand(j, "Outside Peter's shop", () -> Stages.shop(world(j), j.who()))); break; }
                to.add(new Step("Where it came down", 240, () -> Stages.crash(server)));
                if (stop.equals("claire")) to.add(new Step("The Endborn there", 30, () -> Stages.quiet(server)));
                to.add(stand(j, "Into the wood", () -> Stages.furrow(world(j), j.who(), stop.equals("claire"))));
            }
            case "bell" -> {
                to.add(day(j));
                if (stop.isEmpty()) to.add(new Step("Where it came down", 240, () -> Stages.crash(server)));
                to.add(stand(j, stop.isEmpty() ? "Into the wood" : "Outside Peter's shop", () -> stop.isEmpty() ? Stages.furrow(world(j), j.who(), true) : Stages.shop(world(j), j.who())));
                to.add(new Step("Claire", 60, () -> Stages.claire(world(j), j.who())));
            }
            case "supper" -> {
                to.add(day(j));
                to.add(stand(j, "Outside the lab", () -> Stages.note(world(j), j.who())));
                to.add(new Step("Claire", 60, () -> Stages.claire(world(j), j.who())));
                if (stop.isEmpty()) break;
                to.add(stand(j, "Round his table", () -> Stages.table(world(j), j.who())));
                to.add(new Step("Supper", 60, () -> Stages.supper(world(j))));
            }
            case "quiet" -> {
                to.add(new Step(stop.isEmpty() ? "Dusk" : "The third evening", 10, () -> Stages.evening(world(j), stop.isEmpty() ? 0 : 2)));
                to.add(stand(j, stop.isEmpty() ? "Outside the lab" : "By Peter's bench", () -> stop.isEmpty() ? Stages.note(world(j), j.who()) : Stages.bench(world(j), j.who())));
            }
            case "below" -> {
                to.add(day(j));
                to.add(stand(j, "Outside the lab", () -> Stages.note(world(j), j.who())));
                if (stop.isEmpty()) break;
                to.add(new Step("The way down", 60, () -> Stages.open(server)));
                to.add(stand(j, "Down the ladder", () -> Stages.below(world(j), j.who())));
                to.add(new Step("A radio each", 5, () -> { Stages.radios(j.who()); return null; }));
            }
            case "night" -> {
                to.add(new Step("Three in the morning", 10, () -> Stages.three(world(j))));
                to.add(stand(j, "Outside Peter's shop", () -> Stages.shop(world(j), j.who())));
                if (!stop.isEmpty()) to.add(new Step("He is in the street", 60, () -> Stages.knocks(world(j), j.who())));
            }
            case "lighthouse" -> {
                to.add(day(j));
                to.add(stand(j, "To the lighthouse", () -> Stages.lighthouse(world(j), j.who())));
                if (!stop.isEmpty()) to.add(new Step("Up to its keeper", 60, () -> Stages.keeper(world(j), j.who())));
            }
            case "counted" -> {
                to.add(day(j));
                to.add(stand(j, "Outside Peter's shop", () -> Stages.shop(world(j), j.who())));
                if (!stop.isEmpty()) to.add(new Step("The nine are home", 20, () -> Stages.counted(server)));
                if (stop.equals("tunnel")) to.add(stand(j, "To Hugh's tunnel", () -> Stages.tunnel(world(j), j.who())));
            }
            case "masts" -> to.add(stand(j, "To the nearest mast", () -> TurningCommands.foot(j.who())));
            case "kite" -> {
                to.add(day(j));
                to.add(stand(j, stop.isEmpty() ? "To the third mast" : "To him, at the third mast", () -> Stages.mast(server, j.who(), !stop.isEmpty())));
            }
            case "last" -> to.add(stand(j, stop.isEmpty() ? "To Noonday" : stop.equals("light") ? "Up to him, at Noonday" : "To him, at Noonday", () -> Stages.last(server, j.who(), stop)));
            case "mending" -> {
                to.add(new Step("Supper time", 10, () -> Stages.supperTime(world(j))));
                to.add(stand(j, "To the barn", () -> Stages.barn(world(j), j.who())));
            }
            case "flare" -> {
                to.add(stand(j, "To Noonday", () -> Stages.ring(server, j.who())));
                to.add(until(j.stop.title(), 60, () -> NoonFight.now() != null, () -> TurningCommands.start(j.lead(), !stop.isEmpty())));
            }
            default -> throw new IllegalArgumentException("No way to " + id);
        }
    }
    /** Everyone stood somewhere: as soon as there is somewhere to stand them, and its land is made ({@code newworld/LandFirst}). */
    private static Step stand(Jump j, String says, Supplier<@Nullable String> put) {
        return new Step(says, 180, () -> {
            String no = put.get();
            if (no == null) j.stood = true;
            return no;
        });
    }
}
