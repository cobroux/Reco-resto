# Deployment and CI/CD

## Target

One EC2 instance in `eu-west-3`:

- Name `reco-restau` (`i-0fbb24dfafd44ad84`), type `t4g.micro` (1 GiB RAM), Amazon Linux 2023, **ARM64 (Graviton)**.
- Public ports open in its security group: 80, 443 and 22. The backend (port 8080) is not exposed: it must stay reachable only from the frontend (nginx, port 80), which routes `/api/*` to it. One origin, so no CORS.
- No SSH key pair is attached. The instance profile is `kquach-ec2`.

Images must be built for `linux/arm64` to run on this instance.

## CI

`.github/workflows/ci.yml` (pull requests): backend tests, frontend tests and build, then a Docker build of both images (no push).

## CD

`.github/workflows/deploy.yml` (manual: "Run workflow"):

1. **build**: builds both images for `linux/arm64` and pushes them to GitHub Container Registry (`ghcr.io/<owner>/reco-resto-<app>:<commit sha>` and `:latest`).
2. **deploy**: copies `docker-compose.yml` to the instance over SSH, runs `docker compose pull` and `up -d` with the commit-SHA tag, then checks `http://<host>/api/hello`.

The Caddy container is the only one published (ports 80 and 443). It terminates HTTPS for `reco-resto.duckdns.org` (Let's Encrypt certificate, obtained and renewed automatically, stored in the `caddy_data` volume) and forwards to the frontend container (nginx), which proxies `/api/` to the backend container (`frontend/nginx.conf`). Files: `docker-compose.yml`, `frontend/nginx.conf`.

The smoke test calls `https://reco-resto.duckdns.org/api/hello`, so the DuckDNS name must already point to the instance's public IP (see DuckDNS setup below).

### One-time setup

1. **Docker on the instance** (Amazon Linux 2023, ARM64), from an EC2 Instance Connect session:
   ```
   sudo dnf install -y docker
   sudo systemctl enable --now docker
   sudo usermod -aG docker ec2-user
   sudo mkdir -p /usr/local/lib/docker/cli-plugins
   sudo curl -SL https://github.com/docker/compose/releases/latest/download/docker-compose-linux-aarch64      -o /usr/local/lib/docker/cli-plugins/docker-compose
   sudo chmod +x /usr/local/lib/docker/cli-plugins/docker-compose
   ```
2. **SSH key for the deploy**: generate a dedicated key pair (`ssh-keygen -t ed25519 -f deploy_key -N ""`), append `deploy_key.pub` to `~/.ssh/authorized_keys` on the instance, then delete the local files after step 3.
3. **GitHub** (Settings > Secrets and variables > Actions):
   - secret `EC2_SSH_KEY`: content of the private key `deploy_key`;
   - secret `EC2_HOST`: public IP or DNS name of the instance;
   - variable `EC2_USER`: `ec2-user`;
   - secret `LLM_API_KEY`, variables `LLM_BASE_URL` and `LLM_MODEL`: written to `~/.env` on the instance at each deploy (mode 600) and loaded by the backend container through `env_file`.
4. **Images are public**: after the first run of `deploy.yml`, open each package (`reco-resto-backend`, `reco-resto-frontend`) in the GitHub organisation's Packages and set its visibility to public. The instance pulls them without authentication.

### DuckDNS (HTTPS name)

1. On https://www.duckdns.org create the sub-domain `reco-resto` and set its **current ip** to the instance's Elastic IP.
2. Check it resolves: `nslookup reco-resto.duckdns.org 8.8.8.8`.
3. Keep ports 80 and 443 open (Let's Encrypt validates over port 80).

## Restaurant data (OpenStreetMap import)

`infra/osm/import.sh` builds the restaurant file on a developer machine, never on the server.

Prerequisites: `curl`, `osmium-tool` (`brew install osmium-tool`), `gzip`, `grep`, and about 5.2 GB of free disk for the France extract (5.1 GB).

```
infra/osm/import.sh                          # France, from Geofabrik
infra/osm/import.sh path/or/url.osm.pbf      # another extract
```

It writes `restaurants.geojsonseq.gz` in the current directory (8 MB for France) and prints the restaurant count and the `cuisine` value counts. A downloaded extract stays next to it. Neither is versioned.

- The France download took about 4 h from the developer machine; rerun the command to resume it. If `osmium` then reports a corrupt file (the `-latest` extract changed in between), delete the `.osm.pbf.part` file and start again.
- Filtering France takes about 1.5 min on an ARM64 Mac.
- Test: `infra/osm/import.test.sh`.

### Photos and hours from the restaurant websites (optional)

OpenStreetMap has few photos and hours. A one-off pass reads each restaurant website once (same code as the live card enrichment, `robots.txt` honoured, one page per second per site, only the photo address is kept) and writes `reco:photo` and `reco:opening_hours` next to the OSM tags. On the developer machine, never on the server, after each import:

```
cd backend
OSM_DATA_FILE=<in.gz> LLM_API_KEY=unused mvn spring-boot:run -Dspring-boot.run.profiles=enrich-data \
  -Dspring-boot.run.arguments="--input=<in.gz> --output=<out.gz> [--limit=500]"
```

Sample of 500 websites: 25 s, 336 with a photo, 59 with hours, 10 refused by `robots.txt`. The backend reads the two properties when present: the OSM hours win over the website ones. Copy `<out.gz>` to the server as `restaurants.geojsonseq.gz` (next section).

### Copy and update on the server

The backend reads the file at startup (`OSM_DATA_FILE`, set in `docker-compose.yml`). It is mounted read-only from `osm/restaurants.geojsonseq.gz`, next to `docker-compose.yml`. It is not part of the images, and `deploy.yml` does not copy it: do it by hand, before the first deploy (`up` fails while the file is missing).

From the machine that built the file (`<user>@<host>`: the server; there is none today):

```
ssh <user>@<host> 'mkdir -p ~/osm'
scp restaurants.geojsonseq.gz <user>@<host>:osm/restaurants.geojsonseq.gz.tmp
ssh <user>@<host> 'cd ~/osm && cp -p restaurants.geojsonseq.gz restaurants.geojsonseq.gz.previous 2>/dev/null; chmod 644 restaurants.geojsonseq.gz.tmp && mv restaurants.geojsonseq.gz.tmp restaurants.geojsonseq.gz'
```

First install: the next deploy starts the backend. Update: restart it, without rebuilding the image, then check the date in the logs:

```
IMAGE_PREFIX=ghcr.io/<owner>/reco-resto docker compose -f ~/docker-compose.yml restart backend
IMAGE_PREFIX=ghcr.io/<owner>/reco-resto docker compose -f ~/docker-compose.yml logs backend | grep 'OpenStreetMap data of'
```

The last line gives the data date and the number of restaurants. The backend does not answer while it restarts (about 30 s locally). If it fails to start with a message naming `OSM_DATA_FILE`, put `restaurants.geojsonseq.gz.previous` back and restart.

### Memory (SC-004)

Measured on 2026-12-05 in Docker on an ARM64 Mac (not on a server), France file of 2026-12-03 (89 884 restaurants), `-Xmx384m`, after 10 searches of 2.5 km radius in large French cities: **323 MiB** (`docker stats --no-stream`; process peak 335 MiB), under the 600 MB limit. The language model was a local stub: its real answers are not part of this measure.

### Closed restaurants (optional)

OpenStreetMap still lists restaurants that have closed (about 12 % of a sample of 60 with a SIRET tag). `infra/osm/drop_closed.py` asks the Sirene register (free API, no key) about each restaurant that carries a `ref:FR:SIRET` tag (36 % of the file) and drops the ones whose establishment is closed:

```
python3 infra/osm/drop_closed.py restaurants.geojsonseq.gz restaurants.verified.geojsonseq.gz --cache sirene-cache.jsonl
```

About 90 minutes for France (6 requests per second). The cache file keeps what Sirene said, so an interrupted run resumes. Restaurants without a SIRET, or whose SIRET Sirene does not answer for, stay. A restaurant taken over by a new owner changes SIRET: check a sample of the dropped names before deploying the file. Test: `cd infra/osm && python3 -m unittest drop_closed_test`.

## Hours read on restaurant websites

When a card's website declares no hours, the backend asks the language model to read them in the page text (about 250 tokens per site). What it reads is kept in `HOURS_CACHE_FILE` (one JSON line per site, 90 days if found, 30 days if none), so a site is not read twice. Without the variable the entries stay in memory only. Keep the file on a volume that survives deploys; it can be deleted at any time, the sites are then read again. The offline data enrichment (`enrich-data`) never calls the model.

## Known limits

- The DuckDNS name is hard-coded in `docker-compose.yml` (Caddy `--from`); changing the name means editing it there and in `deploy.yml` (smoke test).
- Caddy reaches nginx over plain HTTP inside the Docker network.
- A single small instance, with no redundancy; its public IP changes on stop/start unless an Elastic IP is attached (then DuckDNS must be updated).
- The SSH host key is read with `ssh-keyscan` at each run (trust on first use), and port 22 is open to the Internet.
- The instance is managed by hand: its configuration is not versioned in the repository.
- Card enrichment (spec 007) makes outbound requests: HTTP/HTTPS to restaurant websites (ports 80/443).
