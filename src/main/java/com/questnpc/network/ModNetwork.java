package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerLoginConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerLoginNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Регистрация приёма C2S-пакетов и сверка версии протокола.
 *
 * <p>Объекта-канала на Fabric не существует: канал — это {@link ResourceLocation} в
 * каждом вызове, а диспетчеризация идёт по нему, поэтому числовые id пакетов 0–26
 * исчезли — у каждого пакета свой канал внутри его {@code PacketType}.</p>
 *
 * <p>Готового механизма сверки версии протокола в Fabric тоже нет: {@code depends} в
 * манифесте — это правила разрешения зависимостей локальной установки, списки модов
 * клиента и сервера загрузчик не сравнивает. Поэтому сверка сделана вручную на
 * login-фазе: несовпадение отсекается <b>до</b> входа в мир, ровно как это делал Forge.
 * Флаг {@code understood == false} в ответе — это и есть «мода на клиенте нет».</p>
 */
public final class ModNetwork {

    public static final String PROTOCOL_VERSION = "12";

    /** Канал login-фазового хендшейка. */
    public static final ResourceLocation HANDSHAKE_ID =
            new ResourceLocation(QuestNPC.MOD_ID, "handshake");

    private ModNetwork() {}

    /** Приём C2S-пакетов. Вызывается из {@code onInitialize()}; регистрация одноразовая. */
    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(RequestPatrolChangePacket.TYPE, RequestPatrolChangePacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(UpdateNPCSettingsPacket.TYPE, UpdateNPCSettingsPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(RenameNPCPacket.TYPE, RenameNPCPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(DeleteNPCPacket.TYPE, DeleteNPCPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(ChangeModelPacket.TYPE, ChangeModelPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(CloseMenuPacket.TYPE, CloseMenuPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(UpdateTradingEnabledPacket.TYPE, UpdateTradingEnabledPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(UpdateTradeOffersPacket.TYPE, UpdateTradeOffersPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(UpdateSchedulePacket.TYPE, UpdateSchedulePacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(RequestPatrolBrushPacket.TYPE, RequestPatrolBrushPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(FinishPatrolPaintPacket.TYPE, FinishPatrolPaintPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(UpdateEquipmentPacket.TYPE, UpdateEquipmentPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(UpdateNPCQuestsPacket.TYPE, UpdateNPCQuestsPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(OpenNPCTradePacket.TYPE, OpenNPCTradePacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(OpenNPCQuestsPacket.TYPE, OpenNPCQuestsPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(RequestQuestAcceptPacket.TYPE, RequestQuestAcceptPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(RequestQuestTurnInPacket.TYPE, RequestQuestTurnInPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(RequestQuestAbandonPacket.TYPE, RequestQuestAbandonPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(RequestJournalRefreshPacket.TYPE, RequestJournalRefreshPacket::handle);
        ServerPlayNetworking.registerGlobalReceiver(RequestJournalAbandonPacket.TYPE, RequestJournalAbandonPacket::handle);

        QuestNPCLogger.info("Зарегистрирован приём C2S-пакетов, версия протокола {}", PROTOCOL_VERSION);
    }

    /** Login-фазовая сверка версии протокола. */
    public static void registerHandshake() {
        ServerLoginConnectionEvents.QUERY_START.register((handler, server, sender, synchronizer) ->
                sender.sendPacket(HANDSHAKE_ID, PacketByteBufs.create().writeUtf(PROTOCOL_VERSION)));

        ServerLoginNetworking.registerGlobalReceiver(HANDSHAKE_ID,
                (server, handler, understood, buf, synchronizer, responseSender) -> {
                    if (!understood) {
                        handler.disconnect(Component.literal(
                                "QuestNPC: мод не установлен на клиенте (требуется протокол "
                                        + PROTOCOL_VERSION + ")"));
                        return;
                    }
                    String clientVersion = buf.readUtf();
                    if (!PROTOCOL_VERSION.equals(clientVersion)) {
                        handler.disconnect(Component.literal(
                                "QuestNPC: несовпадение версии протокола — на сервере "
                                        + PROTOCOL_VERSION + ", на клиенте " + clientVersion));
                    }
                });
    }
}
