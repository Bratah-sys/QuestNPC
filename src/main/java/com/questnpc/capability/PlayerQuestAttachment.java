package com.questnpc.capability;

import com.mojang.serialization.Codec;
import com.questnpc.QuestNPC;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Крепление {@link PlayerQuestProgress} к игроку через Fabric Data Attachment API —
 * замена связки Forge Capability (регистрация типа, токен, {@code LazyOptional},
 * {@code ICapabilitySerializable}, {@code AttachCapabilitiesEvent}, {@code PlayerEvent.Clone}).
 *
 * <p>{@code copyOnDeath()} закрывает без нашего кода: смерть и респавн, возврат из Края,
 * телепорт между мирами. Отдельного обработчика клонирования игрока больше нет.</p>
 *
 * <p>Attachments на клиент не синхронизируются — нас это не касается, прогресс уезжает
 * на клиент вручную пакетом {@code SyncPlayerQuestProgressPacket}.</p>
 */
public final class PlayerQuestAttachment {

    /**
     * Обёртка над существующей ручной NBT-сериализацией: тела
     * {@code serializeNBT}/{@code deserializeNBT} не менялись.
     */
    private static final Codec<PlayerQuestProgress> CODEC = CompoundTag.CODEC.xmap(
            tag -> {
                PlayerQuestProgress p = new PlayerQuestProgress();
                p.deserializeNBT(tag);
                return p;
            },
            PlayerQuestProgress::serializeNBT);

    public static final AttachmentType<PlayerQuestProgress> QUEST_PROGRESS =
            AttachmentRegistry.<PlayerQuestProgress>builder()
                    .persistent(CODEC)
                    .copyOnDeath()
                    .initializer(PlayerQuestProgress::new)
                    .buildAndRegister(new ResourceLocation(QuestNPC.MOD_ID, "quest_progress"));

    private PlayerQuestAttachment() {
    }

    /** Прогресс квестов игрока; при первом обращении создаётся пустой. */
    public static PlayerQuestProgress get(Player player) {
        return player.getAttachedOrCreate(QUEST_PROGRESS);
    }

    /** Пинок для загрузки класса из {@code onInitialize()}. */
    public static void register() {
    }
}
