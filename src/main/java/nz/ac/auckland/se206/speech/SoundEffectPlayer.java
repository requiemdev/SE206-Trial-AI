package nz.ac.auckland.se206.speech;

import javafx.concurrent.Task;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;

public class SoundEffectPlayer {

  public enum SoundEffect {
    PAGE_FLIP,
    BUTTON_PRESS
  }

  private static final boolean SFX_ENABLED = true;
  private MediaPlayer currentMediaPlayer = null;

  public SoundEffectPlayer() {}

  public void playSoundEffect(SoundEffect sfx) {
    if (!SFX_ENABLED) return;

    if (currentMediaPlayer != null) {
      currentMediaPlayer.stop();
      currentMediaPlayer.dispose();
    }

    Task<Void> task =
        new Task<>() {
          @Override
          public Void call() {
            currentMediaPlayer = new MediaPlayer(getSfxMedia(sfx));
            currentMediaPlayer.play();
            currentMediaPlayer.setOnEndOfMedia(
                () -> {
                  currentMediaPlayer.dispose();
                });
            return null;
          }
        };
    Thread thread = new Thread(task);
    thread.setDaemon(true);
    thread.start();
  }

  private Media getSfxMedia(SoundEffect effect) {
    switch (effect) {
      case PAGE_FLIP:
        return new Media(getClass().getResource("/sounds/sfx/page_flip.mp3").toExternalForm());
      case BUTTON_PRESS:
        return new Media(getClass().getResource("/sounds/sfx/button.mp3").toExternalForm());
      default:
        return null;
    }
  }
}
