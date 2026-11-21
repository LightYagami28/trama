# Sicurezza

Software proprietario in sviluppo. Non esporre un deposito Trama su rete: il nucleo non ha autenticazione.

Segnalazioni: scrivere privatamente al titolare (Light); non aprire issue pubbliche. Non inserire segreti nei depositi: Trama non li cifra.

Garanzie attuali: verifica d'integrita' degli oggetti per hash, validazione dei nomi di ref/hash e dei percorsi. Limiti e roadmap in [SPEC.md](SPEC.md).

## Checklist applicate (2026-11-21)

Data: 2026-11-21. Protocollo: `Sistema riscrittura completa` (riscrittura completa ma non integrale, API e comportamento preservati; HTTPS obbligatorio; OWASP Top 10 2025; NIST CSF 2.0 / SSDF SP 800-218; PR atomiche). Stack: Java 25 LTS, solo JDK, deposito di versionamento locale senza rete e senza dipendenze di terzi.

### Checklist esaminate

| Checklist | Esito |
|---|---|
| `Checklist sicurezza Java e Kotlin.md` | applicata — dettaglio sotto |
| `Checklist sicurezza database.md` | non applicabile: nessun DBMS, SQL o credenziali DB; archivio di oggetti content-addressed su filesystem |
| `Checklist sicurezza codice siti web.md` | non applicabile: nessun server HTTP, endpoint, cookie, CORS o CSRF |
| `Checklist sicurezza codice C#.md`, `... codice Go.md`, `... libreria PHP.md`, `... Python.md`, `... TypeScript e JavaScript.md`, `... Rust.md`, `... Lua.md`, `... C e C++.md` | non applicabile: nessun codice in queste lingue |
| `Checklist sicurezza PowerShell.md` | applicabile a `build.ps1`: `$ErrorActionPreference = 'Stop'`, argomenti separati, nessun `Invoke-Expression`, nessun segreto |
| `Checklist sicurezza Shell e Bash.md` | applicabile a `build.sh`: `set -Eeuo pipefail`, percorso risolto, argomenti separati, nessun `eval`/`source` |
| `Checklist sicurezza CI CD e container.md` | non applicabile al codice: workflow CI rimossi dai repo privati su richiesta, nessun container |
| `security_rules_max.txt` | applicata — regole A–G |

### Dettaglio — Java e Kotlin

**1. Build e dipendenze.** JDK 25 LTS con `--release 25`; zero dipendenze di terzi, quindi lockfile/SBOM/dependency-check non applicabili. SAST: `javac -Xlint:all -Werror`; verifica d'integrità degli oggetti tramite SHA-256 (`Archivio.leggi`). SpotBugs/Checkstyle non applicabili. Nessuna soppressione.

**2. Validazione e injection.** Hash con regex `[0-9a-f]{64}` e nomi di ref con allowlist `[A-Za-z0-9._-]+` (`Ref.file`); percorsi risolti e verificati dentro la radice del deposito (`Deposito.aggiungi`); rifiuto dei percorsi riservati `.trama/`; messaggi e autore con controllo dei caratteri di controllo (`Deposito.commit`). Alberi e changeset validati campo per campo. SQL parametrizzato, colonne dinamiche e deserializzazione: non applicabili — nessun DB e nessun `ObjectInputStream`.

**3. Autenticazione e autorizzazione.** Non applicabili: CLI locale monoutente, nessun endpoint o sessione. Il deposito non va esposto in rete senza autenticazione: limite esplicitamente documentato all'inizio di questo file. La concorrenza è gestita con CAS atomico su file e lock con timeout (`Ref.cas`), non con un modello di permessi.

**4. Crittografia, log e risorse.** SHA-256 + Deflater per l'archivio; nessun MD5/SHA-1 e nessuna cifratura (i segreti non vanno nel deposito). Warning LOG su oggetti corrotti senza dati sensibili. `try-with-resources` per stream; scritture atomiche con file temporanei rimossi anche in caso di errore (`sposta`). Nessun `Runtime.exec` e nessun processo esterno.

**5. JVM e container.** JDK 25 LTS; JMX/debug non attivi. Container non applicabile (CLI locale). Test: 26 prove, inclusi casi negativi, corruzione, concorrenza e percorsi; zero test saltati.

### Regole trasversali obbligatorie

- **HTTPS:** nessun URL di rete nel codice; zero `http://` nei sorgenti.
- **OWASP Top 10 2025:** A01/A02/A03/A07 non applicabili (locale, zero dipendenze, zero auth); A04 coperto da SHA-256; A05 coperto da validazione hash/ref/percorsi; A06 coperto da CAS e limiti di lock; A08 coperto da verifica d'integrità; A09 coperto da log solo su errori di integrità; A10 coperto da errori espliciti.
- **OWASP LLM Top 10 2025:** non applicabile — nessun LLM/GenAI/RAG.
- **NIST CSF 2.0 / SSDF:** threat model e limiti in `SPEC.md`, build riproducibile con JDK pinnato.
- **ZERO errori, warning, soppressioni:** build con `-Xlint:all -Werror`; nessuna direttiva di soppressione.
- **Commit atomici:** firmati GPG come Light Yagami, senza tracce di AI; workflow non aggiunti.

### Approfondimento avanzato

Voci di processo in `SPEC.md`. La cifratura a riposo e l'autenticazione non sono implementate: sono limiti noti del nucleo, non violazioni nascoste; il deposito resta locale.

### Verifica (2026-11-21)

Comando: `powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 test` (javac 25.0.5, `--release 25 -Xlint:all -Werror`).
Esito: `26 passati, 0 falliti`; `EXIT=0`. Warning: 0. Soppressioni: 0.
Comando aggiuntivo: `bash -n build.sh` → `BASH_N_EXIT=0`. `bash build.sh test` non verificato in questo ambiente (bash WSL: solo `javac.exe`); verifica ufficiale via `build.ps1`.
