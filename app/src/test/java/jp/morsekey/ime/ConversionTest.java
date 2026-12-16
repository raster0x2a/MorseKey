package jp.morsekey.ime;

import static jp.morsekey.ime.Board.*;
import static org.junit.Assert.*;

import android.graphics.*;
import android.os.Looper;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ja-rJP-w360dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ConversionTest {
  Board b;
  MorseService s;
  EditText e;
  EditorInfo info;
  InputConnection ic;

  void save(String n) throws Exception {
    if (System.getProperty("morse.screens") == null) return;
    b.measure(
        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST));
    b.layout(0, 0, b.getMeasuredWidth(), b.getMeasuredHeight());
    Bitmap pic = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
    b.draw(new Canvas(pic));
    try (FileOutputStream out = new FileOutputStream(n + ".png")) {
      pic.compress(Bitmap.CompressFormat.PNG, 100, out);
    }
  }

  @Before
  public void init() throws Exception {
    s = Robolectric.buildService(MorseService.class).create().get();
    s.options.data.edit().clear().putBoolean("hira", true).apply();
    s.onStartInput(new EditorInfo(), false);
    b = (Board) s.onCreateInputView();
    e = new EditText(s);
    info = new EditorInfo();
    ic = e.onCreateInputConnection(info);
    ReflectionHelpers.setField(s, "mStartedInputConnection", ic);
    s.onStartInputView(info, false);
    assertTrue("offline dictionary", s.word.enabled());
  }

  void key(int... ids) {
    for (int id : ids) b.keys[id].performClick();
  }

  void idle(int ms) {
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms, TimeUnit.MILLISECONDS);
  }

  String text() {
    return e.getText().toString();
  }

  void type(String kana) {
    for (char ch : KanaConverter.script(kana, false).toCharArray()) {
      String code = null;
      for (Map.Entry<String, String> pair : Morse.WABUN.entrySet())
        if (pair.getValue().charAt(0) == ch) code = pair.getKey();
      assertNotNull(code);
      for (char symbol : code.toCharArray()) key(symbol == '-' ? DASH : DOT);
      key(OK);
    }
  }

  @Test
  public void tapAndAccept() throws Exception {
    type("はし");
    assertEquals("はし", text());
    assertTrue(s.word.choices().contains("橋"));
    assertTrue(s.word.choices().contains("箸"));
    b.suggestions.getChildAt(s.word.choices().indexOf("箸")).performClick();
    idle(2000);
    assertEquals("箸", text());
    assertFalse(s.word.active());
    key(SPACE);
    assertEquals("箸 ", text());
  }

  @Test
  public void timedConversionAndUndo() throws Exception {
    type("にほん");
    idle(1099);
    assertEquals("にほん", text());
    idle(1);
    assertEquals("日本", text());
    key(DELETE);
    idle(2000);
    assertEquals("にほん", text());
    key(DELETE);
    assertEquals("にほ", text());
    type("んこ゛");
    idle(1101);
    assertEquals("日本語", text());
    key(ENTER);
    assertEquals("日本語", text());
    assertFalse(s.word.active());
  }

  @Test
  public void swappedAndCycle() throws Exception {
    assertSame(b.keys[DASH], b.pads.getChildAt(0));
    b.keys[MODE].performLongClick();
    assertTrue(s.options.swapped());
    assertSame(b.keys[DOT], b.pads.getChildAt(0));
    save("swapped");
    b.pads.getChildAt(0).performClick();
    b.pads.getChildAt(1).performClick();
    key(OK);
    assertEquals("い", text());
    key(DELETE);
    type("かんし゛");
    idle(1200);
    assertEquals("漢字", text());
    save("converted");
    key(SPACE);
    assertEquals("感じ", text());
    save("second");
    key(OK);
    assertFalse(s.word.active());
    assertEquals("感じ", text());
    type("はし");
    idle(1200);
    save("hashi");
    b.keys[SPACE].performLongClick();
    assertEquals("感じ橋 ", text());
  }

  @Test
  public void manual() {
    s.options.data.edit().putBoolean("convert", false).apply();
    type("にほん");
    idle(3000);
    assertEquals("にほん", text());
    key(SPACE);
    assertEquals("日本", text());
    key(OK);
    key(SCRIPT);
    type("はし");
    assertEquals("日本ハシ", text());
    s.choose("橋");
    assertEquals("日本橋", text());
  }

  @Test
  public void pauseOnChart() {
    type("にほん");
    key(CHART);
    idle(2500);
    assertEquals("にほん", text());
    key(CHART);
    idle(1200);
    assertEquals("日本", text());
    type("こ゛");
    idle(1200);
    assertEquals("日本語", text());
  }

  @Test
  public void moveOrClose() {
    type("にほん");
    e.setSelection(0);
    s.onUpdateSelection(3, 3, 0, 0, 0, 3);
    idle(2000);
    assertEquals("にほん", text());
    assertFalse(s.word.active());
    type("はし");
    s.onFinishInputView(true);
    idle(2000);
    assertEquals("はしにほん", text());
    assertFalse(s.word.active());
  }

  @Test
  public void passwordAndNoSuggestions() {
    for (int mode :
        new int[] {
          InputType.TYPE_TEXT_VARIATION_PASSWORD,
          InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
          InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
          InputType.TYPE_TEXT_VARIATION_URI,
          InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
          InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }) {
      info.inputType = InputType.TYPE_CLASS_TEXT | mode;
      assertFalse(MorseService.allowsConversion(info));
    }
    s.onStartInputView(info, false);
    type("にほん");
    idle(1400);
    assertFalse(s.word.active());
    assertEquals("にほん", text());
  }

  @Test
  public void settingsDuringInput() {
    s.options.data.edit().putInt("wordDelay", 1800).apply();
    type("はし");
    idle(1799);
    assertEquals("はし", text());
    idle(1);
    assertEquals("橋", text());
    s.options.data.edit().putBoolean("candidates", false).apply();
    type("はし");
    idle(2000);
    assertEquals("橋はし", text());
    assertFalse(s.word.active());
    s.options.data.edit().putBoolean("candidates", true).putBoolean("swap", true).apply();
    assertSame(b.keys[DOT], b.pads.getChildAt(0));
    type("はし");
    idle(2000);
    assertEquals("橋はし橋", text());
  }

  @Test
  public void dakutenSmallAndRollback() {
    type("は゜");
    assertEquals("ぱ", text());
    key(OK);
    type("つ");
    b.keys[SCRIPT].performLongClick();
    assertEquals("ぱっ", text());
    key(DELETE);
    type("はし");
    key(DOT);
    idle(400);
    assertEquals("ぱはし", text());
    key(DELETE);
    assertEquals("ぱはし", text());
    key(OK);
    idle(1500);
    assertEquals("ぱはし", text());
  }

  @Test
  public void phrases() throws Exception {
    KanaConverter c = Dictionary.get(s.getAssets());
    assertEquals("私は学生です", c.convert("わたしはがくせいです").best);
    assertEquals("今日は雨です", c.convert("キョウハアメデス").best);
    assertTrue(c.convert("かみ").words.contains("髪"));
    assertEquals("天気予報", c.convert("てんきよほう").best);
  }

  private void startLatin() {
    key(MODE);
    assertFalse(b.m.japanese);
    assertFalse(s.romanMode());
    b.keys[SCRIPT].performLongClick();
    assertTrue(s.romanMode());
  }

  private void latin(String letters) {
    for (char c : letters.toUpperCase(Locale.ROOT).toCharArray()) {
      String code = null;
      for (Map.Entry<String, String> p : Morse.LATIN.entrySet())
        if (p.getValue().charAt(0) == c) code = p.getKey();
      assertNotNull(code);
      for (char symbol : code.toCharArray()) key(symbol == '-' ? DASH : DOT);
      key(OK);
    }
  }

  @Test
  public void romanExample() throws Exception {
    startLatin();
    latin("OUBUNDE");
    idle(1150);
    assertEquals("欧文で", text());
    key(OK);
    latin("RO-MAJI");
    idle(1150);
    assertEquals("欧文でローマ字", text());
    save("roman-word");
    latin("HENKAN");
    idle(1150);
    assertEquals("欧文でローマ字変換", text());
    key(OK);
    latin("SITE");
    idle(1150);
    assertEquals("欧文でローマ字変換して", text());
  }

  @Test
  public void romanWithoutSuggestions() {
    info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
    s.onStartInputView(info, false);
    startLatin();
    latin("GAKK");
    assertEquals("がっ", text());
    s.onUpdateSelection(1, 1, 2, 2, -1, -1);
    latin("OU");
    idle(1500);
    assertEquals("がっこう", text());
    assertFalse(s.word.active());
  }

  @Test
  public void romanFromSignals() throws Exception {
    startLatin();
    save("roman-idle");
    key(DASH, DOT, DASH);
    idle(850);
    assertEquals("K", s.pendingRoman());
    assertEquals("", text());
    idle(5000);
    assertEquals("K", s.pendingRoman());
    key(DOT, DASH);
    save("roman-ka");
    idle(850);
    assertEquals("か", text());
    latin("NJI");
    assertEquals("かんじ", text());
    idle(1100);
    assertEquals("漢字", text());
    save("roman-kanji");
    b.suggestions.getChildAt(s.word.choices().indexOf("感じ")).performClick();
    assertEquals("感じ", text());
    assertFalse(s.word.active());
    latin("NIHON");
    idle(1200);
    assertEquals("感じ日本", text());
    latin("GO");
    idle(1200);
    assertEquals("感じ日本語", text());
    save("roman-nihongo");
  }

  @Test
  public void nCanBeRevised() {
    startLatin();
    latin("NIHON");
    idle(1800);
    assertEquals("日本", text());
    latin("A");
    assertEquals("にほな", text());
    key(OK);
    latin("KONNICHIHA");
    assertEquals("にほなこんにちは", text());
    key(OK);
    latin("NYAN");
    assertEquals("にほなこんにちはにゃん", text());
    key(OK);
    latin("KAN'I");
    assertEquals("にほなこんにちはにゃんかんい", text());
  }

  @Test
  public void romajiScriptAndDirect() {
    startLatin();
    key(SCRIPT);
    latin("RO-MAJI");
    assertEquals("ローマジ", text());
    b.keys[SCRIPT].performLongClick();
    assertFalse(s.romanMode());
    latin("KA");
    assertEquals("ローマジKA", text());
    key(SCRIPT);
    latin("KA");
    assertEquals("ローマジKAka", text());
    b.keys[SCRIPT].performLongClick();
    key(SCRIPT);
    latin("SITE");
    assertEquals("ローマジKAkaして", text());
    key(OK, MODE);
    type("い");
    assertEquals("ローマジKAkaしてい", text());
  }

  @Test
  public void directKanaWithDictionaryOff() {
    startLatin();
    s.options.data.edit().putBoolean("candidates", false).apply();
    latin("HENKAN");
    key(OK);
    assertEquals("へんかん", text());
    latin("GAKKOU");
    assertEquals("へんかんがっこう", text());
    latin("N");
    key(SPACE);
    assertEquals("へんかんがっこうん ", text());
  }

  @Test
  public void romanDeleteAndFocus() {
    startLatin();
    latin("SH");
    key(DASH, DELETE);
    assertEquals("SH", s.pendingRoman());
    key(DELETE);
    assertEquals("S", s.pendingRoman());
    latin("U");
    assertEquals("す", text());
    latin("N");
    key(DELETE);
    assertEquals("す", text());
    latin("K");
    assertEquals("K", s.pendingRoman());
    s.onFinishInputView(true);
    s.onStartInputView(info, false);
    latin("A");
    assertEquals("すあ", text());
    key(OK);
    info.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    s.onStartInputView(info, false);
    assertFalse(s.romanMode());
    latin("KA");
    assertEquals("すあKA", text());
  }

  @Test
  public void romanSettingsAndTimers() {
    key(MODE);
    s.options.data.edit().putBoolean("romaji", true).apply();
    assertTrue(s.romanMode());
    latin("NIH");
    idle(3000);
    assertEquals("に", text());
    assertEquals("H", s.pendingRoman());
    key(CHART);
    idle(1800);
    key(CHART);
    latin("ON");
    idle(1200);
    assertEquals("日本", text());
    key(DELETE);
    assertEquals("にほん", text());
    key(OK);
    latin("KYOU");
    assertEquals("にほんきょう", text());
    key(SPACE);
    assertEquals("にほん今日", text());
  }
}
