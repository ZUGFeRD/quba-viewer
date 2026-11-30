# Quba 2.1: Was ist neu?

> Stand: 30. November 2026. Veröffentlichung geplant für Anfang/Mitte Dezember 2026. Bis dahin kommt noch die neue Extended-Visualisierung aus Mustang dazu (#177).

Quba 2.1 baut auf 2.0 auf und enthält alle Änderungen und Fehlerbehebungen bis zum 30. November 2026. Die meisten betreffen die Geschwindigkeit beim Öffnen von Rechnungen, den Umgang mit Anhängen und die Sprache der Rechnungsansicht.

---

## Neu in dieser Version

**Rechnungen öffnen deutlich schneller**
Einlesen, Umwandeln und Anzeigen von Rechnungen gehen jetzt schneller, am meisten bei großen Dateien. Messwerte mit den Beispielrechnungen, bei bereits gestarteter App:

| Datei | 2.0 | 2.1 |
|---|---|---|
| kleine XML-Rechnung (13 KB) | 1,6 s | 0,05 s |
| ZUGFeRD-PDF (1 MB) | 1,5 s | 0,03 s |
| XRechnung-PDF mit Anhängen (2 MB) | 1,8 s | 0,14 s |
| XML-Rechnung mit 1.236 Positionen (3,1 MB) | 10,6 s | 2,7 s |
| PDF mit 1.236 Positionen (5 MB) | 16,8 s | 2,6 s |

Ist dieselbe Datei in Visualisieren und Prüfen geöffnet, verarbeitet Quba sie nur einmal.

**Schneller Programmstart mit wiederhergestellten Tabs**
Das Fenster erscheint sofort, auch wenn beim letzten Mal viele oder große Dateien geöffnet waren. Der zuletzt aktive Tab lädt zuerst, die anderen folgen im Hintergrund.

**XML-Ansicht überarbeitet**
Die XML-Ansicht zeigt Zeilennummern und färbt Tags, Attribute, Werte und Kommentare ein. Die Suche (Strg+F) springt zum Treffer. Ein Knopf oben rechts kopiert das gesamte XML in die Zwischenablage. Auch XML-Dateien mit mehreren Megabyte lassen sich flüssig scrollen. Bisher fror die Ansicht bei großen Dateien ein, und ab 500 KB fielen die Farben weg.

**Lange Meldungslisten im Prüfen-Bereich**
Validierungsmeldungen erscheinen in Blöcken zu je 100, der Knopf „… weitere Mitteilungen anzeigen“ holt die nächsten. Der Export des Prüfberichts nutzt das vorhandene Ergebnis und prüft die Datei nicht noch einmal.

**Bereits geöffnete Datei**
Öffnest du eine Datei, die schon in einem Tab offen ist, wechselt Quba zu diesem Tab, statt sie ein zweites Mal zu laden.

**Anhänge öffnen und speichern**
PDF, Bilder, Text und XML öffnen im Anhangsfenster von Quba. Excel, Word, OpenDocument und CSV öffnet Quba mit dem Programm, das im Betriebssystem dafür eingestellt ist. Für alle anderen Dateitypen, etwa HTML, SVG, ZIP oder Programmdateien, erscheint „Speichern unter“, ebenso wenn kein passendes Programm eingestellt ist.

**Alle eingebetteten Dateien sichtbar**
Dateien, die in der PDF stecken, auf die die Rechnung aber nicht verweist, stehen im Tab „Anhänge“ unter „Weitere in der PDF eingebettete Dateien“, mit Dateigröße.

**Weniger Arbeitsspeicher bei Rechnungen mit Anhängen**
Quba lädt einen Anhang erst, wenn du ihn öffnest, und liest ihn dann direkt aus der Rechnungsdatei. Bisher hielt es alle Anhänge der zuletzt geöffneten Rechnungen im Arbeitsspeicher, bei den Beispielrechnungen knapp 8 MB, bei großen Anhängen und vielen Tabs deutlich mehr. Ein Klick auf einen Anhang dauert trotzdem nur Millisekunden.

**Geänderte Rechnung wird erkannt**
Wurde eine Rechnung nach dem Öffnen geändert, zeigt Quba beim Klick auf einen Anhang einen Hinweis mit „Neu laden“. So geht nie ein veralteter oder falscher Anhang auf. Ist die Datei inzwischen verschoben oder gelöscht, sagt Quba das ebenfalls.

**Aufgeräumter Temp-Ordner**
Vorschauen und geöffnete Anhänge legt Quba in einem eigenen Arbeitsordner ab. Schließt du das Anhangsfenster, ist die Datei gleich wieder weg, beim Beenden der ganze Ordner. Nach einem Absturz oder Stromausfall räumt Quba beim nächsten Start auf. Laufen zwei Quba-Fenster gleichzeitig, löscht keines die Dateien des anderen. Anhänge, die in Excel oder Word geöffnet sind, bleiben bis zum Beenden erhalten, damit Änderungen darin nicht verloren gehen. Ein zweiter Klick auf denselben Anhang holt sein offenes Fenster nach vorn. Reste älterer Quba-Versionen im Temp-Ordner entfernt Quba, sobald sie älter als einen Tag sind.

**Trennlinie der geteilten Ansicht**
Die Trennlinie zwischen HTML/XML und PDF hat in der Mitte einen Griff und lässt sich auf einer breiteren Fläche fassen. Beim Überfahren und Ziehen färben sich Linie und Griff in der Akzentfarbe.

---

## Behobene Probleme

- Sicherheit: Ein Anhang im HTML-Format konnte beim Öffnen per Skript andere Dateien auf dem Rechner lesen und an fremde Server schicken, weil Quba den eingebauten Browser mit abgeschalteten Schutzfunktionen startete. Die Schutzfunktionen sind jetzt an, und HTML- oder SVG-Anhänge öffnen nicht mehr im Browser, sondern lassen sich nur speichern (#201).
- Die Rechnung erschien in der HTML-Ansicht und im PDF-Export immer auf Deutsch, auch wenn Quba auf Englisch oder Französisch eingestellt war. Jetzt folgt sie der eingestellten Sprache (#172).
- Nach einem Sprachwechsel blieben bereits geöffnete Rechnungen in der alten Sprache, bis Quba neu gestartet wurde. Jetzt wechseln sie sofort.
- Im Rechtsklick-Menü der HTML-Ansicht blieben „Zurück“, „Drucken…“ und „Seitenquelltext anzeigen“ nach einem Sprachwechsel in der Sprache, mit der Quba gestartet wurde.
- Die Beschriftungen rund um Anhänge, etwa „Anhang öffnen“ und der Titel des Speichern-Dialogs, waren immer deutsch.
- Waren zwei Rechnungen mit gleichnamigem Anhang geöffnet, konnte „Anhang öffnen“ die Datei der anderen Rechnung zeigen.
- Weicht der Name im Verweis der Rechnung vom Namen der eingebetteten Datei ab (z. B. `#ef=ElektronRapport_neu-red.pdf` gegenüber `EN16931_Elektron_ElektronRapport.pdf`), entschied bisher die Reihenfolge, welche Datei geöffnet wird. Jetzt ordnet Quba über Namensteile und Dateityp zu.
- Ließ sich ein Anhang keiner Datei zuordnen, sprang ein Klick auf „Öffnen“ nur an den Seitenanfang. Jetzt steht dort „Anhang nicht in der Datei enthalten“.
- Wurde während des Ladens in einen anderen Bereich gewechselt, fehlte danach die HTML-Ansicht, oder der Ladekreis im Prüfen-Bereich drehte sich endlos.
- Brach die Validierung mit einem internen Fehler ab, drehte sich der Ladekreis endlos. Jetzt steht der Fehler in der Meldungsliste.
- Zwei Dateien mit gleichem Namen aus verschiedenen Ordnern galten als dieselbe Datei. Die zweite ließ sich in manchen Fällen nicht öffnen.
- Enthielt eine PDF eingebettete Rechnungsdaten, aber keine XMP-Metadaten, zeigte Quba kein XML an.
- Bei jedem Öffnen einer PDF blieb eine temporäre XML-Datei im Temp-Ordner liegen.
- Jeder Klick auf einen Anhang legte einen neuen Ordner im Temp-Ordner an. Gelöscht wurden sie erst beim Beenden, nach einem Absturz gar nicht.

---

## Bekannte Einschränkungen

- In der XML-Ansicht erfasst die Textauswahl mit der Maus nur die sichtbaren Zeilen. Für das gesamte XML gibt es den Kopier-Knopf oben rechts.
- Nach einem Absturz bleiben Vorschauen und geöffnete Anhänge im Temp-Ordner liegen, bis Quba wieder gestartet wird.
