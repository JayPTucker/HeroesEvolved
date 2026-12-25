package com.jayptucker.heroesevolved.compat.jade;

import com.jayptucker.heroesevolved.client.ClientGifted;
import com.jayptucker.heroesevolved.client.MorphClient;
import com.jayptucker.heroesevolved.client.UnseenClient;
import com.jayptucker.heroesevolved.client.effects.TimeVeilClient;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.cryo.FrostConstructBlock;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlock;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElement;
import snownee.jade.api.ui.IElementHelper;

/**
 * Jade on the client. What Jade names is what the eye sees:
 * <ul>
 *   <li>a hidden or time-veiled body ({@link UnseenClient#concealed}) is looked through, to the block behind it;</li>
 *   <li>a veiled player's still stand-in, where they started, is named as them;</li>
 *   <li>a shapeshifter, a creature wearing a Borrowed Face and a Decoy are named as the body drawn for them
 *   ({@link MorphClient#seenAs}), with no server data, so nothing inside leaks out;</li>
 *   <li>carry anchors, ghost blocks and quake debris are never shown (they can't be aimed at anyway);</li>
 *   <li>looking out of a body you hold with Puppet, Jade names what that body looks at (the game's own pick, made from
 *   the body), not what your own entranced eyes face; through a friend's shared sight it shows nothing.</li>
 * </ul>
 * And a few lines worth having: a gifted mob's power and rarity, a villager melting down, the dampener's field.
 */
final class JadeClient {
    private static IWailaClientRegistration client;
    /** Set if the look-through or disguise step ever throws: Jade then shows its own target. */
    private static boolean rayBroken;

    private JadeClient() {}

    static void register(IWailaClientRegistration registration) {
        client = registration;
        HeroesJadePlugin.guard("hidden entities", () -> {
            registration.hideTarget(ModEntities.CARRY_ANCHOR.get());
            registration.hideTarget(ModEntities.HEFT.get());
            registration.hideTarget(ModEntities.TEMPORAL_GHOST_BLOCK.get());
            registration.hideTarget(ModEntities.QUAKE_DEBRIS.get());
            registration.hideTarget(ModEntities.RIFT_SKULL.get());
            registration.hideTarget(ModEntities.END_BOLT.get());
            registration.hideTarget(ModEntities.RIFT_GLOB.get());
            registration.hideTarget(ModEntities.LATE_LIGHT.get());
        });
        // The flare's countdown stands at the top of the screen for two and a half weeks, where Jade's box does.
        HeroesJadePlugin.guard("countdown", () -> registration.addBeforeRenderCallback((box, at, g, accessor) -> {
            int under = com.jayptucker.heroesevolved.gui.FlareHudOverlay.bottom() + 3, middle = g.guiWidth() / 2;
            if (under > 3 && at.rect.getY() < under && at.rect.getX() < middle + 70 && at.rect.getX() + at.rect.getWidth() > middle - 70) at.rect.setY(under);
            return false;
        }));
        // A field note stands at the top right, wide enough to reach the middle: the box moves aside, or under it where there is no room beside it.
        HeroesJadePlugin.guard("field note", () -> registration.addBeforeRenderCallback((box, at, g, accessor) -> {
            int left = com.jayptucker.heroesevolved.client.PlayerGuidance.cardLeft(), under = com.jayptucker.heroesevolved.client.PlayerGuidance.cardBottom();
            if (under > at.rect.getY() && at.rect.getX() + at.rect.getWidth() > left) {
                if (left - 3 - at.rect.getWidth() >= 2) at.rect.setX(left - 3 - at.rect.getWidth());
                else at.rect.setY(under + 3);
            }
            return false;
        }));
        HeroesJadePlugin.guard("disguises", () -> registration.addRayTraceCallback(JadeClient::seen));
        HeroesJadePlugin.guard("gifted", () -> registration.registerEntityComponent(Gifted.INSTANCE, LivingEntity.class));
        HeroesJadePlugin.guard("meltdown", () -> registration.registerEntityComponent(Meltdown.INSTANCE, Villager.class));
        HeroesJadePlugin.guard("clockwork", () -> registration.registerEntityComponent(Clockwork.INSTANCE,
                com.jayptucker.heroesevolved.story.sylar.ClockworkCharge.class));
        HeroesJadePlugin.guard("companion", () -> registration.registerEntityComponent(Companion.INSTANCE,
                com.jayptucker.heroesevolved.story.companion.CompanionEntity.class));
        HeroesJadePlugin.guard("toughened", () -> registration.registerEntityComponent(JadeProviders.Toughened.INSTANCE, net.minecraft.world.entity.Mob.class));
        HeroesJadePlugin.guard("dampener", () -> registration.registerBlockComponent(JadeProviders.Dampener.INSTANCE, AbilityDampenerBlock.class));
        HeroesJadePlugin.guard("corona cell", () -> {
            for (var block : java.util.List.of(com.jayptucker.heroesevolved.hazard.SuitFabricatorBlock.class, com.jayptucker.heroesevolved.formula.LabBlock.class,
                    com.jayptucker.heroesevolved.helix.CellMachine.Block.class, AbilityDampenerBlock.class, com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock.class))
                registration.registerBlockComponent(JadeProviders.Cell.INSTANCE, block);
        });
        HeroesJadePlugin.guard("force field", () -> registration.registerBlockComponent(JadeProviders.ForceField.INSTANCE, com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlock.class));
        HeroesJadePlugin.guard("eclipse calendar", () -> registration.registerBlockComponent(JadeProviders.Calendar.INSTANCE,
                com.jayptucker.heroesevolved.events.EclipseCalendarBlock.class));
        HeroesJadePlugin.guard("aerolite lift", () -> registration.registerBlockComponent(JadeProviders.AeroliteLift.INSTANCE,
                com.jayptucker.heroesevolved.aerolite.AeroliteBlock.class));
        HeroesJadePlugin.guard("mast", () -> registration.registerBlockComponent(JadeProviders.Mast.INSTANCE,
                com.jayptucker.heroesevolved.turning.MastSocket.Block.class));
        HeroesJadePlugin.guard("frost icon", () -> registration.registerBlockIcon(FrostIcon.INSTANCE, FrostConstructBlock.class));
        HeroesJadePlugin.guard("lab progress", () -> registration.registerProgressClient(JadeProviders.LabProgress.INSTANCE));
    }

    /** Jade's ray-trace callback: swaps what it found for what this client actually sees there. */
    private static Accessor<?> seen(HitResult hit, Accessor<?> accessor, Accessor<?> original) {
        if (rayBroken) return accessor;
        // A cutscene on screen (the Last Day's ending, the drift in space after Sylar's death, the fall into the new world, the way back's),
        // or eyes still opening in the crater after it: no tooltip over the film, nor over the eyelids.
        if (com.jayptucker.heroesevolved.client.effects.TempestCamera.covered()) return null;
        try {
            Minecraft mc = Minecraft.getInstance();
            Player viewer = mc.player;
            if (viewer == null || mc.level == null) return accessor;
            if (com.jayptucker.heroesevolved.client.effects.PuppetCamera.active()) return through(mc, viewer, accessor);
            Vec3 eye = viewer.getEyePosition(), look = viewer.getViewVector(1);
            double reach = Math.max(viewer.entityInteractionRange(), viewer.blockInteractionRange());
            double found = accessor == null || hit == null || hit.getType() == HitResult.Type.MISS ? reach * reach
                    : eye.distanceToSqr(hit.getLocation());
            // A veiled player's stand-in is what anyone else sees standing there.
            TimeVeilClient.StandHit stand = TimeVeilClient.standOn(eye, eye.add(look.scale(reach)));
            if (stand != null && eye.distanceToSqr(stand.at()) < found)
                return client.entityAccessor().level(mc.level).player(viewer).hit(new EntityHitResult(stand.player(), stand.at()))
                        .entity(stand.player()).serverConnected(false).showDetails(client.isShowDetailsPressed()).build();
            // A wall worn thin (Entropy's Thin Walls) is still named as the wall.
            if (accessor instanceof BlockAccessor at && at.getBlock() == net.minecraft.world.level.block.Blocks.BARRIER) {
                net.minecraft.world.level.block.state.BlockState wall = com.jayptucker.heroesevolved.client.ClientAgedBlocks.thin(at.getPosition());
                if (wall != null) return client.blockAccessor().from(at).blockState(wall).build();
            }
            // Nightglass with light on it is deepslate, to look at.
            if (accessor instanceof BlockAccessor at && at.getBlock() == com.jayptucker.heroesevolved.ore.OreItems.NIGHTGLASS_ORE.get()
                    && com.jayptucker.heroesevolved.client.ore.NightglassModel.lit(mc.level, at.getPosition(), at.getSide()))
                return client.blockAccessor().from(at).blockState(net.minecraft.world.level.block.Blocks.DEEPSLATE.defaultBlockState()).build();
            // A chest behind a Nightglass Panel is the wall it is in, to anybody who looks.
            if (accessor instanceof BlockAccessor at && at.getBlockEntity() instanceof com.jayptucker.heroesevolved.ore.HiddenCacheBlock.Entity cache)
                return client.blockAccessor().from(at).blockEntity(() -> null).blockState(cache.mimic()).build();
            // A Mirage's lie is what it says it is to anybody it was told to, and "a lie" to its own side; a wall that isn't there names nothing.
            if (com.jayptucker.heroesevolved.client.ClientLies.any()) {
                if (accessor instanceof BlockAccessor at && com.jayptucker.heroesevolved.client.ClientLies.shown(at.getPosition()) != null) return null;
                LivingEntity lie = com.jayptucker.heroesevolved.client.ClientLies.named(eye, look, Math.sqrt(found));
                if (lie != null) return client.entityAccessor().level(mc.level).player(viewer).hit(new EntityHitResult(lie, lie.position())).entity(lie).serverConnected(false).showDetails(false).build();
            }
            if (!(accessor instanceof EntityAccessor entity)) return accessor;
            Entity target = entity.getEntity();
            // A player's double (your past selves on the way back, a vision's figures, the Last Day's film): a scene,
            // not a mob to read hearts off.
            if (target instanceof com.jayptucker.heroesevolved.story.actor.StoryActorEntity actor && actor.doubleOf().isPresent()) return null;
            if (UnseenClient.concealed(target)) return behind(accessor, viewer, eye, look);
            // A shapeshifter in a block's form is named as the block, standing in its cell.
            net.minecraft.world.level.block.state.BlockState block = com.jayptucker.heroesevolved.client.BlockFormClient.seenAsBlock(target);
            if (block != null) {
                net.minecraft.core.BlockPos cell = com.jayptucker.heroesevolved.client.BlockFormClient.cell(target);
                return client.blockAccessor().level(mc.level).player(viewer)
                        .hit(new BlockHitResult(entity.getHitResult().getLocation(), net.minecraft.core.Direction.UP, cell, false))
                        .blockState(block).serverConnected(false).showDetails(client.isShowDetailsPressed()).build();
            }
            LivingEntity disguise = MorphClient.seenAs(target);
            if (disguise != null)
                return client.entityAccessor().from(entity).entity(disguise).serverConnected(false).build();
            return accessor;
        } catch (Throwable t) {
            rayBroken = true;
            HeroesJadePlugin.fail("disguises", t);
            return accessor;
        }
    }

    /**
     * Looking out of another body: Jade aims from your own eyes, behind it, so it would name the body itself. Puppet's
     * pick is made from the body you steer ({@code PuppetPickMixin}), so {@code mc.hitResult} is what it looks at.
     */
    private static Accessor<?> through(Minecraft mc, Player viewer, Accessor<?> accessor) {
        Entity body = com.jayptucker.heroesevolved.client.effects.PuppetCamera.steered();
        if (body == null) return null;
        boolean server = accessor != null && accessor.isServerConnected();
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult entity && entity.getEntity() != body)
            return client.entityAccessor().level(mc.level).player(viewer).hit(entity).entity(entity.getEntity())
                    .serverConnected(server).showDetails(client.isShowDetailsPressed()).build();
        if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            BlockState state = mc.level.getBlockState(block.getBlockPos());
            if (state.isAir()) return null;
            return client.blockAccessor().level(mc.level).player(viewer).hit(block).blockState(state)
                    .blockEntity(() -> mc.level.getBlockEntity(block.getBlockPos()))
                    .serverConnected(server).showDetails(client.isShowDetailsPressed()).build();
        }
        return null;
    }

    /** The block behind a body this client can't see, as if the body weren't there; null if there's only air. */
    private static Accessor<?> behind(Accessor<?> accessor, Player viewer, Vec3 eye, Vec3 look) {
        var level = viewer.level();
        BlockHitResult block = level.clip(new ClipContext(eye, eye.add(look.scale(viewer.blockInteractionRange())),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, viewer));
        if (block.getType() != HitResult.Type.BLOCK) return null;
        BlockState state = level.getBlockState(block.getBlockPos());
        if (state.isAir()) return null;
        return client.blockAccessor().level(level).player(viewer).hit(block).blockState(state)
                .blockEntity(() -> level.getBlockEntity(block.getBlockPos()))
                .serverConnected(accessor.isServerConnected()).showDetails(accessor.showDetails()).build();
    }

    /** A gifted mob's power and rarity, as its sigil shows them: "Pyrokinesis · Rare". */
    private enum Gifted implements IEntityComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("gifted");

        @Override public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            try {
                ClientGifted.State state = ClientGifted.get(accessor.getEntity());
                if (state == null) return;
                String power = MimicColors.power(state.power());
                Rarity rarity = Rarity.of(state.rarity());
                Component line = Component.empty()
                        .append(power == null ? Component.translatable("jade.heroesevolved.gifted")
                                : Component.translatable("ability.heroesevolved." + power)
                                        .withStyle(s -> s.withColor(TextColor.fromRgb(MimicColors.color(state.power())))))
                        .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.translatable("jade.heroesevolved.rarity." + rarity.name().toLowerCase(java.util.Locale.ROOT))
                                .withStyle(rarity.color));
                if (state.unbound()) line = line.copy().append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                        .append(Component.translatable("jade.heroesevolved.gifted.unbound").withStyle(ChatFormatting.RED));
                tooltip.add(line);
            } catch (Throwable t) {
                HeroesJadePlugin.fail("gifted tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /** A villager whose power is running away with him: a warning to get clear. */
    private enum Meltdown implements IEntityComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("meltdown");

        @Override public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            try {
                if (SetPieceClient.boundTo(Piece.VILLAGE_MELTDOWN, accessor.getEntity().getId()) != null)
                    tooltip.add(Component.translatable("jade.heroesevolved.meltdown").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("meltdown tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /** Peter or Claire: following someone, waiting where they were told, at home or guarding it, asleep in bed, or down and mending. */
    private enum Companion implements IEntityComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("companion");

        @Override public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            try {
                if (!(accessor.getEntity() instanceof com.jayptucker.heroesevolved.story.companion.CompanionEntity c)) return;
                // Down (lying still, no AI: mending, even in bed), asleep in bed, or what they were told.
                String key = c.getPose() == net.minecraft.world.entity.Pose.SLEEPING && (c.isNoAi() || !c.isSleeping()) ? "mending"
                        : c.isSleeping() ? "asleep" : c.keepsHome() ? c.isAggressive() ? "guarding" : "home" : switch (c.order()) {
                    case FOLLOW -> "following";
                    case WAIT -> c.role() == com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.CLAIRE ? "waiting_her" : "waiting";
                    case HOME -> "home";
                };
                tooltip.add(Component.translatable("jade.heroesevolved.companion." + key).withStyle(ChatFormatting.AQUA));
                // Whose power Peter fights with: a friend's by name, or his own (the power from his gifted state).
                ClientGifted.State gift = c.role() == com.jayptucker.heroesevolved.story.companion.CompanionEntity.Role.PETER
                        ? ClientGifted.get(c) : null;
                String power = gift == null ? null : MimicColors.power(gift.power());
                if (power != null && !key.equals("asleep") && !key.equals("mending")) {
                    Component name = Component.translatable("ability.heroesevolved." + power)
                            .withStyle(s -> s.withColor(TextColor.fromRgb(MimicColors.color(gift.power()))));
                    String from = c.copyingFrom();
                    tooltip.add((from.isEmpty() ? Component.translatable("jade.heroesevolved.companion.using_own", name)
                            : Component.translatable("jade.heroesevolved.companion.using", from, name)).withStyle(ChatFormatting.GRAY));
                }
            } catch (Throwable t) {
                HeroesJadePlugin.fail("companion tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /** Sylar's clockwork: the time left on its dial, how far it is undone, or that it has stopped. */
    private enum Clockwork implements IEntityComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("clockwork");

        @Override public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            try {
                if (!(accessor.getEntity() instanceof com.jayptucker.heroesevolved.story.sylar.ClockworkCharge c)) return;
                if (c.stopped()) { tooltip.add(Component.translatable("jade.heroesevolved.clockwork.stopped").withStyle(ChatFormatting.GREEN)); return; }
                int s = (c.fuse() + 19) / 20;
                tooltip.add(Component.translatable("jade.heroesevolved.clockwork.left", s / 60 + ":" + String.format("%02d", s % 60))
                        .withStyle(c.fuse() <= com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.LAST ? ChatFormatting.RED : ChatFormatting.GOLD));
                if (c.undone() > 0) tooltip.add(Component.translatable("jade.heroesevolved.clockwork.undone",
                        Math.round(100F * c.undone() / com.jayptucker.heroesevolved.story.sylar.SylarUltimatum.UNDO)).withStyle(ChatFormatting.YELLOW));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("clockwork tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /** Frost constructs have no item, so Jade would show no icon: show ice. */
    private enum FrostIcon implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("frost_icon");

        @Override public IElement getIcon(BlockAccessor accessor, IPluginConfig config, IElement current) {
            return IElementHelper.get().item(new ItemStack(Items.PACKED_ICE));
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {}

        @Override public ResourceLocation getUid() { return UID; }
    }
}
