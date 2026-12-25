package org.hl7.fhir.igtools.publisher;

import lombok.Getter;
import lombok.Setter;
import org.hl7.fhir.utilities.settings.FhirSettings;
import org.hl7.fhir.utilities.Utilities;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class PublisherSettings {

    @Getter @Setter private boolean newMultiLangTemplateFormat = false;
    @Getter @Setter private String specifiedVersion;
    @Getter @Setter private PublisherUtils.IGBuildMode mode; // for the IG publication infrastructure
    @Getter @Setter private boolean simplifierMode;
    @Getter @Setter private boolean generationOff;
    @Getter @Setter private boolean debug;
    @Getter @Setter private boolean cacheVersion;
    @Getter @Setter private String targetOutput;
    @Getter @Setter private boolean publishing = false;
    @Getter private Calendar startTime = Calendar.getInstance();
    @Getter @Setter private boolean rapidoMode;
    @Getter @Setter private boolean watchMode;
    @Getter @Setter private boolean validationOff;
    @Getter @Setter private boolean trackFragments = false;
    @Getter @Setter private String sourceDir;
    @Getter @Setter private String destDir;
    @Getter @Setter private String txServer;
    // the terminology ecosystem coordination server (tx-reg), or null for none - see Publisher.setTxServerValue
    @Getter @Setter private String ecosystem = FhirSettings.getTxEcosystem();
    @Getter @Setter private String packageCacheFolder = null;
    @Getter @Setter private String configFile;
    @Getter @Setter private String packagesFolder;
    @Getter @Setter private PublisherUtils.CacheOption cacheOption;
    @Getter @Setter private boolean noSushi;
    @Getter @Setter private Locale forcedLanguage; // -force-language: the default narrative language, whatever the IG says. Here, not in PublisherFields, because those are made anew for each build
    @Getter @Setter private String trustTemplate; // -trust-template: a template id or "all" that the user trusts to run locally
    @Getter @Setter private boolean allowExternalLinks; // -allow-external-links: links out of the IG's folder are OK locally (see ExternalLinkPermission)
    @Getter @Setter private boolean allowCommittedScripts; // -allow-committed-scripts: scripts and programs in the IG's root folder are accepted locally (see CommittedScriptPermission)
    @Getter @Setter private boolean publishAllowActiveContent; // -publish-allow-active-content: a build for publication reports active content as other local builds do, instead of stopping (for publishers whose policy allows it; HL7 doesn't use it). Never applies to the ci-build, nor to files a web server would run
    @Getter @Setter private boolean publicationProcess; // -publish-process: this build is part of a publication run (e.g. the draft build), though not the -publish build itself
    @Getter @Setter private String repoSource;
    @Getter @Setter private String copiedFrom; // a publication build's copy of the IG: the folder it was copied from (see TemplateManager.setSourceFolder). Not a command line parameter
    @Getter @Setter private boolean milestoneBuild;
    @Getter private final List<String> noNarratives = new ArrayList<String>();
    @Getter private final List<String> noValidate = new ArrayList<String>();
    @Getter @Setter String jekyllCommand = "jekyll";
    /**
     * How many threads, beyond its own, the publisher may use for work that it can do in parallel
     * (-threads). 0, the default, means none: the publisher does everything on one thread, so a build
     * doesn't load more than one core unless the user asks for it. Anything that does work in parallel
     * takes its thread count from here.
     */
    @Getter @Setter private int threads = 0;
}