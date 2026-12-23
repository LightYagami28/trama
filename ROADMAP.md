---
repo: LightYagami28/trama
tags: [roadmap]
---
# Roadmap

## Obiettivo
Sistema di versionamento proprietario di Light, indipendente da Git, scritto in Java con la sola libreria standard, che serve tutti i progetti di Light.

## Fatto recente
- Nucleo funzionante 0.1.0 (2026-10-31): archivio di oggetti immutabili indirizzati per hash (SHA-256, zlib, verifica d'integrità in lettura), alberi e changeset, ref con compare-and-swap, CLI `init/add/commit/log/diff/verifica`.
- `verifica-archivio`: controllo di salute di tutti gli oggetti presenti, anche quelli non raggiungibili da una ref, con codice d'uscita 1 e log dei guasti.
- Blocco dei ref con `FileLock` al posto del file di lock (PR #15).
- CI GitLab reale con build, test e SAST; JDK 27 Temurin in CI (PR #16).
- Documentazione completa (PR #17), pin esatto della feature Java del devcontainer Dependabot (PR #18), README con badge versione e sezioni sicurezza e contribuire (PR #19).
- 26 test superati con JDK 25 e `-Xlint:all -Werror`, zero warning (verifica 2026-11-21).

## In corso
- Nessun lavoro aperto: ultima PR (#19) unita, nessuna PR aperta.
- Decisione aperta: JDK 27 (non LTS) in CI oppure JDK 25 LTS in CI e nel README; il codice compila e passa i test con entrambi.

## Prossimi passi
1. Misurare la copertura con JaCoCo (già in CI) e portarla al 100%.
2. Rimuovere in modo sicuro il blocco di ref orfano (`ref/*.lock`): scadenza o controllo del processo.
3. `trama-derivati`: storia per percorso, blame, liste di salto, calcolati dai genitori.
4. `trama-protocollo` e `trama-server`: RPC su `com.sun.net.httpserver`, oggetti serviti per hash, riprendibili.
5. `trama-client`, cache e daemon: scaricamento su richiesta, cache limitata.
6. `trama-accessi`: identità per persona o agente con chiavi firmate, permessi per cartella, registro d'audit append-only.
7. `trama-integrazione`: coda senza blocco globale, merge e rebase lato server, test post-integrazione, revert automatico, regole di approvazione da Vaglio.
8. `trama-virtuale` (copie di lavoro parziali e virtuali su ProjFS, FUSE, File Provider/FSKit), `trama-ponte-git` (import dei metadati, ponte bidirezionale, migrazione), `trama-sorveglianti`.

## Problemi noti
- Possibile blocco di ref orfano da rimuovere in sicurezza (vedi punto 2).
- Minuti GitHub Actions limitati: la CI GitHub gira solo su Linux, Windows è verificato in locale.

## Blocchi
- Decisione di Light sul linguaggio delle Officine: la Roadmap Officine del 2026-11-09 indica Go 1.27, mentre Trama è in Java; la scelta Go/Java è ancora da sciogliere.
- Scelta tra JDK 27 e JDK 25 LTS in CI e nel README.

## Come proporre una voce
Apri una discussione nella categoria Ideas ([Discussions](https://github.com/LightYagami28/trama/discussions)); le voci accettate ricevono l'etichetta `roadmap`.

## Riferimenti
- Dettaglio tecnico: sezione «Roadmap» di [SPEC.md](SPEC.md), riletta e confrontata con il codice il 2026-11-21.
- Fuori ambito e decisioni aperte per il proprietario: [SPEC.md](SPEC.md).
