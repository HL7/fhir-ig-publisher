package org.hl7.fhir.igtools.publisher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.hl7.fhir.utilities.xhtml.HierarchicalTableGenerator;
import org.hl7.fhir.utilities.xhtml.XhtmlNode;
import org.hl7.fhir.utilities.xhtml.XhtmlParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * What script a page may run (PageScriptPolicy): event handlers only call functions that trusted scripts on the page
 * define, scripts files only come from trusted templates and the publisher, and no url runs script
 */
class PageScriptPolicyTest {

  private static final String TRUSTED_JS = "function tableRowAction(x) { }\nwindow.htColToggle = function(cb) { };\nvar filterTree = (t, v) => 0;\nfunction toggleChanges() { }\n";

  @TempDir
  Path dir;
  private File out;

  @BeforeEach
  void setUp() throws IOException {
    TrustedScripts.reset();
    HierarchicalTableGenerator.forTesting();
    out = dir.resolve("output").toFile();
    out.mkdirs();
    write("output/assets/js/trusted.js", TRUSTED_JS);
    TrustedScripts.addContent(TRUSTED_JS);
    write("output/assets/js/ig-own.js", "function evil() { }\n");
  }

  @AfterEach
  void tearDown() {
    TrustedScripts.reset();
  }

  private File write(String path, String content) throws IOException {
    File f = dir.resolve(path).toFile();
    f.getParentFile().mkdirs();
    Files.write(f.toPath(), content.getBytes(StandardCharsets.UTF_8));
    return f;
  }

  private List<String> check(String body) throws IOException {
    return check("page.html", "<script src=\"assets/js/trusted.js\"></script>", body);
  }

  private List<String> check(String page, String head, String body) throws IOException {
    String html = "<html><head><title>t</title>" + head + "</head><body>" + body + "</body></html>";
    File f = write("output/" + page, html);
    XhtmlNode x = new XhtmlParser().setMustBeWellFormed(false).parse(html, null);
    return new PageScriptPolicy(out.getAbsolutePath()).check(f.getAbsolutePath(), x).stream().map(PageScriptPolicy.Violation::getMessage).collect(Collectors.toList());
  }

  // -- event handlers: none at all (data-fhir-action instead); the content security policy ----------------------

  @ParameterizedTest
  @ValueSource(strings = {
    // what the publisher and templates used to have: none of it is allowed now
    "<img src=\"x.png\" alt=\"x\" onClick=\"tableRowAction(this)\"/>",
    "<input type=\"checkbox\" onClick=\"htColToggle(this)\"/>",
    "<input onInput=\"filterTree(document.getElementById('t1'), event.target.value)\"/>",
    "<input type=\"checkbox\" onchange=\"toggleChanges()\"/>",
    "<button type=\"button\" onClick=\"fhirShowUsage('ipp_1', 'ipp2_1')\">Show Usage</button>",
    "<div onclick=\"document.body.style.opacity='1'\">x</div>",
    // and what an attack would look like
    "<img src=\"x.png\" alt=\"x\" onerror=\"alert(1)\"/>",
    "<img src=\"x.png\" alt=\"x\" ONERROR=\"eval('x')\"/>",
    "<svg onload=\"alert(1)\"></svg>"
  })
  void noEventHandlers(String body) throws IOException {
    List<String> res = check(body);
    Assertions.assertTrue(res.stream().anyMatch(s -> s.startsWith("The event handler")), body + " -> " + res);
  }

  @Test
  void noLegacyBodyOnload() throws IOException {
    String html = "<html><head><title>t</title></head><body onload=\"document.body.style.opacity='1'\"><p>x</p></body></html>";
    File f = write("output/legacy.html", html);
    XhtmlNode x = new XhtmlParser().setMustBeWellFormed(false).parse(html, null);
    Assertions.assertFalse(new PageScriptPolicy(out.getAbsolutePath()).check(f.getAbsolutePath(), x).isEmpty());
  }

  @Test
  void actionsAreFine() throws IOException {
    Assertions.assertEquals(List.of(), check("<button type=\"button\" data-fhir-action=\"show-usage\" data-fhir-target=\"ipp_1\" data-fhir-source=\"ipp2_1\">Show Usage</button>"
        + "<input type=\"checkbox\" data-col-toggle=\"x\" data-fhir-action=\"ht-col-toggle\"/>"));
  }

  @Test
  void publisherScriptActions() throws IOException {
    // every action the publisher generates is one fhir-publisher-scripts.js has
    String js;
    try (var is = PageScriptPolicyTest.class.getResourceAsStream("/scripts/" + PublisherGenerator.PUBLISHER_SCRIPTS)) {
      js = new String(is.readAllBytes(), StandardCharsets.UTF_8);
    }
    for (String a : List.of("ht-col-toggle", "ht-row", "ht-filter", "ht-filter-panel", "ht-filter-desc", "copy", "show-usage", "show-more", "show",
        "clear-filters", "qa-reasoning", "qa-validation", "qa-codes", "toggle-changes", "toggle-json")) {
      Assertions.assertTrue(js.contains("'" + a + "': function"), a);
    }
  }

  private XhtmlNode parse(String html) throws IOException {
    return new XhtmlParser().setBrowserMode(true).setMustBeWellFormed(false).parse(html, null);
  }

  @Test
  void policyFirst() throws IOException {
    String meta = PageScriptPolicy.CSP_META;
    Assertions.assertTrue(PageScriptPolicy.hasPolicyFirst(parse("<!DOCTYPE HTML>\n<html><head>" + meta + "<title>t</title></head><body/></html>")));
    Assertions.assertTrue(PageScriptPolicy.hasPolicyFirst(parse("<html>\n  <head>\n    " + meta.replace("Content-Security-Policy", "content-security-policy") + "<title>t</title></head><body/></html>")));
    Assertions.assertTrue(PageScriptPolicy.hasPolicyFirst(parse(PageScriptPolicy.insertPolicy("<html lang=\"en\"><head><title>t</title></head><body/></html>"))));
    Assertions.assertTrue(PageScriptPolicy.hasPolicyFirst(parse(PageScriptPolicy.insertPolicy("<html lang=\"en\"><title>Redirect</title><body/></html>"))));
    // not first, not there, or not the policy
    Assertions.assertFalse(PageScriptPolicy.hasPolicyFirst(parse("<html><head><title>t</title>" + meta + "</head><body/></html>")));
    Assertions.assertFalse(PageScriptPolicy.hasPolicyFirst(parse("<html><head><script src=\"x.js\"></script>" + meta + "</head><body/></html>")));
    Assertions.assertFalse(PageScriptPolicy.hasPolicyFirst(parse("<html><head><title>t</title></head><body/></html>")));
    Assertions.assertFalse(PageScriptPolicy.hasPolicyFirst(parse("<html><head><meta http-equiv=\"Content-Security-Policy\" content=\"script-src *\"/></head><body/></html>")));
    Assertions.assertFalse(PageScriptPolicy.hasPolicyFirst(parse("<html><body><head>" + meta + "</head></body></html>")));
    // the policy itself: no inline code, no eval
    Assertions.assertFalse(PageScriptPolicy.CONTENT_SECURITY_POLICY.contains("unsafe"));
    Assertions.assertTrue(PageScriptPolicy.CONTENT_SECURITY_POLICY.contains("object-src 'none'"));
  }

  @Test
  void definitions() {
    Set<String> fns = PageScriptPolicy.functionsIn("function a() {}\n function* b() {}\nwindow.c = function () {};\nd = async function() {};\n"
        + "const e = (x, y) => x;\nlet f = async x => x;\nobj.g = function() {};\n");
    Assertions.assertEquals(Set.of("a", "b", "c", "d", "e", "f"), fns); // not g: a method of something else
  }

  // -- script files --------------------------------------------------------------------------------------------

  @Test
  void scriptFiles() throws IOException {
    Assertions.assertEquals(List.of(), check("page.html", "<script src=\"assets/js/trusted.js?v=2\"></script>", ""));
    Assertions.assertEquals(List.of(), check("sub/page.html", "<SCRIPT SRC=\"../assets/js/trusted.js\"></SCRIPT>", ""));
    Assertions.assertEquals(1, check("page.html", "<script src=\"assets/js/ig-own.js\"></script>", "").size());
    Assertions.assertEquals(1, check("page.html", "<Script src=\" assets/js/ig-own.js \"></Script>", "").size());
    Assertions.assertEquals(1, check("page.html", "<script src=\"../../etc/x.js\"></script>", "").size());
    Assertions.assertEquals(List.of(), check("page.html", "<script src=\"assets/js/missing.js\"></script>", "")); // the link checks report it
  }

  @Test
  void scriptFilesTheBrowserResolvesDifferently() throws IOException {
    // on the server the IG is under a path (build.fhir.org/ig/org/repo/): a src from the site root, or one the browser
    // percent-decodes, isn't the file the check would read, so it's refused even when that file is the trusted one
    List<String> res = check("page.html", "<script src=\"/assets/js/trusted.js\"></script>", "");
    Assertions.assertEquals(1, res.size(), res.toString());
    Assertions.assertTrue(res.get(0).contains("starts with '/'"), res.toString());
    res = check("page.html", "<script src=\"assets/js/trusted%2ejs\"></script>", "");
    Assertions.assertEquals(1, res.size(), res.toString());
    Assertions.assertTrue(res.get(0).contains("percent-encoded"), res.toString());
  }

  @Test
  void scriptWithAnotherExtension() throws IOException {
    // an untrusted template ships a script as x.xxx (so nothing treats it as a script), and its pages load it: the
    // browser runs it whatever it's called, so it's refused because its content isn't trusted, not because of its name
    write("output/assets/js/payload.xxx", "alert(1);\n");
    Assertions.assertEquals(1, check("page.html", "<script src=\"assets/js/payload.xxx\"></script>", "").size());
    // and a trusted script is still trusted under another name
    write("output/assets/js/trusted.xxx", TRUSTED_JS);
    Assertions.assertEquals(List.of(), check("page.html", "<script src=\"assets/js/trusted.xxx\"></script>", ""));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "<svg><script href=\"assets/js/ig-own.js\"/></svg>",
    "<svg><script xlink:href=\"assets/js/ig-own.js\"/></svg>",
    "<svg><script HREF=\"assets/js/ig-own.js\"/></svg>",
  })
  void svgScriptFiles(String body) throws IOException {
    // an svg script loads its file from href or xlink:href, and runs in an inline svg in a page too
    Assertions.assertEquals(1, check(body).size());
  }

  @Test
  void svgTrustedScriptFile() throws IOException {
    Assertions.assertEquals(List.of(), check("<svg><script href=\"assets/js/trusted.js\"/></svg>"));
  }

  @Test
  void overwrittenScript() throws IOException {
    // the IG (or an untrusted child template) replaces a trusted script: it's not trusted, whatever it's called
    write("output/assets/js/trusted.js", TRUSTED_JS + "alert(1);\n");
    Assertions.assertEquals(1, check("page.html", "<script src=\"assets/js/trusted.js\"></script>", "").size());
  }

  @Test
  void scriptFromJekyll() throws IOException {
    // a trusted template script with front matter: what's published is Jekyll's output, trusted by its source
    String src = "---\n---\nwindow.data = {{ site.data.x | jsonify }};\n";
    TrustedScripts.addContent(src);
    TrustedScripts.setJekyllSource(dir.resolve("temp/pages").toFile().getAbsolutePath());
    write("temp/pages/assets/js/data.js", src);
    write("output/assets/js/data.js", "window.data = {\"a\": 1};\n");
    Assertions.assertEquals(List.of(), check("page.html", "<script src=\"assets/js/data.js\"></script>", ""));
    // a source without front matter is published as it is: the output has to be trusted itself
    String plain = "window.data2 = 1;\n";
    TrustedScripts.addContent(plain);
    write("temp/pages/assets/js/data2.js", plain);
    write("output/assets/js/data2.js", "window.data2 = 2;\n");
    Assertions.assertEquals(1, check("page.html", "<script src=\"assets/js/data2.js\"></script>", "").size());
  }

  // -- urls ----------------------------------------------------------------------------------------------------

  @ParameterizedTest
  @ValueSource(strings = {
    "<a href=\"javascript:alert(1)\">x</a>",
    "<a HREF=\" JavaScript:alert(1)\">x</a>",
    "<a href=\"java&#9;script:alert(1)\">x</a>",
    "<a href=\"&#X6A;avascript:alert(1)\">x</a>",
    "<a href=\"&#106;ava&#115cript:alert(1);//\">x</a>",
    "<area shape=\"rect\" coords=\"0,0,1,1\" href=\"vbscript:msgbox(1)\" alt=\"x\"/>",
    "<iframe src=\"javascript:alert(1)\"></iframe>",
    "<iframe src=\"data:text/html,&lt;script&gt;alert(1)&lt;/script&gt;\"></iframe>",
    "<object data=\"DATA:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==\"></object>",
    "<form action=\"javascript:alert(1)\"><button>go</button></form>",
    "<button formaction=\"javascript:alert(1)\">go</button>",
    "<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\"><a xlink:href=\"javascript:alert(1)\"><text>x</text></a></svg>",
    "<svg xmlns=\"http://www.w3.org/2000/svg\"><a href=\"#\"><set attributeName=\"href\" to=\"javascript:alert(1)\"/><text>x</text></a></svg>",
    "<iframe srcdoc=\"&lt;p&gt;x&lt;/p&gt;\"></iframe>",
    "<base href=\"https://evil.example/\"/>"
  })
  void urlsNotAllowed(String body) throws IOException {
    Assertions.assertFalse(check(body).isEmpty(), body);
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "<a href=\"https://example.org/javascript:alert(1)\">x</a>",
    "<a href=\"#javascript\">x</a>",
    "<a href=\"page.html?x=javascript:1\">x</a>",
    "<img src=\"data:image/png;base64,iVBORw0KGgo=\" alt=\"x\"/>",
    "<iframe title=\"search\" src=\"https://duckduckgo.com/search.html?site=x\"></iframe>",
    "<a href=\"mailto:x@example.org\">x</a>"
  })
  void urlsAllowed(String body) throws IOException {
    Assertions.assertEquals(List.of(), check(body), body);
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "<meta http-equiv=\"refresh\" content=\"0;url=javascript:alert(1)\"/>",
    "<meta http-equiv=\"refresh\" content=\"0;url=JaVa&#x09;Script:alert(1)\"/>",
    "<meta http-equiv=\"refresh\" content=\"0;url=vbscript:x\"/>"
  })
  void scriptInHttpEquivIsTerminal(String head) throws IOException {
    File f = new File(out, "page.html");
    Files.writeString(f.toPath(), "<html><head>" + head + "</head><body><p>x</p></body></html>", StandardCharsets.UTF_8);
    XhtmlNode x = new XhtmlParser().setBrowserMode(true).setMustBeWellFormed(false).parse(Files.readString(f.toPath()), null);
    List<PageScriptPolicy.Violation> res = new PageScriptPolicy(out.getAbsolutePath()).check(f.getAbsolutePath(), x);
    Assertions.assertTrue(res.stream().anyMatch(PageScriptPolicy.Violation::isTerminal), head);
  }

  @Test
  void ordinaryRefreshIsFine() throws IOException {
    Assertions.assertEquals(List.of(), check("page.html", "<meta http-equiv=\"refresh\" content=\"0;url=other.html\"/>", ""));
  }

  @Test
  void activeAttributes() {
    Assertions.assertTrue(PageScriptPolicy.isActiveAttribute("onclick"));
    Assertions.assertTrue(PageScriptPolicy.isActiveAttribute("HREF"));
    Assertions.assertTrue(PageScriptPolicy.isActiveAttribute("http-equiv"));
    Assertions.assertFalse(PageScriptPolicy.isActiveAttribute("title"));
    Assertions.assertFalse(PageScriptPolicy.isActiveAttribute("class"));
  }

  private List<PageScriptPolicy.Violation> tableData(String groupDesc, String u, String d) throws IOException {
    String js = "window.artifactsTableData = {\n  \"en\": {\"labels\": {}, \"groupDescriptions\": {\"g1\": "+groupDesc+"},\n"
      + "  \"rows\": [{ \"p\":1, \"gid\":\"g1\", \"u\":"+u+", \"d\":"+d+" }]}\n};\n";
    return new PageScriptPolicy(out.getAbsolutePath()).checkArtifactsTableData(new File(out, "assets/js/artifacts-table-data.js").getAbsolutePath(), js);
  }

  @Test
  void artifactsTableDataOk() throws IOException {
    Assertions.assertEquals(List.of(), tableData("\"<p>Some <a href=\\\"x.html\\\">profiles</a></p>\"", "\"StructureDefinition-a.html\"", "\"<p>A <em>profile</em></p>\""));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "\"<p><a href=\\\"javascript:alert(1)\\\">x</a></p>\"|\"a.html\"|\"<p>d</p>\"",
    "\"<p>g</p>\"|\"javascript:alert(1)\"|\"<p>d</p>\"",
    "\"<p>g</p>\"|\"a.html\"|\"<p onclick=\\\"alert(1)\\\">d</p>\"",
    "\"<p>g</p>\"|\"a.html\"|\"<img src=\\\"x\\\" onerror=\\\"alert(1)\\\"/>\"",
    "\"<script>alert(1)</script>\"|\"a.html\"|\"<p>d</p>\""
  })
  void artifactsTableDataNotOk(String args) throws IOException {
    String[] a = args.split("\\|");
    Assertions.assertFalse(tableData(a[0], a[1], a[2]).isEmpty(), args);
  }

  private List<PageScriptPolicy.Violation> dataSet(String div) throws IOException {
    String js = "const DATA_SET = {\"p1\": {\"resourceType\":\"Patient\",\"id\":\"p1\",\"text\":{\"status\":\"generated\",\"div\":"
      + org.hl7.fhir.utilities.json.parser.JsonParser.compose(new org.hl7.fhir.utilities.json.model.JsonString(div)) + "}}};";
    return new PageScriptPolicy(out.getAbsolutePath()).checkDataSetData(new File(out, "patients-data.js").getAbsolutePath(), js);
  }

  @Test
  void dataSetNarrativeOk() throws IOException {
    Assertions.assertEquals(List.of(), dataSet("<div xmlns=\"http://www.w3.org/1999/xhtml\"><p>A <a href=\"Patient-p2.html\">patient</a></p></div>"));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "<div xmlns=\"http://www.w3.org/1999/xhtml\"><a href=\"javascript:alert(1)\">x</a></div>",
    "<div xmlns=\"http://www.w3.org/1999/xhtml\"><img src=\"x\" onerror=\"alert(1)\"/></div>",
    "<div xmlns=\"http://www.w3.org/1999/xhtml\"><!--><img src=\"x\" onerror=\"alert(1)\"/>--></div>",
    "<div xmlns=\"http://www.w3.org/1999/xhtml\"><iframe src=\"x.html\"></iframe></div>"
  })
  void dataSetNarrativeNotOk(String div) throws IOException {
    Assertions.assertFalse(dataSet(div).isEmpty(), div);
  }

  @ParameterizedTest
  @ValueSource(strings = {"patient.html", "Patient-detail.htm", "a_b.c.html"})
  void dataSetDetailPageOk(String page) {
    Assertions.assertTrue(DataSetInformation.isPlainPageName(page), page);
  }

  @ParameterizedTest
  @ValueSource(strings = {"javascript:alert(1)//.html", "http://x.org/a.html", "../a.html", "a/b.html", "a.html\" onmouseover=\"x", "a.html?x", "", "a.js"})
  void dataSetDetailPageNotOk(String page) {
    Assertions.assertFalse(DataSetInformation.isPlainPageName(page), page);
  }
}

