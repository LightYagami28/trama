# Domande frequenti

### Trama sostituisce git?
Non ancora: oggi è un deposito locale con un solo ramo (`main`), un genitore e nessun merge o rebase. Il ponte con git è in roadmap.

### Cosa serve per usarlo?
Il JDK (provato con la 25; la CI usa la 27, il codice compila anche con la 25). `./build.sh test` produce `out/trama.jar`.

### Come comincio?
`java -jar out/trama.jar init`, poi `add <percorsi>`, `commit -m "messaggio"`, `log`, `diff`, `verifica`.

### Chi è l'autore dei commit?
La variabile d'ambiente `TRAMA_AUTORE`, altrimenti il nome utente del sistema.

### Dove stanno i dati?
Nella cartella `.trama` del deposito: oggetti per hash (SHA-256, compressi con zlib, verificati in lettura), `ref/` e `indice`.

### Cosa fa `verifica`?
Controlla l'integrità degli oggetti raggiungibili da `main` e segnala oggetti mancanti o corrotti.

### Cosa non viene tracciato?
Permessi, eseguibili e link simbolici: solo file regolari. `diff` mostra quali file cambiano, non le righe.

Non trovi la risposta? Vedi [TROUBLESHOOTING.md](TROUBLESHOOTING.md) per gli errori e le [Discussions](https://github.com/LightYagami28/trama/discussions) per il resto.
