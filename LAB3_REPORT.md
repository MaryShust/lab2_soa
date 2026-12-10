# Лабораторная работа №3 (СОА) — микросервисная архитектура на Spring Cloud

В репозитории реализована **одна** микросервисная система на Spring Boot 2.3 /
Spring Cloud Hoxton с **настоящими Netflix Ribbon и Zuul**. Полное описание
проекта, архитектуры и технологий — в `REPORT.md`. Здесь — специфика ЛР №3.

Система сохраняет **полную совместимость с API** из ЛР №2
(`src/docs/openapi.yaml`): те же пути, параметры, коды ответов и формат JSON.

---

## 1. Архитектура

```
                        HTTPS (self-signed)
  ┌──────────┐   ─────────────────────────────►  ┌───────────────────────────┐
  │  client  │                                   │  zuul-proxy (API Gateway) │
  │ :8082    │                                   │  HTTPS :8443              │
  └──────────┘                                   └─────────────┬─────────────┘
                         ┌─────────────────────────────────────┼────────────────────┐
                         │ /labworks/**                        │ /bars/**           │
                         ▼ (serviceId → Eureka + Ribbon)       ▼ (url → HAProxy)    │
                ┌──────────────────┐             ┌──────────────────────┐           │
                │ labwork-service  │             │ HAProxy :8080        │           │
                │ «вызываемый» :8081│            │ roundrobin           │           │
                └────────┬─────────┘             └───────┬───────┬──────┘           │
                         │                     ┌─────────▼──┐ ┌──▼─────────┐         │
                         │                     │bars-svc-1  │ │bars-svc-2  │         │
                         │                     │ :8090      │ │ :8091      │         │
                         │                     └─────┬──────┘ └────┬───────┘         │
                         │     Ribbon (Eureka)       │             │                 │
                         └───────────────────────────┴─────────────┘◄────────────────┘
                                                     │
                              ┌──────────────────────┴───────────────────────┐
                    ┌─────────▼─────────┐                       ┌────────────▼──────────┐
                    │  eureka-server    │                       │  config-server        │
                    │  Discovery :8761  │                       │  (native) :8888       │
                    └───────────────────┘                       └───────────────────────┘
```

---

## 2. Модули

| Модуль | Роль | Технологии | Порт |
|--------|------|-----------|------|
| `config-server` | Config Service | Spring Cloud Config Server (native) | 8888 |
| `eureka-server` | Service Discovery | Eureka Server | 8761 |
| `zuul-proxy` | API Gateway | **Netflix Zuul** (`@EnableZuulProxy`) + Ribbon + Eureka + TLS | 8443 (HTTPS) |
| `labwork-service` | «Вызываемый» | Spring MVC + JPA (`javax.*`) + Config + Eureka + **Ribbon** | 8081 |
| `bars-service` | «Вызывающий» | Spring Boot MVC + Config + Eureka + **Ribbon** | 8090 / 8091 |
| `client` | Веб-клиент | Spring Boot 2.3 + Thymeleaf | 8082 |

---

## 3. Выполнение изменений по заданию ЛР №3

### 3.1. Изменения в «вызываемом» сервисе (`labwork-service`)

- Сервис работает на платформе **Spring Cloud**: добавлены
  `spring-cloud-starter-config`, `spring-cloud-starter-netflix-eureka-client`,
  `spring-cloud-starter-netflix-ribbon`, Actuator.
- Используются основные компоненты Spring Cloud:
  - **Config Service** — конфиг из `config-server` (`bootstrap.yml`);
  - **Service Discovery** — регистрация в **Eureka**;
  - **Load Balancer** — **Ribbon** (клиентская балансировка).
- REST-контроллер, DTO, JPA, фильтрация/сортировка/пагинация не менялись —
  API сохранён.

### 3.2. Изменения в «вызывающем» сервисе (`bars-service`)

- Окружение сконфигурировано под **Spring Boot** (Spring MVC вместо JAX-RS);
  пути сохранены:
  - `POST /bars/discipline/{discipline-id}/labwork/{labwork-id}/add`;
  - `POST /bars/labwork/{labwork-id}/difficulty/increase?steps-count=N`.
- `LabWorkClient` использует **`@LoadBalanced RestTemplate`** и обращается к
  `http://labwork-service/...` (имя из Eureka, балансировка Ribbon).
- Запускается **два экземпляра** (`:8090`, `:8091`); нагрузка между ними
  балансируется **HAProxy** (round-robin, health-check `/bars/actuator/health`).
- Ошибки апстрима маппятся в тот же JSON `{status, message}` через
  `@RestControllerAdvice`.

### 3.3. Прочие изменения

- `client` обращается **только к шлюзу**:
  `services.gateway.url=https://localhost:8443`.
- Добавлены `config-server`, `eureka-server`, `zuul-proxy`.
- Добавлены `Dockerfile` (multi-stage), `docker-compose.yml`,
  `deploy/haproxy/haproxy.cfg`.

---

## 4. Конфигурация Zuul (реальная)

`zuul-proxy/src/main/resources/application.yml`:

```yaml
zuul:
  ignored-services: '*'
  strip-prefix: false            # сохраняем пути API (/labworks/..., /bars/...)
  routes:
    labwork:
      path: /labworks/**
      serviceId: labwork-service # Ribbon + Eureka
      stripPrefix: false
    bars:
      path: /bars/**
      url: ${BARS_ROUTE_URI:http://localhost:8080} # HAProxy -> bars1/bars2
      stripPrefix: false
ribbon:
  eager-load:
    enabled: true
    clients: labwork-service     # прогрев Ribbon на старте
hystrix:
  command:
    default:
      execution:
        isolation:
          thread:
            timeoutInMilliseconds: 15000
```

`strip-prefix: false` критично: по умолчанию Zuul срезает префикс маршрута,
и `/labworks/1` уходил бы в `/1`. Отключение сохраняет совместимость с API ЛР №2.

---

## 5. Запуск и проверка

```bash
docker compose -p lab3 up -d --build
```

| Что | Адрес |
|-----|-------|
| Веб-клиент | http://localhost:18082 |
| Zuul Proxy (HTTPS, self-signed) | https://localhost:18443 |
| Eureka | http://localhost:18761 |
| Config Server | http://localhost:18888 |
| HAProxy stats | http://localhost:18405/stats |

Остановка: `docker compose -p lab3 down`.

Сценарии проверки — см. `REPORT.md`, раздел «Проверка работоспособности»
(создание/список/операции bars/ошибки валидации/реестр Eureka).

---

## 6. Соответствие требованиям ЛР №3

| Требование | Реализация |
|------------|-----------|
| «Вызываемый» сервис на Spring Cloud | `labwork-service` + Config/Eureka/Ribbon |
| Config Service | `config-server` (native) |
| Service Discovery = Eureka | `eureka-server` |
| Load Balancer = Ribbon | **Netflix Ribbon** (`@LoadBalanced RestTemplate`) |
| API Gateway = Zuul | **Netflix Zuul Proxy** (`@EnableZuulProxy`) |
| Все запросы через Gateway | `client` → `zuul-proxy` |
| «Вызывающий» сервис на Spring Boot | `bars-service` (Boot MVC) |
| Второй экземпляр + HAProxy | bars1 :8090, bars2 :8091 + HAProxy |
| Совместимость API с ЛР №2 | сохранена (`openapi.yaml`) |

---

## 7. Версии и совместимость

Задание буквально требует Ribbon и Zuul. Оба компонента официально удалены из
современного Spring Cloud и несовместимы с Spring Boot 3 / Java 17 / `jakarta.*`.
Поэтому проект собран на последнем совместимом стеке:

| Компонент | Версия |
|---|---|
| Java | 11 |
| Spring Boot | 2.3.12.RELEASE |
| Spring Cloud | Hoxton.SR12 |
| Пакеты JPA | `javax.persistence` |
| Config Client | `bootstrap.yml` + `spring.cloud.config.uri` |

Это позволяет использовать **настоящие** Ribbon и Zuul (не замены).
