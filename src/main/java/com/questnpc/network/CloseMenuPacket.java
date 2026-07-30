package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * C2S-пакет: клиент сообщает серверу что закрыл меню NPC.
 * Сервер закрывает сессию в NPCMenuSessionManager.
 */
public class CloseMenuPacket implements FabricPacket {

    public static final PacketType<CloseMenuPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "close_menu"), CloseMenuPacket::new);

    private final int entityId;

    public CloseMenuPacket(int entityId) {
        this.entityId = entityId;
    }

    public CloseMenuPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readVarInt();
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(CloseMenuPacket packet, ServerPlayer player, PacketSender responseSender) {
        NPCMenuSessionManager.getInstance().closeSession(
                player.getUUID(), player.getName().getString());

        QuestNPCLogger.info("Игрок {} закрыл меню NPC {}",
                player.getName().getString(), packet.entityId);
    }
}
