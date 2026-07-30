package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.entity.QuestNPCEntity;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * C2S-пакет: удаление NPC.
 * Сервер проверяет расстояние и вызывает entity.discard().
 */
public class DeleteNPCPacket implements FabricPacket {

    public static final PacketType<DeleteNPCPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "delete_npc"), DeleteNPCPacket::new);

    private final int entityId;

    public DeleteNPCPacket(int entityId) {
        this.entityId = entityId;
    }

    public DeleteNPCPacket(FriendlyByteBuf buf) {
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

    public static void handle(DeleteNPCPacket packet, ServerPlayer player, PacketSender responseSender) {
        Entity entity = player.serverLevel().getEntity(packet.entityId);
        if (!(entity instanceof QuestNPCEntity npc)) {
            QuestNPCLogger.warn("Игрок {} попытался удалить несуществующего NPC {}",
                    player.getName().getString(), packet.entityId);
            return;
        }

        // Проверка серверной сессии (v2.5.4, BUG-003) — в дополнение к дистанции
        if (!NPCMenuSessionManager.getInstance().isSessionActive(player.getUUID(), packet.entityId)) {
            QuestNPCLogger.warn("Игрок {} не имеет активной сессии для NPC {} — пакет Delete отклонён",
                    player.getName().getString(), packet.entityId);
            return;
        }

        // Проверка расстояния (≤16 блоков) — Delete остаётся деструктивной операцией
        if (player.distanceToSqr(npc) > 256.0) {
            QuestNPCLogger.warn("Игрок {} слишком далеко от NPC {} для удаления",
                    player.getName().getString(), packet.entityId);
            player.sendSystemMessage(Component.literal("\u00a7c[QuestNPC] ")
                    .append(Component.translatable("message.questnpc.too_far_to_delete")));
            return;
        }

        int x = (int) npc.getX();
        int y = (int) npc.getY();
        int z = (int) npc.getZ();

        npc.discard();

        QuestNPCLogger.info("Игрок {} удалил NPC {} на [{}, {}, {}]",
                player.getName().getString(), packet.entityId, x, y, z);

        player.sendSystemMessage(Component.translatable("message.questnpc.npc_deleted"));
    }
}
