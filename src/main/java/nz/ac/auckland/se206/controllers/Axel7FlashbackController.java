package nz.ac.auckland.se206.controllers;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import nz.ac.auckland.se206.App;
import nz.ac.auckland.se206.speech.TextToSpeech;

public class Axel7FlashbackController extends BaseFlashbackController {
  @FXML private Pane rootPane;
  @FXML private Pane blurArea;
  @FXML private TimerController timerController;

  @FXML private ImageView flashbackImage;
  @FXML private Button nextButton;
  @FXML private Canvas mapCanvas;

  private boolean firstInit = true;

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
    }

    InputStream is = App.class.getResourceAsStream("/data/map_points.txt");
    Scanner scanner = new Scanner(is);

    GraphicsContext ctx = mapCanvas.getGraphicsContext2D();
    ctx.clearRect(0, 0, mapCanvas.getWidth(), mapCanvas.getHeight());

    Map<Integer, double[]> points = new HashMap<>();

    while (scanner.hasNextInt()) {
      int id = scanner.nextInt();
      double x = scanner.nextDouble();
      double y = scanner.nextDouble();

      ctx.fillOval(x - 5, y - 5, 10, 10);

      points.put(id, new double[] {x, y});
    }

    InputStream is2 = App.class.getResourceAsStream("/data/map_edges.txt");
    Scanner scanner2 = new Scanner(is2);

    ctx.setStroke(Color.RED);

    while (scanner2.hasNextInt()) {
      int id1 = scanner2.nextInt();
      int id2 = scanner2.nextInt();

      double[] p1 = points.get(id1);
      double[] p2 = points.get(id2);

      if (p1 != null && p2 != null) {
        ctx.strokeLine(p1[0], p1[1], p2[0], p2[1]);
        System.out.println("Drawing line from " + id1 + " to " + id2);
      } else {
        System.out.println("Point not found for ids: " + id1 + ", " + id2);
      }
    }

    // Make it so when you click on the canvas it prints the coordinates (relative to the canvas)
    mapCanvas.setOnMouseClicked(
        event -> {
          double x = event.getX();
          double y = event.getY();
          System.out.println("Clicked at: " + x + ", " + y);

          // Find the nearest point
          double minDist = Double.MAX_VALUE;
          int nearestId = -1;
          for (Map.Entry<Integer, double[]> entry : points.entrySet()) {
            double dx = entry.getValue()[0] - x;
            double dy = entry.getValue()[1] - y;
            double dist = Math.sqrt(dx * dx + dy * dy);
            if (dist < minDist) {
              minDist = dist;
              nearestId = entry.getKey();
            }
          }

          if (nearestId != -1) {
            double[] p = points.get(nearestId);
            System.out.println("Nearest point ID: " + nearestId + " at (" + p[0] + ", " + p[1] + ")");
          }
        });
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
