package com.questnpc.mixin;

import com.questnpc.loot.QuestKillDropModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Замена форджевого Global Loot Modifier.
 *
 * <p>GLM у Forge — это не отдельная механика, а хук {@code ForgeHooks.modifyLoot},
 * вставленный патчем внутрь приватного {@code LootTable#getRandomItems(LootContext)}
 * после сборки списка предметов и перед возвратом. Бьём ровно туда же, поэтому
 * поведение сохраняется дословно: тот же {@code LootContext}, тот же фолбэк
 * {@code KILLER_ENTITY → LAST_DAMAGE_PLAYER}, та же защита от бесконечного фарма.</p>
 *
 * <p><b>Точка входа — не та, что напрашивается, проверено байткодом и в игре.</b>
 * Forge патчит списочный {@code getRandomItems(LootContext)}, но у него патч заодно меняет и
 * маршрут. В ванили 1.20.1 {@code LivingEntity#dropFromLootTable} зовёт
 * {@code getRandomItems(LootParams, long, Consumer)}, а тот вызывает
 * <b>{@code getRandomItemsRaw(LootContext, Consumer)} напрямую</b> — мимо обеих перегрузок
 * {@code getRandomItems}. Миксин на списочную версию применялся, но дроп с убитого моба не
 * добавлялся; миксин на {@code getRandomItems(LootContext, Consumer)} вообще ни разу не вызвался.</p>
 *
 * <p>{@code getRandomItemsRaw(LootContext, Consumer)} — единственная общая точка: сюда приходит
 * и лут сущностей, и лут блоков (через списочную перегрузку). Consumer уже обёрнут ванильным
 * stack-splitter'ом, так что крупные стеки разобьются штатно. Дескриптор обязателен —
 * у метода есть перегрузка с {@code LootParams}.</p>
 */
@Mixin(LootTable.class)
public class LootTableMixin {

    @Inject(
            method = "getRandomItemsRaw(Lnet/minecraft/world/level/storage/loot/LootContext;"
                    + "Ljava/util/function/Consumer;)V",
            at = @At("RETURN"))
    private void questnpc$addQuestDrops(LootContext context, Consumer<ItemStack> output,
                                        CallbackInfo ci) {
        QuestKillDropModifier.applyQuestDrops(output, context);
    }
}
