---
{
  "id": "customs-air-waybill-outturn-reports",
  "title": "Air waybill outturn reports (AWO)",
  "category": "customs",
  "group": "Cargo reporting and declarations",
  "order": 20,
  "summary": "How a cargo terminal operator or depot reports air cargo actually received: time limits, the header and line details, result codes, part shipments, surplus cargo and corrections.",
  "keywords": [
    "AWO",
    "air cargo outturn",
    "MAWB",
    "HAWB",
    "master air waybill",
    "house air waybill",
    "part shipment",
    "ghost cargo report",
    "dummy air waybill",
    "short landed",
    "surplus",
    "pillage",
    "ULD",
    "CTO",
    "underbond"
  ],
  "sources": [
    {
      "title": "Import Cargo Reporting Manual (Air) — Module 5: Air Waybill Outturn Reports",
      "publisher": "Australian Customs Service",
      "version": "V1.1",
      "date": "23/07/2008",
      "url": "https://www.abf.gov.au/help-and-support-subsite/Manuals/import-cargo-reporting-module-5.pdf",
      "currentUrl": "https://www.abf.gov.au/help-and-support/ics/integrated-cargo-system-%28ics%29/resources-and-guides/manuals",
      "licence": "© Commonwealth of Australia 2004; all rights reserved (explained in our own words)",
      "file": "Section 77G and 79/import-cargo-reporting-module-5.pdf"
    }
  ],
  "related": [
    "customs-cargo-reporting-outturns",
    "customs-depot-goods-and-reporting-conditions",
    "customs-depot-licence-s77g",
    "customs-infringement-notice-scheme"
  ]
}
---

> **Important:** This page explains an Australian Customs Service training module (copyright 2004; manual version V1.1 dated 23/07/2008). The agency is now the Australian Border Force (ABF). Screens, codes, time limits and penalties may have changed. Check them against current ABF material before you rely on them.

## In short

- An air waybill outturn (AWO) is the report a cargo terminal operator (CTO) makes about cargo it has unloaded from an aircraft. The operator of a section 77G depot may also lodge one for cargo that has arrived at, or been deconsolidated at, the depot ("What is an Air Waybill Outturn (AWO)?").
- It must be reported electronically, in most cases within 24 hours ("How is an AWO communicated?", "When is an AWO used?").
- It has a header (who is outturning the cargo, and where) and one or more lines, one per consignment ("Creating an Air Waybill Outturn Report").
- Each line carries an outturn result: `NIL`, `SH`, `SC` or `SU`.
- For a part shipment, each outturn result must refer to the entire shipment ("Part shipments").
- You cannot edit the header. To change it, withdraw the report and submit it again ("Amending an Air Waybill Outturn Report").

The rules shared with sea cargo, the legislation and the offences are on [Outturn reports for air and sea cargo](topic:customs-cargo-reporting-outturns).

## Who lodges it and when

- The receiving CTO or depot operator must report the AWO electronically. A third party such as a bureau may send it for you, but the legal responsibility for making the report stays with the CTO or depot operator ("How is an AWO communicated?").

| Cargo | Time limit |
| --- | --- |
| Unloaded from an aircraft at an airport | Within 24 hours of the aircraft arrival |
| Received in a ULD container that is not unpacked at the receiving premises | Within 24 hours of receipt at the premises |
| Received in a ULD container that is unpacked at the receiving premises | Within 24 hours of completion of the unpacking |
| Any other cargo received | The day after the day the cargo was received at the premises. "Day" does not include Sundays or public holidays |

("When is an AWO used?". The module does not expand "ULD".)

Cargo must stay at an establishment until the goods are cleared for release or approved for a further underbond movement ("Searching for an Air Waybill Outturn Report").

## What the report must say

The AWO must name any goods on the cargo report that were not unloaded (shortlanded), name any goods unloaded that were not on the cargo report (surplus), or state that there is no shortage or surplus cargo. It also has check box indicators for damage and pillage ("What information does the AWO report").

## Before you start

- Have every piece of information and every code ready first. The module warns that you cannot use the reference search function, for example to look up a United Nations Location code, while you are lodging an AWO ("Creating an Air Waybill Outturn Report", Tip).
- One AWO can hold at most 999 lines. You can add at most ten lines before the report must be submitted; further lines are added through the amend process (same heading, Tip).

## Header details

The header applies to the whole report ("Creating an Air Waybill Outturn Report", Steps 2 to 7).

| Field | What it holds |
| --- | --- |
| Reported By ID | Filled in by the system with the reporting party's Australian Business Number (ABN) or Customs Client Identifier (CCID). Read-only |
| Flight No | The airline code allocated by the International Air Transport Association (IATA) and the flight number the carrier gave the journey: a three character airline code plus a five character flight number |
| Scheduled Arrival Date | The date the aircraft is scheduled to arrive at the first Australian port where the cargo will be discharged |
| Outturn Establishment ID | The identifier of the establishment where the consignment is discharged, or of the destination premises for an underbond movement |
| Outturn Date | The date the goods were discharged from the aircraft, or received after an underbond movement. Local date at the port of discharge |
| Outturn Time | The time of that discharge or receipt, in local port time and 24-hour format, for example `16:45` |
| Responsible Party ID | The ABN or CCID of the party that is unloading, receiving or unpacking the cargo. An ABN must be registered in the ICS to be valid |

When the report is created, the Integrated Cargo System (ICS) tries to link it to other reports it has received, such as the actual arrival report, by comparing link fields such as Flight No and Last O/S Departure ("Creating an Air Waybill Outturn Report").

## Line details

Each line describes one consignment being outturned ("Creating an Air Waybill Outturn Report", Steps 9 to 15).

| Field | Marked as | What it holds |
| --- | --- | --- |
| Master Air Waybill No | — | The master air waybill (MAWB) number given by the carrier or its agent and quoted on all related air cargo reports. Three characters in the first part and eight in the second. It should conform to the IATA check digit algorithm |
| House Air Waybill No | Optional | The house air waybill (HAWB) number given by the house waybill cargo reporter. With the master number it identifies a house waybill consignment |
| No Of Packages | — | The number of packages in the consignment, counted as units that cannot be divided without undoing the packing |
| Damage Indicator | Optional | YES if the consignment has been damaged, NO if not |
| Outturn Result | — | One of the four result codes below |
| Pillage Indicator | Optional | YES if part of the consignment has been stolen or is missing, NO if it is intact |
| Goods Description | Conditional | A plain language description of the goods. Mandatory when the result is `SU` or `SC`; not required for `SH` or `NIL` |

A dash means the module prints no "optional" or "conditional" marker for that field.

### Outturn result codes

| Code | Name | When it is used |
| --- | --- | --- |
| `NIL` | Nil | The establishment received the total number of packages expected. For a consignment split into part shipments, `NIL` must be recorded on the last outturn, once all packages have been received |
| `SC` | Surplus consignment | A consignment was received that has not yet been reported to Customs. Give the master or house bill details if you know them. A goods description is required in all cases |
| `SH` | Shortage | The establishment did not receive all the packages expected. If zero packages are received, an outturn is still required, with `SH` and `0` as the number of packages |
| `SU` | Surplus packages | More packages were received than the consignment reported. The actual number received is reported. A goods description is required in all cases |

("Creating an Air Waybill Outturn Report", Step 13)

## Part shipments

A part shipment is a single consignment that arrives over two or more flights ("Part shipments").

- The aircraft operator or charterer must report the flight details for the second and later parts, quoting the original MAWB.
- The ICS then checks existing air waybill outturns that quote that MAWB and creates "ghost" cargo reports for any house air waybills linked to the original cargo report, showing the new arrival details and number of packages.
- When you outturn a second or later part, the outturn result must refer to the entire shipment.

> **Example:** Five packages are expected. Three arrive on the first flight and two on a later flight. The first AWO reports two packages short-landed. The second AWO reports no discrepancy, because all the packages have now arrived in Australia ("Part shipments").

The module illustrates the ghosting process in a diagram ("Diagram Two"), which is a figure and is not reproduced here.

## Surplus cargo

- A surplus arises in two ways: more goods are received or unpacked than a reported cargo showed (for example twelve cartons where ten were reported), or a whole consignment turns up that was not expected and has not been reported ("Surplus goods").
- A CTO or depot operator may report a surplus consignment by quoting "dummy" air waybill numbers: MAWB `000-00000000` and, optionally, a dummy HAWB ("Surplus goods").
- An AWO that reports surplus cargo must include a description of the cargo ("Surplus goods", Note).

> **Note:** The module prints the dummy HAWB as `0000` in the overview and as `0` in the step instructions. Confirm the current value with the ABF.

## After lodgement

- The ICS validates the AWO. If it fails, it is rejected and not stored; you must correct and re-lodge it ("Document status").
- A stored AWO is `Clear` (validated without error, the default) or `Withdrawn` (shown by a red WITHDRAWN indicator across the top of the screen). You can only tell the status by checking the ICS ("Document status").
- AWOs play no part in generating the consolidated cargo status, and no cargo screening period applies to them ("Consolidated cargo status and screening").
- Customs may, when available, send a Cargo Status Advice (CSA) to the destination establishment named on an underbond movement approval, with details such as the MAWB, cargo description and number of pieces ("Unsolicited messages").

## Finding a report

You can search for an AWO by one of four combinations ("Searching for an Air Waybill Outturn Report", Step 2):

- Master Air Waybill No (the default)
- Master Air Waybill No and House Air Waybill No
- Flight No, Scheduled Arrival Date and Outturn Establishment Id
- Outturn Date Range and Outturn Establishment Id (the broadest option).

The outturn date range must be no more than 30 days and must not include a future date (Step 3, Note). A search that finds several reports lists them by outturn date and time, newest first, then by outturn establishment code (same heading).

From the report view you can step through earlier versions, with changed fields highlighted, and open a linked air cargo report or underbond movement where one exists. If you open the view from another ICS document, the amend, withdraw and add line functions are not offered (same heading).

## Correcting a report

Only the reporter of the original AWO can change it ("Amending an Air Waybill Outturn Report").

| What is wrong | What to do |
| --- | --- |
| Any header field | Withdraw the AWO and submit it again in the ICS. This needs a new sender's reference |
| The MAWB or HAWB number on a line | Delete the line and create a new one. These two fields are read-only on an existing line |
| Number of packages, damage indicator, outturn result, pillage indicator or goods description on a line | Amend the line, confirm, then submit the amended report |
| A consignment is missing | Add a line. Up to 999 lines in total, ten at a time before the report must be submitted |

- View the full line before you delete it, so that you remove the correct one ("Amending an Air Waybill Outturn Report").
- Submitting the amended report triggers a further validation ("Amending and removing existing lines", Step 5).

To withdraw an AWO, open it, choose withdraw and confirm. The report then shows the withdrawn status ("Withdrawing an Air Waybill Outturn Report").

## Related modules named in the source

The module points to other parts of the Import Cargo Reporting Manual: Module 1 (cargo reporting), Module 2 (air impending arrival reports), Module 3 (air cargo reports), Module 4 (air actual arrival reports), and Volume 1 Module 5.3 (reference functionality) ("Related topics"). Those modules are not part of this guide.

## Terms used on this page

| Term | Meaning in the module |
| --- | --- |
| Air waybill outturn (AWO) | A report by a CTO about cargo unloaded from an aircraft, or by a section 77G depot operator about cargo that arrived at or was deconsolidated at the depot |
| Master air waybill (MAWB) | The number the carrier or its agent assigns to the consignment, quoted on all related air cargo reports |
| House air waybill (HAWB) | The number the house waybill cargo reporter assigns; with the master number it identifies a house waybill consignment |
| Part shipment | A single consignment that arrives over two or more flights |
| Ghost cargo report | A cargo report the ICS creates for a house air waybill linked to the original cargo report when a later part of a shipment is reported |
| Number of packages | Packages per consignment, packed so that they cannot be divided without first undoing the packing |
