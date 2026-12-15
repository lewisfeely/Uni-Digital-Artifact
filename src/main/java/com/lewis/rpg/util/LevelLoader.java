package com.lewis.rpg.util;

import com.lewis.rpg.model.GameState;
import com.lewis.rpg.model.entity.Enemy;
import com.lewis.rpg.model.entity.Player;
import com.lewis.rpg.model.hazard.DartTrap;
import com.lewis.rpg.model.hazard.RatNest;
import com.lewis.rpg.model.world.Direction;
import com.lewis.rpg.model.world.GameMap;
import com.lewis.rpg.model.world.Level;
import com.lewis.rpg.model.world.Tile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class LevelLoader {
    /** Seconds between dart shots. */
    private static final double DEFAULT_FIRE_INTERVAL = 2.0;

    private LevelLoader() {
    }

    public static GameState loadGame(String[] resourcePaths) {
        if (resourcePaths.length == 0) {
            throw new IllegalArgumentException("No level files given");
        }
        // make an array with one space per file, then fill it in a loop
        Level[] levels = new Level[resourcePaths.length];
        for (int i = 0; i < resourcePaths.length; i++) {
            levels[i] = parseLevel(readLines(resourcePaths[i]));
        }
        // the player starts on level 1's start square (its first checkpoint)
        Level first = levels[0];
        Player player = new Player("Hero", first.getCheckpointRow(), first.getCheckpointCol());
        return new GameState(levels, player);
    }

    /** Reads a level file from src/main/resources into a list of lines (blank lines skipped). */
    private static List<String> readLines(String resourcePath) {
        // open the file; getResourceAsStream gives null if it doesn't exist
        InputStream in = LevelLoader.class.getResourceAsStream(resourcePath);
        if (in == null) {
            throw new IllegalArgumentException("Level not found: " + resourcePath);
        }
        // try-with-resources: the reader is closed automatically, even if something goes wrong
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {

            List<String> lines = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isBlank()) {
                    lines.add(line);
                }
            }
            return lines;
        } catch (IOException e) {
            throw new IllegalStateException("Could not read level " + resourcePath, e);
        }
    }

    public static GameState parse(List<String> lines) {
        Level level = parseLevel(lines);
        if (!level.hasPlayerStart()) {
            throw new IllegalArgumentException("Level has no player start 'P'");
        }
        return new GameState(new Level[] {level},
                new Player("Hero", level.getCheckpointRow(), level.getCheckpointCol()));
    }

    public static Level parseLevel(List<String> lines) {
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("Level file is empty");
        }

        // set up: the array's size comes from the file (rows = lines, columns = line length)
        int rows = lines.size();
        int cols = lines.get(0).length();
        int[][] tiles = new int[rows][cols];
        int startRow = -1;   // -1 means "no P found yet"
        int startCol = -1;
        int stairsRow = -1;  // -1 means "no stairs found yet"
        int stairsCol = -1;
        List<DartTrap> traps = new ArrayList<>();
        List<RatNest> nests = new ArrayList<>();
        List<Enemy> enemies = new ArrayList<>();

        // nested loop: go down the lines, then across each character of a line
        for (int row = 0; row < rows; row++) {
            String text = lines.get(row);
            if (text.length() != cols) {
                // every line must be the same length, or the array would have gaps
                throw new IllegalArgumentException("Line " + (row + 1) + " has length "
                        + text.length() + " but expected " + cols);
            }
            for (int col = 0; col < cols; col++) {
                char symbol = text.charAt(col);
                // turn the symbol into a tile number (and create traps, enemies and the start point)
                switch (symbol) {
                    case '#' -> tiles[row][col] = Tile.WALL;
                    case '.' -> tiles[row][col] = Tile.FLOOR;
                    case 'C' -> tiles[row][col] = Tile.CHEST;
                    case 'D' -> tiles[row][col] = Tile.DOOR;
                    case 'K' -> tiles[row][col] = Tile.KEY;
                    case 'R' -> tiles[row][col] = Tile.CHECKPOINT;
                    case 'T' -> tiles[row][col] = Tile.WALL_TORCH;
                    case 'B' -> {
                        tiles[row][col] = Tile.FLOOR;
                        enemies.add(Enemy.knight(row, col));   // B for boss
                    }
                    case 'O' -> {
                        tiles[row][col] = Tile.FLOOR;
                        enemies.add(Enemy.orc(row, col));
                    }
                    case '-' -> {

                        tiles[row][col] = Tile.STAIRS_DOWN;
                        stairsRow = row;
                        stairsCol = col;
                    }
                    case '$' -> tiles[row][col] = Tile.MERCHANT;   // the shopkeeper
                    case 'N' -> {
                        // a rat nest: a solid tile, plus a RatNest object for its timer
                        tiles[row][col] = Tile.RAT_NEST;
                        nests.add(new RatNest(row, col));
                    }
                    case '+' -> {
                        // stairs on to the next level - only used as the start if there's no '-'
                        tiles[row][col] = Tile.STAIRS_UP;
                        if (stairsRow == -1) {
                            stairsRow = row;
                            stairsCol = col;
                        }
                    }
                    case 'r' -> {
                        tiles[row][col] = Tile.FLOOR;      // enemies move, so they live in a list, not the array
                        enemies.add(Enemy.rat(row, col));
                    }
                    case '>', '<', '^', 'v' -> {
                        // the shooter is part of the wall, and also gets a DartTrap object for its timer
                        tiles[row][col] = Tile.DART_TRAP;
                        traps.add(new DartTrap(row, col, trapDirection(symbol),
                                DEFAULT_FIRE_INTERVAL, DEFAULT_FIRE_INTERVAL));
                    }
                    case 'P' -> {
                        // the player stands on floor; remember where they start
                        tiles[row][col] = Tile.FLOOR;
                        startRow = row;
                        startCol = col;
                    }
                    // anything else is a typo in the level file: stop with a message saying exactly where
                    default -> throw new IllegalArgumentException(
                            "Unknown symbol '" + symbol + "' at line " + (row + 1) + ", column " + (col + 1));
                }
            }
        }

        // every level needs a start point: the P, or failing that the stairs
        boolean hasPlayerStart = startRow != -1;
        if (!hasPlayerStart) {
            if (stairsRow == -1) {
                throw new IllegalArgumentException("Level has no player start 'P' and no stairs");
            }
            startRow = stairsRow;
            startCol = stairsCol;
        }
        // wrap the floor's own things up into a Level
        Level level = new Level(new GameMap(tiles), traps, enemies, startRow, startCol, hasPlayerStart);
        level.getNests().addAll(nests);
        return level;
    }

    /** The arrow symbol points the way the trap fires. */
    private static Direction trapDirection(char symbol) {
        return switch (symbol) {
            case '>' -> Direction.RIGHT;
            case '<' -> Direction.LEFT;
            case '^' -> Direction.UP;
            default -> Direction.DOWN;   // 'v'
        };
    }
}
