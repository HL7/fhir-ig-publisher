package org.hl7.fhir.igtools.publisher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What files in an IG's output can do on a web server: run there, or be run by a browser that opens them
 */
class OutputFileSecurityTest {

  @TempDir
  Path dir;

  @BeforeEach
  void setUp() {
    TrustedScripts.reset();
  }

  @ParameterizedTest
  @ValueSource(strings = {"x.php", "X.PHP", "index.php", "a.php.txt", "a.Php5", "x.phtml", "web.config", "WEB.CONFIG", ".htaccess", ".user.ini",
    "x.asp", "x.aspx", "x.ashx", "x.cshtml", "x.shtml", "x.stm", "x.jsp", "x.cgi", "x.cfm", "global.asax"})
  void serverSide(String name) {
    Assertions.assertTrue(OutputFileSecurity.isServerSideFile(name), name);
  }

  @ParameterizedTest
  @ValueSource(strings = {"x.txt", "x.html", "php", "phpinfo.txt", "x.json", "x.config", "web.config.txt.html", "x.xml", "aspects.html", "x.js"})
  void notServerSide(String name) {
    // (web.config.txt.html: 'config' isn't an extension a server runs; the name web.config itself is the problem)
    Assertions.assertFalse(OutputFileSecurity.isServerSideFile(name), name);
  }

  @Test
  void kinds() {
    Assertions.assertEquals(OutputFileSecurity.FileKind.PAGE, OutputFileSecurity.kind("a.HTML"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.PAGE, OutputFileSecurity.kind("a.xht"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.PAGE, OutputFileSecurity.kind("a.svg"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.XML, OutputFileSecurity.kind("Patient-x.xml"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.XML, OutputFileSecurity.kind("a.xsl"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.INERT, OutputFileSecurity.kind("qa.txt"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.INERT, OutputFileSecurity.kind("package.tgz"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.UNKNOWN, OutputFileSecurity.kind("a.foo"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.UNKNOWN, OutputFileSecurity.kind("CNAME"));
    Assertions.assertEquals(OutputFileSecurity.FileKind.UNKNOWN, OutputFileSecurity.kind("a.html.foo"));
  }

  private File file(String name, String content) throws IOException {
    File f = dir.resolve(name).toFile();
    Files.writeString(f.toPath(), content, StandardCharsets.UTF_8);
    return f;
  }

  @Test
  void sniffing() throws IOException {
    Assertions.assertEquals("html", OutputFileSecurity.sniff(file("a.foo", "\n  <script>alert(1)</script>")));
    Assertions.assertEquals("html", OutputFileSecurity.sniff(file("b.foo", "﻿<div>x</div>")));
    Assertions.assertEquals("xml", OutputFileSecurity.sniff(file("c.foo", "<?xml version=\"1.0\"?><x/>")));
    Assertions.assertNull(OutputFileSecurity.sniff(file("d.foo", "library X version '1'")));
    Assertions.assertNull(OutputFileSecurity.sniff(file("e.foo", "")));
  }

  private List<PageScriptPolicy.Violation> xml(String content) throws IOException {
    return OutputFileSecurity.checkXml(file("t.xml", content), new PageScriptPolicy(dir.toFile().getAbsolutePath()));
  }

  @Test
  void fhirResourceIsFine() throws IOException {
    Assertions.assertEquals(List.of(), xml("<?xml version=\"1.0\" encoding=\"UTF-8\"?><Patient xmlns=\"http://hl7.org/fhir\"><id value=\"x\"/>"
      + "<text><status value=\"generated\"/><div xmlns=\"http://www.w3.org/1999/xhtml\"><p>A <a href=\"Patient-y.html\">patient</a> <img src=\"x.png\" alt=\"x\"/></p></div></text>"
      + "<extension url=\"http://x.org/script\"><valueString value=\"&lt;script&gt;alert(1)&lt;/script&gt;\"/></extension>"
      + "<script xmlns=\"http://hl7.org/fhir\"><value value=\"not html\"/></script></Patient>"));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    // script in the XHTML namespace runs in an XML document
    "<x><h:script xmlns:h=\"http://www.w3.org/1999/xhtml\">alert(1)</h:script></x>",
    "<Patient xmlns=\"http://hl7.org/fhir\"><text><div xmlns=\"http://www.w3.org/1999/xhtml\"><script>alert(1)</script></div></text></Patient>",
    // event handlers
    "<x><img xmlns=\"http://www.w3.org/1999/xhtml\" src=\"x\" onerror=\"alert(1)\"/></x>",
    "<x><svg xmlns=\"http://www.w3.org/2000/svg\" onload=\"alert(1)\"/></x>",
    "<x><div xmlns=\"http://www.w3.org/1999/xhtml\"><y xmlns=\"urn:other\"><b xmlns=\"http://www.w3.org/1999/xhtml\" onclick=\"alert(1)\">x</b></y></div></x>",
    // urls
    "<x><a xmlns=\"http://www.w3.org/1999/xhtml\" href=\"java&#9;script:alert(1)\">x</a></x>",
    "<x xmlns:xl=\"http://www.w3.org/1999/xlink\"><y xl:href=\"javascript:alert(1)\"/></x>",
    "<x><math xmlns=\"http://www.w3.org/1998/Math/MathML\"><mi href=\"javascript:alert(1)\">x</mi></math></x>",
    // stylesheets, frames
    "<?xml-stylesheet type=\"text/xsl\" href=\"evil.xsl\"?><x/>",
    "<x><iframe xmlns=\"http://www.w3.org/1999/xhtml\" src=\"x.html\"/></x>",
    // can't be checked
    "<!DOCTYPE x [<!ENTITY e \"y\">]><x>&e;</x>",
    "<x><y></x>"
  })
  void active(String content) throws IOException {
    Assertions.assertFalse(xml(content).isEmpty(), content);
  }
}
