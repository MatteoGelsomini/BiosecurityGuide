# Visual design and rendering

Android and desktop share a visual system while retaining native controls: warm paper backgrounds, eucalyptus green from the brand mark, amber cautions, rounded cards and pill-shaped actions. Use one filled primary action per screen and maintain readable contrast in both appearances.

## Where the design lives

- The shared accent, text, surfaces and Home gradient come from [`AppPalette.java`](../shared/src/main/java/com/mg/biosecurityguide/data/AppPalette.java). Eucalyptus is the original palette. When adding a preset, verify the light and dark variants, button labels, links and highlighted rows. Keep warning and quiz outcome colours tied to their meaning. A palette whose paper is too light for dark mode gets a derived night background: as deep as the Eucalyptus night, with a trace of the accent. A background the reader chose dark is kept. The ready-made custom colours (`ACCENT_SWATCHES`, `BACKGROUND_SWATCHES`) and the colour that stands for each palette in a list (`emblem`) are defined there too, so both interfaces offer the same choices.
- Desktop fonts and shared controls are in [`Ui.java`](../desktopApp/src/main/java/com/mg/biosecurityguide/desktop/Ui.java), including `Pill`, `Surface`, `Page` and the brand mark's tile.
- Android equivalents are in [`Skin.java`](../androidApp/src/main/java/com/mg/biosecurityguide/android/Skin.java).
- Desktop guide text is styled by [`PageRenderer.java`](../desktopApp/src/main/java/com/mg/biosecurityguide/desktop/PageRenderer.java). [`GuideKit.java`](../desktopApp/src/main/java/com/mg/biosecurityguide/desktop/GuideKit.java) paints guide boxes and callouts that Swing's HTML renderer cannot represent faithfully.
- The brand mark (shield, leaf and amber dot) is defined once in [`BrandMark.java`](../shared/src/main/java/com/mg/biosecurityguide/design/BrandMark.java) on the grid of `design/icon.svg`, so the mark inside both apps matches the launcher, installer and banner artwork. `Ui.Mark` and Android's `BrandDrawable` only supply the drawing adapter and the tile; small in-app tiles enlarge the mark and thicken its veins. Change the shape there and in `design/icon.svg` together.
- Category/guide icons are defined once on a 24-unit grid in [`IconShapes.java`](../shared/src/main/java/com/mg/biosecurityguide/design/IconShapes.java); each platform's `GuideIcon` supplies the drawing adapter. Change shapes in the shared definition, not separately per platform. Content illustrations have separate attribution and binary-review requirements.

## Typography

Desktop bundles Roboto 3.016 regular, bold, italic and bold italic under `desktopApp/src/main/resources/fonts`; Android uses its system typeface. Preserve the unchanged font files, [provenance](../licenses/Roboto.provenance.json), reviewed binary hashes and [SIL OFL 1.1 licence](../licenses/OFL-1.1-Roboto.txt). The complete font licence is readable in About.

[`TypefaceTest`](../desktopApp/src/test/java/com/mg/biosecurityguide/desktop/TypefaceTest.java) checks that guide and quiz characters can be drawn by the typeface. Do not silently substitute fonts or remove the licence when changing packaging.

## Layout constraints

Desktop content uses a centred column capped by `Ui.CONTENT_WIDTH` (currently 800 px). `Ui.columnInsets` aligns scrolling content with search. Keep new pages inside that column rather than adding independent offsets.

Swing's HTML support is limited. Shared lengths between `PageRenderer` and `GuideKit` use `pt`: the renderer treats points and CSS pixels differently, and earlier `px` lengths made illustrations wider than the available column. Do not assume modern browser CSS support or add an embedded browser to solve a styling issue.

On sufficiently wide desktop content areas (about 1300 px), the guide section list occupies a fixed side rail and marks the current section. Narrower windows keep the section list above the guide.

Android uses a compact layout on short landscape screens: search joins the title row and navigation labels sit beside icons. Check both portrait and constrained landscape sizes when changing headers, navigation or content spacing.

Android tables fit the available width where possible; otherwise each row becomes a labelled record. They must not require sideways scrolling.

Use the same vocabulary on both interfaces: Home, Glossary, Saved guides (Saved in Android navigation), Quiz; Save guide / Remove from saved; Start quiz, Resume quiz, Choose another quiz.

Use existing visual components before adding new assets. Preserve text selection in the offline licence panels and privacy policy, source attribution near illustrations, useful image descriptions, readable text scaling and clear single/multiple-answer quiz controls. The privacy policy remains separate from licensing; opening its full text must not launch a browser.

## Review changes

[`VisualTourTest`](../desktopApp/src/test/java/com/mg/biosecurityguide/desktop/VisualTourTest.java) renders the desktop screens, illustration viewer and icon set in both appearances and at window-size extremes. It fails on pages wider than their viewport. Generated images are under the desktop module's `screenshots` build directory, including when `BIOSECURITY_BUILD_ROOT` relocates that directory.

Review the generated images as well as the test result. Check keyboard navigation, focus visibility, text size and scrolling in a real desktop session. Android has no equivalent automated capture in the current project, so review it on a device/emulator. Keep screenshots used in public reports free of personal or employer information.
