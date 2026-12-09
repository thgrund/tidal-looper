# Tidal Looper Roadmap and Concepts

## Optimierung des User Interfaces

General Informations:

Funktionsabbildung

- Replace Record
- Overdub Record
- Löschen
- Abspielen

TidalCycles: 

- Alles was über Patterns abgebildet wird und im Loop läuft
- Nur OSC in/out
- Läuft in einer separaten Funktion (kompatibel mit d1,d2... und meiner Komposition)
- Tupel -> ("rlooper1", s "looper" # linput 1) zu `p "rlooper1" # s "looper" # linput 1 

SuperCollider

- OSC zu MIDI Mapping
- Alles was nur einmal getriggert
- Direkter Zugang zum Looper (baut auf SuperDirt auf)
- Ein UI-Interface für Looper (Steuerung über MIDI und über TidalCycles)
- Trigger TC code gesynct mit der GlobalClock

## SuperCollider

## TidalCycles

