package com.questnpc.client;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.client.debug.NPCDebugRenderer;
import com.questnpc.client.debug.PatrolBrushRenderer;
import com.questnpc.client.gui.ItemCatalogScreen;
import com.questnpc.client.gui.QuestBookOverlay;
import com.questnpc.client.model.CustomModelManager;
import com.questnpc.client.network.QuestNPCClientNetwork;
import com.questnpc.client.renderer.QuestNPCRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;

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

        QuestNPCClientNetwork.register();
        QuestNPCRenderer.registerRenderer();

        HudRenderCallback.EVENT.register(QuestBookOverlay.HUD_QUEST_BOOK);
        QuestNPCLogger.debug("HUD quest_book зарегистрирован");

        // Кейбинды можно регистрировать только здесь — позже GameOptions уже создан.
        ModKeyBindings.register();

        NPCDebugRenderer debugRenderer = new NPCDebugRenderer();
        PatrolBrushRenderer brushRenderer = new PatrolBrushRenderer();
        WorldRenderEvents.AFTER_ENTITIES.register(debugRenderer::onRenderLevel);
        WorldRenderEvents.AFTER_ENTITIES.register(brushRenderer::onRenderLevel);
        QuestNPCLogger.info("NPCDebugRenderer и PatrolBrushRenderer зарегистрированы");

        registerReloadListener();

        CustomModelManager.getInstance().ensureDirectoryExists();

        QuestNPCLogger.info("Клиентская инициализация QuestNPC завершена");
    }

    /**
     * v2.5.5 (BUG-009): инвалидация статического кэша каталога предметов на F3+T.
     * Заодно пересканируется папка кастомных моделей — иначе список моделей отставал
     * от только что перезагруженного ресурс-пака.
     *
     * <p>Лямбдой уже нельзя: Fabric принимает только {@code IdentifiableResourceReloadListener},
     * у которого два абстрактных метода.</p>
     */
    private static void registerReloadListener() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
                new SimpleSynchronousResourceReloadListener() {
                    @Override
                    public ResourceLocation getFabricId() {
                        return new ResourceLocation(QuestNPC.MOD_ID, "catalog_cache");
                    }

                    @Override
                    public void onResourceManagerReload(ResourceManager resourceManager) {
                        ItemCatalogScreen.invalidateCache();
                        CustomModelManager.getInstance().scanModels();
                    }
                });
    }
}
