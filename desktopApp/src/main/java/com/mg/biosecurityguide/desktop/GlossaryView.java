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
    final JEditorPane definitions = new JEditorPane("text/html", "") {
        @Override public Insets getInsets() { Insets page = Ui.columnInsets(this); return new Insets(4, page.left, 28, page.right); }
    };
    private final JPanel body = new JPanel(new BorderLayout());
    private final JPanel filters = new JPanel(new GridLayout(1,2,12,0));
    private final JButton browse = new JButton("Browse categories");
    private final javax.swing.Timer debounce;
    private boolean dark, updating, overview = true;
    private String category = "", group = "";
    GlossaryView(Library library, UserStore user, boolean dark, Consumer<String> open) {
        super(new BorderLayout()); this.library=library;this.user=user;this.dark=dark;this.open=open;
        index=new GlossaryIndex(library);renderer=new PageRenderer(library,user);
        // Only the header carries the column margins; the scrolling body spans the window so its scrollbar stays at the edge.
        JPanel header=new JPanel(){
            @Override public Insets getInsets(){Insets page=Ui.pageInsets(getWidth()>0?getWidth():880);return new Insets(page.top,page.left,0,page.right);}
        };
        header.setOpaque(false);header.setLayout(new BoxLayout(header,BoxLayout.Y_AXIS));
        Ui.add(header,Ui.role(Ui.overline("TERMS & ABBREVIATIONS",Ui.accent(dark)),"accent"),10);
        Ui.add(header,Ui.role(Ui.label("Glossary",30,true,Ui.foreground(dark)),"fg"),8);
        Ui.add(header,Ui.role(Ui.label("<html>Explore definitions by category, then narrow them by topic.</html>",15,false,Ui.muted(dark)),"muted"),18);
        query.putClientProperty("JComponent.roundRect",true);query.putClientProperty("JTextField.padding",new Insets(0,8,0,8));
        query.putClientProperty("JTextField.showClearButton",true);query.setFont(Ui.font(Font.PLAIN,15));
        query.putClientProperty("JTextField.placeholderText","Search terms, abbreviations or definitions…");
        query.putClientProperty("JTextField.leadingIcon",Ui.inset(new GuideIcon("search",18,Ui.muted(dark)),8));
        query.getAccessibleContext().setAccessibleName("Search glossary definitions");
        query.setPreferredSize(new Dimension(100,44));query.setMaximumSize(new Dimension(Integer.MAX_VALUE,44));Ui.add(header,query,12);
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
        JPanel status=new JPanel(new BorderLayout());status.setOpaque(false);Ui.role(count,"muted");count.setFont(Ui.font(Font.BOLD,13));count.setForeground(Ui.muted(dark));
        status.add(count,BorderLayout.CENTER);browse.putClientProperty("JButton.buttonType","borderless");browse.setForeground(Ui.accent(dark));browse.setFont(Ui.font(Font.BOLD,13));browse.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        status.add(browse,BorderLayout.EAST);status.setMaximumSize(new Dimension(Integer.MAX_VALUE,36));Ui.add(header,status,10);
        add(header,BorderLayout.NORTH);add(body,BorderLayout.CENTER);
        definitions.setEditorKit(new GuideKit(() -> this.dark));definitions.setEditable(false);definitions.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES,true);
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
        this.dark=dark;Ui.recolor(this,dark);browse.setForeground(Ui.accent(dark));
        query.putClientProperty("JTextField.leadingIcon",Ui.inset(new GuideIcon("search",18,Ui.muted(dark)),8));render();
    }
    private void render() {
        setBackground(Ui.background(dark));body.setBackground(Ui.background(dark));body.removeAll();
        filters.setVisible(!overview);browse.setVisible(!overview);count.setForeground(Ui.muted(dark));
        if(overview){
            count.setText(library.bundle.glossary.size()+" terms · "+index.categories().size()+" categories");
            Ui.Page page=new Ui.Page(dark,false);
            BrowseCard.Grid cards=new BrowseCard.Grid();
            for(Category c:index.categories())cards.add(new BrowseCard(c.title,c.description,index.count(c.id)+" LINKED TERMS",c.icon,dark,user.scale(),()->select(c.id)));
            Ui.add(page,cards,16);Ui.add(page,Ui.link("View all "+library.bundle.glossary.size()+" terms A–Z","book",dark,()->select("")),10);
            Ui.add(page,Ui.text("A term may appear in more than one category.",12,false,Ui.muted(dark)),0);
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
