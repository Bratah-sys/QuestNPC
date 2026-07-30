package com.questnpc.client.network;

import com.questnpc.network.ModNetwork;
import com.questnpc.network.OpenNPCMenuPacket;
import com.questnpc.network.OpenPlayerQuestListPacket;
import com.questnpc.network.PathSyncPacket;
import com.questnpc.network.ScheduleSyncPacket;
import com.questnpc.network.SyncPlayerQuestProgressPacket;
import com.questnpc.network.ToggleVisualizationPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;

import java.util.concurrent.CompletableFuture;

/**
 * Регистрация приёма S2C-пакетов и ответа на login-хендшейк.
 *
 * <p>Класс клиентский целиком, вызывается только из {@code onInitializeClient()}.
 * Сами классы пакетов остаются в общем коде — сервер-отправитель использует их
 * {@code TYPE} и {@code write}; клиентские только тела приёма.</p>
 */
@Environment(EnvType.CLIENT)
public final class QuestNPCClientNetwork {

    private QuestNPCClientNetwork() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                ToggleVisualizationPacket.TYPE, ToggleVisualizationPacket.ClientHandler::handle);
        ClientPlayNetworking.registerGlobalReceiver(
                PathSyncPacket.TYPE, PathSyncPacket.ClientHandler::handle);
        ClientPlayNetworking.registerGlobalReceiver(
                OpenNPCMenuPacket.TYPE, OpenNPCMenuPacket.ClientHandler::handle);
        ClientPlayNetworking.registerGlobalReceiver(
                ScheduleSyncPacket.TYPE, ScheduleSyncPacket.ClientHandler::handle);
        ClientPlayNetworking.registerGlobalReceiver(
                OpenPlayerQuestListPacket.TYPE, OpenPlayerQuestListPacket.ClientHandler::handle);
        ClientPlayNetworking.registerGlobalReceiver(
                SyncPlayerQuestProgressPacket.TYPE, SyncPlayerQuestProgressPacket.ClientHandler::handle);

        // Ответ на login-запрос сервера: своя версия протокола.
        ClientLoginNetworking.registerGlobalReceiver(ModNetwork.HANDSHAKE_ID,
                (client, handler, buf, listenerAdder) -> CompletableFuture.completedFuture(
                        PacketByteBufs.create().writeUtf(ModNetwork.PROTOCOL_VERSION)));
    }
}
