package com.questnpc.network;

import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.quest.ConditionType;
import com.questnpc.entity.quest.ObjectiveType;
import com.questnpc.entity.quest.QuestCondition;
import com.questnpc.entity.quest.QuestDefinition;
import com.questnpc.entity.quest.QuestObjective;
import com.questnpc.entity.quest.QuestReward;
import com.questnpc.entity.quest.RewardType;
import com.questnpc.entity.schedule.ScheduleEntry;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Замер полезной нагрузки самых крупных C2S-пакетов против ванильного лимита
 * {@code ServerboundCustomPayloadPacket.MAX_PAYLOAD_SIZE} = 32 767 байт (поле приватное,
 * значение продублировано константой).
 *
 * <p>Лимит ванильный, а не лоадерный: он ровно такой же был и на Forge. При превышении
 * декодер бросает {@code IllegalArgumentException} и соединение обрывается.</p>
 *
 * <p><b>Результат замера:</b> NPC, забитый квестами до всех согласованных лимитов
 * (20 × 10 объектов × 5 наград × 10 условий), даёт ~51 КБ и в лимит <b>не влезает</b>.
 * Это не регрессия порта — ограничение существовало и на Forge. Реалистичная
 * конфигурация укладывается с большим запасом; практический потолок печатается тестом.</p>
 */
class PacketSizeTest {

    private static final int MAX_PAYLOAD = 32767;

    @BeforeAll
    static void bootstrapMinecraft() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    // -------------------------------------------------------------------------
    // UpdateNPCQuestsPacket
    // -------------------------------------------------------------------------

    @Test
    void maxedOutQuestsOverflowC2SLimit() {
        List<QuestDefinition> quests = buildQuests(QuestNPCEntity.MAX_QUESTS,
                QuestDefinition.MAX_OBJECTIVES, QuestDefinition.MAX_REWARDS,
                QuestDefinition.MAX_PREREQUISITES);
        int size = measure(new UpdateNPCQuestsPacket(1, true, quests));
        int perQuest = size / quests.size();

        System.out.printf(
                "UpdateNPCQuestsPacket (максимум: %d квестов x %d целей x %d наград x %d условий): %d байт из %d, ~%d байт на квест, безопасный потолок ~%d квестов%n",
                quests.size(), QuestDefinition.MAX_OBJECTIVES, QuestDefinition.MAX_REWARDS,
                QuestDefinition.MAX_PREREQUISITES, size, MAX_PAYLOAD, perQuest, MAX_PAYLOAD / perQuest);

        // Фиксируем известное ограничение, унаследованное от Forge-версии.
        assertTrue(size > MAX_PAYLOAD,
                "Замер устарел: пакет неожиданно уложился в лимит — обнови вывод в журнале порта");
    }

    @Test
    void realisticQuestsFitC2SLimit() {
        List<QuestDefinition> quests = buildQuests(QuestNPCEntity.MAX_QUESTS, 3, 2, 1);
        int size = measure(new UpdateNPCQuestsPacket(1, true, quests));
        System.out.printf("UpdateNPCQuestsPacket (реалистично: 20 квестов x 3 цели x 2 награды x 1 условие): %d байт из %d%n",
                size, MAX_PAYLOAD);
        assertTrue(size < MAX_PAYLOAD, "Реалистичный набор квестов не влезает: " + size);
    }

    // -------------------------------------------------------------------------
    // UpdateTradeOffersPacket
    // -------------------------------------------------------------------------

    @Test
    void maxedOutTradeOffersFitC2SLimit() {
        List<QuestNPCEntity.TradeSet> sets = new ArrayList<>();
        List<String> locked = new ArrayList<>();
        for (int s = 0; s < QuestNPCEntity.MAX_TRADE_SETS; s++) {
            ListTag offers = new ListTag();
            for (int o = 0; o < QuestNPCEntity.MAX_OFFERS_PER_SET; o++) {
                CompoundTag offer = new CompoundTag();
                offer.put("input1", new ItemStack(Items.DIAMOND, 64).save(new CompoundTag()));
                offer.put("input2", new ItemStack(Items.EMERALD, 64).save(new CompoundTag()));
                offer.put("output", new ItemStack(Items.NETHERITE_INGOT, 64).save(new CompoundTag()));
                offer.putInt("maxUses", 999);
                offer.putBoolean("refilable", true);
                offer.putInt("uses", 0);
                offers.add(offer);
            }
            String name = "TradeSet" + s;
            sets.add(new QuestNPCEntity.TradeSet(name, offers));
            locked.add(name);
        }

        int size = measure(new UpdateTradeOffersPacket(1, sets, locked));
        System.out.printf("UpdateTradeOffersPacket (максимум: %d наборов x %d сделок): %d байт из %d%n",
                sets.size(), QuestNPCEntity.MAX_OFFERS_PER_SET, size, MAX_PAYLOAD);
        assertTrue(size < MAX_PAYLOAD, "UpdateTradeOffersPacket не влезает в C2S-лимит: " + size);
    }

    // -------------------------------------------------------------------------
    // UpdateSchedulePacket
    // -------------------------------------------------------------------------

    @Test
    void maxedOutScheduleFitsC2SLimit() {
        List<CompoundTag> entries = new ArrayList<>();
        for (int i = 0; i < QuestNPCEntity.MAX_SCHEDULE_ENTRIES; i++) {
            ScheduleEntry entry = new ScheduleEntry();
            entry.name = "Слот " + i;
            entry.type = ScheduleEntry.Type.ACTIVITY;
            entry.movement = ScheduleEntry.Movement.PATROL;
            entry.position = new BlockPos(i * 10, 64, i * 10);
            entry.tradeSet = "TradeSet0";
            entry.interactTradeSet = "TradeSet0";
            entry.animation = "animation.quest_npc.idle";
            for (int b = 0; b < ScheduleEntry.MAX_PATROL_ZONE_BLOCKS; b++) {
                entry.patrolZone.add(new BlockPos(b, 64, i));
            }
            entries.add(entry.save());
        }

        int size = measure(new UpdateSchedulePacket(1, true, entries));
        System.out.printf("UpdateSchedulePacket (максимум: %d слотов x %d блоков зоны): %d байт из %d%n",
                entries.size(), ScheduleEntry.MAX_PATROL_ZONE_BLOCKS, size, MAX_PAYLOAD);
        assertTrue(size < MAX_PAYLOAD, "UpdateSchedulePacket не влезает в C2S-лимит: " + size);
    }

    // -------------------------------------------------------------------------

    private static List<QuestDefinition> buildQuests(int count, int objectives, int rewards, int prerequisites) {
        List<QuestDefinition> quests = new ArrayList<>();
        ObjectiveType[] objectiveTypes = ObjectiveType.values();
        RewardType[] rewardTypes = RewardType.values();

        for (int q = 0; q < count; q++) {
            QuestDefinition quest = new QuestDefinition();
            quest.setTitle("X".repeat(QuestDefinition.MAX_TITLE_LENGTH));
            quest.setDescription("Y".repeat(QuestDefinition.MAX_DESCRIPTION_LENGTH));
            quest.setEnabled(true);

            for (int o = 0; o < objectives; o++) {
                QuestObjective objective =
                        QuestObjective.createEmpty(objectiveTypes[o % objectiveTypes.length]);
                if (objective != null) quest.addObjective(objective);
            }
            for (int r = 0; r < rewards; r++) {
                QuestReward reward = QuestReward.createEmpty(rewardTypes[r % rewardTypes.length]);
                if (reward != null) quest.addReward(reward);
            }
            for (int p = 0; p < prerequisites; p++) {
                QuestCondition condition =
                        QuestCondition.createEmpty(ConditionType.DISTANCE_TO_STRUCTURE);
                if (condition != null) quest.addPrerequisite(condition);
            }
            quests.add(quest);
        }
        return quests;
    }

    private static int measure(FabricPacket packet) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            packet.write(buf);
            return buf.readableBytes();
        } finally {
            buf.release();
        }
    }
}
