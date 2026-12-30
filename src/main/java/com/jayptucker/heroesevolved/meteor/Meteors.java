package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.SuperMeter;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.network.MeteorBoomPayload;
import com.jayptucker.heroesevolved.network.MeteorPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageTickets;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Every meteor in the sky: a falling star ({@link MeteorGeometry#FALL} ticks from a point far up to where it lands, its
 * blast ringed on the ground the whole way) or a great meteor coming down on a village ({@link MeteorGeometry#GREAT_FALL},
 * with a distress call). Each has a body in the sky ({@link MeteorEntity}) that powers strike (December 2026: the old
 * answer, crouching while looking at it, was no fun): every blow takes some of its rock, a great one sheds a piece that
 * falls as a star of its own at each quarter, and one broken in the sky bursts (high enough, a great one burns up; lower,
 * it falls as {@link MeteorGeometry#SHARDS} stars). Stopped time holds it where it is. Whatever is left when it lands
 * leaves a blast, a crater and Helixite meteorite, all smaller for the rock it lost.
 *
 * <p>It is heard and felt ({@link #boom}): as it nears, the ground round where it will land rumbles and shakes, harder
 * the nearer it is and the closer it comes (each client works that out from the meteor it already knows); when it lands,
 * bursts or sheds a piece, everyone in earshot hears it, late by the distance (sound crosses
 * {@link MeteorGeometry#SOUND} blocks a tick), and a landing jolts the ground first.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Meteors {
    /** The clients hear of each meteor this often, and from this far off (they are seen across the sky). */
    static final int SYNC_EVERY = 5, SEEN = 512;
    /** A great meteor's bar reaches this far; its village is gathered again this often. */
    static final int WATCH = 200, GATHER_EVERY = 40;
    static final int SHOUT_EVERY = 30, SHOUT_TICKS = 50;
    static final String[] SHOUTS = {"Look at the sky!", "It's coming down on us!", "Run!", "Get out of the ring!",
            "It's getting bigger!", "Leave everything, go!", "The sky's on fire!", "Take the children!"};

    private static final Map<Integer, Meteor> ACTIVE = new HashMap<>();
    private static int sequence;

    private Meteors() {}

    public static List<Meteor> all() { return List.copyOf(ACTIVE.values()); }

    /** The bodies of every meteor in the sky over {@code level}: what aimed power uses look for ({@code BossLocks.used}). */
    public static List<MeteorEntity> bodies(ServerLevel level) {
        List<MeteorEntity> out = new ArrayList<>();
        for (Meteor m : ACTIVE.values()) if (m.level == level && m.body != null && !m.body.isRemoved()) out.add(m.body);
        return out;
    }

    public static Meteor get(int id) { return ACTIVE.get(id); }

    // ------------------------------------------------------------------
    // Starting one
    // ------------------------------------------------------------------

    /** A falling star coming down at {@code land} (the ground there), from a random side of the sky. */
    public static Meteor drop(ServerLevel level, Vec3 land) {
        return drop(level, land, false, MeteorGeometry.FALL, level.random.nextDouble() * Math.PI * 2, null);
    }

    /** A great meteor coming down on the village round {@code near} (its bell, if it has one). */
    public static Meteor great(ServerLevel level, BlockPos near, int fall) {
        BlockPos bell = Villages.bell(level, near);
        Vec3 land = ground(level, Vec3.atBottomCenterOf(bell));
        return drop(level, land, true, fall, level.random.nextDouble() * Math.PI * 2, bell);
    }

    /**
     * A great meteor coming down at {@code land} with no village under it (December 2026, the user: "random landings",
     * "no home protection"): on open ground, whatever a player built there included, or into the sea.
     */
    public static Meteor greatAt(ServerLevel level, Vec3 land, int fall) {
        return drop(level, land, true, fall, level.random.nextDouble() * Math.PI * 2, null);
    }

    /** How far down through ice and snow a landing looks for the water under them. */
    public static final int ICE_DEPTH = 4;

    /** Whether {@code at} (a landing, on the surface) is in water: it splashes down and boils off instead of digging in. */
    public static boolean wet(ServerLevel level, Vec3 at) {
        return wet(level, BlockPos.containing(at));
    }

    /**
     * Whether {@code p} is water, or stands on water, or on ice and snow over water within {@link #ICE_DEPTH}: a frozen
     * lake is still a lake. Asked by the server and by the drawing ({@code MeteorArt}) alike. Before December 2026 only
     * open water counted, so a meteor dug a crater into a frozen lake and heaped dirt on the ice, which was left
     * floating on the water when the ice melted.
     */
    public static boolean wet(net.minecraft.world.level.Level level, BlockPos p) {
        if (!level.hasChunkAt(p)) return false;
        if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return true;
        BlockPos.MutableBlockPos q = p.below().mutable();
        for (int i = 0; i < ICE_DEPTH; i++, q.move(net.minecraft.core.Direction.DOWN)) {
            if (!level.hasChunkAt(q)) return false;
            if (level.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER)) return true;
            BlockState s = level.getBlockState(q);
            // Only the first block counts as the landing's floor; under it, only ice and snow lead on down.
            if (!s.is(net.minecraft.tags.BlockTags.ICE) && !s.is(net.minecraft.tags.BlockTags.SNOW)) return false;
        }
        return false;
    }

    /**
     * A meteor falling for {@code fall} ticks onto {@code land}, from the side of the sky at {@code azimuth}. A great one
     * calls for help (from its village, or from where it will land), holds its ground loaded and shows its bar.
     */
    public static Meteor drop(ServerLevel level, Vec3 land, boolean great, int fall, double azimuth, BlockPos bell) {
        return launch(level, MeteorGeometry.start(land, azimuth, great), land, great, fall, bell);
    }

    /**
     * A piece of the End's island coming down at {@code land} over {@code fall} ticks (docs/the-new-world.md): it came
     * through Sylar's black hole with the players and strikes near where they did, leaving a heap of End stone veined with
     * Aerolite in its crater. A falling star in every other way: anyone can strike it in the sky.
     */
    public static Meteor endChunk(ServerLevel level, Vec3 land, int fall) {
        return endChunk(level, land, fall, level.random.nextDouble() * Math.PI * 2);
    }

    /** As {@link #endChunk(ServerLevel, Vec3, int)}, coming in from {@code azimuth} (radians, as {@code MeteorGeometry.start}). */
    public static Meteor endChunk(ServerLevel level, Vec3 land, int fall, double azimuth) {
        return launch(level, MeteorGeometry.start(land, azimuth, false), land, false, fall, null, Meteor.Kind.END);
    }

    /**
     * Someone striking the ground out of the sky (newworld/Landfall): a falling star's landing, {@code strike} of its size,
     * with no meteorite in its crater, that never touches {@code who}. Drawn in the End's light ({@code Piece.LANDFALL_IMPACT}).
     */
    public static void landing(ServerLevel level, Vec3 at, net.minecraft.world.entity.Entity who, float strike) {
        boolean griefing = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        Impact.start(level, at, false, strike, griefing, false, Impact.Seat.NONE, who);
        landingSeen(level, at, strike);
        boom(level, at, false, MeteorGeometry.Boom.LANDED, strike);
    }

    /**
     * A build from the old world striking the new one (builds/BuildFalls): {@code strike} of a great meteor's landing, in the
     * hole's light, with nothing at the bottom of its crater but what is left of the build.
     */
    public static void crash(ServerLevel level, Vec3 at, float strike) { crash(level, at, strike, true, p -> false); }

    /**
     * The same; one that brings the shape of its own ground with it digs nothing itself, and fells no trees ({@code digs} false). The windows of what
     * is {@code its}, set down before the ring has got that far, aren't broken by it: what lay on them was left hanging in the air.
     */
    public static void crash(ServerLevel level, Vec3 at, float strike, boolean digs, java.util.function.LongPredicate its) {
        Impact.start(level, at, true, strike, digs && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING), false, Impact.Seat.NONE, null).keeps = its;
        SetPiecePayload.send(level, Piece.LANDFALL_IMPACT, at, at.add(0, 1, 0), MeteorGeometry.blast(true) * strike, null);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, 5, 0.5F);
        boom(level, at, true, MeteorGeometry.Boom.LANDED, strike);
    }

    /** What {@link #landing} looks and sounds like close by, with nothing dug or hurt (a showing of the fall). */
    public static void landingSeen(ServerLevel level, Vec3 at, float strike) {
        SetPiecePayload.send(level, Piece.LANDFALL_IMPACT, at, at.add(0, 1, 0), MeteorGeometry.blast(false) * strike, null);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, 2.5F, 0.6F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.5F, 0.5F);
        if (wet(level, at)) level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.WEATHER, 3, 0.5F);
    }

    private static Meteor launch(ServerLevel level, Vec3 start, Vec3 land, boolean great, int fall, BlockPos bell) {
        return launch(level, start, land, great, fall, bell, Meteor.Kind.HELIXITE);
    }

    private static Meteor launch(ServerLevel level, Vec3 start, Vec3 land, boolean great, int fall, BlockPos bell, Meteor.Kind kind) {
        // A great one far from anyone falls slower, so help can get there (EmergencyBand.grace).
        if (great) fall += EmergencyBand.grace(level, bell != null ? bell : BlockPos.containing(land));
        Meteor m = new Meteor(++sequence, level, great, start, land, fall, bell);
        m.kind = kind;
        if (great) {
            // A great meteor is raised for whoever can reach it, as a boss is for its party (BossScaling).
            float weight = 0;
            for (ServerPlayer p : level.players())
                if (!p.isSpectator() && p.position().subtract(land).horizontalDistanceSqr() <= (double) WATCH * WATCH)
                    weight += BossScaling.strength(p, MeteorGeometry.BASELINE);
            m.weight = Math.max(1, weight);
            m.maxHealth = m.health = MeteorGeometry.GREAT_HEALTH * BossScaling.healthScale(m.weight);
        }
        ACTIVE.put(m.id, m);
        // Where it lands stays loaded until it has (a player who walks off doesn't leave it falling into nothing, and its
        // crater is never carved by loading chunks in a hurry): a great one holds its whole village, a falling star its spot.
        if (!great) VillageTickets.hold(level, BlockPos.containing(land), key(m), VillageTickets.SPOT);
        if (great) {
            gather(m);
            // Its village, or (in the wild or at sea) the ground where it will land, calls and is held loaded.
            BlockPos calling = bell != null ? bell : BlockPos.containing(land);
            VillageTickets.hold(level, calling, key(m));
            m.call = EmergencyBand.call(level, calling, EmergencyBand.Trouble.METEOR, words(m), fall + 200);
            String where = bell != null ? "A great meteor is coming down on a village. Break it up in the sky, hold it back, or get everyone out."
                    : wet(level, land) ? "A great meteor is coming down into the water. Break it up in the sky or hold it back, and keep off the shore."
                    : "A great meteor is coming down in the open. Break it up in the sky, hold it back or steer it, or stay well clear.";
            for (ServerPlayer p : EmergencyBand.withRadio(watchers(m)))
                p.sendSystemMessage(Component.literal(where).withStyle(ChatFormatting.AQUA));
            level.playSound(null, land.x, land.y + 40, land.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 6.0F, 0.4F);
        }
        sync(m, false);
        return m;
    }

    /** The ground under {@code at}: the top of the highest solid column there. */
    static Vec3 ground(ServerLevel level, Vec3 at) {
        BlockPos column = BlockPos.containing(at);
        if (!level.hasChunkAt(column)) return at;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        return new Vec3(at.x, y, at.z);
    }

    // ------------------------------------------------------------------
    // Running them
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Meteor m : List.copyOf(ACTIVE.values())) if (m.level.getServer() == server) tick(m);
        Impact.tickAll(server);
    }

    static void tick(Meteor m) {
        long now = m.level.getGameTime();
        // Telekinetics holding it steer it toward their aim (MeteorGrips).
        MeteorGrips.tick(m);
        // Stopped time round its body holds it where it is (Freeze, a stopped moment), as does a Super played on it;
        // hands on it slow it. Its fall runs on what it has come, so a slowed one lands when its drawing shows it landing.
        boolean stopped = m.body != null && !m.body.isRemoved() && TimeStopService.isStopped(m.body);
        m.pace = stopped || m.strikes > 0 ? 0 : MeteorGrips.pace(m);
        m.held = m.pace <= 0;
        m.progress += m.pace;
        int steps = (int) m.progress;
        m.progress -= steps;
        m.elapsed += steps;
        if (m.elapsed >= m.fall) { impact(m); return; }
        body(m);
        // Moved, it lands somewhere else: its spot's ticket goes with it (a great one's village is held by its bell, and
        // where it was steered to by a spot of its own).
        if (now % 20 == 0) {
            if (!m.great) VillageTickets.hold(m.level, BlockPos.containing(m.land), key(m), VillageTickets.SPOT);
            else if (m.land.distanceToSqr(m.aimed) > 16 * 16) VillageTickets.hold(m.level, BlockPos.containing(m.land), landKey(m), VillageTickets.SPOT);
        }
        int left = m.left();
        // A geokinetic using their power as it comes locks the ground in its last moments, so the plates are laid as it
        // falls and the drawing finishes as it strikes.
        if (m.bracedBy == null && left <= MeteorGeometry.BRACE_LEAD) {
            ServerPlayer by = bracer(m);
            if (by != null) { m.bracedBy = by; brace(m, by); }
        }
        if (m.great) {
            if (now % GATHER_EVERY == 0) gather(m);
            if (now % 5 == 0) village(m, now);
            if (now % 20 == 0) {
                m.call.say(words(m));
                bar(m);
            }
        }
        // It roars as it comes: a rising whistle near the end. (The ground's rumble under it is each client's own:
        // client/ClientMeteors, from MeteorGeometry.rumble.)
        int roar = m.great ? 300 : 80;
        if (left < roar && now % (m.great ? 10 : 8) == 0) {
            Vec3 sky = m.sky();
            float k = 1 - left / (float) roar;
            m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.PHANTOM_SWOOP, SoundSource.WEATHER, (m.great ? 6 : 3) * (0.4F + k), 0.5F + 0.4F * k);
            m.level.playSound(null, m.land.x, m.land.y, m.land.z, SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, (m.great ? 3 : 1.5F) * k, 0.4F + 0.6F * k);
        }
        if (now % SYNC_EVERY == 0) sync(m, false);
    }

    /**
     * Its body follows it over ground whose creatures tick, and is taken away where they don't: a meteor crosses miles of
     * sky, and a body left in an unloaded chunk would be saved there or lost.
     */
    private static void body(Meteor m) {
        Vec3 sky = m.sky();
        boolean ticking = m.level.isPositionEntityTicking(BlockPos.containing(sky.x, m.land.y, sky.z));
        if (m.body != null && (m.body.isRemoved() || !ticking)) {
            if (!m.body.isRemoved()) m.body.discard();
            m.body = null;
        }
        if (m.body == null && ticking) m.body = MeteorEntity.spawn(m);
        if (m.body != null) m.body.place(sky);
    }

    /**
     * {@code amount} of a blow lands on it from {@code by} (null for no one) at {@code at}: no more than a share of its
     * health a blow ({@link MeteorGeometry#hitCap}) or a second ({@link MeteorGeometry#secondCap}), unless {@code whole}
     * (an admin's, the void's). The struck face flashes and throws chips; a great one sheds a piece as it passes each
     * quarter; at nothing left it breaks. Returns what it took.
     */
    public static float struck(Meteor m, float amount, ServerPlayer by, Vec3 at, boolean whole) {
        return struck(m, amount, by, at, whole, false);
    }

    /**
     * As {@link #struck(Meteor, float, ServerPlayer, Vec3, boolean)}; {@code power} if it was {@code by}'s power that
     * reached it, which is what rings it, heats it or shatters it hot ({@link #answer}).
     */
    public static float struck(Meteor m, float amount, ServerPlayer by, Vec3 at, boolean whole, boolean power) {
        if (!ACTIVE.containsKey(m.id) || !(amount > 0)) return 0;
        long now = m.level.getGameTime();
        // Ringing from a sonic blow, it cracks deeper under every blow, and more can come off it at once.
        float cracked = !whole && now < m.ringingUntil ? MeteorGeometry.CRACKED : 1;
        float dealt = amount * cracked;
        if (!whole) {
            if (now - m.secondStart >= 20) { m.secondStart = now; m.secondTaken = 0; }
            dealt = Math.min(dealt, MeteorGeometry.hitCap(m.maxHealth) * cracked);
            dealt = Math.min(dealt, Math.max(0, MeteorGeometry.secondCap(m.maxHealth) * cracked - m.secondTaken));
            m.secondTaken += dealt;
        }
        hit(m, at, dealt, now);
        if (dealt <= 0) {
            if (power) answer(m, by, at, now);
            return 0;
        }
        m.health = Math.max(0, m.health - dealt);
        if (by != null) {
            m.struckBy.merge(by, dealt, Float::sum);
            if (m.body != null) SuperMeter.dealt(by, m.body, dealt);
        }
        while (m.great && m.health > 0 && m.shed < MeteorGeometry.SHED.length && m.mass() <= MeteorGeometry.SHED[m.shed]) {
            m.shed++;
            piece(m);
        }
        if (m.health <= 0) { broken(m, by); return dealt; }
        if (m.body != null) m.body.mirror(m);
        // The bar is the rock: it answers the blow at once, not at its next second.
        if (m.great) m.bar.setProgress(Mth.clamp(m.mass(), 0, 1));
        if (power) answer(m, by, at, now);
        return dealt;
    }

    /**
     * What a power's touch does beyond its blow: a sonic one sets the rock ringing ({@link MeteorGeometry#RING_TICKS}, so
     * every blow cracks deeper); a firebender's leaves it white-hot ({@link MeteorGeometry#HOT_TICKS}); a cryokinetic's
     * reaching it white-hot shatters a share off it at once, past every cap (thermal shock), and cools it.
     */
    static void answer(Meteor m, ServerPlayer by, Vec3 at, long now) {
        if (by == null || !ACTIVE.containsKey(m.id)) return;
        boolean changed = false;
        if (FightingStyles.hasPower(by, ModAbilities.SONIC_RESONANCE_ID)) {
            if (now >= m.ringingUntil) {
                changed = true;
                Vec3 sky = m.sky();
                m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.BELL_RESONATE, SoundSource.WEATHER, m.great ? 5 : 2.5F, 0.6F);
            }
            m.ringingUntil = now + MeteorGeometry.RING_TICKS;
        }
        if (FightingStyles.hasPower(by, ModAbilities.PYROKINESIS_ID)) {
            changed |= now >= m.hotUntil;
            m.hotUntil = now + MeteorGeometry.HOT_TICKS;
            m.heatedBy = by;
        } else if (FightingStyles.hasPower(by, ModAbilities.CRYOKINESIS_ID) && now < m.hotUntil) {
            quench(m, by, at);
            return;
        }
        if (changed) sync(m, false);
    }

    /**
     * Thermal shock: cold on white-hot rock. A share of it ({@link MeteorGeometry#thermal}) bursts off at once in steam,
     * credited to both who heated it and who cooled it, and it is no longer hot.
     */
    static void quench(Meteor m, ServerPlayer by, Vec3 at) {
        m.hotUntil = -1000;
        float share = MeteorGeometry.thermal(m.maxHealth);
        if (m.heatedBy != null && m.heatedBy != by && !m.heatedBy.isRemoved()) m.struckBy.merge(m.heatedBy, share * 0.5F, Float::sum);
        Vec3 middle = m.body != null ? m.body.getBoundingBox().getCenter() : m.sky();
        float rock = MeteorGeometry.rock(m.great, m.mass());
        SetPiecePayload.send(m.level, Piece.METEOR_QUENCH, middle, at == null ? middle.add(0, -1, 0) : at, rock, null);
        m.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.WEATHER, m.great ? 6 : 3, 0.5F);
        m.level.playSound(null, middle.x, middle.y, middle.z, SoundEvents.GLASS_BREAK, SoundSource.WEATHER, m.great ? 5 : 2.5F, 0.5F);
        struck(m, share, by, at, true, false);
        if (ACTIVE.containsKey(m.id)) sync(m, false);
    }

    /** A blow answers on the struck face: a flash, a ring and chips (METEOR_HIT), and the crack of rock. */
    private static void hit(Meteor m, Vec3 at, float dealt, long now) {
        if (now - m.lastHitShown < 2 && dealt < m.maxHealth * 0.05F) return;
        m.lastHitShown = now;
        Vec3 middle = m.body != null ? m.body.getBoundingBox().getCenter() : m.sky();
        float rock = MeteorGeometry.rock(m.great, m.mass());
        Vec3 to = at == null ? Vec3.ZERO : at.subtract(middle);
        Vec3 face = to.lengthSqr() < 1.0E-4 ? middle.add(0, -rock, 0) : middle.add(to.normalize().scale(rock));
        int hard = Mth.clamp(Math.round(255 * dealt / Math.max(1, m.maxHealth * 0.1F)), 0, 255);
        SetPiecePayload.sendSeeded(m.level, Piece.METEOR_HIT, face, middle, rock, null, 0, hard);
        float k = hard / 255F;
        m.level.playSound(null, face.x, face.y, face.z, dealt > 0 ? SoundEvents.DEEPSLATE_BREAK : SoundEvents.STONE_HIT, SoundSource.WEATHER,
                (m.great ? 4 : 2) * (0.5F + k), 0.55F + 0.3F * m.level.random.nextFloat());
        if (dealt > 0 && k > 0.4F)
            m.level.playSound(null, face.x, face.y, face.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.WEATHER, (m.great ? 3 : 1.5F) * k, 0.5F);
    }

    /**
     * A piece breaks off a great meteor and falls as a star of its own, from where the meteor is onto ground round its
     * ring: what breaks off still comes down (fight it too, or clear the ground it rings).
     */
    private static void piece(Meteor m) {
        Vec3 sky = m.sky();
        Vec3 land = round(m, 6);
        launch(m.level, sky, land, false, pieceFall(sky, land), null);
        SetPiecePayload.send(m.level, Piece.METEOR_SHATTER, sky, m.land, MeteorGeometry.rock(m.great) * 0.5F, null);
        m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, m.great ? 3 : 2, 0.6F);
        boom(m.level, sky, m.great, MeteorGeometry.Boom.SHED, 1);
    }

    /** Ground round its ring, at least {@code least} from its middle and at most {@link MeteorGeometry#SHARD_SPREAD}. */
    private static Vec3 round(Meteor m, double least) {
        double a = m.level.random.nextDouble() * Math.PI * 2;
        double d = least + m.level.random.nextDouble() * Math.max(0, MeteorGeometry.SHARD_SPREAD - least);
        return ground(m.level, m.land.add(Math.cos(a) * d, 0, Math.sin(a) * d));
    }

    /** How long a piece takes to fall from {@code from} to {@code land}: about a block every two ticks, within bounds. */
    static int pieceFall(Vec3 from, Vec3 land) {
        return Mth.clamp((int) Math.round(from.distanceTo(land) * 2.2), MeteorGeometry.PIECE_FALL, MeteorGeometry.PIECE_FALL_MOST);
    }

    /**
     * Broken in the sky. A falling star bursts and rains its shards down. A great meteor broken {@link MeteorGeometry#BURN_UP}
     * or more over its ring burns up and is gone; lower, it falls as {@link MeteorGeometry#SHARDS} falling stars onto
     * ground round its ring. Either way its village is spared the great one, and remembers who broke it.
     */
    static void broken(Meteor m, ServerPlayer by) {
        Vec3 sky = m.sky();
        boolean high = m.height() >= MeteorGeometry.BURN_UP;
        List<ServerPlayer> watching = m.great ? watchers(m) : List.of();
        finish(m);
        // Sent by where it would have landed: set pieces reach players near their origin or target, and it broke far up.
        SetPiecePayload.send(m.level, Piece.METEOR_SHATTER, sky, m.land, MeteorGeometry.rock(m.great), null);
        m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, m.great ? 4 : 2, m.great ? 0.5F : 0.8F);
        m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.WEATHER, m.great ? 8 : 4, 0.5F);
        m.level.playSound(null, m.land.x, m.land.y, m.land.z, SoundEvents.GLASS_BREAK, SoundSource.WEATHER, 3, 0.4F);
        // The whole of what is left bursts at once: heard as far as a landing, a little softer, its air blast rattling.
        boom(m.level, sky, m.great, MeteorGeometry.Boom.BURST, 1);
        ServerPlayer credit = by != null && !by.isRemoved() ? by : m.credit();
        if (!m.great) {
            // Struck down, its shards rain where it was going, and whoever broke it learns from it.
            for (int i = 0; i < MeteorGeometry.STAR_SHARDS; i++) drop(m.level, m.land, new ItemStack(ModItems.HELIXITE_SHARD.get()));
            if (credit != null) com.jayptucker.heroesevolved.progression.MasteryService.awardWorldEvent(credit, MeteorGeometry.STAR_MASTERY);
            return;
        }
        if (!high)
            for (int i = 0; i < MeteorGeometry.SHARDS; i++) {
                Vec3 land = round(m, 6);
                launch(m.level, sky, land, false, pieceFall(sky, land), null);
            }
        // Its heart falls where it was coming down: stopping it pays better than letting it land.
        heart(m);
        // Out in the wild, the Company comes for it (company/Salvage).
        if (m.bell == null) com.jayptucker.heroesevolved.company.Salvage.landed(m.level, m.land);
        reward(m, 1);
        for (ServerPlayer p : EmergencyBand.sawOrHeard(watching, m.land))
            p.sendSystemMessage(Component.literal((high ? "It broke apart high in the sky and burned up. "
                    : "It broke apart! " + MeteorGeometry.SHARDS + " pieces are coming down instead. ")
                    + "Its heart fell where it was coming down: Helixite to gather.").withStyle(ChatFormatting.AQUA));
        if (m.bell != null)
            com.jayptucker.heroesevolved.village.VillageMemory.record(m.level, m.bell, "a great meteor",
                    com.jayptucker.heroesevolved.village.VillageMemory.Outcome.SAVED, credit, watching, m.alive(), m.village.size(), true);
    }

    /**
     * A great meteor's heart, broken out of it in the sky, falls where it was coming down: {@link MeteorGeometry#HEART_METEORITE}
     * blocks of Helixite meteorite and {@link MeteorGeometry#HEART_SHARDS} shards, about what its crater would have held.
     */
    private static void heart(Meteor m) {
        for (int i = 0; i < MeteorGeometry.HEART_METEORITE; i++) drop(m.level, m.land, new ItemStack(ModItems.HELIXITE_METEORITE.get()));
        for (int i = 0; i < MeteorGeometry.HEART_SHARDS; i++) drop(m.level, m.land, new ItemStack(ModItems.HELIXITE_SHARD.get()));
        m.level.playSound(null, m.land.x, m.land.y, m.land.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.WEATHER, 3, 0.6F);
    }

    /**
     * Everyone who struck a great meteor learns from it by their share of the rock ({@link MeteorGeometry#mastery}: a
     * boss's reward from a quarter of it up), times {@code paid}: all of it if they broke it, half if it landed anyway.
     */
    static void reward(Meteor m, float paid) {
        for (Map.Entry<ServerPlayer, Float> e : m.struckBy.entrySet()) {
            if (e.getKey().isRemoved()) continue;
            int earned = Math.round(MeteorGeometry.mastery(e.getValue(), m.maxHealth) * paid);
            com.jayptucker.heroesevolved.progression.MasteryService.awardWorldEvent(e.getKey(), earned);
        }
    }

    /**
     * The first time a player is near a great meteor (its bar reaches them), chat tells them how their own power answers
     * it and what anyone can do (Trello, November 2026: players didn't know). Returns the lines, for tests.
     */
    static List<String> teach(Meteor m, ServerPlayer p) {
        if (!m.taught.add(p.getUUID())) return List.of();
        List<String> lines = new ArrayList<>();
        String how = how(p);
        if (how != null) lines.add(how);
        String also = also(p);
        if (also != null) lines.add(also);
        lines.add("Every blow breaks some of it off, and it lands smaller. Broken high enough, it burns up; lower, its pieces still fall. "
                + "Arrows and bullets barely scratch it; explosions work.");
        boolean cannot = how == null && BossLocks.gifted(p);
        if (m.bell != null)
            lines.add((cannot ? "Your power can't break it, but anyone can save the village: " : "Anyone can save the village: ")
                    + "sneak and use a villager to carry them out of the ring.");
        else
            lines.add((cannot ? "Your power can't break it. " : "") + "Nobody lives under it, but whatever stands there goes with it: stay clear of its ring, "
                    + Math.round(MeteorGeometry.shock(true)) + " blocks out. Broken in the sky, its heart falls as Helixite.");
        for (int i = 0; i < lines.size(); i++)
            p.sendSystemMessage(Component.literal(lines.get(i)).withStyle(i == 0 && how != null ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        return lines;
    }

    /**
     * What {@code p}'s own power does to a meteor, in a line, or null if nothing: the question the lesson asks, read from
     * the lock table ({@link BossLocks}, out of reach) so it can't disagree with what the body takes.
     */
    public static String how(ServerPlayer p) {
        BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.OUT_OF_REACH);
        boolean time = FightingStyles.hasPower(p, ModAbilities.TIME_MANIPULATION_ID);
        String hold = time ? " Stop time round it to hold it in the sky." : "";
        if (key == null || key.role() == BossLocks.Role.BRING_DOWN && FightingStyles.hasPower(p, ModAbilities.TELEPATHY_ID)
                && !FightingStyles.hasPower(p, ModAbilities.MIMICRY_ID))
            return time ? hold.substring(1) : null;
        if (FightingStyles.wields(p, ModAbilities.TELEKINESIS_ID))
            return "Grip it (in your sights, up to " + (int) MeteorGeometry.GRIP_REACH + " blocks) to slow its fall and steer where it lands "
                    + "with your aim; Grip again flings it on. Every other move aimed at it breaks a piece off." + hold;
        if (key.channel() == BossLocks.Channel.AIMED)
            return "Aim your power at it: every move you use while it is in your sights breaks a piece off at once." + hold;
        return "Your power hits it " + (key.strong() ? "hard" : "well") + ": strike it in the sky before it lands." + hold;
    }

    /**
     * What else {@code p}'s power can do about a meteor, in a line, or null: ring it, heat it or cool it, brace the
     * ground, shield the village, or bring their Super to it.
     */
    public static String also(ServerPlayer p) {
        List<String> parts = new ArrayList<>();
        if (FightingStyles.hasPower(p, ModAbilities.SONIC_RESONANCE_ID))
            parts.add("your blows set it ringing, and while it rings everyone's blows crack it deeper");
        if (FightingStyles.hasPower(p, ModAbilities.PYROKINESIS_ID))
            parts.add("your blows leave it white-hot, and a cryokinetic's power then shatters a great piece off it");
        if (FightingStyles.hasPower(p, ModAbilities.CRYOKINESIS_ID))
            parts.add("your power on rock a firebender has left white-hot shatters a great piece off it");
        if (FightingStyles.hasPower(p, ModAbilities.PHASING_ID))
            parts.add("use your power inside its ring just as it lands to brace the ground: half the harm, a smaller crater");
        if (com.jayptucker.heroesevolved.radiation.NuclearShields.kind(p) != null)
            parts.add("from Power Level 10 your shield covers you and everyone within " + (int) MeteorGeometry.COVER + " blocks when its blast reaches you");
        if (MeteorStrikes.versionFor(p) != null) parts.add("your Super (Y) has a version for it: look at it within "
                + (int) MeteorGeometry.STRIKE_REACH + " blocks");
        if (parts.isEmpty()) return null;
        String joined = String.join("; ", parts);
        return Character.toUpperCase(joined.charAt(0)) + joined.substring(1) + ".";
    }

    // ------------------------------------------------------------------
    // Landing
    // ------------------------------------------------------------------

    /**
     * It lands. Its shock ring runs out from where it struck ({@link Impact}): what is inside its blast is hurt (worst at
     * the middle), thrown and set alight, what is past it shoved, and where {@code mobGriefing} allows, windows break,
     * trees are flattened and a crater is dug with its meteorite at the bottom (otherwise its shards are dropped). Blast,
     * harm and crater are smaller for the rock it lost in the sky ({@link MeteorGeometry#left}).
     */
    static void impact(Meteor m) {
        List<ServerPlayer> watching = m.great ? watchers(m) : List.of();
        finish(m);
        ServerLevel level = m.level;
        Vec3 at = m.land;
        float left = MeteorGeometry.left(m.mass());
        float blast = MeteorGeometry.blast(m.great) * left;
        boolean griefing = level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        if (griefing) {
            // A great one landing in its village: note what stood there first, to rebuild if the village lives.
            int r = Math.round(MeteorGeometry.crater(m.great) * left);
            if (m.great && m.bell != null && Villages.within(level, m.bell, BlockPos.containing(at)))
                m.site = com.jayptucker.heroesevolved.village.Rebuild.note(level, m.bell, BlockPos.containing(at).above(Math.round(r * 0.45F)), r + 1);
        }
        else if (m.kind == Meteor.Kind.END) {
            for (int i = 0; i < 3; i++) drop(level, at, new ItemStack(ModItems.RAW_AEROLITE.get()));
            drop(level, at, new ItemStack(net.minecraft.world.item.Items.END_STONE, 4));
        }
        else for (int i = 0; i < (m.great ? 14 : 3); i++) drop(level, at, new ItemStack(ModItems.HELIXITE_SHARD.get()));
        // A geokinetic using their power inside its ring as it lands braces the ground under it (usually already, in its
        // last moments: see tick).
        ServerPlayer bracer = m.bracedBy != null && m.bracedBy.isAlive() && m.bracedBy.level() == level ? m.bracedBy : bracer(m);
        if (bracer != null && bracer != m.bracedBy) brace(m, bracer);
        // The drawing's ring and dust run on the same clock as the landing (MeteorGeometry.front).
        SetPiecePayload.send(level, m.kind == Meteor.Kind.END ? Piece.END_CHUNK_IMPACT : Piece.METEOR_IMPACT, at, at.add(0, 1, 0), blast, null);
        Impact.start(level, at, m.great, left, griefing, bracer != null, m.kind == Meteor.Kind.END ? Impact.Seat.END : Impact.Seat.HELIXITE, null);
        // Only those close by hear these at once; everyone in earshot hears the boom when it reaches them.
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.WEATHER, m.great ? 3 : 2, m.great ? 0.45F : 0.8F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.WEATHER, m.great ? 6 : 2, 0.6F);
        if (wet(level, at)) {
            // Into water: a great splash, and the sea boiling off it.
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.WEATHER, m.great ? 6 : 3, 0.5F);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.WEATHER, m.great ? 6 : 3, 0.4F);
        }
        boom(level, at, m.great, MeteorGeometry.Boom.LANDED, left);
        if (m.great) {
            // Those who struck it still learn from it: half of what breaking it would have paid.
            reward(m, 0.5F);
            level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount() + 10, () -> tally(m, watching)));
        }
    }

    /**
     * Who braces the ground as {@code m} lands: a geokinetic inside its ring who can act and used their power in the last
     * {@link MeteorGeometry#BRACE_TICKS}; the nearest if more than one. Null if no one.
     */
    static ServerPlayer bracer(Meteor m) {
        double ring = MeteorGeometry.shock(m.great) * MeteorGeometry.left(m.mass());
        ServerPlayer best = null;
        for (ServerPlayer p : m.level.players()) {
            if (p.isSpectator() || !p.isAlive() || !FightingStyles.hasPower(p, ModAbilities.PHASING_ID)) continue;
            if (!com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p) || !BossLocks.usedWithin(p, MeteorGeometry.BRACE_TICKS)) continue;
            double d = p.position().distanceTo(m.land);
            if (d <= ring && (best == null || d < best.position().distanceTo(m.land))) best = p;
        }
        return best;
    }

    /** The ground locks under {@code by} and out to the landing: drawn from them, heard and felt by them. */
    private static void brace(Meteor m, ServerPlayer by) {
        SetPiecePayload.sendSeeded(m.level, Piece.METEOR_BRACE, by.position(), m.land, MeteorGeometry.blast(m.great) * MeteorGeometry.left(m.mass()), by, 0, 0);
        m.level.playSound(null, by.getX(), by.getY(), by.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 1.6F, 0.5F);
        m.level.playSound(null, by.getX(), by.getY(), by.getZ(), SoundEvents.DEEPSLATE_PLACE, SoundSource.PLAYERS, 2.0F, 0.5F);
        // A village thanks whoever did most for it: bracing the ground counts for a little.
        if (m.great) m.struckBy.merge(by, m.maxHealth * 0.05F, Float::sum);
    }

    /** The last boom sent: where, how big, what, and to whom (tests). */
    record Sent(Vec3 at, boolean great, MeteorGeometry.Boom boom, List<ServerPlayer> to) {}
    static Sent lastBoom;

    /**
     * A boom at {@code at} (a landing, a burst, a piece breaking off), from what was left of the rock ({@code left},
     * {@link MeteorGeometry#left}): sent at once to everyone in the level within earshot ({@link MeteorGeometry#heard}),
     * and each client times the jolt and the sound by its own distance ({@code client/MeteorBooms}). Returns who it was
     * sent to.
     */
    static List<ServerPlayer> boom(ServerLevel level, Vec3 at, boolean great, MeteorGeometry.Boom boom, float left) {
        double heard = MeteorGeometry.heard(great);
        MeteorBoomPayload payload = new MeteorBoomPayload(at, great, boom.ordinal(), left);
        List<ServerPlayer> to = new ArrayList<>();
        for (ServerPlayer p : level.players())
            if (!p.isRemoved() && p.getEyePosition().distanceToSqr(at) <= heard * heard) {
                PacketDistributor.sendToPlayer(p, payload);
                to.add(p);
            }
        lastBoom = new Sent(at, great, boom, List.copyOf(to));
        return to;
    }

    /** The first solid, dry block at or under {@code from}, looking at most {@code depth} down; null if there is none. */
    static BlockPos floorUnder(ServerLevel level, BlockPos from, int depth) {
        BlockPos.MutableBlockPos p = from.mutable();
        for (int i = 0; i <= depth && p.getY() >= level.getMinBuildHeight(); i++, p.move(net.minecraft.core.Direction.DOWN)) {
            if (!level.hasChunkAt(p)) return null;
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && s.getFluidState().isEmpty() && !s.getCollisionShape(level, p).isEmpty()) return p.immutable();
        }
        return null;
    }

    private static void drop(ServerLevel level, Vec3 at, ItemStack stack) {
        ItemEntity item = new ItemEntity(level, at.x, at.y + 0.5, at.z, stack);
        item.setDeltaMovement((level.random.nextDouble() - 0.5) * 0.3, 0.3, (level.random.nextDouble() - 0.5) * 0.3);
        level.addFreshEntity(item);
    }

    private static void tally(Meteor m, List<ServerPlayer> watching) {
        int alive = m.alive(), all = m.village.size();
        boolean everyone = alive == all;
        boolean clear = m.bell != null && m.land.subtract(Vec3.atBottomCenterOf(m.bell)).horizontalDistance()
                > MeteorGeometry.GREAT_BLAST + Villages.RADIUS * 0.5;
        if (m.bell != null) {
            var outcome = all > 0 && alive == 0 ? com.jayptucker.heroesevolved.village.VillageMemory.Outcome.FALLEN
                    : everyone || clear ? com.jayptucker.heroesevolved.village.VillageMemory.Outcome.SAVED
                    : com.jayptucker.heroesevolved.village.VillageMemory.Outcome.HIT;
            // Mastery was paid by each striker's share of the rock ({@link #reward}); the village thanks the rest.
            com.jayptucker.heroesevolved.village.VillageMemory.record(m.level, m.bell, "a great meteor", outcome, m.credit(), watching, alive, all, true);
            if (m.site != null) {
                if (outcome == com.jayptucker.heroesevolved.village.VillageMemory.Outcome.FALLEN) com.jayptucker.heroesevolved.village.Rebuild.drop(m.level, m.site);
                else com.jayptucker.heroesevolved.village.Rebuild.begin(m.level, m.site);
            }
        }
        List<ServerPlayer> told = m.bell == null ? EmergencyBand.sawOrHeard(watching, m.land) : EmergencyBand.sawOrHeard(watching, m.land, Vec3.atCenterOf(m.bell));
        if (m.bell == null) {
            // In the wild or at sea: no village to count, only where it came down.
            boolean dug = m.level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
            String where = (m.mass() < 0.5F ? "What was left of it" : "It") + (wet(m.level, m.land)
                    ? " came down in the water and boiled off in steam." + (dug ? " Its meteorite lies on the bottom." : "")
                    : " came down in the open." + (dug ? " Its meteorite is in the crater." : " Its Helixite lies where it struck."));
            for (ServerPlayer p : told) if (!p.isRemoved()) p.sendSystemMessage(Component.literal(where).withStyle(ChatFormatting.GOLD));
            // On dry ground, the Company comes to dig it out (company/Salvage).
            com.jayptucker.heroesevolved.company.Salvage.landed(m.level, m.land);
            return;
        }
        String head = clear ? "It came down clear of the village. " : m.mass() < 0.5F ? "What was left of it came down on the village. " : "It came down on the village. ";
        for (ServerPlayer p : watching) {
            if (p.isRemoved()) continue;
            if (told.contains(p)) p.sendSystemMessage(Component.literal(head + (all == 0 ? "" : everyone ? "All " + all + " of the village lived." : alive + " of " + all + " of the village lived."))
                    .withStyle(everyone ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
    }

    // ------------------------------------------------------------------
    // A great meteor's village
    // ------------------------------------------------------------------

    static void gather(Meteor m) {
        if (m.bell != null) for (Villager v : Villages.members(m.level, m.bell)) m.village.add(v.getUUID());
    }

    /** Its village inside the ring glows and runs from it, and someone near a player shouts. */
    private static void village(Meteor m, long now) {
        double reach = MeteorGeometry.GREAT_BLAST + 4;
        List<Villager> danger = new ArrayList<>();
        for (UUID id : m.village) {
            if (!(m.level.getEntity(id) instanceof Villager v) || !v.isAlive() || EntityCarryService.isBeingCarried(v)) continue;
            if (v.position().subtract(m.land).horizontalDistanceSqr() > reach * reach) continue;
            danger.add(v);
            v.addEffect(new MobEffectInstance(MobEffects.GLOWING, 20, 0, false, false, false));
            Shouts.runFrom(v, m.land, reach + 10);
        }
        if (now >= m.nextShout && !danger.isEmpty()) {
            List<Villager> heard = danger.stream().filter(v -> m.level.players().stream()
                    .anyMatch(p -> !p.isSpectator() && p.distanceToSqr(v) <= 32 * 32)).toList();
            if (!heard.isEmpty())
                Shouts.say(m.level, heard.get(m.level.random.nextInt(heard.size())),
                        SHOUTS[m.shouts++ == 0 ? 0 : m.level.random.nextInt(SHOUTS.length)], SHOUT_TICKS);
            m.nextShout = now + SHOUT_EVERY;
        }
    }

    /** The bar is the rock: what is left of it, with the time to landing, whether it is held, and the village. */
    private static void bar(Meteor m) {
        int seconds = (m.left() + 19) / 20;
        m.bar.setName(Component.literal("Great meteor  " + seconds / 60 + ":" + String.format("%02d", seconds % 60)
                + "   Rock " + Math.max(1, Math.round(m.mass() * 100)) + "%" + (m.held ? "   Held" : m.grips.isEmpty() ? "" : "   Slowed")
                + (m.bell != null ? "     Village " + m.alive() + "/" + m.village.size() : wet(m.level, m.land) ? "     Into the sea" : "     In the open")));
        m.bar.setProgress(Mth.clamp(m.mass(), 0, 1));
        m.bar.setColor(m.left() < 400 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE);
        Set<ServerPlayer> near = new HashSet<>(watchers(m));
        for (ServerPlayer p : List.copyOf(m.bar.getPlayers())) if (!near.contains(p)) m.bar.removePlayer(p);
        for (ServerPlayer p : near) m.bar.addPlayer(p);
        // How to stop it, once each: for those who hear of it on a radio or come near enough to see it.
        for (ServerPlayer p : EmergencyBand.sawOrHeard(near, m.land)) teach(m, p);
    }

    private static Component words(Meteor m) {
        int seconds = (m.left() + 19) / 20;
        String said = m.bell != null ? "I see something in the sky! It's coming right for us! Please, send help! "
                : wet(m.level, m.land) ? "Something huge is coming down in the water! Get off the shore! "
                : "Something huge is coming down out here in the open! Stay clear! ";
        return Component.literal(said + seconds / 60 + ":" + String.format("%02d", seconds % 60));
    }

    static List<ServerPlayer> watchers(Meteor m) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : m.level.players())
            if (!p.isSpectator() && p.position().subtract(m.land).horizontalDistanceSqr() <= (double) WATCH * WATCH) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------
    // Ending
    // ------------------------------------------------------------------

    /** It is gone from the sky: stop everything it set going. */
    private static void finish(Meteor m) {
        ACTIVE.remove(m.id);
        if (m.body != null && !m.body.isRemoved()) m.body.discard();
        if (m.call != null) EmergencyBand.end(m.call);
        MeteorGrips.forget(m);
        MeteorStrikes.forget(m);
        VillageTickets.release(key(m));
        VillageTickets.release(landKey(m));
        m.bar.removeAllPlayers();
        for (UUID id : m.village) if (m.level.getEntity(id) instanceof Villager v) v.removeEffect(MobEffects.GLOWING);
        sync(m, true);
    }

    /** Burns it up harmlessly (admins, tests). */
    public static void cancel(Meteor m) { if (ACTIVE.containsKey(m.id)) finish(m); }

    public static int cancelAll() {
        List<Meteor> all = all();
        for (Meteor m : all) finish(m);
        return all.size();
    }

    /**
     * Breaks the meteor in {@code level} nearest {@code from} in the sky, as if struck down by no one (admins: to see a
     * break and its pieces). Returns what happened, or null if no meteor is falling there.
     */
    public static String breakNearest(ServerLevel level, Vec3 from) {
        Meteor nearest = null;
        for (Meteor m : all())
            if (m.level == level && (nearest == null || m.sky().distanceToSqr(from) < nearest.sky().distanceToSqr(from))) nearest = m;
        if (nearest == null) return null;
        Meteor m = nearest;
        boolean high = m.height() >= MeteorGeometry.BURN_UP;
        long up = Math.round(m.height());
        struck(m, m.health + 1, null, m.sky(), true);
        return (m.great ? "The great meteor" : "The falling star") + " broke apart " + up + " blocks up"
                + (m.great ? high ? " and burned up." : "; its pieces are falling." : ".");
    }

    /** Brings its landing forward: {@code ticks} left (tests, previews). */
    public static void hurry(Meteor m, int ticks) { m.elapsed = Math.max(m.elapsed, m.fall - Math.max(1, ticks)); m.progress = 0; }

    /** Sets how far it has fallen (previews). */
    public static void fallen(Meteor m, float fallen) { m.elapsed = Math.round(m.fall * Mth.clamp(fallen, 0, 0.999F)); }

    private static String key(Meteor m) { return "meteor:" + m.id; }
    private static String landKey(Meteor m) { return "meteor:" + m.id + "/land"; }

    /** Tells everyone who can see it where it is. */
    static void sync(Meteor m, boolean ended) {
        List<Integer> grips = new ArrayList<>();
        for (ServerPlayer p : m.grips) if (grips.size() < MeteorPayload.MOST_GRIPS) grips.add(p.getId());
        int marks = (m.hot() ? MeteorPayload.HOT : 0) | (m.ringing() ? MeteorPayload.RINGING : 0) | (m.kind == Meteor.Kind.END ? MeteorPayload.END : 0);
        MeteorPayload payload = new MeteorPayload(m.id, m.body == null || m.body.isRemoved() ? -1 : m.body.getId(), m.great, m.start, m.land,
                m.elapsed + m.progress, m.fall, m.pace, m.mass(), marks, grips, ended);
        for (ServerPlayer p : m.level.players())
            if (ended || p.position().distanceToSqr(m.land) <= (double) SEEN * SEEN) PacketDistributor.sendToPlayer(p, payload);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        UUID id = event.getEntity().getUUID();
        for (Meteor m : ACTIVE.values()) if (m.village.contains(id)) m.dead.add(id);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { clear(); }

    public static void clear() {
        for (Meteor m : List.copyOf(ACTIVE.values())) finish(m);
        ACTIVE.clear();
        MeteorGrips.clear();
        Impact.clear();
    }

    /** One line for admins. */
    public static String describe() {
        List<Meteor> all = all();
        long great = all.stream().filter(Meteor::great).count();
        StringBuilder out = new StringBuilder(all.isEmpty() ? "No meteors in the sky" : all.size() + " meteor(s) in the sky" + (great > 0 ? ", " + great + " great" : ""));
        for (Meteor m : all) if (m.great)
            out.append(" (great: rock ").append(Math.round(m.mass() * 100)).append("% of ").append(Math.round(m.maxHealth))
                    .append(", ").append((m.left() + 19) / 20).append(" s left)");
        out.append(".");
        // A landing still under way: its ring running out, its crater being dug.
        for (Impact i : Impact.running()) out.append(" Landing: ").append(i.describe()).append(".");
        return out.toString();
    }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, path); }
}
