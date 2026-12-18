# NEXORA Chat

A browser-based chat client that shares NEXORA's existing Supabase Auth and social database.

## Features

- Supabase email/password sign-in and account creation.
- Existing NEXORA profile discovery by exact username.
- Friend requests and accepted-contact conversations.
- Instant message delivery using Supabase Realtime.
- Live typing indicator and online presence while connected.
- Read receipts using the existing `grimy_messages.read_at` field.
- Browser notification permission and OS notifications for realtime inbox events while the browser is running.
- Installable PWA shell with a service worker and offline static-asset cache.
- Responsive desktop and mobile interface.

## Backend

Uses the existing Supabase project `grdiscsxmmhlyoaxjnko`, its publishable key, `grimy_profiles`, `grimy_friendships`, `grimy_messages` and `grimy_notifications` tables. No service-role key is included in this website.

The migration at `supabase/migrations/20261218120000_nexora_browser_chat_realtime.sql` enables Postgres Changes for private messages. Apply it to the existing Supabase project before using live chat:

1. Open Supabase Dashboard → SQL Editor.
2. Paste and run the migration SQL.
3. Confirm `grimy_messages` and `grimy_notifications` are included in the `supabase_realtime` publication.

Existing row-level security policies restrict messages to accepted contacts and notification rows to their owner. This web client does not bypass those policies.

## GitHub Pages

The workflow `.github/workflows/nexora-chat-pages.yml` deploys the `chat/` directory from `main`.

1. In the Supabase Dashboard, open Authentication → URL Configuration and add the deployed Pages URL to the allowed Redirect URLs: `https://sarahbanaah-jpg.github.io/NOVA-HOME/`.
2. In the GitHub repository, open Settings → Pages.
3. Set Build and deployment → Source to **GitHub Actions**.
3. Merge the chat changes into `main` or run the workflow manually.
4. After the deployment succeeds, open the chat at:

   `https://sarahbanaah-jpg.github.io/NOVA-HOME/`

   The workflow publishes the contents of `chat/` at the Pages site root.

## Notification limits

The browser Notifications API can show an OS notification while the page is open or running in a background tab and its realtime connection remains alive. Browsers may suspend background tabs, especially on mobile, and closing the browser disconnects Supabase Realtime.

The service worker provides the PWA shell and can display a Web Push event, but **closed-browser push is not active yet**: it needs push-subscription storage plus a server-side sender configured with VAPID keys (or a separately configured FCM Web Push project). Never put VAPID private keys or Supabase service-role keys in this static website.

## Local preview

Serve this folder over localhost (not by opening the file directly), for example:

```bash
python3 -m http.server 8080
```

Then open `http://localhost:8080`. HTTPS is required for service workers and browser notifications outside localhost.
