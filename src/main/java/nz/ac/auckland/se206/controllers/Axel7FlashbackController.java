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

public class Axel7FlashbackController extends BaseFlashbackController {
  @FXML private Pane rootPane;
  @FXML private Pane blurArea;
  @FXML private TimerController timerController;

  @FXML private ImageView flashbackImage;

  private boolean firstInit = true;

  @FXML
  public void initialize() {
    if (firstInit) {
      // Initialise the flashback with the image and text file
      initialiseFlashback("/images/axel7.jpg", "axel7.txt", "Axel-7");

      // Bind the timer object to the dynamic time string
      App.getGameData()
          .getDynamicTimeString()
          .addCallback(
              ((oldValue, newValue) -> {
                timerController.setTime(newValue);
                return true;
              }),
              true);

      firstInit = false;

      // Make it so we actually get the key events
      blurArea.setOnKeyPressed(this::handleKeyPress);
      blurArea.setFocusTraversable(true);

      List<String> lines = loadLines("/data/axel7_lines.txt");

      addChatMessage("Axel-7", lines.get(0) + " " + lines.get(1) + " " + lines.get(2));

      // Pre-load the text-to-speech messages
      TextToSpeech.load(lines.get(0));
      TextToSpeech.load(lines.get(1));
      TextToSpeech.load(lines.get(2) + " Click on my icon if you want to chat!");

      // Set up the speech and image changing schedule
      setSpeechBubbleContent(lines.get(0))
          .onComplete(
              cancelled1 -> {
                if (cancelled1) {
                  Platform.runLater(() -> {
                    loadThirdImage();
                    closeSpeechBubble();
                  });
                  return;
                }
                Platform.runLater(
                    () -> {
                      setSpeechBubbleContent(lines.get(1))
                          .onComplete(
                              cancelled2 -> {
                                if (cancelled2) {
                                  Platform.runLater(() -> {
                                    loadThirdImage();
                                    closeSpeechBubble();
                                  });
                                  return;
                                }
                                Platform.runLater(
                                    () -> {
                                      setSpeechBubbleContent(
                                              lines.get(2)
                                                  + " Click on my icon if you want to chat!")
                                          .onComplete(
                                              cancelled3 -> {
                                                Platform.runLater(this::closeSpeechBubble);
                                              });
                                      loadThirdImage();
                                    });
                              });
                      loadSecondImage();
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

  private void loadSecondImage() {
    flashbackImage.setImage(new Image(App.class.getResourceAsStream("/images/axel7-conveyer.png")));
  }

  private void loadThirdImage() {
    flashbackImage.setImage(new Image(App.class.getResourceAsStream("/images/axel7-cleaning.png")));
  }

  private void blurFlashback() {
    blurArea.setEffect(new GaussianBlur(10));
  }

  private void unblurFlashback() {
    blurArea.setEffect(null);
  }

  @Override
  protected Pane getRootPane() {
    return rootPane;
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
