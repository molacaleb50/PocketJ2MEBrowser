package com.pocketj2me.browser;

import javax.microedition.media.Manager;
import javax.microedition.media.Player;
import javax.microedition.media.control.VideoControl;
import javax.microedition.midlet.MIDlet;

/**
 * Handles inline video/audio playback using J2ME MMAPI when supported,
 * with graceful platformRequest() handoff to Android's native player for modern codecs.
 */
public final class MediaHandler {
    private final MIDlet midlet;
    private Player activePlayer;

    public MediaHandler(MIDlet midlet) {
        this.midlet = midlet;
    }

    public boolean openMedia(String url) {
        if (url == null || url.length() == 0) {
            return false;
        }
        stop();
        String lower = url.toLowerCase();
        if (lower.endsWith(".3gp") || lower.endsWith(".mp4") || lower.endsWith(".mp3")) {
            try {
                activePlayer = Manager.createPlayer(url);
                activePlayer.realize();
                VideoControl vc = (VideoControl) activePlayer.getControl("VideoControl");
                if (vc != null) {
                    vc.initDisplayMode(VideoControl.USE_GUI_PRIMITIVE, null);
                }
                activePlayer.start();
                return true;
            } catch (Throwable fallback) {
                stop();
            }
        }
        try {
            midlet.platformRequest(url);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void stop() {
        if (activePlayer != null) {
            try {
                activePlayer.stop();
                activePlayer.deallocate();
                activePlayer.close();
            } catch (Throwable ignored) {}
            activePlayer = null;
        }
    }
}







