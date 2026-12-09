package org.hl7.fhir.igtools.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.hl7.fhir.model.ModelContext;
import org.hl7.fhir.model.core.ImplementationGuide;
import org.hl7.fhir.model.core.Requirements;
import org.hl7.fhir.services.context.IWorkerContext;
import org.hl7.fhir.utilities.FileUtilities;
import org.hl7.fhir.utilities.logging.ILoggingService;
import org.hl7.fhir.utilities.validation.ValidationMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * HL7 IG pages made with the template must have its footer (a div with igtool="footer"). Pages without a
 * meta http-equiv other than the content security policy - the language redirect pages the publisher
 * writes, the template's search form, pages the IG provides as they are - aren't checked for it.
 */
class HTMLInspectorFooterCheckTest {

  private static final String FOOTER_MESSAGE = "igtool=\"footer\"";
  private static final String CSP = "<meta http-equiv=\"Content-Security-Policy\" content=\"script-src 'self'; object-src 'none'; base-uri 'none'\"/>";

  private static final ILoggingService LOG = new ILoggingService() {
    @Override
    public void logMessage(String message) {
    }

    @Override
    public void logDebugMessage(LogCategory category, String message) {
    }
  };

  @TempDir
  Path dir;

  private static HTMLInspector inspector(File root, File req) throws IOException {
    IWorkerContext context = mock(IWorkerContext.class);
    when(context.getLocale()).thenReturn(Locale.ENGLISH);
    when(context.getModelContext()).thenReturn(ModelContext.fullCoreContext());
    // an existing Requirements/fromNarrative, so that reporting a message doesn't need a rendering context
    when(context.fetchResource(eq(Requirements.class), anyString(), any())).thenReturn(new Requirements());
    // an hl7.org canonical: the footer is only checked for HL7 IGs
    HTMLInspector inspector = new HTMLInspector(context, root.getAbsolutePath(), new ArrayList<>(), new ArrayList<>(), LOG,
      "http://hl7.org/fhir/uv/example", "hl7.fhir.uv.example", "0.1.0", new HashMap<>(), new ArrayList<>(), null, false, null, new ArrayList<>(), false,
      new ArrayList<>(), null);
    inspector.setExemptHtmlPatterns(new ArrayList<>());
    inspector.setReqFolder(req.getAbsolutePath());
    inspector.setIg(new ImplementationGuide().setUrl("http://hl7.org/fhir/uv/example/ImplementationGuide/hl7.fhir.uv.example"));
    return inspector;
  }

  private static String templatePage(String footer) {
    return "<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"en\"><head>" + CSP
      + "<meta content=\"text/html;charset=utf-8\" http-equiv=\"Content-Type\"/><title>t</title></head><body><p>text</p>"
      + footer + "</body></html>";
  }

  @Test
  void onlyTemplatePagesWithoutAFooterAreReported() throws IOException {
    File root = new File(dir.toFile(), "output");
    File req = new File(dir.toFile(), "req");
    File en = new File(root, "en");
    en.mkdirs();
    req.mkdirs();
    // a page from the template, with and without the footer
    FileUtilities.stringToFile(templatePage("<div id=\"segment-footer\" igtool=\"footer\" class=\"segment\"><p>footer</p></div>"), new File(en, "with-footer.html"));
    FileUtilities.stringToFile(templatePage(""), new File(en, "no-footer.html"));
    // a language redirect page, as the publisher writes it (after Jekyll has filled in the policy)
    FileUtilities.stringToFile("<html lang=\"en\"><head>" + CSP + "<title>Redirect File</title></head><body data-langs=\"en\">\r\n"
      + "<script type=\"text/javascript\" src=\"assets/js/lang-redirects.js\"></script>\r\n</body></html>\r\n", new File(root, "with-footer.html"));
    // the template's search form
    FileUtilities.stringToFile("<!DOCTYPE html>\n<html xml:lang=\"en\" xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"en\">\n<head>" + CSP
      + "<meta charset=\"UTF-8\"/><title>Search</title></head><body><p>search</p></body></html>", new File(en, "searchform.html"));
    // a page the IG provides as it is, with the policy it must have but not made with the template
    FileUtilities.stringToFile("<html xmlns=\"http://www.w3.org/1999/xhtml\" lang=\"en\"><head>" + CSP
      + "<title>Raw</title></head><body><p>raw</p></body></html>", new File(en, "raw.html"));

    List<ValidationMessage> messages = inspector(root, req).check("status", new HashMap<>());

    List<String> missingFooter = messages.stream()
      .filter(m -> m.getMessage() != null && m.getMessage().contains(FOOTER_MESSAGE))
      .map(m -> new File(m.getLocation()).getName())
      .collect(Collectors.toList());
    assertEquals(List.of("no-footer.html"), missingFooter);
  }
}
