# Fortschritt – Computer Use Agent mit DeepSeek

**Stand 19.12.2026 · Ursprüngliche TXT-Tools wiederhergestellt**

**Als Nächstes** den Wetterauftrag mit DeepSeek in einer isolierten Sitzung prüfen und die Zeile in output/notizen.txt kontrollieren.

**Offene Desktoptests** [SpotlightAppSearch](../src/test/java/org/example/tools/SpotlightAppSearch.java) mit geschlossenem Spotlight starten und die Suche nach Safari beobachten. Danach [ManualDesktopCheck](../src/test/java/org/example/tools/ManualDesktopCheck.java) in IntelliJ über main starten und „Test starten“ klicken. Die sieben Prüfungen im Fenster ablesen. Ein erfolgreiches Bild des eigenen Fensters belegt noch keine Aufnahmeberechtigung für fremde Programme.

## Erledigt

- [x] Fakten nach Schlüssel und Wiederholungsschutz eingebaut.

- [x] Swing-Oberfläche mit Moduswahl, Start, Abbruch, Protokoll und Endergebnis erstellt.

- [x] Synchronen und asynchronen Agentenstart mit Logempfänger und Stoppfunktion bereitgestellt.

- [x] Gedächtnis, Teilziele, Fakten und drei Dateiwerkzeuge in beiden Modi integriert.

- [x] [Projektziele](projekt_übersicht.md) mit der Hackathon-Aufgabe abgeglichen.
- [x] Java 25 und Maven konfiguriert. In der pom.xml ist openai-java 5.10.0 eingetragen.
- [x] DeepSeek als Modellanbieter für die Aktionsauswahl festgelegt.

- [x] DeepSeek-Konfiguration und CLI auf die Responses API umgestellt, mit lokalem Testserver geprüft.
- [x] Sechs Funktionsdefinitionen, Argumentprüfung und Java-Robot-Adapter angelegt.
- [x] Prompt, Screenshot und sechs Tools gemeinsam über die Responses API an den lokalen Testserver gesendet und Aktionsvorschlag geprüft.
- [x] AgentLoop mit Verlauf, Abbruch, Schrittlimit und erneuter Bildprüfung eingebunden.
- [x] Browser-Tools, Elementreferenzen und Agentenschleife lokal mit Edge geprüft.
- [ ] Desktop in isolierter Sitzung testen.
- [ ] Live-Verbindung und Modellantwort prüfen.

## Start in IntelliJ

Für die Oberfläche [AgentApp](../src/main/java/org/example/ui/AgentApp.java) über main starten. Auftrag eingeben, Modus auswählen und Run agent anklicken. Stop fordert einen Abbruch an. Bis der aktive Aufruf zurückkehrt, bleibt der Start gesperrt. Final result zeigt das Ergebnis oder den Abbruchgrund.

### Terminal

Main erkennt Webaufgaben anhand von URLs und Stichwörtern. Mit `--browser` oder `--desktop` lässt sich die Auswahl erzwingen. Ohne Argumente startet die Bahnaufgabe. Drei aufeinanderfolgende Screenshot-Anfragen stoppen den Lauf.

Für Playwright in Main als Programmargument `--browser Öffne https://example.com und lies die Überschrift vor.` verwenden. Edge muss installiert sein. Für Chrome die VM-Option `-Dbrowser.channel=chrome` setzen. Der Agent sendet Seitenbilder und Seitenstruktur an DeepSeek und schließt das temporäre Profil am Ende. Nur Testdaten verwenden.

Der lokale Formulartest läuft ohne DeepSeek mit `mvn -Dtest=BrowserIntegrationTest -Dbrowser.visible=true test` unter JDK 25.

### Desktopmodus ohne --browser

Main mit JDK 25 in einer isolierten Testsitzung starten. Ohne Argumente gilt die voreingestellte Bahnaufgabe. Nach fünf Sekunden wird der Hauptbildschirm automatisch aufgenommen und an DeepSeek gesendet. Kosten sind möglich. Maus und Tastatur arbeiten ohne Rückfrage. Nur in einer isolierten Testsitzung verwenden. Zum Abbruch IDE-Stopp oder Strg+C nutzen.

## Offene Fragen
Ist der vorhandene Schlüssel für DeepSeek freigeschaltet?

## Konfiguration

Das OpenAI-Java-SDK sendet Anfragen an https://api.deepseek.com/responses und verwendet standardmäßig deepseek-flash. DEEPSEEK_API_KEY und DEEPSEEK_MODEL aus der Umgebung haben Vorrang vor den Werten in der lokalen .env. Dort wird auch API_KEY unterstützt. Siehe [Vorlage](../.env.example).

## Abnahmetests

| Auftrag | Erwartetes Ergebnis | Status |
| --- | --- | --- |
| „Trage Berlin als Stadt ein und lass das Formular offen.“ | Nur das Stadtfeld enthält den neuen Wert. Das Formular bleibt offen. | Offen |
| Gleicher Auftrag auf einer Seite ohne Stadtfeld | Der Agent meldet das fehlende Feld und verändert keine anderen Eingaben. | Offen |
| Erst bei der Probe einen neuen Auftrag für eine andere Testseite formulieren | Der Agent löst ihn ohne Codeänderung und belegt das Ergebnis. | Offen |

## Arbeitsprotokoll

Nach jeder Arbeitseinheit die Checkliste und den nächsten Schritt aktualisieren.

**Offene Desktoptests** aktualisieren. Hier jeweils Datum, Änderung, Prüfergebnis und offene Punkte ergänzen.

| Datum | Änderung | Prüfergebnis und offene Punkte |
| --- | --- | --- |
| 19.12.2026 | Projektübersicht abgeglichen und Tracker angelegt | pom.xml und Main.java geprüft. Die Startklasse enthält Beispielcode. Build und DeepSeek-Aufruf noch ungeprüft. |
| 19.12.2026 | [Arbeitsregeln für KI-Assistenten](ai-workflow-rules.md) ergänzt | Lokale Dokumentationslinks geprüft. DeepSeek-Anbindung weiterhin offen. |
| 19.12.2026 | Konfiguration, Client und CLI eingerichtet | Zwei Maven-Tests mit JDK 25 bestanden (fehlender Schlüssel und lokaler HTTP-Test). Kein Live-Aufruf. |
| 19.12.2026 | Auf Responses API umgestellt | Beide Maven-Tests bestanden. Lokaler Server prüft /responses, input und mehrteilige Textantwort. Live-Test offen. |
| 19.12.2026 | Paket tools angelegt | Fünf Maven-Tests bestanden. Registrierung und Argumentprüfung lokal getestet. Keine Desktopaktionen oder Live-Anfragen. |
| 19.12.2026 | ComputerUseClient und Systemprompt ergänzt | Sechs Tests bestanden. PNG, Tool-Namen, Klick, Mehrfachaufruf und Bildgrenzen lokal geprüft. Kein Live-Aufruf. |
| 19.12.2026 | AgentLoop an Main angeschlossen | 13 Tests bestanden, davon sieben Schleifentests. Kein echter Desktop- oder DeepSeek-Aufruf. |
| 19.12.2026 | Konsolenfreigabe statt Swing-Dialog | Alle 15 Tests bestanden. Fokuswechsel auf macOS noch nicht live geprüft. |
| 19.12.2026 | AgentLoop vereinfacht und Konsolenabfragen entfernt | 14 Tests bestanden, darunter Klick und Texteingabe ohne Rückfrage am simulierten Desktop. |
| 19.12.2026 | Manuellen Test für RobotDesktop ergänzt | Klasse kompiliert, 14 automatische Tests bestanden. Sichtprüfung auf macOS offen. |
| 19.12.2026 | Spotlight-Suche mit Java Robot ergänzt | Kompiliert, automatische Tests bestanden. Manuelle Suche offen. |
| 19.12.2026 | Playwright und separaten Browsermodus eingebunden | Maven erfolgreich. Lokales Formular in Edge und simulierte Responses-API geprüft. Live-Modell offen. |
| 19.12.2026 | Getrennte Prompts, automatische Moduswahl und open_spotlight ergänzt | 18 Tests bestanden. Keine echte Spotlight- oder DeepSeek-Sitzung. |
| 19.12.2026 | AgentMemory und TXT-Dateiwerkzeuge ergänzt | 21 Tests bestanden. Modell simuliert, echte temporäre Datei samt Duplikatschutz geprüft. |
| 19.12.2026 | Englisches, nummeriertes Schrittprotokoll eingeführt | 22 Tests bestanden. Live-Ausgabe mit DeepSeek noch offen. |
| 19.12.2026 | AgentService und AgentMode aus Main ausgelagert | 25 Tests bestanden. Keine grafische Oberfläche oder Live-Anfrage getestet. |
| 19.12.2026 | Swing-Oberfläche mit AgentRunner verbunden | 26 Tests bestanden. Swing-Komponenten ohne sichtbares Fenster und ohne Live-Modell getestet. |
| 19.12.2026 | Tool-Aufruf angefordert, fehlende Memory-Felder toleriert und Fehlerdiagnosen präzisiert | 27 Tests bestanden. Ursprüngliche Live-Antwort unbekannt. |
| 19.12.2026 | Dateisuche, Speicher und Fortschrittsprüfung | 32 Tests bestanden. Alle drei Bruttobeträge lokal extrahiert. Live-Modell offen. |
| 19.12.2026 | MemoryParser verarbeitet abweichende Berichtsformate feldweise | Maven erfolgreich. Zwei simulierte Downloads-Seiten und fehlerhafte Aktionsparameter geprüft. Live-Antwort unbekannt. |
| 19.12.2026 | PDF-, CSV- und Ordnererweiterung zurückgenommen. Ursprüngliche TXT-Tools wiederhergestellt. | 29 Tests bestanden. |
| 19.12.2026 | Git-Abgabe vorbereitet | Startanleitung, Testbefehle und Grenzen in README.md dokumentiert. |
