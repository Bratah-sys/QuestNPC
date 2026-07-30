package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.capability.PlayerQuestAttachment;
import com.questnpc.capability.PlayerQuestProgress;
import com.questnpc.client.ClientJournalCache;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * S→C: сервер шлёт игроку полный snapshot его {@link com.questnpc.capability.PlayerQuestProgress}.
 * Используется после каждой мутации (accept/turn-in/abandon, progress update).
 *
 * <p>Stage 5 (v2.9.4): минимальная реализация — client-side просто десериализует
 * в свою local capability.
 *
 * <p>Stage 8 (v2.9.8): расширен списком {@link QuestJournalEntry} — необходим для
 * {@link com.questnpc.client.gui.PlayerQuestJournalScreen}, т.к. на клиенте нет
 * доступа к NPC во всех мирах, поэтому descriptions формируются server-side и
 * шлются вместе с прогрессом. Entries кэшируются в
 * {@link com.questnpc.client.ClientJournalCache}.
 *
 * <p>Пакет ID 24.
 */
public class SyncPlayerQuestProgressPacket implements FabricPacket {

    public static final PacketType<SyncPlayerQuestProgressPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "sync_player_quest_progress"),
            SyncPlayerQuestProgressPacket::new);

    private final CompoundTag progressNbt;
    private final List<QuestJournalEntry> journalEntries;

    /** Stage 5 backward-compat constructor (без journal entries). */
    public SyncPlayerQuestProgressPacket(CompoundTag progressNbt) {
        this(progressNbt, new ArrayList<>());
    }

    /** Stage 8 (v2.9.8): основной конструктор с journal entries. */
    public SyncPlayerQuestProgressPacket(CompoundTag progressNbt, List<QuestJournalEntry> journalEntries) {
        this.progressNbt = progressNbt;
        this.journalEntries = journalEntries != null ? journalEntries : new ArrayList<>();
    }

    public SyncPlayerQuestProgressPacket(FriendlyByteBuf buf) {
        CompoundTag nbt = buf.readNbt();
        int n = buf.readVarInt();
        List<QuestJournalEntry> entries = new ArrayList<>(n);
        for (int i = 0; i < n; i++) entries.add(QuestJournalEntry.decode(buf));
        this.progressNbt = nbt != null ? nbt : new CompoundTag();
        this.journalEntries = entries;
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeNbt(this.progressNbt);
        buf.writeVarInt(this.journalEntries.size());
        for (QuestJournalEntry e : this.journalEntries) QuestJournalEntry.encode(e, buf);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    /** Приём на клиенте. Загрузчик вырезает этот класс на выделенном сервере. */
    @Environment(EnvType.CLIENT)
    public static final class ClientHandler {

        private ClientHandler() {}

        public static void handle(SyncPlayerQuestProgressPacket packet, LocalPlayer player, PacketSender responseSender) {
            PlayerQuestProgress prog = PlayerQuestAttachment.get(player);
            prog.deserializeNBT(packet.progressNbt);
            // Stage 8 (v2.9.8): кэшируем journal entries для PlayerQuestJournalScreen.
            ClientJournalCache.get().update(packet.journalEntries);
        }
    }
}
