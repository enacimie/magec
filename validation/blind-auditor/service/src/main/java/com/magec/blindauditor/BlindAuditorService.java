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

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * BlindAuditorService (Magec).
 *
 * AccessibilityService que expone un servidor de sockets (puerto 5005) para:
 *  - emitir gestos reales de TalkBack (swipe, tap, scroll, reading controls, explore-by-touch...),
 *  - capturar los eventos de accesibilidad que TalkBack anuncia (buffer),
 *  - exponer el árbol de accesibilidad y el elemento enfocado.
 *
 * Mejoras frente a la versión original (charla web):
 *  - Gestos conscientes del tamaño de pantalla: las coordenadas se diseñan sobre un
 *    lienzo de referencia 1080x2400 y se escalan al tamaño real del dispositivo,
 *    de modo que funciona en cualquier móvil/emulador (no solo el Moto G73).
 *  - Inyección de texto real mediante AccessibilityNodeInfo.ACTION_SET_TEXT sobre el
 *    campo editable enfocado (funciona en un dispositivo real; la versión anterior
 *    invocaba `adb shell input text` desde dentro del servicio, que no existe on-device).
 */
public class BlindAuditorService extends AccessibilityService {
    private static final String TAG = "BlindAuditor";
    private static final int PORT = 5005;

    // Lienzo de referencia sobre el que se diseñan las coordenadas de los gestos.
    private static final float DESIGN_W = 1080f;
    private static final float DESIGN_H = 2400f;

    private ServerSocket serverSocket;
    private Socket clientSocket;
    private PrintWriter out;
    private BufferedReader in;
    private ExecutorService executor;

    private final Deque<String> eventBuffer = new ArrayDeque<>();
    private final Object bufferLock = new Object();

    // Tamaño real de pantalla (se rellena en onServiceConnected).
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

    // ── Escalado de coordenadas diseño -> pantalla real ──────────────────────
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
                boolean down = tryTwoFingerScroll(390, 1800, 390, 600, 690, 1800, 690, 600, 800);
                if (!down) {
                    performGlobalAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
                    sendReply("OK SCROLL_DOWN (accessibility action)");
                } else {
                    sendReply("OK SCROLL_DOWN dispatched (2-finger)");
                }
                break;

            case "SCROLL_UP":
                boolean up = tryTwoFingerScroll(390, 600, 390, 1800, 690, 600, 690, 1800, 800);
                if (!up) {
                    performGlobalAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
                    sendReply("OK SCROLL_UP (accessibility action)");
                } else {
                    sendReply("OK SCROLL_UP dispatched (2-finger)");
                }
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

    // ── Gestos (coordenadas de diseño escaladas a pantalla real) ─────────────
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
        Path path = new Path();
        path.moveTo(sx(x), sy(y));
        dispatchGesture(buildGesture(path, 50), defaultCallback("Tap@" + x + "," + y), null);
    }

    private void longPressGesture(int x, int y, long duration) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return;
        }
        Path path = new Path();
        path.moveTo(sx(x), sy(y));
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

    // ── Inyección de texto real (ACTION_SET_TEXT sobre el campo enfocado) ────
    private boolean injectText(String text) {
        if (text == null || text.isEmpty()) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        try {
            AccessibilityNodeInfo edit = findFocusedEditable(root);
            if (edit == null) {
                Log.w(TAG, "No focused editable node to inject text");
                return false;
            }
            Bundle args = new Bundle();
            args.putCharSequence("ACTION_ARGUMENT_SET_TEXT_CHAR_SEQUENCE", text);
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

    private AccessibilityNodeInfo findFocusedEditable(AccessibilityNodeInfo node) {
        if (node == null) return null;
        boolean editable = node.isEditable()
                || (node.getClassName() != null && node.getClassName().toString().contains("EditText"));
        if (node.isFocused() && editable) return node;
        // Fallback: primer nodo editable aunque no tenga foco explícito.
        if (editable && node.isEnabled()) return node;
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
        // Refleja en el buffer lo "tecleado" para que el agente sepa qué escribió,
        // como haría TalkBack al leer el contenido del campo.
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
        if (eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED
                || eventType == AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED
                || eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || eventType == AccessibilityEvent.TYPE_ANNOUNCEMENT
                || eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) {
            String eventStr = formatEvent(event);
            synchronized (bufferLock) {
                eventBuffer.add(eventStr);
                if (eventBuffer.size() > 100) eventBuffer.removeFirst();
            }
            Log.d(TAG, "Event: " + eventStr);
        }
    }

    private String formatEvent(AccessibilityEvent event) {
        StringBuilder sb = new StringBuilder();
        sb.append("EVT|");
        sb.append(AccessibilityEvent.eventTypeToString(event.getEventType()));
        sb.append("|");
        sb.append(event.getPackageName());
        sb.append("|");
        if (event.getContentDescription() != null) {
            sb.append(event.getContentDescription());
        } else if (event.getText() != null && !event.getText().isEmpty()) {
            for (CharSequence t : event.getText()) {
                sb.append(t);
            }
        } else if (event.getSource() != null) {
            AccessibilityNodeInfo sourceNode = event.getSource();
            CharSequence hint = sourceNode.getHintText();
            if (hint != null && hint.length() > 0) {
                sb.append("[HINT] ").append(hint);
            }
            sourceNode.recycle();
        }
        sb.append("|");
        sb.append(event.getClassName());
        return sb.toString();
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
