package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.Library;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Optional Linux UI. Only the existing shell engine writes installation files. */
final class InstallerWindow extends JPanel {
    record Bundle(Path directory, String version, Path dataRoot, Path appJar, String manifestSha256) { }

    final JCheckBox reviewed = new JCheckBox("I have reviewed the licence notices.");
    final JButton install = new JButton("Install");
    final JButton close = new JButton("Cancel");
    final JTextArea output = new JTextArea();
    final JLabel status = new JLabel("Ready to install");
    private final JProgressBar progress = new JProgressBar();
    private final Bundle bundle;
    private final Runnable onClose;
    private boolean running;

    static void open(Path directory) throws Exception {
        if (!System.getProperty("os.name").equals("Linux") || GraphicsEnvironment.isHeadless()) {
            throw new IOException("The graphical installer needs a Linux desktop. Use bash install.sh --console instead.");
        }
        Library library = Library.load();
        Path jar = Path.of(InstallerWindow.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Bundle bundle = inspect(directory, jar, library.bundle.version, library.bundle.commit,
            System.getenv(), Path.of(System.getProperty("user.home")));
        SwingUtilities.invokeLater(() -> {
            Ui.theme(Ui.systemDark());
            JFrame frame = new JFrame("Install Biosecurity Guide AU");
            java.net.URL icon = InstallerWindow.class.getResource("/icon.png");
            if (icon != null) frame.setIconImage(new ImageIcon(icon).getImage());
            try {
                InstallerWindow panel = new InstallerWindow(bundle, frame::dispose);
                frame.setContentPane(panel);
                frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
                frame.addWindowListener(new WindowAdapter() {
                    @Override public void windowClosing(WindowEvent event) { panel.requestClose(); }
                });
                frame.getRootPane().setDefaultButton(panel.install);
                frame.setMinimumSize(new Dimension(700, 560));
                frame.setSize(860, 700); frame.setLocationRelativeTo(null); frame.setVisible(true);
            } catch (IOException error) {
                frame.dispose();
                JOptionPane.showMessageDialog(null, error.getMessage(), "Installer could not start", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    InstallerWindow(Bundle bundle, Runnable onClose) throws IOException {
        this.bundle = bundle; this.onClose = onClose;
        boolean dark = Ui.systemDark();
        setLayout(new BorderLayout(0, 18));
        setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        setBackground(Ui.background(dark));
        JPanel heading = Ui.column();
        Ui.add(heading, Ui.overline("OFFLINE DESKTOP INSTALLER", Ui.accent(dark)), 8);
        Ui.add(heading, Ui.label("Biosecurity Guide AU", 28, true, Ui.foreground(dark)), 8);
        Ui.add(heading, Ui.text("Version " + bundle.version() + " · Installs for your account only", 14, false, Ui.muted(dark)), 8);
        Ui.add(heading, Ui.text("Close the app before updating. Saved guides and preferences are kept separately and preserved.",
            14, false, Ui.muted(dark)), 0);
        add(heading, BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP, JTabbedPane.SCROLL_TAB_LAYOUT);
        tabs.getAccessibleContext().setAccessibleName("Installer information and licences");
        tabs.addTab("Licences and notices", textPane(InstallerResources.notices()));
        tabs.addTab("Installation details", textPane(
            "Application files\n" + bundle.dataRoot().resolve("BiosecurityGuide-app")
            + "\n\nSaved guides and preferences (preserved)\n" + bundle.dataRoot().resolve("BiosecurityGuide")
            + "\n\nNo administrator access, internet connection or separate Java installation is needed."
            + "\n\nThe installer verifies the package, keeps older application versions and switches the active version only after copying succeeds."
            + " Downgrades and conflicting copies of the same version are rejected."
            + "\n\nCancel closes this window without creating an installation or user profile."
            + " After installation starts, wait for it to finish before closing this window."));
        output.setEditable(false); output.setLineWrap(true); output.setWrapStyleWord(true);
        output.setFont(Ui.font(Font.PLAIN, 13));
        output.getAccessibleContext().setAccessibleName("Installation log");
        tabs.addTab("Installation log", new JScrollPane(output));
        add(tabs, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout(0, 12)); footer.setOpaque(false);
        reviewed.setOpaque(false); reviewed.addActionListener(event -> install.setEnabled(reviewed.isSelected() && !running));
        footer.add(reviewed, BorderLayout.NORTH);
        JPanel actions = new JPanel(new BorderLayout(12, 0)); actions.setOpaque(false);
        JPanel state = Ui.column(); Ui.add(state, status, 6); progress.setVisible(false); state.add(progress);
        actions.add(state, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); buttons.setOpaque(false);
        close.addActionListener(event -> requestClose());
        install.setEnabled(false);
        install.putClientProperty("JButton.buttonType", "roundRect");
        install.addActionListener(event -> {
            if (!running && reviewed.isSelected()) { tabs.setSelectedIndex(2); startInstall(); }
        });
        buttons.add(close); buttons.add(install); actions.add(buttons, BorderLayout.EAST);
        footer.add(actions, BorderLayout.CENTER); add(footer, BorderLayout.SOUTH);
    }

    private JScrollPane textPane(String value) {
        JTextArea text = new JTextArea(value);
        text.setEditable(false); text.setLineWrap(true); text.setWrapStyleWord(true);
        text.setFont(Ui.font(Font.PLAIN, 14));
        text.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        text.setCaretPosition(0);
        text.getAccessibleContext().setAccessibleName("Full offline licence and installation information");
        return new JScrollPane(text);
    }

    void requestClose() { if (!running) onClose.run(); }

    static List<String> installCommand(Bundle bundle) {
        // Each argument is separate: paths containing spaces or shell metacharacters stay literal.
        return List.of("/bin/bash", bundle.directory().resolve("install.sh").toString(), "--console", "--yes");
    }

    private void startInstall() {
        running = true; install.setEnabled(false); close.setEnabled(false); reviewed.setEnabled(false);
        progress.setVisible(true); progress.setIndeterminate(true); status.setText("Installing…"); output.setText("");
        new SwingWorker<Integer, String>() {
            @Override protected Integer doInBackground() throws Exception {
                // Detect changes while the user read the notices before executing the shell engine.
                verifyForInstall(bundle);
                Process process = new ProcessBuilder(installCommand(bundle)).directory(bundle.directory().toFile())
                    .redirectErrorStream(true).start();
                // Unattended mode is explicit; the engine must never wait for input from the UI.
                process.getOutputStream().close();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line; while ((line = reader.readLine()) != null) publish(line);
                }
                return process.waitFor();
            }
            @Override protected void process(List<String> lines) { for (String line : lines) output.append(line + "\n"); }
            @Override protected void done() {
                boolean succeeded = false;
                try { succeeded = get() == 0; }
                catch (Exception error) { output.append("Installation could not complete: " + error.getMessage() + "\n"); }
                running = false; progress.setIndeterminate(false); progress.setVisible(false);
                status.setText(succeeded ? "Installed — open the app from your application menu." : "Installation failed. Review the log before retrying.");
                close.setText("Close"); close.setEnabled(true);
                reviewed.setEnabled(!succeeded); install.setEnabled(!succeeded && reviewed.isSelected());
            }
        }.execute();
    }

    static Bundle inspect(Path directory, Path appJar, String expectedVersion, String expectedCommit,
                          Map<String, String> environment, Path home) throws Exception {
        Path root = directory.toRealPath();
        Path jar = appJar.toRealPath();
        if (!jar.getParent().equals(root.resolve("BiosecurityGuide/lib/app"))) {
            throw new IOException("Run the installer from its complete, unpacked application bundle.");
        }
        String version = Files.readString(root.resolve("VERSION")).strip();
        String commit = Files.readString(root.resolve("COMMIT")).strip();
        if (!version.matches("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)")
                || !version.equals(expectedVersion) || !commit.equals(expectedCommit)) {
            throw new IOException("Installer version and bundled application do not match.");
        }
        Path relativeJar = root.relativize(jar);
        String manifestHash = verifyChecksums(root, relativeJar, null);
        String configured = environment.get("XDG_DATA_HOME");
        Path dataRoot = configured == null || configured.isEmpty() ? home.resolve(".local/share") : Path.of(configured);
        if (!dataRoot.isAbsolute()) throw new IOException("XDG_DATA_HOME must be absolute");
        return new Bundle(root, version, dataRoot.normalize(), relativeJar, manifestHash);
    }

    static void verifyForInstall(Bundle bundle) throws Exception {
        verifyChecksums(bundle.directory(), bundle.appJar(), bundle.manifestSha256());
    }

    private static String verifyChecksums(Path root, Path appJar, String expectedManifest) throws Exception {
        Pattern row = Pattern.compile("([a-f0-9]{64})  (.+)");
        Set<Path> verified = new HashSet<>();
        byte[] manifest = Files.readAllBytes(root.resolve("SHA256SUMS"));
        String manifestHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(manifest));
        if (expectedManifest != null && !expectedManifest.equals(manifestHash)) {
            throw new IOException("The package changed while the installer was open. Extract a fresh copy and retry.");
        }
        for (String line : new String(manifest, StandardCharsets.UTF_8).split("\\n")) {
            Matcher match = row.matcher(line);
            if (!match.matches()) throw new IOException("Invalid package checksum manifest");
            Path relative = Path.of(match.group(2));
            Path file = root.resolve(relative).normalize();
            if (relative.isAbsolute() || !relative.normalize().equals(relative) || !file.startsWith(root) || !file.toRealPath().startsWith(root)
                    || !Files.isRegularFile(file) || !verified.add(relative)) {
                throw new IOException("Unsafe or duplicated path in package checksum manifest");
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream stream = Files.newInputStream(file)) {
                byte[] buffer = new byte[65536]; int count;
                while ((count = stream.read(buffer)) != -1) digest.update(buffer, 0, count);
            }
            if (!HexFormat.of().formatHex(digest.digest()).equals(match.group(1))) {
                throw new IOException("Package integrity check failed: " + relative);
            }
        }
        if (!verified.contains(Path.of("install.sh")) || !verified.contains(appJar)) {
            throw new IOException("Installer or application is missing from the checksum manifest");
        }
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                if (Files.isSymbolicLink(file) && !file.toRealPath().startsWith(root)) {
                    throw new IOException("A package symlink leaves the bundle");
                }
                if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                        && !file.equals(root.resolve("SHA256SUMS")) && !verified.contains(root.relativize(file))) {
                    throw new IOException("A package file is missing from the checksum manifest");
                }
            }
        }
        return manifestHash;
    }
}
