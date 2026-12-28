package com.pocketj2me.browser;

import java.util.Vector;
import javax.microedition.lcdui.Alert;
import javax.microedition.lcdui.AlertType;
import javax.microedition.lcdui.Command;
import javax.microedition.lcdui.CommandListener;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Displayable;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.List;
import javax.microedition.lcdui.TextBox;
import javax.microedition.lcdui.TextField;
import javax.microedition.midlet.MIDlet;

/**
 * PocketJ2ME Browser — Lightweight touch-screen web browser MIDlet for Android J2ME Loader.
 * Features: URL input, Go, Back/Forward history, Refresh, HTML parsing,
 * image loading, video playback/handoff, scrollable canvas, and persistent bookmarks.
 */
public class BrowserMIDlet extends MIDlet implements CommandListener, TouchBrowserCanvas.Listener {
    private static final String HOMEPAGE = "https://en.m.wikipedia.org/wiki/Java_Platform,_Micro_Edition";
    private static final String DEFAULT_GATEWAY = "https://ais-dev-gpp2mr2wsxpwd7cvfpu4jg-215287473170.europe-west2.run.app";
    private static final boolean DEFAULT_USE_GATEWAY = true;

    private Display display;
    private TouchBrowserCanvas canvas;
    private NetworkClient network;
    private MediaHandler media;
    private BookmarkStore bookmarks;
    private TextBox addressBox;
    private List bookmarkList;

    private final Vector history = new Vector();
    private int historyIndex = -1;
    private boolean loadImages = true;

    private final Command cmdGo = new Command("Go", Command.OK, 1);
    private final Command cmdCancel = new Command("Cancel", Command.BACK, 2);
    private final Command cmdBack = new Command("Back", Command.BACK, 1);
    private final Command cmdForward = new Command("Forward", Command.ITEM, 2);
    private final Command cmdRefresh = new Command("Refresh", Command.ITEM, 3);
    private final Command cmdUrl = new Command("Open URL", Command.ITEM, 4);
    private final Command cmdToggleImages = new Command("Toggle Images", Command.ITEM, 5);
    private final Command cmdSaveBookmark = new Command("Save Bookmark", Command.ITEM, 6);
    private final Command cmdBookmarks = new Command("Bookmarks", Command.ITEM, 7);
    private final Command cmdExit = new Command("Exit", Command.EXIT, 9);

    public void startApp() {
        if (display == null) {
            display = Display.getDisplay(this);
            network = new NetworkClient(DEFAULT_GATEWAY, DEFAULT_USE_GATEWAY);
            media = new MediaHandler(this);
            bookmarks = new BookmarkStore();

            canvas = new TouchBrowserCanvas(this);
            canvas.addCommand(cmdUrl);
            canvas.addCommand(cmdBack);
            canvas.addCommand(cmdForward);
            canvas.addCommand(cmdRefresh);
            canvas.addCommand(cmdToggleImages);
            canvas.addCommand(cmdSaveBookmark);
            canvas.addCommand(cmdBookmarks);
            canvas.addCommand(cmdExit);
            canvas.setCommandListener(this);

            addressBox = new TextBox("Enter URL", HOMEPAGE, 512, TextField.URL);
            addressBox.addCommand(cmdGo);
            addressBox.addCommand(cmdCancel);
            addressBox.setCommandListener(this);

            display.setCurrent(canvas);
            navigate(HOMEPAGE, true);
        }
    }

    public void pauseApp() {
        media.stop();
    }

    public void destroyApp(boolean unconditional) {
        network.cancel();
        media.stop();
    }

    public void commandAction(Command c, Displayable d) {
        if (d == addressBox) {
            if (c == cmdGo) {
                String raw = normalizeUrl(addressBox.getString());
                display.setCurrent(canvas);
                navigate(raw, true);
            } else {
                display.setCurrent(canvas);
            }
            return;
        }
        if (d == bookmarkList) {
            if (c == List.SELECT_COMMAND) {
                int idx = bookmarkList.getSelectedIndex();
                Vector all = bookmarks.loadAll();
                if (idx >= 0 && idx < all.size()) {
                    String item = (String) all.elementAt(idx);
                    int sep = item.indexOf('|');
                    String target = sep >= 0 ? item.substring(sep + 1) : item;
                    display.setCurrent(canvas);
                    navigate(target, true);
                }
            } else {
                display.setCurrent(canvas);
            }
            return;
        }

        if (c == cmdUrl) onOpenAddressBar();
        else if (c == cmdBack) onBack();
        else if (c == cmdForward) onForward();
        else if (c == cmdRefresh) onRefresh();
        else if (c == cmdBookmarks) onOpenBookmarks();
        else if (c == cmdToggleImages) {
            loadImages = !loadImages;
            onRefresh();
        } else if (c == cmdSaveBookmark && historyIndex >= 0) {
            String url = (String) history.elementAt(historyIndex);
            bookmarks.add(url, url);
            showNotice("Bookmark saved", url);
        } else if (c == cmdExit) {
            destroyApp(true);
            notifyDestroyed();
        }
    }

    public void onOpenUrl(String url) {
        navigate(normalizeUrl(url), true);
    }

    public void onOpenVideo(String url) {
        boolean launched = media.openMedia(url);
        if (!launched) {
            showNotice("Video unavailable", "Unable to launch stream: " + url);
        }
    }

    public void onBack() {
        if (historyIndex > 0) {
            historyIndex--;
            navigate((String) history.elementAt(historyIndex), false);
        }
    }

    public void onForward() {
        if (historyIndex < history.size() - 1) {
            historyIndex++;
            navigate((String) history.elementAt(historyIndex), false);
        }
    }

    public void onRefresh() {
        if (historyIndex >= 0) {
            navigate((String) history.elementAt(historyIndex), false);
        }
    }

    public void onOpenAddressBar() {
        String current = historyIndex >= 0 ? (String) history.elementAt(historyIndex) : HOMEPAGE;
        addressBox.setString(current);
        display.setCurrent(addressBox);
    }

    public void onOpenBookmarks() {
        bookmarkList = new List("Bookmarks", List.IMPLICIT);
        Vector all = bookmarks.loadAll();
        for (int i = 0; i < all.size(); i++) {
            String item = (String) all.elementAt(i);
            int sep = item.indexOf('|');
            bookmarkList.append(sep >= 0 ? item.substring(0, sep) : item, null);
        }
        bookmarkList.addCommand(cmdCancel);
        bookmarkList.setCommandListener(this);
        display.setCurrent(bookmarkList);
    }

    private void navigate(final String url, boolean pushHistory) {
        if (pushHistory) {
            while (history.size() > historyIndex + 1) {
                history.removeElementAt(history.size() - 1);
            }
            history.addElement(url);
            historyIndex = history.size() - 1;
        }
        canvas.setNavState(historyIndex > 0, historyIndex < history.size() - 1);
        canvas.setLoading(true, "Loading " + url);

        new Thread(new Runnable() {
            public void run() {
                try {
                    String html = network.fetchHtml(url);
                    HtmlParser parser = new HtmlParser();
                    final Vector parsed = parser.parse(html, url);
                    canvas.setDocument(parser.getPageTitle(), url, parsed);
                    if (loadImages) {
                        loadImagesAsync(parsed);
                    }
                } catch (Throwable err) {
                    Vector fallback = new Vector();
                    fallback.addElement(DocumentNode.heading("Could not load page", 2));
                    fallback.addElement(DocumentNode.paragraph(err.getMessage() == null ? "Network error" : err.getMessage()));
                    fallback.addElement(DocumentNode.paragraph("Tip: Enable the gateway proxy in NetworkClient.java to load modern HTTPS sites on older J2ME runtimes."));
                    canvas.setDocument("Load Error", url, fallback);
                }
            }
        }).start();
    }

    private void loadImagesAsync(final Vector parsed) {
        new Thread(new Runnable() {
            public void run() {
                for (int i = 0; i < parsed.size(); i++) {
                    DocumentNode node = (DocumentNode) parsed.elementAt(i);
                    if (node.type == DocumentNode.TYPE_IMAGE && node.targetUrl != null) {
                        Image img = network.fetchImage(node.targetUrl);
                        if (img != null) {
                            node.cachedImage = img;
                            canvas.notifyImageLoaded();
                        }
                    }
                }
            }
        }).start();
    }

    private String normalizeUrl(String input) {
        String s = input == null ? "" : input.trim();
        if (s.length() == 0) {
            return HOMEPAGE;
        }
        String lower = s.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return s;
        }
        return "https://" + s;
    }

    private void showNotice(String title, String body) {
        Alert alert = new Alert(title, body, null, AlertType.INFO);
        alert.setTimeout(2500);
        display.setCurrent(alert, canvas);
    }
}







