package com.lewis.rpg.model;

import com.lewis.rpg.model.hazard.Dart;
import com.lewis.rpg.model.hazard.DartTrap;
import com.lewis.rpg.model.world.Direction;
import com.lewis.rpg.util.LevelLoader;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DartTrapTest {

    private void runFor(GameState state, double seconds) {
        double step = 0.05;
        for (double t = 0; t < seconds - 1e-9; t += step) {
            state.update(step);
        }
    }

    @Test
    void trapFiresOnlyAfterItsInterval() {
        DartTrap trap = new DartTrap(0, 0, Direction.RIGHT, 2.0, 2.0);
        assertFalse(trap.update(1.9));
        assertTrue(trap.update(0.2));
        assertFalse(trap.update(0.1));
    }

    @Test
    void trapWarnsJustBeforeFiring() {
        DartTrap trap = new DartTrap(0, 0, Direction.RIGHT, 2.0, 2.0);
        trap.update(1.0);
        assertFalse(trap.isWarning());
        trap.update(0.7);
        assertTrue(trap.isWarning());
    }

    @Test
    void dartMovesEightSquaresPerSecond() {
        Dart dart = new Dart(0, 2, Direction.RIGHT);
        dart.update(0.5);
        assertEquals(6.5, dart.getX(), 1e-9);
        assertEquals(6, dart.getCol());
    }

    @Test
    void dartHitsPlayerInItsPath() {
        GameState state = LevelLoader.parse(List.of(
                "#########",
                "#>.....P#",
                "#########"));
        runFor(state, 3.0);
        int maxHp = state.getPlayer().getMaxHp();
        int expectedHp = GameState.DART_DAMAGE >= maxHp ? maxHp : maxHp - GameState.DART_DAMAGE;
        assertEquals(expectedHp, state.getPlayer().getHp());
        assertTrue(state.getMessage().contains("dart") || state.getMessage().contains("collapse"));
        assertTrue(state.getDarts().isEmpty());
    }

    @Test
    void standingInAnAlcoveIsSafe() {
        GameState state = LevelLoader.parse(List.of(
                "#########",
                "#>.....P#",
                "#######.#"));
        state.movePlayer(Direction.DOWN);
        runFor(state, 3.0);
        assertEquals(30, state.getPlayer().getHp());
        assertTrue(state.getDarts().isEmpty());
    }

    @Test
    void lockedDoorStopsDarts() {
        GameState state = LevelLoader.parse(List.of(
                "#########",
                "#>..D..P#",
                "#########"));
        runFor(state, 3.0);
        assertEquals(30, state.getPlayer().getHp());
    }

    @Test
    void collapsingSendsPlayerBackToCheckpointWithFullHealth() {
        GameState state = LevelLoader.parse(List.of(
                "#########",
                "#>....RP#",
                "#########"));
        state.movePlayer(Direction.LEFT);
        state.movePlayer(Direction.RIGHT);
        state.getPlayer().takeDamage(28);
        for (double t = 0; t < 6.0 && state.getPlayer().getCol() != 6; t += 0.02) {
            state.update(0.02);
        }
        assertEquals(6, state.getPlayer().getCol());
        assertEquals(30, state.getPlayer().getHp());
    }
}
