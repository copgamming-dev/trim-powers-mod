package com.trimpowers.mixin;

import com.trimpowers.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public class PlayerCrouchMixin {

    private boolean wasCrouching = false;
    private boolean wasJumping   = false;

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        Player player = (Player)(Object)this;
        if (player.level().isClientSide()) return;
        if (!(player instanceof ServerPlayer sp)) return;

        boolean fullSet    = TrimUniqueSystem.hasFullMatchingSet(player);
        boolean isCrouching = player.isCrouching();
        boolean isJumping   = player.jumping;

        // --- Altar proximity: spawn Phoenix God if player steps near it ---
        if (player.tickCount % 40 == 0 && player.level() instanceof ServerLevel sl) {
            TrimWorldData data = TrimWorldData.get(sl);
            var altar = data.getAltarPos();
            if (altar != null && !data.isPhoenixGodAlive()) {
                double dist = player.position().distanceTo(
                    net.minecraft.world.phys.Vec3.atCenterOf(altar));
                if (dist < 6.0) {
                    PhoenixGodBoss.spawnAt(sl, altar);
                }
            }
        }

        if (!fullSet) { wasCrouching = isCrouching; wasJumping = isJumping; return; }

        if (isCrouching && !wasCrouching) DuneTrimAbility.onCrouch(player);
        if (isCrouching && isJumping && !wasJumping) RemainingTrimAbilities.onShaperCrouchJump(player);

        wasCrouching = isCrouching;
        wasJumping   = isJumping;
    }
}
