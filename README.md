# Trama
![License](https://img.shields.io/github/license/LightYagami28/trama) ![Version](https://img.shields.io/badge/version-0.1.0-informational) ![Stars](https://img.shields.io/github/stars/LightYagami28/trama)

Sistema di versionamento proprietario di Light, ispirato ai **principi** pubblicati da
Anthropic per Scion (<https://www.anthropic.com/engineering/redesigning-source-control>).
Nessun codice di Scion e' pubblico: le idee sono riprese, il codice e' tutto nostro,
senza librerie di terzi (solo JDK), per Windows, Linux e macOS.

Prodotto **indipendente**: serve tutti i progetti di Light. La revisione del codice e' un
sistema separato, **Vaglio** (`E:\repo\vaglio`), che parla con Trama tramite API.

## Stato: nucleo funzionante (v0.1.0)

Implementato e testato:
- archivio di oggetti immutabili indirizzati per hash (SHA-256, compressione zlib, verifica d'integrita' in lettura);
- alberi e **changeset** (albero completo + genitore + autore + data + messaggio);
- **ref** con compare-and-swap su un solo record, senza blocco globale;
- CLI: `init`, `add`, `commit`, `log`, `diff`, `verifica`.

Non ancora implementato (vedi [SPEC.md](SPEC.md), sezione Roadmap): server, cache, daemon,
protocollo di rete, copie di lavoro parziali/virtuali, coda d'integrazione, accessi e
audit, ponte con git, dati derivati (blame ecc.), sorveglianti.

Non pubblicato: nessun rilascio ufficiale oltre al nucleo v0.1.0.

## Requisiti
JDK 27 (provato con Temurin 27, usato anche dalla CI). Il codice compila anche con JDK 25 LTS (vedi SPEC.md). Nient'altro: niente Maven, Gradle o librerie.

## Compilare e provare
```sh
./build.sh test        # Linux, macOS, Git Bash
./build.ps1 test       # Windows PowerShell
```
Produce `out/trama.jar`. `build` compila senza test; `clean` ripulisce. La CI GitLab (`.gitlab-ci.yml`) esegue `build.sh build`, `build.sh test` e l'analisi SAST su JDK 27 Temurin.

## Uso
```sh
java -jar out/trama.jar init
java -jar out/trama.jar add file.txt cartella/
java -jar out/trama.jar commit -m "messaggio"
java -jar out/trama.jar log
java -jar out/trama.jar diff            # indice contro main
java -jar out/trama.jar diff <cs1> <cs2>
java -jar out/trama.jar verifica
java -jar out/trama.jar --help
```
Configurazione: variabile d'ambiente `TRAMA_AUTORE` (altrimenti il nome utente del sistema).
Codici d'uscita: 0 ok, 1 errore, 2 uso errato.

## Struttura
| Percorso | Ruolo |
|---|---|
| `src/main/java/trama` | codice del client CLI |
| `src/test/java/trama` | test (classe `trama.Prova`, senza framework esterni) |
| `build.sh`, `build.ps1`, `Makefile` | compilazione, test e pulizia |
| `docs/` | architettura, sviluppo, indice e ADR |
| `out/` | artefatti di build (ignorata da git) |

## Principi (dal progetto)
1. Client sempre connessi, dati scaricati su richiesta.
2. Il server calcola storia, blame, commit, merge e rebase; il client tiene una cache limitata.
3. Versionamento come servizio: tutto e' un'API.
4. Scalabilita' orizzontale: nessuna copia completa, nessun packfile, nessuna manutenzione.
5. Commit economici, incrementali e senza lock; ref solo per `main` e rilasci.
6. Copie di lavoro facoltative, parziali o virtuali.

## Documentazione
[SPEC.md](SPEC.md) · [docs/architettura.md](docs/architettura.md) · [docs/sviluppo.md](docs/sviluppo.md) · [ARCHITECTURE.md](ARCHITECTURE.md) · [ROADMAP.md](ROADMAP.md) · [FAQ.md](FAQ.md) · [TROUBLESHOOTING.md](TROUBLESHOOTING.md) · [GLOSSARY.md](GLOSSARY.md) · [docs/adr/](docs/adr/README.md) · [SECURITY.md](SECURITY.md) · [CHANGELOG.md](CHANGELOG.md) · [CONTRIBUTING.md](CONTRIBUTING.md) · [SUPPORT.md](SUPPORT.md) · [indice](docs/README.md). Con `make` (vedi `Makefile`) si richiamano gli stessi script di build e test.

## Sicurezza
Segnalazioni in privato con i canali di [SECURITY.md](SECURITY.md); non aprire issue pubbliche con dettagli sfruttabili.

## Contribuire
Cambiamenti non banali: prima una issue o una [Discussion](https://github.com/LightYagami28/trama/discussions). Ramo dedicato, commit firmati GPG, test aggiornati. Dettagli in [CONTRIBUTING.md](CONTRIBUTING.md).

## Crediti
Autore e titolare: Light (Alessandro Maule). Vedi [AUTHORS.md](AUTHORS.md) e [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Licenza
Proprietaria, tutti i diritti riservati a Light (Alessandro Maule). Vedi [LICENSE](LICENSE).
