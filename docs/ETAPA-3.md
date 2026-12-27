# Etapa 3, pe scurt: testul semnalelor

## Ideea

Aparatul spune „dau 100 kW”. Este adevărat? Nu întrebi alt calculator. Măsori tu, cu **multimetrul, cleștele de curent și termometrul**, și
compari. Este ca și cum ai verifica cântarul din magazin cu o greutate de 1 kg.

## Patru situații, fiecare cu rostul ei

| Situație | Ce greșeală se vede aici |
|---|---|
| Oprit | **decalaj:** senzorul arată 4 A când nu curge nimic |
| Dă 100 kW | **scară, unitate, raport:** arată de 10 ori mai mult sau jumătate |
| După 10 minute | **înghețat:** nivelul bateriei nu mai scade |
| Ia 100 kW | **semn:** ar trebui să fie minus |

O singură situație nu ajunge. La zero, un semn greșit nu se vede: minus zero este tot zero.

## Ce spune programul

| Rezultat | Exemplu | Cauza obișnuită pe șantier |
|---|---|---|
| semn | −99 în loc de 99 kW | transformator de curent montat invers |
| scară | 300 în loc de 30 °C | virgula mutată în tabelul de semnale |
| unitate | 100 în loc de 100.000 W | aparatul trimite kW, noi așteptam W |
| raport | 49,5 în loc de 99 kW | raport greșit al transformatorului de curent |
| decalaj | 4 A în loc de 0 | senzor neadus la zero |
| înghețat | 98% tot timpul | aparatul repetă ultima valoare |
| lipsește | nimic | aparatul nu are semnalul |

Dacă nu are destule dovezi, scrie **„netestat”**, nu „în regulă”.

Când mai multe explicații se potrivesc, scrie doar „valoare” și nu ghicește cauza.

## Cum știm că merge

- Pe o instalație sănătoasă: 38 de semnale în regulă, 0 greșite. Celelalte 6 sunt comenzi și vin la etapa 4.
- Zi rece, zi caldă, rețea la 415 V și celule puțin diferite: nicio alarmă falsă.
- În 24 de rulări sănătoase, cu erori de măsură diferite: nicio alarmă falsă.
- 16 semnale stricate în teste: toate găsite, cu numele corect, și niciunul în plus.

## Strică tu un semnal

```bash
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.SignalApp" "-Dexec.args=M01 semn P06 scara"
```

Greșeli: `semn`, `scara`, `jumatate`, `decalaj`, `inghetat`, `lipsa`. Semnalele sunt în [SEMNALE.md](SEMNALE.md). Lista întreagă apare în
`work/semnale.md`.

## Ce nu vede încă

- **Nivelul exact al bateriei.** Vede dacă se schimbă corect, nu dacă 60% este chiar 60%. Pentru asta trebuie o descărcare completă (etapa 4).
- **Alarmele.** Vede că nu există alarme false, nu că alarma apare când trebuie.
- **Celulele** le măsurăm pe toate 240. Pe șantier măsori câteva.

## Întrebare de interviu

**De ce nu compari contorul cu invertorul și gata?** Dacă nu se potrivesc, nu știi care greșește. Iar dacă au aceeași greșeală, se
potrivesc și nu afli nimic. Îți trebuie o măsurătoare independentă.
