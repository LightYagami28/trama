// Copyright (c) 2026 Light (Alessandro Maule). Tutti i diritti riservati. Software proprietario.
package trama;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Riferimenti con compare-and-swap su un solo record (file), senza blocco globale. */
public final class Ref {
    private final Path dir;

    public Ref(Path dir) { this.dir = dir; }

    private Path file(String nome) {
        if (!nome.matches("[A-Za-z0-9._-]+") || nome.contains("..") || nome.endsWith(".lock"))
            throw new IllegalArgumentException("nome di ref non valido: " + nome);
        return dir.resolve(nome);
    }

    /** Valore corrente o null se il ref non esiste. */
    public String leggi(String nome) throws IOException {
        Path f = file(nome);
        return Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8).trim() : null;
    }

    /** Imposta il ref a nuovo solo se vale atteso (null = non deve esistere). Restituisce false se perde la gara. */
    public boolean cas(String nome, String atteso, String nuovo) throws IOException {
        Path f = file(nome), lock = dir.resolve(nome + ".lock");
        Files.createDirectories(dir);
        long fine = System.nanoTime() + 5_000_000_000L;
        // Il blocco e' un FileLock del sistema operativo sul file .lock: viene rilasciato
        // dal kernel anche se il processo muore, quindi non esistono lock "vecchi" da
        // rimuovere e non c'e' alcuna finestra tra controllo e cancellazione.
        try (FileChannel canale = FileChannel.open(lock, StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
            FileLock blocco = null;
            while (blocco == null) {
                try { blocco = canale.tryLock(); }
                catch (OverlappingFileLockException e) { blocco = null; } // tenuto da un altro thread di questa JVM
                if (blocco != null) break;
                if (System.nanoTime() > fine) throw new IOException("ref bloccato: " + nome);
                try { Thread.sleep(2); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); throw new IOException(ie); }
            }
            try (FileLock tenuto = blocco) {
                String attuale = leggi(nome);
                if (atteso == null ? attuale != null : !atteso.equals(attuale)) return false;
                Path tmp = dir.resolve(nome + ".tmp");
                Files.writeString(tmp, nuovo + "\n", StandardCharsets.UTF_8);
                Files.move(tmp, f, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                return tenuto.isValid();
            }
        }
    }
}
