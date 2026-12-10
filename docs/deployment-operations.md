# Deployment and operations

## Production target

- App: `10x-forever-auction-house`
- Region: `fra`
- URL: https://10x-forever-auction-house.fly.dev/
- Health endpoint: https://10x-forever-auction-house.fly.dev/actuator/health

The root `Dockerfile` builds the React frontend and packages it into the
Spring Boot image. `fly.toml` is also at the repository root.

## Deploy

Deploy from the repository root with the Fly CLI:

```sh
fly deploy --remote-only --ha=false -a 10x-forever-auction-house
```

Verify the release after deployment:

```sh
fly status -a 10x-forever-auction-house
fly checks list -a 10x-forever-auction-house
fly logs -a 10x-forever-auction-house --no-tail
curl --fail --silent --show-error \
  https://10x-forever-auction-house.fly.dev/actuator/health
```

The MVP intentionally runs one always-on `shared-cpu-1x` Machine with 1 GB of
memory. Do not remove `--ha=false` unless the additional Machine and cost are
intentional.

## Secrets

Production secrets are stored in Fly's write-only secret store. Never commit
their values or place them in GitHub Actions logs.

Required app secrets:

- `SPRING_DATASOURCE_URL`
- `SPRING_DATASOURCE_USERNAME`
- `SPRING_DATASOURCE_PASSWORD`
- `SUPABASE_JWT_ISSUER`

Set or rotate them manually with `fly secrets set -a
10x-forever-auction-house`; use `fly secrets list` to inspect names and
digests only. The GitHub Actions deploy workflow separately requires the
deploy-scoped repository secret `FLY_API_TOKEN`.

## Rollback

List releases and identify the last known-good image:

```sh
fly releases -a 10x-forever-auction-house --image
```

Redeploy that exact image and verify health:

```sh
fly deploy -a 10x-forever-auction-house \
  --image registry.fly.io/10x-forever-auction-house:<previous-tag>
fly status -a 10x-forever-auction-house
fly checks list -a 10x-forever-auction-house
```

There is no separate Fly rollback command. Database changes are not reverted
by an image rollback, so future migrations must be backwards-compatible.

## Monitoring and alerts

`.github/workflows/uptime.yml` performs an external HTTPS probe of the health
endpoint every five minutes and can also be started manually. A failed
workflow run is the baseline uptime alert; configure GitHub notifications for
the repository if they are not already enabled.

For application-level failures, inspect:

```sh
fly checks list -a 10x-forever-auction-house
fly logs -a 10x-forever-auction-house --no-tail
```

Escalate repeated health-check failures, restart loops, OOM messages, database
connection failures, or sustained 5xx responses. Fly's health check is
necessary but does not replace an external uptime monitor.

## Human-only operations

Keep Fly and Supabase account/billing changes, spend alerts, deletion of the
app or database, primary-secret rotation, and creation of deploy tokens as
manual actions. Supabase Auth Site URL and redirect URL configuration must
include the production Fly URL.
