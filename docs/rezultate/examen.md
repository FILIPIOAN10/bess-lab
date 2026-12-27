# Examenul: 16 cazuri ascunse

Scris de `ExamApp examen`, rularea din 2026-12-27.

| Caz | Ce a spus programul | Ce era ascuns | Notă |
|---|---|---|---|
| 1 | **M01** raport, arată mereu de 0,50 ori valoarea reală<br>**M02** raport, arată mereu de 0,50 ori valoarea reală<br>**M03** raport, arată mereu de 0,50 ori valoarea reală<br>**M04** raport, arată mereu de 0,50 ori valoarea reală<br>**M06** raport, arată mereu de 0,50 ori valoarea reală<br>**M08** raport, arată mereu de 0,50 ori valoarea reală<br>**M09** raport, arată mereu de 0,51 ori valoarea reală | D03 Contorul arată jumătate | găsit |
| 2 | **T08** Buton roșu: tensiunea: contactoarele au rămas închise, 782 V; verifică firul de la S1 la contactoarele K1 și K2 | D09 Oprirea de urgență nu deschide contactoarele | găsit |
| 3 | **M01** semn, arată plus în loc de minus<br>**M02** semn, arată plus în loc de minus<br>**M03** semn, arată plus în loc de minus<br>**M04** semn, arată plus în loc de minus<br>**M08** valoare, nu se potrivește cu măsurătoarea<br>**M09** valoare, nu se potrivește cu măsurătoarea | D01 Contorul măsoară invers | găsit |
| 4 | **T02** Trepte de putere: 25 → 25,0; 50 → 50,0; 75 → 75,0; 100 → 80,0; 50 → 50,0; -50 → -50,1; -100 → -80,1 kW; verifică limitele de putere setate în invertor, scara și semnul comenzii P13 | D06 Invertorul dă doar 80 kW | găsit |
| 5 | **T11** Limita de sus: BMS arată 98,6% și puterea este încă -100,0 kW; am oprit noi; verifică limitele trimise de BMS și ascultarea lor în invertor<br>**T12** Limita de jos: BMS arată 4,4% și puterea este încă 100,0 kW; am oprit noi; verifică limitele trimise de BMS și ascultarea lor în invertor | D08 Nu respectă limita de jos | găsit |
| 6 | nicio problemă | S01 Zi rece, 5 °C afară | corect, sănătoasă |
| 7 | **B03** decalaj, arată mereu cu 4,0 prea mult<br>**B04** decalaj, arată mereu cu 3111,0 prea mult | D05 Senzorul de curent este decalat | găsit |
| 8 | **T06** EMS-ul tace: după 15 secunde dă încă 50,0 kW; verifică supravegherea comunicației din invertor (P15) | D07 Nu se oprește când pierde comunicația | găsit |
| 9 | **P06** scară, de 10 ori prea mult | D02 Temperatură de 10 ori prea mare | găsit |
| 10 | **B01** înghețat, arată mereu aceeași valoare | D04 Nivelul bateriei a înghețat | găsit |
| 11 | nicio problemă | S03 Rețea la 415 V | corect, sănătoasă |
| 12 | nicio problemă | S04 Celule puțin diferite | corect, sănătoasă |
| 13 | **T15** Legături de curent continuu: 5,9 V; verifică clemele de curent continuu, cu camera termică | D12 Legătură slăbită pe curent continuu | găsit |
| 14 | nicio problemă | S02 Zi caldă, 38 °C afară | corect, sănătoasă |
| 15 | **T14** Încălzire: 8,9 °C peste; verifică ventilatorul și siguranța lui | D11 Ventilatorul nu pornește | găsit |
| 16 | **T13** Capacitate: 178,2 kWh; verifică celula 118: la oprire avea 2,81 V, media era 3,14 V | D10 O celulă slabă | găsit |

Defecte: 12 găsite cu cauza corectă, 0 văzute cu altă cauză, 0 scăpate, din 12. Instalații sănătoase: 0 alarme false din 4. Cazuri cu probleme inventate pe lângă defect: 0.
