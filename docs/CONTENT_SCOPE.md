# Content scope and source limitations

This snapshot contains 129 guide pages and 194 glossary entries across seven categories: biosecurity basics, approved arrangements, AA classes, pests and seasonal measures, treatments, customs depots and warehouses under sections 77G and 79, and forms and records.

The glossary groups terms under approved arrangements, AA classes, pests and seasonal measures, treatments and fumigation, customs depots and warehouses, and forms and records, with topic filters and its own search. Definitions can belong to more than one category, so category counts overlap.

## Coverage and editions

Coverage varies. Forty-three AA class pages are explicitly labelled **scope overviews**, not complete operating checklists; other pages provide more detailed explanations. The collection does not cover every current AA class or every source document. The [department's class directory](https://www.agriculture.gov.au/biosecurity-trade/import/arrival/arrangements/requirements), checked on 9 December 2026, lists classes 6.7, 8.4 and 12.4. The introductory guide identifies the activity and official contact or conditions for each. The collection has no standalone guide to these three classes. The 2016 source editions for 6.1 and 7.2 remain available with a note explaining their status in the directory.

The application bundles authored guide text and source metadata, not the original source PDFs. Personal certificates and completed records are excluded. Source editions vary, including customs manuals dated 2008. The content snapshot date is an assembly date, not evidence that every rule was checked for current legal effect.

Follow the source links, edition information and condition or section references on each guide. Verify the requirements and directions that apply to the work being performed. Compilation validates structure and references; it cannot establish legal currency or factual completeness.

## Illustrations and forms

Five offline illustrations comprise two attributed official ethyl formate diagrams, two original form/document diagrams and one clearly labelled AI illustration of risk-material examples. Images open in a full-size viewer. Attribution, adaptations and limitations appear beside the image; original source PDFs are not bundled.

Forms and records cover field groups for the BRM record, rural-tailgate record, methyl bromide and ethyl formate certificates and records, sulfuryl fluoride, heat treatment and insecticide certificates. Worked examples are fictional training notes, not usable treatment certificates or submissions.

## Practice questions

The bank has 251 authored questions, including 187 single-answer and 64 multiple-answer questions. The AA track links to all 68 guides in the AA classes category.

| Quiz | Questions |
| --- | ---: |
| General Biosecurity Awareness | 40 |
| AA Classes | 161 |
| Sections 77G & 79 | 50 |

Each track has a separate pool. Questions and choices are shuffled once per round; later rounds prefer unseen questions before the least recently seen. Only displayed questions enter local history, so unseen questions from an abandoned round remain eligible. A finite bank cannot guarantee unique questions forever. See the [user guide](USER_GUIDE.md#practise-your-knowledge) for scoring and session behaviour.

## Audit and authoring

Follow the [content authoring guide](../content/CONTENT_GUIDE.md). `compileContent` rejects malformed topics, missing internal links and cited source paths absent from [source-manifest.json](../content/source-manifest.json). To verify a locally held collection of official source documents:

```bash
python3 tools/audit_content.py --source-root /path/to/official-source-documents
```

Use `--write` only after reviewing a source change. The audit reads explicitly cited files and records their SHA-256; it does not enumerate personal-certificate folders. Keep source PDFs and personal documents outside the repository. Review source reuse terms and summaries based on restricted material before public distribution.
