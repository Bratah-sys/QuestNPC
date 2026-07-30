package com.questnpc.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.questnpc.QuestNPCLogger;
import com.questnpc.client.debug.NPCDebugRenderer;
import com.questnpc.client.gui.QuestBookOverlay;
import com.questnpc.item.ModItems;
import dev.emi.trinkets.api.TrinketsApi;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Клиентские кейбинды мода QuestNPC.
 *
 * <p>Регистрировать {@link KeyMapping} можно <b>только</b> из {@code onInitializeClient()}:
 * {@code KeyBindingHelper} бросает {@code IllegalStateException}, если {@code Minecraft.options}
 * уже создан. Ленивая регистрация «при первом использовании» не заработает.</p>
 */
@Environment(EnvType.CLIENT)
public class ModKeyBindings {

    public static final KeyMapping RECALCULATE_ZONE = new KeyMapping(
            "key.questnpc.recalculate_zone",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            "key.categories.questnpc"
    );

    public static final KeyMapping OPEN_QUEST_BOOK = new KeyMapping(
            "key.questnpc.open_quest_book",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_J,
            "key.categories.questnpc"
    );

    /** Stage 8 (v2.9.8): открыть Player Quest Journal экран. */
    public static final KeyMapping OPEN_JOURNAL = new KeyMapping(
            "key.questnpc.open_journal",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_L,
            "key.categories.questnpc"
    );

    /** Регистрация кейбиндов и клиентских обработчиков. Вызывается из {@code onInitializeClient()}. */
    public static void register() {
        KeyBindingHelper.registerKeyBinding(RECALCULATE_ZONE);
        KeyBindingHelper.registerKeyBinding(OPEN_QUEST_BOOK);
        KeyBindingHelper.registerKeyBinding(OPEN_JOURNAL);

        ClientTickEvents.END_CLIENT_TICK.register(ModKeyBindings::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                ClientJournalCache.get().clear());

        QuestNPCLogger.info("Кейбинды QuestNPC зарегистрированы");
    }

    private static int trinketsPollCounter = 0;

    private static void onClientTick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            QuestBookOverlay.hasBookEquippedCached = false;
            return;
        }

        // MED-001: опрашиваем Trinkets раз в секунду, не на каждом кадре рендера —
        // isEquipped перебирает все слоты сущности.
        if (++trinketsPollCounter >= 20) {
            trinketsPollCounter = 0;
            QuestBookOverlay.hasBookEquippedCached = TrinketsApi.getTrinketComponent(mc.player)
                    .map(component -> component.isEquipped(ModItems.QUEST_BOOK))
                    .orElse(false);
        }

        while (RECALCULATE_ZONE.consumeClick()) {
            NPCDebugRenderer.clearCache();
            QuestNPCLogger.info("Игрок нажал [{}] — пересчёт зон патрулирования",
                    RECALCULATE_ZONE.getTranslatedKeyMessage().getString());

            // Подтверждение в чат игроку
            mc.player.displayClientMessage(
                    Component.literal("§a[QuestNPC] Зоны патрулирования пересчитаны"),
                    false
            );
        }

        while (OPEN_QUEST_BOOK.consumeClick()) {
            // Переключаем статус "Новый квест" в оверлее
            QuestBookOverlay.setHasNewQuest(!QuestBookOverlay.hasNewQuest());

            QuestNPCLogger.info("Статус уведомления изменен.");

            // Тестовое сообщение
            mc.player.displayClientMessage(
                    Component.literal("§6[QuestNPC] §fСтатус уведомлений изменен!"),
                    true
            );
        }

        // Stage 8 (v2.9.8): открыть Player Quest Journal.
        while (OPEN_JOURNAL.consumeClick()) {
            if (mc.screen == null) {
                // Если кэш пустой — запросим refresh, экран сам покажет «Загрузка...».
                if (!com.questnpc.client.ClientJournalCache.get().isInitialised()) {
                    net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                            new com.questnpc.network.RequestJournalRefreshPacket());
                }
                mc.setScreen(new com.questnpc.client.gui.PlayerQuestJournalScreen());
            }
        }
    }
}
