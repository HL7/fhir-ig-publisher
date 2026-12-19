package org.hl7.fhir.igtools.web;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.hl7.fhir.utilities.json.parser.JsonParser;
import org.hl7.fhir.utilities.npm.PackageList;
import org.junit.jupiter.api.Test;

class PublishBoxStatementGeneratorTest {

  private static final String ATTACK = "<script>alert(1)</script>\"><img src=x>";

  private PackageList list(String title, String sequence, String rootVersion, String rootPath) throws IOException {
    return new PackageList(JsonParser.parseObject("{\"package-id\": \"hl7.fhir.uv.test\", \"title\": " + quote(title)
      + ", \"canonical\": \"http://hl7.org/fhir/uv/test\", \"list\": ["
      + "{\"version\": \"current\", \"path\": \"http://build.fhir.org/ig/HL7/test\", \"status\": \"ci-build\", \"current\": true},"
      + "{\"version\": " + quote(rootVersion) + ", \"path\": " + quote(rootPath) + ", \"status\": \"trial-use\", \"sequence\": \"STU 2\", \"fhirversion\": \"4.0.1\", \"current\": true},"
      + "{\"version\": \"1.0.0\", \"path\": \"http://hl7.org/fhir/uv/test/STU1\", \"status\": \"trial-use\", \"sequence\": " + quote(sequence) + ", \"fhirversion\": \"4.0.1\"}"
      + "]}"));
  }

  private static String quote(String s) {
    return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
  }

  @Test
  void ordinaryStatement() throws IOException {
    PackageList pl = list("Test IG", "STU 1", "2.0.0", "http://hl7.org/fhir/uv/test/STU2");
    String f = PublishBoxStatementGenerator.genFragment(pl, pl.list().get(2), pl.current(), pl.canonical(), false, false);
    assertTrue(f.startsWith("This page is part of the Test IG (v1.0.0: <a data-no-external=\"true\" href=\"https://confluence.hl7.org/display/HL7/HL7+Balloting\" title=\"Standard for Trial-Use\">STU</a> 1)"), f);
    assertTrue(f.contains(">2.0.0</a>"), f);
  }

  @Test
  void packageListContentIsEscaped() throws IOException {
    // the fragment goes into every page of the published IG after the html checks, so nothing from the package list gets in as markup
    PackageList pl = list(ATTACK, "STU " + ATTACK, "2.0.0","http://x.org/\"><script>alert(2)</script>");
    String f = PublishBoxStatementGenerator.genFragment(pl, pl.list().get(2), pl.current(), pl.canonical(), false, false);
    assertFalse(f.contains("<script"), f);
    assertFalse(f.contains("<img"), f);
    assertFalse(f.contains("\"><"), f);
    assertTrue(f.contains("&lt;script&gt;alert(1)&lt;/script&gt;&quot;&gt;&lt;img src=x&gt;"), f);
  }

  @Test
  void withdrawnStatementIsEscaped() throws IOException {
    PackageList pl = list(ATTACK, "STU 1", "2.0.0", "http://hl7.org/fhir/uv/test/STU2");
    pl.list().get(2).json().set("status", "withdrawn");
    String f = PublishBoxStatementGenerator.genFragment(pl, pl.list().get(2), pl.current(), pl.canonical(), false, false);
    assertFalse(f.contains("<script"), f);
    assertFalse(f.contains("<img"), f);
    assertTrue(f.startsWith("This page is the &lt;script&gt;"), f);
  }
}
