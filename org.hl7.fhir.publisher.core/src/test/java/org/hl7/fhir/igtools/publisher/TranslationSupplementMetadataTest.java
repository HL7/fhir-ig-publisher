package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;

import org.hl7.fhir.model.core.CanonicalResource;
import org.hl7.fhir.model.core.CodeSystem;
import org.hl7.fhir.model.core.ImplementationGuide;
import org.junit.jupiter.api.Test;

class TranslationSupplementMetadataTest {

  @Test
  void versionedSourceRetainsItsVersion() throws Exception {
    CodeSystem source = source();
    source.setVersion("4.0.1");
    source.setCaseSensitive(true);
    CodeSystem supplement = supplement(source, false);

    assertEquals("http://example.org/CodeSystem/source|4.0.1", supplement.getSupplements());
    assertFalse(supplement.hasCaseSensitive());
    assertTrue(supplement.hasExperimental());
    assertFalse(supplement.getExperimental());
  }

  @Test
  void unversionedSourceDoesNotGetAnInventedVersion() throws Exception {
    CodeSystem supplement = supplement(source(), false);

    assertEquals("http://example.org/CodeSystem/source", supplement.getSupplements());
    assertFalse(supplement.hasCaseSensitive());
  }

  @Test
  void experimentalStatusBelongsToTheLanguagePack() throws Exception {
    CodeSystem source = source();
    source.setExperimental(false);
    CodeSystem supplement = supplement(source, true);

    assertTrue(supplement.hasExperimental());
    assertTrue(supplement.getExperimental());
  }

  private CodeSystem source() {
    CodeSystem source = new CodeSystem();
    source.setId("source");
    source.setUrl("http://example.org/CodeSystem/source");
    return source;
  }

  private CodeSystem supplement(CodeSystem source, boolean experimental) throws Exception {
    PublisherIGLoader loader = new PublisherIGLoader(new PublisherSettings());
    loader.pf = new PublisherFields();
    loader.pf.defaultTranslationLang = "cs";
    loader.pf.sourceIg = new ImplementationGuide().setExperimental(experimental);
    loader.pf.setLanguagePack(true);
    loader.pf.igpkp = new IGKnowledgeProvider(null, "http://hl7.org/fhir",
        "http://example.org/lang", null, new ArrayList<>(), false, null,
        new ArrayList<>(), null, new ArrayList<>(), null, null);
    Method method = PublisherIGLoader.class.getDeclaredMethod("makeSupplement", CanonicalResource.class, boolean.class);
    method.setAccessible(true);
    return (CodeSystem) method.invoke(loader, source, false);
  }
}
