# User guide

Biosecurity Guide AU is a free, independent reference for Australian imported-goods work. It supports learning and finding source material; it does not grant accreditation or replace official requirements and directions.

## Find and read a topic

Type in search to see matching topics and sections, or browse the guide by category and topic group. Search matches word forms ("fumigate" finds "fumigation"), American spellings such as "license", and compounds written either way ("air freight" and "airfreight"). A complete word is not matched inside a different word. When nothing matches, search retries once with likely typing errors corrected and says which words it used. Use the glossary for definitions, either within a category/group or across the whole glossary. Some terms belong to several categories, so counts can overlap.

On desktop, **Ctrl+F** or **Ctrl+K** focuses search. **Escape** or **Alt+Left** goes back. Use **Save guide** to keep useful pages under **Saved guides** (Saved in Android navigation), and use recent pages to return to earlier reading.

Guide images are available offline; select one for a larger view. Captions identify official extracts, original diagrams and generated illustrations. Illustrations are not species-identification evidence or a substitute for the cited procedure.

Read the source title, edition and condition/section references on a page. Some AA pages are scope overviews, and older source editions remain identified. The assembly date shown in About is not a certification of current law. Opening an external source link uses your device's browser and may require internet access.

See [content scope](CONTENT_SCOPE.md) for the current page, glossary and question counts, specific form guides and known coverage gaps.

## Settings

Open **Settings** in the desktop sidebar or **More → Settings** on Android.

- Under **Appearance**, choose **System**, **Light** or **Dark**. The **Eucalyptus**, **Ocean** and **Plum** palettes each support both light and dark mode.
- Choose **Custom** to set the accent and background. Pick one of the ready-made colours or enter a six-digit value such as `#275A84`; on desktop, **More colours…** opens a full colour picker. Check the preview, then select **Apply colours**. The app adjusts the displayed colours as needed to keep text readable in the current mode. **Cancel** discards the draft. Choosing another palette keeps your custom colours for next time.
- Under **Reading**, choose **Default**, **Large** or **Larger** text.

Changes are saved on this device. Existing profiles keep their theme mode and text size and start with the Eucalyptus palette.

| Desktop · Eucalyptus in dark mode | Android · Ocean in light mode |
| --- | --- |
| <img src="images/desktop-settings-dark.png" width="550" alt="Desktop Settings with Appearance and Reading controls"> | <img src="images/android-settings-ocean.png" width="200" alt="Android Settings with the Ocean palette and Larger text selected"> |

## Forms and records

The forms/records section explains field groups and supporting information for selected inspection and treatment records. Examples are fictional training notes. They are not completed certificates, official submissions or a substitute for an authorised person's work.

Do not enter real personal, customer or consignment information into an issue or screenshot when asking about an example. Cite the page and field name instead.

## Practise your knowledge

Open **Quiz**, then choose one of three independent tracks:

| Track | Focus |
| --- | --- |
| General Biosecurity Awareness | General concepts and pest awareness |
| AA Classes | Approved arrangements, class conditions, treatments and records |
| Sections 77G & 79 | Customs depots, warehouses and related procedures |

Choose a 10- or 20-question round. A single-answer question has one correct selection; a multiple-answer question requires every correct option and no incorrect option. Each checked answer provides an explanation and related guide.

The final result is **SUCCESS** at 80% or above and **NOT YET PASSED** below 80%. From the results you can retry only the questions you missed, in a new order, before starting another round. Scoring uses the exact number correct, not the rounded displayed percentage. Questions and options are shuffled once per round; questions do not repeat within that round. Later rounds prefer unseen questions, but a finite question bank will eventually repeat.

Recent question history is stored locally. Only questions actually displayed enter that history. There is no online exam, submitted result or qualification. An attempt can survive in-app navigation while the desktop app remains open; Android also restores it after activity recreation. Do not rely on an unfinished attempt surviving every application restart.

On desktop, use Tab to move through the guide links in your results. Press Space to open a guide and Alt+Left to return to the question you were reviewing.

## Editions and updates

In a guide or the source directory, **Open cited edition** opens the document used for the explanation. Where available, **Check current official information** opens the publisher’s current guidance. Both links use your browser and need an internet connection. The guide, citations and practice questions remain available offline.

Desktop downloads are published on the project's [GitHub releases page](https://github.com/MatteoGelsomini/BiosecurityGuide/releases). To ask about joining the Google Play test for Android, email support@matteogelsomini.com. Use only these sources.

The desktop app does not update itself. Home shows the date the guide content was assembled and a **Check for a newer version** link, which opens the releases page in your browser. To report an error in a guide, use **Report a correction** at the end of the guide or in About.

| Edition | Installation or launch | Updating |
| --- | --- | --- |
| Linux installer | Extract the installer archive and run `bash install.sh` | Close the app, then run the new version's installer |
| Windows installer | Run the MSI or EXE installer | Close the app and install the newer version |
| Linux portable | Extract the entire portable archive to a writable, executable filesystem; run `./start.sh` | Extract to a new folder, then copy the old `data` folder while both copies are closed |
| Windows portable | Extract the entire portable ZIP and open `BiosecurityGuide.exe` | Extract to a new folder, then copy the old `data` folder while both copies are closed |
| Android | Install through Google Play when available | Use Google Play updates; do not uninstall first if you need to retain app data |

Desktop editions include Java. Linux also needs compatible system libraries; its installer uses Bash, coreutils and util-linux (`flock`). Portable updates should not be extracted over a running app. Keep the previous folder until the updated app and preferences have been checked.

On Linux, `bash install.sh` opens the graphical installer when a graphical desktop is available. Review **Licences and notices**, check the acknowledgement and select **Install**. **Cancel** leaves the installation and profile unchanged. Use `bash install.sh --console` for the interactive terminal installer, or `bash install.sh --console --yes` only when deliberately requesting an unattended install. Do not use `sudo` for this per-user installer.

Windows retains the native MSI/EXE wizard, with the app's icon and colours and a licence page. Interactive installers display the complete MIT, CC BY 4.0, Apache 2.0, Roboto OFL and source notices; these do not introduce an additional licence agreement. Silent Windows installation can bypass the wizard's licence page. All desktop editions retain the full application notices in `INSTALL-LICENCES.txt` and separate licence files, as well as their Java runtime's own legal directory.

The display name is Biosecurity Guide AU; archive/launcher and profile identifiers may retain the shorter `BiosecurityGuide` name for compatibility. Desktop updating is installer-based. The app has no background update service.

## Local data

Bookmarks, recent pages, preferences and quiz history stay in the local profile. There is no account, telemetry service or cross-device synchronisation in the application. Opening an official source website is a separate browser action.

Installed desktop profile locations are `%APPDATA%/BiosecurityGuide/user.json` on Windows and `${XDG_DATA_HOME:-~/.local/share}/BiosecurityGuide/user.json` on Linux. Android uses private app storage. Portable editions create `data/user.json` beside the `.biosecurity-portable` marker in the extracted application folder.

Installed and portable profiles are independent. Keep the portable marker, close all copies before copying a profile, and never run two copies against the same profile. Preserve a backup before replacing data. Clearing Android app storage removes the local profile; uninstalling normally does so too. Device migration or restoration behaviour can depend on Android and the device manufacturer, as explained in the privacy policy.

About includes the app version, content assembly date, commit identifier, licence text, source notices and the complete [Android app privacy policy](https://matteogelsomini.com/apps/biosecurity-guide-au/privacy). Select **Read privacy policy** for selectable offline text; **Open privacy policy online** explicitly opens your browser. The policy is separate from the licences. Include the version/commit when reporting a problem, and remove personal information from any evidence.
