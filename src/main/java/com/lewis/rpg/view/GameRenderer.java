package com.lewis.rpg.view;

import com.lewis.rpg.model.Arrow;
import com.lewis.rpg.model.DamagePopup;
import com.lewis.rpg.model.Dart;
import com.lewis.rpg.model.DartTrap;
import com.lewis.rpg.model.Direction;
import com.lewis.rpg.model.Enemy;
import com.lewis.rpg.model.GameMap;
import com.lewis.rpg.model.GameState;
import com.lewis.rpg.model.MeleeSwing;
import com.lewis.rpg.model.Player;
import com.lewis.rpg.model.RatNest;
import com.lewis.rpg.model.Shop;
import com.lewis.rpg.model.Tile;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Draws the game state onto a JavaFX canvas.
 * Positions come from the model: entities store where they really are (x/y in squares),
 * so this class just multiplies by TILE_SIZE and draws.
 *
 * This class only READS the game state - it never changes the rules. The one thing it
 * keeps for itself is purely visual (how open each chest's lid is), because that has no
 * effect on the game.
 *
 * Everything is redrawn from scratch every frame, back to front: floor and walls first,
 * then chests, traps, rats, the player, attacks, and finally the bar at the bottom.
 */
public class GameRenderer {
    // screen layout
    public static final int TILE_SIZE = 32;    // pixels per square
    public static final int HUD_HEIGHT = 60;   // pixels for the bar under the map

    // player animation settings
    /** Frames in each row of player.png (frames are square, laid out left to right). */
    private static final int WALK_FRAMES = 3;
    /** Same idea as the FPS setting in Piskel's preview. */
    private static final double ANIMATION_FPS = 8;
    /** How long each frame is shown, in nanoseconds (1 second = 1,000,000,000 ns). */
    private static final long FRAME_TIME_NANOS = (long) (1_000_000_000 / ANIMATION_FPS);

    // combat art
    // rat.png frames (drawn facing right): 0-1 scurry, 2 winding up, 3 bite
    private final Image ratSheet = loadImage("rat.png");
    private final Image arrowImage = loadImage("arrow.png");   // drawn pointing right
    private final Image swingImage = loadImage("swing.png");   // arc drawn bulging to the right
    private static final long RAT_STEP_NANOS = 120_000_000L;   // swap scurry frames every 0.12 s

    // tiles, items and the player (each image is loaded once, when the renderer is created)
    private final Image floorImage = loadImage("floor.png");
    private final Image doorImage = loadImage("door.png");
    private final Image doorOpenImage = loadImage("door_open.png");
    private final Image keyImage = loadImage("key.png");
    private final Image playerSheet = loadImage("player.png");
    private final Image merchantImage = loadImage("merchant.png");   // 32x32, stands on a floor tile
    // ratspawner.png: five 32x32 frames in a 2-wide grid (64x96) -
    // 0 dark cave mouth (the default), then 1-4 the yellow glow growing before a rat comes out
    private final Image ratNestSheet = loadImage("ratspawner.png");
    private static final int NEST_GLOW_FRAMES = 4;   // frames 1, 2, 3, 4
    // bowanimation.png: five 32x32 frames, drawn aiming right -
    // 0 standing, 1 lifting the bow, 2 bow up, 3 string drawn back, 4 arrow released
    private final Image bowSheet = loadImage("bowanimation.png");
    /**
     * The order the bow frames play in after a shot. The arrow leaves the moment you press the key,
     * so the animation starts at full draw, shows the release, then lowers the bow again.
     */
    private static final int[] BOW_FRAME_ORDER = {3, 4, 4, 2, 1};
    private final Image dartTrapImage = loadImage("dart_trap.png");          // drawn firing right
    private final Image dartTrapWarningImage = loadImage("dart_trap_warning.png");
    private final Image dartImage = loadImage("dart.png");
    // orc_hammer_swing.png: five 48x48 frames, the orc drawn 8px in and 14px down in each
    private final Image orcHammerSwingImage = loadImage("orc_hammer_swing.png");
    private static final int ORC_FRAME_SIZE = 48;
    // orc_walk.png: four 48x48 frames (left foot up, down, right foot up, down), lined up like the swing sheet
    private final Image orcWalkImage = loadImage("orc_walk.png");
    // the knight boss: 64x64 frames, so he stands far taller than one square
    // knight_walk.png: 4 frames (left foot up, down, right foot up, down), the shield swinging against his stride
    // knight_attack.png: 7 frames - 0 ready (your drawing), 1 sword raised, 2 sword tips forward,
    //                    3 swoop out, 4 swoop down, 5 the hit, 6 follow-through
    private final Image knightWalkImage = loadImage("knight_walk.png");
    private final Image knightAttackImage = loadImage("knight_attack.png");
    private static final int KNIGHT_FRAME_SIZE = 64;
    // knight_death.png: 7 frames, 96 wide x 64 tall - he stands where he does in the other sheets,
    // with room on the right to fall into: 0 struck, 1-2 drops to one knee, 3-4 topples, 5 lands, 6 lies still
    private final Image knightDeathImage = loadImage("knight_death.png");
    private static final int KNIGHT_DEATH_FRAME_WIDTH = 96;
    /** How long each death frame shows, in seconds; the last one stays until he fades away. */
    private static final double[] KNIGHT_DEATH_FRAME_TIMES = {0.2, 0.2, 0.5, 0.12, 0.12, 0.25};
    /** Over his last this-many seconds the fallen knight fades out. */
    private static final double KNIGHT_FADE_TIME = 0.6;
    // in each frame his feet are 55px down and his body is centred 22px across,
    // so he is drawn this far left and up from his square to stand on it
    private static final int KNIGHT_OFFSET_X = -6;
    private static final int KNIGHT_OFFSET_Y = -23;

    // dungeon walls
    private final Image wallFaceImage = loadImage("wall_face.png");
    private final Image wallFaceCrackedImage = loadImage("wall_face_cracked.png");
    private final Image wallFaceMossyImage = loadImage("wall_face_mossy.png");
    private final Image wallRockImage = loadImage("wall_rock.png");
    private final Image torchSheet = loadImage("torch.png");               // 3 flame frames side by side
    private static final int TORCH_FRAMES = 3;
    private static final long TORCH_FRAME_NANOS = 130_000_000L;           // flame changes every 0.13 s
    private static final Color WALL_RIM = Color.rgb(70, 64, 80);          // lit edge where rock meets a room
    private static final Color WALL_SHADOW = Color.rgb(0, 0, 0, 0.27);    // see-through black (27% opaque)

    // chest animation
    // ChestAnimation.png frames: 0 closed, 1 lid lifting, 2 open, 3 open with sparkles
    private final Image chestSheet = loadImage("ChestAnimation.png");
    private static final int CHEST_FRAMES = 4;
    private static final int CHEST_OPEN_FRAME = 2;
    /** How fast the lid opens and closes, in frames per second. */
    private static final double CHEST_FPS = 10;
    /** Once open, swap between frames 2 and 3 this often so the gold twinkles. */
    private static final long CHEST_SPARKLE_NANOS = 250_000_000L;
    /** Chests open when the player is this many squares away or closer (diagonals count). */
    private static final int CHEST_OPEN_DISTANCE = 1;
    private final int chestFrameSize = (int) chestSheet.getWidth() / CHEST_FRAMES;
    /**
     * How open each chest is, from 0 (closed) to CHEST_OPEN_FRAME (fully open).
     * Keyed by row * columns + col so each square gets its own number.
     * This only affects how chests look, so it lives here in the view, not in GameState.
     */
    private final Map<Integer, Double> chestOpenness = new HashMap<>();
    private long lastRenderTime = -1;   // used to work out how much time passed for the chest animation

    /** Size of one frame in player.png, in pixels (the art is drawn at 32x32, the same as a tile). */
    private static final int PLAYER_FRAME_SIZE = 32;
    /** How many frames fit across and down player.png (2 x 2 for the 64x64 sheet Piskel exports). */
    private final int playerSheetColumns = (int) playerSheet.getWidth() / PLAYER_FRAME_SIZE;
    private final int playerSheetRows = (int) playerSheet.getHeight() / PLAYER_FRAME_SIZE;

    /** Loads an image from src/main/resources/images, with a clear error if it's missing. */
    private Image loadImage(String fileName) {
        InputStream stream = getClass().getResourceAsStream("/images/" + fileName);
        if (stream == null) {
            throw new IllegalStateException("Missing image: src/main/resources/images/" + fileName);
        }
        return new Image(stream);
    }

    /**
     * Draws one frame of the game.
     * @param now the current time in nanoseconds, as given by AnimationTimer
     */
    public void render(GraphicsContext gc, GameState state, long now) {
        GameMap map = state.getMap();
        double width = gc.getCanvas().getWidth();
        double height = gc.getCanvas().getHeight();

        // clear the whole canvas to black
        gc.setImageSmoothing(false);   // keep pixel art crisp
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, width, height);

        // seconds since the last frame (0 on the very first frame)
        double deltaSeconds = lastRenderTime < 0 ? 0 : (now - lastRenderTime) / 1_000_000_000.0;
        lastRenderTime = now;

        // draw back to front: anything drawn later appears on top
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
            drawShop(gc, state, width, map.getRows() * TILE_SIZE);   // on top of everything
        }
    }

    // combat drawing

    /**
     * Draws every enemy (rats, orcs and the knight) with the right animation frame, facing the right way,
     * plus its warning "!" and health bar.
     */
    private void drawEnemies(GraphicsContext gc, GameState state, long now) {
        for (Enemy enemy : state.getEnemies()) {
            // blinking: (hurt * 20) changes every 0.05 s, and % 2 alternates 0, 1, 0, 1...
            // so the enemy is skipped on every other twentieth of a second
            double hurt = enemy.getHurtFlashTime();
            if (enemy.isAlive() && hurt > 0 && (int) (hurt * 20) % 2 == 0) {
                continue;   // blink after being hit
            }

            // squares -> pixels
            double px = enemy.getX() * TILE_SIZE;
            double py = enemy.getY() * TILE_SIZE;

            // the sprite: each type has its own sheet
            switch (enemy.getType()) {
                case ORC -> drawOrc(gc, enemy, px, py, now);
                case KNIGHT -> drawKnight(gc, enemy, px, py, now);
                default -> drawRat(gc, enemy, px, py, now);
            }
            if (!enemy.isAlive()) {
                continue;   // a dying knight: no "!" or health bar
            }

            // shared by every enemy type
            // the bigger enemies reach above their square, so their "!" and health bar sit higher
            double topY = switch (enemy.getType()) {
                case ORC -> py - 8;
                case KNIGHT -> py - 28;   // above the plume on his helmet
                default -> py + 6;
            };

            // a red "!" above an enemy that is about to attack
            if (enemy.getState() == Enemy.State.WINDUP) {
                gc.setFill(Color.rgb(255, 80, 60));
                gc.setFont(Font.font(16));
                gc.setTextAlign(TextAlignment.CENTER);
                gc.fillText("!", px + TILE_SIZE / 2.0, topY + 2);
                gc.setTextAlign(TextAlignment.LEFT);
            }
            // health bar, only once the enemy has been hurt: a dark background, then red for the HP left
            if (enemy.getHp() < enemy.getMaxHp()) {
                double fraction = (double) enemy.getHp() / enemy.getMaxHp();   // (double) avoids whole-number division
                gc.setFill(Color.rgb(40, 10, 10));
                gc.fillRect(px + 6, topY, TILE_SIZE - 12, 3);
                gc.setFill(Color.rgb(220, 60, 50));
                gc.fillRect(px + 6, topY, (TILE_SIZE - 12) * fraction, 3);
            }
        }
    }

    /** Draws one rat: scurry frames while moving, then wind-up and bite frames, flipped to face its way. */
    private void drawRat(GraphicsContext gc, Enemy enemy, double px, double py, long now) {
        int frameSize = (int) ratSheet.getHeight();   // frames are square, so height = frame size
        // pick the frame from what the rat is doing
        int frame = switch (enemy.getState()) {
            case WINDUP -> 2;
            case BITE -> 3;
            default -> enemy.isMoving() ? (int) ((now / RAT_STEP_NANOS) % 2) : 0;
        };
        drawFrame(gc, ratSheet, frame, frameSize, frameSize, px, py, 0, 0, enemy.isFacingLeft());
    }

    /**
     * Draws the knight boss. While chasing he marches using knight_walk.png; otherwise he uses
     * knight_attack.png. His frames are 64x64 - twice the size of a square - and his art swings
     * to the right of the picture, so it is mirrored when he faces left.
     */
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
                // the warning: first half sword raised, second half it tips forward ready to come over
                case WINDUP -> enemy.getStateTimer() > enemy.getWindupTime() / 2 ? 1 : 2;
                case BITE -> knightSwoopFrame(enemy.getStateTimer());   // the swoop: frames 3, 4, 5
                case COOLDOWN -> 6;                              // follow-through
                default -> 0;                                    // standing still: your drawing
            };
        }
        // which way to mirror him: the two sheets need opposite flips
        // - walking: lead with the shield, which is on the LEFT of the picture,
        //   so flip when he walks right
        // - attacking: the sword swings to the RIGHT of the picture, so flip when he faces left
        boolean flip = walking ? !enemy.isFacingLeft() : enemy.isFacingLeft();
        drawFrame(gc, sheet, frame, KNIGHT_FRAME_SIZE, KNIGHT_FRAME_SIZE, px, py,
                KNIGHT_OFFSET_X, KNIGHT_OFFSET_Y, flip);
    }

    /**
     * The knight's death: steps through KNIGHT_DEATH_FRAME_TIMES to find the frame for how long
     * he has been dead, then fades him out over his last KNIGHT_FADE_TIME seconds.
     * Like his attack, the art falls to the right of the picture, so it is mirrored when he faces left.
     */
    private void drawKnightDeath(GraphicsContext gc, Enemy enemy, double px, double py) {
        double t = enemy.getTimeDead();
        int frame = 0;
        double frameEnds = KNIGHT_DEATH_FRAME_TIMES[0];
        while (frame < KNIGHT_DEATH_FRAME_TIMES.length && t >= frameEnds) {
            frame++;   // past this frame's time: move on to the next one
            if (frame < KNIGHT_DEATH_FRAME_TIMES.length) {
                frameEnds += KNIGHT_DEATH_FRAME_TIMES[frame];
            }
        }
        double timeLeft = Enemy.KNIGHT_DEATH_TIME - t;
        double alpha = Math.max(0, Math.min(1, timeLeft / KNIGHT_FADE_TIME));   // 1 until the last 0.6 s

        gc.setGlobalAlpha(alpha);
        drawFrame(gc, knightDeathImage, frame, KNIGHT_DEATH_FRAME_WIDTH, KNIGHT_FRAME_SIZE, px, py,
                KNIGHT_OFFSET_X, KNIGHT_OFFSET_Y, enemy.isFacingLeft());
        gc.setGlobalAlpha(1);
    }

    /**
     * Splits the knight's quick slash (Enemy.BITE_TIME, 0.15 s) into thirds:
     * swoop out (3), swoop down (4), then the hit (5). The timer counts down,
     * so the most time left means the start of the swing.
     */
    private int knightSwoopFrame(double timeLeft) {
        double done = 1 - timeLeft / Enemy.BITE_TIME;   // 0 at the start of the slash, 1 at the end
        if (done < 1.0 / 3) {
            return 3;
        } else if (done < 2.0 / 3) {
            return 4;
        }
        return 5;
    }

    /**
     * Draws one orc. While chasing he waddles using orc_walk.png (4 frames); otherwise he uses
     * orc_hammer_swing.png (0 ready, 1 wind-up, 2 hammer over the head, 3 smash, 4 follow-through).
     * Both sheets have 48x48 frames with the orc 8px in and 14px down.
     */
    private void drawOrc(GraphicsContext gc, Enemy enemy, double px, double py, long now) {
        // pick the sheet: walking while he chases you, the hammer swing the rest of the time
        // (the whole of CHASE, not just while sliding, so he keeps waddling between steps)
        boolean walking = enemy.getState() == Enemy.State.CHASE;
        Image sheet = walking ? orcWalkImage : orcHammerSwingImage;

        // pick the frame from that sheet
        int frame;
        if (walking) {
            frame = walkFrame(enemy, now);
        } else {
            frame = switch (enemy.getState()) {
                // the timer counts down, so "more than half left" = the first half of the warning
                case WINDUP -> enemy.getStateTimer() > enemy.getWindupTime() / 2 ? 1 : 2;
                case BITE -> 3;                       // the smash
                case COOLDOWN -> 4;                   // follow-through
                default -> 0;                         // standing still (IDLE): your original drawing
            };
        }
        // the art smashes to the left of the picture, so flip it when he faces right;
        // frames are 48x48 with the orc 8px in and 14px down, so step back by that much
        drawFrame(gc, sheet, frame, ORC_FRAME_SIZE, ORC_FRAME_SIZE, px, py, -8, -14, !enemy.isFacingLeft());
    }

    /**
     * The walk frame (0-3) for an orc or knight. One square = one footstep = 2 frames, so each
     * frame lasts half the enemy's step interval, keeping its feet in step with how fast it moves.
     * now is in nanoseconds; dividing by the frame time counts up, and % 4 wraps it to 0, 1, 2, 3.
     */
    private int walkFrame(Enemy enemy, long now) {
        long frameNanos = (long) (enemy.getStepInterval() / 2 * 1_000_000_000L);
        return (int) ((now / frameNanos) % 4);
    }

    /**
     * Draws frame number `frame` of a sheet whose frames sit side by side in one row, at its real
     * size, on the square whose top-left corner is (px, py). offsetX/offsetY move a sprite bigger
     * than a square so its feet land on it. flip mirrors it left-to-right: move to the square's
     * right edge, then flip the x axis (save/restore undoes the flip afterwards).
     */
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

    /** Draws the sword arc, fading out over the swing's 0.15 seconds. */
    private void drawSwing(GraphicsContext gc, GameState state) {
        MeleeSwing swing = state.getSwing();
        if (swing == null) {
            return;
        }
        // global alpha = transparency for everything drawn next (1 = solid, 0 = invisible)
        gc.setGlobalAlpha(swing.getProgressLeft());
        drawRotatedAt(gc, swingImage, swing.getCentreX() * TILE_SIZE, swing.getCentreY() * TILE_SIZE,
                swing.getAngleDegrees());
        gc.setGlobalAlpha(1.0);
    }

    /** Draws every arrow in flight, turned to point the way it is flying. */
    private void drawArrows(GraphicsContext gc, GameState state) {
        for (Arrow arrow : state.getArrows()) {
            // the arrow flies at its exact angle, but the picture snaps to 16 angles so the pixels stay crisp
            double angle = Math.round(arrow.getAngleDegrees() / 22.5) * 22.5;
            drawRotatedAt(gc, arrowImage, arrow.getX() * TILE_SIZE, arrow.getY() * TILE_SIZE, angle);
        }
    }

    /** A faint dotted line from the player to the cursor; brighter when the bow is ready. */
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
        gc.setLineDashes(4, 6);   // 4 pixels of line, 6 pixels of gap; setLineDashes() with nothing turns it off
        gc.strokeLine(fromX, fromY, toX, toY);
        gc.setLineDashes();
        // small crosshair at the cursor
        gc.strokeLine(toX - 5, toY, toX + 5, toY);
        gc.strokeLine(toX, toY - 5, toX, toY + 5);
        gc.setLineWidth(1.0);
    }

    /** Draws the floating damage numbers: red when the player is hit, yellow when an enemy is. */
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

    /** Draws a square image that faces right, centred on (centreX, centreY) and turned by angle degrees. */
    private void drawRotatedAt(GraphicsContext gc, Image image, double centreX, double centreY, double angle) {
        gc.save();                        // remember the pen's position and angle
        gc.translate(centreX, centreY);   // move the pen's origin (0, 0) to the image's centre
        gc.rotate(angle);                 // turn the pen around that point
        gc.drawImage(image, -TILE_SIZE / 2.0, -TILE_SIZE / 2.0);   // draw centred on the new origin
        gc.restore();                     // put the pen back so later drawing isn't rotated
    }

    /**
     * Draws every square of the map. A nested loop visits each square, works out its
     * position in pixels (column x 32, row x 32) and draws the right image for its tile number.
     */
    private void drawMap(GraphicsContext gc, GameMap map, long now) {
        for (int row = 0; row < map.getRows(); row++) {
            for (int col = 0; col < map.getCols(); col++) {
                double x = col * TILE_SIZE;   // left edge of this square, in pixels
                double y = row * TILE_SIZE;   // top edge of this square, in pixels
                int tile = map.getTile(row, col);

                if (Tile.isWall(tile)) {
                    drawWall(gc, map, row, col, x, y, now);
                } else if (tile == Tile.DOOR) {
                    gc.drawImage(doorImage, x, y);
                } else if (tile == Tile.OPEN_DOOR) {
                    gc.drawImage(doorOpenImage, x, y);
                } else if (tile == Tile.DART_TRAP) {
                    // drawn by drawTraps, which knows which way it faces and whether it's about to fire
                } else {
                    gc.drawImage(floorImage, x, y);   // chests are drawn on top of this by drawChests
                    if (row > 0 && Tile.isWall(map.getTile(row - 1, col))) {
                        // shadow at the foot of the wall above
                        gc.setFill(WALL_SHADOW);
                        gc.fillRect(x, y, TILE_SIZE, 6);
                    }
                    if (tile == Tile.KEY) {
                        gc.drawImage(keyImage, x, y);   // transparent background, so the floor shows through
                    }
                    if (tile == Tile.MERCHANT) {
                        gc.drawImage(merchantImage, x, y);   // transparent background, so the floor shows through
                    }
                }
            }
        }
    }

    /**
     * A wall with open floor directly below it shows its brick front (the "face").
     * Every other wall is the dark rock on top, with a lit rim on any edge next to open floor.
     */
    private void drawWall(GraphicsContext gc, GameMap map, int row, int col, double x, double y, long now) {
        if (isOpen(map, row + 1, col)) {
            gc.drawImage(wallFaceFor(row, col), x, y);
            if (map.getTile(row, col) == Tile.WALL_TORCH) {
                // each torch starts its flicker at a different point so they don't move in step
                int frame = (int) ((now / TORCH_FRAME_NANOS + row + col) % TORCH_FRAMES);
                gc.drawImage(torchSheet, frame * TILE_SIZE, 0, TILE_SIZE, TILE_SIZE, x, y, TILE_SIZE, TILE_SIZE);
            }
            return;
        }

        // not a face: dark rock, with a 3-pixel lit rim along each side that touches open floor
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
        // small corner pieces where the rock meets a room diagonally
        if (isOpen(map, row - 1, col - 1)) {
            gc.fillRect(x, y, rim, rim);
        }
        if (isOpen(map, row - 1, col + 1)) {
            gc.fillRect(x + TILE_SIZE - rim, y, rim, rim);
        }
    }

    /** Picks plain, cracked or mossy bricks. The same square always gets the same choice. */
    private Image wallFaceFor(int row, int col) {
        // turn the square's position into a number from 0 to 9 (% 10 keeps the last digit).
        // No randomness, so a wall never changes look between frames:
        // 0-5 plain (60%), 6-7 cracked (20%), 8-9 mossy (20%)
        int pick = (row * 7 + col * 3) % 10;
        if (pick < 6) {
            return wallFaceImage;
        } else if (pick < 8) {
            return wallFaceCrackedImage;
        } else {
            return wallFaceMossyImage;
        }
    }

    /** True if this square is open space (floor, chest, key...) rather than part of a wall. */
    private boolean isOpen(GameMap map, int row, int col) {
        if (!map.isInBounds(row, col)) {
            return false;
        }
        int tile = map.getTile(row, col);
        return !Tile.isWall(tile) && tile != Tile.DART_TRAP && tile != Tile.DOOR && tile != Tile.OPEN_DOOR;
    }

    /**
     * Draws every chest. Each chest opens (frames 0 -> 1 -> 2) when the player is next to it,
     * twinkles (2 <-> 3) while they stay close, and closes again when they walk away.
     */
    private void drawChests(GraphicsContext gc, GameState state, double deltaSeconds, long now) {
        GameMap map = state.getMap();
        Player player = state.getPlayer();
        double frameChange = CHEST_FPS * deltaSeconds;

        for (int row = 0; row < map.getRows(); row++) {
            for (int col = 0; col < map.getCols(); col++) {
                if (map.getTile(row, col) != Tile.CHEST) {
                    continue;
                }
                // a unique number for this square (like a seat number: row x width + column)
                int key = row * map.getCols() + col;
                // near = within 1 square across AND within 1 square up/down (so diagonals count)
                boolean playerNear = Math.abs(row - player.getRow()) <= CHEST_OPEN_DISTANCE
                        && Math.abs(col - player.getCol()) <= CHEST_OPEN_DISTANCE;

                // look up how open this chest was last frame (0.0 if we've never seen it),
                // then open it a little more or close it a little more
                double openness = chestOpenness.getOrDefault(key, 0.0);
                if (playerNear) {
                    openness = Math.min(CHEST_OPEN_FRAME, openness + frameChange);
                } else {
                    openness = Math.max(0, openness - frameChange);
                }
                chestOpenness.put(key, openness);

                int frame;
                if (openness >= CHEST_OPEN_FRAME) {
                    frame = (now / CHEST_SPARKLE_NANOS) % 2 == 0 ? 2 : 3;   // fully open: twinkle
                } else {
                    frame = (int) openness;                                  // opening or closing
                }

                gc.drawImage(chestSheet,
                        frame * chestFrameSize, 0, chestFrameSize, chestFrameSize,
                        col * TILE_SIZE, row * TILE_SIZE, TILE_SIZE, TILE_SIZE);
            }
        }
    }

    /** Draws each dart shooter, glowing if it is about to fire, turned to face the way it shoots. */
    private void drawTraps(GraphicsContext gc, GameState state) {
        for (DartTrap trap : state.getTraps()) {
            Image image = trap.isWarning() ? dartTrapWarningImage : dartTrapImage;
            drawRotated(gc, image, trap.getCol() * TILE_SIZE, trap.getRow() * TILE_SIZE, trap.getDirection());
        }
    }

    private void drawNests(GraphicsContext gc, GameState state) {
        int columns = (int) ratNestSheet.getWidth() / TILE_SIZE;   // 2 frames across the sheet
        for (RatNest nest : state.getNests()) {
            int frame = 0;
            if (nest.isWarning()) {
                // progress 0..1 through the warning -> frames 1, 2, 3, 4 (never past 4)
                int step = (int) (nest.getWarningProgress() * NEST_GLOW_FRAMES);
                frame = 1 + Math.min(step, NEST_GLOW_FRAMES - 1);
            }
            // find the frame in the grid: % gives how far across, / gives how many rows down
            int sx = (frame % columns) * TILE_SIZE;
            int sy = (frame / columns) * TILE_SIZE;
            gc.drawImage(ratNestSheet, sx, sy, TILE_SIZE, TILE_SIZE,
                    nest.getCol() * TILE_SIZE, nest.getRow() * TILE_SIZE, TILE_SIZE, TILE_SIZE);
        }
    }

    /** Draws every dart in flight. */
    private void drawDarts(GraphicsContext gc, GameState state) {
        for (Dart dart : state.getDarts()) {
            // dart x/y are measured in squares from its centre; convert to the top-left pixel of a square-sized image
            double x = dart.getX() * TILE_SIZE - TILE_SIZE / 2.0;
            double y = dart.getY() * TILE_SIZE - TILE_SIZE / 2.0;
            drawRotated(gc, dartImage, x, y, dart.getDirection());
        }
    }

    /** Draws a square image that faces right, turned to face the given direction. */
    private void drawRotated(GraphicsContext gc, Image image, double x, double y, Direction facing) {
        double angle = switch (facing) {
            case RIGHT -> 0;
            case DOWN -> 90;     // positive angles turn clockwise on screen
            case LEFT -> 180;
            case UP -> 270;
        };
        drawRotatedAt(gc, image, x + TILE_SIZE / 2.0, y + TILE_SIZE / 2.0, angle);   // around the image's centre
    }

    /** Draws the player at their exact (sliding) position, with the walk cycle while moving. */
    private void drawPlayer(GraphicsContext gc, GameState state, long now) {
        Player player = state.getPlayer();
        double drawX = player.getX() * TILE_SIZE;   // the model glides x/y between squares
        double drawY = player.getY() * TILE_SIZE;

        // walking: cycle through the frames over time; standing still: frame 0
        // now / FRAME_TIME_NANOS counts up by 1 every frame-time; % WALK_FRAMES wraps it to 0, 1, 2, 3, 0, 1...
        int frame = player.isMoving() ? (int) ((now / FRAME_TIME_NANOS) % WALK_FRAMES) : 0;

        // find where that frame sits in the sheet
        int col;
        int row;
        if (playerSheetColumns >= WALK_FRAMES) {
            
            col = frame;
            row = playerSheetRows >= 4 ? rowFor(player.getFacing()) : 0;
        } else {
            // the frames wrap onto the next row (Piskel's 2 x 2 grid):
            // frame 0 = top left, 1 = top right, 2 = bottom left, 3 = bottom right
            col = frame % playerSheetColumns;   // remainder = how far across
            row = frame / playerSheetColumns;   // whole-number division = how many rows down
        }

        // just shot an arrow: show the bow animation instead of walking
        double bowTime = state.getBowAnimationTime();
        if (bowTime > 0) {
            // how far through the animation we are, from 0 (just fired) to almost 1 (finished)
            double progress = 1 - bowTime / GameState.BOW_ANIMATION_TIME;
            // turn that into a position in BOW_FRAME_ORDER (0 to 4), never past the last one
            int step = Math.min((int) (progress * BOW_FRAME_ORDER.length), BOW_FRAME_ORDER.length - 1);
            int bowFrame = BOW_FRAME_ORDER[step];

            // the art aims right, so mirror it for shots to the left
            drawFrame(gc, bowSheet, bowFrame, PLAYER_FRAME_SIZE, PLAYER_FRAME_SIZE, drawX, drawY, 0, 0,
                    state.isBowAimLeft());
            return;
        }

        // cut one frame out of the sheet (source x, y, w, h) and draw it scaled to a square
        // 32px frames onto 32px squares, so the art is drawn at its real size with no stretching
        gc.drawImage(playerSheet,
                col * PLAYER_FRAME_SIZE, row * PLAYER_FRAME_SIZE, PLAYER_FRAME_SIZE, PLAYER_FRAME_SIZE,
                drawX, drawY, TILE_SIZE, TILE_SIZE);
    }

    /** Sprite sheet row for each direction: down, left, right, up (the Piskel export order). */
    private int rowFor(Direction facing) {
        return switch (facing) {
            case DOWN -> 0;
            case LEFT -> 1;
            case RIGHT -> 2;
            case UP -> 3;
        };
    }

    /** The bar under the map: health, gold, keys, weapon status and the latest message. */
    private void drawHud(GraphicsContext gc, GameState state, double top, double width) {
        Player player = state.getPlayer();

        // dark background strip
        gc.setFill(Color.rgb(25, 25, 30));
        gc.fillRect(0, top, width, HUD_HEIGHT);

        // health bar: a dark red full-width bar, then a bright red bar as wide as the HP left
        double barWidth = 160;
        double hpFraction = (double) player.getHp() / player.getMaxHp();
        gc.setFill(Color.rgb(80, 20, 20));
        gc.fillRect(12, top + 12, barWidth, 14);
        gc.setFill(Color.rgb(200, 50, 50));
        gc.fillRect(12, top + 12, barWidth * hpFraction, 14);

        // numbers next to the bar
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font(14));
        gc.fillText("HP " + player.getHp() + "/" + player.getMaxHp(), 180, top + 24);
        gc.setFill(Color.GOLD);
        gc.fillText("Gold: " + player.getGold(), 280, top + 24);
        gc.setFill(Color.rgb(208, 140, 80));
        gc.fillText("Keys: " + player.getKeys(), 370, top + 24);

        // weapons: bright when ready, grey with a countdown while cooling down
        drawWeaponStatus(gc, "[j] Sword Lv" + player.getSwordLevel(), state.getSwingCooldown(), 460, top + 24);
        drawWeaponStatus(gc, "[k] Bow Lv" + player.getBowLevel(), state.getArrowCooldown(), 640, top + 24);
        // second line: whatever just happened ("You open a chest...")
        gc.setFill(Color.LIGHTGRAY);
        gc.fillText(state.getMessage(), 12, top + 48);
    }

    /** One weapon's label: bright blue when ready, grey with the seconds left while cooling down. */
    // the merchant's shop

    /** The shop panel: a dark box in the middle of the map listing both upgrades. */
    private void drawShop(GraphicsContext gc, GameState state, double width, double mapHeight) {
        Player player = state.getPlayer();

        // dim the paused game behind the panel
        gc.setGlobalAlpha(0.6);   // everything drawn now is 60% see-through
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, width, mapHeight);
        gc.setGlobalAlpha(1.0);   // back to solid

        // the panel, centred on the map
        double panelW = 460;
        double panelH = 230;
        double left = (width - panelW) / 2;
        double top = (mapHeight - panelH) / 2;
        gc.setFill(Color.rgb(30, 24, 40));
        gc.fillRect(left, top, panelW, panelH);
        gc.setStroke(Color.rgb(240, 200, 60));
        gc.setLineWidth(2);
        gc.strokeRect(left, top, panelW, panelH);

        // the merchant himself, drawn twice the size in the corner
        gc.drawImage(merchantImage, left + panelW - 84, top + 14, 64, 64);

        // title and gold
        gc.setFont(Font.font(22));
        gc.setFill(Color.rgb(240, 200, 60));
        gc.fillText("The Merchant", left + 20, top + 38);
        gc.setFont(Font.font(14));
        gc.setFill(Color.GOLD);
        gc.fillText("Your gold: " + player.getGold(), left + 20, top + 62);

        // one line per weapon
        drawShopLine(gc, "[1] Sword", player.getSwordLevel(), Shop.maxSwordLevel(),
                GameState.SWING_MIN_DAMAGE, GameState.SWING_MAX_DAMAGE, Shop.SWORD_BONUS_PER_LEVEL,
                Shop.nextCost(Shop.SWORD_COSTS, player.getSwordLevel()), player.getGold(), left + 20, top + 110);
        drawShopLine(gc, "[2] Bow", player.getBowLevel(), Shop.maxBowLevel(),
                GameState.ARROW_MIN_DAMAGE, GameState.ARROW_MAX_DAMAGE, Shop.BOW_BONUS_PER_LEVEL,
                Shop.nextCost(Shop.BOW_COSTS, player.getBowLevel()), player.getGold(), left + 20, top + 150);

        // how to use it
        gc.setFill(Color.rgb(150, 150, 165));
        gc.fillText("Press 1 or 2 to buy  -  Esc to leave", left + 20, top + panelH - 20);
    }

    /**
     * One weapon's line in the shop, e.g. "[1] Sword  Lv1  dmg 5-7  ->  7-9   30 gold".
     * The price is greyed out when the player can't afford it, and shows MAX when fully upgraded.
     */
    private void drawShopLine(GraphicsContext gc, String label, int level, int maxLevel,
                              int minDamage, int maxDamage, int bonusPerLevel,
                              int price, int gold, double x, double y) {
        int bonus = level * bonusPerLevel;   // damage added by the upgrades bought so far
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
            // gold if affordable, grey if not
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
            gc.fillText(label + String.format(" %.1fs", cooldown), x, y);   // %.1f = one decimal place, e.g. 0.3s
        }
    }
}
