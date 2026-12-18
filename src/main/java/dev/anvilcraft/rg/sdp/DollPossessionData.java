package dev.anvilcraft.rg.sdp;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;

import java.util.UUID;

/**
 * 玩家附身状态的持久化快照。
 *
 * <p>玩家退出/服务器关闭时不再强制 exit，而是保存这里的数据；
 * 下次登录时把玩家恢复到假人身体里，同时把本体雕像放回原位。
 */
public class DollPossessionData {
    public UUID player;
    public UUID doll;

    public ResourceKey<Level> playerDim;
    public double playerX;
    public double playerY;
    public double playerZ;
    public float playerYaw;
    public float playerPitch;

    public ResourceKey<Level> bodyDim;
    public double bodyX;
    public double bodyY;
    public double bodyZ;
    public float bodyYaw;
    public float bodyPitch;
    public Pose bodyPose = Pose.STANDING;
    public boolean bodyShift;
    public boolean bodySprint;

    /** 本体被打死、正在等待玩家选择“回本体/继续留在假人”时。 */
    public boolean bodyDown;

    public DollPossessionData() {
    }

    public static DollPossessionData capture(ServerPlayer player, DollManager.Possession state, boolean bodyDown) {
        DollPossessionData data = new DollPossessionData();
        data.player = player.getUUID();
        data.doll = state.doll;

        data.playerDim = player.level().dimension();
        data.playerX = player.getX();
        data.playerY = player.getY();
        data.playerZ = player.getZ();
        data.playerYaw = player.getYRot();
        data.playerPitch = player.getXRot();

        data.bodyDim = state.bodyDim;
        data.bodyX = state.bodyX;
        data.bodyY = state.bodyY;
        data.bodyZ = state.bodyZ;
        data.bodyYaw = state.bodyYaw;
        data.bodyPitch = state.bodyPitch;
        data.bodyPose = state.bodyPose;
        data.bodyShift = state.bodyShift;
        data.bodySprint = state.bodySprint;
        data.bodyDown = bodyDown;
        return data;
    }

    public static DollPossessionData load(CompoundTag tag) {
        DollPossessionData data = new DollPossessionData();
        data.player = tag.getUUID("player");
        data.doll = tag.getUUID("doll");
        data.playerDim = readDim(tag.getString("player_dim"));
        data.playerX = tag.getDouble("player_x");
        data.playerY = tag.getDouble("player_y");
        data.playerZ = tag.getDouble("player_z");
        data.playerYaw = tag.getFloat("player_yaw");
        data.playerPitch = tag.getFloat("player_pitch");
        data.bodyDim = readDim(tag.getString("body_dim"));
        data.bodyX = tag.getDouble("body_x");
        data.bodyY = tag.getDouble("body_y");
        data.bodyZ = tag.getDouble("body_z");
        data.bodyYaw = tag.getFloat("body_yaw");
        data.bodyPitch = tag.getFloat("body_pitch");
        try {
            data.bodyPose = Pose.valueOf(tag.getString("body_pose"));
        } catch (IllegalArgumentException ignored) {
            data.bodyPose = Pose.STANDING;
        }
        data.bodyShift = tag.getBoolean("body_shift");
        data.bodySprint = tag.getBoolean("body_sprint");
        data.bodyDown = tag.getBoolean("body_down");
        return data;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("player", this.player);
        tag.putUUID("doll", this.doll);
        tag.putString("player_dim", this.playerDim.location().toString());
        tag.putDouble("player_x", this.playerX);
        tag.putDouble("player_y", this.playerY);
        tag.putDouble("player_z", this.playerZ);
        tag.putFloat("player_yaw", this.playerYaw);
        tag.putFloat("player_pitch", this.playerPitch);
        tag.putString("body_dim", this.bodyDim.location().toString());
        tag.putDouble("body_x", this.bodyX);
        tag.putDouble("body_y", this.bodyY);
        tag.putDouble("body_z", this.bodyZ);
        tag.putFloat("body_yaw", this.bodyYaw);
        tag.putFloat("body_pitch", this.bodyPitch);
        tag.putString("body_pose", this.bodyPose.name());
        tag.putBoolean("body_shift", this.bodyShift);
        tag.putBoolean("body_sprint", this.bodySprint);
        tag.putBoolean("body_down", this.bodyDown);
        return tag;
    }

    private static ResourceKey<Level> readDim(String value) {
        ResourceLocation location = ResourceLocation.tryParse(value);
        if (location == null) location = Level.OVERWORLD.location();
        return ResourceKey.create(Registries.DIMENSION, location);
    }
}
