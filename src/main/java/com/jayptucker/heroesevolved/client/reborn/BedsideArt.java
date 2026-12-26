package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.client.reborn.Held.Pen;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.MendGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/** What is on Guynorman and by his head for as long as he is asleep in Peter's barn ({@code reborn/Bedside}): the blankets and the jar the film puts there. */
public final class BedsideArt {
    private BedsideArt() {}

    /** The barn he lies in, by where he is in it and which way he faces: nobody tells a screen where it stands. */
    static Site barn(Vec3 at, float yaw) {
        Rotation turn = Rotation.values()[Math.floorMod(Math.round((yaw - MendGeometry.HIS_WAY) / 90), 4)];
        Vec3 from = MendGeometry.at(new Site(BlockPos.ZERO, turn), MendGeometry.HIS);
        return new Site(new BlockPos((int) Math.round(at.x - from.x), (int) Math.round(at.y - from.y), (int) Math.round(at.z - from.z)), turn);
    }

    /** With {@code pose} at {@code at}, where he is drawn. */
    public static void draw(GuyEntity him, Vec3 at, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Site site = barn(at, him.facing(partial));
        // (It hums, and there is light in it: enough for what is next to it to be seen by.)
        int lit = LightTexture.pack(Math.max(5, LightTexture.block(light)), LightTexture.sky(light));
        Pen pen = new Pen(at, pose.last(), buffers, lit, Held.PLAIN);
        MendProps.blankets(pen, site, 1);
        MendProps.jar(pen, MendGeometry.at(site, MendGeometry.JARS), 1.1F - (float) Math.toRadians(site.turn().ordinal() * 90), him.tickCount + partial, 1);
    }
}
