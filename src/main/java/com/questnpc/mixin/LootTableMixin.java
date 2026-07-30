package com.questnpc.mixin;

import com.questnpc.loot.QuestKillDropModifier;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Замена форджевого Global Loot Modifier.
 *
 * <p>GLM у Forge — это не отдельная механика, а хук {@code ForgeHooks.modifyLoot},
 * вставленный патчем внутрь приватного {@code LootTable#getRandomItems(LootContext)}
 * после сборки списка предметов и перед возвратом. Бьём ровно туда же, поэтому
 * поведение сохраняется дословно: тот же {@code LootContext}, тот же фолбэк
 * {@code KILLER_ENTITY → LAST_DAMAGE_PLAYER}, та же защита от бесконечного фарма.</p>
 *
 * <p>Дескриптор обязателен: у {@code getRandomItems} есть перегрузки, в том числе
 * принимающая {@code LootParams} и возвращающая тот же {@code ObjectArrayList}.
 * Возвращаемый список создаётся в методе заново и мутабелен, поэтому достаточно
 * обычного {@code @Inject} с дописыванием в него — подменять значение не нужно.</p>
 */
@Mixin(LootTable.class)
public class LootTableMixin {

    @Inject(
            method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;)"
                    + "Lit/unimi/dsi/fastutil/objects/ObjectArrayList;",
            at = @At("RETURN"))
    private void questnpc$addQuestDrops(LootContext context,
                                        CallbackInfoReturnable<ObjectArrayList<ItemStack>> cir) {
        ObjectArrayList<ItemStack> loot = cir.getReturnValue();
        if (loot == null) return;
        QuestKillDropModifier.applyQuestDrops(loot, context);
    }
}
