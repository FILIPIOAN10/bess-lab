# Etapa 4, pe scurt: testele de funcționare

## Ideea

La etapa 3 am verificat dacă aparatele **spun** adevărul. Acum verificăm dacă instalația **face** ce trebuie. Este ca proba unei mașini:
pornești, accelerezi, frânezi, apoi un drum lung.

Programul dă comenzi prin EMS și măsoară cu aparatele de mână.

## Cele 16 teste

| Test | Ce facem | Ce trebuie să iasă | Măsurat pe instalația sănătoasă |
|---|---|---|---|
| T01 Pornire | cerem 25 kW | întâi preîncărcarea, apoi contactorul mare | 11 secunde |
| T02 Trepte | 25, 50, 75, 100, −50, −100 kW | puterea cerută, ±1 kW | ±0,1 kW |
| T03 Rampă | urmărim cât de repede crește | cel mult 20 kW pe secundă | 20 |
| T04 Oprire în ordine | cerem oprirea | contactoarele se deschid fără curent | 0,3 A |
| T05 Cerere prea mare | cerem 150 kW | refuză | refuzat |
| T06 EMS-ul tace | nu mai trimitem nimic | 0 kW în cel mult 15 secunde | 13 secunde |
| T07–T10 Butonul roșu | îl apăsăm la 50 kW | 0 kW, sub 60 V după 5 minute, alarmă, nu repornește singur | 5 V |
| T11 Limita de sus | încărcăm până se oprește | se oprește singură la 98% | 98% |
| T12 Limita de jos | descărcăm până se oprește | se oprește singură la 5% | 5% |
| T13 Capacitate | câtă energie iese din baterie | 200 kWh ±3 | 200,9 kWh |
| T14 Încălzire | cel mai cald modul, la final | cel mult 3,4 °C peste aer | 2,6 °C |
| T15 Legături | tensiunea pierdută pe cablu | cel mult 1,7 V | 0,7 V |
| T16 Randament | cât iese din cât a intrat | 93,7% ±1,5 | 93,8% |

## Cum știm că testele sunt bune

- Cinci instalații sănătoase (obișnuită, zi rece, zi caldă, rețea la 415 V, celule puțin diferite) trec toate cele 16 teste.
- 13 defecte puse pe rând: fiecare pică exact testul lui și niciun altul.
- Dacă instalația nu pornește, restul testelor scriu „netestat”, nu „trecut”.

Exemplu: cu o celulă slabă ies 178 kWh în loc de 200, iar programul arată și care este: celula 118.

## Încearcă tu un defect

```bash
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.FunctionApp" "-Dexec.args=WEAK_CELL"
```

Scrie orice alt cuvânt, de exemplu `LISTA`, ca să vezi toate defectele. Raportul apare în `work/functionare.md`.

## Întrebare de interviu

**De ce faci descărcarea completă la sfârșit?** Ține ore întregi și duce bateria la limite. Întâi te asiguri că butonul roșu și oprirea
merg, abia apoi mergi la limită.

## Ce nu testează

- **A doua linie de apărare a bateriei** (contactoarele care taie la 2,50 V). Ca s-o probezi ar trebui să strici limitele dinadins; pe
  șantier se face cu acordul producătorului.
- **Izolația, legarea la pământ, protecțiile și cerințele rețelei.** Se fac cu aparate și norme pe care simularea nu le are.
- Toleranțele și timpii sunt aleși de noi. Pe un proiect real vin din contract și din fișele aparatelor.
