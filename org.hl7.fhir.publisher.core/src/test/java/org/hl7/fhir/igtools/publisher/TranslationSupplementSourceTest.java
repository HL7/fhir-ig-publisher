package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.model.core.CodeSystem;
import org.hl7.fhir.model.core.Resource;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.utilities.Utilities;
import org.hl7.fhir.utilities.i18n.LanguageFileProducer.TranslationUnit;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.json.parser.JsonParser;
import org.hl7.fhir.utilities.validation.ValidationMessage.IssueSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TranslationSupplementSourceTest {
  private static final String URL = "http://example.org/CodeSystem/source";
  @TempDir Path temp;
  private PublisherIGLoader loader;
  private SimpleWorkerContext context;

  @BeforeEach
  void setup() {
    context = mock(SimpleWorkerContext.class);
    loader = new PublisherIGLoader(new PublisherSettings());
    loader.pf = new PublisherFields();
    loader.pf.context = context;
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void explicitSourceOverridesAConflictingDependency(String format) throws Exception {
    CodeSystem intended = source("2.1.1");
    when(context.fetchResourceById("CodeSystem", "source")).thenReturn(source("0.1.0"));
    when(context.fetchResource(Resource.class, URL + "|2.1.1")).thenReturn(intended);

    assertSame(intended, resolve(translation(format, URL + "|2.1.1"), format));
    verify(context, never()).fetchResourceById("CodeSystem", "source");
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void legacyFilesKeepTheExistingLookup(String format) throws Exception {
    CodeSystem original = source("4.0.1");
    when(context.fetchResourceById("CodeSystem", "source")).thenReturn(original);

    assertSame(original, resolve(translation(format, null), format));
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void missingExplicitSourceDoesNotFallBack(String format) throws Exception {
    when(context.fetchResourceById("CodeSystem", "source")).thenReturn(source("0.1.0"));
    Path file = translation(format, URL + "|2.1.1");

    assertThrows(FHIRException.class, () -> resolve(file, format));
    verify(context, never()).fetchResourceById("CodeSystem", "source");
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void aDifferentVersionReturnedByTheContextIsRejected(String format) throws Exception {
    when(context.fetchResource(Resource.class, URL + "|2.1.1")).thenReturn(source("0.1.0"));
    Path file = translation(format, URL + "|2.1.1");

    assertThrows(FHIRException.class, () -> resolve(file, format));
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void incompleteReferenceIsRejected(String format) throws Exception {
    Path file = translation(format, URL);
    assertThrows(FHIRException.class, () -> resolve(file, format));
    verify(context, never()).fetchResourceById("CodeSystem", "source");
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void emptyExplicitReferenceIsRejected(String format) throws Exception {
    Path file = translation(format, "");
    assertThrows(FHIRException.class, () -> resolve(file, format));
    verify(context, never()).fetchResourceById("CodeSystem", "source");
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void metadataPreservesTranslationReading(String format) throws Exception {
    Path file = translation(format, URL + "|2.1.1");
    Method method = PublisherIGLoader.class.getDeclaredMethod("loadTranslations", java.io.File.class, String.class);
    method.setAccessible(true);
    List<?> translations = (List<?>) method.invoke(loader, file.toFile(), format);

    assertEquals(1, translations.size());
    TranslationUnit unit = (TranslationUnit) translations.get(0);
    assertEquals("code", unit.getId());
    assertEquals("Example", unit.getSrcText());
    assertEquals("Příklad", unit.getTgtText());
  }

  @Test
  void duplicatePoReferencesAreRejected() throws Exception {
    Path file = translation("po", URL + "|2.1.1");
    Files.writeString(file, "#. fhir:sourceCanonical: " + URL + "|4.0.1\n" + Files.readString(file));
    assertThrows(FHIRException.class, () -> resolve(file, "po"));
  }

  @Test
  void explicitJsonNullDoesNotFallBack() throws Exception {
    Path file = temp.resolve("CodeSystem-source.json");
    Files.writeString(file, "{\"fhir:sourceCanonical\":null,\"languages\":[]}");
    assertThrows(FHIRException.class, () -> resolve(file, "json"));
    verify(context, never()).fetchResourceById("CodeSystem", "source");
  }

  @Test
  void xliffUsesTheNamespaceUriRatherThanThePrefix() throws Exception {
    CodeSystem intended = source("2.1.1");
    when(context.fetchResource(Resource.class, URL + "|2.1.1")).thenReturn(intended);
    Path file = translation("xliff", URL + "|2.1.1");
    Files.writeString(file, Files.readString(file).replace("xmlns:fhir=", "xmlns:meta=").replace("fhir:sourceCanonical=", "meta:sourceCanonical="));
    assertSame(intended, resolve(file, "xliff"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void malformedSourceIsReportedOnTheInputFile(String format) throws Exception {
    Path file = translation(format, URL);

    FetchedFile fetched = loadForQa(file);

    assertEquals(file.toFile().getCanonicalPath(), fetched.getPath());
    assertEquals(1, fetched.getErrors().size());
    assertEquals(IssueSeverity.ERROR, fetched.getErrors().get(0).getLevel());
    assertEquals(file.getFileName().toString(), fetched.getErrors().get(0).getLocation());
    assertEquals(0, fetched.getResources().size());
    verify(context, never()).fetchResourceById("CodeSystem", "source");
  }

  @ParameterizedTest
  @ValueSource(strings = {"po", "json", "xliff"})
  void unavailableSourceIsAFileQaErrorWithoutFallback(String format) throws Exception {
    Path file = translation(format, URL + "|2.1.1");

    FetchedFile fetched = loadForQa(file);

    assertEquals(1, fetched.getErrors().size());
    assertEquals(IssueSeverity.ERROR, fetched.getErrors().get(0).getLevel());
    verify(context, never()).fetchResourceById("CodeSystem", "source");
  }

  @ParameterizedTest
  @ValueSource(strings = {"json", "xliff"})
  void malformedMetadataDocumentIsAFileQaError(String format) throws Exception {
    Path file = temp.resolve("CodeSystem-source." + format);
    Files.writeString(file, format.equals("json") ? "{" : "<xliff");

    assertEquals(IssueSeverity.ERROR, loadForQa(file).getErrors().get(0).getLevel());
  }

  @Test
  void invalidSourceDoesNotStopTheNextTranslationFile() throws Exception {
    Path file = translation("po", URL);
    loadForQa(file);
    Path next = temp.resolve("CodeSystem-next.po");
    Files.writeString(next, "# en -> cs\n");

    Method load = PublisherIGLoader.class.getDeclaredMethod("loadTranslationSupplement", java.io.File.class);
    load.setAccessible(true);
    assertDoesNotThrow(() -> load.invoke(loader, next.toFile()));

    verify(context).fetchResourceById("CodeSystem", "next");
  }

  private FetchedFile loadForQa(Path file) throws Exception {
    loader.pf.rootDir = temp.toString();
    Method load = PublisherIGLoader.class.getDeclaredMethod("loadTranslationSupplement", java.io.File.class);
    load.setAccessible(true);
    assertDoesNotThrow(() -> load.invoke(loader, file.toFile()));
    return loader.pf.fileList.get(loader.pf.fileList.size() - 1);
  }

  private Object resolve(Path file, String format) throws Exception {
    return loader.resolveTranslationSupplementSource(file.toFile(), "CodeSystem", "source", format);
  }

  private Path translation(String format, String reference) throws Exception {
    Path file = temp.resolve("CodeSystem-source." + format);
    switch (format) {
      case "po":
        Files.writeString(file, (reference == null ? "" : "#. fhir:sourceCanonical: " + reference + "\n")
            + "# en -> cs\n#: code\nmsgctxt \"code\"\nmsgid \"Example\"\nmsgstr \"Příklad\"\n");
        break;
      case "json":
        JsonObject json = new JsonObject();
        json.add("id", "source");
        json.add("baseLang", "en");
        if (reference != null) {
          json.add("fhir:sourceCanonical", reference);
        }
        JsonObject language = new JsonObject();
        json.forceArray("languages").add(language);
        language.add("targetLang", "cs");
        JsonObject entry = new JsonObject();
        language.forceArray("entries").add(entry);
        entry.add("id", "code");
        entry.add("source", "Example");
        entry.add("target", "Příklad");
        Files.writeString(file, JsonParser.compose(json, true));
        break;
      case "xliff":
        Files.writeString(file, "<xliff xmlns=\"urn:oasis:names:tc:xliff:document:2.0\" version=\"2.0\""
            + " xmlns:fhir=\"http://hl7.org/fhir\""
            + (reference == null ? "" : " fhir:sourceCanonical=\"" + Utilities.escapeXml(reference) + "\"")
            + "><file source-language=\"en\" target-language=\"cs\"><body>"
            + "<trans-unit id=\"1\" resname=\"code\"><source>Example</source><target>Příklad</target></trans-unit>"
            + "</body></file></xliff>");
        break;
      default:
        throw new IllegalArgumentException(format);
    }
    return file;
  }

  private CodeSystem source(String version) {
    CodeSystem source = new CodeSystem();
    source.setId("source");
    source.setUrl(URL);
    source.setVersion(version);
    return source;
  }
}
