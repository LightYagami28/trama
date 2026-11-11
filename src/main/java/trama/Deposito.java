// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package trama;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.stream.Stream;

/** Un deposito Trama: cartella .trama con oggetti, ref e indice di staging. */
public final class Deposito {
    public static final String DIR = ".trama";
    public static final String RAMO = "main";

    /** Changeset: albero completo, genitore (opzionale), autore, data, messaggio. */
    public record Changeset(String hash, String albero, String genitore, String autore, String data, String messaggio) {}

    public final Path radice;
    public final Archivio archivio;
    public final Ref ref;
    private final Path indice;

    private Deposito(Path radice) {
        this.radice = radice;
        Path t = radice.resolve(DIR);
        archivio = new Archivio(t.resolve("oggetti"));
        ref = new Ref(t.resolve("ref"));
        indice = t.resolve("indice");
    }

    public static Deposito inizializza(Path radice) throws IOException {
        radice = radice.toAbsolutePath().normalize();
        if (Files.exists(radice.resolve(DIR))) throw new IOException("deposito gia' inizializzato");
        Files.createDirectories(radice.resolve(DIR).resolve("oggetti"));
        Files.createDirectories(radice.resolve(DIR).resolve("ref"));
        return new Deposito(radice);
    }

    /** Cerca il deposito dalla cartella data risalendo verso la radice. */
    public static Deposito apri(Path da) throws IOException {
        for (Path p = da.toAbsolutePath().normalize(); p != null; p = p.getParent())
            if (Files.isDirectory(p.resolve(DIR))) return new Deposito(p);
        throw new IOException("nessun deposito Trama (eseguire: trama init)");
    }

    private static boolean riservato(String rel) { return rel.equals(DIR) || rel.startsWith(DIR + "/"); }

    private String relativo(Path p) { return radice.relativize(p).toString().replace(java.io.File.separatorChar, '/'); }

    // ---- indice (percorso -> hash blob), righe "hash<TAB>percorso" ----
    public SortedMap<String, String> leggiIndice() throws IOException {
        SortedMap<String, String> m = new TreeMap<>();
        if (Files.exists(indice))
            for (String r : Files.readAllLines(indice, StandardCharsets.UTF_8)) {
                int t = r.indexOf('\t');
                if (t > 0) m.put(r.substring(t + 1), r.substring(0, t));
            }
        return m;
    }

    private void scriviIndice(SortedMap<String, String> m) throws IOException {
        StringBuilder sb = new StringBuilder();
        m.forEach((p, h) -> sb.append(h).append('\t').append(p).append('\n'));
        Path tmp = indice.resolveSibling("indice.tmp");
        Files.writeString(tmp, sb, StandardCharsets.UTF_8);
        Files.move(tmp, indice, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Aggiunge file o cartelle all'indice; un percorso sparito dal disco viene tolto dall'indice. */
    public void aggiungi(List<Path> percorsi) throws IOException {
        SortedMap<String, String> idx = leggiIndice();
        for (Path p : percorsi) {
            Path abs = p.toAbsolutePath().normalize();
            if (!abs.startsWith(radice)) throw new IOException("fuori dal deposito: " + p);
            String rel = relativo(abs);
            if (riservato(rel)) throw new IOException("percorso riservato: " + rel);
            if (Files.isDirectory(abs)) {
                String pre = rel.isEmpty() ? "" : rel + "/";
                idx.keySet().removeIf(k -> k.startsWith(pre));
                try (Stream<Path> s = Files.walk(abs)) {
                    for (Path f : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                        String r = relativo(f);
                        if (!riservato(r)) aggiungiFile(idx, r, f);
                    }
                }
            } else if (Files.isRegularFile(abs)) {
                aggiungiFile(idx, rel, abs);
            } else if (idx.remove(rel) == null) {
                throw new IOException("percorso inesistente: " + rel);
            }
        }
        scriviIndice(idx);
    }

    void aggiungiFile(SortedMap<String, String> idx, String rel, Path f) throws IOException {
        if (rel.indexOf('\n') >= 0 || rel.indexOf('\t') >= 0) throw new IOException("nome file non supportato: " + rel);
        idx.put(rel, archivio.metti("blob", Files.readAllBytes(f)));
    }

    // ---- alberi: righe "b|a <hash> <nome>" ordinate per nome ----
    private String scriviAlbero(SortedMap<String, String> files, String pre) throws IOException {
        SortedMap<String, String> voci = new TreeMap<>();
        SortedMap<String, SortedMap<String, String>> sotto = new TreeMap<>();
        for (var e : files.entrySet()) {
            String resto = e.getKey().substring(pre.length());
            int s = resto.indexOf('/');
            if (s < 0) voci.put(resto, "b " + e.getValue() + " " + resto);
            else sotto.computeIfAbsent(resto.substring(0, s), k -> new TreeMap<>()).put(e.getKey(), e.getValue());
        }
        for (var e : sotto.entrySet())
            voci.put(e.getKey(), "a " + scriviAlbero(e.getValue(), pre + e.getKey() + "/") + " " + e.getKey());
        return archivio.metti("albero", String.join("\n", voci.values()).getBytes(StandardCharsets.UTF_8));
    }

    /** Appiattisce un albero in percorso -> hash blob. */
    public SortedMap<String, String> appiattisci(String albero) throws IOException {
        SortedMap<String, String> m = new TreeMap<>();
        visita(albero, "", m, null);
        return m;
    }

    /** Visita ricorsiva: riempie i blob in m e, se dato, tutti gli alberi in alberi. */
    private void visita(String h, String pre, Map<String, String> m, Set<String> alberi) throws IOException {
        Archivio.Oggetto o = archivio.leggi(h);
        if (!o.tipo().equals("albero")) throw new IOException("non e' un albero: " + h);
        if (alberi != null) alberi.add(h);
        String testo = new String(o.dati(), StandardCharsets.UTF_8);
        if (testo.isEmpty()) return;
        for (String r : testo.split("\n")) {
            String[] c = r.split(" ", 3);
            if (c.length < 3) throw new IOException("albero corrotto: " + h);
            if (c[0].equals("b")) m.put(pre + c[2], c[1]); else visita(c[1], pre + c[2] + "/", m, alberi);
        }
    }

    // ---- changeset ----
    public Changeset leggiChangeset(String h) throws IOException {
        Archivio.Oggetto o = archivio.leggi(h);
        if (!o.tipo().equals("changeset")) throw new IOException("non e' un changeset: " + h);
        String t = new String(o.dati(), StandardCharsets.UTF_8);
        int v = t.indexOf("\n\n");
        String intest = v < 0 ? t : t.substring(0, v), msg = v < 0 ? "" : t.substring(v + 2);
        Map<String, String> c = new HashMap<>();
        for (String r : intest.split("\n")) {
            int s = r.indexOf(' ');
            if (s < 0) throw new IOException("changeset corrotto: " + h);
            c.put(r.substring(0, s), r.substring(s + 1));
        }
        if (c.get("albero") == null) throw new IOException("changeset corrotto: " + h);
        return new Changeset(h, c.get("albero"), c.get("genitore"), c.get("autore"), c.get("data"), msg);
    }

    public String testa() throws IOException { return ref.leggi(RAMO); }

    /** Crea il changeset dall'indice e fa avanzare main con compare-and-swap. */
    public String commit(String messaggio, String autore) throws IOException {
        return commit(messaggio, autore, testa());
    }

    /** Come commit, ma con il genitore atteso dato: se main nel frattempo e avanzato il commit fallisce. */
    String commit(String messaggio, String autore, String genitore) throws IOException {
        if (messaggio == null || messaggio.isBlank()) throw new IOException("messaggio obbligatorio");
        if (autore.indexOf('\n') >= 0) throw new IOException("autore non valido");
        String albero = scriviAlbero(leggiIndice(), "");
        if (genitore != null && leggiChangeset(genitore).albero().equals(albero)) throw new IOException("nulla da registrare");
        StringBuilder sb = new StringBuilder("albero " + albero + "\n");
        if (genitore != null) sb.append("genitore ").append(genitore).append('\n');
        sb.append("autore ").append(autore).append("\ndata ").append(Instant.now()).append("\n\n").append(messaggio);
        String h = archivio.metti("changeset", sb.toString().getBytes(StandardCharsets.UTF_8));
        if (!ref.cas(RAMO, genitore, h)) throw new IOException("main e' avanzato nel frattempo: ripetere il commit");
        return h;
    }

    /** Storia dal piu' recente seguendo il primo genitore. */
    public List<Changeset> storia() throws IOException {
        List<Changeset> l = new ArrayList<>();
        for (String h = testa(); h != null; ) { Changeset c = leggiChangeset(h); l.add(c); h = c.genitore(); }
        return l;
    }

    /** Differenze tra due mappe percorso->hash, come righe "A|M|D percorso". */
    public static List<String> differenze(Map<String, String> da, Map<String, String> a) {
        TreeSet<String> tutti = new TreeSet<>(da.keySet());
        tutti.addAll(a.keySet());
        List<String> out = new ArrayList<>();
        for (String p : tutti) {
            String x = da.get(p), y = a.get(p);
            if (x == null) out.add("A " + p); else if (y == null) out.add("D " + p); else if (!x.equals(y)) out.add("M " + p);
        }
        return out;
    }

    /** Controlla l'integrita' di tutti gli oggetti raggiungibili da main; restituisce il numero di oggetti distinti. */
    public int verifica() throws IOException {
        Set<String> visti = new HashSet<>();
        for (String h = testa(); h != null; ) {
            Changeset c = leggiChangeset(h);
            visti.add(h);
            Map<String, String> blob = new HashMap<>();
            visita(c.albero(), "", blob, visti);
            for (String b : blob.values()) { archivio.leggi(b); visti.add(b); }
            h = c.genitore();
        }
        return visti.size();
    }
}
