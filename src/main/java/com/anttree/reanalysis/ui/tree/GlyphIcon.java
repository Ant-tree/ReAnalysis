package com.anttree.reanalysis.ui.tree;

import javax.swing.Icon;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * 트리 노드 종류를 나타내는 원형/사각형 글자 아이콘.
 */
public final class GlyphIcon implements Icon {

    public static final GlyphIcon DEX = new GlyphIcon('D', new Color(0x7E57C2), false);
    public static final GlyphIcon PACKAGE = new GlyphIcon('P', new Color(0x8D8D8D), false);
    public static final GlyphIcon CLASS = new GlyphIcon('C', new Color(0x3D8BD9), true);
    public static final GlyphIcon INTERFACE = new GlyphIcon('I', new Color(0x26A69A), true);
    public static final GlyphIcon METHOD = new GlyphIcon('m', new Color(0xE0883A), true);
    public static final GlyphIcon FIELD = new GlyphIcon('f', new Color(0xC2A633), true);
    public static final GlyphIcon PATCH = new GlyphIcon('P', new Color(0x4CAF50), true);

    private static final int SIZE = 16;

    private final char letter;
    private final Color color;
    private final boolean round;

    private GlyphIcon(char letter, Color color, boolean round) {
        this.letter = letter;
        this.color = color;
        this.round = round;
    }

    @Override
    public void paintIcon(
            Component component,
            Graphics graphics,
            int x,
            int y
    ) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(color);
        if (round) {
            g.fillOval(x + 1, y + 1, SIZE - 2, SIZE - 2);
        } else {
            g.fillRoundRect(x + 1, y + 2, SIZE - 2, SIZE - 4, 4, 4);
        }
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 10));
        FontMetrics metrics = g.getFontMetrics();
        String text = String.valueOf(letter);
        int textX = x + (SIZE - metrics.stringWidth(text)) / 2;
        int textY = y + (SIZE - metrics.getHeight()) / 2 + metrics.getAscent();
        g.drawString(text, textX, textY);
        g.dispose();
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }
}
