package com.questnpc.item;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.block.ModBlocks;
import com.questnpc.entity.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;

public class ModItems {

    public static final Item FARMNPC_BLOCK = register("farmnpc_block",
            new BlockItem(ModBlocks.FARMNPC_BLOCK, new Item.Properties()));

    public static final Item QUEST_BOOK = register("quest_book",
            new QuestBookItem(new Item.Properties()));

    /**
     * Яйцо призыва Квестового NPC с кастомной текстурой egg_farm.png.
     * Цвета (0x5C4A1E, 0x4CAF50) используются только как fallback; текстура задана в models/item/.
     */
    public static final Item QUEST_NPC_SPAWN_EGG = register("quest_npc_spawn_egg",
            new SpawnEggItem(ModEntityTypes.QUEST_NPC, 0x5C4A1E, 0x4CAF50, new Item.Properties()));

    /**
     * Кисть патруля (v2.6.0). Выдаётся сервером через {@link com.questnpc.network.RequestPatrolBrushPacket};
     * НЕ добавляется в {@link ModCreativeTabs} — доступна только программно.
     */
    public static final Item PATROL_BRUSH = register("patrol_brush",
            new PatrolBrushItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    private static Item register(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM, new ResourceLocation(QuestNPC.MOD_ID, name), item);
    }

    /**
     * Пинок для загрузки класса — см. {@link ModBlocks#register()}.
     *
     * <p>Здесь же восстанавливается поведение яйца призыва в раздатчике: ванильная
     * регистрация в {@code DispenserBlock} итерирует {@code SpawnEggItem.eggs()} внутри
     * {@code Bootstrap.bootStrap()} — то есть до энтрипоинтов мода, и наше яйцо туда не попадает.</p>
     */
    public static void register() {
        QuestNPCLogger.info("Регистрация предметов мода '{}' завершена", QuestNPC.MOD_ID);

        DispenserBlock.registerBehavior(QUEST_NPC_SPAWN_EGG, new DefaultDispenseItemBehavior() {
            @Override
            protected ItemStack execute(BlockSource source, ItemStack stack) {
                Direction direction = source.getBlockState().getValue(DispenserBlock.FACING);
                EntityType<?> type = ((SpawnEggItem) stack.getItem()).getType(stack.getTag());
                BlockPos spawnPos = source.getPos().relative(direction);
                try {
                    type.spawn(source.getLevel(), stack, (Player) null, spawnPos,
                            MobSpawnType.DISPENSER, direction != Direction.UP, false);
                } catch (Exception e) {
                    QuestNPCLogger.error("Ошибка выдачи NPC из раздатчика на " + spawnPos, e);
                    return ItemStack.EMPTY;
                }
                stack.shrink(1);
                source.getLevel().gameEvent(null, GameEvent.ENTITY_PLACE, source.getPos());
                return stack;
            }
        });
    }
}
