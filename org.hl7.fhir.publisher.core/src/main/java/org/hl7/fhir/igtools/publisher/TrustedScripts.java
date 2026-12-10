package org.hl7.fhir.igtools.publisher;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The script (.js) files a page in the IG may load, for this run of the publisher: the ones that came from a trusted
 * template, and the ones the publisher itself provides or generates. An IG can't provide its own scripts (on the
 * ci-build that's fatal, see HTMLInspector), so a script is trusted by what it is, not by where it is: a file is
 * trusted if its content is exactly one that was registered here. That way an IG (or an untrusted child template) that
 * overwrites a trusted file with its own content under the same name doesn't get its content trusted.
 * <p>
 * A trusted template's .js file with front matter is run through Jekyll, so what's published isn't what the template
 * has; it's trusted if its Jekyll source (the file in temp/pages) is a trusted file - the template's Liquid is
 * responsible for escaping what it writes into it (see the template author rules).
 * <p>
 * Per run, like HierarchicalTableGenerator.uuid: reset() when a run starts.
 */
public class TrustedScripts {

  private static final Set<String> hashes = ConcurrentHashMap.newKeySet();
  private static volatile String jekyllSource;

  private TrustedScripts() {
  }

  public static void reset() {
    hashes.clear();
    jekyllSource = null;
  }

  /** the folder Jekyll builds the output from (temp/pages) */
  public static void setJekyllSource(String folder) {
    jekyllSource = folder;
  }

  public static void addContent(byte[] content) {
    hashes.add(hash(content));
  }

  public static void addContent(String content) {
    addContent(content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
  }

  /** register a file that's on disk (e.g. one a template package has just written) */
  public static void addFile(File f) throws IOException {
    if (f.isFile()) {
      addContent(Files.readAllBytes(f.toPath()));
    }
  }

  public static boolean isTrustedContent(byte[] content) {
    return hashes.contains(hash(content));
  }

  /**
   * Whether a script file in the output may be loaded: its content is trusted, or it came out of Jekyll (its source
   * has front matter) and its source is trusted
   *
   * @param outputFile the file in the output folder
   * @param relPath its path relative to the output folder (and so to the Jekyll source)
   */
  public static boolean isTrustedOutput(File outputFile, String relPath) throws IOException {
    if (isTrustedContent(Files.readAllBytes(outputFile.toPath()))) {
      return true;
    }
    String src = jekyllSource;
    if (src != null && relPath != null && !relPath.contains("..")) {
      File sf = new File(src, relPath);
      if (sf.isFile()) {
        byte[] b = Files.readAllBytes(sf.toPath());
        return hasFrontMatter(b) && isTrustedContent(b);
      }
    }
    return false;
  }

  private static boolean hasFrontMatter(byte[] b) {
    return b.length >= 3 && b[0] == '-' && b[1] == '-' && b[2] == '-';
  }

  static String hash(byte[] content) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
