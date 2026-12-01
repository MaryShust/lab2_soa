# Описание проекта LabWork SOA (ЛР №2 + ЛР №3)

Документ описывает **фактическое** состояние репозитория: что это за система,
из каких сервисов состоит, какая у неё архитектура, как она работает и какие
средства/технологии используются. Описание соответствует коду в текущей ветке
(никаких «планируемых» компонентов здесь нет).

---

## 1. Назначение и предметная область

Проект — учебная реализация **микросервисной системы** (дисциплина «СОА /
Информационные системы»). Домен — коллекция **лабораторных работ** (класс
`LabWork`), у каждой из которых есть:

- название;
- координаты (`Coordinates`: `x`, `y`);
- дата создания (генерируется сервером);
- числовые характеристики: `minimalPoint`, `personalQualitiesMinimum`, `averagePoint`;
- сложность (`Difficulty`: `NORMAL`, `INSANE`, `TERRIBLE`);
- необязательный автор (`Person`: имя, дата рождения, рост, вес, паспорт).

Система предоставляет над этой коллекцией REST API (CRUD, фильтрацию,
сортировку, пагинацию и специальные операции), два бизнес-сервиса и веб-клиент.

Контракт API зафиксирован в `src/docs/openapi.yaml` (OpenAPI 3.0.3) — все
реализованные эндпоинты строго ему соответствуют.

---

## 2. Соответствие заданию (`task.txt`)

Задание содержит требования двух лабораторных работ. Репозиторий реализует их
в виде единой микросервисной системы.

| Требование | Как выполнено |
|---|---|
| Первый сервис — Spring MVC REST | `labwork-service` (Spring MVC + JPA) |
| Второй сервис — вызывает API первого | `bars-service` (обращается к `labwork-service`) |
| Все функции API по спецификации | все `operationId` из `openapi.yaml` реализованы |
| Клиент на веб-фреймворке | `client` (Spring Boot + Thymeleaf) |
| Сортировка/фильтрация/пагинация | параметры `sort`, `filter`, `page`, `size` в API и в UI |
| Человеко-читаемый вывод | HTML-таблицы и параграфы (Thymeleaf) |
| Информирование об ошибках | тело `{status,message}` + отображение в UI |
| «Вызываемый» сервис на Spring Cloud | Config + Eureka + Ribbon (`labwork-service`) |
| Config Service | `config-server` (Spring Cloud Config, native) |
| Service Discovery = Eureka | `eureka-server` |
| Load Balancer = Ribbon | Netflix Ribbon (`@LoadBalanced RestTemplate`) |
| API Gateway = Zuul | `zuul-proxy` (`@EnableZuulProxy`) |
| Все запросы через Gateway | `client` ходит только на `zuul-proxy` |
| «Вызывающий» сервис на Spring Boot | `bars-service` (Spring Boot MVC) |
| Второй экземпляр + HAProxy | `bars-service-1`/`bars-service-2` + `haproxy` |
| Совместимость API с предыдущими ЛР | сохранена (тот же `openapi.yaml`) |

**Осознанные отступления (важно знать на защите):**

- В версии ЛР №2 сервисы были на Payara (`labwork-service`, WAR) и WildFly
  (`bars-service`, JAX-RS). В ЛР №3 по заданию оба сервиса переведены на Spring
  Boot/Spring Cloud, поэтому артефактов WAR/JAX-RS в текущем коде нет — это
  следствие переработки под ЛР №3.
- HTTPS с самоподписанным сертификатом организован на **шлюзе** (`zuul-proxy`).
  Снаружи доступен только HTTPS; внутренний обмен между сервисами идёт по HTTP
  внутри docker-сети (это типовой паттерн «TLS-терминация на gateway»).

---

## 3. Технологический стек

| Категория | Технология / средство |
|---|---|
| Язык / сборка | Java 11, Maven (multi-module), `packaging` jar |
| Основной фреймворк | Spring Boot **2.3.12.RELEASE** |
| Микросервисы | Spring Cloud **Hoxton.SR12** (BOM) |
| Service Discovery | **Netflix Eureka** (server + client) |
| Client-side LB | **Netflix Ribbon** (`spring-cloud-starter-netflix-ribbon`, `@LoadBalanced`) |
| API Gateway | **Netflix Zuul** (`@EnableZuulProxy`) |
| Конфигурация | Spring Cloud Config Server (backend `native`) + Config Client (`bootstrap.yml`) |
| «Вызываемый» сервис | Spring MVC REST + Spring Data JPA + Hibernate |
| БД | **PostgreSQL 16** (образ `postgres:16-alpine`), драйвер `42.2.20` |
| JSON | Jackson + `JavaTimeModule` (ISO-даты) |
| «Вызывающий» сервис | Spring Boot MVC + `@LoadBalanced RestTemplate` |
| Веб-клиент | Spring Boot MVC + **Thymeleaf** (`thymeleaf-extras-java8time`) |
| HTTP-клиент клиента | `java.net.http.HttpClient` (insecure `SSLContext` для self-signed) |
| Внешняя балансировка | **HAProxy 2.9** |
| Мониторинг | Spring Boot Actuator (`/actuator/health`) |
| Контейнеризация | Docker (multi-stage `Dockerfile`) + Docker Compose |

Корневой `pom.xml`: `groupId=inf_system.lab2`, `version=3.0.0`, импорт двух BOM
(`spring-boot-dependencies` и `spring-cloud-dependencies`). Java 11 потому, что
настоящие Ribbon и Zuul совместимы только со стеком Boot 2.x / `javax.*`.

---

## 4. Состав проекта (модули)

Многомодульный Maven-проект:

| Модуль | Роль | Ключевые зависимости | Порт |
|---|---|---|---|
| `config-server` | Config Service | `spring-cloud-config-server` | 8888 |
| `eureka-server` | Service Discovery | `spring-cloud-starter-netflix-eureka-server` | 8761 |
| `zuul-proxy` | API Gateway | `spring-cloud-starter-netflix-zuul`, Ribbon, Eureka, Config | 8443 (HTTPS) |
| `labwork-service` | «Вызываемый» сервис (источник данных) | web, data-jpa, validation, Actuator, Eureka, Ribbon, Config, PostgreSQL | 8081 |
| `bars-service` | «Вызывающий» сервис | web, Actuator, Eureka, Ribbon, Config | 8090 / 8091 |
| `client` | Веб-клиент | web, thymeleaf, thymeleaf-extras-java8time, validation | 8082 |

Вспомогательные файлы:

```
deploy/haproxy/haproxy.cfg     # балансировка двух экземпляров bars-service
docker-compose.yml             # весь стек (postgres + 6 модулей + haproxy)
Dockerfile                     # multi-stage сборка (maven -> JRE), один таргет на модуль
certs/                         # сертификаты (артефакты ЛР2; в ЛР3 не используются)
src/docs/openapi.yaml          # спецификация API
```

---

## 5. Архитектура

```
                       HTTPS (self-signed)
   ┌──────────┐   ─────────────────────────►  ┌───────────────────────────┐
   │  client  │                               │  zuul-proxy (API Gateway) │
   │  :8082   │                               │  HTTPS :8443              │
   │Thymeleaf │                               └─────────────┬─────────────┘
   └──────────┘                                             │
                        ┌─────────────────────────────────┼──────────────────────────┐
                        │ /labworks/**                    │ /bars/**                 │
                        ▼ (serviceId → Eureka+Ribbon)      ▼ (url → HAProxy)         │
               ┌──────────────────┐            ┌──────────────────────┐              │
               │ labwork-service  │            │ HAProxy :8080        │              │
               │ «вызываемый»     │            │ roundrobin           │              │
               │ :8081            │            └───────┬───────┬──────┘              │
               └────────┬─────────┘                    │       │                     │
                        │                    ┌─────────▼──┐ ┌──▼─────────┐           │
                        │                    │bars-svc-1  │ │bars-svc-2  │           │
                        │                    │ :8090      │ │ :8091      │           │
                        │                    └─────┬──────┘ └────┬───────┘           │
                        │      Ribbon (Eureka)     │             │                   │
                        └──────────────────────────┴─────────────┘◄──────────────────┘
                                                   │
                                ┌──────────────────┴───────────────────┐
                                │                                      │
                      ┌─────────▼─────────┐                ┌───────────▼──────────┐
                      │  eureka-server    │                │  config-server       │
                      │  Discovery :8761  │                │  (native) :8888      │
                      └───────────────────┘                └──────────────────────┘
```

Ключевые принципы:

- **Единая точка входа** — снаружи ко всей системе обращаются только через
  `zuul-proxy` (HTTPS). Клиент не знает внутренних адресов.
- **Service Discovery** — все бизнес-сервисы и шлюз регистрируются в Eureka.
- **Клиентская балансировка (Ribbon)** — `bars-service` вызывает
  `labwork-service` по логическому имени `labwork-service`, Ribbon выбирает
  экземпляр по данным Eureka.
- **Серверная балансировка (HAProxy)** — два экземпляра `bars-service`
  уравновешиваются HAProxy (round-robin, health-check).
- **Централизованная конфигурация** — сервисы подтягивают настройки из
  Config Server.
- **TLS-терминация на шлюзе** — self-signed сертификат на `zuul-proxy`.

---

## 6. Как работает каждый компонент

### 6.1. config-server (Config Service)

- `@EnableConfigServer`, backend `native`, `search-locations=classpath:/config`.
- Файлы конфигурации: `config/application.yml` (общие настройки Eureka для всех),
  `config/labwork-service.yml`, `config/bars-service.yml`, `config/zuul-proxy.yml`.
- Отдаёт конфиг по `GET /{application}/{profile}`, клиент идентифицируется по
  `spring.application.name`.

**Config Client.** В каждом сервисе есть `bootstrap.yml` (в Boot 2.3 bootstrap
включён по умолчанию):

```yaml
spring:
  application:
    name: labwork-service        # имя приложения → какой файл конфига отдать
  cloud:
    config:
      uri: ${CONFIG_SERVER_URL:http://localhost:8888}
      fail-fast: false            # не падать, если Config Server недоступен
```

### 6.2. eureka-server (Service Discovery)

- `@EnableEurekaServer`, порт 8761.
- `register-with-eureka=false`, `fetch-registry=false` (реестр сам себя не
  регистрирует), `enable-self-preservation=false` (предсказуемость в Docker).
- Клиенты регистрируются при старте, шлют heartbeat и периодически забирают
  реестр. Проверка: `GET http://localhost:8761/eureka/apps`.

### 6.3. zuul-proxy (API Gateway)

- `@EnableZuulProxy` + `@EnableDiscoveryClient`, порт 8443 с HTTPS.
- TLS: `server.ssl` → `classpath:keystore.p12` (PKCS12, alias `zuul`,
  пароль `changeit`).
- Маршруты (`application.yml`):

```yaml
zuul:
  ignored-services: '*'
  strip-prefix: false            # сохранить пути API (/labworks/..., /bars/...)
  routes:
    labwork:
      path: /labworks/**
      serviceId: labwork-service # через Eureka + Ribbon
      stripPrefix: false
    bars:
      path: /bars/**
      url: ${BARS_ROUTE_URI:http://localhost:8080}  # напрямую в HAProxy
      stripPrefix: false
```

- `stripPrefix: false` критично: по умолчанию Zuul срезает префикс, и
  `/labworks/1` ушёл бы в `/1`.
- Ribbon прогрет (`ribbon.eager-load`), таймаут Hystrix увеличен до 15 c,
  чтобы первый (холодный) вызов к `labwork-service` не падал по таймауту.

### 6.4. labwork-service («Вызываемый» сервис)

- Spring Boot + Spring MVC REST + Spring Data JPA (Hibernate) + PostgreSQL.
- Порт 8081, конфигурация БД из переменных окружения:

```properties
spring.datasource.url=${DB_URL:jdbc:postgresql://localhost:5432/soa}
spring.datasource.username=${DB_USER:postgres}
spring.datasource.password=${DB_PASSWORD:test}
spring.jpa.hibernate.ddl-auto=update
```

- Регистрируется в Eureka, зависит от Ribbon и Config Client.
- Слои:

```
web/         LabWorkController, GlobalExceptionHandler
service/     LabWorkService (бизнес-логика, маппинг Entity→DTO)
repository/  LabWorkRepository (JpaRepository)
model/       LabWork, Coordinates, Person, Difficulty (JPA-сущности)
dto/         LabWorkDto, CoordinatesDto, PersonDto, ErrorDto
query/       QueryParser, CriteriaBuilderSupport, SortField/FilterField/Operator/...
exception/   BadRequestException, NotFoundException
config/      JacksonConfig (JavaTimeModule, ISO-даты)
```

- **REST-контроллер** (`/labworks`) — все операции OpenAPI, данные через
  query-параметры (тело не используется).
- **Валидация** ограничений целостности в контроллере: `x≤678`, `y>-963`,
  `minimalPoint/personalQualitiesMinimum/averagePoint>0`, автор — непустое имя,
  рост/вес > 0, `passportID ≤ 34`. Нарушение → HTTP 400.
- **Фильтрация/сортировка/пагинация** — см. раздел 7.
- **Обработка ошибок** — `@RestControllerAdvice` → JSON `{status,message}`
  (404 Not Found, 400 Bad Request, 500 Internal).

### 6.5. bars-service («Вызывающий» сервис)

- Spring Boot MVC, `server.servlet.context-path=/bars`, порты 8090/8091
  (два экземпляра).
- Регистрируется в Eureka, использует **Ribbon** через `@LoadBalanced
  RestTemplate` — ходит на `http://labwork-service/...` (имя из Eureka):

```java
@Bean
@LoadBalanced
public RestTemplate loadBalancedRestTemplate() { return new RestTemplate(); }
```

- Ресурсы (`@RestController`):

| Метод | Путь | Назначение |
|---|---|---|
| POST | `/bars/discipline/{discipline-id}/labwork/{labwork-id}/add` | добавить работу в дисциплину |
| POST | `/bars/labwork/{labwork-id}/difficulty/increase?steps-count=N` | повысить сложность |

- **Бизнес-логика** (`BarsService`):
  - `addLabWorkToDiscipline`: валидация id → проверка дисциплины → `getById`
    у первого сервиса → добавление (повтор → 409 Conflict);
  - `increaseDifficulty`: валидация `steps-count ≥ 1` → `getById` →
    `NORMAL→INSANE→TERRIBLE` на N шагов (выход за границу → 400) → `PUT`
    в первый сервис.
- **Клиент первого сервиса** (`LabWorkClient`) — `@LoadBalanced RestTemplate`,
  логическое имя `labwork-service`; ошибки апстрима маппятся в 400/404/500.
- **DisciplineStore** — in-memory (`ConcurrentHashMap`), набор известных
  дисциплин задаётся `bars.disciplines` / `BARS_DISCIPLINES` (по умолчанию `1,2,3`).
  Данные не персистентны.
- **Обработка ошибок** — `@RestControllerAdvice` → `{status,message}`
  (400/404/409/500).

### 6.6. HAProxy (внешняя балансировка bars)

`deploy/haproxy/haproxy.cfg`:

```
frontend bars_frontend  bind *:8080  →  backend bars_backend
backend bars_backend:
  balance roundrobin
  option httpchk GET /bars/actuator/health
  server bars1 bars-service-1:8090 check
  server bars2 bars-service-2:8091 check
frontend stats  bind *:8404  stats uri /stats
```

HAProxy маршрутизирует запросы к двум экземплярам `bars-service` по кругу и
исключает упавшие (health-check). Gateway ходит на `http://haproxy:8080`.

### 6.7. client (веб-клиент)

- Spring Boot MVC + Thymeleaf, порт 8082.
- Ходит **только на шлюз**: `services.gateway.url=https://localhost:8443`.
- Единая точка обращения — `GatewayService` на `java.net.http.HttpClient` с
  insecure `SSLContext` (доверие self-signed сертификату шлюза).
- Экраны (Thymeleaf-шаблоны): `index` (таблица + форма sort/filter/page/size),
  `form` (создание/редактирование), `view` (детали + операции Bars),
  `byDifficulty`, `greaterThan`, `error`.
- Данные преобразуются в человеко-читаемый вид (таблицы, даты через
  `#temporals.format`, координаты `x=.., y=..`, автор в виде параграфов).
- Ошибки сервисов (`GatewayException(status, message)`) показываются
  пользователю в блоке ошибки или на странице `error`.

---

## 7. Контракт API (`src/docs/openapi.yaml`)

### 7.1. labwork-service — `/labworks`

| Метод | Путь | operationId | Ответ |
|---|---|---|---|
| GET | `/labworks` | `getLabWorks` | 200 список (page/size/sort/filter) |
| POST | `/labworks` | `addLabWork` | 201 созданный объект |
| GET | `/labworks/{id}` | `getLabWorkById` | 200 / 404 |
| PUT | `/labworks/{id}` | `updateLabWork` | 200 / 400 / 404 |
| DELETE | `/labworks/{id}` | `deleteLabWork` | 204 / 404 |
| GET | `/labworks/by-max-person-min` | `getLabWorkWithMinimalAuthor` | 200 / 404 |
| GET | `/labworks/by-difficulty?difficulty=` | `countLabWorksByDifficulty` | 200 (число) |
| GET | `/labworks/by-minimal-point-greater-than?minimal-point=` | `getLabWorksWithMinimalPointGreaterThan` | 200 (список) |

Создание/обновление — **только query-параметры** (`name`, `x`, `y`,
`minimal-point`, `personal-qualities-minimum`, `average-point`, `difficulty`,
`author-name`, `author-birthday`, `author-height`, `author-weight`,
`author-passport-id`).

### 7.2. bars-service — `/bars`

| Метод | Путь | operationId |
|---|---|---|
| POST | `/bars/discipline/{discipline-id}/labwork/{labwork-id}/add` | `addLabWorkToDiscipline` |
| POST | `/bars/labwork/{labwork-id}/difficulty/increase?steps-count=` | `increaseDifficulty` |

### 7.3. Сортировка, фильтрация, пагинация

- **`sort`** — `поле:направление`, несколько через запятую, применяются
  последовательно: `?sort=name:asc,coordinates.x:desc,author.height:asc`.
  Поля: `id, name, coordinates.x, coordinates.y, creationDate, minimalPoint,
  personalQualitiesMinimum, averagePoint, difficulty, author.name,
  author.birthday, author.height, author.weight, author.passportID`.
- **`filter`** — `поле:оператор:значение`, несколько через запятую (AND):
  `?filter=difficulty:eq:TERRIBLE,minimalPoint:gt:10,author.name:contains:Ivan`.
  Операторы: `eq, ne, gt, ge, lt, le, contains, isnull, notnull`
  (`isnull/notnull` применимы к полю `author`). Неверное поле/оператор → 400.
- **`page`** (с 1, по умолчанию 1), **`size`** (1..1000, по умолчанию 50).
  Если `page` вне диапазона — пустой массив.

Реализация: `QueryParser` разбирает строки и валидирует поля/операторы,
`CriteriaBuilderSupport` строит динамический запрос через **JPA Criteria API**
(predicates + orders + `setFirstResult`/`setMaxResults`).

---

## 8. Модель данных (JPA, `labwork-service`)

- `LabWork` (`@Entity`, таблица `lab_work`): `id` (IDENTITY), `name`,
  `coordinates` (`@Embedded`), `creationDate`, `minimalPoint`,
  `personalQualitiesMinimum`, `averagePoint`, `difficulty`
  (`@Enumerated(STRING)`), `author` (`@OneToOne(cascade=ALL)`).
- `Person` (`@Entity`): `name`, `birthday`, `height`, `weight`, `passportID`;
  реализует `Comparable<Person>` (сравнение «nulls-first» по
  name→birthday→height→weight→passportID — для операции «минимальный автор»).
- `Coordinates` (`@Embeddable`): `x` (≤678), `y` (>−963).
- `Difficulty`: `NORMAL, INSANE, TERRIBLE`.

---

## 9. Потоки выполнения (сценарии)

**Просмотр коллекции с фильтром и сортировкой:**
```
client GET /?sort=name:asc&filter=difficulty:eq:INSANE&page=1&size=10
  → GatewayService → HTTPS GET https://gateway:8443/labworks?... 
  → Zuul (маршрут /labworks/**) → Eureka+Ribbon → labwork-service
  → JPA Criteria (predicates + orders + limit/offset) → JSON
  → Thymeleaf → HTML-таблица
```

**Повышение сложности через «вызывающий» сервис:**
```
client POST /bars/labwork/1/increase?steps=1
  → HTTPS POST https://gateway:8443/bars/labwork/1/difficulty/increase?steps-count=1
  → Zuul (маршрут /bars/**) → HAProxy (round-robin) → bars-service
  → LabWorkClient.getById(1)   ──Ribbon→ labwork-service
  → повышение difficulty (NORMAL→INSANE→TERRIBLE)
  → LabWorkClient.update(...)  ──Ribbon→ labwork-service
  → обновлённый JSON → клиенту
```

**Старт сервиса:**
```
Spring Boot → Config Client идёт в Config Server за конфигом (по имени)
            → Eureka Client регистрируется (имя, ip, порт, UP) и шлёт heartbeat
            → Gateway/Ribbon подтягивают реестр и видят новый экземпляр
```

---

## 10. Конфигурация и переменные окружения

| Переменная | Где | Назначение | По умолчанию |
|---|---|---|---|
| `SERVER_PORT` | все | порт | по модулю |
| `CONFIG_SERVER_URL` | сервисы/шлюз | адрес Config Server | `http://localhost:8888` |
| `EUREKA_URL` | все | адрес Eureka | `http://localhost:8761/eureka/` |
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | labwork | доступ к PostgreSQL | `jdbc:postgresql://localhost:5432/soa` / `postgres` / `test` |
| `BARS_DISCIPLINES` | bars | известные дисциплины | `1,2,3` |
| `LABWORK_SERVICE_ID` | bars | логическое имя апстрима | `labwork-service` |
| `BARS_ROUTE_URI` | zuul | адрес HAProxy для `/bars/**` | `http://localhost:8080` |
| `ZUUL_STRIP_PREFIX` | zuul | сохранять префикс путей | `false` |
| `SERVICES_GATEWAY_URL` | client | адрес шлюза | `https://localhost:8443` |

---

## 11. Сборка и запуск

### Docker (рекомендуется)

`docker-compose.yml` поднимает весь стек: `postgres`, `config-server`,
`eureka-server`, `labwork-service`, `bars-service-1`, `bars-service-2`,
`haproxy`, `zuul-proxy`, `client`.

```bash
docker compose -p lab3 up -d --build
```

| Что | Адрес |
|---|---|
| Веб-клиент | http://localhost:18082 |
| API Gateway (Zuul, HTTPS, self-signed) | https://localhost:18443 |
| Eureka | http://localhost:18761 |
| Config Server | http://localhost:18888 |
| HAProxy stats | http://localhost:18405/stats |

Остановка: `docker compose -p lab3 down`.

`Dockerfile` — multi-stage: сборка в `maven:3.8.6-openjdk-11-slim`, запуск в
`eclipse-temurin:11-jre`; отдельный build-target на каждый модуль.

### Локально

1. `mvn clean package` — соберёт все модули (`target/*.jar`).
2. Запустить PostgreSQL (БД `soa`, `postgres`/`test`).
3. Запустить `config-server`, затем `eureka-server`.
4. Запустить `labwork-service`, два экземпляра `bars-service` (`SERVER_PORT=8090/8091`),
   `zuul-proxy`, `client`.
5. Клиент: http://localhost:8082.

---

## 12. Проверка работоспособности

```bash
# создание объекта через шлюз
curl -k -X POST "https://localhost:18443/labworks?name=LabIoT&x=10&y=20\
&minimal-point=5&personal-qualities-minimum=2&average-point=4.5\
&difficulty=NORMAL&author-name=Ivan&author-birthday=2000-01-01\
&author-height=180&author-weight=75&author-passport-id=AB123"      # 201

# список с фильтром/сортировкой/пагинацией
curl -k "https://localhost:18443/labworks?sort=name:asc&filter=difficulty:eq:INSANE&page=1&size=5"

# операция bars (Gateway → HAProxy → bars → Ribbon → labwork)
curl -k -X POST "https://localhost:18443/bars/labwork/1/difficulty/increase?steps-count=1"
curl -k -X POST "https://localhost:18443/bars/discipline/1/labwork/1/add"   # повтор → 409

# ошибка валидации
curl -k -X POST "https://localhost:18443/labworks?name=Bad&x=999&y=1\
&minimal-point=1&personal-qualities-minimum=1&average-point=1&difficulty=NORMAL"  # 400

# реестр
curl http://localhost:18761/eureka/apps
```

Ожидается: `LABWORK-SERVICE` (1 экземпляр), `BARS-SERVICE` (2 экземпляра),
`ZUUL-PROXY`; в логах HAProxy — чередование `bars1`/`bars2`.

---

## 13. Замечания и ограничения

- **HTTPS только на шлюзе.** Внутренний обмен идёт по HTTP внутри docker-сети;
  снаружи доступен только HTTPS (`zuul-proxy`). Это отличается от буквального
  требования ЛР №2 «оба сервиса по HTTPS», но соответствует роли gateway и ЛР №3.
- **`certs/`** — сертификаты от версии ЛР №2 (Payara/WildFly), в текущей
  архитектуре не используются.
- **`countByDifficulty` в `bars-service`** присутствует, но отдельного эндпоинта
  у него нет (клиент считает количество напрямую через `labwork-service`).
- **`DisciplineStore`** — in-memory, данные не переживают перезапуск.
- **Агрегации** `countByDifficulty` / `getWithMinimalPointGreaterThan` в
  `labwork-service` загружают весь набор (`findAll`) — приемлемо для учебной
  задачи, не масштабируется на большие коллекции.
- **`labwork-service`** всё ещё наследует `SpringBootServletInitializer`
  (артефакт ЛР2); для запуска как jar это не мешает.
