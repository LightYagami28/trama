# Glossario

Termini usati in Trama e nella sua documentazione.

- **Deposito**: la cartella con `.trama` (oggetti, ref, indice).
- **Oggetto**: dato immutabile indirizzato dal suo hash SHA-256: blob (file), albero, changeset.
- **Albero**: elenco ordinato di nomi e hash, costruito in modo deterministico: stesso indice, stesso hash.
- **Changeset**: albero completo, genitore, autore, data e messaggio: l'equivalente del commit.
- **Ref**: puntatore con nome (oggi solo `main`) aggiornato con compare-and-swap.
- **Compare-and-swap**: aggiornamento che riesce solo se il valore atteso è ancora quello corrente; unico punto di serializzazione.
- **Indice**: l'elenco di percorsi e hash preparato da `add` per il prossimo commit.
- **Scion**: il sistema di cui Anthropic ha pubblicato i principi; Trama ne riprende le idee, non il codice.
- **Nucleo**: la prima versione funzionante (0.1.0): solo ciò che il codice fa oggi; il resto è in ROADMAP.md.
- **Harness di test**: il piccolo programma di prova scritto nel repository (nessuna libreria di test di terzi).
- **Solo JDK**: regola del progetto: nessuna dipendenza di terzi nel codice, solo la libreria standard di Java.
