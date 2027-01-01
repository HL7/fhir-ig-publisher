package org.hl7.fhir.igtools.publisher;

import org.hl7.fhir.validation.ValidatorSettings;
import lombok.Getter;
import lombok.Setter;
import org.hl7.fhir.convertors.igs.r5.testing.TestingR4Convertor;
import org.hl7.fhir.convertors.igs.r5.testing.TestingR5Convertor;
import org.hl7.fhir.convertors.registry.VersionConvertorRegistry;
import org.hl7.fhir.igtools.publisher.comparators.IpaComparator;
import org.hl7.fhir.igtools.publisher.comparators.IpsComparator;
import org.hl7.fhir.igtools.publisher.comparators.PreviousVersionComparator;
import org.hl7.fhir.igtools.publisher.modules.IPublisherModule;
import org.hl7.fhir.igtools.publisher.realm.RealmBusinessRules;
import org.hl7.fhir.igtools.renderers.BaseRenderer;
import org.hl7.fhir.igtools.renderers.ValidationPresenter;
import org.hl7.fhir.igtools.templates.Template;
import org.hl7.fhir.igtools.templates.TemplateManager;
import org.hl7.fhir.igtools.web.PublisherConsoleLogger;
import org.hl7.fhir.standalone.context.SimpleWorkerContext;
import org.hl7.fhir.services.elementmodel.LanguageUtils;
import org.hl7.fhir.model.extensions.ExtensionUtilities;
import org.hl7.fhir.model.core.*;
import org.hl7.fhir.model.core.Enumeration;
import org.hl7.fhir.services.renderers.DataRenderer;
import org.hl7.fhir.services.renderers.RendererFactory;
import org.hl7.fhir.services.renderers.igs.testing.TestingRenderers;
import org.hl7.fhir.services.renderers.spreadsheets.StructureDefinitionSpreadsheetGenerator;
import org.hl7.fhir.services.renderers.utils.RenderingContext;
import org.hl7.fhir.services.renderers.utils.Resolver;
import org.hl7.fhir.model.tools.ExtensionConstants;
import org.hl7.fhir.services.utilities.NPMPackageGenerator;
import org.hl7.fhir.services.client.FHIRToolingClient;
import org.hl7.fhir.services.utilities.CSVWriter;
import org.hl7.fhir.validation.ValidatorSession;
import org.hl7.fhir.services.xver.XVerExtensionManager;
import org.hl7.fhir.utilities.*;
import org.hl7.fhir.utilities.i18n.subtag.LanguageSubtagRegistry;
import org.hl7.fhir.utilities.json.model.JsonObject;
import org.hl7.fhir.utilities.logging.ILoggingService;
import org.hl7.fhir.utilities.npm.FilesystemPackageCacheManager;
import org.hl7.fhir.utilities.npm.NpmPackage;
import org.hl7.fhir.utilities.npm.PackageList;
import org.hl7.fhir.utilities.validation.ValidationMessage;
import org.hl7.fhir.validation.instance.InstanceValidator;
import org.hl7.fhir.validation.profile.ProfileValidator;

import java.io.File;
import java.util.*;

public class PublisherFields {

    FHIRToolingClient webTxServer;
    @Getter private Calendar execTime = Calendar.getInstance();


    String igPack = "";
    boolean appendTrailingSlashInDataFile;
    boolean newIg = false;
    boolean inferResourceConformance = false;
    Map<String, String> countryCodeForName = null;
    Map<String, String> countryNameForCode = null;
    Map<String, String> countryCodeForNumeric = null;
    Map<String, String> countryCodeFor2Letter = null;
    Map<String, String> shortCountryCode = null;
    Map<String, String> stateNameForCode = null;
    RapidoTracker.ElementMapCache sdMapCache = new RapidoTracker.ElementMapCache();
    // see StructureDefinitionRenderer.setUsageCache(); only set while the html outputs are generated
    Map<org.hl7.fhir.services.elementmodel.Element, Set<String>> sdUsageCache;
    List<String> ignoreFlags = null;
    Map<String, Boolean> wantGenParams = new HashMap<String, Boolean>();
    boolean genExampleNarratives = true;
    List<FetchedResource> noNarrativeResources = new ArrayList<FetchedResource>();
    final List<String> customResourceFiles = new ArrayList<String>();
    final List<String> additionalResourceFiles = new ArrayList<String>();
    List<FetchedResource> noValidateResources = new ArrayList<FetchedResource>();
    List<String> resourceDirs = new ArrayList<String>();
    List<String> resourceFactoryDirs = new ArrayList<String>();
    List<String> pagesDirs = new ArrayList<String>();
    List<String> testDirs = new ArrayList<String>();
    List<DataSetInformation> dataSets = new ArrayList<DataSetInformation>();
    List<String> dataDirs = new ArrayList<String>();
    List<String> otherDirs = new ArrayList<String>();
    String tempDir;
    String tempLangDir;
    String outputDir;
    // in watch mode, the output folder: the build writes to outputDir, a staging folder that is synced into it
    String watchOutputDir;
    boolean watchOutputSynced;
    String specPath;
    String qaDir;
    String version;
    FhirPublication pubVersion;
    long jekyllTimeout = Publisher.JEKYLL_TIMEOUT;
    long fshTimeout = Publisher.FSH_TIMEOUT;
    SuppressedMessageInformation suppressedMessages = new SuppressedMessageInformation();
    boolean tabbedSnapshots = false;
    String igName;
    SimpleFetcher fetcher = new SimpleFetcher(null);
    XVerExtensionManager xver;

    @Getter
    SimpleWorkerContext context; //
    DataRenderer dr;
    InstanceValidator validator;
    ProfileValidator pvalidator;
    CodeSystemValidator csvalidator;
    IGKnowledgeProvider igpkp;
    List<SpecMapManager> specMaps = new ArrayList<SpecMapManager>();
    List<PublisherUtils.LinkedSpecification> linkSpecMaps = new ArrayList<PublisherUtils.LinkedSpecification>();
    List<String> suppressedIds = new ArrayList<String>();
    Map<String, MappingSpace> mappingSpaces = new HashMap<String, MappingSpace>();
    Map<ImplementationGuide.ImplementationGuideDefinitionResourceComponent, FetchedFile> fileMap = new HashMap<ImplementationGuide.ImplementationGuideDefinitionResourceComponent, FetchedFile>();
    Map<String, FetchedFile> altMap = new HashMap<String, FetchedFile>();
    Map<String, FetchedResource> canonicalResources = new HashMap<String, FetchedResource>();
    List<FetchedFile> fileList = new ArrayList<FetchedFile>();
    List<FetchedFile> changeList = new ArrayList<FetchedFile>();
    List<String> fileNames = new ArrayList<String>();
    /** The paths of all the files that have been loaded as resources (populated in PublisherIGLoader.noteFile()).
     *  Used to stop a file in a folder that is both a path-resource folder and a path-pages folder being loaded a
     *  second time as a page - see PublisherIGLoader.loadPage() */
    Set<String> resourceFileNames = new HashSet<String>();
    Map<String, FetchedFile> relativeNames = new HashMap<String, FetchedFile>();
    Set<String> bndIds = new HashSet<String>();
    List<Resource> loaded = new ArrayList<Resource>();
    ImplementationGuide sourceIg;
    ImplementationGuide publishedIg;
    /**
     * The base-target effective view of {@link #publishedIg}: a copy with per-version dependency
     * overrides applied (see {@code PublisherIGLoader.applyPerVersionDeps}) and npm-alias markers
     * preserved. Backs the base {@code package.tgz}, the dependency table, and the publication check
     * so every base-target consumer sees the same overridden deps. Set during IG load; use
     * {@link #getEffectiveBaseIg()} to read it (null-safe before load completes).
     */
    ImplementationGuide effectiveBaseIg;
    /** Per generate-version effective views (keyed by generate-version token), analogous to {@link #effectiveBaseIg}. */
    Map<String, ImplementationGuide> effectiveVersionIgs = new HashMap<String, ImplementationGuide>();
    List<ValidationMessage> errors = new ArrayList<ValidationMessage>();
    Set<String> otherFilesStartup = new HashSet<String>();
    Set<String> otherFilesRun = new HashSet<>();
    Set<String> regenList = new HashSet<String>();
    StringBuilder filelog;
    Set<String> allOutputs = new HashSet<>();
    // in the order they're found (a FetchedResource has no hash of its own, so a HashSet's order changes from build to build)
    Set<FetchedResource> examples = new LinkedHashSet<FetchedResource>();
    Set<FetchedResource> testplans = new LinkedHashSet<FetchedResource>();
    Set<FetchedResource> testscripts = new LinkedHashSet<FetchedResource>();
    Set<String> profileTestCases = new HashSet<String>();
    HashMap<String, FetchedResource> resources = new HashMap<String, FetchedResource>();
    HashMap<String, ImplementationGuide.ImplementationGuideDefinitionPageComponent> igPages = new HashMap<String, ImplementationGuide.ImplementationGuideDefinitionPageComponent>();
    List<String> logOptions = new ArrayList<String>();
    List<String> listedURLExemptions = new ArrayList<String>();
    String altCanonical;
    boolean makeQA = true;
    boolean bundleReferencesResolve = true;
    boolean txUnloadEarly = false; // if true, unload the terminology context before HTML inspection (saves memory, but conformance statement rendering won't have terminology available)
    CqlSubSystem cql;
    File killFile;
    List<PageFactory> pageFactories = new ArrayList<PageFactory>();
    ILoggingService logger = null;
    HTMLInspector inspector;
    List<String> prePagesDirs = new ArrayList<String>();
    HashMap<String, PreProcessInfo> preProcessInfo = new HashMap<String, PreProcessInfo>();
    String historyPage;
    String vsCache;
    String adHocTmpDir;
    RenderingContext rc;
    RenderingContext.RenderingContextLangs rcLangs; // prepared lang alternatives
    List<ContactDetail> contacts;
    List<UsageContext> contexts;
    List<String> binaryPaths = new ArrayList<String>();
    List<String> imageSourceDirs = new ArrayList<String>();
    MarkdownType copyright;
    List<CodeableConcept> jurisdictions;
    Enumeration<ImplementationGuide.SPDXLicense> licenseInfo;
    StringType publisher;
    String businessVersion;
    /** apply-date: null when the IG doesn't say, in which case the date follows apply-version */
    Boolean applyDate;
    String wgm;
    List<ContactDetail> defaultContacts;
    List<UsageContext> defaultContexts;
    MarkdownType defaultCopyright;
    String defaultWgm;
    List<CodeableConcept> defaultJurisdictions;
    Enumeration<ImplementationGuide.SPDXLicense> defaultLicenseInfo;
    StringType defaultPublisher;
    String defaultBusinessVersion;
    String configFileRootPath;
    MarkDownProcessor markdownEngine;
    boolean savingExpansions = true;
    List<ValueSet> expansions = new ArrayList<ValueSet>();
    boolean generatingDatabase = true;
    String npmName;
    NPMPackageGenerator npm;
    Map<String, NPMPackageGenerator> vnpms = new HashMap<String, NPMPackageGenerator>();
    Map<String, NPMPackageGenerator> lnpms = new HashMap<String, NPMPackageGenerator>();
    FilesystemPackageCacheManager pcm;
    TemplateManager templateManager;
    String rootDir;
    boolean templateJekyllConfigNoted; // the QA has said that the template's _config.yml isn't used (once is enough)
    String templatePck;
    boolean templateLoaded;
    String folderToDelete;
    NpmPackage packge;
    String txLog;
    boolean includeHeadings;
    String openApiTemplate;
    boolean isPropagateStatus;
    Collection<String> extraTemplateList = new ArrayList<String>(); // List of templates in order they should appear when navigating next/prev
    Map<String, String> extraTemplates = new HashMap<String, String>();
    Collection<String> historyTemplates = new ArrayList<String>(); // What templates should only be turned on if there's history
    Collection<String> exampleTemplates = new ArrayList<String>(); // What templates should only be turned on if there are examples
    String license;
    String htmlTemplate;
    String mdTemplate;
    boolean brokenLinksError;
    boolean genExamples;
    boolean doTransforms;
    /** what Rapido reuses from the last build (null unless in Rapido mode) */
    RapidoTracker rapido;
    RapidoTracker.TxFailures txFailures; // Rapido: the terminology calls of this build that got no answer
    boolean allInvariants = true;
    List<String> spreadsheets = new ArrayList<String>();
    List<String> bundles = new ArrayList<String>();
    List<String> mappings = new ArrayList<String>();
    List<String> generateVersions = new ArrayList<String>();
    RealmBusinessRules realmRules;
    PreviousVersionComparator previousVersionComparator;
    IpaComparator ipaComparator;
    IpsComparator ipsComparator;
    IGPublisherLiquidTemplateServices templateProvider;
    List<NpmPackage> npmList = new ArrayList<NpmPackage>();
    String repoRoot;
    ValidationServices validationFetcher;
    Template template;
    boolean igMode;
    boolean isBuildingTemplate;
    JsonObject templateInfo;
    ExtensionTracker extensionTracker;
    String currVer;
    List<String> codeSystemProps = new ArrayList<String>();
    List<PublisherUtils.JsonDependency> jsonDependencies = new ArrayList<PublisherUtils.JsonDependency>();
    Coding expectedJurisdiction;
    Map<String, String> loadedIds;
    boolean duplicateInputResourcesDetected;
    List<String> comparisonVersions;
    List<String> ipaComparisons;
    List<String> ipsComparisons;
    String versionToAnnotate;
    TimeTracker tt;
    String igrealm;
    String copyrightYear;
    String fmtDateTime = "yyyy-MM-dd HH:mm:ssZZZ";
    String fmtDate = "yyyy-MM-dd";
    DependentIGFinder dependentIgFinder;
    List<StructureDefinition> modifierExtensions = new ArrayList<StructureDefinition>();
    Object branchName;
    R4ToR4BAnalyser r4tor4b;
    CrossVersionAnalyser cvAnalyser;
    List<String> r4Exclusions = new ArrayList<>();
    List<String> r4bExclusions = new ArrayList<>();
    Set<String> r4Inclusions = new HashSet<>();
    Set<String> r4bInclusions = new HashSet<>();
    Set<String> r5Inclusions = new HashSet<>();
    List<DependencyAnalyser.ArtifactDependency> dependencyList;
    // the package-list.json files the DependencyRenderers have fetched, by url, so each is fetched once in the run
    Map<String, PackageList> fetchedPackageLists = new HashMap<>();
    Map<String, List<String>> trackedFragments = new HashMap<String, List<String>>();
    PackageInformation packageInfo;
    CSVWriter allProfilesCsv;
    StructureDefinitionSpreadsheetGenerator allProfilesXlsx;
    boolean produceJekyllData;
    boolean noUsageCheck;
    boolean hasTranslations;
    String defaultTranslationLang;
    List<String> translationLangs = new ArrayList<String>();
    List<String> translationSources = new ArrayList<String>();
    List<String> usedLangFiles = new ArrayList<String>();
    List<String> viewDefinitions = new ArrayList<String>();
    int validationLogTime = 0;
    /**
     * The heading level a resource's narrative is seated at when it is composed into a page
     * (see PublisherGenerator.seatNarrative), and that the headings of a markdown page are seated at
     * under the template's page title (PublisherGenerator.seatMarkdownPage). 3 suits the stock templates, whose page title is an
     * h2; a template that titles its pages differently overrides it with the IG parameter
     * 'narrative-heading-level'.
     */
    int narrativeHeadingLevel = 3;
    /**
     * The level the top heading on every page is moved to, from the IG parameter
     * 'page-heading-level'. 0 means the IG did not set it, and HTMLInspector leaves heading levels
     * exactly as generated - which is the default, because re-levelling breaks the section
     * numbering of any template whose CSS counters are still keyed to h2/h3/h4.
     */
    int pageHeadingLevel = 0;
    /**
     * Whether HTMLInspector runs the static accessibility checks (the HTML_A11Y_* warnings), from the IG
     * parameter 'accessibility-checks'. Off unless the IG turns it on. Doesn't affect the older checks
     * (headings, page language).
     */
    boolean accessibilityChecks = false;
    /**
     * Whether the XML, JSON and Turtle HTML renderings of instances have hyperlinks, from the IG parameter
     * 'instance-hyperlinks' (yes | no | examples-only). Defaults to yes, as before the parameter existed.
     */
    PublisherUtils.InstanceHyperlinksMode instanceHyperlinks = PublisherUtils.InstanceHyperlinksMode.YES;
    long maxMemory = 0;
    String oidRoot;
    IniFile oidIni;
    boolean hintAboutNonMustSupport = false;
    boolean anyExtensionsAllowed = false;
    boolean checkAggregation = false;
    boolean autoLoad = false;
    boolean showReferenceMessages = false;
    boolean noExperimentalContent = false;
    boolean fhirPathTypesCaseInsensitive = false; // IG parameter fhirpath-types-case-insensitive
    boolean displayWarnings = false;
    List<RelatedIG> relatedIGs = new ArrayList<RelatedIG>();
    long last = System.currentTimeMillis();
    List<String> unknownParams = new ArrayList<String>();
    RenderingContext.FixedValueFormat fixedFormat = RenderingContext.FixedValueFormat.JSON;
    static PublisherConsoleLogger consoleLogger;
    IPublisherModule module;
    // in watch mode, input's files before the module pre-processed the IG, and the files that changed while it did
    Map<java.nio.file.Path, String> inputBeforeModule;
    Set<java.nio.file.Path> moduleWrites;
    BaseRenderer bdr;
    boolean noXigLink;

    int sqlIndex = 0;

    boolean isSushi;

    LanguageSubtagRegistry registry;

    public Map<String, PublisherBase.FragmentUseRecord> fragmentUses = new HashMap<>();
    // watch mode: the pages whose content depends on the resources (see PageRebuild.isPlainContent())
    public Set<FetchedFile> pagesWithCustomContent = new HashSet<>();

    LanguageUtils langUtils;



    boolean logLoading;

    JsonObject approvedIgsForCustomResources;
    Set<String> customResourceNames = new HashSet<>();
    List<StructureDefinition> customResources = new ArrayList<>();

    boolean needsRegen = false;

    ValidatorSession validatorSession;
    ValidatorSettings validatorSettings; // what every validation of the IG's resources is run with
    ValidationPresenter.LanguagePopulationPolicy langPolicy = ValidationPresenter.LanguagePopulationPolicy.NONE;

    List<String> testDataFactories;

    Map<String, String> factoryProfileMap = new HashMap<>();

    Map<String, Set<String>> otherVersionAddedResources = new HashMap<>();

    String ipStmt;

    PublisherUtils.PinningPolicy pinningPolicy = PublisherUtils.PinningPolicy.NO_ACTION;
    String pinDest = null;

    int pinCount;

    PublisherUtils.UMLGenerationMode generateUml = PublisherUtils.UMLGenerationMode.NONE;

    List<String> suppressedMappings = new ArrayList<>();
    /** suppress-draft-warnings-for-package: packages (id, optionally #version) whose draft resources aren't reported as draft */
    List<String> suppressedDraftPackages = new ArrayList<>();

    PublisherSigner signer;
    RendererFactory rendererFactory = makeRendererFactory();
    VersionConvertorRegistry versionConvertorRegistry = makeVersionConvertorRegistry();

    /**
     * The Testing IG resources (TestPlan etc) are always registered on the shared full core model
     * context (see ModelContext.fullCoreContext()), so they are always in scope, and the convertors
     * that take them back to R4/R5 are always needed - not just when incubator-ig is set
     */
    private static RendererFactory makeRendererFactory() {
      RendererFactory rf = new RendererFactory();
      TestingRenderers.register(rf); // the Testing IG is always in scope - see makeVersionConvertorRegistry()
      return rf;
    }

    private static VersionConvertorRegistry makeVersionConvertorRegistry() {
      VersionConvertorRegistry reg = new VersionConvertorRegistry();
        reg.register(new org.hl7.fhir.convertors.igs.r5.testing.TestingR4Convertor());
        reg.register(new org.hl7.fhir.convertors.igs.r5.testing.TestingR5Convertor());
        reg.register(new org.hl7.fhir.convertors.igs.rN.testing.TestingR4Convertor());
        reg.register(new org.hl7.fhir.convertors.igs.rN.testing.TestingR5Convertor());
      return reg;
    }

    public boolean excludeTtl;

    public boolean hasCheckedDependencies;
    public boolean saveExpansionParams;
    @Getter private List<String> exemptHtmlPatterns = new ArrayList<>();
    Resolver.IReferenceResolver resolver;
    @Getter @Setter private boolean languagePack;
    @Getter @Setter private boolean globalLanguagePack;
    @Getter @Setter private boolean wcagConformant;
    @Getter @Setter private boolean signatureAsR6;
    // signatures-agent-who: who a signature says signed it (see PublisherSigner.setWho)
    @Getter @Setter private String signatureAgentWho;
    // signatures-jades: sign as the JAdES proposal has it (see PublisherSigner.jades)
    @Getter @Setter private boolean signatureJades;

    public String packageId() {
        var ig = publishedIg == null ? sourceIg : publishedIg;
        String prefix = ig.hasExtension(ExtensionConstants.EXT_PACKAGE_SCOPE) ? "@"+ ExtensionUtilities.readStringExtension(ig, ExtensionConstants.EXT_PACKAGE_SCOPE) +"/" : "";
        return prefix + ig.getPackageId();
    }
    
    /**
     * The translation sources that hold the translations into lang, in the order a page's translation is looked for in
     * them (see PublisherGenerator.loadTranslationSource())
     */
    public List<String> translationSourcesFor(String lang) {
        List<String> res = new ArrayList<>();
        for (String ts : translationSources) {
            if (Utilities.endsWithInList(ts, "/"+lang, "\\"+lang, "-"+lang)) {
                res.add(ts);
            }
        }
        return res;
    }

    public String basePackageId() {
        var ig = publishedIg == null ? sourceIg : publishedIg;
        return ig.getPackageId();
    }

    /**
     * The base-target effective IG for every base-target dependency consumer (base manifest,
     * dependency table, publication check). Falls back to {@link #publishedIg} when the effective
     * view has not been built yet (e.g. before IG load completes), so callers never see {@code null}.
     */
    public ImplementationGuide getEffectiveBaseIg() {
        return effectiveBaseIg != null ? effectiveBaseIg : publishedIg;
    }
}