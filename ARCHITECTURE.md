# Architettura

Pacchetto `trama`, solo JDK, circa 400 righe in `src/main/java`. Motivazioni in [docs/adr/](docs/adr/README.md) e [docs/architettura.md](docs/architettura.md).

```
Cli  ->  Deposito  ->  Archivio   (oggetti per hash, immutabili)
                   ->  Ref        (compare-and-swap su un record)
```

| Classe | Ruolo |
|---|---|
| `Cli` | traduce argomenti in chiamate ed errori in codici d'uscita (0, 1, 2); `esegui(cwd, args, out, err)` è richiamabile dai test |
| `Deposito` | cartella `.trama`: indice di staging, alberi (ricorsivi, ordinati, deterministici), changeset, storia, diff, verifica |
| `Archivio` | `metti(tipo, dati) -> hash` e `leggi(hash)` con verifica; nessuna conoscenza di alberi o changeset |
| `Ref` | unico punto di serializzazione: avanzamento di `main` con compare-and-swap e file di blocco |

## Su disco
`.trama/` contiene gli oggetti, `ref/` (con i file `*.lock` durante l'aggiornamento) e `indice` (righe `hash<TAB>percorso`, scritto in modo atomico).

## Test
`src/test/java/trama/Prova.java`: harness proprio, lanciato con `./build.sh test`.
