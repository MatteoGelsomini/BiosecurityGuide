package com.mg.biosecurityguide.desktop;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** A whole-card keyboard-accessible button with width-aware text and vector artwork. */
final class BrowseCard extends JButton {
    private final String title, description, detail, icon;
    private final boolean dark;
    private final float scale;
    BrowseCard(String title, String description, String detail, String icon, boolean dark, float scale, Runnable open) {
        this.title = title; this.description = description; this.detail = detail; this.icon = icon; this.dark = dark; this.scale = scale;
        setText(title); setContentAreaFilled(false); setBorderPainted(false); setOpaque(false); setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); setToolTipText(title + " — " + description);
        getAccessibleContext().setAccessibleName(title); getAccessibleContext().setAccessibleDescription(description + ". " + detail);
        addActionListener(e -> open.run());
    }
    private Font titleFont() { return new Font(Font.SANS_SERIF, Font.BOLD, Math.round(17 * scale)); }
    private Font bodyFont() { return new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(14 * scale)); }
    int heightForWidth(int width) {
        int titleHeight = lines(title, getFontMetrics(titleFont()), Math.max(100,width-100)).size() * getFontMetrics(titleFont()).getHeight();
        int bodyHeight = lines(description, getFontMetrics(bodyFont()), Math.max(100,width-48)).size() * getFontMetrics(bodyFont()).getHeight();
        return 28 + Math.max(40,titleHeight) + 16 + bodyHeight + 50;
    }
    public Dimension getPreferredSize() { return new Dimension(340,heightForWidth(getWidth()>0?getWidth():340)); }
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w=getWidth(),h=getHeight(); boolean active = getModel().isRollover() || getModel().isPressed();
        g.setColor(active ? (dark ? new Color(0x233c3e) : new Color(0xeaf4f0)) : Ui.surface(dark));
        g.fillRoundRect(1,1,w-3,h-3,18,18); g.setColor(isFocusOwner()?Ui.accent(dark):Ui.line(dark));
        g.setStroke(new BasicStroke(isFocusOwner()?2f:1f)); g.drawRoundRect(1,1,w-3,h-3,18,18);
        g.setColor(dark?new Color(0x25413f):new Color(0xe9f3ed)); g.fillRoundRect(22,24,40,40,12,12);
        new GuideIcon(icon,24,Ui.accent(dark)).paintIcon(this,g,30,32);
        g.setColor(Ui.foreground(dark)); g.setFont(titleFont()); FontMetrics fm=g.getFontMetrics();
        List<String> titles=lines(title,fm,w-100); int y=27+fm.getAscent();
        for(String line:titles){g.drawString(line,76,y);y+=fm.getHeight();}
        y=24+Math.max(40,titles.size()*fm.getHeight())+16;
        g.setFont(bodyFont()); fm=g.getFontMetrics(); g.setColor(Ui.muted(dark)); y+=fm.getAscent();
        for(String line:lines(description,fm,w-48)){g.drawString(line,24,y);y+=fm.getHeight();}
        g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,12)); g.setColor(Ui.accent(dark));
        g.drawString(detail,24,h-23); new GuideIcon("arrow",18,Ui.accent(dark)).paintIcon(this,g,w-42,h-37); g.dispose();
    }
    private static List<String> lines(String value, FontMetrics fm, int width) {
        List<String> lines=new ArrayList<>(); String current="";
        for(String word:value.split("\\s+")) {
            if(!current.isEmpty() && fm.stringWidth(current+" "+word)>width){lines.add(current);current=word;}
            else current=current.isEmpty()?word:current+" "+word;
        }
        if(!current.isEmpty())lines.add(current); return lines;
    }
    static final class Grid extends JPanel {
        Grid() { setOpaque(false); setLayout(null); }
        @Override public void setBounds(int x,int y,int width,int height) {
            boolean changed=width!=getWidth();super.setBounds(x,y,width,height);
            if(changed && getParent()!=null){
                // BoxLayout caches preferred heights. Changing columns must invalidate that cache.
                invalidate();getParent().invalidate();revalidate();
            }
        }
        private int columns(int width) { return width>=680?2:1; }
        private int layoutCards(boolean apply) {
            int w=getWidth(); if(w<=0 && getParent()!=null) w=getParent().getWidth()-64; if(w<=0)w=800;
            int cols=columns(w),gap=16,cardWidth=(w-gap*(cols-1))/cols,y=0;
            for(int i=0;i<getComponentCount();i+=cols){
                int height=0;
                for(int j=0;j<cols && i+j<getComponentCount();j++)height=Math.max(height,((BrowseCard)getComponent(i+j)).heightForWidth(cardWidth));
                if(apply)for(int j=0;j<cols && i+j<getComponentCount();j++)getComponent(i+j).setBounds(j*(cardWidth+gap),y,cardWidth,height);
                y+=height+gap;
            }
            return Math.max(0,y-gap);
        }
        public Dimension getPreferredSize(){return new Dimension(400,layoutCards(false));}
        public Dimension getMaximumSize(){return new Dimension(Integer.MAX_VALUE,getPreferredSize().height);}
        public void doLayout(){layoutCards(true);}
    }
}
