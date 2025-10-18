package nz.ac.auckland.se206.speech;

import javafx.concurrent.Task;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;

public class SoundEffectPlayer {

  public enum SoundEffect {
    PAGE_FLIP,
    BUTTON_PRESS,
    GRAPH,
    SEND,
    NOTIFICATION
  }

  private static final boolean SFX_ENABLED = true;
  private boolean isMuted = false;
  private MediaPlayer currentMediaPlayer = null;

  public SoundEffectPlayer() {}

  public void playSoundEffect(SoundEffect sfx) {
    if (!SFX_ENABLED || isMuted) return;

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
    String url;
    switch (effect) {
      case PAGE_FLIP:
        url = "page_flip";
        break;
      case BUTTON_PRESS:
        url = "button";
        break;
      case GRAPH:
        url = "graph";
        break;
      case SEND:
        url = "send";
        break;
      case NOTIFICATION:
        url = "notification";
        break;
      default:
        return null;
    }
    return new Media(
        getClass().getResource(String.format("/sounds/sfx/%s.mp3", url)).toExternalForm());
  }

  public void stopCurrentSoundEffect() {
    if (currentMediaPlayer != null) {
      currentMediaPlayer.stop();
      currentMediaPlayer.dispose();
      currentMediaPlayer = null;
    }
  }

  private void setMuted(boolean muted) {
    this.isMuted = muted;

    if (muted && currentMediaPlayer != null) {
      stopCurrentSoundEffect();
    }
  }

  public void toggleMute() {
    setMuted(!isMuted);
  }

  public boolean isMuted() {
    return isMuted;
  }
}
