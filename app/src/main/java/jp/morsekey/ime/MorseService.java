package jp.morsekey.ime;

import static jp.morsekey.ime.Board.*;

import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.*;
import java.io.IOException;

public final class MorseService extends InputMethodService {
  private final Morse model = new Morse();
  final Composition word = new Composition();
  private Romaji roman = new Romaji();
  // Only replace an N within the composing span we own, never committed editor text.
  private boolean provisionalN;
  private boolean romanField;

  boolean romanMode() {
    return romanField && !model.japanese && options.romaji();
  }

  String pendingRoman() {
    return roman.pending();
  }

  boolean romanWaiting() {
    return roman.waiting() && !(provisionalN && roman.nasal());
  }

  private void resetRoman() {
    roman.clear();
    provisionalN = false;
  }

  String romanPreview(String morse) {
    if (!romanMode() || morse == null) return "";
    Romaji next = roman.copy();
    String result = next.push(morse.charAt(0));
    if (provisionalN && result.startsWith("ん")) result = result.substring(1);
    if (next.nasal()) result += "ん";
    else result += next.pending();
    return KanaConverter.script(result, options.romanHira());
  }

  private final Handler timer = new Handler(Looper.getMainLooper());
  private final Runnable timeout = () -> commit();
  private final Runnable convert = this::autoConvert;

  private void autoConvert() {
    if (active
        && !romanWaiting()
        && word.canPreview()
        && model.sequence.isEmpty()
        && board != null
        && !board.showing()
        && options.convert()) {
      word.auto(getCurrentInputConnection());
      board.refresh(0);
    }
  }

  Options options;
  private Board board;
  private boolean active;

  private boolean textField;
  private final android.content.SharedPreferences.OnSharedPreferenceChangeListener settingsChanged =
      (prefs, key) -> {
        if (!active || board == null || key == null) return;
        switch (key) {
          case "romaji":
            if (!model.japanese) {
              finish();
              schedule();
            }
            return;
          case "candidates":
            if (!options.candidates()) finish();
            configureDictionary();
            return;
          case "delay":
          case "wordDelay":
          case "swap":
          case "convert":
          case "haptic":
            schedule();
            break;
        }
      };

  @Override
  public void onCreate() {
    super.onCreate();
    options = new Options(this);
    options.data.registerOnSharedPreferenceChangeListener(settingsChanged);
    options.restore(model);
  }

  @Override
  public boolean onEvaluateFullscreenMode() {
    return false;
  }

  @Override
  public View onCreateInputView() {
    board = new Board(this, model);
    board.refresh(0);
    return board;
  }

  @Override
  public void onStartInput(EditorInfo info, boolean restarting) {
    super.onStartInput(info, restarting);
    reset();
    options.restore(model);
  }

  static boolean allowsConversion(EditorInfo info) {
    if (info == null
        || (info.inputType & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT
        || (info.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) return false;
    switch (info.inputType & InputType.TYPE_MASK_VARIATION) {
      case InputType.TYPE_TEXT_VARIATION_PASSWORD:
      case InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD:
      case InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD:
      case InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS:
      case InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS:
      case InputType.TYPE_TEXT_VARIATION_URI:
        return false;
      default:
        return true;
    }
  }

  @Override
  public void onStartInputView(EditorInfo info, boolean restarting) {
    super.onStartInputView(info, restarting);
    active = true;
    textField = allowsConversion(info);
    // NO_SUGGESTIONS suppresses the dictionary, but still allows kana keyboard input.
    romanField = textField;
    if (info != null && (info.inputType & InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) {
      EditorInfo plain = new EditorInfo();
      plain.inputType = info.inputType & ~InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
      romanField = allowsConversion(plain);
    }
    configureDictionary();
  }

  private void configureDictionary() {
    word.enable(null);
    boolean unavailable = false;
    if (options.candidates() && textField) {
      try {
        word.enable(Dictionary.get(getAssets()));
      } catch (IOException | IllegalArgumentException ex) {
        unavailable = true;
      }
    }
    schedule();
    if (unavailable && board != null) board.hint("辞書を開けないため、直接入力します");
  }

  private void reset() {
    active = false;
    pause();
    resetRoman();
    model.clear();
    word.clear();
    word.enable(null);
    if (board != null) board.reset();
  }

  private void finish() {
    resetRoman();
    word.finish(getCurrentInputConnection());
  }

  private boolean flushRoman(InputConnection ic) {
    if (!roman.waiting()) {
      resetRoman();
      return true;
    }
    boolean covered = provisionalN;
    String rest = roman.flush();
    provisionalN = false;
    if (covered && rest.equals("ん")) return true;
    if (covered && rest.equals("NY")) rest = "Y";
    return writeRoman(ic, rest);
  }

  private boolean writeRoman(InputConnection ic, String value) {
    String output = KanaConverter.script(value, options.romanHira());
    int i = 0;
    while (i < output.length()) {
      int begin = i;
      while (i < output.length() && KanaConverter.isKana(output.charAt(i))) i++;
      if (i > begin) {
        String kana = output.substring(begin, i);
        if (!(word.enabled() ? word.append(ic, kana) : ic.commitText(kana, 1))) return false;
      }
      if (i < output.length()) {
        word.finish(ic);
        if (!ic.commitText(output.substring(i, i + 1), 1)) return false;
        i++;
      }
    }
    return true;
  }

  private boolean inputRoman(InputConnection ic, char c) {
    Romaji next = roman.copy();
    String value = next.push(c);
    boolean held = provisionalN;
    if (held && !value.isEmpty()) {
      if (value.startsWith("ん")) {
        value = value.substring(1);
      } else {
        if (!word.replaceFinalN(ic, KanaConverter.script(value, options.romanHira()))) return false;
        value = "";
      }
      held = false;
    }
    if (!writeRoman(ic, value)) return false;
    // A final N should immediately offer 日本 for NIHON. A following vowel
    // revises just this last kana, even after an automatic preview.
    if (next.nasal() && !held && word.enabled()) {
      if (!writeRoman(ic, "ん")) return false;
      held = word.enabled() && word.active();
      if (!held) next.clear();
    }
    roman = next;
    provisionalN = held;
    return true;
  }

  @Override
  public void onFinishInputView(boolean finishing) {
    finish();
    reset();
    super.onFinishInputView(finishing);
  }

  @Override
  public void onFinishInput() {
    finish();
    reset();
    super.onFinishInput();
  }

  @Override
  public void onWindowHidden() {
    finish();
    reset();
    super.onWindowHidden();
  }

  @Override
  public void onWindowShown() {
    super.onWindowShown();
    active = true;
  }

  @Override
  public void onDestroy() {
    options.data.unregisterOnSharedPreferenceChangeListener(settingsChanged);
    reset();
    super.onDestroy();
  }

  @Override
  public void onUpdateSelection(
      int oldStart, int oldEnd, int newStart, int newEnd, int composingStart, int composingEnd) {
    super.onUpdateSelection(oldStart, oldEnd, newStart, newEnd, composingStart, composingEnd);
    // Never apply an outstanding conversion to a newly selected range.
    // A committed っ (KK) may itself advance the cursor in a field that
    // disables suggestions. Keep the second K for the following vowel.
    if (active && !word.active() && roman.waiting() && (newStart != newEnd || newEnd < oldEnd)) {
      resetRoman();
      schedule();
    }
    if (active
        && word.active()
        && (newStart != newEnd || newEnd != composingEnd || composingStart < 0)) {
      pause();
      finish();
      model.clear();
      if (board != null) board.refresh(0);
    }
  }

  void tick(View v) {
    if (options.haptic()) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
  }

  void pause() {
    timer.removeCallbacks(timeout);
    timer.removeCallbacks(convert);
  }

  void schedule() {
    pause();
    int delay = options.delay();
    long end = 0;
    if (active && board != null && !board.showing()) {
      if (delay > 0 && model.candidate() != null) {
        end = SystemClock.uptimeMillis() + delay;
        timer.postAtTime(timeout, end);
      } else if (!romanWaiting()
          && model.sequence.isEmpty()
          && word.canPreview()
          && options.convert()) {
        timer.postDelayed(convert, options.conversionDelay());
      }
    }
    if (board != null) board.refresh(end);
  }

  void swap() {
    options.data.edit().putBoolean("swap", !options.swapped()).apply();
    schedule();
  }

  void cancelSequence() {
    if (model.sequence.isEmpty() && romanWaiting()) {
      if (provisionalN && word.active()) word.backspace(getCurrentInputConnection());
      resetRoman();
    }
    model.clear();
    schedule();
  }

  void choose(String candidate) {
    if (!active || !model.sequence.isEmpty() || board.showing()) return;
    pause();
    if (word.choose(getCurrentInputConnection(), candidate)) {
      resetRoman();
      schedule();
    } else board.hint("入力欄を確認してください");
  }

  private boolean commit() {
    pause();
    if (model.sequence.isEmpty()) return true;
    String letter = model.candidate();
    if (letter == null) {
      board.hint("符号の続きが必要です");
      return false;
    }
    InputConnection ic = getCurrentInputConnection();
    if (ic == null || !active) return false;
    boolean mark = "゛".equals(letter) || "゜".equals(letter);
    boolean ok;
    if (romanMode()) {
      ok = inputRoman(ic, letter.charAt(0));
    } else if (word.enabled() && model.japanese && KanaConverter.isKana(letter.charAt(0))) {
      ok = word.append(ic, letter);
    } else if (mark && word.active()) {
      ok = word.modify(ic, letter);
      if (!ok) {
        finish();
        ok = ic.commitText(letter, 1);
      }
    } else {
      finish();
      ok = (mark && replaceLast(ic, letter)) || ic.commitText(letter, 1);
    }
    if (ok) {
      model.clear();
      schedule();
      return true;
    }
    board.hint("入力欄を確認してください");
    return false;
  }

  private boolean replaceLast(InputConnection ic, String mark) {
    CharSequence selected = ic.getSelectedText(0);
    if (selected != null && selected.length() != 0) return false;
    CharSequence prev = ic.getTextBeforeCursor(1, 0);
    if (prev == null || prev.length() != 1) return false;
    char c = prev.charAt(0);
    String replacement = mark == null ? Morse.small(c) : Morse.voiced(c, mark.equals("゜"));
    if (replacement == null) return false;
    ic.beginBatchEdit();
    try {
      if (!ic.deleteSurroundingText(1, 0)) return false;
      if (ic.commitText(replacement, 1)) return true;
      ic.commitText(String.valueOf(c), 1);
      return false;
    } finally {
      ic.endBatchEdit();
    }
  }

  void longPressScript() {
    if (!model.japanese) {
      if (!romanField) {
        board.hint("この入力欄では英字を直接入力します");
        return;
      }
      InputConnection target = getCurrentInputConnection();
      if (!active || target == null || !commit() || !flushRoman(target)) return;
      finish();
      options.data.edit().putBoolean("romaji", !options.romaji()).apply();
      schedule();
      return;
    }
    InputConnection ic = getCurrentInputConnection();
    if (ic == null || !commit()) return;
    boolean ok = word.active() ? word.modify(ic, null) : replaceLast(ic, null);
    schedule();
    if (!ok) board.hint("直前の「つ」「や」などを小字にします");
  }

  void literalSpace() {
    InputConnection ic = getCurrentInputConnection();
    if (active && ic != null && commit() && flushRoman(ic)) {
      finish();
      ic.commitText(" ", 1);
      schedule();
    }
  }

  private int editorAction() {
    EditorInfo info = getCurrentInputEditorInfo();
    if (info == null
        || (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        || ((info.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT
            && (info.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0))
      return EditorInfo.IME_ACTION_NONE;
    return info.imeOptions & EditorInfo.IME_MASK_ACTION;
  }

  String enterLabel() {
    if ((word.active() || romanWaiting()) && model.sequence.isEmpty()) return "確定";
    switch (editorAction()) {
      case EditorInfo.IME_ACTION_SEARCH:
        return "検索";
      case EditorInfo.IME_ACTION_SEND:
        return "送信";
      case EditorInfo.IME_ACTION_GO:
        return "移動";
      case EditorInfo.IME_ACTION_DONE:
        return "完了";
      case EditorInfo.IME_ACTION_NEXT:
        return "次へ";
      case EditorInfo.IME_ACTION_PREVIOUS:
        return "前へ";
      default:
        return "改行";
    }
  }

  void action(int id) {
    if (!active) return;
    InputConnection ic = getCurrentInputConnection();
    if (id == GLOBE) {
      pause();
      finish();
      ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker();
      board.refresh(0);
      return;
    }
    if (ic == null) return;
    switch (id) {
      case DASH:
      case DOT:
        if (!model.append(id == DASH ? '-' : '.')) {
          pause();
          board.refresh(0);
          board.hint("続けられない符号です。確定または削除");
        } else schedule();
        break;
      case OK:
        if (model.sequence.isEmpty()) {
          if (flushRoman(ic)) finish();
          schedule();
        } else commit();
        break;
      case SPACE:
        if (word.active() && !romanWaiting() && model.sequence.isEmpty()) {
          word.cycle(ic);
          schedule();
        } else literalSpace();
        break;
      case MODE:
        if (!commit() || !flushRoman(ic)) return;
        finish();
        model.japanese = !model.japanese;
        options.save(model);
        schedule();
        break;
      case SCRIPT:
        if (!flushRoman(ic)) return;
        finish();
        if (romanMode()) {
          options.data.edit().putBoolean("romanHira", !options.romanHira()).apply();
          schedule();
          break;
        }
        if (model.japanese) model.hiragana = !model.hiragana;
        else model.lowercase = !model.lowercase;
        options.save(model);
        schedule();
        break;
      case DELETE:
        if (model.undo()) {
          schedule();
          break;
        }
        if (romanWaiting()) {
          roman.back();
          schedule();
          break;
        }
        if (word.active()) {
          boolean revert = !word.reading().equals(word.shown());
          word.backspace(ic);
          if (!revert) resetRoman();
          schedule();
          break;
        }
        resetRoman();
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL);
        break;
      case LEFT:
      case RIGHT:
        if (commit() && flushRoman(ic)) {
          finish();
          schedule();
          sendDownUpKeyEvents(
              id == LEFT ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
        }
        break;
      case ENTER:
        if (!model.sequence.isEmpty()) {
          commit();
          break;
        }
        if (word.active() || romanWaiting()) {
          if (flushRoman(ic)) finish();
          schedule();
          break;
        }
        int action = editorAction();
        if (action != EditorInfo.IME_ACTION_NONE
            && action != EditorInfo.IME_ACTION_UNSPECIFIED
            && ic.performEditorAction(action)) break;
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
        break;
    }
  }
}
