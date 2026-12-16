package jp.morsekey.ime;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import java.util.List;
import java.util.Map;

// Constructed only by the IME with its live input model, never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
final class Board extends FrameLayout {
  static final int BG = 0xff101720,
      SURFACE = 0xff23303f,
      WHITE = 0xfff1f6ff,
      MUTED = 0xffadbdce,
      MINT = 0xff78e4c4,
      AMBER = 0xffffbf79,
      INK = 0xff12212a,
      LINE = 0xff344556;
  static final int GLOBE = 0,
      CHART = 1,
      LEFT = 2,
      MODE = 3,
      DASH = 4,
      DOT = 5,
      OK = 6,
      SPACE = 7,
      DELETE = 8,
      SCRIPT = 9,
      RIGHT = 10,
      ENTER = 11;
  static final String[] DESCRIPTIONS = {
    "キーボードを選択",
    "符号一覧を表示・非表示。長押しで一時表示",
    "カーソルを左に移動",
    "和文と欧文を切り替え",
    "ツー、長点",
    "トン、短点",
    "一文字を確定",
    "空白",
    "一つ削除",
    "文字種を切り替え",
    "カーソルを右に移動",
    "改行"
  };
  final MorseService service;
  final Morse m;
  final float density;
  final Key[] keys = new Key[12];
  final DisplayBar bar;
  final Chart chart;
  final LinearLayout pads, suggestions;
  final HorizontalScrollView ribbon;
  private List<String> lastList;
  private String lastShown;
  private boolean previewing;
  private int selectedIndex;
  final int unit;
  boolean hold, pinned;
  private long deadline;
  private String message;
  private final Runnable clearMessage =
      () -> {
        message = null;
        invalidateBar();
      };

  private int px(float d) {
    return Math.round(d * density);
  }

  private void invalidateBar() {
    refreshSuggestions();
    bar.invalidate();
  }

  Board(MorseService s, Morse model) {
    super(s);
    service = s;
    m = model;
    density = getResources().getDisplayMetrics().density;
    int screen = getResources().getConfiguration().screenHeightDp;
    unit = px(screen >= 560 ? 56 : screen >= 460 ? 51 : screen >= 350 ? 44 : 38);
    int head = px(screen >= 460 ? 46 : 38);
    setBackgroundColor(BG);
    setLayoutDirection(LAYOUT_DIRECTION_LTR);
    setPadding(px(4), 0, px(4), px(5));
    LinearLayout stack = group(true),
        row = group(false),
        l = group(true),
        mid = group(true),
        r = group(true);
    addView(stack, new FrameLayout.LayoutParams(-1, -2));
    bar = new DisplayBar(s);
    FrameLayout header = new FrameLayout(s);
    stack.addView(header, new LinearLayout.LayoutParams(-1, head));
    header.addView(bar, new FrameLayout.LayoutParams(-1, -1));
    ribbon = new HorizontalScrollView(s);
    ribbon.setHorizontalScrollBarEnabled(false);
    ribbon.setHorizontalFadingEdgeEnabled(true);
    ribbon.setFadingEdgeLength(px(9));
    ribbon.setOverScrollMode(OVER_SCROLL_NEVER);
    suggestions = group(false);
    ribbon.addView(suggestions, new FrameLayout.LayoutParams(-2, -1));
    ribbon.setVisibility(GONE);
    header.addView(ribbon, new FrameLayout.LayoutParams(-1, -1));
    stack.addView(row, new LinearLayout.LayoutParams(-1, 4 * unit));
    int rail = px(Math.max(54, Math.min(74, getResources().getConfiguration().screenWidthDp / 6)));
    row.addView(l, new LinearLayout.LayoutParams(rail, -1));
    row.addView(mid, new LinearLayout.LayoutParams(0, -1, 1));
    row.addView(r, new LinearLayout.LayoutParams(rail, -1));
    for (int i = 0; i < 4; i++) key(l, i);
    pads = group(false);
    LinearLayout actions = group(false);
    mid.addView(pads, new LinearLayout.LayoutParams(-1, unit * 3));
    mid.addView(actions, new LinearLayout.LayoutParams(-1, unit));
    key(pads, DASH);
    key(pads, DOT);
    key(actions, OK);
    key(actions, SPACE);
    for (int i = 8; i < 12; i++) key(r, i);
    chart = new Chart(s);
    chart.setVisibility(GONE);
    chart.setClickable(true);
    chart.setOnClickListener(
        v -> {
          if (!hold) hideChart();
        });
    chart.setContentDescription("符号一覧を閉じる");
    FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, 4 * unit + head);
    cp.leftMargin = rail;
    addView(chart, cp);
  }

  private LinearLayout group(boolean vertical) {
    LinearLayout row = new LinearLayout(getContext());
    row.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
    return row;
  }

  private void key(LinearLayout parent, int id) {
    boolean column = parent.getOrientation() == LinearLayout.VERTICAL;
    LinearLayout.LayoutParams lp =
        new LinearLayout.LayoutParams(column ? -1 : 0, column ? 0 : -1, 1);
    lp.setMargins(px(3), px(3), px(3), px(3));
    parent.addView(keys[id] = new Key(getContext(), id), lp);
  }

  boolean converting() {
    return service.word.active() && !service.romanWaiting() && m.sequence.isEmpty() && !showing();
  }

  private final class Candidate extends View {
    final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    final String text;

    Candidate(String value) {
      super(Board.this.getContext());
      text = value;
      ink.setTextSize(px(16));
      ink.setTypeface(Typeface.DEFAULT_BOLD);
      ink.setTextAlign(Paint.Align.CENTER);
      setContentDescription(value);
      setFocusable(true);
      setMinimumWidth(Math.max(px(48), px(22) + (int) Math.ceil(ink.measureText(text))));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
      setMeasuredDimension(
          resolveSize(getMinimumWidth(), widthSpec), resolveSize(px(40), heightSpec));
    }

    @Override
    protected void onDraw(Canvas c) {
      ink.setColor(isSelected() ? INK : WHITE);
      ink.setTypeface(isSelected() ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
      c.drawText(text, getWidth() / 2f, (getHeight() - ink.ascent() - ink.descent()) / 2, ink);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
      return "android.widget.Button";
    }
  }

  private void refreshSuggestions() {
    boolean visible = converting() && message == null;
    ribbon.setVisibility(visible ? VISIBLE : GONE);
    bar.setVisibility(visible ? INVISIBLE : VISIBLE);
    if (!visible) {
      if (!service.word.active()) {
        lastList = null;
        lastShown = null;
        suggestions.removeAllViews();
        ribbon.scrollTo(0, 0);
      }
      return;
    }
    List<String> values = service.word.choices();
    String chosen = service.word.shown();
    boolean changed = lastList != values;
    if (!changed && chosen.equals(lastShown)) return;
    lastList = values;
    lastShown = chosen;
    if (changed) {
      suggestions.removeAllViews();
      ribbon.scrollTo(0, 0);
      for (String item : values) {
        Candidate t = new Candidate(item);
        t.setOnClickListener(
            v -> {
              if (lastList == values) {
                service.tick(v);
                service.choose(item);
              }
            });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -1);
        lp.setMargins(px(3), px(4), px(3), px(3));
        suggestions.addView(t, lp);
      }
    }
    previewing = !chosen.equals(service.word.reading());
    for (int i = 0; i < values.size(); i++) {
      Candidate t = (Candidate) suggestions.getChildAt(i);
      boolean selected = chosen.equals(values.get(i));
      if (selected) selectedIndex = i;
      t.setSelected(selected);
      t.invalidate();
      t.setBackground(rounded(selected ? (previewing ? MINT : AMBER) : SURFACE, px(11)));
    }
    if (!changed && previewing) {
      ribbon.post(
          () -> {
            if (!converting() || lastList != values || selectedIndex >= suggestions.getChildCount())
              return;
            View target = suggestions.getChildAt(selectedIndex);
            int l = ribbon.getScrollX(), r = l + ribbon.getWidth();
            if (target.getRight() > r || target.getLeft() < l)
              ribbon.scrollTo(Math.max(0, target.getLeft() - px(10)), 0);
          });
    }
  }

  void refresh(long end) {
    deadline = end;
    message = null;
    removeCallbacks(clearMessage);
    keys[MODE].setContentDescription(
        (m.japanese ? "和文" : "欧文") + "、" + DESCRIPTIONS[MODE] + "、長押しでツーとトンを入れ替え");
    keys[SCRIPT].setContentDescription(
        m.japanese
            ? (m.hiragana ? "ひらがな" : "カタカナ") + "、タップで切替、長押しで小文字化"
            : service.romanMode()
                ? (service.options.romanHira() ? "ローマ字ひらがな" : "ローマ字カタカナ") + "、タップで切替、長押しで英字入力"
                : (m.lowercase ? "英小文字" : "英大文字") + "、タップで切替、長押しでローマ字入力");
    keys[ENTER].setContentDescription(service.enterLabel());
    keys[SPACE].setContentDescription(converting() ? "次の候補、長押しで空白" : "空白");
    keys[OK].setContentDescription(converting() ? "変換を確定" : "一文字を確定");
    Key first = keys[service.options.swapped() ? DOT : DASH];
    if (pads.getChildAt(0) != first) {
      pads.removeView(first);
      pads.addView(first, 0);
    }
    refreshSuggestions();
    for (Key k : keys) {
      k.setHapticFeedbackEnabled(service.options.haptic());
      k.invalidate();
    }
    chart.invalidate();
    bar.invalidate();
  }

  void hint(String text) {
    message = text;
    invalidateBar();
    removeCallbacks(clearMessage);
    postDelayed(clearMessage, 1450);
  }

  boolean showing() {
    return chart.getVisibility() == VISIBLE;
  }

  private void showChart() {
    service.pause();
    chart.setVisibility(VISIBLE);
    refresh(0);
    keys[CHART].invalidate();
  }

  void hideChart() {
    hold = pinned = false;
    chart.setVisibility(GONE);
    keys[CHART].invalidate();
    service.schedule();
  }

  void reset() {
    hold = pinned = false;
    chart.setVisibility(GONE);
    for (Key k : keys) k.stopRepeat();
    refresh(0);
  }

  static GradientDrawable rounded(int color, float radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(radius);
    return d;
  }

  final class Key extends View {
    private final Path path = new Path();
    final int id;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean repeating, heldChart;
    final Runnable repeat =
        new Runnable() {
          public void run() {
            if (!repeating || !isPressed() || !isShown()) return;
            service.action(id);
            postDelayed(this, 80);
          }
        };

    Key(Context c, int key) {
      super(c);
      id = key;
      setContentDescription(DESCRIPTIONS[id]);
      setFocusable(true);
      setHapticFeedbackEnabled(service.options.haptic());
      setClickable(true);
      int color =
          id == DASH
              ? AMBER
              : id == DOT ? MINT : id == ENTER ? 0xff315b56 : id == MODE ? 0xff314359 : SURFACE;
      float radius = px(id == DASH || id == DOT ? 19 : 13);
      setBackground(
          new RippleDrawable(
              android.content.res.ColorStateList.valueOf(
                  id == DOT || id == DASH ? 0x44101922 : 0x44ffffff),
              rounded(color, radius),
              null));
      setOnClickListener(
          v -> {
            if (id == CHART) {
              if (pinned) hideChart();
              else {
                pinned = true;
                showChart();
              }
            } else {
              if (showing()) hideChart();
              service.action(id);
            }
          });
      if (id == CHART
          || id == DELETE
          || id == LEFT
          || id == RIGHT
          || id == SCRIPT
          || id == OK
          || id == SPACE
          || id == MODE) {
        setOnLongClickListener(
            v -> {
              if (id == CHART) {
                hold = heldChart = true;
                pinned = false;
                showChart();
              } else if (id == MODE) {
                service.swap();
              } else if (id == SPACE) {
                service.literalSpace();
              } else if (id == SCRIPT) {
                service.longPressScript();
              } else if (id == OK) {
                service.cancelSequence();
              } else {
                if (showing()) hideChart();
                repeating = true;
                repeat.run();
              }
              return true;
            });
      }
    }

    @Override
    public CharSequence getAccessibilityClassName() {
      return "android.widget.Button";
    }

    void stopRepeat() {
      repeating = false;
      removeCallbacks(repeat);
    }

    @Override
    public boolean performClick() {
      service.tick(this);
      return super.performClick();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
      // Observe press boundaries for timers. View handles clicks and long presses.
      int a = e.getActionMasked();
      if (a == MotionEvent.ACTION_DOWN
          && (id == CHART || id == MODE || id == SPACE || id == OK || id == SCRIPT))
        service.pause();
      boolean result = super.dispatchTouchEvent(e);
      if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
        stopRepeat();
        if (heldChart) {
          heldChart = false;
          hideChart();
        } else if ((id == CHART || id == MODE || id == SPACE || id == OK || id == SCRIPT)
            && !showing()) service.schedule();
      }
      return result;
    }

    private void caption(Canvas c, String text, float size, float y, int color) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(color);
      p.setTextAlign(Paint.Align.CENTER);
      p.setTypeface(Typeface.DEFAULT_BOLD);
      p.setTextSize(px(size));
      if (p.measureText(text) > getWidth() - px(6))
        p.setTextSize(p.getTextSize() * (getWidth() - px(6)) / p.measureText(text));
      c.drawText(text, 0, y - (p.ascent() + p.descent()) / 2, p);
    }

    @Override
    protected void onDraw(Canvas c) {
      super.onDraw(c);
      c.translate(getWidth() / 2f, getHeight() / 2f);
      if (isPressed()) c.scale(.94f, .94f);
      if (id == DASH || id == DOT) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(INK);
        float w = Math.min(getWidth() * .57f, px(78)), y = -getHeight() * .095f;
        if (id == DOT) c.drawCircle(0, y, w * .215f, p);
        else c.drawRoundRect(-w / 2, y - w * .105f, w / 2, y + w * .105f, w, w, p);
        caption(c, id == DASH ? "ツー" : "トン", 17, getHeight() * .21f, INK);
        return;
      }
      if (id == MODE) {
        caption(c, m.japanese ? "和文" : "欧文", 15, 0, WHITE);
        return;
      }
      if (id == SCRIPT) {
        String label =
            m.japanese
                ? (m.hiragana ? "あ" : "ア")
                : service.romanMode()
                    ? (service.options.romanHira() ? "Rあ" : "Rア")
                    : (m.lowercase ? "abc" : "ABC");
        caption(c, label, m.japanese ? 19 : service.romanMode() ? 17 : 14, 0, MINT);
        return;
      }
      if (id == SPACE || id == OK) {
        caption(
            c,
            id == OK ? "確定" : converting() ? "変換" : "空白",
            15,
            0,
            id == OK && (converting() || m.candidate() != null) ? MINT : WHITE);
        return;
      }
      if (id == ENTER && !converting() && !service.enterLabel().equals("改行")) {
        caption(c, service.enterLabel(), 14, 0, WHITE);
        return;
      }
      c.scale(density, density);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1.85f);
      p.setColor(id == CHART && showing() ? MINT : WHITE);
      path.rewind();
      switch (id) {
        case LEFT:
        case RIGHT:
          if (id == RIGHT) c.scale(-1, 1);
          c.drawLine(-8, 0, 9, 0, p);
          path.moveTo(-2, -6);
          path.lineTo(-8, 0);
          path.lineTo(-2, 6);
          break;
        case ENTER:
          path.moveTo(9, -7);
          path.lineTo(9, 2);
          path.lineTo(-9, 2);
          path.moveTo(-3, -4);
          path.lineTo(-9, 2);
          path.lineTo(-3, 8);
          break;
        case DELETE:
          path.moveTo(-11, 0);
          path.lineTo(-5, -7);
          path.lineTo(10, -7);
          path.lineTo(10, 7);
          path.lineTo(-5, 7);
          path.close();
          c.drawLine(-1, -3, 5, 3, p);
          c.drawLine(-1, 3, 5, -3, p);
          break;
        case GLOBE:
          c.drawCircle(0, 0, 9.5f, p);
          c.drawOval(-4, -9.5f, 4, 9.5f, p);
          c.drawLine(-9, 0, 9, 0, p);
          break;
        case CHART:
          c.drawRoundRect(-10, -9, 10, 9, 2, 2, p);
          for (int i = -5; i <= 5; i += 5) {
            c.drawPoint(-6, i, p);
            c.drawLine(-2, i, i == 0 ? 2 : 6, i, p);
          }
          break;
      }
      c.drawPath(path, p);
    }
  }

  private final class DisplayBar extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    DisplayBar(Context c) {
      super(c);
      setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas c) {
      float y = getHeight() / 2f, w = getWidth(), x = px(10);
      p.setTextSize(px(13));
      p.setTypeface(Typeface.DEFAULT_BOLD);
      float baseline = y - (p.ascent() + p.descent()) / 2;
      p.setTextAlign(Paint.Align.LEFT);
      if (showing()) {
        float center = keys[CHART].getWidth() / 2f + px(3);
        p.setColor(AMBER);
        c.drawRoundRect(
            center - px(14), y - px(2.5f), center + px(2), y + px(2.5f), px(4), px(4), p);
        p.setColor(MINT);
        c.drawCircle(center + px(10), y, px(3.5f), p);
        return;
      }
      if (message != null) {
        p.setColor(AMBER);
        c.drawText(message, x, baseline, p);
        return;
      }
      int delay = service.options.delay();
      if (m.sequence.isEmpty() && service.romanWaiting()) {
        p.setTextSize(px(18));
        p.setColor(MINT);
        c.drawText(service.pendingRoman(), x, y - (p.ascent() + p.descent()) / 2, p);
        p.setTextSize(px(13));
        p.setColor(MUTED);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText(service.pendingRoman().equals("N") ? "確定で「ん」" : "次の英字を入力", w - x, baseline, p);
        return;
      }
      if (m.sequence.isEmpty()) {
        p.setColor(AMBER);
        c.drawRoundRect(x, y - px(2.5f), x + px(16), y + px(2.5f), px(4), px(4), p);
        p.setColor(MINT);
        c.drawCircle(x + px(24), y, px(3.5f), p);
        p.setColor(WHITE);
        c.drawText(service.romanMode() ? "ローマ字入力" : "MorseKey", x + px(37), baseline, p);
        p.setColor(MUTED);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText(delay == 0 ? "手動で確定" : "自動確定   " + delay + " ms", w - x, baseline, p);
      } else {
        for (char ch : m.sequence.toCharArray()) {
          float length = ch == '-' ? px(20) : px(7);
          p.setColor(ch == '-' ? AMBER : MINT);
          c.drawRoundRect(x, y - px(3.5f), x + length, y + px(3.5f), px(6), px(6), p);
          x += length + px(6);
        }
        String out = m.candidate();
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(MUTED);
        if (service.romanMode() && out != null) {
          String input = service.pendingRoman() + out.toUpperCase(java.util.Locale.ROOT);
          String preview = service.romanPreview(out);
          String line =
              input.equals(preview) || preview.isEmpty() ? input : input + "  →  " + preview;
          p.setTextSize(px(17));
          p.setColor(MINT);
          float limit = Math.max(px(44), w - x - px(12));
          if (p.measureText(line) > limit)
            p.setTextSize(p.getTextSize() * limit / p.measureText(line));
          c.drawText(line, w - px(10), y - (p.ascent() + p.descent()) / 2, p);
        } else {
          c.drawText(out == null ? "入力途中" : "候補", w - px(out == null ? 12 : 46), baseline, p);
          if (out != null) {
            p.setTextSize(px(23));
            p.setColor(WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText(out, w - px(24), y - (p.ascent() + p.descent()) / 2, p);
          }
        }
        if (deadline > 0 && delay > 0) {
          float f =
              Math.max(0, Math.min(1, (deadline - SystemClock.uptimeMillis()) / (float) delay));
          p.setColor(MINT);
          c.drawRect(px(4), getHeight() - px(2), px(4) + (w - px(8)) * f, getHeight(), p);
          if (f > 0) postInvalidateOnAnimation();
        }
      }
    }
  }

  private final class Chart extends View {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Chart(Context c) {
      super(c);
      setBackgroundColor(BG);
    }

    @Override
    protected void onDraw(Canvas c) {
      Map<String, String> table = m.codes();
      int count = table.size();
      int cols = Math.max(4, Math.min(10, getWidth() / px(56)));
      int rows = (count + cols - 1) / cols;
      float cw = getWidth() / (float) cols, ch = (getHeight() - px(24)) / (float) rows;
      p.setColor(WHITE);
      p.setTextSize(px(12));
      p.setTypeface(Typeface.DEFAULT_BOLD);
      c.drawText(
          m.japanese ? "和文モールス" : service.romanMode() ? "欧文・ローマ字" : "欧文モールス", px(6), px(16), p);
      p.setTextAlign(Paint.Align.RIGHT);
      p.setColor(MUTED);
      c.drawText(hold ? "離して戻る" : "タップで戻る", getWidth() - px(6), px(16), p);
      p.setTextAlign(Paint.Align.LEFT);
      p.setTextSize(Math.min(px(14), Math.min(cw * .25f, ch * .78f)));
      int i = 0;
      for (Map.Entry<String, String> entry : table.entrySet()) {
        float x = (i % cols) * cw, y = px(24) + (i / cols) * ch;
        if ((i / cols) % 2 == 0) {
          p.setColor(SURFACE);
          c.drawRect(x, y, x + cw, y + ch, p);
        }
        float mid = y + ch / 2;
        boolean match = entry.getKey().startsWith(m.sequence);
        p.setColor(match ? WHITE : MUTED);
        c.drawText(
            Morse.format(entry.getValue(), m.hiragana, m.lowercase && !service.romanMode()),
            x + cw * .03f,
            mid - (p.ascent() + p.descent()) / 2,
            p);
        float start = x + cw * .33f, step = cw * .107f;
        for (char chKey : entry.getKey().toCharArray()) {
          p.setColor(!match ? 0xff718398 : chKey == '-' ? AMBER : MINT);
          if (chKey == '-')
            c.drawRoundRect(
                start, mid - step * .17f, start + step * .81f, mid + step * .17f, step, step, p);
          else c.drawCircle(start + step * .4f, mid, step * .235f, p);
          start += step;
        }
        i++;
      }
    }
  }
}
