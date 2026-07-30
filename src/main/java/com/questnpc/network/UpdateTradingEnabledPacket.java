package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.entity.QuestNPCEntity;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * C2S-пакет: включает/выключает торговлю для NPC.
 */
public class UpdateTradingEnabledPacket implements FabricPacket {

    public static final PacketType<UpdateTradingEnabledPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "update_trading_enabled"), UpdateTradingEnabledPacket::new);

    private final int entityId;
    private final boolean enabled;

    public UpdateTradingEnabledPacket(int entityId, boolean enabled) {
        this.entityId = entityId;
        this.enabled = enabled;
    }

    public UpdateTradingEnabledPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readVarInt();
        this.enabled = buf.readBoolean();
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeBoolean(this.enabled);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(UpdateTradingEnabledPacket packet, ServerPlayer player, PacketSender responseSender) {
        Entity entity = player.serverLevel().getEntity(packet.entityId);
        if (!(entity instanceof QuestNPCEntity npc)) {
            QuestNPCLogger.warn("UpdateTradingEnabled: NPC {} не найден", packet.entityId);
            return;
        }

        if (!NPCMenuSessionManager.getInstance().isSessionActive(player.getUUID(), packet.entityId)) {
            QuestNPCLogger.warn("UpdateTradingEnabled: нет активной сессии для игрока {} NPC {}",
                    player.getName().getString(), packet.entityId);
            return;
        }

        npc.setTradingEnabled(packet.enabled);
        QuestNPCLogger.info("Игрок {} {} торговлю для NPC {}",
                player.getName().getString(), packet.enabled ? "включил" : "выключил", packet.entityId);
    }
}
