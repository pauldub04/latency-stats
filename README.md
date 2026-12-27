# latency-stats

HTTP-сервис на Java 17. Считает минимум, максимум, среднее и перцентили времени ответа в миллисекундах.

## Сборка и запуск

Нужен JDK 17. Maven Wrapper скачает Maven при первой сборке.

```sh
./mvnw verify
java -jar target/latency-stats.jar
```

В Windows для сборки используйте `mvnw.cmd verify`.

## Проверка

```sh
curl http://localhost:8080/health
curl -H 'Content-Type: application/json' \
  -d '{"latencies":[10,20,30,40,100]}' http://localhost:8080/stats
```

На второй запрос сервис вернёт такой JSON.

```json
{"count":5,"min":10,"max":100,"mean":40.0,"p50":30,"p95":100,"p99":100}
```

`POST /stats` принимает непустой массив целых чисел от 0 до 2147483647 в поле `latencies`.
Для перцентиля p берётся элемент отсортированного массива с номером ⌈p × n / 100⌉, считая с единицы.
Некорректные данные дают HTTP 400, тело запроса больше 64 КиБ — HTTP 413.

## CI/CD

[GitHub Actions](https://github.com/pauldub04/latency-stats/actions/workflows/ci-cd.yml) запускается для pull request, push в `main` и тегов `v*`.

1. Параллельно идут `security` и `build`. Gitleaks проверяет историю Git, Semgrep анализирует Java-код, Trivy проверяет прямые и транзитивные зависимости Maven. Находки Gitleaks, Semgrep или уязвимости High/Critical в Trivy останавливают выпуск. Maven выполняет тесты и собирает JAR.
2. После обеих проверок `image` собирает Docker-образ. На первом этапе Dockerfile работает JDK 17 с Maven, в образ с JRE 17 попадает только JAR. [E2E](ci/e2e.sh) проверяет расчёт статистики через HTTP и отказ на отрицательном значении. Отчёты `junit`, `e2e` и JAR доступны в Artifacts. Вывод сканеров находится в логе `security`.
3. При push проверенный образ публикуется без пересборки в GHCR. Для `main` тег содержит первые 12 символов SHA коммита, для релиза используется имя Git-тега. У pull request нет этапов публикации и деплоя.
4. Задание `deploy` создаёт временную Ubuntu 24.04 через Lima/QEMU в режиме `--plain`. У гостевой ВМ свой Docker Engine, ядро и файловая система. Workflow сравнивает идентификаторы загрузки ВМ и runner. [Ansible](ci/deploy.yml) по SSH запускает образ по digest и проверяет ответ `POST /stats` внутри ВМ. При повторном запуске обязательно `changed=0`. После проверки ВМ удаляется.

Для публикации используется временный `GITHUB_TOKEN`. Lima создаёт одноразовый SSH-ключ и конфигурацию подключения в домашнем каталоге runner. В репозитории и артефактах их нет. Для скачивания публичного образа авторизация не нужна.

## Docker и E2E

Локальная проверка требует Docker, Bash, curl и jq.

```sh
docker build -t latency-stats:local .
bash ci/e2e.sh latency-stats:local
```

Чтобы запустить опубликованную версию, скопируйте имя образа с тегом из Summary успешного запуска в переменную `IMAGE` и выполните команды ниже. Для проверки используйте запросы из раздела «Проверка».

```sh
docker pull "$IMAGE"
docker run --rm -p 127.0.0.1:8080:8080 "$IMAGE"
```

## Запуск на своём сервере

На управляющей машине нужны Ansible и коллекция `community.docker`. На сервере должны быть Docker Engine, Python 3 и `python3-requests`. Настройте в личном SSH-конфиге псевдоним `target` для пользователя с правом sudo. В переменную `IMAGE` скопируйте ссылку с `@sha256` из Summary.

```sh
ansible-galaxy collection install community.docker
ansible-playbook -i target, ci/deploy.yml -e "image=$IMAGE"
ssh target curl -fsS http://127.0.0.1:8080/health
```

Порт 8080 доступен только на сервере. Повторите команду `ansible-playbook` с тем же образом для проверки идемпотентности.
