package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.guynorman.GuyFight;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The night Guynorman comes to town, begun and moved on for photographs (FirstTownPreview). */
public final class CallStage {
    private CallStage() {}
    private static NightTown town;

    /** They have read what he left, and it is the middle of the night. */
    public static boolean ready(ServerPlayer p) {
        PreviewQuiet.report("NIGHT " + RebornAdmin.to(p.server, Beat.PLAN));
        return true;
    }
    public static boolean there(ServerPlayer p) { town = NightTown.of(p.serverLevel()); return town != null; }
    public static void sunborn(ServerPlayer p) {
        PowerOwnershipSavedData.get(p.server).release(NewPowers.SUNBORN);
        PlayerAbilityService.grantAbility(p, NewPowers.SUNBORN);
        PreviewQuiet.report("NIGHT " + p.getGameProfile().getName() + " has Sunborn: " + NewPowers.wields(p, NewPowers.SUNBORN));
    }
    public static boolean begins(List<ServerPlayer> all, boolean film) { NightCall.begin(town, all, film); return true; }
    /** The nine come home: whether that has begun, and whether it is over. */
    public static boolean counts(List<ServerPlayer> all) { CountedIn.begin(town, all); return true; }
    public static boolean counted(ServerPlayer p) { return !CountedIn.playing(); }
    public static boolean round(ServerPlayer p) { return NightCall.part() == NightCall.Part.ROUND; }
    public static boolean strikes(ServerPlayer p) { PreviewQuiet.report("NIGHT " + NightCall.skip(p.server) + " " + NightCall.describe()); return true; }
    /** Who is in it, and where: on the server and on this screen. */
    public static boolean who(ServerPlayer p) {
        for (ServerPlayer q : p.serverLevel().players()) {
            var seen = net.minecraft.client.Minecraft.getInstance().level == null ? null : net.minecraft.client.Minecraft.getInstance().level.getEntity(q.getId());
            PreviewQuiet.report("NIGHT " + q.getGameProfile().getName() + " " + q.getId() + " at " + q.position() + (q.isSpectator() ? " looking on" : "") + ", watching " + NightCall.watching(q) + ", on the screen " + (seen == null ? "nowhere" : seen.position().toString())
                    + ", by the bell is " + Supper.ground(p.serverLevel(), town.stage.green(NightGeometry.RINGS, 0, .1)));
        }
        var mc = net.minecraft.client.Minecraft.getInstance();
        PreviewQuiet.report("NIGHT own body: drawn " + drawn + ", put off " + off + ", unseen " + mc.player.isInvisible() + ", pose " + mc.player.getPose() + ", rides " + mc.player.getVehicle() + ", lens " + mc.gameRenderer.getMainCamera().getPosition()
                + " out of the eyes " + mc.gameRenderer.getMainCamera().isDetached() + " " + mc.options.getCameraType() + ", kept out " + com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.hides(mc.player) + ", is the lens's own " + (mc.getCameraEntity() == mc.player)
                + ", in the frame " + mc.getEntityRenderDispatcher().shouldRender(mc.player, mc.levelRenderer.getFrustum(), mc.gameRenderer.getMainCamera().getPosition().x, mc.gameRenderer.getMainCamera().getPosition().y, mc.gameRenderer.getMainCamera().getPosition().z)
                + ", ground drawn " + mc.levelRenderer.isSectionCompiled(mc.player.blockPosition()) + ", at " + mc.player.position() + " box " + mc.player.getBoundingBoxForCulling() + ", removed " + mc.player.isRemoved() + ", " + mc.player.getAbilities().instabuild + " " + mc.player.isSpectator());
        return true;
    }
    private static int drawn, off;
    static {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true, net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre.class, e -> {
            if (e.getEntity() == net.minecraft.client.Minecraft.getInstance().player) { drawn++; if (e.isCanceled()) off++; }
        });
    }
    public static boolean over(ServerPlayer p) { return !NightCall.playing(); }
    public static String now(ServerPlayer p) { return NightCall.describe() + ", at " + (GuyFight.now() == null || GuyFight.now().him() == null ? "nowhere" : GuyFight.now().him().position() + " " + GuyFight.now().him().act()) + ", beat " + Reborn.beat(p.server); }
    public static Vec3 house(ServerLevel w, double out, double along, double up) { return town.stage.house(out, along, up); }
    public static Vec3 peters(ServerLevel w, double out, double along, double up) { return town.stage.peters(out, along, up); }
    public static Vec3 green(ServerLevel w, double off, double along, double up) { return town.stage.green(off, along, up); }
    public static Vec3 street(ServerLevel w, double down, double right, double up) { return town.stage.street().at(down, right, up); }
}
