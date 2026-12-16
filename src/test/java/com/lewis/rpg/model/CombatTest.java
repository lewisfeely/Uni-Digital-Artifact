package com.lewis.rpg.model;

import com.lewis.rpg.model.combat.Combat;
import com.lewis.rpg.model.combat.Hitbox;
import com.lewis.rpg.model.combat.MeleeSwing;
import com.lewis.rpg.model.entity.Enemy;
import com.lewis.rpg.model.entity.Player;
import com.lewis.rpg.model.world.Direction;
import com.lewis.rpg.util.LevelLoader;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class CombatTest {

    private void runFor(GameState state, double seconds) {
        double step = 0.02;
        for (double t = 0; t < seconds - 1e-9; t += step) {
            state.update(step);
        }
    }

    private GameState level(String... lines) {
        GameState state = LevelLoader.parse(List.of(lines));
        state.setRandom(new Random(42));
        return state;
    }

    private Enemy onlyEnemy(GameState state) {
        assertEquals(1, state.getEnemies().size());
        return state.getEnemies().get(0);
    }

    @Test
    void overlappingHitboxesIntersect() {
        Hitbox a = new Hitbox(0, 0, 1, 1);
        assertTrue(a.intersects(new Hitbox(0.5, 0.5, 1, 1)));
        assertFalse(a.intersects(new Hitbox(1.5, 0, 1, 1)));
        assertFalse(a.intersects(new Hitbox(0, 1.5, 1, 1)));
    }

    @Test
    void damageRollStaysInRange() {
        Random random = new Random(1);
        for (int i = 0; i < 100; i++) {
            int damage = Combat.rollDamage(3, 5, random);
            assertTrue(damage >= 3 && damage <= 5);
        }
    }

    @Test
    void swingHitsRatInFront() {
        GameState state = level("######", "#Pr..#", "######");
        Enemy rat = onlyEnemy(state);
        state.setAim(4.5, 1.5);
        assertTrue(state.swing());
        state.update(0.02);
        int damage = rat.getMaxHp() - rat.getHp();
        assertTrue(damage >= 3 && damage <= 5, "damage was " + damage);
    }

    @Test
    void swingBehindMisses() {
        GameState state = level("######", "#.Pr.#", "######");
        Enemy rat = onlyEnemy(state);
        state.setAim(0.5, 1.5);
        state.swing();
        runFor(state, 0.2);
        assertEquals(rat.getMaxHp(), rat.getHp());
    }

    @Test
    void oneSwingOnlyHitsOnce() {
        GameState state = level("######", "#Pr..#", "######");
        Enemy rat = onlyEnemy(state);
        state.setAim(4.5, 1.5);
        state.swing();
        runFor(state, MeleeSwing.DURATION + 0.05);
        int damage = rat.getMaxHp() - rat.getHp();
        assertTrue(damage >= 3 && damage <= 5, "damage was " + damage);
    }

    @Test
    void swingHasCooldown() {
        GameState state = level("#####", "#P..#", "#####");
        assertTrue(state.swing());
        assertFalse(state.swing());
        runFor(state, GameState.SWING_COOLDOWN + 0.02);
        assertTrue(state.swing());
    }

    @Test
    void killingRatRemovesItAndGivesGold() {
        GameState state = level("######", "#Pr..#", "######");
        Enemy rat = onlyEnemy(state);
        rat.takeDamage(rat.getMaxHp() - 1);
        state.setAim(4.5, 1.5);
        state.swing();
        state.update(0.02);
        assertTrue(state.getEnemies().isEmpty());
        assertEquals(rat.getGoldDrop(), state.getPlayer().getGold());
    }

    @Test
    void arrowHitsRatAtRange() {
        GameState state = level("##########", "#P......r#", "##########");
        Enemy rat = onlyEnemy(state);
        state.setAim(8.5, 1.5);
        assertTrue(state.shootArrow());
        runFor(state, 0.8);
        int damage = rat.getMaxHp() - rat.getHp();
        assertTrue(damage >= 2 && damage <= 3, "damage was " + damage);
        assertTrue(state.getArrows().isEmpty());
    }

    @Test
    void arrowStopsAtWall() {
        GameState state = level("######", "#P...#", "######");
        state.setAim(4.5, 1.5);
        state.shootArrow();
        runFor(state, 1.0);
        assertTrue(state.getArrows().isEmpty());
    }

    @Test
    void bowHasCooldown() {
        GameState state = level("######", "#P...#", "######");
        assertTrue(state.shootArrow());
        assertFalse(state.shootArrow());
        assertEquals(1, state.getArrows().size());
    }

    @Test
    void playerCannotWalkIntoRat() {
        GameState state = level("#####", "#Pr.#", "#####");
        assertFalse(state.movePlayer(Direction.RIGHT));
        assertEquals(1, state.getPlayer().getCol());
    }

    @Test
    void ratChasesPlayerInSight() {
        GameState state = level("##########", "#P....r..#", "##########");
        Enemy rat = onlyEnemy(state);
        runFor(state, 1.0);
        assertTrue(rat.getCol() < 6, "rat stayed at column " + rat.getCol());
    }

    @Test
    void ratStaysIdleWhenFarAway() {
        GameState state = level("######################", "#P..................r#", "######################");
        Enemy rat = onlyEnemy(state);
        runFor(state, 1.0);
        assertEquals(20, rat.getCol());
        assertEquals(Enemy.State.IDLE, rat.getState());
    }

    @Test
    void ratWindsUpThenBites() {
        GameState state = level("#####", "#Pr.#", "#####");
        Player player = state.getPlayer();
        runFor(state, 0.2);
        assertEquals(player.getMaxHp(), player.getHp());
        runFor(state, 0.5);
        int damage = player.getMaxHp() - player.getHp();
        assertTrue(damage >= 1 && damage <= 3, "damage was " + damage);
    }

    @Test
    void steppingAwayDuringWindupDodgesTheBite() {
        GameState state = level("#######", "#.Pr..#", "#######");
        Player player = state.getPlayer();
        runFor(state, 0.1);
        state.movePlayer(Direction.LEFT);
        runFor(state, 0.4);
        assertEquals(player.getMaxHp(), player.getHp());
    }

    @Test
    void twoRatsCanBothBiteAtOnce() {
        GameState state = level("#####", "#rPr#", "#####");
        Player player = state.getPlayer();
        runFor(state, 0.7);
        int damage = player.getMaxHp() - player.getHp();
        assertTrue(damage >= 2 && damage <= 6, "damage was " + damage);
    }

    @Test
    void capitalOInALevelMakesAnOrc() {
        GameState state = level("#####", "#P.O#", "#####");
        Enemy orc = onlyEnemy(state);
        assertEquals(Enemy.Type.ORC, orc.getType());
        assertEquals(50, orc.getMaxHp());
    }

    @Test
    void ratsAreStillRats() {
        GameState state = level("#####", "#P.r#", "#####");
        assertEquals(Enemy.Type.RAT, onlyEnemy(state).getType());
    }

    @Test
    void orcWarnsForLongerThanARat() {
        GameState state = level("#####", "#PO.#", "#####");
        Player player = state.getPlayer();
        runFor(state, 0.5);
        assertEquals(player.getMaxHp(), player.getHp());
        assertEquals(Enemy.State.WINDUP, onlyEnemy(state).getState());
    }

    @Test
    void orcSmashesHardAndSaysSo() {
        GameState state = level("#####", "#PO.#", "#####");
        Player player = state.getPlayer();
        runFor(state, 0.8);
        int damage = player.getMaxHp() - player.getHp();
        assertTrue(damage >= 10 && damage <= 15, "damage was " + damage);
        assertTrue(state.getMessage().startsWith("The Orc smashes you"), state.getMessage());
    }

    @Test
    void capitalBInALevelMakesTheKnight() {
        GameState state = level("######", "#P..B#", "######");
        Enemy knight = onlyEnemy(state);
        assertEquals(Enemy.Type.KNIGHT, knight.getType());
        assertEquals(120, knight.getMaxHp());
    }

    @Test
    void knightsHurtboxCoversHisWholeBody() {
        Enemy knight = Enemy.knight(5, 5);
        Hitbox body = knight.getHurtbox();
        assertTrue(body.intersects(new Hitbox(5.5, 4.5, 0.05, 0.05)));
        assertFalse(Enemy.rat(5, 5).getHurtbox().intersects(new Hitbox(5.5, 4.5, 0.05, 0.05)));
    }

    @Test
    void knightSlashesHardAndSaysSo() {
        GameState state = level("#####", "#PB.#", "#####");
        Player player = state.getPlayer();
        runFor(state, 0.5);
        assertEquals(player.getMaxHp(), player.getHp());
        runFor(state, 0.3);
        int damage = player.getMaxHp() - player.getHp();
        assertTrue(damage >= 12 && damage <= 18, "damage was " + damage);
        assertTrue(state.getMessage().startsWith("The Knight slashes you"), state.getMessage());
    }

    @Test
    void knightCanBeHitAtAnyTime() {
        GameState state = level("#######", "#P..B.#", "#######");
        Enemy knight = onlyEnemy(state);
        state.setAim(4.5, 1.5);
        state.shootArrow();
        runFor(state, 0.3);
        assertTrue(knight.getHp() < knight.getMaxHp());
    }

    @Test
    void knightMarchesWithoutStopping() {
        GameState state = level("#############", "#P.........B#", "#############");
        Enemy knight = onlyEnemy(state);
        runFor(state, 0.6);
        int framesStill = 0;
        for (int i = 0; i < 90; i++) {
            state.update(1.0 / 60);
            if (knight.getState() == Enemy.State.CHASE && !knight.isMoving()) {
                framesStill++;
            }
        }
        assertTrue(framesStill <= 3, "stood still for " + framesStill + " frames");
    }

    @Test
    void knightKeepsHisOverallSpeed() {
        GameState state = level("#############", "#P.........B#", "#############");
        Enemy knight = onlyEnemy(state);
        int startCol = knight.getCol();
        runFor(state, 0.45 * 4 + 0.05);
        assertEquals(4, startCol - knight.getCol(), 1);
    }

    @Test
    void ratsAndOrcsAlsoMoveWithoutStopping() {
        for (String enemy : new String[] {"r", "O"}) {
            GameState state = level("#############", "#P........." + enemy + "#", "#############");
            Enemy e = onlyEnemy(state);
            runFor(state, 0.5);
            int framesStill = 0;
            for (int i = 0; i < 60; i++) {
                state.update(1.0 / 60);
                if (e.getState() == Enemy.State.CHASE && !e.isMoving()) {
                    framesStill++;
                }
            }
            assertTrue(framesStill <= 3, enemy + " stood still for " + framesStill + " frames");
        }
    }
}
