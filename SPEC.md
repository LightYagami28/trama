# SPEC: Trama (nucleo v0.1.0)

## Obiettivo

Il nucleo di Trama è finito quando un deposito locale versiona i file con oggetti immutabili identificati dall'hash SHA-256, commit senza blocco globale e riferimenti (ref) aggiornati con compare-and-swap, con la verifica di integrità completa, coverage 100%, zero avvisi in compilazione e test. Il prodotto finale (server, accessi, integrazione, copie virtuali) è nella roadmap.

Trama versiona i progetti di Light con un modello per client sempre connessi, persone e agenti IA in parallelo. Il nucleo attuale è locale (un deposito in una cartella) e fissa i formati dei dati su cui si costruirà il resto.

## Stato attuale verificato

Letto dai file e provato il 2026-11-11, ramo `main`. Repo privato, software proprietario, solo JDK.

| Funzione | Classe | Sorgente |
| --- | --- | --- |
| Archivio per hash | `Archivio` | `src/main/java/trama/Archivio.java` |
| Ref con compare-and-swap | `Ref` | `src/main/java/trama/Ref.java` |
| Indice, alberi, changeset, storia, diff, verifica | `Deposito` | `src/main/java/trama/Deposito.java` |
| CLI | `Cli` | `src/main/java/trama/Cli.java` |
| Test con harness proprio | `Prova` | `src/test/java/trama/Prova.java` |

Versioni lette dai file:

| Componente | Versione | File |
| --- | --- | --- |
| Java | 27 in CI (Temurin); il codice compila anche con la 25 LTS | `.github/workflows/ci.yml`, `build.sh` |
| actions/checkout | v7.0.1 (SHA) | `ci.yml` |
| actions/setup-java | v6.2.0 (SHA) | `ci.yml` |
| SonarSource/sonarqube-scan-action | v8.4.1 (SHA) | `ci.yml` |

Esito del 2026-11-11 con JDK 25.0.5: `./build.sh test` compila con `-Xlint:all -Werror` e riporta «19 passati, 0 falliti». Il codice conta 675 righe tra `src/main` e `src/test`. Coverage: non misurata (nessuno strumento nel JDK; la regola «nessuna libreria di terzi» esclude JaCoCo, vedi decisioni aperte). La prova con JDK 27 in locale non è stata eseguita in questa revisione (da confermare).

CI: job `test` su Linux (matrice con il solo `ubuntu-latest`; il ramo Windows del workflow non scatta) e job `SonarQube Cloud` che esegue `build.sh test` e la scansione con `sonar.qualitygate.wait=true`.

Incongruenze trovate:

- Il vecchio SPEC indicava `actions/setup-java` v6.1.0; il workflow ha v6.2.0.
- `sonar-project.properties` non importa un report di coverage: la coverage Sonar resta vuota.
- Java 27 non è LTS e ha un periodo di aggiornamenti breve; la CI usa 27 mentre la verifica locale era su 25 (decisione aperta).

## Architettura

Modulo unico `trama` (package `trama`), solo JDK. Dipendenze: `Cli -> Deposito -> Archivio, Ref`. Mappatura sui moduli previsti dal README: `trama-archivio` = `Archivio` + `Ref`, `trama-modello` = alberi e changeset in `Deposito`; gli altri sono roadmap. Dettagli in [docs/architettura.md](docs/architettura.md).

### Modello dei dati (su disco)

Cartella `.trama/` nella radice del deposito:

- `oggetti/<hh>/<resto>`: oggetto con hash esadecimale SHA-256 di 64 caratteri (`hh` = primi 2). Contenuto = zlib( `"<tipo> <lunghezza>\0" + dati` ). L'hash è calcolato sugli stessi byte non compressi. In lettura si ricalcola l'hash: se diverso l'oggetto è «corrotto». Scrittura atomica (file temporaneo + rename), idempotente.
- Tipi di oggetto:
  - `blob`: byte del file.
  - `albero`: righe UTF-8 `b|a <hash> <nome>` ordinate per nome (`b` = blob, `a` = sotto-albero), separate da `\n`, senza newline finale. Albero vuoto = zero byte.
  - `changeset`: intestazione `albero <hash>`, `genitore <hash>` (assente nel primo), `autore <testo>`, `data <ISO-8601 UTC>`, riga vuota, messaggio. Il changeset punta all'albero completo; l'elenco dei file cambiati rispetto al primo genitore si ricava confrontando i due alberi (`diff`). Un solo genitore (niente merge ancora).
- `ref/main`: hash del changeset di testa + `\n`. Aggiornato solo con CAS.
- `indice`: righe `hash<TAB>percorso` (percorsi con `/`), ordinate. È la «prossima versione» costruita da `add`.

Percorsi: sempre `/` come separatore, UTF-8; i nomi con newline o tab sono rifiutati; `.trama` è riservato.

### Flussi

- `add`: legge i file, scrive i blob, aggiorna l'indice. Una cartella sostituisce tutte le voci sotto di essa; un percorso non più esistente ma presente nell'indice viene tolto.
- `commit`: costruisce gli alberi dall'indice, scrive il changeset, `CAS(main, genitore_letto, nuovo)`. Se `main` è avanzato nel frattempo: errore, si ripete. Rifiutato se l'albero è identico a quello di testa.
- `diff`: `A|M|D <percorso>` tra due mappe percorso->hash (indice/main, indice/changeset, changeset/changeset).
- `verifica`: percorre `main`, rilegge e ricontrolla changeset, alberi e blob raggiungibili.

### Ref e concorrenza

`Ref.cas` prende un lock per ref creando atomicamente `<ref>.lock` (attesa massima 5 s), confronta, scrive `.tmp` e fa rename atomico, poi toglie il lock. Il lock copre un solo record e non blocca né altri ref né la creazione di oggetti. Provato con 16 thread: vince uno solo.

### CLI

`trama init | add <percorso>... | commit -m <msg> | log | diff [cs [cs]] | verifica | --help`. Codici di uscita 0/1/2. Autore da `TRAMA_AUTORE` o utente di sistema.

## Requisiti funzionali

1. Ogni oggetto è identificato dallo SHA-256 del contenuto non compresso con intestazione di tipo; lo stesso contenuto con tipo diverso dà hash diverso. Accettazione: i test «hash noto SHA-256» e «hash dipende dal tipo» passano.
2. L'archivio è idempotente, regge dati vuoti e grandi, rifiuta oggetti corrotti, mancanti o con contenuto sostituito da un valore valido con hash diverso. Accettazione: i quattro test «archivio: ...» passano.
3. `Ref.cas` ha un solo vincitore con aggiornamenti concorrenti e rifiuta nomi non validi. Accettazione: «ref: creazione e CAS», «ref: nomi non validi», «ref: CAS concorrente, vince uno solo» passano.
4. `init`, `add`, `commit`, `log` producono la storia con alberi deterministici e blob condivisi. Accettazione: «deposito: init, add, commit, storia» e «contenuti identici condivisi, albero deterministico» passano.
5. Un commit è rifiutato se non c'è nulla da registrare o il messaggio è vuoto; i file cancellati sono tolti. Accettazione: «nulla da registrare, messaggio vuoto, file cancellato» passa.
6. Percorsi riservati (`.trama`) e fuori dal deposito sono rifiutati. Accettazione: «percorsi riservati e fuori deposito» passa.
7. Due commit dallo stesso genitore: avanza uno solo. Accettazione: «commit concorrenti, uno solo avanza da stesso genitore» passa.
8. `verifica` controlla tutto il raggiungibile e rileva la corruzione. Accettazione: «verifica ok e rileva corruzione» passa.
9. `Deposito.apri` risale dalle sottocartelle; file binari e nomi con spazi e Unicode sono gestiti. Accettazione: i due test omonimi passano.
10. La CLI risponde a `--help`, senza argomenti e nel flusso completo, con codici di uscita 0/1/2. Accettazione: «cli: --help e nessun argomento» e «cli: flusso init/add/commit/log/diff/verifica» passano.

## Requisiti non funzionali

- Sicurezza (vedi `SECURITY.md`): ogni lettura verifica l'hash; nomi di ref e hash validati (niente `..` né separatori) contro il path traversal; `add` rifiuta percorsi fuori dal deposito e dentro `.trama`; nessun segreto gestito; nessuna rete in questo nucleo.
- Prestazioni: `add` legge interi file in memoria (limite noto); nessun obiettivo numerico oggi (da definire).
- Accessibilità: interfaccia solo testuale, messaggi in italiano.
- Privacy/GDPR: il changeset contiene nome dell'autore e data; nessun altro dato personale.
- Qualità: coverage 100% (oggi non misurata), `javac -Xlint:all -Werror` senza avvisi, SonarCloud A/A/A e hotspot A, nessuna libreria di terzi, azioni di CI all'ultima versione.
- Piattaforme: Windows, Linux e macOS; CI solo su Linux.

## Limiti noti

- Solo locale, un solo ramo (`main`), un solo genitore, nessun merge o rebase.
- Nessun controllo di accesso, firma o audit (previsti in `trama-accessi`).
- `add` legge interi file in memoria; permessi, eseguibili e link simbolici non sono tracciati (solo file regolari).
- `diff` mostra quali file cambiano, non le righe.
- Un lock di ref rimasto dopo un crash (`ref/*.lock`) va rimosso a mano.
- Nessuna garbage collection degli oggetti non raggiungibili.
- Solo SHA-256, senza agilità di algoritmo.

## Roadmap

1. Misurare la coverage con uno strumento accettato e portarla al 100%.
2. Rimuovere il lock di ref orfano in modo sicuro (scadenza o controllo del processo).
3. `trama-derivati`: storia per percorso, blame, liste di salto, calcolati ricorsivamente dai genitori.
4. `trama-protocollo` + `trama-server`: RPC su `com.sun.net.httpserver`, oggetti serviti per hash (riprendibili).
5. `trama-client`, cache, daemon: scaricamento su richiesta, cache limitata.
6. `trama-accessi`: identità per persona o agente con chiavi firmate (`java.security`), permessi per cartella, registro d'audit append-only; l'IA locale non scrive su `main`.
7. `trama-integrazione`: coda senza blocco globale, merge e rebase lato server, test post-integrazione, revert automatico; regole di approvazione da Vaglio.
8. `trama-virtuale`: copie parziali e virtuali (ProjFS, FUSE, File Provider/FSKit).
9. `trama-ponte-git`: import dei metadati, ponte bidirezionale, migrazione.
10. `trama-sorveglianti`.

## Fuori ambito

- Merge, rebase e più rami nel nucleo locale.
- Algoritmi di hash diversi da SHA-256.
- Librerie di terzi.

## Decisioni aperte per il proprietario

- Java 27 (non LTS) in CI oppure LTS 25 in CI e README.
- Come misurare la coverage senza librerie di terzi (strumento proprio, oppure JaCoCo solo come strumento di sviluppo).
- Aggiungere Windows e macOS alla CI (oggi limitata dai minuti di Actions).

## Come verificare

```bash
./build.sh test        # Linux, macOS, Git Bash
./build.ps1 test       # Windows PowerShell
```

Compila con `-Xlint:all -Werror` ed esegue l'harness `trama.Prova`; il risultato atteso termina con «19 passati, 0 falliti». La CI esegue gli stessi comandi a ogni pull request e a ogni push su `main`.
