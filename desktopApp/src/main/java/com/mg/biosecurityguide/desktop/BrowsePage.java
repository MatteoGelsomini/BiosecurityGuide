package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import com.mg.biosecurityguide.design.BrandMark;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

final class BrowsePage {
    private BrowsePage() { }
    static JComponent create(Library library, UserStore user, String route, boolean dark, Consumer<String> open) {
        Ui.Page page=new Ui.Page(dark);
        if(route.equals("home")) {
            Ui.add(page,new Hero(dark,
                new Ui.Pill("Explore the glossary","book",Ui.Pill.Kind.ON_BRAND,dark,()->open.accept("glossary")),
                new Ui.Pill("Your saved guides","bookmark",Ui.Pill.Kind.ON_BRAND,dark,()->open.accept("bookmarks"))),34);
            Ui.add(page,Ui.label("Browse by category",21,true,Ui.foreground(dark)),6);
            Ui.add(page,Ui.label(library.bundle.categories.size()+" categories  ·  "+library.bundle.topics.size()+" guides  ·  "+library.bundle.glossary.size()+" terms",13,false,Ui.muted(dark)),18);
            BrowseCard.Grid cards=new BrowseCard.Grid();
            for(Category c:library.bundle.categories)cards.add(new BrowseCard(c.title,c.description,library.topicsIn(c.id).size()+" GUIDES",c.icon,dark,user.scale(),()->open.accept("category:"+c.id)));
            Ui.add(page,cards,34);
            if(!user.recents.isEmpty()){
                Ui.add(page,Ui.label("Continue reading",21,true,Ui.foreground(dark)),16);
                BrowseCard.Grid recent=new BrowseCard.Grid();int shown=0;
                for(String id:user.recents){Topic t=library.topic(id);if(t!=null){recent.add(topic(t,dark,user.scale(),open));if(++shown==4)break;}}
                Ui.add(page,recent,10);
                Ui.add(page,Ui.link("Clear recent history","close",dark,()->open.accept("action:clear-recents")),22);
            }
        } else if(route.equals("bookmarks")) {
            heading(page,"YOUR LIBRARY","Saved guides","Saved guides stay on this device, ready when you need them.",dark);
            BrowseCard.Grid cards=new BrowseCard.Grid();
            for(String id:user.bookmarks){Topic t=library.topic(id);if(t!=null)cards.add(topic(t,dark,user.scale(),open));}
            if(cards.getComponentCount()==0) {
                Ui.Surface empty=new Ui.Surface(8,Ui.surface(dark),Ui.line(dark));
                JLabel title=Ui.label("No saved guides yet",16,true,Ui.foreground(dark));
                title.setIcon(new GuideIcon("bookmark",20,Ui.accent(dark)));title.setIconTextGap(10);empty.add(title);
                empty.add(Ui.text("Open a guide and choose Save guide to keep it here.",14,false,Ui.muted(dark)));
                Ui.add(page,empty,24);
            }
            Ui.add(page,cards,24);
        } else {
            Category c=library.category(route.substring(9));
            if(c==null){heading(page,"GUIDE","Category not found","Choose a category from the guide library.",dark);return page;}
            heading(page,"GUIDE LIBRARY  ·  "+library.topicsIn(c.id).size()+" GUIDES",c.title,c.description,dark);
            String group=null;BrowseCard.Grid cards=null;
            for(Topic t:library.topicsIn(c.id)){
                if(!t.group.equals(group)){
                    if(cards!=null)Ui.add(page,cards,30);
                    group=t.group;Ui.add(page,Ui.text(group,18,true,Ui.foreground(dark)),14);cards=new BrowseCard.Grid();
                }
                cards.add(topic(t,dark,user.scale(),open));
            }
            if(cards!=null)Ui.add(page,cards,30);
        }
        if(route.equals("home")){
            Ui.add(page,Ui.text("Guide content assembled "+library.bundle.snapshotDate+"  ·  Version "+library.bundle.version+". The app does not update itself.",12,false,Ui.muted(dark)),4);
            Ui.add(page,Ui.link("Check for a newer version","arrow",dark,()->open.accept(Feedback.RELEASES_URL)),14);
        }
        Ui.add(page,Ui.text("Independent reference. Check the applicable directions and source edition before acting.",12,false,Ui.muted(dark)),0);
        return page;
    }
    private static BrowseCard topic(Topic t,boolean dark,float scale,Consumer<String> open){return new BrowseCard(t.title,t.summary,t.isScopeOverview()?"OVERVIEW":"",null,dark,scale,()->open.accept("topic:"+t.id));}
    static void heading(JPanel p,String eyebrow,String title,String subtitle,boolean dark){
        Ui.add(p,Ui.overline(eyebrow,Ui.accent(dark)),10);
        Ui.add(p,Ui.text(title,30,true,Ui.foreground(dark)),8);
        Ui.add(p,Ui.text(subtitle,15,false,Ui.muted(dark)),28);
    }

    /** The opening banner: the one saturated surface of the application. */
    private static final class Hero extends JPanel implements FlowColumn.WidthAware {
        private static final String OVERLINE="AUSTRALIA  ·  OFFLINE REFERENCE",TITLE="Your offline field guide",
            SUBTITLE="Find the guidance you need for the goods you move.";
        private static final int PAD=34;
        private final boolean dark;
        Hero(boolean dark,JButton... actions){
            this.dark=dark;setLayout(null);setOpaque(false);
            getAccessibleContext().setAccessibleName(TITLE+". "+SUBTITLE);
            for(JButton action:actions)add(action);
        }
        private Font titleFont(){return Ui.font(Font.BOLD,getWidth()>0&&getWidth()<520?27:34);}
        private Font subtitleFont(){return Ui.font(Font.PLAIN,16);}
        private int arrange(int width,boolean apply){
            int inner=Math.max(120,width-2*PAD),y=PAD+14+16;
            FontMetrics fm=getFontMetrics(titleFont());y+=BrowseCard.lines(TITLE,fm,inner).size()*fm.getHeight()+8;
            fm=getFontMetrics(subtitleFont());y+=BrowseCard.lines(SUBTITLE,fm,inner).size()*fm.getHeight()+24;
            int x=PAD,row=0;
            for(Component action:getComponents()){
                Dimension size=action.getPreferredSize();int w=Math.min(inner,size.width);
                if(x>PAD&&x+w>PAD+inner){x=PAD;y+=row+8;row=0;}
                if(apply)action.setBounds(x,y,w,size.height);
                x+=w+10;row=Math.max(row,size.height);
            }
            return y+row+PAD;
        }
        public int heightForWidth(int width){return arrange(width,false);}
        public Dimension getPreferredSize(){return new Dimension(400,arrange(getWidth()>0?getWidth():728,false));}
        public void doLayout(){arrange(getWidth(),true);}
        protected void paintComponent(Graphics graphics){
            Graphics2D g=Ui.smooth(graphics);int w=getWidth(),h=getHeight(),inner=Math.max(120,w-2*PAD);
            RoundRectangle2D shape=new RoundRectangle2D.Float(0,0,w,h,26,26);
            g.setPaint(new GradientPaint(0,0,new Color(Ui.colours(dark).heroStart),w,h,new Color(Ui.colours(dark).heroEnd)));g.fill(shape);
            Shape clip=g.getClip();g.clip(shape);
            // The brand mark as a watermark: shield and leaf only, bleeding off the banner's right edge.
            Graphics2D mark=(Graphics2D)g.create();float side=1.2f*Math.max(200,h+40);
            mark.translate(w-0.904f*side+30,-6-0.09f*side);mark.scale(side/BrandMark.GRID,side/BrandMark.GRID);
            BrandMark.draw(Ui.brush(mark),0x16ffffff,0,0,1f);mark.dispose();
            g.setClip(clip);
            if(dark){g.setColor(Ui.line(true));g.draw(new RoundRectangle2D.Float(0.5f,0.5f,w-1,h-1,26,26));}
            int y=PAD;g.setFont(Ui.overlineFont(11));g.setColor(new Color(0xf3c98b));g.drawString(OVERLINE,PAD,y+11);y+=14+16;
            g.setFont(titleFont());FontMetrics fm=g.getFontMetrics();g.setColor(Color.WHITE);
            for(String line:BrowseCard.lines(TITLE,fm,inner)){g.drawString(line,PAD,y+fm.getAscent());y+=fm.getHeight();}
            y+=8;g.setFont(subtitleFont());fm=g.getFontMetrics();g.setColor(new Color(255,255,255,215));
            for(String line:BrowseCard.lines(SUBTITLE,fm,inner)){g.drawString(line,PAD,y+fm.getAscent());y+=fm.getHeight();}
            g.dispose();
        }
    }
}
