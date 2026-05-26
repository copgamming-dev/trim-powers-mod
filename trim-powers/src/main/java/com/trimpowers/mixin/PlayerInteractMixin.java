package com.trimpowers.mixin;

import com.trimpowers.CoastTrimAbility;
import com.trimpowers.SilenceTrimAbility;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public class PlayerInteractMixin {

    // Intercept right-click on block/air for cannon boat spawn
    @Inject(method = "gameEvent", at = @At("HEAD"))
    private void onGameEvent(net.minecraft.world.level.gameevent.GameEvent event,
                             org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        // placeholder — actual intercept is via item use mixin below
    }
}
