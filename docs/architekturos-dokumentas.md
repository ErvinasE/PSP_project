# Architektūros dokumentas

**Projektas.** „Pre-Trade Compliance Checker“ – daugiaklientė (multi-tenant) žiniatinklio paslauga investicijų įmonėms. Prieš siunčiant vertybinių popierių pavedimą brokeriui, ji patikrina, ar fondas po sandorio neviršys įmonės nustatytos vieno emitento ribos, ir atsako ALLOW (leisti), WARN (įspėti) arba BLOCK (blokuoti).

## Projektavimas galutinėje sistemoje

**Naudotojo veiksmas.** Įmonės A portfelio valdytojas (`a-manager`) pateikia pavedimą: pirkti 1000 vnt. `X-BOND` portfeliui `P1`. Portfelio grynoji vertė (NAV) – 100 000 000 EUR, emitento X dalis prieš pavedimą – 8,50 %, pavedimo vertė – 1 000 000 EUR. Įmonės A atitikties pareigūnas prieš tai nustatė 9 % ribą ir 8 % įspėjimo lygį. Veikianti sistema grąžina `{"decision":"BLOCK"}`, nes 9,50 % viršija 9 %.

### Sistemos schema

```mermaid
flowchart LR
    user["Naudotojas<br/>a-manager"] --> ui["Sąsaja<br/>index.html arba curl"]
    ui -->|"portfelis, instrumentas, tipas, kiekis<br/>+ prisijungimo vardas ir slaptažodis"| api["API<br/>OrderCheckController<br/>AccessGuard"]
    api -->|"naudotojas (įmonė, rolė), pavedimas"| service["OrderCheckService"]
    service -->|"įmonės riba ir įspėjimo lygis"| factory["ComplianceEngineFactory"]
    factory --> engine["Pagrindinis modulis<br/>ComplianceEngine<br/><b>taisyklė: emitento dalis > riba = BLOCK</b>"]
    service -->|"pavedimas, portfelis, laukiantys pavedimai"| engine
    engine -->|"ALLOW / WARN / BLOCK"| service
    service <-->|"SQL su WHERE tenant_id = ?"| db[("Duomenų saugykla<br/>PostgreSQL 17")]
```

| Komponentas schemoje | Atsakomybė šiame scenarijuje | Vieta galutiniame kode |
|---|---|---|
| Sąsaja | Surenka pavedimą ir prisijungimo duomenis, parodo atsakymą. Taisyklių neturi | [`index.html`](../src/main/resources/static/index.html), `checkOrder()` |
| API | Patikrina užklausos formą, naudotoją (401) ir rolę (403), perduoda pavedimą toliau | [`OrderCheckController.check`](../src/main/java/lt/vilniustech/psp/compliance_checker/api/OrderCheckController.java), [`AccessGuard.require`](../src/main/java/lt/vilniustech/psp/compliance_checker/security/AccessGuard.java#L35) |
| Patikros paslauga | Įkelia portfelį, laukiančius pavedimus ir įmonės nustatymus, išsaugo sprendimą | [`OrderCheckService.check`](../src/main/java/lt/vilniustech/psp/compliance_checker/service/OrderCheckService.java#L64) |
| Variklio gamykla | Sukuria variklį su šios įmonės riba | [`ComplianceEngineFactory.create`](../src/main/java/lt/vilniustech/psp/compliance_checker/config/ComplianceEngineFactory.java#L19) |
| Pagrindinis modulis | Patikrina, ar pakanka duomenų, sudeda turimas pozicijas, laukiančius ir naują pavedimą, pritaiko taisykles, sujungia rezultatus | `ComplianceEngine.check`, [`IssuerConcentrationRule.evaluate`](../src/main/java/lt/vilniustech/psp/compliance_checker/domain/IssuerConcentrationRule.java#L20) |
| Duomenų saugykla | Naudotojai, portfeliai, ribos, laukiantys pavedimai, sprendimų žurnalas | [`persistence/`](../src/main/java/lt/vilniustech/psp/compliance_checker/persistence/), [`db/migration/`](../src/main/resources/db/migration/) |

**Pasirinkimas ir jo pagrindimas.** III etape kiekvienai įmonei reikėjo savos ribos. II etape variklis buvo sukuriamas vieną kartą su pastoviomis reikšmėmis. Dabar [`ComplianceEngineFactory`](../src/main/java/lt/vilniustech/psp/compliance_checker/config/ComplianceEngineFactory.java#L19) jį sukuria kiekvienai užklausai su įmonės reikšmėmis. Nei `ComplianceEngine`, nei `IssuerConcentrationRule` dėl to keisti nereikėjo:

- taisyklė ribas gauna per konstruktorių (priklausomybių įterpimas, *dependency injection*);
- variklis priklauso nuo sąsajos `ComplianceRule`, ne nuo konkrečios taisyklės (strategijos šablonas, atvirumo ir uždarumo principas, *open/closed*).

Nauda: nauja taisyklė yra nauja klasė ir viena eilutė gamykloje, jei jai pakanka tų pačių duomenų. Kaina: nustatymai skaitomi iš duomenų bazės per kiekvieną patikrą. Variklių atmintyje nelaikome, nes pakeitus ribą reikėtų atnaujinti visus serverio procesus.

**Nedidelis pakeitimas ir testas.** Dabar lygiai 10,00 % yra leidžiama (WARN). Jei riba turėtų būti neįskaitytina, `IssuerConcentrationRule` 20 eilutėje `isAbove` pakeisčiau į `isAtLeast`. Testo įvestis: emitento dalis 1 000 000 000 centų, NAV 10 000 000 000 centų (lygiai 10 %), riba 1000 bazinių punktų, pirkimas. Laukiamas rezultatas po pakeitimo – BLOCK.

Pakeitimą išbandžiau ir atšaukiau. Krito trys testai, kurie tikisi WARN: `IssuerConcentrationRuleTest.exposureAtTenPercentOfNavIsWarning`, `ComplianceEngineTest.scenario2ExactlyOnTheLimitIsWarn` ir `ComplianceEngineTest.pendingOrderOfAnotherIssuerDoesNotCount`. Darant šį pakeitimą iš tikrųjų, jų laukiamas reikšmes reikėtų keisti sąmoningai, nes pasikeistų pati taisyklė.

**II etapo testai.** `./mvnw verify` paleidžia visus testus. Variklio ir taisyklės testai (`domain/`) tikrina pagrindinę funkciją atmintyje. HTTP testuose pasikeitė tik prisijungimo būdas; laukiami pavedimų sprendimai nepakeisti. Aprašytą sprendimą tikrina [`FirmSettingsIntegrationTest`](../src/test/java/lt/vilniustech/psp/compliance_checker/api/FirmSettingsIntegrationTest.java): tas pats pavedimas vienoje įmonėje yra WARN, kitoje – BLOCK.

## Pagrindinis kokybės atributas

**Atributas ir įgyvendintas sprendimas.** Saugumas: klientų izoliacija ir pareigų atskyrimas. Vienoje duomenų bazėje laikomi konkuruojančių įmonių portfeliai; duomenų nutekėjimas atskleistų jų strategiją, o galimybė pačiam pakelti ribą patikrą paverstų beprasme. Sprendimas:

- įmonė ir rolė nustatomos tik pagal prisijungusį naudotoją, niekada pagal užklausos turinį;
- visos užklausos į duomenų bazę filtruojamos pagal `tenant_id`;
- viena klasė [`AccessPolicy`](../src/main/java/lt/vilniustech/psp/compliance_checker/security/AccessPolicy.java) nurodo, kas leidžiama; visa kita draudžiama;
- slaptažodžiai saugomi tik kaip BCrypt maišos.

**Pakartojamas bandymas.** Aplinka: Windows 10, AMD Ryzen 5 2600X, 32 GB RAM, Docker 29.9.3, Java 21, PostgreSQL 17 (Testcontainers). Pradiniai duomenys: 2 įmonės, po 3 naudotojus (po vieną kiekvienai rolei), 3 portfeliai (`P1`, `B1`, `B2`). Komanda (reikia veikiančio Docker):

```
./mvnw test "-Dtest=*SecurityTest,EndpointCoverageTest,DecisionLogIntegrationTest"
```

| Sėkmės kriterijus | Faktinis rezultatas | Išvada ir įrodymas |
|---|---|---|
| 100 % užklausų su kitos įmonės identifikatoriais atmetamos arba paveikia tik savo įmonę; kitos įmonės duomenys negrąžinami | Svetimas portfelis: 3 iš 3 atsakymų 404 tuščiu turiniu. Kitas `tenant_id` užklausoje: 2 iš 2 paveikė tik savo įmonę. Svetimas žurnalo įrašas ir sąrašas: 404 ir tuščias sąrašas | Pasiekta. [`TenantIsolationSecurityTest`](../src/test/java/lt/vilniustech/psp/compliance_checker/security/TenantIsolationSecurityTest.java), [`DecisionLogIntegrationTest`](../src/test/java/lt/vilniustech/psp/compliance_checker/api/DecisionLogIntegrationTest.java) |
| 100 % rolei neleidžiamų veiksmų atmetami (403) ir užregistruojami, leidžiami veiksmai pavyksta | 36 bandymai (6 galiniai taškai × 2 įmonės × 3 rolės): 20 leista (200), 16 atmesta (403), 16 įrašų `access_denials` | Pasiekta. [`RoleSecurityTest`](../src/test/java/lt/vilniustech/psp/compliance_checker/security/RoleSecurityTest.java) |
| Be prisijungimo ar su neteisingu slaptažodžiu – 401 | 12 iš 12, dar 5 iš 5 (svetimas slaptažodis, maiša vietoje slaptažodžio, sugadinta antraštė) | Pasiekta. `RoleSecurityTest`, [`LoginSecurityTest`](../src/test/java/lt/vilniustech/psp/compliance_checker/security/LoginSecurityTest.java) |
| Naujas galinis taškas negali likti be saugumo testų | Visi 6 galiniai taškai yra sąraše | Pasiekta. `EndpointCoverageTest` |

Ar testai aptinka sugadintą sistemą, patikrinta du kartus sąmoningai sugadinus kodą (2026-12-12, dar prieš įdiegiant slaptažodžius): auditoriui leidus pateikti pavedimą ir pašalinus `tenant_id` filtrą, testai krito. Daugiau: [security-test-results.md](security-test-results.md).

**Apribojimai.** Nėra HTTPS, slaptažodžių spėjimo ribojimo ir duomenų bazės eilučių lygio apsaugos (RLS); izoliaciją užtikrina tik filtras užklausose.

## SaaS veikimas ir paleidimas

Šio skyriaus rezultatai gauti 2026-12-13 siunčiant užklausas konteineriuose veikiančiai sistemai su pradiniais duomenimis.

**Prisijungimas ir klientų izoliacija.** Kiekviena užklausa neša vardą ir slaptažodį (HTTP Basic). [`AccessGuard.require`](../src/main/java/lt/vilniustech/psp/compliance_checker/security/AccessGuard.java#L35) randa naudotoją, o jo įmonė perduodama į kiekvieną SQL užklausą.

| Įmonės A naudotojas bando | Rezultatas |
|---|---|
| Pateikti pavedimą įmonės B portfeliui `B2` (keitimas) | 404; laukiančių pavedimų ir žurnalo įrašų skaičius nepasikeitė |
| Perskaityti įmonės B žurnalo įrašą `/decisions/2` | 404 (įmonės B auditorius tą patį įrašą gauna su 200) |
| Ištrinti tą įrašą | 405; API neturi įrašų keitimo ar trynimo |
| Pakeisti ribą, užklausoje nurodant `"tenant_id":"firm-b"` | Pakeista tik A; B liko 10 % |

Atskiro portfelio skaitymo galinio taško API neturi: portfelis pasiekiamas tik per pavedimo patikrą.

**Rolės.** Veiksmas – įmonės ribos keitimas (`PUT /settings/issuer-limit`). Rolė tikrinama [`AccessGuard`](../src/main/java/lt/vilniustech/psp/compliance_checker/security/AccessGuard.java#L42) pagal `AccessPolicy`. Atitikties pareigūnas `a-officer` gavo 200, portfelio valdytojas `a-manager` – 403, ir bandymas užregistruotas (`firm-a, a-manager, CHANGE_SETTINGS`).

**Kliento konfigūracija.** `a-officer` pakeitė įmonės A ribą iš 10 % į 9 % (įspėjimas 8 %). Tas pats 1 000 000 EUR `X-BOND` pirkimas į vienodos vertės portfelius: įmonėje A (`P1`) – **BLOCK**, įmonėje B (`B2`) – **WARN**. `b-officer` perskaitė savo nustatymus: liko 10 % ir 9 %.

**API užklausa.** Pavyzdys – `POST /orders/check`. Pavedimas ateina užklausos turinyje, vardas ir slaptažodis – antraštėje. Naudotojas, portfelis, kainos, pozicijos, laukiantys pavedimai ir įmonės riba kiekvieną kartą skaitomi iš PostgreSQL ([`OrderCheckService`](../src/main/java/lt/vilniustech/psp/compliance_checker/service/OrderCheckService.java#L64)). Serveris neturi sesijų ir duomenų tarp užklausų atmintyje, todėl kitą užklausą gali aptarnauti kitas procesas. Perkrovus API konteinerį, pakeista riba išliko. Keli procesai vienu metu nebandyti.

**Vietinis paleidimas.** Paruošimas – įdiegtas ir paleistas Docker Desktop ([README, „Run“](../README.md#run)). Viena komanda:

```
docker compose up --build
```

Konfigūraciją API gauna iš aplinkos kintamųjų (`DB_URL`, `DB_APP_USER`, `DB_APP_PASSWORD`, `DB_OWNER_USER`, `DB_OWNER_PASSWORD`, `PORT`), nurodytų [`docker-compose.yml`](../docker-compose.yml) ir skaitomų [`application.properties`](../src/main/resources/application.properties).

## Architektūros dokumentas ir AI

### Kas pasikeitė nuo I etapo ir kodėl

Pradinis projektas: [design-document.en.md](design-document.en.md). Pagrindinė priežastis, kai parašyta „apimtis“: iki termino palikta tik tai, ką galiu įgyvendinti ir paaiškinti.

| I etapo planas | Galutinis sprendimas | Pakeitimo priežastis ir pasekmė |
|---|---|---|
| Pasirašytas prieigos raktas (token) | Vardas ir slaptažodis su kiekviena užklausa (HTTP Basic) | Paprasčiau, serveris neturi sesijų. Slaptažodis siunčiamas kaskart, prisijungimas nesibaigia, BCrypt patikra kainuoja laiko |
| Spring Security filtrų grandinė | `AccessGuard` ir `AccessPolicy` | Mažą klasę galima perskaityti visą. Pamiršus ją iškviesti, galinis taškas būtų atviras; tai saugo `EndpointCoverageTest` ir `RoleSecurityTest` |
| `tenant_id` ir eilučių lygio apsauga (RLS) | Tik `tenant_id` filtras | Apimtis. Viena apsaugos riba vietoje dviejų |
| Žurnalas su maišų grandine, patikra ir atkartojimu | Paprastas žurnalas, kurio programa negali keisti ar trinti | Apimtis. Administratoriaus pakeitimas duomenų bazėje nebūtų pastebėtas |
| Saugumo tikslai SEC-1, SEC-2, SEC-3; 5 portfeliai ir 1000 sprendimų | SEC-1 ir SEC-2 su 3 portfeliais; SEC-3 atsisakyta | Nėra maišų grandinės, todėl SEC-3 nepasiektas. SEC-2 neapima taisyklių rinkinių ir išimčių tvirtinimo, nes šių funkcijų nėra |
| Nekintamos taisyklių rinkinio versijos | Viena keičiama įmonės nustatymų eilutė | Apimtis. Nematyti, kas ir kada pakeitė ribą |
| 4 taisyklės, išimčių tvirtinimas, paketinė patikra | Duomenų pilnumo patikra ir emitento ribos taisyklė | Apimtis. Nėra draudžiamų instrumentų sąrašo, grynųjų minimumo, F2 ir F4 |
| Atsakyme kiekvienos taisyklės rezultatas ir skaičiai | Tik sprendimas | Apimtis. Naudotojas nemato, kodėl blokuota |
| Antras atributas – plečiamumas: portfelio užraktas, k6, kelios kopijos | Neįgyvendinta | Apimtis. Du vienu metu išsiųsti pavedimai gali abu būti priimti |
| Grafinės sąsajos nėra | Nedidelis demonstracinis puslapis | Lengviau parodyti veikimą |
| Spring Boot 3, Spring Data JPA | Spring Boot 4.1, gryna SQL per `JdbcTemplate` | Naujausia versija projekto pradžioje; SQL matomas kiekvienas `tenant_id` filtras |
| HTTPS ir OpenAPI aprašas | HTTP, API aprašytas README | Tik vietinė demonstracija |

### AI panaudojimas

AI naudojau programuodamas, rašydamas testus ir dokumentaciją. Išsamus žurnalas: [ai-usage-log.md](ai-usage-log.md).

| Įrankis ir užduotis | Kas sugeneruota ir panaudota | Ką atmečiau ar perrašiau ir kodėl | Kaip patikrinta |
|---|---|---|---|
| Claude, I etapas: idėja ir dalykinė sritis | Idėjų sąrašas, sąvokų paaiškinimai, skaitiniai pavyzdžiai | Atmečiau pirmą idėjų rinkinį ir mokėjimų autorizacijos idėją, nes ji panaši į CRUD; sumažinau taisyklių skaičių | Palyginta su viešais šaltiniais, pavyzdžiai perskaičiuoti |
| Claude Code, II etapas: dalis variklio, duomenų sluoksnis, API, testai | Dalis kodo ir testų; `Money`, taisyklės ir sujungimo klases bei dalį testų rašiau pats | Lambdas pakeitėme ciklais, `record` – įprasta klase, sąlyginį (ternary) operatorių – `if`, kad galėčiau paaiškinti kodą | Testai, Checkstyle, SpotBugs, rankiniai mutacijų bandymai, užklausos su curl |
| Claude Code, III etapas: rolės, `AccessGuard`, įmonės riba, sprendimų žurnalas, saugumo testai, puslapis | Visą III etapo kodą ir testus parašė AI mano prašymu | Pašalinau sugeneruotą maišų grandinę, išimčių tvirtinimą ir taisyklių versijas, kad liktų apimtis, kurią galiu paaiškinti | `./mvnw verify`, du sąmoningi saugumo sugadinimai, užklausos konteineriuose |
| Claude Code, III etapas: prisijungimas vardu ir slaptažodžiu | BCrypt, HTTP Basic, `GET /me`, prisijungimo forma, testai | Atmečiau AI siūlymą palikti API raktus ir pridėti tik prisijungimo langą, nes norėjau tikro prisijungimo | `./mvnw verify` (82 testai, 0 Checkstyle ir SpotBugs pastabų), užklausos konteineriuose |
| Claude Code, dokumentacija | README, šio ir kitų III etapo dokumentų juodraščiai | – | Rezultatai šiame dokumente gauti paleidus testus ir sistemą |

**AI kaip sistemos funkcija.** Sistema AI nenaudoja: atitikties sprendimas turi būti deterministinis ir paaiškinamas.
