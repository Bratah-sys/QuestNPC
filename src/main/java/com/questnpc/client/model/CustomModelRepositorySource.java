package com.questnpc.client.model;

import com.questnpc.QuestNPCLogger;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.RepositorySource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Источник виртуального ресурс-пака с кастомными моделями из папки конфига.
 *
 * <p>На Forge это была лямбда внутри {@code AddPackFindersEvent}; публичного API для
 * добавления своего {@link RepositorySource} в 1.20.1 у Fabric нет, поэтому источник
 * подвешивается к уже вставленному в {@code PackRepository} источнику самого Fabric API
 * (см. {@code com.questnpc.mixin.client.ModResourcePackCreatorMixin}).</p>
 *
 * <p>Путь к папке вычисляется здесь напрямую через {@link FabricLoader#getConfigDir()},
 * а не читается из статики инициализатора мода: миксин срабатывает при создании
 * {@code PackRepository} в конструкторе {@code Minecraft}, и полагаться на то, что наш
 * клиентский энтрипоинт уже отработал, нельзя. {@code getConfigDir()} доступен с момента
 * старта загрузчика.</p>
 *
 * <p>{@code loadPacks} вызывается заново на каждой перезагрузке ресурсов (F3+T), поэтому
 * добавленный в папку файл подхватывается без перезапуска игры: создаётся свежий
 * {@link Pack}, а {@link CustomModelPackResources} состояния не держит и читает ФС
 * на каждый вызов.</p>
 */
@Environment(EnvType.CLIENT)
public final class CustomModelRepositorySource implements RepositorySource {

    public static final CustomModelRepositorySource INSTANCE = new CustomModelRepositorySource();

    private CustomModelRepositorySource() {}

    @Override
    public void loadPacks(Consumer<Pack> consumer) {
        Path dir = CustomModelManager.getInstance().getModelsDirectory();
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            QuestNPCLogger.warn("Не удалось создать папку кастомных моделей " + dir, e);
            return;
        }

        Pack pack = Pack.readMetaAndCreate(
                "questnpc_custom_models",
                Component.literal("QuestNPC Custom Models"),
                true, // required — всегда активен, пользователь его не отключит
                id -> new CustomModelPackResources(dir),
                PackType.CLIENT_RESOURCES,
                Pack.Position.TOP,
                PackSource.BUILT_IN
        );
        if (pack != null) {
            consumer.accept(pack);
            QuestNPCLogger.debug("Зарегистрирован ресурс-пак для кастомных моделей");
        }
    }
}
