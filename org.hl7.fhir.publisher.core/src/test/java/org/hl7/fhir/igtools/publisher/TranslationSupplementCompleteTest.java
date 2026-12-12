package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.model.core.CanonicalResource;
import org.hl7.fhir.model.core.CodeSystem;
import org.hl7.fhir.model.core.Enumerations;
import org.hl7.fhir.model.core.ImplementationGuide;
import org.hl7.fhir.model.core.Resource;
import org.hl7.fhir.model.utilities.CodeSystemUtilities;
import org.hl7.fhir.services.elementmodel.LanguageUtils;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.utilities.i18n.JsonLangFileProducer;
import org.hl7.fhir.utilities.i18n.LanguageFileProducer;
import org.hl7.fhir.utilities.i18n.LanguageFileProducer.TranslationUnit;
import org.hl7.fhir.utilities.i18n.PoGetTextProducer;
import org.hl7.fhir.utilities.i18n.XLIFFProducer;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.json.parser.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TranslationSupplementCompleteTest {
  private static final String URL = "http://example.org/CodeSystem/source";
  private static final String VERSION = "2.1.1";
  @TempDir Path temp;

  private PublisherIGLoader loader() throws Exception {
    PublisherIGLoader loader = new PublisherIGLoader(new PublisherSettings());
    loader.pf = new PublisherFields();
    loader.pf.context = mock(SimpleWorkerContext.class);
    loader.pf.defaultTranslationLang = "cs";
    loader.pf.sourceIg = new ImplementationGuide().setExperimental(false);
    loader.pf.igpkp = new IGKnowledgeProvider(null, "http://hl7.org/fhir",
        "http://example.org/lang", null, new ArrayList<>(), false, null,
        new ArrayList<>(), null, new ArrayList<>(), null, null);
    return loader;
  }

  private CodeSystem source() {
    CodeSystem source = new CodeSystem();
    source.setId("source");
    source.setUrl(URL);
    source.setVersion(VERSION);
    source.setStatus(Enumerations.PublicationStatus.ACTIVE);
    source.addConcept().setCode("code").setDisplay("Example").setDefinition("Example definition");
    return source;
  }

  private CodeSystem supplement(PublisherIGLoader loader, CanonicalResource source, boolean content) throws Exception {
    Method method = PublisherIGLoader.class.getDeclaredMethod("makeSupplement", CanonicalResource.class, boolean.class);
    method.setAccessible(true);
    return (CodeSystem) method.invoke(loader, source, content);
  }

  @EnabledIfSystemProperty(named = "fhir.translationSupplement.integration", matches = "true")
  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void explicitSourceDefinitionsAndGlobalLanguagePackWorkTogether(String format) throws Exception {
    PublisherIGLoader loader = loader();
    loader.applyLanguagePackParameter("globalLanguagePack", "true");
    CodeSystem source = source();
    when(loader.pf.context.fetchResource(Resource.class, URL + "|" + VERSION)).thenReturn(source);
    Path file = translation(format);
    CanonicalResource resolved = loader.resolveTranslationSupplementSource(file.toFile(), "CodeSystem", "source", format);

    CodeSystem supplement = supplement(loader, resolved, false);
    Method load = PublisherIGLoader.class.getDeclaredMethod("loadTranslations", java.io.File.class, String.class);
    load.setAccessible(true);
    @SuppressWarnings("unchecked")
    List<TranslationUnit> units = (List<TranslationUnit>) load.invoke(loader, file.toFile(), format);
    assertEquals(2, units.size());
    new LanguageUtils(loader.pf.context).fillSupplement(supplement(loader, resolved, true), supplement, units);

    assertEquals(URL + "|" + VERSION, supplement.getSupplements());
    assertEquals("cs", supplement.getLanguage());
    assertTrue(CodeSystemUtilities.isLangPack(supplement));
    assertTrue(CodeSystemUtilities.isGlobalSupplement(supplement));
    assertEquals(1, supplement.getConceptList().size());
    CodeSystem.ConceptDefinitionComponent concept = supplement.getConceptList().get(0);
    assertEquals("code", concept.getCode());
    assertFalse(concept.hasDisplay());
    assertEquals("Česká definice", concept.getDefinition());
    assertEquals(1, concept.getDesignationList().size());
    assertEquals("cs", concept.getDesignationList().get(0).getLanguage());
    assertEquals("Příklad", concept.getDesignationList().get(0).getValue());
    verify(loader.pf.context, never()).fetchResourceById("CodeSystem", "source");
  }

  @ParameterizedTest
  @ValueSource(strings = {"globalLanguagePack", "lang-pack-global"})
  void globalFlagImpliesLanguagePackRegardlessOfParameterOrder(String name) throws Exception {
    for (boolean globalFirst : List.of(false, true)) {
      PublisherIGLoader loader = loader();
      if (globalFirst) {
        loader.applyLanguagePackParameter(name, "true");
        loader.applyLanguagePackParameter("lang-pack", "false");
      } else {
        loader.applyLanguagePackParameter("lang-pack", "false");
        loader.applyLanguagePackParameter(name, "true");
      }
      CodeSystem supplement = supplement(loader, source(), false);
      assertTrue(CodeSystemUtilities.isLangPack(supplement));
      assertTrue(CodeSystemUtilities.isGlobalSupplement(supplement));
    }
  }

  @Test
  void falseGlobalFlagKeepsAnOrdinaryLanguagePack() throws Exception {
    PublisherIGLoader loader = loader();
    loader.applyLanguagePackParameter("lang-pack", "true");
    loader.applyLanguagePackParameter("globalLanguagePack", "false");
    CodeSystem supplement = supplement(loader, source(), false);
    assertTrue(CodeSystemUtilities.isLangPack(supplement));
    assertFalse(CodeSystemUtilities.isGlobalSupplement(supplement));
  }

  @Test
  void globalFlagDefaultsToFalse() throws Exception {
    PublisherIGLoader loader = loader();
    assertFalse(CodeSystemUtilities.isGlobalSupplement(supplement(loader, source(), false)));
    loader.applyLanguagePackParameter("lang-pack", "true");
    assertFalse(CodeSystemUtilities.isGlobalSupplement(supplement(loader, source(), false)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "yes", "TRUE"})
  void invalidGlobalFlagIsRejected(String value) throws Exception {
    for (String name : List.of("globalLanguagePack", "lang-pack-global")) {
      PublisherIGLoader loader = loader();
      assertThrows(FHIRException.class, () -> loader.applyLanguagePackParameter(name, value));
    }
  }

  private Path translation(String format) throws Exception {
    List<TranslationUnit> units = List.of(
        new TranslationUnit("cs", "code", null, "Example", "Příklad"),
        new TranslationUnit("cs", "code@definition", null, "Example definition", "Česká definice"));
    LanguageFileProducer producer;
    switch (format) {
      case "po":
        producer = new PoGetTextProducer(temp.toString(), ".", false);
        break;
      case "json":
        producer = new JsonLangFileProducer(temp.toString(), ".", false);
        break;
      case "xliff":
        producer = new XLIFFProducer(temp.toString(), ".", false);
        break;
      default:
        throw new IllegalArgumentException(format);
    }
    String filename = "CodeSystem-source." + format;
    producer.produce("CodeSystem-source", "en", "cs", units, filename);
    Path file = temp.resolve(filename);
    switch (format) {
      case "po":
        Files.writeString(file, "#. fhir:sourceCanonical: " + URL + "|" + VERSION + "\n" + Files.readString(file));
        break;
      case "json":
        JsonObject json = JsonParser.parseObject(file.toFile());
        json.add("fhir:sourceCanonical", URL + "|" + VERSION);
        Files.writeString(file, JsonParser.compose(json, true));
        break;
      case "xliff":
        Files.writeString(file, Files.readString(file).replace("<xliff ",
            "<xliff xmlns:fhir=\"http://hl7.org/fhir\" fhir:sourceCanonical=\"" + URL + "|" + VERSION + "\" "));
        break;
      default:
        throw new IllegalArgumentException(format);
    }
    return file;
  }
}
