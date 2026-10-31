# Trama - specifica (nucleo v0.1.0)

## Scopo
Versionare i progetti di Light con un modello pensato per client sempre connessi (persone e agenti IA in parallelo): oggetti immutabili per hash, commit senza blocco globale, ref con compare-and-swap. Il nucleo attuale e' locale (un deposito in una cartella) e fissa i formati dei dati su cui si costruira' il resto.

## Funzionalita' del nucleo
| Funzione | Dove |
|---|---|
| Archivio per hash | `Archivio` |
| Ref con CAS | `Ref` |
| Indice, alberi, changeset, storia, diff, verifica | `Deposito` |
| CLI | `Cli` |

## Architettura
Modulo unico `trama` (package `trama`), solo JDK. Dipendenze: `Cli -> Deposito -> Archivio, Ref`. Mappatura sui moduli previsti dal README: `trama-archivio` = `Archivio`+`Ref`, `trama-modello` = alberi/changeset in `Deposito`; gli altri sono roadmap. Dettagli in [docs/architettura.md](docs/architettura.md).

## Modello dei dati (su disco)
Cartella `.trama/` nella radice del deposito:
- `oggetti/<hh>/<resto>`: oggetto con hash esadecimale SHA-256 di 64 caratteri (`hh` = primi 2). Contenuto = zlib( `"<tipo> <lunghezza>\0" + dati` ). L'hash e' calcolato sugli stessi byte non compressi. In lettura si ricalcola l'hash: se diverso l'oggetto e' "corrotto". Scrittura atomica (file temporaneo + rename), idempotente.
- Tipi di oggetto:
  - `blob`: byte del file.
  - `albero`: righe UTF-8 `b|a <hash> <nome>` ordinate per nome (`b` = blob, `a` = sotto-albero), separate da `\n`, senza newline finale. Albero vuoto = zero byte.
  - `changeset`: intestazione `albero <hash>`, `genitore <hash>` (assente nel primo), `autore <testo>`, `data <ISO-8601 UTC>`, riga vuota, messaggio. Il changeset punta all'albero completo; l'elenco dei file cambiati rispetto al primo genitore si ricava confrontando i due alberi (`diff`). Un solo genitore (niente merge ancora).
- `ref/main`: hash del changeset di testa + `\n`. Aggiornato solo via CAS.
- `indice`: righe `hash<TAB>percorso` (percorsi con `/`), ordinate. E' la "prossima versione" costruita da `add`.

Percorsi: sempre `/` come separatore, UTF-8; i nomi con newline o tab sono rifiutati; `.trama` e' riservato.

## Flussi
- `add`: legge i file, scrive i blob, aggiorna l'indice. Una cartella sostituisce tutte le voci sotto di essa; un percorso non piu' esistente ma presente nell'indice viene tolto.
- `commit`: costruisce gli alberi dall'indice, scrive il changeset, `CAS(main, genitore_letto, nuovo)`. Se main e' avanzato nel frattempo: errore, si ripete. Rifiutato se l'albero e' identico a quello di testa.
- `diff`: `A|M|D <percorso>` tra due mappe percorso->hash (indice/main, indice/changeset, changeset/changeset).
- `verifica`: percorre main, rilegge e ricontrolla changeset, alberi e blob raggiungibili.

## Ref e concorrenza
`Ref.cas` prende un lock per ref creando atomicamente `<ref>.lock` (attesa max 5 s), confronta, scrive `.tmp` e fa rename atomico, poi toglie il lock. Il lock copre un solo record e non blocca ne' altri ref ne' la creazione di oggetti. Provato con 16 thread: vince uno solo.

## CLI
`trama init | add <percorso>... | commit -m <msg> | log | diff [cs [cs]] | verifica | --help`. Uscite 0/1/2. Autore da `TRAMA_AUTORE` o utente di sistema.

## Stack e versioni
Java **27** (Temurin 27+35, feature release del 2026-09-15, ultima GA su api.adoptium.net il 2026-10-31), installata senza amministratore in `E:\tools\jdk27`. La LTS e' la 25 (installata nel sistema: 25.0.5). Il codice non usa funzioni specifiche della 27: compila anche con la 25. La 27 non e' LTS e ha un periodo di aggiornamenti breve: se serve supporto lungo, passare alla LTS in CI e README. Build: `javac` e `jar` via `build.sh`/`build.ps1`. Test: harness proprio `trama.Prova`. CI: GitHub Actions (checkout v7.0.1, setup-java v6.1.0, fissate per SHA), solo Linux (minuti Actions limitati; Windows verificato in locale).

## Sicurezza
- Integrita': ogni lettura verifica l'hash; `verifica` controlla tutto il raggiungibile.
- Nomi di ref e hash validati (no `..`, no separatori) contro path traversal.
- `add` rifiuta percorsi fuori dal deposito e dentro `.trama`.
- Nessun segreto gestito; nessuna rete in questo nucleo. Vedi [SECURITY.md](SECURITY.md).

## Limiti noti
- Solo locale, un solo ramo (`main`), un solo genitore, nessun merge/rebase.
- Nessun controllo di accesso, firma o audit (previsti in `trama-accessi`).
- `add` legge interi file in memoria; permessi/eseguibili e link simbolici non tracciati (solo file regolari).
- `diff` mostra quali file cambiano, non le righe.
- Un lock di ref rimasto dopo un crash (`ref/*.lock`) va rimosso a mano.
- Nessuna garbage collection degli oggetti non raggiungibili.
- Solo SHA-256, senza agilita' di algoritmo.

## Roadmap verso il README
1. `trama-derivati`: storia per percorso, blame, liste di salto, calcolati ricorsivamente dai genitori.
2. `trama-protocollo` + `trama-server`: RPC su `com.sun.net.httpserver`, oggetti serviti per hash (riprendibili).
3. `trama-client`, cache, daemon: scaricamento su richiesta, cache limitata.
4. `trama-accessi`: identita' per persona/agente con chiavi firmate (`java.security`), permessi per cartella, registro d'audit append-only; l'IA locale non scrive su `main`.
5. `trama-integrazione`: coda senza blocco globale, merge/rebase lato server, test post-integrazione, revert automatico; regole di approvazione da Vaglio.
6. `trama-virtuale`: copie parziali e virtuali (ProjFS, FUSE, File Provider/FSKit).
7. `trama-ponte-git`: import metadati, ponte bidirezionale, migrazione.
8. `trama-sorveglianti`.
