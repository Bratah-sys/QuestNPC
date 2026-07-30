package com.questnpc.item;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.block.ModBlocks;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ModCreativeTabs {

    public static final ResourceKey<CreativeModeTab> QUESTNPC_TAB_KEY = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB, new ResourceLocation(QuestNPC.MOD_ID, "questnpc_tab"));

    /**
     * Билдер — {@link FabricItemGroup#builder()}, а не {@code CreativeModeTab.builder()}:
     * безаргументная перегрузка ванильного билдера в 1.20.1 — патч Forge, в ванили есть
     * только {@code builder(Row, int)}. Fabric-билдер наследует ванильный и сам назначает
     * позицию в сетке при {@code build()}.
     */
    public static final CreativeModeTab QUESTNPC_TAB = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            QUESTNPC_TAB_KEY,
            FabricItemGroup.builder()
                    .icon(() -> new ItemStack(Items.WHEAT))
                    .title(Component.translatable("creativetab.questnpc"))
                    .displayItems((parameters, output) -> {
                        QuestNPCLogger.info("Добавление предметов в креатив-вкладку 'questnpc_tab'");
                        output.accept(ModBlocks.FARMNPC_BLOCK);
                        output.accept(ModItems.QUEST_NPC_SPAWN_EGG);
                        output.accept(ModItems.QUEST_BOOK);
                        QuestNPCLogger.info("Добавлено в вкладку: farmnpc_block, quest_npc_spawn_egg, quest_book");
                    })
                    .build());

    /** Пинок для загрузки класса — см. {@link ModBlocks#register()}. */
    public static void register() {
    }
}
