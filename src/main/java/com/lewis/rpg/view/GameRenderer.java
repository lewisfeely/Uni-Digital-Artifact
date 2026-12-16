package com.lewis.rpg.view;

import com.lewis.rpg.model.GameState;
import com.lewis.rpg.model.Shop;
import com.lewis.rpg.model.combat.Arrow;
import com.lewis.rpg.model.combat.DamagePopup;
import com.lewis.rpg.model.combat.MeleeSwing;
import com.lewis.rpg.model.entity.Enemy;
import com.lewis.rpg.model.entity.Player;
import com.lewis.rpg.model.hazard.Dart;
import com.lewis.rpg.model.hazard.DartTrap;
import com.lewis.rpg.model.hazard.RatNest;
import com.lewis.rpg.model.world.Direction;
import com.lewis.rpg.model.world.GameMap;
import com.lewis.rpg.model.world.Tile;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class GameRenderer {
    public static final int TILE_SIZE = 32;
    public static final int HUD_HEIGHT = 60;

    private static final int WALK_FRAMES = 3;
    private static final double ANIMATION_FPS = 8;
    private static final long FRAME_TIME_NANOS = (long) (1_000_000_000 / ANIMATION_FPS);

    private final Image ratSheet = loadImage("characters/rat.png");
    private final Image arrowImage = loadImage("effects/arrow.png");
    private final Image swingImage = loadImage("effects/swing.png");
    private static final long RAT_STEP_NANOS = 120_000_000L;

    private final Image floorImage = loadImage("tiles/floor.png");
    private final Image doorImage = loadImage("tiles/door.png");
    private final Image doorOpenImage = loadImage("tiles/door_open.png");
    private final Image keyImage = loadImage("items/key.png");
    private final Image playerSheet = loadImage("characters/player.png");
    private final Image merchantImage = loadImage("characters/merchant.png");
    private final Image ratNestSheet = loadImage("traps/rat_nest.png");
    private static final int NEST_GLOW_FRAMES = 4;
    private final Image bowSheet = loadImage("characters/player_bow.png");
    private static final int[] BOW_FRAME_ORDER = {3, 4, 4, 2, 1};
    private final Image dartTrapImage = loadImage("traps/dart_trap.png");
    private final Image dartTrapWarningImage = loadImage("traps/dart_trap_warning.png");
    private final Image dartImage = loadImage("traps/dart.png");
    private final Image orcHammerSwingImage = loadImage("characters/orc_hammer_swing.png");
    private static final int ORC_FRAME_SIZE = 48;
    private final Image orcWalkImage = loadImage("characters/orc_walk.png");
    private final Image knightWalkImage = loadImage("characters/knight_walk.png");
    private final Image knightAttackImage = loadImage("characters/knight_attack.png");
    private static final int KNIGHT_FRAME_SIZE = 64;
    private final Image knightDeathImage = loadImage("characters/knight_death.png");
    private static final int KNIGHT_DEATH_FRAME_WIDTH = 96;
    private static final double[] KNIGHT_DEATH_FRAME_TIMES = {0.2, 0.2, 0.5, 0.12, 0.12, 0.25};
    private static final double KNIGHT_FADE_TIME = 0.6;
    private static final int KNIGHT_OFFSET_X = -6;
    private static final int KNIGHT_OFFSET_Y = -23;

    private final Image wallFaceImage = loadImage("tiles/wall_face.png");
    private final Image wallFaceCrackedImage = loadImage("tiles/wall_face_cracked.png");
    private final Image wallFaceMossyImage = loadImage("tiles/wall_face_mossy.png");
    private final Image wallRockImage = loadImage("tiles/wall_rock.png");
    private final Image torchSheet = loadImage("tiles/torch.png");
    private static final int TORCH_FRAMES = 3;
    private static final long TORCH_FRAME_NANOS = 130_000_000L;
    private static final Color WALL_RIM = Color.rgb(70, 64, 80);
    private static final Color WALL_SHADOW = Color.rgb(0, 0, 0, 0.27);

    private final Image chestSheet = loadImage("items/chest.png");
    private static final int CHEST_FRAMES = 4;
    private static final int CHEST_OPEN_FRAME = 2;
    private static final double CHEST_FPS = 10;
    private static final long CHEST_SPARKLE_NANOS = 250_000_000L;
    private static final int CHEST_OPEN_DISTANCE = 1;
    private final int chestFrameSize = (int) chestSheet.getWidth() / CHEST_FRAMES;
    private final Map<Integer, Double> chestOpenness = new HashMap<>();
    private long lastRenderTime = -1;

    private static final int PLAYER_FRAME_SIZE = 32;
    private final int playerSheetColumns = (int) playerSheet.getWidth() / PLAYER_FRAME_SIZE;
    private final int playerSheetRows = (int) playerSheet.getHeight() / PLAYER_FRAME_SIZE;

    private Image loadImage(String fileName) {
        InputStream stream = getClass().getResourceAsStream("/images/" + fileName);
        if (stream == null) {
            throw new IllegalStateException("Missing image: src/main/resources/images/" + fileName);
        }
        return new Image(stream);
    }

    public void render(GraphicsContext gc, GameState state, long now) {
        GameMap map = state.getMap();
        double width = gc.getCanvas().getWidth();
        double height = gc.getCanvas().getHeight();

        gc.setImageSmoothing(false);
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, width, height);

        double deltaSeconds = lastRenderTime < 0 ? 0 : (now - lastRenderTime) / 1_000_000_000.0;
        lastRenderTime = now;

        drawMap(gc, map, now);
        drawChests(gc, state, deltaSeconds, now);
        drawTraps(gc, state);
        drawNests(gc, state);
        drawEnemies(gc, state, now);
        drawPlayer(gc, state, now);
        drawSwing(gc, state);
        drawDarts(gc, state);
        drawArrows(gc, state);
        drawAim(gc, state);
        drawPopups(gc, state);
        drawHud(gc, state, map.getRows() * TILE_SIZE, width);
        if (state.isShopOpen()) {
            drawShop(gc, state, width, map.getRows() * TILE_SIZE);
        }
    }

    private void drawEnemies(GraphicsContext gc, GameState state, long now) {
        for (Enemy enemy : state.getEnemies()) {
            double hurt = enemy.getHurtFlashTime();
            if (enemy.isAlive() && hurt > 0 && (int) (hurt * 20) % 2 == 0) {
                continue;
            }

            double px = enemy.getX() * TILE_SIZE;
            double py = enemy.getY() * TILE_SIZE;

            switch (enemy.getType()) {
                case ORC -> drawOrc(gc, enemy, px, py, now);
                case KNIGHT -> drawKnight(gc, enemy, px, py, now);
                default -> drawRat(gc, enemy, px, py, now);
            }
            if (!enemy.isAlive()) {
                continue;
            }

            double topY = switch (enemy.getType()) {
                case ORC -> py - 8;
                case KNIGHT -> py - 28;
                default -> py + 6;
            };

            if (enemy.getState() == Enemy.State.WINDUP) {
                gc.setFill(Color.rgb(255, 80, 60));
                gc.setFont(Font.font(16));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.fillText("!", px + TILE_SIZE / 2.0, topY + 2);
                gc.setTextAlign(TextAlignment.LEFT);
            }
            if (enemy.getHp() < enemy.getMaxHp()) {
                double fraction = (double) enemy.getHp() / enemy.getMaxHp();
                gc.setFill(Color.rgb(40, 10, 10));
                gc.fillRect(px + 6, topY, TILE_SIZE - 12, 3);
                gc.setFill(Color.rgb(220, 60, 50));
                gc.fillRect(px + 6, topY, (TILE_SIZE - 12) * fraction, 3);
            }
        }
    }

    private void drawRat(GraphicsContext gc, Enemy enemy, double px, double py, long now) {
        int frameSize = (int) ratSheet.getHeight();
        int frame = switch (enemy.getState()) {
            case WINDUP -> 2;
            case BITE -> 3;
            default -> enemy.isMoving() ? (int) ((now / RAT_STEP_NANOS) % 2) : 0;
        };
        drawFrame(gc, ratSheet, frame, frameSize, frameSize, px, py, 0, 0, enemy.isFacingLeft());
    }

    private void drawKnight(GraphicsContext gc, Enemy enemy, double px, double py, long now) {
        if (!enemy.isAlive()) {
            drawKnightDeath(gc, enemy, px, py);
            return;
        }
        boolean walking = enemy.getState() == Enemy.State.CHASE;
        Image sheet = walking ? knightWalkImage : knightAttackImage;
        int frame;
        if (walking) {
            frame = walkFrame(enemy, now);
        } else {
            frame = switch (enemy.getState()) {
                case WINDUP -> enemy.getStateTimer() > enemy.getWindupTime() / 2 ? 1 : 2;
                case BITE -> knightSwoopFrame(enemy.getStateTimer());
                case COOLDOWN -> 6;
                default -> 0;
            };
        }
        boolean flip = walking ? !enemy.isFacingLeft() : enemy.isFacingLeft();
        drawFrame(gc, sheet, frame, KNIGHT_FRAME_SIZE, KNIGHT_FRAME_SIZE, px, py,
                KNIGHT_OFFSET_X, KNIGHT_OFFSET_Y, flip);
    }

    private void drawKnightDeath(GraphicsContext gc, Enemy enemy, double px, double py) {
        double t = enemy.getTimeDead();
        int frame = 0;
        double frameEnds = KNIGHT_DEATH_FRAME_TIMES[0];
        while (frame < KNIGHT_DEATH_FRAME_TIMES.length && t >= frameEnds) {
            frame++;
            if (frame < KNIGHT_DEATH_FRAME_TIMES.length) {
                frameEnds += KNIGHT_DEATH_FRAME_TIMES[frame];
            }
        }
        double timeLeft = Enemy.KNIGHT_DEATH_TIME - t;
        double alpha = Math.max(0, Math.min(1, timeLeft / KNIGHT_FADE_TIME));

        gc.setGlobalAlpha(alpha);
        drawFrame(gc, knightDeathImage, frame, KNIGHT_DEATH_FRAME_WIDTH, KNIGHT_FRAME_SIZE, px, py,
                KNIGHT_OFFSET_X, KNIGHT_OFFSET_Y, enemy.isFacingLeft());
        gc.setGlobalAlpha(1);
    }

    private int knightSwoopFrame(double timeLeft) {
        double done = 1 - timeLeft / Enemy.BITE_TIME;
        if (done < 1.0 / 3) {
            return 3;
        } else if (done < 2.0 / 3) {
            return 4;
        }
        return 5;
    }

    private void drawOrc(GraphicsContext gc, Enemy enemy, double px, double py, long now) {
        boolean walking = enemy.getState() == Enemy.State.CHASE;
        Image sheet = walking ? orcWalkImage : orcHammerSwingImage;

        int frame;
        if (walking) {
            frame = walkFrame(enemy, now);
        } else {
            frame = switch (enemy.getState()) {
                case WINDUP -> enemy.getStateTimer() > enemy.getWindupTime() / 2 ? 1 : 2;
                case BITE -> 3;
                case COOLDOWN -> 4;
                default -> 0;
            };
        }
        drawFrame(gc, sheet, frame, ORC_FRAME_SIZE, ORC_FRAME_SIZE, px, py, -8, -14, !enemy.isFacingLeft());
    }

    private int walkFrame(Enemy enemy, long now) {
        long frameNanos = (long) (enemy.getStepInterval() / 2 * 1_000_000_000L);
        return (int) ((now / frameNanos) % 4);
    }

    private void drawFrame(GraphicsContext gc, Image sheet, int frame, int frameWidth, int frameHeight,
                           double px, double py, double offsetX, double offsetY, boolean flip) {
        gc.save();
        if (flip) {
            gc.translate(px + TILE_SIZE, py);
            gc.scale(-1, 1);
        } else {
            gc.translate(px, py);
        }
        gc.drawImage(sheet, frame * frameWidth, 0, frameWidth, frameHeight,
                offsetX, offsetY, frameWidth, frameHeight);
        gc.restore();
    }

    private void drawSwing(GraphicsContext gc, GameState state) {
        MeleeSwing swing = state.getSwing();
        if (swing == null) {
            return;
        }
        gc.setGlobalAlpha(swing.getProgressLeft());
        drawRotatedAt(gc, swingImage, swing.getCentreX() * TILE_SIZE, swing.getCentreY() * TILE_SIZE,
                swing.getAngleDegrees());
        gc.setGlobalAlpha(1.0);
    }

    private void drawArrows(GraphicsContext gc, GameState state) {
        for (Arrow arrow : state.getArrows()) {
            double angle = Math.round(arrow.getAngleDegrees() / 22.5) * 22.5;
            drawRotatedAt(gc, arrowImage, arrow.getX() * TILE_SIZE, arrow.getY() * TILE_SIZE, angle);
        }
    }

    private void drawAim(GraphicsContext gc, GameState state) {
        if (!state.hasAim()) {
            return;
        }
        Player player = state.getPlayer();
        double fromX = player.getCentreX() * TILE_SIZE;
        double fromY = player.getCentreY() * TILE_SIZE;
        double toX = state.getAimX() * TILE_SIZE;
        double toY = state.getAimY() * TILE_SIZE;
        boolean bowReady = state.getArrowCooldown() <= 0;

        gc.setStroke(Color.rgb(255, 255, 255, bowReady ? 0.45 : 0.15));
        gc.setLineWidth(1.5);
        gc.setLineDashes(4, 6);
        gc.strokeLine(fromX, fromY, toX, toY);
        gc.setLineDashes();
        gc.strokeLine(toX - 5, toY, toX + 5, toY);
        gc.strokeLine(toX, toY - 5, toX, toY + 5);
        gc.setLineWidth(1.0);
    }

    private void drawPopups(GraphicsContext gc, GameState state) {
        gc.setFont(Font.font(14));
        gc.setTextAlign(TextAlignment.CENTER);
        for (DamagePopup popup : state.getPopups()) {
            gc.setGlobalAlpha(popup.getOpacity());
            gc.setFill(popup.isPlayerWasHit() ? Color.rgb(255, 90, 80) : Color.rgb(255, 235, 140));
            gc.fillText(popup.getText(), popup.getX() * TILE_SIZE, popup.getY() * TILE_SIZE);
        }
        gc.setGlobalAlpha(1.0);
        gc.setTextAlign(TextAlignment.LEFT);
    }

    private void drawRotatedAt(GraphicsContext gc, Image image, double centreX, double centreY, double angle) {
        gc.save();
        gc.translate(centreX, centreY);
        gc.rotate(angle);
        gc.drawImage(image, -TILE_SIZE / 2.0, -TILE_SIZE / 2.0);
        gc.restore();
    }

    private void drawMap(GraphicsContext gc, GameMap map, long now) {
        for (int row = 0; row < map.getRows(); row++) {
            for (int col = 0; col < map.getCols(); col++) {
                double x = col * TILE_SIZE;
                double y = row * TILE_SIZE;
                int tile = map.getTile(row, col);

                if (Tile.isWall(tile)) {
                    drawWall(gc, map, row, col, x, y, now);
                } else if (tile == Tile.DOOR) {
                    gc.drawImage(doorImage, x, y);
                } else if (tile == Tile.OPEN_DOOR) {
                    gc.drawImage(doorOpenImage, x, y);
                } else if (tile == Tile.DART_TRAP) {
                } else {
                    gc.drawImage(floorImage, x, y);
                    if (row > 0 && Tile.isWall(map.getTile(row - 1, col))) {
                        gc.setFill(WALL_SHADOW);
                        gc.fillRect(x, y, TILE_SIZE, 6);
                    }
                    if (tile == Tile.KEY) {
                        gc.drawImage(keyImage, x, y);
                    }
                    if (tile == Tile.MERCHANT) {
                        gc.drawImage(merchantImage, x, y);
                    }
                }
            }
        }
    }

    private void drawWall(GraphicsContext gc, GameMap map, int row, int col, double x, double y, long now) {
        if (isOpen(map, row + 1, col)) {
            gc.drawImage(wallFaceFor(row, col), x, y);
            if (map.getTile(row, col) == Tile.WALL_TORCH) {
                int frame = (int) ((now / TORCH_FRAME_NANOS + row + col) % TORCH_FRAMES);
                gc.drawImage(torchSheet, frame * TILE_SIZE, 0, TILE_SIZE, TILE_SIZE, x, y, TILE_SIZE, TILE_SIZE);
            }
            return;
        }

        gc.drawImage(wallRockImage, x, y);
        gc.setFill(WALL_RIM);
        int rim = 3;
        if (isOpen(map, row - 1, col)) {
            gc.fillRect(x, y, TILE_SIZE, rim);
        }
        if (isOpen(map, row, col - 1)) {
            gc.fillRect(x, y, rim, TILE_SIZE);
        }
        if (isOpen(map, row, col + 1)) {
            gc.fillRect(x + TILE_SIZE - rim, y, rim, TILE_SIZE);
        }
        if (isOpen(map, row - 1, col - 1)) {
            gc.fillRect(x, y, rim, rim);
        }
        if (isOpen(map, row - 1, col + 1)) {
            gc.fillRect(x + TILE_SIZE - rim, y, rim, rim);
        }
    }

    private Image wallFaceFor(int row, int col) {
        int pick = (row * 7 + col * 3) % 10;
        if (pick < 6) {
            return wallFaceImage;
        } else if (pick < 8) {
            return wallFaceCrackedImage;
        } else {
            return wallFaceMossyImage;
        }
    }

    private boolean isOpen(GameMap map, int row, int col) {
        if (!map.isInBounds(row, col)) {
            return false;
        }
        int tile = map.getTile(row, col);
        return !Tile.isWall(tile) && tile != Tile.DART_TRAP && tile != Tile.DOOR && tile != Tile.OPEN_DOOR;
    }

    private void drawChests(GraphicsContext gc, GameState state, double deltaSeconds, long now) {
        GameMap map = state.getMap();
        Player player = state.getPlayer();
        double frameChange = CHEST_FPS * deltaSeconds;

        for (int row = 0; row < map.getRows(); row++) {
            for (int col = 0; col < map.getCols(); col++) {
                if (map.getTile(row, col) != Tile.CHEST) {
                    continue;
                }
                int key = row * map.getCols() + col;
                boolean playerNear = Math.abs(row - player.getRow()) <= CHEST_OPEN_DISTANCE
                        && Math.abs(col - player.getCol()) <= CHEST_OPEN_DISTANCE;

                double openness = chestOpenness.getOrDefault(key, 0.0);
                if (playerNear) {
                    openness = Math.min(CHEST_OPEN_FRAME, openness + frameChange);
                } else {
                    openness = Math.max(0, openness - frameChange);
                }
                chestOpenness.put(key, openness);

                int frame;
                if (openness >= CHEST_OPEN_FRAME) {
                    frame = (now / CHEST_SPARKLE_NANOS) % 2 == 0 ? 2 : 3;
                } else {
                    frame = (int) openness;
                }

                gc.drawImage(chestSheet,
                        frame * chestFrameSize, 0, chestFrameSize, chestFrameSize,
                        col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE);
            }
        }
    }

    private void drawTraps(GraphicsContext gc, GameState state) {
        for (DartTrap trap : state.getTraps()) {
            Image image = trap.isWarning() ? dartTrapWarningImage : dartTrapImage;
            drawRotated(gc, image, trap.getCol() * TILE_SIZE, trap.getRow() * TILE_SIZE, trap.getDirection());
        }
    }

    private void drawNests(GraphicsContext gc, GameState state) {
        int columns = (int) ratNestSheet.getWidth() / TILE_SIZE;
        for (RatNest nest : state.getNests()) {
            int frame = 0;
            if (nest.isWarning()) {
                int step = (int) (nest.getWarningProgress() * NEST_GLOW_FRAMES);
                frame = 1 + Math.min(step, NEST_GLOW_FRAMES - 1);
            }
            int sx = (frame % columns) * TILE_SIZE;
            int sy = (frame / columns) * TILE_SIZE;
            gc.drawImage(ratNestSheet, sx, sy, TILE_SIZE, TILE_SIZE,
                    nest.getCol() * TILE_SIZE, nest.getRow() * TILE_SIZE, TILE_SIZE, TILE_SIZE);
        }
    }

    private void drawDarts(GraphicsContext gc, GameState state) {
        for (Dart dart : state.getDarts()) {
            double x = dart.getX() * TILE_SIZE - TILE_SIZE / 2.0;
            double y = dart.getY() * TILE_SIZE - TILE_SIZE / 2.0;
            drawRotated(gc, dartImage, x, y, dart.getDirection());
        }
    }

    private void drawRotated(GraphicsContext gc, Image image, double x, double y, Direction facing) {
        double angle = switch (facing) {
            case RIGHT -> 0;
            case DOWN -> 90;
            case LEFT -> 180;
            case UP -> 270;
        };
        drawRotatedAt(gc, image, x + TILE_SIZE / 2.0, y + TILE_SIZE / 2.0, angle);
    }

    private void drawPlayer(GraphicsContext gc, GameState state, long now) {
        Player player = state.getPlayer();
        double drawX = player.getX() * TILE_SIZE;
        double drawY = player.getY() * TILE_SIZE;

        int frame = player.isMoving() ? (int) ((now / FRAME_TIME_NANOS) % WALK_FRAMES) : 0;

        int col;
        int row;
        if (playerSheetColumns >= WALK_FRAMES) {

            col = frame;
            row = playerSheetRows >= 4 ? rowFor(player.getFacing()) : 0;
        } else {
            col = frame % playerSheetColumns;
            row = frame / playerSheetColumns;
        }

        double bowTime = state.getBowAnimationTime();
        if (bowTime > 0) {
            double progress = 1 - bowTime / GameState.BOW_ANIMATION_TIME;
            int step = Math.min((int) (progress * BOW_FRAME_ORDER.length), BOW_FRAME_ORDER.length - 1);
            int bowFrame = BOW_FRAME_ORDER[step];

            drawFrame(gc, bowSheet, bowFrame, PLAYER_FRAME_SIZE, PLAYER_FRAME_SIZE, drawX, drawY, 0, 0,
                    state.isBowAimLeft());
            return;
        }

        gc.drawImage(playerSheet,
                col * PLAYER_FRAME_SIZE, row * PLAYER_FRAME_SIZE, PLAYER_FRAME_SIZE, PLAYER_FRAME_SIZE,
                drawX, drawY, TILE_SIZE, TILE_SIZE);
    }

    private int rowFor(Direction facing) {
        return switch (facing) {
            case DOWN -> 0;
            case LEFT -> 1;
            case RIGHT -> 2;
            case UP -> 3;
        };
    }

    private void drawHud(GraphicsContext gc, GameState state, double top, double width) {
        Player player = state.getPlayer();

        gc.setFill(Color.rgb(25, 25, 30));
        gc.fillRect(0, top, width, HUD_HEIGHT);

        double barWidth = 160;
        double hpFraction = (double) player.getHp() / player.getMaxHp();
        gc.setFill(Color.rgb(80, 20, 20));
        gc.fillRect(12, top + 12, barWidth, 14);
        gc.setFill(Color.rgb(200, 50, 50));
        gc.fillRect(12, top + 12, barWidth * hpFraction, 14);

        gc.setFill(Color.WHITE);
        gc.setFont(Font.font(14));
        gc.fillText("HP " + player.getHp() + "/" + player.getMaxHp(), 180, top + 24);
        gc.setFill(Color.GOLD);
        gc.fillText("Gold: " + player.getGold(), 280, top + 24);
        gc.setFill(Color.rgb(208, 140, 80));
        gc.fillText("Keys: " + player.getKeys(), 370, top + 24);

        drawWeaponStatus(gc, "[j] Sword Lv" + player.getSwordLevel(), state.getSwingCooldown(), 460, top + 24);
        drawWeaponStatus(gc, "[k] Bow Lv" + player.getBowLevel(), state.getArrowCooldown(), 640, top + 24);
        gc.setFill(Color.LIGHTGRAY);
        gc.fillText(state.getMessage(), 12, top + 48);
    }

    private void drawShop(GraphicsContext gc, GameState state, double width, double mapHeight) {
        Player player = state.getPlayer();

        gc.setGlobalAlpha(0.6);
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, width, mapHeight);
        gc.setGlobalAlpha(1.0);

        double panelW = 460;
        double panelH = 230;
        double left = (width - panelW) / 2;
        double top = (mapHeight - panelH) / 2;
        gc.setFill(Color.rgb(30, 24, 40));
        gc.fillRect(left, top, panelW, panelH);
        gc.setStroke(Color.rgb(240, 200, 60));
        gc.setLineWidth(2);
        gc.strokeRect(left, top, panelW, panelH);

        gc.drawImage(merchantImage, left + panelW - 84, top + 14, 64, 64);

        gc.setFont(Font.font(22));
        gc.setFill(Color.rgb(240, 200, 60));
        gc.fillText("The Merchant", left + 20, top + 38);
        gc.setFont(Font.font(14));
        gc.setFill(Color.GOLD);
        gc.fillText("Your gold: " + player.getGold(), left + 20, top + 62);

        drawShopLine(gc, "[1] Sword", player.getSwordLevel(), Shop.maxSwordLevel(),
                GameState.SWING_MIN_DAMAGE, GameState.SWING_MAX_DAMAGE, Shop.SWORD_BONUS_PER_LEVEL,
                Shop.nextCost(Shop.SWORD_COSTS, player.getSwordLevel()), player.getGold(), left + 20, top + 110);
        drawShopLine(gc, "[2] Bow", player.getBowLevel(), Shop.maxBowLevel(),
                GameState.ARROW_MIN_DAMAGE, GameState.ARROW_MAX_DAMAGE, Shop.BOW_BONUS_PER_LEVEL,
                Shop.nextCost(Shop.BOW_COSTS, player.getBowLevel()), player.getGold(), left + 20, top + 150);

        gc.setFill(Color.rgb(150, 150, 165));
        gc.fillText("Press 1 or 2 to buy  -  Esc to leave", left + 20, top + panelH - 20);
    }

    private void drawShopLine(GraphicsContext gc, String label, int level, int maxLevel,
                              int minDamage, int maxDamage, int bonusPerLevel,
                              int price, int gold, double x, double y) {
        int bonus = level * bonusPerLevel;
        gc.setFill(Color.WHITE);
        gc.fillText(label + "   Lv" + level + "/" + maxLevel
                + "   dmg " + (minDamage + bonus) + "-" + (maxDamage + bonus), x, y);
        if (price == -1) {
            gc.setFill(Color.rgb(140, 220, 255));
            gc.fillText("MAX", x + 300, y);
        } else {
            int nextBonus = bonus + bonusPerLevel;
            gc.setFill(Color.rgb(170, 230, 120));
            gc.fillText("-> " + (minDamage + nextBonus) + "-" + (maxDamage + nextBonus), x + 230, y);
            gc.setFill(gold >= price ? Color.GOLD : Color.rgb(110, 110, 120));
            gc.fillText(price + " gold", x + 330, y);
        }
    }

    private void drawWeaponStatus(GraphicsContext gc, String label, double cooldown, double x, double y) {
        if (cooldown <= 0) {
            gc.setFill(Color.rgb(140, 220, 255));
            gc.fillText(label, x, y);
        } else {
            gc.setFill(Color.rgb(110, 110, 120));
            gc.fillText(label + String.format(" %.1fs", cooldown), x, y);
        }
    }
}
