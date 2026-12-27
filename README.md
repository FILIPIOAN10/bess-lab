# BESS-Lab

A battery of 100 kW / 200 kWh that exists only on the computer, and a program that tests it as at commissioning. The simulator
hides faults, and the test program does not know which. So we can count honestly how many it finds.

> **Status:** stage 1 of 6. The battery works on its own; nothing talks to it yet.

| Path | What it is |
|---|---|
| [docs/ETAPA-0.md](docs/ETAPA-0.md) | the diagram and the sums, explained in Romanian. Start here |
| [docs/ETAPA-1.md](docs/ETAPA-1.md) | the simulated battery: one full cycle, the losses, the limits |
| `plant/signals.csv` | the values and commands of the battery, the inverter and the meter |
| `answers/` | 12 hidden faults and 4 healthy cases. The test program may never read them |
| `sunspec/` | the official register maps of SunSpec, unchanged |

The lists in `docs/` are written from these files. Java 21 and Maven:

```bash
mvn test                      # compares the simulator with sums done by hand
mvn -q compile exec:java      # writes docs/SEMNALE.md and docs/DEFECTE.md again
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.sim.SimApp"   # one full cycle, drawn into docs/ciclu.svg
```

Everything here is invented and only for simulation. It is not a design to build from.
