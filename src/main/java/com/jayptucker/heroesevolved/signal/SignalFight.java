package com.jayptucker.heroesevolved.signal;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

import java.util.List;

final class SignalFight {
    boolean owns(SignalmanEntity e) { return true; }
    boolean hurt(DamageSource source, float amount) { return false; }
    float blows() { return 1; }
    List<ServerPlayer> fighters() { return List.of(); }
}
