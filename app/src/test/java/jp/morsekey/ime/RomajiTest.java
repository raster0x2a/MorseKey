package jp.morsekey.ime;

import static org.junit.Assert.*;

import org.junit.Test;

public class RomajiTest {
  private void check(String keys, String expected) {
    Romaji r = new Romaji();
    StringBuilder out = new StringBuilder();
    for (char c : keys.toCharArray()) out.append(r.push(c));
    assertEquals(keys, expected, out.append(r.flush()).toString());
    assertFalse(r.waiting());
  }

  @Test
  public void alternateSpellings() {
    check("SHICHITSUFUJI", "しちつふじ");
    check("SITITUHUZI", "しちつふじ");
    check("ro-maji", "ろーまじ");
    check("OUBUN", "おうぶん");
    check("henkan", "へんかん");
    check("DEKIRUYOUNISITE", "できるようにして");
  }

  @Test
  public void nasal() {
    check("NIHON", "にほん");
    check("NIHONGO", "にほんご");
    check("nihonngo", "にほんご");
    check("NN", "ん");
    check("kan'i", "かんい");
    check("konnichiha", "こんにちは");
    check("kanji", "かんじ");
    check("nani", "なに");
    check("nyan", "にゃん");
    check("KIN'YOUBI", "きんようび");
    check("annai", "あんない");
    check("kon'nichiha", "こんにちは");
  }

  @Test
  public void doublesAndGlides() {
    check("GAKKOU", "がっこう");
    check("KITTE", "きって");
    check("MATCHA", "まっちゃ");
    check("KYOU", "きょう");
    check("syoujyo", "しょうじょ");
    check("chotto", "ちょっと");
    check("BYOUIN", "びょういん");
    check("RYOKOU", "りょこう");
  }

  @Test
  public void smallAndLoanwords() {
    check("xtuLTSUXyaxixu", "っっゃぃぅ");
    check("THIFA-SHE", "てぃふぁーしぇ");
    check("WIFOWEVU", "うぃふぉうぇゔ");
    check("AIUEO,123.!?", "あいうえお、123。！？");
  }

  @Test
  public void editing() {
    Romaji r = new Romaji();
    assertEquals("", r.push('S'));
    assertEquals("", r.push('h'));
    assertEquals("SH", r.pending());
    assertEquals("し", r.copy().push('i'));
    assertTrue(r.back());
    assertEquals("S", r.pending());
    assertEquals("す", r.push('U'));
    assertFalse(r.back());
    check("KY", "KY");
    check("N.", "ん。");
  }
}
