package com.sanelink.app.shizuku;

import com.sanelink.app.shizuku.IClipboardSignalCallback;
import com.sanelink.app.shizuku.IShellCleanCallback;

/**
 * Runs inside a Shizuku user service process with shell (or root) privileges. The number after
 * each call is what goes over the binder: 4, 8 and 9 belonged to removed calls, don't reuse them.
 */
interface IShellService {
    /** Reserved by Shizuku: called when the service is unbound with remove = true. */
    void destroy() = 16777114;

    /** Runs `pm grant <packageName> <permission>`; returns the exit code. */
    int grantPermission(String packageName, String permission) = 1;

    /** Streams ClipboardService logs and reports denials for packageName to callback. */
    boolean startClipboardWatch(String packageName, IClipboardSignalCallback callback) = 2;

    void stopClipboardWatch() = 3;

    /**
     * Clean mode: the shell process itself listens to the clipboard, reads each copy, cleans it
     * with rulesJson (a JSON ShellRules) and writes the clean text back. No accessibility
     * service or focus is needed. Cleaned links go to callback, or wait in a queue while
     * SaneLink isn't connected (see drainCleaned). Calling it again updates the rules and the
     * callback of a clean mode that is already running.
     */
    boolean startCleaning(String rulesJson, boolean enabled, IShellCleanCallback callback) = 5;

    void updateCleaning(String rulesJson, boolean enabled) = 6;

    /** The links cleaned while SaneLink wasn't listening, as a JSON array; empties the queue. */
    String drainCleaned() = 7;

    /** Runs `appops set <packageName> <op> <mode>`; returns the exit code. */
    int setAppOp(String packageName, String op, String mode) = 10;
}
