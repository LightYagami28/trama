# Sviluppo

- Strumenti: solo JDK (27 consigliato). Nessuna libreria o framework esterno, nemmeno per i test.
- `./build.sh test` o `./build.ps1 test` compilano con `-Xlint:all -Werror`, creano `out/trama.jar` e lanciano `trama.Prova`.
- Test: `src/test/java/trama/Prova.java`, mini harness nostro. Aggiungere un caso con `test("nome", () -> {...})`; helper `ok`, `uguali`, `fallisce`, `cli(cwd, args...)`. Esce con codice 1 se un caso fallisce.
- Intestazione di copyright in ogni file sorgente.
- Compatibilita': percorsi interni sempre con `/`; niente dipendenze dal separatore di sistema o dalle fine riga.
- Flusso: ramo nuovo, PR, CI verde (Linux, Windows, macOS), `gh pr merge --squash --delete-branch`.
- Aggiornare `CHANGELOG.md` e `SPEC.md` a ogni cambio di formato dati.
