package com.lewis.rpg.model;

import com.lewis.rpg.model.combat.Arrow;
import com.lewis.rpg.model.combat.Combat;
import com.lewis.rpg.model.combat.DamagePopup;
import com.lewis.rpg.model.combat.MeleeSwing;
import com.lewis.rpg.model.entity.Enemy;
import com.lewis.rpg.model.entity.Player;
import com.lewis.rpg.model.hazard.Dart;
import com.lewis.rpg.model.hazard.DartTrap;
import com.lewis.rpg.model.hazard.RatNest;
import com.lewis.rpg.model.world.Direction;
import com.lewis.rpg.model.world.GameMap;
import com.lewis.rpg.model.world.Level;
import com.lewis.rpg.model.world.Tile;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class GameState {
    private static final int CHEST_GOLD = 10;
    public static final int DART_DAMAGE = 12;

    public static final double PLAYER_SLIDE_SPEED = 5.0;
    public static final double SWING_COOLDOWN = 0.4;
    public static final double ARROW_COOLDOWN = 0.8;
    public static final int SWING_MIN_DAMAGE = 3;
    public static final int SWING_MAX_DAMAGE = 5;
    public static final int ARROW_MIN_DAMAGE = 2;
    public static final int ARROW_MAX_DAMAGE = 3;
    public static final double BOW_ANIMATION_TIME = 0.35;
    private static final double ARROW_STEP = 0.25;

    private final Level[] levels;
    private int currentLevel = 0;
    private final Player player;

    private final List<Arrow> arrows = new ArrayList<>();
    private final List<DamagePopup> popups = new ArrayList<>();
    private MeleeSwing swing = null;
    private String message = "Arrows/W/D to move, J to swing, K to shoot at the cursor.";
    private boolean shopOpen = false;

    private double swingCooldown = 0;
    private double arrowCooldown = 0;
    private double bowAnimationTime = 0;
    private boolean bowAimLeft = false;

    private boolean hasAim = false;
    private double aimX;
    private double aimY;

    private Random random = new Random();

    public GameState(GameMap map, Player player) {
        this(map, player, new ArrayList<>(), new ArrayList<>());
    }

    public GameState(GameMap map, Player player, List<DartTrap> traps) {
        this(map, player, traps, new ArrayList<>());
    }

    public GameState(GameMap map, Player player, List<DartTrap> traps, List<Enemy> enemies) {
        this(new Level[] {new Level(map, traps, enemies, player.getRow(), player.getCol())}, player);
    }

    public GameState(Level[] levels, Player player) {
        if (levels.length == 0) {
            throw new IllegalArgumentException("The game needs at least one level");
        }
        this.levels = levels;
        this.player = player;
    }

    private Level level() {
        return levels[currentLevel];
    }

    public boolean movePlayer(Direction direction) {
        player.setFacing(direction);
        int newRow = player.getRow() + direction.getRowChange();
        int newCol = player.getCol() + direction.getColChange();
        int target = getMap().isInBounds(newRow, newCol) ? getMap().getTile(newRow, newCol) : Tile.WALL;

        if (target == Tile.DOOR) {
            tryUnlockDoor(newRow, newCol);
            return false;
        }

        Enemy blocker = enemyAt(newRow, newCol);
        if (blocker != null) {
            message = "A " + blocker.getName() + " is in the way. J to swing!";
            return false;
        }

        if (target == Tile.MERCHANT) {
            openShop();
            return false;
        }

        if (!getMap().isWalkable(newRow, newCol)) {
            message = "A wall blocks your way.";
            return false;
        }

        player.moveTo(newRow, newCol);
        message = "";

        if (target == Tile.CHEST) {
            player.addGold(CHEST_GOLD);
            getMap().setTile(newRow, newCol, Tile.FLOOR);
            message = "You open a chest and find " + CHEST_GOLD + " gold!";
        } else if (target == Tile.KEY) {
            player.addKey();
            getMap().setTile(newRow, newCol, Tile.FLOOR);
            message = "You pick up a Rusty Key.";
        } else if (target == Tile.STAIRS_UP || target == Tile.STAIRS_DOWN) {
            boolean up = target == Tile.STAIRS_UP;
            if (changeLevel(currentLevel + (up ? 1 : -1))) {
                message = "You move " + (up ? "up" : "back") + " to level " + (currentLevel + 1) + ".";
            } else {
                message = "These stairs don't lead anywhere yet.";
            }
        } else if (target == Tile.CHECKPOINT) {
            level().setCheckpoint(newRow, newCol);
        }
        return true;
    }

    boolean changeLevel(int levelTo) {
        if (levelTo < 0 || levelTo >= levels.length) {
            return false;
        }
        boolean goingForward = levelTo > currentLevel;

        getDarts().clear();
        arrows.clear();
        popups.clear();
        swing = null;

        currentLevel = levelTo;

        int arriveOn = goingForward ? Tile.STAIRS_DOWN : Tile.STAIRS_UP;
        int[] stairs = getMap().findTile(arriveOn);
        if (stairs != null) {
            player.placeAt(stairs[0], stairs[1]);
        } else {
            player.placeAt(level().getCheckpointRow(), level().getCheckpointCol());
        }
        return true;
    }

    private void tryUnlockDoor(int row, int col) {
        if (player.useKey()) {
            getMap().setTile(row, col, Tile.OPEN_DOOR);
            message = "You unlock the door with the Rusty Key.";
        } else {
            message = "The door is locked. Maybe there's a key nearby.";
        }
    }

    public void setAim(double x, double y) {
        aimX = x;
        aimY = y;
        hasAim = true;
    }

    public boolean swing() {
        if (swingCooldown > 0) {
            return false;
        }
        double[] dir = aimDirection();
        double angle = Math.atan2(dir[1], dir[0]);
        double snapped = Math.round(angle / (Math.PI / 4)) * (Math.PI / 4);
        double dx = Math.cos(snapped);
        double dy = Math.sin(snapped);

        swing = new MeleeSwing(player.getCentreX() + dx * 0.9, player.getCentreY() + dy * 0.9,
                Math.toDegrees(snapped));
        swingCooldown = SWING_COOLDOWN;
        faceTowards(dx, dy);
        return true;
    }

    public boolean shootArrow() {
        if (arrowCooldown > 0) {
            return false;
        }
        double[] dir = aimDirection();
        arrows.add(new Arrow(player.getCentreX() + dir[0] * 0.4, player.getCentreY() + dir[1] * 0.4,
                dir[0], dir[1]));
        arrowCooldown = ARROW_COOLDOWN;
        faceTowards(dir[0], dir[1]);
        bowAnimationTime = BOW_ANIMATION_TIME;
        bowAimLeft = dir[0] < 0;
        return true;
    }

    private double[] aimDirection() {
        double dx = 0;
        double dy = 0;
        if (hasAim) {
            dx = aimX - player.getCentreX();
            dy = aimY - player.getCentreY();
        }
        if (dx * dx + dy * dy < 0.01) {
            dx = player.getFacing().getColChange();
            dy = player.getFacing().getRowChange();
        }
        double length = Math.sqrt(dx * dx + dy * dy);
        return new double[] {dx / length, dy / length};
    }

    private void faceTowards(double dx, double dy) {
        if (Math.abs(dx) >= Math.abs(dy)) {
            player.setFacing(dx > 0 ? Direction.RIGHT : Direction.LEFT);
        } else {
            player.setFacing(dy > 0 ? Direction.DOWN : Direction.UP);
        }
    }

    public void update(double deltaSeconds) {
        if (shopOpen) {
            return;
        }
        player.updateSlide(deltaSeconds, PLAYER_SLIDE_SPEED);
        swingCooldown = Math.max(0, swingCooldown - deltaSeconds);
        arrowCooldown = Math.max(0, arrowCooldown - deltaSeconds);
        bowAnimationTime = Math.max(0, bowAnimationTime - deltaSeconds);

        updateTrapsAndDarts(deltaSeconds);
        updateNests(deltaSeconds);
        updateSwing(deltaSeconds);
        updateArrows(deltaSeconds);

        Iterator<Enemy> enemyIterator = getEnemies().iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            enemy.update(deltaSeconds, this);
            if (enemy.isDeathFinished()) {
                enemyIterator.remove();
            }
        }

        Iterator<DamagePopup> popupIterator = popups.iterator();
        while (popupIterator.hasNext()) {
            DamagePopup popup = popupIterator.next();
            popup.update(deltaSeconds);
            if (popup.isFinished()) {
                popupIterator.remove();
            }
        }
    }

    private void updateNests(double deltaSeconds) {
        for (RatNest nest : getNests()) {
            if (nest.update(deltaSeconds, player.getRow(), player.getCol())) {
                int[] spot = freeSquareNextTo(nest.getRow(), nest.getCol());
                if (spot != null) {
                    Enemy rat = Enemy.rat(spot[0], spot[1]);
                    getEnemies().add(rat);
                    nest.addSpawned(rat);
                    message = "A rat scurries out of the nest!";
                }
            }
        }
    }

    private int[] freeSquareNextTo(int row, int col) {
        Direction[] order = {Direction.DOWN, Direction.LEFT, Direction.RIGHT, Direction.UP};
        for (Direction dir : order) {
            int r = row + dir.getRowChange();
            int c = col + dir.getColChange();
            if (isFreeForEnemy(r, c)) {
                return new int[] {r, c};
            }
        }
        return null;
    }

    private void updateTrapsAndDarts(double deltaSeconds) {
        for (DartTrap trap : getTraps()) {
            if (trap.update(deltaSeconds)) {
                Dart dart = trap.fire();
                if (!getMap().blocksDarts(dart.getRow(), dart.getCol())) {
                    getDarts().add(dart);
                }
            }
        }

        Iterator<Dart> dartIterator = getDarts().iterator();
        while (dartIterator.hasNext()) {
            Dart dart = dartIterator.next();
            boolean hitSomething = moveDart(dart, deltaSeconds);
            if (hitSomething) {
                dartIterator.remove();
            }
        }
    }

    private boolean moveDart(Dart dart, double deltaSeconds) {
        int fromRow = dart.getRow();
        int fromCol = dart.getCol();
        dart.update(deltaSeconds);
        int squaresTravelled = Math.abs(dart.getRow() - fromRow) + Math.abs(dart.getCol() - fromCol);

        Direction dir = dart.getDirection();
        for (int i = 0; i <= squaresTravelled; i++) {
            int row = fromRow + dir.getRowChange() * i;
            int col = fromCol + dir.getColChange() * i;
            if (getMap().blocksDarts(row, col)) {
                return true;
            }
            if (row == player.getRow() && col == player.getCol()) {
                damagePlayer(DART_DAMAGE, "A dart hits you");
                return true;
            }
        }
        return false;
    }

    private void updateSwing(double deltaSeconds) {
        if (swing == null) {
            return;
        }
        for (Enemy enemy : getEnemies()) {
            if (enemy.isAlive() && !swing.hasHit(enemy) && swing.getHitbox().intersects(enemy.getHurtbox())) {
                swing.markHit(enemy);
                int bonus = player.getSwordLevel() * Shop.SWORD_BONUS_PER_LEVEL;
                damageEnemy(enemy, Combat.rollDamage(SWING_MIN_DAMAGE + bonus, SWING_MAX_DAMAGE + bonus, random));
            }
        }
        swing.update(deltaSeconds);
        if (swing.isFinished()) {
            swing = null;
        }
    }

    private void updateArrows(double deltaSeconds) {
        Iterator<Arrow> arrowIterator = arrows.iterator();
        while (arrowIterator.hasNext()) {
            Arrow arrow = arrowIterator.next();
            boolean hitSomething = moveArrow(arrow, deltaSeconds);
            if (hitSomething) {
                arrowIterator.remove();
            }
        }
    }

    private boolean moveArrow(Arrow arrow, double deltaSeconds) {
        int steps = Math.max(1, (int) Math.ceil(Arrow.SPEED * deltaSeconds / ARROW_STEP));
        for (int i = 0; i < steps; i++) {
            arrow.update(deltaSeconds / steps);
            if (getMap().blocksDarts(arrow.getRow(), arrow.getCol())) {
                return true;
            }
            for (Enemy enemy : getEnemies()) {
                if (enemy.isAlive() && enemy.getHurtbox().contains(arrow.getX(), arrow.getY())) {
                    int bonus = player.getBowLevel() * Shop.BOW_BONUS_PER_LEVEL;
                    damageEnemy(enemy, Combat.rollDamage(ARROW_MIN_DAMAGE + bonus, ARROW_MAX_DAMAGE + bonus, random));
                    return true;
                }
            }
        }
        return false;
    }

    private void damageEnemy(Enemy enemy, int damage) {
        enemy.takeDamage(damage);
        enemy.flashHurt();
        popups.add(new DamagePopup(enemy.getCentreX(), enemy.getY(), "-" + damage, false));
        if (enemy.isAlive()) {
            message = "You hit the " + enemy.getName() + " for " + damage + ".";
        } else {
            player.addGold(enemy.getGoldDrop());
            message = "You defeated the " + enemy.getName() + "! +" + enemy.getGoldDrop() + " gold";
        }
    }

    public void damagePlayer(int amount, String whatHappened) {
        player.takeDamage(amount);
        popups.add(new DamagePopup(player.getCentreX(), player.getY(), "-" + amount, true));
        if (player.isAlive()) {
            message = whatHappened + "! (-" + amount + " HP)";
        } else {
            respawn();
            message = whatHappened + "... you wake up back at the checkpoint.";
        }
    }

    private void respawn() {
        player.placeAt(level().getCheckpointRow(), level().getCheckpointCol());
        player.heal(player.getMaxHp());
        arrows.clear();
        swing = null;
    }

    public Enemy enemyAt(int row, int col) {
        for (Enemy enemy : getEnemies()) {
            if (enemy.isAlive() && enemy.getRow() == row && enemy.getCol() == col) {
                return enemy;
            }
        }
        return null;
    }

    public boolean isFreeForEnemy(int row, int col) {
        boolean playerThere = player.getRow() == row && player.getCol() == col;
        return getMap().isWalkable(row, col) && !playerThere && enemyAt(row, col) == null;
    }

    public GameMap getMap() {
        return level().getMap();
    }

    public Player getPlayer() {
        return player;
    }

    void openShop() {
        shopOpen = true;
        message = "\"Welcome, traveller! Care to sharpen your weapons?\"";
    }

    public void buySwordUpgrade() {
        if (shopOpen) {
            message = Shop.buySword(player);
        }
    }

    public void buyBowUpgrade() {
        if (shopOpen) {
            message = Shop.buyBow(player);
        }
    }

    public void closeShop() {
        shopOpen = false;
        message = "\"Safe travels!\"";
    }

    public boolean isShopOpen() {
        return shopOpen;
    }

    public double getBowAnimationTime() {
        return bowAnimationTime;
    }

    public boolean isBowAimLeft() {
        return bowAimLeft;
    }

    public String getMessage() {
        return message;
    }

    public List<DartTrap> getTraps() {
        return level().getTraps();
    }

    public List<RatNest> getNests() {
        return level().getNests();
    }

    public List<Dart> getDarts() {
        return level().getDarts();
    }

    public List<Enemy> getEnemies() {
        return level().getEnemies();
    }

    public int getCurrentLevelIndex() {
        return currentLevel;
    }

    public Level getLevel(int index) {
        return levels[index];
    }

    public int getLevelCount() {
        return levels.length;
    }

    public List<Arrow> getArrows() {
        return arrows;
    }

    public List<DamagePopup> getPopups() {
        return popups;
    }

    public MeleeSwing getSwing() {
        return swing;
    }

    public boolean hasAim() {
        return hasAim;
    }

    public double getAimX() {
        return aimX;
    }

    public double getAimY() {
        return aimY;
    }

    public double getSwingCooldown() {
        return swingCooldown;
    }

    public double getArrowCooldown() {
        return arrowCooldown;
    }

    public Random getRandom() {
        return random;
    }

    public void setRandom(Random random) {
        this.random = random;
    }
}
