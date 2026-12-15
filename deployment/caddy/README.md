# Caddy reverse proxy (TLS) example

One public domain, automatic HTTPS, in front of the frontend and backend:

| Path | Target |
|---|---|
| `/actuator/*` | `404` (never proxied externally; Prometheus scrapes the app directly) |
| `/api/*`, `/ws/*` | backend `127.0.0.1:8080` |
| everything else | frontend `127.0.0.1:3000` |

`Caddyfile.example` sets `Strict-Transport-Security`,
`X-Content-Type-Options: nosniff` and
`Referrer-Policy: strict-origin-when-cross-origin`, and obtains/renews the
certificate automatically (automatic TLS) for the given hostname.

## Setup

1. Install Caddy on the host (package manager or official binary) and confirm
   the frontend is reachable on `127.0.0.1:3000` and the backend on
   `127.0.0.1:8080` (both bound to loopback only, not `0.0.0.0`).
2. Copy the example and set the domain:

   ```bash
   cp deployment/caddy/Caddyfile.example deployment/caddy/Caddyfile
   export SITE_DOMAIN=example.com   # replace with the real domain
   ```

   `{$SITE_DOMAIN}` is read from the environment by Caddy at startup.
3. Validate and run:

   ```bash
   caddy validate --config deployment/caddy/Caddyfile
   caddy run --config deployment/caddy/Caddyfile   # or via systemd: see below
   ```

4. Check: `curl -I https://$SITE_DOMAIN/` (frontend, HSTS header present),
   `curl -I https://$SITE_DOMAIN/api/...` (backend),
   `curl -I https://$SITE_DOMAIN/actuator/health` → `404`.

## Open items (human)

- `TODO(insan)`: DNS — point the `SITE_DOMAIN` A/AAAA record to this server
  and make sure ports 80/443 are reachable (Caddy needs port 80 for the
  ACME HTTP challenge). No domain is assumed anywhere in the repo.
- `TODO(insan)`: install Caddy on the server itself (binary/package +
  systemd unit, firewall) and run it as a service. This directory only ships
  the example config.

## `X-Forwarded-For` / `TRUSTED_PROXIES`

Caddy's `reverse_proxy` sets `X-Forwarded-For`, `X-Forwarded-Host` and
`X-Forwarded-Proto` automatically, so the backend sees the real client IP.
Any backend feature that trusts forwarded headers (rate limiting / IP bans)
must only trust them from Caddy: set the backend's `TRUSTED_PROXIES` to the
address Caddy connects from. When Caddy runs on the host and the backend in
Docker, that source address as seen by the container is the Docker bridge
network gateway (e.g. `172.17.0.1` on the default bridge) — not `127.0.0.1`
as seen from the host. If Caddy later runs in a container on the same Docker
network as the backend, use that network's gateway/container address instead.
