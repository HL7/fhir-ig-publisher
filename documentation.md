# IG Publisher User Documentation

## Introduction

This is the documentation for the IG Publisher. 

## IG Requirements

Supported Implementation Guides that the IG publisher can publish are always contained in directories that 
contain a file named ```ig.ini``` with the following content:

```ini
[IG]
ig = {path}
template = {template-id}
```
Other entries are allowed, but not used by the IG-Publisher. ig - the path to the ImplementationGuide resource 
that defines. 

You can either run the Publisher with a default directory of the folder that contains the ig.ini, or use the ```-ig``` parameter.

See [Location?](todo) for documentation about the content of the IG to be built.

## Command Line Parameters 

Run mode:
* ```-help``` - produce the command line help
* ```-go-publish`` - publication mode, see below`
* ```-gui``` - run the GUI (not really supported)

Command line build mode parameters
* ```-ig``` {folder}  - the folder that contains the IG
* ```-prompt``` - ask which ig to run (default to last)
* ```-source``` - run with standard template. this is publishing lite (just a set of conformance resource, IG publisher autobuilds an IG) ?supported
* ```-fhir-settings``` - see next section
* ```-debug``` - turn on debugging (extra logging, can be verbose) 
* ```-proxy``` - proxy to use if it must be set manually (host:port)
* ```-tx``` - alternative tx server to tx.fhir.org (but still most be the same software, see [running your own copy of tx.fhir.org](https://confluence.hl7.org/display/FHIR/Running+your+own+copy+of+tx.fhir.org))
* ```-no-network``` - turn of all network access - any attempt to use the network will generate an error (offline build mode)
* ```-no-sushi``` - don't run sushi before build IG (if it's there to be run)
* ```-trust-template``` {id} - trust a template that runs scripts but isn't a trusted template (its id as the IG names it, without a version, e.g. ```my.template``` or ```#template```), or ```all``` to trust every template. Recorded in trustedTemplates in fhir-settings.json, so it only needs to be given once. Without it, a local run that uses such a template stops and explains
* ```-allow-external-links``` - allow symbolic links that lead outside the IG's folder, for this IG. Recorded (the IG's folder) in allowExternalLinks in fhir-settings.json, so it only needs to be given once for each IG; the build then goes on with a warning. Without it, a local build of an IG that has such links stops and explains. Never allowed on the ci-build
* ```-allow-committed-scripts``` - accept the scripts and programs (e.g. _genonce.sh, a jar) committed in the IG's root folder, for this IG. Recorded as allowCommittedScripts in fhir-settings.json, so it only needs to be given once. The ci-build refuses to build an IG with scripts or programs in its root folder, whatever was accepted. Locally, for now, they are an error in qa.html (a warning once accepted), and don't stop the build; in a future version a local build will stop unless they're accepted this way
* ```-publish-allow-active-content``` - for a build for publication (```-publish```, or the publication process, which passes it on to its builds): report script and other active content that isn't allowed as other local builds do (errors and warnings in qa.html), instead of stopping the build as the ci-build does. For publishers whose own policy allows it; HL7 doesn't use it. It doesn't apply to files a web server would run or read as its configuration (.php, .asp, web.config, .htaccess...), which an IG may never have, nor to the ci-build
* ```-generation-off``` - turn narrative generation off completely to make for faster local run time
* ```-no-narrative``` - comma list of resources (type/id) to not generate narrative for (e.g. faster run)
* ```-validation-off``` - turn validation off completely to make for faster local run time
* ```-no-validate``` -  comma list of resources (type/id) to not validate (e.g. faster run)
* ```-threads``` {n} - let the publisher use up to n threads for work that it can do in parallel: validating the resources, and some of the generation (default 0: everything runs on one thread). The number is yours to choose, whatever the machine has. The output is the same however many threads are used
* ```-threaded``` - as ```-threads```, with the publisher choosing the number: one thread per core
* if neither ```-threads``` nor ```-threaded``` is given, the publisher uses ```"threads"``` in the root object of fhir-settings.json, if it is there: either a number, which works like ```-threads```, or ```"*"```, which lets the publisher choose the number that gives the most benefit: 10 threads, or one per core if the machine has fewer than 10 cores
* ```-resetTx``` - clear the local terminology cache before running
* ```-resetTxErrors``` - remove any errors from the local cache but leave other content there
* ```-auto-ig-build``` - used by the ci-build (see below) to switch on some ci-build integration features
* ```-simplifier``` - used by simplifier when running the IG publisher internally (under development)
* ```-jekyll``` - path to Jekyll (but use config, see below)
* ```-cacheVersion``` - ?not supported anymore?
* ```-spec``` - path to old spec file (deprecated and not supported)
* ```-publish``` -  ?not supported anymore?

## Configuration File

The publisher reads its settings from ```fhir-settings.json```, a JSON file with one object in it. It looks for the file in this order:

* the file named by ```-fhir-settings {file}```
* the file named by the Java system property ```fhir.settings.path```
* ```.fhir/fhir-settings.json``` in the user's home folder

The file is optional, and so is every setting in it. The settings are yours: some are recorded for you when you use a command line parameter, and the rest you add by hand.

```json
{
  "threads": "*",
  "trustedTemplates": ["my.template"]
}
```

### Threads

* ```"threads"``` - how many threads the publisher may use for work that it can do in parallel (validating the resources, and some of the generation), when the command line doesn't say. Either:
  * a number, which works like ```-threads``` {n}: that many threads, whatever the machine has. ```0``` (or no setting) means everything runs on one thread
  * ```"*"``` - the publisher chooses the number that gives the most benefit: 10 threads, or one per core if the machine has fewer than 10 cores

```-threads``` and ```-threaded``` on the command line override the setting, for that run (```-threads 0``` turns it off). The output is the same however many threads are used; what changes is how long the build takes and how much of the machine it uses while it runs. Builds that validate a lot of resources gain the most. When threads are in use, the publisher says how many at the start of the run.

### Permissions you have given

These are recorded by the command line parameter named, so each only has to be given once:

* ```"trustedTemplates"``` - the templates that run scripts and aren't trusted templates, but that you trust: a list of template ids, or ```"all"``` (```-trust-template```)
* ```"allowExternalLinks"``` - the IG folders that may have symbolic links that lead outside the folder (```-allow-external-links```)
* ```"allowCommittedScripts"``` - the IG folders that may have scripts and programs committed in their root folder (```-allow-committed-scripts```)

None of these apply on the ci-build.

* ```"allow-template-overrides"``` - ```true``` lets ig.ini load templates from local folders in place of packages. This is for template development, and is only ever set by hand

### Tools

* ```"npmPath"``` - the folder that npm is in, added to the path when the publisher runs SUSHI
* ```"rubyPath"```, ```"gemPath"``` - the folder that ruby is in, and the gem path, used when the publisher runs Jekyll

### Network

* ```"servers"``` - the package servers, terminology servers and other servers that the publisher uses, and how to log in to them
* ```"ignoreDefaultPackageServers"``` - ```true``` stops the publisher looking for packages on packages2.fhir.org and packages.fhir.org
* ```"prohibitNetworkAccess"``` - ```true``` makes the publisher refuse all network access (as ```-no-network```)
* ```"ssrfProtectionEnabled"``` - ```false``` lets the publisher use plain http and private network addresses, for every server. Leave it on, and allow the servers that need it one at a time in ```"servers"```

See [AIRGAPPED.md](AIRGAPPED.md) for how these are used, with examples.

## Go Publish

(todo)

## CI-build integration 

See https://github.com/FHIR/auto-ig-builder#quick-start-guide

## UI mode

This exists but isn't well documented. 

## Shell Integration 

### Windows 

To do

### OSX 

To do 
