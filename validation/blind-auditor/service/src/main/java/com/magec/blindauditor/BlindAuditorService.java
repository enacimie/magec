package com.magec.blindauditor;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * BlindAuditorService (Magec).
 *
 * AccessibilityService exposing a socket server (port 5005) for:
 *  - emitir gestos reales de TalkBack (swipe, tap, scroll, reading controls, explore-by-touch...),
 *  - capturing the accessibility events TalkBack announces (buffer),
 *  - exposing the accessibility tree and the focused element.
 *
 * Improvements over the original version (web chat):
 *  - Screen-size aware gestures: coordinates are designed on a
 *    1080x2400 reference canvas and scaled to the device's real size,
 *    so it works on any phone/emulator (not only the Moto G73).
 *  - Real text injection via AccessibilityNodeInfo.ACTION_SET_TEXT on the
 *    focused editable field (works on a real device; the previous version
 *    invoked `adb shell input text` from inside the service, which does not exist on-device).
 */
public class BlindAuditorService extends AccessibilityService {
    private static final String TAG = "BlindAuditor";
    private static final int PORT = 5005;

    // Reference canvas on which gesture coordinates are designed.
    private static final float DESIGN_W = 1080f;
    private static final float DESIGN_H = 2400f;

    private ServerSocket serverSocket;
    private Socket clientSocket;
    private PrintWriter out;
    private BufferedReader in;
    private ExecutorService executor;

    private final Deque<String> eventBuffer = new ArrayDeque<>();
    private final Object bufferLock = new Object();

    // Last element with accessibility focus. In Compose, findFocus(FOCUS_ACCESSIBILITY)
    // does not work, so we cache the source node of focus events to be able to
    // get real coordinates for DOUBLE_TAP/LONG_PRESS.
    private final Object focusLock = new Object();
    private String lastFocusedDesc;
    private String lastFocusedText;
    private String lastFocusedClass;
    private android.graphics.Rect lastFocusedBounds;

    // Real screen size (filled in onServiceConnected).
    private int screenW = (int) DESIGN_W;
    private int screenH = (int) DESIGN_H;

    @Override
    public void onServiceConnected() {
        Log.i(TAG, "BlindAuditorService connected");

        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        Log.i(TAG, "Screen size: " + screenW + "x" + screenH
                + " (scaling from design " + (int) DESIGN_W + "x" + (int) DESIGN_H + ")");

        AccessibilityServiceInfo info = new AccessibilityServiceInfo();
        info.eventTypes = AccessibilityEvent.TYPES_ALL_MASK;
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC;
        info.flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
                | AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
                | AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
        info.notificationTimeout = 50;
        setServiceInfo(info);

        executor = Executors.newSingleThreadExecutor();
        startServer();
    }

    // -- Coordinate scaling: design -> real screen --------------------
    private int sx(int x) { return Math.round(x * screenW / DESIGN_W); }
    private int sy(int y) { return Math.round(y * screenH / DESIGN_H); }

    private void startServer() {
        executor.execute(() -> {
            try {
                serverSocket = new ServerSocket(PORT);
                Log.i(TAG, "Server listening on port " + PORT);

                while (true) {
                    clientSocket = serverSocket.accept();
                    Log.i(TAG, "Client connected");
                    in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                    out = new PrintWriter(clientSocket.getOutputStream(), true);

                    out.println("OK BlindAuditorService ready");
                    out.println("---END---");
                    out.flush();

                    String line;
                    while ((line = in.readLine()) != null) {
                        handleCommand(line.trim());
                    }

                    clientSocket.close();
                    Log.i(TAG, "Client disconnected");
                }
            } catch (Exception e) {
                Log.e(TAG, "Server error", e);
            }
        });
    }

    private void handleCommand(String cmd) {
        String[] parts = cmd.split("\\|", 2);
        String action = parts[0];
        String param = parts.length > 1 ? parts[1] : "";

        switch (action) {
            case "PING":
                sendReply("OK PONG");
                break;

            case "SWIPE_RIGHT":
                swipeGesture(100, 1200, 980, 1200, 400);
                sendReply("OK SWIPE_RIGHT dispatched");
                break;

            case "SWIPE_LEFT":
                swipeGesture(980, 1200, 100, 1200, 400);
                sendReply("OK SWIPE_LEFT dispatched");
                break;

            case "SWIPE_DOWN":
                swipeGesture(540, 400, 540, 1800, 400);
                sendReply("OK SWIPE_DOWN dispatched");
                break;

            case "SWIPE_UP":
                swipeGesture(540, 1800, 540, 400, 400);
                sendReply("OK SWIPE_UP dispatched");
                break;

            case "SCROLL_DOWN":
                sendReply(scrollContainer(true));
                break;

            case "SCROLL_UP":
                sendReply(scrollContainer(false));
                break;

            case "SCROLL_RIGHT":
                tryTwoFingerScroll(900, 1050, 180, 1050, 900, 1350, 180, 1350, 800);
                sendReply("OK SCROLL_RIGHT dispatched");
                break;

            case "SCROLL_LEFT":
                tryTwoFingerScroll(180, 1050, 900, 1050, 180, 1350, 900, 1350, 800);
                sendReply("OK SCROLL_LEFT dispatched");
                break;

            case "NEXT_READING_CONTROL":
                compoundSwipeGesture(540, 1800, 540, 600, 540, 600, 540, 1800, 300, 300);
                sendReply("OK NEXT_READING_CONTROL dispatched");
                break;

            case "PREV_READING_CONTROL":
                compoundSwipeGesture(540, 600, 540, 1800, 540, 1800, 540, 600, 300, 300);
                sendReply("OK PREV_READING_CONTROL dispatched");
                break;

            case "RC_NEXT":
                // Control de lectura siguiente: gesto en L (arriba y luego derecha).
                compoundSwipeGesture(300, 1500, 300, 700, 300, 700, 900, 700, 150, 150);
                sendReply("OK RC_NEXT (up-right L) dispatched");
                break;

            case "RC_PREV":
                // Control de lectura anterior: gesto en L (abajo y luego izquierda).
                compoundSwipeGesture(900, 700, 900, 1500, 900, 1500, 300, 1500, 150, 150);
                sendReply("OK RC_PREV (down-left L) dispatched");
                break;

            // "Macro" granularity navigation (structural, between nodes). Replica of the
            // TalkBack navigation with public actions: walks the tree, filters by
            // granularity and moves the accessibility focus to the next/previous.
            case "NEXT_HEADING":
                sendReply(navigateByGranularity("HEADING", true));
                break;
            case "PREV_HEADING":
                sendReply(navigateByGranularity("HEADING", false));
                break;
            case "NEXT_CONTROL":
                sendReply(navigateByGranularity("CONTROL", true));
                break;
            case "PREV_CONTROL":
                sendReply(navigateByGranularity("CONTROL", false));
                break;
            case "NEXT_LIST_ITEM":
                sendReply(navigateByGranularity("LIST_ITEM", true));
                break;
            case "PREV_LIST_ITEM":
                sendReply(navigateByGranularity("LIST_ITEM", false));
                break;
            case "NEXT_LINK":
                sendReply(navigateByGranularity("LINK", true));
                break;
            case "PREV_LINK":
                sendReply(navigateByGranularity("LINK", false));
                break;
            case "NEXT_FOCUSABLE":
                sendReply(navigateByGranularity("FOCUSABLE", true));
                break;
            case "PREV_FOCUSABLE":
                sendReply(navigateByGranularity("FOCUSABLE", false));
                break;

            // "Micro" granularity navigation (text inside the focused node), with the
            // public ACTION_NEXT/PREVIOUS_AT_MOVEMENT_GRANULARITY action TalkBack uses.
            // param = CHARACTER | WORD | LINE | PARAGRAPH.
            case "TEXT_NEXT":
                sendReply(navigateText(param, true));
                break;
            case "TEXT_PREV":
                sendReply(navigateText(param, false));
                break;

            // Activate the focused element with ACTION_CLICK (what TalkBack executes
            // internally on double-tap; more reliable than injecting the gesture).
            case "ACTIVATE":
                sendReply(activateFocused());
                break;

            case "EXPLORE_TOUCH":
                exploreTouchGesture();
                sendReply("OK EXPLORE_TOUCH dispatched");
                break;

            case "TAP":
                try {
                    String[] c = param.split(",");
                    tapGesture(Integer.parseInt(c[0].trim()), Integer.parseInt(c[1].trim()));
                    sendReply("OK TAP " + param);
                } catch (Exception e) {
                    sendReply("ERR invalid TAP coords: " + e.getMessage());
                }
                break;

            case "DOUBLE_TAP":
                try {
                    String[] c = param.split(",");
                    int x = Integer.parseInt(c[0].trim());
                    int y = Integer.parseInt(c[1].trim());
                    tapGesture(x, y);
                    Thread.sleep(80);
                    tapGesture(x, y);
                    sendReply("OK DOUBLE_TAP " + x + "," + y);
                } catch (Exception e) {
                    sendReply("ERR invalid DOUBLE_TAP: " + e.getMessage());
                }
                break;

            case "LONG_PRESS":
                try {
                    String[] c = param.split(",");
                    int x = Integer.parseInt(c[0].trim());
                    int y = Integer.parseInt(c[1].trim());
                    longPressGesture(x, y, 1000);
                    sendReply("OK LONG_PRESS " + x + "," + y);
                } catch (Exception e) {
                    sendReply("ERR invalid LONG_PRESS: " + e.getMessage());
                }
                break;

            case "READ_FROM_TOP":
                compoundSwipeGesture(100, 1200, 980, 1200, 980, 1200, 980, 400, 300, 300);
                sendReply("OK READ_FROM_TOP dispatched");
                break;

            case "READ_FROM_NEXT":
                twoFingerTripleTap();
                sendReply("OK READ_FROM_NEXT dispatched");
                break;

            case "PAUSE_SPEECH":
                twoFingerTap();
                sendReply("OK PAUSE_SPEECH dispatched");
                break;

            case "OPEN_TALKBACK_MENU":
                compoundSwipeGesture(540, 600, 540, 1800, 540, 1800, 980, 1800, 300, 300);
                sendReply("OK OPEN_TALKBACK_MENU dispatched");
                break;

            case "TYPE_TEXT_FAST":
                try {
                    boolean injected = injectText(param);
                    announceTyped(param);
                    sendReply("OK TYPE_TEXT_FAST (" + (injected ? "set_text" : "announce-only") + "): " + param);
                } catch (Exception e) {
                    sendReply("ERR TYPE_TEXT_FAST: " + e.getMessage());
                }
                break;

            case "GLOBAL_BACK":
                performGlobalAction(GLOBAL_ACTION_BACK);
                sendReply("OK GLOBAL_BACK");
                break;

            case "GLOBAL_HOME":
                performGlobalAction(GLOBAL_ACTION_HOME);
                sendReply("OK GLOBAL_HOME");
                break;

            case "GLOBAL_RECENTS":
                performGlobalAction(GLOBAL_ACTION_RECENTS);
                sendReply("OK GLOBAL_RECENTS");
                break;

            case "GET_EVENTS":
                sendReply(getBufferedEvents());
                break;

            case "GET_TREE":
                sendReply(dumpTree());
                break;

            case "GET_FOCUSED":
                sendReply(getFocusedElement());
                break;

            case "GET_SCREEN_SIZE":
                sendReply("OK size: " + screenW + "x" + screenH);
                break;

            default:
                sendReply("ERR unknown command: " + action);
        }
    }

    // -- Gestures (design coordinates scaled to the real screen) ----------
    private void swipeGesture(int x1, int y1, int x2, int y2, long duration) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            sendReply("ERR device too old for gestures");
            return;
        }
        Path path = new Path();
        path.moveTo(sx(x1), sy(y1));
        path.lineTo(sx(x2), sy(y2));
        dispatchGesture(buildGesture(path, duration), defaultCallback("Swipe"), null);
    }

    private void tapGesture(int x, int y) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            sendReply("ERR device too old for gestures");
            return;
        }
        // x,y come from getBoundsInScreen (real-screen coordinates): they are NOT scaled
        // (unlike the swipe gestures, defined on the design canvas).
        Path path = new Path();
        path.moveTo(x, y);
        dispatchGesture(buildGesture(path, 50), defaultCallback("Tap@" + x + "," + y), null);
    }

    private void longPressGesture(int x, int y, long duration) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return;
        }
        // x,y come from getBoundsInScreen (real-screen coordinates): they are NOT scaled.
        Path path = new Path();
        path.moveTo(x, y);
        dispatchGesture(buildGesture(path, duration), defaultCallback("LongPress"), null);
    }

    private boolean tryTwoFingerScroll(int x1a, int y1a, int x2a, int y2a,
                                        int x1b, int y1b, int x2b, int y2b,
                                        long duration) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return false;
        }
        try {
            Path pathA = new Path();
            pathA.moveTo(sx(x1a), sy(y1a));
            pathA.quadTo(sx((x1a + x2a) / 2 + 30), sy((y1a + y2a) / 2), sx(x2a), sy(y2a));

            Path pathB = new Path();
            pathB.moveTo(sx(x1b), sy(y1b));
            pathB.quadTo(sx((x1b + x2b) / 2 - 30), sy((y1b + y2b) / 2), sx(x2b), sy(y2b));

            GestureDescription.StrokeDescription strokeA =
                    new GestureDescription.StrokeDescription(pathA, 0, duration, true);
            GestureDescription.StrokeDescription strokeB =
                    new GestureDescription.StrokeDescription(pathB, 0, duration, false);

            GestureDescription gesture = new GestureDescription.Builder()
                    .addStroke(strokeA).addStroke(strokeB).build();

            final boolean[] completed = {false};
            dispatchGesture(gesture, new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription g) { completed[0] = true; }
                @Override public void onCancelled(GestureDescription g) { }
            }, null);
            return completed[0];
        } catch (Exception e) {
            Log.e(TAG, "Error in two-finger gesture", e);
            return false;
        }
    }

    private void exploreTouchGesture() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            sendReply("ERR device too old for gestures");
            return;
        }
        Path path = new Path();
        path.moveTo(sx(100), sy(400));
        path.lineTo(sx(980), sy(500));
        path.lineTo(sx(100), sy(700));
        path.lineTo(sx(980), sy(900));
        path.lineTo(sx(100), sy(1100));
        path.lineTo(sx(980), sy(1300));
        path.lineTo(sx(100), sy(1500));
        path.lineTo(sx(980), sy(1700));
        path.lineTo(sx(100), sy(1900));
        dispatchGesture(buildGesture(path, 3000), defaultCallback("ExploreTouch"), null);
    }

    private void compoundSwipeGesture(int x1, int y1, int x2, int y2,
                                       int x3, int y3, int x4, int y4,
                                       long duration1, long duration2) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            sendReply("ERR device too old for gestures");
            return;
        }
        Path path1 = new Path();
        path1.moveTo(sx(x1), sy(y1));
        path1.lineTo(sx(x2), sy(y2));
        GestureDescription.StrokeDescription stroke1 =
                new GestureDescription.StrokeDescription(path1, 0, duration1, true);

        Path path2 = new Path();
        path2.moveTo(sx(x3), sy(y3));
        path2.lineTo(sx(x4), sy(y4));
        try {
            GestureDescription.StrokeDescription stroke2 = stroke1.continueStroke(path2, 0, duration2, false);
            GestureDescription gesture = new GestureDescription.Builder()
                    .addStroke(stroke1).addStroke(stroke2).build();
            dispatchGesture(gesture, defaultCallback("CompoundSwipe"), null);
        } catch (Exception e) {
            Log.e(TAG, "Error creating compound gesture", e);
            sendReply("ERR compound gesture failed: " + e.getMessage());
        }
    }

    private void twoFingerTap() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return;
        }
        Path pathA = new Path();
        pathA.moveTo(sx(440), sy(1200));
        Path pathB = new Path();
        pathB.moveTo(sx(640), sy(1200));
        GestureDescription.StrokeDescription strokeA =
                new GestureDescription.StrokeDescription(pathA, 0, 50);
        GestureDescription.StrokeDescription strokeB =
                new GestureDescription.StrokeDescription(pathB, 0, 50);
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(strokeA).addStroke(strokeB).build();
        dispatchGesture(gesture, defaultCallback("TwoFingerTap"), null);
    }

    private void twoFingerTripleTap() {
        twoFingerTap();
        try { Thread.sleep(150); } catch (InterruptedException ie) {}
        twoFingerTap();
        try { Thread.sleep(150); } catch (InterruptedException ie) {}
        twoFingerTap();
    }

    private GestureDescription buildGesture(Path path, long duration) {
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, duration);
        return new GestureDescription.Builder().addStroke(stroke).build();
    }

    private GestureResultCallback defaultCallback(String label) {
        return new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) { Log.d(TAG, label + " completed"); }
            @Override public void onCancelled(GestureDescription g) { Log.d(TAG, label + " cancelled"); }
        };
    }

    // -- Real text injection (ACTION_SET_TEXT on the focused field) -------
    private boolean injectText(String text) {
        if (text == null || text.isEmpty()) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        try {
            AccessibilityNodeInfo edit = findEditableTarget(root);
            if (edit == null) {
                Log.w(TAG, "No focused editable node to inject text");
                return false;
            }
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            boolean ok = edit.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
            edit.recycle();
            Log.d(TAG, "ACTION_SET_TEXT result=" + ok + " text='" + text + "'");
            return ok;
        } catch (Exception e) {
            Log.e(TAG, "Error injecting text", e);
            return false;
        } finally {
            root.recycle();
        }
    }

    private boolean isEditable(AccessibilityNodeInfo node) {
        if (node == null) return false;
        if (node.isEditable()) return true;
        CharSequence cn = node.getClassName();
        return cn != null && cn.toString().contains("EditText");
    }

    private AccessibilityNodeInfo findEditableTarget(AccessibilityNodeInfo root) {
        // 1) Input focus: the field being edited right now.
        AccessibilityNodeInfo input = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (input != null) {
            if (isEditable(input)) return input;
            input.recycle();
        }
        // 2) Foco de accesibilidad.
        AccessibilityNodeInfo acc = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
        if (acc != null) {
            if (isEditable(acc)) return acc;
            acc.recycle();
        }
        // 3) Cached focused node (Compose does not always expose focus via findFocus):
        //    we look for the editable located at those coordinates.
        android.graphics.Rect cached;
        synchronized (focusLock) {
            cached = lastFocusedBounds != null ? new android.graphics.Rect(lastFocusedBounds) : null;
        }
        if (cached != null) {
            AccessibilityNodeInfo byBounds = findEditableAtBounds(root, cached);
            if (byBounds != null) return byBounds;
        }
        // 4) Walk: an editable that has focus.
        return findFocusedEditable(root);
    }

    private AccessibilityNodeInfo findEditableAtBounds(AccessibilityNodeInfo node, android.graphics.Rect target) {
        if (node == null) return null;
        if (isEditable(node)) {
            android.graphics.Rect b = new android.graphics.Rect();
            node.getBoundsInScreen(b);
            if (b.contains(target.centerX(), target.centerY())) {
                return node;
            }
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            AccessibilityNodeInfo found = findEditableAtBounds(child, target);
            if (found != null) {
                if (found != child) child.recycle();
                return found;
            }
            child.recycle();
        }
        return null;
    }

    private AccessibilityNodeInfo findFocusedEditable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isFocused() && isEditable(node)) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                AccessibilityNodeInfo found = findFocusedEditable(child);
                if (found != null) {
                    if (found != child) child.recycle();
                    return found;
                }
                child.recycle();
            }
        }
        return null;
    }

    private void announceTyped(String text) {
        // Mirrors the "typed" text into the buffer so the agent knows what it wrote,
        // as TalkBack would when reading the field's content.
        String eventStr = "EVT|TYPE_ANNOUNCEMENT|" + getPackageName()
                + "|[TYPED] " + text + "|com.magec.blindauditor.VirtualKeyboard";
        synchronized (bufferLock) {
            eventBuffer.add(eventStr);
            if (eventBuffer.size() > 100) eventBuffer.removeFirst();
        }
    }

    // ── Captura de eventos de accesibilidad ──────────────────────────────────
    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        int eventType = event.getEventType();
        boolean relevant = eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED
                || eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED
                || eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT
                || eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED
                || eventType == AccessibilityEvent.TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY;
        if (!relevant) return;

        AccessibilityNodeInfo src = event.getSource();
        String eventStr = formatEvent(event, src);
        synchronized (bufferLock) {
            eventBuffer.add(eventStr);
            if (eventBuffer.size() > 100) eventBuffer.removeFirst();
        }
        Log.d(TAG, "Event: " + eventStr);

        if (eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED
                || eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
            cacheFocused(src);
        }
        if (src != null) src.recycle();
    }

    private void cacheFocused(AccessibilityNodeInfo src) {
        if (src == null) return;
        String label = nodeLabel(src);
        synchronized (focusLock) {
            lastFocusedDesc = label.length() > 0 ? label : null;
            lastFocusedText = null;
            lastFocusedClass = src.getClassName() != null
                    ? src.getClassName().toString() : null;
            lastFocusedBounds = new android.graphics.Rect();
            src.getBoundsInScreen(lastFocusedBounds);
        }
    }

    private String formatEvent(AccessibilityEvent event, AccessibilityNodeInfo src) {
        StringBuilder sb = new StringBuilder();
        sb.append("EVT|");
        sb.append(AccessibilityEvent.eventTypeToString(event.getEventType()));
        sb.append("|");
        sb.append(event.getPackageName());
        sb.append("|");
        // In TYPE_VIEW_TEXT_TRAVERSED the traversed text goes in event.getText(); the
        // contentDescription is the field's label, not what the user hears while traversing.
        if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY
                && event.getText() != null && !event.getText().isEmpty()) {
            StringBuilder t = new StringBuilder();
            for (CharSequence cs : event.getText()) t.append(cs);
            sb.append(t);
        } else {
            sb.append(extractText(event, src));
        }
        sb.append("|");
        sb.append(event.getClassName());
        return sb.toString();
    }

    private String extractText(AccessibilityEvent event, AccessibilityNodeInfo src) {
        // 1) Event-level text (system views, announcements, notifications).
        if (event.getContentDescription() != null
                && event.getContentDescription().length() > 0) {
            return event.getContentDescription().toString();
        }
        if (event.getText() != null && !event.getText().isEmpty()) {
            StringBuilder t = new StringBuilder();
            for (CharSequence cs : event.getText()) t.append(cs);
            if (t.length() > 0) return t.toString();
        }
        // 2) Source node (Compose exposes the semantics here, not in the event).
        return nodeLabel(src);
    }

    private String nodeLabel(AccessibilityNodeInfo src) {
        if (src == null) return "";
        // Own label or aggregation of non-interactive descendants (as TalkBack does).
        String label = aggregateText(src, 3);
        if (label.length() > 0) return label;
        if (src.getHintText() != null && src.getHintText().length() > 0) {
            return "[HINT] " + src.getHintText().toString();
        }
        return "";
    }

    private String aggregateText(AccessibilityNodeInfo node, int maxDepth) {
        if (node == null || maxDepth < 0) return "";
        if (node.getContentDescription() != null && node.getContentDescription().length() > 0) {
            return node.getContentDescription().toString();
        }
        StringBuilder sb = new StringBuilder();
        if (node.getText() != null && node.getText().length() > 0) {
            sb.append(node.getText());
        }
        if (maxDepth > 0) {
            for (int i = 0; i < node.getChildCount(); i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child == null) continue;
                if (!child.isClickable() && !child.isFocusable()) {
                    String childText = aggregateText(child, maxDepth - 1);
                    if (childText.length() > 0) {
                        if (sb.length() > 0) sb.append(" ");
                        sb.append(childText);
                    }
                }
                child.recycle();
            }
        }
        return sb.toString().trim();
    }

    private String getBufferedEvents() {
        synchronized (bufferLock) {
            if (eventBuffer.isEmpty()) {
                return "OK no events";
            }
            StringBuilder sb = new StringBuilder("OK events:");
            while (!eventBuffer.isEmpty()) {
                sb.append("\n").append(eventBuffer.removeFirst());
            }
            return sb.toString();
        }
    }

    private String dumpTree() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "ERR no active window";
        StringBuilder sb = new StringBuilder("OK tree:\n");
        dumpNode(root, sb, 0);
        root.recycle();
        return sb.toString();
    }

    private void dumpNode(AccessibilityNodeInfo node, StringBuilder sb, int depth) {
        if (node == null) return;
        sb.append("  ".repeat(depth));
        sb.append(node.getClassName());
        if (node.getText() != null) sb.append(" text=\"").append(node.getText()).append("\"");
        if (node.getContentDescription() != null) sb.append(" desc=\"").append(node.getContentDescription()).append("\"");
        if (node.getHintText() != null) sb.append(" hint=\"").append(node.getHintText()).append("\"");
        if (node.getViewIdResourceName() != null) sb.append(" id=\"").append(node.getViewIdResourceName()).append("\"");
        if (node.isClickable()) sb.append(" clickable");
        if (node.isFocusable()) sb.append(" focusable");
        if (node.isFocused()) sb.append(" FOCUSED");
        if (node.isEditable()) sb.append(" editable");
        if (node.isHeading()) sb.append(" HEADING");
        if (node.isScrollable()) sb.append(" scrollable");
        if (node.isEnabled()) sb.append(" enabled");
        android.graphics.Rect bounds = new android.graphics.Rect();
        node.getBoundsInScreen(bounds);
        sb.append(" bounds=").append(bounds);
        sb.append("\n");
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                dumpNode(child, sb, depth + 1);
                child.recycle();
            }
        }
    }

    private String getFocusedElement() {
        // We prefer the cache (works in Compose, where walking isFocused() gives null).
        synchronized (focusLock) {
            if (lastFocusedBounds != null) {
                StringBuilder sb = new StringBuilder("OK focused:");
                if (lastFocusedDesc != null) sb.append(" desc=\"").append(lastFocusedDesc).append("\"");
                if (lastFocusedText != null) sb.append(" text=\"").append(lastFocusedText).append("\"");
                sb.append(" class=").append(lastFocusedClass);
                sb.append(" bounds=").append(lastFocusedBounds);
                return sb.toString();
            }
        }
        // Fallback: tree walk (traditional views).
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "ERR no active window";
        AccessibilityNodeInfo focused = findFocused(root);
        root.recycle();
        if (focused == null) return "OK no focused element";
        StringBuilder sb = new StringBuilder("OK focused:");
        if (focused.getContentDescription() != null) sb.append(" desc=\"").append(focused.getContentDescription()).append("\"");
        if (focused.getText() != null) sb.append(" text=\"").append(focused.getText()).append("\"");
        sb.append(" class=").append(focused.getClassName());
        sb.append(" package=").append(focused.getPackageName());
        android.graphics.Rect bounds = new android.graphics.Rect();
        focused.getBoundsInScreen(bounds);
        sb.append(" bounds=").append(bounds);
        focused.recycle();
        return sb.toString();
    }

    private AccessibilityNodeInfo findFocused(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isFocused()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) {
                AccessibilityNodeInfo result = findFocused(child);
                if (result != null) {
                    child.recycle();
                    return result;
                }
                child.recycle();
            }
        }
        return null;
    }

    // -- Granularity navigation (replica of TalkBack navigation with public
    //    accessibility actions; generic for any app and independent of the
    //    TalkBack version, whose reading-control gestures cannot be injected) --

    // "Macro" granularity: jump between nodes by type (like TalkBack's Reading Control).
    private String navigateByGranularity(String granularity, boolean next) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "ERR no active window";
        java.util.List<AccessibilityNodeInfo> matches = new java.util.ArrayList<>();
        collectByGranularity(root, granularity, matches);  // recicla root y no-coincidentes
        if (matches.isEmpty()) {
            return "OK no " + granularity + " found";
        }
        // Orden de lectura aproximado: arriba→abajo, izquierda→derecha.
        java.util.Collections.sort(matches, (a, b) -> {
            android.graphics.Rect ra = new android.graphics.Rect();
            android.graphics.Rect rb = new android.graphics.Rect();
            a.getBoundsInScreen(ra);
            b.getBoundsInScreen(rb);
            if (ra.top != rb.top) return ra.top - rb.top;
            return ra.left - rb.left;
        });
        int currentIdx = -1;
        android.graphics.Rect cur;
        synchronized (focusLock) {
            cur = lastFocusedBounds != null ? new android.graphics.Rect(lastFocusedBounds) : null;
        }
        if (cur != null) {
            for (int i = 0; i < matches.size(); i++) {
                android.graphics.Rect b = new android.graphics.Rect();
                matches.get(i).getBoundsInScreen(b);
                if (b.equals(cur)) { currentIdx = i; break; }
            }
            if (currentIdx == -1) {
                // The keyboard or scrolling can shift the bounds and break the exact
                // match; without this fallback navigation restarts at the first element (WCAG 2.4.3).
                long bestDist = Long.MAX_VALUE;
                int cx = cur.centerX(), cy = cur.centerY();
                for (int i = 0; i < matches.size(); i++) {
                    android.graphics.Rect b = new android.graphics.Rect();
                    matches.get(i).getBoundsInScreen(b);
                    long dx = b.centerX() - cx, dy = b.centerY() - cy;
                    long dist = dx * dx + dy * dy;
                    if (dist < bestDist) { bestDist = dist; currentIdx = i; }
                }
            }
        }
        int n = matches.size();
        int targetIdx = (currentIdx == -1)
                ? (next ? 0 : n - 1)
                : (next ? (currentIdx + 1) % n : (currentIdx - 1 + n) % n);
        AccessibilityNodeInfo target = matches.get(targetIdx);
        target.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS);
        String label = nodeLabel(target);
        android.graphics.Rect tb = new android.graphics.Rect();
        target.getBoundsInScreen(tb);
        for (AccessibilityNodeInfo m : matches) m.recycle();
        return "OK " + granularity + " " + (next ? "next" : "prev") + " \"" + label
                + "\" bounds=" + tb + " (" + (targetIdx + 1) + "/" + n + ")";
    }

    private boolean matchesGranularity(AccessibilityNodeInfo node, String granularity) {
        switch (granularity) {
            case "HEADING":
                return node.isHeading();
            case "CONTROL":
                // Interactive elements (buttons, checkboxes, fields...): TalkBack's "Controls".
                return node.isClickable() || node.isCheckable() || node.isEditable();
            case "LINK":
                CharSequence cn = node.getClassName();
                return cn != null && cn.toString().toLowerCase().contains("link");
            case "LIST_ITEM":
                // Nodes that are items of a collection (list/grid).
                return node.getCollectionItemInfo() != null;
            case "FOCUSABLE":
                return node.isFocusable() && node.isEnabled() && node.isVisibleToUser();
            default:
                return false;
        }
    }

    private void collectByGranularity(AccessibilityNodeInfo node, String granularity,
                                      java.util.List<AccessibilityNodeInfo> out) {
        if (node == null) return;
        boolean matches = matchesGranularity(node, granularity);
        if (matches) {
            out.add(node);  // se recicla al final en navigateByGranularity
            // We do not descend from a heading (its children are part of it).
            if (granularity.equals("HEADING")) return;
        }
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child != null) collectByGranularity(child, granularity, out);
        }
        if (!matches) node.recycle();
    }

    // "Micro" granularity: traverse text inside the focused node (Character/Word/Line/Paragraph).
    private String navigateText(String granularity, boolean next) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "ERR no active window";
        AccessibilityNodeInfo target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (target == null) target = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
        if (target == null) {
            root.recycle();
            return "OK no focused text node";
        }
        int gran;
        switch (granularity == null ? "" : granularity) {
            case "CHARACTER": gran = AccessibilityNodeInfo.MOVEMENT_GRANULARITY_CHARACTER; break;
            case "WORD":      gran = AccessibilityNodeInfo.MOVEMENT_GRANULARITY_WORD; break;
            case "LINE":      gran = AccessibilityNodeInfo.MOVEMENT_GRANULARITY_LINE; break;
            case "PARAGRAPH": gran = AccessibilityNodeInfo.MOVEMENT_GRANULARITY_PARAGRAPH; break;
            default:
                target.recycle();
                root.recycle();
                return "ERR unknown text granularity: " + granularity;
        }
        Bundle args = new Bundle();
        args.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_MOVEMENT_GRANULARITY_INT, gran);
        int action = next
                ? AccessibilityNodeInfo.ACTION_NEXT_AT_MOVEMENT_GRANULARITY
                : AccessibilityNodeInfo.ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY;
        boolean ok = target.performAction(action, args);
        target.recycle();
        root.recycle();
        return "OK TEXT " + granularity + " " + (next ? "next" : "prev") + " result=" + ok;
    }

    // Programmatic scroll of the scrollable container (ACTION_SCROLL_FORWARD/BACKWARD on the
    // node). Injected 2-finger gestures are not recognized by TalkBack 17, so gesture-based
    // scrolling did nothing; the node action does shift the content and exposes the elements
    // that were outside the viewport (e.g. the Save button at the end of a long form).
    private String scrollContainer(boolean forward) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "ERR no active window";
        int action = forward ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                             : AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD;
        AccessibilityNodeInfo focused = null;
        android.graphics.Rect cur;
        synchronized (focusLock) {
            cur = lastFocusedBounds != null ? new android.graphics.Rect(lastFocusedBounds) : null;
        }
        if (cur != null) focused = findNodeWithBounds(root, cur);
        if (focused == null) focused = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
        AccessibilityNodeInfo scrollable = focused != null ? findScrollableAncestor(focused) : null;
        if (scrollable == null) scrollable = findFirstScrollable(root);
        if (scrollable == null) {
            root.recycle();
            return "OK no scrollable container";
        }
        boolean ok = scrollable.performAction(action);
        root.recycle();
        return "OK SCROLL_" + (forward ? "DOWN" : "UP") + " (node action) result=" + ok;
    }

    private AccessibilityNodeInfo findScrollableAncestor(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo cur = node;
        int guard = 0;
        while (cur != null && guard++ < 32) {
            if (cur.isScrollable()) return cur;
            cur = cur.getParent();
        }
        return null;
    }

    private AccessibilityNodeInfo findFirstScrollable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        if (node.isScrollable()) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            AccessibilityNodeInfo found = findFirstScrollable(child);
            if (found != null) return found;
        }
        return null;
    }

    // Activates the focused element with ACTION_CLICK (the action TalkBack executes on
    // double-tap; more reliable than injecting the gesture, which TalkBack does not always recognize).
    private String activateFocused() {
        // The announced element may live in another window (Compose popups:
        // dropdowns, menus): searching only in the active window found the node
        // of the form BELOW the popup, with the same bounds but
        // no label and no click (toolcheck/taskflow, 2026-12-12). All windows are walked
        // and a clickable node is required; afterwards, the accessibility
        // focus fallback.
        android.graphics.Rect cur;
        synchronized (focusLock) {
            cur = lastFocusedBounds != null ? new android.graphics.Rect(lastFocusedBounds) : null;
        }
        if (cur != null) {
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) {
                for (AccessibilityWindowInfo window : windows) {
                    AccessibilityNodeInfo r = window.getRoot();
                    if (r == null) continue;
                    AccessibilityNodeInfo cand = findNodeWithBounds(r, cur);
                    if (cand != null && cand.isClickable()) {
                        String label = nodeLabel(cand);
                        boolean ok = cand.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                        if (cand != r) cand.recycle();
                        r.recycle();
                        return "OK ACTIVATE \"" + label + "\" result=" + ok;
                    }
                    if (cand != null) cand.recycle();
                    r.recycle();
                }
            }
        }

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return "ERR no active window";
        AccessibilityNodeInfo focused = root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
        if (focused == null) {
            root.recycle();
            return "OK no focused element to activate";
        }
        String label = nodeLabel(focused);
        boolean ok = focused.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        if (focused != root) focused.recycle();
        root.recycle();
        return "OK ACTIVATE \"" + label + "\" result=" + ok;
    }

    private AccessibilityNodeInfo findNodeWithBounds(AccessibilityNodeInfo node, android.graphics.Rect target) {
        if (node == null) return null;
        android.graphics.Rect b = new android.graphics.Rect();
        node.getBoundsInScreen(b);
        if (b.equals(target)) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            AccessibilityNodeInfo found = findNodeWithBounds(child, target);
            if (found != null) {
                if (found != child) child.recycle();
                return found;
            }
            child.recycle();
        }
        return null;
    }

    private void sendReply(String msg) {
        if (out != null) {
            out.println(msg);
            out.println("---END---");
            out.flush();
        }
    }

    @Override
    public void onInterrupt() {
        Log.w(TAG, "Service interrupted");
    }

    @Override
    public void onDestroy() {
        Log.i(TAG, "Service destroyed");
        try {
            if (serverSocket != null) serverSocket.close();
            if (clientSocket != null) clientSocket.close();
            if (executor != null) executor.shutdown();
        } catch (Exception e) {
            Log.e(TAG, "Cleanup error", e);
        }
        super.onDestroy();
    }
}
