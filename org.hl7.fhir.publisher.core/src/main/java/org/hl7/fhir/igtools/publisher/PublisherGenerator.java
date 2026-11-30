package org.hl7.fhir.igtools.publisher;

import org.apache.commons.exec.CommandLine;
import org.apache.commons.exec.DefaultExecutor;
import org.apache.commons.exec.ExecuteWatchdog;
import org.apache.commons.exec.PumpStreamHandler;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.SystemUtils;
import org.apache.commons.text.StringEscapeUtils;
import org.hl7.fhir.convertors.advisors.impl.BaseAdvisor_10_50;
import org.hl7.fhir.convertors.factory.*;
import org.hl7.fhir.model.utilities.*;
import org.hl7.fhir.services.context.IWorkerContext;
import org.hl7.fhir.standalone.utilities.NpmPackageVersionConverter;
import org.hl7.fhir.convertors.misc.ProfileVersionAdaptor;
import org.hl7.fhir.exceptions.FHIRException;
import org.hl7.fhir.igtools.publisher.comparators.PreviousVersionComparator;
import org.hl7.fhir.igtools.renderers.*;
import org.hl7.fhir.igtools.renderers.CodeSystemRenderer;
import org.hl7.fhir.igtools.renderers.NamingSystemRenderer;
import org.hl7.fhir.igtools.renderers.ExampleScenarioRenderer;
import org.hl7.fhir.igtools.renderers.OperationDefinitionRenderer;
import org.hl7.fhir.igtools.renderers.QuestionnaireRenderer;
import org.hl7.fhir.igtools.renderers.QuestionnaireResponseRenderer;
import org.hl7.fhir.igtools.renderers.StructureDefinitionRenderer;
import org.hl7.fhir.igtools.renderers.StructureMapRenderer;
import org.hl7.fhir.igtools.renderers.ValueSetRenderer;
import org.hl7.fhir.igtools.spreadsheets.ColumnWidthCache;
import org.hl7.fhir.igtools.spreadsheets.ObservationSummarySpreadsheetGenerator;
import org.hl7.fhir.igtools.spreadsheets.ProfileSpreadsheetGenerator;
import org.hl7.fhir.igtools.spreadsheets.ProfileSpreadsheetPrefetcher;
import org.hl7.fhir.igtools.web.IGReleaseVersionUpdater;
import org.hl7.fhir.model.Base;
import org.hl7.fhir.model.fml.StructureMap;
import org.hl7.fhir.model.utilities.formats.FhirFormat;
import org.hl7.fhir.model.utilities.formats.OutputStyle;
import org.hl7.fhir.services.conformance.ConstraintJavaGenerator;
import org.hl7.fhir.services.conformance.profile.ProfileUtilities;
import org.hl7.fhir.services.context.ContextUtilities;
import org.hl7.fhir.services.elementmodel.Element;
import org.hl7.fhir.services.elementmodel.Manager;
import org.hl7.fhir.services.elementmodel.ObjectConverter;
import org.hl7.fhir.services.elementmodel.ParserBase;
import org.hl7.fhir.model.extensions.ExtensionDefinitions;
import org.hl7.fhir.model.extensions.ExtensionUtilities;
import org.hl7.fhir.services.fhirpath.FHIRPathEngine;
import org.hl7.fhir.model.core.formats.JsonParser;
import org.hl7.fhir.model.core.formats.RdfParser;
import org.hl7.fhir.model.core.formats.XmlParser;
import org.hl7.fhir.services.fml.StructureMapTools;
import org.hl7.fhir.services.liquid.BaseJsonWrapper;
import org.hl7.fhir.services.liquid.LiquidEngine;
import org.hl7.fhir.model.core.*;
import org.hl7.fhir.model.core.Enumeration;
import org.hl7.fhir.services.openapi.OpenApiGenerator;
import org.hl7.fhir.services.openapi.Writer;
import org.hl7.fhir.services.renderers.*;
import org.hl7.fhir.services.renderers.spreadsheets.CodeSystemSpreadsheetGenerator;
import org.hl7.fhir.services.renderers.spreadsheets.ConceptMapSpreadsheetGenerator;
import org.hl7.fhir.services.renderers.spreadsheets.StructureDefinitionSpreadsheetGenerator;
import org.hl7.fhir.services.renderers.spreadsheets.ValueSetSpreadsheetGenerator;
import org.hl7.fhir.services.renderers.utils.RenderingContext;
import org.hl7.fhir.services.renderers.utils.Resolver;
import org.hl7.fhir.services.renderers.utils.ResourceWrapper;
import org.hl7.fhir.services.sql.Runner;
import org.hl7.fhir.services.sql.StorageJson;
import org.hl7.fhir.services.sql.StorageSqlite3;
import org.hl7.fhir.services.terminology.ExpansionOptions;
import org.hl7.fhir.services.terminology.ValidationResult;
import org.hl7.fhir.services.terminology.ValueSetExpansionOutcome;
import org.hl7.fhir.services.utilities.MappingSheetParser;
import org.hl7.fhir.services.utilities.NPMPackageGenerator;
import org.hl7.fhir.services.utilities.ResourceSorters;
import org.hl7.fhir.utilities.*;
import org.hl7.fhir.utilities.i18n.LanguageTag;
import org.hl7.fhir.utilities.i18n.RenderingI18nContext;
import org.hl7.fhir.utilities.i18n.subtag.LanguageSubtagRegistry;
import org.hl7.fhir.utilities.i18n.subtag.LanguageSubtagRegistryLoader;
import org.hl7.fhir.utilities.json.model.JsonArray;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.json.model.JsonProperty;
import org.hl7.fhir.utilities.json.model.JsonString;
import org.hl7.fhir.utilities.npm.NpmPackage;
import org.hl7.fhir.utilities.npm.NpmPackageSigner;
import org.hl7.fhir.utilities.npm.ToolsVersion;
import org.hl7.fhir.utilities.settings.FhirSettings;
import org.hl7.fhir.utilities.turtle.Turtle;
import org.hl7.fhir.utilities.validation.ValidationMessage;
import org.hl7.fhir.utilities.validation.ValidationOptions;
import org.hl7.fhir.utilities.xhtml.*;
import org.hl7.fhir.utilities.xml.XMLUtil;
import org.hl7.fhir.utilities.xml.XmlEscaper;
import org.hl7.fhir.validation.special.PackageReGenerator;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.*;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Supplier;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hl7.fhir.igtools.publisher.Publisher.*;
import org.hl7.fhir.utilities.filesystem.ManagedFileAccess;

/**
 * this class is part of the Publisher Core cluster, and handles all the routines that generate content (other than QA). See @Publisher for discussion
 */

public class PublisherGenerator extends PublisherBase implements BaseRenderer.ReferenceResolver {

  public class Item {
    public Item(FetchedFile f, FetchedResource r, String sort) {
      this.f= f;
      this.r = r;
      this.sort = sort;
    }
    public Item() {
      // TODO Auto-generated constructor stub
    }
    private String sort;
    private FetchedFile f;
    private FetchedResource r;
  }
  public class ItemSorter implements Comparator<Item> {

    @Override
    public int compare(Item a0, Item a1) {
      return a0.sort.compareTo(a1.sort);
    }
  }


  public class ListItemEntry {

    private String id;
    private String link;
    private String name;
    private String desc;
    private String type;
    private String title;
    private Element element;

    public ListItemEntry(String type, String id, String link, String name, String title, String desc, Element element) {
      super();
      this.type = type;
      this.id = id;
      this.link = link;
      this.name = name;
      this.title = title;
      this.desc = desc;
      this.element = element;
    }

    public String getId() {
      return id;
    }

    public String getLink() {
      return link;
    }

    public String getName() {
      return name;
    }

    public String getTitle() {
      return title;
    }

    public String getDesc() {
      return desc;
    }

    public String getType() {
      return type;
    }

  }

  public class ListViewSorterById implements Comparator<ListItemEntry> {
    @Override
    public int compare(ListItemEntry arg0, ListItemEntry arg1) {
      return arg0.getId().compareTo(arg1.getId());
    }
  }

  public class ListViewSorterByName implements Comparator<ListItemEntry> {
    @Override
    public int compare(ListItemEntry arg0, ListItemEntry arg1) {
      return arg0.getName().toLowerCase().compareTo(arg1.getName().toLowerCase());
    }
  }

  private class ImplementationGuideDefinitionPageComponentComparator implements Comparator<ImplementationGuide.ImplementationGuideDefinitionPageComponent> {
    @Override
    public int compare(ImplementationGuide.ImplementationGuideDefinitionPageComponent x, ImplementationGuide.ImplementationGuideDefinitionPageComponent y) {
      try {
        return x.getName().compareTo(y.getName());
      } catch (FHIRException e) {
        // TODO Auto-generated catch block
        e.printStackTrace();
        return 0;
      }
    }
  }


  // watch mode: what this build keeps for a page-only rebuild (see PageRebuild), or null
  private PageRebuild pageRebuild;
  // while regeneratePages() writes the pages again
  private boolean regeneratingPages;
  // whether the last Jekyll run returned an error after it said it had succeeded
  boolean jekyllReturnedError;

  public void setPageRebuild(PageRebuild pageRebuild) {
    this.pageRebuild = pageRebuild;
  }

  public PublisherGenerator(PublisherSettings settings) {
    super(settings);
  }

  public void generate() throws Exception {
    if (settings.isSimplifierMode()) {
      return;
    }

    for (String s : pf.context.getBinaryKeysAsSet()) {
      if (needFile(s)) {
        if (pf.makeQA) {
          checkMakeFile(pf.context.getBinaryForKey(s), Utilities.path(pf.qaDir, s), pf.otherFilesStartup);
        }
        checkMakeFile(pf.context.getBinaryForKey(s), Utilities.path(pf.tempDir, s), pf.otherFilesStartup);
        for (String l : allLangs()) {
          checkMakeFile(fillLangTemplate(pf.context.getBinaryForKey(s), l), Utilities.path(pf.tempDir, l, s), pf.otherFilesStartup);
        }
      }
    }

    pf.bdr = new BaseRenderer(pf.context, checkAppendSlash(pf.specPath), pf.igpkp, pf.specMaps, pageTargets(), pf.markdownEngine, pf.packge, pf.rc, this);

    forceDir(pf.tempDir);
    forceDir(Utilities.path(pf.tempDir, "_includes"));
    forceDir(Utilities.path(pf.tempDir, "_data"));
    if (pf.hasTranslations) {
      forceDir(pf.tempLangDir);
    }
    pf.rc.setNoHeader(true);
    pf.rcLangs.setNoHeader(true);

    pf.otherFilesRun.add(Utilities.path(pf.outputDir, "package.tgz"));
    pf.otherFilesRun.add(Utilities.path(pf.outputDir, "package.manifest.json"));
    pf.otherFilesRun.add(Utilities.path(pf.tempDir, "package.db"));
    DBBuilder db = pf.generatingDatabase ? new DBBuilder(Utilities.path(pf.tempDir, "package.db"), pf.context, pf.rc, pf.cu, pf.fileList) : null;
    try {
      copyData();
      for (String rg : pf.regenList) {
        regenerate(rg);
      }
      for (FetchedFile f : pf.changeList) {
        for (FetchedResource r : f.getResources()) {
          if (r.getResource() != null) {
            if (!r.getResource().hasWebPath()) {
              r.getResource().setWebPath(pf.igpkp.getLinkFor(r, true));
            }
          }
          if (r.getElement() != null) {
            if (!r.getElement().hasWebPath()) {
              r.getElement().setWebPath(pf.igpkp.getLinkFor(r, true));
            }
          }
        }
      }

      updateImplementationGuide();
      generateDataFile(db);

      logMessage("Generate Native Outputs");

      generateNativeOutputs(db);
      if (db != null) {
        db.finishResources();
      }

      generateConstants();
      generateViewDefinitions(db);
      if (!pf.changeList.isEmpty()) {
        // the code system and value set lists add a few rows to the database for each entry
        if (db != null) {
          db.startList();
        }
        try {
          if (isNewML()) {
            for (String l : allLangs()) {
              generateSummaryOutputsBefore(db, l, pf.rcLangs.get(l));
            }
          } else {
            generateSummaryOutputsBefore(db, null, pf.rc);
          }
        } finally {
          if (db != null) {
            db.finishList();
          }
        }
      }
      templateBeforeGenerate();
      if (pf.saveExpansionParams) {
        try (FileOutputStream stream = ManagedFileAccess.outStream(Utilities.path(pf.tempDir, "parameters-expansion-parameters.json"))) {
          new JsonParser(pf.context.getModelContext()).setOutputStyle(OutputStyle.NORMAL).compose(stream, pf.context.getExpansionParameters());
        }
        try (FileOutputStream stream = ManagedFileAccess.outStream(Utilities.path(pf.tempDir, "parameters-expansion-parameters.xml"))) {
          new XmlParser(pf.context.getModelContext()).setOutputStyle(OutputStyle.NORMAL).compose(stream, pf.context.getExpansionParameters());
        }
      }

      logMessage("Generate HTML Outputs");
      // the resources don't change while the html is generated, so what they use only needs to be worked out once
      pf.sdUsageCache = new IdentityHashMap<>();
      try {
        for (FetchedFile f : pf.changeList) {
          f.start("generate2");
          try {
            if (pf.rapido != null && !settings.isGenerationOff() && pf.rapido.canReplay(f, RapidoTracker.PHASE_HTML)) {
              replayGeneration(f, RapidoTracker.PHASE_HTML);
              convertForRendering(f);
              redoRenderingChanges(f);
            } else {
              if (pf.rapido != null) {
                pf.rapido.startRecording(f, RapidoTracker.PHASE_HTML);
              }
              generateHtmlOutputs(f, false, db, null);
              if (pf.rapido != null) {
                pf.rapido.stopRecording();
              }
            }
          } finally {
            f.finish("generate2");
          }
        }
      } finally {
        pf.sdUsageCache = null;
      }

      logMessage("Generate Spreadsheets");
      columnWidths = new ColumnWidthCache();
      // the files whose spreadsheets are reused from the last build: decided before the prefetcher starts, so that it
      // doesn't build their workbooks
      Set<FetchedFile> replaySheets = new HashSet<>();
      if (pf.rapido != null && !settings.isGenerationOff()) {
        for (FetchedFile f : pf.changeList) {
          if (pf.rapido.canReplay(f, RapidoTracker.PHASE_SHEETS)) {
            replaySheets.add(f);
          }
        }
      }
      spreadsheetPrefetcher = startSpreadsheetPrefetcher(replaySheets);
      try {
        for (FetchedFile f : pf.changeList) {
          f.start("generate2");
          try {
            if (replaySheets.contains(f)) {
              replayGeneration(f, RapidoTracker.PHASE_SHEETS);
              // the rows in the all-profiles spreadsheets. A phase that threw isn't replayed, so this didn't throw last
              // time: an exception now is reported as generateResourceSpreadsheets reports it
              for (FetchedResource r : f.getResources()) {
                if (r.getResource() instanceof StructureDefinition) {
                  try {
                    addToAllProfiles(r, (StructureDefinition) r.getResource(), new ArrayList<>());
                  } catch (Exception e) {
                    log("Exception generating resource "+f.getName()+"::"+r.fhirType()+"/"+r.getId()+": "+e.getMessage());
                    f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, r.fhirType(), "Error Rendering Resource: "+e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
                  }
                }
              }
            } else {
              if (pf.rapido != null) {
                pf.rapido.startRecording(f, RapidoTracker.PHASE_SHEETS);
              }
              generateSpreadsheets(f, false, db);
              if (pf.rapido != null) {
                pf.rapido.stopRecording();
              }
            }
          } finally {
            f.finish("generate2");
          }
        }
      } finally {
        if (spreadsheetPrefetcher != null) {
          if (spreadsheetPrefetcher.getFallbacks() > 0) {
            log("Spreadsheets: "+spreadsheetPrefetcher.getFallbacks()+" profile workbook(s) could not be built ahead, and were built in order instead (first: "+spreadsheetPrefetcher.getFirstFailure()+")");
          }
          spreadsheetPrefetcher.close();
          spreadsheetPrefetcher = null;
        }
      }
      if (pf.allProfilesCsv != null) {
        pf.allProfilesCsv.dump();
      }
      if (pf.allProfilesXlsx != null) {
        pf.allProfilesXlsx.configure();
        String path = Utilities.path(pf.tempDir, "all-profiles.xlsx");
        try (FileOutputStream stream = ManagedFileAccess.outStream(path)) {
          pf.allProfilesXlsx.finish(stream);
        }
        pf.otherFilesRun.add(Utilities.path(pf.tempDir, "all-profiles.xlsx"));
        pf.allProfilesXlsx.dump();
      }
      columnWidths = null;

      logMessage("Generate Summaries");


      for (String s : pf.profileTestCases) {
        logMessage("Running Profile Tests Cases in "+s);
        new ProfileTestCaseExecutor(pf.rootDir, pf.context, pf.validator, pf.fileList).execute(s);
      }
      if (!pf.changeList.isEmpty()) {
        if (isNewML()) {
          for (String l : allLangs()) {
            generateSummaryOutputsAfter(l, pf.rcLangs.get(l));
          }
        } else {
          generateSummaryOutputsAfter(null, pf.rc);
        }
        if (pf.rapido != null && !pf.rapido.isCompleteBuild()) {
          RapidoSteps steps = pf.rapido.getSteps();
          log("Rapido Mode: reused "+steps.getReused()+" of "+(steps.getReused()+steps.getRun())+" sets of resource lists");
        }
      }
      pf.template.rapidoSummary();
      genBasePages();
    } finally {
      // close it even when generation fails, or the open file can't be deleted on Windows
      if (db != null) {
        db.closeUp();
      }
    }
    FileUtilities.bytesToFile(pf.extensionTracker.generate(), Utilities.path(pf.tempDir, "usage-stats.json"));
    try {
      log("Sending Usage Stats to Server");
      pf.extensionTracker.sendToServer("https://tx.fhir.org/ext-tracker");
    } catch (Exception e) {
      log("Submitting Usage Stats failed: "+e.getMessage());
    }
    pf.realmRules.addOtherFiles(pf.otherFilesRun, pf.outputDir);
    pf.previousVersionComparator.addOtherFiles(pf.otherFilesRun, pf.outputDir, pf.getExemptHtmlPatterns());
    if (pf.ipaComparator != null) {
      pf.ipaComparator.addOtherFiles(pf.otherFilesRun, pf.outputDir);
    }
    if (pf.ipsComparator != null) {
      pf.ipsComparator.addOtherFiles(pf.otherFilesRun, pf.outputDir);
    }
    pf.otherFilesRun.add(Utilities.path(pf.tempDir, "usage-stats.json"));

    Set<String> urls = new HashSet<>();
    for (DataSetInformation t : pf.dataSets) {
      processDataSet(urls, t);
    }
    saveResolvedUrls(urls);

    printMemUsage();
    log("Reclaiming memory...");
    if (pf.hasCheckedDependencies) {
      // rapido: what the files wrote in the temp folder, and what an earlier build wrote that no file writes now
      RapidoOutputs.Change change = new RapidoOutputs(pf.vsCache, pf.tempDir).update(pf.fileList, pf.changeList);
      if (change != null) {
        pf.otherFilesRun.addAll(change.getKept());
        for (String gone : change.getGone()) {
          if (!isValidFile(gone)) { // unless something else wrote it in this build
            ManagedFileAccess.file(gone).delete();
          }
        }
        cleanOutput(pf.tempDir);
      } else {
        log("Rapido Mode: what the unchanged files wrote in the temp folder isn't known, so nothing is removed from it");
      }
    } else {
      cleanOutput(pf.tempDir);
    }
    for (FetchedFile f : pf.fileList) {
      f.trim();
    }
    if (pf.txUnloadEarly) {
      // memory-starved IGs opt into unloading terminology now, before HTML inspection.
      // The trade-off is that conformance statement rendering (which needs terminology) won't work.
      pf.context.unload();
    }
    for (RelatedIG ig : pf.relatedIGs) {
      ig.dump();
    }
    System.gc();
    printMemUsage();

    if (pageRebuild != null) {
      try {
        checkPageRebuild();
      } catch (Exception e) {
        // only watch mode needs it: the build goes on
        pageRebuild.notReusable("it couldn't be told if a page rebuild can follow this build (" + e + ")");
        log("Couldn't tell if a page rebuild can follow this build: " + e);
      }
    }
    finishGenerate(null);
  }

  /**
   * Whether watch mode sees changes in the folder (see Publisher.execute()), or it has only what the build puts there
   * (the template's folder, which the build makes from the template)
   */
  private boolean isWatched(String folder) throws IOException {
    java.nio.file.Path p = ManagedFileAccess.file(folder).getCanonicalFile().toPath();
    for (String w : new String[] {"input", "fsh", "fsh-generated", "template"}) {
      if (p.startsWith(ManagedFileAccess.file(Utilities.path(pf.rootDir, w)).getCanonicalFile().toPath())) {
        return true;
      }
    }
    return false;
  }

  /**
   * Why a page-only rebuild (see PageRebuild) can't reuse what this build did, if it can't: these are the cases where
   * something before Jekyll could depend on the content of a page, or the output doesn't go where the rebuild expects it
   */
  void checkPageRebuild() throws IOException {
    if (!isNewML() && (pf.hasTranslations || !pf.translationLangs.isEmpty())) {
      pageRebuild.notReusable("the IG is translated, but not in the multi-language template format");
    }
    // the languages that each page is written in again from its translation (see generateFileOutput())
    List<String> langs = new ArrayList<>();
    for (String l : allLangs()) {
      if (!Objects.equals(pf.defaultTranslationLang, l)) {
        langs.add(l);
      }
    }
    pageRebuild.setPageLanguages(langs);
    // watch mode doesn't see changes outside the folders it watches: a rebuild after one would miss it
    for (String ts : pf.translationSources) {
      if (!isWatched(Utilities.path(pf.rootDir, ts))) {
        pageRebuild.notReusable("the translations in " + ts + " are outside the folders that are watched");
      }
    }
    if (!pf.pageFactories.isEmpty()) {
      // they are made again only in a build, from files that may be anywhere
      pageRebuild.notReusable("the IG has page factories");
    }
    // (the loader has taken out the folders that don't exist, such as the default pages folder)
    List<String> pageDirs = new ArrayList<>(pf.pagesDirs);
    pageDirs.addAll(pf.prePagesDirs);
    for (String d : pageDirs) {
      if (!isWatched(d)) {
        pageRebuild.notReusable("the pages in " + d + " are outside the folders that are watched");
      }
    }
    if (settings.isGenerationOff() || settings.isSimplifierMode()) {
      pageRebuild.notReusable("the IG isn't generated by Jekyll");
    }
    if (settings.getDestDir() != null) {
      pageRebuild.notReusable("the output is copied to another folder");
    }
    if (settings.getMode() != null && settings.getMode() != PublisherUtils.IGBuildMode.MANUAL) {
      pageRebuild.notReusable("this isn't a local build");
    }
    if (pf.changeList.isEmpty()) {
      pageRebuild.notReusable("the package wasn't built");
    }
    if (pf.txUnloadEarly) {
      // the pages would be rendered again with the terminology unloaded
      pageRebuild.notReusable("the terminology is unloaded early (tx-unload-early)");
    }
    // so far: then nothing is kept (counted again when the build has finished)
    pageRebuild.checkTxFailures();
    if (pf.template != null) {
      String reason = pf.template.whyNoPageRebuild();
      if (reason != null) {
        pageRebuild.notReusable(reason);
      } else {
        pageRebuild.setScriptInputs(pf.template.getScriptInputs());
      }
    }
  }

  /**
   * The pages that the build wraps the page in, if it is one that has a page template (see applyPageTemplate()): what
   * they say doesn't depend on the page's content
   */
  private Set<String> wrapperPaths(FetchedFile f) throws IOException {
    Set<String> res = new HashSet<>();
    String rp = f.getRelativePath();
    String inc = "_includes" + File.separator;
    if (rp != null && rp.startsWith(inc) && (rp.endsWith(".md") || rp.endsWith(".xml"))) {
      String p = rp.substring(inc.length(), rp.lastIndexOf('.')) + ".html";
      res.add(Utilities.path(pf.tempDir, p));
      if (isNewML()) {
        for (String l : allLangs()) {
          res.add(Utilities.path(pf.tempDir, l, p));
        }
      }
    }
    return res;
  }

  /**
   * Watch mode: copies the pages to the temp folder again after only their content (or that of their translations)
   * changed (see PageRebuild); returns the files whose content changed
   */
  public List<String> regeneratePages(List<FetchedFile> pages) throws Exception {
    List<String> res = new ArrayList<>();
    regeneratingPages = true;
    try {
      for (FetchedFile f : pages) {
        File src = ManagedFileAccess.file(f.getPath());
        f.setSource(FileUtilities.fileToBytes(src));
        f.setTime(src.lastModified());
        List<String> dsts = pageOutputPaths(f);
        // what the build wrote for the page: these, and the pages it wraps the page in
        Set<String> others = new HashSet<>(f.getOutputNames());
        if (!others.containsAll(dsts)) {
          throw new IOException("The page " + f.getPath() + " was written to " + f.getOutputNames() + ", not " + dsts);
        }
        others.removeAll(dsts);
        others.removeAll(wrapperPaths(f));
        if (!others.isEmpty()) {
          throw new IOException("The page " + f.getPath() + " was also written to " + others);
        }
        List<byte[]> before = new ArrayList<>();
        for (String dst : dsts) {
          if (!pf.allOutputs.remove(dst.toLowerCase())) {
            throw new IOException("The page " + f.getPath() + " was not written to " + dst + " before");
          }
          File df = ManagedFileAccess.file(dst);
          before.add(df.isFile() ? FileUtilities.fileToBytes(df) : null);
        }
        int count = pf.allOutputs.size();
        generateHtmlOutputs(f, false, null, null);
        if (dsts.contains(Utilities.path(pf.tempDir, "searchform.html"))) {
          // as the build does before Jekyll
          fixSearchForm();
        }
        if (pf.allOutputs.size() != count + dsts.size()) {
          throw new IOException("The page " + f.getPath() + " could not be written again");
        }
        if (pf.pagesWithCustomContent.contains(f)) {
          throw new IOException("The page " + f.getPath() + " now has content that depends on the resources");
        }
        f.trim();
        for (int i = 0; i < dsts.size(); i++) {
          File df = ManagedFileAccess.file(dsts.get(i));
          if (!df.exists() || !Arrays.equals(before.get(i), FileUtilities.fileToBytes(df))) {
            res.add(dsts.get(i));
          }
        }
      }
    } finally {
      regeneratingPages = false;
    }
    return res;
  }

  /**
   * The files in the temp folder that generateFileOutput() writes for a page that is copied there as it is: one for
   * each output, and in a translated IG, one for each language as well
   */
  private List<String> pageOutputPaths(FetchedFile f) throws IOException {
    List<String> res = new ArrayList<>();
    for (FetchedFile.Output o : f.getOutputs()) {
      if (writesLangOutputs(f)) {
        for (String l : allLangs()) {
          res.add(langOutputPath(o, l));
        }
      }
      res.add(Utilities.path(pf.tempDir, o.getRelativePath()));
    }
    return res;
  }

  /** Whether generateFileOutput() writes the file again for each language (from its translation, if it has one) */
  private boolean writesLangOutputs(FetchedFile f) {
    return isNewML() && !f.getStatedPath().contains(File.separator+"template"+File.separator);
  }

  /** Where generateFileOutput() writes the output in language l */
  private String langOutputPath(FetchedFile.Output o, String l) throws IOException {
    if (o.getRelativePath().startsWith("_includes"+File.separator)) {
      return Utilities.path(this.pf.tempDir, addLangFolderToFilename(o.getRelativePath(), l));
    } else {
      return Utilities.path(this.pf.tempDir, l, o.getRelativePath());
    }
  }

  interface PageRebuildStep {
    void run() throws IOException;
  }

  /**
   * Watch mode: keeps what a page rebuild after this build needs, unless the build already knows one can't follow it.
   * If that fails, the build goes on: only a page rebuild can't follow it
   */
  void keepForPageRebuild(PageRebuildStep step) {
    if (pageRebuild == null || !pageRebuild.mayBeReusable()) {
      return;
    }
    try {
      step.run();
    } catch (IOException | RuntimeException e) {
      log("Unable to keep the state for a page rebuild: " + e);
      pageRebuild.notReusable("its state couldn't be kept (" + e + ")");
      pageRebuild.discard();
      pageRebuild = null;
    }
  }

  /**
   * Once Jekyll has run: the template's check. In a page rebuild, what it reported in the build is among the messages
   * put back, so it must report the same, Jekyll must have written the same files, and the package step's files, which
   * Jekyll removed, are put back
   */
  void afterJekyll(PageRebuild replay) throws IOException {
    if (replay != null) {
      if (pf.template != null) {
        replay.checkOnCheckMessages(pf.template.onCheckEvent(pf.context, pf.publishedIg));
      }
      replay.checkJekyllOutputs();
      replay.restorePackageOutputs();
    } else {
      if (!settings.isGenerationOff()) {
        templateOnCheck();
      }
      // what the check wrote is written again in a page rebuild: only the package step's files are kept
      keepForPageRebuild(() -> pageRebuild.afterJekyll());
    }
  }

  /**
   * The part of the build that comes after everything has been written to the temp folder: Jekyll, the template's
   * check, the package, the html checks, the final zip. A page-only rebuild (replay != null) has put the temp folder
   * back as it was when Jekyll ran (apart from the changed pages), runs the template's check again, which must report
   * what it did in the build, and puts back what the package step wrote instead of running it again
   */
  public void finishGenerate(PageRebuild replay) throws Exception {
    if (replay == null) {
      fixSearchForm();
      if (!settings.isGenerationOff()) {
        templateBeforeJekyll();
      }
      keepForPageRebuild(() -> pageRebuild.beforeJekyll());
    }

    jekyllReturnedError = false;
    boolean jekyllOk = runTool();
    if (replay != null && (!jekyllOk || jekyllReturnedError)) {
      // its output may be incomplete: a complete build tells
      throw new IOException(jekyllOk ? "Jekyll returned an error" : "Jekyll failed");
    }
    if (jekyllOk) {
      afterJekyll(replay);

      if (replay == null && !pf.changeList.isEmpty()) {
        File df = makeSpecFile();
        addFileToNpm(NPMPackageGenerator.Category.OTHER, "spec.internals", FileUtilities.fileToBytes(df.getAbsolutePath()));
        addFileToNpm(NPMPackageGenerator.Category.OTHER, "validation-summary.json", validationSummaryJson());
        addFileToNpm(NPMPackageGenerator.Category.OTHER, "validation-oo.json", validationSummaryOO());
        for (String t : pf.testDirs) {
          addTestDir(ManagedFileAccess.file(t), t);
        }
        for (DataSetInformation t : pf.dataSets) {
          processDataSetContent(t);
        }
        for (String n : pf.otherDirs) {
          File f = ManagedFileAccess.file(n);
          if (f.exists()) {
            for (File ff : f.listFiles()) {
              if (!SimpleFetcher.isIgnoredFile(f.getName())) {
                addFileToNpm(NPMPackageGenerator.Category.OTHER, ff.getName(), FileUtilities.fileToBytes(ff.getAbsolutePath()));
              }
            }
          } else {
            logMessage("Other Directory not found: "+n);
          }
        }
        File pr = ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(settings.getConfigFile()), "publication-request.json"));
        if (settings.getMode() != PublisherUtils.IGBuildMode.PUBLICATION && pr.exists()) {
          addFileToNpm(NPMPackageGenerator.Category.OTHER, "publication-request.json", FileUtilities.fileToBytes(pr));
        }
        pf.npm.finish();
        reportRenamedPackageFiles(pf.npm);
        ensureCorePackageDependency(pf.npm);
        for (NPMPackageGenerator vnpm : pf.vnpms.values()) {
          vnpm.finish();
          ensureCorePackageDependency(vnpm);
        }
        for (NPMPackageGenerator vnpm : pf.lnpms.values()) {
          vnpm.finish();
          ensureCorePackageDependency(vnpm);
        }
        if (pf.r4tor4b.canBeR4() && pf.r4tor4b.canBeR4B()) {
          try {
            pf.r4tor4b.clonePackage(pf.npmName, pf.npm.filename());
          } catch (Exception e) {
            pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, "package.tgz", "Error converting pacakge to R4B: "+e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
          }
        }
        // the combined package is made from package.tgz, so it has to wait until that has been written. It needs
        // terminology for the expansions, which is still loaded here unless the IG unloads it early
        if (pf.txUnloadEarly) {
          log("Not generating the combined package: terminology has been unloaded (tx-unload-early)");
        } else {
          genCombinedPackage();
        }

        if (settings.getMode() == null || settings.getMode() == PublisherUtils.IGBuildMode.MANUAL) {
          if (settings.isCacheVersion()) {
            try (FileInputStream in = ManagedFileAccess.inStream(pf.npm.filename())) {
              pf.pcm.addPackageToCache(pf.packageId(), pf.publishedIg.getVersion(), in, "[output]");
            }
          } else {
            try (FileInputStream in = ManagedFileAccess.inStream(pf.npm.filename())) {
              pf.pcm.addPackageToCache(pf.packageId(), "dev", in, "[output]");
            }
            if (pf.branchName != null) {
              try (FileInputStream in = ManagedFileAccess.inStream(pf.npm.filename())) {
                pf.pcm.addPackageToCache(pf.packageId(), "dev$"+ pf.branchName, in, "[output]");
              }
            }
          }
        } else if (settings.getMode() == PublisherUtils.IGBuildMode.PUBLICATION) {
          try (FileInputStream in = ManagedFileAccess.inStream(pf.npm.filename())) {
            pf.pcm.addPackageToCache(pf.packageId(), pf.publishedIg.getVersion(), in, "[output]");
          }
        }
        JsonArray json = new JsonArray();
        for (String s : pf.generateVersions) {
          json.add(PublisherIGLoader.suffixName(s));
          //generatePackageVersion(npm.filename(), s);
        }
        FileUtilities.bytesToFile(org.hl7.fhir.utilities.json.parser.JsonParser.composeBytes(json), Utilities.path(pf.outputDir, "sub-package-list.json"));
        generateZips(df);
        keepForPageRebuild(() -> pageRebuild.afterPackage());
      }
    }

    log("Checking Output HTML");
    String statusMessage;
    Map<String, String> statusMessages = new HashMap<>();
    if (settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD) {
      statusMessage = pf.rc.formatPhrase(RenderingI18nContext.STATUS_MSG_AUTOBUILD, Utilities.escapeXml(pf.sourceIg.present()), Utilities.escapeXml(pf.sourceIg.getPublisher()), Utilities.escapeXml(workingVersion()), gh(), pf.igpkp.getCanonical());
      for (String lang : allLangs()) {
        statusMessages.put(lang, pf.rcLangs.get(lang).formatPhrase(RenderingI18nContext.STATUS_MSG_AUTOBUILD, Utilities.escapeXml(pf.sourceIg.present()), Utilities.escapeXml(pf.sourceIg.getPublisher()), Utilities.escapeXml(workingVersion()), gh(), pf.igpkp.getCanonical()));
      }
    } else if (settings.getMode() == PublisherUtils.IGBuildMode.PUBLICATION) {
      statusMessage = pf.rc.formatPhrase(RenderingI18nContext.STATUS_MSG_PUBLICATION_HOLDER);
      for (String lang : allLangs()) {
        statusMessages.put(lang, pf.rcLangs.get(lang).formatPhrase(RenderingI18nContext.STATUS_MSG_PUBLICATION_HOLDER));
      }
    } else {
      statusMessage = pf.rc.formatPhrase(RenderingI18nContext.STATUS_MSG_LOCAL_BUILD, Utilities.escapeXml(pf.sourceIg.present()), Utilities.escapeXml(workingVersion()), pf.igpkp.getCanonical());
      for (String lang : allLangs()) {
        statusMessages.put(lang, pf.rcLangs.get(lang).formatPhrase(RenderingI18nContext.STATUS_MSG_LOCAL_BUILD, Utilities.escapeXml(pf.sourceIg.present()), Utilities.escapeXml(workingVersion()), pf.igpkp.getCanonical()));
      }
    }

    pf.realmRules.addOtherFiles(pf.inspector.getExceptions(), pf.outputDir);
    pf.previousVersionComparator.addOtherFiles(pf.inspector.getExceptions(), pf.outputDir, pf.getExemptHtmlPatterns());
    if (pf.ipaComparator != null) {
      pf.ipaComparator.addOtherFiles(pf.inspector.getExceptions(), pf.outputDir);
    }
    if (pf.ipsComparator != null) {
      pf.ipsComparator.addOtherFiles(pf.inspector.getExceptions(), pf.outputDir);
    }

    if (!settings.isGenerationOff()) {
      AIProcessor ai = new AIProcessor(pf.inspector.getRootFolder());
      if (isNewML()) {
        ai.processNewTemplates(allLangs());
      } else {
        ai.processOldTemplates();
      }
    }

    pf.inspector.setReqFolder(pf.repoRoot);
    pf.inspector.setDefaultLang(pf.defaultTranslationLang);
    pf.inspector.setTranslationLangs(pf.translationLangs);


    if (pf.previousVersionComparator != null) {
      for (PreviousVersionComparator.VersionInstance vi : pf.previousVersionComparator.getVersionList()) {
        pf.inspector.getComparisonFiles().add("comparison-v"+vi.getVersion()+"/index.html");
      }
    }
    if (pf.ipaComparator != null) {
      pf.inspector.getComparisonFiles().addAll(pf.ipaComparator.getIndexFiles());
    }
    if (pf.ipsComparator != null) {
      pf.inspector.getComparisonFiles().addAll(pf.ipsComparator.getIndexFiles());
    }
    List<ValidationMessage> linkmsgs = settings.isGenerationOff() ? new ArrayList<ValidationMessage>() : pf.inspector.check(statusMessage, statusMessages);
    int bl = 0;
    int lf = 0;
    for (ValidationMessage m : ValidationPresenter.filterMessages(null, linkmsgs, true, pf.suppressedMessages)) {
      if (ValidationPresenter.isBrokenLink(m)) {
        bl++;
      } else if (m.getLevel() == ValidationMessage.IssueSeverity.ERROR && m.getType() != ValidationMessage.IssueType.NOTFOUND) {
        lf++;
      } else if (m.getLevel() == ValidationMessage.IssueSeverity.FATAL) {
        throw new Exception(m.getMessage());
      }
    }
    log("  ... "+Integer.toString(pf.inspector.total())+" html "+checkPlural("file", pf.inspector.total())+", "+Integer.toString(lf)+" "+checkPlural("page", lf)+" invalid xhtml ("+Integer.toString((lf*100)/(pf.inspector.total() == 0 ? 1 : pf.inspector.total()))+"%)");
    log("  ... "+Integer.toString(pf.inspector.links())+" "+checkPlural("link", pf.inspector.links())+", "+Integer.toString(bl)+" broken "+checkPlural("link", bl)+" ("+Integer.toString((bl*100)/(pf.inspector.links() == 0 ? 1 : pf.inspector.links()))+"%)");
    pf.errors.addAll(linkmsgs);
    if (pf.brokenLinksError && bl > 0) {
      throw new Error("Halting build because broken links have been found, and these are disallowed in the IG control file");
    }
    if (settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD && !pf.inspector.getPublishBoxOK()) {
      throw new FHIRException("The auto-build infrastructure does not publish IGs unless the publish-box is present ("+ pf.inspector.getPublishboxParsingSummary()+"). For further information, see note at http://wiki.hl7.org/index.php?title=FHIR_Implementation_Guide_Publishing_Requirements#HL7_HTML_Standards_considerations");
    }
    generateFragmentUsage();
    signPackages();
    log("Build final .zip");
    if (settings.getMode() == PublisherUtils.IGBuildMode.PUBLICATION) {
      IGReleaseVersionUpdater igvu = new IGReleaseVersionUpdater(pf.outputDir, null, null, new ArrayList<>(), new ArrayList<>(), null, pf.outputDir);
      String fragment = pf.sourceIg.present()+" - Downloaded Version "+ pf.businessVersion +" See the <a href=\""+ pf.igpkp.getCanonical()+"/history.html\">Directory of published versions</a></p>";
      igvu.updateStatement(fragment, 0, null);
    }
    if (settings.getThreads() > 0) {
      // the same entries, compressed on the extra threads (-threads)
      new ParallelFolderZip(settings.getThreads()).write(Utilities.path(pf.tempDir, "full-ig.zip"), pf.outputDir, "site/",
          "index.html", REDIRECT_SOURCE.getBytes(StandardCharsets.UTF_8));
    } else {
      ZipGenerator zip = new ZipGenerator(Utilities.path(pf.tempDir, "full-ig.zip"));
      zip.addFolder(pf.outputDir, "site/", false);
      zip.addFileSource("index.html", REDIRECT_SOURCE, false);
      zip.close();
    }
    FileUtilities.copyFile(Utilities.path(pf.tempDir, "full-ig.zip"), Utilities.path(pf.outputDir, "full-ig.zip"));
    log("Final .zip built");
    if (!pf.txUnloadEarly) {
      // default path: terminology stayed loaded through HTML inspection (so conformance
      // statement rendering works); unload it now that the inspector is complete.
      unloadContext(replay);
    }
  }

  /**
   * Unloads the context once the html checks are done, unless a page rebuild may follow (it checks the html again with
   * it: PageRebuild.discard() unloads it), or this is one
   */
  void unloadContext(PageRebuild replay) {
    if (pageRebuild != null && pageRebuild.isKept()) {
      pageRebuild.unloadContextWhenDiscarded();
    } else if (replay == null) {
      pf.context.unload();
      System.gc();
    }
  }

  private void generateConstants() throws IOException {
    fragment("ul-open", "<ul>", pf.otherFilesRun, System.currentTimeMillis(), "ul-open",  "constant", null);
    fragment("ul-close", "</ul>", pf.otherFilesRun, System.currentTimeMillis(), "ul-close",  "constant", null);
    fragment("ol-open", "<ol>", pf.otherFilesRun, System.currentTimeMillis(), "ol-open",  "constant", null);
    fragment("ol-close", "</ol>", pf.otherFilesRun, System.currentTimeMillis(), "ol-close",  "constant", null);
    fragment("table-grid-open", "<table class=\"grid\">", pf.otherFilesRun, System.currentTimeMillis(), "table-grid-open",  "constant", null);
    fragment("table-grid-close", "</table>", pf.otherFilesRun, System.currentTimeMillis(), "table-grid-close",  "constant", null);
    fragment("table-list-open", "<table class=\"list\">", pf.otherFilesRun, System.currentTimeMillis(), "table-list-open",  "constant", null);
    fragment("table-list-close", "</table>", pf.otherFilesRun, System.currentTimeMillis(), "table-list-close",  "constant", null);

  }

  /**
   * Ensure a finished package declares the correct target FHIR core dependency (patching R5/R6 packages
   * that FHIR core's {@code packageForVersion} leaves without one - the base package, the {@code .r5}
   * variant, per-language packages - and correcting a wrong-family core in place). Delegates to the
   * testable static {@link PublisherBase#patchMissingCoreDependency(JsonObject, String, java.util.List)},
   * threading {@code pf.errors} so any {@code CORE_DEPENDENCY_FAMILY_CORRECTED} warning reaches the author.
   */
  private void ensureCorePackageDependency(NPMPackageGenerator gen) throws IOException {
    patchMissingCoreDependency(gen.getPackageJ(), gen.filename(), pf.errors);
  }

  /**
   * Signs each package in the output with the key in fhir-settings.json (packageSigningKey), if one
   * is configured, writing {package}.tgz.sigstore.json next to it (see NpmPackageSigner). Done once
   * every package is finished, since a signature is over the package's final bytes. A key that is
   * configured but can't be used stops the build: a pipeline that is meant to sign must not quietly
   * publish unsigned packages. Signatures left in the output by an earlier build are removed first.
   */
  private void signPackages() throws IOException {
    File[] stale = ManagedFileAccess.file(pf.outputDir).listFiles((d, n) -> n.endsWith(".tgz" + NpmPackageSigner.SIGNATURE_SUFFIX));
    if (stale != null) {
      for (File f : stale) {
        f.delete();
      }
    }
    NpmPackageSigner signer = NpmPackageSigner.fromSettings();
    if (signer == null) {
      return;
    }
    File[] packages = ManagedFileAccess.file(pf.outputDir).listFiles((d, n) -> n.endsWith(".tgz"));
    if (packages == null || packages.length == 0) {
      return;
    }
    Arrays.sort(packages);
    String tool = "FHIR IG Publisher " + IGVersionUtil.getVersion();
    for (File f : packages) {
      // the IG's own package is signed as the package.json it was written with; the others in the
      // output (the r4/r4b subsets, the combined package) are read for their name and version
      JsonObject pj = pf.npm != null && new File(pf.npm.filename()).getAbsoluteFile().equals(f.getAbsoluteFile()) ? pf.npm.getPackageJ() : null;
      File sig = pj != null && pj.has("name") && pj.has("version") ? signer.sign(f, pj.asString("name"), pj.asString("version"), tool) : signer.sign(f, tool);
      pf.otherFilesRun.add(sig.getAbsolutePath());
    }
    log("Signed " + packages.length + " " + checkPlural("package", packages.length) + " with key " + signer.getKeyId());
  }

  private void genCombinedPackage() throws IOException {
    log("Generating combined package");
    try {
      PackageReGenerator gen = new PackageReGenerator();
      gen.setIncludeConformsTo(true);
      gen.setExpansionParameters(pf.context.getExpansionParameters());
      gen.setScope(PackageReGenerator.ExpansionPackageGeneratorScope.ALL_IGS);
      gen.setOutputType(PackageReGenerator.ExpansionPackageGeneratorOutputType.TGZ);
      gen.setHierarchical(false);
      gen.setJson(true);
      gen.setContext(pf.context);
      gen.setNpmId(pf.packageId());
      gen.setOutput(Utilities.path(pf.outputDir, "package-combined.tgz"));
      gen.setModes(Set.of("api", "tx", "cnt", "expansions", "pin"));
      gen.setVerbose(false);

      NpmPackage npm;
      try (FileInputStream in = ManagedFileAccess.inStream(Utilities.path(pf.outputDir, "package.tgz"))) {
        npm = NpmPackage.fromPackage(in);
      }
      gen.generateCombinedPackage(npm);
    } catch (Exception e) {
      log("Error generating combined package: "+e.getMessage());
    }
  }

  private byte[] fillLangTemplate(byte[] b, String l) {
    try {
      String s = new String(b, "UTF-8");
      if (s.startsWith("--")) {
        s = s.replace("{{lang}}", l);
        return s.getBytes("UTF-8");
      } else {
        return b;
      }
    } catch (Exception e) {
      return b;
      }
  }

  private void copyData() throws IOException {
    for (String d : pf.dataDirs) {
      File[] fl = ManagedFileAccess.file(d).listFiles();
      if (fl == null) {
        logDebugMessage(LogCategory.PROGRESS, "No files found to copy at "+d);
      } else {
        for (File f : fl) {
          String df = Utilities.path(this.pf.tempDir, "_data", f.getName());
          this.pf.otherFilesRun.add(df);
          FileUtilities.copyFile(f, ManagedFileAccess.file(df));
        }
      }
    }
  }

  private boolean needFile(String s) {
    if (s.endsWith(".css"))
      return true;
    if (s.startsWith("tbl"))
      return true;
    if (s.endsWith(".js"))
      return true;
    if (s.startsWith("icon"))
      return true;
    if (s.startsWith("conf-"))
      return true;
    if (Utilities.existsInList(s, "modifier.png", "alert.jpg", "tree-filter.png", "mustsupport.png", "information.png", "summary.png", "help.png", "new.png", "lock.png", "external.png", "cc0.png", "target.png", "link.svg"))
      return true;

    return false;
  }

  private void regenerate(String uri) throws Exception {
    Resource res ;
    if (uri.contains("/StructureDefinition/")) {
      res = pf.context.fetchResource(StructureDefinition.class, uri);
    } else {
      throw new Exception("Unable to process "+uri);
    }

    if (res == null) {
      throw new Exception("Unable to find regeneration source for "+uri);
    }

    CanonicalResource bc = (CanonicalResource) res;

    FetchedFile f = new FetchedFile(bc.getWebPath());
    FetchedResource r = f.addResource(f.getName()+" (regen)");
    r.setResource(res);
    r.setId(bc.getId());
    r.setTitle(bc.getName());
    r.setValidated(true);
    r.setElement(convertToElement(r, bc));
    this.pf.igpkp.findConfiguration(f, r);
    bc.setUserData(UserDataNames.pub_resource_config, r.getConfig());
    generateNativeOutputs(f, true, null);
    generateHtmlOutputs(f, true, null, null);
  }


  private void generateNativeOutputs(FetchedFile f, boolean regen, DBBuilder db) throws IOException, FHIRException, SQLException {
    NativePlan plan = regen ? NativePlan.NONE : planNativeOutputs(f);
    for (int i = 0; i < f.getResources().size(); i++) {
      FetchedResource r = f.getResources().get(i);
      logDebugMessage(LogCategory.PROGRESS, "Produce resources for "+r.fhirType()+"/"+r.getId());
      var json = plannedNativeResourceOutputs(f, r, i, plan, null);
      if (db != null) {
        db.saveResource(f, r, json);
      }
    }
    finishNativeOutputs(f, plan);
  }

  /** -rapido: what the native outputs step did for each file, for the next build to reuse (null without -rapido) */
  private RapidoNativeOutputs nativeRecords;
  /** -rapido: how many files' native outputs were left as an earlier build wrote them */
  private final AtomicInteger nativeFilesReused = new AtomicInteger();
  /** -rapido: how many times a record couldn't be kept or removed, or its key worked out, and the first of them, for the log */
  private final AtomicInteger nativeRecordProblems = new AtomicInteger();
  private final AtomicReference<String> firstNativeRecordProblem = new AtomicReference<>();

  /** how the native outputs of a file are done: left as an earlier build wrote them (reuse), or written, and if so, recorded or not */
  private static class NativePlan {
    private static final NativePlan NONE = new NativePlan(null, null);
    private final RapidoNativeOutputs.FileRecord reuse;
    private final RapidoNativeOutputs.FileRecord record;

    private NativePlan(RapidoNativeOutputs.FileRecord reuse, RapidoNativeOutputs.FileRecord record) {
      this.reuse = reuse;
      this.record = record;
    }
  }

  /**
   * In a Rapido build, the native outputs of a file are left as an earlier build wrote them when Rapido found that
   * nothing they are made from has changed (the file, what it depends on, what refers to it), they were written from
   * that same state and from the content each resource has now, after loading and narrative generation, and every file
   * written then is still there with the same size and time. What the step adds to the packages, the database and the
   * resource's messages then comes from the record of that build. In any other case the outputs are written, and
   * recorded for the next build if a record can hold what the step does for them.
   */
  private NativePlan planNativeOutputs(FetchedFile f) {
    if (nativeRecords == null || f.getResources().isEmpty()) {
      return NativePlan.NONE;
    }
    List<String> keys = new ArrayList<>();
    try {
      for (FetchedResource r : f.getResources()) {
        keys.add(nativeKey(f, r));
      }
    } catch (RuntimeException e) {
      // whatever is wrong with the resource is for the step itself to report: here, it only means no record
      nativeRecordProblem("work out what the native outputs of " + f.getStatedPath() + " are made from", e);
      keys.add(null);
    }
    if (keys.contains(null)) {
      forgetNativeRecord(f);
      return NativePlan.NONE;
    }
    if (pf.rapido.isRenderClean(f)) {
      RapidoNativeOutputs.FileRecord old = nativeRecords.read(f);
      if (old != null && sameNativeKeys(old, keys) && nativeRecords.filesUnchanged(old)) {
        return new NativePlan(old, null);
      }
    }
    forgetNativeRecord(f);
    RapidoNativeOutputs.FileRecord record = new RapidoNativeOutputs.FileRecord();
    for (String key : keys) {
      record.add(key);
    }
    return new NativePlan(null, record);
  }

  /**
   * Before a file's outputs are written again. If the record can't be removed the build goes on: the files written
   * now won't have the times it holds, so it won't be used.
   */
  private void forgetNativeRecord(FetchedFile f) {
    try {
      nativeRecords.forget(f);
    } catch (IOException | RuntimeException e) {
      nativeRecordProblem("remove the record of the native outputs of " + f.getStatedPath(), e);
    }
  }

  /**
   * The records only save time: a problem with one is no reason to stop a build whose outputs are written. It is
   * counted, and logged once the step is done (this can be on one of the step's threads).
   */
  private void nativeRecordProblem(String doing, Exception e) {
    nativeRecordProblems.incrementAndGet();
    String problem = "unable to " + doing + ": " + e;
    if (e instanceof RuntimeException && e.getStackTrace().length > 0) {
      problem += " at " + e.getStackTrace()[0];
    }
    firstNativeRecordProblem.compareAndSet(null, problem);
  }

  private boolean sameNativeKeys(RapidoNativeOutputs.FileRecord old, List<String> keys) {
    if (old.resources.size() != keys.size()) {
      return false;
    }
    for (int i = 0; i < keys.size(); i++) {
      RapidoNativeOutputs.ResourceRecord r = old.resources.get(i);
      if (!keys.get(i).equals(r.key)) {
        return false;
      }
      for (RapidoNativeOutputs.Entry e : r.entries) {
        if (e.lang != null && !pf.lnpms.containsKey(e.lang)) {
          return false;
        }
      }
    }
    return true;
  }

  /**
   * What the native outputs of the resource are made from: Rapido's hash of the file, what it depends on and what
   * refers to it (the definitions the content is written by are in there), the settings here, and the resource's
   * content as it is now. Null if that isn't known or is more than that: a resource with no content, the IG itself
   * (its packaged form is built from the dependencies), a custom resource, or packages for other versions (they are
   * converted from the resource object, not from this content).
   */
  private String nativeKey(FetchedFile f, FetchedResource r) {
    Element e = r.getElement();
    if (e == null || r.isCustomResource() || !pf.generateVersions.isEmpty() || (r.getResource() != null && r.getResource() == pf.publishedIg)) {
      return null;
    }
    String renderHash = pf.rapido.renderHash(f);
    if (renderHash == null) {
      return null;
    }
    RapidoDependencyAnalyser.Hasher h = new RapidoDependencyAnalyser.Hasher();
    h.add(renderHash).add(r.fhirType()).add(r.getId()).add(pf.igpkp.getCanonical()).add(pf.version);
    h.add(isExample(f, r)+" "+includedInVersion(r, pf.version)+" "+suppressId(f, r)+" "+wantGen(r, "xml")+" "+wantGen(r, "json")+" "+wantGen(r, "ttl")
        +" "+forHL7orFHIR()+" "+pf.module.isNoNarrative()+" "+settings.isNewMultiLangTemplateFormat());
    h.add(String.join(",", allLangs())).add(pf.defaultTranslationLang);
    RapidoNativeOutputs.contentKey(h, e);
    return h.finish();
  }

  /** what saveNativeResourceOutputs did for the resource in the build that wrote its outputs, apart from writing them */
  private byte[] reuseNativeResourceOutputs(FetchedResource r, RapidoNativeOutputs.ResourceRecord rec, List<PackageStep> later) throws IOException {
    r.getErrors().addAll(rec.messages);
    for (RapidoNativeOutputs.Entry e : rec.entries) {
      NPMPackageGenerator npm = e.lang == null ? pf.npm : pf.lnpms.get(e.lang);
      packageStep(later, () -> npm.addFile(e.category, e.name, e.content));
    }
    return rec.json;
  }

  /** the step for the file's resource at index i, as the plan has it: from the record of the build that wrote them, or written */
  private byte[] plannedNativeResourceOutputs(FetchedFile f, FetchedResource r, int i, NativePlan plan, List<PackageStep> later) throws FHIRException, IOException {
    if (plan.reuse != null) {
      return reuseNativeResourceOutputs(r, plan.reuse.resources.get(i), later);
    }
    RapidoNativeOutputs.ResourceRecord rec = plan.record == null ? null : plan.record.resources.get(i);
    return saveNativeResourceOutputs(f, r, later, rec);
  }

  /** once the step is done for all the file's resources */
  private void finishNativeOutputs(FetchedFile f, NativePlan plan) {
    if (plan.reuse != null) {
      for (String name : plan.reuse.outputNames) {
        f.getOutputNames().add(nativeRecords.absolute(name));
      }
      nativeFilesReused.incrementAndGet();
    } else if (plan.record != null) {
      try {
        nativeRecords.save(f, plan.record);
      } catch (IOException | RuntimeException e) {
        nativeRecordProblem("keep a record of the native outputs of " + f.getStatedPath(), e);
      }
    }
  }

  /** the native outputs step, with the -rapido records set up, and how many files were left as they were logged */
  void generateNativeOutputs(DBBuilder db) throws Exception {
    nativeRecords = pf.rapido == null ? null : new RapidoNativeOutputs(pf.tempDir);
    nativeFilesReused.set(0);
    nativeRecordProblems.set(0);
    firstNativeRecordProblem.set(null);
    try {
      generateAllNativeOutputs(db);
    } finally {
      if (nativeRecordProblems.get() > 0) {
        logMessage("Rapido Mode: " + nativeRecordProblems.get() + " problems with the records of the native outputs (the outputs are written as usual). The first: " + firstNativeRecordProblem.get());
      }
    }
    if (pf.rapido != null && !pf.rapido.isCompleteBuild()) {
      logMessage("Rapido Mode: the native outputs of " + nativeFilesReused.get() + " of " + pf.changeList.size() + " files are reused");
    }
  }

  /**
   * The native outputs of every file in the change list. With -threads, the files are done on the extra threads:
   * each worker writes its file's outputs into temp (or, with -rapido, finds them as they were written), and keeps
   * the steps that add to shared state (the packages, the cross-version notes, the log) for this thread, which runs
   * them in change list order. The database rows come last, in the same order, once no worker is left: saving a row
   * marks the resource (and, for a custom resource, its structure definition) with its key, which the workers read.
   * Until then, the rows hold the resources' json.
   * <p>
   * If a file fails, the files after it may already have written their outputs into temp; the build stops anyway.
   */
  private void generateAllNativeOutputs(DBBuilder db) throws Exception {
    int threads = settings.getThreads();
    if (threads == 0 || pf.changeList.size() < 2 || nativeOutputNamesClash(pf.changeList)) {
      for (FetchedFile f : pf.changeList) {
        f.start("generate1");
        try {
          generateNativeOutputs(f, false, db);
        } finally {
          f.finish("generate1");
        }
      }
      return;
    }
    List<Runnable> rows = new ArrayList<>();
    try {
      OrderedWorkers.run("ig-native", threads, 8 * threads, pf.changeList, this::prepareNativeOutputs, (f, outputs) -> {
        for (NativeOutputs o : outputs.resources) {
          logDebugMessage(LogCategory.PROGRESS, "Produce resources for "+o.resource.fhirType()+"/"+o.resource.getId());
          for (PackageStep step : o.steps) {
            step.run();
          }
          if (db != null && o.json != null) {
            rows.add(() -> db.saveResource(f, o.resource, o.json));
          }
        }
        if (outputs.failure instanceof Error) {
          throw (Error) outputs.failure;
        } else if (outputs.failure != null) {
          throw (Exception) outputs.failure;
        }
      });
    } catch (Exception | Error e) {
      // as without threads, the rows of the resources before a failure are saved. They come before it, so if one
      // fails, that is what the loop without threads would have thrown
      try {
        rows.forEach(Runnable::run);
      } catch (RuntimeException | Error rowFailure) {
        rowFailure.addSuppressed(e);
        throw rowFailure;
      }
      throw e;
    }
    rows.forEach(Runnable::run);
  }

  /** a step of saveNativeResourceOutputs that changes state shared by all the files */
  private interface PackageStep {
    void run() throws IOException;
  }

  /** runs step now, or, if steps isn't null, keeps it for later */
  private static void packageStep(List<PackageStep> steps, PackageStep step) throws IOException {
    if (steps == null) {
      step.run();
    } else {
      steps.add(step);
    }
  }

  /** a step that a record of the native outputs (see RapidoNativeOutputs) can't hold: then there is no record */
  private static void packageStep(List<PackageStep> steps, RapidoNativeOutputs.ResourceRecord rec, PackageStep step) throws IOException {
    if (rec != null) {
      rec.file().unsupported();
    }
    packageStep(steps, step);
  }

  /** the step that adds a file to the main package (lang is null) or a language's package */
  private void packageEntryStep(List<PackageStep> steps, RapidoNativeOutputs.ResourceRecord rec, String lang, NPMPackageGenerator.Category cat, String name, byte[] content) throws IOException {
    if (rec != null) {
      rec.entries.add(new RapidoNativeOutputs.Entry(lang, cat, name, content));
    }
    NPMPackageGenerator npm = lang == null ? pf.npm : pf.lnpms.get(lang);
    packageStep(steps, () -> npm.addFile(cat, name, content));
  }

  /** one resource's native outputs: written, but with its package steps still to run */
  private static class NativeOutputs {
    private final FetchedResource resource;
    private final List<PackageStep> steps;
    /** null if the resource failed (after the steps it got to) */
    private byte[] json;

    private NativeOutputs(FetchedResource resource) {
      this.resource = resource;
      this.steps = new ArrayList<>();
    }
  }

  /** the resources of one file done on a worker, up to and including the first one that failed, if one did */
  private static class FileNativeOutputs {
    private final List<NativeOutputs> resources = new ArrayList<>();
    private Throwable failure;
  }

  /** on a worker: writes the native outputs of f's resources, and keeps the steps that have to run in order */
  private FileNativeOutputs prepareNativeOutputs(FetchedFile f) {
    FileNativeOutputs result = new FileNativeOutputs();
    f.start("generate1");
    try {
      NativePlan plan = planNativeOutputs(f);
      for (int i = 0; i < f.getResources().size(); i++) {
        FetchedResource r = f.getResources().get(i);
        NativeOutputs o = new NativeOutputs(r);
        result.resources.add(o);
        o.json = plannedNativeResourceOutputs(f, r, i, plan, o.steps);
      }
      finishNativeOutputs(f, plan);
    } catch (Exception | Error e) {
      // the package steps before the failure still run, as in the loop without threads
      result.failure = e;
    } finally {
      f.finish("generate1");
    }
    return result;
  }

  /**
   * On a file system that ignores case, two resources whose type and id differ only in case write the same files.
   * Without threads, the last one wins; with them, either could, so then the files are done without threads.
   */
  static boolean nativeOutputNamesClash(List<FetchedFile> files) {
    Set<String> names = new HashSet<>();
    for (FetchedFile f : files) {
      for (FetchedResource r : f.getResources()) {
        if (!names.add((r.fhirType()+"-"+r.getId()).toLowerCase(Locale.ROOT))) {
          return true;
        }
      }
    }
    return false;
  }

  void generateHtmlOutputs(FetchedFile f, boolean regen, DBBuilder db, String lang) throws Exception {
    if (this.settings.isGenerationOff()) {
      return;
    }
    if (f.getProcessMode() == FetchedFile.PROCESS_NONE || f.getProcessMode() == FetchedFile.PROCESS_XSLT) {
      // the file is copied to the temp directory as it is (or transformed by an xslt). Usually there's exactly one
      // output, but a file that is in a folder that is both a template pre-process folder and a path-pages folder
      // has one output under _includes and one in the root - see PublisherIGLoader.loadPage()
      for (FetchedFile.Output o : f.getOutputs()) {
        generateFileOutput(f, o, db, lang);
      }
    } else {
      if (isNewML()) {
        generateHtmlOutputsInner(f, regen, db, null, this.pf.rc);
        for (String l : allLangs()) {
          generateHtmlOutputsInner(f, regen, db, l, this.pf.rcLangs.get(l));
        }
      } else {
        generateHtmlOutputsInner(f, regen, db, null, this.pf.rc);
      }
    }
  }

  private void generateFileOutput(FetchedFile f, FetchedFile.Output o, DBBuilder db, String lang) throws Exception {
    if (o.getProcessMode() == FetchedFile.PROCESS_NONE) {
      String dst = Utilities.path(this.pf.tempDir, o.getRelativePath());
      try {
        if (f.isFolder()) {
          f.getOutputNames().add(dst);
          FileUtilities.createDirectory(dst);
        } else {
          if (writesLangOutputs(f)) {
            for (String l : allLangs()) {
              dst = langOutputPath(o, l);
              byte[] src = loadTranslationSource(f, l);
              if (f.getPath().endsWith(".md")) {
                checkMakeFile(processCustomLiquid(db, seatMarkdownPage(f, o, stripFrontMatter(src)), f, lang), dst, f.getOutputNames());
              } else {
                checkMakeFile(processCustomLiquid(db, src, f, lang), dst, f.getOutputNames());
              }
            }
            dst = Utilities.path(this.pf.tempDir, o.getRelativePath());
            if (f.getPath().endsWith(".md")) {
              checkMakeFile(processCustomLiquid(db, seatMarkdownPage(f, o, stripFrontMatter(f.getSource())), f, lang), dst, f.getOutputNames());
            } else {
              checkMakeFile(processCustomLiquid(db, f.getSource(), f, lang), dst, f.getOutputNames());
            }
          } else {
            if (f.getPath().endsWith(".md")) {
              checkMakeFile(processCustomLiquid(db, seatMarkdownPage(f, o, stripFrontMatter(f.getSource())), f, lang), dst, f.getOutputNames());
            } else {
              checkMakeFile(processCustomLiquid(db, f.getSource(), f, lang), dst, f.getOutputNames());
            }
          }
        }
      } catch (IOException e) {
        log("Exception generating page "+dst+" for "+o.getRelativePath()+" in "+ this.pf.tempDir +": "+e.getMessage());
        if (regeneratingPages) {
          // a page rebuild can't leave the page as it was: it falls back to a build
          // (in another language, dst is where its translation goes: that may be what couldn't be read)
          throw new IOException("The page " + f.getPath() + " could not be made into " + dst + ": " + e.getMessage(), e);
        }
      }
    } else if (o.getProcessMode() == FetchedFile.PROCESS_XSLT) {
      String dst = Utilities.path(this.pf.tempDir, o.getRelativePath());
      try {
        if (f.isFolder()) {
          f.getOutputNames().add(dst);
          FileUtilities.createDirectory(dst);
        } else {
          if (writesLangOutputs(f)) {
            for (String l : allLangs()) {
              dst = langOutputPath(o, l);
              byte[] src = loadTranslationSource(f, l);
              checkMakeFile(processCustomLiquid(db, new XSLTransformer(this.settings.isDebug()).transform(src, o.getXslt()), f, lang), dst, f.getOutputNames());
            }
          } else {
            checkMakeFile(processCustomLiquid(db, new XSLTransformer(this.settings.isDebug()).transform(f.getSource(), o.getXslt()), f, lang), dst, f.getOutputNames());
          }
        }
      } catch (Exception e) {
        log("Exception generating xslt page "+dst+" for "+o.getRelativePath()+" in "+ this.pf.tempDir +": "+e.getMessage());
        if (regeneratingPages) {
          throw new IOException("The page " + f.getPath() + " could not be made into " + dst + ": " + e.getMessage(), e);
        }
      }
    }
  }

  private void generateHtmlOutputsInner(FetchedFile f, boolean regen, DBBuilder db, String lang, RenderingContext lrc)
          throws IOException, FileNotFoundException, Exception, Error {
    lrc = lrc.copy(true); // whatever happens in here shouldn't alter the settings on the base RenderingContext
    saveFileOutputs(f, lang);
    for (FetchedResource r : f.getResources()) {

      logDebugMessage(LogCategory.PROGRESS, "Produce outputs for "+r.fhirType()+"/"+r.getId());
      Map<String, String> vars = makeVars(r);
      makeTemplates(f, r, vars, lang, lrc);
      saveDirectResourceOutputs(f, r, r.getResource(), vars,lang, lrc);
///*        if (r.getResEntry() != null && r.getResEntry().hasExtension("http://hl7.org/fhir/tools/StructureDefinition/implementationguide-resource-fragment")) {
//          generateResourceFragments(f, r, System.currentTimeMillis());
//        }*/
      List<StringPair> clist = new ArrayList<>();
      if (r.getResource() == null && !r.isCustomResource()) {
        try {
          Resource container = convertFromElement(r.getElement());
          r.setResource(container);
        } catch (Exception e) {
          if (Utilities.existsInList(r.fhirType(), "CodeSystem", "ValueSet", "ConceptMap", "List", "CapabilityStatement", "StructureDefinition", "OperationDefinition", "StructureMap", "Questionnaire", "Library")) {
            logMessage("Unable to convert resource " + r.getTitle() + " for rendering: " + e.getMessage());
            logMessage("This resource should already have been converted, so it is likely invalid. It won't be rendered correctly, and Jekyll is quite likely to fail (depends on the template)");
          } else if (Utilities.existsInList(r.fhirType(), new ContextUtilities(this.pf.context, this.pf.suppressedMappings).getCanonicalResourceNames())) {
            logMessage("Unable to convert resource " + r.getTitle() + " for rendering: " + e.getMessage());
            logMessage("This resource is a canonical resource and might not be rendered correctly, and Jekyll may fail (depends on the template)");
          } else if (r.getElement().hasChildren("contained")) {
            logMessage("Unable to convert resource " + r.getTitle() + " for rendering: " + e.getMessage());
            logMessage("This resource contains other resources that won't be rendered correctly, and Jekyll may fail");
          } else {
            // we don't care
          }
        }

      }
      if (r.getResource() != null) {
        generateResourceHtml(f, regen, r, r.getResource(), vars, "", db, lang, lrc);
        if (r.getResource() instanceof DomainResource) {
          DomainResource container = (DomainResource) r.getResource();
          List<org.hl7.fhir.services.elementmodel.Element> containedElements = r.getElement().getChildren("contained");
          List<Resource> containedResources = container.getContained();
          if (containedResources.size() > containedElements.size()) {
            throw new Error("Error: containedResources.size ("+containedResources.size()+") > containedElements.size ("+containedElements.size()+")");
          }
          // we have a list of the elements, and of the resources.
          // The resources might not be the same as the elements - they've been converted to R5. We'll use the resources
          // if that's ok, else we'll use the element (resources render better)
          for (int i = 0; i < containedResources.size(); i++ ) {
            Element containedElement = containedElements.get(i);
            Resource containedResource = containedResources.get(i);
            if (pf.rendererFactory.hasSpecificRenderer(containedElement.fhirType())) {
              if (containedElement.fhirType().equals(containedResource.fhirType())) {
                String prefixForContained = r.getResource().getId()+"_";
                makeTemplatesContained(f, r, containedResource, vars, prefixForContained, lang);
                String fn = saveDirectResourceOutputsContained(f, r, containedResource, vars, prefixForContained, lang);
                if (containedResource instanceof CanonicalResource) {
                  CanonicalResource cr = ((CanonicalResource) containedResource).copy(Base.COPY_DATA);
                  cr.copyUserData(container);
                  if (!(container instanceof CanonicalResource)) {
                    if (!cr.hasUrl() || !cr.hasVersion()) {
                      //                    throw new FHIRException("Unable to publish: contained canonical resource in a non-canonical resource does not have url+version");
                    }
                  } else {
                    cr.copyUserData(container);
                    if (!cr.hasUrl()) {
                      cr.setUrl(((CanonicalResource) container).getUrl()+"#"+containedResource.getId());
                    }
                    if (!cr.hasVersion()) {
                      cr.setVersion(((CanonicalResource) container).getVersion());
                    }
                  }
                  generateResourceHtml(f, regen, r, cr, vars, prefixForContained, db, lang, lrc);
                  clist.add(new StringPair(cr.present(), fn));
                } else {
                  generateResourceHtml(f, regen, r, containedResource, vars, prefixForContained, db, lang, lrc);
                  clist.add(new StringPair(containedResource.fhirType()+"/"+containedResource.getId(), fn));
                }
              }
            }
          }
        }
      } else {
        // element contained
        // TODO: figure this out
        //          for (Element c : r.getElement().getChildren("contained")) {
        //            if (hasSpecificRenderer(c.fhirType())) {
        //              String t = c.getChildValue("title");
        //              if (Utilities.noString(t)) {
        //                t = c.getChildValue("name");
        //              }
        //              String d = c.getChildValue("description");
        //              if (Utilities.noString(d)) {
        //                d = c.getChildValue("definition");
        //              }
        //              CanonicalResource canonical = null;
        //              if (Utilities.existsInList(c.fhirType(), VersionUtilities.getCanonicalResourceNames(context.getVersion()))) {
        //                try {
        //                  canonical = (CanonicalResource)convertFromElement(c);
        //                } catch (Exception ex) {
        //                  System.out.println("Error converting contained resource " + t + " - " + ex.getMessage());
        //                }
        //              }
        //              list.add(new ContainedResourceDetails(c.fhirType(), c.getIdBase(), t, d, canonical));
        //            }
        //          }
        if ("QuestionnaireResponse".equals(r.fhirType())) {
          String prefixForContained = "";
          generateOutputsQuestionnaireResponse(f, r, vars, prefixForContained, lang);
        }
      }
      if (wantGen(r, "contained-index")) {
        long start = System.currentTimeMillis();
        fragment(r.fhirType()+"-"+r.getId()+"-contained-index", genContainedIndex(r, clist, null), f.getOutputNames(), start, "contained-index", "Resource", lang);
      }
    }
  }

  /** shared by the profile workbooks of one Spreadsheets phase */
  private ColumnWidthCache columnWidths;
  /** builds the per-profile workbooks of the Spreadsheets phase ahead, on other threads */
  private ProfileSpreadsheetPrefetcher<FetchedResource> spreadsheetPrefetcher;

  private ColumnWidthCache columnWidths() {
    if (columnWidths == null) {
      columnWidths = new ColumnWidthCache();
    }
    return columnWidths;
  }

  /**
   * The per-profile xlsx workbooks that the Spreadsheets loop below will build, in its order, are handed to a
   * {@link ProfileSpreadsheetPrefetcher}. Each job renders a deep copy of the profile, taken here on this thread,
   * with the displays that need the worker context rendered here too, by a generator that then lets go of the
   * context. This only happens when the user has asked for extra threads (-threads). The loop still does
   * everything else in the same order as before (csv, all-profiles, schematron), and builds a workbook itself
   * whenever the prefetcher has no result for it.
   */
  private ProfileSpreadsheetPrefetcher<FetchedResource> startSpreadsheetPrefetcher(Set<FetchedFile> replayed) {
    int threads = this.settings.getThreads();
    if (threads == 0 || this.settings.isGenerationOff()) {
      return null;
    }
    List<FetchedResource> candidates = new ArrayList<>();
    for (FetchedFile f : pf.changeList) {
      if (f.getProcessMode() != FetchedFile.PROCESS_NONE && f.getProcessMode() != FetchedFile.PROCESS_XSLT && !replayed.contains(f)) {
        for (FetchedResource r : f.getResources()) {
          // wantGen(r, "xlsx") without the template check, which is always true for xlsx but counts the calls;
          // the loop still asks wantGen itself
          if (r.getResource() instanceof StructureDefinition && ((StructureDefinition) r.getResource()).hasSnapshot()
              && !Boolean.FALSE.equals(pf.wantGenParams.get("xlsx")) && pf.igpkp.wantGen(r, "xlsx")) {
            candidates.add(r);
          }
        }
      }
    }
    if (candidates.isEmpty()) {
      return null;
    }
    return new ProfileSpreadsheetPrefetcher<>(candidates, threads, r -> {
      StructureDefinition sd = (StructureDefinition) r.getResource();
      ProfileSpreadsheetGenerator sdg = new ProfileSpreadsheetGenerator(this.pf.context, true, anyMustSupport(sd), pf.rendererFactory, columnWidths());
      StructureDefinition copy = sd.copy(Base.COPY_ALL);
      // the job runs on a worker thread, so it must not see the context: detach the generator from it here
      sdg.detachFromContext(copy);
      return ProfileSpreadsheetPrefetcher.job(sdg, copy);
    });
  }

  private void generateSpreadsheets(FetchedFile f, boolean regen, DBBuilder db) throws Exception {
    if (this.settings.isGenerationOff()) {
      return;
    }
    //    System.out.println("gen2: "+f.getName());
    if (f.getProcessMode() == FetchedFile.PROCESS_NONE) {
      // nothing
    } else if (f.getProcessMode() == FetchedFile.PROCESS_XSLT) {
      // nothing
    } else {
      for (FetchedResource r : f.getResources()) {
        Map<String, String> vars = makeVars(r);
        if (r.getResource() != null) {
          generateResourceSpreadsheets(f, regen, r, r.getResource(), vars, "", db);
        }
      }
    }
  }
  /**
   * An instance of a logical model, loaded as a Binary (see PublisherIGLoader.loadAsElementModel):
   * the FetchedResource is a Binary, but its element is the logical model's type.
   */
  static boolean isLogicalAsBinary(FetchedResource r, Element element) {
    return "Binary".equals(r.fhirType()) && element != null && !"Binary".equals(element.fhirType());
  }

  /** The content of a logical model instance (JSON), as a Binary resource (JSON). */
  private byte[] wrapAsBinary(String id, byte[] content) throws IOException {
    Binary bin = new Binary(pf.context.getModelContext(), "application/json");
    bin.setId(id);
    bin.setContent(content);
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    new JsonParser(pf.context.getModelContext()).setOutputStyle(OutputStyle.NORMAL).compose(b, bin);
    return b.toByteArray();
  }

  private void saveNativeResourceOutputFormats(FetchedFile f, FetchedResource r, Element element, String lang, RapidoNativeOutputs.ResourceRecord rec) throws IOException, FileNotFoundException {
    String path;
    if (wantGen(r, "xml") || forHL7orFHIR()) {
      if (this.settings.isNewMultiLangTemplateFormat() && lang != null) {
        path = Utilities.path(this.pf.tempDir, lang, r.fhirType()+"-"+r.getId()+".xml");
      } else {
        path = Utilities.path(this.pf.tempDir, r.fhirType()+"-"+r.getId()+".xml");
      }
      f.getOutputNames().add(path);
      if (rec != null) {
        nativeRecords.wrote(rec.file(), path, true);
      }
      try (FileOutputStream stream = ManagedFileAccess.outStream(path)) {
        org.hl7.fhir.services.elementmodel.XmlParser xp = new org.hl7.fhir.services.elementmodel.XmlParser(this.pf.context);
        if (suppressId(f, r)) {
          xp.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
        }
        xp.compose(element, stream, OutputStyle.PRETTY, this.pf.igpkp.getCanonical());
      }
    }
    if (wantGen(r, "json") || forHL7orFHIR()) {
      if (this.settings.isNewMultiLangTemplateFormat() && lang != null) {
        path = Utilities.path(this.pf.tempDir, lang, r.fhirType()+"-"+r.getId()+".json");
      } else {
        path = Utilities.path(this.pf.tempDir, r.fhirType()+"-"+r.getId()+".json");
      }
      f.getOutputNames().add(path);
      if (rec != null) {
        nativeRecords.wrote(rec.file(), path, true);
      }
      try (FileOutputStream stream = ManagedFileAccess.outStream(path)) {
        org.hl7.fhir.services.elementmodel.JsonParser jp = new org.hl7.fhir.services.elementmodel.JsonParser(this.pf.context);
        if (suppressId(f, r)) {
          jp.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
        }
        jp.compose(element, stream, OutputStyle.PRETTY, this.pf.igpkp.getCanonical());
      }
    }
    if (wantGen(r, "ttl")) {
      if (this.settings.isNewMultiLangTemplateFormat() && lang != null) {
        path = Utilities.path(this.pf.tempDir, lang, r.fhirType()+"-"+r.getId()+".ttl");
      } else {
        path = Utilities.path(this.pf.tempDir, r.fhirType()+"-"+r.getId()+".ttl");
      }
      f.getOutputNames().add(path);
      if (rec != null) {
        nativeRecords.wrote(rec.file(), path, true);
      }
      try (FileOutputStream stream = ManagedFileAccess.outStream(path)) {
        org.hl7.fhir.services.elementmodel.TurtleParser tp = new org.hl7.fhir.services.elementmodel.TurtleParser(this.pf.context);
        if (suppressId(f, r)) {
          tp.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
        }
        tp.compose(element, stream, OutputStyle.PRETTY, this.pf.igpkp.getCanonical());
      }
    }
  }

  private boolean isExample(FetchedFile f, FetchedResource r) {
    ImplementationGuide.ImplementationGuideDefinitionResourceComponent igr = findIGReference(r.fhirType(), r.getId());
    if (igr == null)
      return false;
    else
      return igr.getIsExample();
  }


  private void saveFileOutputs(FetchedFile f, String lang) throws IOException, FHIRException {
    long start = System.currentTimeMillis();
    if (f.getResources().size() == 1) {
      Map<String, String> vars = new HashMap<>();
      FetchedResource r = f.getResources().get(0);
      StringBuilder b = new StringBuilder();
      b.append("<table class=\"grid\" data-fhir=\"generated-heirarchy\">\r\n");
      b.append("<tr><td><b>Level</b></td><td><b>Type</b></td><td><b>Location</b></td><td><b>Message</b></td></tr>\r\n");
      genVMessage(b, f.getErrors(), ValidationMessage.IssueSeverity.FATAL);
      genVMessage(b, f.getErrors(), ValidationMessage.IssueSeverity.ERROR);
      genVMessage(b, f.getErrors(), ValidationMessage.IssueSeverity.WARNING);
      genVMessage(b, f.getErrors(), ValidationMessage.IssueSeverity.INFORMATION);
      b.append("</table>\r\n");
      fragment(r.fhirType()+"-"+r.getId()+"-validation", b.toString(), f.getOutputNames(), r, vars, null, start, "file", "File", lang);
    }
  }

  public void genVMessage(StringBuilder b, List<ValidationMessage> vms, ValidationMessage.IssueSeverity lvl) {
    for (ValidationMessage vm : vms) {
      if (vm.getLevel() == lvl) {
        b.append("<tr><td>");
        b.append(vm.getLevel().toCode());
        b.append("</td><td>");
        b.append(vm.getType().toCode());
        b.append("</td><td>");
        b.append(vm.getLocation());
        b.append("</td><td>");
        b.append(vm.getHtml());
        b.append("</td><td>");
        b.append("</td></tr>\r\n");
      }
    }
  }

  private void makeTemplatesContained(FetchedFile f, FetchedResource r, Resource res, Map<String, String> vars, String prefixForContained, String lang) throws FileNotFoundException, Exception {
    String baseName = this.pf.igpkp.getPropertyContained(r, "base", res);
    if (res != null && res instanceof StructureDefinition) {
      if (this.pf.igpkp.hasProperty(r, "template-base-"+((StructureDefinition) res).getKind().toCode().toLowerCase(), res))
        genWrapperContained(f, r, res, this.pf.igpkp.getPropertyContained(r, "template-base-"+((StructureDefinition) res).getKind().toCode().toLowerCase(), res), baseName, f.getOutputNames(), vars, null, "", prefixForContained, lang);
      else
        genWrapperContained(f, r, res, this.pf.igpkp.getPropertyContained(r, "template-base", res), baseName, f.getOutputNames(), vars, null, "", prefixForContained, lang);
    } else
      genWrapperContained(f, r, res, this.pf.igpkp.getPropertyContained(r, "template-base", res), baseName, f.getOutputNames(), vars, null, "", prefixForContained, lang);
    genWrapperContained(null, r, res, this.pf.igpkp.getPropertyContained(r, "template-defns", res), this.pf.igpkp.getPropertyContained(r, "defns", res), f.getOutputNames(), vars, null, "definitions", prefixForContained, lang);
    for (String templateName : this.pf.extraTemplates.keySet()) {
      if (!templateName.equals("format") && !templateName.equals("defns") && !templateName.equals("change-history")) {
        String output = this.pf.igpkp.getProperty(r, templateName);
        if (output == null)
          output = r.fhirType()+"-"+r.getId()+"_"+res.getId()+"-"+templateName+".html";
        genWrapperContained(null, r, res, this.pf.igpkp.getPropertyContained(r, "template-"+templateName, res), output, f.getOutputNames(), vars, null, templateName, prefixForContained, lang);
      }
    }
  }

  private void makeTemplates(FetchedFile f, FetchedResource r, Map<String, String> vars, String lang, RenderingContext lrc) throws FileNotFoundException, Exception {
    String baseName = this.pf.igpkp.getProperty(r, "base");
    if (r.getResource() != null && r.getResource() instanceof StructureDefinition) {
      if (this.pf.igpkp.hasProperty(r, "template-base-"+((StructureDefinition) r.getResource()).getKind().toCode().toLowerCase(), null))
        genWrapper(f, r, this.pf.igpkp.getProperty(r, "template-base-"+((StructureDefinition) r.getResource()).getKind().toCode().toLowerCase()), baseName, f.getOutputNames(), vars, null, "", true, lang, lrc);
      else
        genWrapper(f, r, this.pf.igpkp.getProperty(r, "template-base"), baseName, f.getOutputNames(), vars, null, "", true, lang, lrc);
    } else
      genWrapper(f, r, this.pf.igpkp.getProperty(r, "template-base"), baseName, f.getOutputNames(), vars, null, "", true, lang, lrc);
    genWrapper(null, r, this.pf.igpkp.getProperty(r, "template-defns"), this.pf.igpkp.getProperty(r, "defns"), f.getOutputNames(), vars, null, "definitions", false, lang, lrc);
    for (String templateName : this.pf.extraTemplates.keySet()) {
      if (!templateName.equals("format") && !templateName.equals("defns")) {
        String output = this.pf.igpkp.getProperty(r, templateName);
        if (output == null)
          output = r.fhirType()+"-"+r.getId()+"-"+templateName+".html";
        genWrapper(null, r, this.pf.igpkp.getProperty(r, "template-"+templateName), output, f.getOutputNames(), vars, null, templateName, false, lang, lrc);
      }
    }
  }

  private void saveDirectResourceOutputs(FetchedFile f, FetchedResource r, Resource res, Map<String, String> vars, String lang, RenderingContext lrc) throws FileNotFoundException, Exception {
// Lloyd debug: res!=null && res.getId().equals("SdcQuestionLibrary")
    Element langElement = r.getElement();
    if (lang != null) {
      langElement = this.pf.langUtils.copyToLanguage(langElement, lang, true, r.getElement().getChildValue("language"), pf.defaultTranslationLang, r.getErrors());
      res = this.pf.langUtils.copyToLanguage(res, lang, true, pf.defaultTranslationLang, r.getErrors());
    }
    boolean example = r.isExample();
    if (wantGen(r, "maturity") && res != null) {
      long start = System.currentTimeMillis();
      fragment(res.fhirType()+"-"+r.getId()+"-maturity",  genFmmBanner(r, null), f.getOutputNames(), start, "maturity", "Resource", lang);
    }
    if (wantGen(r, "ip-statements") && res != null) {
      long start = System.currentTimeMillis();
      fragment(res.fhirType()+"-"+r.getId()+"-ip-statements", new IPStatementsRenderer(this.pf.context, this.pf.markdownEngine, this.pf.packageId(), lrc).genIpStatements(r, example, lang), f.getOutputNames(), start, "ip-statements", "Resource", lang);
    }
    if (wantGen(r, "validate")) {
      long start = System.currentTimeMillis();
      fragment(r.fhirType()+"-"+r.getId()+"-validate",  genValidation(f, r), f.getOutputNames(), start, "validate", "Resource", lang);
    }

    if (wantGen(r, "status") && res instanceof DomainResource) {
      long start = System.currentTimeMillis();
      fragment(r.fhirType()+"-"+r.getId()+"-status",  genStatus(f, r, res, null), f.getOutputNames(), start, "status", "Resource", lang);
    }

    String template = this.pf.igpkp.getProperty(r, "template-format");
    if (wantGen(r, "xml")) {
      genWrapper(null, r, template, this.pf.igpkp.getProperty(r, "format"), f.getOutputNames(), vars, "xml", "", false, lang, lrc);
    }
    if (wantGen(r, "json")) {
      genWrapper(null, r, template, this.pf.igpkp.getProperty(r, "format"), f.getOutputNames(), vars, "json", "", false, lang, lrc);
    }
    if (wantGen(r, "jekyll-data") && this.pf.produceJekyllData) {
      org.hl7.fhir.services.elementmodel.JsonParser jp = new org.hl7.fhir.services.elementmodel.JsonParser(this.pf.context);
      try (FileOutputStream bs = ManagedFileAccess.outStream(Utilities.path(this.pf.tempDir, "_data", r.fhirType()+"-"+r.getId()+".json"))) {
        jp.compose(langElement, bs, OutputStyle.NORMAL, null);
      }
    }
    if (wantGen(r, "ttl")) {
      genWrapper(null, r, template, this.pf.igpkp.getProperty(r, "format"), f.getOutputNames(), vars, "ttl", "", false, lang, lrc);
    }
    org.hl7.fhir.services.elementmodel.XmlParser xp = new org.hl7.fhir.services.elementmodel.XmlParser(this.pf.context);
    // the xml, json and ttl views only use Prism for small resources; finding that out doesn't need the whole xml
    Element sizeElement = langElement;
    boolean prism = OutputSizeCheck.isSmallerThan(stream -> xp.compose(sizeElement, stream, OutputStyle.NORMAL, null), PRISM_SIZE_LIMIT);

    Element e = langElement;
    if (SpecialTypeHandler.handlesType(r.fhirType(), this.pf.context.getFHIRVersion()) && !pf.customResourceNames.contains(r.fhirType())) {
      e = new ObjectConverter(this.pf.context).convert(r.getResource());
    } else if (this.pf.module.isNoNarrative() && e.hasChild("text")) {
      e = (Element) e.copy(Base.COPY_DATA);
      e.removeChild("text");
    }

    if (wantGen(r, "xml-html")) {
      long start = System.currentTimeMillis();
      XmlXHtmlRenderer x = new XmlXHtmlRenderer();
      x.setPrism(prism);
      xp.setLinkResolver(instanceLinkResolver(r));
      xp.setShowDecorations(false);
      if (suppressId(f, r)) {
        xp.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
      }
      xp.compose(e, x);
      fragment(r.fhirType()+"-"+r.getId()+"-xml-html", x.toString(), f.getOutputNames(), r, vars, "xml", start, "xml-html", "Resource", lang);
    }
    if (wantGen(r, "json-html")) {
      long start = System.currentTimeMillis();
      JsonXhtmlRenderer j = new JsonXhtmlRenderer();
      j.setPrism(prism);
      org.hl7.fhir.services.elementmodel.JsonParser jp = new org.hl7.fhir.services.elementmodel.JsonParser(this.pf.context);
      jp.setLinkResolver(instanceLinkResolver(r));
      jp.setAllowComments(true);
      if (suppressId(f, r)) {
        jp.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
      }
      jp.compose(e, j);
      fragment(r.fhirType()+"-"+r.getId()+"-json-html", j.toString(), f.getOutputNames(), r, vars, "json", start, "json-html", "Resource", lang);
    }

    if (wantGen(r, "ttl-html")) {
      long start = System.currentTimeMillis();
      org.hl7.fhir.services.elementmodel.TurtleParser ttl = new org.hl7.fhir.services.elementmodel.TurtleParser(this.pf.context);
      ttl.setLinkResolver(instanceLinkResolver(r));
      Turtle rdf = new Turtle();
      if (suppressId(f, r)) {
        ttl.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
      }
      ttl.setStyle(OutputStyle.PRETTY);
      ttl.compose(e, rdf, "");
      fragment(r.fhirType()+"-"+r.getId()+"-ttl-html", rdf.asHtml(prism), f.getOutputNames(), r, vars, "ttl", start, "ttl-html", "Resource", lang);
    }

    generateHtml(f, r, res, langElement, vars, lrc, lang);
    
    if (wantGen(r, "history")) {
      long start = System.currentTimeMillis();
      XhtmlComposer xc = new XhtmlComposer(XhtmlComposer.XML, this.pf.module.isNoNarrative());
      XhtmlNode xhtml = new HistoryGenerator(lrc).generate(r);
      String html = xhtml == null ? "" : xc.compose(xhtml);
      fragment(r.fhirType()+"-"+r.getId()+"-history", html, f.getOutputNames(), r, vars, null, start, "history", "Resource", lang);
    }

    //  NarrativeGenerator gen = new NarrativeGenerator(null, null, context);
    //  gen.generate(f.getElement(), false);
    //  xhtml = getXhtml(f);
    //  html = xhtml == null ? "" : new XhtmlComposer().compose(xhtml);
    //  fragment(f.getId()+"-gen-html", html);
  }

  private void generateHtml(FetchedFile f, FetchedResource rX, Resource lr, Element le, Map<String, String> vars, RenderingContext lrc,  String lang)
          throws Exception, UnsupportedEncodingException, IOException, EOperationOutcome {
    XhtmlComposer xc = new XhtmlComposer(XhtmlComposer.XML, this.pf.module.isNoNarrative());
    if (wantGen(rX, "html")) {
      long start = System.currentTimeMillis();
      // Lloyd debug: rX.getId().equals("SdcQuestionLibrary")
      XhtmlNode xhtml = (lang == null || lang.equals(le.getNamedChildValueSingle("language"))) ? getXhtml(f, rX, lr,le) : null;
      if (xhtml == null && HistoryGenerator.allEntriesAreHistoryProvenance(le)) {
        RenderingContext ctxt = lrc.copy(false).setParser(getTypeLoader(f, rX));
        List<ProvenanceDetails> entries = loadProvenanceForBundle(this.pf.igpkp.getLinkFor(rX, true), le, f);
        xhtml = new HistoryGenerator(ctxt).generateForBundle(entries);
        fragment(rX.fhirType()+"-"+rX.getId()+"-html", xc.compose(seatNarrative(xhtml, rX)), f.getOutputNames(), rX, vars, null, start, "html", "Resource", lang);
      } else if (rX.fhirType().equals("Binary")) {
        String pfx = "";
        if (rX.getExampleUri() != null) {
          StructureDefinition sd = this.pf.context.fetchResource(StructureDefinition.class, rX.getExampleUri());
          if (sd != null && sd.getKind() == StructureDefinition.StructureDefinitionKind.LOGICAL) {
            pfx = "<p>This content is an example of the <a href=\""+Utilities.escapeXml(sd.getWebPath())+"\">"+Utilities.escapeXml(sd.present())+"</a> Logical Model and is not a FHIR Resource</p>\r\n";
          }
        }
        String html = null;
        if (rX.getLogicalElement() != null || (rX.getElement() != null && !rX.getElement().fhirType().equals("Binary"))) {
          // Try to use a specialised renderer for this logical model.
          String logicalType = rX.getLogicalElement() != null ? rX.getLogicalElement().fhirTypeRoot() : rX.getElement().fhirType();
          RenderingContext xlrc = lrc.copy(false);
          xlrc.setRules(RenderingContext.GenerationRules.IG_PUBLISHER);
          ResourceRenderer rr = pf.rendererFactory.factory(logicalType, xlrc);

          if (!(rr instanceof ProfileDrivenRenderer)) {
            // Has specialised renderer - try to use it.
            try {
              ResourceWrapper rw = ResourceWrapper.forResource(xlrc.getContextUtilities(), rX.getLogicalElement() != null ? rX.getLogicalElement() : rX.getElement());
              XhtmlNode renderedXhtml = rr.buildNarrative(rw);
              if (renderedXhtml != null) {
                html = pfx + new XhtmlComposer(XhtmlComposer.HTML).compose(renderedXhtml);
              }
            } catch (Exception ex) {
              // Specialised renderer failed - fall through to JSON/XML rendering.
            }
          }

          if (html == null && rX.getLogicalElement() != null) {
            // No specialised renderer or it failed - fall back to JSON/XML rendering of the logical content. The
            // content type is the Binary's, or else the file's; with neither, the BinaryRenderer below shows it
            String rXContentType = rX.getElement() != null && rX.getElement().fhirType().equals("Binary") ? rX.getElement().getNamedChildValueSingle("contentType") : rX.getContentType();
            if (rXContentType == null) {
              // left to the BinaryRenderer
            } else if (rXContentType.contains("xml")) {
              org.hl7.fhir.services.elementmodel.XmlParser xmlParser = new org.hl7.fhir.services.elementmodel.XmlParser(this.pf.context);
              XmlXHtmlRenderer xmlXHtmlRenderer = new XmlXHtmlRenderer();
              xmlXHtmlRenderer.setPrism(true);
              xmlParser.setElideElements(true);
              xmlXHtmlRenderer.setAutoNamespaces(true);
              xmlParser.setLinkResolver(instanceLinkResolver(rX));
              xmlParser.setShowDecorations(false);
              if (suppressId(f, rX)) {
                xmlParser.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
              }
              xmlParser.compose(rX.getLogicalElement(), xmlXHtmlRenderer);
              html = xmlXHtmlRenderer.toString();
            } else if (rXContentType.contains("json")) {
              JsonXhtmlRenderer jsonXhtmlRenderer = new JsonXhtmlRenderer();
              jsonXhtmlRenderer.setPrism(true);
              org.hl7.fhir.services.elementmodel.JsonParser jsonParser = new org.hl7.fhir.services.elementmodel.JsonParser(this.pf.context);
              jsonParser.setLinkResolver(instanceLinkResolver(rX));
              jsonParser.setAllowComments(true);
              jsonParser.setElideElements(true);
              if (suppressId(f, rX)) {
                jsonParser.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
              }
              jsonParser.compose(rX.getLogicalElement(), jsonXhtmlRenderer);
              html = jsonXhtmlRenderer.toString();
            }
          }
        }
        if (html == null) {
          String tpath = lang == null ? this.pf.tempDir : Utilities.path(this.pf.tempDir, lang);
          BinaryRenderer br = new BinaryRenderer(tpath, this.pf.template.getScriptMappings());
          if (lr instanceof Binary) {
            html = pfx + br.display((Binary) lr);
          } else if (le.fhirType().equals("Binary")) {
            html = pfx + br.display(le);
          } else if (f.getResources().size() == 1 && f.getSource() != null) {
            html = pfx + br.display(rX.getId(), rX.getContentType(), f.getSource());
          } else {
            html = pfx + br.display(le);
          }
          for (String fn : br.getFilenames()) {
            this.pf.otherFilesRun.add(Utilities.path(this.pf.tempDir, fn));
            f.getOutputNames().add(Utilities.path(this.pf.tempDir, fn)); // for -rapido (see RapidoOutputs)
          }
        }
        fragment(rX.fhirType()+"-"+rX.getId()+"-html", html, f.getOutputNames(), rX, vars, null, start, "html", "Resource", lang);
      } else {
        if (xhtml == null || rX.isGeneratedNarrative()) {
          RenderingContext xlrc = lrc.copy(false);
          xlrc.setRules(RenderingContext.GenerationRules.IG_PUBLISHER);
          ResourceRenderer rr = pf.rendererFactory.factory(rX.fhirType(), xlrc);
          if (lr != null && lr instanceof DomainResource) {
// Lloyd debug - getting here and dying
            xhtml = rr.buildNarrative(ResourceWrapper.forResource(xlrc, lr));
          } else {
            ResourceWrapper rw = ResourceWrapper.forResource(xlrc, le);
            try {
              xhtml = rr.buildNarrative(rw);
            } catch (Exception ex) {
              xhtml = new XhtmlNode(NodeType.Element, "div");
              xhtml.para("Error rendering resource: "+ex.getMessage());
            }
          }
        }
        String html = xhtml == null ? "" : xc.compose(seatNarrative(xhtml, rX));
        fragment(rX.fhirType()+"-"+rX.getId()+"-html", html, f.getOutputNames(), rX, vars, null, start, "html", "Resource", lang);
      }
    }
  }

  /**
   * Sit a narrative fragment at the depth the page will include it at.
   *
   * <p>Narrative arrives with whatever heading levels its author or its renderer chose, and neither
   * knows where on the page it lands - an example's narrative commonly opens with an h1, and the
   * generated renderers emit h2. Either way it competes with the page's own h2 title, which is a
   * WCAG heading structure failure and is reported as one by {@link HTMLInspector}.
   *
   * <p>The depth comes from {@code pf.narrativeHeadingLevel}: h3 by default, because the stock
   * templates title a page with an h2. A template that titles its pages at some other level sets
   * the IG parameter 'narrative-heading-level' to match.
   *
   * <p>Works on a copy: narrative read off a resource shares its nodes with the resource, so
   * shifting in place would change the narrative published in the .json and .xml as well.
   *
   * <p>Narrative too deeply nested to shift is left exactly as it is rather than failing the build
   * over it - the inspector will report the page, which is the right outcome for content nobody can
   * mechanically fix.
   */
  private XhtmlNode seatNarrative(XhtmlNode xhtml, FetchedResource r) {
    XhtmlNode res = xhtml.copy();
    try {
      res.ensureTopHeadingIs(pf.narrativeHeadingLevel);
      return res;
    } catch (FHIRException e) {
      log("Note: the narrative for "+r.fhirType()+"/"+r.getId()+" could not be fitted under the page heading: "+e.getMessage());
      return xhtml;
    }
  }

  /**
   * Sit the markdown of a template-wrapped page under the page title the template gives it.
   *
   * <p>A page with generation=markdown is rendered by the template's md page layout, which emits the
   * page title as an h2 and then includes the markdown from {@code _includes/<page>.md}. Authors
   * write that markdown as if it were the whole document (a Keep a Changelog file opens with
   * '# Changelog' and has a '## [version]' per release), so its headings compete with the title, the
   * page fails the heading structure checks, and 'page-heading-level' never touches it because it
   * has more than one root. This is the markdown counterpart of {@link #seatNarrative}, and uses the
   * same level ({@code pf.narrativeHeadingLevel}) for the same reason.
   *
   * <p>Only the {@code _includes} copy of an actual markdown page is seated - other markdown in
   * {@code _includes} is included at places nobody can know from here. Markdown too deeply nested to
   * shift is left as it is, and the inspector reports the page.
   */
  private byte[] seatMarkdownPage(FetchedFile f, FetchedFile.Output o, byte[] src) throws IOException {
    if (pf.mdTemplate == null || pf.publishedIg == null || !isTemplatedMarkdownPage(o.getRelativePath(), pf.publishedIg.getDefinition().getPage())) {
      return src;
    }
    String md = new String(src, StandardCharsets.UTF_8);
    try {
      String seated = MarkdownHeadingSeater.seat(md, pf.narrativeHeadingLevel);
      return seated == md ? src : seated.getBytes(StandardCharsets.UTF_8);
    } catch (FHIRException e) {
      log("Note: the headings in "+f.getPath()+" could not be fitted under the page heading: "+e.getMessage());
      return src;
    }
  }

  /**
   * True if relativePath is the {@code _includes} source of a page that {@link #applyPageTemplate}
   * wraps in the md page template - same tests as there.
   */
  private boolean isTemplatedMarkdownPage(String relativePath, ImplementationGuide.ImplementationGuideDefinitionPageComponent page) throws IOException {
    String p = page.getName();
    if (p != null && p.endsWith(".html") && page.getGeneration() == ImplementationGuide.GuidePageGeneration.MARKDOWN && !pf.relativeNames.containsKey(p)
        && relativePath.equals(Utilities.path("_includes", p.substring(0, p.indexOf(".html")) + ".md"))) {
      return true;
    }
    for (ImplementationGuide.ImplementationGuideDefinitionPageComponent childPage : page.getPageList()) {
      if (isTemplatedMarkdownPage(relativePath, childPage)) {
        return true;
      }
    }
    return false;
  }

  private List<ProvenanceDetails> loadProvenanceForBundle(String path, Element bnd, FetchedFile f) throws Exception {
    List<ProvenanceDetails> ret = new ArrayList<>();
    List<Element> entries = bnd.getChildrenByName("entry");
    for (int i = 0; i < entries.size(); i++) {
      Element entry = entries.get(i);
      Element res = entry.getNamedChild("resource");
      if (res != null && "Provenance".equals(res.fhirType())) {
        ret.add(processProvenanceForBundle(f, path, res));
      }
    }
    return ret;
  }

  private String saveDirectResourceOutputsContained(FetchedFile f, FetchedResource r, Resource res, Map<String, String> vars, String prefixForContained, String lang) throws FileNotFoundException, Exception {
    if (wantGen(r, "history")) {
      String html = "";
      long start = System.currentTimeMillis();
      fragment(res.fhirType()+"-"+prefixForContained+res.getId()+"-history", html, f.getOutputNames(), r, vars, null, start, "history", "Resource", lang);
    }
    if (wantGen(r, "html")) {
      long start = System.currentTimeMillis();
      XhtmlNode xhtml = getXhtml(f, r, res);
      if (xhtml == null && HistoryGenerator.allEntriesAreHistoryProvenance(r.getElement())) {
        RenderingContext ctxt = this.pf.rc.copy(false).setParser(getTypeLoader(f, r));
        List<ProvenanceDetails> entries = loadProvenanceForBundle(this.pf.igpkp.getLinkFor(r, true), r.getElement(), f);
        xhtml = new HistoryGenerator(ctxt).generateForBundle(entries);
        fragment(res.fhirType()+"-"+prefixForContained+res.getId()+"-html", new XhtmlComposer(XhtmlComposer.XML).compose(xhtml), f.getOutputNames(), r, vars, prefixForContained, start, "html", "Resource", lang);
      } else {
        String html = xhtml == null ? "" : new XhtmlComposer(XhtmlComposer.XML).compose(xhtml);
        fragment(res.fhirType()+"-"+prefixForContained+res.getId()+"-html", html, f.getOutputNames(), r, vars, prefixForContained, start, "html", "Resource", lang);
      }
    }
    return res.fhirType()+"-"+prefixForContained+res.getId()+".html"; // will be a broken link if wantGen(html) == false
  }

  private String genFmmBanner(FetchedResource r, String lang) throws FHIRException {
    String fmm = null;
    StandardsStatus ss = null;
    if (r.getResource() instanceof DomainResource) {
      fmm = ExtensionUtilities.readStringExtension((DomainResource) r.getResource(), ExtensionDefinitions.EXT_FMM_LEVEL);
      ss = ExtensionUtilities.getStandardsStatus((DomainResource) r.getResource());
    }
    if (ss == null)
      ss = StandardsStatus.TRIAL_USE;
    if (fmm != null) {
      return pf.rcLangs.get(lang).formatPhrase(RenderingI18nContext.FMM_TABLE, fmm, checkAppendSlash(pf.specPath), ss.toDisplay());
    } else {
      return "";
    }
  }

  private String genStatus(FetchedFile f, FetchedResource r, Resource resource, String lang) throws FHIRException {
    org.hl7.fhir.igtools.renderers.StatusRenderer.ResourceStatusInformation info = StatusRenderer.analyse((DomainResource) resource);
    return StatusRenderer.render(this.pf.igpkp.specPath(), info, this.pf.rcLangs.get(lang));
  }

  private String genValidation(FetchedFile f, FetchedResource r) throws FHIRException {
    StringBuilder b = new StringBuilder();
    String version = this.settings.getMode() == PublisherUtils.IGBuildMode.AUTOBUILD ? "current" : this.settings.getMode() == PublisherUtils.IGBuildMode.PUBLICATION ? this.pf.publishedIg.getVersion() : "dev";
    if (isExample(f, r)) {
      // we're going to use javascript to determine the relative path of this for the user.
      b.append("<p data-fhir=\"generated\"><b>Validation Links:</b></p><ul><li><a href=\"https://confluence.hl7.org/display/FHIR/Using+the+FHIR+Validator\">Validate using FHIR Validator</a> (Java): <code id=\"vl-"+r.fhirType()+"-"+r.getId()+"\">$cmd$</code></li></ul>\r\n");
      b.append("<script type=\"text/javascript\">\r\n");
      b.append("  var x = window.location.href;\r\n");
      b.append("  document.getElementById(\"vl-"+r.fhirType()+"-"+r.getId()+"\").innerHTML = \"java -jar [path]/org.hl7.fhir.validator.jar -ig "+ this.pf.packageId()+"#"+version+" \"+x.substr(0, x.lastIndexOf(\".\")).replace(\"file:///\", \"\") + \".json\";\r\n");
      b.append("</script>\r\n");
    } else if (r.getResource() instanceof StructureDefinition) {
      b.append("<p data-fhir=\"generated\">Validate this resource:</b></p><ul><li><a href=\"https://confluence.hl7.org/display/FHIR/Using+the+FHIR+Validator\">Validate using FHIR Validator</a> (Java): <code>"+
              "java -jar [path]/org.hl7.fhir.validator.jar -ig "+ this.pf.packageId()+"#"+version+" -profile "+((StructureDefinition) r.getResource()).getUrl()+" [resource-to-validate]"+
              "</code></li></ul>\r\n");
    } else {
    }
    return b.toString();
  }

  private void genWrapper(FetchedFile ff, FetchedResource r, String template, String outputName, Set<String> outputTracker, Map<String, String> vars, String format, String extension, boolean recordPath, String lang, RenderingContext lrc) throws FileNotFoundException, IOException, FHIRException {
    if (template != null && !template.isEmpty()) {
      boolean existsAsPage = false;
      if (ff != null) {
        String fn = pf.igpkp.getLinkFor(r, true);
        for (String pagesDir: pf.pagesDirs) {
          if (pf.altMap.containsKey("page/"+Utilities.path(pagesDir, fn))) {
            existsAsPage = true;
            break;
          }
        }
        if (!existsAsPage && !pf.prePagesDirs.isEmpty()) {
          for (String prePagesDir : pf.prePagesDirs) {
            if (pf.altMap.containsKey("page/"+Utilities.path(prePagesDir, fn))) {
              existsAsPage = true;
              break;
            }
          }
        }
      }
      if (!existsAsPage) {
        if (isNewML() && lang == null) {
          genWrapperRedirect(ff, r, outputName, outputTracker, vars, format, extension, recordPath);
        } else {
          genWrapperInner(ff, r, template, outputName, outputTracker, vars, format, extension, recordPath, lang);
        }
      }
    }
  }

  private void genWrapperRedirect(FetchedFile ff, FetchedResource r, String outputName, Set<String> outputTracker, Map<String, String> vars, String format, String extension, boolean recordPath) throws FileNotFoundException, IOException, FHIRException {
    outputName = determineOutputName(outputName, r, vars, format, extension);
    if (!outputName.contains("#")) {
      String path = Utilities.path(pf.tempDir, outputName);
      if (recordPath)
        r.setPath(outputName);
      checkMakeFile(makeLangRedirect(outputName), path, outputTracker);
    }
  }

  private void genWrapperInner(FetchedFile ff, FetchedResource r, String template, String outputName, Set<String> outputTracker, Map<String, String> vars, String format, String extension, boolean recordPath, String lang) throws FileNotFoundException, IOException, FHIRException {

    template = pf.fetcher.openAsString(Utilities.path(pf.fetcher.pathForFile(settings.getConfigFile()), template));
    if (vars == null) {
      vars = new HashMap<String, String>();
    }
    if (lang != null) {
      vars.put("lang", lang);
    }
    vars.put("langsuffix", lang==null? "" : ("-" + lang));

    template = pf.igpkp.doReplacements(template, r, vars, format);

    outputName = determineOutputName(outputName, r, vars, format, extension);
    if (!outputName.contains("#")) {
      String path = lang == null ? Utilities.path(pf.tempDir, outputName) : Utilities.path(pf.tempDir, lang, outputName);
      if (recordPath)
        r.setPath(outputName);
      checkMakeFile(FileUtilities.stringToBytes(template), path, outputTracker);
    }
  }

  private void genWrapperContained(FetchedFile ff, FetchedResource r, Resource res, String template, String outputName, Set<String> outputTracker, Map<String, String> vars, String format, String extension, String prefixForContained, String lang) throws FileNotFoundException, IOException, FHIRException {
    if (template != null && !template.isEmpty()) {
      if (vars == null) {
        vars = new HashMap<String, String>();
      }
      if (lang != null) {
        vars.put("lang", lang);
      }
      vars.put("langsuffix", lang==null? "" : ("-" + lang));
      boolean existsAsPage = false;
      if (ff != null) {
        String fn = pf.igpkp.getLinkFor(r, true, res);
        for (String pagesDir: pf.pagesDirs) {
          if (pf.altMap.containsKey("page/"+Utilities.path(pagesDir, fn))) {
            existsAsPage = true;
            break;
          }
        }
        if (!existsAsPage && !pf.prePagesDirs.isEmpty()) {
          for (String prePagesDir : pf.prePagesDirs) {
            if (pf.altMap.containsKey("page/"+Utilities.path(prePagesDir, fn))) {
              existsAsPage = true;
              break;
            }
          }
        }
      }
      if (!existsAsPage) {
        outputName = determineOutputName(outputName, r, res, vars, format, extension, prefixForContained);
        if (isNewML() && lang == null) {
          genWrapperRedirect(ff, r, outputName, outputTracker, vars, format, extension, true);
        } else {
          template = pf.fetcher.openAsString(Utilities.path(pf.fetcher.pathForFile(settings.getConfigFile()), template));
          template = pf.igpkp.doReplacements(template, r, res, vars, format, prefixForContained);

          if (!outputName.contains("#")) {
            String path = lang == null ? Utilities.path(pf.tempDir, outputName) : Utilities.path(pf.tempDir, lang, outputName);
            checkMakeFile(FileUtilities.stringToBytes(template), path, outputTracker);
          }
        }
      }
    }
  }

  private String determineOutputName(String outputName, FetchedResource r, Map<String, String> vars, String format, String extension) throws FHIRException {
    if (outputName == null)
      outputName = "{{[type]}}-{{[id]}}"+(extension.equals("")? "":"-"+extension)+(format==null? "": ".{{[fmt]}}")+".html";
    if (outputName.contains("{{["))
      outputName = pf.igpkp.doReplacements(outputName, r, vars, format);
    return outputName;
  }

  private String determineOutputName(String outputName, FetchedResource r, Resource res, Map<String, String> vars, String format, String extension, String prefixForContained) throws FHIRException {
    if (outputName == null)
      outputName = "{{[type]}}-{{[id]}}"+(extension.equals("")? "":"-"+extension)+(format==null? "": ".{{[fmt]}}")+".html";
    if (outputName.contains("{{["))
      outputName = pf.igpkp.doReplacements(outputName, r, res, vars, format, prefixForContained);
    return outputName;
  }

  /**
   * Generate:
   *   summary
   *   content as html
   *   xref
   * @throws org.hl7.fhir.exceptions.FHIRException
   * @throws Exception
   */
  private void generateOutputsCodeSystem(FetchedFile f, FetchedResource fr, CodeSystem cs, Map<String, String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    CodeSystemRenderer csr = new CodeSystemRenderer(this.pf.context, this.pf.specPath, cs, this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc, this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    csr.setFileList(this.pf.fileList);
    if (wantGen(fr, "summary")) {
      long start = System.currentTimeMillis();
      fragment("CodeSystem-"+prefixForContainer+cs.getId()+"-summary", csr.summaryTable(fr, wantGen(fr, "xml"), wantGen(fr, "json"), wantGen(fr, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), fr, vars, null, start, "summary", "CodeSystem", lang);
    }
    if (wantGen(fr, "summary-table")) {
      long start = System.currentTimeMillis();
      fragment("CodeSystem-"+prefixForContainer+cs.getId()+"-summary-table", csr.summaryTable(fr, wantGen(fr, "xml"), wantGen(fr, "json"), wantGen(fr, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), fr, vars, null, start, "summary-table", "CodeSystem", lang);
    }
    if (wantGen(fr, "content")) {
      long start = System.currentTimeMillis();
      fragment("CodeSystem-"+prefixForContainer+cs.getId()+"-content", csr.content(this.pf.otherFilesRun, true), f.getOutputNames(), fr, vars, null, start, "content", "CodeSystem", lang);
    }
    if (wantGen(fr, "content-noprop")) {
      long start = System.currentTimeMillis();
      fragment("CodeSystem-"+prefixForContainer+cs.getId()+"-content-noprop", csr.content(this.pf.otherFilesRun, false), f.getOutputNames(), fr, vars, null, start, "content", "CodeSystem", lang);
    }
    if (wantGen(fr, "xref")) {
      long start = System.currentTimeMillis();
      fragment("CodeSystem-"+prefixForContainer+cs.getId()+"-xref", csr.xref(), f.getOutputNames(), fr, vars, null, start, "xref", "CodeSystem", lang);
    }
    if (wantGen(fr, "nsinfo")) {
      long start = System.currentTimeMillis();
      fragment("CodeSystem-"+prefixForContainer+cs.getId()+"-nsinfo", csr.nsInfo(), f.getOutputNames(), fr, vars, null, start, "nsinfo", "CodeSystem", lang);
    }
    if (wantGen(fr, "changes")) {
      long start = System.currentTimeMillis();
      fragment("CodeSystem-"+prefixForContainer+cs.getId()+"-changes", csr.changeSummary(), f.getOutputNames(), fr, vars, null, start, "changes", "CodeSystem", lang);
    }

    if (wantGen(fr, "xlsx")) {
      CodeSystemSpreadsheetGenerator vsg = new CodeSystemSpreadsheetGenerator(this.pf.context, pf.rendererFactory);
      if (vsg.canGenerate(cs)) {
        String path = Utilities.path(this.pf.tempDir, "CodeSystem-"+prefixForContainer + cs.getId()+".xlsx");
        f.getOutputNames().add(path);
        vsg.renderCodeSystem(cs);
        try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
          vsg.finish(out);
        }
      }
    }
  }

  /**
   * Genrate:
   *   summary
   *   Content logical definition
   *   cross-reference
   *
   * and save the expansion as html. todo: should we save it as a resource too? at this time, no: it's not safe to do that; encourages abuse
   * @param vs
   * @throws org.hl7.fhir.exceptions.FHIRException
   * @throws Exception
   */
  private void generateOutputsValueSet(FetchedFile f, FetchedResource r, ValueSet vs, Map<String, String> vars, String prefixForContainer, DBBuilder db, RenderingContext lrc, String lang) throws Exception {
    ValueSetRenderer vsr = new ValueSetRenderer(this.pf.context, this.pf.specPath, vs, this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc, this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    vsr.setFileList(this.pf.fileList);
    if (wantGen(r, "summary")) {
      long start = System.currentTimeMillis();
      fragment("ValueSet-"+prefixForContainer+vs.getId()+"-summary", vsr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary", "ValueSet", lang);
    }
    if (wantGen(r, "summary-table")) {
      long start = System.currentTimeMillis();
      fragment("ValueSet-"+prefixForContainer+vs.getId()+"-summary-table", vsr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary-table", "ValueSet", lang);
    }
    if (wantGen(r, "cld")) {
      long start = System.currentTimeMillis();
      try {
        fragment("ValueSet-"+prefixForContainer+vs.getId()+"-cld", vsr.cld(this.pf.otherFilesRun), f.getOutputNames(), r, vars, null, start, "cld", "ValueSet", lang);
      } catch (Exception e) {
        fragmentError(vs.getId()+"-cld", e.getMessage(), null, f.getOutputNames(), start, "cld", "ValueSet", lang);
      }
    }
    if (wantGen(r, "xref")) {
      long start = System.currentTimeMillis();
      fragment("ValueSet-"+prefixForContainer+vs.getId()+"-xref", vsr.xref(), f.getOutputNames(), r, vars, null, start, "xref", "ValueSet", lang);
    }
    if (wantGen(r, "changes")) {
      long start = System.currentTimeMillis();
      fragment("ValueSet-"+prefixForContainer+vs.getId()+"-changes", vsr.changeSummary(), f.getOutputNames(), r, vars, null, start, "changes", "ValueSet", lang);
    }
    if (wantGen(r, "expansion")) {
      long start = System.currentTimeMillis();
      if (vs.getStatus() == Enumerations.PublicationStatus.RETIRED) {
        String html = "<p style=\"color: maroon\">Expansions are not generated for retired value sets</p>";

        fragment("ValueSet-"+prefixForContainer+vs.getId()+"-expansion", html, f.getOutputNames(), r, vars, null, start, "expansion", "ValueSet", lang);
      } else {
        ValueSetExpansionOutcome exp = this.pf.context.expandVS(new ExpansionOptions().withCacheOk(true).withHierarchical(true).withLanguage(lrc.getLocale().getLanguage()).withIncompleteOk(true), vs);

        if (db != null) {
          db.recordExpansion(vs, exp);
        }
        if (exp.getValueset() != null) {
          // the tx cache holds on to this expansion, so it's rendered from a copy
          ValueSet expansion = exp.getValueset().copy(Base.COPY_ALL);
          if (pf.savingExpansions) {
            this.pf.expansions.add(expansion);
          }
          RenderingContext elrc = lrc.withUniqueLocalPrefix("x").withMode(RenderingContext.ResourceRendererMode.END_USER);
          expansion.setCompose(null);
          expansion.setText(null);
          pf.rendererFactory.factory(expansion, elrc).renderResource(ResourceWrapper.forResource(elrc, expansion));
          String html = new XhtmlComposer(XhtmlComposer.XML).compose(expansion.getText().getDiv());
          fragment("ValueSet-"+prefixForContainer+vs.getId()+"-expansion", html, f.getOutputNames(), r, vars, null, start, "expansion", "ValueSet", lang);
          elrc = elrc.withOids(true);
          XhtmlNode node = pf.rendererFactory.factory(expansion, elrc).buildNarrative(ResourceWrapper.forResource(elrc, expansion));
          html = new XhtmlComposer(XhtmlComposer.XML).compose(node);
          fragment("ValueSet-"+prefixForContainer+vs.getId()+"-expansion-oids", html, f.getOutputNames(), r, vars, null, start, "expansion", "ValueSet", lang);
          if (ValueSetUtilities.isIncompleteExpansion(exp.getValueset())) {
            f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.INFORMATIONAL, "ValueSet.where(id = '"+vs.getId()+"')", "The value set expansion is too large, and only a subset has been displayed", ValidationMessage.IssueSeverity.INFORMATION).setTxLink(exp.getTxLink()));
          }
        } else {
          if (exp.getError() != null) {
            if (exp.getErrorClass() == TerminologyServiceErrorClass.UNKNOWN) {
              if (exp.getError().contains("version")) {
                fragmentErrorHtml("ValueSet-"+prefixForContainer+vs.getId()+"-expansion", "No Expansion for this valueset (Unsupported Code System Version<!-- "+Utilities.escapeXml(exp.getAllErrors().toString())+" -->)", "Publication Tooling Error: "+Utilities.escapeXml(exp.getAllErrors().toString()), f.getOutputNames(), start, "expansion", "ValueSet", lang);
              } else {
                fragmentErrorHtml("ValueSet-"+prefixForContainer+vs.getId()+"-expansion", "No Expansion for this valueset (Unknown Code System<!-- "+Utilities.escapeXml(exp.getAllErrors().toString())+" -->)", "Publication Tooling Error: "+Utilities.escapeXml(exp.getAllErrors().toString()), f.getOutputNames(), start, "expansion", "ValueSet", lang);
              }
              f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '"+vs.getId()+"')", exp.getError(), ValidationMessage.IssueSeverity.WARNING).setTxLink(exp.getTxLink()));
              r.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '"+vs.getId()+"')", exp.getError(), ValidationMessage.IssueSeverity.WARNING).setTxLink(exp.getTxLink()));
            } else if ( exp.getError().contains("grammar") || exp.getError().contains("enumerated") ) {
              fragmentErrorHtml("ValueSet-"+prefixForContainer+vs.getId()+"-expansion", "This value set cannot be expanded because of the way it is defined - it has an infinite number of members<!-- "+Utilities.escapeXml(exp.getAllErrors().toString())+" -->", "Publication Tooling Error: "+Utilities.escapeXml(exp.getAllErrors().toString()), f.getOutputNames(), start, "expansion", "ValueSet", lang);
              f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '"+vs.getId()+"')", exp.getError(), ValidationMessage.IssueSeverity.WARNING).setTxLink(exp.getTxLink()));
            } else if (exp.getError().contains("too many") ) {
              fragmentErrorHtml("ValueSet-" + prefixForContainer + vs.getId() + "-expansion", "This value set cannot be expanded because the terminology server(s) deemed it too costly to do so<!-- " + Utilities.escapeXml(exp.getAllErrors().toString()) + " -->", "Publication Tooling Error: " + Utilities.escapeXml(exp.getAllErrors().toString()), f.getOutputNames(), start, "expansion", "ValueSet", lang);
              f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '" + vs.getId() + "')", exp.getError(), ValidationMessage.IssueSeverity.WARNING).setTxLink(exp.getTxLink()));
            } else if (exp.getErrorClass() == TerminologyServiceErrorClass.TOO_COSTLY) {
              fragmentErrorHtml("ValueSet-" + prefixForContainer + vs.getId() + "-expansion", "This value set cannot be expanded because the terminology server(s) deemed it too costly to do so<!-- " + Utilities.escapeXml(exp.getAllErrors().toString()) + " -->", "Publication Tooling Error: " + Utilities.escapeXml(exp.getAllErrors().toString()), f.getOutputNames(), start, "expansion", "ValueSet", lang);
              f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '" + vs.getId() + "')", exp.getError(), ValidationMessage.IssueSeverity.WARNING).setTxLink(exp.getTxLink()));
            } else {
              fragmentErrorHtml("ValueSet-"+prefixForContainer+vs.getId()+"-expansion", "No Expansion for this valueset (not supported by Publication Tooling<!-- "+Utilities.escapeXml(exp.getAllErrors().toString())+" -->)", "Publication Tooling Error: "+Utilities.escapeXml(exp.getAllErrors().toString()), f.getOutputNames(), start, "expansion", "ValueSet", lang);
              f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '"+vs.getId()+"')", exp.getError(), ValidationMessage.IssueSeverity.ERROR).setTxLink(exp.getTxLink()));
              r.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '"+vs.getId()+"')", exp.getError(), ValidationMessage.IssueSeverity.ERROR).setTxLink(exp.getTxLink()));
            }
          } else {
            fragmentError("ValueSet-"+prefixForContainer+vs.getId()+"-expansion", "No Expansion for this valueset (not supported by Publication Tooling)", "Unknown Error", f.getOutputNames(), start, "expansion", "ValueSet", lang);
            f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '"+vs.getId()+"')", "Unknown Error expanding ValueSet", ValidationMessage.IssueSeverity.ERROR).setTxLink(exp.getTxLink()));
            r.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.EXCEPTION, "ValueSet.where(id = '"+vs.getId()+"')", "Unknown Error expanding ValueSet", ValidationMessage.IssueSeverity.ERROR).setTxLink(exp.getTxLink()));
          }
        }
      }
    }
    if (wantGen(r, "xlsx")) {
      ValueSetSpreadsheetGenerator vsg = new ValueSetSpreadsheetGenerator(this.pf.context, pf.rendererFactory);
      if (vsg.canGenerate(vs)) {
        String path = Utilities.path(this.pf.tempDir, "ValueSet-"+prefixForContainer + r.getId()+".xlsx");
        f.getOutputNames().add(path);
        vsg.renderValueSet(vs);
        try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
          vsg.finish(out);
        }
      }
    }

  }

  private void fragmentError(String name, String error, String overlay, Set<String> outputTracker, long start, String code, String context, String lang) throws IOException, FHIRException {
    if (Utilities.noString(overlay)) {
      fragment(name, "<p><span style=\"color: maroon; font-weight: bold\">"+Utilities.escapeXml(error)+"</span></p>\r\n", outputTracker, start, code, context, lang);
    } else {
      fragment(name, "<p><span style=\"color: maroon; font-weight: bold\" title=\""+Utilities.escapeXml(overlay)+"\">"+Utilities.escapeXml(error)+"</span></p>\r\n", outputTracker, start, code, context, lang);
    }
  }

  private void fragmentErrorHtml(String name, String error, String overlay, Set<String> outputTracker, long start, String code, String context, String lang) throws IOException, FHIRException {
    if (Utilities.noString(overlay)) {
      fragment(name, "<p style=\"border: maroon 1px solid; background-color: #FFCCCC; font-weight: bold; padding: 8px\" title=\""+Utilities.escapeXml(error)+"\">"+error+"</p>\r\n", outputTracker, start, code, context, lang);
    } else {
      fragment(name, "<p style=\"border: maroon 1px solid; background-color: #FFCCCC; font-weight: bold; padding: 8px\" title=\""+Utilities.escapeXml(error)+"\">"+error+"</p>\r\n", outputTracker, start, code, context, lang);
    }
  }


  /**
   * Generate:
   *   summary
   *   content as html
   *   xref
   * @throws IOException
   */
  private void generateOutputsConceptMap(FetchedFile f, FetchedResource r, ConceptMap cm, Map<String, String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws IOException, FHIRException {
    if (wantGen(r, "summary")) {
      long start = System.currentTimeMillis();
      fragmentError("ConceptMap-"+prefixForContainer+cm.getId()+"-summary", "yet to be done: concept map summary", null, f.getOutputNames(), start, "summary", "ConceptMap", lang);
    }
    if (wantGen(r, "summary-table")) {
      long start = System.currentTimeMillis();
      fragmentError("ConceptMap-"+prefixForContainer+cm.getId()+"-summary-table", "yet to be done: concept map summary", null, f.getOutputNames(), start, "summary-table", "ConceptMap", lang);
    }
    if (wantGen(r, "content")) {
      long start = System.currentTimeMillis();
      fragmentError("ConceptMap-"+prefixForContainer+cm.getId()+"-content", "yet to be done: table presentation of the concept map", null, f.getOutputNames(), start, "content", "ConceptMap", lang);
    }
    if (wantGen(r, "xref")) {
      long start = System.currentTimeMillis();
      fragmentError("ConceptMap-"+prefixForContainer+cm.getId()+"-xref", "yet to be done: list of all places where concept map is used", null, f.getOutputNames(), start, "xref", "ConceptMap", lang);
    }
    MappingSheetParser p = new MappingSheetParser();
    if (wantGen(r, "sheet") && p.isSheet(cm)) {
      long start = System.currentTimeMillis();
      fragment("ConceptMap-"+prefixForContainer+cm.getId()+"-sheet", p.genSheet(cm), f.getOutputNames(), r, vars, null, start, "sheet", "ConceptMap", lang);
    }
    ConceptMapSpreadsheetGenerator cmg = new ConceptMapSpreadsheetGenerator(this.pf.context, pf.rendererFactory);
    if (wantGen(r, "xlsx") && cmg.canGenerate(cm)) {
      String path = Utilities.path(this.pf.tempDir, prefixForContainer + r.getId()+".xlsx");
      f.getOutputNames().add(path);
      cmg.renderConceptMap(cm);
      try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
        cmg.finish(out);
      }
    }
  }

  private void generateOutputsImplementationGuide(FetchedFile f, FetchedResource r, ImplementationGuide ig, Map<String, String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws IOException, FHIRException {
  }

  private String renderExpansionParameters() throws IOException {
    DataRenderer resourceRenderer = new DataRenderer(pf.rc);
    Parameters p = pf.context.getExpansionParameters();

    boolean hasInterestingParams = false;
    if (p != null) {
      for (Parameters.ParametersParameterComponent pp : p.getParameterList()) {
        hasInterestingParams = hasInterestingParams || !Utilities.existsInList(pp.getName(), "x-system-cache-id", "defaultDisplayLanguage");
      }
    }
    if (!hasInterestingParams) {
      return "";
    } else {
      XhtmlNode x = new XhtmlNode(NodeType.Element, "div");
      XhtmlNode tbl = x.table("grid");
      XhtmlNode tr = tbl.tr();
      tr.th().tx("Parameter");
      tr.th().tx("Value");
      for (Parameters.ParametersParameterComponent pp : p.getParameterList()) {
        if (!Utilities.existsInList(pp.getName(), "x-system-cache-id", "defaultDisplayLanguage")) {
          tr = tbl.tr();
          tr.td().tx(pp.getName());
          if (Utilities.existsInList(pp.getName(), "exclude-system", "system-version", "check-system-version", "force-system-version")) {
            String canonical = pp.getValue().primitiveValue();
            CodeSystem cs = resourceRenderer.getContext().getContext().findTxResource(CodeSystem.class, canonical);
            if (cs != null) {
              if (cs.hasWebPath()) {
                tr.td().ah(cs.getWebPath()).tx(cs.present() + " v" + cs.getVersion());
              } else {
                tr.td().tx(cs.present() + " v" + cs.getVersion()+" ("+canonical+")");
              }
            } else if (canonical.contains("|")) {
              String url = canonical.substring(0, canonical.indexOf("|"));
              String version = canonical.substring(canonical.indexOf("|")+1);
              tr.td().tx(resourceRenderer.displayCodeSource(url, version));
            } else {
              tr.td().tx(resourceRenderer.displayCodeSource(canonical, null));
            }
          } else if (Utilities.existsInList(pp.getName(), "default-valueset-version", "check-valueset-version", "force-valueset-version")) {
            String canonical = pp.getValue().primitiveValue();
            ValueSet vs = resourceRenderer.getContext().getContext().findTxResource(ValueSet.class, canonical);
            if (vs != null) {
              if (vs.hasWebPath()) {
                tr.td().ah(vs.getWebPath()).tx(vs.present() + " v" + vs.getVersion());
              } else {
                tr.td().tx(vs.present() + " v" + vs.getVersion()+" ("+canonical+")");
              }
            } else if (canonical.contains("|")) {
              String url = canonical.substring(0, canonical.indexOf("|"));
              String version = canonical.substring(canonical.indexOf("|")+1);
              tr.td().tx(url+" v"+version);
            } else {
              tr.td().tx(canonical);
            }
          } else {
            resourceRenderer.renderDataType(new Renderer.RenderingStatus(), tr.td(), ResourceWrapper.forType(pf.rc.getContextUtilities(), pp.getValue()));
          }
        }
      }
      return new XhtmlComposer(true, true).compose(x.getChildNodes());
    }
  }

  private void generateOutputsCapabilityStatement(FetchedFile f, FetchedResource r, CapabilityStatement cpbs, Map<String, String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    if (wantGen(r, "swagger") || wantGen(r, "openapi")) {
      String lp = isNewML() && lang != null && !lang.equals(this.pf.defaultTranslationLang) ? "-"+lang : "";
      org.hl7.fhir.services.openapi.Writer oa = null;
      if (this.pf.openApiTemplate != null) {
        try (FileInputStream template = ManagedFileAccess.inStream(Utilities.path(FileUtilities.getDirectoryForFile(this.settings.getConfigFile()), this.pf.openApiTemplate))) {
          oa = new org.hl7.fhir.services.openapi.Writer(ManagedFileAccess.outStream(Utilities.path(this.pf.tempDir, cpbs.getId()+ lp+".openapi.json")), template);
        }
      } else
        oa = new Writer(ManagedFileAccess.outStream(Utilities.path(this.pf.tempDir, cpbs.getId()+ lp+".openapi.json")));
      String lic = license();
      String displ = this.pf.context.validateCode(new ValidationOptions(FhirPublication.R5, "en-US"), new Coding("http://hl7.org/fhir/spdx-license",  lic, null), null).getDisplay();
      new OpenApiGenerator(this.pf.context, cpbs, oa).generate(displ, "http://spdx.org/licenses/"+lic+".html");
      oa.commit();
      if (lang == null) {
        this.pf.otherFilesRun.add(Utilities.path(this.pf.tempDir, cpbs.getId()+lp+ ".openapi.json"));
        f.getOutputNames().add(Utilities.path(this.pf.tempDir, cpbs.getId()+lp+ ".openapi.json")); // for -rapido (see RapidoOutputs)
        addFileToNpm(NPMPackageGenerator.Category.OPENAPI, cpbs.getId()+ lp+".openapi.json", FileUtilities.fileToBytes(Utilities.path(this.pf.tempDir, cpbs.getId()+lp+".openapi.json")));
      }
    }
  }

  /**
   * StructureDefinition-{id}-mappings.csv (#1171): 
   * 
   * * a column for each mapping declared on the structure (that isn't suppressed), headed by the mapping identity, 
   *   followed by a column for the comments on the mappings, if any element has a comment for that mapping
   * * the second row has the comment on the mapping declaration itself
   * * then a row for every snapshot element, identified by element id, whether or not it has mappings, so tools can 
   *   fill in the missing values
   *   
   * The values are as they are in the definitions - no splitting, and line breaks are retained
   */
  private void generateMappingsCsv(StructureDefinition sd, String path) throws IOException {
    List<StructureDefinition.StructureDefinitionMappingComponent> maps = new ArrayList<>();
    for (StructureDefinition.StructureDefinitionMappingComponent m : sd.getMappingList()) {
      if (m.hasIdentity() && !ExtensionUtilities.readBoolExtension(m, ExtensionDefinitions.EXT_ED_SUPPRESS)) {
        maps.add(m);
      }
    }
    List<ElementDefinition> elements = sd.hasSnapshot() ? sd.getSnapshot().getElementList() : sd.getDifferential().getElementList();
    Set<String> commented = new HashSet<>();
    for (ElementDefinition ed : elements) {
      for (ElementDefinition.ElementDefinitionMappingComponent em : ed.getMappingList()) {
        if (em.hasIdentity() && em.hasComment()) {
          commented.add(em.getIdentity());
        }
      }
    }

    StringBuilder b = new StringBuilder();
    List<String> cells = new ArrayList<>();
    cells.add("Id");
    for (StructureDefinition.StructureDefinitionMappingComponent m : maps) {
      cells.add(m.getIdentity());
      if (commented.contains(m.getIdentity())) {
        cells.add(m.getIdentity()+" comments");
      }
    }
    addCsvRow(b, cells);

    cells.clear();
    cells.add("");
    for (StructureDefinition.StructureDefinitionMappingComponent m : maps) {
      cells.add(m.getComment());
      if (commented.contains(m.getIdentity())) {
        cells.add("");
      }
    }
    addCsvRow(b, cells);

    for (ElementDefinition ed : elements) {
      cells.clear();
      cells.add(ed.hasId() ? ed.getId() : ed.getPath());
      for (StructureDefinition.StructureDefinitionMappingComponent m : maps) {
        CommaSeparatedStringBuilder mb = new CommaSeparatedStringBuilder("\r\n");
        CommaSeparatedStringBuilder cb = new CommaSeparatedStringBuilder("\r\n");
        for (ElementDefinition.ElementDefinitionMappingComponent em : ed.getMappingList()) {
          if (m.getIdentity().equals(em.getIdentity())) {
            if (em.hasMap()) {
              mb.append(em.getMap());
            }
            if (em.hasComment()) {
              cb.append(em.getComment());
            }
          }
        }
        cells.add(mb.toString());
        if (commented.contains(m.getIdentity())) {
          cells.add(cb.toString());
        }
      }
      addCsvRow(b, cells);
    }
    FileUtilities.stringToFile(b.toString(), path);
  }

  /**
   * every cell is quoted, so that commas and line breaks in the values are kept as they are
   */
  private void addCsvRow(StringBuilder b, List<String> cells) {
    boolean first = true;
    for (String c : cells) {
      if (first) {
        first = false;
      } else {
        b.append(",");
      }
      b.append("\"");
      if (c != null) {
        b.append(c.replace("\"", "\"\""));
      }
      b.append("\"");
    }
    b.append("\r\n");
  }

  private void generateSpreadsheetsStructureDefinition(FetchedFile f, FetchedResource r, StructureDefinition sd, Map<String, String> vars, boolean regen, String prefixForContainer) throws Exception {
    String sdPrefix = this.pf.newIg ? "StructureDefinition-" : "";
    if (wantGen(r, "csv")) {
      String path = Utilities.path(this.pf.tempDir, sdPrefix + r.getId()+".csv");
      f.getOutputNames().add(path);
      ProfileUtilities pu = new ProfileUtilities(this.pf.context, this.pf.errors, this.pf.igpkp);
      try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
        pu.generateCsv(out, sd, true);
      }
      addToAllProfilesCsv(pu, sd);
      if (sd.getDerivation() == StructureDefinition.TypeDerivationRule.CONSTRAINT || sd.getKind() == StructureDefinition.StructureDefinitionKind.LOGICAL) {
        String mpath = Utilities.path(this.pf.tempDir, sdPrefix + r.getId()+"-mappings.csv");
        f.getOutputNames().add(mpath);
        generateMappingsCsv(sd, mpath);
      }
    }
    if (wantGen(r, "xlsx")) {
      lapsed(null);
      String path = Utilities.path(this.pf.tempDir, sdPrefix + r.getId()+".xlsx");
      f.getOutputNames().add(path);
      byte[] xlsx = spreadsheetPrefetcher == null ? null : spreadsheetPrefetcher.take(r);
      if (xlsx != null) {
        try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
          out.write(xlsx);
        }
      } else {
        StructureDefinitionSpreadsheetGenerator sdg = new ProfileSpreadsheetGenerator(this.pf.context, true, anyMustSupport(sd), pf.rendererFactory, columnWidths());
        sdg.renderStructureDefinition(sd, false);
        try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
          sdg.finish(out);
        }
      }
      lapsed("xslx");
      addToAllProfilesXlsx(sd);
    }

    if (!regen && sd.getDerivation() == StructureDefinition.TypeDerivationRule.CONSTRAINT && wantGen(r, "sch")) {
      String path = Utilities.path(this.pf.tempDir, sdPrefix + r.getId()+".sch");
      f.getOutputNames().add(path);
      try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
        new ProfileUtilities(this.pf.context, this.pf.errors, this.pf.igpkp).generateSchematrons(out, sd);
      }
      addFileToNpm(NPMPackageGenerator.Category.SCHEMATRON, sdPrefix + r.getId()+".sch", FileUtilities.fileToBytes(Utilities.path(this.pf.tempDir, sdPrefix + r.getId()+".sch")));
    }
//    if (wantGen(r, "sch"))
//      start = System.currentTimeMillis();
//    fragmentError("StructureDefinition-"+prefixForContainer+sd.getId()+"-sch", "yet to be done: schematron as html", null, f.getOutputNames(), start, "sch", "StructureDefinition");
  }

  /**
   * The rows for the profile in all-profiles.csv and all-profiles.xlsx. These are built from every profile, so Rapido
   * has to add them even for a profile whose other outputs it reuses from the last build
   */
  private void addToAllProfiles(FetchedResource r, StructureDefinition sd, List<ValidationMessage> errors) throws Exception {
    if (wantGen(r, "csv")) {
      addToAllProfilesCsv(new ProfileUtilities(this.pf.context, errors, this.pf.igpkp), sd);
    }
    if (wantGen(r, "xlsx")) {
      lapsed(null);
      addToAllProfilesXlsx(sd);
    }
  }

  private void addToAllProfilesCsv(ProfileUtilities pu, StructureDefinition sd) throws Exception {
    if (this.pf.allProfilesCsv == null) {
      this.pf.allProfilesCsv = new  org.hl7.fhir.services.utilities.CSVWriter(ManagedFileAccess.outStream(Utilities.path(this.pf.tempDir, "all-profiles.csv")), this.pf.context, true);
      this.pf.otherFilesRun.add(Utilities.path(this.pf.tempDir, "all-profiles.csv"));

    }
    pu.addToCSV(this.pf.allProfilesCsv, sd);
  }

  private void addToAllProfilesXlsx(StructureDefinition sd) throws Exception {
    if (this.pf.allProfilesXlsx == null) {
      this.pf.allProfilesXlsx = new ProfileSpreadsheetGenerator(this.pf.context, true, false, pf.rendererFactory, columnWidths());
    }
    this.pf.allProfilesXlsx.renderStructureDefinition(sd, true);
    lapsed("all-xslx");
  }

  /**
   * Rapido: the file's outputs from the last build are still in the temp folder. Do what generating them would have
   * done to the rest of the build
   */
  private void replayGeneration(FetchedFile f, String phase) throws IOException {
    RapidoTracker.Journal j = pf.rapido.replay(f, phase);
    f.getOutputNames().addAll(j.outputs);
    for (String s : j.allOutputs) {
      if (!pf.allOutputs.add(s)) {
        throw new Error("Error generating build: the file "+s+" is being generated more than once (may differ by case)");
      }
    }
    pf.otherFilesRun.addAll(j.otherFiles);
    for (int i : j.umlGenerated) {
      f.getResources().get(i).setUmlGenerated(true);
    }
    pf.errors.addAll(j.errors);
    f.getErrors().addAll(j.fileErrors);
    for (Map.Entry<Integer, List<ValidationMessage>> e : j.resErrors.entrySet()) {
      f.getResources().get(e.getKey()).getErrors().addAll(e.getValue());
    }
    for (RapidoTracker.NpmEntry e : j.npm) {
      if (e.category != null) {
        addFileToNpm(NPMPackageGenerator.Category.valueOf(e.category), e.name, e.content);
      } else {
        addFileToNpm(e.folder, e.name, e.content);
      }
    }
    pf.expansions.addAll(j.expansions);
    for (String[] t : j.tracked) {
      pf.trackedFragments.computeIfAbsent(t[0], k -> new ArrayList<>()).add(t[1]);
    }
    for (int i = 0; i < j.fragUseKeys.size(); i++) {
      PublisherBase.FragmentUseRecord frag = pf.fragmentUses.get(j.fragUseKeys.get(i));
      if (frag == null) {
        frag = new PublisherBase.FragmentUseRecord();
        pf.fragmentUses.put(j.fragUseKeys.get(i), frag);
      }
      frag.record(j.fragUseNumbers.get(i)[0], j.fragUseNumbers.get(i)[1]);
    }
  }

  /** generating the html converts the resources that haven't been converted yet: later steps rely on that */
  private void convertForRendering(FetchedFile f) {
    for (FetchedResource r : f.getResources()) {
      if (r.getResource() == null && !r.isCustomResource()) {
        try {
          r.setResource(convertFromElement(r.getElement()));
        } catch (Exception e) {
          // the same as generating the html: it's reported there, and nothing here depends on it
        }
      }
    }
  }

  private StructureDefinitionRenderer structureDefinitionRenderer(StructureDefinition sd, RenderingContext lrc, String lang) throws IOException {
    String structureDefinitionImageFolder = lang == null ? Utilities.path(this.pf.tempDir) : Utilities.path(this.pf.tempDir, lang);
    StructureDefinitionRenderer sdr = new StructureDefinitionRenderer(this.pf.context, this.pf.packageId(), checkAppendSlash(this.pf.specPath), sd, structureDefinitionImageFolder, this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, this.pf.fileList, lrc, this.pf.allInvariants, this.pf.sdMapCache, this.pf.specPath, this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    sdr.setNoXigLink(this.pf.noXigLink);
    sdr.setUsageCache(this.pf.sdUsageCache);
    return sdr;
  }

  /**
   * Rapido: rendering a profile's expansion fragment adds an empty type to its elements that have none (the root, for
   * one), and all-profiles.csv and all-profiles.xlsx, made later from the same objects, show it. Do the same for a
   * profile whose html is reused, so those files come out as they do from a complete build
   */
  private void redoRenderingChanges(FetchedFile f) throws IOException {
    for (FetchedResource r : f.getResources()) {
      if (r.getResource() instanceof StructureDefinition && wantGen(r, "expansion")) {
        structureDefinitionRenderer((StructureDefinition) r.getResource(), this.pf.rc.copy(true), null)
          .expansion(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, "x");
      }
    }
  }

  private void generateOutputsStructureDefinition(FetchedFile f, FetchedResource r, StructureDefinition sd, Map<String, String> vars, boolean regen, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    // todo : generate shex itself
    if (wantGen(r, "shex")) {
      long start = System.currentTimeMillis();
      fragmentError("StructureDefinition-"+prefixForContainer+sd.getId()+"-shex", "yet to be done: shex as html", null, f.getOutputNames(), start, "shex", "StructureDefinition", lang);
    }

// todo : generate json schema itself. JSON Schema generator
    //    if (wantGen(r, ".schema.json")) {
    //      String path = Utilities.path(tempDir, r.getId()+".sch");
    //      f.getOutputNames().add(path);
    //      new ProfileUtilities(context, errors, igpkp).generateSchematrons(new FileOutputStream(path), sd);
    //    }
    if (wantGen(r, "json-schema")) {
      long start = System.currentTimeMillis();
      fragmentError("StructureDefinition-"+prefixForContainer+sd.getId()+"-json-schema", "yet to be done: json schema as html", null, f.getOutputNames(), start, "json-schema", "StructureDefinition", lang);
    }

    StructureDefinitionRenderer sdr = structureDefinitionRenderer(sd, lrc, lang);

    if (wantGen(r, "summary")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-summary", sdr.summary(false), f.getOutputNames(), r, vars, null, start, "summary", "StructureDefinition", lang);
    }
    if (wantGen(r, "summary-all")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-summary-all", sdr.summary(true), f.getOutputNames(), r, vars, null, start, "summary", "StructureDefinition", lang);
    }
    if (wantGen(r, "summary-table")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-summary-table", sdr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary-table", "StructureDefinition", lang);
    }
    if (wantGen(r, "class-table")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-class-table", sdr.classTable(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, false), f.getOutputNames(), r, vars, null, start, "class-table", "StructureDefinition", lang);
    }
    if (wantGen(r, "header")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-header", sdr.header(), f.getOutputNames(), r, vars, null, start, "header", "StructureDefinition", lang);
    }
    if (wantGen(r, "uses")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-uses", sdr.uses(), f.getOutputNames(), r, vars, null, start, "uses", "StructureDefinition", lang);
    }
    if (wantGen(r, "ctxts")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-ctxts", sdr.contexts(), f.getOutputNames(), r, vars, null, start, "ctxts", "StructureDefinition", lang);
    }
    if (wantGen(r, "experimental-warning")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-experimental-warning", sdr.experimentalWarning(), f.getOutputNames(), r, vars, null, start, "experimental-warning", "StructureDefinition", lang);
    }

    if (wantGen(r, "eview")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-eview", sdr.eview(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, false), f.getOutputNames(), r, vars, null, start, "eview", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-eview-all", sdr.eview(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, true), f.getOutputNames(), r, vars, null, start, "eview", "StructureDefinition", lang);
    }
    if (wantGen(r, "adl")) {
      long start = System.currentTimeMillis();
      String adl = sd.hasUserData(UserDataNames.archetypeSource) ? sdr.adl() : "";
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-adl", adl, f.getOutputNames(), r, vars, null, start, "adl", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-adl-all", adl, f.getOutputNames(), r, vars, null, start, "adl", "StructureDefinition", lang);
    }
    if (wantGen(r, "diff")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-diff", sdr.diff(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, false), f.getOutputNames(), r, vars, null, start, "diff", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-diff-all", sdr.diff(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, true), f.getOutputNames(), r, vars, null, start, "diff", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot", sdr.snapshot(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, false), f.getOutputNames(), r, vars, null, start, "snapshot", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-all", sdr.snapshot(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, true), f.getOutputNames(), r, vars, null, start, "snapshot", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot-by-key")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-key", sdr.byKey(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, false), f.getOutputNames(), r, vars, null, start, "snapshot-by-key", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-key-all", sdr.byKey(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, true), f.getOutputNames(), r, vars, null, start, "snapshot-by-key", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot-by-mustsupport")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-mustsupport", sdr.byMustSupport(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, false), f.getOutputNames(), r, vars, null, start, "snapshot-by-mustsupport", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-mustsupport-all", sdr.byMustSupport(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.SUMMARY, true), f.getOutputNames(), r, vars, null, start, "snapshot-by-mustsupport", "StructureDefinition", lang);
    }
    if (wantGen(r, "diff-bindings")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-diff-bindings", sdr.diff(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, false), f.getOutputNames(), r, vars, null, start, "diff-bindings", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-diff-bindings-all", sdr.diff(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, true), f.getOutputNames(), r, vars, null, start, "diff-bindings", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot-bindings")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-bindings", sdr.snapshot(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, false), f.getOutputNames(), r, vars, null, start, "snapshot-bindings", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-bindings-all", sdr.snapshot(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, true), f.getOutputNames(), r, vars, null, start, "snapshot-bindings", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot-by-key-bindings")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-key-bindings", sdr.byKey(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, false), f.getOutputNames(), r, vars, null, start, "snapshot-by-key-bindings", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-key-bindings-all", sdr.byKey(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, true), f.getOutputNames(), r, vars, null, start, "snapshot-by-key-bindings", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot-by-mustsupport-bindings")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-mustsupport-bindings", sdr.byMustSupport(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, false), f.getOutputNames(), r, vars, null, start, "snapshot-by-mustsupport-bindings", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-mustsupport-bindings-all", sdr.byMustSupport(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.BINDINGS, true), f.getOutputNames(), r, vars, null, start, "snapshot-by-mustsupport-bindings", "StructureDefinition", lang);
    }
    if (wantGen(r, "diff-obligations")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-diff-obligations", sdr.diff(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, false), f.getOutputNames(), r, vars, null, start, "diff-obligations", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-diff-obligations-all", sdr.diff(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, true), f.getOutputNames(), r, vars, null, start, "diff-obligations", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot-obligations")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-obligations", sdr.snapshot(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, false), f.getOutputNames(), r, vars, null, start, "snapshot-obligations", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-obligations-all", sdr.snapshot(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, true), f.getOutputNames(), r, vars, null, start, "snapshot-obligations", "StructureDefinition", lang);
    }
    if (wantGen(r, "obligations")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-obligations", sdr.obligations(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, false), f.getOutputNames(), r, vars, null, start, "diff-obligations", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-obligations-all", sdr.obligations(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, true), f.getOutputNames(), r, vars, null, start, "diff-obligations", "StructureDefinition", lang);
      // as well as the whole set, generate a fragment per actor, showing only the obligations that apply to that actor
      List<ActorDefinition> obligationActors = sdr.getObligationActors();
      for (int i = 0; i < obligationActors.size(); i++) {
        ActorDefinition actor = obligationActors.get(i);
        String actorId = StructureDefinitionRenderer.actorId(actor);
        if (!Utilities.noString(actorId)) {
          long astart = System.currentTimeMillis();
          fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-obligations-actor-"+actorId, sdr.obligationsForActor(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, false, actor, i), f.getOutputNames(), r, vars, null, astart, "obligations-actor", "StructureDefinition", lang);
          fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-obligations-actor-"+actorId+"-all", sdr.obligationsForActor(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, true, actor, i), f.getOutputNames(), r, vars, null, astart, "obligations-actor", "StructureDefinition", lang);
        }
      }
    }
    if (wantGen(r, "snapshot-by-key-obligations")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-key-obligations", sdr.byKey(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, false), f.getOutputNames(), r, vars, null, start, "snapshot-by-key-obligations", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-key-obligations-all", sdr.byKey(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, true), f.getOutputNames(), r, vars, null, start, "snapshot-by-key-obligations", "StructureDefinition", lang);
    }
    if (wantGen(r, "snapshot-by-mustsupport-obligations")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-mustsupport-obligations", sdr.byMustSupport(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, false), f.getOutputNames(), r, vars, null, start, "snapshot-by-mustsupport-obligations", "StructureDefinition", lang);
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-snapshot-by-mustsupport-obligations-all", sdr.byMustSupport(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, this.pf.tabbedSnapshots, RenderingContext.StructureDefinitionRendererMode.OBLIGATIONS, true), f.getOutputNames(), r, vars, null, start, "snapshot-by-mustsupport-obligations", "StructureDefinition", lang);
    }
    if (wantGen(r, "expansion")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-expansion", sdr.expansion(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun, "x"), f.getOutputNames(), r, vars, null, start, "expansion", "StructureDefinition", lang);
    }
    if (wantGen(r, "grid")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-grid", sdr.grid(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun), f.getOutputNames(), r, vars, null, start, "grid", "StructureDefinition", lang);
    }
    if (wantGen(r, "pseudo-xml")) {
      long start = System.currentTimeMillis();
      fragmentError("StructureDefinition-"+prefixForContainer+sd.getId()+"-pseudo-xml", "yet to be done: Xml template", null, f.getOutputNames(), start, "pseudo-xml", "StructureDefinition", lang);
    }
    if (wantGen(r, "pseudo-json")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-pseudo-json", sdr.pseudoJson(), f.getOutputNames(), r, vars, null, start, "pseudo-json", "StructureDefinition", lang);
    }
    if (wantGen(r, "pseudo-ttl")) {
      long start = System.currentTimeMillis();
      fragmentError("StructureDefinition-"+prefixForContainer+sd.getId()+"-pseudo-ttl", "yet to be done: Turtle template", null, f.getOutputNames(), start, "pseudo-ttl", "StructureDefinition", lang);
    }
    if (this.pf.generateUml != PublisherUtils.UMLGenerationMode.NONE) {
      long start = System.currentTimeMillis();
      try {
        ClassDiagramRenderer cdr = new ClassDiagramRenderer(Utilities.path(this.pf.rootDir, "input", "diagrams"), Utilities.path(this.pf.rootDir, "temp", "diagrams"), sd.getId(), "uml-", this.pf.rc, lang);
        String src = sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION ? cdr.buildClassDiagram(sd,this.pf.igpkp.getDefinitionsName(r) ) : cdr.buildConstraintDiagram(sd, this.pf.igpkp.getDefinitionsName(r));
        if (this.pf.generateUml == PublisherUtils.UMLGenerationMode.ALL || cdr.hasSource()) {
          r.setUmlGenerated(true);
        } else {
          src = "";
        }
        fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-uml", src, f.getOutputNames(), r, vars, null, start, "uml", "StructureDefinition", lang);
      } catch (Exception e) {
        e.printStackTrace();
        fragmentError("StructureDefinition-"+prefixForContainer+sd.getId()+"-uml", e.getMessage(), null, f.getOutputNames(), start, "uml", "StructureDefinition", lang);
      }
      try {
        ClassDiagramRenderer cdr = new ClassDiagramRenderer(Utilities.path(this.pf.rootDir, "input", "diagrams"), Utilities.path(this.pf.rootDir, "temp", "diagrams"), sd.getId(), "all-uml-", this.pf.rc, lang);
        String src = sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION ? cdr.buildClassDiagram(sd, this.pf.igpkp.getDefinitionsName(r)) : cdr.buildConstraintDiagram(sd, this.pf.igpkp.getDefinitionsName(r));
        if (this.pf.generateUml == PublisherUtils.UMLGenerationMode.ALL || cdr.hasSource()) {
          r.setUmlGenerated(true);
        } else {
          src = "";
        }
        fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-uml-all", src, f.getOutputNames(), r, vars, null, start, "uml-all", "StructureDefinition", lang);
      } catch (Exception e) {
        e.printStackTrace();
        fragmentError("StructureDefinition-"+prefixForContainer+sd.getId()+"-uml-all", e.getMessage(), null, f.getOutputNames(), start, "uml-all", "StructureDefinition", lang);
      }
    }
    if (wantGen(r, "tx")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-tx", sdr.tx(this.pf.includeHeadings, false, false), f.getOutputNames(), r, vars, null, start, "tx", "StructureDefinition", lang);
    }
    if (wantGen(r, "tx-must-support")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-tx-must-support", sdr.tx(this.pf.includeHeadings, true, false), f.getOutputNames(), r, vars, null, start, "tx-must-support", "StructureDefinition", lang);
    }
    if (wantGen(r, "tx-key")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-tx-key", sdr.tx(this.pf.includeHeadings, false, true), f.getOutputNames(), r, vars, null, start, "tx-key", "StructureDefinition", lang);
    }
    if (wantGen(r, "tx-diff")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-tx-diff", sdr.txDiff(this.pf.includeHeadings, false), f.getOutputNames(), r, vars, null, start, "tx-diff", "StructureDefinition", lang);
    }
    if (wantGen(r, "tx-diff-must-support")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-tx-diff-must-support", sdr.txDiff(this.pf.includeHeadings, true), f.getOutputNames(), r, vars, null, start, "tx-diff-must-support", "StructureDefinition", lang);
    }
    if (wantGen(r, "inv-diff")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-inv-diff", sdr.invOldMode(this.pf.includeHeadings, StructureDefinitionRenderer.GEN_MODE_DIFF), f.getOutputNames(), r, vars, null, start, "inv-diff", "StructureDefinition", lang);
    }
    if (wantGen(r, "inv-key")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-inv-key", sdr.invOldMode(this.pf.includeHeadings, StructureDefinitionRenderer.GEN_MODE_KEY), f.getOutputNames(), r, vars, null, start, "inv-key", "StructureDefinition", lang);
    }
    if (wantGen(r, "inv")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-inv", sdr.invOldMode(this.pf.includeHeadings, StructureDefinitionRenderer.GEN_MODE_SNAP), f.getOutputNames(), r, vars, null, start, "inv", "StructureDefinition", lang);
    }
    if (wantGen(r, "dict")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-dict", sdr.dict(true, StructureDefinitionRenderer.GEN_MODE_SNAP, StructureDefinitionRenderer.ANCHOR_PREFIX_SNAP), f.getOutputNames(), r, vars, null, start, "dict", "StructureDefinition", lang);
    }
    if (wantGen(r, "dict-diff")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-dict-diff", sdr.dict(true, StructureDefinitionRenderer.GEN_MODE_DIFF, StructureDefinitionRenderer.ANCHOR_PREFIX_DIFF), f.getOutputNames(), r, vars, null, start, "dict-diff", "StructureDefinition", lang);
    }
    if (wantGen(r, "dict-ms")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-dict-ms", sdr.dict(true, StructureDefinitionRenderer.GEN_MODE_MS, StructureDefinitionRenderer.ANCHOR_PREFIX_MS), f.getOutputNames(), r, vars, null, start, "dict-ms", "StructureDefinition", lang);
    }
    if (wantGen(r, "dict-key")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-dict-key", sdr.dict(true, StructureDefinitionRenderer.GEN_MODE_KEY, StructureDefinitionRenderer.ANCHOR_PREFIX_KEY), f.getOutputNames(), r, vars, null, start, "dict-key", "StructureDefinition", lang);
    }
    if (wantGen(r, "dict-active")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-dict-active", sdr.dict(false, StructureDefinitionRenderer.GEN_MODE_SNAP, StructureDefinitionRenderer.ANCHOR_PREFIX_SNAP), f.getOutputNames(), r, vars, null, start, "dict-active", "StructureDefinition", lang);
    }
    if (wantGen(r, "crumbs")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-crumbs", sdr.crumbTrail(), f.getOutputNames(), r, vars, null, start, "crumbs", "StructureDefinition", lang);
    }
    if (wantGen(r, "maps")) {
      long start = System.currentTimeMillis();
         fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-maps", sdr.mappings(this.pf.igpkp.getDefinitionsName(r), this.pf.otherFilesRun), f.getOutputNames(), r, vars, null, start, "maps", "StructureDefinition", lang);
    }
    if (wantGen(r, "maps-classic")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-maps-classic", sdr.mappingsClassic(false, false), f.getOutputNames(), r, vars, null, start, "maps-classic", "StructureDefinition", lang);
    }
    if (wantGen(r, "maps-classic-all")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-maps-classic-all", sdr.mappingsClassic(true, false), f.getOutputNames(), r, vars, null, start, "maps-classic-all", "StructureDefinition", lang);
    }
    if (wantGen(r, "maps-classic-diff")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-maps-classic-diff", sdr.mappingsClassic(false, true), f.getOutputNames(), r, vars, null, start, "maps-classic-diff", "StructureDefinition", lang);
    }
    if (wantGen(r, "maps-classic-diff-all")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-maps-classic-diff-all", sdr.mappingsClassic(true, true), f.getOutputNames(), r, vars, null, start, "maps-classic-diff-all", "StructureDefinition", lang);
    }
    if (wantGen(r, "xref")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-sd-xref", sdr.references(lang, lrc), f.getOutputNames(), r, vars, null, start, "xref", "StructureDefinition", lang);
    }
    if (wantGen(r, "sd-use-context")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-sd-use-context", sdr.useContext(), f.getOutputNames(), r, vars, null, start, "sd-use-context", "StructureDefinition", lang);
    }
    if (wantGen(r, "search-params")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-search-params", sdr.searchParameters(), f.getOutputNames(), r, vars, null, start, "search-params", "StructureDefinition", lang);
    }
    TemplateRenderer tr = new TemplateRenderer(pf.rc, sd, this.pf.igpkp.getDefinitionsName(r));
    if (wantGen(r, "template-xml") && sd.getKind() != StructureDefinition.StructureDefinitionKind.LOGICAL && sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-template-xml", tr.generateXml(), f.getOutputNames(), r, vars, null, start, "template-xml", "StructureDefinition", lang);
    }
    if (wantGen(r, "template-json") && sd.getKind() != StructureDefinition.StructureDefinitionKind.LOGICAL && sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-template-json", tr.generateJson(), f.getOutputNames(), r, vars, null, start, "template-json", "StructureDefinition", lang);
    }
    if (wantGen(r, "template-ttl") && sd.getKind() != StructureDefinition.StructureDefinitionKind.LOGICAL && sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-template-ttl", tr.generateTtl(), f.getOutputNames(), r, vars, null, start, "template-ttl", "StructureDefinition", lang);
    }
    if (wantGen(r, "changes")) {
      long start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-sd-changes", sdr.changeSummary(), f.getOutputNames(), r, vars, null, start, "changes", "StructureDefinition", lang);
    }
    long start = System.currentTimeMillis();
    fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-typename", sdr.typeName(lang, lrc), f.getOutputNames(), r, vars, null, start, "-typename", "StructureDefinition", lang);
    if (sd.getDerivation() == StructureDefinition.TypeDerivationRule.CONSTRAINT && wantGen(r, "span")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-span", sdr.span(true, this.pf.igpkp.getCanonical(), this.pf.otherFilesRun, "sp"), f.getOutputNames(), r, vars, null, start, "span", "StructureDefinition", lang);
    }
    if (sd.getDerivation() == StructureDefinition.TypeDerivationRule.CONSTRAINT && wantGen(r, "spanall")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-spanall", sdr.span(true, this.pf.igpkp.getCanonical(), this.pf.otherFilesRun, "spall"), f.getOutputNames(), r, vars, null, start, "spanall", "StructureDefinition", lang);
    }

    if (wantGen(r, "example-list")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-example-list-"+prefixForContainer+sd.getId(), sdr.exampleList(this.pf.fileList, true), f.getOutputNames(), r, vars, null, start, "example-list", "StructureDefinition", lang);
    }
    if (wantGen(r, "example-table")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-example-table-"+prefixForContainer+sd.getId(), sdr.exampleTable(this.pf.fileList, true), f.getOutputNames(), r, vars, null, start, "example-table", "StructureDefinition", lang);
    }
    if (wantGen(r, "example-list-all")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-example-list-all-"+prefixForContainer+sd.getId(), sdr.exampleList(this.pf.fileList, false), f.getOutputNames(), r, vars, null, start, "example-list-all", "StructureDefinition", lang);
    }
    if (wantGen(r, "example-table-all")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-example-table-all-"+prefixForContainer+sd.getId(), sdr.exampleTable(this.pf.fileList, false), f.getOutputNames(), r, vars, null, start, "example-table-all", "StructureDefinition", lang);
    }

    if (wantGen(r, "testplan-list")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-testplan-list-"+prefixForContainer+sd.getId(), sdr.testplanList(this.pf.fileList), f.getOutputNames(), r, vars, null, start, "testplan-list", "StructureDefinition", lang);
    }
    if (wantGen(r, "testplan-table")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-testplan-table-"+prefixForContainer+sd.getId(), sdr.testplanTable(this.pf.fileList), f.getOutputNames(), r, vars, null, start, "testplan-table", "StructureDefinition", lang);
    }

    if (wantGen(r, "testscript-list")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-testscript-list-"+prefixForContainer+sd.getId(), sdr.testscriptList(this.pf.fileList), f.getOutputNames(), r, vars, null, start, "testscript-list", "StructureDefinition", lang);
    }
    if (wantGen(r, "testscript-table")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-testscript-table-"+prefixForContainer+sd.getId(), sdr.testscriptTable(this.pf.fileList), f.getOutputNames(), r, vars, null, start, "testscript-table", "StructureDefinition", lang);
    }

    if (wantGen(r, "other-versions")) {
      start = System.currentTimeMillis();
      fragment("StructureDefinition-"+prefixForContainer+sd.getId()+"-other-versions", sdr.otherVersions(f.getOutputNames(), r), f.getOutputNames(), r, vars, null, start, "other-versions", "StructureDefinition", lang);
    }

    for (Extension ext : sd.getExtensionsByUrl(ExtensionDefinitions.EXT_SD_IMPOSE_PROFILE)) {
      StructureDefinition sdi = this.pf.context.fetchResource(StructureDefinition.class, ext.getValue().primitiveValue());
      if (sdi != null) {
        start = System.currentTimeMillis();
        String cid = sdi.getUserString(UserDataNames.pub_imposes_compare_id);
        fragment("StructureDefinition-imposes-"+prefixForContainer+sd.getId()+"-"+cid, sdr.compareImposes(sdi), f.getOutputNames(), r, vars, null, start, "imposes", "StructureDefinition", lang);
      }
    }

    if (wantGen(r, "java")) {
      ConstraintJavaGenerator jg = new ConstraintJavaGenerator(this.pf.context, this.pf.version, this.pf.tempDir, this.pf.sourceIg.getUrl());
      try {
        f.getOutputNames().add(jg.generate(sd));
      } catch (Exception e) {
        e.printStackTrace();
      }
    }
  }

  /**
   * The link resolver for the XML, JSON and Turtle HTML renderings of an instance, or null when the
   * IG parameter 'instance-hyperlinks' says the rendering of this instance has no links
   */
  private ParserBase.ILinkResolver instanceLinkResolver(FetchedResource r) {
    switch (pf.instanceHyperlinks) {
    case NO: return null;
    case EXAMPLES_ONLY: return r.isExample() ? pf.igpkp : null;
    default: return pf.igpkp;
    }
  }

  private boolean wantGen(FetchedResource r, String code) {
    if (pf.wantGenParams.containsKey(code)) {
      Boolean genParam = pf.wantGenParams.get(code);
      if (!genParam.booleanValue())
        return false;
    }
    return pf.igpkp.wantGen(r, code) && pf.template.wantGenerateFragment(r.fhirType(), code);
  }

  private void lapsed(String msg) {
    long now = System.currentTimeMillis();
    long d = now - pf.last;
    pf.last = now;
  }

  private boolean anyMustSupport(StructureDefinition sd) {
    for (ElementDefinition ed : sd.getSnapshot().getElementList()) {
      if (ed.getMustSupport()) {
        return true;
      }
    }
    return false;
  }

  private void generateOutputsStructureMap(FetchedFile f, FetchedResource r, StructureMap map, Map<String,String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    StructureMapRenderer smr = new StructureMapRenderer(this.pf.context, checkAppendSlash(this.pf.specPath), map, Utilities.path(this.pf.tempDir), this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc, this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    if (wantGen(r, "summary")) {
      long start = System.currentTimeMillis();
      fragment("StructureMap-"+prefixForContainer+map.getId()+"-summary", smr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary", "StructureMap", lang);
    }
    if (wantGen(r, "summary-table")) {
      long start = System.currentTimeMillis();
      fragment("StructureMap-"+prefixForContainer+map.getId()+"-summary-table", smr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary-table", "StructureMap", lang);
    }
    if (wantGen(r, "content")) {
      long start = System.currentTimeMillis();
      fragment("StructureMap-"+prefixForContainer+map.getId()+"-content", smr.content(), f.getOutputNames(), r, vars, null, start, "content", "StructureMap", lang);
    }
    if (wantGen(r, "profiles")) {
      long start = System.currentTimeMillis();
      fragment("StructureMap-"+prefixForContainer+map.getId()+"-profiles", smr.profiles(), f.getOutputNames(), r, vars, null, start, "profiles", "StructureMap", lang);
    }
    if (wantGen(r, "script")) {
      long start = System.currentTimeMillis();
      fragment("StructureMap-"+prefixForContainer+map.getId()+"-script", smr.script(false), f.getOutputNames(), r, vars, null, start, "script", "StructureMap", lang);
    }
    if (wantGen(r, "script-plain")) {
      long start = System.currentTimeMillis();
      fragment("StructureMap-"+prefixForContainer+map.getId()+"-script-plain", smr.script(true), f.getOutputNames(), r, vars, null, start, "script-plain", "StructureMap", lang);
    }
    // to generate:
    // map file
    // summary table
    // profile index

  }

  private void generateOutputsCanonical(FetchedFile f, FetchedResource r, CanonicalResource cr, Map<String,String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    CanonicalRenderer smr = new CanonicalRenderer(this.pf.context, checkAppendSlash(this.pf.specPath), cr, Utilities.path(this.pf.tempDir), this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc, this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    if (wantGen(r, "summary")) {
      long start = System.currentTimeMillis();
      fragment(cr.fhirType()+"-"+prefixForContainer+cr.getId()+"-summary", smr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary", "Canonical", lang);
    }
    if (wantGen(r, "summary-table")) {
      long start = System.currentTimeMillis();
      fragment(cr.fhirType()+"-"+prefixForContainer+cr.getId()+"-summary-table", smr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary-table", "Canonical", lang);
    }
  }

  private void generateOutputsNamingSystem(FetchedFile f, FetchedResource r, NamingSystem ns, Map<String,String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    generateOutputsCanonical(f, r, ns, vars, prefixForContainer, lrc, lang);
    NamingSystemRenderer nsr = new NamingSystemRenderer(this.pf.context, this.pf.specPath, ns, this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc, this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    nsr.setFileList(this.pf.fileList);
    // always generated (empty unless kind = codesystem), so templates can include it unconditionally (#1187)
    long start = System.currentTimeMillis();
    fragment("NamingSystem-"+prefixForContainer+ns.getId()+"-xref", nsr.xref(), f.getOutputNames(), r, vars, null, start, "xref", "NamingSystem", lang);
  }

  private void generateOutputsLibrary(FetchedFile f, FetchedResource r, Library lib, Map<String,String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    int counter = 0;
    for (Attachment att : lib.getContentList()) {
      String extension = att.hasContentType() ? MimeType.getExtension(att.getContentType()) : null;
      if (extension != null && att.hasData()) {
        String filename = "Library-"+r.getId()+(counter == 0 ? "" : "-"+Integer.toString(counter))+"."+extension;
        FileUtilities.bytesToFile(att.getData(), Utilities.path(this.pf.tempDir, filename));
        this.pf.otherFilesRun.add(Utilities.path(this.pf.tempDir, filename));
        f.getOutputNames().add(Utilities.path(this.pf.tempDir, filename)); // for -rapido (see RapidoOutputs)
      }
      counter++;
    }
  }

  private void generateOutputsExampleScenario(FetchedFile f, FetchedResource r, ExampleScenario scen, Map<String,String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    ExampleScenarioRenderer er = new ExampleScenarioRenderer(this.pf.context, checkAppendSlash(this.pf.specPath), scen, Utilities.path(this.pf.tempDir), this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc.copy(false).setDefinitionsTarget(this.pf.igpkp.getDefinitionsName(r)), this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    if (wantGen(r, "actor-table")) {
      long start = System.currentTimeMillis();
      fragment("ExampleScenario-"+prefixForContainer+scen.getId()+"-actor-table", er.render(RenderingContext.ExampleScenarioRendererMode.ACTORS), f.getOutputNames(), r, vars, null, start, "actor-table", "ExampleScenario", lang);
    }
    if (wantGen(r, "instance-table")) {
      long start = System.currentTimeMillis();
      fragment("ExampleScenario-"+prefixForContainer+scen.getId()+"-instance-table", er.render(RenderingContext.ExampleScenarioRendererMode.INSTANCES), f.getOutputNames(), r, vars, null, start, "instance-table", "ExampleScenario", lang);
    }
    if (wantGen(r, "processes")) {
      long start = System.currentTimeMillis();
      fragment("ExampleScenario-"+prefixForContainer+scen.getId()+"-processes", er.render(RenderingContext.ExampleScenarioRendererMode.PROCESSES), f.getOutputNames(), r, vars, null, start, "processes", "ExampleScenario", lang);
    }
    if (wantGen(r, "process-diagram")) {
      long start = System.currentTimeMillis();
      fragment("ExampleScenario-"+prefixForContainer+scen.getId()+"-process-diagram", er.renderDiagram(), f.getOutputNames(), r, vars, null, start, "process-diagram", "ExampleScenario", lang);
    }
  }

  private void generateOutputsQuestionnaire(FetchedFile f, FetchedResource r, Questionnaire q, Map<String,String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws Exception {
    QuestionnaireRenderer qr = new QuestionnaireRenderer(this.pf.context, checkAppendSlash(this.pf.specPath), q, Utilities.path(this.pf.tempDir), this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc.copy(false).setDefinitionsTarget(this.pf.igpkp.getDefinitionsName(r)).setPackageInformation(this.pf.packageInfo), this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    if (wantGen(r, "summary")) {
      long start = System.currentTimeMillis();
      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-summary", qr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary", "Questionnaire", lang);
    }
    if (wantGen(r, "summary-table")) {
      long start = System.currentTimeMillis();
      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-summary-table", qr.summaryTable(r, wantGen(r, "xml"), wantGen(r, "json"), wantGen(r, "ttl"), this.pf.igpkp.summaryRows()), f.getOutputNames(), r, vars, null, start, "summary-table", "Questionnaire", lang);
    }
    if (wantGen(r, "tree")) {
      long start = System.currentTimeMillis();
      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-tree", qr.render(RenderingContext.QuestionnaireRendererMode.TREE), f.getOutputNames(), r, vars, null, start, "tree", "Questionnaire", lang);
    }
    if (wantGen(r, "form")) {
      long start = System.currentTimeMillis();
      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-form", qr.render(RenderingContext.QuestionnaireRendererMode.FORM), f.getOutputNames(), r, vars, null, start, "form", "Questionnaire", lang);
    }
    if (wantGen(r, "links")) {
      long start = System.currentTimeMillis();

      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-links", qr.render(RenderingContext.QuestionnaireRendererMode.LINKS), f.getOutputNames(), r, vars, null, start, "links", "Questionnaire", lang);
    }
    if (wantGen(r, "logic")) {
      long start = System.currentTimeMillis();
      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-logic", qr.render(RenderingContext.QuestionnaireRendererMode.LOGIC), f.getOutputNames(), r, vars, null, start, "logic", "Questionnaire", lang);
    }
    if (wantGen(r, "dict")) {
      long start = System.currentTimeMillis();
      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-dict", qr.render(RenderingContext.QuestionnaireRendererMode.DEFNS), f.getOutputNames(), r, vars, null, start, "dict", "Questionnaire", lang);
    }
    if (wantGen(r, "responses")) {
      long start = System.currentTimeMillis();
      fragment("Questionnaire-"+prefixForContainer+q.getId()+"-responses", responsesForQuestionnaire(q), f.getOutputNames(), r, vars, null, start, "responses", "Questionnaire", lang);
    }
  }

  private String responsesForQuestionnaire(Questionnaire q) {
    StringBuilder b = new StringBuilder();
    for (FetchedFile f : pf.fileList) {
      f.start("responsesForQuestionnaire");
      try {

        for (FetchedResource r : f.getResources()) {
          if (r.fhirType().equals("QuestionnaireResponse")) {
            String qurl = r.getElement().getChildValue("questionnaire");
            if (!Utilities.noString(qurl) && qurl.equals(q.getUrl())) {
              if (b.length() == 0) {
                b.append("<ul>\r\n");
              }
              b.append(" <li><a href=\""+ this.pf.igpkp.getLinkFor(r, true)+"\">"+getTitle(f,r )+"</a></li>\r\n");
            }
          }
        }
      } finally {
        f.finish("responsesForQuestionnaire");
      }
    }
    if (b.length() > 0) {
      b.append("</ul>\r\n");
    }
    return b.toString();
  }

  private void generateOutputsQuestionnaireResponse(FetchedFile f, FetchedResource r, Map<String,String> vars, String prefixForContainer, String lang) throws Exception {
    RenderingContext lrc = this.pf.rc.copy(false).setParser(getTypeLoader(f, r));
    String qu = getQuestionnaireURL(r);
    if (qu != null) {
      Questionnaire q = this.pf.context.fetchResource(Questionnaire.class, qu);
      if (q != null && q.hasWebPath()) {
        lrc.setDefinitionsTarget(q.getWebPath());
      }
    }

    QuestionnaireResponseRenderer qr = new QuestionnaireResponseRenderer(this.pf.context, checkAppendSlash(this.pf.specPath), r.getElement(), Utilities.path(this.pf.tempDir), this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, lrc, this);
    if (wantGen(r, "tree")) {
      long start = System.currentTimeMillis();
      fragment("QuestionnaireResponse-"+prefixForContainer+r.getId()+"-tree", qr.render(RenderingContext.QuestionnaireRendererMode.TREE), f.getOutputNames(), r, vars, null, start, "tree", "QuestionnaireResponse", lang);
    }
    if (wantGen(r, "form")) {
      long start = System.currentTimeMillis();
      fragment("QuestionnaireResponse-"+prefixForContainer+r.getId()+"-form", qr.render(RenderingContext.QuestionnaireRendererMode.FORM), f.getOutputNames(), r, vars, null, start, "form", "QuestionnaireResponse", lang);
    }
  }

  private String getQuestionnaireURL(FetchedResource r) {
    if (r.getResource() != null && r.getResource() instanceof QuestionnaireResponse) {
      return ((QuestionnaireResponse) r.getResource()).getQuestionnaire();
    }
    return r.getElement().getChildValue("questionnaire");
  }


  private String getTitle(FetchedFile f, FetchedResource r) {
    if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
      return ((CanonicalResource) r.getResource()).getTitle();
    }
    String t = r.getElement().getChildValue("title");
    if (t != null) {
      return t;
    }
    t = r.getElement().getChildValue("name");
    if (t != null) {
      return t;
    }
    for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent res : this.pf.publishedIg.getDefinition().getResourceList()) {
      FetchedResource tr = (FetchedResource) res.getUserData(UserDataNames.pub_loaded_resource);
      if (tr != null && tr == r) {
        return res.getDescription();
      } else {
        String relativeUrl = res.getReference().getReference();
        String type = StringUtils.substringBefore(relativeUrl, "/");
        String id = StringUtils.substringAfter(relativeUrl, "/");
        if (r.fhirType().equals(type) && r.getId().equals(id)) {
          return res.getDescription();
        }
      }
    }
    return "(no description)";
  }

  private XhtmlNode getXhtml(FetchedFile f, FetchedResource r, Resource res, Element e) throws Exception {
    if (r.fhirType().equals("Bundle")) {
      // bundles are difficult and complicated.
      //      if (true) {
      //        RenderingContext lrc = rc.copy().setParser(getTypeLoader(f, r));
      //        return new BundleRenderer(lrc).render(ResourceElement.forResource(lrc, r.getElement()));
      //      }
      if (r.getResource() != null && r.getResource() instanceof Bundle) {
        RenderingContext lrc = this.pf.rc.copy(false).setParser(getTypeLoader(f, r));
        Bundle b = (Bundle) res;
        BundleRenderer br = new BundleRenderer(lrc);
        if (br.canRender(b)) {
          return br.buildNarrative(ResourceWrapper.forResource(this.pf.rc, b));
        }
      }
    }
    if (r.getResource() != null && res instanceof DomainResource) {
      DomainResource dr = (DomainResource) res;
      if (dr.getText().hasDiv())
        return removeResHeader(dr.getText().getDiv());
    }
    if (res != null && res instanceof Parameters) {
      Parameters p = (Parameters) r.getResource();
      return new ParametersRenderer(this.pf.rc).buildNarrative(ResourceWrapper.forResource(this.pf.rc, p));
    }
    if (r.fhirType().equals("Parameters")) {
      RenderingContext lrc = this.pf.rc.copy(false).setParser(getTypeLoader(f, r));
      return new ParametersRenderer(lrc).buildNarrative(ResourceWrapper.forResource(lrc, e));
    } else {
      return getHtmlForResource(e);
    }
  }

  private XhtmlNode getXhtml(FetchedFile f, FetchedResource r, Resource resource) throws Exception {
    if (resource instanceof DomainResource) {
      DomainResource dr = (DomainResource) resource;
      if (dr.getText().hasDiv())
        return dr.getText().getDiv();
    }
    if (resource instanceof Bundle) {
      Bundle b = (Bundle) resource;
      return new BundleRenderer(this.pf.rc).buildNarrative(ResourceWrapper.forResource(this.pf.rc, b));
    }
    if (resource instanceof Parameters) {
      Parameters p = (Parameters) resource;
      return new ParametersRenderer(this.pf.rc).buildNarrative(ResourceWrapper.forResource(this.pf.rc, p));
    }
    RenderingContext lrc = this.pf.rc.copy(false).setParser(getTypeLoader(f, r));
    return pf.rendererFactory.factory(resource, lrc).buildNarrative(ResourceWrapper.forResource(this.pf.rc, resource));
  }


  private XhtmlNode getHtmlForResource(Element element) {
    Element text = element.getNamedChild("text");
    if (text == null)
      return null;
    Element div = text.getNamedChild("div");
    if (div == null)
      return null;
    else
      return removeResHeader(div.getXhtml());
  }

  private XhtmlNode removeResHeader(XhtmlNode xhtml) {
    XhtmlNode res = new XhtmlNode(xhtml.getNodeType(), xhtml.getName());
    res.getAttributes().putAll(xhtml.getAttributes());
    for (XhtmlNode x : xhtml.getChildNodes()) {
      if("div".equals(x.getName())) {
        res.getChildNodes().add(removeResHeader(x));
      } else if (!x.isClass("res-header-id"))  {
        res.getChildNodes().add(x);
      }
    }
    return res;
  }

  private void fragmentIfNN(String name, String content, Set<String> outputTracker, long start, String code, String context, String lang) throws IOException, FHIRException {
    if (!Utilities.noString(content)) {
      fragment(name, content, outputTracker, null, null, null, start, code, context, lang);
    }
  }

  private void trackedFragment(String id, String name, String content, Set<String> outputTracker, long start, String code, String context, String lang) throws IOException, FHIRException {
    if (!pf.trackedFragments.containsKey(id)) {
      pf.trackedFragments.put(id, new ArrayList<>());
    }
    pf.trackedFragments.get(id).add(name+".xhtml");
    if (pf.rapido != null) {
      pf.rapido.recordTrackedFragment(id, name+".xhtml");
      pf.rapido.getSteps().abandon(); // not what a step's record holds
    }
    fragment(name, content+HTMLInspector.TRACK_PREFIX+id+HTMLInspector.TRACK_SUFFIX, outputTracker, null, null, null, start, code, context, lang);
  }

  private void fragment(String name, String content, Set<String> outputTracker, long start, String code, String context, String lang) throws IOException, FHIRException {
    fragment(name, content, outputTracker, null, null, null, start, code, context, lang);
  }

  private void fragment(String name, String content, Set<String> outputTracker, FetchedResource r, Map<String, String> vars, String format, long start, String code, String context, String lang) throws IOException, FHIRException {
    String fixedContent = (r==null? content : pf.igpkp.doReplacements(content, r, vars, format))+(settings.isTrackFragments() ? "<!-- fragment:"+context+"."+code+" -->" : "");

    PublisherBase.FragmentUseRecord frag = pf.fragmentUses.get(context+"."+code);
    if (frag == null) {
      frag = new PublisherBase.FragmentUseRecord();
      pf.fragmentUses.put(context+"."+code, frag);
    }
    long time = System.currentTimeMillis() - start;
    frag.record(time, fixedContent.length());
    if (pf.rapido != null) {
      pf.rapido.recordFragmentUse(context+"."+code, time, fixedContent.length());
    }

    String path = fragmentPath(name, lang);
    byte[] bytes = FileUtilities.stringToBytes(wrapLiquid(fixedContent));
    if (checkMakeFile(bytes, path, outputTracker)) {
      if (settings.getMode() != PublisherUtils.IGBuildMode.AUTOBUILD && pf.makeQA) {
        FileUtilities.stringToFile(pageWrap(fixedContent, name), Utilities.path(pf.qaDir, name+(lang == null ? "" : "-" + lang)+".html"));
      }
    }
    // For multi-language IGs, also write a non-suffixed copy for the default language
    // so templates that reference e.g. "cross-version-analysis.xhtml" (without -en) still work
    String copy = fragmentCopyPath(name, lang);
    if (copy != null) {
      // (a file that isn't written keeps its modified time: Jekyll, kept running, doesn't have to read it again)
      writeIfChanged(bytes, copy);
    }
    RapidoSteps steps = pf.rapido == null ? null : pf.rapido.getSteps();
    if (steps != null && steps.isRecording()) {
      if (outputTracker != pf.otherFilesRun || r != null) {
        steps.abandon(); // not what a record holds
      } else {
        steps.record(new RapidoSteps.Fragment(name, lang, code, context, time, fixedContent.length(), RapidoSteps.stamp(path), copy == null ? null : RapidoSteps.stamp(copy)));
      }
    }
  }

  private String fragmentPath(String name, String lang) throws IOException {
    return Utilities.path(pf.tempDir, "_includes", name+(lang == null ? "" : "-" + lang)+".xhtml");
  }

  /**
   * Where the copy of a fragment without the language in its name goes: null if it has none (it's not in the default
   * language, or a fragment of that name is one of the outputs)
   */
  private String fragmentCopyPath(String name, String lang) throws IOException {
    if (lang == null || !lang.equals(pf.defaultTranslationLang)) {
      return null;
    }
    String path = Utilities.path(pf.tempDir, "_includes", name+".xhtml");
    return pf.allOutputs.contains(path.toLowerCase()) ? null : path;
  }

  /** A step of the generate phase that only makes fragments, with fragment(name, content, pf.otherFilesRun, ...) */
  interface FragmentStep {
    void run() throws Exception;
  }

  /**
   * Runs a step that makes fragments for the IG as a whole; in a Rapido differential build, not if the last build's
   * step had the same key and the files it wrote are as it left them (see RapidoSteps): then all that's left to do is
   * what fragment() does besides writing the files. keyOf gives a hash of everything the step reads that can
   * change between two builds of a differential build; null if that can't be told, and then the step runs
   */
  void fragmentStep(String name, Supplier<String> keyOf, FragmentStep step) throws Exception {
    RapidoSteps steps = pf.rapido == null ? null : pf.rapido.getSteps();
    String key = steps == null || steps.isRecording() ? null : keyOf.get();
    if (key == null) {
      step.run();
      return;
    }
    List<RapidoSteps.Fragment> last = steps.reusable(name, key);
    if (last != null && asTheStepLeftThem(last)) {
      for (RapidoSteps.Fragment f : last) {
        String path = fragmentPath(f.name, f.lang);
        String use = f.context+"."+f.code;
        PublisherBase.FragmentUseRecord frag = pf.fragmentUses.get(use);
        if (frag == null) {
          frag = new PublisherBase.FragmentUseRecord();
          pf.fragmentUses.put(use, frag);
        }
        frag.record(f.time, f.size);
        pf.rapido.recordFragmentUse(use, f.time, f.size);
        pf.allOutputs.add(path.toLowerCase());
        pf.rapido.recordOutput(path.toLowerCase());
        pf.otherFilesRun.add(path);
      }
      steps.keep(name);
      return;
    }
    int errors = pf.errors.size();
    steps.start(name, key);
    try {
      step.run();
    } catch (Exception | Error e) {
      steps.abandon();
      throw e;
    }
    if (pf.errors.size() != errors) {
      steps.abandon(); // a record doesn't hold messages
    } else {
      steps.finish();
    }
  }

  /**
   * Whether running the step again would leave the files it made as they are: they still are what it wrote, none of
   * them is an output of this build already (a build that makes a file twice fails: running the step says so), and
   * the fragments that got a copy without the language in its name are the ones that would get it now
   */
  private boolean asTheStepLeftThem(List<RapidoSteps.Fragment> fragments) throws IOException {
    Set<String> outputs = new HashSet<>(); // what the step adds to the outputs as it goes
    for (RapidoSteps.Fragment f : fragments) {
      String path = fragmentPath(f.name, f.lang);
      if (pf.allOutputs.contains(path.toLowerCase()) || !outputs.add(path.toLowerCase()) || !f.stamp.equals(RapidoSteps.stamp(path))) {
        return false;
      }
      String copy = fragmentCopyPath(f.name, f.lang);
      if (copy != null && outputs.contains(copy.toLowerCase())) {
        copy = null;
      }
      String copyStamp = copy == null ? null : RapidoSteps.stamp(copy);
      if (!Objects.equals(copyStamp, f.copyStamp)) {
        return false;
      }
    }
    return true;
  }


  private void updateImplementationGuide() throws Exception {
    FetchedResource r = pf.altMap.get(IG_NAME).getResources().get(0);
    if (!pf.publishedIg.hasText() || !pf.publishedIg.getText().hasDiv()) {
      pf.publishedIg.setText(((ImplementationGuide)r.getResource()).getText());
    }
    r.setResource(pf.publishedIg);
    r.setElement(convertToElement(r, pf.publishedIg));

    for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent res : pf.publishedIg.getDefinition().getResourceList()) {
      FetchedResource rt = null;
      for (FetchedFile tf : pf.fileList) {
        for (FetchedResource tr : tf.getResources()) {
          if (tr.getLocalRef().equals(res.getReference().getReference())) {
            rt = tr;
          }
        }
      }
      if (rt != null) {
        if (!rt.getProvenance()) {
          // Don't expose a page for a resource that is just provenance information
          String path = pf.igpkp.doReplacements(pf.igpkp.getLinkFor(rt, false), rt, null, null);
          res.addExtension().setUrl("http://hl7.org/fhir/StructureDefinition/implementationguide-page").setValue(new UriType(path));
          pf.inspector.addLinkToCheck(Utilities.path(pf.outputDir, path), path, "fake generated link for Implementation Guide");
        }
        for (PublisherUtils.ContainedResourceDetails c : getContained(rt.getElement())) {
          Extension ex = new Extension(ExtensionDefinitions.EXT_IGP_CONTAINED_RESOURCE_INFO);
          res.getExtension().add(ex);
          ex.addExtension("type", new CodeType(c.getType()));
          ex.addExtension("id", new IdType(c.getId()));
          ex.addExtension("title", new StringType(c.getType()));
          ex.addExtension("description", new StringType(c.getDescription()));
        }
      }
    }
  }


  private void generateDataFile(DBBuilder db) throws Exception {
    JsonObject data = new JsonObject();
    data.add("path", checkAppendSlash(pf.specPath));
    data.add("canonical", pf.igpkp.getCanonical());
    data.add("igId", pf.publishedIg.getId());
    data.add("igName", pf.publishedIg.getName());
    data.add("packageId", pf.npmName);
    data.add("igVer", workingVersion());
    data.add("errorCount", getErrorCount());
    data.add("version", pf.version);

    StringType rl = findReleaseLabel();
    if (rl == null) {
      data.add("releaseLabel", "n/a");
      for (String l : allLangs()) {
        data.add("releaseLabel"+l, pf.rcLangs.get(l).formatPhrase(RenderingI18nContext._NA));
      }
    } else {
      data.add("releaseLabel", rl.getValue());
      addTranslationsToJson(data, "releaseLabel", rl, false);
    }
    data.add("revision", pf.specMaps.get(0).getBuild());
    data.add("versionFull", pf.version +"-"+ pf.specMaps.get(0).getBuild());
    data.add("toolingVersion", Constants.VERSION);
    data.add("toolingRevision", ToolsVersion.TOOLS_VERSION_STR);
    data.add("toolingVersionFull", Constants.VERSION+" ("+ToolsVersion.TOOLS_VERSION_STR+")");

    data.add("genDate", genTime());
    data.add("genDay", genDate());
    if (db != null) {
      for (JsonProperty p : data.getProperties()) {
        if (p.getValue().isJsonPrimitive()) {
          db.metadata(p.getName(), p.getValue().asString());
        }
      }
      db.metadata("gitstatus", getGitStatus());
    }

    data.add("totalFiles", pf.fileList.size());
    data.add("processedFiles", pf.changeList.size());

    if (settings.getRepoSource() != null) {
      data.add("repoSource", gh());
    } else {
      String git= getGitSource();
      if (git != null) {
        data.add("repoSource", git);
      }
    }

    JsonArray rt = data.forceArray("resourceTypes");
    List<String> rtl = pf.context.getResourceNames();
    for (String s : rtl) {
      rt.add(s);
    }
    rt = data.forceArray("dataTypes");
    ContextUtilities cu = new ContextUtilities(pf.context, pf.suppressedMappings);
    for (String s : cu.getTypeNames()) {
      if (!rtl.contains(s)) {
        rt.add(s);
      }
    }

    JsonObject ig = new JsonObject();
    data.add("ig", ig);
    ig.add("id", pf.publishedIg.getId());
    ig.add("name", pf.publishedIg.getName());
    ig.add("title", pf.publishedIg.getTitle());
    addTranslationsToJson(ig, "title", pf.publishedIg.getTitleElement(), false);
    ig.add("url", pf.publishedIg.getUrl());
    ig.add("version", workingVersion());
    ig.add("status", pf.publishedIg.getStatusElement().asStringValue());
    ig.add("experimental", pf.publishedIg.getExperimental());
    ig.add("publisher", pf.publishedIg.getPublisher());
    addTranslationsToJson(ig, "publisher", pf.publishedIg.getPublisherElement(), false);

    if (pf.previousVersionComparator != null && pf.previousVersionComparator.hasLast() && !targetUrl().startsWith("file:")) {
      JsonObject diff = new JsonObject();
      data.add("diff", diff);
      diff.add("name", Utilities.encodeUri(pf.previousVersionComparator.getLastName()));
      diff.add("current", Utilities.encodeUri(targetUrl()));
      diff.add("previous", Utilities.encodeUri(pf.previousVersionComparator.getLastUrl()));
    }
    if (pf.ipaComparator != null && pf.ipaComparator.hasLast() && !targetUrl().startsWith("file:")) {
      JsonObject diff = new JsonObject();
      data.add("ipa-diff", diff);
      diff.add("name", Utilities.encodeUri(pf.ipaComparator.getLastName()));
      diff.add("current", Utilities.encodeUri(targetUrl()));
      diff.add("previous", Utilities.encodeUri(pf.ipaComparator.getLastUrl()));
    }
    if (pf.ipsComparator != null && pf.ipsComparator.hasLast() && !targetUrl().startsWith("file:")) {
      JsonObject diff = new JsonObject();
      data.add("ips-diff", diff);
      diff.add("name", Utilities.encodeUri(pf.ipsComparator.getLastName()));
      diff.add("current", Utilities.encodeUri(targetUrl()));
      diff.add("previous", Utilities.encodeUri(pf.ipsComparator.getLastUrl()));
    }

    if (pf.publishedIg.hasContact()) {
      JsonArray jc = new JsonArray();
      ig.add("contact", jc);
      for (ContactDetail c : pf.publishedIg.getContactList()) {
        JsonObject jco = new JsonObject();
        jc.add(jco);
        jco.add("name", c.getName());
        if (c.hasTelecom()) {
          JsonArray jct = new JsonArray();
          jco.add("telecom", jct);
          for (ContactPoint cc : c.getTelecomList()) {
            jct.add(new JsonString(cc.getValue()));
          }
        }
      }
      for (String l : allLangs()) {
        jc = new JsonArray();
        ig.add("contact"+l, jc);
        for (ContactDetail c : pf.publishedIg.getContactList()) {
          JsonObject jco = new JsonObject();
          jc.add(jco);
          jco.add("name", pf.langUtils.getTranslationOrBase(c.getNameElement(), l));
          if (c.hasTelecom()) {
            JsonArray jct = new JsonArray();
            jco.add("telecom", jct);
            for (ContactPoint cc : c.getTelecomList()) {
              jct.add(new JsonString(cc.getValue()));
            }
          }
        }

      }
    }
    ig.add("date", pf.publishedIg.getDateElement().asStringValue());
    ig.add("description", preProcessMarkdown(pf.publishedIg.getDescription()));
    addTranslationsToJson(ig, "description", pf.publishedIg.getDescriptionElement(), false);

    if (pf.context.getTxClientManager() != null && pf.context.getTxClientManager().getMaster() != null) {
      ig.add("tx-server", pf.context.getTxClientManager().getMaster().getAddress());
    }
    ig.add("copyright", pf.publishedIg.getCopyright());
    addTranslationsToJson(ig, "copyright", pf.publishedIg.getCopyrightElement(), false);

    for (Enumeration<Enumerations.FHIRVersion> v : pf.publishedIg.getFhirVersionList()) {
      ig.add("fhirVersion", v.asStringValue());
      break;
    }

    for (SpecMapManager sm : pf.specMaps) {
      if (sm.getName() != null) {
        data.set(sm.getName(), pf.appendTrailingSlashInDataFile ? sm.getBase() : Utilities.appendForwardSlash(sm.getBase()));
        if (!data.has("ver")) {
          data.add("ver", new JsonObject());
        }
        data.getJsonObject("ver").set(sm.getName(), pf.appendTrailingSlashInDataFile ? sm.getBase2() : Utilities.appendForwardSlash(sm.getBase2()));
      }
    }
    String json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(data, true);
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "fhir.json"));
    JsonObject related = new JsonObject();
    for (RelatedIG rig : pf.relatedIGs) {
      JsonObject o = new JsonObject();
      related.add(rig.getCode(), o);
      o.add("id", rig.getId());
      o.add("link", rig.getWebLocation());
      if (rig.getWebLocation() != null) {
        o.add("homepage", rig.getWebLocation().startsWith("file:") ? Utilities.pathURL(rig.getWebLocation(), "index.html") : rig.getWebLocation());
      }
      o.add("canonical", rig.getCanonical());
      o.add("title", rig.getTitle());
      o.add("version", rig.getVersion());
    }
    json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(related, true);
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "related.json"));
  }


  private void addTranslationsToJson(JsonObject item, String name, PrimitiveType<?> element, boolean preprocess) throws Exception {
    JsonObject ph = item.forceObject(name+"lang");
    for (String l : allLangs()) {
      String s;
      s = pf.langUtils.getTranslationOrBase(element, l);
      if (preprocess) {
        s = preProcessMarkdown(s);
      }
      ph.add(l, s);
    }
  }

  private void generateViewDefinitions(DBBuilder db) {
    for (String vdn : pf.viewDefinitions) {
      logMessage("Generate View "+vdn);
      Runner runner = new Runner();
      try {
        runner.setContext(pf.context);
        PublisherProvider pprov = new PublisherProvider(pf.context, pf.npmList, pf.fileList, pf.igpkp.getCanonical());
        runner.setProvider(pprov);
        runner.setStorage(new StorageSqlite3(db.getConnection()));
        JsonObject vd = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(settings.getConfigFile()), vdn)));
        pprov.inspect(vd);
        runner.execute(vd);
        captureIssues(vdn, runner.getIssues());

        StorageJson jstore = new StorageJson();
        runner.setStorage(jstore);
        runner.execute(vd);
        String filename = Utilities.path(pf.tempDir, vd.asString("name")+".json");
        FileUtilities.stringToFile(org.hl7.fhir.utilities.json.parser.JsonParser.compose(jstore.getRows(), true), filename);
        pf.otherFilesRun.add(filename);
      } catch (Exception e) {
        e.printStackTrace();
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.REQUIRED, vdn, "Error Processing ViewDefinition: "+e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
        captureIssues(vdn, runner.getIssues());
      }
    }
  }

  private void captureIssues(String vdn, List<ValidationMessage> issues) {
    if (issues != null) {
      for (ValidationMessage msg : issues) {
        ValidationMessage nmsg = new ValidationMessage(msg.getSource(), msg.getType(), msg.getLine(), msg.getCol(), vdn+msg.getLocation(), msg.getMessage(), msg.getLevel());
        pf.errors.add(nmsg);
      }
    }
  }


  private String getGitStatus() throws IOException {
    File gitDir = ManagedFileAccess.file(FileUtilities.getDirectoryForFile(settings.getConfigFile()));
    return GitUtilities.getGitStatus(gitDir);
  }

  private String getGitSource() throws IOException {
    File gitDir = ManagedFileAccess.file(FileUtilities.getDirectoryForFile(settings.getConfigFile()));
    return GitUtilities.getGitSource(gitDir);
  }

  private String gh() {
    return settings.getRepoSource() != null ? settings.getRepoSource() : settings.getTargetOutput() != null ? settings.getTargetOutput().replace("https://build.fhir.org/ig", "https://github.com") : null;
  }


  private String genTime() {
    return new SimpleDateFormat("EEE, MMM d, yyyy HH:mmZ", new Locale("en", "US")).format(pf.getExecTime().getTime());
  }

  private String genDate() {
    return new SimpleDateFormat("dd/MM/yyyy", new Locale("en", "US")).format(pf.getExecTime().getTime());
  }

  private void generateSummaryOutputsBefore(DBBuilder db, String lang, RenderingContext rc) throws Exception {
    CrossViewRenderer cvr = new CrossViewRenderer(pf.igpkp.getCanonical(), pf.altCanonical, pf.context, pf.igpkp.specPath(), rc.copy(false));
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
          cvr.seeResource((CanonicalResource) r.getResource());
        }
      }
    }

    long start = System.currentTimeMillis();
    List<ValueSet> vslist = cvr.buildDefinedValueSetList(pf.fileList);
    fragment("valueset-list", cvr.renderVSList(pf.versionToAnnotate, vslist, cvr.needVersionReferences(vslist, pf.publishedIg.getVersion()), false), pf.otherFilesRun, start, "valueset-list",  "Cross", lang);
    saveVSList("valueset-list", vslist, db, 1);

    start = System.currentTimeMillis();
    vslist = cvr.buildUsedValueSetList(false, pf.fileList);
    fragment("valueset-ref-list", cvr.renderVSList(pf.versionToAnnotate, vslist, cvr.needVersionReferences(vslist, pf.publishedIg.getVersion()), true), pf.otherFilesRun, start, "valueset-ref-list", "Cross", lang);
    saveVSList("valueset-ref-list", vslist, db, 2);

    start = System.currentTimeMillis();
    vslist = cvr.buildUsedValueSetList(true, pf.fileList);
    fragment("valueset-ref-all-list", cvr.renderVSList(pf.versionToAnnotate, vslist, cvr.needVersionReferences(vslist, pf.publishedIg.getVersion()), true), pf.otherFilesRun, start, "valueset-ref-all-list", "Cross", lang);
    saveVSList("valueset-ref-all-list", vslist, db, 3);

    start = System.currentTimeMillis();
    List<CodeSystem> cslist = cvr.buildDefinedCodeSystemList(pf.fileList);
    fragment("codesystem-list", cvr.renderCSList(pf.versionToAnnotate, cslist, cvr.needVersionReferences(vslist, pf.publishedIg.getVersion()), false), pf.otherFilesRun, start, "codesystem-list", "Cross", lang);
    saveCSList("codesystem-list", cslist, db, 1);

    start = System.currentTimeMillis();
    cslist = cvr.buildUsedCodeSystemList(false, pf.fileList);
    fragment("codesystem-ref-list", cvr.renderCSList(pf.versionToAnnotate, cslist, cvr.needVersionReferences(vslist, pf.publishedIg.getVersion()), true), pf.otherFilesRun, start, "codesystem-ref-list", "Cross", lang);
    saveCSList("codesystem-ref-list", cslist, db, 2);

    start = System.currentTimeMillis();
    cslist = cvr.buildUsedCodeSystemList(true, pf.fileList);
    fragment("codesystem-ref-all-list", cvr.renderCSList(pf.versionToAnnotate, cslist, cvr.needVersionReferences(vslist, pf.publishedIg.getVersion()), true), pf.otherFilesRun, start, "codesystem-ref-all-list", "Cross", lang);
    saveCSList("codesystem-ref-all-list", cslist, db, 3);

    fragment("obligation-summary", cvr.renderObligationSummary(), pf.otherFilesRun, start, "obligation-summary", "Cross", lang);

    start = System.currentTimeMillis();
    fragment("summary-observations", cvr.getObservationSummary(), pf.otherFilesRun, start, "summary-observations", "Cross", lang);
    String path = Utilities.path(pf.tempDir, "observations-summary.xlsx");
    ObservationSummarySpreadsheetGenerator vsg = new ObservationSummarySpreadsheetGenerator(pf.context, pf.rendererFactory);
    pf.otherFilesRun.add(path);
    vsg.generate(cvr.getObservations());
    try (FileOutputStream out = ManagedFileAccess.outStream(path)) {
      vsg.finish(out);
    }
    start = System.currentTimeMillis();
    fragment("summary-extensions", cvr.getExtensionSummary(), pf.otherFilesRun, start, "summary-extensions", "Cross", lang);
    start = System.currentTimeMillis();
    fragment("extension-list", cvr.buildExtensionTable(), pf.otherFilesRun, start, "extension-list", "Cross", lang);

  }

  private void generateSummaryOutputsAfter(String lang, RenderingContext rc) throws Exception {
    log("Generating Summary Outputs"+(lang == null?"": " ("+lang+")"));
    generateResourceReferences(lang);

    generateCanonicalSummary(lang);

    MappingSummaryRenderer msr = new MappingSummaryRenderer(pf.context, rc);
    msr.addCanonical(pf.igpkp.getCanonical());
    if (pf.altCanonical != null) {
      msr.addCanonical(pf.altCanonical);
    }
    msr.analyse();
    Set<String> types = new HashSet<>();
    for (StructureDefinition sd : pf.context.fetchResourcesByType(StructureDefinition.class)) {
      if (sd.getUrl().equals("http://hl7.org/fhir/StructureDefinition/Base") || (sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION &&
              sd.getKind() != StructureDefinition.StructureDefinitionKind.LOGICAL && !types.contains(sd.getType()))) {
        types.add(sd.getType());
        long start = System.currentTimeMillis();
        String src = msr.render(sd);
        fragment("maps-"+sd.getTypeTail(), src, pf.otherFilesRun, start, "maps", "Cross", lang);
      }
    }
    DeprecationRenderer dpr = new DeprecationRenderer(pf.context, checkAppendSlash(pf.specPath), pf.igpkp, pf.specMaps, pageTargets(), pf.markdownEngine, pf.packge, rc.copy(false), this);
    long start = System.currentTimeMillis();
    fragment("deprecated-list", dpr.deprecationSummary(pf.fileList, pf.previousVersionComparator), pf.otherFilesRun, start, "deprecated-list", "Cross", lang);
    start = System.currentTimeMillis();
    fragment("new-extensions", dpr.listNewResources(pf.fileList, pf.previousVersionComparator, "StructureDefinition.extension"), pf.otherFilesRun, start, "new-extensions", "Cross", lang);
    start = System.currentTimeMillis();
    fragment("deleted-extensions", dpr.listDeletedResources(pf.fileList, pf.previousVersionComparator, "StructureDefinition.extension"), pf.otherFilesRun, start, "deleted-extensions", "Cross", lang);

    CrossViewRenderer cvr = new CrossViewRenderer(pf.igpkp.getCanonical(), pf.altCanonical, pf.context, pf.igpkp.specPath(), rc.copy(false));
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
          cvr.seeResource((CanonicalResource) r.getResource());
        }
      }
    }
    JsonObject data = new JsonObject();
    JsonArray ecl = new JsonArray();
    //    data.add("extension-contexts-populated", ecl); causes a bug in jekyll see https://github.com/jekyll/jekyll/issues/9289

    Set<String> econtexts = pf.cu.getTypeNameSet();
    for (String s : cvr.getExtensionContexts()) {
      ecl.add(s);
      econtexts.add(s);
    }
    for (String s : econtexts) {
      start = System.currentTimeMillis();
      fragment("extension-list-"+s, cvr.buildExtensionTable(s), pf.otherFilesRun, start, "extension-list-", "Cross", lang);
    }
    for (String s : pf.context.getResourceNames()) {
      start = System.currentTimeMillis();
      fragment("extension-search-list-"+s, cvr.buildExtensionSearchTable(s), pf.otherFilesRun, start, "extension-search-list", "Cross", lang);
    }
    for (String s : cvr.getExtensionIds()) {
      start = System.currentTimeMillis();
      fragment("extension-search-"+s, cvr.buildSearchTableForExtension(s), pf.otherFilesRun, start, "extension-search", "Cross", lang);
    }

    for (String v : pf.generateVersions) {
      for (String n : pf.context.getResourceNames()) {
        start = System.currentTimeMillis();
        fragment("version-"+v+"-summary-"+n, generateVersionSummary(v, n), pf.otherFilesRun, start, "version-"+v+"-summary-"+n, "Cross", lang);
      }
    }
    start = System.currentTimeMillis();
    pf.ipStmt = new IPStatementsRenderer(pf.context, pf.markdownEngine, pf.packageId(), rc).genIpStatements(pf.fileList, lang);
    trackedFragment("1", "ip-statements", pf.ipStmt, pf.otherFilesRun, start, "ip-statements", "Cross", lang);
    start = System.currentTimeMillis();
    if (pf.cvAnalyser != null) {
      start = System.currentTimeMillis();
      fragment("cross-version-analysis", pf.cvAnalyser.generate(pf.npmName, false), pf.otherFilesRun, start, "cross-version-analysis", "Cross", lang);
      start = System.currentTimeMillis();
      fragment("cross-version-analysis-inline", pf.cvAnalyser.generate(pf.npmName, true), pf.otherFilesRun, start, "cross-version-analysis-inline", "Cross", lang);
    } else if (VersionUtilities.isR4Ver(pf.version) || VersionUtilities.isR4BVer(pf.version)) {
      start = System.currentTimeMillis();
      trackedFragment("2", "cross-version-analysis", pf.r4tor4b.generate(pf.npmName, false), pf.otherFilesRun, start, "cross-version-analysis", "Cross", lang);
      start = System.currentTimeMillis();
      trackedFragment("2", "cross-version-analysis-inline", pf.r4tor4b.generate(pf.npmName, true), pf.otherFilesRun, start, "cross-version-analysis-inline", "Cross", lang);
    } else {
      start = System.currentTimeMillis();
      fragment("cross-version-analysis", pf.r4tor4b.generate(pf.npmName, false), pf.otherFilesRun, start, "cross-version-analysis", "Cross", lang);
      start = System.currentTimeMillis();
      fragment("cross-version-analysis-inline", pf.r4tor4b.generate(pf.npmName, true), pf.otherFilesRun, start, "cross-version-analysis-inline", "Cross", lang);
    }
    DependencyRenderer depr = new DependencyRenderer(pf.pcm, pf.tempDir, pf.npmName, pf.templateManager, makeDependencies(), pf.context, pf.markdownEngine, rc, pf.specMaps, pf.effectiveBaseIg).setFetchedPackageLists(pf.fetchedPackageLists);
    start = System.currentTimeMillis();
    trackedFragment("3", "dependency-table", depr.render(pf.getEffectiveBaseIg(), false, true, true), pf.otherFilesRun, start, "dependency-table", "Cross", lang);
    start = System.currentTimeMillis();
    trackedFragment("3", "dependency-table-short", depr.render(pf.getEffectiveBaseIg(), false, false, false), pf.otherFilesRun, start, "dependency-table-short", "Cross", lang);
    start = System.currentTimeMillis();
    trackedFragment("3", "dependency-table-nontech", depr.renderNonTech(pf.getEffectiveBaseIg()), pf.otherFilesRun, start, "dependency-table-nontech", "Cross", lang);
    start = System.currentTimeMillis();
    trackedFragment("4", "globals-table", depr.renderGlobals(), pf.otherFilesRun, start, "globals-table", "Cross", lang);
    start = System.currentTimeMillis();
    String expr = renderExpansionParameters();
    if (Utilities.noString(expr)) {
      start = System.currentTimeMillis();
      fragment("expansion-params", expr, pf.otherFilesRun, start, "expansion-params", "Cross", lang);
    } else {
      start = System.currentTimeMillis();
      trackedFragment("5", "expansion-params", expr, pf.otherFilesRun, start, "expansion-params", "Cross", lang);
    }

    start = System.currentTimeMillis();
    fragment("related-igs-list", relatedIgsList(), pf.otherFilesRun, start, "related-igs-list", "Cross", lang);
    start = System.currentTimeMillis();
    fragment("related-igs-table", relatedIgsTable(), pf.otherFilesRun, start, "related-igs-table", "Cross", lang);

    // now, list the profiles - all the profiles
    int i = 0;
    JsonObject maturities = new JsonObject();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getResource() != null && r.getResource() instanceof DomainResource) {
          String fmm = ExtensionUtilities.readStringExtension((DomainResource) r.getResource(), ExtensionDefinitions.EXT_FMM_LEVEL);
          if (fmm != null) {
            maturities.add(r.getResource().fhirType()+"-"+r.getId(), fmm);
          }
        }
        if (r.fhirType().equals("StructureDefinition")) {
          StructureDefinition sd = (StructureDefinition) r.getResource();

          JsonObject item = new JsonObject();
          data.add(sd.getId(), item);
          item.add("index", i);
          item.add("url", sd.getUrl());
          item.add("name", sd.getName());
          item.add("title", sd.present());
          item.add("uml", r.isUmlGenerated());
          addTranslationsToJson(item, "title", sd.getTitleElement(), false);
          item.add("path", sd.getWebPath());
          if (sd.hasKind()) {
            item.add("kind", sd.getKind().toCode());
          }
          item.add("type", sd.getType());
          item.add("base", sd.getBaseDefinition());
          StructureDefinition base = sd.hasBaseDefinition() ? this.pf.context.fetchResource(StructureDefinition.class, sd.getBaseDefinition()) : null;
          if (base != null) {
            item.add("basename", base.getName());
            item.add("basepath", Utilities.escapeXml(base.getWebPath()));
          } else if ("http://hl7.org/fhir/StructureDefinition/Base".equals(sd.getBaseDefinitionNoVersion())) {
            item.add("basename", "Base");
            item.add("basepath", "http://hl7.org/fhir/StructureDefinition/Element");
          }
          item.add("adl", sd.hasUserData(UserDataNames.archetypeSource));
          if (sd.hasStatus()) {
            item.add("status", sd.getStatus().toCode());
          }
          if (sd.hasDate()) {
            item.add("date", sd.getDate().toString());
          }
          item.add("abstract", sd.getAbstract());
          if (sd.hasDerivation()) {
            item.add("derivation", sd.getDerivation().toCode());
          }
          item.add("publisher", sd.getPublisher());
          addTranslationsToJson(item, "publisher", sd.getPublisherElement(), false);
          item.add("copyright", sd.getCopyright());
          addTranslationsToJson(item, "copyright", sd.getCopyrightElement(), false);
          item.add("description", preProcessMarkdown(sd.getDescription()));
          addTranslationsToJson(item, "description", this.pf.publishedIg.getDescriptionElement(), true);
          item.add("obligations", ProfileUtilities.hasObligations(sd));

          if (sd.hasContext()) {
            JsonArray contexts = new JsonArray();
            item.add("contexts", contexts);
            for (StructureDefinition.StructureDefinitionContextComponent ec : sd.getContextList()) {
              JsonObject citem = new JsonObject();
              contexts.add(citem);
              citem.add("type", ec.hasType() ? ec.getType().getDisplay() : "??");
              citem.add("expression", ec.getExpression());
            }
          }
          if (ProfileUtilities.isExtensionDefinition(sd)) {
            List<String> ec = cvr.getExtensionContext(sd);
            JsonArray contexts = new JsonArray();
            item.add("extension-contexts", contexts);
            for (String s : ec) {
              contexts.add(s);
            }
          }
          i++;
        }
      }
    }
    if (maturities.getProperties().size() > 0) {
      data.add("maturities", maturities);
    }

    for (FetchedResource r: pf.examples) {
      FetchedResource baseRes = getResourceForUri(r.getExampleUri());
      if (baseRes == null) {
        // We only yell if the resource doesn't exist, not only if it doesn't exist in the current IG.
        if (pf.context.fetchResource(StructureDefinition.class, r.getExampleUri())==null) {
          FetchedFile f = findFileForResource(r);
          (f != null ? f.getErrors() : this.pf.errors).add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, r.fhirType()+"/"+r.getId(), "Unable to find profile " + r.getExampleUri() + " nominated as the profile for which resource " + r.getUrlTail()+" is an example", ValidationMessage.IssueSeverity.ERROR));
        }
      } else {
        baseRes.addStatedExample(r);
      }
    }

    for (FetchedResource r : pf.testplans) {
      if (r.hasTestArtifacts()) {
        FetchedResource baseRes = null;
        for (String tsArtifact : r.getTestArtifacts()) {
          baseRes = getResourceForUri(tsArtifact);
          if (baseRes == null) {
            // We only yell if the resource doesn't exist, not only if it doesn't exist in the current IG.
            pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, r.fhirType()+"/"+r.getId(), "Unable to find artifact " + tsArtifact + " nominated as the artifact for test resource " + r.getUrlTail(), ValidationMessage.IssueSeverity.WARNING));
          } else {
            baseRes.addFoundTestPlan(r);
          }
        }
      }
    }

    for (FetchedResource r : pf.testscripts) {
      if (r.hasTestArtifacts()) {
        FetchedResource baseRes = null;
        for (String tsArtifact : r.getTestArtifacts()) {
          baseRes = getResourceForUri(tsArtifact);
          if (baseRes == null) {
            // We only yell if the resource doesn't exist, not only if it doesn't exist in the current IG.
            pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.NOTFOUND, r.fhirType()+"/"+r.getId(), "Unable to find artifact " + tsArtifact + " nominated as the artifact for test resource " + r.getUrlTail(), ValidationMessage.IssueSeverity.WARNING));
          } else {
            baseRes.addFoundTestScript(r);
          }
        }
      }
    }

    String json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(data, true);
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "structuredefinitions.json"));

    // now, list the profiles - all the profiles
    data = new JsonObject();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.fhirType().equals("Questionnaire")) {
          Questionnaire q = (Questionnaire) r.getResource();

          JsonObject item = new JsonObject();
          data.add(q.getId(), item);
          item.add("index", i);
          item.add("url", q.getUrl());
          item.add("name", q.getName());
          addTranslationsToJson(item, "name", q.getNameElement(), false);
          item.add("path", q.getWebPath());
          item.add("status", q.getStatus().toCode());
          item.add("date", q.getDate().toString());
          item.add("publisher", q.getPublisher());
          addTranslationsToJson(item, "publisher", q.getPublisherElement(), false);
          item.add("copyright", q.getCopyright());
          addTranslationsToJson(item, "copyright", q.getCopyrightElement(), false);
          item.add("description", preProcessMarkdown(q.getDescription()));
          addTranslationsToJson(item, "description", q.getDescriptionElement(), true);
          i++;
        }
      }
    }

    json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(data, true);
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "questionnaires.json"));

    // now, list the profiles - all the profiles
    data = new JsonObject();
    i = 0;
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        JsonObject item = new JsonObject();
        data.add(r.fhirType()+"/"+r.getId(), item);
        item.add("history", r.hasHistory());
        item.add("testplan", r.hasFoundTestPlans());
        item.add("testscript", r.hasFoundTestScripts());
        item.add("index", i);
        item.add("source", f.getStatedPath());
        item.add("sourceTail", tailPI(f.getStatedPath()));
        if (f.hasAdditionalPaths()) {
          JsonArray adp = item.forceArray("additional-paths");
          for (String s : f.getAdditionalPaths()) {
            JsonObject p = new JsonObject();
            adp.add(p);
            p.add("source", s);
            p.add("sourceTail", tailPI(s));
          }
        }
        if (r.fhirType().equals("CodeSystem")) {
          item.add("content", ((CodeSystem) r.getResource()).getContent().toCode());
        }
        String path = null;
        if (r.getPath() != null) {
          path = r.getPath();
        } else if (r.getResource() != null) {
          path = r.getResource().getWebPath();
        } else {
          path = r.getElement().getWebPath();
        }
        if (path != null) {
          item.add("path", path);
        }
        if (r.getResource() != null) {
          populateResourceEntry(r, item, null);
        } else if (r.isCustomResource()) {
          populateCustomResourceEntry(r, item, null);
        }
        JsonArray contained = null;
        // contained resources get added twice - once as sub-entries under the resource that contains them, and once as an entry in their own right, for their own rendering
        for (PublisherUtils.ContainedResourceDetails crd : getContained(r.getElement())) {
          if (contained == null) {
            contained = new JsonArray();
            item.add("contained", contained);
          }
          JsonObject jo = new JsonObject();
          contained.add(jo);
          jo.add("type", crd.getType());
          jo.add("id", crd.getId());
          jo.add("title", crd.getTitle());
          jo.add("description", preProcessMarkdown(crd.getDescription()));

          JsonObject citem = new JsonObject();
          data.add(crd.getType()+"/"+r.getId()+"_"+crd.getId(), citem);
          citem.add("history", r.hasHistory());
          citem.add("index", i);
          citem.add("source", f.getStatedPath()+"#"+crd.getId());
          citem.add("sourceTail", tailPI(f.getStatedPath())+"#"+crd.getId());
          citem.add("path", crd.getType()+"-"+r.getId()+"_"+crd.getId()+".html");// todo: is this always correct?
          JsonObject container = new JsonObject();
          citem.add("container", container);
          container.add("id", r.fhirType()+"/"+r.getId());
          if (path != null) {
            container.add("path", path);
          }
          if (r.getResource() != null) {
            populateResourceEntry(r, citem, crd);
          }
        }
        i++;
      }
    }

    json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(data, true);
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "resources.json"));

    data = new JsonObject();
    if (pf.sourceIg.hasLanguage()) {
      data.add("ig", pf.sourceIg.getLanguage());
    }
    data.add("hasTranslations", pf.hasTranslations);
    data.add("defLang", pf.defaultTranslationLang);
    JsonArray langs = new JsonArray();
    data.add("langs", langs);
    Map<String, Map<String, String>> langDisplays = loadLanguagesCsv();
    ValueSet vs = pf.context.fetchResource(ValueSet.class, "http://hl7.org/fhir/ValueSet/languages");
    Pattern RtlLocalesRe = Pattern.compile("^(ar|dv|he|iw|fa|nqo|ps|sd|ug|ur|yi|.*[-_](Arab|Hebr|Thaa|Nkoo|Tfng))(?!.*[-_](Latn|Cyrl)($|-|_))($|-|_)");
    for (String code : allLangs()) {
      JsonObject lu = new JsonObject();
      langs.add(lu);
      lu.add("code", code);
      lu.add("rtl", RtlLocalesRe.matcher(code).find());
    }
    for (String code : allLangs()) {
      String disp = null;
      if (langDisplays.containsKey(code)) {
        disp = langDisplays.get(code).get("en");
      }
      if (disp == null && vs != null) {
        ValueSet.ConceptReferenceComponent cc = getConceptReference(vs, "urn:ietf:bcp:47", code);
        if (cc != null) {
          disp = cc.getDisplay();
        }
      }
      if (disp == null) {
        disp = getLangDesc(code, null);
      }

      for (String code2 : allLangs()) {
        String disp2 = null;
        if (langDisplays.containsKey(code)) {
          disp2 = langDisplays.get(code).get(code2);
        }
        if (disp2 == null && vs != null) {
          ValueSet.ConceptReferenceComponent cc = getConceptReference(vs, "urn:ietf:bcp:47", code);
          ValueSet.ConceptReferenceDesignationComponent dd = null;
          for (ValueSet.ConceptReferenceDesignationComponent t : cc.getDesignationList()) {
            if (code2.equals(t.getLanguage())) {
              dd = t;
            }
          }
          if (dd != null) {
            disp2 = dd.getValue();
          }
        }
        if (code2.equals(code)) {
          JsonObject lu = null;
          for (JsonObject t : langs.asJsonObjects()) {
            if (code2.equals(t.asString("code"))) {
              lu = t;
            }
          }
          lu.add("display", disp2);
        }
        JsonObject lu = null;
        for (JsonObject t : langs.asJsonObjects()) {
          if (code2.equals(t.asString("code"))) {
            lu = t;
          }
        }
        if (disp2 != null) {
          lu.add("display-"+code, disp2);
        }
      }
    }

    json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(data, true);
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "languages.json"));
  }

  public ValueSet.ConceptReferenceComponent getConceptReference(ValueSet vs, String system, String code) {
    for (ValueSet.ConceptSetComponent inc : vs.getCompose().getIncludeList()) {
      if (system.equals(inc.getSystem())) {
        for (ValueSet.ConceptReferenceComponent cc : inc.getConceptList()) {
          if (cc.getCode().equals(code)) {
            return cc;
          }
        }
      }
    }
    return null;
  }


  private String generateVersionSummary(String v, String n) throws IOException {

    String ver = VersionUtilities.versionFromCode(v);

    XhtmlNode div = new XhtmlNode(NodeType.Element, "div");
    div.h4().tx("Summary: "+n+" resources in "+v.toUpperCase());
    XhtmlNode tbl = null;
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (n.equals(r.fhirType())) {
          if (r.getOtherVersions().get(ver+"-"+n) != null && !r.getOtherVersions().get(ver+"-"+n).log.isEmpty()) {
            if (tbl == null) {
              tbl = div.table("grid");
              XhtmlNode tr = tbl.tr();
              tr.th().tx("Resource");
              tr.th().tx("Action");
              tr.th().tx("Notes");
            }
            XhtmlNode tr = tbl.tr();

            tr.td().ah(n+"-"+r.getId()+".html").tx(r.getId());
            FetchedResource.AlternativeVersionResource vv = r.getOtherVersions().get(ver+"-"+n);
            if (vv == null) {
              tr.td().tx("Unchanged");
              tr.td().tx("");
            } else {
              if (vv.getResource() == null) {
                tr.td().tx("Removed");
              } else if (vv.getLog().isEmpty()) {
                tr.td().tx("Unchanged");
              } else {
                tr.td().tx("Changed");
              }
              XhtmlNode ul = tr.td().ul();
              for (ProfileVersionAdaptor.ConversionMessage msg : vv.getLog()) {
                switch (msg.getStatus()) {
                  case ERROR:
                    ul.li().span().style("padding: 4px; color: maroon").tx(msg.getMessage());
                    break;
                  case NOTE:
                    //                ul.li().span().style("padding: 4px; background-color: #fadbcf").tx(msg.getMessage());
                    break;
                  case WARNING:
                  default:
                    ul.li().tx(msg.getMessage());
                }
              }
            }
          }
        }
      }
    }
    Set<String> ids = pf.otherVersionAddedResources.get(ver+"-"+n);
    if (ids != null) {
      for (String id : ids) {
        if (tbl == null) {
          tbl = div.table("grid");
          XhtmlNode tr = tbl.tr();
          tr.th().tx("Resource");
          tr.th().tx("Action");
          tr.th().tx("Notes");
        }
        XhtmlNode tr = tbl.tr();
        tr.td().tx(id);
        tr.td().tx("Added");
        tr.td().tx("Not present in "+v);
      }
    }

    if (tbl == null) {
      div.tx("No resources found");
    }
    return new XhtmlComposer(false, true).compose(div.getChildNodes());
  }

  private void cleanOutput(String folder) throws IOException {
    for (File f : ManagedFileAccess.file(folder).listFiles()) {
      cleanOutputFile(f);
    }
  }


  public void cleanOutputFile(File f) {
    // Lloyd: this was changed from getPath to getCanonicalPath, but
    // Grahame: changed it back because this was achange that broke everything, and with no reason provided
    if (!isValidFile(f.getPath())) {
      if (!f.isDirectory()) {
        f.delete();
      }
    }
  }

  void templateBeforeGenerate() throws IOException, FHIRException {
    renderImageSources();
    if (pf.template != null) {
      logMessage("Run Template");
      TimeTracker.Session tts = pf.tt.start("template");
      List<String> newFileList = new ArrayList<String>();
      checkOutcomes(pf.template.beforeGenerateEvent(pf.context, pf.publishedIg, pf.tempDir, pf.otherFilesRun, newFileList, allLangs()));
      // the fetched paths are canonical, and tempDir may not be (a symlink, or an 8.3 short name on Windows)
      String canonicalTempDir = new File(this.pf.tempDir).getCanonicalPath();
      for (String newFile: newFileList) {
        if (!newFile.isEmpty()) {
          try {
            String fn = Utilities.path(this.pf.repoRoot, newFile);
            if (isPublisherOutput(fn)) {
              // the template says it made a file the publisher made (e.g. the svgs rendered from path-image-source,
              // which older templates list because they used to render them): it's an output, not a source page
              continue;
            }
            FetchedFile f = this.pf.fetcher.fetch(fn);
            String dir = FileUtilities.getDirectoryForFile(f.getPath());
            String relative = canonicalTempDir.length() > dir.length() ? "" : dir.substring(canonicalTempDir.length());
            if (relative.length() > 0)
              relative = relative.substring(1);
            f.setRelativePath(f.getPath().substring( FileUtilities.getDirectoryForFile(f.getPath()).length()+1));
            PreProcessInfo ppinfo = new PreProcessInfo(null, relative);
            loadPrePage(f, ppinfo);
          } catch (Exception e) {
            throw new FHIRException(e.getMessage());
          }
        }
      }
      pf.igPages.clear();
      if (pf.publishedIg.getDefinition().hasPage()) {
        loadIgPages(pf.publishedIg.getDefinition().getPage(), pf.igPages);
      }
      tts.end();
      logDebugMessage(LogCategory.PROGRESS, "Template Done");
    }
    cleanUpExtensions(pf.publishedIg);
  }


  /** whether the publisher has already generated this file in this run (allOutputs holds lower case paths) */
  private boolean isPublisherOutput(String path) throws IOException {
    return pf.allOutputs.contains(path.toLowerCase()) || pf.allOutputs.contains(new File(path).getCanonicalPath().toLowerCase());
  }

  /**
   * The diagram sources in the path-image-source folders, rendered to svg in _includes, where the template used to put
   * them (see ImageSourceRenderer). Before the template runs, as the template's script used to do it then
   */
  private void renderImageSources() throws IOException {
    if (pf.imageSourceDirs.isEmpty()) {
      return;
    }
    logMessage("Render Image Sources");
    List<ImageSourceRenderer.ImageIssue> issues = new ArrayList<>();
    List<ImageSourceRenderer.RenderedImage> images = new ImageSourceRenderer().render(pf.imageSourceDirs, issues);
    Map<String, ImageSourceRenderer.RenderedImage> done = new HashMap<>();
    for (ImageSourceRenderer.RenderedImage image : images) {
      ImageSourceRenderer.RenderedImage prior = done.get(image.getName().toLowerCase());
      if (prior != null) {
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, imageSourcePath(image.getSource()),
            "The image "+image.getName()+" is produced by "+imageSourcePath(prior.getSource())+" as well, so this one has been ignored", ValidationMessage.IssueSeverity.WARNING));
      } else {
        done.put(image.getName().toLowerCase(), image);
        checkMakeFile(image.getContent(), Utilities.path(pf.tempDir, "_includes", image.getName()), pf.otherFilesRun);
      }
    }
    for (ImageSourceRenderer.ImageIssue issue : issues) {
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.INVALID, issue.getLine(), 0, imageSourcePath(issue.getSource()),
          issue.getMessage(), ValidationMessage.IssueSeverity.ERROR));
    }
    logDebugMessage(LogCategory.PROGRESS, "Rendered "+done.size()+" images");
  }

  private String imageSourcePath(File source) {
    String s = FileUtilities.getRelativePath(pf.rootDir, source.getAbsolutePath());
    return Utilities.noString(s) ? source.getName() : s;
  }

  private void genBasePages() throws IOException, Exception {
    String json;
    if (pf.publishedIg.getDefinition().hasPage()) {
      JsonObject pages = new JsonObject();
      addPageData(pages, pf.publishedIg.getDefinition().getPage(), "0", "", new HashMap<>());
      JsonProperty priorEntry = null;
      for (JsonProperty entry: pages.getProperties()) {
        if (priorEntry!=null) {
          String priorPageUrl = priorEntry.getName();
          String currentPageUrl = entry.getName();
          JsonObject priorPageData = (JsonObject) priorEntry.getValue();
          JsonObject currentPageData = (JsonObject) entry.getValue();
          priorPageData.add("next", currentPageUrl);
          currentPageData.add("previous", priorPageUrl);
        }
        priorEntry = entry;
      }
      json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(pages, true);
      FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "pages.json"));

      createToc();
      if (pf.htmlTemplate != null || pf.mdTemplate != null) {
        applyPageTemplate(pf.htmlTemplate, pf.mdTemplate, pf.publishedIg.getDefinition().getPage());
      }
    }
  }


  private void addPageData(JsonObject pages, ImplementationGuide.ImplementationGuideDefinitionPageComponent page, String label, String breadcrumb, Map<String, String> breadcrumbs) throws FHIRException, IOException {
    if (!page.hasName()) {
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.REQUIRED, "Base IG resource", "The page \""+page.getTitle()+"\" is missing a name/source element", ValidationMessage.IssueSeverity.ERROR));
    } else {
      addPageData(pages, page, page.getName(), page.getTitle(), label, breadcrumb, breadcrumbs);
    }
  }


  /**
   * Page content can use {{root-path}} to refer to files at the root of the IG output (package.tgz, full-ig.zip,
   * comparisons etc.) without caring whether the page ends up in a language folder or not
   */
  private static final String ROOT_PATH_LANG = "{% assign root-path = '../' %}";
  private static final String ROOT_PATH_ROOT = "{% assign root-path = '' %}";

  private void applyPageTemplate(String htmlTemplate, String mdTemplate, ImplementationGuide.ImplementationGuideDefinitionPageComponent page) throws Exception {
    String p = page.getName();
    String sourceName = null;
    String template = null;
    if (htmlTemplate != null && page.getGeneration() == ImplementationGuide.GuidePageGeneration.HTML  && !pf.relativeNames.keySet().contains(p) && p != null && p.endsWith(".html")) {
      sourceName = p.substring(0, p.indexOf(".html")) + ".xml";
      template = htmlTemplate;
    } else if (mdTemplate != null && page.getGeneration() == ImplementationGuide.GuidePageGeneration.MARKDOWN  && !pf.relativeNames.keySet().contains(p) && p != null && p.endsWith(".html")) {
      sourceName = p.substring(0, p.indexOf(".html")) + ".md";
      template = mdTemplate;
    }
    if (sourceName!=null) {
      String sourcePath = Utilities.path("_includes", sourceName);
      if (!pf.relativeNames.keySet().contains(sourcePath) && !sourceName.equals("toc.xml")) {
        throw new Exception("Template based HTML file " + p + " is missing source file " + sourceName);
      }
      FetchedFile f = this.pf.relativeNames.get(sourcePath);
      if (isNewML()) {
        String targetPath = Utilities.path(this.pf.tempDir, p);
        if (f==null) { // toc.xml
          checkMakeFile(makeLangRedirect(p), targetPath, this.pf.otherFilesRun);
        } else {
          checkMakeFile(makeLangRedirect(p), targetPath, f.getOutputNames());
        }
        for (String l : allLangs()) {
          String s = "---\r\n---\r\n" + ROOT_PATH_LANG + "{% include " + template + " lang='" + l + "' %}";
          targetPath = Utilities.path(this.pf.tempDir, l, p);
          FileUtilities.stringToFile(s, targetPath);
          if (f==null) { // toc.xml
            checkMakeFile(s.getBytes(), targetPath, this.pf.otherFilesRun);
          } else {
            checkMakeFile(s.getBytes(), targetPath, f.getOutputNames());
          }
        }
      } else {
        String s = "---\r\n---\r\n" + ROOT_PATH_ROOT + "{% include " + template + " %}";
        String targetPath = Utilities.path(this.pf.tempDir, p);
        FileUtilities.stringToFile(s, targetPath);
        if (f==null) { // toc.xml
          checkMakeFile(s.getBytes(), targetPath, this.pf.otherFilesRun);
        } else {
          checkMakeFile(s.getBytes(), targetPath, f.getOutputNames());
        }
      }
    }

    for (ImplementationGuide.ImplementationGuideDefinitionPageComponent childPage : page.getPageList()) {
      applyPageTemplate(htmlTemplate, mdTemplate, childPage);
    }
  }


  private void createToc() throws IOException, FHIRException {
    createToc(null, null, null);
  }

  private void createToc(ImplementationGuide.ImplementationGuideDefinitionPageComponent insertPage, String insertAfterName, String insertOffset) throws IOException, FHIRException {
    String s = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><div style=\"col-12\"><table style=\"border:0px;font-size:11px;font-family:verdana;vertical-align:top;\" cellpadding=\"0\" border=\"0\" cellspacing=\"0\"><tbody>";
    s = s + createTocPage(pf.publishedIg.getDefinition().getPage(), insertPage, insertAfterName, insertOffset, null, "", "0", false, "", 0, null);
    s = s + "</tbody></table></div>";
    FileUtilities.stringToFile(s, Utilities.path(pf.tempDir, "_includes", "toc.xml"));
    if (isNewML()) {
      for (String lang : allLangs()) {
        s = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><div style=\"col-12\"><table style=\"border:0px;font-size:11px;font-family:verdana;vertical-align:top;\" cellpadding=\"0\" border=\"0\" cellspacing=\"0\"><tbody>";
        s = s + createTocPage(pf.publishedIg.getDefinition().getPage(), insertPage, insertAfterName, insertOffset, null, "", "0", false, "", 0, lang);
        s = s + "</tbody></table></div>";
        FileUtilities.stringToFile(s, Utilities.path(pf.tempDir, "_includes", lang, "toc.xml"));
      }
    }
  }

  private String createTocPage(ImplementationGuide.ImplementationGuideDefinitionPageComponent page, ImplementationGuide.ImplementationGuideDefinitionPageComponent insertPage, String insertAfterName, String insertOffset, String currentOffset, String indents, String label, boolean last, String idPrefix, int position, String lang) throws FHIRException {
    // fhir-table-scripts.js finds a row's descendants with row.id.startsWith(parent.id), so each
    // level's segment must be prefix-free. It used to be one character, (char)(position+33), which
    // ran out at 223 entries in a section - every later entry got the same id. A number terminated
    // by '.' is prefix-free at any size (toc0.3. vs toc0.3.12.)
    String id = (Utilities.noString(idPrefix) ? "toc" : idPrefix) + position + ".";
    String s = "<tr style=\"border:0px;padding:0px;vertical-align:top;background-color:inherit;\" id=\"" + Utilities.escapeXml(id) + "\">";
    s = s + "<td style=\"vertical-align:top;text-align:var(--ig-left,left);background-color:inherit;padding:0px 4px 0px 4px;white-space:nowrap;background-image:url(tbl_bck0.png)\" class=\"hierarchy\">";
    s = s + "<img style=\"background-color:inherit\" alt=\"\" class=\"hierarchy\" src=\"tbl_spacer.png\"/>";
    s = s + indents;
    if (!label.equals("0") && !page.hasPage()) {
      if (last)
        s = s + "<img style=\"background-color:inherit\" alt=\"\" class=\"hierarchy\" src=\"tbl_vjoin_end.png\"/>";
      else
        s = s + "<img style=\"background-color:inherit\" alt=\"\" class=\"hierarchy\" src=\"tbl_vjoin.png\"/>";
    }
    // lloyd check
    if (page.hasPage() && !label.equals("0"))
      if (last)
        s = s + "<img onClick=\"tableRowAction(this)\" src=\"tbl_vjoin_end-open.png\" alt=\"\" style=\"background-color: inherit\" class=\"hierarchy\"/>";
      else
        s = s + "<img onClick=\"tableRowAction(this)\" src=\"tbl_vjoin-open.png\" alt=\"\" style=\"background-color: inherit\" class=\"hierarchy\"/>";
    if (page.hasPage())
      s = s + "<img style=\"background-color:inherit\" alt=\"\" class=\"hierarchy\" src=\"icon_page-child.gif\"/>";
    else
      s = s + "<img style=\"background-color:inherit\" alt=\"\" class=\"hierarchy\" src=\"icon_page.gif\"/>";
    if (page.hasName()) {
      s = s + "<a title=\"" + Utilities.escapeXml(page.getTitle()) + "\" href=\"" + (currentOffset!=null ? currentOffset + "/" : "") + page.getName() +"\"> " + label + " " + Utilities.escapeXml(page.getTitle()) + "</a></td></tr>";
    } else {
      s = s + "<a title=\"" + Utilities.escapeXml(page.getTitle()) + "\"> " + label + " " + Utilities.escapeXml(page.getTitle()) + "</a></td></tr>";
    }

    int total = page.getPageList().size();
    int i = 1;
    for (ImplementationGuide.ImplementationGuideDefinitionPageComponent childPage : page.getPageList()) {
      String newIndents = indents;
      if (!label.equals("0")) {
        if (last)
          newIndents = newIndents + "<img style=\"background-color:inherit\" alt=\"\" class=\"hierarchy\" src=\"tbl_blank.png\"/>";
        else
          newIndents = newIndents + "<img style=\"background-color:inherit\" alt=\"\" class=\"hierarchy\" src=\"tbl_vline.png\"/>";
      }
      if (insertAfterName!=null && childPage.getName().equals(insertAfterName)) {
        total++;
      }

      s = s + createTocPage(childPage, insertPage, insertAfterName, insertOffset, currentOffset, newIndents, (label.equals("0") ? "" : label+".") + Integer.toString(i), i==total, id, i, lang);
      i++;
      if (insertAfterName!=null && childPage.getName().equals(insertAfterName)) {
        s = s + createTocPage(insertPage, null, null, "", insertOffset, newIndents, (label.equals("0") ? "" : label+".") + Integer.toString(i), i==total, id, i, lang);
        i++;
      }
    }
    return s;
  }


  private byte[] makeLangRedirect(String p) {
    StringBuilder b  = new StringBuilder();
    b.append("<html lang=\"en\"><title>Redirect File</title><body>\r\n");
    b.append("<!--ReleaseHeader--><p id=\"publish-box\">Publish Box goes here</p><!--EndReleaseHeader-->\r\n");
    b.append("<script type=\"text/javascript\">\r\n");
    b.append("// "+ HierarchicalTableGenerator.uuid+"\r\n");
    b.append("langs=[");
    boolean first = true;
    for (String l : allLangs()) {
      if (!first)
        b.append(",");
      first = false;
      b.append("\""+l+"\"");
    }
    b.append("]\r\n</script>\r\n");
    b.append("<script type=\"text/javascript\" src=\"{{site.data.info.assets}}assets/js/lang-redirects.js\"></script>\r\n"
            + "</body></html>\r\n");
    return ("---\r\n---\r\n"+b.toString()).getBytes(StandardCharsets.UTF_8);
  }

  private String breadCrumbForPage(ImplementationGuide.ImplementationGuideDefinitionPageComponent page, boolean withLink) throws FHIRException {
    if (withLink) {
      return "<li><a href='" + page.getName() + "'><b>" + Utilities.escapeXml(page.getTitle()) + "</b></a></li>";
    } else {
      return "<li><b>" + Utilities.escapeXml(page.getTitle()) + "</b></li>";
    }
  }

  private Map<String, String> getLangTitles(StringType titleElement, String description) {
    Map<String, String> map = new HashMap<String, String>();
    for (String l : allLangs()) {
      String title = pf.langUtils.getTranslationOrBase(titleElement, l);
      if (!description.isEmpty()) {
        title += " - " + pf.langUtils.getTranslationOrBase(new StringType(description), l);
      }
      map.put(l, title);
    }
    return map;
  }

  private void addPageData(JsonObject pages, ImplementationGuide.ImplementationGuideDefinitionPageComponent page, String source, String title, String label, String breadcrumb, Map<String, String> breadcrumbs) throws FHIRException, IOException {
    FetchedResource r = pf.resources.get(source);
    if (r==null) {
      String fmm = ExtensionUtilities.readStringExtension(page, ExtensionDefinitions.EXT_FMM_LEVEL);
      String status = ExtensionUtilities.readStringExtension(page, ExtensionDefinitions.EXT_STANDARDS_STATUS);
      String normVersion = ExtensionUtilities.readStringExtension(page, ExtensionDefinitions.EXT_NORMATIVE_VERSION);
      addPageDataRow(pages, source, title, getLangTitles(page.getTitleElement(), ""), label + (page.hasPage() ? ".0" : ""), fmm, status, normVersion, breadcrumb + breadCrumbForPage(page, false), addToBreadcrumbs(breadcrumbs, page, false), null, null, null, page);
    } else {
      Map<String, String> vars = makeVars(r);
      String outputName = determineOutputName(pf.igpkp.getProperty(r, "base"), r, vars, null, "");
      addPageDataRow(pages, outputName, title, getLangTitles(page.getTitleElement(), ""), label, breadcrumb + breadCrumbForPage(page, false), addToBreadcrumbs(breadcrumbs, page, false), r.getStatedExamples(), r.getFoundTestPlans(), r.getFoundTestScripts(), page);
      //      addPageDataRow(pages, source, title, label, breadcrumb + breadCrumbForPage(page, false), r.getStatedExamples());
      for (String templateName: pf.extraTemplateList) {
        if (r.getConfig() !=null && r.getConfig().get("template-"+templateName)!=null && !r.getConfig().get("template-"+templateName).asString().isEmpty()) {
          if (templateName.equals("format")) {
            String templateDesc = pf.extraTemplates.get(templateName);
            for (String format: pf.template.getFormats()) {
              String formatTemplateDesc = templateDesc.replace("FMT", format.toUpperCase());
              if (wantGen(r, format)) {
                outputName = determineOutputName(pf.igpkp.getProperty(r, "format"), r, vars, format, "");

                addPageDataRow(pages, outputName, page.getTitle() + " - " + formatTemplateDesc, getLangTitles(page.getTitleElement(), formatTemplateDesc), label, breadcrumb + breadCrumbForPage(page, false), addToBreadcrumbs(breadcrumbs, page, false), null, null, null, page);
              }
            }
          } else if (page.hasGeneration() && page.getGeneration().equals(ImplementationGuide.GuidePageGeneration.GENERATED) /*page.getKind().equals(ImplementationGuide.GuidePageKind.RESOURCE) */) {
            boolean showPage = true;
            if (pf.historyTemplates.contains(templateName) && r.getAudits().isEmpty())
              showPage = false;
            if (pf.exampleTemplates.contains(templateName) && r.getStatedExamples().isEmpty())
              showPage = false;
            if (showPage) {
              String templateDesc = pf.extraTemplates.get(templateName);
              outputName = pf.igpkp.getProperty(r, templateName);
              if (outputName==null)
                throw new FHIRException("Error in publisher template.  Unable to find file-path property " + templateName + " for resource type " + r.fhirType() + " when property template-" + templateName + " is defined.");
              outputName = pf.igpkp.doReplacements(outputName, r, vars, "");
              addPageDataRow(pages, outputName, page.getTitle() + " - " + templateDesc, getLangTitles(page.getTitleElement(), ""), label, breadcrumb + breadCrumbForPage(page, false), addToBreadcrumbs(breadcrumbs, page, false), null, null, null, page);
            }
          }
        }
      }
    }

    int i = 1;
    for (ImplementationGuide.ImplementationGuideDefinitionPageComponent childPage : page.getPageList()) {
      addPageData(pages, childPage, (label.equals("0") ? "" : label+".") + Integer.toString(i), breadcrumb + breadCrumbForPage(page, true), addToBreadcrumbs(breadcrumbs, page, true));
      i++;
    }
  }


  private Map<String, String> addToBreadcrumbs(Map<String, String> breadcrumbs, ImplementationGuide.ImplementationGuideDefinitionPageComponent page, boolean withLink) {
    Map<String, String> map = new HashMap<>();
    for (String l : allLangs()) {
      String s = breadcrumbs.containsKey(l) ? breadcrumbs.get(l) : "";
      String t = Utilities.escapeXml(pf.langUtils.getTranslationOrBase(page.getTitleElement(), l)) ;
      if (withLink) {
        map.put(l, s + "<li><a href='" + page.getName() + "'><b>" + t+ "</b></a></li>");
      } else {
        map.put(l, s + "<li><b>" + t + "</b></li>");
      }
    }
    return map;

  }

  private void addPageDataRow(JsonObject pages, String url, String title, Map<String, String> titles, String label, String breadcrumb, Map<String, String> breadcrumbs, Set<FetchedResource> examples, Set<FetchedResource> testplans, Set<FetchedResource> testscripts, ImplementationGuide.ImplementationGuideDefinitionPageComponent page) throws FHIRException, IOException {
    addPageDataRow(pages, url, title, titles, label, null, null, null, breadcrumb, breadcrumbs, examples, testplans, testscripts, page);
  }

  private void addPageDataRow(JsonObject pages, String url, String title, Map<String, String> titles, String label, String fmm, String status, String normVersion, String breadcrumb, Map<String, String> breadcrumbs, Set<FetchedResource> examples, Set<FetchedResource> testplans, Set<FetchedResource> testscripts, ImplementationGuide.ImplementationGuideDefinitionPageComponent page) throws FHIRException, IOException {
    JsonObject jsonPage = new JsonObject();
    registerPageFile(pages, url, jsonPage);
    jsonPage.add("title", title);
    JsonObject jsonTitle = new JsonObject();
    jsonPage.add("titlelang", jsonTitle);
    for (String l : allLangs()) {
      jsonTitle.add(l, titles.get(l));
    }
    jsonPage.add("label", label);
    jsonPage.add("breadcrumb", breadcrumb);
    JsonObject jsonBreadcrumb = new JsonObject();
    jsonPage.add("breadcrumblang", jsonBreadcrumb);
    for (String l : allLangs()) {
      // a page that is also a resource is passed its parent's breadcrumbs, and the root page's parent
      // breadcrumbs are empty (no entry for any language) - that's the case when the IG resource
      // itself is rendered as index.html
      String tBreadcrumb = breadcrumbs.containsKey(l) ? breadcrumbs.get(l) : "";
      // the title is raw here (titlelang is data, and the templates escape it themselves), but a
      // breadcrumb is pre-rendered html - an & or < in a title made the page malformed XHTML.
      // breadCrumbForPage and addToBreadcrumbs escape for the same reason
      if (tBreadcrumb.isEmpty() || tBreadcrumb.endsWith("</a></li>")) {
        tBreadcrumb += "<li><b>" + Utilities.escapeXml(titles.get(l)) + "</b></li>";
      }
      jsonBreadcrumb.add(l, tBreadcrumb);
    }
    if (fmm != null)
      jsonPage.add("fmm", fmm);
    if (status != null) {
      jsonPage.add("status", status);
      if (normVersion != null)
        jsonPage.add("normativeVersion", normVersion);
    }
    if (fmm != null || status != null) {
      String statusClass = StatusRenderer.getColor("Active", status, fmm);
      jsonPage.add("statusclass", statusClass);
    }

    String baseUrl = url;

    if (baseUrl.indexOf(".html") > 0) {
      baseUrl = baseUrl.substring(0, baseUrl.indexOf(".html"));
    }

    for (String pagesDir: pf.pagesDirs) {
      String contentFile = pagesDir + File.separator + "_includes" + File.separator + baseUrl + "-intro.xml";
      if (ManagedFileAccess.file(contentFile).exists()) {
        registerSubPageFile(jsonPage, url, "intro", baseUrl+"-intro.xml");
        registerSubPageFile(jsonPage, url, "intro-type", "xml");
      } else {
        contentFile = pagesDir + File.separator + "_includes" + File.separator + baseUrl + "-intro.md";
        if (ManagedFileAccess.file(contentFile).exists()) {
          registerSubPageFile(jsonPage, url, "intro", baseUrl+"-intro.md");
          registerSubPageFile(jsonPage, url, "intro-type", "md");
        }
      }

      contentFile = pagesDir + File.separator + "_includes" + File.separator + baseUrl + "-notes.xml";
      if (ManagedFileAccess.file(contentFile).exists()) {
        registerSubPageFile(jsonPage, url, "notes", baseUrl+"-notes.xml");
        registerSubPageFile(jsonPage, url, "notes-type", "xml");
      } else {
        contentFile = pagesDir + File.separator + "_includes" + File.separator + baseUrl + "-notes.md";
        if (ManagedFileAccess.file(contentFile).exists()) {
          registerSubPageFile(jsonPage, url, "notes", baseUrl+"-notes.md");
          registerSubPageFile(jsonPage, url, "notes-type", "md");
        }
      }
    }

    for (String prePagesDir: pf.prePagesDirs) {
      PreProcessInfo ppinfo = pf.preProcessInfo.get(prePagesDir);
      String baseFile = prePagesDir + File.separator;
      if (ppinfo.getRelativePath().equals("")) {
        baseFile = baseFile + "_includes" + File.separator;
      } else if (!ppinfo.getRelativePath().equals("_includes")) {
        continue;
      }
      baseFile = baseFile + baseUrl;
      String contentFile = baseFile + "-intro.xml";
      if (ManagedFileAccess.file(contentFile).exists()) {
        registerSubPageFile(jsonPage, url, "intro", baseUrl+"-intro.xml");
        registerSubPageFile(jsonPage, url, "intro-type", "xml");
      } else {
        contentFile = baseFile + "-intro.md";
        if (ManagedFileAccess.file(contentFile).exists()) {
          registerSubPageFile(jsonPage, url, "intro", baseUrl+"-intro.md");
          registerSubPageFile(jsonPage, url, "intro-type", "md");
        }
      }

      contentFile = baseFile + "-notes.xml";
      if (ManagedFileAccess.file(contentFile).exists()) {
        registerSubPageFile(jsonPage, url, "notes", baseUrl+"-notes.xml");
        registerSubPageFile(jsonPage, url, "notes-type", "xml");
      } else {
        contentFile = baseFile + "-notes.md";
        if (ManagedFileAccess.file(contentFile).exists()) {
          registerSubPageFile(jsonPage, url, "notes", baseUrl+"-notes.md");
          registerSubPageFile(jsonPage, url, "notes-type", "md");
        }
      }
    }

    if (examples != null) {
      JsonArray exampleArray = new JsonArray();
      jsonPage.add("examples", exampleArray);

      TreeSet<ImplementationGuide.ImplementationGuideDefinitionPageComponent> examplePages = new TreeSet<ImplementationGuide.ImplementationGuideDefinitionPageComponent>(new ImplementationGuideDefinitionPageComponentComparator());
      for (FetchedResource exampleResource: examples) {
        ImplementationGuide.ImplementationGuideDefinitionPageComponent page2 = pageForFetchedResource(exampleResource);
        if (page2!=null)
          examplePages.add(page2);
        // else
        //   throw new Error("Unable to find page for resource "+ exampleResource.getId());
      }
      for (ImplementationGuide.ImplementationGuideDefinitionPageComponent examplePage : examplePages) {
        JsonObject exampleItem = new JsonObject();
        exampleArray.add(exampleItem);
        exampleItem.add("url", examplePage.getName());
        exampleItem.add("title", examplePage.getTitle());

        jsonTitle = new JsonObject();
        exampleItem.add("titlelang", jsonTitle);
        for (String l : allLangs()) {
          jsonTitle.add(l, pf.rcLangs.get(l).getTranslated(examplePage.getTitleElement()));
        }
      }
    }

    if (testplans != null) {
      JsonArray testplanArray = new JsonArray();
      jsonPage.add("testplans", testplanArray);

      TreeSet<ImplementationGuide.ImplementationGuideDefinitionPageComponent> testplanPages = new TreeSet<ImplementationGuide.ImplementationGuideDefinitionPageComponent>(new ImplementationGuideDefinitionPageComponentComparator());
      for (FetchedResource testplanResource: testplans) {
        ImplementationGuide.ImplementationGuideDefinitionPageComponent page2 = pageForFetchedResource(testplanResource);
        if (page2!=null)
          testplanPages.add(page2);
      }
      for (ImplementationGuide.ImplementationGuideDefinitionPageComponent testplanPage : testplanPages) {
        JsonObject testplanItem = new JsonObject();
        testplanArray.add(testplanItem);
        testplanItem.add("url", testplanPage.getName());
        testplanItem.add("title", testplanPage.getTitle());
      }
    }

    if (testscripts != null) {
      JsonArray testscriptArray = new JsonArray();
      jsonPage.add("testscripts", testscriptArray);

      TreeSet<ImplementationGuide.ImplementationGuideDefinitionPageComponent> testscriptPages = new TreeSet<ImplementationGuide.ImplementationGuideDefinitionPageComponent>(new ImplementationGuideDefinitionPageComponentComparator());
      for (FetchedResource testscriptResource: testscripts) {
        ImplementationGuide.ImplementationGuideDefinitionPageComponent page2 = pageForFetchedResource(testscriptResource);
        if (page2!=null)
          testscriptPages.add(page2);
      }
      for (ImplementationGuide.ImplementationGuideDefinitionPageComponent testscriptPage : testscriptPages) {
        JsonObject testscriptItem = new JsonObject();
        testscriptArray.add(testscriptItem);
        testscriptItem.add("url", testscriptPage.getName());
        testscriptItem.add("title", testscriptPage.getTitle());
      }
    }

    if (isNewML()) {
      String p = page.getName();
      String sourceName = null;
      if (pf.htmlTemplate != null && page.getGeneration() == ImplementationGuide.GuidePageGeneration.HTML  && !pf.relativeNames.keySet().contains(p) && p != null && p.endsWith(".html")) {
        sourceName = p.substring(0, p.indexOf(".html")) + ".xml";
      } else if (pf.mdTemplate != null && page.getGeneration() == ImplementationGuide.GuidePageGeneration.MARKDOWN  && !pf.relativeNames.keySet().contains(p) && p != null && p.endsWith(".html")) {
        sourceName = p.substring(0, p.indexOf(".html")) + ".md";
      }
      if (sourceName!=null) {
        String sourcePath = Utilities.path("_includes", sourceName);
        FetchedFile f = this.pf.relativeNames.get(sourcePath);
        if (f != null) {
          for (String l : allLangs()) {
            jsonPage.forceObject("translated").add(l, this.pf.defaultTranslationLang.equals(l) || f.getTranslated(l));
          }
        }
      }
    }
  }

  private void registerSubPageFile(JsonObject jsonPage, String url, String name, String value) {
    if (jsonPage.has(name) && !value.equals(jsonPage.asString("name"))) {
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.REQUIRED, "ToC", "Attempt to register a page file '"+name+"' more than once for the page "+url+". New Value '"+value+"', existing value '"+jsonPage.asString(name)+"'",
              ValidationMessage.IssueSeverity.ERROR).setRuleDate("2022-12-01"));
    }
    jsonPage.set(name, value);
  }

  private void registerPageFile(JsonObject pages, String url, JsonObject jsonPage) {
    if (pages.has(url)) {
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.REQUIRED, "ToC", "The ToC contains the page "+url+" more than once", ValidationMessage.IssueSeverity.ERROR).setRuleDate("2022-12-01"));
    }
    pages.set(url, jsonPage);
  }


  private void templateBeforeJekyll() throws IOException, FHIRException {
    if (pf.template != null) {
      TimeTracker.Session tts = pf.tt.start("template");
      List<String> newFileList = new ArrayList<String>();
      checkOutcomes(pf.template.beforeJekyllEvent(pf.context, pf.publishedIg, newFileList));
      tts.end();
    }
  }


  private void fixSearchForm() throws IOException {

    String sfn = Utilities.path(pf.tempDir, "searchform.html");
    if (ManagedFileAccess.file(sfn).exists() ) {
      String sf = FileUtilities.fileToString(sfn);
      sf = sf.replace("{{title}}", pf.publishedIg.present());
      sf = sf.replace("{{url}}", targetUrl());
      FileUtilities.stringToFile(sf, sfn);
    }
  }

  boolean runTool() throws Exception {
    if (settings.isSimplifierMode()) {
      return true;
    }
    if (settings.isGenerationOff()) {
      File out = new File(pf.outputDir).getAbsoluteFile();
      // in watch mode the output folder is in temp: it isn't copied into itself
      FileUtils.copyDirectory(ManagedFileAccess.file(pf.tempDir), out, f -> !f.getAbsoluteFile().equals(out));
      return true;
    }
    return runJekyll();
  }

  public class MyFilterHandler extends OutputStream {

    private byte[] buffer;
    private int length;
    private boolean observedToSucceed = false;

    public MyFilterHandler() {
      buffer = new byte[256];
    }

    public String getBufferString() {
      return new String(this.buffer, 0, length);
    }

    private boolean passJekyllFilter(String s) {
      if (Utilities.noString(s)) {
        return false;
      }
      if (s.contains("Source:")) {
        return true;
      }
      if (s.contains("Liquid Exception:")) {
        return true;
      }
      if (s.contains("Destination:")) {
        return false;
      }
      if (s.contains("Configuration")) {
        return false;
      }
      if (s.contains("Incremental build:")) {
        return false;
      }
      if (s.contains("Auto-regeneration:")) {
        return false;
      }
      if (s.contains("done in")) {
        observedToSucceed = true;
      }
      return true;
    }

    @Override
    public void write(int b) throws IOException {
      buffer[length] = (byte) b;
      length++;
      if (b == 10) { // eoln
        String s = new String(buffer, 0, length);
        if (passJekyllFilter(s)) {
          log("Jekyll: "+s.trim());
        }
        length = 0;
      }
    }
  }

  private boolean runJekyll() throws IOException, InterruptedException {
    TimeTracker.Session tts = pf.tt.start("jekyll");

    DefaultExecutor exec = new DefaultExecutor();
    exec.setExitValue(0);
    MyFilterHandler pumpHandler = new MyFilterHandler();
    PumpStreamHandler pump = new PumpStreamHandler(pumpHandler, pumpHandler);
    exec.setStreamHandler(pump);
    exec.setWorkingDirectory(new File(pf.tempDir));
    ExecuteWatchdog watchdog = new ExecuteWatchdog(pf.jekyllTimeout);
    exec.setWatchdog(watchdog);

    // jekyll runs over content that comes from the IG and the template, so it must not be able to run ruby from it:
    // * --safe turns off _plugins/ and plugins_dir
    // * in safe mode jekyll still requires anything that is in both plugins and whitelist, and require takes a path as
    //   well as a gem name, so the publisher's own config file, read after the IG's (later files win), empties them
    // * --source on the command line, because _config.yml could otherwise nominate another folder (e.g. /) to publish
    // * a Gemfile in the folder is evaluated (ruby) whether or not jekyll is in safe mode: JEKYLL_NO_BUNDLER_REQUIRE stops that
    // there's no use for a Gemfile where jekyll runs, and bundler evaluates one (it's ruby): refuse rather than rely on the environment
    String[] names = ManagedFileAccess.file(pf.tempDir).list();
    if (names != null) {
      for (String n : names) {
        if (n.equalsIgnoreCase("Gemfile") || n.equalsIgnoreCase("gems.rb")) {
          throw new FHIRException("Jekyll will not be run: there is a "+n+" in "+pf.tempDir+". Remove it from the IG source (or the template) that put it there");
        }
      }
    }
    File ownConfig = ManagedFileAccess.createTempFile("jekyll-publisher-", ".yml");
    ownConfig.deleteOnExit();
    FileUtilities.stringToFile("# written by the IG publisher, and read after the IG's _config.yml so that it wins\nplugins: []\ngems: []\nwhitelist: []\n", ownConfig.getAbsolutePath());
    File igConfig = ManagedFileAccess.file(Utilities.path(pf.tempDir, "_config.yml"));
    String configFiles = igConfig.exists() ? igConfig.getAbsolutePath()+","+ownConfig.getAbsolutePath() : ownConfig.getAbsolutePath();
    Map<String, String> env = new HashMap<>(System.getenv());
    env.put("JEKYLL_NO_BUNDLER_REQUIRE", "true");
    env.remove("BUNDLE_GEMFILE");
    String jekyllArgs = "build --safe --source \""+pf.tempDir+"\" --config \""+configFiles+"\" --destination \""+ pf.outputDir +"\"";
    try {
      log("Run jekyll: "+ settings.jekyllCommand +" "+jekyllArgs+" (in folder "+ pf.tempDir +")");
      if (SystemUtils.IS_OS_WINDOWS) {
        log("Due to a known issue, Jekyll errors are lost between Java and Ruby in windows systems.");
        log("If the build process hangs at this point, you have to go to a");
        log("command prompt, and then run these commands:");
        log("");
        log("cd "+ pf.tempDir);
        log("set JEKYLL_NO_BUNDLER_REQUIRE=true");
        log("set NoDefaultCurrentDirectoryInExePath=1");
        log(settings.jekyllCommand +" "+jekyllArgs);
        log("");
        log("and then investigate why Jekyll has failed");
      }
      log("Troubleshooting Note: usual cases for Jekyll to fail are:");
      log("* A failure to produce a fragment that is already logged in the output above");
      log("* A reference to a manually edited file that hasn't been provided");
      if (SystemUtils.IS_OS_WINDOWS) {
        final String enclosedOutputDir = "\"" + pf.outputDir + "\"";
        final CommandLine commandLine = new CommandLine("cmd")
                .addArgument( "/C")
                .addArgument(settings.jekyllCommand)
                .addArgument("build")
                .addArgument("--safe")
                .addArgument("--source")
                .addArgument("\"" + pf.tempDir + "\"")
                .addArgument("--config")
                .addArgument("\"" + configFiles + "\"")
                .addArgument("--destination")
                .addArgument(enclosedOutputDir);
        exec.execute(commandLine, PublisherUtils.noCurrentFolderLookup(env));
      } else if (FhirSettings.hasRubyPath()) {
        Map<String, String> vars = new HashMap<>(env);
        String path = FhirSettings.getRubyPath()+":"+env.get("PATH");
        vars.put("PATH", path);
        if (FhirSettings.getGemPath() != null) {
          vars.put("GEM_PATH", FhirSettings.getGemPath());
        }
        // bash is only here so that jekyll is found on the PATH set above. The arguments go to bash separately - "$0" is
        // the command and "$@" the rest - never as part of the script, because the shell would read anything in them:
        // the IG chooses the folders (path-temp, path-output), so a folder name like temp/$(...) would run a command
        CommandLine commandLine = new CommandLine("bash").addArgument("-c").addArgument("exec \"$0\" \"$@\"", false)
            .addArgument(settings.jekyllCommand, false)
            .addArgument("build", false)
            .addArgument("--safe", false)
            .addArgument("--source", false)
            .addArgument(pf.tempDir, false)
            .addArgument("--config", false)
            .addArgument(configFiles, false)
            .addArgument("--destination", false)
            .addArgument(pf.outputDir, false);
        exec.execute(commandLine, vars);
      } else {
        final String enclosedOutputDir = "\"" + pf.outputDir + "\"";
        final CommandLine commandLine = new CommandLine(settings.jekyllCommand)
                .addArgument("build")
                .addArgument("--safe")
                .addArgument("--source")
                .addArgument("\"" + pf.tempDir + "\"")
                .addArgument("--config")
                .addArgument("\"" + configFiles + "\"")
                .addArgument("--destination")
                .addArgument(enclosedOutputDir);
        exec.execute(commandLine, env);
      }
      tts.end();
    } catch (IOException ioex) {
      tts.end();
      if (pumpHandler.observedToSucceed) {
        if (watchdog.killedProcess()) {
          log("Jekyll timeout exceeded: " + Long.toString(pf.jekyllTimeout /1000) + " seconds");
        }
        log("Jekyll claimed to succeed, but returned an error. Proceeding anyway");
        jekyllReturnedError = true;
        if (pageRebuild != null) {
          pageRebuild.notReusable("Jekyll returned an error");
        }
      } else {
        log("Jekyll has failed. Complete output from running Jekyll: " + pumpHandler.getBufferString());
        if (watchdog.killedProcess()) {
          log("Jekyll timeout exceeded: " + Long.toString(pf.jekyllTimeout /1000) + " seconds");
        } else {
          log("Note: Check that Jekyll is installed correctly");
        }
        throw ioex;
      }
    }
    return true;
  }

  private void dumpVars() {
    log("---- Props -------------");
    Properties properties = System.getProperties();
    properties.forEach((k, v) -> log((String) k + ": "+ v));
    log("---- Vars -------------");
    System.getenv().forEach((k, v) -> {
      log(k + ":" + v);
    });
    log("-----------------------");
  }


  private void addFileToNpm(NPMPackageGenerator.Category other, String name, byte[] cnt) throws IOException {
    if (pf.rapido != null) {
      pf.rapido.recordNpm(other.name(), null, name, cnt);
    }
    pf.npm.addFile(other, name, cnt);
    for (NPMPackageGenerator vnpm : pf.vnpms.values()) {
      vnpm.addFile(other, name, cnt);
    }
  }

  private void addFileToNpm(String other, String name, byte[] cnt) throws IOException {
    if (pf.rapido != null) {
      pf.rapido.recordNpm(null, other, name, cnt);
    }
    pf.npm.addFile(other, name, cnt);
    for (NPMPackageGenerator vnpm : pf.vnpms.values()) {
      vnpm.addFile(other, name, cnt);
    }
  }

  private File makeSpecFile() throws Exception {
    SpecMapManager map = new SpecMapManager(pf.npmName, pf.npmName +"#"+ pf.version, pf.version, Constants.VERSION, Integer.toString(ToolsVersion.TOOLS_VERSION), pf.getExecTime(), pf.igpkp.getCanonical());
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        String u = this.pf.igpkp.getCanonical()+r.getUrlTail();
        String u2 = this.pf.altCanonical == null ? "" : this.pf.altCanonical +r.getUrlTail();
        String u3 = this.pf.altCanonical == null ? "" : this.pf.altCanonical +"/"+r.getId();
        if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
          String uc = ((CanonicalResource) r.getResource()).getUrl();
          if (uc != null && !(u.equals(uc) || u2.equals(uc) || u3.equals(uc)) && !isListedURLExemption(uc) && !isExampleResource((CanonicalResource) r.getResource()) && this.pf.adHocTmpDir == null) {
            f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, f.getName(), "URL Mismatch "+u+" vs "+uc, ValidationMessage.IssueSeverity.ERROR));
            r.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.BUSINESSRULE, f.getName(), "URL Mismatch "+u+" vs "+uc, ValidationMessage.IssueSeverity.ERROR));
          }
          if (uc != null && !u.equals(uc)) {
            map.path(uc, this.pf.igpkp.getLinkFor(r, true));
          }
          String v = ((CanonicalResource) r.getResource()).getVersion();
          if (v != null) {
            map.path(uc + "|" + v, this.pf.igpkp.getLinkFor(r, true));
          }
        }
        map.path(u, this.pf.igpkp.getLinkFor(r, true));
      }
    }
    for (String s : ManagedFileAccess.file(pf.outputDir).list()) {
      if (s.endsWith(".html")) {
        map.target(s);
      }
    }
    File df = ManagedFileAccess.createTempFile("fhir", "tmp");
    df.deleteOnExit();
    map.save(df.getCanonicalPath());
    return df;
  }

  private void generateZips(File df) throws Exception {
    if (generateExampleZip(FhirFormat.XML)) {
      generateDefinitions(FhirFormat.XML, df.getCanonicalPath());
    }
    if (generateExampleZip(FhirFormat.JSON)) {
      generateDefinitions(FhirFormat.JSON, df.getCanonicalPath());
    }
    if (!pf.excludeTtl && supportsTurtle() && generateExampleZip(FhirFormat.TURTLE)) {
      generateDefinitions(FhirFormat.TURTLE, df.getCanonicalPath());
    }
    generateExpansions();
    generateValidationPack(df.getCanonicalPath());
    // Create an IG-specific named igpack to make is easy to grab the igpacks for multiple igs without the names colliding (Talk to Lloyd before removing this)
    FileUtils.copyFile(ManagedFileAccess.file(Utilities.path(pf.outputDir, "validator.pack")),ManagedFileAccess.file(Utilities.path(pf.outputDir, "validator-" + pf.sourceIg.getId() + ".pack")));
    generateCsvZip();
    generateExcelZip();
    generateSchematronsZip();
  }


  private String makeTempZip(String ext) throws IOException {
    File tmp = ManagedFileAccess.createTempFile("fhir", "zip");
    tmp.deleteOnExit();
    if (generateZipByExtension(tmp.getCanonicalPath(), ext)) {
      return tmp.getCanonicalPath();
    } else {
      return null;
    }
  }

  private boolean generateZipByExtension(String path, String ext) throws IOException {
    Set<String> files = new HashSet<String>();
    for (String s : ManagedFileAccess.file(pf.outputDir).list()) {
      if (s.endsWith(ext)) {
        files.add(s);
      }
    }
    if (files.size() == 0) {
      return false;
    }
    ZipGenerator zip = new ZipGenerator(path);
    for (String fn : files) {
      zip.addFileName(fn, Utilities.path(pf.outputDir, fn), false);
    }
    zip.close();
    return true;
  }

  private boolean generateExampleZip(FhirFormat fmt) throws Exception {
    Set<String> files = new HashSet<String>();
    for (FetchedFile f : pf.fileList) {
      f.start("generateExampleZip");
      try {
        for (FetchedResource r : f.getResources()) {
          if (r.isExample()) {
            String fn = Utilities.path(this.pf.outputDir, r.fhirType()+"-"+r.getId()+"."+fmt.getExtension());
            if (ManagedFileAccess.file(fn).exists()) {
              files.add(fn);
            }
          }
        }
      } finally {
        f.finish("generateExampleZip");
      }
    }
    if (!files.isEmpty()) {
      ZipGenerator zip = new ZipGenerator(Utilities.path(pf.outputDir, "examples."+fmt.getExtension()+".zip"));
      for (String fn : files) {
        zip.addFileName(fn.substring(fn.lastIndexOf(File.separator)+1), fn, false);
      }
      zip.close();
    }

    return !files.isEmpty();
  }


  private boolean supportsTurtle() {
    return !Utilities.existsInList(pf.version, "1.0.2", "1.4.0");
  }


  private void generateExpansions() throws FileNotFoundException, IOException {

    if (pf.savingExpansions) {
      Bundle exp = new Bundle();
      exp.setType(Bundle.BundleType.COLLECTION);
      exp.setId(UUID.randomUUID().toString());
      exp.getMeta().setLastUpdated(pf.getExecTime().getTime());
      for (ValueSet vs : pf.expansions) {
        exp.addEntry().setResource(vs).setFullUrl(vs.getUrl());
      }

      try (FileOutputStream stream = ManagedFileAccess.outStream(Utilities.path(pf.outputDir, "expansions.json"))) {
        new JsonParser(pf.context.getModelContext()).setOutputStyle(OutputStyle.PRETTY).compose(stream, exp);
      }
      try (FileOutputStream stream = ManagedFileAccess.outStream(Utilities.path(pf.outputDir, "expansions.xml"))) {
        new XmlParser(pf.context.getModelContext()).setOutputStyle(OutputStyle.PRETTY).compose(stream, exp);
      }
      ZipGenerator zip = new ZipGenerator(Utilities.path(pf.outputDir, "expansions.json.zip"));
      zip.addFileName("expansions.json", Utilities.path(pf.outputDir, "expansions.json"), false);
      zip.close();
      zip = new ZipGenerator(Utilities.path(pf.outputDir, "expansions.xml.zip"));
      zip.addFileName("expansions.xml", Utilities.path(pf.outputDir, "expansions.xml"), false);
      zip.close();
    }
  }


  private boolean isListedURLExemption(String uc) {
    return pf.listedURLExemptions.contains(uc);
  }

  /**
   * Whether this resource can be written as RDF. The RDF parsers are generated for the base
   * specification only - a resource type registered in the model context comes from one of the
   * incubation packages (fml, tools, testing, api), which have no RDF support and aren't going to
   * get any. Such a resource is left out of definitions.ttl.zip rather than failing the build;
   * the per-resource .ttl still gets written, because that goes through the element model
   */
  private boolean supportsRdf(Resource res) {
    return pf.context.getModelContext().getContextInformation().getHandler(res.fhirType()) == null;
  }

  private void generateDefinitions(FhirFormat fmt, String specFile)  throws Exception {
    // public definitions
    Set<FetchedResource> files = new HashSet<FetchedResource>();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
          files.add(r);
        }
      }
    }
    if (!files.isEmpty()) {
      ZipGenerator zip = new ZipGenerator(Utilities.path(pf.outputDir, "definitions."+fmt.getExtension()+".zip"));
      for (FetchedResource r : files) {
        if (fmt.equals(FhirFormat.TURTLE) && !supportsRdf(r.getResource())) {
          continue;
        }
        ByteArrayOutputStream bs = new ByteArrayOutputStream();
        if (VersionUtilities.isR3Ver(pf.version)) {
          org.hl7.fhir.dstu3.model.Resource r3 = VersionConvertorFactory_30_N.convertResource(r.getResource());
          if (fmt.equals(FhirFormat.JSON)) {
            new org.hl7.fhir.dstu3.formats.JsonParser().compose(bs, r3);
          } else if (fmt.equals(FhirFormat.XML)) {
            new org.hl7.fhir.dstu3.formats.XmlParser().compose(bs, r3);
          } else if (fmt.equals(FhirFormat.TURTLE)) {
            new org.hl7.fhir.dstu3.formats.RdfParser().compose(bs, r3);
          }
        } else if (VersionUtilities.isR4Ver(pf.version)) {
          org.hl7.fhir.r4.model.Resource r4 = VersionConvertorFactory_40_N.convertResource(r.getResource());
          if (fmt.equals(FhirFormat.JSON)) {
            new org.hl7.fhir.r4.formats.JsonParser().compose(bs, r4);
          } else if (fmt.equals(FhirFormat.XML)) {
            new org.hl7.fhir.r4.formats.XmlParser().compose(bs, r4);
          } else if (fmt.equals(FhirFormat.TURTLE)) {
            new org.hl7.fhir.r4.formats.RdfParser().compose(bs, r4);
          }
        } else if (VersionUtilities.isR4BVer(pf.version)) {
          org.hl7.fhir.r4b.model.Resource r4b = VersionConvertorFactory_43_N.convertResource(r.getResource());
          if (fmt.equals(FhirFormat.JSON)) {
            new org.hl7.fhir.r4b.formats.JsonParser().compose(bs, r4b);
          } else if (fmt.equals(FhirFormat.XML)) {
            new org.hl7.fhir.r4b.formats.XmlParser().compose(bs, r4b);
          } else if (fmt.equals(FhirFormat.TURTLE)) {
            new org.hl7.fhir.r4b.formats.RdfParser().compose(bs, r4b);
          }
        } else if (VersionUtilities.isR2BVer(pf.version)) {
          org.hl7.fhir.dstu2016may.model.Resource r14 = VersionConvertorFactory_14_N.convertResource(r.getResource());
          if (fmt.equals(FhirFormat.JSON)) {
            new org.hl7.fhir.dstu2016may.formats.JsonParser().compose(bs, r14);
          } else if (fmt.equals(FhirFormat.XML)) {
            new org.hl7.fhir.dstu2016may.formats.XmlParser().compose(bs, r14);
          } else if (fmt.equals(FhirFormat.TURTLE)) {
            new org.hl7.fhir.dstu2016may.formats.RdfParser().compose(bs, r14);
          }
        } else if (VersionUtilities.isR2Ver(pf.version)) {
          BaseAdvisor_10_50 advisor = new IGR2ConvertorAdvisor5();
          org.hl7.fhir.dstu2.model.Resource r14 = VersionConvertorFactory_10_N.convertResource(r.getResource(), advisor);
          if (fmt.equals(FhirFormat.JSON)) {
            new org.hl7.fhir.dstu2.formats.JsonParser().compose(bs, r14);
          } else if (fmt.equals(FhirFormat.XML)) {
            new org.hl7.fhir.dstu2.formats.XmlParser().compose(bs, r14);
          } else if (fmt.equals(FhirFormat.TURTLE)) {
            throw new Exception("Turtle is not supported for releases < 3");
          }
        } else {
          if (fmt.equals(FhirFormat.JSON)) {
            new JsonParser(pf.context.getModelContext()).compose(bs, r.getResource());
          } else if (fmt.equals(FhirFormat.XML)) {
            new XmlParser(pf.context.getModelContext()).compose(bs, r.getResource());
          } else if (fmt.equals(FhirFormat.TURTLE)) {
            new RdfParser(pf.context.getModelContext()).compose(bs, r.getResource());
          }
        }
        zip.addBytes(r.fhirType()+"-"+r.getId()+"."+fmt.getExtension(), bs.toByteArray(), false);
      }
      zip.addFileName("spec.internals", specFile, false);
      zip.close();
    }
  }

  private void generateExcelZip()  throws Exception {
    generateZipByExtension(Utilities.path(pf.outputDir, "excels.zip"), ".xlsx");
  }

  private void generateCsvZip()  throws Exception {
    generateZipByExtension(Utilities.path(pf.outputDir, "csvs.zip"), ".csv");
  }

  private void generateSchematronsZip()  throws Exception {
    generateZipByExtension(Utilities.path(pf.outputDir, "schematrons.zip"), ".sch");
  }

  private void generateRegistryUploadZip(String specFile)  throws Exception {
    ZipGenerator zip = new ZipGenerator(Utilities.path(pf.outputDir, "registry.fhir.org.zip"));
    zip.addFileName("spec.internals", specFile, false);
    StringBuilder ri = new StringBuilder();
    ri.append("[registry]\r\n");
    ri.append("toolversion="+getToolingVersion()+"\r\n");
    ri.append("fhirversion="+ pf.version +"\r\n");
    int i = 0;
    for (FetchedFile f : pf.fileList) {
      f.start("generateRegistryUploadZip");
      try {

        for (FetchedResource r : f.getResources()) {
          if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
            try {
              ByteArrayOutputStream bs = new ByteArrayOutputStream();
              org.hl7.fhir.dstu3.model.Resource r3 = VersionConvertorFactory_30_N.convertResource(r.getResource());
              new org.hl7.fhir.dstu3.formats.JsonParser().compose(bs, r3);
              zip.addBytes(r.fhirType()+"-"+r.getId()+".json", bs.toByteArray(), false);
            } catch (Exception e) {
              log("Can't store "+r.fhirType()+"-"+r.getId()+" in R3 format for registry.fhir.org");
              e.printStackTrace();
            }
            i++;
          }
        }
      } finally {
        f.finish("generateRegistryUploadZip");
      }
    }
    ri.append("resourcecount="+Integer.toString(i)+"\r\n");
    zip.addBytes("registry.info",FileUtilities.stringToBytes(ri.toString()), false);
    zip.close();
  }

  private void generateValidationPack(String specFile)  throws Exception {
    String sch = makeTempZip(".sch");
    String js = makeTempZip(".schema.json");
    String shex = makeTempZip(".shex");

    ZipGenerator zip = new ZipGenerator(Utilities.path(pf.outputDir, "validator.pack"));
    zip.addBytes("version.info", makeNewVersionInfo(pf.version), false);
    zip.addFileName("spec.internals", specFile, false);
    for (FetchedFile f : pf.fileList) {
      f.start("generateValidationPack");
      try {
        for (FetchedResource r : f.getResources()) {
          if (isAdditionalResource(r)) {
            ByteArrayOutputStream bs = new ByteArrayOutputStream();
            if (VersionUtilities.isR3Ver(this.pf.version)) {
              new org.hl7.fhir.dstu3.formats.JsonParser().compose(bs, pf.versionConvertorRegistry.convertToR3(r.getResource()));
            } else if (VersionUtilities.isR4Ver(this.pf.version)) {
              new org.hl7.fhir.r4.formats.JsonParser().compose(bs, pf.versionConvertorRegistry.convertToR4(r.getResource()));
            } else if (VersionUtilities.isR4BVer(this.pf.version)) {
              // same as R4 - for now?
              new org.hl7.fhir.r4.formats.JsonParser().compose(bs, pf.versionConvertorRegistry.convertToR4(r.getResource()));
            } else if (VersionUtilities.isR5Plus(this.pf.version)) {
              new org.hl7.fhir.r5.formats.JsonParser().compose(bs, pf.versionConvertorRegistry.convertToR5(r.getResource()));
            } else {
              throw new Exception("Unsupported version "+ this.pf.version);
            }
            zip.addBytes(r.fhirType()+"-"+r.getId()+".json", bs.toByteArray(), false);

          } else if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
            ByteArrayOutputStream bs = new ByteArrayOutputStream();
            if (VersionUtilities.isR3Ver(this.pf.version)) {
              new org.hl7.fhir.dstu3.formats.JsonParser().compose(bs, VersionConvertorFactory_30_N.convertResource(r.getResource()));
            } else if (VersionUtilities.isR4Ver(this.pf.version)) {
              new org.hl7.fhir.r4.formats.JsonParser().compose(bs, VersionConvertorFactory_40_N.convertResource(r.getResource()));
            } else if (VersionUtilities.isR2BVer(this.pf.version)) {
              new org.hl7.fhir.dstu2016may.formats.JsonParser().compose(bs, VersionConvertorFactory_14_N.convertResource(r.getResource()));
            } else if (VersionUtilities.isR2Ver(this.pf.version)) {
              BaseAdvisor_10_50 advisor = new IGR2ConvertorAdvisor5();
              new org.hl7.fhir.dstu2.formats.JsonParser().compose(bs, VersionConvertorFactory_10_N.convertResource(r.getResource(), advisor));
            } else if (VersionUtilities.isR4BVer(this.pf.version)) {
              new org.hl7.fhir.r4b.formats.JsonParser().compose(bs, VersionConvertorFactory_43_N.convertResource(r.getResource()));
            } else if (VersionUtilities.isR5Plus(this.pf.version)) {
              new JsonParser(pf.context.getModelContext()).compose(bs, r.getResource());
            } else {
              throw new Exception("Unsupported version "+ this.pf.version);
            }
            zip.addBytes(r.fhirType()+"-"+r.getId()+".json", bs.toByteArray(), false);
          }
        }
      } finally {
        f.finish("generateValidationPack");
      }
    }
    if (sch != null) {
      zip.addFileName("schematron.zip", sch, false);
    }
    if (js != null) {
      zip.addFileName("json.schema.zip", js, false);
    }
    if (shex != null) {
      zip.addFileName("shex.zip", shex, false);
    }
    zip.close();
  }

  private byte[] makeNewVersionInfo(String version) throws IOException {
    String is = "[FHIR]\r\nversion="+version+"\r\n";
    IniFile ini = new IniFile(new ByteArrayInputStream(FileUtilities.stringToBytes(is)));
    ini.setStringProperty("IG", "version", version, null);
    ini.setStringProperty("IG", "date",  new SimpleDateFormat("yyyyMMddHHmmssZ", new Locale("en", "US")).format(pf.getExecTime().getTime()), null);
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    ini.save(b);
    return b.toByteArray();
  }


  private ImplementationGuide.ImplementationGuideDefinitionPageComponent pageForFetchedResource(FetchedResource r) throws FHIRException {
    String key = pf.igpkp.doReplacements(pf.igpkp.getLinkFor(r, false), r, null, null);
    return pf.igPages.get(key);
  }


  private void templateOnCheck() throws IOException, FHIRException {
    if (pf.template != null) {
      TimeTracker.Session tts = pf.tt.start("template");
      Map<String, List<ValidationMessage>> outcomes = pf.template.onCheckEvent(pf.context, pf.publishedIg);
      if (pageRebuild != null) {
        pageRebuild.setOnCheckMessages(outcomes);
      }
      checkOutcomes(outcomes);
      tts.end();
    }
  }

  private byte[] validationSummaryOO() throws IOException {
    Bundle bnd = new Bundle();
    bnd.setType(Bundle.BundleType.COLLECTION);
    bnd.setTimestamp(new Date());
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        OperationOutcome oo = new OperationOutcome();
        oo.setId(r.fhirType()+"-"+r.getId());
        bnd.addEntry().setFullUrl(this.pf.igpkp.getCanonical()+"/OperationOutcome/"+oo.getId()).setResource(oo);
        for (ValidationMessage vm : r.getErrors()) {
          if (!vm.getLevel().isHint()) {
            oo.addIssue(OperationOutcomeUtilities.convertToIssue(vm, oo));
          }
        }
      }
    }
    return new JsonParser(pf.context.getModelContext()).composeBytes(bnd);
  }

  private byte[] validationSummaryJson() throws UnsupportedEncodingException {
    JsonObject json = new JsonObject();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        JsonObject rd = new JsonObject();
        json.add(r.fhirType()+"/"+r.getId(), rd);
        createValidationSummary(rd, r);
      }
    }
    return org.hl7.fhir.utilities.json.parser.JsonParser.composeBytes(json);
  }

  private void createValidationSummary(JsonObject fd, FetchedResource r) {
    int e = 0;
    int w = 0;
    int i = 0;
    for (ValidationMessage vm : r.getErrors()) {
      if (vm.getLevel() == ValidationMessage.IssueSeverity.INFORMATION) {
        i++;
      } else if (vm.getLevel() == ValidationMessage.IssueSeverity.WARNING) {
        w++;
      } else {
        e++;
      }
    }
    fd.add("errors", e);
    fd.add("warnings", w);
    //    fd.add("hints", i);
  }

  /**
   * A file whose path in the package would be too long for a tar entry is put in the package under
   * a shortened name (NPMPackageGenerator.shortenForTar). For resources (the package and examples
   * folders) that doesn't matter - they are found through the index - but a file in any other folder
   * (tests, other...) is found by its name, so in effect it is missing from the package. That's an
   * error for the IG as a whole (there's no resource or page to file it against).
   */
  private void reportRenamedPackageFiles(NPMPackageGenerator npm) {
    for (Map.Entry<String, String> e : npm.getRenamedFiles().entrySet()) {
      String original = e.getKey();
      String folder = original.substring(0, original.lastIndexOf('/') + 1);
      if (!Utilities.existsInList(folder, "package/", "package/examples/")) {
        String name = original.startsWith("package/") ? original.substring(8) : original;
        pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.TOOLONG, "package.tgz",
            "The file '"+name+"' is not in the package under its own name: its path in the package ('"+original+"') is "+
            original.getBytes(StandardCharsets.UTF_8).length+" characters, and a package entry must be less than 100, so it was renamed to '"+
            e.getValue().substring(8)+"', and anything that looks for it by name won't find it. Give it a shorter name",
            ValidationMessage.IssueSeverity.ERROR));
      }
    }
  }

  private void addTestDir(File dir, String t) throws FileNotFoundException, IOException {
    for (File f : dir.listFiles()) {
      if (f.isDirectory()) {
        addTestDir(f, t);
      } else if (!f.getName().equals(".DS_Store")) {
        String s = FileUtilities.getRelativePath(t, dir.getAbsolutePath());
        addFileToNpm(Utilities.noString(s) ?  "tests" : Utilities.path("tests", s), f.getName(), FileUtilities.fileToBytes(f));
      }
    }
  }


  private void saveResolvedUrls(Set<String> urls) throws IOException {
    JsonObject map = new JsonObject();
    for (String url : urls) {
      Resolver.ResourceWithReference link = pf.resolver.resolve(pf.rc, url, null);
      if (link != null) {
        map.add(url, link.getWebPath());
      } else {
        System.out.println("Unresolved URL: "+url);
      }
    }
    String j = org.hl7.fhir.utilities.json.parser.JsonParser.compose(map, false);
    String p = Utilities.path(pf.tempDir, "url-literals.json");
    FileUtilities.stringToFile(j, p);
    pf.otherFilesRun.add(p);
  }

  private void processDataSet(Set<String> urls, DataSetInformation dsi) throws FileNotFoundException, IOException {
    log("Process DataSet '"+dsi.getConfig().asString("name")+"'");

    if (isNewML()) {
      for (String l : allLangs()) {
        ClientSideIndexBuilder ib = new ClientSideIndexBuilder(
                pf.cu, pf.validator.getFHIRPathEngine(), pf.rc.copy(true),
                dsi.getConfig().asString("resourceType"), dsi.getAllSearchParameters(),
                dsi.name(), Utilities.path(pf.rootDir, dsi.getConfig().asString("source")), Utilities.path(pf.tempDir, l));
        ib.build();
        urls.addAll(ib.getUrls());
        pf.otherFilesRun.add(Utilities.path(pf.tempDir, l, dsi.getConfig().asString("name")+"-index.json"));
        pf.otherFilesRun.add(Utilities.path(pf.tempDir, l, dsi.getConfig().asString("name")+"-index.js"));
        pf.otherFilesRun.add(Utilities.path(pf.tempDir, l, dsi.getConfig().asString("name")+"-data.json"));
        pf.otherFilesRun.add(Utilities.path(pf.tempDir, l, dsi.getConfig().asString("name")+"-data.js"));
      }
    } else {
      ClientSideIndexBuilder ib = new ClientSideIndexBuilder(
              pf.cu, pf.validator.getFHIRPathEngine(), pf.rc.copy(true),
              dsi.getConfig().asString("resourceType"), dsi.getSearchParameters(),
              dsi.name(), Utilities.path(pf.rootDir, dsi.getConfig().asString("source")), pf.tempDir);
      ib.build();
      urls.addAll(ib.getUrls());
      pf.otherFilesRun.add(Utilities.path(pf.tempDir, dsi.getConfig().asString("name")+"-index.json"));
      pf.otherFilesRun.add(Utilities.path(pf.tempDir, dsi.getConfig().asString("name")+"-index.js"));
      pf.otherFilesRun.add(Utilities.path(pf.tempDir, dsi.getConfig().asString("name")+"-data.json"));
      pf.otherFilesRun.add(Utilities.path(pf.tempDir, dsi.getConfig().asString("name")+"-data.js"));
    }
  }

  private void processDataSetContent(DataSetInformation t) throws FileNotFoundException, IOException {
    String src = Utilities.path(pf.rootDir, t.getConfig().asString("source"));
    processDataSetFolder(ManagedFileAccess.file(src), src);
  }

  private void processDataSetFolder(File dir, String t) throws FileNotFoundException, IOException {
    for (File f : dir.listFiles()) {
      if (f.isDirectory()) {
        processDataSetFolder(f, t);
      } else if (!f.getName().equals(".DS_Store")) {
        String s = FileUtilities.getRelativePath(t, dir.getAbsolutePath());
        addFileToNpm(Utilities.noString(s) ?  "data" : Utilities.path("data", s), f.getName(), FileUtilities.fileToBytes(f));
      }
    }
  }


  private String checkPlural(String word, int c) {
    return c == 1 ? word : Utilities.pluralizeMe(word);
  }

  public void populateResourceEntry(FetchedResource r, JsonObject item, PublisherUtils.ContainedResourceDetails crd) throws Exception {
    if (r.getResource() instanceof CanonicalResource || (crd!= null && crd.getCanonical() != null)) {
//      item.add("layout-type", "canonical");
      boolean containedCr = crd != null && crd.getCanonical() != null;
      CanonicalResource cr = containedCr ? crd.getCanonical() : (CanonicalResource) r.getResource();
      CanonicalResource pcr = r.getResource() instanceof CanonicalResource ? (CanonicalResource) r.getResource() : null;
      if (crd != null) {
        if (r.getResource() instanceof CanonicalResource)
          item.add("url", ((CanonicalResource)r.getResource()).getUrl()+"#"+crd.getId());
      } else {
        item.add("url", cr.getUrl());
      }
      if (cr.hasIdentifier()) {
        List<String> ids = new ArrayList<String>();
        for (Identifier id : cr.getIdentifierList()) {
          if (id.hasValue()) {
            ids.add(pf.dr.displayDataType(id));
          }
        }
        if (!ids.isEmpty())
          item.add("identifiers", String.join(", ", ids));
      }
      if (pcr != null && pcr.hasVersion()) {
        item.add("version", pcr.getVersion());
      }
      if (cr.hasName()) {
        item.add("name", cr.getName());
      }
      if (cr.hasTitle()) {
        item.add("title", cr.getTitle());
        addTranslationsToJson(item, "title", cr.getTitleElement(), false);
      }
      if (cr.hasExperimental()) {
        item.add("experimental", cr.getExperimental());
      }
      if (cr.hasDate()) {
        item.add("date", cr.getDateElement().primitiveValue());
      }
      // status gets overridden later, and it appears in there
      // publisher & description are exposed in domain resource as  'owner' & 'link'
      if (cr.hasDescription()) {
        item.add("description", preProcessMarkdown(cr.getDescription()));
        addTranslationsToJson(item, "description", cr.getDescriptionElement(), true);
      }
      if (cr.hasUseContext() && !containedCr) {
        List<String> contexts = new ArrayList<String>();
        for (UsageContext uc : cr.getUseContextList()) {
          String label = pf.dr.displayDataType(uc.getCode());
          if (uc.hasValueCodeableConcept()) {
            String value = pf.dr.displayDataType(uc.getValueCodeableConcept());
            if (value!=null) {
              contexts.add(label + ":\u00A0" + value);
            }
          } else if (uc.hasValueQuantity()) {
            String value = pf.dr.displayDataType(uc.getValueQuantity());
            if (value!=null)
              contexts.add(label + ":\u00A0" + value);
          } else if (uc.hasValueRange()) {
            String value = pf.dr.displayDataType(uc.getValueRange());
            if (!value.isEmpty())
              contexts.add(label + ":\u00A0" + value);

          } else if (uc.hasValueReference()) {
            String value = null;
            String reference = null;
            if (uc.getValueReference().hasReference()) {
              Resolver.ResourceWithReference rr = pf.rc.getResolver().resolve(pf.rc, uc.getValueReference().getReference(), null);
              if (rr != null) {
                reference = rr.getWebPath();
              } else {
                reference = uc.getValueReference().getReference().contains(":") ? "" : pf.igpkp.getCanonical() + "/";
                reference += uc.getValueReference().getReference();
              }
            }
            if (uc.getValueReference().hasDisplay()) {
              if (reference != null)
                value = "[" + uc.getValueReference().getDisplay() + "](" + reference + ")";
              else
                value = uc.getValueReference().getDisplay();
            } else if (reference!=null)
              value = "[" + uc.getValueReference().getReference() + "](" + reference + ")";
            else if (uc.getValueReference().hasIdentifier()) {
              String idLabel = pf.dr.displayDataType(uc.getValueReference().getIdentifier().getType());
              value = idLabel!=null ? label + ":\u00A0" + uc.getValueReference().getIdentifier().getValue() : uc.getValueReference().getIdentifier().getValue();
            }
            if (value != null)
              contexts.add(value);
          } else if (uc.hasValue()) {
            throw new FHIRException("Unsupported type for UsageContext.value - " + uc.getValue().fhirType());
          }
        }
        if (!contexts.isEmpty())
          item.add("contexts", String.join(", ", contexts));
      }
      if (cr.hasJurisdiction() && !containedCr) {
        File flagDir = ManagedFileAccess.file(pf.tempDir + "/assets/images");
        if (!flagDir.exists())
          flagDir.mkdirs();
        JsonArray jNodes = new JsonArray();
        item.add("jurisdictions", jNodes);
        ValueSet jvs = pf.context.fetchResource(ValueSet.class, "http://hl7.org/fhir/ValueSet/jurisdiction");
        for (CodeableConcept cc : cr.getJurisdictionList()) {
          JsonObject jNode = new JsonObject();
          jNodes.add(jNode);
          ValidationResult vr = jvs==null ? null : pf.context.validateCode(new ValidationOptions(FhirPublication.R5, "en-US"),  cc, jvs);
          if (vr != null && vr.asCoding()!=null) {
            try {
              Coding cd = vr.asCoding();
              jNode.add("code", cd.getCode());
              if (cd.getSystem().equals("http://unstats.un.org/unsd/methods/m49/m49.htm") && cd.getCode().equals("001")) {
                jNode.add("name", "International");
                jNode.add("flag", "001");
              } else if (cd.getSystem().equals("urn:iso:std:iso:3166")) {
                String code = translateCountryCode(cd.getCode()).toLowerCase();
                jNode.add("name", displayForCountryCode(cd.getCode()));
                File flagFile = ManagedFileAccess.file(pf.vsCache + "/" + code + ".svg");
                if (!flagFile.exists() && !pf.ignoreFlags.contains(code)) {
                  URL url2 = URI.create("https://flagcdn.com/" + pf.shortCountryCode.get(code.toUpperCase()).toLowerCase() + ".svg").toURL();
                  try {
                    InputStream in = url2.openStream();
                    Files.copy(in, Paths.get(flagFile.getAbsolutePath()));
                  } catch (Exception e2) {
                    pf.ignoreFlags.add(code);
                    System.out.println("Unable to access " + url2 + " or " + url2 + " (" + e2.getMessage() + ")");
                  }
                }
                if (flagFile.exists()) {
                  FileUtils.copyFileToDirectory(flagFile, flagDir);
                  jNode.add("flag", code);
                }
              } else if (cd.getSystem().equals("urn:iso:std:iso:3166:-2")) {
                String code = cd.getCode();
                String[] codeParts = cd.getCode().split("-");
                jNode.add("name", displayForStateCode(cd.getCode()) + " (" + displayForCountryCode(codeParts[0]) + ")");
                File flagFile = ManagedFileAccess.file(pf.vsCache + "/" + code + ".svg");
                if (!flagFile.exists()) {
                  URL url = URI.create("http://flags.ox3.in/svg/" + codeParts[0].toLowerCase() + "/" + codeParts[1].toLowerCase() + ".svg").toURL();
                  try (InputStream in = url.openStream()) {
                    Files.copy(in, Paths.get(flagFile.getAbsolutePath()));
                  } catch (Exception e) {
                    // If we can't find the file, that's ok.
                  }
                }
                if (flagFile.exists()) {
                  FileUtils.copyFileToDirectory(flagFile, flagDir);
                  jNode.add("flag", code);
                }
              }
            } catch (Exception e) {
              System.out.println("ERROR: Unable to populate IG flag information: "+e.getMessage());
            }
          } else{
            jNode.add("name", pf.dr.displayDataType(cc));
          }
        }
      }
      if (pcr != null && pcr.hasStatus())
        item.add("status", pcr.getStatus().toCode());
      if (cr.hasPurpose())
        item.add("purpose", ProfileUtilities.processRelativeUrls(cr.getPurpose(), "", pf.igpkp.specPath(), pf.context.getResourceNames(), pf.specMaps.get(0).listTargets(), pageTargets(), false));

      if (cr.hasCopyright()) {
        item.add("copyright", cr.getCopyright());
        addTranslationsToJson(item, "copyright", cr.getCopyrightElement(), false);
      }
      if (pcr!=null && pcr.hasExtension(ExtensionDefinitions.EXT_FMM_LEVEL)) {
        IntegerType fmm = pcr.getExtensionByUrl(ExtensionDefinitions.EXT_FMM_LEVEL).getValueIntegerType();
        item.add("fmm", fmm.asStringValue());
        if (fmm.hasExtension(ExtensionDefinitions.EXT_FMM_DERIVED)) {
          String derivedFrom = "FMM derived from: ";
          for (Extension ext: fmm.getExtensionsByUrl(ExtensionDefinitions.EXT_FMM_DERIVED)) {
            derivedFrom += "\r\n" + ext.getValueCanonicalType().asStringValue();
          }
          item.add("fmmSource", derivedFrom);
        }
      }
      List<String> keywords = new ArrayList<String>();
      if (r.getResource() instanceof StructureDefinition) {
        StructureDefinition sd = (StructureDefinition)r.getResource();
        if (sd.hasKeyword()) {
          for (Coding coding : sd.getKeywordList()) {
            String value = pf.dr.displayDataType(coding);
            if (value != null)
              keywords.add(value);
          }
        }
      } else if (r.getResource() instanceof CodeSystem) {
        CodeSystem cs = (CodeSystem)r.getResource();
        for (Extension e : cs.getExtensionsByUrl(ExtensionDefinitions.EXT_CS_KEYWORD)) {
          keywords.add(e.getValueStringType().asStringValue());
        }
      } else if (r.getResource() instanceof ValueSet) {
        ValueSet vs = (ValueSet)r.getResource();
        for (Extension e : vs.getExtensionsByUrl(ExtensionDefinitions.EXT_VS_KEYWORD)) {
          keywords.add(e.getValueStringType().asStringValue());
        }
      }
      if (!keywords.isEmpty())
        item.add("keywords", String.join(", ", keywords));
    }
    if (r.getResource() instanceof DomainResource) {
      org.hl7.fhir.igtools.renderers.StatusRenderer.ResourceStatusInformation info = StatusRenderer.analyse((DomainResource) r.getResource());
      JsonObject jo = new JsonObject();
      if (info.getColorClass() != null) {
        jo.add("class", info.getColorClass());
      }
      if (info.getOwner() != null) {
        jo.add("owner", info.getOwner());
      }
      if (info.getOwnerLink() != null) {
        jo.add("link", info.getOwnerLink());
      }
      if (info.getSstatus() != null) {
        jo.add("standards-status", info.getSstatus());
      } else if (pf.sourceIg.hasExtension(ExtensionDefinitions.EXT_STANDARDS_STATUS)) {
        jo.add("standards-status","informative");
      }
      if (info.getSstatusSupport() != null) {
        jo.add("standards-status-support", info.getSstatusSupport());
      }
      if (info.getNormVersion() != null) {
        item.add("normativeVersion", info.getNormVersion());
      }
      if (info.getFmm() != null) {
        jo.add("fmm", info.getFmm());
      }
      if (info.getFmmSupport() != null) {
        jo.add("fmm-support", info.getFmmSupport());
      }
      if (info.getStatus() != null && !jo.has("status")) {
        jo.add("status", info.getStatus());
      }
      if (!jo.getProperties().isEmpty()) {
        item.set("status", jo);
      }
    }
  }



  private void generateCanonicalSummary(String lang) throws IOException {
    List<CanonicalResource> crlist = new ArrayList<>();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
          crlist.add((CanonicalResource) r.getResource());
        }
      }
    }
    Collections.sort(crlist, new ResourceSorters.CanonicalResourceSortByUrl());
    JsonArray list = new JsonArray();
    for (CanonicalResource cr : crlist) {
      JsonObject obj = new JsonObject();
      obj.add("id", cr.getId());
      obj.add("type", cr.fhirType());
      if (cr.hasUrl()) {
        obj.add("url", cr.getUrl());
      }
      if (cr.hasVersion()) {
        obj.add("version", cr.getVersion());
      }
      if (cr.hasName()) {
        obj.add("name", cr.getName());
      }
      JsonArray oids = new JsonArray();
      JsonArray urls = new JsonArray();
      for (Identifier id : cr.getIdentifierList()) {
        if (id != null) {
          if("urn:ietf:rfc:3986".equals(id.getSystem()) && id.hasValue()) {
            if (id.getValue().startsWith("urn:oid:")) {
              oids.add(id.getValue().substring(8));
            } else {
              urls.add(id.getValue());
            }
          }
        }
      }
      if (oids.size() > 0) {
        obj.add("oids", oids);
      }
      if (urls.size() > 0) {
        obj.add("alt-urls", urls);
      }
      list.add(obj);
    }
    String json = org.hl7.fhir.utilities.json.parser.JsonParser.compose(list, true);
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "_data", "canonicals.json"));
    FileUtilities.stringToFileIfDifferent(json, Utilities.path(pf.tempDir, "canonicals.json"));
    pf.otherFilesRun.add(Utilities.path(pf.tempDir, "canonicals.json"));

    Collections.sort(crlist, new ResourceSorters.CanonicalResourceSortByTypeId());
    XhtmlNode tbl = new XhtmlNode(NodeType.Element, "table").setAttribute("class", "grid");
    XhtmlNode tr = tbl.tr();
    tr.td().b().tx("Canonical");
    tr.td().b().tx("Id");
    tr.td().b().tx("Version");
    tr.td().b().tx("Oids");
    tr.td().b().tx("Other URLS");
    String type = "";
    for (CanonicalResource cr : crlist) {
      CommaSeparatedStringBuilder bu = new CommaSeparatedStringBuilder();
      CommaSeparatedStringBuilder bo = new CommaSeparatedStringBuilder();
      for (Identifier id : cr.getIdentifierList()) {
        if (id != null) {
          if ("urn:ietf:rfc:3986".equals(id.getSystem()) && id.hasValue()) {
            if (id.getValue().startsWith("urn:oid:")) {
              bo.append(id.getValue().substring(8));
            } else {
              bu.append(id.getValue());
            }
          }
        }
      }
      if (!type.equals(cr.fhirType())) {
        type = cr.fhirType();
        XhtmlNode h = tbl.tr().style("background-color: #eeeeee").td().colspan("5").h3();
        h.an(type);
        h.tx(type);
      }
      tr = tbl.tr();
      if (cr.getWebPath() != null) {
        tr.td().ah(cr.getWebPath()).tx(cr.getUrl());
      } else {
        tr.td().code().tx(cr.getUrl());
      }
      tr.td().tx(cr.getId());
      tr.td().tx(cr.getVersion());
      tr.td().tx(bo.toString());
      tr.td().tx(bu.toString());
    }
    String xhtml = new XhtmlComposer(true).compose(tbl);
    long start = System.currentTimeMillis();
    fragment("canonical-index", xhtml, pf.otherFilesRun, start, "canonical-index", "Cross", lang);
  }

  private String url(List<ContactPoint> telecom) {
    for (ContactPoint cp : telecom) {
      if (cp.getSystem() == ContactPoint.ContactPointSystem.URL) {
        return cp.getValue();
      }
    }
    return null;
  }


  private String email(List<ContactPoint> telecom) {
    for (ContactPoint cp : telecom) {
      if (cp.getSystem() == ContactPoint.ContactPointSystem.EMAIL) {
        return cp.getValue();
      }
    }
    return null;
  }

  void generateProfiles(String lang) throws Exception {
    long start = System.currentTimeMillis();
    List<Item> items = new ArrayList<Item>();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.fhirType().equals("StructureDefinition")) {
          StructureDefinition sd = (StructureDefinition) r.getResource();
          if (sd.getDerivation() == StructureDefinition.TypeDerivationRule.CONSTRAINT && sd.getKind() == StructureDefinition.StructureDefinitionKind.RESOURCE) {
            items.add(new Item(f, r, sd.hasTitle() ? sd.getTitle() : sd.hasName() ? sd.getName() : r.getTitle()));
          }
        }
      }
    }
    if (items.size() > 0) {
      Collections.sort(items, new ItemSorter());
      fragmentStep(listStep("(profiles)", lang), () -> listKey("(profiles)", items, false), () -> genEntryLists("profiles", items, start, lang));
    }
  }

  /** The lists of the profiles, extensions or logical models (kind: the word for them in the names of the fragments) */
  private void genEntryLists(String kind, List<Item> items, long start, String lang) throws Exception {
    StringBuilder list = new StringBuilder();
    StringBuilder lists = new StringBuilder();
    StringBuilder table = new StringBuilder();
    StringBuilder listMM = new StringBuilder();
    StringBuilder listsMM = new StringBuilder();
    StringBuilder tableMM = new StringBuilder();
    for (Item i : items) {
      genEntryItem(list, lists, table, listMM, listsMM, tableMM, i.f, i.r, i.sort, null);
    }
    fragment("list-"+kind, list.toString(), pf.otherFilesRun, start, "list-"+kind, "Cross", lang);
    fragment("list-simple-"+kind, lists.toString(), pf.otherFilesRun, start, "list-simple-"+kind, "Cross", lang);
    fragment("table-"+kind, table.toString(), pf.otherFilesRun, start, "table-"+kind, "Cross", lang);
    fragment("list-"+kind+"-mm", listMM.toString(), pf.otherFilesRun, start, "list-"+kind+"-mm", "Cross", lang);
    fragment("list-simple-"+kind+"-mm", listsMM.toString(), pf.otherFilesRun, start, "list-simple-"+kind+"-mm", "Cross", lang);
    fragment("table-"+kind+"-mm", tableMM.toString(), pf.otherFilesRun, start, "table-"+kind+"-mm", "Cross", lang);
  }

  /** The name of the step that makes the lists of some of the IG's resources, in a language (see fragmentStep()) */
  private static String listStep(String what, String lang) {
    return "lists/"+(lang == null ? "" : lang)+"/"+what;
  }

  /**
   * A hash of everything the lists made from these items show, in the order of the items: what genEntryItem() reads
   * of each one and, if the lists include the grid, what genResourceReferencesGrid() reads. (The sort orders of the
   * lists go by the items' id and title, which are part of that.) null if it can't be worked out: then the lists are
   * made, and say what's wrong
   */
  String listKey(String what, List<Item> items, boolean grid) {
    RapidoDependencyAnalyser.Hasher h = new RapidoDependencyAnalyser.Hasher().add("lists-1").add(what).add(Boolean.toString(grid));
    try {
      for (Item i : items) {
        FetchedResource r = i.r;
        h.add("item").add(i.sort).add(i.f.getTitle()).add(r.fhirType()).add(r.getId()).add(Boolean.toString(r.hasTitle())).add(r.getTitle());
        h.add(pf.igpkp.doReplacements(pf.igpkp.getLinkFor(r, false), r, null, null));
        if (r.getResource() instanceof CanonicalResource) {
          h.add("canonical").add(((CanonicalResource) r.getResource()).present()).add(getDesc((CanonicalResource) r.getResource()));
        } else if (r.getElement() != null && r.getElement().hasChild("description")) {
          h.add("element").add(r.getElement().getChildValue("description"));
        } else {
          h.add("neither");
        }
        h.add(r.getResource() instanceof DomainResource ? ExtensionUtilities.readStringExtension((DomainResource) r.getResource(), ExtensionDefinitions.EXT_FMM_LEVEL) : null);
        if (grid) {
          Element e = r.getElement();
          h.add("row").add(e.fhirType()).add(e.getIdBase()).add(r.getLocalRef()).add(e.getNamedChildValueSingle("title", "name"))
            .add(e.getNamedChildValueSingle("version")).add(e.getExtensionString(ExtensionDefinitions.EXT_STANDARDS_STATUS))
            .add(e.getNamedChildValueSingle("status")).add(e.getNamedChildValueSingle("content"))
            .add(Boolean.toString(e.hasExtension(ExtensionDefinitions.EXT_WORKGROUP))).add(e.getExtensionString(ExtensionDefinitions.EXT_WORKGROUP))
            .add(ownerUrl(e)).add(e.getNamedChildValueSingle("publisher")).add(e.getNamedChildValueSingle("copyright"))
            .add(e.getNamedChildValueSingle("copyrightLabel")).add(e.getNamedChildValueSingle("date")).add(e.getNamedChildValueSingle("description"));
        }
      }
    } catch (Exception e) {
      return null;
    }
    return h.finish();
  }

  void generateExtensions(String lang) throws Exception {
    long start = System.currentTimeMillis();
    List<Item> items = new ArrayList<Item>();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.fhirType().equals("StructureDefinition")) {
          StructureDefinition sd = (StructureDefinition) r.getResource();
          if (ProfileUtilities.isExtensionDefinition(sd)) {
            items.add(new Item(f, r, sd.hasTitle() ? sd.getTitle() : sd.hasName() ? sd.getName() : r.getTitle()));
          }
        }
      }
    }

    fragmentStep(listStep("(extensions)", lang), () -> listKey("(extensions)", items, false), () -> genEntryLists("extensions", items, start, lang));
  }

  void generateLogicals(String lang) throws Exception {
    long start = System.currentTimeMillis();
    List<Item> items = new ArrayList<Item>();
    for (FetchedFile f : pf.fileList) {
      f.start("generateLogicals");
      try {
        for (FetchedResource r : f.getResources()) {
          if (r.fhirType().equals("StructureDefinition")) {
            StructureDefinition sd = (StructureDefinition) r.getResource();
            if (sd.getKind() == StructureDefinition.StructureDefinitionKind.LOGICAL) {
              items.add(new Item(f, r, sd.hasTitle() ? sd.getTitle() : sd.hasName() ? sd.getName() : r.getTitle()));
            }
          }
        }
      } finally {
        f.finish("generateLogicals");
      }
    }

    fragmentStep(listStep("(logicals)", lang), () -> listKey("(logicals)", items, false), () -> genEntryLists("logicals", items, start, lang));
  }

  private void genEntryItem(StringBuilder list, StringBuilder lists, StringBuilder table, StringBuilder listMM, StringBuilder listsMM, StringBuilder tableMM, FetchedFile f, FetchedResource r, String name, String prefixType) throws Exception {
    String ref = this.pf.igpkp.doReplacements(this.pf.igpkp.getLinkFor(r, false), r, null, null);
    if (Utilities.noString(ref))
      throw new Exception("No reference found for "+r.getId());
    if (prefixType != null)
      if (ref.contains("."))
        ref = ref.substring(0, ref.lastIndexOf("."))+"."+prefixType+ref.substring(ref.lastIndexOf("."));
      else
        ref = ref+"."+prefixType;
    String desc = r.getTitle();
    String descSrc = "Resource Title";
    if (!r.hasTitle()) {
      desc = f.getTitle();
      descSrc = "File Title";
    }
    if (r.getResource() != null && r.getResource() instanceof CanonicalResource) {
      name = ((CanonicalResource) r.getResource()).present();
      String d = getDesc((CanonicalResource) r.getResource());
      if (d != null) {
        desc = this.pf.markdownEngine.process(d, descSrc);
        descSrc = "Canonical Resource";
      }
    } else if (r.getElement() != null && r.getElement().hasChild("description")) {
      String d = new StringType(r.getElement().getChildValue("description")).asStringValue();
      if (d != null) {
        desc = this.pf.markdownEngine.process(d, descSrc);
        // new BaseRenderer(context, null, igpkp, specMaps, markdownEngine, packge, rc).processMarkdown("description", desc )
        descSrc = "Canonical Resource Source";
      }
    }
    list.append(" <li><a href=\""+ref+"\">"+Utilities.escapeXml(name)+"</a> "+desc+"</li>\r\n");
    lists.append(" <li><a href=\""+ref+"\">"+Utilities.escapeXml(name)+"</a></li>\r\n");
    table.append(" <tr><td><a href=\""+ref+"\">"+Utilities.escapeXml(name)+"</a> </td><td>"+desc+"</td></tr>\r\n");

    if (listMM != null) {
      String mm = "";
      if (r.getResource() != null && r.getResource() instanceof DomainResource) {
        String fmm = ExtensionUtilities.readStringExtension((DomainResource) r.getResource(), ExtensionDefinitions.EXT_FMM_LEVEL);
        if (fmm != null) {
          // Use hard-coded spec link to point to current spec because DSTU2 had maturity listed on a different page
          mm = " <a class=\"fmm\" href=\"http://hl7.org/fhir/versions.html#maturity\" title=\"Maturity Level\">"+fmm+"</a>";
        }
      }
      listMM.append(" <li><a href=\""+ref+"\">"+Utilities.escapeXml(name)+"</a>"+mm+" "+desc+"</li>\r\n");
      listsMM.append(" <li><a href=\""+ref+"\">"+Utilities.escapeXml(name)+"</a>"+mm+"</li>\r\n");
      tableMM.append(" <tr><td><a href=\""+ref+"\">"+Utilities.escapeXml(name)+"</a> </td><td>"+desc+"</td><td>"+mm+"</td></tr>\r\n");
    }
  }

  void generateResourceReferences(String rt, String lang) throws Exception {
    List<Item> items = new ArrayList<Item>();
    for (FetchedFile f : pf.fileList) {
      for (FetchedResource r : f.getResources()) {
        if (r.fhirType().equals(rt)) {
          if (r.getResource() instanceof CanonicalResource) {
            CanonicalResource md = (CanonicalResource) r.getResource();
            items.add(new Item(f, r, md.hasTitle() ? md.getTitle() : md.hasName() ? md.getName() : r.getTitle()));
          } else
            items.add(new Item(f, r, Utilities.noString(r.getTitle()) ? r.getId() : r.getTitle()));
        }
      }
    }

    boolean grid = pf.cu.getCanonicalResourceNames().contains(rt);
    fragmentStep(listStep(rt, lang), () -> listKey(rt, items, grid), () -> {
      genResourceReferencesList(rt, items, "", lang);
      Collections.sort(items, new ItemSorterById());
      if (grid) {
        genResourceReferencesGrid(rt, items, "grid-", lang);
      }
      genResourceReferencesList(rt, items, "byid-", lang);
      Collections.sort(items, new ItemSorterByName());
      genResourceReferencesList(rt, items, "name-", lang);
    });
  }


  public class ItemSorterById implements Comparator<Item> {
    @Override
    public int compare(Item arg0, Item arg1) {
      String l = arg0.r == null ? null : arg0.r.getId();
      String r = arg1.r == null ? null : arg1.r.getId();
      return l == null ? 0 : l.compareTo(r);
    }
  }

  public class ItemSorterByName implements Comparator<Item> {
    @Override
    public int compare(Item arg0, Item arg1) {
      String l = arg0.r == null ? null : arg0.r.getTitle();
      String r = arg1.r == null ? null : arg1.r.getTitle();
      return l == null ? 0 : l.compareTo(r);
    }
  }

  public void genResourceReferencesGrid(String rt, List<Item> items, String ext, String lang) throws Exception, IOException {
    long start = System.currentTimeMillis();
    XhtmlNode x = new XhtmlNode(NodeType.Element, "div");
    XhtmlNode tbl = x.table("grid");
    boolean cs = gridHeader(tbl, rt);
    int t  = 0;
    for (Item i : items) {
      Element e = i.r.getElement();
      if (rt == null || rt.equals(e.fhirType())) {
        t++;
        XhtmlNode tr = tbl.tr();
        tr.clss("data-row");
        tr.td().ah(i.r.getLocalRef(), e.getIdBase()).tx(trunc(e.getIdBase()));
        tr.td().tx(e.getNamedChildValueSingle("title", "name"));
        tr.td().tx(e.getNamedChildValueSingle("version"));
        describeStatus(tr.td(), e);
        if (cs) {
          tr.td().tx(e.getNamedChildValueSingle("content"));
        }
        describeOwner(tr.td(), e);
        tr.td().tx(describeCopyRight(e.getNamedChildValueSingle("copyright"), e.getNamedChildValueSingle("copyrightLabel")));
        tr.td().tx(dateOnly(e.getNamedChildValueSingle("date")));
        describeDescription(tr.td(), e.getNamedChildValueSingle("description"));
      }
    }
    x.para().clss("table-filter-summary").tx("Showing "+t+" of "+t+" entries");
    x.jsSrc("assets/js/table.js");
    String html = new XhtmlComposer(false, true).compose(x.getChildNodes());
    String pm = Utilities.pluralizeMe(rt.toLowerCase());
    fragment("table-"+ext+pm, html, pf.otherFilesRun, start, "table-"+ext+pm, "Cross", lang);
  }

  private boolean gridHeader(XhtmlNode tbl, String type) {
    boolean cs = "CodeSystem".equals(type);

    tbl.clss("filtered-table");
    tbl.attribute("data-resource-type", type);

    XhtmlNode tr = tbl.tr();
    tr.th().tx("Identity");
    tr.th().tx("Name");
    tr.th().tx("Version");
    tr.th().tx("Status");
    if (cs) {
      tr.th().tx("Content");
    }
    tr.th().tx("Owner");
    tr.th().tx("Copyright");
    tr.th().tx("Date");
    tr.th().tx("Description");

    tr = tbl.tr();
    tr.td().input(null, "identity", "text", null, 10).attribute("id", "filter-identity").clss("filter-input");
    tr.td().input(null, "name", "text", null, 30).attribute("id", "filter-name").clss("filter-input");
    tr.td().input(null, "version", "text", null, 4).attribute("id", "filter-version").clss("filter-input");
    tr.td().input(null, "status", "text", null, 4).attribute("id", "filter-status").clss("filter-input");
    if (cs) {
      tr.td().input(null, "content", "text", null, 6).attribute("id", "filter-content").clss("filter-input");
    }
    tr.td().input(null, "owner", "text", null, 5).attribute("id", "filter-owner").clss("filter-input");
    tr.td().input(null, "copyright", "text", null, 5).attribute("id", "filter-copyright").clss("filter-input");
    tr.td().input(null, "date", "text", null, 6).attribute("id", "filter-date").clss("filter-input");
    tr.td().input(null, "description", "text", null, 30).attribute("id", "filter-desc").clss("filter-input");
    return cs;
  }

  public void genResourceReferencesList(String rt, List<Item> items, String ext, String lang) throws Exception, IOException {
    long start = System.currentTimeMillis();
    StringBuilder list = new StringBuilder();
    StringBuilder lists = new StringBuilder();
    StringBuilder table = new StringBuilder();
    StringBuilder listMM = new StringBuilder();
    StringBuilder listsMM = new StringBuilder();
    StringBuilder tableMM = new StringBuilder();
    StringBuilder listJ = new StringBuilder();
    StringBuilder listsJ = new StringBuilder();
    StringBuilder tableJ = new StringBuilder();
    StringBuilder listX = new StringBuilder();
    StringBuilder listsX = new StringBuilder();
    StringBuilder tableX = new StringBuilder();
    if (items.size() > 0) {
      for (Item i : items) {
        String name = i.r.getTitle();
        if (Utilities.noString(name))
          name = rt;
        genEntryItem(list, lists, table, listMM, listsMM, tableMM, i.f, i.r, i.sort, null);
        genEntryItem(listJ, listsJ, tableJ, null, null, null, i.f, i.r, i.sort, "json");
        genEntryItem(listX, listsX, tableX, null, null, null, i.f, i.r, i.sort, "xml");
      }
    }
    String pm = Utilities.pluralizeMe(rt.toLowerCase());
    fragment("list-"+ext+pm, list.toString(), pf.otherFilesRun, start, "list-"+ext+pm, "Cross", lang);
    fragment("list-simple-"+ext+pm, lists.toString(), pf.otherFilesRun, start, "list-simple-"+ext+pm, "Cross", lang);
    fragment("table-"+ext+pm, table.toString(), pf.otherFilesRun, start, "table-"+ext+pm, "Cross", lang);
    fragment("list-"+ext+pm+"-json", listJ.toString(), pf.otherFilesRun, start, "list-"+ext+pm+"-json", "Cross", lang);
    fragment("list-simple-"+ext+pm+"-json", listsJ.toString(), pf.otherFilesRun, start, "list-simple-"+ext+pm+"-json", "Cross", lang);
    fragment("table-"+ext+pm+"-json", tableJ.toString(), pf.otherFilesRun, start, "table-"+ext+pm+"-json", "Cross", lang);
    fragment("list-"+ext+pm+"-xml", listX.toString(), pf.otherFilesRun, start, "list-"+ext+pm+"-xml", "Cross", lang);
    fragment("list-simple-"+ext+pm+"-xml", listsX.toString(), pf.otherFilesRun, start, "list-simple-"+ext+pm+"-xml", "Cross", lang);
    fragment("table-"+ext+pm+"-xml", tableX.toString(), pf.otherFilesRun, start, "table-"+ext+pm+"-xml", "Cross", lang);
  }

  @SuppressWarnings("rawtypes")
  private String getDesc(CanonicalResource r) {
    if (r.hasDescriptionElement()) {
      return r.getDescriptionElement().asStringValue();
    }
    return null;
  }

  private void generateResourceReferences(String lang) throws Exception {
    Set<String> resourceTypes = new HashSet<>();
    for (StructureDefinition sd : pf.context.fetchResourcesByType(StructureDefinition.class)) {
      if (sd.getDerivation() == StructureDefinition.TypeDerivationRule.SPECIALIZATION && sd.getKind() == StructureDefinition.StructureDefinitionKind.RESOURCE) {
        resourceTypes.add(sd.getType());
        resourceTypes.add(sd.getTypeTail());
      }
    }
    for (String rt : resourceTypes) {
      if (!rt.contains(":")) {
        generateResourceReferences(rt, lang);
      }
    }
    generateProfiles(lang);
    generateExtensions(lang);
    generateLogicals(lang);
  }



  public boolean generateResourceHtml(FetchedFile f, boolean regen, FetchedResource r, Resource res, Map<String, String> vars, String prefixForContainer, DBBuilder db, String lang, RenderingContext lrc) {
    return generateResourceHtmlInner(f, regen, r, res, vars, prefixForContainer, db, lrc, lang);
  }

  public boolean generateResourceHtmlInner(FetchedFile f, boolean regen, FetchedResource r, Resource res, Map<String, String> vars, String prefixForContainer, DBBuilder db, RenderingContext lrc, String lang) {
    boolean result = true;
    try {

      // now, start generating resource type specific stuff
      switch (res.getResourceType()) {
        case "CodeSystem":
          generateOutputsCodeSystem(f, r, (CodeSystem) res, vars, prefixForContainer, lrc, lang);
          break;
        case "ValueSet":
          generateOutputsValueSet(f, r, (ValueSet) res, vars, prefixForContainer, db, lrc, lang);
          break;
        case "ConceptMap":
          generateOutputsConceptMap(f, r, (ConceptMap) res, vars, prefixForContainer, lrc, lang);
          break;
        case "ImplementationGuide":
          generateOutputsImplementationGuide(f, r, (ImplementationGuide) res, vars, prefixForContainer, lrc, lang);
          break;
        case "List":
          generateOutputsList(f, r, (ListResource) res, vars, prefixForContainer, lrc, lang);
          break;
        case "CapabilityStatement":
          generateOutputsCapabilityStatement(f, r, (CapabilityStatement) res, vars, prefixForContainer, lrc, lang);
          break;
        case "StructureDefinition":
          generateOutputsStructureDefinition(f, r, (StructureDefinition) res, vars, regen, prefixForContainer, lrc, lang);
          break;
        case "OperationDefinition":
          generateOutputsOperationDefinition(f, r, (OperationDefinition) res, vars, regen, prefixForContainer, lrc, lang);
          break;
        case "StructureMap":
          generateOutputsStructureMap(f, r, (StructureMap) res, vars, prefixForContainer, lrc, lang);
          break;
        case "Questionnaire":
          generateOutputsQuestionnaire(f, r, (Questionnaire) res, vars, prefixForContainer, lrc, lang);
          break;
        case "Library":
          generateOutputsLibrary(f, r, (Library) res, vars, prefixForContainer, lrc, lang);
          break;
        case "ExampleScenario":
          generateOutputsExampleScenario(f, r, (ExampleScenario) res, vars, prefixForContainer, lrc, lang);
          break;
        case "NamingSystem":
          generateOutputsNamingSystem(f, r, (NamingSystem) res, vars, prefixForContainer, lrc, lang);
          break;
        default:
          if (res instanceof CanonicalResource) {
            generateOutputsCanonical(f, r, (CanonicalResource) res, vars, prefixForContainer, lrc, lang);
          }
          // nothing to do...
          result = false;
      }
    } catch (Exception e) {
      log("Exception generating resource "+f.getName()+"::"+r.fhirType()+"/"+r.getId()+(!Utilities.noString(prefixForContainer) ? "#"+res.getId() : "")+": "+e.getMessage());
      f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, r.fhirType(), "Error Rendering Resource: "+e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
      e.printStackTrace();
      for (StackTraceElement m : e.getStackTrace()) {
        log("   "+m.toString());
      }
    }
    return result;
  }

  public boolean generateResourceSpreadsheets(FetchedFile f, boolean regen, FetchedResource r, Resource res, Map<String, String> vars, String prefixForContainer, DBBuilder db) {
    boolean result = true;
    try {

      // now, start generating resource type specific stuff
      switch (res.getResourceType()) {
//      case CodeSystem:
//        generateOutputsCodeSystem(f, r, (CodeSystem) res, vars, prefixForContainer, lrc, lang);
//        break;
//      case ValueSet:
//        generateOutputsValueSet(f, r, (ValueSet) res, vars, prefixForContainer, db, lrc, lang);
//        break;
//      case ConceptMap:
//        generateOutputsConceptMap(f, r, (ConceptMap) res, vars, prefixForContainer, lrc, lang);
//        break;
//
//      case List:
//        generateOutputsList(f, r, (ListResource) res, vars, prefixForContainer, lrc, lang);
//        break;
//
//      case CapabilityStatement:
//        generateOutputsCapabilityStatement(f, r, (CapabilityStatement) res, vars, prefixForContainer, lrc, lang);
//        break;
        case "StructureDefinition":
          generateSpreadsheetsStructureDefinition(f, r, (StructureDefinition) res, vars, regen, prefixForContainer);
          break;
//      case OperationDefinition:
//        generateOutputsOperationDefinition(f, r, (OperationDefinition) res, vars, regen, prefixForContainer, lrc, lang);
//        break;
//      case StructureMap:
//        generateOutputsStructureMap(f, r, (StructureMap) res, vars, prefixForContainer, lrc, lang);
//        break;
//      case Questionnaire:
//        generateOutputsQuestionnaire(f, r, (Questionnaire) res, vars, prefixForContainer, lrc, lang);
//        break;
//      case Library:
//        generateOutputsLibrary(f, r, (Library) res, vars, prefixForContainer, lrc, lang);
//        break;
//      case ExampleScenario:
//        generateOutputsExampleScenario(f, r, (ExampleScenario) res, vars, prefixForContainer, lrc, lang);
//        break;
        default:
//        if (res instanceof CanonicalResource) {
//          generateOutputsCanonical(f, r, (CanonicalResource) res, vars, prefixForContainer, lrc, lang);
//        }
          // nothing to do...
          result = false;
      }
    } catch (Exception e) {
      log("Exception generating resource "+f.getName()+"::"+r.fhirType()+"/"+r.getId()+(!Utilities.noString(prefixForContainer) ? "#"+res.getId() : "")+": "+e.getMessage());
      f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, r.fhirType(), "Error Rendering Resource: "+e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
      e.printStackTrace();
      for (StackTraceElement m : e.getStackTrace()) {
        log("   "+m.toString());
      }
    }
    return result;
  }


  private void generateOutputsOperationDefinition(FetchedFile f, FetchedResource r, OperationDefinition od, Map<String, String> vars, boolean regen, String prefixForContainer, RenderingContext lrc, String lang) throws FHIRException, IOException {
    OperationDefinitionRenderer odr = new OperationDefinitionRenderer(this.pf.context, checkAppendSlash(this.pf.specPath), od, Utilities.path(this.pf.tempDir), this.pf.igpkp, this.pf.specMaps, pageTargets(), this.pf.markdownEngine, this.pf.packge, this.pf.fileList, lrc, this.pf.versionToAnnotate, this.pf.relatedIGs, this);
    if (wantGen(r, "summary")) {
      long start = System.currentTimeMillis();
      fragment("OperationDefinition-"+prefixForContainer+od.getId()+"-summary", odr.summary(), f.getOutputNames(), r, vars, null, start, "summary", "OperationDefinition", lang);
    }
    if (wantGen(r, "summary-table")) {
      long start = System.currentTimeMillis();
      fragment("OperationDefinition-"+prefixForContainer+od.getId()+"-summary-table", odr.summary(), f.getOutputNames(), r, vars, null, start, "summary-table", "OperationDefinition", lang);
    }
    if (wantGen(r, "idempotence")) {
      long start = System.currentTimeMillis();
      fragment("OperationDefinition-"+prefixForContainer+od.getId()+"-idempotence", odr.idempotence(), f.getOutputNames(), r, vars, null, start, "idempotence", "OperationDefinition", lang);
    }
  }



  private void generateOutputsList(FetchedFile f, FetchedResource r, ListResource resource, Map<String, String> vars, String prefixForContainer, RenderingContext lrc, String lang) throws IOException, FHIRException {
    // we have 4 kinds of outputs:
    //  * list: a series of <li><a href="{{link}}">{{name}}</a> {{desc}}</li>
    //  * list-simple: a series of <li><a href="{{link}}">{{name}}]</a></li>
    //  * table: a series of <tr><td><a href="{{link}}">{{name}}]</a></td><td>{{desc}}</td></tr>
    //  * scripted: in format as provided by config, using liquid variables {{link}}, {{name}}, {{desc}} as desired
    // not all resources have a description. Name might be generated
    //
    // each list is produced 3 times:
    //  * in order provided by the list
    //  * in alphabetical order by link
    //  * in allhpbetical order by name
    // and if there is more than one resource type in the list,

    List<ListItemEntry> list = new ArrayList<>();

    for (ListResource.ListResourceEntryComponent li : resource.getEntryList()) {
      if (!li.getDeleted() && li.hasItem() && li.getItem().hasReference()) {
        String ref = li.getItem().getReference();
        FetchedResource lr = getResourceForUri(f, ref);
        if (lr == null)
          lr = getResourceForRef(f, ref);
        if (lr != null) {
          list.add(new ListItemEntry(lr.fhirType(), getListId(lr), getListLink(lr), getListName(lr), getListTitle(lr), getListDesc(lr), lr.getElement()));
        } else {
          // ok, we'll see if we can resolve it from another spec
          Resource l = this.pf.context.fetchResource(null, ref);
          if (l== null && ref.matches(Constants.LOCAL_REF_REGEX)) {
            String[] p = ref.split("\\/");
            l = this.pf.context.fetchResourceById(p[0], p[1]);
          }
          if (l != null)
            list.add(new ListItemEntry(l.fhirType(), getListId(l), getListLink(l), getListName(l), getListTitle(lr), getListDesc(l), null));
        }
      }
    }

    String types = this.pf.igpkp.getProperty(r, "list-types");
    Collections.sort(list, new ListViewSorterById());
    if (types != null) {
      for (String type : types.split("\\|")) {
        if (this.pf.cu.getCanonicalResourceNames().contains(type)) {
          long start = System.currentTimeMillis();
          String html = genGridView(list, type);
          fragmentIfNN("List-" + resource.getId() + "-list-grid" + (type == null ? "" : "-" + type), html, f.getOutputNames(), start, "list-list-table", "List", lang);
        }
      }
    }

    String script = this.pf.igpkp.getProperty(r, "list-script");
    genListViews(f, r, resource, list, script, "no", null, lang);
    if (types != null) {
      for (String t : types.split("\\|")) {
        genListViews(f, r, resource, list, script, "no", t.trim(), lang);
      }
    }
    Collections.sort(list, new ListViewSorterById());
    genListViews(f, r, resource, list, script, "id", null, lang);
    if (types != null) {
      for (String t : types.split("\\|")) {
        genListViews(f, r, resource, list, script, "id", t.trim(), lang);
      }
    }
    Collections.sort(list, new ListViewSorterByName());
    genListViews(f, r, resource, list, script, "name", null, lang);
    if (types != null) {
      for (String t : types.split("\\|")) {
        genListViews(f, r, resource, list, script, "name", t.trim(), lang);
      }
    }


    // now, if the list has a package-id extension, generate the package for the list
    if (resource.hasExtension(ExtensionDefinitions.EXT_LIST_PACKAGE)) {
      Extension ext = resource.getExtensionByUrl(ExtensionDefinitions.EXT_LIST_PACKAGE);
      String id = ExtensionUtilities.readStringExtension(ext, "id");
      String name = ExtensionUtilities.readStringExtension(ext, "name");
      String dfn = Utilities.path(this.pf.tempDir, id+".tgz");
      NPMPackageGenerator gen = NPMPackageGenerator.subset(this.pf.npm, dfn, id, name, this.pf.getExecTime().getTime(), !this.settings.isPublishing());
      for (ListItemEntry i : list) {
        if (i.element != null) {
          ByteArrayOutputStream bs = new ByteArrayOutputStream();
          new org.hl7.fhir.services.elementmodel.JsonParser(this.pf.context).compose(i.element, bs, OutputStyle.NORMAL, this.pf.igpkp.getCanonical());
          gen.addFile(NPMPackageGenerator.Category.RESOURCE, i.element.fhirType()+"-"+i.element.getIdBase()+".json", bs.toByteArray());
        }
      }
      gen.finish();
      this.pf.otherFilesRun.add(Utilities.path(this.pf.tempDir, id+".tgz"));
      f.getOutputNames().add(Utilities.path(this.pf.tempDir, id+".tgz")); // for -rapido (see RapidoOutputs)
    }

  }


  public void genListViews(FetchedFile f, FetchedResource r, ListResource resource, List<ListItemEntry> list, String script, String id, String type, String lang) throws IOException, FHIRException {
    if (wantGen(r, "list-list")) {
      long start = System.currentTimeMillis();
      fragmentIfNN("List-"+resource.getId()+"-list-"+id+(type == null ? "" : "-"+type), genListView(list, "<li><a href=\"{{link}}\">{{title}}</a> {{desc}}</li>\r\n", type), f.getOutputNames(), start, "list-list", "List", lang);
    }
    if (wantGen(r, "list-list-simple")) {
      long start = System.currentTimeMillis();
      fragmentIfNN("List-"+resource.getId()+"-list-"+id+"-simple"+(type == null ? "" : "-"+type), genListView(list, "<li><a href=\"{{link}}\">{{title}}</a></li>\r\n", type), f.getOutputNames(), start, "list-list-simple", "List", lang);
    }
    if (wantGen(r, "list-list-table")) {
      long start = System.currentTimeMillis();
      fragmentIfNN("List-"+resource.getId()+"-list-"+id+"-table"+(type == null ? "" : "-"+type), genListView(list, "<tr><td><a href=\"{{link}}\">{{title}}</a></td><td>{{desc}}</td></tr>\r\n", type), f.getOutputNames(), start, "list-list-table", "List", lang);
    }
    if (script != null) {
      long start = System.currentTimeMillis();
      fragmentIfNN("List-"+resource.getId()+"-list-"+id+"-script"+(type == null ? "" : "-"+type), genListView(list, script, type), f.getOutputNames(), start, "script", "List", lang);
    }
  }

  private String genListView(List<ListItemEntry> list, String template, String type) {
    StringBuilder b = new StringBuilder();
    for (ListItemEntry i : list) {
      if (type == null || type.equals(i.getType())) {
        String s = template;
        if (s.contains("{{link}}")) {
          s = s.replace("{{link}}", i.getLink());
        }
        if (s.contains("{{name}}"))
          s = s.replace("{{name}}", i.getName());
        if (s.contains("{{id}}"))
          s = s.replace("{{id}}", i.getId());
        if (s.contains("{{title}}"))
          s = s.replace("{{title}}", i.getTitle());
        if (s.contains("{{desc}}"))
          s = s.replace("{{desc}}", i.getDesc() == null ? "" : trimPara(pf.markdownEngine.process(i.getDesc(), "List reference description")));
        b.append(s);
      }
    }
    return b.toString();
  }

  private String genGridView(List<ListItemEntry> list, String type) throws IOException {
    XhtmlNode x = new XhtmlNode(NodeType.Element, "div");
    XhtmlNode tbl = x.table("grid");
    boolean cs = gridHeader(tbl, type);
    int t = 0;
    for (ListItemEntry i : list) {
      if (type == null || type.equals(i.getType())) {
        t++;
        XhtmlNode tr = tbl.tr();
        tr.clss("data-row");
        tr.td().ah(i.link, i.getId()).tx(trunc(i.getId()));
        tr.td().tx(i.getTitle());
        tr.td().tx(i.element.getNamedChildValueSingle("version"));
        describeStatus(tr.td(), i.element);
        if (cs) {
          tr.td().tx(i.element.getNamedChildValueSingle("content"));
        }
        describeOwner(tr.td(), i.element);
        tr.td().tx(describeCopyRight(i.element.getNamedChildValueSingle("copyright"), i.element.getNamedChildValueSingle("copyrightLabel")));
        tr.td().tx(dateOnly(i.element.getNamedChildValueSingle("date")));
        describeDescription(tr.td(), i.getDesc());
      }
    }
    x.para().clss("table-filter-summary").tx("Showing "+t+" of "+t+" entries");
    x.jsSrc("assets/js/table.js");
    return new XhtmlComposer(false, true).compose(x.getChildNodes());
  }

  private void describeDescription(XhtmlNode x, String md) throws IOException {
    if (md != null) {
      String mds = md;
      if (md.length() > 100) {
        mds = md.substring(0, 99) + "\u2026";
      }
      x.attribute("title", md).markdownSimple(mds, "List reference description");
    }
  }

  private String dateOnly(String n) {
    if (n == null) {
      return "n/a";
    } else if (n.length() > 10) {
      return n.substring(0, 10);
    } else {
      return n;
    }
  }

  private String trunc(String n) {
    if (n.contains("/")) {
      n = n.substring(n.indexOf("/")+1);
    }
    if (n.length() > 20) {
      return n.substring(0, 19)+"\u2026";
    } else {
      return n;
    }
  }

  private void describeStatus(XhtmlNode x, Element element) {
    String ss = element.getExtensionString(ExtensionDefinitions.EXT_STANDARDS_STATUS);
    if (ss != null) {
      x.tx(ss);
    } else {
      x.tx(element.getNamedChildValueSingle("status"));
    }
  }

  /** the web address of the resource's contacts (the last one, if there are several) */
  private static String ownerUrl(Element element) {
    String url = null;
    for (Element tc : element.getChildrenByName("contact")) {
      if (tc != null) {
        for (Element t : tc.getChildrenByName("telecom")) {
          if ("url".equals(t.getNamedChildValueSingle("system"))) {
            url = t.getNamedChildValueSingle("value");
          }
        }
      }
    }
    return url;
  }

  private void describeOwner(XhtmlNode x, Element element) {
    if (element.hasExtension(ExtensionDefinitions.EXT_WORKGROUP)) {
      String wg = element.getExtensionString(ExtensionDefinitions.EXT_WORKGROUP);
      HL7WorkGroups.HL7WorkGroup wgo = HL7WorkGroups.find(wg);
      if (wgo == null) {
        x.tx(wg+"?");
      } else
        x.ah(wgo.getLink()).tx(wg);
    } else {
      String url = ownerUrl(element);
      String pub = element.getNamedChildValueSingle("publisher");
      if (pub == null) {
        x.ahOrNot(url).tx("n/a");
      } else {
        pub = pub.toLowerCase();
        String n = "external";
        if (Utilities.containsInList(pub, "health level seven", "health level 7", "hl7")) {
          n = "HL7";
        } else if (Utilities.containsInList(pub, "international organization for standardization", "(iso)")) {
          n = "ISO";
        } else if (Utilities.containsInList(pub, "iana")) {
          n = "IANA";
        } else if (Utilities.containsInList(pub, "world health")) {
          n = "WHO";
        } else if (Utilities.containsInList(pub, "cdc")) {
          n = "CDC";
        } else if (Utilities.containsInList(pub, "national library of medicine")) {
          n = "NLM";
        } else if (Utilities.containsInList(pub, "x12")) {
          n = "X12";
        } else if (Utilities.containsInList(pub, "national council for prescription drug programs")) {
          n = "NCPDP";
        } else if (Utilities.containsInList(pub, "national cancer institute", "(nci)")) {
          n ="NCI";
        } else if (Utilities.containsInList(pub, "national institute of standards and technology")) {
          n = "NIST";
        } else if (Utilities.containsInList(pub, "medicaid")) {
          n ="CMS";
        }
        x.ahOrNot(url, pub).tx(n);
      }
    }
  }

  private String describeCopyRight(String copyright, String label) {
    Set<String> labels = new HashSet<>();
    if (label != null) {
      labels.add(label);
    } else if (copyright != null) {
      copyright = copyright.toLowerCase();
      if (copyright.contains("(tho)") || copyright.contains("hl7 terminology") || copyright.contains("terminology.hl7")) {
        labels.add("THO");
      }
      if (copyright.contains("dicom")) {
        labels.add("DICOM");
      }
      if (copyright.contains("loinc")) {
        labels.add("LOINC");
      }
      if (copyright.contains("snomed")) {
        labels.add("SCT");
      }
      if (copyright.contains("iso.org")) {
        labels.add("ISO");
      }
      if (copyright.contains("creative commons public domain")) {
        labels.add("CC0");
      }
      if (labels.isEmpty()) {
        labels.add("other");
      }
    } else {
      labels.add("n/a");
    }
    return CommaSeparatedStringBuilder.join(",", Utilities.sorted(labels));
  }

  private String trimPara(String output) {
    if (output.startsWith("<p>") && output.endsWith("</p>\n") && !output.substring(3).contains("<p>"))
      return output.substring(0, output.length()-5).substring(3);
    else
      return output;
  }


  private String getListId(FetchedResource lr) {
    return lr.fhirType()+"/"+lr.getId();
  }

  private String getListLink(FetchedResource lr) {
    String res;
    if (lr.getResource() != null && lr.getResource().hasWebPath())
      res = lr.getResource().getWebPath();
    else
      res = pf.igpkp.getLinkFor(lr, true);
    return res;
  }

  private String getListName(FetchedResource lr) {
    if (lr.getResource() != null) {
      if (lr.getResource() instanceof CanonicalResource)
        return ((CanonicalResource)lr.getResource()).getName();
      return lr.getResource().fhirType()+"/"+lr.getResource().getId();
    }
    else {
      // well, as a non-metadata resource, we don't really have a name. We'll use the link
      return getListLink(lr);
    }
  }

  private String getListTitle(FetchedResource lr) {
    if (lr.getResource() != null) {
      if (lr.getResource() instanceof CanonicalResource)
        return ((CanonicalResource)lr.getResource()).present();
      return lr.getResource().fhirType()+"/"+lr.getResource().getId();
    }
    else {
      // well, as a non-metadata resource, we don't really have a name. We'll use the link
      return getListLink(lr);
    }
  }

  private String getListDesc(FetchedResource lr) {
    if (lr.getResource() != null) {
      if (lr.getResource() instanceof CanonicalResource)
        return ((CanonicalResource)lr.getResource()).getDescription();
      return lr.getResource().fhirType()+"/"+lr.getResource().getId();
    }
    else
      return null;
  }

  private String getListId(Resource r) {
    return r.fhirType()+"/"+r.getId();
  }

  private String getListLink(Resource r) {
    return r.getWebPath();
  }

  private String getListName(Resource r) {
    if (r instanceof CanonicalResource)
      return ((CanonicalResource) r).getName();
    return r.fhirType()+"/"+r.getId();
  }

  private String getListDesc(Resource r) {
    if (r instanceof CanonicalResource)
      return ((CanonicalResource) r).getName();
    return r.fhirType()+"/"+r.getId();
  }

  private Map<String, String> makeVars(FetchedResource r) {
    Map<String, String> map = new HashMap<String, String>();
    if (r.getResource() != null) {
      switch (r.getResource().getResourceType()) {
        case "StructureDefinition":
          StructureDefinition sd = (StructureDefinition) r.getResource();
          String url = sd.getBaseDefinition();
          StructureDefinition base = pf.context.fetchResource(StructureDefinition.class, url);
          if (base != null) {
            map.put("parent-name", base.getName());
            map.put("parent-link", base.getWebPath());
          } else {
            map.put("parent-name", "?? Unknown reference");
            map.put("parent-link", "??");
          }
          map.put("sd.Type", sd.getType());
          map.put("sd.Type-plural", Utilities.pluralize(sd.getType(), 2));
          map.put("sd.type", !sd.hasType() ? "" : sd.getType().toLowerCase());
          map.put("sd.type-plural", !sd.hasType() ? "" : Utilities.pluralize(sd.getType(), 2).toLowerCase());
          return map;
        default: return null;
      }
    } else
      return null;
  }

  /**
   * saves the resource as XML, JSON, Turtle,
   * then all 3 of those as html with embedded links to the definitions
   * then the narrative as html
   *
   * @param r
   * @throws IOException
   * @throws FHIRException
   * @throws FileNotFoundException
   * @throws Exception
   */
  private byte[] saveNativeResourceOutputs(FetchedFile f, FetchedResource r, List<PackageStep> later, RapidoNativeOutputs.ResourceRecord rec) throws FHIRException, IOException {
    int messagesBefore = r.getErrors().size();
    ByteArrayOutputStream bsj = new ByteArrayOutputStream();
    org.hl7.fhir.services.elementmodel.JsonParser jp = new org.hl7.fhir.services.elementmodel.JsonParser(this.pf.context);
    Element element = r.getElement();
    boolean embeddedIg = r.getResource() != null && r.getResource() == this.pf.publishedIg;
    Element baseElement = element;
    if (embeddedIg) {
      // H3: the base package embeds the effective base IG - per-target (R5) dependencies and a
      // definition.resource list filtered to base (R5) membership. Built on a copy of the fully
      // generated IG POJO (narrative + generated extensions) with the same helpers as the variant
      // path, then converted back to an element for the compose / per-language paths below (mirrors
      // the updateImplementationGuide() convertToElement pattern).
      ImplementationGuide baseIg = ((ImplementationGuide) r.getResource()).copy(Base.COPY_DATA);
      applyEffectiveDependsOn(baseIg, this.pf.getEffectiveBaseIg());
      filterResourceMembership(baseIg, this.pf.version);
      try {
        baseElement = convertToElement(r, baseIg);
      } catch (Exception e) {
        throw new FHIRException("Unable to build the embedded base ImplementationGuide: "+e.getMessage(), e);
      }
    }
    Element eNN = baseElement;
    jp.compose(baseElement, bsj, OutputStyle.NORMAL, this.pf.igpkp.getCanonical());
    if (!r.isCustomResource() && isLogicalAsBinary(r, element)) {
      // An instance of a logical model (a type that isn't a resource, and isn't loaded as one) is
      // loaded as a Binary, and that is how the IG refers to it: Binary/{id}. So that is what
      // goes in the packages - the instance, wrapped as a Binary, as Binary-{id}.json. (It used
      // to be written as is, named {logical type}-{id}.json - FeatureDefinition-FeatureDefinition-X.json
      // for FeatureDefinition-X.json - so the Binary the IG refers to wasn't in the package at all)
      NPMPackageGenerator.Category cat = isExample(f, r) ? NPMPackageGenerator.Category.EXAMPLE : NPMPackageGenerator.Category.RESOURCE;
      String name = "Binary-"+r.getId()+".json";
      if (includedInVersion(r, this.pf.version)) {
        byte[] bin = wrapAsBinary(r.getId(), bsj.toByteArray());
        packageEntryStep(later, rec, null, cat, name, bin);
        if (isNewML()) {
          for (String l : allLangs()) {
            Element le = this.pf.langUtils.copyToLanguage(baseElement, l, true, r.getElement().getChildValue("language"), pf.defaultTranslationLang, r.getErrors());
            ByteArrayOutputStream bsjl = new ByteArrayOutputStream();
            jp.compose(le, bsjl, OutputStyle.NORMAL, this.pf.igpkp.getCanonical());
            byte[] binl = wrapAsBinary(r.getId(), bsjl.toByteArray());
            packageEntryStep(later, rec, l, cat, name, binl);
          }
        }
      }
      for (String v : this.pf.generateVersions) {
        String ver = VersionUtilities.versionFromCode(v);
        if (!includedInVersion(r, ver)) {
          if (this.pf.cvAnalyser != null) {
            packageStep(later, rec, () -> this.pf.cvAnalyser.recordOmission(ver, r.fhirType()+"/"+r.getId()));
          }
          continue;
        }
        // a Binary is the same in every version, and the instance inside it is not a FHIR resource,
        // so there is nothing to convert
        byte[] binv = wrapAsBinary(r.getId(), bsj.toByteArray());
        packageStep(later, rec, () -> this.pf.vnpms.get(v).addFile(cat, name, binv));
      }
    } else if (!r.isCustomResource()) {
      if (includedInVersion(r, this.pf.version)) {
        NPMPackageGenerator.Category cat = isExample(f,r ) ? NPMPackageGenerator.Category.EXAMPLE : NPMPackageGenerator.Category.RESOURCE;
        String name = element.fhirTypeRoot()+"-"+r.getId()+".json";
        byte[] cnt = bsj.toByteArray();
        packageEntryStep(later, rec, null, cat, name, cnt);
        if (isNewML()) {
          for (String l : allLangs()) {
            Element le = this.pf.langUtils.copyToLanguage(baseElement, l, true, r.getElement().getChildValue("language"), pf.defaultTranslationLang, r.getErrors()); // todo: should we keep this?
            ByteArrayOutputStream bsjl = new ByteArrayOutputStream();
            jp.compose(le, bsjl, OutputStyle.NORMAL, this.pf.igpkp.getCanonical());
            byte[] cntl = bsjl.toByteArray();
            packageEntryStep(later, rec, l, cat, name, cntl);
          }
        }
      }
      for (String v : this.pf.generateVersions) {
        String ver = VersionUtilities.versionFromCode(v);
        if (!includedInVersion(r, ver)) {
          if (this.pf.cvAnalyser != null) {
            packageStep(later, rec, () -> this.pf.cvAnalyser.recordOmission(ver, r.fhirType()+"/"+r.getId()));
          }
          continue; // resource scoped out of this target version via *-inclusion (intentional membership omission)
        }
        Resource res;
        if (embeddedIg) {
          // H3: each variant package embeds the effective per-version IG - target-suffixed deps
          // (from checkIgDeps) and a target-filtered definition.resource - built on the fully
          // generated IG so narrative/generated extensions survive; convVersion then stamps the
          // target fhirVersion and packageId suffix.
          ImplementationGuide vig = ((ImplementationGuide) r.getResource()).copy(Base.COPY_DATA);
          applyEffectiveDependsOn(vig, this.pf.effectiveVersionIgs.get(v));
          filterResourceMembership(vig, v);
          res = vig;
        } else {
          res = r.hasOtherVersions() && r.getOtherVersions().containsKey(ver+"-"+r.fhirType()) ? r.getOtherVersions().get(ver+"-"+r.fhirType()).getResource() : r.getResource();
        }
        if (res != null) {
          byte[] resVer = null;
          try {
            resVer = convVersion(res.copy(Base.COPY_DATA), ver);
          } catch (Exception e) {
            String type = res.fhirType();
            String resId = res.getId();
            String msg = e.getMessage();
            packageStep(later, rec, () -> {
              System.out.println("Unable to convert "+type+"/"+resId+" to "+ver+": "+msg);
              if (this.pf.cvAnalyser != null) {
                this.pf.cvAnalyser.recordProblem(ver, type+"/"+r.getId(), msg);
              }
            });
            resVer = null;
          }
          if (resVer != null) {
            NPMPackageGenerator.Category cat = isExample(f,r ) ? NPMPackageGenerator.Category.EXAMPLE : NPMPackageGenerator.Category.RESOURCE;
            String name = element.fhirTypeRoot()+"-"+r.getId()+".json";
            byte[] cntv = resVer;
            packageStep(later, rec, () -> this.pf.vnpms.get(v).addFile(cat, name, cntv));
          }
        }
      }
      if (r.getResource() != null && r.getResource().hasUserData(UserDataNames.archetypeSource)) {
        String adlName = r.getResource().getUserString(UserDataNames.archetypeName);
        byte[] adl = r.getResource().getUserString(UserDataNames.archetypeSource).getBytes(StandardCharsets.UTF_8);
        packageStep(later, rec, () -> addFileToNpm(NPMPackageGenerator.Category.ADL, adlName, adl));
      }

    } else  if ("StructureDefinition".equals(r.fhirType())) {
      // GG 20-Feb 2025 - how can you ever get to here?
      byte[] cnt = bsj.toByteArray();
      packageStep(later, rec, () -> addFileToNpm(NPMPackageGenerator.Category.RESOURCE, element.fhirType()+"-"+r.getId()+".json", cnt));
      StructureDefinition sdt = (StructureDefinition) r.getResource().copy(Base.COPY_DATA);
      sdt.setKind(StructureDefinition.StructureDefinitionKind.RESOURCE);
      bsj = new ByteArrayOutputStream();
      new JsonParser(pf.context.getModelContext()).setOutputStyle(OutputStyle.NORMAL).compose(bsj, sdt);
      byte[] cntSd = bsj.toByteArray();
      packageStep(later, rec, () -> addFileToNpm(NPMPackageGenerator.Category.CUSTOM, "StructureDefinition-"+r.getId()+".json", cntSd));
    } else {
      byte[] cnt = bsj.toByteArray();
      packageStep(later, rec, () -> addFileToNpm(NPMPackageGenerator.Category.CUSTOM, element.fhirType()+"-"+r.getId()+".json", cnt));
      Binary bin = new Binary(pf.context.getModelContext(), "application/fhir+json");
      bin.setId(r.getId());
      bin.setContent(bsj.toByteArray());
      bsj = new ByteArrayOutputStream();
      new JsonParser(pf.context.getModelContext()).setOutputStyle(OutputStyle.NORMAL).compose(bsj, bin);
      NPMPackageGenerator.Category cat = isExample(f,r ) ? NPMPackageGenerator.Category.EXAMPLE : NPMPackageGenerator.Category.RESOURCE;
      byte[] cntBin = bsj.toByteArray();
      packageStep(later, rec, () -> addFileToNpm(cat, "Binary-"+r.getId()+".json", cntBin));
    }

    if (this.pf.module.isNoNarrative()) {
      // we don't use the narrative in these resources in _includes, so we strip it - it slows Jekyll down greatly
      eNN = (Element) baseElement.copy(Base.COPY_DATA);
      eNN.removeChild("text");
      bsj = new ByteArrayOutputStream();
      jp.compose(eNN, bsj, OutputStyle.PRETTY, this.pf.igpkp.getCanonical());
    }
    String path = Utilities.path(this.pf.tempDir, "_includes", r.fhirType()+"-"+r.getId()+".json");
    // this is included raw by the templates (e.g. layout-ai), so any liquid-like text in the resource (e.g. "{% include x.svg %}" in documentation) must not be run by Jekyll
    FileUtilities.stringToFile(wrapLiquid(new String(bsj.toByteArray(), StandardCharsets.UTF_8)), path);
    String pathEsc = Utilities.path(this.pf.tempDir, "_includes", r.fhirType()+"-"+r.getId()+".escaped.json");
    XmlEscaper.convert(path, pathEsc);
    if (rec != null) {
      nativeRecords.wrote(rec.file(), path, false);
      nativeRecords.wrote(rec.file(), pathEsc, false);
    }

    saveNativeResourceOutputFormats(f, r, element, "", rec);
    for (String lang : allLangs()) {
      Element e = (Element) element.copy(Base.COPY_DATA);
      boolean changed = this.pf.langUtils.switchLanguage(e, lang, true, r.getElement().getChildValue("language"), pf.defaultTranslationLang, r.getErrors());
      // With the multi-language template format, every language folder gets the resource's format
      // pages (X.json.html etc.), and their "Raw" and "Download" links are relative - to X.json in
      // that folder. So the raw files have to be there even when there was nothing to translate
      // (switchLanguage reports no change - a custom resource such as a FeatureDefinition, wrapped
      // as a Binary, is not marked with a language), or every one of those links is broken.
      // In the old format the language copies are written over the root files, so there, only
      // write them when the language actually changed something.
      if (changed || this.settings.isNewMultiLangTemplateFormat()) {
        saveNativeResourceOutputFormats(f, r, e, lang, rec);
      }
    }

    byte[] json = bsj.toByteArray();
    if (rec != null) {
      rec.json = json;
      rec.messages.addAll(r.getErrors().subList(messagesBefore, r.getErrors().size()));
    }
    return json;
  }


  private String generateResourceFragment(FetchedFile f, FetchedResource r, String fragExpr, String syntax, List<PublisherUtils.ElideExceptDetails> excepts, List<String> elides) throws FHIRException {
    FHIRPathEngine fpe = new FHIRPathEngine(this.pf.context);
    Base root = r.getElement();
    if (r.getLogicalElement()!=null)
      root = r.getLogicalElement();

    List<Base> fragNodes = new ArrayList<Base>();
    if (fragExpr == null)
      fragNodes.add(root);
    else {
      try {
        fragNodes = fpe.evaluate(root, fragExpr);
      } catch (Exception e) {
        e.printStackTrace();
      }
      if (fragNodes.isEmpty()) {
        f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, fragExpr, "Unable to resolve expression to fragment within resource", ValidationMessage.IssueSeverity.ERROR));
        return "ERROR Expanding Fragment";

      } else if (fragNodes.size() > 1) {
        f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, fragExpr, "Found multiple occurrences of expression within resource, and only one is allowed when extracting a fragment", ValidationMessage.IssueSeverity.ERROR));
        return "ERROR Expanding Fragment";
      }
    }
    Element e = (Element)fragNodes.get(0);
    Element jsonElement = e;

    if (!elides.isEmpty() || !excepts.isEmpty()) {
//        e = e.copy();
      for (PublisherUtils.ElideExceptDetails elideExceptDetails : excepts) {
        List<Base> baseElements = new ArrayList<Base>();
        baseElements.add(e);
        String elideBaseExpr = null;
        if (elideExceptDetails.hasBase()) {
          elideBaseExpr = elideExceptDetails.getBase();
          baseElements = fpe.evaluate(e, elideBaseExpr);
          if (baseElements.isEmpty()) {
            f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, fragExpr, "Unable to find matching base elements for elideExcept expression " + elideBaseExpr + " within fragment path ", ValidationMessage.IssueSeverity.ERROR));
            return "ERROR Expanding Fragment";
          }
        }

        String elideExceptExpr = elideExceptDetails.getExcept();
        boolean foundExclude = false;
        for (Base elideElement: baseElements) {
          for (Element child: ((Element)elideElement).getChildList()) {
            child.setElided(true);
          }
          List<Base> elideExceptElements = fpe.evaluate(elideElement, elideExceptExpr);
          if (!elideExceptElements.isEmpty())
            foundExclude = true;
          for (Base exclude: elideExceptElements) {
            ((Element)exclude).setElided(false);
          }
        }
        if (!foundExclude) {
          f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, fragExpr, "Unable to find matching exclude elements for elideExcept expression " + elideExceptExpr + (elideBaseExpr == null ? "": (" within base" + elideBaseExpr)) + " within fragment path ", ValidationMessage.IssueSeverity.ERROR));
          return "ERROR Expanding Fragment";
        }
      }

      for (String elideExpr : elides) {
        List<Base> elideElements = fpe.evaluate(e, elideExpr);
        if (elideElements.isEmpty()) {
          f.getErrors().add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, fragExpr, "Unable to find matching elements for elide expression " + elideExpr + " within fragment path ", ValidationMessage.IssueSeverity.ERROR));
          return "ERROR Expanding Fragment";
        }
        for (Base elideElment: elideElements) {
          ((Element)elideElment).setElided(true);
        }
      }

      jsonElement = trimElided(e, true);
      e = trimElided(e, false);
    }

    try {
      if (syntax.equals("xml")) {
        org.hl7.fhir.services.elementmodel.XmlParser xp = new org.hl7.fhir.services.elementmodel.XmlParser(this.pf.context);
        XmlXHtmlRenderer x = new XmlXHtmlRenderer();
        x.setPrism(true);
        xp.setElideElements(true);
        xp.setLinkResolver(this.pf.igpkp);
        xp.setShowDecorations(false);
        if (suppressId(f, r)) {
          xp.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
        }
        xp.compose(e, x);
        return x.toString();

      } else if (syntax.equals("json")) {
        JsonXhtmlRenderer j = new JsonXhtmlRenderer();
        j.setPrism(true);
        org.hl7.fhir.services.elementmodel.JsonParser jp = new org.hl7.fhir.services.elementmodel.JsonParser(this.pf.context);
        jp.setLinkResolver(this.pf.igpkp);
        jp.setAllowComments(true);
        jp.setElideElements(true);
/*        if (fragExpr != null || r.getLogicalElement() != null)
          jp.setSuppressResourceType(true);*/
        if (suppressId(f, r)) {
          jp.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
        }
        jp.compose(jsonElement, j);
        return j.toString();

      } else if (syntax.equals("ttl")) {
        org.hl7.fhir.services.elementmodel.TurtleParser ttl = new org.hl7.fhir.services.elementmodel.TurtleParser(this.pf.context);
        ttl.setLinkResolver(this.pf.igpkp);
        Turtle rdf = new Turtle();
        if (suppressId(f, r)) {
          ttl.setIdPolicy(ParserBase.IdRenderingPolicy.NotRoot);
        }
        ttl.setStyle(OutputStyle.PRETTY);
        ttl.compose(e, rdf, "");
        return rdf.toString();
        
      } else if (syntax.equals("fml")) {
        return StructureMapTools.render((StructureMap)r.getResource()).trim();
      } else
        throw new FHIRException("Unrecognized syntax: " + syntax);
    } catch (Exception except) {
      throw new FHIRException(except);
    }
  }

  /*
   Recursively removes consecutive elided elements from children of the element
   */
  private Element trimElided(Element e, boolean asJson) {
    Element trimmed = (Element)e.copy(Base.COPY_DATA);
    trimElide(trimmed, asJson);
    return trimmed;
  }

  private void trimElide(Element e, boolean asJson) {
    if (!e.hasChildren())
      return;

    boolean inElided = false;
    for (int i = 0; i < e.getChildList().size();) {
      Element child = e.getChildList().get(i);
      if (child.isElided()) {
        if (inElided) {
          // Check to see if this an elided collection item where the previous item isn't in the collection and the following item is in the collection and isn't elided
          if (asJson && i > 0 && i < e.getChildren().size()-1 && !e.getChildren().get(i-1).getName().equals(child.getName()) && !e.getChildList().get(i+1).isElided() && e.getChildList().get(i+1).getName().equals(child.getName())) {
            // Do nothing
          } else {
            e.getChildList().remove(child);
            continue;
          }
        } else
          inElided = true;
      } else {
        inElided = false;
        trimElide(child, asJson);
      }
      i++;
    }
  }

  private byte[] processCustomLiquid(DBBuilder db, byte[] content, FetchedFile f, String lang) throws FHIRException {
    if (!Utilities.existsInList(Utilities.getFileExtension(f.getPath()), "html", "md", "xml")) {
      return content;
    }

    String src = new String(content);
    if ((pageRebuild != null || regeneratingPages) && !PageRebuild.isPlainContent(src)) {
      pf.pagesWithCustomContent.add(f);
    }
    try {
      scanForValidationFragments(f, src);
    } catch (Exception e) {
      System.out.println("Error scanning for validation fragments: "+e.getMessage());
    }
    try {
      boolean changed = false;
      String[] keywords = {"sql", "fragment", "json", "class-diagram", "uml", "multi-map", "lang-fragment", "dataset"};
      for (String keyword: Arrays.asList(keywords)) {

        // a page rebuild has no database, but a lang-fragment doesn't use it: it's processed as it was in the build
        boolean process = db != null || (regeneratingPages && pf.generatingDatabase && "lang-fragment".equals(keyword));
        while (process && src.contains("{% " + keyword)) {
          int i = src.indexOf("{% " + keyword);
          String pfx = src.substring(0, i);
          src = src.substring(i + 3 + keyword.length());
          i = src.indexOf("%}");
          if (i == -1)
            throw new FHIRException("No closing '%}' for '{% '" + keyword + " in " + f.getName());
          String sfx = src.substring(i + 2);
          String arguments = src.substring(0, i).trim();

          String substitute = "";
          try {
            switch (keyword) {
              case "sql":
                if (arguments.trim().startsWith("ToData ")) {
                  substitute = processSQLData(db, arguments.substring(arguments.indexOf("ToData ") + 7), f);
                } else {
                  substitute = processSQLCommand(db, arguments, f);
                }
                break;

              case "multi-map" :
                substitute = buildMultiMap(arguments, f);
                break;

              case "lang-fragment":
                if (isNewML()) {
                  substitute = "{% include " + arguments.trim().replace(".xhtml", "") + "-" + (lang == null ? "en" : lang) + ".xhtml %}";
                } else {
                  substitute = "{% include " + arguments +" %}";
                }
                break;

              case "fragment":
                substitute = processFragment(arguments, f);
                break;

              case "json":
                substitute = processJson(arguments, f);
                break;

              case "dataset":
                substitute = processDataset(arguments, f);
                break;

              case "class-diagram":
                substitute = processClassDiagram(arguments, f);
                break;

              default:
                throw new FHIRException("Internal Error - unknown keyword "+keyword);
            }
          } catch (Exception e) {
            if (this.settings.isDebug()) {
              e.printStackTrace();
            } else {
              System.out.println("Error processing custom liquid in "+f.getName()+": " + e.getMessage());
            }
            substitute = "<p>Error processing command: "+Utilities.escapeXml(e.getMessage());
          }

          src = pfx + substitute + sfx;
          changed = true;
        }
        while (db != null && src.contains("{%! " + keyword)) {
          int i = src.indexOf("{%! " + keyword);
          String pfx = src.substring(0, i);
          src = src.substring(i + 3);
          i = src.indexOf("%}");
          String sfx = src.substring(i+2);
          src = src.substring(0, i);
          src = pfx + "{% raw %}{%"+src+"%}{% endraw %}"+ sfx;
          changed = true;
        }
      }
      while (src.contains("[[[")) {
        int i = src.indexOf("[[[");
        String pfx = src.substring(0, i);
        src = src.substring(i+3);
        i = src.indexOf("]]]");
        String sfx = src.substring(i+3);
        src = src.substring(0, i);
        src = pfx+processRefTag(db, src, f)+sfx;
        changed = true;
      }
      if (changed) {
        return src.replace("[[~[", "[[[").getBytes(StandardCharsets.UTF_8);
      } else {
        return content;
      }
    } catch (Exception e) {
      if (this.settings.isDebug()) {
        e.printStackTrace();
      } else {
        System.out.println("Error processing custom liquid in "+f.getName()+": " + e.getMessage());
      }
      return content;
    }
  }

  private void scanForValidationFragments(FetchedFile f, String html) {
    int i = 0;
    Pattern pattern = Pattern.compile(
            "<pre[^>]*\\bvalidationRule=[\"']([^\"']*)[\"'][^>]*>(.*?)</pre>",
            Pattern.DOTALL
    );
    Matcher matcher = pattern.matcher(html);

    while (matcher.find()) {
      String validationRule = matcher.group(1);
      String content = matcher.group(2);

      String path = "pre["+i+"]";
      if (validationRule.contains(":")) {
        path = validationRule.substring(validationRule.indexOf(":") + 1);
        validationRule = validationRule.substring(0, validationRule.indexOf(":"));
      }
      // Process the content
      validateFragment(f, validationRule, content, path);
      i++;
    }
  }

  private void validateFragment(FetchedFile f, String type, String content, String path) {
    String src = StringEscapeUtils.unescapeHtml4(content).trim();
    try {
      if (src.startsWith("{")) {
        org.hl7.fhir.services.elementmodel.JsonParser p = (org.hl7.fhir.services.elementmodel.JsonParser) Manager.makeParser(pf.context, FhirFormat.JSON);
        p.setupValidation(ParserBase.ValidationPolicy.QUICK);
        p.parse(src, type, false);
      } else {
        src = "<"+type+" xmlns=\"http://hl7.org/fhir\">"+src+"</"+type+">";
        DocumentBuilderFactory factory = XMLUtil.newXXEProtectedDocumentBuilderFactory();
        factory.setNamespaceAware(true);
        DocumentBuilder builder = factory.newDocumentBuilder();
        InputSource is = new InputSource(new StringReader(src));
        Document doc = builder.parse(is);
        org.w3c.dom.Element base = doc.getDocumentElement();
        org.hl7.fhir.services.elementmodel.XmlParser p = (org.hl7.fhir.services.elementmodel.XmlParser) Manager.makeParser(pf.context, FhirFormat.XML);
        p.setupValidation(ParserBase.ValidationPolicy.QUICK);
        p.parse(null, XMLUtil.getFirstChild(base), type);
      }
    } catch (Exception e) {
      f.getErrors().add(new ValidationMessage(ValidationMessage.Source.TerminologyEngine, ValidationMessage.IssueType.STRUCTURE, path, e.getMessage(), ValidationMessage.IssueSeverity.ERROR));
    }
  }

  private String processClassDiagram(String arguments, FetchedFile f) {
    try {
      JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(arguments);
      return new ClassDiagramRenderer(Utilities.path(this.pf.rootDir, "input", "diagrams"), Utilities.path(this.pf.rootDir, "temp", "diagrams"), json.asString("id"), json.asString("prefix"), this.pf.rc, null).buildClassDiagram(json);
    } catch (Exception e) {
      e.printStackTrace();
      return "<p style=\"color: maroon\"><b>"+Utilities.escapeXml(e.getMessage())+"</b></p>";
    }
  }

  private String buildMultiMap(String arguments, FetchedFile f) {
    try {
      JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(arguments);
      return new MultiMapBuilder(this.pf.rc).buildMap(json);
    } catch (Exception e) {
      e.printStackTrace();
      return "<p style=\"color: maroon\"><b>"+Utilities.escapeXml(e.getMessage())+"</b></p>";
    }
  }

  private String processRefTag(DBBuilder db, String src, FetchedFile f) throws IOException {
    StringPair ref = processReferenceTag(src);
    if (ref == null) {
      // use [[~[ so we don't get stuck in a loop
      return "[[~["+src+"]]]";
    } else if (ref.getValue() == null) {
      return ref.getName();
    } else {
      return "<a href=\""+ref.getValue()+"\">"+Utilities.escapeXml(ref.getName())+"</a>";
    }
  }

  public StringPair processReferenceTag(String src) throws IOException {
    boolean named = false;
    if (src.endsWith("'")) {
      named = true;
      src = src.substring(0, src.length()-1);
    }
    if (Utilities.existsInList(src, "$ver")) {
      switch (src) {
        case "$ver": return new StringPair(this.pf.businessVersion, null);
      }
    } else if (Utilities.isAbsoluteUrl(src)) {
      try {
        CanonicalResource cr = (CanonicalResource) this.pf.context.fetchResource(Resource.class, src);
        if (cr != null && cr.hasWebPath()) {
          return new StringPair(cr.present(), cr.getWebPath());
        }
      } catch (Exception e) {
      }
    } else {
      for (FetchedFile f1 : this.pf.fileList) {
        for (FetchedResource r : f1.getResources()) {
          if (r.getResource() instanceof CanonicalResource) {
            CanonicalResource cr = (CanonicalResource) r.getResource();
            if (src.equalsIgnoreCase(cr.getName()) && cr.hasWebPath()) {
              return  new StringPair(cr.present(), cr.getWebPath());
            }
          }
        }
      }
      try {
        StructureDefinition sd = this.pf.context.fetchTypeDefinition(src);
        if (sd != null) {
          return new StringPair(sd.present(), sd.getWebPath());
        }
      } catch (Exception e) {
        // nothing
      }
    }
    for (RelatedIG rig : this.pf.relatedIGs) {
      if (rig.getId().equals(src) && rig.getWebLocation() != null) {
        return new StringPair(rig.getTitle(), rig.getWebLocation());
      }
    }
    for (PublisherUtils.LinkedSpecification lspec : pf.linkSpecMaps) {
      JsonObject item = null;
      for (JsonObject t : lspec.getIndex().getJsonObjects("files")) {
        if (src.equals(t.asString("id")) || src.equals(t.asString("url")) || src.equals(t.asString("type"))) {
          item = t;
          break;
        }
        if ("specialization".equals(t.asString("derivation")) && t.has("type") && t.asString("type").endsWith("StructureDefinition/"+src)) {
          item = t;
          break;
        }
      }
      if (item != null) {
        JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(lspec.getNpm().load("package", item.asString("filename")));
        String page = null;
        if (json.has("extension")) {
          for (JsonObject ext : json.getJsonObjects("extension")) {
            if ("http://hl7.org/fhir/tools/StructureDefinition/web-source".equals(ext.asString("url"))) {
              page = ext.asString("valueUrl");
              break;
            }
          }
        }
        String name = Utilities.escapeXml(named ? src : json.has("name") ? json.asString("name") : json.asString("title"));
        if (page == null) {
          page = lspec.getSpm().getPath(json.asString("url"), null, json.asString("resourceType"), json.asString("id"));
        }
        return  new StringPair(name, page);
      }
    }
    return null;
  }


  private String processSQLCommand(DBBuilder db, String src, FetchedFile f) throws FHIRException, IOException {
    long start = System.currentTimeMillis();
    String output = db == null ? "<span style=\"color: maroon\" data-fhir=\"generated\">No SQL this build</span>" : db.processSQL(src);
    int i = this.pf.sqlIndex++;
    fragment("sql-"+i+"-fragment", output, f.getOutputNames(), start, "sql", "SQL", null);
    return "{% include sql-"+i+"-fragment.xhtml %}";
  }

  private String processDataset(String arguments, FetchedFile f) throws FHIRException, IOException {
    String[] params = arguments.split(" ");
    DataSetInformation dsi = null;
    for (DataSetInformation t : pf.dataSets) {
      if (t.name().equals(params[1])) {
        dsi = t;
      }
    }
    if (dsi == null) {
      throw new Error("Unable to find dataset "+params[1]);
    }
    return dsi.buildFragment(params[0]);
  }

  private String processJson(String arguments, FetchedFile f) throws FHIRException, IOException {
    long start = System.currentTimeMillis();
    String cnt = null;
    try {
      String args = arguments.trim();
      File src = ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(this.settings.getConfigFile()), args.substring(0, args.indexOf(" ")).trim()));
      File tsrc = ManagedFileAccess.file(Utilities.path(FileUtilities.getDirectoryForFile(this.settings.getConfigFile()), args.substring(args.indexOf(" ")+1).trim()));

      JsonObject json = org.hl7.fhir.utilities.json.parser.JsonParser.parseObject(src);
      LiquidEngine liquid = new LiquidEngine(this.pf.context, this.pf.rc.getServices());
      LiquidEngine.LiquidDocument template = liquid.parse(FileUtilities.fileToString(tsrc), tsrc.getAbsolutePath());
      BaseJsonWrapper base = new BaseJsonWrapper(json);
      cnt = liquid.evaluate(template, base, this).trim();
    } catch (Exception e) {
      XhtmlNode p = new XhtmlNode(NodeType.Element, "p");
      p.tx(e.getMessage());
      cnt = new XhtmlComposer(false, true).compose(p);
    }
    int i = this.pf.sqlIndex++;
    fragment("json-"+i+"-fragment", "\r\n"+cnt, f.getOutputNames(), start, "json", "page", null);
    return "{% include json-"+i+"-fragment.xhtml %}";
  }

  private String processFragment(String arguments, FetchedFile f) throws FHIRException {
    int firstSpace = arguments.indexOf(" ");
    int secondSpace = arguments.indexOf(" ",firstSpace + 1);
    if (firstSpace == -1)
      throw new FHIRException("Fragment syntax error: syntax must be '[ResourceType]/[id] [syntax] [filters]'.  Found: " + arguments + "\r\n in file " + f.getName());
    String reference = arguments.substring(0, firstSpace);
    String format = (secondSpace == -1) ? arguments.substring(firstSpace) : arguments.substring(firstSpace, secondSpace);
    format = format.trim().toLowerCase();
    String filters = (secondSpace == -1) ? "" : arguments.substring(secondSpace).trim();
    Pattern refPattern = Pattern.compile("^([A-Za-z]+)\\/([A-Za-z0-9\\-\\.]{1,64})$");
    Matcher refMatcher = refPattern.matcher(reference);
    if (!refMatcher.find())
      throw new FHIRException("Fragment syntax error: Referenced instance must be expressed as [ResourceType]/[id].  Found " + reference + " in file " + f.getName());
    String type = refMatcher.group(1);
    String id = refMatcher.group(2);
    FetchedResource r = fetchByResource(type, id);
    if (r == null)
      throw new FHIRException(("Unable to find fragment resource " + reference + " pointed to in file " + f.getName()));
    if (!format.equals("xml") && !format.equals("json") && !format.equals("ttl") && !format.equals("fml"))
      throw new FHIRException("Unrecognized fragment format " + format + " - expecting 'xml', 'json', 'fml', or 'ttl' in file " + f.getName());

    Pattern filterPattern = Pattern.compile("(BASE:|EXCEPT:|ELIDE:)");
    Matcher filterMatcher = filterPattern.matcher(filters);
    String remainingFilters = filters;
    String base = null;
    List<String> elides = new ArrayList<>();
    List<String> includes = new ArrayList<>();
    List<PublisherUtils.ElideExceptDetails> excepts = new ArrayList<>();
    PublisherUtils.ElideExceptDetails currentExcept = null;
    boolean matches = filterMatcher.find();
    if (!matches && !filters.isEmpty())
      throw new FHIRException("Unrecognized filters in fragment: " + filters + " in file " + f.getName());
    while (matches) {
      String filterType = filterMatcher.group(0);
      String filterText = "";
      int start = remainingFilters.indexOf(filterType) + filterType.length();
      matches = filterMatcher.find();
      if (matches) {
        String nextTag = filterMatcher.group(0);
        filterText = remainingFilters.substring(start, remainingFilters.indexOf(nextTag, start)).trim();
        remainingFilters = remainingFilters.substring(remainingFilters.indexOf(nextTag, start));
      } else {
        filterText = remainingFilters.substring(start).trim();
        remainingFilters = "";
      }
      switch (filterType) {
        case "BASE:":
          if (currentExcept==null) {
            if (base != null)
              throw new FHIRException("Cannot have more than one BASE: declaration in fragment definition - " + filters + " in file " + f.getName());
            base = filterText;
          } else {
            if (currentExcept.hasBase())
              throw new FHIRException("Cannot have more than one BASE: declaration for an Except - " + filters + " in file " + f.getName());
            currentExcept.setBase(filterText);
          }
          break;
        case "EXCEPT:":
          currentExcept = new PublisherUtils.ElideExceptDetails(filterText);
          excepts.add(currentExcept);
          break;
        default: // "ELIDE:"
          elides.add(filterText);
      }
    }

    return generateResourceFragment(f, r, base, format, excepts, elides);
  }

  private String processSQLData(DBBuilder db, String src, FetchedFile f) throws FHIRException, IOException {
    long start = System.currentTimeMillis();

    if (db == null) {
      return "<span style=\"color: maroon\">No SQL this build</span>";
    }

    String[] parts = src.trim().split("\\s+", 2);
    String fileName = parts[0];
    String sql = parts[1];

    try {
      String json = db.executeQueryToJson(sql);
      String outputPath = Utilities.path(this.pf.tempDir, "_data", fileName + ".json");
      FileUtilities.stringToFile(json, outputPath);
      return "{% assign " + fileName + " = site.data." + fileName + " %}";
    } catch (Exception e) {
      return "<span style=\"color: maroon\">Error processing SQL: " + Utilities.escapeXml(e.getMessage()) + "</span>";
    }
  }


  private void generateFragmentUsage() throws IOException {
    log("Generate fragment-usage-analysis.csv");
    StringBuilder b = new StringBuilder();
    b.append("Fragment");
    b.append(",");
    b.append("Count");
    b.append(",");
    b.append("Time (ms)");
    b.append(",");
    b.append("Size (bytes)");
    if (settings.isTrackFragments()) {
      b.append(",");
      b.append("Used?");
    }
    b.append("\r\n");
    for (String n : Utilities.sorted(pf.fragmentUses.keySet())) {
      if (pf.fragmentUses.get(n).used) {
        b.append(n);
        b.append(",");
        pf.fragmentUses.get(n).produce(b);
        b.append("\r\n");
      }
    }
    for (String n : Utilities.sorted(pf.fragmentUses.keySet())) {
      if (!pf.fragmentUses.get(n).used) {
        b.append(n);
        b.append(",");
        pf.fragmentUses.get(n).produce(b);
        b.append("\r\n");
      }
    }
    FileUtilities.stringToFile(b.toString(), Utilities.path(pf.outputDir, "fragment-usage-analysis.csv"));
  }

  private void generatePackageVersion(String filename, String ver) throws IOException {
    NpmPackageVersionConverter self = new NpmPackageVersionConverter(filename, Utilities.path(FileUtilities.getDirectoryForFile(filename), pf.packageId()+"."+ver+".tgz"), ver, pf.packageId()+"."+ver, pf.context);
    self.execute();
    for (String s : self.getErrors()) {
      pf.errors.add(new ValidationMessage(ValidationMessage.Source.Publisher, ValidationMessage.IssueType.EXCEPTION, "ImplementationGuide", "Error creating "+ver+" package: "+s, ValidationMessage.IssueSeverity.ERROR));
    }
  }


  private String addLangFolderToFilename(String path, String lang) throws IOException {
    int index = path.lastIndexOf(File.separator);
    if (index < 1) {
      return path; // that's actually an error
    } else {
      return Utilities.path(path.substring(0, index),lang, path.substring(index+1));
    }
  }


  private byte[] loadTranslationSource(FetchedFile f, String l) throws IOException, FileNotFoundException {
    byte[] src;
    if (this.pf.defaultTranslationLang.equals(l)) {
      src = f.getSource();
    } else {
      File ff = null;
      for (String ts : this.pf.translationSourcesFor(l)) {
        File t = ManagedFileAccess.file(Utilities.path(this.pf.rootDir, ts, f.getLoadPath()));
        if (t.exists()) {
          ff = t;
          f.setTranslation(l, true);
          break;
        }
      }
      if (ff != null) {
        src = FileUtilities.fileToBytes(ff);
      } else {
        src = f.getSource();
      }
    }
    return src;
  }

  private String genContainedIndex(FetchedResource r, List<StringPair> clist, String lang) {
    StringBuilder b = new StringBuilder();
    if (clist.size() > 0) {
      b.append("<ul data-fhir=\"generated\">\r\n");
      for (StringPair sp : clist) {
        b.append("<li><a href=\""+sp.getValue()+"\">"+Utilities.escapeXml(sp.getName())+"</a></li>\r\n");
      }
      b.append("</ul>\r\n");
    }
    return b.toString();
  }

  private byte[] stripFrontMatter(byte[] source) {
    String src = new String(source, StandardCharsets.UTF_8);
    if (src.startsWith("---")) {
      String t = src.substring(3);
      int i = t.indexOf("---");
      if (i >= 0) {
        src = t.substring(i+3);
      }
    }
    return src.getBytes(StandardCharsets.UTF_8);
  }


  private ProvenanceDetails processProvenanceForBundle(FetchedFile f, String path, Element r) throws Exception {
    Provenance pv = (Provenance) convertFromElement(r);
    ProvenanceDetails pd = processProvenance(path, pv);

    for (Reference entity : pv.getTargetList()) {
      String ref = entity.getReference();
      FetchedResource target = getResourceForRef(f, ref);
      String p, d;
      if (target == null) {
        p = null;
        d = entity.hasDisplay() ? entity.getDisplay() : ref;
      } else {
        p = this.pf.igpkp.getLinkFor(target, true);
        d = target.getTitle() != null ? target.getTitle() : entity.hasDisplay() ? entity.getDisplay() : ref;
      }
      pd.getTargets().add(pd.new ProvenanceDetailsTarget(p, d));
    }
    return pd;
  }


  /**
   * None of the fragments presently generated include {{ }} liquid tags. So any
   * liquid tags found in the fragments are actually what should be displayed post-jekyll.
   * So we're going to globally escape them here. If any fragments want to include actual
   * Jekyll tags, we'll have to do something much harder.
   *
   * see https://stackoverflow.com/questions/24102498/escaping-double-curly-braces-inside-a-markdown-code-block-in-jekyll
   *
   * @return
   */
  private String wrapLiquid(String content) {
    return "{% raw %}"+content+"{% endraw %}";
  }



  private String pageWrap(String content, String title) {
    return "<html lang=\"en\">\r\n"+
            "<head>\r\n"+
            "  <meta http-equiv=\"Content-Type\" content=\"text/html; charset=utf-8\"/>\r\n"+
            "  <title>"+title+"</title>\r\n"+
            "  <link rel=\"stylesheet\" href=\"fhir.css\"/>\r\n"+
            "</head>\r\n"+
            "<body>\r\n"+
            content+
            "</body>\r\n"+
            "</html>\r\n";
  }

  private void saveCSList(String name, List<CodeSystem> cslist, DBBuilder db, int view) throws Exception {
    StringBuilder b = new StringBuilder();
    JsonObject json = new JsonObject();
    JsonArray items = new JsonArray();
    json.add("codeSystems", items);

    b.append("URL,Version,Status,OIDs,Name,Title,Description,Used\r\n");

    for (CodeSystem cs : cslist) {

      JsonObject item = new JsonObject();
      items.add(item);
      item.add("url", cs.getUrl());
      item.add("version", cs.getVersion());
      if (cs.hasStatus()) {
        item.add("status", cs.getStatus().toCode());
      }
      item.add("name", cs.getName());
      item.add("title", cs.getTitle());
      item.add("description", preProcessMarkdown(cs.getDescription()));

      Set<String> oids = TerminologyUtilities.listOids(cs);
      if (!oids.isEmpty()) {
        JsonArray oidArr = new JsonArray();
        item.add("oids", oidArr);
        for (String s : oids) {
          oidArr.add(s);
        }
      }
      Set<Resource> rl = (Set<Resource>) cs.getUserData(UserDataNames.pub_xref_used);
      Set<String> links = new HashSet<>();
      if (rl != null) {
        JsonObject uses = new JsonObject();
        item.add("uses", uses);
        for (Resource r : rl) {
          String title = (r instanceof CanonicalResource) ? ((CanonicalResource) r).present() : r.fhirType()+"/"+r.getIdBase();
          String link = r.getWebPath();
          links.add(r.fhirType()+"/"+r.getIdBase());
          if (link != null) {
            if (!item.has(link)) {
              item.add(link, title);
            } else if (!item.asString(link).equals(title)) {
              log("inconsistent link info for "+link+": already "+item.asString(link)+", now "+title);
            }
          }
        }
      }

      if (db != null) {
        db.addToCSList(view, cs, oids, rl);
      }

      b.append(cs.getUrl());
      b.append(",");
      b.append(cs.getVersion());
      b.append(",");
      if (cs.hasStatus()) {
        b.append(cs.getStatus().toCode());
      } else {
        b.append("");
      }
      b.append(",");
      b.append(oids.isEmpty() ? "" : "\""+CommaSeparatedStringBuilder.join(",", oids)+"\"");
      b.append(",");
      b.append(Utilities.escapeCSV(cs.getName()));
      b.append(",");
      b.append(Utilities.escapeCSV(cs.getTitle()));
      b.append(",");
      b.append("\""+Utilities.escapeCSV(cs.getDescription())+"\"");
      b.append(",");
      b.append(links.isEmpty() ? "" : "\""+CommaSeparatedStringBuilder.join(",", links)+"\"");
      b.append("\r\n");
    }
    FileUtilities.stringToFile(b.toString(), Utilities.path(pf.tempDir, name+".csv"));
    pf.otherFilesRun.add(Utilities.path(pf.tempDir, name+".csv"));
    org.hl7.fhir.utilities.json.parser.JsonParser.compose(json, ManagedFileAccess.file(Utilities.path(pf.tempDir, name+".json")), true);
    pf.otherFilesRun.add(Utilities.path(pf.tempDir, name+".json"));
  }


  public static Set<String> listVSSystems(IWorkerContext ctxt, ValueSet vs) {
    Set<String> systems = new HashSet<>();
    for (ValueSet.ConceptSetComponent inc : vs.getCompose().getIncludeList()) {
      for (CanonicalType ct : inc.getValueSetList()) {
        ValueSet vsr = ctxt.findTxResource(ValueSet.class, ct.asStringValue(), ExtensionUtilities.getVersionResolutionRules(ct), null, vs);
        if (vsr != null) {
          systems.addAll(listVSSystems(ctxt, vsr));
        }
      }
      if (inc.hasSystem()) {
        systems.add(inc.getSystem());
      }
    }
    return systems;
  }


  private void saveVSList(String name, List<ValueSet> vslist, DBBuilder db, int view) throws Exception {
    StringBuilder b = new StringBuilder();
    JsonObject json = new JsonObject();
    JsonArray items = new JsonArray();
    json.add("codeSystems", items);

    b.append("URL,Version,Status,OIDs,Name,Title,Description,Uses,Used,Sources\r\n");

    for (ValueSet vs : vslist) {

      JsonObject item = new JsonObject();
      items.add(item);
      item.add("url", vs.getUrl());
      item.add("version", vs.getVersion());
      if (vs.hasStatus()) {
        item.add("status", vs.getStatus().toCode());
      }
      item.add("name", vs.getName());
      item.add("title", vs.getTitle());
      item.add("description", preProcessMarkdown(vs.getDescription()));

      Set<String> used = listVSSystems(pf.context, vs);
      if (!used.isEmpty()) {
        JsonArray sysdArr = new JsonArray();
        item.add("systems", sysdArr);
        for (String s : used) {
          sysdArr.add(s);
        }
      }

      Set<String> oids = TerminologyUtilities.listOids(vs);
      if (!oids.isEmpty()) {
        JsonArray oidArr = new JsonArray();
        item.add("oids", oidArr);
        for (String s : oids) {
          oidArr.add(s);
        }
      }

      Set<String> sources = (Set<String>) vs.getUserData(UserDataNames.pub_xref_sources);
      if (!oids.isEmpty()) {
        JsonArray srcArr = new JsonArray();
        item.add("sources", srcArr);
        for (String s : oids) {
          srcArr.add(s);
        }
      }

      Set<Resource> rl = (Set<Resource>) vs.getUserData(UserDataNames.pub_xref_used);
      Set<String> links = new HashSet<>();
      if (rl != null) {
        JsonObject uses = new JsonObject();
        item.add("uses", uses);
        for (Resource r : rl) {
          String title = (r instanceof CanonicalResource) ? ((CanonicalResource) r).present() : r.fhirType()+"/"+r.getIdBase();
          String link = r.getWebPath();
          links.add(r.fhirType()+"/"+r.getIdBase());
          item.add(link,  title);
        }
      }

      if (db != null) {
        db.addToVSList(view, vs, oids, used, sources, rl);
      }

      b.append(vs.getUrl());
      b.append(",");
      b.append(vs.getVersion());
      b.append(",");
      if (vs.hasStatus()) {
        b.append(vs.getStatus().toCode());
      } else {
        b.append("");
      }
      b.append(",");
      b.append(oids.isEmpty() ? "" : "\""+CommaSeparatedStringBuilder.join(",", oids)+"\"");
      b.append(",");
      b.append(Utilities.escapeCSV(vs.getName()));
      b.append(",");
      b.append(Utilities.escapeCSV(vs.getTitle()));
      b.append(",");
      b.append("\""+Utilities.escapeCSV(vs.getDescription())+"\"");
      b.append(",");
      b.append(links.isEmpty() ? "" : "\""+CommaSeparatedStringBuilder.join(",", links)+"\"");
      b.append(",");
      b.append(sources.isEmpty() ? "" : "\""+CommaSeparatedStringBuilder.join(",", sources)+"\"");
      b.append("\r\n");
    }
    FileUtilities.stringToFile(b.toString(), Utilities.path(pf.tempDir, name+".csv"));
    pf.otherFilesRun.add(Utilities.path(pf.tempDir, name+".csv"));
    org.hl7.fhir.utilities.json.parser.JsonParser.compose(json, ManagedFileAccess.file(Utilities.path(pf.tempDir, name+".json")), true);
    pf.otherFilesRun.add(Utilities.path(pf.tempDir, name+".json"));
  }


  private List<DependencyAnalyser.ArtifactDependency> makeDependencies() {
    DependencyAnalyser analyser = new DependencyAnalyser(pf.context);
    for (FetchedFile f : pf.fileList) {
      f.start("makeDependencies");
      try {
        for (FetchedResource r : f.getResources()) {
          if (r.getResource() != null && r.getResource() != null) {
            analyser.analyse(r.getResource());
          }
        }
      } finally {
        f.finish("makeDependencies");
      }
    }
    this.pf.dependencyList = analyser.getList();
    return analyser.getList();
  }


  private String relatedIgsList() throws IOException {
    Map<RelatedIG.RelatedIGRole, List<RelatedIG>> roles = new HashMap<>();
    for (RelatedIG ig : pf.relatedIGs) {
      if (!roles.containsKey(ig.getRole())) {
        roles.put(ig.getRole(), new ArrayList<>());
      }
      roles.get(ig.getRole()).add(ig);
    }
    XhtmlNode x = new XhtmlNode(NodeType.Element);
    XhtmlNode ul = x.ul();
    for (RelatedIG.RelatedIGRole r : roles.keySet()) {
      XhtmlNode li = ul.li();
      li.tx(r.toDisplay(roles.get(r).size() > 1));
      boolean first = true;
      for (RelatedIG ig : roles.get(r)) {
        if (first) {
          li.tx(": ");
          first = false;
        } else {
          li.tx(", ");
        }
        li.ahOrNot(ig.getWebLocation()).tx(ig.getId());
        if (ig.getTitle() != null) {
          li.tx(" (");
          li.tx(ig.getTitle());
          li.tx("}");
        }
      }
    }
    return new XhtmlComposer(false, true).compose(ul);
  }

  private String relatedIgsTable() throws IOException {
    if (pf.relatedIGs.isEmpty()) {
      return "";
    }
    XhtmlNode x = new XhtmlNode(NodeType.Element);
    XhtmlNode tbl = x.table("grid");
    XhtmlNode tr = tbl.tr();
    tr.th().b().tx("ID");
    tr.th().b().tx("Title");
    tr.th().b().tx("Role");
    tr.th().b().tx("Version");
    for (RelatedIG ig : pf.relatedIGs) {
      tr = tbl.tr();
      tr.td().ahOrNot(ig.getWebLocation()).tx(ig.getId());
      tr.td().tx(ig.getTitle());
      tr.td().tx(ig.getRoleCode());
      tr.td().tx(ig.getNpm() == null ? "??" : ig.getNpm().version());
    }
    return new XhtmlComposer(false, true).compose(tbl);
  }


  private void populateCustomResourceEntry(FetchedResource r, JsonObject item, Object object) throws Exception {
    Element e = r.getElement();
//      item.add("layout-type", "canonical");
    if (e.getChildren("url").size() == 1) {
      item.add("url", e.getNamedChildValueSingle("url"));
    }
    if (e.hasChildren("identifier")) {
      List<String> ids = new ArrayList<String>();
      for (Element id : e.getChildren("identifier")) {
        if (id.hasChild("value")) {
          ids.add(pf.dr.displayDataType(ResourceWrapper.forType(pf.cu, id)));
        }
      }
      if (!ids.isEmpty()) {
        item.add("identifiers", String.join(", ", ids));
      }
    }
    if (e.getChildren("version").size() == 1) {
      item.add("version", e.getNamedChildValueSingle("version"));
    }
    if (e.getChildren("name").size() == 1) {
      item.add("name", e.getNamedChildValueSingle("name"));
    }
    if (e.getChildren("title").size() == 1) {
      item.add("title", e.getNamedChildValueSingle("title"));
//        addTranslationsToJson(item, "title", e.getNamedChild("title"), false);
    }
    if (e.getChildren("experimental").size() == 1) {
      item.add("experimental", e.getNamedChildValueSingle("experimental"));
    }
    if (e.getChildren("date").size() == 1) {
      item.add("date", e.getNamedChildValueSingle("date"));
    }
    if (e.getChildren("description").size() == 1) {
      item.add("description", preProcessMarkdown(e.getNamedChildValueSingle("description")));
//        addTranslationsToJson(item, "description", e.getNamedChild("description"), false);
    }

//      if (cr.hasUseContext() && !containedCr) {
//        List<String> contexts = new ArrayList<String>();
//        for (UsageContext uc : cr.getUseContext()) {
//          String label = dr.displayDataType(uc.getCode());
//          if (uc.hasValueCodeableConcept()) {
//            String value = dr.displayDataType(uc.getValueCodeableConcept());
//            if (value!=null) {
//              contexts.add(label + ":\u00A0" + value);
//            }
//          } else if (uc.hasValueQuantity()) {
//            String value = dr.displayDataType(uc.getValueQuantity());
//            if (value!=null)
//              contexts.add(label + ":\u00A0" + value);
//          } else if (uc.hasValueRange()) {
//            String value = dr.displayDataType(uc.getValueRange());
//            if (!value.isEmpty())
//              contexts.add(label + ":\u00A0" + value);
//
//          } else if (uc.hasValueReference()) {
//            String value = null;
//            String reference = null;
//            if (uc.getValueReference().hasReference()) {
//              reference = uc.getValueReference().getReference().contains(":") ? "" : igpkp.getCanonical() + "/";
//              reference += uc.getValueReference().getReference();
//            }
//            if (uc.getValueReference().hasDisplay()) {
//              if (reference != null)
//                value = "[" + uc.getValueReference().getDisplay() + "](" + reference + ")";
//              else
//                value = uc.getValueReference().getDisplay();
//            } else if (reference!=null)
//              value = "[" + uc.getValueReference().getReference() + "](" + reference + ")";
//            else if (uc.getValueReference().hasIdentifier()) {
//              String idLabel = dr.displayDataType(uc.getValueReference().getIdentifier().getType());
//              value = idLabel!=null ? label + ":\u00A0" + uc.getValueReference().getIdentifier().getValue() : uc.getValueReference().getIdentifier().getValue();
//            }
//            if (value != null)
//              contexts.add(value);
//          } else if (uc.hasValue()) {
//            throw new FHIRException("Unsupported type for UsageContext.value - " + uc.getValue().fhirType());
//          }
//        }
//        if (!contexts.isEmpty())
//          item.add("contexts", String.join(", ", contexts));
//      }
//      if (cr.hasJurisdiction() && !containedCr) {
//        File flagDir = new File(tempDir + "/assets/images");
//        if (!flagDir.exists())
//          flagDir.mkdirs();
//        JsonArray jNodes = new JsonArray();
//        item.add("jurisdictions", jNodes);
//        ValueSet jvs = context.fetchResource(ValueSet.class, "http://hl7.org/fhir/ValueSet/jurisdiction");
//        for (CodeableConcept cc : cr.getJurisdiction()) {
//          JsonObject jNode = new JsonObject();
//          jNodes.add(jNode);
//          ValidationResult vr = jvs==null ? null : context.validateCode(new ValidationOptions(FhirPublication.R5, "en-US"),  cc, jvs);
//          if (vr != null && vr.asCoding()!=null) {
//            Coding cd = vr.asCoding();
//            jNode.add("code", cd.getCode());
//            if (cd.getSystem().equals("http://unstats.un.org/unsd/methods/m49/m49.htm") && cd.getCode().equals("001")) {
//              jNode.add("name", "International");
//              jNode.add("flag", "001");
//            } else if (cd.getSystem().equals("urn:iso:std:iso:3166")) {
//              String code = translateCountryCode(cd.getCode()).toLowerCase();
//              jNode.add("name", displayForCountryCode(cd.getCode()));
//              File flagFile = new File(vsCache + "/" + code + ".svg");
//              if (!flagFile.exists() && !ignoreFlags.contains(code)) {
//                URL url2 = new URL("https://flagcdn.com/" + shortCountryCode.get(code.toUpperCase()).toLowerCase() + ".svg");
//                try {
//                  InputStream in = url2.openStream();
//                  Files.copy(in, Paths.get(flagFile.getAbsolutePath()));
//                } catch (Exception e2) {
//                  ignoreFlags.add(code);
//                  System.out.println("Unable to access " + url2 + " or " + url2+" ("+e2.getMessage()+")");
//                }
//              }
//              if (flagFile.exists()) {
//                FileUtils.copyFileToDirectory(flagFile, flagDir);
//                jNode.add("flag", code);
//              }
//            } else if (cd.getSystem().equals("urn:iso:std:iso:3166:-2")) {
//              String code = cd.getCode();
//              String[] codeParts = cd.getCode().split("-");
//              jNode.add("name", displayForStateCode(cd.getCode()) + " (" + displayForCountryCode(codeParts[0]) + ")");
//              File flagFile = new File(vsCache + "/" + code + ".svg");
//              if (!flagFile.exists()) {
//                URL url = new URL("http://flags.ox3.in/svg/" + codeParts[0].toLowerCase() + "/" + codeParts[1].toLowerCase() + ".svg");
//                try (InputStream in = url.openStream()) {
//                  Files.copy(in, Paths.get(flagFile.getAbsolutePath()));
//                } catch (Exception e) {
//                  // If we can't find the file, that's ok.
//                }
//              }
//              if (flagFile.exists()) {
//                FileUtils.copyFileToDirectory(flagFile, flagDir);
//                jNode.add("flag", code);
//              }
//            }
//          } else {
//            jNode.add("name", dr.displayDataType(cc));
//          }
//        }
//      }

    if (e.getChildren("purpose").size() == 1) {
      item.add("purpose", ProfileUtilities.processRelativeUrls(e.getNamedChildValueSingle("purpose"), "", pf.igpkp.specPath(), pf.context.getResourceNames(), pf.specMaps.get(0).listTargets(), pageTargets(), false));
//        addTranslationsToJson(item, "purpose", e.getNamedChild("purpose"), false);
    }
    if (e.getChildren("status").size() == 1) {
      item.add("status", e.getNamedChildValueSingle("status"));
    }
    if (e.getChildren("copyright").size() == 1) {
      item.add("copyright", ProfileUtilities.processRelativeUrls(e.getNamedChildValueSingle("copyright"), "", pf.igpkp.specPath(), pf.context.getResourceNames(), pf.specMaps.get(0).listTargets(), pageTargets(), false));
//        addTranslationsToJson(item, "description", e.getNamedChild("description"), false);
    }

//      if (pcr!=null && pcr.hasExtension(ExtensionDefinitions.EXT_FMM_LEVEL)) {
//        IntegerType fmm = pcr.getExtensionByUrl(ExtensionDefinitions.EXT_FMM_LEVEL).getValueIntegerType();
//        item.add("fmm", fmm.asStringValue());
//        if (fmm.hasExtension(ExtensionDefinitions.EXT_FMM_DERIVED)) {
//          String derivedFrom = "FMM derived from: ";
//          for (Extension ext: fmm.getExtensionsByUrl(ExtensionDefinitions.EXT_FMM_DERIVED)) {
//            derivedFrom += "\r\n" + ext.getValueCanonicalType().asStringValue();
//          }
//          item.add("fmmSource", derivedFrom);
//        }
//      }
//      List<String> keywords = new ArrayList<String>();
//      if (r.getResource() instanceof StructureDefinition) {
//        StructureDefinition sd = (StructureDefinition)r.getResource();
//        if (sd.hasKeyword()) {
//          for (Coding coding : sd.getKeyword()) {
//            String value = dr.displayDataType(coding);
//            if (value != null)
//              keywords.add(value);
//          }
//        }
//      } else if (r.getResource() instanceof CodeSystem) {
//        CodeSystem cs = (CodeSystem)r.getResource();
//        for (Extension e : cs.getExtensionsByUrl(ExtensionDefinitions.EXT_CS_KEYWORD)) {
//          keywords.add(e.getValueStringType().asStringValue());
//        }
//      } else if (r.getResource() instanceof ValueSet) {
//        ValueSet vs = (ValueSet)r.getResource();
//        for (Extension e : vs.getExtensionsByUrl(ExtensionDefinitions.EXT_VS_KEYWORD)) {
//          keywords.add(e.getValueStringType().asStringValue());
//        }
//      }
//      if (!keywords.isEmpty())
//        item.add("keywords", String.join(", ", keywords));
//
//
    org.hl7.fhir.igtools.renderers.StatusRenderer.ResourceStatusInformation info = StatusRenderer.analyse(e);
    JsonObject jo = new JsonObject();
    if (info.getColorClass() != null) {
      jo.add("class", info.getColorClass());
    }
    if (info.getOwner() != null) {
      jo.add("owner", info.getOwner());
    }
    if (info.getOwnerLink() != null) {
      jo.add("link", info.getOwnerLink());
    }
    if (info.getSstatus() != null) {
      jo.add("standards-status", info.getSstatus());
    } else if (pf.sourceIg.hasExtension(ExtensionDefinitions.EXT_STANDARDS_STATUS)) {
      jo.add("standards-status","informative");
    }
    if (info.getSstatusSupport() != null) {
      jo.add("standards-status-support", info.getSstatusSupport());
    }
    if (info.getNormVersion() != null) {
      item.add("normativeVersion", info.getNormVersion());
    }
    if (info.getFmm() != null) {
      jo.add("fmm", info.getFmm());
    }
    if (info.getFmmSupport() != null) {
      jo.add("fmm-support", info.getFmmSupport());
    }
    if (info.getStatus() != null && !jo.has("status")) {
      jo.add("status", info.getStatus());
    }
    if (!jo.getProperties().isEmpty()) {
      item.set("status", jo);
    }

  }

  private String getLangDesc(String s) throws IOException {
    if (pf.registry == null) {
      pf.registry = new LanguageSubtagRegistry();
      LanguageSubtagRegistryLoader loader = new LanguageSubtagRegistryLoader(pf.registry);
      loader.loadFromDefaultResource();
    }
    LanguageTag tag = new LanguageTag(pf.registry, s);
    return tag.present();
  }

  private String getLangDesc(String s, String l) throws IOException {
    if (pf.registry == null) {
      pf.registry = new LanguageSubtagRegistry();
      LanguageSubtagRegistryLoader loader = new LanguageSubtagRegistryLoader(pf.registry);
      loader.loadFromDefaultResource();
    }
    LanguageTag tag = new LanguageTag(pf.registry, s);
    return tag.present();
  }



  // Turn a country code into a 3-character country code;
  private String translateCountryCode(String code) throws Exception {
    setupCountries();
    String newCode = code;
    if (StringUtils.isNumeric(code)) {
      newCode = pf.countryCodeForNumeric.get(code);
      if (newCode == null)
        throw new Exception("Unable to find numeric ISO country code: " + code);
    } else if (code.length()==2) {
      newCode = pf.countryCodeFor2Letter.get(code);
      if (newCode == null)
        throw new Exception("Unable to find 2-char ISO country code: " + code);
    }
    return newCode.toUpperCase();
  }

  private String displayForCountryCode(String code) throws Exception {
    String newCode = translateCountryCode(code);
    return pf.countryNameForCode.get(newCode);
  }

  private String displayForStateCode(String code) throws Exception {
    return pf.stateNameForCode.get(code);
  }

  private void setupCountries() throws Exception {
    if (pf.countryCodeForName !=null)
      return;
    pf.countryCodeForName = new HashMap<String, String>();
    pf.countryNameForCode = new HashMap<String, String>();
    pf.countryCodeFor2Letter = new HashMap<String, String>();
    pf.countryCodeForNumeric = new HashMap<String, String>();
    pf.shortCountryCode = new HashMap<String, String>();
    pf.stateNameForCode = new HashMap<String, String>();
    pf.ignoreFlags = new ArrayList<String>();
    JsonParser p = new JsonParser(pf.context.getModelContext(), false);
    ValueSet char3 = (ValueSet)p.parse("{\"resourceType\":\"ValueSet\",\"url\":\"http://hl7.org/fhir/ValueSet/iso3166-1-3\",\"version\":\"4.0.1\",\"name\":\"Iso3166-1-3\",\"status\":\"active\",\"compose\":{\"include\":[{\"system\":\"urn:iso:std:iso:3166\",\"filter\":[{\"property\":\"code\",\"op\":\"regex\",\"value\":\"^[A-Z]{3}$\"}]}]}}");
    ValueSet char2 = (ValueSet)p.parse("{\"resourceType\":\"ValueSet\",\"url\":\"http://hl7.org/fhir/ValueSet/iso3166-1-2\",\"version\":\"4.0.1\",\"name\":\"Iso3166-1-2\",\"status\":\"active\",\"compose\":{\"include\":[{\"system\":\"urn:iso:std:iso:3166\",\"filter\":[{\"property\":\"code\",\"op\":\"regex\",\"value\":\"^[A-Z]{2}$\"}]}]}}");
    ValueSet num = (ValueSet)p.parse("{\"resourceType\":\"ValueSet\",\"url\":\"http://hl7.org/fhir/ValueSet/iso3166-1-N\",\"version\":\"4.0.1\",\"name\":\"Iso3166-1-N\",\"status\":\"active\",\"compose\":{\"include\":[{\"system\":\"urn:iso:std:iso:3166\",\"filter\":[{\"property\":\"code\",\"op\":\"regex\",\"value\":\"^[0-9]{3}$\"}]}]}}");
    ValueSet state = (ValueSet)p.parse("{\"resourceType\":\"ValueSet\",\"url\":\"http://hl7.org/fhir/ValueSet/jurisdiction\",\"version\":\"4.0.1\",\"name\":\"JurisdictionValueSet\",\"status\":\"active\",\"compose\":{\"include\":[{\"system\":\"urn:iso:std:iso:3166:-2\"}]}}");
    ValueSetExpansionOutcome char3Expand = pf.context.expandVS(char3,true,false);
    ValueSetExpansionOutcome char2Expand = pf.context.expandVS(char2,true,false);
    ValueSetExpansionOutcome numExpand = pf.context.expandVS(num,true,false);
    ValueSetExpansionOutcome stateExpand = pf.context.expandVS(state,true,false);
    if (!char3Expand.isOk() || !char2Expand.isOk() || !numExpand.isOk() || !stateExpand.isOk()) {
      if (!char3Expand.isOk())
        System.out.println("Error expanding 3-character country codes: " + char3Expand.getError());
      if (!char2Expand.isOk())
        System.out.println("Error expanding 2-character country codes: " + char2Expand.getError());
      if (!numExpand.isOk())
        System.out.println("Error expanding numeric country codes: " + numExpand.getError());
      if (!stateExpand.isOk())
        System.out.println("Error expanding state & province codes: " + stateExpand.getError());
      throw new Exception("Error expanding ISO country-code & state value sets");
    }
    for (ValueSet.ValueSetExpansionContainsComponent c: char3Expand.getValueset().getExpansion().getContainsList()) {
      if (!c.hasDisplay())
        System.out.println("No display value for 3-character country code " + c.getCode());
      else {
        pf.countryCodeForName.put(c.getDisplay(), c.getCode());
        pf.countryNameForCode.put(c.getCode(), c.getDisplay());
      }
    }
    for (ValueSet.ValueSetExpansionContainsComponent c: char2Expand.getValueset().getExpansion().getContainsList()) {
      if (!c.hasDisplay())
        System.out.println("No display value for 2-character country code " + c.getCode());
      else {
        String code = pf.countryCodeForName.get(c.getDisplay());
        if (code==null) {
          switch (c.getDisplay()) {
            case "Åland Islands":
              code = pf.countryCodeForName.get("Eland Islands");
              break;
            case "Côte d''Ivoire":
              code = pf.countryCodeForName.get("Ctte d'Ivoire");
              break;
            case "Curaçao":
              code = "Curagao";
              break;
            case "Kosovo":
              pf.countryCodeFor2Letter.put(c.getCode(), "XKX");
              pf.shortCountryCode.put("XKX", c.getCode());
              code = null;
            case "Korea, Democratic People''s Republic of":
              code = "Korea, Democratic People's Republic of";
              break;
            case "Lao People''s Democratic Republic":
              code = "Lao People's Democratic Republic";
              break;
            case "Réunion":
              code = "Riunion";
              break;
            case "Saint Barthélemy":
              code = pf.countryCodeForName.get("Saint Barthilemy");
              break;
            case "United Kingdom of Great Britain and Northern Ireland":
              code = pf.countryCodeForName.get("United Kingdom");
              break;
            case "Virgin Islands,":
              code = pf.countryCodeForName.get("Virgin Islands, U.S.");
              break;
            case "User-assigned":
            case "Unknown":
            case "International Waters":
            case "Unknown or Invalid Territory":
              code = null; // There won't be mappings for these
              break;
            default:
              log("Unable to find 3-character code having same country code as ISO 2-char code " + c.getCode() + " - " + c.getDisplay());
          }
        }
        if (code != null) {
          pf.countryCodeFor2Letter.put(c.getCode(), code);
          pf.shortCountryCode.put(code, c.getCode());
        }
      }
    }
    for (ValueSet.ValueSetExpansionContainsComponent c: numExpand.getValueset().getExpansion().getContainsList()) {
      String code = pf.countryCodeForName.get(c.getDisplay());
//      if (code==null)
//        throw new Exception("Unable to find 3-character code having same country code as ISO numeric code " + c.getCode() + " - " + c.getDisplay());
      pf.countryCodeForNumeric.put(c.getCode(), code);
    }
    for (ValueSet.ValueSetExpansionContainsComponent c: stateExpand.getValueset().getExpansion().getContainsList()) {
      if (c.getSystem().equals("urn:iso:std:iso:3166:-2"))
        pf.stateNameForCode.put(c.getCode(), c.getDisplay());
    }
  }


  private Map<String, Map<String, String>> loadLanguagesCsv() throws FHIRException, IOException {
    Map<String, Map<String, String>> res = new HashMap<>();
    CSVReader csv = MagicResources.loadLanguagesCSV();
    boolean first = true;
    String[] headers = csv.readHeaders();
    for (String s : headers) {
      if (first) {
        first = false;
      } else {
        res.put(s, new HashMap<>());
      }
    }
    while (csv.line()) {
      String[] cells = csv.getCells();
      for (int i = 1; i < cells.length; i++) {
        res.get(headers[i]).put(cells[0], Utilities.noString(cells[i]) ? null : cells[i]);
      }
    }
    return res;
  }


  private void cleanUpExtensions(ImplementationGuide ig) {
    ExtensionUtilities.removeExtension(ig.getDefinition(), ExtensionDefinitions.EXT_IGP_SPREADSHEET);
    ExtensionUtilities.removeExtension(ig.getDefinition(), ExtensionDefinitions.EXT_IGP_BUNDLE);
    ExtensionUtilities.removeExtension(ig, ExtensionDefinitions.EXT_IGP_CONTAINED_RESOURCE_INFO); // - this is in contained resources somewhere, not the root of IG?
    for (ImplementationGuide.ImplementationGuideDefinitionResourceComponent r : ig.getDefinition().getResourceList())
      ExtensionUtilities.removeExtension(r, ExtensionDefinitions.EXT_IGP_RESOURCE_INFO);
  }


}
