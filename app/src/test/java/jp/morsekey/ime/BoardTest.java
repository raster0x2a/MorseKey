package jp.morsekey.ime;

import static org.junit.Assert.*;

import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.TimeUnit;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.util.ReflectionHelpers;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "ja-rJP-w360dp-h780dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class BoardTest {
  Board b;

  void save(String n) throws Exception {
    b.measure(
        View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.AT_MOST));
    b.layout(0, 0, b.getMeasuredWidth(), b.getMeasuredHeight());
    Bitmap pic = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
    b.draw(new Canvas(pic));
    if (System.getProperty("morse.screens") == null) return;
    try (FileOutputStream out = new FileOutputStream(n + ".png")) {
      pic.compress(Bitmap.CompressFormat.PNG, 100, out);
    }
  }

  void key(int... ids) {
    for (int id : ids) b.keys[id].performClick();
  }

  @Test
  public void enterKanaAndLatin() throws Exception {
    MorseService s = Robolectric.buildService(MorseService.class).create().get();
    s.options.data.edit().putBoolean("candidates", false).apply();
    b = (Board) s.onCreateInputView();
    EditText e = new EditText(s);
    EditorInfo info = new EditorInfo();
    InputConnection ic = e.onCreateInputConnection(info);
    ReflectionHelpers.setField(s, "mStartedInputConnection", ic);
    s.onStartInputView(info, false);
    save("main");
    key(5, 4);
    save("candidate");
    key(1);
    save("chart");
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS);
    assertEquals("", e.getText().toString());
    key(1, 6);
    assertEquals("イ", e.getText().toString());
    key(5, 4, 5, 5, 6, 5, 5, 6);
    assertEquals("イガ", e.getText().toString());
    key(3, 5, 4);
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS);
    assertEquals("イガA", e.getText().toString());
    key(5, 4, 8, 6);
    assertEquals("イガAE", e.getText().toString());
    key(9, 4, 6, 7);
    assertEquals("イガAEt ", e.getText().toString());
    key(1);
    save("latin");
    key(1);
    key(3, 9, 5, 4, 4, 5, 6);
    assertEquals("イガAEt つ", e.getText().toString());
    b.keys[9].performLongClick();
    assertEquals("イガAEt っ", e.getText().toString());
    key(5, 4);
    b.keys[1].performLongClick();
    assertTrue(b.showing());
    save("held");
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(2, TimeUnit.SECONDS);
    assertEquals("イガAEt っ", e.getText().toString());
    MotionEvent release = MotionEvent.obtain(0, 1000, MotionEvent.ACTION_UP, 15, 15, 0);
    b.keys[1].dispatchTouchEvent(release);
    release.recycle();
    assertFalse(b.showing());
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS);
    assertEquals("イガAEt っい", e.getText().toString());
    key(5, 4);
    s.onFinishInputView(true);
    Shadows.shadowOf(Looper.getMainLooper()).idleFor(900, TimeUnit.MILLISECONDS);
    assertEquals("イガAEt っい", e.getText().toString());
  }
}
