package nz.ac.auckland.se206;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import nz.ac.auckland.se206.controllers.Axel7FlashbackController;
import nz.ac.auckland.se206.controllers.BaseFlashbackController;
import nz.ac.auckland.se206.controllers.EnviroGuardFlashbackController;
import nz.ac.auckland.se206.controllers.ManagerFlashbackController;
import nz.ac.auckland.se206.controllers.RoomController;
import nz.ac.auckland.se206.speech.SoundEffectPlayer;
import nz.ac.auckland.se206.speech.TextToSpeech;

/**
 * This is the entry point of the JavaFX application. This class initializes and runs the JavaFX
 * application.
 */
public class App extends Application {
  private static final Map<String, Parent> rootLookup = new HashMap<>();

  private static Scene scene;
  private static GameData gameData = new GameData();
  private static SoundEffectPlayer soundEffectPlayer = new SoundEffectPlayer();

  private static boolean gameOver = false;
  private static volatile CountDownLatch awaitingLlmLatch = null;

  private static Axel7FlashbackController axel7FlashbackController;
  private static EnviroGuardFlashbackController enviroGuardFlashbackController;
  private static ManagerFlashbackController managerFlashbackController;
  private static RoomController roomController;

  /**
   * The main method that launches the JavaFX application.
   *
   * @param args the command line arguments
   */
  public static void main(final String[] args) {
    launch();
  }

  /**
   * Sets the root of the scene to the specified FXML file.
   *
   * @param fxml the name of the FXML file (without extension)
   * @throws IOException if the FXML file is not found
   */
  public static void setRoot(String fxml) throws IOException {
    if (gameOver) {
      return;
    }

    if (rootLookup.containsKey(fxml)) {
      Parent root = rootLookup.get(fxml);
      scene.setRoot(root);
      scene.setFill(Color.web("#1e293b"));
      updateMuteButton(root);
    } else {
      FXMLLoader loader = loadFxml(fxml);
      Parent root = loader.load();
      if (loader.getController() instanceof BaseFlashbackController) {
        setFlashbackController(fxml, loader.getController());
      }
      rootLookup.put(fxml, root);
      scene.setRoot(root);
      scene.setFill(Color.web("#1e293b"));
    }
  }

  private static void updateMuteButton(Parent root) {
    javafx.application.Platform.runLater(
        () -> {
          // Look up the mute container by ID
          javafx.scene.Node muteNode = root.lookup("#muteContainer");
          if (muteNode != null
              && muteNode.getUserData()
                  instanceof nz.ac.auckland.se206.controllers.MuteController) {
            ((nz.ac.auckland.se206.controllers.MuteController) muteNode.getUserData())
                .updateMuteButton();
          }
        });
  }

  private static void setFlashbackController(String fxml, BaseFlashbackController controller) {
    switch (fxml) {
      case "enviroguard_flashback":
        enviroGuardFlashbackController = (EnviroGuardFlashbackController) controller;
        break;
      case "axel7_flashback":
        axel7FlashbackController = (Axel7FlashbackController) controller;
        break;
      case "manager_flashback":
        managerFlashbackController = (ManagerFlashbackController) controller;
        break;
      default:
        // Do nothing
        break;
    }
  }

  /**
   * Loads the FXML file and returns the associated node. The method expects that the file is
   * located in "src/main/resources/fxml".
   *
   * @param fxml the name of the FXML file (without extension)
   * @return the root node of the FXML file
   * @throws IOException if the FXML file is not found
   */
  public static FXMLLoader loadFxml(final String fxml) throws IOException {
    return new FXMLLoader(App.class.getResource("/fxml/" + fxml + ".fxml"));
  }

  public static void openEnviroguardFlashback(MouseEvent event) throws IOException {
    if (gameOver) {
      return;
    }
    setRoot("enviroguard_flashback");
  }

  public static void openAxel7Flashback(MouseEvent event) throws IOException {
    if (gameOver) {
      return;
    }
    setRoot("axel7_flashback");
  }

  public static void openManagerFlashback(MouseEvent event) throws IOException {
    if (gameOver) {
      return;
    }
    setRoot("manager_flashback");
  }

  public static void forceOpenGuess() {
    // If the game is already over, do nothing
    if (gameOver) {
      return;
    }

    // Open the room scene and force guessing to start
    try {
      TextToSpeech.stopSpeaking();
      Parent cachedRoot = rootLookup.get("room");
      scene.setRoot(cachedRoot);
      scene.setFill(Color.web("#1e293b"));
      roomController.configureForcedGuess();
    } catch (Exception e) {
      throw new RuntimeException("Failed to open room scene", e);
    }
  }

  public static void endGame(String title, String verdict) {
    // If the game is already over, do nothing
    if (gameOver) {
      return;
    }

    gameData.stopTimerService();

    try {
      setRoot("game_end");
    } catch (IOException e) {
      throw new RuntimeException("Failed to load game end scene", e);
    }

    // Set the title and verdict labels
    ((Label) scene.getRoot().lookup("#verdict")).setText(verdict);
    ((Label) scene.getRoot().lookup("#result")).setText(title);

    TextToSpeech.speak(title);

    gameOver = true;
  }

  public static GameData getGameData() {
    return gameData;
  }

  public static void restartGame() {
    gameData.stopTimerService();

    // Clear all cached roots and reset game state
    rootLookup.clear();
    gameData = new GameData();
    gameOver = false;
    axel7FlashbackController = null;
    enviroGuardFlashbackController = null;
    managerFlashbackController = null;
    roomController = null;
    awaitingLlmLatch = null;

    // Re-initialize the scene with the starting root
    try {
      Parent root = createStartingRoot();
      scene.setRoot(root);
      root.requestFocus();
    } catch (IOException e) {
      throw new RuntimeException("Failed to restart game", e);
    }
  }

  /**
   * This method is invoked when the application starts. It loads and shows the "room" scene.
   *
   * @param stage the primary stage of the application
   * @throws IOException if the "src/main/resources/fxml/room.fxml" file is not found
   */
  @Override
  public void start(final Stage stage) throws IOException {
    // Load Audiowide font from resources
    java.net.URL fontUrl = App.class.getResource("/fonts/Audiowide.ttf");
    if (fontUrl != null) {
      Font.loadFont(fontUrl.toExternalForm(), 16);
    } else {
      System.err.println("Audiowide.ttf font not found at /fonts/Audiowide.ttf");
    }
    startStatic(stage);
  }

  private static void startStatic(final Stage stage) throws IOException {
    Parent root = createStartingRoot();

    scene = new Scene(root);
    scene.setFill(Color.web("#1e293b"));
    stage.setScene(scene);
    stage.show();
    root.requestFocus();

    stage.setTitle("EnviroGuard Flashback");

    // Make the stage non-resizable
    stage.setResizable(false);
  }

  private static Parent createStartingRoot() throws IOException {
    final String startRoom = "room";
    FXMLLoader loader = loadFxml(startRoom);
    Parent root = loader.load();

    // If the loaded FXML is the room, store its controller
    if (loader.getController() instanceof RoomController) {
      roomController = loader.getController();
    }
    rootLookup.put(startRoom, root);
    return root;
  }

  public static boolean haveAllChatted() {
    return axel7FlashbackController != null
        && axel7FlashbackController.hasChatted()
        && managerFlashbackController != null
        && managerFlashbackController.hasChatted()
        && enviroGuardFlashbackController != null
        && enviroGuardFlashbackController.hasChatted();
  }

  public static void startAwaitingLlmResponse() {
    // Create a countdown latch with count 1 for 1 request
    awaitingLlmLatch = new CountDownLatch(1);
  }

  public static void awaitLlmResponse() {
    if (awaitingLlmLatch != null) {
      try {
        awaitingLlmLatch.await();
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
  }

  public static void finishAwaitingLlmResponse() {
    if (awaitingLlmLatch != null) {
      awaitingLlmLatch.countDown();
      awaitingLlmLatch = null;
    }
  }

  public static RoomController getRoomController() {
    return roomController;
  }

  public static boolean getGameState() {
    return gameOver;
  }

  public static void playSoundEffect(SoundEffectPlayer.SoundEffect soundEffect) {
    soundEffectPlayer.playSoundEffect(soundEffect);
  }

  public static void stopCurrentSoundEffect() {
    soundEffectPlayer.stopCurrentSoundEffect();
  }

  public static void toggleMute() {
    soundEffectPlayer.toggleMute();
  }

  public static boolean isMuted() {
    return soundEffectPlayer.isMuted();
  }
}
