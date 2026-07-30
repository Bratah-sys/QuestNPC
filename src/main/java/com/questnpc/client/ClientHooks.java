package com.questnpc.client;

import com.questnpc.client.gui.NPCInteractionScreen;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.network.FinishPatrolPaintPacket;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/**
 * Точки входа клиентского кода из классов, живущих на обеих сторонах.
 *
 * <p>Класс помечен {@link Environment}, поэтому на выделенном сервере он физически
 * вырезается загрузчиком. Вызывать его можно только из веток, недостижимых на сервере
 * (то есть под {@code level().isClientSide}).</p>
 */
@Environment(EnvType.CLIENT)
public final class ClientHooks {

    /**
     * Момент последнего засчитанного нажатия ЛКМ, в игровых тиках.
     *
     * <p>{@code AttackBlockCallback} на клиенте инжектится в два метода
     * {@code MultiPlayerGameMode}: {@code startDestroyBlock} (раз на нажатие) и
     * {@code continueDestroyBlock} (каждый тик удержания). Без edge-триггера одно
     * нажатие кистью отправило бы десятки {@link FinishPatrolPaintPacket}.</p>
     */
    private static long lastPatrolPaintTick = Long.MIN_VALUE;

    private ClientHooks() {
    }

    /** Открывает хаб взаимодействия с NPC. */
    public static void openNpcInteractionScreen(QuestNPCEntity npc) {
        Minecraft.getInstance().setScreen(new NPCInteractionScreen(npc));
    }

    /**
     * Финализация рисования зоны патруля. Отправляет пакет только на фронте нажатия:
     * подряд идущие тики удержания отсекаются.
     */
    public static void finishPatrolPaint(long gameTime) {
        boolean pressEdge = gameTime - lastPatrolPaintTick > 1L;
        lastPatrolPaintTick = gameTime;
        if (!pressEdge) return;
        ClientPlayNetworking.send(new FinishPatrolPaintPacket());
    }
}
