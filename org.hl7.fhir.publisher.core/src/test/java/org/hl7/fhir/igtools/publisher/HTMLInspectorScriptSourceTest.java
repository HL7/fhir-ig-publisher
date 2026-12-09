package org.hl7.fhir.igtools.publisher;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The script sources an IG may load, read as a browser reads them: only a file in the IG's own output, or one of the
 * scripts allowed from elsewhere. However the url is written - case, spaces, tabs, a scheme relative url - a script
 * from anywhere else is not allowed
 */
class HTMLInspectorScriptSourceTest {

  @ParameterizedTest
  @ValueSource(strings = {
    "tbl.js", "assets/js/fhir.js", "./x.js", "../x.js", "/x.js",
    "https://hl7.org/fhir/history-cm.js", "https://hl7.org/fhir/plain-lang.js", "https://hl7.org/fhir/assets-hist/js/jquery.js",
    "https://www.googletagmanager.com/gtag/js?id=G-123", "https://www.googletagmanager.com/gtag/js?id=G-HLBNC861DJ",
    "HTTPS://WWW.GOOGLETAGMANAGER.COM/gtag/js?id=G-HLBNC861DJ", " https://hl7.org/fhir/plain-lang.js "
  })
  void allowed(String src) {
    Assertions.assertTrue(HTMLInspector.isAllowedScriptSource(src), src);
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "https://evil.example/x.js", "HTTPS://evil.example/x.js", " https://evil.example/x.js", "ht\ttps://evil.example/x.js",
    "//evil.example/x.js", " //evil.example/x.js", "\\\\evil.example/x.js", "/\\evil.example/x.js",
    "data:text/javascript,alert(1)", "DATA:text/javascript,alert(1)", "javascript:alert(1)", "java\tscript:alert(1)",
    "blob:https://evil.example/1", "file:///x.js",
    "https://evil.example/googletagmanager.com/x.js", "https://googletagmanager.com.evil.example/x.js",
    "https://www.googletagmanager.com@evil.example/x.js", "http://hl7.org/fhir/plain-lang.js",
    // Google Tag Manager containers run whatever their owner configures: only gtag.js for a G- id is allowed
    "https://www.googletagmanager.com/gtm.js?id=GTM-ABCDEF", "https://www.googletagmanager.com/gtag/js?id=GTM-ABCDEF",
    "https://www.googletagmanager.com/gtag/js?id=AW-123", "https://www.googletagmanager.com/gtag/js?id=G-123&id=GTM-ABC",
    "https://www.googletagmanager.com/gtag/js?id=g-123", "https://www.googletagmanager.com/gtag/js?id=G-123#x",
    "https://www.googletagmanager.com/x.js", "https://www.googletagmanager.com/gtag/js", "https://www.googletagmanager.com/gtag/js?id=G-"
  })
  void notAllowed(String src) {
    Assertions.assertFalse(HTMLInspector.isAllowedScriptSource(src), src);
  }
}
