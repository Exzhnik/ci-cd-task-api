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
- Сборка образа: отдельный job, образ передаётся дальше artifact.
- E2E и Trivy image: отдельный job после сборки.
- Публикация: только после E2E, только для push в `main`, с получением digest.
- Деплой: Ansible по digest после публикации, затем повторный Ansible и smoke-E2E.
- Образ собран для `linux/amd64`; playbook проверяет архитектуру `x86_64`.
- SCA и Trivy image падают при HIGH/CRITICAL.

Образ: `ghcr.io/exzhnik/ci-cd-task-api:sha-56d14ff`, тег `v1.0.6`.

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
  -e "image=ghcr.io/exzhnik/ci-cd-task-api@sha256:5822fc45cddb7f5310638635c77cfb1beed08da20c4f6c6eab79badf5c99e770" \
  -e "app_port=18080"
```

Inventory-шаблон: `ansible/inventory.example.ini`. Реальный inventory генерируется в workflow из Secrets.

## Ссылки

- Репозиторий: https://github.com/Exzhnik/ci-cd-task-api
- Успешный запуск: https://github.com/Exzhnik/ci-cd-task-api/actions/runs/47884190546
- PDF-отчёт: `docs/report.pdf`
