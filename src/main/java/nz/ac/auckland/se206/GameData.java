package nz.ac.auckland.se206;

import java.util.ArrayList;
import java.util.List;
import javafx.application.Platform;
import javafx.concurrent.ScheduledService;
import javafx.concurrent.Task;
import javafx.util.Duration;
import nz.ac.auckland.se206.util.DynamicValue;

/**
 * Context class for managing the state of the game. Handles transitions between different game
 * states and maintains game data such as the professions and rectangle IDs.
 */
public class GameData {
  public static class ChatEntry {
    private final String sender;
    private final String message;

    public ChatEntry(String sender, String message) {
      this.sender = sender;
      this.message = message;
    }

    public String getSender() {
      return sender;
    }

    public String getMessage() {
      return message;
    }
  }

  private static final int GAME_DURATION_SECONDS = 300;
  private static final int GUESSING_EXTENSION_SECONDS = 60;

  private final long startTimeNanos = System.nanoTime();
  private long startedGivingVerdictTime = -1;
  private final DynamicValue<String> timeString =
      new DynamicValue<>(
          String.format("%d:%02d", GAME_DURATION_SECONDS / 60, GAME_DURATION_SECONDS % 60));

  private final List<ChatEntry> globalChatHistory = new ArrayList<>();

  private boolean openedGuessing = false;
  private volatile boolean finalisedGuessing = false;
  private ScheduledService<Void> timerService;

  /** Constructs a new GameStateContext and initializes the game states and professions. */
  public GameData() {
    launchTimeUpdateLoop();
  }

  private void launchTimeUpdateLoop() {
    // Make the time string get updated every second
    timerService =
        new ScheduledService<Void>() {
          @Override
          protected Task<Void> createTask() {
            return new Task<Void>() {
              @Override
              protected Void call() throws Exception {
                // Get the number of seconds elapsed
                double timeElapsed = GameData.this.getSecondsElapsed();
                int secondsElapsed = (int) Math.round(timeElapsed);

                // Calculate the seconds left in the game
                int secondsLeft = GAME_DURATION_SECONDS - secondsElapsed;

                if (GameData.this.startedGivingVerdictTime != -1) {
                  int secondsSinceVerdict =
                      (int)
                          ((System.nanoTime() - GameData.this.startedGivingVerdictTime)
                              / 1_000_000_000);
                  secondsLeft = Math.min(secondsLeft, -secondsSinceVerdict);
                }

                if (secondsLeft <= 0) {
                  // If the time is up, give the guessing extension once
                  secondsLeft += GUESSING_EXTENSION_SECONDS;
                  if (!openedGuessing) {
                    openedGuessing = true;
                    // Schedule UI work on FX thread and RETURN so this tick doesn't continue
                    Platform.runLater(
                        () -> {
                          if (App.haveAllChatted()) {
                            App.forceOpenGuess();
                          } else {
                            App.endGame("You Lost!", "You didn't talk to all parties!");
                          }
                        });
                    return null; // do not continue to final submit logic this tick
                  }
                }

                // Final expiry flow: run once after openedGuessing has been set
                if (secondsLeft <= 0 && openedGuessing && !finalisedGuessing) {
                  finalisedGuessing = true;
                  // call timeExpiredSubmitGuess on FX thread and stop timer; DO NOT block here
                  Platform.runLater(
                      () -> {
                        try {
                          App.getRoomController().timeExpiredSubmitGuess();
                        } finally {
                          // stop the timer to prevent further scheduled ticks
                          stopTimerService();
                          // DO NOT call App.awaitLlmResponse() from the timer thread — let LLM flow
                          // manage waiting
                        }
                      });
                }

                // Format the time string as "MM:SS"
                String timeString = String.format("%d:%02d", secondsLeft / 60, secondsLeft % 60);

                // Update the dynamic time string
                Platform.runLater(() -> GameData.this.timeString.setValue(timeString));

                return null;
              }
            };
          }
        };

    timerService.setPeriod(Duration.seconds(1));
    timerService.start();
  }

  public void startVerdictTimer() {
    this.startedGivingVerdictTime = System.nanoTime();
  }

  public void stopTimerService() {
    if (timerService != null) {
      timerService.cancel();
      timerService = null;
    }
  }

  public double getSecondsElapsed() {
    return (System.nanoTime() - this.startTimeNanos) / 1_000_000_000.0;
  }

  public DynamicValue<String> getDynamicTimeString() {
    return timeString;
  }

  public void addChatEntry(String author, String message) {
    globalChatHistory.add(new ChatEntry(author, message));
  }

  public String getChatHistoryString() {
    // Use a string builder so that the construction is efficient!
    StringBuilder chatHistoryBuilder = new StringBuilder();
    for (GameData.ChatEntry message : globalChatHistory) {
      chatHistoryBuilder
          .append(message.getSender())
          .append(": ")
          .append(message.getMessage())
          .append("\n\n");
    }
    // Convert to string
    return chatHistoryBuilder.toString();
  }

  public boolean mustGuess() {
    return openedGuessing;
  }
}
