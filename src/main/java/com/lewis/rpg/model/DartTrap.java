package com.lewis.rpg.model;


public class DartTrap {
    /** How long before each shot the trap shows its warning glow. */
    public static final double WARNING_TIME = 0.4;

    // fixed settings
    private final int row;               // the wall square the shooter sits in
    private final int col;
    private final Direction direction;   // the way it fires
    private final double fireInterval;   // seconds between shots

    // changes every frame
    private double timeUntilFire;        // counts down to the next shot

    /**
     * @param fireInterval seconds between shots
     * @param firstShotDelay seconds before the very first shot - use different
     *                       values to make several traps fire in a pattern
     */
    public DartTrap(int row, int col, Direction direction, double fireInterval, double firstShotDelay) {
        this.row = row;
        this.col = col;
        this.direction = direction;
        this.fireInterval = fireInterval;
        this.timeUntilFire = firstShotDelay;
    }


    public boolean update(double deltaSeconds) {
        timeUntilFire -= deltaSeconds;
        if (timeUntilFire <= 0) {
            timeUntilFire += fireInterval;
            return true;
        }
        return false;
    }

    /** True just before a shot, so the renderer can draw the glowing warning image. */
    public boolean isWarning() {
        return timeUntilFire <= WARNING_TIME;
    }

    /** Creates a dart in the square directly in front of the shooter. */
    public Dart fire() {
        return new Dart(row + direction.getRowChange(), col + direction.getColChange(), direction);
    }

    // getters used for drawing

    public int getRow() {
        return row;
    }

    public int getCol() {
        return col;
    }

    public Direction getDirection() {
        return direction;
    }
}
