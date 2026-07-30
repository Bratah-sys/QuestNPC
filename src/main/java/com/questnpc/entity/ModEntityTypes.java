package com.questnpc.entity;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * Реестр типов сущностей мода QuestNPC.
 */
public class ModEntityTypes {

    /**
     * Тип сущности Квестового NPC.
     * Хитбокс: 0.6 x 1.95 (как у жителя).
     * Категория: CREATURE, не спавнится естественным образом.
     */
    public static final EntityType<QuestNPCEntity> QUEST_NPC = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            new ResourceLocation(QuestNPC.MOD_ID, "quest_npc"),
            EntityType.Builder.<QuestNPCEntity>of(QuestNPCEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("quest_npc"));

    /** Пинок для загрузки класса — см. {@link com.questnpc.block.ModBlocks#register()}. */
    public static void register() {
        QuestNPCLogger.info("Зарегистрирован EntityType 'quest_npc' в моде '{}'", QuestNPC.MOD_ID);
    }
}
