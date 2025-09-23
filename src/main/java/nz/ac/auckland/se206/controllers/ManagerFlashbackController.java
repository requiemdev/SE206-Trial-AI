package nz.ac.auckland.se206.controllers;

import java.io.IOException;
import java.util.List;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.speech.TextToSpeech;

public class ManagerFlashbackController extends BaseFlashbackController {
  @FXML private Pane rootPane;
  @FXML private Pane blurArea;
  @FXML private TimerController timerController;

  @FXML private ImageView flashbackImage;
  @FXML private Button nextButton;
  @FXML private Rectangle rules;

  @FXML private ScrollPane textPopup;
  @FXML private Text popupTextField;
  @FXML private Label popupTitle;

  private boolean inPopup = false;
  private boolean firstInit = true;
  private String environmentalLaws;

  @FXML
  public void initialize() {
    if (firstInit) {
      List<String> lines = loadLines("/data/manager_lines.txt");

      FlashbackSequence sequence = new FlashbackSequence();
      sequence.addFrame(new FlashbackFrame("/images/factory_thing_1_cropped.png", lines.get(0)));
      sequence.addFrame(
          new FlashbackFrame(
              "/images/factory_thing_2.png",
              lines.get(1) + " Click on my icon if you want to chat!"));

      initialiseFlashback("/images/guy.jpg", "manager.txt", "Manager", sequence, nextButton);

      // Setup the timer to update properly
      App.getGameData()
          .getDynamicTimeString()
          .addCallback(
              ((oldValue, newValue) -> {
                timerController.setTime(newValue);
                return true;
              }),
              true);

      firstInit = false;

      // Make sure we actually get the key events
      blurArea.setOnKeyPressed(this::handleKeyPress);
      blurArea.setFocusTraversable(true);

      // Hide blurArea for flashback
      blurArea.setVisible(false);

      try {
        // Load the environmental laws from files
        environmentalLaws =
            new String(App.class.getResourceAsStream("/data/env_laws.txt").readAllBytes());
      } catch (IOException e) {
        throw new RuntimeException(e);
      }

      addChatMessage("Manager", lines.get(0) + " " + lines.get(1));
    }
  }

  @FXML
  public void handleKeyPress(KeyEvent keyEvent) {
    System.out.println("Key pressed: " + keyEvent.getCode());

    if (isChatOpen()) {
      handleChatKeyPress(keyEvent);
      return;
    }

    if (keyEvent.getCode() == KeyCode.ESCAPE && keyEvent.getEventType() == KeyEvent.KEY_PRESSED) {
      if (inPopup) {
        closePopup();
      } else {
        returnToMainScene();
      }
    }
  }

  @Override
  protected Pane getRootPane() {
    return rootPane;
  }

  private void blurFlashback() {
    blurArea.setEffect(new GaussianBlur(10));
  }

  private void unblurFlashback() {
    blurArea.setEffect(null);
  }

  @FXML
  public void openEnvironmentalRulesPopup() {
    if (inPopup || isChatOpen()) {
      return;
    }

    this.blurFlashback();
    textPopup.setVisible(true);
    textPopup.requestFocus();
    textPopup.setVvalue(0.0);
    inPopup = true;

    Font currentFont = popupTextField.getFont();

    popupTextField.setText(environmentalLaws);
    popupTextField.setFont(Font.font(currentFont.getFamily(), 24));
    popupTitle.setText("Environmental Laws");
  }

  public void closePopup() {
    textPopup.setVisible(false);
    this.unblurFlashback();
    inPopup = false;
  }

  @Override
  protected void littleGuyClicked(MouseEvent mouseEvent) {
    if (isFlashbackOngoing()) {
      return;
    }
    showChat();
    blurFlashback();
  }

  @Override
  protected void setImage(String imagePath) {
    flashbackImage.setImage(new Image(App.class.getResourceAsStream(imagePath)));
  }

  @Override
  protected void flashbackEnd() {
    flashbackImage.setVisible(false);
    blurArea.setVisible(true);
  }

  @Override
  protected void hideChatRequest() {
    hideChat();
    unblurFlashback();
  }
}
