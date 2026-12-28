package com.pocketj2me.browser;

import java.util.Vector;

/**
 * Compact streaming HTML parser tailored for CLDC-1.1 / MIDP-2.0.
 * Strips script/style blocks, decodes common entities, resolves relative URLs,
 * and emits DocumentNode elements for headings, paragraphs, links, images, and video.
 */
public final class HtmlParser {
    private String pageTitle = "Untitled Page";

    public String getPageTitle() {
        return pageTitle;
    }

    public Vector parse(String html, String baseUrl) {
        Vector nodes = new Vector();
        if (html == null || html.length() == 0) {
            nodes.addElement(DocumentNode.paragraph("Empty response received."));
            return nodes;
        }

        pageTitle = extractTitle(html);
        String cleaned = stripTagBlock(html, "script");
        cleaned = stripTagBlock(cleaned, "style");
        cleaned = stripTagBlock(cleaned, "noscript");
        cleaned = stripComments(cleaned);

        int len = cleaned.length();
        int i = 0;
        StringBuffer textBuf = new StringBuffer();
        String activeLink = null;
        int headingLevel = 0;
        boolean inListItem = false;

        while (i < len) {
            char c = cleaned.charAt(i);
            if (c == '<') {
                int end = cleaned.indexOf('>', i + 1);
                if (end == -1) {
                    break;
                }
                String rawTag = cleaned.substring(i + 1, end).trim();
                i = end + 1;

                if (rawTag.length() == 0) {
                    continue;
                }

                boolean isClosing = rawTag.charAt(0) == '/';
                String body = isClosing ? rawTag.substring(1).trim() : rawTag;
                String tagName = readTagName(body).toLowerCase();

                if (isClosing) {
                    if ("a".equals(tagName)) {
                        flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                        activeLink = null;
                    } else if (tagName.length() == 2 && tagName.charAt(0) == 'h'
                            && tagName.charAt(1) >= '1' && tagName.charAt(1) <= '6') {
                        flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                        headingLevel = 0;
                    } else if ("p".equals(tagName) || "div".equals(tagName) || "tr".equals(tagName)) {
                        flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                    } else if ("li".equals(tagName)) {
                        flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                        inListItem = false;
                    }
                    continue;
                }

                if ("br".equals(tagName)) {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                } else if ("hr".equals(tagName)) {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                    nodes.addElement(DocumentNode.divider());
                } else if (tagName.length() == 2 && tagName.charAt(0) == 'h'
                        && tagName.charAt(1) >= '1' && tagName.charAt(1) <= '6') {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                    headingLevel = tagName.charAt(1) - '0';
                } else if ("p".equals(tagName) || "div".equals(tagName) || "blockquote".equals(tagName)) {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                } else if ("li".equals(tagName)) {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                    inListItem = true;
                } else if ("a".equals(tagName)) {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                    String href = readAttribute(body, "href");
                    if (href != null && href.length() > 0 && !startsWithIgnoreCase(href, "javascript:")) {
                        activeLink = resolveUrl(baseUrl, decodeEntities(href));
                    }
                } else if ("img".equals(tagName)) {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                    String src = readAttribute(body, "src");
                    String alt = readAttribute(body, "alt");
                    if (src != null && src.length() > 0) {
                        String resolved = resolveUrl(baseUrl, decodeEntities(src));
                        String label = (alt != null && alt.trim().length() > 0) ? decodeEntities(alt.trim()) : "Image";
                        nodes.addElement(DocumentNode.image(label, resolved));
                    }
                } else if ("video".equals(tagName) || "source".equals(tagName)) {
                    flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
                    String src = readAttribute(body, "src");
                    if (src != null && src.length() > 0) {
                        String resolved = resolveUrl(baseUrl, decodeEntities(src));
                        nodes.addElement(DocumentNode.video("Play video stream", resolved));
                    }
                } else if ("title".equals(tagName)) {
                    int closeIdx = indexOfIgnoreCase(cleaned, "</title>", i);
                    if (closeIdx != -1) {
                        i = closeIdx + 8;
                    }
                }
            } else {
                textBuf.append(c);
                i++;
            }
        }

        flushText(nodes, textBuf, activeLink, headingLevel, inListItem);
        if (nodes.size() == 0) {
            nodes.addElement(DocumentNode.paragraph("No readable text content found on this page."));
        }
        return nodes;
    }

    private void flushText(Vector nodes, StringBuffer buf, String link, int heading, boolean bullet) {
        if (buf.length() == 0) {
            return;
        }
        String raw = normalizeWhitespace(decodeEntities(buf.toString()));
        buf.setLength(0);
        if (raw.length() == 0) {
            return;
        }
        if (link != null && link.length() > 0) {
            nodes.addElement(DocumentNode.link(raw, link));
        } else if (heading > 0) {
            nodes.addElement(DocumentNode.heading(raw, heading));
        } else if (bullet) {
            nodes.addElement(DocumentNode.bullet(raw));
        } else {
            nodes.addElement(DocumentNode.paragraph(raw));
        }
    }

    private String extractTitle(String html) {
        int start = indexOfIgnoreCase(html, "<title");
        if (start == -1) {
            return "Webpage";
        }
        int gt = html.indexOf('>', start);
        if (gt == -1) {
            return "Webpage";
        }
        int end = indexOfIgnoreCase(html, "</title>", gt + 1);
        if (end == -1) {
            return "Webpage";
        }
        String title = normalizeWhitespace(decodeEntities(html.substring(gt + 1, end)));
        return title.length() > 0 ? title : "Webpage";
    }

    private String stripTagBlock(String src, String tag) {
        String openToken = "<" + tag;
        String closeToken = "</" + tag + ">";
        StringBuffer out = new StringBuffer();
        int cursor = 0;
        while (cursor < src.length()) {
            int openIdx = indexOfIgnoreCase(src, openToken, cursor);
            if (openIdx == -1) {
                out.append(src.substring(cursor));
                break;
            }
            out.append(src.substring(cursor, openIdx));
            int closeIdx = indexOfIgnoreCase(src, closeToken, openIdx + openToken.length());
            if (closeIdx == -1) {
                break;
            }
            cursor = closeIdx + closeToken.length();
        }
        return out.toString();
    }

    private String stripComments(String src) {
        StringBuffer out = new StringBuffer();
        int cursor = 0;
        while (cursor < src.length()) {
            int start = src.indexOf("<!--", cursor);
            if (start == -1) {
                out.append(src.substring(cursor));
                break;
            }
            out.append(src.substring(cursor, start));
            int end = src.indexOf("-->", start + 4);
            if (end == -1) {
                break;
            }
            cursor = end + 3;
        }
        return out.toString();
    }

    private String readTagName(String body) {
        int i = 0;
        while (i < body.length()) {
            char c = body.charAt(i);
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n' || c == '/') {
                break;
            }
            i++;
        }
        return body.substring(0, i);
    }

    private String readAttribute(String tagBody, String attrName) {
        String lowerBody = tagBody.toLowerCase();
        String key = attrName.toLowerCase();
        int idx = 0;
        while (idx < lowerBody.length()) {
            int pos = lowerBody.indexOf(key, idx);
            if (pos == -1) {
                return null;
            }
            boolean validStart = (pos == 0) || isSpace(lowerBody.charAt(pos - 1));
            int afterKey = pos + key.length();
            if (validStart && afterKey < lowerBody.length()) {
                while (afterKey < lowerBody.length() && isSpace(lowerBody.charAt(afterKey))) {
                    afterKey++;
                }
                if (afterKey < lowerBody.length() && lowerBody.charAt(afterKey) == '=') {
                    afterKey++;
                    while (afterKey < lowerBody.length() && isSpace(lowerBody.charAt(afterKey))) {
                        afterKey++;
                    }
                    if (afterKey >= tagBody.length()) {
                        return null;
                    }
                    char q = tagBody.charAt(afterKey);
                    if (q == '"' || q == '\'') {
                        int endQ = tagBody.indexOf(q, afterKey + 1);
                        return endQ == -1 ? null : tagBody.substring(afterKey + 1, endQ);
                    }
                    int endPos = afterKey;
                    while (endPos < tagBody.length() && !isSpace(tagBody.charAt(endPos))) {
                        endPos++;
                    }
                    return tagBody.substring(afterKey, endPos);
                }
            }
            idx = afterKey;
        }
        return null;
    }

    public static String resolveUrl(String baseUrl, String target) {
        if (target == null || target.length() == 0) {
            return baseUrl;
        }
        if (startsWithIgnoreCase(target, "http://") || startsWithIgnoreCase(target, "https://")) {
            return target;
        }
        if (target.startsWith("//")) {
            int colon = baseUrl.indexOf(':');
            String scheme = colon > 0 ? baseUrl.substring(0, colon) : "https";
            return scheme + ":" + target;
        }
        int schemeEnd = baseUrl.indexOf("://");
        if (schemeEnd == -1) {
            return target;
        }
        int hostEnd = baseUrl.indexOf('/', schemeEnd + 3);
        String origin = hostEnd == -1 ? baseUrl : baseUrl.substring(0, hostEnd);
        if (target.startsWith("/")) {
            return origin + target;
        }
        int lastSlash = baseUrl.lastIndexOf('/');
        String dir = (lastSlash > schemeEnd + 2) ? baseUrl.substring(0, lastSlash + 1) : origin + "/";
        return dir + target;
    }

    private String decodeEntities(String s) {
        String r = replace(s, "&amp;", "&");
        r = replace(r, "&lt;", "<");
        r = replace(r, "&gt;", ">");
        r = replace(r, "&quot;", "\"");
        r = replace(r, "&#39;", "'");
        r = replace(r, "&apos;", "'");
        r = replace(r, "&nbsp;", " ");
        r = replace(r, "&mdash;", "-");
        r = replace(r, "&ndash;", "-");
        r = replace(r, "&copy;", "(c)");
        return r;
    }

    private String replace(String src, String from, String to) {
        StringBuffer out = new StringBuffer();
        int idx = 0;
        while (true) {
            int pos = src.indexOf(from, idx);
            if (pos == -1) {
                out.append(src.substring(idx));
                break;
            }
            out.append(src.substring(idx, pos));
            out.append(to);
            idx = pos + from.length();
        }
        return out.toString();
    }

    private String normalizeWhitespace(String s) {
        StringBuffer out = new StringBuffer();
        boolean prevSpace = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (isSpace(c)) {
                if (!prevSpace && out.length() > 0) {
                    out.append(' ');
                    prevSpace = true;
                }
            } else {
                out.append(c);
                prevSpace = false;
            }
        }
        return out.toString().trim();
    }

    private boolean isSpace(char c) {
        return c == ' ' || c == '\t' || c == '\r' || c == '\n';
    }

    private static boolean startsWithIgnoreCase(String s, String prefix) {
        if (s.length() < prefix.length()) {
            return false;
        }
        return s.substring(0, prefix.length()).toLowerCase().equals(prefix.toLowerCase());
    }

    private int indexOfIgnoreCase(String hay, String needle) {
        return indexOfIgnoreCase(hay, needle, 0);
    }

    private int indexOfIgnoreCase(String hay, String needle, int from) {
        return hay.toLowerCase().indexOf(needle.toLowerCase(), from);
    }
}







