# Roadmap

Stato: Trama è alla versione 0.1.0 (primo nucleo funzionante). La fonte di dettaglio è la sezione «Roadmap» di [SPEC.md](SPEC.md), riletta e confrontata con il codice il 2026-11-21; questo file ne è la vista corta.

Decisione aperta: Java 27 (non LTS) in CI oppure LTS 25 in CI e nel README (SPEC.md). Il codice compila e supera i test con JDK 25.

## Completato

- `verifica-archivio` e `Archivio.verificaIntegrita()`: controllo di salute di tutti gli oggetti presenti, compresi quelli non raggiungibili da una ref, con codice d'uscita 1 e log dei guasti.

## Prossimi passi, in ordine di priorità

1. Misurare la copertura con uno strumento accettato (JaCoCo è già usato in CI) e portarla al 100%.
2. Rimuovere in modo sicuro il blocco di ref orfano (`ref/*.lock`): scadenza o controllo del processo.
3. `trama-derivati`: storia per percorso, blame, liste di salto, calcolati dai genitori.
4. `trama-protocollo` e `trama-server`: RPC su `com.sun.net.httpserver`, oggetti serviti per hash, riprendibili.
5. `trama-client`, cache, daemon: scaricamento su richiesta, cache limitata.
6. `trama-accessi`: identità per persona o agente con chiavi firmate, permessi per cartella, registro d'audit append-only.
7. `trama-integrazione`: coda senza blocco globale, merge e rebase lato server, test post-integrazione, revert automatico, regole di approvazione da Vaglio.
8. `trama-virtuale`: copie di lavoro parziali e virtuali (ProjFS, FUSE, File Provider/FSKit).
9. `trama-ponte-git`: import dei metadati, ponte bidirezionale, migrazione.
10. `trama-sorveglianti`.

## Non previsto

Vedi la sezione «Fuori ambito» di [SPEC.md](SPEC.md). Le decisioni ancora aperte sono nella sezione «Decisioni aperte per il proprietario» dello stesso file.

## Come proporre una voce

Apri una discussione nella categoria Ideas ([Discussions](https://github.com/LightYagami28/trama/discussions)); le voci accettate ricevono l'etichetta `roadmap`.

## Verifica 2026-11-21

Rianalisi completata: `./build.ps1 test` con JDK 25 e `-Xlint:all -Werror`
(26 test superati, 0 falliti, 0 warning). Nessuna soppressione presente nei sorgenti.