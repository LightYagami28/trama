# Architettura del nucleo

```
Cli  ->  Deposito  ->  Archivio   (oggetti per hash, immutabili)
                   ->  Ref        (compare-and-swap su un record)
```
- **Archivio**: nessuna conoscenza di alberi o changeset; solo `metti(tipo, dati) -> hash` e `leggi(hash)` con verifica. Con il server sara' la stessa interfaccia dietro una RPC.
- **Ref**: l'unico punto di serializzazione. Creare oggetti non richiede lock; solo l'avanzamento di `main` e' contenuto.
- **Deposito**: indice di staging, costruzione degli alberi (ricorsiva, ordinata per nome, deterministica: stesso indice => stesso hash), changeset, storia, diff, verifica.
- **Cli**: traduce argomenti in chiamate ed errori in codici d'uscita; `esegui(cwd, args, out, err)` e' richiamabile dai test senza avviare processi.

Scelta chiave: il changeset memorizza l'albero completo (non un elenco di delta). Con alberi condivisi per hash il costo di spazio e' basso e i delta si derivano al volo; i dati derivati veri arrivano con `trama-derivati`.
