package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.QuestNPCLogger;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.schedule.ScheduleEntry;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/**
 * C2S-пакет: обновляет расписание NPC на сервере.
 * Передаёт глобальный флаг включения и до {@link QuestNPCEntity#MAX_SCHEDULE_ENTRIES} записей.
 */
public class UpdateSchedulePacket implements FabricPacket {

    public static final PacketType<UpdateSchedulePacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "update_schedule"), UpdateSchedulePacket::new);

    private final int entityId;
    private final boolean enabled;
    private final List<CompoundTag> entries;

    public UpdateSchedulePacket(int entityId, boolean enabled, List<CompoundTag> entries) {
        this.entityId = entityId;
        this.enabled = enabled;
        this.entries = entries != null ? entries : new ArrayList<>();
    }

    public UpdateSchedulePacket(FriendlyByteBuf buf) {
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

    public static void handle(UpdateSchedulePacket packet, ServerPlayer player, PacketSender responseSender) {
        Entity entity = player.serverLevel().getEntity(packet.entityId);
        if (!(entity instanceof QuestNPCEntity npc)) {
            QuestNPCLogger.warn("UpdateSchedule: NPC {} не найден", packet.entityId);
            return;
        }

        if (!NPCMenuSessionManager.getInstance().isSessionActive(player.getUUID(), packet.entityId)) {
            QuestNPCLogger.warn("UpdateSchedule: нет активной сессии для игрока {} NPC {}",
                    player.getName().getString(), packet.entityId);
            return;
        }

        List<ScheduleEntry> parsed = new ArrayList<>(packet.entries.size());
        for (CompoundTag tag : packet.entries) {
            parsed.add(ScheduleEntry.load(tag));
        }
        npc.setScheduleEnabled(packet.enabled);
        npc.setSchedule(parsed);

        // v2.6.0: рассылаем ScheduleSyncPacket трекинг-игрокам для debug-рендера
        List<CompoundTag> serialized = new ArrayList<>();
        for (ScheduleEntry e : npc.getSchedule()) serialized.add(e.save());
        ScheduleSyncPacket syncPacket = new ScheduleSyncPacket(npc.getId(), npc.isScheduleEnabled(), serialized);
        for (ServerPlayer viewer : PlayerLookup.tracking(npc)) {
            ServerPlayNetworking.send(viewer, syncPacket);
        }

        QuestNPCLogger.info("Игрок {} обновил расписание NPC {}: enabled={}, slots={}",
                player.getName().getString(), packet.entityId, packet.enabled, parsed.size());
    }
}
