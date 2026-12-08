# Beslissingen

Per week: wat ik gedaan heb, wat nog open staat, en welke keuze ik gemaakt heb en waarom.

## Week 8 – Analyse en servicegrenzen

- Gedaan: analyse (`exam/docs/analyse.md`), C2-containerdiagram, C4-domeinmodel en wireframes.
- Keuze: vijf services (recipe, order, inventory, delivery, notification). Recipe en inventory apart, omdat ze om een andere reden veranderen en "ingrediënt" in beide iets anders betekent.
- Keuze: geen customer-service. Het adres reist mee met de bestelling; dat is genoeg voor deze case.
- Keuze: bestellen is synchroon (Feign naar recipe, inventory en delivery), alles na de bevestiging asynchroon via RabbitMQ.
- Open: voorraad wordt synchroon gecontroleerd maar pas asynchroon gereserveerd. Twee gelijktijdige bestellingen kunnen allebei door de controle raken.

## Week 9 – Eerste services

- Gedaan: multi-module `pom.xml` in `exam/backend` met vijf modules. Elke service behalve notification heeft een eigen MySQL-database (poort 3316–3319).
- Gedaan: recipe-service volledig in drie lagen (controller, service, repository) met DTO-records, validatie en een `GlobalExceptionHandler`. Order- en inventory-service hebben hun entities; inventory ook repositories en service.
- Keuze: regels staan in de entity zelf, zoals `Order.cancel()` (enkel bij `PLACED` of `CONFIRMED`) en `StockItem.canReserve()`. Zo kan de service ze niet omzeilen.
- Keuze: verwijzingen naar een andere service zijn gewone `Long`-id's, geen `@ManyToOne`, omdat elke service een eigen database heeft.
- Open: controllers voor order en inventory, delivery-service volledig, en de tests (week 10).

## Week 10–12 – Config, discovery, gateway en Feign

- Gedaan: config-service (8088), discovery-service (Eureka, 8061) en gateway-service (8080) met `lb://`-routes en CORS voor de frontend op `localhost:4200`.
- Gedaan: order-service roept recipe, inventory en delivery aan via `@FeignClient` op servicenaam, nooit op `localhost`.
- Keuze: elke Feign-client heeft een fallback die een 503 `SERVICE_UNAVAILABLE` geeft. Een fallback die "er is voorraad" antwoordt zou een bestelling bevestigen die niet kan.
- Keuze: de time limiter van Resilience4j staat uit. De Feign-timeouts (2 s verbinden, 3 s lezen) bepalen wanneer een oproep faalt.

## Week 13 – Messaging

- Gedaan: events `order.confirmed`, `order.cancelled`, `delivery.started`, `delivery.completed` en `ingredient.created` via RabbitMQ.
- Keuze: fanout-exchanges met één queue per consumer, met de naam `<consumer>.<event>`. Zo krijgen delivery en notification elk hun eigen kopie van hetzelfde event.
- Keuze: elke service declareert zelf de exchanges en queues die hij gebruikt, met een `JacksonJsonMessageConverter`. De volgorde van opstarten maakt dan niet uit.
- Keuze: elke service heeft een eigen kopie van de event-records, enkel met de velden die hij nodig heeft. Delivery heeft geen lijst met items in `OrderConfirmedEvent`.
- Keuze: publiceren staat in een `try/catch` op `AmqpException`. Als RabbitMQ weg is, blijft de bestelling bewaard; de andere services worden pas later bijgewerkt (eventual consistency).

## Week 14 – Docker en documentatie

- Gedaan: een Dockerfile per service en één `docker-compose.yml` in `exam/backend` met de databases, RabbitMQ, Loki, Grafana en alle services.
- Gedaan: Swagger UI via springdoc in elke service en verzameld in de gateway.
- Keuze: de Dockerfiles gebruiken `eclipse-temurin:25-jre-alpine`, omdat het project op Java 25 gebouwd wordt. Een JRE 21 kan die jars niet starten.
- Keuze: `<finalName>` per service, zodat de jar altijd `<service>.jar` heet en de Dockerfile hem vindt zonder versienummer.
- Keuze: `@OpenAPIDefinition(servers = @Server(url = "/"))`, zodat "Try it out" in Swagger via de gateway gaat en niet naar het interne adres van de service.
- Keuze: JaCoCo maakt een rapport bij `mvn test`, nog zonder `check`-goal die de build laat falen.
- Open: unit- en integratietests per service en 70 % coverage, ook de test voor een vol leverslot (`SLOT_FULL`).
