# javaFullStack_Oranoos – Maaltijdboxen

Examenproject Fullstack Java (PXL). Microservices-backend met Spring Boot 4.0.8 en Java 25, en een Angular-frontend.

## Structuur van de repository

| Map | Inhoud |
|---|---|
| `exam/backend` | Het examenproject: multi-module Maven-project met de vijf services en config, discovery en gateway |
| `exam/docs` | Analyse, C2- en C4-diagram (`docs/architecture`), wireframes |
| `exam/frontend` | Angular-frontend voor klant, medewerker en chauffeur |
| `microservices` | Labo-oefeningen uit de lessen (employee, department, organization, notification) |

## Services en waarom deze grenzen

| Service | Poort | Database | Verantwoordelijkheid |
|---|---|---|---|
| recipe-service | 8081 | `recipe` (3316) | Weekmenu, recepten en ingrediënten |
| order-service | 8082 | `orders` (3317) | Bestellingen plaatsen, opvolgen en annuleren |
| inventory-service | 8083 | `inventory` (3318) | Voorraad en reservaties per bestelling |
| delivery-service | 8084 | `delivery` (3319) | Leverslots en ritten van de chauffeur |
| notification-service | 8085 | geen | Meldingen naar de klant (schrijft naar de log) |
| config-service | 8088 | geen | Centrale configuratie voor alle services |
| discovery-service | 8061 | geen | Eureka: services vinden elkaar op naam |
| gateway-service | 8080 | geen | Eén ingang naar buiten, met CORS en Swagger UI |

- **Recipe en inventory apart.** Een recept verandert met het weekmenu, de voorraad bij elke levering en bestelling. Twee redenen om te wijzigen, dus twee services. "Ingrediënt" betekent ook iets anders: "200 g per persoon" tegenover "nog 12 kg in stock".
- **Delivery apart.** Tijdsloten en capaciteit zijn een eigen probleem, en een chauffeur ziet iets anders dan een klant.
- **Geen customer-service.** De klant-id komt uit de header `X-User-Id` en het adres reist mee met de bestelling.
- **Eigen database per service.** Verwijzingen naar een andere service zijn gewone `Long`-id's, geen `@ManyToOne`.

Meer uitleg staat in `exam/docs/analyse.md`.

## Lokaal opstarten

Vereist: Java 25, Maven, Docker.

### Alles in Docker

`docker-compose.yml` staat in `exam`, naast deze README. Bouw eerst de jars in `exam/backend` en start daarna vanuit `exam`:

```bash
cd exam/backend
mvn clean package -DskipTests
cd ..
docker compose up -d --build
docker compose ps
```

Wacht ongeveer een minuut tot alles bij Eureka staat. Stoppen en de databases leegmaken:

```bash
docker compose down -v
```

| Wat | URL |
|---|---|
| Gateway (alle API's) | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| Eureka | http://localhost:8061 |
| RabbitMQ-dashboard (guest/guest) | http://localhost:15672 |
| Grafana | http://localhost:3000 |

Poort 5672 en 15672 moeten vrij zijn, anders start de RabbitMQ-container niet.

Het bevroren API-contract voor de frontend staat in `exam/openapi.yaml`.

### Frontend

Vereist: Node.js. De backend moet draaien op de gateway (poort 8080). CORS laat alleen `http://localhost:4200` toe.

```bash
cd exam/frontend
npm ci
npm start
```

Open http://localhost:4200. Er is geen wachtwoord: kies een gebruikersnaam en een rol.

| Rol | Gebruikersnaam | Wat je ziet |
|---|---|---|
| KLANT | vrij, bv. `jan` | weekmenu, bestellen, mijn bestellingen |
| MEDEWERKER | vrij, bv. `mia` | recepten, voorraad |
| CHAUFFEUR | `chauffeur` | mijn rit (elke rit hoort bij `chauffeur`) |

Testen:

```bash
npm run test:coverage
npm run e2e
npx monocart show-report e2e-report/index.html
```

`npm run test:coverage` toont de coverage van de unit tests in de console en in `coverage/`. `npm run e2e` draait Playwright tegen de echte backend en schrijft het coverage-rapport naar `e2e-report/`.

### Eén bestelling volgen door de keten

Elke service logt met `[service,traceId,spanId]` en stuurt zijn logs naar Loki. De traceId gaat mee in de Feign-calls en in de RabbitMQ-berichten.

1. Plaats een bestelling.
2. Neem de traceId uit de logregel `Bestelling … bevestigd` van order-service.
3. Open Grafana (http://localhost:3000), kies Explore met Loki en zoek `{app=~".+"} |= "<traceId>"`.

Je ziet dan order-service, de Feign-calls naar recipe, inventory en delivery, en de drie listeners van `order.confirmed`.

### Lokaal ontwikkelen zonder Docker voor de services

1. Start de vier databases:

```bash
docker run -d --name mb-recipe -p 3316:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=recipe mysql:8.4
docker run -d --name mb-orders -p 3317:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=orders mysql:8.4
docker run -d --name mb-inventory -p 3318:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=inventory mysql:8.4
docker run -d --name mb-delivery -p 3319:3306 -e MYSQL_ROOT_PASSWORD=root -e MYSQL_DATABASE=delivery mysql:8.4
```

2. Bouw het project:

```bash
cd exam/backend
mvn clean install -DskipTests
```

3. Start RabbitMQ, Loki en Grafana vanuit `exam` met `docker compose up -d rabbitmq loki grafana`.

4. Start de services in deze volgorde, vanuit IntelliJ of met `mvn spring-boot:run -pl <service>`: config-service, discovery-service, gateway-service, daarna recipe-, order-, inventory-, delivery- en notification-service.

## Vereenvoudigingen

- Geen echte login: rol en gebruiker komen uit de headers `X-User-Role` en `X-User-Id`.
- Geen customer-service: het leveradres zit in de bestelling.
- Eén rit per leverslot, met de vaste chauffeur-id `chauffeur`. Geen routeplanning.
- De status `PLACED` ziet een klant niet: de controles zijn synchroon, dus een bestelling wordt meteen `CONFIRMED` of geweigerd.
- Een tekort dat pas bij de asynchrone reservatie opduikt, wordt gelogd. Er is geen compenserend event.
- notification-service verstuurt geen echte mails, enkel een logregel.
