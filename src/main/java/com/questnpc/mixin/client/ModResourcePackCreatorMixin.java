package com.questnpc.mixin.client;

import com.questnpc.client.model.CustomModelRepositorySource;
import net.fabricmc.fabric.impl.resource.loader.ModResourcePackCreator;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Подвешивает наш {@link CustomModelRepositorySource} к источнику пакетов Fabric API.
 *
 * <p>Публичного способа добавить свой {@code RepositorySource} в 1.20.1 нет
 * ({@code ResourceManagerHelper.registerBuiltinResourcePack} ищет пак внутри jar'а мода,
 * а нам нужна папка снаружи), поэтому цепляемся к уже вставленному в {@code PackRepository}
 * источнику самого Fabric API. Ровно так делает Open Loader.</p>
 *
 * <p>Миксин клиентский: на выделенном сервере он не применяется, и объявлен в массиве
 * {@code "client"} конфига.</p>
 */
@Mixin(ModResourcePackCreator.class)
public class ModResourcePackCreatorMixin {

    @Shadow
    @Final
    private PackType type;

    @Inject(method = "loadPacks", at = @At("RETURN"))
    private void questnpc$addCustomModelPack(Consumer<Pack> consumer, CallbackInfo ci) {
        if (this.type != PackType.CLIENT_RESOURCES) return;
        CustomModelRepositorySource.INSTANCE.loadPacks(consumer);
    }
}
