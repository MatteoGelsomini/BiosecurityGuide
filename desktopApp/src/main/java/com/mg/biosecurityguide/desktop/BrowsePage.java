package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

final class BrowsePage {
    private BrowsePage() { }
    static JComponent create(Library library, UserStore user, String route, boolean dark, Consumer<String> open) {
        Ui.Page page=new Ui.Page(dark);
        if(route.equals("home")) {
            Ui.add(page,Ui.label("AUSTRALIA  /  OFFLINE REFERENCE",11,true,Ui.accent(dark)),12);
            Ui.add(page,Ui.label("Your offline field guide",30,true,Ui.foreground(dark)),10);
            Ui.add(page,description("Find the guidance you need for the goods you move.",dark),22);
            JPanel shortcuts=new JPanel(new GridLayout(1,2,12,0));shortcuts.setOpaque(false);
            shortcuts.add(Ui.link("Explore the glossary", "book",dark,()->open.accept("glossary")));
            shortcuts.add(Ui.link("Your saved guides", "bookmark",dark,()->open.accept("bookmarks")));
            shortcuts.setMaximumSize(new Dimension(Integer.MAX_VALUE,42));Ui.add(page,shortcuts,28);
            Ui.add(page,Ui.label("Browse by category",20,true,Ui.foreground(dark)),6);
            Ui.add(page,Ui.label(library.bundle.categories.size()+" categories  ·  "+library.bundle.topics.size()+" guides  ·  "+library.bundle.glossary.size()+" terms",13,false,Ui.muted(dark)),18);
            BrowseCard.Grid cards=new BrowseCard.Grid();
            for(Category c:library.bundle.categories)cards.add(new BrowseCard(c.title,c.description,library.topicsIn(c.id).size()+" GUIDES",c.icon,dark,user.scale(),()->open.accept("category:"+c.id)));
            Ui.add(page,cards,28);
            if(!user.recents.isEmpty()){
                Ui.add(page,Ui.label("Continue reading",20,true,Ui.foreground(dark)),16);
                BrowseCard.Grid recent=new BrowseCard.Grid();int shown=0;
                for(String id:user.recents){Topic t=library.topic(id);if(t!=null){recent.add(topic(t,dark,user.scale(),open));if(++shown==4)break;}}
                Ui.add(page,recent,16);
                Ui.add(page,Ui.link("Clear recent history","info",dark,()->open.accept("action:clear-recents")),12);
            }
        } else if(route.equals("bookmarks")) {
            heading(page,"YOUR LIBRARY","Saved guides","Bookmarks stay on this device, ready when you need them.",dark);
            BrowseCard.Grid cards=new BrowseCard.Grid();
            for(String id:user.bookmarks){Topic t=library.topic(id);if(t!=null)cards.add(topic(t,dark,user.scale(),open));}
            if(cards.getComponentCount()==0) Ui.add(page,description("No saved guides yet. Open a guide and select Save topic.",dark),20);
            Ui.add(page,cards,12);
        } else {
            Category c=library.category(route.substring(9));
            if(c==null){heading(page,"GUIDE","Category not found","Choose a category from the guide library.",dark);return page;}
            heading(page,"GUIDE LIBRARY  /  "+library.topicsIn(c.id).size()+" GUIDES",c.title,c.description,dark);
            String group=null;BrowseCard.Grid cards=null;
            for(Topic t:library.topicsIn(c.id)){
                if(!t.group.equals(group)){
                    if(cards!=null)Ui.add(page,cards,28);
                    group=t.group;Ui.add(page,Ui.label(group,19,true,Ui.foreground(dark)),16);cards=new BrowseCard.Grid();
                }
                cards.add(topic(t,dark,user.scale(),open));
            }
            if(cards!=null)Ui.add(page,cards,20);
        }
        Ui.add(page,description("Independent reference. Check the applicable directions and source edition before acting.",dark),0);
        return page;
    }
    private static BrowseCard topic(Topic t,boolean dark,float scale,Consumer<String> open){return new BrowseCard(t.title,t.summary,"READ GUIDE","book",dark,scale,()->open.accept("topic:"+t.id));}
    static void heading(JPanel p,String eyebrow,String title,String subtitle,boolean dark){
        Ui.add(p,Ui.label(eyebrow,11,true,Ui.accent(dark)),12);
        JLabel h=Ui.label("<html>"+Html.escape(title)+"</html>",28,true,Ui.foreground(dark));Ui.add(p,h,10);
        Ui.add(p,description(subtitle,dark),24);
    }
    private static JLabel description(String text,boolean dark){return Ui.label("<html>"+Html.escape(text)+"</html>",14,false,Ui.muted(dark));}
}
