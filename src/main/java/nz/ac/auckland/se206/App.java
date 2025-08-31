package nz.ac.auckland.se206;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import nz.ac.auckland.se206.controllers.RoomController;
import nz.ac.auckland.se206.speech.TextToSpeech;

/**
 * This is the entry point of the JavaFX application. This class initializes and runs the JavaFX
 * application.
 */
public class App extends Application {
  private static final Map<String, Parent> rootLookup = new HashMap<>();

  private static Scene scene;
  private static final GameData gameData = new GameData();

  private static boolean gameOver = false;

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
    } else {
      Parent root = loadFxml(fxml);
      rootLookup.put(fxml, root);
      scene.setRoot(root);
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
  public static Parent loadFxml(final String fxml) throws IOException {
    return new FXMLLoader(App.class.getResource("/fxml/" + fxml + ".fxml")).load();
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
    if (gameOver) {
      return;
    }

    try {
      TextToSpeech.stopSpeaking();
      FXMLLoader loader = new FXMLLoader(App.class.getResource("/fxml/room.fxml"));
      Parent root = loader.load();

      RoomController roomController = loader.getController();
      roomController.configureForcedGuess();

      scene.setRoot(root);
    } catch (IOException e) {
      throw new RuntimeException("Failed to open room scene", e);
    }
  }

  public static void endGame(String verdict) {
    if (gameOver) {
      return;
    }

    try {
      setRoot("game_end");
    } catch (IOException e) {
      throw new RuntimeException("Failed to load game end scene", e);
    }

    ((Label) scene.getRoot().lookup("#verdict")).setText(verdict);
    gameOver = true;
  }

  public static GameData getGameData() {
    return gameData;
  }

  /**
   * This method is invoked when the application starts. It loads and shows the "room" scene.
   *
   * @param stage the primary stage of the application
   * @throws IOException if the "src/main/resources/fxml/room.fxml" file is not found
   */
  @Override
  public void start(final Stage stage) throws IOException {
    Parent root = loadFxml("room");
    rootLookup.put("room", root);
    scene = new Scene(root);
    stage.setScene(scene);
    stage.show();
    root.requestFocus();

    stage.setTitle("EnviroGuard Flashback");

    // Make the stage non-resizable
    stage.setResizable(false);
  }
}
