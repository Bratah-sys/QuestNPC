package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.entity.QuestNPCEntity;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;

/**
 * C2S-пакет: клиент отправляет запрос на смену модели NPC.
 */
public class ChangeModelPacket implements FabricPacket {

    public static final PacketType<ChangeModelPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "change_model"), ChangeModelPacket::new);

    private final int entityId;
    private final String modelType;

    public ChangeModelPacket(int entityId, String modelType) {
        this.entityId = entityId;
        this.modelType = modelType != null ? modelType : "";
    }

    public ChangeModelPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readVarInt();
        this.modelType = buf.readUtf(256);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeUtf(this.modelType, 256);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(ChangeModelPacket packet, ServerPlayer player, PacketSender responseSender) {
        Entity entity = player.serverLevel().getEntity(packet.entityId);
        if (!(entity instanceof QuestNPCEntity npc)) {
            QuestNPCLogger.warn("Игрок {} попытался сменить модель несуществующего NPC {}",
                    player.getName().getString(), packet.entityId);
            return;
        }

        // Проверка серверной сессии (заменяет проверку расстояния)
        if (!NPCMenuSessionManager.getInstance().isSessionActive(player.getUUID(), packet.entityId)) {
            QuestNPCLogger.warn("Игрок {} не имеет активной сессии для NPC {} — пакет ChangeModel отклонён",
                    player.getName().getString(), packet.entityId);
            return;
        }

        // Валидация: пустая строка = сброс к дефолту
        if (!packet.modelType.isEmpty()) {
            if (packet.modelType.startsWith("custom:")) {
                // Кастомная модель — проверяем что имя не пустое и содержит только допустимые символы
                String customName = packet.modelType.substring("custom:".length());
                if (customName.isEmpty() || !customName.matches("[a-zA-Z0-9_\\-]+")) {
                    QuestNPCLogger.warn("Невалидное имя кастомной модели '{}' от игрока {} для NPC {}",
                            packet.modelType, player.getName().getString(), packet.entityId);
                    return;
                }
            } else {
                // Ванильный моб — проверяем что EntityType существует
                ResourceLocation rl = ResourceLocation.tryParse(packet.modelType);
                if (rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
                    QuestNPCLogger.warn("Невалидный тип модели '{}' от игрока {} для NPC {}",
                            packet.modelType, player.getName().getString(), packet.entityId);
                    return;
                }
            }
        }

        String oldModel = npc.getModelEntityType();
        EntityDimensions oldDims = npc.getCurrentDimensions();
        npc.setModelEntityType(packet.modelType);
        EntityDimensions newDims = npc.getCurrentDimensions();

        QuestNPCLogger.info("Игрок {} сменил модель NPC {}: '{}' -> '{}', dimensions: {}x{} -> {}x{}",
                player.getName().getString(), npc.getId(),
                oldModel.isEmpty() ? "default" : oldModel,
                packet.modelType.isEmpty() ? "default" : packet.modelType,
                oldDims.width, oldDims.height, newDims.width, newDims.height);

        // Локализованное имя для сообщения
        String displayName = packet.modelType.isEmpty() ? "Default" : packet.modelType;
        player.sendSystemMessage(Component.translatable("message.questnpc.model_changed", displayName));
    }
}
