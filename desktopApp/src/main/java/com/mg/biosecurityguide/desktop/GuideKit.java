package com.mg.biosecurityguide.desktop;

import javax.swing.text.AttributeSet;
import javax.swing.text.Element;
import javax.swing.text.StyleConstants;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;
import javax.swing.text.html.BlockView;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Swing's HTML renderer has no rounded corners, so the boxes of a guide page are drawn here:
 * a {@code div} of a known class gets the same rounded surface as the native cards.
 * The style sheet only supplies their padding and margins.
 */
final class GuideKit extends HTMLEditorKit {
    /**
     * Shared with the style sheet in {@link PageRenderer}, which must state them in {@code pt}:
     * Swing draws one point as one pixel but enlarges {@code px} lengths by 1.3.
     */
    static final int CALLOUT_MARGIN = 14, BOX_PADDING = 22;
    private static final int ARC = 16;
    private static final List<String> CALLOUTS = Arrays.asList("note", "tip", "important", "example");
    private final BooleanSupplier dark;
    private final ViewFactory factory = new HTMLFactory() {
        @Override public View create(Element element) {
            AttributeSet attributes = element.getAttributes();
            Object kind = attributes.getAttribute(HTML.Attribute.CLASS);
            if (attributes.getAttribute(StyleConstants.NameAttribute) == HTML.Tag.DIV && kind instanceof String
                && (kind.equals("box") || CALLOUTS.contains(kind))) return new RoundedBlock(element, (String) kind);
            View view = super.create(element);
            if (view.getClass() == javax.swing.text.html.ParagraphView.class) {
                Object tag = attributes.getAttribute(StyleConstants.NameAttribute);
                boolean heading = tag == HTML.Tag.H1 || tag == HTML.Tag.H2 || tag == HTML.Tag.H3 || tag == HTML.Tag.H4;
                return new Leaded(element, heading ? 0.06f : 0.24f);
            }
            return view;
        }
    };
    /** Colours are read when painting, so a document keeps up with a change of appearance. */
    GuideKit(BooleanSupplier dark) { this.dark = dark; }
    @Override public ViewFactory getViewFactory() { return factory; }

    /** The style sheet's line-height is not rendered by Swing, so reading text gets its leading here. */
    private static final class Leaded extends javax.swing.text.html.ParagraphView {
        private final float leading;
        Leaded(Element element, float leading) { super(element); this.leading = leading; setLineSpacing(leading); }
        @Override protected void setPropertiesFromAttributes() { super.setPropertiesFromAttributes(); setLineSpacing(leading); }
    }

    private final class RoundedBlock extends BlockView {
        private final String kind;
        RoundedBlock(Element element, String kind) { super(element, View.Y_AXIS); this.kind = kind; }
        @Override public void paint(Graphics graphics, Shape allocation) {
            Rectangle a = allocation.getBounds(); boolean night = dark.getAsBoolean();
            int margin = kind.equals("box") ? 0 : CALLOUT_MARGIN;
            RoundRectangle2D shape = new RoundRectangle2D.Float(a.x + 0.5f, a.y + margin + 0.5f, a.width - 1, a.height - 2 * margin - 1, ARC, ARC);
            Graphics2D g = Ui.smooth(graphics);
            boolean caution = kind.equals("important"), neutral = kind.equals("box") || kind.equals("example");
            g.setColor(caution ? Ui.amberTint(night) : neutral ? Ui.surface(night) : Ui.tint(night)); g.fill(shape);
            if (!kind.equals("box")) {
                // The accent bar follows the rounded corner instead of sitting square against it.
                Shape clip = g.getClip(); g.clip(shape);
                g.setColor(caution ? Ui.amber(night) : kind.equals("example") ? Ui.control(night) : Ui.accent(night));
                g.fillRect(a.x, a.y + margin, 5, a.height - 2 * margin); g.setClip(clip);
            }
            if (neutral) { g.setColor(Ui.line(night)); g.draw(shape); }
            g.dispose(); super.paint(graphics, allocation);
        }
    }
}
