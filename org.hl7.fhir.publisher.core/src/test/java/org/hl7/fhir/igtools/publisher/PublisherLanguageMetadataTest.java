package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import org.hl7.fhir.model.core.ValueSet;
import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.junit.jupiter.api.Test;

class PublisherLanguageMetadataTest {

  private final PublisherGenerator generator = new PublisherGenerator(new PublisherSettings());

  PublisherLanguageMetadataTest() {
    generator.setPf(new PublisherFields());
  }

  @Test
  void missingCzechCsvEntryStillProducesNativeDisplay() throws IOException {
    JsonArray languages = generator.generateLanguageMetadata(List.of("cs", "en"), englishAndSpanish(), null);

    JsonObject czech = language(languages, "cs");
    assertEquals("čeština", czech.asString("display"));
    assertFalse(czech.asBoolean("rtl"));
    assertEquals("English", language(languages, "en").asString("display"));
  }

  @Test
  void translatedNamesBelongToTheLanguageTheyDescribe() throws IOException {
    JsonArray languages = generator.generateLanguageMetadata(List.of("en", "es"), englishAndSpanish(), null);

    JsonObject english = language(languages, "en");
    assertEquals("English", english.asString("display"));
    assertEquals("English", english.asString("display-en"));
    assertEquals("Inglés", english.asString("display-es"));
    JsonObject spanish = language(languages, "es");
    assertEquals("Español", spanish.asString("display"));
    assertEquals("Spanish", spanish.asString("display-en"));
    assertEquals("Español", spanish.asString("display-es"));
  }

  @Test
  void missingValueSetConceptDoesNotThrow() throws IOException {
    ValueSet valueSet = new ValueSet();
    valueSet.getCompose().addInclude().setSystem("urn:ietf:bcp:47")
        .addConcept().setCode("en").setDisplay("English");

    JsonArray languages = generator.generateLanguageMetadata(List.of("cs", "en"), Map.of(), valueSet);

    assertEquals("čeština", language(languages, "cs").asString("display"));
    assertEquals("English", language(languages, "en").asString("display"));
  }

  @Test
  void valueSetDesignationsSupplyNativeAndTranslatedNames() throws IOException {
    ValueSet valueSet = new ValueSet();
    ValueSet.ConceptReferenceComponent czech = valueSet.getCompose().addInclude()
        .setSystem("urn:ietf:bcp:47").addConcept().setCode("cs").setDisplay("Czech");
    czech.addDesignation().setLanguage("cs").setValue("Čeština");
    czech.addDesignation().setLanguage("en").setValue("Czech");

    JsonObject language = language(generator.generateLanguageMetadata(List.of("cs", "en"), Map.of(), valueSet), "cs");

    assertEquals("Čeština", language.asString("display"));
    assertEquals("Čeština", language.asString("display-cs"));
    assertEquals("Czech", language.asString("display-en"));
  }

  @Test
  void emptyNativeTranslationFallsBackWithoutWritingAnEmptyName() throws IOException {
    Map<String, Map<String, String>> names = Map.of("cs", Map.of("cs", ""), "en", Map.of("cs", "Czech"));

    JsonObject czech = language(generator.generateLanguageMetadata(List.of("cs", "en"), names, null), "cs");

    assertEquals("čeština", czech.asString("display"));
    assertFalse(czech.has("display-cs"));
    assertEquals("Czech", czech.asString("display-en"));
  }

  @Test
  void unknownJavaLocaleUsesTheAvailableEnglishName() throws IOException {
    Map<String, Map<String, String>> names = Map.of("en", Map.of("zz", "Example language"));

    JsonObject language = language(generator.generateLanguageMetadata(List.of("zz"), names, null), "zz");

    assertEquals("Example language", language.asString("display"));
  }

  @Test
  void regionalLocalesAndRightToLeftMetadataArePreserved() throws IOException {
    JsonArray languages = generator.generateLanguageMetadata(List.of("cs-CZ", "ar"), Map.of(), null);

    assertNotNull(language(languages, "cs-CZ").asString("display"));
    assertFalse(language(languages, "cs-CZ").asString("display").isBlank());
    assertFalse(language(languages, "cs-CZ").asBoolean("rtl"));
    assertTrue(language(languages, "ar").asBoolean("rtl"));
  }

  private static Map<String, Map<String, String>> englishAndSpanish() {
    return Map.of("en", Map.of("en", "English", "es", "Spanish"),
        "es", Map.of("en", "Inglés", "es", "Español"));
  }

  private static JsonObject language(JsonArray languages, String code) {
    return languages.asJsonObjects().stream().filter(language -> code.equals(language.asString("code")))
        .findFirst().orElseThrow();
  }
}
