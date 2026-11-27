// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package trama;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Mini harness di test nostro: nessun framework esterno. Esce con 1 se un test fallisce. */
public final class Prova {
    interface Caso { void esegui() throws Exception; }

    static final Map<String, Caso> CASI = new LinkedHashMap<>();

    static void test(String nome, Caso c) { CASI.put(nome, c); }

    static void ok(boolean cond, String msg) { if (!cond) throw new AssertionError(msg); }

    static void uguali(Object atteso, Object reale) {
        if (!Objects.equals(atteso, reale)) throw new AssertionError("atteso <" + atteso + "> ma era <" + reale + ">");
    }

    static void fallisce(Caso c, String contiene) throws Exception {
        try { c.esegui(); } catch (IOException | IllegalArgumentException e) {
            ok(e.getMessage().contains(contiene), "messaggio inatteso: " + e.getMessage());
            return;
        }
        throw new AssertionError("doveva fallire: " + contiene);
    }

    static Path tmp() throws IOException { return Files.createTempDirectory("trama-prova"); }

    static void scrivi(Path p, String t) throws IOException {
        Files.createDirectories(p.getParent());
        Files.writeString(p, t, StandardCharsets.UTF_8);
    }

    record Esito(int codice, String out, String err) {}

    static Esito cli(Path cwd, String... a) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(), e = new ByteArrayOutputStream();
        int c = Cli.esegui(cwd, a, new PrintStream(o, true, StandardCharsets.UTF_8), new PrintStream(e, true, StandardCharsets.UTF_8));
        return new Esito(c, o.toString(StandardCharsets.UTF_8), e.toString(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) {
        // ---- archivio ----
        test("hash noto SHA-256", () -> uguali(
            "473a0f4c3be8a93681a267e3b1e9a7dcda1185436fe141f7749120a303721813", Archivio.hash("blob", new byte[0])));
        test("hash dipende dal tipo", () -> ok(!Archivio.hash("blob", "x".getBytes()).equals(Archivio.hash("albero", "x".getBytes())), "tipo ignorato"));
        test("archivio: metti/leggi, idempotente", () -> {
            Archivio a = new Archivio(tmp());
            byte[] d = "ciao".getBytes(StandardCharsets.UTF_8);
            String h = a.metti("blob", d);
            uguali(h, a.metti("blob", d));
            ok(a.ha(h), "manca");
            Archivio.Oggetto o = a.leggi(h);
            uguali("blob", o.tipo());
            ok(Arrays.equals(d, o.dati()), "dati diversi");
        });
        test("archivio: dati grandi e vuoti", () -> {
            Archivio a = new Archivio(tmp());
            byte[] g = new byte[3_000_000];
            new Random(1).nextBytes(g);
            ok(Arrays.equals(g, a.leggi(a.metti("blob", g)).dati()), "grande");
            ok(a.leggi(a.metti("blob", new byte[0])).dati().length == 0, "vuoto");
        });
        test("archivio: rileva corruzione e mancanti", () -> {
            Path r = tmp();
            Archivio a = new Archivio(r);
            String h = a.metti("blob", "ciao".getBytes());
            Path f = r.resolve(h.substring(0, 2)).resolve(h.substring(2));
            Files.write(f, new byte[] {1, 2, 3});
            fallisce(() -> a.leggi(h), "corrotto");
            Files.delete(f);
            fallisce(() -> a.leggi(h), "mancante");
            fallisce(() -> a.leggi("../x"), "hash non valido");
        });
        test("archivio: verifica integrita' di tutti gli oggetti e CLI", () -> {
            Path r = tmp();
            Archivio a = new Archivio(r);
            String buono = a.metti("blob", "uno".getBytes());
            String rotto = a.metti("blob", "due".getBytes());
            ok(a.verificaIntegrita().isEmpty(), "archivio integro");
            Files.write(r.resolve(rotto.substring(0, 2)).resolve(rotto.substring(2)), new byte[] {1, 2, 3});
            List<String> guasti = a.verificaIntegrita();
            uguali(1, guasti.size());
            ok(guasti.get(0).contains(rotto), "hash del guasto: " + guasti);
            scrivi(r.resolve(buono.substring(0, 2)).resolve("tmp-in-corso.part"), "x");
            uguali(1, a.verificaIntegrita().size());
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            scrivi(p.resolve("a"), "1");
            d.aggiungi(List.of(p.resolve("a")));
            d.commit("m", "L");
            Esito e = cli(p, "verifica-archivio");
            uguali(0, e.codice());
            ok(e.out().contains("archivio integro"), e.out());
        });
        test("archivio: contenuto sostituito con altro valido ma hash diverso e' rifiutato", () -> {
            Path r = tmp();
            Archivio a = new Archivio(r);
            String h1 = a.metti("blob", "uno".getBytes()), h2 = a.metti("blob", "due".getBytes());
            Files.copy(r.resolve(h2.substring(0, 2)).resolve(h2.substring(2)), r.resolve(h1.substring(0, 2)).resolve(h1.substring(2)),
                StandardCopyOption.REPLACE_EXISTING);
            fallisce(() -> a.leggi(h1), "corrotto");
        });

        // ---- ref ----
        test("ref: creazione e CAS", () -> {
            Ref r = new Ref(tmp());
            uguali(null, r.leggi("main"));
            ok(r.cas("main", null, "a"), "crea");
            ok(!r.cas("main", null, "b"), "doveva fallire: esiste");
            ok(!r.cas("main", "x", "b"), "doveva fallire: atteso errato");
            ok(r.cas("main", "a", "b"), "avanza");
            uguali("b", r.leggi("main"));
        });
        test("ref: nomi non validi", () -> {
            Ref r = new Ref(tmp());
            fallisce(() -> r.leggi("../x"), "non valido");
            fallisce(() -> r.cas("a.lock", null, "x"), "non valido");
        });
        test("ref: CAS concorrente, vince uno solo", () -> {
            Ref r = new Ref(tmp());
            int n = 16;
            ExecutorService ex = Executors.newFixedThreadPool(n);
            CountDownLatch via = new CountDownLatch(1);
            AtomicInteger vinti = new AtomicInteger();
            List<Future<?>> f = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                String v = "v" + i;
                f.add(ex.submit(() -> { via.await(); if (r.cas("main", null, v)) vinti.incrementAndGet(); return null; }));
            }
            via.countDown();
            for (Future<?> x : f) x.get();
            ex.shutdown();
            uguali(1, vinti.get());
            ok(r.leggi("main").startsWith("v"), "valore");
        });

        // ---- deposito ----
        test("deposito: init, add, commit, storia", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            fallisce(() -> Deposito.inizializza(p), "gia'");
            scrivi(p.resolve("a.txt"), "uno");
            scrivi(p.resolve("src/b.txt"), "due");
            scrivi(p.resolve("src/sub/c.txt"), "tre");
            d.aggiungi(List.of(p.resolve("a.txt"), p.resolve("src")));
            uguali(Set.of("a.txt", "src/b.txt", "src/sub/c.txt"), d.leggiIndice().keySet());
            String c1 = d.commit("primo", "Light");
            uguali(c1, d.testa());
            Deposito.Changeset c = d.leggiChangeset(c1);
            uguali(null, c.genitore());
            uguali("Light", c.autore());
            uguali("primo", c.messaggio());
            uguali(d.leggiIndice(), d.appiattisci(c.albero()));
            scrivi(p.resolve("a.txt"), "uno bis");
            d.aggiungi(List.of(p.resolve("a.txt")));
            String c2 = d.commit("secondo\ncon due righe", "Light");
            uguali(c1, d.leggiChangeset(c2).genitore());
            uguali(2, d.storia().size());
            uguali("secondo\ncon due righe", d.storia().get(0).messaggio());
            uguali(List.of("M a.txt"), Deposito.differenze(d.appiattisci(d.leggiChangeset(c1).albero()), d.appiattisci(d.leggiChangeset(c2).albero())));
        });
        test("deposito: contenuti identici condivisi, albero deterministico", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            scrivi(p.resolve("x"), "stesso");
            scrivi(p.resolve("y"), "stesso");
            d.aggiungi(List.of(p.resolve("x"), p.resolve("y")));
            uguali(d.leggiIndice().get("x"), d.leggiIndice().get("y"));
        });
        test("deposito: nulla da registrare, messaggio vuoto, file cancellato", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            scrivi(p.resolve("a"), "1");
            scrivi(p.resolve("b"), "2");
            d.aggiungi(List.of(p.resolve("a"), p.resolve("b")));
            fallisce(() -> d.commit(" ", "L"), "messaggio");
            d.commit("m", "L");
            fallisce(() -> d.commit("m2", "L"), "nulla da registrare");
            Files.delete(p.resolve("b"));
            d.aggiungi(List.of(p.resolve("b")));
            uguali(Set.of("a"), d.leggiIndice().keySet());
            d.commit("tolto b", "L");
            fallisce(() -> d.aggiungi(List.of(p.resolve("mai-esistito"))), "inesistente");
        });
        test("deposito: percorsi riservati e fuori deposito", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            fallisce(() -> d.aggiungi(List.of(p.resolve(".trama/indice"))), "riservato");
            fallisce(() -> d.aggiungi(List.of(p.resolve(".trama"))), "riservato");
            fallisce(() -> d.aggiungi(List.of(p.resolve("../fuori"))), "fuori");
            scrivi(p.resolve("a"), "1");
            d.aggiungi(List.of(p));
            uguali(Set.of("a"), d.leggiIndice().keySet()); // .trama escluso dall'aggiunta ricorsiva
        });
        test("deposito: commit concorrenti, uno solo avanza da stesso genitore", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            scrivi(p.resolve("a"), "1");
            d.aggiungi(List.of(p.resolve("a")));
            d.commit("base", "L");
            int n = 8;
            ExecutorService ex = Executors.newFixedThreadPool(n);
            CountDownLatch via = new CountDownLatch(1);
            List<Future<Boolean>> f = new ArrayList<>();
            // ogni thread prova ad avanzare main dallo stesso genitore con un changeset proprio
            String base = d.testa();
            for (int i = 0; i < n; i++) {
                String h = d.archivio.metti("changeset", ("albero " + d.leggiChangeset(base).albero() + "\ngenitore " + base + "\nautore T" + i + "\ndata x\n\nm").getBytes());
                f.add(ex.submit(() -> { via.await(); return d.ref.cas(Deposito.RAMO, base, h); }));
            }
            via.countDown();
            int vinti = 0;
            for (Future<Boolean> x : f) if (x.get()) vinti++;
            ex.shutdown();
            uguali(1, vinti);
            uguali(2, d.storia().size());
        });
        test("deposito: verifica ok e rileva corruzione", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            scrivi(p.resolve("d/a"), "1");
            d.aggiungi(List.of(p.resolve("d")));
            d.commit("m", "L");
            ok(d.verifica() >= 4, "conteggio"); // changeset, 2 alberi, 1 blob
            String blob = d.leggiIndice().get("d/a");
            Files.write(p.resolve(".trama/oggetti").resolve(blob.substring(0, 2)).resolve(blob.substring(2)), new byte[] {9});
            fallisce(d::verifica, "corrotto");
        });
        test("deposito: apri risale dalle sottocartelle", () -> {
            Path p = tmp();
            Deposito.inizializza(p);
            Files.createDirectories(p.resolve("x/y"));
            uguali(p.toRealPath(), Deposito.apri(p.resolve("x/y")).radice.toRealPath());
            fallisce(() -> Deposito.apri(tmp()), "nessun deposito");
        });
        test("deposito: file binari e nomi con spazi e unicode", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            byte[] bin = {0, 1, 2, (byte) 255, 10, 13};
            Files.write(p.resolve("b in.bin"), bin);
            scrivi(p.resolve("è/ü.txt"), "x");
            d.aggiungi(List.of(p.resolve("b in.bin"), p.resolve("è")));
            d.commit("m", "L");
            SortedMap<String, String> m = d.appiattisci(d.leggiChangeset(d.testa()).albero());
            ok(Arrays.equals(bin, d.archivio.leggi(m.get("b in.bin")).dati()), "binario");
            ok(m.containsKey("è/ü.txt"), "unicode");
        });

        // ---- CLI ----
        test("cli: --help e nessun argomento", () -> {
            Esito e = cli(tmp(), "--help");
            uguali(0, e.codice());
            ok(e.out().contains("commit -m"), "aiuto");
            uguali(2, cli(tmp()).codice());
            uguali(2, cli(tmp(), "boh").codice());
        });
        test("cli: flusso init/add/commit/log/diff/verifica", () -> {
            Path p = tmp();
            uguali(1, cli(p, "log").codice()); // niente deposito
            uguali(0, cli(p, "init").codice());
            uguali(1, cli(p, "init").codice());
            scrivi(p.resolve("a.txt"), "uno");
            uguali(0, cli(p, "add", "a.txt").codice());
            Esito d0 = cli(p, "diff");
            uguali("A a.txt\n", d0.out().replace("\r\n", "\n"));
            Esito c1 = cli(p, "commit", "-m", "primo");
            uguali(0, c1.codice());
            String h1 = c1.out().trim();
            ok(h1.matches("[0-9a-f]{64}"), "hash");
            uguali("", cli(p, "diff").out());
            scrivi(p.resolve("a.txt"), "due");
            scrivi(p.resolve("n/b.txt"), "nuovo");
            cli(p, "add", "a.txt", "n");
            uguali("A n/b.txt\nM a.txt\n".split("\n").length, cli(p, "diff").out().strip().split("\n").length);
            String h2 = cli(p, "commit", "-m", "secondo").out().trim();
            Esito dd = cli(p, "diff", h1, h2);
            uguali(0, dd.codice());
            ok(dd.out().contains("M a.txt") && dd.out().contains("A n/b.txt"), "diff tra changeset: " + dd.out());
            Esito l = cli(p, "log");
            ok(l.out().indexOf(h2) < l.out().indexOf(h1) && l.out().contains("secondo"), "log");
            ok(cli(p, "verifica").out().startsWith("ok,"), "verifica");
            uguali(1, cli(p, "commit", "-m", "vuoto").codice());
            uguali(2, cli(p, "commit").codice());
            uguali(1, cli(p, "diff", "zz").codice());
            uguali(2, cli(p, "add").codice());
        });

        // ---- copertura dei casi limite ----
        test("archivio: oggetti malformati, spostamento, hash non valido", () -> {
            Path r = tmp();
            Archivio a = new Archivio(r);
            fallisce(() -> a.ha("zz"), "hash non valido");
            // oggetti validi per zlib ma con intestazione sbagliata
            String[] contenuti = {"senza-zero", "blob 99\0poco", "blob\0x", "blob 1\0y"};
            for (String c : contenuti) {
                String h = Archivio.hash("blob", "altro".getBytes());
                Path f = r.resolve(h.substring(0, 2)).resolve(h.substring(2));
                Files.createDirectories(f.getParent());
                try (OutputStream o = new java.util.zip.DeflaterOutputStream(Files.newOutputStream(f))) {
                    o.write(c.getBytes(StandardCharsets.UTF_8));
                }
                fallisce(() -> a.leggi(h), "corrotto");
            }
            // flusso zlib troncato
            String h = Archivio.hash("blob", "trunc".getBytes());
            Path f = r.resolve(h.substring(0, 2)).resolve(h.substring(2));
            Files.createDirectories(f.getParent());
            java.io.ByteArrayOutputStream z = new java.io.ByteArrayOutputStream();
            try (OutputStream o = new java.util.zip.DeflaterOutputStream(z)) {
                o.write("blob 5\0trunc".getBytes(StandardCharsets.UTF_8));
            }
            Files.write(f, Arrays.copyOf(z.toByteArray(), z.size() - 4));
            fallisce(() -> a.leggi(h), "corrotto");
            // sposta: tmp mancante ma destinazione presente -> scarto silenzioso; entrambe assenti -> errore
            Path dest = r.resolve("dest");
            Files.writeString(dest, "x");
            Archivio.sposta(r.resolve("tmp-mancante"), dest);
            fallisce(() -> Archivio.sposta(r.resolve("tmp-mancante"), r.resolve("dest-mancante")), "");
        });
        test("ref: blocco occupato, attesa, scadenza, interruzione, nomi e confronti", () -> {
            Path dir = tmp();
            Ref r = new Ref(dir);
            fallisce(() -> r.leggi("a..b"), "non valido");
            fallisce(() -> r.leggi("a b"), "non valido");
            ok(r.cas("main", null, "a"), "crea");
            ok(!r.cas("main", "zz", "b"), "atteso diverso dall'attuale");
            // un file .lock rimasto da un processo morto (anche vecchio) non blocca: conta solo il FileLock
            Files.setLastModifiedTime(dir.resolve("main.lock"), FileTime.fromMillis(0));
            ok(r.cas("main", "a", "b"), "file .lock orfano ignorato");
            // blocco tenuto da un altro e rilasciato dopo poco: l'attesa riesce
            CountDownLatch preso = new CountDownLatch(1);
            Thread rilascia = new Thread(() -> {
                try (FileChannel c = FileChannel.open(dir.resolve("main.lock"), StandardOpenOption.WRITE); FileLock l = c.lock()) {
                    ok(l.isValid(), "lock preso"); preso.countDown(); Thread.sleep(150);
                } catch (Exception e) { throw new IllegalStateException(e); }
            });
            rilascia.start();
            preso.await();
            ok(r.cas("main", "b", "c"), "dopo l'attesa");
            rilascia.join();
            // blocco tenuto a lungo: interruzione e scadenza
            CountDownLatch fermo = new CountDownLatch(1), tenuto = new CountDownLatch(1);
            Thread tiene = new Thread(() -> {
                try (FileChannel c = FileChannel.open(dir.resolve("main.lock"), StandardOpenOption.WRITE); FileLock l = c.lock()) {
                    ok(l.isValid(), "lock preso"); tenuto.countDown(); fermo.await();
                } catch (Exception e) { throw new IllegalStateException(e); }
            });
            tiene.start();
            tenuto.await();
            Throwable[] visto = new Throwable[1];
            Thread t = new Thread(() -> {
                try { r.cas("main", "c", "d"); } catch (Throwable e) { visto[0] = e; }
            });
            t.start();
            Thread.sleep(100);
            t.interrupt();
            t.join();
            ok(visto[0] instanceof IOException, "interruzione -> IOException: " + visto[0]);
            // blocco mai rilasciato: dopo la scadenza (5 s) errore
            fallisce(() -> r.cas("main", "c", "d"), "bloccato");
            fermo.countDown();
            tiene.join();
            ok(r.cas("main", "c", "d"), "libero dopo il rilascio");
        });
        test("deposito: file con nome non supportato, genitore non aggiornato", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            scrivi(p.resolve("a"), "1");
            fallisce(() -> d.aggiungiFile(new TreeMap<>(), "con\ttab", p.resolve("a")), "non supportato");
            fallisce(() -> d.aggiungiFile(new TreeMap<>(), "con\na-capo", p.resolve("a")), "non supportato");
            d.aggiungi(List.of(p.resolve("a")));
            d.commit("base", "L");
            scrivi(p.resolve("a"), "2");
            d.aggiungi(List.of(p.resolve("a")));
            fallisce(() -> d.commit("m", "L", null), "avanzato");
            fallisce(() -> d.commit(null, "L"), "messaggio");
            fallisce(() -> d.commit("m", "L\nX"), "autore non valido");
        });
        test("deposito: alberi, changeset e oggetti di tipo sbagliato o corrotti", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            String blob = d.archivio.metti("blob", "x".getBytes());
            fallisce(() -> d.appiattisci(blob), "non e' un albero");
            fallisce(() -> d.leggiChangeset(blob), "non e' un changeset");
            String albRotto = d.archivio.metti("albero", "xx".getBytes());
            fallisce(() -> d.appiattisci(albRotto), "albero corrotto");
            String vuoto = d.archivio.metti("albero", new byte[0]);
            uguali(0, d.appiattisci(vuoto).size());
            // changeset: intestazione senza spazio, senza albero, senza messaggio e con genitore/autore/data
            String c1 = d.archivio.metti("changeset", "rotto".getBytes());
            fallisce(() -> d.leggiChangeset(c1), "corrotto");
            String c2 = d.archivio.metti("changeset", "autore x\n\nmsg".getBytes());
            fallisce(() -> d.leggiChangeset(c2), "corrotto");
            String c3 = d.archivio.metti("changeset", ("albero " + vuoto).getBytes());
            uguali("", d.leggiChangeset(c3).messaggio());
            // verifica di un deposito con albero vuoto e con alberi annidati
            d.ref.cas(Deposito.RAMO, null, c3);
            uguali(2, d.verifica());
            uguali(List.of(c3), d.storia().stream().map(Deposito.Changeset::hash).toList());
            uguali(List.of("A x", "D y", "M z"), Deposito.differenze(Map.of("y", "1", "z", "1", "w", "1"), Map.of("x", "1", "z", "2", "w", "1")));
        });
        test("deposito: aggiunta di cartelle, radice, sostituzioni e file spariti", () -> {
            Path p = tmp();
            Deposito d = Deposito.inizializza(p);
            scrivi(p.resolve("src/a"), "1");
            scrivi(p.resolve("src/b"), "2");
            scrivi(p.resolve("top"), "3");
            scrivi(p.resolve(".trama/extra"), "riservato");
            d.aggiungi(List.of(p));
            uguali(Set.of("src/a", "src/b", "top"), d.leggiIndice().keySet());
            Files.delete(p.resolve("src/b"));
            d.aggiungi(List.of(p.resolve("src")));
            uguali(Set.of("src/a", "top"), d.leggiIndice().keySet());
            Files.delete(p.resolve("top"));
            d.aggiungi(List.of(p.resolve("top")));
            uguali(Set.of("src/a"), d.leggiIndice().keySet());
            Files.writeString(p.resolve(".trama/indice"), "senza-tab\nabc\tx\n");
            uguali(Set.of("x"), d.leggiIndice().keySet());
        });
        test("cli: aiuto, argomenti sbagliati, diff e log", () -> {
            Path p = tmp();
            uguali(0, cli(p, "-h").codice());
            uguali(0, cli(p, "help").codice());
            uguali(2, cli(p, "commit", "-x", "m").codice());
            uguali(2, cli(p, "commit", "-m", "a", "b").codice());
            uguali(2, cli(p, "diff", "a", "b", "c").codice());
            cli(p, "init");
            scrivi(p.resolve("a"), "1");
            cli(p, "add", "a");
            String h1 = cli(p, "commit", "-m", "uno").out().trim();
            scrivi(p.resolve("a"), "2");
            cli(p, "add", "a");
            Esito d1 = cli(p, "diff", h1);
            ok(d1.out().contains("M a"), "indice contro changeset: " + d1.out());
            Esito log = cli(p, "log");
            ok(log.out().contains("changeset " + h1) && log.out().contains("Autore:"), "log");
            uguali(1, cli(p, "diff", h1, "zz").codice());
            uguali(0, cli(p, "verifica").codice());
        });
        int ko = 0;
        for (var e : CASI.entrySet()) {
            try { e.getValue().esegui(); System.out.println("ok     " + e.getKey()); }
            catch (Throwable t) { ko++; System.out.println("FALLITO " + e.getKey() + " -> " + t); t.printStackTrace(System.out); }
        }
        System.out.println(CASI.size() - ko + " passati, " + ko + " falliti");
        System.exit(ko == 0 ? 0 : 1);
    }
}
