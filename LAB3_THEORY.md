# Теория к лабораторной работе №3 (СОА): микросервисная архитектура и Spring Cloud

Документ объясняет **все понятия**, которые нужны, чтобы понимать и защитить
лабораторную работу №3. Материал идёт «сверху вниз»: от общей идеи микросервисов
к конкретным компонентам (Config, Eureka, Ribbon, Zuul/Gateway, HAProxy) и к тому,
как они собраны в этом проекте.

---

## Содержание

1. [Монолит, SOA и микросервисы](#1-монолит-soa-и-микросервисы)
2. [Проблемы микросервисов и паттерны их решения](#2-проблемы-микросервисов-и-паттерны-их-решения)
3. [Spring Cloud — что это и из чего состоит](#3-spring-cloud--что-это-и-из-чего-состоит)
4. [Config Service (Spring Cloud Config)](#4-config-service-spring-cloud-config)
5. [Service Discovery и Eureka](#5-service-discovery-и-eureka)
6. [Балансировка нагрузки: Ribbon и Spring Cloud LoadBalancer](#6-балансировка-нагрузки-ribbon-и-spring-cloud-loadbalancer)
7. [API Gateway: паттерн, Zuul и Spring Cloud Gateway](#7-api-gateway-паттерн-zuul-и-spring-cloud-gateway)
8. [HAProxy — внешний балансировщик](#8-haproxy--внешний-балансировщик)
9. [HTTPS и самоподписанный сертификат](#9-https-и-самоподписанный-сертификат)
10. [Как всё связано в этой лабораторной](#10-как-всё-связано-в-этой-лабораторной)
11. [Ключевые конфигурации и их смысл](#11-ключевые-конфигурации-и-их-смысл)
12. [Версии и совместимость: почему выбран стек Boot 2.3 / Hoxton](#12-версии-и-совместимость-почему-выбран-стек-boot-23--hoxton)
13. [Вопросы на защите и короткие ответы](#13-вопросы-на-защите-и-короткие-ответы)
14. [Глоссарий](#14-глоссарий)

---

## 1. Монолит, SOA и микросервисы

**Монолит** — приложение собрано в один артефакт (один WAR/JAR), все функции
внутри одного процесса, общая база данных. Плюсы: просто разрабатывать и
разворачивать на старте. Минусы: любое изменение требует пересборки/перезапуска
всего приложения; масштабируется только целиком; одна ошибка может «уронить» всё;
разные команды мешают друг другу в одном коде.

**SOA (Service-Oriented Architecture)** — подход, где функциональность разбита
на **сервисы** с чёткими контрактами (например, через WSDL/SOAP или REST).
Сервисы — крупные, часто общаются через «тяжёлую» интеграционную шину (ESB).

**Микросервисная архитектура** — «мелкая» разновидность SOA:

* приложение разбито на **небольшие независимо разворачиваемые сервисы**;
* каждый сервис отвечает за свою бизнес-функцию и **свою БД** (database per service);
* сервисы общаются по сети (обычно HTTP/REST, JSON);
* каждый сервис можно **масштабировать отдельно** (запустить несколько экземпляров);
* технологии в каждом сервисе могут отличаться.

Ключевое отличие ЛР №3 от ЛР №2: там были просто «два веб-сервиса», а здесь
сервисы должны работать как **полноценная микросервисная система**: находить друг
друга (discovery), балансировать нагрузку, получать общую конфигурацию и иметь
единую точку входа (gateway).

---

## 2. Проблемы микросервисов и паттерны их решения

Как только приложение распадается на много сетевых сервисов, возникают новые
проблемы. Именно их и решают компоненты Spring Cloud, требуемые в задании:

| Проблема | Суть | Паттерн/компонент в лабе |
|----------|------|--------------------------|
| **Конфигурация** | У каждого сервиса своя конфигурация; менять её в 10 местах — больно | **Config Service** (централизованная конфигурация) |
| **Обнаружение сервисов** | Откуда сервис A знает адрес/порт сервиса B? Экземпляры меняются | **Service Discovery** (Eureka) |
| **Балансировка** | Экземпляров сервиса несколько — какому отправить запрос? | **Ribbon / Spring Cloud LoadBalancer** (клиентская), **HAProxy** (серверная) |
| **Единая точка входа** | Клиенту неудобно знать адреса всех сервисов, нужны общие вещи (auth, TLS, маршрутизация) | **API Gateway** (Zuul / Spring Cloud Gateway) |
| **Устойчивость** | Один сервис упал — не должен утянуть остальные | таймауты, retry, circuit breaker (Hystrix в legacy) |
| **Безопасность транспорта** | Трафик не должен ходить открытым | **HTTPS + самоподписанный сертификат** |

---

## 3. Spring Cloud — что это и из чего состоит

**Spring Cloud** — набор библиотек поверх Spring Boot, реализующих типовые
паттерны распределённых систем. Он не «один сервис», а «строительные блоки»:

* **Spring Cloud Config** — сервер и клиент конфигурации.
* **Spring Cloud Netflix** (исторический набор): **Eureka** (discovery),
  **Ribbon** (балансировщик), **Zuul** (gateway), **Hystrix** (circuit breaker).
* **Spring Cloud Gateway** — современный gateway.
* **Spring Cloud LoadBalancer** — современная замена Ribbon.
* **Spring Cloud OpenFeign** — декларативный HTTP-клиент.

Spring Cloud использует **BOM** (Bill of Materials): версии всех компонентов
подобраны совместимо. Поэтому в `pom.xml` импортируют `spring-cloud-dependencies`
с одной версией, а не указывают версию каждой библиотеки.

Термины, которые встретятся:

* **Service** (сервис/приложение) — отдельно запускаемый процесс (Spring Boot).
* **Instance** (экземпляр) — запущенный процесс сервиса. Один сервис = N экземпляров.
* **Registry** (реестр) — база «кто где запущен» (у Eureka).
* **Client-side load balancing** — балансировка выполняется **на клиенте**
  (клиент сам выбирает экземпляр из списка, полученного от discovery).
* **Server-side load balancing** — балансировка выполняется **на отдельном
  прокси/балансировщике** (например, HAProxy): клиент ничего не знает о списке.

---

## 4. Config Service (Spring Cloud Config)

### Идея

Один сервер хранит конфигурацию всех сервисов. Каждый сервис при старте
спрашивает у него: «дай мои настройки». Меняется конфиг в одном месте — меняется
у всех (после перезапуска или refresh).

### Как устроено

* **Config Server** — отдельное приложение с `@EnableConfigServer`.
* **Config Client** — зависимость `spring-cloud-starter-config` в каждом сервисе.
* Конфигурация хранится в **backend**: `native` (файлы в classpath/на диске),
  `git`, `vault` и др. В лабе — `native`.
* Сервер отдаёт конфиг по HTTP: `GET /{application}/{profile}`.
  Например `http://config-server:8888/labwork-service/default` вернёт
  `labwork-service.yml` + общий `application.yml`.
* Именование файлов: `application.yml` (общее для всех),
  `<spring.application.name>.yml` (для конкретного сервиса),
  `<name>-<profile>.yml` (для профиля).

### Что важно знать

* Клиент идентифицируется по `spring.application.name` и активному профилю.
* Порядок приоритетов: локальные `application.*` обычно перекрывают remote,
  но remote может переопределять локальные значения (зависит от настроек).
* **Bootstrap**: в старых версиях Spring Cloud конфиг подтягивался на этапе
  `bootstrap` (файл `bootstrap.yml`, property `spring.cloud.config.uri`).
  В новых (Boot 2.4+) bootstrap по умолчанию выключен, вместо него —
  `spring.config.import: optional:configserver:...`.

### В лабе

* Используется `bootstrap.yml` + `spring.cloud.config.uri` (Boot 2.3, где
  bootstrap включён по умолчанию).
* В репозитории `config-server/src/main/resources/config/` лежат
  `application.yml`, `labwork-service.yml`, `bars-service.yml`, конфиг шлюза.

---

## 5. Service Discovery и Eureka

### Зачем

В облаке/контейнерах IP и порты экземпляров постоянно меняются (перезапуск,
масштабирование). Жёстко прописывать адреса нельзя. Нужен **реестр**, где сервисы
регистрируются, а клиенты находят нужные экземпляры по **логическому имени**.

### Eureka — принцип работы

Eureka — от Netflix, реализация паттерна «service registry + client discovery».

1. **Регистрация (registration).** При старте экземпляр отправляет в Eureka
   `POST` с именем (`spring.application.name`), IP, портом, статусом `UP`.
2. **Heartbeat (продление аренды, lease renewal).** Каждые ~30 секунд экземпляр
   шлёт «я жив». Если heartbeats нет дольше `leaseExpirationDuration` (~90 сек),
   Eureka удаляет экземпляр из реестра.
3. **Fetch registry (получение реестра).** Клиенты периодически забирают список
   экземпляров (`registryFetchIntervalSeconds`, по умолчанию 30 сек). Поэтому
   после старта нового экземпляра клиенту нужно немного времени, чтобы его увидеть.
4. **Self-preservation (самосохранение).** Если Eureka долго не получает
   heartbeats от многих сервисов (подозрение на сетевую проблему), она перестаёт
   удалять экземпляры, чтобы не «обнулить» реестр из-за временного сбоя. В лабе
   отключено (`enable-self-preservation: false`) для предсказуемости в Docker.
5. **Eureka Server** — отдельное приложение с `@EnableEurekaServer`.
   **Eureka Client** — зависимость `spring-cloud-starter-netflix-eureka-client`;
   сам сервис регистрируется и получает реестр.

### CAP-теорема и «AP»

Eureka — **AP-система** (по CAP): в условиях сетевого разделения она
предпочитает **доступность** и **устойчивость к разделению**, допуская
**временную несогласованность** реестра (клиент может какое-то время видеть
устаревшие данные). Это осознанный компромисс: лучше отдать запрос по чуть
устаревшему адресу, чем вообще не отвечать.

### Сервер vs клиент

* `@EnableEurekaServer` — поднимает реестр (в лабе это отдельный модуль
  `eureka-server`, порт 8761, сам себя не регистрирует:
  `register-with-eureka=false`, `fetch-registry=false`).
* `@EnableDiscoveryClient` (или просто наличие клиента) — сервис регистрируется
  и умеет спрашивать реестр. В новых версиях Spring Cloud аннотация не обязательна.

### В лабе

В реестре Eureka видны `LABWORK-SERVICE` (1 экземпляр), `BARS-SERVICE`
(2 экземпляра), `ZUUL-PROXY`. Проверить можно так:
`GET http://localhost:8761/eureka/apps` (заголовок `Accept: application/json`).

---

## 6. Балансировка нагрузки: Ribbon и Spring Cloud LoadBalancer

### Два подхода

* **Серверная балансировка** — есть прокси (HAProxy/nginx), который сам
  распределяет запросы между экземплярами. Клиент знает только адрес прокси.
* **Клиентская балансировка** — клиент получает от discovery список экземпляров
  и **сам выбирает**, куда отправить запрос. Это Ribbon / LoadBalancer.

### Ribbon (Netflix)

* Клиентский балансировщик. Работает в связке с Eureka: получает список
  экземпляров сервиса, кэширует его, обновляет.
* **Правила (IRule)** — алгоритмы выбора:
  * `RoundRobinRule` — по кругу (по умолчанию);
  * `RandomRule` — случайно;
  * `AvailabilityFilteringRule` — обходит «нездоровые» экземпляры;
  * `WeightedResponseTimeRule` — по времени отклика и др.
* **@LoadBalanced RestTemplate** — «магия» Ribbon: вы пишете
  `http://labwork-service/labworks/1`, а Ribbon подменяет `labwork-service`
  на реальный `IP:port` выбранного экземпляра.
* **Eager-load** — прогрев балансировщика при старте, чтобы первый запрос не
  тратил время на инициализацию (иначе первый вызов может «словить» таймаут).
* **Hystrix** (соседний компонент) ограничивает время выполнения вызова;
  в legacy первый вызов мог упасть в `504`, пока Ribbon не прогрет — поэтому
  увеличен таймаут и включён eager-load.

### Spring Cloud LoadBalancer (современная замена Ribbon)

* Тот же принцип (клиентская балансировка по данным discovery), но новый код.
* `@LoadBalanced` остаётся, `RestTemplate`/`WebClient` получают
  `ReactorLoadBalancerExchangeFilterFunction`.
* Стратегии: round-robin и настраиваемые кастомные.
* Ribbon в современных Spring Cloud **удалён**.

### HAProxy — это серверная балансировка (см. раздел 8)

Важно не путать: **в задании** балансировка экземпляров «вызывающего» сервиса
делается **HAProxy** (серверная), а внутри `bars-service` вызов
`labwork-service` балансируется **Ribbon** (клиентская). Два разных места,
два разных механизма — так и требуется.

---

## 7. API Gateway: паттерн, Zuul и Spring Cloud Gateway

### Паттерн API Gateway

Единая точка входа для клиентов. Клиент знает **один** адрес шлюза, а шлюз
маршрутизирует запросы к нужным сервисам. Шлюз берёт на себя «сквозные» задачи
(cross-cutting concerns):

* маршрутизация по путям (`/labworks/**` → labwork, `/bars/**` → bars);
* TLS/HTTPS, единая точка завершения шифрования;
* аутентификация/авторизация, rate limiting;
* логирование, метрики, CORS;
* балансировка к сервисам через discovery.

Плюс: клиент развязан с внутренней топологией; внутренние адреса скрыты.

### Zuul (Netflix Zuul 1)

* Servlet-based gateway (`@EnableZuulProxy`), работает поверх Spring MVC.
* Маршруты задаются свойствами:

  ```yaml
  zuul:
    routes:
      labwork:
        path: /labworks/**
        serviceId: labwork-service   # уйдёт в Eureka + Ribbon
        stripPrefix: false
      bars:
        path: /bars/**
        url: http://haproxy:8080     # прямой URL
        stripPrefix: false
  ```

* `serviceId` — маршрут через **discovery + Ribbon** (`lb://`-эквивалент).
  `url` — прямой адрес (без discovery).
* **`stripPrefix`** — по умолчанию **true**: Zuul срезает префикс маршрута.
  Тогда `/labworks/1` ушёл бы в `/1` (ошибка!). В лабе отключено (`false`),
  чтобы сохранить пути API ЛР №2. Это важный подводный камень.
* **Фильтры Zuul** (`ZuulFilter`): `pre` (до маршрутизации), `route`,
  `post`, `error` — точки расширения для логирования/auth.

### Spring Cloud Gateway (современный gateway)

* Reactive (Project Reactor, Netty), не Servlet. Быстрее и «легче», чем Zuul 1.
* Маршруты = **predicates** (условие, когда срабатывает) + **filters**
  (что сделать с запросом) + **uri** (куда отправить).

  ```yaml
  spring:
    cloud:
      gateway:
        routes:
          - id: labwork-route
            uri: lb://labwork-service   # lb:// = discovery + LoadBalancer
            predicates:
              - Path=/labworks/**
          - id: bars-route
            uri: http://haproxy:8080
            predicates:
              - Path=/bars/**
  ```

* `lb://имя` — «load-balanced»: берёт экземпляры из Eureka и балансирует
  через Spring Cloud LoadBalancer.
* Gateway строится на WebFlux, поэтому нельзя добавлять `spring-boot-starter-web`
  (Servlet) — это конфликт.

---

## 8. HAProxy — внешний балансировщик

**HAProxy** — высокопроизводительный TCP/HTTP балансировщик и прокси.
В задании нужен, чтобы **балансировать два экземпляра** «вызывающего» сервиса
(`bars-service` на :8090 и :8091).

### Основные понятия конфигурации

* **frontend** — «лицевая» часть: слушает порт (`bind *:8080`) и принимает
  соединения.
* **backend** — набор серверов, между которыми распределяется нагрузка.
* **`balance roundrobin`** — алгоритм: по кругу (можно `leastconn` — на сервер
  с меньшим числом соединений).
* **`server bars1 bars-service-1:8090 check ...`** — описание сервера и
  **health-check**: HAProxy периодически проверяет
  `GET /bars/actuator/health` и исключает упавшие инстансы из ротации
  (`fall`/`rise` — сколько провалов/успехов нужно для смены статуса).
* HAProxy **не знает про Eureka** — он просто балансирует заранее известные
  адреса. Это серверная балансировка, независимая от клиентской.

### Как это выглядит в лабе

```
frontend bars_frontend :8080  ──►  backend bars_backend
                                     ├─ bars-service-1:8090
                                     └─ bars-service-2:8091
```

Gateway идёт на `http://haproxy:8080`, а HAProxy — на два экземпляра.
В логах видно чередование `bars1`/`bars2` — это round-robin.

---

## 9. HTTPS и самоподписанный сертификат

* **TLS** шифрует транспорт; **HTTPS** — это HTTP поверх TLS.
* **Сертификат** подтверждает подлинность сервера и содержит имя (CN/SAN).
  Выдан удостоверяющим центром (CA) или **самоподписан** (self-signed).
* **Самоподписанный** сертификат не признан доверенным CA — клиент по умолчанию
  выдаст ошибку. Варианты решения:
  * добавить сертификат в **truststore** клиента;
  * (в учебной лабе) настроить клиент «доверять всем» — insecure TrustManager.
* **Keystore** (например `keystore.p12`, формат PKCS12) — хранилище
  приватного ключа + сертификата **сервера**. Прописывается в Spring Boot:

  ```yaml
  server:
    port: 8443
    ssl:
      enabled: true
      key-store: classpath:keystore.p12
      key-store-password: changeit
      key-store-type: PKCS12
      key-alias: zuul
  ```

* **SAN (Subject Alternative Name)** — список имён, для которых валиден
  сертификат (например `DNS:localhost`, `DNS:zuul-proxy`, `IP:127.0.0.1`).
  Если клиент обращается к `https://zuul-proxy:8443`, а в SAN этого имени нет —
  будет ошибка `No subject alternative DNS name matching ...`. Поэтому
  сертификат в лабе выпущен с нужными SAN.
* В ЛР №2/№3 доступ снаружи — только по HTTPS; открытый HTTP к API запрещён.
  Java-клиенты (`LabWorkClient`, `GatewayService`) используют `SSLContext`
  с доверием самоподписанному сертификату.

---

## 10. Как всё связано в этой лабораторной

Архитектура:

```
client ──HTTPS──► API Gateway (Gateway / Zuul)
                    ├── /labworks/** ──► Eureka + (Ribbon/LC) ──► labwork-service
                    └── /bars/**     ──► HAProxy ──► bars-service-1 / bars-service-2
                                                        └──(Ribbon/LC)──► labwork-service

                Config Server  ──раздаёт конфиги──► всем сервисам
                Eureka Server  ──реестр────────────► все сервисы
```

### Поток 1: список объектов с фильтром/сортировкой/пагинацией

```
GET https://gateway:8443/labworks?sort=name:asc&filter=difficulty:eq:INSANE&page=1&size=10
  → Gateway (маршрут /labworks/**)
  → через discovery берёт экземпляр labwork-service (балансировка)
  → labwork-service: JPA Criteria (predicates + orders + limit/offset)
  → JSON-массив → клиенту
```

### Поток 2: операция «вызывающего» сервиса

```
POST https://gateway:8443/bars/labwork/1/difficulty/increase?steps-count=1
  → Gateway (маршрут /bars/**)
  → HAProxy (round-robin) → один из экземпляров bars-service
  → bars-service: LabWorkClient.getById(1)  ──Ribbon→ labwork-service
  → повышает difficulty (NORMAL→INSANE→TERRIBLE)
  → LabWorkClient.update(...)                ──Ribbon→ labwork-service
  → обновлённый JSON → клиенту
```

### Поток 3: старт сервиса

```
Spring Boot стартует
  → Config Client идёт в Config Server за конфигом (по spring.application.name)
  → Eureka Client регистрируется в Eureka (имя, ip, порт, статус UP)
  → начинает слать heartbeats
  → другие сервисы/шлюз подтягивают реестр и видят этот экземпляр
```

### Кто за что отвечает (сводка)

| Компонент | Ответственность | Тип |
|-----------|-----------------|-----|
| Config Server | централизованная конфигурация | инфраструктура |
| Eureka | реестр экземпляров (кто где) | инфраструктура |
| API Gateway | единая точка входа, маршрутизация, TLS | edge |
| Ribbon/LoadBalancer | клиентская балансировка между экземплярами | внутри сервисов |
| HAProxy | серверная балансировка экземпляров bars | edge/внутри |
| labwork-service | «вызываемый», источник данных | бизнес-сервис |
| bars-service | «вызывающий», операции поверх labwork | бизнес-сервис |
| client | веб-интерфейс (человеко-читаемый вид) | клиент |

---

## 11. Ключевые конфигурации и их смысл

### Регистрация в Eureka (любой сервис)

```yaml
eureka:
  client:
    service-url:
      defaultZone: http://eureka-server:8761/eureka/
  instance:
    prefer-ip-address: true          # регистрировать IP, а не hostname
```

### Config Client

```yaml
# Boot 2.3 — bootstrap.yml (используется в лабе)
spring:
  cloud:
    config:
      uri: http://config-server:8888
      fail-fast: false
```

### @LoadBalanced (клиентская балансировка)

```java
@Bean
@LoadBalanced
RestTemplate restTemplate() { return new RestTemplate(); }

restTemplate.getForObject("http://labwork-service/labworks/1", LabWork.class);
//                              ^^^^^^^^^^^^^^^ логическое имя из Eureka
```

### Маршруты Gateway / Zuul

См. раздел 7. Главное: `lb://service-id` (Gateway) и `serviceId` (Zuul) —
через discovery; `url` — прямой адрес; `stripPrefix: false` — сохранить пути.

### HAProxy

См. раздел 8: `frontend` (порт) → `backend` (`balance roundrobin`, `server ... check`).

### Actuator (health-check)

```yaml
management.endpoints.web.exposure.include: health,info
```

`/actuator/health` — используется HAProxy для проверки живости экземпляра.

---

## 12. Версии и совместимость: почему выбран стек Boot 2.3 / Hoxton

В задании буквально требуются **Ribbon** и **Zuul**. Историческая правда:

* Netflix Ribbon — в режиме поддержки с 2018, **выведен** из Spring Cloud
  (релиз `2020.0`, кодовое имя Ilford).
* Netflix Zuul 1 — тоже **выведен**, вместо него официально рекомендуется
  **Spring Cloud Gateway** (реактивный, на WebFlux).
* Spring Boot 3.x требует **Java 17** и **Jakarta EE 9+** (`jakarta.*`
  вместо `javax.*`). Ribbon/Zuul совместимы только со «старым» стеком
  (Boot 2.x / Java 8–11 / `javax.*`).

Поскольку задание требует **настоящие** Ribbon и Zuul, проект собран на
последнем совместимом стеке:

| Компонент | Версия / выбор |
|---|---|
| Spring Boot | 2.3.12.RELEASE |
| Spring Cloud | Hoxton.SR12 |
| Java | 11 |
| Балансировщик | **Netflix Ribbon** (`@LoadBalanced RestTemplate`) |
| Gateway | **Netflix Zuul Proxy** (`@EnableZuulProxy`) |
| Пакеты JPA | `javax.persistence` |
| Config Client | `bootstrap.yml` + `spring.cloud.config.uri` |

Теоретические разделы про **Spring Cloud Gateway** и **Spring Cloud
LoadBalancer** оставлены как учебный материал (что пришло на смену Ribbon/Zuul),
но в самом проекте используются именно Ribbon и Zuul.

---

## 13. Вопросы на защите и короткие ответы

**Что такое микросервисная архитектура?**
Разбиение приложения на небольшие независимо разворачиваемые сервисы со своими
данными, общающиеся по сети; каждый масштабируется и развивается отдельно.

**Зачем Service Discovery?**
Адреса экземпляров динамичны; реестр (Eureka) позволяет находить их по имени,
не прописывая IP вручную.

**Как Eureka узнаёт, что сервис жив?**
Heartbeat/lease renewal каждые ~30 сек; нет heartbeat дольше ~90 сек — экземпляр
удаляется. Сама Eureka пингует не клиентов, а получает их heartbeats.

**Что такое self-preservation у Eureka?**
Защита от массового удаления экземпляров при подозрении на сетевой сбой.

**Роль Config Service?**
Централизованно хранит и раздаёт конфигурацию; клиент по имени получает свои
настройки.

**Разница клиентской и серверной балансировки?**
Клиентская (Ribbon/LoadBalancer) — клиент выбирает экземпляр из списка discovery.
Серверная (HAProxy) — отдельный прокси распределяет запросы.

**Почему в задании и Ribbon, и HAProxy?**
Ribbon — балансировка вызовов bars→labwork (клиентская). HAProxy — балансировка
двух экземпляров самого bars (серверная). Это разные места.

**Зачем API Gateway?**
Единая точка входа, маршрутизация по путям, TLS, сквозные задачи; клиент не знает
внутреннюю топологию.

**Что делает `stripPrefix: false` в Zuul?**
Запрещает срезать префикс маршрута, иначе `/labworks/1` превратится в `/1`.

**Что такое `lb://` в Spring Cloud Gateway?**
Схема «load-balanced»: адрес берётся из discovery и балансируется LoadBalancer.

**Как обеспечен HTTPS с самоподписанным сертификатом?**
Шлюз настроен с `keystore.p12` (PKCS12) и SAN; клиенты доверяют сертификату
(insecure TrustManager в учебной лабе).

**Почему в проекте выбраны Ribbon и Zuul, если они устарели?**
Их буквально требует задание. Они удалены из современного Spring Cloud и
несовместимы с Boot 3/Java 17/Jakarta, поэтому проект собран на последнем
совместимом стеке — Boot 2.3 / Hoxton / Java 11.

**Как проверяется работоспособность?**
Eureka `GET /eureka/apps` — экземпляры UP; запросы через шлюз возвращают 200/201;
HAProxy-лог показывает чередование bars1/bars2; невалидные данные — 400.

---

## 14. Глоссарий

* **Микросервис** — небольшой независимо разворачиваемый сервис со своей логикой/БД.
* **Discovery / Service Registry** — реестр «кто где запущен».
* **Eureka** — реализация реестра и клиента от Netflix.
* **Config Server/Client** — сервер и клиент централизованной конфигурации.
* **Client-side load balancing** — клиент выбирает экземпляр (Ribbon/LoadBalancer).
* **Server-side load balancing** — прокси выбирает экземпляр (HAProxy).
* **API Gateway** — единая точка входа и маршрутизации (Zuul/Gateway).
* **Ribbon** — Netflix-балансировщик (legacy).
* **Zuul** — Netflix-gateway (legacy).
* **Spring Cloud LoadBalancer** — современная замена Ribbon.
* **Spring Cloud Gateway** — современная замена Zuul 1.
* **Heartbeat / Lease** — периодический сигнал «я жив».
* **Self-preservation** — защита реестра Eureka от массового удаления.
* **Round-robin** — балансировка по кругу.
* **L7 / L4** — балансировка на уровне HTTP / TCP.
* **TLS / HTTPS** — шифрованный транспорт.
* **Keystore / Truststore** — хранилища ключей/сертификатов.
* **SAN** — альтернативные имена в сертификате.
* **Actuator** — модуль Spring Boot с `/health`, `/info`, метриками.
* **@LoadBalanced** — аннотация, включающая клиентскую балансировку для
  `RestTemplate`/`WebClient`.
* **BOM** — управление версиями зависимостей через один импорт.
* **AP (CAP)** — свойство системы оставаться доступной при сетевом разделении
  ценой согласованности (Eureka — AP).
