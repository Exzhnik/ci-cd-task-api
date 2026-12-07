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

- PR в `main`: Gitleaks, Semgrep, Trivy, unit/integration тесты, сборка образа, E2E.
- Push в `main`: то же, затем публикация в GHCR, Ansible-деплой, повторный Ansible, smoke-E2E.
- `workflow_dispatch`: проверки, тесты, сборка и E2E.

Образ: `ghcr.io/exzhnik/ci-cd-task-api:sha-2d8c368`, тег `v1.0.4`.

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
  -e "image=ghcr.io/exzhnik/ci-cd-task-api:sha-2d8c368" \
  -e "app_port=18080"
```

Inventory-шаблон: `ansible/inventory.example.ini`. Реальный inventory генерируется в workflow из Secrets.

## Ссылки

- Репозиторий: https://github.com/Exzhnik/ci-cd-task-api
- Успешный запуск: https://github.com/Exzhnik/ci-cd-task-api/actions/runs/47875936510
- PDF-отчёт: `docs/report.pdf`
