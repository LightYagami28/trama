# Risoluzione dei problemi

I messaggi sono quelli stampati dal programma (Trama); cerca il testo nel sorgente con `grep -rn "<testo>" src/main/java`.

## Prima di tutto
- `java -version` deve riportare 25 (provato con Temurin 25.0.5).
- `./build.sh` (Linux, macOS, Git Bash) o `./build.ps1` (Windows PowerShell) dalla radice del repository: compila con `-Xlint:all -Werror`, quindi anche un avviso blocca la build.

### `nessun deposito Trama (eseguire: trama init)`
Sei fuori da un deposito: esegui `init` nella cartella di lavoro.

### `deposito gia' inizializzato`
`init` è già stato eseguito qui.

### `nulla da registrare`
L'indice coincide con `main`: usa `add` prima di `commit`.

### `uso: commit -m <messaggio>  /  messaggio obbligatorio`
Il messaggio manca o è vuoto.

### `main e' avanzato nel frattempo: ripetere il commit`
Un altro processo ha scritto su `main` tra la lettura e l'aggiornamento (compare-and-swap): ripeti il commit.

### `ref bloccato: main`
È rimasto un file `.trama/ref/main.lock` dopo un crash: controllato che nessun altro processo Trama sia in esecuzione, va rimosso a mano (limite noto, in roadmap).

### `oggetto mancante: ...  /  oggetto corrotto: ...  /  albero corrotto  /  changeset corrotto`
Il deposito è danneggiato; `verifica` indica quale oggetto. Ripristina `.trama` da una copia.

### `fuori dal deposito: ...  /  percorso riservato: ...  /  percorso inesistente: ...  /  nome file non supportato: ...`
`add` accetta solo percorsi esistenti dentro il deposito, escluso `.trama`.

### `add: servono percorsi  /  diff: al piu' due changeset  /  comando sconosciuto`
Errori d'uso (codice d'uscita 2): vedi `--help`.
