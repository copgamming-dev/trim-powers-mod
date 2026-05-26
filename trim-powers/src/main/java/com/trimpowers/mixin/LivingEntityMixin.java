package com.trimpowers.mixin;

import com.trimpowers.RemainingTrimAbilities;
import com.trimpowers.TrimUniqueSystem;
import com.trimpowers.WildTrimAbility;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    @Inject(method = "hurt", at = @At("TAIL"))
    private void onHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        LivingEntity self = (LivingEntity)(Object)this;
        if (!(self instanceof Player player)) return;
        if (!TrimUniqueSystem.hasFullMatchingSet(player)) return;
        WildTrimAbility.onDamageTaken(player);
        RemainingTrimAbilities.onVexDamage(player);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void onDie(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (!(source.getEntity() instanceof Player player)) return;
        if (!TrimUniqueSystem.hasFullMatchingSet(player)) return;
        RemainingTrimAbilities.onRaiserKill(player, self);
    }
}
