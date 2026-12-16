package jp.morsekey.ime;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Read-only IPADIC index. Each path ends at a kana boundary, with a POS id. */
final class KanaConverter {
  static final int LIMIT = 32;
  private static final int WIDTH = 16;
  private final ByteBuffer data;
  private final int tags, count, index, start;

  KanaConverter(ByteBuffer buffer) {
    data = buffer.asReadOnlyBuffer();
    if (data.getInt(0) != 0x4d4b3031) throw new IllegalArgumentException("dictionary format");
    tags = data.getInt(4);
    count = data.getInt(8);
    index = 12 + 2 * tags * tags;
    start = index + count * 4;
  }

  static boolean isKana(char c) {
    return (c >= 'ぁ' && c <= 'ゖ') || (c >= 'ァ' && c <= 'ヶ') || c == 'ー';
  }

  static String script(String text, boolean hira) {
    StringBuilder result = new StringBuilder();
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (hira && c >= 'ァ' && c <= 'ヶ') c -= 96;
      if (!hira && c >= 'ぁ' && c <= 'ゖ') c += 96;
      result.append(c);
    }
    return result.toString();
  }

  private int cost(int prev, int cur) {
    return data.getShort(12 + 2 * (prev * tags + cur));
  }

  /** Positive means an exact key, -1 means a possible prefix, zero ends a branch. */
  private int find(byte[] input, int off, int length) {
    int low = 0, high = count - 1;
    boolean prefix = false;
    while (low <= high) {
      int mid = (low + high) >>> 1, pos = start + data.getInt(index + 4 * mid);
      int n = data.get(pos++), cmp = 0;
      for (int i = 0; i < Math.min(n, length); i++) {
        cmp = data.get(pos + i) - input[off + i];
        if (cmp != 0) break;
      }
      if (cmp == 0) {
        if (length == n) return pos + n;
        if (length < n) prefix = true;
        cmp = n - length;
      }
      if (cmp < 0) low = mid + 1;
      else high = mid - 1;
    }
    return prefix ? -1 : 0;
  }

  private static final class Path {
    final String text;
    final int tag, score;
    final boolean unknown;

    Path(String t, int id, int s, boolean u) {
      text = t;
      tag = id;
      score = s;
      unknown = u;
    }
  }

  // Only short, high-frequency ambiguous readings need explicit preferences.
  private static final Map<String, String[]> COMMON = new HashMap<>();

  static {
    String[] rows = {
      "ねこ 猫 ネコ",
      "いぬ 犬 イヌ",
      "きょうと 京都 教徒",
      "おおさか 大阪",
      "きょうは 今日は 教派",
      "あしたは 明日は",
      "きのうは 昨日は",
      "かんじへんかん 漢字変換",
      "かなかんじへんかん かな漢字変換",
      "あいうえお あいうえお アイウエオ",
      "あい 愛 藍 相",
      "にほん 日本 二本",
      "にっぽん 日本",
      "にほんご 日本語",
      "にほんじん 日本人",
      "にほんごにゅうりょく 日本語入力",
      "とうきょう 東京",
      "きょう 今日 京 教 強",
      "あした 明日",
      "あす 明日",
      "きのう 昨日 機能",
      "いま 今 居間",
      "あさ 朝 麻",
      "よる 夜 寄る",
      "ひる 昼",
      "てんき 天気 転機",
      "あめ 雨 飴",
      "はし 橋 箸 端",
      "かみ 紙 神 髪 上",
      "はな 花 鼻 華",
      "かんじ 漢字 感じ 幹事",
      "へんかん 変換 返還",
      "こうしょう 交渉 高尚 校章 工廠",
      "きしゃ 記者 汽車 貴社 帰社",
      "せいかく 性格 正確",
      "こうえん 公園 講演 公演",
      "かえる 帰る 変える 替える 蛙",
      "きく 聞く 聴く 菊",
      "あう 会う 合う 遭う",
      "かく 書く 描く 各 角",
      "ひと 人",
      "わたし 私",
      "ぼく 僕",
      "かれ 彼",
      "ともだち 友達",
      "なまえ 名前",
      "じかん 時間",
      "えき 駅",
      "でんしゃ 電車",
      "でんわ 電話",
      "がっこう 学校",
      "かいしゃ 会社",
      "しごと 仕事",
      "おはよう おはよう お早う",
      "こんにちは こんにちは 今日は",
      "こんばんは こんばんは 今晩は",
      "ありがとう ありがとう 有難う",
      "ありがとうございます ありがとうございます 有難うございます",
      "おねがいします お願いします",
      "よろしく よろしく 宜しく",
      "よろしくおねがいします よろしくお願いします",
      "おつかれさまです お疲れ様です",
      "りょうかい 了解 領海",
      "だいじょうぶ 大丈夫",
      "おやすみ おやすみ お休み",
      "です です",
      "ます ます",
      "はい はい 灰",
      "いいえ いいえ",
      "する する",
      "これ これ",
      "それ それ",
      "ろーまじ ローマ字",
      "ろまじ ローマ字",
      "して して 仕手",
      "できる できる 出来る",
      "ように ように 様に",
      "ください ください 下さい",
      "したい したい",
      "できた できた 出来た",
      "もーるす モールス",
      "もーるすしんごう モールス信号",
      "きーぼーど キーボード",
      "てすと テスト",
      "すまほ スマホ",
      "あんどろいど Android アンドロイド",
      "あぷり アプリ",
      "ぷろぐらむ プログラム",
      "にゅうりょく 入力",
      "せってい 設定",
      "しんごう 信号",
      "じどうへんかん 自動変換",
      "じどう 自動 児童",
      "かな かな 仮名",
      "わぶん 和文",
      "おうぶん 欧文",
      "ひらがな ひらがな 平仮名",
      "かたかな カタカナ 片仮名"
    };
    for (String row : rows) {
      String[] parts = row.split(" ");
      COMMON.put(parts[0], Arrays.copyOfRange(parts, 1, parts.length));
    }
  }

  static final class Result {
    final List<String> words;
    final String best;

    Result(List<String> choices, String best) {
      this.words = choices;
      this.best = best;
    }
  }

  private void offer(
      List<Path> dest, Path left, String word, int tag, int cost, boolean unknown, int endCost) {
    int score = left.score + cost + cost(left.tag, tag) + endCost;
    if (dest.size() == WIDTH && dest.get(WIDTH - 1).score <= score) return;
    int i = 0;
    String text = left.text + word;
    for (int k = 0; k < dest.size(); k++) {
      Path other = dest.get(k);
      if (other.text.equals(text) && other.tag == tag) {
        if (other.score <= score) return;
        dest.remove(k);
        break;
      }
    }
    while (i < dest.size() && dest.get(i).score <= score) i++;
    dest.add(i, new Path(text, tag, score, unknown || left.unknown));
    if (dest.size() > WIDTH) dest.remove(WIDTH);
  }

  Result convert(String raw) {
    String hira = script(raw, true), kata = script(raw, false);
    int n = hira.length();
    if (n == 0 || n > LIMIT) return new Result(Collections.singletonList(raw), raw);
    byte[] key = new byte[n];
    List<List<Path>> beam = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      char c = hira.charAt(i);
      key[i] = (byte) (c == 'ー' ? 127 : c - 0x3040);
      beam.add(new ArrayList<>());
    }
    beam.add(new ArrayList<>());
    beam.get(0).add(new Path("", 0, 0, false));
    List<Path> single = new ArrayList<>();
    for (int i = 0; i < n; i++) {
      List<Path> prev = beam.get(i);
      for (int j = i + 1; j <= n; j++) {
        int pos = find(key, i, j - i);
        if (pos == 0) break;
        if (pos < 0) continue;
        int entries = data.get(pos++);
        String[] pref = COMMON.get(hira.substring(i, j));
        for (int k = 0; k < entries; k++) {
          int tag = data.getShort(pos),
              weight = data.getShort(pos + 2),
              len = data.get(pos + 4) & 255;
          pos += 5;
          byte[] word = new byte[len];
          for (int a = 0; a < len; a++) word[a] = data.get(pos + a);
          pos += len;
          String value = new String(word, StandardCharsets.UTF_8);
          if (pref != null && value.equals(pref[0])) weight -= 2800;
          int endCost = j == n ? cost(tag, 0) : 0;
          if (i == 0 && j == n)
            single.add(new Path(value, tag, weight + cost(0, tag) + endCost, false));
          for (Path left : prev) offer(beam.get(j), left, value, tag, weight, false, endCost);
        }
      }
      for (Path left : prev)
        offer(beam.get(i + 1), left, raw.substring(i, i + 1), 0, 12500, true, 0);
    }
    single.sort(Comparator.comparingInt(p -> p.score));
    List<Path> full = beam.get(n);
    LinkedHashSet<String> list = new LinkedHashSet<>();
    String[] common = COMMON.get(hira);
    if (common != null) Collections.addAll(list, common);
    Path winner = full.get(0);
    if (!single.isEmpty() && single.get(0).score <= winner.score + 2000) winner = single.get(0);
    String best = common != null ? common[0] : winner.text;
    if (n < 2
        || (common == null
            && (winner.unknown
                || (single.isEmpty() && n < 4)
                || (n <= 3 && winner.score > 7000)
                || winner.score > 5500 * n))) best = raw;
    list.add(winner.text);
    for (int i = 0; i < Math.min(2, single.size()); i++) list.add(single.get(i).text);
    list.add(raw);
    list.add(hira);
    list.add(kata);
    for (Path p : single) list.add(p.text);
    for (Path p : full) list.add(p.text);
    List<String> words = new ArrayList<>(list);
    return new Result(words.subList(0, Math.min(18, words.size())), best);
  }
}
