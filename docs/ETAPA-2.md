# Etapa 2, pe scurt: aparatele vorbesc între ele

## Cine cu cine vorbește

| Aparat | Ce este | Port în demo |
|---|---|---|
| BMS | paznicul bateriei | 5021 |
| PCS | invertorul | 5022 |
| Contor | ce trece spre rețea | 5023 |
| **EMS** | **șeful: citește tot și dă comenzi, o dată pe secundă** | se conectează la celelalte trei |

EMS-ul nu se uită în simulator. Știe doar ce îi spun aparatele prin Modbus, ca într-o instalație reală.

## Modbus, ca o cutie poștală

Fiecare aparat are multe căsuțe numerotate (**registre**). În fiecare încape un număr întreg de 16 biți. EMS-ul întreabă: „ce scrie în
căsuțele astea?” sau spune: „scrie asta aici”.

Un număr întreg nu are virgulă, de aceea există **scara**. Exemplu: în căsuță scrie −5000, iar scara este 1, adică ×10. Rezultă
−50.000 W: bateria se încarcă cu 50 kW. Dacă citești greșit scara sau semnul, greșești puterea. Asta va căuta etapa 3.

## Pornirea, pas cu pas

1. **Preîncărcarea.** Curentul trece întâi printr-o rezistență, ca invertorul să se umple încet. Altfel ar fi un șoc de curent.
2. **Contactoarele** se închid abia când tensiunile sunt aproape egale.
3. **Invertorul** pornește în 5 secunde.
4. **Puterea** crește treptat, cu 20 kW pe secundă (rampă).

Oprirea merge invers: putere zero, invertor oprit, contactoare deschise. Așa contactoarele nu se deschid sub curent.

## Ce se întâmplă când ceva nu e bine

| Situație | Ce face instalația |
|---|---|
| EMS-ul cere 150 kW | invertorul refuză și rămâne la puterea veche |
| EMS-ul tace peste 10 secunde | invertorul coboară singur la zero |
| Un aparat nu mai răspunde | EMS-ul nu mai arată valori vechi și cere oprirea |
| Butonul roșu | totul se oprește prin fir, fără calculator; nimic nu repornește singur |

## Întrebare de interviu

**De ce merge butonul roșu prin fir și nu prin Modbus?** Pentru că trebuie să oprească instalația și când calculatorul sau rețeaua de date
a căzut.

**Modbus are parolă?** Nu. Cine ajunge la port poate da comenzi, de aceea rețeaua lui trebuie separată. Simulatorul nostru ascultă doar pe
acest calculator.

## Ce este simplificat

Timpii (3, 5 și 10 secunde) și rampa sunt aleși de noi. Harta registrelor este cea oficială SunSpec, dar aparatele nu sunt certificate.
