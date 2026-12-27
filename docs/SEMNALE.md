# Harta semnalelor

Adresele vin din fișierele oficiale SunSpec (`sunspec/`). Fișierul acesta este scris de program din
`plant/signals.csv`; nu îl modifica de mână.

**Cum se citește:** aparatul trimite un număr întreg, iar scara spune unde este virgula. Exemplu: nivelul bateriei vine
ca 505, cu scara 0,1, deci 50,5%. Dacă scara este greșită, valoarea iese de 10 ori mai mare.

**Semnul:** plus = bateria se descarcă și dă în rețea.

## Cele mai importante 11

| Semnal | Ce înseamnă |
|---|---|
| B01 | cât de plină este bateria |
| B02 | tensiunea bateriei |
| B03 | curentul bateriei, plus = se descarcă |
| B05 | tensiunea celei mai slabe celule |
| B08 | cel mai cald modul |
| B11 | contactoarele K1, K2, K3: închis sau deschis |
| P01 | puterea invertorului, plus = dă în rețea |
| P09 | tensiunea de la baterie, măsurată la invertor |
| P13 | comandă: puterea cerută, plus = dă în rețea |
| P15 | „sunt în viață” trimis de EMS către invertor |
| M01 | puterea la contor, plus = dă în rețea |

## Bateria (BMS)

| Semnal | Adresă | Nume SunSpec | Ce înseamnă | Scară | Toleranță | |
|---|---|---|---|---|---|---|
| B01 | 40081 | 802.SoC | cât de plină este bateria | 0,1 | ± 3 % | citire |
| B02 | 40104 | 802.V | tensiunea bateriei | 0,1 | ± 4 V | citire |
| B03 | 40114 | 802.A | curentul bateriei, plus = se descarcă | 0,1 | ± 1,5 A | citire |
| B04 | 40117 | 802.W | puterea bateriei, plus = se descarcă | 10 | ± 1500 W | citire |
| B05 | 40110 | 802.CellVMin | tensiunea celei mai slabe celule | 0,001 | ± 0,005 V | citire |
| B06 | 40107 | 802.CellVMax | tensiunea celei mai pline celule | 0,001 | ± 0,005 V | citire |
| B07 | 40113 | 802.CellVAvg | tensiunea medie a celulelor | 0,001 | ± 0,005 V | citire |
| B08 | 40138 | 803.ModTmpMax | cel mai cald modul | 0,1 | ± 1 °C | citire |
| B09 | 40141 | 803.ModTmpMin | cel mai rece modul | 0,1 | ± 1 °C | citire |
| B10 | 40092 | 802.State | starea: deconectată, conectată, defect |  |  | citire |
| B11 | 40180 | 803.StrConSt | contactoarele K1, K2, K3: închis sau deschis |  |  | citire |
| B12 | 40096 | 802.Evt1 | alarmele bateriei |  |  | citire |
| B13 | 40088 | 802.Hb | „sunt în viață”: crește cu 1 în fiecare secundă |  |  | citire |
| B14 | 40078 | 802.SoCMin | reglaj: sub cât nu se mai descarcă | 0,1 | ± 0,1 % | citire |
| B15 | 40077 | 802.SoCMax | reglaj: peste cât nu se mai încarcă | 0,1 | ± 0,1 % | citire |
| B16 | 40120 | 802.SetOp | comandă: conectează sau deconectează bateria |  |  | scriere |
| B17 | 40089 | 802.CtrlHb | „sunt în viață” trimis de EMS către baterie |  |  | scriere |
| B18 | 40090 | 802.AlmRst | comandă: șterge alarmele |  |  | scriere |

## Invertorul (PCS)

| Semnal | Adresă | Nume SunSpec | Ce înseamnă | Scară | Toleranță | |
|---|---|---|---|---|---|---|
| P01 | 40080 | 701.W | puterea invertorului, plus = dă în rețea | 10 | ± 1000 W | citire |
| P02 | 40082 | 701.Var | puterea reactivă | 10 | ± 2000 Var | citire |
| P03 | 40084 | 701.A | curentul total spre rețea, suma celor trei faze | 0,1 | ± 5 A | citire |
| P04 | 40085 | 701.LLV | tensiunea rețelei între faze | 0,1 | ± 2 V | citire |
| P05 | 40087 | 701.Hz | frecvența rețelei | 0,001 | ± 0,02 Hz | citire |
| P06 | 40106 | 701.TmpCab | temperatura din dulapul invertorului | 0,1 | ± 1 °C | citire |
| P07 | 40074 | 701.InvSt | starea: oprit, pornește, merge, defect |  |  | citire |
| P08 | 40076 | 701.Alrm | alarmele invertorului |  |  | citire |
| P09 | 40323 | 714.Prt.DCV | tensiunea de la baterie, măsurată la invertor | 0,1 | ± 4 V | citire |
| P10 | 40297 | 714.DCA | curentul de la baterie, măsurat la invertor | 0,1 | ± 1,5 A | citire |
| P11 | 40247 | 704.WSetEna | comandă: ține cont de puterea cerută |  |  | scriere |
| P12 | 40248 | 704.WSetMod | comandă: puterea este cerută în wați |  |  | scriere |
| P13 | 40249 | 704.WSet | comandă: puterea cerută, plus = dă în rețea | 10 |  | scriere |
| P14 | 40345 | 715.OpCtl | comandă: pornește sau oprește invertorul |  |  | scriere |
| P15 | 40342 | 715.ControllerHb | „sunt în viață” trimis de EMS către invertor |  |  | scriere |
| P16 | 40340 | 715.DERHb | „sunt în viață” trimis de invertor |  |  | citire |
| P17 | 40344 | 715.AlarmReset | comandă: șterge alarmele |  |  | scriere |

## Contorul (M1)

| Semnal | Adresă | Nume SunSpec | Ce înseamnă | Scară | Toleranță | |
|---|---|---|---|---|---|---|
| M01 | 40088 | 203.W | puterea la contor, plus = dă în rețea | 10 | ± 1000 W | citire |
| M02 | 40089 | 203.WphA | puterea pe faza L1 | 10 | ± 400 W | citire |
| M03 | 40090 | 203.WphB | puterea pe faza L2 | 10 | ± 400 W | citire |
| M04 | 40091 | 203.WphC | puterea pe faza L3 | 10 | ± 400 W | citire |
| M05 | 40077 | 203.PhV | tensiunea între fază și nul | 0,1 | ± 1 V | citire |
| M06 | 40072 | 203.A | curentul total, suma celor trei faze | 0,1 | ± 3 A | citire |
| M07 | 40086 | 203.Hz | frecvența rețelei | 0,01 | ± 0,02 Hz | citire |
| M08 | 40108 | 203.TotWhExp | energia dată în rețea, de la montaj | 100 |  | citire |
| M09 | 40116 | 203.TotWhImp | energia luată din rețea, de la montaj | 100 |  | citire |

Toleranțele sunt alese de noi. Pe șantier vin din fișele aparatelor.
