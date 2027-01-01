package org.hl7.fhir.igtools.publisher;

import lombok.Getter;
import lombok.Setter;
import org.hl7.fhir.convertors.advisors.impl.BaseAdvisor_30_50;
import org.hl7.fhir.convertors.factory.*;
import org.hl7.fhir.exceptions.DefinitionException;
import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.exceptions.FHIRFormatError;
import org.hl7.fhir.igtools.publisher.parsers.*;
import org.hl7.fhir.model.Base;
import org.hl7.fhir.model.IModelContext;
import org.hl7.fhir.model.core.Enumeration;
import org.hl7.fhir.services.client.FHIRToolingClient;
import org.hl7.fhir.model.utilities.formats.OutputStyle;
import org.hl7.fhir.services.conformance.profile.ProfileUtilities;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.services.elementmodel.Element;
import org.hl7.fhir.model.extensions.ExtensionDefinitions;
import org.hl7.fhir.model.extensions.ExtensionUtilities;
import org.hl7.fhir.model.core.*;
import org.hl7.fhir.services.renderers.utils.RenderingContext;
import org.hl7.fhir.services.renderers.utils.ResourceWrapper;
import org.hl7.fhir.model.utilities.DataTypeVisitor;
import org.hl7.fhir.utilities.UserDataNames;
import org.hl7.fhir.utilities.*;
import org.hl7.fhir.utilities.filesystem.CSFile;
import org.hl7.fhir.utilities.i18n.RegionToLocaleMapper;
import org.hl7.fhir.utilities.i18n.RenderingI18nContext;
import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.json.model.JsonPrimitive;
import org.hl7.fhir.utilities.json.model.JsonProperty;
import org.hl7.fhir.utilities.logging.ILoggingService;
import org.hl7.fhir.utilities.npm.FilesystemPackageCacheManager;
import org.hl7.fhir.utilities.npm.NpmPackage;
import org.hl7.fhir.utilities.npm.PackageHacker;
import org.hl7.fhir.utilities.validation.ValidationMessage;

import javax.annotation.Nonnull;
import java.io.*;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Function;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;

/**
 * this class is part of the Publisher Core cluster. See @Publisher for discussion
 */
public class PublisherBase implements ILoggingService {

  @Getter @Setter public PublisherFields pf;
  @Getter final public PublisherSettings settings;

  public PublisherBase() {
    settings = new PublisherSettings();
  }

  public PublisherBase(PublisherSettings settings) {
    super();
    this.settings = settings;
  }

  protected static String getCurentDirectory() {
    String currentDirectory;
    File file = new File(".");
    currentDirectory = file.getAbsolutePath();
    return currentDirectory;
  }

  protected static String nowAsString(Calendar cal) {
    DateFormat df = DateFormat.getDateTimeInstance(DateFormat.FULL, DateFormat.FULL);
    return df.format(cal.getTime());
  }

  protected static String nowAsDate(Calendar cal) {
    DateFormat df = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", new Locale("en", "US"));
    return df.format(cal.getTime());
  }

  /**
   * While one of the IG's own resources is being rendered, problems the renderers find in the content go in the QA
   * for that resource. Contexts copied from these ones report to the same place. Anything that makes its own rendering
   * context (e.g. the comparison with previous versions) doesn't report them.
   *
   * Always followed by stopReportingRenderingProblems() in a finally
   */
  protected void reportRenderingProblems(FetchedFile f, FetchedResource r) {
    setRenderingProblemListener(link -> reportUnresolvedLink(f, r.fhirType()+"/"+r.getId(), link));
  }

  /** a [[[link]]] in a resource or a page that couldn't be resolved */
  protected void reportUnresolvedLink(FetchedFile f, String path, String link) {
    ValidationMessage vm = new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, path,
      pf.rc.formatPhrase(RenderingI18nContext.DATA_REND_MKDWN_LNK, link), ValidationMessage.IssueSeverity.WARNING);
    // the same content is processed several times (narrative, fragments, languages)
    if (!f.getErrors().contains(vm)) {
      f.getErrors().add(vm);
    }
  }

  protected void stopReportingRenderingProblems() {
    setRenderingProblemListener(null);
  }

  private void setRenderingProblemListener(RenderingContext.IRenderingProblemListener listener) {
    pf.rc.setProblemListener(listener);
    for (RenderingContext lrc : pf.rcLangs.langValues()) {
      lrc.setProblemListener(listener);
    }
  }

  protected boolean isAdditionalResource(FetchedResource r) {
    return pf.versionConvertorRegistry.isHandled(r.fhirType(), "6.0.0", pf.context.getFHIRVersion());
  }

  @Nonnull
  protected FilesystemPackageCacheManager getFilesystemPackageCacheManager() throws IOException {
    if (settings.getPackageCacheFolder() != null) {
      return new FilesystemPackageCacheManager.Builder().withCacheFolder(settings.getPackageCacheFolder()).build();
    }
    return settings.getMode() == null || settings.getMode() == PublisherUtils.IGBuildMode.MANUAL || settings.getMode() == PublisherUtils.IGBuildMode.PUBLICATION ?
            new FilesystemPackageCacheManager.Builder().build()
            : new FilesystemPackageCacheManager.Builder().withSystemCacheFolder().build();

  }

  protected void log(String s) {
    pf.logger.logMessage(s);
  }

  protected String getTargetOutput() {
    return settings.getTargetOutput();
  }

  protected String focusDir() {
    return focusDir(settings.getConfigFile());
  }

  /**
   * The IG's folder. -ig names the folder, or the IG's ini file, which needn't be called ig.ini (-ig /x/custom.ini):
   * its folder is the one it's in. This is the folder that file access is limited to, and that is checked for links
   * out, so it has to be the folder, not the file
   */
  static String focusDir(String configFile) {
    String cf = configFile;
    if (cf.endsWith(File.separatorChar+".")) {
      cf = cf.substring(0, cf.length()-2);
    }
    if (Utilities.noString(cf)) {
      return PublisherBase.getCurentDirectory();
    }
    File f = new File(cf);
    if (f.isFile() || (!f.exists() && cf.toLowerCase(java.util.Locale.ROOT).endsWith(".ini"))) {
      return f.getAbsoluteFile().getParent();
    }
    return cf;
  }

  @Override
  public void logMessage(String msg) {
//    String s = lastMsg;
//    lastMsg = msg;
//    if (s == null) {
//      s = "";
//    }
    Runtime runtime = Runtime.getRuntime();
    long usedMemory = usedMemory(runtime.totalMemory(), runtime.freeMemory());
    if (pf != null && usedMemory > pf.maxMemory) {
      pf.maxMemory = usedMemory;
    }

    String s = msg;
    if (pf == null || pf.tt == null) {
      System.out.println(Utilities.padRight(s, ' ', 100));
    } else { // if (tt.longerThan(4)) {
      System.out.println(Utilities.padRight(s, ' ', 100)+" ("+ pf.tt.milestone()+" / "+ pf.tt.clock()+", "+Utilities.describeSize(usedMemory)+")");
    }
    if (pf != null && pf.killFile != null && pf.killFile.exists()) {
      pf.killFile.delete();
      System.out.println("Terminating Process now");
      System.exit(1);
    }
  }

  /**
   * totalMemory and freeMemory are two separate reads, so if another thread makes the heap grow in
   * between, freeMemory can exceed the totalMemory read before it. That isn't a real figure, and
   * Utilities.describeSize throws on a negative one, so it counts as 0.
   */
  static long usedMemory(long totalMemory, long freeMemory) {
    return Math.max(0, totalMemory - freeMemory);
  }

  @Override
  public void logDebugMessage(LogCategory category, String msg) {
    if (pf.logOptions.contains(category.toString().toLowerCase())) {
      logMessage(msg);
    }
  }

  @Override
  public boolean isDebugLogging() {
    return settings.isDebug();
  }

  protected boolean isTemplate() throws IOException {
    File pack = ManagedFileAccess.file(Utilities.path(settings.getConfigFile(), "package", "package.json"));
    if (pack.exists()) {
      JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(pack);
      if (json.has("type") && "fhir.template".equals(json.asString("type"))) {
        pf.isBuildingTemplate = true;
        pf.templateInfo = json;
        pf.npmName = json.asString("name");
        //        System.out.println("targetOutput: "+targetOutput);
        return true;
      }
    }

    return false;
  }

  protected boolean checkDir(String dir) throws Exception {
    return checkDir(dir, false);
  }

  protected boolean checkDir(String dir, boolean emptyOk) throws Exception {
    IFetchFile.FetchState state = pf.fetcher.check(dir);
    if (state == IFetchFile.FetchState.NOT_FOUND) {
      if (emptyOk)
        return false;
      throw new Exception(String.format("Error: folder %s not found", dir));
    } else if (state == IFetchFile.FetchState.FILE)
      throw new Exception(String.format("Error: Output must be a folder (%s)", dir));
    return true;
  }

  protected void checkFile(String fn) throws Exception {
    IFetchFile.FetchState state = pf.fetcher.check(fn);
    if (state == IFetchFile.FetchState.NOT_FOUND)
      throw new Exception(String.format("Error: file %s not found", fn));
    else if (state == IFetchFile.FetchState.DIR)
      throw new Exception(String.format("Error: Output must be a file (%s)", fn));
  }

  protected void forceDir(String dir) throws Exception {
    File f = ManagedFileAccess.file(dir);
    if (!f.exists())
      FileUtilities.createDirectory(dir);
    else if (!f.isDirectory())
      throw new Exception(String.format("Error: Output must be a folder (%s)", dir));
  }

  protected FetchedFile getFileForFile(String path) {
    for (FetchedFile f : pf.fileList) {
      if (f.getPath().equals(path))
        return f;
    }
    return null;
  }

  protected void checkOutcomes(Map<String, List<ValidationMessage>> outcomes) {
    if (outcomes == null)
      return;

    for (String s : outcomes.keySet()) {
      FetchedFile f = getFileForFile(s);
      if (f == null)
        this.pf.errors.addAll(outcomes.get(s));
      else
        f.getErrors().addAll(outcomes.get(s));
    }
  }

  protected String processVersion(String v) {
    return v.equals("$build") ? Constants.VERSION : v;
  }

  protected String pathForVersion() {
    String v = pf.version;
    while (v.indexOf(".") != v.lastIndexOf(".")) {
      v = v.substring(0, v.lastIndexOf("."));
    }
    if (VersionUtilities.isR3Ver(v)) {
      return PackageHacker.fixPackageUrl("http://hl7.org/fhir/STU3");
    }
    if (VersionUtilities.isR4Ver(v)) {
      return PackageHacker.fixPackageUrl("http://hl7.org/fhir/R4");
    }
      if (VersionUtilities.isR4BVer(v)) {
      return PackageHacker.fixPackageUrl("http://hl7.org/fhir/R4B");
    }
    if (VersionUtilities.isR6Ver(v)) {
      return PackageHacker.fixPackageUrl("http://hl7.org/fhir/6.0.0-ballot5");
    }
    return PackageHacker.fixPackageUrl("http://hl7.org/fhir/R5");
  }

  protected String oidIniLocation() throws IOException {
    String f = Utilities.path(FileUtilities.getDirectoryForFile(this.pf.igName), "oids.ini");
    if (ManagedFileAccess.file(f).exists()) {
      if (this.pf.isSushi) {
        String nf = Utilities.path(this.pf.rootDir, "oids.ini");
        FileUtilities.copyFile(f, nf);
        ManagedFileAccess.file(f).delete();
        return nf;
      }
      return f;
    }
    if (this.pf.isSushi) {
      f = Utilities.path(this.pf.rootDir, "oids.ini");
    }
    return f;
  }

  protected boolean hasOid(List<Identifier> identifiers) {
    for (Identifier id : identifiers) {
      if ("urn:ietf:rfc:3986".equals(id.getSystem()) && id.hasValue() && id.getValue().startsWith("urn:oid:")) {
        return true;
      }
    }
    return false;
  }

  protected List<String> allLangs() {
    List<String> all = new ArrayList<String>();
    if (isNewML()) {
      all.add(pf.defaultTranslationLang);
      all.addAll(pf.translationLangs);
    }
    return all;
  }

  protected boolean isNewML() {
    return settings.isNewMultiLangTemplateFormat();
  }

  protected String checkAppendSlash(String s) {
    return s.endsWith("/") ? s : s+"/";
  }

  protected String determineCanonical(String url, String path) throws FHIRException {
    if (url == null)
      return url;
    if (url.contains("/ImplementationGuide/"))
      return url.substring(0, url.indexOf("/ImplementationGuide/"));
    if (path != null) {
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INVALID, path, "The canonical URL for an Implementation Guide must point directly to the implementation guide resource, not to the Implementation Guide as a whole", ValidationMessage.IssueSeverity.WARNING));
    }
    return url;
  }

  protected boolean checkMakeFile(byte[] bs, String path, Set<String> outputTracker) throws IOException {
    // logDebugMessage(LogCategory.GENERATE, "Check Generate "+path);
    String s = path.toLowerCase();
    if (!pf.allOutputs.add(s))
      throw new Error("Error generating build: the file "+path+" is being generated more than once (may differ by case)");
    if (pf.rapido != null) {
      pf.rapido.recordOutput(s);
    }
    outputTracker.add(path);

    File f = ManagedFileAccess.csfile(path);
    File folder = ManagedFileAccess.file(FileUtilities.getDirectoryForFile(f));
    if (!folder.exists()) {
      FileUtilities.createDirectory(folder.getAbsolutePath());
    }
    byte[] existing = null;
    if (f.exists())
      existing = FileUtilities.fileToBytes(path);
    if (!Arrays.equals(bs, existing)) {
      FileUtilities.bytesToFile(bs, path);
      return true;
    }
    return false;
  }

  protected String str(JsonObject obj, String name) throws Exception {
    if (!obj.has(name))
      throw new Exception("Property '"+name+"' not found");
    if (!(obj.get(name) instanceof JsonPrimitive))
      throw new Exception("Property '"+name+"' not a primitive");
    JsonPrimitive p = obj.get(name).asJsonPrimitive();
    return p.asString();
  }

  protected String ostr(JsonObject obj, String name) throws Exception {
    if (obj == null)
      return null;
    if (!obj.has(name))
      return null;
    if (!(obj.get(name).isJsonPrimitive()))
      return null;
    JsonPrimitive p = obj.get(name).asJsonPrimitive();
    return p.asString();
  }

  protected String str(JsonObject obj, String name, String defValue) throws Exception {
    if (obj == null || !obj.has(name))
      return defValue;
    if (!(obj.get(name) instanceof JsonPrimitive))
      throw new Exception("Property "+name+" not a primitive");
    JsonPrimitive p = obj.get(name).asJsonPrimitive();
    return p.asString();
  }

  /**
   * the output folder: in watch mode, the build writes to a staging folder that is synced into it
   */
  protected String finalOutputDir() {
    return pf.watchOutputDir != null ? pf.watchOutputDir : pf.outputDir;
  }

  protected String targetUrl() {
    if (settings.getMode() == null)
      return localOutputUrl();
    switch (settings.getMode()) {
    case AUTOBUILD: return settings.getTargetOutput() == null ? "https://build.fhir.org/ig/[org]/[repo]" : settings.getTargetOutput();
    case MANUAL: return localOutputUrl();
    case WEBSERVER: return "http://unknown";
    case PUBLICATION: return settings.getTargetOutput();
    default: return pf.igpkp.getCanonical();
    }
  }

  private String localOutputUrl() {
    // "file://" + the URI's path gives file:///C:/Users/.../output/ on Windows
    // and file:///home/.../output/ elsewhere, with spaces and other unsafe characters percent-encoded
    String url = "file://" + new File(finalOutputDir()).getAbsoluteFile().toURI().getRawPath();
    return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
  }

  protected Map<String, String> relatedIgMap() {
    if (pf.relatedIGs.isEmpty()) {
      return null;
    }
    Map<String, String> map = new HashMap<>();
    for (RelatedIG ig : pf.relatedIGs) {
      if (ig.getVersion() != null) {
        map.put(ig.getId(), ig.getVersion());
      }
    }
    return map;
  }

  protected RenderingContext.ITypeParser getTypeLoader(FetchedFile f, FetchedResource r) throws Exception {
    String ver = r.getConfig() == null ? null : ostr(r.getConfig(), "version");
    return getTypeLoader(ver);
  }

  protected RenderingContext.ITypeParser getTypeLoader(String ver) throws Exception {
    if (ver == null)
      ver = pf.version; // fall back to global version
    if (VersionUtilities.isR3Ver(ver)) {
      return new TypeParserR3();
    } else if (VersionUtilities.isR4Ver(ver)) {
      return new TypeParserR4(this.pf);
    } else if (VersionUtilities.isR2BVer(ver)) {
      return new TypeParserR14();
    } else if (VersionUtilities.isR2Ver(ver)) {
      return new TypeParserR2();
    } else if (VersionUtilities.isR4BVer(ver)) {
      return new TypeParserR4B();
    } else if (VersionUtilities.isR5Ver(ver)) {
      return new TypeParserR5();
    } else if (VersionUtilities.isR6Plus(ver)) {
      return new TypeParserRN(pf.context);
    } else
      throw new FHIRException("Unsupported version "+ver);
  }

  protected Element convertToElement(FetchedResource r, Resource res) throws Exception {
    String parseVersion = pf.version;
    if (r != null) {
      if (Utilities.existsInList(r.fhirType(), SpecialTypeHandler.specialTypes(pf.context.getFHIRVersion()))) {
        parseVersion = SpecialTypeHandler.VERSION;
      } else if (r.getConfig() != null) {
        parseVersion = str(r.getConfig(), "version", pf.version);
      }
    }
    ByteArrayOutputStream bs = new ByteArrayOutputStream();
    if (VersionUtilities.isR3Ver(parseVersion)) {
      org.hl7.fhir.dstu3.formats.JsonParser jp = new org.hl7.fhir.dstu3.formats.JsonParser();
      jp.compose(bs, VersionConvertorFactory_30_N.convertResource(res));
    } else if (VersionUtilities.isR4Ver(parseVersion)) {
      org.hl7.fhir.r4.formats.JsonParser jp = new org.hl7.fhir.r4.formats.JsonParser();
      jp.compose(bs, pf.versionConvertorRegistry.convertToR4(res));
    } else if (VersionUtilities.isR4BVer(parseVersion)) {
      org.hl7.fhir.r4b.formats.JsonParser jp = new org.hl7.fhir.r4b.formats.JsonParser();
      jp.compose(bs, VersionConvertorFactory_43_N.convertResource(res));
    } else if (VersionUtilities.isR2BVer(parseVersion)) {
      org.hl7.fhir.dstu2016may.formats.JsonParser jp = new org.hl7.fhir.dstu2016may.formats.JsonParser();
      jp.compose(bs, VersionConvertorFactory_14_N.convertResource(res));
    } else if (VersionUtilities.isR2Ver(parseVersion)) {
      org.hl7.fhir.dstu2.formats.JsonParser jp = new org.hl7.fhir.dstu2.formats.JsonParser();
      jp.compose(bs, VersionConvertorFactory_10_N.convertResource(res, new IGR2ConvertorAdvisor5()));
    } else if (VersionUtilities.isR5Ver(parseVersion)) {
      org.hl7.fhir.r5.formats.JsonParser jp = new org.hl7.fhir.r5.formats.JsonParser();
      jp.compose(bs, pf.versionConvertorRegistry.convertToR5(res));
    } else {
      org.hl7.fhir.model.core.formats.JsonParser jp = new org.hl7.fhir.model.core.formats.JsonParser(pf.context.getModelContext());
      jp.compose(bs, res);
    }
    byte[] cnt = bs.toByteArray();
    ByteArrayInputStream bi = new ByteArrayInputStream(cnt);
    Element e = new org.hl7.fhir.services.elementmodel.JsonParser(pf.context).parseSingle(bi, null);
    return e;
  }

  protected Resource convertFromElement(Element res) throws IOException, FHIRException, FHIRFormatError, DefinitionException {
    ByteArrayOutputStream bs = new ByteArrayOutputStream();
    new org.hl7.fhir.services.elementmodel.JsonParser(pf.context).compose(res, bs, OutputStyle.NORMAL, null);
    ByteArrayInputStream bi = new ByteArrayInputStream(bs.toByteArray());
    if (VersionUtilities.isR3Ver(pf.version)) {
      org.hl7.fhir.dstu3.formats.JsonParser jp = new org.hl7.fhir.dstu3.formats.JsonParser();
      return  VersionConvertorFactory_30_N.convertResource(jp.parse(bi));
    } else if (VersionUtilities.isR4Ver(pf.version)) {
      org.hl7.fhir.r4.formats.JsonParser jp = new org.hl7.fhir.r4.formats.JsonParser();
      return  VersionConvertorFactory_40_N.convertResource(jp.parse(bi));
    } else if (VersionUtilities.isR4BVer(pf.version)) {
      org.hl7.fhir.r4b.formats.JsonParser jp = new org.hl7.fhir.r4b.formats.JsonParser();
      return  VersionConvertorFactory_43_N.convertResource(jp.parse(bi));
    } else if (VersionUtilities.isR2BVer(pf.version)) {
      org.hl7.fhir.dstu2016may.formats.JsonParser jp = new org.hl7.fhir.dstu2016may.formats.JsonParser();
      return  VersionConvertorFactory_14_N.convertResource(jp.parse(bi));
    } else if (VersionUtilities.isR2Ver(pf.version)) {
      org.hl7.fhir.dstu2.formats.JsonParser jp = new org.hl7.fhir.dstu2.formats.JsonParser();
      return VersionConvertorFactory_10_N.convertResource(jp.parse(bi));
    } else if (VersionUtilities.isR5Ver(pf.version)) {
      org.hl7.fhir.r5.formats.JsonParser jp = new org.hl7.fhir.r5.formats.JsonParser();
      return VersionConvertorFactory_50_N.convertResource(jp.parse(bi));
    } else { // if (version.equals(Constants.VERSION)) {
      org.hl7.fhir.model.core.formats.JsonParser jp = new org.hl7.fhir.model.core.formats.JsonParser(pf.context.getModelContext());
      return jp.parse(bi);
    }
  }

  public String license() throws Exception {
    if (Utilities.noString(pf.license)) {
      throw new Exception("A license is required in the configuration file, and it must be a SPDX license identifier (see https://spdx.org/licenses/), or \"not-open-source\"");
    }
    return pf.license;
  }

  protected FetchedResource fetchByResource(String type, String id) {
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.fhirType().equals(type) && r.getId().equals(id))
          return r;
      }
    }
    return null;
  }

  /**
   * A conformance resource that the context knows, by its type and id: one of this IG's own (they're found first), or
   * failing that one from another specification. The context finds those by url, and by id only within a type it
   * manages, so a resource of another type, or a profile that's not in the FHIR namespace, is only found if it's this IG's
   *
   * @return the resource, or null if it's not known
   */
  protected Resource fetchResourceByTypeAndId(String type, String id) {
    FetchedResource own = fetchByResource(type, id);
    if (own != null && own.getResource() != null) {
      return own.getResource();
    }
    try {
      return pf.context.fetchResourceWithException(type, id, VersionResolutionRules.defaultRule());
    } catch (FHIRException e) {
      return null; // not a type the context can look up
    }
  }

  protected String tail(String url) {
    return url.substring(url.lastIndexOf("/")+1);
  }

  protected String fileNameTail(String url) {
    return url.substring(url.lastIndexOf(File.separator)+1);
  }

  protected String tailPI(String url) {
    int i = url.contains("\\") ? url.lastIndexOf("\\") : url.lastIndexOf("/");
    return url.substring(i+1);
  }

  protected Set<String> pageTargets() {
    Set<String> set = new HashSet<>();
    if (pf.sourceIg.getDefinition().getPage().hasName()) {
      set.add(pf.sourceIg.getDefinition().getPage().getName());
    }
    listPageTargets(set, pf.sourceIg.getDefinition().getPage().getPageList());
    return set;
  }

  protected void listPageTargets(Set<String> set, List<ImplementationGuide.ImplementationGuideDefinitionPageComponent> list) {
    for (ImplementationGuide.ImplementationGuideDefinitionPageComponent p : list) {
      if (p.hasName()) {
        set.add(p.getName());
      }
      listPageTargets(set, p.getPageList());
    }
  }

  protected List<String> metadataResourceNames() {
    List<String> res = new ArrayList<>();
    // order matters here
    res.add("NamingSystem");
    res.add("CodeSystem");
    res.add("ValueSet");
    res.add("ConceptMap");
    res.add("DataElement");
    res.add("StructureDefinition");
    res.add("OperationDefinition");
    res.add("SearchParameter");
    res.add("CapabilityStatement");
    res.add("Conformance");
    res.add("StructureMap");
    res.add("ActivityDefinition");
    res.add("Citation");
    res.add("ChargeItemDefinition");
    res.add("CompartmentDefinition");
    res.add("ConceptMap");
    res.add("ConditionDefinition");
    res.add("EffectEvidenceSynthesis");
    res.add("EventDefinition");
    res.add("Evidence");
    res.add("EvidenceVariable");
    res.add("ExampleScenario");
    res.add("GraphDefinition");
    res.add("ImplementationGuide");
    res.add("Library");
    res.add("Measure");
    res.add("MessageDefinition");
    res.add("PlanDefinition");
    res.add("Questionnaire");
    res.add("ResearchDefinition");
    res.add("ResearchElementDefinition");
    res.add("RiskEvidenceSynthesis");
    res.add("SearchParameter");
    res.add("Statistic");
    res.add("TerminologyCapabilities");
    res.add("TestPlan");
    res.add("TestScript");
    res.add("ActorDefinition");
    res.add("SubscriptionTopic");
    res.add("Requirements");
    for (String s : pf.customResourceNames) {
      if (!pf.context.getModelContext().getContextInformation().hasResource(s)) {
        res.remove(s);
      }
    }
    return res;
  }

  protected Locale inferDefaultNarrativeLang(final boolean logDecision) {
    if (logDecision) {
      logDebugMessage(LogCategory.INIT, "-force-language="+ settings.getForcedLanguage()
              + " defaultTranslationLang="+ pf.defaultTranslationLang
              + (pf.sourceIg == null ? "" : " sourceIg.language="+ pf.sourceIg.getLanguage()
              + " sourceIg.jurisdiction="+ pf.sourceIg.getJurisdictionFirstRep().getCodingFirstRep().getCode())
      );
    }
    if (settings.getForcedLanguage() != null) {
      if (logDecision) {
        logMessage("Using " + settings.getForcedLanguage() + " as the default narrative language. (-force-language has been set)");
      }
      return settings.getForcedLanguage();
    }
    if (pf.defaultTranslationLang != null) {
      if (logDecision) {
        logMessage("Using " + pf.defaultTranslationLang + " as the default narrative language. (Implementation Guide param i18n-default-lang)");
      }
      return Locale.forLanguageTag(pf.defaultTranslationLang);
    }
    if (pf.sourceIg != null) {
      if (pf.sourceIg.hasLanguage()) {
        if (logDecision) {
          logMessage("Using " + pf.sourceIg.getLanguage() + " as the default narrative language. (ImplementationGuide.language has been set)");
        }
        return Locale.forLanguageTag(pf.sourceIg.getLanguage());
      }
      if (pf.sourceIg.hasJurisdiction()) {
        final String jurisdiction = pf.sourceIg.getJurisdictionFirstRep().getCodingFirstRep().getCode();
        Locale localeFromRegion = RegionToLocaleMapper.getLocaleFromRegion(jurisdiction);
        if (localeFromRegion != null) {
          if (logDecision) {
            logMessage("Using " + localeFromRegion + " as the default narrative language. (inferred from ImplementationGuide.jurisdiction=" + jurisdiction + ")");
          }
          return localeFromRegion;
        }
      }
    }
    if (logDecision) {
      logMessage("Using en-US as the default narrative language. (no language information in Implementation Guide)");
    }
    return new Locale("en", "US");
  }

  protected Locale inferDefaultNarrativeLang() {
    return inferDefaultNarrativeLang(false);
  }

  protected void addFile(FetchedFile file, boolean add) {
    //  	if (fileNames.contains(file.getPath())) {
    //  		dlog("Found multiple definitions for file: " + file.getName()+ ".  Using first definition only.");
    //  	} else {
    pf.fileNames.add(file.getPath());
    if (file.getRelativePath()!=null)
      pf.relativeNames.put(file.getRelativePath(), file);
    if (file.getName().contains("menu")) {
      System.out.println("");
    }
    if (add) {
      pf.fileList.add(file);
    }
    // Rapido works out what it can reuse from the last build after loading, so every file goes through every step
    pf.changeList.add(file);
    //  	}
  }

  /**
   * Whether a file is jekyll's configuration file (_config.yml, or the .yaml / .toml forms). The publisher gives jekyll
   * its own configuration (see PublisherGenerator.runJekyll), because jekyll's configuration can run ruby, so these are
   * never copied to where jekyll runs
   */
  public static boolean isJekyllConfigFile(String name) {
    return name != null && Utilities.existsInList(name.toLowerCase(Locale.ROOT), "_config.yml", "_config.yaml", "_config.toml");
  }

  /**
   * A jekyll configuration file in a page folder (see isJekyllConfigFile) isn't loaded. One from the template (its
   * folders, or what its scripts made in the temp folder) is noted in the QA. One from the IG stops the ci-build (and
   * builds for publication); otherwise the QA says it's not acceptable there
   *
   * @return true if the file is a jekyll configuration file, which the caller mustn't load
   */
  protected boolean isIgnoredJekyllConfig(FetchedFile file) {
    if (file.getPath() == null || !isJekyllConfigFile(new File(file.getPath()).getName())) {
      return false;
    }
    if (isInFolder(file.getPath(), new File(pf.rootDir, "template").getPath()) || isInFolder(file.getPath(), pf.tempDir)) {
      noteTemplateJekyllConfig(file.getPath());
    } else if (activeContentStops()) {
      throw new FHIRException("The IG has a jekyll configuration file ("+file.getPath()+"). That is not allowed on the ci-build: the IG Publisher "
          + "provides jekyll's configuration itself, because jekyll's configuration can run code. Remove it from the IG");
    } else {
      // the location of a Publisher message is a FHIRPath, so the file is named in the message
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, "ImplementationGuide",
          "The IG has a jekyll configuration file ("+relativeToRoot(file.getPath())+"). It is not used (the IG Publisher provides jekyll's configuration itself, because jekyll's "
          + "configuration can run code), and it is not acceptable on the ci-build, which will refuse to build the IG. Remove it from the IG",
          ValidationMessage.IssueSeverity.WARNING).setMessageId("IG_JEKYLL_CONFIG"));
    }
    return true;
  }

  /** a hint in the QA, once, that the template's jekyll configuration file wasn't used */
  protected void noteTemplateJekyllConfig(String path) {
    if (!pf.templateJekyllConfigNoted) {
      pf.templateJekyllConfigNoted = true;
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INFORMATIONAL, "ImplementationGuide",
          "The template provides a jekyll configuration file ("+relativeToRoot(path)+"), which is ignored: the IG Publisher provides jekyll's configuration itself",
          ValidationMessage.IssueSeverity.INFORMATION).setMessageId("TEMPLATE_JEKYLL_CONFIG"));
    }
  }

  /** the path relative to the IG's root folder, for a message (or the path, if it isn't in it) */
  private String relativeToRoot(String path) {
    String root = pf.rootDir.endsWith(File.separator) ? pf.rootDir : pf.rootDir + File.separator;
    return path.startsWith(root) ? path.substring(root.length()) : path;
  }

  private static boolean isInFolder(String path, String folder) {
    try {
      String f = new File(folder).getCanonicalPath();
      String p = new File(path).getCanonicalPath();
      return p.startsWith(f + File.separator);
    } catch (IOException e) {
      return false;
    }
  }

  protected boolean loadPrePage(FetchedFile file, PreProcessInfo ppinfo) {
    if (isIgnoredJekyllConfig(file)) {
      return false;
    }
    FetchedFile existing = pf.altMap.get("pre-page/"+file.getPath());
    if (existing == null || existing.getTime() != file.getTime() || existing.getHash() != file.getHash()) {
      file.setProcessMode(ppinfo.hasXslt() && !file.getPath().endsWith(".md") ? FetchedFile.PROCESS_XSLT : FetchedFile.PROCESS_NONE);
      file.setXslt(ppinfo.getXslt());
      if (ppinfo.hasRelativePath())
        file.setRelativePath(ppinfo.getRelativePath() + File.separator + file.getRelativePath());
      addFile(file, true);
      pf.altMap.put("pre-page/"+file.getPath(), file);
      return true;
    } else {
      return false;
    }
  }

  protected void loadIgPages(ImplementationGuide.ImplementationGuideDefinitionPageComponent page, HashMap<String, ImplementationGuide.ImplementationGuideDefinitionPageComponent> map) throws FHIRException {
    if (page.hasName() && page.hasName())
      map.put(page.getName(), page);
    for (ImplementationGuide.ImplementationGuideDefinitionPageComponent childPage: page.getPageList()) {
      loadIgPages(childPage, map);
    }
  }

  protected ImplementationGuide.ImplementationGuideDefinitionResourceComponent findIGReference(String type, String id) {
    for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent r : pf.publishedIg.getDefinition().getResourceList()) {
      if (r.hasReference() && r.getReference().getReference().equals(type+"/"+id)) {
        return r;
      }
    }
    return null;
  }

  public String getConfigFile() {
    return settings.getConfigFile();
  }

  protected StructureDefinition fetchSnapshotted(String url) throws Exception {

    ProfileUtilities utils = null;
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getResource() instanceof StructureDefinition) {
          StructureDefinition sd = (StructureDefinition) r.getResource();
          if (sd.getUrl().equals(url)) {
            if (!r.isSnapshotted()) {
              if (utils == null) {
                utils = new ProfileUtilities(this.pf.context, null, this.pf.igpkp);
                utils.setXver(this.pf.context.getXVer());
                utils.setForPublication(true);
                for (SpecMapManager map : this.pf.specMaps) {
                  utils.getTargetPageSets().add(map.asTargetPageSet());
                }
                utils.setLocalFileNames(pageTargets());
                if (VersionUtilities.isR4Plus(this.pf.version)) {
                  utils.setNewSlicingProcessing(true);
                }
              }
              generateSnapshot(f, r, sd, false, utils);
            }
            return sd;
          }
        }
      }
    }
    return pf.context.fetchResource(StructureDefinition.class, url);
  }

  protected void generateSnapshot(FetchedFile f, FetchedResource r, StructureDefinition sd, boolean close, ProfileUtilities utils) throws Exception {
    boolean changed = false;

    logDebugMessage(LogCategory.PROGRESS, "Check Snapshot for "+sd.getUrl());
    sd.setFhirVersion(Enumerations.FHIRVersion.fromCode(this.pf.version));
    List<ValidationMessage> messages = new ArrayList<>();
    utils.setMessages(messages);
    utils.setSuppressedMappings(this.pf.suppressedMappings);
    StructureDefinition base = sd.hasBaseDefinition() ? fetchSnapshotted(sd.getBaseDefinition()) : null;
    if (base == null) {
      throw new Exception("Cannot find or generate snapshot for base definition ("+sd.getBaseDefinition()+" from "+sd.getUrl()+")");
    }
    if (sd.isGeneratedSnapshot()) {
      changed = true;
      // we already tried to generate the snapshot, and maybe there were messages? if there are,
      // put them in the right place
      List<ValidationMessage> vmsgs = (List<ValidationMessage>) sd.getUserData(UserDataNames.SNAPSHOT_GENERATED_MESSAGES);
      if (vmsgs != null && !vmsgs.isEmpty()) {
        f.getErrors().addAll(vmsgs);
      }
    } else {
      sd.setSnapshot(null); // make sure its cleared out if it came from elsewhere so that we do actually regenerate it at this point
    }
    if (sd.getKind() != StructureDefinition.StructureDefinitionKind.LOGICAL || sd.getDerivation()== StructureDefinition.TypeDerivationRule.CONSTRAINT) {
      if (!sd.hasSnapshot()) {
        logDebugMessage(LogCategory.PROGRESS, "Generate Snapshot for "+sd.getUrl());
        List<String> errors = new ArrayList<String>();
        if (close) {
          utils.closeDifferential(base, sd);
        } else {
          try {
            utils.sortDifferential(base, sd, "profile " + sd.getUrl(), errors, true);
          } catch (Exception e) {
            messages.add(new ValidationMessage(ValidationMessage.Source.ProfileValidator, ValidationMessage.IssueType.EXCEPTION, "StructureDefinition.where(url = '"+sd.getUrl()+"')", "Exception generating snapshot: "+e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
          }
        }
        for (String s : errors) {
          messages.add(new ValidationMessage(ValidationMessage.Source.ProfileValidator, ValidationMessage.IssueType.INVALID, "StructureDefinition.where(url = '"+sd.getUrl()+"')", s, ValidationMessage.IssueSeverity.ERROR));
        }
        utils.setIds(sd, true);

        String p = sd.getDifferential().hasElement() ? sd.getDifferential().getElementList().get(0).getPath() : null;
        if (p == null || p.contains(".")) {
          changed = true;
          sd.getDifferential().getElementList().add(0, new ElementDefinition().setPath(p == null ? sd.getType() : p.substring(0, p.indexOf("."))));
        }
        for (SpecMapManager map : this.pf.specMaps) {
          utils.getTargetPageSets().add(map.asTargetPageSet());
        }
        utils.setDefWebRoot(this.pf.igpkp.getCanonical());
        try {
          if (base.getUserString(UserDataNames.render_webroot) != null) {
            utils.generateSnapshot(base, sd, sd.getUrl(), base.getUserString(UserDataNames.render_webroot), sd.getName());
          } else {
            utils.generateSnapshot(base, sd, sd.getUrl(), null, sd.getName());
          }
        } catch (Exception e) {
          if (this.settings.isDebug()) {
            e.printStackTrace();
          }
          throw new FHIRException("Unable to generate snapshot for "+sd.getUrl()+" in "+f.getName()+" because "+e.getMessage(), e);
        }
        changed = true;
      }
    } else { //sd.getKind() == StructureDefinitionKind.LOGICAL
      logDebugMessage(LogCategory.PROGRESS, "Generate Snapshot for Logical Model or specialization"+sd.getUrl());
      if (!sd.hasSnapshot()) {
        utils.setDefWebRoot(this.pf.igpkp.getCanonical());
        utils.generateSnapshot(base, sd, sd.getUrl(), Utilities.extractBaseUrl(base.getWebPath()), sd.getName());
        changed = true;
      }
    }

    if (changed || (!r.getElement().hasChild("snapshot") && sd.hasSnapshot())) {
      r.setElement(convertToElement(r, sd));
    }
    r.getElement().setUserData(UserDataNames.SNAPSHOT_ERRORS, messages);
    r.getElement().setUserData(UserDataNames.SNAPSHOT_DETAILS, sd.getSnapshot());
    f.getErrors().addAll(messages);
    r.setSnapshotted(true);
    logDebugMessage(LogCategory.CONTEXT, "Context.See "+sd.getUrl());
    this.pf.context.cacheResourceFromPackage(sd, this.pf.packageInfo);
  }


  protected boolean checkCanonicalsForVersions(FetchedFile f, CanonicalResource bc, boolean snapshotMode) {
    boolean changed = false;
    DataTypeVisitor dv = new DataTypeVisitor();
    dv.visit(bc, new PublisherBase.CanonicalVisitorLatest<CanonicalType>(f, snapshotMode));
    if (bc instanceof ValueSet) {
      changed = checkValueSetVersionsLatest(f, (ValueSet) bc);
    }
    changed = dv.isAnyTrue() || changed;

    if (this.pf.pinningPolicy == PublisherUtils.PinningPolicy.NO_ACTION) {
      return changed;
//    } else if ("ImplementationGuide".equals(bc.fhirType())) {
//      return false;
    } else {
      dv.visit(bc, new PublisherBase.CanonicalVisitor<CanonicalType>(f, snapshotMode));
      if (bc instanceof ValueSet) {
        changed = checkValueSetVersions(f, (ValueSet) bc);
      }
      return dv.isAnyTrue() || changed;
    }
  }

  private boolean checkValueSetVersions(FetchedFile f, ValueSet vs) {
    boolean changed = false;
    int i = 0;
    for (ValueSet.ConceptSetComponent inc : vs.getCompose().getIncludeList()) {
      changed = checkValueSetVersions(f, inc, "ValueSet.compose.include["+i+"]") || changed;
      i++;
    }
    for (ValueSet.ConceptSetComponent inc : vs.getCompose().getExcludeList()) {
      changed = checkValueSetVersions(f, inc, "ValueSet.compose.exclude["+i+"]") || changed;
    }
    return changed;
  }

  private boolean checkValueSetVersions(FetchedFile f, ValueSet.ConceptSetComponent inc, String path) {
    String url = inc.getSystem();
    String version = inc.getVersion();
    if (version != null) {
      return false;
    }
    CanonicalResource tgt = (CanonicalResource) PublisherBase.this.pf.context.fetchResourceRaw(Resource.class, url);
    if (tgt instanceof CodeSystem) {
      CodeSystem cs = (CodeSystem) tgt;
      if (cs.getContent() == Enumerations.CodeSystemContentMode.NOTPRESENT && cs.hasSourcePackage() && cs.getSourcePackage().isTHO()) {
        // we ignore these definitions - their version is completely wrong for a start
        return false;
      }
    }
    if (tgt == null) {
      return false;
    }
    if (!tgt.hasVersion()) {
      return false;
    }
    if (PublisherBase.this.pf.pinningPolicy == PublisherUtils.PinningPolicy.FIX) {
      PublisherBase.this.pf.pinCount++;
      f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.PROCESSING, path, "Pinned the version of "+url+" to "+tgt.getVersion(),
              ValidationMessage.IssueSeverity.INFORMATION).setMessageId(PublisherMessageIds.PIN_VERSION));
      if (PublisherBase.this.pf.pinDest != null) {
        pinInManifest(tgt.fhirType(), url, tgt.getVersion());
        return false;
      } else {
        inc.setVersion(tgt.getVersion());
        return true;
      }
    } else {
      Map<String, String> lst = PublisherBase.this.pf.validationFetcher.fetchCanonicalResourceVersionMap(null, url);
      if (lst.size() < 2) {
        return false;
      } else {
        PublisherBase.this.pf.pinCount++;
        f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.PROCESSING, path, "Pinned the version of "+url+" to "+tgt.getVersion()+" from choices of "+stringify(",", lst),
                ValidationMessage.IssueSeverity.INFORMATION).setMessageId(PublisherMessageIds.PIN_VERSION));
        if (PublisherBase.this.pf.pinDest != null) {
          pinInManifest(tgt.fhirType(), url, tgt.getVersion());
          return false;
        } else {
          inc.setVersion(tgt.getVersion());
          return true;
        }
      }
    }
  }

  private boolean checkValueSetVersionsLatest(FetchedFile f, ValueSet vs) {
    boolean changed = false;
    int i = 0;
    for (ValueSet.ConceptSetComponent inc : vs.getCompose().getIncludeList()) {
      changed = checkValueSetVersionsLatest(f, inc, "ValueSet.compose.include["+i+"]") || changed;
      i++;
    }
    i = 0;
    for (ValueSet.ConceptSetComponent inc : vs.getCompose().getExcludeList()) {
      changed = checkValueSetVersionsLatest(f, inc, "ValueSet.compose.exclude["+i+"]") || changed;
      i++;
    }
    return changed;
  }

  private boolean checkValueSetVersionsLatest(FetchedFile f, ValueSet.ConceptSetComponent inc, String path) {
    String url = inc.getSystem();
    String version = inc.getVersion();
    if (version == null) {
      return false;
    }
    if (version.equals("*")) {
      inc.setVersion(null);
      inc.addExtension(ExtensionDefinitions.CANONICAL_RESOLUTION_METHOD, new CodeType("latest"));
      return true;
    }
    return false;
  }

  protected void generateSnapshots() throws Exception {
    pf.context.setAllowLoadingDuplicates(true);

    ProfileUtilities utils = new ProfileUtilities(pf.context, null, pf.igpkp);
    utils.setXver(pf.context.getXVer());
    utils.setForPublication(true);
    for (SpecMapManager map : this.pf.specMaps) {
      utils.getTargetPageSets().add(map.asTargetPageSet());
    }
    utils.setLocalFileNames(pageTargets());
    if (VersionUtilities.isR4Plus(pf.version)) {
      utils.setNewSlicingProcessing(true);
    }

    boolean first = true;
    for (FetchedFile f : pf.fileList) {
      if (!f.isLoaded()) {
        f.start("generateSnapshots");
        try {
          for (FetchedResource r : f.getResources()) {
            if (r.getResource() instanceof StructureDefinition) {
              if (first) {
                logDebugMessage(LogCategory.PROGRESS, "Generate Snapshots");
                first = false;
              }
              if (r.getResEntry() != null) {
                ExtensionUtilities.setStringExtension(r.getResEntry(), ExtensionDefinitions.EXT_IGP_RESOURCE_INFO, r.fhirType()+":"+IGKnowledgeProvider.getSDType(r));
              }

              StructureDefinition sd = (StructureDefinition) r.getResource();
              if (!r.isSnapshotted()) {
                try {
                  generateSnapshot(f, r, sd, false, utils);
                } catch (Exception e) {
                  throw new Exception("Error generating snapshot for "+f.getTitle()+(f.getResources().size() > 0 ? "("+r.getId()+")" : "")+": "+e.getMessage(), e);
                }
              }
              checkCanonicalsForVersions(f, sd, false);
              if ("Extension".equals(sd.getType()) && sd.getSnapshot().getElementFirstRep().getIsModifier()) {
                this.pf.modifierExtensions.add(sd);
              }
            }
          }
        } finally {
          f.finish("generateSnapshots");
        }
      }
    }
  }

  protected boolean isExampleResource(CanonicalResource mr) {
    for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent ir : pf.publishedIg.getDefinition().getResourceList()) {
      if (isSameResource(ir, mr)) {
        return ir.getIsExample() || ir.hasProfile();
      }
    }
    return false;
  }

  protected boolean isSameResource(ImplementationGuide.ImplementationGuideDefinitionResourceComponent ir, CanonicalResource mr) {
    return ir.getReference().getReference().equals(mr.fhirType()+"/"+mr.getId());
  }

  /**
   * Whether active content that isn't allowed stops the build, and pages carry the content security policy: the
   * ci-build, and builds for publication (unless -publish-allow-active-content). Not other builds: the policy stops
   * scripts on pages opened from disk
   */
  protected boolean activeContentStops() {
    boolean ci = settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD || settings.getMode() == PublisherUtils.IGBuildMode.WEBSERVER;
    boolean publishing = (settings.isPublishing() || settings.isPublicationProcess()) && !settings.isPublishAllowActiveContent();
    return ci || publishing;
  }

  protected String preProcessMarkdown(String description) throws Exception {
    if (pf.bdr == null) {
      return "description";
    }
    return pf.bdr.preProcessMarkdown("json", description);
  }

  public String workingVersion() {
    return pf.businessVersion == null ? pf.publishedIg.getVersion() : pf.businessVersion;
  }

  protected void printMemUsage() {
    int mb = 1024*1024;
    Runtime runtime = Runtime.getRuntime();
    String s = "## Memory (MB): " +
               "Use = " + (runtime.totalMemory() - runtime.freeMemory()) / mb+
               ", Free = " + runtime.freeMemory() / mb+
               ", Total = " + runtime.totalMemory() / mb+
               ", Max = " + runtime.maxMemory() / mb;
    log(s);
  }

  protected boolean isValidFile(String p) {
    if (p.contains("tbl_bck")) {
      return true; // these are not always tracked
    }
    if (pf.otherFilesStartup.contains(p)) {
      return true;
    }
    if (pf.otherFilesRun.contains(p)) {
      return true;
    }
    for (FetchedFile f : pf.fileList) {
      if (f.getOutputNames().contains(p)) {
        return true;
      }
    }
    for (FetchedFile f : pf.altMap.values()) {
      if (f.getOutputNames().contains(p)) {
        return true;
      }
    }
    return false;
  }

  protected boolean forHL7orFHIR() {
    return pf.igpkp.getCanonical().contains("hl7.org/") || pf.igpkp.getCanonical().contains("fhir.org/") ;
  }

  protected boolean suppressId(FetchedFile f, FetchedResource r) {
    if (this.pf.suppressedIds.size() == 0) {
      return false;
    } else if (this.pf.suppressedIds.contains(r.getId()) || this.pf.suppressedIds.contains(r.fhirType()+"/"+r.getId())) {
      return true;
    } else if (this.pf.suppressedIds.get(0).equals("$examples") && r.isExample()) {
      return true;
    } else {
      return false;
    }
  }

  protected int getErrorCount() {
    int result = countErrs(pf.errors);
    for (FetchedFile f : pf.fileList) {
      result = result + countErrs(f.getErrors());
    }
    return result;
  }

  protected int countErrs(List<ValidationMessage> list) {
    int i = 0;
    for (ValidationMessage vm : list) {
      if (vm.getLevel() == ValidationMessage.IssueSeverity.ERROR || vm.getLevel() == ValidationMessage.IssueSeverity.FATAL)
        i++;
    }
    return i;
  }






  protected void setIgPack(String s) {
    if (!Utilities.noString(s))
      pf.igPack = s;
  }


  public PublisherUtils.IGBuildMode getMode() {
    return settings.getMode();
  }

  public void setFetcher(SimpleFetcher theFetcher) {
    pf.fetcher = theFetcher;
  }

  public void setContext(SimpleWorkerContext theContext) {
    pf.context = theContext;
  }

  public void setSpecPath(String theSpecPath) {
    pf.specPath = theSpecPath;
  }

  public void setTempDir(String theTempDir) {
    pf.tempDir = theTempDir;
  }

  public void setOutputDir(String theDir) {
    pf.outputDir = theDir;
  }

  public void setIgName(String theIgName) {
    pf.igName = theIgName;
  }

  public void setConfigFileRootPath(String theConfigFileRootPath) {
    settings.setConfigFile(theConfigFileRootPath);
  }

  public FHIRToolingClient getWebTxServer() {
    return pf.webTxServer;
  }

  public void setWebTxServer(FHIRToolingClient webTxServer) {
    this.pf.webTxServer = webTxServer;
  }

  public IGKnowledgeProvider getIgpkp() {
    return pf.igpkp;
  }

  public List<FetchedFile> getFileList() {
    return pf.fileList;
  }

  public ImplementationGuide getSourceIg() {
    return pf.sourceIg;
  }

  public ImplementationGuide getPublishedIg() {
    return pf.publishedIg;
  }

  protected FetchedResource getResourceForRef(FetchedFile f, String ref) {
    for (FetchedResource r : f.getResources()) {
      if ((r.fhirType()+"/"+r.getId()).equals(ref))
        return r;
    }
    for (FetchedFile f1 : this.pf.fileList) {
      for (FetchedResource r : f1.getResources()) {
        if ((r.fhirType()+"/"+r.getId()).equals(ref))
          return r;
        if (r.getResource() != null && r.getResource() instanceof CanonicalResource && ((CanonicalResource) r.getResource()).getUrl().equals(ref))
          return r;
      }
    }

    return null;
  }

  protected boolean processProvenance(String path, Element resource, Resource r) {
    boolean containsHistory = false;
    Provenance pv = null;
    try {
      pv = (Provenance) (r == null ? convertFromElement(resource) : r);
      pf.rendererFactory.factory(pv, pf.rc.setParser(getTypeLoader(null))).renderResource(ResourceWrapper.forResource(pf.rc, pv));
    } catch (Exception e) {
      // nothing, if there's a problem, we'll take it up elsewhere
    }
    if (pv != null) {
      for (Reference entity : pv.getTargetList()) {
        if (entity.hasReference()) {
          String[] ref = entity.getReference().split("\\/");
          int i = chooseType(ref);
          if (i >= 0) {
            FetchedResource res = fetchByResource(ref[i], ref[i+1]);
            if (res != null) {
              res.getAudits().add(processProvenance(path, pv));
              containsHistory = true;
            }
          }
        }
      }
    }
    return containsHistory;
  }

  protected ProvenanceDetails processProvenance(String path, Provenance pv) {
    ProvenanceDetails res = new ProvenanceDetails();
    res.setPath(path);
    res.setAction(pv.getActivity().getCodingFirstRep());
    res.setDate(pv.hasOccurredPeriod() ? pv.getOccurredPeriod().getEndElement() : pv.hasOccurredDateTimeType() ? pv.getOccurredDateTimeType() : pv.getRecordedElement());
    if (pv.getAuthorizationFirstRep().hasText()) {
      res.setComment(pv.getAuthorizationFirstRep().getText());
    } else if (pv.getActivity().hasText()) {
      res.setComment(pv.getActivity().getText());
    }
    for (Provenance.ProvenanceAgentComponent agent : pv.getAgentList()) {
      for (Coding c : agent.getType().getCodingList()) {
        res.getActors().put(c, agent.getWho());
      }
    }
    return res;
  }

  private int chooseType(String[] ref) {
    int res = -1;
    for (int i = 0; i < ref.length-1; i++) { // note -1 - don't bother checking the last value, which might also be a resource name (e.g StructureDefinition/XXX)
      if (pf.context.getResourceNames().contains(ref[i])) {
        res = i;
      }
    }
    return res;
  }

  protected List<PublisherUtils.ContainedResourceDetails> getContained(Element e) {
    // this list is for the index. Only some kind of resources are pulled out and presented indepedently
    List<PublisherUtils.ContainedResourceDetails> list = new ArrayList<>();
    for (Element c : e.getChildren("contained")) {
      if (pf.rendererFactory.hasSpecificRenderer(c.fhirType())) {
        // the intent of listing a resource type is that it has multiple renderings, so gets a page of it's own
        // other wise it's rendered inline
        String t = c.getChildValue("title");
        if (Utilities.noString(t)) {
          t = c.getChildValue("name");
        }
        String d = c.getChildValue("description");
        if (Utilities.noString(d)) {
          d = c.getChildValue("definition");
        }
        CanonicalResource canonical = null;
        if (pf.context.typeServices().isCanonicalResource(c.fhirType())) {
          try {
            canonical = (CanonicalResource)convertFromElement(c);
          } catch (Exception ex) {
            System.out.println("Error converting contained resource " + t + " - " + ex.getMessage());
          }
        }
        list.add(new PublisherUtils.ContainedResourceDetails(c.fhirType(), c.getIdBase(), t, d, canonical));
      }
    }
    return list;
  }

  protected StringType findReleaseLabel() {
    for (ImplementationGuide.ImplementationGuideDefinitionParameterComponent p : pf.publishedIg.getDefinition().getParameterList()) {
      if ("releaselabel".equals(p.getCode().getCode())) {
        return p.getValueElement();
      }
    }
    return null;
  }

  protected String findReleaseLabelString() {
    StringType s = findReleaseLabel();
    return s == null ? "n/a" : s.asStringValue();
  }

  protected FetchedFile getFileForUri(String uri) {
    for (FetchedFile f : pf.fileList) {
      if (getResourceForUri(f, uri) != null)
        return f;
    }
    return null;
  }

  protected FetchedResource getResourceForUri(FetchedFile f, String uri) {
    for (FetchedResource r : f.getResources()) {
      if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
        CanonicalResource bc = (CanonicalResource) r.getResource();
        if (bc.getUrl() != null && (bc.getUrl().equals(uri) || bc.getVersionedUrl().equals(uri)))
          return r;
      }
    }
    return null;
  }

  protected FetchedResource getResourceForUri(String uri) {
    for (FetchedFile f : pf.fileList) {
      FetchedResource r = getResourceForUri(f, uri);
      if (r != null)
        return r;
    }
    return null;
  }

  protected FetchedFile findFileForResource(FetchedResource r) {
    for (FetchedFile f : pf.fileList) {
      if (f.getResources().contains(r)) {
        return f;
      }
    }
    return null;
  }

  protected String getToolingVersion() {
    InputStream vis = Publisher.class.getResourceAsStream("/version.info");
    if (vis != null) {
      IniFile vi = new IniFile(vis);
      if (vi.getStringProperty("FHIR", "buildId") != null) {
        return vi.getStringProperty("FHIR", "version")+"-"+vi.getStringProperty("FHIR", "buildId");
      } else {
        return vi.getStringProperty("FHIR", "version")+"-"+vi.getStringProperty("FHIR", "revision");
      }
    }
    return "?? (not a build IGPublisher?)";
  }

  protected byte[] convVersion(Resource res, String v) throws FHIRException, IOException {
    if (res.hasWebPath() && (res instanceof DomainResource)) {
      ExtensionUtilities.setUrlExtension((DomainResource) res, ExtensionDefinitions.EXT_WEB_SOURCE_NEW, res.getWebPath());
    }
    return serializeForVersion(pf.context.getModelContext(), res, v, pf.version, pf.packageId());
  }

  /**
   * Convert an R5 resource and serialize it as the wire bytes for the target FHIR version {@code v}.
   * <p>
   * Extracted from {@link #convVersion(Resource, String)} so the per-version dispatch - in particular
   * the R4 ({@code VersionConvertorFactory_40_50}) vs R4B ({@code VersionConvertorFactory_43_50}) split -
   * can be unit-tested without constructing a {@link PublisherBase}. {@code basePackageId} carries the
   * instance state the embedded-IG {@code packageId} suffixing needs (formerly {@code pf.packageId()}).
   * <p>
   * An embedded {@link ImplementationGuide} is stamped with the <i>target</i> {@code fhirVersion}
   * ({@code v}) and a target-suffixed {@code packageId} - matching the StructureDefinition branch -
   * so each per-version package advertises its own version rather than the base (source) one.
   * {@code sourceVersion} is retained on the signature for the sole production caller
   * ({@code convVersion} passes {@code pf.version}) and is no longer consulted here.
   */
  static byte[] serializeForVersion(IModelContext context, Resource res, String v, String sourceVersion, String basePackageId) throws FHIRException, IOException {
    String version = v.startsWith("r") ? VersionUtilities.versionFromCode(v) : v;
    if (res instanceof ImplementationGuide) {
      ImplementationGuide ig = (ImplementationGuide) res;
      ig.getFhirVersionList().clear();
      ig.getFhirVersionList().add(new Enumeration<>(new Enumerations.FHIRVersionEnumFactory(), PublisherIGLoader.canonicalVersion(v)));
      ig.setPackageId(basePackageId+"."+PublisherIGLoader.suffixName(v));
    }
    if (res instanceof StructureDefinition) {
      StructureDefinition sd = (StructureDefinition) res;
      sd.setFhirVersion(Enumerations.FHIRVersion.fromCode(PublisherIGLoader.canonicalVersion(v)));
    }
    if (VersionUtilities.isR2Ver(version)) {
      return new org.hl7.fhir.dstu2.formats.JsonParser().composeBytes(VersionConvertorFactory_10_N.convertResource(res));
    } else if (VersionUtilities.isR2BVer(version)) {
      return new org.hl7.fhir.dstu2016may.formats.JsonParser().composeBytes(VersionConvertorFactory_14_N.convertResource(res));
    } else if (VersionUtilities.isR3Ver(version)) {
      return new org.hl7.fhir.dstu3.formats.JsonParser().composeBytes(VersionConvertorFactory_30_N.convertResource(res, new BaseAdvisor_30_50(false)));
    } else if (VersionUtilities.isR4Ver(version)) {
      return new org.hl7.fhir.r4.formats.JsonParser().composeBytes(VersionConvertorFactory_40_N.convertResource(res));
    } else if (VersionUtilities.isR4BVer(version)) {
      return new org.hl7.fhir.r4b.formats.JsonParser().composeBytes(VersionConvertorFactory_43_N.convertResource(res));
    } else if (VersionUtilities.isR5Ver(version)) {
      return new org.hl7.fhir.r5.formats.JsonParser().composeBytes(VersionConvertorFactory_50_N.convertResource(res));
    } else if (VersionUtilities.isR5Plus(version)) {
      return new org.hl7.fhir.model.core.formats.JsonParser(context).composeBytes(res);
    } else {
      throw new Error("Unknown version "+version);
    }
  }

  /**
   * Whether a finished package's {@code dependencies} object declares <i>any</i> FHIR core package
   * (e.g. {@code hl7.fhir.r4.core}, {@code hl7.fhir.r5.core}). A family-agnostic "any core present"
   * query. NB: {@link #patchMissingCoreDependency} no longer uses this as its gate - it partitions
   * core entries by family so a wrong-family core is corrected rather than accepted - but this remains
   * a useful predicate (and is pinned by tests).
   *
   * @param dependencies the finished manifest's {@code dependencies} object, or {@code null}
   * @return {@code true} iff at least one dependency name matches {@code hl7.fhir.r<N>[b].core}
   */
  static boolean hasFhirCoreDependency(JsonObject dependencies) {
    if (dependencies == null) {
      return false;
    }
    for (JsonProperty p : dependencies.getProperties()) {
      if (p.getName() != null && p.getName().matches("^hl7\\.fhir\\.r\\d+b?\\.core$")) {
        return true;
      }
    }
    return false;
  }

  /**
   * The FHIR core package a manifest carrying the given {@code fhirVersion} is expected to depend on,
   * as a {@code {packageId, version}} pair - e.g. {@code 5.0.0 -> {hl7.fhir.r5.core, 5.0.0}},
   * {@code 4.0.1 -> {hl7.fhir.r4.core, 4.0.1}}, {@code 4.3.0 -> {hl7.fhir.r4b.core, 4.3.0}}. The family
   * is resolved via {@link PublisherIGLoader#canonicalTargetOrNull(String)} (so an unknown, ballot, or
   * non-semver version yields {@code null} rather than a malformed {@code hl7.fhir.r?.core}) and the
   * canonical version via {@link VersionUtilities#versionFromCode(String)}.
   *
   * @param fhirVersion the package's target FHIR version (canonical, e.g. from {@code fhirVersions[0]})
   * @return the {@code {packageId, version}} pair, or {@code null} if the version family cannot be resolved
   */
  static String[] expectedCoreDependency(String fhirVersion) {
    if (fhirVersion == null) {
      return null;
    }
    String family = PublisherIGLoader.canonicalTargetOrNull(fhirVersion);
    if (family == null) {
      return null; // unknown/ballot/non-semver version -> no expected core (never hl7.fhir.r?.core)
    }
    try {
      return new String[] { "hl7.fhir." + family + ".core", VersionUtilities.versionFromCode(fhirVersion) };
    } catch (Exception e) {
      return null;
    }
  }

  /**
   * Post-{@code finish()} safety net: ensure the finished package at {@code packageFilename} declares the
   * <b>correct target</b> FHIR core dependency. FHIR core's {@code NPMPackageGenerator.packageForVersion}
   * auto-adds the core dep for R2..R4B but returns {@code null} for R5/R6, so R5/R6 packages (the base
   * package, the {@code .r5} variant, per-language packages) ship without {@code hl7.fhir.r5.core}.
   * <p>
   * The expected {@code {id, version}} is derived from the package's own {@code fhirVersions[0]} first;
   * every {@code hl7.fhir.r<N>[b].core} entry is then partitioned into the matching one vs wrong-family
   * ones. Wrong-family cores are removed (one {@link PublisherMessageIds#CORE_DEPENDENCY_FAMILY_CORRECTED}
   * warning each) and the expected core is ensured present - so a stale/foreign-family core neither
   * suppresses the required one (the old {@code hasFhirCoreDependency} gate defect) nor survives alongside
   * it. A package already carrying <b>only</b> the expected core is a genuine no-op (no {@code .tgz}
   * rewrite); an unresolvable version is a clean no-op (never {@code hl7.fhir.r?.core}). When a rewrite is
   * needed the {@code .tgz} is reopened, corrected, saved, and the change mirrored into {@code manifest}.
   *
   * @param manifest        the finished manifest (a generator's {@code getPackageJ()}), or {@code null}
   * @param packageFilename the finished {@code .tgz} on disk to patch when a core dep is missing/wrong
   * @param messages        optional sink for {@code CORE_DEPENDENCY_FAMILY_CORRECTED} warnings (may be {@code null})
   * @return {@code true} iff the package was rewritten (a core dep was added and/or a wrong-family core removed)
   */
  static boolean patchMissingCoreDependency(JsonObject manifest, String packageFilename, List<ValidationMessage> messages) throws IOException {
    if (manifest == null) {
      return false;
    }
    JsonArray fhirVersions = manifest.getJsonArray("fhirVersions");
    if (fhirVersions == null || fhirVersions.size() == 0) {
      return false;
    }
    String[] core = expectedCoreDependency(fhirVersions.get(0).asString());
    if (core == null) {
      return false;
    }
    // Partition existing core-family deps into the expected one vs wrong-family ones. A package can
    // carry BOTH the expected core and a stale/foreign-family core, so we must not short-circuit on
    // "expected already present" - that would leave two cores.
    List<String> wrongFamily = new ArrayList<>();
    boolean expectedPresent = false;
    JsonObject deps = manifest.getJsonObject("dependencies");
    if (deps != null) {
      for (JsonProperty p : deps.getProperties()) {
        String nm = p.getName();
        if (nm != null && nm.matches("^hl7\\.fhir\\.r\\d+b?\\.core$")) {
          if (nm.equals(core[0])) {
            expectedPresent = true;
          } else {
            wrongFamily.add(nm);
          }
        }
      }
    }
    if (expectedPresent && wrongFamily.isEmpty()) {
      return false; // genuine no-op: only the expected core is present
    }
    String pkgName = manifest.asString("name");
    // Reopen the finished .tgz (fromPackage reads it fully into memory, so the input can be closed
    // before we truncate the same path) and correct the core deps. package.json carries no
    // resourceType, so .index.json/.index.db need no rebuild.
    NpmPackage tgz;
    try (InputStream in = ManagedFileAccess.inStream(packageFilename)) {
      tgz = NpmPackage.fromPackage(in);
    }
    JsonObject tgzDeps = tgz.getNpm().forceObject("dependencies");
    JsonObject manifestDeps = manifest.forceObject("dependencies");
    for (String wf : wrongFamily) {
      tgzDeps.remove(wf);
      manifestDeps.remove(wf);
      if (messages != null) {
        messages.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE,
            "ImplementationGuide",
            "The generated package"+(pkgName == null ? "" : " '"+pkgName+"'")+" declared FHIR core dependency '"+wf
            +"', which is from a different FHIR version family than the package's FHIR version ("+core[1]
            +"); it has been replaced with '"+core[0]+"#"+core[1]+"'.",
            ValidationMessage.IssueSeverity.WARNING).setMessageId(PublisherMessageIds.CORE_DEPENDENCY_FAMILY_CORRECTED));
      }
    }
    if (!expectedPresent) {
      tgzDeps.add(core[0], core[1]);
      manifestDeps.add(core[0], core[1]);
    }
    try (OutputStream out = ManagedFileAccess.outStream(packageFilename)) {
      tgz.save(out);
    }
    return true;
  }

  /**
   * Whether resource {@code r} should be written into the package for the given target FHIR version.
   * Governed by the {@code r4-inclusion}/{@code r4b-inclusion}/{@code r5-inclusion} author params using
   * tag-membership semantics: a resource listed in <i>any</i> inclusion set appears <b>only</b> in the
   * listed version(s); a resource in <i>no</i> inclusion set appears in <b>all</b> versions (today's
   * default, which also gates the R5 base package via {@code r5-inclusion}). Only active for an R5
   * base; for any other base version this always returns true (no behaviour change).
   */
  protected boolean includedInVersion(FetchedResource r, String versionToken) {
    return isIncludedInVersion(resourceKeys(r), versionToken, pf.version, pf.r5Inclusions, pf.r4Inclusions, pf.r4bInclusions);
  }

  /** Testable core of {@link #includedInVersion}: resolves membership from a resource's identifier
   *  keys ({@code Type/id} and/or canonical URL) against the three inclusion sets. */
  static boolean isIncludedInVersion(Set<String> keys, String versionToken, String baseVersion,
      Set<String> r5Inclusions, Set<String> r4Inclusions, Set<String> r4bInclusions) {
    if (!VersionUtilities.isR5Plus(baseVersion)) {
      return true;
    }
    Set<String> listed = new HashSet<>();
    if (containsAny(r5Inclusions, keys)) {
      listed.add("r5");
    }
    if (containsAny(r4Inclusions, keys)) {
      listed.add("r4");
    }
    if (containsAny(r4bInclusions, keys)) {
      listed.add("r4b");
    }
    if (listed.isEmpty()) {
      return true;
    }
    return listed.contains(PublisherIGLoader.canonicalTarget(versionToken));
  }

  private static boolean containsAny(Set<String> set, Set<String> keys) {
    if (set == null || set.isEmpty()) {
      return false;
    }
    for (String k : keys) {
      if (set.contains(k)) {
        return true;
      }
    }
    return false;
  }

  private Set<String> resourceKeys(FetchedResource r) {
    Set<String> keys = new HashSet<>();
    if (r.fhirType() != null && r.getId() != null) {
      keys.add(r.fhirType()+"/"+r.getId());
    }
    if (r.getResource() instanceof CanonicalResource) {
      String url = ((CanonicalResource) r.getResource()).getUrl();
      if (url != null) {
        keys.add(url);
      }
    } else if (r.getElement() != null) {
      String url = r.getElement().getChildValue("url");
      if (url != null) {
        keys.add(url);
      }
    }
    return keys;
  }

  /** Resolve a {@code definition.resource.reference} ({@code Type/id}) to the identity keys of the
   *  {@link FetchedResource} it points at ({@code Type/id} and/or canonical URL, per
   *  {@link #resourceKeys}), so a canonical-keyed inclusion set is honoured. Falls back to the bare
   *  reference when the resource is not (yet) in {@code pf.fileList}. */
  private Set<String> resourceKeysForReference(String reference) {
    FetchedResource fr = resolveLocalReference(reference);
    if (fr != null) {
      return resourceKeys(fr);
    }
    Set<String> keys = new HashSet<>();
    if (reference != null) {
      keys.add(reference);
    }
    return keys;
  }

  private FetchedResource resolveLocalReference(String reference) {
    if (reference == null || pf.fileList == null) {
      return null;
    }
    for (FetchedFile tf : pf.fileList) {
      for (FetchedResource tr : tf.getResources()) {
        if (reference.equals(tr.getLocalRef())) {
          return tr;
        }
      }
    }
    return null;
  }

  /**
   * Remove {@code definition.resource} entries not included in the target version (H3). Testable core:
   * {@code keyResolver} maps each {@code definition.resource.reference} to that resource's identity keys
   * (the same {@code Type/id} + canonical-URL key set {@link #resourceKeys} builds), so a resource
   * excluded via a canonical-keyed inclusion set is still dropped. No-op unless the base is R5+.
   */
  static void filterResourceMembership(ImplementationGuide ig, String versionToken, String baseVersion,
      Function<String, Set<String>> keyResolver, Set<String> r5Inclusions, Set<String> r4Inclusions, Set<String> r4bInclusions) {
    if (!VersionUtilities.isR5Plus(baseVersion) || !ig.hasDefinition()) {
      return;
    }
    ig.getDefinition().getResourceList().removeIf(res -> {
      String ref = res.hasReference() ? res.getReference().getReference() : null;
      Set<String> keys = keyResolver.apply(ref);
      return !isIncludedInVersion(keys, versionToken, baseVersion, r5Inclusions, r4Inclusions, r4bInclusions);
    });
  }

  /** Instance wrapper over {@link #filterResourceMembership(ImplementationGuide, String, String, Function, Set, Set, Set)}
   *  that resolves references through {@code pf.fileList} and reads the inclusion sets from {@code pf}. */
  protected void filterResourceMembership(ImplementationGuide ig, String versionToken) {
    filterResourceMembership(ig, versionToken, pf.version, this::resourceKeysForReference,
        pf.r5Inclusions, pf.r4Inclusions, pf.r4bInclusions);
  }

  /** Overlay the effective (per-target) {@code dependsOn} onto {@code target}'s POJO, used for both the
   *  base and variant embedded IGs so they reference the target-suffixed/filtered packages. Mirrors the
   *  effective {@code dependsOn} exactly (clear + re-add copies), so filtered/reordered entries are
   *  handled without any positional assumption. */
  static void applyEffectiveDependsOn(ImplementationGuide target, ImplementationGuide effective) {
    if (effective == null) {
      return;
    }
    target.getDependsOnList().clear();
    for (ImplementationGuide.ImplementationGuideDependsOnComponent d : effective.getDependsOnList()) {
      target.getDependsOnList().add(d.copy(Base.COPY_DATA));
    }
  }

  public class FragmentUseRecord {

    public int count;
    public long time;
    public long size;
    public boolean used;

    public void record(long time, long size) {
      count++;
      this.time = this.time + time;
      this.size = this.size + size;
    }

    public void setUsed() {
      used = true;
    }

    public void produce(StringBuilder b) {
      b.append(count);
      b.append(",");
      b.append(time);
      b.append(",");
      b.append(size);
      if (settings.isTrackFragments()) {
        b.append(",");
        b.append(used);
      }
    }

  }

  protected void installPackage(String id, String ver) {
    try {
      if (!pf.pcm.packageInstalled(id, ver)) {
        log("Found dependency on "+id+"#"+ver+" in Sushi config. Pre-installing");
        pf.pcm.loadPackage(id, ver);
      }
    } catch (FHIRException | IOException e) {
      log("Unable to install "+id+"#"+ver+": "+e.getMessage());
      log("Trying to go on");
    }

  }

  public class CanonicalVisitor<T> implements DataTypeVisitor.IDatatypeVisitor {
    private FetchedFile f;
    private boolean snapshotMode;

    public CanonicalVisitor(FetchedFile f, boolean snapshotMode) {
      super();
      this.f = f;
      this.snapshotMode = snapshotMode;
    }

    @Override
    public Class classT() {
      return CanonicalType.class;
    }

    @Override
    public boolean visit(String path, DataType node) {
      CanonicalType ct = (CanonicalType) node;
      String url = ct.asStringValue();

      if (url == null) {
        return false;
      }
      if (url.contains("|")) {
        return false;
      }
      if (ct.hasExtension(ExtensionDefinitions.CANONICAL_RESOLUTION_METHOD)) {
        return false;
      }
      CanonicalResource tgt = (CanonicalResource) PublisherBase.this.pf.context.fetchResourceRaw(Resource.class, url);
      if (tgt instanceof CodeSystem) {
        CodeSystem cs = (CodeSystem) tgt;
        if (cs.getContent() == Enumerations.CodeSystemContentMode.NOTPRESENT && cs.hasSourcePackage() && cs.getSourcePackage().isTHO()) {
          // we ignore these definitions - their version is completely wrong for a start
          return false;
        }
      }
      if (tgt == null) {
        return false;
      }
      if (!tgt.hasVersion()) {
        return false;
      }
      if (Utilities.startsWithInList(path, "ImplementationGuide.dependsOn")) {
        return false;
      }
      if (PublisherBase.this.pf.pinningPolicy == PublisherUtils.PinningPolicy.FIX) {
        if (!snapshotMode) {
          PublisherBase.this.pf.pinCount++;
          f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.PROCESSING, path, "Pinned the version of "+url+" to "+tgt.getVersion(),
                  ValidationMessage.IssueSeverity.INFORMATION).setMessageId(PublisherMessageIds.PIN_VERSION));
        }
        if (PublisherBase.this.pf.pinDest != null) {
          pinInManifest(tgt.fhirType(), url, tgt.getVersion());
          return false;
        } else {
          ct.setValue(url+"|"+tgt.getVersion());
          return true;
        }
      } else {
        Map<String, String> lst = PublisherBase.this.pf.validationFetcher.fetchCanonicalResourceVersionMap(null, url);
        if (lst.size() < 2) {
          return false;
        } else {
          if (!snapshotMode) {
            PublisherBase.this.pf.pinCount++;
            f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.PROCESSING, path, "Pinned the version of "+url+" to "+tgt.getVersion()+" from choices of "+stringify(",", lst),
                    ValidationMessage.IssueSeverity.INFORMATION).setMessageId(PublisherMessageIds.PIN_VERSION));
          }
          if (PublisherBase.this.pf.pinDest != null) {
            pinInManifest(tgt.fhirType(), url, tgt.getVersion());
            return false;
          } else {
            ct.setValue(url+"|"+tgt.getVersion());
            return true;
          }
        }
      }
    }

  }

  public class CanonicalVisitorLatest<T> implements DataTypeVisitor.IDatatypeVisitor {
    private FetchedFile f;
    private boolean snapshotMode;

    public CanonicalVisitorLatest(FetchedFile f, boolean snapshotMode) {
      super();
      this.f = f;
      this.snapshotMode = snapshotMode;
    }

    @Override
    public Class classT() {
      return CanonicalType.class;
    }

    @Override
    public boolean visit(String path, DataType node) {
      CanonicalType ct = (CanonicalType) node;
      String url = ct.asStringValue();

      if (url == null) {
        return false;
      }
      if (ct.hasExtension(ExtensionDefinitions.CANONICAL_RESOLUTION_METHOD)) {
        return false;
      }
      if (url.endsWith("|*")) {
        ct.setValue(url.substring(0, url.length()-2));
        ct.addExtension(ExtensionDefinitions.CANONICAL_RESOLUTION_METHOD, new CodeType("latest"));
        return true;
      }
      return false;

    }

  }

  private void pinInManifest(String type, String url, String version) {
    FetchedResource r = fetchByResource("Parameters", PublisherBase.this.pf.pinDest);
    if (r == null) {
      throw new Error("Unable to find nominated pin-manifest "+ PublisherBase.this.pf.pinDest);
    }
    Element p = r.getElement();
    if (!p.hasUserData(UserDataNames.EXP_REVIEWED)) {
      new ExpansionParameterUtilities(PublisherBase.this.pf.context).reviewVersions(p);
      p.setUserData(UserDataNames.EXP_REVIEWED, true);
    }
    String pn = null;
    switch (type) {
      case "CodeSystem":
        pn = "system-version";
        break;
      case "ValueSet":
        pn = "default-valueset-version";
        break;
      default:
        pn = "default-canonical-version";
    }
    String v = url+"|"+version;
    boolean add = true;
    for (Element t : p.getChildren("parameter")) {
      String name = t.getNamedChildValue("name");
      String value = t.getNamedChildValue("value");
      if (name.equals(pn) && value.startsWith(url+"|")) {
        if (!v.equals(value)) {
          if (t.hasUserData(UserDataNames.auto_added_parameter)) {
            throw new FHIRException("An error occurred building the version manifest: the IGPublisher wanted to add version "+version+" but had already added version "+value.substring(version.indexOf("|")+1));
          } else {
            throw new FHIRException("An error occurred building the version manifest: the IGPublisher wanted to add version "+version+" but found version "+value.substring(version.indexOf("|")+1)+" already specified");
          }
        }
        add = false;
      }
    }
    if (add) {
      Element pp = p.addElement("parameter");
      pp.setChildValue("name", pn);
      pp.setChildValue("valueCanonical", new CanonicalType(v));
      pp.setUserData(UserDataNames.auto_added_parameter, true);
    }
  }

  private String stringify(String string, Map<String, String> lst) {
    CommaSeparatedStringBuilder b = new CommaSeparatedStringBuilder();
    for (String s : Utilities.sorted(lst.keySet())) {
      b.append(s+" ("+lst.get(s)+")");
    }
    return b.toString();
  }

}
