package com.questnpc.events;

import com.questnpc.capability.PlayerQuestAttachment;
import com.questnpc.capability.PlayerQuestProgress;
import com.questnpc.capability.QuestKey;
import com.questnpc.capability.QuestRegistry;
import com.questnpc.entity.quest.QuestDefinition;
import com.questnpc.entity.quest.QuestObjective;
import com.questnpc.entity.quest.objective.BreakBlockObjective;
import com.questnpc.entity.quest.objective.KillObjective;
import com.questnpc.entity.quest.objective.ReachBiomeObjective;
import com.questnpc.entity.quest.objective.ReachStructureObjective;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.Set;

/**
 * Главный серверный обработчик квестовой системы.
 *
 * <p>Подписан на:
 * <ul>
 *   <li>{@link ServerPlayConnectionEvents#JOIN} — cleanupOrphaned + checkOnLogin + initial sync</li>
 *   <li>{@link ServerLivingEntityEvents#AFTER_DEATH} — триггер KillObjective</li>
 *   <li>{@link PlayerBlockBreakEvents#AFTER} — триггер BreakBlockObjective</li>
 *   <li>{@link ServerTickEvents#END_SERVER_TICK} — polling location-objectives каждые 20 тиков</li>
 * </ul>
 *
 * <p>Attach и клонирование прогресса при смерти обработчиков больше не требуют:
 * {@link PlayerQuestAttachment} делает и то, и другое сам (см. {@code copyOnDeath()}).
 *
 * <p>Дедупликация уведомлений: chat шлётся ТОЛЬКО когда objective завершается (newVal >= max),
 * не на каждый kill/break. После завершения объекта проверяется готовность всего квеста — ещё
 * один chat «Готов к сдаче».
 */
public final class QuestEventHandler {

    private QuestEventHandler() {}

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onLogin(handler.getPlayer(), server));
        ServerLivingEntityEvents.AFTER_DEATH.register(QuestEventHandler::onKill);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> onBlockBreak(player, state));
        ServerTickEvents.END_SERVER_TICK.register(QuestEventHandler::onServerTick);
    }

    // -------------------------------------------------------------------------
    // Login: cleanup orphaned + checkOnLogin objectives + initial sync
    // -------------------------------------------------------------------------

    private static void onLogin(ServerPlayer sp, MinecraftServer server) {
        if (sp == null || server == null) return;

        PlayerQuestProgress prog = PlayerQuestAttachment.get(sp);

        // Silent cleanup orphaned (decision §2 от 2026-05-25)
        Set<QuestKey> valid = QuestRegistry.collectAllValidKeys(server);
        prog.cleanupOrphaned(valid);

        // Check location objectives с checkOnLogin=true
        for (QuestKey key : new HashSet<>(prog.getActiveKeys())) {
            QuestDefinition q = QuestRegistry.lookup(key, server);
            if (q == null) continue;
            for (QuestObjective obj : q.getObjectives()) {
                if (!obj.checkOnLogin()) continue;
                long current = prog.getProgress(key, obj.getId());
                if (current >= obj.getMaxProgress()) continue;
                checkAndUpdateLocationObjective(sp, prog, key, q, obj);
            }
        }

        QuestChatHelper.syncProgressToClient(sp);
    }

    // -------------------------------------------------------------------------
    // Kill triggers
    // -------------------------------------------------------------------------

    private static void onKill(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer sp)) return;
        if (victim instanceof Player) return; // PvP не считаем
        MinecraftServer server = sp.getServer();
        if (server == null) return;

        PlayerQuestProgress prog = PlayerQuestAttachment.get(sp);
        boolean anyChanged = false;
        for (QuestKey key : new HashSet<>(prog.getActiveKeys())) {
            QuestDefinition q = QuestRegistry.lookup(key, server);
            if (q == null) continue;

            for (QuestObjective obj : q.getObjectives()) {
                if (!(obj instanceof KillObjective ko)) continue;
                if (!ko.matches(victim)) continue;

                long current = prog.getProgress(key, obj.getId());
                if (current >= obj.getMaxProgress()) continue;

                long newVal = prog.addProgress(key, obj.getId(), 1L, obj.getMaxProgress());
                anyChanged = true;

                if (newVal >= obj.getMaxProgress()) {
                    QuestChatHelper.sendObjectiveComplete(sp, q, obj);
                    if (q.isObjectivesComplete(prog, key)) {
                        QuestChatHelper.sendQuestReady(sp, q);
                    }
                }
            }
        }
        if (anyChanged) QuestChatHelper.syncProgressToClient(sp);
    }

    // -------------------------------------------------------------------------
    // Break-block triggers
    // -------------------------------------------------------------------------

    /**
     * Проверки {@code isCanceled()} больше нет: по контракту
     * {@link PlayerBlockBreakEvents#AFTER} для отменённого разрушения не вызывается.
     */
    private static void onBlockBreak(Player player, BlockState state) {
        if (!(player instanceof ServerPlayer sp)) return;
        MinecraftServer server = sp.getServer();
        if (server == null) return;

        PlayerQuestProgress prog = PlayerQuestAttachment.get(sp);
        boolean anyChanged = false;
        for (QuestKey key : new HashSet<>(prog.getActiveKeys())) {
            QuestDefinition q = QuestRegistry.lookup(key, server);
            if (q == null) continue;

            for (QuestObjective obj : q.getObjectives()) {
                if (!(obj instanceof BreakBlockObjective bo)) continue;
                if (!bo.matches(state)) continue;

                long current = prog.getProgress(key, obj.getId());
                if (current >= obj.getMaxProgress()) continue;

                long newVal = prog.addProgress(key, obj.getId(), 1L, obj.getMaxProgress());
                anyChanged = true;

                if (newVal >= obj.getMaxProgress()) {
                    QuestChatHelper.sendObjectiveComplete(sp, q, obj);
                    if (q.isObjectivesComplete(prog, key)) {
                        QuestChatHelper.sendQuestReady(sp, q);
                    }
                }
            }
        }
        if (anyChanged) QuestChatHelper.syncProgressToClient(sp);
    }

    // -------------------------------------------------------------------------
    // Location polling
    // -------------------------------------------------------------------------

    /**
     * Per-player тика в Fabric API нет — опрашиваем список игроков на общем
     * {@code END_SERVER_TICK}. Проверка {@code tickCount % 20} сохранена как есть:
     * {@code tickCount} у игроков разный, поэтому нагрузка по-прежнему размазана по тикам.
     */
    private static void onServerTick(MinecraftServer server) {
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.tickCount % 20 != 0) continue;

            PlayerQuestProgress prog = PlayerQuestAttachment.get(sp);
            boolean anyChanged = false;
            for (QuestKey key : new HashSet<>(prog.getActiveKeys())) {
                QuestDefinition q = QuestRegistry.lookup(key, server);
                if (q == null) continue;

                for (QuestObjective obj : q.getObjectives()) {
                    if (obj.autoCheckIntervalTicks() == 0) continue;

                    long current = prog.getProgress(key, obj.getId());
                    if (current >= obj.getMaxProgress()) continue;

                    if (checkAndUpdateLocationObjective(sp, prog, key, q, obj)) {
                        anyChanged = true;
                    }
                }
            }
            if (anyChanged) QuestChatHelper.syncProgressToClient(sp);
        }
    }

    /**
     * Проверяет location-objective (Biome/Structure). Если игрок в локации — мгновенно
     * заполняет прогресс до max и шлёт chat-уведомления. Возвращает true если прогресс
     * изменился.
     */
    private static boolean checkAndUpdateLocationObjective(ServerPlayer sp, PlayerQuestProgress prog,
                                                           QuestKey key, QuestDefinition q,
                                                           QuestObjective obj) {
        boolean inLocation;
        if (obj instanceof ReachBiomeObjective rb) {
            inLocation = rb.isInBiome(sp);
        } else if (obj instanceof ReachStructureObjective rs) {
            inLocation = rs.isInStructure(sp);
        } else {
            return false;
        }
        if (!inLocation) return false;

        prog.addProgress(key, obj.getId(), obj.getMaxProgress(), obj.getMaxProgress());
        QuestChatHelper.sendObjectiveComplete(sp, q, obj);
        if (q.isObjectivesComplete(prog, key)) {
            QuestChatHelper.sendQuestReady(sp, q);
        }
        return true;
    }
}
