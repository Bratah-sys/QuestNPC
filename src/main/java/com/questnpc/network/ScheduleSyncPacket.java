package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.client.debug.NPCDebugRenderer;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.schedule.ScheduleEntry;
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

import java.util.ArrayList;
import java.util.List;

/**
 * S→C-пакет: синхронизирует расписание NPC на клиент для визуализации через /npc_vis.
 * Отправляется при:
 *  - начале трекинга NPC игроком
 *  - Успешном {@link UpdateSchedulePacket#handle} — после изменения расписания игроком
 *
 * <p>Кэш зон в {@link NPCDebugRenderer} инвалидируется при получении пакета.
 */
public class ScheduleSyncPacket implements FabricPacket {

    public static final PacketType<ScheduleSyncPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "schedule_sync"), ScheduleSyncPacket::new);

    private final int entityId;
    private final boolean enabled;
    private final List<CompoundTag> entries;

    public ScheduleSyncPacket(int entityId, boolean enabled, List<CompoundTag> entries) {
        this.entityId = entityId;
        this.enabled = enabled;
        this.entries = entries != null ? entries : new ArrayList<>();
    }

    public ScheduleSyncPacket(FriendlyByteBuf buf) {
        this.entityId = buf.readVarInt();
        this.enabled = buf.readBoolean();
        int n = Math.min(buf.readVarInt(), QuestNPCEntity.MAX_SCHEDULE_ENTRIES);
        List<CompoundTag> entries = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            CompoundTag tag = buf.readNbt();
            if (tag != null) entries.add(tag);
        }
        this.entries = entries;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeBoolean(this.enabled);
        int n = Math.min(this.entries.size(), QuestNPCEntity.MAX_SCHEDULE_ENTRIES);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeNbt(this.entries.get(i));
        }
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    /** Приём на клиенте. Загрузчик вырезает этот класс на выделенном сервере. */
    @Environment(EnvType.CLIENT)
    public static final class ClientHandler {

        private ClientHandler() {}

        public static void handle(ScheduleSyncPacket packet, LocalPlayer player, PacketSender responseSender) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            Entity entity = mc.level.getEntity(packet.entityId);
            if (!(entity instanceof QuestNPCEntity npc)) return;

            List<ScheduleEntry> parsed = new ArrayList<>(packet.entries.size());
            for (CompoundTag tag : packet.entries) {
                parsed.add(ScheduleEntry.load(tag));
            }
            npc.setClientSchedule(parsed);
            npc.setClientScheduleEnabled(packet.enabled);

            // Инвалидируем кэш зон расписания, чтобы renderer пересобрал их из новых данных
            NPCDebugRenderer.invalidateScheduleZones(packet.entityId);

            QuestNPCLogger.debug("ScheduleSync: NPC {} обновлён: enabled={}, slots={}",
                    packet.entityId, packet.enabled, parsed.size());
        }
    }
}
