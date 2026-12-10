# Mustang Quba 2.1.0
Based on OpenIndex ZUGFeRD-Manager.

<img src="./share/icons/logo_small.svg" align="right" height="125" alt="OpenIndex Quba">

🇩🇪 Dies ist eine kostenfreie Desktop-Anwendung für Windows, MacOS & Linux zur Erstellung und Überprüfung von E-Rechnungen im ZUGFeRD-Format.

🇺🇸 This is a free desktop application for Windows, MacOS & Linux, that creates and validates ZUGFeRD invoices. Please scroll down for information about development in English language.


## Download

| Windows                                                                                                                                  | MacOS                                                                                                                                        | Linux                                                                                                                                     |
|------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------|
| <img src="./share/os-logos/windows.png" width="100" alt="Windows">                                                                       | <img src="./share/os-logos/apple.png" width="90" alt="MacOS">                                                                                | <img src="./share/os-logos/linux.png" width="100" alt="Linux">                                                                            |
| [EXE-Installer](https://github.com/ZUGFeRD/quba-viewer/releases/download/2.0.0/Quba-2.0.0-windows-x64.exe)<br>(x86_64) | [DMG-Archiv](https://github.com/ZUGFeRD/quba-viewer/releases/download/2.0.0/Quba-2.0.0-macos-arm64.dmg)<br>(M1 oder neuer) | [DEB-Installer](https://github.com/ZUGFeRD/quba-viewer/releases/download/2.0.0/Quba-2.0.0-linux-x64.deb)<br>(x86_64)    |
| [ZIP-Archiv](https://github.com/ZUGFeRD/quba-viewer/releases/download/2.0.0/Quba-2.0.0-windows-x64.zip)<br>(x86_64)    |                                                                                                                            | [RPM-Installer](https://github.com/ZUGFeRD/quba-viewer/releases/download/2.0.0/Quba-2.0.0-linux-x64.rpm)<br>(x86_64)    |
|                                                                                                                                          |                                                                                                                                              | [TAR.GZ-Archiv](https://github.com/ZUGFeRD/quba-viewer/releases/download/2.0.0/Quba-2.0.0-linux-x64.tar.gz)<br>(x86_64) |

Ältere Versionen sind in der [Release-Übersicht](https://github.com/ZUGFeRD/quba-viewer/releases) zu finden. Version 2.1 ist für Anfang/Mitte Dezember 2026 geplant, was neu ist steht in [releases/RELEASE_QUBA_2.1.md](releases/RELEASE_QUBA_2.1.md).


## Zielgruppe

Die Anwendung richtet sich an **kleine** Unternehmen, die eine einfache und möglichst unkomplizierte Lösung benötigen, um ab 2025 mit E-Rechnungen umgehen zu können.


## Wie erstellt man eine ZUGFeRD-Rechnung?

1. Erstellen Sie weiterhin wie gehabt eine Rechnung im PDF-Dateiformat - z.B. aus Microsoft Word, OpenOffice oder LibreOffice.

2. Prüfen Sie vor der PDF-Erzeugung, dass in den Export-Einstellungen (von Microsoft Word, OpenOffice, LibreOffice, etc.) die Option **PDF/A3** (PDF-Archivformat) aktiviert ist.

   **Beispiel: PDF/A Format beim PDF-Export in LibreOffice aktivieren:**

   <img src="./share/screenshots/pdfa-libreoffice.png" width="400" alt="PDF/A Format beim PDF-Export in LibreOffice aktivieren">

   **Hinweis:** *Quba* kann auch normale PDF-Dateien verarbeiten und in das PDF-Archivformat umwandeln. Dies kann aber unter Umständen zu Fehlern und ungültigen ZUGFeRD-Rechnungen führen - vor allem, wenn die Rechnungen aufwändige Gestaltungselemente enthalten oder die verwendeten Schriften nicht eingebettet sind.

3. Öffnen Sie den *Quba*, klicken Sie links auf den Bereich **"Erzeugen"** und dann oben rechts auf **"PDF wählen"**. Wählen Sie die zuvor erzeugte PDF-Datei aus und tragen Sie im *Quba* die Details zur Rechnung ein (Datum Rechnungsempfänger, Rechnungsposten, etc.).

   <img src="./share/screenshots/create-start.png" width="400" alt="Erzeugung einer ZUGFeRD-Rechnung beginnen">

4. Wenn alle Pflichteingaben vorgenommen wurden, erscheint oben rechts der Button **"E-Rechnung erzeugen"**. Klicken Sie auf den Button, wählen Sie den Speicherort der E-Rechnung aus und die ZUGFeRD-Rechnung wird als PDF-Datei auf Ihre Festplatte gespeichert.

   <img src="./share/screenshots/create-finish.png" width="400" alt="Erzeugung einer ZUGFeRD-Rechnung abschließen">

**Hinweis:** Die erzeugte ZUGFeRD-Rechnung kann wie eine normale PDF-Datei von Ihren Kunden geöffnet und angesehen werden, enthält aber auch die weiteren maschinenlesbare Informationen, welche Sie im *Quba* eingetragen haben.


## Wie prüft man eine ZUGFeRD-Rechnung?

Sie können und sollten Ihre eigenen erzeugten E-Rechnungen sowie auch von Anderen erhaltene E-Rechnungen prüfen, um mögliche Probleme mit dem Finanzamt im späteren Verlaufe zu vermeiden.

1. Öffnen Sie den *Quba*, klicken Sie links auf den Bereich **"Prüfen"** und dann oben rechts auf **"E-Rechnung wählen"**. Wählen Sie eine eigene oder fremde E-Rechnung zur Prüfung aus.

   <img src="./share/screenshots/verify-start.png" width="400" alt="Prüfung einer ZUGFeRD-Rechnung beginnen">

2. Der *Quba* wird die in der E-Rechnung enthaltenen maschinenlesbaren Daten auslesen, auf Gültigkeit prüfen und Ihnen eine Zusammenfassung von ggf. enthaltenen Fehlern anzeigen.

   <img src="./share/screenshots/verify-summary.png" width="400" alt="Zusammenfassung zur Prüfung einer ZUGFeRD-Rechnung">

3. Auf der rechten Seite können Sie sich neben der PDF-Ansicht auch die maschinenlesbaren Daten in aufbereiteter Form oder im XML-Format anzeigen lassen.

   <img src="./share/screenshots/verify-details.png" width="400" alt="Details zum Inhalt einer ZUGFeRD-Rechnung">


## Lizenzbedingungen

Die Software steht kostenfrei unter den Bedingungen der [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0.html) zur Verfügung (Open Source). Die Autoren übernehmen keinerlei Haftung für eventuelle Schäden, die aus der Nutzung dieser Software resultieren.

Hinweise zu enthaltenen Komponenten Dritter finden sich in [NOTICE](NOTICE), [THIRD-PARTY-NOTICES.txt](THIRD-PARTY-NOTICES.txt) und im Ordner [licenses](licenses/). Nach einer Aktualisierung von Abhängigkeiten sollte `THIRD-PARTY-NOTICES.txt` mit `./gradlew :Quba:generateLicenseReport` neu erzeugt und aus `manager/build/reports/dependency-license/` ins Projektverzeichnis kopiert werden.


## 🇺🇸 Information about development 🇺🇸

The application is written in [Kotlin / JVM](https://kotlinlang.org/) using [Compose Multiplatform for desktop applications](https://www.jetbrains.com/compose-multiplatform/). Common and JVM related code is separated, to make a future port to other platforms hopefully as easy as possible.


<details>
<summary>2.1.0 xx.xx.xxxx</summary> 
- #12 #192 #173
- #172 visualization now follows the selected application language (also for the PDF export)
- #192 be able to open from command line
- #174 MSI installer
- #177 extended visualization for CII invoices
- #178 export of the visualization as PDF works again in the installed app and reports failures
- #206 setting to ignore the GPU blocklist (older graphics chips)
- #207 export the validation report as PDF
- list of all open tabs when they no longer fit into the tab bar
- fix: opening several files at once closed the app ("Unknown error")
- fix: + and search disappeared from the tab bar with many tabs
- fix: download button of the PDF view did nothing
- fix: attachments referenced as #ef=... were not clickable in the new CII view


</details>

<details>
<summary>2.0.0 15.10.2026</summary> 
- now based on Kotlin, instead of electron
- now based directly on Mustangproject
- supports creation of Factur-X/ZUGFeRD files, if a PDF/A basis file is present,
- now also supports offline validation 


</details>
<details>
<summary>1.5.1 09.11.2025</summary> 
- updated `electron` and `form-data` packages (#154)
- fix window management for MacOS (#155)
- #156 fix double apostrophe characters
- #27 multiple discounts per line item (BT-147)
- #29 fix attachment preview (images/PDFs)
- #49 fix date not displayed (BT-72)
- #134 fix BT-72 (contributed by SemikolonDEV)
- #93 translation not switched completely on runtime 

The application requires the [Jetbrains JDK (bundled with JCEF)](https://github.com/JetBrains/JetBrainsRuntime). Other JDK's won't work. 

-  Download the *Jetbrains JDK* for your operating system via:

   ```bash
   ./init-jdk.sh
   ```
   
   This command downloads and extracts the *Jetbrains JDK* into the `jdk` folder and creates an `env.sh` file with preconfigured environment variables. 

-  Load environment variables for *Jetbrains JDK* via:

   ```bash
   source env.sh
   ```
   
   In case you are using an IDE for development, make sure to register the downloaded JDK within your IDE properly.
   Without `env.sh` (e.g. on Windows), set `JAVA_HOME` to the JDK or put `org.gradle.java.home=<path to JDK>` into your personal `~/.gradle/gradle.properties`. Please don't commit a local JDK path to the project.

-  Clean the development environment from previous builds via:

   ```bash
   ./gradlew clean
   ```

-  Compile and run the application with the downloaded JDK via:

   ```bash
   ./gradlew run
   ```

-  Create the application with a stripped down JRE via:

   ```bash
   ./gradlew createDistributable
   ```
   
   Generated files are written into the `manager/build/compose/binaries/main/app` folder.

-  Compile and run the application with a stripped down JRE via:

   ```bash
   ./gradlew runDistributable
   ```

-  Package the application with a stripped down JRE for the current operating system via:

   ```bash
   ./gradlew bundle
   ```
   
   Generated files are written into the `build` folder.
   On Windows, choose the installer with `-PwindowsInstaller=exe` (the default, per-user installation) or `-PwindowsInstaller=msi` (system-wide under `C:\Program Files\Quba`):

   ```powershell
   .\gradlew.bat :Quba:bundle -PwindowsInstaller=exe
   .\gradlew.bat :Quba:bundle -PwindowsInstaller=msi
   ```

   To build only the selected installer, replace `bundle` with `bundleWindowsInstaller`. The Windows ZIP archive is also created by `bundle`.


### Translations

The application is developed in English and translated into German and French. Translation into other languages are pretty straightforward. Please get in contact with us, if you like to translate the application into another language or help out with existing translations.


### Third party components

The application relies on the [Mustang Project](https://www.mustangproject.org) and its [Open Source library and validation tool](https://github.com/ZUGFeRD/mustangproject).
