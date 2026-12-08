package com.mg.biosecurityguide.desktop;

import javax.swing.*;
import javax.swing.text.View;
import javax.swing.plaf.basic.BasicHTML;
import java.awt.*;

/** Measures wrapped text at the available width, without cached BoxLayout heights. */
class FlowColumn extends JPanel {
    interface WidthAware { int heightForWidth(int width); }
    /** Client property: keep the child at its preferred width instead of stretching it across the column. */
    static final String NATURAL_WIDTH = "FlowColumn.naturalWidth";
    private final int gap;
    FlowColumn(int gap) {
        this.gap = gap;
        setOpaque(false);
        setLayout(new LayoutManager() {
            public void addLayoutComponent(String name, Component child) { }
            public void removeLayoutComponent(Component child) { }
            public Dimension preferredLayoutSize(Container parent) { return measure(getWidth() > 0 ? getWidth() : 800, false); }
            public Dimension minimumLayoutSize(Container parent) { return new Dimension(100, 0); }
            public void layoutContainer(Container parent) { measure(getWidth(), true); }
        });
    }
    private Dimension measure(int totalWidth, boolean apply) {
        Insets insets = getInsets();
        int width = Math.max(120, totalWidth - insets.left - insets.right);
        int y = insets.top;
        boolean first = true;
        for (Component child : getComponents()) {
            if (!child.isVisible()) continue;
            if (!first) y += gap;
            first = false;
            int height, childWidth = width;
            if (child instanceof JComponent && Boolean.TRUE.equals(((JComponent) child).getClientProperty(NATURAL_WIDTH)))
                childWidth = Math.min(width, child.getPreferredSize().width);
            if (child instanceof FlowColumn) {
                height = ((FlowColumn) child).measure(width, false).height;
            } else if (child instanceof JTextArea) {
                JTextArea text = (JTextArea) child;
                Insets padding = text.getInsets();
                View view = text.getUI().getRootView(text);
                view.setSize(Math.max(1, width - padding.left - padding.right), Integer.MAX_VALUE);
                height = (int) Math.ceil(view.getPreferredSpan(View.Y_AXIS)) + padding.top + padding.bottom;
            } else if (child instanceof WidthAware) {
                height = ((WidthAware) child).heightForWidth(width);
            } else if (child instanceof AbstractButton && ((JComponent) child).getClientProperty(BasicHTML.propertyKey) instanceof View) {
                AbstractButton button = (AbstractButton) child;
                View html = (View) button.getClientProperty(BasicHTML.propertyKey);
                Insets padding = button.getInsets();
                int iconWidth = button.getIcon() == null ? 28 : button.getIcon().getIconWidth() + button.getIconTextGap();
                html.setSize(Math.max(80, childWidth - padding.left - padding.right - iconWidth), 0);
                height = Math.max(44, (int) Math.ceil(html.getPreferredSpan(View.Y_AXIS)) + padding.top + padding.bottom + 8);
            } else height = child.getPreferredSize().height;
            if (apply) child.setBounds(insets.left, y, childWidth, height);
            y += height;
        }
        return new Dimension(width + insets.left + insets.right, y + insets.bottom);
    }
    @Override public void setBounds(int x, int y, int width, int height) {
        boolean changed = width != getWidth();
        super.setBounds(x, y, width, height);
        if (changed) revalidate();
    }
}
