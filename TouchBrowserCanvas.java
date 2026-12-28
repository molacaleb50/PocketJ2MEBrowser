package com.pocketj2me.browser;

import java.util.Vector;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/**
 * Full-screen touch-friendly rendering canvas with drag scrolling,
 * tap hit-testing for links/images/video, and a bottom quick navigation bar.
 */
public final class TouchBrowserCanvas extends Canvas {
    public interface Listener {
        void onOpenUrl(String url);
        void onOpenVideo(String url);
        void onBack();
        void onForward();
        void onRefresh();
        void onOpenAddressBar();
        void onOpenBookmarks();
    }

    private static final int COLOR_BG = 0xFFFFFF;
    private static final int COLOR_BAR = 0xF3F4F6;
    private static final int COLOR_BORDER = 0xD1D5DB;
    private static final int COLOR_TEXT = 0x111827;
    private static final int COLOR_MUTED = 0x6B7280;
    private static final int COLOR_ACCENT = 0x1D4ED8;

    private static final int TOOLBAR_HEIGHT = 44;
    private static final int HEADER_HEIGHT = 28;
    private static final int PADDING = 10;
    private static final int SCROLL_MULTIPLIER = 2;

    private final Listener listener;
    private final Font bodyFont = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
    private final Font boldFont = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
    private final Font smallFont = Font.getFont(Font.FACE_PROPORTIONAL, Font.STYLE_PLAIN, Font.SIZE_SMALL);

    private Vector nodes = new Vector();
    private String pageTitle = "PocketJ2ME Browser";
    private String currentUrl = "https://en.m.wikipedia.org/wiki/Java_Platform,_Micro_Edition";
    private String statusText = "Ready";
    private boolean loading = false;
    private boolean canBack = false;
    private boolean canForward = false;

    private int scrollY = 0;
    private int contentHeight = 0;
    private int dragStartY = 0;
    private int dragLastY = 0;
    private boolean dragged = false;

    public TouchBrowserCanvas(Listener listener) {
        this.listener = listener;
        setFullScreenMode(true);
    }

    public void setDocument(String title, String url, Vector newNodes) {
        this.pageTitle = title == null ? "Page" : title;
        this.currentUrl = url == null ? "" : url;
        this.nodes = newNodes == null ? new Vector() : newNodes;
        this.scrollY = 0;
        this.loading = false;
        this.statusText = "Done";
        relayout();
        repaint();
    }

    public void setLoading(boolean loading, String status) {
        this.loading = loading;
        this.statusText = status == null ? "" : status;
        repaint();
    }

    public void setNavState(boolean canBack, boolean canForward) {
        this.canBack = canBack;
        this.canForward = canForward;
        repaint();
    }

    public void notifyImageLoaded() {
        relayout();
        repaint();
    }

    protected void sizeChanged(int w, int h) {
        relayout();
        repaint();
    }

    private void relayout() {
        int width = Math.max(120, getWidth() - PADDING * 2 - 4);
        int y = HEADER_HEIGHT + PADDING;

        for (int i = 0; i < nodes.size(); i++) {
            DocumentNode node = (DocumentNode) nodes.elementAt(i);
            node.x = PADDING;
            node.y = y;
            node.width = width;

            if (node.type == DocumentNode.TYPE_DIVIDER) {
                node.height = 10;
            } else if (node.type == DocumentNode.TYPE_IMAGE) {
                if (node.cachedImage instanceof Image) {
                    Image img = (Image) node.cachedImage;
                    node.height = img.getHeight() + smallFont.getHeight() + 8;
                } else {
                    node.height = 42;
                }
            } else if (node.type == DocumentNode.TYPE_VIDEO) {
                node.height = 48;
            } else {
                Font f = (node.type == DocumentNode.TYPE_HEADING) ? boldFont : bodyFont;
                Vector lines = wrapText(node.text, f, width - (node.type == DocumentNode.TYPE_BULLET ? 12 : 0));
                node.height = Math.max(f.getHeight(), lines.size() * (f.getHeight() + 2)) + 6;
            }
            y += node.height + 4;
        }
        contentHeight = y + PADDING;
        clampScroll();
    }

    private void clampScroll() {
        int viewH = Math.max(60, getHeight() - TOOLBAR_HEIGHT);
        int maxScroll = Math.max(0, contentHeight - viewH);
        if (scrollY < 0) scrollY = 0;
        if (scrollY > maxScroll) scrollY = maxScroll;
    }

    protected void paint(Graphics g) {
        int w = getWidth();
        int h = getHeight();
        int contentBottom = h - TOOLBAR_HEIGHT;

        g.setColor(COLOR_BG);
        g.fillRect(0, 0, w, h);

        // Scrollable webpage content
        g.setClip(0, HEADER_HEIGHT, w, Math.max(1, contentBottom - HEADER_HEIGHT));
        for (int i = 0; i < nodes.size(); i++) {
            DocumentNode node = (DocumentNode) nodes.elementAt(i);
            int drawY = node.y - scrollY;
            if (drawY + node.height < HEADER_HEIGHT || drawY > contentBottom) {
                continue;
            }

            if (node.type == DocumentNode.TYPE_DIVIDER) {
                g.setColor(COLOR_BORDER);
                g.drawLine(node.x, drawY + 5, node.x + node.width, drawY + 5);
            } else if (node.type == DocumentNode.TYPE_HEADING) {
                g.setColor(COLOR_TEXT);
                g.setFont(boldFont);
                drawWrapped(g, node.text, boldFont, node.x, drawY, node.width);
            } else if (node.type == DocumentNode.TYPE_LINK) {
                g.setColor(COLOR_ACCENT);
                g.setFont(bodyFont);
                drawWrapped(g, node.text, bodyFont, node.x, drawY, node.width);
            } else if (node.type == DocumentNode.TYPE_BULLET) {
                g.setColor(COLOR_TEXT);
                g.setFont(bodyFont);
                g.fillRect(node.x + 2, drawY + 6, 4, 4);
                drawWrapped(g, node.text, bodyFont, node.x + 12, drawY, node.width - 12);
            } else if (node.type == DocumentNode.TYPE_IMAGE) {
                if (node.cachedImage instanceof Image) {
                    Image img = (Image) node.cachedImage;
                    g.drawImage(img, node.x, drawY, Graphics.TOP | Graphics.LEFT);
                    g.setColor(COLOR_MUTED);
                    g.setFont(smallFont);
                    g.drawString(node.text, node.x, drawY + img.getHeight() + 2, Graphics.TOP | Graphics.LEFT);
                } else {
                    g.setColor(COLOR_BAR);
                    g.fillRect(node.x, drawY, node.width, node.height - 2);
                    g.setColor(COLOR_BORDER);
                    g.drawRect(node.x, drawY, node.width, node.height - 2);
                    g.setColor(COLOR_MUTED);
                    g.setFont(smallFont);
                    g.drawString("[IMG] " + node.text, node.x + 8, drawY + 12, Graphics.TOP | Graphics.LEFT);
                }
            } else if (node.type == DocumentNode.TYPE_VIDEO) {
                g.setColor(0xEFF6FF);
                g.fillRect(node.x, drawY, node.width, node.height - 2);
                g.setColor(COLOR_ACCENT);
                g.drawRect(node.x, drawY, node.width, node.height - 2);
                g.setFont(boldFont);
                g.drawString("Play Video", node.x + 10, drawY + 8, Graphics.TOP | Graphics.LEFT);
                g.setColor(COLOR_MUTED);
                g.setFont(smallFont);
                g.drawString(node.text, node.x + 10, drawY + 26, Graphics.TOP | Graphics.LEFT);
            } else {
                g.setColor(COLOR_TEXT);
                g.setFont(bodyFont);
                drawWrapped(g, node.text, bodyFont, node.x, drawY, node.width);
            }
        }

        // Scroll thumb indicator
        int viewH = Math.max(1, contentBottom - HEADER_HEIGHT);
        if (contentHeight > viewH) {
            int thumbH = Math.max(20, (viewH * viewH) / contentHeight);
            int maxScroll = Math.max(1, contentHeight - viewH);
            int thumbY = HEADER_HEIGHT + ((viewH - thumbH) * scrollY) / maxScroll;
            g.setColor(0x9CA3AF);
            g.fillRect(w - 4, thumbY, 3, thumbH);
        }

        // Top address strip (tap to edit URL)
        g.setClip(0, 0, w, h);
        g.setColor(COLOR_BAR);
        g.fillRect(0, 0, w, HEADER_HEIGHT);
        g.setColor(COLOR_BORDER);
        g.drawLine(0, HEADER_HEIGHT - 1, w, HEADER_HEIGHT - 1);
        g.setColor(COLOR_TEXT);
        g.setFont(smallFont);
        String headerLabel = loading ? statusText : pageTitle + " - " + currentUrl;
        g.drawString(truncate(headerLabel, smallFont, w - 16), 8, 6, Graphics.TOP | Graphics.LEFT);

        // Bottom touch toolbar (Back, Forward, URL, Reload, Bookmarks)
        g.setColor(COLOR_BAR);
        g.fillRect(0, contentBottom, w, TOOLBAR_HEIGHT);
        g.setColor(COLOR_BORDER);
        g.drawLine(0, contentBottom, w, contentBottom);

        String[] labels = {"<", ">", "URL", loading ? "X" : "R", "*"};
        int cellW = w / 5;
        g.setFont(boldFont);
        for (int i = 0; i < 5; i++) {
            boolean disabled = (i == 0 && !canBack) || (i == 1 && !canForward);
            g.setColor(disabled ? 0x9CA3AF : (i == 2 ? COLOR_ACCENT : COLOR_TEXT));
            int cx = i * cellW + cellW / 2;
            int cy = contentBottom + (TOOLBAR_HEIGHT - boldFont.getHeight()) / 2;
            g.drawString(labels[i], cx, cy, Graphics.TOP | Graphics.HCENTER);
        }
    }

    protected void pointerPressed(int x, int y) {
        dragStartY = y;
        dragLastY = y;
        dragged = false;
    }

    protected void pointerDragged(int x, int y) {
        int dy = dragLastY - y;
        if (Math.abs(y - dragStartY) > 6) {
            dragged = true;
        }
        scrollY += dy * SCROLL_MULTIPLIER;
        clampScroll();
        dragLastY = y;
        repaint();
    }

    protected void pointerReleased(int x, int y) {
        if (dragged) {
            return;
        }
        if (y <= HEADER_HEIGHT) {
            listener.onOpenAddressBar();
            return;
        }
        if (y >= getHeight() - TOOLBAR_HEIGHT) {
            int btn = Math.min(4, Math.max(0, (x * 5) / Math.max(1, getWidth())));
            if (btn == 0 && canBack) listener.onBack();
            else if (btn == 1 && canForward) listener.onForward();
            else if (btn == 2) listener.onOpenAddressBar();
            else if (btn == 3) listener.onRefresh();
            else if (btn == 4) listener.onOpenBookmarks();
            return;
        }
        int contentY = y + scrollY;
        for (int i = 0; i < nodes.size(); i++) {
            DocumentNode node = (DocumentNode) nodes.elementAt(i);
            if (node.contains(x, contentY)) {
                if (node.type == DocumentNode.TYPE_LINK && node.targetUrl != null) {
                    listener.onOpenUrl(node.targetUrl);
                } else if (node.type == DocumentNode.TYPE_VIDEO && node.targetUrl != null) {
                    listener.onOpenVideo(node.targetUrl);
                } else if (node.type == DocumentNode.TYPE_IMAGE && node.targetUrl != null) {
                    listener.onOpenUrl(node.targetUrl);
                }
                return;
            }
        }
    }

    protected void keyPressed(int keyCode) {
        int action = getGameAction(keyCode);
        if (action == UP) {
            scrollY -= 48;
            clampScroll();
            repaint();
        } else if (action == DOWN) {
            scrollY += 48;
            clampScroll();
            repaint();
        } else if (action == FIRE) {
            listener.onOpenAddressBar();
        }
    }

    private void drawWrapped(Graphics g, String text, Font f, int x, int y, int maxW) {
        Vector lines = wrapText(text, f, maxW);
        int lineH = f.getHeight() + 2;
        for (int i = 0; i < lines.size(); i++) {
            g.drawString((String) lines.elementAt(i), x, y + i * lineH, Graphics.TOP | Graphics.LEFT);
        }
    }

    private Vector wrapText(String text, Font f, int maxW) {
        Vector lines = new Vector();
        if (text == null || text.length() == 0) {
            lines.addElement("");
            return lines;
        }
        StringBuffer line = new StringBuffer();
        int idx = 0;
        while (idx < text.length()) {
            int space = text.indexOf(' ', idx);
            String word = space == -1 ? text.substring(idx) : text.substring(idx, space);
            String candidate = line.length() == 0 ? word : line.toString() + " " + word;
            if (f.stringWidth(candidate) <= maxW || line.length() == 0) {
                line.setLength(0);
                line.append(candidate);
            } else {
                lines.addElement(line.toString());
                line.setLength(0);
                line.append(word);
            }
            if (space == -1) break;
            idx = space + 1;
        }
        if (line.length() > 0) {
            lines.addElement(line.toString());
        }
        return lines;
    }

    private String truncate(String s, Font f, int maxW) {
        if (f.stringWidth(s) <= maxW) return s;
        String out = s;
        while (out.length() > 4 && f.stringWidth(out + "...") > maxW) {
            out = out.substring(0, out.length() - 1);
        }
        return out + "...";
    }
}







