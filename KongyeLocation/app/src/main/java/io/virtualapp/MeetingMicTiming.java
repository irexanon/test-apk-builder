package io.virtualapp;

final class MeetingMicTiming {
    static final int QUIET = 0, WAITING = 1, CHANGED = 2, TIMEOUT = 3;
    static final int TIMEOUT_MS = 3000;

    static String message(int action, boolean timeout) {
        if (action == 1) return timeout ? "Mute not confirmed; check meeting state" : "Waiting to mute…";
        return timeout ? "Unmute not confirmed; check meeting state" : "Waiting to unmute…";
    }

    static int action(CharSequence label) {
        if (label == null) return 0;
        if ("Mute".contentEquals(label)) return 1;
        if ("Unmute".contentEquals(label) || "Unmute".contentEquals(label)) return 2;
        return 0;
    }

    static int state(int initial, int current, long elapsedMs) {
        if (initial != 0 && current != 0 && current != initial) return CHANGED;
        if (initial == 0) return QUIET;
        return elapsedMs >= TIMEOUT_MS ? TIMEOUT : WAITING;
    }
}
