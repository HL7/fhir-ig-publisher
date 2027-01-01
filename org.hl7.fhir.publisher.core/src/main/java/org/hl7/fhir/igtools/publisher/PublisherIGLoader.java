package org.hl7.fhir.igtools.publisher;

import org.hl7.fhir.convertors.advisors.impl.BaseAdvisor_10_50;
import org.hl7.fhir.convertors.factory.*;
import org.hl7.fhir.convertors.txClient.TerminologyClientFactory;
import org.hl7.fhir.services.client.ITerminologyClientFactoryN;
import org.fhir.ucum.UcumEssenceService;
import org.fhir.ucum.UcumService;
import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.igtools.openehr.ArchetypeImporter;
import org.hl7.fhir.igtools.openehr.CKMClient;
import org.hl7.fhir.igtools.publisher.comparators.IpaComparator;
import org.hl7.fhir.igtools.publisher.comparators.IpsComparator;
import org.hl7.fhir.igtools.publisher.comparators.PreviousVersionComparator;
import org.hl7.fhir.igtools.publisher.loaders.AdjunctFileLoader;
import org.hl7.fhir.igtools.publisher.loaders.CqlResourceLoader;
import org.hl7.fhir.igtools.publisher.loaders.PatchLoaderKnowledgeProvider;
import org.hl7.fhir.igtools.publisher.loaders.PublisherLoader;
import org.hl7.fhir.igtools.publisher.modules.CrossVersionModule;
import org.hl7.fhir.igtools.publisher.modules.IPublisherModule;
import org.hl7.fhir.igtools.publisher.modules.NullModule;
import org.hl7.fhir.igtools.publisher.realm.NullRealmBusinessRules;
import org.hl7.fhir.igtools.publisher.realm.RealmBusinessRules;
import org.hl7.fhir.igtools.publisher.realm.USRealmBusinessRules;
import org.hl7.fhir.igtools.renderers.ValidationPresenter;
import org.hl7.fhir.igtools.spreadsheets.IgSpreadsheetParser;
import org.hl7.fhir.utilities.MappingSpace;
import org.hl7.fhir.igtools.templates.TemplateManager;
import org.hl7.fhir.igtools.templates.TrustedTemplates;
import org.hl7.fhir.model.Base;
import org.hl7.fhir.model.ModelContext;
import org.hl7.fhir.model.core.Enumerations.PublicationStatus;
import org.hl7.fhir.model.utilities.ResourceUtilities;
import org.hl7.fhir.model.utilities.formats.OutputStyle;
import org.hl7.fhir.r4.formats.FormatUtilities;
import org.hl7.fhir.r5.utils.structuremap.StructureMapUtilities;
import org.hl7.fhir.services.conformance.R5ExtensionsLoader;
import org.hl7.fhir.services.conformance.profile.ProfileUtilities;
import org.hl7.fhir.services.conformance.profile.SnapshotGenerator;
import org.hl7.fhir.services.utilities.StructureDefinitionUtilities;
import org.hl7.fhir.services.context.IContextResourceLoaderN;
import org.hl7.fhir.services.fhirpath.TypeDetails;
import org.hl7.fhir.services.fml.StructureMapTools;
import org.hl7.fhir.services.utilities.MappingSheetParser;
import org.hl7.fhir.services.utilities.NPMPackageGenerator;
import org.hl7.fhir.validation.ValidatorSession;
import org.hl7.fhir.services.xver.XVerExtensionManagerFactory;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.standalone.terminology.utilities.TerminologyCache;
import org.hl7.fhir.services.elementmodel.*;
import org.hl7.fhir.services.elementmodel.Element;
import org.hl7.fhir.model.extensions.ExtensionDefinitions;
import org.hl7.fhir.model.extensions.ExtensionUtilities;
import org.hl7.fhir.model.core.formats.JsonParser;
import org.hl7.fhir.model.core.formats.XmlParser;
import org.hl7.fhir.services.liquid.BaseTableWrapper;
import org.hl7.fhir.services.liquid.GlobalObject;
import org.hl7.fhir.services.liquid.LiquidEngine;
import org.hl7.fhir.model.core.*;
import org.hl7.fhir.model.core.Enumeration;
import org.hl7.fhir.services.renderers.DataRenderer;
import org.hl7.fhir.services.renderers.utils.RenderingContext;
import org.hl7.fhir.services.terminology.TerminologyFunctions;
import org.hl7.fhir.services.testfactory.TestDataFactory;
import org.hl7.fhir.model.tools.ExtensionConstants;
import org.hl7.fhir.utilities.UserDataNames;
import org.hl7.fhir.utilities.*;
import org.hl7.fhir.utilities.filesystem.CSFile;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;
import org.hl7.fhir.utilities.http.HTTPResult;
import org.hl7.fhir.utilities.http.ManagedWebAccess;
import org.hl7.fhir.utilities.i18n.*;
import org.hl7.fhir.utilities.json.JsonException;
import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonElement;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.npm.*;
import org.hl7.fhir.utilities.settings.FhirSettings;
import org.hl7.fhir.utilities.validation.ValidationMessage;
import org.hl7.fhir.utilities.validation.ValidationOptions;
import org.hl7.fhir.utilities.xhtml.HierarchicalTableGenerator;
import org.hl7.fhir.utilities.xhtml.XhtmlParser;
import org.hl7.fhir.utilities.xml.XMLUtil;
import org.hl7.fhir.validation.ValidatorSettings;
import org.hl7.fhir.validation.ValidatorUtils;
import org.hl7.fhir.validation.instance.InstanceValidator;
import org.hl7.fhir.validation.profile.ProfileValidator;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.io.FileUtils;
import org.w3._1999.xhtml.B;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.*;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.function.Predicate;

import static org.hl7.fhir.igtools.publisher.Publisher.IG_NAME;
import static org.hl7.fhir.igtools.publisher.Publisher.TOOLING_IG_CURRENT_RELEASE;

/**
 * this class is part of the Publisher Core cluster, and handles loading all the content relevant to the IG. See @Publisher for discussion
 */

public class PublisherIGLoader extends PublisherBase {
  /**
   * Repeating complex extension on {@code ImplementationGuide.dependsOn} that overrides, adds, or
   * removes a dependency for a specific target FHIR version. Sub-extensions:
   * {@code fhirVersion} (code, 1..1), {@code packageId} (id, 0..1), {@code version} (string, 0..1),
   * {@code use} (code, 0..1: {@code override} (default) | {@code remove}). Read by literal URL,
   * mirroring the pattern already used for {@code ig-link-dependency}. The exact URL is not yet
   * ratified in the tools IG (Open Question) and is isolated here so a rename is one line.
   */
  // in watch mode, the folder in temp that the build writes its output to (Jekyll skips names that start with a dot)
  public static final String WATCH_OUTPUT_STAGING = ".watch-output";
  public static final String EXT_IG_DEP_VERSION = "http://hl7.org/fhir/tools/StructureDefinition/ig-dependency-for-version";

  /**
   * {@code EXT_IGDEP_COMMENT} markdown values written on the auto-added HL7 Extension Pack / HL7
   * Terminology dependencies. Kept as constants so the single source of truth is shared between the
   * add site (where the comment is written) and the per-version dedup in {@link #applyPerVersionDeps}
   * (where an auto-added entry is recognised by this comment).
   */
  static final String AUTO_DEP_COMMENT_EXTENSIONS = "Automatically added as a dependency - all IGs depend on the HL7 Extension Pack";
  static final String AUTO_DEP_COMMENT_UTG = "Automatically added as a dependency - all IGs depend on HL7 Terminology";

  private List<StructureDefinition> additionalResources = new ArrayList<>();
  // in watch mode, what is kept from one build to the next (else null)
  private WatchSession watchSession;

  public PublisherIGLoader(PublisherSettings settings) {
    super(settings);
  }


  public void initialize() throws Exception {
    additionalResources.clear(); // in watch mode, this loader runs once per build
    pf.pcm = getFilesystemPackageCacheManager();
    log("Build FHIR IG from "+ settings.getConfigFile());
    if (settings.getMode() == PublisherUtils.IGBuildMode.PUBLICATION)
      log("Build Formal Publication package, intended for "+getTargetOutput());

    String fhirSettingsPath = FhirSettings.getFilePath();
    if (fhirSettingsPath == null) {
      log("No FHIR settings file configured; using defaults (no API keys or npm path)");
    } else if (!new File(fhirSettingsPath).exists()) {
      log("No FHIR settings file at " + fhirSettingsPath + "; using defaults (no API keys or npm path)");
    } else {
      log("FHIR settings loaded from " + fhirSettingsPath);
    }

    pf.templateManager = new TemplateManager(pf.pcm, pf.logger);
    pf.templateManager.setTrustTemplate(settings.getTrustTemplate());
    pf.templateManager.setSourceFolder(settings.getCopiedFrom());
    pf.templateProvider = new IGPublisherLiquidTemplateServices();
    pf.extensionTracker = new ExtensionTracker();
    log("Package Cache: "+ pf.pcm.getFolder());
    if (settings.getPackagesFolder() != null) {
      log("Also loading Packages from "+ settings.getPackagesFolder());
      pf.pcm.loadFromFolder(settings.getPackagesFolder());
    }
    pf.fetcher.setRootDir(pf.rootDir);
    pf.fetcher.setResourceDirs(pf.resourceDirs);
    ImageSourceRenderer.initPlantUmlSecurity();
    if (settings.getConfigFile() != null && focusDir().contains(" ")) {
      throw new Error("There is a space in the folder path: \""+focusDir()+"\". Please fix your directory arrangement to remove the space and try again");
    }
    if (settings.getConfigFile() != null) {
      // before anything reads the IG's files: sushi (run next) follows links too, and its errors quote what it read
      // into the log, which the ci-build publishes
      log("Checking the IG's folder for links to outside it");
      List<String> linksOut = checkNoLinksOut(focusDir());
      checkNoCommittedScripts(focusDir());
      confineFileAccess(focusDir(), linksOut);
      File ckm = ManagedFileAccess.file(Utilities.path(focusDir(), "ckm.ini"));
      if (ckm.exists()) {
        IniFile ini = new IniFile(ckm.getAbsolutePath());
        if (ini.getBooleanProperty("ckm", "process")) {
          if (!new CKMClient().process(ini, ManagedFileAccess.file(Utilities.path(focusDir(), ini.getStringProperty("ckm", "destination"))))) {
            throw new Error("Failed to process CKM API - stopping");
          }
        }
      }
      File fsh = ManagedFileAccess.file(Utilities.path(focusDir(), "fsh"));
      if (fsh.exists() && fsh.isDirectory() && !settings.isNoSushi()) {
        runSushi(fsh);
        pf.isSushi = true;
      } else {
        File fsh2 = ManagedFileAccess.file(Utilities.path(focusDir(), "input", "fsh"));
        if (fsh2.exists() && fsh2.isDirectory() && !settings.isNoSushi()) {
          runSushi(fsh);
          pf.isSushi = true;
        }
      }
    }
    IniFile ini = checkNewIg();
    if (ini != null) {
      pf.newIg = true;
      initializeFromIg(ini);
    } else if (isTemplate()) {
      initializeTemplate();
    } else if (pf.rootDir == null) {
      throw new Error("The IG Publisher was unable to find an ig.ini, and hasn't been configured correctly - needs to know what directory to execute on");
    } else {
      throw new Error("Old style JSON configuration is no longer supported. If you see this, then ig.ini wasn't found in '"+ pf.rootDir +"'");
    }
    pf.expectedJurisdiction = checkForJurisdiction();
  }

  private void runSushi(File fsh) throws Exception {
    if (watchSession != null && watchSession.canSkipSushi()) {
      log("Sushi: not run again - only page content has changed since it last ran");
      return;
    }
    try {
      prescanSushiConfig(focusDir());
      new FSHRunner(this).runFsh(ManagedFileAccess.file(FileUtilities.getDirectoryForFile(fsh.getAbsolutePath())), ManagedFileAccess.file(focusDir()), settings.getMode());
    } catch (Exception | Error e) {
      if (watchSession != null) {
        try {
          watchSession.sushiFailed();
        } catch (IOException e2) {
          e.addSuppressed(e2);
        }
      }
      throw e;
    }
    if (watchSession != null) {
      watchSession.sushiRan();
    }
  }

  public void setWatchSession(WatchSession watchSession) {
    this.watchSession = watchSession;
  }

  private void prescanSushiConfig(String dir) throws IOException {
    // resolve packages for Sushi in advance
    File sc = ManagedFileAccess.file(Utilities.path(dir, "sushi-config.yaml"));
    if (sc.exists()) {
      List<String> lines = Files.readAllLines(sc.toPath());
      boolean indeps = false;
      String pid = null;
      for (String line : lines) {
        if (!line.startsWith(" ") && "dependencies:".equals(line.trim())) {
          indeps = true;
        } else if (indeps && !line.trim().startsWith("#")) {
          int indent = Utilities.startCharCount(line, ' ');
          switch (indent) {
            case 2:
              String t = line.trim();
              if (t.contains("@npm:"))
                t = StringUtils.substringAfter(t, "@npm:");
              
              if (t.contains(":")) {
                String name = t.substring(0, t.indexOf(":")).trim();
                String value = t.substring(t.indexOf(":")+1).trim();
                if (Utilities.noString(value)) {
                  pid = name;
                } else {
                  installPackage(name, value);
                }
              }
              break;
            case 4:
              t = line.trim();
              if (t.contains(":")) {
                String name = t.substring(0, t.indexOf(":")).trim();
                String value = t.substring(t.indexOf(":")+1).trim();
                if ("version".equals(name)) {
                  if (pid != null) {
                    installPackage(pid, value);
                  }
                  pid = null;
                }
              }
              break;
            case 0:
              indeps = false;
            default:
              // ignore this line
          }
        }
      }
    }
  }

  // null if they can't be read: watch mode then reports the changes in input by their events
  private Map<Path, String> inputStates(Path input) {
    try {
      return FileChangeMonitor.fileStates(input);
    } catch (IOException e) {
      log("Unable to read the files in " + input + ", so watch mode may take what the module writes for edits: " + e.getMessage());
      return null;
    }
  }

  private IniFile checkNewIg() throws IOException {
    if (settings.getConfigFile() == null)
      return null;
    if (settings.getConfigFile().endsWith(File.separatorChar+".")) {
      settings.setConfigFile(settings.getConfigFile().substring(0, settings.getConfigFile().length() - 2));
    }
    File cf = settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD ? ManagedFileAccess.file(settings.getConfigFile()) : ManagedFileAccess.csfile(settings.getConfigFile());
    if (!cf.exists())
      return null;
    if (cf.isDirectory())
      cf = settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD ? ManagedFileAccess.file(Utilities.path(settings.getConfigFile(), "ig.ini")) : ManagedFileAccess.csfile(Utilities.path(settings.getConfigFile(), "ig.ini"));
    if (!cf.exists())
      return null;
    String s = FileUtilities.fileToString(cf);
    if (s.startsWith("[IG]"))
      return new IniFile(cf.getAbsolutePath());
    else
      return null;
  }


  private void initializeFromIg(IniFile ini) throws Exception {
    settings.setConfigFile(ini.getFileName());
    pf.igMode = true;
    pf.repoRoot = FileUtilities.getDirectoryForFile(ini.getFileName());
    pf.rootDir = pf.repoRoot;
    if (!pf.rootDir.equals(settings.getConfigFile())) {
      log("Root directory: " + pf.rootDir);
    }
    pf.fetcher.setRootDir(pf.rootDir);
    pf.killFile = ManagedFileAccess.file(Utilities.path(pf.rootDir, "ig-publisher.kill"));
    // ok, first we load the template
    String templateName = ini.getStringProperty("IG", "template");
    if (templateName == null)
      throw new Exception("You must nominate a template - consult the IG Publisher documentation");
    pf.module = loadModule(ini.getStringProperty("IG", "module"));
    if (pf.module.useRoutine("preProcess")) {
      log("== Ask "+ pf.module.name()+" to pre-process the IG ============================");
      Path input = Paths.get(Utilities.path(pf.rootDir, "input"));
      Map<Path, String> inputBefore = settings.isWatchMode() ? inputStates(input) : null;
      boolean done;
      try {
        done = pf.module.preProcess(pf.rootDir);
      } finally {
        // also when it failed, what it wrote before then
        Map<Path, String> inputAfter = inputBefore == null ? null : inputStates(input);
        if (inputAfter != null) {
          // so that watch mode doesn't take what it wrote for an edit
          pf.inputBeforeModule = inputBefore;
          pf.moduleWrites = FileChangeMonitor.changedFiles(inputBefore, inputAfter);
        }
      }
      if (!done) {
        throw new Exception("Process terminating due to Module failure");
      } else {
        log("== Done ====================================================================");
      }
    }
    pf.igName = Utilities.path(pf.repoRoot, ini.getStringProperty("IG", "ig"));
    try {
      try {
        pf.sourceIg = (ImplementationGuide) VersionConvertorFactory_50_N.convertResource(org.hl7.fhir.r5.formats.FormatUtilities.loadFileTight(pf.igName));
        boolean isR5 = false;
        for (Enumeration<Enumerations.FHIRVersion> v : pf.sourceIg.getFhirVersionList()) {
          isR5 = isR5 || VersionUtilities.isR5Plus(v.getCode());
        }
        if (!isR5) {
          pf.sourceIg = (ImplementationGuide) VersionConvertorFactory_40_N.convertResource(FormatUtilities.loadFile(pf.igName));
        }
      } catch (Exception e) {
        log("Unable to load IG as an r5 IG - try R4 ("+e.getMessage()+")");
        pf.sourceIg = (ImplementationGuide) VersionConvertorFactory_40_N.convertResource(FormatUtilities.loadFile(pf.igName));
      }
    } catch (Exception e) {
      throw new Exception("Error Parsing File "+ pf.igName +": "+e.getMessage(), e);
    }
    checkTrustedTemplateSource(pf.packageId(), false);
    pf.templateManager.loadTemplateOverrides(ini, pf.rootDir);
    allowTemplateOverrideFolders();
    try {
      pf.template = pf.templateManager.loadTemplate(templateName, pf.rootDir, pf.packageId(), settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD, pf.logOptions.contains("template"), false); // Rapido has to produce every fragment that a full build does
    } catch (Throwable e) {
      if (watchSession != null) {
        // a template that is being worked on, and can't be loaded now: fixing it needs a rebuild
        try {
          watchSession.watchTemplateFolders(pf.templateManager.getLocalFolders());
        } catch (IOException e2) {
          e.addSuppressed(e2);
        }
      }
      throw e;
    }
    if (watchSession != null) {
      // a template that is being worked on: a change to it needs a rebuild
      watchSession.watchTemplateFolders(pf.templateManager.getLocalFolders());
      pf.template.setOutputListener(watchSession.templateOutputs());
    }
    if (pf.template.hasExtraTemplates()) {
      processExtraTemplates(pf.template.getExtraTemplates());
    }

    if (pf.template.hasPreProcess()) {
      for (JsonElement e : pf.template.getPreProcess()) {
        handlePreProcess((JsonObject)e, pf.rootDir);
      }
    }
    pf.branchName = ini.getStringProperty("dev", "branch");

    Map<String, List<ValidationMessage>> messages = new HashMap<String, List<ValidationMessage>>();
    pf.sourceIg = pf.template.onLoadEvent(pf.sourceIg, messages);
    checkOutcomes(messages);
    // ok, loaded. Now we start loading settings out of the IG
    pf.version = processVersion(pf.sourceIg.getFhirVersionList().get(0).asStringValue()); // todo: support multiple versions
//    if (VersionUtilities.isR2Ver(pf.version) || VersionUtilities.isR2Ver(pf.version)) {
//      throw new Error("As of the end of 2024, the FHIR  R2 (version "+ pf.version +") is no longer supported by the IG Publisher");
//    }
    if (!Utilities.existsInList(pf.version, "5.0.0", "4.3.0", "4.0.1", "3.0.2", "1.0.2", "6.0.0-snapshot1")) {
      throw new Error("Unable to support version '"+ pf.version +"' - must be one of 5.0.0, 4.3.0, 4.0.1, 3.0.2 or 6.0.0-snapshot1");
    }

    if (!VersionUtilities.isSupportedVersion(pf.version)) {
      throw new Exception("Error: the IG declares that is based on version "+ pf.version +" but this IG publisher only supports publishing the following versions: "+VersionUtilities.listSupportedVersions());
    }
    pf.pubVersion = FhirPublication.fromCode(pf.version);

    pf.specPath = pathForVersion();
    pf.qaDir = null;
    pf.vsCache = Utilities.path(pf.repoRoot, "txCache");
    TerminologyCache.setMaxCacheSize(TerminologyCache.DEFAULT_MAX_CACHE_SIZE); // it's static: another IG may have changed it
    pf.templateProvider.clear();

    String expParams = null;

    pf.copyrightYear = null;
    Boolean useStatsOptOut = null;
    List<String> extensionDomains = new ArrayList<>();
    pf.testDataFactories = new ArrayList<>();
    pf.tempDir = Utilities.path(pf.rootDir, "temp");
    pf.tempLangDir = Utilities.path(pf.rootDir, "translations");
    pf.outputDir = Utilities.path(pf.rootDir, "output");
    pf.setSignatureAsR6(VersionUtilities.isR6Plus(pf.version));
    List<String> relatedIGParams = new ArrayList<>();

    Map<String, String> expParamMap = new HashMap<>();
    boolean allowExtensibleWarnings = false;
    boolean noCIBuildIssues = false;
    boolean keepTranslationsWhenTranslating = false;
    List<String> conversionVersions = new ArrayList<>();
    List<String> incubatorPackages = new ArrayList<>();
    List<String> liquid0 = new ArrayList<>();
    List<String> liquid1 = new ArrayList<>();
    List<String> liquid2 = new ArrayList<>();
    int count = 0;
    for (ImplementationGuide.ImplementationGuideDefinitionParameterComponent p : pf.sourceIg.getDefinition().getParameterList()) {
      // documentation for this list: https://confluence.hl7.org/display/FHIR/Implementation+Guide+Parameters
      String pc = p.getCode().getCode();
      if (pc == null) {
        throw new Error("The IG Parameter has no code");
      } else switch (pc) {
        case "logging":
          pf.logOptions.add(p.getValue());
          break;
        case "generate":
          if ("example-narratives".equals(p.getValue()))
            pf.genExampleNarratives = true;
          if ("examples".equals(p.getValue()))
            pf.genExamples = true;
          break;
        case "no-narrative":
          String s = p.getValue();
          if (!s.contains("/")) {
            throw new Exception("Illegal value "+s+" for no-narrative: should be resource/id (see documentation at https://build.fhir.org/ig/FHIR/fhir-tools-ig/CodeSystem-ig-parameters.html)");
          }
          settings.getNoNarratives().add(s);
          break;
        case "no-validate":
          settings.getNoValidate().add(p.getValue());
          break;
        case "path-resource":
          String dir = getPathResourceDirectory(p);
          if (!pf.resourceDirs.contains(dir)) {
            pf.resourceDirs.add(dir);
          }
          break;
        case "path-factory":
          dir = getPathResourceDirectory(p);
          if (!pf.resourceFactoryDirs.contains(dir)) {
            pf.resourceFactoryDirs.add(dir);
          }
          break;
        case "tx-cache-max-size":
          int txCacheSize = Utilities.parseInt(p.getValue(), -1);
          if (txCacheSize < 1) {
            throw new FHIRException("Unknown value for 'tx-cache-max-size' of '"+p.getValue()+"': it must be a number of megabytes, 1 or more");
          }
          TerminologyCache.setMaxCacheSize(txCacheSize * 1024L * 1024L);
          break;
        case "tx-unload-early":
          pf.txUnloadEarly = "true".equals(p.getValue());
          break;
        case "autoload-resources":
          pf.autoLoad = "true".equals(p.getValue());
          break;
        case "codesystem-property":
          pf.codeSystemProps.add(p.getValue());
          break;
        case "path-pages":
          pf.pagesDirs.add(Utilities.path(pf.rootDir, p.getValue()));
          break;
        case "path-test":
          pf.testDirs.add(Utilities.path(pf.rootDir, p.getValue()));
          break;
        case "dataset":
          pf.dataSets.add(loadDataset(Utilities.path(pf.rootDir, p.getValue())));
          break;
        case "path-data":
          pf.dataDirs.add(Utilities.path(pf.rootDir, p.getValue()));
          break;
        case "path-other":
          pf.otherDirs.add(Utilities.path(pf.rootDir, p.getValue()));
          break;
        case "copyrightyear":
          pf.copyrightYear = p.getValue();
          break;
        case "path-qa":
          pf.qaDir = Utilities.path(pf.rootDir, p.getValue());
          break;
        case "path-tx-cache":
          String txCache = txCachePath(pf.repoRoot, pf.rootDir, p.getValue());
          if (txCache != null) {
            pf.vsCache = txCache;
          } else {
            // the publisher deletes files in the cache folder (all but three of them on the ci-build), so it has to be the IG's own
            pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher,
                ValidationMessage.IssueType.BUSINESSRULE, "ImplementationGuide.definition.parameter[path-tx-cache]",
                "The path-tx-cache '"+p.getValue()+"' is outside the IG's folder, so it has been ignored: the terminology cache is "+pf.vsCache,
                ValidationMessage.IssueSeverity.ERROR));
          }
          break;
        case "path-liquid":
          liquid1.add(p.getValue());
          break;
        case "path-liquid-template":
          liquid0.add(p.getValue());
          break;
        case "path-liquid-ig":
          liquid2.add(p.getValue());
          break;
        case "path-temp":
          pf.tempDir = Utilities.path(pf.rootDir, p.getValue());
          checkInsideRoot(pf.tempDir, "temp");
          break;
        case "path-output":
          if (settings.getMode() != PublisherUtils.IGBuildMode.WEBSERVER) {
            // Can't override outputDir if building using webserver
            pf.outputDir = Utilities.path(pf.rootDir, p.getValue());
            checkInsideRoot(pf.outputDir, "output");
          }
          break;
        case "path-history":
          pf.historyPage = p.getValue();
          break;
        case "path-expansion-params":
          expParams = p.getValue();
          pf.saveExpansionParams = true;
          pf.sourceIg.getDefinition().addExtension(ExtensionDefinitions.EXT_IG_EXPANSION_PARAMETERS, new Reference().setReference("Parameters/expansion-parameters"));
          break;
        case "path-suppressed-warnings":
          loadSuppressedMessages(Utilities.path(pf.rootDir, p.getValue()), "ImplementationGuide.definition.parameter["+count+"].value");
          break;
        case "html-exempt":
          pf.getExemptHtmlPatterns().add(p.getValue());
          break;
        case "usage-stats-opt-out":
          useStatsOptOut = "true".equals(p.getValue());
          break;
        case "extension-domain":
          extensionDomains.add(p.getValue());
          break;
        case "bundle-references-resolve":
          pf.bundleReferencesResolve = "true".equals(p.getValue());
          break;
        case "active-tables":
          HierarchicalTableGenerator.ACTIVE_TABLES = "true".equals(p.getValue());
          break;
        case "propagate-status":
          pf.isPropagateStatus = p.getValue().equals("true");
          break;
        case "ig-expansion-parameters":
          expParamMap.put(pc, p.getValue());
          break;
        case "special-url":
          pf.listedURLExemptions.add(p.getValue());
          break;
        case "special-url-base":
          pf.altCanonical = p.getValue();
          break;
        case "no-usage-check":
          pf.noUsageCheck = "true".equals(p.getValue());
          break;
        case "template-openapi":
          pf.openApiTemplate = p.getValue();
          break;
        case "template-html":
          pf.htmlTemplate = p.getValue();
          break;
        case "format-date":
          pf.fmtDate = p.getValue();
          break;
        case "format-datetime":
          pf.fmtDateTime = p.getValue();
          break;
        case "template-md":
          pf.mdTemplate = p.getValue();
          break;
        case "path-binary":
          pf.binaryPaths.add(Utilities.path(pf.rootDir, p.getValue()));
          break;
        case "path-image-source":
          pf.imageSourceDirs.add(Utilities.path(pf.rootDir, p.getValue()));
          break;
        case "show-inherited-invariants":
          pf.allInvariants = "true".equals(p.getValue());
          break;
        case "apply-contact":
          if (p.getValue().equals("true")) {
            pf.contacts = pf.sourceIg.getContactList();
          }
          break;
        case "apply-date":
          pf.applyDate = "true".equals(p.getValue());
          break;
        case "apply-context":
          if (p.getValue().equals("true")) {
            pf.contexts = pf.sourceIg.getUseContextList();
          }
          break;
        case "apply-copyright":
          // only when the IG has a copyright: getCopyrightElement() makes an empty one if it hasn't, and that went
          // into every resource (and, for R4 types without copyright, into an empty cross-version extension)
          if (p.getValue().equals("true") && pf.sourceIg.hasCopyright()) {
            pf.copyright = pf.sourceIg.getCopyrightElement();
          }
          break;
        case "apply-jurisdiction":
          if (p.getValue().equals("true")) {
            pf.jurisdictions = pf.sourceIg.getJurisdictionList();
          }
          break;
        case "apply-license":
          if (p.getValue().equals("true")) {
            pf.licenseInfo = pf.sourceIg.getLicenseElement();
          }
          break;
        case "apply-publisher":
          if (p.getValue().equals("true")) {
            pf.publisher = pf.sourceIg.getPublisherElement();
          }
          break;
        case "apply-version":
          if (p.getValue().equals("true")) {
            pf.businessVersion = pf.sourceIg.getVersion();
          }
          break;
        case "apply-wg":
          if (p.getValue().equals("true")) {
            pf.wgm = ExtensionUtilities.readStringExtension(pf.sourceIg, ExtensionDefinitions.EXT_WORKGROUP);
          }
          break;
        case "default-contact":
          if (p.getValue().equals("true")) {
            pf.defaultContacts = pf.sourceIg.getContactList();
          }
          break;
        case "default-context":
          if (p.getValue().equals("true")) {
            pf.defaultContexts = pf.sourceIg.getUseContextList();
          }
          break;
        case "default-copyright":
          // only when the IG has a copyright: getCopyrightElement() makes an empty one if it hasn't, and that went
          // into every resource (and, for R4 types without copyright, into an empty cross-version extension)
          if (p.getValue().equals("true") && pf.sourceIg.hasCopyright()) {
            pf.defaultCopyright = pf.sourceIg.getCopyrightElement();
          }
          break;
        case "default-jurisdiction":
          if (p.getValue().equals("true")) {
            pf.defaultJurisdictions = pf.sourceIg.getJurisdictionList();
          }
          break;
        case "default-license":
          if (p.getValue().equals("true")) {
            pf.defaultLicenseInfo = pf.sourceIg.getLicenseElement();
          }
          break;
        case "default-publisher":
          if (p.getValue().equals("true")) {
            pf.defaultPublisher = pf.sourceIg.getPublisherElement();
          }
          break;
        case "default-version":
          if (p.getValue().equals("true")) {
            pf.defaultBusinessVersion = pf.sourceIg.getVersion();
          }
          break;
        case "default-wg":
          if (p.getValue().equals("true")) {
            pf.defaultWgm = ExtensionUtilities.readStringExtension(pf.sourceIg, ExtensionDefinitions.EXT_WORKGROUP);
          }
          break;
        case "log-loaded-resources":
          if (p.getValue().equals("true")) {
            pf.logLoading = true;
          }
          break;
        case "generate-version": {
          String gv = p.getValue();
          ValidationMessage tokenIssue = versionTokenIssue(gv, "ImplementationGuide.definition.parameter[generate-version]", true);
          if (tokenIssue != null) {
            pf.errors.add(tokenIssue);
          } else {
            if (!gv.toLowerCase().startsWith("r")) {
              pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher,
                  ValidationMessage.IssueType.BUSINESSRULE, "ImplementationGuide.definition.parameter[generate-version]",
                  "generate-version '"+gv+"' is a numeric FHIR version code; use the canonical short form '"+canonicalTargetOrNull(gv)+"' instead. "
                  + "Numeric codes are accepted but yield non-canonical package identifiers/metadata and may not match upstream package names.",
                  ValidationMessage.IssueSeverity.WARNING).setMessageId(PublisherMessageIds.GENERATE_VERSION_NUMERIC_TOKEN));
            }
            pf.generateVersions.add(gv);
          }
          break;
        }
        case "conversion-version":
          conversionVersions.add(p.getValue());
          break;
        case "custom-resource":
          pf.customResourceFiles.add(p.getValue());
          break;
        case "additional-resource": {
          pf.additionalResourceFiles.add(p.getValue());
          try {
            StructureDefinition sd;
            try (FileInputStream in = ManagedFileAccess.inStream(Utilities.path(pf.rootDir, p.getValue()))) {
              sd = (StructureDefinition) new XmlParser(ModelContext.fullCoreContext()).parse(in);
            }
            if (sd.hasExtension(ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE)) {
              sd.getExtensionByUrl(ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE).setValue(new BooleanType(true));
            } else {
              sd.addExtension(ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE, new BooleanType(true));
            }
            pf.customResourceNames.add(sd.getType());
            additionalResources.add(sd);
            // have to hunt down and remove the special resources in the resources if Sushi added it
            pf.sourceIg.getDefinition().getResourceList().removeIf(igr ->
                    igr.hasReference() && igr.getReference().hasReference() && igr.getReference().getReference().startsWith("Bundle") && igr.getReference().getReference().contains("search-params"));
            pf.sourceIg.getDefinition().getResourceList().removeIf(igr ->
                    igr.hasReference() && igr.getReference().hasReference() && igr.getReference().getReference().equals("StructureDefinition/"+sd.getType()));
          } catch (Exception e) {
            throw new Error("Unable to parse additional resource definition "+p.getValue(), e);
          }
          break;
        }
        case "related-ig":
          relatedIGParams.add(p.getValue());
          break;
        case "suppressed-ids":
          for (String s1 : p.getValue().split("\\,"))
            pf.suppressedIds.add(s1);
          break;
        case "allow-extensible-warnings":
          allowExtensibleWarnings = p.getValue().equals("true");
          break;
        case "fhirpath-types-case-insensitive":
          // FHIRPath type names in is, as and ofType match FHIR types whatever their case (String is FHIR.string).
          // For IGs whose invariants were written for engines that did that: other FHIRPath engines don't
          pf.fhirPathTypesCaseInsensitive = "true".equals(p.getValue());
          if (pf.fhirPathTypesCaseInsensitive) {
            pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE,
                "ImplementationGuide.definition.parameter[fhirpath-types-case-insensitive]",
                "FHIRPath type names in is, as and ofType are case insensitive in this IG (fhirpath-types-case-insensitive). This is strongly discouraged: "
                + "other FHIRPath engines don't do this, so the invariants should use the right type names (FHIR.string, not String)",
                ValidationMessage.IssueSeverity.WARNING));
          }
          break;
        case "version-comparison":
          if (pf.comparisonVersions == null) {
            pf.comparisonVersions = new ArrayList<>();
          }
          if (!"n/a".equals(p.getValue()) && !pf.comparisonVersions.contains(p.getValue())) {
            pf.comparisonVersions.add(p.getValue());
          }
          break;
        case "version-comparison-master":
          pf.versionToAnnotate = p.getValue();
          if (pf.comparisonVersions == null) {
            pf.comparisonVersions = new ArrayList<>();
          }
          if (!"n/a".equals(p.getValue()) && !pf.comparisonVersions.contains(p.getValue())) {
            pf.comparisonVersions.add(p.getValue());
          }
          break;
        case "ipa-comparison":
          if (pf.ipaComparisons == null) {
            pf.ipaComparisons = new ArrayList<>();
          }
          if (!"n/a".equals(p.getValue())) {
            pf.ipaComparisons.add(p.getValue());
          }
          break;
        case "ips-comparison":
          if (pf.ipsComparisons == null) {
            pf.ipsComparisons = new ArrayList<>();
          }
          if (!"n/a".equals(p.getValue())) {
            pf.ipsComparisons.add(p.getValue());
          }
          break;
        case "validation":
          if (p.getValue().equals("check-must-support"))
            pf.hintAboutNonMustSupport = true;
          else if (p.getValue().equals("allow-any-extensions"))
            pf.anyExtensionsAllowed = true;
          else if (p.getValue().equals("check-aggregation"))
            pf.checkAggregation = true;
          else if (p.getValue().equals("no-broken-links"))
            pf.brokenLinksError = true;
          else if (p.getValue().equals("show-reference-messages"))
            pf.showReferenceMessages = true;
          else if (p.getValue().equals("no-experimental-content"))
            pf.noExperimentalContent = true;
          break;
        case "tabbed-snapshots":
          pf.tabbedSnapshots = p.getValue().equals("true");
          break;
        case "r4-exclusion":
          pf.r4Exclusions.add(p.getValue());
          break;
        case "r4b-exclusion":
          pf.r4bExclusions.add(p.getValue());
          break;
        case "r4-inclusion":
          pf.r4Inclusions.add(p.getValue());
          break;
        case "r4b-inclusion":
          pf.r4bInclusions.add(p.getValue());
          break;
        case "r5-inclusion":
          pf.r5Inclusions.add(p.getValue());
          break;
        case "display-warnings":
          pf.displayWarnings = "true".equals(p.getValue());
          break;
        case "produce-jekyll-data":
          pf.produceJekyllData = "true".equals(p.getValue());
          break;
        case "page-factory":
          dir = Utilities.path(pf.rootDir, "temp", "factory-pages", "factory"+ pf.pageFactories.size());
          checkInsideRoot(dir, "page factory");
          FileUtilities.createDirectory(dir);
          pf.pageFactories.add(new PageFactory(Utilities.path(pf.rootDir, p.getValue()), dir));
          pf.pagesDirs.add(dir);
          break;
        case "i18n-default-lang":
          pf.hasTranslations = true;
          pf.defaultTranslationLang = checkTranslationLang(pc, p.getValue());
          break;
        case "i18n-lang":
          pf.hasTranslations = true;
          pf.translationLangs.add(checkTranslationLang(pc, p.getValue()));
          break;
        case "translation-supplements":
        case "translation-sources":
          pf.hasTranslations = true;
          pf.translationSources.add(p.getValue());
          break;
        case "infer-resource-conformance":
          pf.inferResourceConformance = true;
          break;
        case "validation-duration-report-cutoff":
          pf.validationLogTime = Utilities.parseInt(p.getValue(), 0) * 1000;
          break;
        case "narrative-heading-level":
          pf.narrativeHeadingLevel = Utilities.parseInt(p.getValue(), -1);
          if (pf.narrativeHeadingLevel < 1 || pf.narrativeHeadingLevel > 6) {
            throw new FHIRException("Unknown value for 'narrative-heading-level' of '"+p.getValue()+"': it must be a heading level from 1 to 6");
          }
          break;
        case "page-heading-level":
          pf.pageHeadingLevel = Utilities.parseInt(p.getValue(), -1);
          if (pf.pageHeadingLevel < 1 || pf.pageHeadingLevel > 6) {
            throw new FHIRException("Unknown value for 'page-heading-level' of '"+p.getValue()+"': it must be a heading level from 1 to 6");
          }
          break;
        case "instance-hyperlinks":
          pf.instanceHyperlinks = PublisherUtils.InstanceHyperlinksMode.fromCode(p.getValue());
          break;
        case "accessibility-checks":
          if (!Utilities.existsInList(p.getValue(), "true", "false")) {
            throw new FHIRException("Unknown value for 'accessibility-checks' of '"+p.getValue()+"': it must be true or false");
          }
          pf.accessibilityChecks = "true".equals(p.getValue());
          break;
        case "viewDefinition":
          pf.viewDefinitions.add(p.getValue());
          break;
        case "test-data-factories":
          pf.testDataFactories.add(p.getValue());
          break;
        case "incubator-ig":
          registerIncubatorIG(p.getValue(), incubatorPackages);
          break;
        case "fixed-value-format":
          pf.fixedFormat = RenderingContext.FixedValueFormat.fromCode(p.getValue());
          break;
        case "no-cibuild-issues":
          noCIBuildIssues = "true".equals(p.getValue());
          break;
        case "logged-when-scanning":
          if ("false".equals(p.getValue())) {
            pf.fetcher.setReport(false);
          } else if ("stack".equals(p.getValue())) {
            pf.fetcher.setReport(true);
            pf.fetcher.setDebug(true);
          }  else {
            pf.fetcher.setReport(true);
          }
          break;
        case "auto-oid-root":
          pf.oidRoot = p.getValue();
          if (!OIDUtilities.isValidOID(pf.oidRoot)) {
            throw new Error("Invalid oid found in assign-missing-oids-root: "+ pf.oidRoot);
          }
          pf.oidIni = new IniFile(oidIniLocation());
          if (!pf.oidIni.hasSection("Documentation")) {
            pf.oidIni.setStringProperty("Documentation", "information1", "This file stores the OID assignments for resources defined in this IG.", null);
            pf.oidIni.setStringProperty("Documentation", "information2", "It must be added to git and committed when resources are added or their id is changed", null);
            pf.oidIni.setStringProperty("Documentation", "information3", "You should not generally need to edit this file, but if you do:", null);
            pf.oidIni.setStringProperty("Documentation", "information4", " (a) you can change the id of a resource (left side) if you change it's actual id in your source, to maintain OID consistency", null);
            pf.oidIni.setStringProperty("Documentation", "information5", " (b) you can change the oid of the resource to an OID you assign manually. If you really know what you're doing with OIDs", null);
            pf.oidIni.setStringProperty("Documentation", "information6", "There is never a reason to edit anything else", null);
            pf.oidIni.save();
          }
          if (!hasOid(pf.sourceIg.getIdentifierList())) {
            pf.sourceIg.getIdentifierList().add(new Identifier().setSystem("urn:ietf:rfc:3986").setValue("urn:oid:"+ pf.oidRoot));
          }
          break;
        case "resource-language-policy":
          pf.langPolicy = ValidationPresenter.LanguagePopulationPolicy.fromCode(p.getValue());
          if (pf.langPolicy == null) {
            throw new Error("resource-language-policy value of '"+p.getValue()+"' not understood");
          }
          break;
        case "profile-test-cases":
          pf.profileTestCases.add(p.getValue());
          break;
        case "pin-canonicals":
          switch (p.getValue()) {
            case "pin-none":
              pf.pinningPolicy = PublisherUtils.PinningPolicy.NO_ACTION;
              break;
            case "pin-all":
              pf.pinningPolicy = PublisherUtils.PinningPolicy.FIX;
              break;
            case "pin-multiples":
              pf.pinningPolicy = PublisherUtils.PinningPolicy.WHEN_MULTIPLE_CHOICES;
              break;
            default:
              throw new FHIRException("Unknown value for 'pin-canonicals' of '"+p.getValue()+"'");
          }
          break;
        case "pin-manifest":
          pf.pinDest = p.getValue();
          break;
        case "generate-uml":
          pf.generateUml = PublisherUtils.UMLGenerationMode.fromCode(p.getValue());
          break;
        case "no-xig-link":
          pf.noXigLink = "true".equals(p.getValue());
          break;
        case "suppress-draft-warnings-for-package":
          // draft resources from this package aren't reported as draft: there's nothing an editor can do about them
          pf.suppressedDraftPackages.add(p.getValue());
          break;
        case "suppress-mappings":
          if ("*".equals(p.getValue())) {
            pf.suppressedMappings.addAll(Utilities.strings("http://hl7.org/fhir/fivews", "http://hl7.org/fhir/workflow", "http://hl7.org/fhir/interface", "http://hl7.org/v2",
                    // "http://loinc.org",  "http://snomed.org/attributebinding", "http://snomed.info/conceptdomain",
                    "http://hl7.org/v3/cda", "http://hl7.org/v3", "http://ncpdp.org/SCRIPT10_6",
                    "https://dicomstandard.org/current", "http://w3.org/vcard", "https://profiles.ihe.net/ITI/TF/Volume3", "http://www.w3.org/ns/prov",
                    "http://ietf.org/rfc/2445", "http://www.omg.org/spec/ServD/1.0/", "http://metadata-standards.org/11179/", "http://ihe.net/data-element-exchange",
                    "http://openehr.org", "http://siframework.org/ihe-sdc-profile", "http://siframework.org/cqf", "http://www.cdisc.org/define-xml",
                    "http://www.cda-adc.ca/en/services/cdanet/", "http://www.pharmacists.ca/", "http://www.healthit.gov/quality-data-model",
                    "http://hl7.org/orim", "http://hl7.org/fhir/w5", "http://hl7.org/fhir/logical", "http://hl7.org/qidam", "http://hl7.org/fhir/object-implementation",
                    "http://github.com/MDMI/ReferentIndexContent", "http://hl7.org/fhir/rr", "http://www.hl7.org/v3/PORX_RM020070UV",
                    "https://bridgmodel.nci.nih.gov", "https://www.iso.org/obp/ui/#iso:std:iso:11615", "https://www.isbt128.org/uri/","http://nema.org/dicom",
                    "https://www.iso.org/obp/ui/#iso:std:iso:11238", "urn:iso:std:iso:11073:10201", "urn:iso:std:iso:11073:10207", "urn:iso:std:iso:11073:20701"));
          } else {
            pf.suppressedMappings.add(p.getValue());
          }
          break;
        case "no-expansions-files":
          pf.savingExpansions = false;
          break;
        case "no-ig-database":
          pf.generatingDatabase = false;
          break;
        case "language-translations-mode":
          keepTranslationsWhenTranslating = "preserve".equals(p.getValue());
          break;
        case "lang-pack":
        case "lang-pack-global":
          applyLanguagePackParameter(pc, p.getValue());
          break;
        case "wcag-conformant":
          pf.setWcagConformant("true".equals(p.getValue()));
          break;
        case "excludettl":
          pf.excludeTtl = "true".equals(p.getValue());
          break;
        case "signatures-using-r6-method":
          pf.setSignatureAsR6("true".equals(p.getValue()));
          if (VersionUtilities.isR6Plus(pf.version) && !pf.isSignatureAsR6()) {
            throw new Error("Cannot set signatures-using-r6-method to false with version "+pf.version);
          }
          break;
        case "signatures-jades":
          // sign as Josh Mandel's JAdES proposal has it (for discussion): see PublisherSigner.jades
          pf.setSignatureJades("true".equals(p.getValue()));
          break;
        case "signatures-agent-who":
          // true: the signer's who is derived from the certificate; false: left as the IG has it;
          // anything else: the agent's who (a reference if it looks like one, otherwise a display)
          pf.setSignatureAgentWho(p.getValue());
          break;
        default:
          if (pc.startsWith("wantGen-")) {
            String code = pc.substring(8);
            pf.wantGenParams.put(code, Boolean.valueOf(p.getValue().equals("true")));
          } else if (!pf.template.isParameter(pc)) {
            pf.unknownParams.add(pc+"="+p.getValue());
          }
      }
      count++;
    }

    if (pf.langPolicy == ValidationPresenter.LanguagePopulationPolicy.IG || pf.langPolicy == ValidationPresenter.LanguagePopulationPolicy.ALL) {
      if (pf.sourceIg.hasJurisdiction()) {
        Locale localeFromRegion = ResourceUtilities.getLocale(pf.sourceIg);
        if (localeFromRegion != null) {
          pf.sourceIg.setLanguage(localeFromRegion.toLanguageTag());
        } else {
          throw new Error("Unable to determine locale from jurisdiction (as requested by policy)");
        }
      } else {
        pf.sourceIg.setLanguage("en");
      }
    }
    if (ini.hasProperty("IG", "jekyll-timeout")) { //todo: consider adding this to ImplementationGuideDefinitionParameterComponent
      pf.jekyllTimeout = jekyllTimeout(ini.getLongProperty("IG", "jekyll-timeout") * 1000, settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD);
      if (pf.jekyllTimeout < ini.getLongProperty("IG", "jekyll-timeout") * 1000) {
        log("jekyll-timeout in ig.ini is "+ini.getLongProperty("IG", "jekyll-timeout")+" seconds, but the ci-build allows Jekyll at most "+(MAX_CI_JEKYLL_TIMEOUT/1000)+" seconds");
      }
    }

    // before either is cleared or written to
    if (settings.getMode() != PublisherUtils.IGBuildMode.WEBSERVER) {
      checkInsideRoot(pf.tempDir, "temp");
      checkInsideRoot(pf.outputDir, "output");
    }
    if (!settings.isRapidoMode()) {
      // Every build other than Rapido starts with an empty pages folder (pf.tempDir - temp/pages with the HL7
      // templates). Nothing a build writes there is reused by the next one, and Jekyll renders whatever it finds
      // there, so a page or include left behind by an earlier build (an older template, a page since removed) would
      // otherwise be published again. The rest of temp (qa, diagrams) is kept.
      // (Rapido hashes the template, and clears the temp folder itself when it changes, and removes what files no
      // longer write: clearing it here would throw away what Rapido reuses)
      if (ManagedFileAccess.file(pf.tempDir).getCanonicalPath().equals(ManagedFileAccess.file(Utilities.path(pf.rootDir, "temp")).getCanonicalPath())) {
        PublisherUtils.clearFolder(pf.tempDir, "qa", "diagrams");
      } else {
        PublisherUtils.clearFolder(pf.tempDir);
      }
    } else {
      File fTempDir = ManagedFileAccess.file(pf.tempDir);
      if (fTempDir.exists()) {
        {
          for (File ff : fTempDir.listFiles()) {
            if (ff.getName().startsWith("comparison-")) {
              if (Files.isSymbolicLink(ff.toPath())) {
                // the link, not what it links to
                ff.delete();
              } else if (ff.isDirectory()) {
                PublisherUtils.clearFolder(ff.getAbsolutePath());
                ff.delete();
              }
            }
          }
        }
      }
    }

    for (String s : liquid0) {
      pf.templateProvider.load(Utilities.path(pf.rootDir, s));
    }
    for (String s : liquid1) {
      pf.templateProvider.load(Utilities.path(pf.rootDir, s));
    }
    for (String s : liquid2) {
      pf.templateProvider.load(Utilities.path(pf.rootDir, s));
    }

    // ok process the paths
    if (pf.resourceDirs.isEmpty())
      pf.resourceDirs.add(Utilities.path(pf.rootDir, "resources"));
    if (pf.pagesDirs.isEmpty())
      pf.pagesDirs.add(Utilities.path(pf.rootDir, "pages"));
    // otherwise the IG's own txCache folder (or its path-tx-cache), set when the IG's parameters were read
    if (settings.getMode() == PublisherUtils.IGBuildMode.WEBSERVER)
      pf.vsCache = Utilities.path(System.getProperty("java.io.tmpdir"), "fhircache");

    logDebugMessage(LogCategory.INIT, "Check folders");
    List<String> extraDirs = new ArrayList<String>();
    for (String s : pf.resourceDirs) {
      if (s.endsWith(File.separator+"*")) {
        logDebugMessage(LogCategory.INIT, "Scan Source: "+s);
        scanDirectories(FileUtilities.getDirectoryForFile(s), extraDirs);

      }
    }
    pf.resourceDirs.addAll(extraDirs);

    List<String> missingDirs = new ArrayList<String>();
    for (String s : pf.resourceDirs) {
      logDebugMessage(LogCategory.INIT, "Source: "+s);
      if (s.endsWith(File.separator+"*")) {
        // a folder/* entry was scanned for its sub-folders (above): it isn't a folder itself, and on Windows, where *
        // can't be in a name, asking file access about it fails
        missingDirs.add(s);
        continue;
      }
      if (!checkDir(s, true))
        missingDirs.add(s);
    }
    pf.resourceDirs.removeAll(missingDirs);
    pf.template.processTemplateTranslations(pf.defaultTranslationLang, pf.translationLangs);

    missingDirs.clear();
    for (String s : pf.pagesDirs) {
      logDebugMessage(LogCategory.INIT, "Pages: "+s);
      if (!checkDir(s, true))
        missingDirs.add(s);
    }
    pf.pagesDirs.removeAll(missingDirs);
    checkPageResourceDirOverlap();
    checkPagePreProcessDirOverlap();
    checkFoldersInsideRoot();

    logDebugMessage(LogCategory.INIT, "Output: "+ pf.outputDir);
    forceDir(pf.outputDir);
    setUpWatchOutput();
    PublisherUtils.clearFolder(pf.outputDir);
    if (pf.qaDir != null) {
      logDebugMessage(LogCategory.INIT, "QA Dir: "+ pf.qaDir);
      forceDir(pf.qaDir);
    }
    pf.makeQA = settings.getMode() == PublisherUtils.IGBuildMode.WEBSERVER ? false : pf.qaDir != null;

    if (Utilities.existsInList(pf.version.substring(0,  3), "1.0", "1.4", "1.6", "3.0"))
      pf.markdownEngine = new MarkDownProcessor(MarkDownProcessor.Dialect.DARING_FIREBALL);
    else
      pf.markdownEngine = new MarkDownProcessor(MarkDownProcessor.Dialect.COMMON_MARK);


    // initializing the tx sub-system
    FileUtilities.createDirectory(pf.vsCache);
    if (settings.getCacheOption() == PublisherUtils.CacheOption.CLEAR_ALL) {
      log("Terminology Cache is at "+ pf.vsCache +". Clearing now");
      PublisherUtils.clearFolder(pf.vsCache);
    } else if (settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD) {
      log("Terminology Cache is at "+ pf.vsCache +". Trimming now");
      PublisherUtils.clearFolder(pf.vsCache, "snomed.cache", "loinc.cache", "ucum.cache");
    } else if (settings.getCacheOption() == PublisherUtils.CacheOption.CLEAR_ERRORS) {
      log("Terminology Cache is at "+ pf.vsCache +". Clearing Errors now");
      logDebugMessage(LogCategory.INIT, "Deleted "+Integer.toString(clearErrors(pf.vsCache))+" files");
    } else {
      log("Terminology Cache is at "+ pf.vsCache +". "+Integer.toString(FileUtilities.countFilesInDirectory(pf.vsCache))+" files in cache");
    }
    if (!ManagedFileAccess.file(pf.vsCache).exists())
      throw new Exception("Unable to access or create the cache directory at "+ pf.vsCache);
    logDebugMessage(LogCategory.INIT, "Load Terminology Cache from "+ pf.vsCache);


    // loading the specifications
    pf.context = loadCorePackage();
    pf.context.setProgress(true);
    pf.context.setLogger(pf.logger);
    pf.context.setAllowLoadingDuplicates(true);
    pf.context.setExpandCodesLimit(1000);
    pf.context.setExpansionParameters(makeExpProfile());
    pf.context.getTxClientManager().setUsage("publication");
    for (PageFactory pf : pf.pageFactories) {
      pf.setContext(this.pf.context);
    }
    pf.dr = new DataRenderer(pf.context, pf.rendererFactory);
    for (String s : conversionVersions) {
      loadConversionVersion(s);
    }
    pf.langUtils = new LanguageUtils(pf.context);
    pf.langUtils.setKeepTranslationsWhenTranslating(keepTranslationsWhenTranslating);
    pf.txLog = FileUtilities.createTempFile("fhir-ig-", ".html").getAbsolutePath();
    System.out.println("Running Terminology Log: "+ pf.txLog);
    if (settings.getMode() != PublisherUtils.IGBuildMode.WEBSERVER) {
      if (settings.getTxServer() == null || !settings.getTxServer().contains(":")) {
        log("WARNING: Running without terminology server - terminology content will likely not publish correctly");
        pf.context.setCanRunWithoutTerminology(true);
        pf.txLog = null;
      } else {
        log("Connect to Terminology Server at "+ settings.getTxServer()+(settings.getEcosystem() == null ? " (no ecosystem)" : " (ecosystem: "+settings.getEcosystem()+")"));
        // an IG that may send code systems the server supports itself (igs-with-special-codesystems.json) sends it a token
        String specialCodeSystems = SpecialCodeSystemsAccess.apply(pf.sourceIg != null || pf.publishedIg != null ? pf.packageId() : pf.npmName, settings.getTxServer());
        if (specialCodeSystems != null) {
          log(specialCodeSystems);
        }
        pf.context.connectToTSServer(txClientFactory(), settings.getTxServer(), "fhir/publisher", pf.txLog, settings.getEcosystem());
      }
    } else {
      pf.context.connectToTSServer(txClientFactory(), pf.webTxServer.getAddress(), "fhir/publisher", pf.txLog, settings.getEcosystem());
    }
    if (expParams != null) {
      /* This call to uncheckedPath is allowed here because the path is used to
         load an existing resource, and is not persisted in the loadFile method.
       */
      pf.context.setExpansionParameters(new ExpansionParameterUtilities(pf.context).reviewVersions((Parameters) VersionConvertorFactory_40_N.convertResource(FormatUtilities.loadFile(Utilities.uncheckedPath(FileUtilities.getDirectoryForFile(pf.igName), expParams)))));
    } else if (!expParamMap.isEmpty()) {
      pf.context.setExpansionParameters(new Parameters());
    }
    for (String n : expParamMap.values()) {
      pf.context.getExpansionParameters().addParameter(n, expParamMap.get(n));
    }

    if (!pf.sourceIg.hasUrl()) {
      throw new FHIRException("Unable to publish an IG without a URL");
    }
    pf.xver = XVerExtensionManagerFactory.createExtensionManager(pf.context);
    settings.setNewMultiLangTemplateFormat(pf.template.config().asBoolean("multilanguage-format"));
    loadPubPack();
    pf.igpkp = new IGKnowledgeProvider(pf.context, checkAppendSlash(pf.specPath), determineCanonical(pf.sourceIg.getUrl(), "ImplementationGuide.url"), pf.template.config(), pf.errors,
            VersionUtilities.isR2Ver(pf.version), pf.template, pf.listedURLExemptions, pf.altCanonical, pf.fileList, pf.module, pf.xver);
    if (pf.autoLoad) {
      pf.igpkp.setAutoPath(true);
    }
    pf.fetcher.setPkp(pf.igpkp);
    pf.fetcher.setContext(pf.context);
    pf.template.loadSummaryRows(pf.igpkp.summaryRows());

    boolean multiVersion = !pf.generateVersions.isEmpty();
    // In a multi-version build, decide "is this family already supplied?" from the entries applicable
    // to the base FHIR version, not the raw list - a dependency scoped to another version must not
    // suppress this package's auto-add. Capture raw-list family presence up front (before the
    // extensions/UTG auto-adds mutate pf.sourceIg.getDependsOn() in place) for the INFORMATION check.
    List<ImplementationGuide.ImplementationGuideDependsOnComponent> guardDeps = autoDepGuardView(pf.sourceIg.getDependsOnList(), canonicalTarget(pf.version), multiVersion);
    boolean rawHadExt = dependsOnExtensions(pf.sourceIg.getDependsOnList());
    boolean rawHadUTG = dependsOnUTG(pf.sourceIg.getDependsOnList());
    boolean rawHadTooling = dependsOnTooling(pf.sourceIg.getDependsOnList());

    if (VersionUtilities.isR4Plus(pf.version) && !dependsOnExtensions(guardDeps) && !isExemptFromExtensions()) {
      ImplementationGuide.ImplementationGuideDependsOnComponent dep = new ImplementationGuide.ImplementationGuideDependsOnComponent();
      dep.setUserData(UserDataNames.pub_no_load_deps, "true");
      dep.setId("hl7ext");
      dep.setPackageId(getExtensionsPackageName());
      dep.setUri("http://hl7.org/fhir/extensions/ImplementationGuide/hl7.fhir.uv.extensions");
      dep.setVersion(pf.pcm.getLatestVersion(dep.getPackageId(), true));
      dep.addExtension(ExtensionDefinitions.EXT_IGDEP_COMMENT, new MarkdownType(AUTO_DEP_COMMENT_EXTENSIONS));
      if (pf.packageId().contains("hl7.terminology")) {
        dep.addExtension(ExtensionDefinitions.EXT_IGDEP_NO_SAVE, new BooleanType(true));
      }
      pf.sourceIg.getDependsOnList().add(0, dep);
      if (multiVersion && rawHadExt) {
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INFORMATIONAL, "ImplementationGuide.dependsOn",
                "The HL7 Extension Pack ("+dep.getPackageId()+") was automatically added for the "+pf.version+" package: the declared dependency on the HL7 Extension Pack is scoped to other FHIR versions only", ValidationMessage.IssueSeverity.INFORMATION));
      }
    }
    if (!dependsOnUTG(guardDeps) && !pf.packageId().contains("hl7.terminology")) {
      ImplementationGuide.ImplementationGuideDependsOnComponent dep = new ImplementationGuide.ImplementationGuideDependsOnComponent();
      dep.setUserData(UserDataNames.pub_no_load_deps, "true");
      dep.setId("hl7tx");
      dep.setPackageId(getUTGPackageName());
      dep.setUri("http://terminology.hl7.org/ImplementationGuide/hl7.terminology");
      dep.setVersion(pf.pcm.getLatestVersion(dep.getPackageId(), true));
      dep.addExtension(ExtensionDefinitions.EXT_IGDEP_COMMENT, new MarkdownType(AUTO_DEP_COMMENT_UTG));
      pf.sourceIg.getDependsOnList().add(0, dep);
      if (multiVersion && rawHadUTG) {
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INFORMATIONAL, "ImplementationGuide.dependsOn",
                "HL7 Terminology ("+dep.getPackageId()+") was automatically added for the "+pf.version+" package: the declared dependency on HL7 Terminology is scoped to other FHIR versions only", ValidationMessage.IssueSeverity.INFORMATION));
      }
    }
    if (!pf.packageId().contains("hl7.fhir.uv.tools") && !dependsOnTooling(guardDeps)) {
      String toolingPackageName = getToolingPackageName();
      String toolingPackageId = toolingPackageName +"#"+TOOLING_IG_CURRENT_RELEASE;
      boolean toolsExists = false;
      for (Extension ext : pf.sourceIg.getExtensionsByUrl(ExtensionConstants.EXT_IGINTERNAL_DEPENDENCY)) {
        String pid = ext.getValue().primitiveValue();
        if (pid != null && (pid.equals(toolingPackageName) || pid.startsWith(toolingPackageName+"#"))) {
          toolsExists = true;
          ext.setValue(new CodeType(toolingPackageId));
        }
      }
      if (!toolsExists) {
        pf.sourceIg.getDefinition().addExtension(ExtensionConstants.EXT_IGINTERNAL_DEPENDENCY, new CodeType(toolingPackageId));
      }
      if (multiVersion && rawHadTooling) {
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INFORMATIONAL, "ImplementationGuide.dependsOn",
                "HL7 FHIR Tooling ("+toolingPackageName+") was automatically added for the "+pf.version+" package: the declared dependency on HL7 FHIR Tooling is scoped to other FHIR versions only", ValidationMessage.IssueSeverity.INFORMATION));
      }
    }

    TrustedScripts.setJekyllSource(pf.tempDir);
    pf.inspector = new HTMLInspector(pf.context, pf.outputDir, pf.specMaps, pf.linkSpecMaps, this, pf.igpkp.getCanonical(), pf.packageId(), pf.sourceIg.getVersion(),
            pf.trackedFragments, pf.fileList, pf.module,
            settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD || settings.getMode() == PublisherUtils.IGBuildMode.WEBSERVER, settings.isTrackFragments() ? pf.fragmentUses : null,
            pf.relatedIGs, noCIBuildIssues, allLangs(), pf.rendererFactory);
    pf.inspector.setThreads(settings.getThreads());
    pf.inspector.getManual().add("full-ig.zip");
    if (pf.historyPage != null) {
      pf.inspector.getManual().add(pf.historyPage);
      pf.inspector.getManual().add(Utilities.pathURL(pf.igpkp.getCanonical(), pf.historyPage));
    }
    pf.inspector.getManual().add("qa.html");
    pf.inspector.getManual().add("qa-tx.html");
    pf.inspector.getManual().add("qa-ipreview.html");
    pf.inspector.setExemptHtmlPatterns(pf.getExemptHtmlPatterns());
    // a build for publication is as strict about active content as the ci-build, unless the publisher's own policy
    // says otherwise (-publish-allow-active-content)
    pf.inspector.setPublishing((settings.isPublishing() || settings.isPublicationProcess()) && !settings.isPublishAllowActiveContent());
    pf.inspector.setPageHeadingLevel(pf.pageHeadingLevel);
    pf.inspector.setAccessibilityChecks(pf.accessibilityChecks);
    // the in-page accessibility check panel is for authors looking at their own local build: never on the
    // ci-build, the web server, or a publication build
    // (a normal local build has no mode set at all - null means manual, as elsewhere in the publisher)
    pf.inspector.setAccessibilityPanel(pf.accessibilityChecks && (settings.getMode() == null || settings.getMode() == PublisherUtils.IGBuildMode.MANUAL));
    pf.inspector.setPcm(pf.pcm);

    for (String name : pf.customResourceNames) {
      // if it's already defined (transition from R6) we scrub the existing definition
      StructureDefinition sd = pf.context.fetchResource(StructureDefinition.class, "http://hl7.org/fhir/StructureDefinition/" + name);
      if (sd != null) {
        pf.context.dropResource(sd.fhirType(), sd.getId());
      }
    }
    checkAdditionalResourceVersions();
    for (StructureDefinition t : additionalResources) {
      pf.context.cacheResource(t);
    }

    int i = 0;
    validateDependencyVersionTokens(pf.sourceIg, pf.errors);
    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : pf.sourceIg.getDependsOnList()) {
      if (isDepApplicableForVersion(dep, canonicalTarget(pf.version))) {
        // Load the base-target *effective* dependency (author EXT_IG_DEP_VERSION packageId/version
        // overrides applied) on a copy, so the build resolves the same package the base manifest,
        // dependency table, and publication check declare - without mutating the shared source IG.
        ImplementationGuide.ImplementationGuideDependsOnComponent effective = dep.copy(Base.COPY_DATA);
        applyEffectiveOverride(effective, pf.version, pf.version);
        loadIg(effective, i, !dep.hasUserData(UserDataNames.pub_no_load_deps), false);
      }
      i++;
    }
    if (!pf.packageId().contains("hl7.fhir.uv.tools") && !dependsOnTooling(guardDeps)) {
      loadIg("igtools", getToolingPackageName(), TOOLING_IG_CURRENT_RELEASE, "http://hl7.org/fhir/tools/ImplementationGuide/hl7.fhir.uv.tools", i, false, true);
    }
    for (Extension ig : pf.sourceIg.getDefinition().getExtensionsByUrl(ExtensionConstants.EXT_IGINTERNAL_DEPENDENCY)) {
      String pid = ig.getValue().primitiveValue();
      if (!pid.contains("hl7.fhir.uv.tools") && pid.contains("#")) {
        loadIg("igtools", pid.substring(0, pid.indexOf("#")), pid.substring(pid.indexOf("#")+1), null, i, true, true);
      }
    }

    // we're also going to look for packages that can be referred to but aren't dependencies
    for (Extension ext : pf.sourceIg.getDefinition().getExtensionsByUrl("http://hl7.org/fhir/tools/StructureDefinition/ig-link-dependency")) {
      loadLinkIg(ext.getValue().primitiveValue());
    }

    for (String s : relatedIGParams) {
      loadRelatedIg(s);
    }

    for (String s : incubatorPackages) {
      loadIncubatorPackage(s);
    }

    if (!VersionUtilities.isR5Plus(pf.context.getFHIRVersion())) {
      System.out.println("Load R5 Specials");
      R5ExtensionsLoader r5e = new R5ExtensionsLoader(pf.pcm, pf.context);
      r5e.load();
      r5e.loadR5SpecialTypes(SpecialTypeHandler.specialTypes(pf.context.getFHIRVersion()));
    }
    //    SpecMapManager smm = new SpecMapManager(r5e.getMap(), r5e.getPckCore().fhirVersion());
    //    smm.setName(r5e.getPckCore().name());
    //    smm.setBase("http://build.fhir.org");
    //    smm.setBase2("http://build.fhir.org/");
    //    specMaps.add(smm);
    //    smm = new SpecMapManager(r5e.getMap(), r5e.getPckExt().fhirVersion());
    //    smm.setName(r5e.getPckExt().name());
    //    smm.setBase("http://build.fhir.org/ig/HL7/fhir-extensions");
    //    smm.setBase2("http://build.fhir.org/ig/HL7/fhir-extensions");
    //    specMaps.add(smm);
    //    System.out.println(" - " + r5e.getCount() + " resources (" + tt.milestone() + ")");

    // set up validator;
    IGPublisherHostServices hs = new IGPublisherHostServices(pf.igpkp, pf.fileList, pf.context, new DateTimeType(pf.getExecTime()), new DateType(pf.getExecTime()), new StringType(pf.igpkp.specPath()));
    hs.registerFunction(new GlobalObject.GlobalObjectRandomFunction());
    hs.registerFunction(new BaseTableWrapper.TableColumnFunction());
    hs.registerFunction(new BaseTableWrapper.TableDateColumnFunction());
    hs.registerFunction(new TestDataFactory.CellLookupFunction());
    hs.registerFunction(new TestDataFactory.TableLookupFunction());
    hs.registerFunction(new TerminologyFunctions.ExpandFunction());
    hs.registerFunction(new TerminologyFunctions.ValidateVSFunction());
    hs.registerFunction(new TerminologyFunctions.TranslateFunction());

    pf.validatorSettings = new ValidatorSettings();
    pf.validatorSession = new ValidatorSession(pf.validatorSettings);
    pf.validator = new InstanceValidator(pf.context, hs, pf.context.getXVer()); // todo: host services for reference resolution....
    pf.validatorSettings.setAllowXsiLocation(true);
    // every resource that depends on a deprecated (etc) definition is told so, not just the first one to be validated:
    // what's said about a resource doesn't depend on the order (or, with -threads, the timing) of the validation
    pf.validatorSettings.setStatusWarningsOncePerSession(false);
    pf.validatorSettings.setNoBindingMsgSuppressed(true);
    pf.validatorSettings.setNoExtensibleWarnings(!allowExtensibleWarnings);
    pf.validatorSettings.setHintAboutNonMustSupport(pf.hintAboutNonMustSupport);
    pf.validatorSettings.setAnyExtensionsAllowed(pf.anyExtensionsAllowed);
    pf.validatorSettings.setAllowExamplesInReferences(true);
    pf.validatorSettings.setCrumbTrails(true);
    pf.validatorSettings.setWantCheckSnapshotUnchanged(true);
    pf.validatorSettings.setForPublication(true);
    pf.validatorSettings.setEnforceAggregationOutsideBundles(false);
    // the proposal to leave patient comments out of what a signature signs is being tested at the signatures
    // connectathon. This will be revisited once the connectathon is over
    pf.validatorSettings.setSignaturesIgnorePatientComments(true);
    pf.validatorSettings.setDisplayWarningMode(pf.displayWarnings);

    pf.pvalidator = new ProfileValidator(pf.context, pf.context.getXVer());
    pf.csvalidator = new CodeSystemValidator(pf.context, pf.context.getXVer());
    pf.pvalidator.setCheckAggregation(pf.checkAggregation);
    pf.validatorSettings.setShowMessagesFromReferences(pf.showReferenceMessages);
    pf.validatorSettings.getExtensionDomains().addAll(extensionDomains);
    pf.validatorSettings.setNoExperimentalContent(pf.noExperimentalContent);
    pf.validatorSettings.getSuppressedDraftPackages().addAll(pf.suppressedDraftPackages);
    pf.validatorSettings.setFhirPathTypesCaseInsensitive(pf.fhirPathTypesCaseInsensitive);
    pf.validatorSettings.getExtensionDomains().add(ExtensionDefinitions.EXT_PRIVATE_BASE);
    pf.validationFetcher = new ValidationServices(pf.context, pf.igpkp, pf.sourceIg, pf.fileList, pf.npmList, pf.bundleReferencesResolve, pf.specMaps, pf.linkSpecMaps, pf.module, allLangs());
    pf.validator.setFetcher(pf.validationFetcher);
    pf.validator.setPolicyAdvisor(pf.validationFetcher);

    if (!pf.generateVersions.isEmpty()) {
      Collections.sort(pf.generateVersions);
      pf.validatorSettings.setMinVersion(VersionUtilities.getMajMin(pf.generateVersions.get(0)));
      pf.validatorSettings.setMaxVersion(VersionUtilities.getMajMin(pf.generateVersions.get(pf.generateVersions.size()-1)));
    }

    pf.otherFilesStartup.add(Utilities.path(pf.tempDir, "_data"));
    pf.otherFilesStartup.add(Utilities.path(pf.tempDir, "_data", "fhir.json"));
    pf.otherFilesStartup.add(Utilities.path(pf.tempDir, "_data", "structuredefinitions.json"));
    pf.otherFilesStartup.add(Utilities.path(pf.tempDir, "_data", "questionnaires.json"));
    pf.otherFilesStartup.add(Utilities.path(pf.tempDir, "_data", "pages.json"));
    pf.otherFilesStartup.add(Utilities.path(pf.tempDir, "_includes"));

    if (pf.sourceIg.hasLicense())
      pf.license = pf.sourceIg.getLicense().toCode();
    pf.npmName = pf.packageId();
    if (Utilities.noString(pf.npmName)) {
      throw new Error("No packageId provided in the implementation guide resource - cannot build this IG");
    }
    pf.appendTrailingSlashInDataFile = true;
    pf.includeHeadings = pf.template.getIncludeHeadings();
    pf.doTransforms = pf.template.getDoTransforms();
    pf.template.getExtraTemplates(pf.extraTemplates);

    for (Extension e : pf.sourceIg.getExtensionsByUrl(ExtensionDefinitions.EXT_IGP_SPREADSHEET)) {
      pf.spreadsheets.add(e.getValue().primitiveValue());
    }
    ExtensionUtilities.removeExtension(pf.sourceIg, ExtensionDefinitions.EXT_IGP_SPREADSHEET);
    checkNoSpreadsheets(pf.spreadsheets);

    for (Extension e : pf.sourceIg.getExtensionsByUrl(ExtensionDefinitions.EXT_IGP_MAPPING_CSV)) {
      pf.mappings.add(e.getValue().primitiveValue());
    }
    for (Extension e : pf.sourceIg.getDefinition().getExtensionsByUrl(ExtensionDefinitions.EXT_IGP_BUNDLE)) {
      pf.bundles.add(e.getValue().primitiveValue());
    }
    if (settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD)
      pf.extensionTracker.setoptIn(true);
    else if (pf.npmName.contains("hl7.") || pf.npmName.contains("argonaut.") || pf.npmName.contains("ihe."))
      pf.extensionTracker.setoptIn(true);
    else if (useStatsOptOut != null)
      pf.extensionTracker.setoptIn(!useStatsOptOut);
    else
      pf.extensionTracker.setoptIn(!ini.getBooleanProperty("IG", "usage-stats-opt-out"));

    log("Initialization complete");
  }

  /**
   * In the extensions pack, new extensions must follow the standard naming pattern (FHIR-43753)
   */
  private void checkExtensionNaming(FetchedFile f, CanonicalResource bc) {
    if (bc instanceof StructureDefinition && ExtensionNamingChecker.EXTENSIONS_PACKAGE_ID.equals(pf.packageId())) {
      StructureDefinition sd = (StructureDefinition) bc;
      if ("Extension".equals(sd.getType()) && sd.getDerivation() == StructureDefinition.TypeDerivationRule.CONSTRAINT) {
        String msg = new ExtensionNamingChecker(pf.context).check(sd);
        if (msg != null) {
          f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, "StructureDefinition.id", msg, ValidationMessage.IssueSeverity.WARNING));
        }
      }
    }
  }

  private boolean isExemptFromExtensions() {
    return pf.packageId().contains("hl7.fhir.uv.extensions") ;
  }

  private DataSetInformation loadDataset(String t) throws IOException {
    DataSetInformation dsi = new DataSetInformation(org.hl7.fhir.utilities.json.parser.JsonParser.parseObjectFromFile(t));
    dsi.load(pf.rootDir);
    return dsi;
  }

  /**
   * In watch mode the output folder isn't emptied: the build writes to a staging folder in temp, and when it succeeds
   * what changed is moved into the output folder, so the pages there can be browsed while a rebuild runs
   */
  void setUpWatchOutput() throws Exception {
    String staging = Utilities.path(pf.tempDir, WATCH_OUTPUT_STAGING);
    if (settings.isWatchMode() && !nested(staging, pf.outputDir)) {
      pf.watchOutputDir = pf.outputDir;
      pf.outputDir = staging;
      logDebugMessage(LogCategory.INIT, "Staging: "+ pf.outputDir);
      forceDir(pf.outputDir);
      if (pf.qaDir != null) {
        // or the sync would delete it
        pf.qaDir = Publisher.stagedPath(pf.qaDir, pf.watchOutputDir, pf.outputDir);
      }
      return;
    }
    if (settings.isWatchMode()) {
      log("The output folder "+ pf.outputDir +" is, or is inside, the temp folder's "+ WATCH_OUTPUT_STAGING +", so it is emptied on each rebuild");
    }
    if (ManagedFileAccess.file(staging).exists() && !nested(staging, pf.outputDir)) {
      // left by a watch session: it isn't part of this build
      try {
        FileUtils.deleteDirectory(ManagedFileAccess.file(staging));
      } catch (IOException e) {
        log("Unable to delete "+ staging +", left by a watch session (it isn't used by this build): "+e.getMessage());
      }
    }
  }

  /** whether one folder is the other or inside it */
  static boolean nested(String a, String b) throws IOException {
    Path pa = realPath(a);
    Path pb = realPath(b);
    return pa.startsWith(pb) || pb.startsWith(pa);
  }

  /** the path with links followed, as far as it exists */
  private static Path realPath(String s) throws IOException {
    Path p = Paths.get(s).toAbsolutePath().normalize();
    Path existing = p;
    while (existing != null && !Files.exists(existing)) {
      existing = existing.getParent();
    }
    return existing == null ? p : existing.toRealPath().resolve(existing.relativize(p));
  }

  public void clearTempFolder() throws Exception {
    logDebugMessage(LogCategory.INIT, "Temp: "+ pf.tempDir);
    if (pf.watchOutputDir != null) {
      // everything but the staging folder, which already has what this build wrote to the output so far
      File[] children = ManagedFileAccess.file(pf.tempDir).listFiles();
      if (children != null) {
        for (File f : children) {
          if (!f.getName().equals(WATCH_OUTPUT_STAGING)) {
            FileUtils.forceDelete(f);
          }
        }
      }
    } else {
      PublisherUtils.clearFolder(pf.tempDir);
    }
    forceDir(pf.tempDir);
    forceDir(Utilities.path(pf.tempDir, "_includes"));
    forceDir(Utilities.path(pf.tempDir, "_data"));
    for (String s : allLangs()) {
      forceDir(Utilities.path(pf.tempDir, s));
    }
    new RapidoOutputs(pf.vsCache, pf.tempDir).forget();
  }

  private IPublisherModule loadModule(String name) throws Exception {
    if (Utilities.noString(name)) {
      return new NullModule();
    } else switch (name) {
      case "x-version": return new CrossVersionModule();
      default: throw new Exception("Unknown module name \""+name+"\" in ig.ini");
    }
  }


  private void initializeTemplate() throws IOException {
    pf.rootDir = settings.getConfigFile();
    pf.outputDir = Utilities.path(pf.rootDir, "output");
    pf.tempDir = Utilities.path(pf.rootDir, "temp");
    checkInsideRoot(pf.outputDir, "output");
    checkInsideRoot(pf.tempDir, "temp");
    checkTrustedTemplateSource(pf.templateInfo.asString("name"), true);
  }

  /**
   * On the ci-build, a build that claims the package id of a trusted template must be that template, built from its
   * own repository: the ci-build publishes it as the #current build of that package id, which other IGs then trust.
   * An IG can't claim such a package id at all.
   *
   * Where the build comes from is what the ci-build said (-repo, -target) and what git says (the origin remote): none
   * of those come from the repository's content. Every one of them that is known must name the template's repository
   */
  void checkTrustedTemplateSource(String packageId, boolean isTemplate) throws IOException {
    if (settings.getMode() != PublisherUtils.IGBuildMode.AUTOBUILD || !TrustedTemplates.isTrusted(packageId)) {
      return;
    }
    if (!isTemplate) {
      throw new FHIRException("The package id '"+packageId+"' belongs to a trusted IG template, so an IG can't use it");
    }
    String expected = TrustedTemplates.getRepository(packageId);
    if (expected == null) {
      throw new FHIRException("The template '"+packageId+"' is a trusted template, but the repository it is built from hasn't been recorded (TrustedTemplates), so it can't be built on the ci-build");
    }
    List<String> sources = new ArrayList<>();
    for (String s : new String[] { settings.getRepoSource(), settings.getTargetOutput(), GitUtilities.getGitSource(ManagedFileAccess.file(pf.rootDir)) }) {
      if (!Utilities.noString(s)) {
        sources.add(s);
      }
    }
    if (sources.isEmpty()) {
      throw new FHIRException("The template '"+packageId+"' is a trusted template, and it isn't known what repository this build is from, so it can't be built on the ci-build");
    }
    for (String s : sources) {
      if (!TrustedTemplates.isBuiltFrom(packageId, s)) {
        throw new FHIRException("The template '"+packageId+"' is a trusted template, so on the ci-build it can only be built from https://github.com/"+expected+", not "+s);
      }
    }
  }


  private Coding checkForJurisdiction() {
    String id = pf.npmName;
    if (!id.startsWith("hl7.") || !id.contains(".")) {
      return null;
    }
    String[] parts = id.split("\\.");
    if (Utilities.existsInList(parts[1], "terminology")) {
      return null;
    }
    if (Utilities.existsInList(parts[1], "fhir") && Utilities.existsInList(parts[2], "cda")) {
      return null;
    }
    if (Utilities.existsInList(parts[1], "fhir") && Utilities.existsInList(parts[2], "test")) {
      return null;
    }
    if (Utilities.existsInList(parts[1], "fhir") && !Utilities.existsInList(parts[1], "nothing-yet")) {
      if (parts[2].equals("uv")) {
        pf.igrealm = "uv";
        return new Coding("http://unstats.un.org/unsd/methods/m49/m49.htm", "001", "World");
      } else if (parts[2].equals("eu")) {
        pf.igrealm = "eu";
        return new Coding("http://unstats.un.org/unsd/methods/m49/m49.htm", "150", "Europe");
      } else {
        pf.igrealm = parts[2];
        return new Coding("urn:iso:std:iso:3166", parts[2].toUpperCase(), null);
      }
    } else {
      return null;
    }
  }



  private void processExtraTemplates(JsonArray templates) throws Exception {
    if (templates!=null) {
      boolean hasDefns = false;  // is definitions page in list of templates?
      boolean hasFormat = false; // are format pages in list of templates?
      boolean setExtras = false; // See if templates explicitly declare which are examples/history or whether we need to infer by name
      String name = null;
      for (JsonElement template : templates) {
        if (template.isJsonPrimitive())
          name = template.asString();
        else {
          if (!((JsonObject)template).has("name") || !((JsonObject)template).has("description"))
            throw new Exception("extraTemplates must be an array of objects with 'name' and 'description' properties");
          name = ((JsonObject)template).asString("name");
          if (((JsonObject)template).has("isHistory") || ((JsonObject)template).has("isExamples"))
            setExtras = true;
        }
        if (name.equals("defns"))
          hasDefns = true;
        else if (name.equals("format"))
          hasFormat = true;

      }
      if (!hasDefns) {
        pf.extraTemplateList.add("defns");
        pf.extraTemplates.put("defns", "Definitions");
      }
      if (!hasFormat) {
        pf.extraTemplateList.add("format");
        pf.extraTemplates.put("format", "FMT Representation");
      }
      for (JsonElement template : templates) {
        if (template.isJsonPrimitive()) {
          pf.extraTemplateList.add(template.asString());
          pf.extraTemplates.put(template.toString(), template.toString());
          if ("examples".equals(template.asString()))
            pf.exampleTemplates.add(template.toString());
          if (template.asString().endsWith("-history"))
            pf.historyTemplates.add(template.asString());
        } else {
          String templateName = ((JsonObject)template).asString("name");
          pf.extraTemplateList.add(templateName);
          pf.extraTemplates.put(templateName, ((JsonObject)template).asString("description"));
          if (!setExtras) {
            if (templateName.equals("examples"))
              pf.exampleTemplates.add(templateName);
            if (templateName.endsWith("-history"))
              pf.historyTemplates.add(templateName);
          } else if (((JsonObject)template).has("isExamples") && ((JsonObject)template).asBoolean("isExamples")) {
            pf.exampleTemplates.add(templateName);
          } else if (((JsonObject)template).has("isHistory") && ((JsonObject)template).asBoolean("isHistory")) {
            pf.historyTemplates.add(templateName);
          }
        }
      }
    }
  }

  void handlePreProcess(JsonObject pp, String root) throws Exception {
    String path = Utilities.path(root, str(pp, "folder"));
    if (checkDir(path, true)) {
      pf.prePagesDirs.add(path);
      String prePagesXslt = null;
      if (pp.has("transform")) {
        // a transform is the template running its own code (xslt), so only a trusted template can have one
        if (!pf.template.canExecute()) {
          throw new FHIRException("Unable to use the pre-process transform '"+str(pp, "transform")+"' for "+str(pp, "folder")+" as "+pf.template.getUntrustedReason());
        }
        prePagesXslt = Utilities.path(root, str(pp, "transform"));
        checkFile(prePagesXslt);
      }
      String relativePath = null;
      if (pp.has("relativePath")) {
        relativePath = str(pp, "relativePath");
      }
      //      System.out.println("Pre-Process: "+path+" = "+relativePath+" | "+prePagesXslt);
      PreProcessInfo ppinfo = new PreProcessInfo(prePagesXslt, relativePath);
      pf.preProcessInfo.put(path, ppinfo);
    }
  }

  private String getPathResourceDirectory(ImplementationGuide.ImplementationGuideDefinitionParameterComponent p) throws IOException {
    if ( p.getValue().endsWith("*")) {
      return Utilities.path(pf.rootDir, p.getValue().substring(0, p.getValue().length() - 1)) + "*";
    }
    return Utilities.path(pf.rootDir, p.getValue());
  }

  private void scanDirectories(String dir, List<String> extraDirs) {
    pf.fetcher.scanFolders(dir, extraDirs);
  }


  /**
   * phrases that have been changed in the validator messages. Suppressed messages that
   * use the old phrasing are updated (and the file saved) when it's loaded, so that
   * they continue to match. Pairs are old, new
   */
  private static final String[][] SUPPRESSED_MESSAGE_CORRECTIONS = {
    { "was not found in the value set", "is not in the value set" },
    { "(the validator", "(note that the validator" },
  };

  private String correctSuppressedMessages(String s) {
    for (String[] c : SUPPRESSED_MESSAGE_CORRECTIONS) {
      s = s.replace(c[0], c[1]);
    }
    return s;
  }

  private void loadSuppressedMessages(String messageFile, String path) throws Exception {
    File f = ManagedFileAccess.file(messageFile);
    if (!f.exists()) {
      this.pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, path, "Supressed messages file not found", ValidationMessage.IssueSeverity.ERROR));
    } else {
      String s = FileUtilities.fileToString(messageFile);
      String fixed = correctSuppressedMessages(s);
      if (!fixed.equals(s)) {
        FileUtilities.stringToFile(fixed, messageFile);
        log("Updated suppressed messages in "+messageFile+" to match changed validator message wording");
        s = fixed;
      }
      if (s.toLowerCase().startsWith("== suppressed messages ==")) {
        String[] lines = s.split("\\r?\\n");
        String reason = null;
        for (int i = 1; i < lines.length; i++) {
          String l = lines[i].trim();
          if (!Utilities.noString(l)) {
            if (l.startsWith("# ")) {
              reason = l.substring(2);
            } else {
              if (reason == null) {
                this.pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, path, "Supressed messages file has errors with no reason ("+l+")", ValidationMessage.IssueSeverity.ERROR));
                this.pf.suppressedMessages.add(l, "?pub-msg-1?");
              } else {
                this.pf.suppressedMessages.add(l, reason);
              }
            }
          }
        }
      } else {
        this.pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, path, "Supressed messages file is not using the new format (see https://confluence.hl7.org/display/FHIR/Implementation+Guide+Parameters)", ValidationMessage.IssueSeverity.ERROR));
        try (InputStreamReader r = new InputStreamReader(ManagedFileAccess.inStream(messageFile))) {
          StringBuilder b = new StringBuilder();
          while (r.ready()) {
            char c = (char) r.read();
            if (c == '\r' || c == '\n') {
              if (b.length() > 0)
                this.pf.suppressedMessages.add(b.toString(), "?pub-msg-2?");
              b = new StringBuilder();
            } else
              b.append(c);
          }
          if (b.length() > 0)
            this.pf.suppressedMessages.add(b.toString(), "?pub-msg-3?");
        }
      }
    }
  }


  private int clearErrors(String dirName) throws FileNotFoundException, IOException {
    File dir = ManagedFileAccess.file(dirName);
    int i = 0;
    for (File f : dir.listFiles()) {
      String s = FileUtilities.fileToString(f);
      if (s.contains("OperationOutcome")) {
        f.delete();
        i++;
      }
    }
    return i;
  }


  private SimpleWorkerContext loadCorePackage() throws Exception {
    NpmPackage pi = null;

    String v = pf.version;

    if (Utilities.noString(pf.igPack)) {
      log("Core Package "+VersionUtilities.packageForVersion(v)+"#"+v);
      pi = pf.pcm.loadPackage(VersionUtilities.packageForVersion(v), v);
    } else {
      log("Load Core from provided file "+ pf.igPack);
      try (FileInputStream in = new FileInputStream(pf.igPack)) {
        pi = NpmPackage.fromPackage(in);
      }
    }
    if (pi == null) {
      throw new Error("Unable to load core package!");
    }
    logDebugMessage(LogCategory.INIT, "Load hl7.fhir.core-"+v+" package from "+pi.summary());
    pf.npmList.add(pi);

    SpecMapManager spm = loadSpecDetails(FileUtilities.streamToBytes(pi.load("other", "spec.internals")), "basespec", pi, pf.specPath);
    SimpleWorkerContext sp;
    IContextResourceLoaderN loader = new PublisherLoader(pi, spm, pf.specPath, pf.igpkp, false, ModelContext.fullCoreContext()).makeLoader();
    sp = new SimpleWorkerContext.SimpleWorkerContextBuilder(ModelContext.fullCoreContext()).withAllowLoadingDuplicates(true).withTerminologyCachePath(pf.vsCache).fromPackage(pi, loader, false); // allowDuplicates because of problem in R4 package
    sp.loadBinariesFromFolder(pi);
    sp.setForPublication(true);
    // what the context uses to fill out the snapshots of the definitions it loads. Replaced when the pages are known (see load())
    sp.setSnapshotGenerator(new SnapshotGenerator(pf.suppressedMappings, null, null));
    sp.setUcumService(loadUcumService());
    if (!pf.version.equals(Constants.VERSION)) {
      // If it wasn't a 4.0 source, we need to set the ids because they might not have been set in the source
      ProfileUtilities utils = new ProfileUtilities(pf.context, new ArrayList<ValidationMessage>(), pf.igpkp);
      for (StructureDefinition sd : StructureDefinitionUtilities.allStructures(sp)) {
        utils.setIds(sd, true);
      }
    }
    return sp;
  }

  private ITerminologyClientFactoryN txClientFactory() {
    ITerminologyClientFactoryN res = new TerminologyClientFactory(pf.version);
    if (settings.isRapidoMode()) {
      // a call that got no answer from the server means the next build can't reuse this one
      pf.txFailures = new RapidoTracker.TxFailures(res);
      res = pf.txFailures;
    }
    return res;
  }

  /**
   * UCUM service for unit-aware FHIRPath operations, loaded from the embedded ucum-essence.xml
   * in the same way as the validator (ValidationEngine).
   */
  static UcumService loadUcumService() {
    try (InputStream ue = PublisherIGLoader.class.getClassLoader().getResourceAsStream("ucum-essence.xml")) {
      if (ue == null) {
        throw new FHIRException("ucum-essence.xml not found on the classpath");
      }
      return new UcumEssenceService(ue);
    } catch (Exception e) {
      throw new FHIRException("Error loading UCUM from embedded ucum-essence.xml: "+e.getMessage(), e);
    }
  }

  private Parameters makeExpProfile() {
    Parameters ep  = new Parameters();
    ep.addParameter("x-system-cache-id", "dc8fd4bc-091a-424a-8a3b-6198ef146891"); // change this to blow the cache
    // all defaults....
    return ep;
  }


  private void loadConversionVersion(String version) throws FHIRException, IOException {
    String v = VersionUtilities.getMajMin(version);
    if (VersionUtilities.versionMatches(v, pf.context.getFHIRVersion())) {
      throw new FHIRException("Unable to load conversion version "+version+" when base version is already "+ pf.context.getFHIRVersion());
    }
    String pid = VersionUtilities.packageForVersion(v);
    log("Load "+pid);
    NpmPackage npm = pf.pcm.loadPackage(pid);
    SpecMapManager spm = loadSpecDetails(FileUtilities.streamToBytes(npm.load("other", "spec.internals")), "convSpec"+v, npm, npm.getWebLocation());
    IContextResourceLoaderN loader = ValidatorUtils.loaderForVersion(pf.context.getModelContext(), npm.fhirVersion(), new PatchLoaderKnowledgeProvider(npm, spm));
    if (loader.getTypes().contains("StructureMap")) {
      loader.getTypes().remove("StructureMap");
    }
    loader.setPatchUrls(true);
    loader.setLoadProfiles(false);
    pf.context.loadFromPackage(npm, loader);
  }


  private void loadPubPack() throws FHIRException, IOException {
    NpmPackage npm = pf.pcm.loadPackage(CommonPackages.ID_PUBPACK, CommonPackages.VER_PUBPACK);
    pf.context.loadFromPackage(npm, null);
    npm = pf.pcm.loadPackage(CommonPackages.ID_XVER, CommonPackages.VER_XVER);
    pf.context.loadFromPackage(npm, null);
  }

  private String getUTGPackageName() throws FHIRException, IOException {
    String vs = null;
    if (VersionUtilities.isR2Ver(pf.version)) {
      vs = "hl7.terminology.r3";
    } else if (VersionUtilities.isR3Ver(pf.version)) {
      vs = "hl7.terminology.r3";
    } else if (VersionUtilities.isR4Ver(pf.version) || VersionUtilities.isR4BVer(pf.version)) {
      vs = "hl7.terminology.r4";
    } else if (VersionUtilities.isR5Ver(pf.version)) {
      vs = "hl7.terminology.r5";
    } else if (VersionUtilities.isR6Ver(pf.version)) {
      vs = "hl7.terminology.r5";
    }
    return vs;
  }

  private String getToolingPackageName() throws FHIRException, IOException {
    String pn = null;
    if (VersionUtilities.isR2Ver(pf.version)) {
      pn = "hl7.fhir.uv.tools.r3";
    } else if (VersionUtilities.isR3Ver(pf.version)) {
      pn = "hl7.fhir.uv.tools.r3";
    } else if (VersionUtilities.isR4Ver(pf.version) || VersionUtilities.isR4BVer(pf.version)) {
      pn = "hl7.fhir.uv.tools.r4";
    } else if (VersionUtilities.isR5Ver(pf.version)) {
      pn = "hl7.fhir.uv.tools.r5";
    } else if (VersionUtilities.isR6Ver(pf.version)) {
      pn = "hl7.fhir.uv.tools.r5";
    }
    return pn;
  }

  private String getExtensionsPackageName() throws FHIRException, IOException {
    String vs = null;
    if (VersionUtilities.isR3Ver(pf.version)) {
      vs = "hl7.fhir.uv.extensions.r3";
    } else if (VersionUtilities.isR4Ver(pf.version) || VersionUtilities.isR4BVer(pf.version)) {
      vs = "hl7.fhir.uv.extensions.r4";
    } else if (VersionUtilities.isR5Ver(pf.version)) {
      vs = "hl7.fhir.uv.extensions.r5";
    } else if (VersionUtilities.isR6Ver(pf.version)) {
      vs = "hl7.fhir.uv.extensions.r5";
    }
    return vs;
  }


  static boolean dependsOnUTG(List<ImplementationGuide.ImplementationGuideDependsOnComponent> dependsOn) {
    for (ImplementationGuide.ImplementationGuideDependsOnComponent d : dependsOn) {
      if (d.hasPackageId() && d.getPackageId().contains("hl7.terminology")) {
        return true;
      }
      if (d.hasUri() && d.getUri().contains("terminology.hl7")) {
        return true;
      }
    }
    return false;
  }


  static boolean dependsOnTooling(List<ImplementationGuide.ImplementationGuideDependsOnComponent> dependsOn) {
    for (ImplementationGuide.ImplementationGuideDependsOnComponent d : dependsOn) {
      if (d.hasPackageId() && d.getPackageId().contains("hl7.fhir.uv.tools")) {
        return true;
      }
      if (d.hasUri() && d.getUri().contains("hl7.org/fhir/tools")) {
        return true;
      }
    }
    return false;
  }


  static boolean dependsOnExtensions(List<ImplementationGuide.ImplementationGuideDependsOnComponent> dependsOn) {
    for (ImplementationGuide.ImplementationGuideDependsOnComponent d : dependsOn) {
      if (d.hasPackageId() && Utilities.existsInList(d.getPackageId(), "hl7.fhir.uv.extensions", "hl7.fhir.uv.extensions.r3", "hl7.fhir.uv.extensions.r4", "hl7.fhir.uv.extensions.r5", "hl7.fhir.uv.extensions.r6")) {
        return true;
      }
      if (d.hasUri() && d.getUri().contains("hl7.org/fhir/extensions")) {
        return true;
      }
    }
    return false;
  }

  /**
   * The view of {@code dependsOn} that the auto-add guards consult when deciding whether a family
   * (Extensions / UTG / Tooling) is already supplied. In a <b>multi-version</b> build only entries
   * applicable to {@code canonicalVer} (see {@link #isDepApplicableForVersion}) are considered, so a
   * dependency an author scoped to <i>another</i> FHIR version no longer suppresses the base
   * package's auto-add. In a single-version build the raw list is returned unchanged (same reference)
   * so legacy suppression behaviour is preserved byte-for-byte.
   */
  static List<ImplementationGuide.ImplementationGuideDependsOnComponent> autoDepGuardView(List<ImplementationGuide.ImplementationGuideDependsOnComponent> dependsOn, String canonicalVer, boolean multiVersion) {
    if (!multiVersion) {
      return dependsOn;
    }
    List<ImplementationGuide.ImplementationGuideDependsOnComponent> view = new ArrayList<>();
    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : dependsOn) {
      if (isDepApplicableForVersion(dep, canonicalVer)) {
        view.add(dep);
      }
    }
    return view;
  }


  private void loadIg(ImplementationGuide.ImplementationGuideDependsOnComponent dep, int index, boolean loadDeps, boolean internal) throws Exception {
    String name = dep.getId();
    if (!dep.hasId()) {
      logMessage("Dependency '"+idForDep(dep)+"' has no id, so can't be referred to in markdown in the IG");
      name = "u"+UUIDUtilities.makeUuidLC().replace("-", "");
    }
    if (!isValidIGToken(name)) {
      throw new Exception("Dependency '" + idForDep(dep) + "' has an invalid token: " + name);
    }
    String canonical = determineCanonical(dep.getUri(), "ImplementationGuide.dependency["+index+"].url");
    String packageId = dep.getPackageId();
    if (Utilities.noString(packageId))
      packageId = pf.pcm.getPackageId(canonical);
    if (Utilities.noString(canonical) && !Utilities.noString(packageId))
      canonical = pf.pcm.getPackageUrl(packageId);
    if (Utilities.noString(canonical))
      throw new Exception("You must specify a canonical URL for the IG "+name);
    String igver = dep.getVersion();
    if (Utilities.noString(igver)) {
      igver = pf.pcm.getLatestVersion(packageId, true);
      if (Utilities.noString(igver)) {
        throw new Exception("The latest version could not be determined, so you must specify a version for the IG "+packageId+" ("+canonical+")");
      }
    }

    NpmPackage pi = packageId == null ? null : pf.pcm.loadPackage(packageId, igver);
    if (pi == null) {
      pi = resolveDependency(canonical, packageId, igver);
      if (pi == null) {
        if (Utilities.noString(packageId))
          throw new Exception("Package Id for guide at "+canonical+" is unknown (contact FHIR Product Director");
        else
          throw new Exception("Unknown Package "+packageId+"#"+igver);
      }
    }
    if (dep.hasUri() && !dep.getUri().contains("/ImplementationGuide/")) {
      String cu = getIgUri(pi);
      if (cu != null) {
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INFORMATIONAL, "ImplementationGuide.dependency["+index+"].url",
                "The correct canonical URL for this dependency is "+cu, ValidationMessage.IssueSeverity.INFORMATION));
      }
    }

    loadIGPackage(name, canonical, packageId, igver, pi, loadDeps, internal);

  }

  /**
   * Incubator IGs define candidate resources for a future version of FHIR (as additional resources), 
   * and java code has been generated for them into the core library (org.hl7.fhir.r5.igs.*). The 
   * incubator-ig parameter (which can repeat) takes a code from the list of incubator IGs that code 
   * has been prepared for. For each such IG this registers the generated parsers with the core 
   * parsers (overriding the base-specification definitions), collects the definition package(s) to 
   * load into the context (see loadIncubatorPackage), and registers the IG's hand-written renderers 
   * on the publisher's RendererFactory - so that the publisher parses, resolves and renders the 
   * incubator version of the resources rather than the base specification version.
   * 
   * Codes currently supported: 
   *   hl7.fhir.uv.testing - the FHIR Testing IG (TestPlan, TestScript, TestReport). Accepted, but now a
   *     no-op: the Testing IG is always in scope (model context, renderers and version convertors)
   */
  private void registerIncubatorIG(String code, List<String> packages) throws Exception {
    switch (code) {
    case "hl7.fhir.uv.testing":
      // Not needed: the Testing IG resources are always registered on the shared full core
      // model context (see ModelContext.fullCoreContext()), which is what the publisher uses,
      // so registering them again here would change nothing. We'll consider in the future which
      // version of the Testing IG package is loaded (TestingRegistration.packages() currently
      // returns the version the code was generated from).
      // org.hl7.fhir.model.testing.TestingRegistration.register(pf.context.getModelContext(), true);
      // packages.addAll(Arrays.asList(org.hl7.fhir.model.testing.TestingRegistration.packages()));
      // likewise, the renderers and version convertors for the Testing IG resources are always
      // registered (see PublisherFields.makeRendererFactory() and makeVersionConvertorRegistry())
      break;
    default:
      throw new Exception("Unknown value '"+code+"' for parameter incubator-ig: no code has been generated for that IG (see documentation at https://build.fhir.org/ig/FHIR/fhir-tools-ig/CodeSystem-ig-parameters.html)");
    }
  }

  /**
   * As well as registering the generated code for an incubator IG (see registerIncubatorIG), the 
   * package that contains the definitions that the code was generated from is loaded into the 
   * context (once it exists), so that the definitions in the context agree with the generated code
   */
  private void loadIncubatorPackage(String pid) throws Exception {
    log("Load Incubator IG package "+pid);
    NpmPackage npm = pf.pcm.loadPackage(pid);
    IContextResourceLoaderN loader;
    if (npm.hasFile("other", "spec.internals")) {
      SpecMapManager spm = loadSpecDetails(FileUtilities.streamToBytes(npm.load("other", "spec.internals")), "incubator-"+npm.name(), npm, npm.getWebLocation());
      loader = ValidatorUtils.loaderForVersion(pf.context.getModelContext(), npm.fhirVersion(), new PatchLoaderKnowledgeProvider(npm, spm));
    } else {
      loader = ValidatorUtils.loaderForVersion(pf.context.getModelContext(), npm.fhirVersion(), new org.hl7.fhir.convertors.loaders.loaderRN.NullLoaderKnowledgeProviderRN());
    }
    // the package is loaded as a "master" package: its definitions override the definitions
    // in the base specification for version-less fetches (that's the point of an incubator IG)
    pf.context.loadFromPackage(npm, loader, true);
  }

  private void loadIg(String name, String packageId, String igver, String uri, int index, boolean loadDeps, boolean internal) throws Exception {
    String canonical = determineCanonical(uri, "ImplementationGuide.dependency["+index+"].url");
    if (Utilities.noString(canonical) && !Utilities.noString(packageId))
      canonical = pf.pcm.getPackageUrl(packageId);
    if (Utilities.noString(canonical))
      throw new Exception("You must specify a canonical URL for the IG "+name);


    NpmPackage pi = packageId == null ? null : pf.pcm.loadPackage(packageId, igver);
    if (pi == null) {
      pi = resolveDependency(canonical, packageId, igver);
      if (pi == null) {
        if (Utilities.noString(packageId))
          throw new Exception("Package Id for guide at "+canonical+" is unknown (contact FHIR Product Director");
        else
          throw new Exception("Unknown Package "+packageId+"#"+igver);
      }
    }
    loadIGPackage(name, canonical, packageId, igver, pi, loadDeps, internal);
  }

  private void loadIGPackage(String name, String canonical, String packageId, String igver, NpmPackage pi, boolean loadDeps, boolean internal)
          throws IOException {
    if (pi != null)
      pf.npmList.add(pi);
    logDebugMessage(LogCategory.INIT, "Load "+name+" ("+canonical+") from "+packageId+"#"+igver);


    String webref = pi.getWebLocation();
    webref = PackageHacker.fixPackageUrl(webref);

    SpecMapManager igm = pi.hasFile("other", "spec.internals") ?  new SpecMapManager( FileUtilities.streamToBytes(pi.load("other", "spec.internals")), pi.vid(), pi.fhirVersion()) : SpecMapManager.createSpecialPackage(pi, pf.pcm);
    igm.setName(name);
    igm.setBase(canonical);
    igm.setBase2(PackageHacker.fixPackageUrl(pi.url()));
    igm.setNpm(pi);
    pf.specMaps.add(igm);
    if (!VersionUtilities.versionMatches(pi.fhirVersion(), pf.version) && !(VersionUtilities.isR5Ver(pi.fhirVersion()) && VersionUtilities.isR6Ver(pf.version))) {
      if (!pi.isWarned()) {
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, pf.sourceIg.fhirType()+"/"+ pf.sourceIg.getId(), "This IG is version "+ pf.version +", while the IG '"+pi.name()+"' is from version "+pi.fhirVersion(), ValidationMessage.IssueSeverity.ERROR));
        log("Version mismatch. This IG is version "+ pf.version +", while the IG '"+pi.name()+"' is from version "+pi.fhirVersion()+" (will try to run anyway)");
        pi.setWarned(true);
      }
    }

    igm.setLoader(loadFromPackage(name, canonical, pi, webref, igm, loadDeps, internal));
  }

  private boolean isValidIGToken(String tail) {
    if (tail == null || tail.length() == 0)
      return false;
    boolean result = Utilities.isAlphabetic(tail.charAt(0));
    for (int i = 1; i < tail.length(); i++) {
      result = result && (Utilities.isAlphabetic(tail.charAt(i)) || Utilities.isDigit(tail.charAt(i)) || (tail.charAt(i) == '_') || (tail.charAt(i) == '-'));
    }
    return result;
  }

  private String idForDep(ImplementationGuide.ImplementationGuideDependsOnComponent dep) {
    if (dep.hasPackageId()) {
      return dep.getPackageId();
    }
    if (dep.hasUri()) {
      return dep.getUri();
    }
    return "{no id}";
  }



  private String getIgUri(NpmPackage pi) throws IOException {
    for (String rs : pi.listResources("ImplementationGuide")) {
      JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(pi.loadResource(rs));
      if (json.has("packageId") && json.asString("packageId").equals(pi.name()) && json.has("url")) {
        return json.asString("url");
      }
    }
    return null;
  }



  public IContextResourceLoaderN loadFromPackage(String name, String canonical, NpmPackage pi, String webref, SpecMapManager igm, boolean loadDeps, boolean internal) throws IOException {
    if (loadDeps) { // we do not load dependencies for packages the tooling loads on it's own initiative
      for (String dep : pi.dependencies()) {
        if (!pf.context.hasPackage(dep)) {
          String fdep = fixPackageReference(dep);
          String coreVersion = VersionUtilities.getVersionForPackage(fdep);
          if (coreVersion != null) {
            log("Ignore Dependency on Core FHIR "+fdep+", from package '"+pi.name()+"#"+pi.version()+"'");
          } else {
            NpmPackage dpi = pf.pcm.loadPackage(fdep);
            if (dpi == null) {
              logDebugMessage(LogCategory.CONTEXT, "Unable to find package dependency "+fdep+". Will proceed, but likely to be be errors in qa.html etc");
            } else {
              pf.npmList.add(dpi);
              if (!VersionUtilities.versionMatches(pi.fhirVersion(), pf.version) && !VersionUtilities.isR5Ver(pi.fhirVersion()) && !VersionUtilities.isR6Ver(pf.version)) {
                if (!pi.isWarned()) {
                  pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, pf.sourceIg.fhirType()+"/"+ pf.sourceIg.getId(), "This IG is for FHIR version "+ pf.version +", while the package '"+pi.name()+"#"+pi.version()+"' is for FHIR version "+pi.fhirVersion(), ValidationMessage.IssueSeverity.ERROR));
                  log("Version mismatch. This IG is for FHIR version "+ pf.version +", while the package '"+pi.name()+"#"+pi.version()+"' is for FHIR version "+pi.fhirVersion()+" (will ignore that and try to run anyway)");
                  pi.setWarned(true);
                }
              }
              SpecMapManager smm = null;
              logDebugMessage(LogCategory.PROGRESS, "Load package dependency "+fdep);
              try {
                smm = dpi.hasFile("other", "spec.internals") ?  new SpecMapManager(FileUtilities.streamToBytes(dpi.load("other", "spec.internals")), dpi.vid(), dpi.fhirVersion()) : SpecMapManager.createSpecialPackage(dpi, pf.pcm);
                smm.setName(dpi.name()+"_"+dpi.version());
                smm.setBase(dpi.canonical());
                smm.setBase2(PackageHacker.fixPackageUrl(dpi.url()));
                smm.setNpm(pi);
                pf.specMaps.add(smm);
              } catch (Exception e) {
                if (!"hl7.fhir.core".equals(dpi.name())) {
                  System.out.println("Error reading SMM for "+dpi.name()+"#"+dpi.version()+": "+e.getMessage());
                }
              }

              try {
                smm.setLoader(loadFromPackage(dpi.title(), dpi.canonical(), dpi, PackageHacker.fixPackageUrl(dpi.getWebLocation()), smm, true, internal));
              } catch (Exception e) {
                throw new IOException("Error loading "+dpi.name()+"#"+dpi.version()+": "+e.getMessage(), e);
              }
            }
          }
        }
      }
    }
    IContextResourceLoaderN loader = new PublisherLoader(pi, igm, webref, pf.igpkp, internal, pf.context.getModelContext()).makeLoader();
    pf.context.loadFromPackage(pi, loader);
    return loader;
  }

  private String fixPackageReference(String dep) {
    String id = dep.substring(0, dep.indexOf("#"));
    String ver = dep.substring(dep.indexOf("#")+1);
    if ("hl7.fhir.uv.extensions".equals(id)) {
      if (VersionUtilities.isR3Ver(pf.version)) {
        id = "hl7.fhir.uv.extensions.r3";
      } else if (VersionUtilities.isR4Ver(pf.version) || VersionUtilities.isR4BVer(pf.version)) {
        id = "hl7.fhir.uv.extensions.r4";
      } else if (VersionUtilities.isR5Ver(pf.version)) {
        id = "hl7.fhir.uv.extensions.r5";
      }
      if (ver.endsWith("-cibuild")) {
        return id+"#"+ver.substring(0, ver.lastIndexOf("-"));
      } else {
        return id+"#"+ver;
      }
    }
    return dep;
  }

  /** the longest the ci-build lets Jekyll run (ms), whatever ig.ini says: the ci-build kills the whole build at 10 hours */
  public static final long MAX_CI_JEKYLL_TIMEOUT = 60 * 60 * 1000;

  /** the Jekyll timeout the IG asks for (ms), but no more than MAX_CI_JEKYLL_TIMEOUT on the ci-build */
  static long jekyllTimeout(long requested, boolean ciBuild) {
    return ciBuild ? Math.min(requested, MAX_CI_JEKYLL_TIMEOUT) : requested;
  }

  /**
   * The folder path-tx-cache names (relative to the IG root, or absolute), or null if it isn't inside the IG's folder
   * (the folder ig.ini is in). Symbolic links are followed, as far as the path exists, since a repository can have one.
   * Not normalised first: in input/../x, the .. goes up from where input really is. What's returned is where the folder
   * really is (see ManagedFileAccess.realPath), so the folder that's used is the one that was checked
   */
  static String txCachePath(String repoRoot, String rootDir, String value) {
    String path = Paths.get(rootDir).toAbsolutePath().resolve(value).toString();
    Path real = ManagedFileAccess.realPath(path);
    return real != null && isInside(repoRoot, path) ? real.toString() : null;
  }

  /**
   * Whether path is inside root, where they really are: symbolic links are followed (as far as the path exists - the
   * rest of it is created later, as folders), since a repository can contain a link to anywhere. The publisher reads
   * the IG's source folders, and writes to (and clears) temp and output, so none of them can be somewhere else
   */
  static boolean isInside(String root, String path) {
    return PublisherUtils.isInside(root, path);
  }

  /**
   * The build's own file access - everything that goes through ManagedFileAccess, which core uses throughout - is
   * limited to the IG's folder, the temp folder, ~/.fhir (packages, fhir-settings.json, the tx cache), and what the
   * person running the publisher chose: the package cache, -packages, the source and destination folders, and the
   * fhir-settings.json file itself. Where the user has allowed links out of the IG's folder (-allow-external-links, see
   * checkNoLinksOut, which runs first), what they link to is added, and nothing else. Template scripts, sushi and Jekyll
   * run outside this. Not in web server or publication mode, which work on other folders
   */
  private void confineFileAccess(String root, List<String> linksOut) throws IOException {
    List<String> paths = confinedPaths(settings.getMode(), root, linksOut, pf.pcm == null ? null : pf.pcm.getFolder(), settings.getPackageCacheFolder(),
        settings.getPackagesFolder(), settings.getSourceDir(), settings.getDestDir(), FhirSettings.getFilePath());
    ManagedFileAccess.setAllowedPaths(paths);
    if (paths != null) {
      log("File access limited to the folders: "+String.join(", ", ManagedFileAccess.getAllowedPaths()));
    }
  }

  /**
   * Template folders that ig.ini nominates (local builds only - see TemplateManager.loadTemplateOverrides) are folders
   * the person running the publisher chose, like -packages: when file access is limited (see confineFileAccess, which
   * runs before ig.ini is read), they're added to the folders the build can use, or the template can't be loaded
   */
  private void allowTemplateOverrideFolders() throws IOException {
    if (!ManagedFileAccess.isLimitedToAllowedPaths()) {
      return;
    }
    List<String> folders = pf.templateManager.getTemplateOverrideFolders(settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD);
    if (folders.isEmpty()) {
      return;
    }
    ManagedFileAccess.addAllowedPaths(folders);
    log("File access also allowed to the template folders in ig.ini: "+String.join(", ", folders));
  }

  /**
   * The folders (and files) the build's file access is limited to, or null for no limit (web server and publication
   * mode). root is the IG's folder (focusDir - the folder, even when -ig names the ini file); linksOut are the links out
   * of it the user has allowed; chosen are what the person running the publisher chose (any may be null)
   */
  static List<String> confinedPaths(PublisherUtils.IGBuildMode mode, String root, List<String> linksOut, String... chosen) throws IOException {
    if (mode == PublisherUtils.IGBuildMode.WEBSERVER || mode == PublisherUtils.IGBuildMode.PUBLICATION) {
      return null;
    }
    List<String> paths = allowedFileAccessPaths(root, chosen);
    paths.addAll(linkTargets(root, linksOut));
    return paths;
  }

  /** where the links (relative to root) really lead, for those that lead somewhere */
  static List<String> linkTargets(String root, List<String> links) {
    List<String> res = new ArrayList<>();
    for (String link : links) {
      try {
        res.add(java.nio.file.Paths.get(root).resolve(link).toRealPath().toString());
      } catch (IOException e) {
        // it leads nowhere
      }
    }
    return res;
  }

  /** the IG's folder, the temp folder, ~/.fhir, and any of the others that are set */
  static List<String> allowedFileAccessPaths(String root, String... others) throws IOException {
    List<String> paths = new ArrayList<>();
    paths.add(root);
    paths.add(Utilities.path("[tmp]"));
    paths.add(System.getProperty("java.io.tmpdir"));
    paths.add(Utilities.path(System.getProperty("user.home"), ".fhir"));
    for (String s : others) {
      if (!Utilities.noString(s)) {
        paths.add(s);
      }
    }
    return paths;
  }

  /**
   * Symbolic links that lead out of the IG's folder (or nowhere): whatever they link to would be read as IG content and
   * published (a page linked to /proc/self/environ), or emptied when the publisher clears a folder (temp, template), or
   * written into. Refused on the ci-build; locally, only if the user allows them (see ExternalLinkPermission). Checked
   * before anything in the IG's folder is read, cleared or written
   */
  private List<String> checkNoLinksOut(String root) throws IOException {
    // linksOut finds nothing in something that isn't a folder, so this would pass whatever the IG has in it
    if (!ManagedFileAccess.file(root).isDirectory()) {
      throw new FHIRException("The IG's folder "+root+" doesn't exist, or isn't a folder");
    }
    List<String> links = PublisherUtils.linksOut(root);
    ExternalLinkPermission.check(links, root, settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD,
        settings.isAllowExternalLinks(), FhirSettings.getFilePath(), msg -> {
          log("Warning: "+msg);
          pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.SECURITY, "ImplementationGuide", msg, ValidationMessage.IssueSeverity.WARNING));
        });
    return links;
  }

  /**
   * Scripts and programs committed to the IG's repository (see CommittedScriptPermission): those in the root folder
   * stop the ci-build. Locally, for now, those in the root folder that the user hasn't accepted are an error in qa.html
   * (saying the local build will stop in a future version); those in sub-folders, or accepted, are a warning.
   *
   * Not checked in a publication run (the -publish build, or a build marked -publish-process, such as the draft
   * build): the publication process never runs the IG's scripts, and by then it's too late for the editors to act on
   * the message
   */
  private void checkNoCommittedScripts(String root) throws IOException {
    if (settings.isPublishing() || settings.isPublicationProcess()) {
      log("Committed scripts and programs are not checked in a publication run");
      return;
    }
    log("Checking the IG's repository for scripts and programs");
    List<String> scripts = CommittedScriptPermission.findScripts(root, msg -> {
      log("Warning: "+msg);
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INFORMATIONAL, "ImplementationGuide", msg, ValidationMessage.IssueSeverity.WARNING));
    });
    CommittedScriptPermission.check(scripts, root,settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD,
        settings.isAllowCommittedScripts(), FhirSettings.getFilePath(), msg -> {
          log("Warning: "+msg);
          pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.SECURITY, "ImplementationGuide", msg, ValidationMessage.IssueSeverity.WARNING));
        }, msg -> {
          log("Error: "+msg);
          pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.SECURITY, "ImplementationGuide", msg, ValidationMessage.IssueSeverity.ERROR));
        });
  }

  private void checkInsideRoot(String dir, String what) throws IOException {
    String d = dir.endsWith("*") ? dir.substring(0, dir.length() - 1) : dir;
    if (!isInside(pf.rootDir, d)) {
      throw new IOException("The "+what+" folder "+dir+" must be inside the IG's folder ("+pf.rootDir+"), and it, or a folder on its path, is outside it or a link to somewhere else");
    }
  }

  private void checkFoldersInsideRoot() throws IOException {
    // a program that runs the publisher as a web server sets temp and output itself (setTempDir, setOutputDir)
    if (settings.getMode() != PublisherUtils.IGBuildMode.WEBSERVER) {
      checkInsideRoot(pf.tempDir, "temp");
      checkInsideRoot(pf.outputDir, "output");
    }
    if (pf.qaDir != null) {
      checkInsideRoot(pf.qaDir, "qa");
    }
    for (String s : pf.resourceDirs) {
      checkInsideRoot(s, "resource");
    }
    for (String s : pf.resourceFactoryDirs) {
      checkInsideRoot(s, "factory");
    }
    for (String s : pf.pagesDirs) {
      checkInsideRoot(s, "pages");
    }
    for (String s : pf.testDirs) {
      checkInsideRoot(s, "test");
    }
    for (String s : pf.dataDirs) {
      checkInsideRoot(s, "data");
    }
    for (String s : pf.otherDirs) {
      checkInsideRoot(s, "other");
    }
    for (String s : pf.imageSourceDirs) {
      checkInsideRoot(s, "image-source");
    }
  }

  private NpmPackage resolveDependency(String canonical, String packageId, String igver) throws Exception {
    PackageList pl;
    logDebugMessage(LogCategory.INIT, "Fetch Package history from "+Utilities.pathURL(canonical, "package-list.json"));
    try {
      final String secureCanonical = ManagedWebAccess.makeSecureRef(canonical);
      pl = PackageListFetcher.fromUrl(Utilities.pathURL(secureCanonical, "package-list.json"));
    } catch (Exception e) {
      return null;
    }
    if (!canonical.equals(pl.canonical()))
      throw new Exception("Canonical mismatch fetching package list for "+canonical+"#"+igver+", package-list.json says "+pl.canonical());
    for (PackageList.PackageListEntry e : pl.versions()) {
      if (igver.equals(e.version())) {
        String source = Utilities.pathURL(e.path(), "package.tgz");
        byte[] tgz;
        try (InputStream src = fetchFromSource(pl.pid()+"-"+igver, source)) {
          tgz = PublisherUtils.readLimited(src, MAX_DEPENDENCY_DOWNLOAD, "The package "+pl.pid()+"#"+igver+" from "+source);
        }
        // read once to check it, and then again by the cache (which has no way to check it first)
        checkDependencyIsNotATemplate(pl.pid(), igver, tgz, source);
        return pf.pcm.addPackageToCache(pl.pid(), igver, new ByteArrayInputStream(tgz), source);
      }
    }
    return null;
  }

  /**
   * A dependency found through its canonical (not on a package server) is put in the package cache under the id its
   * package-list.json gives, which other builds that share the cache then use. A dependency is never a template, so
   * nothing that is a template, or has the id of a trusted template - as package-list.json says, or as its own
   * package.json says - is put there: a later build would run it as that template
   */
  static void checkDependencyIsNotATemplate(String pid, String version, byte[] tgz, String source) throws IOException {
    if (TrustedTemplates.isTrusted(pid)) {
      throw new FHIRException("The dependency "+pid+"#"+version+" from "+source+" claims the id of a trusted template: a dependency can't be a template");
    }
    NpmPackage npm = NpmPackage.fromPackage(new ByteArrayInputStream(tgz), source);
    if (TrustedTemplates.isTrusted(npm.name())) {
      throw new FHIRException("The dependency "+pid+"#"+version+" from "+source+" is the trusted template "+npm.name()+": a dependency can't be a template");
    }
    if (npm.isType(PackageGenerator.PackageType.IG_TEMPLATE)) {
      throw new FHIRException("The dependency "+pid+"#"+version+" from "+source+" is a template ("+npm.name()+"): a dependency can't be a template");
    }
  }


  private void loadLinkIg(String packageId) throws Exception {
    if (!Utilities.noString(packageId)) {
      String[] p = packageId.split("\\#");
      NpmPackage pi = p.length == 1 ? pf.pcm.loadPackage(p[0]) : pf.pcm.loadPackage(p[0], p[1]);
      if (pi == null) {
        throw new Exception("Package Id "+packageId+" is unknown");
      }
      logDebugMessage(LogCategory.PROGRESS, "Load Link package "+packageId);
      String webref = pi.getWebLocation();
      webref = PackageHacker.fixPackageUrl(webref);

      SpecMapManager igm = pi.hasFile("other", "spec.internals") ?  new SpecMapManager( FileUtilities.streamToBytes(pi.load("other", "spec.internals")), pi.vid(), pi.fhirVersion()) : SpecMapManager.createSpecialPackage(pi, pf.pcm);
      igm.setName(pi.title());
      igm.setBase(pi.canonical());
      igm.setBase2(PackageHacker.fixPackageUrl(pi.url()));
      PublisherUtils.LinkedSpecification lspec = new PublisherUtils.LinkedSpecification(igm, pi);
      pf.linkSpecMaps.add(lspec);
      // load any logical types out of the package
      lspec.setIndex(org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(pi.load("package", ".index.json")));
    }
  }

  private void loadRelatedIg(String s) throws FHIRException, IOException {
    String role = s.substring(0, s.indexOf(":"));
    s = s.substring(s.indexOf(":")+1);

    String code = s.substring(0, s.indexOf("="));
    String id =  s.substring(s.indexOf("=")+1);
    if (id == null) {
      throw new FHIRException("Invalid related IG '"+s+"': no package id");
    }
    if (id.contains("#")) {
      throw new FHIRException("Invalid related IG '"+s+"': Package Id can't contain a version");
    }

    NpmPackage npm;
    try {
      npm = pf.pcm.loadPackage(id+"#dev");
    } catch (Exception e) {
      String msg = e.getMessage();
      if (msg.contains("(")) {
        msg = msg.substring(0, msg.indexOf("("));
      }
      pf.relatedIGs.add(new RelatedIG(code, id, RelatedIG.RelatedIGRole.fromCode(role), msg));
      return;
    }

    if (settings.getMode() == PublisherUtils.IGBuildMode.PUBLICATION) {
      pf.relatedIGs.add(new RelatedIG(pf.context, code, id, RelatedIG.RelatedIGLoadingMode.WEB, RelatedIG.RelatedIGRole.fromCode(role), npm, determineLocation(code, id)));
    } else if (Utilities.startsWithInList(npm.getWebLocation(), "http://", "https://")) {
      pf.relatedIGs.add(new RelatedIG(pf.context, code, id, RelatedIG.RelatedIGLoadingMode.CIBUILD, RelatedIG.RelatedIGRole.fromCode(role), npm));
    } else {
      pf.relatedIGs.add(new RelatedIG(pf.context, code, id, RelatedIG.RelatedIGLoadingMode.LOCAL, RelatedIG.RelatedIGRole.fromCode(role), npm));
    }
  }


  /**
   * Reports, in the QA, the profiles that have no snapshot once the context has been sealed. The context generates
   * the snapshot for a profile that arrives without one: when the profile is first fetched, and for whatever is left,
   * when the context is sealed (see BaseWorkerContext.seal()). So this is only meaningful after the seal - before it,
   * a profile that nothing has fetched yet (e.g. example-composition in the core packages, which is published with
   * only a differential) has no snapshot simply because it hasn't been asked for. What is reported here is the
   * profiles whose snapshot could not be generated (the reason is in the log)
   */
  public void checkLoadedSnapshots() {
    for (StructureDefinition sd : StructureDefinitionUtilities.allStructures(pf.context)) {
      if (!sd.hasSnapshot() && sd.hasBaseDefinition()) {
        String pkg = sd.getSourcePackage() == null ? "" : " from package "+sd.getSourcePackage().getVID();
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INFORMATIONAL, sd.getVersionedUrl(),
                "The profile "+sd.getVersionedUrl()+pkg+" has no snapshot: it came without one, and one could not be generated - see the log (base = "+sd.getBaseDefinition()+")", ValidationMessage.IssueSeverity.WARNING));
      }
    }
  }


  private void generateSnapshot(StructureDefinition sd) {
    List<ValidationMessage> messages = new ArrayList<>();
    ProfileUtilities utils = new ProfileUtilities(pf.context, messages, pf.igpkp);
    StructureDefinition base = pf.context.fetchResource(StructureDefinition.class, sd.getBaseDefinition());
    if (base == null) {
      System.out.println("Cannot find or generate snapshot for base definition "+sd.getBaseDefinition()+" from "+sd.getUrl());
    } else {
      if (!base.hasSnapshot()) {
        generateSnapshot(base);
      }
      utils.setIds(sd, true);
      utils.setSuppressedMappings(pf.suppressedMappings);
      try {
        utils.generateSnapshot(base, sd, sd.getUrl(), Utilities.extractBaseUrl(base.getWebPath()), sd.getName());
        if (!sd.hasSnapshot()) {
          System.out.println("Unable to generate snapshot for "+sd.getUrl()+": "+messages.toString());
        }
      } catch (Exception e) {
        System.out.println("Exception generating snapshot for "+sd.getUrl()+": "+e.getMessage());
      }
    }
    org.hl7.fhir.services.elementmodel.Element element = (Element) sd.getUserData(UserDataNames.pub_element);
    if (element != null) {
      element.setUserData(UserDataNames.SNAPSHOT_messages, messages);
    }
  }

  private boolean dependsOnUTG(JsonArray arr) throws Exception {
    if (arr == null) {
      return false;
    }
    for (JsonElement d : arr) {
      JsonObject dep = (JsonObject) d;
      String canonical = ostr(dep, "location");
      if (canonical != null && canonical.contains("terminology.hl7")) {
        return true;
      }
      String packageId = ostr(dep, "package");
      if (packageId != null && packageId.contains("hl7.terminology")) {
        return true;
      }
    }
    return false;
  }




  public SpecMapManager loadSpecDetails(byte[] bs, String name, NpmPackage npm, String path) throws IOException {
    SpecMapManager map = new SpecMapManager(bs, npm.vid(), pf.version);
    map.setBase(PackageHacker.fixPackageUrl(path));
    map.setName(name);
    pf.specMaps.add(map);
    return map;
  }

  /** the largest dependency package that will be downloaded from where the IG says it is (bytes) */
  public static final long MAX_DEPENDENCY_DOWNLOAD = 1024L * 1024 * 1024;

  /**
   * Through ManagedWebAccess, like every other fetch of a URL an IG chooses: the package-list.json that names this
   * package is the IG's to write, so it can name any URL, and only public https servers are reached (SSRF protection)
   */
  private InputStream fetchFromSource(String id, String source) throws IOException {
    logDebugMessage(LogCategory.INIT, "Fetch "+id+" package from "+source);
    HTTPResult res = ManagedWebAccess.get(Arrays.asList("web"), source+"?nocache=" + System.currentTimeMillis());
    res.checkThrowException();
    if (res.getContent() == null) {
      throw new IOException("No content fetching "+source);
    }
    return new ByteArrayInputStream(res.getContent());
  }


  private String determineLocation(String code, String id) throws JsonException, IOException {
    // to determine the location of this IG in publication mode, we have to figure out what version we are publishing against
    // this is in the publication request
    // then, we need to look the package
    // if it's already published, we use that location
    // if it's to be published, we find #current, extract that publication request, and use that path (check version)
    // otherwise, bang
    JsonObject pr = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(settings.getConfigFile()), "publication-request.json")));
    String rigV = pr.forceObject("related").asString(code);
    if (rigV == null) {
      throw new FHIRException("No specified Publication version for relatedIG "+code);
    }
    NpmPackage npm;
    try {
      npm = pf.pcm.loadPackage(id, rigV);
    } catch (Exception e) {
      if (!e.getMessage().toLowerCase().contains("not found")) {
        throw new FHIRException("Error looking for "+id+"#"+rigV+" for relatedIG  "+code+": "+e.getMessage());
      }
      npm = null;
    }
    if (npm != null) {
      if (settings.isMilestoneBuild()) {
        return npm.canonical();
      } else {
        return npm.getWebLocation();
      }
    }
    JsonObject json = null;
    try {
      npm = pf.pcm.loadPackage(id, "current");
      json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(npm.load("other", "publication-request.json"));
    } catch (Exception e) {
      throw new FHIRException("Error looking for publication request in  "+id+"#current for relatedIG  "+code+": "+e.getMessage());
    }
    String location = json.asString("path");
    String canonical = npm.canonical();
    String version = json.asString("version");
    String mode = json.asString("mode");
    if (!rigV.equals(version)) {
      throw new FHIRException("The proposed publication for relatedIG  "+code+" is a different version: "+version+" instead of "+rigV);
    }
    if ("milestone".equals(mode) && settings.isMilestoneBuild()) {
      return canonical;
    } else {
      return location;
    }
  }

  public FetchedFile load() throws Exception {
    pf.validationFetcher.initOtherUrls();
    pf.fileList.clear();
    pf.changeList.clear();
    pf.bndIds.clear();
    pf.resourceFileNames.clear();

    FetchedFile igf = pf.fetcher.fetch(pf.igName);
    noteFile(IG_NAME, igf);
    if (pf.sourceIg == null) // old JSON approach
      pf.sourceIg = (ImplementationGuide) parse(igf);
    if (isNewML()) {
      log("Load Translations");
      pf.sourceIg.setLanguage(pf.defaultTranslationLang);
      // but we won't load the translations yet - it' yet to be fully populated. we'll wait till everything else is loaded
    }

    log("Load Content");
    pf.publishedIg = pf.sourceIg.copy(Base.COPY_DATA);
    pf.inspector.setIg(pf.publishedIg);
    FetchedResource igr = igf.addResource("$IG");
    //      loadAsElementModel(igf, igr, null);
    igr.setResource(pf.publishedIg);
    igr.setElement(convertToElement(null, pf.publishedIg));
    igr.setId(pf.sourceIg.getId()).setTitle(pf.publishedIg.getName());
    Locale locale = inferDefaultNarrativeLang(true);
    pf.context.setLocale(locale);
    pf.dependentIgFinder = new DependentIGFinder(pf.packageId());

    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : pf.publishedIg.getDependsOnList()) {
      if (dep.hasPackageId() && dep.getPackageId().contains("@npm:")) {
        if (!dep.hasId()) {
          dep.setId(dep.getPackageId().substring(0, dep.getPackageId().indexOf("@npm:")));
        }
        dep.setPackageId(dep.getPackageId().substring(dep.getPackageId().indexOf("@npm:")+5));
        dep.getPackageIdElement().setUserData(UserDataNames.IG_DEP_ALIASED, true);
      }
    }

    loadMappingSpaces(pf.context.getBinaryForKey("mappingSpaces.details"));
    pf.validationFetcher.getMappingUrls().addAll(pf.mappingSpaces.keySet());
    pf.validationFetcher.getOtherUrls().add(pf.publishedIg.getUrl());
    for (SpecMapManager s : pf.specMaps) {
      pf.validationFetcher.getOtherUrls().add(s.getBase());
      if (s.getBase2() != null) {
        pf.validationFetcher.getOtherUrls().add(s.getBase2());
      }
    }

    if (pf.npmName == null) {
      throw new Exception("A package name (npm-name) is required to publish implementation guides. For further information, see http://wiki.hl7.org/index.php?title=FHIR_NPM_Package_Spec#Package_name");
    }
    if (!pf.publishedIg.hasLicense())
      pf.publishedIg.setLicense(licenseAsEnum());
    if (!pf.publishedIg.hasPackageId())
      pf.publishedIg.setPackageId(pf.npmName);
    if (!pf.publishedIg.hasFhirVersion())
      pf.publishedIg.addFhirVersion(Enumerations.FHIRVersion.fromCode(pf.version));
    if (!pf.publishedIg.hasVersion() && pf.businessVersion != null)
      pf.publishedIg.setVersion(pf.businessVersion);
    if (!pf.publishedIg.hasExtension(ExtensionDefinitions.EXT_WORKGROUP) && pf.wgm != null) {
      pf.publishedIg.addExtension(ExtensionDefinitions.EXT_WORKGROUP, new CodeType(pf.wgm));
    }

    if (!VersionUtilities.isSemVer(pf.publishedIg.getVersion(), false)) {
      if (settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD) {
        throw new Error("The version "+ pf.publishedIg.getVersion()+" is not a valid semantic version so cannot be published in the ci-build");
      } else {
        log("The version "+ pf.publishedIg.getVersion()+" is not a valid semantic version so cannot be published in the ci-build");
        igf.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, "ImplementationGuide.version", "The version "+ pf.publishedIg.getVersion()+" is not a valid semantic version and will not be acceptible to the ci-build, nor will it be a valid vesion in the NPM package system", ValidationMessage.IssueSeverity.WARNING));
      }
    }
    String id = pf.npmName;
    if (pf.npmName.startsWith("hl7.")) {
      if (!id.matches("[A-Za-z0-9\\-\\.]{1,64}"))
        throw new FHIRException("The generated ID is '"+id+"' which is not valid");
      FetchedResource r = fetchByResource("ImplementationGuide", pf.publishedIg.getId());
      pf.publishedIg.setId(id);
      pf.publishedIg.setUrl(pf.igpkp.getCanonical()+"/ImplementationGuide/"+id);
      if (r != null) { // it better be....
        r.setId(id);
        r.getElement().getNamedChild("id").setValue(id);
        r.getElement().getNamedChild("url").setValue(pf.publishedIg.getUrl());
      }
    } else if (!id.equals(pf.publishedIg.getId()))
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, "ImplementationGuide.id", "The Implementation Guide Resource id should be "+id, ValidationMessage.IssueSeverity.WARNING));

    pf.packageInfo = new PackageInformation(pf.packageId(), pf.publishedIg.getVersion(), pf.context.getFHIRVersion(), new Date(), pf.publishedIg.getName(), pf.igpkp.getCanonical(), settings.getTargetOutput());

    // Cql Compile
    pf.cql = new CqlSubSystem(pf.npmList, pf.binaryPaths, new CqlResourceLoader(pf.version), this, pf.context.getUcumService(), pf.packageId(), pf.igpkp.getCanonical());
    if (pf.binaryPaths.size() > 0) {
      pf.cql.execute();
    }
    pf.fetcher.setRootDir(pf.rootDir);
    pf.loadedIds = new HashMap<>();
    pf.duplicateInputResourcesDetected = false;
    loadCustomResources();

    if (settings.getSourceDir() != null || pf.igpkp.isAutoPath()) {
      loadResources(igf);
    }
    loadSpreadsheets(igf);
    loadMappings(igf);
    loadBundles(igf);
    loadTranslationSupplements(igf);

    checkCustomResourceExamples();
    // now that the pages are known, the snapshots the context generates can link to them
    List<ProfileUtilities.TargetPageSet> targetPageSets = new ArrayList<>();
    for (SpecMapManager map : this.pf.specMaps) {
      targetPageSets.add(map.asTargetPageSet());
    }
    pf.context.setSnapshotGenerator(new SnapshotGenerator(pf.suppressedMappings, pageTargets(), targetPageSets));

    loadConformance1(true);
    for (String s : pf.resourceFactoryDirs) {
      PublisherUtils.clearFolder(s);
    }
    if (!pf.testDataFactories.isEmpty()) {
      processFactories(pf.testDataFactories);
    }
    loadResources2(igf);

    loadConformance1(false);

    int i = 0;
    Set<String> resLinks = new HashSet<>();
    for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent res : pf.publishedIg.getDefinition().getResourceList()) {
      if (!res.hasReference()) {
        throw new Exception("Missing source reference on a resource in the IG with the name '"+res.getName()+"' (index = "+i+")");
      } else if (!res.getReference().hasReference()) {
        throw new Exception("Missing source reference.reference on a resource in the IG with the name '"+res.getName()+"' (index = "+i+")");
      } else if (resLinks.contains(res.getReference().getReference())) {
        throw new Exception("Duplicate source reference '"+res.getReference().getReference()+"' on a resource in the IG with the name '"+res.getName()+"' (index = "+i+")");
      } else {
        resLinks.add(res.getReference().getReference());
      }
      i++;
      FetchedFile f = null;
      if (!this.pf.bndIds.contains(res.getReference().getReference()) && !res.hasUserData(UserDataNames.pub_loaded_resource)) {
        logDebugMessage(LogCategory.INIT, "Load "+res.getReference());
        f = this.pf.fetcher.fetch(res.getReference(), igf);
        if (!f.hasTitle() && res.getName() != null)
          f.setTitle(res.getName());
        boolean rchanged = noteFile(res, f);
        if (rchanged) {
          if (res.hasExtension(ExtensionDefinitions.EXT_BINARY_FORMAT_NEW)) {
            loadAsBinaryResource(f, f.addResource(f.getName()), res, res.getExtensionString(ExtensionDefinitions.EXT_BINARY_FORMAT_NEW), "listed in IG");
          } else if (res.hasExtension(ExtensionDefinitions.EXT_BINARY_FORMAT_OLD)) {
            loadAsBinaryResource(f, f.addResource(f.getName()), res, res.getExtensionString(ExtensionDefinitions.EXT_BINARY_FORMAT_OLD), "listed in IG");
          } else {
            loadAsElementModel(f, f.addResource(f.getContentType()), res, false, "listed in IG");
          }
          if (res.hasExtension(ExtensionDefinitions.EXT_BINARY_LOGICAL)) {
            f.setLogical(res.getExtensionString(ExtensionDefinitions.EXT_BINARY_LOGICAL));
          }
        }
      }
      if (res.hasProfile()) {
        if (f != null && f.getResources().size()!=1)
          throw new Exception("Can't have an exampleFor unless the file has exactly one resource");
        FetchedResource r = res.hasUserData(UserDataNames.pub_loaded_resource) ? (FetchedResource) res.getUserData(UserDataNames.pub_loaded_resource) : f.getResources().get(0);
        if (r == null)
          throw new Exception("Unable to resolve example canonical " + res.getProfileList().get(0).asStringValue());
        this.pf.examples.add(r);
        String ref = res.getProfileList().get(0).getValueAsString();
        if (Utilities.isAbsoluteUrl(ref)) {
          r.setExampleUri(stripVersion(ref));
        } else {
          r.setExampleUri(Utilities.pathURL(this.pf.igpkp.getCanonical(), ref));
        }
        // Redo this because we now have example information
        if (f!=null)
          this.pf.igpkp.findConfiguration(f, r);
      }
      // TestPlan Check
      if (res.hasReference() && res.getReference().hasReference() && res.getReference().getReference().contains("TestPlan/")) {
        if (f == null) {
          f = this.pf.fetcher.fetch(res.getReference(), igf);
        }
        if (f != null) {
          FetchedResource r = res.hasUserData(UserDataNames.pub_loaded_resource) ? (FetchedResource) res.getUserData(UserDataNames.pub_loaded_resource) : f.getResources().get(0);
          if (r != null) {
            this.pf.testplans.add(r);
            try {
              Element t = r.getElement();
              if (t != null) {
                // Set title of TestPlan FetchedResource
                String tsTitle = t.getChildValue("title");
                if (tsTitle != null) {
                  r.setTitle(tsTitle);
                }
                // Add TestPlan scope references
                List<Element> profiles = t.getChildrenByName("scope");
                if (profiles != null) {
                  for (Element profile : profiles) {
                    String tp = profile.getChildValue("reference");
                    if (tp != null && !tp.isEmpty()) {
                      r.addTestArtifact(tp);
                    }
                  }
                }
              }
            }
            catch(Exception e) {
              this.pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, r.fhirType()+"/"+r.getId(), "Unable to load TestPlan resource " + r.getUrlTail(), ValidationMessage.IssueSeverity.ERROR));
            }
          }
        }
      }
      // TestScript Check
      if (res.hasReference() && res.getReference().hasReference() && res.getReference().getReference().contains("TestScript/")) {
        if (f == null) {
          f = this.pf.fetcher.fetch(res.getReference(), igf);
        }
        if (f != null) {
          FetchedResource r = res.hasUserData(UserDataNames.pub_loaded_resource) ? (FetchedResource) res.getUserData(UserDataNames.pub_loaded_resource) : f.getResources().get(0);
          if (r != null) {
            this.pf.testscripts.add(r);
            try {
              Element t = r.getElement();
              if (t != null) {
                // Set title of TestScript FetchedResource
                String tsTitle = t.getChildValue("title");
                if (tsTitle != null) {
                  r.setTitle(tsTitle);
                }
                // Add TestScript.profile references
                List<Element> profiles = t.getChildrenByName("profile");
                if (profiles != null) {
                  for (Element profile : profiles) {
                    String tp = profile.getChildValue("reference");
                    if (tp != null && !tp.isEmpty()) {
                      // R4 profile reference check
                      r.addTestArtifact(tp);
                    }
                    else {
                      // R5+ profile canonical check
                      tp = profile.getValue();
                      if (tp != null && !tp.isEmpty()) {
                        r.addTestArtifact(tp);
                      }
                    }
                  }
                }
                // Add TestScript.scope.artifact references
                List<Element> scopes = t.getChildrenByName("scope");
                if (scopes != null) {
                  for (Element scope : scopes) {
                    String tsa = scope.getChildValue("artifact");
                    if (tsa != null && !tsa.isEmpty()) {
                      r.addTestArtifact(tsa);
                    }
                  }
                }
                // Add TestScript extension for scope references
                List<Element> extensions = t.getChildrenByName("extension");
                if (extensions != null) {
                  for (Element extension : extensions) {
                    String url = extension.getChildValue("url");
                    if (url != null && url.equals("http://hl7.org/fhir/StructureDefinition/scope")) {
                      r.addTestArtifact(extension.getChildValue("valueCanonical"));
                    }
                  }
                }
              }
            }
            catch(Exception e) {
              this.pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, r.fhirType()+"/"+r.getId(), "Unable to load test resource " + r.getUrlTail(), ValidationMessage.IssueSeverity.ERROR));
            }
          }
        }
      }
    }
    if (pf.duplicateInputResourcesDetected) {
      throw new Error("Unable to continue because duplicate input resources were identified");
    }

    loadConformance1(false);
    for (PageFactory pf : pf.pageFactories) {
      pf.execute(this.pf.rootDir, this.pf.publishedIg);
    }

    // load static pages
    loadPrePages();
    loadPages();

    if (pf.publishedIg.getDefinition().hasPage())
      loadIgPages(pf.publishedIg.getDefinition().getPage(), pf.igPages);

    for (FetchedFile f: pf.fileList) {
      for (FetchedResource r: f.getResources()) {
        this.pf.resources.put(this.pf.igpkp.doReplacements(this.pf.igpkp.getLinkFor(r, false), r, null, null), r);
      }
    }

    for (PublisherUtils.JsonDependency dep : pf.jsonDependencies) {
      ImplementationGuide.ImplementationGuideDependsOnComponent d = null;
      for (ImplementationGuide.ImplementationGuideDependsOnComponent t : pf.publishedIg.getDependsOnList()) {
        if (dep.getCanonical().equals(t.getUri()) || dep.getNpmId().equals(t.getPackageId())) {
          d = t;
          break;
        }
      }
      if (d == null) {
        d = pf.publishedIg.addDependsOn();
        d.setUri(dep.getCanonical());
        d.setVersion(dep.getVersion());
        d.setPackageId(dep.getNpmId());
      } else {
        d.setVersion(dep.getVersion());
      }
    }

    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : pf.publishedIg.getDependsOnList()) {
      if (!dep.hasPackageId()) {
        dep.setPackageId(pf.pcm.getPackageId(determineCanonical(dep.getUri(), null)));
      }
      if (!dep.hasPackageId())
        throw new FHIRException("Unknown package id for "+dep.getUri());
    }
    ImplementationGuide baseVig = pf.publishedIg.copy(Base.COPY_DATA);
    preserveAliasUserData(pf.publishedIg, baseVig);
    applyPerVersionDeps(baseVig, pf.version, pf.version);
    pf.effectiveBaseIg = baseVig;
    pf.npm = new NPMPackageGenerator(pf.packageId(), Utilities.path(pf.outputDir, "package.tgz"), pf.igpkp.getCanonical(), targetUrl(), PackageGenerator.PackageType.IG, baseVig, pf.getExecTime().getTime(), relatedIgMap(), !settings.isPublishing());

    pf.publishedIg.getDependsOnList().removeIf(d -> d.hasExtension(ExtensionDefinitions.EXT_IGDEP_NO_SAVE)); // work around for THO dependency issue
    pf.sourceIg.getDependsOnList().removeIf(d -> d.hasExtension(ExtensionDefinitions.EXT_IGDEP_NO_SAVE)); // work around for THO dependency issue
    pf.effectiveBaseIg.getDependsOnList().removeIf(d -> d.hasExtension(ExtensionDefinitions.EXT_IGDEP_NO_SAVE)); // work around for THO dependency issue

    for (String v : pf.generateVersions) {
      ImplementationGuide vig = pf.publishedIg.copy(Base.COPY_DATA);
      preserveAliasUserData(pf.publishedIg, vig);
      checkIgDeps(vig, v);
      pf.effectiveVersionIgs.put(v, vig);
      String vSuffix = suffixName(v);
      pf.vnpms.put(v, new NPMPackageGenerator(pf.packageId()+"."+vSuffix, Utilities.path(pf.outputDir, pf.basePackageId()+"."+vSuffix+".tgz"),
              pf.igpkp.getCanonical(), targetUrl(), PackageGenerator.PackageType.IG,  vig, pf.getExecTime().getTime(), relatedIgMap(), !settings.isPublishing(), canonicalVersion(v)));
    }
    if (isNewML()) {
      for (String l : allLangs()) {
        ImplementationGuide vig = (ImplementationGuide) pf.langUtils.copyToLanguage(pf.publishedIg, l, true, pf.defaultTranslationLang, igf.getErrors());
        preserveAliasUserData(pf.publishedIg, vig); // copyToLanguage() copies the resource, which drops the transient npm-alias marker
        pf.lnpms.put(l, new NPMPackageGenerator(pf.packageId()+"."+l, Utilities.path(pf.outputDir, pf.basePackageId()+"."+l+".tgz"),
                pf.igpkp.getCanonical(), targetUrl(), PackageGenerator.PackageType.IG, vig, pf.getExecTime().getTime(), relatedIgMap(), !settings.isPublishing(), pf.context.getFHIRVersion()));
      }
    }

    pf.rc = new RenderingContext(pf.context, pf.rendererFactory, pf.markdownEngine, ValidationOptions.defaults(), checkAppendSlash(pf.specPath), "", locale, RenderingContext.ResourceRendererMode.TECHNICAL, RenderingContext.GenerationRules.IG_PUBLISHER);
    pf.rc.setTemplateProvider(pf.templateProvider);
    pf.rc.getMappingSpaces().putAll(pf.mappingSpaces);
    pf.rc.setServices(pf.validator.getExternalHostServices());
    pf.rc.setDestDir(Utilities.path(pf.tempDir));
    pf.rc.setProfileUtilities(new ProfileUtilities(pf.context, new ArrayList<ValidationMessage>(), pf.igpkp));
    pf.rc.getProfileUtilities().setXver(pf.xver);
    pf.rc.setQuestionnaireMode(RenderingContext.QuestionnaireRendererMode.TREE);
    pf.rc.getCodeSystemPropList().addAll(pf.codeSystemProps);
    pf.rc.setParser(getTypeLoader(pf.version));
    pf.rc.addLink(RenderingContext.KnownLinkType.SELF, settings.getTargetOutput());
    pf.rc.setFixedFormat(pf.fixedFormat);
    pf.rc.setDebug(settings.isDebug());
    pf.module.defineTypeMap(pf.rc.getTypeMap());
    pf.rc.setDateFormatString(pf.fmtDate);
    pf.rc.setDateTimeFormatString(pf.fmtDateTime);
    pf.rc.setChangeVersion(pf.versionToAnnotate);
    pf.rc.setShowSummaryTable(false);
    pf.rc.setInferResourceConformance(pf.inferResourceConformance);
    pf.rc.setWcagConformant(pf.isWcagConformant());
    for (SpecMapManager map : this.pf.specMaps) {
      pf.rc.getProfileUtilities().getTargetPageSets().add(map.asTargetPageSet());
    }
    // resources aren't structurally changed once they are loaded, so analysis done while rendering them can be kept
    pf.rc.setCacheResourceAnalysis(true);
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getResource() instanceof CanonicalResource) {
          CanonicalResource cr = (CanonicalResource) r.getResource();
          this.pf.rc.getNamedLinks().put(cr.getName(), new StringPair(cr.getWebPath(), cr.present()));
          this.pf.rc.getNamedLinks().put(cr.getUrl(), new StringPair(cr.getWebPath(), cr.present()));
          this.pf.rc.getNamedLinks().put(cr.getVersionedUrl(), new StringPair(cr.getWebPath(), cr.present()));
        }
      }
    }
    pf.signer = new PublisherSigner(pf.context, pf.rootDir, pf.rc.getTerminologyServiceOptions());
    pf.rcLangs = new RenderingContext.RenderingContextLangs(pf.rc);
    for (String l : allLangs()) {
      RenderingContext lrc = pf.rc.copy(false);
      lrc.setLocale(Locale.forLanguageTag(l));
      pf.rcLangs.seeLang(l, lrc);
    }
    pf.r4tor4b = new R4ToR4BAnalyser(pf.rc, isNewML());
    if (pf.context != null) {
      pf.r4tor4b.setContext(pf.context);
    }
    for (String s : pf.r4Exclusions) {
      pf.r4tor4b.markExempt(s, true);
    }
    for (String s : pf.r4bExclusions) {
      pf.r4tor4b.markExempt(s, false);
    }
    if (VersionUtilities.isR5Plus(pf.version) && !pf.generateVersions.isEmpty()) {
      pf.cvAnalyser = new CrossVersionAnalyser();
      pf.cvAnalyser.setContext(pf.context);
      pf.cvAnalyser.setTargets(pf.generateVersions);
    }
    pf.realmRules = makeRealmBusinessRules();
    pf.previousVersionComparator = makePreviousVersionComparator();
    pf.ipaComparator = makeIpaComparator();
    pf.ipsComparator = makeIpsComparator();
    //    rc.setTargetVersion(pubVersion);

    if (pf.igMode) {
      boolean failed = false;
      CommaSeparatedStringBuilder b = new CommaSeparatedStringBuilder();
      // sanity check: every specified resource must be loaded, every loaded resource must be specified
      for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent r : pf.publishedIg.getDefinition().getResourceList()) {
        b.append(r.getReference().getReference());
        if (!r.hasUserData(UserDataNames.pub_loaded_resource)) {
          log("Resource "+r.getReference().getReference()+" not loaded");
          failed = true;
        }
      }
      for (FetchedFile f : pf.fileList) {
        f.start("load-configure");
        try {
          for (FetchedResource r : f.getResources()) {
            ImplementationGuide.ImplementationGuideDefinitionResourceComponent rg = findIGReference(r.fhirType(), r.getId());
            if (!"ImplementationGuide".equals(r.fhirType()) && rg == null) {
              log("Resource "+r.fhirType()+"/"+r.getId()+" not defined");
              failed = true;
            }
            if (rg != null) {
              if (r.getElement().hasExtension(ExtensionDefinitions.EXT_RESOURCE_NAME)) {
                rg.setName(r.getElement().getExtensionValue(ExtensionDefinitions.EXT_RESOURCE_NAME).primitiveValue());
                r.getElement().removeExtension(ExtensionDefinitions.EXT_RESOURCE_NAME);
              } else if (r.getElement().hasExtension(ExtensionDefinitions.EXT_ARTIFACT_NAME)) {
                rg.setName(r.getElement().getExtensionValue(ExtensionDefinitions.EXT_ARTIFACT_NAME).primitiveValue());
              } else if (!rg.hasName()) {
                if (r.getElement().hasChildren("title")) {
                  rg.setName(r.getElement().getChildValue("title"));
                } else if (r.getElement().hasChildren("name") && r.getElement().getNamedChildSingle("name", false).isPrimitive()) {
                  rg.setName(r.getElement().getChildValue("name"));
                } else if ("Bundle".equals(r.getElement().getName())) {
                  // If the resource is a document Bundle, get the title from the Composition
                  List<Element> entryList = r.getElement().getChildren("entry");
                  if (entryList != null && !entryList.isEmpty()) {
                    Element resource = entryList.get(0).getNamedChild("resource");
                    if (resource != null) {
                      rg.setName(resource.getChildValue("title") + " (Bundle)");
                    }
                  }
                }
              }
              if (r.getElement().hasExtension(ExtensionDefinitions.EXT_RESOURCE_DESC)) {
                rg.setDescription(r.getElement().getExtensionValue(ExtensionDefinitions.EXT_RESOURCE_DESC).primitiveValue());
                r.getElement().removeExtension(ExtensionDefinitions.EXT_RESOURCE_DESC);
              } else if (r.getElement().hasExtension(ExtensionDefinitions.EXT_ARTIFACT_DESC)) {
                rg.setDescription(r.getElement().getExtensionValue(ExtensionDefinitions.EXT_ARTIFACT_DESC).primitiveValue());
              } else if (!rg.hasDescription()) {
                if (r.getElement().hasChildren("description")) {
                  Element descriptionElement = r.getElement().getNamedChildSingle("description", false);
                  if (descriptionElement.hasValue()) {
                    rg.setDescription(r.getElement().getChildValue("description").trim());
                  }
                  else {
                    if (descriptionElement.hasChildren("text")) {
                      Element textElement = descriptionElement.getNamedChildSingle("text", false);
                      if (textElement.hasValue()) {
                        rg.setDescription(textElement.getValue().trim());
                      }
                    }
                  }
                }
              }
              if (rg.hasDescription()) {
                String desc = rg.getDescription();
                String descNew = pf.rc.getProfileUtilities().processRelativeUrls(desc, "", this.pf.igpkp.specPath(), this.pf.context.getResourceNames(), pageTargets(), false);
                if (!desc.equals(descNew)) {
                  rg.setDescription(descNew);
                  //                System.out.println("change\r\n"+desc+"\r\nto\r\n"+descNew);
                }
              }
              // for the database layer later
              r.setResourceName(rg.getName());
              r.setResourceDescription(rg.getDescription());

              if (!rg.getIsExample()) {
                // If the instance declares a profile that's got the same canonical base as this IG, then the resource is an example of that profile
                Set<String> profiles = new HashSet<String>();
                if (r.getElement().hasChild("meta")) {
                  for (Element p : r.getElement().getChildren("meta").get(0).getChildren("profile")) {
                    if (!profiles.contains(p.getValue()))
                      profiles.add(p.getValue());
                  }
                }
                if (r.getElement().getName().equals("Bundle")) {
                  for (Element entry : r.getElement().getChildren("entry")) {
                    for (Element entres : entry.getChildren("resource")) {
                      if (entres.hasChild("meta")) {
                        for (Element p : entres.getChildren("meta").get(0).getChildren("profile")) {
                          if (!profiles.contains(p.getValue()))
                            profiles.add(p.getValue());
                        }
                      }
                    }
                  }
                }
                if (profiles.isEmpty()) {
                  profiles.addAll(r.getStatedProfiles());
                }
                for (String p : profiles) {
                  // Ideally we'd want to have *all* of the profiles listed as examples, but right now we can only have one, so we just overwrite and take the last.
                  if (p.startsWith(this.pf.igpkp.getCanonical()+"/StructureDefinition")) {
                    rg.getProfileList().add(new CanonicalType(p));
                    if (rg.getName()==null) {
                      String name = String.join(" - ", rg.getReference().getReference().split("/"));
                      rg.setName("Example " + name);
                    }
                    this.pf.examples.add(r);
                    r.setExampleUri(p);
                    this.pf.igpkp.findConfiguration(f, r);
                  }
                }
              }
            }
          }
        } finally {
          f.finish("load-configure");
        }
      }
      if (failed) {
        log("Resources: "+b.toString());
        throw new Exception("Invalid - see reasons"); // if this ever happens, it's a programming issue....
      }
    }
    logDebugMessage(LogCategory.INIT, "Loaded Files: "+ pf.fileList.size());
    for (FetchedFile f : pf.fileList) {
      logDebugMessage(LogCategory.INIT, "  "+f.getTitle()+" - "+f.getResources().size()+" Resources");
      for (FetchedResource r : f.getResources()) {
        logDebugMessage(LogCategory.INIT, "    "+r.fhirType()+"/"+r.getId());
      }

    }

    if (isNewML()) {
      List<LanguageFileProducer.TranslationUnit> translations = findTranslations(pf.publishedIg.fhirType(), pf.publishedIg.getId(), igf.getErrors());
      if (translations != null) {
        pf.langUtils.importFromTranslations(pf.publishedIg, translations, igf.getErrors());
      }
    }
    Map<String, String> ids = new HashMap<>();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (isBasicResource(r)) {
          if (ids.containsKey(r.getId())) {
            f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.DUPLICATE, r.fhirType(), "Because this resource is converted to a Basic resource in the package, its id clashes with "+ids.get(r.getId())+". One of them will need a different id.", ValidationMessage.IssueSeverity.ERROR));
          }
          ids.put(r.getId(), r.fhirType()+"/"+r.getId()+" from "+f.getPath());
        }
      }
    }
    pf.extensionTracker.scan(pf.publishedIg);
    finishLoadingCustomResources();
    return igf;
  }

  private void checkCustomResourceExamples() {

    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        StructureDefinition sd = r.getElement().getProperty().getStructure();
        if (ExtensionUtilities.readBoolExtension(sd, ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE)) {
//          FetchedResource defn = (FetchedResource) sd.getUserData(UserDataNames.pub_source_filename);
          r.getFoundProfiles().add(sd.getUrl());
        }
      }
    }
  }

  private boolean noteFile(String key, FetchedFile file) {
    pf.resourceFileNames.add(file.getPath()); // whether or not it's changed, this file is a resource, and is not also a page
    FetchedFile existing = pf.altMap.get(key);
    if (existing == null || existing.getTime() != file.getTime() || existing.getHash() != file.getHash()) {
      pf.fileList.add(file);
      pf.altMap.put(key, file);
      addFile(file, false);
      return true;
    } else {
      for (FetchedFile f : pf.fileList) {
        if (file.getPath().equals(f.getPath())) {
          throw new Error("Attempt to process the same source resource twice: "+file.getPath());
        }
      }
      pf.fileList.add(existing); // this one is already parsed
      return false;
    }
  }


  private void finishLoadingCustomResources() {
    for (StructureDefinition sd : pf.customResources) {
      FetchedResource r = findLoadedStructure(sd);
      if (r == null) {
        System.out.println("Custom Resource "+sd.getId()+" not loaded normally");
        System.exit(1);
      } else {
        sd.setWebPath(pf.igpkp.getDefinitionsName(r));
        // also mark this as a custom resource
        r.getResource().setUserData(UserDataNames.loader_custom_resource, "true");
      }
    }
  }

  private FetchedResource findLoadedStructure(StructureDefinition sd) {
    for (var f : pf.fileList) {
      for (var r : f.getResources()) {
        if (r.fhirType().equals("StructureDefinition") && r.getId().equals(sd.getId())) {
          return r;
        }
      }
    }
    return null;
  }


  private boolean isBasicResource(FetchedResource r) {
    return "Basic".equals(r.fhirType())|| Utilities.existsInList(r.fhirType(), VersionUtilities.isR4BVer(pf.context.getFHIRVersion()) ? SpecialTypeHandler.SPECIAL_TYPES_4B : SpecialTypeHandler.SPECIAL_TYPES_OTHER);
  }


  private List<LanguageFileProducer.TranslationUnit> findTranslations(String fhirType, String id, List<ValidationMessage> messages) throws IOException {
    List<LanguageFileProducer.TranslationUnit> res = null;

    String base = fhirType+"-"+id;
    String tbase = fhirType+"-$all";
    for (String dir : pf.translationSources) {
      File df = ManagedFileAccess.file(Utilities.path(pf.rootDir, dir));
      if (df.exists()) {
        // sorted, so that translations come in the same order on every machine: File.list() makes no promise
        // about the order, and the translation extensions are made in the order the units are found
        String[] names = df.list();
        Arrays.sort(names);
        for (String fn : names) {
          if ((fn.startsWith(base+".") || fn.startsWith(base+"-") || fn.startsWith(base+"_")) ||
                  (fn.startsWith(tbase+".") || fn.startsWith(tbase+"-") || fn.startsWith(tbase+"_"))) {
            LanguageFileProducer lp = null;
            String lang = findLang(fn, dir);
            switch (Utilities.getFileExtension(fn)) {
              case "po":
                if (lang == null) {
                  throw new Error("Unable to determine language from filename for "+Utilities.path(pf.rootDir, dir, fn));
                }
                lp = new PoGetTextProducer(lang);
                break;
              case "xliff":
                lp = new XLIFFProducer();
                break;
              case "json":
                lp = new JsonLangFileProducer();
                break;
            }
            if (lp != null) {
              if (res == null) {
                res = new ArrayList<>();
              }
              File f = ManagedFileAccess.file(Utilities.path(this.pf.rootDir, dir, fn));
              this.pf.usedLangFiles.add(f.getAbsolutePath());
              if (!Utilities.noString(FileUtilities.fileToString(f).trim())) {
                try {
                  FileInputStream s = ManagedFileAccess.inStream(f);
                  try {
                    res.addAll(lp.loadSource(s));
                  } finally {
                    s.close();
                  }
                } catch (Exception e) {
                  messages.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, fhirType, "Error loading "+f.getAbsolutePath()+": "+e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
                }
              }
            }
          }
        }
      }
    }
    return res;
  }


  private String findLang(String fn, String dir) {
    Set<String> codes = new HashSet<>();
    for (String l : allLangs()) {
      codes.add(l);
    }
    for (Path part : Paths.get(dir)) {
      if (codes.contains(part.toString())) {
        return part.toString();
      }
    }
    for (String s : fn.split("\\-")) {
      if (codes.contains(s)) {
        return s;
      }
    }
    return null;
  }

  private RealmBusinessRules makeRealmBusinessRules() {
    if (pf.expectedJurisdiction != null && pf.expectedJurisdiction.getCode().equals("US")) {
      return new USRealmBusinessRules(pf.context, pf.version, pf.tempDir, pf.igpkp.getCanonical(), pf.igpkp, pf.rc, pf.publishedIg);
    } else {
      return new NullRealmBusinessRules(pf.igrealm);
    }
  }

  private PreviousVersionComparator makePreviousVersionComparator() throws IOException {
    if (isTemplate()) {
      return null;
    }
    if (pf.comparisonVersions == null) {
      pf.comparisonVersions = new ArrayList<>();
      pf.comparisonVersions.add("{last}");
    }
    return new PreviousVersionComparator(pf.context, pf.version, pf.businessVersion != null ? pf.businessVersion : pf.sourceIg == null ? null : pf.sourceIg.getVersion(), pf.rootDir, pf.tempDir, pf.igpkp.getCanonical(), pf.igpkp, pf.logger, pf.comparisonVersions, pf.versionToAnnotate, pf.rc);
  }


  private IpaComparator makeIpaComparator() throws IOException {
    if (isTemplate()) {
      return null;
    }
    if (pf.ipaComparisons == null) {
      return null;
    }
    return new IpaComparator(pf.context, pf.rootDir, pf.tempDir, pf.igpkp, pf.logger, pf.ipaComparisons, pf.rc);
  }

  private IpsComparator makeIpsComparator() throws IOException {
    if (isTemplate()) {
      return null;
    }
    if (pf.ipsComparisons == null) {
      return null;
    }
    return new IpsComparator(pf.context, pf.rootDir, pf.tempDir, pf.igpkp, pf.logger, pf.ipsComparisons, pf.rc);
  }

  private void checkIgDeps(ImplementationGuide vig, String ver) {
    applyPerVersionDeps(vig, ver, pf.context.getFHIRVersion());
  }

  /**
   * A stable key used for all FHIR-version <i>matching</i> (generate-version tokens,
   * {@code EXT_IG_DEP_VERSION.fhirVersion}, resource inclusion targets). Folds every spelling of a
   * version onto its family: {@code 4.0}/{@code 4.0.1}/{@code r4} -&gt; {@code r4},
   * {@code 4.3}/{@code 4.3.0}/{@code r4b} -&gt; {@code r4b}, {@code 5.0.0}/{@code r5} -&gt; {@code r5}.
   * <p>
   * NB: {@code VersionUtilities.versionFromCode} is deliberately <b>not</b> used as the match key -
   * it leaves {@code 4.0}/{@code 4.3} unexpanded (does not yield {@code 4.0.1}/{@code 4.3.0}), so it
   * cannot reliably equate an author's {@code generate-version 4.0} with an extension
   * {@code fhirVersion 4.0.1}. Family-name folding via {@code getNameForVersion} does.
   */
  public static String canonicalTarget(String token) {
    return VersionUtilities.getNameForVersion(token).toLowerCase();
  }

  /**
   * Null-safe counterpart of {@link #canonicalTarget} for <b>author-supplied</b> version tokens
   * (the {@code generate-version} parameter and {@code EXT_IG_DEP_VERSION.fhirVersion}). Returns the
   * lowercased family ({@code r2}..{@code r6}) for a recognised version, or {@code null} when the
   * token is non-semver (so {@code getNameForVersion} throws) <b>or</b> resolves to the unknown
   * family {@code "R?"} (e.g. {@code 4.2.0}). Never throws. {@link #canonicalTarget} itself is left
   * unchanged so build-internal (already-validated) callers keep their current behaviour.
   */
  public static String canonicalTargetOrNull(String token) {
    try {
      String name = VersionUtilities.getNameForVersion(token);
      if (name == null || "R?".equals(name)) {
        return null;
      }
      return name.toLowerCase();
    } catch (Exception e) {
      return null;
    }
  }

  /**
   * Validates an author-supplied FHIR version token, returning a {@link ValidationMessage} to report
   * (or {@code null} when the token is a recognised version). A {@code generate-version} token that
   * cannot be resolved is an {@link ValidationMessage.IssueSeverity#ERROR}
   * ({@link PublisherMessageIds#GENERATE_VERSION_UNKNOWN}) - that target is skipped; an unresolved
   * {@code EXT_IG_DEP_VERSION.fhirVersion} is a {@link ValidationMessage.IssueSeverity#WARNING}
   * ({@link PublisherMessageIds#DEPENDENCY_VERSION_UNKNOWN}) - the version-specific override is
   * ignored and the dependency keeps its default (legacy) behaviour.
   */
  static ValidationMessage versionTokenIssue(String token, String path, boolean isGenerateVersion) {
    if (canonicalTargetOrNull(token) != null) {
      return null;
    }
    if (isGenerateVersion) {
      return new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, path,
          "generate-version '"+token+"' is not a recognised FHIR version; expected one of r2/r3/r4/r4b/r5/r6 "
          + "(or an equivalent numeric code such as 4.0.1). No package is generated for this token.",
          ValidationMessage.IssueSeverity.ERROR).setMessageId(PublisherMessageIds.GENERATE_VERSION_UNKNOWN);
    } else {
      return new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, path,
          "dependency fhirVersion '"+token+"' is not a recognised FHIR version; expected one of r2/r3/r4/r4b/r5/r6 "
          + "(or an equivalent numeric code such as 4.0.1). The version-specific override is ignored and the dependency keeps its default behaviour.",
          ValidationMessage.IssueSeverity.WARNING).setMessageId(PublisherMessageIds.DEPENDENCY_VERSION_UNKNOWN);
    }
  }

  /**
   * Emits one {@link PublisherMessageIds#DEPENDENCY_VERSION_UNKNOWN} warning per unresolved
   * {@code EXT_IG_DEP_VERSION.fhirVersion} across the IG's {@code dependsOn} entries. Run once at
   * load time so the author is told about a typo'd override token rather than the override being
   * silently ignored - and so the warning is not multiplied per generated version.
   */
  static void validateDependencyVersionTokens(ImplementationGuide ig, List<ValidationMessage> errors) {
    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : ig.getDependsOnList()) {
      String path = "ImplementationGuide.dependsOn["+(dep.hasPackageId() ? dep.getPackageId() : dep.getId())+"]";
      for (Extension ext : dep.getExtensionsByUrl(EXT_IG_DEP_VERSION)) {
        String fv = ExtensionUtilities.readStringExtension(ext, "fhirVersion");
        if (fv != null) {
          ValidationMessage vm = versionTokenIssue(fv, path, false);
          if (vm != null) {
            errors.add(vm);
          }
        }
      }
    }
  }

  /**
   * Lowercase short name ({@code r4}/{@code r4b}/{@code r5}) of a version, used only for the legacy
   * package-id suffix rename - never as a match key.
   */
  static String suffixName(String token) {
    return VersionUtilities.getNameForVersion(token).toLowerCase();
  }

  /**
   * The canonical full version ({@code 4.0.1}/{@code 4.3.0}/{@code 5.0.0}) for a
   * generate-version token, folding numeric short forms ({@code 4.0}/{@code 4.3}) and
   * symbolic spellings ({@code r4}/{@code r4b}/{@code r5}) onto the family's canonical
   * version. Used only where a concrete FHIRVersion/package fhirVersion is stamped -
   * never as a match key.
   */
  static String canonicalVersion(String token) {
    return VersionUtilities.versionFromCode(canonicalTarget(token));
  }

  /**
   * Whether a {@code dependsOn} entry applies to the given (canonical, see {@link #canonicalTarget})
   * FHIR version:
   * <ul>
   *   <li>no {@code EXT_IG_DEP_VERSION} occurrences -&gt; applies to every version (legacy behaviour);</li>
   *   <li>an occurrence matching {@code canonicalVer} -&gt; applies unless that occurrence is {@code use=remove};</li>
   *   <li>occurrences present but none matches -&gt; version-scoped, so it does <b>not</b> apply.</li>
   * </ul>
   * This single predicate is consulted at every {@code dependsOn} consumer (the dependency load loop,
   * base/variant package generation, the dependency table, and the publication check) so a
   * version-scoped entry is never loaded, validated, rendered, or packaged for a version it does not
   * apply to.
   */
  public static boolean isDepApplicableForVersion(ImplementationGuide.ImplementationGuideDependsOnComponent dep, String canonicalVer) {
    List<Extension> occurrences = dep.getExtensionsByUrl(EXT_IG_DEP_VERSION);
    boolean anyResolvable = false;
    for (Extension ext : occurrences) {
      String fv = ExtensionUtilities.readStringExtension(ext, "fhirVersion");
      String depVer = fv == null ? null : canonicalTargetOrNull(fv);
      if (depVer == null) {
        continue; // unresolvable/typo'd fhirVersion - treat the occurrence as absent (never throw)
      }
      anyResolvable = true;
      if (depVer.equals(canonicalVer)) {
        return !"remove".equals(ExtensionUtilities.readStringExtension(ext, "use"));
      }
    }
    // no occurrences, or none resolvable -> legacy behaviour: applies to every version
    return !anyResolvable;
  }

  /**
   * Re-apply the {@link UserDataNames#IG_DEP_ALIASED} marker onto {@code to}'s {@code dependsOn}
   * entries wherever the corresponding entry in {@code from} carries it.
   * <p>
   * The marker is transient {@code userData} set at load time (see the {@code @npm:} alias parsing
   * in {@link #loadIg}); it tells {@code NPMPackageGenerator} to emit {@code <id>@npm:<packageId>}
   * in the generated {@code package.json} rather than the bare {@code packageId}. A plain
   * {@link ImplementationGuide#copy()} performed before rendering (when {@code Base.copyUserData}
   * is still {@code false}) silently drops it, so every per-version/base copy must restore it or the
   * emitted package manifests lose their npm aliases.
   * <p>
   * Must be called <em>immediately</em> after the copy, before {@link #applyPerVersionDeps} (or
   * {@code checkIgDeps}) mutates the list — the two lists are only guaranteed to be positionally
   * aligned at that point.
   */
  public static void preserveAliasUserData(ImplementationGuide from, ImplementationGuide to) {
    if (from == null || to == null) {
      return;
    }
    List<ImplementationGuide.ImplementationGuideDependsOnComponent> fromDeps = from.getDependsOnList();
    List<ImplementationGuide.ImplementationGuideDependsOnComponent> toDeps = to.getDependsOnList();
    int n = Math.min(fromDeps.size(), toDeps.size());
    for (int i = 0; i < n; i++) {
      if (fromDeps.get(i).getPackageIdElement().hasUserData(UserDataNames.IG_DEP_ALIASED)) {
        toDeps.get(i).getPackageIdElement().setUserData(UserDataNames.IG_DEP_ALIASED, true);
      }
    }
  }

  /**
   * Transform, in place, {@code vig}'s {@code dependsOn} into the effective set for target FHIR
   * version {@code targetToken} (a generate-version token, or the base version for the R5 "base
   * view"). Replaces the historical suffix-rename that lived in {@code checkIgDeps}:
   * <ul>
   *   <li>entries not applicable for the target (see {@link #isDepApplicableForVersion}) are removed;</li>
   *   <li>entries with a matching {@code EXT_IG_DEP_VERSION} occurrence get its {@code packageId}/{@code version} overrides;</li>
   *   <li>entries without the extension get the legacy package-id suffix rename
   *       ({@code .<sourceSuffix>} -&gt; {@code .<targetSuffix>}, preserving today's {@code r4b}-&gt;{@code r4}
   *       forcing), except when the target is the source version itself (the base view), where no rename applies.</li>
   * </ul>
   */
  /**
   * Apply, in place, the effective per-target transform to a single {@code dependsOn} entry for
   * target {@code targetToken} (with base FHIR version {@code sourceVersion}). This is the exact
   * per-entry logic {@link #applyPerVersionDeps} runs, factored out so the dependency <i>loader</i>
   * (which must load the overridden package) and the manifest/table/check <i>writers</i> cannot
   * diverge:
   * <ul>
   *   <li>an entry with a matching {@code EXT_IG_DEP_VERSION} occurrence takes that occurrence's
   *       {@code packageId}/{@code version} overrides;</li>
   *   <li>an entry without the extension gets the legacy {@code .<sourceSuffix>} -&gt;
   *       {@code .<targetSuffix>} package-id rename (preserving the {@code r4b}-&gt;{@code r4}
   *       forcing), except when the target is the source version itself (the base view).</li>
   * </ul>
   * Applicability ({@link #isDepApplicableForVersion}) and auto-added-family de-duplication are the
   * caller's responsibility ({@link #applyPerVersionDeps} does both around this call).
   */
  public static void applyEffectiveOverride(ImplementationGuide.ImplementationGuideDependsOnComponent dep, String targetToken, String sourceVersion) {
    String canonicalVer = canonicalTarget(targetToken);
    boolean targetIsSource = canonicalVer.equals(canonicalTarget(sourceVersion));
    String sourceSuffix = suffixName(sourceVersion);
    String targetSuffix = suffixName(targetToken);
    String legacyTarget = "r4b".equals(targetSuffix) ? "r4" : targetSuffix;
    List<Extension> occurrences = dep.getExtensionsByUrl(EXT_IG_DEP_VERSION);
    if (occurrences.isEmpty()) {
      if (!targetIsSource && dep.getPackageId() != null && dep.getPackageId().endsWith("."+sourceSuffix)) {
        dep.setPackageId(dep.getPackageId().replace("."+sourceSuffix, "."+legacyTarget));
      }
      return;
    }
    for (Extension ext : occurrences) {
      String fv = ExtensionUtilities.readStringExtension(ext, "fhirVersion");
      String depVer = fv == null ? null : canonicalTargetOrNull(fv);
      if (depVer != null && depVer.equals(canonicalVer)) {
        String pid = ExtensionUtilities.readStringExtension(ext, "packageId");
        String version = ExtensionUtilities.readStringExtension(ext, "version");
        if (pid != null) {
          dep.setPackageId(pid);
        }
        if (version != null) {
          dep.setVersion(version);
        }
        return;
      }
    }
  }

  public static void applyPerVersionDeps(ImplementationGuide vig, String targetToken, String sourceVersion) {
    String canonicalVer = canonicalTarget(targetToken);
    vig.getDependsOnList().removeIf(dep -> !isDepApplicableForVersion(dep, canonicalVer));
    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : vig.getDependsOnList()) {
      applyEffectiveOverride(dep, targetToken, sourceVersion);
    }
    dedupAutoAddedFamily(vig.getDependsOnList(), PublisherIGLoader::isUTGFamily);
    dedupAutoAddedFamily(vig.getDependsOnList(), PublisherIGLoader::isExtensionsFamily);
  }

  /**
   * True when {@code dep} is one of the auto-added HL7 Extension Pack / HL7 Terminology dependencies,
   * recognised by the {@link ExtensionDefinitions#EXT_IGDEP_COMMENT} marker written at the add site
   * (a copy-safe persisted extension, unlike transient {@code userData}).
   */
  private static boolean isAutoAddedDep(ImplementationGuide.ImplementationGuideDependsOnComponent dep) {
    String comment = ExtensionUtilities.readStringExtension(dep, ExtensionDefinitions.EXT_IGDEP_COMMENT);
    return AUTO_DEP_COMMENT_EXTENSIONS.equals(comment) || AUTO_DEP_COMMENT_UTG.equals(comment);
  }

  /** Single-entry counterpart of {@link #dependsOnUTG(List)} (HL7 Terminology / UTG family). */
  private static boolean isUTGFamily(ImplementationGuide.ImplementationGuideDependsOnComponent dep) {
    if (dep.hasPackageId() && dep.getPackageId().contains("hl7.terminology")) {
      return true;
    }
    return dep.hasUri() && dep.getUri().contains("terminology.hl7");
  }

  /** Single-entry counterpart of {@link #dependsOnExtensions(List)} (HL7 Extension Pack family). */
  private static boolean isExtensionsFamily(ImplementationGuide.ImplementationGuideDependsOnComponent dep) {
    if (dep.hasPackageId() && Utilities.existsInList(dep.getPackageId(), "hl7.fhir.uv.extensions", "hl7.fhir.uv.extensions.r3", "hl7.fhir.uv.extensions.r4", "hl7.fhir.uv.extensions.r5", "hl7.fhir.uv.extensions.r6")) {
      return true;
    }
    return dep.hasUri() && dep.getUri().contains("hl7.org/fhir/extensions");
  }

  /**
   * After the per-version transform, collapse a single auto-added family (UTG or Extensions) to at
   * most one entry, preferring the author's applicable entry over the un-scoped auto-added one:
   * <ul>
   *   <li><b>(A) author-wins</b> - if the family has both an auto-added entry and a non-auto entry,
   *       drop the auto-added entry(ies);</li>
   *   <li><b>(B) exact-packageId safety net</b> - if two entries in this family still share a final
   *       {@code packageId} <i>and at least one of them is the auto-added entry</i> (e.g. an author
   *       copied the auto-comment onto their own entry, so (A) could not tell them apart), keep the
   *       last occurrence (authored entries are appended after the index-0 auto entry) and drop the
   *       earlier one(s).</li>
   * </ul>
   * Confined to the two auto-added families, and (B) further confined to duplicates that involve an
   * auto-added entry, so a pure author-vs-author duplicate {@code packageId} still surfaces as it
   * does today (a hard packaging error, not a silent merge) rather than being quietly collapsed.
   */
  private static void dedupAutoAddedFamily(List<ImplementationGuide.ImplementationGuideDependsOnComponent> deps, Predicate<ImplementationGuide.ImplementationGuideDependsOnComponent> inFamily) {
    boolean hasAuto = false;
    boolean hasNonAuto = false;
    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : deps) {
      if (inFamily.test(dep)) {
        if (isAutoAddedDep(dep)) {
          hasAuto = true;
        } else {
          hasNonAuto = true;
        }
      }
    }
    if (hasAuto && hasNonAuto) {
      deps.removeIf(dep -> inFamily.test(dep) && isAutoAddedDep(dep));
    }
    Set<String> autoPackageIds = new HashSet<>();
    for (ImplementationGuide.ImplementationGuideDependsOnComponent dep : deps) {
      if (inFamily.test(dep) && isAutoAddedDep(dep) && dep.getPackageId() != null) {
        autoPackageIds.add(dep.getPackageId());
      }
    }
    Set<String> seen = new HashSet<>();
    for (int i = deps.size() - 1; i >= 0; i--) {
      ImplementationGuide.ImplementationGuideDependsOnComponent dep = deps.get(i);
      if (!inFamily.test(dep) || dep.getPackageId() == null || !autoPackageIds.contains(dep.getPackageId())) {
        continue;
      }
      if (!seen.add(dep.getPackageId())) {
        deps.remove(i);
      }
    }
  }
  private Resource parse(FetchedFile file) throws Exception {
    String parseVersion = pf.version;
    if (!file.getResources().isEmpty()) {
      if (Utilities.existsInList(file.getResources().get(0).fhirType(), SpecialTypeHandler.specialTypes(pf.context.getFHIRVersion()))) {
        parseVersion = SpecialTypeHandler.VERSION;
      } else {
        parseVersion = str(file.getResources().get(0).getConfig(), "version", pf.version);
      }
    }
    return parseContent(file.getName(), file.getContentType(), parseVersion, file.getSource());
  }
  private Resource parseContent(String name, String contentType, String parseVersion, byte[] source) throws Exception {
    if (VersionUtilities.isR3Ver(parseVersion)) {
      org.hl7.fhir.dstu3.model.Resource res;
      if (contentType.contains("json")) {
        res = new org.hl7.fhir.dstu3.formats.JsonParser(true).parse(source);
      } else if (contentType.contains("xml")) {
        res = new org.hl7.fhir.dstu3.formats.XmlParser(true).parse(source);
      } else if (contentType.contains("fml")) {
        StructureMapTools mu = new StructureMapTools(pf.context, null, null);
        return mu.parse(new String(source), "");
      } else {
        throw new Exception("Unable to determine file type for "+name);
      }
      return VersionConvertorFactory_30_N.convertResource(res);
    } else if (VersionUtilities.isR4Ver(parseVersion)) {
      org.hl7.fhir.r4.model.Resource res;
      if (contentType.contains("json")) {
        res = new org.hl7.fhir.r4.formats.JsonParser(true, true).parse(source);
      } else if (contentType.contains("xml")) {
        res = new org.hl7.fhir.r4.formats.XmlParser(true).parse(source);
      } else if (contentType.contains("fml")) {
        StructureMapTools mu = new StructureMapTools(pf.context, null, null);
        return mu.parse(new String(source), "");
      } else {
        throw new Exception("Unable to determine file type for "+name);
      }
      return VersionConvertorFactory_40_N.convertResource(res);
    } else if (VersionUtilities.isR2BVer(parseVersion)) {
      org.hl7.fhir.dstu2016may.model.Resource res;
      if (contentType.contains("json")) {
        res = new org.hl7.fhir.dstu2016may.formats.JsonParser(true).parse(source);
      } else if (contentType.contains("xml")) {
        res = new org.hl7.fhir.dstu2016may.formats.XmlParser(true).parse(source);
      } else if (contentType.contains("fml")) {
        StructureMapTools mu = new StructureMapTools(pf.context, null, null);
        return mu.parse(new String(source), "");
      } else {
        throw new Exception("Unable to determine file type for "+name);
      }
      return VersionConvertorFactory_14_N.convertResource(res);
    } else if (VersionUtilities.isR2Ver(parseVersion)) {
      org.hl7.fhir.dstu2.model.Resource res;
      if (contentType.contains("json")) {
        res = new org.hl7.fhir.dstu2.formats.JsonParser(true).parse(source);
      } else if (contentType.contains("xml")) {
        res = new org.hl7.fhir.dstu2.formats.XmlParser(true).parse(source);
      } else if (contentType.contains("fml")) {
        StructureMapTools mu = new StructureMapTools(pf.context, null, null);
        return mu.parse(new String(source), "");
      } else {
        throw new Exception("Unable to determine file type for "+name);
      }

      BaseAdvisor_10_50 advisor = new IGR2ConvertorAdvisor5();
      return VersionConvertorFactory_10_N.convertResource(res, advisor);
    } else if (VersionUtilities.isR4BVer(parseVersion)) {
      org.hl7.fhir.r4b.model.Resource res;
      if (contentType.contains("json")) {
        res = new org.hl7.fhir.r4b.formats.JsonParser(true).parse(source);
      } else if (contentType.contains("xml")) {
        res = new org.hl7.fhir.r4b.formats.XmlParser(true).parse(source);
      } else if (contentType.contains("fml")) {
        StructureMapTools mu = new StructureMapTools(pf.context, null, null);
        return mu.parse(new String(source), "");
      } else {
        throw new Exception("Unable to determine file type for "+name);
      }
      return VersionConvertorFactory_43_N.convertResource(res);
    } else if (VersionUtilities.isR5Ver(parseVersion)) {
      org.hl7.fhir.r5.model.Resource res;
      if (contentType.contains("json")) {
        res = new org.hl7.fhir.r5.formats.JsonParser(true).parse(source);
      } else if (contentType.contains("xml")) {
        res = new org.hl7.fhir.r5.formats.XmlParser(true).parse(source);
      } else if (contentType.contains("fml")) {
        StructureMapTools mu = new StructureMapTools(pf.context, null, null);
        mu.setExceptionsForChecks(false);
        return mu.parse(new String(source), "");
      } else {
        throw new Exception("Unable to determine file type for "+name);
      }
      return VersionConvertorFactory_50_N.convertResource(res);
    } else if (VersionUtilities.isR6Plus(parseVersion)) {
      if (contentType.contains("json")) {
        return new JsonParser(pf.context.getModelContext(), true, true).parse(source);
      } else if (contentType.contains("xml")) {
        return new XmlParser(pf.context.getModelContext(), true).parse(source);
      } else if (contentType.contains("fml")) {
        StructureMapTools mu = new StructureMapTools(pf.context, null, null);
        mu.setExceptionsForChecks(false);
        return mu.parse(new String(source), "");
      } else {
        throw new Exception("Unable to determine file type for "+name);
      }
    } else {
      throw new Exception("Unsupported version "+parseVersion);
    }
  }


  private void loadMappingSpaces(byte[] source) throws Exception {
    pf.mappingSpaces.putAll(MappingSpace.loadMappingSpaces(source));
  }


  public ImplementationGuide.SPDXLicense licenseAsEnum() throws Exception {
    return ImplementationGuide.SPDXLicense.fromCode(license());
  }


  /**
   * this has to be called before load, and then load will reload the resource and override;
   * @throws IOException
   * @throws FHIRException
   * @throws FileNotFoundException
   *
   */
  private void loadCustomResources() throws FileNotFoundException, FHIRException, IOException {
    // scan existing load for custom resources
    for (StructureDefinition sd : pf.context.fetchResourcesByType(StructureDefinition.class)) {
      if (sd.getKind() == StructureDefinition.StructureDefinitionKind.RESOURCE && sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION) {
        String scope = sd.getUrl().substring(0, sd.getUrl().lastIndexOf("/"));
        if (ExtensionUtilities.readBoolExtension(sd, ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE)
            || (!"http://hl7.org/fhir/StructureDefinition".equals(scope) && !isCrossVersionScope(scope))) {
          pf.customResourceNames.add(sd.getTypeTail());
        }
      }
    }

    // look for new custom resources in this IG
    for (String s : pf.customResourceFiles) {
      System.out.print("Load Custom Resource from "+s+":");
      System.out.println(loadAdditionalResource(s, true));
    }
  }

  private boolean isCrossVersionScope(String scope) {
    return Utilities.existsInList(scope, "http://hl7.org/fhir/3.0/StructureDefinition", "http://hl7.org/fhir/4.0/StructureDefinition", "http://hl7.org/fhir/4.3/StructureDefinition", "http://hl7.org/fhir/5.0/StructureDefinition");
  }


  /**
   * The point of this routine is to load the source file, and get the definition of the resource into the context
   * before anything else is loaded. The resource must be loaded normally for processing etc - we'll check that it has been later
   * @param filename
   * @throws IOException
   * @throws FHIRException
   * @throws FileNotFoundException
   */
  private String loadAdditionalResource(String filename, boolean custom) throws FileNotFoundException, FHIRException, IOException {
    // we load it as an R5 resource.
    StructureDefinition def = null;
    try {
      def = (StructureDefinition) org.hl7.fhir.model.utilities.formats.FormatUtilities.loadFile(Utilities.uncheckedPath(FileUtilities.getDirectoryForFile(settings.getConfigFile()), filename));
    } catch (Exception e) {
      return "Exception loading: "+e.getMessage();
    }

    if (pf.approvedIgsForCustomResources == null) {
      try {
        pf.approvedIgsForCustomResources = org.hl7.fhir.utilities.json.parser.JsonParser.parseObjectFromUrl("https://fhir.github.io/ig-registry/igs-approved-for-custom-resource.json");
      } catch (Exception e) {
        pf.approvedIgsForCustomResources = new JsonObject();
        return "Exception checking IG status: "+e.getMessage();
      }
    }
    // checks
    // we'll validate it properly later. For now, we want to know:
    // 1. is this IG authorized to define custom resources?
    if (!pf.approvedIgsForCustomResources.asBoolean(pf.npmName)) {
      return "This IG is not authorised to define custom or additional resources";
    }
    // 2. is this in the namespace of the IG (no flex there)

    if (custom) {
      if (!def.getUrl().startsWith(pf.igpkp.getCanonical())) {
        return "The URL of this definition is not in the proper canonical URL space of the IG (" + pf.igpkp.getCanonical() + ")";
      }
    } else {
      if (!def.getUrl().startsWith("http://hl7.org/fhir/StructureDefinition/")) {
        return "The URL of this definition must start with http://hl7.org/fhir/StructureDefinition (" + pf.igpkp.getCanonical() + ")";
      }
    }
    // 3. is this based on Resource or DomainResource
    if (!Utilities.existsInList(def.getBaseDefinitionNoVersion(),
            "http://hl7.org/fhir/StructureDefinition/Resource",
            "http://hl7.org/fhir/StructureDefinition/DomainResource",
            "http://hl7.org/fhir/StructureDefinition/CanonicalResource",
            "http://hl7.org/fhir/StructureDefinition/MetadataResource")) {
      return "The definition must be based on Resource, DomainResource, CanonicalResource, or MetadataResource";
    }
//    // 4. is this active? (this is an easy way to turn this off if it stops the IG from building
//    if (def.getStatus() != PublicationStatus.ACTIVE) {
//      return "The definition is not active, so ignored";
//    }
    // 5. is this a specialization
    if (def.getDerivation() == StructureDefinition.TypeDerivationRule.CONSTRAINT) {
      return "This definition is not a specialization, so ignored";
    }

    if (def.getKind() == StructureDefinition.StructureDefinitionKind.LOGICAL) {
      def.setKind(StructureDefinition.StructureDefinitionKind.RESOURCE);
    }
    if (def.getKind() != StructureDefinition.StructureDefinitionKind.RESOURCE) {
      return "This definition does not describe a resource";
    }
    String ot = def.getType();
    if (def.getType().contains(":/")) {
      def.setType(tail(def.getType()));
    }
    // right, passed all the tests
    pf.customResourceNames.add(def.getType());
    pf.customResources.add(def);
    def.setUserData(UserDataNames.loader_custom_resource, "true");
    def.setWebPath("placeholder.html"); // we'll figure it out later
    pf.context.cacheResource(def);

    StructureDefinition base = pf.context.fetchResource(StructureDefinition.class, def.getBaseDefinitionNoVersion());

    new ProfileUtilities(pf.context, new ArrayList<>(), pf.igpkp).generateSnapshot(base, def, def.getUrl(), def.getWebPath(), def.getName());

    // work around for a sushi limitation
    for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent res : pf.publishedIg.getDefinition().getResourceList()) {
      if (res.getReference().getReference().startsWith("Binary/")) {
        String id = res.getReference().getReference().substring(res.getReference().getReference().indexOf("/")+1);
        File of = ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(this.getConfigFile()), "fsh-generated", "resources", "Binary-"+id+".json"));
        File nf = ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(this.getConfigFile()), "fsh-generated", "resources", def.getType()+"-"+id+".json"));

        boolean read = false;
        boolean matches = res.getProfileList().size() == 1 && (def.getUrl().equals(res.getProfileList().get(0).primitiveValue()));
        if (!matches) {
          try {
            JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(of);
            String rt = json.asString("resourceType");
            read = true;
            matches = ot.equals(rt);
          } catch (Exception e) {
            // nothing here
          }
        }
        if (!matches && !read) {
          // try xml?
        }
        if (matches) {
          if (of.exists()) {
            of.renameTo(nf);
            JsonObject j = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(nf);
            j.set("resourceType", def.getType());
            org.hl7.fhir.utilities.json.parser.JsonParser.compose(j, nf, true);
          }
          res.getReference().setReference(def.getType()+res.getReference().getReference().substring(res.getReference().getReference().indexOf("/")));
        }
      }
    }

    return "loaded";
  }


  /**
   * The folder a file was found in, as the IG states it (often relative to the IG's folder), for messages. Worked out
   * from the text: it isn't a file the publisher opens, and a relative path resolves against the current folder, which
   * the publisher's own file access doesn't allow unless it's in the IG
   */
  private static String statedFolder(FetchedFile ff) {
    return new File(ff.getStatedPath()).getParent();
  }

  private void loadResources(FetchedFile igf) throws Exception { // igf is not currently used, but it was about relative references?
    List<FetchedFile> resources = pf.fetcher.scan(settings.getSourceDir(), pf.context, pf.igpkp.isAutoPath(), makeExemptions());
    for (FetchedFile ff : resources) {
      ff.start("loadResources");
      if (ff.getContentType().equals("adl")) {
        loadArchetype(ff, "scan folder "+statedFolder(ff));
      } else {
        try {
          if (!ff.matches(igf) && !isBundle(ff)) {
            loadResource(ff, "scan folder "+statedFolder(ff));
          }
        } finally {
          ff.finish("loadResources");
        }
      }
    }
  }

  private List<String> makeExemptions() throws IOException {
    List<String> result = new ArrayList<>();
    for (String s : pf.additionalResourceFiles) {
      String fn = Utilities.path(pf.rootDir, getSearchParamsFileName(s));
      result.add(fn);
    }
    return result;
  }

  /**
   * The search parameter bundle that goes with an additional resource definition (s, as the IG states it - relative to
   * the IG's folder), worked out from the text: it isn't opened here, and a relative path would be checked against the
   * current folder, which the publisher's own file access doesn't allow unless it's in the IG (see statedFolder)
   */
  private String getSearchParamsFileName(String s) throws IOException {
    File f = new File(s);
    String fn = f.getName().replace("StructureDefinition-", "").replace(".xml", "");
    fn = "bundle-"+fn+"-search-params.xml";
    fn = Utilities.path(f.getParent(), fn);
    return fn;
  }

  /** the resource name from an additional resource definition's file name - text only, see getSearchParamsFileName */
  private String getSearchParamsResourceName(String s) throws IOException {
    File f = new File(s);
    String fn = f.getName().replace("StructureDefinition-", "").replace(".xml", "");
    return fn;
  }

  private boolean loadArchetype(FetchedFile f, String cause) throws Exception {
    ArchetypeImporter.ProcessedArchetype pa = new ArchetypeImporter(this.pf.context, this.pf.igpkp.getCanonical()).importArchetype(f.getSource(), new File(f.getStatedPath()).getName());
    Bundle bnd = pa.getBnd();
    pa.getSd().setUserData(UserDataNames.archetypeSource, pa.getSource());
    pa.getSd().setUserData(UserDataNames.archetypeName, pa.getSourceName());

    f.setBundle(new FetchedResource(f.getName()+" (bundle)"));
    f.setBundleType(FetchedFile.FetchedBundleType.NATIVE);

    boolean changed = noteFile("Bundle/"+bnd.getIdBase(), f);
    int i = -1;
    for (Bundle.BundleEntryComponent be : bnd.getEntryList()) {
      i++;
      Resource res = be.getResource();
      Element e = new ObjectConverter(this.pf.context).convert(res);
      checkResourceUnique(res.fhirType()+"/"+res.getIdBase(), f.getName(), cause);
      FetchedResource r = f.addResource(f.getName()+"["+i+"]");
      r.setElement(e);
      r.setResource(res);
      r.setId(res.getIdBase());

      r.setTitle(r.getElement().getChildValue("name"));
      this.pf.igpkp.findConfiguration(f, r);
    }
    for (FetchedResource r : f.getResources()) {
      this.pf.bndIds.add(r.fhirType()+"/"+r.getId());
      ImplementationGuide.ImplementationGuideDefinitionResourceComponent res = findIGReference(r.fhirType(), r.getId());
      if (res == null) {
        res = this.pf.publishedIg.getDefinition().addResource();
        if (!res.hasName())
          if (r.hasTitle())
            res.setName(r.getTitle());
          else
            res.setName(r.getId());
        if (!res.hasDescription() && r.getElement().hasChild("description")) {
          res.setDescription(r.getElement().getChildValue("description").trim());
        }
        res.setReference(new Reference().setReference(r.fhirType()+"/"+r.getId()));
      }
      res.setUserData(UserDataNames.pub_loaded_resource, r);
      r.setResEntry(res);
      if (r.getResource() instanceof CanonicalResource) {
        CanonicalResource cr = (CanonicalResource)r.getResource();
        if (!this.pf.canonicalResources.containsKey(cr.getUrl())) {
          this.pf.canonicalResources.put(cr.getUrl(), r);
          if (cr.hasVersion())
            this.pf.canonicalResources.put(cr.getUrl()+"#"+cr.getVersion(), r);
        }
      }
    }
    return changed;
  }

  public void checkResourceUnique(String tid, String source, String cause) throws Error {
    if (pf.logLoading) {
      System.out.println("id: "+tid+", file: "+source+", from "+cause);
    }
    if (pf.loadedIds.containsKey(tid)) {
      System.out.println("Duplicate Resource in IG: "+tid+". first found in "+ pf.loadedIds.get(tid)+", now in "+source+" ("+cause+")");
      pf.duplicateInputResourcesDetected = true;
    }
    pf.loadedIds.put(tid, source+" ("+cause+")");
  }


  /**
   * IG spreadsheets (the igpublisher-spreadsheet extension) are no longer supported: the IG stops, saying what to do
   * instead. The code that loads them is still here, behind this switch
   */
  static final boolean SPREADSHEETS_SUPPORTED = false;

  /** a name that starts with '!' is a spreadsheet that has been switched off, and was always ignored */
  static void checkNoSpreadsheets(List<String> spreadsheets) {
    if (SPREADSHEETS_SUPPORTED) {
      return;
    }
    List<String> used = new ArrayList<>();
    for (String s : spreadsheets) {
      if (s != null && !s.startsWith("!")) {
        used.add(s);
      }
    }
    if (!used.isEmpty()) {
      throw new FHIRException("IG spreadsheets are no longer supported, but this IG uses "+(used.size() == 1 ? "one" : used.size())+" (the igpublisher-spreadsheet extension on the ImplementationGuide): "+String.join(", ", used)+". "
          + "Replace each with the resources it defines: they are in the output of the IG's last build with an earlier version of the IG Publisher (output/*.json), and can be copied into input/resources (or written as FSH). Then remove the extension");
    }
  }

  private void loadSpreadsheets(FetchedFile igf) throws Exception {
    Set<String> knownValueSetIds = new HashSet<>();
    for (String s : pf.spreadsheets) {
      loadSpreadsheet(s, igf, knownValueSetIds, "listed as a spreadsheet");
    }
  }

  private boolean loadSpreadsheet(String name, FetchedFile igf, Set<String> knownValueSetIds, String cause) throws Exception {
    if (name.startsWith("!"))
      return false;

    FetchedFile f = this.pf.fetcher.fetchResourceFile(name);
    boolean changed = noteFile("Spreadsheet/"+name, f);
    if (changed) {
      f.getValuesetsToLoad().clear();
      logDebugMessage(LogCategory.INIT, "load "+f.getPath());
      Bundle bnd = new IgSpreadsheetParser(this.pf.context, this.pf.getExecTime(), this.pf.igpkp.getCanonical(), f.getValuesetsToLoad(), this.pf.mappingSpaces, knownValueSetIds).parse(f);
      f.setBundle(new FetchedResource(f.getName()+" (ex spreadsheet)"));
      f.setBundleType(FetchedFile.FetchedBundleType.SPREADSHEET);
      f.getBundle().setResource(bnd);
      for (Bundle.BundleEntryComponent b : bnd.getEntryList()) {
        checkResourceUnique(b.getResource().fhirType()+"/"+b.getResource().getIdBase(), name, cause);
        FetchedResource r = f.addResource(f.getName());
        r.setResource(b.getResource());
        r.setId(b.getResource().getId());
        r.setElement(convertToElement(r, r.getResource()));
        r.setTitle(r.getElement().getChildValue("name"));
        this.pf.igpkp.findConfiguration(f, r);
      }
    } else {
      f = this.pf.altMap.get("Spreadsheet/"+name);
    }

    for (String id : f.getValuesetsToLoad().keySet()) {
      if (!knownValueSetIds.contains(id)) {
        String vr = f.getValuesetsToLoad().get(id);
        checkResourceUnique("ValueSet/"+id, name, cause);

        FetchedFile fv = this.pf.fetcher.fetchFlexible(vr);
        boolean vrchanged = noteFile("sp-ValueSet/"+vr, fv);
        if (vrchanged) {
          loadAsElementModel(fv, fv.addResource(f.getName()+" (VS)"), null, false, cause);
          checkImplicitResourceIdentity(id, fv);
        }
        knownValueSetIds.add(id);
        // ok, now look for an implicit code system with the same name
        boolean crchanged = false;
        String cr = vr.replace("valueset-", "codesystem-");
        if (!cr.equals(vr)) {
          if (this.pf.fetcher.canFetchFlexible(cr)) {
            fv = this.pf.fetcher.fetchFlexible(cr);
            crchanged = noteFile("sp-CodeSystem/"+vr, fv);
            if (crchanged) {
              loadAsElementModel(fv, fv.addResource(f.getName()+" (CS)"), null, false, cause);
              checkImplicitResourceIdentity(id, fv);
            }
          }
        }
        changed = changed || vrchanged || crchanged;
      }
    }
    ImplementationGuide.ImplementationGuideDefinitionGroupingComponent pck = null;
    for (FetchedResource r : f.getResources()) {
      this.pf.bndIds.add(r.fhirType()+"/"+r.getId());
      ImplementationGuide.ImplementationGuideDefinitionResourceComponent res = findIGReference(r.fhirType(), r.getId());
      if (res == null) {
        if (pck == null) {
          pck = this.pf.publishedIg.getDefinition().addGrouping().setName(f.getTitle());
          pck.setId(name);
        }
        res = this.pf.publishedIg.getDefinition().addResource();
        res.setGroupingId(pck.getId());
        if (!res.hasName())
          res.setName(r.getTitle());
        if (!res.hasDescription() && ((CanonicalResource)r.getResource()).hasDescription()) {
          res.setDescription(((CanonicalResource)r.getResource()).getDescription().trim());
        }
        res.setReference(new Reference().setReference(r.fhirType()+"/"+r.getId()));
      }
      res.setUserData(UserDataNames.pub_loaded_resource, r);
      r.setResEntry(res);
    }
    return changed;
  }


  private void checkImplicitResourceIdentity(String id, FetchedFile fv) throws Exception {
    // check the resource ids:
    String rid = fv.getResources().get(0).getId();
    String rurl = fv.getResources().get(0).getElement().getChildValue("url");
    if (Utilities.noString(rurl))
      throw new Exception("ValueSet has no canonical URL "+fv.getName());
    if (!id.equals(rid))
      throw new Exception("ValueSet has wrong id ("+rid+", expecting "+id+") in "+fv.getName());
    if (!tail(rurl).equals(rid))
      throw new Exception("resource id/url mismatch: "+id+" vs "+rurl+" for "+fv.getResources().get(0).getTitle()+" in "+fv.getName());
    if (!rurl.startsWith(pf.igpkp.getCanonical()))
      throw new Exception("base/ resource url mismatch: "+ pf.igpkp.getCanonical()+" vs "+rurl);
  }

  private void loadMappings(FetchedFile igf) throws Exception {
    for (String s : pf.mappings) {
      loadMapping(s, igf);
    }
  }

  private boolean loadMapping(String name, FetchedFile igf) throws Exception {
    if (name.startsWith("!"))
      return false;
    FetchedFile f = this.pf.fetcher.fetchResourceFile(name);
    boolean changed = noteFile("Mapping/"+name, f);
    if (changed) {
      logDebugMessage(LogCategory.INIT, "load "+f.getPath());
      MappingSheetParser p = new MappingSheetParser();
      p.parse(new ByteArrayInputStream(f.getSource()), f.getRelativePath());
      ConceptMap cm = p.getConceptMap();
      FetchedResource r = f.addResource(f.getName()+" (mapping)");
      r.setResource(cm);
      r.setId(cm.getId());
      r.setElement(convertToElement(r, cm));
      r.setTitle(r.getElement().getChildValue("name"));
      this.pf.igpkp.findConfiguration(f, r);
    } else {
      f = this.pf.altMap.get("Mapping/"+name);
    }
    return changed;
  }


  private void loadBundles(FetchedFile igf) throws Exception {
    for (String be : pf.bundles) {
      loadBundle(be, igf, "listed as a bundle");
    }
    for (String ar : pf.additionalResourceFiles) {
      loadSearchBundle(getSearchParamsFileName(ar), igf, "additional Resource Search Bundle", getSearchParamsResourceName(ar));
    }
  }

  private void loadBundle(String name, FetchedFile igf, String cause) throws Exception {
    FetchedFile f = this.pf.fetcher.fetch(new Reference().setReference("Bundle/"+name), igf);
    boolean changed = noteFile("Bundle/"+name, f);
    processBundle(name, cause, changed, f, null);
  }

  private void loadSearchBundle(String name, FetchedFile igf, String cause, String baseName) throws Exception {
    FetchedFile f = this.pf.fetcher.fetch(Utilities.path(pf.rootDir, name));
    boolean changed = noteFile("Bundle/"+name, f);
    processBundle(name, cause, changed, f, baseName);
  }

  private void processBundle(String name, String cause, boolean changed, FetchedFile f, String baseName) throws Exception {
    if (changed) {
      f.setBundle(new FetchedResource(f.getName()+" (bundle)"));
      f.setBundleType(FetchedFile.FetchedBundleType.NATIVE);
      loadAsElementModel(f, f.getBundle(), null, true, cause);
      List<Element> entries = new ArrayList<Element>();
      f.getBundle().getElement().getNamedChildren("entry", entries);
      int i = -1;
      for (Element bnde : entries) {
        i++;
        Element res = bnde.getNamedChild("resource");
        if (res == null) {
          f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, "Bundle.element["+i+"]", "All entries must have resources when loading a bundle", ValidationMessage.IssueSeverity.ERROR));
        } else {
          checkResourceUnique(res.fhirType()+"/"+res.getIdBase(), name, cause);
          FetchedResource r = f.addResource(f.getName()+"["+i+"]");
          r.setElement(res);

          // special support for Additional resources Search Parameter
          if (baseName != null && res.fhirType().equals("SearchParameter")) {
            boolean wantAdd = true;
            for (Element e : res.getChildren("base")) {
              if (baseName.equals(e.primitiveValue())) {
                wantAdd = false;
              }
            }
            if (wantAdd) {
              res.addElement("base").setValue(baseName);
            }
            String code = res.getNamedChildValue("code");
            String nameForParam = Utilities.makeNameFromCode(code);
            String idForParam = Utilities.makeId(code);
            res.forceElement("id").setValue(baseName + "-" + idForParam);
            if (!res.hasChild("url") || Utilities.noString(res.getNamedChildValue("url"))) {
              res.forceElement("url").setValue(getIgpkp().getCanonical() + "/SearchParameter/" + baseName + "-" + idForParam);
            }
            res.forceElement("name").setValue(baseName + Utilities.capitalize(nameForParam) + "SearchParam");
            res.forceElement("title").setValue(baseName + " " + Utilities.capitalize(code) + " Search Parameter");
            if (!res.hasChild("multipleOr") || !res.hasChild("multipleAnd")) {
              if (!res.hasChild("multipleOr")) {
                res.forceElement("multipleOr").setValue("true");
              }
              String expression = res.getNamedChildValue("expression");
              if (expression != null) {
                try {
                  TypeDetails td = pf.validator.getFHIRPathEngine().check(null, baseName, baseName, baseName, expression);
                  res.forceElement("multipleAnd").setValue(td.isList() ? "true" : "false");
                } catch (Exception e) {
                  e.printStackTrace();
                }
              }
            }
          }
          r.setId(res.getIdBase());
          List<Element> profiles = new ArrayList<Element>();
          Element meta = res.getNamedChild("meta");
          if (meta != null)
            meta.getNamedChildren("profile", profiles);
          for (Element p : profiles)
            r.getStatedProfiles().add(p.primitiveValue());
          r.setTitle(r.getElement().getChildValue("name"));
          this.pf.igpkp.findConfiguration(f, r);
        }
      }
    } else
      f = this.pf.altMap.get("Bundle/"+ name);
    for (FetchedResource r : f.getResources()) {
      this.pf.bndIds.add(r.fhirType()+"/"+r.getId());
      ImplementationGuide.ImplementationGuideDefinitionResourceComponent res = findIGReference(r.fhirType(), r.getId());
      if (res == null) {
        res = this.pf.publishedIg.getDefinition().addResource();
        if (!res.hasName())
          if (r.hasTitle())
            res.setName(r.getTitle());
          else
            res.setName(r.getId());
        if (!res.hasDescription() && r.getElement().hasChild("description")) {
          res.setDescription(r.getElement().getChildValue("description").trim());
        }
        res.setReference(new Reference().setReference(r.fhirType()+"/"+r.getId()));
      }
      res.setUserData(UserDataNames.pub_loaded_resource, r);
      r.setResEntry(res);
      if (r.getResource() instanceof CanonicalResource) {
        CanonicalResource cr = (CanonicalResource)r.getResource();
        if (!this.pf.canonicalResources.containsKey(cr.getUrl())) {
          this.pf.canonicalResources.put(cr.getUrl(), r);
          if (cr.hasVersion())
            this.pf.canonicalResources.put(cr.getUrl()+"#"+cr.getVersion(), r);
        }
      }
    }
  }

  private void loadTranslationSupplements(FetchedFile igf) throws Exception {
    for (String p : pf.translationSources) {
      File dir = ManagedFileAccess.file(Utilities.path(pf.rootDir, p));
      FileUtilities.createDirectory(dir.getAbsolutePath());
      for (File f : dir.listFiles()) {
        if (!this.pf.usedLangFiles.contains(f.getAbsolutePath())) {
          this.pf.usedLangFiles.add(f.getAbsolutePath());
          loadTranslationSupplement(f);
        }
      }
      for (String s : Utilities.stringSet("po", "json", "xliff")) {
        File fdir = ManagedFileAccess.file(Utilities.path(pf.rootDir, p));
        if (fdir.exists()) {
          for (File f : fdir.listFiles()) {
            if (!this.pf.usedLangFiles.contains(f.getAbsolutePath())) {
              this.pf.usedLangFiles.add(f.getAbsolutePath());
              loadTranslationSupplement(f);
            }
          }
        }
      }
    }
  }

  private void loadTranslationSupplement(File f) throws Exception {
    if (f.isDirectory()) {
      return;
    }
    String name = f.getName();
    if (!name.contains("-")) {
      if (!name.equals(".DS_Store")) {
        System.out.println("Ignoring file "+f.getAbsolutePath()+" - name is not {type}-{id}.xxx");
      }
    } else {
      String rtype = name.substring(0, name.indexOf("-"));
      String id = name.substring(name.indexOf("-")+1);
      String ext = name.substring(name.lastIndexOf(".")+1).toLowerCase();
      id = id.substring(0, id.lastIndexOf("."));
      if (!Utilities.isValidId(id)) {
        System.out.println("Ignoring file "+f.getAbsolutePath()+" - name is not {type}-{id}.xxx");
      } else if (!Utilities.existsInList(rtype, LanguageUtils.TRANSLATION_SUPPLEMENT_RESOURCE_TYPES)) {
        System.out.println("Ignoring file "+f.getAbsolutePath()+" - resource type '"+rtype+"' is not supported for translation supplements");
      } else if (Utilities.existsInList(rtype, "po", "xliff", "json")) {
        System.out.println("Ignoring file "+f.getAbsolutePath()+" - unknown format '"+ext+"'. Allowed = po, xliff, json");
      } else {
        Resource known = fetchResourceByTypeAndId(rtype, id);
        CanonicalResource cr = known instanceof CanonicalResource ? (CanonicalResource) known : null;
        if (cr == null) {
          System.out.println("Ignoring file "+f.getAbsolutePath()+" - the resource "+rtype+"/"+id+" is not known");
        } else {
          FetchedFile ff = new FetchedFile(f.getAbsolutePath().substring(this.pf.rootDir.length()+1));
          ff.setPath(f.getCanonicalPath());
          ff.setName(SimpleFetcher.fileTitle(f.getCanonicalPath()));
          ff.setTime(f.lastModified());
          ff.setFolder(false);
          ff.setContentType(ext);
          //          InputStream ss = new FileInputStream(f);
          //          byte[] b = new byte[ss.available()];
          //          ss.read(b, 0, ss.available());
          //          ff.setSource(b);
          //          ss.close();

          boolean changed = noteFile(f.getPath(), ff);
          // ok good to go
          CodeSystem csSrc = makeSupplement(cr, true); // what could be translated
          CodeSystem csDst = makeSupplement(cr, false); // what has been translated
          csDst.setUserData(UserDataNames.pub_source_filename, f.getName().substring(0, f.getName().indexOf(".")));
          List<LanguageFileProducer.TranslationUnit> list = loadTranslations(f, ext);
          this.pf.langUtils.fillSupplement(csSrc, csDst, list);
          FetchedResource rr = ff.addResource("CodeSystemSupplement");
          rr.setElement(convertToElement(rr, csDst));
          rr.setResource(csDst);
          rr.setId(csDst.getId());
          rr.setTitle(csDst.getName());
          this.pf.igpkp.findConfiguration(ff, rr);
          for (FetchedResource r : ff.getResources()) {
            ImplementationGuide.ImplementationGuideDefinitionResourceComponent res = findIGReference(r.fhirType(), r.getId());
            if (res == null) {
              res = this.pf.publishedIg.getDefinition().addResource();
              if (!res.hasName())
                res.setName(r.getTitle());
              if (!res.hasDescription() && csDst.hasDescription()) {
                res.setDescription(csDst.getDescription().trim());
              }
              res.setReference(new Reference().setReference(r.fhirType()+"/"+r.getId()));
            }
            res.setUserData(UserDataNames.pub_loaded_resource, r);
            r.setResEntry(res);
          }
          return;
        }
      }
    }
  }

  void applyLanguagePackParameter(String name, String value) {
    switch (name) {
      case "lang-pack":
        pf.setLanguagePack("true".equals(value));
        break;
      case "lang-pack-global":
        if (!"true".equals(value) && !"false".equals(value)) {
          throw new FHIRException("Unknown value for '" + name + "': '" + value + "'; expected true or false");
        }
        pf.setGlobalLanguagePack("true".equals(value));
        break;
      default:
        throw new IllegalArgumentException("Unknown language pack parameter: " + name);
    }
  }

  private CodeSystem makeSupplement(CanonicalResource res, boolean content) {
    String id = "cs-"+ pf.defaultTranslationLang +"-"+res.getId();
    CodeSystem supplement = new CodeSystem();
    supplement.setLanguage(content ? "en" : pf.defaultTranslationLang); // base is EN?
    supplement.setId(id);
    supplement.setUrl(Utilities.pathURL(pf.igpkp.getCanonical(), "CodeSystem", id));
    supplement.setVersion(res.getVersion());
    supplement.setStatus(res.getStatus());
    supplement.setContent(Enumerations.CodeSystemContentMode.SUPPLEMENT);
    supplement.setSupplements(res.getUrl());
    supplement.setCaseSensitive(false);
    supplement.setPublisher(pf.sourceIg.getPublisher());
    supplement.setContactList(pf.sourceIg.getContactList());
    supplement.setCopyright(pf.sourceIg.getCopyright());

    if (pf.isLanguagePack() || pf.isGlobalLanguagePack()) {
      supplement.addExtension(ExtensionDefinitions.EXT_SUPPL_TYPE, new CodeType("lang-pack"));
      if (pf.isGlobalLanguagePack()) {
        supplement.addExtension(ExtensionDefinitions.EXT_SUPPL_GLOBAL, new BooleanType(true));
      }
    }

    supplement.setName(res.getName());
    supplement.setTitle(res.getTitle());
    supplement.setPublisher(res.getPublisher());
    supplement.setPurpose(res.getPurpose());
    supplement.setDescription(res.getDescription());
    supplement.setCopyright(res.getCopyright());

    if (content) {
      if (res instanceof CodeSystem) {
        CodeSystem cs = (CodeSystem) res;
        for (CodeSystem.ConceptDefinitionComponent cd : cs.getConceptList()) {
          cloneConcept(supplement.getConceptList(), cd);
        }
      } else if (res instanceof StructureDefinition) {
        StructureDefinition sd = (StructureDefinition) res;
        for (ElementDefinition ed : sd.getSnapshot().getElementList()) {
          addConcept(supplement, ed.getId(), ed.getDefinition());
          addConcept(supplement, ed.getId()+"@requirements", ed.getRequirements(), ed.getDefinitionElement());
          addConcept(supplement, ed.getId()+"@comment", ed.getComment(), ed.getDefinitionElement());
          addConcept(supplement, ed.getId()+"@meaningWhenMissing", ed.getMeaningWhenMissing(), ed.getDefinitionElement());
          addConcept(supplement, ed.getId()+"@orderMeaning", ed.getOrderMeaning(), ed.getDefinitionElement());
          addConcept(supplement, ed.getId()+"@isModifierMeaning", ed.getIsModifierReason(), ed.getDefinitionElement());
          addConcept(supplement, ed.getId()+"@binding", ed.getBinding().getDescription(), ed.getDefinitionElement());
        }
      } else if (res instanceof Questionnaire) {
        Questionnaire q = (Questionnaire) res;
        for (Questionnaire.QuestionnaireItemComponent item : q.getItemList()) {
          addItem(supplement, item, null);
        }
      }
    }
    return supplement;
  }

  private void cloneConcept(List<CodeSystem.ConceptDefinitionComponent> dest, CodeSystem.ConceptDefinitionComponent source) {
    // we clone everything translatable but the child concepts (need to flatten the hierarchy if there is one so we
    // can filter it later

    CodeSystem.ConceptDefinitionComponent clone = new CodeSystem.ConceptDefinitionComponent();
    clone.setCode(source.getCode());
    dest.add(clone);
    clone.setDisplay(source.getDisplay());
    clone.setDefinition(source.getDefinition());
    for (CodeSystem.ConceptDefinitionDesignationComponent d : source.getDesignationList()) {
      if (wantToTranslate(d)) {
        clone.addDesignation(d.copy(Base.COPY_DATA));
      }
    }
    for (Extension ext : source.getExtension()) {
      if (ext.hasValue() && Utilities.existsInList(ext.getValue().fhirType(), "string", "markdown")) {
        clone.addExtension(ext.copy(Base.COPY_DATA));
      }
    }

    for (CodeSystem.ConceptDefinitionComponent cd : source.getConceptList()) {
      cloneConcept(dest, cd);
    }
  }


  private boolean wantToTranslate(CodeSystem.ConceptDefinitionDesignationComponent d) {
    return !d.hasLanguage() && d.hasUse(); // todo: only if the source language is the right language?
  }

  private void addItem(CodeSystem supplement, Questionnaire.QuestionnaireItemComponent item, Questionnaire.QuestionnaireItemComponent parent) {
    addConcept(supplement, item.getLinkId(), item.getText(), parent == null ? null : parent.getTextElement());
    addConcept(supplement, item.getLinkId()+"@prefix", item.getPrefix(), item.getTextElement());
    for (Questionnaire.QuestionnaireItemAnswerOptionComponent ao : item.getAnswerOptionList()) {
      if (ao.hasValueCoding()) {
        if (ao.getValueCoding().hasDisplay()) {
          addConcept(supplement, item.getLinkId()+"@option="+ao.getValueCoding().getCode(), ao.getValueCoding().getDisplay(), item.getTextElement());
        }
      } else if (ao.hasValueStringType()) {
        addConcept(supplement, item.getLinkId()+"@option", ao.getValueStringType().primitiveValue(), item.getTextElement());
      } else if (ao.hasValueReference()) {
        if (ao.getValueReference().hasDisplay()) {
          addConcept(supplement, item.getLinkId()+"@option="+ao.getValueReference().getReference(), ao.getValueReference().getDisplay(), item.getText()+": "+ao.getValueReference().getReference());
        }
      }
    }
    for (Questionnaire.QuestionnaireItemInitialComponent ao : item.getInitialList()) {
      if (ao.hasValueCoding()) {
        if (ao.getValueCoding().hasDisplay()) {
          addConcept(supplement, item.getLinkId()+"@initial="+ao.getValueCoding().getCode(), ao.getValueCoding().getDisplay(), item.getTextElement());
        }
      } else if (ao.hasValueStringType()) {
        addConcept(supplement, item.getLinkId()+"@initial", ao.getValueStringType().primitiveValue(), item.getText());
      } else if (ao.hasValueQuantity()) {
        addConcept(supplement, item.getLinkId()+"@initial", ao.getValueQuantity().getDisplay(), item.getText()+": "+ao.getValueQuantity().toString());
      } else if (ao.hasValueReference()) {
        if (ao.getValueReference().hasDisplay()) {
          addConcept(supplement, item.getLinkId()+"@initial="+ao.getValueReference().getReference(), ao.getValueReference().getDisplay(), item.getText()+": "+ao.getValueReference().getReference());
        }
      }
    }
    for (Questionnaire.QuestionnaireItemComponent child : item.getItemList()) {
      addItem(supplement, child, item);
    }
  }

  private void copyConcepts(CodeSystem.ConceptDefinitionComponent tgt, CodeSystem.ConceptDefinitionComponent src, CodeSystem supplement) {
    for (CodeSystem.ConceptDefinitionComponent cd : src.getConceptList()) {
      CodeSystem.ConceptDefinitionComponent clone = tgt.addConcept().setCode(cd.getCode()).setDisplay(cd.getDisplay());
      // don't create this - it's just admin overhead
      // CodeSystemUtilities.setProperty(supplement, clone, "translation-context", cd.getDefinitionElement());
      copyConcepts(clone, cd, supplement);
    }
  }

  private void addConcept(CodeSystem supplement, String code, String display, DataType context) {
    if (display != null) {
      CodeSystem.ConceptDefinitionComponent cs = supplement.addConcept().setCode(code).setDisplay(display.replace("\r", "\\r").replace("\n", "\\n"));
      if (context != null) {
        // don't create this - it's just admin overhead
        //  CodeSystemUtilities.setProperty(supplement, cs, "translation-context", context);
      }
    }
  }

  private void addConcept(CodeSystem supplement, String code, String display) {
    if (display != null) {
      CodeSystem.ConceptDefinitionComponent cs = supplement.addConcept().setCode(code).setDisplay(display.replace("\r", "\\r").replace("\n", "\\n"));
    }
  }

  private void addConcept(CodeSystem supplement, String code, String display, String context) {
    if (display != null) {
      CodeSystem.ConceptDefinitionComponent cs = supplement.addConcept().setCode(code).setDisplay(display.replace("\r", "\\r").replace("\n", "\\n"));
      if (context != null) {
        // don't create this - it's just admin overhead
        // CodeSystemUtilities.setProperty(supplement, cs, "translation-context", new StringType(context));
      }
    }
  }

  private List<LanguageFileProducer.TranslationUnit> loadTranslations(File f, String ext) throws FileNotFoundException, IOException, ParserConfigurationException, SAXException {
    try {
      try (FileInputStream in = ManagedFileAccess.inStream(f)) {
        switch (ext) {
          case "po": return new PoGetTextProducer().loadSource(in);
          case "xliff": return new XLIFFProducer().loadSource(in);
          case "json": return new JsonLangFileProducer().loadSource(in);
        }
      }
    } catch (Exception e) {
      throw new FHIRException("Error parsing "+f.getAbsolutePath()+": "+e.getMessage(), e);
    }
    throw new IOException("Unknown extension "+ext); // though we won't get to here
  }


  void loadPrePages() throws Exception {
    if (pf.prePagesDirs.isEmpty())
      return;

    for (String prePagesDir : pf.prePagesDirs) {
      FetchedFile dir = pf.fetcher.fetch(prePagesDir);
      if (dir != null) {
        dir.setRelativePath("");
        if (!dir.isFolder())
          throw new Exception("pre-processed page reference is not a folder");
        loadPrePages(dir, dir.getStatedPath());
      }
    }
  }

  private void loadPrePages(FetchedFile dir, String basePath) throws Exception {
    PreProcessInfo ppinfo = pf.preProcessInfo.get(basePath);
    if (ppinfo==null) {
      throw new Exception("Unable to find preProcessInfo for basePath: " + basePath);
    }
    if (!pf.altMap.containsKey("pre-page/"+dir.getPath())) {
      pf.altMap.put("pre-page/"+dir.getPath(), dir);
      dir.setProcessMode(ppinfo.hasXslt() ? FetchedFile.PROCESS_XSLT : FetchedFile.PROCESS_NONE);
      dir.setXslt(ppinfo.getXslt());
      if (ppinfo.hasRelativePath()) {
        if (dir.getRelativePath().isEmpty())
          dir.setRelativePath(ppinfo.getRelativePath());
        else
          dir.setRelativePath(ppinfo.getRelativePath() + File.separator + dir.getRelativePath());

      }
      addFile(dir, false);
    }
    // the fetched paths are canonical, and basePath may not be (a symlink, or an 8.3 short name on Windows)
    String canonicalBasePath = new File(basePath).getCanonicalPath();
    for (String link : dir.getFiles()) {
      FetchedFile f = this.pf.fetcher.fetch(link);
      f.setRelativePath(f.getPath().substring(canonicalBasePath.length()+1));
      if (f.isFolder())
        loadPrePages(f, basePath);
      else
        loadPrePage(f, ppinfo);
    }
  }

  private boolean loadPages() throws Exception {
    boolean changed = false;
    for (String pagesDir: pf.pagesDirs) {
      FetchedFile dir = pf.fetcher.fetch(pagesDir);
      dir.setRelativePath("");
      if (!dir.isFolder())
        throw new Exception("page reference is not a folder");
      if (loadPages(dir, dir.getPath()))
        changed = true;
    }
    return changed;
  }

  private boolean loadPages(FetchedFile dir, String basePath) throws Exception {
    boolean changed = false;
    if (!pf.altMap.containsKey("page/"+dir.getPath())) {
      changed = true;
      pf.altMap.put("page/"+dir.getPath(), dir);
      dir.setProcessMode(FetchedFile.PROCESS_NONE);
      addFile(dir, true);
    }
    for (String link : dir.getFiles()) {
      FetchedFile f = this.pf.fetcher.fetch(link);
      f.setRelativePath(f.getPath().substring(basePath.length()+1));
      if (f.isFolder())
        changed = loadPages(f, basePath) || changed;
      else
        changed = loadPage(f) || changed;
    }
    return changed;
  }

  /**
   * The languages of a multi-language IG (i18n-default-lang, i18n-lang) name folders in the output, and the language
   * redirect pages send the browser to them (lang-redirects.js): so a language is only a language, and optionally a
   * region - 'en', 'fr-CA', 'es-419' - and nothing else
   */
  private String checkTranslationLang(String param, String value) {
    if (!isLanguageAndRegion(value)) {
      throw new FHIRException("The IG parameter "+param+" is '"+value+"', which isn't a language, or a language and region (such as 'en', 'fr-CA' or 'es-419')");
    }
    return value;
  }

  /** 2 or 3 letters, then optionally '-' and a region: 2 letters or 3 digits */
  static boolean isLanguageAndRegion(String value) {
    if (value == null) {
      return false;
    }
    int dash = value.indexOf('-');
    String lang = dash < 0 ? value : value.substring(0, dash);
    if (lang.length() < 2 || lang.length() > 3 || !allAscii(lang, true)) {
      return false;
    }
    if (dash < 0) {
      return true;
    }
    String region = value.substring(dash + 1);
    return (region.length() == 2 && allAscii(region, true)) || (region.length() == 3 && allAscii(region, false));
  }

  private static boolean allAscii(String s, boolean letters) {
    for (char c : s.toCharArray()) {
      boolean ok = letters ? (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') : c >= '0' && c <= '9';
      if (!ok) {
        return false;
      }
    }
    return true;
  }

  private boolean loadPage(FetchedFile file) {
    if (isIgnoredJekyllConfig(file)) {
      return false;
    }
    if (pf.resourceFileNames.contains(file.getPath())) {
      // the file has already been loaded as a resource, because this folder is both a path-resource folder and a
      // path-pages folder. If we loaded it as a page as well, it would be in pf.fileList twice, and the page copy
      // would be copied to the output as-is, overwriting the representation of the resource that the publisher
      // generates. See checkPageResourceDirOverlap(), which warns the user about the underlying configuration
      logDebugMessage(LogCategory.INIT, "Not loading "+file.getPath()+" as a page because it is already loaded as a resource");
      return false;
    }
    FetchedFile pre = pf.altMap.get("pre-page/"+file.getPath());
    if (pre != null) {
      // the file is in a folder that is both a template pre-process folder and a path-pages folder, so it's copied
      // to the temp directory twice: once under _includes (so it can be the target of a jekyll include) and once in
      // the root (so jekyll renders it as a page). Rather than loading the file a second time, which would put it in
      // pf.fileList twice, we register the page copy as an additional output on the file we already have. The root copy
      // is unprocessed source (for markdown, the author's .md lands in the output as is), so
      // checkPagePreProcessDirOverlap() warns the user about the underlying configuration
      pre.addOutput(file.getRelativePath(), FetchedFile.PROCESS_NONE, null);
      pf.altMap.put("page/"+file.getPath(), pre);
      return false;
    }
    FetchedFile existing = pf.altMap.get("page/"+file.getPath());
    if (existing == null || existing.getTime() != file.getTime() || existing.getHash() != file.getHash()) {
      file.setProcessMode(FetchedFile.PROCESS_NONE);
      addFile(file, true);
      pf.altMap.put("page/"+file.getPath(), file);
      return true;
    } else {
      return false;
    }
  }

  /**
   * A folder that is both a path-resource folder and a path-pages folder has all its files loaded twice: once as
   * resources, and once as pages. loadPage() suppresses the page copy for the files that are resources (if it didn't,
   * the raw source file would be copied over the publisher's own generated representation of the resource in the
   * output), but the configuration is still a mistake, and the author has no other way to find out that the files
   * they expected to be published as pages are not all being published.
   */
  private void checkPageResourceDirOverlap() {
    for (String p : pf.pagesDirs) {
      for (String r : pf.resourceDirs) {
        if (p.equals(r) || p.startsWith(r + File.separator) || r.startsWith(p + File.separator)) {
          String msg = "The folder "+relativeDir(p)+" is a page folder (path-pages), and "+relativeDir(r)+" is a resource folder (path-resource). "+
             "Files that are loaded as resources will not also be published as pages; if there are files in the folder that are not resources, and that need to be published, move them to a folder that is not a resource folder";
          log(msg);
          pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE,
              "ImplementationGuide.definition.parameter", msg, ValidationMessage.IssueSeverity.WARNING));
        }
      }
    }
  }

  /**
   * A folder that is both a template pre-process folder (input/pagecontent, input/pages, input/intro-notes etc, which the
   * template sends to _includes) and a path-pages folder has its files copied to the output a second time, unprocessed
   * (see loadPage()). For a markdown page that publishes the author's source - liquid, comments and all - next to the
   * page generated from it, and the html inspector reports it. The pre-process folders are already handled by the
   * template, so the path-pages entry is a mistake
   */
  private void checkPagePreProcessDirOverlap() {
    for (String p : pf.pagesDirs) {
      for (String pp : pf.prePagesDirs) {
        if (p.equals(pp) || p.startsWith(pp + File.separator) || pp.startsWith(p + File.separator)) {
          String msg = "The folder "+relativeDir(p)+" is a page folder (path-pages), and "+relativeDir(pp)+" is processed by the template already. "+
             "The files in it will also be copied to the output unprocessed (e.g. a page's source markdown, as a .md file next to the generated page). "+
             "Remove the path-pages parameter for "+relativeDir(p);
          log(msg);
          pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE,
              "ImplementationGuide.definition.parameter", msg, ValidationMessage.IssueSeverity.WARNING).setMessageId("IG_PAGES_PRE_PROCESS_OVERLAP"));
        }
      }
    }
  }

  private String relativeDir(String dir) {
    if (pf.rootDir != null && dir.length() > pf.rootDir.length() && dir.startsWith(pf.rootDir)) {
      return dir.substring(pf.rootDir.length()+1);
    } else {
      return dir;
    }
  }

  private void loadResources2(FetchedFile igf) throws Exception {
    if (!pf.resourceFactoryDirs.isEmpty()) {
      pf.fetcher.setResourceDirs(pf.resourceFactoryDirs);
      List<FetchedFile> resources = pf.fetcher.scan(null, pf.context, true, makeExemptions());
      for (FetchedFile ff : resources) {
        ff.start("loadResources");
        try {
          if (!ff.matches(igf) && !isBundle(ff)) {
            loadResource(ff, "scan folder "+statedFolder(ff));
          }
        } finally {
          ff.finish("loadResources");
        }
      }
    }
  }

  private boolean isBundle(FetchedFile ff) {
    File f = new File(ff.getName());
    String n = f.getName();
    if (n.endsWith(".json") || n.endsWith(".xml")) {
      n = n.substring(0, n.lastIndexOf("."));
    }
    for (String s : this.pf.bundles) {
      if (n.equals("bundle-"+s) || n.equals("Bundle-"+s) ) {
        return true;
      }
    }
    return false;
  }

  private boolean loadResource(FetchedFile f, String cause) throws Exception {
    logDebugMessage(LogCategory.INIT, "load "+f.getPath());
    boolean changed = noteFile(f.getPath(), f);
    if (changed) {
      loadAsElementModel(f, f.addResource(f.getName()), null, false, cause);
    }
    for (FetchedResource r : f.getResources()) {
      ImplementationGuide.ImplementationGuideDefinitionResourceComponent res = findIGReference(r.fhirType(), r.getId());
      if (res == null) {
        res = this.pf.publishedIg.getDefinition().addResource();
        if (!res.hasName()) {
          res.setName(r.getTitle());
        }
        if (!res.hasDescription()) {
          res.setDescription(((CanonicalResource) r.getResource()).getDescription().trim());
        }
        res.setReference(new Reference().setReference(r.fhirType()+"/"+r.getId()));
      }
      res.setUserData(UserDataNames.pub_loaded_resource, r);
      r.setResEntry(res);

      if (pf.customResourceNames.contains(r.fhirType())) {
        // we're automatically an example
        res.setIsExample(true);
        String url = "http://hl7.org/fhir/StructureDefinition/"+r.fhirType();
        StructureDefinition sd = pf.context.fetchResource(StructureDefinition.class, url);
        res.addProfile(sd.getVersionedUrl());
      }
    }
    return changed;
  }


  private void loadAsElementModel(FetchedFile file, FetchedResource r, ImplementationGuide.ImplementationGuideDefinitionResourceComponent srcForLoad, boolean suppressLoading, String cause) throws Exception {
    file.getErrors().clear();
    Element e = null;

    try {
      if (file.getContentType().contains("json")) {
        e = loadFromJson(file);
      } else if (file.getContentType().contains("xml")) {
        e = loadFromXml(file);
      } else if (file.getContentType().contains("fml")) {
        e = loadFromMap(file);
      } else {
        throw new Exception("Unable to determine file type for "+file.getName());
      }
    } catch (Exception ex) {
      throw new Exception("Unable to parse "+file.getName()+": " +ex.getMessage(), ex);
    }
    if (e == null)
      throw new Exception("Unable to parse "+file.getName()+": " +file.getErrors().get(0).summary());

    if (e != null) {
      try {
        String id;
        boolean altered = false;
        boolean binary = false;
        if (!pf.context.getResourceNamesAsSet().contains(e.fhirType())) {
          if (ExtensionUtilities.readBoolExtension(e.getProperty().getStructure(), ExtensionDefinitions.EXT_LOAD_AS_RESOURCE)) {
            String type = e.getProperty().getStructure().getTypeName();
            id = e.getIdBase();
            if (id == null) {
              id = Utilities.makeId(e.getStatedResourceId());
            }
            if (id == null) {
              id = new File(file.getPath()).getName();
              id = Utilities.makeId(id.substring(0, id.lastIndexOf(".")));
            }
            checkResourceUnique(type+"/"+id, file.getPath(), cause);
            r.setElement(e).setId(id).setType(type);
            binary = false;
          } else {
            id = new File(file.getPath()).getName();
            id = Utilities.makeId(id.substring(0, id.lastIndexOf(".")));
            // are we going to treat it as binary, or something else?
            checkResourceUnique("Binary/"+id, file.getPath(), cause);
            r.setElement(e).setId(id).setType("Binary");
            binary = true;
          }
        } else {
          id = e.getChildValue("id");

          if (Utilities.noString(id)) {
            if (e.hasChild("url")) {
              String url = e.getChildValue("url");
              String prefix = Utilities.pathURL(pf.igpkp.getCanonical(), e.fhirType())+"/";
              if (url.startsWith(prefix)) {
                id = e.getChildValue("url").substring(prefix.length());
                e.setChildValue("id", id);
                altered = true;
              }
              prefix = Utilities.pathURL(pf.altCanonical, e.fhirType())+"/";
              if (url.startsWith(prefix)) {
                id = e.getChildValue("url").substring(prefix.length());
                e.setChildValue("id", id);
                altered = true;
              }
              if (Utilities.noString(id)) {
                if (settings.isSimplifierMode()) {
                  id = file.getName();
                  System.out.println("Resource has no id in "+file.getPath()+" and canonical URL ("+url+") does not start with the IG canonical URL ("+prefix+")");
                } else {
                  throw new Exception("Resource has no id in "+file.getPath()+" and canonical URL ("+url+") does not start with the IG canonical URL ("+prefix+")");
                }
              }
            } else {
              id = fileNameTail(file.getName());
            }
            e.setChildValue("id", id);
            altered = true;
          }
          if (!Utilities.noString(e.getIdBase())) {
            checkResourceUnique(e.fhirType()+"/"+e.getIdBase(), file.getPath(), cause);
          }
          r.setId(id);
          r.setElement(e);
        }
        if (!suppressLoading) {
          if (srcForLoad == null)
            srcForLoad = findIGReference(r.fhirType(), r.getId());
          if (srcForLoad == null && !"ImplementationGuide".equals(r.fhirType())) {
            srcForLoad = pf.publishedIg.getDefinition().addResource();
            srcForLoad.getReference().setReference(r.fhirType()+"/"+r.getId());
          }
        }

        String ver = ExtensionUtilities.readStringExtension(srcForLoad, ExtensionDefinitions.EXT_IGP_LOADVERSION);
        if (ver == null)
          ver = r.getConfig() == null ? null : ostr(r.getConfig(), "version");
        if (ver == null)
          ver = pf.version; // fall back to global version

        // version check: for some conformance resources, they may be saved in a different version from that stated for the IG.
        // so we might need to convert them prior to loading. Note that this is different to the conversion below - we need to
        // convert to the current version. Here, we need to convert to the stated version. Note that we need to do this after
        // the first load above because above, we didn't have enough data to get the configuration, but we do now.
        if (!ver.equals(pf.version)) {
          if (file.getContentType().contains("json"))
            e = loadFromJsonWithVersionChange(file, ver, pf.version);
          else if (file.getContentType().contains("xml"))
            e = loadFromXmlWithVersionChange(file, ver, pf.version);
          else
            throw new Exception("Unable to determine file type for "+file.getName());
          r.setElement(e);
        }
        if (srcForLoad != null) {
          srcForLoad.setUserData(UserDataNames.pub_loaded_resource, r);
          r.setResEntry(srcForLoad);
          if (srcForLoad.hasProfile()) {
            r.getElement().setUserData(UserDataNames.map_profile, srcForLoad.getProfileList().get(0).getValue());
            r.getStatedProfiles().add(stripVersion(srcForLoad.getProfileList().get(0).getValue()));
          } else {
            String profile = pf.factoryProfileMap.get(file.getName());
            if (profile != null) {
              r.getStatedProfiles().add(stripVersion(profile));
            }
          }
        }
        pf.igpkp.findConfiguration(file, r);

        r.setTitle(e.getChildValue("name"));
        Element m = e.getNamedChild("meta");
        if (m != null) {
          List<Element> profiles = m.getChildrenByName("profile");
          for (Element p : profiles)
            r.getStatedProfiles().add(stripVersion(p.getValue()));
        }
        if ("1.0.1".equals(ver)) {
          file.getErrors().clear();
          org.hl7.fhir.dstu2.model.Resource res2 = null;
          if (file.getContentType().contains("json"))
            res2 = new org.hl7.fhir.dstu2.formats.JsonParser().parse(file.getSource());
          else if (file.getContentType().contains("xml"))
            res2 = new org.hl7.fhir.dstu2.formats.XmlParser().parse(file.getSource());
          org.hl7.fhir.model.core.Resource res = VersionConvertorFactory_10_N.convertResource(res2);
          e = convertToElement(r, res);
          r.setElement(e).setId(id).setTitle(e.getChildValue("name"));
          r.setResource(res);
        }
        if (new AdjunctFileLoader(pf.binaryPaths, pf.cql, isDebugLogging()).replaceAttachments1(file, r, metadataResourceNames())) {
          altered = true;
        }
        if (isNewML()) {
          if (e.canHaveChild("language") && !e.hasChild("language") && pf.langPolicy != ValidationPresenter.LanguagePopulationPolicy.NONE) {
            e.setChildValue("language", pf.defaultTranslationLang);
          }
          List<LanguageFileProducer.TranslationUnit> translations = findTranslations(r.fhirType(), r.getId(), r.getErrors());
          if (translations != null) {
            r.setHasTranslations(true);
            if (pf.langUtils.importFromTranslations(e, translations, r.getErrors()) > 0) {
              altered = true;
            }
          }
        }
        if (!binary && !pf.customResourceNames.contains(r.fhirType()) && ((altered && r.getResource() != null) || (ver.equals(Constants.VERSION) && r.getResource() == null && pf.context.getResourceNamesAsSet().contains(r.fhirType())))) {
          r.setResource(new ObjectConverter(pf.context).convert(r.getElement()));
          if (!r.getResource().hasId() && r.getId() != null) {
            r.getResource().setId(r.getId());
          }
        }
        if ((altered && r.getResource() == null)) {
          if (file.getContentType().contains("json")) {
            saveToJson(file, e);
          } else if (file.getContentType().contains("xml")) {
            saveToXml(file, e);
          }
        }
      } catch ( Exception ex ) {
        throw new Exception("Unable to determine type for  "+file.getName()+": " +ex.getMessage(), ex);
      }
    }
  }

  private Element loadFromMap(FetchedFile file) throws Exception {
    if (!VersionUtilities.isR4Plus(pf.context.getFHIRVersion())) {
      throw new Error("Loading Map Files is not supported for version "+VersionUtilities.getNameForVersion(pf.context.getFHIRVersion()));
    }
    FmlParser fp = new FmlParser(pf.context, pf.validator.getFHIRPathEngine());
    fp.setupValidation(ParserBase.ValidationPolicy.EVERYTHING);
    Element res = fp.parse(file.getErrors(), FileUtilities.bytesToString(file.getSource()));
    if (res == null) {
      throw new Exception("Unable to parse Map Source for "+file.getName());
    }
    return res;
  }

  private Element loadFromXml(FetchedFile file) throws Exception {
    org.hl7.fhir.services.elementmodel.XmlParser xp = new org.hl7.fhir.services.elementmodel.XmlParser(pf.context);
    xp.setAllowXsiLocation(true);
    xp.setupValidation(ParserBase.ValidationPolicy.EVERYTHING);
    Element res = xp.parseSingle(new ByteArrayInputStream(file.getSource()), file.getErrors());
    if (res == null) {
      throw new Exception("Unable to parse XML for "+file.getName());
    }
    return res;
  }

  private Element loadFromJson(FetchedFile file) throws Exception {
    org.hl7.fhir.services.elementmodel.JsonParser jp = new org.hl7.fhir.services.elementmodel.JsonParser(pf.context);
    jp.setupValidation(ParserBase.ValidationPolicy.EVERYTHING);
    jp.setAllowComments(true);
    jp.setLogicalModelResolver(pf.fetcher);
    return jp.parseSingle(new ByteArrayInputStream(file.getSource()), file.getErrors());
  }

  private void saveToXml(FetchedFile file, Element e) throws Exception {
    org.hl7.fhir.services.elementmodel.XmlParser xp = new org.hl7.fhir.services.elementmodel.XmlParser(pf.context);
    ByteArrayOutputStream bs = new ByteArrayOutputStream();
    xp.compose(e, bs, OutputStyle.PRETTY, null);
    file.setSource(bs.toByteArray());
  }

  private void saveToJson(FetchedFile file, Element e) throws Exception {
    org.hl7.fhir.services.elementmodel.JsonParser jp = new org.hl7.fhir.services.elementmodel.JsonParser(pf.context);
    ByteArrayOutputStream bs = new ByteArrayOutputStream();
    jp.compose(e, bs, OutputStyle.PRETTY, null);
    file.setSource(bs.toByteArray());
  }

  private Element loadFromXmlWithVersionChange(FetchedFile file, String srcV, String dstV) throws Exception {
    InputStream src = new ByteArrayInputStream(file.getSource());
    ByteArrayOutputStream dst = new ByteArrayOutputStream();
    if (VersionUtilities.isR3Ver(srcV) && VersionUtilities.isR2BVer(dstV)) {
      org.hl7.fhir.dstu3.model.Resource r3 = new org.hl7.fhir.dstu3.formats.XmlParser().parse(src);
      org.hl7.fhir.dstu2016may.model.Resource r14 = VersionConvertorFactory_14_30.convertResource(r3);
      new org.hl7.fhir.dstu2016may.formats.XmlParser().compose(dst, r14);
    } else if (VersionUtilities.isR3Ver(srcV) && Constants.VERSION.equals(dstV)) {
      org.hl7.fhir.dstu3.model.Resource r3 = new org.hl7.fhir.dstu3.formats.XmlParser().parse(src);
      org.hl7.fhir.model.core.Resource r5 = VersionConvertorFactory_30_N.convertResource(r3);
      new org.hl7.fhir.model.core.formats.XmlParser(pf.context.getModelContext()).compose(dst, r5);
    } else if (VersionUtilities.isR4Ver(srcV) && Constants.VERSION.equals(dstV)) {
      org.hl7.fhir.r4.model.Resource r4 = new org.hl7.fhir.r4.formats.XmlParser().parse(src);
      org.hl7.fhir.model.core.Resource r5 = VersionConvertorFactory_40_N.convertResource(r4);
      new org.hl7.fhir.model.core.formats.XmlParser(pf.context.getModelContext()).compose(dst, r5);
    } else if (VersionUtilities.isR5Ver(srcV) && Constants.VERSION.equals(dstV)) {
      org.hl7.fhir.r5.model.Resource r5 = new org.hl7.fhir.r5.formats.XmlParser().parse(src);
      org.hl7.fhir.model.core.Resource rN = VersionConvertorFactory_50_N.convertResource(r5);
      new org.hl7.fhir.model.core.formats.XmlParser(pf.context.getModelContext()).compose(dst, rN);
    } else {
      throw new Exception("Conversion from "+srcV+" to "+dstV+" is not supported yet"); // because the only know reason to do this is 3.0.1 --> 1.40
    }
    org.hl7.fhir.services.elementmodel.XmlParser xp = new org.hl7.fhir.services.elementmodel.XmlParser(pf.context);
    xp.setAllowXsiLocation(true);
    xp.setupValidation(ParserBase.ValidationPolicy.EVERYTHING);
    file.getErrors().clear();
    Element res = xp.parseSingle(new ByteArrayInputStream(dst.toByteArray()), file.getErrors());
    if (res == null) {
      throw new Exception("Unable to parse XML for "+file.getName());
    }
    return res;
  }

  private Element loadFromJsonWithVersionChange(FetchedFile file, String srcV, String dstV) throws Exception {
    throw new Exception("Version converting JSON resources is not supported yet"); // because the only know reason to do this is Forge, and it only works with XML
  }


  private boolean noteFile(ImplementationGuide.ImplementationGuideDefinitionResourceComponent key, FetchedFile file) {
    pf.resourceFileNames.add(file.getPath()); // whether or not it's changed, this file is a resource, and is not also a page
    FetchedFile existing = pf.fileMap.get(key);
    if (existing == null || existing.getTime() != file.getTime() || existing.getHash() != file.getHash()) {
      pf.fileList.add(file);
      pf.fileMap.put(key, file);
      addFile(file, false);
      return true;
    } else {
      for (FetchedFile f : pf.fileList) {
        if (file.getPath().equals(f.getPath())) {
          throw new Error("Attempt to process the same source resource twice: "+file.getPath());
        }
      }
      pf.fileList.add(existing); // this one is already parsed
      return false;
    }
  }


  private void loadAsBinaryResource(FetchedFile file, FetchedResource r, ImplementationGuide.ImplementationGuideDefinitionResourceComponent srcForLoad, String format, String cause) throws Exception {
    file.getErrors().clear();
    Binary bin = new Binary();
    String id = srcForLoad.getReference().getReference();
    if (id.startsWith("Binary/")) {
      bin.setId(id.substring(7));
    } else {
      throw new Exception("Unable to determine Resource id from reference: "+id);
    }
    bin.setContent(file.getSource());
    bin.setContentType(format);
    Element e = new ObjectConverter(pf.context).convert(bin);
    checkResourceUnique(e.fhirType()+"/"+e.getIdBase(), file.getPath(), cause);
    r.setElement(e).setId(bin.getId());
    r.setResource(bin);
    r.setResEntry(srcForLoad);
    srcForLoad.setUserData(UserDataNames.pub_loaded_resource, r);
    r.setResEntry(srcForLoad);
    if (srcForLoad.hasProfile()) {
      r.getElement().setUserData(UserDataNames.pub_logical, srcForLoad.getProfileList().get(0).getValue());
      r.setExampleUri(srcForLoad.getProfileList().get(0).getValue());
    }
    pf.igpkp.findConfiguration(file, r);
    srcForLoad.setUserData(UserDataNames.pub_loaded_resource, r);
  }

  private String stripVersion(String url) {
    return url.endsWith("|"+ pf.businessVersion) ? url.substring(0, url.lastIndexOf("|")) : url;
  }


  private void loadConformance1(boolean first) throws Exception {
    boolean any = false;
    for (FetchedFile f : pf.fileList) {
      if (!f.isLoaded()) {
        any = true;
      }
    }
    if (any) {
      log("Process "+(first ? "": "Additional ")+"Loaded Resources");
      for (String s : metadataResourceNames()) {
        load(s, !Utilities.existsInList(s, "Evidence", "EvidenceVariable")); // things that have changed in R6 that aren't internally critical
      }
      if (pf.pinDest != null) {
        FetchedResource r = fetchByResource("Parameters", pf.pinDest);
        Parameters pp = (Parameters) new ObjectConverter(pf.context).convert(r.getElement());
        pf.context.getManager().setExpansionParameters(pp);
      }
      log("Generating Snapshots");
      generateSnapshots();
      for (FetchedFile f : pf.fileList) {
        f.setLoaded(true);
      }
    }
  }


  private void load(String type, boolean isMandatory) throws Exception {
    for (FetchedFile f : pf.fileList) {
      if (!f.isLoaded()) {
        f.start("load");
        try {
          for (FetchedResource r : f.getResources()) {
            loadResourceContent(type, isMandatory, f, r);
          }
        } finally {
          f.finish("load");
        }
      }
    }
  }

  public void loadResourceContent(String type, boolean isMandatory, FetchedFile f, FetchedResource r) throws Exception {

    if (r.fhirType().equals(type)) {
      logDebugMessage(LogCategory.PROGRESS, "process res: "+r.fhirType()+"/"+r.getId());
      if (r.getResource() == null) {
        try {
          if (isCustomResource(f)) {
            // actually, we already loaded it - we need to use that instance
            StructureDefinition sd = pf.context.fetchResource(StructureDefinition.class, r.getElement().getNamedChildValue("url"));
            r.setResource(sd);
            r.setElement(new ObjectConverter(this.pf.context).convert(sd));
          } else {
            if (f.getBundleType() == FetchedFile.FetchedBundleType.NATIVE) {
              r.setResource(parseInternal(f, r));
            } else {
              r.setResource(parse(f));
            }
          }
          r.getResource().setUserData(UserDataNames.pub_element, r.getElement());
        } catch (Exception e) {
          if (isMandatory) {
            throw new FHIRException("Error parsing "+f.getName()+": "+e.getMessage(), e);

          } else {
            System.out.println("Error parsing "+f.getName()+": "+e.getMessage()); // , e);
          }
        }
      }
      if (r.getResource() instanceof CanonicalResource) {
        CanonicalResource bc = (CanonicalResource) r.getResource();
        if (bc == null) {
          throw new Exception("Error: conformance resource "+f.getPath()+" could not be loaded");
        }
        boolean altered = false;
        if (bc.hasUrl()) {
          if (this.pf.adHocTmpDir == null && !this.pf.listedURLExemptions.contains(bc.getUrl()) && !isExampleResource(bc) && !canonicalUrlIsOk(bc)) {
            if (!bc.fhirType().equals("CapabilityStatement") || !bc.getUrl().contains("/Conformance/")) {
              f.getErrors().add(new ValidationMessage(ValidationMessage.Source.ProfileValidator, ValidationMessage.IssueType.INVALID, bc.fhirType()+".where(url = '"+bc.getUrl()+"')", "Conformance resource "+f.getPath()+" - the canonical URL ("+Utilities.pathURL(this.pf.igpkp.getCanonical(), bc.fhirType(),
                      bc.getId())+") does not match the URL ("+bc.getUrl()+"). Use the special-url parameter if you really mean for it not to match", ValidationMessage.IssueSeverity.ERROR).setMessageId(PublisherMessageIds.RESOURCE_CANONICAL_MISMATCH));
              // throw new Exception("Error: conformance resource "+f.getPath()+" canonical URL ("+Utilities.pathURL(igpkp.getCanonical(), bc.fhirType(), bc.getId())+") does not match the URL ("+bc.getUrl()+")");
            }
          }
        } else if (bc.hasId()) {
          bc.setUrl(Utilities.pathURL(this.pf.igpkp.getCanonical(), bc.fhirType(), bc.getId()));
        } else {
          throw new Exception("Error: conformance resource "+f.getPath()+" has neither id nor url");
        }
        checkExtensionNaming(f, bc);
        if (replaceLiquidTags(bc)) {
          altered = true;
        }
        CommaSeparatedStringBuilder b = new CommaSeparatedStringBuilder();
        if (this.pf.businessVersion != null) {
          altered = true;
          b.append("version="+ this.pf.businessVersion);
          bc.setVersion(this.pf.businessVersion);
        } else if (this.pf.defaultBusinessVersion != null && !bc.hasVersion()) {
          altered = true;
          b.append("version="+ this.pf.defaultBusinessVersion);
          bc.setVersion(this.pf.defaultBusinessVersion);
        }
        if (!r.isExample()) {
          if (this.pf.wgm != null) {
            if (!bc.hasExtension(ExtensionDefinitions.EXT_WORKGROUP)) {
              altered = true;
              b.append("wg="+ this.pf.wgm);
              bc.addExtension(ExtensionDefinitions.EXT_WORKGROUP, new CodeType(this.pf.wgm));
            } else if (!this.pf.wgm.equals(ExtensionUtilities.readStringExtension(bc, ExtensionDefinitions.EXT_WORKGROUP))) {
              altered = true;
              b.append("wg="+ this.pf.wgm);
              bc.getExtensionByUrl(ExtensionDefinitions.EXT_WORKGROUP).setValue(new CodeType(this.pf.wgm));
            }
          } else if (this.pf.defaultWgm != null && !bc.hasExtension(ExtensionDefinitions.EXT_WORKGROUP)) {
            altered = true;
            b.append("wg="+ this.pf.defaultWgm);
            bc.addExtension(ExtensionDefinitions.EXT_WORKGROUP, new CodeType(this.pf.defaultWgm));
          }
        }

        if (this.pf.contacts != null && !this.pf.contacts.isEmpty()) {
          altered = true;
          b.append("contact");
          bc.getContactList().clear();
          bc.getContactList().addAll(this.pf.contacts);
        } else if (!bc.hasContact() && this.pf.defaultContacts != null && !this.pf.defaultContacts.isEmpty()) {
          altered = true;
          b.append("contact");
          bc.getContactList().addAll(this.pf.defaultContacts);
        }
        if (this.pf.contexts != null && !this.pf.contexts.isEmpty()) {
          altered = true;
          b.append("useContext");
          bc.getUseContextList().clear();
          bc.getUseContextList().addAll(this.pf.contexts);
        } else if (!bc.hasUseContext() && this.pf.defaultContexts != null && !this.pf.defaultContexts.isEmpty()) {
          altered = true;
          b.append("useContext");
          bc.getUseContextList().addAll(this.pf.defaultContexts);
        }
        // Todo: Enable these
        if (this.pf.copyright != null && !bc.hasCopyright() && bc.supportsCopyright()) {
          altered = true;
          b.append("copyright="+ this.pf.copyright);
          bc.setCopyrightElement(this.pf.copyright);
        } else if (!bc.hasCopyright() && this.pf.defaultCopyright != null && bc.supportsCopyright()) {
          altered = true;
          b.append("copyright="+ this.pf.defaultCopyright);
          bc.setCopyrightElement(this.pf.defaultCopyright);
        }
        if (bc.hasCopyright() && bc.getCopyright().contains("{{{year}}}")) {
          bc.setCopyright(bc.getCopyright().replace("{{{year}}}", Integer.toString(Calendar.getInstance().get(Calendar.YEAR))));
          altered = true;
          b.append("copyright="+bc.getCopyright());
        }
        // some canonical resources (e.g. Group, CompartmentDefinition) have no jurisdiction or identifier: Max is 0 for those, and adding one throws
        if (bc.getJurisdictionMax() != 0 && this.pf.jurisdictions != null && !this.pf.jurisdictions.isEmpty()) {
          altered = true;
          b.append("jurisdiction");
          bc.getJurisdictionList().clear();
          bc.getJurisdictionList().addAll(this.pf.jurisdictions);
        } else if (bc.getJurisdictionMax() != 0 && !bc.hasJurisdiction() && this.pf.defaultJurisdictions != null && !this.pf.defaultJurisdictions.isEmpty()) {
          altered = true;
          b.append("jurisdiction");
          bc.getJurisdictionList().addAll(this.pf.defaultJurisdictions);
        }
        if (this.pf.publisher != null) {
          altered = true;
          b.append("publisher="+ this.pf.publisher);
          bc.setPublisherElement(this.pf.publisher);
        } else if (!bc.hasPublisher() && this.pf.defaultPublisher != null) {
          altered = true;
          b.append("publisher="+ this.pf.defaultPublisher);
          bc.setPublisherElement(this.pf.defaultPublisher);
        }


        // the date is the date of the build if apply-date is true, or if apply-version is true and apply-date isn't false
        // (the date has to change when the version does), and always when the resource has no date
        boolean applyDate = this.pf.applyDate != null ? this.pf.applyDate : this.pf.businessVersion != null;
        if (applyDate || !bc.hasDate()) {
          altered = true;
          b.append("date");
          bc.setDateElement(new DateTimeType(this.pf.getExecTime()));
        }
        if (!bc.hasStatus()) {
          altered = true;
          StandardsStatus sStatus = ExtensionUtilities.getStandardsStatus(bc);
          if (sStatus == StandardsStatus.TRIAL_USE || sStatus == StandardsStatus.NORMATIVE) {
            b.append("status=active");
            bc.setStatus(PublicationStatus.ACTIVE);
          } else if (sStatus == StandardsStatus.WITHDRAWN || sStatus == StandardsStatus.DEPRECATED) {
            b.append("status=retired");
            bc.setStatus(PublicationStatus.RETIRED);
          } else {
            b.append("status=draft");
            bc.setStatus(Enumerations.PublicationStatus.DRAFT);
          }
        }
        if (new AdjunctFileLoader(this.pf.binaryPaths, this.pf.cql, isDebugLogging()).replaceAttachments2(f, r)) {
          altered = true;
        }
        if (this.pf.oidRoot != null && bc.getIdentifierMax() != 0 && !hasOid(bc.getIdentifierList())) {
          String oid = getOid(r.fhirType(), bc.getIdBase());
          bc.getIdentifierList().add(new Identifier().setSystem("urn:ietf:rfc:3986").setValue("urn:oid:"+oid));
          altered = true;
        }
        if (r.getResource() != null && pf.cql.processArtifact(f, r.getResource())) {
          altered = true;
        }

        if (!(bc instanceof StructureDefinition)) {
          // can't do structure definitions yet, because snapshots aren't generated, and not all are registered.
          // do it later when generating snapshots
          altered = checkCanonicalsForVersions(f, bc, false) || altered;
        }

        if (altered) {
          if ((this.pf.langPolicy == ValidationPresenter.LanguagePopulationPolicy.ALL || this.pf.langPolicy == ValidationPresenter.LanguagePopulationPolicy.OTHERS)) {
            if (!this.pf.sourceIg.hasLanguage()) {
              if (r.getElement().hasChild("language")) {
                bc.setLanguage(null);
              }
            } else {
              bc.setLanguage(this.pf.sourceIg.getLanguage());
            }
          }

          if (Utilities.existsInList(r.fhirType(), "GraphDefinition")) {
            f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.PROCESSING, bc.fhirType()+".where(url = '"+bc.getUrl()+"')",
                    "The resource needed to modified during loading to apply common headers "+b.toString()+" but this isn't possible for the type "+r.fhirType()+" because version conversion isn't working completely",
                    ValidationMessage.IssueSeverity.WARNING).setMessageId(PublisherMessageIds.RESOURCE_CONVERSION_NOT_POSSIBLE));
          } else {
            r.setElement(convertToElement(r, bc));
          }
        }
        this.pf.igpkp.checkForPath(f, r, bc, false);
        try {
          // check if it's a preregistered additional resource, and unregister the pre-registration if it is
          StructureDefinition sdTemp = getAdditionalResources(bc.getUrl());
          if (sdTemp != null) {
            // anything parsed before now - every instance of the resource in the IG - holds the
            // pre-registered definition in its element model properties, and keeps holding it after
            // the swap below. It was registered straight from the file, before there was any path
            // configuration, so it has no web path, and every property link rendered from those
            // instances comes out as "null#Type.element". Give it the path we just worked out
            sdTemp.setWebPath(bc.getWebPath());
            // the IG's own copy of the definition is what gets published and what replaces the
            // pre-registration in the context, so it has to carry the additional-resource flag too.
            // It usually is the pre-registered instance (see isCustomResource), but if the file was
            // parsed afresh the flag - which the source isn't required to have - would be lost
            markAsAdditionalResource(bc, r.getElement());
            this.pf.context.dropResource(sdTemp);
          }
          if (bc instanceof ImplementationGuide) {
            // The context gets a copy of the IG resource, as it is now. The publisher goes on changing its own right through
            // the build (the pages and extensions that generation adds), and sealing the context freezes what the context
            // holds. Nothing looks those later changes up through the context, and they aren't validated
            this.pf.context.cacheResourceFromPackage(bc.copy(Base.COPY_DATA), this.pf.packageInfo);
          } else {
            this.pf.context.cacheResourceFromPackage(bc, this.pf.packageInfo);
          }
        } catch (Exception e) {
          throw new Exception("Exception loading "+bc.getUrl()+": "+e.getMessage(), e);
        }
      }
    } else if (r.fhirType().equals("Bundle")) {
      boolean altered = false;
      Bundle b = (Bundle) r.getResource();
      if (b == null) {
        try {
          b = (Bundle) convertFromElement(r.getElement());
          r.setResource(b);
        } catch (Exception e) {
          logDebugMessage(LogCategory.PROGRESS, "Ignoring conformance resources in Bundle "+f.getName()+" because :"+e.getMessage());
        }
      }
      if (b != null) {
        for (Bundle.BundleEntryComponent be : b.getEntryList()) {
          if (be.hasResource() && be.getResource().fhirType().equals(type)) {
            CanonicalResource mr = (CanonicalResource) be.getResource();
            altered = checkCanonicalsForVersions(f, mr, false) || altered;
            if (mr.hasUrl()) {
              if (!mr.hasWebPath()) {
                this.pf.igpkp.checkForPath(f,  r,  mr, true);
              }
              this.pf.context.cacheResourceFromPackage(mr, this.pf.packageInfo);
            } else
              logDebugMessage(LogCategory.PROGRESS, "Ignoring resource "+type+"/"+mr.getId()+" in Bundle "+f.getName()+" because it has no canonical URL");

          }
        }
      }
      if (altered) {
        r.setElement(convertToElement(r, b));
      }
    }
  }

  /**
   * An additional resource definition is pre-registered straight from the file, before any version
   * is applied to anything, while the copy of it that loads as an IG resource has the IG's version
   * stamped on it (apply-version / default-version both take pf.sourceIg.getVersion()). If the two
   * disagree, the pre-registration is never matched to the loaded resource, so it is never dropped
   * and the build carries two definitions of the same resource type - which shows up much later as
   * unresolvable "null#Type.element" links, or worse. So the version has to be the IG's, or absent,
   * in which case we fill it in. Anything else stops the build here, where it can still be
   * explained, rather than somewhere downstream where it can't
   */
  private void checkAdditionalResourceVersions() {
    if (!pf.sourceIg.hasVersion()) {
      return;
    }
    String igVersion = pf.sourceIg.getVersion();
    for (int i = 0; i < additionalResources.size(); i++) {
      StructureDefinition sd = additionalResources.get(i);
      String src = i < pf.additionalResourceFiles.size() ? pf.additionalResourceFiles.get(i) : sd.getUrl();
      if (!sd.hasVersion()) {
        sd.setVersion(igVersion);
      } else if (!igVersion.equals(sd.getVersion())) {
        throw new Error("The additional resource definition "+src+" ("+sd.getUrl()+") has version '"+sd.getVersion()+
            "', but this IG has version '"+igVersion+"'. An additional resource definition must either have no version, "+
            "or the same version as the IG - remove the version from the file, or change it to '"+igVersion+"'");
      }
    }
  }

  /**
   * Ensure that the definition of an additional resource carries the additional-resource flag (true),
   * both on the resource and on its element model (which is what is published). The flag is a fact
   * about how the IG is configured, not something the source definition is expected to say
   */
  private void markAsAdditionalResource(CanonicalResource bc, Element e) {
    if (!ExtensionUtilities.readBoolExtension(bc, ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE)) {
      if (bc.hasExtension(ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE)) {
        bc.getExtensionByUrl(ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE).setValue(new BooleanType(true));
      } else {
        bc.addExtension(ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE, new BooleanType(true));
      }
    }
    if (e != null) {
      Element ext = e.getExtension(ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE);
      if (ext == null) {
        ext = e.addElement("extension");
        ext.setChildValue("url", ExtensionDefinitions.EXT_ADDITIONAL_RESOURCE);
      }
      ext.setChildValue("value[x]", new BooleanType(true));
    }
  }

  /**
   * The pre-registered definition of an additional resource, matched on url alone rather than on
   * the versioned url. checkAdditionalResourceVersions makes the two versions agree, so the
   * versioned url would work as well - but the url is the identity here (an IG declares at most
   * one additional-resource definition per type), and matching on it keeps this independent of
   * when and how a version gets applied to the loaded copy
   */
  private StructureDefinition getAdditionalResources(String url) {
    for (StructureDefinition sd : additionalResources) {
      if (url.equals(sd.getUrl())) {
        return sd;
      }
    }
    return null;
  }

  private boolean isCustomResource(FetchedFile f) throws IOException {
    for (String fn : pf.customResourceFiles) {
      if (Utilities.path(pf.rootDir, fn).equals(f.getPath())) {
        return true;
      }
    }
    for (String fn : pf.additionalResourceFiles) {
      if (ManagedFileAccess.file(Utilities.path(pf.rootDir, fn)).getCanonicalPath().equals(f.getPath())) { // fetched files have canonical paths
        return true;
      }
    }
    return false;
  }

  private Resource parseInternal(FetchedFile file, FetchedResource res) throws Exception {
    String parseVersion = pf.version;
    if (!file.getResources().isEmpty()) {
      parseVersion = str(file.getResources().get(0).getConfig(), "version", pf.version);
    }
    ByteArrayOutputStream bs = new ByteArrayOutputStream();
    new org.hl7.fhir.services.elementmodel.XmlParser(pf.context).compose(res.getElement(), bs, OutputStyle.NORMAL, null);
    return parseContent("Entry "+res.getId()+" in "+file.getName(), "xml", parseVersion, bs.toByteArray());
  }


  private void processFactories(List<String> factories) throws IOException {
    LiquidEngine liquid = new LiquidEngine(pf.context, pf.validator.getExternalHostServices());
    for (String f : factories) {
      String rootFolder = FileUtilities.getDirectoryForFile(this.settings.getConfigFile());
      File path = ManagedFileAccess.file(Utilities.path(rootFolder, f));
      if (!path.exists()) {
        throw new FHIRException("factory source '"+f+"' not found");
      }
      File log = ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(path.getAbsolutePath()), "log"));
      if (!log.exists()) {
        FileUtilities.createDirectory(log.getAbsolutePath());
      }

      JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(path);
      for (JsonObject fact : json.forceArray("factories").asJsonObjects()) {
        TestDataFactory tdf = new TestDataFactory(this.pf.context, fact, liquid, this.pf.validator.getFHIRPathEngine(), this.pf.igpkp.getCanonical(), rootFolder, log.getAbsolutePath(), this.pf.factoryProfileMap, this.pf.context.getLocale());
        log("Execute Test Data Factory '"+tdf.getName()+"'. Log in "+tdf.statedLog());
        tdf.execute();
      }
    }
  }

  private boolean canonicalUrlIsOk(CanonicalResource bc) {
    if (bc.getUrl().equals(Utilities.pathURL(pf.igpkp.getCanonical(), bc.fhirType(), bc.getId()))) {
      return true;
    }
    if (pf.altCanonical != null) {
      if (bc.getUrl().equals(Utilities.pathURL(pf.altCanonical, bc.fhirType(), bc.getId()))) {
        return true;
      }
      if (pf.altCanonical.equals("http://hl7.org/fhir") && "CodeSystem".equals(bc.fhirType()) && bc.getUrl().equals(Utilities.pathURL(pf.altCanonical, bc.getId()))) {
        return true;
      }
    }
    return false;
  }


  private boolean replaceLiquidTags(DomainResource resource) {
    if (!resource.hasText() || !resource.getText().hasDiv()) {
      return false;
    }
    Map<String, String> vars = new HashMap<>();
    vars.put("{{site.data.fhir.path}}", pf.igpkp.specPath()+"/");
    return new LiquidEngine(pf.context, pf.validator.getExternalHostServices()).replaceInHtml(resource.getText().getDiv(), vars);
  }


  private String getOid(String type, String id) {
    String ot = oidNodeForType(type);
    String oid = pf.oidIni.getStringProperty(type, id);
    if (oid != null) {
      return oid;
    }
    Integer keyR = pf.oidIni.getIntegerProperty("Key", type);
    int key = keyR == null ? 0 : keyR.intValue();
    key++;
    oid = pf.oidRoot +"."+ot+"."+key;
    pf.oidIni.setIntegerProperty("Key", type, key, null);
    pf.oidIni.setStringProperty(type, id, oid, null);
    pf.oidIni.save();
    return oid;
  }

  private String oidNodeForType(String type) {
    switch (type) {
      case "ActivityDefinition" : return "11";
      case "ActorDefinition" : return "12";
      case "CapabilityStatement" : return "13";
      case "ChargeItemDefinition" : return "14";
      case "Citation" : return "15";
      case "CodeSystem" : return "16";
      case "CompartmentDefinition" : return "17";
      case "ConceptMap" : return "18";
      case "ConditionDefinition" : return "19";
      case "EffectEvidenceSynthesis" : return "20";
      case "EventDefinition" : return "21";
      case "Evidence" : return "22";
      case "EvidenceReport" : return "23";
      case "EvidenceVariable" : return "24";
      case "ExampleScenario" : return "25";
      case "GraphDefinition" : return "26";
      case "ImplementationGuide" : return "27";
      case "Library" : return "28";
      case "Measure" : return "29";
      case "MessageDefinition" : return "30";
      case "NamingSystem" : return "31";
      case "ObservationDefinition" : return "32";
      case "OperationDefinition" : return "33";
      case "PlanDefinition" : return "34";
      case "Questionnaire" : return "35";
      case "Requirements" : return "36";
      case "ResearchDefinition" : return "37";
      case "ResearchElementDefinition" : return "38";
      case "RiskEvidenceSynthesis" : return "39";
      case "SearchParameter" : return "40";
      case "SpecimenDefinition" : return "41";
      case "StructureDefinition" : return "42";
      case "StructureMap" : return "43";
      case "SubscriptionTopic" : return "44";
      case "TerminologyCapabilities" : return "45";
      case "TestPlan" : return "46";
      case "TestScript" : return "47";
      case "ValueSet" : return "48";
      default: return "10";
    }
  }


}
