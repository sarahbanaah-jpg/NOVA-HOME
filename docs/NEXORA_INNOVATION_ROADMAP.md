# NEXORA Innovation Expansion — Phase Plan

This plan records the six requested experimental technologies and ten additional recommendations. It deliberately distinguishes shipped code from planned capabilities.

## Implemented in this branch

- **GRIMI selectable speech voices:** the GRIMI assistant now enumerates voices installed in the Android text-to-speech engine, lets the user select one, previews the selected voice, and stores the choice locally.
- **Spoken replies control:** spoken responses are OFF by default. Users can enable/disable them from the GRIMI voice menu. This avoids unexpected audio and respects the user's control.
- No microphone permission is added for text-to-speech. Existing speech recognition remains separate.

## Six requested technologies

1. **NEXORA LifeGraph** — user-controlled private knowledge graph linking saved notes, files, conversations and people. Initial release should be opt-in, searchable, locally indexed where possible, and allow deletion/export of every memory.
2. **NEXORA Proximity Radar** — discover nearby opted-in NEXORA devices over Bluetooth LE / Nearby Connections. Show only ephemeral rotating identifiers until the user explicitly accepts a connection; never expose precise location.
3. **Digital Time Capsules** — schedule encrypted notes/media for release at a date. Use server-backed release for cross-device reliability; local-only reminders must be labelled as device-dependent.
4. **Collective Intelligence Network** — optional federated model improvement. Raw private messages must never be uploaded as training examples; use opt-in, aggregation, differential privacy and a clear withdrawal path.
5. **TrustGraph** — signed, revocable credentials and endorsements for profiles, communities and organizations. Reputation must not be a hidden score or imply identity verification without a real verification process.
6. **Context-Aware Interface Engine** — user-selected profiles such as Study, Work, Travel and Low Data. Context adaptation must be transparent, user-controlled and avoid inferring sensitive traits.

## Ten additional recommendations

7. **NEXORA Live Lens** — on-device OCR for text extraction from photos/documents, QR scanning and optional translation; process locally by default.
8. **Shared Spatial Canvas** — real-time collaborative drawing, diagrams and sticky notes inside group conversations.
9. **SignalGuard Adaptive Delivery** — network-aware upload/download sizing, resumable transfers, retry queues and a low-data mode that never silently changes a user's original files.
10. **SourceTrace Media Provenance** — preserve available origin metadata and signed creator declarations; show provenance signals without claiming that metadata alone proves authenticity.
11. **Personal Data Control Room** — inspect, export, delete and set retention periods for account data, cloud files, memories and connected identities.
12. **Cross-Device Handoff** — securely continue a draft, call or shared workspace on another signed-in device, with explicit session/device management.
13. **Live Accessibility Captions** — opt-in speech transcription/captions for supported voice messages and calls, with language and download controls.
14. **Offline-First Inbox** — queue drafts and eligible outgoing actions locally, then synchronize when connectivity returns; show pending/sent/failed states clearly.
15. **Secure Guest Passes** — create time-limited, revocable links to one selected file or workspace, with least-privilege access and audit history.
16. **Automation Recipes** — user-authored rules such as sorting selected notifications, reminding about starred messages, and saving chosen attachments. Every automation needs a visible log and pause/disable control.

## Highest-potential flagship: NEXORA LifeGraph

LifeGraph is the strongest long-term differentiator because it can connect a user's own information across conversations, files, contacts and saved items. It should be private-by-design:
- Explicit opt-in and a first-run explanation.
- Local-first indexing; only sync encrypted data when the user enables sync.
- Per-item visibility, retention and delete controls.
- Search results cite the original NEXORA item and never invent a remembered fact.
- No sensitive-trait inference and no training on private content by default.

## Sign-in architecture: Google + Discord + NEXORA ID

The Android app currently uses Supabase Auth REST endpoints in the NEXORA login screen and stores the Supabase user UUID for GRIMY/NEXORA services. Keep one canonical Supabase Auth user ID as the account anchor.

- **NEXORA ID:** keep the existing email/password + email verification flow; expose a unique public username as the user's NEXORA ID, not as a password or secret.
- **Google:** enable the Google provider in the existing Supabase project and configure Google OAuth credentials. Native Android Google sign-in can use Credential Manager; browser OAuth with a verified app deep link is another supported route.
- **Discord:** create a Discord Developer Application, configure its OAuth redirect to the Supabase callback URL, then enable Discord and store its client ID/secret in Supabase Auth provider settings.
- **Account linking:** prefer Supabase's verified-email automatic linking where appropriate. For manual linking of a second provider to an already signed-in account, enable and implement Supabase manual identity linking with explicit user confirmation. Never merge accounts based only on an unverified email or a matching display name.
- **Android callback:** add an app deep link and register that exact redirect URL in Supabase's redirect allowlist. Use authorization code + PKCE, validate state, exchange the one-time code, and persist tokens using Android's private app storage. Do not embed provider client secrets or Supabase service-role keys in the APK.
- **Provider setup remains external:** Google and Discord client credentials and provider enablement must be completed in the Supabase Dashboard. No credentials are present in the repository and none have been fabricated.

## Delivery phases

- **Phase 1:** voice selection (implemented here), Live Lens, Context-Aware Interface, SignalGuard and Data Control Room.
- **Phase 2:** LifeGraph local prototype, Time Capsules, Offline-First Inbox and Secure Guest Passes.
- **Phase 3:** Proximity Radar, Shared Spatial Canvas, Cross-Device Handoff and Live Captions.
- **Phase 4:** TrustGraph, SourceTrace and opt-in Collective Intelligence Network.

## Release safeguards

Do not publish a production APK until the branch build passes, the original signing certificate matches the installed NEXORA release, and OAuth provider credentials/callbacks are configured and tested. Backend-dependent features need RLS policies, server-side validation, abuse limits and end-to-end tests before being labelled available.
