package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.capability.PlayerQuestAttachment;
import com.questnpc.capability.PlayerQuestProgress;
import com.questnpc.capability.QuestKey;
import com.questnpc.capability.QuestRegistry;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.quest.QuestDefinition;
import com.questnpc.events.QuestChatHelper;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Stage 8 (v2.9.8): C→S отказ от квеста из
 * {@link com.questnpc.client.gui.PlayerQuestJournalScreen}.
 *
 * <p>В отличие от {@link RequestQuestAbandonPacket} (ID 23, использует {@code npcEntityId}),
 * этот пакет идентифицирует NPC по UUID через {@link QuestRegistry#lookupNpc} —
 * необходимо для случая, когда NPC находится в другом измерении и недоступен через
 * {@code player.level().getEntity(int)}.
 *
 * <p>Пакет ID 26.
 */
public class RequestJournalAbandonPacket implements FabricPacket {

    public static final PacketType<RequestJournalAbandonPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "request_journal_abandon"), RequestJournalAbandonPacket::new);

    private final UUID npcUuid;
    private final String questId;

    public RequestJournalAbandonPacket(UUID npcUuid, String questId) {
        this.npcUuid = npcUuid;
        this.questId = questId;
    }

    public RequestJournalAbandonPacket(FriendlyByteBuf buf) {
        this.npcUuid = buf.readUUID();
        this.questId = buf.readUtf();
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(this.npcUuid);
        buf.writeUtf(this.questId);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(RequestJournalAbandonPacket msg, ServerPlayer sp, PacketSender responseSender) {
        MinecraftServer server = sp.getServer();
        if (server == null) return;

        QuestNPCEntity npc = QuestRegistry.lookupNpc(msg.npcUuid, server);
        // Если NPC не загружен (chunks unloaded) — мы всё равно можем сделать abandon
        // т.к. ключ известен. Используем lookup как best-effort для получения QuestDefinition
        // (для chat-сообщения).
        QuestKey key = new QuestKey(msg.npcUuid, msg.questId);
        QuestDefinition quest = null;
        if (npc != null) {
            for (QuestDefinition q : npc.getQuests()) {
                if (q.getId().equals(msg.questId)) { quest = q; break; }
            }
        }
        final QuestDefinition finalQuest = quest;
        PlayerQuestProgress prog = PlayerQuestAttachment.get(sp);
        if (!prog.isActive(key)) return;
        prog.abandonQuest(key);
        if (finalQuest != null) {
            QuestChatHelper.sendQuestAbandoned(sp, finalQuest);
        }
        QuestChatHelper.syncProgressToClient(sp);
    }
}
