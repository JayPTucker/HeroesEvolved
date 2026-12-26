package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The law in a town of the new world: who its police ({@link PoliceOfficerEntity}) draw on, and keeping two at each station.
 * Someone who hurts one of the town's people is warned the first time, tased the second and shot at from the third, and is
 * forgiven after {@link #FORGIVEN} ticks of leaving everyone alone. What the player sees: {@code docs/the-new-world.md}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Police {
    /** Officers this near see it happen. */
    static final double SEES = 32;
    /** A chase ends this long after the last blow, and it is all forgotten after this long. */
    static final int CHASE = 400, FORGIVEN = 6_000;

    private static final class Offence {
        int blows;
        long last;
        /** Whether the blow being struck now has been counted as one already, and hasn't killed anyone yet. */
        boolean counted;
    }
    private static final Map<UUID, Offence> OFFENCES = new HashMap<>();

    private Police() {}

    // ------------------------------------------------------------------
    // Who
    // ------------------------------------------------------------------

    /** The people of a town, whom its police never shoot and don't let anyone hurt. */
    static boolean protects(Entity e) {
        return e instanceof AbstractVillager && !(GiftedMobs.isGifted(e) && !GiftedMobs.isGood(e)) || e instanceof PoliceOfficerEntity || e instanceof IronGolem
                || e instanceof Player || e instanceof TamableAnimal pet && pet.isTame();
    }

    /** A monster, or someone whose power has turned them on the town; not one that means nobody harm yet. */
    static boolean hostile(LivingEntity e) {
        // (There isn't one of them whose clock he hasn't mended.)
        if (e instanceof com.jayptucker.heroesevolved.guynorman.GuyEntity) return false;
        if (GiftedMobs.isGifted(e)) return !GiftedMobs.isGood(e);
        return e instanceof Enemy && !com.jayptucker.heroesevolved.dungeon.Dungeons.spared(e) && !(e instanceof NeutralMob calm && calm.getTarget() == null);
    }

    private static Offence offence(Player p) {
        Offence o = OFFENCES.get(p.getUUID());
        if (o != null && p.level().getGameTime() - o.last > FORGIVEN) { OFFENCES.remove(p.getUUID()); return null; }
        return o;
    }

    /** Whether {@code p} has hurt someone of late: nobody in town wants to talk to them. */
    static boolean inTrouble(Player p) { return offence(p) != null; }
    /** Whether the police are after {@code p} right now. */
    static boolean wanted(Player p) {
        Offence o = offence(p);
        return o != null && o.blows > 1 && p.level().getGameTime() - o.last <= CHASE && !p.isCreative() && !p.isSpectator();
    }
    /** Whether being tased hasn't stopped them. */
    static boolean dangerous(Player p) { Offence o = offence(p); return o != null && o.blows > 2; }

    /** {@code by} hurt {@code victim}, one of the people {@code level}'s police look after ({@code blows}: how much that counts for). */
    private static void struck(ServerLevel level, LivingEntity victim, LivingEntity by, int blows) {
        if (by == victim || by instanceof PoliceOfficerEntity || !(victim instanceof Villager || victim instanceof PoliceOfficerEntity) || !protects(victim)) return;
        List<PoliceOfficerEntity> near = level.getEntitiesOfClass(PoliceOfficerEntity.class, victim.getBoundingBox().inflate(SEES), o -> o.isAlive() && !o.isNoAi());
        if (near.isEmpty()) return;
        if (!(by instanceof ServerPlayer p)) { near.forEach(o -> { if (o.getTarget() == null) o.setTarget(by); }); return; }
        if (p.isCreative() || p.isSpectator()) return;
        Offence o = offence(p);
        if (o == null) OFFENCES.put(p.getUUID(), o = new Offence());
        // One swing can land as several hits (a gun's burst, a burning power): that is one blow. A killing one counts for two
        // in all: its harm is heard first (hurt), then the death, and counted apart they were three, and guns out at once.
        boolean same = o.blows > 0 && level.getGameTime() - o.last <= 10;
        if (blows > 1) {
            o.blows += same && o.counted ? blows - 1 : blows;
            o.counted = false;
        } else if (!same) {
            o.blows++;
            o.counted = true;
        }
        o.last = level.getGameTime();
        PoliceOfficerEntity nearest = near.stream().min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(p))).orElseThrow();
        if (o.blows < 2) {
            near.forEach(x -> x.warn(p));
            Shouts.say(level, nearest, "Hey! Step away from them, now!", 60);
        } else {
            for (PoliceOfficerEntity x : near) if (x.getTarget() == null) x.setTarget(p);
            Shouts.say(level, nearest, dangerous(p) ? "They won't stop! Shoot!" : "I warned you!", 60);
        }
    }

    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && event.getEntity().level() instanceof ServerLevel level && event.getSource().getEntity() instanceof LivingEntity by)
            struck(level, event.getEntity(), by, 1);
    }

    /** A police bullet passes the town's own people by, whoever it was meant for. */
    @SubscribeEvent
    public static void incoming(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof PoliceOfficerEntity officer && officer.getTarget() != event.getEntity() && protects(event.getEntity())
                && !(event.getEntity() instanceof Player p && inTrouble(p))) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level)) return;
        if (event.getEntity() instanceof Player p) { OFFENCES.remove(p.getUUID()); return; }   // they've paid for it
        if (event.getSource().getEntity() instanceof LivingEntity by) struck(level, event.getEntity(), by, 2);
        if (event.getEntity() instanceof PoliceOfficerEntity officer) {
            VillageMemory.Village v = VillageMemory.near(level, officer.blockPosition());
            if (v != null) BandChatter.news(level, v.bell(), "We lost " + officer.getName().getString() + " in " + v.name() + ". They're sending someone new to the station.", (int) Days.DAY * 2);
        }
    }

    // ------------------------------------------------------------------
    // Keeping them on duty
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 10) return;
        for (ServerLevel level : Villages.worlds(event.getServer())) for (VillageMemory.Village v : Shops.towns(level)) staff(level, v, false);
    }

    /** Every officer of {@code v} in the world now. */
    static List<PoliceOfficerEntity> officers(ServerLevel level, VillageMemory.Village v) {
        return level.getEntitiesOfClass(PoliceOfficerEntity.class, new AABB(v.bell()).inflate(v.reach() + 48), PoliceOfficerEntity::isAlive);
    }

    /** Gives each officer of {@code v} their place and their streets, and each empty place a new officer ({@code now}: without waiting a day). */
    static void staff(ServerLevel level, VillageMemory.Village v, boolean now) {
        List<Shops.Post> posts = Shops.posts(level, v, "officer");
        if (posts.isEmpty()) return;
        List<PoliceOfficerEntity> officers = officers(level, v);
        List<BlockPos> beat = beat(TownStructure.planAt(level, v.bell()));
        for (int i = 0; i < posts.size(); i++) {
            BlockPos at = posts.get(i).at();
            if (!level.hasChunkAt(at)) continue;
            PoliceOfficerEntity officer = officers.stream().filter(o -> at.equals(o.post)).findFirst().orElse(null);
            if (officer == null && (now || Shops.vacant(level, v, at)) && (officer = ModEntities.POLICE_OFFICER.get().create(level)) != null) {
                officer.post = at;
                officer.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, level.random.nextFloat() * 360, 0);
                level.addFreshEntity(officer);
            }
            if (officer == null) continue;
            Shops.filled(at);
            officer.desk = i == 0;
            officer.beat = beat;
        }
    }

    /** Places along the sidewalks of every street. */
    private static List<BlockPos> beat(TownPlan plan) {
        List<BlockPos> out = new ArrayList<>();
        for (TownPlan.Street s : plan.streets())
            for (int at = s.from() + 4; at <= s.to() - 4; at += TownPlan.NODE)
                for (int side : new int[] {-1, 1}) {
                    int across = s.line() + side * (s.half() + 1);
                    out.add((s.east() ? plan.at(at, across) : plan.at(across, at)).atY(Math.ceilDiv(s.height(at), 2)));
                }
        return out;
    }

    // ------------------------------------------------------------------
    // The admin console
    // ------------------------------------------------------------------

    /** Forgives everyone and holsters every gun. How many were in trouble. */
    public static int standDown(MinecraftServer server) {
        int n = OFFENCES.size();
        OFFENCES.clear();
        for (ServerLevel level : server.getAllLevels())
            for (Entity e : level.getAllEntities()) if (e instanceof PoliceOfficerEntity officer) officer.standDown();
        return n;
    }

    public static boolean anyoneInTrouble() { return !OFFENCES.isEmpty(); }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { OFFENCES.clear(); }
}
