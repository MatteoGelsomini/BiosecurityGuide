package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.Library;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.lang.module.ModuleFinder;

/** Build-time resources for the native Windows wizard and offline installers. */
public final class InstallerResources {
    private InstallerResources() { }

    static Map<String, String> noticeTitles() {
        Map<String, String> titles = new LinkedHashMap<>();
        titles.put("LICENSE.txt", "Application code and original icons — MIT");
        titles.put("CONTENT-LICENSE.txt", "Original guide content and source attribution");
        titles.put("CC-BY-4.0.txt", "Creative Commons Attribution 4.0 — full legal code");
        titles.put("THIRD_PARTY_NOTICES.txt", "Third-party notices and official source terms");
        titles.put("APACHE-2.0.txt", "Apache License 2.0 — dependency licence");
        titles.put("OFL-1.1.txt", "SIL Open Font License 1.1 — bundled Roboto fonts");
        return titles;
    }

    static String notices() throws IOException {
        StringBuilder text = new StringBuilder("Biosecurity Guide AU — licences and notices\n\n")
            .append("This free, independent reference is provided under the licences below.\n")
            .append("These notices do not add an end-user licence agreement or change those licences.\n")
            .append("Official source documents retain their own terms and attribution.\n")
            .append("The bundled Java runtime retains its distribution's notices in its legal directory.\n")
            .append("The application, content and dependency notices are also readable in the app's About screen.\n");
        for (Map.Entry<String, String> entry : noticeTitles().entrySet()) {
            text.append("\n\n============================================================\n")
                .append(entry.getValue()).append('\n')
                .append("============================================================\n\n")
                .append(Library.notice(entry.getKey()));
        }
        return text.toString();
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("Expected the generated resources directory");
        Path output = Path.of(args[0]).toAbsolutePath().normalize();
        Path notices = Files.createDirectories(output.resolve("notices"));
        for (String file : noticeTitles().keySet()) {
            Files.writeString(notices.resolve(file), Library.notice(file), StandardCharsets.UTF_8);
        }
        Files.writeString(notices.resolve("INSTALL-LICENCES.txt"), notices(), StandardCharsets.UTF_8);
        Path windows = Files.createDirectories(output.resolve("windows"));
        writeBitmap(windows.resolve("banner.bmp"), 493, 58, false);
        writeBitmap(windows.resolve("dialog.bmp"), 493, 312, true);
        Files.deleteIfExists(windows.resolve("overrides.wxi"));
        if (System.getProperty("os.name").startsWith("Windows")) {
            // Use the installed JDK's template, retaining its native wizard and
            // upgrade behavior. overrides.wxi is included BEFORE Product, where
            // injecting a Fragment violates WiX 3's required root element order.
            Files.writeString(windows.resolve("main.wxs"),
                brandWindowsTemplate(packagingResource("main.wxs"), windows), StandardCharsets.UTF_8);
        }
    }

    static String packagingResource(String name) throws IOException {
        var module = ModuleFinder.ofSystem().find("jdk.jpackage")
            .orElseThrow(() -> new IOException("The selected JDK has no jdk.jpackage module"));
        // JDK distributions may omit separate .jmod archives. The runtime image
        // still contains the exact resources used by its jpackage executable.
        try (var reader = module.open();
             var stream = reader.open("jdk/jpackage/internal/resources/" + name)
                 .orElseThrow(() -> new IOException("Missing native jpackage resource: " + name))) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    static String brandWindowsTemplate(String template, Path windows) throws IOException {
        int end = template.indexOf("</Product>");
        if (end < 0 || end != template.lastIndexOf("</Product>") || !template.contains("<Product")
                || template.contains("WixUIBannerBmp") || template.contains("WixUIDialogBmp")) {
            throw new IOException("Unsupported jpackage Windows template; review its native branding insertion point");
        }
        String branding = "    <WixVariable Id=\"WixUIBannerBmp\" Value=\"" + xml(windows.resolve("banner.bmp").toString()) + "\"/>\n"
            + "    <WixVariable Id=\"WixUIDialogBmp\" Value=\"" + xml(windows.resolve("dialog.bmp").toString()) + "\"/>\n";
        return template.substring(0, end) + branding + template.substring(end);
    }

    private static String xml(String value) {
        return value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static void writeBitmap(Path path, int width, int height, boolean welcome) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE); g.fillRect(0, 0, width, height);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            BufferedImage icon = ImageIO.read(InstallerResources.class.getResource("/icon.png"));
            if (welcome) {
                // Native welcome/finish text occupies the right; retain its white background.
                g.setColor(Ui.ACCENT); g.fillRect(0, 0, 164, height);
                g.setColor(new Color(0x327568)); g.fillOval(-65, 195, 260, 260);
                g.drawImage(icon, 30, 44, 104, 104, null);
            } else {
                // Native title/subtitle occupy the left of the header strip.
                g.setColor(Ui.ACCENT); g.fillRect(0, height - 4, width, 4);
                g.drawImage(icon, width - 58, 4, 46, 46, null);
            }
        } finally { g.dispose(); }
        if (!ImageIO.write(image, "bmp", path.toFile())) throw new IOException("BMP image writer is unavailable");
    }
}
