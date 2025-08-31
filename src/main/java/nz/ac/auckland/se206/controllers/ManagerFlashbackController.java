package nz.ac.auckland.se206.controllers;

import java.util.List;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.speech.TextToSpeech;

public class ManagerFlashbackController extends BaseFlashbackController {
  @FXML private Pane rootPane;
  @FXML private Pane blurArea;
  @FXML private TimerController timerController;

  @FXML private ImageView flashbackImage;

  private boolean firstInit = true;

  @FXML
  public void initialize() {
    if (firstInit) {
      initialiseFlashback("/images/guy.jpg", "manager.txt", "Manager");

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

      List<String> lines = loadLines("/data/manager_lines.txt");

      addChatMessage("Manager", lines.get(0) + " " + lines.get(1));

      // Pre-load the text-to-speech messages
      TextToSpeech.load(lines.get(0));
      TextToSpeech.load(lines.get(1) + " Click on my icon if you want to chat!");

      // Setup the speech and image changing schedule
      setSpeechBubbleContent(lines.get(0))
          .onComplete(
              cancelled1 -> {
                if (cancelled1) {
                  Platform.runLater(() -> {
                    closeSpeechBubble();
                    loadNextImage();
                  });
                  return;
                }
                Platform.runLater(
                    () -> {
                      setSpeechBubbleContent(
                              lines.get(1) + " Click on my icon if you want to chat!")
                          .onComplete(
                              cancelled2 -> {
                                Platform.runLater(this::closeSpeechBubble);
                              });
                      loadNextImage();
                    });
              });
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
      returnToMainScene();
    }
  }

  private void loadNextImage() {
    final String resourcePath = "/images/factory_thing_2.png";
    flashbackImage.setImage(new Image(App.class.getResourceAsStream(resourcePath)));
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

  @Override
  protected void littleGuyClicked(MouseEvent mouseEvent) {
    showChat();
    blurFlashback();
  }

  @Override
  protected void hideChatRequest() {
    hideChat();
    unblurFlashback();
  }
}
