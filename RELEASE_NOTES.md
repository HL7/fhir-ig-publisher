* Loader: scripts and programs committed in an IG's root folder (_genonce.sh, _updatePublisher.bat, jars...) stop the ci-build until they're removed from the repository. Locally they are still an error in qa.html (a warning once accepted with -allow-committed-scripts)
* Loader: when the IG's folder isn't a git repository, or git can't list its files, the check for committed scripts only looks in the root folder (it looked through every file, which could take 20 minutes or more), and the build says why git failed
* Loader: trusted templates have a minimum trusted version (the latest release of each on 2026-12-23, e.g. hl7.cda.template 2.2.0, fhir2.base.template 1.1.1): an older release is treated like a template that isn't trusted, and the message says which version to change ig.ini to. #current is still trusted. The log says whether each template is trusted, and whether it matters
* Loader: ihe.fhir.template is a trusted template again
* Loader: new IG parameter suppress-draft-warnings-for-package (repeats): draft resources from the named package (a package id, optionally with #version) aren't reported as draft when the IG's content depends on them (e.g. hl7.fhir.r5.core, for the R5 Task resource)
* Loader: new IG parameter signatures-jades: Bundles are signed as Josh Mandel's JAdES proposal has it (for discussion, not in the specification): a detached JWS in JSON serialization (application/jose+json) with the json-lexical canonicalization
* Loader: signing a document Bundle leaves its patient notes sections out of what is signed, as the validator does when it checks the signature: sections of the Composition itself with the code LOINC 51855-5 and the title 'Patient's Comments' (a proposal for discussion)
* Loader: a warning when a path-pages folder is also a folder the template pre-processes (input/pagecontent, input/pages...): its files were published a second time, unprocessed
* Loader: a value set include with no version is no longer pinned to a version when pinning is off (the UTG build pinned includes of code systems that both core and THO define)
* Loader: watch mode: when only the content of pages changed, only those pages are rebuilt (copied, run through Jekyll and checked again); everything else is kept from the last build
* Loader: watch mode: a folder made while watching (e.g. SUSHI making fsh-generated/resources) is watched before it's listed, so files made in it straight away are no longer missed
* Loader: rapido mode: the html of a file is only reused if the anchors it added are still free, the profile look ups of a reused file are redone, and the log says how many files were reused
* Loader: -force-language works again (since 2.0.14 it stopped the publisher with a NullPointerException)
* Loader: jurisdictions: the European Union (EU) and Kosovo (XK) get their name and flag
* Loader: AI re-processing finds the pages of a resource from a later FHIR version that is packaged as Basic
* Loader: snapshots: a type-specifier in a differential replaces the base's for the same condition when its type is derived from the base's, and slices added to an inherited slicing of a content reference are expanded like the inherited slices
* Loader: hl7.terminology is treated as an HL7 Terminology package, like hl7.terminology.r4: its content replaces the same content from the core packages
* Loader: a package cache folder that can't be created or read (e.g. /var/lib/.fhir/packages in ci-build mode) is reported as such, not as a NullPointerException; and "Unable to resolve package id" says why each package server failed
* Loader: a request to a server that answered with an error is not sent again
* Loader: new documentation for running the publisher on a network with no internet access (AIRGAPPED.md)
* Terminology Subsystem: when a terminology server can't answer, the result is a server error, not "the code is not in the value set", and a failure is forgotten after 10 minutes. The terminology cache has a new version, so an IG's txCache is rebuilt on the first build
* Terminology Subsystem: loading an IG's code systems no longer clears cached terminology answers: what decides an answer is part of its key in the cache
* Terminology Subsystem: where a value set gives its own display for a code, the expansion has the code system's display as a designation as well
* Terminology Subsystem: supplements apply to the value sets a value set imports, and have the case sensitivity of the code system they supplement; a supplement with the url of its code system is an error; `is-not-a` on an unknown code selects no codes
* Terminology Subsystem: value sets are sent to the terminology server without narrative, and without their expansion when the server won't use it; a batch of codes is sent with its value set, as a single code is
* Validator: regexes in content (the regex extension, and matches() and replaceMatches() in invariants and search parameters) are checked: a warning for one that can backtrack catastrophically, or that the common regex engines read differently
* Validator: what is said about the status of the profiles, extensions, value sets and code systems a resource depends on now depends on the status of both: draft content can depend on draft and active content, retired and withdrawn content on anything, and only experimental content (and examples) on experimental content. Draft and experimental dependencies are reported as hints
* Validator: version 5.4.1 of the extensions pack is used (was 5.2.0); an extension that has been replaced by another gets a warning that names its replacement
* Validator: ImplementationGuide.global is ignored: resources are not validated against the global profiles of the IGs that are loaded
* Validator: LOINC document (scale Doc) codes in Observation: a string or markdown value is taken to be the text of the report; other types are still a warning
* Validator: references to contained resources (#id) in bindings and value set includes are resolved in the resource itself
* Validator: ValueSet: a code that is enumerated more than once in the includes is a warning, or an error if the displays differ
* Validator: ViewDefinition: column names that differ only in case are duplicates
* Validator: XHTML: nested text elements get one message for the outermost element, not one each
* Validator: FHIRPath: no more spurious "inherently a collection" warnings on elements reached through a contentReference
* Validator: the results of invariants are released when a validation ends (about 350MB in a large IG)
* Renderer: the value sets in expansions.xml and expansions.json get the narrative of a resource, not the content of the IG's expansion page (which had the page's copy buttons and anchor prefixes in it)
* Renderer: what uses a code system or value set is listed in the order it's found, so the list is the same from build to build
* Renderer: links in the markdown of the purpose and copyright of resources are resolved against all the specifications the IG depends on, not only the base specification
* Renderer: actors in generated conformance statements keep their key when the Requirements resource is converted to the IG's FHIR version
* Renderer: CapabilityStatement: the headings for the implementation guides it supports are h2, not h3 (#1514)
* Renderer: narratives from Liquid templates use the unique local prefix in multi-language IGs, so they no longer repeat anchors
* QA: a [[[link]]] that can't be resolved in the markdown of a resource is a warning on the resource, and is shown as code (in some places it was an exception); in a page it is a warning on the page
* QA: an IG parameter `requirements-category-vs` that names a value set that can't be found or expanded is an error on the IG, not a NullPointerException, and a conformance statement that uses a category says why the category wasn't found
* QA: extensions used in examples of logical models (Binary examples, such as CDS Hooks requests) count as examples of the extension (Da Vinci CRD)
* QA: the check for IGs that depend on this one asks all the package servers in fhir-settings.json, not only the two default ones
* QA: the check for unused extensions is faster (extension usages are counted in one pass)
* QA: large XML files in the output (expansions.xml) are no longer reported as exceeding the JDK's entity size limit on Java 24 and later
* QA: the IP review (qa-ipreview.html) no longer lists script and style content under "Copyright and Registered Trademark Uses", and its Show Usage and Show more buttons work again
* QA: the error for a page without the content security policy says what the IG editor should do (use the latest release of a trusted template) first

