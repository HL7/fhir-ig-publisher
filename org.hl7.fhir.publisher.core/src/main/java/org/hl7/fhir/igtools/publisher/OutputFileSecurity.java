package org.hl7.fhir.igtools.publisher;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;
import org.hl7.fhir.utilities.xhtml.NodeType;
import org.hl7.fhir.utilities.xhtml.XhtmlNode;
import org.hl7.fhir.utilities.xml.XMLUtil;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * What the files in an IG's output can do once they're on a web server, whatever their name.
 *
 * <ul>
 * <li>Files a web server runs, or reads as its configuration (.php, .asp, web.config, .htaccess and so on). The
 *   publication process writes some of these itself, but an IG never may: they stop the build, in every mode.</li>
 * <li>Pages: html and svg, checked by HTMLInspector as pages.</li>
 * <li>XML: a browser that opens an XML file runs what's in it in the XHTML, SVG and MathML namespaces, and applies an
 *   xml-stylesheet (which can make a page with script). So those parts are checked like html that isn't a page of its
 *   own, and an xml-stylesheet isn't allowed.</li>
 * <li>Files whose extension the servers send with a type a browser never runs (text/plain, images etc.).</li>
 * <li>Anything else: a server may send it with no type at all, and then the browser looks at the content: if it starts
 *   with '&lt;' it may be read as html (or as XML, for &lt;?xml).</li>
 * </ul>
 */
public class OutputFileSecurity {

  public enum FileKind { PAGE, XML, INERT, UNKNOWN }

  /** file names a web server reads as configuration */
  private static final Set<String> SERVER_CONFIG_NAMES = Set.of("web.config", ".htaccess", ".htpasswd", ".htgroup", ".user.ini", "php.ini", "global.asa", "global.asax");

  /** extensions a web server runs as code, or processes for includes (SSI) */
  private static final Set<String> SERVER_SIDE_EXTENSIONS = Set.of(
    "php", "php3", "php4", "php5", "php7", "php8", "pht", "phtml", "phar", "phps",
    "asp", "aspx", "ascx", "ashx", "asmx", "asax", "axd", "cshtml", "vbhtml", "svc", "soap", "rem",
    "shtml", "shtm", "stm", "jsp", "jspx", "jspf", "cgi", "cfm", "cfml", "cfc");

  private static final Set<String> PAGE_EXTENSIONS = Set.of("html", "htm", "xhtml", "xht", "svg");

  /** extensions served as an XML type, which a browser shows as an XML document */
  private static final Set<String> XML_EXTENSIONS = Set.of("xml", "xsl", "xslt", "xsd", "sch", "wsdl", "rdf", "owl", "rss", "atom", "mml", "kml", "gpx", "xlf", "xliff", "xbl", "xul", "dtd");

  /** extensions the servers send with a type that a browser never runs */
  private static final Set<String> INERT_EXTENSIONS = Set.of(
    "txt", "json", "ndjson", "jsonld", "csv", "tsv", "ttl", "nt", "css", "js", "mjs", "map",
    "png", "jpg", "jpeg", "gif", "webp", "bmp", "ico", "tif", "tiff", "avif",
    "pdf", "zip", "tgz", "gz", "jar", "woff", "woff2", "ttf", "otf", "eot", "mp4", "webm", "mp3", "wav", "sig");

  public static final String XHTML_NS = "http://www.w3.org/1999/xhtml";
  public static final String SVG_NS = "http://www.w3.org/2000/svg";
  public static final String MATHML_NS = "http://www.w3.org/1998/Math/MathML";
  public static final String XLINK_NS = "http://www.w3.org/1999/xlink";

  /**
   * Whether a web server would run the file, or read it as configuration. Every extension counts, not just the last:
   * Apache runs x.php.txt as php when php is set up with AddHandler
   */
  public static boolean isServerSideFile(String name) {
    String n = name.toLowerCase(Locale.ROOT).trim();
    if (SERVER_CONFIG_NAMES.contains(n)) {
      return true;
    }
    String[] parts = n.split("\\.");
    for (int i = 1; i < parts.length; i++) {
      if (SERVER_SIDE_EXTENSIONS.contains(parts[i].trim())) {
        return true;
      }
    }
    return false;
  }

  public static FileKind kind(String name) {
    String n = name.toLowerCase(Locale.ROOT);
    int i = n.lastIndexOf('.');
    String ext = i <= 0 ? "" : n.substring(i+1);
    if (PAGE_EXTENSIONS.contains(ext)) {
      return FileKind.PAGE;
    } else if (XML_EXTENSIONS.contains(ext)) {
      return FileKind.XML;
    } else if (INERT_EXTENSIONS.contains(ext)) {
      return FileKind.INERT;
    } else {
      return FileKind.UNKNOWN;
    }
  }

  /**
   * Compressed svg (.svgz): a server may send it as svg (with Content-Encoding gzip), and then a browser runs the
   * script in it, but it can't be checked as it is. Not allowed in the output (use .svg)
   */
  public static boolean isCompressedSvg(String name) {
    return name.toLowerCase(Locale.ROOT).endsWith(".svgz");
  }

  /**
   * How a browser might read a file that is sent without a type: "xml" if it starts with &lt;?xml, "html" if it
   * otherwise starts with &lt; (after whitespace and a byte order mark), else null (text or binary, which never runs).
   * The file is read in the encoding its byte order mark says (UTF-16 or UTF-32, as a browser reads it), else UTF-8
   */
  public static String sniff(File f) throws IOException {
    InputStream in = new java.io.BufferedInputStream(ManagedFileAccess.inStream(f));
    in.mark(4);
    byte[] bom = new byte[4];
    int bomLength = in.readNBytes(bom, 0, 4);
    in.reset();
    java.nio.charset.Charset cs = bomCharset(bom, bomLength);
    try (Reader r = new BufferedReader(new InputStreamReader(in, cs))) {
      int c;
      do {
        c = r.read();
      } while (c != -1 && (Character.isWhitespace(c) || c == 0xFEFF));
      if (c != '<') {
        return null;
      }
      char[] buf = new char[4];
      int n = r.read(buf);
      return n == 4 && "?xml".equalsIgnoreCase(new String(buf)) ? "xml" : "html";
    }
  }

  /**
   * The encoding a byte order mark says (the decoder leaves the mark itself as U+FEFF, which sniff() skips): UTF-32
   * before UTF-16, because the UTF-32LE mark starts with the UTF-16LE one. UTF-8 if there's no mark
   */
  static java.nio.charset.Charset bomCharset(byte[] b, int n) {
    if (n >= 4 && b[0] == 0 && b[1] == 0 && (b[2] & 0xFF) == 0xFE && (b[3] & 0xFF) == 0xFF) {
      return java.nio.charset.Charset.forName("UTF-32BE");
    }
    if (n >= 4 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE && b[2] == 0 && b[3] == 0) {
      return java.nio.charset.Charset.forName("UTF-32LE");
    }
    if (n >= 2 && (b[0] & 0xFF) == 0xFE && (b[1] & 0xFF) == 0xFF) {
      return StandardCharsets.UTF_16BE;
    }
    if (n >= 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xFE) {
      return StandardCharsets.UTF_16LE;
    }
    return StandardCharsets.UTF_8;
  }

  /**
   * Checks an XML file for what a browser would run if it opened it: xml-stylesheet, and everything in the XHTML, SVG
   * and MathML namespaces (as html that isn't a page of its own, see PageScriptPolicy.checkInsertedHtml), and
   * javascript: in xlink:href anywhere. A file that isn't well formed, or has a DOCTYPE, can't be checked, and is
   * reported (a browser shows what it read up to the error, and expands entities declared in a DOCTYPE)
   */
  public static List<PageScriptPolicy.Violation> checkXml(File f, PageScriptPolicy policy) throws IOException {
    List<PageScriptPolicy.Violation> res = new ArrayList<>();
    XmlActiveContentHandler h = new XmlActiveContentHandler(f.getAbsolutePath(), policy, res);
    try (InputStream in = ManagedFileAccess.inStream(f)) {
      SAXParserFactory spf = XMLUtil.newXXEProtectedSaxParserFactory();
      spf.setNamespaceAware(true);
      SAXParser parser = spf.newSAXParser();
      noEntityLimits(parser);
      parser.parse(in, h);
    } catch (Exception e) {
      res.add(new PageScriptPolicy.Violation(null, "The XML can't be checked for what a browser would run if it opened it: "+e.getMessage()));
    }
    return res;
  }

  /**
   * Turns off the JDK's limits on entity sizes. From Java 24 they default to 100,000 characters, and the JDK counts
   * attribute values that have several references in them (&amp;quot; &amp;lt; ...) against them, added up over the
   * whole document. expansions.xml has thousands of those in its narratives (the copy buttons on the codes of an
   * expansion carry the Coding as JSON and XML in an attribute), so it fails with JAXP00010003 though it declares no
   * entities at all. The limits are there for entities declared in a DOCTYPE, and the parser refuses any DOCTYPE, so
   * nothing is lost
   */
  private static void noEntityLimits(SAXParser parser) {
    for (String limit : new String[] {"jdk.xml.maxGeneralEntitySizeLimit", "jdk.xml.totalEntitySizeLimit", "jdk.xml.entityExpansionLimit"}) {
      try {
        parser.setProperty(limit, "0");
      } catch (SAXException e) {
        // not the JDK's parser: it doesn't have these limits
      }
    }
  }

  private static boolean isActiveNamespace(String ns) {
    return XHTML_NS.equals(ns) || SVG_NS.equals(ns) || MATHML_NS.equals(ns);
  }

  private static class XmlActiveContentHandler extends DefaultHandler {
    private final String filename;
    private final PageScriptPolicy policy;
    private final List<PageScriptPolicy.Violation> res;
    private final Deque<String> path = new ArrayDeque<>();
    // while inside an element in an active namespace: the copy being built, to check when it ends
    private XhtmlNode root;
    private String rootPath;
    private final Deque<XhtmlNode> stack = new ArrayDeque<>();

    XmlActiveContentHandler(String filename, PageScriptPolicy policy, List<PageScriptPolicy.Violation> res) {
      this.filename = filename;
      this.policy = policy;
      this.res = res;
    }

    @Override
    public void processingInstruction(String target, String data) {
      if ("xml-stylesheet".equals(target)) {
        res.add(new PageScriptPolicy.Violation(currentPath(), "An xml-stylesheet processing instruction is not allowed: a browser that opens the file applies the stylesheet, which can make a page that runs script"));
      }
    }

    @Override
    public void startElement(String uri, String localName, String qName, Attributes atts) {
      path.push(localName);
      for (int i = 0; i < atts.getLength(); i++) {
        if (XLINK_NS.equals(atts.getURI(i)) && "href".equals(atts.getLocalName(i)) && isActiveUrl(atts.getValue(i))) {
          res.add(new PageScriptPolicy.Violation(currentPath(), "xlink:href runs script: "+atts.getValue(i)));
        }
      }
      if (root == null && !isActiveNamespace(uri)) {
        return;
      }
      // an element in another namespace inside the active content: keep it (its children may be active again), but
      // under a name that means nothing, so that e.g. a FHIR element called 'script' isn't taken for a script
      XhtmlNode n = new XhtmlNode(NodeType.Element, isActiveNamespace(uri) ? localName : "x-foreign");
      for (int i = 0; i < atts.getLength(); i++) {
        String an = atts.getLocalName(i);
        if (XLINK_NS.equals(atts.getURI(i))) {
          an = "xlink:"+an;
        } else if (atts.getURI(i) != null && !atts.getURI(i).isEmpty()) {
          continue; // attributes in other namespaces mean nothing to a browser
        }
        // as written: not setAttribute, which escapes urls (a browser drops tabs in "java\tscript:", escaped they'd be kept)
        n.getAttributes().put(an, atts.getValue(i));
      }
      if (root == null) {
        root = new XhtmlNode(NodeType.Element, "html");
        rootPath = currentPath();
        XhtmlNode body = root.addTag("body");
        body.getChildNodes().add(n);
      } else {
        stack.peek().getChildNodes().add(n);
      }
      stack.push(n);
    }

    @Override
    public void characters(char[] ch, int start, int length) {
      if (!stack.isEmpty()) {
        XhtmlNode t = new XhtmlNode(NodeType.Text);
        t.setContent(new String(ch, start, length));
        stack.peek().getChildNodes().add(t);
      }
    }

    @Override
    public void endElement(String uri, String localName, String qName) throws SAXException {
      path.pop();
      if (!stack.isEmpty()) {
        stack.pop();
        if (stack.isEmpty()) {
          try {
            res.addAll(policy.checkInsertedHtml(filename, rootPath, root));
          } catch (IOException e) {
            throw new SAXException(e);
          }
          root = null;
        }
      }
    }

    private String currentPath() {
      List<String> l = new ArrayList<>(path);
      java.util.Collections.reverse(l);
      return "/"+String.join("/", l);
    }
  }

  /** whether a url runs script (javascript:, vbscript: etc.), read as a browser reads it */
  static boolean isActiveUrl(String url) {
    String u = HTMLInspector.browserUrl(url).toLowerCase(Locale.ROOT);
    String scheme = HTMLInspector.urlScheme(u);
    return scheme != null && PageScriptPolicy.isActiveScheme(scheme);
  }
}
