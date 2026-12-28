# Cum folosesc BESS-Lab

BESS-Lab este un simulator pentru o baterie de 100 kW / 200 kWh și un program care o testează ca la punerea în funcțiune.
A găsit 12 din 12 defecte ascunse, fără alarme false pe 24 de instalații sănătoase simulate.

Tu ascunzi un defect. Programul îl caută fără să știe care este.

## 1. Ce îți trebuie

Java 21 și Maven. Verifici cu:

```powershell
mvn -v
```

Trebuie să scrie `Java version: 21`. Nu ai nevoie de cheie, bază de date sau cont. Internetul trebuie doar prima dată, pentru biblioteci.

## 2. Pornești pagina

Dacă nu ai proiectul pe calculator:

```powershell
git clone https://github.com/FILIPIOAN10/bess-lab
```

Intri în folder:

```powershell
cd bess-lab
```

Pornești:

```powershell
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.page.PageApp"
```

Când apare `Deschide http://localhost:8096`, deschizi adresa în browser. **Lași terminalul deschis.** Oprești cu Ctrl+C.

## 3. Faci o probă

1. Alegi din listă ce ascunzi: **Surpriză**, **Nimic** (instalație sănătoasă) sau un defect, D01–D12.
2. Apeși **Începe proba**. Durează cam 15–20 de secunde, cât 6 ore simulate.
3. Citești în stânga **ce a găsit programul** și în dreapta **ce era ascuns**. La „Surpriză” apeși întâi **Arată ce era ascuns**.
4. Dacă vrei, apeși **Descarcă raportul PDF**.

![Rezultatul: capacitatea a picat, celula 118 este slabă](pagina.jpg)

## 4. Citești schema

![Schema în timpul probei: bateria se încarcă](in-lucru.jpg)

- **Dungile albastre** arată pe unde trece energia și în ce parte merge. Fir gri înseamnă că nu trece nimic.
- **Bateria** se umple și se golește, ca la telefon.
- **Contactoarele** sunt un întrerupător: linie dreaptă înseamnă închis, linie ridicată înseamnă deschis.
- Cei **5 pași** de sub schemă arată unde a ajuns proba.
- La final, un **chenar roșu** cu „verifică aici” arată unde să te uiți întâi.

## 5. Citești rezultatul

| Scrie | Înseamnă |
|---|---|
| **Trece** | nu a găsit nicio problemă |
| **Nu trece: 6 verificări picate** | un singur defect poate pica mai multe verificări |
| **Programul a găsit cauza** | locul și felul problemei se potrivesc cu ce era ascuns |
| **netestat** | nu a avut destule dovezi; nu înseamnă că e bine |

Lista completă a celor 16 teste se deschide din rândul de jos, „Teste de funcționare trecute”.

Literele spun unde este problema: **B** bateria, **P** invertorul, **M** contorul, **T** un test de funcționare.

## 6. Citești graficele

![Puterea și nivelul bateriei într-o probă cu o celulă slabă](grafice.jpg)

- **Puterea:** peste zero, bateria dă în rețea; sub zero, se încarcă.
- **Nivelul:** cât de plină este bateria, ca la telefon.
- Liniile dese de la început sunt testele scurte: trepte, limite și butonul roșu. Apoi vin o încărcare, o descărcare și încă o
  încărcare, toate complete.

- În poză este o celulă slabă: descărcarea se oprește pe la 16%, nu la 5%, deci iese mai puțină energie.

Pui mouse-ul pe grafic și vezi valoarea exactă.

## 7. Defectele

| | Ce ascunzi | Ca acasă |
|---|---|---|
| D01 | Contorul măsoară invers | contorul merge înapoi |
| D02 | Temperatură de 10 ori prea mare | termometrul arată 250 °C în loc de 25 |
| D03 | Contorul arată jumătate | cântarul arată 1 kg când pui 2 |
| D04 | Nivelul bateriei a înghețat | telefonul scrie mereu 60% |
| D05 | Senzorul de curent este decalat | cântarul gol nu arată zero |
| D06 | Invertorul dă doar 80 kW | mașina nu trece de 80 |
| D07 | Nu se oprește când pierde comunicația | centrala merge și fără termostat |
| D08 | Nu respectă limita de jos | telefonul se descarcă până moare |
| D09 | Oprirea de urgență nu deschide contactoarele | apeși întrerupătorul, dar în priză rămâne curent |
| D10 | O celulă slabă | o baterie slabă strică toată lanterna |
| D11 | Ventilatorul nu pornește | laptopul se încinge |
| D12 | Legătură slăbită pe curent continuu | priza cu fir slăbit se încălzește |

Pentru început, încearcă **Nimic**, apoi **D01** și **D10**.

## 8. Fără pagină, din terminal

Strici un semnal. Greșeli posibile: `semn`, `scara`, `jumatate`, `decalaj`, `inghetat`, `lipsa`. Semnalele sunt în [SEMNALE.md](SEMNALE.md).

```powershell
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.SignalApp" "-Dexec.args=M01 semn"
```

Pui un defect în instalație, aici ventilatorul oprit:

```powershell
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.FunctionApp" "-Dexec.args=FAN_OFF"
```

Dai examenul cu cele 16 cazuri ascunse:

```powershell
mvn -q compile exec:java "-Dexec.mainClass=dev.besslab.app.ExamApp"
```

Rapoartele se scriu în folderul `work/`.

## 9. Dacă nu merge

| Ce vezi | Ce faci |
|---|---|
| `Address already in use` | pagina este deja pornită în alt terminal; folosește-o pe aceea sau oprește-o cu Ctrl+C |
| `there is no POM in this directory` | nu ești în folderul `bess-lab` |
| `invalid target release: 21` sau `release version 21 not supported` | Maven folosește un Java mai vechi; pune Java 21 în `JAVA_HOME` |
| „Programul nu mai răspunde” în pagină | s-a închis terminalul; pornește din nou și reîncarcă pagina |

Totul este simulat. Raportul PDF nu este un document oficial.

Pentru interviu, vezi [demo-ul de 5 minute](DEMO.md).
