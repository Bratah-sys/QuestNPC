package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.capability.PlayerQuestAttachment;
import com.questnpc.capability.PlayerQuestProgress;
import com.questnpc.capability.QuestKey;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.quest.QuestDefinition;
import com.questnpc.entity.quest.QuestObjective;
import com.questnpc.events.QuestChatHelper;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

/**
 * C→S: игрок принимает квест из вкладки «Доступные» в {@link com.questnpc.client.gui.PlayerQuestScreen}.
 * Defense-in-depth: сервер ПОВТОРНО проверяет {@link QuestDefinition#canOfferTo}.
 *
 * <p>Stage 5 (v2.9.4), пакет ID 21.
 */
public class RequestQuestAcceptPacket implements FabricPacket {

    public static final PacketType<RequestQuestAcceptPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "request_quest_accept"), RequestQuestAcceptPacket::new);

    private final int npcEntityId;
    private final String questId;

    public RequestQuestAcceptPacket(int npcEntityId, String questId) {
        this.npcEntityId = npcEntityId;
        this.questId = questId;
    }

    public RequestQuestAcceptPacket(FriendlyByteBuf buf) {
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

    public static void handle(RequestQuestAcceptPacket msg, ServerPlayer player, PacketSender responseSender) {
        if (!(player.level().getEntity(msg.npcEntityId) instanceof QuestNPCEntity npc)) return;
        if (!npc.isQuestsEnabled()) return;

        QuestDefinition quest = null;
        for (QuestDefinition q : npc.getQuests()) {
            if (q.getId().equals(msg.questId)) { quest = q; break; }
        }
        if (quest == null) return;

        QuestKey key = new QuestKey(npc.getUUID(), quest.getId());
        QuestDefinition finalQuest = quest;
        PlayerQuestProgress prog = PlayerQuestAttachment.get(player);
        if (prog.isActive(key) || prog.isCompleted(key)) return;
        if (!finalQuest.canOfferTo(player, npc.blockPosition(), npc)) return;

        List<String> objIds = new ArrayList<>();
        for (QuestObjective obj : finalQuest.getObjectives()) objIds.add(obj.getId());
        prog.acceptQuest(key, player.level().getGameTime(), objIds);

        QuestChatHelper.sendQuestAccepted(player, finalQuest);
        QuestChatHelper.syncProgressToClient(player);
    }
}
