package nz.ac.auckland.se206.util;

import java.util.ArrayList;
import java.util.List;

public class DynamicValue<T> {
  public interface Callback<T> {
    boolean accept(T oldValue, T newValue);
  }

  private final List<Callback<T>> updateCallbacks = new ArrayList<>();
  private T value;

  public DynamicValue() {
    this(null);
  }

  public DynamicValue(T initial) {
    value = initial;
  }

  public T getValue() {
    return value;
  }

  public T setValue(T newValue) {
    this.callAllCallbacks(value, newValue);
    T oldValue = value;
    this.value = newValue;
    return oldValue;
  }

  public void addCallback(Callback<T> callback, boolean callImmediately) {
    if (!callImmediately || callback.accept(null, value)) {
      this.updateCallbacks.add(callback);
    }
  }

  public void addCallback(Callback<T> callback) {
    this.addCallback(callback, false);
  }

  private void callAllCallbacks(T oldValue, T newValue) {
    this.updateCallbacks.removeIf(callback -> !callback.accept(oldValue, newValue));
  }
}
