package nz.ac.auckland.se206.controllers;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.text.Font;
import javafx.util.Duration;
import nz.ac.auckland.apiproxy.chat.openai.ChatCompletionRequest;
import nz.ac.auckland.apiproxy.chat.openai.ChatCompletionResult;
import nz.ac.auckland.apiproxy.chat.openai.ChatMessage;
import nz.ac.auckland.apiproxy.chat.openai.Choice;
import nz.ac.auckland.apiproxy.config.ApiProxyConfig;
import nz.ac.auckland.apiproxy.exceptions.ApiProxyException;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.prompts.PromptEngineering;
import nz.ac.auckland.se206.speech.SoundEffectPlayer.SoundEffect;
import nz.ac.auckland.se206.speech.TextToSpeech;

public abstract class BaseFlashbackController {
  protected class FlashbackFrame {
    private final String imagePath;
    private final String dialogue;

    public FlashbackFrame(String imagePath, String dialogue) {
      this.imagePath = imagePath;
      this.dialogue = dialogue;
    }

    public String getImagePath() {
      return imagePath;
    }

    public String getDialogue() {
      return dialogue;
    }
  }

  protected class FlashbackSequence {
    private final List<FlashbackFrame> frames;

    public FlashbackSequence() {
      this.frames = new ArrayList<>();
    }

    public void addFrame(FlashbackFrame frame) {
      frames.add(frame);
    }

    public List<FlashbackFrame> getFrames() {
      return frames;
    }
  }

  private static final boolean LLM_ENABLED = true;
  private static final boolean TTS_ENABLED = false;
  protected Label currentSpeechBubble = null;
  protected double characterAnchorX;
  protected double characterAnchorY;
  private ScrollPane chatScrollPane;
  private Pane chatOuterPane;
  private VBox chatInnerVbox;
  private TextField chatInputField;
  private String characterName;
  private boolean awaitingLlmResponse = false;
  private boolean chatted = false;
  protected boolean interacted = false;
  private String promptFile;
  private boolean isInitRequest = true;

  private FlashbackSequence flashbackSequence;
  private int currentFrameIndex = 0;
  private Button nextFrameButton;
  private StackPane iconContainer;

  @FXML protected Button leaveButton;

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
    currentSpeechBubble.setMaxWidth(240.0);

    // Add it to the root pane
    getRootPane().getChildren().add(currentSpeechBubble);
    currentSpeechBubble.toFront();
    if (isChatOpen()) {
      chatOuterPane.toFront();
    }
    currentSpeechBubble.setVisible(false);

    // Once the text size is computed, we can position it
    Runnable runAfterSizeComputer =
        () -> {
          double computedWidth = currentSpeechBubble.getWidth();
          double computedHeight = currentSpeechBubble.getHeight();

          currentSpeechBubble.setLayoutX(characterAnchorX - computedWidth / 2.0 - 50);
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
        .widthProperty()
        .addListener(
            (observable, oldValue, newValue) -> {
              Platform.runLater(runAfterSizeComputer);
            });

    currentSpeechBubble
        .heightProperty()
        .addListener(
            (observable, oldValue, newValue) -> {
              // It may run twice but oh well
              Platform.runLater(runAfterSizeComputer);
            });

    // Then, speak the content
    return speak(content, 3.0);
  }

  protected void closeSpeechBubble() {
    if (currentSpeechBubble != null) {
      if (!getRootPane().getChildren().remove(currentSpeechBubble)) {
        System.out.println("Failed to remove speech bubble from root pane.");
      }
      currentSpeechBubble = null;
    }
  }

  protected void initialiseFlashback(
      String imagePath,
      String promptFile,
      String characterName,
      FlashbackSequence flashbackSequence,
      Button nextFrameButton) {
    this.characterName = characterName;
    this.flashbackSequence = flashbackSequence;
    this.currentFrameIndex = 0;
    this.promptFile = promptFile;
    this.setFlashbackFrame(0);

    this.nextFrameButton = nextFrameButton;

    if (nextFrameButton != null) {
      nextFrameButton.setOnAction(
          event -> {
            App.playSoundEffect(SoundEffect.BUTTON_PRESS);
            if (currentFrameIndex == flashbackSequence.getFrames().size() - 1) {
              nextFrameButton.setDisable(true);

              playFlashbackEndAnimation(
                  () -> {
                    this.setFlashbackFrame(this.currentFrameIndex + 1);
                    playFlashbackStartAnimation(null);
                  });
            } else {
              this.setFlashbackFrame(this.currentFrameIndex + 1);
            }
          });

      nextFrameButton.setFocusTraversable(true);
      nextFrameButton.requestFocus();
    }

    Image characterIconImage = new Image(imagePath);
    ImageView characterIcon = new ImageView(characterIconImage);

    characterIcon.setFitWidth(100);
    characterIcon.setPreserveRatio(true);

    // Compute actual size of image, so we can make a border around the image by placing a rectangle
    // behind it
    double imageWidth = characterIcon.getImage().getWidth();
    double imageHeight = characterIcon.getImage().getHeight();

    double imageWidthOnScreen = characterIcon.getFitWidth();
    double imageHeightOnScreen = (imageHeight / imageWidth) * imageWidthOnScreen;

    // Create a rectangle to serve as a border
    final double borderSize = 5;
    Rectangle border =
        new Rectangle(imageWidthOnScreen + borderSize * 2, imageHeightOnScreen + borderSize * 2);
    // Match chatbox theme: dark border, rounded corners, subtle glow
    border.setFill(Color.web("#23272e"));
    border.setStroke(Color.web("#a855f7"));
    border.setStrokeWidth(2);
    border.setArcWidth(18);
    border.setArcHeight(18);
    // Optional: drop shadow for glow
    border.setEffect(new DropShadow(16, Color.web("#a855f7")));

    iconContainer = new StackPane();
    iconContainer.getChildren().addAll(border, characterIcon);

    // Position relative to bottom right corner of the target pane
    iconContainer.setLayoutX(
        getRootPane().getPrefWidth() - imageWidthOnScreen - borderSize * 2 - 20);
    iconContainer.setLayoutY(
        getRootPane().getPrefHeight() - imageHeightOnScreen - borderSize * 2 - 20);

    characterAnchorX = iconContainer.getLayoutX() + (imageWidthOnScreen + borderSize * 2.0) / 2.0;
    characterAnchorY = iconContainer.getLayoutY();

    // Make the icon container have a hand cursor when hovered
    iconContainer.setOnMouseClicked(
        event -> {
          System.out.println("Character icon clicked at: " + event.getX() + ", " + event.getY());
          App.playSoundEffect(SoundEffect.BUTTON_PRESS);
          littleGuyClicked(event);
        });

    // Add the icon container to the root pane
    getRootPane().getChildren().add(iconContainer);

    // Create chat area

    chatOuterPane = new Pane();

    // VBox -> (Title Label, ScrollPane with VBox for chat messages, TextField for input)
    VBox chatOuterVbox = new VBox();
    chatOuterVbox.setStyle(
        "-fx-background-color: #23272e; "
            + "-fx-padding: 16px; "
            + "-fx-background-radius: 18px; "
            + "-fx-border-color: transparent; "
            + "-fx-border-width: 0; "
            + "-fx-effect: dropshadow(gaussian, #a855f7, 16, 0.5, 0, 0);");
    Label chatTitle = new Label("Chat with " + characterName);
    chatTitle.setStyle(
        "-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #e0e7ef; -fx-alignment:"
            + " center;");
    chatOuterVbox.getChildren().add(chatTitle);
    chatScrollPane = new ScrollPane();
    chatScrollPane.setFitToWidth(true);
    chatScrollPane.setFitToHeight(true);
    chatInnerVbox = new VBox();
    chatInnerVbox.setStyle("-fx-background-color: transparent; -fx-padding: 5px;");
    chatScrollPane.setContent(chatInnerVbox);
    chatOuterVbox.getChildren().add(chatScrollPane);

    chatOuterPane.setLayoutX(100);
    chatOuterPane.setLayoutY(100);

    chatOuterPane.setPrefWidth(getRootPane().getPrefWidth() - 200);
    chatOuterPane.setPrefHeight(getRootPane().getPrefHeight() - 200);

    chatOuterVbox.setPrefWidth(chatOuterPane.getPrefWidth());
    chatOuterVbox.setPrefHeight(chatOuterPane.getPrefHeight());

    // Create input field in an hbox, with a small submit button to the right of the textfield
    HBox inputHbox = new HBox();

    chatInputField = new TextField();
    chatInputField.setPromptText("Type your message here...");
    chatInputField.setStyle(
        "-fx-background-color: #1e293b; "
            + "-fx-text-fill: #e0e7ef; "
            + "-fx-font-size: 20px; "
            + "-fx-border-radius: 8px; "
            + "-fx-background-radius: 8px; "
            + "-fx-prompt-text-fill: #64748b;");
    chatInputField.setOnKeyPressed(
        keyEvent -> {
          if (keyEvent.getCode() == KeyCode.ENTER) {
            sendMessage();
          }
        });
    chatInputField.setFont(Font.font(18));

    chatInputField.setPrefWidth(chatOuterVbox.getPrefWidth() - 116);

    inputHbox.getChildren().add(chatInputField);
    inputHbox.setSpacing(10);

    Button sendButton = new Button("Send");
    sendButton.getStyleClass().add("neon-primary");
    sendButton.setStyle("-fx-padding: 8px 8px; -fx-font-size: 14px;");
    sendButton.setOnAction(event -> sendMessage());
    inputHbox.getChildren().add(sendButton);

    chatOuterVbox.getChildren().add(inputHbox);

    // Make vertical scrollbar always visible
    chatScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);

    // Make chatScrollPane have most of the height
    chatScrollPane.setPrefHeight(chatOuterVbox.getPrefHeight() - 40); // 40px for the input field

    // Add close button to top right to close chat
    Button closeButton = new Button("✖");
    closeButton.getStyleClass().add("close-button");
    closeButton.setOnAction(
        event -> {
          hideChatRequest();
          App.playSoundEffect(SoundEffect.BUTTON_PRESS);
        });
    closeButton.setLayoutX(chatOuterVbox.getPrefWidth() - 40);
    closeButton.setLayoutY(5);
    closeButton.setStyle("-fx-font-size: 12px;");

    chatOuterPane.getChildren().addAll(chatOuterVbox, closeButton);

    // Hide the chat area initially
    chatOuterPane.setVisible(false);

    chatOuterPane.setFocusTraversable(true);
    chatOuterPane.setOnKeyPressed(this::handleChatKeyPress);

    chatScrollPane.setStyle(
        "-fx-background: #23272e; "
            + "-fx-background-color: #23272e; "
            + "-fx-control-inner-background: #23272e; "
            + "-fx-border-radius: 12px; "
            + "-fx-background-radius: 12px;");

    getRootPane().getChildren().add(chatOuterPane);
    playFlashbackStartAnimation(
        () -> {
          System.out.println("Flashback animation complete");
        });
  }

  private void sendMessage() {
    // Get the message from the input field
    String message = chatInputField.getText().trim();
    if (!message.isEmpty() && !awaitingLlmResponse) {
      App.playSoundEffect(SoundEffect.SEND);

      // Add the message to the chat area
      addChatMessage("You", "Player", message);
      chatInputField.clear();
      onQuestionAsked();
      sendLlmRequest(promptFile);
    }
  }

  protected void addChatMessage(String characterName, String message) {
    addChatMessage(characterName, characterName, message);
  }

  protected void addChatMessage(String characterName, String internalName, String message) {
    App.getGameData().addChatEntry(internalName, message);

    if (!isInitRequest && !internalName.equals("Player")) {
      App.playSoundEffect(SoundEffect.NOTIFICATION);
    }
    isInitRequest = false;

    // Make the name bold and the message normal
    String timestamp = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    Label messageObject = new Label("[" + timestamp + "] " + characterName + ": " + message);
    // messageObject.setStyle("-fx-background-color: #e0e0e0; -fx-padding: 5px; -fx-border-color:
    // black;
    // -fx-border-width: 1px; -fx-font-size: 14px;");
    messageObject.setWrapText(true);
    messageObject.setFont(Font.font("Arial", 18));
    messageObject.setStyle(
        "-fx-background-color: #23272e; "
            + "-fx-text-fill: #e0e7ef; "
            + "-fx-font-size: 18px; "
            + "-fx-padding: 8px; "
            + "-fx-background-radius: 8px; "
            + "-fx-border-radius: 8px;");
    chatInnerVbox.getChildren().add(messageObject);

    // Disable label clipping
    // Set min and max width to pref width
    messageObject.setMinHeight(Control.USE_PREF_SIZE);
    // Set max width for line wrapping

    // chatScrollPane.setVvalue(1.0); // Scroll to the bottom
    Task<Void> bruh =
        new Task() {
          @Override
          protected Void call() throws Exception {
            Thread.sleep(25);
            Platform.runLater(
                () -> {
                  chatScrollPane.setVvalue(1.0); // Scroll to the bottom
                });
            return null;
          }
        };

    Thread updateThread = new Thread(bruh);
    updateThread.setDaemon(true);
    updateThread.start();
  }

  protected abstract Pane getRootPane();

  protected abstract void littleGuyClicked(MouseEvent mouseEvent);

  protected abstract void setImage(String imagePath);

  protected void flashbackEnd() {}

  protected void showChat() {
    chatOuterPane.setVisible(true);
    chatOuterPane.toFront();
    chatInputField.requestFocus();
    leaveButton.setDisable(true);
  }

  protected void hideChat() {
    chatOuterPane.setVisible(false);
    leaveButton.setDisable(false);
  }

  protected void handleChatKeyPress(KeyEvent keyEvent) {
    if (keyEvent.getCode() == KeyCode.ESCAPE) {
      hideChatRequest();
    }
  }

  protected void onQuestionAsked() {
    this.chatted = true;
    App.getRoomController().updateGuessButtonState();
  }

  public boolean hasChatted() {
    return chatted;
  }

  public boolean hasInteracted() {
    return interacted;
  }

  public void setInteracted(boolean bool) {
    interacted = bool;
  }

  protected void sendLlmRequest(String promptFile) {
    try {
      // Enable this flag so that the user can't send any more messages
      awaitingLlmResponse = true;

      if (!LLM_ENABLED) {
        // To save tokens, we can just not do LLM queries
        Platform.runLater(
            () -> {
              addChatMessage(characterName, "[LLM Queries Disabled]");
              awaitingLlmResponse = false;
            });
      } else {
        // Setup the chat settings
        ChatCompletionRequest chatCompletionRequest =
            new ChatCompletionRequest(ApiProxyConfig.readConfig())
                .setN(1)
                .setTemperature(0.2)
                .setTopP(0.5)
                .setModel(ChatCompletionRequest.Model.GPT_4_1_MINI)
                .setMaxTokens(100);

        // Add the chat history into the promp
        String prompt =
            PromptEngineering.getPrompt(
                promptFile, Map.of("chatHistory", App.getGameData().getChatHistoryString()));
        chatCompletionRequest.addMessage(new ChatMessage("system", prompt));

        // Schedule it to run in the background
        Task<Void> task =
            new Task<Void>() {
              @Override
              protected Void call() throws Exception {
                ChatCompletionResult result = chatCompletionRequest.execute();
                Choice choice = result.getChoices().iterator().next();

                System.out.println(choice.getChatMessage().getContent());

                // Update the UI in the JavaFX Application Thread
                Platform.runLater(
                    () -> {
                      addChatMessage(characterName, choice.getChatMessage().getContent());
                      awaitingLlmResponse = false;
                    });
                return null;
              }
            };

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
      }
    } catch (ApiProxyException e) {
      throw new RuntimeException(e);
    } catch (Throwable e) {
      System.err.println("Error sending LLM request: " + e.getMessage());
      e.printStackTrace();
    }
  }

  protected void openAndCloseSpeechBubble() {
    Thread thread =
        new Thread(
            () -> {
              try {
                Thread.sleep(5000);
                Platform.runLater(this::closeSpeechBubble);
              } catch (InterruptedException e) {
                // do nothing
              }
            });
    thread.setDaemon(true);
    thread.start();
  }

  protected boolean isChatOpen() {
    return chatOuterPane != null && chatOuterPane.isVisible();
  }

  protected abstract void hideChatRequest();

  @FXML
  public void returnToMainScene() {
    // Stop any ongoing TTS and exit to main room
    try {
      TextToSpeech.stopSpeaking();
      App.playSoundEffect(SoundEffect.BUTTON_PRESS);
      App.setRoot("room");
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  protected List<String> loadLines(String file) {
    try {
      InputStream inputStream = App.class.getResourceAsStream(file);
      String content = new String(inputStream.readAllBytes());
      String[] base = content.split("\n");

      // Trim whitespace and ignore empty lines
      List<String> res = new ArrayList<>();
      for (String line : base) {
        if (!line.trim().isEmpty()) {
          res.add(line.trim());
        }
      }

      return res;
    } catch (IOException e) {
      throw new RuntimeException("Failed to load lines from file: " + file, e);
    }
  }

  protected TextToSpeech.TtsWaiter speak(String message, double debugWaitSeconds) {
    if (TTS_ENABLED) {
      return TextToSpeech.speak(message);
    } else {
      System.out.println("TTS is disabled, not speaking: " + message);
      TextToSpeech.TtsWaiter ttsWaiter = new TextToSpeech.TtsWaiter();

      Task<Void> debugWaitTask =
          new Task<Void>() {
            @Override
            protected Void call() throws Exception {
              Thread.sleep((long) (debugWaitSeconds * 1000));
              ttsWaiter.complete(false); // Notify that speaking is finished
              return null;
            }
          };

      Thread debugWaitThread = new Thread(debugWaitTask);
      debugWaitThread.setDaemon(true);
      debugWaitThread.start();

      return ttsWaiter;
    }
  }

  // glow for path or circle
  protected void setGlow(Shape shape) {
    // Create glow for shape
    DropShadow glow = new DropShadow();
    glow.setColor(Color.WHITE);
    glow.setRadius(0); // Start with no glow
    glow.setSpread(0.6);
    glow.setOffsetX(0);
    glow.setOffsetY(0);
    shape.setOpacity(0); // Start transparent
    shape.setEffect(glow);

    Timeline timeline =
        new Timeline(
            // Glow in slowly
            new KeyFrame(
                Duration.seconds(0),
                new KeyValue(glow.radiusProperty(), 0, Interpolator.EASE_BOTH),
                new KeyValue(shape.opacityProperty(), 0, Interpolator.EASE_BOTH)),
            new KeyFrame(
                Duration.seconds(1),
                new KeyValue(glow.radiusProperty(), 20, Interpolator.EASE_BOTH),
                new KeyValue(shape.opacityProperty(), 1.0, Interpolator.EASE_BOTH)),

            // Hold glow for 2 seconds (no change)
            new KeyFrame(
                Duration.seconds(1.5),
                new KeyValue(glow.radiusProperty(), 20, Interpolator.LINEAR),
                new KeyValue(shape.opacityProperty(), 1.0, Interpolator.LINEAR)),

            // Glow out slowly
            new KeyFrame(
                Duration.seconds(2.5),
                new KeyValue(glow.radiusProperty(), 0, Interpolator.EASE_BOTH),
                new KeyValue(shape.opacityProperty(), 0, Interpolator.EASE_BOTH)));

    timeline.setCycleCount(Animation.INDEFINITE);
    timeline.setAutoReverse(false); // Already goes out manually
    timeline.play();
  }

  protected boolean isFlashbackOngoing() {
    System.out.println("Current frame index: " + currentFrameIndex);
    System.out.println("Total frames: " + flashbackSequence.getFrames().size());
    return currentFrameIndex < flashbackSequence.getFrames().size();
  }

  protected void bindTimer(TimerController timerController) {
    // Make the timer automatically update
    App.getGameData()
        .getDynamicTimeString()
        .addCallback(
            ((oldValue, newValue) -> {
              timerController.setTime(newValue);
              return true;
            }),
            true);
  }

  private void setFlashbackFrame(int idx) {
    if (idx >= flashbackSequence.getFrames().size()
        && this.currentFrameIndex < flashbackSequence.getFrames().size()) {
      if (nextFrameButton != null) {
        // Disable the next frame button if we are at the end
        nextFrameButton.setDisable(true);
        nextFrameButton.setVisible(false);
      }
      flashbackEnd();
      this.closeSpeechBubble();
      this.currentFrameIndex = flashbackSequence.getFrames().size();
      iconContainer.setStyle("-fx-cursor: hand;");
      return;
    }

    FlashbackFrame frame = flashbackSequence.getFrames().get(idx);
    setImage(frame.getImagePath());
    setSpeechBubbleContent(frame.getDialogue());
    this.currentFrameIndex = idx;
  }

  protected void playFlashbackStartAnimation(Runnable onComplete) {
    GaussianBlur blur = new GaussianBlur(30);
    getRootPane().setEffect(blur);
    getRootPane().setOpacity(0);

    // Animate to no blur and full opacity
    Timeline animation =
        new Timeline(
            new KeyFrame(
                Duration.ZERO,
                new KeyValue(blur.radiusProperty(), 30),
                new KeyValue(getRootPane().opacityProperty(), 0)),
            new KeyFrame(
                Duration.seconds(1),
                new KeyValue(blur.radiusProperty(), 0, Interpolator.EASE_OUT),
                new KeyValue(getRootPane().opacityProperty(), 1.0, Interpolator.EASE_IN)));

    // When animation is complete, remove the blur effect
    animation.setOnFinished(
        e -> {
          getRootPane().setEffect(null);
          if (onComplete != null) {
            onComplete.run();
          }
        });

    // Play the start animation
    animation.play();
  }

  protected void playFlashbackEndAnimation(Runnable onComplete) {
    GaussianBlur blur = new GaussianBlur(0);
    getRootPane().setEffect(blur);
    getRootPane().setOpacity(1.0);

    // Animate to full blur and 0 opacity
    Timeline animation =
        new Timeline(
            new KeyFrame(
                Duration.ZERO,
                new KeyValue(blur.radiusProperty(), 0),
                new KeyValue(getRootPane().opacityProperty(), 1.0)),
            new KeyFrame(
                Duration.seconds(1),
                new KeyValue(blur.radiusProperty(), 30, Interpolator.EASE_OUT),
                new KeyValue(getRootPane().opacityProperty(), 0, Interpolator.EASE_IN)));

    // When animation is complete, remove the blur effect
    animation.setOnFinished(
        e -> {
          getRootPane().setEffect(null);
          if (onComplete != null) {
            onComplete.run();
          }
        });

    // Play the end animation
    animation.play();
  }
}
