package nz.ac.auckland.se206.controllers;

import java.io.IOException;
import java.util.List;
import java.util.Random;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;
import nz.ac.auckland.se206.App;

public class EnviroGuardFlashbackController extends BaseFlashbackController {
  private final boolean isFlashbackOver = true;
  @FXML private Pane rootPane;
  @FXML private Rectangle graph;
  @FXML private Rectangle rules;
  @FXML private Rectangle factoryLog;
  @FXML private Pane blurArea;
  @FXML private ScrollPane textPopup;
  @FXML private Text popupTextField;
  @FXML private Label popupTitle;
  @FXML private Pane lineChartPopup;
  @FXML private LineChart<String, Double> lineChart;
  @FXML private TimerController timerController;
  @FXML private Button nextButton;
  @FXML private ImageView flashbackImage;
  private boolean inPopup = false;
  private boolean firstInit = true;
  private boolean firstLineChartOpen = true;
  private String environmentalLaws;
  private String factoryLogContent;

  @FXML
  public void initialize() {
    if (firstInit) {
      // We only want to run this once
      firstInit = false;

      // Make sure that we receive the key press events
      blurArea.setFocusTraversable(true);
      blurArea.setOnKeyPressed(this::handleKeyPress);

      blurArea.setVisible(false);

      try {
        // Load the environmental laws and factory log content from files
        environmentalLaws =
            new String(App.class.getResourceAsStream("/data/env_laws.txt").readAllBytes());
        factoryLogContent =
            new String(App.class.getResourceAsStream("/data/factory_log.txt").readAllBytes());
      } catch (IOException e) {
        throw new RuntimeException(e);
      }

      // Make sure that we receive key press events in the popups
      textPopup.setFocusTraversable(true);
      lineChartPopup.setFocusTraversable(true);

      List<String> lines = loadLines("/data/enviroguard_lines.txt");

      // Bind the timer object to the dynamic time string
      App.getGameData()
          .getDynamicTimeString()
          .addCallback(
              ((oldValue, newValue) -> {
                timerController.setTime(newValue);
                return true;
              }),
              true);

      FlashbackSequence sequence = new FlashbackSequence();
      sequence.addFrame(new FlashbackFrame("/images/enviroguard-temp-1.png", lines.get(0)));
      sequence.addFrame(
          new FlashbackFrame(
              "/images/enviroguard-temp-2.png",
              lines.get(1) + " Click on my icon if you want to chat!"));

      // Setup the base flashback info
      this.initialiseFlashback(
          "/images/trial_ai_enviroguard.jpg",
          "enviroguard.txt",
          "EnviroGuard",
          sequence,
          nextButton);

      addChatMessage("EnviroGuard", lines.get(0) + " " + lines.get(1));
    }

    closePopup();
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
      } else if (isFlashbackOver) {
        returnToMainScene();
      }
    }
  }

  private void enableBlur() {
    blurArea.setEffect(new GaussianBlur(10));
  }

  private void disableBlur() {
    blurArea.setEffect(null);
  }

  @FXML
  public void openEnvironmentalRulesPopup() {
    // do nothing if already in a popup or chat is open
    if (inPopup || isChatOpen()) {
      return;
    }

    // Show the popup
    this.enableBlur();
    textPopup.setVisible(true);
    textPopup.requestFocus();
    textPopup.setVvalue(0.0);
    inPopup = true;

    Font currentFont = popupTextField.getFont();

    popupTextField.setText(environmentalLaws);
    popupTextField.setFont(Font.font(currentFont.getFamily(), 24));
    popupTitle.setText("Environmental Laws");
  }

  @FXML
  public void openFactoryLogPopup() {
    // do nothing if already in a popup or chat is open
    if (inPopup || isChatOpen()) {
      return;
    }

    // Show the popup
    this.enableBlur();
    textPopup.setVisible(true);
    textPopup.requestFocus();
    textPopup.setVvalue(0.0);
    inPopup = true;

    Font currentFont = popupTextField.getFont();

    popupTextField.setText(factoryLogContent);
    popupTextField.setFont(Font.font(currentFont.getFamily(), 14));
    popupTitle.setText("Factory Log");
  }

  @FXML
  public void openLineChartPopup() {
    if (inPopup || isChatOpen()) {
      // Don't open it if something is already open
      return;
    }

    // Blur the background
    this.enableBlur();
    lineChartPopup.setVisible(true);
    lineChartPopup.requestFocus();
    inPopup = true;

    // If it's the first time this is being opened
    if (firstLineChartOpen) {
      addChatMessage(
          "EnviroGuard Memory",
          "The emission data shows a significant rise in pollutants around the time of the"
              + " incident.");
      firstLineChartOpen = false;

      // Create data
      final int numPoints = 30;
      final int startRise = 11;
      final int endRise = 18;

      final String[] chemicalNames = new String[] {"CH4", "SO2", "SiO2", "H2O2", "CHCl3"};
      final double[] baselines = new double[] {20.0, 30.0, 5.0, 40.0, 0.0};
      final double[] high = new double[] {130.0, 120.0, 150.0, 30.0, 80.0};
      final double[] standardDeviation = new double[] {3.5, 2.5, 0.5, 2.5, 1.0};

      final double[][] data = new double[chemicalNames.length][numPoints];

      // Use a seeded random to ensure consistent results
      Random rng = new Random(1563);

      // Create the line chart
      XYChart.Series<String, Double>[] series = new XYChart.Series[chemicalNames.length];
      KeyFrame[] keyFrames = new KeyFrame[numPoints];

      for (int chemical = 0; chemical < chemicalNames.length; chemical++) {
        series[chemical] = new XYChart.Series<>();
        series[chemical].setName(chemicalNames[chemical]);

        lineChart.getData().add(series[chemical]);
      }

      ObservableList<String> timestamps = FXCollections.observableArrayList();

      for (int t = 0; t < numPoints; t++) {
        for (int chemical = 0; chemical < chemicalNames.length; chemical++) {
          double baseVal;
          if (t < startRise) {
            baseVal = baselines[chemical];
          } else if (t > endRise) {
            baseVal = high[chemical];
          } else {
            // https://easings.net/#easeInOutQuad
            double lt = (t - startRise) / (double) (endRise - startRise);
            double elt = lt < 0.5 ? 2 * lt * lt : 1 - (-2 * lt + 2) * (-2 * lt + 2) / 2.0;
            baseVal = elt * high[chemical] + (1 - elt) * baselines[chemical];
          }

          data[chemical][t] =
              Math.max(0, rng.nextGaussian() * standardDeviation[chemical] + baseVal);
        }

        int totalSeconds = 14 * 3600 + 13 * 60 + 20 * (t - 15);
        int hours = totalSeconds / 3600;
        int minutes = (totalSeconds - (hours * 3600)) / 60;
        int seconds = totalSeconds % 60;
        String timestamp = String.format("%02d:%02d:%02d", hours, minutes, seconds);
        timestamps.add(timestamp);

        // Create a keyframe, where the points from time t get added to the chart
        int finalT = t;
        keyFrames[t] =
            new KeyFrame(
                Duration.millis(300 * (t + 1)),
                actionEvent -> {
                  for (int chemical = 0; chemical < chemicalNames.length; chemical++) {
                    series[chemical]
                        .getData()
                        .add(new XYChart.Data<>(timestamp, data[chemical][finalT]));
                  }
                });
      }

      CategoryAxis horizAxis = (CategoryAxis) lineChart.getXAxis();
      horizAxis.setCategories(timestamps);

      // Setup the "animation" to create the chart
      Timeline graphUpdateTimeline = new Timeline(keyFrames);
      graphUpdateTimeline.setCycleCount(1);
      graphUpdateTimeline.play();
    }
  }

  public void closePopup() {
    textPopup.setVisible(false);
    lineChartPopup.setVisible(false);
    this.disableBlur();
    inPopup = false;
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

    // Handle mouse click on chat icon
    if (mouseEvent.getButton() == MouseButton.PRIMARY) {
      if (!inPopup) {
        System.out.println("Opening chat from EnviroGuard Flashback");
        enableBlur();
        showChat();
      }
    }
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
    disableBlur();
  }
}
