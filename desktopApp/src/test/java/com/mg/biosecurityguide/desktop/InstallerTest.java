package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.Library;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import static org.junit.Assert.*;

public class InstallerTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    @Test public void generatedNoticesPreserveEveryFullBundledLicence() throws Exception {
        Path output = temp.newFolder("resources with & spaces").toPath();
        InstallerResources.main(new String[]{output.toString()});
        String aggregate = Files.readString(output.resolve("notices/INSTALL-LICENCES.txt"));
        for (String file : InstallerResources.noticeTitles().keySet()) {
            String expected = Library.notice(file);
            assertEquals(file, expected, Files.readString(output.resolve("notices").resolve(file)));
            assertTrue(file + " must be complete in the installer", aggregate.contains(expected));
        }
        assertTrue(aggregate.contains("do not add an end-user licence agreement"));
        assertFalse(Files.exists(output.resolve("windows/overrides.wxi")));
        if (System.getProperty("os.name").startsWith("Windows")) {
            String template = Files.readString(output.resolve("windows/main.wxs"));
            assertTrue(template.contains("WixUIBannerBmp"));
            assertTrue(template.contains("WixUIDialogBmp"));
            assertTrue(template.contains("JpProductUpgradeCode"));
        }
        for (String file : List.of("banner.bmp", "dialog.bmp")) {
            Path bitmap = output.resolve("windows").resolve(file);
            BufferedImage image = ImageIO.read(bitmap.toFile());
            assertEquals(493, image.getWidth());
            assertEquals(file.equals("banner.bmp") ? 58 : 312, image.getHeight());
            assertEquals("Native dialog text must remain on white", Color.WHITE.getRGB(), image.getRGB(250, 10));
            byte[] bytes = Files.readAllBytes(bitmap);
            assertEquals('B', bytes[0]); assertEquals('M', bytes[1]);
            assertEquals("Native wizard bitmap should be 24-bit RGB", 24, bytes[28] & 0xff);
        }
    }

    @Test public void windowsBrandingPreservesNativeTemplateAndUsesProductScope() throws Exception {
        String original = "<Wix xmlns=\"http://schemas.microsoft.com/wix/2006/wi\">"
            + "<?include $(var.JpConfigDir)/overrides.wxi ?>"
            + "<Product Id=\"$(var.JpProductCode)\" UpgradeCode=\"$(var.JpProductUpgradeCode)\">"
            + "<Package/><UIRef Id=\"JpUI\"/></Product></Wix>";
        Path windows = temp.newFolder("branding & spaces").toPath();
        String branded = InstallerResources.brandWindowsTemplate(original, windows);
        var factory = javax.xml.parsers.DocumentBuilderFactory.newInstance(); factory.setNamespaceAware(true);
        var document = factory.newDocumentBuilder().parse(new java.io.ByteArrayInputStream(branded.getBytes(StandardCharsets.UTF_8)));
        var variables = document.getElementsByTagNameNS("http://schemas.microsoft.com/wix/2006/wi", "WixVariable");
        assertEquals(2, variables.getLength());
        for (int i = 0; i < variables.getLength(); i++) assertEquals("Product", variables.item(i).getParentNode().getLocalName());
        assertTrue(branded.contains("&amp;"));
        assertEquals(original, branded.replaceAll("    <WixVariable[^>]+/>\\n", ""));
        assertThrows(java.io.IOException.class, () -> InstallerResources.brandWindowsTemplate(branded, windows));
        assertThrows(java.io.IOException.class, () -> InstallerResources.brandWindowsTemplate("<Wix/>", windows));
    }

    @Test public void packagingResourcesComeFromTheRunningJdkModule() throws Exception {
        assertFalse(InstallerResources.packagingResource("MainResources.properties").isBlank());
        assertThrows(java.io.IOException.class, () -> InstallerResources.packagingResource("missing-template.fixture"));
    }

    @Test public void inspectingAndCancellingNeverCreateInstallationOrProfile() throws Exception {
        Path root = bundle(); Path data = temp.getRoot().toPath().resolve("untouched data");
        Set<Path> original = entries(root);
        InstallerWindow.Bundle inspected = inspect(root, data);
        assertEquals(data, inspected.dataRoot());
        AtomicBoolean closed = new AtomicBoolean();
        SwingUtilities.invokeAndWait(() -> {
            Ui.theme(false);
            try {
                InstallerWindow panel = new InstallerWindow(inspected, () -> closed.set(true));
                assertFalse(panel.install.isEnabled());
                panel.install.doClick();
                assertEquals("Ready to install", panel.status.getText());
                panel.reviewed.doClick(); assertTrue(panel.install.isEnabled());
                panel.close.doClick();
                capture(panel);
            } catch (Exception error) { throw new RuntimeException(error); }
        });
        assertTrue(closed.get());
        assertFalse(Files.exists(data));
        assertEquals(original, entries(root));
    }

    @Test public void invocationTreatsBundlePathAsOneLiteralArgument() throws Exception {
        Path root = bundle(); Path data = temp.getRoot().toPath().resolve("data");
        List<String> command = InstallerWindow.installCommand(inspect(root, data));
        assertEquals(List.of("/bin/bash", root.toRealPath().resolve("install.sh").toString(), "--console", "--yes"), command);
        assertFalse(command.contains("-c"));
        assertFalse(Files.exists(data));
    }

    @Test public void corruptedBundleAndMismatchedApplicationAreRejectedReadOnly() throws Exception {
        Path root = bundle(); Path data = temp.getRoot().toPath().resolve("data");
        Files.writeString(root.resolve("install.sh"), "modified installer");
        assertThrows(Exception.class, () -> inspect(root, data));
        assertFalse(Files.exists(data));
        checksums(root);
        assertThrows(Exception.class, () -> InstallerWindow.inspect(root, root.resolve("BiosecurityGuide/lib/app/desktop.jar"),
            "9.9.9", "test", Map.of("XDG_DATA_HOME", data.toString()), temp.getRoot().toPath()));
        assertThrows(Exception.class, () -> InstallerWindow.inspect(root, root.resolve("install.sh"),
            "1.0.0", "test", Map.of("XDG_DATA_HOME", data.toString()), temp.getRoot().toPath()));
        assertFalse(Files.exists(data));
    }

    @Test public void unlistedInstallerAndManifestTraversalAreRejected() throws Exception {
        Path root = bundle(); Path data = temp.getRoot().toPath().resolve("data");
        Path manifest = root.resolve("SHA256SUMS");
        String original = Files.readString(manifest);
        Files.writeString(manifest, original.lines().filter(row -> !row.endsWith("  install.sh"))
            .collect(Collectors.joining("\n")) + "\n");
        assertThrows(Exception.class, () -> inspect(root, data));
        Files.writeString(manifest, original + "0".repeat(64) + "  ../outside\n");
        assertThrows(Exception.class, () -> inspect(root, data));
        assertFalse(Files.exists(data));
    }

    @Test public void omittedDependencyAndPostReviewChangesAreRejected() throws Exception {
        Path root = bundle(); Path data = temp.getRoot().toPath().resolve("data");
        Files.writeString(root.resolve("BiosecurityGuide/lib/app/unlisted.jar"), "unverified dependency");
        assertThrows(Exception.class, () -> inspect(root, data));
        checksums(root);
        InstallerWindow.Bundle inspected = inspect(root, data);
        Files.writeString(root.resolve("install.sh"), "changed after the notices were opened");
        assertThrows(Exception.class, () -> InstallerWindow.verifyForInstall(inspected));
        checksums(root);
        assertThrows(Exception.class, () -> InstallerWindow.verifyForInstall(inspected));
        assertFalse(Files.exists(data));
    }

    private Path bundle() throws Exception {
        Path root = temp.newFolder("bundle with spaces & $literal").toPath();
        Files.createDirectories(root.resolve("BiosecurityGuide/lib/app"));
        Files.writeString(root.resolve("BiosecurityGuide/lib/app/desktop.jar"), "application fixture");
        Files.writeString(root.resolve("install.sh"), "installer fixture");
        Files.writeString(root.resolve("VERSION"), "1.0.0\n");
        Files.writeString(root.resolve("COMMIT"), "test\n"); checksums(root); return root;
    }

    private InstallerWindow.Bundle inspect(Path root, Path data) throws Exception {
        return InstallerWindow.inspect(root, root.resolve("BiosecurityGuide/lib/app/desktop.jar"), "1.0.0", "test",
            Map.of("XDG_DATA_HOME", data.toString()), temp.getRoot().toPath());
    }

    private static Set<Path> entries(Path root) throws Exception {
        try (Stream<Path> stream = Files.walk(root)) { return stream.collect(Collectors.toSet()); }
    }

    private static void checksums(Path root) throws Exception {
        List<String> rows = new ArrayList<>();
        for (Path file : entries(root)) {
            if (Files.isRegularFile(file) && !file.getFileName().toString().equals("SHA256SUMS")) {
                String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
                rows.add(hash + "  " + root.relativize(file).toString().replace('\\', '/'));
            }
        }
        Collections.sort(rows); Files.writeString(root.resolve("SHA256SUMS"), String.join("\n", rows) + "\n", StandardCharsets.UTF_8);
    }

    private static void capture(InstallerWindow panel) throws Exception {
        panel.setSize(860, 700); layout(panel);
        BufferedImage image = new BufferedImage(860, 700, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics(); panel.printAll(graphics); graphics.dispose();
        Path output = Path.of(System.getProperty("screenshots.dir", "build/screenshots")); Files.createDirectories(output);
        ImageIO.write(image, "png", output.resolve("installer-licences.png").toFile());
    }
    private static void layout(Container container) {
        container.doLayout(); for (Component child : container.getComponents()) if (child instanceof Container) layout((Container) child);
    }
}
