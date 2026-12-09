# Validator: from `validateIdentifier` to `validate`

The validator has two APIs. `validate(...)` answers with a `ValidationResult` (findings with a code,
a severity and a message) and is evaluated by the rule engine on the GS1 Barcode Syntax Dictionary.
`validateIdentifier(...)` and the per-key validators behind it answer `true` or throw; they are
deprecated and will be removed. This file is the plan for getting there without breaking a caller.

What each API can do is listed in [CAPABILITIES.md](CAPABILITIES.md).

## Phase 1: this release (0.9.7)

- New: `ValidatorFactory.validate(String)` and `validate(String, ValidationContext)`.
- Deprecated with `@Deprecated(since = "0.9.7", forRemoval = true)`:
  - `ValidatorFactory.validateIdentifier(String, ValidationContext)`
  - `ValidatorFactory.validateIdentifier(URL)`
  - `ValidatorFactory.validateIdentifier(URL, ValidationContext)`
  - `ApplicationIdentifierValidator` and the 22 per-key validators in `core.epcis.compliant` and
    `core.epcis.noncompliant`
  - `ValidatorFactory.validateIdentifier(String, int)` was deprecated for removal before (it says
    `since = "1.0.0"`, left as it was).
- Behaviour of everything deprecated is unchanged: same results, same exception classes, same
  messages. `LegacyApiCompatibilityTest` holds it to 1949 recorded answers plus 630 for the `URL`
  and `int` overloads, and pins which elements carry the annotation.
- Callers see a compiler warning (`[removal]`) where they call the deprecated API. Nothing fails
  unless a build turns warnings into errors; none of the known consumers does.
- New, opt-in: `ValidatorFactory.usingRuleEngine()` (see below).

`CheckDigitValidator`, `CheckCharacterPairValidator`, `Matcher`, `PatternValidator` and
`ValidationContext` are not deprecated.

## Comparing before moving: `usingRuleEngine()`

```java
ValidatorFactory original = ...;                 // injected or constructed as today
ValidatorFactory engine = original.usingRuleEngine();

engine.validateIdentifier(identifier, context);  // true, or ValidationException with the first error
```

The returned factory answers `validateIdentifier(...)` from the rule engine: `true` when
`validate(...)` finds no error, otherwise a `ValidationException` with the message of the first
error (`UnsupportedGS1IdentifierException`, a subclass, when the input is not recognised as an
identifier at all). Warnings do not throw. The `URL` overloads normalise and wrap as before, so
`getCause().getMessage()` is the first error.

The factory it is called on is not changed, and nothing uses the engine for `validateIdentifier`
unless it asks for it. A consumer can run its own test suite against both and look at what differs
before it changes a line of production code.

## From messages to codes

`validateIdentifier` reports one problem, as text. `validate` reports all of them, each with a code.

| The original API | `validate(...)`, most frequent codes on the corpus |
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

This is not one to one: the original API stops at the first pattern that fails and words it per
key type, the engine names what is wrong with which AI. The exact pairing for every corpus row is
in `legacy-golden.tsv` and `engine-expected.tsv` under `validator/core/src/test/resources/compat`.

The message texts of the engine are its own; a caller that shows the text keeps working, a caller
that compares text has to move to the codes. No known consumer compares text.

## Phase 2: consumers move

On the compatibility corpus (1949 identifier and context pairs) the two APIs agree on 1584. The
rest is listed here by reason; each consumer has to accept these or ask for a fix before it moves.

The engine accepts, the original API refuses (283):

| Reason (`Deviation`) | Rows | To decide |
|---|---|---|
| `GCP_LENGTH_NOT_REQUIRED` | 176 | none: the original API refuses a Digital Link without a GCP length, the engine does not need one |
| `QUERY_ATTRIBUTES_ARE_READ` | 35 | data attributes in the query are validated; in EPCIS mode they are a warning (`DL_QUERY_DATA_ATTRIBUTES`), not an error |
| `ELEMENT_STRING_IS_READ` | 27 | none: element strings are a new input form |
| `GCP_FIT_IS_A_WARNING` | 15 | a GCP length that does not fit the key is `GCP_PREFIX_INVALID` as a warning; make it an error if a consumer depends on the refusal |
| `URI_SCHEME_CASE` | 12 | none: `HTTPS://` is a valid scheme |
| `DICTIONARY_QUALIFIER` | 10 | qualifiers the dictionary allows and the per-key patterns did not know |
| `OTHER_QUERY_PARAMETERS` | 8 | `linkType` and other non-GS1 parameters are a warning (`DL_QUERY_PARAMETERS`) |

The engine refuses, the original API accepts (82):

| Reason (`Deviation`) | Rows | To decide |
|---|---|---|
| `PERCENT_ENCODING` | 30 | an unencoded `%`, `/` or `?` inside a value; data stored that way has to be encoded first |
| `VALUE_FORMAT` | 25 | dictionary rules the patterns did not enforce (GRAI leading zero, piece of total, no zero prefix, dates) |
| `QUALIFIER_RULES` | 16 | qualifier order and combinations (`/21/` before `/10/`, `21` with `235`, date AIs in the path) |
| `CHECK_DIGIT` | 4 | check digit of AI 8017 and 8006, not verified before |
| `EPC_FORM` | 4 | a GIAI that swallowed `/7040/...` |
| `URN_EMPTY_FIELD` | 3 | an empty field in an EPC URN |

Per consumer:

| Consumer | Uses today | Change |
|---|---|---|
| MCP `IdentifierTools` (openepcis-ai-assistant, `openepcis-ai-mcp-tools`) | `validateIdentifier(String, ValidationContext)`, its own primary key list, its own AI 03/8014 rule and query warning | call `validate(identifier)` and map: no finding to `VALID`, first error to `INVALID: ...`, warnings only to `VALID, WITH A WARNING: ...`. The primary key list, the MUDI rule, the query scan, the GCP lookup and the try/catch go away. The prefixes `WriteChecks` parses stay. Visible change: an EPCIS identifier with query attributes becomes valid with a warning where it was partly invalid. |
| Resolver `DigitalLinkValidator` (openepcis-digital-link-resolver) | `validateIdentifier(URL, ValidationContext)` with `epcisCompliant(false)`, returns the normalised URL, shows the cause message | normalise with `GS1DigitalLinkNormalizer`, call `validate(normalised, context)`, answer `"Validation failed: " + first error message` and add the codes to the problem JSON. First step without code change in behaviour: run its tests against `usingRuleEngine()`. Affected: `PERCENT_ENCODING`, `QUALIFIER_RULES`, `VALUE_FORMAT`; party GLNs 410 to 413 stay valid, with a warning. |
| Converter (this repository, 16 `*Converter` classes) | the per-key validators directly, `validate(urn)` and `validate(uri, gcpLength)`; their messages reach the callers of the converter | replace the per-key call with `validate(...)` and throw `ValidationException` with the first error. Messages change, so this is a visible change for callers of the converter and goes into the release notes. Until then the classes carry `@SuppressWarnings("removal")`. The GCP length is still needed for the conversion itself, not for validation. |
| Finetune `EveryKeyTypeTest` (openepcis-ai-assistant, `openepcis-epcis-finetune`) | `new ValidatorFactory(...)`, `validateIdentifier(uri, context)`, boolean | `validate(uri, context).isValid()`; no try/catch |

Order: MCP first (it gains most and already duplicates the rules), then finetune, then the resolver,
the converter last because its messages are visible furthest.

Each consumer removes its `[removal]` warnings as it moves; when none is left in the
`openepcis-build` reactor, phase 2 is done.

## Phase 3: removal in the next major version

Removed: the `validateIdentifier` overloads, `ApplicationIdentifierValidator`, the 22 per-key
validators, `Matcher` and `PatternValidator` if nothing else uses them, and `usingRuleEngine()`
with `isUsingRuleEngine()`, which have no purpose once there is one implementation.

The gate is the compatibility corpus:

1. Every row on which the two differ is either fixed in the engine or accepted; an accepted row
   keeps its `Deviation` and is named in the release notes. `EngineCorpusTest` fails on a
   difference without a reason and when the agreement drops below the recorded 1584 rows.
2. Every item of [CAPABILITIES.md](CAPABILITIES.md) is proved for the engine alone;
   `CapabilityParityTest` already runs each example against both.
3. No `[removal]` warning for this library is left in the `openepcis-build` reactor.
4. Then the per-key validators, `legacy-golden*.tsv` and `LegacyApiCompatibilityTest` are removed
   in one commit; `engine-expected.tsv` stays as the regression corpus of the engine.
