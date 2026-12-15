# Observability: logs

Metrics/alerting (Prometheus/Grafana) is covered in `MONITORING.md` and
`docs/metrics-explorer.md`. This note covers application **logs** only.

## What the app emits

- There is **no custom Logback configuration** in `src/main/resources`
  (no `logback-spring.xml`); Boot's default logging setup applies.
- Prod and staging (`application-prod.properties`,
  `application-staging.properties`) enable Spring Boot 4's built-in
  structured logging — no extra dependency:

  ```properties
  logging.structured.format.console=logstash
  ```

  Each log line on the console (stdout/stderr) is one JSON object
  (`@timestamp`, `level`, `logger_name`, `message`, `stack_trace`, …).
  Dev keeps the plain human-readable console format.

## Pipeline already in the repo

`logstash/pipeline-config/logstash.conf` listens on **TCP 5000** with the
`json_lines` codec and writes to Elasticsearch index
`proje-pazari-logs-%{+YYYY.MM.dd}` — exactly the Line-delimited JSON the app
now emits. Logstash itself is already a compose service; what is missing is
only the forwarder between the app container's stdout and Logstash.

## Shipping app logs (deployment-side, not in the app)

Pick one at deploy time; neither requires app code changes:

1. **Filebeat sidecar (recommended):** a Filebeat container sharing the
   Docker socket/container logs (`/var/lib/docker/containers/...-json.log`,
   or the `docker` input with autodiscover), parsing the Docker/JSON layer,
   forwarding Logstash-format JSON to Logstash TCP 5000 (or straight to
   Elasticsearch, bypassing Logstash). Keeps working if the app is later run
   outside Docker by pointing the input at its stdout file.
2. **Docker log driver:** give the app service a `logging:` driver
   (`syslog`, `gelf` or `fluentd`) aimed at the Logstash host/port when the
   container is created. Note the driver framing differs from raw
   `json_lines` (syslog header / GELF schema), so the Logstash input codec
   may need a matching filter — a pipeline change owned by whoever sets up
   shipping.

Until a forwarder/driver is configured, logs are only available via
`docker compose logs` / `docker logs`. Wiring the forwarder into deployment
is an operator task (compose files are intentionally not changed here).

## Error tracking

- `TODO(insan): DSN ve sağlayıcı seçimi` — pick an error-tracking provider
  (e.g. Sentry), supply its DSN via environment, and add the corresponding
  starter/dependency then. No dependency or DSN is baked into the repo.
