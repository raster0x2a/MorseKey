package jp.morsekey.ime;

import static jp.morsekey.ime.Board.*;

import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

public final class Setup extends Activity {
  private Options options;
  private InputMethodManager imm;
  private TextView enable, select;
  private Switch swap, romaji;

  private int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  private LinearLayout box(LinearLayout parent, boolean row, int gap) {
    LinearLayout layout = new LinearLayout(this);
    layout.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
    layout.setGravity(Gravity.CENTER_VERTICAL);
    if (parent != null) put(parent, layout, -2, gap);
    return layout;
  }

  private void put(LinearLayout parent, View v, int h, int gap) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, h < 0 ? h : dp(h));
    p.topMargin = dp(gap);
    parent.addView(v, p);
  }

  private LinearLayout card(LinearLayout parent, int margin) {
    LinearLayout panel = box(parent, false, margin);
    panel.setBackground(rounded(0xff1a2431, dp(20)));
    panel.setPadding(dp(16), dp(14), dp(16), dp(14));
    return panel;
  }

  private TextView type(String s, int size, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextColor(color);
    t.setTextSize(size);
    t.setIncludeFontPadding(false);
    t.setLineSpacing(dp(2), 1);
    if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
    return t;
  }

  private TextView label(LinearLayout panel, String title, int size, int color, int gap) {
    TextView t = type(title, size, color, color != MUTED);
    put(panel, t, -2, gap);
    return t;
  }

  private TextView button(LinearLayout panel, View.OnClickListener action) {
    TextView t = type("", 15, WHITE, true);
    t.setGravity(Gravity.CENTER);
    t.setOnClickListener(action);
    t.setFocusable(true);
    t.setMinHeight(dp(50));
    t.setPadding(dp(8), dp(10), dp(8), dp(10));
    put(panel, t, -2, 10);
    return t;
  }

  private void style(TextView v, String text, boolean focus) {
    v.setText(text);
    v.setTextColor(focus ? INK : WHITE);
    v.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x44ffffff),
            rounded(focus ? MINT : SURFACE, dp(14)),
            null));
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    options = new Options(this);
    imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
    ScrollView scroll = new ScrollView(this);
    scroll.setBackgroundColor(BG);
    scroll.setFillViewport(true);
    if (Build.VERSION.SDK_INT >= 35) {
      scroll.setOnApplyWindowInsetsListener(
          (v, insets) -> {
            android.graphics.Insets i =
                insets.getInsets(
                    WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
            v.setPadding(i.left, i.top, i.right, i.bottom);
            return insets;
          });
    }
    LinearLayout page = box(null, false, 0);
    page.setGravity(Gravity.TOP);
    page.setPadding(dp(18), dp(20), dp(18), dp(32));
    page.setFocusableInTouchMode(true);
    scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
    setContentView(scroll);
    LinearLayout brand = box(page, true, 0);
    ImageView icon = new ImageView(this);
    icon.setImageResource(R.drawable.mark);
    brand.addView(icon, new LinearLayout.LayoutParams(dp(46), dp(46)));
    TextView name = type("  MorseKey", 26, WHITE, true);
    brand.addView(name);
    label(page, "和文・欧文モールスキーボード", 14, MUTED, 4);
    enable =
        button(
            page,
            v -> {
              try {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
              } catch (ActivityNotFoundException ex) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
              }
            });
    select = button(page, v -> imm.showInputMethodPicker());
    LinearLayout trial = card(page, 16);
    label(trial, "試し打ち", 16, WHITE, 0);
    label(trial, "欧文の「ABC」を長押しして「Rあ」に切り替え、NIHON と打ってみましょう。", 13, MUTED, 4);
    EditText editor = new EditText(this);
    editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    editor.setHint("ここをタップして入力");
    editor.setHintTextColor(MUTED);
    editor.setTextColor(WHITE);
    editor.setTextSize(19);
    editor.setPadding(dp(12), dp(10), dp(12), dp(10));
    editor.setMinHeight(dp(60));
    editor.setMaxLines(4);
    editor.setBackground(rounded(BG, dp(12)));
    editor.setSaveEnabled(false);
    put(trial, editor, -2, 12);
    LinearLayout prefs = card(page, 14);
    label(prefs, "キー配置と日本語変換", 16, WHITE, 0);
    romaji = toggle(prefs, "欧文でローマ字入力", "romaji", false);
    label(prefs, "欧文の文字キーを長押しで英字とローマ字を切り替え、タップで「Rあ／Rア」を選べます。", 13, MUTED, 0);
    swap = toggle(prefs, "左をトン、右をツーにする", "swap", false);
    label(prefs, "左下の和文／欧文キーを長押ししても入れ替えられます。", 13, MUTED, 0);
    Switch candidates = toggle(prefs, "変換候補を表示", "candidates", true);
    Switch automatic = toggle(prefs, "かなを自動変換", "convert", true);
    LinearLayout timing = box(prefs, true, 0);
    timing.addView(type("自動変換まで", 14, MUTED, false), new LinearLayout.LayoutParams(0, -2, 1));
    TextView wait =
        type(getString(R.string.duration_ms, options.conversionDelay()), 15, MINT, true);
    timing.addView(wait);
    SeekBar wordDelay = new SeekBar(this);
    wordDelay.setMax(26);
    wordDelay.setProgress((options.conversionDelay() - 400) / 100);
    wordDelay.setContentDescription("かなの入力から自動変換までの時間");
    wordDelay.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onStartTrackingTouch(SeekBar bar) {}

          public void onStopTrackingTouch(SeekBar bar) {}

          public void onProgressChanged(SeekBar bar, int value, boolean user) {
            int ms = 400 + 100 * value;
            wait.setText(getString(R.string.duration_ms, ms));
            options.data.edit().putInt("wordDelay", ms).apply();
          }
        });
    put(prefs, wordDelay, 42, 0);
    Runnable sync =
        () -> {
          automatic.setEnabled(candidates.isChecked());
          boolean auto = candidates.isChecked() && automatic.isChecked();
          timing.setVisibility(auto ? View.VISIBLE : View.GONE);
          wordDelay.setVisibility(auto ? View.VISIBLE : View.GONE);
          automatic.setAlpha(candidates.isChecked() ? 1f : 0.42f);
        };
    candidates.setOnCheckedChangeListener(
        (v, on) -> {
          options.data.edit().putBoolean("candidates", on).apply();
          sync.run();
        });
    automatic.setOnCheckedChangeListener(
        (v, on) -> {
          options.data.edit().putBoolean("convert", on).apply();
          sync.run();
        });
    sync.run();
    label(prefs, "変換後に削除を1回押すと、元の読みに戻ります。", 13, MUTED, 0);
    prefs = card(page, 14);
    LinearLayout title = box(prefs, true, 0);
    title.addView(type("モールス1文字の自動確定", 15, WHITE, true), new LinearLayout.LayoutParams(0, -2, 1));
    TextView time = type("", 15, MINT, true);
    title.addView(time);
    SeekBar delay = new SeekBar(this);
    delay.setMax(35);
    int current = options.delay();
    delay.setProgress(current == 0 ? 0 : (current - 250) / 50);
    time.setText(current == 0 ? "手動" : getString(R.string.duration_ms, current));
    delay.setContentDescription("自動確定までの時間。左端で手動");
    delay.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onStartTrackingTouch(SeekBar bar) {}

          public void onStopTrackingTouch(SeekBar bar) {}

          public void onProgressChanged(SeekBar bar, int position, boolean user) {
            int ms = position == 0 ? 0 : 250 + 50 * position;
            time.setText(ms == 0 ? "手動" : getString(R.string.duration_ms, ms));
            options.data.edit().putInt("delay", ms).apply();
          }
        });
    put(prefs, delay, 46, 2);
    label(prefs, "最後の打鍵からの待ち時間です。左端で手動に切り替わります。", 13, MUTED, 0);
    Switch haptic = new Switch(this);
    haptic.setText("打鍵時の振動");
    haptic.setTextColor(WHITE);
    haptic.setTextSize(15);
    haptic.setChecked(options.haptic());
    haptic.setOnCheckedChangeListener(
        (v, on) -> options.data.edit().putBoolean("haptic", on).apply());
    put(prefs, haptic, 48, 6);
    label(page, "操作ガイド", 18, WHITE, 22);
    guide(
        page,
        "欧文モールスで日本語入力",
        "K（－・－）と A（・－）を1文字ずつ確定すると「か」になります。SHI と SI は「し」、NN は「ん」、KK は「っ」と次の K、ハイフンは「ー」です。");
    guide(
        page,
        "漢字とかなを選ぶ",
        "1文字ずつ符号を確定すると、上段に横スクロールできる候補が並びます。タップするとその表記で確定します。オレンジは元の読み、緑は変換中の候補です。");
    guide(page, "次の候補へ", "「変換」で候補を切り替え、「確定」で決定します。変換中でも「変換」を長押しすると空白を入力できます。");
    guide(page, "左上の地球儀と一覧", "地球儀でキーボードを選択。一覧は押している間だけ表示し、タップで固定・解除できます。");
    guide(
        page, "文字の切り替え", "左下で和文と欧文を切り替えます。右の文字キーで「ア／あ」「ABC／abc」を切り替え、和文では長押しで直前の「つ」「や」などを小字にします。");
    guide(page, "濁音と半濁音", "清音を確定した後、濁点（・・）または半濁点（・・－－・）を入力して確定します。");
    guide(page, "修正と確定", "削除で直前の符号を取り消し、確定の長押しで未確定の符号をすべて消せます。左右キーと削除は長押しで連続操作できます。");
    guide(page, "プライバシー", "ネットワーク権限はありません。保存するのは設定だけです。入力履歴は記録しません。");
    TextView license = button(page, v -> showLicense());
    style(license, "変換辞書のライセンス  ·  IPADIC", false);
    page.requestFocus();
  }

  private Switch toggle(LinearLayout panel, String label, String key, boolean initial) {
    Switch control = new Switch(this);
    control.setText(label);
    control.setTextSize(15);
    control.setTextColor(WHITE);
    control.setChecked(options.data.getBoolean(key, initial));
    control.setOnCheckedChangeListener((v, on) -> options.data.edit().putBoolean(key, on).apply());
    control.setMinHeight(dp(48));
    put(panel, control, -2, 2);
    return control;
  }

  private void showLicense() {
    try (java.io.BufferedReader r =
        new java.io.BufferedReader(
            new java.io.InputStreamReader(getAssets().open("IPADIC-COPYING.txt"), "ISO-8859-1"))) {
      StringBuilder message = new StringBuilder();
      String line;
      while ((line = r.readLine()) != null) message.append(line).append('\n');
      new android.app.AlertDialog.Builder(this)
          .setTitle("MeCab IPADIC")
          .setMessage(message)
          .setPositiveButton("閉じる", null)
          .show();
    } catch (java.io.IOException e) {
      Toast.makeText(this, "ライセンスを開けませんでした", Toast.LENGTH_SHORT).show();
    }
  }

  private void guide(LinearLayout page, String title, String body) {
    label(page, title, 14, MINT, 15);
    label(page, body, 14, MUTED, 4);
  }

  private void refresh() {
    swap.setChecked(options.swapped());
    romaji.setChecked(options.romaji());
    boolean enabled = false;
    for (InputMethodInfo info : imm.getEnabledInputMethodList())
      if (getPackageName().equals(info.getPackageName())) enabled = true;
    String ime =
        Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
    boolean selected = ime != null && ime.startsWith(getPackageName() + "/");
    style(enable, enabled ? "有効化済み　・　設定を開く" : "1　MorseKey を有効にする", !enabled);
    style(select, selected ? "選択中　・　キーボードを変更" : "2　MorseKey を選択する", enabled && !selected);
  }

  private final android.content.SharedPreferences.OnSharedPreferenceChangeListener listener =
      (prefs, key) -> {
        if ("swap".equals(key)) swap.setChecked(options.swapped());
        if ("romaji".equals(key)) romaji.setChecked(options.romaji());
      };

  @Override
  protected void onStart() {
    super.onStart();
    options.data.registerOnSharedPreferenceChangeListener(listener);
  }

  @Override
  protected void onStop() {
    options.data.unregisterOnSharedPreferenceChangeListener(listener);
    super.onStop();
  }

  @Override
  protected void onResume() {
    super.onResume();
    refresh();
  }

  @Override
  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (focus) refresh();
  }
}
