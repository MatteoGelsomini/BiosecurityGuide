package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.Path;

public final class Main {
    private Main() { }
    public static void main(String[] args) throws Exception {
        Library library = Library.load();
        Path preferences = DesktopPaths.preferences();
        // Read-only smoke check for packaged runtime/content; never opens the real profile.
        if (args.length == 1 && args[0].equals("--verify")) {
            System.out.println("version=" + library.bundle.version);
            System.out.println("commit=" + library.bundle.commit);
            System.out.println("topics=" + library.bundle.topics.size());
            System.out.println("preferences=" + preferences);
            if (new SearchIndex(library).search("s77g").topics.isEmpty()) throw new IllegalStateException("Search verification failed");
            return;
        }
        UserStore user = new UserStore(preferences);
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { /* Swing's bundled look and feel remains available. */ }
            JFrame window = new JFrame("Biosecurity Guide");
            java.net.URL icon = Main.class.getResource("/icon.png");
            if (icon != null) window.setIconImage(new ImageIcon(icon).getImage());
            GuidePanel panel = new GuidePanel(library, user); window.setContentPane(panel);
            window.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            window.addWindowListener(new WindowAdapter() { public void windowClosed(WindowEvent e) { panel.close(); } });
            window.setMinimumSize(new Dimension(760, 560)); window.pack(); window.setLocationRelativeTo(null); window.setVisible(true);
        });
    }
}
