# Content authoring guide

This app is an offline field guide that helps people who work around imported goods
(depot and warehouse staff, transport and cartage coordinators, customs brokers, accredited
persons, fumigators, students) understand Australian biosecurity and customs storage rules.

Every page is a **plain-English explanation of an official document**. It is not legal advice
and never replaces the source. Readers must always be able to see which document, version and
condition number a statement comes from.

## Golden rules

1. **Source-only.** Every fact must come from the source text you were given. Do not add
   facts from memory or general knowledge, even if you are sure. If the source is silent,
   leave it out.
2. **Exact values.** Copy numbers, distances, temperatures, concentrations, durations,
   deadlines, penalty units, form names and class numbers exactly as written. Never round,
   convert or "tidy" them.
3. **Cite as you go.** After each requirement, put the condition, requirement or section
   number in brackets, e.g. `(condition 7.2)`, `(s 77K)`, `(section 4.3)`. Use the numbering
   the source uses. If the source has no numbering, cite the heading.
4. **Keep the legal strength.** "must" stays "must", "should" stays "should", "may" stays
   "may". Do not turn guidance into obligations or the reverse.
5. **Plain English, Australian spelling.** Short sentences, active voice, second person
   ("you must…") where the source addresses the operator. Expand each acronym the first
   time it appears on a page.
6. **No filler.** No introductions about how important biosecurity is, no conclusions, no
   marketing tone, no emojis.
7. **Copyright.** Check each publication's own notice. Government publication does not
   automatically mean CC BY 4.0: this collection includes CC BY 3.0 Australia and
   publications without an express reuse licence. Attribute the actual publisher, title,
   edition and licence, and identify the guide as an adaptation. Do not reproduce third-party
   material, government logos or the Coat of Arms. Documents marked "all rights reserved"
   must not be copied into the app. Rewording alone does not guarantee permission to reuse
   a substantial part; review summaries before public distribution.
8. **Stale or doubtful material.** If a source is clearly dated (old season dates, replaced
   agency names, superseded systems), say so in a `> **Note:**` callout rather than
   presenting it as current.

## File layout

```
content/topics/<category>/<id>.md      one topic per file
content/glossary/<batch-name>.json     glossary entries
```

`<id>` is lowercase kebab-case, unique across the whole app, and equals the file name.
AA class pages use `aa-class-<number with dots as dashes>`, e.g. `aa-class-1-1`,
`aa-class-2-4-1`, `aa-class-19-2`.

## Categories

| id | Shown as | What goes here |
| --- | --- | --- |
| `basics` | Biosecurity basics | The Biosecurity Act 2015, who does what, key concepts, directions, offences |
| `aa-program` | Approved arrangements | How the AA scheme works: applying, audits, noncompliance, accredited persons, fees |
| `aa-classes` | AA classes | One page per class of approved arrangement |
| `pests` | Pests and seasonal measures | BMSB, khapra beetle, hitchhiker pests, national pest strategies |
| `treatments` | Treatments and fumigation | Methodologies, certificates, records of treatment |
| `customs` | Customs depots and warehouses | Customs Act 1901 s 77G depots, s 79 warehouses, cargo reporting, infringement notices |
| `records` | Forms and records | Templates, what to record, how to fill certificates |

`group` is a sub-heading inside a category. For `aa-classes` use exactly one of:
`1 — Depots and terminals`, `2 — Storage`, `3 — Processing`, `4 — Treatment and cleaning`,
`5 — Containment facilities`, `6 — Plants`, `7 — Animals and insectaries`,
`8 — Waste disposal`, `10 — Biosecurity waste`, `11–14 — Containers and inspections`,
`12 — Fumigation`, `19 — Document assessment`, `43 — Other`.
For other categories choose short, reusable group names (2–4 words).

## Topic file format

A topic file starts with a JSON object between two `---` lines, followed by Markdown.

```markdown
---
{
  "id": "aa-class-1-1",
  "title": "Class 1.1 — Sea and air freight depot (unrestricted)",
  "category": "aa-classes",
  "group": "1 — Depots and terminals",
  "order": 101,
  "summary": "Sites that receive, unpack, store, inspect and treat imported sea and air cargo that is subject to biosecurity control.",
  "keywords": ["depot", "CFS", "deconsolidation", "unpack", "container", "air cargo", "tailgate"],
  "sources": [
    {
      "title": "Class 1.1: sea and air freight depot (unrestricted) approved arrangement — conditions",
      "publisher": "Department of Agriculture, Fisheries and Forestry",
      "version": "6.0",
      "date": "December 2025",
      "url": "https://www.agriculture.gov.au/biosecurity-trade/import/arrival/arrangements/requirements",
      "licence": "CC BY 4.0",
      "file": "AA Classes/1.1-class-sea-air-freight-depot-unrestricted-conditions-v6.0.pdf"
    }
  ],
  "related": ["aa-class-1-3", "aa-class-4-3"]
}
---

## At a glance
…
```

Field rules:

- `title`: what a user would type or recognise. Class pages: `Class N.N — Name`.
- `order`: integer used to sort inside the group. Class pages: class number × 100
  (1.1 → 110, 2.4.1 → 241, 19.2 → 1920). Other pages: 10, 20, 30… in reading order.
- `summary`: one sentence, at most 200 characters, no acronyms left unexplained.
- `keywords`: 5–15 search terms a worker would actually type, including acronyms, synonyms
  and common names not already in the title (e.g. "CFS", "stink bug", "bond store").
- `sources`: every document the page relies on. `version` and `date` exactly as printed in
  the document (use `""` if not printed). `url` only if it is printed in the document or is
  the publisher's site root (`https://www.agriculture.gov.au`, `https://www.abf.gov.au`,
  `https://www.legislation.gov.au`); never invent a deep link. `licence` is `CC BY 4.0` only
  if the document says so, otherwise `© Commonwealth of Australia` plus what the notice says.
  `file` is the original file path relative to the source folder.
- `related`: ids of other topics worth reading next. Only ids that exist or are listed in
  your brief.

## Markdown subset

Only these constructs are rendered:

- `## Heading` and `### Sub-heading` (never `#`, never deeper than `###`)
- paragraphs
- `- ` bullet lists, one level of nesting with two spaces
- `1. ` numbered lists
- pipe tables with a header row (keep them to 2–4 columns, short cells)
- callouts: a blockquote whose first words are `**Note:**`, `**Important:**`, `**Tip:**`
  or `**Example:**`
- `**bold**`, `*italic*`, `` `code` ``
- links: `[text](topic:some-topic-id)` for another page, `[text](https://…)` for the web

No HTML, images, footnotes, horizontal rules or nested tables.

## Page structure

### AA class pages

Use these sections, in this order, skipping any the source does not cover:

1. `## At a glance` — a 2-column table: Class, Document and version, What it covers,
   Typical sites or operators, Prerequisite or companion classes.
2. `## What this class is for` — objective and scope, with the examples of goods and risks
   the source lists.
3. `## Before you apply` — site requirements, prerequisites, information required.
4. `## Conditions you must meet` — one `###` per conditions table or requirement area
   (personnel, security, isolation, construction, biosecurity area, hygiene, pests,
   packaging and dunnage, inspections, waste, records, ceasing operations, compliance…).
   Summarise each condition in one or two bullets with its number. Keep every measurable
   requirement. If the source gives a noncompliance classification (minor, major,
   critical), mention it where it helps the reader see what matters most.
5. `## Records to keep` — a table: Record, What it must show, How long (only if stated).
6. `## Day-to-day checklist` — 6–12 short imperative items a floor worker can follow, each
   traceable to a condition number.
7. `## Terms used on this page` — only terms the source itself defines or explains.

### Other pages

Lead with `## In short` (3–6 bullets), then sections that answer the questions a worker
would ask: what it is, who it applies to, what you must do, when, what happens if you do
not, where to find the official text. Prefer tables for comparisons, deadlines and
penalties, and numbered lists for procedures.

Length: usually 500–1,400 words. Split a subject across several pages rather than writing
one very long page; each page should answer one question well.

## Glossary files

`content/glossary/<batch-name>.json` is a JSON array:

```json
[
  {
    "term": "Biosecurity industry participant",
    "abbr": "BIP",
    "definition": "The person or company that holds an approved arrangement.",
    "source": "Approved arrangements general policies v7.4",
    "topics": ["aa-what-is-an-approved-arrangement"]
  }
]
```

Only include terms that the source defines or clearly explains. `abbr` and `topics` are
optional. Definitions follow the golden rules above.
