# Domain Configuration (DOMAIN.md)

## Overview
This document describes the domain configuration for the Release-Trace application. The public origin is controlled by the `APP_PUBLIC_URL` environment variable.

## Environment Variable

| Variable | Default | Production Value | Description |
|----------|---------|-----------------|-------------|
| `APP_PUBLIC_URL` | `http://localhost:5173` | `https://releasetrace.dev` | The public URL used for CORS, email/feedback links, and Settings webhook URL. |

## CORS Configuration

| Profile | Allowed Origins |
|---------|----------------|
| **Production** (`APP_PUBLIC_URL` set) | `${APP_PUBLIC_URL}` (e.g., `https://releasetrace.dev`) |
| **Development** (`APP_PUBLIC_URL` not set) | `http://localhost:5173`, `http://127.0.0.1:5173` |

The CORS config always includes the two localhost origins in addition to the configured origin, so development works out of the box.

## Cookie Settings

| Profile | Secure | HttpOnly | SameSite |
|---------|--------|----------|----------|
| **Production** (`APP_PUBLIC_URL` set) | `true` | `true` | `Strict` |
| **Development** (`APP_PUBLIC_URL` not set) | `false` | `true` | `Strict` |

Set `REFRESH_COOKIE_SECURE=true` in production `.env` to enable secure cookies.

## DNS Records (Add yourself)

You must add the following DNS records at your domain registrar/host:

| Record Type | Host | Value | TODO |
|-------------|------|-------|------|
| **CNAME** | `@` or `www` | `<your-hosting-provider-url>` | *_Your current Freebuff URL__ |
| **A/AAAA** | — | — | *_Not needed with CNAME_* |

**Note:** The values above are TODOs - you must replace them with your actual domain/hosting provider settings.

## Certificate Notes

- `.dev` TLD requires HTTPS (HTTP/2 only)
- Your hosting provider provides automatic Let's Encrypt HTTPS for custom domains
- If using Cloudflare tunnel (recommended): HTTPS is handled by Cloudflare
- If NOT using HTTPS, the app will refuse to start in production mode

## How to Check It Works

1. Set `APP_PUBLIC_URL=https://releasetrace.dev` in your `.env` file
2. Run the backend: `mvn spring-boot:run` (with production profile)
3. Visit `https://releasetrace.dev` - the page should load
4. Check browser dev tools:
   - CORS headers should include `https://releasetrace.dev`
   - Set-Cookie should have `Secure; HttpOnly; SameSite=Strict` (production)
   - Feedback email links should use `https://releasetrace.dev/feedback/...`
   - Settings webhook URL should show `https://releasetrace.dev/api/v1/webhooks/github`

## Rollback

If the domain configuration causes issues:

1. Remove or comment out `APP_PUBLIC_URL` from `.env`
2. The app will fallback to `http://localhost:5173`
3. CORS will allow localhost origins
4. Cookies will be `Secure=false` (development mode)
5. Feedback links and webhook URLs will use localhost

To restore the previous state, delete `APP_PUBLIC_URL` from `.env` and restart the application.

## Migration from Old Config

If you were previously using `FRONTEND_ORIGIN` or `release-trace.cors.allowed-origin`:

1. The old variables are still supported as fallbacks
2. `APP_PUBLIC_URL` takes precedence over `FRONTEND_ORIGIN`
3. Update any custom scripts or documentation to use `APP_PUBLIC_URL`
4. The `FRONTEND_ORIGIN` variable is still read for backward compatibility