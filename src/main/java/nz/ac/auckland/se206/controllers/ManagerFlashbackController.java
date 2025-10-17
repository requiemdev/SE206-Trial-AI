package nz.ac.auckland.se206.controllers;

import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.AnchorPane;
import javafx.scene.layout.Pane;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import nz.ac.auckland.se206.App;

public class ManagerFlashbackController extends BaseFlashbackController {
  @FXML private Pane rootPane;
  @FXML private Pane blurArea;
  @FXML private TimerController timerController;

  @FXML private ImageView flashbackImage;
  @FXML private Button nextButton;
  @FXML private Button bookPreviousButton;
  @FXML private Button bookNextButton;

  @FXML private Path bookShape;
  @FXML private AnchorPane textPopup;
  @FXML private Text popupTextField;
  @FXML private Label popupTitle;
  @FXML private Polygon leftPageButton;
  @FXML private Polygon rightPageButton;

  private boolean inPopup = false;
  private boolean firstInit = true;
  private String environmentalLaws;
  private boolean firstTimeOpeningPopup = true;
  private static boolean SFX_ENABLED = true;

  private int popupPage = 1;
  private List<String> bookLines = new ArrayList<>();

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
      bindTimer(timerController);

      firstInit = false;

      // Make sure we actually get the key events
      blurArea.setOnKeyPressed(this::handleKeyPress);
      blurArea.setFocusTraversable(true);

      // Hide blurArea for flashback
      blurArea.setVisible(false);

      // Load the environmental laws from files
      bookLines = loadLines("/data/env_laws.txt");

      addChatMessage("Manager", lines.get(0) + " " + lines.get(1));

      setGlow(bookShape);
    }
  }

  @FXML
  public void handleKeyPress(KeyEvent keyEvent) {
    System.out.println("Key pressed: " + keyEvent.getCode());

    // Handle key presses in chats
    if (isChatOpen()) {
      handleChatKeyPress(keyEvent);
      return;
    }

    // Handle escape key to close popups or return to main scene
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

    this.setInteracted(true);
    updateButtonVisibility();

    // Only show the environmental laws in chat the first time the popup is opened
    if (firstTimeOpeningPopup) {

      App.getGameData()
          .addChatEntry(
              "Manager Memory",
              "You have opened up the manager's rule book. The environmental laws are as follows:"
                  + " \n"
                  + environmentalLaws);
      setSpeechBubbleContent("Here are the environmental laws that I have to follow!");

      openAndCloseSpeechBubble();
      firstTimeOpeningPopup = false;
    }

    // Show the popup
    this.blurFlashback();
    textPopup.setVisible(true);
    textPopup.requestFocus();
    inPopup = true;

    Font currentFont = popupTextField.getFont();

    popupTextField.setFont(Font.font(currentFont.getFamily(), 24));
    popupTitle.setText("Environmental Laws");
  }

  @FXML
  public void handleBookPreviousButton() {
    if (popupPage > 1) {
      popupPage--;
      popupTextField.setText(bookLines.get(popupPage));
      playPageFlipSound();
      updateButtonVisibility();
    }
    textPopup.requestFocus();
  }

  @FXML
  public void handleBookNextButton() {
    if (popupPage < bookLines.size() - 1) {
      popupPage++;
      popupTextField.setText(bookLines.get(popupPage));
      updateButtonVisibility();
      playPageFlipSound();
    }
    textPopup.requestFocus();
  }

  private void updateButtonVisibility() {
    leftPageButton.setVisible(popupPage > 1);

    rightPageButton.setVisible(popupPage < bookLines.size() - 1);
  }

  private void playPageFlipSound() {
    if (!SFX_ENABLED) return;
    Task<Void> task =
        new Task<>() {
          @Override
          public Void call() {
            MediaPlayer currentMediaPlayer =
                new MediaPlayer(
                    new Media(getClass().getResource("/sounds/page_flip.mp3").toExternalForm()));
            currentMediaPlayer.play();
            currentMediaPlayer.setOnEndOfMedia(
                () -> {
                  currentMediaPlayer.dispose();
                });
            return null;
          }
        };
    Thread thread = new Thread(task);
    thread.setDaemon(true);
    thread.start();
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
    Thread thread =
        new Thread(
            () -> {
              try {
                Thread.sleep(5000);
                if (!hasInteracted()) {
                  Platform.runLater(
                      () -> {
                        setSpeechBubbleContent("Try pressing the glowing book!");
                      });
                }
              } catch (InterruptedException e) {
                // do nothing
              }
            });
    thread.setDaemon(true);
    thread.start();
  }

  @Override
  protected void hideChatRequest() {
    hideChat();
    unblurFlashback();
  }
}
