// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package trama;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.zip.*;

/** Archivio di oggetti immutabili indirizzati per hash (SHA-256 su "tipo lunghezza\0dati"), compressi con zlib. */
public final class Archivio {
    public record Oggetto(String tipo, byte[] dati) {}

    private final Path radice;

    public Archivio(Path radice) { this.radice = radice; }

    public static String hash(String tipo, byte[] dati) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((tipo + " " + dati.length + "\0").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(md.digest(dati));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private Path percorso(String h) {
        if (!h.matches("[0-9a-f]{64}")) throw new IllegalArgumentException("hash non valido: " + h);
        return radice.resolve(h.substring(0, 2)).resolve(h.substring(2));
    }

    public boolean ha(String h) { return Files.exists(percorso(h)); }

    /** Scrive l'oggetto se manca (idempotente, atomico) e ne restituisce l'hash. */
    public String metti(String tipo, byte[] dati) throws IOException {
        String h = hash(tipo, dati);
        Path p = percorso(h);
        if (Files.exists(p)) return h;
        Files.createDirectories(p.getParent());
        Path tmp = Files.createTempFile(p.getParent(), "tmp", ".part");
        try (OutputStream o = new DeflaterOutputStream(Files.newOutputStream(tmp))) {
            o.write((tipo + " " + dati.length + "\0").getBytes(StandardCharsets.UTF_8));
            o.write(dati);
        }
        sposta(tmp, p);
        return h;
    }

    /** Sposta tmp su p; se fallisce ma p esiste gia (scrittura concorrente dello stesso oggetto) scarta tmp. */
    static void sposta(Path tmp, Path p) throws IOException {
        try { Files.move(tmp, p, StandardCopyOption.ATOMIC_MOVE); }
        catch (IOException e) { if (!Files.exists(p)) throw e; Files.deleteIfExists(tmp); }
    }

    /** Legge l'oggetto e ne verifica l'integrita': l'hash ricalcolato deve coincidere. */
    public Oggetto leggi(String h) throws IOException {
        byte[] raw;
        try (InputStream i = new InflaterInputStream(Files.newInputStream(percorso(h)))) { raw = i.readAllBytes(); }
        catch (NoSuchFileException e) { throw new IOException("oggetto mancante: " + h); }
        catch (ZipException | EOFException e) { throw new IOException("oggetto corrotto: " + h); }
        int z = -1;
        for (int k = 0; k < raw.length; k++) if (raw[k] == 0) { z = k; break; }
        if (z < 0) throw new IOException("oggetto corrotto: " + h);
        String[] t = new String(raw, 0, z, StandardCharsets.UTF_8).split(" ");
        byte[] dati = java.util.Arrays.copyOfRange(raw, z + 1, raw.length);
        if (t.length != 2 || !t[1].equals(String.valueOf(dati.length)) || !hash(t[0], dati).equals(h))
            throw new IOException("oggetto corrotto: " + h);
        return new Oggetto(t[0], dati);
    }
}
