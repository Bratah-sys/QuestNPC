package com.questnpc.events;

import com.questnpc.QuestNPCLogger;
import com.questnpc.entity.QuestNPCEntity;
import com.questnpc.entity.schedule.ScheduleEntry;
import com.questnpc.item.PatrolBrushItem;
import com.questnpc.network.NPCMenuSessionManager;
import com.questnpc.network.OpenNPCMenuPacket;
import com.questnpc.network.ScheduleSyncPacket;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Обработчик взаимодействий игрока с NPC: открытие меню (палка) и назначение точки патруля (спец-палка).
 *
 * <p>Три вещи, которых на Forge не требовалось и которые здесь сделаны явно:
 * <ul>
 *   <li>проверка {@code isSpectator()} — javadoc interaction-колбэков предупреждает,
 *       что они вызываются <b>до</b> ванильной проверки на наблюдателя;</li>
 *   <li>edge-триггер для ЛКМ (см. {@code ClientHooks#finishPatrolPaint});</li>
 *   <li>отложка {@link ScheduleSyncPacket} на конец тика — {@code START_TRACKING}
 *       эмитится <b>до</b> отправки spawn-пакета, и клиент бы не нашёл сущность по id.</li>
 * </ul>
 */
public final class NPCInteractionHandler {

    /** Отложенные синки расписания. Ключи — UUID, а не entity id: int-id переиспользуются. */
    private static final Queue<PendingScheduleSync> PENDING_SYNCS = new ConcurrentLinkedQueue<>();

    private record PendingScheduleSync(UUID playerUuid, UUID npcUuid, ResourceKey<Level> levelKey) {}

    private NPCInteractionHandler() {}

    public static void register() {
        UseEntityCallback.EVENT.register(NPCInteractionHandler::onEntityInteract);
        UseBlockCallback.EVENT.register(NPCInteractionHandler::onRightClickBlock);
        AttackBlockCallback.EVENT.register(NPCInteractionHandler::onLeftClickBlock);
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, be) -> !isHoldingBrush(player));
        EntityTrackingEvents.START_TRACKING.register(NPCInteractionHandler::onStartTracking);
        ServerTickEvents.END_SERVER_TICK.register(NPCInteractionHandler::drainPendingSyncs);
    }

    // -------------------------------------------------------------------------
    // ПКМ по NPC палкой — админ-меню
    // -------------------------------------------------------------------------

    private static InteractionResult onEntityInteract(Player player, Level level, InteractionHand hand,
                                                      Entity target, @Nullable EntityHitResult hit) {
        if (level.isClientSide()) return InteractionResult.PASS;
        // Один правый клик по сущности порождает ДВА серверных пакета — INTERACT_AT и INTERACT, —
        // и Fabric эмитит колбэк на каждый: с непустым hitResult и с null соответственно.
        // Форджевый PlayerInteractEvent.EntityInteract соответствовал второму, поэтому первый
        // пропускаем. Без этого сессия меню открывалась дважды, а закрытие первого экрана
        // тут же убивало сессию второго, и Apply отклонялся как «нет активной сессии».
        if (hit != null) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player.isSpectator()) return InteractionResult.PASS;
        if (!(target instanceof QuestNPCEntity npc)) return InteractionResult.PASS;

        ItemStack held = player.getMainHandItem();
        // Должна быть обычная палка (не спец-палка смены точки)
        if (!held.is(Items.STICK)) return InteractionResult.PASS;
        CompoundTag questTag = held.getTagElement("QuestNPC");
        if (questTag != null && questTag.getBoolean("PatrolChange")) return InteractionResult.PASS; // спец-палка — игнор

        ServerPlayer sp = (ServerPlayer) player;
        QuestNPCLogger.info("Игрок {} открыл меню NPC {}", sp.getName().getString(), npc.getId());

        // Открываем серверную сессию для валидации C2S-пакетов
        NPCMenuSessionManager.getInstance().openSession(
                sp.getUUID(), npc.getId(), sp.getName().getString());

        // Упаковываем расписание в список NBT-тегов
        List<CompoundTag> scheduleTags = new ArrayList<>();
        for (ScheduleEntry e : npc.getSchedule()) {
            scheduleTags.add(e.save());
        }

        ServerPlayNetworking.send(sp, new OpenNPCMenuPacket(npc.getId(), npc.getPatrolSpeed(),
                npc.getPatrolDelayMin(), npc.getPatrolDelayMax(),
                npc.getModelEntityType(),
                npc.getTradingEnabled(), npc.getTradeSets(),
                new ArrayList<>(npc.getLockedTradeSets()), // v2.9.5
                npc.isScheduleEnabled(), scheduleTags,
                npc.copyEquipmentSnapshot(),
                npc.isQuestsEnabled(), npc.getQuests()));

        return InteractionResult.SUCCESS;
    }

    // -------------------------------------------------------------------------
    // ПКМ по блоку спец-палкой — смена точки патруля
    // -------------------------------------------------------------------------

    private static InteractionResult onRightClickBlock(Player player, Level level, InteractionHand hand,
                                                       net.minecraft.world.phys.BlockHitResult hitResult) {
        if (level.isClientSide()) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player.isSpectator()) return InteractionResult.PASS;

        ItemStack held = player.getMainHandItem();
        if (!held.is(Items.STICK)) return InteractionResult.PASS;
        CompoundTag questTag = held.getTagElement("QuestNPC");
        if (questTag == null || !questTag.getBoolean("PatrolChange")) return InteractionResult.PASS;
        if (!questTag.hasUUID("TargetNPC")) return InteractionResult.PASS;

        ServerPlayer sp = (ServerPlayer) player;
        UUID npcUuid = questTag.getUUID("TargetNPC");
        BlockPos clickedPos = hitResult.getBlockPos();
        Direction face = hitResult.getDirection();

        // Определение центра патруля
        BlockPos center;
        if (face == Direction.UP) {
            center = clickedPos.above();
        } else {
            center = clickedPos;
        }

        QuestNPCLogger.debug("Спец-палка клик по блоку [{},{},{}], грань {} → центр [{},{},{}]",
                clickedPos.getX(), clickedPos.getY(), clickedPos.getZ(), face,
                center.getX(), center.getY(), center.getZ());

        // Поиск NPC по UUID в мире
        ServerLevel serverLevel = (ServerLevel) level;
        Entity entity = serverLevel.getEntity(npcUuid);

        if (!(entity instanceof QuestNPCEntity npc)) {
            sp.sendSystemMessage(Component.translatable("message.questnpc.npc_not_found"));
            QuestNPCLogger.warn("NPC {} не найден в мире — смена точки отменена", npcUuid);
            return InteractionResult.SUCCESS;
        }

        // Привязка
        npc.setBoundBlockPos(center);
        npc.activatePatrol();

        // Клиенты инвалидируют кэш при смене boundBlock через SynchedEntityData

        QuestNPCLogger.info("Игрок {} установил точку патруля NPC {} на [{}, {}, {}] (грань: {})",
                sp.getName().getString(), npc.getId(),
                center.getX(), center.getY(), center.getZ(), face);

        // Спец-палка превращается обратно в чистую обычную палку (замена стека целиком)
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));

        String coords = center.getX() + ", " + center.getY() + ", " + center.getZ();
        sp.sendSystemMessage(Component.translatable("message.questnpc.patrol_set", coords));

        return InteractionResult.SUCCESS;
    }

    // -------------------------------------------------------------------------
    // ЛКМ по блоку с кистью в руках → завершение рисования зоны патруля
    // -------------------------------------------------------------------------

    /**
     * {@code FAIL} гасит ванильный {@code ServerboundPlayerActionPacket} на клиенте и
     * само разрушение на сервере. Пакет отправляет только клиент — на сервере отправлять
     * нечего и некому.
     */
    private static InteractionResult onLeftClickBlock(Player player, Level level, InteractionHand hand,
                                                      BlockPos pos, Direction direction) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player.isSpectator()) return InteractionResult.PASS;
        if (!isHoldingBrush(player)) return InteractionResult.PASS;

        if (level.isClientSide()) {
            com.questnpc.client.ClientHooks.finishPatrolPaint(level.getGameTime());
        }
        return InteractionResult.FAIL;
    }

    /**
     * Страховка от creative instant-break. {@code PlayerBlockBreakEvents.BEFORE} инжектится
     * внутрь {@code ServerPlayerGameMode#destroyBlock} — единственного метода фактического
     * разрушения блока игроком, поэтому и обычный MINING-цикл, и мгновенное разрушение в
     * креативе закрываются одним хуком (на Forge для этого требовались два обработчика).
     */
    private static boolean isHoldingBrush(Player player) {
        return player != null && player.getMainHandItem().getItem() instanceof PatrolBrushItem;
    }

    // -------------------------------------------------------------------------
    // При начале трекинга NPC — шлём клиенту snapshot расписания для /npc_vis
    // -------------------------------------------------------------------------

    /**
     * Пакет откладывается до конца тика: {@code START_TRACKING} эмитится в самом начале
     * {@code ServerEntity#addPairing}, до отправки spawn-бандла, и клиент не смог бы
     * найти сущность по id. {@code server.execute(...)} здесь не помогает — с серверного
     * потока в теле тика он выполняет задачу инлайн.
     */
    private static void onStartTracking(Entity trackedEntity, ServerPlayer player) {
        if (!(trackedEntity instanceof QuestNPCEntity npc)) return;
        PENDING_SYNCS.add(new PendingScheduleSync(
                player.getUUID(), npc.getUUID(), player.level().dimension()));
    }

    private static void drainPendingSyncs(MinecraftServer server) {
        PendingScheduleSync pending;
        while ((pending = PENDING_SYNCS.poll()) != null) {
            ServerPlayer sp = server.getPlayerList().getPlayer(pending.playerUuid());
            if (sp == null) continue;
            ServerLevel level = server.getLevel(pending.levelKey());
            if (level == null) continue;
            Entity entity = level.getEntity(pending.npcUuid());
            if (!(entity instanceof QuestNPCEntity npc)) continue;

            List<CompoundTag> serialized = new ArrayList<>();
            for (ScheduleEntry e : npc.getSchedule()) serialized.add(e.save());
            ServerPlayNetworking.send(sp,
                    new ScheduleSyncPacket(npc.getId(), npc.isScheduleEnabled(), serialized));
        }
    }
}
