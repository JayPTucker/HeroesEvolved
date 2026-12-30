package com.jayptucker.heroesevolved.client.effects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import java.util.*;
/** What a gifted mob's mind does to somebody: violet shards, on the mod's glow renderer. (A player's are {@code setpiece/TelepathyArt}'s.) */
final class TelepathyEffects {
    static boolean play(ClientLevel level,Kind kind,Vec3 from,Vec3 to,float size,boolean detail){
        if(kind!=Kind.MIND_PULSE)return false;
        for(int shard=0;shard<(detail?16:8);shard++){
            double a=shard*Math.PI/8;Vec3 direction=new Vec3(Math.cos(a),Math.sin(a*.7)*.7,Math.sin(a));
            LightningRenderer.stroke(List.of(from.add(direction.scale(.15)),from.add(direction.scale(.6*size)),from.add(direction.scale(size))),.025f,.008f,0xD1A6FF,.7f,18,shard%4);
        }
        return true;
    }
}
