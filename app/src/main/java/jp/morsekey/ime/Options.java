package jp.morsekey.ime;

import android.content.Context;
import android.content.SharedPreferences;

final class Options {
  static final int DEFAULT_DELAY = 850;
  final SharedPreferences data;

  Options(Context c) {
    data = c.getSharedPreferences("morse", Context.MODE_PRIVATE);
  }

  int delay() {
    return data.getInt("delay", DEFAULT_DELAY);
  }

  boolean haptic() {
    return data.getBoolean("haptic", true);
  }

  int conversionDelay() {
    return data.getInt("wordDelay", 1100);
  }

  boolean romaji() {
    return data.getBoolean("romaji", false);
  }

  boolean romanHira() {
    return data.getBoolean("romanHira", true);
  }

  boolean swapped() {
    return data.getBoolean("swap", false);
  }

  boolean candidates() {
    return data.getBoolean("candidates", true);
  }

  boolean convert() {
    return candidates() && data.getBoolean("convert", true);
  }

  void restore(Morse m) {
    m.japanese = data.getBoolean("jp", true);
    m.hiragana = data.getBoolean("hira", false);
    m.lowercase = data.getBoolean("lower", false);
  }

  void save(Morse m) {
    data.edit()
        .putBoolean("jp", m.japanese)
        .putBoolean("hira", m.hiragana)
        .putBoolean("lower", m.lowercase)
        .apply();
  }
}
