package nz.ac.auckland.se206.controllers;

import java.io.InputStream;
import java.util.*;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.speech.TextToSpeech;

public class Axel7FlashbackController extends BaseFlashbackController {
  private static class Point {
    double x;
    double y;

    Point(double x, double y) {
      this.x = x;
      this.y = y;
    }
  }

  private static class PathFrame {
    Point point;
    double t; // Time at which to reach this point

    PathFrame(Point point, double t) {
      this.point = point;
      this.t = t;
    }
  }

  private static class Path {
    List<PathFrame> frames;

    public Path(List<PathFrame> frames) {
      this.frames = frames;
    }

    public Point getPositionAtTime(double time) {
      if (frames.isEmpty()) {
        throw new IllegalStateException("No frames in path");
      }

      int lo = 0;
      int hi = frames.size() - 1;

      while (lo < hi) {
        int mid = (lo + hi) / 2 + 1;
        if (frames.get(mid).t <= time) {
          lo = mid;
        } else {
          hi = mid - 1;
        }
      }

      if (lo == frames.size() - 1) {
        return frames.get(lo).point;
      }

      PathFrame start = frames.get(lo);
      PathFrame end = frames.get(lo + 1);
      double ratio = (time - start.t) / (end.t - start.t);
      double x = start.point.x + ratio * (end.point.x - start.point.x);
      double y = start.point.y + ratio * (end.point.y - start.point.y);

      return new Point(x, y);
    }
  }

  private static class LogEntry {
    String message;
    String timeString;
    double time; // Time in whatever units (minutes since 09:00:00)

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

  @FXML
  public void initialize() {
    if (firstInit) {
      List<String> lines = loadLines("/data/axel7_lines.txt");

      FlashbackSequence sequence = new FlashbackSequence();
      sequence.addFrame(new FlashbackFrame("/images/axel7-waving.png", lines.get(0)));
      sequence.addFrame(new FlashbackFrame("/images/axel7-conveyer.png", lines.get(1)));
      sequence.addFrame(new FlashbackFrame("/images/axel7-cleaning.png", lines.get(2) + " Click on my icon if you want to chat!"));

      // Initialise the flashback with the image and text file
      initialiseFlashback("/images/axel7.jpg", "axel7.txt", "Axel-7", sequence, nextButton);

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

      blurArea.setVisible(false);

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

      final double finalMaxTime = maxTime;

      timeControl.valueProperty().addListener((obs, oldVal, newVal) -> drawMapAtTime(newVal.doubleValue()));

      mapCanvas.setOnMouseClicked(event -> {
        // Print the nearest point to the click
        double clickX = event.getX();
        double clickY = event.getY();
        double nearestDist = Double.MAX_VALUE;
        int nearestId = -1;
        Point nearestPoint = null;
        for (Map.Entry<Integer, Point> entry : points.entrySet()) {
          int id = entry.getKey();
          Point p = entry.getValue();
          double dist = Math.hypot(p.x - clickX, p.y - clickY);
          if (dist < nearestDist) {
            nearestDist = dist;
            nearestId = id;
            nearestPoint = p;
          }
        }

        if (nearestPoint != null) {
          System.out.println("Nearest point to click: " + nearestId + " at (" + nearestPoint.x + ", " + nearestPoint.y + ")");
        }
      });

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

    //System.out.println("Drawing map at time: " + time);

    for (int i = 0; i < paths.size(); i++) {
      Path path = paths.get(i);
      Point p = path.getPositionAtTime(time);

      double radius = 4.0;
      ctx.setFill(Color.hsb(i * 360.0 / paths.size(), 1.0, 1.0, 0.2));

      boolean isAxel7Path = (i == 0);
      if (isAxel7Path) {
        radius = 8.0;
        ctx.setFill(Color.rgb(255, 20, 20, 0.8));
      }

      ctx.fillOval(p.x - radius, p.y - radius, radius * 2, radius * 2);
    }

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

    int totalSeconds = (int) (time * 60);
    int hours = 9 + totalSeconds / 3600;
    int minutes = (totalSeconds % 3600) / 60;
    int seconds = totalSeconds % 60;
    timeLabel.setText(String.format("%02d:%02d:%02d", hours, minutes, seconds));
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
  
  @FXML
  public void sliderMoved() {
    if (firstTimeSliding) {
      addChatMessage("Axel-7 Memory", "The tracking records show that Axel-7 was in the filter bay when the incident occured.");
      firstTimeSliding = false;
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
