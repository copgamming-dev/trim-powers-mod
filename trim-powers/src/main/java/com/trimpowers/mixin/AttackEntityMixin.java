package com.trimpowers.mixin;

import com.trimpowers.RemainingTrimAbilities;
import com.trimpowers.SilenceTrimAbility;
import com.trimpowers.TrimUniqueSystem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class AttackEntityMixin {

    @Inject(method = "attack", at = @At("TAIL"))
    private void onAttack(Entity target, CallbackInfo ci) {
        Player player = (Player)(Object)this;
        if (player.level().isClientSide()) return;
        if (!TrimUniqueSystem.hasFullMatchingSet(player)) return;
        if (!(target instanceof LivingEntity living)) return;
        SilenceTrimAbility.onHitEntity(player, living);
        RemainingTrimAbilities.onSnoutAttack(player, living);
    }
}
