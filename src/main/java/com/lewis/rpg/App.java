package com.lewis.rpg;

import com.lewis.rpg.model.GameState;
import com.lewis.rpg.model.world.Direction;
import com.lewis.rpg.util.LevelLoader;
import com.lewis.rpg.view.GameRenderer;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

public class App extends Application {

    private static final String[] LEVEL_FILES = {
            "/levels/level1.txt",
            "/levels/level2.txt",
            "/levels/level3.txt"
    };

    private GameState state;
    private final GameRenderer renderer = new GameRenderer();

    private final List<Direction> heldDirections = new ArrayList<>();

    @Override
    public void start(Stage stage) {
        state = LevelLoader.loadGame(LEVEL_FILES);

        int width = state.getMap().getCols() * GameRenderer.TILE_SIZE;
        int height = state.getMap().getRows() * GameRenderer.TILE_SIZE + GameRenderer.HUD_HEIGHT;

        Canvas canvas = new Canvas(width, height);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        Scene scene = new Scene(new StackPane(canvas));

        scene.setOnKeyPressed(event -> {
            KeyCode code = event.getCode();
            if (state.isShopOpen()) {
                switch (code) {
                    case DIGIT1, NUMPAD1 -> state.buySwordUpgrade();
                    case DIGIT2, NUMPAD2 -> state.buyBowUpgrade();
                    case ESCAPE -> state.closeShop();
                    default -> { }
                }
                return;
            }
            switch (code) {
                case J -> state.swing();
                case K -> state.shootArrow();
                default -> {
                    Direction direction = toDirection(code);
                    if (direction != null && !heldDirections.contains(direction)) {
                        heldDirections.add(direction);
                        if (!state.getPlayer().isMoving()) {
                            state.movePlayer(direction);
                        }
                    }
                }
            }
        });
        scene.setOnMouseMoved(event -> state.setAim(
                event.getX() / GameRenderer.TILE_SIZE, event.getY() / GameRenderer.TILE_SIZE));
        scene.setOnMouseDragged(event -> state.setAim(
                event.getX() / GameRenderer.TILE_SIZE, event.getY() / GameRenderer.TILE_SIZE));
        scene.setOnKeyReleased(event -> {
            Direction direction = toDirection(event.getCode());
            if (direction != null) {
                heldDirections.remove(direction);
            }
        });
        stage.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
            if (!isFocused) {
                heldDirections.clear();
            }
        });

        new AnimationTimer() {
            private long lastNow = -1;

            @Override
            public void handle(long now) {
                double deltaSeconds = lastNow < 0 ? 0 : Math.min((now - lastNow) / 1_000_000_000.0, 0.1);
                lastNow = now;
                state.update(deltaSeconds);

                if (state.isShopOpen()) {
                    heldDirections.clear();
                } else if (!heldDirections.isEmpty() && !state.getPlayer().isMoving()) {
                    state.movePlayer(heldDirections.get(heldDirections.size() - 1));
                }
                renderer.render(gc, state, now);
            }
        }.start();

        stage.setTitle("Dungeon RPG");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();
    }

    private Direction toDirection(KeyCode code) {
        return switch (code) {
            case UP, W -> Direction.UP;
            case DOWN, S -> Direction.DOWN;
            case LEFT, A -> Direction.LEFT;
            case RIGHT, D -> Direction.RIGHT;
            default -> null;
        };
    }

    public static void main(String[] args) {
        launch(args);
    }
}
