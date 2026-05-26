package com.trimpowers.mixin;

import com.trimpowers.InfernoTrimAbility;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class PlayerDeathMixin {

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void onDie(DamageSource source, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer)(Object)this;
        boolean cancelled = InfernoTrimAbility.onDeath(player);
        if (cancelled) ci.cancel();
    }

    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void onRespawn(ServerPlayer old, boolean alive, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer)(Object)this;
        InfernoTrimAbility.onRespawn(player.getUUID());
    }
}
