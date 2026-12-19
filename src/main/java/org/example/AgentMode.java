package org.example;

public enum AgentMode {
    AUTO, BROWSER, DESKTOP;

    public AgentMode resolve(String task) {
        if (this != AUTO) return this;
        return isBrowserTask(task) ? BROWSER : DESKTOP;
    }

    // Die Auswahl erfolgt vor der ersten Aufnahme. Explizite Optionen haben Vorrang.
    static boolean isBrowserTask(String task) {
        String text = task.toLowerCase(java.util.Locale.ROOT);
        if (text.contains("https://") || text.contains("http://")) return true;
        return text.matches("(?s).*\\b(browser|webseite|website|webseite[n]|websites|web|internet|"
                + "google|googeln|google[n]|wikipedia|youtube|edge|chrome|online|url)\\b.*")
                || text.matches("(?s).*\\b[a-z0-9-]+[.](de|com|org|net|io|dev|eu)\\b.*");
    }

}
