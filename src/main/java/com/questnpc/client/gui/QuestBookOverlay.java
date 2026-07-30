package com.questnpc.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

@Environment(EnvType.CLIENT)
public class QuestBookOverlay {
    private static final ResourceLocation ICON_NORMAL = new ResourceLocation("questnpc", "textures/item/quest_book.png");
    private static final ResourceLocation ICON_NOTIFICATION = new ResourceLocation("questnpc", "textures/item/quest_book_yes.png");

    /** Кэш «надет ли квестбук в Trinkets» — обновляется в {@link com.questnpc.client.ModKeyBindings} раз в 20 тиков. */
    public static volatile boolean hasBookEquippedCached = false;

    /** Флаг «есть новый квест» — переключается биндингом J, в будущем будет дёргаться из сетевого ивента. */
    private static volatile boolean hasNewQuest = false;

    public static boolean hasNewQuest() { return hasNewQuest; }
    public static void setHasNewQuest(boolean value) { hasNewQuest = value; }

    /**
     * Вызывается в конце {@code Gui.render}, после всего ванильного HUD — семантика
     * совпадает с форджевым {@code registerAboveAll}. Размеры берутся из самого
     * {@code GuiGraphics}: у колбэка Fabric только два аргумента.
     */
    public static final HudRenderCallback HUD_QUEST_BOOK = (guiGraphics, partialTick) -> {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        if (!hasBookEquippedCached) return;

        int width = guiGraphics.guiWidth();
        int height = guiGraphics.guiHeight();

        int x = (width / 2) + 98;
        int y = height - 21;
        ResourceLocation currentIcon = hasNewQuest() ? ICON_NOTIFICATION : ICON_NORMAL;

        RenderSystem.enableBlend();
        guiGraphics.blit(currentIcon, x, y, 0, 0, 16, 16, 16, 16);
        RenderSystem.disableBlend();
    };
}
