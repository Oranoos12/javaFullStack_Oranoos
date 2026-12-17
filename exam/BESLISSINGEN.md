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

## Week 10 – Testen en contract

- Gedaan: per service unit tests met Mockito (`ArgumentCaptor`, `verify(..., never())`), controllertests met MockMvc en integratietests met Testcontainers tegen een echte MySQL.
- Gedaan: `openapi.yaml` in `exam`, samengevoegd uit de `/v3/api-docs` van de vier services. Dit is het bevroren contract voor de frontend.
- Keuze: regels testen op de entity zelf (`OrderTest`, `DeliverySlotTest`), zonder Spring, omdat dat het snelst is en de regel daar woont.
- Open: Feign en de gateway bestaan nog niet; order-service kan nog niet echt controleren.

## Week 11 – Discovery en Feign

- Gedaan: discovery-service (Eureka, 8061). Elke service meldt zich aan.
- Gedaan: order-service roept recipe, inventory en delivery aan via `@FeignClient` op servicenaam, nooit op `localhost`. US2 controleert synchroon voorraad en leverslot.
- Keuze: elke Feign-client heeft een fallback die een 503 `SERVICE_UNAVAILABLE` geeft. Een fallback die "er is voorraad" antwoordt zou een bestelling bevestigen die niet kan.
- Keuze: een 404 van recipe- of delivery-service wordt in de fallback herkend en wordt een 404 voor de klant (`RECIPE_NOT_FOUND`, `SLOT_NOT_FOUND`), geen 503.
- Open: configuratie staat nog in elke service apart.

## Week 12 – Config en gateway

- Gedaan: config-service (8088) met de configuratie van alle services, en gateway-service (8080) met `lb://`-routes en CORS voor de frontend op `localhost:4200`.
- Gedaan: de Angular-frontend praat met de echte backend via de gateway.
- Keuze: de time limiter van Resilience4j staat uit. De Feign-timeouts (2 s verbinden, 3 s lezen) bepalen wanneer een oproep faalt.
- Keuze: CORS staat één keer op de gateway, niet in elke service.
- Open: alles na de bevestiging (reserveren, inplannen, melden) gebeurt nog niet.

## Week 13 – Observability en messaging

- Gedaan: Micrometer Tracing met OpenTelemetry en `feign-micrometer`. Logback stuurt de logs met traceId naar Loki; Grafana toont ze.
- Keuze: tracing staat ook aan op de `RabbitTemplate` en de listeners, zodat de traceId door de queue meegaat.

- Gedaan: events `order.confirmed`, `order.cancelled`, `delivery.started`, `delivery.completed` en `ingredient.created` via RabbitMQ.
- Keuze: fanout-exchanges met één queue per consumer, met de naam `<consumer>.<event>`. Zo krijgen delivery en notification elk hun eigen kopie van hetzelfde event.
- Keuze: elke service declareert zelf de exchanges en queues die hij gebruikt, met een `JacksonJsonMessageConverter`. De volgorde van opstarten maakt dan niet uit.
- Keuze: elke service heeft een eigen kopie van de event-records, enkel met de velden die hij nodig heeft. Delivery heeft geen lijst met items in `OrderConfirmedEvent`.
- Keuze: publiceren staat in een `try/catch` op `AmqpException`. Als RabbitMQ weg is, blijft de bestelling bewaard; de andere services worden pas later bijgewerkt (eventual consistency).
- Keuze: `default-requeue-rejected=false`. Een bericht waarvoor de listener een fout gooit, wordt niet eindeloos opnieuw afgeleverd en blokkeert de queue niet.
- Open: een tekort dat pas bij de asynchrone reservatie opduikt, wordt alleen gelogd.
- Open: delivery-service krijgt `order.confirmed` en `order.cancelled` via twee aparte queues. RabbitMQ garandeert geen volgorde tussen queues. Wordt een bestelling binnen een seconde na het plaatsen geannuleerd, dan kan de annulering eerst verwerkt worden en blijft de stop in de rit staan. De bestelling zelf blijft `CANCELLED`: order-service zet ze niet meer op `IN_DELIVERY` of `DELIVERED`. Een echte oplossing is één queue voor beide events, zodat ze in volgorde verwerkt worden.

## Week 14 – Docker en documentatie

- Gedaan: een Dockerfile per service en één `docker-compose.yml` in `exam` met de databases, RabbitMQ, Loki, Grafana en alle services. `openapi.yaml` staat ernaast.
- Gedaan: de frontend heeft een flow per rol volgens de wireframe: klant (weekmenu, bestellen met leverslot per dag, bestellingen), medewerker (recepten, voorraad) en chauffeur (mijn rit).
- Gedaan: Swagger UI via springdoc in elke service en verzameld in de gateway.
- Keuze: de Dockerfiles gebruiken `eclipse-temurin:25-jre-alpine`, omdat het project op Java 25 gebouwd wordt. Een JRE 21 kan die jars niet starten.
- Keuze: `<finalName>` per service, zodat de jar altijd `<service>.jar` heet en de Dockerfile hem vindt zonder versienummer.
- Keuze: `@OpenAPIDefinition(servers = @Server(url = "/"))`, zodat "Try it out" in Swagger via de gateway gaat en niet naar het interne adres van de service.
- Keuze: JaCoCo maakt een rapport bij `mvn verify` en een `check`-goal laat de build falen onder 70 % lijncoverage.
- Keuze: `TZ: Europe/Brussels` voor order-service in `docker-compose.yml`. `createdAt` is een `LocalDateTime` zonder tijdzone; zonder deze regel staat de besteltijd in UTC en toont de frontend een uur te vroeg.
- Keuze: een slot met een vertrokken rit neemt geen bestellingen meer aan (409), zodat een bestelling nooit `CONFIRMED` blijft terwijl haar rit al onderweg is.
- Open: niets voor de minimale vereisten. De race tussen controle en asynchrone reservatie blijft een bewuste vereenvoudiging.
