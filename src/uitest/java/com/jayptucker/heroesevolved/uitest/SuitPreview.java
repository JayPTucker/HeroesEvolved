package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.client.BurnClient;
import com.jayptucker.heroesevolved.hazard.BodyBurn;
import com.jayptucker.heroesevolved.hazard.HazardDamage;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorMenu;
import com.jayptucker.heroesevolved.hazard.SuitItems;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.EclipseArmour;
import com.jayptucker.heroesevolved.helix.HelixItems;
import com.jayptucker.heroesevolved.radiation.MeltdownField;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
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
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Photographs the protective suits (worn, on stands, dyed; each suit up close from the front, back, side and at the
 * head; pieces alone and mixed; copies of the player wearing the suit: afterimages, time ghosts, Arc Step's facade, a
 * temporal echo), a player's skin burning away, a meltdown's field and shock waves on a scattered patch
 * of ground, a body burning away, the Suit Fabricator's screen and the new blocks (flag {@code heroes.preview.suits};
 * with {@code heroes.preview.suits.only}, from {@code -PsuitsOnly}, it stops after the suits). Shots go to
 * {@code build/suit-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SuitPreview {
    private static final int STAGE = 150;
    private static boolean started;
    private static int startup, age;
    private static String capture;
    private static final Vec3 ANCHOR = new Vec3(STAGE + .5, -60, STAGE + .5);
    private static final List<net.minecraft.world.entity.Entity> PROPS = new ArrayList<>();
    private static volatile LivingEntity core;
    private static volatile int coreAge;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.suits"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    private static ServerLevel world(ServerPlayer p) { return p.getServer().overworld(); }

    private static void log(String what) { System.out.println("SUIT_PREVIEW " + what); }

    private static volatile int pigId = -1;
    private static volatile float serverBurn = -1;
    private static int grownAt = -1;

    private static void failed(String what) { PreviewQuiet.report("SUIT_PREVIEW FAIL " + what); }

    /** The player's own burn survives a change of world: the client forgets the old world's bodies, and is told again. */
    private static void drawnBurnt(Minecraft mc, String where) {
        float burnt = BurnClient.level(mc.player, 1);
        boolean ok = burnt > 0.3F && burnt < 0.65F && mc.screen == null;
        log("still drawn burnt " + where + " " + (ok ? "PASS" : "FAIL") + " (" + burnt + ", in " + mc.level.dimension().location()
                + (mc.screen == null ? "" : ", still loading") + ")");
        if (!ok) failed("the player's burn was lost " + where + ": " + burnt);
    }

    private static void side(Vec3 at, Vec3 look) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSingleplayerServer().execute(() -> mc.execute(() -> TempestCamera.fix(at, look)));
    }

    private static void suit(LivingEntity e, boolean velocity, int dye) {
        ItemStack[] pieces = velocity
                ? new ItemStack[] {new ItemStack(SuitItems.VELOCITY_COWL.get()), new ItemStack(SuitItems.VELOCITY_SUIT.get()),
                        new ItemStack(SuitItems.VELOCITY_LEGGINGS.get()), new ItemStack(SuitItems.VELOCITY_BOOTS.get())}
                : new ItemStack[] {new ItemStack(SuitItems.RADIATION_HOOD.get()), new ItemStack(SuitItems.RADIATION_COAT.get()),
                        new ItemStack(SuitItems.RADIATION_TROUSERS.get()), new ItemStack(SuitItems.RADIATION_BOOTS.get())};
        if (dye >= 0) for (ItemStack s : pieces) s.set(DataComponents.DYED_COLOR, new DyedItemColor(dye, false));
        e.setItemSlot(EquipmentSlot.HEAD, pieces[0]);
        e.setItemSlot(EquipmentSlot.CHEST, pieces[1]);
        e.setItemSlot(EquipmentSlot.LEGS, pieces[2]);
        e.setItemSlot(EquipmentSlot.FEET, pieces[3]);
    }

    private static ArmorStand stand(ServerPlayer p, double dx, double dz, boolean velocity, int dye) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, world(p));
        stand.moveTo(ANCHOR.x + dx, -60, ANCHOR.z + dz, 0, 0);
        stand.setShowArms(true);
        suit(stand, velocity, dye);
        world(p).addFreshEntity(stand);
        PROPS.add(stand);
        return stand;
    }

    private static Mob actor(ServerPlayer p, EntityType<? extends Mob> type, double dx, double dz) {
        Mob mob = type.create(world(p));
        mob.setNoAi(true);
        mob.moveTo(ANCHOR.x + dx, -60, ANCHOR.z + dz, 180, 0);
        world(p).addFreshEntity(mob);
        PROPS.add(mob);
        return mob;
    }

    private static void clear() {
        PROPS.forEach(net.minecraft.world.entity.Entity::discard);
        PROPS.clear();
    }

    /** A patch of ground with things to burn: grass, flowers, a pool, sand, a little tree. */
    private static void garden(ServerPlayer p, int cx, int cz) {
        ServerLevel level = world(p);
        var random = level.random;
        for (int dx = -9; dx <= 9; dx++)
            for (int dz = -9; dz <= 9; dz++) {
                BlockPos ground = new BlockPos(cx + dx, -61, cz + dz), above = ground.above();
                int r = random.nextInt(10);
                if (Math.abs(dx - 5) <= 1 && Math.abs(dz + 4) <= 1) level.setBlockAndUpdate(ground, Blocks.WATER.defaultBlockState());
                else if (dx <= -4 && dz >= 3) level.setBlockAndUpdate(ground, Blocks.SAND.defaultBlockState());
                else if (r < 3) level.setBlockAndUpdate(above, Blocks.SHORT_GRASS.defaultBlockState());
                else if (r == 3) level.setBlockAndUpdate(above, Blocks.POPPY.defaultBlockState());
                else if (r == 4) level.setBlockAndUpdate(above, Blocks.COBBLESTONE.defaultBlockState());
            }
        for (int y = -60; y <= -57; y++) level.setBlockAndUpdate(new BlockPos(cx - 5, y, cz - 5), Blocks.OAK_LOG.defaultBlockState());
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            level.setBlockAndUpdate(new BlockPos(cx - 5 + dx, -56, cz - 5 + dz), Blocks.OAK_LEAVES.defaultBlockState());
    }

    @SubscribeEvent public static void serverTick(ServerTickEvent.Post event) {
        LivingEntity c = core;
        if (c == null || !c.isAlive()) return;
        coreAge++;
        MeltdownField.tick(c, Math.min(1, 0.55F + coreAge / 160F), false);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(70);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.options.renderDistance().set(6);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Suits-" + System.currentTimeMillis(),
                    new LevelSettings("Suit Preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(37L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                var world = world(p);
                for (int cx = (STAGE - 32) >> 4; cx <= (STAGE + 48) >> 4; cx++)
                    for (int cz = (STAGE - 32) >> 4; cz <= (STAGE + 48) >> 4; cz++) world.setChunkForced(cx, cz, true);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                p.teleportTo(world, ANCHOR.x, ANCHOR.y, ANCHOR.z, 0, 0);
                world.setDayTime(6000);
                log("staged in " + p.level().dimension().location() + " at " + p.blockPosition() + " on " + world.getBlockState(p.blockPosition().below()));
            });
            return;
        }
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 170);
    }

    /** How long the Eclipse armour's shots take, inside the close-ups. */
    private static final int ECLIPSE = 214;

    /** How long the close-ups take; everything after them waits this much longer. */
    private static final int CLOSE = 276 + ECLIPSE;

    /** Close on the player from (ox, height, oz) round them, aimed at the given height on them. */
    private static void look(double ox, double height, double oz, double at) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        side(ANCHOR.add(ox, height, oz), ANCHOR.add(0, at, 0));
    }

    private static ItemStack dyed(ItemStack stack, int dye) {
        if (dye >= 0) stack.set(DataComponents.DYED_COLOR, new DyedItemColor(dye, false));
        return stack;
    }

    /** A stand wearing the given pieces, head to foot (EMPTY for none). */
    private static void stand(ServerPlayer p, double dx, ItemStack... pieces) {
        ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, world(p));
        stand.moveTo(ANCHOR.x + dx, -60, ANCHOR.z, 0, 0);
        stand.setShowArms(true);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) stand.setItemSlot(slots[i], pieces[i]);
        world(p).addFreshEntity(stand);
        PROPS.add(stand);
    }

    /**
     * Each suit up close on the player, front, back, side and the head (the armor skill's photographs), then the velocity
     * suit in four dyes, then pieces worn alone and mixed: boots over iron leggings stop at the shin, a hood or cowl
     * alone, a cowl over the radiation coat.
     */
    private static void closeUps(Minecraft mc, int t) {
        if (t >= 270 && t < 270 + ECLIPSE) {
            eclipse(mc, t - 270);
            return;
        }
        switch (t) {
            case 0 -> server(mc, p -> {
                clear();
                p.teleportTo(world(p), ANCHOR.x, ANCHOR.y, ANCHOR.z, 0, 0);
                suit(p, false, -1);
            });
            case 2, 52 -> look(1.0, 1.55, 2.0, 1.15);
            case 20 -> capture = "03a-radiation-front.png";
            case 22, 72 -> look(-.9, 1.75, -2.3, 1.15);
            case 26 -> capture = "03b-radiation-back.png";
            case 28, 78 -> look(2.5, 1.35, .35, 1.1);
            case 32 -> capture = "03c-radiation-side.png";
            case 34, 84 -> look(.55, 1.75, 1.35, 1.55);
            case 38 -> capture = "03d-radiation-hood.png";
            case 40 -> look(-1.6, 1.3, 1.6, 1.0);
            case 44 -> capture = "03e-radiation-quarter-low.png";
            case 50 -> server(mc, p -> suit(p, true, -1));
            case 70 -> capture = "03f-velocity-front.png";
            case 76 -> capture = "03g-velocity-back.png";
            case 82 -> capture = "03h-velocity-side.png";
            case 88 -> capture = "03i-velocity-cowl.png";
            case 90 -> look(-1.6, 1.3, 1.6, 1.0);
            case 94 -> capture = "03j-velocity-quarter-low.png";
            // Dyed: the default red on the player, blue, yellow and black on stands; the white and charcoal stay.
            case 96 -> {
                look(0, 1.5, 4.6, 1.0);
                server(mc, p -> {
                    stand(p, -2.4, dyed(new ItemStack(SuitItems.VELOCITY_COWL.get()), 0x2050C8), dyed(new ItemStack(SuitItems.VELOCITY_SUIT.get()), 0x2050C8),
                            dyed(new ItemStack(SuitItems.VELOCITY_LEGGINGS.get()), 0x2050C8), dyed(new ItemStack(SuitItems.VELOCITY_BOOTS.get()), 0x2050C8));
                    stand(p, -1.2, dyed(new ItemStack(SuitItems.VELOCITY_COWL.get()), 0xE0B020), dyed(new ItemStack(SuitItems.VELOCITY_SUIT.get()), 0xE0B020),
                            dyed(new ItemStack(SuitItems.VELOCITY_LEGGINGS.get()), 0xE0B020), dyed(new ItemStack(SuitItems.VELOCITY_BOOTS.get()), 0xE0B020));
                    stand(p, 1.2, dyed(new ItemStack(SuitItems.VELOCITY_COWL.get()), 0x26262C), dyed(new ItemStack(SuitItems.VELOCITY_SUIT.get()), 0x26262C),
                            dyed(new ItemStack(SuitItems.VELOCITY_LEGGINGS.get()), 0x26262C), dyed(new ItemStack(SuitItems.VELOCITY_BOOTS.get()), 0x26262C));
                    stand(p, 2.4, new ItemStack(SuitItems.RADIATION_HOOD.get()), new ItemStack(SuitItems.RADIATION_COAT.get()),
                            new ItemStack(SuitItems.RADIATION_TROUSERS.get()), new ItemStack(SuitItems.RADIATION_BOOTS.get()));
                });
            }
            case 112 -> capture = "03k-dyes.png";
            // Pieces alone and mixed: the player in a hood over bare skin, iron leggings and radiation boots; stands in a
            // cowl and velocity boots over iron leggings, in a cowl over the radiation coat and trousers, and in the
            // trousers and the velocity leggings alone.
            case 114 -> server(mc, p -> {
                clear();
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SuitItems.RADIATION_HOOD.get()));
                p.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                p.setItemSlot(EquipmentSlot.FEET, new ItemStack(SuitItems.RADIATION_BOOTS.get()));
                stand(p, -2.4, new ItemStack(SuitItems.VELOCITY_COWL.get()), ItemStack.EMPTY, new ItemStack(Items.IRON_LEGGINGS),
                        new ItemStack(SuitItems.VELOCITY_BOOTS.get()));
                stand(p, -1.2, new ItemStack(SuitItems.VELOCITY_COWL.get()), new ItemStack(SuitItems.RADIATION_COAT.get()),
                        new ItemStack(SuitItems.RADIATION_TROUSERS.get()), ItemStack.EMPTY);
                stand(p, 1.2, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(SuitItems.RADIATION_TROUSERS.get()), ItemStack.EMPTY);
                stand(p, 2.4, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(SuitItems.VELOCITY_LEGGINGS.get()), ItemStack.EMPTY);
            });
            case 130 -> capture = "03l-pieces.png";
            case 132 -> look(0, 1.6, -4.6, 1.0);
            case 138 -> capture = "03m-pieces-back.png";
            case 140 -> server(mc, p -> {
                clear();
                for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                    p.setItemSlot(slot, ItemStack.EMPTY);
            });
            // Copies of a player are the player: in the velocity suit with a sword, their speedster afterimages, Fold
            // Space's ghosts, Arc Step's electrical facade and a temporal echo all wear the suit and hold the sword.
            case 150 -> server(mc, p -> {
                clear();
                p.teleportTo(world(p), ANCHOR.x, ANCHOR.y, ANCHOR.z, 0, 0);
                suit(p, true, -1);
                p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            });
            case 152 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                side(ANCHOR.add(4.4, 1.6, -1.6), ANCHOR.add(0, 1.0, -1.8));
            }
            case 160 -> {
                for (int k = 1; k <= 4; k++)
                    com.jayptucker.heroesevolved.client.effects.SpeedAfterimages.at(mc.player.position(), ANCHOR.add(0, 0, -1.05 * k), 0);
            }
            case 162 -> capture = "03n-afterimages.png";
            case 180 -> {
                for (int k = 1; k <= 3; k++)
                    com.jayptucker.heroesevolved.client.effects.TimeGhosts.receive(new com.jayptucker.heroesevolved.network.TimeGhostPayload(
                            mc.player.getId(), ANCHOR.add(0, 0, -1.3 * k), 0, com.jayptucker.heroesevolved.network.TimeGhostPayload.ECHO, 40, 0, 0));
            }
            case 184 -> capture = "03o-time-ghosts.png";
            case 186 -> server(mc, p -> com.jayptucker.heroesevolved.electro.ElectroGeometry.show(world(p),
                    com.jayptucker.heroesevolved.styles.Piece.ELECTRO_ARC_STEP, ANCHOR.add(0, 0, -2.8), ANCHOR, 1, p));
            case 190 -> capture = "03p-arc-step-facade.png";
            // The Other You (time/SecondSelf): a second body that is the player, dressed on the client from them.
            case 192 -> server(mc, p -> {
                var other = com.jayptucker.heroesevolved.registry.ModEntities.SHAPE_DECOY.get().create(world(p));
                other.moveTo(ANCHOR.x, ANCHOR.y, ANCHOR.z - 2.6, 0, 0);
                other.setupSelf(p, (source, amount) -> false);
                other.face(0);
                world(p).addFreshEntity(other);
                PROPS.add(other);
                boolean bare = other.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
                log("other self dressed for drawing only " + (bare ? "PASS" : "FAIL") + " (server slots stay empty)");
                if (!bare) failed("the other self was given real equipment");
            });
            case 202 -> {
                boolean dressed = false;
                for (var e : mc.level.entitiesForRendering())
                    if (e instanceof com.jayptucker.heroesevolved.shapeshift.ShapeDecoy other && other.secondSelf()
                            && other.standIn instanceof net.minecraft.world.entity.LivingEntity body)
                        dressed |= body.getItemBySlot(EquipmentSlot.CHEST).is(SuitItems.VELOCITY_SUIT.get())
                                && body.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_SWORD);
                log("other self drawn in the suit with the sword " + (dressed ? "PASS" : "FAIL"));
                if (!dressed) failed("the other self is not drawn in its player's gear");
            }
            case 204 -> capture = "03q-other-self.png";
            // The Vibe's replayed blow: ghosts of the player and of a zombie in iron with an iron sword (the live zombie
            // stands behind the camera), each in what it wears now.
            case 206 -> server(mc, p -> {
                clear();
                Mob zombie = actor(p, EntityType.ZOMBIE, 9, 0);
                zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
                zombie.setSilent(true);
            });
            case 222 -> server(mc, p -> {
                Mob zombie = PROPS.stream().filter(e -> e instanceof net.minecraft.world.entity.monster.Zombie)
                        .map(Mob.class::cast).findFirst().orElse(null);
                if (zombie == null) { failed("the zombie for the Vibe echo was not spawned"); return; }
                int piece = com.jayptucker.heroesevolved.styles.Piece.VIBE_ECHO.ordinal();
                Vec3 mine = ANCHOR.add(0, 0, -1.4), theirs = ANCHOR.add(0, 0, -3.4);
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.SetPiecePayload(piece,
                        mine, theirs, 1, p.getId(), net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getId(EntityType.PLAYER), 0));
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.SetPiecePayload(piece,
                        theirs, mine, 1, zombie.getId(), net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getId(EntityType.ZOMBIE), 0));
            });
            case 229 -> capture = "03r-vibe-echoes.png";
            // Powers used, replayed by Read the Vibe: the player as a Space-Time user aiming up and ahead (violet), and as
            // a pyrokinetic aiming to the side (orange), each with a hand out along the aim and a thread from it.
            case 254 -> server(mc, p -> {
                clear();
                int piece = com.jayptucker.heroesevolved.styles.Piece.VIBE_ECHO.ordinal();
                int player = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getId(EntityType.PLAYER);
                Vec3 time = ANCHOR.add(-1.1, 1, -2.4), pyro = ANCHOR.add(1.3, 1, -3.2);
                float base = com.jayptucker.heroesevolved.vibe.VibeSight.USE_SCALE;
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.SetPiecePayload(piece,
                        time, time.add(-.6, 1.2, -2.6), base + com.jayptucker.heroesevolved.mimicry.MimicColors.index("time_manipulation"), p.getId(), player, 0));
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.SetPiecePayload(piece,
                        pyro, pyro.add(2.8, .2, -.6), base + com.jayptucker.heroesevolved.mimicry.MimicColors.index("pyrokinesis"), p.getId(), player, 0));
            });
            case 265 -> capture = "03s-vibe-uses.png";
            case 268 -> server(mc, p -> {
                clear();
                for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
            });
            case 272 + ECLIPSE -> {
                if (Boolean.getBoolean("heroes.preview.suits.only")) PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    private static ItemStack[] eclipseSet() {
        return new ItemStack[] {new ItemStack(HelixItems.ECLIPSE_HELM.get()), new ItemStack(HelixItems.ECLIPSE_CUIRASS.get()),
                new ItemStack(HelixItems.ECLIPSE_GREAVES.get()), new ItemStack(HelixItems.ECLIPSE_SABATONS.get())};
    }

    private static ItemStack[] lit(ItemStack[] pieces, int... charges) {
        for (int i = 0; i < pieces.length; i++) EclipseArmour.set(pieces[i], charges[i]);
        return pieces;
    }

    private static void wear(LivingEntity e, ItemStack... pieces) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) e.setItemSlot(slots[i], pieces[i]);
    }

    /**
     * The Eclipse armour (Trello #247): dormant and charged up close, front, back, side, the helm and low; on stands
     * dormant, lighting one piece at a time, full, beside plain netherite; pieces alone and mixed; the corona threads
     * of totality, a cell feeding it, a soaked hit, the top-left ring in first person, and its patterns on the
     * Fabricator's second row.
     */
    private static void eclipse(Minecraft mc, int t) {
        switch (t) {
            case 0 -> server(mc, p -> {
                clear();
                p.teleportTo(world(p), ANCHOR.x, ANCHOR.y, ANCHOR.z, 0, 0);
                wear(p, eclipseSet());
            });
            case 2, 22 -> look(1.0, 1.55, 2.0, 1.15);
            case 18 -> capture = "04a-eclipse-dormant-front.png";
            case 20 -> server(mc, p -> wear(p, lit(eclipseSet(), EclipseArmour.HELM, EclipseArmour.CUIRASS, EclipseArmour.GREAVES, EclipseArmour.SABATONS)));
            case 32 -> {
                int charge = EclipseArmour.charge(mc.player), drawn = com.jayptucker.heroesevolved.client.EclipseArmourModels.seamsDrawn;
                boolean ok = charge == EclipseArmour.SET && drawn > 0;
                log("eclipse armour charged on the client and its seams drawn " + (ok ? "PASS" : "FAIL") + " (" + charge + ", " + drawn + " seam passes)");
                if (!ok) failed("the Eclipse armour's seams did not light: client charge " + charge + ", seam passes " + drawn);
            }
            case 34 -> capture = "04b-eclipse-charged-front.png";
            case 36 -> look(-.9, 1.75, -2.3, 1.15);
            case 40 -> capture = "04c-eclipse-back.png";
            case 42 -> look(2.5, 1.35, .35, 1.1);
            case 46 -> capture = "04d-eclipse-side.png";
            case 48 -> look(.55, 1.75, 1.35, 1.55);
            case 52 -> capture = "04e-eclipse-helm.png";
            case 54 -> look(-1.6, 1.3, 1.6, 1.0);
            case 58 -> capture = "04f-eclipse-quarter-low.png";
            // Stands: dormant, lighting (the helm full, the cuirass part way, the rest dark), plain netherite, full.
            case 60 -> {
                look(0, 1.5, 4.6, 1.0);
                server(mc, p -> {
                    stand(p, -2.4, eclipseSet());
                    stand(p, -1.2, lit(eclipseSet(), EclipseArmour.HELM, 12, 0, 0));
                    stand(p, 1.2, new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE),
                            new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS));
                    stand(p, 2.4, lit(eclipseSet(), EclipseArmour.HELM, EclipseArmour.CUIRASS, EclipseArmour.GREAVES, EclipseArmour.SABATONS));
                });
            }
            case 76 -> capture = "04g-eclipse-stands.png";
            // Pieces alone and mixed: the helm over bare skin with iron leggings and the sabatons (which stop at the
            // shin); stands in the cuirass alone, the greaves alone, the sabatons over iron leggings.
            case 78 -> server(mc, p -> {
                clear();
                ItemStack[] set = lit(eclipseSet(), EclipseArmour.HELM, EclipseArmour.CUIRASS, EclipseArmour.GREAVES, EclipseArmour.SABATONS);
                wear(p, set[0], ItemStack.EMPTY, new ItemStack(Items.IRON_LEGGINGS), set[3]);
                ItemStack[] more = lit(eclipseSet(), EclipseArmour.HELM, EclipseArmour.CUIRASS, EclipseArmour.GREAVES, EclipseArmour.SABATONS);
                stand(p, -2.4, ItemStack.EMPTY, more[1], ItemStack.EMPTY, ItemStack.EMPTY);
                stand(p, -1.2, ItemStack.EMPTY, ItemStack.EMPTY, more[2], ItemStack.EMPTY);
                stand(p, 1.2, ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.IRON_LEGGINGS), more[3]);
                stand(p, 2.4, new ItemStack(Items.NETHERITE_HELMET), more[1].copy(), new ItemStack(Items.DIAMOND_LEGGINGS), ItemStack.EMPTY);
            });
            case 94 -> capture = "04h-eclipse-pieces.png";
            case 96 -> look(0, 1.6, -4.6, 1.0);
            case 100 -> capture = "04i-eclipse-pieces-back.png";
            // Totality: the real filling path, once a second, from a set that is part lit; threads from the sun overhead.
            case 102 -> {
                look(3.2, 2.6, 2.2, 1.6);
                server(mc, p -> {
                    clear();
                    wear(p, lit(eclipseSet(), EclipseArmour.HELM, 14, 0, 0));
                });
            }
            case 106, 112, 118 -> server(mc, p -> EclipseArmour.eclipse(world(p)));
            case 121 -> capture = "04j-eclipse-totality.png";
            // A Corona Cell poured in, once the sun's threads have faded (each is alone in its shot).
            case 146 -> server(mc, p -> EclipseArmour.feed(p, CoronaCellItem.full()));
            case 153 -> capture = "04k-eclipse-cell.png";
            // A soaked hit: the flash and chips on the struck side (the drawing alone; the staged player cannot be hurt).
            case 180 -> {
                look(1.0, 1.55, 2.0, 1.15);
                server(mc, p -> com.jayptucker.heroesevolved.network.SetPiecePayload.send(world(p),
                        com.jayptucker.heroesevolved.styles.Piece.ECLIPSE_SOAK, p.position().add(0, 1.1, 0), p.position().add(.6, 1.2, 1.8), 1.2F, p));
            }
            case 184 -> capture = "04l-eclipse-soak.png";
            // The Corona ring in the top-left row, in first person.
            case 186 -> {
                side(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                server(mc, p -> p.setYRot(180));
            }
            case 190 -> {
                boolean ring = com.jayptucker.heroesevolved.gui.AbilitySlotHudOverlay.gauges(1).stream().anyMatch(g -> "CORONA".equals(g.labelText()));
                log("the Corona ring shows at the top left " + (ring ? "PASS" : "FAIL"));
                if (!ring) failed("no Corona ring at the top left while wearing a charged set");
            }
            case 192 -> capture = "04m-eclipse-hud.png";
            // Its patterns on the Fabricator's second row, the cuirass picked with a netherite chestplate, plates and its Nether Star in.
            case 194 -> server(mc, p -> {
                BlockPos at = BlockPos.containing(ANCHOR).offset(0, 0, 2);
                world(p).setBlockAndUpdate(at, SuitItems.SUIT_FABRICATOR.get().defaultBlockState());
                if (world(p).getBlockEntity(at) instanceof com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity bench) bench.charge();
                p.openMenu(world(p).getBlockState(at).getMenuProvider(world(p), at));
                if (p.containerMenu instanceof SuitFabricatorMenu menu) {
                    ItemStack chest = new ItemStack(Items.NETHERITE_CHESTPLATE);
                    menu.input().setItem(0, chest);
                    menu.input().setItem(1, new ItemStack(HelixItems.HELIX_PLATE.get(), 4));
                    menu.input().setItem(2, new ItemStack(Items.NETHER_STAR));
                    menu.clickMenuButton(p, 9);
                    menu.broadcastChanges();
                }
            });
            case 206 -> {
                boolean made = mc.player.containerMenu instanceof SuitFabricatorMenu menu
                        && menu.getSlot(SuitFabricatorMenu.RESULT).getItem().is(HelixItems.ECLIPSE_CUIRASS.get());
                log("the Fabricator plates a netherite chestplate into the Eclipse Chestplate " + (made ? "PASS" : "FAIL"));
                if (!made) failed("the Fabricator did not offer the Eclipse Chestplate");
            }
            case 208 -> capture = "04n-eclipse-fabricator.png";
            case 210 -> {
                mc.setScreen(null);
                mc.options.hideGui = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> {
                    p.closeContainer();
                    world(p).removeBlock(BlockPos.containing(ANCHOR).offset(0, 0, 2), false);
                    clear();
                    for (EquipmentSlot slot : EquipmentSlot.values()) p.setItemSlot(slot, ItemStack.EMPTY);
                });
            }
            default -> { }
        }
    }

    private static void script(Minecraft mc, int t) {
        if (t >= 48 && t < 48 + CLOSE) {
            closeUps(mc, t - 48);
            return;
        }
        if (t >= 48 + CLOSE) t -= CLOSE;
        switch (t) {
            // The suits: the player in the velocity suit between a radiation suit and a blue-dyed velocity suit.
            case 10 -> server(mc, p -> {
                p.teleportTo(world(p), ANCHOR.x, ANCHOR.y, ANCHOR.z, 0, 0);
                suit(p, true, -1);
                stand(p, -1.6, 0, false, -1);
                stand(p, 1.6, 0, true, 0x2050C8);
            });
            case 12 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 30 -> capture = "01-suits-front.png";
            case 32 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 38 -> capture = "02-suits-back.png";
            case 40 -> side(ANCHOR.add(0.4, 1.6, 2.6), ANCHOR.add(0, 1.3, 0));
            case 46 -> capture = "03-suit-close.png";
            // Burning up: the skin flakes away over the charred body.
            case 50 -> {
                side(null, null);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                server(mc, p -> {
                    clear();
                    for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                        p.setItemSlot(slot, ItemStack.EMPTY);
                    BodyBurn.atLeast(p, 0.3F);
                });
            }
            case 66 -> capture = "04-burning-30.png";
            case 68 -> server(mc, p -> BodyBurn.atLeast(p, 0.65F));
            case 84 -> capture = "05-burning-65.png";
            case 86 -> server(mc, p -> BodyBurn.atLeast(p, 0.95F));
            case 104 -> capture = "06-burnt.png";
            case 106 -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            case 112 -> capture = "07-burnt-back.png";
            // A meltdown's field on a patch of ground with things to burn, from the side.
            case 120 -> {
                server(mc, p -> {
                    BodyBurn.heal(p);
                    int cx = (int) ANCHOR.x, cz = (int) ANCHOR.z + 18;
                    garden(p, cx, cz);
                    Mob c = actor(p, EntityType.ZOMBIE, 0, 18);
                    c.setInvulnerable(true);
                    actor(p, EntityType.PILLAGER, 4, 15);
                    actor(p, EntityType.PILLAGER, -7, 20);
                    actor(p, EntityType.SHEEP, 9, 22);
                    coreAge = 0;
                    core = c;
                });
                side(ANCHOR.add(17, 9, 5), ANCHOR.add(0, 0.5, 18));
            }
            case 150, 165, 180, 195 -> capture = String.format("08-field-%03d.png", t);
            case 200 -> side(ANCHOR.add(0, 30, 17.9), ANCHOR.add(0, 0, 18));
            default -> {
                if (t >= 204 && t <= 236 && t % 2 == 0) capture = String.format("09-waves-top-%03d.png", t);
                if (t >= 270 && t <= 330 && t % 6 == 0) capture = String.format("10-burn-away-%03d.png", t);
            }
        }
        switch (t) {
            case 240 -> server(mc, p -> { core = null; clear(); });
            // A body burning away, from close by.
            case 262 -> {
                server(mc, p -> {
                    Mob victim = actor(p, EntityType.PILLAGER, 0, 6);
                    victim.setYRot(200);
                    victim.yBodyRot = 200;
                });
                side(ANCHOR.add(3.5, 2, 3), ANCHOR.add(0, 1, 6));
            }
            case 268 -> server(mc, p -> {
                for (var e : PROPS) if (e instanceof Mob m && m.isAlive())
                    m.hurt(HazardDamage.source(world(p), HazardDamage.MELTDOWN), 1000);
            });
            // The Suit Fabricator's screen, the velocity suit's pattern picked and its materials in.
            case 340 -> {
                side(null, null);
                server(mc, p -> {
                    clear();
                    BlockPos at = BlockPos.containing(ANCHOR).offset(0, 0, 2);
                    world(p).setBlockAndUpdate(at, SuitItems.SUIT_FABRICATOR.get().defaultBlockState());
                    p.openMenu(world(p).getBlockState(at).getMenuProvider(world(p), at));
                    if (p.containerMenu instanceof SuitFabricatorMenu menu) {
                        menu.input().setItem(0, new ItemStack(SuitItems.ARAMID_FIBER.get(), 8));
                        menu.input().setItem(1, new ItemStack(SuitItems.CERAMIC_PLATE.get(), 2));
                        menu.input().setItem(2, new ItemStack(SuitItems.LEAD_INGOT.get(), 3));
                        menu.input().setItem(3, new ItemStack(Items.LEATHER_HELMET));
                        menu.clickMenuButton(p, 5);
                        menu.broadcastChanges();
                    }
                });
            }
            case 356 -> capture = "11-fabricator.png";
            // The new blocks in a row.
            case 360 -> {
                mc.setScreen(null);
                server(mc, p -> {
                    p.closeContainer();
                    var level = world(p);
                    BlockPos base = BlockPos.containing(ANCHOR).offset(-2, 0, 5);
                    level.setBlockAndUpdate(base, SuitItems.LEAD_ORE.get().defaultBlockState());
                    level.setBlockAndUpdate(base.east(), SuitItems.DEEPSLATE_LEAD_ORE.get().defaultBlockState());
                    level.setBlockAndUpdate(base.east(2), SuitItems.LEADED_GLASS.get().defaultBlockState());
                    level.setBlockAndUpdate(base.east(3), SuitItems.SUIT_FABRICATOR.get().defaultBlockState()
                            .setValue(com.jayptucker.heroesevolved.hazard.SuitFabricatorBlock.FACING, net.minecraft.core.Direction.NORTH));
                    level.setBlockAndUpdate(base.east(4), SuitItems.LEADED_GLASS.get().defaultBlockState());
                });
                side(ANCHOR.add(0, 2.2, 1.2), ANCHOR.add(0, 0.5, 5.5));
            }
            case 372 -> capture = "12-blocks.png";
            // Burnt skin is told only as it changes, so a client must forget a body it stops seeing and be told again
            // when it sees it anew, or a player who healed out of sight looks burnt for good (Trello). A pig given a
            // burn here is forgotten when it goes; the player, burnt, goes to another world and back and is still drawn
            // burnt each time, then grows back whole.
            case 374 -> {
                side(null, null);
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                server(mc, p -> {
                    // Facing north, so the front camera stands clear of the blocks set out to the south.
                    p.teleportTo(world(p), ANCHOR.x, ANCHOR.y, ANCHOR.z, 180, 0);
                    for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
                        p.setItemSlot(slot, ItemStack.EMPTY);
                    var pig = EntityType.PIG.create(world(p));
                    pig.moveTo(ANCHOR.x + 3, ANCHOR.y, ANCHOR.z + 3);
                    world(p).addFreshEntity(pig);
                    pigId = pig.getId();
                    BodyBurn.atLeast(p, 0.6F);
                });
            }
            case 380 -> {
                if (mc.level.getEntity(pigId) == null) failed("the pig never reached this client");
                BurnClient.set(pigId, 0.8F);
            }
            case 382 -> server(mc, p -> { var pig = world(p).getEntity(pigId); if (pig != null) pig.discard(); });
            case 388 -> {
                boolean forgot = !BurnClient.knows(pigId);
                log("a body that left is forgotten " + (forgot ? "PASS" : "FAIL"));
                if (!forgot) failed("the client kept the burn of a body it no longer sees");
            }
            case 392 -> capture = "13-burnt-before-another-world.png";
            // Each change of world gets four seconds to load before it is checked or photographed, and the player is
            // burnt afresh before each, so the burn has no time to grow back before it is looked at.
            case 394 -> server(mc, p -> {
                BodyBurn.atLeast(p, 0.6F);
                p.teleportTo(p.getServer().getLevel(net.minecraft.world.level.Level.NETHER), 8.5, 128, 8.5, 180, 0);
            });
            case 474 -> drawnBurnt(mc, "in another world");
            case 476 -> capture = "14-burnt-in-another-world.png";
            case 478 -> server(mc, p -> {
                BodyBurn.atLeast(p, 0.6F);
                p.teleportTo(world(p), ANCHOR.x, ANCHOR.y, ANCHOR.z, 180, 0);
            });
            case 558 -> drawnBurnt(mc, "back home");
            case 560 -> capture = "15-burnt-back-home.png";
            default -> {
                // 0.6 heals at 0.004 a server tick after 30 of nothing burning. The server falls behind this client's
                // clock while it builds the Nether, so wait on the server's own burn reaching nothing, then on this
                // client drawing the skin whole.
                if (t < 562 || t > 1000) return;
                if (grownAt < 0) {
                    server(mc, p -> serverBurn = BodyBurn.level(p));
                    float left = BurnClient.level(mc.player, 1);
                    if (serverBurn == 0 && left == 0) {
                        grownAt = t;
                        log("grown back whole PASS at " + t);
                    } else if (t == 1000) {
                        failed("the skin did not grow back whole: server " + serverBurn + ", drawn " + left);
                        PreviewQuiet.quit();
                    }
                } else if (t == grownAt + 2) capture = "16-grown-back.png";
                else if (t == grownAt + 10) PreviewQuiet.quit();
            }
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null || !on()) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            log("CAPTURE " + capture);
        } catch (Exception e) {
            log("CAPTURE FAILED " + capture + " " + e);
        }
        capture = null;
    }
}
