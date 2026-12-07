# Task API CI/CD

Java 21, Spring Boot 4.1.3, REST API задач, in-memory хранилище. Данные сбрасываются при перезапуске контейнера.

## Запуск

```bash
./mvnw verify
./mvnw spring-boot:run
./tests/e2e.sh http://localhost:8080
```

## API

| Метод | Путь | Назначение |
|---|---|---|
| GET | `/api/tasks` | Список задач |
| POST | `/api/tasks` | Создать задачу, body: `{"title":"..."}` |
| GET | `/api/tasks/{id}` | Получить задачу |
| PATCH | `/api/tasks/{id}` | Изменить статус, body: `{"completed":true}` |
| DELETE | `/api/tasks/{id}` | Удалить задачу |
| GET | `/actuator/health` | Health check |

## Pipeline

Workflow: `.github/workflows/ci-cd.yml`.

- Проверки и тесты: Gitleaks, Semgrep, Trivy, unit/integration.
- Сборка: multi-arch образ `linux/amd64` + `linux/arm64`.
- E2E и Trivy image: отдельный job, проверяются amd64 и arm64.
- IaC: Hadolint для Dockerfile и ansible-lint для playbook.
- Публикация: multi-arch index после E2E, только для push в `main`, с digest.
- Деплой: Ansible по digest после публикации, затем повторный Ansible и smoke-E2E.
- Playbook проверяет архитектуру `x86_64`/`arm64`.
- SCA и Trivy image падают при HIGH/CRITICAL.

Образ: `ghcr.io/exzhnik/ci-cd-task-api:sha-019a4bb`, тег `v1.0.12`, digest `sha256:7e6241ed6d6afdee365975378a4833c590665b3a35c33bf6a34c31713c4b11f8`.

## Запуск на Mac ARM

Образ multi-arch, Docker Desktop на Apple Silicon выберет `linux/arm64`:

```bash
docker pull ghcr.io/exzhnik/ci-cd-task-api:sha-019a4bb
docker run --rm -p 8080:8080 ghcr.io/exzhnik/ci-cd-task-api:sha-019a4bb
```

Проверка:

```bash
curl http://localhost:8080/actuator/health
```

## Деплой

Сервер: Linux, Docker Engine, SSH, Python 3, `python3-docker`.

GitHub Secrets:

```text
SERVER_HOST
SERVER_USER
SSH_PRIVATE_KEY
SSH_KNOWN_HOSTS
```

Repository variables:

```text
APP_PORT=18080
DEPLOY_ENABLED=true
```

Запуск playbook:

```bash
ansible-playbook -i inventory.ini ansible/deploy.yml \
  -e "image=ghcr.io/exzhnik/ci-cd-task-api@sha256:7e6241ed6d6afdee365975378a4833c590665b3a35c33bf6a34c31713c4b11f8" \
  -e "app_port=18080"
```

Inventory-шаблон: `ansible/inventory.example.ini`. Реальный inventory генерируется в workflow из Secrets.

## Ссылки

- Репозиторий: https://github.com/Exzhnik/ci-cd-task-api
- Успешный запуск: https://github.com/Exzhnik/ci-cd-task-api/actions/runs/47896518105
- PDF-отчёт: `docs/report.pdf`
