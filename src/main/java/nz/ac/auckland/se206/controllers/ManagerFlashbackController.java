package nz.ac.auckland.se206.controllers;

import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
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
import javafx.scene.shape.Path;
import javafx.scene.shape.Polygon;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.speech.SoundEffectPlayer.SoundEffect;
import nz.ac.auckland.se206.speech.TextToSpeech;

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
        App.playSoundEffect(SoundEffect.BUTTON_PRESS);
        closePopup();
      } else {
        App.playSoundEffect(SoundEffect.BUTTON_PRESS);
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

    playPageFlipSound();

    leaveButton.setDisable(true);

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

    // Create close button for the book popup
    Button closeButton = new Button("✖");
    closeButton.getStyleClass().add("close-button");
    closeButton.setOnAction(
        event -> {
          closePopup();
          App.playSoundEffect(SoundEffect.BUTTON_PRESS);
          // Remove the button after closing
          textPopup.getChildren().remove(closeButton);
        });

    // Position at top-right of the book
    closeButton.setLayoutX(textPopup.getPrefWidth() - 210);
    closeButton.setLayoutY(145);
    closeButton.setStyle(
        "-fx-font-size: 30px; -fx-background-color: transparent; -fx-border-width: 0;");
    // Add to the textPopup (the book)
    textPopup.getChildren().add(closeButton);
    closeButton.toFront(); // Ensure it's on top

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
    // Go to previous page if not on first page
    if (popupPage > 1) {
      popupPage--;
      popupTextField.setText(bookLines.get(popupPage));
      playPageFlipSound();
      updateButtonVisibility();
    }
    // Refocus popup to capture key events
    textPopup.requestFocus();
  }

  @FXML
  public void handleBookNextButton() {
    // Go to next page if not on last page
    if (popupPage < bookLines.size() - 1) {
      popupPage++;
      popupTextField.setText(bookLines.get(popupPage));
      updateButtonVisibility();
      playPageFlipSound();
    }
    // Refocus popup to capture key events
    textPopup.requestFocus();
  }

  private void updateButtonVisibility() {
    leftPageButton.setVisible(popupPage > 1);

    rightPageButton.setVisible(popupPage < bookLines.size() - 1);
  }

  private void playPageFlipSound() {
    App.playSoundEffect(SoundEffect.PAGE_FLIP);
  }

  private void closePopup() {
    textPopup.setVisible(false);
    this.unblurFlashback();
    leaveButton.setDisable(false);
    blurArea.requestFocus();
    inPopup = false;
  }

  @Override
  protected void littleGuyClicked(MouseEvent mouseEvent) {
    if (isFlashbackOngoing() || inPopup) {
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
  protected void hideChatRequest() {
    hideChat();
    unblurFlashback();
  }

  @Override
  protected void flashbackEnd() {
    flashbackImage.setVisible(false);
    blurArea.setVisible(true);
    blurArea.requestFocus();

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
  protected TextToSpeech.TtsWaiter setSpeechBubbleContent(String content) {
    // Close any existing speech bubble
    closeSpeechBubble();

    // Create the speech bubble
    currentSpeechBubble = new Label(content);

    // Setup the look and layout of the speech bubble
    currentSpeechBubble.setStyle(
        "-fx-background-color: #23272e; "
            + "-fx-text-fill: #e0e7ef; "
            + "-fx-font-size: 16px; "
            + "-fx-padding: 14px 18px; "
            + "-fx-background-radius: 16px; "
            + "-fx-border-radius: 16px; "
            + "-fx-border-color: #a855f7; "
            + "-fx-border-width: 2px; "
            + "-fx-effect: dropshadow(gaussian, #a855f7, 16, 0.5, 0, 0);");
    currentSpeechBubble.setWrapText(true);

    if (interacted) {
      currentSpeechBubble.setMaxWidth(150.0);
    } else {
      currentSpeechBubble.setMaxWidth(240.0);
    }

    // Add it to the root pane
    getRootPane().getChildren().add(currentSpeechBubble);
    currentSpeechBubble.toFront();
    currentSpeechBubble.setVisible(false);

    // Once the text size is computed, we can position it
    Runnable runAfterSizeComputer =
        () -> {
          double computedWidth = currentSpeechBubble.getWidth();
          double computedHeight = currentSpeechBubble.getHeight();

          if (interacted) {
            currentSpeechBubble.setLayoutX(characterAnchorX - computedWidth / 3.0 - 30);
          } else {
            currentSpeechBubble.setLayoutX(characterAnchorX - computedWidth / 2.0 - 50);
          }

          currentSpeechBubble.setLayoutY(characterAnchorY - computedHeight - 20);

          currentSpeechBubble.setVisible(true);

          System.out.println("Positioning Info:");
          System.out.println("Character Anchor X: " + characterAnchorX);
          System.out.println("Character Anchor Y: " + characterAnchorY);
          System.out.println("Computed Width: " + computedWidth);
          System.out.println("Computed Height: " + computedHeight);
          System.out.println("Speech Bubble X: " + currentSpeechBubble.getLayoutX());
          System.out.println("Speech Bubble Y: " + currentSpeechBubble.getLayoutY());
        };

    // Add listeners to the width and height properties of the speech bubble
    // So that we can position it correctly once the size is computed
    currentSpeechBubble
        .heightProperty()
        .addListener(
            (observable, oldValue, newValue) -> {
              // It may run twice but oh well
              Platform.runLater(runAfterSizeComputer);
            });

    currentSpeechBubble
        .widthProperty()
        .addListener(
            (observable, oldValue, newValue) -> {
              Platform.runLater(runAfterSizeComputer);
            });

    // Then, speak the content
    return speak(content, 3.0);
  }
}
