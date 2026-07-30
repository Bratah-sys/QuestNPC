package com.questnpc.block;

import com.questnpc.QuestNPC;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public class ModBlocks {

    public static final Block FARMNPC_BLOCK = Registry.register(
            BuiltInRegistries.BLOCK,
            new ResourceLocation(QuestNPC.MOD_ID, "farmnpc_block"),
            new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIRT)
                    .strength(2.0f, 6.0f)
                    .sound(SoundType.WOOD)
                    .requiresCorrectToolForDrops()));

    /**
     * Пинок для загрузки класса. На Fabric объект создаётся в момент выполнения строки
     * статического инициализатора, поэтому порядок вызовов из {@code onInitialize()} значим:
     * Blocks → EntityTypes → Items → CreativeTabs.
     */
    public static void register() {
    }
}
