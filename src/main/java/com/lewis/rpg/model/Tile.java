package com.lewis.rpg.model;


public final class Tile {

    public static final int FLOOR = 0;      // empty floor - can be walked on
    public static final int WALL = 1;       // solid wall - blocks movement, darts and arrows
    public static final int CHEST = 2;      // gives gold when walked onto, then becomes FLOOR
    public static final int DOOR = 3;       // locked - needs a key
    public static final int OPEN_DOOR = 4;  // unlocked - walkable
    public static final int KEY = 5;        // a key lying on the floor
    public static final int DART_TRAP = 6;  // shooter set into a wall - blocks like a wall
    public static final int CHECKPOINT = 7; // looks like floor; you respawn here after collapsing
    public static final int WALL_TORCH = 8; // a wall with a torch on it - behaves exactly like a wall
    public static final int STAIRS_DOWN = 9;
    public static final int STAIRS_UP = 10;
    public static final int MERCHANT = 11;  // the shopkeeper - solid; walking into him opens the shop
    public static final int RAT_NEST = 12;  // a cave mouth that sends out rats - solid (see RatNest)

    /** Private constructor: this class only holds constants, so nobody should create one. */
    private Tile() {
        // constants only - never created
    }


    public static boolean isWall(int tile) {
        return tile == WALL || tile == WALL_TORCH;
    }
}
