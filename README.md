# Trama

Sistema di versionamento proprietario di Light, ispirato ai **principi** pubblicati
da Anthropic per Scion (<https://www.anthropic.com/engineering/redesigning-source-control>).
Nessun codice di Scion è pubblico: le idee di architettura sono riprese, il codice è
tutto nostro, senza librerie di terzi, per Windows, Linux e macOS.

Prodotto **indipendente**: serve tutti i progetti di Light (Mondo Reale,
ReTechRevive, repository GitHub, ROM, vault…). La revisione del codice è un sistema
separato: **Vaglio** (`E:\repo\vaglio`), che parla con Trama tramite API.

Stato: progetto. Nessun codice ancora.

## Perché non git
Git presuppone client offline con copia completa. Da noi quasi ogni client è un
agente o un job sempre connesso (Claude e l'IA locale lavorano in parallelo): servono
integrazioni lato server, code senza blocco globale, scaricamento su richiesta.

## Principi
1. Client sempre connessi, dati scaricati su richiesta.
2. Il server calcola storia, blame, commit, merge e rebase; il client tiene una cache
   limitata, scrive i file e osserva il filesystem.
3. Versionamento come servizio: tutto è un'API (test, bisect e revert senza copia locale).
4. Scalabilità orizzontale: nessuna copia completa, nessun packfile, nessuna manutenzione.
5. Commit economici, incrementali e senza lock; ref solo per `main` e rilasci.
6. Copie di lavoro facoltative, parziali o virtuali.

## Modello dei dati
- **Changeset**: voce di un registro di scrittura; elenca i file cambiati rispetto al
  primo genitore con puntatori per contenuto a blob compressi. Creato sul server,
  subito visibile ovunque.
- **Oggetti immutabili** indirizzati per hash (hash e compressione nostri).
- **Ref**: compare-and-swap su un solo record, separato dalla creazione dei changeset.
- **Dati derivati** (blame, storia per percorso, liste di salto, copie, indici) con un
  unico meccanismo ricorsivo dai genitori, calcolati subito o su richiesta.
- **Archiviazione**: motore nostro a registro con transazioni e verifica d'integrità;
  blob in archivio per contenuto su disco.

## Livelli
`trama-server` (autorevole) · `trama-cache` (facoltativa, solo memoria) ·
`trama-daemon` (uno per macchina, snapshot periodico). Stesse RPC su tutti i livelli,
livelli isolati, oggetti immutabili serviti senza coordinamento.

## Protocollo
Il client chiede solo gli alberi e i blob che vuole, dalla radice in giù; ogni
richiesta è un oggetto immutabile → trasferimenti riprendibili. Trasporto e
autenticazione nostri.

## Copie di lavoro
Parziali (solo cartelle richieste) o virtuali (file materializzati alla lettura):
ProjFS su Windows, protocollo FUSE implementato da noi su Linux, File Provider/FSKit
su macOS.

## Integrazione
Commit, rebase e merge sul server; coda d'integrazione senza blocco globale; test
dopo l'integrazione e prima del rilascio; conflitti risolti dagli agenti; revert
automatico se i test falliscono. Le regole di approvazione vengono da Vaglio.

## Accessi
Identità per persona e per agente (Light, Claude, IA locale) con chiavi firmate;
permessi per repository e per singola cartella; l'IA locale non scrive mai su `main`;
registro d'audit immutabile.

## Operatività
Simulazioni ermetiche, fuzzing, limiti di traffico; sorveglianti (agenti dedicati a
daemon, cache e coda) che leggono telemetria e log.

## Migrazione da git
1. Solo metadati (storia, ascendenza, blame) importati da git.
2. Contenuti e copie di lavoro con il protocollo proprio.
3. Ponte bidirezionale con git (GitHub/GitLab come copia esterna).
4. Passaggio definitivo quando tutto è collaudato e c'è una copia fuori sede.

## Moduli previsti
`trama-modello`, `trama-archivio`, `trama-derivati`, `trama-server`,
`trama-protocollo`, `trama-client`, `trama-virtuale`, `trama-integrazione`,
`trama-accessi`, `trama-ponte-git`, `trama-sorveglianti`.

Licenza: proprietaria, tutti i diritti riservati a Light.
