package com.lewis.rpg.model;

public class Arrow {
    /** Squares per second. */
    public static final double SPEED = 10.0;

    private double x;          // tip position across, in squares
    private double y;          // tip position down, in squares
    private final double vx;   // speed across (negative = moving left)
    private final double vy;   // speed down (negative = moving up)

    public Arrow(double x, double y, double dirX, double dirY) {
        this.x = x;
        this.y = y;
        this.vx = dirX * SPEED;   // scale the length-1 direction up to the real speed
        this.vy = dirY * SPEED;
    }


    public void update(double deltaSeconds) {
        x += vx * deltaSeconds;
        y += vy * deltaSeconds;
    }


    public int getRow() {
        return (int) Math.floor(y);
    }

    public int getCol() {
        return (int) Math.floor(x);
    }

    // getters used for hit checks and drawing

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getAngleDegrees() {
        return Math.toDegrees(Math.atan2(vy, vx));
    }
}
