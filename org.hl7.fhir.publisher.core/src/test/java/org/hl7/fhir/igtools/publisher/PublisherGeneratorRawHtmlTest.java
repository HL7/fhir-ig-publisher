package org.hl7.fhir.igtools.publisher;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * descriptions are markdown: raw html in them is a QA error (and stops a ci-build) - see PublisherGenerator.checkDescriptionsForHtml
 */
class PublisherGeneratorRawHtmlTest {

  @ParameterizedTest
  @ValueSource(strings = {
    "<b>bold</b>",
    "a <img/src=x onerror=alert(1)> b",
    "<svg/onload=alert(1)>",
    "<!-- comment -->",
    "<javascript:alert(1)>",
    "a<b",
    "</p>",
    "<?xml x?>"
  })
  void rawHtml(String md) {
    Assertions.assertTrue(PublisherGenerator.hasRawHtml(md), md);
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "plain *markdown* [x](http://example.org/y)",
    "a < b and c<5",
    "see <https://example.org/x> or <mailto:a@b.org>",
    "x -> y <= z"
  })
  void notRawHtml(String md) {
    Assertions.assertFalse(PublisherGenerator.hasRawHtml(md), md);
  }
}
