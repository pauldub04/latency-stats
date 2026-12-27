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

Ответ на второй запрос:

```json
{"count":5,"min":10,"max":100,"mean":40.0,"p50":30,"p95":100,"p99":100}
```

`POST /stats` принимает непустой массив целых чисел от 0 до 2147483647 в поле `latencies`.
Для перцентиля p берётся элемент отсортированного массива с номером ⌈p × n / 100⌉, считая с единицы.
Некорректные данные дают HTTP 400, тело запроса больше 64 КиБ — HTTP 413.

## GitHub Actions

При push и pull request GitHub Actions запускает тесты и собирает JAR с зависимостями.
В [успешном запуске](https://github.com/pauldub04/latency-stats/actions/workflows/ci-cd.yml) откройте Artifacts и скачайте `latency-stats`.
После распаковки выполните `java -jar latency-stats.jar`.

## Docker

Скачать и запустить опубликованную версию:

```sh
docker pull ghcr.io/pauldub04/latency-stats:hw2
docker run --rm -p 127.0.0.1:8080:8080 ghcr.io/pauldub04/latency-stats:hw2
```

В другом терминале выполните запросы из раздела «Проверка». Для остановки нажмите Ctrl+C.

При отправке Git-тега после успешных тестов запускается задание `publish`.
Оно присваивает образу имя тега при сборке (`docker build -t`) и публикует его в GitHub Container Registry (`docker push`).
Для локальной сборки выполните `docker build -t latency-stats:local .`.
В первом этапе Dockerfile Maven собирает JAR на JDK 17. Во второй этап с JRE 17 копируется только JAR.
