package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.entity.QuestNPCEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C-пакет: синхронизирует узлы навигационного пути NPC с клиентом.
 * Отправляется при смене маршрута, не каждый тик.
 */
public class PathSyncPacket implements FabricPacket {

    public static final PacketType<PathSyncPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "path_sync"), PathSyncPacket::new);

    private final int entityId;
    private final List<Vec3> nodes;

    public PathSyncPacket(int entityId, List<Vec3> nodes) {
        this.entityId = entityId;
        this.nodes = nodes;
    }

    public PathSyncPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readVarInt();
        int count = buf.readVarInt();
        List<Vec3> nodes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            nodes.add(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
        }
        this.nodes = nodes;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeVarInt(this.nodes.size());
        for (Vec3 node : this.nodes) {
            buf.writeDouble(node.x);
            buf.writeDouble(node.y);
            buf.writeDouble(node.z);
        }
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    /** Приём на клиенте. Загрузчик вырезает этот класс на выделенном сервере. */
    @Environment(EnvType.CLIENT)
    public static final class ClientHandler {

        private ClientHandler() {}

        public static void handle(PathSyncPacket packet, LocalPlayer player, PacketSender responseSender) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            Entity entity = mc.level.getEntity(packet.entityId);
            if (entity instanceof QuestNPCEntity npc) {
                npc.setClientPathNodes(packet.nodes);
            }
        }
    }
}
