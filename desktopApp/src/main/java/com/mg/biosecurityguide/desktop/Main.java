package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

public final class Main {
    private Main() { }
    public static void main(String[] args) throws Exception {
        configureRendering(System.getProperties());
        // The installer must not read or create an installed/portable user profile.
        if (args.length > 0 && args[0].equals("--installer")) {
            if (args.length != 2) throw new IllegalArgumentException("Expected --installer <unpacked Linux bundle>");
            InstallerWindow.open(Path.of(args[1]));
            return;
        }
        Library library = Library.load();
        Path preferences = DesktopPaths.preferences();
        // Read-only smoke check for packaged runtime/content; never opens the real profile.
        if (args.length > 0 && args[0].equals("--verify")) {
            if (args.length != 1 && !(args.length == 3 && args[1].equals("--output"))) {
                throw new IllegalArgumentException("Expected --verify [--output <new report file>]");
            }
            if (new SearchIndex(library).search("s77g").topics.isEmpty()) throw new IllegalStateException("Search verification failed");
            String report = "version=" + library.bundle.version + "\n"
                + "commit=" + library.bundle.commit + "\n"
                + "topics=" + library.bundle.topics.size() + "\n"
                + "preferences=" + preferences + "\n";
            // A Windows GUI launcher may have no stdout handle. CI can request a
            // new report file while still exercising this native launcher/runtime.
            if (args.length == 3) Files.writeString(Path.of(args[2]), report, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            System.out.print(report);
            return;
        }
        UserStore user = new UserStore(preferences);
        SwingUtilities.invokeLater(() -> {
            Ui.theme(user.theme.equals("Dark") || user.theme.equals("System") && Ui.systemDark(), user);
            JFrame window = new JFrame("Biosecurity Guide AU");
            java.net.URL icon = Main.class.getResource("/icon.png");
            if (icon != null) window.setIconImage(new ImageIcon(icon).getImage());
            GuidePanel panel = new GuidePanel(library, user); window.setContentPane(panel);
            window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            window.addWindowListener(new WindowAdapter() { public void windowClosed(WindowEvent e) { panel.close(); } });
            window.setMinimumSize(new Dimension(760, 560)); window.pack(); window.setLocationRelativeTo(null); window.setVisible(true);
        });
    }

    /** Apply the Linux repaint workaround before AWT selects its rendering pipeline. */
    static void configureRendering(Properties properties) {
        if ("Linux".equals(properties.getProperty("os.name"))
                && properties.getProperty("sun.java2d.xrender") == null) {
            properties.setProperty("sun.java2d.xrender", "false");
        }
    }
}
