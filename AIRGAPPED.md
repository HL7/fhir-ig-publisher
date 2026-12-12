# Running the IG Publisher in an air-gapped network

This is about building IGs locally with the IG Publisher on a network with no internet access. It
lists what the publisher reaches out to during a build, what to set up inside the network in its
place, and what you lose when there's no replacement.

In short, you need:

1. a **FHIR package server** inside the network, with `fhir-settings.json` pointing at it
2. the **templates** your IGs use, as packages on that server
3. either a **terminology server** inside the network (`-tx {url}`), or to build without one
   (`-tx n/a`), with the problems that brings
4. a few **IG parameters** that stop the publisher looking for things that aren't there

Plus, to install: the publisher jar, Java, Jekyll (Ruby and its gems) and, for FSH IGs, SUSHI
(Node.js), all of which need their own installers carried across.

## 1. fhir-settings.json

The publisher reads `~/.fhir/fhir-settings.json` (or the file `-fhir-settings {file}` names). For an
air-gapped network it says where the package server and the terminology server are:

```json
{
  "ignoreDefaultPackageServers": true,
  "servers": [
    {
      "url": "https://packages.internal.example/packages",
      "type": "fhir-package",
      "authenticationType": "none",
      "allowPrivateNetwork": true
    },
    {
      "url": "https://tx.internal.example",
      "type": "fhir",
      "authenticationType": "none",
      "allowPrivateNetwork": true
    }
  ]
}
```

- `servers` entries with `type` `fhir-package` (or `npm-package`) are the package servers, tried in
  order. `ignoreDefaultPackageServers` stops packages2.fhir.org and packages.fhir.org being tried
  after them.
- **SSRF protection** is on by default: the publisher refuses plain `http://` and private network
  addresses (10.x, 192.168.x, ...), which is where internal servers usually are. Each internal
  server needs a `servers` entry with `"allowPrivateNetwork": true`, and `"allowHttp": true` too if
  it isn't https. (Turning the protection off - `"ssrfProtectionEnabled": false`, or
  `-ssrf-protection-enabled false` - also works, but it's off for everything then.)
- `authenticationType` can be `none`, `basic` (`username`, `password`), `token` (`token`) or
  `apikey` (`apikey`), for a server that needs it.
- A proxy, if the internal servers are reached through one: `-proxy host:port` on the command line,
  and the `http.proxyUser` / `http.proxyPassword` Java system properties for its credentials.

## 2. A package server inside the network

Every package the publisher uses comes from a package server, and is kept in the package cache
(`~/.fhir/packages`, or `-package-cache-folder`). A package that is in the cache in the version
asked for isn't downloaded again. The package server must follow the
[FHIR Package API](https://app.swaggerhub.com/apis-docs/firely/Simplifier.net_FHIR_Package_API):

- `GET {server}/{packageId}` returns JSON with a `versions` object, keyed by version
- `GET {server}/{packageId}/{version}` returns the package's `.tgz`
- `GET {server}/catalog?...` searches (the publisher uses it to find packages by canonical)

A FHIRsmith server running the packages module is one; so is Simplifier.

### What it has to hold

Besides each IG's own dependencies (`dependsOn` in the IG, `dependencies` in `sushi-config.yaml`,
and their dependencies in turn), every build loads:

| Package | Version |
|---|---|
| the core package of the IG's FHIR version (`hl7.fhir.r4.core`, `hl7.fhir.r5.core`...) | the IG's FHIR version |
| `hl7.fhir.r5.core` (for IGs that aren't R5) | `5.0.0` |
| `hl7.fhir.pubpack` | `0.2.14` |
| `hl7.fhir.xver-extensions` | `0.1.0` |
| `hl7.fhir.uv.tools.r4` (or `.r3`, `.r5`) | the version the publisher release names (`1.3.1` at the time of writing) |
| `hl7.fhir.uv.extensions.r4` (or `.r3`, `.r5`), unless the IG depends on it | latest |
| `hl7.terminology.r4` (or `.r3`, `.r5`), unless the IG depends on it | latest |
| the template, and the templates it's based on (`fhir2.base.template`...) | as `ig.ini` names it |
| the core packages of any other FHIR versions the IG asks for (`conversion-version`, `generate-version` IG parameters) | latest |

The exact versions change from one publisher release to the next. The simplest way to get the
list right is to run the build on a connected machine, with the same publisher version and an empty
package cache, and see what lands in the cache; then put those packages on the internal server.
Packages can be downloaded from `https://packages2.fhir.org/packages/{packageId}/{version}`.

### Versions

- **Give dependencies versions.** For a package asked for without a version ("latest"), the
  publisher asks the package servers what the latest version is. When none answers, it uses the
  "latest" one in the cache - but it chooses it by the alphabetical order of the folder names, not
  by version number: `id#current` beats any version, and `4.0.9` beats `4.0.10`. A package server
  that answers avoids that.
- **No `#current` or `#dev`.** CI builds (`#current`, `#current$branch`) come from build.fhir.org,
  whatever the settings say. A `#current` package already in the cache is used (with a message that
  its currency couldn't be checked); one that isn't can't be loaded.
- **The package server's idea of "latest" is what you get.** The extensions pack and
  `hl7.terminology` are loaded in whatever version the server says is the latest milestone.

### Some parts of the publisher use the default package cache

A few parts of the build (the previous version comparison, the publication checks, the dependent
IG analysis, US realm checks, the x-version module, some rendering) open their own package cache in
the default place, `~/.fhir/packages`, whatever `-package-cache-folder` says. If you move the cache,
they still look in `~/.fhir/packages`, and download into it from the package server.

## 3. Templates

`template` in `ig.ini` can be:

- **a package id** (`hl7.fhir.template#1.0.0`, `fhir2.base.template`...): loaded from the package
  server like any other package, and so are the templates it's based on (the `base` in its
  `package.json`). This is the way to do it: put the template packages on the package server.
  `#current` templates come from build.fhir.org, so pin a released version.
- **a GitHub URL**: downloaded from github.com. Won't work.
- **a local folder or `.tgz`**: works, but a template outside the IG's folder needs
  `"allow-template-overrides": true` in fhir-settings.json.

A template's ant scripts (trusted templates only) run as part of the build; whether they reach out
to anything depends on the template.

## 4. Terminology

The publisher validates codes, and expands value sets for the pages, with a terminology server
(tx.fhir.org by default). There are two choices.

### a. A terminology server inside the network

Run one inside the network - for example FHIRsmith's terminology module, which can run without
internet access ([FHIRsmith's AIRGAPPED.md](https://github.com/HealthIntersections/FHIRsmith/blob/main/AIRGAPPED.md))
- and name it:

```
java -jar publisher.jar -ig . -tx https://tx.internal.example
```

- The publisher adds `/r3`, `/r4` or `/r5` to the `-tx` address, for the IG's FHIR version, so
  the server's endpoints must be at `{address}/r4` (etc.), as tx.fhir.org's are. For a FHIRsmith
  server with its R4 endpoint at `/tx/r4`, the address is `https://{host}/tx`.
- The server needs a `servers` entry in fhir-settings.json with `allowPrivateNetwork` (and
  `allowHttp`, if it's http), as above.
- The server must be one the publisher accepts: its CapabilityStatement must say it passes the
  tx-ecosystem tests (version 1.6.0 or later) and accepts code systems as parameters. FHIRsmith
  does. (`-authorise-non-conformant-tx-servers` lets the publisher use one that doesn't.)
- With `-tx`, the publisher doesn't use the terminology ecosystem registry (ecosystem.hl7.org)
  unless `-ecosystem` names one, so everything goes to your server.
- The answers are only as good as the server's content: the publisher can only check SNOMED CT,
  LOINC, RxNorm, ICD and the rest against the editions your server has loaded.
- The server must be up when the build starts: the publisher reads its CapabilityStatement every
  time it connects, and stops if it can't (see `-tx n/a`).

### b. No terminology server: `-tx n/a`

```
java -jar publisher.jar -ig . -tx n/a
```

The publisher logs "Running without terminology server - terminology content will likely not
publish correctly", and carries on. Code systems defined in the IG and its packages (the HL7
terminology, IG code systems) are still handled, in the publisher. The ones that need a server -
SNOMED CT, LOINC, UCUM, RxNorm, ICD-x, CPT, NDC, CVX and the like - aren't. What that brings:

- **Validation of codes from those code systems doesn't happen.** You get a warning on each one
  ("Unable to validate code ... because the validator is running without terminology services"),
  and binding checks become hints ("Could not confirm that the codes provided are from the required
  value set ... because there is no terminology service"). Wrong codes aren't caught, and the QA
  page fills with these messages.
- **Value sets that use those code systems can't be expanded**: the pages show no expansion, or an
  error ("Error expanding ValueSet: running without terminology services", "A definition for
  CodeSystem ... could not be found, so the value set cannot be expanded"). A value set that has a
  stored expansion of its own uses that instead.
- **UCUM units aren't checked** - there is a local UCUM service, but it's only used for comparing
  quantities, not for checking unit codes.
- **The concepts in value set definitions aren't checked** (a hint says so).

**The terminology cache helps.** Each IG keeps the terminology server's answers in `txCache` in its
repository (`path-tx-cache` moves it). Answers are looked up there first, with or without a
server, and the cache doesn't record which server gave them. So an IG built once with a terminology
server, with its `txCache` carried across, gets the same answers offline - for the same questions:
anything that's changed since (new codes, new value sets, a different package version) isn't in
it. Two exceptions: a code checked only against its code system (no value set) isn't looked up in
the cache without a server, and failures (the server wasn't reachable, a server error) are never
stored. Don't use `-resetTx` on a cache you can't rebuild.

## 5. Things that reach out anyway

These make the build reach for the internet whatever the settings. None of them stop the build
unless the table says so, but some leave things out of the output or wait for timeouts.

| What | When | What happens with no internet | What to do |
|---|---|---|---|
| Check for a newer publisher (api.github.com) | every build | QA says the latest version is unknown | nothing |
| Dependent IG analysis (asks the package servers, and fhir.github.io/ig-registry, for IGs that depend on this one) | every build | errors on the dependent IGs page | nothing (no setting turns it off) |
| Previous version comparison (`{canonical}/package-list.json`) | every build, by default | the comparison is missing, with an error | IG parameter `version-comparison` = `n/a` |
| Publication checks (`{canonical}/package-list.json`) | every build | messages in QA | nothing |
| Dependency table (each dependency's `{canonical}/package-list.json`) | every build | versions shown as unknown | nothing |
| Usage statistics, posted to tx.fhir.org | IGs whose package id contains `hl7.`, `ihe.` or `argonaut.` (always), and other IGs unless `usage-stats-opt-out` | a message that it failed | `usage-stats-opt-out` (other IGs only) |
| Flag images for jurisdictions (flagcdn.com, flags.ox3.in) | resources with a country or subdivision jurisdiction | the flag is left out | copy `{code}.svg` files from a connected build's `txCache` |
| `Attachment.url` contents, to check size or hash | resources with http(s) attachments | a validation message | nothing |
| Approved custom resources list (fhir.github.io/ig-registry) | IGs with custom resources | **the custom resources aren't loaded** | none, at present |
| OID registry (fhir.github.io/ig-registry) | IG parameter `auto-oid-root` | an information message | leave it out |
| IPA / IPS comparison | IG parameters `ipa-comparison`, `ips-comparison` | an error in the output | leave them out |
| US Core (hl7.org/fhir/us/core) | IGs `hl7.fhir.us.*` | uses `hl7.fhir.us.core` from the package server, else may stop | have `hl7.fhir.us.core` on the package server |
| The x-version module | `ig.ini` `module = x-version` | uses tx.fhir.org, whatever `-tx` says | don't use it |
| `-ig` given as a GitHub or build.fhir.org URL | | **stops** | use a local folder |
| SUSHI with `sushi-version` in `fsh.ini` (runs `npx fsh-sushi@{version}`) | FSH IGs | **stops** (npx can't download it) | install SUSHI, and leave `sushi-version` out |

SUSHI also downloads the packages in `sushi-config.yaml` itself, into the same package cache. The
publisher installs them first (from your package server) before it runs SUSHI, so SUSHI should find
them there; if it doesn't, see SUSHI's documentation for pointing it at another package registry.

### Timeouts

On a network that refuses connections to the outside, or has no DNS for outside hosts, these fail
at once. On one that silently drops the packets, each request waits: 15 seconds, then again after a
retry, for the requests that go through the publisher's web access layer; the operating system's
connection timeout for the flag images and attachments, which set none. That can add minutes to a
build. Refusing the connections at the firewall is much better than dropping them.

### `-no-network`

`-no-network` (or `"prohibitNetworkAccess": true` in fhir-settings.json) makes the publisher refuse
to use the network at all, so nothing waits for a timeout. But it refuses *your* servers too - the
package server and the terminology server - so it's only any use with `-tx n/a` and every package
already in the cache. And it doesn't cover everything: the usage statistics, the flag images, the
attachment checks and GitHub template downloads don't go through the layer it controls. (The
publisher's GUI ignores it.)

## Checklist

- [ ] publisher jar, Java, Jekyll (with its gems) and, for FSH, SUSHI, installed
- [ ] a package server inside the network, with the core, tools, pubpack, xver, extensions,
      terminology and template packages, and every IG's dependencies
- [ ] `fhir-settings.json`: the package server (and terminology server) in `servers`, with
      `allowPrivateNetwork`, and `ignoreDefaultPackageServers`
- [ ] dependencies and templates pinned to versions; no `#current`
- [ ] `-tx {your server}`, with endpoints at `/r4` (etc.), or `-tx n/a` - and the IG's `txCache`
      from a connected build, if you have one
- [ ] IG parameter `version-comparison` = `n/a`
- [ ] the firewall refuses outside connections rather than dropping them
