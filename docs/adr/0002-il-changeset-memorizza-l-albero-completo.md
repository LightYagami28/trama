# ADR 0002: Il changeset memorizza l'albero completo

- Stato: accettata
- Data: 2026-10-31

## Contesto
Memorizzare delta complicherebbe la lettura.

## Decisione
Ogni changeset contiene l'albero intero; con alberi condivisi per hash il costo di spazio è basso e i delta si derivano al volo.

## Conseguenze
Lettura semplice; i dati derivati (blame, storia per percorso) arriveranno con `trama-derivati`.
