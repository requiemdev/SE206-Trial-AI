package nz.ac.auckland.se206.controllers;

import java.io.IOException;
import java.io.StringReader;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javax.json.Json;
import javax.json.JsonObject;
import javax.json.JsonReader;
import nz.ac.auckland.apiproxy.chat.openai.ChatCompletionRequest;
import nz.ac.auckland.apiproxy.chat.openai.ChatCompletionResult;
import nz.ac.auckland.apiproxy.chat.openai.ChatMessage;
import nz.ac.auckland.apiproxy.chat.openai.Choice;
import nz.ac.auckland.apiproxy.config.ApiProxyConfig;
import nz.ac.auckland.apiproxy.exceptions.ApiProxyException;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.GameData;
import nz.ac.auckland.se206.prompts.PromptEngineering;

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
  @FXML private ToggleButton guessYesButton;
  @FXML private ToggleButton guessNoButton;
  @FXML private TextArea rationaleTextArea;
  @FXML private Button guessButton;

  private boolean isFirstTimeInit = true;
  private boolean escapedInstructions = false;
  private boolean isGuessing = false;
  private static boolean guessedCorrect = false;
  // Ensure that LLM submit only runs once
  private final AtomicBoolean timeExpiredHandled = new AtomicBoolean(false);
  private final AtomicBoolean submitInProgress = new AtomicBoolean(false);

  /**
   * Initializes the room view. If it's the first time initialization, it will provide instructions
   * via text-to-speech.
   */
  @FXML
  public void initialize() {
    if (isFirstTimeInit) {

      updateGuessButtonState();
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

      // Toggle group for the verdict
      ToggleGroup guessGroup = new ToggleGroup();
      guessYesButton.setToggleGroup(guessGroup);
      guessNoButton.setToggleGroup(guessGroup);

      // On button select, set active and if other active, deactivate
      guessGroup
          .selectedToggleProperty()
          .addListener(
              (obs, oldTog, newTog) -> {
                // Check if they have the correct verdict
                guessedCorrect = newTog == guessNoButton;
              });

      // Set initial states
      guessYesButton.setSelected(false);
      guessNoButton.setSelected(false);
      guessedCorrect = false;

      // Intercepts enter keypress when typing
      rationaleTextArea.addEventFilter(
          KeyEvent.KEY_PRESSED,
          key -> {
            if (key.getCode() == KeyCode.ENTER) {
              key.consume();
              if (!guessYesButton.isSelected() && !guessNoButton.isSelected()) {
                return;
              }
              submitGuess(false);
            }
          });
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
      if (isGuessing) {
        return;
      }

      if (!escapedInstructions) {
        popup.setVisible(false);
        escapedInstructions = true;
      }

      if (isGuessing && !App.getGameData().mustGuess()) {
        guessPopup.setVisible(false);
        isGuessing = false;
      }

    } else if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.ENTER) {
      if (isGuessing) {
        if (!guessYesButton.isSelected() && !guessNoButton.isSelected()) {
          return;
        }
        submitGuess(false);
      }
    }
  }

  @FXML
  public String getRationaleText() {
    return rationaleTextArea.getText().trim();
  }

  @FXML
  private void submitGuess(boolean isForced) {
    String rationale = getRationaleText();

    // Ensure only one submit runs at a time
    if (!submitInProgress.compareAndSet(false, true)) {
      System.out.println("submit already in progress, ignoring duplicate request");
      return;
    }

    guessYesButton.setDisable(true);
    guessNoButton.setDisable(true);
    rationaleTextArea.setDisable(true);

    if (!guessYesButton.isSelected() && !guessNoButton.isSelected()) {
      App.endGame("You lost!", "You didn't make a verdict in time!");
      submitInProgress.set(false);
      return;
    }

    if (rationale.isBlank() && isForced) {
      // do nothing (forced allows blank)
    } else if (rationale.isBlank()) {
      System.out.println("Blank");
      guessYesButton.setDisable(false);
      guessNoButton.setDisable(false);
      rationaleTextArea.setDisable(false);
      submitInProgress.set(false);
      return;
    }

    try {
      // Setup chat completion request
      ChatCompletionRequest chatCompletionRequest =
          new ChatCompletionRequest(ApiProxyConfig.readConfig())
              .setN(1)
              .setTemperature(0.2)
              .setTopP(0.5)
              .setModel(ChatCompletionRequest.Model.GPT_4_1_MINI)
              .setMaxTokens(500);

      // Get chat history to provide context
      StringBuilder chatHistoryBuilder = new StringBuilder();
      for (GameData.ChatEntry message : App.getGameData().getChatHistory()) {
        chatHistoryBuilder
            .append(message.getSender())
            .append(": ")
            .append(message.getMessage())
            .append("\n\n");
      }
      // Get prompt with chat history
      String prompt =
          PromptEngineering.getPrompt(
              "verdict.txt", Map.of("chatHistory", chatHistoryBuilder.toString()));
      chatCompletionRequest.addMessage(new ChatMessage("system", prompt));
      chatCompletionRequest.addMessage(
          new ChatMessage("user", "The user's rationale is: " + rationale));

      // Create thread to run in background
      Task<Void> task =
          new Task<Void>() {
            @Override
            protected Void call() throws Exception {
              ChatCompletionResult result = chatCompletionRequest.execute();
              Choice choice = result.getChoices().iterator().next();
              String response = choice.getChatMessage().getContent();

              System.out.println(response);

              JsonReader jsonReader = Json.createReader(new StringReader(response));
              JsonObject jsonObject = jsonReader.readObject();
              jsonReader.close();

              String evaluation = jsonObject.getString("evaluation");
              String explanation = jsonObject.getString("explanation");
              String title;
              // String evaluation = "correct";
              // String explanation = "Debug mode - no explanation provided";

              if (evaluation.equals("correct") && guessedCorrect) {
                title = "You made the correct verdict and rationale!";
              } else if (evaluation.equals("correct") && !guessedCorrect) {
                title = "You made the wrong verdict";
              } else if (evaluation.equals("incorrect") && guessedCorrect) {
                title = "You made the correct verdict but the wrong rationale!";
              } else {
                title = "You made the wrong verdict";
              }

              Platform.runLater(
                  () -> {
                    App.endGame(title, explanation);
                    App.finishAwaitingLlmResponse();
                    // Reset submit guard when LLM response handling is complete
                    submitInProgress.set(false);
                  });

              return null;
            }
          };

      Thread thread = new Thread(task);
      thread.setDaemon(true);
      App.startAwaitingLlmResponse();
      thread.start();
    } catch (ApiProxyException e) {
      App.finishAwaitingLlmResponse();
      submitInProgress.set(false);
      throw new RuntimeException(e);
    } catch (Throwable e) {
      App.finishAwaitingLlmResponse();
      submitInProgress.set(false);
      System.err.println("Error sending LLM request: " + e.getMessage());
      e.printStackTrace();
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
      App.endGame("You Lost!", "You didn't talk to all parties!");
    }

    rationaleTextArea.setVisible(true);
    guessNoButton.setVisible(true);
    guessYesButton.setVisible(true);
    haveNotChattedLabel.setVisible(false);

    popup.setVisible(false);
    guessPopup.setVisible(true);
    isGuessing = true;
  }

  // @FXML
  // private void guessWrong(MouseEvent event) {
  //   App.endGame("You guessed wrong!");
  // }

  // @FXML
  // private void guessRight(MouseEvent event) {
  //   App.endGame("You guessed right!");
  // }

  public void updateGuessButtonState() {
    boolean state = !App.haveAllChatted();
    guessButton.setDisable(state);

    if (!state) {
      guessButton.setText("Make a guess!");
    }
  }

  public void timeExpiredSubmitGuess() {
    // Make sure it only runs once.
    if (!timeExpiredHandled.compareAndSet(false, true)) {
      return;
    }

    Platform.runLater(
        () -> {
          try {
            submitGuess(true);
          } catch (Exception e) {
            e.printStackTrace();
          }
        });
  }
}
