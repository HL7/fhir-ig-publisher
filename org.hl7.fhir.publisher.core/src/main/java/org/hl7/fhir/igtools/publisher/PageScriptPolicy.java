package org.hl7.fhir.igtools.publisher;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hl7.fhir.utilities.Utilities;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.xhtml.NodeType;
import org.hl7.fhir.utilities.xhtml.XhtmlNode;
import org.hl7.fhir.utilities.xhtml.XhtmlParser;

/**
 * What script a page in the IG may run, beyond the &lt;script&gt; rules in HTMLInspector.checkScriptElement (where an
 * absolute script src may come from, and inline scripts carrying the publisher's nonce):
 * <ul>
 *   <li>(no inline script runs at all: the publisher's own scripts are in fhir-publisher-scripts.js)</li>
 *   <li>a relative script src has to be a trusted script file (see TrustedScripts): an IG can't provide its own scripts</li>
 *   <li>no event handlers (on* attributes) at all: what a click, a change or typing does is named by a data-fhir-action
 *   attribute, and done by fhir-publisher-scripts.js (or a template's own script). On the ci-build the page's content
 *   security policy refuses event handlers anyway; this is so the build says so, rather than the page silently not working</li>
 *   <li>no javascript: or vbscript: url anywhere a url goes, however it's written, and no data: url as the content of
 *   a frame or an object</li>
 *   <li>no &lt;base&gt; (it would move every relative script to another host) and no srcdoc (a whole page in an
 *   attribute)</li>
 * </ul>
 * Names and urls are read as a browser reads them: names aren't case sensitive, and urls are read as
 * HTMLInspector.browserUrl reads them. This only reads the page: it doesn't change it.
 */
public class PageScriptPolicy {

  /**
   * The content security policy of every page on the ci-build (and in builds for publication): scripts only from the
   * page's own site, Google Analytics, and the few hl7.org scripts that are allowed; no inline scripts, event handlers
   * or javascript: urls (no 'unsafe-inline'), no eval, no plugins, no &lt;base&gt;. The template puts it first in the
   * page's &lt;head&gt; (as a &lt;meta http-equiv&gt;, from site.data.fhir.csp) so the browser enforces it whatever got
   * past the checks here. Not in other builds: 'self' stops scripts on pages opened from disk
   */
  public static final String CONTENT_SECURITY_POLICY = "script-src 'self' https://*.googletagmanager.com"
      + " https://hl7.org/fhir/history-cm.js https://hl7.org/fhir/assets-hist/js/jquery.js https://hl7.org/fhir/plain-lang.js;"
      + " object-src 'none'; base-uri 'none'";

  public static final String CSP_META = "<meta http-equiv=\"Content-Security-Policy\" content=\""+CONTENT_SECURITY_POLICY.replace("'", "&#39;")+"\"/>";

  /**
   * Whether the page's content security policy is the first thing in it: the first element in &lt;head&gt;, which is
   * the first element in &lt;html&gt;, with the policy exactly (a browser applies a policy only to what comes after it,
   * and a policy can't be loosened, so anything after it is covered)
   */
  public static boolean hasPolicyFirst(XhtmlNode doc) {
    XhtmlNode html = firstElement(doc);
    if (html == null || !"html".equalsIgnoreCase(html.getName())) {
      return false;
    }
    XhtmlNode head = firstElement(html);
    if (head == null || !"head".equalsIgnoreCase(head.getName())) {
      return false;
    }
    XhtmlNode meta = firstElement(head);
    return meta != null && "meta".equalsIgnoreCase(meta.getName())
        && "content-security-policy".equalsIgnoreCase(attr(meta, "http-equiv") == null ? "" : attr(meta, "http-equiv").trim())
        && CONTENT_SECURITY_POLICY.equals(attr(meta, "content") == null ? null : attr(meta, "content").trim());
  }

  private static XhtmlNode firstElement(XhtmlNode x) {
    if (x.hasChildren()) {
      for (XhtmlNode c : x.getChildNodes()) {
        if (c.getNodeType() == NodeType.Element) {
          return c;
        }
      }
    }
    return null;
  }

  /**
   * Puts the policy first in a page the publisher wrote itself (qa.html etc.): straight after the &lt;head&gt; start
   * tag, or in a new &lt;head&gt; straight after the &lt;html&gt; start tag. Unchanged if neither is found
   */
  public static String insertPolicy(String page) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("<head(\\s[^>]*)?>", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(page);
    if (m.find()) {
      return page.substring(0, m.end()) + CSP_META + page.substring(m.end());
    }
    m = java.util.regex.Pattern.compile("<html(\\s[^>]*)?>", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(page);
    if (m.find()) {
      return page.substring(0, m.end()) + "<head>" + CSP_META + "</head>" + page.substring(m.end());
    }
    return page;
  }

  public static class Violation {
    private final String path;
    private final String message;
    private final boolean terminal;

    Violation(String path, String message) {
      this(path, message, false);
    }

    Violation(String path, String message, boolean terminal) {
      this.path = path;
      this.message = message;
      this.terminal = terminal;
    }

    /** a violation that has no reason to be there but an attack: the build stops at once */
    public boolean isTerminal() {
      return terminal;
    }

    public String getPath() {
      return path;
    }

    public String getMessage() {
      return message;
    }

    @Override
    public String toString() {
      return path + ": " + message;
    }
  }

  private static final Set<String> URL_ATTRIBUTES = Set.of("href", "src", "action", "formaction", "data", "xlink:href",
      "poster", "cite", "longdesc", "background", "codebase", "manifest", "ping", "lowsrc", "dynsrc");
  private static final Set<String> FRAMES = Set.of("iframe", "frame", "object", "embed");

  private static final Pattern[] DEFINITIONS = {
      Pattern.compile("\\bfunction\\s*\\*?\\s*([A-Za-z_$][\\w$]*)\\s*\\("),
      Pattern.compile("(?:^|[^\\w$.])(?:window\\.)?([A-Za-z_$][\\w$]*)\\s*=\\s*(?:async\\s+)?function\\b"),
      Pattern.compile("(?:^|[^\\w$.])(?:window\\.)?([A-Za-z_$][\\w$]*)\\s*=\\s*(?:async\\s*)?(?:\\([^()]*\\)|[A-Za-z_$][\\w$]*)\\s*=>")
  };

  private final String outputRoot;
  // pages and files are checked on several threads
  private final Map<String, Set<String>> functionsInFiles = new java.util.concurrent.ConcurrentHashMap<>();

  public PageScriptPolicy(String outputRoot) {
    this.outputRoot = canonicalPath(new File(outputRoot));
  }

  /**
   * The output folder, as a canonical path: checkScriptFile compares a script's canonical path with it, and if the
   * folder's path goes through a link (as the temporary folders on macOS do: /var is /private/var), the absolute path
   * isn't the start of any canonical one, and every script would be outside the output
   */
  private static String canonicalPath(File f) {
    try {
      return f.getCanonicalPath();
    } catch (IOException e) {
      return f.getAbsolutePath();
    }
  }

  /**
   * The artifacts table (fhir2.base.template) is built in the browser from data that Jekyll writes into
   * artifacts-table-data.js: window.artifactsTableData = {lang: {groupDescriptions: {id: html}, rows: [{u: url, d: html}]}}.
   * That html goes straight into the page, where nothing else sees it, so it gets the same checks as a page.
   * (The publisher renders it with nothing active in it, but this checks what the browser actually gets)
   */
  public List<Violation> checkArtifactsTableData(String filename, String src) throws IOException {
    List<Violation> res = new ArrayList<>();
    int start = src.indexOf('{');
    int end = src.lastIndexOf('}');
    JsonObject data;
    try {
      data = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(src.substring(start, end+1));
    } catch (Exception e) {
      res.add(new Violation(null, "Unable to check the artifacts table data: "+e.getMessage()));
      return res;
    }
    for (String lang : data.getNames()) {
      JsonObject block = data.getJsonObject(lang);
      if (block == null) {
        continue;
      }
      JsonObject groups = block.getJsonObject("groupDescriptions");
      if (groups != null) {
        for (String id : groups.getNames()) {
          checkDataHtml(filename, lang+"/groupDescriptions/"+id, groups.asString(id), res);
        }
      }
      int i = 0;
      for (JsonObject row : block.getJsonObjects("rows")) {
        String u = row.asString("u");
        String html = (u == null ? "" : "<a href=\""+Utilities.escapeXml(u)+"\">x</a>")+(row.has("d") ? row.asString("d") : "");
        checkDataHtml(filename, lang+"/rows["+i+"]", html, res);
        i++;
      }
    }
    return res;
  }

  /**
   * A dataset's resources (ClientSideIndexBuilder writes them into NAME-data.js: const DATA_SET = {id: resource}).
   * datasets.js puts each resource's narrative straight into the page, where nothing else sees it, so it gets
   * the same checks as a page
   */
  public List<Violation> checkDataSetData(String filename, String src) throws IOException {
    List<Violation> res = new ArrayList<>();
    int start = src.indexOf('{');
    int end = src.lastIndexOf('}');
    JsonObject data;
    try {
      data = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(src.substring(start, end+1));
    } catch (Exception e) {
      res.add(new Violation(null, "Unable to check the dataset: "+e.getMessage()));
      return res;
    }
    for (String id : data.getNames()) {
      JsonObject r = data.getJsonObject(id);
      JsonObject text = r == null ? null : r.getJsonObject("text");
      if (text != null && text.has("div")) {
        checkDataHtml(filename, id+"/text/div", text.asString("div"), res);
      }
    }
    return res;
  }

  private void checkDataHtml(String filename, String path, String html, List<Violation> res) throws IOException {
    if (html == null || html.isEmpty()) {
      return;
    }
    XhtmlNode x;
    try {
      x = new XhtmlParser().setBrowserMode(true).setMustBeWellFormed(false).parse("<html><body><div>"+html+"</div></body></html>", null);
    } catch (Exception e) {
      res.add(new Violation(path, "The html can't be checked: "+e.getMessage()));
      return;
    }
    res.addAll(checkInsertedHtml(filename, path, x));
  }

  /**
   * html that isn't a page of its own, so nothing in it is trusted: it may not load or run any script, have any event
   * handler, or have elements like iframe, object, form or style (used for the html that scripts insert into pages, and
   * for the html in XML files, which a browser runs if the file is opened). x is wrapped in html and body
   */
  public List<Violation> checkInsertedHtml(String filename, String path, XhtmlNode x) throws IOException {
    List<Violation> res = new ArrayList<>();
    for (Violation v : check(filename, x)) {
      res.add(new Violation(path+(v.getPath() == null ? "" : "/"+v.getPath()), v.getMessage(), v.isTerminal()));
    }
    findDataElementsNotAllowed(x, path, res);
    return res;
  }

  /** elements the publisher never generates in this html, and that a script inserting it might run or load */
  private static final Set<String> DATA_ELEMENTS_NOT_ALLOWED = Set.of("script", "iframe", "frame", "frameset", "object", "embed", "applet", "base", "form", "meta", "link", "style", "noscript", "template");

  private void findDataElementsNotAllowed(XhtmlNode x, String path, List<Violation> res) {
    if (x.getNodeType() == NodeType.Element && x.getName() != null && DATA_ELEMENTS_NOT_ALLOWED.contains(x.getName().toLowerCase(Locale.ROOT))) {
      res.add(new Violation(path, "The element '"+x.getName()+"' is not allowed here (html that isn't a page of its own)"));
    }
    if (x.hasChildren()) {
      for (XhtmlNode c : x.getChildNodes()) {
        findDataElementsNotAllowed(c, path, res);
      }
    }
  }

  public List<Violation> check(String pageFile, XhtmlNode page) throws IOException {
    List<Violation> res = new ArrayList<>();
    Set<String> functions = new HashSet<>();
    findScripts(new File(pageFile), page, "", functions, res);
    walk(page, "", functions, res);
    return res;
  }

  // -- scripts -----------------------------------------------------------------------------------------------------

  private void findScripts(File pageFile, XhtmlNode x, String path, Set<String> functions, List<Violation> res) throws IOException {
    if (x.getNodeType() == NodeType.Element || x.getNodeType() == NodeType.Document) {
      String name = lname(x);
      if (name != null) {
        path = path + "/" + name;
      }
      if ("script".equals(name)) {
        for (String src : scriptSources(x)) {
          checkScriptFile(pageFile, src, path, functions, res);
        }
      }
      if (x.hasChildren()) {
        for (XhtmlNode c : x.getChildNodes()) {
          findScripts(pageFile, c, path, functions, res);
        }
      }
    }
  }

  private void checkScriptFile(File pageFile, String src, String path, Set<String> functions, List<Violation> res) throws IOException {
    String u = HTMLInspector.browserUrl(src);
    String lu = u.toLowerCase(Locale.ROOT);
    if (lu.startsWith("//") || lu.startsWith("\\") || lu.startsWith("/\\") || HTMLInspector.urlScheme(lu) != null) {
      return; // not a file in the IG: HTMLInspector.checkScriptElement says which may be loaded
    }
    String rel = u;
    int i = indexOfAny(rel, '?', '#');
    if (i >= 0) {
      rel = rel.substring(0, i);
    }
    rel = rel.replace('\\', '/');
    // a browser resolves the src against the page's own URL, where the IG sits under a path on the server (e.g.
    // build.fhir.org/ig/org/repo/): a src that starts with '/' resolves against the site root, not the IG, and a
    // percent-encoded src ('%2e%2e/', '%2f') is decoded by the browser but not here. Either way the file this check
    // reads isn't the file the browser loads, so the trusted-script guarantee wouldn't hold - and the page's CSP
    // ('self') covers the whole site, so such a src could pull any file on the host (another IG's, or an inert file
    // of this IG's that the browser runs as script). No IG or template has a legitimate reason to write one
    if (rel.startsWith("/")) {
      res.add(new Violation(path, "The script '" + src + "' starts with '/', so on the server it resolves against the site root, not the IG, and can't be checked as a trusted script: make it relative to the page"));
      return;
    }
    if (rel.indexOf('%') >= 0) {
      res.add(new Violation(path, "The script '" + src + "' is percent-encoded: a browser decodes it but the publisher doesn't, so they would load different files. Write the path without percent-encoding"));
      return;
    }
    File f = new File(pageFile.getParentFile(), rel);
    String abs = f.getCanonicalPath();
    if (!abs.startsWith(outputRoot + File.separator)) {
      res.add(new Violation(path, "The script '" + src + "' is not in the IG's output"));
      return;
    }
    if (!f.isFile()) {
      return; // nothing to run (a broken link is reported by the link checks)
    }
    String relPath = abs.substring(outputRoot.length() + 1).replace(File.separatorChar, '/');
    if (!TrustedScripts.isTrustedOutput(f, relPath)) {
      res.add(new Violation(path, "The script '" + src + "' did not come from a trusted template or the IG publisher: an IG can't provide its own scripts"));
      return;
    }
    Set<String> fns = functionsInFiles.get(abs);
    if (fns == null) {
      fns = functionsIn(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
      functionsInFiles.put(abs, fns);
    }
    functions.addAll(fns);
  }

  /** the names a script defines as functions (a generous reading: the script is trusted, this only needs to find names in it) */
  static Set<String> functionsIn(String js) {
    Set<String> res = new HashSet<>();
    for (Pattern p : DEFINITIONS) {
      Matcher m = p.matcher(js);
      while (m.find()) {
        res.add(m.group(1));
      }
    }
    return res;
  }

  // -- the page ----------------------------------------------------------------------------------------------------

  private void walk(XhtmlNode x, String path, Set<String> functions, List<Violation> res) {
    if (x.getNodeType() != NodeType.Element && x.getNodeType() != NodeType.Document) {
      return;
    }
    String name = lname(x);
    if (name != null) {
      path = path + "/" + name;
    }
    if ("base".equals(name)) {
      res.add(new Violation(path, "A <base> element is not allowed: it changes where every relative link and script on the page comes from"));
    }
    if ("meta".equals(name) && attr(x, "http-equiv") != null) {
      // e.g. <meta http-equiv="refresh" content="0; url=javascript:...">: read as a browser would (no spaces or
      // controls, any case), anything that says javascript in a meta http-equiv is an attack
      String all = (attr(x, "http-equiv") + " " + (attr(x, "content") == null ? "" : attr(x, "content"))).toLowerCase(Locale.ROOT).replaceAll("[\\x00-\\x20]", "");
      if (all.contains("javascript") || all.contains("vbscript")) {
        res.add(new Violation(path, "A <meta http-equiv> with script in it (" + subset(attr(x, "content") == null ? "" : attr(x, "content")) + ")", true));
      }
    }
    if (x.hasAttributes()) {
      for (Map.Entry<String, String> e : x.getAttributes().entrySet()) {
        String an = e.getKey().toLowerCase(Locale.ROOT);
        String v = e.getValue() == null ? "" : e.getValue();
        if (an.startsWith("on")) {
          res.add(new Violation(path, "The event handler " + e.getKey() + "=\"" + subset(v) + "\" is not allowed: event handlers aren't, use data-fhir-action (see fhir-publisher-scripts.js)"));
        } else if (an.equals("srcdoc")) {
          res.add(new Violation(path, "The attribute srcdoc is not allowed: it is a page in an attribute"));
        } else if (URL_ATTRIBUTES.contains(an)) {
          String scheme = HTMLInspector.urlScheme(HTMLInspector.browserUrl(v).toLowerCase(Locale.ROOT));
          if (isActiveScheme(scheme)) {
            res.add(new Violation(path, "The url " + e.getKey() + "=\"" + subset(v) + "\" is not allowed: its scheme (" + scheme + ") runs script"));
          } else if ("data".equals(scheme) && FRAMES.contains(name) && (an.equals("src") || an.equals("data"))) {
            res.add(new Violation(path, "The url " + e.getKey() + "=\"" + subset(v) + "\" is not allowed: a data: url as the content of a <" + name + "> can run script"));
          }
        }
      }
      // svg animation can set an href to a value of its own
      if (Utilities.existsInList(name, "animate", "set") && attr(x, "attributeName") != null && attr(x, "attributeName").toLowerCase(Locale.ROOT).endsWith("href")) {
        for (String an : new String[] {"to", "from", "by", "values"}) {
          String v = attr(x, an);
          if (v != null) {
            for (String part : v.split(";")) {
              String scheme = HTMLInspector.urlScheme(HTMLInspector.browserUrl(part).toLowerCase(Locale.ROOT));
              if (isActiveScheme(scheme)) {
                res.add(new Violation(path, "The animation " + an + "=\"" + subset(v) + "\" is not allowed: it sets a link whose scheme (" + scheme + ") runs script"));
              }
            }
          }
        }
      }
    }
    if (x.hasChildren()) {
      for (XhtmlNode c : x.getChildNodes()) {
        walk(c, path, functions, res);
      }
    }
  }

  /** an attribute that holds a url or a script (an event handler) */
  public static boolean isActiveAttribute(String name) {
    String n = name.toLowerCase(Locale.ROOT);
    return n.startsWith("on") || URL_ATTRIBUTES.contains(n) || n.equals("srcdoc") || n.equals("http-equiv") || n.equals("content");
  }

  static boolean isActiveScheme(String scheme) {
    return scheme != null && Utilities.existsInList(scheme, "javascript", "vbscript", "livescript");
  }


  // -- utilities ---------------------------------------------------------------------------------------------------

  private static String lname(XhtmlNode x) {
    return x.getName() == null ? null : x.getName().toLowerCase(Locale.ROOT);
  }

  /**
   * Every file a script element may load: an html script loads src, an svg script (in an svg file, or an inline svg in
   * a page) loads href or xlink:href. All of them are checked, whatever the element's namespace, so a script can't get
   * past the checks by naming its file in an attribute they don't look at
   */
  static List<String> scriptSources(XhtmlNode x) {
    List<String> res = new ArrayList<>();
    for (String n : SCRIPT_SOURCE_ATTRIBUTES) {
      String v = attr(x, n);
      if (!Utilities.noString(v)) {
        res.add(v);
      }
    }
    return res;
  }

  private static final List<String> SCRIPT_SOURCE_ATTRIBUTES = List.of("src", "href", "xlink:href");

  private static String attr(XhtmlNode x, String name) {
    if (!x.hasAttributes()) {
      return null;
    }
    for (Map.Entry<String, String> e : x.getAttributes().entrySet()) {
      if (name.equalsIgnoreCase(e.getKey())) {
        return e.getValue();
      }
    }
    return null;
  }

  private static int indexOfAny(String s, char... cs) {
    int r = -1;
    for (char c : cs) {
      int i = s.indexOf(c);
      if (i >= 0 && (r < 0 || i < r)) {
        r = i;
      }
    }
    return r;
  }

  private static String subset(String v) {
    String s = Utilities.stripEoln(v.strip()).replace("\"", "'");
    return s.length() <= 60 ? s : s.substring(0, 60) + "...";
  }
}
