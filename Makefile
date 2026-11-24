# Richiama gli script esistenti (trama: solo JDK 26, nessun altro strumento).
.PHONY: help build test clean version

help:
	@echo "make build    compila e crea out/trama.jar"
	@echo "make test     compila e lancia i test"
	@echo "make clean    toglie out/"
	@echo "make version  stampa la versione (file VERSION)"

build:
	./build.sh build

test:
	./build.sh test

clean:
	rm -rf out

version:
	@cat VERSION
