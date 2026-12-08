package com.mg.biosecurityguide.desktop;

import com.mg.biosecurityguide.data.*;
import javax.swing.*;
import javax.swing.event.*;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;

/** Categories are inferred from guide links; a term can belong to more than one. */
final class GlossaryView extends JPanel {
    private final Library library;
    private final UserStore user;
    private final GlossaryIndex index;
    private final PageRenderer renderer;
    private final Consumer<String> open;
    final JTextField query = new JTextField();
    final JComboBox<CategoryChoice> categories = new JComboBox<>();
    final JComboBox<String> groups = new JComboBox<>();
    final JLabel count = new JLabel();
    final JEditorPane definitions = new JEditorPane("text/html", "");
    private final JPanel body = new JPanel(new BorderLayout());
    private final JPanel filters = new JPanel(new GridLayout(1,2,12,0));
    private final JButton browse = new JButton("Browse categories");
    private final javax.swing.Timer debounce;
    private boolean dark, updating, overview = true;
    private String category = "", group = "";
    GlossaryView(Library library, UserStore user, boolean dark, Consumer<String> open) {
        super(new BorderLayout()); this.library=library;this.user=user;this.dark=dark;this.open=open;
        index=new GlossaryIndex(library);renderer=new PageRenderer(library,user);
        setBorder(BorderFactory.createEmptyBorder(26,28,0,28));
        JPanel header=Ui.column();
        Ui.add(header,Ui.label("TERMS & ABBREVIATIONS",11,true,Ui.accent(dark)),8);
        Ui.add(header,Ui.label("Glossary",30,true,Ui.foreground(dark)),8);
        Ui.add(header,Ui.label("<html>Explore definitions by category, then narrow them by topic.</html>",14,false,Ui.muted(dark)),18);
        query.putClientProperty("JTextField.placeholderText","Search terms, abbreviations or definitions…");
        query.putClientProperty("JTextField.leadingIcon",new GuideIcon("search",18,Ui.muted(dark)));
        query.getAccessibleContext().setAccessibleName("Search glossary definitions");
        query.setPreferredSize(new Dimension(100,42));query.setMaximumSize(new Dimension(Integer.MAX_VALUE,42));Ui.add(header,query,12);
        categories.addItem(new CategoryChoice(null)); for(Category c:index.categories())categories.addItem(new CategoryChoice(c));
        categories.setRenderer(new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean selected,boolean focus){
                JLabel label=(JLabel)super.getListCellRendererComponent(list,value,i,selected,focus);
                CategoryChoice choice=(CategoryChoice)value;
                if(choice!=null)label.setIcon(new GuideIcon(choice.value==null?"book":choice.value.icon,18,Ui.accent(GlossaryView.this.dark)));
                label.setIconTextGap(10);return label;
            }
        });
        categories.getAccessibleContext().setAccessibleName("Glossary category");
        categories.setPrototypeDisplayValue(new CategoryChoice(null));
        groups.setPrototypeDisplayValue("All topic groups");groups.getAccessibleContext().setAccessibleName("Glossary topic group");
        groups.addItem("All topic groups");for(String name:index.groups(""))groups.addItem(name);
        filters.setOpaque(false);filters.add(categories);filters.add(groups);
        filters.setMaximumSize(new Dimension(Integer.MAX_VALUE,40));filters.setPreferredSize(new Dimension(100,40));Ui.add(header,filters,12);
        JPanel status=new JPanel(new BorderLayout());status.setOpaque(false);count.setForeground(Ui.muted(dark));
        status.add(count,BorderLayout.CENTER);browse.putClientProperty("JButton.buttonType","borderless");browse.setForeground(Ui.accent(dark));
        status.add(browse,BorderLayout.EAST);status.setMaximumSize(new Dimension(Integer.MAX_VALUE,36));Ui.add(header,status,10);
        add(header,BorderLayout.NORTH);add(body,BorderLayout.CENTER);
        definitions.setEditable(false);definitions.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);
        definitions.getAccessibleContext().setAccessibleName("Glossary definitions and related guides");
        definitions.addHyperlinkListener(e->{if(e.getEventType()==HyperlinkEvent.EventType.ACTIVATED)open.accept(e.getDescription());});
        debounce=new javax.swing.Timer(100,e->{overview=false;render();});debounce.setRepeats(false);
        query.getDocument().addDocumentListener(new DocumentListener(){
            public void insertUpdate(DocumentEvent e){changed();}public void removeUpdate(DocumentEvent e){changed();}public void changedUpdate(DocumentEvent e){changed();}
            private void changed(){if(!updating)debounce.restart();}
        });
        categories.addActionListener(e->{if(updating)return;CategoryChoice choice=(CategoryChoice)categories.getSelectedItem();select(choice==null||choice.value==null?"":choice.value.id);});
        groups.addActionListener(e->{if(updating)return;group=groups.getSelectedIndex()<=0?"":(String)groups.getSelectedItem();overview=false;render();});
        browse.addActionListener(e->{debounce.stop();updating=true;query.setText("");updating=false;select("");overview=true;render();});
        render();
    }
    void select(String id) {
        category=id;group="";overview=false;updating=true;
        for(int i=0;i<categories.getItemCount();i++)if(categories.getItemAt(i).id().equals(id))categories.setSelectedIndex(i);
        groups.removeAllItems();groups.addItem("All topic groups");for(String name:index.groups(id))groups.addItem(name);
        updating=false;render();
    }
    void restyle(boolean dark) {
        this.dark=dark;recolor(this);browse.setForeground(Ui.accent(dark));
        query.putClientProperty("JTextField.leadingIcon",new GuideIcon("search",18,Ui.muted(dark)));render();
    }
    private void recolor(Container parent) {
        for(Component c:parent.getComponents()){
            if(c instanceof JLabel)c.setForeground(c.getFont().getSize()>=20?Ui.foreground(dark):Ui.muted(dark));
            if(c instanceof Container)recolor((Container)c);
        }
    }
    private void render() {
        setBackground(Ui.background(dark));body.setBackground(Ui.background(dark));body.removeAll();
        filters.setVisible(!overview);browse.setVisible(!overview);count.setForeground(Ui.muted(dark));
        if(overview){
            count.setText(library.bundle.glossary.size()+" terms · "+index.categories().size()+" categories");
            Ui.Page page=new Ui.Page(dark);page.setBorder(BorderFactory.createEmptyBorder(4,0,24,0));
            BrowseCard.Grid cards=new BrowseCard.Grid();
            for(Category c:index.categories())cards.add(new BrowseCard(c.title,c.description,index.count(c.id)+" LINKED TERMS",c.icon,dark,user.scale(),()->select(c.id)));
            Ui.add(page,cards,16);Ui.add(page,Ui.link("View all "+library.bundle.glossary.size()+" terms A–Z","book",dark,()->select("")),10);
            Ui.add(page,Ui.label("<html>A term may appear in more than one category.</html>",12,false,Ui.muted(dark)),0);
            body.add(Ui.scroll(page,dark));
        }else{
            List<GlossaryEntry> matches=index.entries(category,group,query.getText());
            count.setText(matches.size()+" "+(matches.size()==1?"term":"terms")+" · A–Z");
            definitions.setText(renderer.renderGlossary(matches,dark,query.getText()));definitions.setCaretPosition(0);
            definitions.setBackground(Ui.background(dark));body.add(Ui.scroll(definitions,dark));
        }
        revalidate();repaint();
    }
    void close(){debounce.stop();}
    private static final class CategoryChoice {
        private final Category value;CategoryChoice(Category value){this.value=value;}
        String id(){return value==null?"":value.id;}
        public String toString(){return value==null?"All categories":value.title;}
    }
}
