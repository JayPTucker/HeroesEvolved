package com.jayptucker.heroesevolved.compat.jade;

import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlock;
import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.dampener.DampenerGeometry;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry;
import com.jayptucker.heroesevolved.forcefield.ForceFieldGeneratorBlockEntity;
import com.jayptucker.heroesevolved.formula.CentrifugeBlockEntity;
import com.jayptucker.heroesevolved.formula.SynthesisStationBlockEntity;
import com.jayptucker.heroesevolved.hazard.SuitFabricatorBlockEntity;
import com.jayptucker.heroesevolved.helix.CoronaCellItem;
import com.jayptucker.heroesevolved.helix.GuardMachine;
import com.jayptucker.heroesevolved.helix.GuardMenu;
import com.jayptucker.heroesevolved.helix.MachinePower;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.view.ClientViewGroup;
import snownee.jade.api.view.IClientExtensionProvider;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ProgressView;
import snownee.jade.api.view.ViewGroup;

import java.util.List;

/** The providers both sides know about: the server fills them in, the client draws them. */
final class JadeProviders {
    private JadeProviders() {}

    /**
     * The Ability Dampener: on or off (its block state, which every client has), and the radius and upkeep (the block
     * entity's, sent by the server). Jade draws the Forge Energy bar itself from the block's energy capability.
     */
    enum Dampener implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("dampener");

        @Override public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            try {
                if (!(accessor.getBlockEntity() instanceof AbilityDampenerBlockEntity dampener)) return;
                data.putInt("radius", dampener.radius());
                data.putBoolean("enabled", dampener.enabled());
                data.putInt("upgrades", dampener.upgrades());
                data.putInt("upkeep", dampener.company() ? DampenerGeometry.raidUpkeep(dampener.radius()) : DampenerGeometry.upkeep(dampener.radius()));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("dampener data", t);
            }
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            try {
                CompoundTag data = accessor.getServerData();
                boolean on = accessor.getBlockState().hasProperty(AbilityDampenerBlock.ACTIVE)
                        && accessor.getBlockState().getValue(AbilityDampenerBlock.ACTIVE);
                if (!data.contains("radius")) {
                    tooltip.add(Component.translatable(on ? "jade.heroesevolved.dampener.live" : "jade.heroesevolved.dampener.idle")
                            .withStyle(on ? ChatFormatting.AQUA : ChatFormatting.GRAY));
                    return;
                }
                int radius = data.getInt("radius");
                String state = on ? "live" : data.getBoolean("enabled") ? "unpowered" : "idle";
                tooltip.add(Component.translatable("jade.heroesevolved.dampener." + state)
                        .withStyle(on ? ChatFormatting.AQUA : ChatFormatting.GRAY));
                int upkeep = data.contains("upkeep") ? data.getInt("upkeep") : DampenerGeometry.upkeep(radius);
                tooltip.add(Component.translatable("jade.heroesevolved.dampener.field", radius,
                        java.text.NumberFormat.getIntegerInstance(java.util.Locale.ROOT).format(upkeep)));
                int upgrades = data.getInt("upgrades");
                if (upgrades > 0) tooltip.add(Component.translatable("jade.heroesevolved.dampener.upgrades", upgrades,
                        DampenerGeometry.MAX_UPGRADES, DampenerGeometry.corona(radius)).withStyle(ChatFormatting.GRAY));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("dampener tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /** A Force Field Generator: what its wall is doing, how far out it stands, whose it is and what it costs. */
    enum ForceField implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("force_field");

        @Override public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            try {
                if (!(accessor.getBlockEntity() instanceof ForceFieldGeneratorBlockEntity generator)) return;
                data.putString("doing", generator.doing().name().toLowerCase(java.util.Locale.ROOT));
                data.putInt("level", generator.fieldLevel());
                data.putInt("reach", generator.reach());
                data.putInt("down", (int) (generator.down() / 20));
                data.putString("owner", generator.ownerName());
            } catch (Throwable t) {
                HeroesJadePlugin.fail("force field data", t);
            }
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            try {
                CompoundTag data = accessor.getServerData();
                if (!data.contains("doing")) return;
                String doing = data.getString("doing");
                int down = data.getInt("down"), reach = data.getInt("reach");
                tooltip.add((doing.equals("broken") ? Component.translatable("jade.heroesevolved.force_field.broken", down / 60, String.format(java.util.Locale.ROOT, "%02d", down % 60))
                        : Component.translatable("jade.heroesevolved.force_field." + doing)).withStyle(doing.equals("up") || doing.equals("shutting") ? ChatFormatting.AQUA : ChatFormatting.GRAY));
                tooltip.add(Component.translatable("jade.heroesevolved.force_field.field", data.getInt("level"), FieldGeometry.radius(reach),
                        java.text.NumberFormat.getIntegerInstance(java.util.Locale.ROOT).format(FieldGeometry.upkeep(reach))));
                if (!data.getString("owner").isEmpty()) tooltip.add(Component.translatable("jade.heroesevolved.force_field.owner", data.getString("owner")).withStyle(ChatFormatting.GRAY));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("force field tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /**
     * The Eclipse Calendar (Trello #294): how long until the next Eclipse, read from the block entity, which the server
     * already sends to every client to print the page.
     */
    enum Calendar implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("eclipse_calendar");

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            try {
                if (!(accessor.getBlockEntity() instanceof com.jayptucker.heroesevolved.events.EclipseCalendarBlockEntity calendar)
                        || calendar.nextDay() < 0) return;
                long today = com.jayptucker.heroesevolved.data.EclipseCalendar.day(accessor.getLevel().getDayTime());
                long days = calendar.nextDay() - today;
                tooltip.add((calendar.active() ? Component.translatable("jade.heroesevolved.calendar.now")
                        : days <= 0 ? Component.translatable("jade.heroesevolved.calendar.today")
                        : Component.translatable(days == 1 ? "jade.heroesevolved.calendar.day" : "jade.heroesevolved.calendar.days", days))
                        .withStyle(calendar.active() || days <= 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                if (calendar.ring()) tooltip.add(Component.translatable("jade.heroesevolved.calendar.ring").withStyle(ChatFormatting.GOLD));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("calendar tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /**
     * The socket at a relay station's mast (turning/MastSocket): what it wants next, from what the block entity tells every
     * client. Jade draws the Forge Energy bar itself.
     */
    enum Mast implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("mast");

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            try {
                if (!(accessor.getBlockEntity() instanceof com.jayptucker.heroesevolved.turning.MastSocket.Entity socket)) return;
                if (socket.turned()) tooltip.add(Component.translatable("jade.heroesevolved.mast.turned").withStyle(ChatFormatting.GREEN));
                else if (!socket.powered()) tooltip.add(Component.translatable("jade.heroesevolved.mast.power").withStyle(ChatFormatting.GOLD));
                else tooltip.add(Component.translatable("jade.heroesevolved.mast.coil", net.minecraft.util.Mth.floor(socket.coil() * 100)).withStyle(ChatFormatting.GREEN));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("mast tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /**
     * A Block of Aerolite: how high its column lifts (aerolite/AeroliteLift), or that something sits on top of it. Read
     * from the blocks the client already has, so it needs no server data.
     */
    enum AeroliteLift implements IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("aerolite_lift");

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            try {
                var level = accessor.getLevel();
                var top = accessor.getPosition().mutable();
                var block = com.jayptucker.heroesevolved.registry.ModBlocks.AEROLITE_BLOCK.get();
                for (int i = 0; i < com.jayptucker.heroesevolved.aerolite.AeroliteLift.MAX_STACK * 4 && level.getBlockState(top.above()).is(block); i++)
                    top.move(net.minecraft.core.Direction.UP);
                var above = top.above();
                if (!com.jayptucker.heroesevolved.aerolite.AeroliteLift.open(level, above, level.getBlockState(above)))
                    tooltip.add(Component.translatable("jade.heroesevolved.lift.blocked").withStyle(ChatFormatting.GRAY));
                else
                    tooltip.add(Component.translatable("jade.heroesevolved.lift",
                            com.jayptucker.heroesevolved.aerolite.AeroliteLift.reach(level, top)).withStyle(ChatFormatting.LIGHT_PURPLE));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("aerolite lift tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /**
     * A monster toughened for the players it appeared near (combat/MobScaling): the level it keeps pace with and what
     * that gave it. The scale is saved on the mob on the server only, so the server sends it.
     */
    enum Toughened implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("toughened");

        @Override public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            try {
                var scale = com.jayptucker.heroesevolved.combat.MobScaling.of(accessor.getEntity());
                if (!scale.scaled()) return;
                data.putFloat("scale_level", scale.level());
                data.putFloat("scale_health", scale.health());
                data.putFloat("scale_damage", scale.damage());
            } catch (Throwable t) {
                HeroesJadePlugin.fail("toughened data", t);
            }
        }

        @Override public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            try {
                CompoundTag data = accessor.getServerData();
                if (!data.contains("scale_level")) return;
                tooltip.add(Component.translatable("jade.heroesevolved.toughened", Math.round(data.getFloat("scale_level")),
                                com.jayptucker.heroesevolved.combat.MobScaling.times(data.getFloat("scale_health")),
                                com.jayptucker.heroesevolved.combat.MobScaling.times(data.getFloat("scale_damage")))
                        .withStyle(ChatFormatting.GOLD));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("toughened tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /** Any machine of ours that runs on a Corona Cell: how much is left in it, or what the machine waits for. Jade draws the RF bar itself. */
    enum Cell implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("corona_cell");

        @Override public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            try {
                BlockEntity machine = accessor.getBlockEntity();
                if (machine == null) machine = CryoChamberBlock.pod(accessor.getLevel(), accessor.getBlockState(), accessor.getPosition());
                ItemStack cell;
                String waiting = null;
                switch (machine) {
                    case SuitFabricatorBlockEntity bench -> { cell = bench.cell(); if (bench.pattern() != null) waiting = bench.waiting(); }
                    case CentrifugeBlockEntity centrifuge -> { cell = centrifuge.getItem(CentrifugeBlockEntity.CELL); waiting = centrifuge.waiting(); }
                    case SynthesisStationBlockEntity station -> { cell = station.getItem(SynthesisStationBlockEntity.CELL); waiting = station.waiting(); }
                    case GuardMachine guard -> { cell = guard.cell(); waiting = MachinePower.reason(guard.watched().get(GuardMenu.WAITING)); }
                    case CryoChamberBlockEntity pod -> {
                        cell = pod.cell();
                        // (Nobody has set the bunkers' own pods up for healing, so they ask for nothing.)
                        if (!cell.isEmpty() || pod.energy().getEnergyStored() > 0) waiting = pod.waiting();
                    }
                    case null, default -> { return; }
                }
                if (CoronaCellItem.is(cell)) data.putInt("corona", CoronaCellItem.charge(cell));
                if (waiting != null) data.putString("waiting", waiting);
            } catch (Throwable t) {
                HeroesJadePlugin.fail("corona cell data", t);
            }
        }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            try {
                CompoundTag data = accessor.getServerData();
                if (data.contains("corona")) tooltip.add(Component.translatable("gui.heroesevolved.machine.corona", data.getInt("corona"), CoronaCellItem.MAX).withStyle(ChatFormatting.GRAY));
                if (data.contains("waiting")) tooltip.add(Component.translatable("gui.heroesevolved.machine." + data.getString("waiting")).withStyle(ChatFormatting.GOLD));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("corona cell tooltip", t);
            }
        }

        @Override public ResourceLocation getUid() { return UID; }
    }

    /** The Centrifuge's spin, the Synthesis Station's brew and the Suit Fabricator's press, as Jade's progress bar. */
    enum LabProgress implements IServerExtensionProvider<CompoundTag>, IClientExtensionProvider<CompoundTag, ProgressView> {
        INSTANCE;

        private static final ResourceLocation UID = HeroesJadePlugin.id("lab_progress");

        @Override public List<ViewGroup<CompoundTag>> getGroups(Accessor<?> accessor) {
            try {
                Object target = accessor instanceof BlockAccessor block ? block.getBlockEntity() : accessor.getTarget();
                float done = target instanceof CentrifugeBlockEntity centrifuge ? centrifuge.spun()
                        : target instanceof SynthesisStationBlockEntity station ? station.brewed()
                        : target instanceof SuitFabricatorBlockEntity bench ? bench.pressed() : 0;
                return done <= 0 ? List.of() : List.of(new ViewGroup<>(List.of(ProgressView.create(done))));
            } catch (Throwable t) {
                HeroesJadePlugin.fail("lab progress", t);
                return List.of();
            }
        }

        @Override public List<ClientViewGroup<ProgressView>> getClientGroups(Accessor<?> accessor, List<ViewGroup<CompoundTag>> groups) {
            return ClientViewGroup.map(groups, ProgressView::read, (group, view) -> {});
        }

        @Override public ResourceLocation getUid() { return UID; }
    }
}
