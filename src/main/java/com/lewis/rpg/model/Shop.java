package com.lewis.rpg.model;

import com.lewis.rpg.model.entity.Player;

public final class Shop {
    public static final int[] SWORD_COSTS = {15, 30, 60};
    public static final int[] BOW_COSTS = {20, 40, 80};

    public static final int SWORD_BONUS_PER_LEVEL = 5;
    public static final int BOW_BONUS_PER_LEVEL = 3;

    private Shop() {
    }

    public static String buySword(Player player) {
        int price = nextCost(SWORD_COSTS, player.getSwordLevel());
        if (price == -1) {
            return "Your sword can't be made any sharper.";
        }
        if (!player.spendGold(price)) {
            return notEnoughGold(player, price);
        }
        player.upgradeSword();
        return "Sword upgraded to level " + player.getSwordLevel() + "!";
    }

    public static String buyBow(Player player) {
        int price = nextCost(BOW_COSTS, player.getBowLevel());
        if (price == -1) {
            return "Your bow can't be made any stronger.";
        }
        if (!player.spendGold(price)) {
            return notEnoughGold(player, price);
        }
        player.upgradeBow();
        return "Bow upgraded to level " + player.getBowLevel() + "!";
    }

    private static String notEnoughGold(Player player, int price) {
        return "You need " + price + " gold for that (you have " + player.getGold() + ").";
    }

    public static int nextCost(int[] costs, int level) {
        if (level >= costs.length) {
            return -1;
        }
        return costs[level];
    }

    public static int maxSwordLevel() {
        return SWORD_COSTS.length;
    }

    public static int maxBowLevel() {
        return BOW_COSTS.length;
    }
}
