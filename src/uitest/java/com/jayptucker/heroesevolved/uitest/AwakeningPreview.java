package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.events.AwakeningService;
import com.jayptucker.heroesevolved.intro.PowerIntroHistory;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.intro.TimeAwakening;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A live run through every power's awakening (flag {@code heroes.preview.awakening}), to watch rather than photograph.
 * Each scene gives the player a dormant power, puts them (or their wolf) in the danger it answers, and lets the real
 * danger rules wake it: husks wearing them down, a creeper hissing, a forty-block drop, a lava pit, a flooded shaft.
 * A title names the power and the danger. The run ends on Space-Time stopping time for a creeper, and the Odessa vision
 * that follows; the game stays open afterwards. {@code -Ponly=cryokinesis,time_manipulation} keeps some scenes.
 * <p>
 * {@code -Pphotos} starts in first person instead and photographs every scene as the awakening plays (into
 * {@code build/awakening-preview/screenshots/}). Superspeed's: the moment it wakes, the charge, the run, the gust and
 * the view back home. Every other power's: the charge, the release and after, plus its own beats (Geokinesis's rocks
 * hovering and thrown, its shell's warning and burst; Flight's take-off; a breach; the wave and the geysers; the strike,
 * follow-ups and discharge or the chain; an empath's copy), checking the view is outside the owner (the Ultimate
 * camera) while it charges and releases. Hydrokinesis's scenes get a pool to wake by; the empath's copy scene a gifted
 * pyrokinetic villager standing by.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AwakeningPreview {
    private enum Danger { FIGHT, ALLY, COPY, BLAST, FALL, LAVA, DROWN, SHOT, BIG, DAWN }

    private record Scene(String power, Danger danger, String what) {}

    private static final List<Scene> ALL = List.of(
            // Every power answers a fight it is losing.
            new Scene("superspeed", Danger.FIGHT, "Losing a fight: it cuts them down"),
            new Scene("superspeed", Danger.ALLY, "Your wolf is going down 14 blocks away"),
            new Scene("flight", Danger.FIGHT, "Losing a fight under open sky"),
            new Scene("flight", Danger.ALLY, "Your wolf is going down"),
            new Scene("cryokinesis", Danger.FIGHT, "Losing a fight"),
            new Scene("pyrokinesis", Danger.FIGHT, "Losing a fight"),
            new Scene("electrokinesis", Danger.FIGHT, "Losing a fight"),
            new Scene("quake", Danger.FIGHT, "Losing a fight"),
            new Scene("telekinesis", Danger.FIGHT, "Losing a fight"),
            new Scene("telepathy", Danger.FIGHT, "Losing a fight: they turn on each other"),
            new Scene("sonic_resonance", Danger.FIGHT, "Losing a fight"),
            new Scene("invisibility", Danger.FIGHT, "Losing a fight"),
            new Scene("phasing", Danger.FIGHT, "Losing a fight"),
            new Scene("empathic_mimicry", Danger.FIGHT, "Losing a fight"),
            new Scene("regeneration", Danger.FIGHT, "Losing a fight"),
            new Scene("matter_assembly", Danger.FIGHT, "Losing a fight"),
            new Scene("vibe", Danger.FIGHT, "Losing a fight"),
            new Scene("shapeshifting", Danger.FIGHT, "Losing a fight"),
            new Scene("hydrokinesis", Danger.FIGHT, "Losing a fight"),
            new Scene("empathic_mimicry", Danger.COPY, "Losing a fight beside a pyrokinetic: it wakes as theirs"),
            // For an ally (December 2026): each power's own way of saving someone else.
            new Scene("phasing", Danger.ALLY, "Your wolf is going down: a shell of rock"),
            new Scene("invisibility", Danger.ALLY, "Your wolf is going down: a shield that bursts"),
            new Scene("electrokinesis", Danger.ALLY, "Your wolf is going down: a chain of lightning"),
            new Scene("telepathy", Danger.ALLY, "Your wolf is going down: they turn on each other"),
            new Scene("hydrokinesis", Danger.ALLY, "Your wolf is going down: geysers"),
            new Scene("vibe", Danger.ALLY, "Your wolf is going down: a breach brings it to you"),
            new Scene("quake", Danger.ALLY, "Your wolf is going down: the ground crushes them"),
            new Scene("cryokinesis", Danger.ALLY, "Your wolf is going down: everything round it freezes"),
            new Scene("sonic_resonance", Danger.ALLY, "Your wolf is going down: a circular blast"),
            new Scene("pyrokinesis", Danger.ALLY, "Your wolf is going down: a ring of fire round it"),
            // The new dangers.
            new Scene("telekinesis", Danger.BLAST, "A creeper is about to go off: thrown at the sky"),
            new Scene("cryokinesis", Danger.BLAST, "A creeper is about to go off: frozen, fuse run back"),
            new Scene("sonic_resonance", Danger.BLAST, "A creeper is about to go off: screamed away"),
            new Scene("telekinesis", Danger.FALL, "Falling forty blocks: caught in mid-air"),
            new Scene("cryokinesis", Danger.FALL, "Falling forty blocks: a drift of powder snow"),
            new Scene("hydrokinesis", Danger.FALL, "Falling forty blocks: a pool to land in"),
            new Scene("matter_assembly", Danger.FALL, "Falling forty blocks: a platform underfoot"),
            new Scene("flight", Danger.FALL, "Falling forty blocks: you fly instead"),
            new Scene("cryokinesis", Danger.LAVA, "Standing in lava: it sets into obsidian"),
            new Scene("hydrokinesis", Danger.LAVA, "Standing in lava: water from nowhere"),
            new Scene("pyrokinesis", Danger.LAVA, "Standing in lava: it doesn't burn you"),
            new Scene("hydrokinesis", Danger.DROWN, "Out of air at the bottom of a shaft"),
            new Scene("radiation", Danger.FIGHT, "Losing a fight: thirty seconds you can't hold in"),
            // The new world's (2.0): each photographed as a strip, a frame every four ticks. (Redshift, Aurora and Sunborn wake in Chapter One's story.)
            new Scene("heavyweight", Danger.FIGHT, "Losing a fight"),
            new Scene("heavyweight", Danger.SHOT, "An archer has them"),
            new Scene("heavyweight", Danger.BLAST, "A creeper is about to go off"),
            new Scene("heavyweight", Danger.ALLY, "Your wolf is going down"),
            new Scene("heavyweight", Danger.BIG, "A ravager has them"),
            new Scene("heavyweight", Danger.DAWN, "Nothing woke it: the first dawn"),
            new Scene("shade", Danger.FIGHT, "Losing a fight"),
            new Scene("shade", Danger.SHOT, "An archer has them"),
            new Scene("shade", Danger.BLAST, "A creeper is about to go off"),
            new Scene("shade", Danger.DAWN, "Nothing woke it: the first dawn"),
            new Scene("overgrowth", Danger.FIGHT, "Losing a fight"),
            new Scene("overgrowth", Danger.SHOT, "An archer has them"),
            new Scene("overgrowth", Danger.BLAST, "A creeper is about to go off"),
            new Scene("overgrowth", Danger.ALLY, "Your wolf is going down"),
            new Scene("overgrowth", Danger.DAWN, "Nothing woke it: the first dawn"),
            new Scene("entropy", Danger.FIGHT, "Losing a fight"),
            new Scene("entropy", Danger.SHOT, "An archer has them"),
            new Scene("entropy", Danger.BLAST, "A creeper is about to go off"),
            new Scene("entropy", Danger.DAWN, "Nothing woke it: the first dawn"),
            new Scene("mirage", Danger.FIGHT, "Losing a fight"),
            new Scene("mirage", Danger.SHOT, "An archer has them"),
            new Scene("mirage", Danger.BLAST, "A creeper is about to go off"),
            new Scene("mirage", Danger.DAWN, "Nothing woke it: the first dawn"),
            // The heart stops: only for the bearer's own life, whatever is ending it.
            new Scene("worldwalking", Danger.FIGHT, "Losing a fight: your heart stops, and so does everything"),
            new Scene("worldwalking", Danger.BLAST, "A creeper is about to go off: your heart stops first"),
            // Last: time stops, then the vision.
            new Scene("time_manipulation", Danger.BLAST, "A creeper is about to go off: time stops"));

    /** Scenes stand in a line well away from the spawn bunker, each on fresh ground (Quake and Radiation leave craters). */
    private static final int ORIGIN = 400, SPACING = 64, GROUND = -60;
    private static final int SETTLE = 50, TIMEOUT = 20 * 30, RADIATION_TIMEOUT = 20 * 45, AFTER = 50;

    private static final List<Entity> ACTORS = new ArrayList<>();
    private static List<Scene> scenes;
    private static boolean started, ready, finished, visionLogged, surgeSeen;
    /** Client ticks left before the game closes itself once every scene has played. */
    private static int closing = -1;
    private static int startup, age, index = -1, sceneAge, awokeAt = -1, quietFor;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.awakening"); }

    private static boolean photos() { return Boolean.getBoolean("heroes.preview.awakening.photos"); }

    /** The photograph to take on the next frame, and how many were taken. */
    private static final java.util.Queue<String> pending = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static int taken, asked;

    // ------------------------------------------------------------------
    // Client: open a fresh flat world, get the player out of the prologue
    // ------------------------------------------------------------------

    @SubscribeEvent public static void client(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Awakenings-" + System.currentTimeMillis(),
                    new LevelSettings("Awakening Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules,
                            WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),
                    mc.screen);
        }
        if (closing >= 0 && --closing <= 0) PreviewQuiet.quit();
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        ++age;
        if (age == 104) server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
        if (age == 110) {
            mc.options.setCameraType(photos() ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.getServer().setDifficulty(Difficulty.NORMAL, true);
                p.serverLevel().getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, p.getServer());
                p.getServer().overworld().setDayTime(6000);
                ready = true;
            });
        }
    }

    private static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    // ------------------------------------------------------------------
    // Server: one scene at a time
    // ------------------------------------------------------------------

    @SubscribeEvent public static void server(ServerTickEvent.Post event) {
        if (!on() || !ready || finished) return;
        MinecraftServer server = event.getServer();
        if (server.getPlayerList().getPlayers().isEmpty()) return;
        ServerPlayer p = server.getPlayerList().getPlayers().getFirst();
        if (scenes == null) scenes = chosen();
        if (index < 0 || done(p)) {
            if (++index >= scenes.size()) { finish(p); return; }
            begin(p, scenes.get(index));
        }
        Scene scene = scenes.get(index);
        ++sceneAge;
        if (p.isDeadOrDying() && !diedIn.contains(index)) {
            diedIn.add(index);
            PreviewQuiet.check("AWAKENING", false, scene.power + " " + scene.danger + ": the owner survives the scene");
        }
        if (sceneAge == SETTLE) danger(p, scene);
        if (sceneAge > SETTLE) during(p, scene);
    }

    private static List<Scene> chosen() {
        String only = System.getProperty("heroes.preview.awakening.only", "");
        if (only.isBlank()) return ALL;
        Set<String> keep = Arrays.stream(only.split(",")).map(String::trim).collect(Collectors.toSet());
        String dangers = System.getProperty("heroes.preview.awakening.danger", "").toUpperCase();
        return ALL.stream().filter(scene -> keep.contains(scene.power) && (dangers.isBlank() || List.of(dangers.split(",")).contains(scene.danger.name()))).toList();
    }

    private static boolean dormant(ServerPlayer p) { return AwakeningService.hasDormantPower(p); }

    /** Over once the power woke, its intro (and any rescue or stop) has ended, and a moment has passed to see it. */
    private static boolean done(ServerPlayer p) {
        Scene scene = scenes.get(index);
        int limit = scene.power.equals("radiation") ? RADIATION_TIMEOUT : TIMEOUT;
        if (sceneAge > limit) {
            log("scene " + (index + 1) + " " + scene.power + " " + scene.danger + " TIMED OUT (woke=" + !dormant(p) + ")");
            return true;
        }
        if (awokeAt < 0) return false;
        boolean surging = com.jayptucker.heroesevolved.intro.Surge.active(p);
        if (surging != surgeSeen) {
            surgeSeen = surging;
            log((surging ? "surge started: " : "surge over: ") + scene.power + " at scene tick " + sceneAge);
        }
        if (PowerIntroService.isActive(p) || TimeAwakening.stopping(p)) { quietFor = 0; return false; }
        // Its awakening has played: the stand-in only waits now, and an idle body would be beaten by whatever the
        // release left standing (Quake's survivors, everything searching for an Invisible one when the fade ends).
        p.setInvulnerable(true);
        if (surging) { quietFor = 0; return false; }
        return ++quietFor > after(scene);
    }

    /** How long a scene stays after its intro ends: long enough for an ally's shell or shield to burst. */
    private static int after(Scene scene) {
        if (scene.danger != Danger.ALLY) return AFTER;
        return switch (scene.power) {
            case "phasing" -> com.jayptucker.heroesevolved.phasing.EarthGeometry.SHELL_TICKS + 30;
            case "invisibility" -> 230;
            default -> AFTER;
        };
    }

    private static void begin(ServerPlayer p, Scene scene) {
        sceneAge = 0;
        awokeAt = -1;
        quietFor = 0;
        acts = null;
        clearActors();
        PowerIntroService.forget(p);
        AwakeningService.forget(p);
        PlayerAbilityService.removeAssignedAbility(p);
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, PowerIntroHistory.empty());
        ResourceLocation power = ResourceLocation.fromNamespaceAndPath("heroesevolved", scene.power);
        boolean assigned = PlayerAbilityService.assignDormantAbility(p, power);
        // The Odessa vision isn't what this run is checking: mark it seen, so time stops and starts again right here.
        p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
        ServerLevel world = p.getServer().overworld();
        // (A low sun for the new ones: a shadow to see, and a sky with some colour in it.)
        world.setDayTime(strip(scene) ? 2500 : 6000);
        Vec3 spot = spot();
        p.teleportTo(world, spot.x, spot.y, spot.z, 0, 10);
        p.setDeltaMovement(Vec3.ZERO);
        heal(p);
        title(p, Component.translatable("ability.heroesevolved." + scene.power).withStyle(ChatFormatting.GOLD),
                Component.literal(scene.what).withStyle(ChatFormatting.GRAY));
        p.sendSystemMessage(Component.literal("[" + (index + 1) + "/" + scenes.size() + "] ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.translatable("ability.heroesevolved." + scene.power).withStyle(ChatFormatting.GOLD))
                .append(Component.literal("  " + scene.what).withStyle(ChatFormatting.GRAY)));
        log("scene " + (index + 1) + "/" + scenes.size() + " " + scene.power + " " + scene.danger + " assigned=" + assigned
                + " at " + p.blockPosition() + " in " + p.level().dimension().location());
    }

    private static Vec3 spot() { return new Vec3(ORIGIN + index * SPACING + 0.5, GROUND, ORIGIN + 0.5); }

    /** Sets up the danger once the ground has loaded round the new spot. */
    private static void danger(ServerPlayer p, Scene scene) {
        ServerLevel world = p.serverLevel();
        Vec3 at = p.position();
        // Hydrokinesis wakes only with water near: a pool to the side.
        if (scene.power.equals("hydrokinesis") && scene.danger != Danger.DROWN) {
            BlockPos pool = p.blockPosition().below().offset(-6, 0, 0);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                world.setBlockAndUpdate(pool.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
            com.jayptucker.heroesevolved.intro.Danger.forgetWater();
        }
        switch (scene.danger) {
            case COPY -> {
                // A gifted pyrokinetic stands by, out of the fight, for the empath to feel.
                var keeper = com.jayptucker.heroesevolved.village.Villagers.actor(world);
                if (keeper != null) {
                    keeper.moveTo(at.x - 5, at.y, at.z + 3, 90, 0);
                    keeper.setNoAi(true);
                    keeper.setPersistenceRequired();
                    world.addFreshEntity(keeper);
                    ACTORS.add(keeper);
                    com.jayptucker.heroesevolved.gifted.GiftedMobs.bestow(keeper,
                            ResourceLocation.fromNamespaceAndPath("heroesevolved", "pyrokinesis"),
                            com.jayptucker.heroesevolved.gifted.Rarity.UNCOMMON, false,
                            com.jayptucker.heroesevolved.gifted.Gift.Origin.GUARDIAN, keeper.blockPosition(), "Mara");
                }
                p.setHealth(6);
                for (int i = 0; i < 3; i++) {
                    double angle = Math.PI * 2 * i / 3 + 0.4;
                    Mob husk = mob(world, EntityType.HUSK, at.add(Math.sin(angle) * 3.5, 0, Math.cos(angle) * 3.5 + 1.5));
                    husk.setTarget(p);
                }
            }
            case FIGHT -> {
                p.setHealth(6);
                for (int i = 0; i < 3; i++) {
                    double angle = Math.PI * 2 * i / 3 + 0.4;
                    Mob husk = mob(world, EntityType.HUSK, at.add(Math.sin(angle) * 3.5, 0, Math.cos(angle) * 3.5 + 1.5));
                    husk.setTarget(p);
                    // Something in their hands and on their backs, for the powers that go for that.
                    if (strip(scene) && i < 2) {
                        husk.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
                        husk.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
                    }
                }
            }
            case SHOT -> {
                p.setHealth(4);
                Mob archer = mob(world, EntityType.STRAY, at.add(2, 0, 11));
                archer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW));
                archer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
                archer.setTarget(p);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, archer.getEyePosition());
            }
            case BIG -> {
                p.setHealth(6);
                Mob ravager = mob(world, EntityType.RAVAGER, at.add(0, 0, 7));
                ravager.setTarget(p);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, ravager.getEyePosition());
            }
            case DAWN -> {
                world.setDayTime(200);
                PreviewQuiet.check("AWAKENING", AwakeningService.wakes(p), scene.power + " wakes by itself");
            }
            case ALLY -> {
                Wolf wolf = (Wolf) mob(world, EntityType.WOLF, at.add(0, 0, scene.power.equals("heavyweight") ? 7 : 14));
                wolf.tame(p);
                // Sitting, or it teleports to its owner at once and leaves its attackers off the frame.
                wolf.setOrderedToSit(true);
                wolf.setInSittingPose(true);
                wolf.setHealth(3);
                for (int i = 0; i < 3; i++) {
                    Mob husk = mob(world, EntityType.HUSK, wolf.position().add(Math.sin(i * 2.1) * 2, 0, Math.cos(i * 2.1) * 2));
                    husk.setNoAi(true);
                    AwakeningService.recordCombat(wolf, wolf.damageSources().mobAttack(husk));
                }
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, wolf.getEyePosition());
            }
            case BLAST -> {
                Creeper creeper = (Creeper) mob(world, EntityType.CREEPER, at.add(0, 0, 4));
                creeper.setTarget(p);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, creeper.getEyePosition());
            }
            case FALL -> p.teleportTo(world, at.x, at.y + 40, at.z, 0, 50);
            case LAVA -> {
                BlockPos center = p.blockPosition().below();
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    world.setBlockAndUpdate(center.offset(dx, 0, dz), Blocks.LAVA.defaultBlockState());
                p.setHealth(10);
            }
            case DROWN -> {
                BlockPos center = p.blockPosition().below();
                for (int dy = 0; dy < 3; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    world.setBlockAndUpdate(center.offset(dx, -dy, dz), Blocks.WATER.defaultBlockState());
                p.teleportTo(world, at.x, at.y - 3, at.z, 0, 10);
                p.setAirSupply(0);
                p.setHealth(7);
            }
        }
        log("danger staged: " + scene.danger + " health=" + p.getHealth());
    }

    private static void during(ServerPlayer p, Scene scene) {
        if (awokeAt < 0 && !dormant(p)) {
            awokeAt = sceneAge;
            log("woke " + scene.power + " after " + (sceneAge - SETTLE) + " ticks");
            // They were held where they are until it woke; from here on they can be thrown, as anybody's would be.
            ACTORS.stream().filter(net.minecraft.world.entity.monster.Monster.class::isInstance).forEach(a -> ((Mob) a).setNoAi(false));
        }
        if (p.getHealth() < 1.5F) p.setHealth(4);
        if (awokeAt >= 0) {
            if (photos() && scene.power.equals("superspeed")) film(scene, sceneAge - awokeAt);
            else if (photos()) shoot(p, scene, sceneAge - awokeAt);
            if (scene.power.equals("time_manipulation") && !visionLogged && TimeIntroService.isQueued(p)) {
                visionLogged = true;
                log("time started again and the vision is queued");
            }
            return;
        }
        // Keep the wolf's fight going, and never let the player actually die if something doesn't wake.
        if (scene.danger == Danger.ALLY && sceneAge % 40 == 0)
            for (Entity actor : ACTORS) if (actor instanceof Wolf wolf && wolf.isAlive())
                ACTORS.stream().filter(a -> a instanceof Mob && !(a instanceof Wolf)).findFirst()
                        .ifPresent(husk -> AwakeningService.recordCombat(wolf, wolf.damageSources().mobAttack((Mob) husk)));
        if (scene.danger == Danger.DROWN) p.setAirSupply(0);
    }

    /**
     * Superspeed's awakening, {@code since} server ticks after it woke: still in the eyes as it wakes, outside them while
     * it charges and runs (the Ultimate camera, letterboxed), and back in them once it is over.
     */
    private static void film(Scene scene, int since) {
        String shot = switch (since) {
            case 1 -> "1-woke";
            case 9 -> "2-charge";
            case 21 -> "3-run";
            case 29 -> "4-gust";
            case 70 -> "5-home";
            default -> null;
        };
        if (shot == null) return;
        String name = "awakening-superspeed-" + scene.danger.name().toLowerCase() + "-" + shot + ".png";
        asked++;
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            boolean outside = com.jayptucker.heroesevolved.client.UltimateCamera.playing() && !mc.options.getCameraType().isFirstPerson();
            switch (since) {
                case 9, 21, 29 -> PreviewQuiet.check("AWAKENING", outside, scene.danger + " " + shot + ": the view is outside the runner");
                case 70 -> PreviewQuiet.check("AWAKENING", !outside && mc.options.getCameraType() == CameraType.FIRST_PERSON,
                        scene.danger + " " + shot + ": back in first person");
                default -> { }
            }
            pending.add(name);
        });
    }

    /** What the awakening plays as now (an empath's copy changes it), and the tick after waking that it began. */
    private static String acts;
    private static int actsFrom;

    private record Shot(int at, String label) {}

    /** Whether the shot being taken moved the view beside the ally, to put back once it is taken. */
    private static boolean fixedView;

    /** Scenes in which the owner died (each reported once). */
    private static final Set<Integer> diedIn = new java.util.HashSet<>();

    /** The new world's awakenings are watched whole: a frame every {@link #EVERY} ticks. */
    private static boolean strip(Scene scene) { return com.jayptucker.heroesevolved.newpower.NewPowers.DRAWN.stream().anyMatch(power -> power.getPath().equals(scene.power)); }
    private static final int EVERY = Integer.getInteger("heroes.preview.awakening.every", 4);

    /** Every other power's awakening, {@code since} server ticks after it woke: see the class comment. */
    private static void shoot(ServerPlayer p, Scene scene, int since) {
        if (strip(scene)) {
            if (since % EVERY != 1 || since > 130) return;
            String name = "awakening-" + scene.power + "-" + scene.danger.name().toLowerCase() + "-t" + String.format("%03d", since) + ".png";
            asked++;
            Minecraft.getInstance().execute(() -> {
                var mc = Minecraft.getInstance();
                mc.gui.getChat().clearMessages(false);
                mc.getToasts().clear();
                pending.add(name);
            });
            return;
        }
        String now = PowerIntroService.acting(p);
        if (now != null && !now.equals(acts)) { acts = now; actsFrom = since; }
        if (acts == null) return;
        int t = since - actsFrom, c = charge(acts);
        String playing = acts;
        Entity ward = scene.danger == Danger.ALLY
                ? ACTORS.stream().filter(a -> a instanceof Wolf && a.isAlive()).findFirst().orElse(null) : null;
        Vec3 wardAt = ward == null ? null : ward.position();
        Vec3 across = ward == null ? null : ward.position().subtract(p.position()).multiply(1, 0, 1);
        for (Shot shot : shots(playing, scene.danger, c)) {
            if (shot.at != t) continue;
            String name = "awakening-" + scene.power + "-" + scene.danger.name().toLowerCase()
                    + (playing.equals(scene.power) ? "" : "-as-" + playing) + "-" + shot.label + ".png";
            boolean during = shot.at <= c + 5 && !playing.equals("time_manipulation") && !playing.equals("radiation");
            asked++;
            Minecraft.getInstance().execute(() -> {
                var mc = Minecraft.getInstance();
                boolean outside = com.jayptucker.heroesevolved.client.UltimateCamera.playing() && !mc.options.getCameraType().isFirstPerson();
                if (during) PreviewQuiet.check("AWAKENING", outside, scene.power + " " + scene.danger + " " + shot.label
                        + ": the view is outside the owner");
                PreviewQuiet.check("AWAKENING", mc.screen == null, scene.power + " " + scene.danger + " " + shot.label
                        + ": no menu is open over the view");
                // The frame itself, not the story lines and toasts over it.
                mc.gui.getChat().clearMessages(false);
                mc.getToasts().clear();
                // Once the view has come home, an ally's shell or shield is seen from beside them, not the owner's eyes.
                if (wardAt != null && !com.jayptucker.heroesevolved.client.UltimateCamera.playing()) {
                    Vec3 along = across.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : across.normalize();
                    Vec3 side = new Vec3(-along.z, 0, along.x);
                    mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    com.jayptucker.heroesevolved.client.effects.TempestCamera.fix(
                            wardAt.add(side.scale(7)).subtract(along.scale(3)).add(0, 3.5, 0), wardAt.add(0, .8, 0));
                    fixedView = true;
                }
                pending.add(name);
            });
        }
    }

    /** Ticks each power's awakening charges for (its gesture's {@code AWAKENED}). */
    private static int charge(String power) {
        return switch (power) {
            case "flight" -> com.jayptucker.heroesevolved.flight.FlightMotion.AWAKENED;
            case "phasing" -> com.jayptucker.heroesevolved.phasing.GeoMotion.AWAKENED;
            case "hydrokinesis" -> com.jayptucker.heroesevolved.hydro.HydroMotion.AWAKENED;
            case "vibe" -> com.jayptucker.heroesevolved.vibe.VibeMotion.AWAKENED;
            case "invisibility" -> com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED;
            case "electrokinesis" -> com.jayptucker.heroesevolved.electro.ElectroMotion.AWAKENED;
            case "telepathy" -> com.jayptucker.heroesevolved.telepathy.TeleMotion.AWAKENED;
            case "empathic_mimicry" -> com.jayptucker.heroesevolved.mimicry.MimicMotion.AWAKENED;
            case "pyrokinesis" -> com.jayptucker.heroesevolved.pyro.PyroMotion.AWAKENED;
            case "sonic_resonance" -> com.jayptucker.heroesevolved.sonic.SonicMotion.AWAKENED;
            case "quake" -> com.jayptucker.heroesevolved.quake.QuakeMotion.AWAKENED;
            case "cryokinesis" -> com.jayptucker.heroesevolved.cryo.CryoMotion.AWAKENED;
            case "telekinesis" -> com.jayptucker.heroesevolved.telekinesis.KineticMotion.AWAKENED;
            case "regeneration" -> com.jayptucker.heroesevolved.regeneration.RegenMotion.AWAKENED;
            case "matter_assembly" -> com.jayptucker.heroesevolved.assembly.AssemblyMotion.AWAKENED;
            case "shapeshifting" -> com.jayptucker.heroesevolved.shapeshift.ShapeMotion.AWAKENED;
            case "power_amplification" -> com.jayptucker.heroesevolved.amplify.AmpMotion.AWAKENED;
            case "radiation" -> com.jayptucker.heroesevolved.radiation.RadMotion.AWAKENED;
            case "worldwalking" -> com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion.AWAKENED;
            default -> 40;
        };
    }

    /** The moments worth a photograph in one power's awakening, in ticks from its charge beginning. */
    private static List<Shot> shots(String power, Danger danger, int c) {
        List<Shot> shots = new ArrayList<>(List.of(new Shot(c / 2, "1-charge"), new Shot(c + 5, "2-release")));
        boolean ally = danger == Danger.ALLY;
        int release = c + 1;
        switch (power) {
            case "phasing" -> {
                if (ally) {
                    int shell = com.jayptucker.heroesevolved.phasing.EarthGeometry.SHELL_TICKS;
                    shots.add(new Shot(release + 12, "3-shell"));
                    shots.add(new Shot(release + shell - 5, "4-warning"));
                    shots.add(new Shot(release + shell + 3, "5-burst"));
                } else {
                    int thrown = com.jayptucker.heroesevolved.phasing.EarthGeometry.AWAKEN_THROW;
                    shots.add(new Shot(release + thrown - 3, "3-hover"));
                    shots.add(new Shot(release + thrown + 2, "4-throw"));
                    shots.add(new Shot(release + thrown + 7, "5-out"));
                }
            }
            case "invisibility" -> {
                if (ally) {
                    shots.add(new Shot(release + 20, "3-shield"));
                    shots.add(new Shot(release + 200 + 2, "4-burst"));
                } else shots.add(new Shot(release + 16, "3-after"));
            }
            case "flight" -> {
                int watch = com.jayptucker.heroesevolved.intro.AwakeningCamera.LAUNCH_WATCH;
                shots.add(new Shot(release + watch - 3, "3-takeoff"));
                shots.add(new Shot(release + watch + 8, "4-climb"));
                shots.add(new Shot(release + watch + 16, "5-high"));
            }
            case "vibe" -> {
                shots.add(new Shot(release + 3, "3-breach"));
                shots.add(new Shot(release + com.jayptucker.heroesevolved.vibe.VibeBreaches.AWAKEN_DROP + 3, "4-through"));
            }
            case "hydrokinesis" -> {
                if (ally) shots.add(new Shot(release + com.jayptucker.heroesevolved.hydro.HydroGeometry.GEYSER_DELAY + 3, "3-geysers"));
                else {
                    shots.add(new Shot(release + 8, "3-rise"));
                    shots.add(new Shot(release + com.jayptucker.heroesevolved.hydro.HydroGeometry.AWAKEN_FLING + 3, "4-wave"));
                }
            }
            case "electrokinesis" -> {
                if (ally) shots.add(new Shot(release + 7, "3-chain"));
                else {
                    shots.add(new Shot(release + 10, "3-followup"));
                    shots.add(new Shot(release + 34, "4-discharge"));
                }
            }
            case "empathic_mimicry" -> shots.add(new Shot(c - 2, "0-peak"));
            case "worldwalking" -> {
                int on = c + com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_ON, shuts = c + com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_SHUTS;
                shots.add(new Shot(shuts - 18, "3-home"));
                shots.add(new Shot(shuts - 2, "4-reach"));
                shots.add(new Shot(shuts + 2, "5-shuts"));
                shots.add(new Shot(shuts + 5, "6-splits"));
                shots.add(new Shot(on - 1, "7-struck"));
                shots.add(new Shot(on + 3, "8-goes-on"));
                shots.add(new Shot(on + 9, "8-falls"));
                shots.add(new Shot(on + 18, "9-after"));
            }
            default -> shots.add(new Shot(release + 16, "3-after"));
        }
        return shots;
    }

    @SubscribeEvent public static void render(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
        String name = pending.poll();
        if (name == null) return;
        var mc = Minecraft.getInstance();
        try {
            var image = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget());
            var path = mc.gameDirectory.toPath().resolve("screenshots").resolve(name);
            java.nio.file.Files.createDirectories(path.getParent());
            taken++;
            log("photographed " + name);
            // (Written beside the game: a tenth of a second each on this thread made the next ones late, or missed them.)
            net.minecraft.Util.ioPool().execute(() -> {
                try (image) { image.writeToFile(path); }
                catch (Exception ex) { PreviewQuiet.report("AWAKENING FAIL screenshot " + ex); }
            });
        } catch (Exception ex) { PreviewQuiet.report("AWAKENING FAIL screenshot " + ex); }
        if (fixedView) {
            fixedView = false;
            com.jayptucker.heroesevolved.client.effects.TempestCamera.fix(null, null);
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    private static Mob mob(ServerLevel world, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = type.create(world);
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        mob.setPersistenceRequired();
        world.addFreshEntity(mob);
        ACTORS.add(mob);
        return mob;
    }

    private static void clearActors() {
        ACTORS.forEach(Entity::discard);
        ACTORS.clear();
    }

    private static void heal(ServerPlayer p) {
        p.setInvulnerable(false);
        p.removeAllEffects();
        p.clearFire();
        p.setHealth(p.getMaxHealth());
        p.setAirSupply(p.getMaxAirSupply());
        p.resetFallDistance();
        p.getFoodData().setFoodLevel(20);
        // A sword in the hand of whoever was fighting, and nothing they picked up off the last ones.
        p.getInventory().clearContent();
        p.getInventory().setItem(p.getInventory().selected, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
    }

    private static void finish(ServerPlayer p) {
        finished = true;
        clearActors();
        title(p, Component.literal("That's every awakening").withStyle(ChatFormatting.GOLD),
                Component.literal("Closing in five seconds").withStyle(ChatFormatting.GRAY));
        log("all scenes done");
        Minecraft.getInstance().execute(() -> {
            if (photos()) PreviewQuiet.check("AWAKENING", taken == asked && asked > 0, "every photograph taken (" + taken + " of " + asked + ")");
            closing = 100;
        });
    }

    private static void title(ServerPlayer p, Component title, Component subtitle) {
        // (A photograph is named for what is in it; a title across the middle only hides that.)
        if (photos()) return;
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 70, 15));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    private static void log(String what) { System.out.println("AWAKENING_PREVIEW " + what); }
}
