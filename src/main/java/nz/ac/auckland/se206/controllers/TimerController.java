package nz.ac.auckland.se206.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Label;

public class TimerController {
  @FXML private Label timerLabel;

  public void setTime(String time) {
    timerLabel.setText(time);
  }

  public Label getTimerLabel() {
    return timerLabel;
  }
}
