package com.lewis.rpg.model;

/**
 * An enemy that hunts the player. Its behaviour is a small state machine:
 * at any moment it is in exactly one State, and each frame the switch in update()
 * runs the code for that state, which may move it to another state.
 *
 *   IDLE     -> waits until the player comes within sight
 *   CHASE    -> steps one square towards the player every stepInterval seconds
 *   WINDUP   -> next to the player: stops for windupTime seconds (the player's warning)
 *   BITE     -> an attack hitbox appears in the square it faces, for BITE_TIME seconds
 *   COOLDOWN -> rests for cooldownTime seconds, then goes back to CHASE
 *
 * Every enemy runs the same state machine; a rat and an orc only differ in their numbers
 * (health, damage, timings...), which are set by the factory methods rat() and orc().
 *
 * Extends Entity, so it already has health, position, sliding and a hurtbox.
 */
public class Enemy extends Entity {

    /** The states the enemy can be in. */
    public enum State { IDLE, CHASE, WINDUP, BITE, COOLDOWN }

    /** The kinds of enemy - the renderer uses this to pick the sprite sheet. */
    public enum Type { RAT, ORC, KNIGHT }

    /** How long the knight's death animation plays before he is removed, in seconds. */
    public static final double KNIGHT_DEATH_TIME = 2.4;

    // ---- timings, in seconds, shared by every enemy (the rest are per enemy, below) ----
    public static final double BITE_TIME = 0.15;       // how long the attack hitbox exists
    /** How long it blinks after being hit. */
    public static final double HURT_FLASH_TIME = 0.3;

    // ---- this enemy's stats (set once, in the constructor) ----
    private final int minDamage;
    private final int maxDamage;
    private final int sightRange;   // in squares, counted up/down + left/right
    private final int goldDrop;     // given to the player when it dies
    private final Type type;             // rat or orc
    private final double stepInterval;   // time between steps while chasing, in seconds
    private final double windupTime;     // warning before an attack, in seconds
    private final double cooldownTime;   // rest after an attack, in seconds
    private final String attackVerb;     // "bites" or "smashes", for the message

    // ---- what it is doing right now ----
    private State state = State.IDLE;
    private double stateTimer = 0;               // counts down inside timed states
    private Direction facing = Direction.LEFT;   // which square its bite lands in
    private boolean facingLeft = true;           // which way to draw it (art only has left/right)
    private boolean biteLanded = false;          // so one bite can only hurt once
    private double hurtFlashTime = 0;            // blink after being hit
    private double timeDead = 0;                 // seconds since it died (only the knight lingers)

    public Enemy(Type type, double windupTime, double stepInterval, double cooldownTime, String attackVerb,
                 String name, int maxHp, int row, int col,
                 int minDamage, int maxDamage, int sightRange, int goldDrop) {
        super(name, maxHp, row, col);   // Entity handles name, health and position
        this.minDamage = minDamage;
        this.maxDamage = maxDamage;
        this.sightRange = sightRange;
        this.goldDrop = goldDrop;
        this.attackVerb = attackVerb;
        this.type = type;
        this.windupTime = windupTime;
        this.stepInterval = stepInterval;
        this.cooldownTime = cooldownTime;
    }

    /**
     * The rat: weak, quick to anger, worth a little gold.
     * A "factory method" - a named shortcut so LevelLoader can write Enemy.rat(row, col)
     * instead of remembering the order of all the numbers.
     */
    public static Enemy rat(int row, int col) {
        return new Enemy(Type.RAT,
                0.4,         // windup: warning before a bite
                0.35,        // step interval: time between steps while chasing
                0.6,         // cooldown: rest after a bite
                "bites",     // attack verb, for the message
                "Rat", 6,    // name, max HP
                row, col,    // where it starts
                1, 3,        // damage (min, max)
                15,           // sight range
                5);          // gold
    }

    /** The orc: slow, tough, telegraphs a big hammer smash, worth lots of gold. */
    public static Enemy orc(int row, int col) {
        return new Enemy(Type.ORC,
                0.7,         // windup (rat: 0.4) - longer warning, matching the big swing
                0.35,        // step interval (rat: 0.35) - slower
                0.3,         // cooldown (rat: 0.6)
                "smashes",   // attack verb, for the message
                "Orc", 50,   // name, max HP
                row, col,    // where it starts
                10, 15,        // damage (min, max)
                15,           // sight range
                20);         // gold
    }

    /**
     * The knight: the boss. Drawn at 64x64 so he towers over everything else, with a
     * hurtbox and sword reach to match. Tough, hits hard, and pays out a fortune.
     */
    public static Enemy knight(int row, int col) {
        return new Enemy(Type.KNIGHT,
                0.6,         // windup: he raises his sword before every slash
                0.45,        // step interval: heavy armour, a steady march
                0.8,         // cooldown: recovers after each slash
                "slashes",   // attack verb, for the message
                "Knight", 120,   // name, max HP
                row, col,    // where he starts
                12, 18,      // damage (min, max)
                30,          // sight range
                100);        // gold
    }

    /** Runs one frame of the enemy's behaviour. Called by GameState.update() for every enemy. */
    void update(double deltaSeconds, GameState game) {
        // ---- dead: do nothing except count up while the death animation plays ----
        if (!isAlive()) {
            timeDead += deltaSeconds;
            return;
        }

        // ---- every frame, whatever the state: glide towards its square, count down the blink ----
        updateSlide(deltaSeconds, glideSpeed());
        if (hurtFlashTime > 0) {
            hurtFlashTime = Math.max(0, hurtFlashTime - deltaSeconds);
        }

        // ---- how far away is the player? (squares up/down + squares left/right) ----
        Player player = game.getPlayer();
        int distance = Math.abs(getRow() - player.getRow()) + Math.abs(getCol() - player.getCol());

        // ---- the state machine ----
        switch (state) {
            case IDLE -> {
                // wake up once the player is close enough
                if (distance <= sightRange) {
                    state = State.CHASE;
                    stateTimer = 0;
                }
            }
            case CHASE -> {
                if (distance > sightRange + 2) {
                    state = State.IDLE;                 // lost interest
                } else if (distance == 1 && !isMoving()) {
                    // right next to the player: turn to face them and start the warning
                    setFacing(directionTowards(player));
                    state = State.WINDUP;
                    stateTimer = windupTime;
                } else {
                    // otherwise take a step towards the player every stepInterval seconds
                    stateTimer -= deltaSeconds;
                    if (stateTimer <= 0 && !isMoving()) {
                        stepTowards(player, game);
                        stateTimer = stepInterval;
                    }
                }
            }
            case WINDUP -> {
                // stand still and flash until the timer runs out, then bite
                stateTimer -= deltaSeconds;
                if (stateTimer <= 0) {
                    state = State.BITE;
                    stateTimer = BITE_TIME;
                    biteLanded = false;
                }
            }
            case BITE -> {
                // while the bite lasts, hurt the player once if their hurtbox overlaps the bite
                if (!biteLanded && getBiteHitbox().intersects(player.getHurtbox())) {
                    biteLanded = true;
                    int damage = Combat.rollDamage(minDamage, maxDamage, game.getRandom());
                    game.damagePlayer(damage, "The " + getName() + " " + attackVerb + " you");
                }
                stateTimer -= deltaSeconds;
                if (stateTimer <= 0) {
                    state = State.COOLDOWN;
                    stateTimer = cooldownTime;
                }
            }
            case COOLDOWN -> {
                // rest, then start chasing again
                stateTimer -= deltaSeconds;
                if (stateTimer <= 0) {
                    state = State.CHASE;
                    stateTimer = 0;
                }
            }
        }
    }

    /**
     * Moves one square towards the player, trying the longer gap first. Waits if both ways are blocked.
     * Example: player 4 squares right and 1 square down -> try RIGHT first, then DOWN.
     */
    private void stepTowards(Player player, GameState game) {
        // how far away the player is on each axis (positive = right / down)
        int rowGap = player.getRow() - getRow();
        int colGap = player.getCol() - getCol();
        Direction across = colGap > 0 ? Direction.RIGHT : Direction.LEFT;
        Direction upDown = rowGap > 0 ? Direction.DOWN : Direction.UP;

        // try the axis with the bigger gap first
        Direction first = Math.abs(colGap) >= Math.abs(rowGap) ? across : upDown;
        Direction second = first == across ? upDown : across;

        for (Direction dir : new Direction[] {first, second}) {
            // skip an axis where the gap is already 0 (moving that way would go further away)
            boolean worthTrying = (dir == across && colGap != 0) || (dir == upDown && rowGap != 0);
            int newRow = getRow() + dir.getRowChange();
            int newCol = getCol() + dir.getColChange();
            if (worthTrying && game.isFreeForEnemy(newRow, newCol)) {
                moveTo(newRow, newCol);
                setFacing(dir);
                return;
            }
        }
        // both ways blocked: stay put and try again next step
    }

    /** The one of the 4 directions that points most directly at the player. */
    private Direction directionTowards(Player player) {
        int rowGap = player.getRow() - getRow();
        int colGap = player.getCol() - getCol();
        if (Math.abs(colGap) >= Math.abs(rowGap)) {
            return colGap > 0 ? Direction.RIGHT : Direction.LEFT;
        }
        return rowGap > 0 ? Direction.DOWN : Direction.UP;
    }

    /**
     * Turns the enemy. Up and down don't change facingLeft, so the sprite
     * keeps whichever left/right way it was last drawn.
     */
    private void setFacing(Direction dir) {
        facing = dir;
        if (dir == Direction.LEFT) {
            facingLeft = true;
        } else if (dir == Direction.RIGHT) {
            facingLeft = false;
        }
    }

    /** The square in front of the enemy, shrunk slightly (0.1 in from each side), where its bite lands. */
    public Hitbox getBiteHitbox() {
        if (type == Type.KNIGHT) {
            // his sword has a long reach: the square in front, plus a bit more on every side
            return new Hitbox(getCol() + facing.getColChange() - 0.2,
                    getRow() + facing.getRowChange() - 0.2, 1.4, 1.4);
        }
        return new Hitbox(getCol() + facing.getColChange() + 0.1,
                getRow() + facing.getRowChange() + 0.1, 0.8, 0.8);
    }

    /**
     * Where this enemy can be hit. Rats and orcs use the normal one-square hurtbox from Entity;
     * the knight is drawn much taller than his square, so his reaches up to cover his whole body
     * (arrows aimed at his head should hit him).
     */
    @Override
    public Hitbox getHurtbox() {
        if (type == Type.KNIGHT) {
            return new Hitbox(getX() + 0.05, getY() - 0.7, 0.9, 1.65);
        }
        return super.getHurtbox();   // the normal one, from Entity
    }

    /** Called by GameState when this enemy takes a hit, to start the blink. */
    void flashHurt() {
        hurtFlashTime = HURT_FLASH_TIME;
    }

    // ---- getters used by GameState and the renderer ----

    public State getState() {
        return state;
    }

    /**
     * How fast this enemy glides between squares, in squares per second.
     *
     * Every enemy glides at exactly 1 / stepInterval: one square takes its whole step interval,
     * so the glide finishes just as its next step is due and it moves without stopping.
     * Faster enemies (a shorter stepInterval) glide faster, so each one keeps its own pace -
     * e.g. a rat or orc stepping every 0.35 s glides at about 2.9 squares per second,
     * the knight stepping every 0.45 s at about 2.2.
     */
    private double glideSpeed() {
        return 1.0 / stepInterval;
    }

    public boolean isBiting() {
        return state == State.BITE;
    }

    /**
     * True while this enemy is protected and can't be hurt. Only the knight guards: his shield
     * blocks every hit while he is standing (IDLE) or marching towards you (CHASE). The moment he
     * commits to an attack - raising his sword (WINDUP), swinging (BITE) or recovering (COOLDOWN) -
     * his guard is open and he can be hit. Rats and orcs never guard.
     */
    public boolean isGuarding() {
        return type == Type.KNIGHT && (state == State.IDLE || state == State.CHASE);
    }

    /** Which way to draw the sprite: rats only have left/right art, so up/down keep the last one. */
    public boolean isFacingLeft() {
        return facingLeft;
    }

    public double getHurtFlashTime() {
        return hurtFlashTime;
    }

    public int getGoldDrop() {
        return goldDrop;
    }

    public Type getType() {
        return type;
    }

    /** Seconds between steps while chasing. The knight's walk animation is timed from this. */
    /**
     * How long this enemy stays on screen after dying. Only the knight has a death animation;
     * rats and orcs return 0, so they disappear the moment they die, as before.
     */
    public double getDeathAnimationTime() {
        return type == Type.KNIGHT ? KNIGHT_DEATH_TIME : 0;
    }

    /** True once a dead enemy's death animation has finished, so GameState can remove it. */
    public boolean isDeathFinished() {
        return !isAlive() && timeDead >= getDeathAnimationTime();
    }

    /** Seconds since this enemy died. The renderer picks the knight's death frame from this. */
    public double getTimeDead() {
        return timeDead;
    }

    public double getStepInterval() {
        return stepInterval;
    }

    public double getWindupTime() {
        return windupTime;
    }

    /** Seconds left in the current timed state (it counts down). The orc's art uses it during WINDUP. */
    public double getStateTimer() {
        return stateTimer;
    }
}
