package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.client.gui.NPCMenuScreen;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.quest.QuestDefinition;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C-пакет: открывает меню NPC на клиенте.
 * Содержит текущие настройки NPC для отображения в GUI, включая наборы сделок, расписание и квесты.
 *
 * <p>v2.9.1: добавлена секция Quests (questsEnabled + List&lt;QuestDefinition&gt;) в конце payload
 * по аналогии с Equipment-секцией v2.8.0. Сериализация делегирована
 * {@link UpdateNPCQuestsPacket#writeQuests} / {@link UpdateNPCQuestsPacket#readQuests}.
 */
public class OpenNPCMenuPacket implements FabricPacket {

    public static final PacketType<OpenNPCMenuPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "open_npc_menu"), OpenNPCMenuPacket::new);

    private final int entityId;
    private final double speed;
    private final int delayMin;
    private final int delayMax;
    private final String modelType;
    private final boolean tradingEnabled;
    private final List<QuestNPCEntity.TradeSet> tradeSets;
    private final List<String> lockedTradeSetNames; // v2.9.5
    private final boolean scheduleEnabled;
    private final List<CompoundTag> schedule;
    private final ItemStack[] equipment; // v2.8.0: снимок экипировки длиной EQUIPMENT_SLOTS
    private final boolean questsEnabled; // v2.9.1
    private final List<QuestDefinition> quests; // v2.9.1

    public OpenNPCMenuPacket(int entityId, double speed, int delayMin, int delayMax, String modelType,
                             boolean tradingEnabled, List<QuestNPCEntity.TradeSet> tradeSets,
                             List<String> lockedTradeSetNames,
                             boolean scheduleEnabled, List<CompoundTag> schedule,
                             ItemStack[] equipment,
                             boolean questsEnabled, List<QuestDefinition> quests) {
        this.entityId = entityId;
        this.speed = speed;
        this.delayMin = delayMin;
        this.delayMax = delayMax;
        this.modelType = modelType != null ? modelType : "";
        this.tradingEnabled = tradingEnabled;
        this.tradeSets = tradeSets != null ? tradeSets : new ArrayList<>();
        this.lockedTradeSetNames = lockedTradeSetNames != null ? lockedTradeSetNames : new ArrayList<>();
        this.scheduleEnabled = scheduleEnabled;
        this.schedule = schedule != null ? schedule : new ArrayList<>();
        this.equipment = (equipment != null && equipment.length == QuestNPCEntity.EQUIPMENT_SLOTS)
                ? equipment
                : new ItemStack[]{ ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY };
        this.questsEnabled = questsEnabled;
        this.quests = quests != null ? quests : new ArrayList<>();
    }

    public OpenNPCMenuPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readVarInt();
        this.speed = buf.readDouble();
        this.delayMin = buf.readVarInt();
        this.delayMax = buf.readVarInt();
        this.modelType = buf.readUtf(256);
        this.tradingEnabled = buf.readBoolean();
        this.tradeSets = UpdateTradeOffersPacket.readTradeSets(buf);
        this.lockedTradeSetNames = UpdateTradeOffersPacket.readLockedNames(buf);
        this.scheduleEnabled = buf.readBoolean();
        int scheduleSize = Math.min(buf.readVarInt(), QuestNPCEntity.MAX_SCHEDULE_ENTRIES);
        List<CompoundTag> schedule = new ArrayList<>(scheduleSize);
        for (int i = 0; i < scheduleSize; i++) {
            CompoundTag tag = buf.readNbt();
            if (tag != null) schedule.add(tag);
        }
        this.schedule = schedule;
        this.equipment = new ItemStack[QuestNPCEntity.EQUIPMENT_SLOTS];
        for (int i = 0; i < QuestNPCEntity.EQUIPMENT_SLOTS; i++) {
            this.equipment[i] = buf.readItem();
        }
        this.questsEnabled = buf.readBoolean();
        this.quests = UpdateNPCQuestsPacket.readQuests(buf);
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeDouble(this.speed);
        buf.writeVarInt(this.delayMin);
        buf.writeVarInt(this.delayMax);
        buf.writeUtf(this.modelType, 256);
        buf.writeBoolean(this.tradingEnabled);
        UpdateTradeOffersPacket.writeTradeSets(buf, this.tradeSets);
        UpdateTradeOffersPacket.writeLockedNames(buf, this.lockedTradeSetNames);
        buf.writeBoolean(this.scheduleEnabled);
        int scheduleSize = Math.min(this.schedule.size(), QuestNPCEntity.MAX_SCHEDULE_ENTRIES);
        buf.writeVarInt(scheduleSize);
        for (int i = 0; i < scheduleSize; i++) {
            buf.writeNbt(this.schedule.get(i));
        }
        // v2.8.0: экипировка (4 ItemStack)
        for (int i = 0; i < QuestNPCEntity.EQUIPMENT_SLOTS; i++) {
            buf.writeItem(this.equipment[i]);
        }
        // v2.9.1: квесты (questsEnabled + список QuestDefinition)
        buf.writeBoolean(this.questsEnabled);
        UpdateNPCQuestsPacket.writeQuests(buf, this.quests);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    /** Приём на клиенте. Загрузчик вырезает этот класс на выделенном сервере. */
    @Environment(EnvType.CLIENT)
    public static final class ClientHandler {

        private ClientHandler() {}

        public static void handle(OpenNPCMenuPacket packet, LocalPlayer player, PacketSender responseSender) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            Entity entity = mc.level.getEntity(packet.entityId);
            if (entity instanceof QuestNPCEntity npc) {
                mc.setScreen(new NPCMenuScreen(npc, packet.speed, packet.delayMin, packet.delayMax,
                        packet.modelType, packet.tradingEnabled, packet.tradeSets,
                        packet.lockedTradeSetNames,
                        packet.scheduleEnabled, packet.schedule, packet.equipment,
                        packet.questsEnabled, packet.quests));
            }
        }
    }
}
