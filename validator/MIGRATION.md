# Validator: from the per-key validators to the rule engine

`ValidatorFactory` has two questions a caller can ask:

- `validateIdentifier(...)`: `true`, or a `ValidationException` with a message.
- `analyzeIdentifier(...)`: a `ValidationResult` with findings (code, severity, message); never throws for bad input.

Both stay. What changes is what answers `validateIdentifier`: today the 22 hand-written per-key
validators, in the end the rule engine on the GS1 Barcode Syntax Dictionary that already answers
`analyzeIdentifier`. This file is the plan for getting there without breaking a caller.

What each implementation can do is listed in [CAPABILITIES.md](CAPABILITIES.md).

## Phase 1: this release (0.9.7)

- New: `ValidatorFactory.analyzeIdentifier(String)` and `analyzeIdentifier(String, ValidationContext)`.
- `validateIdentifier(...)` is unchanged: same results, same exception classes, same messages,
  still answered by the per-key validators. `LegacyApiCompatibilityTest` holds it to 1949 recorded
  answers plus 630 for the `URL` and `int` overloads.
- New, opt-in: `ValidatorFactory.usingRuleEngine()` gives a factory whose `validateIdentifier(...)`
  is answered by the rule engine (see below).
- New: when the rule engine answers, the exception carries the findings (`ValidationFindings`).
- Deprecated with `@Deprecated(since = "0.9.7", forRemoval = true)`, each with a Javadoc `@deprecated`
  that names the replacement or says there is none. These are the internals of the per-key path:

  | Element | Replacement |
  |---|---|
  | `core.ApplicationIdentifierValidator` and the 22 per-key validators in `core.epcis.compliant` and `core.epcis.noncompliant` | `ValidatorFactory.validateIdentifier(...)` or `analyzeIdentifier(...)`, one entry point for every key type |
  | `core.util.CheckCharacterPairValidator` | `gs1.CheckCharacterPair` (`isValid`, `of`); for an identifier the finding `CHECK_CHARACTER_PAIR_INVALID` |
  | `core.util.CheckDigitValidator` | `io.openepcis.digitallink.utils.Gs1CheckDigit` for a check digit as such; for an identifier the finding `CHECK_DIGIT_INVALID` |
  | `core.Matcher` | none, internal to the per-key validators |
  | `core.PatternValidator` | none, unused |
  | `io.openepcis.digitallink.utils.Gs1UriEscape` (utils module) | none, only the per-key validators use it; the engine decodes percent-encoding itself |

  `ValidatorFactory.validateIdentifier(String, int)` was deprecated for removal before this work
  (`since = "1.0.0"`) and stays so; use `validateIdentifier(String, ValidationContext)`.
- A caller of a deprecated element sees a compiler warning (`[removal]`). Callers of
  `validateIdentifier(...)` see none. No known consumer build turns warnings into errors.

Not deprecated, and why:

| Element | Why it stays |
|---|---|
| `ValidatorFactory.validateIdentifier(String, ValidationContext)`, `(URL)`, `(URL, ValidationContext)` | the name and the contract stay; only what answers behind them changes |
| `ValidationContext` | parameter of both questions; the engine reads all three options |
| `ValidatorFactory` and its constructor | entry point and CDI bean of the Quarkus extension; normaliser and GCP length provider serve the `URL` overloads |
| `usingRuleEngine()`, `isUsingRuleEngine()` | the step to take in this phase; they become a no-op and are deprecated in phase 2, removed in phase 3 |
| `ValidationException`, `UnsupportedGS1IdentifierException` | the contract of `validateIdentifier`. They live in openepcis-models (`io.openepcis.core.exception`), which this module depends on and which cannot know `ValidationResult`; the findings are therefore carried by the subclasses `IdentifierValidationException` and `UnsupportedIdentifierException` of this module |
| `ApplicationIdentifierConstants` | in openepcis-models, used by the converter |
| `Gs1CheckDigit`, `GS1DigitalLinkNormalizer`, `DefaultGCPLengthProvider`, `GCPLengthProvider` (utils) | used by the engine, the `URL` overloads, the converter or consumers |
| Quarkus extension (`ValidatorFactoryProducer`, `ValidatorFactoryProcessor`) | exposes only the `ValidatorFactory` bean |
| converter and qrcode-generator modules | no public element exists only for the per-key validators; the converters use them internally and move in phase 2 |

## Trying the rule engine now: `usingRuleEngine()`

```java
ValidatorFactory factory = ...;                  // injected or constructed as today
ValidatorFactory engine = factory.usingRuleEngine();

try {
    engine.validateIdentifier(identifier, context);          // true, or throws as before
} catch (ValidationException e) {
    e.getMessage();                                          // the first error
    ValidationFindings.of(e).ifPresent(result -> ...);       // all findings, with codes
}
```

The returned factory answers `validateIdentifier(...)` from the rule engine: `true` when
`analyzeIdentifier(...)` finds no error, otherwise a `ValidationException` with the message of the first
error (`UnsupportedGS1IdentifierException`, a subclass, when the input is not recognised as an
identifier at all). Warnings do not throw. The `URL` overloads normalise and wrap as before, so
`getCause().getMessage()` is the first error.

The exceptions thrown are `IdentifierValidationException` and `UnsupportedIdentifierException`.
They extend the two classes above, so every existing `catch` keeps working, and implement
`ValidationFindings` with `getResult()`, `getFinding()` and `getCode()`.
`ValidationFindings.of(throwable)` looks at the exception and its causes and is empty for an
exception of the per-key validators.

The factory it is called on is not changed, and nothing uses the engine for `validateIdentifier`
unless it asks for it. A consumer can run its own test suite against both and look at what differs.

## From messages to codes

The per-key validators report one problem, as text. The rule engine reports all of them, each with
a code; `validateIdentifier` on the engine puts the first error into the exception message.

| Per-key validators | Rule engine, most frequent codes on the corpus |
|---|---|
| returns `true` | `result.isValid()`, possibly with `result.warnings()` |
| `UnsupportedGS1IdentifierException` "did not match any GS1 identifiers format" | `IDENTIFIER_FORM_UNRECOGNIZED`, `DL_NO_PRIMARY_KEY`, `DL_NOT_A_PRIMARY_KEY`, `EPCIS_NOT_AN_EPC_FORM` (with `epcisCompliant(true)`); an element string is read instead |
| "Digital Link URI detected. Use validate(String, int) ..." (no GCP length given) | no finding for that; the identifier is validated |
| "should start with Domain name" | `IDENTIFIER_FORM_UNRECOGNIZED`; no finding when only the scheme is in capitals |
| "DL URI should consist of n digit ..." | `AI_VALUE_LENGTH`, `AI_VALUE_CHARSET`; `DL_AI_NOT_PERMITTED`, `DL_NO_PRIMARY_KEY` where the key itself is the problem |
| serial, lot, weight, reference "contains invalid ..." | `AI_VALUE_LENGTH`, `AI_VALUE_CHARSET` |
| "contains invalid ... date (YYMMDD)" | `AI_VALUE_FORMAT`, `AI_VALUE_LENGTH` |
| "has invalid check digit: expected n but found n" | `CHECK_DIGIT_INVALID` |
| GMN check character messages | `CHECK_CHARACTER_PAIR_INVALID` |
| "GCP Length should be between 6-12 digits" | `GCP_LENGTH_OUT_OF_RANGE` |
| GCP length does not fit the key | `GCP_PREFIX_INVALID` (warning) |
| "/10 {lot} must not appear more than once" | `DL_QUALIFIER_ORDER` |
| URN "should start with urn:epc:..." | `URN_SCHEME_UNSUPPORTED`, `IDENTIFIER_FORM_UNRECOGNIZED` |
| URN "should consist of GCP with 6-12 digits" | `URN_GCP_INVALID` |
| URN "should be of n digits", "values should be of n digits" | `URN_KEY_LENGTH`, `URN_MALFORMED` |
| no equivalent | `DL_AI_NOT_PERMITTED` for AI 03 and AI 8014, `DL_ATTRIBUTE_NOT_PERMITTED`, `DL_QUALIFIER_NOT_ALLOWED`, `AI_PAIR_EXCLUDED`, `AI_UNKNOWN`, `ELEMENT_STRING_MALFORMED`, and the warnings `DL_QUERY_DATA_ATTRIBUTES`, `DL_QUERY_PARAMETERS`, `AI_REQUIRED_ASSOCIATION_MISSING` |

This is not one to one: the per-key validators stop at the first pattern that fails and words it per
key type, the engine names what is wrong with which AI. The exact pairing for every corpus row is
in `legacy-golden.tsv` and `engine-expected.tsv` under `validator/core/src/test/resources/compat`.

The message texts of the engine are its own; a caller that shows the text keeps working, a caller
that compares text has to move to the codes. No known consumer compares text.

The message texts of the engine are its own; a caller that shows the text keeps working, a caller
that compares text has to move to the codes. No known consumer compares text.

## Phase 2: next release, `validateIdentifier` answered by the rule engine

`validateIdentifier(...)` switches its default to the rule engine: what `usingRuleEngine()` gives
today becomes what every factory does. Signature and contract stay (`true`, or
`ValidationException`); the messages become those of the engine and the exceptions carry the findings.

- New: `usingLegacyRules()`, the opt-out for one release: a factory still answered by the per-key
  validators, deprecated for removal from the start.
- `usingRuleEngine()` and `isUsingRuleEngine()` become a no-op and are deprecated for removal.
- The converters stop calling the per-key validators and use the engine.

Before the switch the differences have to be decided. On the compatibility corpus (1949 identifier
and context pairs) the two implementations agree on 1584. The rest, by reason; each is either
accepted, and then named in the release notes, or fixed in the engine first.

The engine accepts, the per-key validators refuse (283):

| Reason (`Deviation`) | Rows | To decide |
|---|---|---|
| `GCP_LENGTH_NOT_REQUIRED` | 176 | none: the per-key validators refuse a Digital Link without a GCP length, the engine does not need one |
| `QUERY_ATTRIBUTES_ARE_READ` | 35 | data attributes in the query are validated; in EPCIS mode they are a warning (`DL_QUERY_DATA_ATTRIBUTES`), not an error |
| `ELEMENT_STRING_IS_READ` | 27 | none: element strings are a new input form |
| `GCP_FIT_IS_A_WARNING` | 15 | a GCP length that does not fit the key is `GCP_PREFIX_INVALID` as a warning; make it an error if a consumer depends on the refusal |
| `URI_SCHEME_CASE` | 12 | none: `HTTPS://` is a valid scheme |
| `DICTIONARY_QUALIFIER` | 10 | qualifiers the dictionary allows and the per-key patterns did not know |
| `OTHER_QUERY_PARAMETERS` | 8 | `linkType` and other non-GS1 parameters are a warning (`DL_QUERY_PARAMETERS`) |

The engine refuses, the per-key validators accept (82):

| Reason (`Deviation`) | Rows | To decide |
|---|---|---|
| `PERCENT_ENCODING` | 30 | an unencoded `%`, `/` or `?` inside a value; data stored that way has to be encoded first |
| `VALUE_FORMAT` | 25 | dictionary rules the patterns did not enforce (GRAI leading zero, piece of total, no zero prefix, dates) |
| `QUALIFIER_RULES` | 16 | qualifier order and combinations (`/21/` before `/10/`, `21` with `235`, date AIs in the path) |
| `CHECK_DIGIT` | 4 | check digit of AI 8017 and 8006, not verified before |
| `EPC_FORM` | 4 | a GIAI that swallowed `/7040/...` |
| `URN_EMPTY_FIELD` | 3 | an empty field in an EPC URN |

Per consumer:

| Consumer | Uses today | What the switch means | Optional step |
|---|---|---|---|
| MCP `IdentifierTools` (openepcis-ai-assistant, `openepcis-ai-mcp-tools`) | `validateIdentifier(String, ValidationContext)`, plus its own primary key list, its own AI 03/8014 rule and query warning | no code change needed; its own rules become duplicates of what the engine finds | call `analyzeIdentifier(identifier)` and map: no finding to `VALID`, first error to `INVALID: ...`, warnings only to `VALID, WITH A WARNING: ...`; drop the primary key list, the MUDI rule, the query scan and the GCP lookup. The prefixes `WriteChecks` parses stay |
| Resolver `DigitalLinkValidator` (openepcis-digital-link-resolver) | `validateIdentifier(URL, ValidationContext)` with `epcisCompliant(false)`, returns the normalised URL, shows the cause message | no code change needed; the text after "Validation failed: " becomes the engine's. Affected inputs: `PERCENT_ENCODING`, `QUALIFIER_RULES`, `VALUE_FORMAT`; party GLNs 410 to 413 stay valid | add the codes from `ValidationFindings.of(e)` to the problem JSON |
| Converter (this repository, 16 `*Converter` classes) | the per-key validators directly, `validate(urn)` and `validate(uri, gcpLength)`; their messages reach the callers of the converter | changed here, in this repository: validate through the engine and throw `ValidationException` with the first error. Messages change for callers of the converter; release notes. Until then the classes carry `@SuppressWarnings("removal")` | |
| Finetune `EveryKeyTypeTest` (openepcis-ai-assistant, `openepcis-epcis-finetune`) | `new ValidatorFactory(...)`, `validateIdentifier(uri, context)`, boolean | no code change needed | |

What each consumer does in phase 1 to be ready: run its tests once against
`factory.usingRuleEngine()` and report what differs.

## Phase 3: removal of the per-key internals in the next major version

Removed: every element of the deprecation table in phase 1, `validateIdentifier(String, int)`,
`usingLegacyRules()`, `usingRuleEngine()` and `isUsingRuleEngine()`. With `CheckDigitValidator` the
dependency of validator-core on barcode4j goes too, if nothing else in the module needs it.

Never removed: `validateIdentifier(String, ValidationContext)`, `validateIdentifier(URL)`,
`validateIdentifier(URL, ValidationContext)` and `analyzeIdentifier(...)`.

The gate is the compatibility corpus:

1. Every row on which the two implementations differ is either fixed in the engine or accepted; an
   accepted row keeps its `Deviation` and is named in the release notes. `EngineCorpusTest` fails
   on a difference without a reason and when the agreement drops below the recorded 1584 rows.
2. Every item of [CAPABILITIES.md](CAPABILITIES.md) is proved for the engine alone;
   `CapabilityParityTest` already runs each example against both.
3. No `[removal]` warning for this library is left in the `openepcis-build` reactor, and no
   consumer uses `usingLegacyRules()`.
4. Then the per-key validators, `legacy-golden*.tsv` and `LegacyApiCompatibilityTest` are removed
   in one commit; `engine-expected.tsv` stays as the regression corpus of `validateIdentifier` and
   `analyzeIdentifier`.
