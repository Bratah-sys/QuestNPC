package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.events.QuestChatHelper;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Stage 8 (v2.9.8): C→S manual refresh from
 * {@link com.questnpc.client.gui.PlayerQuestJournalScreen}.
 *
 * <p>Empty payload — игрок жмёт кнопку «Обновить» → сервер пересобирает journal
 * snapshot и шлёт обратно через {@link SyncPlayerQuestProgressPacket}. Без roundtrip'а
 * данные могут устареть если последний sync был давно (например игрок ушёл в другой мир,
 * админ удалил/добавил квест).
 *
 * <p>Кнопка disabled на 2 секунды после клика — защита от spam'а.
 */
public class RequestJournalRefreshPacket implements FabricPacket {

    public static final PacketType<RequestJournalRefreshPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "request_journal_refresh"),
            RequestJournalRefreshPacket::new);

    public RequestJournalRefreshPacket() {}

    public RequestJournalRefreshPacket(FriendlyByteBuf buf) {
        // empty
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        // empty
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void handle(RequestJournalRefreshPacket msg, ServerPlayer sp, PacketSender responseSender) {
        QuestChatHelper.syncProgressToClient(sp);
    }
}
