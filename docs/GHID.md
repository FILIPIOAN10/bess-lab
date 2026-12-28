# Cum folosesc BESS-Lab

BESS-Lab este un simulator pentru o baterie de 100 kW / 200 kWh și un program care o testează ca la punerea în funcțiune.
A găsit 12 din 12 defecte ascunse, fără alarme false pe 24 de instalații sănătoase simulate.

**Mai simplu, fără nimic de instalat:** aceeași probă e și în [calculatorul de proiectare](https://github.com/FILIPIOAN10/calculator-proiectant), la „Probează bateria”. Ghidul de mai jos e pentru varianta cu rețea Modbus TCP, pornită din Java.

Tu ascunzi un defect. Programul îl caută fără să știe care este. Sau îl cauți tu.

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

## 3. Pagina are trei file

| Fila | Ce faci |
|---|---|
| **Inspectorul caută** | tu strici ceva, programul caută singur |
| **Condu tu bateria** | tu dai comenzile și cauți defectul |
| **Examenul** | programul primește 16 instalații și vezi câte defecte găsește |

Sus, pagina îți spune mereu în cuvinte simple ce face bateria acum. „Ce sunt aparatele din schemă?” explică fiecare desen.

## 4. Inspectorul caută

1. Alegi **ce stricăm**. „Surpriză” înseamnă că nu știi nici tu.
2. Apeși **Pornește inspectorul**. Durează cam 15–20 de secunde, cât 6 ore simulate.
3. Citești în stânga ce a găsit și în dreapta ce era ascuns. La „Surpriză” apeși întâi **Arată ce era ascuns**.
4. Poți descărca **raportul PDF** sau poți apăsa **Încearcă-l cu mâna ta**.

![Rezultatul: inspectorul a găsit celula slabă](pagina.jpg)

**Ce vezi în schemă:** dungile albastre arată încotro merge energia, iar firul gri înseamnă că nu trece nimic. La final, chenarul roșu cu
„verifică aici” arată unde să te uiți întâi.

**Ce vezi în rezultat:** „Bună de predat” sau „Nu e bună de predat”. Un singur defect poate pica mai multe teste. „netestat” nu înseamnă că
e bine, ci că nu au fost destule dovezi.

## 5. Condu tu bateria

![Condu tu bateria: pe ecran scrie minus, dar tu măsori plus](condu.jpg)

1. Alegi ce stricăm și apeși **Pornește simularea**. Pentru început alege **Nimic**, ca să vezi cum arată o baterie sănătoasă.
2. Apeși **Încarcă**, **Dă energie** sau **Oprește**. Cu bara alegi cât de tare.
3. Apeși **STOP**: totul trebuie să se oprească și să se despartă. Apoi **Ridică butonul**.
4. Te uiți la **Aparatele spun adevărul?**. Un rând roșu înseamnă că ecranul minte.
5. La **Ce crezi că este stricat?** alegi un răspuns și apeși **Verifică**.

**Taie legătura cu calculatorul** oprește comenzile. O baterie bună se oprește atunci singură.

Dacă pleci de pe pagină, simularea se oprește după un minut și jumătate.

## 6. Examenul

Apeși **Dă examenul** și aștepți un minut sau două. Răspunsurile se deschid abia când toate cele 16 instalații au fost probate.
Rezultatul este 12 din 12 defecte găsite și nicio alarmă falsă.

![Examenul terminat](examen.jpg)

## 7. Defectele

| | Ce scrie în pagină | Ca acasă | Cum îl vezi tu |
|---|---|---|---|
| D01 | Contorul merge invers | contorul merge înapoi | dă energie: pe ecran scrie minus |
| D02 | Temperatura este arătată greșit | termometrul arată 250 °C în loc de 25 | compară temperatura invertorului |
| D03 | Contorul arată doar jumătate | cântarul arată 1 kg când pui 2 | dă 100 kW: ecranul arată cam 50 |
| D04 | Nivelul bateriei a înghețat | telefonul scrie mereu 60% | încarcă: nivelul de pe ecran nu se mișcă |
| D05 | Curentul este arătat greșit | cântarul gol nu arată zero | compară curentul: diferă mereu cu vreo 4 A |
| D06 | Dă doar 80 kW din 100 | mașina nu trece de 80 | cere 100 kW |
| D07 | Nu se oprește când calculatorul tace | centrala merge și fără termostat | dă energie, apoi taie legătura |
| D08 | Se golește prea mult | telefonul se descarcă până moare | golește: nu se oprește la 5%, apoi se strică |
| D09 | STOP nu desparte bateria | apeși întrerupătorul, dar în priză rămâne curent | apasă STOP: întrerupătorul rămâne închis |
| D10 | O celulă slabă în baterie | o baterie slabă strică toată lanterna | umple, apoi golește: se oprește pe la 16% |
| D11 | Ventilatorul nu pornește | laptopul se încinge | dă 100 kW o oră și urmărește căldura |
| D12 | Un fir slăbit | priza cu fir slăbit se încălzește | dă 100 kW și uită-te la pierderea pe fir |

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
