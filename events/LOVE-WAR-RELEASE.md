# Love & War — cinematic takeover v3

Replica only: `dekhopur-staging`. Current staging version `e54ba7d5-d086-4891-b80c-cb847a0e40b6`. Rollback to previous event preview: `a1254733-32af-4730-9445-d9fda7533cbb`. Production version remained `0d4cdc01-32ac-4359-8f86-7210077dfba3`.

Source: `love-war-event.html` plus `love-war-art.json` (original generated palace artwork; desktop WebP ~89 KiB, mobile ~38 KiB). Serve those base64 WebP bytes at `/__dp-love-war/v2/palace.webp` and `/__dp-love-war/v2/palace-small.webp` through an early GET/HEAD Worker route before authentication/database handlers, immutable cache, `image/webp` content type. No D1, KV or external services are needed for event effects or preference storage.

The theme includes a royal logo treatment, full-bleed palace artwork, curtain reveal (skippable, automatic once per browser session on homepage), crimson and gold effects, motion-respecting rose petals, gold embers, navigation toggle, short catalogue ribbons and themed tab backgrounds. Toggle persists locally. Player routes and Android TV are excluded. Production unchanged. Original art is not an official film poster.

Verified desktop public landing at 1348px and mobile public landing within 390px and 320px frames. Actual banner width matched viewport without horizontal overflow. Artwork loaded, toggle and reveal controls worked; logo treatment verified. Temporary test route removed. Signed-in mobile overlap was corrected in v3: toggle now mounts inside the application header, event banner mounts inside main, original hero no longer overlaps it, and the event preference starts fresh. Tested with the deployed authenticated-shell CSS and synthetic account controls at 390px and 320px, including artwork, toggle, reveal and no horizontal overflow. Actual authenticated catalogue and playback end-to-end regression verification is pending.

## January 2, 2027 launch checklist (IST)

- Obtain explicit approval for production launch; there is no scheduled production deployment.
- Download current production Worker (do not promote the entire staging Worker). Replace only its active seasonal markup injection with `love-war-event.html`; add the early asset handler above. Keep existing authentication, catalogue and player behavior, bindings, storage and deployment configuration unchanged.
- Verify authorized signed-in home/browse/continue/title, desktop/mobile navigation, toggle, reduced motion, playback route exclusions, production version and rollback. Do not add D1 queries. Deploy only after approval.
