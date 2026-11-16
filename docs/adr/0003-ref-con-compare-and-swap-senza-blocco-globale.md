# ADR 0003: Ref con compare-and-swap, senza blocco globale

- Stato: accettata
- Data: 2026-10-31

## Contesto
Creare commit non deve richiedere lock.

## Decisione
Solo l'avanzamento di `main` è serializzato, con un lock di ref a vita breve.

## Conseguenze
Un lock orfano dopo un crash va rimosso a mano (in roadmap).
