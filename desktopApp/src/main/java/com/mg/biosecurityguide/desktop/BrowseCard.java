package com.mg.biosecurityguide.desktop;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * A whole-card keyboard-accessible button with width-aware text and vector artwork.
 * With an icon it is a category card; without one it is a compact guide row.
 */
final class BrowseCard extends JButton {
    private final String title, description, detail, icon;
    private final boolean dark;
    private final float scale;
    BrowseCard(String title, String description, String detail, String icon, boolean dark, float scale, Runnable open) {
        this.title = title; this.description = description; this.detail = detail; this.icon = icon; this.dark = dark; this.scale = scale;
        setText(title); setContentAreaFilled(false); setBorderPainted(false); setOpaque(false); setFocusPainted(false); setRolloverEnabled(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); setToolTipText(title + " — " + description);
        getAccessibleContext().setAccessibleName(title);
        getAccessibleContext().setAccessibleDescription(detail.isEmpty() ? description : description + ". " + detail);
        addActionListener(e -> open.run());
    }
    private boolean compact() { return icon == null; }
    private Font titleFont() { return Ui.font(Font.BOLD, (compact() ? 15 : 17) * scale); }
    private Font bodyFont() { return Ui.font(Font.PLAIN, (compact() ? 13 : 14) * scale); }
    private int titleWidth(int width) { return Math.max(100, compact() ? width - 70 : width - 106); }
    private int bodyWidth(int width) { return Math.max(100, compact() ? width - 70 : width - 48); }
    int heightForWidth(int width) {
        FontMetrics titles = getFontMetrics(titleFont()), body = getFontMetrics(bodyFont());
        int titleHeight = lines(title, titles, titleWidth(width)).size() * titles.getHeight();
        int bodyHeight = lines(description, body, bodyWidth(width)).size() * body.getHeight();
        if (compact()) return 18 + titleHeight + 5 + bodyHeight + (detail.isEmpty() ? 0 : 8 + getFontMetrics(Ui.overlineFont(11)).getHeight()) + 21;
        return 24 + Math.max(44, titleHeight) + 14 + bodyHeight + 54;
    }
    public Dimension getPreferredSize() { return new Dimension(340,heightForWidth(getWidth()>0?getWidth():340)); }
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Ui.smooth(graphics);
        int w = getWidth(), h = getHeight();
        boolean over = getModel().isRollover(), pressed = getModel().isPressed(), focus = isFocusOwner();
        Color stroke = focus || over ? Ui.accent(dark) : Ui.line(dark);
        Ui.paintCard(g, w, h, Ui.CARD_ARC, pressed ? Ui.tint(dark) : Ui.surface(dark), stroke, focus ? 2f : 1f, over && !dark);
        int bottom = h - 4;
        if (compact()) {
            g.setFont(titleFont()); FontMetrics fm = g.getFontMetrics(); g.setColor(Ui.foreground(dark));
            List<String> titles = lines(title, fm, titleWidth(w)); int y = 18 + fm.getAscent();
            for (String line : titles) { g.drawString(line, 22, y); y += fm.getHeight(); }
            y = 18 + titles.size() * fm.getHeight() + 5;
            g.setFont(bodyFont()); fm = g.getFontMetrics(); g.setColor(Ui.muted(dark)); y += fm.getAscent();
            for (String line : lines(description, fm, bodyWidth(w))) { g.drawString(line, 22, y); y += fm.getHeight(); }
            if (!detail.isEmpty()) { g.setFont(Ui.overlineFont(11)); g.setColor(Ui.accent(dark)); g.drawString(detail, 22, y - fm.getAscent() + 8 + g.getFontMetrics().getAscent()); }
            new GuideIcon("chevron", 18, over || focus ? Ui.accent(dark) : Ui.muted(dark)).paintIcon(this, g, w - 38, (bottom - 18) / 2);
        } else {
            g.setColor(Ui.tint(dark)); g.fillRoundRect(24, 24, 44, 44, 14, 14);
            new GuideIcon(icon, 24, Ui.accent(dark)).paintIcon(this, g, 34, 34);
            g.setColor(Ui.foreground(dark)); g.setFont(titleFont()); FontMetrics fm = g.getFontMetrics();
            List<String> titles = lines(title, fm, titleWidth(w));
            int titleHeight = titles.size() * fm.getHeight(), y = 24 + Math.max(0, (44 - titleHeight) / 2) + fm.getAscent();
            for (String line : titles) { g.drawString(line, 82, y); y += fm.getHeight(); }
            y = 24 + Math.max(44, titleHeight) + 14;
            g.setFont(bodyFont()); fm = g.getFontMetrics(); g.setColor(Ui.muted(dark)); y += fm.getAscent();
            for (String line : lines(description, fm, bodyWidth(w))) { g.drawString(line, 24, y); y += fm.getHeight(); }
            g.setFont(Ui.overlineFont(11)); g.setColor(Ui.accent(dark)); g.drawString(detail, 24, bottom - 20);
            new GuideIcon("arrow", 18, over || focus ? Ui.accent(dark) : Ui.muted(dark)).paintIcon(this, g, w - 44 + (over ? 3 : 0), bottom - 34);
        }
        g.dispose();
    }
    static List<String> lines(String value, FontMetrics fm, int width) {
        List<String> lines=new ArrayList<>(); String current="";
        for(String word:value.split("\\s+")) {
            if(!current.isEmpty() && fm.stringWidth(current+" "+word)>width){lines.add(current);current=word;}
            else current=current.isEmpty()?word:current+" "+word;
        }
        if(!current.isEmpty())lines.add(current); return lines;
    }
    static final class Grid extends JPanel implements FlowColumn.WidthAware {
        Grid() { setOpaque(false); setLayout(null); }
        @Override public void setBounds(int x,int y,int width,int height) {
            boolean changed=width!=getWidth();super.setBounds(x,y,width,height);
            if(changed && getParent()!=null){
                // Changing columns changes the height; the cached layout must not survive it.
                invalidate();getParent().invalidate();revalidate();
            }
        }
        private int columns(int width) { return width>=620?2:1; }
        private int layoutCards(int w, boolean apply) {
            if(w<=0 && getParent()!=null) w=getParent().getWidth()-72; if(w<=0)w=800;
            int cols=columns(w),gap=14,cardWidth=(w-gap*(cols-1))/cols,y=0;
            for(int i=0;i<getComponentCount();i+=cols){
                int height=0;
                for(int j=0;j<cols && i+j<getComponentCount();j++)height=Math.max(height,((BrowseCard)getComponent(i+j)).heightForWidth(cardWidth));
                if(apply)for(int j=0;j<cols && i+j<getComponentCount();j++)getComponent(i+j).setBounds(j*(cardWidth+gap),y,cardWidth,height);
                y+=height+gap;
            }
            return Math.max(0,y-gap);
        }
        public int heightForWidth(int width){return layoutCards(width,false);}
        public Dimension getPreferredSize(){return new Dimension(400,layoutCards(getWidth(),false));}
        public Dimension getMaximumSize(){return new Dimension(Integer.MAX_VALUE,getPreferredSize().height);}
        public void doLayout(){layoutCards(getWidth(),true);}
    }
}
