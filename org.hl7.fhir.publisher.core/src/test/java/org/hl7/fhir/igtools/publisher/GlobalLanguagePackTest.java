package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;

import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.model.core.CanonicalResource;
import org.hl7.fhir.model.core.CodeSystem;
import org.hl7.fhir.model.core.ImplementationGuide;
import org.hl7.fhir.model.utilities.CodeSystemUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class GlobalLanguagePackTest {
  private PublisherIGLoader loader;

  @BeforeEach
  void setup() throws Exception {
    loader = new PublisherIGLoader(new PublisherSettings());
    loader.pf = new PublisherFields();
    loader.pf.defaultTranslationLang = "cs";
    loader.pf.sourceIg = new ImplementationGuide();
    loader.pf.igpkp = new IGKnowledgeProvider(null, "http://hl7.org/fhir",
        "http://example.org/lang", null, new ArrayList<>(), false, null,
        new ArrayList<>(), null, new ArrayList<>(), null, null);
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void globalFlagImpliesLanguagePackRegardlessOfParameterOrder(boolean globalFirst) throws Exception {
    if (globalFirst) {
      loader.applyLanguagePackParameter("lang-pack-global", "true");
      loader.applyLanguagePackParameter("lang-pack", "false");
    } else {
      loader.applyLanguagePackParameter("lang-pack", "false");
      loader.applyLanguagePackParameter("lang-pack-global", "true");
    }

    for (boolean content : new boolean[] {false, true}) {
      CodeSystem supplement = supplement(content);
      assertTrue(CodeSystemUtilities.isLangPack(supplement));
      assertTrue(CodeSystemUtilities.isGlobalSupplement(supplement));
    }
  }

  @Test
  void falseGlobalFlagKeepsAnOrdinaryLanguagePack() throws Exception {
    loader.applyLanguagePackParameter("lang-pack", "true");
    loader.applyLanguagePackParameter("lang-pack-global", "false");

    CodeSystem supplement = supplement(false);
    assertTrue(CodeSystemUtilities.isLangPack(supplement));
    assertFalse(CodeSystemUtilities.isGlobalSupplement(supplement));
  }

  @Test
  void globalFlagDefaultsToFalse() throws Exception {
    CodeSystem supplement = supplement(false);
    assertFalse(CodeSystemUtilities.isLangPack(supplement));
    assertFalse(CodeSystemUtilities.isGlobalSupplement(supplement));

    loader.applyLanguagePackParameter("lang-pack", "true");
    assertFalse(CodeSystemUtilities.isGlobalSupplement(supplement(false)));
  }

  @Test
  void explicitlyDisablingGlobalDoesNotEnableALanguagePack() throws Exception {
    loader.applyLanguagePackParameter("lang-pack-global", "true");
    loader.applyLanguagePackParameter("lang-pack-global", "false");

    CodeSystem supplement = supplement(false);
    assertFalse(CodeSystemUtilities.isLangPack(supplement));
    assertFalse(CodeSystemUtilities.isGlobalSupplement(supplement));
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "yes", "TRUE"})
  void invalidGlobalFlagIsRejected(String value) {
    assertThrows(FHIRException.class, () -> loader.applyLanguagePackParameter("lang-pack-global", value));
  }

  @Test
  void camelCaseNameIsNotAnAlias() {
    assertThrows(IllegalArgumentException.class,
        () -> loader.applyLanguagePackParameter("globalLanguagePack", "true"));
  }

  private CodeSystem supplement(boolean content) throws Exception {
    CodeSystem source = new CodeSystem();
    source.setId("source");
    source.setUrl("http://example.org/CodeSystem/source");
    Method method = PublisherIGLoader.class.getDeclaredMethod("makeSupplement", CanonicalResource.class, boolean.class);
    method.setAccessible(true);
    return (CodeSystem) method.invoke(loader, source, content);
  }
}
