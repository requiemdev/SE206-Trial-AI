package nz.ac.auckland.se206.controllers;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.util.Duration;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.speech.SoundEffectPlayer.SoundEffect;

public class Axel7FlashbackController extends BaseFlashbackController {
  private static class Point {
    private double positionX;
    private double positionY;

    Point(double positionX, double positionY) {
      this.positionX = positionX;
      this.positionY = positionY;
    }
  }

  private static class PathFrame {
    private Point point;
    private double time; // Time at which to reach this point

    PathFrame(Point point, double time) {
      this.point = point;
      this.time = time;
    }
  }

  private static class Path {
    private List<PathFrame> frames;

    public Path(List<PathFrame> frames) {
      this.frames = frames;
    }

    public Point getPositionAtTime(double time) {
      if (frames.isEmpty()) {
        throw new IllegalStateException("No frames in path");
      }

      int lo = 0;
      int hi = frames.size() - 1;

      // Binary search for the right frame
      while (lo < hi) {
        int mid = (lo + hi) / 2 + 1;
        if (frames.get(mid).time <= time) {
          lo = mid;
        } else {
          hi = mid - 1;
        }
      }

      if (lo == frames.size() - 1) {
        return frames.get(lo).point;
      }

      // Interpolate between lo and lo+1
      PathFrame start = frames.get(lo);
      PathFrame end = frames.get(lo + 1);
      double ratio = (time - start.time) / (end.time - start.time);
      double x = start.point.positionX + ratio * (end.point.positionX - start.point.positionX);
      double y = start.point.positionY + ratio * (end.point.positionY - start.point.positionY);

      return new Point(x, y);
    }
  }

  private static class LogEntry {
    private String message;
    private String timeString;
    private double time; // Time in whatever units (minutes since 09:00:00)

    LogEntry(String message, String timeString) {
      this.message = message;
      this.timeString = timeString;

      String[] parts = timeString.split(":");
      int hours = Integer.parseInt(parts[0]);
      int minutes = Integer.parseInt(parts[1]);
      int seconds = Integer.parseInt(parts[2]);
      this.time = (hours - 9) * 60 + minutes + seconds / 60.0;
    }
  }

  @FXML private Pane rootPane;
  @FXML private Pane blurArea;
  @FXML private TimerController timerController;

  @FXML private ImageView flashbackImage;
  @FXML private Button nextButton;
  @FXML private Canvas mapCanvas;
  @FXML private Slider timeControl;
  @FXML private Text factoryLog;
  @FXML private Label timeLabel;

  private boolean firstInit = true;
  private boolean firstTimeSliding = true;

  private List<Path> paths = new ArrayList<>();
  private List<LogEntry> logEntries = new ArrayList<>();
  private double maxTime = 150.0;

  private DropShadow glowEffect;
  private Timeline glowTimeline;

  @FXML
  public void initialize() {
    if (firstInit) {
      List<String> lines = loadLines("/data/axel7_lines.txt");

      FlashbackSequence sequence = new FlashbackSequence();
      sequence.addFrame(new FlashbackFrame("/images/axel7-waving.png", lines.get(0)));
      sequence.addFrame(new FlashbackFrame("/images/axel7-conveyer.png", lines.get(1)));
      sequence.addFrame(
          new FlashbackFrame(
              "/images/axel7-cleaning.png",
              lines.get(2) + " Click on my icon if you want to chat!"));

      // Initialise the flashback with the image and text file
      initialiseFlashback("/images/axel7.jpg", "axel7.txt", "Axel-7", sequence, nextButton);

      // Bind the timer object to the dynamic time string
      bindTimer(timerController);

      firstInit = false;

      // Glow effect for slider thumb
      timeControl
          .sceneProperty()
          .addListener(
              (obs, oldScene, newScene) -> {
                if (newScene != null) {
                  Platform.runLater(
                      () -> {
                        Node thumb = timeControl.lookup(".thumb");
                        if (thumb != null) {
                          setupIdleGlow(thumb);
                        }
                      });
                }
              });

      // Make it so we actually get the key events
      blurArea.setOnKeyPressed(this::handleKeyPress);
      blurArea.setFocusTraversable(true);

      blurArea.setVisible(false);

      Platform.runLater(
          () -> {
            rootPane.requestFocus();
          });

      addChatMessage("Axel-7", lines.get(0) + " " + lines.get(1) + " " + lines.get(2));

      InputStream is = App.class.getResourceAsStream("/data/map_points.txt");
      Scanner scanner = new Scanner(is);

      Map<Integer, Point> points = new HashMap<>();

      while (scanner.hasNextInt()) {
        int id = scanner.nextInt();
        double x = scanner.nextDouble();
        double y = scanner.nextDouble();

        points.put(id, new Point(x, y));
      }

      scanner.close();

      InputStream pathIs = App.class.getResourceAsStream("/data/map_paths.txt");
      Scanner pathScanner = new Scanner(pathIs);

      int numPaths = pathScanner.nextInt();

      for (int i = 0; i < numPaths; i++) {
        int numFrames = pathScanner.nextInt();
        List<PathFrame> frames = new ArrayList<>();

        for (int j = 0; j < numFrames; j++) {
          int pointId = pathScanner.nextInt();
          double t = pathScanner.nextDouble();

          Point p = points.get(pointId);
          if (p == null) {
            throw new IllegalStateException("No point with id " + pointId);
          }

          frames.add(new PathFrame(p, t));
        }

        paths.add(new Path(frames));
      }

      pathScanner.close();

      timeControl.setMin(0);
      timeControl.setMax(maxTime);

      timeControl
          .valueProperty()
          .addListener((obs, oldVal, newVal) -> drawMapAtTime(newVal.doubleValue()));

      mapCanvas.setOnMouseClicked(
          event -> {
            // Print the nearest point to the click
            double clickX = event.getX();
            double clickY = event.getY();
            double nearestDist = Double.MAX_VALUE;
            int nearestId = -1;
            Point nearestPoint = null;
            for (Map.Entry<Integer, Point> entry : points.entrySet()) {
              int id = entry.getKey();
              Point p = entry.getValue();
              double dist = Math.hypot(p.positionX - clickX, p.positionY - clickY);
              if (dist < nearestDist) {
                nearestDist = dist;
                nearestId = id;
                nearestPoint = p;
              }
            }

            if (nearestPoint != null) {
              System.out.println(
                  "Nearest point to click: "
                      + nearestId
                      + " at ("
                      + nearestPoint.positionX
                      + ", "
                      + nearestPoint.positionY
                      + ")");
            }
          });

      // Load the factory log
      InputStream logIs = App.class.getResourceAsStream("/data/factory_log.txt");
      Scanner logScanner = new Scanner(logIs);
      while (logScanner.hasNextLine()) {
        String line = logScanner.nextLine();
        int sep = line.indexOf(',');
        if (sep != -1) {
          String timeString = line.substring(0, sep);
          String message = line.substring(sep + 1);
          logEntries.add(new LogEntry(message, timeString));
        }
      }

      drawMapAtTime(0.0);
    }
  }

  private void drawMapAtTime(double time) {
    GraphicsContext ctx = mapCanvas.getGraphicsContext2D();
    ctx.clearRect(0, 0, mapCanvas.getWidth(), mapCanvas.getHeight());

    // Draw paths
    for (int i = 0; i < paths.size(); i++) {
      Path path = paths.get(i);
      Point p = path.getPositionAtTime(time);

      double radius = 4.0;
      ctx.setFill(Color.hsb(i * 360.0 / paths.size(), 1.0, 1.0, 0.2));

      // Highlight Axel-7's path
      boolean isAxel7Path = (i == 0);
      if (isAxel7Path) {
        radius = 8.0;
        ctx.setFill(Color.rgb(255, 20, 20, 0.8));
      }

      ctx.fillOval(p.positionX - radius, p.positionY - radius, radius * 2, radius * 2);
    }

    // Draw log entries up to this time
    List<LogEntry> entriesToShow = new ArrayList<>();
    for (LogEntry entry : logEntries) {
      if (entry.time <= time) {
        entriesToShow.add(entry);
      }
    }

    entriesToShow.sort(Comparator.comparingDouble(e -> -e.time));

    StringBuilder logText = new StringBuilder();
    for (int i = 0; i < Math.min(7, entriesToShow.size()); i++) {
      LogEntry entry = entriesToShow.get(i);
      logText.append(entry.timeString).append(" — ").append(entry.message).append("\n\n");
    }

    factoryLog.setText(logText.toString());

    // Update the time label
    int totalSeconds = (int) (time * 60);
    int hours = 9 + totalSeconds / 3600;
    int minutes = (totalSeconds % 3600) / 60;
    int seconds = totalSeconds % 60;
    timeLabel.setText(String.format("%02d:%02d:%02d", hours, minutes, seconds));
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
      App.playSoundEffect(SoundEffect.BUTTON_PRESS);

      returnToMainScene();
    }
  }

  @FXML
  public void sliderMoved() {
    if (firstTimeSliding) {
      this.setInteracted(true);

      // Let the other characters know what the memory shows
      App.getGameData()
          .addChatEntry(
              "Axel-7 Memory",
              "You have opened Axel-7's tracking data. The tracking records show that Axel-7 was in"
                  + " the filter bay when the incident occured.");
      setSpeechBubbleContent(
          "Here you can see where I was in the moments leading up to the shutdown!");

      // Automatically close the speech bubble
      openAndCloseSpeechBubble();

      firstTimeSliding = false;
    }
  }

  private void blurFlashback() {
    blurArea.setEffect(new GaussianBlur(10));
  }

  private void unblurFlashback() {
    blurArea.setEffect(null);
  }

  protected void setupIdleGlow(Node thumb) {
    glowEffect = new DropShadow();
    glowEffect.setColor(Color.LIGHTGOLDENRODYELLOW);
    glowEffect.setRadius(0);
    glowEffect.setSpread(0.6);
    glowEffect.setOffsetX(0);
    glowEffect.setOffsetY(0);

    glowTimeline =
        new Timeline(
            new KeyFrame(Duration.seconds(0), new KeyValue(glowEffect.radiusProperty(), 0)),
            new KeyFrame(Duration.seconds(1), new KeyValue(glowEffect.radiusProperty(), 20)),
            new KeyFrame(Duration.seconds(1.5), new KeyValue(glowEffect.radiusProperty(), 20)),
            new KeyFrame(Duration.seconds(2.5), new KeyValue(glowEffect.radiusProperty(), 0)));
    glowTimeline.setCycleCount(Animation.INDEFINITE);
    glowTimeline.setAutoReverse(true);

    // Watch for changes
    InvalidationListener idleCheck = obs -> checkAndApplyIdleGlow(thumb);

    thumb.hoverProperty().addListener(idleCheck);
    thumb.pressedProperty().addListener(idleCheck);
    timeControl.valueChangingProperty().addListener(idleCheck);

    // Initial check
    checkAndApplyIdleGlow(thumb);
  }

  protected void checkAndApplyIdleGlow(Node thumb) {
    boolean isIdle = !thumb.isHover() && !thumb.isPressed() && !timeControl.isValueChanging();

    if (isIdle) {
      if (thumb.getEffect() != glowEffect) {
        thumb.setEffect(glowEffect);
      }
      if (glowTimeline.getStatus() != Animation.Status.RUNNING) {
        glowTimeline.play();
      }
    } else {
      if (glowTimeline != null) {
        glowTimeline.stop();
      }
      // Only clear effect if *we* set it — don't touch CSS-applied effects
      if (thumb.getEffect() == glowEffect) {
        thumb.setEffect(null);
      }
    }
  }

  @Override
  protected Pane getRootPane() {
    return rootPane;
  }

  @Override
  protected void littleGuyClicked(MouseEvent mouseEvent) {
    if (isFlashbackOngoing()) {
      return;
    }
    App.playSoundEffect(SoundEffect.BUTTON_PRESS);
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
    blurArea.requestFocus();
    System.out.println("Set visible!");
    Thread thread =
        new Thread(
            () -> {
              try {
                Thread.sleep(5000);
                if (!hasInteracted()) {
                  Platform.runLater(
                      () -> {
                        setSpeechBubbleContent("Try sliding the purple slider!");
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
    App.playSoundEffect(SoundEffect.BUTTON_PRESS);

    hideChat();
    unblurFlashback();
  }
}
