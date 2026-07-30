package com.questnpc;

import com.questnpc.block.ModBlocks;
import com.questnpc.capability.PlayerQuestAttachment;
import com.questnpc.commands.NpcVisCommand;
import com.questnpc.entity.ModEntityTypes;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.events.NPCInteractionHandler;
import com.questnpc.events.QuestEventHandler;
import com.questnpc.item.ModCreativeTabs;
import com.questnpc.item.ModItems;
import com.questnpc.network.ModNetwork;
import com.questnpc.network.NPCMenuSessionManager;
import com.questnpc.network.PatrolPaintSessionManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.server.level.ServerPlayer;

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

    /** Счётчик тиков для периодической очистки сессий. */
    private int sessionCleanupCounter = 0;

    @Override
    public void onInitialize() {
        QuestNPCLogger.info("Инициализация мода QuestNPC v{}", MOD_VERSION);

        // Порядок значим: на Fabric объект создаётся в момент выполнения строки
        // статического инициализатора, а классы ссылаются друг на друга.
        ModBlocks.register();
        ModEntityTypes.register();
        ModItems.register();
        ModCreativeTabs.register();

        // Атрибуты сущности. Билдер отдаётся как есть — перегрузка принимает именно его,
        // поэтому .build() из форджевой версии здесь не нужен.
        FabricDefaultAttributeRegistry.register(ModEntityTypes.QUEST_NPC, QuestNPCEntity.createAttributes());
        QuestNPCLogger.info("Атрибуты QuestNPCEntity зарегистрированы (MAX_HEALTH=20, MOVEMENT_SPEED=0.35)");

        PlayerQuestAttachment.register();

        ModNetwork.registerServerReceivers();
        ModNetwork.registerHandshake();

        QuestEventHandler.register();
        NPCInteractionHandler.register();

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                NpcVisCommand.register(dispatcher));

        registerSessionCleanup();

        QuestNPCLogger.info("Инициализация QuestNPC завершена");
    }

    /** Серверные сессии NPC-меню: закрытие при выходе игрока и периодическая чистка. */
    private void registerSessionCleanup() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            if (player == null) return;
            NPCMenuSessionManager.getInstance().closeSession(
                    player.getUUID(), player.getName().getString());
            PatrolPaintSessionManager.getInstance().closeSession(player.getUUID());
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            sessionCleanupCounter++;
            if (sessionCleanupCounter >= NPCMenuSessionManager.CLEANUP_INTERVAL_TICKS) {
                sessionCleanupCounter = 0;
                NPCMenuSessionManager.getInstance().cleanupExpiredSessions();
                PatrolPaintSessionManager.getInstance().cleanupExpiredSessions();
            }
        });
    }
}
