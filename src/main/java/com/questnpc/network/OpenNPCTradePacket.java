package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.entity.QuestNPCEntity;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class OpenNPCTradePacket implements FabricPacket {

    public static final PacketType<OpenNPCTradePacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "open_npc_trade"), OpenNPCTradePacket::new);

    private final int entityId;

    public OpenNPCTradePacket(int entityId) {
        this.entityId = entityId;
    }

    public OpenNPCTradePacket(FriendlyByteBuf buf) {
        this.entityId = buf.readInt();
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeInt(this.entityId);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(OpenNPCTradePacket msg, ServerPlayer player, PacketSender responseSender) {
        if (player.level().getEntity(msg.entityId) instanceof QuestNPCEntity npc) {
            // Сервер вызывает запуск оригинальных торгов
            npc.startServerTrading(player);
        }
    }
}
