# Changelog

Tutte le modifiche rilevanti sono qui, nel formato di [Keep a Changelog](https://keepachangelog.com/it-IT/1.1.0/).

## [Non rilasciato]

### Aggiunto
- Analisi SonarQube Cloud in CI con copertura JaCoCo 0.8.16 (checksum verificato).
- File di progetto: ROADMAP, FAQ, ARCHITECTURE, TROUBLESHOOTING, GLOSSARY, ADR, AUTHORS, ACKNOWLEDGMENTS, CITATION.cff, THIRD_PARTY_NOTICES, VERSION, Makefile, dev container, modelli per le Discussions, etichette e loro sincronizzazione.
- `.env.example` con la variabile `TRAMA_AUTORE`.

### Modificato
- SPEC aggiornata e verificabile contro il codice (2026-11-11).
- README: badge della versione, sezioni "Sicurezza" e "Contribuire".
- Dependabot: controllo settimanale, massimo 5 PR aperte, cooldown di 7 giorni.

### Corretto
- Costruttore privato di `Cli`, spostamento atomico degli oggetti e commit con genitore atteso collaudabili.
- Test estesi ad archivio, ref con blocco, deposito, alberi e changeset corrotti, riga di comando.

## 0.1.0 - 2026-10-31
Primo nucleo funzionante: archivio per hash (SHA-256, zlib, verifica), alberi e changeset, ref con compare-and-swap, CLI `init/add/commit/log/diff/verifica`, harness di test proprio (19 casi), script `build.sh` e `build.ps1`, CI GitHub Actions su solo Linux (minuti Actions limitati; Windows verificato in locale), documentazione.
