package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class CliParamsTest {

  @Test
  void getNamedParam_returnsFirstValue() {
    String[] args = {"-foo", "a", "-foo", "b"};
    assertEquals("a", CliParams.getNamedParam(args, "-foo"));
  }

  @Test
  void getNamedParam_missingFlagReturnsNull() {
    assertNull(CliParams.getNamedParam(new String[]{"-bar", "x"}, "-foo"));
  }

  @Test
  void hasNamedParam_detectsFlagWithoutValue() {
    assertTrue(CliParams.hasNamedParam(new String[]{"-gui"}, "-gui"));
  }

  @Test
  void getNamedParams_collectsAllOccurrencesInOrder() {
    String[] args = {"-po", "a.po", "-po", "b.po", "-other", "x", "-po", "c.po"};
    List<String> values = CliParams.getNamedParams(args, "-po");
    assertEquals(List.of("a.po", "b.po", "c.po"), values);
  }

  @Test
  void getNamedParams_returnsEmptyWhenFlagAbsent() {
    assertTrue(CliParams.getNamedParams(new String[]{"-x", "1"}, "-po").isEmpty());
  }

  @Test
  void getNamedParams_ignoresTrailingFlagWithNoValue() {
    String[] args = {"-po", "a.po", "-po"};
    assertEquals(List.of("a.po"), CliParams.getNamedParams(args, "-po"));
  }

  @Test
  void getThreads_offByDefault() {
    assertEquals(0, CliParams.getThreads(new String[]{"-ig", "x"}, 16, null));
    assertEquals(0, new PublisherSettings().getThreads());
  }

  @Test
  void getThreads_usesTheNumberAskedFor() {
    assertEquals(12, CliParams.getThreads(new String[]{"-ig", "x", "-threads", "12"}, 16, null));
    assertEquals(0, CliParams.getThreads(new String[]{"-threads", "0"}, 16, null));
    assertEquals(4, CliParams.getThreads(new String[]{"-threads", " 4 "}, 16, null));
    assertEquals(64, CliParams.getThreads(new String[]{"-threads", "64"}, 16, null));
  }

  @Test
  void getThreads_threadedIsOnePerCore() {
    assertEquals(16, CliParams.getThreads(new String[]{"-ig", "x", "-threaded"}, 16, null));
  }

  @Test
  void getThreads_usesTheSettingWhenTheCommandLineSaysNothing() {
    assertEquals(6, CliParams.getThreads(new String[]{"-ig", "x"}, 16, "6"));
    assertEquals(64, CliParams.getThreads(new String[]{"-ig", "x"}, 16, "64"));
    assertEquals(0, CliParams.getThreads(new String[]{"-ig", "x"}, 16, "0"));
    assertEquals(10, CliParams.getThreads(new String[]{"-ig", "x"}, 16, "*"));
    assertEquals(4, CliParams.getThreads(new String[]{"-ig", "x"}, 4, "*"));
  }

  @Test
  void getThreads_theCommandLineWinsOverTheSetting() {
    assertEquals(2, CliParams.getThreads(new String[]{"-threads", "2"}, 16, "*"));
    assertEquals(0, CliParams.getThreads(new String[]{"-threads", "0"}, 16, "*"));
    assertEquals(16, CliParams.getThreads(new String[]{"-threaded"}, 16, "3"));
  }

  @Test
  void getThreads_rejectsValuesThatAreNotACount() {
    for (String v : new String[]{"-1", "two", "1.5", ""}) {
      assertThrows(IllegalArgumentException.class, () -> CliParams.getThreads(new String[]{"-threads", v}, 16, null), v);
    }
    assertThrows(IllegalArgumentException.class, () -> CliParams.getThreads(new String[]{"-ig", "x", "-threads"}, 16, null));
    for (String v : new String[]{"-1", "all", "1.5"}) {
      assertThrows(IllegalArgumentException.class, () -> CliParams.getThreads(new String[]{"-ig", "x"}, 16, v), v);
    }
  }
}
