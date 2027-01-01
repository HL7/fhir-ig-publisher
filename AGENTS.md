# Notes for coding agents

These are the conventions the maintainer asks for in review that the code alone doesn't show. Most of them come with a reason, so when a case doesn't quite fit, go by the reason. When you're unsure whether something applies, say so in the PR rather than guessing.

## Building and testing

- Java 17 (`maven.compiler.release` is 17). Build with `mvn install`, or `mvn -DskipTests install`.
- Run one test class with `mvn -pl org.hl7.fhir.publisher.core -am test -Dtest=RapidoTrackerTest -Dsurefire.failIfNoSpecifiedTests=false`.
- After a change in `org.hl7.fhir.publisher.core`, build the cli module with `mvn clean package`, since a plain `package` can re-shade a stale core jar into the cli jar.
- The publisher depends on [org.hl7.fhir.core](https://github.com/hapifhir/org.hl7.fhir.core) (`core_version` in `pom.xml`). A fix that belongs in core goes there, not as a workaround here.

## File access

- Every file access goes through `ManagedFileAccess` (`file`, `inStream`, `outStream`, `listFiles`, `fromPath`, `createTempFile`, `createTempDirectory`) rather than `new File(...)`, `new FileInputStream(...)` or `Paths.get(...)`. It is how the publisher enforces where a build may read and write. The only exception is a path the user gave directly, and ask the maintainer before treating something as that exception.
- FHIR content is always UTF-8, so pass the charset explicitly instead of relying on the platform default, which differs on Windows.
- Close streams with try-with-resources. An open stream on Windows stops the next clear-out of the output folder.
- Read and parse each file once. Do string work on the content before the parse rather than parsing it twice.

## Security

The publisher builds IGs that anyone can write, including on the ci-build, so treat IG content (files, URLs, parameters, patterns, templates) as untrusted. Core has a safe path for each of these, and code should use it rather than the JDK directly.

- **XML parsing.** Get parsers only from `org.hl7.fhir.utilities.xml.XMLUtil`: `newXXEProtectedDocumentBuilderFactory()`, `newXXEProtectedSaxParserFactory()` with `getXXEProtectedXMLReader(spf)`, and `newXXEProtectedTransformerFactory()`, or the helpers `parseToDom(...)` and `parseFileToDom(...)`. These reject DOCTYPE declarations, which blocks external entities and entity expansion, and cap element depth. Never call `DocumentBuilderFactory.newInstance()`, `SAXParserFactory.newInstance()`, `TransformerFactory.newInstance()` or `getXMLReader()` directly, and never turn those features back off to accept a document with a DOCTYPE.
- **XSLT.** Run transforms through `org.hl7.fhir.utilities.xslt.XsltUtilities` (`saxonTransform`, `transform`), not the deprecated `org.hl7.fhir.utilities.XsltUtilities`. These parse the source without DTDs, refuse `xsl:result-document` so a stylesheet can't write files, hide environment variables and system properties, turn off external functions, and resolve includes and `document()` only inside a root folder (`XsltURIResolver`) or from an in-memory map (`XsltZipURIResolver`). Remote hrefs are refused unless the caller supplies a resolver, which must fetch through `ManagedWebAccess`. Don't create `net.sf.saxon.TransformerFactoryImpl` or a `Transformer` yourself, since the result-document block is applied per transformer inside these methods.
- **Web access.** Every HTTP request goes through `ManagedWebAccess`: `accessor(serverTypes)` for plain get, post and put, and `fhirAccessor()` for FHIR calls. These apply the access policy, fhir-settings.json authentication, https-only and the SSRF check, which refuses loopback, private, link-local and similar addresses and checks the address actually connected to, so DNS rebinding can't get round it. Never use `URL.openConnection()`, `HttpURLConnection`, `java.net.http.HttpClient` or a new `OkHttpClient`, and don't build authentication headers by hand.
- **SSRF protection is the user's choice, not the code's.** Don't call `ManagedWebAccess.setSsrfProtectionEnabled(false)`. The only way to turn it off is the `-ssrf-protection-enabled false` parameter, and the ci-build forces it back on. A server that genuinely needs http or a private address is allowed per server in fhir-settings.json (`allowHttp`, `allowPrivateNetwork`).
- **Regular expressions.** Where a regex is really needed (see Design), a fixed one you wrote goes in a `static final Pattern`, checked for catastrophic backtracking. When the regex or its input comes from content (a profile's `pattern`, an IG parameter, a page), use `org.hl7.fhir.utilities.regex.RegexTimeout` (`matches`, `find`, `replaceAll`, `replaceAllWithLimit`, `replaceFirst`, `split`), which aborts after 500 ms by default with a `TimeoutException`; report that as a failure rather than as "no match". `String.matches`, `replaceAll`, `replaceFirst` and `split` compile a new regex on every call and have no timeout, and `RegexUtils.splitRegexMatch` has no timeout either, so use it only with reviewed regexes.
- **Zip extraction.** Unzip to disk with `CompressionUtilities.unzip(InputStream, Path)`, which refuses entries that would land outside the target folder (zip slip) or be written through a symbolic link, and checks each path against `ManagedFileAccess`. If you have to walk a `ZipInputStream` yourself, pass each entry name through `CompressionUtilities.zipSlipProtect(name, targetDir)` before writing anything. Load packages through `NpmPackage` and the package cache manager rather than unpacking them yourself.
- **Path containment.** To check that a path an IG names stays inside a folder, use `ManagedFileAccess.isInside(root, path)`, which compares real paths by segment with symlinks resolved. Don't use `startsWith` on strings, because `/ig-other` starts with `/ig`.
- **Expression and template engines.** FHIRPath, Liquid, StructureMap and SQL-on-FHIR runs have a time, depth, size and string-length budget (`ExecutionLimits`). Don't raise or remove those limits to make an IG build. When one engine calls another, pass the `LimitedExecutionContext` app context through, so the whole run shares one budget.
- **External processes.** Pass a fixed command and arguments to `ProcessBuilder` as a list. Never go through a shell, and never put IG-controlled text into the command. Don't add new ways for an IG to run code on the builder's machine; `CommittedScriptPermission` explains why.

## Design

- The publisher runs on one thread by design. Parallel work is off by default and uses the `-threads` setting, taking the count the user asked for rather than a fixed cap or a private pool, and worker jobs don't share mutable context.
- Invalidate when something changes rather than detecting change on every lookup. Hot paths are nearly all repeats, so keep cache keys cheap and record dependencies once, on the miss.
- For `-rapido` and dependency tracking, over-invalidating is better than under-invalidating: an extra dependency costs a rebuild, while a missed one leaves output silently stale. Remember IG-wide pages (artifacts summary, table of contents) that show a value owned by one resource.
- Reuse and fix the existing structure before adding a second set, index or flag that does the same job.
- Don't reach into other tools' internals: no reflection into private members, and no patching of Jekyll or Ant. Jekyll is a black box, and any release of it can break a patch without anyone noticing. If you need access, ask for a public API in core.
- Use plain string handling (`startsWith`, `endsWith`, `indexOf`) where it will do, rather than a regex.
- Before making a slow path cheaper, check whether it's needed at all, since removing it may be the better fix.
- Don't hand-roll utilities such as zip writers or escapers for a small gain, and fix the shared one in core instead.
- Cache failures that will repeat. Keep only transient ones (timeouts, 408, 429, 502-504, no response) for the current run, so the server isn't asked the same question on every build.
- Log failures rather than swallowing them, and make sure a fallback can't multiply one failure into hundreds of round trips.
- Keep lists and orderings shared and stable: one constant, not copies, and a meaningful order (such as CodeSystem order) rather than map iteration order.
- Don't widen visibility or make methods static just to unit test them.

## Showing that a change works

- IG builds take minutes each and a lot of memory, so ask the user before building more than one or two IGs, and say how many builds you plan and roughly how long they'll take.
- Performance claims need numbers from more than one IG, since one IG can hide a slowdown in another. US Core and UTG are good large cases. Run each three ways: master, the branch on an empty cache, and the branch a second time with no edits. Report build time and cache size on disk, measure again after a rebase, credit each speed-up to the change that made it, and give timings with `-threads 0` too, so the gain everyone gets is visible.
- For a change that can affect IG output, show the before and after on the IGs it touches and say which parts of the output can change. The maintainers check output across the wider ecosystem before each release with the QA Delta workflow (`.github/workflows/delta.yml`), which builds the IGs in `.github/workflows/igs.json` with the last release and with a given commit and compares their QA, so you don't need to rebuild the ecosystem yourself.
- The PR description must match what the code does, because it will be checked against it. Explain why, not only what.

## Pull requests

- Merge master in and resolve conflicts, since a conflicted PR won't be merged. When a related PR lands first, keep only what's new.
- Keep contributed PRs small and separate. Split independent parts into their own PRs, and say which one should go first when they overlap. The maintainers often land many changes in one PR of their own, and that isn't a pattern to copy.
- When users will see a behaviour change, put a line for the release notes in the PR description.
- Keep diffs minimal, with no reformatting or line-ending changes to lines you didn't otherwise change.
- If a maintainer (Grahame Grieve or David Otasek) says in review that an approach is out, take a different approach rather than refining that one. Follow-up fixes they note when merging are expected, as small PRs. Suggestions from other reviewers are input to weigh, not decisions.

## Changes in org.hl7.fhir.core

When a change also needs work in core, these apply there:

- Check whether the change is also needed in the other of the r5 and R6 (`.standalone`) modules. Much of the shared logic is kept in step, but the models and some of the logic differ on purpose, so don't copy a change across by default, and say in the PR which modules you changed and why.
- Rendering and validation tests go in [fhir-test-cases](https://github.com/FHIR/fhir-test-cases), not Java unit tests. Keep the manifests' CRLF line endings and add only your own lines.
- JUnit 5 tests have no `public` modifiers.
- Adding a non-default method to a public interface such as `IWorkerContext` breaks implementers, so add a default instead.
- `.standalone` isn't thread safe, so don't add `synchronized` to it. Check for null with `Objects.requireNonNull` where the mistake is made.
- Let the host own cache lifetimes (settings or the engine), rather than statics.
