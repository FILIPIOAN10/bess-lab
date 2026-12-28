# BESS-Lab

[![CI](https://github.com/FILIPIOAN10/bess-lab/actions/workflows/ci.yml/badge.svg)](https://github.com/FILIPIOAN10/bess-lab/actions/workflows/ci.yml)

A battery of 100 kW / 200 kWh that exists only on the computer, and a program that tests it as at commissioning. You hide a fault
in the site. The test program looks for it without knowing which one it is.

![The page after a test: one failed check, a weak cell](docs/pagina.jpg)

## The score

| Round | Result |
|---|---|
| 12 hidden faults | **12 found**, each with the right place and cause |
| 24 healthy sites | **0 false alarms** |
| 20 much smaller faults | 15 found, **5 missed**, all below the tolerances |

What this is worth: the test program cannot see the answers, and the marking key was committed before the first run. But its author
knew the list of faults, there was only one fault at a time, and everything is simulated. So the score shows that the tests work,
not that they would find any fault on a real site. [All results](docs/ETAPA-5.md) (in Romanian).

## Try it

The simulator, the test program and the exam also run in the browser, inside
[calculator-proiectant](https://github.com/FILIPIOAN10/calculator-proiectant), under "Probează bateria". It is the same Java code,
translated to JavaScript by [TeaVM](https://teavm.org); there the EMS reads the registers directly instead of over Modbus TCP.

Here, with the network: Java 21 and Maven. No key, no database, no cost.

```bash
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.page.PageApp"
```

Open http://localhost:8096. There are three things to do:

- **Let the inspector search.** Choose what to hide and start. About six simulated hours pass in some 15 seconds.
- **Drive the battery yourself.** Charge, discharge, press the red button, and compare what the screen says with what you measure.
- **Run the exam.** 16 mixed sites; the answers are opened only when all of them are done. It takes one or two minutes.

![Driving by hand: the screen says minus, the measurement says plus](docs/condu.jpg)

The page speaks Romanian; there is a [user guide](docs/GHID.md), a [five-minute demo](docs/DEMO.md) and a [sample report](docs/raport-exemplu.pdf). It answers only on your own computer.

## How it works

```mermaid
flowchart LR
  subgraph site [Simulated site]
    B[Battery and BMS] --- P[Inverter] --- M[Meter] --- G[Grid]
  end
  E[EMS] -- Modbus TCP --> B
  E -- Modbus TCP --> P
  E -- Modbus TCP --> M
  T[Test program] -- commands and reads --> E
  T -- measures by hand --> site
  T --> R[Report, PDF]
```

- **The site** has 240 cells with voltage, heat and losses, contactors with precharge, power ramps, limits and a red button that works
  without any computer. The devices answer over real Modbus TCP with the public SunSpec register maps.
- **The signal test** compares every value with an independent measurement in four situations and names the mistake: sign, scale,
  unit, factor, offset, frozen or missing.
- **The function tests** are 16: start, power steps, limits, a silent EMS, the red button, capacity, heat, cable, efficiency.
- Without enough proof the result is "not tested", never "passed".

There is no AI here on purpose: the rules are clear, so plain code is safer and free.

| Path | What it is |
|---|---|
| `src/main/java/dev/besslab/sim` | the physics and the faults |
| `…/modbus`, `…/ems` | the devices and the controller |
| `…/check` | the test program; a test makes sure that it uses neither the simulator nor `answers/` |
| `…/score`, `…/page` | the exam, the page and the PDF |
| `plant/signals.csv`, `answers/` | the 44 signals; the hidden faults and the marking key |
| `sunspec/` | the official register maps of SunSpec, unchanged, with their licence |
| `docs/` | each stage on one page, in Romanian: [0](docs/ETAPA-0.md) [1](docs/ETAPA-1.md) [2](docs/ETAPA-2.md) [3](docs/ETAPA-3.md) [4](docs/ETAPA-4.md) [5](docs/ETAPA-5.md) |

## Other commands

```bash
mvn test                                                              # all tests, one to two minutes
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.ExamApp"   # the exam with 16 hidden cases
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.SignalApp" "-Dexec.args=M01 semn"      # break one signal
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.FunctionApp" "-Dexec.args=WEAK_CELL"   # one fault of the site
mvn -Pweb process-classes                                             # the JavaScript for the browser, in target/web/bess.js
node src/test/js/exam.mjs                                             # the exam with that JavaScript
mvn -q compile exec:java                                              # writes docs/SEMNALE.md and docs/DEFECTE.md again
```

All sizes, limits and tolerances were chosen for the simulation. It is not a design to build from, and the PDF is not an official
document.
