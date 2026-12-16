package jp.morsekey.ime;

import static org.junit.Assert.*;

import java.util.*;
import org.junit.Test;

public class MorseTest {
  private final Morse m = new Morse();

  private String type(String code) {
    m.clear();
    for (char c : code.toCharArray()) assertTrue("Cannot type " + code, m.append(c));
    return m.candidate();
  }

  @Test
  public void wabun() {
    assertEquals("イ", type(".-"));
    assertEquals("モールス", type("-..-.") + type(".--.-") + type("-.--.") + type("---.-"));
    assertEquals("゛", type(".."));
    assertEquals("゜", type("..--."));
    assertEquals("、", type(".-.-.-"));
  }

  @Test
  public void latin() {
    m.japanese = false;
    assertEquals("A", type(".-"));
    assertEquals("SOS", type("...") + type("---") + type("..."));
    assertEquals("?", type("..--.."));
    assertEquals("@", type(".--.-."));
  }

  @Test
  public void format() {
    m.hiragana = true;
    assertEquals("い", type(".-"));
    assertEquals("ー", type(".--.-"));
    m.japanese = false;
    m.lowercase = true;
    assertEquals("a", type(".-"));
    assertEquals("9", type("----."));
  }

  @Test
  public void kana() {
    assertEquals("ガ", Morse.voiced('カ', false));
    assertEquals("ぱ", Morse.voiced('は', true));
    assertEquals("ぼ", Morse.voiced('ほ', false));
    assertEquals("ヴ", Morse.voiced('ウ', false));
    assertEquals("ポ", Morse.voiced('ホ', true));
    assertNull(Morse.voiced('カ', true));
    assertNull(Morse.voiced('A', false));
    assertEquals("っ", Morse.small('つ'));
    assertEquals("ヤ", Morse.small('ャ'));
    assertNull(Morse.small('ん'));
  }

  @Test
  public void rejectAndUndo() {
    assertEquals("0", type("-----"));
    assertFalse(m.append('-'));
    assertEquals("0", m.candidate());
    assertTrue(m.undo());
    assertEquals("コ", m.candidate());
    m.clear();
    assertFalse(m.undo());
    assertNull(m.candidate());
    m.japanese = false;
    assertNull(type("----"));
    assertTrue(m.append('.'));
    assertEquals("9", m.candidate());
  }

  @Test
  public void allPrefixesAndSizes() {
    for (boolean jp : new boolean[] {true, false}) {
      m.japanese = jp;
      assertEquals(jp ? 65 : 52, m.codes().size());
      assertEquals(m.codes().size(), new HashSet<>(m.codes().values()).size());
      for (Map.Entry<String, String> entry : m.codes().entrySet()) {
        assertEquals(entry.getValue(), type(entry.getKey()));
        while (m.undo()) assertEquals(m.codes().get(m.sequence), m.candidate());
      }
    }
  }

  @Test
  public void digits() {
    for (boolean jp : new boolean[] {true, false}) {
      m.japanese = jp;
      int n = 0;
      for (String s : "----- .---- ..--- ...-- ....- ..... -.... --... ---.. ----.".split(" "))
        assertEquals(String.valueOf(n++), type(s));
    }
  }
}
