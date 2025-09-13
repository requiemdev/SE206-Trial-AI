package nz.ac.auckland.se206.controllers;

import java.io.IOException;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import nz.ac.auckland.se206.App;

/**
 * Controller class for the room view. Handles user interactions within the room where the user can
 * chat with customers and guess their profession.
 */
public class RoomController {
  @FXML private Pane root;
  @FXML private Rectangle rectManager;
  @FXML private Rectangle rectControlPanel;
  @FXML private Rectangle rectRobot;
  @FXML private TimerController timerController;
  @FXML private StackPane popup;

  @FXML private Pane guessPopup;
  @FXML private Label haveNotChattedLabel;
  @FXML private Button guessYesButton;
  @FXML private Button guessNoButton;

  private boolean isFirstTimeInit = true;
  private boolean escapedInstructions = false;
  private boolean isGuessing = false;

  /**
   * Initializes the room view. If it's the first time initialization, it will provide instructions
   * via text-to-speech.
   */
  @FXML
  public void initialize() {
    if (isFirstTimeInit) {
      App.getGameData()
          .getDynamicTimeString()
          .addCallback(
              ((oldValue, newValue) -> {
                timerController.setTime(newValue);
                return true;
              }),
              true);

      isFirstTimeInit = true;

      root.setFocusTraversable(true);
      root.setOnKeyPressed(this::onKeyPressed);
      guessPopup.setVisible(false);
    }
  }

  public void configureForcedGuess() {
    popup.setVisible(false);
    guessPopup.setVisible(true);
    isGuessing = true;
  }

  /**
   * Handles the key pressed event.
   *
   * @param event the key event
   */
  @FXML
  public void onKeyPressed(KeyEvent event) {
    if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.ESCAPE) {
      if (!escapedInstructions) {
        popup.setVisible(false);
        escapedInstructions = true;
      }

      if (isGuessing && !App.getGameData().mustGuess()) {
        guessPopup.setVisible(false);
        isGuessing = false;
      }
    }
  }

  /**
   * Handles the key released event.
   *
   * @param event the key event
   */
  @FXML
  public void onKeyReleased(KeyEvent event) {
    System.out.println("Key " + event.getCode() + " released");
  }

  /**
   * Handles mouse clicks on rectangles representing people in the room.
   *
   * @param event the mouse event triggered by clicking a rectangle
   * @throws IOException if there is an I/O error
   */
  @FXML
  private void handleRectangleClick(MouseEvent event) throws IOException {
    if (!escapedInstructions || isGuessing) {
      return;
    }
    Rectangle clickedRectangle = (Rectangle) event.getSource();
    // context.handleRectangleClick(event, clickedRectangle.getId());
    if (clickedRectangle.getId().equals("rectControlPanel")) {
      App.openEnviroguardFlashback(event);
    } else if (clickedRectangle.getId().equals("rectRobot")) {
      App.openAxel7Flashback(event);
    } else if (clickedRectangle.getId().equals("rectManager")) {
      App.openManagerFlashback(event);
    }
  }

  @FXML
  private void openGuessPopup(MouseEvent event) {
    if (!escapedInstructions || isGuessing) {
      return;
    }

    if (!App.haveAllChatted()) {
      guessNoButton.setDisable(true);
      guessYesButton.setDisable(true);
      haveNotChattedLabel.setVisible(true);
    } else {
      guessNoButton.setDisable(false);
      guessYesButton.setDisable(false);
      haveNotChattedLabel.setVisible(false);
    }

    popup.setVisible(false);
    guessPopup.setVisible(true);
    isGuessing = true;
  }

  @FXML
  private void guessWrong(MouseEvent event) {
    App.endGame("You guessed wrong!");
  }

  @FXML
  private void guessRight(MouseEvent event) {
    App.endGame("You guessed right!");
  }
}
