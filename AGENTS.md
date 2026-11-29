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

- Performance claims need numbers from US Core, UTG and ten other widely used IGs, since one IG can hide a slowdown in another. Run each three ways: master, the branch on an empty cache, and the branch a second time with no edits. Report build time and cache size on disk, measure again after a rebase, and credit each speed-up to the change that made it.
- A change that can affect IG output needs a regression check across the ecosystem: build every IG that build.fhir.org built in the last 60 days (`dateISO8601` in https://build.fhir.org/ig/qas.json) with master and with the branch, and show that the output and QA results don't change except where intended. Give timings with `-threads 0` too, so the gain everyone gets is visible.
- Byte-identical output, or a clear argument for equivalence, is the fastest way to get a change merged. Tests pin exact values, and stay deterministic rather than loosening an assertion to hide variation.
- The PR description must match what the code does, because it will be checked against it. Explain why, not only what.

## Pull requests

- Merge master in and resolve conflicts, since a conflicted PR won't be merged. When a related PR lands first, keep only what's new.
- Keep PRs small and separate. Split independent parts into their own PRs, and say which one should go first when they overlap.
- When users will see a behaviour change, put a line for the release notes in the PR description.
- Keep diffs minimal, with no reformatting or line-ending changes to lines you didn't otherwise change.
- If a review says an approach is out, take a different approach rather than refining that one. Follow-up fixes the maintainer notes when merging are expected, as small PRs.

## Changes in org.hl7.fhir.core

When a change also needs work in core, these apply there:

- Make the same change in the r5 and R6 (`.standalone`) modules, which are kept in step.
- Rendering and validation tests go in [fhir-test-cases](https://github.com/FHIR/fhir-test-cases), not Java unit tests. Keep the manifests' CRLF line endings and add only your own lines.
- JUnit 5 tests have no `public` modifiers.
- Adding a non-default method to a public interface such as `IWorkerContext` breaks implementers, so add a default instead.
- `.standalone` isn't thread safe, so don't add `synchronized` to it. Check for null with `Objects.requireNonNull` where the mistake is made.
- Let the host own cache lifetimes (settings or the engine), rather than statics.
