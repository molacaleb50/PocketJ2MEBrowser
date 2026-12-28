package com.pocketj2me.browser;

/**
 * Lightweight document node representing a single rendered element
 * on the touch-screen J2ME canvas. Optimized for CLDC-1.1 low memory.
 */
public final class DocumentNode {
    public static final int TYPE_HEADING = 1;
    public static final int TYPE_TEXT = 2;
    public static final int TYPE_LINK = 3;
    public static final int TYPE_IMAGE = 4;
    public static final int TYPE_VIDEO = 5;
    public static final int TYPE_DIVIDER = 6;
    public static final int TYPE_BULLET = 7;

    public int type;
    public String text;
    public String targetUrl;
    public int level;
    public Object cachedImage;

    // Layout bounds updated by TouchBrowserCanvas for hit-testing
    public int x;
    public int y;
    public int width;
    public int height;

    public DocumentNode(int type, String text, String targetUrl, int level) {
        this.type = type;
        this.text = text == null ? "" : text;
        this.targetUrl = targetUrl;
        this.level = level;
    }

    public static DocumentNode heading(String text, int level) {
        return new DocumentNode(TYPE_HEADING, text, null, level);
    }

    public static DocumentNode paragraph(String text) {
        return new DocumentNode(TYPE_TEXT, text, null, 0);
    }

    public static DocumentNode link(String label, String url) {
        return new DocumentNode(TYPE_LINK, label, url, 0);
    }

    public static DocumentNode bullet(String text) {
        return new DocumentNode(TYPE_BULLET, text, null, 0);
    }

    public static DocumentNode image(String alt, String src) {
        return new DocumentNode(TYPE_IMAGE, alt, src, 0);
    }

    public static DocumentNode video(String label, String src) {
        return new DocumentNode(TYPE_VIDEO, label, src, 0);
    }

    public static DocumentNode divider() {
        return new DocumentNode(TYPE_DIVIDER, "", null, 0);
    }

    public boolean contains(int px, int py) {
        return px >= x && px <= (x + width) && py >= y && py <= (y + height);
    }
}







