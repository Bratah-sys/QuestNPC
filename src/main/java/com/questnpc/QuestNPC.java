package com.questnpc;

import net.fabricmc.api.ModInitializer;

/**
 * Главный класс мода QuestNPC — общий (клиент + сервер) инициализатор.
 *
 * <p>Клиентская часть живёт в {@code com.questnpc.client.QuestNPCClient} и
 * <b>не упоминается отсюда нигде</b>: класс с {@code @Environment(EnvType.CLIENT)}
 * физически вырезается загрузчиком на выделенном сервере, а любая ссылка на него
 * из класса, который сервер загружает, даёт {@code NoClassDefFoundError}.</p>
 */
public class QuestNPC implements ModInitializer {

    public static final String MOD_ID = "questnpc";
    public static final String MOD_VERSION = "0.3.1-alpha-menurefactor-v2.9.8-quest-journal";

    @Override
    public void onInitialize() {
        QuestNPCLogger.info("Инициализация мода QuestNPC v{}", MOD_VERSION);

        QuestNPCLogger.info("Инициализация QuestNPC завершена");
    }
}
