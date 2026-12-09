package com.mg.biosecurityguide.desktop;

import com.formdev.flatlaf.FlatLaf;
import com.mg.biosecurityguide.data.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/** Full-size local illustration reader for small labels in official diagrams. */
final class MediaViewer {
    private MediaViewer() { }
    static void show(Component owner, String id) {
        try {
            GuideMedia media = GuideMedia.load(); MediaAsset asset = media.find(id);
            if (asset == null) return;
            BufferedImage bitmap;
            try (InputStream stream = media.open(id)) { bitmap = ImageIO.read(stream); }
            if (bitmap == null) throw new java.io.IOException("Invalid image");
            IllustrationDialog dialog = new IllustrationDialog(owner, asset, bitmap);
            dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
            Dimension screen = Toolkit.getDefaultToolkit().getScreenSize(); dialog.setSize(Math.min(1100,screen.width-80),Math.min(800,screen.height-80));
            dialog.setLocationRelativeTo(owner); dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE); dialog.setVisible(true);
        } catch (java.io.IOException error) { JOptionPane.showMessageDialog(owner,"This bundled illustration could not be loaded.","Illustration unavailable",JOptionPane.ERROR_MESSAGE); }
    }

    static void refreshOwned(Component panel, boolean dark) {
        Window owner = SwingUtilities.getWindowAncestor(panel);
        if (owner == null) return;
        for (Window window : owner.getOwnedWindows()) {
            if (window instanceof IllustrationDialog dialog && dialog.isDisplayable()) dialog.refresh(dark);
        }
    }

    private static final class IllustrationDialog extends JDialog {
        private final MediaAsset asset;
        private final BufferedImage bitmap;
        private ViewerPage page;

        IllustrationDialog(Component owner, MediaAsset asset, BufferedImage bitmap) {
            super(SwingUtilities.getWindowAncestor(owner), asset.title, Dialog.ModalityType.MODELESS);
            this.asset = asset;
            this.bitmap = bitmap;
            page = content(asset, bitmap, FlatLaf.isLafDark(), this::dispose);
            setContentPane(page);
        }

        void refresh(boolean dark) {
            int zoom = page.zoom.getSelectedIndex();
            Point position = page.scroll.getViewport().getViewPosition();
            page = content(asset, bitmap, dark, this::dispose);
            setContentPane(page);
            SwingUtilities.updateComponentTreeUI(this);
            validate();
            page.zoom.setSelectedIndex(zoom);
            page.scroll.getViewport().setViewPosition(position);
            repaint();
        }
    }

    static final class ViewerPage extends JPanel {
        final JComboBox<String> zoom = new JComboBox<>(new String[]{"Fit width", "100%", "150%", "200%"});
        final JScrollPane scroll;
        ViewerPage(JLabel image, boolean dark) {
            super(new BorderLayout());
            scroll = Ui.scroll(image, dark);
            setBackground(Ui.background(dark));
        }
    }

    /**
     * The viewer without its window, so it can also be drawn off screen. Zoom and Close sit in the
     * top bar: however tall the caption or the picture, they stay in view.
     */
    static ViewerPage content(MediaAsset asset, BufferedImage bitmap, boolean dark, Runnable close) {
        JLabel image = new JLabel(new ImageIcon(bitmap)); image.getAccessibleContext().setAccessibleName(asset.title + ". " + asset.caption);
        image.setHorizontalAlignment(SwingConstants.CENTER); image.setVerticalAlignment(SwingConstants.TOP);
        image.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24)); image.setOpaque(true); image.setBackground(Ui.background(dark));
        ViewerPage root = new ViewerPage(image, dark);
        JScrollPane scroll = root.scroll; scroll.getVerticalScrollBar().setUnitIncrement(32);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);

        JComboBox<String> zoom = root.zoom;
        zoom.getAccessibleContext().setAccessibleName("Illustration zoom"); zoom.setFont(Ui.font(Font.PLAIN, 13));
        Runnable resize = () -> {
            double scale = zoom.getSelectedIndex() == 0 ? Math.min(1, Math.max(100,scroll.getViewport().getWidth()-48)/(double)bitmap.getWidth())
                : zoom.getSelectedIndex() == 1 ? 1 : zoom.getSelectedIndex() == 2 ? 1.5 : 2;
            int width = Math.max(1,(int)Math.round(bitmap.getWidth()*scale));
            int height = Math.max(1,(int)Math.round(bitmap.getHeight()*scale));
            image.setIcon(scale == 1 ? new ImageIcon(bitmap) : new ImageIcon(bitmap.getScaledInstance(width,height,Image.SCALE_SMOOTH)));
        };
        zoom.addActionListener(e -> resize.run());
        scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter(){
            @Override public void componentResized(java.awt.event.ComponentEvent e){if(zoom.getSelectedIndex()==0)resize.run();}
        });

        JPanel bar = new JPanel(new BorderLayout(16, 0)); bar.setBackground(Ui.surface(dark));
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.line(dark)), BorderFactory.createEmptyBorder(10, 20, 10, 14)));
        JPanel heading = new JPanel(); heading.setOpaque(false); heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.add(Ui.overline("ILLUSTRATION", Ui.accent(dark))); heading.add(Box.createVerticalStrut(2));
        heading.add(Ui.label(asset.title, 16, true, Ui.foreground(dark))); bar.add(heading, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 10, 0)); actions.setOpaque(false);
        JLabel zoomLabel = Ui.label("Zoom", 13, false, Ui.muted(dark)); zoomLabel.setLabelFor(zoom); actions.add(zoomLabel); actions.add(zoom);
        actions.add(new Ui.Pill("Close", null, Ui.Pill.Kind.TONAL, dark, close)); bar.add(actions, BorderLayout.EAST);

        FlowColumn notes = new FlowColumn(6); notes.setOpaque(true); notes.setBackground(Ui.surface(dark));
        notes.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.line(dark)), BorderFactory.createEmptyBorder(14, 20, 16, 20)));
        notes.add(Ui.text(asset.caption, 14, false, Ui.foreground(dark)));
        notes.add(Ui.text(asset.credit + " " + asset.licence, 12, false, Ui.muted(dark)));

        root.add(bar, BorderLayout.NORTH); root.add(scroll, BorderLayout.CENTER); root.add(notes, BorderLayout.SOUTH);
        return root;
    }
}
