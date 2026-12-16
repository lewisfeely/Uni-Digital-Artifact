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
    private static final double DEFAULT_FIRE_INTERVAL = 2.0;

    private LevelLoader() {
    }

    public static GameState loadGame(String[] resourcePaths) {
        if (resourcePaths.length == 0) {
            throw new IllegalArgumentException("No level files given");
        }
        Level[] levels = new Level[resourcePaths.length];
        for (int i = 0; i < resourcePaths.length; i++) {
            levels[i] = parseLevel(readLines(resourcePaths[i]));
        }
        Level first = levels[0];
        Player player = new Player("Hero", first.getCheckpointRow(), first.getCheckpointCol());
        return new GameState(levels, player);
    }

    private static List<String> readLines(String resourcePath) {
        InputStream in = LevelLoader.class.getResourceAsStream(resourcePath);
        if (in == null) {
            throw new IllegalArgumentException("Level not found: " + resourcePath);
        }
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

        int rows = lines.size();
        int cols = lines.get(0).length();
        int[][] tiles = new int[rows][cols];
        int startRow = -1;
        int startCol = -1;
        int stairsRow = -1;
        int stairsCol = -1;
        List<DartTrap> traps = new ArrayList<>();
        List<RatNest> nests = new ArrayList<>();
        List<Enemy> enemies = new ArrayList<>();

        for (int row = 0; row < rows; row++) {
            String text = lines.get(row);
            if (text.length() != cols) {
                throw new IllegalArgumentException("Line " + (row + 1) + " has length "
                        + text.length() + " but expected " + cols);
            }
            for (int col = 0; col < cols; col++) {
                char symbol = text.charAt(col);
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
                        enemies.add(Enemy.knight(row, col));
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
                    case '$' -> tiles[row][col] = Tile.MERCHANT;
                    case 'N' -> {
                        tiles[row][col] = Tile.RAT_NEST;
                        nests.add(new RatNest(row, col));
                    }
                    case '+' -> {
                        tiles[row][col] = Tile.STAIRS_UP;
                        if (stairsRow == -1) {
                            stairsRow = row;
                            stairsCol = col;
                        }
                    }
                    case 'r' -> {
                        tiles[row][col] = Tile.FLOOR;
                        enemies.add(Enemy.rat(row, col));
                    }
                    case '>', '<', '^', 'v' -> {
                        tiles[row][col] = Tile.DART_TRAP;
                        traps.add(new DartTrap(row, col, trapDirection(symbol),
                                DEFAULT_FIRE_INTERVAL, DEFAULT_FIRE_INTERVAL));
                    }
                    case 'P' -> {
                        tiles[row][col] = Tile.FLOOR;
                        startRow = row;
                        startCol = col;
                    }
                    default -> throw new IllegalArgumentException(
                            "Unknown symbol '" + symbol + "' at line " + (row + 1) + ", column " + (col + 1));
                }
            }
        }

        boolean hasPlayerStart = startRow != -1;
        if (!hasPlayerStart) {
            if (stairsRow == -1) {
                throw new IllegalArgumentException("Level has no player start 'P' and no stairs");
            }
            startRow = stairsRow;
            startCol = stairsCol;
        }
        Level level = new Level(new GameMap(tiles), traps, enemies, startRow, startCol, hasPlayerStart);
        level.getNests().addAll(nests);
        return level;
    }

    private static Direction trapDirection(char symbol) {
        return switch (symbol) {
            case '>' -> Direction.RIGHT;
            case '<' -> Direction.LEFT;
            case '^' -> Direction.UP;
            default -> Direction.DOWN;
        };
    }
}
