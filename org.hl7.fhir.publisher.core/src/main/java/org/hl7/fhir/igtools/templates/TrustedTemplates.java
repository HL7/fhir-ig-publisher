package org.hl7.fhir.igtools.templates;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The IG templates that are trusted to run code on the ci-build (ant scripts, pre-process transforms), and the GitHub
 * repository each one is built from.
 *
 * The repository matters because the ci-build publishes a #current build of whatever it builds under the package id
 * that the build claims: a template claiming a trusted id must be built from that template's own repository, or anyone
 * could publish a "trusted" template from a repository of their own (see PublisherIGLoader.checkTrustedTemplateSource)
 *
 * If you are proposing to change this list, discuss with the FHIR Product Director first
 */
public class TrustedTemplates {

  // package id -> where it is built from, and the oldest release that is trusted
  private static final Map<String, TrustedTemplate> TEMPLATES = new LinkedHashMap<>();

  private static class TrustedTemplate {
    private final String repository;
    private final String minimumVersion;

    private TrustedTemplate(String repository, String minimumVersion) {
      this.repository = repository;
      this.minimumVersion = minimumVersion;
    }
  }

  /**
   * @param packageId the template
   * @param repository the GitHub repository (org/repo) it is built from. null: the repository hasn't been recorded, so
   *   the template can be used as a trusted template, but the ci-build won't build it until it is
   * @param minimumVersion the oldest release of the template that is trusted: a release before it was made before the
   *   rules for trusted templates that apply now (AUTHOR-RULES.md in fhir2.base.template), and is treated like any
   *   other template that isn't trusted. null: the template has no release, so only #current is trusted. Move it
   *   forward whenever older releases stop meeting the rules
   */
  private static void add(String packageId, String repository, String minimumVersion) {
    TEMPLATES.put(packageId, new TrustedTemplate(repository, minimumVersion));
  }

  static {
    // minimum versions: the latest release of each template on 2026-12-23
    // add("fhir.test.template", null, null); not currently in use
    // add("fhir.base.template", "HL7/ig-template-base", null); // no longer trusted: GG decision, 19-11-2026
    // add("fhir.base.template.a", null, null); // this was a transient template that is no longer supported
    add("fhir2.base.template", "HL7/ig-template-base2", "1.1.1"); // Lloyd
    add("fhir.experimental.template", "HL7/ig-template-experimental", null);
    add("hl7.base.template", "HL7/ig-template-hl7", "2.2.0"); // Lloyd
    add("hl7.fhir.template", "HL7/ig-template-fhir", "2.2.0"); // Lloyd
    add("hl7.au.base.template", "hl7au/hl7.au.base.template", "2.2.0"); // Brett
    add("hl7.au.fhir.template", "hl7au/hl7.au.fhir.template", "2.2.0"); // Brett
    add("hl7.au.sparked.template", "hl7au/hl7.au.sparked.template", "2.2.0"); // Brett
    add("hl7.utg.template", "HL7/ig-template-utg", "2.2.0"); // Marc Duteau
    add("hl7.be.fhir.template", "hl7-be/hl7.be.fhir.template", null); // Jose
    add("hl7.cda.template", "HL7/ig-template-cda", "2.2.0"); // Lloyd
    add("hl7.davinci.template", "HL7/ig-template-davinci", "2.2.0"); // Lloyd
    add("hl7.sdc.template", "HL7/ig-template-sdc", "2.2.0"); // Lloyd
    add("openhie.fhir.template", "openhie/openhie-ig-template", null);
    add("who.fhir.template", "WorldHealthOrganization/smart-ig-template-who", null); // Carl
    add("who.template.root", "WorldHealthOrganization/smart-ig-template-who", null); // Carl
    add("hl7.extensions.template", "HL7/ig-template-extensions", "2.2.0"); // Lloyd
    add("ihe.fhir.template", "IHE/ihe-ig-template", "1.2.0"); // Oliver
    add("cqf.fhir.template", "cqframework/cqf-ig-template", "2.2.0"); // Bryn Rhodes
// no claimants       add("ans.fr.template", "ansforge/IG-template", null);
// no claimants       add("ans.cda.fr.template", null, null);
//    add("hl7.v2plus.template", null, null);
    add("openehr.fhir.template", "FHIR/openehr.fhir.template", "1.2.0");
    add("ch.fhir.ig.template", "hl7ch/ig-template", "0.7.1"); // Oliver Egger
    add("uz.dhp.template", "uzinfocom-org/dhp-ig-template", null); // Vadim Peretokin
  }

  public static boolean isTrusted(String packageId) {
    return packageId != null && TEMPLATES.containsKey(packageId);
  }

  /**
   * @return the GitHub repository (org/repo) the trusted template is built from, or null if it isn't trusted or the
   * repository hasn't been recorded
   */
  public static String getRepository(String packageId) {
    return isTrusted(packageId) ? TEMPLATES.get(packageId).repository : null;
  }

  /**
   * @return the oldest release of the trusted template that is trusted, or null if it isn't trusted, or it is and none
   * of its releases are (only #current)
   */
  public static String getMinimumVersion(String packageId) {
    return isTrusted(packageId) ? TEMPLATES.get(packageId).minimumVersion : null;
  }

  /**
   * Whether a version of the template is trusted: #current of a trusted template, or a release (n.n.n) that is its
   * minimum version or later. Nothing else is: not a branch or dev build, nor a version with a label
   *
   * @param version the version of the package (not "latest", or none: what that turned out to be)
   */
  public static boolean isTrustedVersion(String packageId, String version) {
    if (!isTrusted(packageId) || version == null) {
      return false;
    }
    if ("current".equals(version)) {
      return true;
    }
    int[] v = releaseParts(version);
    int[] min = releaseParts(getMinimumVersion(packageId));
    if (v == null || min == null) {
      return false;
    }
    for (int i = 0; i < 3; i++) {
      if (v[i] != min[i]) {
        return v[i] > min[i];
      }
    }
    return true;
  }

  /** the three numbers of a release version (n.n.n), or null if it isn't one */
  private static int[] releaseParts(String version) {
    if (version == null) {
      return null;
    }
    int[] res = new int[3];
    int part = 0;
    int digits = 0;
    for (char c : version.toCharArray()) {
      if (c == '.') {
        if (digits == 0 || part == 2) {
          return null;
        }
        part++;
        digits = 0;
      } else if (c >= '0' && c <= '9' && digits < 9) {
        res[part] = res[part] * 10 + (c - '0');
        digits++;
      } else {
        return null;
      }
    }
    return part == 2 && digits > 0 ? res : null;
  }

  public static Set<String> getPackageIds() {
    return Collections.unmodifiableSet(TEMPLATES.keySet());
  }

  /**
   * Whether the source (a URL naming a repository: see githubRepository()) is the repository the trusted template is
   * built from. False if the template isn't trusted, its repository hasn't been recorded, or the source names no
   * GitHub repository. GitHub names aren't case sensitive, so neither is this
   */
  public static boolean isBuiltFrom(String packageId, String source) {
    String expected = getRepository(packageId);
    String actual = githubRepository(source);
    return expected != null && actual != null && expected.equalsIgnoreCase(actual);
  }

  /**
   * The GitHub repository (org/repo) a URL names: a github.com URL (https, http or ssh form, with or without .git, and
   * whatever path follows the repository, such as /tree/branch), or a ci-build URL (https://build.fhir.org/ig/org/repo/...)
   *
   * @return null if the url names neither
   */
  public static String githubRepository(String url) {
    if (url == null) {
      return null;
    }
    String s = url.trim();
    String rest;
    if (s.startsWith("git@github.com:")) {
      rest = s.substring("git@github.com:".length());
    } else {
      s = s.replaceFirst("^(?i)(https?|ssh)://(git@)?", "");
      if (s.toLowerCase().startsWith("www.")) {
        s = s.substring(4);
      }
      if (s.toLowerCase().startsWith("github.com/")) {
        rest = s.substring("github.com/".length());
      } else if (s.toLowerCase().startsWith("build.fhir.org/ig/")) {
        rest = s.substring("build.fhir.org/ig/".length());
      } else {
        return null;
      }
    }
    rest = rest.split("[?#]")[0];
    String[] parts = rest.split("/");
    if (parts.length < 2 || parts[0].isEmpty() || parts[1].isEmpty()) {
      return null;
    }
    String repo = parts[1].endsWith(".git") ? parts[1].substring(0, parts[1].length() - 4) : parts[1];
    return repo.isEmpty() ? null : parts[0] + "/" + repo;
  }
}
