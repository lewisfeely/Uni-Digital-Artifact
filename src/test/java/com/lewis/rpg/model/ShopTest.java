package com.lewis.rpg.model;

import com.lewis.rpg.model.entity.Enemy;
import com.lewis.rpg.model.entity.Player;
import com.lewis.rpg.model.world.Direction;
import com.lewis.rpg.util.LevelLoader;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ShopTest {

    private GameState shopLevel() {
        GameState state = LevelLoader.parse(List.of(
                "#######",
                "#$P...#",
                "#######"));
        state.setRandom(new Random(42));
        return state;
    }

    @Test
    void walkingIntoTheMerchantOpensTheShop() {
        GameState state = shopLevel();
        assertFalse(state.movePlayer(Direction.LEFT));
        assertTrue(state.isShopOpen());
        assertEquals(2, state.getPlayer().getCol());
    }

    @Test
    void buyingWithEnoughGoldUpgradesAndCharges() {
        Player player = new Player("Hero", 1, 1);
        player.addGold(20);
        Shop.buySword(player);
        assertEquals(1, player.getSwordLevel());
        assertEquals(5, player.getGold());
    }

    @Test
    void buyingWithoutEnoughGoldChangesNothing() {
        Player player = new Player("Hero", 1, 1);
        player.addGold(10);
        String message = Shop.buyBow(player);
        assertEquals(0, player.getBowLevel());
        assertEquals(10, player.getGold());
        assertTrue(message.startsWith("You need 20 gold"), message);
    }

    @Test
    void pricesGoUpEachLevelAndStopAtMax() {
        Player player = new Player("Hero", 1, 1);
        player.addGold(1000);
        for (int i = 0; i < 5; i++) {
            Shop.buySword(player);
        }
        assertEquals(Shop.maxSwordLevel(), player.getSwordLevel());
        assertEquals(1000 - 15 - 30 - 60, player.getGold());
        assertEquals(-1, Shop.nextCost(Shop.SWORD_COSTS, player.getSwordLevel()));
    }

    @Test
    void shopKeysOnlyWorkWhileTheShopIsOpen() {
        GameState state = shopLevel();
        state.getPlayer().addGold(100);
        state.buySwordUpgrade();
        assertEquals(0, state.getPlayer().getSwordLevel());
        state.movePlayer(Direction.LEFT);
        state.buySwordUpgrade();
        assertEquals(1, state.getPlayer().getSwordLevel());
        state.closeShop();
        assertFalse(state.isShopOpen());
    }

    @Test
    void theGameIsPausedWhileShopping() {
        GameState state = LevelLoader.parse(List.of(
                "#########",
                "#$P....r#",
                "#########"));
        state.movePlayer(Direction.LEFT);
        Enemy rat = state.getEnemies().get(0);
        int startCol = rat.getCol();
        for (int i = 0; i < 100; i++) {
            state.update(0.02);
        }
        assertEquals(startCol, rat.getCol());
    }

    @Test
    void upgradedSwordHitsHarder() {
        GameState state = LevelLoader.parse(List.of("#####", "#Pr.#", "#####"));
        state.setRandom(new Random(1));
        Player player = state.getPlayer();
        player.addGold(1000);
        for (int i = 0; i < 3; i++) {
            Shop.buySword(player);
        }
        Enemy rat = state.getEnemies().get(0);
        state.setAim(2.5, 1.5);
        state.swing();
        state.update(0.02);
        assertFalse(rat.isAlive());
    }

    @Test
    void shootingStartsTheBowAnimationFacingTheShot() {
        GameState state = shopLevel();
        state.setAim(0.5, 1.5);
        state.shootArrow();
        assertEquals(GameState.BOW_ANIMATION_TIME, state.getBowAnimationTime(), 1e-9);
        assertTrue(state.isBowAimLeft());
        for (int i = 0; i < 30; i++) {
            state.update(0.02);
        }
        assertEquals(0, state.getBowAnimationTime(), 1e-9);
    }
}
