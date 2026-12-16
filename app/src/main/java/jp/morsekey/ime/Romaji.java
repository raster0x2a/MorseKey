package jp.morsekey.ime;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Incremental romanization. A Morse letter boundary is not a kana boundary. */
final class Romaji {
  private static final Map<String, String> TABLE = new HashMap<>();
  private static final Set<String> PREFIX = new HashSet<>();

  private static void add(String key, String value) {
    TABLE.put(key, value);
    for (int i = 1; i < key.length(); i++) PREFIX.add(key.substring(0, i));
  }

  private static void row(String base, String values) {
    String[] kana = values.split(" ");
    for (int i = 0; i < 5; i++) add(base + "aiueo".charAt(i), kana[i]);
  }

  static {
    row("", "あ い う え お");
    row("k", "か き く け こ");
    row("g", "が ぎ ぐ げ ご");
    row("s", "さ し す せ そ");
    row("z", "ざ じ ず ぜ ぞ");
    row("t", "た ち つ て と");
    row("d", "だ ぢ づ で ど");
    row("n", "な に ぬ ね の");
    row("h", "は ひ ふ へ ほ");
    row("b", "ば び ぶ べ ぼ");
    row("p", "ぱ ぴ ぷ ぺ ぽ");
    row("m", "ま み む め も");
    row("y", "や い ゆ いぇ よ");
    row("r", "ら り る れ ろ");
    row("w", "わ うぃ う うぇ を");
    row("c", "か し く せ こ");
    row("f", "ふぁ ふぃ ふ ふぇ ふぉ");
    row("j", "じゃ じ じゅ じぇ じょ");
    row("v", "ゔぁ ゔぃ ゔ ゔぇ ゔぉ");
    row("q", "くぁ くぃ く くぇ くぉ");
    row("sh", "しゃ し しゅ しぇ しょ");
    row("ch", "ちゃ ち ちゅ ちぇ ちょ");
    row("ts", "つぁ つぃ つ つぇ つぉ");
    row("th", "てゃ てぃ てゅ てぇ てょ");
    row("dh", "でゃ でぃ でゅ でぇ でょ");
    row("kw", "くぁ くぃ くぅ くぇ くぉ");
    row("gw", "ぐぁ ぐぃ ぐぅ ぐぇ ぐぉ");
    row("wh", "うぁ うぃ う うぇ うぉ");
    row("tw", "とぁ とぃ とぅ とぇ とぉ");
    row("dw", "どぁ どぃ どぅ どぇ どぉ");
    for (String pair : "kき gぎ sし zじ jじ cち tち dぢ nに hひ bび pぴ mみ rり fふ vゔ".split(" ")) {
      String base = pair.substring(0, 1) + "y", core = pair.substring(1);
      for (int i = 0; i < 5; i++) add(base + "aiueo".charAt(i), core + "ゃぃゅぇょ".charAt(i));
    }
    for (String prefix : new String[] {"x", "l"}) {
      row(prefix, "ぁ ぃ ぅ ぇ ぉ");
      add(prefix + "tu", "っ");
      add(prefix + "tsu", "っ");
      add(prefix + "ya", "ゃ");
      add(prefix + "yu", "ゅ");
      add(prefix + "yo", "ょ");
      add(prefix + "wa", "ゎ");
      add(prefix + "ka", "ゕ");
      add(prefix + "ke", "ゖ");
    }
    add("xn", "ん");
    add("n'", "ん");
    add("nn", "ん");
    add("-", "ー");
    add(",", "、");
    add(".", "。");
    add("!", "！");
    add("?", "？");
  }

  private String tail = "";
  // After NN, an additional vowel can reuse the second N (KONNICHIHA).
  private boolean reuseN;

  Romaji() {}

  private Romaji(Romaji other) {
    tail = other.tail;
    reuseN = other.reuseN;
  }

  Romaji copy() {
    return new Romaji(this);
  }

  void clear() {
    tail = "";
    reuseN = false;
  }

  boolean nasal() {
    return tail.equals("n");
  }

  boolean waiting() {
    return !tail.isEmpty();
  }

  String pending() {
    return tail.toUpperCase(Locale.ROOT);
  }

  boolean back() {
    reuseN = false;
    if (tail.isEmpty()) return false;
    tail = tail.substring(0, tail.length() - 1);
    return true;
  }

  String flush() {
    String out = nasal() ? "ん" : pending();
    clear();
    return out;
  }

  String push(char input) {
    char c = Character.toLowerCase(input);
    if (reuseN && "aiueoy".indexOf(c) >= 0) tail = "n";
    reuseN = false;
    tail += c;
    StringBuilder out = new StringBuilder();
    while (!tail.isEmpty()) {
      String match = TABLE.get(tail);
      if (match != null) {
        reuseN = tail.equals("nn");
        tail = "";
        out.append(match);
        break;
      }
      if (PREFIX.contains(tail)) break;
      char first = tail.charAt(0);
      if (first == 'n') out.append('ん');
      else if (tail.length() >= 2
          && "bcdfghjklmpqrstvwxyz".indexOf(first) >= 0
          && (first == tail.charAt(1) || tail.startsWith("tc"))) out.append('っ');
      else out.append(Character.toUpperCase(first));
      tail = tail.substring(1);
    }
    return out.toString();
  }
}
