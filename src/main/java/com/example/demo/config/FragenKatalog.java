package com.example.demo.config;

import java.util.ArrayList;
import java.util.List;

import com.example.demo.model.Antwortoption;
import com.example.demo.model.Frage;
import com.example.demo.model.Kategorie;

/**
 * Statischer Katalog aller Quizfragen (5 Kategorien) mit Antwortoptionen und Erklärungen.
 * Wird vom {@link DataSeeder} beim ersten Start in die Datenbank geschrieben.
 */
public final class FragenKatalog {

    private FragenKatalog() {
    }

    public static List<Frage> alleFragen() {
        Kategorie miete = new Kategorie("Miete & Wohnung");
        Kategorie haushalt = new Kategorie("Haushalt & Finanzen");
        Kategorie recht = new Kategorie("Recht & Pflichten");
        Kategorie ernaehrung = new Kategorie("Ernährung & Kochen");
        Kategorie gesundheit = new Kategorie("Gesundheit & Hilfe");

        List<Frage> fragen = new ArrayList<>();

        // ==========================================
        // 1. MIETE & WOHNUNG (15 Fragen)
        // ==========================================
        fragen.add(createFrage(
                "Wie hoch darf die Mietkaution gesetzlich maximal sein?",
                "In Deutschland beträgt die gesetzliche Höchstgrenze für die Kaution drei Nettokaltmieten.",
                "Die Hälfte der Bruttomiete",
                "Drei Nettokaltmieten",
                "Sechs Warmmieten",
                "Eine Monatsmiete ohne Limit",
                1, 20, miete));

        fragen.add(createFrage(
                "In wie vielen Raten darfst du die Mietkaution gesetzlich zahlen?",
                "Mieter dürfen die Kaution in drei gleichen monatlichen Teilzahlungen leisten – die erste zu Beginn des Mietverhältnisses.",
                "Nur auf einmal vor Schlüsselübergabe",
                "In bis zu drei gleichen Monatsraten",
                "In zwölf Monatsraten",
                "Erst nach dem Auszug",
                1, 20, miete));

        fragen.add(createFrage(
                "Was ist der Unterschied zwischen Kaltmiete und Warmmiete?",
                "Die Kaltmiete ist die reine Miete für den Wohnraum, die Warmmiete enthält zusätzlich die Nebenkosten-Vorauszahlungen.",
                "Kaltmiete gilt nur im Winter",
                "Warmmiete enthält immer Strom und Internet",
                "Warmmiete = Kaltmiete plus Betriebskosten-Vorauszahlung",
                "Es gibt keinen Unterschied",
                2, 20, miete));

        fragen.add(createFrage(
                "Wofür ist ein Wohnungsübergabeprotokoll beim Einzug wichtig?",
                "Es hält vorhandene Mängel und Zählerstände fest, damit du beim Auszug nicht für alte Schäden haftest.",
                "Es ersetzt den Mietvertrag",
                "Es dokumentiert Vorschäden und Zählerstände beim Einzug",
                "Es ist nur für Gewerberäume nötig",
                "Es regelt die Hausordnung",
                1, 20, miete));

        fragen.add(createFrage(
                "Innerhalb welcher Frist musst du dich nach dem Einzug beim Einwohnermeldeamt ummelden?",
                "Nach dem Bundesmeldegesetz beträgt die Meldefrist zwei Wochen nach dem Einzug.",
                "Innerhalb von 24 Stunden",
                "Innerhalb von zwei Wochen",
                "Innerhalb von drei Monaten",
                "Erst bei der Steuererklärung",
                1, 20, miete));

        fragen.add(createFrage(
                "Was braucht der Vermieter oft zusätzlich zum Mietvertrag oder zur Besichtigung?",
                "Häufig werden Einkommensnachweise (z. B. Gehaltsabrechnungen oder Bürgschaft) und eine SCHUFA-Auskunft verlangt.",
                "Einen Führerschein für Lkw",
                "Einkommensnachweise und oft eine SCHUFA-Auskunft",
                "Den eigenen Impfpass",
                "Einen Handelsregisterauszug",
                1, 20, miete));

        fragen.add(createFrage(
                "Welche gesetzliche Kündigungsfrist gilt für Mieter bei einem unbefristeten Mietvertrag in der Regel?",
                "Für Mieter gilt grundsätzlich eine Kündigungsfrist von drei Monaten zum Monatsende.",
                "Zwei Wochen zum Monatsende",
                "Drei Monate zum Monatsende",
                "Sechs Monate zum Jahresende",
                "Ein Jahr zum Quartalsende",
                1, 20, miete));

        fragen.add(createFrage(
                "Wie muss eine Kündigung des Mietvertrags formal erfolgen?",
                "Eine Kündigung muss schriftlich und eigenhändig unterschrieben sein – eine E-Mail oder WhatsApp-Nachricht reicht nicht.",
                "Per WhatsApp an den Vermieter",
                "Schriftlich mit eigenhändiger Unterschrift",
                "Mündlich beim Hausmeister",
                "Nur über ein Online-Portal",
                1, 20, miete));

        fragen.add(createFrage(
                "Wie viel Zeit hat der Vermieter nach Auszug und Rückgabe in der Regel zur Kautionsabrechnung?",
                "Üblich ist eine Prüf- und Abrechnungsfrist von meist drei bis sechs Monaten – je nach noch offenen Nebenkosten.",
                "Spätestens am nächsten Tag",
                "Meist rund drei bis sechs Monate (abhängig von Nebenkosten)",
                "Genau zehn Jahre",
                "Die Kaution verfällt beim Auszug",
                1, 20, miete));

        fragen.add(createFrage(
                "Was solltest du tun, wenn in der Wohnung ein Schimmelproblem oder Rohrbruch entsteht?",
                "Schäden sofort dem Vermieter melden, Fotos machen und nach Möglichkeit Folgeschäden begrenzen.",
                "Warten bis zur nächsten Nebenkostenabrechnung",
                "Sofort melden, dokumentieren und Folgeschäden vermeiden",
                "Einfach überstreichen und nichts sagen",
                "Die Miete sofort ohne Rücksprache auf null setzen",
                1, 20, miete));

        fragen.add(createFrage(
                "Darfst du ohne Erlaubnis des Vermieters eine Wand durchbrechen oder das Bad komplett umbauen?",
                "Bauliche Veränderungen greifen in die Substanz ein und erfordern vorher die Zustimmung des Vermieters.",
                "Ja, in der eigenen Wohnung ist alles erlaubt",
                "Nein, dafür brauchst du in der Regel die Zustimmung des Vermieters",
                "Nur an Feiertagen",
                "Nur wenn der Nachbar zustimmt",
                1, 20, miete));

        fragen.add(createFrage(
                "Was ist eine 'Wohnungsgeberbestätigung'?",
                "Die Bestätigung des Vermieters oder Wohnungsgebers über deinen Einzug, die du für die Anmeldung beim Einwohnermeldeamt brauchst.",
                "Eine Rechnung für den Umzugswagen",
                "Die Vermieter-Bescheinigung über den Einzug für die Meldebehörde",
                "Ein Vertrag über den Stromtarif",
                "Eine Bescheinigung über bezahlte Müllgebühren",
                1, 20, miete));

        fragen.add(createFrage(
                "Wie lange hat der Vermieter Zeit, eine Nebenkostenabrechnung zuzustellen?",
                "Die Abrechnung muss spätestens zwölf Monate nach Ende des jeweiligen Abrechnungszeitraums beim Mieter eingehen.",
                "Innerhalb von 14 Tagen",
                "Spätestens zwölf Monate nach Ende des Abrechnungszeitraums",
                "Innerhalb von drei Jahren",
                "Es gibt keine Frist",
                1, 20, miete));

        fragen.add(createFrage(
                "Was ist ein Staffelmietvertrag?",
                "Ein Mietvertrag, in dem Mieterhöhungen in festen Beträgen oder Prozentsätzen zu bestimmten Zeitpunkten im Voraus festgelegt sind.",
                "Ein Vertrag für möblierte Ferienzimmer",
                "Ein Vertrag mit vorab festgelegten Mieterhöhungsschritten",
                "Ein Vertrag nur für Studentenwohnheime",
                "Ein Vertrag ohne Kündigungsfrist",
                1, 20, miete));

        fragen.add(createFrage(
                "Was solltest du bei der Wohnungsübergabe beim Auszug unbedingt notieren und unterschreiben lassen?",
                "Zählerstände (Strom, Gas, Wasser), Schlüsselanzahl, eventuelle Mängel und das Datum – beide Seiten unterschreiben.",
                "Nur den Namen des Schlüsseldienstes",
                "Zählerstände, Schlüsselanzahl, Zustand und Unterschriften beider Seiten",
                "Nur die neue Telefonnummer",
                "Gar nichts, ein Handschlag genügt immer",
                1, 20, miete));

        // ==========================================
        // 2. HAUSHALT & FINANZEN (15 Fragen)
        // ==========================================
        fragen.add(createFrage(
                "In welche Tonne gehört in der Regel Glasverpackung (ohne Pfand)?",
                "Einwegglas gehört in den Glascontainer (meist getrennt nach Weiß-, Braun- und Grünglas).",
                "Biomüll",
                "Restmüll",
                "Glascontainer",
                "Altpapier",
                2, 15, haushalt));

        fragen.add(createFrage(
                "Welche Kosten gehören typischerweise zu den Nebenkosten (Betriebskosten)?",
                "Müllabfuhr, Wasser/Abwasser und Gebäudeversicherung sind klassische umlagefähige Betriebskosten.",
                "Müllabfuhr und Wasser/Abwasser",
                "Eigene Ratenzahlung für das Sofa",
                "Persönlicher Netflix-Account",
                "Handyvertrag",
                0, 20, haushalt));

        fragen.add(createFrage(
                "Wofür ist eine private Haftpflichtversicherung im Alltag besonders wichtig?",
                "Sie übernimmt Kosten, wenn du anderen versehentlich einen Personen-, Sach- oder Mietschaden zufügst.",
                "Wenn dein eigenes Handy kaputtgeht",
                "Wenn du versehentlich fremdes Eigentum beschädigst oder jemanden verletzt",
                "Für die jährliche Stromabrechnung",
                "Für den Kauf neuer Möbel",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Was ist ein 'Dauerauftrag' beim Online-Banking?",
                "Eine automatische, regelmäßige Überweisung eines festen Betrags – ideal für die monatliche Miete.",
                "Eine einmalige Barabhebung",
                "Eine regelmäßige automatische Überweisung eines festen Betrags",
                "Ein Kreditvertrag",
                "Eine Sperrung der Karte",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Wie viel Prozent des Nettoeinkommens gilt als Faustregel für die maximale Warmmiete?",
                "Als gesunde Faustregel gilt, dass die Warmmiete möglichst nicht mehr als rund 30 bis 35 % des Nettoeinkommens ausmachen sollte.",
                "Etwa 30 bis 35 %",
                "Mindestens 75 %",
                "Genau 5 %",
                "90 % sind problemlos",
                0, 20, haushalt));

        fragen.add(createFrage(
                "Was ist ein 'Notgroschen'?",
                "Eine leicht verfügbare Geldreserve (z. B. auf einem Tagesgeldkonto) für unvorhergesehene Ausgaben wie defekte Geräte oder Reparaturen.",
                "Ein zinsloser Kredit vom Nachbarn",
                "Eine schnelle Geldreserve für unerwartete Ausgaben",
                "Das Geld für den Jahresurlaub",
                "Ein fest angelegtes Sparbuch mit 10 Jahren Sperrfrist",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Was unterscheidet eine 'Lastschrift' (SEPA-Lastschriftmandat) von einer Überweisung?",
                "Bei einer Lastschrift zieht der Zahlungsempfänger den Betrag nach deiner Erlaubnis selbst ein, statt dass du ihn aktiv anweist.",
                "Bei der Lastschrift gibt es kein Konto",
                "Der Empfänger bucht nach Erlaubnis ab; bei der Überweisung stößt du an",
                "Lastschriften funktionieren nur mit Bargeld",
                "Es gibt keinen Unterschied",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Was ist der Vorteil eines 'Tagesgeldkontos' gegenüber dem normalen Girokonto?",
                "Auf dem Tagesgeldkonto liegt Geld getrennt vom Alltagskonto und ist jederzeit verfügbar – oft mit Zinsen.",
                "Man kann damit direkt an der Supermarktkasse bezahlen",
                "Geld liegt getrennt, bleibt flexibel verfügbar und bringt oft Zinsen",
                "Es ersetzt den Mietvertrag",
                "Es verhindert jede Überweisung dauerhaft",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Warum ist ein 'Dispokredit' (Überziehungskredit) für längere Schulden ungeeignet?",
                "Dispozinsen sind meist deutlich höher als bei normalen Ratenkrediten – er ist nur für kurzfristige Engpässe gedacht.",
                "Weil er keine Zinsen kostet",
                "Weil Dispozinsen meist sehr hoch sind",
                "Weil man ihn nicht zurückzahlen muss",
                "Weil er nur für Firmen gilt",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Was gehört in den Gelben Sack bzw. die Gelbe Tonne?",
                "Verkaufsverpackungen aus Kunststoff, Metall und Verbundstoffen (z. B. Joghurtbecher, Konservendosen, Milchtüten).",
                "Alte Kleidung und Schuhe",
                "Leichtverpackungen aus Kunststoff, Metall und Verbundstoffen",
                "Bauschutt und Fliesen",
                "Batterien und Elektroschrott",
                1, 15, haushalt));

        fragen.add(createFrage(
                "Wohin gehören alte Batterien und Akkus?",
                "Sie dürfen nicht in den Hausmüll, sondern gehören in Sammelboxen (z. B. im Handel) oder zum Wertstoffhof.",
                "In den Biomüll",
                "In Sammelboxen im Handel oder zum Wertstoffhof",
                "In den Glascontainer",
                "Einfach in den Hof werfen",
                1, 15, haushalt));

        fragen.add(createFrage(
                "Was ist der Unterschied zwischen Bruttoeinkommen und Nettoeinkommen?",
                "Brutto ist der Verdienst vor Abzügen; Netto ist das, was nach Steuern und Sozialabgaben auf deinem Konto ankommt.",
                "Netto ist immer höher als Brutto",
                "Brutto ist vor Abzügen, Netto ist der Auszahlungsbetrag danach",
                "Brutto gilt nur für Teilzeit",
                "Netto ist nur das Weihnachtsgeld",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Was hilft am besten, um den Überblick über monatliche Fixkosten und Ausgaben zu behalten?",
                "Ein einfaches Haushaltsbuch oder eine Monatsübersicht mit Fixkosten (Miete, Strom, Verträge) und variablem Budget.",
                "Rechnungen ungeöffnet stapeln",
                "Fixkosten und variable Ausgaben monatlich erfassen und vergleichen",
                "Nur noch mit Kreditkarte ohne Limit zahlen",
                "Kontoauszüge nie prüfen",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Warum sollte man Kontoauszüge und Abrechnungen regelmäßig prüfen?",
                "Um Fehlbuchungen, doppelte Abbuchungen, unberechtigte Abos oder unklare Nebenkosten früh zu erkennen.",
                "Weil die Bank sonst das Konto löscht",
                "Um Fehlbuchungen oder unerwünschte Abbuchungen früh zu entdecken",
                "Nur für die Müllabfuhr",
                "Das ist gesetzlich verboten",
                1, 20, haushalt));

        fragen.add(createFrage(
                "Was ist eine 'Hausratversicherung'?",
                "Sie versichert dein eigenes bewegliches Eigentum in der Wohnung (z. B. Möbel, Elektronik, Kleidung) gegen Gefahren wie Feuer oder Leitungswasser.",
                "Eine Versicherung für das Auto des Nachbarn",
                "Schutz für das eigene Wohnungsinventar bei bestimmten Schäden",
                "Eine Krankenversicherung",
                "Eine Rentenversicherung",
                1, 20, haushalt));

        // ==========================================
        // 3. RECHT & PFLICHTEN (15 Fragen)
        // ==========================================
        fragen.add(createFrage(
                "Was gilt beim Rundfunkbeitrag, wenn du eine eigene Wohnung beziehst?",
                "Pro Wohnung fällt grundsätzlich ein Rundfunkbeitrag an – unabhängig von der Anzahl der Geräte.",
                "Es zahlt jede Person einzeln pro Gerät",
                "Es fällt pro Wohnung ein Beitrag an",
                "Studierende und Azubis zahlen immer doppelt",
                "Der Beitrag gilt nur mit Fernseher",
                1, 20, recht));

        fragen.add(createFrage(
                "Wann gelten in den meisten Hausordnungen und Landesgesetzen die allgemeinen Ruhezeiten (Nachtruhe)?",
                "In der Regel gilt die Nachtruhe von 22:00 Uhr bis 06:00 Uhr – dann muss Zimmerlautstärke eingehalten werden.",
                "Von 18:00 bis 08:00 Uhr",
                "Von 22:00 bis 06:00 Uhr",
                "Nur am Sonntag",
                "Gar nicht in Großstädten",
                1, 15, recht));

        fragen.add(createFrage(
                "Darf der Vermieter ohne Ankündigung einfach mit seinem Schlüssel deine Wohnung betreten?",
                "Nein, das wäre Hausfriedensbruch – Besichtigungen müssen rechtzeitig angekündigt und abgestimmt werden.",
                "Ja, einmal pro Woche zur Kontrolle",
                "Nein, Zutritt ist nur nach rechtzeitiger Ankündigung oder im akuten Notfall erlaubt",
                "Ja, wenn man nicht zu Hause ist",
                "Nur am Wochenende",
                1, 20, recht));

        fragen.add(createFrage(
                "Wie lange gilt für Online-Käufe innerhalb der EU in der Regel das gesetzliche Widerrufsrecht?",
                "Verbraucher können Online-Bestellungen meist innerhalb von 14 Tagen ohne Angabe von Gründen widerrufen.",
                "24 Stunden",
                "14 Tage",
                "6 Monate",
                "Es gibt kein Widerrufsrecht",
                1, 15, recht));

        fragen.add(createFrage(
                "Was ist ein 'Abo-Falle'-Risiko bei kostenlosen Testversionen im Internet?",
                "Wenn man nicht rechtzeitig vor Ablauf des Testzeitraums kündigt, verlängert sich das Angebot oft kostenpflichtig.",
                "Testversionen enden immer automatisch ohne Kosten",
                "Bei fehlender rechtzeitiger Kündigung kann ein kostenpflichtiges Abo entstehen",
                "Widerruf ist bei Testversionen immer ausgeschlossen",
                "Man bekommt automatisch Geld zurück",
                1, 20, recht));

        fragen.add(createFrage(
                "Was bedeutet 'Hausordnung' in einem Mehrfamilienhaus?",
                "Regeln für das Zusammenleben im Haus – etwa zu Ruhezeiten, Treppenhausreinigung, Mülltonnen oder Fahrradabstellplätzen.",
                "Ein Gesetz nur für Behörden",
                "Regeln für das Zusammenleben und gemeinsame Flächen im Haus",
                "Ein Kaufvertrag für die Wohnung",
                "Ein Stromtarif",
                1, 20, recht));

        fragen.add(createFrage(
                "Ab welchem Alter ist man in Deutschland in der Regel voll geschäftsfähig?",
                "Mit Vollendung des 18. Lebensjahres (Volljährigkeit) ist man grundsätzlich unbeschränkt geschäftsfähig.",
                "Mit 14 Jahren",
                "Mit 18 Jahren",
                "Mit 21 Jahren",
                "Mit 25 Jahren",
                1, 15, recht));

        fragen.add(createFrage(
                "Was solltest du tun, wenn du eine Mahnung oder einen Mahnbescheid erhältst, die du für fehlerhaft hältst?",
                "Nicht einfach ignorieren, sondern den Sachverhalt prüfen und fristgerecht schriftlich widersprechen bzw. klären.",
                "Briefe ungeöffnet wegwerfen",
                "Fristen beachten, prüfen und gegebenenfalls fristgerecht widersprechen",
                "Den Postboten anzeigen",
                "Sofort das doppelte Geld überweisen",
                1, 20, recht));

        fragen.add(createFrage(
                "Was gilt an Sonn- und Feiertagen oft für laute Arbeiten wie Bohren oder Rasenmähen?",
                "An Sonn- und gesetzlichen Feiertagen gilt meist ganztägige Ruhe – laute Arbeiten sind in der Regel unzulässig.",
                "Es gilt volle Lautstärke den ganzen Tag",
                "Es gilt in der Regel ganztägige Sonn- und Feiertagsruhe",
                "Nur zwischen 12 und 13 Uhr ist Ruhe",
                "Gilt nur für Autos",
                1, 15, recht));

        fragen.add(createFrage(
                "Warum ist es wichtig, Verträge und Kündigungsfristen vor dem Abschluss zu lesen?",
                "Damit du Mindestlaufzeiten, Kündigungsfristen und Folgekosten kennst und nicht in unerwünschte Laufzeiten rutschst.",
                "Verträge haben nie Fristen",
                "Um Laufzeiten, Kündigungsfristen und Kosten im Blick zu behalten",
                "Nur für Mietverträge relevant",
                "Weil man Verträge nicht kündigen kann",
                1, 20, recht));

        fragen.add(createFrage(
                "Was bedeutet 'Gewährleistung' (Mängelhaftung) beim Kauf neuer Ware?",
                "Der Händler steht dafür ein, dass die Ware bei Übergabe frei von Sachmängeln ist – gesetzlich meist zwei Jahre bei Neuware.",
                "Freiwillige Zusatzleistung des Herstellers ohne Gesetz",
                "Gesetzliche Pflicht des Verkäufers bei Mängeln (bei Neuware meist 2 Jahre)",
                "Gilt nur für Lebensmittel",
                "Gilt nur bei Barzahlung",
                1, 20, recht));

        fragen.add(createFrage(
                "Was ist der Unterschied zwischen gesetzlicher 'Gewährleistung' und 'Garantie'?",
                "Gewährleistung ist gesetzlich geregelt; eine Garantie ist ein freiwilliges Versprechen (z. B. vom Hersteller) mit eigenen Bedingungen.",
                "Garantie ist gesetzlich vorgeschrieben, Gewährleistung freiwillig",
                "Gewährleistung ist gesetzlich; Garantie ist ein freiwilliges Zusatzversprechen",
                "Beides ist exakt dasselbe Wort für dieselbe Regelung",
                "Garantie gilt nur für Kleidung",
                1, 20, recht));

        fragen.add(createFrage(
                "Darfst du einfach das WLAN des Nachbarn ohne Erlaubnis mitnutzen?",
                "Nein, das unbefugte Mitnutzen fremder Netzwerke bzw. Zugänge ist rechtlich problematisch und kann Folgen haben.",
                "Ja, offene Signale gehören allen",
                "Nein, ohne Erlaubnis ist das unzulässig",
                "Ja, solange es langsam ist",
                "Nur nachts",
                1, 20, recht));

        fragen.add(createFrage(
                "Warum sollte man wichtige Dokumente (Mietvertrag, Ausweis-Kopie, Versicherungen, Gehaltsnachweise) geordnet aufbewahren?",
                "Bei Behörden, Wohnungsbewerbungen, Versicherungsfällen oder Kündigungen sind sie schnell griffbereit und nachweisbar.",
                "Damit sie schneller vergilben",
                "Damit Nachweise und Fristen im Ernstfall schnell greifbar sind",
                "Nur für Steuerberater",
                "Ist nur für Firmen sinnvoll",
                1, 20, recht));

        fragen.add(createFrage(
                "Was ist beim Abschluss eines Handy- oder Internetvertrags besonders wichtig zu prüfen?",
                "Mindestvertragslaufzeit, Kündigungsfrist, Datenvolumen/Geschwindigkeit und Kosten nach Ablauf von Aktionsrabatten.",
                "Nur die Farbe des Routers",
                "Laufzeit, Kündigungsfrist und Preise nach Rabattende",
                "Ob der Vertrag vererbbar ist",
                "Nur die Vorwahl",
                1, 20, recht));

        // ==========================================
        // 4. ERNÄHRUNG & KOCHEN (15 Fragen)
        // ==========================================
        fragen.add(createFrage(
                "Warum sollte man beim Kochen mit Wasser einen Deckel auf den Topf legen?",
                "Mit Deckel kocht das Wasser schneller und man spart bis zu zwei Drittel Energie.",
                "Damit das Wasser nicht überläuft",
                "Es spart viel Energie und verkürzt die Kochzeit deutlich",
                "Weil der Topf sonst rostet",
                "Das hat keinen Effekt",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Wie lagert man Kartoffeln und Zwiebeln am besten?",
                "Kühl, dunkel und trocken – nicht im Kühlschrank, da Kälte Stärke in Zucker umwandelt.",
                "Im Gefrierfach",
                "Kühl, dunkel und trocken außerhalb des Kühlschranks",
                "Direkt neben dem Backofen",
                "Im Wasserbad",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Woran erkennst du, ob ein rohes Ei noch frisch ist?",
                "Im Wasserglas sinkt ein frisches Ei zu Boden; ein altes Ei schwimmt durch die vergrößerte Luftkammer oben.",
                "Es leuchtet im Dunkeln",
                "Im Glas Wasser bleibt es unten liegen, alte Eier steigen nach oben",
                "Es klappert beim Schütteln wie ein Stein",
                "Die Schale wird blau",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Was bedeutet 'Mindesthaltbarkeitsdatum (MHD)' auf Lebensmitteln?",
                "Bis zu diesem Datum garantiert der Hersteller Qualität und Geschmack – danach sind viele Produkte noch einwandfrei genießbar.",
                "Ab diesem Tag ist das Lebensmittel sofort giftig",
                "Garantierte Qualität bis zum Datum – danach oft noch länger genießbar",
                "Das Datum der Herstellung",
                "Der Tag, an dem der Supermarkt schließt",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Was ist der Unterschied zwischen 'Mindesthaltbarkeitsdatum' und 'Verbrauchsdatum'?",
                "Das Verbrauchsdatum steht auf leicht verderblichen Waren (z. B. Hackfleisch, Geflügel) und sollte aus Gesundheitsschutz nicht überschritten werden.",
                "Es gibt keinen Unterschied",
                "Verbrauchsdatum gilt für leicht Verderbliches und ist eine Sicherheitsgrenze",
                "MHD gilt nur für Tiefkühlkost",
                "Verbrauchsdatum gilt nur für Getränke",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Wo im Kühlschrank ist es typischerweise am kältesten?",
                "Meist ganz unten über dem Gemüsefach bzw. an der Rückwand – ideal für Fleisch, Fisch und Milchprodukte.",
                "In der Türablage",
                "Meist unten über dem Gemüsefach bzw. hinten",
                "Ganz oben an der Tür",
                "Im Gemüsefach selbst",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Welche Temperatur hat ein Kühlschrank im Alltag idealerweise?",
                "Etwa 4 bis 7 °C sorgen dafür, dass Lebensmittel lange frisch bleiben und Keime langsamer wachsen.",
                "18 °C",
                "Etwa 4 bis 7 °C",
                "-10 °C",
                "12 bis 15 °C",
                1, 15, ernaehrung));

        fragen.add(createFrage(
                "Was hilft, Lebensmittelverschwendung im Alltag zu reduzieren?",
                "Einkaufsliste schreiben, Vorräte vor dem Einkauf prüfen, Reste einplanen und Portionen anpassen.",
                "Immer spontan ohne Plan einkaufen",
                "Einkaufsliste nutzen, Vorräte prüfen und Reste verplanen",
                "Frische Ware immer sofort einfrieren und vergessen",
                "Nur Großpackungen kaufen",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Warum sollte man rohes Fleisch oder Geflügel getrennt von Salat und Rohkost zubereiten?",
                "Um Kreuzkontamination mit Keimen (z. B. Salmonellen oder Campylobacter) auf verzehrfertige Lebensmittel zu vermeiden.",
                "Damit der Salat nicht nach Gewürzen schmeckt",
                "Um Keime von rohem Fleisch auf Rohkost zu vermeiden",
                "Weil Schneidebretter sonst brechen",
                "Nur aus optischen Gründen",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Was bedeutet 'Meal-Prep' beim Kochen?",
                "Das gezielte Vorbereiten oder Vorkochen von Mahlzeiten oder Zutaten für die nächsten Tage.",
                "Ein spezielles Küchengerät",
                "Gezieltes Vorbereiten oder Vorkochen von Mahlzeiten für mehrere Tage",
                "Eine Diät ohne Kohlenhydrate",
                "Das Reinigen des Backofens",
                1, 15, ernaehrung));

        fragen.add(createFrage(
                "Welche Nährstoffgruppe liefert dem Körper vor allem schnelle Energie für Gehirn und Muskeln?",
                "Kohlenhydrate (z. B. aus Vollkornprodukten, Haferflocken, Kartoffeln oder Obst) sind wichtige Energielieferanten.",
                "Kohlenhydrate",
                "Wasser",
                "Spurenelemente",
                "Ballaststoffe allein",
                0, 20, ernaehrung));

        fragen.add(createFrage(
                "Warum ist ausreichend Trinken (vor allem Wasser oder ungesüßter Tee) im Alltag wichtig?",
                "Wasser unterstützt Kreislauf, Konzentration, Stoffwechsel und Temperaturregulation.",
                "Es ersetzt den Schlaf",
                "Es unterstützt Konzentration, Kreislauf und Körperfunktionen",
                "Es macht Mahlzeiten überflüssig",
                "Nur bei Sport über 30 °C nötig",
                1, 15, ernaehrung));

        fragen.add(createFrage(
                "Was sollte man tun, wenn ein Lebensmittel stark unangenehm riecht, verfärbt ist oder Schimmel zeigt?",
                "Bei Schimmel auf weichen Lebensmitteln oder klarem Verderb entsorgen – Schimmelgeflecht durchzieht oft mehr als sichtbar ist.",
                "Den Schimmel nur abpusten und essen",
                "Im Zweifel entsorgen – besonders bei Schimmel oder Verfall",
                "Mit Zitronensaft abwaschen und einfrieren",
                "An Haustiere verfüttern",
                1, 20, ernaehrung));

        fragen.add(createFrage(
                "Wie lässt sich Fettbrand in der Pfanne auf keinen Fall löschen?",
                "Niemals mit Wasser! Wasser verdampft schlagartig und reißt brennendes Fett als Stichflamme nach oben.",
                "Mit einem passenden Deckel oder Löschdecke",
                "Niemals mit Wasser löschen",
                "Herdplatte ausschalten",
                "Deckel vorsichtig auflegen",
                1, 15, ernaehrung));

        fragen.add(createFrage(
                "Warum sind Hülsenfrüchte (wie Linsen, Bohnen oder Kichererbsen) eine gute Ergänzung beim Kochen?",
                "Sie liefern pflanzliches Eiweiß, Ballaststoffe und Mineralstoffe und sind oft preiswert und lange haltbar.",
                "Sie enthalten keinerlei Nährstoffe",
                "Sie liefern pflanzliches Eiweiß, Ballaststoffe und sind lange haltbar",
                "Sie müssen nie gekocht werden",
                "Sie ersetzen jede Form von Flüssigkeit",
                1, 20, ernaehrung));

        // ==========================================
        // 5. GESUNDHEIT & HILFE (15 Fragen)
        // ==========================================
        fragen.add(createFrage(
                "Wann brauchst du beim Arztbesuch in Deutschland deine elektronische Gesundheitskarte (eGK)?",
                "Bei jedem Arzt- oder Zahnarztbesuch als Nachweis deiner Krankenversicherung.",
                "Nur bei Operationen",
                "Bei jedem Arzt- und Zahnarztbesuch",
                "Nur in der Apotheke",
                "Nur im Ausland",
                1, 15, gesundheit));

        fragen.add(createFrage(
                "Wohin kannst du dich wenden, wenn du dich in einer akuten seelischen Krise befindest und sofort jemanden zum Reden brauchst?",
                "Die TelefonSeelsorge ist rund um die Uhr kostenlos und anonym unter 0800 111 0 111 oder 0800 111 0 222 erreichbar.",
                "TelefonSeelsorge (0800 111 0 111 / 0800 111 0 222)",
                "Einwohnermeldeamt",
                "Finanzamt",
                "Rundfunkbeitragsservice",
                0, 20, gesundheit));

        fragen.add(createFrage(
                "Welche Nummer hilft bei akuten, aber nicht lebensbedrohlichen Beschwerden außerhalb der Arztpraxis-Öffnungszeiten?",
                "Unter 116 117 erreichst du den ärztlichen Bereitschaftsdienst in Deutschland.",
                "116 117",
                "110",
                "112",
                "911",
                0, 20, gesundheit));

        fragen.add(createFrage(
                "Welche Notrufnummer gilt in Deutschland und der EU für Feuerwehr und Rettungsdienst bei lebensbedrohlichen Notfällen?",
                "Die 112 ist der europaweite Notruf für Feuerwehr und Rettungsdienst (kostenlos und rund um die Uhr).",
                "112",
                "115",
                "11880",
                "19222 ohne Vorwahl",
                0, 15, gesundheit));

        fragen.add(createFrage(
                "Was ist die Polizei-Notrufnummer in Deutschland?",
                "Die 110 ist der Notruf der Polizei bei akuten Gefahren, Straftaten oder dringenden Einsätzen.",
                "110",
                "116 117",
                "115",
                "123",
                0, 15, gesundheit));

        fragen.add(createFrage(
                "Was ist eine Arbeitsunfähigkeitsbescheinigung (AU / Krankschreibung)?",
                "Die ärztliche Bestätigung für Arbeitgeber oder Ausbildungsbetrieb, dass du krankheitsbedingt nicht arbeiten kannst.",
                "Ein Rezept für Schmerzmittel",
                "Der ärztliche Nachweis für Arbeitgeber/Ausbildungsbetrieb bei Krankheit",
                "Eine Befreiung von der Miete",
                "Ein Impfausweis",
                1, 15, gesundheit));

        fragen.add(createFrage(
                "Was gilt bei Krankheit im Job oder in der Ausbildung meistens als allererster Schritt?",
                "Den Betrieb bzw. Arbeitgeber so früh wie möglich vor Arbeitsbeginn informieren, dass man krankheitsbedingt ausfällt.",
                "Erst nach einer Woche Bescheid geben",
                "So früh wie möglich vor Dienstbeginn krankmelden",
                "Einfach nicht hingehen und abwarten",
                "Nur der Krankenkasse Bescheid geben",
                1, 20, gesundheit));

        fragen.add(createFrage(
                "Wo findest du unabhängige, kostenlose Beratung, wenn du Schulden oder Probleme mit Verträgen hast?",
                "Bei kommunalen oder gemeinnützigen Schuldnerberatungsstellen und den Verbraucherzentralen.",
                "Schuldnerberatung und Verbraucherzentrale",
                "Beim Schornsteinfeger",
                "Im Baumarkt",
                "Bei der Kfz-Zulassungsstelle",
                0, 20, gesundheit));

        fragen.add(createFrage(
                "Was ist der Unterschied zwischen einem 'Privatrezept' und einem 'Kassenrezept' (Muster 16 / E-Rezept für GKV)?",
                "Bei gesetzlich Versicherten übernimmt die Krankenkasse verordnete Leistungen abzüglich eventueller Zuzahlungen; Privatrezepte zahlt man selbst (ggf. Erstattung).",
                "Privatrezepte sind immer kostenlos",
                "Bei Kassenrezepten greift die GKV-Regelung; Privatrezepte gehen zunächst auf eigene Rechnung",
                "Privatrezepte gelten nur im Ausland",
                "Es gibt keinen Unterschied",
                1, 20, gesundheit));

        fragen.add(createFrage(
                "Warum sollte man die Packungsbeilage und Dosierungshinweise bei Medikamenten genau beachten?",
                "Fehldosierungen oder Wechselwirkungen mit anderen Mitteln/Alkohol können gesundheitsschädlich sein.",
                "Weil Medikamente sonst keinen Geschmack haben",
                "Um Fehldosierungen und Wechselwirkungen zu vermeiden",
                "Nur bei rezeptpflichtigen Tabletten relevant",
                "Beipackzettel sind nur Dekoration",
                1, 20, gesundheit));

        fragen.add(createFrage(
                "Was hilft im Alltag erfahrungsgemäß gegen anhaltenden Stress und Überforderung?",
                "Pausen einplanen, ausreichend Schlaf, Bewegung, soziale Unterstützung und frühzeitig Hilfe annehmen.",
                "Schlaf komplett streichen und durcharbeiten",
                "Pausen, Schlaf, Bewegung und rechtzeitig Unterstützung suchen",
                "Alle Probleme für sich behalten",
                "Nur noch Kaffee trinken",
                1, 20, gesundheit));

        fragen.add(createFrage(
                "Was ist eine 'Hausarztpraxis' und warum ist sie oft die erste Anlaufstelle?",
                "Sie koordiniert oft die medizinische Versorgung, kennt deine Vorgeschichte und überweist bei Bedarf an Fachärzte.",
                "Eine Praxis nur für Tiermedizin",
                "Erste Anlaufstelle für Allgemeinmedizin, Vorsorge und Überweisungen",
                "Eine Zahnarztpraxis",
                "Eine Behörde für Sozialleistungen",
                1, 20, gesundheit));

        fragen.add(createFrage(
                "Wozu dient eine 'Notfallliste' oder ein Notfallkontakt im Handy?",
                "Damit im Ernstfall wichtige Kontakte, Allergien oder Medikamente schnell gefunden werden können.",
                "Nur für Urlaubsfotos",
                "Für schnelle Hilfe und wichtige Infos im Notfall",
                "Um Werbung zu blockieren",
                "Ist nur für Senioren gedacht",
                1, 15, gesundheit));

        fragen.add(createFrage(
                "Wann sollte man bei psychischer Belastung oder anhaltender Traurigkeit/Erschöpfung professionelle Hilfe suchen?",
                "Wenn Belastungen über längere Zeit anhalten, den Alltag beeinträchtigen oder man sich überfordert fühlt – Hausarzt, Beratungsstellen oder Psychotherapie sind gute Anlaufstellen.",
                "Erst wenn gar nichts mehr geht",
                "Wenn Belastungen anhalten oder den Alltag stark beeinträchtigen",
                "Niemals, das vergeht immer von allein",
                "Nur im Ausland",
                1, 20, gesundheit));

        fragen.add(createFrage(
                "Was bedeutet 'Vorsorgeuntersuchung' (z. B. beim Hausarzt oder Zahnarzt)?",
                "Regelmäßige Checks, um Risiken oder Erkrankungen möglichst früh zu erkennen – oft von der Krankenkasse unterstützt.",
                "Behandlung nach einem Unfall",
                "Regelmäßige Untersuchung zur Früherkennung und Gesunderhaltung",
                "Ein Antrag auf Wohngeld",
                "Eine Kündigung der Versicherung",
                1, 20, gesundheit));

        return fragen;
    }

    private static Frage createFrage(
            String fragetext,
            String erklaerung,
            String opt0,
            String opt1,
            String opt2,
            String opt3,
            int correctIndex,
            int zeitlimit,
            Kategorie kategorie) {

        Frage frage = new Frage();
        frage.setFragetext(fragetext);
        frage.setErklaerung(erklaerung);
        frage.setZeitlimit(zeitlimit);
        frage.setKategorie(kategorie);

        List<Antwortoption> optionen = new ArrayList<>();
        String[] texte = { opt0, opt1, opt2, opt3 };
        for (int i = 0; i < texte.length; i++) {
            Antwortoption option = new Antwortoption();
            option.setText(texte[i]);
            option.setRichtig(i == correctIndex);
            option.setFrage(frage);
            optionen.add(option);
        }
        frage.setOptionen(optionen);
        return frage;
    }
}