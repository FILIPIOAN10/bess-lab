# BESS-Lab

A battery of 100 kW / 200 kWh that exists only on the computer, and a program that tests it as at commissioning. The simulator
hides faults, and the test program does not know which. So we can count honestly how many it finds.

> **Status:** stage 5 of 6. The exam is done. Next: a page, a PDF report and CI.
>
> **Score:** 12 of 12 hidden faults found with the right cause, no false alarm on 24 healthy sites. Of 20 much smaller faults it
> missed 5, all below the tolerances. The test program could not see the answers, but its author knew the list of faults.

| Path | What it is |
|---|---|
| [docs/ETAPA-0.md](docs/ETAPA-0.md) | the diagram and the sums, explained in Romanian. Start here |
| [docs/ETAPA-1.md](docs/ETAPA-1.md) | the simulated battery: one full cycle, the losses, the limits |
| [docs/ETAPA-2.md](docs/ETAPA-2.md) | how the EMS talks to the battery, the inverter and the meter |
| [docs/ETAPA-3.md](docs/ETAPA-3.md) | the signal test: value, unit, sign and scale |
| [docs/ETAPA-4.md](docs/ETAPA-4.md) | the function tests: start, steps, limits, red button, capacity, efficiency |
| [docs/ETAPA-5.md](docs/ETAPA-5.md) | the exam with hidden faults, the score, and what it is worth |
| `plant/signals.csv` | the values and commands of the battery, the inverter and the meter |
| `answers/` | 12 hidden faults and 4 healthy cases. The test program may never read them |
| `sunspec/` | the official register maps of SunSpec, unchanged |

The lists in `docs/` are written from these files. Java 21 and Maven:

```bash
mvn test                      # all tests, one to two minutes
mvn -q compile exec:java      # writes docs/SEMNALE.md and docs/DEFECTE.md again
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.sim.SimApp"   # one full cycle, drawn into docs/ciclu.svg
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.ems.DemoApp"  # start, charge, stop and the red button, over Modbus
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.SignalApp" "-Dexec.args=M01 semn"  # break a signal and see if it is found
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.FunctionApp" "-Dexec.args=WEAK_CELL"  # all function tests, with a fault if you want
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.ExamApp" "-Dexec.args=examen"  # the exam with 16 hidden cases
```

Everything here is invented and only for simulation. It is not a design to build from.
