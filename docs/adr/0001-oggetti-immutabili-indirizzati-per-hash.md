# ADR 0001: Oggetti immutabili indirizzati per hash

- Stato: accettata
- Data: 2026-10-31

## Contesto
Il versionamento deve poter crescere in rete senza copie complete né packfile.

## Decisione
Archivio di oggetti SHA-256 compressi con zlib e verificati in lettura; nessuna conoscenza di alberi nell'archivio.

## Conseguenze
Oggetti condivisi e verificabili; solo SHA-256, senza agilità di algoritmo (limite noto).
