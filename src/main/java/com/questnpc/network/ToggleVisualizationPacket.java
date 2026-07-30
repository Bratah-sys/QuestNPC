package com.questnpc.network;

import com.questnpc.QuestNPC;
import com.questnpc.client.debug.NPCDebugRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * S2C-пакет: включает/выключает дебаг-визуализацию NPC на клиенте.
 */
public class ToggleVisualizationPacket implements FabricPacket {

    public static final PacketType<ToggleVisualizationPacket> TYPE = PacketType.create(
            new ResourceLocation(QuestNPC.MOD_ID, "toggle_visualization"), ToggleVisualizationPacket::new);

    private final boolean enabled;

    public ToggleVisualizationPacket(boolean enabled) {
        this.enabled = enabled;
    }

    public ToggleVisualizationPacket(FriendlyByteBuf buf) {
        this.enabled = buf.readBoolean();
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(this.enabled);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    /** Приём на клиенте. Загрузчик вырезает этот класс на выделенном сервере. */
    @Environment(EnvType.CLIENT)
    public static final class ClientHandler {

        private ClientHandler() {}

        public static void handle(ToggleVisualizationPacket packet, LocalPlayer player, PacketSender responseSender) {
            NPCDebugRenderer.setEnabled(packet.enabled);
        }
    }
}
