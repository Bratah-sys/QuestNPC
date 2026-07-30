package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.client.gui.PlayerQuestScreen;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * S→C: открывает {@link com.questnpc.client.gui.PlayerQuestScreen} на клиенте
 * со списком квестов NPC (offerable / active / turnInReady).
 *
 * <p>Stage 5 (v2.9.4), пакет ID 20.
 */
public class OpenPlayerQuestListPacket implements FabricPacket {

    public static final PacketType<OpenPlayerQuestListPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "open_player_quest_list"), OpenPlayerQuestListPacket::new);

    private final int npcEntityId;
    private final String npcDisplayName;
    private final List<QuestSnapshots.QuestSnapshot> offerable;
    private final List<QuestSnapshots.QuestProgressSnapshot> active;
    private final List<QuestSnapshots.QuestSnapshot> turnInReady;

    public OpenPlayerQuestListPacket(int npcEntityId,
                                     String npcDisplayName,
                                     List<QuestSnapshots.QuestSnapshot> offerable,
                                     List<QuestSnapshots.QuestProgressSnapshot> active,
                                     List<QuestSnapshots.QuestSnapshot> turnInReady) {
        this.npcEntityId = npcEntityId;
        this.npcDisplayName = npcDisplayName;
        this.offerable = offerable;
        this.active = active;
        this.turnInReady = turnInReady;
    }

    public OpenPlayerQuestListPacket(FriendlyByteBuf buf) {
        this.npcEntityId = buf.readInt();
        this.npcDisplayName = buf.readUtf();
        int oc = buf.readVarInt();
        List<QuestSnapshots.QuestSnapshot> offerable = new ArrayList<>(oc);
        for (int i = 0; i < oc; i++) offerable.add(QuestSnapshots.QuestSnapshot.decode(buf));
        this.offerable = offerable;
        int ac = buf.readVarInt();
        List<QuestSnapshots.QuestProgressSnapshot> active = new ArrayList<>(ac);
        for (int i = 0; i < ac; i++) active.add(QuestSnapshots.QuestProgressSnapshot.decode(buf));
        this.active = active;
        int tc = buf.readVarInt();
        List<QuestSnapshots.QuestSnapshot> turnInReady = new ArrayList<>(tc);
        for (int i = 0; i < tc; i++) turnInReady.add(QuestSnapshots.QuestSnapshot.decode(buf));
        this.turnInReady = turnInReady;
    }

    public int getNpcEntityId() { return npcEntityId; }
    public String getNpcDisplayName() { return npcDisplayName; }
    public List<QuestSnapshots.QuestSnapshot> getOfferable() { return offerable; }
    public List<QuestSnapshots.QuestProgressSnapshot> getActive() { return active; }
    public List<QuestSnapshots.QuestSnapshot> getTurnInReady() { return turnInReady; }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeInt(this.npcEntityId);
        buf.writeUtf(this.npcDisplayName);
        buf.writeVarInt(this.offerable.size());
        for (QuestSnapshots.QuestSnapshot q : this.offerable) QuestSnapshots.QuestSnapshot.encode(q, buf);
        buf.writeVarInt(this.active.size());
        for (QuestSnapshots.QuestProgressSnapshot q : this.active) QuestSnapshots.QuestProgressSnapshot.encode(q, buf);
        buf.writeVarInt(this.turnInReady.size());
        for (QuestSnapshots.QuestSnapshot q : this.turnInReady) QuestSnapshots.QuestSnapshot.encode(q, buf);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    /** Приём на клиенте. Загрузчик вырезает этот класс на выделенном сервере. */
    @Environment(EnvType.CLIENT)
    public static final class ClientHandler {

        private ClientHandler() {}

        public static void handle(OpenPlayerQuestListPacket packet, LocalPlayer player, PacketSender responseSender) {
            Minecraft.getInstance().setScreen(new PlayerQuestScreen(packet));
        }
    }
}
