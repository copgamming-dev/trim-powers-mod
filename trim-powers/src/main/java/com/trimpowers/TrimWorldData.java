package com.trimpowers;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TrimWorldData extends SavedData {

    private static final String DATA_NAME = "trim_powers_world_data";

    private final Map<String, Boolean> claimedTrims = new HashMap<>();
    private final Map<String, Integer> trimUses     = new HashMap<>();
    private boolean infernoStructureSpawned          = false;
    private boolean phoenixGodAlive                  = false;
    private boolean phoenixGodEverSpawned            = false;
    private String  phoenixGodUUID                   = null;
    private BlockPos altarPos                        = null;

    public static TrimWorldData get(ServerLevel level) {
        DimensionDataStorage storage = level.getServer().overworld().getDataStorage();
        return storage.computeIfAbsent(
            new SavedData.Factory<>(TrimWorldData::new, TrimWorldData::load), DATA_NAME);
    }

    public boolean  isClaimed(String n)     { return claimedTrims.getOrDefault(n, false); }
    public int      getUses(String n)        { return trimUses.getOrDefault(n, 4); }
    public void     claim(String n)          { claimedTrims.put(n, true); trimUses.put(n, 4); setDirty(); }
    public boolean  consumeUse(String n)     {
        int u = trimUses.getOrDefault(n, 0); if (u <= 0) return false;
        trimUses.put(n, u - 1); setDirty(); return true;
    }

    public boolean  isInfernoStructureSpawned()  { return infernoStructureSpawned; }
    public void     markInfernoStructureSpawned() { infernoStructureSpawned = true; setDirty(); }

    public boolean  isPhoenixGodAlive()          { return phoenixGodAlive; }
    public boolean  hasPhoenixEverSpawned()       { return phoenixGodEverSpawned; }
    public BlockPos getAltarPos()                 { return altarPos; }
    public void     setAltarPos(BlockPos pos)     { altarPos = pos; setDirty(); }

    public void markPhoenixGodAlive(UUID id) {
        phoenixGodAlive = true; phoenixGodEverSpawned = true;
        phoenixGodUUID  = id.toString(); setDirty();
    }
    public void markPhoenixGodDead() { phoenixGodAlive = false; phoenixGodUUID = null; setDirty(); }

    public static TrimWorldData load(CompoundTag tag) {
        TrimWorldData d = new TrimWorldData();
        d.infernoStructureSpawned = tag.getBoolean("InfernoSpawned");
        d.phoenixGodAlive         = tag.getBoolean("PhoenixAlive");
        d.phoenixGodEverSpawned   = tag.getBoolean("PhoenixEverSpawned");
        if (tag.contains("PhoenixUUID")) d.phoenixGodUUID = tag.getString("PhoenixUUID");
        if (tag.contains("AltarX"))
            d.altarPos = new BlockPos(tag.getInt("AltarX"), tag.getInt("AltarY"), tag.getInt("AltarZ"));

        CompoundTag claimed = tag.getCompound("ClaimedTrims");
        claimed.getAllKeys().forEach(k -> d.claimedTrims.put(k, claimed.getBoolean(k)));
        CompoundTag uses = tag.getCompound("TrimUses");
        uses.getAllKeys().forEach(k -> d.trimUses.put(k, uses.getInt(k)));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("InfernoSpawned",     infernoStructureSpawned);
        tag.putBoolean("PhoenixAlive",       phoenixGodAlive);
        tag.putBoolean("PhoenixEverSpawned", phoenixGodEverSpawned);
        if (phoenixGodUUID != null) tag.putString("PhoenixUUID", phoenixGodUUID);
        if (altarPos != null) {
            tag.putInt("AltarX", altarPos.getX());
            tag.putInt("AltarY", altarPos.getY());
            tag.putInt("AltarZ", altarPos.getZ());
        }
        CompoundTag claimed = new CompoundTag(); claimedTrims.forEach(claimed::putBoolean);
        CompoundTag uses    = new CompoundTag(); trimUses.forEach(uses::putInt);
        tag.put("ClaimedTrims", claimed); tag.put("TrimUses", uses);
        return tag;
    }
}
