// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package trama;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.*;
import java.util.*;

/** Riga di comando: trama init|add|commit|log|diff|verifica. */
public final class Cli {
    private Cli() {}

    static final String AIUTO = String.join("\n",
        "Trama - versionamento proprietario (nucleo)",
        "Uso: trama <comando> [argomenti]",
        "  init                      crea un deposito nella cartella corrente",
        "  add <percorso>...         mette file o cartelle nell'indice (un file sparito viene tolto)",
        "  commit -m <messaggio>     registra l'indice come changeset su main",
        "  log                       storia di main",
        "  diff [<changeset> [<changeset>]]",
        "                            indice contro main; indice contro un changeset; due changeset tra loro",
        "  verifica                  controlla l'integrita' degli oggetti raggiungibili da main",
        "  verifica-archivio         controlla tutti gli oggetti presenti nell'archivio",
        "  --help                    questo testo",
        "Variabile d'ambiente: TRAMA_AUTORE (altrimenti il nome utente del sistema).",
        "Codici d'uscita: 0 ok, 1 errore, 2 uso errato.");

    public static void main(String[] a) {
        System.exit(esegui(Path.of("").toAbsolutePath(), a, System.out, System.err));
    }

    public static int esegui(Path cwd, String[] a, PrintStream out, PrintStream err) {
        if (a.length == 0) { err.println(AIUTO); return 2; }
        if (a[0].equals("--help") || a[0].equals("-h") || a[0].equals("help")) { out.println(AIUTO); return 0; }
        try {
            switch (a[0]) {
                case "init" -> { Deposito d = Deposito.inizializza(cwd); out.println("Deposito creato in " + d.radice.resolve(Deposito.DIR)); }
                case "add" -> {
                    if (a.length < 2) { err.println("add: servono percorsi"); return 2; }
                    List<Path> l = new ArrayList<>();
                    for (int i = 1; i < a.length; i++) l.add(cwd.resolve(a[i]));
                    Deposito.apri(cwd).aggiungi(l);
                }
                case "commit" -> {
                    if (a.length != 3 || !a[1].equals("-m")) { err.println("uso: commit -m <messaggio>"); return 2; }
                    String autore = Optional.ofNullable(System.getenv("TRAMA_AUTORE")).orElse(System.getProperty("user.name"));
                    out.println(Deposito.apri(cwd).commit(a[2], autore));
                }
                case "log" -> {
                    for (Deposito.Changeset c : Deposito.apri(cwd).storia())
                        out.println("changeset " + c.hash() + "\nAutore: " + c.autore() + "\nData:   " + c.data()
                            + "\n\n    " + c.messaggio().replace("\n", "\n    ") + "\n");
                }
                case "diff" -> {
                    if (a.length > 3) { err.println("diff: al piu' due changeset"); return 2; }
                    diff(Deposito.apri(cwd), a, out);
                }
                case "verifica" -> out.println("ok, " + Deposito.apri(cwd).verifica() + " oggetti verificati");
                case "verifica-archivio" -> {
                    List<String> guasti = Deposito.apri(cwd).archivio.verificaIntegrita();
                    guasti.forEach(err::println);
                    if (!guasti.isEmpty()) return 1;
                    out.println("ok, archivio integro");
                }
                default -> { err.println("comando sconosciuto: " + a[0] + " (vedi --help)"); return 2; }
            }
            return 0;
        } catch (IOException | IllegalArgumentException e) {
            err.println("errore: " + e.getMessage());
            return 1;
        }
    }

    private static void diff(Deposito d, String[] a, PrintStream out) throws IOException {
        Map<String, String> da, verso;
        if (a.length == 3) {
            da = d.appiattisci(d.leggiChangeset(a[1]).albero());
            verso = d.appiattisci(d.leggiChangeset(a[2]).albero());
        } else {
            verso = d.leggiIndice();
            String h = a.length == 2 ? a[1] : d.testa();
            da = h == null ? Map.of() : d.appiattisci(d.leggiChangeset(h).albero());
        }
        Deposito.differenze(da, verso).forEach(out::println);
    }
}
