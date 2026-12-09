# Validator: capability inventory

What the GS1 identifier validator (`validator/core`, `validator/quarkus`) can do, item by item, and the test
that proves each item. It was taken from the code as it stood before the findings API and the rule engine were
added, so that nothing that existed is lost.

There are two ways to ask the validator, and every item is checked against both:

- the **original API**, `ValidatorFactory.validateIdentifier(...)`: answers `true` or throws. It runs the per-key
  validators in `core/epcis/compliant` and `core/epcis/noncompliant`, which are unchanged.
- the **rule engine**, `ValidatorFactory.analyzeIdentifier(...)`: answers with a `ValidationResult` holding findings with a
  stable code and a severity, and never throws for bad input. It is driven by the GS1 Barcode Syntax Dictionary
  (release 2026-01-27, bundled as `gs1-syntax-dictionary.txt`) and reads Digital Link URIs, EPC URNs and GS1
  element strings through one parser into one model.

The two are independent. Neither changes what the other answers.

## How the items are proved

| File or test | What it proves |
|---|---|
| `core/src/test/resources/compat/capabilities.tsv` with `CapabilityParityTest` | Each example is put to the original API and to the rule engine; both must answer what the row says. `CapabilityParityTest.everyItemOfTheInventoryIsTested` fails when an item below has no proof or an example has no item. |
| `compat/legacy-golden.tsv` with `LegacyApiCompatibilityTest` | 1949 rows: every identifier the original test suite asserts on, in the context it asserts it in, plus the cases added with the findings API. The original API must give the recorded answer: the same boolean, exception class and exception message, character for character. Recorded from commit 4ea2678 and never regenerated. |
| `compat/legacy-golden-url.tsv` with `LegacyApiCompatibilityTest` | 630 rows for the `URL` overloads and the deprecated `int` overload, including the message of the cause a caller may unwrap. |
| `compat/legacy-api-surface.txt` with `LegacyApiCompatibilityTest` | 159 public and protected types, constructors, methods and fields; none may disappear or change. |
| `compat/engine-expected.tsv` with `EngineCorpusTest` | The rule engine on the same 1949 rows: its verdict and finding codes are pinned, and every row on which it disagrees with the original API must fall under one of the reasons in [Where the two differ](#where-the-two-differ). |

In the tables below, "both" means the original API and the rule engine give the same verdict on the examples.

## Entry points and types

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| API-01 | Validate an identifier given as a string; the kind of identifier is worked out from its content; an identifier nobody recognises is refused | `validateIdentifier(String, ValidationContext)`: first validator whose `supportsValidation` matches; `UnsupportedGS1IdentifierException` "Identifier did not match any GS1 identifiers format: ..." when none does | `analyzeIdentifier(String)`, `analyzeIdentifier(String, ValidationContext)`: `IDENTIFIER_FORM_UNRECOGNIZED`, `DL_NO_PRIMARY_KEY` | capabilities.tsv |
| API-02 | Validate a Digital Link given as `URL`, with the GCP length looked up in the bundled prefix list; returns the normalised URL | `validateIdentifier(URL)` | no counterpart needed: `analyzeIdentifier(String)` needs no GCP length | `LegacyApiCompatibilityTest` |
| API-03 | Validate a Digital Link given as `URL` with explicit options; any failure is wrapped in `ValidationException("Invalid GS1 Digital Link URI: ...", cause)` | `validateIdentifier(URL, ValidationContext)` | `analyzeIdentifier(String, ValidationContext)` | `LegacyApiCompatibilityTest` |
| API-04 | Deprecated shorthand with a GCP length only | `validateIdentifier(String, int)` | n/a | `LegacyApiCompatibilityTest` |
| API-05 | Public types used directly by other modules (the converter instantiates the per-key validators): `ApplicationIdentifierValidator` with its two default methods, the 22 `*Validator` classes, `Matcher`, `PatternValidator`, `CheckDigitValidator`, `CheckCharacterPairValidator`, `ValidationContext` and its builder | unchanged | additional types in `findings` and `gs1` | `LegacyApiCompatibilityTest` |
| API-06 | Exception classes and message texts, which callers show to users or unwrap (`getCause().getMessage()`) | frozen | messages of findings are for humans and may be reworded; codes are the contract | `LegacyApiCompatibilityTest` |

## Options (`ValidationContext`)

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| CTX-01 | `epcisCompliant` (default `true`): only identifiers that have an EPC form; `false` also admits the Digital-Link-only shapes | validators in `noncompliant` are skipped when `true` | `EPCIS_NOT_AN_EPC_FORM` when `true` | capabilities.tsv |
| CTX-02 | `validateCheckDigit` (default `true`): verify check digits and check character pairs | on Digital Link URIs | on every form | capabilities.tsv |
| CTX-03 | `gcpLength` (default `null`): GCP length of a Digital Link URI; an EPC URN needs none | required for a Digital Link URI | optional, see `GCP_LENGTH_NOT_REQUIRED` | capabilities.tsv |
| CTX-04 | Builder, `defaultContext()`, `equals`, `hashCode`, `toString` | unchanged | same class | `ValidationContextTest` |

## Digital Link URIs that have an EPC form

Any host, `http` or `https`, with an optional path before the key (DL-18).

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| DL-01 | GTIN, class level: `/01/` with 14 digits | both | both | capabilities.tsv |
| DL-02 | SGTIN: `/01/../21/` serial of 1 to 20 characters | both | both | capabilities.tsv |
| DL-03 | LGTIN: `/01/../10/` lot of 1 to 20 characters | both | both | capabilities.tsv |
| DL-04 | UPUI: `/01/../235/` TPX of 1 to 28 characters | both | both | capabilities.tsv |
| DL-05 | SSCC: `/00/` with 18 digits | both | both | capabilities.tsv |
| DL-06 | SGLN: `/414/` with 13 digits, optionally `/254/` extension | both | both | capabilities.tsv |
| DL-07 | PGLN: `/417/` with 13 digits | both | both | capabilities.tsv |
| DL-08 | GRAI: `/8003/` with 14 digits, optionally followed by a serial of up to 16 characters | both | both; in addition the leading digit must be 0 (`VALUE_FORMAT`) | capabilities.tsv |
| DL-09 | GIAI: `/8004/` up to 30 characters | both | both | capabilities.tsv |
| DL-10 | GSRN: `/8018/` with 18 digits | both | both | capabilities.tsv |
| DL-11 | GSRNP: `/8017/` with 18 digits | both | both; in addition the check digit is verified (`CHECK_DIGIT`) | capabilities.tsv |
| DL-12 | GDTI: `/253/` with 13 digits, optionally followed by a serial of up to 17 characters | both | both | capabilities.tsv |
| DL-13 | GCN: `/255/` with 13 digits, optionally followed by a numeric serial of up to 12 digits | both | both | capabilities.tsv |
| DL-14 | GINC: `/401/` up to 30 characters | both | both | capabilities.tsv |
| DL-15 | GSIN: `/402/` with 17 digits | both | both | capabilities.tsv |
| DL-16 | ITIP: `/8006/` with 18 digits, optionally `/21/` serial | both | both; in addition the check digit and piece-of-total are verified (`CHECK_DIGIT`, `VALUE_FORMAT`) | capabilities.tsv |
| DL-17 | CPI: `/8010/` up to 30 characters of digits, capitals, `#`, `-`, `/`, optionally `/8011/` serial of up to 12 digits | both | both; in addition the serial must not start with a zero (`VALUE_FORMAT`) | capabilities.tsv |
| DL-18 | Any domain, `http` and `https`, a custom path before the key; anything that is not an http(s) URI is refused | both | both; in addition the scheme may be written in capitals (`URI_SCHEME_CASE`) | capabilities.tsv |

## Digital Link URIs without an EPC form (`epcisCompliant(false)`)

All of them are refused when `epcisCompliant` is `true`, by both.

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| DLX-01 | GTIN with consumer product variant `/22/` | both | both | capabilities.tsv |
| DLX-02 | GTIN with lot and serial together, optionally with date attributes (11, 12, 13, 15, 16, 17 as YYMMDD) in the query; lot and serial at most once each; character set of lot and serial | both | both; the order must be lot before serial, and a day of 00 is allowed where the dictionary allows it (`QUALIFIER_RULES`, `QUERY_ATTRIBUTES_ARE_READ`) | capabilities.tsv |
| DLX-03 | GTIN with net weight `?3103=` of 6 digits | both | both | capabilities.tsv |
| DLX-04 | GTIN with net weight, amount payable `3922` and expiry `17` | both | both | capabilities.tsv |
| DLX-05 | Party GLNs as key: ship-to 410, bill-to 411, purchased-from 412, ship-for 413, pay-to 415; 13 digits, check digit, a query string does no harm | both | both; 410 to 413 are valid with warning `DL_NOT_A_PRIMARY_KEY`, because the dictionary knows them as data attributes only; 415 is a primary key | capabilities.tsv |
| DLX-06 | GMN `/8013/`, 2 to 25 characters, check character pair | both | both | capabilities.tsv |

## EPC URNs

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| URN-01 | `urn:epc:id:sgtin:` | both | both | capabilities.tsv |
| URN-02 | `urn:epc:id:sscc:` | both | both | capabilities.tsv |
| URN-03 | `urn:epc:id:sgln:` with extension, `0` for none | both | both | capabilities.tsv |
| URN-04 | `urn:epc:id:grai:` | both | both | capabilities.tsv |
| URN-05 | `urn:epc:id:giai:` | both | both | capabilities.tsv |
| URN-06 | `urn:epc:id:gsrn:` | both | both | capabilities.tsv |
| URN-07 | `urn:epc:id:gsrnp:` | both | both | capabilities.tsv |
| URN-08 | `urn:epc:id:gdti:` | both | both | capabilities.tsv |
| URN-09 | `urn:epc:id:cpi:` | both | both | capabilities.tsv |
| URN-10 | `urn:epc:id:sgcn:` | both | both | capabilities.tsv |
| URN-11 | `urn:epc:id:ginc:` | both | both | capabilities.tsv |
| URN-12 | `urn:epc:id:gsin:` | both | both | capabilities.tsv |
| URN-13 | `urn:epc:id:itip:` | both | both | capabilities.tsv |
| URN-14 | `urn:epc:id:upui:` | both | both | capabilities.tsv |
| URN-15 | `urn:epc:id:pgln:` | both | both | capabilities.tsv |
| URN-16 | Pattern URNs `urn:epc:idpat:` with `*` for the serial: sgtin, grai, gdti, sgcn, cpi, itip | both | both | capabilities.tsv |
| URN-17 | Class URN `urn:epc:class:lgtin:` | both | both | capabilities.tsv |
| URN-18 | Company prefix of 6 to 12 digits; company prefix and reference add up to the length of the key | both | `URN_GCP_INVALID`, `URN_KEY_LENGTH` | capabilities.tsv |
| URN-19 | Other URNs (`urn:epc:tag:`, `urn:epcglobal:cbv:`, unknown schemes) are refused | both | `URN_SCHEME_UNSUPPORTED` | capabilities.tsv |

## Checks

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| CHK-01 | GS1 mod-10 check digit of GTIN, SSCC, GLN (414, 417, 410 to 413, 415), GSIN, GRAI, GSRN, GDTI, GCN in a Digital Link URI; switched off with `validateCheckDigit(false)` | both | `CHECK_DIGIT_INVALID`; also for 8006 and 8017 and in element strings | capabilities.tsv |
| CHK-02 | Check character pair of a GMN | both | `CHECK_CHARACTER_PAIR_INVALID` | capabilities.tsv |
| CHK-03 | Lengths and character sets: digits only where the key is numeric, GS1 character set 82 for serial, lot and the like; percent-encoded characters are accepted | both | `AI_VALUE_LENGTH`, `AI_VALUE_CHARSET`; values are percent-decoded before they are judged | capabilities.tsv |
| CHK-04 | The check character pair algorithm itself, against GS1's reference vectors | `CheckCharacterPairValidator` | `gs1.CheckCharacterPair`, its own implementation | `CheckCharacterPairValidatorTest`, `CheckCharacterPairTest` (both on the same values, same verdict and words) |

## GCP length

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| GCP-01 | A Digital Link URI cannot be validated without a GCP length | refuses: "Digital Link URI detected. Use validate(String, int) ..." | does not need one (`GCP_LENGTH_NOT_REQUIRED`) | capabilities.tsv |
| GCP-02 | The GCP length must be 6 to 12 | both | `GCP_LENGTH_OUT_OF_RANGE` | capabilities.tsv |
| GCP-03 | The key must hold a numeric company prefix of that length (CPI, GINC, GIAI) | refuses | reports warning `GCP_PREFIX_INVALID` for every key, the identifier stays valid (`GCP_FIT_IS_A_WARNING`) | capabilities.tsv |

## Quarkus extension

| ID | Capability | Original API | Rule engine | Proved by |
|---|---|---|---|---|
| QK-01 | `ValidatorFactory` is injectable in an application that does not declare it (`ValidatorFactoryProducer`, kept as unremovable bean); feature `openepcis-digital-link-validator` | both APIs on the injected instance | both APIs on the injected instance; the dictionary is registered as native image resource and the result types for reflection | `ValidatorExtensionTest` |

The validator holds no CBV or other vocabulary logic; `urn:epcglobal:cbv:` URNs are refused as not being GS1
identifiers (URN-19).

## What the rule engine adds

- Reasons and warnings with stable codes (`FindingCode`), a severity (`ERROR`, `WARNING`), the AI concerned and the
  documents a rule was read from (`Sources`).
- GS1 element strings, bracketed `(01)09521000002159(21)A1` and unbracketed with FNC1 as GS.
- The 16 Digital Link primary keys of the dictionary and a reason when the AI in key position is not one
  (`DL_NOT_A_PRIMARY_KEY`).
- AI 03 (Made-to-Order GTIN) and AI 8014 (HIDRI) are not permitted in a Digital Link URI, neither as key nor as
  data attribute (`DL_AI_NOT_PERMITTED`).
- A warning when an otherwise valid Digital Link carries data attributes or other parameters in its query and is
  to be used as an EPCIS identifier (`DL_QUERY_DATA_ATTRIBUTES`, `DL_QUERY_PARAMETERS`).
- Qualifier order and alternatives, AIs that exclude each other (`AI_PAIR_EXCLUDED`) and AIs that are only
  meaningful together with another (`AI_REQUIRED_ASSOCIATION_MISSING`, a warning).
- Every AI of the dictionary with its length, character set and, of the content checks, those listed in
  `Linters`; the checks that need code lists (ISO 3166, ISO 4217, IBAN, coupon codes and others in
  `Linters.NOT_EVALUATED`) are not evaluated.

## Where the two differ

On the 1949 rows of the corpus the two agree on 1584. On the others they differ for one of the reasons below;
`EngineCorpusTest` fails on any disagreement that has none, and when the agreement drops. The original API is
not changed by any of this.

The rule engine accepts what the original API refuses (283 rows):

| Reason | Rows | Why |
|---|---|---|
| `GCP_LENGTH_NOT_REQUIRED` | 176 | The original API cannot judge a Digital Link URI without a GCP length. Whether an identifier is valid does not depend on it. |
| `QUERY_ATTRIBUTES_ARE_READ` | 35 | Data attributes in the query for which the original API has no validator, e.g. `/01/..?17=271231` alone. The dictionary permits them. As an EPCIS identifier the result carries warning `DL_QUERY_DATA_ATTRIBUTES`; a caller that must refuse them treats that warning as an error. |
| `ELEMENT_STRING_IS_READ` | 27 | A form the original API does not read. |
| `GCP_FIT_IS_A_WARNING` | 15 | A GCP length that does not fit the key says something about the length supplied, not about the identifier. The original API checks this for CPI, GINC and GIAI only. |
| `URI_SCHEME_CASE` | 12 | `HTTPS://` is the same scheme as `https://`. |
| `DICTIONARY_QUALIFIER` | 10 | Qualifiers the dictionary allows and the original API does not know: 7040 with 414 and 8004, 8020 with 415, 8019 with 8017 and 8018. Only with `epcisCompliant(false)`. |
| `OTHER_QUERY_PARAMETERS` | 8 | `?linkType=...` after a key the original API matches to the end of the string. |

The rule engine refuses what the original API accepts (82 rows):

| Reason | Rows | Why |
|---|---|---|
| `PERCENT_ENCODING` | 30 | The original API takes the characters of GS1 character set 82 literally, including a `%` that starts no escape and `/` or `?` inside a value. In a URI these must be percent-encoded, otherwise the value cannot be told from the structure. The same characters percent-encoded are accepted by both (CHK-03). |
| `VALUE_FORMAT` | 25 | Content rules of the dictionary the original API does not apply: a GRAI starts with 0, piece number not above total count, no leading zero in a CPI serial. |
| `QUALIFIER_RULES` | 16 | Serial before lot, serial together with TPX, or a date AI in the path: the dictionary gives the order `/22/10/21/` or `/235/` for a GTIN. |
| `CHECK_DIGIT` | 4 | The original API does not verify the check digit of a GSRNP (8017). |
| `EPC_FORM` | 4 | `/8004/../7040/..` passes the original API in EPCIS mode only because `/` is in the character set of its GIAI pattern. |
| `URN_EMPTY_FIELD` | 3 | An empty reference in an EPC URN, e.g. `urn:epc:id:cpi:123456..1111`. |
