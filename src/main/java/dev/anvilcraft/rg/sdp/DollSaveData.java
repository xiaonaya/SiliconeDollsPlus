package dev.anvilcraft.rg.sdp;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class DollSaveData extends SavedData {
    public static final String NAME = "silicone_dolls_plus";
    public final Map<UUID, DollData> dolls = new LinkedHashMap<>();
    public final Map<UUID, DollPossessionData> possessions = new LinkedHashMap<>();

    public static DollSaveData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DollSaveData::new, (tag, provider) -> load(tag)), NAME);
    }

    public static DollSaveData load(CompoundTag tag) {
        DollSaveData data = new DollSaveData();
        ListTag list = tag.getList("dolls", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            DollData doll = DollData.load(list.getCompound(i));
            if (doll != null && doll.uuid != null) {
                data.dolls.put(doll.uuid, doll);
            }
        }
        ListTag possessionList = tag.getList("possessions", Tag.TAG_COMPOUND);
        for (int i = 0; i < possessionList.size(); i++) {
            try {
                DollPossessionData possession = DollPossessionData.load(possessionList.getCompound(i));
                if (possession.player != null && possession.doll != null) {
                    data.possessions.put(possession.player, possession);
                }
            } catch (Exception ignored) {
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (DollData doll : this.dolls.values()) {
            list.add(doll.save());
        }
        tag.put("dolls", list);
        ListTag possessionList = new ListTag();
        for (DollPossessionData possession : this.possessions.values()) {
            possessionList.add(possession.save());
        }
        tag.put("possessions", possessionList);
        return tag;
    }
}
