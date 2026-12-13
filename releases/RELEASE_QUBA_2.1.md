# Quba 2.1: Was ist neu?

> Veröffentlicht am 12. Dezember 2026.

Quba 2.1 baut auf 2.0 auf und enthält alle Änderungen und Fehlerbehebungen bis zum 11. Dezember 2026. Die meisten betreffen die Geschwindigkeit beim Öffnen von Rechnungen, den Umgang mit Anhängen und die Sprache der Rechnungsansicht.

---

## Neu in dieser Version

**Rechnungen öffnen deutlich schneller**
Quba liest eine Rechnung jetzt 2,6- bis 13-mal schneller ein und bereitet sie für die Anzeige auf. Gemessen am 13. Dezember 2026 auf demselben Rechner: Ein Testprogramm hat den Code von 2.0.0 und 2.1.0 ausgeführt, der beim Öffnen einer Datei läuft, jeweils nach drei Aufwärmläufen, wie bei einer bereits gestarteten App. Die Werte sind der Median aus 14 Läufen:

| Datei | 2.0 | 2.1 |
|---|---|---|
| kleine XML-Rechnung (13 KB) | 1,5 s | 0,21 s |
| XRechnung-XML (1,3 MB) | 1,7 s | 0,32 s |
| UBL-Rechnung (1 MB) | 2,8 s | 0,21 s |
| ZUGFeRD-PDF (1 MB) | 1,4 s | 0,11 s |
| XRechnung-PDF mit Anhängen (2 MB) | 1,2 s | 0,21 s |
| XML-Rechnung mit 1.236 Positionen (3,1 MB) | 12,4 s | 4,7 s |
| PDF mit 1.236 Positionen (5 MB) | 14,8 s | 4,5 s |

Gemessen wurde vom Einlesen der Datei, bis XML und Rechnungsansicht fertig sind. Wie lange der eingebaute Browser danach braucht, um die Seite zu zeigen, ist nicht enthalten. Die Messwerte schwankten von Durchgang zu Durchgang um bis zu das Doppelte. Die beiden großen Dateien sind eine Testrechnung mit 1.236 Positionen und ein daraus erzeugtes PDF, die übrigen sind Beispielrechnungen wie `EN16931_Einfach.cii.xml` und `XRECHNUNG_Elektron.pdf`.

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
PDF, Bilder (PNG, JPG, GIF, BMP, WebP), Text und XML öffnen im Anhangsfenster von Quba. Excel, Word, PowerPoint (pptx), OpenDocument, RTF, CSV und TIFF-Bilder öffnet Quba mit dem Programm, das im Betriebssystem dafür eingestellt ist. Für alle anderen Dateitypen, etwa HTML, SVG, ZIP oder Programmdateien, erscheint „Speichern unter“, ebenso wenn kein passendes Programm eingestellt ist.

**Alle eingebetteten Dateien sichtbar**
Dateien, die in der PDF stecken, auf die die Rechnung aber nicht verweist, listet Quba unter „Weitere in der PDF eingebettete Dateien“, mit Dateigröße. In der CII-Ansicht steht die Liste am Ende der Seite, in der UBL-Ansicht im Tab „Anhänge“.

**Weniger Arbeitsspeicher bei Rechnungen mit Anhängen**
Quba lädt einen Anhang erst, wenn du ihn öffnest, und liest ihn dann direkt aus der Rechnungsdatei. Bisher hielt es alle Anhänge der zuletzt geöffneten Rechnungen im Arbeitsspeicher, bei den Beispielrechnungen knapp 8 MB, bei großen Anhängen und vielen Tabs deutlich mehr. Ein Klick auf einen Anhang dauert trotzdem nur Millisekunden.

**Geänderte Rechnung wird erkannt**
Wurde eine Rechnung nach dem Öffnen geändert, zeigt Quba beim Klick auf einen Anhang einen Hinweis mit „Neu laden“. So geht nie ein veralteter oder falscher Anhang auf. Ist die Datei inzwischen verschoben oder gelöscht, sagt Quba das ebenfalls.

**Aufgeräumter Temp-Ordner**
Vorschauen und geöffnete Anhänge legt Quba in einem eigenen Arbeitsordner ab. Schließt du das Anhangsfenster, ist die Datei gleich wieder weg, beim Beenden der ganze Ordner. Nach einem Absturz oder Stromausfall räumt Quba beim nächsten Start auf. Laufen zwei Quba-Fenster gleichzeitig, löscht keines die Dateien des anderen. Anhänge, die in Excel oder Word geöffnet sind, bleiben bis zum Beenden erhalten, damit Änderungen darin nicht verloren gehen. Ein zweiter Klick auf denselben Anhang holt sein offenes Fenster nach vorn. Reste älterer Quba-Versionen im Temp-Ordner entfernt Quba, sobald sie älter als einen Tag sind.

**Neue Rechnungsansicht für CII**
ZUGFeRD- und Factur-X-Rechnungen (CII) zeigt Quba jetzt mit der Extended-Visualisierung aus Mustang 2.27. Sie stellt auch die Felder des Profils EXTENDED dar (#177). Reiter gibt es in dieser Ansicht nicht mehr. Anhänge stehen im Abschnitt „Referenzen“ und lassen sich dort anklicken, auch wenn die Rechnung nur mit `#ef=Dateiname` oder dem Dateinamen auf eine in der PDF eingebettete Datei verweist. UBL-Rechnungen behalten die bisherige Ansicht mit Reitern.

**Überblick bei vielen Tabs**
Passen nicht mehr alle Tabs in die Leiste, steht neben „+“ die Zahl der offenen Dateien, etwa „24 ▾“. Ein Klick darauf zeigt alle Tabs mit vollem Dateinamen; der aktive ist fett. Ein Klick wechselt zum Tab, „×“ schließt ihn. Ab 8 Tabs gibt es ein Suchfeld, Enter springt zum ersten Treffer. Das gilt in Visualisieren und Prüfen.

**Prüfbericht als PDF**
Im Prüfen-Bereich gibt es neben „XML-Bericht exportieren“ jetzt „PDF-Bericht exportieren“ (#207). Der PDF-Bericht ist vorerst immer deutsch, weil Mustang nur eine deutsche Vorlage mitbringt.

**Speichern mit dem Dialog des Systems**
„Visualisierung als PDF exportieren“, „Anhang speichern“ und der Download-Pfeil der PDF-Ansicht nutzen jetzt denselben Speichern-Dialog des Systems wie der Rest von Quba. Bisher kam dort ein eigener Java-Dialog. Nach dem Speichern zeigt Quba bei diesen drei und bei den Prüfberichten, wo die Datei liegt.

**Ältere Grafikchips**
Unter Einstellungen gibt es den Schalter „GPU-Sperrliste ignorieren“. Er hilft bei älteren Grafikchips wie Intel HD 4000, auf denen die Rechnungsansicht sonst sehr langsam ist. Gilt nach einem Neustart (#206).

Dabei behoben: Auch der Schalter „Hardware-Beschleunigung verwenden“ wirkte bisher nicht, weil Quba den eingebauten Browser beim Start immer mit Grafikbeschleunigung einrichtete.

**MSI-Installer**
Für Windows gibt es wieder einen MSI-Installer (`Quba-2.1.0-windows-x64.msi`). Er installiert systemweit unter `C:\Program Files\Quba` (#174).

**Neuer Installationsordner unter Linux**
Die DEB- und RPM-Pakete installieren Quba jetzt nach `/opt/Quba` statt nach `/opt/OpenIndex-Quba`. Im Anwendungsmenü steht Quba in der Gruppe „ZUGFeRD“. Wer Skripte oder Verknüpfungen auf den alten Pfad hat, muss sie anpassen.

**Trennlinie der geteilten Ansicht**
Die Trennlinie zwischen HTML/XML und PDF hat in der Mitte einen Griff und lässt sich auf einer breiteren Fläche fassen. Beim Überfahren und Ziehen färben sich Linie und Griff in der Akzentfarbe.

---

## Behobene Probleme

- Wurde Quba mit einer Datei gestartet, etwa per Doppelklick, über „Öffnen mit“ oder in der Kommandozeile mit `Quba.exe rechnung.xml`, öffnete sich seit 2.0 nur ein leeres Fenster. Jetzt öffnet Quba die Datei in Visualisieren. Ist sie schon offen, wechselt Quba zu ihrem Tab. Damit funktioniert Quba auch als Standardprogramm für XML- und PDF-Dateien (#12, #192, #173).
- „Visualisierung als PDF exportieren“ (Rechtsklick in der HTML-Ansicht) legte keine oder eine leere Datei an (#178). Seit Mustang 2.27 braucht die PDF-Erzeugung das Java-Modul `jdk.xml.dom`, das im mitgelieferten Java fehlte. Der Export brach deshalb ohne Meldung ab, ebenso der neue PDF-Prüfbericht. Das Modul ist jetzt dabei. Ist das PDF fertig, nennt Quba den Speicherort; schlägt der Export fehl, erscheint eine Fehlermeldung.
- Wurden über „+“ mehrere Dateien auf einmal geöffnet, kam die Meldung „Unknown error“ und Quba schloss sich. Jede Datei wurde in einem eigenen Thread geöffnet, und die Threads änderten die Tab-Liste gleichzeitig. Jetzt öffnet Quba die Dateien nacheinander in der gewählten Reihenfolge; geladen werden sie weiterhin parallel. Betraf Visualisieren und Prüfen.
- Bei vielen offenen Tabs verschwanden „+“ und die Lupe für die Suche aus der Tab-Leiste. Jetzt scrollen die Tabs, und beide bleiben sichtbar.
- Der Download-Pfeil in der PDF-Ansicht tat nichts. Jetzt öffnet er „Speichern unter…“ für die angezeigte PDF.
- Sicherheit: Ein Anhang im HTML-Format konnte beim Öffnen per Skript andere Dateien auf dem Rechner lesen und an fremde Server schicken, weil Quba den eingebauten Browser mit abgeschalteten Schutzfunktionen startete. Die Schutzfunktionen sind jetzt an, und HTML- oder SVG-Anhänge öffnen nicht mehr im Browser, sondern lassen sich nur speichern (#201).
- Die Rechnung erschien in der HTML-Ansicht und im PDF-Export immer auf Deutsch, auch wenn Quba auf Englisch oder Französisch eingestellt war. Jetzt folgt sie der eingestellten Sprache (#172).
- Nach einem Sprachwechsel blieben bereits geöffnete Rechnungen in der alten Sprache, bis Quba neu gestartet wurde. Jetzt wechseln sie sofort.
- Im Rechtsklick-Menü der HTML-Ansicht blieben „Zurück“, „Drucken…“ und „Seitenquelltext anzeigen“ nach einem Sprachwechsel in der Sprache, mit der Quba gestartet wurde.
- Die Beschriftungen rund um Anhänge, etwa „Anhang öffnen“ und der Titel des Speichern-Dialogs, waren immer deutsch.
- Waren zwei Rechnungen mit gleichnamigem Anhang geöffnet, konnte „Anhang öffnen“ die Datei der anderen Rechnung zeigen.
- Weicht der Name im Verweis der Rechnung vom Namen der eingebetteten Datei ab (z. B. `#ef=ElektronRapport_neu-red.pdf` gegenüber `EN16931_Elektron_ElektronRapport.pdf`), entschied bisher die Reihenfolge, welche Datei geöffnet wird. Jetzt ordnet Quba über Namensteile und Dateityp zu.
- Ließ sich ein Anhang keiner Datei zuordnen, sprang ein Klick auf „Öffnen“ nur an den Seitenanfang. Jetzt steht dort „Anhang nicht in der Datei enthalten“. In der CII-Ansicht bleibt ein Verweis wie `#ef=Dateiname`, zu dem Quba keine eingebettete Datei findet, normaler Text ohne Link.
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
