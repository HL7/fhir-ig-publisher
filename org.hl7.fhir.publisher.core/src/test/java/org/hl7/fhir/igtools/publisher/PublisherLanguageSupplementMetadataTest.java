package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Map;

import org.hl7.fhir.model.ModelContext;
import org.hl7.fhir.model.core.BooleanType;
import org.hl7.fhir.model.core.CanonicalResource;
import org.hl7.fhir.model.core.CodeSystem;
import org.hl7.fhir.model.core.CodeType;
import org.hl7.fhir.model.core.Enumerations.CodeSystemContentMode;
import org.hl7.fhir.model.core.PackageInformation;
import org.hl7.fhir.model.core.ValueSet;
import org.hl7.fhir.services.context.CanonicalResourceProxy;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PublisherLanguageSupplementMetadataTest {
  private static final String SYSTEM = "urn:ietf:bcp:47";
  private static final String TYPE = "http://hl7.org/fhir/StructureDefinition/codesystem-supplement-type";
  private static final String GLOBAL = "http://hl7.org/fhir/StructureDefinition/codesystem-supplement-global";
  private static final String URL = "https://example.org/CodeSystem/language-names";
  private final PublisherGenerator generator = new PublisherGenerator(new PublisherSettings());
  private SimpleWorkerContext context;

  @BeforeEach
  void setup() throws Exception {
    PublisherFields fields = new PublisherFields();
    fields.context = spy(new SimpleWorkerContext.SimpleWorkerContextBuilder(ModelContext.fullCoreContext()).fromNothing());
    context = fields.context;
    context.setAllowLoadingDuplicates(true);
    generator.setPf(fields);
  }

  @Test
  void languageMetadataUsesOnlyTheSupplementIndex() throws Exception {
    context.registerResourceFromPackage(new CanonicalResourceProxy("CodeSystem", "unrelated",
        "https://example.org/CodeSystem/unrelated", "1.0.0", null, null, "complete") {
      @Override
      public CanonicalResource loadResource() {
        throw new AssertionError("Language metadata must not load unrelated CodeSystems");
      }
    }, new PackageInformation("example.unrelated", "1.0.0", "6.0.0", null));
    CodeSystem pack = supplement("1.0.0", true);
    name(pack, "en", "cs", "angličtina");
    context.cacheResource(pack);

    JsonArray languages = generate(english(), null);

    assertEquals("angličtina", language(languages, "en").asString("display-cs"));
    verify(context, times(1)).fetchSupplementsFor(SYSTEM, null);
    verify(context, never()).fetchResourcesByType(CodeSystem.class);
  }

  @Test
  void globalPackNamesAnExternalSystemWithoutItsBaseCodeSystemOrValueSet() throws Exception {
    CodeSystem pack = supplement("1.0.0", true);
    name(pack, "cs", "cs", "čeština");
    name(pack, "en", "cs", "angličtina");
    context.cacheResource(pack);

    JsonArray languages = generate(english(), null);

    assertEquals("čeština", language(languages, "cs").asString("display-cs"));
    assertEquals("čeština", language(languages, "cs").asString("display"));
    assertEquals("Czech", language(languages, "cs").asString("display-en"));
    assertEquals("angličtina", language(languages, "en").asString("display-cs"));
    assertEquals("English", language(languages, "en").asString("display"));
    assertFalse(language(languages, "cs").asBoolean("rtl"));
    assertEquals("angličtina", pack.getConceptList().get(1).getDesignationList().get(0).getValue());
  }

  @Test
  void csvAndValueSetNamesRetainTheirPrecedence() throws Exception {
    CodeSystem pack = supplement("1.0.0", true);
    name(pack, "cs", "cs", "pack Czech");
    name(pack, "en", "cs", "pack English");
    context.cacheResource(pack);
    ValueSet vs = new ValueSet();
    vs.getCompose().addInclude().setSystem(SYSTEM).addConcept().setCode("en")
        .addDesignation().setLanguage("cs").setValue("ValueSet English");
    Map<String, Map<String, String>> csv = Map.of("cs", Map.of("cs", "CSV Czech"));

    JsonArray languages = generate(csv, vs);

    assertEquals("CSV Czech", language(languages, "cs").asString("display-cs"));
    assertEquals("ValueSet English", language(languages, "en").asString("display-cs"));
  }

  @Test
  void nonGlobalPacksAreNotAppliedImplicitly() throws Exception {
    CodeSystem pack = supplement("1.0.0", false);
    name(pack, "en", "cs", "angličtina");
    context.cacheResource(pack);

    assertFalse(language(generate(english(), null), "en").has("display-cs"));
  }

  @Test
  void supplementsForOtherSystemsOrVersionsAreNotUsed() throws Exception {
    CodeSystem unrelated = supplement("1.0.0", true);
    unrelated.setSupplements("http://example.org/CodeSystem/other");
    name(unrelated, "en", "cs", "other system");
    context.cacheResource(unrelated);
    CodeSystem versioned = supplement("1.0.0", true);
    versioned.setUrl(URL + "-versioned");
    versioned.setSupplements(SYSTEM + "|4.0.1");
    name(versioned, "en", "cs", "versioned system");
    context.cacheResource(versioned);

    assertFalse(language(generate(english(), null), "en").has("display-cs"));
  }

  @Test
  void latestVersionOfEachPackIsUsed() throws Exception {
    CodeSystem older = supplement("1.0.0", true);
    name(older, "en", "cs", "old name");
    CodeSystem newer = supplement("2.0.0", true);
    name(newer, "en", "cs", "angličtina");
    context.cacheResource(newer);
    context.cacheResource(older);

    assertEquals("angličtina", language(generate(english(), null), "en").asString("display-cs"));
  }

  @Test
  void newerNonGlobalVersionDoesNotResurrectAnOlderGlobalPack() throws Exception {
    CodeSystem older = supplement("1.0.0", true);
    name(older, "en", "cs", "old name");
    CodeSystem newer = supplement("2.0.0", false);
    name(newer, "en", "cs", "private name");
    context.cacheResource(older);
    context.cacheResource(newer);

    assertFalse(language(generate(english(), null), "en").has("display-cs"));
  }

  @Test
  void missingOrEmptyDesignationsKeepTheExistingFallback() throws Exception {
    CodeSystem pack = supplement("1.0.0", true);
    name(pack, "cs", "cs", "");
    name(pack, "en", "de", "Englisch");
    context.cacheResource(pack);

    JsonArray languages = generate(english(), null);

    assertFalse(language(languages, "cs").has("display-cs"));
    assertFalse(language(languages, "en").has("display-cs"));
    assertEquals("čeština", language(languages, "cs").asString("display"));
    assertEquals("English", language(languages, "en").asString("display"));
  }

  @Test
  void displayDesignationsAreAcceptedAndSynonymsAreIgnored() throws Exception {
    CodeSystem pack = supplement("1.0.0", true);
    name(pack, "en", "cs", "not the display");
    pack.getConceptList().get(0).getDesignationList().get(0).getUse()
        .setSystem("http://terminology.hl7.org/CodeSystem/designation-usage").setCode("synonym");
    pack.getConceptList().get(0).addDesignation().setLanguage("cs").setValue("angličtina")
        .getUse().setSystem("http://terminology.hl7.org/CodeSystem/designation-usage").setCode("display");
    context.cacheResource(pack);

    assertEquals("angličtina", language(generate(english(), null), "en").asString("display-cs"));
  }

  @Test
  void nestedConceptsAndRightToLeftLanguageMetadataAreSupported() throws Exception {
    CodeSystem pack = supplement("1.0.0", true);
    pack.addConcept().setCode("parent").addConcept().setCode("ar")
        .addDesignation().setLanguage("cs").setValue("arabština");
    context.cacheResource(pack);

    JsonArray languages = generator.generateLanguageMetadata(List.of("cs", "ar"), Map.of(), null);

    assertEquals("arabština", language(languages, "ar").asString("display-cs"));
    assertTrue(language(languages, "ar").asBoolean("rtl"));
  }

  @Test
  void globalFlagAloneDoesNotMakeAnOrdinaryCodeSystemALanguagePack() throws Exception {
    CodeSystem pack = supplement("1.0.0", true);
    pack.setContent(CodeSystemContentMode.COMPLETE);
    name(pack, "en", "cs", "not a supplement");
    context.cacheResource(pack);

    assertFalse(language(generate(english(), null), "en").has("display-cs"));
  }

  private JsonArray generate(Map<String, Map<String, String>> names, ValueSet vs) throws Exception {
    return generator.generateLanguageMetadata(List.of("cs", "en"), names, vs);
  }

  private static CodeSystem supplement(String version, boolean global) {
    CodeSystem pack = new CodeSystem();
    pack.setUrl(URL);
    pack.setVersion(version);
    pack.setContent(CodeSystemContentMode.SUPPLEMENT);
    pack.setSupplements(SYSTEM);
    pack.addExtension(TYPE, new CodeType("lang-pack"));
    pack.addExtension(GLOBAL, new BooleanType(global));
    return pack;
  }

  private static void name(CodeSystem pack, String code, String language, String value) {
    pack.addConcept().setCode(code).addDesignation().setLanguage(language).setValue(value);
  }

  private static Map<String, Map<String, String>> english() {
    return Map.of("en", Map.of("cs", "Czech", "en", "English"));
  }

  private static JsonObject language(JsonArray languages, String code) {
    return languages.asJsonObjects().stream().filter(language -> code.equals(language.asString("code")))
        .findFirst().orElseThrow();
  }
}
