package nz.ac.auckland.se206.speech;

import java.util.HashMap;
import java.util.Map;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;

public class SoundEffectPlayer {

  private static final boolean SFX_ENABLED = true;

  public enum SoundEffect {
    PAGE_FLIP,
    BUTTON_PRESS,
    GRAPH,
    SEND,
    NOTIFICATION,
    FLASHBACK
  }

  private boolean isMuted = false;
  private MediaPlayer currentMediaPlayer = null;
  private final Map<SoundEffect, Media> mediaCache = new HashMap<>();

  public SoundEffectPlayer() {
    preloadSoundEffects();
  }

  public void preloadSoundEffects() {
    for (SoundEffect effect : SoundEffect.values()) {
      Media media = getSfxMedia(effect);
      if (media != null) {
        mediaCache.put(effect, media);
      }
    }
    System.out.println("Preloaded sfx!");
  }

  public void playSoundEffect(SoundEffect sfx) {
    if (!SFX_ENABLED || isMuted) {
      return;
    }

    // Stop current media player
    if (currentMediaPlayer != null) {
      currentMediaPlayer.stop();
      currentMediaPlayer.dispose();
    }

    // Play new sound effect
    Media media = mediaCache.get(sfx);
    if (media != null) {
      currentMediaPlayer = new MediaPlayer(media);
      currentMediaPlayer.play();
      currentMediaPlayer.setOnEndOfMedia(
          () -> {
            currentMediaPlayer.dispose();
            currentMediaPlayer = null;
          });
    }
  }

  private Media getSfxMedia(SoundEffect effect) {
    String url;
    // Determine the file name based on the sound effect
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
      case FLASHBACK:
        url = "flashback";
        break;
      default:
        // Do nothing
        return null;
    }

    try {
      return new Media(
          getClass().getResource(String.format("/sounds/sfx/%s.mp3", url)).toExternalForm());
    } catch (Exception e) {
      System.err.println("Failed to load sound effect: " + url);
      return null;
    }
  }

  public void stopCurrentSoundEffect() {
    if (currentMediaPlayer != null) {
      currentMediaPlayer.stop();
      currentMediaPlayer.dispose();
      currentMediaPlayer = null;
    }
  }

  public void setMuted(boolean muted) {
    this.isMuted = muted;
    if (muted && currentMediaPlayer != null) {
      stopCurrentSoundEffect();
    }
  }

  public boolean isMuted() {
    return isMuted;
  }

  public void toggleMute() {
    setMuted(!isMuted);
  }
}
