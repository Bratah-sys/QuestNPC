package com.questnpc.client;

import com.questnpc.QuestNPCLogger;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Клиентский инициализатор QuestNPC.
 *
 * <p>Точка входа {@code entrypoints.client} в {@code fabric.mod.json}. На выделенном
 * сервере не вызывается вообще, поэтому вся клиентская регистрация (рендерер, HUD,
 * кейбинды, приём S2C-пакетов, ресурс-пак кастомных моделей) живёт здесь и только здесь.</p>
 */
@Environment(EnvType.CLIENT)
public class QuestNPCClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        QuestNPCLogger.info("Клиентская инициализация QuestNPC");

        QuestNPCLogger.info("Клиентская инициализация QuestNPC завершена");
    }
}
