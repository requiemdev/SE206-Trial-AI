package nz.ac.auckland.se206.speech;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import javafx.concurrent.Task;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javazoom.jl.decoder.JavaLayerException;
import javazoom.jl.player.Player;
import nz.ac.auckland.apiproxy.config.ApiProxyConfig;
import nz.ac.auckland.apiproxy.exceptions.ApiProxyException;
import nz.ac.auckland.apiproxy.tts.TextToSpeechRequest;
import nz.ac.auckland.apiproxy.tts.TextToSpeechRequest.Provider;
import nz.ac.auckland.apiproxy.tts.TextToSpeechRequest.Voice;
import nz.ac.auckland.apiproxy.tts.TextToSpeechResult;

/** A utility class for converting text to speech using the specified API proxy. */
public class TextToSpeech {
  private static class TtsResult {
    private final List<Consumer<String>> onComplete = new ArrayList<>();
    private String audioUrl = null;

    public TtsResult() {
      // Default constructor
    }

    public TtsResult(String audioUrl) {
      this.audioUrl = audioUrl;
    }

    public void onComplete(Consumer<String> callback) {
      synchronized (this) {
        if (audioUrl != null) {
          callback.accept(audioUrl);
        } else {
          onComplete.add(callback);
        }
      }
    }

    public void complete(String audioUrl) {
      synchronized (this) {
        this.audioUrl = audioUrl;
        for (Consumer<String> callback : onComplete) {
          callback.accept(audioUrl);
        }
        onComplete.clear();
      }
    }
  }

  public static class TtsWaiter {
    private final List<Consumer<Boolean>> callbacks = new ArrayList<>();
    private boolean finishedSpeaking = false;
    private boolean cancelled = false;

    public void onComplete(Consumer<Boolean> callback) {
      synchronized (callbacks) {
        if (finishedSpeaking) {
          callback.accept(cancelled);
        } else {
          callbacks.add(callback);
        }
      }
    }

    public void complete(boolean cancelled) {
      synchronized (callbacks) {
        this.cancelled = cancelled;
        finishedSpeaking = true;
        for (Consumer<Boolean> callback : callbacks) {
          callback.accept(cancelled);
        }
        callbacks.clear();
      }
    }
  }

  private static final boolean CACHE_TO_FILES = true;

  private static final String CACHE_DIR = "./run/tts_cache/";

  private static final Map<String, TtsResult> ttsCache = new HashMap<>();

  private static MediaPlayer currentMediaPlayer = null;
  private static TtsWaiter currentTtsWaiter = null;

  private static String generateCacheFileName(String message) {
    message = message.trim();
    UUID uuid = UUID.nameUUIDFromBytes(message.getBytes());
    String high = Long.toHexString(uuid.getMostSignificantBits());
    String low = Long.toHexString(uuid.getLeastSignificantBits());
    return high + "-" + low + ".mp3";
  }

  private static String doTtsQuery(String message) {
    try {
      long requestStartTime = System.currentTimeMillis();
      ApiProxyConfig config = ApiProxyConfig.readConfig();
      Provider provider = Provider.GOOGLE;
      Voice voice = Voice.GOOGLE_EN_US_STANDARD_H;

      TextToSpeechRequest ttsRequest = new TextToSpeechRequest(config);
      ttsRequest.setText(message).setProvider(provider).setVoice(voice);

      TextToSpeechResult ttsResult = ttsRequest.execute();
      String audioUrl = ttsResult.getAudioUrl();
      long requestEndTime = System.currentTimeMillis();
      System.out.println(
          "TTS request for message: '"
              + message
              + "' took "
              + (requestEndTime - requestStartTime)
              + " ms, audio URL: "
              + audioUrl);

      if (CACHE_TO_FILES) {
        long saveStartTime = System.currentTimeMillis();
        String cacheFileName = CACHE_DIR + generateCacheFileName(message);
        Path cacheFilePath = Path.of(cacheFileName);
        // Check that parent directory exists
        if (!cacheFilePath.getParent().toFile().exists()) {
          cacheFilePath.getParent().toFile().mkdirs();
        }

        // Download the audio file and save it to the cache
        try (InputStream inputStream = new BufferedInputStream(new URL(audioUrl).openStream())) {
          Files.copy(inputStream, cacheFilePath);
          audioUrl = cacheFilePath.toUri().toString(); // Use the local file path
        } catch (IOException e) {
          throw new RuntimeException("Failed to save audio file to cache", e);
        }
        long saveEndTime = System.currentTimeMillis();

        System.out.println(
            "Saving audio file to cache took "
                + (saveEndTime - saveStartTime)
                + " ms, cached file: "
                + cacheFileName);
      }

      return audioUrl;
    } catch (ApiProxyException e) {
      throw new RuntimeException("Failed to get speech URL", e);
    }
  }

  private static String tryGetCachedFile(String message) {
    if (!CACHE_TO_FILES) {
      return null; // Caching to files is disabled
    }

    String baseName = generateCacheFileName(message);

    String candidateResource = "/sounds/" + baseName;
    // Check if the resource exists in the classpath
    URL resourceUrl = TextToSpeech.class.getResource(candidateResource);
    if (resourceUrl != null) {
      System.out.println("Used resource file: " + candidateResource);
      return resourceUrl.toString(); // Use the classpath resource
    }

    String cacheFileName = CACHE_DIR + baseName;
    Path cacheFilePath = Path.of(cacheFileName);

    if (Files.exists(cacheFilePath)) {
      System.out.println("Used cache file: " + cacheFileName);
      return cacheFilePath.toUri().toString(); // Use the local file path
    } else {
      return null; // No cached file found
    }
  }

  public static TtsResult load(String message) {
    TtsResult ttsResult;
    synchronized (ttsCache) {
      if (ttsCache.containsKey(message)) {
        return ttsCache.get(message);
      }

      String cachedFile = tryGetCachedFile(message);
      if (cachedFile != null) {
        // If cached file exists, use it
        ttsCache.put(message, new TtsResult(cachedFile));
        return ttsCache.get(message);
      }

      ttsResult = new TtsResult();
      ttsCache.put(message, ttsResult);
    }

    // Load the audio URL in a background thread
    Task<Void> backgroundTask =
        new Task<>() {
          @Override
          protected Void call() {
            String audioUrl = doTtsQuery(message);
            ttsResult.complete(audioUrl);
            return null;
          }
        };

    Thread backgroundThread = new Thread(backgroundTask);
    backgroundThread.setDaemon(true); // Ensure the thread does not prevent JVM shutdown
    backgroundThread.start();

    return ttsResult;
  }

  /**
   * Converts the given text to speech and plays the audio.
   *
   * @param text the text to be converted to speech
   * @throws IllegalArgumentException if the text is null or empty
   */
  public static TtsWaiter speak(String text) {
    if (text == null || text.isEmpty()) {
      throw new IllegalArgumentException("Text should not be null or empty");
    }

    TtsWaiter ttsWaiter = new TtsWaiter();

    // Get the message url
    Task<Void> task = new Task<>() {
      @Override
      protected Void call() {
        load(text)
            .onComplete(
                audioUrl -> {
                  // Run the audio playing in a new thread
                  if (currentMediaPlayer != null) {
                    currentMediaPlayer.stop();
                    currentMediaPlayer.dispose();
                    currentMediaPlayer = null;
                    ttsWaiter.complete(true); // Notify that speaking is cancelled
                    currentTtsWaiter = null; // Clear the current waiter
                  }

                  currentMediaPlayer = new MediaPlayer(new Media(audioUrl));
                  currentMediaPlayer.play();
                  currentTtsWaiter = ttsWaiter; // Store the current waiter for stopping
                  currentMediaPlayer.setOnEndOfMedia(
                      () -> {
                        currentMediaPlayer.dispose();
                        currentMediaPlayer = null;
                        ttsWaiter.complete(false); // Notify that speaking is finished
                      });
                });
        return null;
      }
    };

    Thread taskThread = new Thread(task);
    taskThread.setDaemon(true); // Ensure the thread does not prevent JVM shutdown
    taskThread.start();

    return ttsWaiter;
  }

  public static void stopSpeaking() {
    if (currentMediaPlayer != null) {
      currentMediaPlayer.stop();
      currentMediaPlayer.dispose();
      currentMediaPlayer = null;
      if (currentTtsWaiter != null) {
        currentTtsWaiter.complete(true); // Notify that speaking is cancelled
        currentTtsWaiter = null;
      }
    }
  }
}
