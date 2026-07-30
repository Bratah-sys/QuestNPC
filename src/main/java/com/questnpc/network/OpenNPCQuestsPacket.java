package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.entity.QuestNPCEntity;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * C→S: игрок кликнул «Квесты» в хабе ({@link com.questnpc.client.gui.NPCInteractionScreen}).
 * Сервер собирает три списка (offerable / active / turnInReady) через
 * {@link QuestNPCEntity#startServerQuestInteraction} и шлёт обратно {@link OpenPlayerQuestListPacket}.
 *
 * <p>Stage 5 (v2.9.4), пакет ID 19.
 */
public class OpenNPCQuestsPacket implements FabricPacket {

    public static final PacketType<OpenNPCQuestsPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "open_npc_quests"), OpenNPCQuestsPacket::new);

    private final int entityId;

    public OpenNPCQuestsPacket(int entityId) {
        this.entityId = entityId;
    }

    public OpenNPCQuestsPacket(FriendlyByteBuf buf) {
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

    public static void handle(OpenNPCQuestsPacket msg, ServerPlayer player, PacketSender responseSender) {
        if (player.level().getEntity(msg.entityId) instanceof QuestNPCEntity npc) {
            npc.startServerQuestInteraction(player);
        }
    }
}
