package com.sanelink.app.shizuku;

/** Called from the Shizuku shell process each time it cleaned a copied link. */
interface IShellCleanCallback {
    /** One cleaned link, as a JSON ShellCleanEvent. */
    oneway void onCleaned(String eventJson);
}
