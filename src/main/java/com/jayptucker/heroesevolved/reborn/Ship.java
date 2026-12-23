package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Act;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import com.jayptucker.heroesevolved.dungeon.Freighter;
import com.jayptucker.heroesevolved.dungeon.FreighterGeometry;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.ShipDarkPayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.nights.FallenLight;
import com.jayptucker.heroesevolved.nights.NightGround;
import com.jayptucker.heroesevolved.nights.Nights;
import com.jayptucker.heroesevolved.nights.Tomas;
import com.jayptucker.heroesevolved.progression.StoryDiscoveries;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Shouts;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Halcyon Drift in the story (docs/volume-two-chapter-one.md, "The ship"), from outside: who may come near her, the folded
 * dark across her bow, and Tomas, who sits by it once they have the tracker and is the only one who can draw it aside. What is
 * at the other end of her is {@link ColdRoom}'s. With the story switched off, or past her, she is the dungeon she always was.
 * <ul>
 *   <li><b>Nobody gets within {@link #KEEP} blocks of her without the people she takes</b> ({@link Team.Quest#SHIP}): they are put
 *   back where they stood, and told why. Whoever is inside that already stays, whoever leaves them.</li>
 *   <li><b>Shut</b> means shut: walk into the dark and you walk out of it again, and what is thrown at it comes back out.</li>
 *   <li>He sits there by day only, never fights, and is back the next day if somebody hits him.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Ship {
    /** How near her hull nobody comes without the team, across the ground; and how far from it the rest of them count as there. */
    static final double KEEP = 24, ROUND = 48;
    /** From how far off he is there to be seen; how near he is met; how near he starts to talk by himself, the first time. */
    private static final double SEEN = 72, MEETS = 14, SPEAKS = 5;
    /** He gives up walking after this and is simply there. */
    private static final int LATE = 20 * 9;
    /** The pitch of his voice in the box. */
    private static final int VOICE = 78;
    static final String LIGHT = "ship:light", SPOKEN = "ship:spoken";

    private enum Doing { SITS, GOES, PARTS, BACK }
    private static @Nullable EndbornEntity he;
    private static Doing doing = Doing.SITS;
    private static int t;
    /** When he put his hands up to it (the level's tick), or -1. */
    private static long parted = -1;
    /** The day somebody hit him, and whom his empty place has been shown to tonight. */
    private static long struck = -1;
    private static final Set<UUID> MISSED = new HashSet<>();
    /** What each player's game was last told about the dark. */
    private static final Map<UUID, ShipDarkPayload> TOLD = new HashMap<>();

    private Ship() {}

    // ------------------------------------------------------------------
    // Shut
    // ------------------------------------------------------------------

    /** Whether the dark still hangs across her bow with nobody holding it aside. */
    public static boolean shut(MinecraftServer server) { return Reborn.on(server) && Reborn.beat(server).before(Beat.ABOARD); }
    /** Whether the story keeps her: until they are past her, only their team gets near. */
    static boolean kept(MinecraftServer server) { return Reborn.on(server) && Reborn.beat(server).before(Beat.FAR); }

    /** How far {@code at} is from her hull across the ground, 0 inside it; very far for somebody high over her or deep under. */
    static double off(Run run, Vec3 at) {
        double x = at.x - run.corner.getX(), y = at.y - run.corner.getY(), z = at.z - run.corner.getZ();
        if (y < -30 || y > 70) return 1e6;
        return Math.hypot(Math.max(0, Math.max(-x, x - FreighterGeometry.LENGTH)), Math.max(0, Math.max(-z, z - FreighterGeometry.WIDTH)));
    }
    /** Everybody near enough to her to be there together, whoever is aboard too. */
    static List<ServerPlayer> round(Run run) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : run.level.players()) if (p.isAlive() && !p.isSpectator() && off(run, p.position()) <= ROUND) out.add(p);
        return out;
    }

    /** What her dungeon asks about each person near her, every tick ({@code dungeon/Dungeon.bars}). */
    public static @Nullable Vec3 bars(Run run, ServerPlayer p, @Nullable Vec3 good) {
        MinecraftServer server = run.level.getServer();
        if (!kept(server)) return null;
        // (Whoever logs in somewhere inside was there already.)
        boolean came = off(run, p.position()) <= KEEP && (good == null ? p.tickCount >= 40 : off(run, good) > KEEP);
        if (came && !Team.enough(server, round(run), Team.Quest.SHIP)) {
            Team.refuse(p, Team.Quest.SHIP);
            Vec3 to = good != null ? good : outside(run, p.position());
            put(run, p, to, p.getYRot(), Vec3.ZERO);
            return to;
        }
        if (!shut(server)) return null;
        int room = run.room(p.position());
        double x = p.getX() - run.corner.getX();
        if (room < 0 || room == FreighterGeometry.FOREPEAK && x < ShipGeometry.DARK_X - .25) return null;
        // In at the dark and out of it again, still walking, the other way.
        boolean through = room == FreighterGeometry.FOREPEAK && good != null;
        Vec3 to = through ? new Vec3(run.corner.getX() + ShipGeometry.DARK_X - .95, p.getY(), p.getZ()) : run.world(-4, 3, 11.5);
        Vec3 v = p.getDeltaMovement();
        put(run, p, to, through ? p.getYRot() + 180 : 90, new Vec3(-Math.abs(v.x), v.y, -v.z));
        if (p.tickCount % 4 == 0 || !through) run.level.playSound(null, to.x, to.y + 1, to.z, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, .25F, 1.6F);
        if (!Reborn.from(server, Beat.SHIP)) p.displayClientMessage(Component.translatable("reborn.heroesevolved.ship.shut").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        else p.displayClientMessage(Component.translatable("reborn.heroesevolved.ship.shut.ask").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        return to;
    }
    private static void put(Run run, ServerPlayer p, Vec3 to, float yaw, Vec3 going) {
        p.stopRiding();
        p.teleportTo(run.level, to.x, to.y, to.z, yaw, p.getXRot());
        p.setPos(to);
        p.setDeltaMovement(going);
        p.hurtMarked = true;
        p.resetFallDistance();
    }
    /** Open ground outside the line, straight out from her past {@code at}. */
    private static Vec3 outside(Run run, Vec3 at) {
        double cx = Math.clamp(at.x, run.corner.getX(), run.corner.getX() + FreighterGeometry.LENGTH), cz = Math.clamp(at.z, run.corner.getZ(), run.corner.getZ() + FreighterGeometry.WIDTH);
        Vec3 way = new Vec3(at.x - cx, 0, at.z - cz);
        // From on top of her, or inside her: off her bow, where her door is.
        if (way.lengthSqr() < .01) { way = new Vec3(-1, 0, 0); cx = run.corner.getX(); cz = run.corner.getZ() + FreighterGeometry.WIDTH / 2.0; }
        way = way.normalize().scale(KEEP + 2);
        double x = cx + way.x, z = cz + way.z;
        // (Ground nobody has loaded has no height at all: it would put them under the world.)
        run.level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        return new Vec3(x, run.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z);
    }

    /** What is thrown or shot into it comes back out, over the head of whoever did it. */
    private static void things(Run run) {
        Vec3 a = run.world(ShipGeometry.DARK_X - .1, ShipGeometry.DARK_Y0 - 1, ShipGeometry.DARK_Z0), b = run.world(FreighterGeometry.ROOMS.getFirst().gate().minX(), ShipGeometry.DARK_Y1 + 1, ShipGeometry.DARK_Z1);
        for (Entity e : run.level.getEntitiesOfClass(Entity.class, new AABB(a, b), e -> e instanceof Projectile || e instanceof ItemEntity)) {
            Vec3 v = e.getDeltaMovement();
            e.setPos(a.x - .6, e instanceof ItemEntity ? e.getY() : Math.max(e.getY(), run.corner.getY() + 5.6), e.getZ());
            e.setDeltaMovement(new Vec3(-Math.max(.25, Math.abs(v.x)), Math.abs(v.y) * .4 + .12, v.z));
            e.hasImpulse = true;
            e.hurtMarked = true;
            run.level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, .5F, .6F);
        }
    }

    // ------------------------------------------------------------------
    // What everybody's game is told
    // ------------------------------------------------------------------

    /** The dark as it hangs now, for {@code client/effects/setpiece/ShipArt}. */
    static ShipDarkPayload dark(MinecraftServer server, @Nullable Run run) {
        if (run == null || !kept(server)) return ShipDarkPayload.NONE;
        return new ShipDarkPayload(true, run.corner, parted >= 0 ? parted : shut(server) ? ShipDarkPayload.SHUT : ShipDarkPayload.OPEN);
    }
    private static void tell(ServerLevel world, @Nullable Run run) {
        ShipDarkPayload now = dark(world.getServer(), run);
        for (ServerPlayer p : world.players()) {
            if (now.equals(TOLD.getOrDefault(p.getUUID(), ShipDarkPayload.NONE))) continue;
            TOLD.put(p.getUUID(), now);
            PacketDistributor.sendToPlayer(p, now);
        }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) { TOLD.remove(event.getEntity().getUUID()); }
    /** (A client keeps nothing of a world it has left.) */
    @SubscribeEvent public static void crossed(PlayerEvent.PlayerChangedDimensionEvent event) { TOLD.remove(event.getEntity().getUUID()); }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Run run = Dungeons.run(Freighter.NAME);
        ServerLevel world = run != null ? run.level : NewWorld.world(server);
        if (world == null) return;
        if (server.getTickCount() % 10 == 6) { tell(world, run); if (run != null) light(world, run); }
        ColdRoom.leave(world);
        if (run != null && Reborn.on(server)) ColdRoom.after(run);
        if (run == null || !kept(server)) { gone(); return; }
        if (shut(server) && !world.players().isEmpty()) things(run);
        tomas(world, run);
        if (server.getTickCount() % 20 == 9) ColdRoom.keep(run);
    }

    /** The first monster with one of the old powers in it stands between them and her, once, so nobody misses that there are any. */
    private static void light(ServerLevel world, Run run) {
        MinecraftServer server = world.getServer();
        if (server.getTickCount() % 40 != 6 || !Reborn.at(server, Beat.TRACKER) || RebornData.get(server).flag(LIGHT)) return;
        for (List<ServerPlayer> group : Nights.groups(world)) {
            ServerPlayer lead = group.getFirst();
            double far = off(run, lead.position());
            if (far < KEEP + 30 || far > 170 || Nights.sheltered(world, lead.blockPosition())) continue;
            if (group.stream().allMatch(p -> Reborn.did(p, Deed.LIGHT))) { RebornData.get(server).flag(LIGHT, true); return; }
            List<Vec3> at = NightGround.side(world, lead.position(), 1, 22, 34, 360, to -> off(run, to) < far - 14 && off(run, to) > KEEP);
            Mob mob = at.isEmpty() ? null : FallenLight.wake(world, at.getFirst(), group, null);
            if (mob == null) continue;
            // It may well be broad daylight, and it isn't to burn before they get there.
            if (mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) { mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); mob.setDropChance(EquipmentSlot.HEAD, 0); }
            mob.setPersistenceRequired();
            RebornData.get(server).flag(LIGHT, true);
            for (ServerPlayer p : group) Nights.tell(List.of(p), Component.translatable("reborn.heroesevolved.ship.light", Nights.way(p, mob.position())));
            return;
        }
    }

    // ------------------------------------------------------------------
    // Tomas
    // ------------------------------------------------------------------

    public static @Nullable EndbornEntity tomas() { return he != null && he.isAlive() && !he.isRemoved() ? he : null; }
    /** Whether he has his name back, for as long as this world lasts. */
    public static boolean named(MinecraftServer server) { return Reborn.cast(server).keySet().stream().anyMatch(id -> RebornData.get(server).did(Deed.NAME, id)) || RebornData.get(server).flag("tomas:named"); }
    static Component name(MinecraftServer server) { return named(server) ? Component.literal("Tomas").withStyle(s -> s.withColor(0xD9C7A3)) : Tomas.name(); }

    /** Where he sits: on the ground by her bow, wherever there is room for him; or null. */
    static @Nullable Vec3 seat(Run run) {
        for (double[] s : ShipGeometry.SEATS) {
            Vec3 at = run.world(s[0], 3, s[1]), on = NightGround.at(run.level, at.x, at.z, at.y);
            if (on != null && Math.abs(on.y - at.y) < 3.5) return on;
        }
        return null;
    }

    private static void tomas(ServerLevel world, Run run) {
        MinecraftServer server = world.getServer();
        boolean day = !Nights.dark(Nights.hour(world));
        if (he != null && (he.isRemoved() || he.leaving() || !he.isAlive())) {
            // Struck, or taken away with the rest of her: if it had begun to open, it is open.
            if (doing == Doing.PARTS && t >= ShipGeometry.PARTS) opened(world, run);
            else if (parted >= 0 && shut(server)) parted = -1;
            if (he.leaving()) struck = Days.today(world);
            he = null;
            doing = Doing.SITS;
        }
        if (he == null) {
            if (!Reborn.from(server, Beat.TRACKER) || server.getTickCount() % 20 != 4) return;
            if (!day) { missed(world, run); return; }
            MISSED.clear();
            if (struck == Days.today(world)) return;
            Vec3 at = seat(run);
            if (at == null || world.players().stream().noneMatch(p -> p.position().distanceToSqr(at) < SEEN * SEEN) || !world.isPositionEntityTicking(BlockPos.containing(at))) return;
            bring(world, at);
            return;
        }
        EndbornEntity e = he;
        switch (doing) {
            case SITS -> sits(world, run, e, day);
            case GOES -> {
                Vec3 to = run.world(ShipGeometry.OPENS.x, ShipGeometry.OPENS.y, ShipGeometry.OPENS.z);
                if (e.walking() && ++t < LATE) return;
                e.place(to, -90);
                e.post(to, null);
                e.act(Act.PART);
                doing = Doing.PARTS;
                t = 0;
                parted = world.getGameTime();
                tell(world, run);
            }
            case PARTS -> {
                t++;
                Vec3 at = run.world(ShipGeometry.DARK_X, 5, 11.5);
                if (t == ShipGeometry.HANDS_IN) world.playSound(null, at.x, at.y, at.z, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, .8F, .55F);
                if (t == ShipGeometry.PARTS) {
                    world.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 2.4F, .6F);
                    CameraShakePayload.sendAround(world, at, 26, .3F, ShipGeometry.OPEN - ShipGeometry.PARTS);
                    Shouts.talk(world, e, "It's heavy. It was never heavy.", 70);
                }
                if (t == ShipGeometry.OPEN) opened(world, run);
                if (t >= ShipGeometry.STEPS_BACK) {
                    Vec3 seat = seat(run);
                    e.act(Act.NONE);
                    if (seat != null) e.walks(seat, .7);
                    doing = Doing.BACK;
                    t = 0;
                }
            }
            case BACK -> {
                if (e.walking() && ++t < LATE) return;
                Vec3 seat = seat(run);
                if (seat != null) sit(e, seat);
                doing = Doing.SITS;
            }
        }
    }
    private static void bring(ServerLevel world, Vec3 at) {
        EndbornEntity e = ModEntities.ENDBORN.get().create(world);
        if (e == null) return;
        e.kind(Kind.TOMAS).ofScene();
        sit(e, at);
        if (!world.addFreshEntity(e)) return;
        he = e;
        doing = Doing.SITS;
    }
    /** On the ground at {@code at}, his back to her side, looking out at whoever comes. */
    private static void sit(EndbornEntity e, Vec3 at) {
        e.place(at, 90);
        e.post(at, null);
        e.act(Act.SIT);
    }

    private static void sits(ServerLevel world, Run run, EndbornEntity e, boolean day) {
        MinecraftServer server = world.getServer();
        if (server.getTickCount() % 5 != 0) return;
        boolean talking = Dialogue.with(e) != null;
        if (!talking && (!day || !Reborn.from(server, Beat.TRACKER))) {
            Tomas.flour(world, e.position());
            e.away();
            // (Gone for the night, not hit.)
            he = null;
            return;
        }
        // (Whoever's story it is before whoever came along, however much nearer those stand.)
        ServerPlayer near = nearest(world, e, false), one = nearest(world, e, true);
        if (near == null) return;
        e.post(e.postAt() == null ? e.position() : e.postAt(), near.distanceToSqr(e) < 24 * 24 ? near : null);
        if (one == null) return;
        if (one.distanceToSqr(e) < MEETS * MEETS) Reborn.go(server, Beat.SHIP);
        if (one.distanceToSqr(e) < SPEAKS * SPEAKS && !talking && Reborn.at(server, Beat.SHIP) && !RebornData.get(server).flag(SPOKEN)) talk(one, e);
    }

    private static @Nullable ServerPlayer nearest(ServerLevel world, EndbornEntity e, boolean theirs) {
        ServerPlayer near = null;
        for (ServerPlayer p : world.players())
            if (p.isAlive() && !p.isSpectator() && (near == null || p.distanceToSqr(e) < near.distanceToSqr(e)) && (!theirs || Reborn.waitsFor(world.getServer(), p.getUUID()))) near = p;
        return near;
    }

    /** By night there is only where he sat. */
    private static void missed(ServerLevel world, Run run) {
        if (!shut(world.getServer())) return;
        Vec3 at = seat(run);
        if (at == null) return;
        for (ServerPlayer p : world.players()) {
            if (p.isSpectator() || p.position().distanceToSqr(at) > 12 * 12 || !MISSED.add(p.getUUID())) continue;
            if (MISSED.size() == 1) Tomas.flour(world, at);
            Nights.tell(List.of(p), Component.translatable("reborn.heroesevolved.ship.night"));
        }
    }

    private static void opened(ServerLevel world, Run run) {
        if (parted < 0) parted = world.getGameTime() - ShipGeometry.OPEN;
        Reborn.go(world.getServer(), Beat.ABOARD);
        Vec3 at = run.world(ShipGeometry.DARK_X, 5, 11.5);
        world.playSound(null, at.x, at.y, at.z, SoundEvents.WARDEN_TENDRIL_CLICKS, SoundSource.BLOCKS, 1.6F, .5F);
        tell(world, run);
    }

    // ------------------------------------------------------------------
    // Talking to him
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (he == null || event.getTarget() != he || event.getItemStack().is(Items.WATER_BUCKET)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer p && !p.isSpectator()) talk(p, he);
    }

    static void talk(ServerPlayer p, EndbornEntity e) {
        MinecraftServer server = p.server;
        if (doing != Doing.SITS || e.leaving() || Dialogue.of(p) != null) return;
        if (Dialogue.with(e) != null) { p.displayClientMessage(Component.translatable("reborn.heroesevolved.ship.busy"), true); return; }
        List<ServerPlayer> group = new ArrayList<>(List.of(p));
        for (ServerPlayer q : p.serverLevel().players()) if (q != p && q.isAlive() && !q.isSpectator() && q.distanceToSqr(e) < 12 * 12 && Dialogue.of(q) == null) group.add(q);
        if (Reborn.waitsFor(server, p.getUUID())) Reborn.go(server, Beat.SHIP);
        Dialogue.group(p, group, e, name(server), VOICE, new Words(server, p, group).script(), null);
    }

    /** Whether one of {@code group} has ever had Miriam Vale's journal in their hands (progression/StoryDiscoveries). */
    static boolean read(List<ServerPlayer> group) { return group.stream().anyMatch(StoryDiscoveries::readWatch); }

    /** What he says: slowly, and "we" until he has his name. He never says what day is coming, because he doesn't know. */
    static final class Words {
        private final MinecraftServer server;
        private final ServerPlayer lead;
        private final List<ServerPlayer> group;
        private final Set<String> asked = new HashSet<>();
        Words(MinecraftServer server, ServerPlayer lead, List<ServerPlayer> group) { this.server = server; this.lead = lead; this.group = group; }

        Dialogue.Script script() {
            Dialogue.Script s = new Dialogue.Script();
            boolean named = named(server);
            if (Reborn.from(server, Beat.GLASS)) {
                s.say("They came out. We counted. " + (named ? "...I counted." : "It was us who counted.") + " Three men, coughing. That's the best sound there is.");
                s.say(named ? "I put one of them in there. The one with the red beard. I'll remember it now. That's what a name's for, isn't it." : "One of them was heavy, in the spring. We remember he was heavy.");
                s.say("The girl went by here. Inside the fold. It was quick, and she was shouting somebody's name the whole way.");
                return s;
            }
            if (!shut(server)) {
                s.say(named ? "It's open. It'll stay open now. I can't come in with you. It knows what I sound like." : "It's open. We can't come in with you. It knows what we sound like.");
                s.say("Go past the ones that hang in the dark without looking at them. They were people as well.");
                return s;
            }
            if (RebornData.get(server).flag(SPOKEN, true)) {
                s.say("You shut the door. Good.");
                s.say("We don't go in there now. We only want to sit.");
            } else s.say(named ? "You came back. I'm still sitting." : "You came back. We're still sitting.");
            menu(s, "What is it you want?");
            return s;
        }

        private void menu(Dialogue.Script s, String prompt) {
            // (What follows his name is written before it has been said, so the world doesn't know it yet.)
            boolean named = named(server) || asked.contains("Named");
            List<Dialogue.Option> options = new ArrayList<>();
            topic(options, "Where's Lily?", then -> {
                then.say("The one with the scarf. She's behind the glass, right at the back. She isn't asleep. She talks to it.");
                then.say("There are people in there, asleep. We carried them. We thought it was kind.");
            });
            if (asked.contains("Where's Lily?")) topic(options, "Kind?", then -> {
                then.say("They say there's a day coming. The ones in the glass are for after.");
                then.ask("After what?", null, Dialogue.option("That's what I'm asking you.", a -> a.say("Nobody tells the ones who carry.")));
            });
            if (!named) topic(options, "Who are you?", then -> {
                then.say("We don't know. There was flour. There was a ticking that went past the window, and didn't stop.");
                then.say("There was a chair. Somebody left it out for me. I don't know why I know that.");
            });
            if (!named && (asked.contains("Who are you?") || asked.contains("Open"))) options.add(name());
            options.add(Dialogue.option(named ? "Will you open it for us, Tomas?" : "Can you open the ship?", named ? this::opens : then -> {
                asked.add("Open");
                then.say("You put your hands in, and it asks who's there. That's all it is. It's only a door.");
                then.say("It never minded, when we were carrying. Now it asks. And we don't have anything to say to it.");
                menu(then, "So it stays shut. We're sorry about the girl.");
            }));
            options.add(Dialogue.option("[Leave him be]", then -> then.say(named ? "I'll be here. Till dusk, anyway. I don't like it after dusk." : "We'll be here. Till dusk. Not after dusk.")));
            s.ask(prompt, null, options.toArray(Dialogue.Option[]::new));
        }
        private void topic(List<Dialogue.Option> options, String question, Consumer<Dialogue.Script> answer) {
            if (!asked.contains(question)) options.add(Dialogue.option(question, then -> { asked.add(question); answer.accept(then); menu(then, "..."); }));
        }

        /** From the old world, if any of them carried it; or out of his own collar. */
        private Dialogue.Option name() {
            if (read(group)) return Dialogue.option("Your name is Tomas. She kept your chair by the door.", then -> {
                then.say("...Say that again.");
                then.ask("By the door. It was by the door.", null, Dialogue.option("Tomas. She wrote it down. Miriam.", a -> has(a, true)));
            });
            return Dialogue.option("[Turn his collar down and read it]", then -> {
                then.narrate(Component.translatable("reborn.heroesevolved.ship.collar"));
                then.ask("What is it? Is it dirty?", null, Dialogue.option("It says Tomas.", a -> has(a, false)));
            });
        }
        private void has(Dialogue.Script s, boolean journal) {
            asked.add("Named");
            s.then(() -> {
                RebornData.get(server).flag("tomas:named", true);
                Reborn.credit(server, Deed.NAME);
                Dialogue.rename(Dialogue.of(lead), Ship.name(server), VOICE);
            });
            s.say("Tomas.");
            s.say(journal ? "I had a window. She had the till. She'd say, Tomas, it's gone six, sit down. ...I never sat down." : "She sewed it in. I kept taking other men's coats home. She said, now you'll know which one's you.");
            s.say("I'll get up in a minute. Let me have it a minute.");
            menu(s, "...I. That's a good word. What was it you wanted?");
        }

        private void opens(Dialogue.Script s) {
            s.say("Yes. I've got something to say to it now.");
            s.say("I can't come in. But I can hold it. When I've got it open, go. Go past the ones that hang in the dark without looking at them. They were people as well.", () -> server.execute(Ship::open));
        }
    }

    /** He gets up and goes to it. */
    static void open() {
        Run run = Dungeons.run(Freighter.NAME);
        EndbornEntity e = tomas();
        if (run == null || e == null || doing != Doing.SITS || !shut(run.level.getServer())) return;
        e.act(Act.NONE);
        e.walks(run.world(ShipGeometry.OPENS.x, ShipGeometry.OPENS.y, ShipGeometry.OPENS.z), .7);
        doing = Doing.GOES;
        t = 0;
    }

    // ------------------------------------------------------------------
    // The console, and the end of it
    // ------------------------------------------------------------------

    /** The console: he opens it now, or it is open at once if he is at it or nowhere. */
    static String skip(MinecraftServer server) {
        Run run = Dungeons.run(Freighter.NAME);
        if (run == null) return "The freighter isn't standing yet: go near her first (the console's Dungeons row takes you there).";
        if (!Reborn.on(server)) return "The story is off, so she is open already.";
        if (!shut(server)) return "She is open already.";
        if (Reborn.beat(server).before(Beat.SHIP)) Reborn.set(server, Beat.SHIP);
        if (tomas() != null && doing == Doing.SITS) { RebornData.get(server).flag("tomas:named", true); open(); return "Tomas gets up to open her."; }
        // At it already, or on his way to it: it is open, and he goes and sits down.
        if (tomas() != null && doing != Doing.BACK) { t = ShipGeometry.STEPS_BACK - 1; doing = Doing.PARTS; }
        opened(run.level, run);
        return "She is open.";
    }

    /** Everything as it should be at {@code beat}, for the console. */
    static void to(MinecraftServer server, Beat beat) {
        gone();
        parted = -1;
        struck = -1;
        MISSED.clear();
        RebornData d = RebornData.get(server);
        if (beat.before(Beat.ABOARD)) { d.flag(SPOKEN, false); d.flag("tomas:named", false); }
        if (beat.before(Beat.SHIP)) d.flag(LIGHT, false);
        ColdRoom.to(server, beat);
    }
    private static void gone() {
        if (he != null) { he.discard(); he = null; }
        doing = Doing.SITS;
        t = 0;
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { he = null; doing = Doing.SITS; t = 0; parted = struck = -1; MISSED.clear(); TOLD.clear(); }
}
