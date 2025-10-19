package nz.ac.auckland.se206.controllers;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import nz.ac.auckland.se206.App;

public class MuteController {

  @FXML private Button muteButton;
  @FXML private ImageView muteIcon;

  private Image volumeHighImage;
  private Image volumeXmarkImage;

  @FXML
  public void initialize() {
    // Load both PNG images instead
    volumeHighImage = new Image(getClass().getResourceAsStream("/icons/unmuted.png"));
    volumeXmarkImage = new Image(getClass().getResourceAsStream("/icons/muted.png"));

    updateMuteButton();
  }

  @FXML
  private void handleToggleMute() {
    App.toggleMute();
    updateMuteButton();
  }

  private void updateMuteButton() {
    if (App.isMuted()) {
      muteIcon.setImage(volumeXmarkImage);
      muteButton.setOpacity(0.5);
    } else {
      muteIcon.setImage(volumeHighImage);
      muteButton.setOpacity(1.0);
    }
  }
}
