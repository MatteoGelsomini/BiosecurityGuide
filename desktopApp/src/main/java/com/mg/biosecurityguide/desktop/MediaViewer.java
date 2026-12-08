package com.mg.biosecurityguide.desktop;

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
            JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(owner), asset.title, Dialog.ModalityType.MODELESS);
            JLabel image = new JLabel(new ImageIcon(bitmap)); image.getAccessibleContext().setAccessibleName(asset.title + ". " + asset.caption);
            image.setHorizontalAlignment(SwingConstants.CENTER); image.setVerticalAlignment(SwingConstants.TOP);
            JScrollPane scroll = new JScrollPane(image); scroll.getVerticalScrollBar().setUnitIncrement(32);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING));
            JComboBox<String> zoom = new JComboBox<>(new String[]{"Fit width", "100%", "150%", "200%"});
            zoom.getAccessibleContext().setAccessibleName("Illustration zoom");
            Runnable resize = () -> {
                double scale = zoom.getSelectedIndex() == 0 ? Math.min(1, Math.max(100,scroll.getViewport().getWidth()-24)/(double)bitmap.getWidth())
                    : zoom.getSelectedIndex() == 1 ? 1 : zoom.getSelectedIndex() == 2 ? 1.5 : 2;
                int width = Math.max(1,(int)Math.round(bitmap.getWidth()*scale));
                int height = Math.max(1,(int)Math.round(bitmap.getHeight()*scale));
                image.setIcon(scale == 1 ? new ImageIcon(bitmap) : new ImageIcon(bitmap.getScaledInstance(width,height,Image.SCALE_SMOOTH)));
            };
            zoom.addActionListener(e -> resize.run());
            scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter(){
                @Override public void componentResized(java.awt.event.ComponentEvent e){if(zoom.getSelectedIndex()==0)resize.run();}
            });
            actions.add(new JLabel("Zoom")); actions.add(zoom);
            JButton close = new JButton("Close"); close.addActionListener(e -> dialog.dispose()); actions.add(close);
            dialog.add(actions,BorderLayout.NORTH); dialog.add(scroll,BorderLayout.CENTER);
            JTextArea credit = new JTextArea(asset.caption + "\n" + asset.credit + " " + asset.licence);
            credit.setEditable(false); credit.setLineWrap(true); credit.setWrapStyleWord(true); credit.setRows(4);credit.setBorder(BorderFactory.createEmptyBorder(10,14,10,14));
            dialog.add(credit,BorderLayout.SOUTH);
            dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
            Dimension screen = Toolkit.getDefaultToolkit().getScreenSize(); dialog.setSize(Math.min(1100,screen.width-80),Math.min(800,screen.height-80));
            dialog.setLocationRelativeTo(owner); dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE); dialog.setVisible(true);resize.run();
        } catch (java.io.IOException error) { JOptionPane.showMessageDialog(owner,"This bundled illustration could not be loaded.","Illustration unavailable",JOptionPane.ERROR_MESSAGE); }
    }
}
