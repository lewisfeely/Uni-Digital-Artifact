package com.lewis.rpg.model;

/**
 * The hero. Inherits health, position, sliding movement and its hurtbox from Entity,
 * and adds the things only the player has: gold, keys, weapon levels and which way they are facing.
 * Add attack, defence, XP, level and an inventory here as you go.
 */
public class Player extends Entity {
    // player-only state
    private int gold;
    private int keys;
    private Direction facing = Direction.DOWN;   // starts facing the camera
    private int swordLevel = 0;                  // upgrades bought from the merchant (0 = none)
    private int bowLevel = 0;

    public Player(String name, int row, int col) {
        super(name, 30, row, col);
        this.gold = 0;
        this.keys = 0;
    }

    public void addGold(int amount) {
        gold += amount;
    }

    public int getGold() {
        return gold;
    }

    public boolean spendGold(int amount) {
        if (gold >= amount) {
            gold -= amount;
            return true;
        }
        return false;
    }


    public void upgradeSword() {
        swordLevel++;
    }

    public void upgradeBow() {
        bowLevel++;
    }

    public int getSwordLevel() {
        return swordLevel;
    }

    public int getBowLevel() {
        return bowLevel;
    }

    public void addKey() {
        keys++;
    }

    public boolean useKey() {
        if (keys > 0) {
            keys--;
            return true;
        }
        return false;
    }

    public int getKeys() {
        return keys;
    }

    public Direction getFacing() {
        return facing;
    }

    public void setFacing(Direction facing) {
        this.facing = facing;
    }
}
