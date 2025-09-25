package nz.ac.auckland.se206.controllers;

import javafx.fxml.FXML;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import nz.ac.auckland.se206.App;

public class GameEndController {
  @FXML
  private Pane mainPane;

  @FXML
  public void initialize() {

  }

  @FXML
  private void handleKeyPress(KeyEvent event) {

  }

  @FXML
  private void restartGame() {
    App.restartGame();
  }
}
