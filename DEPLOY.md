# Deploying to producting.online

There are two ways: from your own computer, which is free and fits a demo, or on a server.

## A. From your own computer (Cloudflare Tunnel)

The site is online only while the computer is on, awake and connected, with Docker running.

1. **Move the DNS to Cloudflare.** Create a free account at cloudflare.com, add `producting.online`,
   and replace the nameservers at your domain provider with the two that Cloudflare shows. Wait
   until Cloudflare reports the domain as active. Delete old A, AAAA and CNAME records for `@` and
   `www` in Cloudflare.
2. **Create the tunnel.** In the Cloudflare dashboard create a tunnel and copy its token (the long
   text starting with `eyJ`). Add two published applications to it, `producting.online` and
   `www.producting.online`, both with the service URL `http://web:80`.
3. **Set the secrets.** Copy `.env.example` to `.env` and fill it in, including `TUNNEL_TOKEN`.
4. **Start.**

   ```
   docker compose -f docker-compose.prod.yml -f docker-compose.tunnel.yml up -d --build
   ```

   Check it on this computer at http://localhost:8080, then open https://producting.online.
5. **Keep it running.** Turn off sleep in Windows, and enable "Start Docker Desktop when you sign in".
   The containers then start again by themselves.

To take the site offline, run the same command with `down` instead of `up -d --build`.

## B. On a server

You need a Linux server (2 GB RAM or more, ports 80 and 443 open) with Docker installed.

1. **Point the domain at the server.** At your domain provider, set these DNS records and remove
   any parking or forwarding:

   | Type | Name | Value |
   |------|------|-------|
   | A    | @    | your server's IP address |
   | A    | www  | your server's IP address |

   Check with `nslookup producting.online`. It must show your server before step 3, or no HTTPS
   certificate can be issued.

2. **Get the code and set the secrets.**

   ```
   git clone https://github.com/bardakciisil/global.git && cd global
   cp .env.example .env
   chmod 600 .env
   nano .env
   ```

   Use fresh OpenAI and Backblaze keys for production. The Backblaze key must be allowed to use the
   `producing-global` prefix.

3. **Start.** `docker compose -f docker-compose.prod.yml up -d --build`

   The site is then on https://producting.online. Logs: `docker compose -f docker-compose.prod.yml logs -f`

## Updates and backups

**Update:** `git pull`, then run the start command again.

**Back up the database** (run it daily with cron, and copy the file off the server):

```
docker compose -f docker-compose.prod.yml exec -T postgres pg_dump -U global global | gzip > backup-$(date +%F).sql.gz
```

Set a monthly spending limit in your OpenAI account before you open the site to the public: anyone
can use the demo or register, and every question costs a little.
