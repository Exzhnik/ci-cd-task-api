# Task API — CI/CD pipeline

Небольшой Java-сервис для демонстрации полного CI/CD-процесса: проверки безопасности, тесты, сборка и публикация Docker-образа, идемпотентный деплой через Ansible на удалённый Linux-сервер.

## Стек

- Java 21, Spring Boot 4.1, Maven Wrapper
- REST API для задач, in-memory хранилище
- JUnit 5, RestTestClient, bash E2E через API
- Docker, multistage build
- GitHub Actions, GHCR
- Ansible + `community.docker`

## API

| Метод | Путь | Назначение |
|---|---|---|
| `GET` | `/api/tasks` | Список задач |
| `POST` | `/api/tasks` | Создать задачу, body: `{"title":"..."}` |
| `GET` | `/api/tasks/{id}` | Получить задачу |
| `PATCH` | `/api/tasks/{id}` | Изменить статус, body: `{"completed":true}` |
| `DELETE` | `/api/tasks/{id}` | Удалить задачу |
| `GET` | `/actuator/health` | Health check |

## Локальный запуск

```bash
./mvnw verify
./mvnw spring-boot:run
```

Проверка API:

```bash
curl -sS http://localhost:8080/actuator/health
curl -sS -X POST http://localhost:8080/api/tasks \
  -H 'Content-Type: application/json' \
  -d '{"title":"Проверить pipeline"}'
curl -sS http://localhost:8080/api/tasks
```

E2E-сценарий против запущенного приложения:

```bash
./tests/e2e.sh http://localhost:8080
```

## Docker

```bash
docker build -t task-api:local .
docker run --rm -p 8080:8080 task-api:local
./tests/e2e.sh http://localhost:8080
```

Dockerfile использует multistage build: Maven и JDK остаются в builder-стадии, в финальный образ попадает только JRE и собранный jar. Приложение запускается от непривилегированного пользователя, порт — `8080`.

## Pipeline

Workflow: `.github/workflows/ci-cd.yml`.

| Событие | Что происходит |
|---|---|
| `pull_request` → `main` | Секреты, SAST, SCA, unit/integration тесты, сборка образа и E2E. Публикации и деплоя нет. |
| `push` → `main` | То же плюс публикация в GHCR, Ansible-деплой, повторный запуск Ansible с проверкой `changed=0`, smoke-тест развёрнутого приложения. |
| `workflow_dispatch` | Ручной запуск проверок и сборки; публикация и деплой выполняются только для push в `main`. |

Порядок jobs выбран по жизненному циклу приложения:

1. `secret-scanning`, `sast`, `sca`, `test` идут параллельно.
2. `build` стартует только после успеха всех проверок: собирает образ, запускает его и прогоняет E2E, затем сканирует runtime-образ и публикует его.
3. `deploy` стартует после публикации, разворачивает именно тег `sha-<short>` и проверяет приложение снаружи.

### Теги образа

- `sha-<short>` — неизменяемый тег для деплоя;
- `v1.0.<run_number>` — читаемая версия сборки.

`latest` не используется как единственный идентификатор версии.

### Отчёты

В artifacts публикуются:

- `gitleaks-report` — SARIF;
- `semgrep-report` — SARIF;
- `trivy-fs-report` — SARIF и таблица по зависимостям;
- `test-reports` — Surefire/Failsafe XML;
- `e2e-and-image-scan-reports` — лог E2E, лог контейнера и Trivy по runtime-образу;
- `deployment-evidence` — оба прогона Ansible и E2E-отчёт после деплоя.

## Ansible и сервер

Требования к удалённому серверу:

- Linux с Docker Engine;
- SSH-доступ по ключу;
- Python 3 и Docker SDK для Python (`python3-docker`);
- пользователь, который может запускать `docker` (например, состоит в группе `docker`);
- открытый порт приложения (по умолчанию `8080`).

Playbook: `ansible/deploy.yml`. Он:

- проверяет Docker и Python SDK;
- при необходимости логинится в registry (для публичного образа логин пропускается);
- идемпотентно тянет образ и управляет контейнером `task-api`;
- ждёт `UP` от `/actuator/health`;
- при повторном запуске не пересоздаёт контейнер, если образ и конфигурация не менялись.

`ansible/inventory.example.ini` содержит только placeholders. Реальный inventory генерируется в runner из GitHub Secrets и не коммитится.

### GitHub Secrets

Добавьте в репозиторий:

| Secret | Назначение |
|---|---|
| `SERVER_HOST` | IP или hostname сервера |
| `SERVER_USER` | SSH-пользователь |
| `SSH_PRIVATE_KEY` | приватный SSH-ключ |
| `SSH_KNOWN_HOSTS` | заранее полученный `known_hosts` для сервера |

Опционально можно задать repository variable `APP_PORT` (по умолчанию `8080`).

Деплой включается repository variable `DEPLOY_ENABLED=true` после того, как добавлены secrets и сервер подготовлен. Пока переменная не задана, push в `main` выполняет все проверки, сборку и E2E, но не пытается подключиться к серверу.

`SSH_KNOWN_HOSTS` лучше получить заранее, а не отключать проверку host key:

```bash
ssh-keyscan -H <SERVER_HOST> > known_hosts
gh secret set SSH_KNOWN_HOSTS < known_hosts
```

Публикация в GHCR выполняется автоматическим `GITHUB_TOKEN`; отдельный registry-токен в репозитории не хранится. Если пакет GHCR приватный, серверу понадобится отдельный pull-токен — в текущей конфигурации предполагается публичный пакет.

## Идемпотентность

В job `deploy` playbook запускается дважды. Второй запуск должен завершиться с `changed=0`; workflow проверяет это регулярным выражением и падает, если Ansible вносит лишние изменения.

## Ограничения демо-приложения

Хранилище in-memory: данные сбрасываются при перезапуске контейнера. Это осознанный выбор, чтобы не добавлять БД, миграции и внешнюю зависимость в учебный проект. Интеграционный тест веб-слоя при этом присутствует; отдельный integration-тест с БД не требуется, потому что внешней зависимости нет.

## Структура

```text
.github/workflows/ci-cd.yml   # pipeline
ansible/                      # playbook, inventory-шаблон, collection requirements
src/main/java/                # приложение
src/test/java/                # unit + integration тесты
tests/e2e.sh                  # E2E через API
Dockerfile                    # multistage build
docs/                         # отчёт и скриншоты
```

## Результаты

- Успешный запуск: [Actions run #47875936510](https://github.com/Exzhnik/ci-cd-task-api/actions/runs/47875936510)
- Образ: `ghcr.io/exzhnik/ci-cd-task-api:sha-2d8c368` (`v1.0.4`), digest `sha256:d9446def85e8c734d112b28b2f8179c10f856fd195ad22552942762e003ec037`
- Проверки: Gitleaks 0, Semgrep 0, Trivy fs 0 HIGH/CRITICAL, Trivy image 0
- Тесты: 7 unit + 3 integration, E2E 8/8 против образа и 8/8 после деплоя
- Ansible: первый запуск `changed=2`, второй `changed=0`, `failed=0`
- PDF-отчёт: [docs/report.pdf](docs/report.pdf)
