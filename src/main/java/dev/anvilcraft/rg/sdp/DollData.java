package dev.anvilcraft.rg.sdp;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * 一个假人（玩偶）的完整数据。假人实体本身是 ServerPlayer，
 * 这里保存的是额外信息：显示名、皮肤来源、生成点、重生点、主人、授权名单等。
 */
public class DollData {
    public UUID uuid;
    public String internalName;
    public String displayName;
    public GameProfile profile;
    public UUID owner;
    public final Set<UUID> authorized = new HashSet<>();

    public ResourceKey<Level> spawnDim;
    public double spawnX;
    public double spawnY;
    public double spawnZ;
    public float spawnYaw;
    public float spawnPitch;

    public ResourceKey<Level> respawnDim;
    public double respawnX;
    public double respawnY;
    public double respawnZ;
    public float respawnYaw;

    /** 假人离线时的完整玩家 NBT（背包、血量、状态等）。 */
    public CompoundTag playerTag = new CompoundTag();

    /** 通过 /player <name> skin <本地路径> 指定的皮肤 PNG；空表示使用档案皮肤。 */
    public byte[] skinPng;

    /** 自定义皮肤是否为 slim（3 像素手臂）。 */
    public boolean skinSlim = true;

    /** 是否由本模组的 /doll 创建并需要跨重启保存。 */
    public boolean persistent = true;

    /** 是否让这个假人跟随目标（附身时不会移动本体雕像）。 */
    public boolean follow;

    /** 跟随目标玩家 UUID；命令里可以是玩家名，也可以是某个假人当前操控者的名字。 */
    public UUID followTarget;

    /** 渲染成“头大身子小”的玩偶比例（只在客户端渲染层生效）。 */
    public boolean toy;

    /**
     * 上次记录到的实际位置。重进存档时按这里放回去，而不是拉回生成点——
     * 用 Carry 之类把假人抱到别处之后，位置要被记住。
     */
    public boolean hasLastPos;
    public ResourceKey<Level> lastDim;
    public double lastX;
    public double lastY;
    public double lastZ;
    public float lastYaw;
    public float lastPitch;

    public DollData() {
    }

    public DollData(UUID uuid, String internalName, String displayName, GameProfile profile,
                    UUID owner, ResourceKey<Level> spawnDim, double x, double y, double z,
                    float yaw, float pitch) {
        this.uuid = uuid;
        this.internalName = internalName;
        this.displayName = displayName;
        this.profile = profile;
        this.owner = owner;
        this.spawnDim = spawnDim;
        this.spawnX = x;
        this.spawnY = y;
        this.spawnZ = z;
        this.spawnYaw = yaw;
        this.spawnPitch = pitch;
    }

    public static DollData load(CompoundTag tag) {
        try {
            DollData d = new DollData();
            d.uuid = tag.getUUID("uuid");
            d.internalName = tag.getString("internal_name");
            d.displayName = tag.getString("display_name");
            if (d.displayName.isEmpty()) d.displayName = d.internalName;
            d.owner = tag.contains("owner") ? tag.getUUID("owner") : null;
            d.persistent = !tag.contains("persistent") || tag.getBoolean("persistent");
            d.follow = tag.getBoolean("follow");
            d.toy = tag.getBoolean("toy");
            if (tag.contains("follow_target")) {
                try {
                    d.followTarget = UUID.fromString(tag.getString("follow_target"));
                } catch (IllegalArgumentException ignored) {
                }
            }
            // 旧存档只有 follow 布尔值，没有目标：默认跟随主人。
            if (d.follow && d.followTarget == null) {
                d.followTarget = d.owner;
            }

            GameProfile profile = new GameProfile(d.uuid, d.internalName);
            CompoundTag profileTag = tag.getCompound("profile");
            if (!profileTag.isEmpty()) {
                profile = new GameProfile(profileTag.getUUID("uuid"), profileTag.getString("name"));
                ListTag props = profileTag.getList("properties", Tag.TAG_COMPOUND);
                for (int i = 0; i < props.size(); i++) {
                    CompoundTag pt = props.getCompound(i);
                    String name = pt.getString("name");
                    String value = pt.getString("value");
                    String signature = pt.contains("signature") ? pt.getString("signature") : null;
                    if (name.isEmpty() || value.isEmpty()) continue;
                    profile.getProperties().put(name, new Property(name, value, signature));
                }
            }
            d.profile = profile;

            ListTag auth = tag.getList("authorized", Tag.TAG_INT_ARRAY);
            for (int i = 0; i < auth.size(); i++) {
                // 使用 UUID 的 int 数组格式保存最省事，但 ListTag 的 INT_ARRAY 元素读取比较绕，
                // 这里改为字符串列表，兼容旧格式。
            }
            ListTag authNames = tag.getList("authorized_names", Tag.TAG_STRING);
            for (int i = 0; i < authNames.size(); i++) {
                try {
                    d.authorized.add(UUID.fromString(authNames.getString(i)));
                } catch (IllegalArgumentException ignored) {
                }
            }

            d.spawnDim = readDim(tag.getString("spawn_dim"));
            d.spawnX = tag.getDouble("spawn_x");
            d.spawnY = tag.getDouble("spawn_y");
            d.spawnZ = tag.getDouble("spawn_z");
            d.spawnYaw = tag.getFloat("spawn_yaw");
            d.spawnPitch = tag.getFloat("spawn_pitch");

            if (tag.contains("respawn_dim")) {
                d.respawnDim = readDim(tag.getString("respawn_dim"));
                d.respawnX = tag.getDouble("respawn_x");
                d.respawnY = tag.getDouble("respawn_y");
                d.respawnZ = tag.getDouble("respawn_z");
                d.respawnYaw = tag.getFloat("respawn_yaw");
            }

            d.playerTag = tag.getCompound("player_tag").copy();
            d.skinPng = tag.contains("skin_png") ? tag.getByteArray("skin_png") : null;
            d.skinSlim = !tag.contains("skin_slim") || tag.getBoolean("skin_slim");
            d.hasLastPos = tag.getBoolean("has_last_pos");
            if (d.hasLastPos) {
                d.lastDim = readDim(tag.getString("last_dim"));
                d.lastX = tag.getDouble("last_x");
                d.lastY = tag.getDouble("last_y");
                d.lastZ = tag.getDouble("last_z");
                d.lastYaw = tag.getFloat("last_yaw");
                d.lastPitch = tag.getFloat("last_pitch");
            }
            return d;
        } catch (Exception e) {
            SiliconeDollsPlus.LOGGER.error("Failed to read doll data", e);
            return null;
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("uuid", this.uuid);
        tag.putString("internal_name", this.internalName);
        tag.putString("display_name", this.displayName);
        if (this.owner != null) tag.putUUID("owner", this.owner);
        tag.putBoolean("persistent", this.persistent);
        tag.putBoolean("follow", this.follow);
        tag.putBoolean("toy", this.toy);
        if (this.followTarget != null) tag.putString("follow_target", this.followTarget.toString());

        CompoundTag profileTag = new CompoundTag();
        profileTag.putUUID("uuid", this.profile.getId());
        profileTag.putString("name", this.profile.getName());
        ListTag props = new ListTag();
        for (String key : this.profile.getProperties().keySet()) {
            for (Property property : this.profile.getProperties().get(key)) {
                CompoundTag pt = new CompoundTag();
                pt.putString("name", key);
                pt.putString("value", property.value());
                if (property.signature() != null && !property.signature().isEmpty()) {
                    pt.putString("signature", property.signature());
                }
                props.add(pt);
            }
        }
        profileTag.put("properties", props);
        tag.put("profile", profileTag);

        ListTag authNames = new ListTag();
        for (UUID id : this.authorized) {
            authNames.add(net.minecraft.nbt.StringTag.valueOf(id.toString()));
        }
        tag.put("authorized_names", authNames);

        tag.putString("spawn_dim", this.spawnDim.location().toString());
        tag.putDouble("spawn_x", this.spawnX);
        tag.putDouble("spawn_y", this.spawnY);
        tag.putDouble("spawn_z", this.spawnZ);
        tag.putFloat("spawn_yaw", this.spawnYaw);
        tag.putFloat("spawn_pitch", this.spawnPitch);

        if (this.respawnDim != null) {
            tag.putString("respawn_dim", this.respawnDim.location().toString());
            tag.putDouble("respawn_x", this.respawnX);
            tag.putDouble("respawn_y", this.respawnY);
            tag.putDouble("respawn_z", this.respawnZ);
            tag.putFloat("respawn_yaw", this.respawnYaw);
        }

        tag.put("player_tag", this.playerTag.copy());
        if (this.skinPng != null && this.skinPng.length > 0) {
            tag.putByteArray("skin_png", this.skinPng);
            tag.putBoolean("skin_slim", this.skinSlim);
        }
        if (this.hasLastPos && this.lastDim != null) {
            tag.putBoolean("has_last_pos", true);
            tag.putString("last_dim", this.lastDim.location().toString());
            tag.putDouble("last_x", this.lastX);
            tag.putDouble("last_y", this.lastY);
            tag.putDouble("last_z", this.lastZ);
            tag.putFloat("last_yaw", this.lastYaw);
            tag.putFloat("last_pitch", this.lastPitch);
        }
        return tag;
    }

    private static ResourceKey<Level> readDim(String value) {
        ResourceLocation location = ResourceLocation.tryParse(value);
        if (location == null) location = Level.OVERWORLD.location();
        return ResourceKey.create(Registries.DIMENSION, location);
    }
}
