---
{
  "id": "aa-class-19-1-reporting-guide",
  "title": "Class 19.1 — Reporting guide: declaration questions and concern types",
  "category": "aa-classes",
  "group": "19 — Document assessment",
  "order": 1911,
  "summary": "How to answer the two non-commodity declaration questions and choose the concern type that sends a container to inspection, tailgate, fumigation or department assessment.",
  "keywords": ["concern type", "RURL", "RUAA", "REAA", "BNCC", "BCOM", "KPRA", "PCIN", "TFUM", "gen dec question", "rural tailgate", "rural postcode", "self-declare", "khapra beetle", "untreated timber"],
  "sources": [
    {
      "title": "Requirements and conditions for approved arrangement class 19.1: non-commodity for containerised cargo clearance",
      "publisher": "Department of Agriculture, Fisheries and Forestry",
      "version": "6.2",
      "date": "18/11/2026",
      "url": "https://www.agriculture.gov.au/sites/default/files/documents/19.1-requirements-conditions.pdf",
      "currentUrl": "https://www.agriculture.gov.au/biosecurity-trade/import/arrival/arrangements/requirements",
      "licence": "CC BY 4.0",
      "file": "AA Classes/19.1-requirements-conditions.pdf"
    }
  ],
  "related": ["aa-class-19-1", "aa-class-14-4", "aa-class-19-2", "aa-class-19-compliance"]
}
---

## In short

- This page explains Appendix 1: Reporting guide of the class 19.1 document. Condition 14 requires your reporting to comply with it.
- You answer two non-commodity general declaration questions in the Integrated Cargo System (ICS). A "No" to the second question means you must declare every applicable concern type.
- Each concern type has a fixed outcome, such as document processing, rural tailgate inspection, cargo inspection, tailgate, fumigation or disposal.
- A container unpacked at a rural destination always needs RURL, RUAA or REAA.
- Use BCOM or BNCC to send a consignment to the department when the other codes do not fit.

## Postcode classifications

The department uses postcode classifications to manage the risk of unpack destinations for sea containers. There are 3: metropolitan, rural (including rural khapra) and split (part metropolitan, part rural). Check a postcode in the department's *Postcode delivery classifications* (Unpack destination postcodes).

## The two declaration questions

Accredited persons must answer the questions based on their assessment of cargo type, container origin for khapra beetle concerns, documentation and unpack location postcode. The ICS calls them AQIS declaration questions. They are specific to the cargo type (Non-commodity general declaration questions).

| Question | Answer "Yes" only if | In all other cases |
| --- | --- | --- |
| Question 1 (Question ID 6 or 8) | The individual lodging is an accredited person under class 19.1 and is lodging on behalf of the biosecurity industry participant covered by class 19.1 | Answer "No". The consignment will be referred to the department for assessment. |
| Question 2 (Question ID 7 or 9) | An accredited person has assessed the non-commodity documentation as acceptable to address khapra beetle risk (when applicable) and non-commodity concern statements and, for full container (FCL/X) consignments, the consignment is being unpacked at a metropolitan postcode | Answer "No" and declare all applicable concern types. |

## Concern types

Concern types are entered in the AQIS concern type field, in the Import declaration header create screen. They are outcome based, so you select the outcome that manages the risk (section A). Cargo types are full container load (FCL), full container multiple house bills (FCX) and less than a container load (LCL).

| Code | When it applies | Cargo types | Outcome |
| --- | --- | --- | --- |
| BCOM | Broker referred commodity issues. Department assessment required. Use for a commodity line not referred through ICS community protection profiles, or for concerns about the authenticity of commodity documentation. | All | Document processing required (applies to all lines) |
| BNCC | Broker referred non-commodity issues. Department assessment required. Use for concerns other than listed, or when the required onshore outcome cannot be achieved with the available concern types. | All | Document processing required |
| KPRA | Khapra beetle risk not managed offshore. FCL/X not treated or treatment certificate unacceptable (containers packed in a khapra beetle country and destined to be unpacked in a rural khapra risk postcode). | FCL, FCX | Document processing required |
| RURL | Rural unpack. Rural tailgate inspection at a class 1 or 21.1 location. For external inspection only, include BNCC with RURL at lodgement. | FCL, FCX | Inspection—rural tailgate |
| RUAA | Rural unpack. Rural tailgate inspection at a class 14.4 site. | FCL, FCX | Approved arrangements - AA Rural Tailgate Inspection |
| REAA | Rural unpack, external inspection only, at a class 14.4 site. | FCL, FCX | Approved arrangements - AA Rural Tailgate Ext. inspect |
| PCIN | Declared unacceptable packaging material and/or nil container cleanliness statement. | FCL, FCX, LCL | Cargo inspection |
| PCTG | Same concern as PCIN. | FCL, FCX | Tailgate |
| PDIN | Nil packing declaration, or it does not comply with the *Minimum documentary and import declaration requirements policy*. | FCL, FCX, LCL | Cargo inspection |
| PDTG | Same concern as PDIN. | FCL, FCX | Tailgate |
| TFUM | Untreated timber/bamboo packaging. | FCL, FCX, LCL | Fumigation (CH3Br 48g/M3 24hr 21C or above) |
| TINS | Untreated timber packaging. | FCL, FCX, LCL | Cargo inspection |
| TDIS | Untreated timber/bamboo packaging. | FCL, FCX, LCL | Disposal permission—non-commodity |

For untreated timber packaging there are three concern types to select from. Only one timber concern type is required to be entered (section A).

## When more than one concern type applies

When a consignment is referred, a non-commodity line is created for each container (starting at line 6,000). If a concern type is entered (except BCOM), the lines are assigned to that outcome and a biosecurity notice is issued. With two or more concern types, the notice follows the hierarchy (section B, Table 2).

| Hierarchy | Concern types |
| --- | --- |
| n/a | BCOM |
| 1 (highest) | BNCC |
| 2 | KPRA |
| 3 | RURL; RUAA; REAA |
| 4 | TINS; PCIN; PDIN |
| 5 | PCTG; PDTG |
| 6 (lowest) | TFUM; TDIS |

> **Example:** If you select both RURL and PCIN, the system applies the notice for RURL, "Inspection – rural tailgate", because RURL ranks higher (section B).

RUAA and REAA cannot be used when other non-commodity concerns are declared. RURL must be entered instead (section B).

## Containers going to a rural destination

When a container is being unpacked in a rural destination you must (Rural tailgate concerns):

1. Answer "No" to gen dec question ID 7.
2. Apply one rural unpack concern type: RURL, RUAA or REAA.
3. Use RUAA or REAA only when no other non-commodity concerns have been identified. If any other class 19.1 concern type is declared, use RURL.
4. Refer to BICON (the Biosecurity import conditions system) to establish the required onshore outcome.

An external inspection only is required for ISO tanks, hard frozen containers, and containers carrying dangerous goods, diplomatic goods or solar panels (Rural tailgate concerns). Containers sent with RUAA or REAA are inspected under [class 14.4](topic:aa-class-14-4).

## Self-declaring for department intervention

You must self-declare a consignment when a biosecurity concern cannot be managed using the available class 19.1 concern types, or a concern with the commodity cannot be adequately reported through existing control measures. A biosecurity officer then assesses it. When submitting documentation in the Cargo online lodgement system (COLS), you should give reasons for volunteering the consignment (Self-declaring consignments).

| Code | Must be used | Examples in the source |
| --- | --- | --- |
| BCOM | To identify commodity concerns not otherwise identified and refer the consignment for assessment | Commodity profile questions do not identify a biosecurity concern; an AQIS/agriculture entity identifier (AEI) has been entered and there are concerns with an offshore treatment certificate |
| BNCC | When the class 19.1 concern codes do not provide a suitable outcome for a non-commodity risk | A consignment split to metropolitan and rural delivery locations, so only some containers require rural tailgate inspection; a rural unpack that requires an external container inspection at a class 1 or 21.1 location (for example hard-frozen, ISO tank, diplomatic or dangerous goods); packaging, packing or timber/bamboo concern types that do not appropriately identify and/or manage the risk |

BCOM is not required when a treatment provider is deemed unacceptable. The system identifies and refers these consignments when the AEI is entered (Self-declaring consignments).

## Exemptions

Some consignments and cargo types are exempt from aspects of the non-commodity information requirements. The full list is in the *Non-commodity information requirements policy*. The BICON Non-Commodity Cargo Clearance case outlines how the risk for each cargo type is managed (Exemptions).

> **Note:** Appendix 1 also contains screen images of the two questions (Figures 1 and 2) and a flowchart, "Detailed activities for FCL/FCX/LCL consignments" (Figure 3). They are images in the source and are not reproduced here.

## Where to find the official text

Appendix 1 of *Requirements and conditions for approved arrangement class 19.1*, version 6.2. The conditions themselves are summarised in [class 19.1](topic:aa-class-19-1).
