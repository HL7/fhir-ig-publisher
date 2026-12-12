# Explicit translation supplement sources

Translation inputs accepted by `translation-supplements` can optionally identify
an exact source using the same metadata name, `fhir:sourceCanonical`, and the same
value, `canonical-url|version`, in PO, JSON and XLIFF. This is a proposed Publisher
input convention, not a standardized FHIR translation metadata field.

## PO

Use one extracted comment:

```po
#. fhir:sourceCanonical: http://example.org/CodeSystem/source|2.1.1
```

## JSON

Add a top-level property alongside the existing translation fields:

```json
{
  "id": "source",
  "baseLang": "en",
  "fhir:sourceCanonical": "http://example.org/CodeSystem/source|2.1.1",
  "languages": [
    {
      "targetLang": "cs",
      "entries": [{"id": "code", "source": "Example", "target": "Příklad"}]
    }
  ]
}
```

## XLIFF

Add a namespaced attribute to the root `xliff` element, leaving the existing
translation content in the structure supported by the XLIFF loader:

```xml
<xliff xmlns="urn:oasis:names:tc:xliff:document:2.0"
       xmlns:fhir="http://hl7.org/fhir"
       version="2.0"
       fhir:sourceCanonical="http://example.org/CodeSystem/source|2.1.1">
  <!-- existing file and translation content -->
</xliff>
```

The attribute is recognized by its namespace URI and local name, so XML may use
another prefix bound to `http://hl7.org/fhir`. In PO and JSON the metadata name is
the literal string `fhir:sourceCanonical`.

## Common behavior

- If the annotation is absent, source lookup retains the existing behavior based
  on the resource type and ID in the translation file name.
- If present, both canonical URL and version are required. The exact source must
  resolve and must match the type and ID in the translation file name.
- An empty or malformed annotation, an unavailable version, or a mismatched
  resource fails the build. An explicitly declared source never silently falls
  back to a different dependency or version.
- Duplicate PO source comments are rejected. JSON and XML parsing also retain
  their normal syntax checks.
- Existing translation units are read by the same format loaders as before.

The annotation currently applies to reading supplement inputs. Translation
exporters and format converters are not changed to generate it automatically;
metadata must be retained when authoring or converting an annotated input.

## Translated definitions and global language packs

Build with core `7.0.11-SNAPSHOT` containing the language-supplement import fix.
A unit named `code` supplies a language-specific designation; a unit named
`code@definition` supplies the translated concept definition.

The IG parameter `globalLanguagePack=true` marks generated supplements with both
`codesystem-supplement-type = lang-pack` and
`codesystem-supplement-global = true`. It implies language-pack generation even
when `lang-pack` is absent or false, independently of parameter order.
`globalLanguagePack` defaults to false. The existing `lang-pack-global` spelling
is also accepted. Both global parameter spellings require `true` or `false`.

## Verification with released and patched core

Source selection and global-flag tests run with the Publisher's normal core
dependency. The combined source/designation/definition/global test additionally
requires the concept import fix in
[core PR #2960](https://github.com/hapifhir/org.hl7.fhir.core/pull/2960) and the
versioned supplement metadata in
[Publisher PR #1520](https://github.com/HL7/fhir-ig-publisher/pull/1520).

Enable that integration test explicitly when testing a checkout containing those
changes against a locally installed patched core:

```sh
mvn -pl org.hl7.fhir.publisher.core -am \
  -Dcore_version=7.0.11-SNAPSHOT \
  -Dfhir.translationSupplement.integration=true \
  -Dtest=TranslationSupplementSourceTest,TranslationSupplementCompleteTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

Without the integration flag, only the three combined format cases are skipped;
source-selection, global parameter, and global supplement tests still run.
