package jp.morsekey.ime;

import android.view.inputmethod.InputConnection;
import java.util.*;

/** The backing kana never change when a different spelling is previewed. */
final class Composition {
  private KanaConverter converter;
  private String reading = "", shown = "";
  private KanaConverter.Result suggestions;
  private boolean manual;
  private List<String> choices = Collections.emptyList();

  void enable(KanaConverter value) {
    converter = value;
  }

  boolean enabled() {
    return converter != null;
  }

  boolean active() {
    return !reading.isEmpty();
  }

  String shown() {
    return shown;
  }

  String reading() {
    return reading;
  }

  List<String> choices() {
    return choices;
  }

  boolean canPreview() {
    return active() && !manual && reading.equals(shown) && !reading.equals(suggestions.best);
  }

  void clear() {
    reading = shown = "";
    manual = false;
    suggestions = null;
    choices = Collections.emptyList();
  }

  void finish(InputConnection ic) {
    boolean wasActive = active();
    clear();
    if (wasActive && ic != null) ic.finishComposingText();
  }

  private boolean update(InputConnection ic, String value) {
    if (!ic.setComposingText(value, 1)) return false;
    reading = shown = value;
    manual = false;
    suggestions = converter.convert(value);
    // Keep the original within reach even for readings with many homophones.
    ArrayList<String> next = new ArrayList<>(suggestions.words);
    if (next.indexOf(value) > 2) {
      next.remove(value);
      next.add(2, value);
    }
    choices = Collections.unmodifiableList(next);
    return true;
  }

  boolean append(InputConnection ic, String letter) {
    if (reading.length() + letter.length() > KanaConverter.LIMIT) finish(ic);
    if (update(ic, reading + letter)) return true;
    finish(ic);
    converter = null;
    return ic.commitText(letter, 1);
  }

  boolean replaceFinalN(InputConnection ic, String kana) {
    if (!active() || kana.isEmpty()) return false;
    String prefix = reading.substring(0, reading.length() - 1);
    if (prefix.length() + kana.length() <= KanaConverter.LIMIT) return update(ic, prefix + kana);
    if (!ic.commitText(prefix, 1)) return false;
    clear();
    return append(ic, kana);
  }

  boolean modify(InputConnection ic, String mark) {
    if (!active()) return false;
    char c = reading.charAt(reading.length() - 1);
    String modified = mark == null ? Morse.small(c) : Morse.voiced(c, mark.equals("゜"));
    return modified != null && update(ic, reading.substring(0, reading.length() - 1) + modified);
  }

  boolean preview(InputConnection ic, String value) {
    if (ic == null || !active() || !choices.contains(value)) return false;
    if (!shown.equals(value) && !ic.setComposingText(value, 1)) return false;
    shown = value;
    manual = true;
    return true;
  }

  void auto(InputConnection ic) {
    if (canPreview()) preview(ic, suggestions.best);
  }

  void cycle(InputConnection ic) {
    int i = reading.equals(shown) && !manual ? -1 : choices.indexOf(shown);
    String next = choices.get((i + 1) % choices.size());
    if (next.equals(shown) && choices.size() > 1) next = choices.get((i + 2) % choices.size());
    preview(ic, next);
  }

  boolean choose(InputConnection ic, String value) {
    if (!active() || ic == null || !choices.contains(value)) return false;
    if (!ic.commitText(value, 1)) return false;
    clear();
    return true;
  }

  void backspace(InputConnection ic) {
    if (!reading.equals(shown)) {
      preview(ic, reading);
      return;
    }
    if (reading.length() == 1) {
      if (ic.commitText("", 1)) clear();
    } else if (update(ic, reading.substring(0, reading.length() - 1))) {
      manual = true;
    }
  }
}
