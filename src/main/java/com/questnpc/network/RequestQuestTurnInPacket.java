package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.capability.PlayerQuestAttachment;
import com.questnpc.capability.PlayerQuestProgress;
import com.questnpc.capability.QuestKey;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.quest.QuestDefinition;
import com.questnpc.entity.quest.QuestObjective;
import com.questnpc.entity.quest.QuestReward;
import com.questnpc.entity.quest.RewardGrantContext;
import com.questnpc.entity.quest.objective.BringObjective;
import com.questnpc.events.QuestChatHelper;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * C→S: игрок сдаёт готовый квест из вкладки «Сдать».
 * Defense-in-depth: сервер ПОВТОРНО проверяет {@link QuestDefinition#isReadyToTurnIn}.
 *
 * <p>Stage 5 (v2.9.4): rewards остаются stub'ом — {@link QuestChatHelper#sendRewardGranted}
 * шлёт chat «Награда: X», реальный {@link QuestReward#grant} не вызывается. Реальная
 * выдача — Этап 6.
 *
 * <p>Пакет ID 22.
 */
public class RequestQuestTurnInPacket implements FabricPacket {

    public static final PacketType<RequestQuestTurnInPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "request_quest_turn_in"), RequestQuestTurnInPacket::new);

    private final int npcEntityId;
    private final String questId;

    public RequestQuestTurnInPacket(int npcEntityId, String questId) {
        this.npcEntityId = npcEntityId;
        this.questId = questId;
    }

    public RequestQuestTurnInPacket(FriendlyByteBuf buf) {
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

    public static void handle(RequestQuestTurnInPacket msg, ServerPlayer player, PacketSender responseSender) {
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
        if (!prog.isActive(key)) return;
        if (!finalQuest.isReadyToTurnIn(prog, key, player)) {
            QuestChatHelper.sendBringFailed(player);
            return;
        }

        // Списать Bring-предметы
        for (QuestObjective obj : finalQuest.getObjectives()) {
            if (obj instanceof BringObjective bo) {
                bo.consumeFromInventory(player);
            }
        }

        // Stage 6 (v2.9.5): реальная выдача — grant() сначала, потом chat-feedback.
        RewardGrantContext grantCtx = new RewardGrantContext(player, npc, finalQuest.getId());
        for (QuestReward reward : finalQuest.getRewards()) {
            try {
                reward.grant(grantCtx);
            } catch (Exception ex) {
                com.questnpc.QuestNPCLogger.warn("Reward grant() threw exception: quest={}, player={}, err={}",
                        finalQuest.getId(), player.getName().getString(), ex.getMessage());
            }
            QuestChatHelper.sendRewardGranted(player, reward);
        }

        prog.markCompleted(key, player.level().getGameTime());
        QuestChatHelper.sendQuestCompleted(player, finalQuest);
        QuestChatHelper.syncProgressToClient(player);
    }
}
