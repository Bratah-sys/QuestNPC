package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.capability.PlayerQuestAttachment;
import com.questnpc.capability.PlayerQuestProgress;
import com.questnpc.capability.QuestKey;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.quest.QuestDefinition;
import com.questnpc.events.QuestChatHelper;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * C→S: игрок отказывается от активного квеста.
 * Stage 5 (v2.9.4), пакет ID 23.
 */
public class RequestQuestAbandonPacket implements FabricPacket {

    public static final PacketType<RequestQuestAbandonPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "request_quest_abandon"), RequestQuestAbandonPacket::new);

    private final int npcEntityId;
    private final String questId;

    public RequestQuestAbandonPacket(int npcEntityId, String questId) {
        this.npcEntityId = npcEntityId;
        this.questId = questId;
    }

    public RequestQuestAbandonPacket(FriendlyByteBuf buf) {
        this.npcEntityId = buf.readInt();
        this.questId = buf.readUtf();
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeInt(this.npcEntityId);
        buf.writeUtf(this.questId);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(RequestQuestAbandonPacket msg, ServerPlayer player, PacketSender responseSender) {
        if (!(player.level().getEntity(msg.npcEntityId) instanceof QuestNPCEntity npc)) return;

        QuestDefinition quest = null;
        for (QuestDefinition q : npc.getQuests()) {
            if (q.getId().equals(msg.questId)) { quest = q; break; }
        }
        if (quest == null) return;

        QuestKey key = new QuestKey(npc.getUUID(), quest.getId());
        QuestDefinition finalQuest = quest;
        PlayerQuestProgress prog = PlayerQuestAttachment.get(player);
        if (!prog.isActive(key)) return;
        prog.abandonQuest(key);
        QuestChatHelper.sendQuestAbandoned(player, finalQuest);
        QuestChatHelper.syncProgressToClient(player);
    }
}
