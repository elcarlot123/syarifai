# Syarif Ai — Engineering Manifest & Rules

## 1. Identity & Stack
- **Project**: `Syarif Ai` (repo: `syarif_ai`, package: `com.syarifai.app`)
- **Platform**: Full Native Android (Kotlin, Jetpack Compose, Material 3)
- **Toolchain**: JDK 21 (`jvmToolchain(21)`)
- **Architecture**: Client-Direct BYOK (Bring Your Own Key) + Remote Auth/Provisioning Gate (Cloudflare Worker + D1)

## 2. Strict 5-Tier Package Rules
1. `t1_entry`: Application class, MainActivity, DI/init entrypoints.
2. `t2_navigation`: Route definitions and `NavHost` graph wiring.
3. `t3_feature`: UI screens, Compose components, and ViewModels (`chat`, `drawer`, `settings`).
4. `t4_domain`: Pure domain models and business policies (no Android/Framework deps).
5. `t5_data`: Network clients, security stores, local storage, and theme engine.

- **Single Responsibility**: 1 file = 1 clear responsibility.
- **No AI Proxy**: Cloudflare Worker strictly handles admin, tenants, vouchers, 4-char seller prefix, and HMAC `challenge:nonce` verification. All AI completions go directly from the Android client to the configured provider endpoint.

## 3. Manual Assets & Secrets
- `app/src/main/res/drawable/logo.png` (manual asset)
- `ADMIN_UNLOCK_PASSWORD` (injected via `local.properties` -> `BuildConfig` or secret manager)
- Cloudflare Worker secrets (`HMAC_MASTER_SECRET`, D1 binding `DB`)