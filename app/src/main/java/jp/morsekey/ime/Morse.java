package jp.morsekey.ime;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** The chart, prefix checks and decoding all use the same codebook. */
final class Morse {
  static final Map<String, String> WABUN = table(true);
  static final Map<String, String> LATIN = table(false);

  private static Map<String, String> table(boolean jp) {
    Map<String, String> codes = new LinkedHashMap<>();
    if (jp) {
      add(codes, "アイウエオ", "--.-- .- ..- -.--- .-...");
      add(codes, "カキクケコ", ".-.. -.-.. ...- -.-- ----");
      add(codes, "サシスセソ", "-.-.- --.-. ---.- .---. ---.");
      add(codes, "タチツテト", "-. ..-. .--. .-.-- ..-..");
      add(codes, "ナニヌネノ", ".-. -.-. .... --.- ..--");
      add(codes, "ハヒフヘホ", "-... --..- --.. . -..");
      add(codes, "マミムメモ", "-..- ..-.- - -...- -..-.");
      add(codes, "ヤユヨ", ".-- -..-- --");
      add(codes, "ラリルレロ", "... --. -.--. --- .-.-");
      add(codes, "ワヰヱヲン", "-.- .-..- .--.. .--- .-.-.");
      add(codes, "゛゜ー、」（）", ".. ..--. .--.- .-.-.- .-.-.. -.--.- .-..-.");
    } else {
      add(codes, "ABCDEFGHIJKLM", ".- -... -.-. -.. . ..-. --. .... .. .--- -.- .-.. --");
      add(codes, "NOPQRSTUVWXYZ", "-. --- .--. --.- .-. ... - ..- ...- .-- -..- -.-- --..");
      add(
          codes,
          ".,:?'-/()\"=+@",
          ".-.-.- --..-- ---... ..--.. .----. -....- -..-. -.--. -.--.- .-..-. -...- .-.-. .--.-.");
      add(codes, "!&_", "-.-.-- .-... ..--.-");
    }
    add(codes, "1234567890", ".---- ..--- ...-- ....- ..... -.... --... ---.. ----. -----");
    return Collections.unmodifiableMap(codes);
  }

  private static void add(Map<String, String> codes, String chars, String patterns) {
    String[] keys = patterns.split(" ");
    if (keys.length != chars.length()) throw new IllegalStateException(chars);
    for (int i = 0; i < keys.length; i++)
      if (codes.put(keys[i], chars.substring(i, i + 1)) != null)
        throw new IllegalStateException(keys[i]);
  }

  static String format(String letter, boolean hira, boolean lower) {
    if (letter == null) return null;
    char c = letter.charAt(0);
    if (hira && c >= 'ァ' && c <= 'ヶ') return String.valueOf((char) (c - 96));
    if (lower && c >= 'A' && c <= 'Z') return String.valueOf(Character.toLowerCase(c));
    return letter;
  }

  static String voiced(char last, boolean semi) {
    String from = semi ? "はひふへほハヒフヘホ" : "うかきくけこさしすせそたちつてとはひふへほウカキクケコサシスセソタチツテトハヒフヘホワヰヱヲ";
    String to = semi ? "ぱぴぷぺぽパピプペポ" : "ゔがぎぐげござじずぜぞだぢづでどばびぶべぼヴガギグゲゴザジズゼゾダヂヅデドバビブベボヷヸヹヺ";
    int idx = from.indexOf(last);
    return idx < 0 ? null : to.substring(idx, idx + 1);
  }

  static String small(char c) {
    String big = "あいうえおつやゆよわかけアイウエオツヤユヨワカケ";
    String tiny = "ぁぃぅぇぉっゃゅょゎゕゖァィゥェォッャュョヮヵヶ";
    int i = big.indexOf(c), j = tiny.indexOf(c);
    return i >= 0 ? tiny.substring(i, i + 1) : j >= 0 ? big.substring(j, j + 1) : null;
  }

  boolean japanese = true, hiragana = false, lowercase = false;
  String sequence = "";

  Map<String, String> codes() {
    return japanese ? WABUN : LATIN;
  }

  String candidate() {
    return format(codes().get(sequence), hiragana, lowercase);
  }

  boolean append(char signal) {
    String next = sequence + signal;
    for (String code : codes().keySet()) {
      if (code.startsWith(next)) {
        sequence = next;
        return true;
      }
    }
    return false;
  }

  boolean undo() {
    if (sequence.isEmpty()) return false;
    sequence = sequence.substring(0, sequence.length() - 1);
    return true;
  }

  void clear() {
    sequence = "";
  }
}
