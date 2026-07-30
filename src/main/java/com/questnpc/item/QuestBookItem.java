package com.questnpc.item;

import dev.emi.trinkets.api.TrinketItem;

/**
 * Книга квестов — предмет-заглушка, экипируется в Trinkets-слот {@code legs/belt}.
 *
 * <p>Ограничение «только в belt» задаётся декларативно: item-тег
 * {@code data/trinkets/tags/items/legs/belt.json} плюс предикат {@code trinkets:tag},
 * который уже стоит в описании слота у самого Trinkets. Экипировка по ПКМ из руки
 * приходит бесплатно от {@link TrinketItem#use}.</p>
 */
public class QuestBookItem extends TrinketItem {

    public QuestBookItem(Properties properties) {
        super(properties.stacksTo(1));
    }
}
