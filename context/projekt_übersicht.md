# Projektübersicht – Computer Use Agent

Dein Agent sitzt am Rechner wie ein Mensch: Er sieht, was auf dem Bildschirm passiert, entscheidet den nächsten Schritt und führt ihn aus. So lange, bis die Aufgabe erledigt ist.


## Projektziele

| Ziel      | Woran wir den Erfolg erkennen                                                                                                                        |
|-----------|------------------------------------------------------------------------------------------------------------------------------------------------------|
| Verstehen | Der Agent bekommt eine Anweisung als freien Text. Keine Befehlssyntax, kein Formular: ein Satz, wie du ihn einer Kollegin sagen würdest.             |
| Handeln   | Er bedient die Maschine selbst: klicken, tippen, Programme öffnen, Dateien anlegen, Befehle ausführen. Schritt für Schritt, ohne dass du eingreifst. |
| Abliefern | Er prüft, ob das Ergebnis stimmt, und sagt dir, was er getan hat. Und er merkt, wenn er fertig ist.                                                  |

## Pflichtziele
Nimmt eine Aufgabe als freien Text entgegen, per Kommandozeile oder eigener Oberfläche.
Erledigt sie selbstständig in mehreren Schritten auf einem echten System: deinem Laptop, einer VM oder einem Container.
Beobachtet den Zustand der Maschine (Screenshot, Accessibility-Tree, DOM oder Terminal-Ausgabe) und entscheidet daraus den nächsten Schritt.
Zeigt nachvollziehbar, was er tut: ein Protokoll der Schritte, das man mitlesen kann.
Erkennt, wann er fertig ist, und meldet Erfolg oder Scheitern.
Kein fest verdrahtetes Skript pro Aufgabe: Eine neue Anweisung funktioniert ohne Code-Änderung.

## Bonus
Arbeitet über mehrere Programme hinweg: Browser, Dateien, Terminal, Office.
Erholt sich von Fehlern: merkt, wenn ein Schritt nicht geklappt hat, und versucht einen anderen Weg.
Fragt nach, bevor er etwas Unumkehrbares tut, zum Beispiel löschen, senden oder kaufen.
Ist schnell und sparsam: wenige Schritte, wenige Tokens, kurze Wartezeit.
Lernt dazu: merkt sich, was funktioniert hat, und nutzt es bei der nächsten Aufgabe.

## Technischer Ansatz

DeepSeek soll aus dem Auftrag und dem beobachteten Zustand die nächste Aktion auswählen. Der Java-Agent prüft die Aktion, führt sie in einer isolierten Umgebung aus und liefert die neue Beobachtung an das Modell zurück. Vor einer Erfolgsmeldung prüft der Agent das Ergebnis.

[AgentService](../src/main/java/org/example/AgentService.java) startet den Agenten unabhängig von der Oberfläche. Main verarbeitet Terminalargumente und behält den Bahnauftrag als Beispiel ohne Argumente. Der Service selbst startet bei leerem Auftrag keine Demo.

- Direkter Aufruf mit `new AgentService().run(task)`. Das Ergebnis enthält Status und Nachricht.
- Für Swing und JavaFX mit `agent.runAsync(task, AgentMode.AUTO)` starten. Den im Konstruktor übergebenen Logempfänger und die Ergebnisanzeige mit SwingUtilities.invokeLater oder Platform.runLater auf den UI-Thread leiten.
- Zum Abbrechen `agent.stop()` verwenden. Laufende externe Aufrufe können bis zur Rückkehr dauern. Pro Instanz ist ein Auftrag gleichzeitig möglich.

AgentMode wählt anhand von URLs und Stichwörtern den Modus. Jeder Modus hat eigene Beispiele im Systemprompt. Mit `--browser` verwendet dieselbe Agentenschleife [Playwright](../src/main/java/org/example/tools/browser) und zwölf Browserfunktionen und drei Dateiwerkzeuge. BrowserTools definiert die Aktionen, ToolRegistry validiert Modellaufrufe und PlaywrightBrowser bedient eine Seite in einem eigenen Edge-Profil. Nach jedem Schritt erhält das Modell das Seitenbild und eine auf 12.000 Zeichen begrenzte Struktur mit Elementreferenzen. Im Browsermodus sind keine Desktopaktionen registriert.

Im Desktopmodus sendet `client.computerUse().nextAction(prompt, screenshot)` das gesamte übergebene Bild als PNG zusammen mit dem Auftrag, den Systemanweisungen und den sieben Desktopfunktionen einschließlich open_spotlight und drei Dateiwerkzeugen. Nur freigegebene Testbilder verwenden. Der Rückgabewert enthält die Aufruf-ID und eine geprüfte Aktion. Die Ausführung bleibt separat.

Im Paket [tools](../src/main/java/org/example/tools) definiert ComputerTools die Funktionen und prüft Argumente. RobotDesktop führt Aktionen ohne Konsolenabfrage auf dem primären Bildschirm aus und liefert ein Bild zurück. Der Systemprompt fordert vor irreversiblen Aktionen einen Stopp. Java kann die Auswirkung eines Klicks nicht zuverlässig erkennen. Die Texteingabe nutzt vorübergehend die Zwischenablage. Nur in einer isolierten Sitzung verwenden. AgentLoop übergibt den bisherigen Aktionsverlauf ohne eingegebene Texte. Für einen Erfolg muss das Modell die Aufgabe anhand eines neuen Screenshots erneut bestätigen. Diese Sichtprüfung zählt zum Limit von 50 Modellaufrufen und kann sich irren.

Der [Fortschritts-Tracker](progress_tracker.md) enthält den aktuellen Stand, die nächsten Schritte und die Tests für die Demo.

## Swing-Oberfläche

AgentApp verbindet das Fenster mit AgentService. AgentPanel kennt nur die Schnittstelle AgentRunner. Der Service führt den Auftrag im Hintergrund aus, die Oberfläche aktualisiert Protokoll und Ergebnis im Swing-Thread. Beim Öffnen des Fensters startet noch kein Auftrag.

## Gedächtnis und Dateien

AgentMemory hält während eines Auftrags die letzten zehn Schritte, die offenen und erledigten Teilziele, Fakten und Dateiresultate als JSON bereit. Das Modell bewertet beim nächsten Aufruf die Wirkung des vorherigen Schritts. Die Angaben sind Modellbeobachtungen und können fehlerhaft sein. Beim Programmende verfällt der Verlauf.

FileTools liest und schreibt nur im Ordner `output` des Arbeitsverzeichnisses. Im Auftrag muss ein einfacher Dateiname wie `notizen.txt` stehen. `write_file` erstellt eine neue Datei. `append_file` bewahrt bestehende Zeilen und erkennt identische letzte Zeilen. Java liest Schreibvorgänge zur Kontrolle zurück. `read_file` übermittelt den Inhalt an das Modell. Nur Testdaten verwenden.

Wichtige Fakten speichert das Modell als key=value. Derselbe Schlüssel aktualisiert den Wert. Die erste Bildschirmaufnahme bleibt bestehen. ProgressTracker vergleicht Bildstichproben. Bei zwei gleichen Aktionen ohne sichtbare Änderung fordert er eine andere Strategie und verhindert den dritten Versuch. Kleine Änderungen können unbemerkt bleiben.
