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
 * C2S-пакет: переименование NPC.
 * Клиент отправляет entityId и новое имя, сервер применяет setCustomName.
 */
public class RenameNPCPacket implements FabricPacket {

    public static final PacketType<RenameNPCPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "rename_npc"), RenameNPCPacket::new);

    private final int entityId;
    private final String newName;

    public RenameNPCPacket(int entityId, String newName) {
        this.entityId = entityId;
        this.newName = newName;
    }

    public RenameNPCPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readVarInt();
        this.newName = buf.readUtf(32);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeUtf(this.newName, 32);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(RenameNPCPacket packet, ServerPlayer player, PacketSender responseSender) {
        Entity entity = player.serverLevel().getEntity(packet.entityId);
        if (!(entity instanceof QuestNPCEntity npc)) {
            QuestNPCLogger.warn("Игрок {} попытался переименовать несуществующего NPC {}",
                    player.getName().getString(), packet.entityId);
            return;
        }

        // Проверка серверной сессии (заменяет проверку расстояния)
        if (!NPCMenuSessionManager.getInstance().isSessionActive(player.getUUID(), packet.entityId)) {
            QuestNPCLogger.warn("Игрок {} не имеет активной сессии для NPC {} — пакет Rename отклонён",
                    player.getName().getString(), packet.entityId);
            return;
        }

        // Валидация имени
        String name = packet.newName.trim();
        if (name.isEmpty() || name.length() > 32) {
            QuestNPCLogger.warn("Невалидное имя от игрока {} для NPC {}: '{}'",
                    player.getName().getString(), packet.entityId, packet.newName);
            return;
        }

        String oldName = npc.hasCustomName() ? npc.getCustomName().getString() : npc.getName().getString();
        npc.setCustomName(Component.literal(name));
        npc.setCustomNameVisible(true);

        QuestNPCLogger.info("Игрок {} переименовал NPC {}: '{}' → '{}'",
                player.getName().getString(), npc.getId(), oldName, name);

        player.sendSystemMessage(Component.translatable("message.questnpc.npc_renamed"));
    }
}
