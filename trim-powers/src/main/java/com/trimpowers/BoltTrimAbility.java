package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class BoltTrimAbility {

    private static final int STRIKE_INTERVAL = 40; // every 2 seconds
    private static final int BOLTS_PER_WAVE  = 5;
    private static final double STRIKE_RANGE = 10.0;

    private static final java.util.Map<java.util.UUID, Integer> timers = new java.util.HashMap<>();
    private static final Random random = new Random();

    public static boolean hasBoltTrim(Player player) {
        for (ItemStack stack : player.getArmorSlots()) {
            ArmorTrim trim = stack.get(DataComponents.TRIM);
            if (trim == null) continue;
            String pattern = trim.pattern().getRegisteredName().replace("minecraft:", "");
            String material = trim.material().getRegisteredName().replace("minecraft:", "");
            if (pattern.equals("bolt") || material.equals("bolt")) return true;
        }
        return false;
    }

    public static void tick(Player player) {
        if (!hasBoltTrim(player)) return;
        if (!(player.level() instanceof ServerLevel sl)) return;

        java.util.UUID id = player.getUUID();
        int timer = timers.getOrDefault(id, 0);
        timer++;
        timers.put(id, timer);

        if (timer < STRIKE_INTERVAL) return;
        timers.put(id, 0);

        // Find the closest OTHER player
        List<Player> others = sl.players().stream()
            .filter(p -> !p.getUUID().equals(id))
            .sorted(Comparator.comparingDouble(p -> p.distanceTo(player)))
            .toList();

        if (others.isEmpty()) return;

        Player target = others.get(0);
        double dist = target.distanceTo(player);
        if (dist > 64) return; // only if reasonably close

        // Rain bolts near the closest player
        for (int i = 0; i < BOLTS_PER_WAVE; i++) {
            double offsetX = (random.nextDouble() - 0.5) * STRIKE_RANGE * 2;
            double offsetZ = (random.nextDouble() - 0.5) * STRIKE_RANGE * 2;

            BlockPos strikePos = BlockPos.containing(
                target.getX() + offsetX,
                target.getY() + 10,
                target.getZ() + offsetZ
            );

            // Find surface
            BlockPos groundPos = sl.getHeightmapPos(
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                strikePos
            );

            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl, MobSpawnType.MOB_SUMMONED);
            if (bolt != null) {
                bolt.moveTo(groundPos.getX() + 0.5, groundPos.getY(), groundPos.getZ() + 0.5);
                bolt.setCause(player instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null);
                sl.addFreshEntity(bolt);
            }
        }
    }

    public static void tickAll() {
        // called from server tick — no-op here, players are ticked individually via mixin
    }
}
