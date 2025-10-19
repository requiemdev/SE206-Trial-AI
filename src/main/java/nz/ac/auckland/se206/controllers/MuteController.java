package nz.ac.auckland.se206.controllers;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import nz.ac.auckland.se206.App;

public class MuteController {

  @FXML private StackPane muteContainer;
  @FXML private Button muteButton;
  @FXML private ImageView muteIcon;

  private Image volumeHighImage;
  private Image volumeXmarkImage;

  @FXML
  public void initialize() {
    volumeHighImage = new Image(getClass().getResourceAsStream("/icons/unmuted.png"));
    volumeXmarkImage = new Image(getClass().getResourceAsStream("/icons/muted.png"));

    muteContainer.setUserData(this);

    updateMuteButton();
  }

  @FXML
  private void onToggleMute() {
    App.toggleMute();
    updateMuteButton();

    Platform.runLater(
        () -> {
          if (muteButton.getScene() != null && muteButton.getScene().getRoot() != null) {
            javafx.scene.Node blurArea = muteButton.getScene().getRoot().lookup("#blurArea");

            if (blurArea != null && blurArea.isVisible()) {
              blurArea.requestFocus();
            } else {
              muteButton.getScene().getRoot().requestFocus();
            }
          }
        });
  }

  public void updateMuteButton() {
    if (App.isMuted()) {
      muteIcon.setImage(volumeXmarkImage);
      muteButton.setOpacity(0.5);
    } else {
      muteIcon.setImage(volumeHighImage);
      muteButton.setOpacity(1.0);
    }
    System.out.println("Updated!");
  }
}
